#!/usr/bin/env python3
"""Civilization C6: modely, textúry a recepty mestskej pokladne, katastrálnej knihy a trhového pultu.

Použitie: python3 tools/art/civ/bloky_c6.py   (deterministické, žiadne cudzie aktíva; spúšťať po bloky_c5.py)
"""
import json, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
import bloky_c5 as c5
from bloky_c2 import ca, bm, ASSETS, DATA, RES, post, board, solid, dump

PAPER = [(232, 220, 188), (224, 210, 176), (240, 230, 202)]
GREEN = [(72, 104, 74), (82, 116, 84), (62, 92, 64)]
RED, CREAM = [(150, 44, 38), (162, 52, 44)], [(236, 226, 204), (228, 216, 192)]


def note(face, f, c):
    """Zväzok bankoviek: papierový rad so zelenou páskou."""
    f.noise(PAPER)
    if face in ("up", "down") or f.h > 1:
        for x in range(f.w): f.put(x, f.h // 2, (96, 128, 92))


def panel(face, f, c):
    board(face, f, c)
    if face == "north" and f.w > 6 and f.h > 5:
        for a in range(0, f.w - 5, 7):
            for x in range(a + 1, a + 6): f.put(x, 1, bm.BRASS[0]); f.put(x, f.h - 2, bm.BRASS[0])
            for y in range(1, f.h - 1): f.put(a + 1, y, bm.BRASS[0]); f.put(a + 5, y, bm.BRASS[0])


def city_treasury():
    grille = [(f"bar_{i}", [x, 13, 4.4], [x + .7, 24, 5.1], solid(*bm.BRASS), None) for i, x in enumerate((1.4, 3.6, 5.8, 9.5, 11.7, 13.9))]
    safe = lambda face, f, c: (c5.iron(face, f, c), [f.put(x, y, bm.BRASS[0]) for x, y in ((3, 3), (4, 3), (3, 4), (4, 4))] if face == "west" and f.w > 5 else None)
    return [("body", [0, 0, 3], [16, 11, 15], panel, None), ("plinth", [0, 0, 2.4], [16, 1.6, 3], post, None), ("top", [0, 11, 1.6], [16, 13, 16], board, None),
            ("post_l", [0, 13, 4], [1.2, 25, 5.6], post, None), ("post_r", [14.8, 13, 4], [16, 25, 5.6], post, None), ("lintel", [0, 24, 3.6], [16, 27, 6], board, None), ("crest", [5.6, 26.4, 3.2], [10.4, 29.6, 4.4], solid(*bm.BRASS), None),
            *grille, ("rail", [1.2, 18.4, 4.3], [6.6, 19.2, 5.2], solid(*bm.BRASS), None), ("rail_b", [9.4, 18.4, 4.3], [14.8, 19.2, 5.2], solid(*bm.BRASS), None),
            ("safe", [9.6, 13, 8.4], [15.4, 20, 14.6], safe, None), ("safe_lid", [9.2, 20, 8], [15.8, 20.8, 15], c5.iron, None),
            *[(f"notes_{i}", [x, 13, z], [x + 3.4, 13 + h, z + 1.9], note, None) for i, (x, z, h) in enumerate(((1.4, 7, 2.2), (1.4, 9.4, 1.4), (5.2, 7.4, 1)))],
            ("book", [2, 13, 12], [7.4, 14, 15.4], solid(*RED), None), ("pages", [2.3, 14, 12.3], [7.1, 14.4, 15.1], solid(*PAPER), None)]


def cadastre_book():
    def sheet(face, f, c):
        f.noise(PAPER)
        if face != "up": return
        plots = ((1, 1, 4, 3, GREEN[0]), (6, 1, 9, 4, (190, 150, 84)), (1, 5, 3, 8, (150, 84, 66)), (5, 6, 9, 8, GREEN[1]))
        for x0, y0, x1, y1, col in plots:
            for x in range(x0, x1 + 1):
                for y in range(y0, y1 + 1):
                    if x < f.w and y < f.h: f.put(x, y, col if x0 < x < x1 and y0 < y < y1 else (92, 66, 42))
    return [("foot", [2, 0, 4], [14, 1.6, 13], board, None), ("column", [5.6, 1.6, 6.4], [10.4, 10, 11], post, None), ("collar", [4.6, 9.4, 5.6], [11.4, 10.6, 11.8], board, None),
            ("desk", [0, 10.6, 2], [16, 12, 15], board, None), ("edge", [0, 12, 1.4], [16, 13, 2.4], post, None),
            ("cover", [0.8, 12, 3], [15.2, 12.7, 14], solid(*RED), None), ("page_l", [1.4, 12.7, 3.6], [7.7, 13.7, 13.4], sheet, None), ("page_r", [8.3, 12.7, 3.6], [14.6, 13.7, 13.4], sheet, None), ("spine", [7.7, 12.7, 3.6], [8.3, 13.3, 13.4], solid(*PAPER), None),
            ("ribbon", [9.4, 13.7, 2.8], [10.2, 13.9, 13.6], solid(*bm.BRASS), None), ("compass", [11.6, 13.7, 4.4], [13.8, 14.5, 6.6], solid(*bm.BRASS), None),
            ("roll_a", [2.2, 2, 11], [3.6, 11, 12.4], solid(*PAPER), None), ("roll_b", [12.4, 2, 11], [13.8, 9.6, 12.4], solid(*PAPER), None)]


def market_stall():
    awning = [(f"awn_{i}", [i * 2 - .4 if i == 0 else i * 2, 28 - (0 if z else 1.6), z0], [i * 2 + (2.4 if i == 7 else 2), 29 - (0 if z else 1.6), z1], solid(*(RED if i % 2 else CREAM)), None)
              for i in range(8) for z, z0, z1 in ((0, -1, 6), (1, 6, 15))]
    crate = lambda *cols: (lambda face, f, c: f.noise([*cols]) if face == "up" else board(face, f, c))
    return [("body", [0, 0, 3], [16, 11, 14], board, None), ("top", [0, 11, 2], [16, 12.4, 15], post, None),
            ("post_a", [0, 12.4, 2.6], [1.4, 28, 4], post, None), ("post_b", [14.6, 12.4, 2.6], [16, 28, 4], post, None), ("post_c", [0, 12.4, 13], [1.4, 28, 14.4], post, None), ("post_d", [14.6, 12.4, 13], [16, 28, 14.4], post, None), *awning,
            ("fringe", [0, 25, -1], [16, 27, -.4], solid(*RED, *CREAM), None),
            ("crate_a", [1.8, 12.4, 3.4], [6.2, 15.4, 8], crate((196, 62, 50), (178, 50, 42), (214, 86, 60)), None), ("crate_b", [6.8, 12.4, 3.4], [11, 15.4, 8], crate((214, 168, 74), (228, 186, 92), (196, 148, 60)), None),
            ("cloth", [11.6, 12.4, 4], [14.4, 14.6, 8], solid((70, 92, 132), (82, 106, 148)), None), ("scale_p", [7.6, 12.4, 10.4], [8.4, 19, 11.2], solid(*bm.BRASS), None), ("scale_b", [4, 18.6, 10.5], [12, 19.4, 11.1], solid(*bm.BRASS), None),
            ("pan_l", [2.8, 14.6, 9.2], [6, 15.3, 12.4], solid(*bm.BRASS), None), ("pan_r", [10, 15.6, 9.2], [13.2, 16.3, 12.4], solid(*bm.BRASS), None), ("str_l", [4.2, 15.3, 10.6], [4.6, 18.6, 11], c5.iron, None), ("str_r", [11.4, 16.3, 10.6], [11.8, 18.6, 11], c5.iron, None)]


MODELS = {"city_treasury": (city_treasury, 4601, "top"), "cadastre_book": (cadastre_book, 4602, "desk"), "market_stall": (market_stall, 4603, "body")}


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
    P, I = "#minecraft:planks", "minecraft:iron_ingot"
    c2.recipe("city_treasury", ["III", "PBP", "PPP"], {"I": I, "P": P, "B": "minecraft:book"}, I)
    c2.recipe("cadastre_book", [" B ", "PMP", " P "], {"B": "minecraft:book", "P": P, "M": "minecraft:paper"}, "minecraft:book")
    c2.recipe("market_stall", ["WWW", "S S", "PPP"], {"W": "#minecraft:wool", "S": "minecraft:stick", "P": P}, "minecraft:stick")
    p = RES / "data/minecraft/tags/block/mineable/axe.json"
    v = json.loads(p.read_text())["values"]
    dump(p, {"values": v + [f"realms_civilization:{n}" for n in MODELS if f"realms_civilization:{n}" not in v]})


if __name__ == "__main__": main()
