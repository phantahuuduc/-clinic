# Truy vết quy tắc tới kiểm thử

Tên kiểm thử mang mã quy tắc nên tìm được bằng `grep -r "QT-22" server/*/src/test`. Bảng này được dựng từ mã bằng `python3 .github/scripts/trace.py`, và CI kiểm tra nó khớp.

| Mã | Kiểm thử |
| --- | --- |
| HS-01 | `PatientIT` thêm con; trẻ từ 7 tuổi phải được hỏi ý kiến |
| HS-02 | `PatientIT` phân biệt chưa khai thác, không dị ứng và có dị ứng |
| HS-04 | `PatientIT` hồ sơ tạo tại quầy chỉ nối vào tài khoản bằng mã do khách tạo |
| QT-01 | `AccountIT` không đồng ý hoặc chưa đủ 18 tuổi thì không tạo được tài khoản<br>`PatientIT` thêm con; trẻ từ 7 tuổi phải được hỏi ý kiến<br>`PatientFormTest` mốc 18 tuổi và 7 tuổi<br>`PatientFormTest` hồ sơ trẻ em thiếu người giám hộ thì bị từ chối |
| QT-01b | `PatientIT` rút đồng ý rồi cấp lại, cả hai lần đều để lại bằng chứng |
| QT-02 | `PatientIT` tối đa 10 hồ sơ; trùng thì cảnh báo nhưng vẫn thêm được khi xác nhận<br>`PatientIT` hồ sơ tạo tại quầy chỉ nối vào tài khoản bằng mã do khách tạo |
| QT-22 | `AccountIT` sai 5 lần thì khóa 15 phút, mật khẩu đúng cũng không vào được, rồi tự mở<br>`AccountIT` quên mật khẩu trả lời như nhau, liên kết dùng một lần trong 15 phút, đăng xuất mọi nơi<br>`LoginGuardTest` lần sai thứ 5 thì khóa đúng 15 phút rồi tự mở<br>`LoginGuardTest` sai rải rác quá 15 phút thì đếm lại từ đầu<br>`LoginGuardTest` hết khóa mà sai tiếp thì chỉ tính là lần đầu |
| QT-23 | `AccountIT` thư hỏng được thử lại sau 1, 5, 15 phút rồi mới bỏ |
| QT-24 | `SharedTest` 23:59 giờ Việt Nam vẫn thuộc ngày hôm đó |
| QT-A2 | `ClinicSettingsTest` giá trị mặc định khớp các số in đậm trong SRS mục 4<br>`ClinicSettingsTest` cấu hình sai bị từ chối và chỉ rõ từng ô |
| QT-A4 | `StartupIT` nhật ký không sửa, không xóa được |
| TD-01 | `PatientIT` lễ tân tìm theo số điện thoại, mã hồ sơ hoặc tên không dấu, không thấy tên chất dị ứng |
| TK-01 | `AccountIT` đăng ký, xác minh OTP thì có tài khoản, hồ sơ “Bản thân” và bằng chứng đồng ý<br>`AccountIT` OTP hết hạn sau 10 phút, sai 5 lần thì mã đúng cũng hỏng<br>`AccountIT` email và số điện thoại không trùng; người chưa xác minh không giữ chỗ |
| TK-02 | `AccountIT` đăng xuất và hết hạn làm mất hiệu lực phiên |
| TK-03 | `AccountIT` đổi mật khẩu cần đúng mật khẩu cũ và khác mật khẩu cũ |
| TK-04 | `PatientIT` hồ sơ của người khác trả về như không tồn tại; sai vai trò bị từ chối<br>`AccountHttpIT` chưa đăng nhập 401, sai vai trò 403, lỗi có mã ổn định |
| TK-05 | `AccountIT` chủ phòng khám đầu tiên chỉ được tạo một lần |

Chưa có kiểm thử máy chủ mang mã riêng (66): CT-01, CT-02, CT-03, CT-04, DG-01, DM-01, DM-02, DM-03, HS-03, KB-01, KB-02, KB-03, KB-04, KB-05, KB-06, KB-07, LH-01, LH-02, LH-03, LH-04, LH-05, LH-06, LH-07, QT-03, QT-04, QT-05, QT-06, QT-07, QT-08, QT-09, QT-10, QT-11, QT-12, QT-12b, QT-13, QT-14, QT-15, QT-15b, QT-15c, QT-16, QT-16b, QT-17, QT-17b, QT-18, QT-19, QT-19b, QT-19c, QT-20, QT-21, QT-25, QT-26, QT-27, QT-A1, QT-A3, TD-02, TD-03, TD-04, TD-05, TD-06, TD-07, TD-08, TP-01, TP-02, TP-03, TP-04, TP-05.
