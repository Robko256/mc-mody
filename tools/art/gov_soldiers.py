#!/usr/bin/env python3
"""Textúry vojakov Governance: štyri druhy vojska × štyri tváre a sivá látka, ktorú hra zafarbí farbou krajiny.

Rozloženie 128 × 128 musí sedieť s client/SoldierModel.java. Spustenie: python3 tools/art/gov_soldiers.py
"""
import random
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parents[2] / "governance/src/main/resources/assets/realms_governance/textures/entity/soldier"
# meno: (u, v, šírka, výška, hĺbka)
BOX = {
    "head": (0, 0, 8, 8, 8), "helm": (32, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "arm": (40, 16, 4, 12, 4), "leg": (0, 16, 4, 12, 4),
    "brim": (0, 32, 10, 1, 10), "plume": (44, 32, 1, 5, 7), "tabard": (64, 0, 8, 12, 4), "skirt": (64, 16, 8, 6, 4), "pad": (88, 12, 5, 3, 5), "shield": (88, 0, 1, 10, 7),
    "trunk": (0, 48, 10, 10, 20), "saddlecloth": (0, 96, 11, 9, 21), "neck": (60, 48, 4, 12, 7), "muzzle": (84, 48, 6, 5, 11), "ear": (60, 68, 2, 3, 1),
    "hoof": (0, 80, 4, 11, 4), "tail": (18, 80, 3, 12, 3),
    "beam": (66, 70, 3, 3, 26), "post": (30, 80, 2, 14, 2), "bar": (66, 100, 12, 3, 3), "wheel": (66, 108, 2, 8, 8), "sling": (88, 100, 2, 2, 18), "bucket": (88, 121, 5, 2, 5),
}
SIDES = ("right", "front", "left", "back")
STEEL, STEEL_HI, STEEL_LO = (150, 155, 162), (196, 201, 206), (104, 108, 116)
MAIL, LEATHER, LEATHER_LO = (112, 116, 122), (112, 74, 45), (78, 50, 32)
LINEN, WOOL, WOOD, WOOD_LO, BRASS = (186, 168, 132), (92, 80, 64), (122, 86, 52), (88, 60, 36), (201, 160, 74)
SKIN = [(226, 178, 144), (198, 146, 108), (150, 104, 74), (104, 70, 50)]
HAIR = [(92, 58, 34), (48, 36, 30), (34, 28, 28), (24, 20, 20)]
HORSE = [(122, 78, 46), (74, 50, 36), (178, 168, 152), (44, 38, 38)]


def rect(part, side):
    u, v, w, h, d = BOX[part]
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}[side]


class Skin:
    def __init__(self, seed):
        self.im, self.rng = Image.new("RGBA", (128, 128)), random.Random(seed)

    def px(self, part, side, x, y, c, noise=0):
        u, v, w, h = rect(part, side)
        if 0 <= x < w and 0 <= y < h:
            n = self.rng.randint(-noise, noise) if noise else 0
            self.im.putpixel((u + x, v + y), tuple(max(0, min(255, k + n)) for k in c) + (255,))

    def area(self, part, side, c, x0=0, y0=0, x1=99, y1=99, noise=5):
        _, _, w, h = rect(part, side)
        for y in range(y0, min(h, y1)):
            for x in range(x0, min(w, x1)):
                self.px(part, side, x, y, c, noise)

    def wrap(self, part, c, y0=0, y1=99, noise=5):
        for s in SIDES:
            k = {"front": 0, "right": 9, "left": 9, "back": 15}[s]
            self.area(part, s, tuple(v - k for v in c), 0, y0, 99, y1, noise)

    def cube(self, part, c, noise=5):
        self.wrap(part, c, noise=noise)
        self.area(part, "top", tuple(min(255, v + 10) for v in c), noise=noise)
        self.area(part, "bottom", tuple(v - 20 for v in c), noise=noise)

    def mail(self, part, y0=0, y1=99):
        """Krúžková košeľa: striedavé svetlé a tmavé body."""
        for s in SIDES:
            _, _, w, h = rect(part, s)
            for y in range(y0, min(h, y1)):
                for x in range(w):
                    self.px(part, s, x, y, tuple(v + (12 if (x + y) % 2 else -12) for v in MAIL), 3)

    def plate(self, part, y0=0, y1=99):
        self.wrap(part, STEEL, y0, y1, 3)
        for s in SIDES:
            _, _, w, h = rect(part, s)
            for x in range(w):
                self.px(part, s, x, y0, STEEL_HI)
                self.px(part, s, x, min(h, y1) - 1, STEEL_LO)

    def save(self, name):
        OUT.mkdir(parents=True, exist_ok=True)
        self.im.save(OUT / f"{name}.png")


def face(t, n, beard):
    skin, hair = SKIN[n], HAIR[n]
    t.cube("head", skin, 3)
    t.area("head", "top", hair)
    t.area("head", "back", hair)
    for s in ("right", "left"):
        t.area("head", s, hair, 0, 0, 99, 4)
        t.area("head", s, hair, 5 if s == "left" else 0, 4, 99 if s == "left" else 3, 6)
    t.area("head", "front", hair, 0, 0, 8, 1)
    dark = tuple(v * 7 // 10 for v in skin)
    for x in (1, 5):
        t.area("head", "front", hair, x, 3, x + 2, 4, 2)
        t.px("head", "front", x + (0 if x == 1 else 1), 4, (240, 236, 226))
        t.px("head", "front", x + (1 if x == 1 else 0), 4, (52, 66, 84))
    t.area("head", "front", tuple(v - 16 for v in skin), 3, 4, 5, 6, 2)
    t.area("head", "front", dark, 3, 6, 5, 7, 0)
    if beard:
        t.area("head", "front", hair, 1, 6, 7, 8)
        t.area("head", "front", dark, 3, 6, 5, 7, 0)
        for s in ("right", "left"):
            t.area("head", s, hair, 0, 6, 99, 8)


def boots(t, c, y):
    t.wrap("leg", c, y)
    t.area("leg", "bottom", tuple(v - 24 for v in c))
    for s in SIDES:
        t.area("leg", s, tuple(v + 18 for v in c), 0, y, 99, y + 1, 2)


def hand(t, n):
    t.wrap("arm", SKIN[n], 10, 12, 3)
    t.area("arm", "bottom", SKIN[n], noise=3)


def soldier(kind, n):
    t = Skin(f"{kind}{n}")
    face(t, n, n % 2 == 1)
    if kind == "militia":
        # Prešívaný kabátec, plátená kukla a ovinuté lýtka.
        t.cube("body", LINEN); t.cube("arm", LINEN); t.cube("leg", WOOL)
        for part in ("body", "arm"):
            for s in SIDES:
                for x in range(1, rect(part, s)[2], 3):
                    t.area(part, s, tuple(v - 26 for v in LINEN), x, 0, x + 1, 99, 3)
        t.cube("helm", LEATHER)
        for s in SIDES:
            t.area("helm", s, LEATHER_LO, 0, 3, 99, 4)
        t.im.paste((0, 0, 0, 0), (40, 12, 48, 16))
        for s in ("right", "left"):
            for y in range(6, 8):
                for x in range(8):
                    u, v, _, _ = rect("helm", s); t.im.putpixel((u + x, v + y), (0, 0, 0, 0))
        boots(t, LEATHER_LO, 9)
    elif kind == "infantry":
        t.cube("body", MAIL); t.cube("arm", MAIL); t.cube("leg", WOOL)
        t.mail("body"); t.mail("arm", 0, 8); t.mail("leg", 0, 5)
        t.wrap("arm", LEATHER, 8, 10)
        # Klobúkový prilbica: zvon, lem s nitmi a krúžková kukla.
        t.cube("helm", STEEL, 3); t.plate("helm", 0, 3)
        for s in SIDES:
            _, _, w, h = rect("helm", s)
            for y in range(3, h):
                for x in range(w):
                    if s == "front" and 1 <= x <= 6:
                        u, v, _, _ = rect("helm", s); t.im.putpixel((u + x, v + y), (0, 0, 0, 0))
                    else:
                        t.px("helm", s, x, y, tuple(v + (12 if (x + y) % 2 else -12) for v in MAIL), 3)
        t.cube("brim", STEEL, 3)
        for s in ("top",):
            for x in range(0, 10, 3):
                t.px("brim", s, x, 0, STEEL_LO); t.px("brim", s, x, 9, STEEL_LO)
        boots(t, LEATHER, 7)
    elif kind == "cavalry":
        for p in ("body", "arm", "leg", "helm", "pad"):
            t.cube(p, STEEL, 3)
        t.plate("body", 0, 7); t.mail("body", 7); t.plate("arm", 0, 6); t.plate("arm", 6, 10); t.plate("leg", 0, 6); t.plate("leg", 6, 12); t.plate("pad")
        # Prilba s priezorom.
        t.plate("helm", 0, 4); t.plate("helm", 4, 8)
        t.area("helm", "front", (26, 24, 28), 1, 4, 7, 5, 0)
        for x in (2, 4, 5):
            t.px("helm", "front", x, 6, (40, 40, 46))
        t.area("helm", "top", BRASS, 3, 0, 5, 8, 4)
    else:
        # Obsluha strojov: kožená zástera a čiapka.
        t.cube("body", WOOL); t.cube("arm", LINEN); t.cube("leg", LEATHER_LO)
        for s in ("front",):
            t.area("body", s, LEATHER, 1, 2, 7, 12)
            t.area("body", s, BRASS, 1, 2, 2, 3); t.area("body", s, BRASS, 6, 2, 7, 3)
        for s in SIDES:
            t.area("body", s, LEATHER_LO, 0, 8, 99, 9)
            t.area("helm", s, WOOL, 0, 0, 99, 3)
        t.area("helm", "top", tuple(v + 8 for v in WOOL))
        boots(t, LEATHER, 8)
    hand(t, n) if kind != "cavalry" else t.wrap("arm", STEEL_LO, 10, 12)
    for part in ("pad",):
        if kind != "cavalry":
            t.cube(part, LEATHER)
    # Kôň: srsť, hriva, uzda a kopytá.
    coat = HORSE[n]; mane = tuple(v * 6 // 10 for v in coat)
    for p in ("trunk", "neck", "muzzle", "ear", "hoof"):
        t.cube(p, coat, 5)
    t.cube("tail", mane, 7)
    t.area("neck", "back", mane, noise=7); t.area("neck", "top", mane, noise=7)
    for s in ("right", "left"):
        t.area("neck", s, mane, 5 if s == "left" else 0, 0, 99 if s == "left" else 2, 99, 7)
        for y in range(1, 5):
            t.px("muzzle", s, 7 if s == "right" else 3, y, LEATHER_LO)
        t.px("muzzle", s, 8 if s == "right" else 2, 1, (18, 14, 14))
        t.area("muzzle", s, LEATHER_LO, 0, 3, 99, 4, 2)
    t.area("muzzle", "front", tuple(v * 7 // 10 for v in coat))
    t.px("muzzle", "front", 1, 2, (20, 16, 16)); t.px("muzzle", "front", 4, 2, (20, 16, 16))
    t.wrap("hoof", (46, 40, 36), 9, 11, 3)
    # Katapult.
    for p in ("beam", "post", "bar", "sling"):
        t.cube(p, WOOD, 8)
        for s in SIDES:
            _, _, w, h = rect(p, s)
            for x in range(0, w, 6 if w > 6 else 99):
                t.area(p, s, STEEL_LO, x, 0, x + 1, 99, 4)
            if h > 6:
                t.area(p, s, STEEL_LO, 0, 6, 99, 7, 4)
    t.cube("bucket", LEATHER, 6)
    t.cube("wheel", WOOD_LO, 6)
    for s in ("right", "left"):
        for y in range(8):
            for x in range(8):
                r = (x - 3.5) ** 2 + (y - 3.5) ** 2
                u, v, _, _ = rect("wheel", s)
                if r > 17: t.im.putpixel((u + x, v + y), (0, 0, 0, 0))
                elif r > 9: t.px("wheel", s, x, y, STEEL_LO, 4)
                elif r < 1.5: t.px("wheel", s, x, y, BRASS)
                elif x in (3, 4) or y in (3, 4): t.px("wheel", s, x, y, WOOD, 5)
    t.save(f"{kind}_{n}")


def cloth():
    """Sivá látka; hra ju vynásobí farbou krajiny."""
    t = Skin("cloth")
    base, fold, hem = (214, 214, 214), (184, 184, 184), (255, 255, 255)
    for p in ("tabard", "skirt", "saddlecloth", "plume"):
        t.cube(p, base, 6)
        for s in SIDES:
            _, _, w, h = rect(p, s)
            for x in range(1, w, 4):
                t.area(p, s, fold, x, 0, x + 1, 99, 5)
    for s in SIDES:
        t.area("skirt", s, hem, 0, 5, 99, 6, 0); t.area("saddlecloth", s, hem, 0, 8, 99, 9, 0)
        t.area("tabard", s, (96, 78, 62), 0, 10, 99, 11, 5)
    # Výrez pri krku a pod pažami, aby bolo vidno výstroj.
    for x in range(2, 6):
        u, v, _, _ = rect("tabard", "front"); t.im.putpixel((u + x, v), (0, 0, 0, 0))
    for s in ("right", "left"):
        u, v, w, _ = rect("tabard", s)
        for y in range(0, 5):
            for x in range(w): t.im.putpixel((u + x, v + y), (0, 0, 0, 0))
    u, v, w, h = rect("tabard", "bottom"); t.im.paste((0, 0, 0, 0), (u, v, u + w, v + h))
    u, v, w, h = rect("saddlecloth", "bottom"); t.im.paste((0, 0, 0, 0), (u, v, u + w, v + h))
    u, v, w, h = rect("skirt", "bottom"); t.im.paste((0, 0, 0, 0), (u, v, u + w, v + h))
    u, v, w, h = rect("skirt", "top"); t.im.paste((0, 0, 0, 0), (u, v, u + w, v + h))
    # Znak na hrudi, štít s lemom a pruhom.
    for x, y in ((3, 3), (4, 3), (2, 4), (3, 4), (4, 4), (5, 4), (3, 5), (4, 5), (3, 6), (4, 6)):
        t.px("tabard", "front", x, y, hem)
    t.cube("shield", (120, 120, 120), 4)
    for s in ("right", "left"):
        t.area("shield", s, base, 0, 0, 99, 99, 4)
        t.area("shield", s, hem, 3, 0, 4, 10, 0); t.area("shield", s, hem, 0, 4, 7, 5, 0)
        for i in range(10):
            t.px("shield", s, 0, i, (110, 110, 110)); t.px("shield", s, 6, i, (110, 110, 110))
        for i in range(7):
            t.px("shield", s, i, 0, (110, 110, 110))
        u, v, _, _ = rect("shield", s)
        for x, y in ((0, 8), (0, 9), (1, 9), (6, 8), (6, 9), (5, 9)): t.im.putpixel((u + x, v + y), (0, 0, 0, 0))
    t.save("cloth")


for k in ("militia", "infantry", "cavalry", "siege"):
    for i in range(4):
        soldier(k, i)
cloth()
print("17 textúr")
