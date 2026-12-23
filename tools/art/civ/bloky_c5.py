#!/usr/bin/env python3
"""Civilization C5: modely, textúry a recepty pracovných stolov remesiel (píla, vyhňa, kamenárska stolica, pekárska pec, tabuľa ložiska).

Použitie: python3 tools/art/civ/bloky_c5.py   (deterministické, žiadne cudzie aktíva; spúšťať po bloky_c4.py)
"""
import json, math, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
import bloky_c4 as c4
from bloky_c2 import ca, bm, ASSETS, DATA, RES, OAK, HI, DARK, DEEP, post, board, solid, dump

IRON = [(92, 94, 100), (104, 106, 112), (80, 82, 88)]
IRON_HI = (150, 153, 160)
STEEL = [(176, 180, 186), (190, 194, 200), (162, 166, 172)]
STONE = [(148, 144, 136), (158, 154, 146), (138, 134, 126)]
FIRE = [(250, 170, 60), (240, 120, 36), (255, 214, 110), (214, 78, 28)]
CLAY = [(176, 104, 74), (188, 116, 84), (164, 94, 66)]


def iron(face, f, c):
    f.noise(IRON); f.bevel(0, 0, f.w, f.h, IRON_HI, (60, 62, 68))


def blocks(cols, joint, w=6, h=4):
    """Murivo z kvádrov: každý druhý rad posunutý o pol kusa."""
    def paint(face, f, c):
        f.noise(cols)
        for y in range(f.h):
            for x in range(f.w):
                if y % h == h - 1 or (x + (y // h % 2) * w // 2) % w == w - 1: f.put(x, y, joint)
    return paint


ashlar = blocks(STONE, (112, 108, 100))
clay = blocks(CLAY, (124, 70, 50), 5, 3)
def flame(face, f, c): f.noise(FIRE)
def coals(face, f, c):
    f.noise([(54, 46, 44), (66, 54, 48), (42, 36, 36)])
    for _ in range(max(2, f.w * f.h // 3)): f.put(f.rng.randrange(f.w), f.rng.randrange(f.h), FIRE[f.rng.randrange(4)])


def saw_bench():
    def log_end(face, f, c):
        if face in ("east", "west"):
            f.noise([(186, 146, 92), (174, 134, 82)])
            for r in (1, 3):
                for a in range(24): f.put(int(f.w / 2 + math.cos(a / 24 * math.tau) * r), int(f.h / 2 + math.sin(a / 24 * math.tau) * r), (146, 108, 64))
        else: f.noise([(96, 70, 44), (86, 62, 38), (108, 80, 50)])
    blade = [(f"tooth_{i}", [8 + math.cos(a) * 4.6 - .5, 12 + math.sin(a) * 4.6 - .5, 8.7], [8 + math.cos(a) * 4.6 + .5, 12 + math.sin(a) * 4.6 + .5, 9.3], solid(*STEEL), None) for i, a in enumerate(k * math.tau / 12 for k in range(12))]
    return [("top", [0, 10, 2], [16, 12, 14], board, None), *[(f"leg_{i}", [x, 0, z], [x + 2, 10, z + 2], post, None) for i, (x, z) in enumerate(((1, 3), (13, 3), (1, 11), (13, 11)))],
            ("brace_a", [3, 3, 3.5], [13, 4.6, 4.5], board, None), ("brace_b", [3, 3, 11.5], [13, 4.6, 12.5], board, None),
            ("blade", [4.6, 8.6, 8.75], [11.4, 15.4, 9.25], solid(*STEEL), None), ("blade_b", [3.6, 10, 8.75], [12.4, 14, 9.25], solid(*STEEL), None), *blade, ("hub", [7, 11, 8.4], [9, 13, 9.6], solid(*bm.BRASS), None),
            ("log", [0.4, 12, 3], [10, 16.6, 7.6], log_end, None), ("plank_a", [2, 12, 10.6], [15, 13, 13.4], solid((198, 158, 102), (186, 146, 92)), None), ("plank_b", [3, 13, 10.8], [14, 14, 13.2], solid((206, 166, 110), (194, 154, 98)), None),
            ("dust", [4, 0, 6], [12, 1.2, 11], solid((214, 180, 122), (202, 168, 110)), None), ("fence", [12.6, 12, 2.6], [13.8, 13.6, 8], iron, None)]


def forge():
    return [("base", [0, 0, 3], [16, 10, 16], ashlar, None), ("rim_f", [0, 10, 3], [16, 12, 5], ashlar, None), ("rim_l", [0, 10, 5], [2, 12, 14], ashlar, None), ("rim_r", [14, 10, 5], [16, 12, 14], ashlar, None), ("back", [0, 10, 14], [16, 22, 16], ashlar, None),
            ("coals", [2, 10, 5], [14, 11.2, 14], coals, None), ("flame_a", [5, 11.2, 8], [8, 14.4, 11], flame, None), ("flame_b", [8.6, 11.2, 9.4], [10.8, 13, 11.8], flame, None),
            ("hood", [1, 20, 5], [15, 23, 14], iron, None), ("hood_b", [3.4, 23, 7.4], [12.6, 26.6, 14.6], iron, None), ("flue", [5.4, 26.6, 9.6], [10.6, 32, 15], iron, None), ("strut_l", [1, 12, 5], [2, 20, 6], iron, None), ("strut_r", [14, 12, 5], [15, 20, 6], iron, None),
            ("anvil_foot", [4.6, 0, 0], [11.4, 2, 3], iron, None), ("bar", [9.6, 11.4, 1.6], [10.6, 12.4, 9], solid((244, 150, 60), (230, 110, 40), (120, 110, 110)), None), ("tongs", [2.6, 12, 3.2], [3.4, 12.8, 9], iron, None),
            ("hook_rail", [1, 17.4, 13.2], [15, 18.2, 14], iron, None), *[(f"tool_{i}", [x, 13.4, 13.3], [x + 1, 17.4, 13.9], solid(*(STEEL if i % 2 else [(122, 84, 50), (108, 72, 42)])), None) for i, x in enumerate((3, 6, 9, 12))]]


def mason_bench():
    def carved(face, f, c):
        f.noise([(212, 208, 198), (222, 218, 208), (202, 198, 188)]); f.bevel(0, 0, f.w, f.h, (236, 233, 226), (166, 162, 152))
        if face == "north" and f.w > 6 and f.h > 5:
            for x in range(2, f.w - 2): f.put(x, 2, (166, 162, 152)); f.put(x, f.h - 3, (166, 162, 152))
            for y in range(2, f.h - 2): f.put(2, y, (166, 162, 152)); f.put(f.w - 3, y, (166, 162, 152))
    return [("slab", [0, 9, 2], [16, 11, 15], ashlar, None), ("leg_l", [1, 0, 3], [5, 9, 14], ashlar, None), ("leg_r", [11, 0, 3], [15, 9, 14], ashlar, None), ("shelf", [5, 3, 4], [11, 4, 13], board, None),
            ("work", [3, 11, 5.6], [12, 18.6, 13], carved, None), ("work_top", [2.4, 18.6, 5], [12.6, 20, 13.6], carved, None), ("mallet_h", [12.8, 11, 4], [14.8, 13, 7], solid((124, 86, 52), (110, 74, 44)), None), ("mallet", [13.4, 11.6, 7], [14.2, 12.4, 12], solid((160, 118, 74)), None),
            ("chisel_a", [2, 11, 3], [6, 11.6, 3.7], solid(*STEEL), None), ("chisel_b", [7, 11, 2.8], [10.6, 11.6, 3.5], solid(*STEEL), None), ("chips", [3.4, 0, 0.6], [12, 1, 3], solid(*STONE), None),
            ("raw_a", [5.4, 4, 5], [8.4, 6.6, 8], solid(*STONE), None), ("raw_b", [7.6, 4, 8.6], [10.6, 7, 12], solid(*STONE), None)]


def bread_oven():
    def crust(face, f, c): f.noise([(202, 142, 72), (214, 156, 84), (184, 122, 58)])
    def mouth(face, f, c): f.noise([(40, 30, 28), (52, 38, 32)])
    return [("base", [0, 0, 1], [16, 8, 16], ashlar, None), ("ledge", [0, 8, 0], [16, 9.4, 16], board, None), ("dome", [1, 9.4, 4], [15, 18, 16], clay, None), ("dome_b", [2.4, 18, 5.4], [13.6, 21, 15.4], clay, None), ("dome_c", [4.6, 21, 7.4], [11.4, 22.8, 14], clay, None),
            ("jamb_l", [2.6, 9.4, 3], [4.6, 15.4, 4], ashlar, None), ("jamb_r", [11.4, 9.4, 3], [13.4, 15.4, 4], ashlar, None), ("lintel", [2.6, 15.4, 3], [13.4, 17.2, 4], ashlar, None), ("mouth", [4.6, 9.4, 3.7], [11.4, 15.4, 4], mouth, None),
            ("glow", [5.2, 9.4, 3.4], [10.8, 11, 3.8], flame, None), ("chimney", [6, 22.8, 10], [10, 32, 14], clay, None), ("cap", [5.4, 30.6, 9.4], [10.6, 31.8, 14.6], ashlar, None),
            *[(f"loaf_{i}", [x, 9.4, 0.5], [x + 3.4, 11.2, 2.6], crust, None) for i, x in enumerate((0.8, 11.8))], ("wood_a", [3, 1, 0], [6, 3, 1], solid((112, 80, 50), (186, 146, 92)), None), ("wood_b", [6.4, 1, 0], [9.4, 3, 1], solid((112, 80, 50), (186, 146, 92)), None), ("wood_c", [4.7, 3, 0], [7.7, 5, 1], solid((112, 80, 50), (186, 146, 92)), None)]


def ore_board():
    def chart(face, f, c):
        f.noise([(222, 206, 168), (214, 198, 158)])
        if face != "north": return
        bands = [(150, 142, 130), (120, 114, 106), (92, 88, 86), (66, 64, 68)]
        for x in range(f.w):
            for y in range(3, f.h - 1): f.put(x, y, bands[min(3, max(0, (y - 3 + int(1.4 * math.sin(x * .7))) * 4 // max(1, f.h - 4)))])
        for x, y, col in ((3, 6, (36, 34, 36)), (4, 6, (36, 34, 36)), (8, 7, (206, 160, 128)), (9, 8, (206, 160, 128)), (5, 9, (196, 118, 82)), (10, 5, (36, 34, 36)), (2, 10, (232, 192, 86))):
            if x < f.w and y < f.h: f.put(x, y, col)
        for y in range(1, f.h - 2): f.put(f.w // 2, y, (150, 40, 36))
    ore = lambda *cols: solid(*STONE, *cols, *cols)
    return [("post_l", [0.6, 0, 12], [2.4, 29, 14], post, None), ("post_r", [13.6, 0, 12], [15.4, 29, 14], post, None), ("roof", [0, 28, 10], [16, 29.6, 16], board, None), ("board", [2.4, 12, 12.4], [13.6, 27, 13.4], chart, None), ("rail", [2.4, 10.8, 11], [13.6, 12, 14], board, None),
            ("table", [1, 0, 3], [15, 7, 11], c4.teacher_desk()[0][3], None), ("top", [0.4, 7, 2.4], [15.6, 8.2, 11.6], board, None),
            *[(f"ore_{i}", [x, 8.2, 4.4], [x + 3, 10.6, 7.4], ore(col), None) for i, (x, col) in enumerate(((1.4, (36, 34, 36)), (5, (206, 160, 128)), (8.6, (196, 118, 82)), (12, (232, 192, 86))))],
            ("lamp", [6.8, 23.6, 10.2], [9.2, 27, 12.2], solid(*FIRE[:3]), None), ("helmet", [9.6, 8.2, 8], [13.6, 10.4, 11.2], solid((206, 160, 58), (190, 144, 48)), None)]


MODELS = {"saw_bench": (saw_bench, 4501, "top"), "forge": (forge, 4502, "base"), "mason_bench": (mason_bench, 4503, "slab"), "bread_oven": (bread_oven, 4504, "dome"), "ore_board": (ore_board, 4505, "top")}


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
    P, I, S = "#minecraft:planks", "minecraft:iron_ingot", "minecraft:smooth_stone"
    c2.recipe("saw_bench", [" I ", "PPP", "P P"], {"I": I, "P": P}, I)
    c2.recipe("forge", ["III", "SCS", "SSS"], {"I": I, "S": "minecraft:stone_bricks", "C": "minecraft:coal"}, I)
    c2.recipe("mason_bench", ["  I", "SSS", "S S"], {"I": I, "S": S}, S)
    c2.recipe("bread_oven", ["BBB", "BCB", "SSS"], {"B": "minecraft:brick", "C": "minecraft:coal", "S": "minecraft:stone_bricks"}, "minecraft:brick")
    c2.recipe("ore_board", ["PCP", "PRP", "P P"], {"P": P, "C": "minecraft:coal", "R": "minecraft:raw_iron"}, "minecraft:raw_iron")
    for tool, names in (("axe", ("saw_bench", "ore_board")), ("pickaxe", ("forge", "mason_bench", "bread_oven"))):
        p = RES / f"data/minecraft/tags/block/mineable/{tool}.json"
        v = json.loads(p.read_text())["values"]
        dump(p, {"values": v + [f"realms_civilization:{n}" for n in names if f"realms_civilization:{n}" not in v]})


if __name__ == "__main__": main()
