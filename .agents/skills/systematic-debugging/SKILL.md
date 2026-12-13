---
name: systematic-debugging
description: Root-cause-first debugging protocol. Use whenever diagnosing a bug, failing test, production incident, or unexpected behavior before editing code.
---

# Systematic Debugging

> Never guess-and-patch. Fix the root cause once at the right layer.

## 1. Reproduce & Isolate
- Capture the exact failing symptom: error message, HTTP status/ProblemDetail, stack trace, or failing test command.
- Isolate whether the fault originates in input/contract, domain logic, persistence/transaction, concurrency, or environment/config.

## 2. Trace Callers & Data Flow
- Before editing a shared function or query, search (`grep`) every caller to see all assumptions and side effects.
- Inspect recent changes (`git log -n 5 -p <file>`) if this is a regression.
- Verify the actual runtime values/queries rather than assuming from method names.

## 3. Fix & Lock With Regression Test
- Form a single falsifiable root-cause hypothesis and confirm it against code or logs.
- Apply the minimal fix at the root cause (not a symptom-hiding `try/catch` or null-swallow).
- Add or update a focused regression test that fails before the fix and passes after.
- Run the regression test and closely related tests; report exact commands and outcomes.
