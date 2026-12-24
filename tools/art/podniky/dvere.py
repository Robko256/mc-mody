#!/usr/bin/env python3
"""Skutočné dvere namiesto nakreslených otvorených krídel v oblúkových vchodoch: `dvere.py` upraví hotové plány v mode.

Čísla tvarov sady sa nemenia, preto ostanú v poriadku aj budovy v existujúcich svetoch. Spúšťa sa po `plany.py` a pred `mesto.py`;
druhé spustenie už nič nezmení.
"""
import json, re, subprocess, sys
from pathlib import Path

RES = Path(__file__).resolve().parents[3] / "economy/src/main/resources"
DATA = RES / "data/realms_economy/podniky"
VENUES = ("banka4", "investicna3", "investicna5", "poistovna4")     # banka5 a investicna2 majú otvorený portál bez krídel
NAMES = {(0, 1): "south", (0, -1): "north", (1, 0): "east", (-1, 0): "west"}


def entrances(venue):
    """Bunky dverných otvorov: rovina steny a tri vrstvy za ňou, stĺpce −1 až w."""
    import lib, interier, banka, poistovna, investicna
    out = []

    def watch(fn):
        def run(f, *a, **k):
            if "door" in a or k.get("kind") == "door":
                w, h = a[0], a[1]
                out.append([[[f.cell(i, j, -d) for i in range(-1, w + 1)] for j in range(h)] for d in range(4)])
            return fn(f, *a, **k)
        return run
    lib._KLASIKA["arch"] = watch(lib._KLASIKA["arch"])
    lib.VENUES[venue]["fn"]()
    return out


def read(path):
    pal, cells, rest = [], {}, []
    for line in path.read_text().splitlines():
        p = line.split()
        if p[0] == "P": pal.append(line[2:])
        elif p[0] == "B":
            x, y, z, n, q = map(int, p[1:])
            for i in range(n): cells[x + i, y, z] = pal[q]
        else: rest.append(line)
    return cells, rest


def write(path, cells, rest):
    pal, lines, run = {}, [], None
    for (x, y, z), s in sorted(cells.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
        q = pal.setdefault(s, len(pal))
        if run and run[1:3] == [y, z] and run[4] == q and run[0] + run[3] == x: run[3] += 1; continue
        if run: lines.append("B " + " ".join(map(str, run)))
        run = [x, y, z, 1, q]
    lines.append("B " + " ".join(map(str, run)))
    path.write_text("\n".join(["P " + s for s in pal] + lines + rest) + "\n")


def leaf(state, axis):
    """Je v bunke len tenké krídlo (najviac 5 px v smere otvoru)? Sklo a rám nad dverami idú cez celú šírku."""
    m = re.fullmatch(r"realms_economy:(biz_(?:window|door))\[facing=(\w+),part=(\d+)\]", state or "")
    if not m: return False
    model = json.loads((RES / f"assets/realms_economy/blockstates/{m[1]}.json").read_text())["variants"][f"facing={m[2]},part={m[3]}"]["model"]
    boxes = json.loads((RES / f"assets/realms_economy/models/{model.split(':')[1]}.json").read_text())["elements"]
    turn = m[2] in ("east", "west")                     # model je kreslený pri pohľade na juh
    i = 0 if (axis == 0) != turn else 2
    return max(b["to"][i] for b in boxes) - min(b["from"][i] for b in boxes) <= 5


def fix(cells, layers):
    """Vráti počet osadených dverí."""
    plane, w = layers[0], len(layers[0][0]) - 2
    a, b = plane[0][1], layers[1][0][1]
    inward = (b[0] - a[0], b[2] - a[2])
    axis = 0 if inward[0] == 0 else 2                    # smer šírky otvoru
    behind = [tuple(c) for layer in layers[1:] for row in layer for c in row if leaf(cells.get(tuple(c)), axis)]
    if len(behind) < 2: return 0
    for c in behind: del cells[c]
    right = (-inward[1], inward[0])                      # doprava pri pohľade dnu
    n = min(w, 3 if w % 2 else 4)
    side = (w - n) // 2
    panes = "north=%s,south=%s,east=%s,west=%s" % (("true", "true", "false", "false") if right[0] == 0 else ("false", "false", "true", "true"))
    for j, row in enumerate(plane):
        cols = sorted((tuple(c) for c in row[1:-1]), key=lambda c: c[0] * right[0] + c[2] * right[1])
        for i, c in enumerate(cols):
            old = cells.get(c, "minecraft:air")
            if old != "minecraft:air" and not old.startswith("minecraft:light") and not leaf(old, axis): continue
            if j < 2 and side <= i < side + n:
                cells[c] = f"minecraft:dark_oak_door[facing={NAMES[inward]},half={'upper' if j else 'lower'},hinge={'left' if (i - side) * 2 < n else 'right'},open=false]"
            else: cells[c] = f"minecraft:glass_pane[{panes}]"
    return n


def main():
    for v in VENUES:
        found = json.loads(subprocess.run([sys.executable, __file__, v], capture_output=True, text=True, check=True).stdout.splitlines()[-1])
        cells, rest = read(DATA / f"{v}.txt")
        doors = [fix(cells, e) for e in found]
        if any(doors): write(DATA / f"{v}.txt", cells, rest)
        print(v, "vchody", len(found), "dvere", doors)


if __name__ == "__main__":
    if len(sys.argv) > 1: print(json.dumps(entrances(sys.argv[1])))
    else: main()
