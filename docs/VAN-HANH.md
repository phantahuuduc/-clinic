# Vận hành

## Triển khai bản chạy thật

1. Máy chủ Linux có Docker, 2 GB RAM trở lên, đồng hồ đồng bộ NTP.
2. `deploy/tao-bi-mat.sh`, rồi sửa `deploy/.env`: `WEB_URL`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `MAIL_MODE=smtp`, `SMTP_*`. Giữ `DEMO=false`.
3. **Cất một bản `FIELD_KEY` ngoài máy chủ.** Mất khóa là mất mọi số định danh đã lưu, bản sao lưu cũng không cứu được.
4. `docker compose -f deploy/compose.yml up -d --build --wait`.
5. Đặt một cổng HTTPS (Caddy, Nginx hoặc Cloudflare) phía trước cổng 8088. **Bắt buộc:** cookie phiên có cờ `Secure`, không có HTTPS thì không đăng nhập được, trừ `localhost`. Cổng đó phải chuyển địa chỉ thật của khách; nếu không, mọi người bị tính chung một giới hạn 10 lần đăng nhập mỗi phút. Khi có cổng phía trước, thêm `set_real_ip_from` và `real_ip_header` vào `web/nginx/default.conf`.
6. Đăng nhập bằng tài khoản chủ phòng khám, rồi: Quy định (thông tin, tài khoản ngân hàng, giờ mở cửa) → Danh mục → Nhân sự → Ca trực.
7. Xóa `ADMIN_PASSWORD` khỏi `.env` sau lần chạy đầu.

## Trợ lý trò chuyện

```bash
GEMINI_API_KEY='khóa của bạn' deploy/tao-bi-mat.sh          # hoặc sửa dòng GEMINI_API_KEY trong deploy/.env
docker compose -f deploy/compose.yml up -d
```

Kiểm tra: đăng nhập chủ phòng khám, mục Quy định, bấm **Thử kết nối AI**. Báo `ACCESS_TOKEN_TYPE_UNSUPPORTED` nghĩa là Google chưa nhận khóa đó: tạo khóa mới trong Google AI Studio rồi thay vào. Không có khóa hoặc khóa hỏng thì trợ lý vẫn chạy bằng bộ quy tắc.

Gói miễn phí có hạn mức mỗi ngày rất thấp, và Google được dùng dữ liệu gửi lên để cải thiện sản phẩm. Hệ thống đã che thông tin định danh, nhưng phòng khám thật nên dùng gói trả phí. **Không đưa khóa vào kho mã**, kho này công khai; CI chặn nếu thấy khóa.

## Nâng cấp

Sao lưu, `git pull`, rồi chạy lại lệnh ở bước 4. Flyway tự nâng bảng. Không có đường lùi tự động: muốn lùi thì phục hồi bản sao lưu cùng mã nguồn cũ.

## Sao lưu và phục hồi

```bash
15 2 * * * /opt/song-tu/deploy/sao-luu.sh /mnt/sao-luu    # crontab, giữ 14 ngày
deploy/phuc-hoi.sh /mnt/sao-luu/songtu-20270104-021500.sql.gz
```

Mỗi bản gồm cơ sở dữ liệu và tệp kết quả khám. CI thử sao lưu rồi phục hồi ở mỗi PR. Vẫn nên tự phục hồi thử ra một máy khác mỗi quý.

## Theo dõi

| Dấu hiệu | Xem ở đâu | Làm gì |
| --- | --- | --- |
| Người dùng báo lỗi kèm mã 8 ký tự | `docker compose logs app \| grep <mã>` | Mã trùng với dòng `Lỗi chưa xử lý` |
| Khách không nhận được thư | Mục “Cần gọi điện” ở quầy; bảng `email_outbox` cột `status` | Kiểm tra `SMTP_*`; thư hỏng tự thử lại rồi mới bỏ |
| Nghi lộ tài khoản | Nhật ký, việc “Phát hiện phiên bị dùng lại” | Khóa nhân viên ở mục Nhân sự, hoặc nhắc người dùng đổi mật khẩu |
| Mất mạng giữa buổi | – | Lễ tân ghi giấy: giờ đến, số thứ tự, số tiền. Có mạng lại thì nhập khách vãng lai và thu tiền trong ca đang mở |

## Kiểm thử tải

Đo trên máy 2 nhân, MySQL cùng máy, 50 người dùng trong 40 giây: 95% yêu cầu đọc dưới 170 ms, không lỗi. 100 yêu cầu đặt cùng một khung: đúng một người được, 99 người nhận `SLOT_TAKEN`. Số đo lấy từ máy phát triển với máy chủ HTTP thử nghiệm; đo lại trên máy thật bằng `tools/load/tai-deu.mjs` và `tools/load/tranh-chap.mjs`.
