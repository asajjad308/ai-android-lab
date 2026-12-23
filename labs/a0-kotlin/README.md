# Kotlin: hello-world MCP server + Groq chatbot

One Gradle project, three programs:

| File | Program | What it shows |
|---|---|---|
| `HelloServer.kt` | `HelloServerKt` | MCP server with 3 tools: `say_hello`, `add`, `current_time` |
| `GroqChatbot.kt` | `GroqChatbotKt` | Terminal chatbot on Groq, with memory and streaming |
| `GroqMcpChatbot.kt` | `GroqMcpChatbotKt` | The Groq chatbot **using the MCP server's tools** |
| `Groq.kt` | (helper) | Minimal Groq client on the JDK `HttpClient` |

Uses the official MCP Kotlin SDK (`io.modelcontextprotocol:kotlin-sdk`, maintained with JetBrains). Needs JDK 17+.

## 1. Open and build

Open the folder in **IntelliJ IDEA or Android Studio** (it will set up Gradle), or from a terminal with Gradle installed:

```bash
gradle wrapper          # once, creates ./gradlew
./gradlew shadowJar     # builds build/libs/kotlin-mcp-groq-all.jar
```

## 2. Use the MCP server from an IDE

The server is a normal JVM program the IDE starts. Use the **absolute path** to the jar.

**Claude Code**
```bash
claude mcp add hello-kotlin -- java -cp /ABS/PATH/kotlin-mcp-groq/build/libs/kotlin-mcp-groq-all.jar HelloServerKt
```
Start `claude`, run `/mcp` to check it's connected, then ask: *"Say hello to the Android team using hello-kotlin."*

**Cursor** (`.cursor/mcp.json`), **Antigravity** (`mcp_config.json`), **Android Studio** (Settings → search "MCP"), **Claude Desktop** (`claude_desktop_config.json`):

```json
{
  "mcpServers": {
    "hello-kotlin": {
      "command": "java",
      "args": ["-cp", "/ABS/PATH/kotlin-mcp-groq/build/libs/kotlin-mcp-groq-all.jar", "HelloServerKt"]
    }
  }
}
```

Visual tester (needs Node.js):
`npx @modelcontextprotocol/inspector java -cp build/libs/kotlin-mcp-groq-all.jar HelloServerKt`

## 3. Groq chatbot

Get a key at https://console.groq.com/keys.

```bash
export GROQ_API_KEY="gsk_..."            # Windows PowerShell: $env:GROQ_API_KEY="gsk_..."
./gradlew run -Pmain=GroqChatbotKt --console=plain -q
```

`reset` clears memory, `exit` quits. Change model with `GROQ_MODEL` (e.g. `openai/gpt-oss-20b`). Current models: https://console.groq.com/docs/models

## 4. Groq chatbot + your MCP server

```bash
./gradlew shadowJar
./gradlew run -Pmain=GroqMcpChatbotKt --console=plain -q
```

Try *"Say hello to Sara and Ali"*, *"What is 1234 + 4321?"*, *"What time is it?"*. Lines like `[tool] add({a=1234, b=4321})` show the model calling your server.

The chatbot can use **any** MCP server, e.g. the Python one:
`MCP_SERVER_CMD="python /ABS/PATH/hello_mcp_server.py" ./gradlew run -Pmain=GroqMcpChatbotKt --console=plain -q`

## How the pieces fit

- **Server:** `server.addTool(name, description, inputSchema) { request -> CallToolResult(...) }`. The description and schema are what the AI reads to decide when to call the tool.
- **Transport:** stdio. The client starts the server process and they exchange JSON messages over stdin/stdout. **Never `println()` in the server**: log to `System.err`.
- **Client:** `Client(...).connect(StdioClientTransport(...))`, then `listTools()` and `callTool(name, args)`.
- **Agent loop** (in `GroqMcpChatbot.kt`): ask the model → it requests a tool → call it on the MCP server → send the result back → repeat until it answers in text. `MAX_TOOL_ROUNDS` stops runaway loops.

## Next steps

1. Add a tool to `HelloServer.kt`, e.g. `count_kotlin_files(folder)`, rebuild the jar, and ask for it.
2. Make it useful for Android: tools that run allow-listed Gradle tasks or read `adb logcat` errors (see task A3 in the workshop).

## Troubleshooting

This project targets **kotlin-sdk 0.16.0**; the SDK API has changed between versions.

- `Unresolved reference: arguments` in `HelloServer.kt` → use `request.params.arguments` instead of `request.arguments`.
- `Unresolved reference: types` imports → you're on an older SDK (< 0.8): either upgrade the version in `build.gradle.kts`, or change imports from `io.modelcontextprotocol.kotlin.sdk.types.X` to `io.modelcontextprotocol.kotlin.sdk.X`.
- Shadow plugin error on **Gradle 9** → use `id("com.gradleup.shadow") version "9.x"` (latest 9.x release).
- IDE shows the server as failed → use the absolute jar path and check `java -version` is 17+ in that IDE's environment.
- Groq `401` → `GROQ_API_KEY` not set in that terminal. `model_decommissioned` → set `GROQ_MODEL` to a current model.
