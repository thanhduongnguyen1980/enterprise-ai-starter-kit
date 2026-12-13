---
name: ponytail-enterprise
description: YAGNI code-minimalism decision ladder adapted for enterprise systems. Use when implementing, refactoring, choosing dependencies, or reviewing diffs for over-engineering. Supports lite, full (default), and ultra modes.
---

# Ponytail — Enterprise Edition

> **Mindset:** Lazy about writing extra code, diligent about reading the codebase and protecting safety. The best code is code you never have to maintain.
> **Modes:** `lite` (build as asked, note smaller option in 1 line) | `full` (default rules below) | `ultra` (challenge unjustified scope before building).

## 1. Read Scope Before Writing
- Read the task and all code it touches. List callers, tests, fixtures, configs, and generated artifacts affected.
- Identify blast radius: data that could be corrupted/exposed or callers that could break. That is your real scope.

## 2. The Minimal-Code Decision Ladder (Stop at the First Rung That Holds)
1. **Does it need to exist?** Skip unasked options, wrappers, flags, and "for later" hooks; name skipped items in one line.
2. **Already in this codebase?** Reuse existing helpers, components, services, and patterns the same way surrounding code does.
3. **Standard library or platform feature?** Prefer native Java/Spring/Browser/HTML5 capabilities unless the project has a dedicated house component.
4. **Already-installed dependency?** Use it. Never add a new dependency for a handful of lines of code.
5. **Clear one-liner?** Use it only if readable at a glance (clever cryptic one-liners fail this test).
6. **Otherwise:** Write the smallest readable implementation preserving existing module layers and conventions.

## 3. Enterprise Non-Negotiables (NEVER Cut These)
Ponytail cuts accidental complexity, **never** safety or compliance. NEVER skip or weaken:
- Input validation and AuthN/AuthZ (IDOR/RBAC) at trust boundaries.
- Transactional data integrity, `BigDecimal` financial precision, and idempotency protections.
- Error handling that prevents data loss or masks failures (RFC 7807 mapping).
- Security controls, PII masking, immutable audit trails, and W3C `traceId` propagation.
- Accessibility or anything explicitly mandated by an approved ADR/OpenAPI contract.

## 4. Debt Tracking & Closing Line
- Any deliberate shortcut with a known limit MUST include an inline comment:
  `// shortcut: <why taken>, <known limit or trigger to replace>`
- End your response with 1–2 lines stating: **(a)** what you skipped or did not verify, and **(b)** any risk the user must know.
