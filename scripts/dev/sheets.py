"""Puts the pictures of a test run on a few sheets and writes them into the log as text, for chats that can read logs but not download files.
Usage: sheets.py <folder> <name>. Reading them back: sheets.py --read <log file> <folder>."""
import base64, glob, os, re, sys
from pathlib import Path


def read(log, out):
    Path(out).mkdir(parents=True, exist_ok=True)
    parts = {}
    for l in open(log, errors="replace"):
        m = re.search(r"@@SHEET ([\w.-]+) (\d+) ([A-Za-z0-9+/=]+)", l)
        if m:
            parts.setdefault(m[1], {})[int(m[2])] = m[3]
    for name, p in parts.items():
        Path(out, name).write_bytes(base64.b64decode("".join(p[i] for i in sorted(p))))
    print(len(parts), "sheets")


if sys.argv[1] == "--read":
    sys.exit(read(*sys.argv[2:4]))

from PIL import Image, ImageDraw, ImageStat

src, name = sys.argv[1:3]
files = sorted(f for f in glob.glob(src + "/**/*.png", recursive=True))
w, h, cols, n = 480, 290, 4, 16
print(len(files), "pictures")
for i in range(0, len(files), n):
    sheet = Image.new("RGB", (cols * w, 4 * (h + 16)), "#333")
    draw = ImageDraw.Draw(sheet)
    for j, f in enumerate(files[i:i + n]):
        im = Image.open(f).convert("RGB")
        if max(ImageStat.Stat(im.resize((64, 64))).stddev) < 3:
            print("one color:", os.path.basename(f), im.getpixel((9, 9)))
        im.thumbnail((w - 4, h))
        x, y = j % cols * w, j // cols * (h + 16)
        sheet.paste(im, (x, y + 14))
        draw.text((x + 2, y + 1), os.path.basename(f)[-70:], fill="white")
    out = f"/tmp/sheet-{i}.jpg"
    sheet.save(out, quality=80)
    text = base64.b64encode(open(out, "rb").read()).decode()
    for k in range(0, len(text), 8000):
        print(f"@@SHEET {name}-{i // n:02d}.jpg {k // 8000} {text[k:k + 8000]}")
