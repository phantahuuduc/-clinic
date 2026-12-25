"""Thay ảnh biển tên trong clinic.glb mà không phải dựng lại cả cảnh bằng Blender. Chạy: python3 thay-bien.py"""
import io, json, pathlib, struct
from PIL import Image

HERE = pathlib.Path(__file__).parent
MODEL = HERE / "../../web/public/model"
glb = MODEL / "clinic.glb"
data = glb.read_bytes()
size = struct.unpack("<I", data[12:16])[0]
doc = json.loads(data[20:20 + size])
blob = data[20 + size + 8:]
image = next(i for i in doc["images"] if i["name"] == "brand")
old = Image.open(io.BytesIO(blob[(v := doc["bufferViews"][image["bufferView"]])["byteOffset"]:][:v["byteLength"]]))
out = io.BytesIO()
Image.open(HERE / "tex/brand.png").resize(old.size, Image.LANCZOS).save(out, "WEBP", quality=90)
parts, offset = [], 0
for i, view in enumerate(doc["bufferViews"]):
    raw = out.getvalue() if i == image["bufferView"] else blob[view.get("byteOffset", 0):][:view["byteLength"]]
    view["byteOffset"], view["byteLength"] = offset, len(raw)
    raw += b"\0" * (-len(raw) % 4)
    parts.append(raw)
    offset += len(raw)
doc["buffers"][0]["byteLength"] = offset
text = json.dumps(doc, separators=(",", ":"), ensure_ascii=False).encode()
text += b" " * (-len(text) % 4)
body = b"".join(parts)
glb.write_bytes(struct.pack("<4sII", b"glTF", 2, 28 + len(text) + len(body)) + struct.pack("<I4s", len(text), b"JSON") + text + struct.pack("<I4s", len(body), b"BIN\0") + body)
info = json.loads((MODEL / "info.json").read_text())
info["bytes"]["clinic.glb"] = glb.stat().st_size
(MODEL / "info.json").write_text(json.dumps(info))
print(old.size, glb.stat().st_size)
