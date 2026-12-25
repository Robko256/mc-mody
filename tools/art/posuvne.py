#!/usr/bin/env python3
"""Posuvné dvere (3 × 3 bloky): koľajnica s kolieskami, prah a tri krídla z tmavého dreva, skla a zlata.

Koľajnica a prah sú modely častí bloku, krídla sú samostatné modely, ktoré posúva hra (client/SlidingDoorRenderer).
Použitie: python3 tools/art/posuvne.py (prepíše modely, textúry a stav bloku v zdrojoch modu)."""
import json, sys
from pathlib import Path
sys.path[:0] = [str(Path(__file__).parent / "cb"), str(Path(__file__).parent / "podniky")]
import kit, sada
from kit import Frame
from parts import circle_img

A = Path(__file__).resolve().parents[2] / "economy/src/main/resources/assets/realms_economy"
FRONT, BACK = 8.8, 5.2                                    # zadná strana krídla na prednej a zadnej koľajnici


def frame(f, up=0):
    """Koľajnica (o `up` px nižšie) a prah."""
    f.box(-16, 45 - up, 4, 32, 48 - up, 12, "wood")                 # koľajnica
    f.box(-16, 44.4 - up, 3.6, 32, 45 - up, 4.6, "gold_dark"); f.box(-16, 44.4 - up, 11.4, 32, 45 - up, 12.4, "gold_dark")
    f.box(-16, 47 - up, 12, 32, 48 - up, 12.8, "gold_dark"); f.box(-16, 47 - up, 3.2, 32, 48 - up, 4, "gold_dark")
    for x in range(-12, 32, 8):
        for z0, z1 in ((12, 12.5), (3.5, 4)): f.box(x - .7, 45.6 - up, z0, x + .7, 46.7 - up, z1, "gold")
    f.box(-16, 0, 4, 32, .35, 12, "iron_dark")            # prah s dvoma drážkami
    for z in (4, 7.7, 11.6): f.box(-16, .35, z, 32, .6, z + .4, "gold_dark")


def leaf(z, x0, x1, middle, hi=29):
    """Jedno krídlo hrubé 2 px; stred (8, 8), výška −15,4 až `hi`."""
    f = Frame(0, 0, 0, "s")
    lo, a, b = -15.4, x0, x1
    f.box(a, lo, z, a + 2.4, hi, z + 2, "wood_v"); f.box(b - 2.4, lo, z, b, hi, z + 2, "wood_v")
    for y0, y1 in ((lo, lo + 9), (hi - 2.6, hi), (3.2, 5.2)): f.box(a + 2.4, y0, z, b - 2.4, y1, z + 2, "wood")
    f.box(a + 2.4, lo + 9, z + .8, b - 2.4, 3.2, z + 1.2, "glass"); f.box(a + 2.4, 5.2, z + .8, b - 2.4, hi - 2.6, z + 1.2, "glass")
    m = (a + b) / 2
    for s0, s1 in ((z + 2, z + 2.25), (z - .25, z)):      # kovanie spredu aj zozadu
        f.box(a, lo, s0, b, lo + 1.6, s1, "gold_dark")
        f.box(a + 3.6, lo + 3, s0, b - 3.6, lo + 3.7, s1, "gold"); f.box(a + 3.6, lo + 7, s0, b - 3.6, lo + 7.7, s1, "gold")
        f.box(a + 3.6, lo + 3.7, s0, a + 4.3, lo + 7, s1, "gold"); f.box(b - 4.3, lo + 3.7, s0, b - 3.6, lo + 7, s1, "gold")
    for y in (14, 21) if hi > 20 else (10,): f.box(a + 2.4, y, z + .5, b - 2.4, y + .8, z + 1.5, "wood")
    f.box(m - .4, 5.2, z + .5, m + .4, hi - 2.6, z + 1.5, "wood")
    for x in (a + 3, b - 3):                              # vozíky v koľajnici
        f.box(x - .5, hi, z + .6, x + .5, hi + 1.2, z + 1.4, "iron"); f.box(x - 1, hi + .5, z + .3, x + 1, hi + 1.5, z + 1.7, "steel")
    if middle:                                            # znak v strede
        f.relief(circle_img(10, 0, 5), m - 5, 9.2, z - .3, z + 2.3, "gold_dark")
        f.relief(circle_img(10, 0, 3.8), m - 5, 9.2, z - .6, z + 2.6, "gold_lit")
        f.box(m - .6, 2, z - .8, m + .6, 6.4, z + 2.8, "gold_dark")
    else:                                                 # zvislé madlo pri strede
        x = b - 1.6 if x0 < 0.1 and middle is None else a + .8
        for s0, s1, g0, g1 in ((z + 2, z + 2.7, z + 2.7, z + 3.2), (z - .5, z, z - .8, z - .4)):
            for y in (-1, 8): f.box(x, y, s0, x + .8, y + .8, s1, "gold_dark")
            f.box(x, -2, g0, x + .8, 9.8, g1, "gold")


LEAVES = {"left": (FRONT, 0, 16, None), "middle": (BACK, -.7, 16.7, True), "right": (FRONT, 0, 16, False)}


def rename(m):
    m["textures"] = {k: t.replace("block/cb/", "block/sliding/") for k, t in m["textures"].items()}
    m["textures"]["particle"] = "realms_economy:block/sliding/wood"
    return m


def flat(draw):
    kit.boxes.clear()
    draw()
    els = []
    for x0, y0, z0, x1, y1, z1, tex, em, rot, _ in kit.boxes:
        a, b = (x0, y0, z0), (x1, y1, z1)
        els.append((a, b, json.dumps({q: (kit._uv(q, a, b), tex) for q in ("north", "south", "east", "west", "up", "down")}), em, rot))
    kit.boxes.clear()
    return rename(kit._model(els))


def save(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")))


LOW = 11                                                  # o koľko px je koľajnica nízkych dverí nižšie: 34 až 37, tesne pod prekladom


def door(name, suffix, up, hi, rows, used):
    states = {}
    kit.boxes.clear()
    frame(Frame(0, 0, 0, "s"), up)
    cells = sada._cut(kit.boxes[:])
    kit.boxes.clear()
    for part in range(9):
        col, row = 1 - part % 3, part // 3                # stĺpec 0 je z pohľadu hráča vpravo
        els = [e[:5] for e in cells[col, row, 0][1]] if row < rows and (col, row, 0) in cells else []
        if row == rows - 1 and (col, row + 1, 0) in cells: # čo vyčnieva nad dvere, nesie ich horný rad
            for a, b, q, em, rot in (e[:5] for e in cells[col, row + 1, 0][1]): els.append(((a[0], a[1] + 16, a[2]), (b[0], b[1] + 16, b[2]), q, em, rot))
        m = rename(kit._model(els)) if els else {"textures": {"particle": "realms_economy:block/sliding/wood"}, "elements": []}
        used |= set(m["textures"].values())
        save(A / f"models/block/{name}/{part}.json", m)
        for d, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
            v = {"model": f"realms_economy:block/{name}/{part}"}
            if y: v["y"] = y
            for o in ("true", "false"): states[f"facing={d},open={o},part={part}"] = v
    save(A / f"blockstates/{name}.json", {"variants": states})
    for side, args in LEAVES.items():
        m = flat(lambda: leaf(*args, hi))
        used |= set(m["textures"].values())
        save(A / f"models/item/sliding_leaf_{side}{suffix}.json", m)
        save(A / f"items/sliding_leaf_{side}{suffix}.json", {"model": {"type": "minecraft:model", "model": f"realms_economy:item/sliding_leaf_{side}{suffix}"}})

    def whole():
        frame(Frame(0, 0, 0, "s"), up)
        for args, dx in zip(LEAVES.values(), (-16, 0, 16)):
            n = len(kit.boxes); leaf(*args, hi)
            for i in range(n, len(kit.boxes)):
                b = list(kit.boxes[i]); b[0] += dx; b[3] += dx; b[1] += 16; b[4] += 16
                kit.boxes[i] = tuple(b)
        k = lambda v, o: (v - o) / 3 + 8                  # zmenšené do jedného bloku
        mid = (48 - up) / 2
        for i, b in enumerate(kit.boxes):
            kit.boxes[i] = (k(b[0], 8), k(b[1], mid), k(b[2], 8), k(b[3], 8), k(b[4], mid), k(b[5], 8), b[6], b[7], None, b[9])
    m = flat(whole)
    m["display"] = {"gui": {"rotation": [12, 28, 0], "scale": [.95] * 3}, "ground": {"translation": [0, 3, 0], "scale": [.4] * 3}, "fixed": {"scale": [.9] * 3},
                    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2, 0], "scale": [.5] * 3}, "firstperson_righthand": {"rotation": [0, 25, 0], "scale": [.5] * 3}}
    save(A / f"models/item/{name}.json", m)
    save(A / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"realms_economy:item/{name}"}})


def main():
    used = set()
    door("sliding_door", "", 0, 29, 3, used)
    door("sliding_door_low", "_low", LOW, 18, 2, used)
    d = A / "textures/block/sliding"
    kit.make_textures(d)
    keep = {t.split("/")[-1] for t in used if "block/sliding/" in t} | {"wood"}
    for p in d.glob("*.png"):
        if p.stem not in keep: p.unlink()


main()
