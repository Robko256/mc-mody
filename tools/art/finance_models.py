"""Modely, textúry a stavy blokov míľnika 2: poisťovňa, holding, úverový register, obchodná stanica.

Kocky sú v priestore 48×48×48 px (stred = nosná časť bloku), predok = sever. Spustenie: python3 tools/art/finance_models.py"""
import math
import json, random, sys
from pathlib import Path
from PIL import Image
sys.dont_write_bytecode = True
from bank_models import *

ROOT = Path(sys.argv[1] if len(sys.argv) > 1 else ".")
RES = ROOT / "economy/src/main/resources/assets/realms_economy"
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
def art(rows, colors, back, both=False):
    def p(face, f):
        back(face, f)
        if face != "north" and not (both and face == "south"): return
        ox, oy = (f.w - len(rows[0])) // 2, (f.h - len(rows)) // 2
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                if ch in colors: f.put(ox + x, oy + y, colors[ch])
    return p


def move(cubes, dx=0, dy=0, dz=0, sx=1, sy=1, sz=1):
    """Zmenší okolo stredu (24, 0, 24) a posunie."""
    f = lambda p: [(p[0] - 24) * sx + 24 + dx, p[1] * sy + dy, (p[2] - 24) * sz + 24 + dz]
    return [(f(a), f(b), paint) for a, b, paint in cubes]


def emit(name, cubes, size=256, at=(16, 16, 16)):
    """Zapíše model bloku; {at} = kde v priestore 48×48×48 leží roh nosného bloku."""
    rng = random.Random(name)
    atlas = Image.new("RGBA", (size, size)); x = y = row = 0; els = []; cache = {}
    for a, b, paint in cubes:
        d = [max(1, round(b[i] - a[i])) for i in range(3)]; faces = {}
        for face, (u, v) in SIZE_BY_FACE.items():
            w, h = d[u], d[v]; key = (id(paint), face if face in ("north", "south", "up") else "o", w, h, len(els) % 5)
            if key not in cache:
                f = Face(w, h, rng); paint(face, f)
                if x + w > size: x, y, row = 0, y + row, 0
                assert y + h <= size, name
                atlas.paste(f.img, (x, y)); cache[key] = [round(c * 16 / size, 4) for c in (x, y, x + w, y + h)]; x += w; row = max(row, h)
            faces[face] = {"uv": cache[key], "texture": "#t"}
        lo, hi = [round(a[i] - at[i], 3) for i in range(3)], [round(b[i] - at[i], 3) for i in range(3)]
        for c in (*lo, *hi): assert -16 <= c <= 32, (name, a, b)
        els.append({"from": lo, "to": hi, "faces": faces})
    atlas.save(RES / f"textures/block/{name}.png")
    write(f"models/block/{name}.json", {"parent": "minecraft:block/block", "ambientocclusion": False, "texture_size": [size, size],
                                       "textures": {"t": f"realms_economy:block/{name}", "particle": "#t"}, "elements": els})


def write(path, data):
    p = RES / path; p.parent.mkdir(parents=True, exist_ok=True); p.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n")


# ---------------------------------------------------------------- poisťovňa
UMB = ["......yy......", "....rrwwrr....", "..rrrrwwrrrr..", ".rrrrrwwrrrrr.", ".r..r.yy.r..r.", "......yy......", "...hhhyyhhh...", "..hhhhhhhhhh..", "...ccccdccc...", "...cwccdcwc...", "...ccccdccc..."]
def mark(cols, hi, tag=False):
    e = art(UMB, {"r": RED[1], "w": WHITE, "y": GOLD_COIN[1], "h": WALNUT[1], "c": CREAM[1], "d": WALNUT_DARK}, plain(cols))
    c = [([14, 17, 22], [34, 36, 24], B), ([17, 13, 22], [31, 17, 24], B), ([21, 10, 22], [27, 13, 24], B), ([19, 36, 22], [29, 38, 24], B),
         ([15.5, 18.5, 21], [32.5, 34.5, 22.5], e), ([18.5, 14.5, 21], [29.5, 18.5, 22.5], plain(cols)), ([22.5, 11.5, 21], [25.5, 14.5, 22.5], plain(cols))]
    if tag:
        c += [([12, 23, 19.5], [36, 30, 20.5], plain(RED, RED_HI)),
              ([11, 22, 19], [13, 24, 21], B), ([35, 29, 19], [37, 31, 21], B)]
    return c

def house(x, z, wall, roof, flag=None, s=5, h=5, fire=False, y=15):
    out = [([x, y, z], [x + s, y + h, z + s], plain([wall, tuple(v - 8 for v in wall)])), ([x + 1, y + 1, z - .3], [x + 2, y + 3, z], plain([(90, 140, 170)])),
           ([x + 3, y, z - .3], [x + 4, y + 2, z], plain([WALNUT[0]])), ([x - .6, y + h, z - .6], [x + s + .6, y + h + 1.4, z + s + .6], plain(roof)),
           ([x + .6, y + h + 1.4, z - .6], [x + s - .6, y + h + 2.8, z + s + .6], plain(roof)), ([x + 1.9, y + h + 2.8, z - .6], [x + s - 1.9, y + h + 4, z + s + .6], plain(roof))]
    if flag: out += [([x + s - 1, y + h, z + s - 1], [x + s - .4, y + h + 9, z + s - .4], B), ([x + s - .4, y + h + 6, z + s - 1], [x + s + 3.6, y + h + 9, z + s - .5], plain(flag))]
    if fire: out += [([x, y + h + 1, z], [x + 3, y + h + 5, z + 3], plain([(250, 160, 40), (240, 110, 30)])), ([x + .8, y + h + 5, z + .8], [x + 2.2, y + h + 8, z + 2.2], plain([(255, 220, 90)]))]
    return out
def map_table():
    rr = plain([(140, 58, 44), (152, 66, 50)]);
    def ground(face, f):
        f.noise([(98, 134, 76), (104, 142, 80), (92, 126, 72)])
        if face != "up": return
        for x in range(f.w):
            yy = 9 + round(3 * __import__("math").sin(x / 6)); f.rect(x, yy, x + 1, yy + 3, (82, 130, 168))
            f.put(x, 17, (196, 178, 136)); f.put(x, 18, (186, 166, 124))
        for y in range(f.h):
            f.put(14, y, (196, 178, 136)); f.put(29, y, (196, 178, 136))
    c = [([2, 0, 10], [6, 12, 14], W()), ([42, 0, 10], [46, 12, 14], W()), ([2, 0, 34], [6, 12, 38], W()), ([42, 0, 34], [46, 12, 38], W()),
         ([3, 3, 11], [45, 5, 13], W(False)), ([1, 11, 9], [47, 14, 39], W(False)), ([0, 14, 8], [48, 16, 10], B), ([0, 14, 38], [48, 16, 40], B), ([0, 14, 10], [2, 16, 38], B), ([46, 14, 10], [48, 16, 38], B),
         ([2, 14, 10], [46, 15, 38], ground),
         ([18, 7, 8.5], [30, 11, 9.5], art(["bbbbbbbbbb", "b........b"], {"b": BRASS[2]}, W(False)))]
    R1, R2, R3 = [(150, 62, 48), (138, 54, 42)], [(70, 84, 112), (62, 74, 100)], [(112, 78, 48), (100, 68, 40)]
    G, Y, X = [LEAF[1]], [(224, 178, 60)], [RED[1], RED_HI]
    for a in ((5, 28, CREAM[1], R1, G), (13 + 3, 29, (206, 190, 150), R2, G), (32, 29, CREAM[0], R1, Y), (39, 28, (190, 176, 150), R3, None), (6, 13, (200, 184, 146), R3, None), (22, 30, CREAM[2], R3, None)): c += house(*a)
    c += house(32, 13, (150, 128, 104), [(66, 52, 44), (54, 44, 38)], X, fire=True)
    c += house(19, 12.5, (214, 212, 206), R2, G, s=7, h=9)
    for x, z in ((12, 25), (40, 22), (27, 24), (10, 35), (44, 16), (30, 36)): c += [([x, 15, z], [x + 1, 17, z + 1], plain([WALNUT[1]])), ([x - 1, 17, z - 1], [x + 2, 20, z + 2], plain(LEAF))]
    return c


# ---------------------------------------------------------------- holding
# Strom má 5×4 bloky: súradnice x 0–80, y 0–64, z 0–48, kmeň v strede (40, 24). Každý konár patrí jednej dcére a leží celý v dosahu jednej časti.
T = lambda face, f: brass(f, False)
def trunk():
    r = random.Random(4); c = [([26, 0, 11], [54, 3, 37], plain(MARBLE, WHITE, (160, 156, 148))), ([28, 3, 13], [52, 9, 35], plain(MARBLE, WHITE, (160, 156, 148))), ([27, 9, 12], [53, 11, 36], B),
        ([31, 4, 12.5], [49, 8, 13], art(["g.g.g.g.g.g.g", ".g.g.g.g.g.g."], {"g": BRASS[1]}, plain([NAVY[0]], BRASS_HI, BRASS[0])))]
    for i in range(34):
        x, z = r.uniform(29, 49), r.uniform(14, 32); c.append(([x, 11, z], [x + 2.2, 11.6 + r.random() * 1.8, z + 2.2], plain([GOLD_COIN[i % 3]])))
    for dx, dz in ((-5, 0), (5, 0), (0, -5), (0, 5), (-4, -4), (4, 4)): c.append(([40 + dx - 1.6, 11, 24 + dz - 1.6], [40 + dx + 1.6, 14, 24 + dz + 1.6], T))
    path = [40, 40.3, 39.6, 39, 39.2, 40, 40.6, 40.4, 40]
    for i, x in enumerate(path): s = 4.2 - i * .26; c.append(([x - s, 11 + i * 4, 24 - s], [x + s, 15 + i * 4, 24 + s], T))
    return c
def crown():
    r = random.Random(7); c = [([37.8, 46.5, 21.8], [42.2, 54, 26.2], T)]
    leaves(c, r, 40, 51, 24, LEAF, 60, 8.5, (16, 64), (33, 63)); leaves(c, r, 40, 57, 24, [(126, 176, 84), LEAF[3]], 12, 5, (16, 64), (33, 63))
    return c
def leaves(c, r, x, y, z, cols, n=22, s=5.0, xs=(0, 48), ys=(0, 48), near=1):
    for i in range(n):
        a, b, d, w = r.gauss(0, s * .52), r.gauss(0, s * .36), r.gauss(0, s * .5), r.uniform(2.6, 5.2)
        lo = [max(xs[0], min(xs[1] - 6, x + a - w / 2)), max(ys[0], min(ys[1] - 6, y + b - w / 2 + 2)), max(near, min(42, z + d - w / 2))]
        c.append((lo, [v + w for v in lo], plain([cols[i % len(cols)], cols[(i + 1) % len(cols)]])))
# časť: (stĺpec, riadok), kde konár vyrastá, kam rastie, farba erbu. Poradie = poradie dcér.
SHIELD_W, SHIELD_H = 15, 8
BRANCH = [((1, 1), (38, 24), (23, 34), NAVY), ((3, 1), (42, 25), (57, 34), RED), ((1, 2), (38, 36), (22, 51), GREEN), ((3, 2), (42, 38), (58, 51), [(150, 104, 40), (162, 114, 46)]),
          ((0, 1), (24, 30), (8, 22), [(92, 56, 112), (102, 64, 124)]), ((4, 1), (56, 30), (72, 22), [(40, 104, 112), (46, 116, 124)]), ((0, 2), (24, 45), (8, 42), [(120, 60, 34), (132, 68, 40)]), ((4, 2), (56, 45), (72, 42), [(64, 70, 84), (72, 78, 92)])]
def branch(i, state):
    """Jeden konár s erbom: 0 holý, 1 darí sa, 2 prerába, 3 suchý (bez peňazí)."""
    (col, row), (x0, y0), (x1, y1), sh = BRANCH[i]; xs, ys = (max(0, col * 16 - 16), min(80, col * 16 + 32)), (max(0, row * 16 - 16), min(64, row * 16 + 32))
    r = random.Random(i * 10 + state); c = []; paint = plain(DEAD) if state == 3 else T; n = 11; z = 24
    for k in range(n):
        t = k / (n - 1); x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * (1 - (1 - t) ** 1.6); z = 24 - 7 * t; w = 1.9 - t * .8
        c.append(([x - 1.7, y, z - w], [x + 1.7, y + 2 * w, z + w], paint))
    if state == 0: return c
    n = {1: 34, 2: 22, 3: 4}[state]; cols = {1: LEAF, 2: SICK, 3: DEAD}[state]
    leaves(c, r, x1, y1 + 2, z + 2, cols, n, 7.4, xs, ys, 14); leaves(c, r, (x0 + x1) / 2, (y0 + y1) / 2 + 4, 22, cols, n // 3, 5, xs, ys, 14)
    if state == 1:
        for k in range(3): a = r.uniform(-6, 6); c.append(([max(xs[0], min(xs[1] - 3, x1 + a)), y1 - 1 + k, 12.5], [max(xs[0], min(xs[1] - 3, x1 + a)) + 2.4, y1 + 1.4 + k, 14.5], plain([GOLD_COIN[k]])))
    cols = list(sh) if state < 3 else [(90, 84, 80), (98, 92, 88)]; sx = max(xs[0] + 8, min(xs[1] - 8, x1)); top = y1 - 2
    c += [([sx - 5, top - 1, 11.7], [sx - 4.4, top + 5, 12.3], T), ([sx + 4.4, top - 1, 11.7], [sx + 5, top + 5, 12.3], T),
          ([sx - SHIELD_W / 2, top - 1 - SHIELD_H, 11.2], [sx + SHIELD_W / 2, top - 1, 12.8], plain(cols, BRASS_HI, BRASS[0])), ([sx - 5, top - 2.6 - SHIELD_H, 11.4], [sx + 5, top - 1 - SHIELD_H, 12.6], plain([BRASS[1]], BRASS_HI))]
    return c
FACE = ["....kkkkkk....", "....kkkkkk....", "....krrrrk....", "..kkkkkkkkkk..", "....ssssss....", "....sesses....", "....ssssss....", "....sbbbbs....", ".....bbbb.....", "...nnwbbwnn...", "..nnnnwwnnnn..", ".nnnnnwynnnnn.", ".nnnnnwwnnnnn.", ".nnnnnwynnnnn.", ".nnyynwwnnnnn.", ".nnyynwynnnnn."]
PC = {"k": (28, 26, 30), "r": RED[1], "s": (222, 178, 140), "e": (40, 32, 30), "b": (120, 82, 52), "n": NAVY[1], "w": WHITE, "y": GOLD_COIN[1]}
def frame(z0, z1): return [([14, 10, z0], [34, 13, z1], B), ([14, 35, z0], [34, 38, z1], B), ([14, 13, z0], [17, 35, z1], B), ([31, 13, z0], [34, 35, z1], B), ([21, 38, z0], [27, 40, z1], B)]
def portrait(): return frame(22, 25) + [([17, 13, 23], [31, 35, 24], art(FACE, PC, plain([(74, 58, 44), (80, 64, 48), (68, 52, 40)])))]
def portrait_open():
    c = [([13, 9, 24], [35, 39, 25], I), ([14, 10, 23], [34, 12, 24], I), ([14, 36, 23], [34, 38, 24], I), ([14, 12, 23], [16, 36, 24], I), ([32, 12, 23], [34, 36, 24], I),
         ([16, 12, 23.8], [32, 36, 24], plain([(22, 22, 26)])), ([16, 23, 20], [32, 24, 24], I)]
    for i, (x, y) in enumerate(((17, 12), (21, 12), (25, 12), (19, 14), (23, 14), (17, 24), (21, 24))): c.append(([x, y, 20.5], [x + 3.6, y + 2, 23.5], plain([GOLD_COIN[i % 3]], BRASS_HI, BRASS_DARK)))
    c += [([26, 24, 20.5], [31, 30, 21.5], plain(PARCH, WHITE, PARCH_DARK)), ([28, 12, 20.5], [31, 19, 23], plain(RED, RED_HI))]
    side = [([11, 10, 4], [14, 38, 6], B), ([11, 10, 22], [14, 38, 24], B), ([11, 10, 6], [14, 13, 22], B), ([11, 35, 6], [14, 38, 22], B), ([12, 13, 6], [13, 35, 22], plain([(74, 58, 44), (80, 64, 48)]))]
    return c + side


# ---------------------------------------------------------------- úverový register
def cabinet():
    c = [([1, 0, 20], [47, 4, 40], W(False)), ([2, 4, 22], [46, 43, 40], W()), ([0, 43, 19], [48, 46, 40], W(False)), ([1, 46, 21], [47, 48, 40], B),
         ([18, 44, 18], [30, 48, 19.2], art(["b.bbb.b", "bbbbbbb"], {"b": GOLD_COIN[1]}, plain([NAVY[0]], BRASS_HI, BRASS[0])))]
    lab = art([".wwww.", ".wkkw."], {"w": PARCH[2], "k": INK}, lambda face, f: raised_panel(f, 0, 0, f.w, f.h))
    for r in range(5):
        for k in range(6):
            x, y = 3.2 + k * 7, 5 + r * 7.5
            if (r, k) == (2, 2):
                c += [([x, y, 12], [x + 6.4, y + 1, 22], W(False)), ([x, y, 11], [x + 6.4, y + 6.6, 12], lab), ([x, y, 12], [x + .7, y + 5, 22], W(False)), ([x + 5.7, y, 12], [x + 6.4, y + 5, 22], W(False)), ([x + 2.6, y + 1, 10.4], [x + 3.8, y + 2, 11], B)]
                for i in range(6): c.append(([x + 1, y + 1, 13 + i * 1.5], [x + 5.4, y + 6.4 + (i == 2) * 3, 13.7 + i * 1.5], plain([PARCH[i % 3]] if i != 2 else [RED_HI])))
                continue
            c += [([x, y, 21], [x + 6.4, y + 6.6, 22], lab), ([x + 2.6, y + 1, 20.2], [x + 3.8, y + 2, 21], B)]
            if (r * 7 + k * 3) % 11 in (2, 5): c.append(([x + 4.6, y + 1.5, 20.4], [x + 6, y + 6.6, 21], plain([RED[1]] if (r + k) % 2 else [LEAF[1]])))
    c += [([39, 0, 13], [40.4, 46, 14.6], oak), ([46, 0, 13], [47.4, 46, 14.6], oak)] + [([40, 4 + i * 6, 13.3], [46.4, 5.4 + i * 6, 14.4], oak) for i in range(7)]
    return c
def letter(edge, paper, n):
    p = art([".kkkkkkkkkk.", "............", ".kkkkkkk....", ".kkkkkkkkk..", ".kkkkk......"], {"k": INK}, plain(paper, edge, edge))
    c = [([14, 14, 23], [34, 34, 24], p), ([14, 30, 22.6], [34, 34, 23], plain([edge])), ([23.2, 33, 21.5], [24.8, 34.6, 23], I)]
    for i in range(n): x = 24 - n * 2.5 + i * 5; c += [([x + .5, 15, 22], [x + 4.5, 19, 23], plain([RED_WAX, (160, 48, 50)], (200, 90, 88), (96, 22, 26))), ([x + 1.7, 16.3, 21.7], [x + 3.3, 17.7, 22], plain([(110, 26, 30)]))]
    return c


# ---------------------------------------------------------------- obchod medzi mestami
def wagon():
    def wheel(cx, z):
        out = []
        for i in range(9):
            y0 = i * 14 / 9; dy = abs(y0 + .78 - 7); w = max(2, (49 - dy * dy) ** .5)
            out.append(([max(0, cx - w), y0, z], [cx + w, y0 + 14 / 9, z + 1.6], plain([(94, 66, 40), (104, 74, 46)])))
        return out + [([cx - .8, 1, z - .3], [cx + .8, 13, z + 1.9], plain(OAK)), ([cx - 6, 6.2, z - .3], [cx + 6, 7.8, z + 1.9], plain(OAK)), ([cx - 1.8, 5.2, z - .8], [cx + 1.8, 8.8, z + 2.4], I)]
    c = wheel(12, 11) + wheel(35, 11) + wheel(12, 34.4) + wheel(35, 34.4)
    c += [([3, 10, 14], [44, 12, 34], oak), ([3, 12, 13], [44, 18, 14], oak), ([3, 12, 33], [44, 18, 34], oak), ([2, 12, 13], [3, 19, 34], oak), ([44, 12, 13], [45, 16, 34], oak),
          ([0, 9, 20], [6, 10.5, 21.5], W(False)), ([0, 9, 27], [6, 10.5, 28.5], W(False)),
          ([5, 12, 15], [14, 21, 24], crate), ([5, 12, 25], [13, 19, 33], crate), ([5, 21, 16], [12, 27, 23], crate), ([15, 12, 15], [21, 17, 21], plain([(196, 168, 118), (184, 156, 106)], (218, 192, 142), (140, 114, 72))), ([15, 12, 25], [21, 18, 31], plain([(196, 168, 118), (184, 156, 106)], (218, 192, 142), (140, 114, 72)))]
    arch = [(13, 18, 14.4, 30), (14.4, 30, 17, 33), (17, 33, 21, 35), (21, 35, 26, 36), (26, 33, 30, 35), (30, 30, 32.6, 33), (32.6, 18, 34, 30)]
    for z0, y0, z1, y1 in arch: c.append(([22, y0, z0], [44, y1, z1], plain(CANVAS)))
    for x in (22, 32.5, 43):
        for z0, y0, z1, y1 in arch: c.append(([x - .2, y0 - .1, max(0, z0 - .3)], [x + 1.4, y1 + .4, z1 + .3], plain([(176, 58, 48), (160, 48, 42)])))
    return c
def signpost():
    arm = plain([(188, 148, 94), (182, 142, 88), (194, 154, 100)], (222, 186, 130), (120, 86, 48))
    c = [([19, 0, 19], [29, 2, 29], lambda face, f: stone(f)), ([20.5, 2, 20.5], [27.5, 5, 27.5], lambda face, f: stone(f)), ([22.5, 5, 22.5], [25.5, 45, 25.5], W()), ([21.5, 45, 21.5], [26.5, 46.5, 26.5], B), ([23, 46.5, 23], [25, 48, 25], B)]
    c += [([4, 34, 20.5], [40, 41, 22.5], arm), ([40, 35, 20.5], [42, 40, 22.5], arm), ([42, 36.3, 20.5], [44, 38.7, 22.5], arm), ([8, 24, 20.5], [44, 31, 22.5], arm), ([6, 25, 20.5], [8, 30, 22.5], arm), ([4, 26.3, 20.5], [6, 28.7, 22.5], arm)]
    c += [([25.5, 15, 23.4], [34, 16.2, 24.6], I), ([31, 9, 22], [35, 14, 26], plain([(255, 214, 120), (255, 232, 160)], IRON_DARK, IRON_DARK)), ([30.5, 14, 21.5], [35.5, 15, 26.5], I), ([30.5, 8, 21.5], [35.5, 9, 26.5], I)]
    return c
def chalk():
    return [([6, 0, 22], [9, 40, 25], W()), ([39, 0, 22], [42, 40, 25], W()), ([6, 40, 21], [42, 43, 26], W(False)), ([9, 10, 23], [39, 40, 24], plain([(38, 46, 52), (42, 51, 57), (35, 42, 48)])), ([9, 8, 20], [39, 10, 25], W(False)), ([14, 10, 21], [18, 10.8, 22], plain([WHITE]))]


def cart_away():
    """Voz je na ceste: rampa, koľaje v blate a dve debny na ďalší náklad."""
    return [([4, 0, 12], [44, 1, 14], W(False)), ([4, 0, 34], [44, 1, 36], W(False)), ([6, 0, 16], [16, 9, 26], crate), ([7, 9, 17], [14, 15, 24], crate), ([18, 0, 18], [25, 6, 25], plain([(196, 168, 118), (184, 156, 106)], (218, 192, 142), (140, 114, 72))),
            ([34, 0, 28], [36, 14, 30], W()), ([30, 9, 27.6], [40, 14, 28], art(["kk....kk", "kkkkkkkk", ".kk..kk."], {"k": INK}, plain(PARCH, WHITE, PARCH_DARK)))]
def tape():
    s = lambda face, f: [f.rect(x, y, x + 1, y + 1, RED[1] if (x + y) // 3 % 2 else WHITE) for x in range(f.w) for y in range(f.h)]
    return [([22.5, 16, 22.5], [25.5, 30, 25.5], s), ([21, 16, 21], [27, 17.5, 27], I), ([16, 25, 23.7], [22.5, 28, 24.3], s), ([25.5, 25, 23.7], [32, 28, 24.3], s),
            ([19, 26, 21.6], [29, 32, 22.4], art(["....kk....", "....kk....", "..........", "....kk...."], {"k": INK}, plain([(240, 190, 60), (232, 180, 50)], (255, 220, 120), (150, 104, 20))))]
def prop_scaffold():
    pole, deck = plain([(196, 158, 92), (184, 146, 82)], (220, 186, 120), (138, 104, 56)), plain([(168, 130, 80), (158, 122, 72)], (196, 158, 104), (112, 82, 46))
    c = [([x, 16, z], [x + 2, 32, z + 2], pole) for x in (16, 30) for z in (16, 30)] + [([16, 30, 16 + i * 4], [32, 31.5, 19.6 + i * 4], deck) for i in range(4)]
    return c + [([16, 23, 16.4], [32, 24.4, 17.6], pole), ([16, 23, 30.4], [32, 24.4, 31.6], pole), ([16.4, 26, 18], [17.6, 27.4, 30], pole)]
def prop_planks():
    c = []
    for y in range(4):
        for i in range(3): a = 17.5 + i * 4.4; c.append((([17, 16 + y * 2.2, a], [31, 18 + y * 2.2, a + 4]) if y % 2 else ([a, 16 + y * 2.2, 17], [a + 4, 18 + y * 2.2, 31])) + (oak,))
    return c
def prop_bricks():
    c = [([17, 16, 17], [31, 17.2, 31], oak)]; r = random.Random(9)
    for y in range(4):
        for i in range(3 if y < 3 else 2):
            for k in range(2): c.append(([18 + i * 4.2 + r.random() * .5, 17.2 + y * 2.2, 18 + k * 6.2], [21.6 + i * 4.2, 19.2 + y * 2.2, 23.6 + k * 6.2], plain([(150 + 12 * (i % 2), 72, 54), (140, 64, 48)], (184, 104, 82), (100, 44, 34))))
    return c
def prop_barrel():
    return [([18.5, 16, 18.5], [29.5, 28, 29.5], oak), ([18.1, 18, 18.1], [29.9, 19.2, 29.9], I), ([18.1, 25, 18.1], [29.9, 26.2, 29.9], I), ([22, 28, 22], [26, 28.8, 26], I),
            ([22.4, 28.8, 22.4], [25.6, 32, 25.6], plain([(255, 214, 120), (255, 232, 160)], IRON_DARK, IRON_DARK))]
def prop_debris():
    r = random.Random(12); COAL = [(38, 32, 30), (50, 42, 38), (30, 26, 26)]
    c = [([18 + r.random() * 9, 16, 18 + r.random() * 9], None, None) for _ in range(9)]
    c = [(a, [a[0] + r.uniform(2, 5), 16 + r.uniform(1, 3.4), a[2] + r.uniform(2, 5)], plain(COAL)) for a, _, _ in c]
    return c + [([17, 16, 22], [31, 18, 24.4], plain([(62, 44, 32), (44, 34, 28)])), ([22, 17, 17.5], [24.4, 19, 30.5], plain([(54, 40, 32), (36, 30, 28)])), ([21, 18, 21], [23, 19, 23], plain([(250, 130, 40), (255, 190, 70)])), ([26, 17, 26], [27.6, 18, 27.6], plain([(250, 130, 40)]))]
def prop_post(): return tape()[:4]
def prop_ribbon(): return [([16, 25, 23.7], [32, 28, 24.3], lambda face, f: [f.rect(x, y, x + 1, y + 1, RED[1] if (x + y) // 3 % 2 else WHITE) for x in range(f.w) for y in range(f.h)])]
GREY, GREY_HI = [(112, 114, 118), (120, 122, 126), (104, 106, 110)], (160, 162, 166)


emit("insurance_table", move(map_table(), dz=-1.5, sy=.95, sz=.94), 512, (16, 0, 16))
emit("credit_register", move(cabinet(), dz=-4.8, sz=.8), 512)
emit("holding_tree", trunk(), 512, (32, 16, 16))
emit("holding_tree_crown", crown(), 256, (32, 48, 16))
for i, ((col, row), *_) in enumerate(BRANCH):
    for state in range(4): emit(f"holding_tree_{i}_{state}", branch(i, state), 256, (col * 16, row * 16, 16))
emit("holding_portrait", move(portrait(), dy=-10, dz=7, sx=.8), 128, (16, 0, 16))
emit("holding_portrait_open", move(portrait_open(), dy=-9, dz=7, sx=.72), 256, (16, 0, 16))
emit("trade_board", move(chalk(), dz=6, sx=1.28), 256)
emit("trade_cart", wagon(), 512)
emit("trade_cart_away", cart_away(), 256)
emit("trade_signpost", signpost(), 256)
for i, m in enumerate((mark(NAVY, NAVY_HI), mark(NAVY, NAVY_HI, True), mark(GREY, GREY_HI))): emit(f"insurance_plaque_{i}", move(m, dy=6.7, dz=8, sx=.72, sy=.72), 256)
for i, (k, m) in enumerate(zip((.78, .88, 1), (letter(PARCH_DARK, PARCH, 1), letter((206, 158, 60), [(240, 214, 140), (234, 206, 128)], 2), letter(RED[1], [(236, 200, 184), (230, 190, 174)], 3)))):
    emit(f"reminder_letter_{i + 1}", move(m, dy=(8 - 24 * k) + 16, dz=8, sx=k, sy=k), 128)
emit("hazard_tape", tape(), 128)
PROPS = (prop_scaffold, prop_planks, prop_bricks, prop_barrel, prop_debris, prop_post, prop_ribbon)
for i, m in enumerate(PROPS): emit(f"repair_prop_{i}", m(), 128)

# ---------------------------------------------------------------- stavy blokov a predmety blokov
TURN = {"north": 0, "east": 90, "south": 180, "west": 270}
def states(name, parts, pick, extra=((),)):
    """{pick(časť, vlastnosti)} = model časti alebo None (len častice)."""
    v = {}
    for d, y in TURN.items():
        for part in (range(parts) if parts else (None,)):
            for props in extra:
                key = ",".join([f"facing={d}"] + [f"{k}={x}" for k, x in props] + ([f"part={part}"] if parts else []))
                e = {"model": f"realms_economy:block/{pick(part, dict(props)) or name + '_part'}"}
                if y: e["y"] = y
                v[key] = e
    write(f"blockstates/{name}.json", {"variants": v})
    if parts: write(f"models/block/{name}_part.json", {"textures": {"particle": f"realms_economy:block/{name}"}, "texture_size": list(Image.open(RES / f"textures/block/{name}.png").size)})
def item(name, model, scale, lift=0.0):
    """Predmet bloku je zmenšený model; {lift} ho v okne inventára vycentruje."""
    write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"realms_economy:item/{name}"}})
    write(f"models/item/{name}.json", {"parent": f"realms_economy:block/{model}", "display": {
        "gui": {"rotation": [24, 205, 0], "translation": [0, lift, 0], "scale": [scale] * 3}, "ground": {"translation": [0, 3, 0], "scale": [scale * .6] * 3},
        "fixed": {"rotation": [0, 180, 0], "scale": [scale] * 3}, "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [scale * .8] * 3},
        "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [scale * .8] * 3}, "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [scale * .8] * 3}}})
states("insurance_table", 3, lambda p, s: "insurance_table" if p == 1 else None)
states("credit_register", 9, lambda p, s: "credit_register" if p == 4 else None)
HOST = {row * 5 + col: i for i, ((col, row), *_) in enumerate(BRANCH)}
states("holding_tree", 20, lambda p, s: "holding_tree" if p == 7 else "holding_tree_crown" if p == 17 else f"holding_tree_{HOST[p]}_{s['leaf']}" if p in HOST else None, [(("leaf", i),) for i in range(4)])
states("holding_portrait", 2, lambda p, s: ("holding_portrait_open" if s["open"] == "true" else "holding_portrait") if p == 0 else None, [(("open", o),) for o in ("false", "true")])
states("trade_board", 9, lambda p, s: "trade_board" if p == 4 else None)
states("trade_cart", 9, lambda p, s: ("trade_cart" if s["home"] == "true" else "trade_cart_away") if p == 4 else None, [(("home", o),) for o in ("false", "true")])
states("trade_signpost", 3, lambda p, s: "trade_signpost" if p == 1 else None)
states("insurance_plaque", 0, lambda p, s: f"insurance_plaque_{s['state']}", [(("state", i),) for i in range(3)])
states("repair_prop", 0, lambda p, s: f"repair_prop_{s['kind']}", [(("kind", i),) for i in range(7)])
states("reminder_letter", 0, lambda p, s: f"reminder_letter_{s['level']}", [(("level", i),) for i in range(1, 4)])
write("blockstates/hazard_tape.json", {"variants": {"": {"model": "realms_economy:block/hazard_tape"}}})
for n, m, sc, up in (("insurance_table", "insurance_table", .32, -1), ("credit_register", "credit_register", .29, 0), ("holding_portrait", "holding_portrait", .48, -3.6), ("trade_board", "trade_board", .31, 0),
                     ("trade_cart", "trade_cart", .33, 1), ("trade_signpost", "trade_signpost", .33, 0), ("insurance_plaque", "insurance_plaque_0", .62, -1)): item(n, m, sc, up)

def tree_item(scale):
    """Strom je väčší než jeden model, preto je predmet zložený z kmeňa, koruny a štyroch zelených konárov; každá časť má posun podľa svojho miesta."""
    parts = [("holding_tree", 32, 16), ("holding_tree_crown", 32, 48)] + [(f"holding_tree_{i}_1", BRANCH[i][0][0] * 16, BRANCH[i][0][1] * 16) for i in range(4)]
    show = {"gui": ((24, 205, 0), (0, 0, 0), 1), "ground": ((0, 0, 0), (0, 3, 0), .6), "fixed": ((0, 180, 0), (0, 0, 0), 1), "thirdperson_righthand": ((75, 45, 0), (0, 2.5, 0), .8),
            "firstperson_righthand": ((0, 45, 0), (0, 0, 0), .8), "firstperson_lefthand": ((0, 225, 0), (0, 0, 0), .8)}
    for k, (model, x, y) in enumerate(parts):
        display = {}
        for name, ((rx, ry, _), t, f) in show.items():
            s, a, b = scale * f, math.radians(rx), math.radians(ry); vx, vy = (x - 32) * s, (y - 24) * s
            hx, hz = vx * math.cos(b), -vx * math.sin(b)
            at = (hx, vy * math.cos(a) - hz * math.sin(a), vy * math.sin(a) + hz * math.cos(a))
            display[name] = {"rotation": [rx, ry, 0], "translation": [round(p + q, 3) for p, q in zip(t, at)], "scale": [s] * 3}
        write(f"models/item/holding_tree_{k}.json", {"parent": f"realms_economy:block/{model}", "display": display})
    write("items/holding_tree.json", {"model": {"type": "minecraft:composite", "models": [{"type": "minecraft:model", "model": f"realms_economy:item/holding_tree_{k}"} for k in range(len(parts))]}})
    (RES / "models/item/holding_tree.json").unlink(missing_ok=True)
tree_item(.25)

DATA = ROOT / "economy/src/main/resources/data"
def data(path, d): p = DATA / path; p.write_text(json.dumps(d, indent=2) + "\n")
RECIPES = {"insurance_table": (["MCM", "PPP", "F F"], {"M": "minecraft:map", "C": "minecraft:compass", "P": "#minecraft:planks", "F": "#minecraft:fences"}),
           "holding_tree": (["LGL", "GSG", "QQQ"], {"L": "#minecraft:leaves", "G": "minecraft:gold_ingot", "S": "#minecraft:logs", "Q": "minecraft:quartz_block"}),
           "holding_portrait": (["GPG", "IXI", "GIG"], {"G": "minecraft:gold_nugget", "P": "minecraft:painting", "I": "minecraft:iron_ingot", "X": "minecraft:chest"}),
           "credit_register": (["GGG", "BXB", "PPP"], {"G": "minecraft:gold_nugget", "B": "minecraft:bookshelf", "X": "minecraft:chest", "P": "#minecraft:planks"}),
           "trade_board": (["PPP", "SDS", "SIS"], {"P": "#minecraft:planks", "S": "minecraft:stick", "D": "minecraft:deepslate", "I": "minecraft:ink_sac"}),
           "trade_cart": (["WWW", "BXB", "PPP"], {"W": "minecraft:white_wool", "B": "minecraft:barrel", "X": "minecraft:minecart", "P": "#minecraft:planks"}),
           "trade_signpost": (["SSS", " F ", " C "], {"S": "#minecraft:signs", "F": "#minecraft:fences", "C": "minecraft:cobblestone"}),
           "survey_notebook": (["BF"], {"B": "minecraft:writable_book", "F": "minecraft:compass"})}
for n, (pattern, key) in RECIPES.items(): data(f"realms_economy/recipe/{n}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "key": key, "pattern": pattern, "result": {"id": f"realms_economy:{n}"}})
for n in [k for k in RECIPES if k != "survey_notebook"] + ["insurance_plaque"]:
    data(f"realms_economy/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [{"type": "minecraft:item", "name": f"realms_economy:{n}"}], "rolls": 1.0}], "random_sequence": f"realms_economy:blocks/{n}"})
axe = DATA / "minecraft/tags/block/mineable/axe.json"; t = json.loads(axe.read_text())
t["values"] += [f"realms_economy:{n}" for n in [k for k in RECIPES if k != "survey_notebook"] + ["insurance_plaque"] if f"realms_economy:{n}" not in t["values"]]
axe.write_text(json.dumps(t, indent=2) + "\n")

# ---------------------------------------------------------------- predmety 16×16
def icon(name, rows, col):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row.ljust(16, ".")):
            if ch != ".": img.putpixel((x, y), (*col[ch], 255))
    img.save(RES / f"textures/item/{name}.png")
    write(f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"realms_economy:item/{name}"}})
    write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"realms_economy:item/{name}"}})
PAL = {"o": (52, 34, 22), "p": (240, 228, 194), "q": (214, 194, 150), "i": (92, 72, 56), "r": (176, 44, 40), "R": (222, 92, 76), "n": (40, 62, 108), "N": (84, 114, 172), "g": (232, 190, 80), "G": (160, 114, 40), "w": (250, 246, 234), "l": (74, 140, 66), "b": (150, 104, 60), "k": (30, 28, 34)}
icon("insurance_policy", ["................", "..oooooooooo....", ".oppppppppppo...", ".opiiiiiiippo...", ".oppppppppppo...", ".oppprrrrpppo...", ".opprrRrrrppo...", ".oprrrrrrrrpo...", ".oppppggppppo...", ".oppppgppnnno...", ".opiiiggpnNno...", ".opppppppnNnno..", ".opiiiippnnnNo..", ".oqqqqqqqqnnno..", "..oooooooo.n.n..", "................"], PAL)
icon("survey_notebook", ["..........oo....", "..oooooooobgo...", ".onnnnnnnobGo...", ".onNnnnnobgo....", ".onpppppobGo....", ".onpiiiobgon....", ".onpppobGopn....", ".onprpobgopno...", ".onpppoGoppno...", ".onplpokopino...", ".onppppppppno...", ".onpgpiiiipno...", ".onppppppppno...", ".onnnnnnnnnno...", "..oooooooooo....", "................"], PAL)
def env(name, edge, seals):
    rows = [list(r.ljust(16, ".")) for r in ["................", "................", "................", ".oooooooooooooo.", ".oeppppppppppeo.", ".opeppppppppepo.", ".oppeppppppeppo.", ".opppeppppepppo.", ".oppppeeeeppppo.", ".oppppppppppppo.", ".oppppppppppppo.", ".oppppppppppppo.", ".oqqqqqqqqqqqqo.", ".oooooooooooooo.", "................", "................"]]
    for k in range(seals):
        x = 7 - (seals - 1) * 2 + k * 4
        for dx, dy, c in ((0, 0, "R"), (1, 0, "r"), (0, 1, "r"), (1, 1, "r"), (-1, 0, "r"), (2, 1, "r"), (0, 2, "r"), (1, -1, "r")): rows[8 + dy][x + dx] = c
    icon(name, ["".join(r) for r in rows], {**PAL, "e": edge})
env("reminder_1", (190, 168, 122), 1); env("reminder_2", (222, 164, 40), 2); env("reminder_3", (190, 48, 40), 3)
icon("waybill", ["................", "...oooooooooo...", "..oppppppppppo..", "..opiiiiiipppo..", "..oppppppppppo..", "..oppwwwwwpppo..", "..opwrwwrwwppo..", "..opwrwwrwwppo..", "..obbbbbbbbbpo..", "..oppkkppkkppo..", "..oppkkppkkppo..", "..oppppppppppo..", "..opiiiippggpo..", "..oqqqqqqqGgqo..", "...oooooooooo...", "................"], PAL)
