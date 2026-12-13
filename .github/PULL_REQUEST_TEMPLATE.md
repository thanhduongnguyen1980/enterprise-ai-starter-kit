## Summary
- **Task / Ticket ID:**
- **Type:** Feature / Bugfix / Refactor / Architecture / Docs
- **What changed & why (1-3 bullets):**

## Architecture & Contract Alignment
- [ ] Matches approved ADR / OpenAPI contract (or links to proposed ADR: `docs/architecture/adr/...`)
- [ ] No breaking changes to existing API contracts or applied DB migrations
- [ ] No unapproved third-party dependencies added

## Engineering & Security Checks
- [ ] Trust-boundary validation, authorization (IDOR/RBAC), and PII masking verified
- [ ] Structured logging with `traceId` propagation (no secrets/PII in logs, no high-cardinality metric labels)
- [ ] Ponytail / Karpathy check: smallest working diff, no speculative abstractions or unrelated refactors
- [ ] Any deferred shortcut is tagged with `shortcut: <reason>, <limit>` and listed below

## Verification Evidence (Exact Commands & Output)
```text
# Paste exact build/test commands run and pass/fail summary
```

## Documentation Sync
- [ ] Updated affected SSOT docs in `docs/`
- [ ] No documentation update required (Reason: ...)

## Skipped Checks & Known Risks
- **Skipped:**
- **Risks / Follow-ups:**
