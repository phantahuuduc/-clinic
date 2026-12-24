#!/usr/bin/env bash
# Chặn khóa thật lọt vào kho mã công khai: khóa Google (AQ., AIza), khóa riêng, token GitHub.
set -euo pipefail
found=$(git grep -nIE 'AQ\.[A-Za-z0-9_-]{30,}|AIza[A-Za-z0-9_-]{30,}|gh[pousr]_[A-Za-z0-9]{30,}|BEGIN [A-Z ]*PRIVATE KEY' -- . ':!.github/scripts/no-secrets.sh' | cut -d: -f1,2 || true)
[ -z "$found" ] && { echo "Không có khóa nào trong kho mã."; exit 0; }
echo "Có vẻ là khóa thật ở:"; echo "$found"; exit 1
