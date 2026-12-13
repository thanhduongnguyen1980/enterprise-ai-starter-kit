---
name: security-review
description: Application security and compliance audit checklist covering OWASP, AuthZ/IDOR, PII masking, STRIDE, Maker-Checker, and AI/supply-chain hygiene.
---

# Security & Compliance Review Skill

## 1. Fast High-Impact Audit Checklist
1. **Authentication & Authorization:**
   - Every endpoint enforces explicit AuthN/AuthZ (deny-by-default).
   - Object-level authorization (IDOR/BOLA) verified: caller cannot read/mutate another tenant's or user's resource by swapping IDs.
   - Sensitive financial/admin mutations enforce Maker-Checker where configured in `project-profile.yaml`.
2. **Input & Injection Defense:**
   - Strict schema/DTO validation at controller boundaries; parameterized queries only (no dynamic SQL concatenation).
   - Safe deserialization, SSRF URL allowlisting for outbound calls, and XSS encoding on frontend.
3. **Data Protection & Secrets:**
   - Zero hardcoded secrets, keys, or tokens in code, tests, or handoff files.
   - Classify sensitive fields (PII, credentials, financial identifiers): mask in logs, encrypt in transit (TLS 1.2+) and at rest.
4. **Error & Dependency Hygiene:**
   - Return RFC 7807 error payloads without stack traces, SQL fragments, or internal hostnames.
   - Flag any new dependency for license, maintenance status, and known CVEs before approval.

## 2. Output Format
Report findings by severity (`BLOCKER` / `MAJOR` / `MINOR`) with exact `file:line`, exploit scenario, and minimal concrete remediation.
