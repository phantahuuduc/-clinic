#!/usr/bin/env bash
# Sao lưu cơ sở dữ liệu và tệp y tế vào thư mục cho trước, giữ 14 ngày. Đặt lịch hằng ngày:
#   15 2 * * * /opt/song-tu/deploy/sao-luu.sh /mnt/sao-luu
# Thư mục đích nên nằm trên máy khác. Bản sao chứa dữ liệu sức khỏe: chỉ người quản trị được đọc.
set -euo pipefail
target="${1:?Cách dùng: sao-luu.sh <thư mục đích>}"
cd "$(dirname "$0")"
umask 077
mkdir -p "$target"
stamp="$(date -u +%Y%m%d-%H%M%S)"
dump="$target/songtu-$stamp.sql.gz"
files="$target/songtu-$stamp.files.tar.gz"
docker compose exec -T db sh -c 'exec mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --triggers --no-tablespaces --set-gtid-purged=OFF songtu' | gzip > "$dump.part"
# Bản chép dở không có dòng kết thúc của mysqldump.
gzip -dc "$dump.part" | tail -n 1 | grep -q 'Dump completed' || { echo "Sao lưu hỏng, xem $dump.part" >&2; exit 1; }
mv "$dump.part" "$dump"
docker compose exec -T app tar -C /data/files -czf - . > "$files"
find "$target" -maxdepth 1 -name 'songtu-*.gz' -mtime +14 -delete
echo "Đã sao lưu $dump và $files"
