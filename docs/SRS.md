# SRS – Hệ thống đặt lịch phòng khám tư nhân

Hệ thống phục vụ **một** phòng khám tư, không có chi nhánh, với bốn vai trò: Bệnh nhân, Lễ tân – Thu ngân, Bác sĩ và Chủ phòng khám. Phạm vi bám theo Master Plan 2026 (2 thành viên, 6 tuần). Tài liệu thiết kế đi kèm là SDS cùng tên.

## 1. Phạm vi và quyết định nghiệp vụ

### 1.1. Trong phạm vi

- Tài khoản, hồ sơ bản thân và người thân, tiền sử dị ứng, lịch sử khám.
- Chuyên khoa, phòng, dịch vụ, gói khám, bác sĩ, ca trực, khung giờ.
- Đặt, đổi, hủy lịch; email xác nhận và nhắc hẹn; thẻ hẹn QR.
- Tiếp đón, khách vãng lai, đặt hộ qua hotline, hàng đợi theo phòng.
- Phiếu khám, tệp cận lâm sàng, đơn thuốc PDF, hẹn tái khám.
- Thu phí một lần cuối buổi, biên lai, ca thu ngân, đánh giá, báo cáo, nhật ký.

### 1.2. Ngoài phạm vi

| Hạng mục | Lý do và cách thay thế |
| --- | --- |
| Nhiều chi nhánh | Chỉ có một phòng khám. CSDL không có bảng chi nhánh, thông tin phòng khám nằm trong cấu hình. |
| Liên thông BHYT, khám qua video | Đã loại trừ trong Master Plan. |
| Cổng thanh toán tự động | Dùng VietQR tĩnh theo từng phiếu thu, thu ngân đối soát rồi nhập mã giao dịch. |
| Bán thuốc, kho thuốc | Phòng khám chỉ kê đơn. Danh mục thuốc dùng để gợi ý và cảnh báo dị ứng, không có tồn kho. |
| Hóa đơn điện tử VAT | Biên lai của hệ thống là chứng từ nội bộ và ghi rõ điều đó trên bản in. |
| Gửi đơn lên hệ thống đơn thuốc quốc gia | Cần mã liên thông thật của cơ sở. Hệ thống lưu đủ trường dữ liệu để kết nối sau. |
| AI chẩn đoán, khuyên thuốc | Rủi ro chuyên môn cao. Trợ lý trò chuyện (TL-01) chỉ gợi ý chuyên khoa để đặt lịch, không nói người hỏi mắc bệnh gì. |
| Tin nhắn SMS, Zalo | Chỉ gửi email. Khách không có email được đưa vào danh sách “cần gọi nhắc” của lễ tân. |

### 1.3. Các lỗ hổng đã được đóng

Bảng này liệt kê những điểm Master Plan còn để ngỏ và lỗi nghiệp vụ hay gặp khi khảo sát các đề tài đặt lịch khám khác.

| Lỗ hổng | Hậu quả nếu bỏ qua | Quyết định của dự án |
| --- | --- | --- |
| Trạng thái “Chờ xác nhận” không có hạn | Khung giờ bị giữ mãi, khách khác không đặt được | Có hạn xác nhận; quá hạn thì tự hủy và mở lại khung giờ (QT-05) |
| Kê đơn chỉ được sau khi ca đã hoàn tất, trong khi API lại vừa kê đơn vừa hoàn tất | Hai mô tả mâu thuẫn, ca đóng rồi vẫn sửa được | Kê đơn khi **đang khám**; hoàn tất sẽ khóa phiếu và đơn cùng lúc (QT-14) |
| API check-in, tra mã hẹn, thanh toán, tải tệp mở công khai | Lộ thông tin bệnh nhân, giả mạo thanh toán | Tất cả yêu cầu đăng nhập đúng vai trò; mã QR chỉ là token ngẫu nhiên (QT-09) |
| Sai mật khẩu 5 lần thì khóa đến khi admin mở | Kẻ xấu khóa được tài khoản bất kỳ | Khóa tạm 15 phút, tự mở (QT-22) |
| Mọi dịch vụ chiếm đúng một khung 30 phút | Gói khám 60 phút đè lên khách sau | Dịch vụ dài chiếm nhiều khung liên tiếp (QT-03) |
| Không có quy tắc khi bác sĩ nghỉ đột xuất | Lịch đã đặt bị bỏ rơi | Khóa ca ngay, bắt buộc xử lý hết danh sách bị ảnh hưởng (QT-08) |
| Khách vãng lai không có khung giờ, không giới hạn | Khách đặt trước chờ vô hạn | Ưu tiên lấp khung trống, sau đó có hạn mức chèn mỗi ca (QT-10) |
| Khách đến trễ, bị gọi mà vắng, bỏ về giữa chừng | Lịch treo ở “Đã tiếp đón” | Có quy tắc cho từng trường hợp (QT-11, QT-12) |
| Tính tiền không nêu thời điểm, sửa được sau khi thu | Doanh thu lệch, không truy được | Chốt giá lúc đặt, phiếu đã thu không sửa, chỉ hoàn tiền có duyệt (QT-16 đến QT-19) |
| Tự nối hồ sơ vãng lai theo số điện thoại | Người lạ dùng lại số cũ xem được bệnh án | Chỉ nối khi lễ tân đối chiếu giấy tờ tại quầy (QT-02) |
| Bệnh nhân dưới 18 tuổi, dữ liệu sức khỏe không có bước đồng ý | Vi phạm quy định dữ liệu cá nhân | Ghi nhận đồng ý theo phiên bản văn bản, người giám hộ quản lý hồ sơ trẻ (QT-01) |

## 2. Vai trò và phân quyền

Mỗi tài khoản có đúng một vai trò. Người vừa là chủ vừa là bác sĩ dùng hai tài khoản để nhật ký tách bạch.

| Vai trò | Mã | Ai tạo tài khoản | Thiết bị chính |
| --- | --- | --- | --- |
| Bệnh nhân | PATIENT | Tự đăng ký, xác minh email bằng OTP | Điện thoại 360–430px |
| Lễ tân – Thu ngân | RECEPTIONIST | Chủ phòng khám | Máy tính tại quầy |
| Bác sĩ | DOCTOR | Chủ phòng khám | Máy tính trong phòng khám |
| Chủ phòng khám | ADMIN | Tạo khi cài đặt hệ thống | Máy tính |
| Hệ thống | SYSTEM | Không đăng nhập | Tác vụ nền |

### Ma trận quyền

X = xem, T = tạo, S = sửa, H = hủy hoặc ẩn. “Của mình” nghĩa là dữ liệu thuộc tài khoản hoặc ca khám của chính người đó.

| Dữ liệu | Bệnh nhân | Lễ tân | Bác sĩ | Chủ phòng khám |
| --- | --- | --- | --- | --- |
| Hồ sơ hành chính bệnh nhân | X T S của mình | X T S | X | X |
| Dị ứng, bệnh nền | X T S của mình | X (cờ cảnh báo) | X T S | Không |
| Phiếu khám, chẩn đoán, tệp | X của mình | Không | X T S theo ca | Chỉ khi mở khẩn cấp có lý do |
| Đơn thuốc | X, tải PDF của mình | In | X T, thay thế | Chỉ khi mở khẩn cấp có lý do |
| Lịch hẹn | T, đổi, hủy của mình | X T, đổi, hủy | X lịch của mình | X |
| Hàng đợi | X vị trí của mình | X, điều phối | X, gọi khách | X |
| Phiếu thu, thanh toán | X của mình | X, thu | X chỉ định của mình | X, duyệt giảm và hoàn |
| Ca thu ngân | Không | Mở, đóng ca của mình | Không | X tất cả |
| Ca trực | X khung trống | X | Đăng ký, X | T S H, công bố |
| Dịch vụ, phòng, thuốc, giá | X phần công khai | X | X | T S H |
| Tài khoản, cấu hình | Tài khoản mình | Tài khoản mình | Tài khoản mình | T S khóa |
| Báo cáo, nhật ký | Không | Báo cáo ca của mình | Lượt khám của mình | X tất cả |

Chủ phòng khám không mặc nhiên xem được bệnh án. Quyền mở khẩn cấp kéo dài 30 phút, bắt buộc nhập lý do và luôn vào nhật ký.

## 3. Quy trình khép kín

### 3.1. Một lượt khám từ đầu đến cuối

1. Bệnh nhân chọn dịch vụ hoặc bác sĩ, chọn giờ, chọn người khám và xác nhận.
2. Hệ thống giữ khung giờ, chốt giá, gửi email kèm mã hẹn và QR, nhắc lại trước 24 giờ.
3. Lễ tân quét QR hoặc tra số điện thoại, đối chiếu người bệnh, cấp số thứ tự vào phòng. Phiếu thu nháp được tạo.
4. Bác sĩ gọi khách, xem dị ứng và lịch sử, ghi phiếu khám, chỉ định dịch vụ phát sinh nếu cần.
5. Bác sĩ kê đơn, đặt mốc tái khám rồi hoàn tất. Phiếu khám và đơn thuốc bị khóa, phiếu thu được chốt.
6. Lễ tân thu tiền một lần, in biên lai và đơn thuốc.
7. Bệnh nhân xem đơn trên điện thoại, gửi đánh giá. Hệ thống nhắc tái khám trước 3 ngày.
8. Cuối ca lễ tân kiểm tiền, đóng ca. Chủ phòng khám xem báo cáo.

### 3.2. Vòng đời lịch hẹn

```mermaid
stateDiagram-v2
  [*] --> PENDING: cần duyệt
  [*] --> CONFIRMED: tự xác nhận, đặt hộ
  [*] --> CHECKED_IN: khách vãng lai
  PENDING --> CONFIRMED: lễ tân duyệt
  PENDING --> CANCELLED: hủy, từ chối, quá hạn
  CONFIRMED --> CHECKED_IN: tiếp đón
  CONFIRMED --> CANCELLED: hủy
  CONFIRMED --> NO_SHOW: hết ca 30 phút
  CHECKED_IN --> IN_PROGRESS: vào phòng khám
  CHECKED_IN --> CANCELLED: khách bỏ về
  IN_PROGRESS --> COMPLETED: có chẩn đoán
```

| Từ | Đến | Ai làm | Điều kiện |
| --- | --- | --- | --- |
| (mới) | Chờ xác nhận | Bệnh nhân | Rơi vào diện cần duyệt ở QT-05 |
| (mới) | Đã xác nhận | Bệnh nhân, Lễ tân | Diện tự xác nhận, hoặc lễ tân đặt hộ |
| (mới) | Đã tiếp đón | Lễ tân | Khách vãng lai |
| Chờ xác nhận | Đã xác nhận | Lễ tân | Còn hạn xác nhận |
| Chờ xác nhận | Đã hủy | Bệnh nhân, Lễ tân, Hệ thống | Hủy, từ chối có lý do, hoặc quá hạn |
| Đã xác nhận | Đã hủy | Bệnh nhân, Lễ tân | Bệnh nhân: trước hạn hủy. Lễ tân: mọi lúc trước tiếp đón, có lý do |
| Đã xác nhận | Đã tiếp đón | Lễ tân | Đúng ngày hẹn, từ 60 phút trước giờ hẹn đến hết ca trực |
| Đã xác nhận | Vắng mặt | Hệ thống | 30 phút sau khi ca trực kết thúc |
| Đã tiếp đón | Đang khám | Bác sĩ | Bác sĩ không có ca nào khác đang khám dở |
| Đã tiếp đón | Đã hủy | Lễ tân | Khách bỏ về, bắt buộc lý do; phiếu thu nháp bị hủy theo |
| Đang khám | Hoàn tất | Bác sĩ | Có chẩn đoán hoặc kết luận |

Mọi chuyển đổi khác bị từ chối với mã 409. Hoàn tất, Đã hủy và Vắng mặt là trạng thái cuối. Đổi giờ không đổi trạng thái và giữ nguyên mã hẹn.

“Bác sĩ không có ca khám dở” không tính ca đang chờ kết quả cận lâm sàng, để bác sĩ khám người khác trong lúc chờ.

## 4. Quy tắc nghiệp vụ

Các con số in đậm là giá trị mặc định, chủ phòng khám đổi được trong Cấu hình. Thay đổi chỉ áp dụng cho lịch tạo sau đó.

### 4.1. Hồ sơ và đặt lịch

| Mã | Quy tắc |
| --- | --- |
| QT-01 | Đăng ký phải tích đồng ý xử lý dữ liệu sức khỏe; ô không được tích sẵn. Lưu phiên bản văn bản, thời điểm, IP. Hồ sơ dưới 18 tuổi phải có người giám hộ là chủ tài khoản; từ 7 tuổi có thêm ô xác nhận đã hỏi ý kiến trẻ. |
| QT-02 | Một tài khoản có tối đa **10** hồ sơ. Trùng họ tên, ngày sinh và số điện thoại thì cảnh báo. Hồ sơ do lễ tân tạo chỉ gắn vào tài khoản khi khách trình giấy tờ và lễ tân nhập mã liên kết. Hồ sơ đã có lượt khám chỉ ẩn, không xóa. |
| QT-03 | Khung giờ dài 15, 20 hoặc 30 phút theo ca. Dịch vụ dài hơn chiếm số khung liên tiếp = làm tròn lên (thời lượng ÷ độ dài khung), không vắt qua hai ca. |
| QT-04 | Đặt trực tuyến trước tối thiểu **2 giờ**, xa nhất **30 ngày**. Mỗi hồ sơ có tối đa **3** lịch sắp tới và không được chồng giờ nhau. Giá được chốt tại lúc đặt; tăng giá sau đó không ảnh hưởng. |
| QT-05 | Mặc định lịch được xác nhận ngay. Lịch vào diện chờ xác nhận khi chủ phòng khám tắt tự xác nhận, hoặc hồ sơ vắng mặt từ **2** lần trong 90 ngày. Hạn xác nhận là mốc sớm hơn giữa **2 giờ mở cửa** sau khi đặt và 60 phút trước giờ khám. Quá hạn thì tự hủy, mở khung, gửi email. |
| QT-06 | Bệnh nhân tự đổi hoặc hủy trước giờ khám tối thiểu **2 giờ**. Sau mốc đó phải gọi hotline để lễ tân xử lý. |
| QT-07 | Mỗi lịch được đổi tối đa **2** lần. Đổi sang bác sĩ khác thì tính lại giá theo bảng giá hiện hành và khách phải xác nhận. Khung mới phải giữ được rồi khung cũ mới được trả; lỗi giữa chừng thì lịch cũ còn nguyên. |
| QT-08 | Hủy hoặc rút ngắn ca trực đã có lịch: khung trống bị khóa ngay, ca chuyển “Đang xử lý”. Chủ phòng khám hoặc lễ tân phải chuyển hoặc hủy từng lịch thì ca mới đóng được. Lịch hủy do phòng khám không tính vào số lần đổi hay vắng của khách. |

### 4.2. Tiếp đón và hàng đợi

| Mã | Quy tắc |
| --- | --- |
| QT-09 | QR chứa token ngẫu nhiên, không có thông tin cá nhân. Chỉ lễ tân đã đăng nhập mới tra được. Lễ tân đọc lại họ tên và ngày sinh trước khi bấm tiếp đón. |
| QT-10 | Khách vãng lai lấy khung trống gần nhất trong ngày. Hết khung thì lễ tân được chèn, tối đa **4** khách mỗi ca trực của một bác sĩ. Giới hạn 2 giờ ở QT-04 không áp dụng cho lễ tân. |
| QT-11 | Thứ tự gọi: (1) ưu tiên; (2) khách đến đúng hẹn, theo giờ hẹn; khách trễ quá **15 phút** xếp theo giờ tiếp đón. Khách vãng lai xếp theo giờ của khung trống được cấp; khách chèn thêm đứng cuối hàng. Mọi người ở bậc 2 xếp chung theo mốc giờ đó. Số thứ tự là nhãn gọi, dạng P2-07, không quyết định thứ tự. |
| QT-12 | Gọi **3** lần không có mặt thì phiếu chuyển “Tạm bỏ qua”. Khách quay lại, lễ tân đưa vào sau người kế tiếp. Hết ca vẫn không quay lại thì hủy với lý do bỏ về. |
| QT-13 | Ưu tiên chỉ dành cho cấp cứu, trẻ dưới 6 tuổi, phụ nữ có thai, người khuyết tật nặng, người từ 75 tuổi. Lễ tân chọn lý do, hệ thống ghi nhật ký. Dấu hiệu cấp cứu: hướng dẫn gọi 115, không xếp hàng. |

### 4.3. Khám và đơn thuốc

| Mã | Quy tắc |
| --- | --- |
| QT-14 | Phiếu khám lưu nháp trong lúc khám. Hoàn tất sẽ khóa phiếu và phát hành đơn. Sau đó chỉ thêm được **bổ sung** có lý do, bản gốc giữ nguyên. |
| QT-15 | Đơn sai được thay bằng đơn mới; đơn cũ đánh dấu “Đã thay thế” và bệnh nhân nhận email. Mỗi thuốc tối đa 30 ngày; hơn 30 đến 90 ngày phải tích “thuộc danh mục bệnh được kê dài ngày”. |
| QT-15b | Hoạt chất trùng dị ứng đã khai thì chặn. Bác sĩ chỉ kê tiếp khi nhập lý do, lý do vào nhật ký. Hồ sơ chưa khai dị ứng hiện “Chưa khai thác”, không hiện “Không dị ứng”. |
| QT-15c | Tệp kết quả: PDF, JPG, PNG, tối đa 10MB mỗi tệp, 10 tệp mỗi ca. Kết quả về sau khi hoàn tất được thêm qua bổ sung. |
| QT-20 | Tái khám là **đề nghị** gồm ngày và ghi chú, không giữ khung giờ. Nhắc trước 3 ngày kèm liên kết đặt sẵn bác sĩ, dịch vụ. Hết hiệu lực sau ngày đề nghị 14 ngày. |

### 4.4. Thu phí

| Mã | Quy tắc |
| --- | --- |
| QT-16 | Một lịch hẹn có một phiếu thu. Nháp tạo khi tiếp đón, chốt khi hoàn tất khám. Dòng thu: phí dịch vụ đã đặt cộng dịch vụ phát sinh **đã thực hiện**. Dịch vụ nằm trong gói có giá 0 và ghi “trong gói”. |
| QT-17 | Thu bằng tiền mặt, chuyển khoản hoặc kết hợp. Phiếu chỉ thành “Đã thu” khi tổng các lần thu bằng tổng phải trả. Chuyển khoản bắt buộc mã giao dịch và mã không được trùng. |
| QT-18 | Phải mở ca thu ngân mới thu được tiền. Đóng ca nhập tiền đếm thực tế; lệch thì bắt buộc giải trình. Ca đã đóng không sửa. |
| QT-19 | Phiếu đã thu không sửa, không xóa. Sai thì lập phiếu hoàn có lý do, chủ phòng khám duyệt. Giảm giá cũng phải được duyệt. Doanh thu = tiền đã thu trừ tiền đã hoàn, tính theo thời điểm thu và hoàn. |
| QT-19b | Khách chưa trả đủ: phiếu ở “Còn nợ”, hiện khi khách quay lại. Đơn thuốc vẫn được phát, không giữ đơn để đòi phí. |

### 4.5. Đánh giá, thông báo, tài khoản

| Mã | Quy tắc |
| --- | --- |
| QT-21 | Mỗi ca hoàn tất được một đánh giá trong 30 ngày, sửa được trong 24 giờ. Hiển thị tên rút gọn. Chủ phòng khám có thể ẩn nội dung vi phạm kèm lý do, nhưng điểm sao vẫn tính vào trung bình. |
| QT-22 | Sai mật khẩu 5 lần trong 15 phút thì khóa 15 phút. Quên mật khẩu luôn trả cùng một thông báo, dù email có tồn tại hay không. Liên kết đặt lại dùng một lần, hết hạn sau 15 phút, và đăng xuất mọi thiết bị. |
| QT-23 | Email nhắc 24 giờ chỉ gửi một lần. Lịch đặt khi còn dưới 24 giờ không gửi nhắc. Email không chứa triệu chứng hay chẩn đoán. Gửi lỗi 3 lần hoặc khách không có email thì vào danh sách cần gọi. |
| QT-24 | Tất cả giờ giấc theo múi giờ Việt Nam (UTC+7). Ngày nghỉ lễ chặn tạo ca mới; ngày đã có lịch xử lý theo QT-08. |

## 5. Yêu cầu chức năng

Ưu tiên: **M** bắt buộc cho buổi bảo vệ, **S** nên có, **C** làm nếu còn thời gian. Cột cuối là người phụ trách theo Master Plan.

### 5.1. Tài khoản và hồ sơ

| Mã | Yêu cầu | Tiêu chí chấp nhận | Ưu tiên | Phụ trách |
| --- | --- | --- | --- | --- |
| TK-01 | Đăng ký tài khoản bệnh nhân | Email và số điện thoại không trùng; OTP 6 số hết hạn sau 10 phút; tự tạo hồ sơ “Bản thân”; QT-01 | M | Đức |
| TK-02 | Đăng nhập, đăng xuất, khóa tạm | Đăng xuất làm mất hiệu lực phiên; QT-22 | M | Đức |
| TK-03 | Đổi và khôi phục mật khẩu | Tối thiểu 8 ký tự có chữ và số; QT-22 | M | Đức |
| TK-04 | Phân quyền theo vai trò và theo chủ sở hữu | Sai vai trò trả 403; dữ liệu của người khác trả 404 | M | Đức |
| HS-01 | Quản lý hồ sơ bản thân, người thân | Thêm, sửa, ẩn; QT-01, QT-02 | M | Nhã |
| HS-02 | Dị ứng, bệnh nền | Chọn hoạt chất từ danh mục hoặc nhập tay; phân biệt chưa khai thác và không có | M | Nhã |
| HS-03 | Dòng thời gian khám | Ca hoàn tất mới nhất trước, mở được chẩn đoán, đơn, tệp | M | Nhã |

### 5.2. Danh mục và ca trực

| Mã | Yêu cầu | Tiêu chí chấp nhận | Ưu tiên | Phụ trách |
| --- | --- | --- | --- | --- |
| DM-01 | Chuyên khoa, phòng, dịch vụ, gói khám | Có giá, thời lượng; đã dùng thì chỉ ẩn; đổi giá không ảnh hưởng lịch cũ | M | Đức |
| DM-02 | Danh mục thuốc | Tên, hoạt chất, hàm lượng, đơn vị, đường dùng | M | Đức |
| DM-03 | Hồ sơ và tìm kiếm bác sĩ | Lọc theo tên, chuyên khoa, dịch vụ, khoảng giá, ngày trống; tìm được khi gõ không dấu | M | Nhã |
| CT-01 | Tạo ca trực theo ngày hoặc lặp tuần | Lặp tối đa 8 tuần; xem trước ngày bị bỏ do nghỉ lễ | M | Đức |
| CT-02 | Bác sĩ đăng ký, chủ phòng khám công bố | Chỉ ca đã công bố mới sinh khung giờ | S | Đức |
| CT-03 | Chặn trùng | Không trùng bác sĩ, không trùng phòng, nằm trong giờ mở cửa | M | Đức |
| CT-04 | Hủy ca đã có lịch | QT-08; ca không đóng được khi còn lịch chưa xử lý | M | Đức |

### 5.3. Lịch hẹn và thông báo

| Mã | Yêu cầu | Tiêu chí chấp nhận | Ưu tiên | Phụ trách |
| --- | --- | --- | --- | --- |
| LH-01 | Đặt lịch trong 3 bước | Dịch vụ hoặc bác sĩ → giờ → người khám và xác nhận; QT-03, QT-04 | M | Đức |
| LH-02 | Không trùng khung giờ | 100 yêu cầu đồng thời vào một khung: đúng 1 thành công, 99 nhận 409 | M | Đức |
| LH-03 | Duyệt, từ chối lịch chờ | Hiện thời gian còn lại; QT-05 | M | Đức |
| LH-04 | Đổi, hủy lịch | QT-06, QT-07; khung cũ mở lại ngay | M | Đức |
| LH-05 | Email xác nhận và nhắc 24 giờ | Gửi trong 1 phút sau khi đặt; QT-23 | M | Nhã |
| LH-06 | Tự đánh dấu vắng mặt | Chạy sau khi ca kết thúc 30 phút | M | Nhã |
| LH-07 | Thẻ hẹn điện tử | QR, mã hẹn, phòng, số thứ tự, số người trước mình | M | Nhã |

### 5.4. Quầy tiếp đón

| Mã | Yêu cầu | Tiêu chí chấp nhận | Ưu tiên | Phụ trách |
| --- | --- | --- | --- | --- |
| TD-01 | Tiếp đón bằng QR, mã hẹn, số điện thoại | Một số điện thoại có nhiều lịch thì hiện danh sách để chọn; QT-09 | M | Nhã |
| TD-02 | Khách vãng lai | Hồ sơ tối thiểu: họ tên, ngày sinh, giới tính, số điện thoại; QT-10 | M | Nhã |
| TD-03 | Đặt hộ qua hotline | Lịch xác nhận ngay; không có email thì đọc mã hẹn | M | Nhã |
| TD-04 | Màn hình hàng đợi theo phòng | Cập nhật trong 5 giây; ưu tiên, bỏ qua, báo trễ | M | Nhã |
| TD-05 | Danh sách cần gọi nhắc | Ghi kết quả gọi: sẽ đến, hủy, không nghe máy | S | Nhã |
| TD-06 | Báo trễ | Nhập số phút; khách còn chờ thấy trên thẻ hẹn | S | Nhã |

### 5.5. Khám và đơn thuốc

| Mã | Yêu cầu | Tiêu chí chấp nhận | Ưu tiên | Phụ trách |
| --- | --- | --- | --- | --- |
| KB-01 | Gọi khách tiếp theo, gọi lại, bỏ qua | QT-11, QT-12 | M | Đức |
| KB-02 | Phiếu khám | Lý do, sinh hiệu, khám, chẩn đoán, lời dặn; tự lưu nháp mỗi 10 giây | M | Đức |
| KB-03 | Chỉ định dịch vụ phát sinh, đính kèm kết quả | Chờ kết quả thì khám người khác được; QT-15c | M | Đức |
| KB-04 | Kê đơn | Đủ hoạt chất, hàm lượng, liều, đường dùng, thời điểm, số ngày; số lượng tự tính và sửa được; QT-15, QT-15b | M | Đức |
| KB-05 | Xuất đơn PDF | In A5; có số định danh; trẻ dưới 72 tháng có cân nặng và người đưa khám | M | Đức |
| KB-06 | Hoàn tất và bổ sung | QT-14 | M | Đức |
| KB-07 | Hẹn tái khám | QT-20 | M | Nhã |

### 5.6. Thu phí, đánh giá, quản trị

| Mã | Yêu cầu | Tiêu chí chấp nhận | Ưu tiên | Phụ trách |
| --- | --- | --- | --- | --- |
| TP-01 | Phiếu thu tự tổng hợp | QT-16; bác sĩ thêm chỉ định thì phiếu nháp đổi theo | M | Nhã |
| TP-02 | Thu tiền mặt, VietQR, kết hợp | QR đúng số tiền còn lại và mã phiếu; QT-17 | M | Nhã |
| TP-03 | In biên lai | Đánh số tăng dần theo năm; in lại có chữ “Bản sao” | M | Nhã |
| TP-04 | Mở, đóng ca thu ngân | QT-18 | M | Nhã |
| TP-05 | Giảm giá, hoàn tiền có duyệt | QT-19 | S | Nhã |
| DG-01 | Đánh giá sau khám | QT-21 | M | Nhã |
| QT-A1 | Quản lý nhân sự | Tạo tài khoản gửi email đặt mật khẩu; khóa bác sĩ còn lịch thì đi qua QT-08 | M | Đức |
| QT-A2 | Cấu hình phòng khám | Giờ mở cửa, ngày nghỉ và các số in đậm ở mục 4 | M | Đức |
| QT-A3 | Báo cáo | Lượt khám, tỷ lệ hủy, vắng, doanh thu theo ngày, tuần, tháng, ca thu ngân; tổng khớp phiếu thu | M | Đức |
| QT-A4 | Nhật ký thao tác | Ai, lúc nào, làm gì, trước và sau; không sửa, không xóa được | M | Đức |

Tỷ lệ vắng = lịch vắng ÷ (lịch hoàn tất + lịch vắng). Tỷ lệ hủy = lịch hủy ÷ tổng lịch có ngày khám trong kỳ, tách do khách và do phòng khám.

## 6. Use case chi tiết

### UC-01. Đặt lịch khám

- **Tác nhân:** Bệnh nhân; Lễ tân khi đặt hộ.
- **Tiền điều kiện:** đã đăng nhập, có ít nhất một hồ sơ, ca trực đã công bố.
- **Kết quả:** lịch hẹn Đã xác nhận hoặc Chờ xác nhận, khung giờ được giữ, email vào hàng gửi.

**Luồng chính**

1. Chọn dịch vụ hoặc bác sĩ. Đi từ dịch vụ có thể chọn “Bác sĩ nào cũng được”.
2. Chọn ngày và giờ. Chỉ hiện giờ bắt đầu còn đủ số khung liên tiếp.
3. Chọn người khám, ghi lý do (tối đa 500 ký tự), xem lại giá và hạn hủy, bấm Đặt lịch.
4. Hệ thống giữ khung và tạo lịch trong một giao dịch, rồi hiện thẻ hẹn.

**Ngoại lệ**

- Khung vừa bị người khác lấy: báo ngay, giữ nguyên thông tin đã nhập, tải lại các giờ còn trống gần nhất.
- Người khám trùng giờ hoặc đã đủ 3 lịch: nêu lịch đang vướng kèm liên kết mở.
- Bấm hai lần hoặc mạng gửi lại: chỉ tạo một lịch.
- “Bác sĩ nào cũng được”: hệ thống chọn bác sĩ ít lịch nhất trong ngày và hiện tên trước khi khách xác nhận.

### UC-02. Đổi lịch và hủy lịch

- **Tiền điều kiện:** lịch Chờ xác nhận hoặc Đã xác nhận, còn trong hạn (QT-06).

1. Mở lịch hẹn, chọn Đổi giờ hoặc Hủy lịch.
2. Đổi giờ: chọn khung mới, xem so sánh cũ và mới, xác nhận.
3. Hủy: chọn lý do, xác nhận. Khung giờ mở lại ngay.
4. Email báo kết quả; nhắc hẹn được tính lại theo giờ mới.

**Ngoại lệ:** quá hạn thì nút bị khóa, hiện số hotline; khung mới bị lấy thì lịch cũ còn nguyên; đã đổi 2 lần thì chỉ còn hủy hoặc gọi hotline.

### UC-03. Tiếp đón tại quầy

- **Tác nhân:** Lễ tân.

1. Quét QR, nhập mã hẹn hoặc số điện thoại.
2. Hệ thống hiện họ tên, ngày sinh, bác sĩ, giờ hẹn, nợ cũ, thông tin còn thiếu.
3. Lễ tân đối chiếu, bổ sung số định danh nếu trống, bấm Tiếp đón.
4. Hệ thống cấp số, tạo phiếu thu nháp, đưa khách vào hàng đợi của phòng.

**Ngoại lệ**

- Sai ngày: hiện ngày đúng, đề nghị đổi lịch hoặc tiếp nhận như khách vãng lai.
- Đã hủy, đã khám: nêu trạng thái và thời điểm, không cấp số.
- Đã tiếp đón: hiện lại số đã cấp, không cấp số mới.
- Đến sớm hơn 60 phút: báo giờ được tiếp đón.
- Trẻ dưới 72 tháng: bắt buộc cân nặng và tên người đưa khám trước khi bác sĩ kê đơn.

### UC-04. Tiếp nhận khách vãng lai

1. Tìm theo số điện thoại để tránh tạo trùng hồ sơ; chưa có thì tạo hồ sơ tối thiểu và ghi nhận đồng ý xử lý dữ liệu.
2. Chọn dịch vụ. Hệ thống đề xuất bác sĩ có khung trống sớm nhất.
3. Xác nhận. Lịch được tạo ở Đã tiếp đón và có số thứ tự.

**Ngoại lệ:** hết khung và hết hạn mức chèn thì đề nghị đặt ngày khác; dấu hiệu cấp cứu thì làm theo QT-13.

### UC-05. Khám bệnh và kê đơn

- **Tác nhân:** Bác sĩ. **Tiền điều kiện:** khách Đã tiếp đón.

1. Bấm Gọi khách tiếp theo. Lịch chuyển Đang khám khi bác sĩ xác nhận khách đã vào.
2. Xem dị ứng, bệnh nền, các lần khám trước.
3. Ghi sinh hiệu, khám, chẩn đoán. Hệ thống tự lưu nháp.
4. Nếu cần, chỉ định dịch vụ phát sinh; khách sang trạng thái chờ kết quả; bác sĩ gọi người khác.
5. Có kết quả, đính tệp và gọi khách quay lại. Khách này đứng ngay sau người kế tiếp.
6. Kê đơn, đặt mốc tái khám, bấm Hoàn tất khám.

**Ngoại lệ**

- Trùng dị ứng: QT-15b.
- Còn chỉ định chưa có kết quả: buộc chọn “đã thực hiện, kết quả gửi sau” hoặc “không thực hiện”. Loại sau không tính tiền.
- Khách bỏ về khi đang khám: hoàn tất với kết luận “Người bệnh tự ý ra về”.
- Mất mạng: nháp giữ trong trình duyệt và gửi lại khi có mạng; nếu bản trên máy chủ mới hơn thì hỏi bác sĩ.

### UC-06. Thu phí và đóng ca

1. Mở ca, nhập tiền đầu ca.
2. Chọn phiếu đã chốt, đọc lại các dòng cho khách.
3. Nhập tiền mặt hoặc mở VietQR. Với chuyển khoản, đối chiếu tài khoản ngân hàng rồi nhập mã giao dịch.
4. In biên lai và đơn thuốc.
5. Cuối ca đếm tiền, nhập số thực tế, giải trình chênh lệch, đóng ca.

**Ngoại lệ:** mã giao dịch đã dùng thì chặn; thu thiếu thì phiếu ở “Còn nợ”; thu sai thì hoàn tiền chờ duyệt; còn phiếu chưa thu khi đóng ca thì phải ghi chú bàn giao.

### UC-07. Xếp ca trực và hủy ca

1. Chọn bác sĩ, phòng, ngày hoặc các thứ lặp lại, giờ, độ dài khung.
2. Xem trước số khung sinh ra và các ngày bị trùng hoặc nghỉ lễ.
3. Công bố. Khung giờ mở cho bệnh nhân.
4. Khi cần hủy ca: hệ thống khóa khung trống, liệt kê lịch bị ảnh hưởng và gợi ý khung thay thế cho từng lịch.
5. Chuyển hoặc hủy từng lịch, sau đó đóng ca.

**Ngoại lệ:** một ngày trong chuỗi lặp bị trùng thì chỉ bỏ ngày đó, các ngày còn lại vẫn tạo sau khi người dùng đồng ý.

## 7. Yêu cầu phi chức năng và pháp lý

### 7.1. Phi chức năng

| Nhóm | Chỉ tiêu đo được |
| --- | --- |
| Quy mô | 6 bác sĩ, 4 phòng khám và 1 phòng cận lâm sàng, 150 lượt khám mỗi ngày, 50 người dùng đồng thời |
| Hiệu năng | 95% yêu cầu API dưới 500ms với 50 người dùng; trang đặt lịch hiện nội dung chính dưới 2,5 giây trên 4G |
| Đồng thời | 100 luồng cùng một khung: 1 lần 201, 99 lần 409, không có lỗi 500 |
| Khả dụng | Ổn định 48 giờ liên tục trước buổi bảo vệ |
| Sao lưu | Hằng ngày, giữ 14 bản; mất tối đa 24 giờ dữ liệu; phục hồi trong 4 giờ; đã thử phục hồi ít nhất một lần |
| Bảo mật | HTTPS, mật khẩu BCrypt cost 12, tệp y tế chỉ tải qua liên kết ký 5 phút |
| Phiên nhân viên | Tự khóa sau 30 phút không thao tác |
| Dễ dùng | 360px đến 1920px không cuộn ngang; nút chạm từ 44px; tương phản chữ từ 4,5:1; dùng được bằng bàn phím |
| Hiệu ứng 3D | Tắt khi thiết bị giảm chuyển động hoặc không có WebGL; nghiệp vụ không phụ thuộc cảnh 3D |
| Kiểm thử | Độ phủ tầng nghiệp vụ từ 60%; mọi quy tắc QT có ít nhất một ca kiểm thử |

### 7.2. Căn cứ pháp lý ảnh hưởng thiết kế

Đây là phần đọc hiểu phục vụ đồ án, không thay tư vấn pháp lý.

| Nội dung | Ảnh hưởng tới hệ thống |
| --- | --- |
| Thông tư 26/2025/TT-BYT về kê đơn ngoại trú ([Znews](https://znews.vn/quy-dinh-ve-ke-don-thuoc-ap-dung-tu-17-nguoi-dan-can-biet-post1567976.html)) | Đơn có số định danh, nơi ở; trẻ dưới 72 tháng có tháng tuổi, cân nặng, người đưa khám; mỗi thuốc tối đa 30 ngày, một số bệnh tới 90 ngày; sửa đơn bằng cách kê đơn mới |
| Lộ trình đơn thuốc điện tử: cơ sở ngoài bệnh viện trước 01/01/2026 ([LuatVietnam](https://luatvietnam.vn/y-te/thong-tu-26-2025-tt-byt-quy-dinh-ke-don-thuoc-hoa-duoc-sinh-pham-tai-co-so-kham-chua-benh-404246-d1.html)) | Phòng khám thật phải liên thông đơn thuốc. Đồ án chỉ chuẩn bị dữ liệu, cần nói rõ khi bảo vệ |
| Luật Bảo vệ dữ liệu cá nhân 91/2025/QH15, hiệu lực 01/01/2026 ([Luật Việt An](https://luatvietan.vn/bao-ve-du-lieu-benh-nhan-tai-phong-kham-va-co-so-y-te.html)) | Dữ liệu sức khỏe là dữ liệu nhạy cảm: đồng ý rõ ràng, kiểm chứng được; phân quyền giới hạn; mã hóa khi lưu và truyền |

**Cần hỏi lại giảng viên hoặc phòng khám:** thời hạn lưu hồ sơ bệnh án áp dụng. Trong lúc chờ, hệ thống không xóa cứng bệnh án, đơn thuốc và phiếu thu.

## 8. Truy vết, nghiệm thu, rủi ro

### 8.1. Ma trận truy vết

| Nhóm yêu cầu | Đầu việc trong Master Plan | Use case | Bảng dữ liệu chính (SDS) | Tuần |
| --- | --- | --- | --- | --- |
| TK-01…04 | Tài khoản & Bảo mật phân quyền | – | users, refresh_tokens, one_time_codes | 2 |
| HS-01…03 | Hồ sơ bệnh nhân & Người thân | UC-01, UC-04 | patients, patient_allergies, consents | 2 |
| DM-01…03 | Danh mục dịch vụ, Bác sĩ | UC-01 | specialties, rooms, services, doctors, medicines | 3 |
| CT-01…04 | Xếp lịch làm việc & Tách khung giờ | UC-07 | shifts, time_slots | 3 |
| LH-01…07 | Đặt lịch, Đổi lịch & Nhắc hẹn | UC-01, UC-02 | appointments, time_slots, appointment_logs, email_outbox | 3–4 |
| TD-01…06 | Tiếp đón & Điều phối hàng đợi | UC-03, UC-04 | queue_tickets, ticket_counters | 4 |
| KB-01…07 | Khám bệnh, Kết quả & Đơn thuốc | UC-05 | encounters, service_orders, attachments, prescriptions, follow_ups | 5 |
| TP-01…05 | Thu phí dịch vụ | UC-06 | invoices, payments, cashier_shifts | 5 |
| DG-01 | Đánh giá sau khám | – | reviews | 5 |
| QT-A1…A4 | Quản trị & Báo cáo | UC-07 | settings, holidays, audit_logs | 5–6 |

### 8.2. Kịch bản nghiệm thu

1. **Khép kín:** đặt lịch cho con → tiếp đón bằng QR → khám, thêm siêu âm → kê đơn → hoàn tất → thu kết hợp tiền mặt và chuyển khoản → in PDF → đánh giá → báo cáo khớp số tiền.
2. **Tranh chấp:** 100 yêu cầu cùng lúc vào một khung (`tools/load/tranh-chap.mjs`).
3. **Đổi lịch thất bại:** khung mới bị lấy giữa chừng, lịch cũ còn nguyên.
4. **Quá hạn:** lịch chờ xác nhận tự hủy, khung mở lại.
5. **Bác sĩ nghỉ đột xuất:** ca có 5 lịch, xử lý hết mới đóng được.
6. **Dị ứng:** hồ sơ dị ứng amoxicillin, kê thuốc có amoxicillin bị chặn.
7. **Quyền riêng tư:** bệnh nhân A gọi API đơn thuốc của B nhận 404; lễ tân gọi API chẩn đoán nhận 403.
8. **Đối soát:** đóng ca lệch 50.000đ phải giải trình; doanh thu ngày bằng tổng các phiếu.

### 8.3. Rủi ro và đề nghị chỉnh kế hoạch

| Vấn đề | Đề nghị |
| --- | --- |
| Sheet FONTEND yêu cầu xong “tải đơn thuốc PDF” và “gửi đánh giá” ở Tuần 4 ngày 2, nhưng API tương ứng đến Tuần 5 ngày 4 và Tuần 6 ngày 1 mới có | Tuần 4 làm giao diện với dữ liệu giả; dời phần nối API hai chức năng này sang Tuần 6 ngày 1–2 |
| API báo cáo xong Tuần 6 ngày 1–2, đúng lúc kiểm thử đối soát doanh thu | Làm truy vấn doanh thu cùng lúc với phiếu thu ở Tuần 5; Tuần 6 chỉ làm biểu đồ |
| Hai người, sáu tuần, phạm vi rộng | Khi trễ, cắt theo thứ tự: PWA, TD-05, TD-06, CT-02, TP-05. Không cắt nhóm M |
| Máy chủ miễn phí ngủ khi không dùng làm lỡ tác vụ nhắc hẹn | Tác vụ quét theo khoảng thời gian và bù phần bị lỡ; gọi kiểm tra sức khỏe mỗi 10 phút |
| Email rơi vào thư rác | Dùng dịch vụ gửi mail có xác thực tên miền; luôn hiện mã hẹn trên web |

## 9. Bổ sung sau kiểm kê

Nguồn gốc từng mục nằm trong [KIEM-KE.md](KIEM-KE.md).

| Mã | Quy tắc |
| --- | --- |
| QT-01b | Chủ tài khoản được rút đồng ý xử lý dữ liệu cho từng hồ sơ. Hồ sơ đã rút không đặt lịch mới; bệnh án đã có được giữ theo nghĩa vụ lưu trữ. Đồng ý lại thì đặt được. |
| QT-12b | 30 phút sau khi ca kết thúc, phiếu “Tạm bỏ qua” bị hủy với lý do bỏ về. Sang ngày mới, phiếu còn chờ bị hủy với lý do phòng khám không kịp khám và vào danh sách cần gọi. |
| QT-16b | Khi khách vào phòng khám, mỗi dịch vụ trong gói thành một chỉ định giá 0, ghi “trong gói”. |
| QT-17b | Phiếu có tổng phải trả bằng 0 thành “Đã thu” ngay khi chốt. Không nhận khoản thu 0 đồng. |
| QT-19c | Yêu cầu giảm hoặc hoàn đi qua: chờ duyệt → duyệt hoặc từ chối. Hoàn được duyệt chỉ ghi sổ khi lễ tân chi tiền trong ca đang mở. Tổng hoàn không vượt số đã thu. |
| QT-25 | Ca đã hủy và xử lý xong thì khung giờ bị xóa, bác sĩ và phòng xếp được ca khác cùng giờ. |
| QT-26 | Khách đã tiếp đón chuyển được sang bác sĩ khác trong ngày: cấp số mới ở phòng mới, giữ giá và mốc thứ tự cũ. |
| QT-27 | Đặt hoặc đổi lịch phải kèm giá khách đã thấy. Giá khác hiện hành thì dừng lại để khách xác nhận. |
| QT-08b | Bác sĩ về giữa ca: mọi khách đã tiếp đón mà chưa vào phòng đều phải được chuyển hoặc cho về trước khi đóng ca, kể cả khách đã quá giờ hẹn. |
| QT-27b | Khi đổi lịch, giá hiện trên màn hình là giá máy chủ sẽ áp dụng: cùng bác sĩ hoặc do phòng khám hủy ca thì giữ giá đã chốt. |
| QT-28 | Phiếu khám chưa hoàn tất qua ngày vẫn hiện cho bác sĩ đến khi hoàn tất. Bác sĩ còn phiếu dở thì chưa khóa được tài khoản. |
| QT-29 | Một đơn không có hai dòng cùng một thuốc. Hai thuốc chung hoạt chất thì nhắc bác sĩ kiểm tra tổng liều. |
| QT-30 | Dịch vụ ngừng nhận khách thì không đặt mới được; lịch đã đặt vẫn đổi giờ được với bác sĩ cũ. |
| QT-31 | Ca trực chỉ xếp cho bác sĩ đang làm việc, vào phòng đang dùng. Phòng còn ca sắp tới thì chưa ngừng dùng được. |

| Mã | Yêu cầu | Tiêu chí chấp nhận | Ưu tiên |
| --- | --- | --- | --- |
| TK-05 | Tạo chủ phòng khám đầu tiên | Chạy lần đầu có biến môi trường thì tạo; chạy lại không tạo thêm | M |
| HS-04 | Nối hồ sơ tạo tại quầy | Mã 6 số, sống 10 phút, dùng một lần | S |
| TD-07 | Chuyển phòng cho khách đang chờ | QT-26 | M |
| TD-08 | Màn hình gọi số khu chờ | Chỉ hiện số thứ tự; cập nhật trong 5 giây | S |
| TL-01 | Trợ lý trò chuyện | Hiểu câu hỏi thường ngày, gợi ý chuyên khoa, hiện giờ trống thật; bấm giờ là sang bước xác nhận đặt lịch. Trợ lý chỉ tra cứu, không tự đặt, đổi hay hủy. Nhân viên hỏi được số liệu theo đúng quyền | S |
| TL-02 | Bảo vệ thông tin người bệnh | Tên, số điện thoại, email, số giấy tờ, mã hồ sơ, chẩn đoán không được gửi tới nhà cung cấp AI. Cuộc trò chuyện không lưu ở máy chủ hay trên máy người dùng | M |
| TL-03 | Dấu hiệu nguy hiểm | Khó thở, đau ngực, co giật… thì hiện ngay hướng dẫn gọi 115, không qua AI. Có ý định tự làm hại mình thì có câu trả lời riêng | M |
| TL-04 | Không bịa thông tin | Giờ hoặc giá trong câu trả lời không có trong dữ liệu thật, hay có liều thuốc, thì câu đó bị bỏ | M |
| TL-05 | Luôn trả lời được | AI hết hạn mức, khóa hỏng hay mất mạng thì bộ quy tắc dựng sẵn trả lời thay; giới hạn 12 câu mỗi phút mỗi người và một hạn mức chung mỗi ngày | M |
