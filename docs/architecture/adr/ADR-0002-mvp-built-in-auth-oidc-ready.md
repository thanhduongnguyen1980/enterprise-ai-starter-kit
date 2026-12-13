# ADR-0002: MVP Built-in Auth (RS256 RAM JWT + Rotating HttpOnly Refresh Cookie) Ready for Enterprise OIDC

- **Status:** `Approved`
- **Date:** `2026-12-14`
- **Owner:** `Software Architect / Security`
- **State Label:** `[TARGET]`

## 1. Context & Problem Statement
MVP requires secure login, session management, revocation, and RBAC + Desk-scoped Anti-IDOR without requiring a local Docker-hosted enterprise IdP (respecting `.agents/local-env.md`), while staying upgradeable to Enterprise SSO/OIDC + MFA in production.

## 2. Decision Drivers (NFRs & Constraints)
- **Security / Compliance:** Zero sensitive tokens in `localStorage` (`frontend/AGENTS.md`), deny-by-default `SecurityFilterChain`, brute-force lockout, refresh token reuse detection, immutable security audit events.
- **Operability:** Standalone local run against PostgreSQL 16 without mandatory Keycloak/Docker containers.
- **Evolution:** Business modules (`fxdeal`, `referencedata`, `audit`) must stay decoupled from credential storage.

## 3. Options Considered
### Option 1 (Option A — Selected): Built-in Auth Behind `CurrentUserProvider`
- **Pros:** Zero external IdP setup in MVP; strong browser security (15m RS256 Access JWT in React memory + 8h opaque Rotating Refresh Token in `HttpOnly; Secure; SameSite=Strict` cookie + DB `user_sessions` with `family_id` reuse detection); clean migration path to Spring OAuth2 Resource Server (OIDC).
- **Cons / Risks:** Must implement password hashing (Argon2id/BCrypt), lockout, and key rotation carefully in `auth/`.

### Option 2 (Option B): Immediate External OIDC/Keycloak Integration
- **Pros:** Offloads password policy, MFA, and SSO directly to enterprise IdP.
- **Cons / Risks:** Requires running Keycloak container locally and configuring realm/clients before basic MVP auth can run.

## 4. Decision
Adopt **Option 1 (Option A)** for MVP. All downstream modules read caller identity strictly via `com.enterprise.tfx.common.security.CurrentUserProvider` (`userId`, `roles`, `authorities`, `deskIds`).

## 5. Consequences & Migration Plan
- **Trade-offs:** Enterprise MFA/SSO deferred to production hardening (Wave 7) by swapping `auth/` token issuance for OIDC Resource Server validation while preserving `CurrentUserProvider`.
- **Follow-up tasks:** Define `/api/v1/auth/*` in `tfx-v1.yaml`; implement `V1__init_auth_and_audit.sql` and `auth/` module in Phase 1.
