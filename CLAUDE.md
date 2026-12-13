# Claude Code Adapter

1. Always follow `AGENTS.md` as the primary repository constitution.
2. Read `project-profile.yaml` and the nearest `<module>/AGENTS.md` before proposing or editing code.
3. Load the matching role playbook from `.agents/roles/` (`architect.md`, `dev.md`, `qa-test.md`, or `ba.md`) based on the user's request.
4. For coding tasks, apply `.agents/skills/karpathy-guidelines/SKILL.md` and `.agents/skills/ponytail-enterprise/SKILL.md`.
5. For formal cross-agent review or audit sessions, load `.agents/workflows/cross-review.md` (max 2 remediation rounds; never self-approve merges).
