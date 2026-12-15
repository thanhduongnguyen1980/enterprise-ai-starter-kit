# Refactoring Changelog (`docs/refactoring/REFACTORING_CHANGELOG.md`)

- **Branch:** `feat/new-feature` (Base HEAD `78a838a`, uncommitted pending human review per `AGENTS.md` Gate 5)
- **Date:** `2026-12-16`
- **API Contract Changes:** **NONE** (`docs/architecture/openapi/tfx-v1.yaml` and `frontend/src/api/generated/tfx-v1.d.ts` unchanged; all HTTP statuses, error codes including `FORBIDDEN_DESK_SCOPE`, headers, and JSON shapes preserved 100%)
- **Database Schema / Migration Changes:** **NONE** (`V1__init_auth_and_audit.sql` and `V2__add_user_management_columns.sql` untouched)
- **Dependency Changes (`pom.xml` / `package.json`):** **NONE** (zero Maven or npm dependencies added, upgraded, or removed)
- **Runtime Configuration Changes (`application.yml`, `.github/workflows/ci.yml`, `.env`):** **NONE**

---

## 1. File Moves (Old Path → New Path)

| Old Path | New Path | Reason |
|---|---|---|
| `backend/src/main/java/com/enterprise/tfx/auth/application/JwtTokenProvider.java` | `backend/src/main/java/com/enterprise/tfx/auth/domain/JwtTokenProvider.java` | Break `auth.application <-> auth.infrastructure` circular dependency by inverting the port into `auth.domain` (`infrastructure -> domain`). |
| `backend/src/main/java/com/enterprise/tfx/auth/infrastructure/ClientMetadataSanitizer.java` | `backend/src/main/java/com/enterprise/tfx/auth/api/ClientMetadataSanitizer.java` | Servlet HTTP metadata sanitizer belongs in `auth.api`; removes `auth.api -> auth.infrastructure` layer violation. |
| `backend/src/main/java/com/enterprise/tfx/auth/infrastructure/RefreshTokenCookieHelper.java` | `backend/src/main/java/com/enterprise/tfx/auth/api/RefreshTokenCookieHelper.java` | HTTP cookie/Origin helper belongs in `auth.api`; injects `auth.domain.AuthSettings` instead of concrete `auth.infrastructure.AuthProperties`. |
| `listUserAuditEventsApi` + `AuditEvent*` types + Audit tab table (embedded in `frontend/src/features/users/`) | `frontend/src/features/audit/{types.ts, api/auditApi.ts, api/useAuditEvents.ts, components/AuditEventsTable.tsx}` | Promote Audit Trail into a standalone Frontend vertical feature matching Backend `com.enterprise.tfx.audit`. |

---

## 2. New Files Created

### Backend (`src/main/java` & `src/test/java`)
| File | Responsibility |
|---|---|
| `backend/src/main/java/com/enterprise/tfx/common/api/DomainErrorCategory.java` | Pure Java error category enum decoupling `common.api.DomainException` and all `auth.domain.*Exception` classes from `org.springframework.http.HttpStatus`. |
| `backend/src/main/java/com/enterprise/tfx/common/security/SecurityProblemWriter.java` | Package-private shared RFC 7807 JSON writer deduplicating identical servlet writing logic in `SecurityConfig` and `JwtAuthenticationFilter`. |
| `backend/src/main/java/com/enterprise/tfx/auth/domain/AuthSettings.java` | Pure configuration port interface implemented by `AuthProperties`, eliminating `auth.api`/`auth.application` imports of `auth.infrastructure.AuthProperties`. |
| `backend/src/main/java/com/enterprise/tfx/auth/application/AuthAuditLogger.java` | Cohesive audit emission facade replacing 35+ repeated 9-argument `AuthAuditHelper.build(...)` calls across auth services. |
| `backend/src/main/java/com/enterprise/tfx/auth/application/UserAccessGuard.java` | Shared RBAC, optimistic-version, role/desk resolution, and pessimistic-locked last-admin protection helper. |
| `backend/src/main/java/com/enterprise/tfx/auth/application/UserQueryService.java` | Focused read-only service (`listUsers`, `getUser`, `listRoles`, `listDesks`, `listTargetUserSessions`) split out from `UserManagementService`. |
| `backend/src/test/java/com/enterprise/tfx/common/security/StubJwtTokenVerifier.java` | Reusable test stub for `JwtTokenVerifier` enabling `audit` tests to verify real `SecurityConfig` + `JwtAuthenticationFilter` without importing `auth.*` (`ADD-03`). |
| `backend/src/test/java/com/enterprise/tfx/RepositoryJpqlContractTest.java` | Zero-dependency contract test verifying zero hardcoded enum FQCNs in repository `@Query` annotations (`ADD-01`). |
| `backend/src/test/java/com/enterprise/tfx/ArchitectureBoundaryTest.java` | Zero-dependency architectural test enforcing module boundaries, acyclic 4-layer `auth` DAG, HTTP-free `auth.domain`, and `audit` test isolation. |

### Frontend (`frontend/src/`)
| File | Responsibility |
|---|---|
| `frontend/src/components/ui/Modal.tsx` | Accessible shared dialog primitive (`role="dialog"`, `aria-modal`, `Escape` key handler) reused by `CreateUserModal` and `UserDetailModal`. |
| `frontend/src/components/ui/StatusBadge.tsx` | Reusable semantic pill badge (`success`, `danger`, `warning`, `neutral`, `info`). |
| `frontend/src/features/audit/types.ts` | Generated OpenAPI type aliases and query params for Audit Trail. |
| `frontend/src/features/audit/api/auditApi.ts` | Standalone `listAuditEventsApi` client for `GET /api/v1/audit-events`. |
| `frontend/src/features/audit/api/useAuditEvents.ts` | Custom server-state hook for paginated audit queries with `toProblemDetail` error normalization. |
| `frontend/src/features/audit/components/AuditEventsTable.tsx` | Reusable paginated Audit Events table embedded by `UserDetailModal` and ready for future modules. |
| `frontend/src/features/audit/__tests__/AuditEventsTable.test.tsx` | Vitest unit tests covering audit rendering and non-swallowed network error banners. |
| `frontend/src/features/auth/api/useSessions.ts` | Custom server-state hook extracted from `SessionPanel`. |
| `frontend/src/features/users/api/useUserDirectory.ts` | Custom hook managing role/desk catalog loading (with error surfacing) and paginated user directory queries. |
| `frontend/src/features/users/api/useUserDetail.ts` | Custom hook managing `GET /api/v1/users/{userId}` loading/error/reload state. |
| `frontend/src/features/users/components/RoleDeskSelector.tsx` | Reusable `RoleSelector` and `DeskSelector` components shared across `CreateUserModal`, `UserProfileTab`, and `UserRolesTab`. |
| `frontend/src/features/users/components/UserProfileTab.tsx` | Extracted Profile & Desks edit tab from `UserDetailModal`. |
| `frontend/src/features/users/components/UserRolesTab.tsx` | Extracted Roles & Authorities tab from `UserDetailModal` (also removes internal Java class name `"RoleAuthorityRegistry"` from UI copy). |
| `frontend/src/features/users/components/UserSecurityTab.tsx` | Extracted Lock / Unlock / Admin Password Reset tab from `UserDetailModal`. |
| `frontend/src/features/users/components/UserSessionsTab.tsx` | Extracted Target User Active Sessions tab from `UserDetailModal`. |
| `frontend/src/routes/AppLayout.tsx` | Extracted App Shell header, primary navigation, user badge, and sign-out controls from `AppRoutes.tsx`. |

### Documentation (`docs/refactoring/`)
- `docs/refactoring/REFACTORING_BASELINE.md`
- `docs/refactoring/TARGET_ARCHITECTURE.md`
- `docs/refactoring/MODULE_DEPENDENCY_MATRIX.md`
- `docs/refactoring/REFACTORING_CHANGELOG.md`
- `docs/refactoring/REFACTORING_TEST_REPORT.md`
- `docs/refactoring/ARCHITECTURE_COMPLIANCE_REPORT.md`
- `docs/refactoring/REFACTORING_RISK_REGISTER.md`

---

## 3. Modified Classes & Implementation Changes

### Phase 1 — Critical Bug Fixes & Security Remediation
| File | Implementation Change |
|---|---|
| `MaskingUtils.java` & `MaskingUtilsTest.java` | **C-01 (PII Masking):** Added `maskPersonName(...)`, person-name keys (`fullName`, `customerName`, `displayName`, `firstName`, `lastName`, `givenName`, `familyName`, `surname` — explicitly preserving `username`/`roleName`/`deskName`), confidential ID keys (`phone`, `mobile`, `nationalId`, `passport`, `taxId`, `taxCode`, `accountNumber`, `iban`), and recursive collection sanitization. |
| `UserRepository.java`, `UserSessionRepository.java` | **ADD-01 (JPQL Hardcoded Enum Package):** Replaced hardcoded `com.enterprise.tfx.auth.domain.{UserStatus,SessionStatus}.ACTIVE` FQCNs with `@Param` enum bindings while retaining `default` convenience methods for 100% caller compatibility. |
| `UserManagementService.java` & `UserManagementServiceTest.java` | **ADD-02 (`@Version` & Flush):** Changed `save(user)` → `saveAndFlush(user)` in `updateUserRoles`, `lockUser`, `unlockUser`, and `resetUserPassword` so Hibernate increments `@Version` before `AdminUserDetailResponse.from(...)` reads `user.getVersion()`. Added regression tests for PII masking and optimistic version flush. |
| `AuditQueryControllerTest.java` | **ADD-03 (Test Boundary Leakage):** Removed all `com.enterprise.tfx.auth.*` imports; switched to `StubJwtTokenVerifier` while still exercising full `SecurityConfig`, `JwtAuthenticationFilter`, `SessionStatusChecker`, and `@PreAuthorize`. |

### Phase 3 — Backend Structural Refactoring
| File(s) | Implementation Change |
|---|---|
| `DomainException.java`, `ForbiddenScopeException.java`, `ResourceNotFoundException.java`, `GlobalExceptionHandler.java`, `AuditQueryService.java`, all 11 `auth/domain/*Exception.java`, `UserSortField.java`, `UserManagementController.java` | Replaced `org.springframework.http.HttpStatus` in domain/exception constructors with `DomainErrorCategory`; mapped categories centrally in `GlobalExceptionHandler.mapStatus(...)`. |
| `TraceCorrelationFilter.java`, `ProblemDetailFactory.java`, `ClientContextResolver.java` | Centralized `TraceCorrelationFilter.resolveCurrentTraceId(HttpServletRequest)` to eliminate duplicate MDC + request-attribute traceId extraction. |
| `SecurityConfig.java`, `JwtAuthenticationFilter.java` | Replaced duplicated RFC 7807 servlet JSON response writing with package-private `SecurityProblemWriter`. |
| `AuthProperties.java`, `JwtTokenService.java`, `AuthController.java`, `UserManagementController.java` | Implemented `AuthSettings` on `AuthProperties`, pointed `JwtTokenService` to `auth.domain.JwtTokenProvider`, removed all `auth.infrastructure.*` imports from `auth.api`. |
| `UserManagementService.java`, `AuthService.java`, `UserSessionService.java` | Extracted `AuthAuditLogger`, `UserAccessGuard`, `UserQueryService`; reduced `UserManagementService` (852 → 518 lines) and `AuthService` (575 → 385 lines); deduplicated `UserSessionResponse` mapping in `UserSessionService`. |
| `AuthControllerTest.java`, `UserManagementControllerTest.java`, `AuthServiceTest.java`, `UserManagementServiceTest.java`, `UserSessionServiceTest.java`, `GlobalExceptionHandlerControllerTest.java` | Updated constructor/import wiring for moved packages, `DomainErrorCategory`, `AuthAuditLogger`, `UserAccessGuard`, and `UserQueryService`. |

### Phase 4 — Frontend Feature-Based Refactoring
| File(s) | Implementation Change |
|---|---|
| `problemDetailMapper.ts` & `problemDetailMapper.test.ts` | Added `createNetworkProblem`, `createClientValidationProblem`, `toProblemDetail` + unit tests. |
| `AuthProvider.tsx`, `SessionPanel.tsx`, `LoginForm.tsx`, `ChangePasswordForm.tsx` | Added `hasAuthority` and `clearSession` to `AuthProvider`; extracted `useSessions`; fixed redundant double `POST /logout` in `SessionPanel` when revoking current session; eliminated swallowed network errors. |
| `users/types.ts`, `usersApi.ts`, `CreateUserModal.tsx`, `UserDetailModal.tsx`, `UserManagementPanel.tsx` | Removed `AuditEvent*` / `listUserAuditEventsApi` from `users`; decomposed `UserDetailModal` (982 → 200 lines, 21 → 3 `useState`); replaced unvalidated `as` casts with `parseUserStatusFilter`/`parseUserSortOption`; surfaced all network & catalog errors via `toProblemDetail`. |
| `AppRoutes.tsx` | Extracted `AppLayout.tsx` (196 → 112 lines). |

### Phase 6 — Governance & SSOT Documentation Updates
- Updated `AGENTS.md` (stays ≤ 65 lines), `backend/AGENTS.md`, `frontend/AGENTS.md`, `README.md`, `docs/architecture/INDEX.md`, `docs/HANDOFF.md`, `docs/operations/local-manual-test-guide.md`.
