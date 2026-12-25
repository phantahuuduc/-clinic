# Mô hình 3D phòng khám

Nguồn của `web/public/model` và `web/public/img`. Chỉ cần chạy lại khi muốn đổi nội thất.

| Bước | Lệnh | Ra gì |
| --- | --- | --- |
| 1. Biển hiệu, tranh treo | `node signs.mjs` (cần `playwright`) | `tex/*.png` |
| 2. Vân gỗ, vải, sàn | `python tex.py` | `tex/*.jpg` |
| 3. Dựng cảnh, nướng ánh sáng | `python bake.py 40` (cần `bpy` 4 trở lên) | `/tmp/clinic.glb`, `/tmp/lm_*.npy` |
| 4. Khử nhiễu, nén | `python pack.py` (cần `oidn`, `opencv-python`, `@gltf-transform/cli`) | `web/public/model` |
| 5. Ảnh tĩnh | `python stills.py 72 hero desk wait room1` | `/tmp/s-*.png` |

Toàn bộ nội thất dựng bằng mã trong `scene.py`, vân bề mặt sinh bằng mã trong `tex.py`, không dùng mô hình tải về.

Chỉ đổi biển tên: thay `tex/brand.png` rồi chạy `python3 thay-bien.py`, không phải nướng lại ánh sáng. Sàn gạch bông do `web/src/home/walk3d.ts` lát lúc hiển thị.
