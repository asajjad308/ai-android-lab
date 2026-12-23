---
name: review-against-agents-md
description: Use before opening a pull request. Reviews the branch diff against AGENTS.md and the spec, without fixing anything.
---

# Review against our rules

1. Get the diff of this branch against main.
2. Check it against AGENTS.md and any spec in docs/specs/.
3. List problems by severity (blocker, major, minor) with file and line.
4. Check: tests added for new logic, no hard-coded colours or strings, no new dependencies, no secrets.
5. Do not edit files. The author decides what to fix.
