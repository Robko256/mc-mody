#!/usr/bin/env python3
"""Civilization C3: modely, textúry, recepty a texty pracovísk (kozlík s pílou, sýpka, sporák, výčap, kvasný sud), vybavenia
pozemkov (kŕmidlo, strašiak), viniča a nápojov.

Použitie: python3 tools/art/civ/bloky_c3.py   (deterministické, žiadne cudzie aktíva; pomocné funkcie z bloky_c2.py)
"""
import json, random, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
from bloky_c2 import ca, bm, ASSETS, DATA, RES, OAK, HI, DARK, DEEP, post, board, solid, dump

BARK = [(86, 62, 38), (74, 52, 32), (98, 72, 46)]
CUT = [(186, 150, 98), (174, 138, 88), (196, 160, 108)]
STRAW = [(214, 180, 84), (198, 164, 70), (226, 194, 102)]
GRAPE = [(98, 48, 118), (120, 62, 140), (78, 36, 96)]
LEAF = [(74, 118, 52), (88, 134, 60), (62, 100, 44)]
FIRE = [(236, 142, 44), (250, 196, 82), (214, 96, 34)]


def log(face, f, c):
    if face in ("east", "west"):
        f.noise(CUT); cx, cy = f.w // 2, f.h // 2
        for x in range(f.w):
            for y in range(f.h):
                if max(abs(x - cx), abs(y - cy)) == max(cx, cy): f.put(x, y, BARK[1])
        f.put(cx, cy, (150, 112, 68))
        return
    f.noise(BARK)
    for y in range(0, f.h, 3):
        for x in range(f.w):
            if f.rng.random() < 0.7: f.put(x, y, (62, 42, 26))


def stave(hoops):
    """Dúhy suda so železnými (mosadznými) obručami."""
    def paint(face, f, c):
        if face in ("up", "down"):
            ca.planks(f, base=[OAK[1], OAK[2], HI]); f.bevel(0, 0, f.w, f.h, HI, DEEP); return
        ca.planks(f, vertical=True, base=[OAK[0], OAK[1], OAK[2]], gap=3)
        for k in hoops:
            y = int(f.h * k)
            for x in range(f.w): f.put(x, y, bm.IRON_HI if x % 5 == 0 else bm.IRON[1]); f.put(x, min(f.h - 1, y + 1), bm.IRON_DARK)
    return paint


def sawhorse():
    x = lambda a, o: {"angle": a, "axis": "x", "origin": o}
    cubes = []
    for i, px in enumerate((2, 12.5)):
        cubes += [(f"leg_{i}a", [px, 0, 7.2], [px + 1.5, 13, 8.8], post, x(22.5, [8, 7, 8])), (f"leg_{i}b", [px + 0.1, 0, 7.2], [px + 1.4, 13, 8.8], post, x(-22.5, [8, 7, 8]))]
    cubes += [("beam", [3.5, 3, 7.3], [12.5, 4.4, 8.7], board, None), ("log", [0, 8.4, 5.6], [16, 13.2, 10.4], log, None),
              ("blade", [9.4, 9.5, 1.5], [9.8, 14.4, 14.5], lambda face, f, c: teeth(face, f), None),
              ("grip_a", [9, 9.5, 0], [10.2, 15, 1.6], solid(OAK[2], HI), None), ("grip_b", [9, 9.5, 14.4], [10.2, 15, 16], solid(OAK[2], HI), None),
              ("dust", [7, 0, 4.5], [13, 0.4, 11.5], solid(*CUT), None), ("block", [1, 0, 0.5], [5, 3, 3.5], log, None)]
    return cubes


def teeth(face, f):
    f.noise(bm.IRON)
    if f.h < 2: return
    for i in range(f.w): f.put(i, 0, bm.IRON_HI); f.put(i, f.h - 1, bm.IRON_DARK if i % 2 else bm.IRON_HI)


def granary():
    def grain(face, f, c): f.noise(STRAW)
    def front(face, f, c):
        ca.planks(f, base=OAK)
        for x in range(f.w): f.put(x, 0, HI)
        if face == "north":                                      # vypálený klas a posuvné dvierka
            cx = f.w // 2
            for y in range(2, f.h - 1): f.put(cx, y, DEEP)
            for y in range(2, min(f.h - 2, 7), 2): f.put(cx - 1, y, DEEP); f.put(cx + 1, y, DEEP); f.put(cx - 2, y - 1, DEEP); f.put(cx + 2, y - 1, DEEP)
    def sack(face, f, c):
        f.noise(ca.SACK)
        if face == "up": f.rect(1, 1, f.w - 1, f.h - 1, STRAW[0])
    cubes = [(f"post_{i}", [px, 0, pz], [px + 2, 15, pz + 2], post, None) for i, (px, pz) in enumerate(((0, 0), (14, 0), (0, 14), (14, 14)))]
    return cubes + [("front", [1.5, 2, 0.6], [14.5, 11, 1.6], front, None), ("back", [1.5, 2, 14.4], [14.5, 14, 15.4], front, None),
                    ("left", [0.6, 2, 1.5], [1.6, 12.5, 14.5], front, None), ("right", [14.4, 2, 1.5], [15.4, 12.5, 14.5], front, None),
                    ("floor", [1.5, 1.6, 1.5], [14.5, 2.4, 14.5], board, None), ("grain", [1.6, 2.4, 1.6], [14.4, 9.6, 14.4], grain, None),
                    ("heap", [3.5, 9.6, 5], [12.5, 11.4, 13.5], grain, None), ("heap_b", [5.5, 11.4, 7.5], [11, 12.6, 12.5], grain, None),
                    ("sack", [2.2, 9.6, 2], [6.2, 14, 5.4], sack, None), ("scoop", [8.5, 10, 2.5], [12.5, 11, 4.5], solid(*bm.IRON), None), ("scoop_h", [12.5, 10.3, 3.1], [15.5, 10.9, 3.9], solid(HI, OAK[2]), None)]


def stove():
    def bricks(face, f, c):
        f.noise(bm.STONE)
        for y in range(0, f.h, 4):
            for x in range(f.w): f.put(x, y, bm.MORTAR)
            for x in range((y // 4 % 2) * 3, f.w, 6):
                for k in range(1, 4): f.put(x, y + k, bm.MORTAR)
    def mouth(face, f, c):
        f.noise([(34, 28, 26), (42, 34, 30)])
        if face == "north":
            for x in range(1, f.w - 1):
                h = f.rng.randint(1, max(1, f.h - 2))
                for y in range(f.h - h, f.h): f.put(x, y, FIRE[f.rng.randint(0, 2)])
    def plate(face, f, c):
        bm.iron(f, rivets=False) if f.w > 3 and f.h > 3 else f.noise(bm.IRON)
    def pot(face, f, c):
        f.noise([(58, 54, 56), (66, 62, 64), (50, 47, 50)])
        if face == "up": f.bevel(0, 0, f.w, f.h, bm.IRON_HI, bm.IRON_DARK)
    def soup(face, f, c):
        f.noise([(176, 104, 48), (190, 120, 58)])
        for _ in range(4): f.put(f.rng.randrange(f.w), f.rng.randrange(f.h), LEAF[1])
    return [("base", [0, 0, 1], [16, 10, 16], bricks, None), ("mouth", [4, 2, 0.8], [12, 7.5, 1.2], mouth, None),
            ("lintel", [3, 7.5, 0.2], [13, 9, 1.4], solid(bm.STONE_HI, bm.STONE[2]), None), ("sill", [3, 1, 0], [13, 2, 1.6], solid(bm.STONE_HI, bm.STONE[2]), None),
            ("top", [0, 10, 0.4], [16, 11, 16], plate, None), ("chimney", [10.5, 11, 10.5], [15.5, 16, 15.5], bricks, None),
            ("pot", [2, 11, 4], [9, 15, 11], pot, None), ("rim", [1.6, 14.6, 3.6], [9.4, 15.4, 11.4], pot, None), ("soup", [2.6, 15.3, 4.6], [8.4, 15.6, 10.4], soup, None),
            ("ladle", [5, 13, 7], [5.7, 19.5, 7.7], solid(HI, OAK[2]), {"angle": 22.5, "axis": "z", "origin": [5, 13, 7]}),
            ("board", [10.5, 11, 2], [15.5, 11.6, 7], board, None), ("bread", [11.3, 11.6, 3], [14.7, 13.2, 5.6], solid((198, 138, 66), (184, 122, 54), (212, 156, 84)), None)]


def tap():
    def counter(face, f, c):
        ca.planks(f, vertical=True)
        if face not in ("up", "down"): f.sunk(1, 1, f.w - 1, f.h - 1, HI, DEEP)
    def head(face, f, c):
        if face in ("north", "south"):
            ca.planks(f, vertical=True, base=[OAK[2], HI, OAK[1]], gap=3); f.bevel(0, 0, f.w, f.h, bm.IRON[1], bm.IRON_DARK)
        else: stave((0.05, 0.9))(face, f, c)
    def mug(face, f, c):
        ca.planks(f, vertical=True, base=[OAK[1], OAK[2]], gap=2)
        if face == "up": f.noise([(246, 238, 214), (232, 220, 190)])
        elif f.h > 2:
            for x in range(f.w): f.put(x, f.h - 2, bm.IRON[1])
    return [("base", [0, 0, 2], [16, 8, 15], counter, None), ("top", [0, 8, 1], [16, 9.2, 16], board, None),
            ("cradle_a", [2, 9.2, 5], [14, 10.4, 6.4], post, None), ("cradle_b", [2, 9.2, 12], [14, 10.4, 13.4], post, None),
            ("cask", [3.5, 10, 4], [12.5, 18.5, 14.5], head, None), ("cask_l", [2.6, 11.5, 4.3], [3.6, 17, 14.2], stave((0.1,)), None), ("cask_r", [12.4, 11.5, 4.3], [13.4, 17, 14.2], stave((0.1,)), None),
            ("cask_t", [5, 18.4, 4.3], [11, 19.3, 14.2], stave(()), None), ("hoop", [3.2, 9.8, 6.6], [12.8, 18.8, 7.4], solid(*bm.IRON), None), ("hoop_b", [3.2, 9.8, 11.4], [12.8, 18.8, 12.2], solid(*bm.IRON), None),
            ("spout", [7.4, 12, 1.8], [8.6, 13.2, 4], solid(*bm.BRASS), None), ("spout_d", [7.5, 11, 1.8], [8.5, 12, 2.8], solid(*bm.BRASS), None), ("handle", [7.6, 13.2, 2.6], [8.4, 15, 3.4], solid(bm.RED_WAX, (120, 30, 34)), None),
            ("mug_a", [1, 9.2, 1.5], [3.4, 12.2, 3.9], mug, None), ("mug_b", [12.4, 9.2, 1.7], [14.8, 12.2, 4.1], mug, None)]


def brew_vat():
    body = stave((0.12, 0.5, 0.86))
    def mash(face, f, c):
        f.noise([(198, 150, 66), (212, 168, 84), (184, 136, 56)])
        for _ in range(f.w): f.put(f.rng.randrange(f.w), f.rng.randrange(f.h), (240, 226, 186))
    return [("core", [2, 1, 2], [14, 12.5, 14], body, None), ("side_n", [3.5, 1, 0.8], [12.5, 13.5, 2.2], body, None), ("side_s", [3.5, 1, 13.8], [12.5, 13.5, 15.2], body, None),
            ("side_w", [0.8, 1, 3.5], [2.2, 13.5, 12.5], body, None), ("side_e", [13.8, 1, 3.5], [15.2, 13.5, 12.5], body, None),
            *[(f"corner_{i}", [x, 1, z], [x + 1.7, 13.5, z + 1.7], body, None) for i, (x, z) in enumerate(((1.8, 1.8), (12.5, 1.8), (1.8, 12.5), (12.5, 12.5)))],
            ("foot_a", [2, 0, 3], [14, 1, 5], post, None), ("foot_b", [2, 0, 11], [14, 1, 13], post, None), ("mash", [2.6, 12.4, 2.6], [13.4, 12.8, 13.4], mash, None),
            ("paddle", [7.2, 9, 6], [8.4, 19, 7.2], solid(HI, OAK[2]), {"angle": -22.5, "axis": "z", "origin": [8, 10, 8]}),
            ("cock", [7.3, 3, -0.6], [8.7, 4.4, 0.9], solid(*bm.BRASS), None), ("cock_h", [7.6, 4.4, -0.3], [8.4, 5.6, 0.5], solid(bm.BRASS_HI, bm.BRASS[1]), None)]


def feeder():
    def hay(face, f, c):
        f.noise(STRAW)
        for _ in range(f.w * f.h // 6): f.put(f.rng.randrange(f.w), f.rng.randrange(f.h), (176, 142, 58))
    a = lambda k: {"angle": k, "axis": "z", "origin": [8, 3, 8]}
    return [("leg_a", [2.5, 0, 0.5], [4, 6, 2], post, None), ("leg_b", [12, 0, 0.5], [13.5, 6, 2], post, None), ("leg_c", [2.5, 0, 14], [4, 6, 15.5], post, None), ("leg_d", [12, 0, 14], [13.5, 6, 15.5], post, None),
            ("floor", [3, 3, 1], [13, 4, 15], board, None), ("wall_w", [2, 4, 0.5], [3.2, 8, 15.5], board, None), ("wall_e", [12.8, 4, 0.5], [14, 8, 15.5], board, None),
            ("wall_n", [3, 4, 0.5], [13, 7.4, 1.6], board, None), ("wall_s", [3, 4, 14.4], [13, 7.4, 15.5], board, None), ("hay", [3.2, 4, 1.6], [12.8, 7, 14.4], hay, None),
            ("tuft_a", [4.5, 7, 3], [9, 8.4, 8], hay, None), ("tuft_b", [7, 7, 8.5], [11.8, 8.8, 13], hay, None)]


def scarecrow():
    def shirt(face, f, c):
        f.noise([(122, 62, 44), (134, 70, 50), (110, 54, 38)])
        if f.w > 4 and f.h > 4: f.rect(1, f.h - 4, 4, f.h - 1, (72, 92, 118)); f.put(f.w // 2, 2, STRAW[0])
    def head(face, f, c):
        f.noise(ca.SACK)
        if face == "north": f.put(1, 2, DEEP); f.put(f.w - 2, 2, DEEP); [f.put(x, f.h - 2, DEEP) for x in range(1, f.w - 1)]
    hat = lambda face, f, c: f.noise(STRAW)
    straw = lambda face, f, c: f.noise(STRAW)
    return [("pole", [7.2, 0, 7.4], [8.8, 24, 9], post, None), ("arms", [-1, 16, 7.5], [17, 17.4, 8.9], post, None), ("body", [4.5, 9, 6], [11.5, 18, 10], shirt, None),
            ("sleeve_a", [0, 14.8, 6.8], [4.6, 18, 9.6], shirt, None), ("sleeve_b", [11.4, 14.8, 6.8], [16, 18, 9.6], shirt, None), ("hand_a", [-2, 15.4, 7.3], [0, 17.6, 9.1], straw, None), ("hand_b", [16, 15.4, 7.3], [18, 17.6, 9.1], straw, None),
            ("skirt", [5, 7.4, 6.4], [11, 9, 9.6], straw, None), ("head", [5.2, 18, 5.4], [10.8, 23.4, 10.8], head, None), ("brim", [3, 23, 3.2], [13, 23.8, 13], hat, None), ("crown", [5, 23.8, 5.2], [11, 27, 11], hat, None),
            ("band", [4.8, 23.8, 5], [11.2, 24.8, 11.2], solid(bm.RED_WAX, (120, 30, 34)), None), ("mound", [5, 0, 5.2], [11, 1.2, 11.2], solid((104, 74, 48), (92, 64, 42)), None)]


MODELS = {"sawhorse": (sawhorse, 4301, "log"), "granary": (granary, 4302, "front"), "stove": (stove, 4303, "base"), "tap": (tap, 4304, "base"), "brew_vat": (brew_vat, 4305, "core"),
          "feeder": (feeder, 4306, "hay"), "scarecrow": (scarecrow, 4307, "body")}


def vine(stage):
    """Vinič na kole v štyroch štádiách: prút, listy, zelené a zrelé strapce."""
    f = bm.Face(16, 16, random.Random(4310))
    for y in range(1 if stage else 6, 16): f.put(7, y, OAK[2]); f.put(8, y, DARK)
    top = (11, 7, 2, 1)[stage]
    for y in range(top, 15):
        for x in range(2, 14):
            if f.rng.random() < (0.2, 0.42, 0.58, 0.6)[stage] - abs(x - 7.5) * 0.03: f.put(x, y, LEAF[f.rng.randint(0, 2)])
    if stage >= 2:
        col = GRAPE if stage == 3 else [(140, 170, 84), (156, 186, 98), (122, 150, 70)]
        for cx, cy in ((3, 6), (10, 4), (5, 11), (11, 10)):
            for dy, row in enumerate(((0, 1, 2), (0, 1, 2), (1,))):
                for dx in row: f.put(cx + dx, cy + dy, col[(dx + dy) % 3])
    return f.img


def item(name):
    f = bm.Face(16, 16, random.Random(4320))
    if name == "grapes":
        for dy, row in enumerate(((5, 11), (4, 12), (4, 12), (5, 11), (5, 11), (6, 10), (7, 9))):
            for x in range(*row): f.put(x, 6 + dy, GRAPE[(x + dy * 2) % 3])
        for x, y in ((5, 7), (8, 8), (7, 10)): f.put(x, y, (176, 122, 192))
        for y in range(2, 6): f.put(8, y, BARK[0])
        for x, y in ((9, 3), (10, 3), (11, 4), (10, 4), (12, 3), (9, 4), (11, 2)): f.put(x, y, LEAF[(x + y) % 3])
        return f.img
    if name == "beer":
        for y in range(4, 14):
            for x in range(4, 11): f.put(x, y, (OAK[2], HI, OAK[1])[(x - 4) % 3])
        for y in (6, 12):
            for x in range(4, 11): f.put(x, y, bm.IRON[2])
        for x in range(3, 12): f.put(x, 3, (250, 242, 220)); f.put(x, 4, (234, 222, 190))
        for x in (4, 6, 9): f.put(x, 2, (252, 246, 230)); f.put(x, 5, (240, 228, 198))
        for y in range(6, 12): f.put(13, y, DARK)
        for x in (11, 12): f.put(x, 6, OAK[1]); f.put(x, 11, DARK)
        return f.img
    if name == "wine":
        glass, wine = (58, 82, 56), (92, 26, 44)
        for y in range(1, 6): f.put(7, y, glass); f.put(8, y, (84, 112, 78))
        f.put(7, 1, CUT[0]); f.put(8, 1, CUT[1])
        for y in range(6, 15):
            for x in range(5, 11): f.put(x, y, glass if x in (5, 10) or y == 14 else wine)
        f.put(5, 6, (0, 0, 0, 0)); f.put(10, 6, (0, 0, 0, 0))
        for y in range(9, 13):
            for x in range(5, 11): f.put(x, y, bm.PARCH[(x + y) % 3])
        for x in (7, 8): f.put(x, 10, GRAPE[1]); f.put(x, 11, GRAPE[0])
        f.put(6, 7, (150, 60, 80)); return f.img
    clay = [(150, 92, 58), (164, 104, 68), (136, 80, 50)]                 # pálenka v hlinenom krčahu
    for y in range(5, 14):
        w = (2, 3, 4, 4, 4, 4, 4, 3, 3)[y - 5]
        for x in range(8 - w, 8 + w): f.put(x, y, clay[(x * 3 + y) % 3])
    for y in range(2, 5):
        for x in (7, 8): f.put(x, y, clay[y % 3])
    f.put(7, 1, CUT[0]); f.put(8, 1, CUT[2]); f.put(6, 2, clay[1]); f.put(9, 2, clay[2])
    for x, y in ((10, 4), (11, 4), (12, 5), (12, 6), (12, 7)): f.put(x, y, clay[2])
    for x in range(5, 11): f.put(x, 9, (222, 200, 150))
    for y in range(6, 12): f.put(5, y, (186, 126, 86))
    return f.img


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
    for s in range(4):
        vine(s).save(ASSETS / f"textures/block/grape_vine_{s}.png")
        dump(ASSETS / f"models/block/grape_vine_{s}.json", {"parent": "minecraft:block/cross", "textures":  {"cross": f"realms_civilization:block/grape_vine_{s}"}})
    dump(ASSETS / "blockstates/grape_vine.json", {"variants": {f"age={a}": {"model": f"realms_civilization:block/grape_vine_{(0, 0, 1, 1, 1, 2, 2, 3)[a]}"} for a in range(8)}})
    grapes = {"type": "minecraft:item", "name": "realms_civilization:grapes"}
    dump(DATA / "loot_table/blocks/grape_vine.json", {"type": "minecraft:block", "functions": [{"function": "minecraft:explosion_decay"}], "pools": [
        {"bonus_rolls": 0.0, "rolls": 1.0, "entries": [grapes]},
        {"bonus_rolls": 0.0, "rolls": 1.0, "conditions": [{"block": "realms_civilization:grape_vine", "condition": "minecraft:block_state_property", "properties": {"age": "7"}}],
         "entries": [dict(grapes, functions=[{"function": "minecraft:set_count", "add": False, "count": 2.0}])]}], "random_sequence": "realms_civilization:blocks/grape_vine"})
    for n in ("grapes", "beer", "wine", "brandy"):
        item(n).save(ASSETS / f"textures/item/{n}.png")
        dump(ASSETS / f"models/item/{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"realms_civilization:item/{n}"}})
        dump(ASSETS / f"items/{n}.json", {"model": {"type": "minecraft:model", "model": f"realms_civilization:item/{n}"}})
    P, L, S = "#minecraft:planks", "#minecraft:logs", "minecraft:stick"
    c2.recipe("sawhorse", [" I ", "LLL", "S S"], {"I": "minecraft:iron_ingot", "L": L, "S": S}, "minecraft:iron_ingot")
    c2.recipe("granary", ["P P", "PWP", "PPP"], {"P": P, "W": "minecraft:wheat"}, "minecraft:wheat")
    c2.recipe("stove", ["III", "CFC", "CCC"], {"I": "minecraft:iron_ingot", "C": "minecraft:cobblestone", "F": "minecraft:furnace"}, "minecraft:furnace")
    c2.recipe("tap", [" B ", "PIP", "PPP"], {"B": "minecraft:barrel", "I": "minecraft:iron_ingot", "P": P}, "minecraft:barrel")
    c2.recipe("brew_vat", ["P P", "IPI", "PPP"], {"P": P, "I": "minecraft:iron_ingot"}, "minecraft:iron_ingot")
    c2.recipe("feeder", ["P P", "PWP", "S S"], {"P": P, "W": "minecraft:wheat", "S": S}, "minecraft:wheat")
    c2.recipe("scarecrow", [" H ", "SWS", " S "], {"H": "minecraft:hay_block", "S": S, "W": "#minecraft:wool"}, "minecraft:hay_block")
    dump(RES / "data/minecraft/tags/block/mineable/axe.json", {"values": [f"realms_civilization:{n}" for n in ("town_hall", "warehouse", *c2.MODELS, *(m for m in MODELS if m != "stove"))]})
    dump(RES / "data/minecraft/tags/block/mineable/pickaxe.json", {"values": ["realms_civilization:stove"]})
    for tag in ("crops", "maintains_farmland"): dump(RES / f"data/minecraft/tags/block/{tag}.json", {"values": ["realms_civilization:grape_vine"]})


if __name__ == "__main__": main()
