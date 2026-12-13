# 02 — Kiến trúc Hệ thống Tổng thể (System Architecture)

- **Dự án:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx`
- **Trạng thái tài liệu:** `[PROPOSED — ALIGNED WITH CONFIRMED DECISIONS]` (Sẵn sàng chuyển thành ADR chính thức trong `docs/architecture/adr/` khi mở Phase 0)
- **Tham chiếu chuẩn dự án:** `AGENTS.md`, `project-profile.yaml`, `backend/AGENTS.md`, `frontend/AGENTS.md`, `docs/standards/api-and-db-standards.md`, `docs/standards/observability-standards.md`, `docs/security/security-baseline.md`, `docs/security/threat-model-template.md`
- **Tài liệu liên quan:** [README.md](./README.md) | [01-prd-analysis.md](./01-prd-analysis.md) | [03-data-and-api-contracts.md](./03-data-and-api-contracts.md) | [04-mvp-roadmap-and-tasks.md](./04-mvp-roadmap-and-tasks.md)

---

## 1. Nguyên tắc Kiến trúc Cốt lõi & Danh mục Proposed ADRs

### 1.1. Ánh xạ 8 Nguyên tắc Bất khả xâm phạm (Doc 2) với Hiến pháp Repo (`AGENTS.md`)
1. **One Authoritative Write Path:** Mỗi vertical module độc quyền ghi các bảng của mình trong PostgreSQL; giao tiếp xuyên module qua Application Service / Port, **tuyệt đối không ghi chéo bảng**.
2. **Separate Business Lifecycles:** Tách bạch thực thể và trục trạng thái giữa `FxDeal` (hợp đồng giao dịch), `ContractualCashflow` (dòng tiền hợp đồng), và (Wave 3–4) `SettlementObligation`, `PaymentInstruction`, `ISO Message`, `AccountingEvent`.
3. **Business State != Technical Delivery State:** Ghi nhận HTTP 200 / ghi Outbox / ACK mạng không đồng nghĩa đã thanh toán hay hạch toán; mọi bước kiểm soát bị bỏ qua ở MVP (như Limit Hook) phải ghi nhận trạng thái trung thực (`SKIPPED_MVP`), tuyệt đối không giả mạo thành công.
4. **Immutable Evidence:** Không ghi đè hay xóa cứng lịch sử giao dịch, phê duyệt và kiểm toán. Dùng bảng append-only `trade_events` và `audit_events` (role DB ứng dụng chỉ `INSERT` và `SELECT`).
5. **Reproducibility & Exact Math:** Mọi tính toán tài chính dùng `BigDecimal` + `RoundingMode` tường minh (PostgreSQL `NUMERIC`, JSON `string`); tách biệt UTC timestamp (`TIMESTAMPTZ`) với ngày nghiệp vụ (`DATE`).
6. **Local-First Critical Write Path:** Lõi giao dịch vận hành độc lập tại On-Prem / Local DC trên PostgreSQL ACID; không phụ thuộc Cloud (AWS).
7. **Security & Data Classification by Design:** Tuân thủ **ISO/IEC 27001** (không dùng `PCI-DSS`), Deny-by-default AuthZ, Anti-IDOR trong cùng `DESK`, Maker-Checker kép (kèm STP có kiểm soát khi setup), cấm lưu token trong `localStorage`, masking dữ liệu `Confidential` và cấm log `Restricted`.
8. **Domain Modularity before Microservice Proliferation (Ponytail Enterprise):** Bắt đầu bằng **Modular Monolith** gọn nhẹ; đặt cổng mở rộng sạch (`PreTradeLimitPort`, `outbox_events`) thay vì xây thừa bảng/dịch vụ chưa dùng.

### 1.2. Danh mục Quyết định Kiến trúc (`[PROPOSED]` — Chuyển vào `docs/architecture/adr/` tại Phase 0)

| Proposed ADR | Trạng thái | Quyết định | Lý do & Rủi ro cần lưu ý |
|---|---|---|---|
| **ADR-001** | `Ready for Sign-off` | **Modular Monolith** (1 ứng dụng Spring Boot 3.x chia vertical packages + 1 PostgreSQL 16) | Khớp Doc 2 Mục 5.4 & `ponytail-enterprise`: giữ ACID cục bộ cho Trade + Outbox + Idempotency + Audit, phù hợp giới hạn RAM local (`-Xmx2g`). |
| **ADR-002** | `Direction Confirmed (OQ-04)` | **Built-in Auth (Phương án A):** Argon2id/BCrypt + RS256 Access JWT (15m lưu RAM) + Rotating Refresh Token opaque (`HttpOnly; Secure; SameSite=Strict` cookie, 8h) + DB `user_sessions` (Reuse Detection), bọc sau `CurrentUserProvider` | An toàn trước XSS (không dùng `localStorage`), chạy độc lập không cần Docker/Keycloak ở máy local, và đổi sang Enterprise OIDC/SSO ở Production mà không sửa domain `fxdeal/`. |
| **ADR-003** | `Direction Confirmed (OQ-01, 02)` | **Tách 3 trục trạng thái & Maker-Checker mặc định + Configurable STP:** `fx_deals.status` chỉ phản ánh Trade Lifecycle; mọi giao dịch mặc định qua 4 mắt (`MAKER_CHECKER`), hỗ trợ đi thẳng (`STP_AUTO`, `approved_by = NULL`) chỉ khi Book được cấu hình bật `stp_enabled = true` và thỏa ngưỡng | Chống gộp trạng thái gây sai thanh toán/kế toán; bảo vệ SoD bằng ràng buộc DB kép (`approved_by <> created_by` hoặc `STP_AUTO` với `approved_by IS NULL`). |
| **ADR-004** | `Direction Confirmed (OQ-06)` | **Architecture-Ready Pre-Trade Limit Hook (`PreTradeLimitPort`):** Trong MVP dùng `NoOpPreTradeLimitAdapter` trả kết quả `SKIPPED_MVP` tường minh (không tạo bảng limit thừa); gắn Counterparty Limit Engine thật ở **Wave 2B** | Tăng tốc ra mắt MVP mà không tạo nợ kiến trúc: `fxdeal/` đã gọi qua đúng boundary, Wave 2B chỉ thay adapter + thêm migration `V5`. |
| **ADR-005** | `Ready for Sign-off` | **PostgreSQL-backed Idempotency Store & Transactional Outbox** (chưa cần Redis/Kafka ở MVP) | Bảo đảm tính nguyên tử giữa giao dịch FX, chống tạo trùng và lưu sự kiện miền `FxDealBooked` trong 1 transaction duy nhất. |
| **ADR-006** | `Ready for Sign-off` | **Contract-First OpenAPI 3.1 + RFC 7807 `ProblemDetail`** + Local/On-Prem Plane (hoãn AWS Hybrid sang Wave 7) | Khớp `project-profile.yaml` (`generated-from-openapi`) và lộ trình Wave 0–7 của Doc 2. |

---

## 2. Kiến trúc Tổng thể Hệ thống (System Context & Container View)

### 2.1. Sơ đồ Tổng thể MVP `[PROPOSED]` & Đường Mở rộng `[TARGET]`

```mermaid
flowchart LR
    subgraph UZ["Vung Nguoi Dung - User Zone (Managed Browser)"]
        FE["React 18 + TypeScript 5 SPA (Vite, Generated OpenAPI Client, Access JWT RAM + HttpOnly Refresh Cookie)"]
    end

    subgraph TZ["Vung Ung Dung Loi - Local / On-Prem Transactional Plane (MVP)"]
        API["Spring Boot 3.x Modular Monolith (Java 17, OpenAPI 3.1 + RFC 7807, SecurityFilterChain)"]
        subgraph MODS["Vertical Business Modules (com.enterprise.tfx)"]
            M_AUTH["auth/ - Login, Sessions, Rotation (Option A)"]
            M_REF["referencedata/ - Pairs, Counterparties, Books+STP, Calendars"]
            M_LIM["limit/ - PreTradeLimitPort Hook (MVP: NoOp SKIPPED_MVP)"]
            M_FX["fxdeal/ - FX Spot Core, 4-Eyes/STP, Cashflows"]
            M_AUD["audit/ - Audit Query + Common AuditEventPublisher"]
        end
        DB[("PostgreSQL 16 (ACID + Flyway): Auth, RefData, FX Deals, Idempotency, Outbox, Append-Only Audit")]
        OBS["Observability Stack: Structured JSON Logs, OpenTelemetry W3C, Micrometer/Prometheus"]
    end

    subgraph FUT["Mo Rong Theo Wave (TARGET - Chua trien khai o MVP)"]
        LIM_W2B["Wave 2B: Counterparty Limit Engine (FOR UPDATE + Fail-Closed)"]
        BROKER["Wave 3: Event Broker / Outbox Relay"]
        PAY["Wave 3: Payment Hub / SWIFT ISO 20022"]
        GL["Wave 4: Accounting Subledger & Core GL"]
        RISK["Wave 5-6: Market Risk VaR/ES & MM/Swap/Securities"]
        SSO["Production Upgrade: Enterprise SSO / OIDC / MFA"]
    end

    FE -- "HTTPS TLS 1.2+ REST JSON + W3C traceparent" --> API
    API --> M_AUTH & M_REF & M_LIM & M_FX & M_AUD
    M_AUTH & M_REF & M_FX & M_AUD --> DB
    API -. "Logs / Traces / RED Metrics" .-> OBS

    M_LIM -. "Plug-in Adapter (Wave 2B)" .-> LIM_W2B
    DB -. "outbox_events (Wave 3+)" .-> BROKER
    BROKER -.-> PAY
    BROKER -.-> GL
    BROKER -.-> RISK
    M_AUTH -. "OAuth2 Resource Server (Future)" .-> SSO
```

### 2.2. Ánh xạ Tech Stack theo `project-profile.yaml`

| Tầng | Công nghệ Chuẩn Dự án | Vai trò Cụ thể trong Hệ thống TFX |
|---|---|---|
| **Backend Runtime** | Java 17 + Spring Boot 3.x + Maven | REST API, Business Rules, Security, Transaction Management |
| **Security** | Spring Security 6 + Nimbus JOSE/JWT (RS256) + Argon2id/BCrypt | Deny-by-default filter chain, `@PreAuthorize`, JWT verification, Refresh cookie rotation |
| **Database & Migration** | PostgreSQL 16 + Spring Data JPA + Flyway | Lưu trữ ACID, `@Version`, `FOR UPDATE` cho session, migration expand-and-contract (`V1..V4`) |
| **API Contract** | OpenAPI 3.1 YAML (`docs/architecture/openapi/tfx-v1.yaml`) + RFC 7807 | Contract-First; đồng bộ kiểu dữ liệu sang Frontend |
| **Frontend** | React 18 + TypeScript 5.x + Vite + Generated OpenAPI Client | Deal Capture, Blotter, Maker-Checker Approval, Login/Sessions; test bằng Vitest + RTL |
| **Observability** | OpenTelemetry (W3C `traceparent`) + Logback JSON + Micrometer/Prometheus | Truy vết đầu-cuối, log có masking, metrics RED/USE an toàn cardinality |

---

## 3. Phân tách Module & Quy tắc Ranh giới (Modular Monolith)

### 3.1. Cấu trúc Package Backend (`[PROPOSED]` — Tuân thủ `backend/AGENTS.md`)

```text
backend/src/main/java/com/enterprise/tfx/
├── common/
│   ├── api/            # GlobalExceptionHandler (RFC 7807), PageResponse<T>, ApiErrorCode, IdempotencyService
│   ├── security/       # SecurityConfig, JwtTokenProvider, CurrentUserProvider, DeskScopeGuard (Anti-IDOR cung DESK)
│   ├── observability/  # AuditEventPublisher, MaskingUtils, TraceCorrelationFilter, RedMetricsHelper
│   └── config/         # ClockConfig (UTC), JacksonConfig, OpenApiConfig, RestClientConfig (timeouts)
├── auth/
│   ├── api/            # AuthController, LoginRequest/Response, SessionResponse (Java records)
│   ├── application/    # AuthService, SessionManagementService, PasswordPolicyValidator
│   ├── domain/         # User, Role, Desk, UserSession, SessionStatus, AuthExceptions
│   └── infrastructure/ # UserRepository, UserSessionRepository, RefreshTokenCookieHelper
├── referencedata/
│   ├── api/            # ReferenceDataController (currency-pairs, counterparties, books+STP config)
│   ├── application/    # ReferenceDataQueryService, BusinessDayCalculator, BookStpConfigService
│   ├── domain/         # Currency, CurrencyPair, Book (stpEnabled, stpMaxAmountVnd), Counterparty, HolidayCalendar
│   └── infrastructure/ # JPA Repositories
├── limit/              # [Architecture-Ready Hook cho Wave 2B — Khong co bang DB thua o MVP]
│   ├── application/    # PreTradeLimitPort (checkAndReserve, consume, release)
│   ├── domain/         # LimitCheckCommand, LimitCheckResult (SKIPPED_MVP | PASSED | EXCEEDED | UNAVAILABLE)
│   └── infrastructure/ # NoOpPreTradeLimitAdapter (@ConditionalOnProperty tfx.features.limit-check.enabled=false)
├── fxdeal/
│   ├── api/            # FxDealController, CreateFxDealRequest, FxDealResponse, FxDealMapper
│   ├── application/    # FxDealCommandService (create/update/submit/approve/reject/cancel), FxDealQueryService
│   ├── domain/         # FxDeal, FxDealLeg, ContractualCashflow, TradeEvent, FxDealStateMachine, FxCalculator, StpPolicyEvaluator
│   └── infrastructure/ # FxDealRepository, OutboxEventWriter, TradeEventRepository
└── audit/
    ├── api/            # AuditQueryController (GET /api/v1/audit-events cho AUDITOR)
    ├── application/    # AuditQueryService
    ├── domain/         # AuditEvent
    └── infrastructure/ # AuditEventRepository (INSERT & SELECT only)
```

### 3.2. Luật Phụ thuộc & Giao tiếp Nội bộ (Module Boundary Laws)
1. **Luật phân tầng (`backend/AGENTS.md`):** `api` -> `application` -> `domain` / `infrastructure`. Controller cấm inject Repository và cấm trả `@Entity`; `domain` cấm phụ thuộc Spring Web; `@Transactional` chỉ đặt trên tầng `application/`.
2. **Giao tiếp xuyên module:**
   - `fxdeal/` gọi `referencedata/` qua `ReferenceDataQueryService` và `BusinessDayCalculator`; gọi `limit/` qua interface `PreTradeLimitPort`.
   - Khi nâng cấp lên Wave 2B (Limit Engine thật), chỉ cần thêm Flyway `V5__init_limits.sql`, implement `DatabasePreTradeLimitAdapter` sau `PreTradeLimitPort` và bật `tfx.features.limit-check.enabled=true` — **không phải sửa đổi cấu trúc giao tiếp của `fxdeal/`**.
   - Các module nghiệp vụ chỉ lấy ngữ cảnh người dùng qua `common.security.CurrentUserProvider` (`userId`, `roles`, `deskIds`) — tách rời hoàn toàn khỏi `auth/` để sau này thay bằng OIDC/SSO mượt mà.

### 3.3. Cấu trúc Thư mục Frontend (`[PROPOSED]` — Tuân thủ `frontend/AGENTS.md`)

```text
frontend/src/
├── api/
│   ├── generated/              # AUTO-GENERATED tu docs/architecture/openapi/tfx-v1.yaml (CAM sua tay!)
│   └── client.ts               # Shared HTTP wrapper (Authorization, credentials:'include', traceparent, RFC 7807 parser, silent refresh)
├── components/
│   └── ui/                     # Button, Input, Select, Modal, StatusBadge, ErrorBanner (hien traceId), Pagination, EmptyState
├── features/
│   ├── auth/                   # api/, components/ (LoginForm, SessionList), context/AuthProvider (RAM token), __tests__/
│   ├── fx-deals/               # api/, components/ (DealCaptureForm, DealBlotter, DealDetailDrawer, CashflowLegsTable, ApprovalActions), types.ts, __tests__/
│   ├── reference-data/         # api/ (useCurrencyPairs, useCounterparties, useBooks)
│   └── audit/                  # api/, components/ (AuditTrailTable), __tests__/
├── lib/                        # formatMoney.ts (chi format string, cam tinh float), formatUtcDate.ts, problemDetailMapper.ts, idempotencyKey.ts
└── routes/                     # Router, ProtectedRoute, AppLayout
```

---

## 4. Luồng Dữ liệu & Trình tự Xử lý Cốt lõi (Sequence Diagrams)

### 4.1. Luồng Đăng nhập & Refresh Token Rotation (Phương án A) `[CONFIRMED]`

```mermaid
sequenceDiagram
    actor User as Nguoi dung (FO/MO/BO)
    participant FE as React SPA (RAM State)
    participant API as AuthController / AuthService
    participant DB as PostgreSQL (users, user_sessions, audit_events)

    User->>FE: Nhap username + password
    FE->>API: POST /api/v1/auth/login (traceparent)
    API->>DB: Tim user & kiem tra lockout
    API->>API: Xac minh Argon2id/BCrypt
    alt Sai mat khau hoac bi khoa
        API->>DB: Tang failed_attempts + INSERT audit_events (LOGIN_FAILED/LOCKED)
        API-->>FE: 401 / 423 RFC 7807 ProblemDetail (traceId)
    else Hop le
        API->>DB: Reset failed_attempts + INSERT user_sessions (token_hash, family_id) + INSERT audit_events (LOGIN_SUCCESS)
        API-->>FE: 200 OK { accessToken (15m), user } + Set-Cookie: tfx_rt (HttpOnly; Secure; SameSite=Strict)
        FE->>FE: Luu accessToken vao RAM (KHONG dung localStorage)
    end

    Note over FE,DB: Khi Access Token het han (401)
    FE->>API: POST /api/v1/auth/refresh (gui kem HttpOnly Cookie)
    API->>DB: SELECT user_sessions BY token_hash FOR UPDATE
    alt Token da tung bi quay vong (Reuse Detected)
        API->>DB: UPDATE user_sessions SET status='REVOKED' WHERE family_id = ? + INSERT audit_events (TOKEN_REUSE_DETECTED)
        API-->>FE: 401 RFC 7807 (AUTH_TOKEN_REUSE_DETECTED) + Clear-Cookie
    else Token ACTIVE & chua het han
        API->>DB: Danh dau phien cu ROTATED + INSERT phien moi cung family_id
        API-->>FE: 200 OK { accessToken moi } + Set-Cookie: tfx_rt moi
    end
```

### 4.2. Luồng Tạo & Nộp Giao dịch FX Spot (Limit Hook + 4 Mắt / STP) `[CONFIRMED]`

```mermaid
sequenceDiagram
    actor Trader as FO_TRADER (DESK A)
    participant FE as React Deal Form
    participant API as FxDealController + IdempotencyService
    participant App as FxDealCommandService
    participant Lim as PreTradeLimitPort (MVP: NoOp)
    participant STP as StpPolicyEvaluator
    participant DB as PostgreSQL 16 (Single ACID TX)

    Trader->>FE: Dien FX Spot & bam "Save Draft"
    FE->>API: POST /api/v1/fx-deals (Idempotency-Key, traceparent)
    API->>DB: Kiem tra idempotency_records (key, endpoint, actor_id)
    alt Trung key + cung SHA-256
        API-->>FE: Replay response 201 da luu
    else Trung key + khac SHA-256
        API-->>FE: 409 Conflict (IDEMPOTENCY_CONFLICT)
    else Yeu cau moi
        API->>App: createFxDeal(cmd, currentUser)
        App->>App: Check AuthZ (FO_TRADER) & Anti-IDOR (book.deskId IN user.deskIds)
        App->>App: Validate pair, counterparty, valueDate (holiday), price tolerance & tinh quoteAmount (BigDecimal)
        App->>DB: BEGIN TX -> INSERT fx_deals (DRAFT) + 2 fx_deal_legs + trade_events + audit_events + idempotency_records -> COMMIT
        App-->>FE: 201 Created (FxDealResponse)
    end

    Note over Trader,DB: Buoc 2: Nop lenh (POST /fx-deals/{dealId}/submit)
    FE->>API: POST /api/v1/fx-deals/{dealId}/submit (Idempotency-Key)
    API->>App: submitFxDeal(dealId, expectedVersion, currentUser)
    App->>DB: BEGIN TX -> Load fx_deals (check deskId & status == DRAFT & version)
    App->>Lim: checkAndReserve(cmd)
    Lim-->>App: LimitCheckResult.SKIPPED_MVP (Wave 2B: RESERVED / EXCEEDED / UNAVAILABLE)
    App->>STP: evaluate(deal, book)
    alt Book bat stp_enabled=true & thoa nguong STP
        App->>DB: UPDATE fx_deals SET status='BOOKED', approval_mode='STP_AUTO', approved_by=NULL, limit_check_status='SKIPPED_MVP'
        App->>DB: INSERT 2 contractual_cashflows + trade_events (AUTO_BOOKED_STP) + outbox_events (FxDealBooked) + audit_events + idempotency_records -> COMMIT
        API-->>FE: 200 OK (tradeStatus=BOOKED, approvalMode=STP_AUTO)
    else Mac dinh (4 mat Maker-Checker)
        App->>DB: UPDATE fx_deals SET status='PENDING_APPROVAL', approval_mode='MAKER_CHECKER', limit_check_status='SKIPPED_MVP'
        App->>DB: INSERT trade_events (SUBMITTED) + audit_events + idempotency_records -> COMMIT
        API-->>FE: 200 OK (tradeStatus=PENDING_APPROVAL, approvalMode=MAKER_CHECKER)
    end
```

### 4.3. Luồng Phê duyệt 4 Mắt Maker-Checker (`PENDING_APPROVAL -> BOOKED`) `[CONFIRMED]`

```mermaid
sequenceDiagram
    actor Checker as FO_SUPERVISOR (cung DESK A)
    participant FE as React Approval View
    participant API as FxDealController
    participant App as FxDealCommandService
    participant Lim as PreTradeLimitPort (MVP: NoOp)
    participant DB as PostgreSQL 16 (Single ACID TX)

    Checker->>FE: Xem chi tiet giao dich & bam "Approve" (expectedVersion)
    FE->>API: POST /api/v1/fx-deals/{dealId}/approve (Idempotency-Key)
    API->>App: approveFxDeal(dealId, expectedVersion, currentUser)
    App->>DB: BEGIN TX -> Load fx_deals BY dealId AND deskId IN currentUser.deskIds
    App->>App: Assert status == PENDING_APPROVAL & version == expectedVersion
    App->>App: Assert !deal.createdBy.equals(currentUser.userId) (Maker-Checker SoD)
    alt Vi pham SoD
        App->>DB: ROLLBACK + INSERT audit_events (REQUIRES_NEW, outcome=DENIED)
        API-->>FE: 403 Forbidden (MAKER_CHECKER_VIOLATION)
    else Hop le
        App->>Lim: consume(dealId) (MVP: NoOp)
        App->>DB: UPDATE fx_deals SET status='BOOKED', approved_by=checker, approved_at_utc=NOW(), version=version+1
        App->>DB: INSERT 2 contractual_cashflows (RECEIVE & PAY)
        App->>DB: INSERT trade_events (APPROVED) + outbox_events (FxDealBooked) + audit_events (DEAL_APPROVED) + idempotency_records -> COMMIT
        API-->>FE: 200 OK (tradeStatus=BOOKED + contractualCashflows)
    end
```

---

## 5. Chiến lược Toàn vẹn Dữ liệu, Idempotency & Concurrency

### 5.1. Cơ chế `Idempotency-Key` cho Mọi Lệnh Biến đổi (`POST`)
Tuân thủ `docs/standards/api-and-db-standards.md`:
- Áp dụng bắt buộc cho: `POST /api/v1/fx-deals`, `/submit`, `/approve`, `/reject`, `/cancel`.
- Khóa duy nhất: `UNIQUE (idempotency_key, endpoint, actor_id)` trên bảng `idempotency_records`.
- Quy trình: tính `request_sha256` từ canonical JSON -> giữ chỗ `IN_PROGRESS` (`INSERT ... ON CONFLICT DO NOTHING`) -> nếu đã `COMPLETED` và trùng hash -> trả nguyên văn `status_code` + `response_body` kèm header `Idempotency-Replayed: true`; khác hash -> trả `409 IDEMPOTENCY_CONFLICT`; đang chạy song song -> trả `409 IDEMPOTENCY_IN_PROGRESS`. Chỉ cập nhật `COMPLETED` trong cùng DB Transaction với nghiệp vụ.

### 5.2. Kiểm soát Tranh chấp Đồng thời (Concurrency Control)

| Điểm tranh chấp | Chiến lược khóa | Hành vi khi xảy ra xung đột | Giai đoạn |
|---|---|---|---|
| **Cập nhật / Duyệt / Từ chối / Hủy (`fx_deals`)** | **Optimistic Lock** (`@Version` trên cột `version BIGINT`) + `expectedVersion` từ client | Hai Checker cùng bấm duyệt hoặc sửa song song -> request sau nhận `409 CONCURRENT_MODIFICATION`. | **MVP** |
| **Quay vòng Refresh Token (`user_sessions`)** | **Pessimistic Lock** (`SELECT ... FOR UPDATE` theo `refresh_token_hash`) | Ngăn race condition khi 2 tab cùng refresh; đảm bảo Reuse Detection chính xác. | **MVP** |
| **Giữ chỗ Hạn mức (`counterparty_limits`)** | **Pessimistic Lock** (`SELECT ... FOR UPDATE` + `lock_timeout = 3s`) + Fail-Closed | Đảm bảo 2 giao dịch song song không vượt hạn mức (`RES-007`). | **Wave 2B** |

### 5.3. Transactional Outbox (`outbox_events`)
- Mọi giao dịch đạt `BOOKED` (qua Maker-Checker hoặc STP) hoặc `CANCELLED` đều ghi sự kiện (`FxDealBooked`, `FxDealCancelled`) vào `outbox_events` trong **cùng DB Transaction** với `fx_deals`.
- Ở MVP không cần chạy Kafka/RabbitMQ; bảng `outbox_events` sẵn sàng cho Outbox Relay ở Wave 3 (Payment Hub / Settlement) và Wave 4 (Accounting / GL).

---

## 6. Kiến trúc Bảo mật & Mô hình Đe dọa (Security by Design & STRIDE)

### 6.1. Phân loại Dữ liệu (ISO/IEC 27001 — Không dùng `PCI-DSS`)
| Cấp độ | Dữ liệu trong TFX | Lưu trữ & Truyền tải | Logging / Error / Test |
|---|---|---|---|
| **Restricted** | Mật khẩu, password hash, JWT Access Token, Refresh Token, Private Signing Key, DB credentials | TLS 1.2+, inject từ Env/Vault, cấm commit Git | **CẤM TUYỆT ĐỐI** xuất hiện trong log, RFC 7807, trace spans hay `audit_events` |
| **Confidential (PII/Fin)** | Email/tên nhân viên, thông tin giao dịch nhạy cảm, thông tin đối tác | Mã hóa at-rest & in-transit; bảo vệ bằng RBAC + Anti-IDOR | **MASKING BẮT BUỘC** trong log (VD: `j***@bank.vn`); test dùng **100% dữ liệu synthetic** |
| **Internal** | `dealId` (UUID), `dealRef`, `currencyPair`, status enums, `traceId`, metrics tổng hợp | Trong mạng nội bộ | Được phép ghi trong structured log & audit trail |

### 6.2. Bảo vệ 3 Lớp (RBAC + Anti-IDOR cùng Desk + Maker-Checker/STP)
1. **Lớp 1 — Deny-by-Default Endpoint Gate:** `SecurityFilterChain` chặn mặc định mọi route (chỉ mở `/api/v1/auth/login`, `/api/v1/auth/refresh`, `/actuator/health/liveness`, `/actuator/health/readiness`); mọi controller method khai báo `@PreAuthorize`.
2. **Lớp 2 — Anti-IDOR trong cùng `DESK` (`DeskScopeGuard`):** Mọi thao tác đọc/tạo/sửa/duyệt của `FO_TRADER` và `FO_SUPERVISOR` đều lọc cứng theo `desk_id IN currentUser.deskIds()`. Truy cập giao dịch thuộc Desk khác trả `403`/`404` và ghi audit `DENIED`.
3. **Lớp 3 — Maker-Checker & Kiểm soát STP:**
   - Khi `approval_mode = MAKER_CHECKER` (mặc định): cấm `approved_by == created_by` ở cả Service và DB Constraint.
   - Khi `approval_mode = STP_AUTO`: chỉ kích hoạt khi `books.stp_enabled = true` và thỏa trần STP; `approved_by` bắt buộc `NULL` và ghi đầy đủ dấu vết cấu hình STP vào `trade_events` + `audit_events`.

### 6.3. Mô hình Đe dọa STRIDE cho MVP `[PROPOSED]`

- **Trust Boundaries:** `Browser -> Reverse Proxy/TLS -> Spring Boot API -> PostgreSQL 16`

| STRIDE | Kịch bản Đe dọa Cụ thể (TFX MVP) | Khả năng / Tác động | Biện pháp Giảm thiểu Cụ thể | Kiểm chứng |
|---|---|---|---|---|
| **Spoofing** | Đánh cắp JWT qua XSS hoặc dùng lại Refresh Token bị lộ | Trung bình / Cao | Access JWT chỉ lưu RAM (cấm `localStorage`), Refresh Token trong `HttpOnly; Secure; SameSite=Strict` cookie; RS256 + `iss`/`aud`/`exp`; Rotation + Reuse Detection thu hồi cả `family_id`; lockout 5 lần | AuthN negative test, Reuse Detection test, cookie flag check |
| **Tampering** | Trader chèn `status=BOOKED` hoặc `approvalMode=STP_AUTO` hoặc tự sửa `quoteAmount` trong payload JSON | Trung bình / Cao | Request DTO không nhận `status`/`approvalMode`/`quoteAmount`; Backend tự tính bằng `BigDecimal` và đánh giá STP từ cấu hình `books` trong DB | `@WebMvcTest` validation test, State transition test |
| **Repudiation** | Chối bỏ việc tạo/duyệt giao dịch hoặc thay đổi cờ STP | Trung bình / Cao | `audit_events` append-only (role DB không có `UPDATE`/`DELETE`) kèm `actor_id`, `actor_role`, `occurred_at_utc`, `trace_id`, `redacted_diff`; `trade_events` bất biến | Audit persistence test & DB privilege check |
| **Info Disclosure** | IDOR: Trader Desk A đọc giao dịch của Desk B; hoặc lộ stack trace/token ra log | Cao / Cao | Lọc cứng `desk_id IN user.deskIds()` tại Repository/Service; RFC 7807 ẩn stack trace/SQL; `MaskingUtils` lọc log | Cross-Desk IDOR test, Log masking inspection |
| **Denial of Service** | Truy vấn blotter `size=100000` hoặc spam `/auth/login` | Trung bình / Trung bình | Chặn cứng phân trang (`default=20, max=100`); rate-limit & lockout cho `/auth/login`; HikariCP pool & query timeout | Pagination boundary test, Lockout test |
| **Elevation of Privilege** | Trader tự duyệt giao dịch hoặc tự bật cờ `stp_enabled` trên Book | Thấp / Rất cao | Tách cứng authority (`FX_DEAL_CREATE` vs `FX_DEAL_APPROVE` vs `BOOK_STP_ADMIN`), ràng buộc DB Maker-Checker | Role matrix & Maker-Checker negative test |

---

## 7. Chiến lược Xử lý Lỗi (RFC 7807) & Observability

### 7.1. Ánh xạ Ngoại lệ -> RFC 7807 `ProblemDetail` (`application/problem+json`)

| Domain Exception | HTTP Status | `errorCode` chuẩn | Ngữ cảnh |
|---|---|---|---|
| `MethodArgumentNotValidException` | `400 Bad Request` | `VALIDATION_ERROR` | Thiếu trường, số âm, sai format ISO tiền/ngày (kèm `errors[]`) |
| `InvalidCredentialsException` / `InvalidTokenException` | `401 Unauthorized` | `AUTH_INVALID_CREDENTIALS` / `AUTH_TOKEN_EXPIRED` | Sai mật khẩu, JWT hết hạn/không hợp lệ |
| `TokenReuseDetectedException` | `401 Unauthorized` | `AUTH_TOKEN_REUSE_DETECTED` | Dùng lại Refresh Token đã quay vòng (đã thu hồi cả `family_id`) |
| `AccountLockedException` | `423 Locked` | `AUTH_ACCOUNT_LOCKED` | Khóa tạm do sai mật khẩu vượt ngưỡng |
| `AccessDeniedException` / `DeskScopeViolationException` | `403 Forbidden` | `FORBIDDEN_ACCESS` / `FORBIDDEN_DESK_SCOPE` | Thiếu quyền hoặc truy cập giao dịch ngoài Desk |
| `MakerCheckerViolationException` | `403 Forbidden` | `MAKER_CHECKER_VIOLATION` | Người duyệt trùng người tạo |
| `ResourceNotFoundException` | `404 Not Found` | `RESOURCE_NOT_FOUND` | Không tìm thấy tài nguyên |
| `IdempotencyConflictException` / `InProgress` | `409 Conflict` | `IDEMPOTENCY_CONFLICT` / `IDEMPOTENCY_IN_PROGRESS` | Dùng lại `Idempotency-Key` sai payload hoặc đang chạy song song |
| `OptimisticLockingFailureException` | `409 Conflict` | `CONCURRENT_MODIFICATION` | Sai `expectedVersion` do cập nhật đồng thời |
| `InvalidStateTransitionException` | `409 Conflict` | `INVALID_STATE_TRANSITION` | Chuyển trạng thái không hợp lệ |
| `BusinessRuleViolationException` | `422 Unprocessable Entity` | `BUSINESS_RULE_VIOLATION` | Ngày lễ, vượt `max_tolerance_bps`, đối tác/cặp tiền ngưng hoạt động |
| `LimitExceededException` *(Wave 2B)* | `422 Unprocessable Entity` | `LIMIT_EXCEEDED` | Vượt hạn mức đối tác (khi bật Limit Engine ở Wave 2B) |
| `LimitServiceUnavailableException` *(Wave 2B)* | `503 Service Unavailable` | `LIMIT_SERVICE_UNAVAILABLE` | Fail-Closed khi Limit Engine lỗi/timeout ở Wave 2B |
| Unhandled `Exception` | `500 Internal Server Error` | `INTERNAL_SERVER_ERROR` | Lỗi không mong đợi (chỉ trả thông điệp chung + `traceId`) |

### 7.2. Observability & Chống High-Cardinality (`docs/standards/observability-standards.md`)
- **Structured JSON Logs:** `timestamp` (UTC), `level`, `service` (`tfx-backend`), `traceId`, `spanId`, `event`, `entityId`, `outcome` — tách biệt khỏi `audit_events`, masking mọi trường `Confidential` và cấm `Restricted`.
- **OpenTelemetry W3C Tracing:** Lan truyền `traceparent` xuyên suốt React -> Spring Boot -> `audit_events.trace_id` -> `outbox_events.trace_id` -> RFC 7807 `traceId`.
- **Micrometer RED/USE Metrics:** Chỉ gắn tag bounded (`http.route`, `status_class`, `outcome`, `product_type`, `approval_mode`, `error_code`); **cấm tuyệt đối** `userId`, `dealId`, `counterpartyId`, `sessionId`, `traceId`, `email`.
- **Health Probes:** `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/prometheus` (nội bộ).

---

## 8. Lăng kính Tối giản Kiến trúc (Ponytail Enterprise — Những gì CHƯA làm ở MVP)

| Thành phần cố ý CHƯA xây ở MVP | Lý do cắt giảm (YAGNI) | Điểm kích hoạt & Cách mở rộng không đập lõi |
|---|---|---|
| **Counterparty Limit Engine (DB tables + `FOR UPDATE`)** | Đã chốt `OQ-06`: tập trung giao dịch FX Spot & Auth trước | **Wave 2B:** Thêm `V5__init_limits.sql` + implement `DatabasePreTradeLimitAdapter` sau `PreTradeLimitPort` có sẵn, bật `tfx.features.limit-check.enabled=true` |
| **Tách Microservices vật lý** | Modular Monolith giữ ACID cục bộ, dễ vận hành và kiểm thử local (`-Xmx2g`) | Khi Wave 3 cần tách Payment Zone mạng riêng hoặc Wave 5 cần scale riêng Risk Engine |
| **Kafka / RabbitMQ Cluster** | Chưa có hệ thống đích tiêu thụ thật ở MVP | **Wave 3:** Gắn Outbox Relay đọc `outbox_events` đẩy ra broker |
| **Redis Cache / Session Store** | PostgreSQL 16 đáp ứng tốt Session & Idempotency cho tải MVP với ACID hoàn chỉnh | Chỉ thêm khi benchmark chứng minh DB bottleneck |
| **SWIFT ISO 20022, GL Subledger, VaR/ES, MM/Derivatives, AWS Hybrid** | Thuộc Wave 3–7 theo Doc 2 | Mở rộng từng Wave dựa trên `fx_deal_legs`, `contractual_cashflows` và `outbox_events` |
