#!/usr/bin/env python3
"""Vlastné celé bloky ľudského mesta (`korun_*`): vápenec, tehla, omietky, hrazdenie, škridla, okná, dvere, dlažba a drobnosti ulice.

Rovnaké tieňovanie a zápis ako gotická sada (bloky_oxford.py) a mod World. Každý kus je jeden celý blok: rozbije sa naraz.
Strecha `*_slope` (45°) a `*_steep_low` + `*_steep_high` (strmá, dva bloky na výšku) sa kladie a zatáča ako schody, len je hladká.
Použitie: python3 tools/art/civ/bloky_korun.py [nahlad.png]   (deterministické) → korun.txt, textúry, modely, stavy, preklady, korisť, značky
"""
import json, math, random, sys
from pathlib import Path
from PIL import Image
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_oxford as ox
from bloky_oxford import A, D, NS, TAGS, T, dump, ramp, slab, spots, state
ox.tx = tx = lambda n: f"{NS}:block/korun/{n}"
ox.model = model = lambda n, o: dump(A / f"models/block/korun/{n}.json", o)
reg, cube, axis, shapes, OUT, LANG = ox.reg, ox.cube, ox.axis, ox.shapes, ox.OUT, ox.LANG
SHEET = []
PLASTER = {"cream": ("efdfbd", "Krémová", "Cream"), "ochre": ("e2b46e", "Medová", "Honey"), "rose": ("d2917a", "Terakotová", "Terracotta"), "blue": ("9fbad0", "Modrá", "Blue"), "white": ("f0ebdf", "Biela", "White")}
P0 = {"s": ramp("cbb994"), "t": ramp("e2d5b8"), "u": ramp("94897d"), "b": ramp("a5533c"), "m": ramp("c9b498"), "w": ramp("56392a"), "i": ramp("a9794c"), "r": ramp("a04c38"), "k": ramp("6d4650"), "c": ramp("98908a"), "f": ramp("c4b79f"),
      "g": ramp("9cc3dc"), "q": ramp("f0cf8e"), "a": ramp("d3a03c"), "d": ramp("3c3a42"), "x": ramp("9f2c38"), "y": ramp("2f4a78"), "o": ramp("eee4cf"), "z": ramp("70613c"), "v": ramp("8e2f3a"), "e": ramp("fff0c4"), "p1": ramp("d8576a"), "p2": ramp("f0ede2"), "p3": ramp("e8b23e"),
      "xd": ramp("7c2430"), "yd": ramp("2d4468")}


def soft(pal):
    """Paleta s polovičným krokom odtieňa pre pokojné plochy: stred ostáva, svetlá a tiene sa priblížia."""
    base = P0[pal][3]; P0[pal + "~"] = [tuple(round(b + (c - b) * .45) for c, b in zip(q, base)) for q in P0[pal]]


def strokes(t, seed, n, box, pal, k=3):
    """Dlhé pokojné ťahy namiesto drobných čiarok."""
    r = random.Random(seed)
    for i in range(n):
        w = r.randint(4, 7); x, y = r.randint(box[0], max(box[0], box[2] - w)), r.randint(box[1], box[3])
        for a in range(w):
            if x + a <= box[2]: t(x + a, y, k + (1 if i % 2 else -1), pal + "~")


# ---------------------------------------------------------------- múry
def ashlar(i):
    """Vápencové kvádre: dva rady, spáry na hranách bloku len vodorovne, preto sa variant neopakuje do mriežky."""
    t = T("s", 3); r = random.Random(i + 3)
    for row, cuts in ((0, ((0, 9), (10, 15))), (8, ((-4, 4), (5, 11)))) if i % 2 == 0 else ((0, ((-3, 5), (6, 12))), (8, ((0, 7), (8, 15)))):
        for x0, x1 in cuts:
            w = x1 - x0 + 1; q = T("s", 3, w, 8); k = 3 + r.choice((0, 0, 0, -1)); slab(q, 0, 0, w - 1, 7, k); strokes(q, r.random(), 1, (1, 2, w - 2, 5), "s", k)
            for a in range(w):
                for b in range(8): t(x0 + a, row + b, q.g[b][a][1])
    return t


def rubble(i):
    """Podmurovka z lomového kameňa: veľké nerovnaké kusy v malte."""
    t = T("u", 1); r = random.Random(i * 7 + 1); body = [(2, 2), (8, 1), (13, 3), (4, 7), (10, 7), (15, 9), (1, 12), (7, 13), (12, 13)]; body = [(x + r.choice((0, 1)), y) for x, y in body]
    tone = [r.choice((3, 3, 2, 4)) for _ in body]
    for y in range(16):
        for x in range(16):
            q = sorted((max(abs(((x - a + 8) % 16) - 8), abs(((y - b + 8) % 16) - 8) * 1.35) + .25 * math.hypot(((x - a + 8) % 16) - 8, ((y - b + 8) % 16) - 8), n) for n, (a, b) in enumerate(body))
            n = q[0][1]; dx, dy = ((x - body[n][0] + 8) % 16) - 8, ((y - body[n][1] + 8) % 16) - 8
            t(x, y, 1 if q[1][0] - q[0][0] < .8 else tone[n] + (dx + dy < -2) - (dx + dy > 2))
    return t


def brick(i):
    t = T("m", 2); r = random.Random(i + 11)
    for row in range(4):
        for c in range(-1, 3):
            x0 = c * 8 + (row % 2) * 4; k = r.choice((3, 3, 3, 4, 2))
            for a in range(7):
                for y in range(3): t(x0 + a, row * 4 + y, k + (y == 0) - (y == 2), "b")
    return t


def plaster(pal, i):
    """Hladená omietka: takmer rovná plocha, pár ťahov hladidla; posledný variant má odpadnutý kút s tehlou."""
    t = T(pal, 3); r = random.Random(i * 5 + 2)
    for n in range((2, 3, 2, 2)[i]):
        x, y, w = r.randrange(16), r.randrange(1, 14), r.randint(5, 9); d = r.choice((1, -1))
        for a in range(w): t(x + a, y + (a > w // 2), 3 + d, pal + "~")
    if i == 3:
        q = brick(1)
        for y, (x0, x1) in enumerate(((5, 8), (3, 10), (2, 11), (2, 12), (3, 12), (4, 10), (6, 9)), 5):
            for x in range(x0, x1 + 1): t(x, y, q.g[y][x][1] - (y == 5), q.g[y][x][0])
            t(x1 + 1, y, 5); t(x0 - 1, y, 2)
        for x in range(6, 10): t(x, 12, 6)
    return t


def frame(pal, how):
    """Hrazdenie: po obvode trám, v poli kríž alebo vzpera; dva bloky vedľa seba dajú jeden hrubý trám."""
    t = plaster(pal, 1)
    def line(f):
        for y in range(16):
            for x in range(16):
                d = f(x, y)
                if abs(d) < 1.6: t(x, y, 4 if d < -.5 else 2 if d > .5 else 3, "w")
                elif 1.6 <= d < 2.6 and 1 < x < 14 and 1 < y < 14: t(x, y, 2)
    if how in ("cross", "slash"): line(lambda x, y: (x + y - 15) / 1.414 * 1.05)
    if how in ("cross", "back"): line(lambda x, y: (y - x) / 1.414 * 1.05)
    for i in range(16):
        t(i, 0, 3, "w"); t(i, 1, 1, "w"); t(i, 14, 4, "w"); t(i, 15, 3, "w"); t(0, i, 3, "w"); t(1, i, 2, "w"); t(14, i, 4, "w"); t(15, i, 3, "w")
        if 1 < i < 14: t(i, 2, 2); t(2, i, 3)
    for x, y in ((0, 0), (15, 0), (0, 15), (15, 15)): t(x, y, 1, "w")
    return t


def beam():
    t = T("w", 3)
    for x, k in enumerate((1, 3, 4, 3, 3, 2, 3, 4, 3, 3, 2, 3, 4, 3, 2, 1)):
        for y in range(16): t(x, y, k)
    for x, y, n in ((3, 2, 5), (7, 9, 4), (12, 5, 5), (9, 1, 3), (5, 12, 3)):
        for a in range(n): t(x, y + a, 1)
    return t


def rings():
    t = T("w", 2)
    for x in range(1, 15):
        for y in range(1, 15): t(x, y, 4 if int(max(abs(x - 7.5), abs(y - 7.5))) % 2 else 3)
    return t


def joists():
    """Hlavy stropných trámov pod vysunutým poschodím."""
    t = T("w", 1)
    for x in range(16): t(x, 0, 4); t(x, 1, 3); t(x, 2, 2); t(x, 3, 0); t(x, 14, 0); t(x, 15, 3)
    for X in (1, 9):
        slab(t, X, 4, X + 5, 11, 3, "w")
        for a in range(2, 4): t(X + a, 6, 1); t(X + a, 8, 5); t(X + a, 7, 2)
        for a in range(6): t(X + a, 12, 1)
    return t


def quoin():
    t = T("t", 3)
    for y0, w in ((0, 16), (8, 16)): slab(t, 0, y0, 15, y0 + 7, 3 if y0 else 4)
    for i in range(1, 15): t(i, 1, 5); t(i, 9, 5)
    strokes(t, 4, 2, (2, 2, 13, 6), "t"); strokes(t, 5, 2, (2, 10, 13, 14), "t"); return t


def cornice():
    """Rímsa so zubmi, hore svetlá doska."""
    t = T("t", 3)
    for y, k in enumerate((6, 5, 4, 1, 4, 4, 4, 4, 4, 1, 4, 5, 3, 1, 3, 3)):
        for x in range(16): t(x, y, k)
    for X in range(0, 16, 4):
        for y in range(4, 9): t(X + 3, y, 0); t(X, y, 5); t(X + 2, y, 3); t(X + 1, y, 4)
    return t


def carved():
    """Kamenný vlys s ružicou mesta."""
    t = T("t", 3)
    for x in range(16): t(x, 0, 5); t(x, 1, 4); t(x, 2, 1); t(x, 13, 5); t(x, 14, 3); t(x, 15, 1)
    for x in range(16):
        for y in range(3, 13):
            a, b = x - 7.5, y - 7.5; r = math.hypot(a, b); w = math.cos(4 * math.atan2(b, a))
            t(x, y, 2)
            if r < 3.2 + 1.3 * w: t(x, y, 5 if a + b < -1 else 3 if a + b < 2 else 1)
            if r < 1.2: t(x, y, 5, "a")
    for y in range(3, 13): t(0, y, 4); t(15, y, 1)
    return t


def pillar():
    t = T("t", 3)
    for x, k in enumerate((1, 3, 5, 4, 2, 4, 5, 4, 2, 4, 5, 4, 2, 4, 3, 1)):
        for y in range(16): t(x, y, k)
    return t


def smooth(pal="t"):
    t = T(pal, 3); slab(t, 0, 0, 15, 15, 3, pal); strokes(t, 6, 3, (2, 2, 13, 13), pal); return t


# ---------------------------------------------------------------- strecha
def tiles(pal, i):
    """Bobrovka: štyri rady zaoblených škridiel, každá trochu iná."""
    t = T(pal, 1); r = random.Random(i * 3 + 5)
    for row in range(3, -1, -1):
        for c in range(-1, 5):
            x0 = c * 4 + (row % 2) * 2; k = r.choice((3, 3, 3, 4, 2)); y0 = row * 4
            for a in range(4):
                for y in range(5 if a in (1, 2) else 4): t(x0 + a, y0 + y, (k + (1 if a == 0 else 0) - (a == 3) + (y == 2 and a < 3)) if y < (4 if a in (1, 2) else 3) else 1 if a in (1, 2) else 0)
                t(x0 + a, y0, k - 1)
    return t


def verge(f, pal):
    """Štít pod sklonom: hore škridla, pod ňou obkladová doska a v poli drevo. `f(x)` = výška sklonu v bode x."""
    t = T("w", 2)
    for x in range(16):
        for y in range(16):
            h = 15 - y; top = f(x + .5) - .5
            if h > top: t(x, y, None); continue
            d = top - h
            t(x, y, (4 if d < 1 else 2) if d < 1.8 else 5 if d < 2.6 else 4 if d < 4.4 else 1 if d < 5.4 else (3, 3, 2, 3)[x % 4], pal if d < 1.8 else "i" if d < 5.4 else "w")
    return t


def cutstone(f, src):
    t = src(0)
    for x in range(16):
        for y in range(16):
            h = 15 - y; top = f(x + .5) - .5
            if h > top: t(x, y, None)
            elif top - h < 1: t(x, y, 5)
    return t


def half(src, keep):
    t = src
    for x in range(16):
        for y in range(16):
            if not keep(x + .5, y + .5): t(x, y, None)
    return t


FULL = lambda x: x
LOW = lambda x: 2 * x
HIGH = lambda x: 2 * x - 16


def ridge():
    t = T("r", 3)
    for x in range(16):
        for y in range(16): t(x, y, (2, 4, 5, 4, 3, 1)[min(5, y // 2)] if y < 12 else 1)
    for y in range(12): t(0, y, 5); t(7, y, 1); t(8, y, 5); t(15, y, 1)
    return t


# ---------------------------------------------------------------- okná a dvere
def glazing(x, y, lead):
    """Tabuľka skla; lead = olovené kosoštvorce, inak rovné tabule. Vracia (odtieň, paleta, je to sklo)."""
    if lead:
        a, b = (x + y) % 6, (x - y) % 6
        if a == 0 or b == 0: return 1, "d", False
        c = ((x + y) // 6 * 3 + (x - y) // 6) % 7
        return 4 + (a == 1), "q" if c == 3 else "g", True
    return 5 if (x + y) % 11 in (3, 4) else 4, "g", True


def window(kind, part):
    """part: s samostatné, b spodok, m stred, t vrch. kind: wood (olovené v tráme), stone (kamenný rám s oblúkom), white (biele krídla)."""
    fr = {"wood": "w", "stone": "t", "white": "o"}[kind]; t = T(fr, 3); clear = set()
    top, bot = part in "st", part in "sb"; lo = 2 if top else 0; hi = 13 if bot else 15
    for x in range(16):
        for y in range(16):
            k, p, c = glazing(x, y, kind == "wood"); inside = 2 <= x <= 13 and lo <= y <= hi
            if kind == "stone" and top: inside = 2 <= x <= 13 and (y >= 8 or math.hypot(x - 7.5, y - 8) < 6.2)
            if inside:
                t(x, y, k, p); clear.add((x, y)) if c else 0
            else: t(x, y, (5 if x in (0, 14) or (top and y == 0) else 2 if x in (1, 15) or (bot and y == 15) else 3))
    if kind == "white":
        for y in range(lo, hi + 1): t(7, y, 5, "o"); t(8, y, 2, "o"); clear -= {(7, y), (8, y)}
        for y in ((8,) if part in "sm" else (6,) if part == "t" else (9,)):
            for x in range(2, 14): t(x, y, 4, "o"); clear.discard((x, y)); t(x, y + 1, 2 if (x, y + 1) in clear else 4)
    if kind == "stone":
        for y in range(1 if top else 0, hi + 1): t(7, y, 5, "t"); t(8, y, 2, "t"); clear -= {(7, y), (8, y)}
        for x in range(2, 14):
            if part != "t" and (x, 5) in clear: t(x, 5, 1, "d"); clear.discard((x, 5))
            if (x, 12) in clear and part != "b": t(x, 12, 1, "d"); clear.discard((x, 12))
    if kind == "wood":
        for y in range(lo, hi + 1): t(7, y, 4, "w"); t(8, y, 2, "w"); clear -= {(7, y), (8, y)}
    return t, clear


def shopfront(part):
    """Výklad: malé tabuľky v tmavom dreve; hore zlatá lišta, dole kazeta."""
    t = T("w", 3); clear = set()
    for x in range(16):
        for y in range(16):
            if x % 8 == 7 or y % 8 == 7: t(x, y, 3 if y % 8 == 7 else 2)
            elif x % 8 == 0 and x: t(x, y, 4)
            else: t(x, y, 5 if (x % 8 + y % 8) % 9 == 4 else 4, "g"); clear.add((x, y))
    for y in range(16): t(0, y, 4, "w"); clear.discard((0, y))
    if part in "sb":
        for x in range(16):
            for y in range(8, 16): t(x, y, 3, "w"); clear.discard((x, y))
            t(x, 8, 5); t(x, 15, 1)
        for X in (1, 9):
            for x in range(X, X + 6):
                for y in range(10, 14): t(x, y, 1 if y == 10 or x == X else 5 if y == 13 or x == X + 5 else 2)
    if part in "st":
        for x in range(16): t(x, 0, 4, "w"); t(x, 1, 3, "w"); t(x, 2, 5, "a"); t(x, 3, 1, "w"); clear -= {(x, 0), (x, 1), (x, 2), (x, 3)}
    return t, clear


def door(pal, top):
    t = T(pal, 3)
    for i in range(16): t(0, i, 4); t(1, i, 2); t(14, i, 4); t(15, i, 1)
    if top:
        for i in range(16): t(i, 0, 5); t(i, 1, 2)
        for x in range(3, 13):
            for y in range(3, 13):
                if y >= 7 or math.hypot(x - 7.5, y - 7.5) < 5.2: k, p, _ = glazing(x, y, True); t(x, y, k, p)
        for x in range(3, 13): t(x, 13, 5)
    else:
        for y0, y1 in ((1, 6), (9, 13)):
            for x in range(3, 13):
                for y in range(y0, y1 + 1): t(x, y, 1 if x == 3 or y == y0 else 5 if x == 12 or y == y1 else 3)
        for x in range(16): t(x, 15, 1)
    if top: t(13, 14, 5, "a"); t(13, 15, 4, "a")
    else: t(13, 0, 3, "a"); t(13, 1, 2, "a")
    return t


# ---------------------------------------------------------------- zem
def setts(i):
    """Dlažobné kocky v miernych oblúkoch."""
    t = T("c", 1); r = random.Random(i + 21)
    for row in range(4):
        for c in range(4):
            k = r.choice((3, 3, 4, 2, 3)); X = c * 4 + (row % 2) * 2; Y = row * 4
            for a in range(3):
                for b in range(3): t(X + a, Y + b, k + (a == 0 and b == 0) + (b == 0) - (b == 2 and a == 2))
    return t


def flags(i):
    """Veľké platne: spára vždy na hrane bloku, vnútri zakaždým iné delenie."""
    t = T("f", 3); r = random.Random(i + 31)
    for x0, y0, x1, y1 in (((0, 0, 15, 15),), ((0, 0, 15, 7), (0, 8, 15, 15)), ((0, 0, 8, 15), (9, 0, 15, 15)), ((0, 0, 15, 8), (0, 9, 6, 15), (7, 9, 15, 15)))[i]:
        k = 3 + r.choice((0, 0, -1)); slab(t, x0, y0, x1, y1, k)
        if x1 - x0 > 5 and y1 - y0 > 4: strokes(t, r.random(), 2, (x0 + 1, y0 + 1, x1 - 1, y1 - 1), "f", k)
    return t


# ---------------------------------------------------------------- drobnosti ulice
def cloth(pal, val=False):
    """Pruhované plátno; val = visiaci lem s oblúčikmi."""
    t = T(pal, 3)
    for x in range(16):
        s = x // 4 % 2; e = x % 4
        for y in range(16): t(x, y, 4 - (e == 3) + (e == 0), "o" if s else pal)
        if val:
            n = 4 if e in (1, 2) else 3
            for y in range(16): t(x, y, None if y > n else 5 if y == 0 else 2 if y == n else 4)
    return t


def shutter(pal):
    t = T(pal, 3)
    for x in range(16):
        for y in range(16): t(x, y, (4, 1, 3, 2)[y % 4] if 2 <= x <= 13 else 4 if x in (0, 1) else 2)
    for y in (0, 7, 8, 15):
        for x in range(16): t(x, y, 5 if y in (0, 8) else 2)
    for y in (3, 12): t(0, y, 1, "d"); t(1, y, 1, "d")
    return t


def flowers():
    """Kvety v truhlíku: vínové lístie, ružové a biele hlavičky."""
    t = T("v", 3); t.g = [[None] * 16 for _ in range(16)]; r = random.Random(4)
    for x in range(16):
        h = (6, 7, 8, 7, 9, 8, 6, 7, 9, 10, 8, 7, 8, 9, 7, 6)[x]
        for y in range(h): t(x, 15 - y, r.choice((2, 3, 3, 4)), "z" if y < 3 else "v")
    for x, h, p in ((1, 8, "p1"), (5, 11, "p2"), (9, 12, "p1"), (13, 11, "p2"), (3, 6, "p2"), (11, 7, "p1"), (7, 8, "p1")):
        for a, b, k in ((0, 0, 5), (1, 0, 4), (0, 1, 4), (1, 1, 3), (-1, 0, 4), (0, -1, 5)): t(x + a, 15 - h + b, k, p) if 0 <= x + a < 16 else 0
        t(x, 15 - h, 5, "p3")
    return t


SIGNS = {"bread": ("Vývesný štít – pekáreň", "Baker Sign", ["....####....", "..########..", ".##########.", "###+##+##+##", "##+##+##+###", "############", ".##########."]),
         "mug": ("Vývesný štít – krčma", "Tavern Sign", [".++++++++...", "++++++++++..", ".########...", ".#-##-##.##.", ".#-##-##..#.", ".#-##-##..#.", ".#-##-##.##.", ".########..."]),
         "scissors": ("Vývesný štít – krajčír", "Tailor Sign", ["+..........+", ".+........+.", "..++....++..", "....++++....", ".....++.....", "...##..##...", "..#..##..#..", "..#..##..#..", "...##..##..."]),
         "coin": ("Vývesný štít – zlatník", "Goldsmith Sign", ["....####....", "..########..", ".###+++####.", ".##+#######.", ".##+++#####.", ".##+#######.", ".###+++####.", "..########..", "....####...."])}


def sign(rows):
    """Visiaca drevená tabuľa so zlatou značkou; hore železné rameno."""
    t = T("w", 3); t.g = [[None] * 16 for _ in range(16)]
    for x in range(16): t(x, 0, 3, "d"); t(x, 1, 1, "d")
    for x in (3, 12): t(x, 2, 4, "d")
    slab(t, 1, 3, 14, 15, 1, "y")
    for x in range(1, 15): t(x, 3, 5, "a"); t(x, 15, 2, "a")
    for y in range(3, 16): t(1, y, 5, "a"); t(14, y, 2, "a")
    y0 = 4 + (11 - len(rows)) // 2
    for b, row in enumerate(rows):
        for a, ch in enumerate(row):
            if ch != ".": t(2 + a, y0 + b, {"#": 4, "+": 6, "-": 2}[ch], "a" if ch != "+" else "o")
    return t


def vine(i):
    """Popínavý vínny list na múre: riedky závoj červených listov."""
    t = T("v", 3); t.g = [[None] * 16 for _ in range(16)]; r = random.Random(i + 60)
    for n in range(17):
        x, y, d = r.randrange(16), r.randrange(16), r.choice((0, 0, 1, -1))
        for a, b, k in ((1, 0, 4), (0, 1, 4), (1, 1, 3), (2, 1, 3), (0, 2, 3), (1, 2, 2), (2, 2, 2), (1, 3, 1)): t(x + a, y + b, k + d, "v")
    return t


def crest():
    """Erb Korunova 48 × 48: veža s korunou v modrom štíte, kamenný rám."""
    t = T("t", 3, 48, 48); sh = lambda x, y: 6 < x < 41 and 4 < y and (y < 25 or math.hypot(x - 23.5, (y - 25) * .95) < 17.6)
    G = ["#.##..##..##.#", "##############", ".############.", "..............", ".##.##..##.##.", ".############.", "..####..####..", "..###....###..", "..###....###..", "..###....###.."]
    on = lambda x, y: 10 <= x < 38 and 11 <= y < 11 + 2 * len(G) and G[(y - 11) // 2][(x - 10) // 2] == "#"
    for x in range(48):
        for y in range(48):
            t(x, y, 3 if (x * 3 + y * 5) % 37 else 2)
            if x in (0, 47) or y in (0, 47): t(x, y, 2 if x == 47 or y == 47 else 5)
            if sh(x, y):
                rim = not all(sh(x + a, y + b) for a, b in ((2, 0), (-2, 0), (0, 2), (0, -2)))
                t(x, y, 5 if x + y < 46 else 2, "a") if rim else t(x, y, 3, "y")
                if on(x, y) and not rim: t(x, y, 6 if not on(x, y - 1) else 5 if not on(x - 1, y) else 2 if not on(x + 1, y) else 4, "a")
                elif not rim and on(x - 1, y - 1): t(x, y, 1)
            elif sh(x - 1, y - 1) or sh(x - 2, y - 2): t(x, y, 1)
    return t


def dial(h):
    """Veľký ciferník 48 × 48 na celú hodinu."""
    t = T("t", 3, 48, 48); a0 = math.radians(h * 30 - 90)
    for x in range(48):
        for y in range(48):
            a, b = x - 23.5, y - 23.5; r = math.hypot(a, b); w = (math.degrees(math.atan2(b, a)) + 360) % 30; w = min(w, 30 - w)
            t(x, y, 5 if x == 0 or y == 0 else 2 if x == 47 or y == 47 else 3)
            if r < 23: t(x, y, 5 if a + b < 0 else 2, "a")
            if r < 21: t(x, y, 2, "y")
            if r < 14.5: t(x, y, 4, "y") if r > 13 else t(x, y, 3, "y")
            if 15 < r < 20 and w * r * .01745 < 1.1: t(x, y, 5, "a")
            for ang, L, W in ((a0, 11, 1.5), (-math.pi / 2, 17, 1.0)):
                u = a * math.cos(ang) + b * math.sin(ang); v = abs(-a * math.sin(ang) + b * math.cos(ang))
                if -2 < u < L and v < W * (1.25 - .6 * u / L) + .2: t(x, y, 6 if u > 2 else 5, "o")
            if r < 2.2: t(x, y, 5, "a")
    return t


# ---------------------------------------------------------------- zápis modelov
FOUR = (("south", 0), ("west", 90), ("north", 180), ("east", 270))


def save(name, t, clear=(), alpha=120):
    im = t.img(P0)
    for x, y in clear: im.putpixel((x, y), im.getpixel((x, y))[:3] + (alpha,))
    if t.w == 48:
        for a in range(3):
            for b in range(3): im.crop((a * 16, b * 16, a * 16 + 16, b * 16 + 16)).save(A / f"textures/block/korun/{name}_{b * 3 + a}.png")
    else: im.save(A / f"textures/block/korun/{name}.png")
    if not name.startswith("korun_dial") or name.endswith("_10"): SHEET.append((name, im))


def walls(n, sk, en, make, stuff="stone", weights=None, forms=True, count=4, wall=True):
    """Kocka s viacerými podobami, ktoré sa striedajú podľa miesta, a k nej schody, polblok, múrik."""
    for i in range(count):
        save(f"{n}_{i}", make(i)); model(f"{n}_{i}", {"parent": "minecraft:block/cube_all", "textures": {"all": tx(f"{n}_{i}")}})
    state(n, {"variants": {"": [{"model": tx(f"{n}_{i}"), **({"weight": weights[i]} if weights else {})} for i in range(count)]}}); reg(n, "cube", stuff, sk, en, f"{n}_0")
    if forms: shapes(n, f"{n}_0", sk, en, stuff, wall)


def slopes(n, base, sk, en, stuff, face, side, under, forms=("slope", "steep")):
    """Hladké sklony namiesto schodov. Klin je plný: spodok, chrbát, šikmá plocha a dva trojuholníkové boky."""
    def el(a, b, **faces): return {"from": a, "to": b, "faces": faces}
    def f(t, uv=(0, 0, 16, 16), rot=0, cull=None): return {"texture": "#" + t, "uv": list(uv), **({"rotation": rot} if rot else {}), **({"cullface": cull} if cull else {})}
    FL = (16, 0, 0, 16)
    for part, fn, cx in (("slope", FULL, 8), ("steep_low", LOW, 4), ("steep_high", HIGH, 12)):
        if part.split("_")[0] not in forms: continue
        m = f"{n}_{part}"; save(m + "_side", side(fn))
        ang = 45 if part == "slope" else 63.4349; x0, x1 = (0, 16) if part == "slope" else (cx - 8, cx + 8)
        inv = {"slope": lambda v: 16 - v, "steep_low": lambda v: (16 - v) / 2, "steep_high": lambda v: 8 + (16 - v) / 2}[part]
        save(m + "_a", half(face(0), lambda u, v: inv(v) <= u)); save(m + "_b", half(face(0), lambda u, v: inv(v) <= 16 - u))
        plane = lambda t: {"from": [x0, 8, 0], "to": [x1, 8, 16], "rotation": {"origin": [cx, 8, 8], "axis": "z", "angle": ang, "rescale": True}, "faces": {"up": f(t, rot=90)}}
        plane2 = lambda t: {"from": [0, 8, x0], "to": [16, 8, x1], "rotation": {"origin": [8, 8, cx], "axis": "x", "angle": -ang, "rescale": True}, "faces": {"up": f(t, rot=180)}}
        lo = 8 if part == "steep_high" else 0
        floor = el([lo, 0, 0], [16, 0, 16], down=f("u", (lo, 0, 16, 16), cull="down")); cap = [el([8, 16, 0], [16, 16, 16], up=f("u", (8, 0, 16, 16), cull="up"))] if part == "steep_low" else []
        S = lambda flip=False, cull=None: f("s", FL if flip else (0, 0, 16, 16), cull=cull)
        back = lambda d: f("u", cull=d)
        E = el([16, 0, 0], [16, 16, 16], east=back("east")); Zs = el([0, 0, 16], [16, 16, 16], south=S(cull="south")); Zn = el([0, 0, 0], [16, 16, 0], north=S(True, "north"))
        tex = {"particle": tx(face_name(n)), "s": tx(m + "_side"), "u": tx(under), "t": tx(face_name(n)), "a": tx(m + "_a"), "b": tx(m + "_b")}
        out = {"": [plane("t"), floor, E, Zs, Zn] + cap,
               "_outer": [plane("a"), plane2("b"), el([lo, 0, lo], [16, 0, 16], down=f("u", (lo, 0, 16, 16 - lo), cull="down")), el([16, 0, 0], [16, 16, 16], east=S(True, "east")), Zs] + ([el([8, 16, 8], [16, 16, 16], up=f("u", (8, 8, 16, 16), cull="up"))] if cap else []),
               "_inner": [plane("t"), plane2("t"), floor, *([el([0, 0, 8], [8, 0, 16], down=f("u", (0, 0, 8, 8), cull="down"))] if lo else []), E, el([0, 0, 16], [16, 16, 16], south=back("south")), el([0, 0, 0], [0, 16, 16], west=S(cull="west")), Zn] + cap + ([el([0, 16, 8], [8, 16, 16], up=f("u", (0, 8, 8, 16), cull="up"))] if cap else [])}
        for suf, els in out.items(): model(m + suf, {"parent": "minecraft:block/block", "textures": tex, "elements": els})
        V = {}
        for fc, y in dict(east=0, south=90, west=180, north=270).items():
            for h in ("bottom", "top"):
                for sh in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                    yy = (y + (0 if sh == "straight" else (-90 if h == "bottom" else 0) if sh.endswith("left") else (0 if h == "bottom" else 90))) % 360
                    V[f"facing={fc},half={h},shape={sh}"] = {"model": tx(m + ("" if sh == "straight" else "_inner" if "inner" in sh else "_outer")), **({"x": 180} if h == "top" else {}), **({"y": yy} if yy else {})}
        word = {"slope": (" – sklon", " Slope"), "steep_low": (" – strmý sklon dole", " Steep Slope, Lower"), "steep_high": (" – strmý sklon hore", " Steep Slope, Upper")}[part]
        state(m, {"variants": V}); reg(m, "stairs", stuff, sk + word[0], en + word[1], None, " of=" + base)


def face_name(n): return n + "_0"


def turned(n, kind, stuff, sk, en, name=None, more="", item=None):
    state(n, {"variants": {f"facing={f}": {"model": tx(name or n), **({"y": y} if y else {})} for f, y in FOUR}}); reg(n, kind, stuff, sk, en, item, more)


def joined(n, stuff, sk, en, sill):
    """Okno, ktoré sa na výšku spojí samo: 0 samostatné, 1 spodok, 2 stred, 3 vrch."""
    V = {}
    for i, p in enumerate("sbmt"):
        els = [{"from": [0, 0, 9], "to": [16, 16, 12], "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#t"}, "north": {"uv": [16, 0, 0, 16], "texture": "#t"}}}]
        if p in "sb" and sill: els.append({"from": [0, 0, 12], "to": [16, 1.5, 17], "faces": {"up": {"uv": [0, 0, 16, 8], "texture": "#l"}, "south": {"uv": [0, 0, 16, 2], "texture": "#l"}, "east": {"uv": [0, 0, 8, 2], "texture": "#l"}, "west": {"uv": [0, 0, 8, 2], "texture": "#l"}, "down": {"uv": [0, 8, 16, 16], "texture": "#l"}}})
        model(f"{n}_{p}", {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {"particle": tx(f"{n}_s"), "t": {"force_translucent": True, "sprite": tx(f"{n}_{p}")}, "l": tx(sill or "korun_smooth")}, "elements": els})
        for f, y in FOUR: V[f"facing={f},part={i}"] = {"model": tx(f"{n}_{p}"), **({"y": y} if y else {})}
    state(n, {"variants": V}); reg(n, "window", stuff, sk, en, f"{n}_s")


def main():
    for q in "stfu": soft(q)
    for p in ("textures", "models"):
        d = A / p / "block/korun"; [f.unlink() for f in d.glob("*")] if d.exists() else d.mkdir(parents=True)
    walls("korun_stone", "Vápencový múr", "Limestone Masonry", ashlar)
    walls("korun_rubble", "Lomový kameň", "Fieldstone", rubble, count=3)
    walls("korun_brick", "Mestská tehla", "Town Brick", brick, count=3)
    walls("korun_setts", "Dlažobné kocky", "Setts", setts, wall=False)
    walls("korun_flags", "Kamenné platne", "Flagstones", flags, wall=False)
    for c, (h, sk, en) in PLASTER.items():
        P0["pl"] = ramp(h); soft("pl")
        walls(f"korun_plaster_{c}", f"{sk} omietka", f"{en} Plaster", lambda i: plaster("pl", i), count=3, forms=False)
        for how, s2, e2 in (("plain", "rám", "Frame"), ("cross", "ondrejský kríž", "Cross Frame"), ("slash", "vzpera doprava", "Braced Frame, Right"), ("back", "vzpera doľava", "Braced Frame, Left")):
            n = f"korun_frame_{c}_{how}"; save(n, frame("pl", how)); cube(n, f"{sk} hrazdená stena – {s2}", f"{en} Timber {e2}", "wood")
    for n, t, sk, en, st in (("joists", joists(), "Hlavy trámov", "Joist Ends", "wood"), ("quoin", quoin(), "Nárožný kváder", "Quoin", "stone"), ("cornice", cornice(), "Rímsa so zubmi", "Dentil Cornice", "stone"), ("carved", carved(), "Vlys s ružicou", "Carved Frieze", "stone"), ("smooth", smooth(), "Hladký vápenec", "Smooth Limestone", "stone")):
        save(f"korun_{n}", t); top = {"side": f"korun_{n}", "top": "korun_beam_top" if n == "joists" else "korun_smooth", "bottom": "korun_beam_top" if n == "joists" else "korun_smooth"}
        cube(f"korun_{n}", sk, en, st, **(top if n in ("joists", "cornice", "carved") else {}))
        if n == "smooth": shapes("korun_smooth", "korun_smooth", sk, en, wall=True)
    save("korun_beam", beam()); save("korun_beam_top", rings()); axis("korun_beam", "Tmavý trám", "Dark Beam", "wood", "korun_beam_top")
    save("korun_pillar", pillar()); axis("korun_pillar", "Vápencový stĺp", "Limestone Pillar", "stone", "korun_smooth")
    save("korun_boards", ox.planks(9)); cube("korun_boards", "Dubové dosky", "Oak Boards", "wood"); shapes("korun_boards", "korun_boards", "Dubové dosky", "Oak Boards", "wood")
    save("korun_boards_0", ox.planks(9)); slopes("korun_boards", "korun_boards", "Dubové dosky", "Oak Boards", "wood", lambda i: ox.planks(9), lambda f: cutstone(f, lambda i: ox.planks(9)), "korun_boards", ("slope",))
    for pal, n, sk, en in (("r", "korun_tile", "Pálená škridla", "Clay Tile"), ("k", "korun_tile_plum", "Slivková škridla", "Plum Tile")):
        walls(n, sk, en, lambda i: tiles(pal, i), count=2, wall=False); slopes(n, n, sk, en, "stone", lambda i: tiles(pal, i), lambda f: verge(f, pal), "korun_boards")
    slopes("korun_stone", "korun_stone", "Vápencový múr", "Limestone Masonry", "stone", ashlar, lambda f: cutstone(f, ashlar), "korun_smooth", ("slope",))
    for kind, sk, en in (("wood", "Olovené okno v tráme", "Leaded Window"), ("stone", "Oblúkové okno v kameni", "Arched Stone Window"), ("white", "Biele okno", "White Window")):
        for p in "sbmt": t, c = window(kind, p); save(f"korun_window_{kind}_{p}", t, c)
        joined(f"korun_window_{kind}", "glass", sk, en, "korun_boards" if kind == "wood" else "korun_smooth")
    for p in "sbmt": t, c = shopfront(p); save(f"korun_shopfront_{p}", t, c, 90)
    joined("korun_shopfront", "glass", "Výklad obchodu", "Shop Front", None)
    for pal, k, sk, en in (("w", "oak", "Tmavé dvere", "Dark Door"), ("xd", "wine", "Vínové dvere", "Wine Door"), ("yd", "blue", "Modré dvere", "Blue Door")):
        n = f"korun_door_{k}"; V = {}
        for h in ("top", "bottom"): save(f"{n}_{h}", door(pal, h == "top"))
        for h in ("bottom", "top"):
            for s in ("left", "left_open", "right", "right_open"): model(f"{n}_{h}_{s}", {"parent": f"minecraft:block/door_{h}_{s}", "textures": {q: tx(f"{n}_{q}") for q in ("top", "bottom")}})
        for fc, y0 in dict(east=0, south=90, west=180, north=270).items():
            for hf, h in (("lower", "bottom"), ("upper", "top")):
                for hinge in ("left", "right"):
                    for o in (False, True):
                        yy = (y0 + (0 if not o else 90 if hinge == "left" else 270)) % 360
                        V[f"facing={fc},half={hf},hinge={hinge},open={str(o).lower()}"] = {"model": tx(f"{n}_{h}_{hinge}" + ("_open" if o else "")), **({"y": yy} if yy else {})}
        state(n, {"variants": V}); reg(n, "door", "wood", sk, en, f"{n}_top_left")
    # Markíza: jedna šikmá plocha a lem; boky ostávajú voľné ako pri skutočnom plátne.
    for pal, k, sk, en in (("x", "red", "Červená markíza", "Red Awning"), ("y", "blue", "Modrá markíza", "Blue Awning"), ("a", "gold", "Zlatá markíza", "Gold Awning")):
        n = f"korun_awning_{k}"; save(n, cloth(pal)); save(n + "_hem", cloth(pal, True)); L = math.hypot(16, 9)
        P = {"from": [0, 10.5, 8 - 8], "to": [16, 10.5, 16], "rotation": {"origin": [8, 10.5, 8], "axis": "x", "angle": 29.36, "rescale": True}, "faces": {"up": {"uv": [0, 0, 16, 16], "texture": "#t"}, "down": {"uv": [0, 16, 16, 0], "texture": "#t"}}}
        H = {"from": [0, -10, 16], "to": [16, 6, 16], "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#h"}, "north": {"uv": [16, 0, 0, 16], "texture": "#h"}}}
        model(n, {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {"particle": tx(n), "t": tx(n), "h": tx(n + "_hem")}, "elements": [P, H]}); turned(n, "hang", "wood", sk, en)
    for pal, k, sk, en in (("xd", "wine", "Vínová okenica", "Wine Shutter"), ("yd", "blue", "Modrá okenica", "Blue Shutter")):
        n = f"korun_shutter_{k}"; save(n, shutter(pal)); q = lambda *u: {"uv": list(u), "texture": "#t"}
        model(n, {"parent": "minecraft:block/block", "textures": {"particle": tx(n), "t": tx(n)}, "elements": [{"from": [1, 0, 0], "to": [15, 16, 1.5], "faces": {"south": q(0, 0, 16, 16), "east": q(0, 0, 1, 16), "west": q(0, 0, 1, 16), "up": q(0, 0, 16, 1), "down": q(0, 15, 16, 16)}}]}); turned(n, "hang", "wood", sk, en)
    save("korun_flowers", flowers()); fl = lambda z: {"from": [0, 4, z], "to": [16, 20, z], "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#f"}, "north": {"uv": [16, 0, 0, 16], "texture": "#f"}}}
    B = lambda a, b, c: {"uv": [a, 0, b, c], "texture": "#t"}
    model("korun_flowerbox", {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {"particle": tx("korun_boards"), "t": tx("korun_boards"), "f": tx("korun_flowers")}, "elements": [{"from": [0, 0, 1], "to": [16, 5, 7], "faces": {"south": B(0, 16, 5), "north": B(0, 16, 5), "east": B(0, 6, 5), "west": B(0, 6, 5), "up": B(0, 16, 6), "down": B(0, 16, 6)}}, fl(2.5), fl(5)]})
    turned("korun_flowerbox", "hang", "wood", "Truhlík s kvetmi", "Flower Box")
    for k, (sk, en, rows) in SIGNS.items():
        n = f"korun_sign_{k}"; save(n, sign(rows)); model(n, {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {"particle": tx("korun_boards"), "t": tx(n)}, "elements": [{"from": [7.5, 0, 0], "to": [8.5, 16, 16], "faces": {"east": {"uv": [0, 0, 16, 16], "texture": "#t"}, "west": {"uv": [0, 0, 16, 16], "texture": "#t"}}}]}); turned(n, "hang", "wood", sk, en)
    q = lambda t, *u: {"uv": list(u), "texture": "#" + t}; box = lambda a, b, t, h: {"from": a, "to": b, "faces": {**{f: q(t, 0, 16 - h, 16, 16) for f in ("north", "south", "east", "west")}, "up": q("c", 0, 0, 16, 16), "down": q("c", 0, 0, 16, 16)}}
    model("korun_chimney", {"parent": "minecraft:block/block", "textures": {"particle": tx("korun_brick_0"), "b": tx("korun_brick_0"), "c": tx("korun_smooth"), "d": tx("korun_beam_top")}, "elements": [box([1, 0, 1], [15, 8, 15], "b", 8), box([0, 8, 0], [16, 11, 16], "c", 3), box([4, 11, 4], [12, 16, 12], "b", 5)]})
    state("korun_chimney", {"variants": {"": {"model": tx("korun_chimney")}}}); reg("korun_chimney", "smoke", "stone", "Komín", "Chimney")
    for i in range(2): save(f"korun_vine_{i}", vine(i)); model(f"korun_vine_{i}", {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {"particle": tx(f"korun_vine_{i}"), "t": tx(f"korun_vine_{i}")}, "elements": [{"from": [0, 0, .8], "to": [16, 16, .8], "faces": {"south": {"uv": [0, 0, 16, 16], "texture": "#t"}, "north": {"uv": [16, 0, 0, 16], "texture": "#t"}}}]})
    state("korun_vine", {"variants": {f"facing={f}": [{"model": tx(f"korun_vine_{i}"), **({"y": y} if y else {})} for i in range(2)] for f, y in FOUR}}); reg("korun_vine", "hang", "leaves", "Divý vinič", "Virginia Creeper", "korun_vine_0")
    save("korun_crest", crest())
    for i in range(9): ox.sided(f"korun_crest_{i}", f"Erb Korunova {i + 1}/9", f"Town Crest {i + 1}/9", "stone", f"korun_crest_{i}", "korun_smooth", "korun_smooth")
    for h in range(12): save(f"korun_dial_{h}", dial(h))
    for i in range(9):
        n = f"korun_clock_{i}"; V = {}
        for h in range(12):
            model(f"{n}_{h}", {"parent": "minecraft:block/cube", "textures": {k: tx(f"korun_dial_{h}_{i}" if k == "south" else "korun_smooth") for k in ("particle", "south", "north", "east", "west", "up", "down")}})
            for f, y in FOUR: V[f"facing={f},hour={h}"] = {"model": tx(f"{n}_{h}"), **({"y": y} if y else {})}
        state(n, {"variants": V}); reg(n, "clock", "stone", f"Vežové hodiny {i + 1}/9", f"Tower Clock {i + 1}/9", f"{n}_10")
    (D / "bloky").mkdir(exist_ok=True); (D / "bloky/korun.txt").write_text("\n".join(OUT) + "\n")
    own = lambda v: isinstance(v, str) and v.startswith(f"{NS}:korun_"); R = [o.split() for o in OUT]
    for tag, f in {"mineable/pickaxe": lambda o: o[2] == "stone", "mineable/axe": lambda o: o[2] == "wood", "mineable/hoe": lambda o: o[2] == "leaves", "stairs": lambda o: o[0] == "stairs", "slabs": lambda o: o[0] == "slab", "walls": lambda o: o[0] == "wall", "doors": lambda o: o[0] == "door", "wooden_doors": lambda o: o[0] == "door"}.items():
        p = TAGS / f"{tag}.json"; v = json.loads(p.read_text())["values"] if p.exists() else []; dump(p, {"values": [x for x in v if not own(x)] + [f"{NS}:{o[1]}" for o in R if f(o)]})
    for code, e in LANG.items():
        p = A / f"lang/{code}.json"; cur = {k: v for k, v in json.loads(p.read_text()).items() if not k.startswith(f"block.{NS}.korun_")}; p.write_text(json.dumps(cur | e, ensure_ascii=False, indent=2) + "\n")
    print(len(OUT), "blokov", len(SHEET), "textúr")


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:       # náhľad textúr 3 × 3 vedľa seba
        SHEET = [q for q in SHEET if not q[0].endswith(("_a", "_b"))]; W = Image.new("RGBA", (14 * 52, (len(SHEET) + 13) // 14 * 52), (20, 18, 26, 255))
        for i, (n, im) in enumerate(SHEET):
            q = Image.new("RGBA", (48, 48)); [q.paste(im, (a, b)) for a in range(0, 48, im.width) for b in range(0, 48, im.height)]; W.paste(q, (i % 14 * 52 + 2, i // 14 * 52 + 2), q)
        W.resize((W.width * 3, W.height * 3), 0).save(sys.argv[1])
