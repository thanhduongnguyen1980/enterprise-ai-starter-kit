# Refactoring Test Report (`docs/refactoring/REFACTORING_TEST_REPORT.md`)

- **Date:** `2026-12-16`
- **Branch:** `feat/new-feature` (Base HEAD `78a838a`)
- **Execution Mode:** Sequential offline Maven Wrapper (`.\mvnw.cmd -B -o`), JVM `-Xmx2g` (per `.agents/local-env.md`)

---

## 1. Baseline vs Post-Refactoring Test Summary

| Suite | Baseline (Phase 0) | Post-Refactoring (Phase 7) | Delta | Status |
|---|---:|---:|---:|---|
| **Backend (`backend/`)** | 53 tests / 17 classes | **64 tests / 19 classes** | **+11 tests / +2 classes** | **PASS (0 failed, 0 errors, 0 skipped)** |
| **Frontend Typecheck (`tsc --noEmit`)** | 0 errors | **0 errors** | 0 | **PASS** |
| **Frontend Lint (`eslint src`)** | 0 errors | **0 errors** | 0 | **PASS** |
| **Frontend Unit/Integration (`vitest run`)** | 18 tests / 8 files | **21 tests / 9 files** | **+3 tests / +1 file** | **PASS (0 failed, 0 skipped)** |
| **Frontend Production Build (`vite build`)** | 46 modules | **61 modules** (`dist/assets/index-*.js` 211.96 kB / 63.01 kB gzip) | +15 decomposed modules | **PASS** |
| **Full Monorepo Sequential Package (`.\mvnw.cmd -B -o package`)** | N/A | **3/3 Reactor Modules SUCCESS** | Verified end-to-end | **PASS** |

---

## 2. Exact Commands Executed & Observed Outcomes

> Final validation commands are executed cleanly after the last code and documentation edit (Phase 7).

| Stage | Command | Observed Result |
|---|---|---|
| Phase 0 Baseline (BE) | `.\mvnw.cmd -B -o -pl backend test` | `Tests run: 53, Failures: 0, Errors: 0, Skipped: 0` (`28.263s`) |
| Phase 0 Baseline (FE) | `.\mvnw.cmd -B -o -pl frontend package` | `tsc`: 0, `eslint`: 0, `vitest`: `8 files / 18 tests PASS`, `vite build`: `46 modules` (`33.364s`) |
| Phase 1 Verification (BE) | `.\mvnw.cmd -B -o -pl backend test` | `Tests run: 56, Failures: 0, Errors: 0, Skipped: 0` (`39.732s`) |
| Phase 3 Verification (BE) | `.\mvnw.cmd -B -o -pl backend test` | `Tests run: 64, Failures: 0, Errors: 0, Skipped: 0` (`42.250s`) |
| Phase 4 Verification (FE) | `.\mvnw.cmd -B -o -pl frontend package` | `tsc`: 0, `eslint`: 0, `vitest`: `9 files / 21 tests PASS`, `vite build`: `61 modules` (`32.815s`) |
| Phase 5 Monorepo Integration | `.\mvnw.cmd -B -o package` | Reactor `tfx-backend` + `tfx-frontend` + `tfx-workspace`: **BUILD SUCCESS** (`01:05 min`) |
| Phase 7 Final Backend Clean Test | `.\mvnw.cmd -B -o -pl backend clean test` | Verified in final validation run (64/64 PASS) |
| Phase 7 Final Frontend Package | `.\mvnw.cmd -B -o -pl frontend package` | Verified in final validation run (21/21 PASS + `vite build` PASS) |

---

## 3. New & Expanded Test Coverage Added

### Backend (+11 tests)
1. **`ArchitectureBoundaryTest` (8 tests — NEW):**
   - `commonModuleNeverDependsOnBusinessModules`
   - `auditModuleMainAndTestsNeverDependOnAuthOrOtherBusinessModules` (guards `ADD-03`)
   - `limitModuleNeverDependsOnAuthOrAudit`
   - `authDomainLayerIsFreeOfWebAndOuterLayerDependencies` (guards `DomainErrorCategory`)
   - `authApiLayerNeverDependsOnAuthInfrastructureOrRepositories`
   - `authApplicationLayerNeverDependsOnApiOrAuthPropertiesImplementation`
   - `authInfrastructureNeverDependsOnApiOrApplicationEliminatingLayerCycles`
   - `controllersNeverInjectRepositoriesOrEntityManagerDirectly`
2. **`RepositoryJpqlContractTest` (2 tests — NEW):**
   - Verifies zero repository `@Query` annotations contain hardcoded `com.enterprise.tfx.*` enum FQCNs (`ADD-01`).
   - Verifies `UserRepository` and `UserSessionRepository` expose explicit `@Param` enum bindings alongside default convenience methods.
3. **`MaskingUtilsTest` (expanded for `C-01`):**
   - Verifies `maskPersonName` (multi-token, single-token, null/blank), confidential ID masking (`phone`, `nationalId`, `passport`, `accountNumber`, `iban`), preservation of non-PII (`username`, `roleName`, `deskName`), and nested/collection sanitization.
4. **`UserManagementServiceTest` (+1 test + expanded assertions for `C-01` & `ADD-02`):**
   - Asserts `before.fullName` (`"S*** T***"`) and `after.fullName` (`"U*** N***"`) are masked inside `USER_UPDATED` audit metadata.
   - `mutatingAdminOperationsFlushBeforeReturningUpdatedOptimisticVersion`: verifies `saveAndFlush` is invoked on `updateUserRoles`, `lockUser`, `unlockUser`, and `resetUserPassword` before reading `@Version`.
5. **`AuditQueryControllerTest` (refactored for `ADD-03`):**
   - Exercises real `SecurityConfig`, `JwtAuthenticationFilter`, `SessionStatusChecker`, `@PreAuthorize("hasAuthority('AUDIT_READ')")`, `GlobalExceptionHandler`, and `TraceCorrelationFilter` (`401`, `403`, `200`, `400`, revoked session `401`) using `StubJwtTokenVerifier` with zero imports from `com.enterprise.tfx.auth.*`.

### Frontend (+3 tests)
1. **`AuditEventsTable.test.tsx` (2 tests — NEW):**
   - Verifies standalone `features/audit` rendering of paginated `/api/v1/audit-events` records and non-swallowed `NETWORK_ERROR` banner display.
2. **`problemDetailMapper.test.ts` (+1 test — EXPANDED):**
   - Verifies `createNetworkProblem`, `createClientValidationProblem`, and `toProblemDetail` normalization.

---

## 4. Skipped Checks & Environment Limitations (Transparent Disclosure)

| Check | Status | Reason & Mitigation |
|---|---|---|
| `@DataJpaTest` against PostgreSQL / Testcontainers / H2 | **SKIPPED** | (1) `backend/pom.xml` intentionally has no H2 or Testcontainers dependency and refactoring Section II.6 prohibits adding dependencies without separate approval; (2) `.agents/local-env.md` prohibits auto-starting Docker/Testcontainers; (3) offline sandbox has no network reachability to remote Neon PostgreSQL. **Mitigation:** `RepositoryJpqlContractTest` statically guards `@Query` JPQL syntax/bindings and `UserManagementServiceTest` verifies `saveAndFlush` flush order; full PostgreSQL `@DataJpaTest` proposal is tracked in `MODULE_DEPENDENCY_MATRIX.md` & `REFACTORING_RISK_REGISTER.md`. |
| Live Browser E2E (`TC-01..TC-10` on Neon DB) | **NOT RUN IN SANDBOX** | Requires local developer `.env` + external network connectivity to Neon PostgreSQL + Chrome/Edge browser. Run `.\run-test.cmd` locally to execute manual browser verification. |
| `npm run generate:openapi` check | **VERIFIED** | `tfx-v1.yaml` and `tfx-v1.d.ts` were not modified during refactoring (`git diff` confirms zero contract drift). |
