#!/usr/bin/env python3
"""Fasády mesta v štýle moderný stredovek a antika (docs/civilization/33): mramor, tehla, omietky, stĺpy, oblúky, mozaika,
vysoké okná, markízy, zástavy, lampáše, girlandy. Predok kusa je v pláne na juhu (+z), ľavá strana pri pohľade zvonka je −x.

Použitie: python3 tools/art/civ/bloky_mesto.py   (deterministické, žiadne cudzie aktíva; po ostatných bloky_*.py)
"""
import json, math, random, sys
from pathlib import Path
from PIL import Image
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
from bloky_c2 import ASSETS, DATA, RES, dump

NS = "realms_civilization"
TEX = ASSETS / "textures/block/town"
TURN = {"south": 0, "west": 90, "north": 180, "east": 270}
PLASTER = {"cream": ((234, 218, 184), "krémová", "Cream"), "sky": ((134, 172, 194), "belasá", "Sky"), "ochre": ((218, 172, 100), "okrová", "Ochre"),
           "rose": ((212, 150, 136), "ružová", "Rose"), "sage": ((156, 174, 138), "šalviová", "Sage")}
CLOTH = {"red": ((178, 32, 46), "červená", "Red"), "teal": ((30, 112, 134), "tyrkysová", "Teal"), "gold": ((216, 154, 42), "zlatá", "Gold")}


# ---------------------------------------------------------------- textúry
def rgb(c, k=1.0): return tuple(max(0, min(255, round(v * k))) for v in c)


def field(seed, cells=4):
    """Hladké škvrny 16 × 16, ktoré nadväzujú; hodnoty 0..1."""
    r = random.Random(seed); g = [[r.random() for _ in range(cells)] for _ in range(cells)]
    out = {}
    for x in range(16):
        for y in range(16):
            u, v = x * cells / 16, y * cells / 16
            i, j, a, b = int(u), int(v), u % 1, v % 1
            q = lambda m, n: g[m % cells][n % cells]
            out[x, y] = (q(i, j) * (1 - a) + q(i + 1, j) * a) * (1 - b) + (q(i, j + 1) * (1 - a) + q(i + 1, j + 1) * a) * b
    return out


def plain(c, seed, spread=.07, steps=4, cells=5):
    """Pokojný materiál: niekoľko odtieňov v súvislých plôškach."""
    f = field(seed, cells); im = Image.new("RGB", (16, 16))
    for (x, y), v in f.items(): im.putpixel((x, y), rgb(c, 1 - spread / 2 + spread * round(v * (steps - 1)) / (steps - 1)))
    return im


def ashlar(c, seed):
    """Veľký kváder: svetlá horná hrana, tmavšia škára dole a vpravo."""
    im = plain(c, seed, .06)
    for i in range(16):
        im.putpixel((i, 0), rgb(c, 1.05)); im.putpixel((i, 15), rgb(c, .86)); im.putpixel((15, i), rgb(c, .89))
    return im


def brick(c, mortar, seed):
    r = random.Random(seed); im = Image.new("RGB", (16, 16), mortar)
    for row in range(4):
        for k in range(-1, 3):
            x0, t = k * 8 + (row % 2) * 4, rgb(c, r.uniform(.86, 1.1))
            for x in range(x0, x0 + 7):
                for y in range(3):
                    if 0 <= x % 16 < 16: im.putpixel((x % 16, row * 4 + y), rgb(t, 1.08 if y == 0 else .92 if y == 2 else 1))
    return im


def paving(c, seed):
    im = plain(c, seed, .07, 4, 3)
    for i in range(16):
        for p in ((i, 0), (0, i)): im.putpixel(p, rgb(c, 1.05))
        for p in ((i, 15), (15, i)): im.putpixel(p, rgb(c, .74))
    return im


def glass(c, a):
    im = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16): im.putpixel((x, y), (*rgb(c, 1.06 if (x + y) % 16 in (3, 4, 8) else 1), a))
    return im


def wood(c, seed):
    r = random.Random(seed); im = Image.new("RGB", (16, 16))
    for x in range(16):
        k = r.uniform(.86, 1.08)
        for y in range(16): im.putpixel((x, y), rgb(c, k * (r.uniform(.9, .96) if r.random() < .1 else 1)))
    return im


def textures():
    MARBLE = (230, 220, 200)
    T = {"marble": ashlar(MARBLE, 1), "marble_plain": plain(MARBLE, 2, .05), "marble_dark": plain((205, 192, 168), 3, .06), "brick_red": brick((176, 70, 44), (108, 44, 32), 5), "brick_amber": brick((200, 132, 78), (142, 88, 54), 6),
         "paving_0": paving((210, 200, 181), 7), "paving_1": paving((202, 192, 173), 8), "paving_2": paving((216, 207, 189), 9), "dark_wood": wood((92, 58, 34), 10), "iron": plain((42, 46, 54), 11, .14),
         "gold": plain((217, 168, 58), 12, .16), "tile_blue": plain((47, 104, 164), 13, .12), "white": plain((246, 242, 230), 14, .04), "cream_wood": plain((240, 230, 208), 15, .05), "warm": glass((255, 226, 166), 212), "fan": glass((255, 201, 138), 214),
         "glow": plain((255, 214, 118), 16, .1), "clock_face": plain((248, 240, 220), 17, .03), "leaf": plain((82, 126, 62), 18, .3), "bloom": Image.new("RGB", (16, 16)), "apple": plain((190, 44, 40), 19, .24), "orange": plain((226, 134, 36), 20, .2),
         "bread": plain((206, 146, 74), 21, .22), "bottle_a": plain((92, 172, 206), 22, .14), "bottle_b": plain((190, 116, 206), 23, .14), "pink": plain((222, 62, 122), 24, .1)}
    for x in range(16):
        for y in range(16): T["bloom"].putpixel((x, y), ((224, 48, 90), (246, 242, 234), (242, 193, 46), (224, 48, 90))[(x // 4 + y // 4) % 4])
    for n, (c, _, _) in PLASTER.items(): T["plaster_" + n] = plain(c, 30 + len(n), .06)
    for n, (c, _, _) in CLOTH.items(): T["cloth_" + n] = plain(c, 40 + len(n), .1)
    T["stone_dark"], T["copper"], T["ember"] = plain((104, 100, 98), 50, .16), plain((196, 112, 74), 51, .16), plain((255, 150, 52), 52, .3)
    T["door_top"], T["door_bottom"] = bronze_door(True), bronze_door(False)
    # Prúd vody: osem snímok, pruhy tečú nadol.
    r = random.Random(53); rows = [[r.random() for _ in range(16)] for _ in range(16)]; stream = Image.new("RGBA", (16, 128))
    for k in range(8):
        for x in range(16):
            for y in range(16):
                v = rows[(y - 2 * k) % 16][x] * .5 + rows[(y - 2 * k) % 16][x // 3] * .5
                stream.putpixel((x, k * 16 + y), (*((214, 240, 250) if v > .72 else (120, 190, 224) if v > .4 else (74, 150, 200)), 190))
    T["stream"] = stream
    TEX.mkdir(parents=True, exist_ok=True)
    for old in list(TEX.glob("*.png")) + list(TEX.glob("*.mcmeta")): old.unlink()
    for n, im in T.items(): im.save(TEX / f"{n}.png")
    dump(TEX / "stream.png.mcmeta", {"animation": {"frametime": 2}})


def bronze_door(top):
    """Krídlo bronzových dverí: rám, dve kazety s ružicou a v spodnej polovici kľučka."""
    im = plain((168, 116, 46), 54, .14)
    lite, dark = (222, 172, 84), (104, 66, 26)
    for i in range(16):
        for q in ((0, i), (15, i)) + (((i, 0),) if top else ((i, 15),)): im.putpixel(q, dark)
    for y0 in (2, 9):
        for x in range(3, 13):
            for y in range(y0, y0 + 6): im.putpixel((x, y), lite if x == 3 or y == y0 else dark if x == 12 or y == y0 + 5 else (142, 94, 36))
        for q in ((7, y0 + 2), (8, y0 + 2), (7, y0 + 3), (8, y0 + 3)): im.putpixel(q, (240, 200, 110))
    if not top:
        for y in (0, 1): im.putpixel((13, y), (250, 220, 140))
    return im


# ---------------------------------------------------------------- modely
class M:
    """Model z kvádrov; textúra drží mriežku bloku, takže susedné kusy nadväzujú."""
    def __init__(self, particle, ao=True): self.e, self.t, self.ao = [], {"particle": particle}, ao

    def box(self, x0, y0, z0, x1, y1, z1, tex, rot=None, em=0, skip=(), cull=False):
        """rot = (os, uhol, bod); skip = plochy, ktoré nevidno."""
        self.t[tex] = tex
        def span(a, b):
            """Rozsah v textúre 0..16: posunie sa, aby neprešiel cez okraj."""
            if b - a >= 16: return 0, 16
            m = a % 16; m = min(m, 16 - (b - a)); return round(m, 3), round(m + b - a, 3)
        (u0, u1), (w0, w1), (v0, v1) = span(x0, x1), span(z0, z1), span(16 - y1, 16 - y0)
        n0, n1 = span(16 - x1, 16 - x0); e0, e1 = span(16 - z1, 16 - z0)
        uv = {"south": [u0, v0, u1, v1], "north": [n0, v0, n1, v1], "east": [e0, v0, e1, v1], "west": [w0, v0, w1, v1], "up": [u0, w0, u1, w1], "down": [u0, w0, u1, w1]}
        faces = {}
        for f, q in uv.items():
            if f in skip: continue
            faces[f] = {"uv": q, "texture": "#" + tex}
            if cull and {"south": z1 == 16, "north": z0 == 0, "east": x1 == 16, "west": x0 == 0, "up": y1 == 16, "down": y0 == 0}[f]: faces[f]["cullface"] = f
        r3 = lambda v: [round(q, 3) for q in v]
        o = {"from": r3((x0, y0, z0)), "to": r3((x1, y1, z1)), "faces": faces}
        if rot: o["rotation"] = {"axis": rot[0], "angle": round(rot[1], 2), "origin": r3(rot[2])}
        if em: o["light_emission"] = em
        self.e.append(o)
        return self

    def cube(self, tex): return self.box(0, 0, 0, 16, 16, 16, tex, cull=True)
    def relief(self, x0, y0, x1, y1, d, tex, z=16, **k): return self.box(x0, y0, z, x1, y1, z + d, tex, skip=("north",), **k)

    def save(self, name):
        tr = ("warm", "fan", "stream")
        path = lambda t: {"force_translucent": True, "sprite": f"{NS}:block/town/{t}"} if t in tr else f"{NS}:block/town/{t}"
        dump(ASSETS / f"models/block/town/{name}.json", {"parent": "minecraft:block/block", "ambientocclusion": self.ao, "textures": {a: path(t) for a, t in self.t.items()}, "elements": self.e})


def column(part):
    m = M("marble").cube("marble")
    if part in (0, 1):
        m.relief(0, 0, 16, 3, 6, "marble_plain").relief(1, 3, 15, 5, 5, "marble_dark").relief(2, 5, 14, 6.5, 4.4, "marble_plain")
    lo, hi = (6.5 if part in (0, 1) else 0), (7.5 if part in (0, 3) else 16)
    m.relief(3, lo, 13, hi, 3, "marble_dark")
    for a in (3, 5.7, 8.4, 11.1): m.relief(a, lo, a + 1.9, hi, 4, "marble_plain")
    if part in (0, 3):
        m.relief(2, 7.5, 14, 9, 4.8, "gold").relief(2.5, 9, 13.5, 11, 4.4, "marble_plain").relief(1, 11, 15, 13, 5.4, "marble_dark").relief(-1, 13, 17, 16, 6.6, "marble_plain")
        for a in (1.2, 11.8): m.relief(a, 9.4, a + 3, 11.4, 5.8, "gold")
    return m


def mosaic():
    """Vlys s modro-zlatou mozaikou a vystupujúcou rímsou; nad arkádou."""
    m = M("marble").cube("marble")
    m.relief(0, 0, 16, 2, 2.6, "marble_dark").relief(0, 2, 16, 9.5, 1.6, "marble_plain").relief(0, 9.5, 16, 11.5, 3.6, "marble_dark").relief(0, 11.5, 16, 14, 5.4, "marble_plain").relief(0, 14, 16, 16, 6.6, "marble_plain")
    for i in range(4): m.relief(i * 4 + .5, 4, i * 4 + 3.5, 7.4, .7, ("tile_blue", "gold")[i % 2], z=17.6)
    return m


def cornice():
    m = M("marble").cube("marble")
    m.relief(0, 3, 16, 5, 1.4, "marble_dark").relief(0, 8, 16, 10, 2.4, "marble_dark").relief(0, 10, 16, 13, 4, "marble_plain").relief(0, 13, 16, 16, 5.6, "marble_plain")
    for i in range(4): m.relief(i * 4 + 1, 5.6, i * 4 + 3, 8, 2.2, "marble_plain")
    return m


def grid(m, y1=16, z=7, tex="iron", glass="warm", cols=(0, 8, 16), rows=(0, 8, 16), t=.6):
    """Zasklenie s priečkami; okraje sú polovičné, aby susedné tabule nadväzovali."""
    m.box(0, 0, z + .8, 16, y1, z + 1.2, glass, em=9, skip=("east", "west", "up", "down"))
    for c in cols: m.box(max(0, c - t), 0, z, min(16, c + t), y1, z + 2, tex)
    for r in rows:
        if r <= y1: m.box(0, max(0, r - t), z + .1, 16, min(y1, r + t), z + 1.9, tex, skip=("east", "west"))
    return m


def arch(part, open=False):
    """Oblúk so zasklením, alebo otvorený s klenákmi z oboch strán. 0 = na jeden blok (nad dvere), 1/2/3 = ľavá, stredná a pravá časť oblúka na tri bloky."""
    m = M("marble")
    R, rise, cx = (6.6, 9, 8) if part == 0 else (23, 11.5, {1: 24, 2: 8, 3: -8}[part])
    if not open: grid(m, glass="fan" if part == 0 else "warm")
    h = lambda x: rise * math.sqrt(max(0, 1 - ((x - cx) / R) ** 2))
    x = 0
    while x < 16:                                                          # výplň nad oblúkom, rovnaké výšky spolu
        y, e = round(h(x + .5) * 2) / 2, x + 1
        while e < 16 and round(h(e + .5) * 2) / 2 == y: e += 1
        m.box(x, y, 0 if open else 4, e, 16, 16, "marble", skip=[f for f, on in (("west", x > 0 and h(x - .5) <= y), ("east", e < 16 and h(e + .5) <= y)) if on])
        x = e
    n, d = (7, 3) if part == 0 else (13, 3.4)
    for i in range(n):                                                     # klenáky
        a = math.pi * (i + .5) / n
        px, py = cx - math.cos(a) * (R + d / 2 - .6), math.sin(a) * (rise + d / 2 - .6)
        if part and not 0 <= px < 16: continue
        tx, ty = math.sin(a) * R, math.cos(a) * rise
        w, key = math.pi * (math.hypot(tx, ty)) / n * 1.04, i == n // 2
        ang = math.degrees(math.atan2(ty, tx))
        m.box(px - w / 2, py - d / 2 - (.6 if key else 0), 15, px + w / 2, py + d / 2 + (1.2 if key else 0), 18.6 if key else 17.4 if i % 2 else 18, "gold" if key and part == 0 else "marble_dark" if i % 2 else "marble_plain", rot=("z", ang, (px, py, 16)), skip=("north",))
        if open: m.box(px - w / 2, py - d / 2, -1.6, px + w / 2, py + d / 2 + (1 if key else 0), 1, "marble_dark" if i % 2 else "marble_plain", rot=("z", ang, (px, py, 0)), skip=("south",))
    return m


def glazing(): return grid(M("iron"))


def window(part, tex, trim):
    """Okno na dva bloky v kamennom (trim) alebo drevenom ráme; 0 = na jeden blok, 1 = spodok, 3 = vrch, 2 = stred."""
    m = M(tex, True)
    lo, hi = part in (0, 1), part in (0, 3)
    a, b = (2 if lo else 0), (14 if hi else 16)
    m.box(1.8, a, 9.2, 14.2, b, 9.6, "warm", em=9, skip=("east", "west", "up", "down"))
    m.box(0, 0, 0, 1.8, 16, 16, trim, cull=True).box(14.2, 0, 0, 16, 16, 16, trim, cull=True)
    if lo: m.box(1.8, 0, 0, 14.2, 2, 16, trim, skip=("east", "west"), cull=True)
    if hi: m.box(1.8, 14, 0, 14.2, 16, 16, trim, skip=("east", "west"), cull=True)
    m.box(7.3, a, 8.6, 8.7, b, 10.4, tex)
    for y in ((10,) if part == 1 else (7,) if part in (0, 3) else (8,)): m.box(1.8, y - .6, 8.7, 14.2, y + .6, 10.3, tex, skip=("east", "west"))
    for x0, x1 in ((1.8, 2.8), (13.2, 14.2)): m.box(x0, a, 8.6, x1, b, 10.4, tex)
    if trim == "marble_plain":
        for x0, x1 in ((-2, .8), (15.2, 18)): m.relief(x0, 0, x1, 16, 1.6, "marble_plain")
        if lo: m.relief(-3, -1.5, 19, 1, 4, "marble_plain").relief(-1.5, -3.5, 17.5, -1.5, 2.4, "marble_dark")
        if hi:
            m.relief(-3.5, 16, 19.5, 18, 4, "marble_plain")
            for i in range(4): m.relief(-2.4 + i * 2.6, 18 + i * 1.2, 18.4 - i * 2.6, 19.2 + i * 1.2, 3.4 - i * .3, "marble_plain" if i % 2 else "marble_dark")
    else:
        for x0, x1 in ((-1, .8), (15.2, 17)): m.relief(x0, 0, x1, 16, 1.2, "dark_wood")
        if lo: m.relief(-2, -1, 18, 1, 3, "dark_wood")
        if hi: m.relief(-2, 15, 18, 17, 2.4, "dark_wood")
    return m


def awning(part, c):
    """Pruhovaná markíza pred stenou (stena je na z = 0)."""
    m = M("cloth_" + c, False)
    for i in range(4):
        t = "white" if i % 2 else "cloth_" + c
        m.box(i * 4, 13, 0, i * 4 + 4, 14, 17.6, t, rot=("x", 26, (8, 14, 0)))
        m.box(i * 4, 2.4, 15.2, i * 4 + 4, 6.2, 15.8, t).box(i * 4 + .7, 1.4, 15.2, i * 4 + 3.3, 2.4, 15.8, t)
    m.box(0, 13.6, 0, 16, 15.2, 1.6, "dark_wood")
    for x, on in ((.4, part in (0, 1)), (14.8, part in (0, 3))):
        if on: m.box(x, 5, 0, x + .8, 6, 15.4, "iron").box(x, 5, 0, x + .8, 14, .8, "iron")
    return m


def banner(part, c):
    m = M("cloth_" + c, False)
    lo, hi = part in (0, 1), part in (0, 3)
    top, bot = (13 if hi else 16), (5 if lo else 0)
    if hi: m.box(1.5, 13, 1.6, 14.5, 14.4, 3, "gold").box(.6, 12.6, 1.2, 1.8, 14.8, 3.4, "gold").box(14.2, 12.6, 1.2, 15.4, 14.8, 3.4, "gold").box(7.4, 13.2, 0, 8.6, 14.2, 1.6, "iron")
    m.box(3, bot, 2, 13, top, 2.6, "cloth_" + c).box(6.6, bot, 1.9, 9.4, top, 2.8, "gold")
    if lo:
        for i in range(3): m.box(4.6 + i * 1.6, bot - 1.4 * (i + 1), 2, 11.4 - i * 1.6, bot - 1.4 * i, 2.6, "gold" if i == 2 else "cloth_" + c)
    return m


def flower_box():
    m = M("dark_wood", False)
    m.box(.5, 8.6, 0, 15.5, 13, 5, "dark_wood").box(0, 12.6, 0, 16, 13.6, 5.6, "dark_wood")
    for x in (2.5, 12.5): m.box(x, 6.4, 0, x + 1, 8.6, 3.6, "iron")
    r = random.Random(3)
    for i in range(7):
        x, y = .8 + i * 2.1, r.uniform(15, 16.8)
        m.box(x, 13.6, .8 + i % 2, x + 2, y, 3.4 + i % 2, "leaf")
        if i % 3 != 1: m.box(x + .2, y, 1.4 + i % 2, x + 1.9, y + 1.6, 3 + i % 2, "bloom")
        if i % 2: m.box(x, 10, 5, x + 1.4, 13.6, 6, "leaf")
    return m


def lantern():
    m = M("iron", False)
    m.box(7, 9, 0, 9, 16, 1.2, "iron").box(7.5, 14, 0, 8.5, 15, 9, "iron").box(7.5, 11, 1, 8.5, 12, 5.4, "iron", rot=("x", -38, (8, 11.5, 1)))
    m.box(7.6, 12.4, 7.6, 8.4, 14, 8.4, "iron").box(5, 11.2, 5, 11, 12.4, 11, "iron").box(6.2, 12.4, 6.2, 9.8, 13.2, 9.8, "iron")
    m.box(5.6, 4.4, 5.6, 10.4, 11.2, 10.4, "glow", em=15).box(5.2, 3.4, 5.2, 10.8, 4.4, 10.8, "iron").box(7.2, 2.4, 7.2, 8.8, 3.4, 8.8, "gold")
    for x in (5.2, 10):
        for z in (5.2, 10): m.box(x, 4.4, z, x + .8, 11.2, z + .8, "iron")
    return m


def goods(k):
    """Debny s tovarom pred obchodom: jablká, pomaranče, fľaše, chlieb."""
    m = M("dark_wood")
    for i, x in enumerate((.6, 8.4)):
        a, b, top = x, x + 7, (8, 6)[i]
        m.box(a, 0, 3, b, top - 1, 13, "dark_wood")
        for z in (2.4, 13): m.box(a - .3, top - 3, z, b + .3, top, z + .6, "dark_wood")
        for q in (a - .3, b - .3): m.box(q, top - 3, 3, q + .6, top, 13, "dark_wood")
        t = [("apple", "apple"), ("orange", "leaf"), ("bottle_a", "bottle_b"), ("bread", "bread")][k][i]
        for u in range(2):
            for v in range(3):
                px, pz = a + .6 + u * 3.1, 3.6 + v * 3.1
                if t.startswith("bottle"): m.box(px + .5, top - 1, pz + .4, px + 2.5, top + 4, pz + 2.4, t).box(px + 1.1, top + 4, pz + 1, px + 1.9, top + 6, pz + 1.8, "white")
                elif t == "bread": m.box(px, top - 1, pz + .3, px + 2.7, top + 1.2 + (u + v) % 2 * .8, pz + 2.6, t)
                else: m.box(px + .2, top - 1, pz + .2, px + 2.6, top + 1.3 + (u + v) % 2 * .7, pz + 2.6, t)
    return m


def balustrade():
    m = M("marble_plain").box(0, 0, 8, 16, 2.4, 15, "marble_plain", skip=("east", "west")).box(0, 11, 7.4, 16, 14, 15.6, "marble_plain", skip=("east", "west"))
    for i in range(4):
        c = i * 4 + 2
        m.box(c - .8, 2.4, 10.7, c + .8, 11, 12.3, "marble_dark").box(c - 1.3, 4, 10.2, c + 1.3, 7.4, 12.8, "marble_plain")
    return m


def pedestal():
    m = M("marble_plain").box(1, 0, 1, 15, 2.4, 15, "marble_plain").box(2.4, 2.4, 2.4, 13.6, 11, 13.6, "marble_dark").box(.6, 11, .6, 15.4, 14, 15.4, "marble_plain")
    m.box(3, 14, 3, 13, 17.4, 13, "marble_dark").box(2.4, 17.4, 2.4, 13.6, 19, 13.6, "marble_plain").box(3.6, 19, 3.6, 12.4, 22, 12.4, "leaf").box(5, 22, 5, 11, 24, 11, "leaf")
    for x, y, z in ((3.2, 21, 5), (10.4, 21.4, 3.4), (5.4, 23.6, 9), (9.4, 23.2, 8.6), (4, 20.6, 11)): m.box(x, y, z, x + 2, y + 1.6, z + 2, "bloom")
    return m


def octagon(m, cx, cy, r, z0, z1, tex):
    a = r * .414
    m.box(cx - r, cy - a, z0, cx + r, cy + a, z1, tex, skip=("north",)).box(cx - a, cy - r, z0, cx + a, cy + r, z1, tex, skip=("north",)).box(cx - r * .74, cy - r * .74, z0, cx + r * .74, cy + r * .74, z1 - .02, tex, skip=("north",))


def clock(big=False):
    """Ciferník s rafičkou na dvanástke; hodinovú ručičku pridáva `hand` podľa hodiny. Veľké hodiny majú tri bloky."""
    m, k = M("gold", False), 2.9 if big else 1
    at = lambda v: 8 + v * k
    if big: m.box(-15, -15, 0, 31, 31, 1.2, "marble_plain", skip=("north",)); octagon(m, 8, 8, 22.6, 1.2, 2.2, "marble_dark")
    z = 2.2 if big else 0
    octagon(m, 8, 8, 8 * k * (.92 if big else 1), z, z + 1.4, "gold"); octagon(m, 8, 8, 6.6 * k, z + 1.4, z + 1.8, "clock_face")
    for i in range(12):
        a = i * math.pi / 6; q = .7 if i % 3 == 0 else .4
        if big: m.box(at(math.sin(a) * 5.4) - q * 1.6, at(math.cos(a) * 5.4) - q * 3.6, z + 1.8, at(math.sin(a) * 5.4) + q * 1.6, at(math.cos(a) * 5.4) + q * 3.6, z + 2.1, "iron", rot=("z", -i * 30, (at(math.sin(a) * 5.4), at(math.cos(a) * 5.4), z + 2)), skip=("north",))
        else: m.box(8 + math.sin(a) * 5.4 - q, 8 + math.cos(a) * 5.4 - q, 1.8, 8 + math.sin(a) * 5.4 + q, 8 + math.cos(a) * 5.4 + q, 2.1, "iron", skip=("north",))
    m.box(8 - .5 * k ** .5, 8 - .4 * k, z + 2.1, 8 + .5 * k ** .5, at(4.4), z + 2.5, "iron").box(8 - .8 * k ** .7, 8 - .8 * k ** .7, z + 2.8, 8 + .8 * k ** .7, 8 + .8 * k ** .7, z + 3.2, "gold")
    return m


def hand(hour, big=False):
    k, z = (2.9, 2.2) if big else (1, 0)
    return M("iron", False).box(8 - .6 * k ** .6, 8 - .5 * k, z + 2.5, 8 + .6 * k ** .6, 8 + 3 * k, z + 2.8, "iron", rot=("z", -hour * 30, (8, 8, z)))


def pillar(part):
    """Voľný kanelovaný stĺp: 1 = pätka, 2 = driek, 3 = hlavica, 0 = všetko na jednom bloku."""
    m = M("marble_plain")
    lo, hi = part in (0, 1), part in (0, 3)
    a, b = (6 if lo else 0), (10 if hi else 16)
    if lo: m.box(1, 0, 1, 15, 2.6, 15, "marble_plain").box(2, 2.6, 2, 14, 4.6, 14, "marble_dark").box(2.6, 4.6, 2.6, 13.4, 6, 13.4, "marble_plain")
    m.box(4, a, 4, 12, b, 12, "marble_dark", skip=("up", "down"))
    for i in (4.6, 7.2, 9.8):
        m.box(i, a, 3, i + 1.6, b, 13, "marble_plain", skip=("up", "down", "east", "west")).box(3, a, i, 13, b, i + 1.6, "marble_plain", skip=("up", "down", "north", "south"))
    if hi:
        m.box(3, 9, 3, 13, 10, 13, "gold").box(2.4, 10, 2.4, 13.6, 12.4, 13.6, "marble_dark").box(.6, 12.4, .6, 15.4, 14, 15.4, "marble_plain").box(0, 14, 0, 16, 16, 16, "marble_plain")
        for x in (.8, 12.2):
            for z in (.8, 12.2): m.box(x, 10, z, x + 3, 13, z + 3, "gold")
    return m


def lion():
    """Sediaci zlatý lev na mramorovom podstavci, hľadí k ulici."""
    m = M("gold").box(0, 0, 0, 16, 3, 16, "marble_plain").box(1, 3, 1, 15, 9, 15, "marble_dark").box(0, 9, 0, 16, 11, 16, "marble_plain")
    m.box(4, 11, 1.6, 12, 17, 8, "gold").box(3, 11, 2, 5.4, 15, 8.4, "gold").box(10.6, 11, 2, 13, 15, 8.4, "gold")                    # zadok a stehná
    m.box(3.2, 11, 7.6, 5.4, 12.4, 11, "gold").box(10.6, 11, 7.6, 12.8, 12.4, 11, "gold")
    m.box(4.6, 14, 4.4, 11.4, 22, 9.8, "gold", rot=("x", 16, (8, 14, 7)))                                                          # hruď
    for x in (4.8, 9): m.box(x, 11, 9.8, x + 2.2, 19, 12, "gold").box(x - .2, 11, 11.4, x + 2.4, 12.4, 14, "gold")
    m.box(3.4, 18.4, 6, 12.6, 28, 11.6, "copper").box(4.4, 28, 6.6, 11.6, 29.4, 10.8, "copper").box(4.4, 16, 9, 11.6, 19, 12.2, "copper")  # hriva
    m.box(5, 20.4, 9.6, 11, 26.6, 14, "gold").box(6, 20.8, 14, 10, 23.4, 16, "gold").box(7.2, 22.6, 15.8, 8.8, 23.6, 16.5, "iron")
    for x in (5.6, 9.2): m.box(x, 24, 13.9, x + 1.2, 25.2, 14.3, "iron")
    for x in (3.8, 10.4): m.box(x, 26.6, 8.4, x + 1.8, 28.8, 10, "gold")
    m.box(12, 11, 1, 13.4, 12.4, 7, "gold").box(12, 12.4, 0, 13.4, 16, 1.4, "gold").box(11.6, 16, -.4, 13.8, 18.4, 1.8, "copper")
    return m


def statue():
    """Mramorový bojovník so zlatým štítom a vencom; vysoký dva bloky."""
    m = M("marble_plain").box(1, 0, 1, 15, 2.4, 15, "marble_plain").box(2, 2.4, 2, 14, 6, 14, "marble_dark").box(1.4, 6, 1.4, 14.6, 7.4, 14.6, "marble_plain").box(5, 3.2, 14, 11, 5.2, 14.4, "gold")
    m.box(5, 7.4, 6.4, 7.6, 17, 9.4, "marble_plain", rot=("x", -4, (6, 17, 8))).box(8.4, 7.4, 7, 11, 17, 10, "marble_plain", rot=("x", 6, (10, 17, 8)))
    m.box(4.2, 14.4, 6, 11.8, 18, 10.4, "marble_dark")
    for i in range(4): m.box(4.4 + i * 1.9, 13, 9.8, 5.9 + i * 1.9, 16.4, 10.9, "gold")
    m.box(4.6, 18, 6.2, 11.4, 25.6, 10, "marble_plain").box(5, 21.6, 10, 11, 24.6, 10.5, "marble_dark").box(4, 23.6, 6, 12, 26, 10.2, "marble_plain")
    m.box(6, 26, 6.4, 10, 31, 10.2, "marble_plain").box(5.6, 29, 6, 10.4, 30.2, 10.6, "gold").box(7.4, 27.8, 10.2, 8.6, 29, 10.9, "marble_plain")
    m.box(1.8, 17.4, 7, 4, 25.4, 9.4, "marble_plain", rot=("z", -8, (4, 25, 8))).box(.6, 15, 9.4, 6, 23.4, 10.6, "gold").box(2, 17.8, 10.6, 4.6, 20.6, 11.4, "copper")
    m.box(12, 21.4, 7, 14.2, 25.4, 9.4, "marble_plain", rot=("z", 14, (12, 25, 8))).box(12.8, 20, 7.4, 15, 22, 12.6, "marble_plain").box(13.4, 7.4, 11.4, 14.4, 32, 12.4, "gold").box(13, 30, 11, 14.8, 32, 12.8, "copper")
    return m


def spout():
    """Zlatá levia hlava na stene, z tlamy padá prúd vody do bazéna o blok nižšie."""
    m = M("gold", False)
    octagon(m, 8, 9, 6.6, 0, 1.6, "marble_plain"); octagon(m, 8, 9, 5.6, 1.6, 2.6, "copper")
    m.box(5, 6, 2.6, 11, 12.6, 5, "gold").box(6, 6.4, 5, 10, 9, 6.6, "gold").box(6.6, 5, 4.6, 9.4, 6.4, 6.2, "iron")
    for x in (5.6, 9.2): m.box(x, 10, 5, x + 1.2, 11.2, 5.4, "iron")
    for x in (4, 10.6): m.box(x, 11.8, 2.2, x + 1.6, 13.8, 3.8, "gold")
    m.box(6.8, 4.8, 5, 9.2, 6.2, 8, "stream", em=2).box(6.6, -16, 7.4, 9.4, 5.6, 9.2, "stream", em=2)
    return m


def bath_stove():
    """Kúpeľná pec: murovaný podstavec s ohniskom, medený kotol a rúra; ovláda sa z nej celé kúpele."""
    m = M("stone_dark").box(0, 0, 0, 16, 2, 16, "marble_dark").box(1, 2, 1, 15, 8, 14, "stone_dark").box(.4, 8, .4, 15.6, 9.4, 14.6, "marble_plain")
    m.box(4.4, 2.6, 14, 11.6, 7.4, 15, "iron").box(5.4, 3.4, 15, 10.6, 6.4, 15.2, "ember", em=14)
    for x in (6.6, 8.6): m.box(x, 3.4, 15.2, x + .6, 6.4, 15.5, "iron")
    octagon_y(m, 7, 7.4, 6, 9.4, 14, "copper"); octagon_y(m, 7, 7.4, 6.4, 13, 14.2, "gold"); octagon_y(m, 7, 7.4, 4.6, 14.2, 15.4, "copper"); m.box(6.2, 15.4, 6.6, 7.8, 17, 8.2, "gold")
    m.box(13, 9.4, 3, 15, 24, 5, "copper").box(12.6, 13, 2.6, 15.4, 14, 5.4, "gold").box(12.6, 20, 2.6, 15.4, 21, 5.4, "gold").box(6, 11, 13, 8, 12.4, 14.6, "gold").box(5.4, 11.4, 14.6, 8.6, 12, 15.4, "iron")
    return m


def octagon_y(m, cx, cz, r, y0, y1, tex):
    a = r * .414
    m.box(cx - r, y0, cz - a, cx + r, y1, cz + a, tex).box(cx - a, y0, cz - r, cx + a, y1, cz + r, tex).box(cx - r * .74, y0, cz - r * .74, cx + r * .74, y1 - .02, cz + r * .74, tex)


def gong():
    """Gong hier: zlatý kotúč v drevenom ráme s palicou."""
    m = M("dark_wood").box(.6, 0, 3, 3, 1.6, 13, "dark_wood").box(13, 0, 3, 15.4, 1.6, 13, "dark_wood")
    for x in (1, 13.4): m.box(x, 1.6, 7, x + 1.6, 23, 9, "dark_wood")
    m.box(-.6, 21, 6.4, 16.6, 23, 9.6, "dark_wood").box(-1.4, 23, 6, 17.4, 24, 10, "gold")
    for x in (4.4, 11): m.box(x, 18, 7.7, x + .6, 21, 8.3, "iron")
    octagon(m, 8, 12.4, 6, 7, 8.6, "gold"); octagon(m, 8, 12.4, 4.4, 8.6, 9, "copper"); octagon(m, 8, 12.4, 1.8, 9, 10, "gold")
    m.box(3, 7, 6.9, 13, 17.6, 7, "gold").box(14.8, 4, 9.2, 15.8, 14, 10.2, "dark_wood").box(14.2, 2, 8.6, 16.4, 4.6, 10.8, "cloth_red")
    return m


def medallion():
    m = M("gold", False)
    octagon(m, 8, 8, 7.4, 0, 1.6, "gold"); octagon(m, 8, 8, 5.6, 1.6, 2, "tile_blue"); octagon(m, 8, 8, 3, 2, 3, "gold")
    for i in range(8):
        a = i * math.pi / 4
        m.box(8 + math.cos(a) * 4.4 - .6, 8 + math.sin(a) * 4.4 - .6, 2, 8 + math.cos(a) * 4.4 + .6, 8 + math.sin(a) * 4.4 + .6, 2.6, "gold", skip=("north",))
    return m


def garland():
    """Povraz s farebnými vlajočkami cez ulicu (pozdĺž osi x)."""
    m = M("dark_wood", False).box(0, 13.4, 7.7, 16, 14, 8.3, "dark_wood", skip=("east", "west"))
    for i, t in enumerate(("cloth_red", "cloth_gold", "cloth_teal", "white")):
        for k in range(4): m.box(i * 4 + .3 + k * .42, 13.4 - (k + 1) * 1.7, 7.85, i * 4 + 3.7 - k * .42, 13.4 - k * 1.7, 8.15, t)
    return m


# ---------------------------------------------------------------- zápis
def main():
    textures()
    for old in (ASSETS / "models/block/town").glob("*.json"): old.unlink()
    lang, ids, wooden = {"sk_sk": {}, "en_us": {}}, {}, []
    ref = lambda n: f"{NS}:block/town/{n}"

    def item(bid, model, sk, en, axe=False, count=4, need=("stone",)):
        dump(ASSETS / f"items/{bid}.json", {"model": {"type": "minecraft:model", "model": ref(model)}})
        dump(DATA / f"loot_table/blocks/{bid}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [{"type": "minecraft:item", "name": f"{NS}:{bid}"}], "rolls": 1.0}], "random_sequence": f"{NS}:blocks/{bid}"})
        lang["sk_sk"][f"block.{NS}.{bid}"], lang["en_us"][f"block.{NS}.{bid}"] = sk, en
        ids[bid] = "axe" if axe else "pickaxe"
        dump(DATA / f"recipe/{bid}.json", {"type": "minecraft:stonecutting", "ingredient": need[0], "result": {"id": f"{NS}:{bid}", "count": count}})

    def turned(bid, models):
        """models: názov modelu, alebo zoznam podľa `part`."""
        v = {}
        for f, r in TURN.items():
            for i, n in enumerate(models if isinstance(models, list) else [models]):
                v[f"facing={f}" + (f",part={i}" if isinstance(models, list) else "")] = {"model": ref(n)} | ({"y": r} if r else {})
        dump(ASSETS / f"blockstates/{bid}.json", {"variants": v})

    def cube(bid, tex, sk, en, need):
        dump(ASSETS / f"models/block/town/{bid[5:]}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/town/{tex}"}})
        dump(ASSETS / f"blockstates/{bid}.json", {"variants": {"": {"model": ref(bid[5:])}}}); item(bid, bid[5:], sk, en, need=need)
    Q, B, C, W, L, I, G = ("minecraft:quartz_block",), ("minecraft:bricks",), ("minecraft:white_terracotta",), ("minecraft:dark_oak_planks",), ("minecraft:white_wool",), ("minecraft:iron_ingot",), ("minecraft:glass",)
    cube("town_marble", "marble", "Mestský mramor", "Town Marble", Q)
    cube("town_brick_red", "brick_red", "Červená mestská tehla", "Red Town Brick", B); cube("town_brick_amber", "brick_amber", "Jantárová mestská tehla", "Amber Town Brick", B)
    for n, (_, sk, en) in PLASTER.items(): cube(f"town_plaster_{n}", f"plaster_{n}", f"Mestská omietka, {sk}", f"{en} Town Plaster", C)
    for i in range(3): dump(ASSETS / f"models/block/town/paving_{i}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/town/paving_{i}"}})
    dump(ASSETS / "blockstates/town_paving.json", {"variants": {"": [{"model": ref(f"paving_{i}"), "weight": w} for i, w in enumerate((3, 2, 2))]}}); item("town_paving", "paving_0", "Veľká dlažba", "Large Paving", need=Q)
    for bid, kind, sk, en in (("town_marble_stairs", "stairs", "Schody z mestského mramoru", "Town Marble Stairs"), ("town_marble_slab", "slab", "Polblok mestského mramoru", "Town Marble Slab"), ("town_paving_stairs", "stairs", "Schody z veľkej dlažby", "Large Paving Stairs")):
        full = "marble" if "marble" in bid else "paving_0"; tex = {k: f"{NS}:block/town/{full}" for k in ("bottom", "top", "side")}
        if kind == "stairs":
            for sfx, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")): dump(ASSETS / f"models/block/town/{bid[5:]}{sfx}.json", {"parent": f"minecraft:block/{parent}", "textures": tex})
            src = json.loads(c2_vanilla("oak_stairs"))
            dump(ASSETS / f"blockstates/{bid}.json", json.loads(json.dumps(src).replace("minecraft:block/oak_stairs", ref(bid[5:]))))
        else:
            for sfx, parent in (("", "slab"), ("_top", "slab_top")): dump(ASSETS / f"models/block/town/{bid[5:]}{sfx}.json", {"parent": f"minecraft:block/{parent}", "textures": tex})
            dump(ASSETS / f"blockstates/{bid}.json", {"variants": {"type=bottom": {"model": ref(bid[5:])}, "type=double": {"model": ref(full)}, "type=top": {"model": ref(bid[5:] + "_top")}}})
        item(bid, bid[5:], sk, en, need=Q)

    def many(bid, fn, n, sk, en, show=0, **k):
        for i in range(n): fn(i).save(f"{bid[5:]}_{i}")
        turned(bid, [f"{bid[5:]}_{i}" for i in range(n)]); item(bid, f"{bid[5:]}_{show}", sk, en, **k)

    def one(bid, m, sk, en, **k): m.save(bid[5:]); turned(bid, bid[5:]); item(bid, bid[5:], sk, en, **k)
    many("town_column", column, 4, "Polstĺp", "Engaged Column", need=Q); many("town_arch", arch, 4, "Zasklený oblúk", "Glazed Arch", need=Q)
    one("town_mosaic", mosaic(), "Vlys s mozaikou", "Mosaic Frieze", need=Q); one("town_cornice", cornice(), "Mramorová rímsa", "Marble Cornice", need=Q)
    one("town_glazing", glazing(), "Vysoké okno v železe", "Iron Glazing", need=G)
    many("town_window", lambda i: window(i, "cream_wood", "marble_plain"), 4, "Okno s kamenným rámom", "Stone-Framed Window", need=G); many("town_casement", lambda i: window(i, "dark_wood", "dark_wood"), 4, "Okno s dreveným rámom", "Timber Casement", axe=True, need=G)
    for n, (_, sk, en) in CLOTH.items():
        many(f"town_awning_{n}", lambda i, n=n: awning(i, n), 4, f"Markíza, {sk}", f"{en} Awning", axe=True, count=2, need=L); many(f"town_banner_{n}", lambda i, n=n: banner(i, n), 4, f"Mestská zástava, {sk}", f"{en} Town Banner", axe=True, count=2, need=L)
    many("town_goods", goods, 4, "Debny s tovarom", "Crates of Goods", axe=True, count=1, need=W)
    one("town_flower_box", flower_box(), "Kvetináč pod okno", "Window Flower Box", axe=True, count=2, need=W); one("town_lantern", lantern(), "Nástenný lampáš", "Wall Lantern", count=1, need=I)
    one("town_balustrade", balustrade(), "Kamenné zábradlie", "Stone Balustrade", need=Q); one("town_pedestal", pedestal(), "Podstavec s kvetmi", "Flower Pedestal", count=1, need=Q)
    one("town_medallion", medallion(), "Zlatý znak", "Golden Medallion", count=1, need=("minecraft:gold_ingot",)); one("town_garland", garland(), "Girlanda", "Garland", axe=True, need=L)
    # Verejné budovy: hodiny idú podľa herného času, ostatné sú sochy a voľné stĺpy.
    for bid, big, sk, en in (("town_clock", False, "Mestské hodiny", "Town Clock"), ("town_tower_clock", True, "Vežové hodiny", "Tower Clock")):
        clock(big).save(bid[5:]); parts = []
        for h in range(12): hand(h, big).save(f"{bid[5:]}_{h}")
        for f, r in TURN.items():
            y = {"y": r} if r else {}
            parts += [{"when": {"facing": f}, "apply": {"model": ref(bid[5:])} | y}] + [{"when": {"facing": f, "hour": str(h)}, "apply": {"model": ref(f"{bid[5:]}_{h}")} | y} for h in range(12)]
        dump(ASSETS / f"blockstates/{bid}.json", {"multipart": parts}); item(bid, bid[5:], sk, en, count=1, need=I)
    many("town_arcade", lambda i: arch(i, True), 4, "Otvorený oblúk", "Open Arch", need=Q); many("town_pillar", pillar, 4, "Voľný stĺp", "Free-standing Column", need=Q)
    one("town_lion", lion(), "Zlatý lev", "Golden Lion", count=1, need=("minecraft:gold_block",)); one("town_statue", statue(), "Socha bojovníka", "Warrior Statue", count=1, need=Q)
    one("town_spout", spout(), "Levia fontána", "Lion Spout", count=1, need=("minecraft:gold_ingot",))
    one("town_bath_stove", bath_stove(), "Kúpeľná pec", "Bath Stove", count=1, need=Q); one("town_gong", gong(), "Gong hier", "Games Gong", axe=True, count=1, need=("minecraft:gold_ingot",))
    door = "town_door"; src = json.dumps(json.loads(c2_vanilla("oak_door")))
    for n in ("bottom_left", "bottom_left_open", "bottom_right", "bottom_right_open", "top_left", "top_left_open", "top_right", "top_right_open"):
        dump(ASSETS / f"models/block/town/door_{n}.json", {"parent": f"minecraft:block/door_{n}", "textures": {"top": f"{NS}:block/town/door_top", "bottom": f"{NS}:block/town/door_bottom"}})
    dump(ASSETS / f"blockstates/{door}.json", json.loads(src.replace("minecraft:block/oak_door_", ref("door_"))))
    M("door_top").box(4, 8, 7.4, 12, 16, 8.6, "door_top").box(4, 0, 7.4, 12, 8, 8.6, "door_bottom").save("door_item"); item(door, "door_item", "Bronzové dvere", "Bronze Door", count=1, need=("minecraft:copper_ingot",))
    p = DATA / f"loot_table/blocks/{door}.json"; t = json.loads(p.read_text()); t["pools"][0]["entries"][0]["conditions"] = [{"condition": "minecraft:block_state_property", "block": f"{NS}:{door}", "properties": {"half": "lower"}}]; dump(p, t)
    for tool in ("axe", "pickaxe"):
        p = RES / f"data/minecraft/tags/block/mineable/{tool}.json"; v = [x for x in json.loads(p.read_text())["values"] if f"{NS}:town_" not in x or x == f"{NS}:town_hall"]
        dump(p, {"values": v + [f"{NS}:{b}" for b, t in ids.items() if t == tool]})
    for tag, end in (("stairs", "_stairs"), ("slabs", "_slab"), ("doors", "_door")):
        p = RES / f"data/minecraft/tags/block/{tag}.json"; v = json.loads(p.read_text())["values"] if p.exists() else []
        dump(p, {"values": [x for x in v if f"{NS}:town_" not in x] + [f"{NS}:{b}" for b in ids if b.endswith(end)]})
    for code, entries in lang.items():
        p = ASSETS / f"lang/{code}.json"; cur = json.loads(p.read_text()); cur.update(entries); dump(p, cur)
    print(len(ids), "blokov", len(list((ASSETS / "models/block/town").glob("*.json"))), "modelov")


def c2_vanilla(name):
    import zipfile
    jar = next((Path(__file__).resolve().parents[3] / "economy/build/moddev/artifacts").glob("minecraft-patched-*[0-9].jar"))
    return zipfile.ZipFile(jar).read(f"assets/minecraft/blockstates/{name}.json").decode()


if __name__ == "__main__": main()
