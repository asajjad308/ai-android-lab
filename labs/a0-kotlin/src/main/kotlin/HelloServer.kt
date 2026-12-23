// Hello-world MCP server in Kotlin.
//
// An MCP server offers TOOLS (functions an AI can call) to any MCP client:
// Claude Code, Cursor, Antigravity, Android Studio, Claude Desktop, or your own app.
// The client starts this program and talks to it over stdin/stdout (the "stdio" transport).
//
// Build:  ./gradlew shadowJar
// Run:    java -cp build/libs/kotlin-mcp-groq-all.jar HelloServerKt
// Never println() in this file: stdout is the MCP channel. Log with System.err.

import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.server.StdioServerTransport
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.io.asSink
import kotlinx.io.asSource
import kotlinx.io.buffered
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

fun main() = runBlocking {
    val server = Server(
        serverInfo = Implementation(name = "hello-world-kotlin", version = "1.0.0"),
        options = ServerOptions(
            capabilities = ServerCapabilities(tools = ServerCapabilities.Tools(listChanged = true)),
        ),
    )

    // TOOL 1: the name, description and input schema are what the AI reads to decide when to call it.
    server.addTool(
        name = "say_hello",
        description = "Greet a person by name.",
        inputSchema = ToolSchema(
            properties = buildJsonObject {
                putJsonObject("name") {
                    put("type", "string")
                    put("description", "Who to greet")
                }
            },
            required = listOf("name"),
        ),
    ) { request ->
        val name = request.arguments?.get("name")?.jsonPrimitive?.content ?: "there"
        CallToolResult(content = listOf(TextContent("Hello, $name! 👋 Greetings from your Kotlin MCP server.")))
    }

    // TOOL 2: numbers come in as JSON; read them with longOrNull.
    server.addTool(
        name = "add",
        description = "Add two whole numbers.",
        inputSchema = ToolSchema(
            properties = buildJsonObject {
                putJsonObject("a") { put("type", "integer") }
                putJsonObject("b") { put("type", "integer") }
            },
            required = listOf("a", "b"),
        ),
    ) { request ->
        val a = request.arguments?.get("a")?.jsonPrimitive?.longOrNull
        val b = request.arguments?.get("b")?.jsonPrimitive?.longOrNull
        if (a == null || b == null) {
            CallToolResult(content = listOf(TextContent("Please give two whole numbers a and b.")), isError = true)
        } else {
            CallToolResult(content = listOf(TextContent((a + b).toString())))
        }
    }

    // TOOL 3: no inputs.
    server.addTool(
        name = "current_time",
        description = "Return the server's current date and time.",
        inputSchema = ToolSchema(properties = buildJsonObject { }),
    ) { _ ->
        val now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        CallToolResult(content = listOf(TextContent(now)))
    }

    // Talk MCP over stdin/stdout, and keep running until the client disconnects.
    val transport = StdioServerTransport(
        inputStream = System.`in`.asSource().buffered(),
        outputStream = System.out.asSink().buffered(),
    )
    val session = server.createSession(transport)
    val done = Job()
    session.onClose { done.complete() }
    System.err.println("hello-world-kotlin MCP server running on stdio")
    done.join()
}
