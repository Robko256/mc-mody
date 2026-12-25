#!/usr/bin/env python3
"""Okolie stavieb osady: záhony, kríky a kvety na trávniku plánu (docs/civilization/28).

Použitie: python3 tools/art/civ/okolie.py [plán …]   (bez mien všetky plány v data/realms_civilization/stavby).
Okolo stavby pridá pás záhrady široký MARGIN blokov (trávnik, živý plot, chodník od dverí k ulici) a na trávnik zeleň.
Pridáva len to, čo je pre staviteľa zadarmo (build/Cost.free): cena stavby ani miesto dverí sa nemenia, hranice v stavby.txt
sa rozšíria o záhradu. Hlavné mesto (capital) je dláždené a záhradu nemá. Dá sa spustiť opakovane, výsledok je rovnaký.
Po `plany.py` a `palac.py` ho treba spustiť znova, až po ňom `detaily.py` (na plány s detailmi sa už nespúšťa).
"""
import sys, zlib
from pathlib import Path

RES = Path(__file__).resolve().parents[3] / "civilization/src/main/resources/data/realms_civilization/stavby"
SOFT = ("grass_block", "short_grass", "fern", "dirt", "coarse_dirt", "dirt_path", "gravel", "air", "water", "farmland")
FLOWERS = ("poppy", "dandelion", "allium", "azure_bluet", "oxeye_daisy", "cornflower", "red_tulip", "orange_tulip", "white_tulip", "pink_tulip", "lily_of_the_valley")
# Zameranie: listy kríkov (prvé sú najčastejšie) a kvety záhonov.
STYLE = {
    "craft": (("oak_leaves[distance=7,persistent=true]", "azalea_leaves[persistent=true]"), ("poppy", "dandelion", "oxeye_daisy")),
    "trade": (("azalea_leaves[persistent=true]", "flowering_azalea_leaves[persistent=true]"), ("red_tulip", "orange_tulip", "dandelion")),
    "finance": (("flowering_azalea_leaves[persistent=true]", "azalea_leaves[persistent=true]"), ("white_tulip", "lily_of_the_valley", "allium")),
    "harbor": (("spruce_leaves[distance=7,persistent=true]", "oak_leaves[distance=7,persistent=true]"), ("oxeye_daisy", "azure_bluet", "cornflower")),
    "industry": (("oak_leaves[distance=7,persistent=true]", "spruce_leaves[distance=7,persistent=true]"), ("dandelion", "azure_bluet")),
    "university": (("birch_leaves[distance=7,persistent=true]", "azalea_leaves[persistent=true]"), ("cornflower", "allium", "pink_tulip")),
    "capital": (("azalea_leaves[persistent=true]", "flowering_azalea_leaves[persistent=true]"), ("red_tulip", "white_tulip", "allium")),
}


def base(s): return s.split("[")[0].replace("minecraft:", "")
def soft(s): return s is None or base(s) in SOFT or base(s) in FLOWERS or base(s).endswith("_leaves") or "torch" in s or "carpet" in s


MARGIN = 2
SIDE = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}


def widen(pid, B, front, door):
    """Pás záhrady okolo stavby: trávnik, chodník od dverí k okraju a živý plot po obvode okrem strany do ulice."""
    hard = [c for c, s in B.items() if c[1] >= -1 and not soft(s)]
    hx0, hx1, hz0, hz1 = min(c[0] for c in hard), max(c[0] for c in hard), min(c[2] for c in hard), max(c[2] for c in hard)
    x0, x1, z0, z1 = (min(min(c[0] for c in B), hx0 - MARGIN), max(max(c[0] for c in B), hx1 + MARGIN),
                      min(min(c[2] for c in B), hz0 - MARGIN), max(max(c[2] for c in B), hz1 + MARGIN))
    dx, dz = SIDE[front]
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if hx0 <= x <= hx1 and hz0 <= z <= hz1: continue
            if any((x, y, z) in B for y in range(-1, 16)): continue
            B[x, -1, z] = "minecraft:grass_block"
    # Chodník: od dverí rovno k okraju záhrady, tri bloky široký.
    px, pz = door[0], door[2]
    strip = set()
    for k in range(0, 64):
        cx, cz = px + dx * k, pz + dz * k
        if not (x0 <= cx <= x1 and z0 <= cz <= z1): break
        for w in (-1, 0, 1): strip.add((cx + (w if dz else 0), cz + (w if dx else 0)))
    for x, z in strip:
        if base(B.get((x, -1, z), "")) == "grass_block" and not any((x, y, z) in B for y in range(0, 4)): B[x, -1, z] = "minecraft:dirt_path"
    # Živý plot na okraji: súvislé úseky s medzerami, rohy vyššie.
    leaves = "minecraft:" + STYLE[pid.split("_")[0]][0][0]
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (x0, x1) or z in (z0, z1)
            if not edge or base(B.get((x, -1, z), "")) != "grass_block" or (x, 0, z) in B: continue
            if (dx and x == (x1 if dx > 0 else x0)) or (dz and z == (z1 if dz > 0 else z0)): continue       # strana do ulice ostáva otvorená
            if any(abs(x - a) <= 1 and abs(z - b) <= 1 for a, b in strip): continue
            run = zlib.crc32(f"{pid}:plot:{(x + z) // 5}".encode()) % 10
            corner = x in (x0, x1) and z in (z0, z1)
            if run < 7 or corner:
                B[x, 0, z] = leaves
                if corner: B[x, 1, z] = leaves
    return x0, z0, x1, z1


def garden(pid, row=None):
    path = RES / (pid + ".txt")
    pal, B = [], {}
    for line in path.read_text().splitlines():
        if line.startswith("P "): pal.append(line[2:])
        elif line.startswith("B "):
            x, y, z, n, q = map(int, line.split()[1:])
            for i in range(n): B[x + i, y, z] = pal[q]
    bounds = None
    if row and pid.split("_")[0] != "capital":
        bounds = widen(pid, B, row[9], tuple(map(int, row[10:13])))
    leaves, flowers = STYLE[pid.split("_")[0]]
    doors = [c for c, s in B.items() if "_door[" in s and "trapdoor" not in s]
    lawn = sorted((x, z) for (x, y, z), s in B.items() if y == -1 and base(s) == "grass_block")
    added = 0
    for x, z in lawn:
        if any(B.get((x, y, z)) for y in range(0, 4)): continue                      # niečo tam stojí alebo je nad hlavou
        if any(abs(x - a) + abs(z - b) <= 3 and -1 <= y <= 2 for a, y, b in doors): continue   # vchod ostáva voľný
        wall = [(dx, dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)) if not soft(B.get((x + dx, 0, z + dz)))]
        fence = any("fence" in B.get((x + dx, 0, z + dz), "") or "_wall[" in B.get((x + dx, 0, z + dz), "") for dx, dz in wall)
        h = zlib.crc32(f"{pid}:{x}:{z}".encode()) % 1000
        put = None
        if wall and not fence:
            # Záhon pri múre: krík len tam, kde za ním ostáva voľný trávnik (nikdy nezúži prechod na nulu).
            dx, dz = wall[0]
            clear = soft(B.get((x - dx, 0, z - dz))) and soft(B.get((x - 2 * dx, 0, z - 2 * dz)))
            if h < 300 and clear: put = leaves[0 if h % 3 else 1]
            elif h < 520: put = flowers[h % len(flowers)]
            elif h < 640: put = "fern"
        elif h < 60: put = flowers[h % len(flowers)]
        elif h < 150: put = "short_grass"
        if put:
            B[x, 0, z] = "minecraft:" + put
            added += 1
    pal, lines, run = {}, [], None
    for (x, y, z), s in sorted(B.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
        q = pal.setdefault(s, len(pal))
        if run and run[1:3] == [y, z] and run[4] == q and run[0] + run[3] == x: run[3] += 1; continue
        if run: lines.append("B " + " ".join(map(str, run)))
        run = [x, y, z, 1, q]
    lines.append("B " + " ".join(map(str, run)))
    path.write_text("\n".join(["P " + s for s in pal] + lines) + "\n")
    return added, bounds


if __name__ == "__main__":
    lst = RES / "stavby.txt"
    rows = [l.split(" ") for l in lst.read_text().splitlines() if l.strip()]
    want = set(sys.argv[1:])
    total = 0
    for r in rows:
        if want and r[0] not in want or r[0].endswith("house2"): continue      # domy z domy.py majú vlastnú záhradu
        added, bounds = garden(r[0], r)
        if bounds: r[3:7] = map(str, bounds)
        total += added
    lst.write_text("\n".join(" ".join(r) for r in rows) + "\n")
    print("pridané", total)
