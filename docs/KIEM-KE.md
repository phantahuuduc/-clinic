# Kiểm kê nghiệp vụ trước khi viết mã

Đọc lại SRS và SDS theo từng vai trò, đi hết một lượt khám và mọi nhánh lỗi. Mỗi dòng dưới đây là một chỗ thiếu hoặc sai đã tìm thấy và cách xử lý. Quy tắc mới được thêm vào mục 9 của SRS, bảng và API mới vào mục 8 của SDS.

## Lỗi thiết kế phải sửa

| # | Chỗ sai | Hậu quả | Sửa |
| --- | --- | --- | --- |
| 1 | `time_slots` có UNIQUE (doctor_id, start_at) nhưng ca đã hủy vẫn giữ khung cũ | Hủy ca rồi không xếp lại được ca khác cho cùng bác sĩ, cùng giờ | Đóng ca thì xóa khung của ca đó; lịch hẹn vẫn trỏ về ca để tra cứu (QT-25) |
| 2 | API có `/admin/approvals` nhưng không có bảng nào lưu yêu cầu giảm, hoàn | Không biết ai xin, ai duyệt, đã chi tiền chưa | Bảng `approval_requests`, trạng thái PENDING → APPROVED/REJECTED → EXECUTED (QT-19c) |
| 3 | Chủ phòng khám duyệt hoàn là ghi `payments` ngay | Tiền mặt rời quầy mà không thuộc ca thu ngân nào, đóng ca lệch | Duyệt chỉ cho phép; lễ tân chi tiền trong ca đang mở thì mới ghi sổ |
| 4 | Báo trễ (TD-06) không có chỗ lưu | Thẻ hẹn không hiện được, khách đến đúng giờ báo trễ lại bị xếp cuối | Cột `shifts.delay_min`; mốc tính trễ cộng thêm số phút này |
| 5 | Mở bệnh án khẩn cấp 30 phút không có bảng | Không kiểm soát được hạn | Bảng `record_access_grants` |
| 6 | `POST /admin/shifts/{id}/cancel` chỉ nói tới lịch chưa đến | Bác sĩ nghỉ giữa ca, khách **đã tiếp đón** bị kẹt vì không đổi lịch được nữa | Thêm chuyển phòng cho khách đang chờ, giữ giá và mốc thứ tự (QT-26) |

## Nhánh còn thiếu

| # | Tình huống | Quyết định |
| --- | --- | --- |
| 7 | Giá thay đổi giữa lúc khách xem và lúc bấm đặt | Gửi kèm giá đã thấy; lệch thì 409 `PRICE_CHANGED` và hỏi lại (QT-27) |
| 8 | Gói khám có dịch vụ bên trong nhưng không ai chỉ định | Vào phòng khám thì tự tạo chỉ định 0đ cho từng dịch vụ trong gói (QT-16b) |
| 9 | Khách bị bỏ qua hoặc ngồi chờ đến hết ngày | Tác vụ nền đóng phiếu: bỏ qua quá 30 phút sau ca, chờ quá nửa đêm; phiếu thu nháp hủy theo (QT-12b) |
| 10 | Phiếu thu 0đ (miễn phí, giảm 100%) | Chốt là thành Đã thu, không cần giao dịch 0đ (QT-17b) |
| 11 | Khách rời đi mà chưa trả đồng nào | “Nợ cũ” gồm cả phiếu Chờ thu của lượt trước, không chỉ Còn nợ |
| 12 | Nối hồ sơ vãng lai (QT-02) chưa có luồng | Bệnh nhân tạo mã 6 số sống 10 phút, lễ tân xem giấy tờ rồi nhập mã tại quầy |
| 13 | Rút lại đồng ý xử lý dữ liệu | Có nút rút; hồ sơ không đặt lịch mới được cho đến khi đồng ý lại, bệnh án cũ giữ nguyên (QT-01b) |
| 14 | Tài khoản chủ phòng khám đầu tiên | Tạo từ biến môi trường ở lần chạy đầu, chỉ khi chưa có chủ phòng khám nào |
| 15 | Nhân viên mới đặt mật khẩu | Thư mời sống 24 giờ, dùng một lần, tách với liên kết quên mật khẩu 15 phút |
| 16 | Hủy lịch đã đặt từ đề nghị tái khám | Đề nghị quay về “chưa đặt” nếu còn hạn |
| 17 | Thêm ngày nghỉ vào ngày đã có ca | Các ca đó chuyển Đang xử lý như QT-08 |
| 18 | Khóa bác sĩ còn lịch | Từ chối 409 kèm danh sách ca phải xử lý trước |
| 19 | Màn hình gọi số ở khu chờ | API công khai chỉ trả số thứ tự, không có tên người bệnh |
| 20 | Nhật ký “không sửa được” chỉ dựa vào quyền tài khoản CSDL | Trigger chặn UPDATE và DELETE trên bảng nhật ký, kể cả khi cấp nhầm quyền |
| 21 | Lịch chờ xác nhận thuộc ca đang xử lý | Không duyệt được, phải chuyển hoặc hủy |
| 22 | Bệnh nhân hủy lịch **chờ xác nhận** sát giờ | Luôn cho hủy; hạn 2 giờ chỉ áp dụng cho lịch đã xác nhận |

## Đợt soát thứ hai, 25/12/2026

Cách soát: gọi mọi API bằng năm loại người dùng (khách lạ, bệnh nhân, lễ tân, bác sĩ, chủ phòng khám); thử hơn 60 ca biên trên hệ thống đang chạy; mở 29 trang ở ba cỡ màn hình, nền sáng và tối, đo tương phản và tràn ngang bằng axe. Phân quyền không có chỗ hở. Các lỗi tìm thấy:

| # | Mức | Lỗi | Sửa |
| --- | --- | --- | --- |
| 23 | Nặng | Bác sĩ nghỉ đột xuất, lễ tân chuyển khách sang bác sĩ có giá khác thì luôn bị từ chối: màn hình gửi giá mới, máy chủ giữ giá cũ. Khách tự đổi giờ sau khi phòng khám tăng giá cũng vậy | Máy chủ trả giờ trống kèm đúng giá sẽ áp dụng cho lịch đang đổi (QT-27b) |
| 24 | Nặng | Phiếu khám bác sĩ chưa hoàn tất trong ngày thì hôm sau mất khỏi màn hình, không khóa được, quầy không thu được tiền | Mục “Chưa hoàn tất từ hôm trước”; không khóa được tài khoản bác sĩ còn phiếu dở (QT-28) |
| 25 | Nặng | Bác sĩ về giữa ca, khách đã quá giờ hẹn mà còn ngồi chờ không nằm trong danh sách phải xử lý; ca đóng, khách bị quên | Khách đã tiếp đón luôn nằm trong danh sách (QT-08b) |
| 26 | Nặng | Máy chủ nhận đơn có hai dòng cùng một thuốc, người bệnh có thể uống gấp đôi | Từ chối, và nhắc khi hai thuốc chung hoạt chất (QT-29) |
| 27 | Vừa | Ngừng nhận một dịch vụ thì khách đã đặt dịch vụ đó không đổi được giờ | Lịch cũ vẫn đổi được với chính bác sĩ đó (QT-30) |
| 28 | Vừa | Xếp được ca vào phòng đã ngừng dùng; bác sĩ không tồn tại gây lỗi 500 | Kiểm tra trước khi xếp; phòng còn ca thì chưa ngừng dùng được (QT-31) |
| 29 | Vừa | Hai lễ tân cùng gọi nhắc một khách, người bấm sau ghi đè, có thể hủy nhầm lịch | Kết quả đã ghi thì không sửa được, trừ “không nghe máy” (TD-05) |
| 30 | Vừa | Biểu mẫu chọn sẵn giới tính Nữ, bấm nhanh là hồ sơ sai | Không chọn sẵn, bắt buộc chọn |
| 31 | Nhẹ | Nền tối: chữ trắng trên nút xanh chỉ đạt 3,97:1 | Đổi sắc xanh nền tối, đạt trên 4,5:1 |
| 32 | Nhẹ | Điện thoại: bảng Lịch khám vỡ chữ, thanh mục không cuộn tới mục đang mở, bảng gọi số tràn ngang, không có lối vào trang Bác sĩ | Sửa bố cục và thêm mục |
