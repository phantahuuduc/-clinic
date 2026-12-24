#!/usr/bin/env bash
# Phục hồi từ bản sao lưu. GHI ĐÈ toàn bộ dữ liệu hiện có, nên hỏi lại trước khi làm.
#   phuc-hoi.sh /mnt/sao-luu/songtu-20270104-021500.sql.gz
set -euo pipefail
dump="${1:?Cách dùng: phuc-hoi.sh <tệp .sql.gz>}"
files="${dump%.sql.gz}.files.tar.gz"
[ -f "$dump" ] && [ -f "$files" ] || { echo "Thiếu $dump hoặc $files" >&2; exit 1; }
if [ "${XAC_NHAN:-}" != "co" ]; then
  read -r -p "Dữ liệu hiện có sẽ bị thay bằng bản $(basename "$dump"). Gõ 'co' để tiếp tục: " answer
  [ "$answer" = "co" ] || exit 1
fi
cd "$(dirname "$0")"
docker compose stop web app
docker compose exec -T db sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "DROP DATABASE songtu; CREATE DATABASE songtu CHARACTER SET utf8mb4"'
gzip -dc "$dump" | docker compose exec -T db sh -c 'exec mysql -uroot -p"$MYSQL_ROOT_PASSWORD" songtu'
docker compose run --rm --no-deps -T --entrypoint sh app -c 'tar -C /data/files -xzf -' < "$files"
docker compose up -d --wait
echo "Đã phục hồi. Đăng nhập và mở thử một bệnh án có tệp kết quả."
