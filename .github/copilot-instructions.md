# GitHub Copilot Adapter

1. Follow `AGENTS.md` and `project-profile.yaml` as the primary repository constitution.
2. Path-scoped rules in `.github/instructions/` auto-load `backend/AGENTS.md` and `frontend/AGENTS.md` when editing module code.
3. Default role for implementation tasks: `.agents/roles/dev.md` (with `karpathy-guidelines` and `ponytail-enterprise` skills).
4. Consult `docs/standards/api-and-db-standards.md`, `docs/standards/observability-standards.md`, and `docs/security/security-baseline.md` whenever modifying APIs, Flyway migrations, auth, or telemetry.
5. For formal cross-agent review/handoff workflows, follow `.agents/workflows/cross-review.md` only when explicitly requested.
