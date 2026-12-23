# AI Android Lab

Skills, subagents, prompts and lab code from the **AI Android Lab** workshop (`docs/AI Android Lab.html`).

## Layout

```
.claude/skills/<name>/SKILL.md   Skills for Claude Code
.agent/skills/<name>/SKILL.md    Same skills for Cursor, Antigravity, Android Studio
.claude/agents/android-reviewer.md   Review subagent (Claude Code)
.agents/agents/android-reviewer.md   Same subagent (Cursor, Antigravity)
CLAUDE.md                        "@AGENTS.md" so Claude Code loads AGENTS.md
prompts/PROMPTS.md               Every prompt from the workshop, grouped by lab
labs/l0/{python,kotlin,csharp}   Lab 0: chatbot → agent → agentic AI in three languages
labs/a0 … a7                     Agent build track code (Python)
labs/a0-kotlin                   Kotlin version of A0 (MCP server + Groq chatbot)
docs/AI Android Lab.html         The workshop deck
```

## Skills

| Skill | Use when |
|---|---|
| `android-root-cause-fix` | Fixing any bug: root cause, failing test, smallest fix |
| `android-viewmodel-tests` | Unit tests for a ViewModel, repository or use case |
| `compose-ui-journey-test` | Instrumented UI test for a Compose or View screen |
| `spec-from-ticket` | Starting a ticket: questions, then a spec before code |
| `review-against-agents-md` | Before a PR: review the diff against AGENTS.md |
| `stitch-design-to-compose` | Building a screen from a Stitch DESIGN.md + image |

## Using in an Android repo

Copy `.claude/`, `.agent/`, `.agents/` and `CLAUDE.md` to the repo root.
`AGENTS.md` is not included: it is project-specific. Generate it with **Lab 1 · Prompt A** in `prompts/PROMPTS.md`, review it, and commit it.

## Lab 0: chatbot → agent → agentic AI

The same three programs in Python, Kotlin and C#. They call any OpenAI-compatible
`/chat/completions` endpoint over plain HTTP (Groq by default), so no SDK is needed.

| | Python 3.10+ | Kotlin (JDK 17+), in `labs/l0/kotlin` | C# (.NET 10+) |
|---|---|---|---|
| Chatbot | `python chatbot.py` | `./gradlew run -q --console=plain -Pmain=ChatbotKt` | `dotnet run chatbot.cs` |
| Agent | `python agent.py` | `./gradlew run -q --console=plain -Pmain=AgentKt` | `dotnet run agent.cs` |
| Agentic AI | `python agentic_ai.py` | `./gradlew run -q --console=plain -Pmain=AgenticAiKt` | `dotnet run agentic_ai.cs` |

Set `GROQ_API_KEY` (free at console.groq.com/keys). Optional: `GROQ_MODEL`, and `GROQ_BASE_URL` for
another OpenAI-compatible server such as Foundry Local. The agent and agentic AI versions only read and
write files in `./workspace`, where they create a buggy `CartCalculator.kt` to fix.
