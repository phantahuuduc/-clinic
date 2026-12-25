# Hướng dẫn cho người và tác tử viết mã

Đọc theo thứ tự: tệp này → [docs/SRS.md](docs/SRS.md) (nghiệp vụ, mã QT) → [docs/SDS.md](docs/SDS.md) (thiết kế) → [docs/KE-HOACH.md](docs/KE-HOACH.md). Mã trái với SRS thì sửa mã. SRS sai thì sửa SRS trong cùng PR và ghi lý do vào [docs/KIEM-KE.md](docs/KIEM-KE.md).

## Bản đồ kho mã

| Thư mục | Chứa gì | Được phụ thuộc vào |
| --- | --- | --- |
| `server/domain` | Quy tắc nghiệp vụ, hàm thuần | Chỉ JDK |
| `server/application` | Ca sử dụng, cổng vào `in`, cổng ra `out` | `domain` |
| `server/adapter-persistence` | Hiện thực cổng ra bằng JDBC, migration Flyway | `application` |
| `server/adapter-web` | REST controller, dạng lỗi, giới hạn tần suất | `application` |
| `server/adapter-infra` | PDF, thư, mã hóa, token, kho tệp | `application` |
| `server/bootstrap` | Ráp nối Spring, bảo mật, tác vụ nền, kiểm thử tích hợp | tất cả |
| `web` | React + TypeScript; `web/e2e` là kịch bản Playwright | API |
| `deploy`, `tools`, `design` | Docker, sao lưu; kiểm thử tải; nguồn mô hình 3D | – |

`ArchitectureTest` chặn phụ thuộc sai chiều. Đừng sửa kiểm thử đó để qua CI; hãy thêm cổng.

## Lệnh

```bash
cd server && mvn verify                   # cần Docker, hoặc đặt IT_DB_URL, IT_DB_USER, IT_DB_PASSWORD
cd web && npm ci && npm run check          # kiểu, lint, kiểm thử, build
DEMO=true deploy/tao-bi-mat.sh && docker compose -f deploy/compose.yml up -d --build --wait   # cả hệ thống ở cổng 8088
CONTRACT=write mvn -pl adapter-web -am test                       # sinh lại web/src/api/schema.ts sau khi đổi API
```

## Ba vai

**Máy chủ.** Quy tắc nằm ở `domain`, viết kiểm thử trước. Ca sử dụng mở giao dịch qua `UnitOfWork`, không biết Spring hay SQL. Đổi trạng thái luôn kèm điều kiện trạng thái cũ (`UPDATE … WHERE status = :from`) và kiểm tra số dòng bị đổi. Thời gian lấy từ `Clock` được truyền vào, không gọi `Instant.now()`.

**Giao diện.** Dựa vào `code` của lỗi để xử lý, hiện `message`. Mỗi màn hình có đủ: đang tải, trống, lỗi, mất mạng. Giao diện luôn sáng. Màu lấy từ men gạch bông: trắng, xanh trời, xanh ngọc, vàng nắng; đỏ dành cho lỗi, hủy, dị ứng. Hoa văn gạch lấy từ `web/src/ui/tiles.tsx` và `web/public/pattern`, khu nhân viên dùng rất ít. Không cuộn ngang ở 360px.

**Người soát.** Đi ngược từ mã QT tới kiểm thử. Hỏi ba câu: người khác vai gọi API này thì sao, hai người bấm cùng lúc thì sao, hỏng giữa chừng thì dữ liệu còn đúng không.

## Quy trình

1. Nhánh từ `main`: `feat/…`, `fix/…`, `chore/…`. Một PR một chủ đề.
2. Tiêu đề commit theo Conventional Commits, nội dung tiếng Việt.
3. Mở PR theo mẫu, chờ CI xanh, gộp kiểu squash, xóa nhánh.
4. Migration đã vào `main` thì không sửa; thêm tệp `V…` mới.

## Không làm

- Không đưa bí mật, dữ liệu người bệnh thật vào kho mã hay nhật ký.
- Không ghi mật khẩu, OTP, số định danh, chẩn đoán vào log.
- Không trả 403 khi dữ liệu thuộc người khác; trả 404.
- Không xóa cứng bệnh án, đơn thuốc, phiếu thu.
- Không chép mã từ dự án khác. Thư viện phải có giấy phép cho phép dùng.
