#!/usr/bin/env python3
"""Celé bloky namiesto úlomkov (docs/economy/61): `cele.py` prerobí plány, ktorých steny a ozdoby sú rozrezané na tvary `biz_own_N` a `biz_window`.

Zdrojom sú pôvodné plány (`podniky/stare/` a plány Hlavného mesta v Civilization). Úlomky susedných buniek sa spočítajú v osminách bloku
a bunka dostane najbližší celý tvar hry: blok, polblok, schody, tabuľu skla alebo nič. Tenké obloženie pred stenou zmizne, tenká priečka
v otvore sa doplní na celý blok. Nábytok, svietidlá a rastliny ostávajú. Potom sa spúšťa `mesto.py` (vzhľad finančného mesta).
Použitie: python3 tools/art/podniky/cele.py [plán …]
"""
import functools, json, re, sys
from collections import Counter, defaultdict
from pathlib import Path
import numpy as np
from dvere import DATA, RES, read, write
from remesla import TRAP, VENUES as SHOPS

CIV = RES.parents[3] / "civilization/src/main/resources/data/realms_civilization/stavby"
N = 8                                                    # bodov na hranu bloku
WHITE = ("smooth_quartz", "smooth_quartz_stairs", "smooth_quartz_slab")
GREY = ("polished_diorite", "polished_diorite_stairs", "polished_diorite_slab")
SAND = ("smooth_sandstone", "smooth_sandstone_stairs", "smooth_sandstone_slab")
CUT = ("cut_sandstone", "sandstone_stairs", "cut_sandstone_slab")
DARK = ("polished_deepslate", "polished_deepslate_stairs", "polished_deepslate_slab")
TILE = ("deepslate_tiles", "deepslate_tile_stairs", "deepslate_tile_slab")
COPPER = ("waxed_cut_copper", "waxed_cut_copper_stairs", "waxed_cut_copper_slab")
SPRUCE = ("spruce_planks", "spruce_stairs", "spruce_slab")
OAK = ("dark_oak_planks", "dark_oak_stairs", "dark_oak_slab")
WINE = ("mangrove_planks", "mangrove_stairs", "mangrove_slab")
STONE = ("stone_bricks", "stone_brick_stairs", "stone_brick_slab")
MATERIAL = {"lime": WHITE, "lime_shade": GREY, "white": WHITE, "cream": SAND, "marble": WHITE, "white_concrete": WHITE, "sand": SAND, "sand_shade": CUT, "ochre": CUT,
            "cop_roof": COPPER, "cop_roof2": COPPER, "copper": COPPER, "bronze": COPPER, "bronze_dark": COPPER, "gold": CUT, "gold_dark": CUT, "gold_lit": CUT,
            "iron": DARK, "iron_dark": DARK, "steel": DARK, "marble_dark": DARK, "graphite": DARK, "graphite2": DARK, "slate_roof": TILE, "slate_roof2": TILE,
            "spruce_planks": SPRUCE, "wood": SPRUCE, "wood_light": SPRUCE, "wood_v": SPRUCE, "dark_oak_planks": OAK, "terra": WINE, "burg": WINE, "burg_dark": WINE, "burg_v": WINE, "red": WINE,
            "stone_bricks": STONE, "deepslate_bricks": DARK, "polished_andesite": ("polished_andesite", "polished_andesite_stairs", "polished_andesite_slab"),
            "tuff_bricks": STONE}
FALLBACK = DARK                                          # zelená a tyrkysová firemná farba: zakladateľ ju nechce
# zelené a tyrkysové bloky hry → čo ich nahradí (tvar ostáva)
PLAIN = (("waxed_oxidized_copper", "waxed_copper_block"), ("waxed_oxidized_", "waxed_"), ("waxed_weathered_", "waxed_"), ("dark_prismarine_stairs", "deepslate_tile_stairs"), ("dark_prismarine_slab", "deepslate_tile_slab"), ("dark_prismarine", "deepslate_tiles"),
         ("prismarine_bricks", "stone_bricks"), ("warped_", "dark_oak_"), ("green_stained_glass_pane", "glass_pane"), ("cyan_stained_glass_pane", "gray_stained_glass_pane"), ("cyan_stained_glass", "gray_stained_glass"),
         ("green_carpet", "red_carpet"), ("cyan_carpet", "blue_carpet"), ("green_terracotta", "red_terracotta"), ("cyan_terracotta", "gray_terracotta"), ("moss_block", "grass_block[snowy=false]"))
AWAY = {"statnydom1": [(5, 7, 1)]}      # zvyšok zábradlia zahradzoval vchod do izby na poschodí
SKIP = ("leaf", "leaf_dark", "bloom", "wool", "leather", "paper", "ink", "note", "skin", "flame", "ember", "soot", "glow", "land", "sea", "sky")
DIRS = {"east": (1, 0), "west": (-1, 0), "south": (0, 1), "north": (0, -1)}
FRAGMENT = re.compile(r"realms_economy:(biz_own_\d+|biz_window|biz_trim)\[(.*)\]")


@functools.cache
def variants(block):
    out = {}
    for k, v in json.loads((RES / f"assets/realms_economy/blockstates/{block}.json").read_text())["variants"].items():
        p = dict(x.split("=") for x in k.split(","))
        out[p["facing"], p["part"]] = v[0] if isinstance(v, list) else v
    return out


@functools.cache
def boxes(state):
    """Kvádre úlomku vo svetovom natočení: [(od, do, textúra)] v blokoch."""
    m = FRAGMENT.fullmatch(state)
    p = dict(x.split("=") for x in m[2].split(","))
    v = variants(m[1])[p["facing"], p["part"]]
    model = json.loads((RES / f"assets/realms_economy/models/{v['model'].split(':')[1]}.json").read_text())
    out = []
    for e in model.get("elements", ()):
        a, b = e["from"], e["to"]
        for _ in range(v.get("y", 0) // 90):             # otočenie v smere hodinových ručičiek pri pohľade zhora
            a, b = [16 - b[2], a[1], a[0]], [16 - a[2], b[1], b[0]]
        t = next(iter(e["faces"].values()))["texture"].lstrip("#")
        out.append((tuple(i / 16 for i in a), tuple(i / 16 for i in b), model["textures"].get(t, t).split("/")[-1]))
    return out


def octants(mask): return mask.reshape(2, N // 2, 2, N // 2, 2, N // 2).mean(axis=(1, 3, 5))


def shapes():
    """Tvary hry v osminách [x][y][z]: (index materiálu, vlastnosti, pole)."""
    out = [(0, "", np.ones((2, 2, 2)))]
    for half, y in (("bottom", 0), ("top", 1)):
        a = np.zeros((2, 2, 2)); a[:, y, :] = 1
        out.append((2, f"[type={half},waterlogged=false]", a))
        for name, (dx, dz) in DIRS.items():
            b = a.copy()
            if dx: b[(dx + 1) // 2, :, :] = 1
            else: b[:, :, (dz + 1) // 2] = 1
            out.append((1, f"[facing={name},half={half},shape=straight,waterlogged=false]", b))
    return out


SHAPES = shapes()


def solid(s): return bool(s) and s.startswith(("minecraft:", "realms_economy:city_")) and not any(t in s for t in ("air", "light[", "pane", "carpet", "lantern", "chain", "torch", "flower", "door", "fence", "rail", "bars", "button", "candle"))


def plain(state):
    if state.startswith("minecraft:"):
        for a, b in PLAIN: state = re.sub(rf"(?<=:){a}" + ("" if a.endswith("_") else r"(?=\[|$)"), b, state)
        state = re.sub(r"(?<=:)lime_(?=stained_glass|carpet|terracotta|concrete)", "white_", state)
    return state


def pilasters(out, frag):
    """Zuby zo schodov nad sebou (rozrezané nárožia) sú zvislý rad celých blokov."""
    cols = defaultdict(dict)
    for c in frag:
        s = out.get(c, "")
        if "_stairs[" in s or "_slab[" in s: cols[c[0], c[2]][c[1]] = s
    for (x, z), col in cols.items():
        ys = sorted(col)
        while ys:
            run = [ys.pop(0)]
            while ys and ys[0] - run[-1] <= 2: run.append(ys.pop(0))
            if run[-1] - run[0] < 3: continue
            family = next((f for f in (WHITE, GREY, SAND, CUT, DARK, TILE, COPPER, SPRUCE, OAK, WINE, STONE) if any(f[1] in col[y] or f[2] in col[y] for y in run)), WHITE)
            for y in range(run[0], run[-1] + 1):
                if y in col or (x, y, z) not in out: out[x, y, z] = "minecraft:" + family[0]


def shafts(out, frag, grid, tex):
    """Voľne stojace stĺpy tenšie než blok (portikus): celý driek z kremenných stĺpov, od päty po hlavicu."""
    m, cols = N // 2, defaultdict(set)
    for c in frag:
        g = grid.get(c)
        if g is not None and g[m - 1:m + 1, :, m - 1:m + 1].all() and .12 <= g.mean(): cols[c[0], c[2]].add(c[1])
    for (x, z), ys in cols.items():
        free = sorted(y for y in ys if sum(solid(out.get((x + a, y, z + b))) for a, b in DIRS.values()) == 0)
        while free:
            run = [free.pop(0)]
            while free and free[0] - run[-1] == 1: run.append(free.pop(0))
            if len(run) < 3: continue
            family = MATERIAL.get(max(tex[x, run[1], z], key=tex[x, run[1], z].get), FALLBACK)
            for y in run: out[x, y, z] = "minecraft:quartz_pillar[axis=y]" if family in (WHITE, GREY) else "minecraft:" + family[0]
            print("  stĺp", x, z, run[0], run[-1], family[0])


def split_shafts(out, frag, grid, tex):
    """Stĺp, ktorý stál na hrane dvoch či štyroch blokov: celý driek sa posunie do toho, v ktorom ho bolo najviac."""
    layers = defaultdict(set)
    for (x, y, z), g in list(grid.items()):
        if (x, y, z) not in frag or (x, y, z) in out: continue
        for i, k in zip(*np.nonzero(g.all(axis=1))): layers[y].add((x * N + int(i), z * N + int(k)))
    rows = defaultdict(set)
    for y, dots in layers.items():
        while dots:
            todo, part = [dots.pop()], set()
            while todo:
                a, b = todo.pop(); part.add((a, b))
                for q in ((a + 1, b), (a - 1, b), (a, b + 1), (a, b - 1)):
                    if q in dots: dots.discard(q); todo.append(q)
            w, d = (max(q[i] for q in part) - min(q[i] for q in part) + 1 for i in (0, 1))
            if not (N * .4 <= w <= N * 1.15 and N * .4 <= d <= N * 1.15 and len(part) >= w * d * .55): continue
            x, z = Counter((a // N, b // N) for a, b in part).most_common(1)[0][0]
            rows[x, z].add(y)
    for (x, z), ys in rows.items():
        ys = sorted(ys)
        while ys:
            run = [ys.pop(0)]
            while ys and ys[0] - run[-1] == 1: run.append(ys.pop(0))
            if len(run) < 3 or any(solid(out.get((x + a, y, z + b))) for y in run[1:-1] for a, b in DIRS.values()): continue
            t = tex[x, run[1], z]
            family = MATERIAL.get(max(t, key=t.get), FALLBACK) if t else FALLBACK
            # Päta a hlavica dosadnú na najbližší pevný blok.
            lo, hi = run[0], run[-1]
            while lo - 1 >= run[0] - 1 and not solid(out.get((x, lo - 1, z))): lo -= 1
            while hi + 1 <= run[-1] + 2 and not solid(out.get((x, hi + 1, z))) and any(solid(out.get((x, q, z))) for q in (hi + 1, hi + 2, hi + 3)): hi += 1
            for y in range(lo, hi + 1): out[x, y, z] = "minecraft:quartz_pillar[axis=y]" if family in (WHITE, GREY) else "minecraft:" + family[0]
            print("  stĺp na hrane", x, z, lo, hi, family[0])


def parapets(out, frag, column):
    """Atika na streche: medzi stĺpikmi nízky múrik, na každom rovnaká krycia doska."""
    slab = "minecraft:smooth_quartz_slab[type=bottom,waterlogged=false]"
    bare = lambda c: not any((c[0], c[1] + k, c[2]) in out for k in (1, 2, 3))
    pegs = set()
    for x, y, z in column:
        if (x, y - 1, z) in column and (x, y - 2, z) not in column and (x, y + 1, z) not in out and solid(out.get((x, y - 2, z))) and y > 4:
            out[x, y, z] = slab
            pegs.add((x, y - 1, z))
            out[x, y - 1, z] = "minecraft:quartz_pillar[axis=y]"
    for c in frag:
        if c in out or not bare(c) or not solid(out.get((c[0], c[1] - 1, c[2]))): continue
        for a, b in ((1, 0), (0, 1)):
            if all(any((c[0] + e * k * a, c[1], c[2] + e * k * b) in pegs for k in range(1, 6)) for e in (1, -1)): out[c] = slab; break


def domes(out, frag):
    """Tmavé rebrá a okienka v medenej kupole splynú s meďou, inak vyzerajú ako diery."""
    dark = [c for c in frag if out.get(c, "").startswith(("minecraft:polished_deepslate", "minecraft:deepslate_tile"))]
    for _ in range(3):
        for c in dark:
            s = out[c]
            if "copper" in s: continue
            near = [out.get((c[0] + a, c[1] + b, c[2] + d), "") for a in (-1, 0, 1) for b in (-1, 0, 1) for d in (-1, 0, 1) if a or b or d]
            if sum("copper" in n for n in near) >= max(3, sum(solid(n) for n in near) * .4):
                kind = "_stairs" if "_stairs" in s else "_slab" if "_slab" in s else ""
                out[c] = "minecraft:waxed_cut_copper" + kind + s[s.index("["):] if "[" in s else "minecraft:waxed_cut_copper"


def posts(out):
    """Lampa pred domom, ktorej zmizol tenký stĺpik, dostane stĺpik z plota."""
    lamps = {c for c, s in out.items() if ":biz_lamp[" in s}
    ground = -1                                          # pivnice siahajú nižšie, lampy stoja na chodníku
    while lamps:
        group, todo = set(), [lamps.pop()]
        while todo:
            c = todo.pop(); group.add(c)
            for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                n = tuple(a + b for a, b in zip(c, d))
                if n in lamps: lamps.discard(n); todo.append(n)
        held = any((n := tuple(a + b for a, b in zip(c, d))) in out and n not in group and not any(t in out[n] for t in (":air", ":light[")) for c in group for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))
        if held or min(c[1] for c in group) > ground + 5: continue
        x, y, z = min(group, key=lambda c: (c[1], c[0], c[2]))
        low = [c for c in group if c[1] == y]
        x, z = sorted(low)[len(low) // 2][::2]
        for c in group: del out[c]
        for k in range(y, ground, -1):
            if solid(out.get((x, k, z))): break
            out[x, k, z] = "minecraft:dark_oak_fence[east=false,north=false,south=false,waterlogged=false,west=false]"
        out[x, y + 1, z] = "minecraft:lantern[hanging=false,waterlogged=false]"


def boards(out, rest):
    """Meno firmy nevisí na holej stene ani cez okno: stojí na tmavých doskách, ktoré ležia na priečelí."""
    lines = []
    for line in rest:
        p = line.split()
        if p[0] != "S": lines.append(line); continue
        x0, y0, _, x1, y1, z1 = map(float, p[1:7])
        lo, hi = round(x0 - .3), round(x1 + .3)
        while hi - lo > 7: lo, hi = lo + 1, hi - 1
        xs, best = range(lo, hi), None
        soft = lambda c: out.get(c, "minecraft:air").startswith(("minecraft:air", "minecraft:light["))
        for y in (int((y0 + y1) / 2), int((y0 + y1) / 2) + 1, int((y0 + y1) / 2) - 1):
            z = next((q for q in range(int(z1) + 2, int(z1) - 6, -1) if any(not soft((x, y, q)) for x in xs)), None)
            if z is None: continue
            score = sum(solid(out.get((x, y, z))) for x in xs) * 2 - abs(y - int((y0 + y1) / 2)) * 3 - abs(z - int(z1))
            if best is None or score > best[0]: best = (score, y, z)
        _, y, z = best
        for x in xs:
            if not solid(out.get((x, y, z))): out[x, y, z] = "minecraft:dark_oak_planks"
            out[x, y, z + 1] = TRAP
        lines.append(f"S {lo:.4f} {y + .1:.4f} {z + 1:.4f} {hi:.4f} {y + .9:.4f} {z + 1.1875:.4f} s")
        print("  tabuľa", lo, hi, y, z, best[0])
    return lines


def convert(cells):
    cells = {c: plain(s) for c, s in cells.items()}
    frag = {c: s for c, s in cells.items() if FRAGMENT.fullmatch(s)}
    column = {c for c in frag if "biz_trim" in frag[c] and any("biz_trim" in frag.get((c[0], c[1] + k, c[2]), "") for k in (1, -1))}
    frag = {c: s for c, s in frag.items() if "biz_trim" not in s or c in column}
    grid, tex = defaultdict(lambda: np.zeros((N, N, N), bool)), defaultdict(Counter)
    glass = defaultdict(lambda: np.zeros((N, N, N), bool))
    for (x, y, z), s in frag.items():
        for a, b, t in boxes(s):
            if any(k in t for k in SKIP): continue
            lo, hi = [a[0] + x, a[1] + y, a[2] + z], [b[0] + x, b[1] + y, b[2] + z]
            for i in range(int(np.floor(lo[0])), int(np.ceil(hi[0]))):
                for j in range(int(np.floor(lo[1])), int(np.ceil(hi[1]))):
                    for k in range(int(np.floor(lo[2])), int(np.ceil(hi[2]))):
                        cut = [(max(0, lo[d] - c), min(1, hi[d] - c)) for d, c in enumerate((i, j, k))]
                        v = np.prod([q - p for p, q in cut])
                        if v <= 0: continue
                        sl = tuple(slice(int(round(p * N)), max(int(round(q * N)), int(round(p * N)) + 1)) for p, q in cut)
                        (glass if "glass" in t else grid)[i, j, k][sl] = True
                        if "glass" not in t: tex[i, j, k][t] += v
    out = dict(cells)
    for c in frag: del out[c]
    pending = {}
    for c in frag:
        g, gl = grid[c], glass[c]
        fill, axis = g.mean(), None
        if gl.any():
            sheet = [(gl | g).any(axis=d).mean() for d in range(3)]
            if max(sheet[0], sheet[2]) >= .4 and fill < .6: pending[c] = "pane"; continue
            if sheet[1] >= .5 and fill < .6: out[c] = "minecraft:glass"; continue
        family = MATERIAL.get(tex[c].most_common(1)[0][0], FALLBACK) if tex[c] else FALLBACK
        o = octants(g)
        best = max(SHAPES, key=lambda s: np.minimum(o, s[2]).sum() / np.maximum(o, s[2]).sum())
        score = np.minimum(o, best[2]).sum() / np.maximum(o, best[2]).sum()
        if c in column: out[c] = "minecraft:quartz_pillar[axis=y]" if family in (WHITE, GREY) else "minecraft:" + family[0]
        elif fill >= .34 and score >= .5: out[c] = "minecraft:" + family[best[0]] + best[1]
        else:
            sheet = [g.any(axis=d).mean() for d in range(3)]
            pending[c] = ("sheet", sheet, family)
    # tenké kusy: priečka v otvore sa doplní, obloženie pred stenou zmizne
    for c, p in sorted(pending.items()):
        x, y, z = c
        around = {d: solid(out.get((x + a, y, z + b))) or (x + a, y, z + b) in pending for d, (a, b) in DIRS.items()}
        firm = {d: solid(out.get((x + a, y, z + b))) for d, (a, b) in DIRS.items()}
        if p == "pane":
            ew = around["east"] + around["west"] >= around["north"] + around["south"]
            out[c] = "minecraft:glass_pane[east=%s,north=%s,south=%s,waterlogged=false,west=%s]" % tuple(str(v).lower() for v in (ew, not ew, not ew, ew))
            continue
        _, sheet, family = p
        if max(sheet[0], sheet[2]) >= .75:
            d = ("east", "west") if sheet[0] >= sheet[2] else ("south", "north")
            side = ("south", "north") if d[0] == "east" else ("east", "west")
            if not firm[d[0]] and not firm[d[1]] and firm[side[0]] and firm[side[1]]: out[c] = "minecraft:" + family[0]
        elif sheet[1] >= .8 and not solid(out.get((x, y - 1, z))) and not solid(out.get((x, y + 1, z))) and any(firm.values()):
            out[c] = "minecraft:" + family[2] + "[type=bottom,waterlogged=false]"
    # osamelé zvyšky vo vzduchu
    while True:
        near = lambda c: any(out.get((c[0] + a, c[1] + b, c[2] + d), "minecraft:air") not in ("minecraft:air",) and not out[c[0] + a, c[1] + b, c[2] + d].startswith("minecraft:light[") for a, b, d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))
        lone = [c for c in frag if c in out and not near(c)]
        if not lone: break
        for c in lone: del out[c]
    pilasters(out, frag)
    shafts(out, frag, grid, tex)
    split_shafts(out, frag, grid, tex)
    parapets(out, frag, column)
    domes(out, frag)
    posts(out)
    return out


def main():
    only = sys.argv[1:]
    todo = [(f, DATA / f.name) for f in sorted((DATA / "stare").glob("*.txt")) if f.stem not in SHOPS and not f.stem.startswith("poistovna") and f.stem != "stavby" and not f.stem.endswith("_finance")]
    todo += [(f, CIV / f"{f.stem}_b.txt") for f in sorted(CIV.glob("capital_*.txt")) if not f.stem.endswith("_b") and "biz_window" in f.read_text()]
    for src, dst in todo:
        if only and src.stem not in only: continue
        cells, rest = read(src)
        new = convert(cells)
        for c in AWAY.get(src.stem, ()): new.pop(c, None)
        if dst.parent == DATA: rest = boards(new, rest)
        write(dst, new, rest)
        print(src.stem, len(cells), "→", len(new), dict(Counter(new[c].split("[")[0].split(":")[1] for c in cells if FRAGMENT.fullmatch(cells[c]) and c in new).most_common(6)))


if __name__ == "__main__": main()
