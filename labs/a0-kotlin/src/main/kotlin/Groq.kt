// Tiny Groq client using only the JDK's HttpClient and kotlinx.serialization JSON.
// Groq's API is OpenAI-compatible: POST https://api.groq.com/openai/v1/chat/completions

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.system.exitProcess

object Groq {
    // Change with the GROQ_MODEL environment variable. Current models: https://console.groq.com/docs/models
    val model: String = System.getenv("GROQ_MODEL") ?: "llama-3.3-70b-versatile"

    // Any OpenAI-compatible server works: set GROQ_BASE_URL, e.g. http://localhost:8080/v1 for a local llama-server
    private val URL = (System.getenv("GROQ_BASE_URL") ?: "https://api.groq.com/openai/v1").trimEnd('/') + "/chat/completions"
    private val http = HttpClient.newHttpClient()
    private val key: String by lazy {
        System.getenv("GROQ_API_KEY") ?: run {
            System.err.println("Set GROQ_API_KEY first (https://console.groq.com/keys).")
            exitProcess(1)
        }
    }

    private fun request(body: JsonObject): HttpRequest =
        HttpRequest.newBuilder(URI(URL))
            .header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build()

    /** One complete reply. Returns the "message" object (role, content, maybe tool_calls). */
    fun chat(body: JsonObject): JsonObject {
        val res = http.send(request(body), HttpResponse.BodyHandlers.ofString())
        check(res.statusCode() == 200) { "Groq error ${res.statusCode()}: ${res.body()}" }
        val json = Json.parseToJsonElement(res.body()).jsonObject
        return json["choices"]!!.jsonArray[0].jsonObject["message"]!!.jsonObject
    }

    /** Streaming reply: calls onToken for each piece of text as it arrives, returns the full text. */
    fun stream(body: JsonObject, onToken: (String) -> Unit): String {
        val streamingBody = JsonObject(body + ("stream" to JsonPrimitive(true)))
        val res = http.send(request(streamingBody), HttpResponse.BodyHandlers.ofLines())
        if (res.statusCode() != 200) {
            error("Groq error ${res.statusCode()}: ${res.body().toList().joinToString("\n")}")
        }
        val full = StringBuilder()
        res.body().forEach { line ->
            if (!line.startsWith("data: ")) return@forEach
            val data = line.removePrefix("data: ").trim()
            if (data == "[DONE]") return@forEach
            val delta = Json.parseToJsonElement(data).jsonObject["choices"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("delta")?.jsonObject
            val piece = delta?.get("content")?.jsonPrimitive?.contentOrNull ?: return@forEach
            full.append(piece)
            onToken(piece)
        }
        return full.toString()
    }
}

/** Helper to build a chat message. */
fun message(role: String, content: String): JsonObject = buildJsonObject {
    put("role", role)
    put("content", content)
}
