# Bộ Tài liệu Phân tích & Kiến trúc Preview (`docs-preview/`)

- **Dự án:** Treasury FX Engine (`TFX`) — Package gốc `com.enterprise.tfx`
- **Trạng thái bộ tài liệu:** `[PROPOSED — SCOPE CONFIRMED]` — *Đã cập nhật đầy đủ theo 6 quyết định phạm vi & kiến trúc đã chốt; sẵn sàng chuyển sang Phase 0 (đồng bộ SSOT `docs/` + `project-profile.yaml` và khởi tạo mã nguồn) ngay khi có lệnh xác nhận.*
- **Ngày cập nhật:** `2026-12-14`
- **Cơ sở đầu vào:**
  1. Tài liệu 1 (56 trang): *Học và Triển khai Hệ thống Treasury Ngân hàng — Bản tổng hợp chi tiết* (29/10/2026)
  2. Tài liệu 2 (33 trang): *Treasury Banking Platform — Solution Architecture (`SA-TRSY-001` v1.1)* (24/10/2026)
  3. Bộ quy chuẩn dự án (`[CURRENT]`): `AGENTS.md`, `project-profile.yaml`, `backend/AGENTS.md`, `frontend/AGENTS.md`, `docs/standards/*`, `docs/security/security-baseline.md`, `.agents/local-env.md`

> [!IMPORTANT]
> Theo **Human Approval Gates (`AGENTS.md` Mục 5)**, bộ tài liệu trong `docs-preview/` chưa sửa bất kỳ file mã nguồn hay quy chuẩn gốc nào (`project-profile.yaml`, `docs/*`). Việc đồng bộ SSOT và dựng khung mã nguồn sẽ chỉ bắt đầu khi bạn xác nhận kích hoạt **Phase 0**.

---

## 1. Mục lục Bộ Tài liệu

| STT | Tài liệu | Nội dung trọng tâm | Trạng thái |
|---|---|---|---|
| **01** | [01-prd-analysis.md](./01-prd-analysis.md) | Mục tiêu, ranh giới MVP đã chốt, đối chiếu quy chuẩn repo, ma trận vai trò & SoD (Anti-IDOR cùng `DESK`), luồng nghiệp vụ FX Spot (4 mắt mặc định + STP có cấu hình), Business Rules, NFRs (gỡ `PCI-DSS`), Acceptance Criteria (`Given/When/Then`) và bảng quyết định đã chốt. | `[CONFIRMED SCOPE]` |
| **02** | [02-system-architecture.md](./02-system-architecture.md) | 8 Nguyên tắc kiến trúc & 6 Proposed ADRs (`ADR-001..006`); kiến trúc **Modular Monolith** (`Java 17 / Spring Boot 3.x / PostgreSQL 16 / React 18 + TS 5`); khung `PreTradeLimitPort` chờ sẵn Wave 2B (`NoOp -> SKIPPED_MVP`); 3 Sequence Diagrams (Auth phương án A, FX Capture/Submit 4-Eyes & STP, Maker-Checker Approve); Idempotency, Outbox, STRIDE Threat Model, RFC 7807 & Observability. | `[ALIGNED]` |
| **03** | [03-data-and-api-contracts.md](./03-data-and-api-contracts.md) | Quy ước dữ liệu tài chính (`NUMERIC`, `BigDecimal`, JSON string, UTC vs `DATE`); ERD PostgreSQL 16 gọn sạch theo 4 Flyway migrations (`V1..V4`), `books` có cờ `stp_enabled`/`stp_max_amount_vnd`, `fx_deals` có DB constraint SoD/STP và `limit_check_status`; State Machines; **OpenAPI 3.1 Blueprint** (`/auth`, `/reference-data`, `/fx-deals`, `/audit-events`) và Domain Event Envelope. | `[ALIGNED]` |
| **04** | [04-mvp-roadmap-and-tasks.md](./04-mvp-roadmap-and-tasks.md) | Kế hoạch triển khai **5 Phase MVP** (Phase 0 Đồng bộ SSOT/OpenAPI/Bootstrap -> Phase 1 Auth Phương án A -> Phase 2 RefData + STP Config + Idempotency + Limit Hook -> Phase 3 FX Spot Core & Blotter -> Phase 4 Hardening & UAT), Ma trận rủi ro, Checklist nghiệm thu MVP và lộ trình **Wave 2B (Limit Engine) -> Wave 7**. | `[ALIGNED]` |

---

## 2. Tóm tắt 6 Quyết định Đã Chốt cho MVP

| Hạng mục | Quyết định Chính thức | Ánh xạ Thiết kế |
|---|---|---|
| **Phạm vi Sản phẩm (`OQ-01`)** | **Làm FX Spot trước, mở rộng sau** | Triển khai trọn vẹn `fxdeal/` (FX Spot); giữ bảng `fx_deal_legs` + `contractual_cashflows` sẵn sàng mở rộng MM/FX Forward/Swap |
| **Maker-Checker & STP (`OQ-02`)** | **Mọi giao dịch cần 4 mắt duyệt; có cơ chế đi thẳng (STP) nếu được setup** | Cập nhật `maker_checker_required: true` ở Phase 0; thêm `books.stp_enabled` (mặc định `false`) & `stp_max_amount_vnd`; DB constraint kép cho `MAKER_CHECKER` và `STP_AUTO` |
| **Xác thực & Phiên (`OQ-04`)** | **Phương án A (Built-in Auth)** | Argon2id/BCrypt + RS256 Access JWT (15m, lưu RAM) + Rotating Refresh Token (`HttpOnly; Secure; SameSite=Strict` cookie) + DB `user_sessions` (Reuse Detection), bọc sau `CurrentUserProvider` |
| **Hạn mức (`OQ-06`)** | **Xây khung kiến trúc sẵn sàng, tạm thời chưa làm engine** | Khai báo `PreTradeLimitPort` + `NoOpPreTradeLimitAdapter` trả `SKIPPED_MVP` tường minh; không tạo bảng limit thừa ở MVP; triển khai thật ở **Wave 2B (`V5__init_limits.sql`)** |
| **Khung Tuân thủ (`OQ-03`)** | **Gỡ `PCI-DSS`** | Chỉ áp dụng `ISO/IEC 27001` & nguyên tắc an toàn hệ thống ngân hàng; gỡ `PCI-DSS` khỏi `project-profile.yaml` ở Phase 0 |
| **Cô lập Dữ liệu (`OQ-09`)** | **Anti-IDOR tạm thời trong cùng `DESK`** | `FO_TRADER` & `FO_SUPERVISOR` lọc theo `desk_id IN currentUser.deskIds()`, chặn tuyệt đối truy cập chéo Desk khác |

---

## 3. Hướng dẫn Đọc nhanh theo Vai trò

- **Business Owner / BA:** Xem [01-prd-analysis.md](./01-prd-analysis.md) (Mục 4.2 Luồng 4 mắt/STP, Mục 5 Business Rules, Mục 8.3 các tham số mặc định FX Spot `OQ-07`) và Checklist nghiệm thu ở [04-mvp-roadmap-and-tasks.md](./04-mvp-roadmap-and-tasks.md).
- **Architect / Security Lead:** Xem [02-system-architecture.md](./02-system-architecture.md) (ADRs, `PreTradeLimitPort`, STRIDE) và [03-data-and-api-contracts.md](./03-data-and-api-contracts.md) (DB constraints SoD/STP & OpenAPI).
- **Backend / Frontend Dev & QA:** Xem [03-data-and-api-contracts.md](./03-data-and-api-contracts.md) (Schema `V1..V4` & JSON contract) và [04-mvp-roadmap-and-tasks.md](./04-mvp-roadmap-and-tasks.md) (Thứ tự Task Phase 0 -> Phase 4).

---

## 4. Bước Tiếp theo (Chờ Xác nhận Kích hoạt Phase 0)

Khi bạn phê duyệt triển khai **Phase 0**, hệ thống sẽ thực hiện tuần tự:
1. Đồng bộ `project-profile.yaml` (`maker_checker_required: true`, gỡ `PCI-DSS`), tạo các ADR chính thức trong `docs/architecture/adr/` và cập nhật `docs/architecture/open-decisions.md`.
2. Soạn hợp đồng OpenAPI 3.1 chính thức tại `docs/architecture/openapi/tfx-v1.yaml`.
3. Khởi tạo khung dự án `backend/` (Java 17 / Spring Boot 3.x / Maven / PostgreSQL / Flyway) và `frontend/` (React 18 / TypeScript 5 / Vite / OpenAPI codegen).
