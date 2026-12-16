# Claude Code Adapter

1. Follow `AGENTS.md` as the primary repository constitution and read `project-profile.yaml` + `docs/SESSION_HANDOFF.md` at session start.
2. Check `.agents/local-env.md` (if present) before running builds, tests, or containers.
3. Read the nearest `<module>/AGENTS.md` and load ONLY the matching role in `.agents/roles/` and relevant skills in `.agents/skills/`.
4. Respect Human Approval Gates in `AGENTS.md` §5; load `.agents/workflows/cross-review.md` only for formal cross-agent review sessions.
