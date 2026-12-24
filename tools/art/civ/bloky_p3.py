#!/usr/bin/env python3
"""Podsvetie P3: modely, textúry, recepty a výskyt blokov bylinkárne a dielne pod ňou, suroviny a balíčky vymyslených látok.

Použitie: python3 tools/art/civ/bloky_p3.py   (deterministické, žiadne cudzie aktíva; spúšťať po bloky_p2.py)
"""
import math, sys
from pathlib import Path
from PIL import Image
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
import bloky_c5 as c5
import bloky_c6 as c6
from bloky_c2 import ASSETS, DATA, bm, board, dump, post, solid

BRASS, IRON = solid(*bm.BRASS), c5.iron
COPPER, SOIL = solid((190, 104, 72), (206, 122, 86), (170, 90, 62)), solid((52, 42, 36), (62, 50, 42), (44, 36, 32))
MIST, MISTY = [(98, 134, 128), (122, 160, 150), (78, 110, 108)], (196, 222, 214)
SPARK, GLOW = [(206, 96, 40), (232, 128, 52), (176, 74, 34)], (255, 214, 110)
HONEY, GOLD = [(48, 30, 40), (62, 38, 48), (38, 24, 34)], (232, 168, 60)
HERB = [(96, 136, 74), (118, 156, 86), (78, 114, 62)]
COMB = solid((206, 164, 92), (222, 182, 108), (188, 146, 78))
GLASS = solid((184, 206, 206), (200, 220, 220))


def leaves(n, h, c, seed=0, edge=(2, 13)):
    """Trs lístia: tenké dosky v kruhu, vyššie v strede."""
    out = []
    for i in range(n):
        a = math.tau * i / n + seed; r = 1.4 + (i * 7 + seed) % 4
        x, z = 8 + math.cos(a) * r * 1.3, 8 + math.sin(a) * r
        t = h * (.55 + ((i * 5) % 4) * .15)
        x = min(max(x, edge[0]), edge[1]); z = min(max(z, 4), 12)
        out.append((f"l_{i}", [x - .9, 0, z - .5], [x + .9, t, z + .5], solid(*c), None))
    return out


def up(cubes, y, tag=""): return [(tag + n, [a[0], a[1] + y, a[2]], [b[0], b[1] + y, b[2]], f, u) for n, a, b, f, u in cubes]


def hidden_bed(age=3):
    box = [("tray", [0, 0, 1], [16, 6, 15], board, None), ("soil", [1, 5.6, 2], [15, 6.6, 14], SOIL, None), *[(f"p{i}", [x, 0, z], [x + 1.4, 20, z + 1.4], post, None) for i, (x, z) in enumerate(((0, 1), (14.6, 1), (0, 13.6), (14.6, 13.6)))],
           ("cloth", [-.3, 20, .7], [16.3, 20.8, 15.3], solid((40, 44, 50), (48, 52, 60)), None), ("cloth_f", [0, 17.6, .4], [16, 20, .8], solid((40, 44, 50), (48, 52, 60)), None)]
    grow = []
    for k, (x, z) in enumerate(((-4, -2.6), (0, 2), (4, -2.2))):
        for n, a, b, f, u in leaves(4 + age, 2 + age * 2.6, MIST, k): grow.append((f"{k}{n}", [min(14, max(1.4, a[0] * .6 + 3.2 + x)), a[1], a[2] * .6 + 3.2 + z], [min(14.8, max(2.2, b[0] * .6 + 3.2 + x)), b[1], b[2] * .6 + 3.2 + z], f, u))
    dew = [(f"d{i}", [x, 8.6 + i % 2 * 2, z], [x + .8, 9.4 + i % 2 * 2, z + .8], solid(MISTY), None) for i, (x, z) in enumerate(((3, 5), (7.4, 9), (11.6, 5.6), (5.6, 11)))] if age == 3 else []
    return box + up(grow, 6.4) + dew


def night_hive(age=3):
    rings = [(f"r{i}", [2 + (i in (0, 4)) * 1.2, 3 + i * 2.6, 2 + (i in (0, 4)) * 1.2], [14 - (i in (0, 4)) * 1.2, 5.7 + i * 2.6, 14 - (i in (0, 4)) * 1.2], COMB if i % 2 else solid((186, 142, 76), (198, 156, 88)), None) for i in range(5)]
    drops = [(f"h{i}", [4 + i * 3, 5 - i % 2, 1.6], [5.2 + i * 3, 9 + (i % 2) * 2, 2.1], solid(GOLD if i % 2 else HONEY[0]), None) for i in range(age)]
    bees = [(f"b{i}", [x, y, z], [x + 1.4, y + 1, z + 1], solid((58, 56, 84), (240, 200, 90)), None) for i, (x, y, z) in enumerate(((1, 17.6, 3), (12.6, 14, .6), (14.2, 8, 9)))]
    return [("slab", [0, 0, 0], [16, 1.6, 16], board, None), ("l1", [1, 1.6, 1], [3, 3, 3], post, None), ("l2", [13, 1.6, 13], [15, 3, 15], post, None), ("l3", [13, 1.6, 1], [15, 3, 3], post, None), ("l4", [1, 1.6, 13], [3, 3, 15], post, None),
            *rings, ("roof", [1.4, 16, 1.4], [14.6, 17.4, 14.6], solid((62, 60, 82), (72, 70, 94)), None), ("top", [4, 17.4, 4], [12, 18.6, 12], solid((62, 60, 82), (72, 70, 94)), None), ("hole", [6.4, 5.4, 1.5], [9.6, 7.8, 2.1], solid((20, 16, 18)), None), *drops, *bees]


def spark_fungus(age=3):
    out = []
    for i, (x, z, h) in enumerate(((8, 8, 8), (4, 10, 5), (11.6, 5, 5.6), (10.6, 12, 4), (4.6, 4.6, 3.6))[:2 + age]):
        k = .45 + age * .18; h *= k; r = (1.2 + h * .34)
        out += [(f"s{i}", [x - .6, 0, z - .6], [x + .6, h, z + .6], solid((222, 200, 170), (208, 184, 152)), None), (f"c{i}", [x - r, h, z - r], [x + r, h + 1.5, z + r], solid(*SPARK), None), (f"t{i}", [x - r * .6, h + 1.5, z - r * .6], [x + r * .6, h + 2.3, z + r * .6], solid(GLOW, SPARK[1]), None)]
    return out


def drying_rack():
    bars = [(f"b{i}", [1, 7 + i * 7, 7.4], [15, 7.9 + i * 7, 8.6], post, None) for i in range(3)]
    hang = [(f"h{r}_{i}", [1.8 + i * 2.6, 1.8 + r * 7, 6.8 + (i % 2) * .8], [3.6 + i * 2.6, 7 + r * 7, 8 + (i % 2) * .8], solid(*MIST), None) for r in range(3) for i in range(5)]
    slats = [(f"sl{s}_{i}", [-.2 if s == 0 else 13.2, 3 + i * 3, 1.6 - i % 2 * .3], [3 if s == 0 else 16.2, 4.8 + i * 3, 2.4], board, None) for s in range(2) for i in range(7)]
    return [("pl", [0, 0, 2], [1.4, 25, 14], post, None), ("pr", [14.6, 0, 2], [16, 25, 14], post, None), ("top", [-.4, 25, 1.4], [16.4, 26.4, 14.6], board, None), ("foot", [0, 0, 6], [16, 1.2, 10], board, None), *bars, *hang, *slats]


def spark_mill():
    teeth = [(f"t{i}", [8 + math.cos(math.tau * i / 8) * 5.4 - .7, 11.5, 8 + math.sin(math.tau * i / 8) * 5.4 - .7], [8 + math.cos(math.tau * i / 8) * 5.4 + .7, 13.6, 8 + math.sin(math.tau * i / 8) * 5.4 + .7], IRON, None) for i in range(8)]
    return [("base", [1, 0, 1], [15, 3, 15], board, None), ("body", [2.6, 3, 2.6], [13.4, 9, 13.4], solid((118, 116, 116), (130, 128, 126), (106, 104, 106)), None), ("ring", [2, 6, 2], [14, 7.2, 14], BRASS, None), ("stone", [2, 9, 2], [14, 11.6, 14], solid((146, 142, 136), (158, 154, 148)), None),
            *teeth, ("cone", [5.4, 11.6, 5.4], [10.6, 15, 10.6], solid(*SPARK), None), ("dust", [6.4, 15, 6.4], [9.6, 15.8, 9.6], solid(GLOW), None), ("arm", [13, 12.6, 7.3], [19, 13.8, 8.7], IRON, None), ("grip", [17.6, 13.8, 7.2], [19, 18, 8.8], post, None),
            ("chute", [5.6, 3.2, .6], [10.4, 5, 2.8], IRON, None), ("pile", [6, 3, -1], [10, 4, .8], solid(GLOW, SPARK[1]), None)]


def copper_kettle():
    return [("ash", [2, 0, 2], [14, 1.2, 14], solid((60, 56, 56), (74, 68, 66)), None), *[(f"f{i}", [4 + i * 2.4, 1.2, 5 + i % 2 * 3], [5.8 + i * 2.4, 4 + i % 2, 7 + i % 2 * 3], solid(*c5.FIRE), None) for i in range(4)], *[(f"leg{i}", [x, 0, z], [x + 1.2, 6, z + 1.2], IRON, None) for i, (x, z) in enumerate(((1.6, 1.6), (13.2, 1.6), (1.6, 13.2), (13.2, 13.2)))],
            ("b0", [3.4, 5, 3.4], [12.6, 6.6, 12.6], COPPER, None), ("b1", [1.6, 6.6, 1.6], [14.4, 13.4, 14.4], COPPER, None), ("rim", [1, 13.4, 1], [15, 14.6, 15], BRASS, None), ("brew", [2.4, 14.5, 2.4], [13.6, 14.9, 13.6], solid(*HONEY, GOLD), None),
            ("lip", [6.6, 11, -.6], [9.4, 13, 1.6], COPPER, None), ("ladle", [10, 14.6, 9], [11, 24, 10], post, None), ("pipe", [6.8, 14.6, 12.6], [9.2, 27, 15], COPPER, None), ("coil", [5.8, 20, 11.8], [10.2, 21.6, 15.8], BRASS, None)]


def seal_table():
    packs = [(f"k{i}", [1.4 + i % 3 * 2.6, 12.6 + i // 3 * 1.6, 9.6], [3.6 + i % 3 * 2.6, 14.1 + i // 3 * 1.6, 13], solid(*(MIST, SPARK, HONEY)[i % 3]), None) for i in range(6)]
    return [("top", [0, 11, 0], [16, 12.6, 16], board, None), *[(f"l{i}", [x, 0, z], [x + 2, 11, z + 2], post, None) for i, (x, z) in enumerate(((.6, .6), (13.4, .6), (.6, 13.4), (13.4, 13.4)))], ("shelf", [1, 4, 1], [15, 5, 15], board, None), ("box", [3, 5, 4], [9, 9, 12], board, None), *packs,
            ("paper", [2, 12.6, 2.4], [8, 12.9, 7.4], solid(*c6.PAPER), None), ("press", [10, 12.6, 8], [15, 13.6, 13], IRON, None), ("arm", [11.8, 13.6, 11.4], [13.2, 20, 12.6], IRON, None), ("head", [11, 17.4, 9], [14, 19, 12.8], BRASS, None), ("handle", [12, 20, 6], [13, 21.2, 13], post, None),
            ("wax", [10.6, 12.6, 3], [12.6, 14, 5], solid((150, 30, 36), (170, 42, 44)), None), ("candle", [13.6, 12.6, 3], [14.8, 17, 4.2], solid((240, 232, 210)), None), ("flame", [13.9, 17, 3.3], [14.5, 18.2, 3.9], solid(*c5.FIRE), None)]


def vent_shaft():
    slats = [(f"s{i}", [3, 3 + i * 3.4, 1.4], [13, 4.6 + i * 3.4, 2.6], IRON, None) for i in range(4)]
    return [("duct", [2, 0, 2.4], [14, 16, 14], COPPER, None), ("a", [1.4, 0, 1.8], [14.6, 1.6, 14.6], BRASS, None), ("b", [1.4, 14.4, 1.8], [14.6, 16, 14.6], BRASS, None), ("dark", [3, 2.4, 2.2], [13, 14, 2.5], solid((22, 22, 24)), None), *slats]


def herb_counter():
    jars = [(f"j{r}_{i}", [1.2 + i * 2.8, 17.4 + r * 6.4, 12], [3.4 + i * 2.8, 21 + r * 6.4, 14.2], GLASS if (i + r) % 3 else solid(*HERB), None) for r in range(2) for i in range(5)]
    fill = [(f"g{r}_{i}", [1.1 + i * 2.8, 17.4 + r * 6.4, 11.9], [3.5 + i * 2.8, 19 + r * 6.4, 14.3], solid(*(HERB, MIST, [(186, 150, 84)], [(176, 92, 96)])[(i + r) % 4]), None) for r in range(2) for i in range(5)]
    return [("body", [0, 0, 1], [16, 12, 9], board, None), *[(f"d{i}", [1.4 + i * 4.8, 3, .5], [5.4 + i * 4.8, 9.4, 1], post, None) for i in range(3)], *[(f"n{i}", [2.9 + i * 4.8, 5.8, 0], [3.9 + i * 4.8, 6.8, .5], BRASS, None) for i in range(3)], ("top", [-.4, 12, 0], [16.4, 13.4, 9.6], solid((150, 160, 142), (164, 174, 156)), None),
            ("back", [0, 0, 14.4], [16, 31, 16], board, None), ("s1", [0, 16.2, 11.4], [16, 17.4, 14.4], post, None), ("s2", [0, 22.6, 11.4], [16, 23.8, 14.4], post, None), ("s3", [-.4, 30, 11], [16.4, 31.4, 16], post, None), *jars, *fill,
            ("mortar", [2.4, 13.4, 3], [5.6, 16, 6.2], solid((206, 204, 196), (220, 218, 210)), None), ("pestle", [4, 15, 4.4], [5, 19, 5.4], post, None), ("scale", [10.8, 13.4, 4], [12, 19, 5.2], BRASS, None), ("beam", [8, 18.4, 4.3], [14.8, 19.2, 4.9], BRASS, None), ("pan1", [7.4, 15.6, 3.4], [9.8, 16.2, 5.8], BRASS, None), ("pan2", [13, 16.2, 3.4], [15.4, 16.8, 5.8], BRASS, None),
            *[(f"b{i}", [2 + i * 4.6, 25, 10], [4 + i * 4.6, 30, 11.4], solid(*HERB), None) for i in range(3)]]


GROW = {"hidden_bed": (hidden_bed, 4901, "tray"), "night_hive": (night_hive, 4902, "r1"), "spark_fungus": (spark_fungus, 4903, "c0")}
MODELS = {"drying_rack": (drying_rack, 4904, "top"), "spark_mill": (spark_mill, 4905, "body"), "copper_kettle": (copper_kettle, 4906, "b1"), "seal_table": (seal_table, 4907, "top"), "vent_shaft": (vent_shaft, 4908, "duct"), "herb_counter": (herb_counter, 4909, "body"),
          **{n + ("" if a == 3 else f"_{a}"): ((lambda fn=fn, a=a: fn(a)), seed, part) for n, (fn, seed, part) in GROW.items() for a in (3, 0, 1, 2)}}


# ------------------------------------------------------------------ predmety
def art(rows, pal):
    im = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".": im.putpixel((x, y), (*pal[ch], 255))
    return im


def shade(c, k): return tuple(max(0, min(255, int(v * k))) for v in c)


def leaf():
    rows = ["................", "..........aa....", "........aabba...", "......aabbbca...", ".....abbbcbba...", "....abbcbbbba...", "...abbcbbcbba...", "...abcbbcbba....", "..abbbbcbbba....", "..abbcbbbba.....", "..abcbbbaa......", "..acbbaa........", "..dcaa..........", ".dd.............", "dd..............", "................"]
    return art(rows, {"a": MIST[2], "b": MIST[1], "c": MISTY, "d": (74, 88, 70)})


def cap():
    rows = ["................", "................", ".....ggg........", "...ggaaagg......", "..gaabbbaag.....", ".gaabgbbbaag....", ".aabbbbgbbaa....", ".aabgbbbbbaa....", ".cccccccccccc...", "..cddeeeddc.....", "....deeed.......", "....deeed..g....", "....deeed.ggg...", "....deeed..g....", ".....ddd........", "................"]
    return art(rows, {"a": SPARK[0], "b": SPARK[1], "c": SPARK[2], "g": GLOW, "d": (186, 160, 126), "e": (222, 200, 170)})


def comb():
    rows = ["................", "....aa...aa.....", "...abba.abba....", "..abhhbabhhba...", "..abhhbabhhba...", "...abbabbabba...", "....aabhhbaa....", "...abbabhhbabb..", "..abkkbabbabkkb.", "..abkkba.a.abkkb", "...abba.....abb.", "....aa..k....a..", "....k...k.......", "....k...........", "................", "................"]
    return art([r[:16] for r in rows], {"a": (150, 108, 52), "b": (206, 164, 92), "h": GOLD, "k": HONEY[0]})


def packet(c, light, mark):
    """Papierový balíček so šnúrkou, okienkom s tovarom a voskovou pečaťou."""
    im = Image.new("RGBA", (16, 16)); P = [(226, 212, 176), (212, 196, 158), (196, 178, 138)]
    for y in range(3, 15):
        for x in range(3, 13): im.putpixel((x, y), (*P[(x * 5 + y * 3) % 3], 255))
    for x in range(3, 13): im.putpixel((x, 14), (*shade(P[2], .8), 255)); im.putpixel((x, 5), (*shade(P[2], .84), 255))
    for y in range(3, 15): im.putpixel((12, y), (*shade(P[2], .82), 255))
    for x, y in ((4, 2), (5, 2), (7, 1), (8, 1), (10, 2), (11, 2), (6, 2), (9, 2), (7, 2), (8, 2)): im.putpixel((x, y), (*P[1], 255))
    for y in range(8, 13):
        for x in range(5, 11): im.putpixel((x, y), (*(light if (x * 3 + y * 5) % 7 == 0 else c[(x + y) % 3]), 255))
    for x in range(3, 13): im.putpixel((x, 6), (*(122, 82, 50), 255))
    for x, y in ((7, 5), (8, 5), (7, 6), (8, 6), (7, 7), (8, 7), (6, 6), (9, 6)): im.putpixel((x, y), (*mark, 255))
    im.putpixel((7, 5), (*shade(mark, 1.4), 255))
    return im


ITEMS = {"mist_leaf": leaf, "spark_cap": cap, "night_honey": comb, "mist": lambda: packet(MIST, MISTY, (54, 108, 104)), "spark": lambda: packet(SPARK, GLOW, (150, 30, 36)), "black_honey": lambda: packet(HONEY, GOLD, (196, 146, 44))}


def main():
    c6.MODELS, c6.c2 = MODELS, type("Bez", (), {"recipe": staticmethod(lambda *a: None)})
    c6.main()
    turn = (("north", 0), ("east", 90), ("south", 180), ("west", 270))
    for n in GROW:
        dump(ASSETS / f"blockstates/{n}.json", {"variants": {f"age={a},facing={d}": dict(model=f"realms_civilization:block/{n}" + ("" if a == 3 else f"_{a}"), **({"y": r} if r else {})) for a in range(4) for d, r in turn}})
        for a in range(3):
            for p in (ASSETS / f"blockstates/{n}_{a}.json", ASSETS / f"items/{n}_{a}.json", DATA / f"loot_table/blocks/{n}_{a}.json"): p.unlink(missing_ok=True)
    import json
    tag = c2.RES / "data/minecraft/tags/block/mineable/axe.json"
    fake = {f"realms_civilization:{n}_{a}" for n in GROW for a in range(3)} | {"realms_civilization:spark_fungus"}
    dump(tag, {"values": [v for v in json.loads(tag.read_text())["values"] if v not in fake]})
    for n, fn in ITEMS.items():
        fn().save(ASSETS / f"textures/item/{n}.png")
        dump(ASSETS / f"models/item/{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"realms_civilization:item/{n}"}})
        dump(ASSETS / f"items/{n}.json", {"model": {"type": "minecraft:model", "model": f"realms_civilization:item/{n}"}})
    P, I, S, C = "#minecraft:planks", "minecraft:iron_ingot", "minecraft:stick", "minecraft:copper_ingot"
    c2.recipe("herb_counter", ["BBB", "PFP", "PPP"], {"B": "minecraft:glass_bottle", "P": P, "F": "minecraft:fern"}, "minecraft:glass_bottle")
    c2.recipe("hidden_bed", ["WWW", "SFS", "PDP"], {"W": "minecraft:black_wool", "S": S, "F": "minecraft:fern", "P": P, "D": "minecraft:dirt"}, "minecraft:fern")
    c2.recipe("night_hive", ["PPP", "HFH", "PPP"], {"P": P, "H": "minecraft:honeycomb", "F": "#minecraft:small_flowers"}, "minecraft:honeycomb")
    c2.recipe("drying_rack", ["PPP", "SXS", "PXP"], {"P": P, "S": S, "X": "minecraft:string"}, "minecraft:string")
    c2.recipe("spark_mill", [" IS", "TTT", "PIP"], {"I": I, "S": S, "T": "minecraft:smooth_stone", "P": P}, I)
    c2.recipe("copper_kettle", ["C C", "C C", "ICI"], {"C": C, "I": I}, C)
    c2.recipe("seal_table", [" I ", "PXP", "P P"], {"I": I, "P": P, "X": "minecraft:paper"}, "minecraft:paper")
    c2.recipe("vent_shaft", ["CIC", "C C", "CIC"], {"C": C, "I": I}, C)
    # Iskrivá huba rastie sama hlboko v jaskyniach.
    dump(DATA / "worldgen/configured_feature/spark_fungus.json", {"type": "minecraft:simple_block", "config": {"to_place": {"type": "minecraft:weighted_state_provider", "entries": [
        {"data": {"Name": "realms_civilization:spark_fungus", "Properties": {"facing": d, "age": str(a)}}, "weight": 1} for a in (1, 3) for d, _ in turn]}}})
    dump(DATA / "worldgen/placed_feature/spark_fungus.json", {"feature": "realms_civilization:spark_fungus", "placement": [{"type": "minecraft:count", "count": 6}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"above_bottom": 8}, "max_inclusive": {"absolute": 16}}},
        {"type": "minecraft:environment_scan", "allowed_search_condition": {"type": "minecraft:matching_block_tag", "tag": "minecraft:air"}, "direction_of_search": "down", "max_steps": 12, "target_condition": {"type": "minecraft:solid"}},
        {"type": "minecraft:random_offset", "xz_spread": 0, "y_spread": 1}, {"type": "minecraft:biome"},
        {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:matching_block_tag", "tag": "minecraft:air"}}]})
    dump(DATA / "neoforge/biome_modifier/spark_fungus.json", {"type": "neoforge:add_features", "biomes": "#minecraft:is_overworld", "features": "realms_civilization:spark_fungus", "step": "underground_decoration"})


if __name__ == "__main__": main()
