# Phòng khám tư nhân

Hệ thống đặt lịch và vận hành cho **một** phòng khám tư, không chi nhánh: đặt lịch, tiếp đón, hàng đợi, khám, kê đơn, thu phí, báo cáo.

![Trang chủ](docs/anh/trang-chu.webp)

| Tiếp đón | Phòng khám | Báo cáo |
| --- | --- | --- |
| ![Tiếp đón](docs/anh/tiep-don.webp) | ![Phòng khám](docs/anh/phong-kham.webp) | ![Báo cáo](docs/anh/bao-cao.webp) |

Trợ lý trò chuyện: kể triệu chứng, chọn giờ trống thật ngay trong khung chat.

![Trợ lý](docs/anh/tro-ly.webp)

## Chạy thử trong một phút

Cần Docker.

```bash
DEMO=true deploy/tao-bi-mat.sh
docker compose -f deploy/compose.yml up -d --build --wait
```

Mở http://localhost:8088. Bản thử có sẵn hai tuần hoạt động và một buổi sáng đang dở dang lúc 9:20, thư chỉ in ra nhật ký. Mật khẩu chung: `SongTu2026`.

| Vai trò | Tài khoản | Thử gì |
| --- | --- | --- |
| Bệnh nhân | `thuha@songtu.example` | Đặt lịch, thẻ QR, tái khám cho mẹ, kết quả khám |
| Lễ tân | `letan@songtu.example` | Tiếp đón, khách vãng lai, thu phí |
| Bác sĩ | `bs.chau@songtu.example`, `bs.an@…`, `bs.tung@…`, `bs.diep@…` | Gọi khách, khám, kê đơn |
| Chủ phòng khám | `chu@songtu.example` | Báo cáo, duyệt giảm giá, ca trực, nhật ký |

Nút **Hỏi trợ lý** ở góc phải dùng được ngay. Muốn trợ lý trả lời bằng Gemini thì thêm khóa, xem [docs/VAN-HANH.md](docs/VAN-HANH.md#trợ-lý-trò-chuyện).

Màn hình gọi số cho khu chờ: http://localhost:8088/goi-so

## Kiến trúc

Lục giác (cổng và bộ chuyển). Quy tắc nghiệp vụ không biết Spring, SQL hay HTTP; `ArchitectureTest` chặn phụ thuộc sai chiều.

```
web (React) ──HTTP──> adapter-web ──> application ──> domain
                                          │ cổng ra
                       adapter-persistence (MySQL) · adapter-infra (PDF, thư, mã hóa, tệp, Gemini)
                       bootstrap ráp tất cả
```

- Máy chủ: Java 21, Spring Boot 3.5, MySQL 8, Flyway, JdbcClient.
- Giao diện: React 19, TypeScript, Vite, TanStack Query, three.js.
- Kiểu dữ liệu của giao diện sinh từ controller (`web/src/api/schema.ts`); lệch là CI đỏ.

## Phát triển

```bash
cd server && mvn verify                        # cần Docker, hoặc đặt IT_DB_URL, IT_DB_USER, IT_DB_PASSWORD
cd web && npm ci && npm run check              # kiểu, lint, kiểm thử, build
cd web && npm run dev                          # http://localhost:5173, gọi API ở cổng 8080
cd web && E2E_URL=http://localhost:8088 npx playwright test   # kịch bản đầu cuối, cần bản DEMO
node tools/load/tranh-chap.mjs                 # 100 người đặt cùng một khung
```

## Tài liệu

| Tệp | Nội dung |
| --- | --- |
| [docs/SRS.md](docs/SRS.md) | Nghiệp vụ, quy tắc mang mã QT |
| [docs/SDS.md](docs/SDS.md) | Thiết kế, bảng, API |
| [docs/KIEM-KE.md](docs/KIEM-KE.md) | Các lỗ hổng nghiệp vụ đã tìm thấy và cách xử lý |
| [docs/TRUY-VET.md](docs/TRUY-VET.md) | Yêu cầu nào có kiểm thử nào, sinh tự động |
| [docs/VAN-HANH.md](docs/VAN-HANH.md) | Triển khai, sao lưu, phục hồi, sự cố |
| [docs/KE-HOACH.md](docs/KE-HOACH.md) | Kế hoạch theo PR |
| [AGENTS.md](AGENTS.md) | Quy ước cho người và tác tử viết mã |

## Giới hạn đã biết

- Chuyển khoản do lễ tân đối chiếu rồi nhập mã giao dịch, chưa nối ngân hàng.
- Biên lai là chứng từ nội bộ, chưa phải hóa đơn điện tử. Đơn thuốc chưa liên thông Hệ thống đơn thuốc quốc gia. Phòng khám chạy thật phải làm hai việc này.
- Giới hạn tần suất và tác vụ nền giả định chỉ chạy một máy chủ ứng dụng.

Phông chữ [Mona Sans, Josefin Sans](web/src/fonts/OFL.txt) và Noto Sans dùng giấy phép SIL OFL 1.1.
