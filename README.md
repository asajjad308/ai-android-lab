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
