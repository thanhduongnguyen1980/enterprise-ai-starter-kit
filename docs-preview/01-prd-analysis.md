# 01 — Phân tích Yêu cầu & Nghiệp vụ (PRD Analysis)

- **Dự án:** Treasury FX Engine (`TFX`) — Package gốc `com.enterprise.tfx`
- **Trạng thái tài liệu:** `[PROPOSED — SCOPE CONFIRMED]` (Đã cập nhật theo các quyết định đã chốt của Stakeholder; chờ lệnh đồng bộ vào SSOT `docs/` và `project-profile.yaml`)
- **Nguồn đối chiếu:**
  1. *Tài liệu 1 (56 trang):* Học và Triển khai Hệ thống Treasury Ngân hàng (Ngày lập 29/10/2026)
  2. *Tài liệu 2 (33 trang):* Treasury Banking Platform — Solution Architecture `SA-TRSY-001` v1.1 (Ngày lập 24/10/2026)
  3. *Quy chuẩn kho mã nguồn (`[CURRENT]`):* `AGENTS.md`, `project-profile.yaml`, `backend/AGENTS.md`, `frontend/AGENTS.md`, `docs/standards/*`, `docs/security/security-baseline.md`
- **Tài liệu liên quan:** [README.md](./README.md) | [02-system-architecture.md](./02-system-architecture.md) | [03-data-and-api-contracts.md](./03-data-and-api-contracts.md) | [04-mvp-roadmap-and-tasks.md](./04-mvp-roadmap-and-tasks.md)

---

## 1. Bối cảnh, Mục tiêu Bài toán & Ranh giới Hệ thống

### 1.1. Mục tiêu Kinh doanh & Công nghệ `[TARGET]`
Từ tổng hợp hai tài liệu đầu vào, hệ thống **Treasury Banking Platform** được định hướng hỗ trợ hoạt động nguồn vốn và thị trường tài chính của ngân hàng thương mại, giải quyết các mục tiêu cốt lõi:
1. **Quản lý tập trung vòng đời giao dịch (Trade Capture -> Validation -> Approval -> Settlement -> Accounting -> Closure):** Giảm nhập liệu thủ công, chuẩn hóa công thức tính dòng tiền/lãi/tỷ giá và chống sai lệch số liệu giữa các khối Front Office (FO), Middle Office (MO), Back Office (BO) và Finance.
2. **Kiểm soát rủi ro và tuân thủ ngay từ nguồn (Risk & Control by Design):** Phân tách nhiệm vụ (Segregation of Duties — SoD), phê duyệt 4 mắt mặc định (Maker-Checker) có hỗ trợ đi thẳng (STP) khi được cấu hình tường minh, lưu vết kiểm toán bất biến (Immutable Audit Trail) và sẵn sàng tích hợp kiểm soát hạn mức trước giao dịch (Pre-Trade Limit).
3. **Truy vết xuyên suốt (End-to-End Lineage):** Mỗi giao dịch (`Trade ID`) truy vết được xuyên suốt tới lịch dòng tiền (`Contractual Cashflow`), và ở các Wave sau tới nghĩa vụ thanh toán (`Settlement Obligation`), lệnh thanh toán (`Payment Instruction`), bút toán kế toán (`Accounting Event / GL`) và đối soát (`Reconciliation`).
4. **Kiến trúc mở rộng an toàn:** Tách bạch các trục trạng thái nghiệp vụ, đảm bảo tính toàn vẹn dữ liệu/idempotency và mở rộng sản phẩm mà không làm xáo trộn lõi.

### 1.2. Phạm vi Tổng thể vs Phạm vi MVP Đã Chốt `[CONFIRMED SCOPE]`

| Khía cạnh | Tầm nhìn Tổng thể (`[TARGET]` — Wave 0–7) | Phạm vi MVP Đã Chốt (`Wave 1 & Wave 2A`) | Chưa làm ở MVP / Lộ trình Mở rộng |
|---|---|---|---|
| **Nền tảng & Bảo mật** | Enterprise SSO/OIDC + MFA + PAM, RBAC/ABAC, SoD, SIEM | **Phương án A (Built-in Auth):** Username/Password (Argon2id/BCrypt) + RS256 Access JWT (15m, lưu RAM) + Rotating Refresh Token (`HttpOnly` cookie, 8h) + DB Session & Reuse Detection; RBAC + **Anti-IDOR trong cùng `DESK`**; Immutable Audit Trail; RFC 7807; OpenTelemetry | Nâng cấp Enterprise SSO/OIDC + MFA (Production), PAM, SIEM |
| **Tuân thủ (Compliance)** | ISO/IEC 27001, quy định an toàn HTTT & ngoại hối NHNN, BCBS 239 | **ISO/IEC 27001** & nguyên tắc an toàn ngân hàng (**gỡ `PCI-DSS`** khỏi phạm vi dự án) | Đánh giá pháp lý Cloud & BCBS 239 chi tiết ở Wave 5–7 |
| **Sản phẩm (Products)** | FX (Spot, Forward, Swap, NDF), Money Market (MM), Fixed Income/Securities, Derivatives (IRS/CCS), Repo | **Chỉ FX Spot** hoàn chỉnh end-to-end; thiết kế schema `fx_deal_legs` + `contractual_cashflows` sẵn sàng mở rộng đa sản phẩm về sau | Money Market, FX Forward/Swap, Securities, IRS/CCS (Wave 6); Không thay thế Core Banking |
| **Phê duyệt & Vòng đời** | Capture -> Pre-Trade Limit -> Maker-Checker / STP -> Confirmation -> Settlement/ISO 20022 -> GL -> EOD | Capture (`DRAFT`) -> Validate -> Submit -> **Mặc định 100% qua 4 mắt Maker-Checker (`PENDING_APPROVAL -> BOOKED/REJECTED`)**; hỗ trợ **đi thẳng (STP -> `BOOKED`) chỉ khi cấu hình bật trên Book & thỏa ngưỡng**; Cancel có lý do; Xem Blotter & 2 Contractual Cashflows | Settlement/Payment Hub/SWIFT ISO 20022 (Wave 3), Accounting/GL & EOD (Wave 4) |
| **Kiểm soát Hạn mức** | Pre-Trade Counterparty Limit, Exposure Aggregation, Limit Override Workflow, VaR/ES | **Chỉ dựng khung kiến trúc sẵn sàng (`PreTradeLimitPort` + `NoOpPreTradeLimitAdapter` ghi rõ trạng thái `SKIPPED_MVP`)** — tạm thời chưa xây logic/bảng tính hạn mức | **Wave 2B:** Kích hoạt Counterparty Limit Engine thật (`SELECT ... FOR UPDATE`, Fail-Closed, Limit Override) ngay sau MVP |
| **Hạ tầng Triển khai** | Hybrid: Bank DC / Private Cloud + AWS Auxiliary Workloads | Local / On-prem single-zone (Java 17 / Spring Boot 3.x + PostgreSQL 16 + React 18) | AWS Hybrid Cloud, Direct Connect, DR đa vùng (Wave 7) |

### 1.3. Đối chiếu 2 Tài liệu Đầu vào với Quy chuẩn Repo (`[CURRENT]`) — Đã Chốt Hướng Xử lý

| Hạng mục | Quy chuẩn Kho mã nguồn hiện tại (`[CURRENT]`) | Quyết định Đã Chốt | Hành động ở Phase 0 (`T0.1`) |
|---|---|---|---|
| **Tên dự án & Sản phẩm** | `project-profile.yaml`: `Treasury FX Engine (TFX)`, `com.enterprise.tfx` | **Chốt (`OQ-01`):** Làm **FX Spot** trước, cấu trúc sẵn sàng mở rộng sản phẩm sau | Giữ nguyên `TFX` / `com.enterprise.tfx`; ghi rõ phạm vi trong `docs/domain/`. |
| **Cờ Maker-Checker** | `project-profile.yaml` dòng 15: `maker_checker_required: false` | **Chốt (`OQ-02`):** **Mọi giao dịch cần 4 mắt duyệt**, hỗ trợ đi thẳng (STP) nếu được setup | Cập nhật `project-profile.yaml` -> **`maker_checker_required: true`** (cần xác nhận khi mở Phase 0). |
| **Khung tuân thủ** | `project-profile.yaml` dòng 12: có `PCI-DSS` | **Chốt (`OQ-03`):** **Gỡ `PCI-DSS`**, giữ `ISO/IEC 27001` & quy định ngân hàng/NHNN | Gỡ `PCI-DSS` khỏi `project-profile.yaml` ở `T0.1`. |
| **Xác thực & Phiên** | `frontend/AGENTS.md` cấm token trong `localStorage`; `security-baseline.md` yêu cầu deny-by-default + Anti-IDOR | **Chốt (`OQ-04`):** Chọn **Phương án A (Built-in Auth)** có adapter `CurrentUserProvider` sẵn sàng lên OIDC/SSO | Ghi thành `ADR-002` chính thức. |
| **Hạn mức (Limits)** | Doc 1 & Doc 2 yêu cầu Pre-Trade Limit | **Chốt (`OQ-06`):** Xây **khung kiến trúc sẵn sàng (`PreTradeLimitPort`)**, tạm thời chưa implement engine tính toán | Ghi thành `ADR-004` / Wave 2B; lưu rõ `limit_check_status = SKIPPED_MVP` (cấm giả mạo `PASSED`). |
| **Cô lập Anti-IDOR** | `security-baseline.md` yêu cầu object-level AuthZ | **Chốt (`OQ-09`):** Cô lập dữ liệu **trong cùng `DESK`** ở MVP | Áp dụng lọc `desk_id IN currentUser.deskIds()` trên mọi truy vấn/thao tác `fx_deals`. |

---

## 2. Tác nhân (Actors / Roles), Phân quyền & Phân tách Nhiệm vụ (SoD)

### 2.1. Danh sách Tác nhân Hệ thống `[CONFIRMED]`

| Mã Vai trò (Role Code) | Nhóm nghiệp vụ | Trách nhiệm chính trong MVP | Phạm vi truy cập dữ liệu (Anti-IDOR Scope) | Mở rộng Wave 2B–5 `[TARGET]` |
|---|---|---|---|---|
| `FO_TRADER` | Front Office (Maker) | Tạo giao dịch FX Spot (`DRAFT`), chỉnh sửa khi còn `DRAFT`, nộp duyệt (`SUBMIT`), hủy nháp/thu hồi lệnh chờ duyệt, xem blotter & 2 legs dòng tiền | **Trong cùng `DESK` được gán** (`desk_id IN user.deskIds`); cấm xem/sửa giao dịch của Desk khác | FX Forward/Swap, Money Market |
| `FO_SUPERVISOR` | Front Office (Checker) | Phê duyệt (`APPROVE`) hoặc từ chối (`REJECT`) giao dịch do Maker khác trong cùng Desk gửi lên; hủy giao dịch đã `BOOKED` có lý do theo policy | **Trong cùng `DESK` được gán**; bị chặn cứng khi `created_by == current_user` | Duyệt amend/rebook, vượt biên độ giá |
| `MO_RISK` | Middle Office / Risk | Chỉ đọc danh mục giao dịch trong MVP để giám sát | Đọc toàn bộ giao dịch trong Legal Entity; **không được tạo/sửa/duyệt giao dịch** | **Wave 2B:** Quản lý Counterparty Limits & Limit Override; Wave 5: VaR/ES, IPV |
| `BO_OPERATOR` | Back Office / Ops | Chỉ đọc giao dịch đã `BOOKED` và danh sách **Contractual Cashflows** (2 legs) trong MVP | Chỉ đọc (`READ_ONLY`) | Wave 3: Confirmation, SSI (Maker-Checker), Payment Instruction, đối soát |
| `FINANCE_VIEWER` | Finance / Accounting | Chỉ đọc giao dịch & dòng tiền hợp đồng trong MVP | Chỉ đọc (`READ_ONLY`) | Wave 4: Accounting Rules, GL Mapping, duyệt Journal, đối soát GL |
| `AUDITOR` | Kiểm toán nội bộ / Compliance | Tra cứu bảng `audit_events`, lịch sử `trade_events`, bằng chứng phê duyệt / STP theo `traceId` / `dealId` | Chỉ đọc (`READ_ONLY`) toàn bộ audit & trade history; **tuyệt đối không có quyền ghi** | Rà soát tuân thủ, kiểm tra định kỳ quyền truy cập |
| `SYSTEM_ADMIN` | IT / Platform Admin | Quản lý tài khoản người dùng, gán vai trò/desk, thu hồi phiên khẩn cấp, quản trị dữ liệu tham chiếu (cặp tiền, đối tác, lịch nghỉ, cấu hình STP trên Book nếu được ủy quyền) | Quản trị hệ thống; **không có quyền tạo hoặc phê duyệt giao dịch tài chính** | Vận hành batch/EOD, PAM break-glass |

### 2.2. Ma trận Phân tách Nhiệm vụ (Segregation of Duties — SoD) `[CONFIRMED]`

| Cặp quyền xung đột | Rủi ro nếu không tách | Kiểm soát bắt buộc trong kiến trúc MVP |
|---|---|---|
| **Người tạo (`Maker`) vs Người duyệt (`Checker`)** | Tự nhập tỷ giá/khối lượng bất lợi rồi tự phê duyệt | 1. Tầng Application: `!deal.getCreatedBy().equals(currentUser.userId())`<br>2. Tầng DB: `CHECK ((approval_mode = 'MAKER_CHECKER' AND (approved_by IS NULL OR approved_by <> created_by)) OR (approval_mode = 'STP_AUTO' AND approved_by IS NULL))`<br>3. Ghi `audit_events` kết quả `DENIED` khi vi phạm |
| **Người tạo giao dịch (`FO_TRADER`) vs Người bật cấu hình STP trên Book** | Trader tự bật cờ STP hoặc nâng trần STP để lách duyệt 4 mắt | Chỉ `SYSTEM_ADMIN` (hoặc Business Control theo cấu hình) được đổi cờ `stp_enabled`/`stp_max_amount_vnd`, mọi thay đổi bắt buộc ghi `audit_events` trước/sau |
| **Quản trị hệ thống (`SYSTEM_ADMIN`) vs Quyền giao dịch Tài chính** | Admin tự tạo/duyệt lệnh hoặc sửa dấu vết kiểm toán | `SYSTEM_ADMIN` không có `FX_DEAL_CREATE`/`FX_DEAL_APPROVE`; DB role ứng dụng không có quyền `UPDATE`/`DELETE` trên `audit_events` |
| **Người tạo giao dịch vs Người quản lý hạn mức (`MO_RISK`)** *(Wave 2B)* | Trader tự nâng hạn mức để lách kiểm soát | Cấm cấp đồng thời `FO_TRADER` và `MO_RISK` ngay từ bảng phân quyền MVP |

---

## 3. Bản đồ Năng lực (Business Capability Map) & Phạm vi Sản phẩm

### 3.1. Phân cấp Năng lực MVP (L0 -> L3) `[CONFIRMED]`

| Cấp L1 (Miền năng lực) | Cấp L2 (Khả năng nghiệp vụ) | Cấp L3 (Hành vi cụ thể có thể thiết kế & kiểm thử) | Giai đoạn |
|---|---|---|---|
| **Identity & Access** | Xác thực & Quản lý phiên (Phương án A) | Đăng nhập (Argon2id/BCrypt + brute-force lockout); phát RS256 Access JWT (15m, RAM) + Rotating Refresh Token (`HttpOnly` cookie, 8h) + Reuse Detection; xem & thu hồi phiên; đăng xuất toàn bộ thiết bị | **MVP (Phase 1)** |
| **Identity & Access** | Phân quyền, Anti-IDOR & SoD | Deny-by-default RBAC (`@PreAuthorize`), cô lập dữ liệu trong **cùng `DESK`**, chặn tự duyệt Maker-Checker kép (Service + DB) | **MVP (Phase 1 & 3)** |
| **Reference Data** | Dữ liệu tham chiếu & Cấu hình STP | Quản lý & tra cứu Tiền tệ (`currencies`), Cặp tiền (`currency_pairs`), Sổ giao dịch (`books` kèm cờ `stp_enabled`, `stp_max_amount_vnd`), Đối tác (`counterparties`), Lịch nghỉ lễ (`holiday_calendars`) | **MVP (Phase 2)** |
| **Risk / Limits (Hook)** | Khung kiến trúc Pre-Trade Limit | Khai báo `PreTradeLimitPort` + `NoOpPreTradeLimitAdapter` trả rõ `SKIPPED_MVP` (không giả mạo `PASSED`) để gắn Limit Engine ở Wave 2B mà không sửa lõi `fxdeal/` | **MVP (Phase 2 — Hook only)** |
| **FX Trade Management** | Ghi nhận, Tính toán & Xác thực FX Spot | Tạo FX Spot (`DRAFT`), kiểm tra trường bắt buộc, cặp tiền/đối tác `ACTIVE`, ngày giá trị theo lịch nghỉ, biên độ tỷ giá, tính 2 legs bằng `BigDecimal` | **MVP (Phase 3)** |
| **FX Trade Management** | Phê duyệt 4 mắt & Cơ chế STP | Nộp duyệt (`SUBMIT`): mặc định vào `PENDING_APPROVAL` chờ `FO_SUPERVISOR` duyệt/từ chối; nếu Book bật STP & thỏa ngưỡng -> tự động `BOOKED (STP_AUTO)`; hủy có lý do; lưu `trade_events` bất biến | **MVP (Phase 3)** |
| **Cashflow (Preview)** | Sinh Dòng tiền Hợp đồng | Tự động sinh 2 dòng tiền đối nghịch (`Contractual Cashflows`: `RECEIVE` + `PAY`) khi giao dịch đạt `BOOKED` | **MVP (Phase 3)** |
| **Audit & Observability** | Truy vết & Kiểm toán | Ghi `audit_events` append-only kèm `traceId`, masking dữ liệu nhạy cảm; API tra cứu audit cho `AUDITOR` | **MVP (Phase 1–3)** |
| **Risk / Limits (Full)** | Counterparty Limit Engine | Quản lý hạn mức đối tác, giữ chỗ `SELECT ... FOR UPDATE`, Fail-Closed, Limit Override | **Wave 2B `[TARGET]`** |
| **Settlement / Accounting / Risk** | Payment Hub/ISO 20022, GL/EOD, VaR/ES, MM/Derivatives, AWS Hybrid | Kích hoạt đọc từ `outbox_events`, mở rộng theo đúng lộ trình Wave 3–7 của Doc 2 | **Wave 3–7 `[TARGET]`** |

---

## 4. Luồng Nghiệp vụ Chính (Core Business Flows)

### 4.1. Luồng 1: Đăng nhập, Quản lý Phiên & Bảo vệ Truy cập (Phương án A) `[CONFIRMED]`
1. Người dùng nhập `username` và `password` trên React SPA.
2. Backend kiểm tra trạng thái tài khoản (`ACTIVE` / `LOCKED` / `DISABLED`) và đối chiếu mật khẩu băm (Argon2id hoặc BCrypt).
3. Nếu sai: tăng bộ đếm lỗi, khóa tạm 15 phút nếu đạt 5 lần sai liên tiếp trong 15 phút, ghi `audit_events` (`LOGIN_FAILED` / `LOGIN_LOCKED`) và trả RFC 7807 `401` / `423` (không tiết lộ tài khoản có tồn tại hay không).
4. Nếu đúng: tạo phiên `user_sessions`, phát hành **Access Token** (JWT RS256 15 phút chứa `sub`, `roles`, `deskIds`, `jti`, `sid` — React giữ **chỉ trong RAM**, cấm `localStorage`) và **Refresh Token** (opaque 256-bit lưu SHA-256 trong DB) đặt qua `HttpOnly; Secure; SameSite=Strict` Cookie. Ghi `audit_events` (`LOGIN_SUCCESS`).
5. Khi Access Token hết hạn: gọi `POST /api/v1/auth/refresh` để quay vòng Refresh Token (Rotation). Nếu phát hiện token cũ bị dùng lại (**Reuse Detection**), thu hồi toàn bộ chuỗi phiên (`family_id`), ghi `audit_events` (`TOKEN_REUSE_DETECTED`) và trả `401`.
6. Người dùng có thể xem danh sách phiên hoạt động, thu hồi từng phiên hoặc `logout-all`; mọi thao tác đều ghi `audit_events`.

### 4.2. Luồng 2: Ghi nhận, Kiểm tra STP & Phê duyệt 4 mắt Giao dịch FX Spot `[CONFIRMED]`

```mermaid
flowchart TD
    START(["FO Trader: Nhap giao dich FX Spot"]) --> CAPTURE["POST /api/v1/fx-deals (Idempotency-Key)"]
    CAPTURE --> AUTHZ{"Quyen FO_TRADER & Book thuoc cung DESK?"}
    AUTHZ -- "Khong" --> ERR403["403 Forbidden + Audit DENIED"]
    AUTHZ -- "Co" --> VAL{"Validate truong bat buoc, Cap tien, Doi tac, Ngay nghi le, Bien do gia"}
    VAL -- "Loi" --> ERR400["400 / 422 RFC 7807"]
    VAL -- "Hop le" --> DRAFT["Luu FX Deal trang thai DRAFT + 2 Legs + Audit"]
    DRAFT --> SUBMIT["Trader gui lenh: POST /fx-deals/{id}/submit (Idempotency-Key)"]
    SUBMIT --> LIM_HOOK["Goi PreTradeLimitPort (MVP: NoOp -> SKIPPED_MVP; Wave 2B: Check & Lock)"]
    LIM_HOOK --> STP_CHK{"Book co bat stp_enabled=true & Giao dich trong nguong STP?"}
    STP_CHK -- "Co (STP da setup)" --> BOOKED_STP["Atomic TX: BOOKED (approval_mode=STP_AUTO, approved_by=NULL) + 2 Cashflows + Outbox FxDealBooked + Audit"]
    STP_CHK -- "Khong (Mac dinh 4 mat)" --> PENDING["Cap nhat PENDING_APPROVAL (approval_mode=MAKER_CHECKER) + Audit"]
    PENDING --> CHECKER(["FO Supervisor cung DESK xem & xu ly"])
    CHECKER --> SOD{"Kiem tra SoD: Checker != Maker & cung DESK?"}
    SOD -- "Vi pham" --> ERR403_SOD["403 Maker-Checker / Scope Violation + Audit DENIED"]
    SOD -- "Hop le" --> DEC{"Quyet dinh cua Checker"}
    DEC -- "Tu choi (Reject + Reason)" --> REJECTED["Trang thai REJECTED + Audit"]
    DEC -- "Phe duyet (Approve)" --> BOOKED_MC["Atomic TX: BOOKED (approval_mode=MAKER_CHECKER) + 2 Cashflows + Outbox FxDealBooked + Audit"]
```

### 4.3. Luồng 3: Sửa đổi & Hủy Giao dịch `[CONFIRMED]`
- **Khi ở `DRAFT`:** `FO_TRADER` cùng `DESK` có thể cập nhật (`PUT /api/v1/fx-deals/{id}` kèm `version`) hoặc hủy (`CANCELLED`).
- **Khi ở `PENDING_APPROVAL`:** Không sửa trực tiếp; chỉ có thể `REJECT` (bởi `FO_SUPERVISOR` khác Maker) hoặc `CANCEL` (thu hồi có lý do).
- **Khi đã `BOOKED`:** **Cấm sửa đè (Immutable history).** Ở MVP hỗ trợ `CANCEL` có lý do bắt buộc (quyền `FO_SUPERVISOR` cùng `DESK`, ghi `trade_events`, đánh dấu `contractual_cashflows = CANCELLED`, ghi `outbox_events: FxDealCancelled` & `audit_events`).

### 4.4. Nguyên tắc Tách 3 Trục Trạng thái Độc lập (Chuẩn bị cho Wave 3–4)
Tuân thủ Doc 1 (Mục 7.4) & Doc 2 (Mục 1.1):
1. **Trade Lifecycle Status (`fx_deals.status` — MVP triển khai đầy đủ):** `DRAFT` | `PENDING_APPROVAL` | `BOOKED` | `REJECTED` | `CANCELLED` | `MATURED`.
2. **Settlement Status (Wave 3 — API hiển thị `NOT_INITIATED` ở MVP):** Không lưu trộn vào `fx_deals.status`.
3. **Accounting Status (Wave 4 — API hiển thị `NOT_GENERATED` ở MVP):** Không lưu trộn vào `fx_deals.status`.

---

## 5. Danh mục Quy tắc Nghiệp vụ (Business Rules Catalogue)

| Rule ID | Nhóm | Mô tả quy tắc | Biên kiểm tra & Precision | Trạng thái |
|---|---|---|---|---|
| `BR-AUTH-01` | Security | Mật khẩu tối thiểu 12 ký tự (chữ hoa/thường/số/ký tự đặc biệt), băm bằng Argon2id hoặc BCrypt (cost ≥ 12). | Cấm plaintext; cấm xuất hiện trong API/log. | Confirmed |
| `BR-AUTH-02` | Security | Khóa tạm 15 phút sau 5 lần đăng nhập sai liên tiếp trong cửa sổ 15 phút. | Reset bộ đếm khi đăng nhập thành công; ghi `audit_events`. | Confirmed |
| `BR-AUTH-03` | Session | Access JWT 15 phút (lưu RAM); Refresh Token 8 giờ (`HttpOnly; Secure; SameSite=Strict` cookie), xoay vòng mỗi lần refresh; Reuse Detection thu hồi toàn bộ `family_id`. | Dùng `java.time.Clock` (UTC). | Confirmed |
| `BR-FX-01` | FX Product | Chỉ cho phép cặp tiền (`currency_pair`) đang `ACTIVE`, chiều `BUY` hoặc `SELL` theo `base_currency`. | `base_currency != quote_currency`; ISO 4217 (3 chữ hoa). | Confirmed |
| `BR-FX-02` | Calculation | `quoteAmount = baseAmount * dealRate` (yết giá trực tiếp `BASE/QUOTE`). Ví dụ chuẩn Doc 1 (Trang 49): Mua `1,000,000 USD` @ `25,000 VND/USD` = `25,000,000,000 VND`. | `BigDecimal` tuyệt đối; `baseAmount > 0`, `dealRate > 0`; làm tròn theo scale tiền tệ (VND/JPY: 0, USD/EUR: 2), mặc định `HALF_UP` `[OQ-07 mặc định]`. | Default — Confirm `OQ-07` |
| `BR-FX-03` | Dates | `trade_date` theo ngày nghiệp vụ `Asia/Ho_Chi_Minh`; `value_date` mặc định theo `spot_lag_days` (VD: `T+2`) và phải là ngày làm việc của cả 2 đồng tiền (không rơi vào Thứ 7/CN hoặc `holiday_calendars`). | `value_date >= trade_date`; từ chối `422` nếu rơi ngày nghỉ. | Default — Confirm `OQ-07` |
| `BR-FX-04` | Price Control | Khi cặp tiền có `market_reference_rate`, kiểm tra độ lệch tỷ giá không vượt `max_tolerance_bps` (mặc định ±200 bps). | Vượt ngưỡng -> từ chối `422 BUSINESS_RULE_VIOLATION`. | Default — Confirm `OQ-07` |
| `BR-FX-05` | Cashflow | Mọi giao dịch `BOOKED` sinh đúng 2 `contractual_cashflows` đối nghịch (`BUY` -> `RECEIVE base` & `PAY quote`; `SELL` -> ngược lại) tại `value_date`. | Tổng = 2 dòng; số tiền > 0; bất biến trừ khi `CANCELLED`. | Confirmed |
| `BR-SOD-01` | Maker-Checker | **Mặc định mọi giao dịch phải qua 4 mắt duyệt:** `approved_by` / `rejected_by` bắt buộc khác `created_by`, vai trò `FO_SUPERVISOR`, thuộc cùng `DESK`. | Cưỡng chế kép tại Application Service + DB Constraint. | Confirmed |
| `BR-STP-01` | Configurable STP | Giao dịch chỉ được đi thẳng (`DRAFT -> BOOKED`, `approval_mode = STP_AUTO`, `approved_by = NULL`) khi Book có `stp_enabled = true` (mặc định `false`) **và** quy đổi giá trị giao dịch `<= stp_max_amount_vnd` (nếu có trần) **và** không có cảnh báo vượt biên độ giá. | Bắt buộc ghi rõ `approval_mode = STP_AUTO` và sự kiện `DEAL_AUTO_BOOKED_STP` vào `trade_events` & `audit_events`. | Confirmed |
| `BR-LIM-01` | Limit Hook | Ở MVP, `fxdeal/` luôn gọi qua cổng `PreTradeLimitPort` trước khi hoàn tất `submit`. Adapter mặc định `NoOpPreTradeLimitAdapter` trả kết quả tường minh `SKIPPED_MVP` (ghi vào `fx_deals.limit_check_status` và `audit_events`). | **Cấm giả mạo trạng thái `PASSED`.** Khi bật Limit Engine ở Wave 2B, bắt buộc áp dụng Fail-Closed (`BR-LIM-02`) & khóa `FOR UPDATE`. | Confirmed (Deferred Wave 2B) |
| `BR-IDOR-01` | Scope Isolation | `FO_TRADER` và `FO_SUPERVISOR` chỉ được đọc/thao tác giao dịch có `desk_id` thuộc danh sách Desk của chính mình. | Lọc tại truy vấn Repository + `ScopeAccessGuard`; truy cập chéo Desk trả `403`/`404` + ghi audit `DENIED`. | Confirmed |
| `BR-AUD-01` | Auditability | Mọi thay đổi trạng thái bảo mật/nghiệp vụ ghi vào `audit_events` (append-only, kèm `traceId`, không có bí mật hay PII chưa che). | Role DB ứng dụng chỉ `INSERT` và `SELECT`. | Confirmed |

---

## 6. Yêu cầu Phi chức năng (NFRs) & Ràng buộc Dự án

| Nhóm NFR | Yêu cầu Kiến trúc & Ràng buộc | Chỉ tiêu đề xuất cho MVP | Phương thức Kiểm chứng |
|---|---|---|---|
| **Security & Compliance** | **ISO/IEC 27001** + quy định an toàn ngân hàng (**không áp dụng `PCI-DSS`**); Deny-by-default RBAC, Anti-IDOR cùng `DESK`, Maker-Checker kép, TLS 1.2+, cấm lưu token trong `localStorage`, masking `Confidential`, cấm log `Restricted` | Áp dụng 100% từ Phase 1 | Security review, `@WebMvcTest` negative tests (401/403), SAST/SCA, log scan |
| **Data Integrity** | ACID trên PostgreSQL 16; `BigDecimal` / `NUMERIC`; `Idempotency-Key` chống tạo trùng; `@Version` chống sửa/duyệt đồng thời | 0 giao dịch trùng khi retry; 0 sai số làm tròn | Independent calculation tests, Idempotency & Optimistic lock tests |
| **Error Handling** | 100% lỗi `4xx`/`5xx` trả RFC 7807 (`application/problem+json`) kèm `traceId`; không lộ stack trace hay SQL | 100% tuân thủ chuẩn `api-and-db-standards.md` | Controller slice tests |
| **Observability & Audit** | Log JSON có cấu trúc; W3C `traceparent`; Micrometer RED/USE (cấm tag high-cardinality: `userId`, `dealId`, `traceId`, `email`); `audit_events` append-only | 100% giao dịch truy vết được từ FE -> BE -> Audit qua `traceId` | Log scan, Prometheus scrape check, Audit query test |
| **Performance** | Phân trang bắt buộc (default 20, max 100); index FK và bộ lọc Desk/Status/Date | Đề xuất benchmark MVP P95 `< 300ms` (read), `< 500ms` (write) (`[Cần làm rõ OQ-08]` khi có BIA) | Load test cơ bản Phase 4 |
| **Local Limits** | Tuân thủ `.agents/local-env.md`: Maven `-Xmx2g`, không chạy song song full suite BE+FE, xin phép trước khi bật Docker/Testcontainers | Chạy narrow test trước full build | Kiểm tra lệnh trong phiên Dev/QA |

---

## 7. Tiêu chí Nghiệm thu Cốt lõi (Acceptance Criteria — Given / When / Then)

### 7.1. Xác thực & Phiên (Phương án A)
- **AC-AUTH-01 (Happy Path — Đăng nhập):** *Given* `trader01` hoạt động với role `FO_TRADER` tại `DESK_FX_HCM`. *When* gửi `POST /api/v1/auth/login` đúng mật khẩu. *Then* trả `200 OK` gồm Access JWT (15m), đặt `Set-Cookie` chứa Refresh Token (`HttpOnly; Secure; SameSite=Strict`), lưu `user_sessions (ACTIVE)` và ghi `audit_events (LOGIN_SUCCESS)`.
- **AC-AUTH-02 (Negative — Lockout):** *Given* `trader01` nhập sai mật khẩu 5 lần liên tiếp trong 15 phút. *When* đăng nhập lần 6. *Then* trả `423 Locked` (RFC 7807), không cấp token, ghi `audit_events (LOGIN_LOCKED)`.
- **AC-AUTH-03 (Security — Reuse Detection):** *Given* Refresh Token `R1` đã quay vòng thành `R2`. *When* client gửi lại `R1` tới `/auth/refresh`. *Then* trả `401` (`AUTH_TOKEN_REUSE_DETECTED`), thu hồi toàn bộ chuỗi `family_id` (gồm cả `R2`), ghi audit cảnh báo bảo mật.

### 7.2. Giao dịch FX Spot, 4 Mắt, STP & Anti-IDOR
- **AC-FX-01 (Happy Path — Default 4-Eyes Maker-Checker):**
  - *Given* `BOOK_FX_HCM_01` có `stp_enabled = false` (mặc định), cặp `USD/VND` `ACTIVE`, `value_date` là ngày làm việc.
  - *When* `trader01` (`DESK_FX_HCM`) gọi `POST /api/v1/fx-deals` (`Idempotency-Key: k1`, `BUY 1,000,000.00 USD @ 25000.000000`) -> `DRAFT`, rồi gọi `/submit` (`Idempotency-Key: k2`).
  - *Then* hệ thống tính `quoteAmount = "25000000000"`, gọi `PreTradeLimitPort` ghi nhận `limitCheckStatus = SKIPPED_MVP`, chuyển trạng thái `PENDING_APPROVAL` (`approvalMode = MAKER_CHECKER`).
  - *When* `supervisor_hcm` (khác `trader01`, cùng `DESK_FX_HCM`) gọi `/approve`.
  - *Then* chuyển `BOOKED`, sinh 2 `contractual_cashflows` (`RECEIVE 1,000,000.00 USD` & `PAY 25,000,000,000 VND`), ghi `outbox_events (FxDealBooked)` & `audit_events (DEAL_APPROVED)`.
- **AC-FX-02 (Configurable STP — Đi thẳng khi được setup):**
  - *Given* `BOOK_FX_HCM_STP` được cấu hình `stp_enabled = true` và `stp_max_amount_vnd = 5000000000` (5 tỷ VND).
  - *When* `trader01` tạo & gọi `/submit` cho giao dịch trị giá 2 tỷ VND (trong biên độ tỷ giá).
  - *Then* hệ thống tự động chuyển thẳng `DRAFT -> BOOKED` với `approvalMode = STP_AUTO`, `approvedBy = null`, sinh 2 `contractual_cashflows`, ghi `outbox_events (FxDealBooked)` và `audit_events (DEAL_AUTO_BOOKED_STP)`.
  - *When* `trader01` gọi `/submit` cho giao dịch trị giá 6 tỷ VND (vượt trần STP).
  - *Then* giao dịch **không đi thẳng**, chuyển sang `PENDING_APPROVAL` yêu cầu 4 mắt duyệt như mặc định.
- **AC-FX-03 (Idempotency):**
  - *Given* `POST /api/v1/fx-deals` với `Idempotency-Key: k1` đã tạo `D1`.
  - *When* gửi lại `k1` với cùng payload -> trả nguyên response `201` của `D1` (không tạo dòng mới).
  - *When* gửi lại `k1` với payload khác -> trả `409 Conflict` (`IDEMPOTENCY_CONFLICT`).
- **AC-FX-04 (Maker-Checker Violation & Anti-IDOR cùng Desk):**
  - *Given* `D1` do `trader01` tạo tại `DESK_FX_HCM` đang ở `PENDING_APPROVAL`.
  - *When* `trader01` cố gọi `/approve` -> trả `403` (`MAKER_CHECKER_VIOLATION`) + audit `DENIED`.
  - *When* `trader02` (cùng `DESK_FX_HCM`) gọi `GET /api/v1/fx-deals/D1` -> **được phép xem** (`200 OK`, đúng quy tắc Anti-IDOR trong cùng Desk).
  - *When* `trader_hn` hoặc `supervisor_hn` (thuộc `DESK_FX_HN`, khác Desk) gọi `GET /api/v1/fx-deals/D1` hoặc `/approve` -> trả `403`/`404` + audit `DENIED`.
- **AC-FX-05 (Validation & Boundary):**
  - *Given* `baseAmount <= 0`, `valueDate` rơi vào Thứ 7/ngày lễ, hoặc tỷ giá lệch quá `max_tolerance_bps`.
  - *When* gọi `POST /api/v1/fx-deals`.
  - *Then* trả `400`/`422` RFC 7807 liệt kê rõ từng trường lỗi và `traceId`.

---

## 8. Bảng Quyết định Đã Chốt, Giả định & Các Điểm Tinh chỉnh Còn lại

### 8.1. Các Quyết định Đã Chốt (`CONFIRMED`)

| ID | Chủ đề | Quyết định Chính thức | Ghi chú Thực thi |
|---|---|---|---|
| `OQ-01` | Phạm vi sản phẩm MVP | **Làm FX Spot trước, mở rộng sản phẩm khác về sau** | Giữ bảng `fx_deal_legs` + `contractual_cashflows` sẵn sàng mở rộng MM/FX Forward/Swap |
| `OQ-02` | Maker-Checker & STP | **Mọi giao dịch cần 4 mắt duyệt mặc định; có cơ chế đi thẳng (STP) nếu được setup** | Đồng bộ `maker_checker_required: true` vào `project-profile.yaml` ở Phase 0; thêm cờ `stp_enabled` + `stp_max_amount_vnd` trên `books` (mặc định `false`) |
| `OQ-03` | Khung Tuân thủ | **Gỡ `PCI-DSS`**; giữ `ISO/IEC 27001` & quy định ngân hàng | Gỡ `PCI-DSS` khỏi `project-profile.yaml` ở Phase 0 |
| `OQ-04` | Cơ chế Xác thực MVP | **Phương án A (Built-in Auth):** RS256 Access JWT (RAM) + Rotating Refresh (`HttpOnly` Cookie) + DB Session, tách qua `CurrentUserProvider` | Không cần Docker/Keycloak ở máy local; dễ chuyển OIDC/SSO ở Production |
| `OQ-06` | Hạn mức (Pre-Trade Limit) | **Dựng khung kiến trúc sẵn sàng (`PreTradeLimitPort`), tạm thời chưa làm engine hạn mức trong MVP** | Dùng `NoOpPreTradeLimitAdapter` trả `SKIPPED_MVP` tường minh; triển khai thật ở **Wave 2B** |
| `OQ-09` | Phạm vi Anti-IDOR | **Cô lập dữ liệu trong cùng `DESK`** | Mọi truy vấn/thao tác `FO_TRADER` & `FO_SUPERVISOR` lọc theo `desk_id IN currentUser.deskIds()` |

### 8.2. Các Giả định Kiến trúc Áp dụng cho MVP (`[Giả định kiến trúc]`)

| ID | Giả định kiến trúc | Điều kiện đảo ngược |
|---|---|---|
| `ASM-01` | **Modular Monolith** (Java 17 / Spring Boot 3.x + PostgreSQL 16 + React 18) theo vertical packages `backend/AGENTS.md` và `frontend/AGENTS.md`. | Chỉ tách microservice khi Wave 3–5 có NFR phân vùng mạng hoặc scale riêng. |
| `ASM-02` | **Không cần Redis hay Kafka/RabbitMQ ở MVP:** Session, Idempotency và Outbox nằm chung PostgreSQL 16 để đảm bảo ACID cục bộ. | Gắn Kafka/RabbitMQ đọc từ `outbox_events` ở Wave 3 (Settlement/GL). |
| `ASM-03` | **Triển khai On-prem / Local-First ở MVP:** Bỏ qua AWS Hybrid Cloud (dời về Wave 7 đúng theo Doc 2). | Kích hoạt lại khi có phân loại dữ liệu và phê duyệt Cloud. |
| `ASM-04` | **Đơn pháp nhân (Single Legal Entity) cho MVP**, nhưng giữ sẵn cột `legal_entity_code` trên bảng `desks` để mở rộng đa pháp nhân không vỡ schema. | Bật lọc `legal_entity_code` khi mở rộng đa pháp nhân. |

### 8.3. Các Tham số Nghiệp vụ & Vận hành Nhỏ (Áp dụng Giá trị Mặc định — Có thể Điều chỉnh nhanh trước Phase 2–3)

| ID | Mức độ | Tham số còn mở | Giá trị Mặc định Đề xuất cho MVP (nếu không phản đối) |
|---|---|---|---|
| `OQ-05` | `LOW` | Mô hình In-house vs Vendor | **In-house Modular Monolith** trên kho mã nguồn hiện tại; chưa tích hợp hệ thống ngoài thật ở MVP. |
| `OQ-07` | `MEDIUM` | Quy ước FX Spot chi tiết (cặp tiền, làm tròn, `value_date`, biên độ giá, quyền hủy sau `BOOKED`) | Cặp tiền mẫu: `USD/VND`, `EUR/VND`, `EUR/USD`, `JPY/VND`; làm tròn `HALF_UP` (VND/JPY: 0 số lẻ, USD/EUR: 2 số lẻ); `spot_lag_days = 2` (`T+2`, kiểm tra ngày lễ); `max_tolerance_bps = 200`; `FO_SUPERVISOR` cùng Desk được `CANCEL` giao dịch `BOOKED` kèm lý do bắt buộc. |
| `OQ-08` | `LOW` | Mục tiêu NFR định lượng & TTL | `idempotency_records` TTL = `24 giờ`; `audit_events` lưu dài hạn (không xóa); benchmark mục tiêu MVP P95 `< 300ms` (read) / `< 500ms` (write). |
| `OQ-10` | `LOW` | Nguồn tỷ giá tham chiếu (`market_reference_rate`) ở MVP | Lưu trên bảng `currency_pairs` (seed dữ liệu synthetic cho DEV và cho phép `SYSTEM_ADMIN` / `MO_RISK` cập nhật có audit). |
