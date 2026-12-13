# Testing & Test Data Standards

## 1. Multi-Layer Test Strategy
- **Unit Tests (Fast, Isolated):** Pure domain logic, `BigDecimal` edge cases, mappers, validation rules, and frontend Vitest component/hook tests.
- **Slice / Integration Tests:** Controller RFC 7807 error contracts, AuthZ/IDOR security rules, Flyway migration + PostgreSQL repository queries.
- **Contract / Regression Tests:** Verify implementation conforms to OpenAPI spec; every bug fix adds a focused regression test.

## 2. Synthetic Data Isolation
- All test fixtures must be deterministic and **100% synthetic**.
- Never use production database dumps or real customer PII in local or CI test environments.
