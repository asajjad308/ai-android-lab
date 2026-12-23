# Skills and subagents

Skills are `SKILL.md` files an agent loads when a task matches the skill's `description`. They hold a team's
repeatable workflows. Rules that apply to every task belong in `AGENTS.md` instead.

## Where they live

| Folder | Read by |
|---|---|
| `.claude/skills/<name>/SKILL.md` | Claude Code, Cursor |
| `.agent/skills/<name>/SKILL.md` | Antigravity, Android Studio |
| `.claude/agents/android-reviewer.md` | Claude Code (subagent) |
| `.agents/agents/android-reviewer.md` | Cursor, Antigravity (subagent) |
| `CLAUDE.md` | Claude Code. Contains only `@AGENTS.md` |

Both skill folders hold the same files. Keep them in sync when you edit a skill.

## The skills

| Skill | Use when | What it makes the agent do |
|---|---|---|
| `android-root-cause-fix` | Fixing any bug | Reproduce, explain the root cause and wait for your OK, write a failing test, then make the smallest fix |
| `android-viewmodel-tests` | Unit tests for a ViewModel, repository or use case | List cases first and wait for approval, then write JUnit + mockito-kotlin + coroutines-test tests |
| `compose-ui-journey-test` | UI test for a user journey | Write the journey as plain steps, add test tags, write a Compose test (Espresso for View screens) |
| `spec-from-ticket` | Starting a ticket or feature | Ask up to 5 questions, write `docs/specs/<ticket>.md` and a split into slices, before any code |
| `review-against-agents-md` | Before opening a PR | Review the diff against AGENTS.md and the spec, list problems by severity, fix nothing |
| `stitch-design-to-compose` | Building a screen from a Stitch export | Map the design to your theme and components, add previews, never copy Stitch's web code |

**Subagent `android-reviewer`**: reviews a branch (`git diff main...HEAD`) against AGENTS.md, tests and common
Android problems. Reports by severity with file:line. Never edits files.

## Install into an Android repo

From this repo's root:

```bash
TARGET=/path/to/your/android/repo
cp -r .claude .agent .agents CLAUDE.md "$TARGET"/
```

Then create `AGENTS.md` in the target repo with **Lab 1 · Prompt A** (in `prompts/PROMPTS.md`), review it and
commit everything. Every skill and the reviewer assume `AGENTS.md` exists.

Check it loaded:

- Claude Code: `/memory` shows CLAUDE.md, and asking "what skills do you have?" lists them.
- Cursor / Antigravity / Android Studio: see Lab 1b in the deck.

## Write a new skill

```markdown
---
name: android-flaky-test-fix
description: Use when a test passes and fails without code changes. Finds the source of flakiness before changing anything.
---

# Flaky test fix

1. Run the test 20 times and record pass/fail.
2. ...

## Never
- Add sleeps or retries to hide the problem.
```

- The `description` decides when the skill is used: start with "Use when …".
- Numbered steps, with a stop-and-wait point before any risky change.
- Only write a skill someone else on the team will reach for. Review skills in PRs like code.
- The deck's **Skills** panel can turn any copied prompt into a skill draft (History → "Make skill").
