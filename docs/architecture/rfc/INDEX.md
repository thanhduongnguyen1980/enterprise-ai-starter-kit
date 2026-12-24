# Cross-Team Interface RFC Index (`docs/architecture/rfc/`)

> Formal **Request for Comments (RFC)** registry for **external system interface contracts** (REST APIs, domain events, or hybrid integrations). Use ADRs (`../adr/`) for internal TFX architecture decisions; use RFCs here when negotiating contracts with external teams or third-party systems.

## 1. Lifecycle States

`proposed` -> `in_review` -> `accepted` -> `implemented` (or `rejected`)

- **`proposed`:** Drafted from [RFC-TEMPLATE.md](./RFC-TEMPLATE.md) with consumer needs, proposed schemas, error format (RFC 7807 / event envelope), SLAs, and security requirements.
- **`in_review`:** Shared with target external team / compliance / security owners.
- **`accepted`:** Signed off by both sides (satisfies Human Approval Gate in `AGENTS.md` §5).
- **`implemented`:** External endpoint/stream live, TFX adapter + contract tests verified, and matching OpenAPI/AsyncAPI SSOT synced.
- **`rejected`:** Declined or superseded by another RFC/ADR.

## 2. RFC Registry

| RFC ID | Target System | Interface Type | Status | State Label | Related Module / ADR |
|---|---|---|---|---|---|
| *(None yet)* | *Candidate Wave 3B+: Settlement / SSI / ISO 20022, External OIDC IdP, Outbox Message Broker* | `synchronous_rest` \| `asynchronous_event` \| `hybrid` | `TBD` | `[TARGET]` | `ADR-0002`, `ADR-0005`, `ADR-0006` |

## 3. How to Create a New RFC

1. Copy [RFC-TEMPLATE.md](./RFC-TEMPLATE.md) to `docs/architecture/rfc/RFC-XXX-<short-slug>.md` using the next sequential number.
2. Complete frontmatter (`id`, `target_system`, `interface_type`, `status`, `state_label`, `owner`, `date`).
3. Keep the contract consumer-driven and bounded behind a domain port (`domain/` interface + `infrastructure/` adapter) per `ADR-0001`.
4. Register the new RFC in Section 2 above and submit for human review (do **not** modify approved contracts or add external integrations without explicit approval per `AGENTS.md` §5).
