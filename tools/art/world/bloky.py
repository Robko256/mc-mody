#!/usr/bin/env python3
"""Vlastné bloky modu World: pre každý národ rodina stavebných blokov, príroda a znak z 3 × 3 blokov. Žiadne cudzie textúry.

Použitie: python3 tools/art/world/bloky.py   (deterministické)
Zoznam blokov pre hru: data/realms_world/bloky.txt – druh, meno, vlastnosti; registruje ho content/Blocks.
"""
import colorsys, json, math, random, shutil, sys
from pathlib import Path
from PIL import Image, ImageDraw
sys.path.insert(0, str(Path(__file__).resolve().parent))
from narody import N
ROOT = Path(__file__).resolve().parents[3] / "world/src/main/resources"
NS = "realms_world"; A = ROOT / "assets" / NS; D = ROOT / "data" / NS; TAGS = ROOT / "data/minecraft/tags"


def ramp(h):
    """Sedem odtieňov: tiene idú do modra, svetlá do žlta (3 = základ)."""
    r, g, b = (int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)); H, S, V = colorsys.rgb_to_hsv(r, g, b); out = []
    for k in (-3, -2, -1, 0, 1, 2, 3):
        target = .69 if k < 0 else .13; d = ((target - H + .5) % 1) - .5
        hh = (H + d * min(.18, abs(k) * .035)) % 1 if S > .06 else (.64 if k < 0 else .12)
        s = min(1, S * (1 + .07 * -k) + (.03 if k < 0 else 0)) if k <= 0 else S * (1 - .10 * k)
        v = V * (1 + .125 * k) if k < 0 else V + (1 - V) * .17 * k + .025 * k
        out.append(tuple(round(255 * max(0, min(1, c))) for c in colorsys.hsv_to_rgb(hh, max(0, min(1, s)), max(0, min(1, v)))) + (255,))
    return out


class T:
    """Textúra ako mriežka (paleta, odtieň); None = priehľadné."""
    def __init__(s, pal, k=3, w=16, h=16): s.w, s.h = w, h; s.g = [[(pal, k)] * w for _ in range(h)]
    def __call__(s, x, y, k, pal=None): x %= s.w; y %= s.h; s.g[y][x] = None if k is None else (pal or (s.g[y][x] or (None,))[0], max(0, min(6, k)))
    def add(s, x, y, d):
        x %= s.w; y %= s.h; q = s.g[y][x]
        if q: s.g[y][x] = (q[0], max(0, min(6, q[1] + d)))
    def rect(s, x0, y0, x1, y1, k, pal=None): [s(x, y, k, pal) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)]
    def img(s, P):
        im = Image.new("RGBA", (s.w, s.h))
        for y in range(s.h):
            for x in range(s.w):
                q = s.g[y][x]; im.putpixel((x, y), P[q[0]][q[1]] if q else (0, 0, 0, 0))
        return im


def fleky(t, seed, n=7, d=1, box=None):
    """Pár súvislých škvŕn o odtieň vedľa (nie šum)."""
    r = random.Random(seed); x0, y0, x1, y1 = box or (0, 0, t.w - 1, t.h - 1)
    for i in range(n):
        x, y, k = r.randint(x0, x1), r.randint(y0, y1), d if i % 2 else -d
        for j in range(r.randint(2, 5)):
            if x0 <= x <= x1 and y0 <= y <= y1: t.add(x, y, k)
            x += r.choice((1, 1, 0, -1)); y += r.choice((0, 0, 1))


def kamen(t, x0, y0, x1, y1, k=3, pal=None, hr=1):
    """Jeden opracovaný kameň so svetlom zľava zhora."""
    t.rect(x0, y0, x1, y1, k, pal)
    for x in range(x0, x1 + 1): t(x, y0, k + hr, pal); t(x, y1, k - hr, pal)
    for y in range(y0 + 1, y1): t(x0, y, k + hr if hr > 1 else k, pal); t(x1, y, k - hr, pal)
    t(x0, y0, k + hr + 1, pal); t(x1, y1, k - hr - 1, pal)


def mur(v, seed, pal="s", k=3):
    """Základný múr podľa vzoru národa."""
    t = T(pal, 1); r = random.Random(seed)
    if v == "kvader":                                       # dva rady veľkých kvádrov
        for x0, y0, w in ((0, 0, 9), (10, 0, 5), (-6, 8, 9), (4, 8, 11)):
            q = T(pal, 1, w, 7); kamen(q, 0, 0, w - 1, 6, k + r.choice((0, 0, -1)), pal); fleky(q, r.random(), 3, 1, (1, 1, w - 2, 5))
            [t(x0 + a, y0 + b, q.g[b][a][1]) for a in range(w) for b in range(7)]
    elif v == "hladky":                                     # leštený kameň, len jemné škáry
        t = T(pal, k + 1); fleky(t, seed, 5, 1)
        for i in range(16): t(i, 15, k - 1); t(i, 0, k + 2); t((i if i < 16 else 0), 7, k); t(i, 8, k + 2)
        for y in range(0, 7): t(15, y, k)
        for y in range(8, 15): t(7, y, k)
    elif v == "ostry":                                      # úzke zvislé dosky so zošikmenými hranami
        for i, x0 in enumerate((0, 5, 10)):
            w = 5 if i < 2 else 6; o = (0, 9, 4)[i]
            for y in range(16):
                for a in range(w - 1): t(x0 + a, y, k + (1 if a == 0 else 0) - (1 if a == w - 2 else 0))
                t(x0 + w - 1, y, 0)
            for a in range(w - 1): t(x0 + a, o + a // 2, 0); t(x0 + a, o + 1 + a // 2, k + 2)
    elif v == "omietka":                                    # hladená omietka s ťahmi lyžice
        t = T(pal, k + 1); fleky(t, seed, 6, 1)
        for x, y, w in ((1, 3, 6), (9, 6, 5), (3, 11, 7), (11, 13, 4)):
            for a in range(w): t(x + a, y + (a > w // 2), k + 2); t(x + a, y + 1 + (a > w // 2), k)
    elif v == "supina":                                     # čierny kameň sekaný do šupín
        for row in range(4):
            for c in range(2):
                X, Y = c * 8 + (row % 2) * 4, row * 4
                for a in range(8):
                    b = 4 - abs(a - 3.5) * .9
                    for y in range(4): t(X + a, Y + y, k - 1 + (y < 1) + (a < 4 and y < 3) if y < b + 1 else 0)
                t(X + 3, Y + 3, k - 2); t(X + 1, Y, k + 2); t(X + 2, Y, k + 2)
    elif v == "balvan":                                     # skladané balvany
        body = [(2, 2), (8, 1), (13, 4), (4, 8), (10, 8), (15, 11), (1, 13), (7, 14), (12, 14)]
        for y in range(16):
            for x in range(16):
                q = sorted((math.hypot(((x - a + 8) % 16) - 8, (((y - b + 8) % 16) - 8) * 1.2), i, ((x - a + 8) % 16) - 8, ((y - b + 8) % 16) - 8) for i, (a, b) in enumerate(body))
                e = q[1][0] - q[0][0]; dx, dy = q[0][2:]
                t(x, y, 0 if e < .75 else k + (1 if dx + dy < -2 else -1 if dx + dy > 2 else 0) + (-1 if q[0][1] % 4 == 1 else 0))
    elif v == "plech":                                      # pozbíjané plechy
        for i, (x0, y0, x1, y1) in enumerate(((0, 0, 9, 6), (10, 0, 15, 9), (0, 7, 5, 15), (6, 7, 9, 15), (10, 10, 15, 15))):
            p2 = "d" if i in (1, 4) else pal; kamen(t, x0, y0, x1, y1, k - (i == 3), p2)
            for x, y in ((x0 + 1, y0 + 1), (x1 - 1, y0 + 1), (x0 + 1, y1 - 1), (x1 - 1, y1 - 1)): t(x, y, 1 if x == x0 + 1 else 5, p2)
    elif v == "vlna":                                       # lastúrová omietka vo vlnách
        for y in range(16):
            for x in range(16): t(x, y, k + (2, 1, 1, 0)[int(y + 1.6 * math.sin(x * math.pi / 8)) % 4])
    elif v == "lad":                                        # ľadové kvádre s lomom
        for x0, y0, x1, y1 in ((0, 0, 15, 7), (0, 8, 7, 15), (8, 8, 15, 15)):
            kamen(t, x0, y0, x1, y1, k, pal)
            for a in range(3 + (x1 - x0) // 4): t(x0 + 2 + a, y1 - 2 - a, k + 2); t(x0 + 3 + a, y1 - 2 - a, k + 1)
            t(x1 - 2, y0 + 2, 6); t(x1 - 3, y0 + 2, 5)
    elif v == "ram":                                        # papier v drevenom ráme
        t = T(pal, k + 1); fleky(t, seed, 4, 1)
        for i in range(16): t(i, 0, 1, "w"); t(i, 15, 0, "w"); t(i, 1, 3); t(i, 8, 2, "w"); t(i, 9, 3)
        for y in range(1, 15): t(0, y, 2, "w"); t(15, y, 1, "w")
    return t


def krytina(v, seed):
    t = T("r", 2)
    if v in ("supiny", "musla", "perie"):
        w, h = (8, 5) if v != "perie" else (6, 8); w = 8
        h = 4 if v == "supiny" else 8
        for row in range(16 // h, -1, -1):
            for c in range(-1, 3):
                X, Y = c * w + (row % 2) * w // 2, row * h
                for a in range(w):
                    q = (a - (w - 1) / 2) / (w / 2); b = h * 1.0 + (h * .55) * math.sqrt(max(0, 1 - q * q)) - 1
                    for y in range(int(b) + 1):
                        K = 3 + (y > b * .55) - (y < 2) * 1 + (a < w / 2 and y > 2 and v != "supiny")
                        if y >= int(b): K = 1
                        elif y == int(b) - 1 and a < w - 2: K = 5
                        if v == "musla" and a % 2 == 1 and y < b - 1: K -= 1
                        if v == "perie" and a == 3: K = 1 if y < b - 2 else K
                        t(X + a, Y + y, K)
    elif v == "tasky":                                      # čierne škridly v zvislých radoch
        for x in range(16):
            for y in range(16):
                a = x % 8; t(x, y, (2, 4, 5, 3, 1, 0, 0, 1)[a] - (y % 8 == 7) * 2 + (y % 8 == 0 and a < 5))
    elif v == "slama":
        r = random.Random(seed)
        for x in range(16):
            o = r.randint(0, 3); s = r.choice((3, 4, 3, 2, 4))
            for y in range(16):
                q = (y + o) % 8; t(x, y, s + (q == 0) + (q == 1) - (q == 7) * 2 - (q == 6))
    elif v == "koza":
        t = T("r", 3); fleky(t, seed, 9, 1)
        for i in range(16): t(i, 7 + (i // 3) % 2, 1); t(8 + (i // 4) % 2, i, 1)
        for i in range(1, 16, 3): t(i, 6, 5, "s"); t(i, 9, 5, "s"); t(7, i, 5, "s"); t(11, i, 5, "s")
    elif v == "mozaika":
        for x in range(16):
            for y in range(16):
                X, Y = x % 8, y % 8; d = abs(X - 3.5) + abs(Y - 3.5)
                t(x, y, 1 if d > 6 else 4 if d > 3.6 else 3, None if d > 2.6 else "a" if False else None)
                if d < 2: t(x, y, 5, "d")
        for i in (3, 4, 11, 12): t(i, 3, 6, "d"); t(i, 11, 6, "d")
    elif v == "plech":
        for x0 in (0, 8):
            for y0, y1 in ((0, 9), (10, 15)) if x0 else ((0, 4), (5, 15)):
                kamen(t, x0, y0, x0 + 7, y1, 3, "r"); t(x0 + 1, y0 + 1, 6); t(x0 + 6, y0 + 1, 5); t(x0 + 6, y0 + 2, 1); t(x0 + 1, y0 + 2, 1)
        fleky(t, seed, 3, 1)
    return t


MOTIV = {  # 8 × 8, # = ozdoba, + = svetlá hrana
 "runy": ["........", ".#...#..", ".##..##.", ".#.#.#.#", ".#...#..", ".##..#..", ".#...##.", "........"],
 "list": ["........", "...#....", "..###...", ".##.##..", "##...##.", ".##.##.#", "..###..#", "...#..##"],
 "trn": ["#.......", "##.....#", ".##...##", "..##.##.", "...###..", "..##.##.", ".##...##", "##.....#"],
 "pletenec": ["........", ".##..##.", "#..##..#", "#..##..#", ".##..##.", "#..##..#", "#..##..#", ".##..##."],
 "plamen": ["...#....", "...##...", "..###...", ".####.#.", ".###.##.", "###..###", "##..####", "########"],
 "zuby": ["########", "########", "###..###", ".##..##.", ".##..##.", "..#..#..", "..#..#..", "........"],
 "nity": ["........", ".##...##", ".##..##.", "....##..", "...##...", "..##.##.", ".##..##.", "##......"],
 "vlny": ["........", "..###...", ".#...#..", ".#.#.#.#", ".#..#..#", "#......#", "........", "########"],
 "ladik": ["########", ".######.", ".#.##.#.", "...##...", "...##...", "....#...", "........", "........"],
 "pero": ["......#.", ".....##.", "...###..", "..####..", ".####...", ".###....", "##......", "#......."],
 "oblak": ["........", "..###...", ".#...#..", ".#.#..##", ".#..##..", "..#.....", "########", "........"],
 "hviezdy": ["...##...", ".#.##.#.", "..####..", "########", "########", "..####..", ".#.##.#.", "...##..."],
}


def pas(n, c):
    """Ozdobný pás: rímsa hore a dole, medzi nimi motív národa."""
    t = T("d" if n not in ("hill",) else "d", 2)
    for i in range(16):
        for y, k in ((0, 5), (1, 4), (2, 1), (13, 5), (14, 3), (15, 1)): t(i, y, k, "s")
    M = MOTIV[c["pas"]]
    for y in range(8):
        for x in range(16):
            if M[y][x % 8] == "#":
                up = M[y - 1][x % 8] if y else "."; dn = M[y + 1][x % 8] if y < 7 else "."
                t(x, y + 4, 5 if up != "#" else 2 if dn != "#" else 4, "a")
    return t


def stlp(c):
    t = T("s", 3)
    for x in range(16):
        k = (1, 4, 5, 4, 1, 3, 5, 4, 3, 1, 4, 5, 4, 2, 1, 0)[x]
        for y in range(16): t(x, y, k)
    return t


def vrch(pal="s"):
    t = T(pal, 3); kamen(t, 0, 0, 15, 15, 3, pal)
    for i in range(3, 13): t(i, 3, 1); t(3, i, 1); t(i, 12, 5); t(12, i, 5)
    return t


def dlazba(c, seed):
    """Podlaha: šachovnicový kosoštvorec s ozdobným stredom."""
    t = T("s", 4); fleky(t, seed, 5, 1)
    for x in range(16):
        for y in range(16):
            d = abs(x - 7.5) + abs(y - 7.5)
            if d > 8.6: t(x, y, 3 if (x + y) % 5 else 2, "d")
            elif d > 7.4: t(x, y, 1, "d")
            elif 6.4 < d <= 7.4 and x + y < 15: t(x, y, 5)
            if d < 2: t(x, y, 4 if d < 1.1 else 2, "a")
    return t


def panel(c, seed):
    """Rám z druhého materiálu a hlboká výplň so zlatou linkou."""
    t = T("d", 3); kamen(t, 0, 0, 15, 15, 3, "d", 1); t.rect(2, 2, 13, 13, 1, "d")
    for i in range(3, 13): t(i, 3, 3, "a"); t(3, i, 3, "a"); t(i, 12, 5, "a"); t(12, i, 5, "a")
    t.rect(4, 4, 11, 11, 3, "s"); fleky(t, seed, 4, 1, (4, 4, 11, 11))
    for x, y in ((7, 5), (6, 6), (7, 6), (8, 6), (5, 7), (6, 7), (7, 7), (8, 7), (9, 7), (6, 8), (7, 8), (8, 8), (7, 9)): t(x, y, 5 if x + y < 14 else 3 if x + y < 15 else 2, "a")
    return t


def lampa(c):
    t = T("a", 2); kamen(t, 0, 0, 15, 15, 3, "a")
    for x in range(2, 14):
        for y in range(2, 14):
            d = max(abs(x - 7.5), abs(y - 7.5)) + .4 * min(abs(x - 7.5), abs(y - 7.5)); t(x, y, 6 if d < 3 else 5 if d < 5 else 3 if d < 6.6 else 2, "g")
    for i in range(2, 14): t(7, i, 2, "a") if i in (2, 3, 12, 13) else 0; t(i, 7, 2, "a") if i in (2, 3, 12, 13) else 0
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)): t(x, y, 5, "a")
    return t


def sklo(c):
    """Vitráž: olovené pole s farebnými sklíčkami."""
    t = T("g", None and 0 or 4)
    for x in range(16):
        for y in range(16):
            a, b = (x + y) % 16, (x - y) % 16
            if a in (0, 8) or b in (0, 8): t(x, y, 1, "d")
            else: t(x, y, 4 + ((x + y) // 8 + (x - y) // 8) % 2 + (1 if a in (1, 9) else 0), "g" if ((x + y) // 8) % 2 == ((x - y) // 8) % 2 else "q")
    for i in range(16): t(i, 0, 3, "a"); t(i, 15, 1, "a"); t(0, i, 3, "a"); t(15, i, 1, "a")
    return t


def trava(seed, pal="z", n=26):
    t = T(pal, 3); r = random.Random(seed)
    for i in range(n):
        x, y, k = r.randrange(16), r.randrange(16), r.choice((2, 4, 4, 2, 5))
        for j in range(r.randint(1, 3)): t(x, y + j, k if j else min(6, k + (k > 3)))
        t(x + 1, y, k)
    return t


def bok(seed):
    t = zemina(seed); r = random.Random(seed + 9); top = trava(seed)
    for x in range(16):
        h = (3, 4, 3, 5, 4, 3, 4, 6, 4, 3, 5, 4, 3, 4, 5, 3)[(x + seed) % 16]
        for y in range(h): t(x, y, top.g[y][x][1] + (y == 0) - (y == h - 1) * 2, "z")
        t(x, h, 1, "h")
    return t


def zemina(seed):
    t = T("h", 3); fleky(t, seed + 3, 12, 1); r = random.Random(seed)
    for i in range(4): x, y = r.randrange(16), r.randrange(4, 15); t(x, y, 5); t(x + 1, y, 4); t(x, y + 1, 1); t(x + 1, y + 1, 1)
    return t


def skala(seed, n):
    """Prírodná skala: šikmé lávky; niektoré kraje majú žilu."""
    t = T("k", 3)
    for x in range(16):
        for y in range(16):
            q = (y * 1.0 + 2.2 * math.sin((x + seed) * math.pi / 8) + 1.1 * math.sin(x * math.pi / 4 + 1)) % 8; t(x, y, (4, 5, 4, 3, 3, 2, 1, 2)[int(q)])
    fleky(t, seed, 8, 1)
    if n in ("dwarf", "drake", "dusk", "giant"):
        p = "g" if n in ("drake", "dusk") else "a"
        for i, (x, y) in enumerate(((2, 3), (3, 4), (4, 4), (5, 5), (6, 7), (7, 7), (8, 8), (11, 12), (12, 12), (13, 13), (12, 2), (13, 1))): t(x, y, 5 if i % 3 else 3, p); t(x, y + 1, 1)
    return t


def kora(n, seed):
    t = T("b", 3); r = random.Random(seed)
    for x in range(16):
        k = (2, 3, 4, 3, 1, 3, 4, 5, 3, 1, 2, 4, 3, 1, 3, 4)[x]
        for y in range(16): t(x, y, k - (((y + x * 5) % 11) == 0))
    if n in ("elf", "bird"):
        t = T("b", 4); fleky(t, seed, 5, 1)
        for x, y, w in ((1, 2, 4), (9, 5, 5), (3, 9, 3), (11, 12, 4), (6, 14, 3)): [t(x + a, y, 1 if n == "elf" else 2, "d") for a in range(w)]; [t(x + a, y + 1, 5) for a in range(w)]
    if n in ("drake", "dusk"):
        for x, y in ((3, 2), (3, 3), (4, 4), (4, 5), (3, 6), (10, 8), (10, 9), (11, 10), (11, 11), (10, 12), (14, 1), (14, 2)): t(x, y, 5, "g")
    if n == "sea":
        for x, y in ((3, 3), (10, 6), (5, 11), (13, 13)): t.rect(x, y, x + 1, y + 1, 6); t(x + 1, y + 1, 1)
    if n == "dune":
        for y in range(16):
            for x in range(16): t(x, y, 4 - (y % 5 == 4) * 3 + (y % 5 == 0) - ((x + y // 5 * 3) % 8 == 7))
    return t


def rez():
    t = T("b", 2); 
    for x in range(1, 15):
        for y in range(1, 15): d = max(abs(x - 7.5), abs(y - 7.5)); t(x, y, 3 if int(d) % 2 else 5, "i")
    return t


def listie(n, seed):
    """Vzdušné lístie: malé trojbodové lístky v troch odtieňoch a štvrtina dier."""
    t = T("l", 2); r = random.Random(seed)
    for i in range(34):
        x, y = r.randrange(16), r.randrange(16); k = r.choice((3, 3, 4, 2)); t(x, y, k + 1); t(x + 1, y, k); t(x + r.choice((0, 1)), y + 1, k - 1)
    for i in range(26):
        x, y = r.randrange(16), r.randrange(16); t(x, y, None); t(x + r.choice((0, 1)), y + r.choice((0, 1)), None)
    if n in ("hill", "elf", "drake", "bird"):
        for x, y in ((3, 4), (11, 9), (6, 13)): t(x, y, 5, "p"); t(x + 1, y, 4, "p")
    return t


def rastlina(n, druh, seed):
    """Dve rastliny na kraj: steblá a kvet; tvar podľa národa."""
    t = T("z", 3); t.g = [[None] * 16 for _ in range(16)]; r = random.Random(seed)
    if druh == 0:
        for i in range(7):
            x = 2 + i * 2; h = r.randint(5, 12); s = r.choice((-1, 0, 1))
            for y in range(h): xx = x + (s if y > h * .6 else 0); 0 <= xx < 16 and t(xx, 15 - y, 2 + (y > h * .4) + (y > h * .8), "z")
            if i % 2: t(max(0, min(15, x + s)), 15 - h, 5, "p"); t(max(0, min(15, x + s)), 14 - h, 4, "p")
        return t
    for x0, h in ((4, 8), (10, 11)):
        for y in range(h): t(x0, 15 - y, 2 + (y > 4), "z")
        t(x0 + 1, 13, 3, "z"); t(x0 - 1, 12, 2, "z"); c = "p" if x0 == 4 else "u"; Y = 15 - h
        F = {"dusk": ["..###..", ".#####.", "#######", "...#..."], "sea": ["#.#.#", "#####", ".###.", "..#.."], "giant": ["..#..", ".###.", ".###.", "..#.."], "dwarf": ["..#..", ".###.", ".###.", ".###."],
             "goblin": [".###.", "#####", "#####", "..#.."], "drake": ["#...#", "##.##", ".###.", "..#.."]}.get(n, [".#.#.", "#####", ".#+#.", "#####", ".#.#."])
        for b, row in enumerate(F):
            for a, ch in enumerate(row):
                xx, yy = x0 - len(row) // 2 + a, Y - len(F) + 1 + b
                if ch != "." and 0 <= xx < 16 and 0 <= yy: t(xx, yy, 6 if ch == "+" else 5 - b // 2 - (a > len(row) // 2), "a" if ch == "+" else c)
    return t


def znak(n, c):
    """Znak národa 48 × 48 ako reliéf: maska sa vysvetlí zľava zhora."""
    S = 4; m = Image.new("L", (48 * S, 48 * S)); d = ImageDraw.Draw(m)
    P = lambda *p, f=255: d.polygon([(x * S, y * S) for x, y in p], fill=f); E = lambda x0, y0, x1, y1, f=255: d.ellipse([x0 * S, y0 * S, x1 * S, y1 * S], fill=f); R = lambda x0, y0, x1, y1, f=255: d.rectangle([x0 * S, y0 * S, x1 * S - 1, y1 * S - 1], fill=f)
    if n == "dwarf": R(10, 9, 38, 20); P((10, 9), (4, 12), (4, 17), (10, 20)); P((38, 9), (44, 12), (44, 17), (38, 20)); R(21, 20, 27, 43); R(19, 38, 29, 43); R(17, 12, 31, 17, 0); P((24, 11), (28, 14.5), (24, 18), (20, 14.5))
    elif n == "elf":
        P((24, 4), (29, 18), (27, 30), (24, 44), (21, 30), (19, 18)); 
        for s in (-1, 1): P((24 + s * 5, 34), (24 + s * 12, 26), (24 + s * 15, 10), (24 + s * 7, 20)); P((24 + s * 5, 40), (24 + s * 16, 36), (24 + s * 21, 22), (24 + s * 10, 30))
    elif n == "dusk":
        E(8, 8, 40, 40); E(15, 6, 43, 34, 0); 
        for s in (0, 1, 2): P((20 + s * 7, 20), (24 + s * 6, 30 - s * 2), (21 + s * 7, 36 - s * 4), (17 + s * 7, 28 - s * 3))
    elif n == "hill": E(9, 9, 39, 39); E(14, 14, 34, 34, 0); [P((24 + 18 * math.cos(a), 24 + 18 * math.sin(a)), (24 + 10 * math.cos(a + .28), 24 + 10 * math.sin(a + .28)), (24 + 10 * math.cos(a - .28), 24 + 10 * math.sin(a - .28))) for a in [i * math.pi / 4 for i in range(8)]]; E(19, 19, 29, 29)
    elif n == "drake":
        P((24, 44), (14, 32), (12, 18), (4, 8), (17, 14), (24, 10), (31, 14), (44, 8), (36, 18), (34, 32)); P((16, 21), (22, 25), (17, 26), f=0); P((32, 21), (26, 25), (31, 26), f=0); P((21, 36), (24, 40), (27, 36), (24, 33), f=0)
    elif n == "orc":
        E(12, 6, 36, 30); R(16, 26, 32, 36); E(15, 14, 22, 22, 0); E(26, 14, 33, 22, 0); P((24, 20), (21, 26), (27, 26), f=0); P((13, 42), (10, 26), (17, 34)); P((35, 42), (38, 26), (31, 34)); [R(x, 30, x + 1, 36, 0) for x in (19, 23.5, 28)]
    elif n == "goblin":
        [P(*[(24 + r * math.cos(a + o), 24 + r * math.sin(a + o)) for r, o in ((13, -.3), (20, -.17), (20, .17), (13, .3))]) for a in [i * math.pi / 4 for i in range(8)]]; E(10, 10, 38, 38); E(17, 17, 31, 31, 0); P((26, 14), (19, 26), (23.5, 26), (21, 35), (30, 22), (25, 22))
    elif n == "sea":
        for i in range(7): a = math.pi * (1.0 + (i + .5) / 7); P((24, 40), (24 + 20 * math.cos(a - .19), 32 + 22 * math.sin(a - .19)), (24 + 23 * math.cos(a), 32 + 25 * math.sin(a)), (24 + 20 * math.cos(a + .19), 32 + 22 * math.sin(a + .19)))
        E(19, 34, 29, 44)
    elif n == "giant":
        for i in range(6):
            a = i * math.pi / 3 - math.pi / 2; c1, s1 = math.cos(a), math.sin(a); P((24 - s1 * 2, 24 + c1 * 2), (24 + c1 * 20 - s1 * 1.4, 24 + s1 * 20 + c1 * 1.4), (24 + c1 * 20 + s1 * 1.4, 24 + s1 * 20 - c1 * 1.4), (24 + s1 * 2, 24 - c1 * 2))
            for q in (9, 14):
                for s in (-1, 1): b = a + s * 1.0; X, Y = 24 + c1 * q, 24 + s1 * q; P((X, Y), (X + 7 * math.cos(b), Y + 7 * math.sin(b)), (X + 5 * math.cos(b) + 2 * c1, Y + 5 * math.sin(b) + 2 * s1))
    elif n == "bird":
        E(20, 12, 28, 30); P((24, 6), (28, 13), (20, 13))
        for s in (-1, 1):
            for i in range(4): P((24 + s * 3, 17 + i * 2), (24 + s * (21 - i * 3), 9 + i * 7), (24 + s * (17 - i * 3), 15 + i * 7), (24 + s * 3, 22 + i * 2))
        P((21, 29), (18, 42), (24, 38), (30, 42), (27, 29))
    elif n == "fox":
        P((6, 6), (18, 14), (30, 14), (42, 6), (40, 24), (24, 43), (8, 24)); P((14, 23), (21, 26), (15, 28), f=0); P((34, 23), (27, 26), (33, 28), f=0); P((22, 36), (26, 36), (24, 40), f=0); P((10, 12), (15, 16), (11, 19), f=0); P((38, 12), (33, 16), (37, 19), f=0)
    else:
        P(*[(24 + (20 if i % 2 == 0 else 11) * math.cos(i * math.pi / 8), 24 + (20 if i % 2 == 0 else 11) * math.sin(i * math.pi / 8)) for i in range(16)]); E(16, 16, 32, 32, 0); P((24, 17), (31, 24), (24, 31), (17, 24)); E(21, 21, 27, 27, 0)
    m = m.resize((48, 48), Image.BOX); on = lambda x, y: 0 <= x < 48 and 0 <= y < 48 and m.getpixel((x, y)) > 110
    t = T("d", 3, 48, 48)
    for i in range(48):
        for q, (k, pl) in enumerate(((4, "s"), (3, "s"), (1, "s"), (4, "a"), (1, "d"))):
            t(i, q, k + (q == 0), pl); t(q, i, k, pl) if q <= i <= 47 - q else 0; t(i, 47 - q, k - 1 if pl == "s" else k, pl); t(47 - q, i, k - 1 if pl == "s" else k, pl) if q <= i <= 47 - q else 0
    for x in range(5, 43):
        for y in range(5, 43):
            if on(x, y): t(x, y, 6 if not on(x, y - 1) else 5 if not on(x - 1, y) else 1 if not on(x, y + 1) else 2 if not on(x + 1, y) else 4 if (x + y) % 9 < 7 else 3, "a")
            elif on(x - 1, y - 1) or on(x, y - 1): t(x, y, 0)
            else: t(x, y, 3 if (x * 3 + y) % 13 else 2)
    return t


# ---------------------------------------------------------------- zápis
OUT, LANG, MODELS = [], {"sk_sk": {}, "en_us": {}}, {}
def dump(p, o): p.parent.mkdir(parents=True, exist_ok=True); p.write_text(json.dumps(o, ensure_ascii=False, separators=(",", ":")) + "\n")
def model(name, o): dump(A / f"models/block/{name}.json", o)
def tx(n): return f"{NS}:block/{n}"
def save(im, name): p = A / f"textures/block/{name}.png"; p.parent.mkdir(parents=True, exist_ok=True); im.save(p)


def reg(name, kind, props, sk, en, item=None, flat=False):
    OUT.append(f"{kind} {name} {props}"); LANG["sk_sk"][f"block.{NS}.{name}"] = sk; LANG["en_us"][f"block.{NS}.{name}"] = en
    if flat: dump(A / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": tx(name)}})
    dump(A / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:item/{name}" if flat else tx(item or name)}})
    if kind in ("leaves", "plant"): return
    dump(D / f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{NS}:{name}"}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def cube(name, sk, en, props, tex=None, kind="cube"):
    model(name, {"parent": "minecraft:block/cube_all", "textures": {"all": tx(tex or name)}}); dump(A / f"blockstates/{name}.json", {"variants": {"": {"model": tx(name)}}}); reg(name, kind, props, sk, en)


def axis(name, sk, en, props, end, kind="pillar"):
    model(name, {"parent": "minecraft:block/cube_column", "textures": {"side": tx(name), "end": tx(end)}})
    dump(A / f"blockstates/{name}.json", {"variants": {"axis=y": {"model": tx(name)}, "axis=x": {"model": tx(name), "x": 90, "y": 90}, "axis=z": {"model": tx(name), "x": 90}}}); reg(name, kind, props, sk, en)


def shapes(base, sk, en, props, wall=False, top=None):
    T3 = {"side": tx(base), "top": tx(top or base), "bottom": tx(top or base)}
    n = base + "_stairs"
    for suf, par in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")): model(n + suf, {"parent": f"minecraft:block/{par}", "textures": T3})
    V = {}; Y = {"east": 0, "south": 90, "west": 180, "north": 270}
    for f, y in Y.items():
        for half in ("bottom", "top"):
            for sh in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                yy = y + (0 if sh == "straight" else (-90 if half == "bottom" else 0) if sh.endswith("left") else (0 if half == "bottom" else 90))
                q = {"model": tx(n + ("" if sh == "straight" else "_inner" if "inner" in sh else "_outer"))}
                if half == "top": q["x"] = 180
                if yy % 360: q["y"] = yy % 360
                if len(q) > 1: q["uvlock"] = True
                V[f"facing={f},half={half},shape={sh}"] = q
    dump(A / f"blockstates/{n}.json", {"variants": V}); reg(n, "stairs", props + " of=" + base, sk + " – schody", en + " Stairs"); STAIRS.append(n)
    n = base + "_slab"; model(n, {"parent": "minecraft:block/slab", "textures": T3}); model(n + "_top", {"parent": "minecraft:block/slab_top", "textures": T3})
    dump(A / f"blockstates/{n}.json", {"variants": {"type=bottom": {"model": tx(n)}, "type=top": {"model": tx(n + "_top")}, "type=double": {"model": tx(base)}}}); reg(n, "slab", props, sk + " – polblok", en + " Slab"); SLABS.append(n)
    if wall:
        n = base + "_wall"
        for suf, par in (("_post", "template_wall_post"), ("_side", "template_wall_side"), ("_side_tall", "template_wall_side_tall"), ("_inventory", "wall_inventory")): model(n + suf, {"parent": f"minecraft:block/{par}", "textures": {"wall": tx(base)}})
        mp = [{"when": {"up": "true"}, "apply": {"model": tx(n + "_post")}}]
        for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            for v, s in (("low", "_side"), ("tall", "_side_tall")): mp.append({"when": {f: v}, "apply": {"model": tx(n + s), "uvlock": True, **({"y": y} if y else {})}})
        dump(A / f"blockstates/{n}.json", {"multipart": mp}); reg(n, "wall", props, sk + " – múrik", en + " Wall", n + "_inventory"); WALLS.append(n)


STAIRS, SLABS, WALLS, STONE, WOOD, LOGS, LEAVES, DIRT, SHOVEL = [], [], [], [], [], [], [], [], []


def main():
    for p in (A / "textures/block", A / "models", A / "blockstates", A / "items", D / "loot_table"): shutil.rmtree(p, ignore_errors=True)
    sheet = Image.new("RGBA", (16 * 34, 50 * len(N)), (20, 23, 29, 255))
    for i, (n, c) in enumerate(N.items()):
        P = {"s": ramp(c["stena"]), "d": ramp(c["druha"]), "a": ramp(c["doplnok"]), "g": ramp(c["ziar"]), "r": ramp(c["strecha"]), "q": ramp(c["doplnok"]), "w": ramp("5a3c30"),
             "z": ramp(c["zem"][0]), "h": ramp(c["zem"][1]), "k": ramp(c["zem"][2]), "b": ramp(c["strom"][0]), "i": ramp(c["strom"][1]), "l": ramp(c["strom"][2]), "p": ramp(c["rast"][0]), "u": ramp(c["rast"][1])}
        S, E, sd = c["sk"], c["en"], i * 101 + 7
        V = {"wall": mur(c["vzor"], sd), "dark": mur({"kvader": "kvader", "hladky": "hladky", "plech": "balvan", "ram": "planky", "omietka": "planky"}.get(c["vzor"], c["vzor"]), sd + 1, "d") if c["vzor"] not in ("ram", "omietka") else planky("d", sd),
             "trim": pas(n, c), "pillar": stlp(c), "pillar_top": vrch(), "floor": dlazba(c, sd), "panel": panel(c, sd), "lamp": lampa(c), "glass": sklo(c), "roof": krytina(c["krytina"], sd), "metal": kov(sd),
             "turf": trava(sd), "turf_side": bok(sd), "soil": zemina(sd), "rock": skala(sd, n), "log": kora(n, sd), "log_top": rez(), "planks": planky("i", sd), "leaves": listie(n, sd), "sprout": rastlina(n, 0, sd), "bloom": rastlina(n, 1, sd)}
        x = 0
        for k, t in V.items():
            im = t.img(P)
            if k == "glass": im = Image.merge("RGBA", (*im.split()[:3], Image.eval(im.convert("L"), lambda v: 255))); [im.putpixel((a, b), im.getpixel((a, b))[:3] + (255 if t.g[b][a][0] in ("d", "a") else 150,)) for a in range(16) for b in range(16)]
            save(im, f"{n}_{k}"); sheet.paste(im, ((x % 11) * 17, i * 50 + (x // 11) * 17)); x += 1
        z = znak(n, c).img(P); sheet.paste(z, (11 * 17 + 4, i * 50))
        for a in range(3):
            for b in range(3): save(z.crop((a * 16, b * 16, a * 16 + 16, b * 16 + 16)), f"{n}_crest_{b * 3 + a}")
        w = lambda a, b: (a, b)
        sn, wd = "stone", "wood"
        cube(f"{n}_wall", f"{S} múr", f"{E} Masonry", sn); shapes(f"{n}_wall", f"{S} múr", f"{E} Masonry", sn, True)
        cube(f"{n}_dark", f"{S} tmavý múr", f"{E} Dark Masonry", sn); shapes(f"{n}_dark", f"{S} tmavý múr", f"{E} Dark Masonry", sn, True)
        model(f"{n}_trim", {"parent": "minecraft:block/cube_bottom_top", "textures": {"side": tx(f"{n}_trim"), "top": tx(f"{n}_pillar_top"), "bottom": tx(f"{n}_pillar_top")}}); dump(A / f"blockstates/{n}_trim.json", {"variants": {"": {"model": tx(f"{n}_trim")}}}); reg(f"{n}_trim", "cube", sn, f"{S} ozdobný pás", f"{E} Frieze")
        axis(f"{n}_pillar", f"{S} stĺp", f"{E} Pillar", sn, f"{n}_pillar_top"); cube(f"{n}_floor", f"{S} dlažba", f"{E} Tiles", sn); shapes(f"{n}_floor", f"{S} dlažba", f"{E} Tiles", sn)
        cube(f"{n}_panel", f"{S} kazeta", f"{E} Panel", sn); cube(f"{n}_metal", f"{S} kov", f"{E} Metal", sn); shapes(f"{n}_metal", f"{S} kov", f"{E} Metal", sn)
        cube(f"{n}_lamp", f"{S} svetlo", f"{E} Lamp", "stone light=15"); model(f"{n}_glass", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent", "textures": {"all": tx(f"{n}_glass")}}); dump(A / f"blockstates/{n}_glass.json", {"variants": {"": {"model": tx(f"{n}_glass")}}}); reg(f"{n}_glass", "glass", "glass light=6", f"{S} vitráž", f"{E} Stained Glass")
        cube(f"{n}_roof", f"{S} krytina", f"{E} Roofing", sn); shapes(f"{n}_roof", f"{S} krytina", f"{E} Roofing", sn)
        for q in range(9): cube(f"{n}_crest_{q}", f"{S} znak {q + 1}/9", f"{E} Crest {q + 1}/9", sn)
        model(f"{n}_turf", {"parent": "minecraft:block/cube_bottom_top", "textures": {"side": tx(f"{n}_turf_side"), "top": tx(f"{n}_turf"), "bottom": tx(f"{n}_soil")}}); dump(A / f"blockstates/{n}_turf.json", {"variants": {"": [{"model": tx(f"{n}_turf")}, {"model": tx(f"{n}_turf"), "y": 90}, {"model": tx(f"{n}_turf"), "y": 180}, {"model": tx(f"{n}_turf"), "y": 270}]}}); reg(f"{n}_turf", "cube", "dirt", f"{S} trávnik", f"{E} Turf")
        cube(f"{n}_soil", f"{S} zem", f"{E} Soil", "dirt"); cube(f"{n}_rock", f"{S} skala", f"{E} Rock", sn); shapes(f"{n}_rock", f"{S} skala", f"{E} Rock", sn)
        axis(f"{n}_log", f"{S} kmeň", f"{E} Log", wd, f"{n}_log_top"); cube(f"{n}_planks", f"{S} dosky", f"{E} Planks", wd); shapes(f"{n}_planks", f"{S} dosky", f"{E} Planks", wd)
        model(f"{n}_leaves", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout", "textures": {"all": tx(f"{n}_leaves")}}); dump(A / f"blockstates/{n}_leaves.json", {"variants": {"": [{"model": tx(f"{n}_leaves"), "x": a, "y": b} for a in (0, 90, 180, 270) for b in (0, 90, 180, 270)]}}); reg(f"{n}_leaves", "leaves", "leaves", f"{S} list", f"{E} Leaves")
        for q, a, b in (("sprout", "tráva", "Grass"), ("bloom", "kvet", "Bloom")):
            model(f"{n}_{q}", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": tx(f"{n}_{q}")}}); dump(A / f"blockstates/{n}_{q}.json", {"variants": {"": {"model": tx(f"{n}_{q}")}}}); reg(f"{n}_{q}", "plant", "plant light=" + ("7" if n in ("dusk", "drake") and q == "bloom" else "0"), f"{S} {a}", f"{E} {b}", flat=True)
        truhla(n, P, S, E)
    LANG["sk_sk"][f"itemGroup.{NS}"] = "REALMS World"; LANG["en_us"][f"itemGroup.{NS}"] = "REALMS World"
    for l, o in LANG.items(): dump(A / f"lang/{l}.json", o)
    (D / "bloky.txt").write_text("\n".join(OUT) + "\n")
    ids = lambda f: [f"{NS}:{o.split()[1]}" for o in OUT if f(o.split())]
    tag = lambda p, v: dump(TAGS / f"block/{p}.json", {"values": v})
    tag("mineable/pickaxe", ids(lambda o: o[2] == "stone")); tag("mineable/axe", ids(lambda o: o[2] == "wood")); tag("mineable/shovel", ids(lambda o: o[2] == "dirt")); tag("mineable/hoe", ids(lambda o: o[2] == "leaves"))
    tag("stairs", ids(lambda o: o[0] == "stairs")); tag("slabs", ids(lambda o: o[0] == "slab")); tag("walls", ids(lambda o: o[0] == "wall")); tag("logs", ids(lambda o: o[1].endswith("_log"))); tag("leaves", ids(lambda o: o[0] == "leaves"))
    tag("dirt", ids(lambda o: o[2] == "dirt")); tag("base_stone_overworld", ids(lambda o: o[1].endswith("_rock"))); tag("planks", ids(lambda o: o[1].endswith("_planks")))
    tag("overworld_carver_replaceables", ids(lambda o: o[2] == "dirt" or o[1].endswith("_rock")))
    sheet = sheet.resize((sheet.width * 3, sheet.height * 3), 0); sheet.save("/tmp/w/bloky.png"); print(len(OUT), "blokov")


def truhla(n, P, S, E):
    """Truhla národa: kovaná debna s klenutým vekom a zámkom v farbe svetla."""
    s = f"{n}_chest"; im = Image.new("RGBA", (32, 32)); px = lambda x, y, p, k: im.putpixel((x, y), P[p][k])
    for y in range(32):
        for x in range(32):
            if x < 16 and y < 16: q = y % 5; px(x, y, "d", 1 if q == 4 else 4 if q == 0 else 3); (px(x, y, "a", 5 if y in (0, 11) else 3) if x in (0, 1, 13, 14, 15) or y in (0, 1, 10, 11) else None)   # bok
            elif y < 16: px(x, y, "a", 5 if (x + y) % 7 == 0 else 3 + (y % 4 == 0))        # kov
            elif x < 16: q = (y - 16) % 5; px(x, y, "d", 2 if q == 4 else 5 if q == 0 else 4); (px(x, y, "a", 4) if x in (2, 3, 12, 13) else None)   # veko zhora
            else: px(x, y, "g", 5 if 20 < x < 27 and 20 < y < 27 else 3)
    save(im, s); f = lambda a, b, c, d: {"uv": [a / 2, b / 2, c / 2, d / 2], "texture": "#t"}; M = lambda k: f(17, 1, 17 + min(14, k), 3)
    def el(x0, y0, z0, x1, y1, z1, side, top): return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": {**{q: side for q in ("north", "south", "east", "west")}, "up": top, "down": f(0, 16, 14, 30)}}
    el0 = [el(1, 0, 2, 15, 9, 14, f(0, 1, 14, 10), f(0, 16, 14, 28)), el(1, 9, 2, 15, 12, 14, f(0, 2, 14, 5), f(0, 16, 14, 28)), el(2, 12, 4, 14, 14, 12, f(2, 2, 14, 4), f(0, 16, 12, 24))]
    metal = lambda *b: el(*b, f(17, 1, 21, 5), f(17, 1, 21, 5))
    el1 = [metal(.5, 8.4, 1.5, 15.5, 9.6, 14.5), metal(3, -.0, 1.4, 5, 12.4, 14.6), metal(11, 0, 1.4, 13, 12.4, 14.6), metal(3, 12, 3.6, 5, 14.5, 12.4), metal(11, 12, 3.6, 13, 14.5, 12.4), metal(6.5, 6.5, .9, 9.5, 11, 2.2), el(7.2, 7.6, .4, 8.8, 9.6, 1.2, f(21, 21, 25, 25), f(21, 21, 25, 25))]
    model(s, {"parent": "minecraft:block/block", "textures": {"t": tx(s), "particle": tx(f"{n}_dark")}, "elements": el0 + el1})
    dump(A / f"blockstates/{s}.json", {"variants": {f"facing={d}": {"model": tx(s), **({"y": y} if y else {})} for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270), ("up", 0), ("down", 0))}})
    reg(s, "chest", "wood", f"{S} truhla", f"{E} Chest")


def planky(pal, seed):
    t = T(pal, 3); r = random.Random(seed)
    for row in range(4):
        j = (3, 11, 6, 14)[row]; k = r.choice((3, 3, 4, 2))
        for x in range(16):
            for y in range(4): t(x, row * 4 + y, k + (y == 0) - (y == 3) * 2)
            if (x * 7 + row * 3) % 9 < 4: t(x, row * 4 + 1 + row % 2, k - 1)
        for y in range(3): t(j, row * 4 + y, 1); t(j + 1, row * 4 + y, k + 1)
    return t


def kov(seed):
    t = T("a", 3); kamen(t, 0, 0, 15, 15, 3, "a")
    for i in range(1, 15):
        for y in range(1, 15):
            q = (i + y) % 14; t(i, y, 4 if q < 3 else 5 if q == 3 else 3)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)): t(x, y, 6); t(x + 0, y + 1, 1)
    return t


if __name__ == "__main__": main()
