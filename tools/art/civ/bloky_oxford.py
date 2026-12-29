#!/usr/bin/env python3
"""Vlastné celé bloky gotickej sady (univerzita, škola, dom zakuklených). Rovnaký postup ako mod World: zoznam blokov číta hra zo súboru.

Dve rodiny: `oxford_*` (medový kameň) a `noc_*` (čierny kameň, fialové sklo), spoločné drevo, knihy, stromy a ulica sú `oxford_*`.
Okno sa skladá z celých blokov: `glass` (pole), `arch` (roh oblúka, smer = strana kameňa), `peak` (vrchol); ružica a erb sú 3 × 3 bloky.
Použitie: python3 tools/art/civ/bloky_oxford.py   (deterministické) → oxford.txt, textúry, modely, stavy, preklady, korisť, značky
"""
import colorsys, json, math, random, sys
from pathlib import Path
from PIL import Image, ImageDraw
RES = Path(__file__).resolve().parents[3] / "civilization/src/main/resources"
NS = "realms_civilization"; A = RES / "assets" / NS; D = RES / "data" / NS; TAGS = RES / "data/minecraft/tags/block"
FAM = {"oxford": dict(sk="Oxfordsk", en="Oxford", s="c3b18e", t="ddd0b1", r="5b5f69", g="a9c3dc", q="e6c886", a="c9983c", d="433f49", v=("5a3f94", "2f58a8", "b8323a", "e2b13c")),
       "noc": dict(sk="Nočn", en="Night", s="45424f", t="6a6577", r="2b2934", g="8d46d2", q="c07cf0", a="a99ad0", d="17151c", v=("6d2cb4", "a03fd8", "4a3aa8", "d79af6"))}


def ramp(h):
    """Sedem odtieňov: tiene do modra, svetlá do žlta (3 = základ)."""
    r, g, b = (int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)); H, S, V = colorsys.rgb_to_hsv(r, g, b); out = []
    for k in range(-3, 4):
        t = .69 if k < 0 else .13; d = ((t - H + .5) % 1) - .5; hh = (H + d * min(.12, abs(k) * .03)) % 1 if S > .06 else H
        s = min(1, S * (1 - .06 * k)); v = V * (1 + .115 * k) if k < 0 else V + (1 - V) * .15 * k + .02 * k
        out.append(tuple(round(255 * max(0, min(1, c))) for c in colorsys.hsv_to_rgb(hh, s, max(0, min(1, v)))) + (255,))
    return out


class T:
    """Textúra ako mriežka (paleta, odtieň); None = priehľadné."""
    def __init__(s, pal, k=3, w=16, h=16): s.w, s.h = w, h; s.g = [[(pal, k)] * w for _ in range(h)]
    def __call__(s, x, y, k, pal=None):
        x %= s.w; y %= s.h; s.g[y][x] = None if k is None else (pal or (s.g[y][x] or ("s",))[0], max(0, min(6, k)))
    def add(s, x, y, d):
        q = s.g[y % s.h][x % s.w]
        if q: s(x, y, q[1] + d)
    def rect(s, x0, y0, x1, y1, k, pal=None): [s(x, y, k, pal) for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)]
    def img(s, P):
        im = Image.new("RGBA", (s.w, s.h))
        for y in range(s.h):
            for x in range(s.w):
                q = s.g[y][x]
                if q: im.putpixel((x, y), P[q[0]][q[1]] if len(P[q[0]]) > 1 else P[q[0]][0])
        return im


def spots(t, seed, n=5, box=(0, 0, 15, 15), pal=None):
    r = random.Random(seed)
    for i in range(n):
        x, y, w = r.randint(box[0], box[2] - 2), r.randint(box[1], box[3]), r.randint(2, 4)
        for a in range(w):   # jeden ťah o odtieň vedľa, nikdy jednotlivé body
            if x + a <= box[2] and t.g[y % t.h][(x + a) % t.w][1] == 3: t.add(x + a, y, 1 if i % 2 else -1)


def slab(t, x0, y0, x1, y1, k=3, pal=None):
    """Opracovaný kameň: svetlo zľava zhora, tieň vpravo dole."""
    t.rect(x0, y0, x1, y1, k, pal)
    for x in range(x0, x1 + 1): t(x, y0, k + 1, pal); t(x, y1, k - 1, pal)
    for y in range(y0 + 1, y1): t(x1, y, k - 1, pal)
    t(x1, y1, k - 2, pal)


def stone(seed):
    """Veľké pokojné kvádre: dva rady na blok, spára vždy na inom mieste."""
    t = T("s", 3); r = random.Random(seed); a = (15, 11, 4)[seed % 3]
    for row, j in ((0, a), (8, (a + 8) % 16)):
        for half in (0, 1):
            x0 = j + 1 + half * 8 if half else j + 1
        k = 3 + r.choice((0, 0, -1)) * (seed % 3 == 1)
        q = T("s", 3, 16, 8); slab(q, 0, 0, 15, 7, k); spots(q, seed * 7 + row, 3, (1, 1, 14, 5))
        for x in range(16):
            for y in range(8): t(j + 1 + x, row + y, q.g[y][x][1])
    return t


def rough(seed):
    t = T("s", 3); slab(t, 0, 0, 15, 15, 3)
    for i in range(1, 15): t(1, i, 4); t(i, 1, 5); t(i, 14, 2); t(14, i, 2)
    spots(t, seed, 6, (3, 3, 12, 12)); return t


def trim():
    """Rímsa: hladké lišty a medzi nimi rad štvorlístkov."""
    t = T("t", 3)
    for y, k in enumerate((5, 5, 3, 1, 4, 3, 3, 3, 3, 3, 3, 4, 1, 4, 3, 1)):
        for x in range(16): t(x, y, k)
    for X in (0, 8):
        for x, y in ((3, 5), (4, 5), (3, 6), (4, 6), (1, 7), (2, 7), (3, 7), (4, 7), (5, 7), (6, 7), (1, 8), (2, 8), (3, 8), (4, 8), (5, 8), (6, 8), (3, 9), (4, 9), (3, 10), (4, 10)): t(X + x, y, 1)
        t(X + 3, 7, 4); t(X + 4, 7, 4); t(X + 3, 8, 3); t(X + 4, 8, 3)
        for y in range(4, 12): t(X + 7, y, 5); t(X, y, 2)
    return t


def smooth(seed):
    t = T("t", 3); slab(t, 0, 0, 15, 15, 3); spots(t, seed, 4, (2, 2, 13, 13)); return t


def pillar():
    t = T("t", 3)
    for x, k in enumerate((1, 4, 5, 3, 1, 3, 5, 6, 5, 4, 2, 1, 4, 5, 3, 1)):
        for y in range(16): t(x, y, k)
    return t


def lancet(x, y, w, h, x0, y0):
    """Je bod vnútri lomeného okienka širokého w s vrcholom hore?"""
    a = x - x0 + .5; b = y - y0 + .5
    if not (0 < a < w and 0 < b < h): return False
    return b > w * .9 or (math.hypot(a - w, b - w * .9) < w and math.hypot(a, b - w * .9) < w)


def tracery():
    """Slepá kružba: dva lomené výklenky v hladkom kameni."""
    t = T("t", 3)
    for X in (1, 9):
        for x in range(16):
            for y in range(16):
                if lancet(x, y, 6, 14, X, 1): t(x, y, 1 if not lancet(x - 1, y, 6, 14, X, 1) or not lancet(x, y - 1, 6, 14, X, 1) else 2, "s")
                elif lancet(x + 1, y, 6, 14, X, 1) or lancet(x - 1, y, 6, 14, X, 1): t(x, y, 5)
    for x in range(16): t(x, 15, 1); t(x, 0, 5)
    return t


def pane(x, y, col=None):
    """Olovené sklo: kosoštvorce, sem-tam teplejšia tabuľka."""
    a, b = (x + y) % 8, (x - y) % 8
    if col:       # vitráž: pokojné veľké kosoštvorce v dvoch blízkych farbách
        d = abs(x % 16 - 7.5) + abs(y % 16 - 7.5)
        if 7 < d <= 8: return 1, "d"
        return (4 if x % 16 + y % 16 < 15 else 3), col[1 % len(col)] if d < 8 else col[0]
    if a == 0 or b == 0: return 2, "d"
    c = ((x + y) // 8 * 3 + (x - y) // 8) % 5
    return 4 + (a in (1, 2)) - (a > 5), (col[c % len(col)] if col else "q" if c == 2 else "g")


def glass(col=None, mull=True):
    t = T("g", 4)
    for x in range(16):
        for y in range(16):
            k, p = pane(x, y, col); t(x, y, k, p)
        if mull: pass
    for y in range(16): t(0, y, 5, "t"); t(1, y, 3, "t"); t(15, y, 2, "t"); t(14, y, 3, "t")
    for x in range(2, 14): t(x, 15, 1, "d")
    return t


def medal(col):
    """Pole vitráže so zlatým medailónom; dáva sa riedko medzi pokojné polia."""
    t = glass(col)
    for x in range(2, 14):
        for y in range(16):
            d = math.hypot(x - 7.5, y - 7.5); up = x + y < 15
            if d < 6.2: t(x, y, 1, "d")
            if d < 5.4: t(x, y, 3 + up, col[2])
            if d < 3.2: t(x, y, 4 + up, col[3])
    return t


def arch(col=None, back=False):
    """Roh lomeného oblúka: vľavo hore kameň, vpravo dole sklo."""
    t = glass(col); u = stone(3)
    for x in range(16):
        for y in range(16):
            r = math.hypot(16 - x - .5, 16 - y - .5)
            if r > 16.2: t(x, y, u.g[y][x][1], "s")
            elif r > 13: t(x, y, 5 if r > 15 else 4 if r > 14 else 1, "t")
            elif x < 2 or x > 13: k, p = pane(x, y, col); t(x, y, k, p) if x < 2 else 0
    if back: t.g = [row[::-1] for row in t.g]
    return t


def peak(col=None):
    t = glass(col); u = stone(3)
    for x in range(16):
        for y in range(16):
            a = abs(x - 7.5); r = math.hypot(a + 8.5, 16 - y - .5)   # dva oblúky, ktoré sa stretnú vo vrchole
            if r > 18.2: t(x, y, u.g[y][x][1], "s")
            elif r > 15: t(x, y, 5 if r > 17 else 4 if r > 16 else 1, "t")
    return t


def slate(seed):
    """Bridlica: štyri rady hladkých tabúľ, každá o odtieň iná."""
    t = T("r", 3); r = random.Random(seed)
    for row in range(4):
        for c in range(-1, 3):
            x0 = c * 8 + (row % 2) * 4; k = 3 + r.choice((0, 0, 1, -1))
            for a in range(8):
                for y in range(4): t(x0 + a, row * 4 + y, k + (y == 0) - 2 * (y == 3) - (a == 7))
    return t


def floor(pal, seed):
    t = T(pal, 3); slab(t, 0, 0, 15, 15, 3, pal); spots(t, seed, 6, (2, 2, 13, 13)); return t


def lamp():
    t = T("d", 2); slab(t, 0, 0, 15, 15, 3, "d")
    for x in range(2, 14):
        for y in range(2, 14):
            d = math.hypot(x - 7.5, y - 7.5); t(x, y, 6 if d < 3 else 5 if d < 5.2 else 4 if d < 7 else 3, "l")
    for i in range(2, 14): t(7, i, 3, "d"); t(8, i, 1, "d")
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)): t(x, y, 5, "a")
    return t


def ivy(seed, edge=False):
    """Kameň zarastený červeným brečtanom; edge = horný okraj porastu."""
    t = stone(seed); r = random.Random(seed + 40)
    LEAF = ((1, 0, 4), (0, 1, 4), (1, 1, 3), (2, 1, 3), (0, 2, 3), (1, 2, 2), (2, 2, 2), (1, 3, 1))
    for i in range(19 if not edge else 11):
        x, y = r.randrange(16), r.randrange(16) if not edge else r.randrange(5, 13); d = r.choice((0, 0, -1))
        for a, b, k in LEAF: t(x + a, y + b, k + d, "i") if y + b < 16 or not edge else 0
    return t


def planks(seed):
    t = T("w", 3); r = random.Random(seed)
    for row in range(4):
        j = (3, 11, 6, 14)[row]; k = r.choice((3, 3, 4, 2))
        for x in range(16):
            for y in range(4): t(x, row * 4 + y, k + (y == 0) - 2 * (y == 3))
        for y in range(3): t(j, row * 4 + y, 1)
        for a in range(5): t(j + 3 + a, row * 4 + 1 + row % 2, k - 1)
    return t


def panel():
    """Dubové obloženie: rám a v ňom lomený výklenok."""
    t = T("w", 3); slab(t, 0, 0, 15, 15, 3, "w")
    for x in range(16):
        for y in range(16):
            if lancet(x, y, 10, 12, 3, 2): t(x, y, 1 if not lancet(x - 1, y, 10, 12, 3, 2) or not lancet(x, y - 1, 10, 12, 3, 2) else 2)
            elif any(lancet(x + a, y + b, 10, 12, 3, 2) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): t(x, y, 5 if x < 9 else 4)
    return t


def beam():
    t = T("w", 2)
    for x, k in enumerate((1, 3, 4, 3, 2, 3, 3, 2, 3, 4, 3, 2, 3, 3, 2, 0)):
        for y in range(16): t(x, y, k - ((y + x * 5) % 13 == 0))
    return t


def rings():
    t = T("w", 1)
    for x in range(1, 15):
        for y in range(1, 15): t(x, y, 4 if int(max(abs(x - 7.5), abs(y - 7.5))) % 2 else 3)
    return t


def books(seed):
    t = T("w", 2); r = random.Random(seed)
    for x in range(16): t(x, 0, 4); t(x, 7, 3); t(x, 8, 1); t(x, 15, 2)
    for y0, y1 in ((1, 6), (9, 14)):
        x = 0
        while x < 16:
            w = r.choice((2, 2, 3)); p = r.choice(("b1", "b2", "b3", "b4")); top = y0 + r.choice((0, 0, 1))
            for a in range(min(w, 16 - x)):
                for y in range(y0, y1 + 1): t(x + a, y, 0 if y < top else (4 if a == 0 else 3 if a < w - 1 else 2), "w" if y < top else p)
                t(x + a, top + 1, 5, "a")
            x += w
    return t


def leaves(p, seed):
    t = T(p, 2); r = random.Random(seed)
    for i in range(6): x, y = r.randrange(16), r.randrange(16); t(x, y, None); t(x + 1, y, None); t(x, y + 1, None)
    for i in range(20):
        x, y, d = r.randrange(16), r.randrange(16), r.choice((0, 0, 1))
        for a, b, k in ((0, 0, 4), (1, 0, 3), (0, 1, 3), (1, 1, 3), (2, 1, 2), (1, 2, 1)): t(x + a, y + b, k + d)
    return t


def lawn(k):
    t = T("z", k); spots(t, 5 + k, 12); return t


def cobble(seed):
    t = T("c", 1); r = random.Random(seed)
    for row in range(4):
        for c in range(-1, 4): x0 = c * 5 + (row % 2) * 2 + (c > 1); slab(q := T("c", 3, 4, 3), 0, 0, 3, 2, r.choice((3, 3, 4, 2))); [t(x0 + a, row * 4 + b, q.g[b][a][1]) for a in range(4) for b in range(3)]
    return t


def door(top):
    t = T("w", 3)
    for x in range(16):
        for y in range(16): t(x, y, (4, 3, 3, 1)[x % 4])
    for y in ((3, 12) if not top else (12,)):
        for x in range(1, 14): t(x, y, 4, "d"); t(x, y + 1, 1, "d")
    if top:
        for x in range(16):
            for y in range(16):
                if lancet(x, y, 8, 9, 4, 1): k, p = pane(x, y); t(x, y, k, p)
                elif lancet(x + 1, y, 8, 9, 4, 1) or lancet(x - 1, y, 8, 9, 4, 1) or lancet(x, y + 1, 8, 9, 4, 1): t(x, y, 3, "d")
    else: t(12, 6, 6, "a"); t(12, 7, 5, "a"); t(12, 8, 2, "a")
    for i in range(16): t(0, i, 1); t(15, i, 1)
    return t


def rose(col):
    """Ružica 48 × 48: osem lístkov, okraj z kameňa."""
    t = T("s", 3, 48, 48); u = [stone(i) for i in range(9)]
    for x in range(48):
        for y in range(48):
            a, b = x - 23.5, y - 23.5; r = math.hypot(a, b); w = (math.degrees(math.atan2(b, a)) + 360 + 22.5) % 45 - 22.5; seg = int(((math.degrees(math.atan2(b, a)) + 360 + 22.5) % 360) // 45)
            q = u[(y // 16) * 3 + x // 16].g[y % 16][x % 16][1]; t(x, y, q)
            if r < 23.4: t(x, y, 5 if r > 21.8 else 3 if r > 20.6 else 1, "t")
            if r < 19.6:
                off = abs(math.sin(math.radians(w if abs(w) < 22.5 else 0))) * r; edge = r * math.sin(math.radians(22.5)) - r * abs(math.sin(math.radians(w)))
                k, p = 3 + (a + b < 0) + (r > 13), col[(seg + (r > 13)) % 4]; t(x, y, k, p)
                if edge < 1.1 and r > 6 or 12.2 < r < 13.4: t(x, y, 4 if a + b < 0 else 2, "t")
                if r < 6.4: t(x, y, 4 if r > 5 else (5 if r < 2.6 else 3), "t" if r > 5 else "a" if r < 2.6 else col[3])
    return t


def crest(fam):
    """Erb 48 × 48: štít s otvorenou knihou a korunou; nočný má oko a polmesiac."""
    S = 4; m = Image.new("L", (48 * S, 48 * S)); d = ImageDraw.Draw(m); P = lambda *p, f=255: d.polygon([(x * S, y * S) for x, y in p], fill=f); E = lambda a, b, c, e, f=255: d.ellipse([a * S, b * S, c * S, e * S], fill=f)
    if fam == "oxford":
        P((13, 20), (23, 23), (23, 35), (13, 32)); P((35, 20), (25, 23), (25, 35), (35, 32)); P((15, 17), (14, 8), (19, 12), (24, 6), (29, 12), (34, 8), (33, 17))
        for y in (25, 28): P((15, y - 1), (21, y + 1), (21, y + 2), (15, y), f=0); P((33, y - 1), (27, y + 1), (27, y + 2), (33, y), f=0)
    else:
        P((8, 24), (16, 17), (24, 14), (32, 17), (40, 24), (32, 31), (24, 34), (16, 31)); E(16, 16, 32, 32, 0); E(19, 19, 29, 29); E(22.5, 19, 25.5, 29, 0)
    m = m.resize((48, 48), Image.BOX); on = lambda x, y: 0 <= x < 48 and 0 <= y < 48 and m.getpixel((x, y)) > 110
    sh = lambda x, y: 4 < x < 43 and 2 < y and (y < 26 or math.hypot((x - 23.5) * 1.0, (y - 26) * 1.0) < 19.5)
    t = T("s", 3, 48, 48); u = [stone(i) for i in range(9)]
    for x in range(48):
        for y in range(48):
            t(x, y, u[(y // 16) * 3 + x // 16].g[y % 16][x % 16][1])
            if sh(x, y):
                rim = not all(sh(x + a, y + b) for a, b in ((2, 0), (-2, 0), (0, 2), (0, -2)))
                t(x, y, (5 if x + y < 46 else 2), "t") if rim else t(x, y, 3 if x < 24 else 2, "v0" if fam == "noc" else "v1")
                if on(x, y): t(x, y, 6 if not on(x, y - 1) else 5 if not on(x - 1, y) else 1 if not on(x, y + 1) else 4, "a")
                elif not rim and on(x - 1, y - 1): t(x, y, 0)
            elif sh(x - 1, y - 1): t(x, y, 1)
    return t


# ---------------------------------------------------------------- zápis
OUT, LANG, SHEET = [], {"sk_sk": {}, "en_us": {}}, []
def dump(p, o): p.parent.mkdir(parents=True, exist_ok=True); p.write_text(json.dumps(o, ensure_ascii=False, indent=1) + "\n")
def tx(n): return f"{NS}:block/oxford/{n}"
def model(n, o): dump(A / f"models/block/oxford/{n}.json", o)
def state(n, o): dump(A / f"blockstates/{n}.json", o)


def reg(n, kind, stuff, sk, en, item=None, more=""):
    OUT.append(f"{kind} {n} {stuff}{more}"); LANG["sk_sk"][f"block.{NS}.{n}"] = sk; LANG["en_us"][f"block.{NS}.{n}"] = en
    dump(A / f"items/{n}.json", {"model": {"type": "minecraft:model", "model": tx(item or n)}})
    if kind == "leaves": return
    e = {"type": "minecraft:item", "name": f"{NS}:{n}"}
    if kind == "door": e["conditions"] = [{"condition": "minecraft:block_state_property", "block": f"{NS}:{n}", "properties": {"half": "lower"}}]
    dump(D / f"loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [e], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def cube(n, sk, en, stuff="stone", variants=0, more="", kind="cube", **tex):
    names = [f"{n}_{i}" for i in range(variants)] if variants else [n]
    for q in names: model(q, {"parent": "minecraft:block/cube_bottom_top", "textures": {k: tx(v) for k, v in tex.items()}} if tex else {"parent": "minecraft:block/cube_all", "textures": {"all": tx(q)}})
    state(n, {"variants": {"": [{"model": tx(q)} for q in names] if variants else {"model": tx(n)}}}); reg(n, kind, stuff, sk, en, names[0], more)


def axis(n, sk, en, stuff, end):
    model(n, {"parent": "minecraft:block/cube_column", "textures": {"side": tx(n), "end": tx(end)}})
    state(n, {"variants": {"axis=y": {"model": tx(n)}, "axis=x": {"model": tx(n), "x": 90, "y": 90}, "axis=z": {"model": tx(n), "x": 90}}}); reg(n, "pillar", stuff, sk, en)


def sided(n, sk, en, stuff, front, back, side, more="", kind="facing"):
    """Kocka s predkom na juh a zrkadlovým zadkom; otočenie podľa smeru."""
    model(n, {"parent": "minecraft:block/cube", "textures": {"particle": tx(side), "south": tx(front), "north": tx(back), "east": tx(side), "west": tx(side), "up": tx(side), "down": tx(side)}})
    state(n, {"variants": {f"facing={f}": {"model": tx(n), **({"y": y} if y else {})} for f, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270))}}); reg(n, kind, stuff, sk, en, None, more)


def shapes(base, tex, sk, en, stuff="stone", wall=False):
    t3 = {k: tx(tex) for k in ("side", "top", "bottom")}; n = base + "_stairs"
    for suf, par in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")): model(n + suf, {"parent": f"minecraft:block/{par}", "textures": t3})
    V = {}
    for f, y in dict(east=0, south=90, west=180, north=270).items():
        for half in ("bottom", "top"):
            for sh in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                yy = (y + (0 if sh == "straight" else (-90 if half == "bottom" else 0) if sh.endswith("left") else (0 if half == "bottom" else 90))) % 360
                q = {"model": tx(n + ("" if sh == "straight" else "_inner" if "inner" in sh else "_outer")), **({"x": 180} if half == "top" else {}), **({"y": yy} if yy else {})}
                V[f"facing={f},half={half},shape={sh}"] = q | ({"uvlock": True} if len(q) > 1 else {})
    state(n, {"variants": V}); reg(n, "stairs", stuff, sk + " – schody", en + " Stairs", None, " of=" + base)
    n = base + "_slab"; model(n, {"parent": "minecraft:block/slab", "textures": t3}); model(n + "_top", {"parent": "minecraft:block/slab_top", "textures": t3})
    state(n, {"variants": {"type=bottom": {"model": tx(n)}, "type=top": {"model": tx(n + "_top")}, "type=double": {"model": tx(tex)}}}); reg(n, "slab", stuff, sk + " – polblok", en + " Slab")
    if wall:
        n = base + "_wall"
        for suf, par in (("_post", "template_wall_post"), ("_side", "template_wall_side"), ("_side_tall", "template_wall_side_tall"), ("_inventory", "wall_inventory")): model(n + suf, {"parent": f"minecraft:block/{par}", "textures": {"wall": tx(tex)}})
        mp = [{"when": {"up": "true"}, "apply": {"model": tx(n + "_post")}}] + [{"when": {f: v}, "apply": {"model": tx(n + s), "uvlock": True, **({"y": y} if y else {})}} for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)) for v, s in (("low", "_side"), ("tall", "_side_tall"))]
        state(n, {"multipart": mp}); reg(n, "wall", stuff, sk + " – múrik", en + " Wall", n + "_inventory")


def main():
    common = {"w": ramp("6b4a30"), "l": ramp("ffd88a"), "i": ramp("9c2f35"), "l1": ramp("c4602c"), "l2": ramp("d99a35"), "z": ramp("8b8a55"), "c": ramp("8c8a8c"), "b1": ramp("7a2e33"), "b2": ramp("33456e"), "b3": ramp("5c3d63"), "b4": ramp("8a6236")}
    for p in ("textures", "models"):
        d = A / p / "block/oxford"; [f.unlink() for f in d.glob("*")] if d.exists() else d.mkdir(parents=True)
    def save(name, t, P, clear=()):
        im = t.img(P)
        if clear:
            for x in range(t.w):
                for y in range(t.h):
                    if t.g[y][x] and t.g[y][x][0] in clear: im.putpixel((x, y), im.getpixel((x, y))[:3] + (205,))
        if t.w == t.h == 48:
            for a in range(3):
                for b in range(3): im.crop((a * 16, b * 16, a * 16 + 16, b * 16 + 16)).save(A / f"textures/block/oxford/{name}_{b * 3 + a}.png")
        else: im.save(A / f"textures/block/oxford/{name}.png")
        SHEET.append((name, im))
    G = ("g", "q", "v0", "v1", "v2", "v3"); LIT = " light=7"
    for f, c in FAM.items():
        P = common | {k: ramp(c[k]) for k in "strgqad"} | {f"v{i}": ramp(v) for i, v in enumerate(c["v"])}; S, E = c["sk"], c["en"]; V = ["v0", "v1", "v2", "v3"]; y, a, e = ("ý", "á", "é")
        for i in range(3): save(f"{f}_stone_{i}", stone(i), P); save(f"{f}_ivy_{i}", ivy(i), P)
        cube(f"{f}_stone", S + y + " kameň", E + " Stone", variants=3)
        shapes(f"{f}_stone", f"{f}_stone_0", S + y + " kameň", E + " Stone", wall=True)
        cube(f"{f}_ivy", "Brečtan na kameni" if f == "oxford" else "Brečtan na nočnom kameni", E + " Ivy", variants=3)
        for n, t, sk, en in (("ivy_top", ivy(1, True), "Okraj brečtanu" if f == "oxford" else "Okraj nočného brečtanu", "Ivy Edge"), ("quoin", rough(4), S + y + " nárožný kameň", "Quoin"), ("trim", trim(), S + a + " rímsa", "Moulding"), ("smooth", smooth(6), S + y + " hladký kameň", "Smooth Stone"),
                             ("tracery", tracery(), S + a + " kružba", "Tracery"), ("slate", slate(8), S + a + " bridlica", "Slate"), ("floor", floor("t", 9), S + a + " svetlá dlažba", "Light Tile"), ("floor_dark", floor("d", 10), S + a + " tmavá dlažba", "Dark Tile")):
            save(f"{f}_{n}", t, P); cube(f"{f}_{n}", sk, f"{E} {en}")
            if n in ("smooth", "slate"): shapes(f"{f}_{n}", f"{f}_{n}", sk, f"{E} {en}", wall=n == "smooth")
        save(f"{f}_pillar", pillar(), P); axis(f"{f}_pillar", S + y + " zväzkový stĺp", E + " Clustered Pillar", "stone", f"{f}_smooth")
        save(f"{f}_lamp", lamp(), P | ({"l": ramp("c98af8")} if f == "noc" else {})); cube(f"{f}_lamp", S + y + " lampáš", E + " Lamp", more=" light=15")
        for kind, col, sk, en in (("glass", None, "okno", "Window"), ("vitraz", V, "vitráž", "Stained Window")):
            save(f"{f}_{kind}", glass(col), P, G); save(f"{f}_{kind}_peak", peak(col), P, G); save(f"{f}_{kind}_arch", arch(col), P, G); save(f"{f}_{kind}_arch_back", arch(col, True), P, G)
            if col: save(f"{f}_{kind}_medal", medal(col), P, G); cube(f"{f}_{kind}_medal", f"{S}{a} vitráž s medailónom", f"{E} Stained Medallion", "glass", more=LIT, kind="glass")
            sx = {"glass": e, "vitraz": a}[kind]
            cube(f"{f}_{kind}", f"{S}{sx} {sk}", f"{E} {en}", "glass", more=LIT, kind="glass"); cube(f"{f}_{kind}_peak", f"{S}{sx} {sk} – vrchol oblúka", f"{E} {en} Peak", "glass", more=LIT, kind="glass")
            sided(f"{f}_{kind}_arch", f"{S}{sx} {sk} – roh oblúka", f"{E} {en} Arch", "glass", f"{f}_{kind}_arch", f"{f}_{kind}_arch_back", f"{f}_smooth", LIT)
        save(f"{f}_rose", rose(V), P, G); save(f"{f}_crest", crest(f), P)
        for i in range(9):
            b, q = divmod(i, 3); sided(f"{f}_rose_{i}", f"{S}{a} ružica {i + 1}/9", f"{E} Rose Window {i + 1}/9", "glass", f"{f}_rose_{i}", f"{f}_rose_{b * 3 + 2 - q}", f"{f}_smooth", LIT)
            sided(f"{f}_crest_{i}", f"{S}{y} erb {i + 1}/9", f"{E} Crest {i + 1}/9", "stone", f"{f}_crest_{i}", f"{f}_stone_0", f"{f}_stone_0")
        for h in ("top", "bottom"): save(f"{f}_door_{h}", door(h == "top"), P)
        n = f"{f}_door"; tex = {h: tx(f"{f}_door_{h}") for h in ("top", "bottom")}; V2 = {}
        for h in ("bottom", "top"):
            for s in ("left", "left_open", "right", "right_open"): model(f"{n}_{h}_{s}", {"parent": f"minecraft:block/door_{h}_{s}", "textures": tex})
        for fc, y0 in dict(east=0, south=90, west=180, north=270).items():
            for half, h in (("lower", "bottom"), ("upper", "top")):
                for hinge in ("left", "right"):
                    for o in (False, True):
                        yy = (y0 + (0 if not o else 90 if hinge == "left" else 270)) % 360
                        V2[f"facing={fc},half={half},hinge={hinge},open={str(o).lower()}"] = {"model": tx(f"{n}_{h}_{hinge}" + ("_open" if o else "")), **({"y": yy} if yy else {})}
        state(n, {"variants": V2}); reg(n, "door", "wood", S + e + " dvere", E + " Door", f"{n}_top_left")
    P = common | {k: ramp(FAM["oxford"][k]) for k in "strgqad"}
    save("oxford_planks", planks(3), P); cube("oxford_planks", "Tmavý dub", "Dark Oak Boards", "wood"); shapes("oxford_planks", "oxford_planks", "Tmavý dub", "Dark Oak Boards", "wood")
    save("oxford_panel", panel(), P); cube("oxford_panel", "Dubové obloženie", "Oak Panelling", "wood")
    save("oxford_beam", beam(), P); save("oxford_beam_top", rings(), P); axis("oxford_beam", "Dubový trám", "Oak Beam", "wood", "oxford_beam_top")
    for i in range(3): save(f"oxford_books_{i}", books(i + 3), P)
    for i in range(3): model(f"oxford_books_{i}", {"parent": "minecraft:block/cube_column", "textures": {"side": tx(f"oxford_books_{i}"), "end": tx("oxford_planks")}})
    state("oxford_books", {"variants": {"": [{"model": tx(f"oxford_books_{i}")} for i in range(3)]}}); reg("oxford_books", "cube", "wood", "Knižnica zo starých kníh", "Old Library Shelf", "oxford_books_0")
    for i in range(2): save(f"oxford_street_{i}", cobble(i), P); save(f"oxford_lawn_{i}", lawn(3 + i), P)
    cube("oxford_street", "Mestská dlažba", "College Street", variants=2)
    for i, (sk, en) in enumerate((("Strihaný trávnik, tmavý pás", "Mown Lawn, Dark"), ("Strihaný trávnik, svetlý pás", "Mown Lawn, Light"))): cube(f"oxford_lawn_{i}", sk, en, "dirt")
    for i, (sk, en) in enumerate((("Jesenné lístie, medené", "Autumn Leaves, Copper"), ("Jesenné lístie, zlaté", "Autumn Leaves, Gold")), 1): save(f"oxford_leaves_{i}", leaves(f"l{i}", i), P); cube(f"oxford_leaves_{i}", sk, en, "leaves", kind="leaves")
    import bloky_aula, bloky_skola; me = sys.modules[__name__]; bloky_skola.build(me, save, common, bloky_aula.build(me, save, common))
    (D / "bloky").mkdir(exist_ok=True); (D / "bloky/oxford.txt").write_text("\n".join(OUT) + "\n")
    own = lambda v: isinstance(v, str) and v.startswith((f"{NS}:oxford_", f"{NS}:noc_"))
    R = [o.split() for o in OUT]
    for tag, f in {"mineable/pickaxe": lambda o: o[2] == "stone", "mineable/axe": lambda o: o[2] == "wood", "mineable/shovel": lambda o: o[2] == "dirt", "mineable/hoe": lambda o: o[2] == "leaves", "stairs": lambda o: o[0] == "stairs", "slabs": lambda o: o[0] == "slab", "walls": lambda o: o[0] == "wall", "doors": lambda o: o[0] == "door", "leaves": lambda o: o[0] == "leaves"}.items():
        p = TAGS / f"{tag}.json"; v = json.loads(p.read_text())["values"] if p.exists() else []; dump(p, {"values": [x for x in v if not own(x)] + [f"{NS}:{o[1]}" for o in R if f(o)]})
    for code, e in LANG.items():
        p = A / f"lang/{code}.json"; cur = {k: v for k, v in json.loads(p.read_text()).items() if not k.startswith((f"block.{NS}.oxford_", f"block.{NS}.noc_"))}; p.write_text(json.dumps(cur | e, ensure_ascii=False, indent=2) + "\n")
    print(len(OUT), "blokov", len(SHEET), "textúr"); return SHEET


if __name__ == "__main__":
    main()
    if len(sys.argv) > 1:       # náhľad textúr 3 × 3 vedľa seba
        W = Image.new("RGBA", (12 * 52, (len(SHEET) + 11) // 12 * 52), (20, 18, 26, 255))
        for i, (n, im) in enumerate(SHEET):
            q = Image.new("RGBA", (48, 48)); [q.paste(im, (a, b)) for a in range(0, 48, im.width) for b in range(0, 48, im.height)]; W.paste(q, (i % 12 * 52 + 2, i // 12 * 52 + 2), q)
        W.resize((W.width * 3, W.height * 3), 0).save(sys.argv[1])
