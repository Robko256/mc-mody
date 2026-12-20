"""Procedurálne vygeneruje 32×32 PNG textúru skúšobnej pokladničky (REALMS štýl: tmavý dub, kované železo, mosadz).

Deterministické (pevný seed), aby sa textúra dala kedykoľvek reprodukovať a revidovať v PR.
Použitie: python3 tools/art/gen_dev_strongbox_texture.py <výstup.png>
"""
import random
import sys

from PIL import Image

# Paleta REALMS (zdroj: .claude/skills/realms-visual-style)
WOOD = [(74, 47, 28), (86, 56, 33), (98, 64, 38), (66, 41, 24)]
WOOD_GRAIN = (54, 33, 19)
IRON = [(72, 74, 80), (92, 95, 102), (112, 116, 124)]
IRON_DARK = (44, 45, 50)
BRASS = [(176, 132, 52), (212, 168, 74), (140, 100, 38)]
RIVET = (150, 154, 162)

rng = random.Random(20261220)
img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
px = img.load()


def wood(x0, y0, w, h, vertical=False):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            plank = (x - x0) // 4 if vertical else (y - y0) // 3
            base = WOOD[(plank + rng.randint(0, 1)) % len(WOOD)]
            if rng.random() < 0.12:
                base = WOOD_GRAIN
            px[x, y] = base + (255,)
        # okraje dosiek
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            if (not vertical and (y - y0) % 3 == 2) or (vertical and (x - x0) % 4 == 3):
                r, g, b, a = px[x, y]
                px[x, y] = (int(r * 0.8), int(g * 0.8), int(b * 0.8), a)


def iron_frame(x0, y0, w, h, band_rows=()):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            edge = x in (x0, x0 + w - 1) or y in (y0, y0 + h - 1)
            if edge or (y - y0) in band_rows:
                px[x, y] = IRON[rng.randint(0, 2)] + (255,)
    for (x, y) in [(x0, y0), (x0 + w - 1, y0), (x0, y0 + h - 1), (x0 + w - 1, y0 + h - 1)]:
        px[x, y] = IRON_DARK + (255,)
    for r in band_rows:
        for x in (x0 + 2, x0 + w - 3):
            px[x, y0 + r] = RIVET + (255,)


# predná a zadná strana 12×9 (pás veka na riadku 3)
for x0 in (0, 12):
    wood(x0, 0, 12, 9)
    iron_frame(x0, 0, 12, 9, band_rows=(3,))
# boky 10×9
for x0 in (0, 10):
    wood(x0, 9, 10, 9)
    iron_frame(x0, 9, 10, 9, band_rows=(3,))
# vrch a spodok 12×10
wood(0, 18, 12, 10, vertical=True)
iron_frame(0, 18, 12, 10, band_rows=(4, 5))
wood(12, 18, 12, 10, vertical=True)
iron_frame(12, 18, 12, 10)
# mosadzný zámok 2×3 + hrany 1×3
for y in range(0, 3):
    for x in range(24, 27):
        px[x, y] = BRASS[1 if x == 24 else 0] + (255,)
px[24, 1] = (30, 22, 10, 255)  # kľúčová dierka
px[25, 1] = BRASS[2] + (255,)
# nožičky 1×1 (tmavé železo)
for x in range(28, 32):
    for y in range(0, 2):
        px[x, y] = IRON_DARK + (255,)

img.save(sys.argv[1])
print("ok", img.size)
