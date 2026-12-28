#!/usr/bin/env python3
"""Vzhľad stavieb podnikov pre mesto so zameraním: `mesto.py` prečíta hotové plány v mode a ku každému zapíše `podniky/<kľúč>_finance.txt`.

Tvary, zariadenie ani čísla pôvodných plánov sa nemenia. Súbor má len bunky, ktoré sa líšia (`P stav`, `B x y z počet číslo_stavu`), hra ich položí
namiesto pôvodných. Bloky sú zo spoločnej sady miest (`tools/art/civ/bloky_mod.py`).
"""
import re
from collections import Counter
from pathlib import Path

DATA = Path(__file__).resolve().parents[3] / "economy/src/main/resources/data/realms_economy/podniky"
CITY = "finance"
ROOF = ("waxed_cut_copper", "waxed_exposed_cut_copper", "waxed_weathered_cut_copper", "waxed_oxidized_cut_copper", "waxed_oxidized_copper", "deepslate_tile", "dark_prismarine", "warped")
PLASTER = ("white_concrete", "light_gray_concrete", "smooth_quartz", "quartz_block", "pink_terracotta", "cyan_terracotta", "green_terracotta", "smooth_red_sandstone", "packed_mud")
STONE = ("stone_brick", "polished_tuff", "tuff_brick", "polished_deepslate", "deepslate_brick", "cracked_deepslate_brick", "polished_blackstone_brick", "mud_brick", "polished_andesite", "smooth_sandstone")
BEAM = ("stripped_pale_oak", "stripped_spruce", "stripped_oak", "stripped_cherry")
DARK = ("polished_deepslate", "polished_blackstone_brick", "deepslate_brick")
TIMBERED = ("banka1", "banka2", "banka7", "poistovna1", "poistovna6", "investicna1", "investicna6")     # poschodia s hrazdením
city = lambda part: f"realms_economy:city_{CITY}_{part}"


def split(state):
    """(rodina, tvar, vlastnosti) bloku hry; tvar: cube, stairs, slab, wall, pane, trapdoor, door, log alebo iné."""
    name, _, props = state.removeprefix("minecraft:").partition("[")
    props = "[" + props if props else ""
    for kind in ("stairs", "slab", "wall", "trapdoor", "door"):
        if name.endswith("_" + kind): return name[:-len(kind) - 1], kind, props
    if name.endswith("glass_pane"): return name, "pane", props
    if re.search(r"_(wood|log)$", name): return name.rsplit("_", 1)[0], "log", props
    if name == "warped_planks": return "warped", "cube", props
    if name.endswith(("tiles", "bricks")): name = name[:-1]
    return name, "cube" if name in ROOF + PLASTER + STONE else "", props


def restyle(venue, cells):
    part = {c: split(s) for c, s in cells.items() if s.startswith("minecraft:")}
    solid = {c for c, (f, k, _) in part.items() if k in ("cube", "pane", "log") or k in ("stairs", "slab") and f in ROOF + PLASTER + STONE}
    walls = set()
    for x, y, z in solid:                                # zvislý rad aspoň dvoch blokov nad podlahou je stena, jednotlivý blok podlaha
        if (x, y - 1, z) in solid: continue
        n = 1
        while (x, y + n, z) in solid: n += 1
        if n > 1 and y + n > 1: walls.update((x, y + i, z) for i in range(n))
    sides = ((1, 0), (-1, 0), (0, 1), (0, -1))
    walls |= {(x, y, z) for x, y, z in solid - walls if y > 1 and ((x + 1, y, z) in walls and (x - 1, y, z) in walls or (x, y, z + 1) in walls and (x, y, z - 1) in walls)
              and sum((x + a, y, z + b) in solid for a, b in sides) < 4}                               # preklady nad otvormi
    top = {}
    for (x, y, z), s in cells.items():
        if not s.startswith(("minecraft:air", "minecraft:light")): top[x, z] = max(top.get((x, z), -9), y)
    roofs = {c for c, (f, k, _) in part.items() if f in ROOF}
    plaster = {c for c in walls if part[c][1] == "cube" and part[c][0] in PLASTER}
    out = {}
    for c, (f, k, p) in part.items():
        x, y, z = c
        if k == "pane": out[c] = city("glass_pane") + p
        elif k == "trapdoor" and "iron" not in f: out[c] = city("shutter") + p
        elif k == "door" and "iron" not in f: out[c] = city("door") + p
        elif k == "log" and f in BEAM: out[c] = "minecraft:stripped_dark_oak_" + ("wood" if "_wood" in cells[c] else "log") + p
        elif f in ROOF and k in ("stairs", "slab"): out[c] = city("tile_" + k) + p
        elif f in ROOF and k == "cube":
            sky = all((x, h, z) in roofs or not cells.get((x, h, z), "minecraft:air").startswith("minecraft:") or cells.get((x, h, z), "minecraft:air") == "minecraft:air" for h in range(y + 1, top[x, z] + 1))
            if "copper" in f or sky and y > 2: out[c] = city("tile")
            elif c in walls: out[c] = city("tile" if f != "deepslate_tile" else "ashlar")
        elif f in DARK and y > 3 and (c not in walls or k in ("stairs", "slab") or any((x + a, y, z + b) in roofs or part.get((x + a, y, z + b), ("", ""))[:2] == (f, "stairs") for a, b in sides)): out[c] = city("tile" if k == "cube" else "ashlar_wall" if k == "wall" else "tile_" + k) + p     # lem strechy
        elif cells[c].startswith("minecraft:cherry_") and k in ("stairs", "slab"): out[c] = "minecraft:dark_oak_" + k + p
        elif cells[c] == "minecraft:cherry_planks": out[c] = "minecraft:dark_oak_planks"
        elif y <= 1 and f in DARK: continue              # tmavý sokel ostáva
        elif k in ("stairs", "slab", "wall") and f in PLASTER + STONE and y > 1: out[c] = city("ashlar_" + k) + p
        elif c in plaster: out[c] = city("plaster")
        elif c in walls and k == "cube": out[c] = city("ashlar")
    if venue in TIMBERED: timber(cells, plaster, out)
    return out


def timber(cells, plaster, out):
    """Hrazdenie na omietke poschodí: vzpery pri oknách a nárožiach, kríže uprostred dlhších stien."""
    empty = lambda c: cells.get(c, "minecraft:air") == "minecraft:air"
    for x, y, z in plaster:
        if y < 5: continue
        for (a, b), (u, v) in (((0, 1), (1, 0)), ((0, -1), (-1, 0)), ((1, 0), (0, -1)), ((-1, 0), (0, 1))):      # von, doprava pri pohľade zvonka
            if not empty((x + a, y, z + b)): continue
            left, right = (x - u, y, z - v) in plaster, (x + u, y, z + v) in plaster
            part = "frame_cross" if left and right and (x * u + z * v) % 3 == 0 else "frame_rails" if left and right else "frame_brace" if right else "frame_brace_alt" if left else "frame"
            out[x, y, z] = city(part)
            break


def main():
    for f in sorted(DATA.glob("*.txt")):
        venue = f.stem
        if not re.fullmatch(r"(banka|investicna)\d+", venue): continue          # ostatné majú jediný vzhľad
        pal, cells = [], {}
        for line in f.read_text().splitlines():
            t = line.split(" ")
            if t[0] == "P": pal.append(t[1])
            elif t[0] == "B":
                for i in range(int(t[4])): cells[int(t[1]) + i, int(t[2]), int(t[3])] = pal[int(t[5])]
        new = restyle(venue, cells)
        index, lines, run = {}, [], None
        for (x, y, z), s in sorted(new.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
            q = index.setdefault(s, len(index))
            if run and run[1:3] == [y, z] and run[4] == q and run[0] + run[3] == x: run[3] += 1; continue
            if run: lines.append("B " + " ".join(map(str, run)))
            run = [x, y, z, 1, q]
        lines.append("B " + " ".join(map(str, run)))
        (DATA / f"{venue}_{CITY}.txt").write_text("\n".join(["P " + s for s in index] + lines) + "\n")
        print(venue, dict(Counter(s.split("[")[0].split("city_" + CITY + "_")[-1] for s in new.values()).most_common(6)))


if __name__ == "__main__": main()
