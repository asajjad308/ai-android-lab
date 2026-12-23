// Lab 0b · AGENT (Kotlin)
// An agent is a model working in a loop, with tools:
//   1 GOAL -> 2 PLAN (model picks a step) -> 3 ACT (run a tool) -> 4 OBSERVE (result back) -> 5 DONE?
//
// Needs: JDK 17+, kotlinx-serialization-json (see build.gradle.kts), GROQ_API_KEY
// Run:   ./gradlew run -q --console=plain -Pmain=AgentKt
//        ./gradlew run -q --console=plain -Pmain=AgentKt --args="your own goal"
// Tools only touch files inside ./workspace. A buggy CartCalculator.kt is created there on first run.
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlin.system.exitProcess
import kotlinx.serialization.json.*

private val BASE_URL = System.getenv("GROQ_BASE_URL") ?: "https://api.groq.com/openai/v1"
private val MODEL = System.getenv("GROQ_MODEL") ?: "llama-3.3-70b-versatile"
private val API_KEY = System.getenv("GROQ_API_KEY") ?: ""
private const val MAX_STEPS = 10   // guardrail: an agent must always have a way to stop
private val WORKSPACE = File("workspace").canonicalFile
private val http = HttpClient.newHttpClient()

private const val DEFAULT_GOAL = "CartCalculator.kt has a bug: total(listOf(10.0 to 2, 5.0 to 1), 10) should return 22.5. " +
    "Find the root cause, fix it, then write FIX.md explaining the cause in two sentences."

private val SEED = """
    |// Cart total: sum of price * quantity, then apply a percent discount.
    |fun total(items: List<Pair<Double, Int>>, discountPercent: Int): Double {
    |    var sum = 0.0
    |    for ((price, qty) in items) sum += price + qty
    |    return sum - sum * discountPercent / 100.0
    |}
    |""".trimMargin()

private const val SYSTEM = "You are a coding agent for an Android team. Use the tools to inspect and change files " +
    "in the workspace. Read a file before you change it. When the goal is met, stop calling " +
    "tools and reply with a short report of what you changed."

// ---------- tools: what the agent can DO ----------
private fun safePath(path: String): File {
    val f = File(WORKSPACE, path).canonicalFile
    require(f.path.startsWith(WORKSPACE.path + File.separator)) { "path is outside the workspace" }
    return f
}

private fun listFiles() = WORKSPACE.walkTopDown().filter { it.isFile }
    .joinToString("\n") { it.relativeTo(WORKSPACE).path }.ifEmpty { "(empty)" }

private fun readFile(path: String) = safePath(path).readText()

private fun writeFile(path: String, content: String): String {
    val f = safePath(path)
    f.parentFile.mkdirs()
    f.writeText(content)
    return "wrote ${content.length} characters to $path"
}

private fun runTool(name: String, args: JsonObject): String = try {
    fun arg(key: String) = args[key]?.jsonPrimitive?.content ?: error("missing argument '$key'")
    when (name) {
        "list_files" -> listFiles()
        "read_file" -> readFile(arg("path"))
        "write_file" -> writeFile(arg("path"), arg("content"))
        else -> "ERROR: unknown tool $name"
    }
} catch (e: Exception) {
    "ERROR: ${e.message}"   // errors go back to the model, so it can correct itself
}

/** Describe a tool in the JSON-schema format the model reads. */
private fun tool(name: String, description: String, vararg params: Pair<String, String>) = buildJsonObject {
    put("type", "function")
    putJsonObject("function") {
        put("name", name)
        put("description", description)
        putJsonObject("parameters") {
            put("type", "object")
            putJsonObject("properties") {
                params.forEach { (k, v) -> putJsonObject(k) { put("type", "string"); put("description", v) } }
            }
            putJsonArray("required") { params.forEach { add(it.first) } }
        }
    }
}

private val TOOL_SPECS = JsonArray(listOf(
    tool("list_files", "List all files in the workspace."),
    tool("read_file", "Read a text file from the workspace.", "path" to "Relative path, e.g. CartCalculator.kt"),
    tool("write_file", "Create or overwrite a text file in the workspace.",
        "path" to "Relative path", "content" to "The complete new file content"),
))

// ---------- the model ----------
private fun chat(messages: List<JsonObject>, tools: JsonArray): JsonObject {
    val body = buildJsonObject {
        put("model", MODEL); put("messages", JsonArray(messages)); put("tools", tools); put("temperature", 0.2)
    }
    val request = HttpRequest.newBuilder(URI.create("$BASE_URL/chat/completions"))
        .header("Authorization", "Bearer $API_KEY")
        .header("Content-Type", "application/json")
        .header("User-Agent", "ai-android-lab/1.0")
        .timeout(Duration.ofSeconds(120))
        .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
        .build()
    val response = http.send(request, HttpResponse.BodyHandlers.ofString())
    if (response.statusCode() != 200) {
        System.err.println("API error ${response.statusCode()}: ${response.body()}"); exitProcess(1)
    }
    return Json.parseToJsonElement(response.body()).jsonObject["choices"]!!.jsonArray[0]
        .jsonObject["message"]!!.jsonObject
}

private fun msg(role: String, content: String) = buildJsonObject { put("role", role); put("content", content) }

// ---------- the agent loop ----------
private fun runAgent(goal: String): String {
    val messages = mutableListOf(msg("system", SYSTEM), msg("user", goal))           // 1 GOAL
    for (step in 1..MAX_STEPS) {
        val reply = chat(messages, TOOL_SPECS)                                         // 2 PLAN
        val content = reply["content"]?.jsonPrimitive?.contentOrNull ?: ""
        val calls = (reply["tool_calls"] as? JsonArray).orEmpty()
        messages += buildJsonObject {
            put("role", "assistant"); put("content", content)
            if (calls.isNotEmpty()) put("tool_calls", JsonArray(calls))
        }
        if (calls.isEmpty()) return content.ifEmpty { "(no report)" }                 // 5 DONE
        for (call in calls) {
            val fn = call.jsonObject["function"]!!.jsonObject
            val name = fn["name"]!!.jsonPrimitive.content
            val argText = fn["arguments"]?.jsonPrimitive?.contentOrNull ?: "{}"
            val args = Json.parseToJsonElement(argText.ifBlank { "{}" }).jsonObject
            val result = runTool(name, args)                                           // 3 ACT
            println("  [step $step] $name(${args["path"]?.jsonPrimitive?.content ?: ""}) -> ${result.lineSequence().first().take(70)}")
            messages += buildJsonObject {                                              // 4 OBSERVE
                put("role", "tool"); put("tool_call_id", call.jsonObject["id"]!!.jsonPrimitive.content); put("content", result)
            }
        }
    }
    return "Stopped after $MAX_STEPS steps without finishing."
}

fun main(args: Array<String>) {
    if (API_KEY.isBlank()) { System.err.println("Set GROQ_API_KEY first (https://console.groq.com/keys)."); exitProcess(1) }
    WORKSPACE.mkdirs()
    File(WORKSPACE, "CartCalculator.kt").let { if (!it.exists()) it.writeText(SEED) }
    val goal = args.joinToString(" ").ifBlank { DEFAULT_GOAL }
    println("Agent ($MODEL)\nGoal: $goal\n")
    println("\nReport: ${runAgent(goal)}")
}
