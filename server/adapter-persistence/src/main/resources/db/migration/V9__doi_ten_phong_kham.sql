-- Phòng khám đổi tên. Chỉ sửa khi cấu hình đã lưu còn mang đúng tên cũ; chưa lưu lần nào thì đã dùng tên mới trong mã.
UPDATE settings
SET value = REPLACE(REPLACE(REPLACE(value, 'Phòng khám Song Tử', 'Phòng khám tư nhân'), 'PHONG KHAM SONG TU', 'PHONG KHAM TU NHAN'), 'lienhe@songtu.example', 'lienhe@phongkham.example')
WHERE name = 'clinic';
