#!/usr/bin/env python3
"""Budova Centrálnej banky. Os x = 0, predok na juh (+z), y = 0 prvý blok nad trávou, podlaha sály y = 3.

Použitie: python3 tools/art/cb/building.py [súbor s pohľadmi pre snímky]
Zapíše modely, textúry, stavy blokov a stavbu do economy/src/main/resources; po zmene sa budova v existujúcich svetoch prestavia sama.
"""
import sys
from pathlib import Path
import kit
from parts import *

LOT = (-25, -19, 25, 34)      # pozemok, ktorý si banka zarovná a stráži
V = -4                      # podlaha trezoru
F1, F2, EAVE = 3, 10, 17    # chôdza v sále, na galérii, začiatok strechy


def pave(x, y, z):
    h = hsh(x, 1, z)
    return "polished_andesite" if h < 38 else "stone_bricks" if h < 72 else "andesite" if h < 88 else "smooth_stone"


def base(x, y, z):
    h = hsh(x, y, z)
    return "polished_andesite" if h < 60 else "stone_bricks" if h < 85 else "andesite"


def wall(x, y, z):
    if y == 9: return "smooth_quartz"
    return "quartz_bricks" if y < 9 else "smooth_quartz"


# ================================================================ hmota
def shell():
    # podnož a trezor pod ňou
    fill(-12, -4, -15, 12, 2, 7, base)
    fill(-9, 0, 7, 9, 2, 11, base)
    fill(-11, 3, -14, 11, 16, 6, wall)
    fill(-10, 3, -13, 10, 15, 5, AIR)
    # podlaha sály: mramorová mozaika
    for x in range(-10, 11):
        for z in range(-13, 6):
            a, b = abs(x), max(abs(x), abs(z + 4))
            s = "smooth_quartz" if (x + z) % 2 else "polished_andesite"
            if a in (6, 10) or z in (-9, 1, 5, -13): s = "polished_blackstone"
            elif b in (4,): s = "polished_blackstone"
            elif b == 5: s = "waxed_cut_copper" if (x + z) % 2 else "dark_prismarine"
            put(x, 2, z, s)
    fill(-9, 2, 7, 9, 2, 11, lambda x, y, z: "smooth_quartz" if (x + z) % 2 else "polished_andesite")
    fill(-10, 2, 6, 10, 2, 6, "polished_blackstone")


def octa(cx, cz, r):
    return [(cx + dx, cz + dz, dx, dz) for dx in range(-r, r + 1) for dz in range(-r, r + 1) if abs(dx) + abs(dz) <= r + (r + 1) // 2 - (r == 3)]


def ring(cx, cz, r):
    c = {(p[0], p[1]) for p in octa(cx, cz, r)}
    return [(x, z, dx, dz) for x, z, dx, dz in octa(cx, cz, r) if any((x + a, z + b) not in c for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))]


SLATE = lambda x, y, z: ("deepslate_tiles", "deepslate_tiles", "deepslate_tiles", "deepslate_bricks", "polished_deepslate", "cracked_deepslate_tiles")[hsh(x, y, z) % 6]


def mansard():
    X, Z0, Z1 = 11, -14, 6
    inset = (-1.0, -.4, .1, .6, 1.0, 1.3, 1.6, 1.9, 2.2, 2.4, 2.6, 2.8, 3.0, 3.0)
    top = EAVE + 6
    for k in range(0, 7):
        a, b = inset[2 * k], inset[2 * k + 1]
        for x in range(-13, 14):
            for z in range(-17, 10):
                q = min(X - abs(x), z - Z0, Z1 - z)
                y = EAVE + k
                if q >= b: put(x, y, z, SLATE(x, y, z)) if (q < b + 2 or k == 6) else None
                elif q >= a:
                    qx, qz = X - abs(x), min(z - Z0, Z1 - z)
                    f = ("west" if x > 0 else "east") if qx <= qz else ("south" if z < -4 else "north")
                    put(x, y, z, f"deepslate_tile_stairs[facing={f},half=bottom]")
    # pochôdzna strecha a zlatá mreža
    fill(-8, top, -11, 8, top, 3, "polished_deepslate")
    for f, L in ((Frame(-8, top + 1, 3), 17), (Frame(8, top + 1, -11, "n"), 17), (Frame(8, top + 1, 3, "e"), 15), (Frame(-8, top + 1, -11, "w"), 15)): cresting(f, L * 16)


def portico_roof():
    """Sedlová strecha nad portikom (sklon 1:2) a trojuholníkový štít s reliéfom."""
    half = 10
    for x in range(-half, half + 1):
        h2 = half - abs(x) + 1                            # výška v polblokoch
        for z in range(3, 11):
            for k in range(h2 // 2): put(x, EAVE + k, z, "blue_terracotta" if z == 10 and k < h2 // 2 - 1 else SLATE(x, k, z))
            if h2 % 2: put(x, EAVE + h2 // 2, z, "deepslate_tile_slab[type=bottom]")
    f = Frame(0, EAVE, 10)
    H = 5 * 16
    f.relief(poly([(0, 82), (168, 0), (336, 82)], 336, 82), 8 - 168, 82, 16, 16.4, "blue")
    tympanum(f, 168, H)
    rake(Frame(0, EAVE, 11), 184, y=-6)
    # sokle a zlaté akrotérie na koncoch a vrchole štítu
    both(lambda: finial(Frame(11, EAVE, 12), 1.0))
    a = Frame(0, EAVE + 6, 12)
    a.box(1, 0, 0, 15, 5, 14, Q)
    a.oct(8, 8, 5, 5, 8, "gold_dark")
    a.oct(8, 8, 6.5, 9, 18, "gold")
    a.oct(8, 8, 4.5, 8, 20, "gold_lit")
    a.box(7, 20, 7, 9, 28, 9, "gold")


def poly(pts, W, H):
    im = Image.new("L", (W, H))
    ImageDraw.Draw(im).polygon(pts, fill=255)
    return im


def entablature():
    # nosné jadro nad stĺpmi a strop portika
    fill(-9, 15, 9, 9, 16, 10, "smooth_quartz")
    both(lambda: fill(8, 15, 7, 9, 16, 9, "smooth_quartz"))
    fill(-7, 16, 7, 7, 16, 8, "smooth_quartz")
    for x in range(-7, 8):
        for z in (7, 8): put(x, 15, z, "spruce_slab[type=top]" if x % 3 else "stripped_spruce_log[axis=z]")
    f = Frame(-9, 15, 10)
    W = 19 * 16
    f.box(-1, 0, 15, W + 1, 5, 18, Q)
    f.box(-1, 5, 15, W + 1, 7, 19.5, QL)
    f.box(0, 7, 15, W, 25, 16.8, "blue_dark")
    t = text_img("CENTRÁLNA BANKA")
    f.relief(t, (W - t.size[0]) / 2, 24.5, 16.8, 19, "gold_lit")
    for x in (8, W - 24): big_coin(f, 16, 24, 14.5, x)
    cornice(f, 0, W, 24, depth=13)
    for fr, L in ((Frame(9, 15, 10, "e"), 4), (Frame(-9, 15, 7, "w"), 4)):
        fr.box(0, 0, 15, L * 16, 5, 18, Q)
        fr.box(0, 5, 15, L * 16, 7, 19.5, QL)
        cornice(fr, 0, L * 16, 24, depth=13, ends=(False, False))
    # hlavná rímsa okolo budovy
    for fr, L in ((Frame(11, 16, 0, "e"), 15), (Frame(-11, 16, -14, "w"), 15), (Frame(11, 16, -14, "n"), 23)):
        cornice(fr, 0, L * 16, 8, depth=13, ends=(False, True) if fr.f == "e" else (True, False) if fr.f == "w" else (True, True))
        fr.box(0, -16, 15, L * 16, -11, 18, Q)
        fr.box(0, -11, 15, L * 16, -9, 19, "gold")
    # medziposchodová rímsa
    for fr, L in ((Frame(11, 9, 0, "e"), 15), (Frame(-11, 9, -14, "w"), 15), (Frame(11, 9, -14, "n"), 23)):
        cornice(fr, 0, L * 16, 0, depth=7, scale=.8, gold=False, ends=(False, True) if fr.f == "e" else (True, False) if fr.f == "w" else (True, True))
    # rímsa podnože
    for fr, L in ((Frame(12, 2, 0, "e"), 16), (Frame(-12, 2, -15, "w"), 16), (Frame(12, 2, -15, "n"), 25), (Frame(9, 2, 10, "e"), 3), (Frame(-9, 2, 8, "w"), 3)):
        fr.box(-3, 10, 15, L * 16 + 3, 16, 20, Q)
        fr.box(-2, 7, 15, L * 16 + 2, 10, 18, QL)


# ================================================================ priečelie
def facade():
    for x in (2, 5, 8): both(lambda: column(x, 10, 3, 14))
    # dvere: trojosový oblúk, tri krídla, svetlík so slnkom
    fill(-1, 3, 6, 1, 7, 6, AIR)
    d = Frame(-1, 3, 6)
    W, H = 48, 80
    for x in range(0, 24, 2):
        y = 56 + round(math.sqrt(1 - ((23 - x) / 24) ** 2) * 24)
        if y < 80:
            for a in (x, 46 - x): d.box(a, y, 0, a + 2, 80, 16, Q)
    d.box(0, 54, 4, 48, 57, 12, DOK)
    d.relief(circle_img(48, 0, 24).crop((0, 0, 48, 24)), 0, 80, 7, 8, "glass_warm", 8)
    d.relief(circle_img(48, 21.5, 24).crop((0, 0, 48, 24)), 0, 80, 5, 11, "gold_dark")
    for k in range(-2, 3): d.box(23.2, 57, 6, 24.8, 78, 9.5, "gold", 0, ("z", k * 32, (24, 57, 8)))
    d.relief(circle_img(16, 0, 8).crop((0, 0, 16, 8)), 16, 65, 5, 10.5, "gold_lit")
    for a, b in ((-7, 0), (48, 55)):                      # ostenie s kvádrami
        d.box(a, 0, 15, b, 80, 19, Q)
        for k in range(5): d.box(a - 1, k * 16 + 2, 15, b + 1, k * 16 + 12, 20.5, QL)
    d.box(-9, 80, 15, 57, 86, 21, Q)
    d.box(19, 74, 15, 29, 92, 24, QL)
    big_coin(d, 12, 90, 21, 18)
    # skutočné dvere hry, dajú sa otvoriť aj zavrieť; nad nimi zasklený pás po prekladový trám
    for x in (-1, 0, 1):
        for y, half in ((3, "lower"), (4, "upper")): put(x, y, 6, f"dark_oak_door[facing=north,half={half},hinge={'right' if x > 0 else 'left'},open=false]")
    d.box(0, 32, 5, 48, 35, 11, DOK)
    d.box(0, 35, 7, 48, 54, 8, "glass_warm")
    for a in (0, 15, 31, 46): d.box(a, 35, 6, a + 2, 54, 10, DOK)

    @both
    def side():
        window(Frame(3, 4, 6), 2, 4, hood="flat")
        # nika s bankomatmi
        for x in (6, 7):
            put(x, 3, 6, "realms_economy:atm[facing=south,half=lower]")
            put(x, 4, 6, "realms_economy:atm[facing=south,half=upper]")
            fill(x, 3, 5, x, 5, 5, "smooth_quartz")
        n = Frame(6, 3, 6)
        n.box(0, 32, 0, 32, 36, 20, Q)
        for a in (-4, 32): n.box(a, 0, 15, a + 4, 36, 19, Q)
        n.box(-7, 36, 15, 39, 40, 23, Q)
        for i in range(5): n.box(-6 + i * 4, 40 + i * 2, 15, 38 - i * 4, 42 + i * 2, 22, QL)
        big_coin(n, 26, 82, 13.5, 3)
        n.box(8, 41, 21, 24, 47, 23, "gold")
        window(Frame(3, 10, 6), 2, 4, hood="gable")
        window(Frame(6, 10, 6), 2, 4, hood="gable")
        wall_lamp(Frame(2, 6, 7))
        wall_lamp(Frame(5, 6, 7))
        for x in (3, 6): hanging_lamp(Frame(x, 12, 9), 32)
    for x in (-7, -4, 0, 4, 7): light(x, 5, 8, 13); light(x, 12, 8, 14)
    both(lambda: (light(12, 5, 9, 14), light(16, 12, 4, 13), light(12, 12, 9, 13), light(12, 17, 13, 12), light(5, 17, 13, 13), light(5, 21, 12, 12)))
    # balkón
    fill(-9, 9, 7, 9, 9, 8, "smooth_quartz")
    b = Frame(-9, 9, 8)
    b.box(0, 10, 15, 304, 16, 21, Q)
    b.box(0, 5, 15, 304, 10, 18, QL)
    for x in (-8, -5, -2, 2, 5, 8):                       # konzoly
        c = Frame(x, 8, 7)
        c.box(4, 8, 0, 12, 16, 24, Q)
        c.box(5, 2, 0, 11, 8, 14, QL)
        c.box(6, -3, 0, 10, 2, 7, Q)
        c.box(4, 5, 24, 12, 11, 27, "gold")
    both(lambda: balustrade(Frame(2, 10, 8), 112))
    balustrade(Frame(-1, 10, 8), 48)
    for x in (-8, -5, -2, 2, 5, 8): pedestal(Frame(x, 10, 8), ball=False)
    both(lambda: balustrade(Frame(9, 10, 8, "e"), 24))
    # francúzske okno nad vchodom
    window(Frame(-1, 10, 6), 3, 5, arch=True, hood="none", door=42)       # stredné krídlo je otvorené na balkón
    hanging_lamp(Frame(0, 12, 9), 32)
    # schodisko so soklami a levmi
    for i in range(6):
        y2 = 5 - i
        for x in range(-6, 7):
            z = 12 + i
            for y in range(y2 // 2): put(x, y, z, "polished_andesite")
            if y2 % 2: put(x, y2 // 2, z, "smooth_quartz_slab[type=bottom]")
            elif y2: put(x, y2 // 2 - 1, z, "smooth_quartz")
    for i in range(5):                                    # nosy stupňov
        Frame(-6, 0, 12 + i).box(0, (5 - i) * 8 - 2, 15, 208, (5 - i) * 8, 17, QL)

    @both
    def plinth():
        fill(7, 0, 12, 8, 1, 16, "polished_andesite")
        fill(7, 2, 12, 8, 2, 15, "polished_andesite")
        p = Frame(7, 2, 12)
        p.box(-2, 13, -2, 34, 17, 66, Q)
        p.box(-1, 10, 0, 33, 13, 65, QL)
        p.box(-2, -32, 78, 34, -27, 82, Q)
        p.box(-1, -14, 64, 33, -10, 81, Q)
        p.box(3, -28, 79, 29, -12, 80.6, "blue")
        big_coin(p, 14, -13, 78, 9)
        p.box(3, 2, 64, 29, 9, 64.8, "blue")
        g = Frame(7, 3, 14)
        g.x = 7
        Lion2(g)
        lamp_post(9, 0, 18)


def Lion2(g):
    """Lev posunutý na stred dvojblokového sokla."""
    class Off(Frame):
        def box(self, x0, y0, z0, x1, y1, z1, tex, em=0, rot=None):
            if rot: rot = (rot[0], rot[1], (rot[2][0] * 1.25 + 6, rot[2][1] * 1.25 + 1, rot[2][2] * 1.25))
            Frame.box(self, x0 * 1.25 + 6, y0 * 1.25 + 1, z0 * 1.25, x1 * 1.25 + 6, y1 * 1.25 + 1, z1 * 1.25, tex, em, rot)
    lion(Off(g.x, g.y, g.z))


# ================================================================ boky a zadná strana
def sides():
    @both
    def east():
        for z in (0, -4, -8, -12, -14):
            pilaster(Frame(12, 3, z, "e"), 6, d=3, gold=False)
            pilaster(Frame(12, 10, z, "e"), 6, d=3)
        for z in (-2, -6, -10):
            window(Frame(11, 4, z + 1, "e"), 3, 4, hood="flat")
            window(Frame(11, 10, z + 1, "e"), 3, 4, arch=True, hood="arch", box=True)
            dormer(Frame(12, 18, z + 1, "e"))
    for x in (-11, -7, -3, 3, 7, 11):
        pilaster(Frame(x, 3, -15, "n"), 6, d=3, gold=False)
        pilaster(Frame(x, 10, -15, "n"), 6, d=3)
    for x in (-9, -5, 5, 9):
        window(Frame(x + 1, 4, -14, "n"), 3, 4, hood="flat")
        window(Frame(x + 1, 10, -14, "n"), 3, 4, arch=True, hood="arch", box=True)
    window(Frame(2, 10, -14, "n"), 5, 5, arch=True, hood="none")
    d = Frame(1, 2, -15, "n")                              # služobná brána na zlato
    d.box(-4, 16, 0, 52, 76, 3, Q)
    d.box(2, 16, 3, 46, 70, 4, "iron_dark")
    for i in range(4):
        for j in range(5): d.box(4 + i * 10.3, 19 + j * 10, 4, 12.5 + i * 10.3, 27 + j * 10, 5.5, "iron" if (i + j) % 2 else "steel")
    d.box(23, 16, 4, 25, 70, 6.5, "gold_dark")
    for a in (17, 27): d.box(a, 38, 5.5, a + 4, 46, 8, "gold")
    d.box(-8, 76, 0, 56, 81, 9, Q)
    for i in range(6): d.box(-7 + i * 5, 81 + i * 2, 0, 55 - i * 5, 83 + i * 2, 8, QL)
    for x in (-2, 2): wall_lamp(Frame(x, 6, -15, "n"))
    for x in (-6, 0, 6): dormer(Frame(x + 1, 18, -15, "n"))

    @both
    def chimney():
        fill(8, 20, -13, 9, 26, -12, "bricks")
        c = Frame(8, 26, -13)
        c.box(-2, 6, -2, 34, 11, 34, Q)
        c.box(-1, 2, -1, 33, 6, 33, QL)
        c.box(2, 16, 2, 14, 24, 14, "minecraft:block/terracotta")
        c.box(18, 16, 18, 30, 24, 30, "minecraft:block/terracotta")


# ================================================================ nárožné veže
def turret():
    cx, cz = 12, 4
    inner = {(p[0], p[1]) for p in octa(cx, cz, 3)} - {(p[0], p[1]) for p in ring(cx, cz, 3)}
    for y in range(-1, 25):
        for x, z in inner: put(x, y, z, AIR if y > 2 else "polished_andesite")
        for x, z, dx, dz in ring(cx, cz, 3):
            inside = x <= 10 and z <= 5
            s = base(x, y, z) if y < 3 else wall(x, y, z)
            if y in (17, 24): s = "stripped_dark_oak_log[axis=y]" if abs(dx) + abs(dz) == 4 else "dark_oak_planks"
            if 17 < y < 24: s = "stripped_dark_oak_log[axis=y]" if abs(dx) == abs(dz) else "smooth_quartz"
            put(x, y, z, s)
    for y in range(18, 24):                              # hrázdenie zvonice a farebné okná
        for x, z, dx, dz in ring(cx, cz, 3):
            if (dx == 0 or dz == 0) and 19 <= y <= 22: put(x, y, z, AIR)
    for f, x, z in (("s", cx, cz + 3), ("n", cx, cz - 3), ("e", cx + 3, cz), ("w", cx - 3, cz)):
        w = Frame(x, 19, z, f)
        w.box(0, 0, 7, 16, 64, 8, "glass_warm", 6)
        for a in (0, 13.5): w.box(a, 0, 4, a + 2.5, 64, 12, DOK)
        w.box(7.2, 0, 5, 8.8, 64, 10, DOK)
        for y in (0, 15, 31, 47, 61): w.box(2.5, y, 5, 13.5, y + 2.5, 10, DOK)
        w.box(-18, -20, 15, 34, -16, 21, Q)               # konzolová rímsa zvonice
        w.box(-17, -24, 15, 33, -20, 19, QL)
        w.box(-17, -4, 15, 33, 0, 19, SPR)
        for a in (-3, 16): w.box(a, 0, 15, a + 3, 76, 18.5, DOK)
        w.box(-16, 30, 15, 32, 33, 17.5, DOK)
        w.box(-17, 68, 15, 33, 72, 20, SPR)
        for a in (-10.5, 23.5): w.box(a, 0, 15, a + 3, 31, 16.6, DOK, 0, ("z", 22 if a < 0 else -22, (a + 1.5, 15, 16)))
        flower_box(w.at(0, -1, 1), 16, 8)
        # úzke okná drieku
        if f in ("s", "e"):
            if f == "s": long_banner(Frame(x, 8, z + 1, f))
            for y0 in (11,) if f == "s" else (5, 11):
                h = Frame(x, y0, z, f)
                window(h, 1, 3, hood="gable")
        # rímsy zarovnané s budovou
        r = Frame(x, 16, z, f)
        r.box(-17, 8, 15, 33, 16, 24, Q)
        r.box(-17, 3, 15, 33, 8, 20, QL)
        r.box(-17, 2, 15, 33, 3, 19, "gold")
        r = Frame(x, 9, z, f)
        r.box(-17, 4, 15, 33, 10, 20, Q)
        r.box(-17, 0, 15, 33, 4, 18, QL)
        r = Frame(x, 2, z, f)
        r.box(-17, 8, 15, 33, 16, 21, Q)
    for dx, dz in ((2, 2), (2, -2), (-2, 2)):             # nárožné zrezanie
        for y, a, b, t in ((16, 8, 16, 7), (16, 3, 8, 3), (9, 4, 10, 3), (2, 8, 16, 4), (17, 12, 16, 4)):
            sx, sz = (0, 1) if dx > 0 else (-1, 0), (0, 1) if dz > 0 else (-1, 0)
            f = Frame(cx + dx, y, cz + dz)
            f.box(-t if dx < 0 else 0, a, -t if dz < 0 else 0, 16 + (t if dx > 0 else 0), b, 16 + (t if dz > 0 else 0), Q)
    # vchod zo sály a galérie, točité schody
    for y in list(range(3, 6)) + list(range(10, 13)):
        put(cx - 3, y, cz, AIR)
        put(cx - 3, y, cz - 1, AIR)
    steps = [(-1, 0), (-1, -1), (0, -1), (1, -1), (1, 0), (1, 1), (0, 1), (-1, 1)]
    fill(cx, 3, cz, cx, 16, cz, "quartz_pillar[axis=y]")
    for i in range(14):
        dx, dz = steps[(i + 1) % 8]
        put(cx + dx, 3 + i // 2, cz + dz, f"spruce_slab[type={'top' if i % 2 else 'bottom'}]")
    for dx, dz in ((-1, 1), (-1, 0), (-2, 1), (-2, 0), (-2, -1)):     # podesta pri dverách na galériu
        put(cx + dx, 9, cz + dz, "spruce_slab[type=top]")
    light(cx - 1, 6, cz, 13)
    light(cx - 1, 13, cz, 13)
    light(cx, 21, cz - 1, 15)
    # strecha
    fill(cx - 2, 24, cz - 2, cx + 2, 24, cz + 2, "dark_oak_planks")
    shingle_spire(cx, cz, 25, 14, turret_prof, 1)
    oct_band(cx, cz, 24, 66, 11, 16, SPR)
    oct_band(cx, cz, 24, 60, 7, 11, DOK)
    oct_band(cx, cz, 31, 33, 0, 3, "gold")
    f = Frame(cx, 38, cz)
    finial(f, .9)


def turret_prof(h): return 4.35 - h * .85 if h < 1.5 else max(.15, 3.1 * max(0, 1 - (h - 1.5) / 13) ** 1.25)


def tower_prof(h): return 5.7 - h * 1.0 if h < 1.7 else max(.2, 4.0 * max(0, 1 - (h - 1.7) / 17) ** 1.3)


# ================================================================ hodinová veža
def clock_tower():
    cz = -4
    lo, hi, T = 23, 37, 5
    for y in range(17, hi + 1):
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                m = max(abs(dx), abs(dz))
                if m == 3:
                    c = abs(dx) == 3 and abs(dz) == 3
                    put(dx, y, cz + dz, ("quartz_pillar[axis=y]" if c else "smooth_quartz") if y >= lo else "dark_oak_planks")
                else: put(dx, y, cz + dz, AIR)
    for f, x, z in (("s", 0, cz + 3), ("n", 0, cz - 3), ("e", 3, cz), ("w", -3, cz)):
        p = Frame(x, 24, z, f)                           # driek pod hodinami: nárožia, okrúhle okno, girlanda
        p.box(-52, 0, 12, 68, 10, 23, Q)
        for a in (-48, 50): p.box(a, 10, 12, a + 14, 80, 19, QB); p.box(a - 1, 10, 12, a + 15, 16, 20.5, QL)
        S = 34
        p.relief(circle_img(S, 0, 13), 8 - S / 2, 62, 16, 16.8, "glass_warm", 12)
        p.relief(circle_img(S, 12, 17), 8 - S / 2, 62, 15, 20, Q)
        p.relief(circle_img(S, 11, 13), 8 - S / 2, 62, 16, 21, "gold")
        p.box(7, 32, 17, 9, 58, 18.5, "gold_dark"); p.box(-5, 44, 17, 21, 46, 18.5, "gold_dark")
        for a in (-28, 26): p.box(a, 22, 15, a + 18, 66, 17.5, QL); p.box(a + 3, 26, 17, a + 15, 62, 18, "blue")
        w = Frame(x, 24 + T, z, f)
        w.box(-54, -4, 12, 70, 0, 25, Q)
        for a in range(-50, 66, 12): w.box(a, -10, 12, a + 5, -4, 22, QL)
        w.box(-52, 0, 15, 68, 8, 22, Q)
        w.box(-50, 8, 15, 66, 11, 19, QL)
        w.box(-52, 11, 15, 68, 13, 18, "gold")
        w.box(-42, 13, 15, 58, 112, 16.5, "blue")         # modré pole za ciferníkom
        for a in (-52, 53):                              # nárožné piliere
            w.box(a, 8, 12, a + 15, 116, 21, QP)
            w.box(a - 1, 8, 12, a + 16, 18, 22.5, Q)
            w.box(a - 1, 104, 12, a + 16, 108, 22, "gold")
            w.box(a - 2, 108, 12, a + 17, 116, 24, Q)
        clock(Frame(x, 27 + T, z, f).at(0, 0, 0), 80)
        for a in (-40, 42):                              # rohové ozdoby poľa
            for b in (16, 94): w.oct(a + 7, 16.5, 5, b, b + 10, "gold")
        c = Frame(x, 31 + T, z, f)
        cornice(c, -52, 68, 4, depth=12)
        c.box(-52, 20, 0, 68, 24, 26, SPR)
    fill(-3, 32 + T, cz - 3, 3, 32 + T, cz + 3, "dark_oak_planks")
    oct_band(0, cz, 32 + T, 88, 11, 16, SPR)
    oct_band(0, cz, 32 + T, 80, 7, 11, DOK)
    shingle_spire(0, cz, 33 + T, 18, tower_prof)
    oct_band(0, cz, 41 + T, 39, 0, 4, "gold")
    for f, x, z in (("s", 0, cz + 3), ("n", 0, cz - 3), ("e", 3, cz), ("w", -3, cz)):   # vikiere ihlanu
        w = Frame(x, 35 + T, z, f)
        w.box(0, -6, -16, 16, 16, 18, QL)
        w.box(4, 1, 18, 12, 13, 18.8, "glow", 13)
        for q in (2.5, 12): w.box(q, 0, 18, q + 1.5, 14, 20, "gold")
        for i in range(6): w.box(-3 + i * 1.8, 16 + i * 2, -18, 19 - i * 1.8, 18 + i * 2, 21 - i * .4, "copper" if i % 2 else "copper_dark")
    finial(Frame(0, 50 + T, cz), 1.3)
    flag(0, 51 + T, cz, 76, 32)
    for a, b in ((0, 1), (0, -9), (5, -4), (-5, -4)): light(a, 28, b, 13); light(a, 33, b, 14)
    # šachta vnútri: trámy a modrá klenba
    for y in (18, 21):
        for f, x, z in (("s", 0, cz - 3), ("n", 0, cz + 3), ("e", -3, cz), ("w", 3, cz)):
            w = Frame(x, y, z, f)
            w.box(-32, 0, 16, 48, 5, 21, SPR)
            w.box(-32, 5, 16, 48, 6, 22, "gold")
            for a in (-32, -8, 16, 44): w.box(a, 6, 16, a + 4, 43, 19, DOK)
            for a in (-28, -4, 20): w.box(a + .1, 6, 16, a + 19.9, 43, 16.6, "blue")
    fill(-2, 26, cz - 2, 2, 26, cz + 2, "blue_terracotta")
    for dx in (-2, 2):
        for dz in (-2, 2): light(dx, 23, cz + dz, 15)


# ================================================================ interiér
def hall():
    # stropná kazetová klenba
    for x in range(-10, 11):
        for z in range(-13, 6):
            put(x, 16, z, "dark_prismarine")
    for x in range(-10, 11):
        for z in range(-13, 6):
            if max(abs(x), abs(z + 4)) <= 2: put(x, 16, z, AIR)
            elif max(abs(x), abs(z + 4)) == 3: put(x, 16, z, "dark_oak_planks")
    f = Frame(-10, 15, -13)
    for i, x in enumerate(range(-10, 12, 4)):             # rebrá
        X = (x + 10) * 16
        a = Frame(x, 15, -13)
        if abs(x) <= 2:
            a.box(4, 8, 0, 12, 16, 7 * 16, SPR); a.box(4, 8, 12 * 16, 12, 16, 19 * 16, SPR)
        else: a.box(3, 6, 0, 13, 16, 19 * 16, SPR)
    for z in (-13, -9, 1, 5):
        a = Frame(-10, 15, z)
        a.box(0, 7, 4, 21 * 16, 16, 12, DOK)
    for x in (-8, -4, 0, 4, 8):                           # zlaté rozety v kazetách
        for z in (-11, 3) + ((-7, -5, -3, -1) if abs(x) >= 4 else ()):
            r = Frame(x, 15, z)
            r.oct(8, 8, 5, 13.5, 16, "gold")
            r.oct(8, 8, 2.5, 12, 13.5, "gold_lit")
    # galéria
    for x in range(-10, 11):
        for z in range(-13, 6):
            if abs(x) >= 7 or z <= -10 or z >= 3: put(x, 9, z, "dark_oak_planks" if (abs(x) in (7,) or z in (-10, 3)) else "spruce_planks")
    for fr, L in ((Frame(-6, 9, -10), 13), (Frame(6, 9, 3, "n"), 13), (Frame(-7, 9, 2, "e"), 12), (Frame(7, 9, -9, "w"), 12)):
        fr.box(0, 0, 16, L * 16, 5, 19, Q)
        fr.box(0, 5, 16, L * 16, 11, 21, QL)
        fr.box(0, 11, 16, L * 16, 16, 23, Q)
        fr.box(0, 9.5, 16, L * 16, 11, 22, "gold")
        for i in range(L * 2): fr.box(i * 8 + 2, 5.1, 19, i * 8 + 6, 9, 23, Q)
        balustrade(fr.at(0, 1, 0), L * 16)
        for i in range(0, L + 1, 3): pedestal(fr.at(min(i, L - 1), 1, 0), ball=False)
    # stĺpy
    @both
    def cols():
        for z in (-9, -4, 2):
            column(7, z, 3, 8, r=5.5)
            column(7, z, 10, 14, r=4.5)
        # stĺpiky pod prednou galériou
        column(3, 3, 3, 8, r=5)
    # otvor do trezoru so zábradlím
    fill(-3, -3, -7, 3, 2, -1, AIR)
    for fr in (Frame(-3, 3, 0), Frame(3, 3, -8, "n"), Frame(-4, 3, -1, "e"), Frame(4, 3, -7, "w")):
        balustrade(fr, 112)
    for x in (-4, 4):
        for z in (-8, 0):
            pedestal(Frame(x, 3, z), ball=False)
            lantern_box(Frame(x, 4, z), 8, 1, 8, 1.1)
            light(x, 4, z, 14)
    for fr in (Frame(-3, 2, -8), Frame(3, 2, 0, "n"), Frame(-4, 2, -1, "e"), Frame(4, 2, -7, "w")):
        fr.box(0, 0, 16, 112, 16, 17.5, Q)
        fr.box(0, 10, 17.5, 112, 12, 18.5, "gold")
    chandelier(Frame(0, 11, -4), 38, 200)
    # prepážky po stranách
    @both
    def tellers():
        for z, r in ((-8, "register" if kit._mirror else "buyback"), (-3, "city" if kit._mirror else "exchange")):
            t = Frame(7, 3, z, "w")
            with role(r):
                teller(t, 4)
                teller_sign(t, 4, r)
            clerk(9.0, 3, z + 2 - .4 + (z == -3), 90, r, "cartographer" if z == -3 else "librarian", 5)
        # police medzi oknami a pracovný stôl
        for z in (-8, -4, 0): ledger_shelf(Frame(10, 3, z, "w"), 1, 5, z + 20)
        for z in (-7, -2, 3): hanging_lamp(Frame(9, 7, z), 16)
        # galéria: knižnice a čítacie stolíky
        for z in (-13, -8, -4, 0): ledger_shelf(Frame(10, 10, z, "w"), 1, 4, z)
        for z in (-7, -3): hanging_lamp(Frame(9, 13, z), 28)
        writing_desk(Frame(9, 10, -11, "w"))
        light(8, 11, -11, 12)
        # čakanie pri vstupe
        plant(Frame(5, 3, 5), 3, 1.1)
        plant(Frame(6, 3, -9), 7, 1.2)
        rope_post(Frame(2, 3, 1), None)
        writing_desk(Frame(5, 3, 1))
        clerk(5.6, 3, 2.7, 180, "writing")
        # zástavy medzi stĺpmi galérie
        for z in (-4, 2):
            banner(Frame(6, 8, z, "w"))
    # trezorová stena
    fill(-6, 3, -10, 6, 8, -10, "tuff_bricks")
    fill(-10, 3, -10, -7, 8, -10, "smooth_quartz")
    fill(7, 3, -10, 10, 8, -10, "smooth_quartz")
    fill(-2, 3, -10, 2, 7, -10, AIR)
    v = Frame(0, 5, -10)
    vault_frame(v)
    vault_disc()
    for x in (-6, -4, 4, 6): pilaster(Frame(x, 3, -9), 6, w=10, d=4)
    for x in (-5, 5):
        p = Frame(x, 3, -9)
        p.box(-4, 6, 0, 20, 84, 1.5, "blue_dark")
        wall_lamp(Frame(x, 6, -9))
        gold_bars(Frame(x, 3, -9), 3, 5, 1, 2)
    # koberec
    rug(-1, 1, 1, 5, 3)
    rug(-3, -9, 3, -9, 3)
    both(lambda: bench(Frame(5, 10, 5, "n"), 2))
    # kreslá: čakanie v sále vo výklenku (okno vedľa vedie na schody do veže, tam nie), po jednom vedľa guvernérovho stola, stolička ku každému čitateľskému pultu
    both(lambda: seat(8, 3, 5, "north"))
    both(lambda: seat(5, 10, -12, "west"))
    both(lambda: seat(10, 10, -11, "west", "chair"))
    # tabuľa so sadzbou na hrane galérie
    b = Frame(0, 9, -10)
    b.box(-58, -3, 20, 74, 15, 24, "gold_dark")
    with role("rate"):
        b.box(-56, -1, 21, 72, 13, 25, "blue_dark")
        b.box(-59, 15, 20, 75, 17, 26, "gold")
        anchor(b, "rate", 8, 6, 25, 122, 7)
    ledger_shelf(Frame(-2, 3, -13), 4, 5, 9)            # archív oproti otvoreným dverám
    # schody do trezoru za kruhovými dverami
    for i in range(6):
        fill(2 + i, 3 - i, -13, 2 + i, 2, -12, AIR)
        fill(2 + i, 2 - i, -13, 2 + i, 2 - i, -12, "polished_blackstone_brick_stairs[facing=west,half=bottom]")
    fill(8, -3, -13, 9, 2, -12, AIR)
    fill(8, -4, -13, 9, -4, -12, "polished_deepslate")
    fill(8, -3, -11, 8, -1, -11, AIR)
    balustrade(Frame(2, 3, -11), 128)
    for x in (2, 9): pedestal(Frame(x, 3, -11), ball=False)
    for x in (-6, 0, 6): hanging_lamp(Frame(x, 7, -12), 16)
    light(8, -1, -12, 14)
    # zadná galéria: pracovňa guvernéra
    g = Frame(-1, 10, -12)
    with role("desk"):
        g.box(-6, 12, 0, 54, 15, 22, "wood")
        g.box(-8, 15, -2, 56, 17, 24, "wood_light")
        for a in (-4, 36): g.box(a, 0, 2, a + 16, 12, 20, DOK)
        g.box(12, 3, 18, 36, 12, 20, SPR)
        g.box(18, 5, 20, 30, 10, 21, "gold")
        g.box(14, 17, 6, 26, 17.6, 16, "paper")
        g.box(30, 17, 6, 38, 20, 14, "leather")
        desk_lamp(g, 4, 17, 10)
        coins(g.at(2, 1, 0), 5, 4, 1, 4, 14)
    both(lambda: plant(Frame(4, 10, -13), 11, 1.2))
    clerk(.5, 10, -12.7, 0, "desk", "librarian", 5)
    light(0, 12, -11, 14)
    both(lambda: hanging_lamp(Frame(4, 13, -11), 28))
    rug(-4, -13, 4, -11, 10)
    both(lambda: rug(8, -9, 9, 2, 10))


def seat(x, y, z, facing, kind="armchair"):
    """Stolička alebo kreslo zo stavebnej sady podnikov (sedí sa v nich a nábytkový mod ich vie nahradiť); `facing` je kam sa pozerá sediaci."""
    low, top = {"armchair": (11, 18), "chair": (21, 24)}[kind]
    for dy, part in ((0, low), (1, top)): put(x, y + dy, z, f"realms_economy:biz_seat[facing={facing},part={part}]")


def banner(f):
    """Zástava so znakom meny zavesená z galérie."""
    f.box(0, 0, 3, 16, 2, 5, "gold_dark")
    f.box(1, -22, 3.5, 15, 0, 4.5, "blue")
    for i in range(4): f.box(1 + i * 1.7, -24 - i * 2, 3.5, 15 - i * 1.7, -22 - i * 2, 4.5, "gold" if i == 3 else "blue")
    f.relief(glyph(euro_img()), 3.5, -6, 4.5, 5.2, "gold_lit")


def vault():
    fill(-9, -4, -12, 9, 1, 4, lambda x, y, z: "deepslate_bricks" if hsh(x, y, z) < 80 else "deepslate_tiles")
    fill(-8, -3, -10, 8, 1, 3, AIR)
    for x in range(-8, 9):
        for z in range(-10, 4):
            put(x, -4, z, "polished_deepslate" if (x + z) % 2 else "polished_blackstone_bricks")
            if abs(x) == 4 or z in (-8, 0): put(x, -4, z, "waxed_cut_copper")
    @both
    def col():
        for z in (-8, 0): column(4, z, -3, 1, r=6)
        deposit_boxes(Frame(8, -3, -8, "w"), 9, 4)
        for z in (-10, -6, -2, 2):
            hanging_lamp(Frame(6, 0, z), 14)
        for x in (5, 7): gold_bars(Frame(x, -3, -10), 3, 5)
        money_sack(Frame(6, -3, -10), 8, 8)
        for x in (6, 7): gold_bars(Frame(x, -3, 3), 3, 4)
        money_sack(Frame(5, -3, 2), 5, 9, 0, 1.2)
        coins(Frame(5, -3, 1), 7, 3)
        coins(Frame(6, -3, 1), 7, 8)
    deposit_boxes(Frame(-3, -3, -10), 7, 4)
    # kruhové pódium s kopou zlata pod otvorom
    p = Frame(0, -3, -4)
    p.oct(8, 8, 44, 0, 4, "marble_dark")
    p.oct(8, 8, 40, 4, 6, "gold_dark")
    p.oct(8, 8, 38, 6, 7, "blue")
    for lvl, r in enumerate((3, 2, 1)):
        for dx in range(-r + 1, r):
            for dz in range(-r + 1, r):
                gold_bars(p.at(dx, 0, dz), 3, 4, 1, 2, 7 + lvl * 12)
    for i in range(14):
        a = math.tau * i / 14
        p.box(6 + math.cos(a) * 32, 7, 6 + math.sin(a) * 32, 10 + math.cos(a) * 32, 8 + (i * 5) % 6, 10 + math.sin(a) * 32, "gold_lit" if i % 2 else "gold")
    for x, z in ((-3, -7), (3, -7), (-3, -1), (3, -1)): light(x, -1, z, 14)


# ================================================================ okolie
def garden():
    fill(-16, -1, 8, 16, -1, 28, pave)
    for x in range(-14, 15):
        for z in range(-17, 8):
            if abs(x) > 12 or z < -15: put(x, -1, z, pave(x, 0, z))
    fill(-2, -1, 18, 2, -1, 34, lambda x, y, z: "smooth_quartz" if abs(x) == 2 else "polished_andesite" if (x + z) % 2 else "smooth_stone")

    @both
    def bed():
        # vyvýšené záhony s kamenným lemom
        fill(10, 0, 9, 15, 0, 11, "bricks")
        fill(11, 0, 9, 14, 0, 10, "grass_block")
        for f, L in ((Frame(10, 0, 11), 6), (Frame(15, 0, 11, "e"), 3)):
            f.box(-1, 12, 10, L * 16 + 1, 18, 19, Q)
        fill(10, 1, 11, 15, 1, 11, AIR)
        for x in range(10, 16):
            for z in (9, 10):
                h = hsh(x, 5, z)
                if z == 10 and x < 15: put(x, 1, z, ("azalea_leaves[persistent=true]", "flowering_azalea_leaves[persistent=true]")[h % 2])
                elif x < 15: put(x, 1, z, "flowering_azalea_leaves[persistent=true]" if h < 60 else "oak_leaves[persistent=true]")
        put(13, 2, 9, "azalea_leaves[persistent=true]")
        put(11, 2, 9, "flowering_azalea_leaves[persistent=true]")
        # kríky pozdĺž bokov
        for z in range(-15, 1):
            fill(14, -1, z, 14, -1, z, "grass_block")
            h = hsh(3, 7, z)
            put(14, 0, z, ("azalea_leaves[persistent=true]", "flowering_azalea_leaves[persistent=true]", "oak_leaves[persistent=true]", "azalea_leaves[persistent=true]")[h % 4])
            if h % 5 == 0: put(14, 1, z, "azalea_leaves[persistent=true]")
        for z in (22, 27): lamp_post(5, 0, z)
        bench(Frame(6, 0, 24, "w"), 2)
        tree(20, 13); tree(21, 1); tree(20, -12); tree(22, 27)
        # kvetinové pásy na námestí s kamenným lemom
        fill(8, -1, 20, 15, -1, 26, "grass_block")
        for f, L in ((Frame(8, 0, 26), 8), (Frame(15, 0, 20, "n"), 8), (Frame(15, 0, 26, "e"), 7), (Frame(8, 0, 20, "w"), 7)):
            f.box(0, 0, 10, L * 16, 5, 16, Q)
        for x in range(8, 16):
            for z in range(20, 27):
                h = hsh(x, 11, z)
                e = x in (8, 15) or z in (20, 26)
                if (x, z) in ((11, 23), (12, 23)): continue
                if e: put(x, 0, z, "azalea_leaves[persistent=true]" if h < 60 else "flowering_azalea_leaves[persistent=true]")
                else: put(x, 0, z, ("red_tulip", "white_tulip", "cornflower", "azure_bluet", "allium", "short_grass", "short_grass", "oxeye_daisy")[h % 8])
        fountain(11, 0, 23)
        for x in range(-30, 31):
            for z in range(-30, 46):
                h = hsh(x, 13, z)
                if x > 15 and h < 26: put(x, 0, z, "short_grass" if h < 20 else ("dandelion", "poppy", "cornflower", "oxeye_daisy")[h % 4])


def fountain(x, y, z):
    """Socha váh na podstavci uprostred záhona."""
    f = Frame(x, y, z)
    class Off(Frame):
        def box(self, x0, y0, z0, x1, y1, z1, *a): Frame.box(self, x0 * 1.7 + 2, y0 * 1.7, z0 * 1.7 - 6, x1 * 1.7 + 2, y1 * 1.7, z1 * 1.7 - 6, *a)
    statue_scales(Off(x, y, z))


def tree(x, z):
    r = random.Random(x * 7 + z)
    h = r.randint(4, 5)
    for dx in range(-3, 4):
        for dy in range(-1, 4):
            for dz in range(-3, 4):
                if dx * dx + dz * dz + (dy - 1) ** 2 * 1.6 < 8.5 + r.uniform(-1.5, 1): put(x + dx, h + dy, z + dz, "oak_leaves[persistent=true]")
    fill(x, 0, z, x, h, z, "oak_log[axis=y]")


def main(views_file=None):
    shell()
    mansard()
    portico_roof()
    both(turret)
    flag(12, 39, 4)
    flag(-12, 39, 4)
    clock_tower()
    clock_hands()
    vault()
    # podlaha sály nad trezorom ostáva (y = 2)
    facade()
    entablature()
    sides()
    hall()
    garden()
    look("front", "Priečelie", (.5, 13, 38), (.5, 24.2, 0), 80)
    look("oblique", "Šikmo spredu", (24, 13, 33), (-1, 21.5, 0), 85)
    look("oblique2", "Pohľad z ulice", (-3.6, 2.4, 30), (1.5, 17.5, 4), 85)
    look("aerial", "Zozadu zhora", (-26, 28, -30), (0, 19.5, -3), 80)
    look("entrance", "Vstup", (3.6, 2.6, 21), (-.5, 9, 6), 78)
    look("pediment", "Štít s reliéfom", (4, 15, 27), (.5, 18.5, 10), 60)
    look("side", "Bočná stena", (26, 13, -9), (11, 11.5, -5), 75)
    look("turret", "Nárožná veža", (22, 24, 19), (10, 25, 3), 78)
    look("clock", "Hodinová veža", (9, 34, 17), (0, 36, -4), 75)
    look("lion", "Lev na schodisku", (5.2, 4.8, 18.6), (8, 4.2, 14.4), 62)
    look("door", "Vchod a bankomaty", (2.6, 5.3, 12.4), (4, 5.6, 6), 85)
    look("hall", "Sála od vchodu", (.5, 6.9, 2.4), (.5, 6.7, -10), 88)
    look("hall2", "Sála z galérie", (5.6, 13.2, 3.9), (-3, 4.4, -9), 80)
    look("tellers", "Prepážky", (-3.4, 5.2, .8), (8, 5, -5), 75)
    look("teller_close", "Prepážka zblízka", (4.6, 5.0, -2.4), (8.4, 4.4, -.6), 65)
    look("office", "Pracovňa guvernéra na galérii", (-3.4, 12.2, -9.6), (2.4, 10.6, -12.6), 80)
    look("vault", "Trezor", (-2.4, -.3, 3.2), (.8, -2.4, -6), 85)
    look("vault2", "Pohľad zo sály do trezoru", (2.2, 7.4, .4), (-.6, -3, -4.6), 80)
    look("up", "Luster a šachta hodinovej veže", (4.6, 5, 1.8), (0, 13.5, -4.4), 85)
    look("vault_door", "Trezorové dvere", (.5, 6.6, -6.2), (.5, 5.7, -10), 78)
    look("back", "Zadná strana so služobnou bránou", (12, 4, -30), (-.5, 13, -12), 85)
    look("dusk", "Podvečer", (-4.6, 2.6, 31), (1, 17, 2), 82, 12900)
    look("vault_stairs", "Za dverami: schody do trezoru", (-1.2, 5.2, -10.8), (6, 0, -12.6), 85)
    look("balcony", "Balkón nad vchodom", (-5.4, 11.7, 8.2), (1, 10.6, 7.2), 80)
    look("deposit", "Bezpečnostné schránky", (4, -1.2, -4), (8.5, -1.6, -5), 80)
    export(Path(__file__).resolve().parents[3] / "economy/src/main/resources", LOT)
    if views_file: Path(views_file).write_text("\n".join(views) + "\n")


if __name__ == "__main__": main(*sys.argv[1:2])
