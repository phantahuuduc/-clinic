# ADR-0001. Kiến trúc lục giác, chia mô-đun Maven

**Bối cảnh.** Nghiệp vụ có nhiều quy tắc phải kiểm thử kỹ (khung giờ, thứ tự gọi, tiền) và nhiều thứ bên ngoài có thể đổi (kho tệp, thư, nơi triển khai).

**Quyết định.** Lõi gồm `domain` và `application`, chỉ dùng JDK. Mọi thứ khác là bộ chuyển. Ranh giới là mô-đun Maven nên phụ thuộc sai chiều không biên dịch được, cộng thêm ArchUnit cho các luật trong cùng mô-đun.

**Cái giá.** Nhiều mô-đun hơn dự án ba lớp, phải viết phần ráp nối. Bù lại kiểm thử nghiệp vụ chạy trong vài giây, không cần Spring.
