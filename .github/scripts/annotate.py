"""Rút các dòng lỗi quan trọng trong nhật ký Maven thành chú thích GitHub, để đọc lỗi ngay trên PR."""
import re
import sys

KEEP = re.compile(r"\[ERROR\]|^Caused by:|APPLICATION FAILED|^Description:|^Action:|Parameter \d+ of")
NOISE = re.compile(r"Re-run Maven|To see the full|For more information|^\[ERROR\]\s*$|surefire-reports|failsafe-reports|dump files|Time elapsed|failure threshold")

lines = [l.rstrip() for l in open(sys.argv[1], encoding="utf-8", errors="replace")]
picked = list(dict.fromkeys(l for l in lines if KEEP.search(l) and not NOISE.search(l)))
# GitHub giữ tối đa 10 chú thích mỗi bước, nên gộp thành từng khối.
for start in range(0, min(len(picked), 120), 15):
    block = "%0A".join(l[:400].replace("%", "%25") for l in picked[start:start + 15])
    print(f"::error title=Maven::{block}")
