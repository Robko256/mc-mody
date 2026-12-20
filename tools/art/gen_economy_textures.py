"""Procedurálne vygeneruje originálne textúry REALMS Economy (míľnik 1): mince, pokladňu CB a GUI.

Deterministické (pevný seed) – kedykoľvek reprodukovateľné a revidovateľné v PR. Žiadne cudzie aktíva.
Štýl: .claude/skills/realms-vizualny-styl (stredovek/renesancia, 16 texelov na blok, bez gradientov).

Použitie: python3 -I tools/art/gen_economy_textures.py <koreň repozitára>
Výstup: art/economy/*.png a kópie v economy/src/main/resources/assets/realms_economy/textures/.
"""
import random
import shutil
import sys
from pathlib import Path

from PIL import Image

# Paleta REALMS
OAK = [(74, 47, 28), (86, 56, 33), (98, 64, 38)]
OAK_DARK = (54, 33, 19)
OAK_LIGHT = [(112, 74, 44), (124, 84, 50), (104, 68, 40)]
IRON = [(72, 74, 80), (92, 95, 102), (112, 116, 124)]
IRON_DARK = (44, 45, 50)
BRASS = [(140, 100, 38), (176, 132, 52), (212, 168, 74)]
BRASS_HI = (236, 204, 120)
PARCH = [(232, 217, 176), (224, 207, 162), (238, 225, 190)]
PARCH_DARK = (196, 174, 128)
BORDO = [(110, 36, 48), (92, 28, 40), (126, 46, 58)]
BLUE = (46, 63, 110)

COINS = {
    # názov: (tmavá, stredná, svetlá, odlesk, polomer, znak)
    "copper_coin": ((110, 58, 30), (160, 88, 46), (196, 118, 66), (232, 168, 112), 5.0, "bar"),
    "silver_coin": ((104, 108, 118), (156, 162, 172), (198, 204, 212), (240, 244, 248), 5.5, "cross"),
    "gold_coin": ((150, 104, 24), (204, 156, 44), (234, 194, 78), (252, 236, 156), 6.0, "crown"),
}


def put(px, x, y, c):
    px[x, y] = tuple(c[:3]) + ((c[3],) if len(c) == 4 else (255,))


def coin(name, dark, mid, light, hi, r, mark):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            d = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if d <= r + 0.5:
                rim = d > r - 1.0
                lit = (x - cx) + (y - cy) < 0  # svetlo zhora-zľava
                if rim:
                    put(px, x, y, light if lit else dark)
                else:
                    put(px, x, y, mid)
    # Raz (znak) – vyrazený: tmavá línia + svetlá hrana pod ňou.
    cxi, cyi = 7, 7
    if mark == "bar":
        pts = [(cxi, cyi - 2), (cxi, cyi - 1), (cxi, cyi), (cxi, cyi + 1), (cxi + 1, cyi - 2), (cxi + 1, cyi + 1)]
    elif mark == "cross":
        pts = [(cxi, cyi - 2), (cxi, cyi - 1), (cxi, cyi), (cxi, cyi + 1), (cxi, cyi + 2),
               (cxi - 2, cyi), (cxi - 1, cyi), (cxi + 1, cyi), (cxi + 2, cyi)]
    else:  # koruna
        pts = [(cxi - 2, cyi - 2), (cxi, cyi - 2), (cxi + 2, cyi - 2),
               (cxi - 2, cyi - 1), (cxi - 1, cyi - 1), (cxi, cyi - 1), (cxi + 1, cyi - 1), (cxi + 2, cyi - 1),
               (cxi - 2, cyi), (cxi - 1, cyi), (cxi, cyi), (cxi + 1, cyi), (cxi + 2, cyi),
               (cxi - 2, cyi + 2), (cxi - 1, cyi + 2), (cxi, cyi + 2), (cxi + 1, cyi + 2), (cxi + 2, cyi + 2)]
    for (x, y) in pts:
        put(px, x, y, dark)
        if (x + 1, y + 1) not in pts and 0 <= x + 1 < 16 and 0 <= y + 1 < 16 and px[x + 1, y + 1][3]:
            put(px, x + 1, y + 1, light)
    # Odlesk vľavo hore.
    put(px, 5, 4, hi)
    put(px, 4, 5, hi)
    return img


def counter_atlas(rng):
    """32×32 atlas pokladne CB. Oblasti (px): A predok skrinky 0,0–16,10; B bok 16,0–30,10;
    C doska stola 0,10–16,25; D mosadz 16,10–24,18; E železo 24,10–32,18; F mreža 16,18–28,23;
    G kniha 16,24–24,32; H znak CB 0,25–6,29."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    px = img.load()

    # A – predná stena skrinky: rám z tmavého dubu, dva zapustené panely, železné kovanie v rohoch.
    for y in range(0, 10):
        for x in range(0, 16):
            c = OAK[rng.randint(0, 2)]
            if rng.random() < 0.1:
                c = OAK_DARK
            put(px, x, y, c)
    for (x0, x1) in ((2, 7), (9, 14)):
        for y in range(2, 8):
            for x in range(x0, x1):
                put(px, x, y, OAK_LIGHT[rng.randint(0, 2)])
        for x in range(x0, x1):
            put(px, x, 2, OAK_DARK)  # tieň hornej hrany panelu
        for y in range(2, 8):
            put(px, x0, y, OAK_DARK)
    for (x, y) in ((0, 0), (15, 0), (0, 9), (15, 9), (1, 0), (14, 0), (0, 1), (15, 1)):
        put(px, x, y, IRON[1])
    for x in range(16):
        put(px, x, 9, OAK_DARK)

    # B – bok skrinky: zvislé dosky.
    for y in range(0, 10):
        for x in range(16, 30):
            plank = (x - 16) // 4
            c = OAK[(plank + rng.randint(0, 1)) % 3]
            if (x - 16) % 4 == 3:
                c = OAK_DARK
            put(px, x, y, c)
        put(px, 16, y, IRON[0])
        put(px, 29, y, IRON[0])

    # C – doska stola: svetlejší dub, vodorovné dosky.
    for y in range(10, 25):
        for x in range(0, 16):
            c = OAK_LIGHT[((y - 10) // 3 + rng.randint(0, 1)) % 3]
            if (y - 10) % 3 == 2:
                c = OAK[0]
            if rng.random() < 0.06:
                c = OAK[1]
            put(px, x, y, c)

    # D – mosadz, E – kované železo (s nitmi).
    for y in range(10, 18):
        for x in range(16, 24):
            c = BRASS[1 + rng.randint(0, 1)] if (x - 16) + (y - 10) < 8 else BRASS[rng.randint(0, 1)]
            put(px, x, y, c)
        for x in range(24, 32):
            put(px, x, y, IRON[rng.randint(0, 2)])
    for (x, y) in ((25, 11), (30, 11), (25, 16), (30, 16)):
        put(px, x, y, (150, 154, 162))

    # F – mosadzná mreža okienka (priehľadné medzery = cutout).
    for y in range(18, 23):
        for x in range(16, 28):
            solid = y in (18, 22) or (x - 16) % 3 == 0
            if solid:
                put(px, x, y, BRASS_HI if y == 18 else BRASS[1 if (x - 16) % 3 == 0 else 2])

    # G – účtovná kniha: bordová väzba, pergamenová ořízka.
    for y in range(24, 32):
        for x in range(16, 24):
            c = BORDO[rng.randint(0, 2)]
            if x in (16, 23) or y in (24, 31):
                c = BORDO[1]
            put(px, x, y, c)
    for y in range(28, 32):
        for x in range(16, 24):
            put(px, x, y, PARCH[rng.randint(0, 2)] if y < 31 else PARCH_DARK)
    put(px, 19, 26, BRASS[2])
    put(px, 20, 26, BRASS[2])

    # H – znak centrálnej banky: mosadzný štít s modrým poľom a zlatou mincou.
    for y in range(25, 29):
        for x in range(0, 6):
            edge = x in (0, 5) or y in (25, 28)
            put(px, x, y, BRASS[1] if edge else BLUE)
    put(px, 2, 26, BRASS_HI)
    put(px, 3, 26, BRASS_HI)
    put(px, 2, 27, BRASS[2])
    put(px, 3, 27, BRASS[2])

    # Výplň nepoužitých oblastí pergamenom (častice, bez priehľadných dier na netransparentných plochách).
    for y in range(25, 32):
        for x in range(6, 16):
            put(px, x, y, PARCH[rng.randint(0, 2)])
    for y in range(29, 32):
        for x in range(0, 6):
            put(px, x, y, PARCH[rng.randint(0, 2)])
    for y in range(0, 10):
        for x in range(30, 32):
            put(px, x, y, OAK[0])
    for y in range(18, 24):
        for x in range(28, 32):
            put(px, x, y, IRON[0])
    for y in range(23, 24):
        for x in range(16, 28):
            put(px, x, y, OAK[0])
    for y in range(24, 32):
        for x in range(24, 32):
            put(px, x, y, OAK[1])
    return img


def frame(px, x0, y0, w, h, fill, light, dark):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            put(px, x, y, fill)
    for x in range(x0, x0 + w):
        put(px, x, y0, dark)
        put(px, x, y0 + h - 1, light)
    for y in range(y0, y0 + h):
        put(px, x0, y, dark)
        put(px, x0 + w - 1, y, light)


def gui(rng):
    """256×256 GUI pokladne (využitá plocha 248×246): drevený rám, pergamen, karty a sloty."""
    W, H = 248, 246
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()
    for y in range(H):
        for x in range(W):
            border = x < 4 or y < 4 or x >= W - 4 or y >= H - 4
            if border:
                c = OAK[rng.randint(0, 2)]
                if x in (0, W - 1) or y in (0, H - 1):
                    c = OAK_DARK
                elif x in (3, W - 4) or y in (3, H - 4):
                    c = BRASS[1]
            else:
                c = PARCH[0] if rng.random() < 0.85 else PARCH[rng.randint(1, 2)]
            put(px, x, y, c)
    # Karta zostatku a oblasť vstupu.
    frame(px, 8, 15, 114, 40, PARCH[2], PARCH[2], PARCH_DARK)
    frame(px, 125, 15, 117, 40, PARCH[2], PARCH[2], PARCH_DARK)
    # Oddeľovacie linky (mosadz).
    for x in range(8, W - 8):
        put(px, x, 56, BRASS[0])
        put(px, x, 85, BRASS[0])
        put(px, x, 160, BRASS[0])
    for y in range(88, 158):
        put(px, 153, y, BRASS[0])
    # Vstupný slot (pozícia predmetu 130,18 → rám 129,17).
    slot(px, 129, 17)
    # Inventár hráča (predmety od 44,164; hotbar 44,222).
    for row in range(3):
        for col in range(9):
            slot(px, 43 + col * 18, 163 + row * 18)
    for col in range(9):
        slot(px, 43 + col * 18, 221)
    # Pečať CB vľavo dole v rohu karty zostatku.
    for (x, y) in ((114, 46), (115, 46), (113, 47), (116, 47), (113, 48), (116, 48), (114, 49), (115, 49)):
        put(px, x, y, BORDO[0])
    put(px, 114, 47, BORDO[2]); put(px, 115, 48, BORDO[2]); put(px, 115, 47, BORDO[1]); put(px, 114, 48, BORDO[1])
    return img


def slot(px, x0, y0):
    frame(px, x0, y0, 18, 18, (139, 120, 90), (250, 240, 214), (74, 58, 40))


def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
    art = root / "art/economy"
    assets = root / "economy/src/main/resources/assets/realms_economy/textures"
    art.mkdir(parents=True, exist_ok=True)
    rng = random.Random(20261220)
    outputs = {}
    for name, spec in COINS.items():
        outputs[f"{name}.png"] = (coin(name, *spec), "item")
    outputs["central_bank_counter.png"] = (counter_atlas(rng), "block")
    outputs["central_bank_counter_gui.png"] = (gui(rng), "gui")
    for fname, (img, folder) in outputs.items():
        img.save(art / fname)
        target = assets / folder
        target.mkdir(parents=True, exist_ok=True)
        dest = target / ("central_bank_counter.png" if folder == "gui" else fname)
        shutil.copyfile(art / fname, dest)
        print(f"{fname} -> {dest.relative_to(root)}")


if __name__ == "__main__":
    main()
