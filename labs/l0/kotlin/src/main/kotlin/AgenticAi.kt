// Lab 0c · AGENTIC AI (Kotlin)
// A system built from agents and a workflow, with humans at the checkpoints that matter:
//
//   PLANNER (one model call) -> HUMAN approves plan -> WORKER agent (tools; HUMAN approves every write)
//     -> REVIEWER agent (read-only tools) -> APPROVED? done : back to WORKER with feedback (max 2 rounds)
//
// Needs: JDK 17+, kotlinx-serialization-json (see build.gradle.kts), GROQ_API_KEY
// Run:   ./gradlew run -q --console=plain -Pmain=AgenticAiKt
//        ./gradlew run -q --console=plain -Pmain=AgenticAiKt --args="your own goal"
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
private const val MAX_STEPS = 10   // per agent run
private const val MAX_ROUNDS = 2   // worker -> reviewer rounds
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

private const val PLANNER = "You are the PLANNER. Turn the goal into a numbered plan of at most 5 short steps " +
    "for a coding agent that can list, read and write files. Reply with the plan only."
private const val WORKER = "You are the WORKER, a coding agent. Follow the approved plan using the tools. Read a file before " +
    "changing it. When done, stop calling tools and reply with a short report of what you changed."
private const val REVIEWER = "You are the REVIEWER. Use the read-only tools to check the workspace against the goal. " +
    "Do not trust the worker's report: read the files. Reply with exactly 'APPROVED' if the goal is met, " +
    "otherwise 'CHANGES:' followed by a short list of what must change."

// ---------- tools ----------
private fun safePath(path: String): File {
    val f = File(WORKSPACE, path).canonicalFile
    require(f.path.startsWith(WORKSPACE.path + File.separator)) { "path is outside the workspace" }
    return f
}

private fun listFiles() = WORKSPACE.walkTopDown().filter { it.isFile }
    .joinToString("\n") { it.relativeTo(WORKSPACE).path }.ifEmpty { "(empty)" }

private fun writeFile(path: String, content: String): String {
    // HUMAN CHECKPOINT: the agent proposes, a person decides
    println("\n--- WORKER wants to write $path ---\n$content\n--- end ---")
    print("Allow this write? [y/n] ")
    if (readlnOrNull()?.trim()?.lowercase() != "y")
        return "DENIED by the human reviewer. Do not retry the same change; explain or try another approach."
    val f = safePath(path)
    f.parentFile.mkdirs()
    f.writeText(content)
    return "wrote ${content.length} characters to $path"
}

private fun runTool(name: String, args: JsonObject): String = try {
    fun arg(key: String) = args[key]?.jsonPrimitive?.content ?: error("missing argument '$key'")
    when (name) {
        "list_files" -> listFiles()
        "read_file" -> safePath(arg("path")).readText()
        "write_file" -> writeFile(arg("path"), arg("content"))
        else -> "ERROR: unknown tool $name"
    }
} catch (e: Exception) {
    "ERROR: ${e.message}"
}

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

private val READ_TOOLS = listOf(
    tool("list_files", "List all files in the workspace."),
    tool("read_file", "Read a text file from the workspace.", "path" to "Relative path, e.g. CartCalculator.kt"),
)
private val ALL_TOOLS = READ_TOOLS + tool("write_file", "Create or overwrite a text file in the workspace.",
    "path" to "Relative path", "content" to "The complete new file content")

// ---------- model + agent loop (same loop as Agent.kt, now reusable per role) ----------
private fun chat(messages: List<JsonObject>, tools: List<JsonObject> = emptyList()): JsonObject {
    val body = buildJsonObject {
        put("model", MODEL); put("messages", JsonArray(messages)); put("temperature", 0.2)
        if (tools.isNotEmpty()) put("tools", JsonArray(tools))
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
private fun JsonObject.text() = this["content"]?.jsonPrimitive?.contentOrNull ?: ""

private fun runAgent(role: String, system: String, task: String, tools: List<JsonObject>): String {
    val allowed = tools.map { it["function"]!!.jsonObject["name"]!!.jsonPrimitive.content }.toSet()
    val messages = mutableListOf(msg("system", system), msg("user", task))
    for (step in 1..MAX_STEPS) {
        val reply = chat(messages, tools)
        val calls = (reply["tool_calls"] as? JsonArray).orEmpty()
        messages += buildJsonObject {
            put("role", "assistant"); put("content", reply.text())
            if (calls.isNotEmpty()) put("tool_calls", JsonArray(calls))
        }
        if (calls.isEmpty()) return reply.text()
        for (call in calls) {
            val fn = call.jsonObject["function"]!!.jsonObject
            val name = fn["name"]!!.jsonPrimitive.content
            val argText = fn["arguments"]?.jsonPrimitive?.contentOrNull ?: "{}"
            val args = Json.parseToJsonElement(argText.ifBlank { "{}" }).jsonObject
            val result = if (name in allowed) runTool(name, args) else "ERROR: $name is not allowed for $role"
            println("  [$role $step] $name(${args["path"]?.jsonPrimitive?.content ?: ""}) -> ${result.lineSequence().first().take(60)}")
            messages += buildJsonObject {
                put("role", "tool"); put("tool_call_id", call.jsonObject["id"]!!.jsonPrimitive.content); put("content", result)
            }
        }
    }
    return "Stopped after $MAX_STEPS steps without finishing."
}

// ---------- the workflow ----------
fun main(args: Array<String>) {
    if (API_KEY.isBlank()) { System.err.println("Set GROQ_API_KEY first (https://console.groq.com/keys)."); exitProcess(1) }
    WORKSPACE.mkdirs()
    File(WORKSPACE, "CartCalculator.kt").let { if (!it.exists()) it.writeText(SEED) }
    val goal = args.joinToString(" ").ifBlank { DEFAULT_GOAL }
    println("Agentic AI ($MODEL)\nGoal: $goal\n")

    // 1. PLANNER, then HUMAN CHECKPOINT on the plan
    var feedback = ""
    var plan: String
    while (true) {
        val ask = goal + if (feedback.isNotEmpty()) "\nHuman feedback on the last plan: $feedback" else ""
        plan = chat(listOf(msg("system", PLANNER), msg("user", ask))).text()
        println("[PLANNER]\n$plan\n")
        print("Approve plan? [y = yes, n = stop, or type feedback] ")
        val answer = readlnOrNull()?.trim() ?: "n"
        if (answer.lowercase() == "y") break
        if (answer.lowercase() == "n") { println("Stopped by human."); return }
        feedback = answer
    }

    // 2. WORKER <-> REVIEWER rounds
    var review = ""
    for (round in 1..MAX_ROUNDS) {
        println("\n=== Round $round: WORKER ===")
        var task = "Goal: $goal\n\nApproved plan:\n$plan"
        if (review.isNotEmpty()) task += "\n\nThe reviewer asked for these changes:\n$review"
        val report = runAgent("worker", WORKER, task, ALL_TOOLS)
        println("[WORKER report] $report")

        println("\n=== Round $round: REVIEWER ===")
        review = runAgent("reviewer", REVIEWER, "Goal: $goal\n\nWorker report: $report", READ_TOOLS)
        println("[REVIEWER] $review")
        if (review.trim().uppercase().startsWith("APPROVED")) {
            println("\nDone: the reviewer approved the result."); return
        }
    }
    println("\nNot approved after $MAX_ROUNDS rounds. A human should take over from here.")
}
