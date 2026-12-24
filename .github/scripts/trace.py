"""Dựng docs/TRUY-VET.md từ các mã QT, TK, HS… nằm trong @DisplayName. Chạy với --check để chỉ kiểm tra."""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
DOC = ROOT / "docs/TRUY-VET.md"
CODE = re.compile(r"\b(?:QT-A?\d+[a-z]?|(?:TK|HS|DM|CT|LH|TD|KB|TP|DG|TL)-\d+)\b")

found = {}
for f in sorted(ROOT.glob("server/*/src/test/**/*.java")):
    for name in re.findall(r'@DisplayName\("((?:[^"\\]|\\.)*)"\)', f.read_text(encoding="utf-8")):
        head, _, title = name.partition(":")
        for code in CODE.findall(head):
            found.setdefault(code, []).append((f.stem, title.strip()))

srs = (ROOT / "docs/SRS.md").read_text(encoding="utf-8")
wanted = {c for c in re.findall(r"^\| (\S+) \|", srs, re.M) if CODE.fullmatch(c)}
key = lambda c: (re.sub(r"\d.*", "", c), int(re.search(r"\d+", c).group()), c)

intro = DOC.read_text(encoding="utf-8").split("\n| Mã |")[0].rstrip()
rows = [f"| {c} | {'<br>'.join(f'`{t}` {n}' for t, n in found[c])} |" for c in sorted(found, key=key)]
missing = sorted(wanted - found.keys(), key=key)
text = f"{intro}\n\n| Mã | Kiểm thử |\n| --- | --- |\n" + "\n".join(rows) + f"\n\nChưa có kiểm thử máy chủ mang mã riêng ({len(missing)}): {', '.join(missing) or 'không còn'}.\n"

if "--check" in sys.argv:
    if DOC.read_text(encoding="utf-8") != text:
        sys.exit("docs/TRUY-VET.md đã cũ. Chạy: python3 .github/scripts/trace.py")
else:
    DOC.write_text(text, encoding="utf-8")
    print(f"{len(found)} mã có kiểm thử, còn thiếu {len(missing)}")
