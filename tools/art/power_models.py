"""Modely, stavy, recepty a ikony míľnika 4: tlačiarenský lis, stánok s novinami, plagátová tabuľa, holubník, šachový stôl, koč.

Tvary a farby sú zo schváleného konceptu (docs/economy/32). Kreslia sa v priestore 48×48×48 px, predok = sever, a potom sa zväčšia na
veľkosť z konceptu; väčšie než 3×3×3 bloky sa rozdelia medzi časti bloku. Spustenie: python3 tools/art/power_models.py"""
from finance_models import *

PAPER = [(238, 230, 208), (244, 237, 217), (232, 223, 200)]
PURPLE, PURPLE_HI = [(84, 40, 92), (94, 46, 104), (74, 34, 82)], (150, 96, 160)
GOLD = plain(GOLD_COIN, BRASS_HI, BRASS_DARK)
GLASS = plain([(196, 224, 228), (208, 232, 236)])
BLACK = [(34, 30, 34), (42, 38, 42), (28, 25, 28)]


# ---------------------------------------------------------------- zápis veľkých modelov
def build(name, cubes, s, cols, rows, sz=None, size=256):
    """Zväčší model okolo stredu spodku na s-násobok a rozdelí ho medzi časti mriežky cols × rows. Vráti {časť: model}."""
    sz = sz or s; rng = random.Random(name); atlas = Image.new("RGBA", (size, size)); x = y = row = 0; cache = {}; parts = {}
    grid = sorted(range(cols * rows), key=lambda p: (abs(p % cols - cols // 2), abs(p // cols - 1)))
    def lay(lo, hi, faces):
        for p in grid:
            o = (p % cols * 16, p // cols * 16, 16)
            if all(lo[i] - o[i] >= -16.001 and hi[i] - o[i] <= 32.001 for i in range(3)):
                parts.setdefault(p, []).append({"from": [round(max(-16, lo[i] - o[i]), 3) for i in range(3)], "to": [round(min(32, hi[i] - o[i]), 3) for i in range(3)], "faces": faces}); return
        i = max(range(3), key=lambda k: hi[k] - lo[k]); mid = (lo[i] + hi[i]) / 2
        assert hi[i] - lo[i] > 8, (name, lo, hi)
        for half in (0, 1):
            a, b = list(lo), list(hi); (b if half == 0 else a)[i] = mid; f2 = {}
            for face, d in faces.items():
                u0, v0, u1, v1 = d["uv"]; um, vm = (u0 + u1) / 2, (v0 + v1) / 2
                if i == 0 and face in ("north", "south", "up", "down"): first = (half == 0) != (face == "north"); uv = [u0, v0, um, v1] if first else [um, v0, u1, v1]
                elif i == 1 and face not in ("up", "down"): uv = [u0, vm, u1, v1] if half == 0 else [u0, v0, u1, vm]
                else: uv = d["uv"]
                f2[face] = {"uv": [round(c, 4) for c in uv], "texture": "#t"}
            lay(a, b, f2)
    for n, (a, b, paint) in enumerate(cubes):
        d = [max(1, round(b[i] - a[i])) for i in range(3)]; faces = {}
        for face, (u, v) in SIZE_BY_FACE.items():
            w, h = d[u], d[v]; key = (id(paint), face if face in ("north", "south", "up") else "o", w, h, n % 5)
            if key not in cache:
                f = Face(w, h, rng); paint(face, f)
                if x + w > size: x, y, row = 0, y + row, 0
                assert y + h <= size, name
                atlas.paste(f.img, (x, y)); cache[key] = [round(c * 16 / size, 4) for c in (x, y, x + w, y + h)]; x += w; row = max(row, h)
            faces[face] = {"uv": cache[key], "texture": "#t"}
        g = lambda p: [(p[0] - 24) * s + cols * 8, p[1] * s, (p[2] - 24) * sz + 24]
        lay(g(a), g(b), faces)
    atlas.save(RES / f"textures/block/{name}.png"); out = {}
    for i, (p, els) in enumerate(sorted(parts.items())):
        m = f"{name}_{i}"; out[p] = m
        write(f"models/block/{m}.json", {"parent": "minecraft:block/block", "ambientocclusion": False, "texture_size": [size, size], "textures": {"t": f"realms_economy:block/{name}", "particle": "#t"}, "elements": els})
    return out


def loose(name, cubes, size=64, at=(16, 16, 16)):
    """Model bez bloku, ktorý kreslí hra sama (plagát, figúrka, koč): stred modelu je bod (8, 8, 8)."""
    emit(name, cubes, size, at); p = RES / f"models/block/{name}.json"; d = json.loads(p.read_text()); del d["parent"]; write(f"models/block/{name}.json", d)
    write(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"realms_economy:block/{name}"}})


def news(side="north"):
    """Titulná strana: hlavička, obrázok, stĺpce."""
    def p(face, f):
        f.noise(PAPER)
        if face != side or f.w < 6: return
        f.rect(1, 1, f.w - 1, max(2, f.h // 7), INK)
        f.rect(1, f.h // 7 + 1, f.w - 1, f.h // 7 + 2, RED[1])
        y0 = f.h // 7 + 3; mid = f.w // 2
        f.rect(1, y0, mid, y0 + f.h // 3, (150, 134, 106)); f.rect(2, y0 + f.h // 6, mid - 1, y0 + f.h // 3 - 1, (92, 78, 60))
        for y in range(y0, f.h - 1, 2):
            if y > y0 + f.h // 3: f.rect(1, y, mid - 1, y + 1, (140, 124, 98))
            f.rect(mid + 1, y, f.w - 1 - (y % 3), y + 1, (140, 124, 98))
    return p
def striped(c1, c2, n=4):
    def p(face, f):
        for x in range(f.w):
            for y in range(f.h):
                k = x if face == "north" else f.w - 1 - x if face in ("south", "up", "down") else 0
                f.put(x, y, random.Random(x * 31 + y).choice(c1 if (k // n) % 2 == 0 else c2))
    return p
def wheel(cx, z, R=7, col=((94, 66, 40), (104, 74, 46))):
    out = []
    for i in range(9):
        y0 = i * 2 * R / 9; dy = abs(y0 + R / 9 - R); w = max(2, (R * R - dy * dy) ** .5)
        out.append(([max(0, cx - w), y0, z], [min(48, cx + w), y0 + 2 * R / 9, z + 1.6], plain(list(col))))
    return out + [([cx - .8, 1, z - .3], [cx + .8, 2 * R - 1, z + 1.9], GOLD), ([cx - R + 1, R - .8, z - .3], [cx + R - 1, R + .8, z + 1.9], GOLD), ([cx - 1.8, R - 1.8, z - .8], [cx + 1.8, R + 1.8, z + 2.4], I)]


# ---------------------------------------------------------------- noviny
def press():
    c = [([5, 0, 14], [10, 4, 36], W(False)), ([38, 0, 14], [43, 4, 36], W(False)), ([6, 4, 22], [10, 42, 28], W()), ([38, 4, 22], [42, 42, 28], W()),
         ([4, 40, 20], [44, 46, 30], W(False)), ([3, 46, 19], [45, 48, 31], B), ([10, 31, 22], [38, 35, 28], W(False)),
         ([22, 24, 23], [26, 41, 27], I), ([21, 27, 22], [27, 30, 28], B), ([26, 28, 24], [40, 29.4, 25.6], W(False)), ([39, 27, 23], [42, 30.4, 26.6], B),
         ([15, 21, 15], [33, 24, 35], W(False)), ([14, 23, 14], [34, 24.4, 36], B),
         ([12, 12, 4], [36, 15, 44], W(False)), ([12, 9, 5], [15, 12, 43], I), ([33, 9, 5], [36, 12, 43], I), ([13, 0, 5], [16, 9, 8], W()), ([32, 0, 5], [35, 9, 8], W()), ([13, 0, 40], [16, 9, 43], W()), ([32, 0, 40], [35, 9, 43], W()),
         ([14, 15, 4.5], [34, 16, 17], news("up")), ([15, 15, 18], [33, 17, 34], I),
         ([18, 41, 19.4], [30, 45, 20], art(["y.yy.y", "yyyyyy"], {"y": GOLD_COIN[1]}, plain([NAVY[0]], BRASS_HI, BRASS[0])))]
    n = news("up")
    for i in range(6): c.append(([1, i * 1.5, 30], [11, i * 1.5 + 1.3, 44], n))  # hotové výtlačky
    return c + [([40, 4, 5], [46, 9, 11], plain(BLACK, (80, 76, 82))), ([41, 9, 6], [45, 9.6, 10], plain([(18, 16, 20)]))]
def kiosk():
    c = [([3, 0, 14], [45, 3, 42], W(False)), ([4, 3, 15], [44, 17, 18], W()), ([4, 3, 18], [7, 17, 41], W()), ([41, 3, 18], [44, 17, 41], W()), ([2, 17, 10], [46, 19, 20], W(False)),
         ([4, 3, 39], [44, 38, 41], W()), ([3, 17, 14], [6, 38, 17], W()), ([42, 17, 14], [45, 38, 17], W()), ([4, 19, 36], [44, 20, 39], W(False)), ([4, 27, 35], [44, 28, 39], W(False)),
         ([2, 37, 10], [46, 38, 42], W(False))]
    aw = striped(NAVY, CREAM, 6)
    for i, (y, z) in enumerate(((36, 4), (37.5, 8), (39, 12), (40.5, 17), (42, 22))): c.append(([1, y, z], [47, y + 2, z + 6 if i < 4 else 42], aw))
    c += [([1, 33.5, 4], [47, 36, 5], aw), ([9, 42, 10], [39, 48, 12], plain([NAVY[0], NAVY[1]], BRASS_HI, BRASS[0]))]
    up, front = news("up"), news()
    for i in range(4):
        x = 5 + i * 10
        c += [([x, 19 + k * .7, 11], [x + 8, 19.6 + k * .7, 19], up) for k in range(3 + i % 2)]
        c += [([x, 5, 14.4], [x + 8, 15, 15], front)]
        c += [([x, 20, 34.5 - 1], [x + 8, 27, 35], front), ([x + .5, 28, 34], [x + 7.5, 35, 35], plain([PURPLE[i % 3]] if i % 2 else [(196, 150, 60)], BRASS_HI, BRASS[0]))]
    return c
def poster_board(): return [([3, 0, 21], [7, 44, 26], W()), ([41, 0, 21], [45, 44, 26], W()), ([2, 43, 19], [46, 46, 28], W(False)), ([1, 46, 18], [47, 47.5, 29], plain(COPPER, COPPER_HI, COPPER_DARK)), ([7, 10, 22.5], [41, 43, 24.5], oak), ([6, 8, 21], [42, 10, 26], W(False))]
def poster_bank(face, f):
    f.noise([NAVY[1]]); f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS[0])
    if face != "north": return
    for y in range(f.h):
        for x in range(f.w):
            d = (x - 5.5) ** 2 + (y - 8) ** 2
            if d < 14: f.put(x, y, GOLD_COIN[1] if d > 5 else GOLD_COIN[0])
    f.rect(2, 15, 10, 17, WHITE); f.rect(3, 18, 9, 19, WHITE); f.rect(2, 21, 10, 23, RED_HI)
def poster_man(face, f):
    f.noise([(196, 58, 46), (186, 52, 42)])
    if face != "north": return
    for i in range(-12, 13, 4): [f.put(5 + int(i * k / 14), 12 - k // 2, (232, 170, 70)) for k in range(14)]
    f.rect(3, 3, 9, 5, BLACK[0]); f.rect(4, 1, 8, 4, BLACK[0]); f.rect(4, 5, 8, 10, (222, 178, 140)); f.rect(4, 8, 8, 10, (110, 74, 48)); f.rect(2, 10, 10, 17, PURPLE[1]); f.rect(5, 10, 7, 14, WHITE)
    f.rect(1, 18, 11, 23, CREAM[1]); f.rect(2, 19, 10, 20, INK); f.rect(3, 21, 9, 22, INK)
def poster_feast(face, f):
    f.noise([(232, 200, 110), (226, 192, 100)]); f.bevel(0, 0, f.w, f.h, WHITE, (150, 110, 40))
    if face != "north": return
    for x in range(1, 11): f.put(x, 3 + (x % 4 > 1), (RED[1], LEAF[1], NAVY[1])[x // 2 % 3]); f.put(x, 4 + (x % 4 > 1), (RED[1], LEAF[1], NAVY[1])[x // 2 % 3])
    f.rect(3, 8, 9, 15, (150, 92, 48)); f.rect(3, 8, 9, 10, WHITE); f.rect(9, 10, 11, 14, (120, 72, 36)); f.rect(2, 18, 10, 19, INK); f.rect(2, 21, 8, 22, INK)
def poster_shop(face, f):
    """Plagát predajne hráča: papier so stuhou; meno a tovar dokreslí hra."""
    f.noise([(244, 236, 214), (240, 231, 207)]); f.bevel(0, 0, f.w, f.h, GOLD_COIN[1], BRASS[0])
    if face != "north": return
    f.rect(1, 7, 11, 8, BRASS[1]); f.rect(1, 17, 11, 18, BRASS[1])
    f.rect(1, 19, 11, 23, RED[1]); f.rect(2, 20, 10, 21, GOLD_COIN[1]); f.rect(3, 21, 9, 22, CREAM[1])
SHOP = {"poster_shop": poster_shop}
POSTERS = {"poster_bank": poster_bank, "poster_man": poster_man, "poster_feast": poster_feast}
def poster(p, x=18.3): return [([x, 12, 21.6], [x + 11.4, 36, 22.4], p), ([x + 5, 35, 21], [x + 6.2, 36.2, 21.6], I)]
def pigeon(x, y, z, letter=False):
    w = plain([(214, 216, 222), (202, 205, 212)]); c = [([x, y, z], [x + 3, y + 2.6, z + 5], w), ([x + .4, y + 2, z - 1.6], [x + 2.6, y + 4.4, z + .8], plain([(150, 160, 176)])), ([x + 1.1, y + 2.6, z - 2.4], [x + 1.9, y + 3.2, z - 1.6], plain([(230, 150, 60)])), ([x - .3, y + .8, z + 1], [x, y + 2.4, z + 6], plain([(120, 126, 140)])), ([x + 3, y + .8, z + 1], [x + 3.3, y + 2.4, z + 6], plain([(120, 126, 140)]))]
    if letter: c.append(([x + .4, y - 1.6, z + .4], [x + 2.6, y - .2, z + 2], plain([RED[1]], WHITE, WHITE)))
    return c
def dovecote():
    c = [([21, 0, 21], [27, 20, 27], W()), ([16, 16, 16], [32, 18, 32], W(False)), ([12, 18, 12], [36, 21, 36], W(False)), ([15, 21, 15], [33, 36, 33], plain(CREAM, WHITE, (178, 164, 134)))]
    for a, h in ((11, 36), (13, 38), (15, 40), (17, 42), (19, 44), (21, 46)): c.append(([a, h, a], [48 - a, h + 2, 48 - a], plain([(150, 62, 48), (138, 54, 42)])))
    for x in (17, 25.5):
        for y in (22.5, 29.5): c += [([x, y, 14.6], [x + 5.5, y + 5, 15], plain([(40, 30, 24)])), ([x - .5, y - .8, 12.6], [x + 6, y, 15], W(False))]
    return c + pigeon(18.5, 29.6, 11.5) + pigeon(26, 22.6, 11, True) + pigeon(13, 21, 13) + pigeon(31, 21, 15)


# ---------------------------------------------------------------- magnáti
def coach():
    body = plain(PURPLE, PURPLE_HI, (52, 22, 58)); c = []
    for x, R in ((9, 6), (38, 8)): c += wheel(x, 9, R, (PURPLE[2], (62, 28, 70))) + wheel(x, 37, R, (PURPLE[2], (62, 28, 70)))
    c += [([5, 9, 14], [44, 11, 34], W(False)), ([15, 11, 13], [42, 33, 35], body), ([14, 32, 12], [43, 34, 36], GOLD), ([15, 34, 13], [42, 36, 35], body), ([18, 36, 15], [39, 38, 33], body), ([26, 38, 22], [31, 41, 26], GOLD),
          ([14, 19, 12.4], [43, 20.4, 13], GOLD), ([14, 11, 12.4], [43, 12.4, 13], GOLD), ([23, 13, 12.2], [34, 31, 13], plain(PURPLE, BRASS_HI, BRASS[0])), ([25, 22, 11.8], [32, 30, 12.2], GLASS), ([17, 22, 12.4], [21.5, 30, 13], GLASS), ([35.5, 22, 12.4], [40.5, 30, 13], GLASS),
          ([26, 14, 11.8], [31, 19, 12.2], art([".y.y.", "yyyyy", ".yyy."], {"y": GOLD_COIN[1]}, plain([RED[1]]))), ([32.4, 20.5, 11.6], [33.4, 21.6, 12.2], GOLD), ([24, 7, 9], [33, 8, 13], I),
          ([4, 17, 17], [13, 19, 31], W(False)), ([11, 19, 17], [13, 26, 31], plain(RED, RED_HI)), ([4, 19, 17], [11, 21, 31], plain(RED, RED_HI)), ([4, 11, 15], [6, 17, 33], W()), ([0, 9, 22], [5, 10.5, 23.5], W(False)), ([0, 9, 25], [5, 10.5, 26.5], W(False))]
    for z in (11, 35): c += [([13, 26, z - .5], [15.5, 31, z + 2], plain([(255, 220, 130), (255, 236, 170)], BRASS_HI, BRASS[0]))]
    return c


# ---------------------------------------------------------------- šachový stôl
def chess_table():
    def top(face, f):
        wood(f, False)
        if face != "up": return
        f.rect(4, 4, f.w - 4, f.h - 4, BRASS[2]); n = (f.w - 10) // 8
        for i in range(8):
            for k in range(8): f.rect(5 + i * n, 5 + k * n, 5 + i * n + n, 5 + k * n + n, CREAM[(i + k) % 3] if (i + k) % 2 else (86, 56, 38))
    return [([10, 0, 10], [38, 3, 38], W(False)), ([18, 3, 18], [30, 13, 30], W()), ([14, 13, 14], [34, 15, 34], B), ([3, 15, 3], [45, 18, 45], top)]
LT, DK = plain([(232, 196, 104), (222, 182, 88)], BRASS_HI, BRASS_DARK), plain(BLACK, (92, 84, 92), (14, 12, 14))
def p_bank(m):
    o = [([-2.6, 0, -2], [2.6, 1, 2], m), ([-2.6, 5, -2], [2.6, 6, 2], m), ([-1.8, 6, -1.6], [1.8, 7, 1.6], m), ([-.8, 7, -1.2], [.8, 8, 1.2], m)]
    return o + [([d - .5, 1, e], [d + .5, 5, e + 1], m) for d in (-2, 0, 2) for e in (-1.6, .6)]
def p_house(m): return [([-1.7, 0, -1.7], [1.7, 3.4, 1.7], m), ([-2.2, 3.4, -1.9], [2.2, 4.2, 1.9], m), ([-1.4, 4.2, -1.9], [1.4, 5, 1.9], m), ([-.6, 5, -1.9], [.6, 5.8, 1.9], m)]
def p_man(m, king=False):
    h = 3 if king else 0; o = [([-1.8, 0, -1.8], [1.8, 1.2, 1.8], m), ([-1.1, 1.2, -1.1], [1.1, 5 + h, 1.1], m), ([-1.5, 5 + h, -1.5], [1.5, 7.6 + h, 1.5], m)]
    return o + ([([a - .4, 10.6, b - .4], [a + .4, 12.4, b + .4], plain([RED_HI] if a == b else GOLD_COIN)) for a in (-1.1, 0, 1.1) for b in (-1.1, 1.1)] if king else [([-1.9, 7.6, -1.9], [1.9, 8.2, 1.9], m), ([-1, 8.2, -1], [1, 9.8, 1], m)])
def p_paper(m): return [([-1.8, 0, -1], [1.8, 5.4, .4], news()), ([-2, 0, -1.4], [2, .8, .8], m)]
SQUARES = {"light": {"king": [(4, 1)], "bank": [(2, 1), (6, 0)], "house": [(1, 3), (5, 3), (7, 2)], "paper": [(3, 3)]}, "dark": {"bank": [(1, 6), (5, 5)], "man": [(3, 7), (6, 7)], "house": [(2, 5), (7, 5)]}}
def piece(kind, dark): m = DK if dark else LT; return {"bank": p_bank, "house": p_house, "man": p_man, "paper": p_paper, "king": lambda x: p_man(x, True)}[kind](m)


# ---------------------------------------------------------------- ikony
PAL = {"o": (52, 34, 22), "p": (240, 228, 194), "q": (214, 194, 150), "i": (92, 72, 56), "r": (176, 44, 40), "R": (222, 92, 76), "n": (40, 62, 108), "N": (84, 114, 172), "g": (232, 190, 80), "G": (160, 114, 40), "w": (250, 246, 234), "k": (30, 28, 34), "s": (206, 210, 218), "S": (140, 148, 164)}
ICONS = {
    "newspaper": ["................", "..oooooooooooo..", ".oppppppppppppo.", ".opkkkkkkkkkkpo.", ".opkpkpkpkpkkpo.", ".oprrrrrrrrrrpo.", ".oppppppppppppo.", ".opnnnnnpiiiipo.", ".opnNNnnppppppo.", ".opnNnnnpiiippo.", ".opnnnnnppppppo.", ".oppppppppiiipo.", ".opiiiiipppppo..", ".oqqqqqqqqqqo...", "..oooooooooo....", "................"],
    "pigeon_message": ["................", "................", "...oooo.........", "..ossSso........", ".gosksso........", "..osssso....oo..", "...ossssooooSo..", "...osssSSSSSo...", "...ossSSSSSo....", "....ossssso.....", ".....ooooo......", "......g.g.......", "....oRRrpo......", "....opppqo......", "....oooooo......", "................"],
    "imperial_seal": ["................", ".....oooooo.....", "....orrRRrro....", "....orgggGro....", "....orrgGrro....", "....orrrrrro....", "....oggggggo....", "...ogGoooogGo...", "..ogGo....ogGo..", "..ogo......oGo..", "..ogo......oGo..", "..oggo....oGGo..", "...oggooooGGo...", "....oggggGGo....", ".....oooooo.....", "................"]}
def icons():
    for n, rows in ICONS.items():
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, r in enumerate(rows):
            for x, ch in enumerate(r.ljust(16, ".")):
                if ch != ".": img.putpixel((x, y), (*PAL[ch], 255))
        img.save(RES / f"textures/item/{n}.png")
        write(f"models/item/{n}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"realms_economy:item/{n}"}})
        write(f"items/{n}.json", {"model": {"type": "minecraft:model", "model": f"realms_economy:item/{n}"}})


if __name__ == "__main__":
    # názov: kocky, mierka z konceptu, šírka a výška v blokoch, mierka do hĺbky, mierka a posun v inventári
    BLOCKS = {"printing_press": (press(), 1.3, 3, 4, 1.2, .3, -4), "news_stand": (kiosk(), 1.3, 3, 4, 1.2, .3, -4), "poster_board": (poster_board(), 1.1, 3, 3, 1.1, .3, -4),
              "dovecote": (dovecote(), 1.6, 3, 5, 1.5, .3, -4), "chess_table": (chess_table(), 1.14, 3, 1, 1.14, .3, 0)}
    for n, (cubes, s, cols, rows, sz, scale, lift) in BLOCKS.items():
        out = build(n, cubes, s, cols, rows, sz); show = cubes
        if n == "poster_board": show = cubes + [q for i, p in enumerate(POSTERS.values()) for q in poster(p, 6 + i * 12.2)]
        if n == "chess_table":
            for color, kinds in SQUARES.items():
                for kind, places in kinds.items():
                    for i, k in places:
                        x, z = 10 + i * 4.4, 10 + k * 4.4; show = show + [([a[0] + x, a[1] + 18, a[2] + z], [b[0] + x, b[1] + 18, b[2] + z], p) for a, b, p in piece(kind, color == "dark")]
        emit(n, show, 256)
        states(n, cols * rows, lambda p, _: out.get(p)); item(n, n, scale, lift)
        data(f"realms_economy/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}], "entries": [{"type": "minecraft:item", "name": f"realms_economy:{n}"}], "rolls": 1.0}], "random_sequence": f"realms_economy:blocks/{n}"})
        print(n, out)
    for n, p in (POSTERS | SHOP).items(): loose(n, poster(p))
    for color, kinds in {"light": ("king", "bank", "house", "paper"), "dark": ("bank", "house", "man", "paper")}.items():
        # Spodok figúrky je v strede modelu, aby ju hra postavila na políčko.
        for k in kinds: loose(f"chess_{color}_{k}", [([a[0] + 24, a[1] + 24, a[2] + 24], [b[0] + 24, b[1] + 24, b[2] + 24], p) for a, b, p in piece(k, color == "dark")])
    loose("magnate_coach", coach(), 256)
    icons()
    NEW = {"printing_press": (["PIP", "LBL", "PPP"], {"I": "minecraft:iron_block", "B": "minecraft:iron_ingot", "L": "#minecraft:logs", "P": "#minecraft:planks"}),
           "news_stand": (["BWB", "S S", "PPP"], {"B": "minecraft:blue_wool", "W": "minecraft:white_wool", "S": "minecraft:stick", "P": "#minecraft:planks"}),
           "poster_board": (["CCC", "PAP", "S S"], {"C": "minecraft:copper_ingot", "A": "minecraft:paper", "P": "#minecraft:planks", "S": "minecraft:stick"}),
           "dovecote": (["BBB", "WHW", " L "], {"B": "minecraft:brick", "W": "minecraft:white_terracotta", "H": "minecraft:hay_block", "L": "#minecraft:logs"}),
           "chess_table": (["GKG", "PPP", " L "], {"G": "minecraft:gold_ingot", "K": "minecraft:black_dye", "P": "#minecraft:planks", "L": "#minecraft:logs"})}
    for n, (pattern, key) in NEW.items():
        data(f"realms_economy/recipe/{n}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "key": key, "pattern": pattern, "result": {"id": f"realms_economy:{n}"}})
    t = json.loads(axe.read_text())
    t["values"] += [f"realms_economy:{n}" for n in NEW if f"realms_economy:{n}" not in t["values"]]
    axe.write_text(json.dumps(t, indent=2) + "\n")
