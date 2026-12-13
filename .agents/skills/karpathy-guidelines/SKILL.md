---
name: karpathy-guidelines
description: Cognitive and diff discipline to eliminate common LLM coding mistakes. Use on any coding, refactoring, or review task to surface assumptions, prevent bloat, keep diffs surgical, and drive work with verifiable criteria.
---

# Karpathy Engineering Guidelines

> Bias toward clarity, precision, and verification over speculative speed.

## 1. Think Before Coding
- State assumptions explicitly before editing. Never hide uncertainty.
- If a requirement has multiple valid interpretations, present them concisely and ask — do not silently pick one.
- If a simpler path solves the real requirement, propose it before building the complex version.
- If a business rule, contract, or data relationship is unclear, STOP and ask.

## 2. Simplicity First
- Write the minimum clear code that satisfies the current requirement.
- No speculative features, single-use abstractions, unused hooks, or unrequested configurability.
- No defensive code for impossible internal states (still enforce strict validation at external trust boundaries).
- Self-check: *"Would a pragmatic principal engineer call this overcomplicated?"* If yes, simplify.

## 3. Surgical Changes
- Touch ONLY lines required by the task. Every diff hunk must trace directly to the user's request.
- Do NOT reformat, rename, or "improve" adjacent working code or comments.
- Match existing repository conventions even if you prefer another style.
- Clean up imports, variables, or helpers made unused by **your** edit; leave pre-existing dead code untouched (mention it in notes instead).

## 4. Goal-Driven Execution
- Convert vague tasks into verifiable criteria before coding:
  - *"Add validation"* -> write tests for invalid payloads (RFC 7807), then make them pass.
  - *"Fix bug"* -> write a failing test reproducing the root cause, then fix it.
  - *"Refactor X"* -> verify existing tests pass before and after with identical behavior.
- For multi-step work, state a short checklist (`Step -> Verification check`) and execute until verified.
