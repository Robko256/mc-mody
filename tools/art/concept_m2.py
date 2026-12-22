"""Návrhové modely a scény míľnika 2 (len náhľad na schválenie, nie obsah hry). Model je 48×48×48, predok = sever."""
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
            w, h = d[u], d[v]; key = (id(paint), face if face == "north" else "o", w, h, len(els) % 5)
            if key not in cache:
                f = Face(w, h, rng); paint(face, f)
                if x + w > size: x, y, row = 0, y + row, 0
                assert y + h <= size, name
                atlas.paste(f.img, (x, y)); cache[key] = [c * 16 / size for c in (x, y, x + w, y + h)]; x += w; row = max(row, h)
            faces[face] = {"uv": cache[key], "texture": "#t"}
        for c in (*a, *b): assert 0 <= c <= 48, (name, a, b)
        els.append({"from": [c - 16 for c in a], "to": [c - 16 for c in b], "faces": faces})
    for d in ("textures/item/concept", "models/item/concept", "items"): (RES / d).mkdir(parents=True, exist_ok=True)
    atlas.save(RES / f"textures/item/concept/{name}.png")
    (RES / f"models/item/concept/{name}.json").write_text(json.dumps({"textures": {"t": f"realms_economy:item/concept/{name}", "particle": "#t"}, "elements": els}))
    (RES / f"items/concept_{name}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"realms_economy:item/concept/{name}"}}))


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
def tree():
    r = random.Random(4); c = [([12, 0, 14], [36, 3, 34], plain(MARBLE, WHITE, (160, 156, 148))), ([14, 3, 16], [34, 9, 32], plain(MARBLE, WHITE, (160, 156, 148))), ([13, 9, 15], [35, 11, 33], B),
        ([17, 5, 15.5], [31, 8, 16], art(["ggggggggg"], {"g": BRASS[1]}, plain([NAVY[0]])))]
    for _ in range(26):
        x, z = r.uniform(15, 31), r.uniform(17, 29); c.append(([x, 11, z], [x + 2, 11.6 + r.random() * 1.6, z + 2], plain([GOLD_COIN[_ % 3]])))
    T = lambda face, f: brass(f, False)
    path = [(24, 11), (24, 14), (23.4, 17), (23, 20), (23.4, 23), (24, 26), (24.4, 29), (24, 32), (24, 35)]
    for i, (x, y) in enumerate(path): s = 3 - i * .22; c.append(([x - s, y, 24 - s], [x + s, y + 3, 24 + s], T))
    def branch(y, dx, dz, n, rise):
        x, z = 24, 24
        for i in range(n): x += dx * 2; z += dz * 2; yy = y + i * rise; c.append(([x - 1.3, yy, z - 1.3], [x + 1.3, yy + 2.4, z + 1.3], T))
        return x, y + n * rise, z
    def leaves(x, y, z, cols, n=22, s=5):
        for i in range(n):
            a, b, d, w = r.gauss(0, s * .52), r.gauss(0, s * .36), r.gauss(0, s * .5), r.uniform(2.4, 4.6)
            lo = [max(0, min(43, v)) for v in (x + a - w / 2, y + b - w / 2 + 2, z + d - w / 2)]; c.append((lo, [min(48, v + w) for v in lo], plain([cols[i % len(cols)], cols[(i + 1) % len(cols)]])))
    def shield(x, y, z, cols):
        x = max(3, min(45, x)); c.extend([([x - .3, y + 5, z - .3], [x + .3, y + 8, z + .3], T), ([x - 3, y, z - .6], [x + 3, y + 5, z + .6], plain(cols, BRASS_HI, BRASS[0])), ([x - 2, y - 1.5, z - .6], [x + 2, y, z + .6], plain(cols)), ([x - 1, y + 1, z - 1], [x + 1, y + 3, z - .6], plain([GOLD_COIN[1]]))])
    for y, dx, n, cols, sh, m in ((20, -1, 7, LEAF, NAVY, 24), (17, 1, 7, SICK, [(150, 110, 40)], 15), (28, 1, 6, LEAF, GREEN, 26), (30, -1, 4, LEAF, RED, 22)):
        x, yy, z = branch(y, dx, -.12, n, .7 if n > 5 else 1.2); leaves(x, yy + 1, z, cols, m, 5.4); shield(x + dx, yy - 8, z - 3, sh)
    x, yy, z = branch(23, .35, -1, 4, .4); shield(x, yy - 7, z, [(90, 84, 80)])  # suchý konár = krach
    for i in range(4): c.append(([x - 2 + i, yy + 2 + i, z - 1], [x - 1 + i, yy + 4 + i, z], plain(DEAD)))
    leaves(24, 38, 24, LEAF, 34, 6); c += [([21.5, 43, 21.5], [26.5, 45, 26.5], T), ([23, 45, 23], [25, 48, 25], T)]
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


for n, c in (("mark", mark(NAVY, NAVY_HI)), ("mark_damaged", mark(NAVY, NAVY_HI, True)), ("mark_green", mark(GREEN, GREEN_HI)), ("map_table", map_table()), ("tree", tree()), ("portrait", portrait()), ("portrait_open", portrait_open()), ("cabinet", cabinet()),
             ("letter1", letter(PARCH_DARK, PARCH, 1)), ("letter2", letter((206, 158, 60), [(240, 214, 140), (234, 206, 128)], 2)), ("letter3", letter(RED[1], [(236, 200, 184), (230, 190, 174)], 3)), ("wagon", wagon()), ("signpost", signpost()), ("chalk", chalk())):
    emit(n, c, 512 if n in ("tree", "cabinet", "map_table", "wagon") else 256)

# ---------------------------------------------------------------- predmety 16×16
def icon(name, rows, col):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row.ljust(16, ".")):
            if ch != ".": img.putpixel((x, y), (*col[ch], 255))
    img.save(RES / f"textures/item/concept/{name}.png")
    (RES / f"models/item/concept/{name}.json").write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"realms_economy:item/concept/{name}"}}))
    (RES / f"items/concept_{name}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"realms_economy:item/concept/{name}"}}))
PAL = {"o": (52, 34, 22), "p": (240, 228, 194), "q": (214, 194, 150), "i": (92, 72, 56), "r": (176, 44, 40), "R": (222, 92, 76), "n": (40, 62, 108), "N": (84, 114, 172), "g": (232, 190, 80), "G": (160, 114, 40), "w": (250, 246, 234), "l": (74, 140, 66), "b": (150, 104, 60), "k": (30, 28, 34)}
icon("i_policy", ["................", "..oooooooooo....", ".oppppppppppo...", ".opiiiiiiippo...", ".oppppppppppo...", ".oppprrrrpppo...", ".opprrRrrrppo...", ".oprrrrrrrrpo...", ".oppppggppppo...", ".oppppgppnnno...", ".opiiiggpnNno...", ".opppppppnNnno..", ".opiiiippnnnNo..", ".oqqqqqqqqnnno..", "..oooooooo.n.n..", "................"], PAL)
icon("i_survey", ["..........oo....", "..oooooooobgo...", ".onnnnnnnobGo...", ".onNnnnnobgo....", ".onpppppobGo....", ".onpiiiobgon....", ".onpppobGopn....", ".onprpobgopno...", ".onpppoGoppno...", ".onplpokopino...", ".onppppppppno...", ".onpgpiiiipno...", ".onppppppppno...", ".onnnnnnnnnno...", "..oooooooooo....", "................"], PAL)
def env(name, edge, seals):
    rows = [list(r.ljust(16, ".")) for r in ["................", "................", "................", ".oooooooooooooo.", ".oeppppppppppeo.", ".opeppppppppepo.", ".oppeppppppeppo.", ".opppeppppepppo.", ".oppppeeeeppppo.", ".oppppppppppppo.", ".oppppppppppppo.", ".oppppppppppppo.", ".oqqqqqqqqqqqqo.", ".oooooooooooooo.", "................", "................"]]
    for k in range(seals):
        x = 7 - (seals - 1) * 2 + k * 4
        for dx, dy, c in ((0, 0, "R"), (1, 0, "r"), (0, 1, "r"), (1, 1, "r"), (-1, 0, "r"), (2, 1, "r"), (0, 2, "r"), (1, -1, "r")): rows[8 + dy][x + dx] = c
    icon(name, ["".join(r) for r in rows], {**PAL, "e": edge})
env("i_notice1", (190, 168, 122), 1); env("i_notice2", (222, 164, 40), 2); env("i_notice3", (190, 48, 40), 3)
icon("i_waybill", ["................", "...oooooooooo...", "..oppppppppppo..", "..opiiiiiipppo..", "..oppppppppppo..", "..oppwwwwwpppo..", "..opwrwwrwwppo..", "..opwrwwrwwppo..", "..obbbbbbbbbpo..", "..oppkkppkkppo..", "..oppkkppkkppo..", "..oppppppppppo..", "..opiiiippggpo..", "..oqqqqqqqGgqo..", "...oooooooooo...", "................"], PAL)
icon("i_key", ["................", "....oooo........", "...ogggGo.......", "..oggooGGo......", "..ogo..oGo......", "..ogo..oGo......", "..oggooGGo......", "...ogggGo.......", "....oogGoo......", ".....oogGoo.....", "......oogGo.....", ".......oogGoo...", ".......ogGogGo..", "........oo.ogGo.", "............oo..", "................"], PAL)

# ---------------------------------------------------------------- scény (príkazy a pohľady kamery)
L = []
Y = -60
def b(x, y, z, s): L.append(f"setblock {x} {Y + y} {z} minecraft:{s}")
def fill(x0, y0, z0, x1, y1, z1, s): L.append(f"fill {x0} {Y + y0} {z0} {x1} {Y + y1} {z1} minecraft:{s}")
def show(m, x, y, z, yaw=0, s=1.0):
    """Stred modelu 48×48×48 na (x, y, z); yaw 0 = predok na juh."""
    L.append(f'summon item_display {x} {Y + y} {z} {{Rotation:[{yaw}f,0f],item:{{id:"minecraft:stick",count:1,components:{{"minecraft:item_model":"realms_economy:concept_{m}"}}}},transformation:{{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[{s}f,{s}f,{s}f]}},brightness:{{sky:15,block:9}}}}')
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
def frame3(x0, y0, z0, x1, y1, z1, color):
    """Farebný obrys rizika okolo blokov (tenké kocky)."""
    t = .07
    for ax in range(3):
        lo, hi = [x0, y0, z0], [x1, y1, z1]; o = [a for a in range(3) if a != ax]
        for i in (0, 1):
            for k in (0, 1):
                pos = lo[:]; pos[o[0]] = (lo, hi)[i][o[0]] - t / 2; pos[o[1]] = (lo, hi)[k][o[1]] - t / 2
                sc = [t, t, t]; sc[ax] = hi[ax] - lo[ax]
                L.append(f'summon block_display {pos[0]} {Y + pos[1]} {pos[2]} {{block_state:{{Name:"minecraft:{color}_concrete"}},transformation:{{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[{sc[0]}f,{sc[1]}f,{sc[2]}f]}},brightness:{{sky:15,block:15}}}}')
def tag(t, x, y, z, color, yaw=0, s=1.1): text(t, x, y, z, s, color, yaw, -803200752)

# 1 poisťovňa
cottage(0, 0); show("mark", 5.5, 2.4, 1.05, 0, .8); cottage(-13, -5); cottage(15, -8); tree_(11, 3); tree_(-3, 3, 6); fill(-14, -1, 9, 16, -1, 10, "dirt_path")
view("ins_house", "Poistený dom má pri dverách značku poisťovne", 5.4, 2.5, 8.4, 176, 0)
cottage(24, 0, True); tree_(36, 3); tree_(20, 2, 6); fill(22, -1, 9, 38, -1, 10, "dirt_path"); show("mark_damaged", 27.5, 2.3, 1.05, 0, .8); text("ŠKODA", 27.5, 2.29, 1.3, 1.05, "white")
mob("villager", 28.2, 4.2, 20, ',VillagerData:{profession:"minecraft:mason",level:4,type:"minecraft:plains"}')
view("ins_damage", "Po požiari: červená páska, lešenie a stavbári poisťovne", 29.8, 2.5, 8.8, 176, 0)
room(48, -6, 10, "spruce_planks", "dark_oak_planks", rug="blue_carpet"); show("map_table", 53, 2.1, -1.6, 0, 1.4)
for x in (50, 51, 55, 56): fill(x, 1, -5, x, 3, -5, "bookshelf");
fill(50, 0, -5, 51, 0, -5, "barrel"); fill(55, 0, -5, 56, 0, -5, "barrel"); b(49, 2, -5, "wall_torch[facing=south]"); b(57, 2, -5, "wall_torch[facing=south]")
show("mark", 53, 2.9, -4.9, 0, 1.1);
mob("villager", 50.2, -2.6, -60, ',VillagerData:{profession:"minecraft:cartographer",level:4,type:"minecraft:plains"}')
view("ins_table", "Mapový stôl poisťovne: poistené domy majú vlajku, horiaci dom je škoda", 53.6, 2.1, 1.9, 172, 24)
# 2 holding
room(72, -6, 10, "stripped_dark_oak_wood", "polished_blackstone_bricks"); fill(75, 0, -4, 79, 0, 2, "red_carpet"); show("tree", 77.5, 2.1, -3.2, 0, 1.4)
show("portrait", 74.4, 2.2, -4.95, 0, .9); show("portrait", 80.6, 2.2, -4.95, 0, .9)
for x in (73, 81): b(x, 0, -4, "chiseled_bookshelf")
b(74, 3, -5, "air"); mob("villager", 80.6, -3.4, 25, ',VillagerData:{profession:"minecraft:librarian",level:5,type:"minecraft:plains"},CustomName:"Manažér · úroveň 3",CustomNameVisible:1b')
view("hold_tree", "Strom holdingu: každá vetva je firma, listy ukazujú, ako sa jej darí", 77.5, 1.5, 1.7, 180, -1)
room(95, -6, 10, "stripped_dark_oak_wood", "polished_blackstone_bricks"); show("portrait", 98.5, 2, -4.95, 0, 1.0); show("portrait_open", 102.1, 2, -4.95, 0, 1.0)
b(96, 2, -5, "wall_torch[facing=south]"); b(104, 2, -5, "wall_torch[facing=south]"); b(100, 0, -5, "dark_oak_trapdoor[half=bottom]"); b(103, 0, -5, "barrel")
view("hold_safe", "Portrét zakladateľa skrýva trezor: odtiaľ sa zadávajú presuny z dcér", 100, 2.0, -1.4, 180, 5)
# 3 register
room(120, -6, 10, "stone_bricks", "polished_andesite", "polished_deepslate"); show("cabinet", 124.5, 1.95, -4.1, 0, 1.3); b(121, 0, -5, "polished_deepslate"); b(121, 1, -5, "lantern"); fill(127, 0, -5, 129, 0, -5, "barrel"); b(128, 1, -5, "lantern")
fill(127, 1, -5, 127, 2, -5, "bookshelf"); fill(129, 1, -5, 129, 2, -5, "bookshelf"); mob("villager", 128.4, -3.6, 40, ',VillagerData:{profession:"minecraft:librarian",level:3,type:"minecraft:plains"}')
view("reg_cabinet", "Kartotéka centrálnej banky: každý dlžník má svoju zásuvku", 125.4, 1.8, .4, 178, 1)
cottage(144, 0); show("letter1", 146.1, 2.7, 1.03, 0, 1.0); show("letter2", 148.5, 2.1, 1.03, 0, .85); show("letter3", 150.9, 2.7, 1.03, 0, 1.0); fill(145, 0, 1, 152, 1, 1, "air")
fill(145, 2, 0, 146, 3, 0, "white_terracotta"); fill(150, 2, 0, 151, 3, 0, "white_terracotta")
view("reg_letters", "Upomienky na dome dlžníka: prvá, druhá a tretia s tromi pečaťami", 148.5, 1.6, 4.4, 180, 0)
# 4 obchod medzi mestami
fill(166, -1, -5, 186, -1, 6, "dirt_path"); fill(166, -1, -5, 170, -1, 6, "gravel"); cottage(176, -8)
show("wagon", 174.2, 2.4, -1.5, 0, 1.6); show("signpost", 180.5, 2.25, .5, 0, 1.5); show("chalk", 169.8, 1.5, 2.4, -22, 1.0)
text("Prístavné 3 dni", 180.3, 3.33, .88, 1.35, "#1a1008"); text("Horné mesto 4 dni", 180.7, 2.4, .88, 1.3, "#1a1008"); text("DNES PRÍDE\nvlna 80 ks\n\nZAJTRA ODÍDE\nchlieb 200 ks", 169.84, .98, 2.5, .95, "#e8ece4", -22); tree_(164, -6); tree_(189, -5, 6)
mob("horse", 170.4, -1.3, 90, ',Tame:1b,Variant:3'); mob("villager", 177.2, .8, 30, ',VillagerData:{profession:"minecraft:leatherworker",level:3,type:"minecraft:plains"}')
fill(178, 0, -4, 179, 0, -4, "barrel[facing=up]"); b(178, 1, -4, "barrel[facing=south]"); b(182, 0, -3, "hay_block"); b(183, 0, -3, "hay_block"); b(183, 1, -3, "hay_block")
view("trade_station", "Obchodná stanica: voz s tovarom, smerovník do dvoch miest, tabuľa príchodov", 175.4, 2.4, 8.6, 180, 1)
# obhliadka skladu: riziká sa zvýraznia priamo na blokoch
X = 212
fill(X - 1, -1, -7, X + 11, -1, 1, "coarse_dirt"); fill(X, 0, -6, X + 7, 3, -6, "stone_bricks"); fill(X, 0, -6, X, 3, 0, "stone_bricks"); fill(X + 7, 0, -6, X + 7, 3, 0, "stone_bricks")
for i in range(5): fill(X - 1 + i, 4 + i, -7, X - 1 + i, 4 + i, 1, "spruce_stairs[facing=east]"); fill(X + 8 - i, 4 + i, -7, X + 8 - i, 4 + i, 1, "spruce_stairs[facing=west]")
for i in range(1, 4): fill(X + i, 3 + i, -6, X + 7 - i, 3 + i, -6, "spruce_planks")
for px in (X, X + 7): fill(px, 0, 0, px, 3, 0, "dark_oak_log")
fill(X, 4, 0, X + 7, 4, 0, "dark_oak_log[axis=x]")
fill(X + 1, 0, -5, X + 2, 1, -4, "barrel"); fill(X + 4, 0, -5, X + 6, 0, -4, "hay_block"); b(X + 5, 1, -5, "hay_block"); b(X + 1, 0, -2, "chest[facing=east]"); b(X + 6, 1, -5, "cobweb"); b(X + 6, 3, -5, "cobweb"); b(X + 1, 3, -5, "cobweb")
fill(X + 9, 0, 0, X + 11, 0, 2, "stone_bricks"); b(X + 10, 0, 1, "water");
for dx, dz in ((9, 0), (11, 0), (9, 2), (11, 2)): b(X + dx, 1, dz, "dark_oak_fence"); b(X + dx, 2, dz, "dark_oak_fence")
fill(X + 9, 3, 0, X + 11, 3, 2, "spruce_slab")

for i in range(5):
    for bx in (X - 1 + i, X + 8 - i): frame3(bx, 4 + i, -7, bx + 1, 5 + i, 2, "red")
tag("Drevená strecha  +20 %", X + 4, 9.4, 2, "#ffb3a6", 0, 2.4)
frame3(X + 1, 0.02, -5, X + 7, 3.98, -.1, "orange"); tag("Tma vnútri  +15 %", X + 4, 2.3, .3, "#ffd27a", 0, 2.1)
frame3(X + 9, 0, 0, X + 12, 1.02, 3, "lime"); tag("Studňa  −10 %", X + 10.6, 4.1, 3.1, "#c4f0a8", 0, 2.1)
mob("villager", X + 1.6, 2.6, -40, ',VillagerData:{profession:"minecraft:cartographer",level:3,type:"minecraft:plains"}'); tree_(X - 5, -3); tree_(X + 15, -5, 6)
view("ins_survey", "Obhliadka: riziká vidíš priamo na stavbe", X + 5.4, 3.0, 11.0, 180, -6)

for n, t in (("i_survey", "Obhliadkový zápisník"), ("i_policy", "Poistná zmluva"), ("i_notice1", "1. upomienka"), ("i_notice2", "2. upomienka"), ("i_notice3", "3. upomienka"), ("i_waybill", "Nákladný list"), ("i_key", "Kľúč od trezoru")):
    L.append(f'ITEM minecraft:stick[minecraft:item_model="realms_economy:concept_{n}",minecraft:item_name="{t}"] 1')
Path(ROOT / "economy/run-review").mkdir(exist_ok=True)
(ROOT / "economy/run-review/concept.txt").write_text("\n".join(L), encoding="utf-8")
