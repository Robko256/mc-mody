"""Okno Elity: ikony zameraní miest a stôl siedmich. 2 body textúry na 1 bod GUI, bez vyhladenia.
Rám ani pozadie okno nemá (vzhľad Čistá tma, docs/economy/28-ui-system.md).
Spustenie z koreňa repozitára: python3 tools/art/elite/gui.py"""
import math, os
import numpy as np
from PIL import Image, ImageDraw

ELI = 'elite/src/main/resources/assets/realms_elite/textures/gui/'
os.makedirs(ELI, exist_ok=True)
S = 2
STONE = ['#4c4252', '#8a7c8c', '#b8a9b4', '#d9cbd0', '#efe4e4']
BRICK = ['#0b0810', '#130e1a', '#1b1524', '#251d30', '#32283f']
GLASS = ['#240a4e', '#3f128c', '#5c1fc4', '#7f3cf0', '#a86cff', '#d3b0ff']
LAMP = ['#7a4a3a', '#e0b48c', '#fff0d8']


def hx(c, a=255): return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def noise(w, h, step, k):
    """Hladký šum 0..1."""
    r = np.random.default_rng(k); g = r.random((h // step + 3, w // step + 3))
    y, x = np.mgrid[0:h, 0:w] / step; yi, xi = y.astype(int), x.astype(int); fy, fx = y - yi, x - xi
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    return (g[yi, xi] * (1 - fx) + g[yi, xi + 1] * fx) * (1 - fy) + (g[yi + 1, xi] * (1 - fx) + g[yi + 1, xi + 1] * fx) * fy


def nebula(w, h, k, ramp, gain=1.0):
    """Hviezdna hmlovina z okien siene, stupňovaná do pár farieb s jemným rastrom."""
    n = noise(w, h, 60, k) * .5 + noise(w, h, 26, k + 1) * .3 + noise(w, h, 11, k + 2) * .2
    ridge = 1 - np.abs(noise(w, h, 44, k + 3) * 2 - 1); v = (n - .3) * 1.5 * gain + np.maximum(0, ridge - .86) * 2.2 * gain
    d = np.array([[0, 2], [3, 1]])[np.mgrid[0:h, 0:w][0] % 2, np.mgrid[0:h, 0:w][1] % 2] / 4 - .4
    i = np.clip((v * len(ramp) + d * .9).astype(int), 0, len(ramp) - 1)
    a = np.array([hx(c) for c in ramp], np.uint8)[i]
    st = np.random.default_rng(k + 9).random((h, w)); a[st > .9985] = hx('#cdb4f5'); return Image.fromarray(a, 'RGBA')


PAGE = ['#120b1c', '#150d21', '#190f28', '#1d1230', '#221539', '#2a1a47']


# ---------------------------------------------------------------- ikony záložiek 24x24 (12 bodov GUI)
def icon(name, fn):
    i = Image.new('RGBA', (24, 24)); fn(ImageDraw.Draw(i)); i.save(ELI + f'tab_{name}.png')


SV, SH, V, L, P = hx('#a9a3ba'), hx('#eeeaf6'), hx('#7f3cf0'), hx('#cda6ff'), hx('#ff5cc0')


def i_name(g):
    g.polygon([(3, 7), (8, 12), (12, 4), (16, 12), (21, 7), (19, 18), (5, 18)], fill=V, outline=SH); g.rectangle((5, 19, 19, 21), fill=SV)
    for x, y in ((3, 6), (12, 3), (21, 6)): g.rectangle((x - 1, y - 1, x + 1, y + 1), fill=P)
    g.rectangle((11, 13, 13, 16), fill=P)


for n, f in (('name', i_name),): icon(n, f)

def i_settlement(g):
    g.polygon([(3, 11), (12, 3), (21, 11)], fill=V, outline=SH); g.rectangle((5, 11, 19, 20), fill=hx('#8a7c8c'), outline=SV); g.rectangle((10, 14, 14, 20), fill=hx('#241a33')); g.rectangle((16, 13, 17, 15), fill=P)


def i_city(g):
    for x0, y0, x1, c in ((2, 9, 8, '#5a5064'), (9, 3, 15, '#8a7c8c'), (16, 7, 21, '#5a5064')):
        g.rectangle((x0, y0, x1, 20), fill=hx(c), outline=SV)
        for y in range(y0 + 3, 18, 4): g.point([(x0 + 2, y), (x0 + 4, y)], fill=L)
    g.line((12, 0, 12, 3), fill=P)


def i_state(g):
    g.line((5, 2, 5, 21), fill=SH, width=2); g.polygon([(7, 3), (20, 3), (17, 8), (20, 13), (7, 13)], fill=V, outline=SH); g.polygon([(9, 10), (10, 6), (12, 8), (14, 6), (15, 10)], fill=P); g.rectangle((2, 20, 9, 21), fill=SV)


for n, f in (('settlement', i_settlement), ('city', i_city), ('state', i_state)): icon(n, f)

# ---------------------------------------------------------------- stôl siedmich zhora (176 x 150 bodov GUI)
TW, TH = 176 * S, 150 * S; t = nebula(TW, TH, 120, PAGE[:4], .9); g = ImageDraw.Draw(t); cx, cy = TW / 2, TH / 2 + 6
hep = lambda r, k=0: [(cx + r * 1.08 * math.sin((i + k) * 2 * math.pi / 7), cy - r * math.cos((i + k) * 2 * math.pi / 7)) for i in range(7)]
for r, c in ((112, BRICK[0]), (108, STONE[1]), (105, STONE[2]), (102, BRICK[3]), (99, BRICK[2])): g.polygon(hep(r), fill=hx(c))
for r in (92, 91, 90, 89, 88): g.polygon(hep(r), outline=hx(GLASS[4 if r in (90, 91) else 2]))
g.polygon(hep(76), fill=hx(BRICK[1]), outline=hx(STONE[1])); im2 = nebula(TW, TH, 130, GLASS[:4], 1.0); m = Image.new('L', t.size); ImageDraw.Draw(m).polygon(hep(72), fill=255); t.paste(im2, (0, 0), m); g = ImageDraw.Draw(t)
star = hep(68); g.line([star[(i * 3) % 7] for i in range(8)], fill=hx(STONE[2]), width=2); g.line([star[(i * 2) % 7] for i in range(8)], fill=hx(GLASS[4]))
for i in range(12, 0, -1): g.ellipse((cx - i, cy - i, cx + i, cy + i), fill=hx(mixc := ('#ff5cc0' if i < 4 else GLASS[5] if i < 8 else GLASS[3])))
t.save(ELI + 'table.png', optimize=True)
