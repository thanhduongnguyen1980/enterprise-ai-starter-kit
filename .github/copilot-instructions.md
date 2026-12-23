# GitHub Copilot Adapter

1. Follow `AGENTS.md` as the primary repository constitution and read `project-profile.yaml` + `docs/SESSION_HANDOFF.md` at session start.
2. Check `.agents/local-env.md` (if present) before running builds, tests, or containers.
3. Path-scoped rules in `.github/instructions/` auto-load `backend/AGENTS.md` and `frontend/AGENTS.md` when editing module code.
4. Default role for implementation: `.agents/roles/dev.md` (`karpathy-guidelines` / `ponytail-enterprise` on demand); respect `AGENTS.md` §5 Approval Gates.
