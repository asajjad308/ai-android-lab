// Lab 0a · CHATBOT (C#)
// A chatbot answers once per message. It remembers the conversation, but it cannot act.
//
// Needs: .NET 10+ (no NuGet packages). Key: https://console.groq.com/keys -> set GROQ_API_KEY
// Run:   dotnet run chatbot.cs
//        (.NET 8/9: dotnet new console -n Chatbot, paste this file into Program.cs, dotnet run)
using System.Text;
using System.Text.Json.Nodes;

var baseUrl = Environment.GetEnvironmentVariable("GROQ_BASE_URL") ?? "https://api.groq.com/openai/v1";
var model = Environment.GetEnvironmentVariable("GROQ_MODEL") ?? "llama-3.3-70b-versatile";
var apiKey = Environment.GetEnvironmentVariable("GROQ_API_KEY") ?? "";
if (apiKey == "") { Console.Error.WriteLine("Set GROQ_API_KEY first (https://console.groq.com/keys)."); return 1; }

var http = new HttpClient { Timeout = TimeSpan.FromSeconds(120) };
http.DefaultRequestHeaders.Add("Authorization", $"Bearer {apiKey}");
http.DefaultRequestHeaders.Add("User-Agent", "ai-android-lab/1.0");

// Send the whole conversation to the model and return its reply text.
string Chat(JsonArray messages)
{
    var body = new JsonObject { ["model"] = model, ["messages"] = messages.DeepClone(), ["temperature"] = 0.3 };
    var response = http.PostAsync($"{baseUrl}/chat/completions",
        new StringContent(body.ToJsonString(), Encoding.UTF8, "application/json")).Result;
    var text = response.Content.ReadAsStringAsync().Result;
    if (!response.IsSuccessStatusCode) throw new Exception($"API error {(int)response.StatusCode}: {text}");
    return JsonNode.Parse(text)!["choices"]![0]!["message"]!["content"]?.GetValue<string>() ?? "";
}

JsonObject Msg(string role, string content) => new() { ["role"] = role, ["content"] = content };

var history = new JsonArray { Msg("system", "You are a helpful, concise assistant for an Android development team.") };
Console.WriteLine($"Chatbot ({model}). Type 'reset' to clear memory, 'exit' to quit.\n");

while (true)
{
    Console.Write("You: ");
    var user = Console.ReadLine()?.Trim();
    if (user is null || user.ToLower() is "exit" or "quit") break;
    if (user.ToLower() == "reset")
    {
        while (history.Count > 1) history.RemoveAt(1);
        Console.WriteLine("(memory cleared)\n");
        continue;
    }
    if (user == "") continue;

    history.Add(Msg("user", user));
    var reply = Chat(history);   // one question in, one answer out. No tools, no loop.
    history.Add(Msg("assistant", reply));
    Console.WriteLine($"Bot: {reply}\n");
}
return 0;
