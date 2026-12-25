#!/usr/bin/env python3
"""Trezorové dvere pre hráča (3 × 3 bloky): rám s okrúhlym otvorom a prahom, kódový panel, masívne krídlo a koleso.

Rám sú modely častí bloku, krídlo a koleso sú samostatné modely, ktoré hýbe hra (client/VaultRenderer).
Použitie: python3 tools/art/vault.py (prepíše modely, textúry, stav bloku a mriežku tvarov v zdrojoch modu)."""
import json, math, sys
from pathlib import Path
sys.path[:0] = [str(Path(__file__).parent / "cb"), str(Path(__file__).parent / "podniky")]
import kit, sada
from kit import Frame
from parts import circle_img

A = Path(__file__).resolve().parents[2] / "economy/src/main/resources/assets/realms_economy"
R, SILL = 21, 6                                           # polomer otvoru a výška prahu v pixeloch
S = 48                                                    # rám 48 × 48 px, stred (8, 24)


def frame(f, lamp):
    x0, cy = -16, 24
    hole = circle_img(S, 0, R)
    f.relief(hole.point(lambda v: 255 - v), x0, 48, 3, 13, "iron_dark")
    f.relief(circle_img(S, R - .6, R + 1.6), x0, 48, 12.6, 14, "steel")
    f.relief(circle_img(S, R - .6, R + 1.6), x0, 48, 2, 3.4, "steel")
    f.box(-5, 1.4, 3.2, 21, SILL, 12.8, "steel")          # prah
    f.box(-4, SILL, 4, 20, SILL + .3, 12, "gold_dark")
    for z0, z1 in ((13, 14.4), (1.6, 3)):                 # obvodový lem a nity
        f.box(x0, 0, z0, x0 + 48, 2.4, z1, "iron"); f.box(x0, 45.6, z0, x0 + 48, 48, z1, "iron")
        f.box(x0, 2.4, z0, x0 + 2.4, 45.6, z1, "iron"); f.box(x0 + 45.6, 2.4, z0, x0 + 48, 45.6, z1, "iron")
    for x in (-14.8, 28.8):
        for y in (1.2, 46.8): f.box(x - 1.6, y - 1.2, 14.4, x + 4, y + 1.2, 15, "gold_dark")
    for sx in (-1, 1):                                    # rohové výstuhy
        for y in (5, 38.5):
            a = -12.6 if sx < 0 else 24.6
            f.box(a, y, 13, a + 4, y + 4.5, 14, "steel"); f.box(a + 1.2, y + 1.4, 14, a + 2.8, y + 3.1, 14.6, "gold")
    for y in (15, 33):                                    # pánty vľavo
        f.box(-15.4, y - 3.4, 13, -11.4, y + 3.4, 16, "steel")
        f.box(-14.8, y - 4.2, 14, -12, y + 4.2, 16.6, "iron")
    # kódový panel vpravo
    f.box(26.6, 19, 13, 31.4, 30, 14.6, "ink"); f.box(26.2, 18.4, 13, 31.8, 19, 15, "gold_dark"); f.box(26.2, 30, 13, 31.8, 30.6, 15, "gold_dark")
    f.box(27.2, 26.6, 14.6, 30.8, 29.2, 14.9, "green_glass" if lamp else "red", 12)
    for i in range(3):
        for j in range(3): f.box(27.2 + i * 1.3, 20 + j * 2, 14.6, 28.2 + i * 1.3, 21.3 + j * 2, 15, "steel")


def leaf():
    """Krídlo: stupňovitá zátka, vence, dvanásť závor. Stred (8, 8), hrúbka 4..12; predok +z."""
    f = Frame(0, 0, 0, "s")
    c = lambda a, b: circle_img(44, a, b)
    x0, top = 8 - 22, 30
    f.relief(c(0, R - .8), x0, top, 5, 11, "steel")
    f.relief(c(R - 4, R - 1.4), x0, top, 11, 13, "iron")
    f.relief(c(R - 4, R - 1.4), x0, top, 3.6, 5, "iron")
    f.relief(c(11.6, 13), x0, top, 11, 12, "gold")
    f.relief(c(0, 7.4), x0, top, 11, 12.8, "iron_dark")
    f.relief(c(0, 9), x0, top, 3.8, 5, "iron_dark")
    for i in range(12):                                   # závory s vodidlami, spredu aj zozadu
        a = math.radians(i * 30 + 15)
        x, y = 8 + math.cos(a) * 15.2, 8 + math.sin(a) * 15.2
        f.box(x - 1.5, y - 1.5, 11, x + 1.5, y + 1.5, 13.4, "gold_dark"); f.box(x - .8, y - .8, 13.4, x + .8, y + .8, 14, "gold_lit")
        f.box(x - 1.5, y - 1.5, 2.8, x + 1.5, y + 1.5, 5, "steel")
    for y in (-1, 17):                                    # ramená k pántom
        f.box(-14.6, y - 1.8, 12.4, 0, y + 1.8, 14.4, "steel"); f.box(-12, y - .8, 14.4, -2, y + .8, 15, "iron")


def wheel():
    """Koleso so šiestimi ramenami okolo (8, 8)."""
    f = Frame(0, 0, 0, "s")
    f.relief(circle_img(24, 7.6, 9.6), -4, 20, 15, 16.8, "gold")
    for k in range(3): f.box(8 - 11, 7.2, 15.2, 8 + 11, 8.8, 16.6, "gold", 0, ("z", 60 * k, (8, 8, 8)))
    for k in range(6):
        a = math.radians(60 * k)
        x, y = 8 + math.cos(a) * 11, 8 + math.sin(a) * 11
        f.box(x - 1.1, y - 1.1, 14.8, x + 1.1, y + 1.1, 17, "gold_lit")
    f.box(5.8, 5.8, 12.6, 10.2, 10.2, 17.4, "gold_dark"); f.box(6.9, 6.9, 17.4, 9.1, 9.1, 18, "gold_lit")


def rename(m):
    m["textures"] = {k: t.replace("block/cb/", "block/vault/") for k, t in m["textures"].items()}
    m["textures"]["particle"] = "realms_economy:block/vault/iron_dark"
    return m


def flat(draw):
    """Celý kus ako jeden model (predmet, pohyblivé časti)."""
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


def main():
    used, states = set(), {}
    for state, lamp in (("closed", 0), ("open", 1)):
        kit.boxes.clear()
        frame(Frame(0, 0, 0, "s"), lamp)
        cells = sada._cut(kit.boxes[:])
        kit.boxes.clear()
        for row in range(3):
            for col in range(3):
                shape = cells.get((1 - col, row, 0))      # stĺpec 0 je z pohľadu hráča vpravo
                part, m = row * 3 + col, None
                els = [e[:5] for e in shape[1]] if shape else []
                m = rename(kit._model(els)) if els else {"textures": {"particle": "realms_economy:block/vault/iron_dark"}, "elements": []}
                used |= set(m["textures"].values())
                save(A / f"models/block/vault_door/{state}_{part}.json", m)
                for d, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
                    v = {"model": f"realms_economy:block/vault_door/{state}_{part}"}
                    if y: v["y"] = y
                    states[f"facing={d},open={'true' if lamp else 'false'},part={part}"] = v
    save(A / "blockstates/vault_door.json", {"variants": states})
    for name, draw in (("vault_leaf", leaf), ("vault_wheel", wheel)):
        m = flat(draw)
        used |= set(m["textures"].values())
        save(A / f"models/item/{name}.json", m)
        save(A / f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"realms_economy:item/{name}"}})

    def whole():
        frame(Frame(0, 0, 0, "s"), 0)
        n = len(kit.boxes); leaf(); wheel()
        for i in range(n, len(kit.boxes)):
            b = list(kit.boxes[i]); b[1] += 16; b[4] += 16
            if b[8]: b[8] = (b[8][0], b[8][1], (b[8][2][0], b[8][2][1] + 16, b[8][2][2]))
            kit.boxes[i] = tuple(b)
        k = lambda v, o: (v - o) / 3 + 8                  # zmenšené do jedného bloku
        for i, b in enumerate(kit.boxes):
            r = b[8] and (b[8][0], b[8][1], (k(b[8][2][0], 8), k(b[8][2][1], 24), k(b[8][2][2], 8)))
            kit.boxes[i] = (k(b[0], 8), k(b[1], 24), k(b[2], 8), k(b[3], 8), k(b[4], 24), k(b[5], 8), b[6], b[7], r, b[9])
    m = flat(whole)
    m["display"] = {"gui": {"rotation": [12, 28, 0], "scale": [.95] * 3}, "ground": {"translation": [0, 3, 0], "scale": [.4] * 3}, "fixed": {"scale": [.9] * 3},
                    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2, 0], "scale": [.5] * 3}, "firstperson_righthand": {"rotation": [0, 25, 0], "scale": [.5] * 3}}
    save(A / "models/item/vault_door.json", m)
    save(A / "items/vault_door.json", {"model": {"type": "minecraft:model", "model": "realms_economy:item/vault_door"}})
    d = A / "textures/block/vault"
    kit.make_textures(d)
    keep = {t.split("/")[-1] for t in used if "block/vault/" in t} | {"iron_dark"}
    for p in d.glob("*.png"):
        if p.stem not in keep: p.unlink()


main()
