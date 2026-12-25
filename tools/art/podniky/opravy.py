#!/usr/bin/env python3
"""Opravy hotových plánov po kontrole budov (scéna `prehliadka`): dvere do otvorených portálov, voľná hlava nad schodmi, výťahy na galériu.

Čísla tvarov sady sa nemenia, preto ostanú v poriadku aj budovy v existujúcich svetoch. Spúšťa sa po `dvere.py`; druhé spustenie už nič nezmení.
"""
import json, re
from dvere import DATA, RES, read, write

PANE = "minecraft:glass_pane[north=false,south=false,east=true,west=true]"
LIFT = "realms_economy:lift"
# Otvor vchodu: x od–do, z, horný rad skla, drevo alebo kov dverí podľa farby budovy.
PORTALS = {"banka5": (-1, 1, 10, 3, "waxed_copper_door"), "investicna2": (-1, 1, 8, 3, "waxed_oxidized_copper_door")}
LIFTS = {"investicna2": [(-4, 0, 6), (-4, 5, 6), (4, 0, 6), (4, 5, 6)]}
BEAMS = ("banka1", "investicna1", "investicna5")         # stropný trám ostal visieť v otvore schodiska
# Spodok horného ramena schodiska, o ktorý hráč pri výstupe udrel hlavou.
REMOVE = {"banka1": [(4, 4, -3)], "investicna6": [(2, 10, 1), (2, 11, 0), (2, 12, -1)],
          "burza1": [(-11, y, 5) for y in range(8, 12)] + [(-11, 11, 4), (-11, 11, 6)],       # regál stál v ústí schodiska na galériu
          "poistovna4": [(5, 15, -7)],                }   # dverný otvor bol vysoký len jeden blok
# Obrazy, ktoré viseli vo vzduchu bez steny za sebou (jedna bunka z každého).
PICTURES = {"investicna1": [(-2, 12, 2), (3, 12, 0)], "investicna3": [(0, 14, -4), (6, 14, 0), (-6, 14, 4)], "investicna8": [(-4, 8, -2)],
            "poistovna1": [(-2, 7, -2)], "poistovna4": [(-12, 15, 1), (15, 15, 1), (-12, 15, 4)]}
# Luster visel vo vzduchu; tmavé kúty.
ADD = {"banka4": {(0, 23, 0): "realms_economy:biz_lamp[facing=south,part=188]", (0, 24, 0): "realms_economy:biz_lamp[facing=south,part=188]"},
       "investicna3": {c: "minecraft:light[level=13]" for c in ((6, 10, -3), (-7, 10, -2))}}


# Zamurované prázdne povaly: jedna bunka na podlahe každej. Dostanú rebrík, svetlo a zásoby.
ATTICS = {"banka2": [(-5, 11, 2)], "banka8": [(5, 12, 1)], "poistovna9": [(8, 6, 2)], "poistovna10": [(7, 12, 1)], "investicna5": [(9, 46, 1), (-14, 36, 2)]}
SIDES = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}
THIN = ("stairs", "slab", "pane", "fence", "wall", "trapdoor", "_door", "ladder", "light", "carpet", "lantern", "button", "leaves")


def full(state):
    return bool(state) and state.startswith("minecraft:") and not any(t in state for t in THIN)


def attic(cells, seed):
    """Rebrík pri stene z poschodia nižšie, lucerny a sudy s knihami po obvode povaly; prechod ostane voľný."""
    y = seed[1]
    free = lambda x, q, z: not cells.get((x, q, z)) or "minecraft:light[" in cells[x, q, z]
    room, todo = set(), [(seed[0], seed[2])]
    while todo:
        x, z = todo.pop()
        if (x, z) in room or not free(x, y, z) or not free(x, y + 1, z) or not full(cells.get((x, y - 1, z))): continue
        room.add((x, z))
        todo += [(x + a, z + b) for a, b in SIDES.values()]
    best = None
    for x, z in sorted(room):
        for f, (a, b) in SIDES.items():                  # rebrík hľadí smerom f, stena je za ním
            q = y - 2                                    # stropná rímsa pri stene rebríku ustúpi
            clear = lambda i, k, j: free(i, k, j) or "_carpet" in cells[i, k, j] or k >= y - 3 and "biz_own_" in cells[i, k, j]
            wall = full(cells.get((x - a, q, z - b)))    # kde nie je stena, drží rebrík drevený stĺp
            while clear(x, q, z) and (full if wall else lambda v: not v or "biz_own_" in v or "light[" in v or "_carpet" in v)(cells.get((x - a, q, z - b))) and y - q < 9: q -= 1
            floor = cells.get((x, q, z))
            if not full(floor) or y - q < 5 or not full(cells.get((x - a, y - 1, z - b))): continue
            if not (free(x + a, q + 2, z + b) and (free(x + a, q + 1, z + b) or "_carpet" in cells[x + a, q + 1, z + b])) or (x + a, z + b) not in room: continue
            score = sum((x + i, z + j) in room for i in (-1, 0, 1) for j in (-1, 0, 1))
            score += 100 * wall
            if best is None or score > best[0]: best = (score, x, z, f, q)
    if best is None: raise SystemExit(f"povala {seed}: rebrík nemá miesto")
    score, x, z, f, q = best
    if score < 100:
        for k in range(q + 1, y - 1): cells[x - SIDES[f][0], k, z - SIDES[f][1]] = "minecraft:stripped_dark_oak_log[axis=y]"
    for k in range(q + 1, y): cells[x, k, z] = f"minecraft:ladder[facing={f},waterlogged=false]"
    near = {(x + i, z + j) for i in range(-2, 3) for j in range(-2, 3)}
    edge = [c for c in sorted(room) if c not in near and any((c[0] + a, c[1] + b) not in room for a, b in SIDES.values())]
    goods = ("barrel[facing=up,open=false]", "bookshelf", "barrel[facing=north,open=false]", "bookshelf", None, "barrel[facing=up,open=false]", None)
    for i, (cx, cz) in enumerate(edge):
        g = goods[i % len(goods)]
        if not g: continue
        cells[cx, y, cz] = "minecraft:" + g
        if i % len(goods) == 0: cells[cx, y + 1, cz] = "minecraft:lantern[hanging=false,waterlogged=false]"
    inner = [c for c in sorted(room) if c not in near and c not in edge]
    for cx, cz in inner[len(inner) // 2::25]: cells[cx, y + 1, cz] = "minecraft:light[level=14]"
    print("  povala", seed, "miest", len(room), "rebrík", (x, q + 1, z), f)


def boxes(state):
    m = re.fullmatch(r"realms_economy:(biz_\w+)\[facing=(\w+),part=(\d+)\]", state or "")
    if not m: return []
    model = json.loads((RES / f"assets/realms_economy/blockstates/{m[1]}.json").read_text())["variants"].get(f"facing={m[2]},part={m[3]}")
    if not model: return []
    return [(e["from"], e["to"]) for e in json.loads((RES / f"assets/realms_economy/models/{model['model'].split(':')[1]}.json").read_text()).get("elements", [])]


def beam(state):
    """Stropný trám: celý v hornej tretine bloku a uprostred jeho hĺbky (nie rímsa pri stene)."""
    b = boxes(state)
    return bool(b) and "biz_own" in state and all(p[1] >= 10 and p[2] >= 5 and q[2] <= 11 for p, q in b)


def fix(venue):
    cells, rest = read(DATA / f"{venue}.txt")
    before = dict(cells)
    for x, y, z in [] if venue not in BEAMS else [c for c, s in cells.items() if s.startswith("realms_economy:biz_own_9[") and beam(s)]:
        over = cells.get((x, y + 1, z), "")
        stairs = any("_stairs[" in cells.get((x + dx, y + dy, z), "") for dx in range(-3, 4) for dy in (-3, -2, -1, 0, 1))
        if stairs and (not over or over.startswith("realms_economy:biz_own")): del cells[x, y, z]
    for c in REMOVE.get(venue, []): cells.pop(c, None)
    for seed in PICTURES.get(venue, []):
        facing, queue = cells.get(seed, "").split(",")[0], [seed]
        while facing and queue:
            x, y, z = c = queue.pop()
            if not cells.get(c, "").startswith(facing + ","): continue
            del cells[c]
            queue += [(x - 1, y, z), (x + 1, y, z), (x, y - 1, z), (x, y + 1, z), (x, y, z - 1), (x, y, z + 1)]
    cells.update(ADD.get(venue, {}))
    if not any("minecraft:ladder" in v for v in cells.values()):
        for seed in ATTICS.get(venue, []): attic(cells, seed)
    for c in LIFTS.get(venue, []): cells[c] = LIFT
    if venue in PORTALS:
        x0, x1, z, glass, door = PORTALS[venue]
        for x in range(x0, x1 + 1):
            for y in (1, 2):
                cells[x, y, z] = f"minecraft:{door}[facing=north,half={'upper' if y == 2 else 'lower'},hinge={'right' if x == x1 else 'left'},open=false]"
            cells[x, glass, z] = PANE
        for x in (x0 - 1, x1 + 1):                       # popri krídlach ostávala škára, ktorou sa dalo prejsť
            if venue == "banka5": cells.update({(x, y, z): PANE for y in range(1, glass + 1)})
    if cells == before: return 0
    write(DATA / f"{venue}.txt", cells, rest)
    city = DATA / f"{venue}_finance.txt"
    if city.exists():                                    # vzhľad mesta smie meniť len bloky, ktoré ostali rovnaké
        same, tail = read(city)
        keep = {c: s for c, s in same.items() if cells.get(c) == before.get(c)}
        if keep != same: write(city, keep, tail)
    return sum(cells.get(c) != before.get(c) for c in set(cells) | set(before))


if __name__ == "__main__":
    for f in sorted(DATA.glob("*[0-9].txt")):
        n = fix(f.stem)
        if n: print(f.stem, n)
