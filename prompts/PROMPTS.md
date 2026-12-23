# Prompt library

All prompts from the AI Android Lab workshop, grouped by lab.

## Template

### Fill-in template

<!-- id: template -->

```text
Goal: [what should be true when you're done, and why]
Context: [module, files, ticket, logs or screenshot]
Constraints: follow AGENTS.md; no new dependencies; don't touch [area]
Plan: show me your plan first and wait for my OK
Output: [diff / test file / spec / review list]
Done means: [./gradlew ... passes, lint clean, screenshot from emulator]
```

## Lab 1

### Prompt A · draft AGENTS.md

<!-- id: lab1-a -->

```text
Read settings.gradle.kts, every build.gradle.kts and 3 typical files per layer.

Draft AGENTS.md in the repo root, max 40 lines: architecture, module boundaries, naming, DI, UI state, test tags, test conventions, and a "Never" list.

Only write rules you can see in the code. List anything unclear as questions at the end.
```

### Prompt C · check what's loaded

<!-- id: lab1-c -->

```text
Which rules files and skills are loaded for this repo? Quote one rule from each file and list the skills. Don't change files.
```

### Prompt B · test, no hints

<!-- id: lab1-b -->

```text
Add an empty state to CartScreen.
```

## Lab 2

### Prompt A · diagnose

<!-- id: lab2-a -->

```text
Bug: cart total is wrong when an item has a discount.
Steps: add "Blue Mug" (€12.00, 10% off) twice.
Expected €21.60, shown €21.599999.

Find the root cause. Explain it in under 10 lines with file and line numbers.
Do not edit any files yet.
```

### Prompt B · prove and fix

<!-- id: lab2-b -->

```text
Write a JUnit test that fails because of this root cause, and run it to show it fails.
Then make the smallest change that makes it pass. No refactors, no UI rounding.
```

## Lab 3

### Sample prompt

<!-- id: lab3 -->

```text
Write unit tests for CartViewModel.

First list the test cases (happy path, empty, error, boundary) and wait for my OK.

Then: JUnit 4, mockito-kotlin, kotlinx-coroutines-test with MainDispatcherRule from core/testing. Mock only CartRepository. Names: given_when_then.

Run the tests and show the result.
```

## Lab 4

### Sample prompt

<!-- id: lab4 -->

```text
Write an instrumented Compose UI test for this journey:
1. Open catalog, tap "Blue Mug", tap Add to cart.
2. Badge shows 1. Open cart.
3. Remove the item. Go back.
4. Badge is hidden.

Use createAndroidComposeRule<MainActivity> with HiltAndroidRule. Find nodes by test tag; add tags where missing. No Thread.sleep: use waitUntil with a condition.
```

## Lab 5

### Spec prompt

<!-- id: lab5-spec -->

```text
Ticket SHOP-12: users can move a cart item to "Saved for later" and back.

Before any code: ask me up to 5 questions about behaviour and edge cases. Then write docs/specs/shop-12.md with acceptance criteria, data changes, screens affected and tests needed.

Follow AGENTS.md.
```

### Review prompt

<!-- id: lab5-review -->

```text
Review the diff on this branch against AGENTS.md and docs/specs/shop-12.md. List problems by severity with file and line. Don't fix anything.
```

## Lab 6

### Prompt A · Stitch

<!-- id: lab6-a -->

```text
Android screen "Saved for later" for ShopLite: list of cards with product image, name, price, "Move to cart" button. Empty state with a friendly illustration. Material 3, 16dp rounded cards, light and dark.
```

### Prompt B · Claude Code

<!-- id: lab6-b -->

```text
Build SavedScreen in feature/cart to match docs/design/saved.png and DESIGN.md. Use our theme and existing components; don't copy Stitch's exported code. Add @Preview for light, dark and empty.
```

## Lab 7

### Prompt A · image

<!-- id: lab7-a -->

```text
Flat vector illustration of an empty shopping bag with a small bookmark, 2 colours: #157347 and #DFF5E8, no text, transparent background, simple shapes suitable for an Android vector drawable.
```

### Prompt B · video

<!-- id: lab7-b -->

```text
8-second vertical clip: phone screen moves from catalog to cart to "Saved for later", smooth transitions, light background, no text overlay.
```

## Lab 8

### Sample prompt

<!-- id: lab8 -->

```text
Android app "Stock Count" for shop staff.
Scan or type a product code, adjust the count with + and −, see a list of today's counts, and export them as CSV.

Large touch targets, works one-handed, Material 3, light and dark.
```

## Skills

### Ask the agent to write it

<!-- id: skill-from-history -->

```text
Turn the steps we just followed into a Claude Code skill.
Write .claude/skills/[name]/SKILL.md with front matter (name, description saying when to use it) and numbered steps, then copy it to .agent/skills/[name]/SKILL.md.
Keep it under 40 lines. Include a "Never" list from mistakes we hit today.
```

## Part 3

### Agent design canvas

<!-- id: p3-canvas -->

```text
Help me design an automation for our Android team. Ask me questions until each section is clear, then write it up.

Pain point: [what wastes time today, how often]
Trigger: [manual command / PR opened / nightly / new crash]
Inputs: [files, logs, APIs]
Steps: [list them; mark which are fixed (workflow) and which need judgement (agent)]
Tools needed: [read repo, run Gradle, Jira, GitHub, Crashlytics...]
Human checkpoints: [where it must stop and ask]
Output: [PR, ticket, message, report]
How we'll know it works: [3 test cases with expected output]
Risks: [data it must never send, actions it must never take]
```

### Scaffold prompt · Claude Code

<!-- id: p3-agent -->

```text
Using LangChain create_agent (like the Part 1 example), build an agent for this step of our design canvas: [paste the step].

Tools (Python functions with docstrings): [e.g. read_file, list_changed_files, run_gradle_task]. Read-only unless I say otherwise; anything that writes must ask for confirmation first.

Add a main() that runs our 3 test cases from tests/cases.json and prints each result, the tool calls made, and the time taken.
```

### Prompt · turn it into a skill

<!-- id: p3-skill -->

```text
Write .claude/skills/[name]/SKILL.md for the workflow in this folder, and copy it to .agent/skills/[name]/SKILL.md. Description: when a teammate should use it. Steps: how to run it, what inputs it needs, how to check the output, and a "Never" list. Under 40 lines.
```

## Snippets

### New ticket

<!-- id: snip-ticket -->

```text
Ask me up to 5 questions, then write a spec with acceptance criteria. No code yet.
```

### Any bug

<!-- id: snip-bug -->

```text
Find the root cause with file and line. Explain in under 10 lines. Don't edit files.
```

### Before the fix

<!-- id: snip-fix -->

```text
Write a test that fails for this cause. Then make the smallest change that passes it.
```

### Tests

<!-- id: snip-tests -->

```text
List test cases first and wait for my OK. Mock only at system edges.
```

### Bigger change

<!-- id: snip-plan -->

```text
Show me a plan, split into slices I can review separately. Wait for my OK.
```

### Before the PR

<!-- id: snip-review -->

```text
Review this diff against AGENTS.md. List problems by severity. Don't fix them.
```
