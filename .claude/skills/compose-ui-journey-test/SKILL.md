---
name: compose-ui-journey-test
description: Use when writing an instrumented UI test for a user journey in a Compose screen, or an Espresso test for a View-based screen.
---

# UI journey test

1. Write the journey as numbered plain-language steps and confirm them with the user.
2. Find nodes by test tag. Add missing `Modifier.testTag()` tags using the naming in AGENTS.md.
3. Use createAndroidComposeRule<MainActivity> with HiltAndroidRule (rule order 0 for Hilt).
4. For View-based screens, use Espresso with idling resources.
5. Wait with `waitUntil { condition }`, never Thread.sleep.
6. Run the test 3 times; report any flakiness.

## Never
- Find nodes by visible text that is translated.
- Depend on real network calls; use the fake API module.
