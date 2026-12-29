#!/usr/bin/env python3
"""Veci z príbehu pekárky Etely (docs/civilization/41): prestretý tanier, nízka stolička, čiarky na stene, detská kresba, drevený koník a detská posteľ.

Použitie: python3 tools/art/civ/bloky_pribeh.py   (deterministické, žiadne cudzie aktíva)
"""
import json, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
from bloky_c2 import ca, bm, ASSETS, DATA, RES, dump

OAK, OAK_HI, OAK_DARK = [(160, 128, 78), (166, 133, 82), (154, 122, 74)], (196, 163, 108), (112, 86, 50)
CLAY, CLAY_HI = [(226, 218, 198), (220, 211, 190)], (244, 238, 222)
BLUE, BLUE_HI = [(62, 92, 148), (58, 86, 140)], (96, 126, 178)
LINEN, RED = [(238, 232, 218), (232, 225, 209)], [(150, 48, 44), (142, 44, 42)]
SOUP, BREAD, PAPER, INK = [(190, 120, 52), (180, 110, 46)], [(196, 140, 74), (184, 128, 64)], [(236, 226, 200), (232, 221, 193)], (44, 40, 48)


def plain(tones, hi=None, dark=None):
    """Pokojná plocha: vodorovné vlákna v dvoch blízkych tónoch, svetlá horná a tmavá spodná hrana."""
    def fn(face, f, c):
        for y in range(f.h):
            t = tones[y // 2 % len(tones)]
            for x in range(f.w): f.put(x, y, t)
        if face not in ("up", "down") and f.h > 2:
            if hi: [f.put(x, 0, hi) for x in range(f.w)]
            if dark: [f.put(x, f.h - 1, dark) for x in range(f.w)]
    return fn


wood, clay, linen, red, blue = plain(OAK, OAK_HI, OAK_DARK), plain(CLAY, CLAY_HI), plain(LINEN), plain(RED), plain(BLUE, BLUE_HI)


def setting(full):
    """Leží na stole, preto je o bod nižšie než vlastná bunka."""
    out = [("plate", [4, -1, 5], [12, -.4, 13], clay, None), ("rim_n", [3.4, -.6, 4.4], [12.6, 0, 5.4], clay, None), ("rim_s", [3.4, -.6, 12.6], [12.6, 0, 13.6], clay, None),
           ("rim_w", [3.4, -.6, 5.4], [4.4, 0, 12.6], clay, None), ("rim_e", [11.6, -.6, 5.4], [12.6, 0, 12.6], clay, None),
           ("spoon", [13.6, -1, 6], [14.4, -.6, 13], plain([(150, 152, 160)]), None), ("spoon_b", [13.2, -1, 4.4], [14.8, -.5, 6.4], plain([(172, 174, 182)]), None),
           ("cup", [1, -1, 1.4], [4, 2.4, 4.4], blue, None)]
    if full: out += [("soup", [4.4, -.6, 5.4], [11.6, -.2, 12.6], plain(SOUP), None), ("bread", [7, -1, 1], [13, 1.2, 4], plain(BREAD, (220, 170, 100)), None)]
    return out


def low_chair():
    legs = [(f"leg_{i}", [x, 0, z], [x + 1.6, 4, z + 1.6], wood, None) for i, (x, z) in enumerate(((4, 4), (10.4, 4), (4, 10.4), (10.4, 10.4)))]
    return [*legs, ("seat", [3.6, 4, 3.6], [12.4, 5.4, 12.4], wood, None), ("pillow", [4.4, 5.4, 4], [11.6, 6.4, 10.4], red, None), ("post_l", [4, 5.4, 10.8], [5.4, 12, 12.2], wood, None), ("post_r", [10.6, 5.4, 10.8], [12, 12, 12.2], wood, None),
            ("back", [4, 9, 11], [12, 12.4, 12], wood, None)]


def height_marks():
    """Lata na stene: šesť zárezov, posledný je červený."""
    def board(face, f, c):
        wood(face, f, c)
        if face != "north": return
        for i, y in enumerate((20, 17, 14, 11, 9, 6)):
            for x in range(1, 5 if i < 5 else 6): f.put(x, y, OAK_DARK if i < 5 else (166, 40, 40))
    return [("board", [5, 0, 15], [11, 24, 16], board, None)]


def child_drawing():
    """Mama v červenom, chlapec v modrej posteli a pri nej niekto vysoký a čierny, čo nemá tvár."""
    def sheet(face, f, c):
        plain(PAPER)(face, f, c)
        if face != "north": return
        for x0, y0, x1, y1, t in ((1, 10, 7, 12, BLUE[0]), (1, 9, 3, 10, LINEN[0]), (2, 8, 3, 9, (214, 160, 120)), (4, 6, 6, 10, RED[0]), (4, 4, 6, 6, (214, 160, 120)), (4, 3, 6, 4, (110, 70, 40)),
                                  (9, 4, 13, 13, INK), (10, 2, 12, 4, INK), (10, 1, 12, 3, (250, 248, 240)), (8, 6, 9, 9, INK), (7, 8, 8, 9, INK)):
            for x in range(x0, x1):
                for y in range(y0, y1): f.put(x, y, t)
        for x in range(1, 13): f.put(x, 13, (150, 120, 80))
    return [("sheet", [1, 1, 15.5], [15, 15, 16], sheet, None), ("pin_l", [2, 14, 15], [3, 15, 15.6], red, None), ("pin_r", [13, 14, 15], [14, 15, 15.6], red, None)]


def wooden_horse():
    return [("rock_l", [4.6, 0, 1], [6, 1.6, 15], wood, None), ("rock_r", [10, 0, 1], [11.4, 1.6, 15], wood, None), *[(f"leg_{i}", [x, 1.6, z], [x + 1.4, 6.4, z + 1.6], wood, None) for i, (x, z) in enumerate(((4.8, 3), (9.8, 3), (4.8, 11), (9.8, 11)))],
            ("body", [5, 6, 3], [11, 10, 13], wood, None), ("saddle", [4.7, 9.4, 6], [11.3, 10.6, 10], red, None), ("neck", [6.4, 9, 1.4], [9.6, 14, 4.4], wood, None), ("head", [6, 12.4, -1.6], [10, 15.6, 3.6], wood, None),
            ("mane", [7.4, 11, 4], [8.6, 16, 5.2], plain([INK]), None), ("bar", [3.6, 12.6, 2], [12.4, 13.4, 2.8], plain([OAK_DARK]), None), ("tail", [7.4, 5, 13], [8.6, 9.4, 14.2], plain([INK]), None)]


def child_bed():
    """Krátka posteľ na bunku a pol; hlava je pri zadnej strane."""
    return [("frame", [1, 2, -9], [15, 5, 15], wood, None), *[(f"leg_{i}", [x, 0, z], [x + 2, 2, z + 2], wood, None) for i, (x, z) in enumerate(((1, -9), (13, -9), (1, 13), (13, 13)))], ("head", [1, 5, 14.6], [15, 13, 16], wood, None), ("foot", [1, 5, -10], [15, 8.4, -9], wood, None),
            ("sheet", [1.6, 5, -8.8], [14.4, 7, 14.4], linen, None), ("cover", [1.2, 5, -8.9], [14.8, 7.8, 6], blue, None), ("fold", [1.2, 7, 6], [14.8, 8, 7.6], linen, None), ("pillow", [4, 7, 9], [12, 8.8, 13.6], linen, None)]


MODELS = {"place_setting": (lambda: setting(False), 6101, "plate"), "place_setting_full": (lambda: setting(True), 6102, "plate"), "low_chair": (low_chair, 6103, "seat"), "height_marks": (height_marks, 6104, "board"),
          "child_drawing": (child_drawing, 6105, "sheet"), "wooden_horse": (wooden_horse, 6106, "body"), "child_bed": (child_bed, 6107, "cover")}
NAMES = {"place_setting": ("Prestretý tanier", "Place Setting"), "low_chair": ("Nízka stolička", "Low Chair"), "height_marks": ("Čiarky na stene", "Height Marks"), "child_drawing": ("Detská kresba", "Child's Drawing"),
         "wooden_horse": ("Drevený koník", "Wooden Horse"), "child_bed": ("Detská posteľ", "Child's Bed")}


def main():
    turns = (("north", 0), ("east", 90), ("south", 180), ("west", 270))
    for name, (fn, seed, part) in MODELS.items():
        cubes = fn(); atlas, uvs = bm.bake(cubes, 128, seed)
        atlas.save(ASSETS / f"textures/block/{name}.png")
        ca.particle(atlas, uvs, part, "up" if part == "plate" else "north").save(ASSETS / f"textures/block/{name}_particle.png")
        dump(ASSETS / f"models/block/{name}.json", ca.java_model(cubes, uvs, 128, name))
        if name.endswith("_full"): continue
        def at(n, r): return dict(model=f"realms_civilization:block/{n}", **({"y": r} if r else {}))
        full = name == "place_setting"
        dump(ASSETS / f"blockstates/{name}.json", {"variants": {f"facing={d}" + (f",full={v}" if full else ""): at(name + ("_full" if v == "true" else ""), r) for d, r in turns for v in (("false", "true") if full else ("",))}})
        dump(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"realms_civilization:block/{name}" + ("_full" if full else "")}})
        dump(DATA / f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
             "entries": [{"type": "minecraft:item", "name": f"realms_civilization:{name}"}], "rolls": 1.0}], "random_sequence": f"realms_civilization:blocks/{name}"})
    p = RES / "data/minecraft/tags/block/mineable/axe.json"
    v = json.loads(p.read_text())["values"]
    dump(p, {"values": v + [f"realms_civilization:{n}" for n in NAMES if f"realms_civilization:{n}" not in v]})
    for i, code in enumerate(("sk_sk", "en_us")):
        p = ASSETS / f"lang/{code}.json"
        lang = json.loads(p.read_text())
        for n, t in NAMES.items(): lang[f"block.realms_civilization.{n}"] = t[i]
        p.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + "\n")


if __name__ == "__main__": main()
