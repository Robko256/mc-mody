#!/usr/bin/env python3
"""Nábytok osady (docs/civilization/30): stolička, lavica, stôl, kuchynská linka, polica, skriňa, nočný stolík, závesný rám a záves.

Štyri dreviny (smrek, dub, tmavý dub, breza), každá má svoju farbu látky; celá drevina je v jednom atlase.
Použitie: python3 tools/art/civ/bloky_nabytok.py   (deterministické, žiadne cudzie aktíva; spúšťať po ostatných bloky_*.py)
"""
import json, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
from bloky_c2 import ca, bm, ASSETS, DATA, RES, dump

NS = "realms_civilization"
# drevina: (odtiene, svetlá hrana, tmavá, najtmavšia, látka, slovensky, anglicky)
WOODS = {
    "spruce": ([(108, 80, 48), (118, 88, 54), (99, 72, 43)], (142, 109, 69), (80, 58, 35), (54, 38, 23), [(186, 126, 52), (200, 140, 62), (170, 112, 44)], "smrek", "Spruce"),
    "oak": ([(160, 128, 78), (172, 139, 87), (149, 118, 71)], (196, 163, 108), (122, 95, 56), (84, 63, 37), [(146, 44, 44), (160, 54, 50), (130, 36, 40)], "dub", "Oak"),
    "dark_oak": ([(70, 46, 24), (79, 53, 29), (61, 40, 21)], (106, 74, 43), (47, 30, 16), (30, 19, 11), [(106, 38, 46), (120, 46, 54), (90, 30, 40)], "tmavý dub", "Dark Oak"),
    "birch": ([(196, 178, 124), (207, 190, 137), (184, 165, 113)], (226, 211, 164), (154, 136, 90), (110, 94, 60), [(76, 82, 140), (88, 95, 154), (64, 70, 124)], "breza", "Birch"),
}
IRON, IRON_DARK = [(72, 76, 82), (84, 88, 94), (62, 66, 72)], (44, 47, 52)
COPPER, COPPER_HI = [(176, 104, 66), (190, 116, 74), (160, 92, 58)], (222, 154, 106)
CLAY, CREAM = [(168, 98, 66), (180, 108, 74), (154, 88, 58)], [(226, 218, 198), (234, 227, 209), (216, 207, 186)]
STONE = [(150, 147, 140), (160, 157, 150), (140, 137, 130)]
HERB = [(86, 116, 62), (102, 132, 72), (70, 98, 52)]
WAX, FLAME = [(236, 226, 196), (226, 214, 180)], [(255, 214, 110), (250, 178, 66)]
OPPS = {"north": 0, "east": 90, "south": 180, "west": 270}


class Set:
    """Kusy jednej dreviny."""
    def __init__(self, name):
        self.name = name
        self.base, self.hi, self.dark, self.deep, self.cloth_c, self.sk, self.en = WOODS[name]
        self.models = {}

    # ---- povrchy
    def wood(self, f, vertical=False):
        """Pokojná kresba dreva: súvislé vlákna v troch odtieňoch, občas tmavší letokruh."""
        n, m = (f.w, f.h) if vertical else (f.h, f.w)
        for a in range(n):
            tone, left = self.base[f.rng.randrange(3)], 0
            for b in range(m):
                if left == 0: tone, left = (self.dark if f.rng.random() < .1 else self.base[f.rng.randrange(3)]), f.rng.randint(3, 7)
                left -= 1
                f.put(*((a, b) if vertical else (b, a)), tone)

    def grain(self, face, f, c, vertical=False):
        """Letokruhy po dĺžke dielu, svetlá horná a tmavá spodná hrana."""
        self.wood(f, vertical)
        if face not in ("up", "down"):
            for x in range(f.w): f.put(x, 0, self.hi)
            if f.h > 3:
                for x in range(f.w): f.put(x, f.h - 1, self.dark)

    def h(self, face, f, c): self.grain(face, f, c)
    def v(self, face, f, c):
        self.wood(f, face not in ("up", "down"))
        if face not in ("up", "down") and f.h > 2:
            for y in range(f.h): f.put(0, y, self.hi)
            if f.w > 1:
                for y in range(f.h): f.put(f.w - 1, y, self.dark)

    def low(self, face, f, c): f.noise([self.dark, self.deep, self.dark])

    def top(self, face, f, c):
        """Doska stola: tri fošne so škárami."""
        self.wood(f)
        if face == "up":
            for y in (f.h // 3, 2 * f.h // 3):
                for x in range(f.w): f.put(x, y, self.dark)
        elif face != "down":
            for x in range(f.w): f.put(x, 0, self.hi)

    def panel(self, knob=None, n=1):
        """Dvierka s výplňou a kovaním; knob = strana kľučky."""
        def paint(face, f, c):
            self.wood(f, True)
            f.bevel(0, 0, f.w, f.h, self.hi, self.deep)
            if face == "north" and f.w > 4 and f.h > 4:
                f.sunk(1, 1, f.w - 1, f.h - 1, self.dark, self.hi)
            if face == "north" and knob:
                x = 1 if knob == "l" else f.w - 2
                f.put(x, f.h // 2, bm.BRASS_HI); f.put(x, f.h // 2 + 1, bm.BRASS[2])
        return paint

    def drawer(self, face, f, c):
        self.wood(f); f.bevel(0, 0, f.w, f.h, self.hi, self.deep)
        if face == "north":
            for x in (f.w // 2 - 1, f.w // 2): f.put(x, f.h // 2, bm.BRASS_HI)

    def cloth(self, face, f, c):
        """Látka v riasení: zvislé svetlé a tmavé pruhy, dole lem."""
        a, hi, lo = self.cloth_c
        for x in range(f.w):
            for y in range(f.h): f.put(x, y, (hi, a, lo, a)[(x + (f.rng.random() < 0.06)) % 4])

    def cushion(self, face, f, c):
        f.noise(self.cloth_c); f.bevel(0, 0, f.w, f.h, self.cloth_c[1], self.cloth_c[2])

    def hem(self, face, f, c):
        for x in range(f.w):
            for y in range(f.h): f.put(x, y, bm.BRASS[x % 2] if y == 0 else self.cloth_c[2])


def solid(*colors): return lambda face, f, c: f.noise(list(colors))


def plate(face, f, c):
    f.noise(CREAM)
    if face == "up" and f.w > 3: f.sunk(1, 1, f.w - 1, f.h - 1, (196, 186, 164), (244, 239, 226))


def rim(cols, hi):
    def paint(face, f, c):
        f.noise(cols)
        if face not in ("up", "down"):
            for x in range(f.w): f.put(x, 0, hi)
    return paint


iron, copper, clay = rim(IRON, (112, 116, 122)), rim(COPPER, COPPER_HI), rim(CLAY, (204, 134, 96))


def bread(face, f, c):
    f.noise([(202, 142, 72), (214, 156, 84), (184, 122, 58)])
    if face == "up":
        for x in range(1, f.w, 3):
            for y in range(1, f.h - 1): f.put(x, y, (236, 200, 138))


def spine(col):
    def paint(face, f, c):
        f.noise([col, tuple(min(255, v + 10) for v in col), tuple(max(0, v - 10) for v in col)])
        if face == "north" and f.h > 3:
            for x in range(f.w): f.put(x, 1, bm.BRASS_HI)
        if face == "up": f.noise(CREAM)
    return paint


BOOKS = [(122, 34, 40), (44, 62, 112), (52, 96, 68), (150, 110, 48), (84, 52, 98), (60, 60, 66)]


def candle(x, y, z, on=True, s=""):
    out = [("holder" + s, [x - 1.5, y, z - 1.5], [x + 1.5, y + .7, z + 1.5], solid(*bm.BRASS), None), ("wax" + s, [x - .8, y + .7, z - .8], [x + .8, y + 4, z + .8], solid(*WAX), None),
           ("wick" + s, [x - .2, y + 4, z - .2], [x + .2, y + 4.6, z + .2], solid((50, 42, 36)), None)]
    return out + ([("flame" + s, [x - .4, y + 4.4, z - .4], [x + .4, y + 6, z + .4], solid(*FLAME), None)] if on else [])


def chair(S):
    out = [("seat", [2, 7.6, 1.6], [14, 9, 13.4], S.top, None), ("cushion", [2.8, 9, 2.2], [13.2, 9.9, 12], S.cushion, None)]
    for i, x in enumerate((2.2, 11.8)):
        out += [(f"leg_{i}", [x, 0, 1.8], [x + 2, 7.6, 3.8], S.v, None), (f"post_{i}", [x, 0, 12], [x + 2, 20, 14], S.v, None), (f"knob_{i}", [x + .3, 20, 12.3], [x + 1.7, 21.4, 13.7], S.low, None),
                (f"side_{i}", [x + .5, 2.6, 3.8], [x + 1.5, 4, 12], S.low, None), (f"apron_{i}", [x + .4, 6.2, 3.8], [x + 1.6, 7.6, 12], S.h, None)]
    out += [("apron_f", [4.2, 6.2, 2.2], [11.8, 7.6, 3.4], S.h, None), ("cross", [3.6, 2.8, 7], [12.4, 3.8, 8.2], S.low, None),
            ("rail_t", [4.2, 16.6, 12.2], [11.8, 19.4, 13.8], S.h, None), ("rail_c", [5.6, 19.4, 12.4], [10.4, 20.4, 13.6], S.h, None), ("rail_b", [4.2, 11.6, 12.4], [11.8, 13, 13.6], S.h, None)]
    return out + [(f"spindle_{i}", [x, 13, 12.6], [x + 1.2, 16.6, 13.4], S.v, None) for i, x in enumerate((5.2, 7.4, 9.6))]


def bench(S):
    out = [("seat_a", [0, 7.6, 3], [16, 9, 7.8], S.top, None), ("seat_b", [0, 7.6, 8.2], [16, 9, 13], S.top, None), ("beam", [0, 3.6, 7.2], [16, 5.2, 8.8], S.h, None)]
    for i, x in enumerate((2, 12)):
        out += [(f"foot_{i}", [x - .4, 0, 3], [x + 2.4, 1.4, 13], S.low, None), (f"trestle_{i}", [x, 1.4, 5], [x + 2, 6.4, 11], S.v, None), (f"cap_{i}", [x - .3, 6.4, 3.4], [x + 2.3, 7.6, 12.6], S.h, None),
                (f"wedge_{i}", [x - .8 if i == 0 else x + 2, 3.9, 7.5], [x if i == 0 else x + 2.8, 4.9, 8.5], S.low, None)]
    return out


def table_top(S): return [("top", [0, 13.4, 0], [16, 15, 16], S.top, None), ("batten", [2, 12.6, 6.6], [14, 13.4, 9.4], S.low, None)]
def table_leg(S): return [("leg", [1, 1, 1], [3.6, 13.4, 3.6], S.v, None), ("foot", [.7, 0, .7], [3.9, 1, 3.9], S.low, None), ("block", [.8, 10.6, .8], [3.8, 13.4, 3.8], S.h, None)]
def table_apron(S): return [("apron", [0, 11.2, 1.4], [16, 13.4, 2.6], S.h, None)]


def set_candle(S): return candle(8, 15.5, 8) + [("runner", [0, 15, 5], [16, 15.3, 11], S.cushion, None), ("bowl", [2, 15.3, 6.4], [5.4, 16.8, 9.8], clay, None), ("apple", [2.8, 16.4, 7.2], [4.6, 18, 9], solid((176, 48, 40), (196, 62, 48)), None)]
def set_meal(S):
    return [("plate_a", [1.4, 15, 1.4], [6, 15.5, 6], plate, None), ("plate_b", [10, 15, 10], [14.6, 15.5, 14.6], plate, None), ("loaf", [6.4, 15.6, 6.4], [10.6, 17.6, 9.4], bread, None), ("board", [5.6, 15, 5.8], [11.4, 15.6, 10.2], S.low, None),
            ("mug_a", [7.2, 15, 1.8], [9.2, 17.4, 3.8], S.v, None), ("mug_b", [6.6, 15, 12.2], [8.6, 17.4, 14.2], S.v, None), ("band_a", [7, 16, 1.6], [9.4, 16.5, 4], iron, None), ("band_b", [6.4, 16, 12], [8.8, 16.5, 14.4], iron, None),
            ("stew", [2.4, 15.5, 2.4], [5, 16, 5], solid((158, 92, 44), (176, 108, 52)), None), ("cheese", [11, 15.5, 11.2], [13.4, 16.6, 13.6], solid((232, 190, 88), (240, 202, 108)), None)]
def set_study(S):
    return [("book", [2, 15, 3], [8.4, 15.6, 12], spine(BOOKS[1]), None), ("page_l", [2.4, 15.6, 3.4], [5.1, 16.1, 11.6], solid(*CREAM), None), ("page_r", [5.3, 15.6, 3.4], [8, 16.1, 11.6], solid(*CREAM), None),
            ("ink", [11, 15, 3], [13, 16.8, 5], solid((36, 40, 58), (46, 50, 70)), None), ("quill", [11.8, 16.6, 3.8], [12.2, 21, 4.2], solid((240, 238, 230)), {"angle": 22.5, "axis": "z", "origin": [12, 16.8, 4]}),
            ("pile_a", [10.4, 15, 8.4], [14.4, 16.4, 13.8], spine(BOOKS[0]), None), ("pile_b", [10.8, 16.4, 8.8], [14, 17.6, 13.4], spine(BOOKS[2]), None)] + candle(9.4, 15, 14, s="_s")


def counter(S, kind):
    out = [("toe", [0, 0, 5], [16, 1.6, 16], S.low, None), ("body", [0, 1.6, 4], [16, 13, 16], S.v, None), ("top", [0, 13, 2.6], [16, 15, 16], S.top, None), ("splash", [0, 15, 15], [16, 17, 16], S.h, None)]
    if kind == 0:
        out += [(f"drawer_{i}", [1, y, 3.2], [15, y + 3.2, 4], S.drawer, None) for i, y in enumerate((2, 5.6, 9.2))]
        out += [("crock", [2, 15, 9], [5.6, 20, 12.6], clay, None), ("spoon_a", [2.8, 19, 10], [3.4, 24.4, 10.6], S.v, None), ("spoon_b", [4, 19, 11], [4.6, 23.4, 11.6], S.low, None), ("jug", [10.6, 15, 9.4], [14, 19.4, 12.8], solid(*CREAM), None), ("jug_n", [11.4, 19.4, 10.2], [13.2, 21, 12], solid(*CREAM), None)]
    else:
        out += [("door_l", [1, 2.4, 3.2], [7.6, 12.2, 4], S.panel("r"), None), ("door_r", [8.4, 2.4, 3.2], [15, 12.2, 4], S.panel("l"), None)]
    if kind == 1: out += [("pot", [4, 15, 6], [12, 20, 13], copper, None), ("lid", [3.6, 20, 5.6], [12.4, 20.8, 13.4], copper, None), ("lid_k", [7.4, 20.8, 9], [8.6, 22, 10.2], S.low, None), ("ear_l", [2.8, 17.6, 8.6], [4, 18.6, 10.4], iron, None), ("ear_r", [12, 17.6, 8.6], [13.2, 18.6, 10.4], iron, None)]
    if kind == 2:
        water = solid((74, 122, 168), (84, 134, 180), (66, 112, 158))
        out += [("basin_f", [2, 15, 4], [14, 16.6, 5.4], solid(*STONE), None), ("basin_b", [2, 15, 12.6], [14, 16.6, 14], solid(*STONE), None), ("basin_l", [2, 15, 5.4], [3.4, 16.6, 12.6], solid(*STONE), None), ("basin_r", [12.6, 15, 5.4], [14, 16.6, 12.6], solid(*STONE), None),
                ("water", [3.4, 15, 5.4], [12.6, 15.9, 12.6], water, None), ("pump", [7.2, 16.6, 13], [8.8, 24, 14.6], iron, None), ("spout", [7.4, 21, 9.6], [8.6, 22.2, 13], iron, None), ("lever", [8.8, 22.6, 13.4], [12, 23.4, 14.2], iron, None)]
    if kind == 3:
        out += [("board", [3, 15, 5], [13, 15.8, 12], S.low, None), ("loaf", [3.8, 15.8, 6.4], [8.6, 18.2, 10], bread, None), ("slice", [9, 15.8, 6.6], [9.7, 18, 9.8], solid((236, 206, 150), (226, 194, 136)), {"angle": 22.5, "axis": "z", "origin": [9.4, 15.8, 8]}),
                ("knife", [10.6, 15.8, 6], [11.2, 16.1, 9.4], solid((190, 194, 200)), None), ("knife_h", [10.5, 15.8, 9.4], [11.3, 16.3, 11.4], S.low, None)]
    return out


def wall_shelf(S, kind):
    out = [("rail", [0, 11, 15], [16, 12.6, 16], S.h, None), ("board", [0, 4, 9.6], [16, 5.2, 16], S.top, None)]
    for i, x in enumerate((1.4, 13)): out += [(f"brk_{i}", [x, 1, 14.4], [x + 1.6, 11, 16], S.v, None), (f"brk_a{i}", [x + .2, 2.4, 11], [x + 1.4, 4, 14.4], S.low, None)]
    if kind == 0:
        for i, x in enumerate((1.2, 6, 10.8)): out.append((f"dish_{i}", [x, 5.2, 13.4], [x + 4, 9.2, 14.2], lambda face, f, c: (f.noise(CREAM), face == "north" and f.sunk(1, 1, f.w - 1, f.h - 1, (110, 134, 172), (244, 239, 226))), {"angle": -22.5, "axis": "x", "origin": [8, 5.2, 14]}))
        out += [(f"mug_{i}", [x, 5.2, 10.2], [x + 1.8, 7.2, 12], clay, None) for i, x in enumerate((3, 12))] + [("lip", [0, 5.2, 9.6], [16, 5.8, 10], S.low, None)]
        out += [(f"hook_{i}", [x, 9.6, 14.4], [x + .6, 11, 15], iron, None) for i, x in enumerate((4, 8, 11.6))]
    if kind == 1:
        for i, (x, h, col) in enumerate(((1, 4.4, (178, 118, 48)), (4.2, 3.4, (96, 150, 106)), (7, 5, (146, 52, 48)), (10.2, 3.8, (90, 128, 176)), (13, 4.4, (204, 146, 68)))):
            out += [(f"jar_{i}", [x, 5.2, 11.4], [x + 2.2, 5.2 + h, 13.6], rim([col, tuple(min(255, v + 14) for v in col)], (220, 224, 222)), None), (f"cork_{i}", [x + .4, 5.2 + h, 11.8], [x + 1.8, 6 + h, 13.2], solid((178, 142, 92), (164, 128, 80)), None)]
    if kind == 2:
        x = 1
        for i, (w, h) in enumerate(((1.6, 5), (2, 4.2), (1.4, 5.4), (1.8, 4.6), (2.2, 5))): out.append((f"book_{i}", [x, 5.2, 10.6], [x + w, 5.2 + h, 14.6], spine(BOOKS[i]), None)); x += w + .1
        out += [("lean", [10.6, 5.2, 10.8], [12, 9.8, 14.6], spine(BOOKS[5]), {"angle": 22.5, "axis": "z", "origin": [11.6, 5.2, 12]}), ("vase", [13, 5.2, 11.4], [15, 8, 13.4], solid(*CREAM), None), ("sprig", [13.6, 8, 12], [14.4, 11, 12.8], solid(*HERB), None)]
    if kind == 3:
        out += [("hammer_h", [2.6, 5.8, 13.8], [3.4, 11, 14.6], S.low, None), ("hammer", [1.4, 9.6, 13.4], [4.6, 11, 15], iron, None), ("saw", [6, 6, 14.2], [10, 9, 14.6], solid((176, 180, 186), (160, 164, 170)), None), ("saw_h", [6.4, 9, 13.8], [9.6, 11, 14.8], S.low, None),
                ("rope", [11.6, 6, 13.2], [15, 10.4, 14.8], lambda face, f, c: [f.put(x, y, ((186, 150, 96), (160, 126, 78))[(x + y) % 2]) for x in range(f.w) for y in range(f.h)], None), ("box", [2, 5.2, 10.4], [6, 7.4, 13], S.drawer, None), ("tin", [9, 5.2, 10.6], [11, 7.6, 12.6], iron, None)]
    return out


def wardrobe(S, upper):
    if not upper:
        return [("foot_l", [.6, 0, 3.6], [3, 1.6, 15.4], S.low, None), ("foot_r", [13, 0, 3.6], [15.4, 1.6, 15.4], S.low, None), ("plinth", [0, 1.6, 3], [16, 3, 16], S.h, None), ("body", [.6, 3, 4], [15.4, 16, 16], S.v, None),
                ("drawer", [1.4, 3.6, 3.2], [14.6, 7.4, 4], S.drawer, None), ("mid", [.4, 7.6, 3], [15.6, 8.6, 4], S.h, None), ("door_l", [1.2, 8.8, 3.2], [7.8, 16, 4], S.panel(), None), ("door_r", [8.2, 8.8, 3.2], [14.8, 16, 4], S.panel(), None)]
    return [("body", [.6, 0, 4], [15.4, 11.6, 16], S.v, None), ("door_l", [1.2, 0, 3.2], [7.8, 11, 4], S.panel("r"), None), ("door_r", [8.2, 0, 3.2], [14.8, 11, 4], S.panel("l"), None),
            ("cornice", [0, 11.6, 3], [16, 13, 16], S.h, None), ("cornice_b", [-.4, 13, 2.4], [16.4, 14, 16], S.top, None), ("crest", [4, 14, 3.2], [12, 15.2, 4.4], S.low, None), ("crest_b", [6, 15.2, 3.4], [10, 16, 4.2], S.low, None),
            ("chest", [1.6, 14, 6], [7, 16.6, 14], S.cushion, None)]


def nightstand(S, lit):
    return [("leg_a", [2, 0, 5], [3.6, 3, 6.6], S.low, None), ("leg_b", [12.4, 0, 5], [14, 3, 6.6], S.low, None), ("leg_c", [2, 0, 13.4], [3.6, 3, 15], S.low, None), ("leg_d", [12.4, 0, 13.4], [14, 3, 15], S.low, None),
            ("body", [2, 3, 5], [14, 9.6, 15.6], S.v, None), ("door", [3, 3.6, 4.4], [13, 6.4, 5], S.panel("r"), None), ("drawer", [3, 6.8, 4.4], [13, 9.2, 5], S.drawer, None), ("top", [1.2, 9.6, 4], [14.8, 11, 16], S.top, None),
            ("book", [3, 11, 7], [7.4, 12, 12.6], spine(BOOKS[0]), {"angle": 22.5, "axis": "y", "origin": [5, 11, 10]}), ("cup", [4, 11, 13], [5.6, 12.6, 14.6], clay, None)] + candle(11.4, 11, 9.4, lit)


def hanger(S, kind):
    out = [("bar_a", [0, 12, 3.4], [16, 13.2, 4.6], S.h, None), ("bar_b", [0, 12, 11.4], [16, 13.2, 12.6], S.h, None), ("cross_l", [2, 13.2, 2], [3.4, 14.4, 14], S.low, None), ("cross_r", [12.6, 13.2, 2], [14, 14.4, 14], S.low, None)]
    out += [(f"chain_{i}", [x, 14.4, z], [x + .6, 16, z + .6], iron, None) for i, (x, z) in enumerate(((2.4, 3.6), (13, 3.6), (2.4, 11.8), (13, 11.8)))]
    if kind == 0:
        for i, (x, z, h, col) in enumerate(((1, 2.8, 6, HERB), (5.4, 3, 7.4, [(148, 108, 160), (166, 124, 178), (96, 120, 70)]), (10, 2.8, 5.6, HERB), (3, 11, 7, [(196, 164, 74), (210, 180, 92), (120, 118, 60)]), (8, 10.8, 6, HERB), (12.6, 11, 7.6, [(148, 108, 160), (166, 124, 178), (96, 120, 70)]))):
            out += [(f"tie_{i}", [x + .7, 11, z + .7], [x + 1.7, 12, z + 1.7], solid((186, 150, 96)), None), (f"herb_{i}", [x, 11 - h + 3, z], [x + 2.4, 11, z + 2.4], solid(*col), None), (f"tip_{i}", [x - .3, 11 - h, z - .3], [x + 2.7, 14 - h, z + 2.7], solid(*col), None)]
    if kind == 1:
        meat = solid((150, 66, 50), (166, 78, 58), (136, 56, 44))
        for i, (x, z) in enumerate(((2, 2.6), (10.6, 10.6))): out += [(f"cord_{i}", [x + 1.2, 10, z + 1.2], [x + 1.6, 12, z + 1.6], solid((186, 150, 96)), None), (f"bone_{i}", [x + .9, 9, z + .9], [x + 1.9, 10.4, z + 1.9], solid(*CREAM), None), (f"ham_{i}", [x, 4, z], [x + 3, 9, z + 3], meat, None), (f"ham_b{i}", [x - .4, 4.6, z - .4], [x + 3.4, 7.6, z + 3.4], solid((190, 134, 100), (202, 148, 112)), None)]
        for i, (x, z) in enumerate(((7, 3.2), (9.4, 3.2), (12.4, 3.2), (3, 11.2), (6, 11.2))): out += [(f"saus_{i}{k}", [x, 9 - 2.7 * k, z], [x + 1.4, 11.4 - 2.7 * k, z + 1.4], meat, None) for k in range(2 + i % 2)]
    if kind == 2:
        for i, (x, z, w, d) in enumerate(((1.4, 2.6, 4.4, copper), (9, 2.4, 5, iron), (4.6, 10.4, 5, copper), (11.4, 10.8, 3.6, iron))): out += [(f"hook_{i}", [x + w / 2 - .3, 10.6, z + 1], [x + w / 2 + .3, 12, z + 1.6], iron, None), (f"handle_{i}", [x + w / 2 - .5, 7, z + 1], [x + w / 2 + .5, 10.8, z + 1.7], S.low, None), (f"pan_{i}", [x, 7 - w, z + .4], [x + w, 7, z + 2], d, None)]
    return out


def curtain(S, part):
    if part == "rod": return [("rod", [0, 13.6, 12.8], [16, 14.6, 13.8], solid(*bm.BRASS), None), ("valance", [0, 11.4, 12.4], [16, 14, 12.8], S.cloth, None), ("trim", [0, 10.8, 12.3], [16, 11.4, 12.9], S.hem, None)]
    if part == "rod_end": return [("finial", [14.6, 13.2, 12.4], [16, 15, 14.2], solid(*bm.BRASS), None)]
    if part == "side": return [("fold_a", [11.4, 0, 13], [13.8, 16, 14.2], S.cloth, None), ("fold_b", [13.4, 0, 13.6], [16, 16, 15], S.cloth, None)]
    if part == "tie": return [("tie", [11, 8, 12.6], [16, 9.4, 15.2], S.hem, None)]
    if part == "hem": return [("hem", [11.2, 0, 12.8], [16, 1.2, 15.2], S.hem, None)]
    if part == "shut": return [(f"fold_{i}", [i * 4, 0, 13 + i % 2 * .5], [i * 4 + 4, 16, 14.2 + i % 2 * .5], S.cloth, None) for i in range(4)]


def mirror(cubes): return [(n, [16 - t[0], fr[1], fr[2]], [16 - fr[0], t[1], t[2]], p, r) for n, fr, t, p, r in cubes]


def pieces(S):
    m = {"chair": chair(S), "bench": bench(S), "table_top": table_top(S), "table_leg": table_leg(S), "table_apron": table_apron(S), "table_set1": set_candle(S), "table_set2": set_meal(S), "table_set3": set_study(S),
         "wardrobe_lower": wardrobe(S, False), "wardrobe_upper": wardrobe(S, True), "nightstand": nightstand(S, False), "nightstand_lit": nightstand(S, True)}
    legs = [(f"{n}_{i}", [fr[0] if not sx else 16 - t[0], fr[1], fr[2] if not sz else 16 - t[2]], [t[0] if not sx else 16 - fr[0], t[1], t[2] if not sz else 16 - fr[2]], p, r) for i, (sx, sz) in enumerate(((0, 0), (1, 0), (0, 1), (1, 1))) for n, fr, t, p, r in table_leg(S)]
    m["table_item"] = table_top(S) + legs + table_apron(S) + [("apron_b", [0, 11.2, 13.4], [16, 13.4, 14.6], S.h, None)]
    m |= {f"counter_{k}": counter(S, k) for k in range(4)} | {f"wall_shelf_{k}": wall_shelf(S, k) for k in range(4)} | {f"hanger_{k}": hanger(S, k) for k in range(3)}
    m |= {"curtain_rod": curtain(S, "rod"), "curtain_shut": curtain(S, "shut")}
    for p in ("rod_end", "side", "tie", "hem"): m[f"curtain_{p}_l"] = curtain(S, p); m[f"curtain_{p}_r"] = mirror(curtain(S, p))
    m["curtain_item"] = m["curtain_rod"] + m["curtain_side_l"] + [(n + "r", *q) for n, *q in m["curtain_side_r"]]
    return m


NAMES = {"chair": ("Stolička", "Chair"), "bench": ("Lavica", "Bench"), "table": ("Stôl", "Table"), "counter": ("Kuchynská linka", "Kitchen Counter"), "wall_shelf": ("Nástenná polica", "Wall Shelf"),
         "wardrobe": ("Skriňa", "Wardrobe"), "nightstand": ("Nočný stolík", "Nightstand"), "hanger": ("Závesný rám", "Hanging Rack"), "curtain": ("Záves", "Curtain")}
ITEM = {"table": "table_item", "counter": "counter_0", "wall_shelf": "wall_shelf_0", "wardrobe": "wardrobe_lower", "hanger": "hanger_2", "curtain": "curtain_item"}
RECIPE = {"chair": (["P  ", "PWP", "S S"], 2), "bench": (["PPP", "S S"], 2), "table": (["PPP", "S S", "S S"], 2), "counter": (["PPP", "PCP", "PPP"], 2), "wall_shelf": (["PPP", "S S"], 2),
          "wardrobe": (["PPP", "PCP", "PPP"][:2] + ["PPP"], 1), "nightstand": (["PTP", "P P"], 1), "hanger": (["SIS", "SSS"], 2), "curtain": (["SSS", "WWW", "WWW"], 4)}


def states(w):
    m = lambda n, y=0: dict(model=f"{NS}:block/furniture/{w}_{n}", **({"y": y} if y else {}))
    f = lambda fn: {"variants": {k: v for d, r in OPPS.items() for k, v in fn(d, r)}}
    out = {"chair": f(lambda d, r: [(f"facing={d}", m("chair", r))]), "bench": f(lambda d, r: [(f"facing={d}", m("bench", r))]),
           "counter": f(lambda d, r: [(f"facing={d},kind={k}", m(f"counter_{k}", r)) for k in range(4)]), "wall_shelf": f(lambda d, r: [(f"facing={d},kind={k}", m(f"wall_shelf_{k}", r)) for k in range(4)]),
           "hanger": f(lambda d, r: [(f"facing={d},kind={k}", m(f"hanger_{k % 3}", r)) for k in range(4)]),
           "wardrobe": f(lambda d, r: [(f"facing={d},half={h}", m(f"wardrobe_{h}", r)) for h in ("lower", "upper")]),
           "nightstand": f(lambda d, r: [(f"facing={d},lit={str(l).lower()}", m("nightstand_lit" if l else "nightstand", r)) for l in (False, True)])}
    side = list(OPPS)
    parts = [{"apply": m("table_top")}] + [{"when": {"set": str(k)}, "apply": m(f"table_set{k}")} for k in (1, 2, 3)]
    for i, d in enumerate(side):
        parts.append({"when": {d: "false"}, "apply": m("table_apron", OPPS[d])})
        parts.append({"when": {d: "false", side[i - 1]: "false"}, "apply": m("table_leg", OPPS[d])})     # noha v severozápadnom rohu, otáča sa
    out["table"] = {"multipart": parts}
    parts = []
    for d, r in OPPS.items():
        add = lambda model, **when: parts.append({"when": {"facing": d, **{k: str(v).lower() for k, v in when.items()}}, "apply": m(model, r)})
        add("curtain_rod", top=True); add("curtain_shut", open=False)
        for s, q in (("l", "left"), ("r", "right")):
            add(f"curtain_rod_end_{s}", top=True, **{q: False}); add(f"curtain_side_{s}", open=True, **{q: False})
            add(f"curtain_tie_{s}", open=True, low=True, **{q: False}); add(f"curtain_hem_{s}", open=True, low=True, **{q: False})
    out["curtain"] = {"multipart": parts}
    return out


def main():
    lang = {"sk_sk": {}, "en_us": {}}
    ids = []
    for i, w in enumerate(WOODS):
        S = Set(w); models = pieces(S)
        cubes = [(f"{n}/{c[0]}", *c[1:]) for n, cs in models.items() for c in cs]
        atlas, uvs = bm.bake(cubes, 256, 6100 + i)
        used = max(v[3] for v in uvs.values())
        (ASSETS / "textures/block/furniture").mkdir(parents=True, exist_ok=True)
        atlas.save(ASSETS / f"textures/block/furniture/{w}.png")
        ca.particle(atlas, uvs, "counter_0/body", "north").save(ASSETS / f"textures/block/furniture/{w}_particle.png")
        print(w, "atlas", used, "kociek", {n: len(c) for n, c in models.items()} if not i else "")
        for n, cs in models.items():
            j = ca.java_model([(f"{n}/{c[0]}", *c[1:]) for c in cs], uvs, 256, f"furniture/{w}")
            if n.startswith(("wall_shelf", "curtain", "hanger")): j["ambientocclusion"] = False
            dump(ASSETS / f"models/block/furniture/{w}_{n}.json", j)
        for n, st in states(w).items():
            bid = f"{w}_{n}"; ids.append(bid)
            dump(ASSETS / f"blockstates/{bid}.json", st)
            dump(ASSETS / f"items/{bid}.json", {"model": {"type": "minecraft:model", "model": f"{NS}:block/furniture/{w}_{ITEM.get(n, n)}"}})
            entry = {"type": "minecraft:item", "name": f"{NS}:{bid}"}
            if n == "wardrobe": entry["conditions"] = [{"condition": "minecraft:block_state_property", "block": f"{NS}:{bid}", "properties": {"half": "lower"}}]
            dump(DATA / f"loot_table/blocks/{bid}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [entry], "rolls": 1.0}], "random_sequence": f"{NS}:blocks/{bid}"})
            pat, count = RECIPE[n]
            key = {"P": f"minecraft:{w}_planks", "S": "minecraft:stick", "W": "#minecraft:wool", "C": "minecraft:chest", "T": "minecraft:candle", "I": "minecraft:iron_ingot"}
            c2.recipe(bid, pat, {k: v for k, v in key.items() if any(k in row for row in pat)}, f"minecraft:{w}_planks")
            p = DATA / f"recipe/{bid}.json"; r = json.loads(p.read_text()); r["result"]["count"] = count; r["group"] = f"{NS}_{n}"
            if n in ("hanger", "curtain"): r["pattern"][0] = r["pattern"][0].replace("S", "P"); r["key"]["P"] = f"minecraft:{w}_planks"
            if not any("S" in row for row in r["pattern"]): r["key"].pop("S", None)
            dump(p, r)
            lang["sk_sk"][f"block.{NS}.{bid}"] = f"{NAMES[n][0]}, {S.sk}"; lang["en_us"][f"block.{NS}.{bid}"] = f"{S.en} {NAMES[n][1]}"
    p = RES / "data/minecraft/tags/block/mineable/axe.json"; v = json.loads(p.read_text())["values"]
    dump(p, {"values": v + [f"{NS}:{b}" for b in ids if f"{NS}:{b}" not in v]})
    for code, entries in lang.items():
        p = ASSETS / f"lang/{code}.json"; cur = json.loads(p.read_text()); cur.update(entries); dump(p, cur)
    print(len(ids), "blokov")


if __name__ == "__main__": main()
