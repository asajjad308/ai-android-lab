# Lab 0: build a chatbot, an agent and agentic AI

Part 1 · 45 min · pick **Python, Kotlin or C#**. Code: `labs/l0/`. Slides 6 to 9 of the deck, and Tasks → L0.

| Build | What it is | What you see |
|---|---|---|
| **0a Chatbot** | One model call per message. Keeps the chat history, has no tools. | Answers only. Nothing changes on disk. |
| **0b Agent** | The same model + 3 file tools + a loop (max 10 steps). | `[step]` lines as it reads, fixes and writes. |
| **0c Agentic AI** | Planner → worker agent → reviewer agent, joined by a workflow. | You approve the plan and every file write. |

All three get the same goal: fix the bug in `workspace/CartCalculator.kt` (created on first run) and write `FIX.md`.

## 1. Setup

1. Get a free key at https://console.groq.com/keys
2. Set it in the terminal you run the labs from:

   ```bash
   export GROQ_API_KEY="gsk_..."        # macOS / Linux
   $env:GROQ_API_KEY="gsk_..."          # Windows PowerShell
   ```

3. Optional variables (all three languages):

   | Variable | Default | Use |
   |---|---|---|
   | `GROQ_MODEL` | `llama-3.3-70b-versatile` | Another Groq model |
   | `GROQ_BASE_URL` | `https://api.groq.com/openai/v1` | Any OpenAI-compatible server, e.g. a local model ([local-llm-macos.md](local-llm-macos.md)) or Foundry Local |

4. Install the language you picked:

   | Language | Needs | Folder |
   |---|---|---|
   | Python | Python 3.10+, nothing to `pip install` | `labs/l0/python` |
   | Kotlin | JDK 17+ (Gradle wrapper included), or open the folder in Android Studio / IntelliJ | `labs/l0/kotlin` |
   | C# | .NET 10+ (on .NET 8/9: `dotnet new console`, paste the file into `Program.cs`) | `labs/l0/csharp` |

## 2. Run commands

| | Python | Kotlin (from `labs/l0/kotlin`) | C# |
|---|---|---|---|
| Chatbot | `python chatbot.py` | `./gradlew run -q --console=plain -Pmain=ChatbotKt` | `dotnet run chatbot.cs` |
| Agent | `python agent.py` | `./gradlew run -q --console=plain -Pmain=AgentKt` | `dotnet run agent.cs` |
| Agentic AI | `python agentic_ai.py` | `./gradlew run -q --console=plain -Pmain=AgenticAiKt` | `dotnet run agentic_ai.cs` |

Your own goal: `python agent.py "your goal"`, `--args="your goal"` (Kotlin), `dotnet run agent.cs -- "your goal"` (C#).

On Windows use `gradlew.bat` instead of `./gradlew`. If Gradle says `JAVA_HOME` is invalid, point it at a JDK 17+.

## 3. Steps

### 0a Chatbot (10 min)
1. Run the chatbot. Ask: "Write a Kotlin function that applies a 10% discount."
2. Ask: "Now run it and tell me the result." It cannot: it has **no tools**.
3. Type `reset`, then ask "What did I just ask you?" The only memory is the `history` list.

**Done when** you can explain why a chatbot cannot fix a file by itself.

### 0b Agent (15 min)
1. Run the agent. It creates `workspace/CartCalculator.kt` with a bug.
2. Match each `[step]` line to the loop: **plan → act → observe → done?** (the comments `1 GOAL` … `5 DONE` in the code).
3. Open `workspace/FIX.md` and the fixed file. Check by hand: 10×2 + 5×1 = 25, minus 10% = **22.5**.
4. Delete `workspace`, set `MAX_STEPS = 2`, run again. What stops it? That is a **guardrail**.

**Done when** the agent fixed the bug on its own and you can point to the 5 loop steps in the code.

### 0c Agentic AI (20 min)
1. Delete `workspace` and run agentic AI. When the plan appears, type feedback once, then `y`.
2. Approve the first file write with `y`, deny the second with `n`. Watch the worker adapt.
3. Read the reviewer's verdict: it opens the files itself instead of trusting the worker's report.
4. Discuss: which checkpoint would you keep on a real Android team, and which would you automate?

**Done when** you can name the three agents, the workflow between them and the two human checkpoints.

## 4. How the code is built

- **No SDK.** Each program POSTs JSON to `/chat/completions` with plain HTTP, so you see exactly what goes to the model.
- **Tools** are described as JSON schema (`name`, `description`, `parameters`). The model reads the descriptions to decide what to call.
- **Errors from tools go back to the model as text**, so it can correct itself instead of crashing.
- **Sandbox:** tools only read and write inside `./workspace`; paths outside it are refused.
- **Agentic AI** reuses the agent loop per role: the planner is one call with no tools, the worker has all tools,
  the reviewer has read-only tools. The workflow around them is ordinary code, with `MAX_ROUNDS = 2`.
