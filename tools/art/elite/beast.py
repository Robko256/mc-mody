"""Kresby Vládcu svorky vo svete: stopa labky, vlna revu a kraj divočiny. Tvory a obrázky do okna robí vox/beast.mjs a vox/beast_icons.sh."""
import math, pathlib
from PIL import Image, ImageDraw
FX = pathlib.Path(__file__).resolve().parents[3] / 'elite/src/main/resources/assets/realms_elite/textures/beast'; FX.mkdir(exist_ok=True)
E, I, Y = (255, 122, 34), (239, 226, 198), (255, 196, 120)
p = Image.new('RGBA', (16, 16)); d = ImageDraw.Draw(p)
d.rectangle((5, 8, 10, 12), fill=(*E, 255)); d.rectangle((4, 9, 11, 11), fill=(*E, 255)); d.rectangle((6, 8, 8, 9), fill=(*Y, 255))
for x, y in ((2, 5), (5, 2), (9, 2), (12, 5)): d.rectangle((x, y, x + 1, y + 2), fill=(*E, 255)); d.point((x, y - 1), fill=(*I, 255))
p.save(FX / 'print.png')
w = Image.new('RGBA', (32, 32))
for x in range(32):
    # Okraj vlny je rozstrapkaný ako srsť, každý ôsmy chlp je dlhý ako pazúr.
    tall = 13 + 6 * math.sin(x * 2.1) + (12 if x % 8 == 3 else 0)
    for y in range(32):
        k = (31 - y) / max(1, tall)
        if k < 1: w.putpixel((x, y), (*(I if x % 8 == 3 else Y if y > 28 else E), int(round((1 - k) ** 1.3 * 7) / 7 * 255)))
w.save(FX / 'wave.png')
e = Image.new('RGBA', (32, 32))
for x in range(32):
    for y in range(32): e.putpixel((x, y), (*E, int(round((y / 31) ** 1.7 * 6) / 6 * 200)))
d = ImageDraw.Draw(e)
for k in range(3): d.line((6 + k * 7, 8 + k, 10 + k * 7, 26 - k), fill=(*I, 230), width=2)
e.save(FX / 'edge.png')
