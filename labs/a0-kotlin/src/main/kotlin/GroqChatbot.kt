// Simple terminal chatbot using Groq, with memory and streaming.
//
// Run:  export GROQ_API_KEY="gsk_..."
//       ./gradlew run -Pmain=GroqChatbotKt --console=plain -q
// Type 'exit' to quit, 'reset' to clear memory.

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

fun main() {
    val history = mutableListOf<JsonObject>(
        message("system", "You are a helpful, concise assistant for an Android development team."),
    )
    println("Groq chatbot (${Groq.model}). Type 'exit' to quit, 'reset' to clear memory.\n")

    while (true) {
        print("You: ")
        val user = readlnOrNull()?.trim() ?: break
        when {
            user.isEmpty() -> continue
            user.lowercase() in setOf("exit", "quit") -> break
            user.lowercase() == "reset" -> {
                history.subList(1, history.size).clear()   // keep only the system message
                println("(memory cleared)\n")
                continue
            }
        }
        history += message("user", user)

        print("Bot: ")
        val body = buildJsonObject {
            put("model", Groq.model)
            put("temperature", 0.5)
            put("messages", JsonArray(history))
        }
        val reply = Groq.stream(body) { piece -> print(piece); System.out.flush() }
        println("\n")
        history += message("assistant", reply)
    }
}
