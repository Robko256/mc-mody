#!/usr/bin/env python3
"""Detaily na domoch osady: kvetináče pod oknami a drobnosti pri múre (docs/civilization/28).

Použitie: python3 tools/art/civ/detaily.py [plán …]   (bez mien všetky plány okrem Hlavného mesta).
Spúšťa sa po `okolie.py`. Pod okno zvonka zavesí debničku (listy s kvetmi, spredu padacie dvierka), na dvor k múru položí
kopu dreva alebo balíky sena. Listy a seno sú pre staviteľa zadarmo, dvierka a polená stoja pár kusov dreva.
Dvere, hranice plánu ani vnútro sa nemenia. Dá sa spustiť opakovane, výsledok je rovnaký.
"""
import sys, zlib
from collections import deque
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from okolie import RES, STYLE, base, soft

DIRS = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
BOX = {"craft": "flowering_azalea_leaves[persistent=true]", "trade": "flowering_azalea_leaves[persistent=true]", "finance": "flowering_azalea_leaves[persistent=true]",
       "harbor": "azalea_leaves[persistent=true]", "industry": "azalea_leaves[persistent=true]", "university": "flowering_azalea_leaves[persistent=true]"}
# Zameranie: čo leží na dvore (drevo kopy, alebo seno).
YARD = {"craft": ("pile", "hay"), "trade": ("hay", "pile"), "finance": (), "harbor": ("pile",), "industry": ("pile", "pile"), "university": ()}


def load(pid):
    pal, B = [], {}
    for line in (RES / (pid + ".txt")).read_text().splitlines():
        if line.startswith("P "): pal.append(line[2:])
        elif line.startswith("B "):
            x, y, z, n, q = map(int, line.split()[1:])
            for i in range(n): B[x + i, y, z] = pal[q]
    return B


def save(pid, B):
    pal, lines, run = {}, [], None
    for (x, y, z), s in sorted(B.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
        q = pal.setdefault(s, len(pal))
        if run and run[1:3] == [y, z] and run[4] == q and run[0] + run[3] == x: run[3] += 1; continue
        if run: lines.append("B " + " ".join(map(str, run)))
        run = [x, y, z, 1, q]
    lines.append("B " + " ".join(map(str, run)))
    (RES / (pid + ".txt")).write_text("\n".join(["P " + s for s in pal] + lines) + "\n")


def outside(B, x0, z0, x1, z1):
    """Voľné bunky, do ktorých sa dá dostať zvonka (nie izby)."""
    y0, y1 = 0, max(c[1] for c in B) + 1
    seen, todo = set(), deque()
    for x in range(x0 - 1, x1 + 2):
        for z in range(z0 - 1, z1 + 2):
            if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1): seen.add((x, y1, z)); todo.append((x, y1, z))
    while todo:
        x, y, z = todo.popleft()
        for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
            n = (x + a, y + b, z + c)
            if n in seen or not (x0 - 1 <= n[0] <= x1 + 1 and z0 - 1 <= n[2] <= z1 + 1 and y0 <= n[1] <= y1): continue
            if n in B and not soft(B[n]): continue
            seen.add(n); todo.append(n)
    return seen


def wood(B):
    for s in B.values():
        if "_trapdoor[" in s and "iron" not in s: return base(s).replace("_trapdoor", "")
    for s in B.values():
        if base(s).endswith("_log") and "stripped" not in s: return base(s).replace("_log", "")
    return "spruce"


def details(pid, row):
    kind = pid.split("_")[0]
    if kind == "capital": return 0
    B = load(pid)
    x0, z0, x1, z1 = map(int, row[3:7])
    out = outside(B, x0, z0, x1, z1)
    doors = [c for c, s in B.items() if "_door[" in s and "trapdoor" not in s]
    near_door = lambda x, y, z, r: any(abs(x - a) + abs(z - c) <= r and abs(y - b) <= 2 for a, b, c in doors)
    inb = lambda x, z: x0 <= x <= x1 and z0 <= z <= z1
    free = lambda c: c not in B or (soft(B[c]) and not base(B[c]).endswith("_leaves"))
    w, added = wood(B), 0
    # Debničky pod oknami.
    for (x, y, z), s in sorted(B.items()):
        if not base(s).endswith("glass_pane") or not 1 <= y <= 7: continue
        below = B.get((x, y - 1, z))
        if below is None or soft(below) or base(below).endswith("glass_pane") or "_door[" in below: continue
        if zlib.crc32(f"{pid}:okno:{x}:{y}:{z}".encode()) % 10 >= 7: continue
        if any(base(B.get((x + dx, y - 1, z + dz), "")).endswith("azalea_leaves") for dx, dz in DIRS.values()): continue   # už má
        for f, (dx, dz) in DIRS.items():
            a, b, top = (x + dx, y - 1, z + dz), (x + 2 * dx, y - 1, z + 2 * dz), (x + dx, y, z + dz)
            if a not in out or top not in out or not free(a) or not free(top) or not inb(*a[::2]) or near_door(*a, 2): continue
            if any(B.get((a[0], a[1] - k, a[2])) and not soft(B[a[0], a[1] - k, a[2]]) for k in (1, 2)) and y - 1 > 0: continue   # nad strieškou či schodmi nie
            B[a] = "minecraft:" + BOX[kind]
            added += 1
            if b in out and free(b) and inb(*b[::2]) and not near_door(*b, 2):
                B[b] = f"minecraft:{w}_trapdoor[facing={f},half=bottom,open=true,powered=false]"
            break
    # Dvor: kopa dreva alebo seno pri múre, najviac jedna vec na každých pár blokov.
    prop = lambda s: s is not None and (base(s) == "hay_block" or (base(s).endswith("_log") and "axis=y" not in s))
    spots = []
    for (x, y, z), s in sorted(B.items()):
        if y != -1 or base(s) != "grass_block" or near_door(x, 0, z, 4): continue
        if not all(free((x, k, z)) and (x, k, z) in out for k in (0, 1)): continue
        for dx, dz in DIRS.values():
            wall = B.get((x + dx, 0, z + dz))
            if wall is None or soft(wall) or "fence" in wall or "_wall[" in wall or "glass_pane" in wall or "_door[" in wall: continue
            if not (free((x - dx, 0, z - dz)) and free((x - 2 * dx, 0, z - 2 * dz))): continue
            spots.append((zlib.crc32(f"{pid}:dvor:{x}:{z}".encode()), x, z, dx, dz))
            break
    kinds = YARD[kind]
    for h, x, z, dx, dz in sorted(spots):
        if not kinds or h % 100 >= 12: continue
        if any(prop(B.get((x + a, 0, z + b))) for a in range(-6, 7) for b in range(-6, 7)): continue
        what = kinds[h % len(kinds)]
        if what == "hay":
            B[x, 0, z] = "minecraft:hay_block[axis=y]"
            if h % 3 == 0: B[x, 1, z] = "minecraft:hay_block[axis=" + ("x" if dz else "z") + "]"
        else:
            ax = "x" if dz else "z"                               # polená ležia pozdĺž múru
            B[x, 0, z] = f"minecraft:{w}_log[axis={ax}]"
            sx, sz = (1, 0) if dz else (0, 1)
            n = (x + sx, 0, z + sz)
            wall2 = B.get((n[0] + dx, 0, n[2] + dz))
            if free(n) and base(B.get((n[0], -1, n[2]), "")) == "grass_block" and wall2 and not soft(wall2) and not near_door(*n, 3):
                B[n] = f"minecraft:{w}_log[axis={ax}]"
                B[x, 1, z] = f"minecraft:{w}_log[axis={ax}]"
        added += 1
    if added: save(pid, B)
    return added


if __name__ == "__main__":
    rows = [l.split(" ") for l in (RES / "stavby.txt").read_text().splitlines() if l.strip()]
    want = set(sys.argv[1:])
    print("pridané", sum(details(r[0], r) for r in rows if (not want or r[0] in want) and not r[0].endswith("house2")))
