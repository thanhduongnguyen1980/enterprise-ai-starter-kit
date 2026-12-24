# Contributing to Treasury FX Engine (`TFX`)

Thank you for contributing. Follow the repository's engineering constitution and approval gates so changes stay safe, auditable, and easy to review.

## Before You Start

1. Read [AGENTS.md](./AGENTS.md) and the nearest module playbook:
   - Backend: [backend/AGENTS.md](./backend/AGENTS.md) and [backend/README.md](./backend/README.md)
   - Frontend: [frontend/AGENTS.md](./frontend/AGENTS.md) and [frontend/README.md](./frontend/README.md)
2. Copy `.env.example` to `.env` (gitignored) and `.agents/local-env.example.md` to `.agents/local-env.md` (gitignored) for local workstation constraints.
3. For new features or cross-module / API / DB changes, share a short plan and confirm alignment with approved ADRs ([docs/architecture/INDEX.md](./docs/architecture/INDEX.md)) and OpenAPI (`docs/architecture/openapi/tfx-v1.yaml`) before editing.

## Pull Request Workflow

1. Create a focused branch off `main` (e.g., `feat/<scope>`, `fix/<scope>`, `docs/<scope>`).
2. Keep diffs minimal and obey module boundaries enforced by `ArchitectureBoundaryTest` and `RepositoryJpqlContractTest`.
3. Never commit `.env`, credentials, tokens, private keys, or real PII/customer data.
4. Run the narrowest relevant verification commands from the module playbook and paste exact commands + outputs into the PR template ([.github/PULL_REQUEST_TEMPLATE.md](./.github/PULL_REQUEST_TEMPLATE.md)).
5. Complete the **Documentation Sync** checklist in the PR template: update matching SSOT docs under `docs/` when behavior, APIs, scripts, dependencies, or CI change, or explicitly state `No documentation update required` with a reason.

## Mandatory Approval Gates

Do **not** modify approved ADRs, published OpenAPI contracts, applied Flyway migrations, or security/RBAC policies—and do **not** add third-party dependencies or merge/deploy—without explicit maintainer sign-off (see [AGENTS.md](./AGENTS.md) §5).
