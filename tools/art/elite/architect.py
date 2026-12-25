"""Architekt mysle: ikony mocí, príkazov, vrstiev a emócií 32×32, vzory kupoly a vlny. python3 architect.py"""
import math, pathlib
from PIL import Image
OUT = pathlib.Path(__file__).resolve().parents[3] / 'elite/src/main/resources/assets/realms_elite/textures/gui/architect'
W, W2, W3 = (243, 238, 227, 255), (216, 208, 192, 255), (179, 169, 148, 255)
K, K2, K3 = (19, 38, 45, 255), (28, 52, 60, 255), (41, 72, 81, 255)
C, C2, C3 = (201, 138, 85, 255), (141, 90, 53, 255), (94, 58, 34, 255)
T, T2, T3 = (53, 220, 214, 255), (216, 255, 251, 255), (22, 140, 142, 255)
A, A2, A3 = (255, 162, 74, 255), (255, 224, 176, 255), (190, 92, 36, 255)
R, R2, R3 = (214, 62, 72, 255), (246, 128, 124, 255), (140, 30, 46, 255)
B, B2, B3 = (74, 118, 206, 255), (140, 180, 246, 255), (40, 66, 132, 255)
P, P2, P3 = (138, 84, 190, 255), (190, 142, 232, 255), (84, 44, 124, 255)
Y, Y2, Y3 = (240, 192, 70, 255), (255, 236, 160, 255), (166, 116, 30, 255)
G, G2, G3 = (120, 130, 140, 255), (184, 194, 202, 255), (70, 78, 88, 255)
NO = (0, 0, 0, 0)
class I:
    def __init__(s): s.im = Image.new('RGBA', (32, 32)); s.q = s.im.load()
    def p(s, x, y, c):
        x, y = round(x), round(y)
        if 0 <= x < 32 and 0 <= y < 32: s.q[x, y] = c
    def b(s, x0, y0, x1, y1, c):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1): s.p(x, y, c)
    def ell(s, cx, cy, rx, ry, m, l=None, d=None, inner=0):
        """Elipsa so svetlom zľava hore a tieňom vpravo dole."""
        for x in range(32):
            for y in range(32):
                q = math.hypot((x - cx) / rx, (y - cy) / ry)
                if inner <= q <= 1.02: s.p(x, y, l if l and (x - cx) / rx + (y - cy) / ry < -.75 else d if d and (x - cx) / rx + (y - cy) / ry > .7 else m)
    def arc(s, cx, cy, r, a0, a1, c, w=1, ry=None):
        for k in range(161):
            a = a0 + (a1 - a0) * k / 160
            for i in range(w): s.p(cx + math.cos(a) * (r - i), cy + math.sin(a) * ((ry or r) - i), c)
    def line(s, x0, y0, x1, y1, c, w=1):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for k in range(int(n) + 1): x, y = x0 + (x1 - x0) * k / n, y0 + (y1 - y0) * k / n; s.b(round(x), round(y), round(x) + w - 1, round(y) + w - 1, c)
    def art(s, rows, pal, x0=0, y0=0, z=2):
        for j, r in enumerate(rows):
            for i, ch in enumerate(r):
                if ch != '.': s.b(x0 + i * z, y0 + j * z, x0 + i * z + z - 1, y0 + j * z + z - 1, pal[ch])
    def save(s, n):
        o = s.im.copy(); p = o.load()
        for x in range(32):
            for y in range(32):
                if s.q[x, y][3] == 0 and any(0 <= x + a < 32 and 0 <= y + b < 32 and s.q[x + a, y + b][3] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): p[x, y] = (7, 14, 18, 255)
        OUT.mkdir(parents=True, exist_ok=True); o.save(OUT / f'{n}.png')
def head(i, x=8, y=9, m=W, l=(252, 250, 244, 255), d=W2, dd=W3, copper=True):
    """Porcelánová hlava z profilu trojštvrtinovo: čelo, nos, brada, krk."""
    i.b(x, y, x + 13, y + 12, m); i.b(x, y, x + 1, y + 12, l); i.b(x + 11, y, x + 13, y + 12, d); i.b(x + 1, y + 13, x + 11, y + 15, m); i.b(x + 9, y + 13, x + 11, y + 15, d); i.b(x + 4, y + 16, x + 9, y + 19, d); i.b(x + 8, y + 16, x + 9, y + 19, dd)
    i.b(x + 6, y + 6, x + 7, y + 10, d); i.b(x + 2, y + 6, x + 5, y + 6, T3 if copper else BR); i.b(x + 8, y + 6, x + 11, y + 6, T3 if copper else BR); i.b(x + 2, y + 7, x + 5, y + 7, T if copper else A); i.b(x + 8, y + 7, x + 11, y + 7, T if copper else A); i.b(x + 4, y + 13, x + 8, y + 13, C2)
BR = (43, 26, 20, 255)
def tower(i, x, y, h, w=4):
    i.b(x, y, x + w - 1, y + h, W); i.b(x + w - 1, y, x + w - 1, y + h, W3); i.b(x, y, x + w - 1, y, C)
    for k in range(3): i.b(x - 1 + k, y - 1 - k, x + w - k, y - 1 - k, C2 if k == 0 else C)
    for k in range(y + 2, y + h, 4): i.b(x + 1, k, x + w - 2, k + 1, T)
# moci
i = I(); head(i, 9, 12); i.b(8, 10, 23, 11, C); i.b(8, 11, 23, 11, C2); tower(i, 14, 4, 5); tower(i, 9, 6, 3, 3); tower(i, 20, 6, 3, 3); i.save('head')
i = I(); head(i, 9, 10, copper=False); i.b(11, 16, 14, 18, A2); i.b(17, 16, 20, 18, A2); i.arc(15.5, 6, 11, 0, math.tau, T, 1, 3.4); i.arc(15.5, 7, 11, .2, math.pi - .2, T3, 1, 3.4)
for x in (6, 11, 20, 25): i.b(x, 4 if 10 < x < 21 else 5, x, 6, T2)
i.save('order')
i = I(); i.ell(15.5, 15.5, 4, 4, T, T2, T3)
for r, c, n in ((8, T2, 9), (12, T, 13), (15, T3, 17)):
    for k in range(n):
        a = k / n * math.tau; i.arc(15.5, 15.5, r, a, a + math.tau / n * .62, c, 2 if r < 15 else 1)
i.save('strike')
i = I()
for x in range(32):
    for y in range(32):
        a, b = math.hypot(x - 13, y - 14), math.hypot(x - 18.5, y - 11.5)
        if a <= 11.4 and b > 9: i.p(x, y, T if b < 10 else W3 if x - 13 + y - 14 > 6 else W2 if a > 10 else W)
for n, (x, y, z) in enumerate(((17, 14, 1), (21, 8, 1), (25, 2, 1))):
    s = 3 + n; i.b(x, y, x + s, y, T2); i.b(x, y + s, x + s, y + s, T2); i.line(x + s, y, x, y + s, T)
i.b(5, 28, 26, 29, C2); i.b(5, 28, 26, 28, C); i.save('sleep')
i = I()
for k in range(200):
    a = math.pi + k / 200 * math.pi; x, y = 15.5 + math.cos(a) * 14, 26 + math.sin(a) * 22; i.b(round(x), round(y), round(x) + 1, round(y) + 1, T2 if k % 25 < 12 else T)
i.arc(15.5, 26, 10, math.pi, math.tau, T3, 1, 16); i.arc(15.5, 26, 14, math.pi * 1.15, math.pi * 1.4, T2, 1, 21)
tower(i, 13, 14, 11, 6); i.b(1, 26, 30, 26, C); i.b(1, 27, 30, 28, C2); i.b(3, 29, 28, 29, C3); i.save('shield')
i = I(); i.ell(12, 13, 9, 6, W, (252, 250, 244, 255), W2); i.ell(21, 14, 8, 5, W, None, W2); i.ell(15, 9, 7, 6, W, (252, 250, 244, 255)); i.b(7, 17, 25, 19, W2); i.ell(8, 23, 2.4, 2, W2); i.ell(5, 27, 1.4, 1.2, W3)
i.b(12, 12, 19, 16, C2); i.b(12, 12, 19, 12, C)
for k in range(5): i.b(11 + k, 11 - k, 20 - k, 11 - k, T if k < 4 else T2)
i.b(15, 14, 16, 16, Y2); i.save('dream')
i = I(); i.b(4, 26, 27, 28, W2); i.b(4, 28, 27, 28, W3); i.b(7, 23, 24, 25, W)
for x, y, h, w in ((13, 9, 14, 6), (8, 14, 9, 4), (20, 14, 9, 4)): tower(i, x, y, h, w)
i.b(14, 20, 17, 25, T); i.b(15, 19, 16, 19, T); i.save('palace')
# príkazy
i = I(); i.b(9, 9, 22, 20, W); i.b(21, 9, 22, 20, W2)
for n, x in enumerate((9, 13, 17, 21)): i.b(x - (n == 0), 3 + (n in (0, 3)) * 2, x + 1, 9, W); i.b(x + 1, 4 + (n in (0, 3)) * 2, x + 1, 9, W2)
i.b(4, 13, 8, 15, W); i.b(3, 11, 5, 14, W); i.b(10, 21, 21, 24, W); i.b(9, 24, 22, 29, C2); i.b(9, 24, 22, 24, C); i.b(13, 12, 18, 17, T); i.b(14, 13, 17, 16, T2); i.save('stop')
i = I(); i.line(6, 24, 22, 8, G2, 2); i.line(7, 25, 23, 9, G, 1); i.line(5, 18, 11, 24, C, 2); i.line(3, 26, 6, 23, C3, 2); i.b(2, 27, 4, 29, Y)
for k in range(3): i.arc(22, 22, 4 + k * 3, .2, 1.6, (T2, T, T3)[k], 1)
i.save('calm')
i = I(); i.b(17, 4, 28, 28, C3); i.b(18, 5, 27, 28, K); i.b(17, 4, 28, 4, C); i.b(17, 4, 17, 28, C); i.b(19, 8, 26, 28, T3); i.b(21, 11, 25, 28, T); i.b(23, 15, 24, 28, T2); i.b(3, 15, 11, 17, W); i.b(3, 17, 11, 17, W2)
for k in range(5): i.b(12 + k, 11 + k, 12 + k, 21 - k, W if k < 4 else W2)
i.save('leave')
# vrstvy a zásahy
i = I(); i.b(3, 13, 28, 20, NO)
for x in range(3, 29):
    h = 7 * math.sin((x - 3) / 25 * math.pi) ** .8; i.b(x, round(16 - h), x, round(16 + h), W); i.p(x, round(16 - h), C); i.p(x, round(16 + h), C2)
i.ell(15.5, 16, 5, 5, T, T2, T3); i.ell(15.5, 16, 2, 2, K); i.p(14, 14, T2); i.save('outside')
i = I()
for x in range(2, 30):
    h = 8.6 * math.sin((x - 2) / 27 * math.pi) ** .8; i.b(x, round(16 - h), x, round(16 + h), (74, 48, 34, 255)); i.b(x, round(16 - h), x, round(16 - h) + 1, C); i.p(x, round(16 + h), C2)
i.ell(15.5, 16, 6, 6, A, A2, A3); i.b(15, 11, 16, 21, BR)
for x, y in ((5, 5), (15, 2), (25, 5), (10, 28), (21, 28)): i.b(x, y, x + 1, y + 2, A)
i.save('beneath')
i = I(); i.b(8, 14, 23, 27, C); i.b(8, 14, 23, 15, A2); i.b(22, 14, 23, 27, C2); i.b(8, 26, 23, 27, C3); i.arc(15.5, 13, 6, math.pi, math.tau, G2, 2); i.b(9, 12, 11, 14, G2); i.b(20, 12, 22, 14, G); i.ell(15.5, 19, 2, 2, BR); i.b(15, 20, 16, 23, BR); i.save('lock')
i = I(); i.b(4, 6, 27, 24, C2); i.b(4, 6, 27, 6, C); i.b(6, 8, 25, 22, A); i.b(7, 9, 24, 21, BR); i.ell(15.5, 13, 3, 3, W3); i.b(11, 17, 20, 21, W3); i.b(23, 2, 24, 9, A2); i.b(20, 5, 27, 6, A2); i.save('plant')
# emócie (poradie Emotion): každá má vlastný tvar aj farbu, aby sa dali čítať aj z diaľky
def flame(i, m, l, d):
    for y in range(4, 28):
        t = (y - 4) / 23; w = (10.5 * math.sin(min(1, t * 1.25) * math.pi / 2) ** 1.5) * (1 if t < .75 else 1 - (t - .75) * 1.6); o = math.sin(y * .7) * 1.6 * (1 - t)
        i.b(round(15.5 - w + o), y, round(16 + w + o), y, m); i.b(round(15.5 + w * .5 + o), y, round(16 + w + o), y, d)
    i.ell(15.5, 22, 5.5, 5, l); i.ell(15.5, 24, 3, 3, Y2); i.b(7, 9, 8, 13, m); i.b(23, 11, 24, 14, d)
i = I(); flame(i, R, A, R3); i.save('anger')
i = I(); i.ell(15.5, 13, 11, 10.5, W, (252, 250, 244, 255), W2); i.b(9, 21, 22, 27, W); i.b(20, 21, 22, 27, W2); i.ell(11, 13, 3, 3.6, P3); i.ell(20, 13, 3, 3.6, P3); i.b(10, 12, 11, 13, P2); i.b(19, 12, 20, 13, P2); i.ell(15.5, 20, 2, 2.6, P3)
for x in (12, 15, 18): i.b(x, 24, x, 27, W3)
i.save('fear')
i = I()
for y in range(3, 29): t = (y - 3) / 25; w = 10 * math.sin(t ** 1.5 * math.pi * .86) if t < 1 else 0; i.b(round(15.5 - w), y, round(16 + w), y, B); i.b(round(15.5 + w * .4), y, round(16 + w), y, B3)
i.ell(12, 20, 2.4, 4, B2); i.p(11, 18, T2); i.save('sadness')
i = I()
for k in range(3): i.arc(15.5, 15.5, 12 - k * 4, .6 + k * 2, .6 + k * 2 + 4.8, (A, A3, Y)[k], 2)
i.line(3, 28, 9, 22, A2, 2); i.line(22, 9, 28, 3, A2, 2); i.save('frustration')
G_, G_2, G_3 = (170, 176, 62, 255), (222, 226, 128, 255), (106, 108, 34, 255)
i = I(); i.b(2, 12, 29, 19, NO)
for x in range(2, 30): h = 7 * math.sin((x - 2) / 27 * math.pi) ** .7; i.b(x, round(15 - h * .35), x, round(16 + h), G_2 if x < 9 else W); i.b(x, round(14 - h), x, round(15 - h * .35), G_); i.p(x, round(16 + h), G_3)
i.ell(18, 17, 4, 4, G_, G_2, G_3); i.b(18, 14, 18, 20, K); i.b(4, 5, 27, 6, G_3); i.save('envy')
i = I(); i.b(4, 21, 27, 26, Y); i.b(4, 26, 27, 27, Y3); i.b(4, 21, 27, 21, Y2)
for x in (4, 14, 24): i.b(x, 9 if x == 14 else 11, x + 3, 21, Y); i.b(x + 3, 11, x + 3, 21, Y3); i.b(x, 6 if x == 14 else 8, x + 3, 9, R if x == 14 else T)
for x in (8, 19): i.b(x, 16, x + 5, 21, Y); i.b(x, 15, x + 4, 15, Y2)
i.b(8, 23, 10, 24, T); i.b(14, 23, 17, 24, R); i.b(21, 23, 23, 24, T); i.save('ambition')
i = I(); i.ell(15.5, 15.5, 8, 8, Y, Y2, Y3)
for k in range(8): a = k * math.pi / 4; i.line(15.5 + math.cos(a) * 11, 15.5 + math.sin(a) * 11, 15.5 + math.cos(a) * 14, 15.5 + math.sin(a) * 14, Y if k % 2 else Y2, 2)
i.b(12, 13, 13, 14, Y3); i.b(18, 13, 19, 14, Y3); i.b(12, 18, 12, 18, Y3); i.b(13, 19, 18, 19, Y3); i.b(19, 18, 19, 18, Y3); i.save('content')
i = I(); i.ell(10, 16, 7, 7, C, Y2, C2, .56); i.ell(21, 16, 7, 7, T, T2, T3, .56); i.b(14, 9, 17, 13, C); i.b(14, 9, 17, 9, Y2); i.save('trust')
i = I(); i.b(6, 4, 25, 17, B); i.b(6, 4, 25, 5, C); i.b(23, 6, 25, 17, B3)
for k in range(10): i.b(6 + k, 18 + k, 25 - k, 18 + k, B if k < 9 else B3); i.b(24 - k, 18 + k, 25 - k, 18 + k, B3)
i.b(14, 8, 17, 21, W); i.b(10, 11, 21, 14, W); i.b(17, 8, 17, 21, W2); i.save('loyalty')
i = I(); i.line(6, 5, 21, 20, G2, 3); i.line(8, 5, 23, 20, G, 1); i.line(24, 13, 14, 23, C, 2); i.line(22, 21, 27, 26, C3, 3); i.b(4, 3, 7, 6, G2); i.b(5, 17, 6, 20, R); i.b(4, 21, 7, 25, R); i.b(4, 25, 6, 26, R3); i.b(10, 26, 11, 28, R); i.save('revenge')
i = I(); i.b(15, 5, 16, 27, C2); i.b(10, 27, 21, 29, C2); i.b(10, 27, 21, 27, C); i.line(4, 14, 27, 5, C, 2)
for x, y in ((5, 15), (26, 6)):
    for k in range(7): i.p(x - k // 2, y + k, C3); i.p(x + k // 2, y + k, C3)
    i.b(x - 5, y + 7, x + 5, y + 8, Y); i.b(x - 3, y + 9, x + 3, y + 9, Y3)
i.b(3, 18, 7, 21, R); i.save('injustice')
i = I()
for cx in (10.4, 20.6): i.ell(cx, 11, 6.4, 6.4, R)
for k in range(15): w = 11.5 * (1 - k / 14.5); i.b(round(15.5 - w), 13 + k, round(15.5 + w), 13 + k, R)
for k in range(13): i.b(round(15.5 + 9.5 * (1 - k / 13)), 13 + k, round(15.5 + 11.4 * (1 - k / 13)), 13 + k, R3)
i.b(7, 8, 9, 9, R2); i.b(6, 10, 7, 12, R2); i.save('affection')
i = I(); i.b(9, 15, 11, 17, W2); i.b(15, 15, 17, 17, W2); i.b(21, 15, 23, 17, W2); i.save('calmness')
# jednotlivé kresby do náhľadu
names = 'head order strike sleep shield dream palace stop calm leave outside beneath lock plant anger fear sadness frustration envy ambition content trust loyalty revenge injustice affection calmness'.split()
sheet = Image.new('RGBA', (9 * 100, 3 * 100), (12, 26, 32, 255))
for n, k in enumerate(names): im = Image.open(OUT / f'{k}.png').resize((96, 96), 0); sheet.paste(im, (n % 9 * 100, n // 9 * 100), im)
sheet.save('/tmp/arch_icons.png')
# svet: kupola z bludiska (opakuje sa) a vlna úderu
FX = OUT.parents[1] / 'architect'; FX.mkdir(exist_ok=True)
maze = ['################', '#......#.......#', '#.####.#.#####.#', '#.#....#.....#.#', '#.#.########.#.#', '#.#.#......#.#.#', '#...#.####.#...#', '#####.#..#.#####', '#.....#..#.....#', '#.#####.####.#.#', '#.#..........#.#', '#.#.######.###.#', '#.#.#....#.....#', '#.#.#.##.#######', '#...#..#.......#', '######.#######.#']
d = Image.new('RGBA', (32, 32))
for x in range(32):
    for y in range(32): d.putpixel((x, y), (*T2[:3], 235) if maze[y // 2][x // 2] == '#' and (x % 2, y % 2) == (0, 0) else (*T[:3], 205) if maze[y // 2][x // 2] == '#' else (20, 90, 100, 46))
d.save(FX / 'dome.png')
w = Image.new('RGBA', (32, 32))
for x in range(32):
    for y in range(32):
        a = max(0, (y / 31) ** 2.2); s = .72 + .28 * math.cos(x * math.pi / 8); w.putpixel((x, y), (*(T2 if y > 28 else T)[:3], int(round(a * s * 9) / 9 * 255)))
w.save(FX / 'wave.png')
f = Image.new('RGBA', (16, 4))
for x in range(16):
    for y in range(4): f.putpixel((x, y), (*T2[:3], 255) if x < 5 else (*T[:3], 170) if x % 3 != 1 and y in (1, 2) else NO)
f.save(FX / 'thread.png')
