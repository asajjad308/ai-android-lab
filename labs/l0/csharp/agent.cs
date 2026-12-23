// Lab 0b · AGENT (C#)
// An agent is a model working in a loop, with tools:
//   1 GOAL -> 2 PLAN (model picks a step) -> 3 ACT (run a tool) -> 4 OBSERVE (result back) -> 5 DONE?
//
// Needs: .NET 10+ (no NuGet packages), GROQ_API_KEY
// Run:   dotnet run agent.cs                    (default goal)
//        dotnet run agent.cs -- "your own goal"
//        (.NET 8/9: dotnet new console -n Agent, paste this file into Program.cs, dotnet run)
// Tools only touch files inside ./workspace. A buggy CartCalculator.kt is created there on first run.
using System.Text;
using System.Text.Json.Nodes;

var baseUrl = Environment.GetEnvironmentVariable("GROQ_BASE_URL") ?? "https://api.groq.com/openai/v1";
var model = Environment.GetEnvironmentVariable("GROQ_MODEL") ?? "llama-3.3-70b-versatile";
var apiKey = Environment.GetEnvironmentVariable("GROQ_API_KEY") ?? "";
const int MaxSteps = 10;   // guardrail: an agent must always have a way to stop
var workspace = Path.GetFullPath("workspace");
if (apiKey == "") { Console.Error.WriteLine("Set GROQ_API_KEY first (https://console.groq.com/keys)."); return 1; }

const string DefaultGoal = "CartCalculator.kt has a bug: total(listOf(10.0 to 2, 5.0 to 1), 10) should return 22.5. " +
    "Find the root cause, fix it, then write FIX.md explaining the cause in two sentences.";
const string Seed = """
    // Cart total: sum of price * quantity, then apply a percent discount.
    fun total(items: List<Pair<Double, Int>>, discountPercent: Int): Double {
        var sum = 0.0
        for ((price, qty) in items) sum += price + qty
        return sum - sum * discountPercent / 100.0
    }

    """;
const string SystemPrompt = "You are a coding agent for an Android team. Use the tools to inspect and change files " +
    "in the workspace. Read a file before you change it. When the goal is met, stop calling " +
    "tools and reply with a short report of what you changed.";

var http = new HttpClient { Timeout = TimeSpan.FromSeconds(120) };
http.DefaultRequestHeaders.Add("Authorization", $"Bearer {apiKey}");
http.DefaultRequestHeaders.Add("User-Agent", "ai-android-lab/1.0");

// ---------- tools: what the agent can DO ----------
string SafePath(string path)
{
    var full = Path.GetFullPath(Path.Combine(workspace, path));
    if (!full.StartsWith(workspace + Path.DirectorySeparatorChar)) throw new Exception("path is outside the workspace");
    return full;
}

string ListFiles()
{
    var files = Directory.GetFiles(workspace, "*", SearchOption.AllDirectories).Select(f => Path.GetRelativePath(workspace, f));
    return files.Any() ? string.Join("\n", files) : "(empty)";
}

string WriteFile(string path, string content)
{
    var full = SafePath(path);
    Directory.CreateDirectory(Path.GetDirectoryName(full)!);
    File.WriteAllText(full, content);
    return $"wrote {content.Length} characters to {path}";
}

string RunTool(string name, JsonObject args)
{
    string Arg(string key) => args[key]?.GetValue<string>() ?? throw new Exception($"missing argument '{key}'");
    try
    {
        return name switch
        {
            "list_files" => ListFiles(),
            "read_file" => File.ReadAllText(SafePath(Arg("path"))),
            "write_file" => WriteFile(Arg("path"), Arg("content")),
            _ => $"ERROR: unknown tool {name}",
        };
    }
    catch (Exception e) { return $"ERROR: {e.Message}"; }   // errors go back to the model, so it can correct itself
}

// Describe a tool in the JSON-schema format the model reads.
JsonObject Tool(string name, string description, params (string Name, string Description)[] ps)
{
    var props = new JsonObject();
    foreach (var p in ps) props[p.Name] = new JsonObject { ["type"] = "string", ["description"] = p.Description };
    return new JsonObject
    {
        ["type"] = "function",
        ["function"] = new JsonObject
        {
            ["name"] = name, ["description"] = description,
            ["parameters"] = new JsonObject
            {
                ["type"] = "object", ["properties"] = props,
                ["required"] = new JsonArray(ps.Select(p => (JsonNode)JsonValue.Create(p.Name)!).ToArray()),
            },
        },
    };
}

var toolSpecs = new JsonArray(
    Tool("list_files", "List all files in the workspace."),
    Tool("read_file", "Read a text file from the workspace.", ("path", "Relative path, e.g. CartCalculator.kt")),
    Tool("write_file", "Create or overwrite a text file in the workspace.",
        ("path", "Relative path"), ("content", "The complete new file content")));

// ---------- the model ----------
JsonObject Chat(JsonArray messages, JsonArray tools)
{
    var body = new JsonObject
    {
        ["model"] = model, ["messages"] = messages.DeepClone(), ["tools"] = tools.DeepClone(), ["temperature"] = 0.2,
    };
    var response = http.PostAsync($"{baseUrl}/chat/completions",
        new StringContent(body.ToJsonString(), Encoding.UTF8, "application/json")).Result;
    var text = response.Content.ReadAsStringAsync().Result;
    if (!response.IsSuccessStatusCode) throw new Exception($"API error {(int)response.StatusCode}: {text}");
    return JsonNode.Parse(text)!["choices"]![0]!["message"]!.AsObject();
}

JsonObject Msg(string role, string content) => new() { ["role"] = role, ["content"] = content };

// ---------- the agent loop ----------
string RunAgent(string goal)
{
    var messages = new JsonArray(Msg("system", SystemPrompt), Msg("user", goal));                  // 1 GOAL
    for (var step = 1; step <= MaxSteps; step++)
    {
        var reply = Chat(messages, toolSpecs);                                                 // 2 PLAN
        var content = reply["content"]?.GetValue<string>() ?? "";
        var calls = reply["tool_calls"] as JsonArray ?? new JsonArray();
        var assistant = Msg("assistant", content);
        if (calls.Count > 0) assistant["tool_calls"] = calls.DeepClone();
        messages.Add(assistant);
        if (calls.Count == 0) return content == "" ? "(no report)" : content;                  // 5 DONE

        foreach (var call in calls)
        {
            var name = call!["function"]!["name"]!.GetValue<string>();
            var argText = call["function"]!["arguments"]?.GetValue<string>();
            var args = JsonNode.Parse(string.IsNullOrWhiteSpace(argText) ? "{}" : argText)!.AsObject();
            var result = RunTool(name, args);                                                  // 3 ACT
            var firstLine = result.Split('\n')[0];
            Console.WriteLine($"  [step {step}] {name}({args["path"]}) -> {firstLine[..Math.Min(70, firstLine.Length)]}");
            messages.Add(new JsonObject                                                        // 4 OBSERVE
            {
                ["role"] = "tool", ["tool_call_id"] = call["id"]!.GetValue<string>(), ["content"] = result,
            });
        }
    }
    return $"Stopped after {MaxSteps} steps without finishing.";
}

Directory.CreateDirectory(workspace);
var seedFile = Path.Combine(workspace, "CartCalculator.kt");
if (!File.Exists(seedFile)) File.WriteAllText(seedFile, Seed);
var goal = args.Length > 0 ? string.Join(" ", args) : DefaultGoal;
Console.WriteLine($"Agent ({model})\nGoal: {goal}\n");
Console.WriteLine($"\nReport: {RunAgent(goal)}");
return 0;
