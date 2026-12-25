"""Textúry modu Elite: mory (akumy, fialové) a motýle (amoky, ružové), kŕdeľ premeny, palica, dve magické podoby
zakladateľa (skin 256x256 = 4 body na bod modelu, svietiaca vrstva) a ich 3D doplnky (plášť, golier, šosy, vlasy).
Rozloženie doplnkov musí sedieť s client/RegaliaModel.java.
Spustenie z koreňa repozitára: python3 tools/art/elite/gen.py   (PREVIEW=/tmp/x.png uloží prehľad)"""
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


# ---------------------------------------------------------------- bytosti: telo 2x2x6 a dve krídla 7x0x8 (InsectModel, 32x32 → 4 body na bod)
for name, kind, pal in (('moth_wild', 'moth', MOTH_WILD), ('moth', 'moth', AKUMA), ('butterfly_wild', 'butterfly', BUTTERFLY_WILD), ('butterfly', 'butterfly', AMOK)):
    im = Image.new('RGBA', (128, 128))
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 63, 31), fill=hx(pal['body']))
    for x in range(0, 64, 5):
        d.line((x, 8, x, 31), fill=mix(pal['body'], pal['mid'], 0.35))
    for y in range(8, 32, 4):
        d.line((0, y, 63, y), fill=mix(pal['body'], pal['dark'], 0.5))
    d.rectangle((24, 26, 26, 29), fill=hx(pal['glow']))
    d.rectangle((29, 26, 31, 29), fill=hx(pal['glow']))
    w = wing(kind, pal).transpose(Image.FLIP_TOP_BOTTOM)          # v modeli je predok dole
    im.paste(w, (32, 64))
    im.paste(w, (60, 64))
    save(im, 'entity/insect/' + name + '.png')

# ---------------------------------------------------------------- častice kŕdľa: jedno krídlo s polovicou tela, druhé sa zrkadlí v kóde
for name, kind, pal in (('swarm_moth', 'moth', AKUMA), ('swarm_butterfly', 'butterfly', AMOK)):
    im = Image.new('RGBA', (32, 32))
    im.paste(wing(kind, pal), (3, 0))
    d = ImageDraw.Draw(im)
    d.rectangle((0, 7, 2, 26), fill=hx(pal['body']))
    d.rectangle((0, 5, 1, 7), fill=hx(pal['edge']))
    d.line((0, 7, 0, 26), fill=mix(pal['body'], pal['light'], 0.4))
    d.line((1, 4, 3, 0), fill=hx(pal['edge']))
    d.point((1, 6), fill=hx(pal['glow']))
    save(im, 'particle/' + name + '.png')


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

# ================================================================ plátno s rozbalenými kockami
PLAYER = {'head': (0, 0, 8, 8, 8), 'hat': (32, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4), 'jacket': (16, 32, 8, 12, 4), 'rarm': (40, 16, 4, 12, 4), 'larm': (32, 48, 4, 12, 4),
          'rsleeve': (40, 32, 4, 12, 4), 'lsleeve': (48, 48, 4, 12, 4), 'rleg': (0, 16, 4, 12, 4), 'lleg': (16, 48, 4, 12, 4), 'rpants': (0, 32, 4, 12, 4), 'lpants': (0, 48, 4, 12, 4)}
SIDES = ('front', 'back', 'right', 'left', 'top', 'bottom')


class Canvas:
    """Kreslenie po stenách kociek v bodoch modelu (desatinné), výsledok má S bodov na bod modelu."""

    def __init__(s, w, h, parts, S=4):
        s.S, s.parts = S, parts
        s.im = Image.new('RGBA', (w * S, h * S))
        s.glow = Image.new('RGBA', (w * S, h * S))
        s.flat = Image.new('L', (w * S, h * S), 0)        # miesta bez šumu a tieňa (kov, svetlo)

    def face(s, part, side):
        u, v, w, h, dp = s.parts[part]
        return {'right': (u, v + dp, dp, h), 'front': (u + dp, v + dp, w, h), 'left': (u + dp + w, v + dp, dp, h), 'back': (u + 2 * dp + w, v + dp, w, h),
                'top': (u + dp, v, w, dp), 'bottom': (u + dp + w, v, w, dp)}[side]

    def _draw(s, part, side, fn, glow=False, flat=False):
        x, y, w, h = s.face(part, side)
        S = s.S
        layer = Image.new('RGBA', (w * S, h * S))
        fn(ImageDraw.Draw(layer))
        s.im.alpha_composite(layer, (x * S, y * S))
        if glow:
            s.glow.alpha_composite(layer, (x * S, y * S))
        if glow or flat:
            s.flat.paste(255, (x * S, y * S), layer.split()[3])

    def fill(s, part, c, sides=SIDES):
        for side in sides:
            x, y, w, h = s.face(part, side)
            ImageDraw.Draw(s.im).rectangle((x * s.S, y * s.S, (x + w) * s.S - 1, (y + h) * s.S - 1), fill=hx(c))

    def clear(s, part, side, x0, y0, x1, y1):
        x, y, w, h = s.face(part, side)
        S = s.S
        s.im.paste((0, 0, 0, 0), (int((x + x0) * S), int((y + y0) * S), int((x + x1) * S), int((y + y1) * S)))

    def rect(s, part, side, x0, y0, x1, y1, c, **kw):
        S = s.S
        a, b = round(x0 * S), round(y0 * S)
        s._draw(part, side, lambda d: d.rectangle((a, b, max(a, round(x1 * S) - 1), max(b, round(y1 * S) - 1)), fill=hx(c)), **kw)

    def poly(s, part, side, pts, c, **kw):
        S = s.S
        s._draw(part, side, lambda d: d.polygon([(x * S, y * S) for x, y in pts], fill=hx(c)), **kw)

    def line(s, part, side, pts, c, wd=0.25, **kw):
        S = s.S
        s._draw(part, side, lambda d: d.line([(x * S, y * S) for x, y in pts], fill=hx(c), width=max(1, round(wd * S)), joint='curve'), **kw)

    def band(s, part, y0, y1, c, **kw):
        """Pás okolo celej končatiny."""
        for side in ('front', 'back', 'right', 'left'):
            w = s.face(part, side)[2]
            s.rect(part, side, 0, y0, w, y1, c, **kw)

    def finish(s, grain=0.07):
        """Látka: jemný šum po bodoch modelu, drobný šum po bodoch obrázka a tieň smerom dole na každej stene."""
        S = s.S
        px, fl = s.im.load(), s.flat.load()
        for part in s.parts:
            for side in SIDES:
                x, y, w, h = s.face(part, side)
                for j in range(h * S):
                    for i in range(w * S):
                        X, Y = x * S + i, y * S + j
                        r, g, b, a = px[X, Y]
                        if a == 0 or fl[X, Y]:
                            continue
                        f = 1 - grain + 2 * grain * rnd(X // S, Y // S, 1) + 0.03 * (rnd(X, Y, 2) - 0.5)
                        if side in ('front', 'back', 'right', 'left'):
                            f *= 1.05 - 0.13 * (j / (h * S))
                            if side in ('right', 'left'):
                                f *= 0.93
                        px[X, Y] = (min(255, int(r * f)), min(255, int(g * f)), min(255, int(b * f)), a)
        return s


def mir(pts, w):
    return [(w - x, y) for x, y in pts]


K, K2, SI, SI2, VI, VIL, EYE = '#0e0b14', '#17121f', '#cfccdc', '#8d8a9c', '#8a3ff0', '#b98cff', '#f1e6ff'


def eyes(s, part, pts, w=8):
    for p in (pts, mir(pts, w)):
        s.poly(part, 'front', p, VI, glow=True)
        cx = sum(x for x, _ in p) / len(p)
        cy = sum(y for _, y in p) / len(p)
        s.poly(part, 'front', [(cx + (x - cx) * 0.55, cy + (y - cy) * 0.5) for x, y in p], EYE, glow=True)


def gloves(s, arm, y, cuff, cuff2=None):
    s.band(arm, y + 0.8, 12, K)
    s.band(arm, y, y + 0.8, cuff, flat=True)
    s.band(arm, y + 0.55, y + 0.8, cuff2 or SI2, flat=True)
    for side in ('front', 'back'):
        for x in (1, 2, 3):
            s.line(arm, side, [(x, 10.6), (x, 12)], '#1c1726', 0.2)
    s.fill(arm, K, ('bottom',))


def boots(s, leg, y, trim):
    s.band(leg, y, 12, '#0a080e')
    s.band(leg, y, y + 0.5, trim)
    s.band(leg, 11.4, 12, '#221d2c')
    s.line(leg, 'front', [(0.6, y + 1.6), (3.4, y + 1.6)], '#1a1622', 0.2)
    s.line(leg, 'front', [(0.6, y + 2.6), (3.4, y + 2.6)], '#1a1622', 0.2)
    s.fill(leg, '#07060a', ('bottom',))


# ================================================================ podoba 1: maska a plášť
PL, PL2, PL3 = '#2b1038', '#3a184c', '#1e0a28'
s = Canvas(64, 64, PLAYER)
s.fill('head', K)
for side in SIDES:                                                # pláty masky
    w, h = s.face('head', side)[2:]
    s.poly('head', side, [(0.5, 0.5), (w - 0.5, 0.5), (w - 0.5, h - 0.5), (0.5, h - 0.5)], K2)
    s.line('head', side, [(0, 0), (w, 0), (w, h), (0, h), (0, 0)], '#08060c', 0.3)
for p in ([(0, 0), (3.7, 0), (3.7, 2.7), (2.3, 2.2), (0, 3.0)],):
    for q in (p, mir(p, 8)):
        s.poly('head', 'front', q, '#1d1530')
for p in ([(0.2, 5.6), (2.6, 6.2), (3.5, 8), (0.2, 8)],):
    for q in (p, mir(p, 8)):
        s.poly('head', 'front', q, '#130e1c')
s.line('head', 'front', [(4, 0), (4, 3.3)], SI, 0.28, flat=True)
for p in ([(4, 1.7), (2.5, 1.0), (1.3, 1.7), (0, 1.2)], [(3.6, 3.4), (3.3, 5.3), (3.2, 6.6), (2.1, 7.3), (2.1, 8)], [(0, 3.2), (0.7, 5.6), (0.5, 8)]):
    for q in (p, mir(p, 8)):
        s.line('head', 'front', q, SI, 0.24, flat=True)
eyes(s, 'head', [(1.0, 3.7), (3.3, 4.4), (3.2, 5.0), (1.5, 4.8)])
s.line('head', 'top', [(4, 0), (4, 8)], SI, 0.28, flat=True)
for q in ([(4, 5), (2.2, 6.4), (0, 6.0)], [(4, 5), (5.8, 6.4), (8, 6.0)]):
    s.line('head', 'top', q, SI, 0.24, flat=True)
s.line('head', 'back', [(4, 0), (4, 5.5), (2.5, 8)], SI2, 0.24, flat=True)
s.line('head', 'back', [(4, 5.5), (5.5, 8)], SI2, 0.24, flat=True)
for side, fx in (('right', lambda x: 8 - x), ('left', lambda x: x)):     # predná hrana steny susedí s tvárou
    s.line('head', side, [(fx(0), 1.2), (fx(2.5), 0.6), (fx(8), 2.2)], SI, 0.24, flat=True)
    s.line('head', side, [(fx(0), 3.2), (fx(1.6), 3.6), (fx(2.6), 6.2), (fx(8), 6.8)], SI2, 0.24, flat=True)
    s.poly('head', side, [(fx(3), 2.4), (fx(7), 3.2), (fx(7), 5.6), (fx(3.6), 5.4)], '#1d1530')
s.fill('body', PL)
s.poly('body', 'front', [(2.5, 0), (5.5, 0), (4.7, 4.6), (4, 5.4), (3.3, 4.6)], K)
for p in ([(1.0, 0), (2.5, 0), (3.3, 4.6), (4, 5.4), (4, 6.2), (2.2, 4.2)],):
    for q in (p, mir(p, 8)):
        s.poly('body', 'front', q, PL3)
        s.poly('jacket', 'front', q, PL3)
for p in ([(2.5, 0), (3.3, 4.6), (4, 5.5)], [(1.0, 0), (2.2, 4.2), (4, 6.3), (4, 9)]):
    for q in (p, mir(p, 8)):
        s.line('body', 'front', q, SI, 0.22, flat=True)
        s.line('jacket', 'front', q, SI, 0.22, flat=True)
s.poly('body', 'front', [(4, 0.5), (4.75, 1.6), (4, 2.9), (3.25, 1.6)], SI, flat=True)
s.poly('body', 'front', [(4, 0.75), (4.5, 1.6), (4, 2.6), (3.5, 1.6)], VI, glow=True)
s.poly('body', 'front', [(4, 0.75), (4.5, 1.6), (4, 1.6)], VIL, glow=True)
for y in (6.4, 7.7):
    s.rect('body', 'front', 4.35, y, 4.85, y + 0.5, SI, flat=True)
    s.rect('jacket', 'front', 4.35, y, 4.85, y + 0.5, SI, flat=True)
s.line('body', 'front', [(4, 6.3), (4, 9)], PL3, 0.2)
for side in ('front', 'back', 'right', 'left'):
    w = s.face('body', side)[2]
    s.rect('body', side, 0, 9.0, w, 9.9, K)
    s.rect('body', side, 0, 9.9, w, 12, PL2)
    s.line('body', side, [(0, 9.0), (w, 9.0)], '#3d2a52', 0.15)
s.rect('body', 'front', 3.35, 8.9, 4.65, 10.0, SI, flat=True)
s.rect('body', 'front', 3.7, 9.2, 4.3, 9.7, K, flat=True)
s.rect('jacket', 'front', 3.35, 8.9, 4.65, 10.0, SI, flat=True)
s.rect('jacket', 'front', 3.7, 9.2, 4.3, 9.7, K, flat=True)
s.line('body', 'back', [(4, 0), (4, 9)], PL3, 0.2)
for q in ([(1.2, 0), (2.6, 3.2), (2.4, 9)], [(6.8, 0), (5.4, 3.2), (5.6, 9)]):
    s.line('body', 'back', q, PL3, 0.2)
for arm, sl in (('rarm', 'rsleeve'), ('larm', 'lsleeve')):
    s.fill(arm, PL)
    for side in ('front', 'back'):
        s.line(arm, side, [(2, 0.4), (2, 6.6)], PL2, 0.2)
    s.band(arm, 6.6, 6.8, VI)
    gloves(s, arm, 7.2, SI)
    s.band(sl, 7.2, 8.0, SI, flat=True)
    s.band(sl, 7.75, 8.0, SI2, flat=True)
    s.fill(arm, PL3, ('top',))
for leg in ('rleg', 'lleg'):
    s.fill(leg, '#241030')
    for side in ('front', 'back'):
        s.line(leg, side, [(2, 0), (2, 7.4)], PL2, 0.3)
        s.line(leg, side, [(0.9, 0), (0.9, 7.4)], '#2c153a', 0.15)
        s.line(leg, side, [(3.1, 0), (3.1, 7.4)], '#2c153a', 0.15)
    boots(s, leg, 7.4, '#3a3446')
s.finish()
save(s.im, 'entity/look/mask.png')
save(s.glow, 'entity/look/mask_glow.png')

# ================================================================ podoba 2: kabát a polmaska
SK, SK2, HA, HA2, HA3, CO, CO2, CR, CR2 = '#e9bb94', '#c9966e', '#100d16', '#1b1428', '#2c2046', '#121019', '#1a1624', '#5a1f96', '#7c38c8'
s = Canvas(64, 64, PLAYER)
s.fill('head', SK)
s.fill('head', HA, ('top', 'back'))
for side, fx in (('right', lambda x: 8 - x), ('left', lambda x: x)):
    s.poly('head', side, [(fx(0), 0), (fx(8), 0), (fx(8), 8), (fx(3.4), 8), (fx(3.2), 5.6), (fx(2.2), 6.4), (fx(1.8), 3.4), (fx(0.8), 4.4), (fx(0), 2.6)], HA)
    s.rect('head', side, min(fx(1.2), fx(2.0)), 4.6, max(fx(1.2), fx(2.0)), 5.8, SK2)
    for k in range(5):
        s.line('head', side, [(fx(2 + k * 1.3), 0.3), (fx(2.6 + k * 1.3), 6.5 - (k % 2))], HA2 if k % 2 else HA3, 0.2)
s.rect('head', 'back', 2.4, 7.3, 5.6, 8, SK2)
for k in range(7):
    s.line('head', 'back', [(0.6 + k * 1.15, 0.2), (0.9 + k * 1.1, 6.8 - (k % 3) * 0.6)], HA2 if k % 2 else HA3, 0.2)
    s.line('head', 'top', [(0.6 + k * 1.15, 0.4), (1.0 + k * 1.05, 7.6)], HA2 if k % 2 else HA3, 0.2)
FRINGE = [(0, 0), (8, 0), (8, 3.4), (7.2, 2.3), (6.5, 3.2), (5.7, 2.0), (4.9, 2.9), (4.1, 1.7), (3.3, 2.8), (2.5, 1.9), (1.6, 3.1), (0.9, 2.2), (0, 3.6)]
s.poly('head', 'front', FRINGE, HA)
for k in range(7):
    s.line('head', 'front', [(0.7 + k * 1.1, 0.2), (0.5 + k * 1.15, 2.0)], HA2 if k % 2 else HA3, 0.2)
s.rect('head', 'front', 0, 3.3, 8, 3.9, SK2)
s.poly('head', 'front', [(0.3, 3.4), (7.7, 3.4), (7.9, 4.3), (6.7, 5.4), (4.9, 5.1), (4, 6.1), (3.1, 5.1), (1.3, 5.4), (0.1, 4.3)], '#0b090f')
s.line('head', 'front', [(0.3, 3.5), (7.7, 3.5)], '#2c2440', 0.2)
s.line('head', 'front', [(4, 3.6), (4, 5.9)], '#1e1830', 0.2)
eyes(s, 'head', [(1.1, 3.9), (3.3, 4.4), (3.1, 4.9), (1.5, 4.8)])
s.line('head', 'front', [(3.2, 7.0), (4.8, 7.0)], '#a8704e', 0.22)
s.line('head', 'front', [(3.6, 7.6), (4.4, 7.6)], SK2, 0.2)
s.fill('head', SK2, ('bottom',))
s.fill('hat', HA, ('top',))                                      # vrchná vrstva: objem vlasov
for k in range(8):
    s.line('hat', 'top', [(0.4 + k * 1.05, 0.2), (0.8 + k * 1.0, 7.8)], HA2 if k % 2 else HA3, 0.22)
s.poly('hat', 'front', [(0, 0), (8, 0), (8, 3.9), (7.3, 2.7), (6.6, 3.6), (5.8, 2.3), (5.0, 3.3), (4.1, 2.0), (3.2, 3.2), (2.4, 2.2), (1.5, 3.5), (0.8, 2.6), (0, 4.0)], HA)
for k in range(7):
    s.line('hat', 'front', [(0.7 + k * 1.1, 0.2), (0.4 + k * 1.15, 2.2)], HA2 if k % 2 else HA3, 0.22)
s.poly('hat', 'back', [(0, 0), (8, 0), (8, 6.4), (7, 7.4), (6, 6.6), (5, 7.6), (4, 6.8), (3, 7.6), (2, 6.6), (1, 7.4), (0, 6.4)], HA)
for k in range(7):
    s.line('hat', 'back', [(0.6 + k * 1.15, 0.2), (0.9 + k * 1.1, 6.2)], HA2 if k % 2 else HA3, 0.22)
for side, fx in (('right', lambda x: 8 - x), ('left', lambda x: x)):
    s.poly('hat', side, [(fx(0), 0), (fx(8), 0), (fx(8), 6.6), (fx(6.6), 7.4), (fx(5.4), 6.4), (fx(4.2), 7.2), (fx(3.2), 5.4), (fx(2.0), 6.0), (fx(1.4), 3.2), (fx(0.6), 4.0), (fx(0), 2.8)], HA)
    for k in range(5):
        s.line('hat', side, [(fx(1.6 + k * 1.4), 0.3), (fx(2.4 + k * 1.3), 5.6)], HA2 if k % 2 else HA3, 0.22)
s.fill('body', CO)
VEST = [(2.2, 0), (5.8, 0), (5.7, 8.7), (4, 10.2), (2.3, 8.7)]
s.poly('body', 'front', VEST, CO2)
s.line('body', 'front', [(2.3, 8.7), (4, 10.2), (5.7, 8.7)], '#2c2538', 0.2)
s.rect('body', 'front', 3.3, 0, 4.7, 0.75, '#f2f0ea', flat=True)
s.rect('body', 'front', 3.9, 0, 4.1, 0.75, CO2, flat=True)
CRAV = [(2.8, 0.6), (5.2, 0.6), (5.0, 3.1), (4, 4.8), (3.0, 3.1)]
s.poly('body', 'front', CRAV, CR)
for q in ([(3.4, 0.8), (3.7, 4.0)], [(4.6, 0.8), (4.3, 4.0)], [(4, 1.2), (4, 4.6)]):
    s.line('body', 'front', q, CR2, 0.2)
for p in ([(4, 1.9), (2.6, 1.0), (2.9, 2.3)],):                    # brošňa: strieborná mora
    for q in (p, mir(p, 8)):
        s.poly('body', 'front', q, SI, flat=True)
s.rect('body', 'front', 3.8, 1.2, 4.2, 2.6, SI2, flat=True)
for y in (5.6, 6.9, 8.1):
    s.rect('body', 'front', 3.75, y, 4.25, y + 0.5, SI, flat=True)
for p in ([(0.9, 0), (2.2, 0), (2.7, 4.4), (2.3, 8.7), (2.6, 12), (0, 12), (0, 0.6)],):
    for q in (p, mir(p, 8)):
        s.poly('jacket', 'front', q, CO)
for p in ([(2.2, 0), (2.7, 4.4), (2.3, 8.7), (2.6, 12)], [(0.9, 0), (1.5, 3.4), (2.7, 4.4)]):
    for q in (p, mir(p, 8)):
        s.line('body', 'front', q, VI, 0.24)
        s.line('jacket', 'front', q, VI, 0.24)
s.line('body', 'back', [(4, 0), (4, 12)], CO2, 0.2)
for q in ([(1.4, 0), (2.4, 4), (2.2, 12)], [(6.6, 0), (5.6, 4), (5.8, 12)]):
    s.line('body', 'back', q, CO2, 0.2)
s.rect('body', 'back', 2.6, 8.4, 5.4, 9.0, CO2)
for x in (3.1, 4.6):
    s.rect('body', 'back', x, 8.5, x + 0.4, 8.9, SI, flat=True)
for arm, sl in (('rarm', 'rsleeve'), ('larm', 'lsleeve')):
    s.fill(arm, CO)
    for side in ('front', 'back'):
        s.line(arm, side, [(2, 0.4), (2, 6.4)], CO2, 0.2)
    s.band(arm, 5.6, 5.85, VI)
    gloves(s, arm, 7.0, VI, CR)
    s.band(sl, 6.6, 7.9, CO)
    s.band(sl, 6.6, 6.85, VI)
    s.band(sl, 7.65, 7.9, VI)
    for side in ('front',):
        s.rect(sl, side, 2.9, 7.0, 3.3, 7.4, SI, flat=True)
    s.fill(arm, CO2, ('top',))
for leg in ('rleg', 'lleg'):
    s.fill(leg, '#0f0d14')
    for side in ('front', 'back'):
        s.line(leg, side, [(2, 0), (2, 7.8)], '#1c1826', 0.25)
    boots(s, leg, 7.8, '#2a2634')
    s.band(leg, 11.4, 12, '#3a3644')
s.finish()
save(s.im, 'entity/look/coat.png')
save(s.glow, 'entity/look/coat_glow.png')

# ================================================================ 3D doplnky (RegaliaModel): 128x128 bodov modelu
R0 = {'yoke': (0, 0, 10, 2, 6), 'collar': (36, 0, 10, 4, 1), 'clasp': (60, 0, 2, 2, 1), 'gem': (68, 0, 2, 3, 1), 'cap_r': (0, 11, 5, 5, 5), 'rim_r': (20, 11, 6, 2, 6),
      'cap_l': (44, 11, 5, 5, 5), 'rim_l': (64, 11, 6, 2, 6), 'cape': (0, 24, 16, 23, 1),
      'skirt_fl': (0, 48, 4, 11, 1), 'skirt_fr': (10, 48, 4, 11, 1), 'skirt_b': (20, 48, 9, 12, 1), 'skirt_sl': (40, 48, 1, 11, 5), 'skirt_sr': (52, 48, 1, 11, 5)}
s = Canvas(128, 128, R0)
for m in ('yoke', 'cap_r', 'cap_l', 'rim_r', 'rim_l', 'collar'):
    s.fill(m, K2)
    hgt = R0[m][3]
    for side in ('front', 'back', 'right', 'left'):
        w = s.face(m, side)[2]
        if m.startswith('rim'):                                   # lem pliec: lomený fialový ornament
            n = max(1, round(w / 3))
            for k in range(n):
                a, b = k * w / n, w / n
                s.line(m, side, [(a, 1.7), (a + b * 0.25, 0.5), (a + b * 0.75, 0.5), (a + b, 1.7)], VI, 0.22)
            s.line(m, side, [(0, hgt - 0.15), (w, hgt - 0.15)], VI, 0.25)
        elif m == 'collar':
            s.line(m, side, [(0, 0.15), (w, 0.15)], VI, 0.25)
            for k in range(int(w) + 1):
                s.line(m, side, [(k + 0.5, 0.4), (k + 0.5, hgt)], '#1f1830', 0.2)
        else:                                                     # riasenie látky šikmo od krku
            for k in range(int(w / 1.25) + 1):
                s.line(m, side, [(k * 1.25, 0), (k * 1.25 + 0.5, hgt)], '#1f1830', 0.2)
    wt, dt = s.face(m, 'top')[2:]
    s.line(m, 'top', [(0.4, 0.4), (wt - 0.4, 0.4), (wt - 0.4, dt - 0.4), (0.4, dt - 0.4), (0.4, 0.4)], '#241a36', 0.25)
    s.fill(m, '#0a080e', ('bottom',))
s.fill('collar', '#2a1038', ('front',))                           # vnútro goliera je slivkové
s.fill('clasp', SI)
s.flat.paste(255, tuple(v * 4 for v in (60, 0, 66, 3)))
s.rect('clasp', 'front', 0.5, 0.5, 1.5, 1.5, K, flat=True)
s.fill('gem', '#5a22c0')
for side in SIDES:
    w, h = s.face('gem', side)[2:]
    s.poly('gem', side, [(0, 0), (w, 0), (w, h), (0, h)], VI, glow=True)
s.poly('gem', 'front', [(1, 0.1), (1.9, 1.3), (1, 2.9), (0.1, 1.3)], VIL, glow=True)
s.poly('gem', 'front', [(1, 0.1), (1.9, 1.3), (1, 1.3)], EYE, glow=True)
s.fill('cape', '#0c0a11')
s.fill('cape', '#160d22', ('front',))                             # rub plášťa (k telu)
for side in ('back', 'front'):
    for k in range(9):
        s.line('cape', side, [(k * 2, 0), (k * 2 + 0.4, 23)], '#14101c' if side == 'back' else '#1e1230', 0.3)
    s.line('cape', side, [(0.3, 0), (0.3, 22.6), (15.7, 22.6), (15.7, 0)], VI, 0.3)
for p in ([(0.3, 19.4), (3.0, 19.4), (4.4, 17.6), (6.4, 17.6), (8, 15.6)], [(1.6, 22.6), (1.6, 20.8), (3.6, 20.8), (5.0, 19.0), (6.8, 19.0), (8, 17.6)]):
    for q in (p, mir(p, 16)):
        s.line('cape', 'back', q, VI, 0.3)
s.poly('cape', 'back', [(8, 19.2), (8.9, 20.4), (8, 21.6), (7.1, 20.4)], VI)
s.poly('cape', 'back', [(8, 19.8), (8.4, 20.4), (8, 21.0), (7.6, 20.4)], '#0c0a11')
for name in ('skirt_fl', 'skirt_fr', 'skirt_b', 'skirt_sl', 'skirt_sr'):
    s.fill(name, PL)
    for side in ('front', 'back', 'right', 'left'):
        w, h = s.face(name, side)[2:]
        for k in range(int(w) + 1):
            s.line(name, side, [(k + 0.5, 0), (k + 0.5, h)], PL2 if k % 2 else PL3, 0.2)
        s.line(name, side, [(0, h - 0.5), (w, h - 0.5)], SI, 0.25, flat=True)
        s.line(name, side, [(0, h - 1.3), (w, h - 1.3)], PL3, 0.2)
s.line('skirt_fl', 'front', [(3.8, 0), (3.8, 10.5)], SI, 0.25, flat=True)
s.line('skirt_fr', 'front', [(0.2, 0), (0.2, 10.5)], SI, 0.25, flat=True)
s.line('skirt_b', 'back', [(4.5, 3), (4.5, 12)], K, 0.3)
s.finish()
save(s.im, 'entity/look/mask_regalia.png')
save(s.glow, 'entity/look/mask_regalia_glow.png')

R1 = {'lock_top': (0, 0, 7, 1, 8), 'lock_crest': (30, 0, 4, 1, 6), 'tuft_f1': (50, 0, 3, 3, 1), 'tuft_f2': (58, 0, 3, 2, 1), 'tuft_f3': (66, 0, 3, 3, 1), 'tuft_b': (74, 0, 8, 6, 1), 'nape': (92, 0, 6, 2, 1),
      'tuft_l': (0, 11, 1, 4, 5), 'tuft_r': (16, 11, 1, 4, 5),
      'visor': (32, 11, 9, 2, 1), 'nose': (52, 11, 2, 1, 1), 'collar_b': (0, 24, 9, 4, 1), 'collar_l': (20, 24, 1, 3, 4), 'collar_r': (30, 24, 1, 3, 4), 'jabot': (40, 24, 3, 4, 1),
      'brooch': (48, 24, 4, 1, 1), 'skirt_fl': (0, 48, 4, 13, 1), 'skirt_fr': (10, 48, 4, 13, 1), 'skirt_b': (20, 48, 9, 13, 1), 'skirt_sl': (40, 48, 1, 13, 5), 'skirt_sr': (52, 48, 1, 13, 5)}
s = Canvas(128, 128, R1)
for name in ('lock_top', 'lock_crest', 'tuft_f1', 'tuft_f2', 'tuft_f3', 'tuft_b', 'nape', 'tuft_l', 'tuft_r'):
    s.fill(name, HA)
    for side in SIDES:
        w, h = s.face(name, side)[2:]
        vertical = side not in ('top', 'bottom')
        for k in range(int(w / 0.9) + 1):
            s.line(name, side, [(k * 0.9 + 0.3, 0), (k * 0.9 + 0.6, h)], HA2 if k % 2 else HA3, 0.2)
        if vertical and h >= 3:                                   # roztrapkaný spodný okraj
            for k in range(int(w)):
                if k % 2:
                    s.clear(name, side, k, h - 1 - (k % 3) * 0.5, k + 0.5, h)
s.fill('visor', '#0b090f')
s.fill('nose', '#0b090f')
s.line('visor', 'front', [(0, 0.15), (9, 0.15)], '#2c2440', 0.2)
for p in ([(1.2, 0.6), (3.5, 1.1), (3.3, 1.6), (1.6, 1.5)],):
    for q in (p, mir(p, 9)):
        s.poly('visor', 'front', q, VI, glow=True)
        s.poly('visor', 'front', [(x * 0.6 + (2.4 if q is p else 6.6) * 0.4, y * 0.6 + 0.5) for x, y in q], EYE, glow=True)
for name in ('collar_b', 'collar_l', 'collar_r'):
    s.fill(name, CO)
    for side in SIDES:
        w, h = s.face(name, side)[2:]
        s.line(name, side, [(0, 0.15), (w, 0.15)], VI, 0.25)
s.fill('collar_b', CR, ('front',))
s.fill('collar_l', CR, ('left',))
s.fill('collar_r', CR, ('right',))
s.fill('jabot', CR)
for q in ([(0.7, 0), (1.0, 3.6)], [(2.3, 0), (2.0, 3.6)], [(1.5, 0.4), (1.5, 4)]):
    s.line('jabot', 'front', q, CR2, 0.2)
s.clear('jabot', 'front', 0, 3, 0.8, 4)
s.clear('jabot', 'front', 2.2, 3, 3, 4)
s.fill('brooch', SI)
s.flat.paste(255, tuple(v * 4 for v in (48, 24, 58, 26)))
s.clear('brooch', 'front', 0, 0.6, 1.2, 1)
s.clear('brooch', 'front', 2.8, 0.6, 4, 1)
s.rect('brooch', 'front', 1.7, 0, 2.3, 1, SI2, flat=True)
for name in ('skirt_fl', 'skirt_fr', 'skirt_b', 'skirt_sl', 'skirt_sr'):
    s.fill(name, CO)
    for side in ('front', 'back', 'right', 'left'):
        w, h = s.face(name, side)[2:]
        for k in range(int(w) + 1):
            s.line(name, side, [(k + 0.5, 0), (k + 0.5, h)], CO2, 0.2)
        s.line(name, side, [(0, h - 0.3), (w, h - 0.3)], VI, 0.25)
s.fill('skirt_fl', CR, ('back',))                                 # fialová podšívka
s.fill('skirt_fr', CR, ('back',))
s.fill('skirt_b', CR, ('front',))
s.fill('skirt_sl', CR, ('left',))
s.fill('skirt_sr', CR, ('right',))
s.line('skirt_fl', 'front', [(3.8, 0), (3.8, 13)], VI, 0.25)
s.line('skirt_fr', 'front', [(0.2, 0), (0.2, 13)], VI, 0.25)
s.rect('skirt_fl', 'left', 0, 0, 1, 13, CR)
s.rect('skirt_fr', 'right', 0, 0, 1, 13, CR)
s.line('skirt_b', 'back', [(4.5, 4), (4.5, 13)], '#08070b', 0.3)
s.finish()
save(s.im, 'entity/look/coat_regalia.png')
save(s.glow, 'entity/look/coat_regalia_glow.png')

# ================================================================ palica: textúra 3D modelu (32x32) a plochá ikona do inventára
im = Image.new('RGBA', (32, 32))
d = ImageDraw.Draw(im)
for y in range(32):                                               # lak: 0..4
    for x in range(4):
        c = mix('#0b090f', '#3a2458', (0.9 if x == 1 else 0.25 if x == 2 else 0) * (0.6 + 0.4 * math.sin(y * 0.7)))
        im.putpixel((x, y), c)
for y in range(8):                                                # striebro: 4..12 x 0..8
    for x in range(8):
        im.putpixel((4 + x, y), mix('#7d7a8c', '#f0eef8', max(0, 1 - abs(x - 2.5) / 3.0) * (0.75 + 0.25 * rnd(x, y, 5))))
d.line((4, 7, 11, 7), fill=hx('#4a4856'))
for y in range(16):                                               # kryštál: 12..28 x 0..16
    for x in range(16):
        t = (x + (15 - y)) / 30.0
        c = mix('#3a0f9c', '#c9a2ff', t ** 1.6)
        if x == y or x == 15 - y:
            c = mix(c, '#ffffff', 0.55)
        if x in (0, 15) or y in (0, 15):
            c = mix(c, '#2a0a70', 0.5)
        im.putpixel((12 + x, y), c)
wg = wing('moth', SILVER, 14, 16)
im.paste(wg, (12, 16))
save(im, 'item/cane_model.png')

icon = Image.new('RGBA', (32, 32))
d = ImageDraw.Draw(icon)
for i in range(21):                                               # driek zľava dole doprava hore
    x, y = 4 + i, 28 - i
    for dx, c in ((-1, '#0b090f'), (0, '#3a2458' if i % 5 else '#5a3a88'), (1, '#16121e')):
        icon.putpixel((x + dx, y), hx(c))
    icon.putpixel((x, y + 1), hx('#0b090f'))
d.rectangle((2, 28, 4, 30), fill=hx('#a9a7b8'))
icon.putpixel((2, 30), hx('#6e6c7c'))
d.polygon([(22, 10), (25, 7), (27, 9), (24, 12)], fill=hx('#cfccdc'))
d.line((22, 10, 24, 12), fill=hx('#6e6c7c'))
d.polygon([(26, 1), (30, 3), (31, 7), (27, 8), (24, 6)], fill=hx('#7a34ee'))
d.polygon([(26, 1), (30, 3), (27, 5)], fill=hx('#c9a2ff'))
d.polygon([(27, 5), (31, 7), (27, 8)], fill=hx('#4a14b0'))
d.point((27, 3), fill=hx('#ffffff'))
for pts in ([(23, 8), (18, 4), (17, 8), (20, 10)], [(26, 11), (30, 15), (26, 16), (24, 13)]):
    d.polygon(pts, fill=hx('#a9a7b8'))
    d.line(pts + [pts[0]], fill=hx('#55535f'))
save(icon, 'item/cane.png')

# ================================================================ prehľad
if os.environ.get('PREVIEW'):
    def view(path, back=False):
        t = Image.open(OUT + path).convert('RGBA')
        S = t.width // 64
        v = Image.new('RGBA', (16 * S, 32 * S), (70, 70, 84, 255))
        cv = Canvas(64, 64, PLAYER, S)
        for base, over, x, y in (('head', 'hat', 4, 0), ('body', 'jacket', 4, 8), ('rarm', 'rsleeve', 0, 8), ('larm', 'lsleeve', 12, 8), ('rleg', 'rpants', 4, 20), ('lleg', 'lpants', 8, 20)):
            for p in (base, over):
                fx, fy, w, h = cv.face(p, 'back' if back else 'front')
                v.alpha_composite(t.crop((fx * S, fy * S, (fx + w) * S, (fy + h) * S)), ((16 - x - w if back else x) * S, y * S))
        return v.resize((16 * S * 2, 32 * S * 2), Image.NEAREST)
    sh = Image.new('RGBA', (1500, 560), (70, 70, 84, 255))
    for i, (n, b) in enumerate((('mask', False), ('mask', True), ('coat', False), ('coat', True))):
        sh.alpha_composite(view(f'entity/look/{n}.png', b), (10 + i * 138, 10))
    for i, n in enumerate(('moth', 'butterfly', 'moth_wild', 'butterfly_wild')):
        sh.alpha_composite(Image.open(OUT + f'entity/insect/{n}.png').crop((32, 64, 60, 96)).resize((112, 128), Image.NEAREST), (570 + i * 120, 10))
    for i, n in enumerate(('particle/swarm_moth', 'particle/swarm_butterfly', 'particle/fx_glow', 'particle/fx_spark', 'particle/fx_veil', 'item/cane', 'item/cane_model')):
        sh.alpha_composite(Image.open(OUT + n + '.png').convert('RGBA').resize((128, 128), Image.NEAREST), (570 + i * 132, 150))
    sh.alpha_composite(Image.open(OUT + 'particle/fx_rune.png').resize((256, 256)), (570, 290))
    sh.alpha_composite(Image.open(OUT + 'entity/look/mask_regalia.png').resize((256, 256)), (840, 290))
    sh.alpha_composite(Image.open(OUT + 'entity/look/coat_regalia.png').resize((256, 256)), (1110, 290))
    sh.save(os.environ['PREVIEW'])
