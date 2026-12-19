# MVP Execution Plan — Treasury FX Engine (TFX)

**Document Governance Metadata**
- **Status:** `Approved`
- **Classification:** `Internal`
- **Version:** `1.0`
- **Date:** `2026-12-19`
- **Owner:** `Principal Software Architect / Technical Delivery Lead`
- **Governance:** Per `framework/FRAMEWORK-GOVERNANCE.md` (Tier 1 universal entrypoint)

---

## 1. Overview

This plan synthesizes the approved architecture (ADR-0001 through ADR-0008), business requirements (`fx-spot-brd.md`), security governance (`ADR-0007`, RBAC catalog), and current implementation state (`SESSION_HANDOFF.md`) into an actionable, phased delivery roadmap. The project has completed MVP 0 through MVP 3 (Auth, Dynamic RBAC, Reference Data, FX Spot Deals) with 121/121 backend tests and 40/40 frontend tests passing on branch `fix/audit-p0-remediation`. The immediate next phase is **Batch 2** — High/Medium remediation fixes and regression tests — followed by **Batch 3** (documentation sync), then **Wave 2B** (Pre-Trade Limit Engine), **Wave 3** (Outbox Relay + Settlement), and subsequent waves.

---

## 2. Types

No new type definitions required for Batch 2. All types are defined in:
- **Backend:** `backend/src/main/java/com/enterprise/tfx/*/domain/*.java` (enums, entities, value objects)
- **Frontend:** `frontend/src/features/*/types.ts` (TypeScript interfaces mirroring OpenAPI `tfx-v1.yaml` components)
- **OpenAPI Contract:** `docs/architecture/openapi/tfx-v1.yaml` (36 endpoints, 39 `errorCode`s, SSOT)

Batch 2 modifies **behavior only** — no new DTOs, enums, or schema changes.

---

## 3. Files

### 3.1 New Files (Batch 2)
| Path | Purpose |
|------|---------|
| `backend/src/test/java/com/enterprise/tfx/fxdeal/application/FxDealCommandServiceApproveTest.java` | Regression test for FEAT-001 (Maker-Swap + RefData re-validation) |
| `backend/src/test/java/com/enterprise/tfx/auth/application/AuthServiceLockoutTest.java` | Regression test for FEAT-002 (brute-force lockout refresh loop) |
| `backend/src/test/java/com/enterprise/tfx/auth/domain/UserEntityResolveRolesTest.java` | Regression test for FEAT-003 (PESSIMISTIC_READ, AUDITOR floor, inactive filter) |
| `backend/src/test/java/com/enterprise/tfx/referencedata/infrastructure/HolidayCalendarRepositoryImplTest.java` | Regression test for FEAT-004 (JPQL NULL fix) |
| `backend/src/test/java/com/enterprise/tfx/referencedata/infrastructure/CounterpartyRepositoryImplTest.java` | Regression test for FEAT-004 (JPQL NULL fix) |
| `backend/src/test/java/com/enterprise/tfx/fxdeal/domain/FxCalculatorPrecisionTest.java` | Regression test for FEAT-004 (NUMERIC(19,4) cap) |
| `backend/src/test/java/com/enterprise/tfx/common/api/GlobalExceptionHandlerExtendedTest.java` | Regression test for FEAT-005 (404/405/415 handling) |
| `backend/src/test/java/com/enterprise/tfx/common/observability/MaskingUtilsCollectionTest.java` | Regression test for FEAT-006 (Collection masking) |
| `backend/src/test/java/com/enterprise/tfx/fxdeal/domain/StpPolicyEvaluatorCeilingTest.java` | Regression test for FEAT-007 (CEILING rounding) |

### 3.2 Modified Files (Batch 2)
| Path | Change Description |
|------|-------------------|
| `backend/src/main/java/com/enterprise/tfx/fxdeal/application/FxDealCommandService.java` | FEAT-001: Set `updatedBy` to checker on approve; re-validate currency pair, holiday, rate tolerance at approval |
| `backend/src/main/java/com/enterprise/tfx/auth/application/AuthService.java` | FEAT-002: Fix lockout status refresh loop; ensure proper unlock after 15m |
| `backend/src/main/java/com/enterprise/tfx/auth/domain/UserEntity.java` | FEAT-003: Add `PESSIMISTIC_READ` lock in `resolveRoleCodes()`, filter inactive roles, `AUDITOR_REQUIRED_FLOOR` |
| `backend/src/main/java/com/enterprise/tfx/auth/domain/RoleEntity.java` | FEAT-003: Add `isActive()` helper; ensure `AUDITOR` read-only invariant |
| `backend/src/main/java/com/enterprise/tfx/referencedata/infrastructure/HolidayCalendarRepositoryImpl.java` | FEAT-004: Rewrite JPQL to use `CASE WHEN :param IS NULL` pattern |
| `backend/src/main/java/com/enterprise/tfx/referencedata/infrastructure/CounterpartyRepositoryImpl.java` | FEAT-004: Rewrite JPQL to use `CASE WHEN :param IS NULL` pattern |
| `backend/src/main/java/com/enterprise/tfx/fxdeal/domain/FxCalculator.java` | FEAT-004: Enforce `NUMERIC(19,4)` max digits via `MathContext` / validation |
| `backend/src/main/java/com/enterprise/tfx/fxdeal/api/*Request.java` (DTOs) | FEAT-004: Add `@Digits(integer=15, fraction=4)` on monetary amount fields |
| `backend/src/main/java/com/enterprise/tfx/common/api/GlobalExceptionHandler.java` | FEAT-005: Add handlers for `NoHandlerFoundException`, `HttpRequestMethodNotSupportedException`, `HttpMediaTypeNotSupportedException` |
| `backend/src/main/java/com/enterprise/tfx/common/observability/MaskingUtils.java` | FEAT-006: Add `maskCollection(Collection<String>)` and integrate in `sanitizeAuditMetadata` |
| `backend/src/main/java/com/enterprise/tfx/fxdeal/domain/StpPolicyEvaluator.java` | FEAT-007: Change `RoundingMode.HALF_UP` to `RoundingMode.CEILING` in threshold comparison |
| `frontend/src/features/auth/api/authApi.ts` | FEAT-008: Remove `skipAuthRefresh: true` from `logoutAllApi`/`changePasswordApi`; fix error handling |
| `frontend/src/features/auth/context/AuthProvider.tsx` | FEAT-008, 009: Fix `logoutAll` success notice; add auth-epoch guard & stale-token check |
| `frontend/src/api/client.ts` | FEAT-009: Add auth-epoch interceptor; force re-auth on epoch change |
| `frontend/src/features/auth/components/*.tsx` (UserManagementPanel, UserRolesTab, etc.) | FEAT-010: Replace `canAdmin` with granular `hasAuthority('USER_READ')`, `SESSION_GLOBAL_READ`, `AUDIT_READ` |
| `frontend/src/features/fxdeals/components/FxDealDetailDrawer.tsx` | FEAT-011: Add `useIdempotencyKey` hook; persist UUIDv4 per action; include header on mutating calls |
| `frontend/src/features/referencedata/api/useReferenceData.ts` | FEAT-012: Fix query key stability; remove stale `useEffect` dependencies causing 6x reload |
| `frontend/src/hooks/useNavigationPermissions.ts` → `frontend/src/routes/useNavigationPermissions.ts` | FEAT-013: Move hook to `routes/`; update imports |
| `frontend/src/routes/AppRoutes.tsx` | FEAT-013: Complete lazy-loaded routes with permission guards |
| `frontend/src/features/auth/components/LoginForm.tsx` | FEAT-014: Restore "Treasury FX Engine" branding |
| `frontend/src/features/auth/components/SessionPanel.tsx` | FEAT-014: Update stale banner text |

### 3.3 Configuration Updates
| Path | Change |
|------|--------|
| `backend/pom.xml` | Add Testcontainers PostgreSQL dependency (test scope) — **pending RSK-01 approval** |
| `docs/project-context/mvp-execution-plan.md` | This document (created) |

---

## 4. Functions

### 4.1 Modified Functions (Backend)
| Function | File | Required Changes |
|----------|------|------------------|
| `FxDealCommandService.approveDeal()` | `FxDealCommandService.java` | Set `deal.setUpdatedBy(checkerUserId)`; re-call `ReferenceDataQueryService.validateCurrencyPairActive()`, `BusinessDayCalculator.isBusinessDay()`, `FxCalculator.validateRateTolerance()` before transition to `BOOKED` |
| `AuthService.authenticate()` | `AuthService.java` | Fix lockout loop: cache `lockedUntilUtc` check; avoid repeated `UserRepository.save()` on already-locked status; ensure `failedLoginAttempts` reset on successful login after lockout expiry |
| `UserEntity.resolveRoleCodes()` | `UserEntity.java` | Add `@Lock(LockModeType.PESSIMISTIC_READ)` on role fetch; filter `role.isActive()`; enforce `AUDITOR_REQUIRED_FLOOR` (if `AUDITOR` in roles, strip all write permissions) |
| `HolidayCalendarRepositoryImpl.findAll()` / `CounterpartyRepositoryImpl.findAll()` | `*RepositoryImpl.java` | Replace `WHERE (:currencyCode IS NULL OR currency_code = :currencyCode)` with `WHERE (CASE WHEN :currencyCode IS NULL THEN 1=1 ELSE currency_code = :currencyCode END)` |
| `FxCalculator.calculateQuoteAmount()` / `validateRateTolerance()` | `FxCalculator.java` | Use `MathContext(19, RoundingMode.HALF_UP)` for intermediate; enforce output `setScale(4, RoundingMode.HALF_UP)`; validate input precision ≤ 4 decimals |
| `GlobalExceptionHandler.handleNoHandlerFound()` / `handleMethodNotAllowed()` / `handleMediaTypeNotSupported()` | `GlobalExceptionHandler.java` | New methods mapping to `RESOURCE_NOT_FOUND` (404), `METHOD_NOT_ALLOWED` (405), `UNSUPPORTED_MEDIA_TYPE` (415) with RFC 7807 payload |
| `MaskingUtils.maskCollection()` | `MaskingUtils.java` | New static method: `maskCollection(Collection<String>) -> List<String>` masking each element; integrate into `sanitizeAuditMetadata()` |
| `StpPolicyEvaluator.evaluate()` | `StpPolicyEvaluator.java` | Change `dealAmount.compareTo(stpMaxAmount) <= 0` to use `dealAmount.setScale(0, RoundingMode.CEILING).compareTo(stpMaxAmount.setScale(0, RoundingMode.CEILING)) <= 0` |

### 4.2 Modified Functions (Frontend)
| Function | File | Required Changes |
|----------|------|------------------|
| `logoutAllApi`, `changePasswordApi` | `authApi.ts` | Remove `skipAuthRefresh: true`; ensure error response handling |
| `AuthProvider.handleLogoutAll()` | `AuthProvider.tsx` | Show success notice only on true 204; clear auth state immediately |
| `client.ts` interceptor | `client.ts` | Add `authEpoch` header check; on 401 with `AUTH_TOKEN_EXPIRED` + epoch mismatch → force logout |
| `useNavigationPermissions()` | `routes/useNavigationPermissions.ts` | Move from `hooks/`; export for `AppRoutes.tsx` |
| `FxDealDetailDrawer.useIdempotencyKey()` | `FxDealDetailDrawer.tsx` | New hook generating UUIDv4 per submit/approve/reject/cancel; store in component state |
| `useReferenceData()` | `useReferenceData.ts` | Stabilize query keys; remove `useEffect` with `refetch` causing loop |

---


### 5.1 Modified Classes (Backend)
| Class | File | Key Modifications |
|-------|------|-------------------|
| `FxDealCommandService` | `FxDealCommandService.java` | FEAT-001: approveDeal logic |
| `AuthService` | `AuthService.java` | FEAT-002: authenticate lockout fix |
| `UserEntity` | `UserEntity.java` | FEAT-003: resolveRoleCodes with PESSIMISTIC_READ |
| `RoleEntity` | `RoleEntity.java` | FEAT-003: isActive(), AUDITOR invariant |
| `HolidayCalendarRepositoryImpl` | `HolidayCalendarRepositoryImpl.java` | FEAT-004: JPQL NULL fix |
| `CounterpartyRepositoryImpl` | `CounterpartyRepositoryImpl.java` | FEAT-004: JPQL NULL fix |
| `FxCalculator` | `FxCalculator.java` | FEAT-004: Precision capping |
| `GlobalExceptionHandler` | `GlobalExceptionHandler.java` | FEAT-005: 404/405/415 handlers |
| `MaskingUtils` | `MaskingUtils.java` | FEAT-006: maskCollection() |
| `StpPolicyEvaluator` | `StpPolicyEvaluator.java` | FEAT-007: CEILING rounding |

### 5.2 Modified Classes (Frontend)
| Class/Component | File | Key Modifications |
|-----------------|------|-------------------|
| `AuthProvider` | `AuthProvider.tsx` | FEAT-008, 009: logoutAll fix, auth-epoch guard |
| `authApi` functions | `authApi.ts` | FEAT-008: skipAuthRefresh removal |
| `ApiClient` interceptor | `client.ts` | FEAT-009: epoch-based stale token detection |
| Permission-gated components | `UserManagementPanel.tsx`, `UserRolesTab.tsx`, `AuditEventsTable.tsx`, etc. | FEAT-010: Granular `hasAuthority` checks |
| `FxDealDetailDrawer` | `FxDealDetailDrawer.tsx` | FEAT-011: Idempotency-Key persistence |
| `useReferenceData` hook | `useReferenceData.ts` | FEAT-012: Reload loop fix |
| `useNavigationPermissions` | `routes/useNavigationPermissions.ts` | FEAT-013: Relocated hook |
| `AppRoutes` | `AppRoutes.tsx` | FEAT-013: Complete lazy routes |
| `LoginForm`, `SessionPanel` | `LoginForm.tsx`, `SessionPanel.tsx` | FEAT-014: Copy updates |

---

## 6. Dependencies

### 6.1 New Dependencies (Pending Approval)
| Dependency | Scope | Reason |
|------------|-------|--------|
| `org.testcontainers:postgresql` | `test` | **RSK-01** — Real PostgreSQL for `@DataJpaTest` (JPQL, FOR UPDATE, CHECK constraints) |
| `org.testcontainers:junit-jupiter` | `test` | Testcontainers JUnit 5 integration |

### 6.2 Existing Dependencies (No Changes)
All production dependencies remain as defined in `backend/pom.xml` (Spring Boot 3.4.5, PostgreSQL, Flyway, Micrometer, OpenTelemetry) and `frontend/package.json` (React 18, Fluent 2, Tailwind v4, Vitest).

---

## 7. Testing

### 7.1 Test Strategy per Ticket
| Ticket | Test Type | Coverage Target |
|--------|-----------|-----------------|
| FEAT-001 | Unit (`@WebMvcTest` + `@DataJpaTest`) | `FxDealCommandService.approveDeal()` — Maker-Swap, re-validation, audit diff |
| FEAT-002 | Unit (`@SpringBootTest` with Testcontainers) | `AuthService.authenticate()` — 5 failures → lock → expiry → success |
| FEAT-003 | Unit (`@DataJpaTest`) | `UserEntity.resolveRoleCodes()` — PESSIMISTIC_READ, inactive filter, AUDITOR floor |
| FEAT-004 | Unit (`@DataJpaTest`) | Repository queries with NULL params; `FxCalculator` precision boundaries |
| FEAT-005 | Unit (`@WebMvcTest`) | 404/405/415 → RFC 7807 with correct `errorCode` |
| FEAT-006 | Unit (JUnit) | `MaskingUtils.maskCollection()` — various collection types |
| FEAT-007 | Unit (`@DataJpaTest`) | `StpPolicyEvaluator` — boundary values at threshold |
| FEAT-008–014 | Frontend (Vitest + RTL) | Component behavior, hook logic, routing guards |

### 7.2 Verification Gates
| Gate | Command | Pass Criteria |
|------|---------|---------------|
| **Local Backend** | `.\\mvnw.cmd -B -o -pl backend test` | 121/121 tests pass (including new regression tests) |
| **Local Frontend** | `.\\mvnw.cmd -B -o -pl frontend test` | 40/40 tests pass (typecheck + lint + vitest) |
| **OpenAPI Drift** | `npm --prefix frontend run generate:openapi && git diff --exit-code frontend/src/api/generated/tfx-v1.d.ts` | No drift |
| **Security Scan** | `mvn -B -f backend/pom.xml spotbugs:check` + OWASP Dependency Check | No critical/high findings |
| **Manual Integration** | `local-manual-test-guide.md` TC-01 through TC-10 | All pass criteria met |

---

## 8. Implementation Order

### Phase A: Batch 2 — Backend Fixes (FEAT-001 to FEAT-007)
1. **FEAT-001** — `FxDealCommandService.approveDeal()` Maker-Swap + RefData re-validation
2. **FEAT-002** — `AuthService.authenticate()` brute-force lockout refresh loop
3. **FEAT-003** — `UserEntity.resolveRoleCodes()` PESSIMISTIC_READ + AUDITOR floor
4. **FEAT-004** — JPQL NULL fixes (`HolidayCalendarRepositoryImpl`, `CounterpartyRepositoryImpl`) + `FxCalculator` precision + DTO validation
5. **FEAT-005** — `GlobalExceptionHandler` 404/405/415
6. **FEAT-006** — `MaskingUtils.maskCollection()`
7. **FEAT-007** — `StpPolicyEvaluator` CEILING rounding

### Phase B: Batch 2 — Frontend Fixes (FEAT-008 to FEAT-014)
8. **FEAT-008** — `logoutAll` false-success + `skipAuthRefresh` removal
9. **FEAT-009** — Auth-epoch guard + stale-token check
10. **FEAT-010** — Granular permission gating (replace `canAdmin`)
11. **FEAT-011** — Idempotency-Key persistence in `FxDealDetailDrawer`
12. **FEAT-012** — `useReferenceData` reload loop fix
13. **FEAT-013** — Move `useNavigationPermissions` to `routes/` + complete `AppRoutes`
14. **FEAT-014** — Copy fixes (`LoginForm`, `SessionPanel`)

### Phase C: Batch 3 — Documentation Sync
15. Sync `README.md`, `module-dependency-matrix.md`, `open-decisions.md` (RSK-01/02), `local-manual-test-guide.md`, `.agents/skills/frontend-patterns/references/testing.md`

### Phase D: Wave 2B — Pre-Trade Limit Engine (Post-Batch 3)
16. `V6__init_limits.sql` + `DatabasePreTradeLimitAdapter` + `tfx.features.limit-check.enabled=true`

---

## 9. Multi-Agent Workflow per Ticket

For each ticket, the following workflow **must** be executed in order:

| Step | Agent | Action | Output Artifact |
|------|-------|--------|-----------------|
| **1** | **Human (Architect)** | Review & approve OpenAPI YAML (if changed) — **Batch 2 has no OpenAPI changes** | N/A (no contract changes) |
| **2** | **Dev (Copilot)** | Implement code + unit tests + observability (logs, metrics, audit) | `01-dev-handoff.md` |
| **3** | **QA (Copilot)** | Review implementation, run tests, verify security gates | `02-qa-review.md` |
| **4** | **Audit (Claude)** | Architectural compliance, security audit, observability completeness | `03-audit-report.md` |
| **5** | **Human** | Merge approval after all gates pass | Git commit + PR merge |

---

## 10. Blocker Resolution Tracking

| Blocker | Decision Required | Target Resolution | Status |
|---------|-------------------|-------------------|--------|
| **OD-14 / RSK-02** | Staging secrets: Neon `tfx_app` verification + KMS RSA keys | Before Wave 2B staging deploy | **Pending Human Decision** |
| **RSK-01** | Testcontainers PostgreSQL for CI integration tests | Before Batch 2 commit (affects `backend/pom.xml`) | **Pending Human Approval** |
| **OD-08** | Formal NFR targets (TPS, P95, RTO/RPO) | Before Production (Wave 7) | Deferred |
| **OD-09** | Enterprise SSO/OIDC provider | Before Production (Wave 7) | Deferred |

---

## 11. Success Metrics (Batch 2 Completion)

| Metric | Target |
|--------|--------|
| Backend Tests | 121+ tests pass (including 9 new regression tests) |
| Frontend Tests | 40/40 pass (typecheck, lint, vitest) |
| OpenAPI Drift | Zero |
| Security Scan | Zero critical/high (OWASP, CodeQL, SpotBugs) |
| Manual Test Guide | TC-01 through TC-10 all pass |
| Audit Trail | All privileged mutations emit RFC 7807 `DENIED` or `SUCCESS` with `traceId` |

---

**Next Action:** Execute **FEAT-001** (Fix 4-Eyes Maker-Swap & RefData Re-validation in `approveDeal`) per the multi-agent workflow.
## 5. Classes