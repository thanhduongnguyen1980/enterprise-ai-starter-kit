# MODULE DEPENDENCY MATRIX (`docs/refactoring/MODULE_DEPENDENCY_MATRIX.md`)

- **Project:** Treasury FX Engine (`TFX`)
- **Enforcement:** Automated in Backend by `backend/src/test/java/com/enterprise/tfx/ArchitectureBoundaryTest.java` (zero third-party dependencies).

---

## 1. Backend Top-Level Module Dependency Matrix

| Source Module \ Target Module | `common` | `audit` | `limit` | `auth` | `referencedata` *(Phase 2)* | `fxdeal` *(Phase 3)* |
|---|---|---|---|---|---|---|
| **`common`** | Internal (`security -> api -> observability`, `config`) | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`audit`** | **ALLOWED** (`common.api`, `common.observability`) | Self (flat) | **FORBIDDEN** | **FORBIDDEN** *(main AND test!)* | **FORBIDDEN** | **FORBIDDEN** |
| **`limit`** | **ALLOWED** *(only if needed later)* | **FORBIDDEN** | Self (flat) | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`auth`** | **ALLOWED** (`common.*`) | **ALLOWED** *(public `AuditEventPublisher`, `AuditEventRecord` ONLY)* | **FORBIDDEN** | Self (4 layers) | **FORBIDDEN** | **FORBIDDEN** |
| **`referencedata`** *(Target)* | **ALLOWED** (`common.*`) | **ALLOWED** *(public `AuditEventPublisher` ONLY)* | **FORBIDDEN** | **FORBIDDEN** *(use `CurrentUserProvider`)* | Self | **FORBIDDEN** |
| **`fxdeal`** *(Target)* | **ALLOWED** (`common.*`) | **ALLOWED** *(public `AuditEventPublisher` ONLY)* | **ALLOWED** *(public `PreTradeLimitPort` ONLY)* | **FORBIDDEN** *(use `CurrentUserProvider`)* | **ALLOWED** *(public query service/ports ONLY)* | Self |

---

## 2. Backend Internal Layer Matrix (4-Layer Modules, e.g., `auth/`)

| Source Layer \ Target Layer | `api` | `application` | `domain` | `infrastructure` | Spring Web / HTTP (`org.springframework.web.*`, `org.springframework.http.*`) |
|---|---|---|---|---|---|
| **`api`** | Self | **ALLOWED** | **ALLOWED** *(value enums, ports, domain exceptions ONLY — never JPA repositories)* | **FORBIDDEN** | **ALLOWED** |
| **`application`** | **FORBIDDEN** | Self | **ALLOWED** | **ALLOWED** *(repositories & internal infra adapters)* | **FORBIDDEN** *(except Spring Security `AccessDeniedException` if needed)* |
| **`domain`** | **FORBIDDEN** | **FORBIDDEN** | Self | **FORBIDDEN** | **FORBIDDEN** *(100% HTTP-free!)* |
| **`infrastructure`** | **FORBIDDEN** | **FORBIDDEN** *(prevents `application <-> infrastructure` cycle!)* | **ALLOWED** *(entities, ports, policies, exceptions)* | Self | **ALLOWED** *(only in Spring Security / HTTP infra config if needed)* |

---

## 3. Frontend Feature & Layer Dependency Matrix

| Source \ Target | `api/` | `components/ui/` | `lib/` | `routes/` | `features/auth/` | `features/users/` | `features/audit/` |
|---|---|---|---|---|---|---|---|
| **`api/`** (`client.ts`, `generated/`) | Self | **FORBIDDEN** | **ALLOWED** (`problemDetailMapper`) | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`components/ui/`** | **FORBIDDEN** | Self | **ALLOWED** (`ProblemDetailPayload` type) | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`lib/`** | **FORBIDDEN** | **FORBIDDEN** | Self | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`routes/`** (App Shell) | **FORBIDDEN** | **ALLOWED** | **ALLOWED** | Self | **ALLOWED** *(public exports)* | **ALLOWED** *(public exports)* | **ALLOWED** *(public exports)* |
| **`features/auth/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | Self | **FORBIDDEN** | **FORBIDDEN** |
| **`features/users/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | **CONTROLLED** *(only `useAuth` context + `revokeSessionApi` until dedicated `/users/{id}/sessions/{sid}` contract is approved)* | Self | **ALLOWED** *(reusable `AuditEventsTable` component)* |
| **`features/audit/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | Self |

---

## 4. Dependency Upgrade Proposals (Not Installed — Awaiting Separate Human Approval Gate)

| Proposed Library | Scope | Benefits | Cost / Risk | Zero-Dependency Alternative Implemented Now |
|---|---|---|---|---|
| **ArchUnit** (`archunit-junit5`) | Backend test | Bytecode-level architecture rules, transitive dependency checks, freeze store | New Maven test dep (~2MB) | `ArchitectureBoundaryTest.java` (pure JDK `Files.walk` + import parser checking all module/layer rules on every `mvn test`) |
| **Testcontainers (PostgreSQL)** or **H2** | Backend test | True `@DataJpaTest` executing Hibernate SQL, Flyway `V1`/`V2`, `UserSearchRepository` Criteria queries, `trg_audit_events_immutable`, and `@Version` flush | Testcontainers needs Docker (`.agents/local-env.md` gated); H2 diverges from PostgreSQL `JSONB`/`PL/pgSQL` triggers | `RepositoryJpqlContractTest.java` (static JPQL + `@Param` verification) + `UserManagementServiceTest` flush verification |
| **TanStack Query** (`@tanstack/react-query`) | Frontend runtime | Built-in caching, deduplication, background invalidation for Phase 2–3 FX blotter & reference data | New runtime npm dep + bundle size + learning curve | Custom React hooks (`useSessions`, `useUserDirectory`, `useUserDetail`, `useAuditEvents`) inside `features/*/api/` |
| **React Router** (`react-router-dom`) | Frontend runtime | Nested routes, URL params, lazy code-splitting for Phase 2–3 (`fx-deals/:id`, `audit`) | New runtime npm dep | Extracted `AppLayout.tsx` + clean route table over existing `RouterContext.tsx` |
