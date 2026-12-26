#!/usr/bin/env python3
"""Stavebná sada kasína (docs/economy/59): tapety, obklad, rímsy, kazety, mramor, koberec, stĺpy, znaky, závesy a svietniky. Bez zelenej.
Textúry sú 16 × 16 ako v hre a pokojné: málo farieb, veľké plochy, zlato len ako linka (zakladateľ 26. 12.: „veľa detailov“). Použitie: python3 tools/art/kasino/steny.py [náhľad.png]"""
import json, sys
from pathlib import Path
from PIL import Image

RES = Path(__file__).resolve().parents[3] / "economy/src/main/resources/assets/realms_economy"
N = 16
h = lambda c: tuple(int(c[i:i + 2], 16) for i in (1, 3, 5))
GOLD = [h(c) for c in ("#6e4614", "#a06a20", "#d09a38", "#efc862", "#fff0b4")]
WINE, PLUM = [h(c) for c in ("#3c0a16", "#561020", "#6e1a2c", "#8c2a3c")], [h(c) for c in ("#1f1238", "#32205c", "#452c7c", "#5e40a2")]
WOOD, CREAM = [h(c) for c in ("#1c0f0a", "#2e1910", "#402418", "#553322")], [h(c) for c in ("#b8a888", "#d8cbb0", "#ece2cc", "#fbf5e6")]
INK, STONE = [h(c) for c in ("#100d16", "#1c1724", "#2a2336", "#443a54")], [h(c) for c in ("#c4b69a", "#dccfb4", "#eee4cd", "#faf4e4")]
SUIT = {"heart": ["..##.##..", ".#######.", "#########", "#########", "#########", ".#######.", "..#####..", "...###...", "....#...."],
        "spade": ["....#....", "...###...", "..#####..", ".#######.", "#########", "#########", ".##.#.##.", "....#....", "..#####.."],
        "diamond": ["....#....", "...###...", "..#####..", ".#######.", "#########", ".#######.", "..#####..", "...###...", "....#...."],
        "club": ["...###...", "...###...", ".#######.", "#########", "#########", ".##.#.##.", "....#....", "....#....", "..#####.."]}


def img(fn, n=N):
    im = Image.new("RGBA", (n, n))
    for y in range(n):
        for x in range(n):
            c = fn(x, y)
            if c is not None: im.putpixel((x, y), (*c, 255) if len(c) == 3 else c)
    return im


def line(y, *cs):
    """Vodorovné pásy zhora: farba prvého pásu, ktorý siaha pod y."""
    for end, c in cs:
        if y < end: return c


def tapestry(P):
    """Tapeta: široké pokojné pruhy dvoch blízkych odtieňov."""
    return lambda x, y: P[1] if x % 8 < 4 else tuple((a + b) // 2 for a, b in zip(P[1], P[2]))


def panel(P, W):
    """Drevený obklad: zlatá lišta, rám a jedna hladká výplň."""
    def f(x, y):
        if y < 1: return GOLD[2]
        if y == 15: return W[0]
        d = min(x, 15 - x, y - 1, 14 - y)
        return W[2] if d < 2 else (W[0] if x + y < 15 else W[3]) if d == 2 else P[2]
    return f


def cornice(P): return lambda x, y: line(y, (2, GOLD[3]), (3, GOLD[1]), (12, P[2]), (13, P[1]), (15, GOLD[2]), (16, GOLD[0]))


def coffer(P, W):
    """Strop: trám a hladké zapustené pole."""
    def f(x, y):
        d = min(x, y, 15 - x, 15 - y)
        return W[2] if d < 2 else (W[0] if x + y < 15 else W[3]) if d == 2 else P[0]
    return f


def marble(P):
    """Hladký kameň: špára, svetlá hrana, jeden odtieň."""
    return lambda x, y: P[1] if x == 15 or y == 15 else P[3] if x == 0 or y == 0 else P[2]


def inlay(P):
    """Zlatý pás okolo kolesa: hladká dlaždica."""
    return lambda x, y: P[1] if x == 15 or y == 15 else P[3] if x == 0 or y == 0 else P[2]


def runner(P, edge): return lambda x, y: P[0] if edge and x > 14 else GOLD[2] if edge and x > 12 else P[2] if (x + y) % 2 else tuple((a + b) // 2 for a, b in zip(P[1], P[2]))


def column(P): return lambda x, y: P[[1, 2, 3, 2][x % 4]]


def capital(P): return lambda x, y: line(y, (2, GOLD[3]), (4, GOLD[1]), (12, P[2]), (13, GOLD[1]), (15, GOLD[3]), (16, GOLD[1]))


def suit(name, P):
    rows = SUIT[name]
    def f(x, y):
        if min(x, y, 15 - x, 15 - y) == 0: return GOLD[2 if x + y < 15 else 1]
        X, Y = x - 3, y - 3
        return GOLD[3] if 0 <= X < 9 and 0 <= Y < 9 and rows[Y][X] == "#" else P[1]
    return f


def cloth(P, part):
    def f(x, y):
        c = P[[1, 2, 3, 1][x % 4]]
        if part == "top": return line(y, (1, GOLD[3]), (2, GOLD[1]), (8, P[3]), (9, GOLD[2]), (10, P[0]), (16, c))
        return GOLD[2] if part == "bottom" and y == 14 else c
    return f


CUBES = {"damask_wine": tapestry(WINE), "damask_plum": tapestry(PLUM), "panel_wine": panel(WINE, WOOD), "panel_plum": panel(PLUM, INK), "cornice_light": cornice(CREAM), "cornice_dark": cornice(INK),
         "coffer_wood": coffer(WINE, WOOD), "coffer_night": coffer(PLUM, INK), "tile_light": marble(STONE), "tile_dark": marble(INK),
         "tile_wine": marble(WINE), "tile_plum": marble(PLUM), "inlay": inlay(GOLD), **{f"suit_{s}": suit(s, INK) for s in SUIT}}
CLOTHS = {"wine": WINE, "plum": PLUM}
FACE = {"south": 0, "west": 90, "north": 180, "east": 270}


def box(a, b, tex, uv=None, faces="north south east west up down", **k):
    return {"from": a, "to": b, "faces": {f: {"texture": tex, **({"uv": uv} if uv else {})} for f in faces.split()}, **k}


def main():
    tx, md, st = RES / "textures/block/casino", RES / "models/block/casino", RES / "blockstates"
    dump = lambda p, o: p.write_text(json.dumps({**o, "texture_size": [16, 16]} if p.parent == md else o, separators=(",", ":")) + "\n")
    ref = lambda n: "realms_economy:block/casino/" + n
    sheet = {}
    def save(n, im): im.save(tx / f"{n}.png"); sheet[n] = im
    for n, f in CUBES.items():
        save(n, img(f))
        dump(md / f"{n}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": ref(n)}})
        dump(st / f"casino_{n}.json", {"variants": {"": {"model": ref(n)}}})
    # obklad a rímsa majú navrchu a naspodku drevo či zlato, nie rez vzorom
    for n, top in (("panel_wine", "minecraft:block/dark_oak_planks"), ("panel_plum", "minecraft:block/polished_blackstone"), ("cornice_light", ref("tile_light")), ("cornice_dark", ref("tile_dark"))):
        dump(md / f"{n}.json", {"parent": "minecraft:block/cube_column", "textures": {"side": ref(n), "end": top}})
    for n in ("light", "dark", "wine", "plum"):                 # dlažba: zospodu ako strop miestnosti pod ňou je kazeta
        dump(md / f"tile_{n}.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {"side": ref(f"tile_{n}"), "top": ref(f"tile_{n}"), "bottom": ref("coffer_wood")}})
    for n in ("", "_inner", "_outer"):                          # schody z čierneho mramoru, stavy ako pri schodoch z hry
        dump(md / f"stairs{n}.json", {"parent": f"minecraft:block/{n[1:] + '_' if n else ''}stairs", "textures": {k: ref("tile_dark") for k in ("bottom", "side", "top")}})
    var = {}
    for f, y in (("east", 0), ("south", 90), ("west", 180), ("north", 270)):
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                kind, _, side = shape.partition("_")
                a = (y + (0 if not side else 270 if (half == "bottom") == (side == "left") and side == "left" else 90 if half == "top" and side == "right" else 0)) % 360
                var[f"facing={f},half={half},shape={shape}"] = {"model": ref("stairs" + ("" if kind == "straight" else "_" + kind)), **({"x": 180} if half == "top" else {}), **({"y": a} if a else {}), **({"uvlock": True} if a or half == "top" else {})}
    dump(st / "casino_stairs_dark.json", {"variants": var})
    el = [box([0, 0, 6], [16, 2, 10], "#s"), box([0, 13, 5.5], [16, 16, 10.5], "#w"), box([0, 12, 6.5], [16, 13, 9.5], "#g")]
    for x in (2.7, 8, 13.3): el += [box([x - 1, 2, 7], [x + 1, 12, 9], "#s"), box([x - 1.6, 4, 6.4], [x + 1.6, 7, 9.6], "#s")]
    dump(md / "rail.json", {"parent": "minecraft:block/block", "textures": {"s": "minecraft:block/quartz_block_bottom", "w": "minecraft:block/dark_oak_planks", "g": "minecraft:block/gold_block", "particle": "minecraft:block/quartz_block_bottom"}, "elements": el})
    dump(st / "casino_rail.json", {"variants": {f"facing={f}": {"model": ref("rail"), "y": y} for f, y in FACE.items()}})
    for k, P in (("dark", INK), ("wine", WINE)):
        save(f"column_{k}", img(column(P))); save(f"capital_{k}", img(capital(P)))
        for n in ("column", "capital"):
            dump(md / f"{n}_{k}.json", {"parent": "minecraft:block/cube_column", "textures": {"side": ref(f"{n}_{k}"), "end": ref("tile_dark")}})
            dump(st / f"casino_{n}_{k}.json", {"variants": {"": {"model": ref(f"{n}_{k}")}}})
    for k, P in CLOTHS.items():
        for n, edge in (("runner", 0), ("runner_side", 1)):
            save(f"{n}_{k}", img(runner(P, edge)))
            dump(md / f"{n}_{k}.json", {"parent": "minecraft:block/carpet", "textures": {"wool": ref(f"{n}_{k}")}})
            dump(st / f"casino_{n}_{k}.json", {"variants": {f"facing={f}": {"model": ref(f"{n}_{k}"), "y": y} for f, y in FACE.items()}})
        for part in ("top", "middle", "bottom"):               # záves: osem záhybov rôznej hĺbky pri stene za ním
            save(f"drape_{k}_{part}", img(cloth(P, part)))
            el = [box([i * 2, 0, 0], [i * 2 + 2, 16, 2.4 if i % 4 in (1, 2) else 1.2], "#t", None) for i in range(8)]
            for i, e in enumerate(el):
                for f in ("north", "south"): e["faces"][f]["uv"] = [i * 2, 0, i * 2 + 2, 16]
            if part == "top": el += [box([0, 9, 0], [16, 16, 3.4], "#t", [0, 0, 16, 7]), box([0, 14, 0], [16, 16, 4], "#g", [0, 0, 16, 2])]
            dump(md / f"drape_{k}_{part}.json", {"parent": "minecraft:block/block", "textures": {"t": ref(f"drape_{k}_{part}"), "g": "minecraft:block/gold_block", "particle": ref(f"drape_{k}_{part}")}, "elements": el})
        dump(st / f"casino_drape_{k}.json", {"variants": {f"facing={f},part={p}": {"model": ref(f"drape_{k}_{p}"), "y": y} for f, y in FACE.items() for p in ("top", "middle", "bottom")}})
    # nástenný svietnik: zlaté rameno, tri sviečky s teplým alebo fialovým plameňom
    for k, c in (("warm", ("#fff6c8", "#ffc24a")), ("violet", ("#f4e0ff", "#a45cff"))):
        save(f"flame_{k}", img(lambda x, y: h(c[0]) if abs(x - 7.5) < 3 and y > 5 else h(c[1])))
        el = [box([6.5, 3, 0], [9.5, 12, 1], "#g"), box([7.3, 4, 1], [8.7, 5.4, 5], "#g"), box([2.4, 5, 3.4], [13.6, 6.2, 5], "#g")]
        for x, y in ((3, 0), (8, 2), (13, 0)):
            el += [box([x - 1.6, 6.2 + y, 2.6], [x + 1.6, 7 + y, 5.8], "#g"), box([x - .9, 7 + y, 3.3], [x + .9, 11 + y, 5.1], "#c"), box([x - .6, 11 + y, 3.6], [x + .6, 13.2 + y, 4.8], "#f", light_emission=15, shade=False)]
        el.append(box([7.3, 6, 3.5], [8.7, 8.4, 4.9], "#g"))
        dump(md / f"sconce_{k}.json", {"parent": "minecraft:block/block", "textures": {"g": "minecraft:block/gold_block", "c": "minecraft:block/quartz_block_bottom", "f": ref(f"flame_{k}"), "particle": "minecraft:block/gold_block"}, "elements": el})
        dump(st / f"casino_sconce_{k}.json", {"variants": {f"facing={f}": {"model": ref(f"sconce_{k}"), "y": y} for f, y in FACE.items()}})
    if len(sys.argv) > 1:
        S = Image.new("RGB", (8 * 200, -(-len(sheet) // 8) * 200))
        for i, im in enumerate(sheet.values()):
            t = Image.new("RGB", (64, 64))
            for a in range(0, 64, 16):
                for b in range(0, 64, 16): t.paste(im.convert("RGB"), (a, b))
            S.paste(t.resize((192, 192), Image.NEAREST), (i % 8 * 200, i // 8 * 200))
        S.save(sys.argv[1])


if __name__ == "__main__": main()
