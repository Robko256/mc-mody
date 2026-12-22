"""Návrhové modely a scény zvyšku Economy (fáza 3 a odložené veci); len náhľad na schválenie, nie obsah hry.

python3 tools/art/concept_m3.py .   → modely, textúry a economy/run-review/concept3.txt"""
from concept_kit import *

PAPER = [(238, 230, 208), (244, 237, 217), (232, 223, 200)]
PURPLE, PURPLE_HI = [(84, 40, 92), (94, 46, 104), (74, 34, 82)], (150, 96, 160)
TEAL = [(40, 104, 116), (46, 116, 128), (34, 92, 104)]
SLATE = [(38, 46, 52), (42, 51, 57), (35, 42, 48)]
GOLD = plain(GOLD_COIN, BRASS_HI, BRASS_DARK)
GLASS = plain([(196, 224, 228), (208, 232, 236)])
BLACK = [(34, 30, 34), (42, 38, 42), (28, 25, 28)]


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
def coins(x, y, z, n, r=1.6):
    return [([x - r, y + i * .8, z - r], [x + r, y + i * .8 + .7, z + r], GOLD) for i in range(n)]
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
    for i in range(6): c.append(([1, i * 1.5, 30], [11, i * 1.5 + 1.3, 44], news("up")))  # hotové výtlačky
    c += [([40, 4, 5], [46, 9, 11], plain(BLACK, (80, 76, 82))), ([41, 9, 6], [45, 9.6, 10], plain([(18, 16, 20)]))]
    return c
def sheet(): return [([12, 8, 23], [36, 42, 24], news())]
def kiosk():
    c = [([3, 0, 14], [45, 3, 42], W(False)), ([4, 3, 15], [44, 17, 18], W()), ([4, 3, 18], [7, 17, 41], W()), ([41, 3, 18], [44, 17, 41], W()), ([2, 17, 10], [46, 19, 20], W(False)),
         ([4, 3, 39], [44, 38, 41], W()), ([3, 17, 14], [6, 38, 17], W()), ([42, 17, 14], [45, 38, 17], W()), ([4, 19, 36], [44, 20, 39], W(False)), ([4, 27, 35], [44, 28, 39], W(False)),
         ([2, 37, 10], [46, 38, 42], W(False))]
    aw = striped(NAVY, CREAM, 6)
    for i, (y, z) in enumerate(((36, 4), (37.5, 8), (39, 12), (40.5, 17), (42, 22))): c.append(([1, y, z], [47, y + 2, z + 6 if i < 4 else 42], aw))
    c += [([1, 33.5, 4], [47, 36, 5], aw), ([9, 42, 10], [39, 48, 12], plain([NAVY[0], NAVY[1]], BRASS_HI, BRASS[0]))]
    for i in range(4):
        x = 5 + i * 10
        c += [([x, 19 + k * .7, 11], [x + 8, 19.6 + k * .7, 19], news("up")) for k in range(3 + i % 2)]
        c += [([x, 5, 14.4], [x + 8, 15, 15], news())]
        c += [([x, 20, 34.5 - 1], [x + 8, 27, 35], news()), ([x + .5, 28, 34], [x + 7.5, 35, 35], plain([PURPLE[i % 3]] if i % 2 else [(196, 150, 60)], BRASS_HI, BRASS[0]))]
    return c
def posters():
    def bank(face, f):
        f.noise([NAVY[1]]); f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS[0])
        if face != "north": return
        for y in range(f.h):
            for x in range(f.w):
                d = (x - 5.5) ** 2 + (y - 8) ** 2
                if d < 14: f.put(x, y, GOLD_COIN[1] if d > 5 else GOLD_COIN[0])
        f.rect(2, 15, 10, 17, WHITE); f.rect(3, 18, 9, 19, WHITE); f.rect(2, 21, 10, 23, RED_HI)
    def man(face, f):
        f.noise([(196, 58, 46), (186, 52, 42)])
        if face != "north": return
        for i in range(-12, 13, 4): [f.put(5 + int(i * k / 14), 12 - k // 2, (232, 170, 70)) for k in range(14)]
        f.rect(3, 3, 9, 5, BLACK[0]); f.rect(4, 1, 8, 4, BLACK[0]); f.rect(4, 5, 8, 10, (222, 178, 140)); f.rect(4, 8, 8, 10, (110, 74, 48)); f.rect(2, 10, 10, 17, PURPLE[1]); f.rect(5, 10, 7, 14, WHITE)
        f.rect(1, 18, 11, 23, CREAM[1]); f.rect(2, 19, 10, 20, INK); f.rect(3, 21, 9, 22, INK)
    def feast(face, f):
        f.noise([(232, 200, 110), (226, 192, 100)]); f.bevel(0, 0, f.w, f.h, WHITE, (150, 110, 40))
        if face != "north": return
        for x in range(1, 11): f.put(x, 3 + (x % 4 > 1), (RED[1], LEAF[1], NAVY[1])[x // 2 % 3]); f.put(x, 4 + (x % 4 > 1), (RED[1], LEAF[1], NAVY[1])[x // 2 % 3])
        f.rect(3, 8, 9, 15, (150, 92, 48)); f.rect(3, 8, 9, 10, WHITE); f.rect(9, 10, 11, 14, (120, 72, 36)); f.rect(2, 18, 10, 19, INK); f.rect(2, 21, 8, 22, INK)
    c = [([3, 0, 21], [7, 44, 26], W()), ([41, 0, 21], [45, 44, 26], W()), ([2, 43, 19], [46, 46, 28], W(False)), ([1, 46, 18], [47, 47.5, 29], plain(COPPER, COPPER_HI, COPPER_DARK)), ([7, 10, 22.5], [41, 43, 24.5], oak), ([6, 8, 21], [42, 10, 26], W(False))]
    for i, p in enumerate((bank, man, feast)): x = 6 + i * 12.2; c += [([x, 13, 21.6], [x + 12 - .6, 37, 22.4], p), ([x + 5, 36, 21], [x + 6.2, 37.2, 21.6], I)]
    return c
def pigeon(x, y, z, letter=False):
    w = plain([(214, 216, 222), (202, 205, 212)]); c = [([x, y, z], [x + 3, y + 2.6, z + 5], w), ([x + .4, y + 2, z - 1.6], [x + 2.6, y + 4.4, z + .8], plain([(150, 160, 176)])), ([x + 1.1, y + 2.6, z - 2.4], [x + 1.9, y + 3.2, z - 1.6], plain([(230, 150, 60)])), ([x - .3, y + .8, z + 1], [x, y + 2.4, z + 6], plain([(120, 126, 140)])), ([x + 3, y + .8, z + 1], [x + 3.3, y + 2.4, z + 6], plain([(120, 126, 140)]))]
    if letter: c.append(([x + .4, y - 1.6, z + .4], [x + 2.6, y - .2, z + 2], plain([RED[1]], WHITE, WHITE)))
    return c
def dovecote():
    c = [([21, 0, 21], [27, 20, 27], W()), ([16, 16, 16], [32, 18, 32], W(False)), ([12, 18, 12], [36, 21, 36], W(False)), ([15, 21, 15], [33, 36, 33], plain(CREAM, WHITE, (178, 164, 134)))]
    for i, (a, h) in enumerate(((11, 36), (13, 38), (15, 40), (17, 42), (19, 44), (21, 46))): c.append(([a, h, a], [48 - a, h + 2, 48 - a], plain([(150, 62, 48), (138, 54, 42)])))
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


# ---------------------------------------------------------------- fondy
def hourglass():
    c = [([8, 0, 8], [40, 3, 40], plain(MARBLE, WHITE, (160, 156, 148))), ([10, 3, 10], [38, 6, 38], W(False)), ([10, 42, 10], [38, 45, 38], W(False)), ([14, 45, 14], [34, 47, 34], B)]
    for x in (12, 34):
        for z in (12, 34): c += [([x, 6, z], [x + 2, 42, z + 2], W()), ([x - .6, 23, z - .6], [x + 2.6, 25.4, z + 2.6], B)]
    sand = plain([(250, 226, 160), (255, 236, 180), (240, 212, 140)]); edge = plain([(190, 224, 232, 90), (206, 234, 240, 90)])
    prof = [(6, 10), (9, 10), (12, 9.6), (15, 8), (18, 5.4), (21, 2.6), (24, 1.6), (25.5, 2.6), (28, 5.4), (31, 8), (34, 9.6), (37, 10), (40, 10)]
    for i in range(len(prof) - 1):
        y0, y1, r = prof[i][0], prof[i + 1][0], prof[i][1]
        c.append(([24 - r, y0, 24 - r], [24 + r, y1, 24 + r], edge))
    for y, r in ((6.2, 9), (8, 8), (10, 6.5), (12, 5), (14, 3)): c.append(([24 - r, y, 24 - r], [24 + r, y + 2, 24 + r], sand))
    c.append(([23.5, 14, 23.5], [24.5, 26, 24.5], sand))
    for y, r in ((25.5, 2), (28, 4.8), (31, 7.4)): c.append(([24 - r, y, 24 - r], [24 + r, y + (2.6 if y < 30 else 1.6), 24 + r], sand))
    return c
def scales():
    c = [([12, 0, 16], [36, 3, 32], plain(MARBLE, WHITE, (160, 156, 148))), ([17, 3, 19], [31, 6, 29], B), ([22.5, 6, 22.5], [25.5, 40, 25.5], B), ([21, 38, 21], [27, 43, 27], GOLD), ([23, 43, 23], [25, 47, 25], GOLD)]
    for i in range(18):  # rameno naklonené vpravo dole
        x = 5 + i * 2.1; c.append(([x, 42.4 - i * .42, 23], [x + 2.2, 44 - i * .42, 25], B))
    def pan(cx, y, top):
        out = [([cx - 7, y, 17], [cx + 7, y + 1.2, 31], B), ([cx - 7.6, y + 1.2, 16.4], [cx + 7.6, y + 2, 17.4], GOLD), ([cx - 7.6, y + 1.2, 30.6], [cx + 7.6, y + 2, 31.6], GOLD), ([cx - 7.6, y + 1.2, 17], [cx - 6.6, y + 2, 31], GOLD), ([cx + 6.6, y + 1.2, 17], [cx + 7.6, y + 2, 31], GOLD)]
        n = max(3, int((top - y) / 2))
        for k in range(n):
            t = k / n; yy = y + (top - y) * t; s = 7 * (1 - t)
            for sx in (-1, 1):
                for sz in (-1, 1): out.append(([cx + sx * s - .3, yy, 24 + sz * s - .3], [cx + sx * s + .3, yy + (top - y) / n, 24 + sz * s + .3], I))
        return out
    c += pan(7.7, 24, 42) + pan(40.3, 13, 35)
    iron = plain([(214, 214, 218), (200, 200, 206)], (240, 240, 244), (140, 140, 148))
    for x, y, z in ((3, 25.4, 19), (8.4, 25.4, 19), (5.6, 28, 21)): c.append(([x, y, z], [x + 4.4, y + 2.6, z + 8], iron))
    c += coins(37, 14.4, 21, 7) + coins(41, 14.4, 21, 10) + coins(44, 14.4, 26, 6) + coins(39, 14.4, 27, 9)
    for cx, y, col in ((7.7, 20.5, TEAL), (40.3, 9.5, COPPER)): c.append(([cx - 4, y, 16.6], [cx + 4, y + 4, 17.2], plain(col, BRASS_HI, BRASS[0])))
    return c
def toll():
    rw = striped([(186, 44, 40), (176, 40, 36)], [WHITE, (236, 230, 216)], 5)
    return [([36, 0, 18], [46, 4, 30], lambda face, f: stone(f)), ([37, 4, 19], [45, 26, 29], W()), ([36, 26, 18], [46, 28, 30], B), ([38, 14, 18], [44, 21, 19], art(["yyyy", "y..y", "yyyy"], {"y": GOLD_COIN[1]}, plain([IRON_DARK], IRON_HI, IRON_DARK))), ([39, 18, 17.6], [43, 18.8, 18], plain([BLACK[0]])),
            ([38, 28, 21], [44, 34, 27], plain([(255, 214, 120), (255, 232, 160)], IRON_DARK, IRON_DARK)), ([37, 34, 20], [45, 36, 28], I), ([1, 18, 22.5], [37, 21, 25.5], rw), ([1, 0, 22], [4, 18, 26], W()),
            ([12, 21, 22], [28, 34, 23.4], plain([NAVY[0], NAVY[1]], BRASS_HI, BRASS[0]))]


# ---------------------------------------------------------------- obchod medzi hráčmi, meny
def deal():
    c = [([6, 0, 14], [10, 13, 18], W()), ([38, 0, 14], [42, 13, 18], W()), ([6, 0, 34], [10, 13, 38], W()), ([38, 0, 34], [42, 13, 38], W()), ([3, 13, 11], [45, 16, 41], W(False)), ([5, 16, 13], [43, 16.5, 39], plain(GREEN, GREEN_HI, GREEN_DARK)), ([23.4, 16.5, 13], [24.6, 17.2, 39], B)]
    def deed(face, f):
        f.noise(PAPER); f.bevel(0, 0, f.w, f.h, WHITE, PARCH_DARK)
        if face == "up":
            f.rect(3, 2, f.w - 3, 4, INK)
            for y in range(6, f.h - 6, 2): f.rect(2, y, f.w - 2 - y % 4, y + 1, (140, 124, 98))
    c += [([16, 17, 15], [32, 17.6, 37], deed), ([17.5, 17.6, 32], [21.5, 18.6, 36], plain([RED_WAX], (200, 90, 88), (96, 22, 26))), ([26.5, 17.6, 32], [30.5, 18.6, 36], plain([NAVY[1]], NAVY_HI, NAVY[2]))]
    c += coins(8, 16.6, 19, 9) + coins(11.6, 16.6, 22, 6) + coins(8, 16.6, 25, 11) + coins(12, 16.6, 18, 4)
    c += [([34, 16.6, 16], [41, 21, 25], crate), ([35, 16.6, 27], [38, 24, 28.4], plain(LEAF)), ([35, 17, 29], [42, 19.4, 33], plain([(214, 214, 218)], WHITE, (140, 140, 148)))]
    for x in (13.4, 33.4): c += [([x, 16.6, 34], [x + 2.4, 19, 36.4], plain(BLACK, (80, 76, 82))), ([x + .8, 19, 34.8], [x + 1.6, 26, 35.6], plain([WHITE]))]
    return c
def fx():
    def note(col, hi):
        def p(face, f):
            f.noise([col, tuple(v + 6 for v in col)]); f.bevel(0, 0, f.w, f.h, hi, tuple(max(0, v - 34) for v in col))
            if face == "up" and f.w > 5 and f.h > 4: f.rect(f.w // 2 - 1, f.h // 2 - 1, f.w // 2 + 1, f.h // 2 + 1, hi)
        return p
    c = [([2, 0, 16], [46, 3, 36], W(False)), ([3, 3, 17], [45, 17, 35], W()), ([1, 17, 13], [47, 20, 37], W(False)), ([1, 17, 12.4], [47, 18.2, 13], B)]
    for i in range(3): x = 6 + i * 13; c.append(([x, 5, 16.4], [x + 10, 15, 17], lambda face, f: raised_panel(f, 0, 0, f.w, f.h)))
    for x in (2, 15.6, 30.4, 44): c.append(([x, 20, 24], [x + 2, 44, 26], B))
    c += [([1, 43, 23], [47, 47, 27], W(False)), ([1, 46.4, 22.6], [47, 47.6, 27.4], B)]
    for x in list(range(5, 15, 3)) + list(range(33, 44, 3)): c.append(([x, 20, 24.6], [x + .8, 43, 25.4], B))
    c += [([2, 31, 24.4], [17, 32, 25.6], B), ([31, 31, 24.4], [46, 32, 25.6], B)]
    sets = ((5, (112, 150, 104), (196, 220, 180)), (14, (70, 140, 150), (180, 224, 228)), (34, (150, 110, 74), (232, 200, 150)))
    for x, col, hi in sets:
        for k in range(5): c.append(([x + (k % 2) * .5, 20 + k * .7, 14.5], [x + 7.6 + (k % 2) * .5, 20.6 + k * .7, 19], note(col, hi)))
    c += [([22, 20, 15], [27, 21.5, 20], B), ([24, 21.5, 17], [25, 28, 18], B), ([19.5, 27, 17], [29.5, 28, 18], B), ([18.5, 23, 15.6], [22, 23.8, 19.4], GOLD), ([27, 23.6, 15.6], [30.5, 24.4, 19.4], GOLD), ([20, 23.8, 17], [20.5, 27, 17.5], I), ([28.6, 24.4, 17], [29.1, 27, 17.5], I)]
    return c
def board(): return [([3, 0, 23], [6, 46, 26], W()), ([42, 0, 23], [45, 46, 26], W()), ([2, 44, 22], [46, 48, 27], W(False)), ([6, 12, 24], [42, 44, 25], plain(SLATE)), ([5, 10, 22], [43, 12, 26], W(False)), ([12, 12, 22.6], [16, 12.8, 23.6], plain([WHITE]))]


# ---------------------------------------------------------------- vplyv
def chess():
    def top(face, f):
        wood(f, False)
        if face != "up": return
        f.rect(4, 4, f.w - 4, f.h - 4, BRASS[2])
        n = (f.w - 10) // 8
        for i in range(8):
            for k in range(8): f.rect(5 + i * n, 5 + k * n, 5 + i * n + n, 5 + k * n + n, CREAM[(i + k) % 3] if (i + k) % 2 else (86, 56, 38))
    c = [([10, 0, 10], [38, 3, 38], W(False)), ([18, 3, 18], [30, 13, 30], W()), ([14, 13, 14], [34, 15, 34], B), ([3, 15, 3], [45, 18, 45], top)]
    LT, DK = plain([(232, 196, 104), (222, 182, 88)], BRASS_HI, BRASS_DARK), plain(BLACK, (92, 84, 92), (14, 12, 14))
    def sq(i, k): return 8 + i * 4.4 + 2, 8 + k * 4.4 + 2
    def bank(i, k, m):
        x, z = sq(i, k); o = [([x - 2.6, 18, z - 2], [x + 2.6, 19, z + 2], m), ([x - 2.6, 23, z - 2], [x + 2.6, 24, z + 2], m), ([x - 1.8, 24, z - 1.6], [x + 1.8, 25, z + 1.6], m), ([x - .8, 25, z - 1.2], [x + .8, 26, z + 1.2], m)]
        return o + [([x + d - .5, 19, z + e], [x + d + .5, 23, z + e + 1], m) for d in (-2, 0, 2) for e in (-1.6, .6)]
    def house(i, k, m): x, z = sq(i, k); return [([x - 1.7, 18, z - 1.7], [x + 1.7, 21.4, z + 1.7], m), ([x - 2.2, 21.4, z - 1.9], [x + 2.2, 22.2, z + 1.9], m), ([x - 1.4, 22.2, z - 1.9], [x + 1.4, 23, z + 1.9], m), ([x - .6, 23, z - 1.9], [x + .6, 23.8, z + 1.9], m)]
    def man(i, k, m, king=False):
        x, z = sq(i, k); h = 3 if king else 0
        o = [([x - 1.8, 18, z - 1.8], [x + 1.8, 19.2, z + 1.8], m), ([x - 1.1, 19.2, z - 1.1], [x + 1.1, 23 + h, z + 1.1], m), ([x - 1.5, 23 + h, z - 1.5], [x + 1.5, 25.6 + h, z + 1.5], m)]
        return o + ([([x + a - .4, 28.6, z + b_ - .4], [x + a + .4, 30.4, z + b_ + .4], plain([RED_HI] if a == b_ else GOLD_COIN)) for a in (-1.1, 0, 1.1) for b_ in (-1.1, 1.1)] if king else [([x - 1.9, 25.6, z - 1.9], [x + 1.9, 26.2, z + 1.9], m), ([x - 1, 26.2, z - 1], [x + 1, 27.8, z + 1], m)])
    def paper(i, k, m): x, z = sq(i, k); return [([x - 1.8, 18, z - 1], [x + 1.8, 23.4, z + .4], news()), ([x - 2, 18, z - 1.4], [x + 2, 18.8, z + .8], m)]
    c += man(4, 1, LT, True) + bank(2, 1, LT) + bank(6, 0, LT) + house(1, 3, LT) + house(5, 3, LT) + paper(3, 3, LT) + house(7, 2, LT)
    c += bank(1, 6, DK) + bank(5, 5, DK) + man(3, 7, DK) + man(6, 7, DK) + house(2, 5, DK) + house(7, 5, DK)
    return c


# ---------------------------------------------------------------- predajňa, pozemky, exekúcia, udalosti
def counter():
    c = [([1, 0, 14], [47, 3, 34], W(False)), ([2, 3, 15], [46, 15, 33], W()), ([0, 15, 12], [48, 18, 36], W(False)), ([0, 15, 11.4], [48, 16.2, 12], B)]
    for i in range(4): x = 3 + i * 11; c.append(([x, 5, 14.4], [x + 9, 13.6, 15], lambda face, f: raised_panel(f, 0, 0, f.w, f.h)))
    loaf = plain([(198, 138, 66), (210, 150, 76), (184, 124, 56)], (232, 184, 108), (140, 90, 40))
    c += [([2, 18, 14], [17, 19, 28], W(False)), ([2, 19, 14], [3, 21, 28], W(False)), ([16, 19, 14], [17, 21, 28], W(False)), ([2, 19, 14], [17, 20.4, 15], W(False))]
    for i, (x, y, z) in enumerate(((3.4, 19, 16), (8, 19, 16), (12.2, 19, 16), (3.4, 19, 22), (8, 19, 22), (12.2, 19, 22), (5.6, 21.6, 18), (10, 21.6, 19))): c.append(([x, y, z], [x + 3.6, y + 2.8, z + 5.4], loaf))
    c += [([33, 18, 17], [45, 24, 29], plain(BRASS, BRASS_HI, BRASS_DARK)), ([35, 24, 22], [43, 30, 28], plain(BRASS, BRASS_HI, BRASS_DARK)), ([36, 25.4, 21.6], [42, 28.6, 22], plain([CREAM[1]], INK, INK)), ([34, 18.6, 15], [44, 21, 17], W(False))]
    c += [([35 + i * 2.6, 22, 15.6], [36.6 + i * 2.6, 23.4, 17], plain([WHITE])) for i in range(4)]
    c += [([20, 18, 13], [30, 25, 13.8], plain(SLATE, (150, 110, 60), (110, 76, 40))), ([23, 18, 13.8], [27, 19, 17], W(False)), ([22, 18, 21], [28, 26, 27], plain([(196, 168, 118), (184, 156, 106)], (218, 192, 142), (140, 114, 72)))]
    return c
def parcel():
    c = [([22, 0, 22], [26, 40, 26], W()), ([21, 40, 21], [27, 42, 27], B), ([4, 20, 20], [44, 38, 22], plain([(236, 226, 200), (242, 233, 210)], WALNUT_HI, WALNUT_DARK)), ([3, 38, 19.4], [45, 39.6, 22.6], W(False)), ([3, 18.6, 19.4], [45, 20, 22.6], W(False)), ([19, 0, 19], [29, 2, 29], lambda face, f: stone(f))]
    return c
def seal():
    tape = plain([(236, 226, 200), (228, 216, 186)]); c = []
    for i in range(16):
        c += [([8 + i * 2, 6 + i * 2.2, 23], [12 + i * 2, 9 + i * 2.2, 23.6], tape), ([36 - i * 2, 6 + i * 2.2, 22.6], [40 - i * 2, 9 + i * 2.2, 23.2], tape)]
    for r, z in ((6, 21.6), (4.4, 21)): c += [([24 - r, 24 - r * .6, z], [24 + r, 24 + r * .6, z + 1], plain([RED_WAX, (160, 48, 50)])), ([24 - r * .6, 24 - r, z], [24 + r * .6, 24 + r, z + 1], plain([RED_WAX, (160, 48, 50)]))]
    return c + [([22, 22, 20.5], [26, 26, 21], plain([(104, 24, 28)], (190, 80, 78), (80, 16, 20)))]
def drought():
    """Prázdne debny, suché klasy a tabuľka pred stánkom."""
    c = []
    for x, z in ((3, 20), (18, 24)):
        c += [([x, 0, z], [x + 13, 1.4, z + 13], oak), ([x, 1.4, z], [x + 1.2, 8, z + 13], oak), ([x + 11.8, 1.4, z], [x + 13, 8, z + 13], oak), ([x, 1.4, z], [x + 13, 7, z + 1.2], oak), ([x, 1.4, z + 11.8], [x + 13, 8, z + 13], oak)]
    r = random.Random(2)
    for _ in range(26): x, z = r.uniform(4, 28), r.uniform(12, 36); c.append(([x, 0 if z < 20 else 1.5, z], [x + r.uniform(2, 6), .6 if z < 20 else 2.2, z + .7], plain([(176, 140, 70), (150, 112, 54)])))
    c += [([37, 0, 24], [39, 28, 26], W()), ([31, 16, 22.6], [47, 28, 24], plain([(196, 60, 46), (186, 54, 42)], WALNUT_HI, WALNUT_DARK))]
    return c


ALL = {"press": press, "sheet": sheet, "kiosk": kiosk, "posters": posters, "dovecote": dovecote, "coach": coach, "hourglass": hourglass, "scales": scales, "toll": toll, "deal": deal, "fx": fx, "board": board, "chess": chess, "counter": counter, "parcel": parcel, "seal": seal, "drought": drought}
for n, f in ALL.items(): emit(n, f(), 512)

# ---------------------------------------------------------------- predmety 16×16
PAL.update({"t": (70, 140, 150), "T": (170, 220, 224), "u": (150, 108, 72), "U": (226, 194, 146), "v": (94, 46, 104), "V": (150, 96, 160), "s": (206, 210, 218), "S": (140, 148, 164)})
icon("i_news", ["................", "..oooooooooooo..", ".oppppppppppppo.", ".opkkkkkkkkkkpo.", ".opkpkpkpkpkkpo.", ".oprrrrrrrrrrpo.", ".oppppppppppppo.", ".opnnnnnpiiiipo.", ".opnNNnnppppppo.", ".opnNnnnpiiippo.", ".opnnnnnppppppo.", ".oppppppppiiipo.", ".opiiiiipppppo..", ".oqqqqqqqqqqo...", "..oooooooooo....", "................"], PAL)
icon("i_magazine", ["................", "...ooooooooooo..", "..ovvvvvvvvvvo..", "..ovggggggggvo..", "..ovvvvvvvvvvo..", "..ovvggvvggvvo..", "..ovvgggggGvvo..", "..ovvgGggGgvvo..", "..ovvvgggGvvvo..", "..ovVvvvvvvVvo..", "..ovVVvvvvVVvo..", "..ovggggggggvo..", "..ovvvvvvvvvvo..", "..oqqqqqqqqqqo..", "...ooooooooooo..", "................"], PAL)
icon("i_pigeon", ["................", "................", "...oooo.........", "..ossSso........", ".gosksso........", "..osssso....oo..", "...ossssooooSo..", "...osssSSSSSo...", "...ossSSSSSo....", "....ossssso.....", ".....ooooo......", "......g.g.......", "....oRRrpo......", "....opppqo......", "....oooooo......", "................"], PAL)
icon("i_deed", ["................", "..oooooooooooo..", ".oppppppppppppo.", ".oppkkkkkkkkppo.", ".oppppppppppppo.", ".opiiiiiiiiiipo.", ".oppppppppppppo.", ".opiiiiiiiiippo.", ".oppppppppppppo.", ".oprrpppppnnppo.", ".orRrrpppnNnnpo.", ".orrrrpppnnnnpo.", ".oprrpppppnnppo.", ".oqqqqqqqqqqqqo.", "..oooooooooooo..", "................"], PAL)
icon("i_bond", ["................", ".oooooooooooooo.", ".oggggggggggggo.", ".ogppppppppppgo.", ".ogpkkkkkkkkpgo.", ".ogppppppppppgo.", ".ogpiiippggppgo.", ".ogpppppgGGgpgo.", ".ogpiiippggppgo.", ".ogppppppppppgo.", ".oggggggggggggo.", ".oppoppoppoppoo.", ".oppoppoppoppoo.", ".oooooooooooooo.", "................", "................"], PAL)
icon("i_perla", ["................", "................", "................", ".oooooooooooooo.", ".otttttttttttto.", ".otTTttttttTTto.", ".otTttwwwwttTto.", ".otttwwTTwwttto.", ".otttwTwwTwttto.", ".otttwwTTwwttto.", ".otTttwwwwttTto.", ".otTTttttttTTto.", ".otttttttttttto.", ".oooooooooooooo.", "................", "................"], PAL)
icon("i_gros", ["................", "................", "................", ".oooooooooooooo.", ".ouuuuuuuuuuuuo.", ".ouUUuuuuuuUUuo.", ".ouUuuuwuuuuUuo.", ".ouuuuwwwuwuuuo.", ".ouuuwwUwwwwuuo.", ".ouuwwUUUwUwwuo.", ".ouUuuuuuuuuUuo.", ".ouUUuuuuuuUUuo.", ".ouuuuuuuuuuuuo.", ".oooooooooooooo.", "................", "................"], PAL)
icon("i_signet", ["................", ".....oooooo.....", "....orrRRrro....", "....orgggGro....", "....orrgGrro....", "....orrrrrro....", "....oggggggo....", "...ogGoooogGo...", "..ogGo....ogGo..", "..ogo......oGo..", "..ogo......oGo..", "..oggo....oGGo..", "...oggooooGGo...", "....oggggGGo....", ".....oooooo.....", "................"], PAL)

# ---------------------------------------------------------------- scény
def realms(x, y, z, s): L.append(f"setblock {x} {Y + y} {z} realms_economy:{s}")
def stall(x, z, color):
    for h, y in (("lower", 0), ("upper", 1)): realms(x, y, z, f"market_stall[facing=south,half={h},color={color}]")
def person(x, z, yaw, prof, level=3, name=None, kind="plains"):
    mob("villager", x, z, yaw, f',VillagerData:{{profession:"minecraft:{prof}",level:{level},type:"minecraft:{kind}"}}' + (f',CustomName:{json.dumps(name, ensure_ascii=False)},CustomNameVisible:1b' if name else ""))
def item(i, x, y, z, s=.6, yaw=0): L.append(f'summon item_display {x} {Y + y} {z} {{Rotation:[{yaw}f,0f],item:{{id:"minecraft:{i}",count:1}},item_display:"fixed",transformation:{{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[{s}f,{s}f,{s}f]}},brightness:{{sky:15,block:12}}}}')
def caption(t, at, m, yaw=0, s=1.0, size=.8, color="#f3d36b"):
    """Nápis na modeli: at = stred modelu vo svete, m = bod na modeli v pixeloch (0–48), prednou stranou k pozorovateľovi."""
    at = [v + .5 if i != 1 and isinstance(v, int) else v for i, v in enumerate(at)]  # summon celé číslo posunie do stredu bloku
    u, f, a = (24 - m[0]) * s / 16, (24 - m[2]) * s / 16 + .03, math.radians(yaw); n = t.count("\n") + 1
    text(t, round(at[0] + u * math.cos(a) - f * math.sin(a), 3), round(at[1] + (m[1] - 24) * s / 16 - .125 * size * n, 3), round(at[2] + u * math.sin(a) + f * math.cos(a), 3), size, color, yaw)
DARK, LIGHT = "#1a1008", "#e8ece4"
SP = 40  # rozostup scén

# 1 tlačiareň
x = 0; room(x, -6, 10, "bricks", "spruce_planks", rug=None); show("press", x + 5, 1.95, -2.6, 0, 1.3)
for i, sx in enumerate((x + 1.8, x + 3.2, x + 6.9, x + 8.3)): show("sheet", sx, 3.05, -4.3, 0, .55)
fill(x + 1, 3, -5, x + 9, 3, -5, "dark_oak_trapdoor[half=top,facing=south]"); fill(x + 1, 0, -5, x + 1, 1, -5, "bookshelf"); fill(x + 8, 0, -5, x + 9, 0, -5, "barrel[facing=up]"); b(x + 9, 1, -5, "barrel[facing=up]"); b(x + 8, 1, -5, "lantern"); b(x + 1, 0, -3, "white_wool"); b(x + 1, 0, -4, "white_wool"); b(x + 1, 1, -4, "white_wool")
person(x + 7.6, -1.5, 60, "librarian", 4); person(x + 2.3, -1.9, -70, "cartographer")
view("press", "Tlačiarenský lis", x + 5.4, 1.3, 1.6, 179, 7)
# 2 stánok a plagáty
x += SP; cottage(x - 6, -6); cottage(x + 7, -7); tree_(x - 9, 1); tree_(x + 16, 1, 6); fill(x - 10, -1, 0, x + 18, -1, 6, "gravel"); show("kiosk", x + 1.5, 1.95, 0, 0, 1.3); caption("KURIÉR", (x + 1.5, 1.95, 0), (24, 45, 10), 0, 1.3, 1.5)
show("posters", x + 6.4, 1.65, .3, 0, 1.1); person(x + 1.4, -.1, 0, "librarian"); person(x + 3.9, 2.4, 140, "farmer"); person(x + 8.3, 2.6, 150, "mason", 2); person(x - 1.3, 2.2, 215, "weaponsmith", 2); b(x - 2, 0, 0, "barrel[facing=up]"); b(x - 2, 1, 0, "lantern")
view("kiosk", "Stánok s novinami a plagátová plocha", x + 3.7, 2.1, 6.7, 180, 1)
# 3 holubník
x += SP; cottage(x - 9, -3); tree_(x + 6, -6, 6); tree_(x + 9, -2); show("dovecote", x + 2.2, 2.4, 1, 14, 1.6); fill(x - 2, -1, 3, x + 8, -1, 5, "dirt_path"); b(x + 5, 0, 1, "hay_block"); b(x + 4, 0, -1, "azalea"); b(x, 0, 0, "flowering_azalea"); person(x + 7.3, 1.8, 100, "nitwit", 1)
view("dovecote", "Holubník", x + 2.4, 2.3, 7.6, 178, 0)
# 4 magnát
x += SP; cottage(x - 8, -4); cottage(x + 4, -5); tree_(x - 11, 3); tree_(x + 16, 2, 6); fill(x - 12, -1, 1, x + 18, -1, 7, "gravel"); show("coach", x + 2, 2.1, 2.6, 0, 1.4)
for hz in (1.9, 3.4): mob("horse", x - 2.4, hz, 90, ',Variant:0,Tame:1b,equipment:{saddle:{id:"minecraft:saddle",count:1}}')
fill(x + 1, 0, 5, x + 6, 0, 6, "red_carpet"); person(x + 3.6, 5.4, 15, "cartographer", 5, "Barón Kráľ", "swamp"); person(x + 6.2, 4.6, 30, "weaponsmith", 2); person(x + .1, 5.2, -15, "weaponsmith", 2)
view("magnate", "Magnát prichádza v koči s ponukou", x + 2.2, 1.9, 9.9, 180, 1)
# 5 neúroda
x += SP; cottage(x - 5, -8); fill(x - 8, -1, -2, x + 12, -1, 8, "coarse_dirt"); tree_(x + 12, -4); [stall(x + i * 2, 0, c) for i, c in enumerate(("yellow", "orange", "red"))]
show("drought", x + 2.8, 1.35, 2.3, 0, .9); caption("NEÚRODA", (x + 2.8, 1.35, 2.3), (39, 22, 22.6), 0, .9, .75, "#fff2d8"); [b(x + a, 0, c, "dead_bush") for a, c in ((-3, 1), (-2, 4), (7, 3), (8, 0), (-5, 3))]; person(x + 5.6, 2.2, 140, "farmer"); person(x - .6, 2, 220, "farmer", 1)
view("drought", "Neúroda na trhovisku", x + 2.6, 1.9, 5.7, 180, 6)
# 6 sviatok
x += SP; cottage(x - 5, -8); cottage(x + 6, -9); tree_(x + 14, -2); fill(x - 8, -1, -2, x + 14, -1, 8, "gravel"); [stall(x + i * 2, 0, c) for i, c in enumerate(("blue", "yellow", "red", "green"))]
for i, c in enumerate(("red", "yellow", "blue", "white", "lime", "red", "yellow")):
    b(x - 3 + i * 2, 0, -2, "oak_fence"); b(x - 3 + i * 2, 1, -2, "oak_fence"); b(x - 3 + i * 2, 2, -2, "oak_fence"); b(x - 3 + i * 2, 3, -2, f"{c}_banner[rotation=0]")
b(x - 2, 0, 1, "jack_o_lantern[facing=south]"); b(x + 8, 0, 1, "jack_o_lantern[facing=south]"); b(x + 8, 0, 2, "cake"); b(x - 3, 0, 2, "hay_block"); [person(x + a, c, yy, pr) for a, c, yy, pr in ((1, 1.6, 170, "farmer"), (3, 2, 200, "fletcher"), (5, 1.5, 190, "shepherd"), (7, 2, 160, "butcher"), (-1.1, 2.4, 220, "mason"))]
view("fest", "Mestský sviatok na trhovisku", x + 3.2, 2.3, 7.4, 180, 3)
# 7 private equity
x += SP; cottage(x - 4, -2)
for px, py, pz, s in ((-4, 1, -2, "cobblestone"), (-3, 1, -2, "mossy_cobblestone"), (-4, 0, -2, "mossy_cobblestone"), (-3, 4, -1, "air"), (-4, 4, -1, "air"), (-2, 5, -2, "air"), (-3, 5, -2, "air"), (-3, 2, -2, "oak_trapdoor[open=true,facing=south]"), (-2, 2, -2, "spruce_planks"), (-3, 3, -2, "spruce_planks"), (-3, 0, -1, "dead_bush"), (-2, 0, -1, "cobblestone_slab"), (-1, 3, -1, "air")): b(x + px, py, pz, s)
fill(x + 5, 0, -1, x + 5, 4, -1, "scaffolding[distance=0]"); b(x + 5, 0, 1, "bricks"); b(x + 6, 0, 1, "spruce_planks"); b(x + 5, 1, 1, "lantern")
show("hourglass", x - 5.2, 1.8, 1.8, 0, 1.2); person(x + 3.4, 1.4, 170, "mason", 3); person(x - .1, 3.2, 215, "librarian", 5, "Správca fondu"); tree_(x + 9, 0); tree_(x - 9, -3, 6)
view("pe", "Firma vo fonde private equity a presýpacie hodiny", x - .7, 2.3, 7.2, 180, 1)
# 8 hedge
x += SP; room(x, -6, 10, "stripped_dark_oak_wood", "polished_andesite", rug=None); fill(x + 3, 0, -4, x + 7, 0, 1, "blue_carpet"); show("scales", x + 5, 2.4, -2.8, 0, 1.55); fill(x + 1, 0, -5, x + 1, 2, -5, "bookshelf"); fill(x + 9, 0, -5, x + 9, 2, -5, "bookshelf")
caption("17 €", (x + 5, 2.4, -2.8), (40.3, 11.5, 16.6), 0, 1.55, 1.1); caption("8 €", (x + 5, 2.4, -2.8), (7.7, 22.5, 16.6), 0, 1.55, 1.1); person(x + 8.3, -2, 50, "cartographer", 4)
view("hedge", "Arbitrážne váhy", x + 5.5, 1.3, 1.9, 180, 3)
# 9 most
x += SP
fill(x - 14, -1, -10, x + 18, -1, 10, "grass_block"); fill(x - 4, -3, -14, x + 8, -1, 14, "water"); fill(x - 5, -1, -14, x - 5, -1, 14, "stone_bricks"); fill(x + 9, -1, -14, x + 9, -1, 14, "stone_bricks")
for i, px in enumerate(range(x - 7, x + 12)):
    h = [0, 0, 1, 1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 1, 1, 0, 0][i]; fill(px, h, -3, px, h, 1, "polished_andesite" if i % 6 else "stone_bricks"); fill(px, h - 1, -3, px, h - 1, 1, "stone_bricks") if h else None
    fill(px, h + 1, 1, px, h + 1, 1, "stone_brick_wall"); fill(px, h + 1, -3, px, h + 1, -3, "stone_brick_wall")
for px in (x - 2, x + 2, x + 6): fill(px, -3, -3, px, 0, 1, "stone_bricks"); b(px, 4, 1, "lantern"); b(px, 4, -3, "lantern")
fill(x - 1, 0, 1, x + 1, 0, 1, "air"); fill(x + 3, 0, 1, x + 5, 0, 1, "air")
for px in (x - 1, x + 3): b(px, 0, 1, "stone_brick_stairs[facing=west,half=top]"); b(px + 2, 0, 1, "stone_brick_stairs[facing=east,half=top]"); b(px + 1, 1, 1, "stone_brick_slab[type=top]")
fill(x - 14, -1, -2, x - 8, -1, 0, "dirt_path"); fill(x + 12, -1, -2, x + 18, -1, 0, "dirt_path"); show("toll", x - 9.4, 1.5, 1.4, -35, 1.0); caption("MÝTO", (x - 9.4, 1.5, 1.4), (20, 27.5, 22), -35, 1.0, .9); person(x - 11.6, 2.4, 210, "toolsmith"); mob("horse", x + 2.5, -1, 90, ",Variant:3,Tame:1b"); L[-1] = L[-1].replace(f" {Y} ", f" {Y + 3} "); tree_(x + 14, -6); tree_(x - 11, -6, 6)
view("bridge", "Most postavený z peňazí infraštruktúrneho fondu", x - 4.2, 3.4, 9.2, 184, 10)
# 10 súkromné trhovisko
x += SP; fill(x - 7, -1, -6, x + 13, -1, 8, "stone_bricks"); fill(x - 7, -1, -6, x + 13, -1, -6, "polished_andesite")
for px in (x - 2, x + 8): fill(px, 0, 1, px + 0, 4, 1, "stripped_spruce_log"); b(px, 0, 1, "stone_bricks"); b(px, 3, 2, "wall_torch[facing=south]")
fill(x - 3, 5, 1, x + 9, 5, 1, "dark_oak_planks"); fill(x - 3, 6, 1, x + 9, 6, 1, "dark_oak_slab"); fill(x - 1, 4, 1, x + 7, 4, 1, "dark_oak_slab[type=top]"); text("TRŽNICA POD LIPOU", x + 3.5, 5.2, 2.03, 2.8, "#f3d36b")
[stall(x - 1 + i * 2, -2, c) for i, c in enumerate(("green", "yellow", "blue", "red", "green"))]; [stall(x - 5 + i * 14 + (i > 0), 0, "green") for i in range(2)]
fill(x - 5, 0, -5, x - 4, 1, -5, "barrel"); fill(x + 10, 0, -5, x + 11, 2, -5, "barrel"); [person(x + a, c, yy, pr) for a, c, yy, pr in ((.6, .2, 190, "farmer"), (3.2, .5, 170, "fisherman"), (5.6, .1, 185, "leatherworker"), (1.6, 3.6, 0, "mason"))]
view("mymarket", "Súkromné trhovisko hráča", x + 3.5, 2.6, 9.3, 180, 0)
# 11 zmluvný stôl
x += SP; room(x, -6, 10, "spruce_planks", "dark_oak_planks"); fill(x + 2, 0, -4, x + 8, 0, 0, "green_carpet"); fill(x + 1, 4, -5, x + 9, 4, 3, "air"); fill(x + 1, 5, -1, x + 9, 5, 3, "air"); show("deal", x + 5, 2.0, -2.6, 0, 1.4); fill(x + 1, 0, -5, x + 1, 2, -5, "bookshelf"); fill(x + 9, 0, -5, x + 9, 2, -5, "bookshelf"); b(x + 5, 2, -5, "wall_torch[facing=south]")
for px, yy, nm, sk in ((x + 1.9, -90, "Šimon", "Steve"), (x + 8.1, 90, "Kamarát", "Alex")): L.append(f'summon mannequin {px} {Y} -2.4 {{Rotation:[{yy}f,8f],NoGravity:1b,CustomName:{json.dumps(nm, ensure_ascii=False)},CustomNameVisible:1b,hide_description:1b,profile:{{texture:"minecraft:entity/player/wide/{sk.lower()}"}}}}')
view("deal", "Zmluvný stôl pre dvoch hráčov", x + 5.5, 2.5, 1.2, 180, 27)
# 12 zmenáreň
x += SP; room(x, -6, 10, "stone_bricks", "polished_andesite", "polished_deepslate"); show("fx", x + 4.2, 1.95, -3, 0, 1.3); show("board", x + 8, 1.6, -3.2, 14, 1.1); caption("KURZY\n1 perla = 1,42 €\n1 groš = 0,61 €\n\nperla  +2 %\ngroš  −1 %", (x + 8, 1.6, -3.2), (24, 28, 24), 14, 1.1, .85, LIGHT); fill(x + 3, 0, -5, x + 5, 0, -5, "spruce_slab"); L.append(f'summon villager {x + 4.2} {Y + .5} -4.4 {{NoAI:1b,Silent:1b,Rotation:[0f,0f],VillagerData:{{profession:"minecraft:cartographer",level:4,type:"minecraft:plains"}}}}')
view("fx", "Zmenáreň", x + 6.2, 1.4, 1.8, 180, 5)
# 13 šachový stôl
x += SP; room(x, -6, 10, "stripped_dark_oak_wood", "polished_blackstone_bricks"); fill(x + 2, 0, -5, x + 8, 0, 1, "purple_carpet"); fill(x + 1, 4, -5, x + 9, 4, 3, "air"); fill(x + 1, 5, -1, x + 9, 5, 3, "air"); show("chess", x + 5, 2.1, -2.2, 0, 1.4); fill(x + 1, 0, -5, x + 1, 2, -5, "bookshelf"); fill(x + 9, 0, -5, x + 9, 2, -5, "bookshelf"); b(x + 5, 0, -5, "dark_oak_stairs[facing=north]"); b(x + 3, 0, -5, "gold_block"); b(x + 7, 0, -5, "gold_block"); b(x + 3, 1, -5, "candle[candles=4,lit=true]"); b(x + 7, 1, -5, "candle[candles=4,lit=true]")
view("chess", "Šachový stôl: figúrky sú banky, firmy, noviny a magnáti", x + 5.5, 3, .9, 180, 42)
# 14 predajňa
x += SP; room(x, -6, 10, "white_terracotta", "spruce_planks"); show("counter", x + 5, 2.0, -2.2, 0, 1.35)
for sy in (1, 2): fill(x + 1, sy, -5, x + 9, sy, -5, "spruce_trapdoor[half=bottom,facing=south]")
for i, it in enumerate(("bread", "bread", "cookie", "cake", "pumpkin_pie", "bread", "honey_bottle", "wheat", "bread")): item(it, x + 1.5 + i, 1.5, -4.6, .55); item(("bread", "wheat", "bread", "pumpkin_pie", "bread", "cookie", "bread", "cake", "honey_bottle")[i], x + 1.5 + i, 2.5, -4.6, .55)
fill(x + 4, 0, -4, x + 6, 0, -4, "spruce_slab"); L.append(f'summon villager {x + 5.5} {Y + .5} -3.7 {{NoAI:1b,Silent:1b,Rotation:[0f,0f],VillagerData:{{profession:"minecraft:butcher",level:4,type:"minecraft:plains"}}}}'); person(x + 2.6, -.2, 200, "shepherd"); person(x + 8.6, -.4, 150, "mason"); caption("chlieb\n8 €", (x + 5, 2.0, -2.2), (25, 21.5, 13), 0, 1.35, .8, LIGHT)
view("shop", "Predajňa hráča", x + 5.5, 1.5, 2.6, 180, 7)
# 15 pozemky
x += SP; cottage(x - 13, -6); tree_(x + 13, -7, 6); tree_(x - 3, -10)
for a in (0, 8):
    fill(x + a - 3, 0, -8, x + a + 4, 0, -8, "oak_fence[east=true,west=true]"); fill(x + a - 3, 0, -1, x + a + 4, 0, -1, "oak_fence[east=true,west=true]"); [fill(x + a + e, 0, -8, x + a + e, 0, -1, "oak_fence[north=true,south=true]") for e in (-3, 4)]
fill(x, 0, -1, x + 1, 0, -1, "air"); fill(x - 14, -1, 1, x + 16, -1, 3, "gravel"); fill(x + 6, 0, -6, x + 11, 0, -3, "stone_bricks"); fill(x + 7, 0, -5, x + 10, 0, -4, "air"); fill(x + 6, 1, -6, x + 6, 2, -6, "dark_oak_log"); fill(x + 11, 1, -6, x + 11, 2, -6, "dark_oak_log"); fill(x + 8, 0, -2, x + 9, 0, -2, "bricks"); [fill(x + 6, 0, -2, x + 6, 2, -2, "scaffolding[distance=0]")]
show("parcel", x - 1.2, 1.5, .3, 8, 1.0); caption("NA PREDAJ\n8 × 8 blokov\n24 000 €", (x - 1.2, 1.5, .3), (24, 29, 20), 8, 1.0, 1.15, DARK); person(x + 2.6, 1.8, 40, "cartographer", 3)
view("parcel", "Pozemky na predaj", x + 1.2, 2.5, 6.2, 180, 8)
# 16 exekúcia
x += SP; cottage(x - 4, -2); show("seal", x + .5, 1.35, -.95, 0, .55); person(x + 2.5, .8, 30, "weaponsmith", 4, "Exekútor"); b(x - 2, 0, 1, "barrel[facing=up]"); b(x - 3, 0, 1, "chest[facing=south]"); b(x - 2, 1, 1, "lantern"); b(x - 3, 0, 2, "red_bed[part=foot,facing=east]"); b(x - 2, 0, 2, "red_bed[part=head,facing=east]"); tree_(x + 8, 1); tree_(x - 8, 1, 6)
view("seal", "Zapečatený dom", x + .4, 2.1, 6.2, 180, 3)

out = ROOT / "economy/run-review/concept3.txt"; out.parent.mkdir(exist_ok=True)
out.write_text("\n".join(l for l in L if l), encoding="utf-8"); print(len(L), "príkazov, x do", x)
