# 03 — Mô hình Dữ liệu, Luồng Trạng thái & Hợp đồng API (Data & API Contracts)

- **Dự án:** Treasury FX Engine (`TFX`) — Base Package `com.enterprise.tfx`
- **Trạng thái tài liệu:** `[PROPOSED — ALIGNED WITH CONFIRMED DECISIONS]` (Cơ sở soạn `docs/architecture/openapi/tfx-v1.yaml` và Flyway `V1..V4` khi bước vào Phase 0)
- **Tham chiếu chuẩn dự án:** `docs/standards/api-and-db-standards.md`, `docs/standards/observability-standards.md`, `backend/AGENTS.md`, `frontend/AGENTS.md`
- **Tài liệu liên quan:** [README.md](./README.md) | [01-prd-analysis.md](./01-prd-analysis.md) | [02-system-architecture.md](./02-system-architecture.md) | [04-mvp-roadmap-and-tasks.md](./04-mvp-roadmap-and-tasks.md)

---

## 1. Nguyên tắc Mô hình Hóa Dữ liệu & Quy ước Kiểu Dữ liệu

Tuân thủ Doc 2 (Mục 6.2 & Phụ lục B) và `docs/standards/api-and-db-standards.md`:

| Quy tắc | Chuẩn PostgreSQL 16 | Chuẩn Java 17 / JSON Wire | Lý do kiểm soát |
|---|---|---|---|
| **Định danh (PK / ID)** | `UUID` (nội bộ) + business key riêng (`deal_ref`, `code`) | `java.util.UUID` / `string (uuid)` | Không gộp ID kỹ thuật với mã nghiệp vụ hay tham chiếu ngoài |
| **Số tiền (Monetary)** | `NUMERIC(19, 4)` (cấm `REAL` / `DOUBLE PRECISION`) | `BigDecimal` / JSON `string` (`"1000000.00"`) | Tránh sai số IEEE-754 float trên DB, JVM và trình duyệt JS |
| **Tỷ giá (FX Rate)** | `NUMERIC(19, 6)` | `BigDecimal` / JSON `string` (`"25000.000000"`) | Đủ độ chính xác cho tỷ giá liên ngân hàng & biên độ bps |
| **Thời điểm kỹ thuật** | `TIMESTAMPTZ NOT NULL DEFAULT NOW()` (UTC) | `java.time.Instant` / ISO-8601 UTC (`...Z`) | Đồng nhất dấu vết kiểm toán xuyên múi giờ |
| **Ngày nghiệp vụ** | `DATE` (`trade_date`, `value_date`) | `java.time.LocalDate` / `"YYYY-MM-DD"` | Không lệch ngày khi quy đổi UTC <-> `Asia/Ho_Chi_Minh` |
| **Khóa lạc quan** | `version BIGINT NOT NULL DEFAULT 0` | JPA `@Version` | Chống ghi đè đồng thời trên giao dịch & dữ liệu tham chiếu |
| **Migration Flyway** | `V1..V5` cho MVP (`V2` User Management, `V3` Idempotency/Outbox, `V4` RefData, `V5` FX Deals; `V6` cho Wave 2B Limits) | Expand-and-contract (cấm sửa file đã chạy) | Giữ schema MVP gọn sạch, không tạo bảng thừa chưa dùng |

---

## 2. Sơ đồ Quan hệ Thực thể (MVP ERD — PostgreSQL 16 `[PROPOSED]`)

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : has
    ROLES ||--o{ USER_ROLES : assigned_to
    USERS ||--o{ USER_DESKS : scoped_to
    DESKS ||--o{ USER_DESKS : grants
    USERS ||--o{ USER_SESSIONS : owns

    DESKS ||--o{ BOOKS : contains
    CURRENCIES ||--o{ CURRENCY_PAIRS : base_or_quote
    CURRENCIES ||--o{ HOLIDAY_CALENDARS : observes

    BOOKS ||--o{ FX_DEALS : holds
    COUNTERPARTIES ||--o{ FX_DEALS : trades_in
    CURRENCY_PAIRS ||--o{ FX_DEALS : prices
    USERS ||--o{ FX_DEALS : creates_or_approves

    FX_DEALS ||--|{ FX_DEAL_LEGS : contains
    FX_DEAL_LEGS ||--o{ CONTRACTUAL_CASHFLOWS : generates
    FX_DEALS ||--|{ TRADE_EVENTS : records

    USERS ||--o{ IDEMPOTENCY_RECORDS : initiates
    FX_DEALS ||--o{ OUTBOX_EVENTS : publishes
```

*(Lưu ý: Bảng `audit_events` là bảng append-only độc lập ghi nhận mọi hành động qua `(resource_type, resource_id)` và `trace_id`. Bảng `counterparty_limits` và `limit_reservations` thuộc **Wave 2B (`V6__init_limits.sql`)**, không tạo bảng chết trong MVP.)*

---

## 3. Đặc tả Chi tiết Các Bảng Dữ liệu MVP (PostgreSQL 16 `[PROPOSED]`)

### 3.1. Nhóm 1 — Auth, RBAC & Session (`V1__init_auth_and_audit.sql`, Owner: `auth/`)

#### Bảng `users`
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `user_id` | `UUID` | `PRIMARY KEY` | Định danh nội bộ |
| `username` | `VARCHAR(64)` | `UNIQUE NOT NULL` | Tên đăng nhập (lowercase, bất biến) |
| `full_name` | `VARCHAR(128)` | `NOT NULL` | Họ tên hiển thị (`Confidential`) |
| `email` | `VARCHAR(160)` | `UNIQUE NOT NULL` | Email công việc (`Confidential` — masking trong log) |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | Argon2id/BCrypt hash (`Restricted` — cấm xuất API/log) |
| `status` | `VARCHAR(24)` | `NOT NULL DEFAULT 'ACTIVE'` | `ACTIVE`, `LOCKED`, `DISABLED` |
| `failed_login_attempts` | `INT` | `NOT NULL DEFAULT 0` | Số lần đăng nhập sai liên tiếp |
| `locked_until_utc` | `TIMESTAMPTZ` | `NULL` | Hạn khóa tạm do brute-force |
| `last_login_at_utc` | `TIMESTAMPTZ` | `NULL` | Lần đăng nhập thành công gần nhất |
| `version` | `BIGINT` | `NOT NULL DEFAULT 0` | Optimistic lock |
| `created_at_utc` / `updated_at_utc` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Dấu thời gian UTC |

#### Bảng `roles`, `user_roles`, `desks`, `user_desks`
- `roles (role_id UUID PK, code VARCHAR(32) UNIQUE NOT NULL, name VARCHAR(64) NOT NULL)` — chuẩn: `FO_TRADER`, `FO_SUPERVISOR`, `MO_RISK`, `BO_OPERATOR`, `FINANCE_VIEWER`, `AUDITOR`, `SYSTEM_ADMIN`.
- `user_roles (user_id UUID FK, role_id UUID FK, PRIMARY KEY (user_id, role_id))` — kèm kiểm soát cấm cấp cặp xung đột SoD.
- `desks (desk_id UUID PK, code VARCHAR(32) UNIQUE NOT NULL, name VARCHAR(128) NOT NULL, legal_entity_code VARCHAR(32) NOT NULL DEFAULT 'VN_HO', status VARCHAR(16) NOT NULL)`.
- `user_desks (user_id UUID FK, desk_id UUID FK, PRIMARY KEY (user_id, desk_id))` — gốc kiểm soát **Anti-IDOR trong cùng `DESK`**.

#### Bảng `user_sessions`
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `session_id` | `UUID` | `PRIMARY KEY` | ID phiên duy nhất (nhúng vào claim `sid` của JWT) |
| `family_id` | `UUID` | `NOT NULL` | ID chuỗi quay vòng Refresh Token (Reuse Detection) |
| `user_id` | `UUID` | `NOT NULL REFERENCES users` | Chủ sở hữu phiên |
| `refresh_token_hash` | `CHAR(64)` | `UNIQUE NOT NULL` | SHA-256 hex của Refresh Token (`Restricted`) |
| `status` | `VARCHAR(24)` | `NOT NULL` | `ACTIVE`, `ROTATED`, `REVOKED`, `COMPROMISED`, `EXPIRED` |
| `issued_at_utc` / `expires_at_utc` | `TIMESTAMPTZ` | `NOT NULL` | Thời điểm phát hành & hết hạn (8h) |
| `revoked_at_utc` / `revoke_reason` | `TIMESTAMPTZ` / `VARCHAR(64)` | `NULL` | Thời điểm & lý do thu hồi (`USER_LOGOUT`, `LOGOUT_ALL`, `TOKEN_REUSE`, `ADMIN_REVOKE`) |
| `client_ip_masked` / `user_agent_summary` | `VARCHAR(64)` / `VARCHAR(160)` | `NULL` | Thông tin hiển thị thiết bị an toàn |
- **Indexes:** `idx_user_sessions_user_status (user_id, status)`, `idx_user_sessions_family (family_id)`.

---

### 3.2. Nhóm 2 — Immutable Audit Trail (`V1__init_auth_and_audit.sql`, Owner: `common.observability` / `audit/`)

Tuân thủ **100% nguyên văn DDL** trong `docs/standards/observability-standards.md`:

```sql
CREATE TABLE audit_events (
    event_id        UUID PRIMARY KEY,
    occurred_at_utc TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    actor_id        VARCHAR(128) NOT NULL,
    actor_role      VARCHAR(64)  NOT NULL,
    action          VARCHAR(64)  NOT NULL, -- e.g., LOGIN_SUCCESS, DEAL_CREATED, DEAL_APPROVED, DEAL_AUTO_BOOKED_STP
    resource_type   VARCHAR(64)  NOT NULL, -- e.g., AUTH_SESSION, FX_DEAL, BOOK_STP_CONFIG
    resource_id     VARCHAR(128) NOT NULL,
    outcome         VARCHAR(16)  NOT NULL, -- SUCCESS | DENIED | FAILED
    trace_id        VARCHAR(64)  NOT NULL,
    redacted_diff   JSONB        NOT NULL  -- masked/safe before-after summary, ZERO secrets
);

CREATE INDEX idx_audit_events_resource ON audit_events (resource_type, resource_id, occurred_at_utc DESC);
CREATE INDEX idx_audit_events_trace_id ON audit_events (trace_id);
CREATE INDEX idx_audit_events_actor    ON audit_events (actor_id, occurred_at_utc DESC);
```
> **Kiểm soát đặc quyền DB:** Tài khoản PostgreSQL ứng dụng (`tfx_app`) chỉ có `INSERT, SELECT` trên `audit_events` — thu hồi toàn bộ `UPDATE, DELETE, TRUNCATE`.

---

### 3.3. Nhóm 3 — Idempotency & Transactional Outbox (`V3__init_idempotency_and_outbox.sql`, Owner: `common/`)

#### Bảng `idempotency_records` (Khớp `docs/standards/api-and-db-standards.md`)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY` | Khóa chính kỹ thuật |
| `idempotency_key` | `VARCHAR(128)` | `NOT NULL` | Header `Idempotency-Key` |
| `endpoint` | `VARCHAR(160)` | `NOT NULL` | Method + template route (VD: `POST /api/v1/fx-deals`) |
| `actor_id` | `VARCHAR(128)` | `NOT NULL` | `user_id` của người gọi |
| `request_sha256` | `CHAR(64)` | `NOT NULL` | SHA-256 canonical JSON request body |
| `processing_status` | `VARCHAR(16)` | `NOT NULL` | `IN_PROGRESS`, `COMPLETED` |
| `status_code` | `INT` | `NULL` | HTTP status code lưu trữ |
| `response_body` | `JSONB` | `NULL` | Payload response lưu để replay |
| `created_at` / `expires_at` | `TIMESTAMPTZ` | `NOT NULL` | Thời điểm tạo & hết hạn (mặc định +24h) |
- **Unique Constraint:** `uq_idempotency_key_endpoint_actor UNIQUE (idempotency_key, endpoint, actor_id)`.

#### Bảng `outbox_events` (Chuẩn bị cho Wave 3–5)
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `event_id` | `UUID` | `PRIMARY KEY` | Định danh sự kiện duy nhất |
| `aggregate_type` / `aggregate_id` | `VARCHAR(64)` / `UUID` | `NOT NULL` | `FX_DEAL` + `deal_id` |
| `aggregate_version` | `BIGINT` | `NOT NULL` | Version của giao dịch tại thời điểm phát |
| `event_type` / `schema_version` | `VARCHAR(64)` / `INT` | `NOT NULL` | `FxDealBooked`, `FxDealCancelled`, `FxDealRejected` |
| `trace_id` | `VARCHAR(64)` | `NOT NULL` | W3C `traceId` |
| `payload` | `JSONB` | `NOT NULL` | Nội dung sự kiện chuẩn hóa |
| `status` | `VARCHAR(24)` | `NOT NULL DEFAULT 'PENDING'` | `PENDING`, `PUBLISHED`, `DEAD_LETTERED`, `ARCHIVED_MVP` |
| `created_at_utc` / `published_at_utc` | `TIMESTAMPTZ` | `NOT NULL` / `NULL` | Thời điểm ghi & relay |
- **Index:** `idx_outbox_pending (status, created_at_utc) WHERE status = 'PENDING'`.

---

### 3.4. Nhóm 4 — Reference Data & Cấu hình STP (`V4__init_reference_data.sql`, Owner: `referencedata/`)

- **`currencies`:** `(code CHAR(3) PK, name VARCHAR(64), minor_unit SMALLINT NOT NULL, rounding_mode VARCHAR(16) NOT NULL DEFAULT 'HALF_UP', status VARCHAR(16) NOT NULL)`. Ví dụ: `VND (0)`, `USD (2)`, `EUR (2)`, `JPY (0)`.
- **`currency_pairs`:** `(pair_id UUID PK, symbol VARCHAR(7) UNIQUE NOT NULL, base_currency CHAR(3) FK, quote_currency CHAR(3) FK, spot_lag_days SMALLINT NOT NULL DEFAULT 2, rate_scale SMALLINT NOT NULL DEFAULT 6, market_reference_rate NUMERIC(19,6), max_tolerance_bps INT NOT NULL DEFAULT 200, status VARCHAR(16) NOT NULL, version BIGINT NOT NULL DEFAULT 0)` — `CHECK (base_currency <> quote_currency)`.
- **`books`** *(kèm cấu hình STP có kiểm soát)*:
  | Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
  |---|---|---|---|
  | `book_id` | `UUID` | `PRIMARY KEY` | Định danh sổ giao dịch |
  | `desk_id` | `UUID` | `NOT NULL REFERENCES desks` | Desk chủ quản (gốc Anti-IDOR) |
  | `code` / `name` | `VARCHAR(32)` / `VARCHAR(128)` | `UNIQUE NOT NULL` / `NOT NULL` | Mã & tên sổ (VD: `FX_SPOT_HCM_01`) |
  | `base_currency` | `CHAR(3)` | `NOT NULL REFERENCES currencies` | Đồng tiền hạch toán sổ |
  | `stp_enabled` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | **Mặc định `FALSE` (100% qua 4 mắt)**. Chỉ khi setup `TRUE` mới kích hoạt cơ chế đi thẳng |
  | `stp_max_amount_vnd` | `NUMERIC(19, 4)` | `NULL CHECK (stp_max_amount_vnd IS NULL OR stp_max_amount_vnd > 0)` | Trần giá trị tối đa quy đổi VND được phép đi thẳng khi `stp_enabled = TRUE` (`NULL` = không giới hạn ngưỡng nếu bật STP) |
  | `status` | `VARCHAR(16)` | `NOT NULL DEFAULT 'ACTIVE'` | `ACTIVE`, `INACTIVE` |
  | `version` | `BIGINT` | `NOT NULL DEFAULT 0` | Optimistic lock khi cập nhật cấu hình STP |
- **`counterparties`:** `(counterparty_id UUID PK, code VARCHAR(32) UNIQUE NOT NULL, legal_name VARCHAR(160) NOT NULL, bic_code VARCHAR(11), party_type VARCHAR(32) NOT NULL, risk_rating VARCHAR(16), status VARCHAR(16) NOT NULL, version BIGINT NOT NULL DEFAULT 0)`.
- **`holiday_calendars`:** `(currency_code CHAR(3) FK, holiday_date DATE NOT NULL, description VARCHAR(128), PRIMARY KEY (currency_code, holiday_date))`.

---

### 3.5. Nhóm 5 — FX Trade Core (`V5__init_fx_deals.sql`, Owner: `fxdeal/`)

#### Bảng `fx_deals`
| Cột | Kiểu dữ liệu | Ràng buộc | Mô tả |
|---|---|---|---|
| `deal_id` | `UUID` | `PRIMARY KEY` | ID kỹ thuật bất biến |
| `deal_ref` | `VARCHAR(32)` | `UNIQUE NOT NULL` | Mã nghiệp vụ (VD: `TFX-20261214-000001`) |
| `product_type` | `VARCHAR(24)` | `NOT NULL DEFAULT 'FX_SPOT'` | Sẵn sàng mở rộng `FX_FORWARD`, `FX_SWAP` |
| `trade_version` | `INT` | `NOT NULL DEFAULT 1` | Phiên bản hợp đồng |
| `book_id` / `desk_id` | `UUID` / `UUID` | `NOT NULL` (FK -> `books`, `desks`) | Sổ & Desk sở hữu (index lọc Anti-IDOR trong cùng Desk) |
| `counterparty_id` / `currency_pair_id` | `UUID` / `UUID` | `NOT NULL` (FK) | Đối tác & Cặp tiền |
| `direction` | `VARCHAR(8)` | `NOT NULL CHECK (direction IN ('BUY', 'SELL'))` | Chiều mua/bán theo `base_currency` |
| `base_currency` / `quote_currency` | `CHAR(3)` / `CHAR(3)` | `NOT NULL` | Mã ISO 4217 |
| `base_amount` | `NUMERIC(19, 4)` | `NOT NULL CHECK (base_amount > 0)` | Khối lượng đồng tiền yết giá |
| `deal_rate` | `NUMERIC(19, 6)` | `NOT NULL CHECK (deal_rate > 0)` | Tỷ giá thỏa thuận |
| `quote_amount` | `NUMERIC(19, 4)` | `NOT NULL CHECK (quote_amount > 0)` | Số tiền đối ứng do Backend tính bằng `BigDecimal` |
| `market_reference_rate` | `NUMERIC(19, 6)` | `NULL` | Snapshot tỷ giá tham chiếu tại thời điểm capture |
| `trade_date` / `value_date` | `DATE` / `DATE` | `NOT NULL`, `CHECK (value_date >= trade_date)` | Ngày giao dịch & ngày giá trị nghiệp vụ |
| `status` | `VARCHAR(24)` | `NOT NULL` | **Chỉ Trade Lifecycle:** `DRAFT`, `PENDING_APPROVAL`, `BOOKED`, `REJECTED`, `CANCELLED`, `MATURED` |
| `approval_mode` | `VARCHAR(24)` | `NOT NULL DEFAULT 'MAKER_CHECKER'` | `MAKER_CHECKER` (mặc định 4 mắt) hoặc `STP_AUTO` (đi thẳng khi Book bật STP) |
| `limit_check_status` | `VARCHAR(24)` | `NOT NULL DEFAULT 'NOT_CHECKED'` | `NOT_CHECKED`, `SKIPPED_MVP` (MVP), `RESERVED`, `CONSUMED`, `RELEASED` (Wave 2B) |
| `created_by` | `UUID` | `NOT NULL REFERENCES users` | Maker (`FO_TRADER`) |
| `submitted_at_utc` | `TIMESTAMPTZ` | `NULL` | Thời điểm submit |
| `approved_by` / `approved_at_utc` | `UUID` / `TIMESTAMPTZ` | `NULL` | Checker duyệt (nếu `MAKER_CHECKER`) hoặc `NULL` (nếu `STP_AUTO`) |
| `rejected_by` / `rejection_reason` | `UUID` / `VARCHAR(500)` | `NULL` | Người từ chối & lý do bắt buộc |
| `cancelled_by` / `cancellation_reason` | `UUID` / `VARCHAR(500)` | `NULL` | Người hủy & lý do bắt buộc |
| `remarks` | `VARCHAR(500)` | `NULL` | Ghi chú nghiệp vụ |
| `version` | `BIGINT` | `NOT NULL DEFAULT 0` | Optimistic lock (`@Version`) |
| `created_at_utc` / `updated_at_utc` | `TIMESTAMPTZ` | `NOT NULL DEFAULT NOW()` | Technical timestamps (UTC) |
- **Ràng buộc SoD & STP ở tầng DB:**
  - `CONSTRAINT chk_fx_deals_approval_sod CHECK ((approval_mode = 'MAKER_CHECKER' AND (approved_by IS NULL OR approved_by <> created_by)) OR (approval_mode = 'STP_AUTO' AND approved_by IS NULL))`
  - `CONSTRAINT chk_fx_deals_rejector_sod CHECK (rejected_by IS NULL OR rejected_by <> created_by)`
- **Indexes:** `idx_fx_deals_desk_status_date (desk_id, status, trade_date DESC)`, `idx_fx_deals_counterparty (counterparty_id, trade_date DESC)`, `idx_fx_deals_value_date (value_date)`.

#### Bảng `fx_deal_legs`, `contractual_cashflows` & `trade_events`
- **`fx_deal_legs`:** `(leg_id UUID PK, deal_id UUID FK NOT NULL, leg_number SMALLINT NOT NULL, leg_role VARCHAR(16) NOT NULL, pay_receive VARCHAR(8) NOT NULL /* PAY | RECEIVE */, currency CHAR(3) NOT NULL, amount NUMERIC(19,4) NOT NULL CHECK (amount > 0), value_date DATE NOT NULL)` — `UNIQUE (deal_id, leg_number)`.
- **`contractual_cashflows`:** `(cashflow_id UUID PK, deal_id UUID FK NOT NULL, leg_id UUID FK NOT NULL, trade_version INT NOT NULL, cashflow_type VARCHAR(24) NOT NULL, direction VARCHAR(8) NOT NULL, currency CHAR(3) NOT NULL, amount NUMERIC(19,4) NOT NULL CHECK (amount > 0), value_date DATE NOT NULL, status VARCHAR(24) NOT NULL /* SCHEDULED | CANCELLED */, created_at_utc TIMESTAMPTZ NOT NULL DEFAULT NOW())`.
- **`trade_events` (Append-Only):** `(event_id UUID PK, deal_id UUID FK NOT NULL, trade_version INT NOT NULL, event_type VARCHAR(32) NOT NULL /* CREATED | UPDATED | SUBMITTED | AUTO_BOOKED_STP | APPROVED | REJECTED | CANCELLED */, from_status VARCHAR(24), to_status VARCHAR(24) NOT NULL, actor_id UUID NOT NULL, reason VARCHAR(500), trace_id VARCHAR(64) NOT NULL, snapshot_json JSONB NOT NULL, occurred_at_utc TIMESTAMPTZ NOT NULL DEFAULT NOW())`.

### 3.6. Khung Mở rộng Schema cho Wave 2B, Wave 3 & Wave 4 (`[TARGET]` — Chưa tạo ở MVP)
- **Wave 2B (`V6__init_limits.sql` — cắm trực tiếp vào `PreTradeLimitPort`):**
  - `counterparty_limits (limit_id UUID PK, counterparty_id UUID FK, product_group VARCHAR(32), limit_currency CHAR(3), limit_amount NUMERIC(19,4), reserved_amount NUMERIC(19,4), utilized_amount NUMERIC(19,4), effective_from DATE, effective_to DATE, status VARCHAR(16), version BIGINT, CHECK (reserved_amount + utilized_amount <= limit_amount))`
  - `limit_reservations (reservation_id UUID PK, limit_id UUID FK, deal_id UUID UNIQUE, exposure_amount NUMERIC(19,4), currency CHAR(3), status VARCHAR(16))`
- **Wave 3 (`settlement/`):** `settlement_obligations`, `ssi_instructions` (versioned), `payment_instructions`, `payment_messages` (ISO 20022), `external_payment_statuses`, `bank_statement_entries`, `reconciliation_breaks`.
- **Wave 4 (`accounting/`):** `accounting_rules`, `accounting_events`, `journal_entries`, `journal_lines`, `gl_posting_references`.

---

## 4. Mô hình Trạng thái (State Machines)

### 4.1. Vòng đời Giao dịch FX Spot (`fx_deals.status` `[CONFIRMED]`)

```mermaid
stateDiagram-v2
    [*] --> DRAFT : FO_TRADER tao giao dich (POST /fx-deals)
    DRAFT --> DRAFT : FO_TRADER sua khi con DRAFT (PUT /fx-deals/{id})
    DRAFT --> CANCELLED : FO_TRADER huy nhap (POST /cancel)
    DRAFT --> PENDING_APPROVAL : POST /submit - Mac dinh 4 mat (MAKER_CHECKER)
    DRAFT --> BOOKED : POST /submit - Chi khi Book bat STP & trong nguong (STP_AUTO)
    PENDING_APPROVAL --> BOOKED : FO_SUPERVISOR cung DESK khac Maker duyet (POST /approve)
    PENDING_APPROVAL --> REJECTED : FO_SUPERVISOR cung DESK khac Maker tu choi + ly do (POST /reject)
    PENDING_APPROVAL --> CANCELLED : FO_TRADER / FO_SUPERVISOR thu hoi co ly do (POST /cancel)
    BOOKED --> CANCELLED : FO_SUPERVISOR cung DESK huy co ly do theo policy (POST /cancel)
    BOOKED --> MATURED : Den han sau value_date & hoan tat nghia vu (Wave 3/EOD)
    REJECTED --> [*]
    CANCELLED --> [*]
    MATURED --> [*]
```

#### Ma trận Chuyển trạng thái & Kiểm soát Bắt buộc
| Trạng thái nguồn | Hành động | Quyền & Scope (Cùng DESK) | Điều kiện tiên quyết | Trạng thái đích | Hiệu ứng phụ & Audit |
|---|---|---|---|---|---|
| *(Mới)* | `CREATE` | `FO_TRADER` | `Idempotency-Key`, Book thuộc Desk user, cặp tiền/đối tác `ACTIVE`, ngày lễ & tolerance hợp lệ | `DRAFT` | Tạo `fx_deals` + 2 `fx_deal_legs` + `trade_events` + `audit_events` |
| `DRAFT` | `UPDATE` | `FO_TRADER` | Khớp `version`, dữ liệu hợp lệ | `DRAFT` | Cập nhật `fx_deals` & 2 legs, tăng `version`, ghi `trade_events` & `audit_events` |
| `DRAFT` | `SUBMIT` *(Default)* | `FO_TRADER` | `Idempotency-Key`, khớp `version`, gọi `PreTradeLimitPort` (`SKIPPED_MVP`), Book `stp_enabled = false` hoặc vượt ngưỡng STP | `PENDING_APPROVAL` (`MAKER_CHECKER`) | Ghi `limit_check_status = SKIPPED_MVP`, `trade_events (SUBMITTED)`, `audit_events` |
| `DRAFT` | `SUBMIT` *(STP)* | `FO_TRADER` | `Idempotency-Key`, khớp `version`, gọi `PreTradeLimitPort` (`SKIPPED_MVP`), Book `stp_enabled = true` & trong trần STP | `BOOKED` (`STP_AUTO`, `approved_by = NULL`) | Sinh 2 `contractual_cashflows`, ghi `outbox_events (FxDealBooked)`, `trade_events (AUTO_BOOKED_STP)`, `audit_events (DEAL_AUTO_BOOKED_STP)` |
| `PENDING_APPROVAL` | `APPROVE` | `FO_SUPERVISOR` | `Idempotency-Key`, khớp `version`, **`actor != created_by`** | `BOOKED` (`MAKER_CHECKER`) | Sinh 2 `contractual_cashflows`, ghi `outbox_events (FxDealBooked)`, `trade_events (APPROVED)`, `audit_events (DEAL_APPROVED)` |
| `PENDING_APPROVAL` | `REJECT` | `FO_SUPERVISOR` | `Idempotency-Key`, khớp `version`, **`actor != created_by`**, có `reason` | `REJECTED` | Ghi `outbox_events (FxDealRejected)`, `trade_events`, `audit_events` |
| `DRAFT` / `PENDING` / `BOOKED` | `CANCEL` | `FO_TRADER` (`DRAFT`/`PENDING`) hoặc `FO_SUPERVISOR` (`BOOKED`) | `Idempotency-Key`, khớp `version`, có `reason` | `CANCELLED` | Đánh dấu `contractual_cashflows = CANCELLED` (nếu có), ghi `outbox_events (FxDealCancelled)`, `audit_events` |

### 4.2. Vòng đời Phiên & Refresh Token (`user_sessions.status` `[CONFIRMED]`)

```mermaid
stateDiagram-v2
    [*] --> ACTIVE : Login thanh cong (cap Refresh Cookie)
    ACTIVE --> ROTATED : POST /auth/refresh hop le (tao phien moi cung family_id)
    ACTIVE --> REVOKED : Logout / Logout-All / Admin thu hoi
    ACTIVE --> EXPIRED : Qua expires_at_utc (8h)
    ROTATED --> COMPROMISED : Phat hien tai su dung token cu -> Thu hoi toan bo family_id
    REVOKED --> [*]
    COMPROMISED --> [*]
    EXPIRED --> [*]
```

---

## 5. Hợp đồng API Cốt lõi (Contract-First OpenAPI 3.1 Blueprint `[PROPOSED]`)

> Hợp đồng chính thức sẽ được soạn tại `docs/architecture/openapi/tfx-v1.yaml` ở Phase 0 trước khi code và sinh client sang `frontend/src/api/generated/`.

### 5.1. Quy ước Chung & Phong bì Chuẩn (`docs/standards/api-and-db-standards.md`)
- **Base URI:** `/api/v1/<plural-kebab-resource>`
- **Headers:** `Authorization: Bearer <accessToken>`, `Idempotency-Key: <uuid-v4>` (bắt buộc cho `POST` biến đổi trạng thái FX), `traceparent` (W3C Trace Context).
- **Pagination Envelope (default `size=20`, hard max `size=100`):**
```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalElements": 142,
  "totalPages": 8
}
```
- **RFC 7807 Error Envelope (`application/problem+json` cho mọi `4xx`/`5xx`):**
```json
{
  "type": "https://errors.enterprise.internal/maker-checker-violation",
  "title": "Maker-Checker Violation",
  "status": 403,
  "detail": "The deal creator is not permitted to approve or reject their own FX deal.",
  "instance": "/api/v1/fx-deals/8f14e45f-ceea-467f-a8fa-3b2a9d22c001/approve",
  "errorCode": "MAKER_CHECKER_VIOLATION",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "errors": []
}
```

### 5.2. Danh mục Endpoints MVP

#### A. Xác thực & Quản lý Phiên (`/api/v1/auth`)
| Method | Endpoint | Auth / Role | Mô tả |
|---|---|---|---|
| `POST` | `/api/v1/auth/login` | Public (Rate-limited) | Đăng nhập -> Access JWT (15m) + `Set-Cookie: tfx_rt` (`HttpOnly; Secure; SameSite=Strict`) |
| `POST` | `/api/v1/auth/refresh` | `HttpOnly` Refresh Cookie | Quay vòng Refresh Token + Reuse Detection |
| `POST` | `/api/v1/auth/logout` | Authenticated | Thu hồi phiên hiện tại & xóa cookie |
| `POST` | `/api/v1/auth/logout-all` | Authenticated | Thu hồi toàn bộ phiên `ACTIVE` của người dùng |
| `GET` | `/api/v1/auth/me` | Authenticated | Trả thông tin user, `roles`, `authorities`, `desks` |
| `GET` | `/api/v1/auth/sessions` | Authenticated | Liệt kê phiên hoạt động của chính người dùng |
| `DELETE` | `/api/v1/auth/sessions/{sessionId}` | Authenticated (Own) / `SYSTEM_ADMIN` | Thu hồi 1 phiên cụ thể (kiểm tra chủ phiên) |

#### B. Dữ liệu Tham chiếu & Cấu hình STP (`/api/v1/reference-data`)
| Method | Endpoint | Authority | Mô tả |
|---|---|---|---|
| `GET` | `/api/v1/reference-data/currency-pairs` | `REF_DATA_READ` | Danh sách cặp tiền `ACTIVE`, `spotLagDays`, `marketReferenceRate`, `maxToleranceBps` |
| `GET` | `/api/v1/reference-data/counterparties` | `REF_DATA_READ` | Danh sách đối tác `ACTIVE` (phân trang, tìm kiếm) |
| `GET` | `/api/v1/reference-data/books` | `REF_DATA_READ` | Danh sách sổ giao dịch lọc theo Desk user, gồm cờ `stpEnabled` & `stpMaxAmountVnd` |
| `PATCH` | `/api/v1/reference-data/books/{bookId}/stp-config` | `BOOK_STP_ADMIN` (`SYSTEM_ADMIN`) | Bật/tắt cơ chế đi thẳng (`stpEnabled`) & ngưỡng `stpMaxAmountVnd` (kèm `expectedVersion` & ghi `audit_events` trước/sau) |

*(Ghi chú: Endpoints `/api/v1/limits` sẽ được bổ sung vào **Wave 2B** khi bật Counterparty Limit Engine.)*

#### C. Giao dịch FX Spot (`/api/v1/fx-deals`)
| Method | Endpoint | Authority | `Idempotency-Key` | Mô tả |
|---|---|---|---|---|
| `POST` | `/api/v1/fx-deals` | `FX_DEAL_CREATE` (`FO_TRADER`) | **Bắt buộc** | Tạo giao dịch `DRAFT`, trả `201 Created` + 2 legs |
| `GET` | `/api/v1/fx-deals` | `FX_DEAL_READ` | Không | Blotter có phân trang + filter — **Anti-IDOR lọc cứng theo `DESK` của user** |
| `GET` | `/api/v1/fx-deals/{dealId}` | `FX_DEAL_READ` | Không | Chi tiết giao dịch + 2 legs + `contractualCashflows` + `tradeEvents` + 3 trục trạng thái |
| `PUT` | `/api/v1/fx-deals/{dealId}` | `FX_DEAL_UPDATE` (`FO_TRADER`) | Không (dùng `expectedVersion`) | Sửa giao dịch khi còn `DRAFT` |
| `POST` | `/api/v1/fx-deals/{dealId}/submit` | `FX_DEAL_SUBMIT` (`FO_TRADER`) | **Bắt buộc** | Nộp lệnh: gọi `PreTradeLimitPort` (`SKIPPED_MVP`) -> mặc định sang `PENDING_APPROVAL` (hoặc `BOOKED` nếu Book bật STP thỏa ngưỡng) |
| `POST` | `/api/v1/fx-deals/{dealId}/approve` | `FX_DEAL_APPROVE` (`FO_SUPERVISOR`) | **Bắt buộc** | Phê duyệt 4 mắt (`PENDING_APPROVAL -> BOOKED`, cùng Desk, `actor != createdBy`) |
| `POST` | `/api/v1/fx-deals/{dealId}/reject` | `FX_DEAL_APPROVE` (`FO_SUPERVISOR`) | **Bắt buộc** | Từ chối (`PENDING_APPROVAL -> REJECTED`, cùng Desk, `actor != createdBy`, bắt buộc `reason`) |
| `POST` | `/api/v1/fx-deals/{dealId}/cancel` | `FX_DEAL_CANCEL` | **Bắt buộc** | Hủy có `reason` bắt buộc (cùng Desk, theo thẩm quyền trạng thái) |

**Ví dụ `GET /api/v1/fx-deals/{dealId}` Response (`200 OK` — tách 3 trục trạng thái + hiển thị `approvalMode` & `limitCheckStatus`):**
```json
{
  "dealId": "8f14e45f-ceea-467f-a8fa-3b2a9d22c001",
  "dealRef": "TFX-20261214-000001",
  "productType": "FX_SPOT",
  "tradeVersion": 1,
  "version": 2,
  "tradeStatus": "BOOKED",
  "approvalMode": "MAKER_CHECKER",
  "limitCheckStatus": "SKIPPED_MVP",
  "settlementStatus": "NOT_INITIATED",
  "accountingStatus": "NOT_GENERATED",
  "deskCode": "FX_HCM",
  "bookCode": "FX_SPOT_HCM_01",
  "counterpartyCode": "CP_BANK_A",
  "currencyPair": "USD/VND",
  "direction": "BUY",
  "baseCurrency": "USD",
  "quoteCurrency": "VND",
  "baseAmount": "1000000.00",
  "dealRate": "25000.000000",
  "quoteAmount": "25000000000",
  "tradeDate": "2026-12-14",
  "valueDate": "2026-12-16",
  "legs": [
    { "legNumber": 1, "payReceive": "RECEIVE", "currency": "USD", "amount": "1000000.00", "valueDate": "2026-12-16" },
    { "legNumber": 2, "payReceive": "PAY", "currency": "VND", "amount": "25000000000", "valueDate": "2026-12-16" }
  ],
  "contractualCashflows": [
    { "cashflowId": "cf000001-...", "direction": "RECEIVE", "currency": "USD", "amount": "1000000.00", "valueDate": "2026-12-16", "status": "SCHEDULED" },
    { "cashflowId": "cf000002-...", "direction": "PAY", "currency": "VND", "amount": "25000000000", "valueDate": "2026-12-16", "status": "SCHEDULED" }
  ],
  "createdBy": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "createdAtUtc": "2026-12-14T08:15:00Z",
  "approvedBy": "9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d",
  "approvedAtUtc": "2026-12-14T08:18:12Z"
}
```

#### D. Kiểm toán (`/api/v1/audit-events`)
| Method | Endpoint | Authority | Mô tả |
|---|---|---|---|
| `GET` | `/api/v1/audit-events` | `AUDIT_READ` (`AUDITOR`, `SYSTEM_ADMIN` chỉ đọc) | Tra cứu dấu vết kiểm toán có phân trang theo `resourceType`, `resourceId`, `actorId`, `traceId`, khoảng thời gian UTC |

---

## 6. Hợp đồng Sự kiện Miền (Domain Event / Outbox Envelope `[PROPOSED]`)

```json
{
  "eventId": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "eventType": "FxDealBooked",
  "schemaVersion": 1,
  "occurredAtUtc": "2026-12-14T08:18:12.415Z",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736",
  "aggregateType": "FX_DEAL",
  "aggregateId": "8f14e45f-ceea-467f-a8fa-3b2a9d22c001",
  "aggregateVersion": 2,
  "payload": {
    "dealRef": "TFX-20261214-000001",
    "productType": "FX_SPOT",
    "approvalMode": "MAKER_CHECKER",
    "limitCheckStatus": "SKIPPED_MVP",
    "deskCode": "FX_HCM",
    "bookCode": "FX_SPOT_HCM_01",
    "counterpartyId": "c1000000-0000-0000-0000-000000000001",
    "currencyPair": "USD/VND",
    "direction": "BUY",
    "baseCurrency": "USD",
    "quoteCurrency": "VND",
    "baseAmount": "1000000.00",
    "dealRate": "25000.000000",
    "quoteAmount": "25000000000",
    "tradeDate": "2026-12-14",
    "valueDate": "2026-12-16",
    "cashflows": [
      { "cashflowId": "cf000001-...", "direction": "RECEIVE", "currency": "USD", "amount": "1000000.00", "valueDate": "2026-12-16" },
      { "cashflowId": "cf000002-...", "direction": "PAY", "currency": "VND", "amount": "25000000000", "valueDate": "2026-12-16" }
    ]
  }
}
```
