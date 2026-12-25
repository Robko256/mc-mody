"""Dimenzionista: ikony mocí (kreslené po bodoch), obrazy svetov v bránach a ikona Astrolábu.
python3 dimen.py [priečinok so svetmi *_d.png] [priečinok s astro.png]; svety kreslí art/elite/koncepty (sc_okno.js)."""
import math, pathlib, random, sys
from PIL import Image
R = pathlib.Path(__file__).resolve().parents[3] / 'elite/src/main/resources/assets/realms_elite'
W, S, B, D, N, L = (238,242,252,255), (147,163,201,255), (79,134,255,255), (43,72,168,255), (20,28,60,255), (211,228,255,255)
N32 = 32
class I:
    def __init__(s): s.p = {}
    def set(s, x, y, c):
        x, y = round(x), round(y)
        if 0 <= x < N32 and 0 <= y < N32: s.p[x, y] = c
    def dot(s, x, y, r, c):
        for a in range(-r, r + 1):
            for b in range(-r, r + 1):
                if abs(a) + abs(b) <= r: s.set(x + a, y + b, c)
    def line(s, x0, y0, x1, y1, c, w=1):
        n = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
        for i in range(n + 1):
            x, y = x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n
            for a in range(w):
                for b in range(w): s.set(x + a, y + b, c)
    def ring(s, cx, cy, rx, ry, c, a0=0, a1=360, w=1):
        for i in range(int(a0 * 2), int(a1 * 2)):
            a = math.radians(i / 2)
            for k in range(w): s.set(cx + math.cos(a) * (rx - k), cy + math.sin(a) * (ry - k * ry / rx), c)
    def body(s, x, y, a, b):
        for i in range(5):
            for j in range(5): s.set(x - 2 + i, y + j, a if j else b)
        for i in range(7):
            for j in range(7): s.set(x - 3 + i, y + 6 + j, a if 0 < i < 6 or j < 5 else None or a)
        for j in range(6): s.set(x - 2, y + 13 + j, b); s.set(x - 1, y + 13 + j, a); s.set(x + 1, y + 13 + j, b); s.set(x + 2, y + 13 + j, a)
    def save(s, name):
        im = Image.new('RGBA', (N32, N32)); q = im.load()
        for (x, y) in s.p:
            for a, b in ((0, 1), (1, 0), (0, -1), (-1, 0), (1, 1)):
                if 0 <= x + a < N32 and 0 <= y + b < N32 and (x + a, y + b) not in s.p: q[x + a, y + b] = (6, 8, 18, 255)
        for (x, y), c in s.p.items(): q[x, y] = c
        (R / 'textures/gui/dimen').mkdir(parents=True, exist_ok=True); im.save(R / f'textures/gui/dimen/{name}.png')
def blink():
    i = I(); i.body(7, 7, D, N); i.body(23, 6, W, S)
    for k, x in enumerate((11, 14, 17)): i.line(x, 11 + k, x + 2, 13 + k, B); i.line(x, 16 + k, x + 2, 14 + k, L)
    i.save('blink')
def distance():
    i = I(); i.body(5, 7, W, S)
    for k, x in enumerate((12, 15, 19, 24, 30)): i.ring(x, 16, 2 + k * .3, 6 + k * 2, B if k % 2 else L, 90, 270)
    i.line(27, 16, 14, 16, S); i.line(14, 16, 17, 13, S); i.line(14, 16, 17, 19, S); i.save('distance')
def fold():
    i = I()
    for s in (0, 1):
        x = 8 if s == 0 else 23
        for y in range(5, 27):
            for a in range(-5, 6):
                if (a / 5) ** 2 + ((y - 15.5) / 10) ** 2 < 1: i.set(x + a, y, (99, 165, 72, 255) if s == 0 and y > 17 else (143, 195, 255, 255) if s == 0 else (255, 122, 31, 255) if y > 18 else (122, 38, 30, 255))
        i.ring(x, 15.5, 6, 11, W); i.ring(x, 15.5, 5, 10, B)
    i.line(13, 27, 18, 27, L); i.line(13, 4, 18, 4, L); i.dot(15.5, 15, 2, L); i.save('fold')
def cut():
    i = I()
    for k in range(3): i.ring(4 + k * -2, 28 + k * 2, 25, 25, (D, B, W)[k], -80, -8, 2 if k == 2 else 3)
    for x, y in ((25, 24), (28, 20), (12, 5), (17, 8), (27, 28), (8, 3)): i.dot(x, y, 1, L)
    i.save('cut')
def crush():
    i = I()
    for a in range(8):
        t = a * math.pi / 4 + .39; c, s = math.cos(t), math.sin(t); i.line(16 + c * 15, 16 + s * 15, 16 + c * 8, 16 + s * 8, S if a % 2 else B, 2); i.dot(16 + c * 8, 16 + s * 8, 1, W)
    i.ring(15.5, 15.5, 5, 5, B, w=2); i.dot(15.5, 15.5, 3, W); i.save('crush')
def direct():
    i = I()
    for k in range(3):
        y = 7 + k * 7; pts = [(1 + t, y + (0 if t < 10 else (t - 10) ** 1.6 * (-.18 if k == 0 else .18 if k == 2 else 0))) for t in range(27)]
        for (a, b), (c, d) in zip(pts, pts[1:]): i.line(a, b, c, d, B if k != 1 else W)
        x, y2 = pts[-1]; i.dot(x, y2, 2, W if k != 1 else B); i.line(1, y - 2, 3, y, S); i.line(1, y + 2, 3, y, S)
    i.save('direct')
def cage():
    i = I(); i.body(16, 9, D, N); A = [(5, 9), (21, 9), (21, 28), (5, 28)]; C = [(11, 3), (27, 3), (27, 22), (11, 22)]
    for P, c in ((C, D), (A, W)):
        for k in range(4): i.line(*P[k], *P[(k + 1) % 4], c)
    for a, b in zip(A, C): i.line(*a, *b, B)
    for y in (14, 19, 24): i.line(6, y, 20, y, B)
    for x, y in A + C: i.dot(x, y, 1, L)
    i.save('cage')
def gate():
    i = I()
    for y in range(32):
        for x in range(32):
            q = math.hypot(x - 15.5, y - 15.5)
            if q < 9.5: i.set(x, y, L if (x * 7 + y * 13 + x * y) % 37 == 0 else D if q < 5 else N)
    i.ring(15.5, 15.5, 10, 10, L); i.ring(15.5, 15.5, 12.6, 12.6, S, w=2); i.ring(15.5, 15.5, 13.6, 13.6, W)
    for k in range(8): a = k * math.pi / 4; i.dot(15.5 + math.cos(a) * 14, 15.5 + math.sin(a) * 14, 1, W if k % 2 else B)
    i.save('gate')
def network():
    i = I(); P = [(16, 16), (6, 7), (26, 9), (7, 25), (25, 25)]
    for p in P[1:]: i.line(*P[0], *p, B)
    i.ring(15.5, 15.5, 14, 6, S); i.ring(15.5, 15.5, 6, 14, S)
    for k, (x, y) in enumerate(P): i.dot(x, y, 4 if k == 0 else 3, S); i.dot(x, y, 3 if k == 0 else 2, W if k == 0 else [(138, 79, 224, 255), (63, 138, 74, 255), (255, 122, 31, 255), (226, 224, 166, 255)][k - 1])
    i.save('network')
for f in (blink, distance, fold, cut, crush, direct, cage, gate, network): f()
g = R / 'textures/gate'; g.mkdir(exist_ok=True)
random.seed(4); im = Image.new('RGBA', (128, 128)); q = im.load()
for y in range(128):
    for x in range(128):
        d = math.hypot(x - 63.5, y - 63.5) / 64; s = (math.atan2(y - 63.5, x - 63.5) * 1.6 + d * 7) % 2.1
        q[x, y] = tuple(int(a + (b - a) * max(0, 1 - d * 1.3)) + (10 if s < .7 else 0) for a, b in ((10, 27), (15, 63), (36, 150))) + (255,)
for _ in range(190):
    x, y = random.randrange(1, 127), random.randrange(1, 127); q[x, y] = random.choice((L, B, W))
    if random.random() < .15:
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): q[x + a, y + b] = D
im.save(g / 'empty.png')
Image.new('RGBA', (4, 4), (255, 255, 255, 255)).save(g / 'white.png')
if len(sys.argv) > 1:
    for n, m in (('land', 'mesto'), ('sea', 'pristav'), ('under', 'bana'), ('nether', 'nether'), ('end', 'end'), ('other', 'astral')):
        Image.open(f'{sys.argv[1]}/{m}_d.png').convert('RGBA').resize((128, 128), Image.LANCZOS).quantize(64).convert('RGBA').save(g / f'{n}.png')
if len(sys.argv) > 2:
    a = Image.open(f'{sys.argv[2]}/astro.png').convert('RGBA'); a = a.crop(a.getbbox()); s = max(a.size); c = Image.new('RGBA', (s, s)); c.paste(a, ((s - a.width) // 2, (s - a.height) // 2))
    c = c.resize((32, 32), Image.BOX); p = c.load()
    for y in range(32):
        for x in range(32): r = p[x, y]; p[x, y] = r[:3] + (255 if r[3] > 90 else 0,)
    c.save(R / 'textures/item/astrolabe_icon.png')
