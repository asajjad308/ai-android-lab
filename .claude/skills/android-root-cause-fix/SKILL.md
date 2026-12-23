---
name: android-root-cause-fix
description: Use when fixing any bug in the Android app. Find the root cause first, prove it with a failing test, then apply the smallest fix.
---

# Root-cause bug fix

1. Reproduce from the report. Collect the stack trace, Logcat and exact steps.
2. Find the root cause. Explain it in under 10 lines with file and line numbers.
3. Stop and wait for the user to agree with the diagnosis before editing files.
4. Write a failing test for that cause: JUnit for logic, Compose test or Espresso for UI. Run it and show it fails.
5. Make the smallest change that makes the test pass. No unrelated refactors.
6. Run `./gradlew :<module>:test` and report the result.

## Never
- Catch and ignore an exception to make a crash go away.
- Round or format values in the UI to hide a calculation error.
- Change more than one module unless the user approves.
