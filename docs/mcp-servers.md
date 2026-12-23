# Hello-world MCP servers and clients (Python, Kotlin, C#)

MCP (Model Context Protocol) lets any AI tool use your tools. A **server** offers tools; a **client** (Claude Code,
Cursor, or your own program) lists them and calls them. Every server here has the same three tools:

| Tool | Input | Returns |
|---|---|---|
| `say_hello` | `name` | A greeting |
| `add` | `a`, `b` (whole numbers) | The sum |
| `current_time` | none | The server's date and time |

All servers use **stdio**: the client starts the server as a child process and talks over stdin/stdout.
So a server must **never print to stdout**. Log to stderr.

## Python (`labs/a0`)

```bash
pip install "mcp>=2" groq
cd labs/a0
python test_mcp_client.py                 # client test: expect add -> 42
claude mcp add hello-world -- python /full/path/labs/a0/hello_mcp_server.py
python groq_chatbot.py                    # chatbot, no tools
python groq_mcp_chatbot.py                # Groq chatbot that calls the MCP tools
```

## Kotlin (`labs/a0-kotlin`)

Official MCP Kotlin SDK (`io.modelcontextprotocol:kotlin-sdk`). JDK 17+. See `labs/a0-kotlin/README.md`.

```bash
cd labs/a0-kotlin
gradle wrapper                            # once, if there is no ./gradlew
./gradlew shadowJar
claude mcp add hello-kotlin -- java -cp /ABS/PATH/build/libs/kotlin-mcp-groq-all.jar HelloServerKt
./gradlew run -q --console=plain -Pmain=GroqMcpChatbotKt
```

> Known issue: with SDK 0.16.0, `HelloServer.kt` does not compile (`StdioServerTransport` has no `inputStream` /
> `outputStream` parameters). Check the parameter names for your SDK version before the session.

## C# (`labs/a0-csharp`)

Official MCP C# SDK (`ModelContextProtocol` 2.5.0). .NET 10. See `labs/a0-csharp/README.md`.

```bash
cd labs/a0-csharp/HelloClient
dotnet run                                # builds and starts ../HelloServer, lists tools, calls each one
```

Expected:

```
Connected to hello-world-csharp 1.0.0
tool  say_hello     Greet a person by name.
tool  add           Add two whole numbers.
tool  current_time  Return the server's current date and time.
say_hello -> Hello, Android team! 👋
add -> 42
current_time -> 2026-12-23 11:16:19
```

Connect the C# server to Claude Code:

```bash
cd labs/a0-csharp/HelloServer && dotnet build
claude mcp add hello-csharp -- dotnet run --project /ABS/PATH/HelloServer --no-build
```

Add a tool: a static method in `HelloTools` (`HelloServer/Program.cs`):

```csharp
[McpServerTool(Name = "reverse"), Description("Reverse a piece of text.")]
public static string Reverse([Description("Text to reverse")] string text) => new(text.Reverse().ToArray());
```

## Mix languages

Clients and servers are interchangeable, because MCP is the contract:

```powershell
# C# client -> Python server (quote paths that contain spaces)
$env:MCP_SERVER_CMD = 'python "C:/full path/labs/a0/hello_mcp_server.py"'
cd labs/a0-csharp/HelloClient; dotnet run
```

```bash
# Kotlin chatbot -> Python server
MCP_SERVER_CMD="python hello_mcp_server.py" ./gradlew run -q --console=plain -Pmain=GroqMcpChatbotKt
```

## Check in Claude Code

1. `/mcp` shows the server as connected.
2. Ask: "Say hello to the Android team using hello-world" (or `hello-kotlin`, `hello-csharp`).
3. Claude Code asks permission the first time it calls each tool.

To use a local model for the chatbots instead of Groq, see [local-llm-macos.md](local-llm-macos.md).
