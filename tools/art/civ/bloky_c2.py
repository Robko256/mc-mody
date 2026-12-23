#!/usr/bin/env python3
"""Civilization C2: modely, textúry, recepty a texty nových blokov (rysovacia doska, regál, kniha domácností, tabuľa stavby, stavebný plán).

Použitie: python3 tools/art/civ/bloky_c2.py   (deterministické, žiadne cudzie aktíva; farby a maľovanie z civ_assets.py)
Recepty na 108 blokov miest `city_*` sú pre kamenárske rezacie zariadenie, aby hráč vedel k mestu ladiť aj vlastné stavby.
"""
import json, random, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import civ_assets as ca
import bank_models as bm

ROOT = Path(__file__).resolve().parents[3]
RES = ROOT / "civilization/src/main/resources"
ASSETS, DATA = RES / "assets/realms_civilization", RES / "data/realms_civilization"
OAK, HI, DARK, DEEP = ca.OAK, ca.OAK_HI, ca.OAK_DARK, ca.OAK_DEEP
SPRUCE = [(82, 60, 38), (90, 66, 42), (74, 53, 33)]
BLUEPRINT = [(48, 78, 118), (52, 84, 126), (44, 72, 110)]
LINE = (206, 222, 236)


def post(face, f, c):
    ca.planks(f, vertical=face not in ("up", "down"), base=[DARK, OAK[0], OAK[1]])
    if f.h > 4 and face not in ("up", "down"):
        f.put(0, 0, HI); f.put(f.w - 1, f.h - 1, DEEP)


def board(face, f, c):
    ca.planks(f, base=[OAK[1], OAK[2], HI] if face == "up" else [OAK[0], OAK[1], DARK])
    if face not in ("up", "down"):
        for x in range(f.w): f.put(x, 0, HI)


def solid(*colors):
    return lambda face, f, c: f.noise(list(colors))


def drafting_table():
    def drawing(face, f, c):
        if face not in ("up", "north"): return f.noise(BLUEPRINT)
        f.noise(BLUEPRINT)
        if face == "north": return
        # nákres domu: štít, steny, dvere, okná, kóty
        x0, x1, y1 = 2, 9, f.h - 2
        for x in range(x0, x1 + 1): f.put(x, y1, LINE); f.put(x, 4, LINE)
        for y in range(4, y1 + 1): f.put(x0, y, LINE); f.put(x1, y, LINE)
        for i in range(4): f.put(x0 + i, 4 - i, LINE); f.put(x1 - i, 4 - i, LINE)
        for y in range(6, y1): f.put(5, y, LINE); f.put(6, y, LINE)
        f.put(3, 6, LINE); f.put(8, 6, LINE)
        for y in range(2, y1 + 1, 2): f.put(f.w - 1, y, LINE)

    def cabinet(face, f, c):
        ca.planks(f, vertical=True)
        if face == "north":
            f.sunk(0, 0, f.w, f.h, HI, DEEP); f.put(f.w // 2, 2, bm.BRASS_HI); f.put(f.w // 2, f.h - 3, bm.BRASS_HI)
            for x in range(f.w): f.put(x, f.h // 2, DEEP)

    def roll(face, f, c):
        f.noise(bm.PARCH)
        if face in ("east", "west"):
            f.put(f.w // 2, f.h // 2, bm.INK)
        else:
            for y in range(f.h): f.put(f.w // 3, y, bm.RED_WAX)

    tilt = {"angle": -22.5, "axis": "x", "origin": [8, 12, 8]}
    return [
        ("leg_a", [1, 0, 1.5], [3, 11, 3.5], post, None), ("leg_b", [13, 0, 1.5], [15, 11, 3.5], post, None),
        ("cab_a", [1, 0, 9], [6, 11, 15], cabinet, None), ("cab_b", [10, 0, 9], [15, 11, 15], cabinet, None),
        ("beam", [3, 8, 2], [13, 10, 3], board, None), ("shelf", [6, 3, 9.5], [10, 4, 14.5], board, None),
        ("roll_a", [6.2, 4, 10], [9.8, 5.5, 11.5], roll, None), ("roll_b", [6.2, 4, 12], [9.8, 5.5, 13.5], roll, None),
        ("top", [0, 11, 0.5], [16, 12, 15.5], board, None),
        ("easel", [0.5, 13, 1.5], [15.5, 14, 14.5], board, tilt), ("drawing", [2, 14, 2.5], [13, 14.2, 13], drawing, tilt),
        ("ruler", [3, 14.2, 3.2], [12, 14.5, 4.2], solid(*bm.BRASS), tilt), ("lip", [0.5, 14, 1.5], [15.5, 14.6, 2.1], solid(HI, OAK[2]), tilt),
        ("ink", [13.6, 14, 10.5], [15, 15.2, 11.9], solid(bm.IRON_DARK, (30, 34, 52)), tilt),
        ("prop", [7, 12, 11], [9, 15.5, 12], post, None),
    ]


def storage_shelf():
    def plank(face, f, c):
        board(face, f, c)
        if face not in ("up", "down"): f.put(1, 0, bm.IRON[2]); f.put(f.w - 2, 0, bm.IRON[2])
    cubes = [(f"post_{i}", [x, 0, z], [x + 1.5, 16, z + 1.5], post, None) for i, (x, z) in enumerate(((0, 0), (14.5, 0), (0, 14.5), (14.5, 14.5)))]
    for i, y in enumerate((1, 8, 15)): cubes.append((f"board_{i}", [0.25, y, 0.25], [15.75, y + 1, 15.75], plank, None))
    for i, z in enumerate((0.3, 15.2)): cubes.append((f"rail_{i}", [1.5, 12.4, z], [14.5, 13.2, z + 0.5], solid(*bm.IRON), None))
    return cubes


def home_book():
    def cover(face, f, c): f.noise([(44, 74, 60), (50, 84, 68), (40, 66, 54)])
    def pages(face, f, c):
        f.noise(bm.PARCH)
        if face == "up":
            for y in range(1, f.h - 1, 2):
                for x in range(1, f.w - 1):
                    if (x + y) % 5: f.put(x, y, (112, 90, 66))
            f.put(1, 1, bm.RED_WAX)
    def key(face, f, c): f.noise([bm.BRASS[2], bm.BRASS_HI, bm.BRASS[1]])
    def front(face, f, c):
        ca.planks(f, vertical=True)
        if face in ("north", "south", "east", "west"):
            f.sunk(0, 0, f.w, f.h, HI, DEEP)
            cx = f.w // 2                                        # domček so strieškou
            for i in range(3):
                for x in range(cx - i, cx + i + 1): f.put(x, 3 + i, (142, 60, 42))
            f.rect(cx - 2, 6, cx + 3, 9, bm.PARCH[0]); f.put(cx, 7, DEEP); f.put(cx, 8, DEEP)
    tilt = {"angle": -22.5, "axis": "x", "origin": [8, 11, 8]}
    return [
        ("foot", [2, 0, 2], [14, 1.5, 14], board, None), ("column", [4, 1.5, 4], [12, 10, 12], front, None), ("collar", [3, 9, 3], [13, 10.2, 13], board, None),
        ("desk", [1.5, 10.5, 1.5], [14.5, 11.5, 14.5], board, tilt), ("lip", [1.5, 11.5, 1.5], [14.5, 12.3, 2.3], solid(HI, OAK[2]), tilt),
        ("cover", [2.5, 11.5, 3], [13.5, 12, 12.5], cover, tilt), ("page_l", [3, 12, 3.5], [7.8, 12.9, 12], pages, tilt), ("page_r", [8.2, 12, 3.5], [13, 12.9, 12], pages, tilt),
        ("ribbon", [7.6, 12.8, 2], [8.4, 13, 12], solid(bm.RED_WAX, (120, 30, 34)), tilt), ("key", [3.5, 11.5, 12.9], [7, 12.1, 13.9], key, tilt),
    ]


def site_board():
    def sheet(face, f, c):
        f.noise([bm.PARCH[0], bm.PARCH[2], bm.PARCH[0]])
        if face == "north":
            f.bevel(0, 0, f.w, f.h, bm.PARCH[2], bm.PARCH_DARK)
            for x, y in ((0, 0), (f.w - 1, 0), (0, f.h - 1), (f.w - 1, f.h - 1)): f.put(x, y, bm.IRON_DARK)
    def roof(face, f, c): f.noise([(142, 74, 48), (154, 82, 54), (128, 64, 42)])
    return [
        ("post_l", [-3, 0, 7], [-1, 25, 9], post, None), ("post_r", [17, 0, 7], [19, 25, 9], post, None),
        ("back", [-1, 8, 7.3], [17, 24, 8.7], board, None), ("back_l", [-3.5, 8.5, 6.8], [19.5, 9.5, 9.2], board, None), ("back_t", [-3.5, 23, 6.8], [19.5, 24, 9.2], board, None),
        ("sheet", [-2.7, 9.6, 6.3], [18.7, 22.9, 6.9], sheet, None),
        ("roof_a", [-4, 24.6, 4.8], [20, 25.6, 8.6], roof, {"angle": 22.5, "axis": "x", "origin": [8, 25, 8]}), ("roof_b", [-4, 24.6, 7.4], [20, 25.6, 11.2], roof, {"angle": -22.5, "axis": "x", "origin": [8, 25, 8]}),
        ("stake_l", [-4, 0, 6], [-3, 3, 7], post, None), ("stake_r", [19, 0, 6], [20, 3, 7], post, None),
    ]


MODELS = {"drafting_table": (drafting_table, 4201, "top"), "storage_shelf": (storage_shelf, 4202, "board_0"), "home_book": (home_book, 4203, "column"), "site_board": (site_board, 4204, "back")}


def plan_item():
    rng = random.Random(4205); f = bm.Face(16, 16, rng)
    for y in range(3, 13):
        for x in range(2, 14): f.put(x, y, BLUEPRINT[rng.randint(0, 2)])
    for x in range(2, 14): f.put(x, 3, (78, 116, 162)); f.put(x, 12, (32, 54, 86))
    for y in range(2, 14):                                       # zrolované okraje
        for x, c in ((1, bm.PARCH[0]), (2, bm.PARCH_DARK), (13, bm.PARCH[2]), (14, bm.PARCH_DARK)): f.put(x, y, c)
    for x in range(5, 11): f.put(x, 11, LINE)
    for y in range(7, 12): f.put(5, y, LINE); f.put(10, y, LINE)
    for i in range(3): f.put(5 + i, 7 - i, LINE); f.put(10 - i, 7 - i, LINE)
    f.put(7, 10, LINE); f.put(8, 10, LINE); f.put(7, 9, LINE); f.put(8, 9, LINE)
    return f.img


def dump(p, o):
    p.parent.mkdir(parents=True, exist_ok=True); p.write_text(json.dumps(o, indent=2, ensure_ascii=False) + "\n", "utf-8")


def recipe(name, pattern, key, unlock):
    dump(DATA / f"recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "key": key, "pattern": pattern, "result": {"id": f"realms_civilization:{name}"}})
    dump(DATA / f"advancement/recipes/{name}.json", {"parent": "minecraft:recipes/root", "criteria": {
        "has_item": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": unlock}]}},
        "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipe": f"realms_civilization:{name}"}}},
        "requirements": [["has_the_recipe", "has_item"]], "rewards": {"recipes": [f"realms_civilization:{name}"]}})


def cutting():
    """city_*: kvádre z kameňa, škridla a omietka z tehál, hrazdenie, okenice a dvere z dreva, sklo zo skla."""
    for p in sorted((ROOT / "economy/src/main/resources/data/realms_economy/loot_table/blocks").glob("city_*.json")):
        n = p.stem
        part = n.split("_", 2)[2]
        src, count = ("minecraft:glass", 2 if part.endswith("pane") else 1) if "glass" in part else ("minecraft:bricks", 1) if part.startswith(("tile", "plaster")) \
            else ("minecraft:stone_bricks", 1) if part.startswith("ashlar") else ("#minecraft:logs", 2)
        if part.endswith("_slab"): count = 2
        dump(DATA / f"recipe/cutting/{n}.json", {"type": "minecraft:stonecutting", "ingredient": src, "result": {"id": f"realms_economy:{n}", "count": count}})


def main():
    for name, (cubes_fn, seed, part) in MODELS.items():
        cubes = cubes_fn(); atlas, uvs = bm.bake(cubes, 128, seed)
        tex = ASSETS / f"textures/block/{name}.png"; atlas.save(tex)
        ca.particle(atlas, uvs, part, "north" if name != "storage_shelf" else "up").save(ASSETS / f"textures/block/{name}_particle.png")
        dump(ASSETS / f"models/block/{name}.json", ca.java_model(cubes, uvs, 128, name))
        model = f"realms_civilization:block/{name}"
        dump(ASSETS / f"blockstates/{name}.json", {"variants": {"": {"model": model}} if name == "storage_shelf" else
             {f"facing={d}": dict(model=model, **({"y": r} if r else {})) for d, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
        if name == "site_board": continue
        dump(ASSETS / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": model}})
        dump(DATA / f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
             "entries": [{"type": "minecraft:item", "name": f"realms_civilization:{name}"}], "rolls": 1.0}], "random_sequence": f"realms_civilization:blocks/{name}"})
    plan_item().save(ASSETS / "textures/item/building_plan.png")
    dump(ASSETS / "models/item/building_plan.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": "realms_civilization:item/building_plan"}})
    dump(ASSETS / "items/building_plan.json", {"model": {"type": "minecraft:model", "model": "realms_civilization:item/building_plan"}})
    recipe("drafting_table", ["LFL", "PPP", "P P"], {"L": "minecraft:lapis_lazuli", "F": "minecraft:paper", "P": "#minecraft:planks"}, "minecraft:paper")
    recipe("storage_shelf", ["SPS", "SPS", "SPS"], {"S": "minecraft:stick", "P": "#minecraft:planks"}, "realms_civilization:warehouse")
    recipe("home_book", [" B ", "SSS", " P "], {"B": "minecraft:book", "S": "#minecraft:wooden_slabs", "P": "#minecraft:planks"}, "minecraft:book")
    cutting()
    dump(RES / "data/minecraft/tags/block/mineable/axe.json", {"values": [f"realms_civilization:{n}" for n in ("town_hall", "warehouse", *MODELS)]})


if __name__ == "__main__": main()
