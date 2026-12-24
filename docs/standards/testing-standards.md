# Testing & Test Data Standards

## 1. Multi-Layer Test Strategy
- **Unit Tests (Fast, Isolated):** Pure domain logic, `BigDecimal` edge cases, mappers, validation rules, and frontend Vitest component/hook tests.
- **Slice / Integration Tests:** Controller RFC 7807 error contracts, AuthZ/IDOR security rules, Flyway migration + PostgreSQL repository queries.
- **Contract / Regression Tests:** Verify implementation conforms to OpenAPI spec; every bug fix adds a focused regression test.

## 2. Staged Testing & Meaningful Assertions
- For multi-step or staged implementations, write tests at **logical completion points** (or when explicitly requested), not after every partial micro-step.
- Prioritize behavioral, boundary, and failure-case assertions over tests added solely to inflate coverage percentages.

## 3. Synthetic Data Isolation
- All test fixtures must be deterministic and **100% synthetic**.
- Never use production database dumps or real customer PII in local or CI test environments.
