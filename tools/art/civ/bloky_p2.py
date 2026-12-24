#!/usr/bin/env python3
"""Podsvetie P2: modely, textúry a recepty blokov kamenného paláca (lampáš, pódium, výčap, záves, kniha hostí, rúrka, skrinka, falošná stena, stôl v salóne, truhlica zmlúv).

Použitie: python3 tools/art/civ/bloky_p2.py   (deterministické, žiadne cudzie aktíva; spúšťať po bloky_c7.py)
"""
import json, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
import bloky_c5 as c5
import bloky_c6 as c6
from bloky_c2 import ASSETS, bm, board, dump, post, solid

BRASS, IRON = solid(*bm.BRASS), c5.iron
VELVET, DARK = [(128, 24, 36), (142, 30, 42), (112, 18, 30)], [(84, 12, 24), (94, 16, 28)]
GLOW, DIM = [(250, 74, 48), (255, 112, 72), (232, 52, 40)], [(92, 34, 32), (80, 28, 28)]
STONE = [(98, 100, 98), (108, 110, 107), (90, 92, 90)]
WINE = [(70, 16, 30), (58, 40, 22), (34, 60, 40)]


def folds(face, f, c):
    """Zamatový záves so zvislými záhybmi a mosadzným lemom dole."""
    f.noise(VELVET)
    if face in ("up", "down"): return
    for x in range(0, f.w, 3):
        for y in range(f.h): f.put(x, y, DARK[y % 2])
    for x in range(f.w): f.put(x, f.h - 1, bm.BRASS[0])


def red_lantern(lit=True):
    g = solid(*(GLOW if lit else DIM))
    return [("foot", [5, 0, 5], [11, 1.4, 11], IRON, None), ("pole", [7.2, 1.4, 7.2], [8.8, 15, 8.8], IRON, None), ("collar", [6.2, 14, 6.2], [9.8, 15.4, 9.8], BRASS, None),
            ("plate", [4, 15.4, 4], [12, 16.6, 12], IRON, None), ("glass", [4.8, 16.6, 4.8], [11.2, 26, 11.2], g, None),
            *[(f"rib_{i}", [x, 16.6, z], [x + .9, 26, z + .9], IRON, None) for i, (x, z) in enumerate(((4.4, 4.4), (10.7, 4.4), (4.4, 10.7), (10.7, 10.7)))],
            ("cap", [3.6, 26, 3.6], [12.4, 27.4, 12.4], IRON, None), ("cap_b", [5.4, 27.4, 5.4], [10.6, 29, 10.6], IRON, None), ("knob", [7.2, 29, 7.2], [8.8, 30.6, 8.8], BRASS, None)]


def stage():
    lamp = lambda face, f, c: (board(face, f, c), [f.put(x, f.h // 2, (255, 214, 130)) for x in range(2, f.w, 4)] if face not in ("up", "down") else None)
    return [("body", [0, 0, 0], [16, 7, 16], lamp, None), ("rim", [0, 7, 0], [16, 8, 16], solid((92, 46, 30), (102, 54, 36), (84, 40, 26)), None)]


def den_bar():
    bottles = [(f"b_{i}", [1.4 + i * 2.3, y, 12.6], [2.8 + i * 2.3, y + 4.4, 14], solid(WINE[i % 3]), None) for y in (18, 24) for i in range(6)]
    bottles = [(f"{n}_{i}", *q) for i, (n, *q) in enumerate(bottles)]
    return [("body", [0, 0, 1], [16, 12, 7], board, None), ("velvet", [1, 2, .6], [15, 10, 1], folds, None), ("top", [-.4, 12, 0], [16.4, 13.4, 8], solid((38, 32, 34), (46, 40, 42)), None), ("rail", [0, 10.6, -.6], [16, 11.4, .2], BRASS, None),
            ("back", [0, 0, 14], [16, 30, 15.4], board, None), ("s1", [0, 17, 11.6], [16, 18, 14], post, None), ("s2", [0, 23, 11.6], [16, 24, 14], post, None), ("crown", [-.4, 30, 11.4], [16.4, 31.4, 15.8], post, None), *bottles,
            ("tap", [11, 13.4, 3], [12.2, 18, 4.2], BRASS, None), ("tap_n", [10.9, 16, 1.6], [12.3, 17, 3], BRASS, None), ("mug", [6, 13.4, 3], [8.2, 16, 5.2], solid(*c6.CREAM), None), ("glass", [3, 13.4, 3.4], [4.4, 15.6, 4.8], solid((190, 206, 214)), None)]


def lodge_curtain(open_=False):
    rod = [("rod", [-.2, 29, 7], [16.2, 30.2, 8.2], BRASS, None)]
    if open_: return rod + [("l", [0, 0, 6], [3.4, 29, 9.2], folds, None), ("r", [12.6, 0, 6], [16, 29, 9.2], folds, None), ("tl", [-.1, 12, 5.8], [3.6, 13.4, 9.4], BRASS, None), ("tr", [12.4, 12, 5.8], [16.1, 13.4, 9.4], BRASS, None)]
    return rod + [("cloth", [0, 0, 6.8], [16, 29, 8.4], folds, None), *[(f"f_{i}", [i * 4 + .4, 0, 6.2], [i * 4 + 2.4, 29, 9], folds, None) for i in range(4)]]


def guest_book():
    return [("foot", [3, 0, 4], [13, 1.4, 13], board, None), ("col", [6, 1.4, 6.6], [10, 11, 10.6], post, None), ("desk", [1, 11, 2.6], [15, 12.4, 14], board, None), ("cloth", [2.4, 7, 2.2], [13.6, 12.6, 2.8], folds, None),
            ("cover", [2, 12.4, 4], [14, 13.1, 13], solid(*VELVET), None), ("pl", [2.5, 13.1, 4.5], [7.8, 14, 12.5], solid(*c6.PAPER), None), ("pr", [8.2, 13.1, 4.5], [13.5, 14, 12.5], solid(*c6.PAPER), None),
            ("quill", [12.4, 14, 8], [13, 18.6, 8.6], solid((236, 232, 222)), None), ("ink", [11.8, 14, 7.4], [13.6, 15.2, 9.2], IRON, None), ("bell", [2.8, 14, 9.8], [5, 15.6, 12], BRASS, None)]


def listening_tube():
    return [("plate", [4, 5, 14.4], [12, 13, 16], post, None), ("ring", [5, 6, 13.6], [11, 12, 14.4], BRASS, None), ("horn", [5.8, 6.8, 11.4], [10.2, 11.2, 13.6], BRASS, None), ("mouth", [4.8, 5.8, 10.2], [11.2, 12.2, 11.4], BRASS, None), ("dark", [5.8, 6.8, 10], [10.2, 11.2, 10.2], solid((24, 20, 18)), None),
            ("pipe", [7.2, 13, 14.6], [8.8, 32, 16], BRASS, None), ("clip", [6.6, 24, 14.2], [9.4, 25, 16], IRON, None)]


def secret_cabinet():
    drawers = [(f"d_{r}_{k}", [1.2 + k * 4.7, 3 + r * 5.2, 2.6], [5.4 + k * 4.7, 7.4 + r * 5.2, 3.2], post, None) for r in range(4) for k in range(3)]
    knobs = [(f"k_{r}_{k}", [2.8 + k * 4.7, 4.8 + r * 5.2, 2], [3.8 + k * 4.7, 5.8 + r * 5.2, 2.6], BRASS, None) for r in range(4) for k in range(3)]
    return [("body", [0, 1.6, 3.2], [16, 25, 15], board, None), ("plinth", [-.4, 0, 2.8], [16.4, 1.6, 15.4], post, None), ("top", [-.6, 25, 2.4], [16.6, 26.6, 15.6], post, None), *drawers, *knobs,
            ("lock", [6.4, 26.6, 6], [9.6, 30, 9], IRON, None), ("bow", [6.8, 30, 7.2], [9.2, 31, 7.9], BRASS, None), ("paper", [1.6, 26.6, 5], [5.6, 27.6, 11], solid(*c6.PAPER), None), ("seal", [3, 27.6, 7.4], [4.4, 28, 8.8], solid(*GLOW), None)]


def false_wall(open_=False):
    brick = c5.blocks(STONE, (62, 64, 62))
    if open_: return [("leaf", [0, 0, 0], [3, 16, 16], brick, None), ("frame", [3, 0, 15], [3.6, 16, 16], IRON, None)]
    return [("wall", [0, 0, 0], [16, 16, 16], brick, None)]


def den_table():
    seat = lambda n, x, z: (n, [x, 14.4, z], [x + 2.6, 14.9, z + 3.4], solid(*c6.PAPER), None)
    return [("foot", [4, 0, 4], [12, 1.6, 12], post, None), ("col", [6, 1.6, 6], [10, 13, 10], post, None), ("round_a", [0, 13, 3], [16, 14.4, 13], board, None), ("round_b", [3, 13.05, 0], [13, 14.35, 16], board, None), ("felt", [3, 14.4, 3], [13, 14.7, 13], solid((30, 74, 52), (36, 84, 60)), None),
            seat("pa", 1, 6), seat("pb", 12, 7), ("candle", [7.2, 14.7, 7.2], [8.8, 19, 8.8], solid((240, 232, 210)), None), ("flame", [7.6, 19, 7.6], [8.4, 20.6, 8.4], solid(*c5.FIRE), None), ("dish", [6.4, 14.7, 6.4], [9.6, 15.2, 9.6], BRASS, None),
            ("coins", [4, 14.7, 9.6], [6, 16.6, 11.6], c6.note, None), ("dagger", [9.8, 14.7, 4], [10.4, 15, 9], IRON, None)]


def bond_chest():
    return [("body", [1, 0, 3], [15, 9, 14], board, None), ("lid", [.6, 9, 2.6], [15.4, 12, 14.4], board, None), ("lid_b", [1.6, 12, 4], [14.4, 13.6, 13], board, None),
            *[(f"band_{i}", [x, 0, 2.4], [x + 1.6, 12.4, 14.6], IRON, None) for i, x in enumerate((2.4, 12))], ("lock", [6.6, 5.6, 1.8], [9.4, 9.6, 2.6], BRASS, None), ("hole", [7.6, 7, 1.6], [8.4, 8.4, 1.8], solid((20, 18, 18)), None),
            ("chain", [.4, 4, 2.2], [15.6, 5, 2.8], IRON, None), ("roll", [4, 13.6, 6], [12, 15.2, 7.6], solid(*c6.PAPER), None), ("ribbon", [7.4, 13.5, 5.9], [8.6, 15.3, 7.7], solid(*GLOW), None)]


MODELS = {"red_lantern": (red_lantern, 4801, "pole"), "red_lantern_off": (lambda: red_lantern(False), 4801, "pole"), "stage": (stage, 4802, "body"), "den_bar": (den_bar, 4803, "body"),
          "lodge_curtain": (lodge_curtain, 4804, "cloth"), "lodge_curtain_open": (lambda: lodge_curtain(True), 4804, "l"), "guest_book": (guest_book, 4805, "desk"), "listening_tube": (listening_tube, 4806, "plate"),
          "secret_cabinet": (secret_cabinet, 4807, "body"), "false_wall": (false_wall, 4808, "wall"), "false_wall_open": (lambda: false_wall(True), 4808, "leaf"), "den_table": (den_table, 4809, "round_a"), "bond_chest": (bond_chest, 4810, "body")}
SWITCH = {"red_lantern": ("red_lantern_off", "red_lantern"), "lodge_curtain": ("lodge_curtain", "lodge_curtain_open"), "false_wall": ("false_wall", "false_wall_open")}


def main():
    c6.MODELS, c6.c2 = MODELS, type("Bez", (), {"recipe": staticmethod(lambda *a: None)})
    c6.main()
    for name, (shut, opened) in SWITCH.items():
        dump(ASSETS / f"blockstates/{name}.json", {"variants": {f"facing={d},open={str(o).lower()}": dict(model=f"realms_civilization:block/{opened if o else shut}", **({"y": r} if r else {}))
             for d, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270)) for o in (False, True)}})
    tag = c2.RES / "data/minecraft/tags/block/mineable/axe.json"
    fake = [n for n in MODELS if n.endswith(("_off", "_open"))]
    dump(tag, {"values": [v for v in json.loads(tag.read_text())["values"] if v.split(":")[1] not in fake and v != "realms_civilization:false_wall"]})
    for n in fake:
        for p in (ASSETS / f"blockstates/{n}.json", ASSETS / f"items/{n}.json", c2.DATA / f"loot_table/blocks/{n}.json"): p.unlink(missing_ok=True)
    P, I, W, G = "#minecraft:planks", "minecraft:iron_ingot", "minecraft:red_wool", "minecraft:gold_nugget"
    c2.recipe("red_lantern", ["IRI", "ITI", " I "], {"I": I, "R": "minecraft:red_dye", "T": "minecraft:torch"}, I)
    c2.recipe("stage", ["PPP", "GPG"], {"P": P, "G": "minecraft:glowstone_dust"}, "minecraft:glowstone_dust")
    c2.recipe("den_bar", ["BBB", "PWP", "PPP"], {"B": "minecraft:glass_bottle", "P": P, "W": W}, "minecraft:glass_bottle")
    c2.recipe("lodge_curtain", ["GGG", "WWW", "WWW"], {"G": G, "W": W}, W)
    c2.recipe("guest_book", ["B", "W", "P"], {"B": "minecraft:book", "W": W, "P": P}, "minecraft:book")
    c2.recipe("listening_tube", ["C ", "CC", "C "], {"C": "minecraft:copper_ingot"}, "minecraft:copper_ingot")
    c2.recipe("secret_cabinet", ["PIP", "PGP", "PPP"], {"P": P, "I": I, "G": G}, I)
    c2.recipe("false_wall", ["SIS", "S S", "SIS"], {"S": "minecraft:stone_bricks", "I": I}, "minecraft:stone_bricks")
    c2.recipe("den_table", ["WWW", " P ", "PPP"], {"W": "minecraft:green_wool", "P": P}, "minecraft:green_wool")
    c2.recipe("bond_chest", ["IPI", "PBP", "PPP"], {"I": I, "P": P, "B": "minecraft:paper"}, "minecraft:paper")


if __name__ == "__main__": main()
