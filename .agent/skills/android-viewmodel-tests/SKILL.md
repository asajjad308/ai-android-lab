---
name: android-viewmodel-tests
description: Use when writing unit tests for a ViewModel, repository or use case. Lists cases first, then writes JUnit and Mockito tests.
---

# ViewModel unit tests

1. Read the class under test and its dependencies.
2. List test cases first: happy path, empty, error, boundary, cancellation. Wait for the user to approve the list.
3. Write tests with JUnit 4, mockito-kotlin and kotlinx-coroutines-test. Use MainDispatcherRule from core/testing.
4. Mock only system edges (repositories, APIs). Use real objects and fixtures for our own logic.
5. One behaviour per test. Name tests given_when_then.
6. Run the tests and show the output.
7. Tell the user which tests would fail if the main calculation broke.

## Never
- Assert on private state or call order that does not matter.
- Use Thread.sleep or real dispatchers.
