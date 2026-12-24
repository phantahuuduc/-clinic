# ADR-0002. JdbcClient thay cho JPA

**Bối cảnh.** Những chỗ khó nhất đều cần câu lệnh rõ ràng: chiếm khung bằng `UPDATE … WHERE status = 'OPEN'` rồi đếm dòng, `FOR UPDATE SKIP LOCKED`, đổi trạng thái có điều kiện.

**Quyết định.** Dùng Spring `JdbcClient`, tự viết SQL, ánh xạ thẳng vào record.

**Cái giá.** Tự viết câu lệnh thêm, sửa. Đổi lại không có lazy loading, không có N+1 ngoài ý muốn, và lớp ánh xạ không lọt vào lõi.
