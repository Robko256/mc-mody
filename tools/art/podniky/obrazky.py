#!/usr/bin/env python3
"""Obrázky do výberu budovy v registri firiem: vystrihne stavbu zo snímok „ext“ (`REVIEW_SCENE=budovy REVIEW_CITY=1 REVIEW_PICTURES=1 tools/review/capture.sh civilization sk_sk`) (`obrazky.py [priečinok so snímkami [len tieto budovy…]]`)."""
import sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[3]
SRC = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "civilization/build/review-captures/sk_sk"
OUT = ROOT / "economy/src/main/resources/assets/realms_economy/textures/gui/venue"
W, H = 528, 240

DATA = ROOT / "economy/src/main/resources/data/realms_economy/podniky"
OUT.mkdir(parents=True, exist_ok=True)
ids = [l.split()[0] for l in (DATA / "stavby.txt").read_text().splitlines()]
pictures = []
for venue in ids:
    if venue.startswith("burza"): continue               # nie je v ponuke firiem
    pictures += [venue] + [venue + "_finance"] * (DATA / f"{venue}_finance.txt").is_file()
for venue in pictures:
    if len(sys.argv) > 2 and venue not in sys.argv[2:]: continue
    im = Image.open(SRC / f"budovy_{venue}_ext.png").convert("RGB")
    im = im.crop((im.width // 5, 0, im.width * 4 // 5, im.height))      # okraje sú len tráva a nebo
    h = im.width * H // W                                # celá šírka, výška podľa rámčeka
    if h > im.height: raise SystemExit(f"{venue}: snímka je príliš nízka")
    # stred zvislo: riadky, kde je najviac hrán (budova), nie nebo a tráva
    g = im.convert("L").resize((160, 90))
    px = g.load()
    row = [sum(abs(px[x, y] - px[x - 1, y]) > 14 for x in range(1, 160)) for y in range(90)]
    first, last = next(y for y in range(90) if row[y] > 1), 89 - next(y for y in range(90) if row[89 - y] > 5)
    mid = (first + last + 1) / 2 * im.height / 90
    need = min(im.height, max(h, (last - first + 5) * im.height / 90))   # vysoké budovy sa zmestia celé, po stranách ostane nebo
    top = int(max(0, min(im.height - need, mid - need / 2)))
    part = im.crop((0, top, im.width, int(top + need)))
    k = H / part.height
    part = part.resize((round(part.width * k), H), Image.LANCZOS)
    out = Image.new("RGB", (W, H))
    if part.width >= W: out.paste(part.crop(((part.width - W) // 2, 0, (part.width + W) // 2, H)))
    else:
        out.paste(part.resize((W, H)).crop((0, 0, W, H)))
        side = (W - part.width) // 2
        out.paste(part.crop((0, 0, 2, H)).resize((side + 1, H)), (0, 0))
        out.paste(part.crop((part.width - 2, 0, part.width, H)).resize((W - side - part.width + 1, H)), (side + part.width - 1, 0))
        out.paste(part, (side, 0))
    out.quantize(200, dither=Image.Dither.FLOYDSTEINBERG).save(OUT / f"{venue}.png")
print(len(pictures), "obrázkov", sum(f.stat().st_size for f in OUT.iterdir()) // 1024, "kB")
