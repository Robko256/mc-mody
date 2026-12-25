"""Častice premeny modu Elite: žiara, iskra, závoj a znak na zemi. Postava, palica a hmyz sú v tools/art/elite/vox.
Spustenie z koreňa repozitára: python3 tools/art/elite/gen.py"""
from PIL import Image, ImageDraw
import math, os

OUT = 'elite/src/main/resources/assets/realms_elite/textures/'


def hx(c, a=255):
    c = c.lstrip('#')
    return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


def mix(a, b, t):
    a, b = hx(a) if isinstance(a, str) else a, hx(b) if isinstance(b, str) else b
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3)) + (255,)


def rnd(x, y, k=0):
    """Stály šum 0..1 podľa polohy."""
    n = (x * 374761393 + y * 668265263 + k * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def save(im, p):
    os.makedirs(os.path.dirname(OUT + p), exist_ok=True)
    im.save(OUT + p)


# ================================================================ krídla
AKUMA = dict(dark='#1c0648', mid='#5b12d6', light='#9b4dff', glow='#ecdcff', edge='#0c0224', body='#12061f')
AMOK = dict(dark='#6b0440', mid='#e60f8e', light='#ff5cc0', glow='#ffe0f2', edge='#2e0220', body='#1f0616')
MOTH_WILD = dict(dark='#3d342a', mid='#75695a', light='#a89a84', glow='#d8ccb4', edge='#1e1914', body='#2a241d')
BUTTERFLY_WILD = dict(dark='#8c8878', mid='#dcd8c8', light='#f6f3ea', glow='#ffffff', edge='#55524a', body='#3a3832')
SILVER = dict(dark='#6e6c7c', mid='#a9a7b8', light='#d6d4e2', glow='#ffffff', edge='#3a3846', body='#6e6c7c')
SHAPES = {  # pánt je vľavo (x = 0), predok hore; plocha 28 x 32
    'moth': ([(0, 9), (6, 3), (18, 0), (27, 2), (24, 10), (15, 15), (0, 16)], [(0, 15), (15, 15), (21, 18), (20, 25), (12, 30), (4, 27), (0, 22)], (16, 7)),
    'butterfly': ([(0, 11), (5, 3), (14, 0), (24, 0), (27, 4), (26, 12), (17, 16), (0, 17)], [(0, 16), (17, 16), (24, 19), (25, 25), (19, 28), (15, 32), (12, 28), (5, 26), (0, 22)], (18, 7)),
}


def wing(kind, pal, w=28, h=32):
    """Jedno krídlo zhora: prechod od tela k okraju, žilky, očko a svetlé bodky pri okraji."""
    fore, hind, eye = SHAPES[kind]
    k = 4
    mask = Image.new('L', (w * k, h * k), 0)
    d = ImageDraw.Draw(mask)
    sx, sy = w / 28.0, h / 32.0
    for poly in (fore, hind):
        d.polygon([(x * k * sx, y * k * sy) for x, y in poly], fill=255)
    mask = mask.resize((w, h), Image.BOX)
    inside = lambda x, y: 0 <= x < w and 0 <= y < h and mask.getpixel((x, y)) > 110
    im = Image.new('RGBA', (w, h))
    hy = 15.5 * sy
    reach = 27.0 * sx
    for y in range(h):
        for x in range(w):
            if not inside(x, y):
                continue
            edge = not (inside(x - 1, y) or x == 0) or not inside(x + 1, y) or not inside(x, y - 1) or not inside(x, y + 1)
            near = not edge and not all(inside(x + a, y + b) or (x + a) < 0 for a, b in ((-2, 0), (2, 0), (0, -2), (0, 2), (1, 1), (-1, 1), (1, -1), (-1, -1)))
            r = math.hypot(x, (y - hy) * 0.9) / reach
            ang = math.atan2(y - hy, x + 0.5)
            c = mix(pal['dark'], pal['mid'], min(1, r / 0.45)) if r < 0.45 else mix(pal['mid'], pal['light'], min(1, (r - 0.45) / 0.45))
            vein = abs(((ang / math.pi * 7 + 0.5) % 1) - 0.5) < 0.09 and r > 0.18
            if vein:
                c = mix(c, pal['dark'], 0.55)
            if kind == 'moth' and abs(((r * 4.2) % 1) - 0.5) < 0.12 and r > 0.3:
                c = mix(c, pal['dark'], 0.45)
            ex, ey = eye[0] * sx, eye[1] * sy
            de = math.hypot(x - ex, y - ey)
            if de < 1.3 * sx:
                c = hx(pal['glow'])
            elif de < 2.6 * sx:
                c = mix(pal['edge'], pal['dark'], 0.3)
            elif de < 3.6 * sx:
                c = mix(c, pal['light'], 0.6)
            if near and (x + y) % 4 == 0 and r > 0.5:
                c = hx(pal['glow'])
            elif near:
                c = mix(c, pal['edge'], 0.45)
            if edge:
                c = hx(pal['edge'])
            f = 0.94 + 0.12 * rnd(x, y, 3)
            im.putpixel((x, y), tuple(min(255, int(v * f)) for v in c[:3]) + (255,))
    return im


def radial(size, fn):
    im = Image.new('RGBA', (size, size))
    c = (size - 1) / 2.0
    for y in range(size):
        for x in range(size):
            a = fn((x - c) / c, (y - c) / c)
            im.putpixel((x, y), (255, 255, 255, max(0, min(255, int(a * 255)))))
    return im


save(radial(128, lambda x, y: max(0, 1 - math.hypot(x, y)) ** 2.6 * 0.8), 'particle/fx_glow.png')
save(radial(32, lambda x, y: max(max(0, 1 - abs(x)) ** 3 * max(0, 1 - abs(y) * 9), max(0, 1 - abs(y)) ** 3 * max(0, 1 - abs(x) * 9), max(0, 1 - math.hypot(x, y) * 3.2))), 'particle/fx_spark.png')
save(radial(96, lambda x, y: max(0, 1 - math.hypot(x, y)) ** 1.2 * (0.55 + 0.45 * math.sin(x * 7 + math.cos(y * 5) * 2) * math.cos(y * 6 + x * 3))), 'particle/fx_veil.png')


def rune(size=128):
    """Znak na zemi: dva kruhy, sedem hrotov a motýľ uprostred."""
    k = 4
    im = Image.new('L', (size * k, size * k), 0)
    d = ImageDraw.Draw(im)
    c = size * k / 2
    for r, wd in ((0.96, 5), (0.84, 3), (0.50, 3)):
        d.ellipse((c - c * r, c - c * r, c + c * r, c + c * r), outline=255, width=wd * k // 2)
    pts = [(c + math.sin(i * 2 * math.pi / 7) * c * 0.84, c - math.cos(i * 2 * math.pi / 7) * c * 0.84) for i in range(7)]
    for i in range(7):
        d.line((pts[i], pts[(i + 3) % 7]), fill=255, width=k)
        a = i * 2 * math.pi / 7
        d.ellipse((pts[i][0] - 9 * k / 2, pts[i][1] - 9 * k / 2, pts[i][0] + 9 * k / 2, pts[i][1] + 9 * k / 2), fill=255)
        for t in range(1, 6):
            b = a + t * 2 * math.pi / 42
            d.line((c + math.sin(b) * c * 0.86, c - math.cos(b) * c * 0.86, c + math.sin(b) * c * 0.94, c - math.cos(b) * c * 0.94), fill=255, width=k)
    d.ellipse((c - c * 0.47, c - c * 0.47, c + c * 0.47, c + c * 0.47), fill=0)
    d.ellipse((c - c * 0.50, c - c * 0.50, c + c * 0.50, c + c * 0.50), outline=255, width=3 * k // 2)
    fore, hind, _ = SHAPES['butterfly']
    u = c * 0.40 / 30.0
    for sgn in (-1, 1):
        for poly in (fore, hind):
            d.polygon([(c + sgn * (x + 1.5) * u, c + (y - 15) * u) for x, y in poly], fill=255)
    d.rectangle((c - u, c - 11 * u, c + u, c + 10 * u), fill=255)
    a = im.resize((size, size), Image.LANCZOS)
    out = Image.new('RGBA', (size, size), (255, 255, 255, 0))
    out.putalpha(a)
    return out


save(rune(), 'particle/fx_rune.png')

