// Lab 0c · AGENTIC AI (C#)
// A system built from agents and a workflow, with humans at the checkpoints that matter:
//
//   PLANNER (one model call) -> HUMAN approves plan -> WORKER agent (tools; HUMAN approves every write)
//     -> REVIEWER agent (read-only tools) -> APPROVED? done : back to WORKER with feedback (max 2 rounds)
//
// Needs: .NET 10+ (no NuGet packages), GROQ_API_KEY
// Run:   dotnet run agentic_ai.cs                    (default goal)
//        dotnet run agentic_ai.cs -- "your own goal"
//        (.NET 8/9: dotnet new console -n AgenticAi, paste this file into Program.cs, dotnet run)
using System.Text;
using System.Text.Json.Nodes;

var baseUrl = Environment.GetEnvironmentVariable("GROQ_BASE_URL") ?? "https://api.groq.com/openai/v1";
var model = Environment.GetEnvironmentVariable("GROQ_MODEL") ?? "llama-3.3-70b-versatile";
var apiKey = Environment.GetEnvironmentVariable("GROQ_API_KEY") ?? "";
const int MaxSteps = 10;   // per agent run
const int MaxRounds = 2;   // worker -> reviewer rounds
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
const string Planner = "You are the PLANNER. Turn the goal into a numbered plan of at most 5 short steps " +
    "for a coding agent that can list, read and write files. Reply with the plan only.";
const string Worker = "You are the WORKER, a coding agent. Follow the approved plan using the tools. Read a file before " +
    "changing it. When done, stop calling tools and reply with a short report of what you changed.";
const string Reviewer = "You are the REVIEWER. Use the read-only tools to check the workspace against the goal. " +
    "Do not trust the worker's report: read the files. Reply with exactly 'APPROVED' if the goal is met, " +
    "otherwise 'CHANGES:' followed by a short list of what must change.";

var http = new HttpClient { Timeout = TimeSpan.FromSeconds(120) };
http.DefaultRequestHeaders.Add("Authorization", $"Bearer {apiKey}");
http.DefaultRequestHeaders.Add("User-Agent", "ai-android-lab/1.0");

// ---------- tools ----------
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
    // HUMAN CHECKPOINT: the agent proposes, a person decides
    Console.WriteLine($"\n--- WORKER wants to write {path} ---\n{content}\n--- end ---");
    Console.Write("Allow this write? [y/n] ");
    if (Console.ReadLine()?.Trim().ToLower() != "y")
        return "DENIED by the human reviewer. Do not retry the same change; explain or try another approach.";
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
    catch (Exception e) { return $"ERROR: {e.Message}"; }
}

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

var readTools = new JsonArray(
    Tool("list_files", "List all files in the workspace."),
    Tool("read_file", "Read a text file from the workspace.", ("path", "Relative path, e.g. CartCalculator.kt")));
var allTools = readTools.DeepClone().AsArray();
allTools.Add(Tool("write_file", "Create or overwrite a text file in the workspace.",
    ("path", "Relative path"), ("content", "The complete new file content")));

// ---------- model + agent loop (same loop as agent.cs, now reusable per role) ----------
JsonObject Chat(JsonArray messages, JsonArray? tools = null)
{
    var body = new JsonObject { ["model"] = model, ["messages"] = messages.DeepClone(), ["temperature"] = 0.2 };
    if (tools is { Count: > 0 }) body["tools"] = tools.DeepClone();
    var response = http.PostAsync($"{baseUrl}/chat/completions",
        new StringContent(body.ToJsonString(), Encoding.UTF8, "application/json")).Result;
    var text = response.Content.ReadAsStringAsync().Result;
    if (!response.IsSuccessStatusCode) throw new Exception($"API error {(int)response.StatusCode}: {text}");
    return JsonNode.Parse(text)!["choices"]![0]!["message"]!.AsObject();
}

JsonObject Msg(string role, string content) => new() { ["role"] = role, ["content"] = content };
string TextOf(JsonObject reply) => reply["content"]?.GetValue<string>() ?? "";

string RunAgent(string role, string system, string task, JsonArray tools)
{
    var allowed = tools.Select(t => t!["function"]!["name"]!.GetValue<string>()).ToHashSet();
    var messages = new JsonArray(Msg("system", system), Msg("user", task));
    for (var step = 1; step <= MaxSteps; step++)
    {
        var reply = Chat(messages, tools);
        var calls = reply["tool_calls"] as JsonArray ?? new JsonArray();
        var assistant = Msg("assistant", TextOf(reply));
        if (calls.Count > 0) assistant["tool_calls"] = calls.DeepClone();
        messages.Add(assistant);
        if (calls.Count == 0) return TextOf(reply);

        foreach (var call in calls)
        {
            var name = call!["function"]!["name"]!.GetValue<string>();
            var argText = call["function"]!["arguments"]?.GetValue<string>();
            var args = JsonNode.Parse(string.IsNullOrWhiteSpace(argText) ? "{}" : argText)!.AsObject();
            var result = allowed.Contains(name) ? RunTool(name, args) : $"ERROR: {name} is not allowed for {role}";
            var firstLine = result.Split('\n')[0];
            Console.WriteLine($"  [{role} {step}] {name}({args["path"]}) -> {firstLine[..Math.Min(60, firstLine.Length)]}");
            messages.Add(new JsonObject
            {
                ["role"] = "tool", ["tool_call_id"] = call["id"]!.GetValue<string>(), ["content"] = result,
            });
        }
    }
    return $"Stopped after {MaxSteps} steps without finishing.";
}

// ---------- the workflow ----------
Directory.CreateDirectory(workspace);
var seedFile = Path.Combine(workspace, "CartCalculator.kt");
if (!File.Exists(seedFile)) File.WriteAllText(seedFile, Seed);
var goal = args.Length > 0 ? string.Join(" ", args) : DefaultGoal;
Console.WriteLine($"Agentic AI ({model})\nGoal: {goal}\n");

// 1. PLANNER, then HUMAN CHECKPOINT on the plan
var feedback = "";
string plan;
while (true)
{
    var ask = goal + (feedback != "" ? $"\nHuman feedback on the last plan: {feedback}" : "");
    plan = TextOf(Chat(new JsonArray(Msg("system", Planner), Msg("user", ask))));
    Console.WriteLine($"[PLANNER]\n{plan}\n");
    Console.Write("Approve plan? [y = yes, n = stop, or type feedback] ");
    var answer = Console.ReadLine()?.Trim() ?? "n";
    if (answer.ToLower() == "y") break;
    if (answer.ToLower() == "n") { Console.WriteLine("Stopped by human."); return 0; }
    feedback = answer;
}

// 2. WORKER <-> REVIEWER rounds
var review = "";
for (var round = 1; round <= MaxRounds; round++)
{
    Console.WriteLine($"\n=== Round {round}: WORKER ===");
    var task = $"Goal: {goal}\n\nApproved plan:\n{plan}";
    if (review != "") task += $"\n\nThe reviewer asked for these changes:\n{review}";
    var report = RunAgent("worker", Worker, task, allTools);
    Console.WriteLine($"[WORKER report] {report}");

    Console.WriteLine($"\n=== Round {round}: REVIEWER ===");
    review = RunAgent("reviewer", Reviewer, $"Goal: {goal}\n\nWorker report: {report}", readTools);
    Console.WriteLine($"[REVIEWER] {review}");
    if (review.Trim().ToUpper().StartsWith("APPROVED"))
    {
        Console.WriteLine("\nDone: the reviewer approved the result.");
        return 0;
    }
}
Console.WriteLine($"\nNot approved after {MaxRounds} rounds. A human should take over from here.");
return 0;
