#!/usr/bin/env python3
"""Civilization C9: pulty inštitúcií (prístav, lodenica, kostol, fakulta, úrad).

Použitie: python3 tools/art/civ/bloky_c9.py   (deterministické, žiadne cudzie aktíva; spúšťať po bloky_c7.py)
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
import bloky_c6 as c6
from bloky_c2 import bm, post, board, solid

STEEL = [(176, 180, 188), (160, 165, 174), (190, 194, 202)]
NAVY, WATER = [(46, 74, 112), (40, 66, 102), (54, 84, 124)], [(74, 128, 158), (66, 118, 148), (84, 140, 168)]
MARBLE = [(228, 224, 214), (218, 213, 202), (236, 233, 225)]
VIOLET, GLOW = [(92, 70, 128), (82, 62, 116), (104, 80, 142)], [(150, 214, 226), (176, 232, 238), (128, 196, 214)]
ROPE, WHITE = [(188, 160, 112), (170, 142, 96)], [(240, 237, 228), (230, 226, 214)]
S = lambda c: solid(*c)


def chart(face, f, c):
    """Námorná mapa: more, pobrežie a červená trasa."""
    f.noise(WATER)
    if face != "up": return
    for x in range(f.w):
        for y in range(f.h):
            if x + y < 6 or (x - f.w + 2) ** 2 + (y - f.h + 3) ** 2 < 9: f.put(x, y, (206, 186, 132) if (x + y) % 3 else (150, 164, 96))
            if x in (0, f.w - 1) or y in (0, f.h - 1): f.put(x, y, c6.PAPER[0])
            elif x == y + 1 and x % 2: f.put(x, y, c6.RED[0])


def window(face, f, c):
    """Farebné sklo za oltárom: zlatý kruh na modrom poli."""
    f.noise(NAVY)
    if face not in ("north", "south"): return
    cx, cy = (f.w - 1) / 2, (f.h - 1) / 2
    for x in range(f.w):
        for y in range(f.h):
            r = ((x - cx) ** 2 + (y - cy) ** 2) ** .5
            if 2.2 < r < 3.6: f.put(x, y, bm.BRASS[(x + y) % 2])
            elif r <= 2.2: f.put(x, y, (226, 92, 72))
            elif abs(x - cx) < .6 or abs(y - cy) < .6: f.put(x, y, (214, 208, 190))


def harbor_desk():
    wheel = [("hub", [6.8, 17.6, 12], [9.2, 20, 12.8], S(bm.BRASS), None), ("rim_t", [4, 23.4, 12.2], [12, 24.4, 12.9], post, None), ("rim_b", [4, 13.4, 12.2], [12, 14.4, 12.9], post, None),
             ("rim_l", [2.6, 14.8, 12.2], [3.6, 23, 12.9], post, None), ("rim_r", [12.4, 14.8, 12.2], [13.4, 23, 12.9], post, None), ("sp_v", [7.6, 12, 12.3], [8.4, 26, 12.8], post, None), ("sp_h", [1.2, 18.4, 12.3], [14.8, 19.2, 12.8], post, None)]
    return [("body", [1, 0, 4], [15, 10, 13], board, None), ("top", [0, 10, 3], [16, 11.4, 14], post, None), ("map", [2, 11.4, 4], [12, 11.8, 11], chart, None), ("stand", [7, 11.4, 12.9], [9, 19, 13.8], post, None), *wheel,
            ("bell", [12.6, 11.4, 4.4], [15, 13.6, 6.8], S(bm.BRASS), None), ("bell_t", [13.4, 13.6, 5.2], [14.2, 14.6, 6], S(bm.BRASS), None), ("rope", [1.4, 0, 1.2], [6.4, 2, 4], S(ROPE), None), ("rope_b", [2, 2, 1.6], [5.8, 3.4, 4], S(ROPE), None),
            ("float", [10.6, 0, 1.4], [14, 3.4, 4], S(c6.RED), None), ("float_b", [10.5, 1.2, 1.3], [14.1, 2.2, 4], S(WHITE), None)]


def ship_table():
    ribs = [(f"rib_{i}", [x, 13.2, 5.6], [x + .6, 16.6, 10.6], S(ROPE), None) for i, x in enumerate((3.4, 5.6, 7.8, 10, 12.2))]
    return [("top", [0, 10.4, 2], [16, 12, 14], board, None), *[(f"leg_{i}", [x, 0, z], [x + 1.8, 10.4, z + 1.8], post, None) for i, (x, z) in enumerate(((.8, 2.8), (13.4, 2.8), (.8, 11.4), (13.4, 11.4)))], ("shelf", [1, 3, 3.4], [15, 4, 12.6], board, None),
            ("keel", [2, 12.6, 7.6], [14.4, 13.4, 8.6], post, None), ("hull", [3, 13.2, 6.2], [13, 15.2, 10], board, None), *ribs, ("bow", [13, 13.8, 7], [14.8, 16.8, 9.2], board, None), ("mast", [8, 15.2, 7.8], [8.6, 25, 8.4], post, None),
            ("yard", [5, 23, 7.9], [11.6, 23.5, 8.3], post, None), ("sail", [5.4, 17.4, 8], [11.2, 23, 8.2], S(WHITE), None), ("planks", [2, 4, 4.4], [13, 6, 9], board, None), ("mallet", [1, 12, 3], [4, 13.4, 4.6], post, None), ("saw", [10, 12, 3], [15, 12.5, 4.4], S(STEEL), None)]


def altar():
    candles = [q for i, x in enumerate((1.4, 13)) for q in ((f"stick_{i}", [x, 13, 9.6], [x + 1.6, 14, 11.2], S(bm.BRASS), None), (f"wax_{i}", [x + .3, 14, 9.9], [x + 1.3, 19, 10.9], S(WHITE), None), (f"flame_{i}", [x + .55, 19, 10.15], [x + 1.05, 20.4, 10.65], solid((255, 206, 96)), None))]
    return [("step", [0, 0, 2], [16, 2, 15], S(MARBLE), None), ("block", [1.6, 2, 5], [14.4, 11.4, 13], S(MARBLE), None), ("top", [.4, 11.4, 4], [15.6, 13, 14], S(MARBLE), None), ("cloth", [5, 13, 3.8], [11, 13.3, 14.1], S(c6.RED), None), ("drop", [5, 5, 3.6], [11, 13.2, 4], S(c6.RED), None),
            ("trim", [5, 4.4, 3.5], [11, 5, 4.1], S(bm.BRASS), None), ("frame_l", [2.8, 13, 13.2], [4, 28, 14.4], S(bm.BRASS), None), ("frame_r", [12, 13, 13.2], [13.2, 28, 14.4], S(bm.BRASS), None), ("glass", [4, 14, 13.5], [12, 27, 14.1], window, None),
            ("arch", [4, 27, 13.2], [12, 28.2, 14.4], S(bm.BRASS), None), ("cap", [6, 28.2, 13.3], [10, 29.6, 14.3], S(bm.BRASS), None), ("bowl", [6.8, 13.3, 6.4], [9.2, 15, 8.8], S(bm.BRASS), None), *candles]


def rune_lectern():
    return [("base", [2, 0, 3], [14, 2, 13], post, None), ("leg", [6, 2, 6], [10, 11, 10], board, None), ("slab", [1.4, 11, 3], [14.6, 12.6, 13], post, None), ("cover", [2.4, 12.6, 4], [13.6, 13.2, 11.6], S(VIOLET), None),
            ("page_l", [2.9, 13.2, 4.4], [7.7, 14, 11.2], S(c6.PAPER), None), ("page_r", [8.3, 13.2, 4.4], [13.1, 14, 11.2], S(c6.PAPER), None), ("mark", [7.7, 13.2, 3.4], [8.3, 14.2, 11.2], S(c6.RED), None), ("rune_a", [4, 14, 6], [6.4, 14.1, 9], S(VIOLET), None), ("rune_b", [9.6, 14, 6], [12, 14.1, 9], S(VIOLET), None),
            ("arm_l", [2, 12.6, 12], [3, 21, 13], S(bm.BRASS), None), ("arm_r", [13, 12.6, 12], [14, 21, 13], S(bm.BRASS), None), ("arc", [2, 21, 12], [14, 22, 13], S(bm.BRASS), None), ("orb", [6, 17, 10.4], [10, 21, 14.4], S(GLOW), None), ("ring", [5, 18.6, 9.6], [11, 19.4, 15.2], S(bm.BRASS), None)]


def office_desk():
    return [("side_l", [0, 0, 3], [5, 11, 14], board, None), ("side_r", [11, 0, 3], [16, 11, 14], board, None), ("back", [5, 3, 12], [11, 11, 13.4], board, None), ("top", [-.4, 11, 2], [16.4, 12.4, 15], post, None), *[(f"knob_{i}", [x, y, 2.6], [x + 1, y + 1, 3], S(bm.BRASS), None) for i, (x, y) in enumerate(((2, 3), (2, 7), (13, 3), (13, 7)))],
            ("felt", [4.6, 12.4, 3], [12, 12.6, 9.4], S(NAVY), None), ("paper", [5.6, 12.6, 3.8], [9.6, 12.9, 8.8], S(c6.PAPER), None), ("seal", [7, 12.9, 4.4], [8.6, 13.2, 6], S(c6.RED), None), ("stamp", [10.2, 12.6, 5], [11.6, 13.6, 6.4], S(bm.BRASS), None), ("stamp_h", [10.6, 13.6, 5.4], [11.2, 15.6, 6], post, None),
            ("rolls", [.8, 12.4, 10], [15.2, 13.4, 14.4], post, None), ("box_l", [.8, 13.4, 10], [1.8, 20, 14.4], post, None), ("box_r", [14.2, 13.4, 10], [15.2, 20, 14.4], post, None), ("box_t", [.8, 20, 10], [15.2, 21, 14.4], post, None), ("box_b", [1.8, 13.4, 13.6], [14.2, 20, 14.4], board, None),
            *[(f"file_{i}", [2 + i * 2, 13.4, 10.6], [3.7 + i * 2, 18.4 + (i * 7 % 3) * .5, 13.6], S((c6.RED, NAVY, c6.CREAM)[i % 3]), None) for i in range(6)], ("ink", [2, 12.4, 5], [3.6, 14, 6.6], S(NAVY), None)]


def main():
    c6.MODELS = {"harbor_desk": (harbor_desk, 4901, "body"), "ship_table": (ship_table, 4902, "top"), "altar": (altar, 4903, "block"), "rune_lectern": (rune_lectern, 4904, "leg"), "office_desk": (office_desk, 4905, "side_l")}
    recipe, c6.c2 = c2.recipe, type("Bez", (), {"recipe": staticmethod(lambda *a: None)})   # recepty C6 už existujú
    c6.main()
    P, B, G = "#minecraft:planks", "minecraft:book", "minecraft:gold_ingot"
    recipe("harbor_desk", ["SMS", "PPP", "P P"], {"S": "minecraft:string", "M": "minecraft:paper", "P": P}, "minecraft:string")
    recipe("ship_table", [" W ", "PPP", "S S"], {"W": "#minecraft:wool", "P": P, "S": "minecraft:stick"}, "minecraft:stick")
    recipe("altar", ["CWC", "QQQ", "QQQ"], {"C": "minecraft:candle", "W": "#minecraft:wool", "Q": "minecraft:smooth_stone"}, "minecraft:candle")
    recipe("rune_lectern", ["GBG", "PPP", " P "], {"G": G, "B": B, "P": P}, B)
    recipe("office_desk", ["MBM", "PPP", "P P"], {"M": "minecraft:paper", "B": B, "P": P}, "minecraft:paper")


if __name__ == "__main__": main()
