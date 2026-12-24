# Backend Service (`tfx-backend`)

Spring Boot 3.4.5 (Java 17) Modular Monolith (`com.enterprise.tfx`) backed by PostgreSQL 16+ and Flyway.

> For architecture boundaries, invariants, and AI rules, read [AGENTS.md](./AGENTS.md). For full runtime configuration and active test flows, see [docs/operations/local-manual-test-guide.md](../docs/operations/local-manual-test-guide.md).

## Prerequisites

- Java 17 (Temurin or equivalent)
- Maven Wrapper (`./mvnw` on Unix, `.\mvnw.cmd` on Windows)
- PostgreSQL 16+ connection (copy root `.env.example` to `.env` — never commit `.env`)

## Environment & Configuration

Copy `.env.example` at the repo root to `.env` and populate required variables (`TFX_DB_URL`, `TFX_FLYWAY_URL`, `TFX_DB_USERNAME`, `TFX_DB_PASSWORD`, `TFX_FLYWAY_USERNAME`, `TFX_FLYWAY_PASSWORD`, JWT PEM keys, and optional `ENABLE_OTEL_AGENT` / OTLP settings). Do not store real secrets in repository files.

## Run Locally

From the repository root (PowerShell):

```powershell
.\mvnw.cmd -pl backend spring-boot:run
```

## Build & Verify (Offline-First, `-Xmx2g`)

```powershell
# Compile tests only
.\mvnw.cmd -B -o -pl backend test-compile

# Run architecture & JPQL contract guards
.\mvnw.cmd -B -o -pl backend test "-Dtest=ArchitectureBoundaryTest,RepositoryJpqlContractTest"

# Full backend test suite (do not run in parallel with frontend full suite)
.\mvnw.cmd -B -o -pl backend test
```

> `spotbugs-maven-plugin` is configured with `failOnError=false` in `backend/pom.xml` and is not invoked by `.github/workflows/ci.yml`. See [.agents/skills/backend-patterns/references/static-analysis.md](../.agents/skills/backend-patterns/references/static-analysis.md) for explicit checks.
