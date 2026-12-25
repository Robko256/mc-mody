"""Sudca: ikony mocí, prísah a pravidiel tribunálu 32×32, kreslené po bodoch. python3 judge.py"""
import math, pathlib
from PIL import Image
OUT = pathlib.Path(__file__).resolve().parents[3] / 'elite/src/main/resources/assets/realms_elite/textures/gui/judge'
Z, H, D, DD = (201, 154, 58, 255), (242, 207, 122, 255), (138, 101, 38, 255), (84, 60, 24, 255)
M, MS, MD = (239, 233, 220, 255), (207, 198, 180, 255), (150, 141, 124, 255)
B, B2, B3 = (30, 29, 35, 255), (52, 50, 60, 255), (78, 76, 90, 255)
G, G2 = (255, 181, 46, 255), (255, 240, 196, 255)
E, E2 = (255, 90, 36, 255), (255, 176, 138, 255)
S, SD = (176, 182, 194, 255), (106, 112, 126, 255)
W, WD = (110, 76, 44, 255), (74, 48, 28, 255)
SK, SKD = (224, 178, 138, 255), (182, 134, 98, 255)
class I:
    def __init__(s): s.im = Image.new('RGBA', (32, 32)); s.q = s.im.load()
    def p(s, x, y, c):
        if 0 <= x < 32 and 0 <= y < 32: s.q[x, y] = c
    def b(s, x0, y0, x1, y1, c):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1): s.p(x, y, c)
    def bar(s, x0, y0, x1, y1, l, m, d):
        """Hranol so svetlou hornou a tmavou spodnou hranou."""
        s.b(x0, y0, x1, y1, m); s.b(x0, y0, x1, y0, l); s.b(x0, y1, x1, y1, d)
    def disc(s, cx, cy, r, c, inner=0):
        for x in range(32):
            for y in range(32):
                q = math.hypot(x - cx, y - cy)
                if inner <= q <= r: s.p(x, y, c)
    def seal(s, cx, cy, r, l=H, m=Z, d=D, mark=True):
        s.disc(cx, cy, r + .3, d); s.disc(cx - .4, cy - .4, r - .3, m); s.disc(cx - .4, cy - .4, r - .2, l, r - 1.2); s.disc(cx, cy, r * .62, d, r * .62 - 1)
        if mark: s.disc(cx, cy, r * .28, l)
    def chain(s, pts):
        for i, (x, y) in enumerate(pts):
            if i % 2: s.b(x, y, x + 1, y + 1, D); s.p(x, y, H)
            else: s.b(x - 1, y - 1, x + 2, y + 2, Z); s.b(x, y, x + 1, y + 1, (0, 0, 0, 0)); s.p(x - 1, y - 1, H); s.p(x + 2, y + 2, D)
    def sword(s, x, y, dx, n, l=S, d=SD):
        """Meč z ľavého (dx=1) alebo pravého dolného rohu nahor."""
        for i in range(n):
            s.b(x + dx * i, y - i, x + dx * i + 1, y - i, l); s.p(x + dx * i + (1 if dx > 0 else 0), y - i + 1, d)
        for k in range(-3, 4): s.p(x + dx * (3 + k), y - 3 + k, Z); s.p(x + dx * (3 + k), y - 2 + k, D)
        s.b(x - dx * 2 - (1 if dx < 0 else 0), y + 1, x - dx * 2 + (1 if dx > 0 else 0), y + 3, W); s.b(x - dx * 4, y + 3, x - dx * 3, y + 4, H) if dx < 0 else s.b(x - 4, y + 3, x - 3, y + 4, H)
    def man(s, x, y, c, d, h=20, skin=SK):
        s.b(x + 1, y, x + 5, y + 4, skin); s.b(x + 1, y, x + 5, y + 1, WD); s.b(x + 5, y + 2, x + 5, y + 4, SKD); s.b(x, y + 5, x + 6, y + 12, c); s.b(x + 5, y + 5, x + 6, y + 12, d); s.b(x + 1, y + 13, x + 2, y + h - 1, d); s.b(x + 4, y + 13, x + 5, y + h - 1, d)
    def save(s, n):
        o = s.im.copy(); p = o.load()
        for x in range(32):
            for y in range(32):
                if s.q[x, y][3] == 0 and any(0 <= x + a < 32 and 0 <= y + b < 32 and s.q[x + a, y + b][3] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): p[x, y] = (11, 10, 13, 255)
        OUT.mkdir(parents=True, exist_ok=True); o.save(OUT / f'{n}.png')
def scroll(i, x0=7, y0=5, x1=24, y1=26, lines=True):
    i.b(x0, y0, x1, y1, M); i.b(x1 - 1, y0, x1, y1, MS); i.b(x0, y0, x0, y1, (250, 247, 238, 255))
    for y in (y0 - 2, y1): i.bar(x0 - 2, y, x1 + 2, y + 2, H, Z, D)
    if lines:
        for k, y in enumerate(range(y0 + 4, y1 - 3, 3)): i.b(x0 + 3, y, x1 - 3 - (k * 5 % 4), y, G if k % 2 == 0 else D)
def ring(i, cy=24, rx=14, ry=5):
    for k in range(120):
        a = k / 120 * math.tau; x, y = 15.5 + math.cos(a) * rx, cy + math.sin(a) * ry
        i.p(round(x), round(y), H if k % 10 < 5 else G); i.p(round(x), round(y) + 1, D)
def scales(i, y=6, tilt=0):
    i.b(15, y - 2, 16, 27, Z); i.b(15, y - 2, 15, 27, H); i.bar(10, 27, 21, 29, H, Z, D)
    for k in range(-11, 12): i.b(15 + k, y + round(k * tilt), 16 + k, y + 1 + round(k * tilt), H if abs(k) % 4 else G)
    for s in (-1, 1):
        x, py = 15 + s * 10 + (s > 0), y + 2 + round(s * 11 * tilt)
        for k in range(9): i.p(x - k // 2, py + k, D); i.p(x + k // 2, py + k, D)
        i.bar(x - 5, py + 9, x + 5, py + 10, H, Z, D); i.b(x - 3, py + 11, x + 3, py + 11, D)
# moci
i = I(); scroll(i); i.seal(22, 24, 6); i.save('oath')
i = I(); i.seal(15.5, 15.5, 13, E2, (104, 84, 64, 255), (52, 42, 32, 255), False)
x = 15
for y in range(2, 30):
    x += (1, 0, -1, -1, 0, 1, 1)[y % 7] if y % 2 else 0; i.b(x, y, x + 1, y, E); i.p(x + 2, y, E2)
for a in ((8, 12), (9, 13), (22, 18), (23, 19), (10, 21), (21, 9)): i.p(*a, E)
i.save('mark')
i = I(); i.man(12, 9, B2, B3, 19)
for k in range(200):
    a = math.pi + k / 200 * math.pi; x, y = 15.5 + math.cos(a) * 14, 27 + math.sin(a) * 24; i.b(round(x), round(y), round(x) + (k % 24 < 12), round(y), H if k % 24 < 12 else Z)
i.bar(1, 27, 30, 29, H, Z, D); i.save('ward')
i = I(); ring(i, 25, 14, 4); i.sword(7, 22, 1, 19); i.sword(23, 22, -1, 19); i.save('duel')
i = I(); ring(i, 26, 13, 4); i.man(12, 5, B, B2, 21, M); i.b(13, 7, 17, 7, G)
for k, y in enumerate(range(12, 22, 3)): i.b(13, y, 17 - k % 2, y, G)
i.chain([(5, 24 - n * 3) for n in range(6)]); i.chain([(25, 24 - n * 3) for n in range(6)]); i.save('vow')
i = I(); scales(i, 6, .12); i.save('tribunal')
i = I()
for k in range(7): i.b(15 - k * 2, 3 + k, 16 + k * 2, 3 + k, H if k == 0 else Z if k < 6 else D)
i.b(3, 10, 28, 11, H); i.b(3, 12, 28, 12, D)
for x in (5, 11, 17, 23): i.b(x, 13, x + 3, 24, B2); i.b(x, 13, x, 24, B3); i.b(x + 3, 13, x + 3, 24, B)
i.bar(3, 25, 28, 26, H, Z, D); i.bar(1, 27, 30, 29, H, Z, D); i.disc(15.5, 7, 1.6, G2); i.save('hall')
# druhy prísah
i = I(); i.b(1, 13, 9, 20, B2); i.b(1, 13, 9, 13, B3); i.b(22, 13, 30, 20, (126, 44, 52, 255)); i.b(22, 13, 30, 13, (168, 70, 76, 255)); i.b(9, 13, 10, 20, H); i.b(21, 13, 22, 20, H)
i.b(11, 13, 20, 19, SK); i.b(11, 18, 20, 20, SKD); i.b(13, 11, 17, 13, SK)
for x in (13, 15, 17, 19): i.b(x, 15, x, 18, SKD)
i.seal(15.5, 26, 4); i.b(4, 5, 5, 7, G); i.b(15, 3, 16, 7, G2); i.b(26, 5, 27, 7, G); i.save('peace')
i = I()
for n, (x, y) in enumerate(((3, 23), (3, 19), (3, 15), (13, 23), (13, 19))): i.bar(x, y, x + 9, y + 3, H, Z, D); [i.p(x + k, y + 1, D) for k in (2, 5, 8)]
i.b(16, 4, 28, 15, M); i.b(27, 4, 28, 15, MS); i.b(18, 7, 25, 7, G); i.b(18, 10, 23, 10, D); i.seal(25, 24, 5); i.save('debt')
i = I(); i.b(4, 10, 27, 27, W)
for y in (10, 16, 22): i.b(4, y, 27, y, (150, 108, 64, 255)); i.b(4, y + 5, 27, y + 5, WD)
i.b(4, 10, 6, 27, WD); i.b(25, 10, 27, 27, WD); i.b(14, 8, 17, 28, Z); i.b(14, 8, 14, 28, H); i.seal(15.5, 17, 5)
i.b(8, 5, 12, 9, (214, 160, 84, 255)); i.b(8, 5, 12, 5, (240, 198, 124, 255)); i.b(19, 6, 23, 9, (176, 48, 58, 255)); i.save('delivery')
i = I(); ring(i, 26, 14, 4); i.b(14, 6, 17, 26, W); i.b(14, 6, 14, 26, (150, 108, 64, 255)); i.b(17, 6, 17, 26, WD); i.b(5, 5, 26, 14, M); i.b(5, 13, 26, 14, MS)
for k in range(8): i.b(12 + k, 6 + k, 13 + k, 6 + k, E); i.b(19 - k, 6 + k, 20 - k, 6 + k, E)
i.b(4, 4, 27, 4, Z); i.b(4, 15, 27, 15, D); i.save('border')
i = I(); scroll(i, 6, 7, 21, 25)
for k in range(9): i.b(23, 20 - k, 28, 20 - k, E if k < 6 else (0, 0, 0, 0))
for k in range(4): i.b(22 - 0 + k, 21 + k, 29 - k, 21 + k, E)
i.b(23, 15, 23, 20, E2); i.disc(13, 15, 3.4, Z); i.disc(13, 15, 1.4, H); i.save('tax')
# pravidlá tribunálu
i = I(); i.b(3, 14, 13, 23, SK); i.b(3, 21, 13, 23, SKD); i.b(1, 15, 3, 22, B2)
for y in (15, 17, 19): i.b(10, y, 14, y + 1, SK); i.p(14, y + 1, SKD)
for a, n in ((-.7, 9), (-.25, 11), (.25, 11), (.7, 9)):
    for k in range(5, n + 4): i.b(round(14 + math.cos(a) * k), round(18 + math.sin(a) * k), round(14 + math.cos(a) * k) + 1, round(18 + math.sin(a) * k), E if k < 9 else E2)
i.b(6, 3, 7, 10, G); i.b(4, 5, 5, 6, G); i.b(4, 10, 9, 11, D); i.save('first')
i = I(); i.b(11, 3, 17, 8, SK); i.b(11, 3, 17, 4, WD); i.b(9, 9, 18, 18, B2); i.b(17, 9, 18, 18, B3); i.b(18, 11, 23, 13, SK); i.b(5, 12, 9, 14, SK); i.b(15, 19, 21, 21, B); i.b(20, 21, 22, 27, B); i.b(20, 27, 25, 28, WD); i.b(8, 19, 12, 22, B); i.b(4, 21, 8, 24, B); i.b(3, 24, 5, 28, WD)
for y, w in ((6, 5), (16, 3), (26, 0)): i.b(1, y, 1 + w, y, G)
i.chain([(24, 25), (27, 22), (24, 19)]); i.save('run')
i = I()
for k in range(40):
    a = -1.25 + k / 39 * 2.5; x, y = 8 + math.cos(a) * 14, 15.5 + math.sin(a) * 13; i.b(round(x), round(y), round(x) + 1, round(y), W if k % 9 else H)
i.b(12, 3, 12, 28, MS); i.b(3, 15, 27, 16, W); i.b(3, 15, 27, 15, (150, 108, 64, 255))
for k in range(4): i.b(26 + k, 15 - (3 - k), 26 + k, 16 + (3 - k), S)
i.b(2, 13, 5, 14, E); i.b(2, 17, 5, 18, E); i.save('shoot')
i = I(); i.man(2, 4, B2, B3, 23); i.man(20, 15, (110, 92, 76, 255), (80, 66, 54, 255), 14); i.b(11, 9, 16, 11, SK)
for k in range(9): i.b(16 + k // 2, 3 + k, 18 + k // 2, 3 + k, S)
i.b(11, 8, 13, 12, SK); i.b(21, 4, 25, 5, E); i.b(20, 5, 22, 7, E); i.b(24, 5, 26, 7, E); i.b(21, 8, 25, 9, E); i.b(22, 10, 24, 10, E); i.save('weaker')
i = I()
for x in range(3, 29):
    h = 7.2 * math.sin((x - 3) / 25 * math.pi)
    i.b(x, round(15 - h), x, round(15 + h), M); i.p(x, round(15 - h), Z); i.p(x, round(15 + h), D)
i.disc(15.5, 15, 5, Z); i.disc(15.5, 15, 3, B); i.b(14, 12, 15, 13, G2)
for x, y in ((6, 4), (15, 2), (24, 4)): i.b(x, y, x + 1, y + 3, G)
for k in range(3): i.b(8 + k * 7, 25, 10 + k * 7, 27, B2)
i.save('hide')
i = I(); i.b(10, 14, 21, 26, (176, 48, 58, 255))
for x0 in (6, 16): i.disc(x0 + 5, 12, 5.4, (176, 48, 58, 255))
for k in range(13): i.b(5 + k * 10 // 12, 14 + k, 26 - k * 10 // 12, 14 + k, (176, 48, 58, 255)); i.b(0, 14 + k, 4 + k * 10 // 12, 14 + k, (0, 0, 0, 0)); i.b(27 - k * 10 // 12, 14 + k, 31, 14 + k, (0, 0, 0, 0))
i.b(8, 9, 11, 10, (228, 120, 124, 255)); i.b(8, 11, 9, 13, (228, 120, 124, 255)); i.b(14, 13, 17, 20, M); i.b(12, 15, 19, 18, M); i.b(17, 13, 17, 20, MS); i.b(3, 27, 28, 28, Z); i.b(3, 27, 28, 27, H); i.save('calm')
sheet = Image.new('RGBA', (32 * 6 * 3, 32 * 3 * 3), (22, 21, 26, 255))
for n, name in enumerate('oath mark ward duel vow tribunal peace debt delivery border tax hall first run shoot weaker hide calm'.split()):
    im = Image.open(OUT / f'{name}.png').resize((96, 96), 0); sheet.paste(im, (n % 6 * 96, n // 6 * 96), im)
sheet.save('/tmp/judge_icons.png')
# kresby do sveta: pás kruhu (dvojitá čiara so zubami a znakmi), závoj svetla a mreža ochrany
FX = OUT.parents[1] / 'judge'; FX.mkdir(exist_ok=True)
r = Image.new('RGBA', (64, 16))
for x in range(64):
    for y, c in ((0, H), (1, Z), (13, Z), (14, G), (15, H)): r.putpixel((x, y), c)
    if x % 4 < 2: r.putpixel((x, 2), D); r.putpixel((x, 12), D)
for n, pts in enumerate((((2, 0), (2, 1), (2, 2), (2, 3), (2, 4), (2, 5), (0, 1), (1, 1), (3, 1), (4, 1), (0, 3), (4, 3), (1, 5), (3, 5)), ((0, 0), (1, 0), (2, 0), (3, 0), (4, 0), (0, 5), (1, 5), (2, 5), (3, 5), (4, 5), (1, 2), (2, 2), (3, 3), (2, 3)),
                         ((0, 0), (0, 1), (1, 2), (2, 3), (3, 2), (4, 1), (4, 0), (2, 4), (2, 5)), ((1, 0), (2, 0), (3, 0), (0, 1), (4, 1), (0, 2), (4, 2), (1, 3), (2, 3), (3, 3), (2, 4), (2, 5)))):
    for x, y in pts: r.putpixel((5 + n * 16 + x, 5 + y), G2 if (x + y) % 3 else G)
    r.putpixel((13 + n * 16, 7), Z); r.putpixel((13 + n * 16, 8), D)
r.save(FX / 'ring.png')
v = Image.new('RGBA', (32, 32))
for x in range(32):
    t = .55 + .2 * math.cos(x * math.pi / 4) + .12 * math.cos(x * math.pi / 8)  # hladké pásy, okraje na seba nadväzujú
    for y in range(32):
        a = (y / 31) ** 1.8 * (.35 + .65 * t); v.putpixel((x, y), (255, 200 + int(40 * t), 100 + int(60 * t), int(255 * round(a * 8) / 8)))
v.save(FX / 'veil.png')
w = Image.new('RGBA', (16, 16))
for x in range(16):
    for y in range(16):
        e = x == 0 or y == 0; c = (x in (1, 15) and y in (1, 15)); w.putpixel((x, y), (*H[:3], 235) if e else (*G2[:3], 200) if c else (255, 190, 70, 70 if (x + y) % 5 else 100))
w.save(FX / 'ward.png')
