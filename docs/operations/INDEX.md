# Operations & CI/CD Index (`docs/operations/`)

> Consult for health probes, runtime config, local active testing, runbooks, or CI/CD pipelines.

- **Runbook Template:** [runbook-template.md](./runbook-template.md)
- **Local Test Guide & Runtime Config (`[CURRENT]`):** [local-manual-test-guide.md](./local-manual-test-guide.md) (incl. env vars, backend runtime guardrails & feature flags) + [scripts/run-active-test.ps1](../../scripts/run-active-test.ps1)
- **Config Sources (SSOT):** [.env.example](../../.env.example), `backend/src/main/resources/application.yml`, [backend/Dockerfile](../../backend/Dockerfile), [backend/entrypoint.sh](../../backend/entrypoint.sh), [observability-standards.md](../standards/observability-standards.md), [backend/pom.xml](../../backend/pom.xml), [frontend/pom.xml](../../frontend/pom.xml), root [pom.xml](../../pom.xml) + `.mvn/jvm.config` (`-Xmx2g`).
- **Session State:** [../SESSION_HANDOFF.md](../SESSION_HANDOFF.md)
- **CI/CD Workflows (`[CURRENT]`):**
  - [.github/workflows/ci.yml](../../.github/workflows/ci.yml) — Backend (Java 17/Maven) & Frontend (Node 20, OpenAPI drift check, `npm audit`, CodeQL, typecheck/lint/Vitest/build)
  - [.github/workflows/backend-ci-cd.yml](../../.github/workflows/backend-ci-cd.yml) — Backend CI & Render deploy hook (`main` / `workflow_dispatch`)
  - [.github/workflows/frontend-ci-cd.yml](../../.github/workflows/frontend-ci-cd.yml) — Frontend CI & Vercel deploy hook (`main` / `workflow_dispatch`)
