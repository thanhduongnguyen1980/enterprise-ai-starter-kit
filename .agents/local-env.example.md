# Local Workstation Constraints (Copy to `.agents/local-env.md` — Gitignored)

> Agents MUST read `.agents/local-env.md` before running builds, tests, or containers.

- **OS / Shell:** Windows 11 / PowerShell 7 (or Linux/macOS Bash)
- **RAM Cap:** Keep JVM Maven builds under `-Xmx2g`; do NOT run backend & frontend full suites in parallel.
- **Containers / Docker:** Do NOT auto-start Docker Desktop, Testcontainers, or Minikube without asking the user first.
- **Network / Proxy:** Offline-first where possible; do not pull large images or upgrade dependencies unexpectedly.
- **Execution Style:** Run narrow single-class / single-file tests before attempting full module builds.
