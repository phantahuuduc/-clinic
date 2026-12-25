# Kế hoạch thực hiện

Mỗi dòng là một PR vào `main`. PR chỉ được gộp khi CI xanh. Mã trong ngoặc là yêu cầu ở SRS.

| # | Nhánh | Nội dung | Yêu cầu | Trạng thái |
| --- | --- | --- | --- | --- |
| 1 | chore/nen-mong | Tài liệu, khung hexagonal, CI | – | Xong |
| 2, 3 | feat/tai-khoan-ho-so | Đăng ký OTP, đăng nhập, khóa tạm, khôi phục, phân quyền; hồ sơ gia đình, dị ứng, đồng ý dữ liệu | TK-01…05, HS-01, 02, 04 | Xong |
| 4 | feat/danh-muc-ca-truc | Danh mục, nhân sự, cấu hình, ca trực, khung giờ | DM-01…03, CT-01…04, QT-A1, A2 | Xong |
| 5 | feat/dat-lich | Đặt, đổi, hủy, duyệt, email, tác vụ nền | LH-01…06 | Xong |
| 6 | feat/tiep-don | Tiếp đón, vãng lai, hàng đợi, gọi nhắc, chuyển phòng | LH-07, TD-01…08, KB-01 | Xong |
| 7 | feat/kham-benh | Phiếu khám, chỉ định, tệp, đơn thuốc PDF, tái khám | KB-02…07, HS-03 | Xong |
| 8 | feat/thu-phi | Phiếu thu, VietQR, ca thu ngân, giảm, hoàn, biên lai | TP-01…05 | Xong |
| 9 | feat/bao-cao-danh-gia | Đánh giá, báo cáo, mở bệnh án khẩn cấp | DG-01, QT-A3 | Xong |
| 10a | feat/hop-dong-api | Kiểu dữ liệu giao diện sinh từ controller, lớp gọi API, dữ liệu mẫu và đồng hồ mô phỏng | SDS 4 | Xong |
| 10 | feat/web-benh-nhan | Nền giao diện, trang chủ 3D, tài khoản, đặt lịch, thẻ hẹn, hồ sơ | giao diện bệnh nhân | Xong |
| 11 | feat/web-phong-kham | Quầy, thu phí, phòng khám, quản trị | giao diện nhân viên | Xong |
| 12 | chore/van-hanh | Docker, dữ liệu mẫu, kiểm thử đầu cuối, tải, sao lưu | mục 7 của SDS | Xong |
| 13 | chore/nang-thu-vien | Nâng Spring Boot 3.5.16 và thư viện máy chủ, khóa phiên bản three.js | – | Xong |
| 14 | fix/soat-nghiep-vu | Soát lại toàn hệ thống, sửa 10 lỗi (KIEM-KE mục 23 đến 32) | QT-08b, 27b, 28…31 | Xong |
| 15 | feat/tro-ly | Trợ lý trò chuyện: cổng AI, công cụ tra cứu, rào an toàn y tế, giao diện | TL-01…05 | Xong |
| 16 | feat/giao-dien-gach-bong | Giao diện gạch bông, luôn sáng; đổi tên thành Phòng khám tư nhân | SDS 6.2 | Xong |
| 17 | fix/trang-chu-nhe | Trang chủ 3D chạy theo đồng hồ, tự giảm nét trên máy không có card đồ họa | SDS 6.3 | Xong |

## Định nghĩa “xong”

1. Quy tắc QT liên quan có ca kiểm thử mang đúng mã QT trong tên.
2. Luồng ghi dữ liệu có kiểm thử với MySQL thật.
3. `docs/TRUY-VET.md` trỏ từ yêu cầu tới kiểm thử.
4. CI xanh: biên dịch, đơn vị, tích hợp, kiến trúc, giao diện.
