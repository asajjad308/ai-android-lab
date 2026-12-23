// Groq chatbot that USES the Kotlin hello-world MCP server's tools.
//
// How it works:
//   1. Start the MCP server as a child process and connect to it over stdio.
//   2. Give the server's tool descriptions to Groq.
//   3. If Groq asks for a tool, call it on the MCP server and send the result back.
//   4. Repeat until Groq answers in plain text (max MAX_TOOL_ROUNDS times).
//
// Run:  ./gradlew shadowJar
//       export GROQ_API_KEY="gsk_..."
//       ./gradlew run -Pmain=GroqMcpChatbotKt --console=plain -q
// Try:  "Say hello to Sara and Ali"  ·  "What is 1234 + 4321?"  ·  "What time is it?"

import io.modelcontextprotocol.kotlin.sdk.client.Client
import io.modelcontextprotocol.kotlin.sdk.client.StdioClientTransport
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.coroutines.runBlocking
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

private const val MAX_TOOL_ROUNDS = 5   // guardrail so a confused model can't loop forever

// The command that starts the server. Override with MCP_SERVER_CMD, e.g. "python hello_mcp_server.py".
private val serverCommand: List<String> =
    System.getenv("MCP_SERVER_CMD")?.split(" ")
        ?: listOf("java", "-cp", "build/libs/kotlin-mcp-groq-all.jar", "HelloServerKt")

/** JSON from the model -> plain Kotlin values for callTool. */
private fun JsonElement.toKotlin(): Any? = when (this) {
    is JsonNull -> null
    is JsonPrimitive -> if (isString) content else booleanOrNull ?: longOrNull ?: doubleOrNull ?: content
    is JsonObject -> mapValues { it.value.toKotlin() }
    is JsonArray -> map { it.toKotlin() }
    else -> toString()
}

fun main() = runBlocking {
    // 1. Start the MCP server and connect
    val process = ProcessBuilder(serverCommand)
        .redirectError(ProcessBuilder.Redirect.INHERIT)   // show the server's logs in this terminal
        .start()
    val mcp = Client(clientInfo = Implementation(name = "groq-mcp-chatbot", version = "1.0.0"))
    mcp.connect(
        StdioClientTransport(
            input = process.inputStream.asSource().buffered(),
            output = process.outputStream.asSink().buffered(),
        )
    )

    // 2. Describe the server's tools to Groq in its JSON-schema format
    val mcpTools = mcp.listTools()?.tools ?: emptyList()
    val groqTools = JsonArray(mcpTools.map { tool ->
        buildJsonObject {
            put("type", "function")
            putJsonObject("function") {
                put("name", tool.name)
                put("description", tool.description ?: "")
                putJsonObject("parameters") {
                    put("type", "object")
                    put("properties", tool.inputSchema?.properties ?: JsonObject(emptyMap()))
                    tool.inputSchema?.required?.let { req -> put("required", JsonArray(req.map { JsonPrimitive(it) })) }
                }
            }
        }
    })
    println("Connected to MCP server. Tools: ${mcpTools.map { it.name }}")
    println("Model: ${Groq.model}. Type 'exit' to quit.\n")

    val history = mutableListOf<JsonElement>(
        message("system", "You are a friendly assistant. Use the tools when they help."),
    )

    while (true) {
        print("You: ")
        val user = readlnOrNull()?.trim() ?: break
        if (user.isEmpty()) continue
        if (user.lowercase() in setOf("exit", "quit")) break
        history += message("user", user)

        var answer = "(stopped: too many tool calls)"
        for (round in 1..MAX_TOOL_ROUNDS) {
            // 3. Ask Groq, offering the tools
            val msg = Groq.chat(buildJsonObject {
                put("model", Groq.model)
                put("messages", JsonArray(history))
                put("tools", groqTools)
                put("tool_choice", "auto")
            })
            val toolCalls = msg["tool_calls"]?.takeIf { it !is JsonNull }?.jsonArray
            val text = msg["content"]?.jsonPrimitive?.contentOrNull ?: ""
            if (toolCalls.isNullOrEmpty()) {           // plain answer: done
                history += message("assistant", text)
                answer = text
                break
            }

            // 4. Run each requested tool on the MCP server and send the results back
            history += buildJsonObject {
                put("role", "assistant")
                put("content", text)
                put("tool_calls", toolCalls)
            }
            for (call in toolCalls) {
                val id = call.jsonObject["id"]!!.jsonPrimitive.content
                val fn = call.jsonObject["function"]!!.jsonObject
                val name = fn["name"]!!.jsonPrimitive.content
                val argsJson = fn["arguments"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "{}"
                val args = Json.parseToJsonElement(argsJson).jsonObject.mapValues { it.value.toKotlin() }
                println("  [tool] $name($args)")

                val result = mcp.callTool(name, args)
                val resultText = result?.content?.filterIsInstance<TextContent>()?.joinToString("\n") { "${it.text}" }
                    ?: "(no result)"
                history += buildJsonObject {
                    put("role", "tool")
                    put("tool_call_id", id)
                    put("content", resultText)
                }
            }
        }
        println("Bot: $answer\n")
    }

    process.destroy()   // stop the MCP server when the chat ends
}
