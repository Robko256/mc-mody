"""Modely blokov Mestskej banky (míľnik 2, verzia 2): prepážka, dvojblokový bankomat, platobný terminál.

Každá stena každej kocky má vlastnú ručne „namaľovanú“ plochu v atlase 1:1 (1 texel = 1 pixel, 16 texelov na blok),
takže nič sa neopakuje ako tapeta: panely s fazetou, mosadzné kovanie, kameň s maltou, pergamenový displej.
Svetlo zhora-zľava (svetlé horné/ľavé hrany, tmavé dolné/pravé). Deterministické (pevný seed).
"""
import random

from PIL import Image

# ------------------------------------------------------------------ paleta
WALNUT = [(66, 43, 27), (74, 49, 31), (82, 55, 35)]
WALNUT_LIGHT = (104, 71, 45)
WALNUT_HI = (124, 87, 56)
WALNUT_DARK = (46, 30, 19)
WALNUT_DEEP = (34, 22, 14)
GREEN = [(40, 78, 52), (46, 88, 58), (52, 98, 64)]
GREEN_HI = (86, 136, 92)
GREEN_DARK = (26, 54, 36)
BRASS = [(150, 108, 42), (182, 138, 56), (208, 164, 72)]
BRASS_HI = (240, 208, 122)
BRASS_DARK = (108, 76, 30)
IRON = [(70, 72, 78), (82, 85, 92), (94, 97, 105)]
IRON_HI = (138, 142, 152)
IRON_DARK = (42, 43, 48)
STONE = [(126, 124, 118), (136, 134, 127), (146, 143, 135)]
STONE_HI = (170, 167, 158)
STONE_DARK = (92, 90, 86)
MORTAR = (106, 102, 94)
PARCH = [(232, 217, 176), (226, 209, 166), (238, 226, 192)]
PARCH_DARK = (190, 168, 122)
INK = (52, 40, 34)
INK_GREEN = (36, 84, 50)
COPPER = [(58, 64, 78), (66, 72, 88), (52, 57, 70)]  # bridlicová strecha
COPPER_DARK = (36, 40, 50)
COPPER_HI = (96, 104, 122)
RED_WAX = (142, 38, 42)
GOLD_COIN = [(204, 156, 52), (232, 190, 80), (176, 128, 40)]

SIZE_BY_FACE = {"north": (0, 1), "south": (0, 1), "east": (2, 1), "west": (2, 1), "up": (0, 2), "down": (0, 2)}


class Face:
    """Plocha jednej steny: w×h pixelov, kreslí sa ako ju vidí hráč (hore = hore, pri „up“ hore = sever)."""

    def __init__(self, w, h, rng):
        self.w, self.h, self.rng = w, h, rng
        self.img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.px = self.img.load()

    def put(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[x, y] = c if len(c) == 4 else (*c, 255)

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.put(x, y, c)

    def noise(self, colors, x0=0, y0=0, x1=None, y1=None):
        x1 = self.w if x1 is None else x1
        y1 = self.h if y1 is None else y1
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.put(x, y, colors[self.rng.randint(0, len(colors) - 1)])

    def bevel(self, x0, y0, x1, y1, light, dark):
        """Vystúpený okraj: svetlé hore/vľavo, tmavé dole/vpravo."""
        for x in range(x0, x1):
            self.put(x, y0, light)
            self.put(x, y1 - 1, dark)
        for y in range(y0, y1):
            self.put(x0, y, light)
            self.put(x1 - 1, y, dark)

    def sunk(self, x0, y0, x1, y1, light, dark):
        """Zapustený okraj (tieň hore/vľavo)."""
        self.bevel(x0, y0, x1, y1, dark, light)


# ------------------------------------------------------------------ materiály

def wood(f, vertical=True, base=WALNUT):
    """Orechové dosky 4 px široké: každá doska má vlastný tón, súvislé vlnité letokruhy a tmavú škáru."""
    length, across = (f.h, f.w) if vertical else (f.w, f.h)
    tones = [base[f.rng.randint(0, len(base) - 1)] for _ in range(across // 4 + 2)]
    grains = {}
    for a in range(across):
        plank = a // 4
        if a % 4 in (1, 2) and f.rng.random() < 0.6:
            grains[a] = f.rng.randint(0, 5)
    for l in range(length):
        for a in range(across):
            plank = a // 4
            c = tones[plank]
            if a % 4 == 3 and across > 4:
                c = WALNUT_DARK
            elif a in grains and (l + grains[a]) % 6 in (0, 1):
                c = WALNUT_DARK if c != WALNUT_DARK else WALNUT_DEEP
            elif a % 4 == 0 and f.rng.random() < 0.5:
                c = tuple(min(255, v + 10) for v in c)
            x, y = (a, l) if vertical else (l, a)
            f.put(x, y, c)


def emblem_small(f, x0, y0):
    """Malý znak banky 4×5: mosadzný štít so zelenou výplňou a zlatou mincou."""
    shape = ["BBBB", "BCGB", "BGGB", "BGGB", ".BB."]
    for y, row in enumerate(shape):
        for x, ch in enumerate(row):
            c = {"B": BRASS_HI if y == 0 else (BRASS[2] if x == 0 else BRASS[0]), "G": GREEN[2], "C": GOLD_COIN[1]}.get(ch)
            if c:
                f.put(x0 + x, y0 + y, c)


def raised_panel(f, x0, y0, x1, y1):
    """Rámová výplň: zapustená drážka, šikmá fazeta a vystúpené pole."""
    f.sunk(x0, y0, x1, y1, WALNUT_LIGHT, WALNUT_DEEP)
    f.bevel(x0 + 1, y0 + 1, x1 - 1, y1 - 1, WALNUT_HI, WALNUT_DARK)
    for y in range(y0 + 2, y1 - 2):
        for x in range(x0 + 2, x1 - 2):
            f.put(x, y, WALNUT[1 + (((x + y) * 3 + f.rng.randint(0, 2)) % 2)])
    for x in range(x0 + 2, x1 - 2):
        f.put(x, y0 + 2, WALNUT_LIGHT)


def brass(f, horizontal=True):
    f.noise(BRASS[1:])
    for x in range(f.w):
        f.put(x, 0, BRASS_HI)
        f.put(x, f.h - 1, BRASS_DARK if f.h > 1 else BRASS[2])
    if not horizontal:
        for y in range(f.h):
            f.put(0, y, BRASS_HI)
            f.put(f.w - 1, y, BRASS[0])


def iron(f, rivets=True):
    f.noise(IRON)
    f.bevel(0, 0, f.w, f.h, IRON_HI, IRON_DARK)
    if rivets and f.w >= 4 and f.h >= 4:
        for (x, y) in ((1, 1), (f.w - 2, 1), (1, f.h - 2), (f.w - 2, f.h - 2)):
            f.put(x, y, BRASS[2])


def stone(f, ox=0, oy=0, course=4):
    """Tesaný kameň: rady kvádrov s maltou, každý kváder má svetlú hornú a ľavú hranu."""
    for y in range(f.h):
        wy = oy + y
        row = wy // course
        for x in range(f.w):
            wx = ox + x + (row % 2) * 4
            c = STONE[f.rng.randint(0, 2)]
            if wy % course == course - 1 or wx % 8 == 7:
                c = MORTAR
            elif wy % course == 0 or wx % 8 == 0:
                c = STONE_HI if f.rng.random() < 0.7 else STONE[2]
            elif f.rng.random() < 0.06:
                c = STONE_DARK
            f.put(x, y, c)


def leather(f):
    f.noise(GREEN)
    for x in range(f.w):
        for y in range(f.h):
            if f.rng.random() < 0.05:
                f.put(x, y, GREEN_DARK)


def copper_roof(f, oy=0):
    """Šindle zo zelenej medi (patina) – rady prekrývajúcich sa šupín."""
    for y in range(f.h):
        for x in range(f.w):
            row = (oy + y) // 3
            c = COPPER[(x // 2 + row) % 3]
            if (oy + y) % 3 == 2:
                c = COPPER_DARK
            elif (oy + y) % 3 == 0 and (x + row) % 4 == 0:
                c = COPPER_HI
            f.put(x, y, c)


# ------------------------------------------------------------------ prepážka banky

def counter_cubes():
    def base(face, f, c):
        wood(f, vertical=False, base=[WALNUT_DARK, WALNUT[0], WALNUT_DARK])
        for x in range(f.w):
            f.put(x, 0, WALNUT_LIGHT)

    def body(face, f, c):
        wood(f, vertical=True)
        if face == "north":  # predok pre zákazníka: dva vyrezávané panely, v strede mosadzný znak
            raised_panel(f, 0, 1, 5, 8)
            raised_panel(f, 9, 1, 14, 8)
            f.rect(5, 1, 9, 8, WALNUT_DARK)
            emblem_small(f, 5, 2)
        elif face in ("east", "west"):
            raised_panel(f, 1, 1, f.w - 1, 8)
        elif face == "south":  # strana úradníka: tri zásuvky s mosadznými úchytkami
            for (x0, x1) in ((0, 5), (5, 9), (9, 14)):
                f.sunk(x0, 1, x1, 5, WALNUT_LIGHT, WALNUT_DEEP)
                f.put((x0 + x1) // 2, 3, BRASS_HI)
                f.put((x0 + x1) // 2 - 1, 3, BRASS[1])
            f.sunk(0, 5, 14, 9, WALNUT_LIGHT, WALNUT_DEEP)
            f.rect(6, 7, 8, 8, BRASS[0])  # kľúčová dierka
            f.put(6, 7, IRON_DARK)

    def pilaster(face, f, c):
        wood(f, vertical=True, base=[WALNUT[1], WALNUT[2], WALNUT_LIGHT])
        if face in ("north", "south", "east", "west") and f.w >= 2:
            for y in range(1, f.h - 1):
                f.put(f.w // 2, y, WALNUT_DEEP)  # kanelúra
            f.rect(0, 0, f.w, 1, BRASS[2])
            f.rect(0, f.h - 1, f.w, f.h, BRASS[0])

    def top(face, f, c):
        if face == "up":  # zelená koža s mosadznými cvočkami a zlatou razbou
            wood(f, vertical=False, base=[WALNUT[1], WALNUT[2], WALNUT_LIGHT])
            for y in range(2, f.h - 2):
                for x in range(1, f.w - 1):
                    f.put(x, y, GREEN[f.rng.randint(0, 2)])
            f.sunk(1, 2, f.w - 1, f.h - 2, GREEN_HI, GREEN_DARK)
            for x in range(3, f.w - 3):
                if x % 2:
                    f.put(x, 3, BRASS[1])
                    f.put(x, f.h - 4, BRASS[1])
            for x in range(1, f.w - 1, 3):
                f.put(x, 1, BRASS_HI)
        else:
            wood(f, vertical=False, base=[WALNUT[2], WALNUT_LIGHT, WALNUT[1]])
            for x in range(f.w):
                f.put(x, 0, WALNUT_HI)

    def post(face, f, c):
        brass(f, horizontal=False)
        for y in (1, f.h - 2):
            for x in range(f.w):
                f.put(x, y, BRASS_HI)
        f.put(0, f.h // 2, BRASS_DARK)

    def grille(face, f, c):
        # mosadzná mreža: zvislé tyče, v strede oblúkové okienko, priehľadné medzery
        for y in range(f.h):
            for x in range(f.w):
                if face in ("north", "south"):
                    bar = x % 3 == 1
                    window = 4 <= x <= 7 and y >= 1
                    rail = y in (0, f.h - 1) or (y == 2 and not window)
                    if window and y == 1 and x in (4, 7):
                        rail = True
                    if bar and window and y >= 2:
                        bar = False
                    if rail or bar:
                        f.put(x, y, BRASS_HI if y == 0 else (BRASS[2] if bar else BRASS[1]))
                else:
                    f.put(x, y, BRASS[1])

    def rail(face, f, c):
        wood(f, vertical=False, base=[WALNUT[1], WALNUT[2], WALNUT_LIGHT])
        for x in range(f.w):
            f.put(x, 0, WALNUT_HI)
            f.put(x, f.h - 1, WALNUT_DEEP)
        if face == "north":  # nápisová tabuľka s mosadzným štítkom
            f.rect(3, 0, f.w - 3, 1, BRASS[1])
            for x in range(4, f.w - 4, 2):
                f.put(x, 0, BRASS_HI)

    def ledger(face, f, c):
        if face == "up":  # otvorená kniha: dve strany s riadkami, chrbát v strede
            f.noise(PARCH)
            for y in range(f.h):
                f.put(f.w // 2, y, PARCH_DARK)
                f.put(0, y, RED_WAX)
                f.put(f.w - 1, y, RED_WAX)
            for y in range(1, f.h - 1, 1):
                for x in range(1, f.w // 2 - 0):
                    if (x + y) % 3 != 0 and y % 2 == 1:
                        f.put(x, y, INK)
                for x in range(f.w // 2 + 1, f.w - 1):
                    if y % 2 == 1 and x % 3 != 0:
                        f.put(x, y, INK_GREEN if x > f.w - 3 else INK)
        else:
            f.noise([RED_WAX, (120, 32, 38)])
            for x in range(f.w):
                f.put(x, 0, PARCH[0])

    def inkwell(face, f, c):
        if face == "up":
            f.noise([IRON_DARK])
            f.bevel(0, 0, f.w, f.h, BRASS[2], BRASS[0])
            f.put(f.w // 2, f.h // 2, (20, 20, 30))
        else:
            f.noise([(30, 34, 52), (36, 40, 62)])
            f.put(0, 0, (90, 100, 140))
            for x in range(f.w):
                f.put(x, 0, BRASS[1])

    def coins(face, f, c):
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, GOLD_COIN[(y + (1 if face == "up" else 0)) % 2] if face != "up" else GOLD_COIN[1])
        if face != "up":
            for y in range(0, f.h, 2):
                f.put(0, y, GOLD_COIN[2])
        else:
            f.put(0, 0, BRASS_HI)

    return [
        ("base", [0, 0, 0], [16, 1, 16], base, None),
        ("body", [1, 1, 1], [15, 10, 15], body, None),
        ("pilaster_l", [0, 1, 0], [2, 10, 2], pilaster, None),
        ("pilaster_r", [14, 1, 0], [16, 10, 2], pilaster, None),
        ("desk", [0, 10, 0], [16, 11, 16], top, None),
        ("post_l", [1, 11, 10], [2, 16, 11], post, None),
        ("post_r", [14, 11, 10], [15, 16, 11], post, None),
        ("grille", [2, 11, 10], [14, 15, 11], grille, None),
        ("rail", [1, 15, 9], [15, 16, 12], rail, None),
        ("ledger", [3, 11, 3], [9, 12, 7], ledger, {"angle": -22.5, "axis": "y", "origin": [6, 11, 5]}),
        ("inkwell", [11, 11, 3], [13, 13, 5], inkwell, None),
        ("coins", [10, 11, 6], [12, 13, 8], coins, None),
    ]


# ------------------------------------------------------------------ bankomat (dvojblok)

def atm_lower_cubes():
    def plinth(face, f, c):
        stone(f, oy=13)
        for x in range(f.w):
            f.put(x, 0, STONE_HI)

    def body(face, f, c):
        stone(f, ox={"north": 0, "south": 3, "east": 5, "west": 2}.get(face, 0), oy=0)
        if face == "north":  # výdajná štrbina na mince pod žľabom (pokračuje do vrchnej polovice)
            f.rect(4, 0, 10, 2, IRON_DARK)
            f.rect(4, 0, 10, 1, (24, 24, 28))

    def door(face, f, c):
        iron(f)
        if face == "north":  # trezorové dvierka: pánty, číselník (kreslený okolo gombíka), kovanie
            for y in (2, f.h - 3):
                f.rect(0, y, 3, y + 1, IRON_DARK)
                f.put(1, y, BRASS[2])
            cx, cy = f.w // 2, f.h // 2
            for (dx, dy) in ((-2, -1), (-2, 0), (2, -1), (2, 0), (-1, -2), (0, -2), (-1, 1), (0, 1)):
                f.put(cx + dx, cy + dy, BRASS[2])
            for (dx, dy) in ((-2, -2), (1, -2), (-2, 1), (1, 1)):
                f.put(cx + dx, cy + dy, BRASS[0])
            f.put(cx - 1, cy - 3, BRASS_HI)  # značka nuly
            f.rect(f.w - 3, cy - 1, f.w - 2, cy + 1, BRASS[1])  # rukoväť
            f.put(f.w - 3, cy - 1, BRASS_HI)

    def knob(face, f, c):
        f.noise([BRASS[2], BRASS[1]])
        f.put(0, 0, BRASS_HI)
        if face == "north":
            f.put(f.w - 1, f.h - 1, BRASS_DARK)

    def tray(face, f, c):
        brass(f)
        if face == "up":  # žľab s pár mincami
            f.rect(1, 1, f.w - 1, f.h - 1, BRASS_DARK)
            f.put(2, 1, GOLD_COIN[1])
            f.put(3, 1, GOLD_COIN[0])
            f.put(f.w - 3, 1, GOLD_COIN[2])

    def band(face, f, c):
        f.noise([IRON[0], IRON[1]])
        for x in range(f.w):
            f.put(x, 0, IRON_HI)
            if x % 4 == 1:
                f.put(x, f.h // 2, BRASS[2])

    return [
        ("plinth", [0, 0, 0], [16, 3, 16], plinth, None),
        ("body", [1, 3, 1], [15, 16, 15], body, None),
        ("door", [3, 4, 0], [13, 13, 1], door, None),
        ("knob", [7, 7, -1], [9, 9, 0], knob, None),
        ("tray", [4, 13, -2], [12, 14, 1], tray, None),
    ]


def atm_upper_cubes():
    def body(face, f, c):
        iron(f, rivets=False)
        if face in ("east", "west"):  # okienko do mechanizmu s ozubeným kolesom
            f.rect(3, 2, f.w - 3, f.h - 3, IRON_DARK)
            for (x, y) in ((5, 3), (6, 3), (4, 4), (7, 4), (4, 5), (7, 5), (5, 6), (6, 6), (5, 4), (6, 5)):
                f.put(x + (f.w - 12) // 2, y, BRASS[2] if (x + y) % 2 else BRASS[1])
            f.sunk(3, 2, f.w - 3, f.h - 3, IRON_HI, (20, 20, 24))
        if face == "north":  # pod konzolou: štrbina výdaja
            f.rect(3, f.h - 2, 9, f.h - 1, (24, 24, 28))

    def console(face, f, c):
        brass(f)
        if face == "up":  # klávesnica 3×5 mosadzných tlačidiel
            f.rect(0, 0, f.w, f.h, BRASS_DARK)
            for row in range(f.h):
                for col in range(f.w):
                    if col % 2 == 0 and col < f.w - 1:
                        f.put(col, row, BRASS_HI if row == 0 else BRASS[2])
            f.put(f.w - 1, 0, (60, 120, 70))  # zelené potvrdenie
            f.put(f.w - 1, f.h - 1, RED_WAX)
        if face == "north":  # štrbina na kartu
            f.rect(1, 1, f.w - 1, f.h - 1, BRASS[1])
            f.rect(3, 1, 7, 2, (24, 24, 28))
            f.put(8, 1, (60, 160, 80))

    def screen(face, f, c):
        if face == "north":  # pergamenový displej v mosadznom ráme so zostatkom
            f.rect(0, 0, f.w, f.h, BRASS[1])
            f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS_DARK)
            f.rect(1, 1, f.w - 1, f.h - 1, PARCH[0])
            for x in range(1, f.w - 1):
                if f.rng.random() < 0.25:
                    f.put(x, f.h - 2, PARCH[1])
            for x in range(2, f.w - 2):  # dva riadky textu a zelená suma
                if x % 4 != 1:
                    f.put(x, 1, INK)
            for x in range(4, f.w - 2):
                f.put(x, 3 if f.h > 4 else 2, INK_GREEN)
            f.put(2, 3 if f.h > 4 else 2, GOLD_COIN[2])
        else:
            brass(f)

    def cornice(face, f, c):
        stone(f, oy=1, course=3)
        for x in range(f.w):
            f.put(x, f.h - 1, STONE_DARK)
            f.put(x, 0, STONE_HI)

    def roof(face, f, c):
        copper_roof(f)
        if face == "up":
            f.bevel(0, 0, f.w, f.h, COPPER_HI, COPPER_DARK)

    def peak(face, f, c):
        copper_roof(f, oy=1)
        if face == "up":
            f.rect(0, 0, f.w, f.h, COPPER[1])
            f.put(f.w // 2, f.h // 2, BRASS_HI)
            f.bevel(0, 0, f.w, f.h, COPPER_HI, COPPER_DARK)

    def shield(face, f, c):
        if face == "north":
            f.rect(0, 0, f.w, f.h, (0, 0, 0, 0))
            emblem_small(f, 0, 0)
        else:
            f.noise([BRASS[0]])

    def finial(face, f, c):
        f.noise([BRASS[1], BRASS[2]])
        f.put(0, 0, BRASS_HI)
        if face != "up":
            f.put(f.w - 1, f.h - 1, BRASS_DARK)

    def gears(face, f, c):
        if face in ("east", "west"):  # vyčnievajúce mosadzné koleso
            f.noise([BRASS[1]])
            for (x, y) in ((0, 0), (f.w - 1, 0), (0, f.h - 1), (f.w - 1, f.h - 1)):
                f.put(x, y, (0, 0, 0, 0))
            f.put(1, 1, BRASS_HI)
            f.put(f.w // 2, f.h // 2, IRON_DARK)
        else:
            f.noise([BRASS[0], BRASS[1]])

    return [
        ("body", [2, 0, 2], [14, 11, 14], body, None),
        ("console", [3, 1, 0], [13, 4, 2], console, None),
        ("screen", [3, 5, 1], [13, 10, 2], screen, None),
        ("gears", [1, 4, 6], [15, 8, 10], gears, None),
        ("cornice", [0, 11, 0], [16, 13, 16], cornice, None),
        ("roof", [1, 13, 1], [15, 14, 15], roof, None),
        ("roof2", [3, 14, 3], [13, 15, 13], roof, None),
        ("peak", [5, 15, 5], [11, 16, 11], peak, None),
        ("finial", [7, 16, 7], [9, 18, 9], finial, None),
        ("shield", [6, 10, -1], [10, 15, 0], shield, None),
    ]


# ------------------------------------------------------------------ platobný terminál (pečatná doska)

def terminal_cubes():
    def base(face, f, c):
        wood(f, vertical=False, base=[WALNUT_DARK, WALNUT[0], WALNUT_DARK])
        for x in range(f.w):
            f.put(x, 0, WALNUT_LIGHT)

    def keypad(face, f, c):
        wood(f, vertical=False)
        if face == "north":
            f.rect(1, 1, f.w - 1, 2, BRASS[1])  # štrbina na kartu
            f.rect(2, 1, f.w - 2, 2, (24, 24, 28))

    def keys(face, f, c):
        f.rect(0, 0, f.w, f.h, BRASS_DARK)
        if face == "up":
            for y in range(f.h):
                for x in range(f.w):
                    if x % 2 == 0 and y % 1 == 0:
                        f.put(x, y, BRASS_HI if y == 0 else BRASS[2])
            f.put(f.w - 1, f.h - 1, (60, 140, 70))
        else:
            for x in range(f.w):
                f.put(x, 0, BRASS[2])

    def tower(face, f, c):
        wood(f, vertical=True)
        if face in ("east", "west"):
            raised_panel(f, 0, 1, f.w, f.h - 1)

    def display(face, f, c):
        if face == "north":
            f.rect(0, 0, f.w, f.h, BRASS[1])
            f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS_DARK)
            f.rect(1, 1, f.w - 1, f.h - 1, PARCH[2])
            for x in range(1, f.w - 1):
                f.put(x, 1, INK if x % 3 else PARCH[2])
            f.put(f.w - 2, 1, INK_GREEN)
        else:
            brass(f)

    def roll(face, f, c):
        if face in ("east", "west"):
            f.rect(0, 0, f.w, f.h, BRASS[1])
            f.put(f.w // 2, f.h // 2, BRASS_DARK)
            f.put(0, 0, BRASS_HI)
        else:
            f.noise(PARCH)
            for x in range(f.w):
                f.put(x, f.h - 1, PARCH_DARK)
            if face == "up":  # papier odvinutý z kotúča s riadkom potvrdenky
                for x in range(1, f.w - 1):
                    f.put(x, 1, PARCH_DARK if x % 3 else PARCH[1])

    def stamp_foot(face, f, c):
        brass(f)
        if face == "down":
            f.rect(0, 0, f.w, f.h, RED_WAX)

    def stamp_handle(face, f, c):
        wood(f, vertical=True, base=[WALNUT[2], WALNUT_LIGHT, WALNUT_HI])

    def stamp_knob(face, f, c):
        f.noise([WALNUT_LIGHT, WALNUT_HI])
        f.put(0, 0, (150, 110, 72))

    return [
        ("base", [2, 0, 3], [14, 1, 13], base, None),
        ("keypad", [3, 1, 4], [11, 4, 9], keypad, None),
        ("keys", [4, 4, 5], [10, 5, 8], keys, None),
        ("tower", [3, 1, 9], [11, 8, 12], tower, None),
        ("display", [4, 4, 8], [10, 7, 9], display, None),
        ("roll", [4, 8, 10], [10, 10, 12], roll, None),
        ("stamp_foot", [11, 1, 4], [14, 2, 7], stamp_foot, None),
        ("stamp_handle", [12, 2, 5], [13, 5, 6], stamp_handle, None),
        ("stamp_knob", [11, 5, 4], [14, 6, 7], stamp_knob, None),
    ]


# ------------------------------------------------------------------ atlas

def face_size(frm, to, face):
    a, b = SIZE_BY_FACE[face]
    return max(1, round(abs(to[a] - frm[a]))), max(1, round(abs(to[b] - frm[b])))


def bake(cubes, atlas_size, seed):
    """Namaľuje všetky steny všetkých kociek a zabalí ich do atlasu (jednoduché policové balenie)."""
    rng = random.Random(seed)
    faces = []
    for (name, frm, to, painter, rot) in cubes:
        for face in ("north", "south", "east", "west", "up", "down"):
            w, h = face_size(frm, to, face)
            f = Face(w, h, rng)
            painter(face, f, (name, frm, to))
            faces.append((name, face, f))
    order = sorted(range(len(faces)), key=lambda i: -faces[i][2].h)
    atlas = Image.new("RGBA", (atlas_size, atlas_size), (0, 0, 0, 0))
    x = y = shelf = 0
    uvs = {}
    for i in order:
        name, face, f = faces[i]
        if x + f.w > atlas_size:
            x, y, shelf = 0, y + shelf, 0
        if y + f.h > atlas_size:
            raise SystemExit(f"Atlas {atlas_size} je malý")
        atlas.paste(f.img, (x, y))
        uvs[(name, face)] = [x, y, x + f.w, y + f.h]
        x += f.w
        shelf = max(shelf, f.h)
    return atlas, uvs


def operations(cubes, uvs, texture):
    ops = []
    for (name, frm, to, painter, rot) in cubes:
        faces = {face: {"uv": uvs[(name, face)], "texture": texture} for face in ("north", "south", "east", "west", "up", "down")}
        op = {"op": "add_cube", "name": name, "from": frm, "to": to, "faces": faces}
        if rot:
            op["rotation"] = [0, rot["angle"], 0] if rot["axis"] == "y" else [rot["angle"], 0, 0]
            op["origin"] = rot["origin"]
        ops.append(op)
    return ops


def lifted(cubes, dy):
    return [(n, [f[0], f[1] + dy, f[2]], [t[0], t[1] + dy, t[2]], p, (dict(r, origin=[r["origin"][0], r["origin"][1] + dy, r["origin"][2]]) if r else None))
            for (n, f, t, p, r) in cubes]


MODELS = {
    # názov modelu: (kocky, veľkosť atlasu, textúra, seed)
    "bank_counter": (counter_cubes, 64, "bank_counter", 2101),
    "atm_lower": (atm_lower_cubes, 64, "atm_lower", 2102),
    "atm_upper": (atm_upper_cubes, 64, "atm_upper", 2103),
    "payment_terminal": (terminal_cubes, 64, "payment_terminal", 2104),
}
