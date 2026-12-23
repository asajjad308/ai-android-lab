---
name: spec-from-ticket
description: Use when starting a new ticket or feature. Asks clarifying questions and writes a spec before any code.
---

# Spec from ticket

1. Read the ticket and the related modules.
2. Ask the user up to 5 questions about behaviour and edge cases. Wait for answers.
3. Write docs/specs/<ticket>.md with: goal, acceptance criteria, data changes, screens affected, tests needed, out of scope.
4. Propose how to split the work into slices that can be reviewed separately (data, ViewModel, UI).
5. Do not write production code until the user approves the spec.
