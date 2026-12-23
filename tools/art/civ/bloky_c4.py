#!/usr/bin/env python3
"""Civilization C4: modely, textúry a recepty blokov pre ľudí a rodiny (katedra s tabuľou, skrinka s liekmi, pamätná stena, náhrobok).

Použitie: python3 tools/art/civ/bloky_c4.py   (deterministické, žiadne cudzie aktíva; spúšťať po bloky_c3.py)
"""
import json, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
from bloky_c2 import ca, bm, ASSETS, DATA, RES, OAK, HI, DARK, DEEP, post, board, solid, dump

SLATE = [(44, 60, 54), (50, 66, 60), (40, 54, 50)]
CHALK = (224, 226, 216)
MARBLE = [(222, 220, 212), (214, 211, 202), (230, 228, 221)]
MARBLE_LO = (178, 174, 164)
GOLD = [(206, 160, 58), (232, 192, 86), (176, 130, 44)]
GLASS = {"green": [(78, 128, 88), (96, 150, 106)], "blue": [(70, 104, 150), (90, 128, 176)], "amber": [(178, 118, 48), (204, 146, 68)], "red": [(146, 52, 48), (172, 72, 64)]}


def teacher_desk():
    def top(face, f, c):
        ca.planks(f, base=[OAK[1], OAK[2], HI])
        for x in range(f.w): f.put(x, 0, HI)
    def front(face, f, c):
        ca.planks(f, vertical=True)
        if face in ("north", "south"): f.sunk(1, 1, f.w - 1, f.h - 1, HI, DEEP)
    def slate(face, f, c):
        f.noise(SLATE)
        if face == "north":                                      # počty a písmená kriedou
            for x0, y0, glyph in ((2, 2, ("111", "101", "111", "101", "101")), (6, 2, ("110", "101", "110", "101", "110")), (10, 2, ("111", "100", "100", "100", "111"))):
                for y, row in enumerate(glyph):
                    for x, v in enumerate(row):
                        if v == "1" and x0 + x < f.w and y0 + y < f.h: f.put(x0 + x, y0 + y, CHALK)
            for x in range(2, f.w - 2): f.put(x, f.h - 2, (150, 158, 150))
    def globe(face, f, c):
        f.noise([(70, 112, 150), (82, 126, 164)])
        for _ in range(max(1, f.w * f.h // 4)): f.put(f.rng.randrange(f.w), f.rng.randrange(f.h), (104, 140, 82))
    return [("body", [1, 0, 6], [15, 10, 14], front, None), ("top", [0, 10, 5], [16, 11.4, 15], top, None),
            ("frame_l", [0.6, 11.4, 12.4], [1.6, 27, 13.6], post, None), ("frame_r", [14.4, 11.4, 12.4], [15.4, 27, 13.6], post, None),
            ("rail", [0.6, 26, 12.2], [15.4, 27.4, 13.8], board, None), ("tray", [1.6, 14, 11.4], [14.4, 14.8, 13.4], board, None), ("slate", [1.6, 14.8, 12.6], [14.4, 26, 13.4], slate, None),
            ("book_a", [2, 11.4, 6.4], [5.4, 12.4, 9.8], solid((122, 34, 40), (140, 44, 50)), None), ("book_b", [2.3, 12.4, 6.8], [5.2, 13.2, 9.6], solid((44, 62, 112), (56, 76, 130)), None),
            ("paper", [6.6, 11.4, 6.2], [10, 11.7, 10], solid(*bm.PARCH), {"angle": 22.5, "axis": "y", "origin": [8, 11, 8]}),
            ("globe", [11.4, 12.6, 6.6], [14.2, 15.4, 9.4], globe, None), ("globe_f", [12.2, 11.4, 7.4], [13.4, 12.6, 8.6], solid(*bm.BRASS), None), ("chalk", [7, 14.8, 11.6], [9, 15.2, 12], solid(CHALK), None)]


def medicine_cabinet():
    def body(face, f, c): ca.planks(f, vertical=True, base=[(214, 206, 188), (204, 196, 178), (222, 215, 198)], gap=5); f.bevel(0, 0, f.w, f.h, (236, 230, 214), (168, 158, 138))
    def inside(face, f, c): f.noise([(112, 96, 76), (104, 88, 70)])
    def drawer(face, f, c):
        f.noise([(206, 198, 180), (214, 206, 188)]); f.bevel(0, 0, f.w, f.h, (236, 230, 214), (168, 158, 138))
        if face == "north": f.put(f.w // 2, f.h // 2, bm.BRASS_HI)
    def cross(face, f, c):
        f.noise([(236, 232, 220)])
        if face == "north":
            for i in range(f.w): f.put(i, f.h // 2, (74, 130, 84))
            for j in range(f.h): f.put(f.w // 2, j, (74, 130, 84))
    cubes = [("base", [1, 0, 4], [15, 8, 15], body, None), ("back", [1, 8, 13.6], [15, 26, 15], inside, None), ("side_l", [1, 8, 8], [2.2, 26, 13.6], body, None), ("side_r", [13.8, 8, 8], [15, 26, 13.6], body, None),
             ("top", [0.4, 26, 7.4], [15.6, 27.4, 15.4], body, None), ("shelf_a", [2.2, 13.6, 8.4], [13.8, 14.4, 13.6], board, None), ("shelf_b", [2.2, 19.8, 8.4], [13.8, 20.6, 13.6], board, None),
             ("counter", [0.6, 8, 3.6], [15.4, 9, 13.6], solid((190, 186, 178), (200, 196, 188)), None), ("sign", [5.8, 27.4, 9], [10.2, 31.6, 10], cross, None)]
    for i, x in enumerate((1.6, 8.3)):
        for j, y in enumerate((0.8, 4.2)): cubes.append((f"drawer_{i}{j}", [x, y, 3.6], [x + 6.1, y + 3, 4], drawer, None))
    n = 0
    for y in (9, 14.4, 20.6):
        for x in (2.8, 5.6, 8.4, 11.2):
            col = list(GLASS.values())[(n * 3 + int(y)) % 4]; h = (3.4, 2.6, 4)[n % 3]; n += 1
            cubes += [(f"jar_{n}", [x, y, 10], [x + 2, y + h, 12], solid(*col), None), (f"cork_{n}", [x + 0.5, y + h, 10.5], [x + 1.5, y + h + 0.7, 11.5], solid((178, 142, 92), (164, 128, 80)), None)]
    cubes += [("mortar", [3, 9, 5], [6, 11.4, 8], solid(*bm.STONE), None), ("pestle", [4.2, 10.6, 6], [5, 14, 6.8], solid(bm.STONE_HI, bm.STONE[1]), {"angle": 22.5, "axis": "z", "origin": [4.5, 11, 6.4]}),
              ("cloth", [9.4, 9, 4.8], [13.4, 10, 8], solid((236, 234, 226), (224, 222, 212)), None)]
    return cubes


def marble(face, f, c):
    f.noise(MARBLE)
    for k in range(max(1, f.w // 6)):
        x = f.rng.randrange(f.w)
        for y in range(f.h):
            if f.rng.random() < 0.5: f.put(min(f.w - 1, max(0, x)), y, (200, 197, 188))
            x += f.rng.randint(-1, 1)
    f.bevel(0, 0, f.w, f.h, (240, 238, 232), MARBLE_LO)


def memorial_stone():
    def names(face, f, c):
        marble(face, f, c)
        if face != "north": return
        for y in range(3, f.h - 1, 2):
            n = f.rng.randint(4, f.w - 5)
            for x in range((f.w - n) // 2, (f.w + n) // 2):
                if f.rng.random() < 0.8: f.put(x, y, GOLD[f.rng.randint(0, 2)])
    def flame(face, f, c): f.noise([(250, 206, 104), (240, 160, 60), (255, 230, 150)])
    return [("step", [0, 0, 6], [16, 2, 16], marble, None), ("base", [1, 2, 8], [15, 5, 15.5], marble, None), ("wall", [1.6, 5, 11], [14.4, 27, 15], names, None),
            ("pil_l", [0.8, 5, 10], [2.8, 26, 15.4], marble, None), ("pil_r", [13.2, 5, 10], [15.2, 26, 15.4], marble, None), ("cornice", [0.2, 26, 9.4], [15.8, 28, 15.8], marble, None), ("crown", [3, 28, 11], [13, 30, 15], marble, None),
            ("crown_b", [5.6, 30, 11.6], [10.4, 31.6, 14.4], marble, None), ("gold", [0.6, 25.4, 9.8], [15.4, 26, 15.4], solid(*GOLD), None),
            *[(f"candle_{i}", [x, 5, 8.6], [x + 1, 5 + h, 9.6], solid((238, 228, 200), (226, 214, 184)), None) for i, (x, h) in enumerate(((2.6, 2.4), (4.4, 1.6), (10.8, 1.8), (12.6, 2.6)))],
            *[(f"flame_{i}", [x + 0.25, 5 + h, 8.85], [x + 0.75, 6 + h, 9.35], flame, None) for i, (x, h) in enumerate(((2.6, 2.4), (4.4, 1.6), (10.8, 1.8), (12.6, 2.6)))],
            ("wreath", [6, 5, 9.4], [10, 9, 10.2], solid((66, 104, 58), (80, 122, 68), (150, 58, 60)), None)]


def headstone():
    def face_(face, f, c):
        marble(face, f, c)
        if face == "north" and f.h > 6:
            for y, n in ((2, 4), (4, 6), (6, 3)):
                for x in range((f.w - n) // 2, (f.w + n) // 2): f.put(x, y, (120, 116, 108))
    return [("mound", [3, 0, 0.5], [13, 1.4, 11.5], solid((92, 116, 60), (82, 104, 54), (104, 80, 52)), None), ("foot", [2.4, 0, 11.4], [13.6, 2, 15.4], marble, None), ("slab", [3.6, 2, 12.2], [12.4, 12, 14.6], face_, None),
            ("arch", [4.8, 12, 12.2], [11.2, 13.6, 14.6], marble, None), ("arch_b", [6.4, 13.6, 12.2], [9.6, 14.6, 14.6], marble, None), ("flower", [6.6, 1.4, 8.6], [9.4, 3.4, 10.6], solid((176, 66, 74), (214, 180, 86), (74, 112, 60)), None)]


MODELS = {"teacher_desk": (teacher_desk, 4401, "body"), "medicine_cabinet": (medicine_cabinet, 4402, "base"), "memorial_stone": (memorial_stone, 4403, "base"), "headstone": (headstone, 4404, "slab")}


def main():
    for name, (fn, seed, part) in MODELS.items():
        cubes = fn(); atlas, uvs = bm.bake(cubes, 128, seed)
        atlas.save(ASSETS / f"textures/block/{name}.png")
        ca.particle(atlas, uvs, part, "north").save(ASSETS / f"textures/block/{name}_particle.png")
        dump(ASSETS / f"models/block/{name}.json", ca.java_model(cubes, uvs, 128, name))
        model = f"realms_civilization:block/{name}"
        dump(ASSETS / f"blockstates/{name}.json", {"variants": {f"facing={d}": dict(model=model, **({"y": r} if r else {})) for d, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
        dump(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": model}})
        dump(DATA / f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
             "entries": [{"type": "minecraft:item", "name": f"realms_civilization:{name}"}], "rolls": 1.0}], "random_sequence": f"realms_civilization:blocks/{name}"})
    P = "#minecraft:planks"
    c2.recipe("teacher_desk", ["CCC", "PBP", "P P"], {"C": "minecraft:coal", "P": P, "B": "minecraft:book"}, "minecraft:book")
    c2.recipe("medicine_cabinet", ["PGP", "GGG", "PPP"], {"P": P, "G": "minecraft:glass_bottle"}, "minecraft:glass_bottle")
    c2.recipe("memorial_stone", ["SCS", "SSS", "SSS"], {"S": "minecraft:smooth_stone", "C": "minecraft:candle"}, "minecraft:smooth_stone")
    c2.recipe("headstone", [" S ", "SSS"], {"S": "minecraft:smooth_stone"}, "minecraft:smooth_stone")
    for tool, names in (("axe", ("teacher_desk", "medicine_cabinet")), ("pickaxe", ("memorial_stone", "headstone"))):
        p = RES / f"data/minecraft/tags/block/mineable/{tool}.json"
        v = json.loads(p.read_text())["values"]
        dump(p, {"values": v + [f"realms_civilization:{n}" for n in names if f"realms_civilization:{n}" not in v]})


if __name__ == "__main__": main()
