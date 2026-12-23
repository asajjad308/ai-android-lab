// MCP client in C#: starts the HelloServer, lists its tools and calls each one.
//
// Run:   dotnet run            (from this folder; builds and starts ../HelloServer for you)
// Other: set MCP_SERVER_CMD to use any stdio MCP server, e.g.
//          MCP_SERVER_CMD="python \"C:/path with spaces/hello_mcp_server.py\""   (the Python A0 server)
using ModelContextProtocol.Client;
using ModelContextProtocol.Protocol;

// 1. How to start the server. Default: the HelloServer project next to this one.
var serverDir = Path.GetFullPath(Path.Combine(AppContext.BaseDirectory, "../../../../HelloServer"));
// Split on spaces, but keep "quoted parts" together (paths with spaces)
var custom = Environment.GetEnvironmentVariable("MCP_SERVER_CMD") is { Length: > 0 } cmd
    ? System.Text.RegularExpressions.Regex.Matches(cmd, "\"([^\"]*)\"|(\\S+)")
        .Select(m => m.Groups[1].Success ? m.Groups[1].Value : m.Groups[2].Value).ToArray()
    : null;
var command = custom?[0] ?? "dotnet";
var arguments = custom?[1..] ?? ["run", "--project", serverDir, "-v", "q"];

// 2. Start it as a child process and connect over stdin/stdout
var transport = new StdioClientTransport(new StdioClientTransportOptions
{
    Name = "hello-world",
    Command = command,
    Arguments = arguments,
});
await using var client = await McpClient.CreateAsync(transport);
Console.WriteLine($"Connected to {client.ServerInfo?.Name} {client.ServerInfo?.Version}\n");

// 3. Discover the tools: this list is exactly what an AI model would see
foreach (var tool in await client.ListToolsAsync())
    Console.WriteLine($"tool  {tool.Name,-13} {tool.Description}");
Console.WriteLine();

// 4. Call each tool with arguments
await Call("say_hello", new() { ["name"] = "Android team" });
await Call("add", new() { ["a"] = 40, ["b"] = 2 });
await Call("current_time", new());

async Task Call(string name, Dictionary<string, object?> args)
{
    var result = await client.CallToolAsync(name, args);
    var text = string.Join(" ", result.Content.OfType<TextContentBlock>().Select(c => c.Text));
    Console.WriteLine($"{name} -> {text}");
}
