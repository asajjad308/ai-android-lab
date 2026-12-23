// Hello-world MCP server in C# (same tools as HelloServer.kt and hello_mcp_server.py)
//
// Build: dotnet build
// Test:  run the HelloClient project next to this one
// Claude Code:
//   claude mcp add hello-csharp -- dotnet run --project /ABS/PATH/HelloServer --no-build
//   then /mcp to check it is connected, and ask: "Say hello to the Android team using hello-csharp"
using System.ComponentModel;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using ModelContextProtocol.Server;

var builder = Host.CreateApplicationBuilder(args);

// stdout is the MCP channel: send every log line to stderr, never Console.WriteLine here
builder.Logging.AddConsole(o => o.LogToStandardErrorThreshold = LogLevel.Trace);

builder.Services
    .AddMcpServer(o => o.ServerInfo = new() { Name = "hello-world-csharp", Version = "1.0.0" })
    .WithStdioServerTransport()   // the client starts this program and talks over stdin/stdout
    .WithToolsFromAssembly();     // registers every [McpServerTool] below

await builder.Build().RunAsync();

// Each tool: the name, description and parameter types are what the AI reads.
[McpServerToolType]
public static class HelloTools
{
    [McpServerTool(Name = "say_hello"), Description("Greet a person by name.")]
    public static string SayHello([Description("The person's name")] string name) => $"Hello, {name}! 👋";

    [McpServerTool(Name = "add"), Description("Add two whole numbers.")]
    public static int Add([Description("First number")] int a, [Description("Second number")] int b) => a + b;

    [McpServerTool(Name = "current_time"), Description("Return the server's current date and time.")]
    public static string CurrentTime() => DateTime.Now.ToString("yyyy-MM-dd HH:mm:ss");
}
