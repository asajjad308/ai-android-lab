# Getting more out of Claude Code (and the other agents)

The biggest gains come from three things: **context** about your project, **saved workflows**, and **access**
to your tools.

## 1. Write AGENTS.md (biggest win)

`CLAUDE.md` contains `@AGENTS.md`, so Claude Code reads AGENTS.md at the start of every session. Cursor,
Antigravity and Android Studio read it too. Put in it: architecture and module boundaries, naming, DI, UI state
pattern, test tags and conventions, how to build and test (`./gradlew ...`), and a **Never** list.

Create it with **Lab 1 · Prompt A** (`prompts/PROMPTS.md`) on your real repo, review it, keep it under ~40 lines.

## 2. Turn repeated work into skills

Every time you explain the same process twice, make it a skill (see [skills-and-agents.md](skills-and-agents.md)).
Good candidates: release checklist, crash triage, PR description format, migration steps.

## 3. Connect your tools

| Tool | How | Then the agent can |
|---|---|---|
| GitHub | `gh auth login`, or reconnect the GitHub connector with `/mcp` | Create repos, open PRs, read issues and CI |
| JDK | Set `JAVA_HOME` to a working JDK 17+ | Build and test Android and Kotlin projects itself |
| Model keys | `GROQ_API_KEY`, `ANTHROPIC_API_KEY`, or a local model ([local-llm-macos.md](local-llm-macos.md)) | Run the lab programs for real |
| Slack, Drive, Linear, Notion, Figma | Connect them in claude.ai connector settings | Read tickets, designs and docs directly |
| Your own tools | An MCP server ([mcp-servers.md](mcp-servers.md)) | Call your internal APIs |

## 4. Fewer permission prompts

Allow safe commands you approve often (for example `./gradlew test`, `git status`) in `.claude/settings.json`.
In Claude Code, `/fewer-permission-prompts` suggests a list from your past sessions.

## 5. Hooks for rules that must always run

For "always run ktlint after a Kotlin edit" or "never touch `local.properties`", configure a hook in
`.claude/settings.json`. Hooks are run by Claude Code itself, so they never get forgotten.

## 6. Memory

Say "remember that …" for lasting facts and preferences ("we use Hilt, not Koin", "PRs need a screenshot").
Claude Code saves them and uses them in later sessions.

## 7. Work habits that help

- Ask for a **plan first** and approve it before edits (plan mode, or "show me your plan and wait").
- Give a **"done means"**: the exact command that must pass (`./gradlew :feature:cart:test`).
- One task per session; start fresh sessions for unrelated work.
- Review every diff. Agents are fast, not always right.
