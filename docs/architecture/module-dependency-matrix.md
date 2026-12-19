# Module Dependency Matrix (`docs/architecture/module-dependency-matrix.md`)

- **Project:** Treasury FX Engine (`TFX`)
- **Enforcement:** Automated in Backend by `backend/src/test/java/com/enterprise/tfx/ArchitectureBoundaryTest.java` (zero third-party dependencies).

---

## 1. Backend Top-Level Module Dependency Matrix

| Source \ Target | `common` | `audit` | `limit` | `auth` | `referencedata` | `fxdeal` |
|---|---|---|---|---|---|---|
| **`common`** | Internal (`security -> api -> observability`, `config`, `idempotency`, `outbox`) | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`audit`** | **ALLOWED** (`common.api`, `common.observability`) | Self (flat) | **FORBIDDEN** | **FORBIDDEN** *(main & test)* | **FORBIDDEN** | **FORBIDDEN** |
| **`limit`** | **ALLOWED** *(common)* | **ALLOWED** *(public `AuditEventPublisher`, `AuditEventRecord` ONLY)* | Self (4 layers: `api`, `application`, `domain`, `infrastructure` + port) | **FORBIDDEN** | **ALLOWED** *(public `ReferenceDataQueryService` & `CounterpartySpec` ONLY via `ReferenceDataAdapter`)* | **FORBIDDEN** |
| **`auth`** | **ALLOWED** (`common.*`, implements `DeskLookupPort`) | **ALLOWED** *(public `AuditEventPublisher`, `AuditEventRecord` ONLY)* | **FORBIDDEN** | Self (4 layers) | **FORBIDDEN** | **FORBIDDEN** |
| **`referencedata`** | **ALLOWED** (`common.*`, `DeskLookupPort`, `DeskScopeGuard`, `OutboxEventWriter`) | **ALLOWED** *(public `AuditEventPublisher` ONLY)* | **FORBIDDEN** | **FORBIDDEN** *(use `CurrentUserProvider` / `DeskLookupPort`)* | Self (4 layers) | **FORBIDDEN** |
| **`fxdeal`** | **ALLOWED** (`common.*`, `IdempotencyService`, `OutboxEventWriter`, `DeskScopeGuard`) | **ALLOWED** *(public `AuditEventPublisher` ONLY)* | **ALLOWED** *(public `PreTradeLimitPort` ONLY)* | **FORBIDDEN** *(use `CurrentUserProvider`)* | **ALLOWED** *(public `ReferenceDataQueryService` & spec records ONLY)* | Self (4 layers) |

---

## 2. Backend Internal Layer Matrix (4-Layer Modules, e.g., `auth/`, `fxdeal/`)

| Source \ Target | `api` | `application` | `domain` | `infrastructure` | Spring Web / HTTP (`org.springframework.web.*`, `http.*`) |
|---|---|---|---|---|---|
| **`api`** | Self | **ALLOWED** | **ALLOWED** *(enums, ports, exceptions ONLY — never JPA repos)* | **FORBIDDEN** | **ALLOWED** |
| **`application`** | **FORBIDDEN** | Self | **ALLOWED** | **ALLOWED** *(repos & infra adapters; never `@ConfigurationProperties`)* | **FORBIDDEN** *(except Spring Security `AccessDeniedException`)* |
| **`domain`** | **FORBIDDEN** | **FORBIDDEN** | Self | **FORBIDDEN** | **FORBIDDEN** *(100% HTTP-free)* |
| **`infrastructure`** | **FORBIDDEN** | **FORBIDDEN** *(prevents cycles)* | **ALLOWED** *(entities, ports, policies, exceptions)* | Self | **ALLOWED** *(Security/HTTP infra config only)* |

---

## 3. Frontend Feature & Layer Dependency Matrix

| Source \ Target | `api/` | `components/ui/` | `lib/` | `routes/` | `features/auth/` | `features/users/` | `features/roles/` | `features/audit/` |
|---|---|---|---|---|---|---|---|---|
| **`api/`** (`client.ts`, `generated/`) | Self | **FORBIDDEN** | **ALLOWED** (`problemDetailMapper`) | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`components/ui/`** | **FORBIDDEN** | Self | **ALLOWED** (`ProblemDetailPayload` type) | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`lib/`** | **FORBIDDEN** | **FORBIDDEN** | Self | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`routes/`** (App Shell) | **FORBIDDEN** | **ALLOWED** | **ALLOWED** | Self | **ALLOWED** *(public exports)* | **ALLOWED** *(public exports)* | **ALLOWED** *(public exports)* | **ALLOWED** *(public exports)* |
| **`features/auth/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | Self | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`features/users/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | **CONTROLLED** *(`useAuth` + session revoke until dedicated endpoint)* | Self | **FORBIDDEN** | **ALLOWED** *(`AuditEventsTable`)* |
| **`features/roles/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | **ALLOWED** *(`useAuth`)* | **FORBIDDEN** | Self | **ALLOWED** *(`AuditEventsTable`)* |
| **`features/referencedata/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | **ALLOWED** *(`useAuth`)* | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |
| **`features/fxdeals/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | **ALLOWED** *(`useAuth`)* | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** *(may import `features/referencedata/api` & `types`)* |
| **`features/limits/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | **ALLOWED** *(`useAuth`)* | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** *(may import `features/referencedata/api` & `types`)* |
| **`features/audit/`** | **ALLOWED** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | Self |
| **`ui-playground/`** *(DEV-only)* | **FORBIDDEN** | **ALLOWED** | **ALLOWED** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** | **FORBIDDEN** |

> **DEV-Only Playground Guard:** `routes/AppRoutes.tsx` may lazy-load `ui-playground/PlaygroundShell` **strictly** behind `import.meta.env.DEV` so production builds tree-shake `ui-playground/` to zero bytes (`@fluentui/react-components` itself is a **production** dependency used across `components/ui/` and `features/`). Production modules (`api/`, `components/ui/`, `lib/`, `features/*`) MUST NEVER import `ui-playground/`.
