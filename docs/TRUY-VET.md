# Truy vết quy tắc tới kiểm thử

Tên kiểm thử mang mã quy tắc nên tìm được bằng `grep -r "QT-22" server/*/src/test`. Bảng này được dựng từ mã bằng `python3 .github/scripts/trace.py`, và CI kiểm tra nó khớp.

| Mã | Kiểm thử |
| --- | --- |
| CT-01 | `ScheduleIT` lặp tuần xem trước ngày nghỉ và ngày trùng; bỏ ngày đó khi người dùng đồng ý<br>`SlotsTest` lặp theo thứ, tối đa 8 tuần |
| CT-02 | `ScheduleIT` bác sĩ chỉ đăng ký cho mình, chủ phòng khám công bố thì mới có khung giờ |
| CT-03 | `ScheduleIT` không trùng bác sĩ, không trùng phòng; ca liền kề thì được<br>`ScheduleIT` hai người cùng xếp một phòng một lúc thì chỉ một ca được tạo<br>`SlotsTest` ca phải nằm trong giờ mở cửa |
| CT-04 | `BookingIT` ca bị hủy, chuyển hoặc hủy hết lịch mới đóng được; giá giữ nguyên, khách không mất lượt đổi<br>`ScheduleIT` ca còn lịch thì khóa khung và chờ xử lý, hết lịch mới đóng được |
| DG-01 | `ReportIT` một đánh giá mỗi ca, sửa trong 24 giờ, viết trong 30 ngày, tên rút gọn |
| DM-01 | `ScheduleIT` gói khám phải có dịch vụ bên trong; tên không trùng; đổi giá để lại nhật ký |
| DM-02 | `ScheduleIT` thuốc tìm được theo tên hoặc hoạt chất, không dấu |
| DM-03 | `ScheduleIT` tìm bác sĩ không dấu, theo giá riêng, theo ngày còn trống |
| HS-01 | `PatientIT` thêm con; trẻ từ 7 tuổi phải được hỏi ý kiến |
| HS-02 | `PatientIT` phân biệt chưa khai thác, không dị ứng và có dị ứng |
| HS-03 | `ClinicalIT` khám, kê đơn, hoàn tất; mọi thứ khóa cùng lúc và bệnh nhân xem được |
| HS-04 | `PatientIT` hồ sơ tạo tại quầy chỉ nối vào tài khoản bằng mã do khách tạo |
| KB-01 | `ReceptionIT` gọi đủ 3 lần mới bỏ qua được; quay lại đứng sau người kế tiếp<br>`ReceptionIT` không gọi người mới khi đang khám dở, trừ khi khách kia đang chờ kết quả<br>`ReceptionIT` hai màn hình cùng bấm gọi thì chỉ một khách được gọi |
| KB-02 | `ClinicalIT` khám, kê đơn, hoàn tất; mọi thứ khóa cùng lúc và bệnh nhân xem được<br>`ClinicalIT` hai tab cùng sửa, tab sau nhận STALE kèm phiên bản mới<br>`ClinicalRulesTest` sinh hiệu vô lý bị từ chối |
| KB-03 | `ClinicalIT` chỉ định phát sinh chốt giá, chỉ nhận dịch vụ cận lâm sàng, báo cho phiếu thu<br>`ReceptionIT` không gọi người mới khi đang khám dở, trừ khi khách kia đang chờ kết quả |
| KB-04 | `ClinicalIT` trùng dị ứng thì chặn; có lý do thì kê được và vào nhật ký; khai thêm dị ứng sau khi lưu nháp vẫn bị chặn lúc hoàn tất<br>`ClinicalRulesTest` số lượng tự tính làm tròn lên, bác sĩ sửa được<br>`ClinicalRulesTest` thuốc dùng khi cần không có liều theo buổi nhưng phải ghi cách dùng và số lượng |
| KB-05 | `DocumentsTest` đơn thuốc in khổ A5 dọc, một trang, nhúng phông<br>`ClinicalIT` trẻ dưới 72 tháng có đơn thì phải có cân nặng và người đưa khám |
| KB-06 | `ClinicalIT` khám, kê đơn, hoàn tất; mọi thứ khóa cùng lúc và bệnh nhân xem được<br>`ClinicalIT` chưa có chẩn đoán hoặc còn chỉ định treo thì không hoàn tất được |
| KB-07 | `ClinicalIT` đề nghị tái khám nhắc trước 3 ngày một lần, đặt rồi hủy thì mở lại, quá 14 ngày thì hết hạn |
| LH-01 | `BookingIT` đặt lịch được xác nhận ngay, giữ khung, gửi thư không có thông tin bệnh<br>`BookingIT` khung bị lấy thì gợi ý giờ gần nhất<br>`BookingIT` bấm hai lần hoặc mạng gửi lại thì chỉ có một lịch, kể cả khi hai lượt chạy song song<br>`BookingIT` bác sĩ nào cũng được thì chọn người ít lịch nhất |
| LH-02 | `BookingIT` 100 yêu cầu cùng một khung, đúng 1 thành công, 99 nhận SLOT_TAKEN |
| LH-03 | `BookingIT` tắt tự xác nhận thì chờ duyệt; duyệt, từ chối, quá hạn tự hủy và mở khung<br>`BookingIT` lễ tân tìm lịch theo ngày, trạng thái, mã, điện thoại, tên không dấu |
| LH-04 | `BookingIT` khách hủy đúng 120 phút trước thì được, 119 phút thì không; khung mở lại ngay |
| LH-05 | `BookingIT` đặt lịch được xác nhận ngay, giữ khung, gửi thư không có thông tin bệnh<br>`BookingIT` nhắc 24 giờ đúng một lần, tính lại khi đổi giờ, lịch đặt sát ngày thì không nhắc |
| LH-06 | `BookingIT` vắng 2 lần trong 90 ngày thì lần sau phải chờ duyệt |
| LH-07 | `ReceptionIT` màn hình khu chờ chỉ có số; thẻ hẹn cho biết còn mấy người trước |
| QT-01 | `AccountIT` không đồng ý hoặc chưa đủ 18 tuổi thì không tạo được tài khoản<br>`PatientIT` thêm con; trẻ từ 7 tuổi phải được hỏi ý kiến<br>`PatientFormTest` mốc 18 tuổi và 7 tuổi<br>`PatientFormTest` hồ sơ trẻ em thiếu người giám hộ thì bị từ chối |
| QT-01b | `BookingIT` hồ sơ đã rút đồng ý không đặt được; còn lịch thì không rút hay ẩn được<br>`PatientIT` rút đồng ý rồi cấp lại, cả hai lần đều để lại bằng chứng |
| QT-02 | `PatientIT` tối đa 10 hồ sơ; trùng thì cảnh báo nhưng vẫn thêm được khi xác nhận<br>`PatientIT` hồ sơ tạo tại quầy chỉ nối vào tài khoản bằng mã do khách tạo |
| QT-03 | `BookingIT` gói 60 phút giữ 2 khung liền nhau; chỉ còn một khung thì không đặt được<br>`SlotsTest` khung cuối phải nằm trọn trong ca<br>`SlotsTest` số khung = làm tròn lên thời lượng chia độ dài khung<br>`SlotsTest` dịch vụ 60 phút, chỉ còn 2 khung 20 phút liền nhau thì không hiện giờ<br>`SlotsTest` không vắt qua hai ca dù giờ liền nhau |
| QT-04 | `BookingIT` trước 2 giờ, trong 30 ngày, tối đa 3 lịch, không chồng giờ<br>`BookingIT` giá chốt lúc đặt; giá đổi giữa chừng thì hỏi lại<br>`ScheduleIT` khách phải đặt trước 2 giờ, lễ tân thì không; không quá 30 ngày |
| QT-05 | `BookingIT` tắt tự xác nhận thì chờ duyệt; duyệt, từ chối, quá hạn tự hủy và mở khung<br>`BookingIT` vắng 2 lần trong 90 ngày thì lần sau phải chờ duyệt<br>`BookingIT` không duyệt được lịch thuộc ca đang xử lý hủy<br>`BookingRulesTest` hạn xác nhận chỉ tính giờ mở cửa, qua đêm, Chủ nhật và ngày nghỉ<br>`BookingRulesTest` lịch gần giờ thì hạn là 60 phút trước giờ khám |
| QT-06 | `BookingIT` khách hủy đúng 120 phút trước thì được, 119 phút thì không; khung mở lại ngay<br>`BookingRulesTest` hủy đúng 120 phút trước giờ khám thì được, 119 phút thì không |
| QT-07 | `BookingIT` đổi tối đa 2 lần, giữ mã hẹn, khung cũ mở lại<br>`BookingIT` khung mới bị lấy thì lịch cũ còn nguyên<br>`BookingIT` dời một khung khi dịch vụ chiếm hai khung thì dùng lại khung chung<br>`BookingIT` đổi bác sĩ thì tính giá mới và khách phải xác nhận |
| QT-08 | `BookingIT` ca bị hủy, chuyển hoặc hủy hết lịch mới đóng được; giá giữ nguyên, khách không mất lượt đổi<br>`BookingIT` không duyệt được lịch thuộc ca đang xử lý hủy<br>`ScheduleIT` ca còn lịch thì khóa khung và chờ xử lý, hết lịch mới đóng được<br>`ScheduleIT` rút ngắn ca chỉ bỏ phần sau; ca đang diễn ra thì bỏ từ bây giờ |
| QT-08b | `ReceptionIT` bác sĩ về giữa ca, khách quá giờ hẹn mà còn ngồi chờ vẫn nằm trong danh sách phải xử lý |
| QT-09 | `ReceptionIT` tra bằng QR, mã hẹn hoặc số điện thoại; tiếp đón cấp số một lần |
| QT-10 | `ReceptionIT` vãng lai lấy khung trống gần nhất, kể cả khung đang chạy; hết khung thì chèn tối đa 4<br>`ReceptionIT` hai quầy cùng chèn một lúc không vượt hạn mức và không trùng số<br>`ScheduleIT` khách phải đặt trước 2 giờ, lễ tân thì không; không quá 30 ngày |
| QT-11 | `ReceptionIT` đúng hẹn xếp theo giờ hẹn, trễ 16 phút xếp theo giờ đến<br>`QueueRulesTest` trễ đúng 15 phút giữ thứ tự, 16 phút xếp theo giờ đến<br>`QueueRulesTest` ưu tiên trước, rồi mốc giờ, số thứ tự chỉ phân định khi bằng giờ<br>`QueueRulesTest` khách chèn thêm đứng cuối hàng |
| QT-12 | `ReceptionIT` gọi đủ 3 lần mới bỏ qua được; quay lại đứng sau người kế tiếp<br>`ReceptionIT` khách bỏ về; phiếu bỏ qua tự đóng sau ca 30 phút; phiếu sót qua đêm vào danh sách cần gọi<br>`QueueRulesTest` khách quay lại đứng ngay sau người kế tiếp, kể cả khi người kế tiếp là ưu tiên |
| QT-12b | `ReceptionIT` khách bỏ về; phiếu bỏ qua tự đóng sau ca 30 phút; phiếu sót qua đêm vào danh sách cần gọi |
| QT-13 | `ReceptionIT` ưu tiên lên đầu hàng, phải khớp tuổi, có nhật ký<br>`QueueRulesTest` ưu tiên theo tuổi phải khớp ngày sinh |
| QT-14 | `ClinicalIT` phiếu đã khóa chỉ thêm bổ sung có lý do; đơn sai thì thay bằng đơn mới và báo bệnh nhân |
| QT-15 | `ClinicalIT` phiếu đã khóa chỉ thêm bổ sung có lý do; đơn sai thì thay bằng đơn mới và báo bệnh nhân<br>`ClinicalRulesTest` tối đa 30 ngày; đến 90 ngày phải xác nhận kê dài ngày |
| QT-15b | `ClinicalIT` trùng dị ứng thì chặn; có lý do thì kê được và vào nhật ký; khai thêm dị ứng sau khi lưu nháp vẫn bị chặn lúc hoàn tất<br>`ClinicalRulesTest` trùng dị ứng trong thuốc phối hợp, khác dấu, hoặc khai theo tên biệt dược |
| QT-15c | `DocumentsTest` tệp lưu ngoài web, khóa lạ không thoát khỏi thư mục<br>`ClinicalIT` chỉ nhận PDF, JPG, PNG theo nội dung, tối đa 10 tệp; sau khi khóa phải ghi lý do<br>`ClinicalRulesTest` nhận dạng tệp theo nội dung |
| QT-16 | `BillingIT` nháp khi tiếp đón, đổi theo chỉ định, chỉ tính phần đã thực hiện khi chốt<br>`BillingIT` dịch vụ trong gói hiện 0đ kèm chữ “trong gói”<br>`ClinicalIT` chỉ định phát sinh chốt giá, chỉ nhận dịch vụ cận lâm sàng, báo cho phiếu thu |
| QT-16b | `ClinicalIT` gói khám tự tạo chỉ định 0đ cho dịch vụ bên trong |
| QT-17 | `BillingIT` thu kết hợp tiền mặt và chuyển khoản, đủ thì mới Đã thu<br>`BillingIT` mã giao dịch dùng lại bị chặn và không để lại khoản thu dở dang<br>`BillingIT` 8 lần bấm thu cùng lúc không thu quá số phải trả; cùng khóa chống lặp chỉ thu một lần<br>`BillingRulesTest` trạng thái theo số đã thu; tổng bằng 0 là đã thu |
| QT-17b | `BillingIT` dịch vụ 0đ chốt là Đã thu, không cần giao dịch<br>`BillingRulesTest` trạng thái theo số đã thu; tổng bằng 0 là đã thu |
| QT-18 | `BillingIT` mỗi người một ca; lệch phải giải trình; còn phiếu chưa thu phải bàn giao; ca đóng rồi không thu được |
| QT-19 | `BillingIT` giảm giá phải duyệt; giảm hết thì phiếu thành Đã thu<br>`BillingIT` hoàn tiền phải duyệt, chỉ ghi sổ khi chi trong ca đang mở, không vượt số đã thu |
| QT-19b | `BillingIT` còn nợ hiện khi khách quay lại, đơn thuốc vẫn in được<br>`BillingRulesTest` trạng thái theo số đã thu; tổng bằng 0 là đã thu |
| QT-19c | `BillingIT` giảm giá phải duyệt; giảm hết thì phiếu thành Đã thu<br>`BillingIT` hoàn tiền phải duyệt, chỉ ghi sổ khi chi trong ca đang mở, không vượt số đã thu |
| QT-20 | `ClinicalIT` đề nghị tái khám nhắc trước 3 ngày một lần, đặt rồi hủy thì mở lại, quá 14 ngày thì hết hạn |
| QT-21 | `ReportIT` một đánh giá mỗi ca, sửa trong 24 giờ, viết trong 30 ngày, tên rút gọn<br>`ReportIT` quá 30 ngày thì không viết được nữa<br>`ReportIT` ẩn nội dung phải có lý do, nhưng sao vẫn tính vào trung bình<br>`ReportRulesTest` hạn viết 30 ngày, hạn sửa 24 giờ |
| QT-22 | `AccountIT` sai 5 lần thì khóa 15 phút, mật khẩu đúng cũng không vào được, rồi tự mở<br>`AccountIT` quên mật khẩu trả lời như nhau, liên kết dùng một lần trong 15 phút, đăng xuất mọi nơi<br>`LoginGuardTest` lần sai thứ 5 thì khóa đúng 15 phút rồi tự mở<br>`LoginGuardTest` sai rải rác quá 15 phút thì đếm lại từ đầu<br>`LoginGuardTest` hết khóa mà sai tiếp thì chỉ tính là lần đầu |
| QT-23 | `AccountIT` thư hỏng được thử lại sau 1, 5, 15 phút rồi mới bỏ<br>`BookingIT` nhắc 24 giờ đúng một lần, tính lại khi đổi giờ, lịch đặt sát ngày thì không nhắc<br>`BookingIT` đặt hộ khách không có email thì vào danh sách cần gọi; khách báo hủy thì hủy lịch |
| QT-24 | `ScheduleIT` thêm ngày nghỉ vào ngày đã có ca thì các ca đó chuyển sang xử lý<br>`SharedTest` 23:59 giờ Việt Nam vẫn thuộc ngày hôm đó |
| QT-25 | `ScheduleIT` hủy xong thì xếp lại được ca khác cùng giờ |
| QT-26 | `ReceptionIT` bác sĩ nghỉ giữa ca, khách đang chờ được chuyển phòng, giữ giá và mốc thứ tự, ca đóng được |
| QT-27 | `BookingIT` giá chốt lúc đặt; giá đổi giữa chừng thì hỏi lại |
| QT-27b | `BookingIT` giá hiện ở màn hình đổi lịch luôn là giá máy chủ sẽ áp dụng, kể cả khi phòng khám vừa tăng giá hoặc hủy ca |
| QT-28 | `ClinicalIT` phiếu khám dở từ hôm trước vẫn hiện cho bác sĩ, hoàn tất được và quầy thu được tiền |
| QT-29 | `ClinicalIT` một đơn không có hai dòng cùng một thuốc |
| QT-30 | `BookingIT` dịch vụ vừa ngừng nhận khách thì không đặt mới được, nhưng lịch đã đặt vẫn đổi giờ được |
| QT-31 | `ScheduleIT` chỉ xếp ca cho bác sĩ đang làm việc, vào phòng đang dùng; phòng còn ca thì chưa ngừng dùng được |
| QT-A1 | `ScheduleIT` khóa bác sĩ còn ca thì phải xử lý ca trước<br>`ScheduleIT` tạo nhân viên thì gửi thư mời; gửi lại được khi chưa kích hoạt |
| QT-A2 | `ScheduleIT` đổi cấu hình có hiệu lực ngay, đọc lại đúng, có nhật ký<br>`ClinicSettingsTest` giá trị mặc định khớp các số in đậm trong SRS mục 4<br>`ClinicSettingsTest` cấu hình sai bị từ chối và chỉ rõ từng ô |
| QT-A3 | `ReportIT` doanh thu khớp ca thu ngân và phiếu thu, tính theo lúc thu<br>`ReportIT` lượt khám, tỷ lệ hủy và vắng; bác sĩ chỉ thấy số của mình<br>`ReportRulesTest` tuần bắt đầu thứ hai, tháng bắt đầu ngày 1, kỳ trống vẫn có mặt |
| QT-A4 | `ReportIT` chủ phòng khám tra nhật ký theo người, việc, đối tượng<br>`StartupIT` nhật ký không sửa, không xóa được |
| TD-01 | `PatientIT` lễ tân tìm theo số điện thoại, mã hồ sơ hoặc tên không dấu, không thấy tên chất dị ứng<br>`ReceptionIT` tra bằng QR, mã hẹn hoặc số điện thoại; tiếp đón cấp số một lần |
| TD-02 | `ReceptionIT` vãng lai lấy khung trống gần nhất, kể cả khung đang chạy; hết khung thì chèn tối đa 4 |
| TD-03 | `BookingIT` đặt hộ khách không có email thì vào danh sách cần gọi; khách báo hủy thì hủy lịch |
| TD-04 | `ReceptionIT` đúng hẹn xếp theo giờ hẹn, trễ 16 phút xếp theo giờ đến |
| TD-05 | `BookingIT` đặt hộ khách không có email thì vào danh sách cần gọi; khách báo hủy thì hủy lịch<br>`BookingIT` hai lễ tân cùng gọi một khách, người bấm sau không ghi đè kết quả đã có |
| TD-06 | `ScheduleIT` báo trễ chỉ do lễ tân hoặc đúng bác sĩ của ca<br>`QueueRulesTest` bác sĩ báo trễ 20 phút thì khách đến sau 30 phút vẫn không bị tính trễ |
| TD-07 | `ReceptionIT` bác sĩ nghỉ giữa ca, khách đang chờ được chuyển phòng, giữ giá và mốc thứ tự, ca đóng được |
| TD-08 | `ReceptionIT` màn hình khu chờ chỉ có số; thẻ hẹn cho biết còn mấy người trước |
| TK-01 | `AccountIT` đăng ký, xác minh OTP thì có tài khoản, hồ sơ “Bản thân” và bằng chứng đồng ý<br>`AccountIT` OTP hết hạn sau 10 phút, sai 5 lần thì mã đúng cũng hỏng<br>`AccountIT` email và số điện thoại không trùng; người chưa xác minh không giữ chỗ |
| TK-02 | `AccountIT` đăng xuất và hết hạn làm mất hiệu lực phiên |
| TK-03 | `AccountIT` đổi mật khẩu cần đúng mật khẩu cũ và khác mật khẩu cũ |
| TK-04 | `AssistantIT` mỗi vai chỉ có công cụ của mình; mô hình cố gọi công cụ ngoài quyền thì không lấy được gì<br>`BillingIT` bệnh nhân chỉ xem phiếu thu của mình; bác sĩ không vào được phần thu phí<br>`BookingIT` lịch của người khác trả về như không tồn tại<br>`PatientIT` hồ sơ của người khác trả về như không tồn tại; sai vai trò bị từ chối<br>`AccountHttpIT` chưa đăng nhập 401, sai vai trò 403, lỗi có mã ổn định<br>`AssistantHttpIT` chỉ chủ phòng khám thử được kết nối AI<br>`PermissionMatrixIT` mỗi vai trò chỉ vào được khu của mình trên mọi đường dẫn |
| TK-05 | `AccountIT` chủ phòng khám đầu tiên chỉ được tạo một lần |
| TL-01 | `GeminiChatModelTest` gọi công cụ hai vòng, chữ ký suy luận và mã lời gọi được gửi trả nguyên vẹn<br>`AssistantIT` mô hình gọi công cụ, thẻ giờ trống dựng từ lịch thật và bấm vào là mở đúng bước đặt lịch<br>`AssistantHttpIT` khách chưa đăng nhập hỏi được; không cấu hình khóa thì vẫn trả lời bằng bộ quy tắc<br>`AssistantRulesTest` gợi ý đúng chuyên khoa từ lời kể, trẻ em vào khoa Nhi |
| TL-02 | `GeminiChatModelTest` khóa chỉ nằm trong header, không có trong địa chỉ hay thông báo lỗi<br>`AssistantIT` tên, số điện thoại, mã hẹn và chẩn đoán không bao giờ tới mô hình; thẻ của người dùng vẫn đủ<br>`AssistantIT` mỗi vai chỉ có công cụ của mình; mô hình cố gọi công cụ ngoài quyền thì không lấy được gì<br>`AssistantIT` nhân viên hỏi tình hình hôm nay thì chỉ nhận con số, không có tên người bệnh<br>`AssistantRulesTest` họ tên, số điện thoại, email, số giấy tờ và mã hồ sơ bị che trước khi gửi ra ngoài |
| TL-03 | `AssistantIT` dấu hiệu nguy hiểm thì hướng dẫn gọi 115 ngay, không hỏi mô hình<br>`AssistantRulesTest` dấu hiệu nguy hiểm được nhận ra, có dấu hay không dấu<br>`AssistantRulesTest` câu bình thường không bị nhầm thành nguy hiểm<br>`AssistantRulesTest` ý định tự làm hại mình được xử lý riêng |
| TL-04 | `AssistantIT` AI bịa giờ, bịa giá hoặc khuyên liều thuốc thì câu đó bị bỏ, bộ quy tắc trả lời thay<br>`AssistantRulesTest` giờ và giá AI tự nghĩ ra bị phát hiện; viết khác dạng mà đúng số thì chấp nhận |
| TL-05 | `GeminiChatModelTest` bị từ chối thì nghỉ một lúc, không bắt người dùng chờ lại; bấm thử lại thì gọi ngay<br>`GeminiChatModelTest` câu trả lời bị chặn, trống hoặc hỏng định dạng đều báo không dùng được<br>`AssistantIT` mô hình đầu hỏng thì sang mô hình sau; hỏng hết hoặc chưa có khóa thì bộ quy tắc trả lời<br>`AssistantIT` hết hạn mức ngày thì ngừng gọi AI nhưng vẫn trả lời; một người hỏi dồn dập thì bị chặn<br>`AssistantIT` bộ quy tắc trả lời được mọi loại câu hỏi thường gặp mà không cần AI<br>`AssistantIT` chủ phòng khám thử kết nối, thấy rõ mô hình nào hỏng và vì sao<br>`AssistantHttpIT` khách chưa đăng nhập hỏi được; không cấu hình khóa thì vẫn trả lời bằng bộ quy tắc<br>`AssistantHttpIT` chỉ chủ phòng khám thử được kết nối AI<br>`AssistantRulesTest` bộ quy tắc hiểu ý câu hỏi<br>`AssistantRulesTest` hiểu ngày nói theo kiểu thường ngày<br>`AssistantRulesTest` nhận ra bác sĩ được gọi tên<br>`AssistantRulesTest` buổi trong ngày |
| TP-01 | `BillingIT` nháp khi tiếp đón, đổi theo chỉ định, chỉ tính phần đã thực hiện khi chốt |
| TP-02 | `BillingIT` thu kết hợp tiền mặt và chuyển khoản, đủ thì mới Đã thu<br>`BillingRulesTest` mã kiểm tra CRC đúng chuẩn CCITT-FALSE<br>`BillingRulesTest` chuỗi VietQR chứa đúng ngân hàng, tài khoản, số tiền, mã phiếu |
| TP-03 | `DocumentsTest` biên lai ghi rõ bản sao và không thay hóa đơn điện tử<br>`BillingIT` biên lai đánh số tăng dần theo năm, in lại ghi Bản sao |
| TP-04 | `BillingIT` mỗi người một ca; lệch phải giải trình; còn phiếu chưa thu phải bàn giao; ca đóng rồi không thu được |
| TP-05 | `BillingIT` giảm giá phải duyệt; giảm hết thì phiếu thành Đã thu<br>`BillingIT` hoàn tiền phải duyệt, chỉ ghi sổ khi chi trong ca đang mở, không vượt số đã thu |

Chưa có kiểm thử máy chủ mang mã riêng (0): không còn.
