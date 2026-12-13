# 04 — Lộ trình Triển khai MVP & Kế hoạch Công việc (MVP Roadmap & Tasks)

- **Dự án:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx`
- **Trạng thái tài liệu:** `[PROPOSED — SCOPE CONFIRMED]` (Phản ánh đầy đủ 6 quyết định đã chốt: FX Spot trước, 4 mắt mặc định + STP có setup, Auth phương án A, khung `PreTradeLimitPort` chờ sẵn, gỡ `PCI-DSS`, Anti-IDOR trong cùng `DESK`)
- **Ràng buộc thực thi cục bộ:** Tuân thủ `.agents/local-env.md` (Maven `-Xmx2g`, không chạy song song full suite BE+FE, xin phép trước khi bật Docker/Testcontainers) và `AGENTS.md` (Human Approval Gates)
- **Tài liệu liên quan:** [README.md](./README.md) | [01-prd-analysis.md](./01-prd-analysis.md) | [02-system-architecture.md](./02-system-architecture.md) | [03-data-and-api-contracts.md](./03-data-and-api-contracts.md)

---

## 1. Chiến lược Phân kỳ & Đồ thị Phụ thuộc (Phase Dependency Graph `[CONFIRMED]`)

```mermaid
flowchart LR
    P0["Phase 0: Dong bo SSOT, OpenAPI 3.1 & Bootstrap Khung Nen (Gate G0-G3)"]
    P1["Phase 1: Auth Phuong an A, Quan ly Phien, RBAC & Audit (Wave 1A)"]
    P2["Phase 2: Reference Data + STP Config, Idempotency & Limit Hook (Wave 1B)"]
    P3["Phase 3: FX Spot Core, 4-Eyes/STP, Anti-IDOR Desk & Blotter (Wave 2A)"]
    P4["Phase 4: Hardening, Negative Tests, Observability & UAT (Gate G5 MVP)"]
    W2B["Wave 2B: Counterparty Limit Engine (V5 + FOR UPDATE + Fail-Closed)"]
    POST["Wave 3-7: Settlement/ISO 20022, GL/EOD, Risk VaR/ES, MM/Derivatives, AWS"]

    P0 --> P1
    P1 --> P2
    P2 --> P3
    P3 --> P4
    P4 -. "Kich hoat tiep theo" .-> W2B
    W2B -. "Mo rong theo Wave" .-> POST
```

---

## 2. Kế hoạch Triển khai Chi tiết theo Phase (Work Breakdown Structure)

### Phase 0: Đồng bộ SSOT, Khóa OpenAPI 3.1 & Khởi tạo Khung Nền (Gate G0–G3)
**Mục tiêu:** Ghi nhận các quyết định đã chốt vào SSOT chính thức, khóa hợp đồng OpenAPI 3.1 và dựng khung ứng dụng rỗng chạy sạch build, RFC 7807 và health probe.

| Task ID | Công việc cụ thể | Phụ thuộc | Đầu ra & Tiêu chí Hoàn thành (Acceptance Criteria) |
|---|---|---|---|
| **T0.1** | **Đồng bộ Quyết định vào SSOT:** Cập nhật `project-profile.yaml` (`maker_checker_required: true`, gỡ `PCI-DSS`); tạo 6 file ADR chính thức trong `docs/architecture/adr/` (`ADR-0001`..`ADR-0006`); cập nhật `docs/architecture/open-decisions.md` và spec nghiệp vụ trong `docs/domain/`. | Xác nhận triển khai Phase 0 | `project-profile.yaml` & `docs/` phản ánh chính xác 6 quyết định đã chốt. |
| **T0.2** | **Soạn Hợp đồng OpenAPI 3.1 (`Contract-First`):** Viết `docs/architecture/openapi/tfx-v1.yaml` bao phủ `/auth`, `/reference-data` (kèm STP config), `/fx-deals`, `/audit-events`, Pagination Envelope và RFC 7807 `ProblemDetail`. | T0.1 | Spec pass OpenAPI lint; mọi tiền/tỷ giá là `string`; các lệnh tạo/chuyển trạng thái FX yêu cầu `Idempotency-Key`. |
| **T0.3** | **Khởi tạo Khung Backend (`backend/`):** Tạo `pom.xml` (Java 17, Spring Boot 3.x, Spring Security, JPA, PostgreSQL, Flyway, Actuator, Micrometer/Prometheus, OpenTelemetry, Validation, JUnit 5/AssertJ) + lớp `com.enterprise.tfx.common.*` (`GlobalExceptionHandler` RFC 7807, `ClockConfig` UTC, `MaskingUtils`, `TraceCorrelationFilter`, `AuditEventPublisher`). | T0.2 | `./mvnw -f backend/pom.xml test-compile` pass; unit test chứng minh mọi lỗi trả đúng RFC 7807 kèm `traceId`, không lộ stack trace; `/actuator/health/liveness` trả `200`. |
| **T0.4** | **Khởi tạo Khung Frontend (`frontend/`):** Tạo `package.json` (React 18, TypeScript 5 strict, Vite, Vitest, RTL, script `generate:openapi`), sinh code vào `src/api/generated/`, xây `src/api/client.ts` (RFC 7807 parser, `traceparent`, `credentials: 'include'`) và bộ `src/components/ui/` cơ bản (`ErrorBanner` hiển thị `traceId`, `Button`, `Input`). | T0.2 | `npm --prefix frontend run typecheck`, `lint`, `test` pass; test chứng minh `client.ts` map đúng RFC 7807 & field errors. |
| **T0.5** | **Thiết lập CI Cơ bản (`.github/workflows/`):** Pipeline kiểm tra Backend compile/unit test, Frontend typecheck/lint/test, và secret/SCA scan. | T0.3, T0.4 | Workflow hợp lệ, tách job BE/FE, không có `continue-on-error` che giấu lỗi. |

---

### Phase 1: Xác thực Phương án A, Quản lý Phiên, RBAC & Audit Bất biến (Wave 1A)
**Mục tiêu:** Hoàn thiện đăng nhập, quay vòng Refresh Token an toàn, bảo vệ deny-by-default và ghi `audit_events` append-only.

| Task ID | Công việc cụ thể | Phụ thuộc | Đầu ra & Tiêu chí Hoàn thành (Acceptance Criteria) |
|---|---|---|---|
| **T1.1** | **Flyway `V1__init_auth_and_audit.sql`:** Tạo `users`, `roles`, `user_roles`, `desks`, `user_desks`, `user_sessions`, `audit_events` đúng chuẩn DDL; script cấp quyền chỉ `INSERT/SELECT` cho `tfx_app` trên `audit_events`; seed dữ liệu **100% synthetic** cho DEV (2 Desk: `FX_HCM`, `FX_HN`; các vai trò Trader, Supervisor, Risk, BO, Finance, Auditor, Admin). | T0.3 | Migration chạy sạch trên PostgreSQL 16; kiểm chứng `UPDATE`/`DELETE` trên `audit_events` bị DB từ chối với role `tfx_app`. |
| **T1.2** | **Backend `auth/` (Phương án A):** Implement `POST /auth/login` (Argon2id/BCrypt + lockout 5 lần), RS256 Access JWT (15m) + `HttpOnly; Secure; SameSite=Strict` Refresh Cookie (8h), `POST /auth/refresh` (Rotation + `FOR UPDATE` + Reuse Detection thu hồi cả `family_id`), `/logout`, `/logout-all`, `/me`, `/sessions`. | T1.1 | Unit test + `@WebMvcTest` đạt `AC-AUTH-01`, `AC-AUTH-02`, `AC-AUTH-03`; kiểm tra log không chứa mật khẩu/JWT/refresh token. |
| **T1.3** | **Backend Security Guardrails:** `SecurityFilterChain` deny-by-default, `JwtAuthenticationFilter`, `CurrentUserProvider` (interface tách rời `auth/`), `DeskScopeGuard` (chống IDOR theo Desk), ghi `audit_events` cho các sự kiện đăng nhập/khóa/reuse/thu hồi phiên. | T1.2 | Request không token trả `401` RFC 7807; sai role trả `403` RFC 7807; đủ bản ghi `audit_events` kèm `trace_id`. |
| **T1.4** | **Frontend `features/auth/`:** `AuthProvider` (Access JWT chỉ giữ trong RAM + silent refresh qua cookie), `LoginForm`, `ProtectedRoute`, màn hình quản lý phiên & nút Đăng xuất tất cả thiết bị. | T0.4, T1.2 | Vitest + RTL tests: xử lý đủ `loading/error/success`, hiện thông báo khóa tài khoản + `traceId`, xác nhận `localStorage` không chứa token. |

---

### Phase 2: Dữ liệu Tham chiếu + STP Config, Idempotency & Khung Limit Hook (Wave 1B)
**Mục tiêu:** Xây dựng lớp chống trùng lặp giao dịch, kho dữ liệu tham chiếu + cấu hình STP trên Book, và cổng kiến trúc `PreTradeLimitPort` chờ sẵn cho Wave 2B.

| Task ID | Công việc cụ thể | Phụ thuộc | Đầu ra & Tiêu chí Hoàn thành (Acceptance Criteria) |
|---|---|---|---|
| **T2.1** | **Flyway `V2__init_idempotency_and_outbox.sql` + Infrastructure:** Tạo `idempotency_records`, `outbox_events`; xây `IdempotencyService` (SHA-256 canonical body, replay, `409 IDEMPOTENCY_CONFLICT`, `409 IDEMPOTENCY_IN_PROGRESS`) và `OutboxEventWriter`. | T1.1 | Test xác nhận replay nguyên bản khi trùng key+body và trả `409` RFC 7807 khi đổi body. |
| **T2.2** | **Flyway `V3__init_reference_data.sql`:** Tạo `currencies`, `currency_pairs`, `books` (gồm `stp_enabled BOOLEAN DEFAULT FALSE`, `stp_max_amount_vnd`), `counterparties`, `holiday_calendars`; seed dữ liệu **synthetic** (VND, USD, EUR, JPY; 4 cặp tiền; 2 Desk + 3 Books gồm 1 Book mặc định 4 mắt và 1 Book mẫu test STP; 4 đối tác; lịch nghỉ mẫu). | T2.1 | Migration chạy sạch; kiểm chứng `stp_enabled` mặc định là `false`. |
| **T2.3** | **Backend `referencedata/` & `limit/` (Architecture-Ready Hook):** Implement API tra cứu cặp tiền, đối tác, sổ giao dịch (lọc theo Desk); API `PATCH /books/{bookId}/stp-config` cho `SYSTEM_ADMIN` (ghi audit trước/sau); `BusinessDayCalculator` (cuối tuần + ngày nghỉ 2 đồng tiền); khai báo `PreTradeLimitPort` + `NoOpPreTradeLimitAdapter` (`tfx.features.limit-check.enabled=false`) trả `LimitCheckResult.SKIPPED_MVP` kèm comment nợ kỹ thuật rõ ràng cho Wave 2B. | T2.2, T1.3 | Unit test `BusinessDayCalculator` (cuối tuần, lễ VN/Mỹ); test `PATCH stp-config` kiểm tra quyền `403` với `FO_TRADER` & ghi `audit_events`; test xác nhận `NoOpPreTradeLimitAdapter` trả `SKIPPED_MVP` (không trả `PASSED`). |

---

### Phase 3: Giao dịch FX Spot, 4 Mắt + STP, Anti-IDOR cùng Desk & Blotter (Wave 2A)
**Mục tiêu:** Hoàn thiện trọn vẹn luồng nghiệp vụ FX Spot từ nhập lệnh, tính 2 legs bằng `BigDecimal`, duyệt 4 mắt mặc định / đi thẳng khi bật STP, Anti-IDOR trong cùng `DESK`, Blotter và tra cứu Audit.

| Task ID | Công việc cụ thể | Phụ thuộc | Đầu ra & Tiêu chí Hoàn thành (Acceptance Criteria) |
|---|---|---|---|
| **T3.1** | **Flyway `V4__init_fx_deals.sql`:** Tạo `fx_deals` (kèm `approval_mode`, `limit_check_status` và DB Constraint `chk_fx_deals_approval_sod`), `fx_deal_legs`, `contractual_cashflows`, `trade_events` cùng các index cho Desk/Status/Date. | T2.2 | Migration chạy sạch; kiểm chứng DB chặn `MAKER_CHECKER` có `approved_by == created_by` và chặn `STP_AUTO` có `approved_by IS NOT NULL`. |
| **T3.2** | **Backend `fxdeal/domain`:** Xây `FxCalculator` (`BigDecimal`, scale tiền tệ, `HALF_UP`, sinh 2 legs đối nghịch), `FxDealStateMachine`, `StpPolicyEvaluator` (đánh giá `books.stp_enabled` & `stp_max_amount_vnd`), kiểm tra biên độ tỷ giá `max_tolerance_bps`. | T3.1 | Bộ **Independent Calculation Unit Tests** (Doc 1 Trang 49: `1,000,000 USD @ 25,000 = 25,000,000,000 VND`, làm tròn biên, `BUY`/`SELL`, ngày lễ, vượt tolerance) + Unit tests cho `StpPolicyEvaluator` (tắt -> 4 mắt; bật + trong trần -> STP; bật + vượt trần -> 4 mắt). |
| **T3.3** | **Backend `fxdeal/application` & `api`:** Implement `POST /fx-deals`, `GET /fx-deals` (phân trang max 100 + filter + **Anti-IDOR cùng Desk**), `GET /fx-deals/{id}`, `PUT /fx-deals/{id}` (`DRAFT`), `/submit` (gọi `PreTradeLimitPort` + `StpPolicyEvaluator` -> `PENDING_APPROVAL` hoặc `BOOKED (STP_AUTO)`), `/approve` (Maker-Checker + `@Version` + 2 `contractual_cashflows` + `outbox_events`), `/reject` (bắt buộc `reason`), `/cancel`. | T2.1, T2.3, T3.2 | `@WebMvcTest` + Service tests phủ 100% `AC-FX-01..AC-FX-05`: Default 4-eyes, STP auto-book, Idempotency replay/conflict, Cross-Desk IDOR bị chặn & Same-Desk Trader xem được, Maker tự duyệt bị `403`, Optimistic lock `409`. |
| **T3.4** | **Backend `audit/` Query API:** Implement `GET /api/v1/audit-events` phân trang & lọc theo `resourceType`, `resourceId`, `actorId`, `traceId`, thời gian UTC (chỉ cho `AUDIT_READ`). | T1.1, T1.3 | Test xác nhận `FO_TRADER` bị `403`, `AUDITOR` tra được trọn chuỗi tạo -> nộp -> duyệt/STP của 1 `dealId`. |
| **T3.5** | **Frontend `features/fx-deals/` & `audit/`:** Regenerate OpenAPI client; xây `DealCaptureForm` (input tiền dạng `string`, gắn `Idempotency-Key`, map lỗi RFC 7807 + `traceId`), `DealBlotter` (phân trang, filter, hiển thị tách bạch 3 trục trạng thái + badge `4-Eyes`/`STP`), `DealDetailDrawer` (2 legs, `contractualCashflows`, lịch sử `tradeEvents`, nút Approve/Reject ẩn/disable nếu là Maker và bắt buộc nhập lý do khi Reject/Cancel), màn hình `AuditTrailTable`. | T1.4, T3.3, T3.4 | Vitest + RTL tests: Capture Form (validation + RFC 7807 banner), Blotter (loading/empty/error/data), Approval (chặn tự duyệt cho Maker, bắt buộc lý do khi Reject). |

---

### Phase 4: Hardening, Negative Tests, Observability & UAT Readiness (Gate G5 MVP)
**Mục tiêu:** Kiểm chứng toàn diện trước khi nghiệm thu MVP và chuẩn bị mở Wave 2B (Limits) & Wave 3 (Settlement).

| Task ID | Công việc cụ thể | Phụ thuộc | Đầu ra & Tiêu chí Hoàn thành (Acceptance Criteria) |
|---|---|---|---|
| **T4.1** | **Kiểm tra Observability & Telemetry:** Chạy E2E cả 2 nhánh (4-Eyes & STP); đối chiếu `traceId` xuyên suốt Browser -> JSON Logs -> `audit_events` -> `outbox_events`; xác minh `/actuator/prometheus` không chứa tag high-cardinality (`userId`, `dealId`, `traceId`). | T3.5 | Log JSON sạch (0 secret, 0 unmasked PII), `traceId` khớp 100%, Prometheus tags hợp lệ. |
| **T4.2** | **Bộ Kiểm thử Negative & Concurrency:** (1) Trùng `Idempotency-Key` đổi payload -> `409`, (2) 2 Checker cùng duyệt 1 deal -> `@Version` trả `409`, (3) Dùng lại Refresh Token cũ -> thu hồi cả `family_id`, (4) Truy cập chéo Desk -> `403`/`404`, (5) Maker tự duyệt -> `403` + audit `DENIED`, (6) Book tắt STP không bao giờ nhảy thẳng `BOOKED`. | T3.5 | 100% ca test P1 Critical pass; 0 defect Blocker/Critical còn mở. |
| **T4.3** | **UAT Walkthrough & Tài liệu Vận hành MVP:** Chạy kịch bản UAT mẫu (`UAT-FX-001`, `003`, `010` + STP test) với Business Owner; tạo runbook cơ bản trong `docs/operations/`; lập báo cáo nghiệm thu MVP. | T4.1, T4.2 | UAT Sign-off + ghi nhận rõ phạm vi Wave 2B (Limit Engine) là hạng mục tiếp theo. |

---

## 3. Quy trình Thực thi & Ràng buộc Môi trường Phát triển

1. **Nhịp độ Contract-First:** Cập nhật `docs/architecture/openapi/tfx-v1.yaml` -> Review -> Regenerate `frontend/src/api/generated/` -> Code Backend & Frontend -> Kiểm thử.
2. **Kỷ luật máy cục bộ (`.agents/local-env.md`):**
   - Giới hạn JVM Maven `-Xmx2g`; **không chạy song song** full test suite BE và FE cùng lúc.
   - Chạy kiểm thử hẹp trước (`./mvnw -f backend/pom.xml test -Dtest=<TestClass>` và `npm --prefix frontend run test -- <file>`).
   - **Hỏi ý kiến người dùng trước khi bật Docker / Testcontainers** cho persistence test PostgreSQL.
3. **Human Approval Gates (`AGENTS.md` Mục 5):** Dừng xác nhận trước khi sửa ADR/OpenAPI đã duyệt, thêm dependency mới, chạy lệnh hủy diệt, commit/push hoặc chạm Staging/Production.

---

## 4. Ma trận Rủi ro MVP & Biện pháp Giảm thiểu

| Mã Rủi ro | Mô tả Rủi ro | Mức độ | Biện pháp Giảm thiểu |
|---|---|---|---|
| **R-MVP-01** | **Lạm dụng hoặc cấu hình sai cờ STP** khiến giao dịch giá trị lớn lọt qua duyệt 4 mắt | Cao | Mặc định `books.stp_enabled = FALSE`; chỉ `SYSTEM_ADMIN` (hoặc Business Control) được bật qua API có audit trước/sau; bắt buộc trần `stp_max_amount_vnd`; tách rõ `approval_mode = STP_AUTO` & `approved_by = NULL` trong DB & báo cáo kiểm toán. |
| **R-MVP-02** | **Hiểu nhầm giao dịch MVP đã qua kiểm tra hạn mức** dù Limit Engine chưa bật | Cao | `NoOpPreTradeLimitAdapter` trả rõ `SKIPPED_MVP` (tuyệt đối không trả `PASSED`) và lưu công khai trên `fx_deals.limit_check_status`, API response và `audit_events`. |
| **R-MVP-03** | **Sai lệch tính toán tiền tệ / làm tròn** | Rất cao | 100% phép tính nằm ở Backend bằng `BigDecimal`; Frontend chỉ xử lý chuỗi `string`; chạy bộ Independent Calculation Tests ở T3.2. |
| **R-MVP-04** | **Rò rỉ Token / PII / Truy cập chéo Desk** | Rất cao | Access JWT chỉ lưu RAM, Refresh trong `HttpOnly` cookie, lọc cứng `desk_id IN user.deskIds()`, Maker-Checker kép (Service + DB), `MaskingUtils` cho log. |
| **R-MVP-05** | **Khó cắm Limit Engine (Wave 2B) hoặc SSO (Production)** | Trung bình | Tách sẵn `PreTradeLimitPort` trong `limit/` và `CurrentUserProvider` trong `common/security/`; `fxdeal/` không phụ thuộc vào bảng `users` hay chi tiết hạn mức. |

---

## 5. Checklist Nghiệm thu MVP (Exit Criteria & Verification Gate)

- [ ] **Nghiệp vụ FX Spot & Tính toán:** Tạo/sửa (`DRAFT`), nộp (`SUBMIT`), duyệt (`APPROVE`), từ chối (`REJECT`), hủy (`CANCEL`) đúng state machine; 100% Independent Calculation Tests (`BigDecimal`, ngày lễ, biên độ tỷ giá) pass; mọi deal `BOOKED` sinh đúng 2 `contractual_cashflows` và tách 3 trục trạng thái.
- [ ] **4 Mắt & STP:** Mặc định 100% giao dịch vào `PENDING_APPROVAL` và chặn Maker tự duyệt (cả Service + DB constraint); chỉ đi thẳng `BOOKED (STP_AUTO)` khi Book bật `stp_enabled = true` và nằm trong trần `stp_max_amount_vnd`, có đủ dấu vết `audit_events`.
- [ ] **Limit Architecture Hook:** `fxdeal/` gọi qua `PreTradeLimitPort`, ghi nhận trung thực `limitCheckStatus = SKIPPED_MVP` (không giả mạo `PASSED`), sẵn sàng thay adapter ở Wave 2B.
- [ ] **Auth (Phương án A) & Anti-IDOR:** Login, Refresh Rotation, Reuse Detection, Lockout, Logout/Sessions pass test; `localStorage` không chứa token; Trader cùng Desk xem được nhau, truy cập chéo Desk bị chặn `403`/`404` + ghi audit `DENIED`.
- [ ] **Idempotency & Concurrency:** `Idempotency-Key` pass cả replay lẫn `409` khi đổi payload; `@Version` chống duyệt/sửa đồng thời trả `409`.
- [ ] **RFC 7807, Audit & Observability:** 100% lỗi trả RFC 7807 kèm `traceId`, không lộ stack trace/SQL; `audit_events` append-only (không `UPDATE`/`DELETE`), không chứa bí mật/PII chưa che; Prometheus metrics không có tag high-cardinality; tuân thủ **ISO/IEC 27001** (không dùng `PCI-DSS`).
- [ ] **Verification Gate:** Maven compile/test (`-Xmx2g`), Frontend typecheck/lint/Vitest xanh; `frontend/src/api/generated/` khớp `docs/architecture/openapi/tfx-v1.yaml`.

---

## 6. Lộ trình Mở rộng Hậu MVP (Wave 2B -> Wave 7 `[TARGET]`)

- **Wave 2B (Ưu tiên ngay sau MVP) — Counterparty Limit Engine:** Thêm Flyway `V5__init_limits.sql` (`counterparty_limits`, `limit_reservations` với `CHECK (reserved + utilized <= limit)`), implement `DatabasePreTradeLimitAdapter` (`SELECT ... FOR UPDATE` + `lock_timeout = 3s` + Fail-Closed + Limit Override workflow), bổ sung `/api/v1/limits`, bật `tfx.features.limit-check.enabled=true` và chạy concurrency test `RES-007`.
- **Wave 3 — Settlement, Payment Hub & SWIFT ISO 20022:** Outbox Relay đọc `FxDealBooked` từ `outbox_events` -> `SettlementObligation` -> SSI (Maker-Checker) -> Payment Orchestrator (`pacs.008`/`009`, `pacs.002`, `camt.053`), trạng thái `UNKNOWN_RECONCILING` & đối soát sao kê.
- **Wave 4 — Treasury Accounting Subledger, GL & EOD:** Accounting Rule Engine (versioned) -> Journal Nợ/Có cân bằng -> GL Interface & EOD có checkpoint/rerun an toàn.
- **Wave 5 — Market Risk, Valuation, VaR / Expected Shortfall:** Position/Market Data snapshots có `run_id` & `model_version`, P&L Explain và IPV.
- **Wave 6 — Mở rộng Sản phẩm:** Money Market (`mmdeal/` — Actual/365, accrual), FX Forward/Swap (tận dụng `fx_deal_legs`), Fixed Income/Securities, IRS/CCS Derivatives.
- **Wave 7 — Hybrid Cloud Expansion (AWS) & Enterprise SSO/MFA:** Nâng cấp `CurrentUserProvider` sang OAuth2/OIDC (Keycloak/Azure AD) và triển khai các workload AWS phụ trợ sau khi phê duyệt phân loại dữ liệu.
