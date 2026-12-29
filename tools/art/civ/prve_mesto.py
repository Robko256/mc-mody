#!/usr/bin/env python3
"""Prvé mesto (docs/civilization/39): pôdorys menšieho mesta s námestím, sieťou ulíc, štvrťami a hradbami.

Použitie: python3 tools/art/civ/prve_mesto.py [nahlad.png]   (deterministické)
Zapíše data/realms_civilization/prve_mesto.txt, ktorý v hre číta FirstTown. Súradnice sú voči severnému okraju námestia (0, 0),
x na východ, z na juh. Stavba stojí pred bodom `front`: predná hrana jej pozemku leží na ňom a pozerá smerom `facing`.
Nástroj skončí chybou, keď sa čokoľvek prekrýva alebo stojí v ulici.
"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
CIV = ROOT / "civilization/src/main/resources/data/realms_civilization"
ECO = ROOT / "economy/src/main/resources/data/realms_economy/podniky"
OUT = CIV / "prve_mesto.txt"

SIZE = (74, -62, 112)                       # polovica šírky, sever, juh zarovnanej plochy
WALL = (-66, -55, 66, 104)
N, S, E, W = "NORTH", "SOUTH", "EAST", "WEST"

# --------------------------------------------------------------------------------------------- stavby osady
LOTS = [
    # Námestie: radnica, pokladnica a tržnica na severe
    ("trade_town_hall_k", 0, -1, S), ("trade_warehouse_k", 52, -28, S), ("trade_treasury_k", -21, -1, S), ("trade_market_k", 23, -1, S),
    # Severný rad pod hradbami, za ním mestské záhrady
    ("trade_farm_k", -51, -28, S), ("trade_house_ka", -35, -28, S), ("trade_large_house_ka", -21, -28, S), ("trade_house_kc", -8, -28, S),
    ("trade_house_kb", 9, -28, S), ("trade_large_house_kc", 22, -28, S), ("trade_house_kd", 36, -28, S),
    # Západná štvrť remesiel
    ("trade_smithy_k", -46, -11, E), ("trade_builder_k", -46, 14, E), ("trade_large_house_kb", -46, 40, E), ("trade_house_kc", -46, 54, E),
    # Východná štvrť
    ("trade_office_k", 46, -11, W), ("trade_guardhouse_k", 46, 14, W), ("trade_large_house_kd", 46, 40, W), ("trade_house_ka", 46, 54, W),
    # Domy chrbtom k obchodnej ulici
    ("trade_large_house_kc", -38, 40, W), ("trade_house_kd", -38, 54, W), ("trade_large_house_ka", 38, 40, E), ("trade_house_kb", 38, 54, E),
    # Kostolná štvrť na juhu
    ("trade_church_k", -18, 70, N), ("trade_kitchen_k", -38, 70, N), ("trade_bakery_k", -55, 70, N),
    ("trade_school_k", 19, 70, N), ("trade_baths_k", 44, 70, N), ("trade_house_kd", 6, 96, W),
]

# Podniky: na obchodnej ulici voľná budova presne oproti pekárni konkurenta, na námestí krčma a reštaurácia
SHOPS = [("VACANT", "pekaren1", 6, 40, W), ("RIVAL_BAKERY", "pekaren1", -6, 40, E), ("RIVAL_TAVERN", "krcma1", -18, 15, E),
         ("RIVAL_TAILOR", "krajcir1", -6, 55, E), ("RESTAURANT", "restauracia1", 18, 15, W), ("FORGE", "vyhna1", 6, 56, W)]

ROADS = [(0, 28, 0, 111), (0, 1, 0, 28), (0, -24, 0, -61), (0, 28, -73, 28), (0, 28, 73, 28), (0, 2, -42, 2), (0, 2, 42, 2),
         (-42, 2, -42, -24), (42, 2, 42, -24), (-42, -24, 42, -24), (-42, 2, -42, 66), (42, 2, 42, 66), (0, 66, -56, 66), (0, 66, 54, 66)]

# Dlažba: pevná plocha od domu k domu
PAVE = [(-19, 0, 19, 31), (-5, 30, 5, 103), (-2, -54, 2, -21), (-65, 25, 65, 32), (-45, 0, 45, 5), (-45, -28, -39, 69), (39, -28, 45, 69),
        (-58, -27, 58, -20), (-61, 64, 58, 69), (-5, 95, 20, 101)]
STREETS = [(-4, 31, 4, 101), (-2, -52, 2, -28), (-65, 26, -18, 30), (18, 26, 65, 30), (-44, 5, -40, 25), (40, 5, 44, 25), (-44, -20, -40, -1), (40, -20, 44, -1),
           (-44, 31, -40, 63), (40, 31, 44, 63), (-58, -27, 58, -21), (-61, 64, 58, 69)]
FIELDS = [("WHEAT", -41, -51, -23, -44), ("CARROT", -21, -51, -4, -44), ("POTATO", 4, -51, 30, -44)]


def box(path):
    """Obrys plánu v rovine: x0, x1, z0, z1 (pozemok, rovnako ako ho počíta hra)."""
    x0 = z0 = 10 ** 6; x1 = z1 = -x0; air = set(); i = 0; cells = {}; pal = []
    for l in path.read_text().splitlines():
        p = l.split()
        if not p: continue
        if p[0] == "P": pal.append(l[2:])
        elif p[0] == "B":
            x, y, z, n, q = map(int, p[1:6])
            if pal[q].startswith("minecraft:air"): continue
            x0, x1, z0, z1 = min(x0, x), max(x1, x + n - 1), min(z0, z), max(z1, z)
            for k in range(n):
                if (x + k, z) not in cells or cells[x + k, z][0] <= y: cells[x + k, z] = (y, pal[q])
    return (x0, x1, z0, z1), cells


def turn(x, z, f): return {S: (x, z), N: (-x, -z), W: (-z, x), E: (z, -x)}[f]


def place(b, x, z, f, centred):
    pts = [turn(a, c, f) for a in b[:2] for c in b[2:]]
    x0, x1, z0, z1 = min(p[0] for p in pts), max(p[0] for p in pts), min(p[1] for p in pts), max(p[1] for p in pts)
    if centred:
        mx, mz = (x0 + x1) // 2, (z0 + z1) // 2
        ox, oz = {N: (x - mx, z - z0), S: (x - mx, z - z1), W: (x - x0, z - mz), E: (x - x1, z - mz)}[f]
    else:
        d = turn(0, b[3], f); ox, oz = x - d[0], z - d[1]
    return (ox, oz), (x0 + ox, z0 + oz, x1 + ox, z1 + oz)


def hit(a, b): return a[0] <= b[2] and b[0] <= a[2] and a[1] <= b[3] and b[1] <= a[3]


# --------------------------------------------------------------------------------------------- scéna
class Scene:
    def __init__(self): self.b = {}

    def set(self, x, y, z, s): self.b[x, y, z] = s

    def stall(self, x, z, f, colour, goods):
        """Stánok 5 × 3: štyri stĺpy, škridlová sedlová strecha, pult s tovarom, vzadu sudy. Predáva sa smerom `f`."""
        K = "realms_civilization:korun_"; back = {N: S, S: N, E: W, W: E}[f]
        def at(a, y, c, s, **k):
            dx, dz = turn(a, c, f); self.set(x + dx, y, z + dz, s)
        for a in (-2, 2):
            for c in (-1, 1):
                for y in (0, 1): at(a, y, c, "minecraft:dark_oak_fence")
        for a in range(-2, 3):
            at(a, 2, 1, f"{K}{colour}_slope[facing={back.lower()}]"); at(a, 2, -1, f"{K}{colour}_slope[facing={f.lower()}]")
            at(a, 2, 0, K + "boards"); at(a, 3, 0, f"{K}{colour}_slab[type=bottom]")
        for a in (-1, 0, 1): at(a, 0, 1, goods[a + 1])
        at(-1, 0, -1, "minecraft:barrel[facing=up]"); at(1, 0, -1, "minecraft:barrel[facing=up]")

    def lamp(self, x, z):
        for y in range(3): self.set(x, y, z, "realms_civilization:street_post")
        self.set(x, 3, z, "realms_civilization:street_lamp")

    def tree(self, x, z):
        """Mladá čerešňa v kamennom ráme."""
        for a in (-1, 0, 1):
            for c in (-1, 0, 1):
                if a or c: self.set(x + a, 0, z + c, "realms_civilization:town_marble_slab[type=bottom]")
        for y in range(5): self.set(x, y, z, "minecraft:cherry_log")
        for y in range(3, 7):
            r = {3: 2, 4: 2, 5: 1, 6: 1}[y]
            for a in range(-r, r + 1):
                for c in range(-r, r + 1):
                    if abs(a) + abs(c) > r + (r > 1) - (y == 6) or (x + a, y, z + c) in self.b: continue
                    self.set(x + a, y, z + c, "minecraft:cherry_leaves[persistent=true]")

    def bench(self, x, z, f):
        dx, dz = turn(1, 0, f)
        for k in (0, 1): self.set(x + k * abs(dx), 0, z + k * abs(dz), f"realms_civilization:street_bench[facing={f.lower()}]")

    def crates(self, x, z, k=0):
        for (a, y, c), s in {(0, 0, 0): "barrel[facing=up]", (1, 0, 0): "hay_block", (0, 1, 0): "barrel[facing=up]", (0, 0, 1): "spruce_planks"}.items():
            self.set(x + (a if k % 2 == 0 else -a), y, z + (c if k < 2 else -c), "minecraft:" + s)


def street_things(s, boxes, doors):
    """Lampy striedavo po oboch krajoch ulíc, medzi nimi kvetináče a lavičky; pred vchodmi a na križovatkách nič."""
    lanes = [((x0 + x1) // 2, z0, (x0 + x1) // 2, z1, (x1 - x0) // 2) if x1 - x0 < z1 - z0 else (x0, (z0 + z1) // 2, x1, (z0 + z1) // 2, (z1 - z0) // 2) for x0, z0, x1, z1 in STREETS]
    def free(x, z, me):
        if any(r[0] <= x <= r[2] and r[1] <= z <= r[3] for _, r in boxes): return False
        if any(abs(x - a) + abs(z - c) <= 4 for a, c in doors): return False
        if any(q != me and q[0] - 1 <= x <= q[2] + 1 and q[1] - 1 <= z <= q[3] + 1 for q in STREETS): return False
        return not any((x + a, 0, z + c) in s.b for a in (-1, 0, 1) for c in (-1, 0, 1)) and abs(x) < 62 and -51 < z < 100
    for me, (x0, z0, x1, z1, half) in zip(STREETS, lanes):
        along = x0 != x1; n = (x1 - x0) if along else (z1 - z0); side = 1; last = -9
        for k in range(2, n - 1):
            if k - last < 7: continue
            x, z = (x0 + k, z0 + side * half) if along else (x0 + side * half, z0 + k)
            face = (N if side > 0 else S) if along else (W if side > 0 else E)
            if not free(x, z, me): continue
            s.lamp(x, z); last = k
            for d, what in ((2, "pot"), (4, "bench")):
                a, c = (x + d, z) if along else (x, z + d)
                e, g = (a + 1, c) if along else (a, c + 1)
                if what == "pot" and free(a, c, me): s.set(a, 0, c, "realms_civilization:street_planter[facing=%s]" % face.lower())
                elif what == "bench" and half > 2 and free(a, c, me) and free(e, g, me): s.bench(a, c, face)
            side = -side
    # Vlajočky naprieč obchodnou ulicou
    for z in (33, 48, 63):
        for x in (-4, 4):
            for y in range(4): s.set(x, y, z, "realms_civilization:street_post")
        for x in range(-3, 4): s.set(x, 3, z, "realms_civilization:town_garland[facing=south]")


def scene(boxes, doors):
    s = Scene()
    food = ["minecraft:pumpkin", "minecraft:hay_block", "minecraft:melon"]
    ware = ["minecraft:barrel[facing=up]", "minecraft:spruce_planks", "minecraft:barrel[facing=up]"]
    # Trh na južnej polovici námestia, stred ostáva voľný pre ulicu od radnice
    s.stall(-12, 21, S, "tile", food); s.stall(12, 21, S, "tile", ware)
    s.stall(-6, 21, S, "tile_plum", ware); s.stall(6, 21, S, "tile_plum", food)
    for x in (-12, 12): s.tree(x, 9)
    for x in (-9, 9): s.bench(x - 1, 13, S)
    for x in (-15, 15):
        for z in (6, 24): s.lamp(x, z)
    # Dvory medzi radmi domov
    for i, (x, z) in enumerate(((-35, -10), (36, -10), (-34, -5), (37, -16), (-61, 58), (61, 4), (30, 95), (-50, 95), (-34, 97))): s.crates(x, z, i % 4)
    for x, z in ((-35, -15), (37, -5), (-54, 96), (-40, 98), (55, 98), (24, 95)): s.tree(x, z)
    street_things(s, boxes, doors)
    return s.b


def main():
    boxes = []; doors = []; tops = {}
    for kind, items in (("LOT", LOTS), ("SHOP", SHOPS)):
        for it in items:
            plan, x, z, f = it[-4:]
            path = (CIV / "stavby" if kind == "LOT" else ECO) / f"{plan}.txt"
            b, cells = box(path)
            (ox, oz), r = place(b, x, z, f, kind == "LOT")
            boxes.append((it[0] + ("" if kind == "LOT" else " (podnik)"), r))
            d = turn(0, b[3] + 1, f); doors.append((ox + d[0], oz + d[1]))
            for (a, c), v in cells.items():
                dx, dz = turn(a, c, f); tops[ox + dx, oz + dz] = v
    bad = [f"{a[0]} × {b[0]}" for i, a in enumerate(boxes) for b in boxes[i + 1:] if hit(a[1], b[1])]
    for n, r in boxes:
        for x0, z0, x1, z1 in ROADS:
            lane = (min(x0, x1) - 1, min(z0, z1) - 1, max(x0, x1) + 1, max(z0, z1) + 1)
            if hit(r, lane): bad.append(f"{n} {r} stojí v ulici {lane}")
        for k, *q in FIELDS:
            if hit(r, q): bad.append(f"{n} × pole {k}")
        if not (r[0] > WALL[0] + 2 and r[2] < WALL[2] - 2 and r[1] > WALL[1] + 2 and r[3] < WALL[3] - 2): bad.append(f"{n} {r} × hradby")
    for k, *q in FIELDS:
        if not (q[0] > WALL[0] + 2 and q[2] < WALL[2] - 2 and q[1] > WALL[1] + 2): bad.append(f"pole {k} × hradby")
    sc = scene(boxes, doors)
    for x, y, z in sc:
        for n, r in boxes:
            if r[0] <= x <= r[2] and r[1] <= z <= r[3]: bad.append(f"ozdoba {x},{y},{z} v {n}")
    if bad: print("\n".join(sorted(set(bad)))); 
    lines = ["SIZE %d %d %d" % SIZE, "WALL %d %d %d %d" % WALL]
    lines += ["LOT %s %d %d %s" % l for l in LOTS] + ["SHOP %s %d %d %s" % (s[0], *s[2:]) for s in SHOPS]
    lines += ["ROAD %d %d %d %d" % r for r in ROADS] + ["PAVE %d %d %d %d" % p for p in PAVE] + ["FIELD %s %d %d %d %d" % f for f in FIELDS]
    pal = {}
    for (x, y, z), st in sorted(sc.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
        q = pal.setdefault(st, len(pal))
        if q == len(pal) - 1 and f"P {st}" not in lines: lines.append(f"P {st}")
        lines.append(f"B {x} {y} {z} {q}")
    OUT.write_text("\n".join(lines) + "\n")
    print(f"{len(LOTS)} stavieb, {len(SHOPS)} podnikov, {len(sc)} blokov scény")
    if len(sys.argv) > 1: preview(sys.argv[1], tops, sc, boxes)
    sys.exit(1 if bad else 0)


def preview(out, tops, sc, boxes):
    from PIL import Image, ImageDraw
    k, (h, n, s) = 7, SIZE
    im = Image.new("RGB", ((2 * h + 1) * k, (s - n + 1) * k), (120, 140, 84)); d = ImageDraw.Draw(im)
    R = lambda x0, z0, x1, z1, c: d.rectangle(((x0 + h) * k, (z0 - n) * k, (x1 + h + 1) * k - 1, (z1 - n + 1) * k - 1), fill=c)
    R(WALL[0] + 3, -40, WALL[2] - 3, WALL[3] - 3, (150, 134, 112))
    for p in PAVE: R(*p, (205, 198, 182))
    for x0, z0, x1, z1 in ROADS: R(min(x0, x1) - 1, min(z0, z1) - 1, max(x0, x1) + 1, max(z0, z1) + 1, (222, 214, 196))
    for _, *q in FIELDS: R(*q, (200, 170, 80))
    a, b, c, e = WALL
    for q in ((a - 1, b - 1, c + 1, b + 1), (a - 1, e - 1, c + 1, e + 1), (a - 1, b, a + 1, e), (c - 1, b, c + 1, e)): R(*q, (110, 108, 104))
    import hashlib
    for (x, z), (y, st) in tops.items():
        n0 = st.split("[")[0]; g = min(1, .55 + y / 40)
        base = (178, 84, 60) if "tile" in n0 or "roof" in n0 or "copper" in n0 else (196, 184, 160) if y < 1 else (170, 120, 90)
        R(x, z, x, z, tuple(int(v * g) for v in base))
    for (x, y, z), st in sorted(sc.items(), key=lambda i: i[0][1]): R(x, z, x, z, (230, 150, 170) if "cherry" in st else (190, 60, 50) if "korun_tile" in st else (90, 70, 50))
    for name, r in boxes: d.text(((r[0] + h) * k + 4, (r[1] - n) * k + 4), name.replace("trade_", ""), fill=(255, 255, 255))
    im.save(out)


if __name__ == "__main__": main()
