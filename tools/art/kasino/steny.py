#!/usr/bin/env python3
"""Stavebná sada kasína (docs/economy/59): tapety, obklad, rímsy, kazety, mramor, koberec, stĺpy, znaky, závesy a svietniky. Bez zelenej.
Textúry sú 32 × 32, kreslené pravidlom, nie šumom; vzory na seba nadväzujú. Použitie: python3 tools/art/kasino/steny.py [náhľad.png]"""
import json, math, sys
from pathlib import Path
from PIL import Image

RES = Path(__file__).resolve().parents[3] / "economy/src/main/resources/assets/realms_economy"
N = 32
h = lambda c: tuple(int(c[i:i + 2], 16) for i in (1, 3, 5))
GOLD = [h(c) for c in ("#6e4614", "#a06a20", "#d09a38", "#efc862", "#fff0b4")]
WINE, PLUM = [h(c) for c in ("#3c0a16", "#561020", "#6e1a2c", "#8c2a3c")], [h(c) for c in ("#170e28", "#241640", "#33205a", "#4a3280")]
WOOD, CREAM = [h(c) for c in ("#1c0f0a", "#2e1910", "#402418", "#553322")], [h(c) for c in ("#b8a888", "#d8cbb0", "#ece2cc", "#fbf5e6")]
INK, STONE = [h(c) for c in ("#0a080e", "#141019", "#201a28", "#383044")], [h(c) for c in ("#c4b69a", "#dccfb4", "#eee4cd", "#faf4e4")]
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


def bead(d, r):
    """Zlatá lišta: d = poradie bodu naprieč, r = šírka; svetlo hore vľavo."""
    return GOLD[[1, 3, 4, 2, 0][min(4, d * 5 // max(1, r))]]


# damašek: polovica ornamentu od stredu von, zrkadlí sa; druhý kus je posunutý o pol opakovania
ORN = ["#.......", "##......", "#.#.....", "##.#....", ".#.##...", "#..#.##.", "##.##..#", "#.#...##", "##..###.", ".#.#....", "#.#..##.", "##..#..#", "#.#.#.#.", ".##.##..", "##......", "#......."]


def damask(P):
    def on(x, y):
        a, b = (x + .5 - 16), y
        q = int(abs(a) - .5)
        return b < 16 and q < 8 and ORN[b][q] == "#"
    def f(x, y):
        o = on(x, y) or on((x + 16) % 32, (y - 16) % 32)
        lit = on((x + 1) % 32, (y + 1) % 32) or on((x + 17) % 32, (y - 15) % 32)
        dot = (x % 16, y % 32) == (0, 16 if x % 32 else 0)
        if dot: return GOLD[2]
        if o: return P[2] if not lit else P[3]
        return P[1] if x % 2 else tuple(int(v * .93) for v in P[1])
    return f


def panel(P, W):
    """Drevený obklad: hore lišta, v ráme čalúnená výplň s gombíkom."""
    def f(x, y):
        if y < 4: return bead(y, 4)
        if y >= 29: return W[0] if y == 31 else W[2] if y == 29 else W[1]
        X, Y = min(x, 31 - x), min(y - 4, 28 - y)
        d = min(X, Y)
        if d < 4: return W[3] if d == 0 and (x < 16 or y < 16) else W[1 + (x * 7 + y // 5) % 2] if d < 3 else W[0]
        if d == 4: return GOLD[3 if x < 16 and y < 17 else 1]
        u, v = x - 15.5, y - 16
        r = abs(u) + abs(v)
        if r < 2: return GOLD[4 if u + v < 0 else 2]
        k = (abs(u) + abs(v)) % 9
        return P[3] if k < 1 else P[1] if k < 3 else P[2]
    return f


def cornice(P):
    def f(x, y):
        if y < 3: return bead(y, 3)
        if y < 6: return P[3 if y == 3 else 2]
        if y < 18:                                         # vajcovec
            u, v = x % 8 - 3.5, y - 10.5
            e = (u / 3.2) ** 2 + (v / 5.6) ** 2
            if e < .55: return GOLD[4] if u < -.4 and v < 0 else GOLD[3 if v < 2 else 2]
            if e < 1: return GOLD[0]
            return GOLD[1] if abs(u) > 3 and v > 0 else P[0]
        if y < 21: return bead(y - 18, 3)
        if y < 28: return P[2] if (x + y) % 16 else P[3]
        return bead(y - 28, 4)
    return f


def coffer(P, W, star):
    def f(x, y):
        d = min(x, y, 31 - x, 31 - y)
        tl = x + y < 31
        if d < 3: return W[2 if d == 1 else 1]
        if d == 3: return GOLD[3 if tl else 1]
        if d < 6: return W[0] if tl else W[3]
        if d == 6: return GOLD[1 if tl else 3]
        u, v = x - 15.5, y - 15.5
        r, a = math.hypot(u, v), math.atan2(v, u)
        if r < 1.8: return GOLD[4]
        petal = 6.6 * abs(math.cos(a * (4 if star else 2))) ** .7
        if r < petal: return GOLD[3 if u + v < 0 else 2]
        if r < petal + 1: return GOLD[0]
        return P[1] if (x + y) % 2 else P[0]
    return f


def marble(P, vein, corner=True, edge=None):
    line, vein = {}, tuple(int(P[2][i] + (vein[i] - P[2][i]) * .4) for i in range(3))
    for k, (x, y, dx, steps) in enumerate(((2, 10, 1, 13), (30, 15, -1, 9), (14, 30, 1, 9))):  # žily: lomené čiary s vetvou
        for i in range(steps):
            line[x, y] = vein if k < 2 else None
            line.setdefault((x, y + 1), P[1])
            if (i * 7 + k * 3) % 5 < 3: y += 1 if k != 2 else -1
            else: x += dx
            if i % 3: x += dx
    def f(x, y):
        d = min(x, y, 31 - x, 31 - y)
        if d == 0: return edge or P[0]
        if corner and min(x, 31 - x) + min(y, 31 - y) < 7: return GOLD[3] if min(x, 31 - x) + min(y, 31 - y) < 6 else GOLD[1]
        return line.get((x, y)) or (P[3] if d == 1 and x + y < 31 else P[2])
    return f


KEY = ["#######.", "#.....#.", "#.###.#.", "#.#...#.", "#.#####.", "#.......", "########"]


def inlay(P):
    def f(x, y):
        if y < 3 or y > 28: return bead(y if y < 3 else y - 29, 3)
        if 9 <= y < 23: return GOLD[3] if KEY[(y - 9) // 2][x // 2 % 8] == "#" else P[1]
        return P[2]
    return f


def runner(P, edge):
    def f(x, y):
        if edge and x > 24: return GOLD[2 + (x == 27)] if 25 < x < 29 else P[0] if x < 29 else GOLD[1 if y % 4 < 2 else 3]
        u, v = abs(x % 16 - 7.5), abs(y % 16 - 7.5)
        r = u + v
        if r < 2: return GOLD[4]
        if r < 3: return P[0]
        if 6.5 < r < 7.8: return GOLD[2]
        return P[3] if r < 6 else P[2] if (x + y) % 2 else P[1]
    return f


def column(P):
    def f(x, y):
        k = x % 8
        return GOLD[3] if k == 0 else GOLD[1] if k == 1 else P[[0, 0, 0, 1, 2, 2, 3, 1][k]]
    return f


def capital(P):
    def f(x, y):
        if y < 6: return bead(y, 6)
        if y > 25: return bead(y - 26, 6)
        k, v = x % 16 - 7.5, y - 6                           # listy
        w = 7.4 * math.sin(min(1, (v + 2) / 21) * math.pi) ** .6
        if abs(k) < .8: return GOLD[4]
        if abs(k) < w - 1: return GOLD[3 if (int(abs(k)) + v) % 4 else 1]
        if abs(k) < w: return GOLD[0]
        return P[1]
    return f


def suit(name, P):
    rows = SUIT[name]
    def f(x, y):
        d = min(x, y, 31 - x, 31 - y)
        if d < 2: return bead(d if x + y < 31 else 2 - d, 3)
        if d == 3: return GOLD[1]
        X, Y = (x - 7) // 2, (y - 7) // 2
        on = lambda X, Y: 0 <= X < 9 and 0 <= Y < 9 and rows[Y][X] == "#"
        if on(X, Y): return GOLD[4] if not on(X - 1, Y) or not on(X, Y - 1) else GOLD[3]
        return P[3] if on((x - 9) // 2, (y - 9) // 2) else P[1 if (x // 2 + y // 2) % 2 else 0]
    return f


def cloth(P, part):
    def f(x, y):
        k = x % 8
        c = P[[1, 2, 3, 3, 2, 1, 0, 0][k]]
        if part == "top":
            w = 13 + 5 * abs(math.sin((x + .5) / 32 * math.pi * 2))
            if y < 4: return bead(y, 4)
            if y < w: return P[[2, 3, 3, 2, 1, 1, 2, 2][(x + y // 3) % 8]]
            if y < w + 3: return GOLD[3 if x % 2 else 1]
            return P[0] if y < w + 5 else c
        if part == "bottom" and y > 26: return GOLD[2 + (y == 28)] if y < 30 else GOLD[1 if x % 3 else 3]
        return c
    return f


CUBES = {"damask_wine": damask(WINE), "damask_plum": damask(PLUM), "panel_wine": panel(WINE, WOOD), "panel_plum": panel(PLUM, INK), "cornice_light": cornice(CREAM), "cornice_dark": cornice(INK),
         "coffer_wood": coffer(WINE, WOOD, 0), "coffer_night": coffer(PLUM, INK, 1), "tile_light": marble(STONE, h("#c9a45a")), "tile_dark": marble(INK, h("#8a6a34")),
         "tile_wine": marble(WINE, h("#b0863a")), "tile_plum": marble(PLUM, h("#8a6ad0")), "inlay": inlay(INK), **{f"suit_{s}": suit(s, INK) for s in SUIT}}
CLOTHS = {"wine": WINE, "plum": PLUM}
FACE = {"south": 0, "west": 90, "north": 180, "east": 270}


def box(a, b, tex, uv=None, faces="north south east west up down", **k):
    return {"from": a, "to": b, "faces": {f: {"texture": tex, **({"uv": uv} if uv else {})} for f in faces.split()}, **k}


def main():
    tx, md, st = RES / "textures/block/casino", RES / "models/block/casino", RES / "blockstates"
    dump = lambda p, o: p.write_text(json.dumps({**o, "texture_size": [32, 32]} if p.parent == md else o, separators=(",", ":")) + "\n")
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
        save(f"flame_{k}", img(lambda x, y: h(c[0]) if abs(x - 15.5) < 7 and y > 10 else h(c[1])))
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
            for a in (0, 32):
                for b in (0, 32): t.paste(im.convert("RGB"), (a, b))
            S.paste(t.resize((192, 192), Image.NEAREST), (i % 8 * 200, i // 8 * 200))
        S.save(sys.argv[1])


if __name__ == "__main__": main()
