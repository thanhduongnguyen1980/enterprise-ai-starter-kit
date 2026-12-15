# TARGET ARCHITECTURE (`docs/refactoring/TARGET_ARCHITECTURE.md`)

- **Project:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx`
- **State Label:** `[TARGET — APPROVED FOR PHASE 3–4 REFACTORING]`
- **Inputs:** `CONSOLIDATED_ARCHITECTURE_ASSESSMENT.md`, `docs/refactoring/REFACTORING_BASELINE.md`, `AGENTS.md`, `backend/AGENTS.md`, `frontend/AGENTS.md`, `ADR-0001..0006`, `docs/architecture/open-decisions.md`.

---

## 1. Architecture Principles
1. **Monorepo Modular Monolith:** Single deployable Spring Boot 3.4.5 Backend + single React 18 SPA Frontend coordinated by root Maven aggregator (`pom.xml`). No microservices split.
2. **Feature-Based / Domain-Oriented Modularity:** Organize Backend by vertical business module (`auth`, `audit`, `limit`, plus Phase 2–3 `referencedata`, `fxdeal`) and Frontend by vertical feature (`features/auth`, `features/users`, `features/audit`, plus Phase 2–3 `features/reference-data`, `features/fx-deals`).
3. **Strict Acyclic Dependency Direction (DAG):**
   - Top-level Backend modules form an acyclic graph (`auth -> audit -> common`; `limit -> ∅`).
   - Within 4-layer modules (`auth`): strict one-way flow `api -> application -> infrastructure -> domain` (and `api -> domain` only for immutable value enums/exceptions). **Zero sub-package cycles**, **zero `api -> infrastructure` imports**, **zero `domain -> Spring Web/HTTP` imports**.
4. **Right-Sized Layering (Ponytail Enterprise):** Small/single-aggregate modules (`audit/`, `limit/`) use **flat 1-package layout** so Java `package-private` hides internals natively. Larger multi-workflow modules (`auth/`, future `fxdeal/`) use **4-layer layout** (`api`, `application`, `domain`, `infrastructure`) guarded by automated `ArchitectureBoundaryTest`.
5. **Zero Unapproved Contract, Schema, Behavior, or Dependency Changes:** Preserve 100% of OpenAPI `tfx-v1.yaml` contracts, Flyway `V1`/`V2` database schema, business/security behavior, and existing Maven/npm dependencies.

---

## 2. Target Monorepo Structure
```text
d:\enterprise-ai-starter-kit\
├── pom.xml / mvnw / mvnw.cmd / .mvn/
├── project-profile.yaml
├── AGENTS.md / CLAUDE.md / README.md
├── .agents/ / .antigravity/ / .github/
├── docs/
│   ├── architecture/          # ADRs, OpenAPI tfx-v1.yaml, open-decisions.md
│   ├── domain/                # fx-spot-brd.md
│   ├── operations/            # local-manual-test-guide.md, INDEX.md
│   ├── refactoring/           # Baseline, Target Architecture, Matrix, Reports
│   ├── security/              # security-baseline.md, threat-model-mvp.md
│   ├── standards/             # api-and-db, observability, testing standards
│   └── HANDOFF.md
├── backend/
│   ├── AGENTS.md
│   ├── pom.xml
│   └── src/main/java/com/enterprise/tfx/
│       ├── TfxApplication.java
│       ├── common/            # Pure technical infrastructure ONLY
│       │   ├── api/           # DomainErrorCategory, DomainException (HTTP-free), GlobalExceptionHandler, ProblemDetailFactory, ErrorCode, CommonErrorCode, PageResponse
│       │   ├── config/        # ClockConfig (UTC), JacksonConfig
│       │   ├── observability/ # MaskingUtils (PII + secret redaction), TraceCorrelationFilter
│       │   └── security/      # SecurityConfig, JwtAuthenticationFilter, SecurityProblemWriter, CurrentUserProvider, AuthenticatedUser, JwtTokenVerifier, SessionStatusChecker, PublicEndpoints, PasswordChangeAllowedEndpoints
│       ├── audit/             # Flat 1-package module (public contract + package-private internals)
│       ├── limit/             # Flat 1-package module (PreTradeLimitPort + package-private NoOp)
│       └── auth/              # Cohesive IAM vertical (AuthN/Session + User Admin + Phase 1 Role/Desk catalog)
│           ├── api/           # AuthController, UserManagementController, ClientContextResolver, ClientMetadataSanitizer, RefreshTokenCookieHelper, Request/Login DTO records
│           ├── application/   # AuthService, AuthProperties, AuthAuditLogger, UserSessionService, UserQueryService, UserManagementService, UserAccessGuard, Response/Criteria records
│           ├── domain/        # Entities (User, UserSession, Role, Desk), Ports (JwtTokenProvider), Policies (RoleSodPolicy, RoleAuthorityRegistry, PasswordPolicyValidator, TemporaryPasswordGenerator), Enums, HTTP-free Domain Exceptions
│           └── infrastructure/# Repositories (User, UserSearch, UserSession, Role, Desk), JwtTokenService, OpaqueTokenGenerator, JpaSessionStatusChecker, AuthSecurityConfig, DevUserSeeder
└── frontend/
    ├── AGENTS.md
    ├── pom.xml / package.json / vite.config.ts
    └── src/
        ├── main.tsx / App.tsx / index.css
        ├── api/               # client.ts (shared HTTP + RFC 7807 + traceparent), generated/tfx-v1.d.ts
        ├── components/ui/     # Button, Input, ErrorBanner, Modal, StatusBadge
        ├── lib/               # formatMoney, formatUtcDate, problemDetailMapper (with network/validation helpers)
        ├── routes/            # RouterContext, ProtectedRoute, AppLayout, AppRoutes
        └── features/
            ├── auth/          # api/{authApi, useSessions}, context/AuthProvider, components/{LoginForm, ChangePasswordForm, SessionPanel}, types.ts, __tests__/
            ├── users/         # api/{usersApi, useUserDirectory, useUserDetail}, components/{UserManagementPanel, CreateUserModal, OneTimePasswordBanner, RoleDeskSelector, UserDetailModal, UserProfileTab, UserRolesTab, UserSecurityTab, UserSessionsTab}, types.ts, __tests__/
            └── audit/         # api/{auditApi, useAuditEvents}, components/AuditEventsTable, types.ts, __tests__/
```

---

## 3. Backend Module Boundaries & Remediation Details
1. **Pure Domain Layer (Removing Spring Web from `domain/`):**
   - Introduce `com.enterprise.tfx.common.api.DomainErrorCategory` (pure Java enum: `BAD_REQUEST`, `UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `CONFLICT`, `UNPROCESSABLE_ENTITY`, `LOCKED`, `SERVICE_UNAVAILABLE`, `INTERNAL_SERVER_ERROR`).
   - Update `DomainException` to carry `DomainErrorCategory` (removing `org.springframework.http.HttpStatus` from `DomainException` and all 11 exceptions in `auth/domain` + `UserSortField`).
   - Map `DomainErrorCategory -> HttpStatus` centrally inside `GlobalExceptionHandler` (keeping 100% identical HTTP status codes and RFC 7807 JSON payloads).
2. **Eliminating `auth.application <-> auth.infrastructure` Cycle:**
   - Move `JwtTokenProvider` port from `auth.application` to `auth.domain` (pure port referencing only `AuthenticatedUser` and `UUID`), so `auth.infrastructure.JwtTokenService` depends only on `auth.domain` and `common.security` — **zero `auth.infrastructure -> auth.application` imports**.
   - Move `AuthProperties` from `auth.infrastructure` to `auth.application` (configuration record consumed by `AuthService`, `api/RefreshTokenCookieHelper`, and `infrastructure/JwtTokenService`/`DevUserSeeder` — wait: to guarantee zero `infrastructure -> application` imports, place `AuthProperties` in `auth.domain` OR keep `AuthProperties` in `auth.infrastructure` and pass a pure `AuthCookieSettings` / `AuthSettings` record? Better yet: `@ConfigurationProperties` record `AuthProperties` has zero JPA/Web/Service imports — keeping it in `auth.infrastructure` would force `api/RefreshTokenCookieHelper` to import `auth.infrastructure`, whereas placing `AuthProperties` in `auth.domain` puts a Spring Boot annotation in `domain`. Cleanest zero-cycle solution: define a pure Java `AuthConfig` / `CookieSettings` value or place `AuthProperties` in `auth.api`? No — `JwtTokenService` needs it! **Cleanest strict-DAG solution:** define a small `auth.config`? No, `backend/AGENTS.md` forbids inventing extra roots! Instead: keep `AuthProperties` in `auth.infrastructure`, keep `RefreshTokenCookieHelper` & `ClientMetadataSanitizer` in `auth.api`, and inject `@Value` or a pure `auth.domain.AuthTokenPolicy` / `RefreshCookiePolicy` interface implemented by `AuthProperties`! Let's check: `AuthProperties` implementing `auth.domain.AuthSettings` (pure Java interface with zero Spring imports) lets `auth.api` AND `auth.application` depend ONLY on `auth.domain.AuthSettings`, while `auth.infrastructure.AuthProperties` implements `auth.domain.AuthSettings`! **ZERO `api -> infrastructure`, ZERO `infrastructure -> application`, ZERO Spring annotations in `domain`!**)
3. **Eliminating `auth.api -> auth.infrastructure` Violation:**
   - Move `ClientMetadataSanitizer` and `RefreshTokenCookieHelper` from `auth.infrastructure` into `auth.api` (they directly consume `HttpServletRequest` / `HttpServletResponse`, which are presentation/HTTP-layer concerns!).
   - Inject `auth.domain.AuthSettings` into `RefreshTokenCookieHelper` and `AuthService`.
4. **Breaking Up Backend God Services (Cohesion & SRP):**
   - Extract `UserQueryService` (`@Transactional(readOnly = true)`: `listUsers`, `getUser`, `listRoles`, `listDesks`, `listTargetUserSessions`) from `UserManagementService`.
   - Extract `AuthAuditLogger` (replaces 35 verbose 9-arg `AuthAuditHelper.build(...)` calls across `AuthService`, `UserSessionService`, `UserManagementService`).
   - Extract `UserAccessGuard` (shared `requireAuthority`, `verifyExpectedVersion`, `resolveRolesOrThrow`, `resolveDesksOrThrow`, `enforceLastActiveAdminProtection`, `extractDeskCodes`) from `UserManagementService`.
   - Keep `UserManagementService` focused cleanly on write commands (and keep thin delegating read methods OR wire `UserQueryService` directly in `UserManagementController` while preserving `UserManagementService` compatibility cleanly).
5. **Common Infrastructure Deduplication:**
   - Add `TraceCorrelationFilter.resolveTraceId(HttpServletRequest)` shared by `ProblemDetailFactory` and `ClientContextResolver`.
   - Extract package-private `SecurityProblemWriter` in `common/security/` shared by `SecurityConfig` and `JwtAuthenticationFilter`.
   - Add `ArchitectureBoundaryTest` (zero-dependency JUnit 5 test) enforcing all module & layer import rules on every `mvn test`.

---

## 4. Frontend Feature Boundaries & Remediation Details
1. **App Shell (`src/routes/`):**
   - Extract `AppLayout.tsx` (header, workspace nav, user info, sign-out button, Access Denied panel) from `AppRoutes.tsx` so `AppRoutes.tsx` focuses cleanly on route matching and guards.
2. **Shared UI & Utilities (`src/components/ui/`, `src/lib/`, `src/api/`):**
   - Add `Modal.tsx` (reusable accessible dialog wrapper with backdrop, `role="dialog"`, `aria-modal`, `Escape` key handler) and `StatusBadge.tsx` (shared user status badge styling).
   - Enhance `lib/problemDetailMapper.ts` with `createNetworkProblem(...)`, `createClientValidationProblem(...)`, and `toProblemDetail(error, ...)` — eliminating 9 duplicated literal blocks and fixing 10 swallowed network-error `catch` blocks.
   - Keep `api/client.ts` free of duplicated refresh state (single-flight refresh owned cleanly in `client.ts` + `AuthProvider`).
3. **Standalone `src/features/audit/` Feature:**
   - Extract `listAuditEventsApi` out of `features/users/api/usersApi.ts` into `features/audit/api/auditApi.ts`.
   - Create `features/audit/api/useAuditEvents.ts`, `features/audit/types.ts`, and `features/audit/components/AuditEventsTable.tsx` (reusable for User Management now and FX Deals in Phase 3).
4. **Cohesive `src/features/auth/` Feature:**
   - Extract `features/auth/api/useSessions.ts` hook from `SessionPanel.tsx`.
   - Fix `SessionPanel.tsx` double-logout bug (when revoking the current session, clear local auth state without sending a redundant `POST /api/v1/auth/logout` after the session is already revoked) and surface non-`ApiProblemError` network failures via `toProblemDetail`.
   - Expose `hasAuthority(authority)` and `clearSession(notice?)` on `AuthProvider`.
5. **Decomposed `src/features/users/` Feature:**
   - Extract `useUserDirectory.ts` and `useUserDetail.ts` hooks under `features/users/api/` (complying with `frontend/AGENTS.md` server-state hook convention without adding any npm dependency!).
   - Extract `RoleDeskSelector.tsx` (reused by `CreateUserModal`, `UserProfileTab`, `UserRolesTab`).
   - Decompose 982-line `UserDetailModal.tsx` (21 `useState`) into a thin modal container (~150 lines) + 4 focused tab components (`UserProfileTab`, `UserRolesTab`, `UserSecurityTab`, `UserSessionsTab`) + `<AuditEventsTable>` from `features/audit/`.
   - Remove leaked backend Java class name (`RoleAuthorityRegistry`) from UI copy in `UserRolesTab`.
   - Replace unvalidated `as UserStatus | ''` and `as [UserSortField, SortDirection]` casts in `UserManagementPanel.tsx` with explicit runtime parsers.

---

## 5. Module Ownership & Pending Decisions (Explicitly Traced)

| Capability / Asset | Current & Target Phase 1 Owner | Rationale (Based on Code & DB Trace) | Pending ADR Gate for Phase 2–3 |
|---|---|---|---|
| **Users & Sessions (`users`, `user_sessions`, `user_roles`, `user_desks`)** | `auth` (Cohesive IAM module) | `AuthService` and `UserManagementService` both mutate `users`; `V1` has SQL FK `user_sessions.user_id -> users` and JPQL JOIN. Splitting `auth` vs `user` now would violate `backend/AGENTS.md` L23 (no cross-module SQL FK/JOIN) and `OD-12`. | Revisit only if Enterprise OIDC (Wave 7) externalizes credentials completely. |
| **Desks (`desks`, `DeskEntity`, `DeskRepository`)** | **Retained in `auth` for Phase 1** (NOT moved to `common/`) | Currently owned by `V1` with FK `user_desks.desk_id -> desks` and served via `/api/v1/users/desks`. Moving to `common/` would violate "zero domain rules/entities in `common/`". | **ADR Required Before Phase 2 (`V4`):** Decide whether `referencedata` owns `books` with logical UUID `desk_id` (no SQL FK to `auth.desks`, strict `backend/AGENTS.md` L23) OR an explicit `organization` module owns `desks`. |
| **Role/Authority Catalog (`roles`, `RoleAuthorityRegistry`, `RoleSodPolicy`)** | **Retained in `auth/domain` for Phase 1** (NOT moved to `common/`) | Used during JWT issuance (`UserEntity.resolveAuthorities()`) and admin role assignment (`RoleSodPolicy`). | **ADR Required Before Phase 3:** Decide whether future modules (`fxdeal`, `referencedata`) register authorities via a Spring SPI (`ModuleAuthorityContributor`) so new modules do not edit `auth/domain/RoleAuthorityRegistry`. |
| **Audit Trail (`audit_events`)** | `audit` (Backend) + `features/audit` (Frontend) | Already cleanly isolated on Backend; Frontend aligned in Phase 4. | None — ready for Phase 2–3 reuse. |
| **Pre-Trade Limit (`PreTradeLimitPort`)** | `limit` (flat module) | Matches `backend/AGENTS.md` L15 flat small-module pattern; behavior matches `ADR-0004`. | Update `ADR-0004` L25 package string via Human Approval Gate. |

---

## 6. Database & Security Boundaries
- **Database Boundary:** Zero changes to `V1__init_auth_and_audit.sql` or `V2__add_user_management_columns.sql`. Zero cross-module SQL Foreign Keys. All JPQL queries strictly use typed `@Param` bindings (zero hardcoded FQCNs).
- **Security Boundary:**
  - `common/security` stays decoupled from `auth` via `JwtTokenVerifier`, `SessionStatusChecker`, `PublicEndpoints`, `PasswordChangeAllowedEndpoints`, and `CurrentUserProvider`.
  - Non-auth `@WebMvcTest` suites use `common.security.StubJwtTokenVerifier` (zero imports from `auth.*`), while still running the full `SecurityFilterChain`, `JwtAuthenticationFilter`, `@PreAuthorize`, and RFC 7807 `GlobalExceptionHandler`.
  - PII (`email`, `fullName`, `phone`, `nationalId`, etc.) masked centrally by `MaskingUtils.redactMap` before persisting to `audit_events`.
  - Security config hardening proposals requiring separate approval (Neon fallback removal / DB role `tfx_app`, CI SCA/SAST/Secret Scan, `JwtTokenService` `kid` rotation, `H2`/`Testcontainers` for `@DataJpaTest`) are tracked in `REFACTORING_RISK_REGISTER.md`.

---

## 7. Migration Mapping (Old -> New)

| Old Path | New Path | Action / Reason |
|---|---|---|
| `backend/.../auth/infrastructure/ClientMetadataSanitizer.java` | `backend/.../auth/api/ClientMetadataSanitizer.java` | Move HTTP servlet helper from `infrastructure` to `api` (fixes `api -> infrastructure` violation) |
| `backend/.../auth/infrastructure/RefreshTokenCookieHelper.java` | `backend/.../auth/api/RefreshTokenCookieHelper.java` | Move HTTP cookie helper from `infrastructure` to `api` (fixes `api -> infrastructure` violation) |
| `backend/.../auth/application/JwtTokenProvider.java` | `backend/.../auth/domain/JwtTokenProvider.java` | Move outbound port to `domain` (eliminates `application <-> infrastructure` cycle) |
| *(New)* `common/api/DomainErrorCategory.java` | `backend/.../common/api/DomainErrorCategory.java` | Pure Java error category removing `HttpStatus` from `DomainException` & `auth/domain` |
| *(New)* `common/security/SecurityProblemWriter.java` | `backend/.../common/security/SecurityProblemWriter.java` | Deduplicates RFC 7807 writer between `SecurityConfig` and `JwtAuthenticationFilter` |
| *(New)* `auth/domain/AuthSettings.java` | `backend/.../auth/domain/AuthSettings.java` | Pure config port implemented by `AuthProperties` (keeps `api` & `application` decoupled from `infrastructure`) |
| *(New)* `auth/application/AuthAuditLogger.java` | `backend/.../auth/application/AuthAuditLogger.java` | Eliminates 35 repeated 9-arg `AuthAuditHelper.build` calls |
| *(New)* `auth/application/UserQueryService.java` | `backend/.../auth/application/UserQueryService.java` | Splits read-only directory/catalog queries from `UserManagementService` |
| *(New)* `auth/application/UserAccessGuard.java` | `backend/.../auth/application/UserAccessGuard.java` | Extracts authority/version/role/desk/last-admin guards from `UserManagementService` |
| `frontend/src/features/users/api/usersApi.ts` (`listUserAuditEventsApi`) | `frontend/src/features/audit/api/auditApi.ts` + `useAuditEvents.ts` + `components/AuditEventsTable.tsx` | Extracts Audit into standalone Frontend feature |
| `frontend/src/features/users/components/UserDetailModal.tsx` (982L) | `UserDetailModal.tsx` + `UserProfileTab.tsx` + `UserRolesTab.tsx` + `UserSecurityTab.tsx` + `UserSessionsTab.tsx` + `RoleDeskSelector.tsx` | Decomposes 21-`useState` God Component into cohesive tab components |
| `frontend/src/routes/AppRoutes.tsx` (layout shell) | `frontend/src/routes/AppLayout.tsx` + `AppRoutes.tsx` | Separates App Shell layout/navigation from route table |
| *(New)* `frontend/src/components/ui/{Modal,StatusBadge}.tsx` | `frontend/src/components/ui/` | Shared accessible dialog and status badge primitives |
| *(New)* `frontend/src/features/auth/api/useSessions.ts` & `features/users/api/{useUserDirectory,useUserDetail}.ts` | Feature `api/` hooks | Implements `frontend/AGENTS.md` server-state hook pattern without new npm dependencies |
