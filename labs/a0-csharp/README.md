# C#: hello-world MCP server + client

Same server as `HelloServer.kt` and `hello_mcp_server.py`, using the official MCP C# SDK
(`ModelContextProtocol` 2.5.0). Needs .NET 10.

| Project | What it does |
|---|---|
| `HelloServer` | MCP server over stdio with 3 tools: `say_hello`, `add`, `current_time` |
| `HelloClient` | Starts the server, lists its tools and calls each one |

## Run the client (it builds and starts the server for you)

```bash
cd HelloClient
dotnet run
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

Use another stdio MCP server, for example the Python one (quote paths with spaces):

```powershell
$env:MCP_SERVER_CMD = 'python "C:/full path/labs/a0/hello_mcp_server.py"'
dotnet run
```

## Connect the server to Claude Code

```bash
cd HelloServer && dotnet build
claude mcp add hello-csharp -- dotnet run --project /ABS/PATH/HelloServer --no-build
```

Run `/mcp` to check it is connected, then ask: "Say hello to the Android team using hello-csharp".

## Add your own tool

Add a static method to `HelloTools` in `HelloServer/Program.cs`:

```csharp
[McpServerTool(Name = "reverse"), Description("Reverse a piece of text.")]
public static string Reverse([Description("Text to reverse")] string text) => new(text.Reverse().ToArray());
```

Never write to stdout (`Console.WriteLine`) in the server: stdout is the MCP channel. Logs go to stderr.
