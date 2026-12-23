#!/usr/bin/env python3
"""Civilization, infraštruktúra: železná a drevená pouličná lampa (stĺp a hlava), lavička, kvetináč, smerovník a kanál.

Použitie: python3 tools/art/civ/bloky_ulice.py   (deterministické, žiadne cudzie aktíva; po bloky_c3.py, ktorý prepisuje tagy)
"""
import json, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
from bloky_c2 import ca, bm, ASSETS, DATA, RES, OAK, HI, DARK, DEEP, post, board, solid, dump

CAST = [(46, 50, 56), (54, 59, 66), (40, 43, 49)]
CAST_HI, CAST_LOW = (92, 99, 108), (28, 30, 35)
GLOW = [(255, 226, 150), (255, 214, 122), (255, 236, 178)]
GREEN = [(74, 118, 52), (88, 134, 60), (62, 100, 44)]
STONE = [(134, 134, 132), (144, 144, 141), (124, 124, 123)]


def cast(face, f, c):
    """Čierna liatina so svetlou hranou vľavo a hore."""
    f.noise(CAST)
    if face in ("up", "down"):
        f.bevel(0, 0, f.w, f.h, CAST_HI, CAST_LOW)
        return
    for y in range(f.h):
        f.put(0, y, CAST_HI)
        if f.w > 1: f.put(f.w - 1, y, CAST_LOW)
    if f.h > 2:
        for x in range(f.w): f.put(x, 0, CAST_HI)


def fluted(face, f, c):
    f.noise(CAST)
    for x in range(f.w):
        for y in range(f.h): f.put(x, y, (CAST_HI, CAST[1], CAST_LOW)[x % 3])


def pane(face, f, c):
    f.noise(GLOW)
    if face in ("up", "down"): return
    for x in range(f.w): f.put(x, 0, GLOW[1]); f.put(x, f.h - 1, (240, 184, 92))
    for y in range(f.h // 3, f.h - 1):
        f.put(f.w // 2, y, (255, 250, 226))


def cage(x0, y0, z0, x1, y1, z1, paint):
    """Štyri rohové lišty lampáša."""
    return [(f"bar_{i}", [x, y0, z], [x + 0.9, y1, z + 0.9], paint, None) for i, (x, z) in enumerate(((x0, z0), (x1 - 0.9, z0), (x0, z1 - 0.9), (x1 - 0.9, z1 - 0.9)))]


def street_lamp():
    return [("stem", [7, 0, 7], [9, 2.4, 9], fluted, None), ("cup", [6, 1.6, 6], [10, 3, 10], cast, None), ("tray", [4.6, 3, 4.6], [11.4, 3.9, 11.4], cast, None),
            ("glass", [5.2, 3.9, 5.2], [10.8, 11, 10.8], pane, None), *cage(4.8, 3.9, 4.8, 11.2, 11, 11.2, cast),
            ("eave", [3.9, 11, 3.9], [12.1, 12, 12.1], cast, None), ("roof_a", [4.9, 12, 4.9], [11.1, 13.1, 11.1], cast, None), ("roof_b", [6.1, 13.1, 6.1], [9.9, 14.2, 9.9], cast, None),
            ("knob", [7.3, 14.2, 7.3], [8.7, 15.8, 8.7], solid(*bm.BRASS), None)]


def street_post():
    return [("shaft", [7, 0, 7], [9, 16, 9], fluted, None), ("ring", [6.5, 12.6, 6.5], [9.5, 13.6, 9.5], cast, None)]


def street_post_base():
    return [("plinth", [4, 0, 4], [12, 2.4, 12], cast, None), ("step", [5, 2.4, 5], [11, 5, 11], cast, None), ("neck", [6, 5, 6], [10, 10, 10], fluted, None),
            ("collar", [5.6, 10, 5.6], [10.4, 11, 10.4], cast, None), ("shaft", [7, 11, 7], [9, 16, 9], fluted, None)]


def path_lamp():
    hood = lambda face, f, c: ca.planks(f, base=[DARK, OAK[0], DEEP])
    return [("stem", [6.8, 0, 6.8], [9.2, 2, 9.2], post, None), ("tray", [4.4, 2, 4.4], [11.6, 3.2, 11.6], board, None), ("glass", [5.4, 3.2, 5.4], [10.6, 9.6, 10.6], pane, None),
            *cage(4.6, 3.2, 4.6, 11.4, 9.6, 11.4, post), ("roof_a", [3.2, 9.6, 3.2], [12.8, 10.9, 12.8], hood, None), ("roof_b", [4.8, 10.9, 4.8], [11.2, 12.2, 11.2], hood, None),
            ("roof_c", [6.4, 12.2, 6.4], [9.6, 13.5, 9.6], hood, None)]


def path_post():
    return [("shaft", [6.6, 0, 6.6], [9.4, 16, 9.4], post, None)]


def path_post_base():
    return [("shaft", [6.6, 0, 6.6], [9.4, 16, 9.4], post, None), ("foot_a", [3.6, 0, 6.9], [12.4, 2.2, 9.1], post, None), ("foot_b", [6.9, 0, 3.6], [9.1, 2.2, 12.4], post, None),
            ("band", [6.2, 3, 6.2], [9.8, 4, 9.8], solid(*bm.IRON), None)]


def bench():
    tilt = {"angle": -22.5, "axis": "x", "origin": [8, 8, 12]}
    cubes = [(f"seat_{i}", [0, 7, 3 + i * 3], [16, 8, 5.4 + i * 3], board, None) for i in range(3)]
    cubes += [(f"back_{i}", [0, 9.4 + i * 3.3, 11.6], [16, 11.9 + i * 3.3, 12.4], board, tilt) for i in range(2)]
    for i, x in enumerate((1.4, 13.2)):
        cubes += [(f"leg_f{i}", [x, 0, 3.4], [x + 1.4, 7, 4.8], cast, None), (f"leg_b{i}", [x, 0, 10.2], [x + 1.4, 7, 11.6], cast, None), (f"rail{i}", [x, 6, 3.4], [x + 1.4, 7, 12], cast, None),
                  (f"arm{i}", [x, 10.4, 3.6], [x + 1.4, 11.3, 12], cast, None), (f"arm_p{i}", [x + 0.2, 8, 3.8], [x + 1.2, 10.4, 4.8], cast, None), (f"stay{i}", [x, 7, 12.2], [x + 1.4, 15.6, 13], cast, tilt)]
    return cubes


def planter():
    def tub(face, f, c):
        f.noise(STONE)
        if face not in ("up", "down"):
            f.bevel(0, 0, f.w, f.h, (164, 164, 160), (98, 98, 98))
            if f.w > 8 and f.h > 5: f.sunk(2, 2, f.w - 2, f.h - 2, (158, 158, 154), (104, 104, 104))
    soil = lambda face, f, c: f.noise([(84, 60, 40), (74, 52, 34)])
    leaf = lambda face, f, c: f.noise(GREEN)
    cubes = [("foot", [2.5, 0, 2.5], [13.5, 1, 13.5], tub, None), ("tub", [1.5, 1, 1.5], [14.5, 8.5, 14.5], tub, None), ("rim_n", [0.9, 8, 0.9], [15.1, 9.6, 2.7], tub, None), ("rim_s", [0.9, 8, 13.3], [15.1, 9.6, 15.1], tub, None),
             ("rim_w", [0.9, 8, 2.7], [2.7, 9.6, 13.3], tub, None), ("rim_e", [13.3, 8, 2.7], [15.1, 9.6, 13.3], tub, None), ("soil", [2.7, 8.4, 2.7], [13.3, 8.9, 13.3], soil, None),
             ("bush", [3.6, 8.9, 3.6], [12.4, 12.2, 12.4], leaf, None), ("bush_b", [5.4, 12.2, 5], [11, 14, 10.6], leaf, None)]
    tints = [(212, 72, 78), (238, 196, 84), (236, 232, 226), (190, 96, 168)]
    for i, (x, y, z) in enumerate(((3, 11.4, 4), (11.2, 11.2, 5.4), (4.6, 11.8, 10.8), (10.2, 13.2, 9), (6, 13.6, 5.2), (8.4, 11.8, 2.9), (2.9, 10.4, 8.2), (11.6, 10.6, 11))):
        t = tints[i % 4]
        cubes.append((f"bloom_{i}", [x, y, z], [x + 1.7, y + 1.4, z + 1.7], solid(t, tuple(min(255, v + 18) for v in t)), None))
    return cubes


def signpost():
    return [("shaft", [7, 0, 7], [9, 16, 9], fluted, None), ("arm_x", [0, 9.6, 7.4], [16, 10.8, 8.6], cast, None), ("arm_z", [7.4, 9.6, 0], [8.6, 10.8, 16], cast, None),
            ("cap", [6.4, 14.6, 6.4], [9.6, 16, 9.6], cast, None), ("knob", [7.2, 16, 7.2], [8.8, 17.6, 8.8], solid(*bm.BRASS), None)]


MODELS = {"street_lamp": (street_lamp, 4401, "tray"), "street_post": (street_post, 4402, "shaft"), "street_post_base": (street_post_base, 4403, "plinth"), "path_lamp": (path_lamp, 4404, "tray"),
          "path_post": (path_post, 4405, "shaft"), "path_post_base": (path_post_base, 4406, "shaft"), "street_bench": (bench, 4407, "seat_0"), "street_planter": (planter, 4408, "tub"), "signpost": (signpost, 4409, "shaft")}


def drain():
    """Kanál v dlažbe: kamenný rám a liatinová mreža."""
    import random
    f = bm.Face(16, 16, random.Random(4410))
    f.noise(STONE); f.bevel(0, 0, 16, 16, (160, 160, 156), (104, 104, 104))
    f.rect(2, 2, 14, 14, CAST_LOW)
    for x in range(3, 13, 2):
        for y in range(3, 13): f.put(x, y, CAST[1] if y % 9 else CAST_HI)
    for x in range(3, 13):
        for y in (3, 8, 12): f.put(x, y, CAST_HI)
    return f.img


def loot(name):
    dump(DATA / f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
         "entries": [{"type": "minecraft:item", "name": f"realms_civilization:{name}"}], "rolls": 1.0}], "random_sequence": f"realms_civilization:blocks/{name}"})


def main():
    for name, (fn, seed, part) in MODELS.items():
        cubes = fn(); atlas, uvs = bm.bake(cubes, 128, seed)
        atlas.save(ASSETS / f"textures/block/{name}.png")
        ca.particle(atlas, uvs, part, "north").save(ASSETS / f"textures/block/{name}_particle.png")
        model = ca.java_model(cubes, uvs, 128, name)
        for e in model["elements"]:
            if e["name"] == "glass": e["light_emission"] = 15                 # sklo svieti aj v noci
        dump(ASSETS / f"models/block/{name}.json", model)
        if name.endswith("_base"): continue
        dump(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"realms_civilization:block/{name}"}})
        loot(name)
    m = lambda n, y=0: dict(model=f"realms_civilization:block/{n}", **({"y": y} if y else {}))
    for n in ("street_lamp", "path_lamp", "signpost"): dump(ASSETS / f"blockstates/{n}.json", {"variants": {"": m(n)}})
    for n in ("street_post", "path_post"): dump(ASSETS / f"blockstates/{n}.json", {"variants": {"base=false": m(n), "base=true": m(n + "_base")}})
    for n in ("street_bench", "street_planter"): dump(ASSETS / f"blockstates/{n}.json", {"variants": {f"facing={d}": m(n, r) for d, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    drain().save(ASSETS / "textures/block/street_drain.png")
    dump(ASSETS / "models/block/street_drain.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {"top": "realms_civilization:block/street_drain", "side": "minecraft:block/polished_andesite", "bottom": "minecraft:block/polished_andesite"}})
    dump(ASSETS / "blockstates/street_drain.json", {"variants": {"": m("street_drain")}})
    dump(ASSETS / "items/street_drain.json", {"model": {"type": "minecraft:model", "model": "realms_civilization:block/street_drain"}})
    loot("street_drain")
    I, N, S, P, T = "minecraft:iron_ingot", "minecraft:iron_nugget", "minecraft:stick", "#minecraft:planks", "minecraft:torch"
    c2.recipe("street_lamp", ["NIN", "GTG", "NIN"], {"N": N, "I": I, "G": "minecraft:glass_pane", "T": T}, I)
    c2.recipe("street_post", ["N", "I", "N"], {"N": N, "I": I}, I)
    c2.recipe("path_lamp", ["PPP", "STS", " P "], {"P": P, "S": S, "T": T}, T)
    c2.recipe("path_post", ["S", "P", "S"], {"P": P, "S": S}, S)
    c2.recipe("street_bench", ["P  ", "PPP", "N N"], {"P": P, "N": N}, N)
    c2.recipe("street_planter", ["F F", "CDC", "CCC"], {"F": "#minecraft:small_flowers", "C": "minecraft:cobblestone", "D": "minecraft:dirt"}, "minecraft:cobblestone")
    c2.recipe("signpost", [" N ", "SIS", " I "], {"N": N, "S": S, "I": I}, I)
    c2.recipe("street_drain", ["NNN", "NAN", "NNN"], {"N": N, "A": "minecraft:polished_andesite"}, N)
    for tool, names in (("axe", ("path_lamp", "path_post", "street_bench")), ("pickaxe", ("street_lamp", "street_post", "street_planter", "signpost", "street_drain"))):
        p = RES / f"data/minecraft/tags/block/mineable/{tool}.json"
        old = json.loads(p.read_text())["values"]
        dump(p, {"values": old + [v for v in (f"realms_civilization:{n}" for n in names) if v not in old]})


if __name__ == "__main__": main()
