#!/usr/bin/env python3
"""Vrstvy vzhľadu obyvateľov (C4). Hra ich skladá do jednej textúry podľa pleti, vlasov, veku, odevu a práce.

Sivé vrstvy (skin, hair_*, beard_*, cloth_*, iris, brow, pants) farbí hra, ostatné majú vlastnú farbu.
Rozloženie 128×64: vľavo postava hráča (64×64), vpravo doplnky (drdol, vrkoč, dlhé vlasy, brada, klobúky, sukňa).
Spustenie: python3 tools/art/civ/postavy.py [--nahlad subor.png]
"""
import random
import sys
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parents[3] / "economy/src/main/resources/assets/realms_economy/textures/entity/person"
W, H = 128, 64
# meno: (u, v, šírka, výška, hĺbka)
BOX = {
    "head": (0, 0, 8, 8, 8), "hat": (32, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "jacket": (16, 32, 8, 12, 4),
    "arm_r": (40, 16, 4, 12, 4), "arm_l": (32, 48, 4, 12, 4), "sleeve_r": (40, 32, 4, 12, 4), "sleeve_l": (48, 48, 4, 12, 4),
    "leg_r": (0, 16, 4, 12, 4), "leg_l": (16, 48, 4, 12, 4), "pants_r": (0, 32, 4, 12, 4), "pants_l": (0, 48, 4, 12, 4),
    "bun": (72, 0, 4, 4, 3), "braid": (88, 0, 2, 10, 2), "long": (96, 0, 8, 7, 2), "beard": (64, 8, 6, 4, 1),
    "brim": (64, 16, 14, 1, 14), "crown": (64, 32, 8, 4, 8), "cap": (96, 32, 8, 2, 8), "skirt": (64, 46, 9, 11, 5),
    "cloak": (92, 46, 8, 13, 1), "pack": (110, 46, 6, 6, 3), "pouch": (110, 56, 3, 3, 1), "stick": (120, 56, 1, 7, 1),
}
ARMS, LEGS = ("arm_r", "arm_l"), ("leg_r", "leg_l")
SIDES = ("right", "front", "left", "back")


def rect(part, side):
    u, v, w, h, d = BOX[part]
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}[side]


class Layer:
    def __init__(self, seed):
        self.im = Image.new("RGBA", (W, H))
        self.rng = random.Random(seed)

    def px(self, part, side, x, y, c, noise=0):
        u, v, w, h = rect(part, side)
        if 0 <= x < w and 0 <= y < h:
            n = self.rng.randint(-noise, noise) if noise else 0
            a = c[3] if len(c) > 3 else 255
            self.im.putpixel((u + x, v + y), tuple(max(0, min(255, k + n)) for k in c[:3]) + (a,))

    def fill(self, part, side, c, x0=0, y0=0, x1=None, y1=None, noise=5):
        _, _, w, h = rect(part, side)
        for y in range(y0, h if x1 is None and y1 is None else (y1 if y1 is not None else h)):
            for x in range(x0, w if x1 is None else x1):
                self.px(part, side, x, y, c, noise)

    def wrap(self, part, c, y0=0, y1=None, noise=5, shade=True):
        """Pás okolo celého dielu; boky a zadná strana o kúsok tmavšie."""
        for s in SIDES:
            k = 0 if s == "front" or not shade else 10 if s != "back" else 16
            self.fill(part, s, tuple(v - k for v in c[:3]) + tuple(c[3:]), 0, y0, rect(part, s)[2], y1, noise)

    def cube(self, part, c, noise=5):
        self.wrap(part, c, noise=noise)
        self.fill(part, "top", tuple(min(255, v + 8) for v in c[:3]), noise=noise)
        self.fill(part, "bottom", tuple(v - 24 for v in c[:3]), noise=noise)

    def save(self, name):
        OUT.mkdir(parents=True, exist_ok=True)
        self.im.save(OUT / f"{name}.png")


def g(v):
    return (v, v, v)


def skin():
    l = Layer("skin")
    l.cube("head", g(236), 3)
    for x in range(8):
        l.px("head", "front", x, 7, g(222), 2)
    for x in (1, 6):
        l.px("head", "front", x, 5, (240, 214, 208), 2)          # líca
    for s in ("right", "left"):                                    # uši
        for y in (4, 5):
            l.px("head", s, 4, y, g(212))
            l.px("head", s, 3, y, g(226))
    l.cube("body", g(232), 3)
    for p in ARMS + LEGS:
        l.cube(p, g(232), 3)
        for s in SIDES:
            for x in range(4):
                l.px(p, s, x, 11, g(216), 2)
    l.save("skin")


def face():
    l = Layer("eyes")
    for x in (1, 6):
        l.px("head", "front", x, 4, (244, 242, 236))
    l.save("eyes")
    l = Layer("iris")
    for x in (2, 5):
        l.px("head", "front", x, 4, g(235))
    l.save("iris")
    # Nos je len jemný tieň na tvári, nič z nej netrčí.
    for i, dots in enumerate((((3, 5, 40), (4, 5, 40)), ((3, 5, 26), (4, 5, 52)), ((3, 4, 18), (4, 4, 18), (3, 5, 46), (4, 5, 46)))):
        l = Layer(f"nose{i}")
        for x, y, a in dots:
            l.px("head", "front", x, y, (96, 44, 30, a))
        l.save(f"nose_{i}")
    # Ústa: pokojné, úsmev, široké a malé.
    for i, dots in enumerate((((3, 6, 120), (4, 6, 120)), ((2, 6, 90), (3, 6, 135), (4, 6, 135), (5, 6, 90), (2, 5, 34), (5, 5, 34)),
                              ((2, 6, 105), (3, 6, 125), (4, 6, 125), (5, 6, 105)), ((3, 6, 145), (4, 6, 70)))):
        l = Layer(f"mouth{i}")
        for x, y, a in dots:
            l.px("head", "front", x, y, (120, 48, 40, a))
        l.save(f"mouth_{i}")
    l = Layer("freckles")
    for x, y in ((1, 5), (2, 5), (5, 5), (6, 5), (0, 6), (7, 5)):
        l.px("head", "front", x, y, (150, 78, 40, 74 if (x + y) % 2 else 48))
    l.save("freckles")
    l = Layer("patches")                                             # svetlejšie miesta na pleti (vitiligo)
    for part, side, x0, y0, x1, y1 in (("head", "front", 5, 2, 8, 5), ("head", "front", 0, 6, 3, 8), ("head", "left", 0, 2, 2, 6), ("arm_r", "front", 1, 8, 3, 12),
                                       ("arm_r", "right", 0, 7, 3, 10), ("arm_l", "front", 0, 9, 2, 12), ("arm_l", "left", 1, 8, 4, 11)):
        for y in range(y0, y1):
            for x in range(x0, x1):
                if l.rng.random() < .8:
                    l.px(part, side, x, y, (246, 220, 204, 170), 4)
    l.save("patches")
    l = Layer("scar")
    for x, y in ((5, 2), (5, 3), (6, 5), (6, 6)):
        l.px("head", "front", x, y, (196, 96, 84, 120))
    l.save("scar")
    l = Layer("glasses")
    wire = (70, 58, 40)
    for x in (0, 3, 4, 7):
        l.px("head", "front", x, 4, wire, 6)
    for x in (1, 2, 5, 6):
        l.px("head", "front", x, 5, wire + (150,), 6)
    for s in ("right", "left"):
        for x in range(4, 8) if s == "right" else range(4):
            l.px("head", s, x, 4, wire, 6)
    l.save("glasses")
    l = Layer("lashes")
    for x in (1, 6):
        l.px("head", "front", x, 3, (40, 26, 20, 90))
    for x in (3, 4):
        l.px("head", "front", x, 6, (170, 52, 56, 120))
    l.save("lashes")
    # Obočie: bežné, jemné a husté.
    for i, (a, xs) in enumerate(((210, (1, 2, 5, 6)), (120, (1, 2, 5, 6)), (255, (0, 1, 2, 5, 6, 7)))):
        l = Layer(f"brow{i}")
        for x in xs:
            l.px("head", "front", x, 3, g(150 if x not in (0, 7) else 165) + (a if x not in (0, 7) else 150,))
        l.save(f"brow_{i}")
    l = Layer("age")
    for x, y in ((0, 5), (7, 5), (2, 5), (5, 5), (2, 2), (4, 2), (5, 2), (1, 6), (6, 6)):
        l.px("head", "front", x, y, (70, 40, 30, 46))
    l.save("age")


def strands(l, part, side, y0, y1, x0=0, x1=None, base=205):
    """Vlasy po prameňoch: stĺpce rôznej svetlosti."""
    w = rect(part, side)[2]
    for x in range(x0, w if x1 is None else x1):
        k = base + l.rng.choice((-26, -12, 0, 10, 20))
        for y in range(y0, y1):
            l.px(part, side, x, y, g(k), 6)


def fringe(l, part, heights):
    for x, h in enumerate(heights):
        k = 205 + l.rng.choice((-22, -8, 8, 18))
        for y in range(h):
            l.px(part, "front", x, y, g(k), 5)


def cover(l, side, back, front, volume=True):
    """Vlasy na hlave: {side}/{back} dĺžka v bokoch a vzadu, {front} ofina po stĺpcoch."""
    for part in ("head", "hat") if volume else ("head",):
        strands(l, part, "top", 0, 8)
        for s in ("right", "left"):
            w = 8
            for x in range(w):
                back_side = x < 4 if s == "right" else x >= 4
                strands(l, part, s, 0, side + (1 if back_side else 0) if side < 8 else 8, x, x + 1)
        strands(l, part, "back", 0, back)
        fringe(l, part, front)


def coils(l):
    """Husté drobné kučery okolo celej hlavy; objem im dá model."""
    cover(l, 6, 7, (4, 3, 2, 2, 2, 2, 3, 4))
    for part in ("head", "hat"):
        for s in SIDES + ("top",):
            u, v, w, h = rect(part, s)
            for y in range(h):
                for x in range(w):
                    if l.im.getpixel((u + x, v + y))[3]:
                        l.px(part, s, x, y, g(l.rng.choice((150, 178, 205, 236))), 6)


def hair():
    for who in "mf":
        l = Layer(f"hair{who}6")
        if who == "m":                                              # zviazané dozadu do uzla
            cover(l, 4, 7, (3, 2, 1, 1, 1, 1, 2, 3), False)
            for s in SIDES + ("top", "bottom"):
                strands(l, "bun", s, 0, rect("bun", s)[3])
        else:                                                       # na krátko s ofinou nabok
            cover(l, 3, 5, (1, 1, 2, 2, 3, 3, 3, 4))
        l.save(f"hair_{who}6")
        l = Layer(f"hair{who}7")
        coils(l)
        l.save(f"hair_{who}7")
        for i in range(6):
            l = Layer(f"hair{who}{i}")
            if who == "m":
                if i == 0:
                    cover(l, 3, 5, (3, 2, 2, 2, 2, 2, 2, 3))
                elif i == 1:
                    cover(l, 3, 6, (3, 3, 3, 2, 2, 1, 1, 3))
                elif i == 2:                                        # kučery
                    cover(l, 4, 6, (3, 2, 3, 2, 3, 2, 3, 3))
                    for s in SIDES + ("top",):
                        for _ in range(16):
                            _, _, w, h = rect("hat", s)
                            x, y = l.rng.randrange(w), l.rng.randrange(4 if s != "top" else h)
                            l.px("hat", s, x, y, g(l.rng.choice((160, 235))))
                elif i == 3:                                        # po plecia
                    cover(l, 7, 8, (5, 3, 2, 1, 1, 2, 3, 5))
                    for s in SIDES + ("top",):
                        strands(l, "long", s, 0, rect("long", s)[3] if s == "top" else 3)
                elif i == 4:                                        # ustupujúce vlasy
                    for s in ("right", "left"):
                        strands(l, "head", s, 2, 5)
                    strands(l, "head", "back", 1, 6)
                else:
                    cover(l, 2, 4, (2, 1, 1, 1, 1, 1, 1, 2), False)
            else:
                if i == 0:                                          # mikádo
                    cover(l, 7, 8, (6, 3, 2, 2, 2, 2, 3, 6))
                elif i == 1:                                        # krátke
                    cover(l, 4, 7, (4, 3, 3, 2, 2, 1, 2, 4))
                elif i == 2:                                        # kučery po plecia
                    cover(l, 8, 8, (7, 3, 2, 1, 2, 2, 3, 7))
                    for s in SIDES:
                        for _ in range(18):
                            l.px("hat", s, l.rng.randrange(8), l.rng.randrange(8 if s != "front" else 2), g(l.rng.choice((158, 238))))
                    for s in SIDES + ("top", "bottom"):
                        strands(l, "long", s, 0, min(4, rect("long", s)[3]))
                elif i == 3:                                        # dlhé rovné
                    cover(l, 8, 8, (7, 3, 1, 1, 1, 1, 3, 7))
                    for s in SIDES + ("top", "bottom"):
                        strands(l, "long", s, 0, rect("long", s)[3])
                elif i == 4:                                        # drdol
                    cover(l, 4, 7, (4, 3, 2, 1, 1, 2, 3, 4), False)
                    for s in SIDES + ("top", "bottom"):
                        strands(l, "bun", s, 0, rect("bun", s)[3])
                else:                                               # vrkoč
                    cover(l, 5, 8, (5, 3, 2, 1, 1, 2, 3, 5), False)
                    for s in SIDES + ("top", "bottom"):
                        h = rect("braid", s)[3]
                        for y in range(h):
                            for x in range(2):
                                l.px("braid", s, x, y, g(225 if (x + y) % 2 else 165), 6)
                        if h > 2:
                            for x in range(2):
                                l.px("braid", s, x, 8, (150, 60, 50))
            l.save(f"hair_{who}{i}")


def beards():
    l = Layer("b1")
    for x in range(2, 6):
        l.px("head", "front", x, 5, g(190), 10)
    l.save("beard_1")
    l = Layer("b2")
    for part in ("head",):
        for x in range(8):
            for y in (6, 7) if 1 < x < 6 else (5, 6, 7):
                l.px(part, "front", x, y, g(104 if x in (3, 4) and y == 6 else 188) + (235,), 12)
        for s in ("right", "left"):
            for y in (5, 6, 7):
                for x in range(5, 8) if s == "right" else range(3):
                    l.px(part, s, x, y, g(180) + (225,), 12)
    l.save("beard_2")
    for x in range(2, 6):
        l.px("head", "front", x, 5, g(195), 10)
    for s in SIDES + ("bottom",):
        strands(l, "beard", s, 0, rect("beard", s)[3], base=190)
    l.save("beard_3")


def folds(l, part, y0, y1, amount=16):
    """Záhyby látky: zvislé tmavšie pruhy."""
    for s in SIDES:
        w = rect(part, s)[2]
        for x in range(w):
            if (x * 7 + len(s)) % 5 in (1, 4):
                u, v, _, _ = rect(part, s)
                for y in range(y0, y1):
                    r, gg, b, a = l.im.getpixel((u + x, v + y))
                    if a:
                        l.im.putpixel((u + x, v + y), (r - amount, gg - amount, b - amount, a))


def clothes():
    # Tunika (muži): telo, rukávy a lem po stehná. Šaty (ženy): telo, rukávy, sukňa. Sivé, farbí ich hra.
    for who in "mf":
        for cut in range(4):
            l = Layer(f"cloth{who}{cut}")
            l.cube("body", g(222), 5)
            folds(l, "body", 6, 12)
            for p in ARMS:
                end = (10, 10, 6, 9)[cut]
                l.wrap(p, g(220), 0, end)
                l.fill(p, "top", g(228))
                for s in SIDES:
                    for x in range(4):
                        l.px(p, s, x, end - 1, g(178), 4)
            for x in range(2, 6):                                   # výstrih
                for y in range((1, 2, 1, 2)[cut]):
                    if (cut != 1 or x in (3, 4) or y == 0) and (cut != 3 or 2 + y <= x <= 5 - y):
                        l.im.putpixel((rect("body", "front")[0] + x, rect("body", "front")[1] + y), (0, 0, 0, 0))
            if cut == 1:                                            # šnurovanie
                for y in range(2, 6):
                    l.px("body", "front", 3 + y % 2, y, g(120))
            if cut == 2:                                            # lem na prsiach
                for s in SIDES:
                    for x in range(rect("body", s)[2]):
                        l.px("body", s, x, 4, g(255) if x % 2 else g(165))
            if who == "m":
                for p in LEGS:
                    for s in SIDES:
                        l.fill("pants" + p[3:], s, g(214 if s == "front" else 200), 0, 0, 4, 4)
                        for x in range(4):
                            l.px("pants" + p[3:], s, x, 3, g(172), 4)
            else:
                l.cube("skirt", g(218), 5)
                folds(l, "skirt", 0, 11, 20)
                for s in SIDES:
                    for x in range(rect("skirt", s)[2]):
                        l.px("skirt", s, x, 10, g(168), 4)
                        if cut in (1, 3):
                            l.px("skirt", s, x, 8, g(250 if x % 2 else 180))
                for p in LEGS:
                    l.wrap(p, g(205), 0, 8)
            l.save(f"cloth_{who}{cut}")
            l = Layer(f"belt{who}{cut}")
            belt = ((92, 60, 34), (70, 46, 30), (120, 84, 44), (88, 40, 34))[cut]
            for s in SIDES:
                w = rect("body", s)[2]
                for x in range(w):
                    l.px("body", s, x, 9 if who == "m" else 8, belt, 6)
            for x in (3, 4):
                l.px("body", "front", x, 9 if who == "m" else 8, (206, 170, 84))
            l.save(f"belt_{who}{cut}")
    l = Layer("pants")
    for p in LEGS:
        l.wrap(p, g(214), 0, 9)
        l.fill(p, "top", g(200))
    l.save("pants")
    l = Layer("boots")
    for p in LEGS:
        l.wrap(p, (84, 56, 36), 8, 12)
        l.fill(p, "bottom", (52, 34, 24))
        for s in SIDES:
            for x in range(4):
                l.px(p, s, x, 8, (112, 78, 50), 5)
                l.px(p, s, x, 11, (58, 38, 26), 4)
    l.save("boots")


def apron(l, c, bib=True, low="skirt"):
    dark = tuple(v - 30 for v in c)
    if bib:
        l.fill("jacket", "front", c, 1, 2, 7, 12)
        for x in (1, 6):
            for y in range(2):
                l.px("jacket", "front", x, y, dark, 4)
        for y in range(5):
            l.px("jacket", "back", 1 + y, y, dark)
            l.px("jacket", "back", 6 - y, y, dark)
    for s in SIDES:
        for x in range(rect("jacket", s)[2]):
            l.px("jacket", s, x, 8, dark, 4)
    for x in range(1, 8):                                            # žena cez sukňu, muž cez nohy
        for y in range(9):
            l.px("skirt", "front", x, y, c if y < 8 else dark, 5)
    for p in ("pants_r", "pants_l"):
        l.fill(p, "front", c, 0, 0, 4, 6)
        for x in range(4):
            l.px(p, "front", x, 6, dark, 4)


def headwear(l, part, c, noise=6):
    l.cube(part, c, noise)


def jobs():
    leather, linen = (134, 92, 54), (232, 226, 210)
    l = Layer("builder")                                             # kožená zástera, opasok s náradím, čapica
    apron(l, leather)
    l.wrap("jacket", (78, 50, 30), 8, 10)
    for x, c in ((1, (160, 160, 168)), (5, (196, 150, 90)), (6, (160, 160, 168))):
        for y in (9, 10):
            l.px("jacket", "front", x, y, c)
    headwear(l, "cap", (150, 58, 44))
    l.save("job_builder")
    l = Layer("farmer")                                              # slamený klobúk, traky
    straw = (222, 190, 108)
    for s in ("top", "bottom"):
        l.fill("brim", s, straw if s == "top" else (176, 144, 76), noise=12)
    l.wrap("brim", (196, 160, 84))
    l.cube("crown", straw, 12)
    l.wrap("crown", (140, 58, 44), 3, 4)
    for x in (1, 6):
        for y in range(9):
            l.px("jacket", "front", x, y, (104, 70, 40), 5)
            l.px("jacket", "back", x, y, (94, 62, 36), 5)
    l.save("job_farmer")
    l = Layer("forester")                                            # zelená vesta s kožušinou
    green = (62, 92, 54)
    for s in SIDES:
        l.fill("jacket", s, green, 0, 0, rect("jacket", s)[2], 10)
        for x in range(rect("jacket", s)[2]):
            l.px("jacket", s, x, 0, (190, 170, 138), 10)
            l.px("jacket", s, x, 9, (44, 66, 40), 4)
    l.fill("jacket", "top", (190, 170, 138), noise=10)
    for y in range(1, 9):
        for x in (3, 4):
            u, v, _, _ = rect("jacket", "front")
            l.im.putpixel((u + x, v + y), (0, 0, 0, 0))
    headwear(l, "cap", (54, 82, 48))
    l.wrap("cap", (120, 84, 50), 1, 2)
    l.save("job_forester")
    l = Layer("cook")
    apron(l, linen)
    l.cube("crown", (244, 242, 234), 4)
    folds(l, "crown", 0, 3, 14)
    l.wrap("crown", (214, 210, 198), 3, 4)
    l.save("job_cook")
    l = Layer("innkeeper")                                           # tmavá vesta a krátka zástera
    vest = (104, 44, 52)
    for s in SIDES:
        l.fill("jacket", s, vest, 0, 0, rect("jacket", s)[2], 9)
    for y in range(4):
        for x in range(3 - y // 2, 5 + y // 2 - (1 if y < 2 else 0)):
            u, v, _, _ = rect("jacket", "front")
            l.im.putpixel((u + x, v + y), (0, 0, 0, 0))
    for y in (4, 6):
        l.px("jacket", "front", 4, y, (220, 186, 96))
    apron(l, linen, False)
    l.save("job_innkeeper")
    l = Layer("brewer")
    apron(l, (110, 74, 52))
    headwear(l, "cap", (92, 70, 48))
    for x in range(1, 7):
        l.px("jacket", "front", x, 7, (196, 150, 70), 6)
    l.save("job_brewer")
    for name, robe, trim, cap in (("teacher", (52, 58, 88), (206, 172, 88), (40, 44, 70)), ("healer", (228, 230, 224), (70, 138, 122), (238, 238, 232)), ("herbalist", (92, 116, 70), (206, 190, 130), (70, 92, 56)), ("priest", (238, 234, 222), (198, 158, 70), (150, 46, 48)), ("scholar", (84, 64, 122), (150, 214, 226), (62, 46, 94)), ("clerk", (58, 62, 70), (214, 176, 84), (40, 42, 50)), ("bather", (238, 236, 228), (58, 140, 146), (240, 238, 232))):
        l = Layer(name)
        l.cube("jacket", robe, 5)
        folds(l, "jacket", 2, 12, 12)
        for p in ("sleeve_r", "sleeve_l"):
            l.wrap(p, robe, 0, 9)
            l.fill(p, "top", robe)
            for s in SIDES:
                for x in range(4):
                    l.px(p, s, x, 8, trim, 5)
        l.cube("skirt", robe, 5)
        folds(l, "skirt", 0, 11, 14)
        for s in SIDES:
            for x in range(9):
                l.px("skirt", s, x, 10, trim, 5)
        for y in range(12):
            l.px("jacket", "front", 3, y, trim, 5)
            l.px("jacket", "front", 4, y, trim, 5)
        for x in range(8):
            l.px("jacket", "front", x, 0, (236, 232, 220) if name == "teacher" else trim)
        headwear(l, "cap", cap, 4)
        l.wrap("cap", trim, 1, 2)
        l.save("job_" + name)
    # C5: remeselníci, baník a kuriér. Zástera, čapica a pás s náradím; kuriér má krošňu na chrbte.
    for name, front, cap, trim in (("fisher", (74, 112, 134), (214, 176, 62), (236, 230, 212)), ("shipwright", (126, 92, 58), (48, 74, 112), (236, 230, 212)), ("carpenter", (150, 112, 66), (96, 118, 70), (214, 178, 116)), ("smith", (70, 54, 46), (52, 50, 54), (150, 153, 160)), ("mason", (176, 170, 158), (120, 116, 108), (222, 218, 208)), ("baker", (240, 234, 220), (244, 242, 234), (202, 142, 72)), ("gladiator", (112, 70, 42), (176, 132, 62), (206, 164, 84))):
        l = Layer(name)
        apron(l, front)
        headwear(l, "cap", cap)
        l.wrap("cap", trim, 1, 2)
        l.wrap("jacket", (78, 50, 30), 8, 9)
        for x in (1, 3, 6):
            l.px("jacket", "front", x, 9, trim)
        l.save("job_" + name)
    l = Layer("miner")                                               # žltá prilba s lampou, tmavá vesta
    for s in SIDES:
        l.fill("jacket", s, (74, 72, 76), 0, 0, rect("jacket", s)[2], 10)
    for y in range(8):
        for x in (1, 6):
            l.px("jacket", "front", x, y, (214, 168, 62), 5)
            l.px("jacket", "back", x, y, (214, 168, 62), 5)
    l.wrap("jacket", (78, 50, 30), 8, 10)
    headwear(l, "cap", (216, 170, 58))
    l.wrap("cap", (176, 132, 40), 2, 3)
    for x in (3, 4):
        for y in (0, 1):
            l.px("cap", "front", x, y, (255, 240, 180), 3)
    l.save("job_miner")
    l = Layer("courier")                                             # modrá vesta, popruhy a krošňa
    for s in SIDES:
        l.fill("jacket", s, (52, 78, 118), 0, 0, rect("jacket", s)[2], 9)
    for y in range(9):
        for x in (1, 6):
            l.px("jacket", "front", x, y, (134, 92, 54), 6)
    for y in range(1, 9):
        for x in range(8):
            l.px("jacket", "back", x, y, (164, 122, 72) if y % 3 else (112, 78, 44), 8)
    headwear(l, "cap", (44, 66, 102))
    l.wrap("cap", (212, 170, 72), 1, 2)
    l.save("job_courier")
    l = Layer("trader")                                              # vínová vesta s mosadznými gombíkmi, klobúk a mešec
    for s in SIDES:
        l.fill("jacket", s, (112, 38, 44), 0, 0, rect("jacket", s)[2], 10)
    for y in range(10):
        l.px("jacket", "front", 3, y, (240, 230, 206), 3)
        l.px("jacket", "front", 4, y, (240, 230, 206), 3)
    for y in (2, 5, 8):
        l.px("jacket", "front", 5, y, (222, 178, 74), 3)
    l.wrap("jacket", (66, 44, 30), 9, 10)
    l.fill("jacket", "right", (170, 128, 64), 1, 8, 3, 11)
    headwear(l, "cap", (70, 28, 34))
    l.wrap("cap", (216, 172, 72), 1, 2)
    l.save("job_trader")
    l = Layer("guard")                                               # prešívaný kabátec, pancier, prilba a červený pás
    steel, dark = (166, 170, 178), (108, 112, 122)
    for s in SIDES:
        w = rect("jacket", s)[2]
        l.fill("jacket", s, steel, 0, 0, w, 8, noise=6)
        for x in range(w):
            l.px("jacket", s, x, 7, dark, 5)
            for y in (8, 9, 10, 11):
                l.px("jacket", s, x, y, (124, 34, 38) if (x + y) % 3 else (98, 26, 30), 5)
    for y in range(1, 7):
        l.px("jacket", "front", 3, y, (206, 210, 216), 4)
        l.px("jacket", "front", 4, y, dark, 4)
    for p in ("sleeve_r", "sleeve_l"):
        l.wrap(p, steel, 0, 3)
        l.fill(p, "top", steel)
        l.wrap(p, (124, 34, 38), 3, 4)
    l.wrap("jacket", (66, 44, 30), 8, 9)
    headwear(l, "cap", steel, 5)
    l.wrap("cap", dark, 2, 3)
    l.save("job_guard")
    l = Layer("keeper")                                              # okrová vesta, špinavá zástera, čiapka s maliarskou škvrnou
    for s in SIDES:
        l.fill("jacket", s, (190, 132, 62), 0, 0, rect("jacket", s)[2], 9)
    apron(l, (206, 200, 184), False)
    for x, y, c in ((2, 9, (90, 126, 150)), (5, 8, (170, 70, 52)), (4, 10, (110, 140, 84))):
        l.px("jacket", "front", x, y, c)
    l.wrap("jacket", (78, 50, 30), 7, 8)
    headwear(l, "cap", (206, 200, 184))
    l.wrap("cap", (190, 132, 62), 1, 2)
    l.save("job_keeper")
    l = Layer("steward")                                             # dlhý tmavozelený kabát so zlatou reťazou úradu
    robe, gold = (38, 62, 54), (222, 180, 76)
    l.cube("jacket", robe, 5)
    folds(l, "jacket", 2, 12, 10)
    for p in ("sleeve_r", "sleeve_l"):
        l.wrap(p, robe, 0, 9)
        l.fill(p, "top", robe)
        for s in SIDES:
            for x in range(4):
                l.px(p, s, x, 8, gold, 4)
    l.cube("skirt", robe, 5)
    folds(l, "skirt", 0, 11, 12)
    for x, y in ((1, 0), (1, 1), (2, 2), (3, 3), (4, 3), (5, 2), (6, 1), (6, 0)):
        l.px("jacket", "front", x, y, gold, 4)
    for x in (3, 4):
        l.px("jacket", "front", x, 4, (240, 208, 120), 3)
    headwear(l, "cap", (30, 48, 42))
    l.wrap("cap", gold, 1, 2)
    l.save("job_steward")


def gear():
    """Doplnky postavy: plášť (farbí hra), batoh, mešec, palica, remene batoha a šatka na hlave (farbí hra)."""
    l = Layer("cloak")
    l.cube("cloak", g(214), 5)
    folds(l, "cloak", 1, 13, 18)
    for s in ("front", "back"):
        for x in range(8):
            l.px("cloak", s, x, 0, g(238), 4)                        # golier
            l.px("cloak", s, x, 12, g(168), 5)                       # lem
    l.save("cloak")
    l = Layer("gear")
    leather, dark, buckle = (138, 96, 58), (92, 62, 38), (214, 180, 96)
    l.cube("pack", leather, 8)
    for s in SIDES:
        w = rect("pack", s)[2]
        for x in range(w):
            l.px("pack", s, x, 2, dark, 4)                           # klopa
    for x in (1, 4):
        for y in (2, 3):
            l.px("pack", "back", x, y, buckle, 4)
    l.fill("pack", "top", (196, 178, 140), noise=8)                  # zrolovaná deka
    l.cube("pouch", (122, 82, 48), 6)
    for x in range(3):
        l.px("pouch", "front", x, 0, dark, 4)
    l.px("pouch", "front", 1, 1, buckle)
    l.cube("stick", (122, 88, 52), 8)
    l.fill("stick", "top", (150, 112, 68))
    l.save("gear")
    l = Layer("straps")
    for x in (1, 6):
        for y in range(8):
            l.px("jacket", "front", x, y, dark, 5)
            l.px("jacket", "back", x, y, dark, 5)
    l.save("straps")
    l = Layer("plaincap")                                            # čapica ľudí bez pracovnej (farbí hra)
    l.cube("cap", g(206), 6)
    l.wrap("cap", g(150), 1, 2)
    l.save("plaincap")
    l = Layer("plainhat")                                            # klobúk so strieškou (farbí hra)
    for s in ("top", "bottom"):
        l.fill("brim", s, g(214) if s == "top" else g(160), noise=8)
    l.wrap("brim", g(186))
    l.cube("crown", g(214), 8)
    l.wrap("crown", g(120), 3, 4)
    l.save("plainhat")
    l = Layer("scarf")                                               # šatka: zakrýva vlasy, uviazaná pod bradou
    for part in ("head", "hat"):
        l.fill(part, "top", g(226), noise=6)
        for s in ("right", "left", "back"):
            l.fill(part, s, g(206 if s != "back" else 196), 0, 0, 8, 6 if s != "back" else 7, noise=6)
        for x in range(8):
            l.px(part, "front", x, 0, g(226), 5)
            l.px(part, "front", x, 1, g(210) if x in (0, 1, 6, 7) else (0, 0, 0, 0))
        for y in range(2, 7):
            l.px(part, "front", 0, y, g(206), 5)
            l.px(part, "front", 7, y, g(206), 5)
    for s in ("right", "left", "back"):                              # vzor na okraji
        for x in range(8):
            l.px("hat", s, x, 5 if s != "back" else 6, g(160), 4)
    for x in (3, 4):
        l.px("head", "front", x, 7, g(196), 4)                       # uzol
    l.save("scarf")


def evening():
    """Večerný odev ľudí kamenného paláca. Farbu látky dáva hra podľa človeka, tu je strih, lemy a ozdoby."""
    gold, night, velvet, cream = (222, 180, 76), (40, 34, 52), (104, 24, 48), (238, 228, 208)
    # Obsluha: tmavá vesta s mosadznými gombíkmi, biele rukávy, dlhá zástera alebo sukňa.
    for who in "mf":
        l = Layer("host" + who)
        l.cube("jacket", velvet, 5)
        for y in range(12):
            for x in (3, 4):
                if y < 4:
                    l.px("jacket", "front", x, y, cream, 4)
        for y in (5, 7, 9):
            l.px("jacket", "front", 4, y, gold)
        l.wrap("jacket", night, 10, 11)
        for p in ("sleeve_r", "sleeve_l"):
            l.wrap(p, cream, 0, 10)
            l.fill(p, "top", cream)
            l.wrap(p, velvet, 9, 10)
        for x in (3, 4):
            l.px("jacket", "front", x, 0, night)
        if who == "f":
            l.cube("skirt", night, 5)
            folds(l, "skirt", 0, 11, 10)
            l.wrap("skirt", gold, 10, 11, 4)
        else:
            for p in ("pants_r", "pants_l"):
                l.wrap(p, night, 0, 9)
        l.save(f"job_host_{who}")
    # Tanečníci: živôtik s výšivkou, dlhé rukávy do zvona, zvrstvená sukňa so zlatým lemom, šerpa v páse.
    for who in "mf":
        l = Layer("dancer" + who)
        l.cube("jacket", velvet, 5)
        for s in SIDES:
            w = rect("jacket", s)[2]
            for x in range(w):
                l.px("jacket", s, x, 0, gold, 6)
                l.px("jacket", s, x, 6, gold if x % 2 else (178, 138, 52), 4)
                for y in (7, 8):
                    l.px("jacket", s, x, y, (214, 142, 60), 8)
        for x, y in ((2, 2), (3, 3), (4, 3), (5, 2), (3, 4), (4, 4)):
            l.px("jacket", "front", x, y, gold, 6)
        for p in ("sleeve_r", "sleeve_l"):
            l.wrap(p, velvet, 0, 4)
            l.fill(p, "top", velvet)
            l.wrap(p, (214, 142, 60), 4, 9, 8)
            l.wrap(p, gold, 9, 10, 4)
        if who == "f":
            l.cube("skirt", velvet, 5)
            folds(l, "skirt", 0, 11, 24)
            for p in ("pants_r", "pants_l"):                         # koleno v kroku vykukne spod sukne
                l.wrap(p, night, 0, 9)
            for s in SIDES:
                w = rect("skirt", s)[2]
                for x in range(w):
                    if x % 3 != 1:
                        l.px("skirt", s, x, 4, (214, 142, 60), 6)
                    l.px("skirt", s, x, 5, gold, 5)
                    l.px("skirt", s, x, 9, (214, 142, 60), 6)
                    l.px("skirt", s, x, 10, gold, 5)
        else:
            for p in ("pants_r", "pants_l"):
                l.wrap(p, night, 0, 8)
                for y in range(8):
                    l.px(p, "right" if p.endswith("r") else "left", 1, y, gold, 5)
            for y in range(9, 12):                                   # šerpa cez bok
                l.px("jacket", "front", 6, y, (214, 142, 60), 8)
                l.px("jacket", "front", 7, y, gold, 6)
        l.save(f"job_dancer_{who}")


def main():
    for old in OUT.glob("*.png"):
        if old.name != "props.png":                                  # rekvizity kreslí tanec.py
            old.unlink()
    skin()
    face()
    hair()
    beards()
    clothes()
    jobs()
    gear()
    evening()
    print(len(list(OUT.glob("*.png"))), "vrstiev")


if __name__ == "__main__":
    main()
