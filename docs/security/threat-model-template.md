# Threat Model (STRIDE): `<Feature / Service>`

- **Scope & Trust Boundaries:** *(Client -> API Gateway -> Backend Service -> PostgreSQL / External API)*
- **Data Classification Handled:** `Internal` / `Confidential` / `Restricted`

| STRIDE | Threat Scenario | Likelihood / Impact | Concrete Mitigation | Verification |
|---|---|---|---|---|
| **Spoofing** | Forged/replayed token | Med / High | Strict JWT signature, issuer, exp validation | AuthN negative test |
| **Tampering** | Parameter/amount manipulation | Med / High | Server-side DTO validation + DB integrity checks | Integration test |
| **Repudiation** | Disputed sensitive mutation | Med / High | Append-only audit log with actor & `traceId` | Audit log check |
| **Info Disclosure** | IDOR or PII leak in logs/errors | High / High | Object-level AuthZ + RFC 7807 + log masking | IDOR & log scan |
| **Denial of Service** | Unbounded query / missing timeout | Med / Med | Pagination caps, rate limits, HTTP timeouts | Load / timeout test |
| **Elevation of Privilege** | Bypassing RBAC / Maker-Checker | Low / High | Centralized policy enforcement at service layer | Role matrix test |
