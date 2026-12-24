# Treasury FX Engine (`TFX`) — Enterprise Monorepo

> **Architecture:** Modular Monolith (`com.enterprise.tfx`) + Feature-Based React 18 SPA, governed by Contract-First OpenAPI 3.1 (`docs/architecture/openapi/tfx-v1.yaml`), 8 approved ADRs (`ADR-0001..0008`), and 3-tier AI Agent governance (`AGENTS.md`).

## 1. Monorepo Structure

```text
.
├── AGENTS.md                       # Tier 1 Engineering Constitution (<= 60 lines)
├── project-profile.yaml            # Active stack, compliance (ISO/IEC 27001 + NHNN), domain settings
├── pom.xml                         # Root Maven aggregator (backend -> frontend sequential build)
├── backend/                        # Java 17 / Spring Boot 3.4.5 / PostgreSQL + Flyway
│   ├── AGENTS.md                   # Tier 2 Backend Playbook (4-layer DAG, security, testing)
│   └── src/main/java/com/enterprise/tfx/
│       ├── common/                 # Pure technical infra (RFC 7807, JWT/Security, W3C tracing, MaskingUtils, Idempotency/Outbox)
│       ├── auth/                   # Authentication, Sessions, User Management & Dynamic RBAC (api/application/domain/infrastructure)
│       ├── audit/                  # Append-only Audit Trail persistence & query API (flat module)
│       ├── limit/                  # Pre-trade Counterparty Limit Engine (port + domain + infrastructure, Wave 2B)
│       ├── referencedata/          # Currencies, Pairs, Counterparties, Books/STP, Holidays (4 layers)
│       └── fxdeal/                 # FX Spot Deal Lifecycle, Maker-Checker/STP, Cashflows (4 layers)
├── frontend/                       # React 18 / TypeScript 5 / Fluent 2 + Tailwind CSS v4 / Vite 6 / Vitest
│   ├── AGENTS.md                   # Tier 2 Frontend Playbook (feature-based structure, RFC 7807, a11y)
│   └── src/
│       ├── api/                    # Shared HTTP client (RAM JWT, 401 refresh, auth-epoch guard) & generated OpenAPI types
│       ├── components/ui/          # Reusable Fluent 2 UI primitives (Button, CommandBar, Input, Modal, PageHeader, StatusBadge, ErrorBanner, ErrorBoundary)
│       ├── features/               # Vertical features: auth/, users/, roles/, audit/, referencedata/, fxdeals/
│       ├── lib/                    # Pure utilities (problemDetailMapper, formatMoney, formatUtcDate)
│       ├── routes/                 # App Shell (AppLayout, AppRoutes, ProtectedRoute, RouterContext, useNavigationPermissions)
│       └── ui-playground/          # DEV-only Fluent 2 + Tailwind v4 living UI reference (/ui-playground)
├── docs/                           # Single Source of Truth (domain, architecture, security, standards, operations)
├── .agents/                        # Role playbooks (ba, architect, dev, qa-test), skills, cross-review workflow
└── scripts/                        # Sequential local test runner & project initialization helpers
```

## 2. Quick Build, Test & Run Commands (Windows PowerShell)

> Respect `.agents/local-env.md` (JVM `-Xmx2g`; **do not run Backend and Frontend full test suites concurrently**).

```powershell
# Full sequential test suite (Backend -> Frontend, offline)
.\mvnw.cmd -B -o test

# Full sequential build & package (Backend JAR + Frontend Vite dist, offline)
.\mvnw.cmd -B -o package

# Narrow verification
.\mvnw.cmd -B -o -pl backend test
.\mvnw.cmd -B -o -pl backend test "-Dtest=ArchitectureBoundaryTest"
.\mvnw.cmd -B -o -pl frontend package

# Regenerate OpenAPI TypeScript types after approved changes to tfx-v1.yaml
.\mvnw.cmd -pl frontend validate -Popenapi

# Local dev servers (requires gitignored .env copied from .env.example)
.\mvnw.cmd -pl backend spring-boot:run
.\mvnw.cmd -pl frontend validate -Pdev
```

## 3. Governance & Documentation Index

- **Engineering Constitution & Playbooks:** [AGENTS.md](./AGENTS.md) | [backend/AGENTS.md](./backend/AGENTS.md) | [frontend/AGENTS.md](./frontend/AGENTS.md)
- **Contributing & Module Quickstarts:** [CONTRIBUTING.md](./CONTRIBUTING.md) | [backend/README.md](./backend/README.md) | [frontend/README.md](./frontend/README.md)
- **Active Session Handover & Next Phase:** [docs/SESSION_HANDOFF.md](./docs/SESSION_HANDOFF.md)
- **Architecture SSOT, ADRs & RFCs:** [docs/architecture/INDEX.md](./docs/architecture/INDEX.md) | [docs/architecture/rfc/INDEX.md](./docs/architecture/rfc/INDEX.md) | [tfx-v1.yaml](./docs/architecture/openapi/tfx-v1.yaml)
- **Module & Layer Dependency Matrix:** [docs/architecture/module-dependency-matrix.md](./docs/architecture/module-dependency-matrix.md)
- **Domain, Security, Standards & Operations:** [docs/domain/INDEX.md](./docs/domain/INDEX.md) | [docs/security/INDEX.md](./docs/security/INDEX.md) | [docs/standards/INDEX.md](./docs/standards/INDEX.md) | [docs/operations/INDEX.md](./docs/operations/INDEX.md)
- **AI Tool Adapters & Scoped Rules:** Native `AGENTS.md` + `.agents/rules/{backend,frontend}.md` (Antigravity/Codex), `CLAUDE.md` (Claude Code), and `.github/copilot-instructions.md` + `.github/instructions/{backend,frontend}.instructions.md` (GitHub Copilot).
