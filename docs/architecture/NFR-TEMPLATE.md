# Non-Functional Requirements (NFR) Baseline

| Category | Target / Constraint | Verification Method |
|---|---|---|
| **Security & Compliance** | AuthN/AuthZ, PII masking, ISO 27001 / PCI-DSS controls | Security review + SAST/SCA + negative tests |
| **Data Integrity** | ACID transactions, `BigDecimal` exact math, reconciliation checks | Integration & concurrency tests |
| **Availability & Resilience** | Explicit timeouts, bounded retries, graceful degradation | Fault-injection / timeout tests |
| **Latency & Throughput** | P95 API latency `< TBD ms`, peak TPS `< TBD >` | Load test / benchmark |
| **Observability & Audit** | JSON logs, W3C `traceId`, RED metrics, append-only audit log | Telemetry & log inspection |
| **Backup & Recovery** | RPO `< TBD >`, RTO `< TBD >`, PITR enabled on PostgreSQL | Periodic DR restore drill |
