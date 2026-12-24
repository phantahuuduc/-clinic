#!/usr/bin/env bash
# Tạo deploy/.env với các bí mật ngẫu nhiên. Không ghi đè tệp đã có.
# Có sẵn biến GEMINI_API_KEY thì ghi khóa đó vào .env, kể cả khi tệp đã có: GEMINI_API_KEY='…' deploy/tao-bi-mat.sh
set -euo pipefail
cd "$(dirname "$0")"
hex() { openssl rand -hex "$1"; }
umask 077
if [ -e .env ]; then
  echo "deploy/.env đã có, giữ nguyên các bí mật."
else
  sed -e "s|^DB_PASSWORD=.*|DB_PASSWORD=$(hex 16)|" -e "s|^DB_ROOT_PASSWORD=.*|DB_ROOT_PASSWORD=$(hex 16)|" -e "s|^JWT_SECRET=.*|JWT_SECRET=$(hex 32)|" \
    -e "s|^FIELD_KEY=.*|FIELD_KEY=$(openssl rand -base64 32)|" -e "s|^DEMO=.*|DEMO=${DEMO:-false}|" .env.example > .env
  echo "Đã tạo deploy/.env. Cất một bản FIELD_KEY ngoài máy chủ."
fi
if [ -n "${GEMINI_API_KEY:-}" ]; then
  # Qua tệp tạm, không qua tham số lệnh, để khóa không hiện trong danh sách tiến trình.
  { grep -v '^GEMINI_API_KEY=' .env || true; printf 'GEMINI_API_KEY=%s\n' "$GEMINI_API_KEY"; } > .env.tmp
  mv .env.tmp .env
  echo "Đã ghi khóa Gemini vào deploy/.env. Chạy lại docker compose để dùng."
fi
