# ADR-0004. Định danh 13 ký tự do ứng dụng sinh

Ban đầu SDS dùng hai khóa: BIGINT nội bộ và `public_id` cho API. Hai khóa nghĩa là mọi truy vấn phải đổi qua lại, dễ lộ nhầm khóa nội bộ.

Chọn một khóa duy nhất: 41 bit thời gian và 22 bit ngẫu nhiên, viết bằng bảng chữ Crockford base32 thành 13 ký tự. Khóa tăng dần theo thời gian nên chỉ mục InnoDB không bị phân mảnh, và biết trước khi ghi nên không cần đọc lại khóa sinh tự động. Khóa không phải bí mật: quyền luôn kiểm tra bằng chủ sở hữu.
