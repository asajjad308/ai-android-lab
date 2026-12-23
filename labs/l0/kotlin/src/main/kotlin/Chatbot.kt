// Lab 0a · CHATBOT (Kotlin)
// A chatbot answers once per message. It remembers the conversation, but it cannot act.
//
// Needs: JDK 17+, dependency org.jetbrains.kotlinx:kotlinx-serialization-json (see build.gradle.kts)
// Key:   https://console.groq.com/keys  ->  set GROQ_API_KEY
// Run:   ./gradlew run -q --console=plain -Pmain=ChatbotKt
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
private const val SYSTEM = "You are a helpful, concise assistant for an Android development team."
private val http = HttpClient.newHttpClient()

/** Send the whole conversation to the model and return its reply text. */
private fun chat(messages: List<JsonObject>): String {
    val body = buildJsonObject {
        put("model", MODEL)
        put("messages", JsonArray(messages))
        put("temperature", 0.3)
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
    val message = Json.parseToJsonElement(response.body()).jsonObject["choices"]!!.jsonArray[0]
        .jsonObject["message"]!!.jsonObject
    return message["content"]?.jsonPrimitive?.contentOrNull ?: ""
}

private fun msg(role: String, content: String) = buildJsonObject { put("role", role); put("content", content) }

fun main() {
    if (API_KEY.isBlank()) { System.err.println("Set GROQ_API_KEY first (https://console.groq.com/keys)."); exitProcess(1) }
    val history = mutableListOf(msg("system", SYSTEM))   // the chatbot's only "state"
    println("Chatbot ($MODEL). Type 'reset' to clear memory, 'exit' to quit.\n")

    while (true) {
        print("You: ")
        val user = readlnOrNull()?.trim() ?: break
        when {
            user.lowercase() in setOf("exit", "quit") -> break
            user.lowercase() == "reset" -> { history.subList(1, history.size).clear(); println("(memory cleared)\n") }
            user.isEmpty() -> continue
            else -> {
                history += msg("user", user)
                val reply = chat(history)   // one question in, one answer out. No tools, no loop.
                history += msg("assistant", reply)
                println("Bot: $reply\n")
            }
        }
    }
}
