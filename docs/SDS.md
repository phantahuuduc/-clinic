# SDS – Hệ thống đặt lịch phòng khám tư nhân

Hệ thống là một ứng dụng web React, một máy chủ Spring Boot và một CSDL MySQL. Tài liệu này hiện thực các yêu cầu và quy tắc (mã QT) trong SRS cùng tên.

## 1. Kiến trúc

Máy chủ theo kiến trúc lục giác (ports & adapters). Mũi tên là chiều phụ thuộc khi biên dịch; mọi thứ hướng vào trong.

```mermaid
flowchart LR
  subgraph vao[Bộ chuyển vào]
    REST[REST controller]
    JOB[Tác vụ nền]
  end
  subgraph loi[Lõi, Java thuần]
    IN([Cổng vào]) --> UC[Ca sử dụng] --> DM[Miền nghiệp vụ]
    UC --> OUT([Cổng ra])
  end
  subgraph ra[Bộ chuyển ra]
    DB[(MySQL qua JDBC)]
    MAIL[SMTP]
    PDF[OpenPDF]
    FILE[Kho tệp]
  end
  WEB[React] --> REST --> IN
  JOB --> IN
  DB -. hiện thực .-> OUT
  MAIL -. hiện thực .-> OUT
  PDF -. hiện thực .-> OUT
  FILE -. hiện thực .-> OUT
```

### Quyết định công nghệ

Lý do chi tiết của từng lựa chọn nằm trong [docs/adr](adr).

| Lớp | Lựa chọn | Lý do |
| --- | --- | --- |
| Giao diện | React + TypeScript + Vite, TanStack Query, three.js | Một mã nguồn cho bốn vai trò, tải riêng phần 3D |
| Máy chủ | Java 21, Spring Boot 3, Spring Security, JdbcClient, Flyway | Giao dịch và phân quyền chắc, dễ kiểm thử |
| CSDL | MySQL 8 InnoDB | Khóa dòng, ràng buộc, miễn phí |
| PDF | OpenPDF, nhúng phông có dấu tiếng Việt | In đơn A5, biên lai |
| Thời gian thực | Trang quầy và phòng khám hỏi lại mỗi 5 giây | Đủ cho một phòng khám, không cần WebSocket |
| Tác vụ nền | Spring Scheduler trong cùng ứng dụng | Chỉ một máy chủ, không cần hàng đợi ngoài |

Mã chia theo bối cảnh nghiệp vụ: identity, patient, catalog, schedule, booking, reception, clinical, billing, admin. Bối cảnh này gọi bối cảnh khác qua ca sử dụng hoặc cổng, không đọc thẳng bảng của nhau, trừ báo cáo.

## 2. Cơ sở dữ liệu

```mermaid
erDiagram
  users ||--o{ patients : "sở hữu"
  users ||--o| doctors : ""
  doctors ||--o{ shifts : ""
  rooms ||--o{ shifts : ""
  shifts ||--o{ time_slots : ""
  appointments |o--o{ time_slots : "giữ"
  patients ||--o{ appointments : ""
  services ||--o{ appointments : ""
  appointments ||--o| queue_tickets : ""
  appointments ||--o| encounters : ""
  encounters ||--o{ service_orders : ""
  encounters ||--o{ prescriptions : ""
  prescriptions ||--|{ prescription_items : ""
  appointments ||--o| invoices : ""
  invoices ||--|{ invoice_lines : ""
  invoices ||--o{ payments : ""
  invoices ||--o{ approval_requests : ""
  cashier_shifts ||--o{ payments : ""
```

**Quy ước.** Khóa chính `id` là chuỗi 13 ký tự do ứng dụng sinh (thời gian + phần ngẫu nhiên, xem [ADR-0004](adr/0004-dinh-danh.md)), dùng chung cho CSDL và API. Tiền là BIGINT đơn vị đồng. Thời điểm lưu UTC, ngày làm việc lưu DATE theo giờ Việt Nam. Bảng nghiệp vụ có `created_at`, `updated_at`, `version`.

### 2.1. Tài khoản và hồ sơ

| Bảng | Cột chính | Ràng buộc |
| --- | --- | --- |
| users | email, phone, password_hash, full_name, role, status, failed_count, locked_until, token_epoch | UNIQUE email; UNIQUE phone; role thuộc 4 mã |
| refresh_tokens | user_id, token_hash, family_id, expires_at, revoked_at | UNIQUE token_hash; dùng lại token cũ thì thu hồi cả family |
| one_time_codes | user_id hoặc email, purpose, code_hash, attempts, expires_at, used_at | Tối đa 5 lần thử |
| patients | owner_user_id NULL, code, relation, full_name, search_name, dob, gender, phone, identity_no (mã hóa), address, guardian_name, allergy_status, chronic_notes, hidden_at | allergy_status: UNKNOWN, NONE, HAS. owner NULL là hồ sơ tạo tại quầy |
| patient_allergies | patient_id, ingredient_id NULL, label, reaction, recorded_by | UNIQUE (patient_id, label) |
| consents | patient_id, policy_version, action, child_asked, actor_id, ip, at | Chỉ thêm |

### 2.2. Danh mục và ca trực

| Bảng | Cột chính | Ràng buộc |
| --- | --- | --- |
| specialties | name, slug, hidden | UNIQUE name |
| rooms | code (P1…P4), name, kind, hidden | UNIQUE code |
| services | specialty_id, name, kind, price, duration_min, bookable, hidden | kind: EXAM, PACKAGE, ADDON |
| package_items | package_id, service_id | PK kép |
| doctors | user_id, specialty_id, title, license_no, bio, experience_from, photo_key | UNIQUE user_id; UNIQUE license_no |
| doctor_services | doctor_id, service_id, price_override NULL | PK kép |
| ingredients, medicines | tên hoạt chất; tên thuốc, hàm lượng, đơn vị, đường dùng | Bảng nối medicine_ingredients |
| shifts | doctor_id, room_id, work_date, start_at, end_at, slot_min, status, walkin_limit, series_id | status: DRAFT, PUBLISHED, RESOLVING, CANCELLED; slot_min thuộc 15, 20, 30 |
| time_slots | shift_id, doctor_id, start_at, end_at, status, appointment_id NULL | UNIQUE (doctor_id, start_at); status: OPEN, HELD, BLOCKED; HELD khi và chỉ khi appointment_id khác NULL |

### 2.3. Lịch hẹn và hàng đợi

| Bảng | Cột chính | Ràng buộc |
| --- | --- | --- |
| appointments | id, code, qr_token, patient_id, doctor_id, service_id, shift_id, start_at, end_at, status, source, price, reason, confirm_deadline, reschedule_count, overbook, cancel_by, cancel_reason, checked_in_at | UNIQUE code; source: ONLINE, HOTLINE, WALK_IN; index (status, confirm_deadline), (patient_id, start_at) |
| appointment_logs | appointment_id, from_status, to_status, action, actor_id, note, at | Chỉ thêm |
| idempotency_keys | user_id, key, request_hash, response, expires_at | UNIQUE (user_id, key); giữ 24 giờ |
| ticket_counters | room_id, work_date, last_no | PK (room_id, work_date) |
| queue_tickets | appointment_id, room_id, work_date, number, status, priority_reason, order_at, call_count, called_at | UNIQUE appointment_id; UNIQUE (room_id, work_date, number); status: WAITING, CALLED, IN_ROOM, WAITING_RESULT, SKIPPED, DONE |
| email_outbox | dedupe_key, type, to_email, payload, send_after, attempts, status | UNIQUE dedupe_key |
| call_list | appointment_id, reason, result, handled_by | Danh sách cần gọi nhắc |

### 2.4. Khám, đơn thuốc

| Bảng | Cột chính | Ràng buộc |
| --- | --- | --- |
| encounters | appointment_id, vitals (JSON), symptoms, examination, diagnosis, icd10 NULL, advice, status, completed_at | UNIQUE appointment_id; status: DRAFT, COMPLETED |
| encounter_addenda | encounter_id, content, reason, doctor_id, at | Chỉ thêm |
| service_orders | encounter_id, service_id, price_snapshot, in_package, status | status: ORDERED, DONE, RESULT_LATER, NOT_DONE |
| attachments | encounter_id, order_id NULL, storage_key, original_name, mime, size, sha256 | Tối đa 10MB; PDF, JPG, PNG |
| prescriptions | encounter_id, code, status, replaces_id, weight_kg, companion_name, long_term, note, issued_at | status: DRAFT, ISSUED, REPLACED |
| prescription_items | prescription_id, medicine_id NULL, name, ingredient, strength, unit, route, morning, noon, afternoon, evening, days, quantity, instruction, allergy_override_reason | days từ 1 đến 90; quantity > 0 |
| follow_ups | encounter_id, suggested_date, note, status, appointment_id NULL | status: SUGGESTED, BOOKED, EXPIRED |

### 2.5. Thu phí, đánh giá, vận hành

| Bảng | Cột chính | Ràng buộc |
| --- | --- | --- |
| invoices | appointment_id, code, status, subtotal, discount, total, paid, refunded, issued_at | UNIQUE appointment_id; status: DRAFT, ISSUED, PARTIAL, PAID, VOID; total = subtotal − discount |
| invoice_lines | invoice_id, service_order_id NULL, name, unit_price, qty, amount | Sửa được khi DRAFT |
| payments | invoice_id, cashier_shift_id, kind, method, amount, bank_ref NULL, reason, approved_by, at | kind: PAY, REFUND; method: CASH, TRANSFER; UNIQUE bank_ref |
| cashier_shifts | user_id, opened_at, opening_cash, closed_at, expected_cash, counted_cash, diff_reason, handover_note | Mỗi người một ca đang mở |
| receipts | invoice_id, number, print_count | UNIQUE number, dạng 2026-000123 |
| reviews | appointment_id, stars, comment, hidden_reason | UNIQUE appointment_id; stars từ 1 đến 5 |
| settings, holidays | khóa, giá trị JSON; ngày, tên | UNIQUE khóa; UNIQUE ngày |
| audit_logs | actor_id, action, entity, entity_id, before, after, ip, at | Tài khoản CSDL của ứng dụng không có quyền UPDATE, DELETE |

## 3. Thiết kế các luồng khó

### 3.1. Đặt lịch không trùng

Khung giờ là nơi duy nhất giữ quyền sở hữu. Một dòng `time_slots` chỉ chứa được một `appointment_id`, nên trùng lịch không thể xảy ra ở mức dữ liệu. Tất cả bước dưới đây nằm trong một giao dịch:

1. Kiểm tra `Idempotency-Key`; đã có thì trả lại kết quả cũ.
2. Khóa dòng `patients` (`FOR UPDATE`) rồi kiểm tra QT-04: số lịch sắp tới, chồng giờ.
3. Tính các khung cần giữ, thêm `appointments`.
4. Chiếm khung bằng một câu lệnh:

```sql
UPDATE time_slots
   SET status = 'HELD', appointment_id = :id
 WHERE id IN (:slotIds) AND status = 'OPEN';
```

1. Số dòng bị đổi khác số khung cần giữ: hoàn tác, trả 409 `SLOT_TAKEN`.
2. Ghi `appointment_logs` và `email_outbox`.

Khung luôn được xếp theo `id` trước khi cập nhật để tránh khóa chéo. Gặp lỗi khóa chéo thì thử lại tối đa 3 lần. Cách so sánh rồi ghi này là dạng khóa lạc quan Master Plan yêu cầu.

### 3.2. Đổi và hủy lịch

- **Đổi:** khóa lịch hẹn, kiểm tra hạn và số lần, chiếm khung mới như 3.1, **sau đó** mới trả khung cũ. Lỗi ở bất kỳ bước nào thì hoàn tác toàn bộ. Khung cũ và mới giao nhau (dời 15 phút) thì chỉ chiếm phần chênh.
- **Hủy:** khóa lịch, đổi trạng thái có điều kiện, trả khung. Khung thuộc ca đang xử lý hoặc đã qua giờ chuyển BLOCKED, không mở lại.
- **Mọi lần đổi trạng thái** đi qua một lớp `AppointmentStateMachine`, cập nhật kèm điều kiện trạng thái cũ. Hai người thao tác cùng lúc thì người sau nhận 409 kèm trạng thái hiện tại.

### 3.3. Tạo ca trực

Hai ca khác độ dài khung có thể giao nhau mà không trùng giờ bắt đầu, nên chỉ một ràng buộc UNIQUE là chưa đủ. Khi công bố: khóa dòng `doctors` rồi `rooms`, kiểm tra khoảng `start_at < :end AND end_at > :start` cho cả bác sĩ và phòng, sau đó sinh khung.

### 3.4. Số thứ tự và thứ tự gọi

- Cấp số: tăng `ticket_counters.last_no` trong giao dịch tiếp đón. Số không dùng lại trong ngày.
- `order_at` = giờ bắt đầu khung nếu đến đúng hẹn hoặc khách vãng lai lấy được khung trống; = giờ tiếp đón nếu trễ quá 15 phút; khách chèn thêm đứng sau mọi người đang chờ.
- Gọi tiếp theo: `WAITING`, xếp theo có ưu tiên trước, rồi `order_at`, rồi `number`.
- Khách quay lại sau xét nghiệm hoặc sau khi bị bỏ qua: `order_at` = `order_at` của người kế tiếp cộng 1 giây.
- Hai màn hình cùng bấm gọi: `UPDATE … WHERE status = 'WAITING'`, chỉ một bên thành công.

### 3.5. Hoàn tất khám

Một giao dịch làm đủ: kiểm tra chẩn đoán; không còn chỉ định ở ORDERED; kiểm tra dị ứng lần cuối ở máy chủ; khóa `encounters`; phát hành đơn; tạo `follow_ups`; chốt phiếu thu; đóng phiếu hàng đợi; đổi lịch hẹn sang Hoàn tất; ghi hộp thư chờ gửi.

### 3.6. Thu phí

- Thu tiền: khóa dòng `invoices`, từ chối nếu `paid + amount > total`, thêm `payments`, tính lại `paid` và trạng thái. Tiền thừa của khách chỉ để hiện số thối lại, không lưu thành doanh thu.
- VietQR: máy chủ tạo nội dung gồm số tiền còn lại và mã phiếu. Không tự chuyển “Đã thu” khi chưa có mã giao dịch.
- Tiền mặt dự kiến cuối ca = tiền đầu ca + thu tiền mặt − hoàn tiền mặt.

### 3.7. Tác vụ nền

| Tác vụ | Chu kỳ | Việc làm | Chống chạy lặp |
| --- | --- | --- | --- |
| Gửi email | 30 giây | Lấy thư đến hạn, gửi, thử lại sau 1, 5, 15 phút | `FOR UPDATE SKIP LOCKED` |
| Hủy lịch quá hạn xác nhận | 1 phút | `confirm_deadline < now` | Đổi trạng thái có điều kiện |
| Nhắc 24 giờ | 10 phút | Lịch đã xác nhận, bắt đầu trong 24 giờ tới, đặt trước đó hơn 24 giờ | `dedupe_key` = loại + lịch + giờ hẹn |
| Đánh dấu vắng | 10 phút | Ca đã hết 30 phút, lịch còn Đã xác nhận | Đổi trạng thái có điều kiện |
| Nhắc tái khám, hết hiệu lực | 8:00 hằng ngày | QT-20 | `dedupe_key` |

Tác vụ quét theo điều kiện, không theo thời điểm chạy, nên máy chủ ngủ rồi dậy vẫn xử lý bù.

## 4. API

Tiền tố `/api/v1`, dữ liệu JSON. Bảng dưới là các đường dẫn chính; danh sách đầy đủ kèm kiểu dữ liệu ở `web/src/api/schema.ts`, sinh từ controller. Ngoài nhóm công khai, mọi đường dẫn cần token. Danh sách phân trang bằng `page`, `size` (tối đa 100).

### 4.1. Công khai và tài khoản

| Phương thức | Đường dẫn | Việc làm | Mã lỗi chính |
| --- | --- | --- | --- |
| POST | /auth/register, /auth/verify | Đăng ký, xác minh OTP | 409, 422 |
| POST | /auth/login, /auth/refresh, /auth/logout | Phiên đăng nhập | 401, 423 |
| POST | /auth/password/forgot, /auth/password/reset | Khôi phục mật khẩu | luôn 202; 422 |
| PUT | /account/password | Đổi mật khẩu | 422 |
| GET | /clinic, /specialties, /services | Thông tin và bảng giá |  |
| GET | /doctors?q&specialty&service&priceMin&priceMax&date | Tìm bác sĩ |  |
| GET | /doctors/{id}, /doctors/{id}/reviews, /board | Trang bác sĩ, đánh giá, màn hình gọi số |  |
| GET | /availability?service&doctor&from&to | Giờ bắt đầu còn đủ khung; không lộ ai đã đặt | 422 |

### 4.2. Bệnh nhân

| Phương thức | Đường dẫn | Việc làm | Mã lỗi chính |
| --- | --- | --- | --- |
| GET, POST | /me/patients | Xem, thêm hồ sơ | 422 |
| PUT, DELETE | /me/patients/{id} | Sửa, ẩn hồ sơ | 404, 409 còn lịch sắp tới |
| GET | /me/patients/{id}/timeline | Lịch sử khám | 404 |
| POST | /me/appointments | Đặt lịch, cần Idempotency-Key | 409 SLOT_TAKEN, OVERLAP, LIMIT; 422 |
| GET | /me/appointments, /me/appointments/{id} | Danh sách, thẻ hẹn kèm vị trí hàng đợi | 404 |
| POST | /me/appointments/{id}/reschedule, /cancel | Đổi, hủy | 409, 422 TOO_LATE |
| GET | /me/prescriptions/{id}/pdf | Tải đơn | 404 |
| GET, PUT | /me/appointments/{id}/review | Xem, viết, sửa đánh giá | 409 REVIEW_CLOSED |
| GET | /me/encounters/{id}, /me/files/{id}/link, /me/appointments/{id}/invoice | Kết quả, tệp, chi phí | 404 |
| GET | /me/follow-ups | Đề nghị tái khám |  |
| POST | /me/link-codes | Mã nhận hồ sơ tạo tại quầy |  |

### 4.3. Lễ tân – Thu ngân

| Phương thức | Đường dẫn | Việc làm | Mã lỗi chính |
| --- | --- | --- | --- |
| GET | /desk/lookup?qr hoặc q | Tìm lịch để tiếp đón | 404 |
| POST | /desk/appointments | Đặt hộ qua hotline | 409 |
| POST | /desk/appointments/{id}/confirm, /reject, /reschedule, /cancel | Xử lý lịch | 409 |
| POST | /desk/appointments/{id}/check-in | Tiếp đón, cấp số | 409, 422 WRONG_DAY, TOO_EARLY |
| POST | /desk/walk-ins | Khách vãng lai | 409 SHIFT_FULL |
| GET | /desk/queue | Hàng đợi mọi phòng |  |
| POST | /desk/tickets/{id}/priority, /return, /transfer, /leave, /result-ready | Ưu tiên, quay lại hàng, chuyển bác sĩ, khách bỏ về | 422 |
| POST | /staff/shifts/{id}/delay | Báo trễ theo phút |  |
| GET, POST | /desk/calls | Danh sách cần gọi |  |
| POST | /desk/cash-shifts, /desk/cash-shifts/current/close | Mở, đóng ca | 409, 422 |
| GET | /desk/invoices?status&from&to&q | Phiếu thu |  |
| POST | /desk/invoices/{id}/payments | Thu tiền, cần Idempotency-Key | 409 NO_CASH_SHIFT, DUPLICATE_REF, OVERPAID |
| POST | /desk/invoices/{id}/requests | Xin hoàn, giảm | 409 |
| POST | /desk/requests/{id}/execute | Chi tiền hoàn đã duyệt | 409 NOT_APPROVED, NOT_ENOUGH_CASH |
| POST | /desk/invoices/{id}/receipt | Biên lai PDF, đếm số lần in |  |

### 4.4. Bác sĩ

| Phương thức | Đường dẫn | Việc làm | Mã lỗi chính |
| --- | --- | --- | --- |
| GET | /doctor/queue | Hàng đợi của tôi |  |
| GET | /doctor/unfinished | Lượt khám từ hôm trước chưa hoàn tất (QT-28) |  |
| GET | /me/appointments/{id}/openings, /desk/appointments/{id}/openings?from&to | Giờ trống để đổi lịch này, kèm giá sẽ áp dụng (QT-27b) | 404 |
| POST | /doctor/queue/call-next, /doctor/tickets/{id}/recall, /skip | Gọi khách | 409 |
| POST | /doctor/tickets/{id}/start | Khách đã vào phòng | 409 HAS_OPEN_EXAM |
| GET, PUT | /doctor/encounters/{id} | Đọc, lưu nháp kèm version | 409 STALE |
| POST, PUT | /doctor/encounters/{id}/orders | Chỉ định phát sinh | 409 |
| POST | /doctor/encounters/{id}/files | Tải tệp | 413, 415 |
| PUT | /doctor/encounters/{id}/prescription | Đơn nháp | 422 ALLERGY |
| POST | /doctor/encounters/{id}/complete | Hoàn tất | 422 |
| POST | /doctor/encounters/{id}/addenda, /doctor/prescriptions/{id}/replace | Bổ sung, thay đơn | 422 |
| POST | /staff/shifts | Đăng ký ca, ở dạng nháp chờ duyệt | 409 |

### 4.5. Chủ phòng khám

| Phương thức | Đường dẫn | Việc làm | Mã lỗi chính |
| --- | --- | --- | --- |
| GET, POST, PUT | /admin/staff, /admin/services, /admin/rooms, /admin/medicines | Danh mục, nhân sự | 409 |
| POST | /staff/shifts/preview, /staff/shifts, /staff/shifts/{id}/publish | Xếp ca | 409 khoảng trùng |
| POST | /staff/shifts/{id}/cancel | Chuyển Đang xử lý, trả lịch bị ảnh hưởng |  |
| POST | /staff/shifts/{id}/close | Đóng ca | 409 còn lịch |
| POST | /admin/requests/{id}/decide | Duyệt hoàn, giảm | 409 |
| GET | /admin/reports/visits, /admin/reports/revenue, /desk/cash-shifts | Báo cáo |  |
| GET, PUT | /admin/reviews, /admin/reviews/{id}/hidden | Ẩn, hiện nội dung đánh giá |  |
| POST | /admin/records/{patientId}/break-glass | Mở bệnh án khẩn cấp | 422 thiếu lý do |
| GET, PUT | /admin/settings, /admin/holidays | Cấu hình | 422 |
| GET | /admin/audit-logs | Nhật ký |  |

### 4.6. Dạng lỗi thống nhất

```json
{
  "code": "SLOT_TAKEN",
  "message": "Khung 09:30 vừa có người đặt. Chọn giờ khác.",
  "fields": {},
  "data": { "nearest": ["09:45", "10:00"] },
  "traceId": "8f2c…"
}
```

Giao diện dựa vào `code` để xử lý, dựa vào `message` để hiển thị.

## 5. Bảo mật

| Chủ đề | Thiết kế |
| --- | --- |
| Phiên | Access token 15 phút, giữ trong bộ nhớ trang. Refresh token 7 ngày trong cookie HttpOnly, Secure, SameSite=Strict, xoay mỗi lần dùng |
| Thu hồi tức thì | Khóa tài khoản hoặc đổi mật khẩu tăng `users.token_epoch`; token mang epoch cũ bị từ chối |
| Quyền | Lớp 1: vai trò theo đường dẫn. Lớp 2: chủ sở hữu ngay trong câu truy vấn, ví dụ `WHERE p.owner_user_id = :me`. Không thấy thì trả 404 |
| Bác sĩ xem bệnh án | Chỉ khi có lịch hẹn với bệnh nhân đó trong ngày, hoặc là người đã khám |
| Số định danh | Mã hóa AES-GCM, khóa trong biến môi trường; hiển thị 4 số cuối |
| Tệp | Kiểm tra chữ ký tệp, không tin phần mở rộng; đổi tên ngẫu nhiên; liên kết ký 5 phút |
| Giới hạn tần suất | Đăng nhập 10 lần/phút/IP; OTP 3 lần/giờ/email; đặt lịch 10 lần/giờ/tài khoản |
| Nhật ký | Không ghi mật khẩu, OTP, số định danh, chẩn đoán |
| Trình duyệt | CORS chỉ cho tên miền web; CSP; chống nhúng khung; thoát ký tự mọi nội dung người dùng nhập |

## 6. Thiết kế giao diện

### 6.1. Màn hình

| Vai trò | Màn hình | Yêu cầu |
| --- | --- | --- |
| Chung | Đăng nhập, tạo tài khoản | TK-01…03 |
| Bệnh nhân | Trang chủ, Bác sĩ, Đặt lịch 3 bước, Lịch hẹn và thẻ QR, Hồ sơ gia đình, Kết quả và đơn thuốc | DM-03, LH-01…07, HS-01…03, DG-01 |
| Lễ tân | Tiếp đón (tìm, hàng đợi, chờ xác nhận), Đặt hộ, Thu phí và ca thu ngân | TD-01…06, TP-01…05 |
| Bác sĩ | Phòng khám (hàng đợi, phiếu khám, đơn thuốc), Ca trực | KB-01…07, CT-02 |
| Chủ phòng khám | Báo cáo, Ca trực, Dịch vụ và quy định, Nhật ký | QT-A1…A4, CT-01…04, DM-01…02 |

### 6.2. Quy chuẩn

| Yếu tố | Giá trị |
| --- | --- |
| Màu chính | Men gạch bông: xanh trời #0A6FB5, xanh ngọc #1FAE93, vàng nắng #FFC53D trên nền trắng |
| Họa tiết | Viên gạch bông ghép từ viên thuốc, chữ thập, lá và chấm nắng. Trang chủ dùng nhiều, trang trong chỉ ở đầu trang, khu nhân viên chỉ ở ảnh đại diện |
| Màu cảnh báo | Đỏ #A92A22, chỉ dùng cho lỗi, hủy và dị ứng |
| Chuyên khoa | Phân biệt bằng số phòng, tên khoa, viên gạch vẽ riêng cho từng khoa và ảnh phòng |
| Phông chữ | Tiêu đề Josefin Sans, nội dung Mona Sans; đủ dấu tiếng Việt |
| Bố cục | Nền sáng, khối trắng viền mảnh; bo góc 8px cho nút, 12px cho khối; điều hướng trên cùng, trên điện thoại chuyển xuống đáy |
| Hình ảnh | Ảnh bốn phòng khám kết xuất từ cùng mô hình 3D với trang chủ. Bác sĩ hiện viên gạch mang chữ viết tắt của tên cho đến khi có ảnh chụp thật |
| Trạng thái | Nhãn có chữ và màu nền riêng. Không chỉ dựa vào màu |
| Chuyển động | Máy quay di chuyển theo thao tác cuộn ở trang chủ, gạch sàn lát dần khi mở trang, viên gạch xoay khi chạm. Tắt khi thiết bị giảm chuyển động |
| Chủ đề | Luôn sáng, không đổi theo thiết bị |

### 6.3. Mô hình 3D phòng khám

- Mô hình đúng tỷ lệ gồm sảnh, quầy tiếp đón và thu phí, khu chờ, bốn phòng khám. Dựng bằng Blender, ánh sáng tính sẵn thành ảnh, hiển thị bằng three.js.
- Trang chủ có năm điểm dừng: sảnh, quầy tiếp đón, khu chờ, phòng khám, quầy thu phí. Đoạn chữ đang đọc luôn nói về đúng khu vực máy quay đang đứng.
- Chuyển động tính theo đồng hồ, không theo số khung hình. Ba khung hình liền chậm hơn 90 ms thì bỏ hiệu ứng lát gạch và vẽ nét thấp khi di chuyển; dừng lại thì vẽ nét đủ.
- Màn hình cạnh mỗi cửa phòng hiện số đang khám và số kế tiếp lấy từ hàng đợi. Không hiện họ tên người bệnh.
- Quầy tiếp đón dùng ảnh nhìn từ trên xuống của từng phòng làm đầu cột hàng đợi, không tải mô hình 3D.
- Mô hình tải sau nội dung chữ và ngừng vẽ khi ra khỏi màn hình; tỷ lệ điểm ảnh tối đa 1,75. Không có WebGL thì mỗi điểm dừng hiện ảnh tĩnh của đúng khu vực đó.

### 6.4. Trạng thái bắt buộc mỗi màn hình

Đang tải, trống, lỗi có cách khắc phục, mất mạng, hết phiên. Nút gửi khóa trong lúc chờ. Lỗi 409 khi đặt lịch đưa người dùng về bước chọn giờ và giữ nguyên thông tin đã nhập.

## 7. Triển khai và kiểm thử

### 7.1. Môi trường

- Docker Compose gồm `web` (Nginx phục vụ giao diện, chuyển tiếp `/api`), `app` (Spring Boot), `db` (MySQL có ổ lưu riêng).
- Web và API chung tên miền để cookie SameSite=Strict hoạt động và không cần CORS.
- Biến môi trường: xem `deploy/.env.example`. Không đưa tệp `.env` vào Git.
- Flyway tạo bảng. `DEMO=true` tạo dữ liệu mẫu qua đúng ca sử dụng thật và bật đồng hồ mô phỏng; không dùng ở bản chính.
- Tác vụ nền chạy trên đúng một máy chủ. Nếu nền tảng tự tắt khi rảnh thì đặt lệnh gọi `/actuator/health` mỗi 10 phút.
- Sao lưu `mysqldump` hằng ngày ra kho ngoài máy chủ, thử phục hồi trước buổi bảo vệ.

### 7.2. Kiểm thử

| Loại | Công cụ | Trọng tâm |
| --- | --- | --- |
| Đơn vị | JUnit 5, Vitest | Máy trạng thái (mọi cặp chuyển), hạn hủy, tính khung, tính tiền, thứ tự gọi |
| Tích hợp | MySQL thật (dịch vụ CI hoặc Testcontainers) | Chiếm khung đồng thời, đổi lịch hoàn tác, tạo ca trùng, hoàn tất khám |
| API | `PermissionMatrixIT`, `ContractTest` | Ma trận quyền: mỗi vai trò gọi mọi đường dẫn; truy cập chéo dữ liệu |
| Tải | `tools/load` (Node) | 100 luồng một khung; 50 người dùng trong 10 phút |
| Giao diện | Playwright | Luồng khép kín bốn vai trò ở 1440px; không cuộn ngang ở 360px |
| Thủ công | Safari iOS, Chrome Android | Thẻ QR, đơn thuốc, giảm chuyển động |

### 7.3. Giá trị biên phải thử

- Hủy đúng 120 phút (được) và 119 phút (không được) trước giờ khám.
- Dịch vụ 60 phút khi còn 2 khung 20 phút liền nhau (không hiện giờ).
- Trễ đúng 15 phút (giữ thứ tự) và 16 phút (xếp theo giờ đến).
- Trẻ 71 và 72 tháng tuổi.
- Lịch lúc 07:30 đặt từ 23:59 hôm trước; lịch qua giao thừa.
- Thu tiền bằng đúng số còn lại, hơn 1 đồng, và 0 đồng.

## 8. Bổ sung sau kiểm kê

### 8.1. Bảng và cột thêm

| Bảng | Cột | Dùng cho |
| --- | --- | --- |
| approval_requests | invoice_id, kind (DISCOUNT, REFUND), amount, reason, status, requested_by, decided_by, decided_at, decision_note, executed_payment_id | QT-19c |
| record_access_grants | admin_id, patient_id, reason, expires_at | Mở khẩn cấp |
| shifts.delay_min, shifts.cancel_reason | số phút báo trễ, lý do hủy ca | TD-06, QT-08 |
| patients.consent_status | GRANTED, WITHDRAWN | QT-01b |

### 8.2. API thêm

| Phương thức | Đường dẫn | Việc làm |
| --- | --- | --- |
| GET | /board | Số đang gọi và số kế tiếp từng phòng, công khai |
| POST | /me/patients/{id}/consent | Rút hoặc cấp lại đồng ý |
| POST | /me/link-codes; /desk/patients/{id}/link | Nối hồ sơ tạo tại quầy |
| POST | /desk/tickets/{id}/transfer | Chuyển phòng |
| POST | /desk/requests/{id}/execute | Chi tiền hoàn đã duyệt |

### 8.3. Mã lỗi thêm

`PRICE_CHANGED`, `CONSENT_WITHDRAWN`, `SHIFT_RESOLVING`, `HAS_APPOINTMENTS`, `RATE_LIMITED`, `SESSION_EXPIRED`.

### 8.4. Trợ lý trò chuyện (TL-01…05)

```mermaid
flowchart LR
  A[Câu hỏi] --> B{Dấu hiệu nguy hiểm?}
  B -- có --> S[Hướng dẫn gọi 115]
  B -- không --> C[Che thông tin định danh]
  C --> D[Mô hình AI]
  D <-- gọi công cụ --> T[Ca sử dụng có sẵn, đúng quyền người hỏi]
  T --> K[Thẻ dựng ở máy chủ]
  D --> E{Giờ và giá có trong dữ liệu?}
  E -- có --> R[Trả lời kèm thẻ]
  E -- không --> Q[Bộ quy tắc]
  D -- hỏng, hết hạn mức --> Q
  Q --> R
```

- `domain/assistant` giữ quy tắc thuần: `Alarm`, `PrivateData`, `Grounding`, `Question`, `SpecialtyHint`. `application/assistant` điều phối. Cổng ra `ChatModel` không biết Gemini; `GeminiChatModel` ở `adapter-infra` hiện thực cổng đó. Đổi nhà cung cấp là thêm một lớp.
- Mọi công cụ chỉ đọc và gọi đúng ca sử dụng cũ với `Actor` của người hỏi. Câu hỏi cố lừa mô hình cũng không vượt được quyền.
- Mỗi công cụ trả hai phần: dữ liệu cho mô hình (không có tên người bệnh) và thẻ gửi thẳng tới màn hình (đầy đủ). Mô hình không sửa được thẻ.
- Khóa Gemini chỉ nằm trong biến môi trường của máy chủ, đi trong header `x-goog-api-key`, không vào nhật ký, không tới trình duyệt.
- Bị từ chối (401, 403, 404) thì nghỉ 10 phút, hết hạn mức (429) nghỉ 1 phút, rồi mới thử lại.

| Phương thức | Đường dẫn | Việc làm |
| --- | --- | --- |
| POST | /assistant/chat | Hỏi trợ lý; mở cho cả khách chưa đăng nhập |
| POST | /admin/assistant/check | Chủ phòng khám thử kết nối từng mô hình |
