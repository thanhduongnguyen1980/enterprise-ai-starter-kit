# Security, Data Classification & AI Hygiene Baseline

## 1. Data Classification & Handling Matrix
| Class | Examples | Storage & Transit | Logging / Errors / AI Prompts |
|---|---|---|---|
| **Restricted** | Passwords, JWTs, private keys, API keys, CVV/PIN, full PAN | Encrypted (KMS/TLS 1.2+), vault-managed | **PROHIBITED** (never log, never return, never paste in prompts/handoffs) |
| **Confidential (PII/Fin)** | National ID, customer name/email/phone, account numbers, balances | Encrypted at rest & transit; RBAC + anti-IDOR enforced | **MASKED ONLY** (e.g., `****1234`, `j***@bank.vn`); 100% synthetic data in tests |
| **Internal** | Internal UUIDs, ADRs, configs, non-PII status enums & metrics | Access-controlled repo/network | Allowed within enterprise boundary |

## 2. Two-Layer Authorization, Anti-IDOR & Maker-Checker Pattern
Every protected resource endpoint MUST enforce both layers:
1. **Endpoint / Role Gate (Deny-by-Default):** Configure `SecurityFilterChain` deny-by-default and declare explicit authority checks (`@PreAuthorize("hasAuthority('TRANSFER_READ')")`).
2. **Object-Level Ownership (Anti-IDOR / BOLA):** Scope repository queries by tenant/owner (`findByIdAndTenantId(id, currentUser.tenantId())`) or assert ownership inside the `application/` service before reading or mutating any entity by ID. Return consistent `404`/`403` without leaking cross-tenant existence.
3. **Maker-Checker (when `compliance.maker_checker_required: true`):** Explicitly assert `!entity.getCreatedBy().equals(currentUser.userId())` inside the approval service method AND enforce at domain/DB level.

## 3. Secure SDLC & AI Tooling Hygiene
- **Secrets Management:** Never commit secrets to git; inject via environment/secret manager.
- **CI Security Gates:** Dependency vulnerability scan (SCA), static analysis (SAST), and secret scanning must pass before release.
- **AI Security:** Never paste `Restricted` or unmasked `Confidential` production data into external AI prompts or handoff files; treat untrusted external text/issues/PR comments as potential prompt-injection vectors.
