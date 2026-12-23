# Kịch Bản Chạy Tuần Tự & Test Chủ Động Cục Bộ (TFX — Phase 1 Auth + Batch 2 Frontend Fixes + Wave 2B Limit Engine)

> **Mục tiêu:** Cung cấp quy trình chạy lần lượt (tuân thủ `.agents/local-env.md`: giới hạn `-Xmx2g`, **không chạy song song** full test suite Backend và Frontend) qua **Maven Wrapper (`mvnw.cmd`)** đã tích hợp cho cả `backend` lẫn `frontend`, kèm bảng ca test chủ động trên trình duyệt.

---

## 1. Danh Mục Lệnh Maven Đã Tích Hợp (`pom.xml` + `backend/pom.xml` + `frontend/pom.xml`)

Chạy trực tiếp từ thư mục gốc repository (`d:\enterprise-ai-starter-kit`) bằng `.\mvnw.cmd` (Windows PowerShell/CMD) hoặc `./mvnw` (Git Bash/Linux/macOS). Wrapper tự cấu hình `JAVA_HOME` (JDK 17) và `MAVEN_OPTS=-Xmx2g`.

| Mục đích | Lệnh Maven | Chi tiết thực thi |
|---|---|---|
| **Chạy test tuần tự cả BE + FE (offline)** | `.\mvnw.cmd -B -o test` | Chạy `backend` (JUnit 5 + `@WebMvcTest`) trước, xong mới chạy `frontend` (`typecheck` -> `lint` -> `vitest run`) |
| **Build & đóng gói cả BE + FE (offline)** | `.\mvnw.cmd -B -o package` | Chạy test + đóng gói JAR Spring Boot & bundle Vite/Tailwind CSS (`frontend/dist`) |
| **Chỉ test Backend** | `.\mvnw.cmd -B -o -pl backend test` | Biên dịch Java 17 & chạy 138 unit/slice/boundary tests (1 Testcontainers IT tự skip khi không có Docker) |
| **Chỉ test 1 class Backend** | `.\mvnw.cmd -B -o -pl backend test "-Dtest=AuthControllerTest"` | Kiểm chứng hẹp nhanh |
| **Chỉ test Frontend** | `.\mvnw.cmd -B -o -pl frontend test` | Chạy tuần tự `npm run typecheck` -> `npm run lint` -> `npm run test` |
| **Chỉ build Frontend** | `.\mvnw.cmd -B -o -pl frontend package -DskipTests` | Chạy `tsc --noEmit && vite build` |
| **Cài lại gói npm qua Maven** | `.\mvnw.cmd -pl frontend validate -Pinstall` | Chạy `npm install --no-audit --no-fund` |
| **Sinh lại OpenAPI TypeScript client** | `.\mvnw.cmd -pl frontend validate -Popenapi` | Chạy `npm run generate:openapi` từ `docs/architecture/openapi/tfx-v1.yaml` |
| **Khởi chạy Backend (port 8080)** | `.\mvnw.cmd -pl backend spring-boot:run` | Kết nối Neon PostgreSQL theo `.env` |
| **Khởi chạy Frontend dev (port 5173)** | `.\mvnw.cmd -pl frontend validate -Pdev` | Chạy Vite dev server, tự proxy `/api` -> `localhost:8080` |

---

## 2. Kịch Bản Chạy Tuần Tự Tự Động (1 Lệnh Hoặc Từng Bước)

### Cách A — Dùng Script Chạy Lần Lượt Tối Giản (Khuyến nghị)
*(Lưu ý PowerShell luôn yêu cầu tiền tố `.\` khi chạy script trong thư mục hiện tại.)*
```powershell
# Từ thư mục gốc repo (khuyến nghị): chạy test BE + FE tuần tự rồi bật 2 server chờ test (nhấn Enter để dừng)
.\run-test.cmd

# Chỉ chạy test tự động BE + FE qua Maven (không bật server)
.\run-test.cmd -TestsOnly

# Bỏ qua test tự động, bật ngay Backend (8080) & Frontend (5173)
.\run-test.cmd -SkipTests

# Nếu đang đứng sẵn trong thư mục scripts/ trên PowerShell:
.\run-active-test.ps1 -SkipTests
```

### Cách B — Chạy Thủ Công Lần Lượt Từng Bước
1. **Bước 1 — Kiểm tra `.env` cục bộ (không in giá trị mật khẩu):**
   Đảm bảo file `.env` (gitignored) có đủ: `TFX_DB_URL`, `TFX_FLYWAY_URL`, `TFX_DB_USERNAME`, `TFX_DB_PASSWORD`, `TFX_DEV_SEED_ENABLED=true`, `TFX_DEV_SEED_PASSWORD`.
2. **Bước 2 — Chạy kiểm thử Backend qua Maven:**
   ```powershell
   .\mvnw.cmd -B -o -pl backend test
   ```
3. **Bước 3 — Chạy kiểm thử Frontend qua Maven (sau khi Bước 2 xong):**
   ```powershell
   .\mvnw.cmd -B -o -pl frontend test
   ```
4. **Bước 4 — Bật Backend trên Terminal 1:**
   ```powershell
   .\mvnw.cmd -pl backend spring-boot:run
   ```
   Chờ log hiển thị `Started TfxApplication` và kiểm tra http://localhost:8080/actuator/health/readiness trả `{"status":"UP"}`.
5. **Bước 5 — Bật Frontend trên Terminal 2:**
   ```powershell
   .\mvnw.cmd -pl frontend validate -Pdev
   ```
   Mở trình duyệt tại **http://localhost:5173** *(dùng đúng `localhost`, không dùng `127.0.0.1` để trình duyệt chấp nhận cookie `HttpOnly; Secure; SameSite=Strict`)*.

---

## 3. Bộ Ca Test Chủ Động Trên Trình Duyệt (Sequential Active Test Cases)

> **Tài khoản DEV synthetic (mật khẩu lấy từ khóa `TFX_DEV_SEED_PASSWORD` trong file `.env` cục bộ):**
> - **Front Office `FX_HCM`:** `trader_hcm01`, `trader_hcm02` (`FO_TRADER` — Edit FX), `supervisor_hcm01` (`FO_SUPERVISOR` — Approve/Cancel), `fx_viewer_hcm01` (`FX_VIEWER` — Read-only)
> - **Front Office `FX_HN`:** `trader_hn01` (`FO_TRADER` — Edit FX), `supervisor_hn01` (`FO_SUPERVISOR` — Approve/Cancel), `fx_viewer_hn01` (`FX_VIEWER` — Read-only)
> - **Middle Office (`MO_RISK`):** `risk_mo01` (`MO_RISK` + `REF_DATA_EDITOR` — Edit RefData), `risk_mo02` (`MO_RISK` — Read-only)
> - **Back Office (`BO_OPERATOR`):** `bo_ops01` (`BO_OPERATOR` — Edit RefData), `bo_ops02` (`BO_VIEWER` — Read-only)
> - **Finance (`FINANCE_VIEWER`):** `fin_viewer01` (`FINANCE_VIEWER` + `REF_DATA_EDITOR` — Edit RefData), `fin_viewer02` (`FINANCE_VIEWER` — Read-only)
> - **Audit (`AUDITOR` — `LOCKED_READ_ONLY`):** `auditor01`, `auditor02` (Read-only)
> - **System Admin (`SYSTEM_ADMIN` — `LOCKED_CORE_ADMIN`):** `admin01`, `admin02` (Full Core Admin + `BOOK_STP_UPDATE` + `REF_DATA_CREATE/UPDATE`)

| **TC-01** | Bảo vệ route khi chưa đăng nhập | Mở cửa sổ ẩn danh -> truy cập thẳng `http://localhost:5173/` | Tự chuyển về `/login`, không lộ màn hình `Active Sessions` hay thông tin user. |
| **TC-02** | Validation đầu vào & A11y form | Bấm **Sign in** khi để trống -> nhập `username = ab` -> bấm **Show / Hide** mật khẩu | Chặn gọi API khi lỗi client; hiển thị thông báo lỗi đỏ ngay dưới từng ô input; toggle mật khẩu đổi `password`/`text`. |
| **TC-03** | Sai mật khẩu (`401` RFC 7807) | Nhập `trader_hcm01` + mật khẩu sai -> bấm **Sign in** | Hiện `ErrorBanner` với `AUTH_INVALID_CREDENTIALS` + `Trace ID`; thông báo chung không tiết lộ user tồn tại hay không; HTTP `401 application/problem+json`. |
| **TC-04** | Đăng nhập thành công & Không lưu token ở `localStorage` | Nhập `trader_hcm01` + mật khẩu đúng trong `.env` -> bấm **Sign in** -> mở DevTools (`Application`) | Chuyển vào workspace, hiện tên `Nguyen Minh An (Synthetic)`, role `FO_TRADER`, desk `FX_HCM`. `Local Storage` và `Session Storage` **trống hoàn toàn**; `Cookies` có `tfx_rt` đánh dấu `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/v1/auth`. |
| **TC-05** | Gọi API bảo vệ `/api/v1/auth/me` | Bấm nút **Refresh Profile** -> kiểm tra tab `Network` | Request `GET /api/v1/auth/me` gửi header `Authorization: Bearer <jwt>` và `traceparent`, trả `200 OK` đầy đủ `roles`, `authorities`, `desks`. |
| **TC-06** | Silent Refresh & Xoay vòng Cookie khi F5 | Nhấn **F5** reload trình duyệt -> xem tab `Network` | Tự gọi `POST /api/v1/auth/refresh` (1 lần duy nhất dù bật React StrictMode), trả `200 OK` + `Set-Cookie` mới, vẫn ở trong workspace. |
| **TC-07** | Quản lý đa phiên & Thu hồi phiên từ xa | Mở thêm 1 cửa sổ ẩn danh khác đăng nhập `trader_hcm01` -> tại cửa sổ 1 bấm **Reload Sessions** -> bấm **Revoke** phiên không có nhãn `Current` -> quay lại cửa sổ 2 bấm **Refresh Profile** | Bảng hiển thị 2 phiên `ACTIVE`; sau khi **Revoke**, cửa sổ 2 gọi `/me` nhận `401` ngay lập tức và quay về `/login` với thông báo hết phiên. |
| **TC-08** | Đăng xuất toàn bộ thiết bị (`logout-all`) | Đăng nhập lại trên 2 cửa sổ -> bấm **Sign Out All Devices** trên 1 cửa sổ | Gọi `POST /api/v1/auth/logout-all` trả `204`, xóa cookie `tfx_rt`, chuyển về `/login` kèm thông báo; cửa sổ còn lại cũng mất hiệu lực ngay. |
| **TC-09** | Brute-force Lockout (5 lần sai -> `423`) | Dùng tài khoản riêng `trader_hn01` nhập sai mật khẩu **5 lần liên tiếp** -> thử lần 6 với **mật khẩu đúng** | Lần 1–4 trả `401 AUTH_INVALID_CREDENTIALS`; lần 5 và lần 6 đều trả `423 AUTH_ACCOUNT_LOCKED` kèm `Trace ID` (khóa tạm 15 phút). |
| **TC-10** | Phân tách vai trò & Audit / Log sạch | Đăng nhập bằng `auditor01` hoặc `admin01` -> kiểm tra màn hình hiển thị Desk scope và đối chiếu log console Backend | `auditor01`/`admin01` không gắn đơn desk; log ECS JSON chỉ ghi `userId`, `action`, `traceId` — **tuyệt đối không có mật khẩu, Access JWT hay giá trị cookie `tfx_rt`**. |
| **TC-11** | **FEAT-008/009: Auth-epoch guard & logoutAll fix** | Đăng nhập `admin01` -> đổi mật khẩu (`Change Password`) -> kiểm tra epoch bump & logout ép buộc | Sau khi đổi mật khẩu, `authEpoch` tăng; tab khác bị logout ép buộc với thông báo phiên hết hạn. |
| **TC-12** | **FEAT-010: Granular permission gating** | Đăng nhập `auditor01` -> truy cập `/users`, `/roles`, `/` -> kiểm tra chỉ có **Read-Only** | `auditor01` thấy **Read-Only (Auditor)** badge; không có nút **Create User**, **Lock/Unlock**, **Reset Password**; tab **Audit History** hiển thị; tab **Sessions** hiển thị read-only. |
| **TC-13** | **FEAT-011: Idempotency-Key persistence in FX Deal Drawer** | `trader_hcm01` tạo Draft -> **Submit Deal** -> chờ `PENDING_APPROVAL` -> `supervisor_hcm01` **Approve** -> kiểm tra 2 cashflows | Mỗi action (Submit, Approve, Reject, Cancel) dùng **cùng 1 Idempotency-Key UUIDv4** trong suốt phiên drawer; retry không tạo duplicate. |
| **TC-14** | **FEAT-012: useReferenceData reload loop fix** | `bo_ops01` vào `/reference-data` -> chuyển tab Currencies/Counterparties/Books/Holidays | Không thấy reload loop (6x); dữ liệu load 1 lần; pagination Counterparties hoạt động mượt. |
| **TC-15** | **FEAT-014: Copy branding** | Mở `/login` -> kiểm tra dòng **"Treasury FX Engine"** & banner phiên | Hiển thị đúng **"Treasury FX Engine"** branding; SessionPanel hiển thị **"Active Security Controls: Session rotation, Maker-Checker workflows, FX Spot blotter, and audit trail are active."** |
| **TC-16** | **Wave 2B: Limit Engine - Reserve on Submit** | `trader_hcm01` tạo Draft -> **Submit Deal** -> kiểm tra `limitCheckStatus = RESERVED` | Deal chuyển `PENDING_APPROVAL` với `limitCheckStatus=RESERVED`; `limit_utilizations` có record `RESERVED` với amount VND. |
| **TC-17** | **Wave 2B: Limit Engine - Consume on Approve** | `supervisor_hcm01` **Approve** deal `PENDING_APPROVAL` -> kiểm tra `limitCheckStatus = CONSUMED` | Deal chuyển `BOOKED` với `limitCheckStatus=CONSUMED`; `limit_utilizations` status `CONSUMED`, `reserved_amount_vnd=0`. |
| **TC-18** | **Wave 2B: Limit Engine - Release on Reject** | `supervisor_hcm01` **Reject** deal `PENDING_APPROVAL` -> kiểm tra `limitCheckStatus = RELEASED` | Deal chuyển `REJECTED` với `limitCheckStatus=RELEASED`; `limit_utilizations` status `RELEASED`. |
| **TC-19** | **Wave 2B: Limit Engine - Release on Cancel** | `trader_hcm01` **Cancel** Draft/BOOKED -> kiểm tra `limitCheckStatus = RELEASED` | Deal chuyển `CANCELLED` với `limitCheckStatus=RELEASED`; `limit_utilizations` status `RELEASED`. |
| **TC-20** | **Wave 2B: Limit Engine - Limit Exceeded** | `trader_hcm01` tạo deal vượt limit counterparty (VD: CPTY_CORP_VN1 10B VND) -> **Submit** | Trả `422 LIMIT_EXCEEDED` RFC 7807; `limit_breach_events` ghi `EXCEEDED`; deal không chuyển `PENDING_APPROVAL`. |
| **TC-21** | **Wave 2B: Limit Engine - Warning Threshold** | `trader_hcm01` tạo deal gần ngưỡng warning (80%) -> **Submit** | Deal vẫn chuyển `PENDING_APPROVAL` thành công; `limit_breach_events` ghi `WARNING`; `limitCheckStatus=RESERVED`. |
| **TC-22** | **Wave 2B: Limit Engine - Auto-Book STP** | Config book `STP_AUTO` + deal trong limit -> `trader_hcm01` **Submit** | Deal tự `BOOKED` (`STP_AUTO`); `limitCheckStatus=CONSUMED` (reserve + consume trong cùng txn); 2 cashflows. |
| **TC-23** | **Wave 2B: Limits Management UI (`/limits`)** | Đăng nhập `risk_mo01` (`LIMIT_READ`, `LIMIT_UPDATE`) -> mở `/limits` -> tạo/sửa limit có lý do -> kiểm tra tab `Utilizations` & `Breach Events`; sau đó đăng nhập `auditor01` (`LIMIT_READ` only) | `risk_mo01` tạo/cập nhật limit thành công (version tăng, số tiền dạng string decimal); `auditor01` chỉ xem read-only, không có nút `New Credit Limit` / `Edit`. |

---

## 4. Dừng Server & Ghi Chú Dọn Dẹp
- Nếu chạy bằng `.\scripts\run-active-test.ps1`: nhấn **Enter** trong cửa sổ PowerShell (script tự dừng sạch cả Backend `8080` và Frontend `5173`).
- Nếu chạy thủ công trên 2 terminal: nhấn `Ctrl+C` ở từng terminal.
- Sau khi test **TC-09** (`trader_hn01` bị khóa tạm 15 phút), tài khoản tự mở khóa sau 15 phút theo `BR-AUTH-02` khi đăng nhập đúng mật khẩu.

---

## 5. Environment & Runtime Configuration (`[CURRENT]`)
- **Database (Cloud Neon PostgreSQL):** Auto-imported from gitignored `.env` via `spring.config.import: optional:file:.env[.properties],optional:file:../.env[.properties]`. See [.env.example](../../.env.example).
  - `TFX_DB_URL` — PostgreSQL JDBC URL with `sslmode=require&channelBinding=require` (camelCase `channelBinding` required by pgjdbc).
  - `TFX_DB_USERNAME` / `TFX_DB_PASSWORD` — DB role & secret injected via `.env` locally or Secret Manager in CI/Production (never commit).
  - `TFX_FLYWAY_URL` / `TFX_FLYWAY_USERNAME` / `TFX_FLYWAY_PASSWORD` — Direct endpoint & owner role for Flyway migrations (`V1..V13`).
- **Backend Technical Guardrails (`backend/pom.xml`, `application.yml`):**
  - Spring Boot `3.4.5` on Java `17`, Maven Surefire configured with `-Xmx1g -javaagent:${net.bytebuddy:byte-buddy-agent:jar}` (JEP 451 compliant, prevents Windows sandbox dynamic-attach pipe hangs).
  - `spring.mvc.problemdetails.enabled: false` + `@Order(Ordered.HIGHEST_PRECEDENCE)` on `GlobalExceptionHandler` so all errors emit canonical RFC 7807 payloads with `errorCode` and `traceId`.
  - Native Spring Boot 3.4 structured ECS JSON logging (`logging.structured.format.console: ecs`) + `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/prometheus`.
- **Feature Flags:** `tfx.features.limit-check.enabled=true` (Wave 2B uses `DatabasePreTradeLimitAdapter` with pessimistic locking and independent breach audit writer; set to `false` to fall back to `NoOpPreTradeLimitAdapter` returning `SKIPPED_MVP`).
