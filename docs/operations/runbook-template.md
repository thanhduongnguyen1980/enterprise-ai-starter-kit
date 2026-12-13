# Operational Runbook: `<Service Name>`

## 1. Health & Telemetry Endpoints
- **Liveness:** `/actuator/health/liveness`
- **Readiness:** `/actuator/health/readiness`
- **Metrics:** `/actuator/prometheus` (internal network only)

## 2. Key Alerts & First-Response Triage
| Alert | Severity | First Check | Immediate Mitigation |
|---|---|---|---|
| High 5xx Rate (>1% for 5m) | SEV-2 | Inspect traces by `traceId` & recent deploy | Roll back latest release if deploy-correlated |
| DB Connection Pool Exhausted | SEV-2 | Check slow queries / open transactions across I/O | Kill runaway query / scale read load / hotfix |

## 3. Rollback & Recovery
- **App Rollback:** Redeploy previous immutable container digest.
- **Database:** Verify Flyway migrations are expand-and-contract compatible; use PostgreSQL PITR only under incident commander approval.
