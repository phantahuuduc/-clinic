#!/usr/bin/env bash
# Tạo deploy/.env với các bí mật ngẫu nhiên. Không ghi đè tệp đã có.
set -euo pipefail
cd "$(dirname "$0")"
[ -e .env ] && { echo "deploy/.env đã có, giữ nguyên."; exit 0; }
hex() { openssl rand -hex "$1"; }
umask 077
sed -e "s|^DB_PASSWORD=.*|DB_PASSWORD=$(hex 16)|" -e "s|^DB_ROOT_PASSWORD=.*|DB_ROOT_PASSWORD=$(hex 16)|" -e "s|^JWT_SECRET=.*|JWT_SECRET=$(hex 32)|" \
  -e "s|^FIELD_KEY=.*|FIELD_KEY=$(openssl rand -base64 32)|" -e "s|^DEMO=.*|DEMO=${DEMO:-false}|" .env.example > .env
echo "Đã tạo deploy/.env. Cất một bản FIELD_KEY ngoài máy chủ."
