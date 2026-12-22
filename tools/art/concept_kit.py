"""Spoločné pomôcky návrhových modelov a scén (len náhľady na schválenie, nie obsah hry).

Model je 48×48×48 (3 bloky), predok = sever. Scény sú príkazy pre ReviewCapture (súbor v run-review)."""
import json, math, random, sys
from pathlib import Path
from PIL import Image
sys.dont_write_bytecode = True
from bank_models import *

ROOT = Path(sys.argv[1] if len(sys.argv) > 1 else ".")
RES = ROOT / "economy/src/main/resources/assets/realms_economy"
SET = "concept3"  # priečinok textúr a modelov, predpona predmetov
CREAM, WHITE = [(226, 214, 186), (234, 222, 196), (218, 204, 174)], (244, 240, 228)
NAVY, NAVY_HI = [(30, 48, 82), (34, 54, 92), (27, 43, 74)], (66, 92, 140)
RED, RED_HI = [(150, 40, 36), (162, 46, 40), (138, 34, 32)], (206, 84, 70)
MARBLE = [(214, 212, 206), (222, 220, 214), (206, 203, 197)]
LEAF = [(62, 122, 58), (74, 140, 66), (52, 106, 52), (88, 156, 76)]
SICK = [(190, 158, 58), (206, 174, 72), (172, 138, 46)]
DEAD = [(112, 70, 48), (98, 60, 42), (126, 80, 54)]
OAK = [(158, 122, 72), (168, 130, 80), (148, 113, 66)]
CANVAS = [(222, 212, 186), (230, 221, 198), (212, 200, 172)]


def plain(cols, hi=None, lo=None):
    def p(face, f):
        f.noise(cols)
        if hi and f.w > 2 and f.h > 2: f.bevel(0, 0, f.w, f.h, hi, lo or cols[-1])
    return p
def W(vertical=True, base=WALNUT):
    return lambda face, f: wood(f, vertical, base)
def B(face, f): brass(f, False)
def I(face, f): iron(f, False)
def oak(face, f):
    f.noise(OAK)
    for y in range(3, f.h, 4): f.rect(0, y, f.w, y + 1, (112, 82, 46))
def crate(face, f):
    f.noise(OAK); f.bevel(0, 0, f.w, f.h, (196, 158, 104), (98, 70, 38))
    for i in range(1, min(f.w, f.h) - 1): f.put(i * f.w // f.h if f.h else i, i, (112, 82, 46))
def art(rows, colors, back):
    def p(face, f):
        back(face, f)
        if face != "north": return
        ox, oy = (f.w - len(rows[0])) // 2, (f.h - len(rows)) // 2
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                if ch in colors: f.put(ox + x, oy + y, colors[ch])
    return p


def emit(name, cubes, size=256):
    rng = random.Random(name)
    atlas = Image.new("RGBA", (size, size)); x = y = row = 0; els = []; cache = {}
    for a, b, paint in cubes:
        d = [max(1, round(b[i] - a[i])) for i in range(3)]; faces = {}
        for face, (u, v) in SIZE_BY_FACE.items():
            w, h = d[u], d[v]; key = (id(paint), face if face in ("north", "up") else "o", w, h, len(els) % 5)
            if key not in cache:
                f = Face(w, h, rng); paint(face, f)
                if x + w > size: x, y, row = 0, y + row, 0
                assert y + h <= size, name
                atlas.paste(f.img, (x, y)); cache[key] = [c * 16 / size for c in (x, y, x + w, y + h)]; x += w; row = max(row, h)
            faces[face] = {"uv": cache[key], "texture": "#t"}
        for c in (*a, *b): assert 0 <= c <= 48, (name, a, b)
        els.append({"from": [c - 16 for c in a], "to": [c - 16 for c in b], "faces": faces})
    for d in (f"textures/item/{SET}", f"models/item/{SET}", "items"): (RES / d).mkdir(parents=True, exist_ok=True)
    atlas.save(RES / f"textures/item/{SET}/{name}.png")
    (RES / f"models/item/{SET}/{name}.json").write_text(json.dumps({"textures": {"t": f"realms_economy:item/{SET}/{name}", "particle": "#t"}, "elements": els}))
    (RES / f"items/{SET}_{name}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"realms_economy:item/{SET}/{name}"}}))

def icon(name, rows, col):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row.ljust(16, ".")):
            if ch != ".": img.putpixel((x, y), (*col[ch], 255))
    img.save(RES / f"textures/item/{SET}/{name}.png")
    (RES / f"models/item/{SET}/{name}.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"realms_economy:item/{SET}/{name}"}}))
    (RES / f"items/{SET}_{name}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"realms_economy:item/{SET}/{name}"}}))
PAL = {"o": (52, 34, 22), "p": (240, 228, 194), "q": (214, 194, 150), "i": (92, 72, 56), "r": (176, 44, 40), "R": (222, 92, 76), "n": (40, 62, 108), "N": (84, 114, 172), "g": (232, 190, 80), "G": (160, 114, 40), "w": (250, 246, 234), "l": (74, 140, 66), "b": (150, 104, 60), "k": (30, 28, 34)}


# ---------------------------------------------------------------- scény
L = []
Y = -60
def b(x, y, z, s): L.append(f"setblock {x} {Y + y} {z} minecraft:{s}")
def fill(x0, y0, z0, x1, y1, z1, s): L.append(f"fill {x0} {Y + y0} {z0} {x1} {Y + y1} {z1} minecraft:{s}")
def show(m, x, y, z, yaw=0, s=1.0):
    """Stred modelu 48×48×48 na (x, y, z); yaw 0 = predok na juh."""
    L.append(f'summon item_display {x} {Y + y} {z} {{Rotation:[{yaw}f,0f],item:{{id:"minecraft:stick",count:1,components:{{"minecraft:item_model":"realms_economy:{SET}_{m}"}}}},transformation:{{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[{s}f,{s}f,{s}f]}},brightness:{{sky:15,block:9}}}}')
def text(t, x, y, z, s=1.0, color="white", yaw=0, bg=0):
    L.append(f'summon text_display {x} {Y + y} {z} {{Rotation:[{yaw}f,0f],text:{json.dumps({"text": t, "color": color}, ensure_ascii=False)},background:{bg},line_width:400,transformation:{{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[{s}f,{s}f,{s}f]}},brightness:{{sky:15,block:15}}}}')
def mob(kind, x, z, yaw, extra=""): L.append(f"summon {kind} {x} {Y} {z} {{NoAI:1b,Silent:1b,Rotation:[{yaw}f,0f]{extra}}}")
def view(name, title, x, y, z, yaw, pitch): L.append(f"VIEW {name}|{title}|{x}|{Y + y}|{z}|{yaw}|{pitch}")

def cottage(x, z, burnt=False):
    """Hrázdený dom 9×7, predok na juh (z)."""
    fill(x, 0, z - 6, x + 8, 0, z, "stone_bricks"); fill(x, 1, z - 6, x + 8, 4, z, "white_terracotta"); fill(x + 1, 0, z - 5, x + 7, 4, z - 1, "air"); fill(x + 1, -1, z - 5, x + 7, -1, z - 1, "spruce_planks")
    for px in (x, x + 4, x + 8):
        for pz in (z, z - 6): fill(px, 0, pz, px, 4, pz, "dark_oak_log")
    fill(x, 4, z, x + 8, 4, z, "dark_oak_log[axis=x]"); fill(x, 4, z - 6, x, 4, z, "dark_oak_log[axis=z]"); fill(x + 8, 4, z - 6, x + 8, 4, z, "dark_oak_log[axis=z]")
    for i in range(5):
        fill(x - 1, 5 + i - 1, z + 1 - i, x + 9, 5 + i - 1, z + 1 - i, "spruce_stairs[facing=north]"); fill(x - 1, 5 + i - 1, z - 7 + i, x + 9, 5 + i - 1, z - 7 + i, "spruce_stairs[facing=south]")
        if i:
            for gx in (x, x + 8): fill(gx, 4 + i, z - 6 + i, gx, 4 + i, z - i, "white_terracotta")
    fill(x - 1, 8, z - 3, x + 9, 8, z - 3, "spruce_slab[type=top]")
    fill(x + 1, 2, z, x + 2, 3, z, "glass_pane[east=true,west=true]"); fill(x + 6, 2, z, x + 7, 3, z, "glass_pane[east=true,west=true]")
    b(x + 4, 0, z, "spruce_door[half=lower,facing=north]"); b(x + 4, 1, z, "spruce_door[half=upper,facing=north]")
    for fx in (x + 1, x + 2, x + 6, x + 7): b(fx, 1, z + 1, "spruce_trapdoor[half=top,facing=south,open=false]"); b(fx, 0, z + 1, "flowering_azalea" if fx % 2 else "azalea")
    b(x + 3, 3, z + 1, "wall_torch[facing=south]")
    fill(x + 3, -1, z + 1, x + 5, -1, z + 9, "dirt_path")
    if burnt:
        fill(x + 5, 5, z - 3, x + 9, 9, z + 1, "air"); fill(x + 6, 1, z, x + 8, 4, z, "air"); b(x + 8, 1, z, "blackstone"); b(x + 7, 1, z, "blackstone_slab"); fill(x + 8, 2, z - 2, x + 8, 4, z - 1, "air")
        for p in ((5, 4, 0), (5, 5, -1), (5, 6, -2), (6, 5, -3), (8, 1, -1), (8, 2, -3), (7, 0, 1)): b(x + p[0], p[1], z + p[2], "black_concrete_powder" if p[1] == 0 else "coal_block")
        for sx in (x + 7, x + 8, x + 9): fill(sx, 0, z + 2, sx, 3 if sx < x + 9 else 5, z + 2, "scaffolding[distance=0]")
        b(x + 7, 0, z - 2, "campfire[signal_fire=true]"); b(x + 5, 0, z + 2, "barrel[facing=up]"); b(x + 5, 1, z + 2, "lantern"); b(x + 6, 0, z + 3, "stripped_spruce_log[axis=x]"); b(x + 7, 0, z + 3, "stripped_spruce_log[axis=x]"); b(x + 10, 0, z + 3, "bricks")
def room(x, z, w, wall="stripped_dark_oak_wood", floor="polished_andesite", trim="dark_oak_planks", ceil="spruce_planks", rug=None):
    """Miestnosť so stropom, trámami a lampášmi; predná stena je za kamerou."""
    fill(x, -1, z, x + w, -1, z + 9, floor); fill(x, 0, z, x + w, 4, z, wall); fill(x, 0, z, x, 4, z + 9, wall); fill(x + w, 0, z, x + w, 4, z + 9, wall); fill(x, 0, z + 9, x + w, 4, z + 9, wall)
    fill(x, 0, z, x + w, 0, z, trim); fill(x, 0, z, x, 0, z + 9, trim); fill(x + w, 0, z, x + w, 0, z + 9, trim); fill(x, 5, z, x + w, 5, z + 9, ceil)
    for bz in (z + 2, z + 5): fill(x + 1, 4, bz, x + w - 1, 4, bz, "dark_oak_log[axis=x]")
    for lx in (x + 2, x + w - 2): b(lx, 3, z + 5, "lantern[hanging=true]"); b(lx, 3, z + 2, "lantern[hanging=true]")
    fill(x + 1, 3, z + 8, x + w - 1, 3, z + 8, "light[level=15]"); fill(x + 1, 3, z + 4, x + w - 1, 3, z + 4, "light[level=14]")
    if rug: fill(x + 3, 0, z + 3, x + w - 3, 0, z + 7, rug)
def tree_(x, z, h=5):
    fill(x - 2, h - 2, z - 2, x + 2, h - 1, z + 2, "oak_leaves[persistent=true]"); fill(x - 1, h, z - 1, x + 1, h + 1, z + 1, "oak_leaves[persistent=true]"); fill(x, 0, z, x, h - 1, z, "oak_log")
