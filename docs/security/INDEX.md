# Security & Compliance Index (`docs/security/`)

> Consult when touching authentication, authorization, PII/financial data, cryptography, external integrations, or AI tooling.

- **Security & Data Classification Baseline:** [security-baseline.md](./security-baseline.md)
- **RBAC Authorization Governance (`[CURRENT]` — `ADR-0007` Model 1 MVP Implemented; Model 2 Maker-Checker `[TARGET]` before Staging/Prod):**
  - [rbac-permission-catalog.md](./rbac-permission-catalog.md) — Standardized Permission Catalog, Resource × Action Matrix & Permission-Level SoD Rules
  - [rbac-security-governance.md](./rbac-security-governance.md) — Role Lifecycle, Permission Change Workflow (Model 1 + Model 2 Upgrade Spec) & Privileged Safeguards
- **STRIDE Threat Model Template:** [threat-model-template.md](./threat-model-template.md)
- **Active Threat Models:**
  - [threat-model-mvp.md](./threat-model-mvp.md) — Treasury FX Engine (`TFX`) MVP STRIDE Threat Model
