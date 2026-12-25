"""Duše a znaky vojakov Nekromanta: plamene s tvárou (častice), kruh vzkriesenia a svietiace vrstvy vanilla nemŕtvych.
Svietiaca vrstva má dvojnásobnú hustotu a rovnaké rozloženie ako vanilla textúra danej bytosti; nič z vanilla sa nekopíruje.
Spustenie z koreňa repozitára: python3 tools/art/elite/souls.py"""
from PIL import Image, ImageDraw
import json, math, os

A = 'elite/src/main/resources/assets/realms_elite/'
TONES = {'karmin': ((255, 46, 78), (255, 168, 178), (128, 8, 32)), 'tyrkys': ((30, 224, 206), (196, 255, 248), (4, 92, 98))}


def save(im, p):
    os.makedirs(os.path.dirname(A + p), exist_ok=True)
    im.save(A + p)


# ---------------------------------------------------------------- duša: 4 obrázky plameňa, farbu dá hra
def soul(frame):
    im = Image.new('RGBA', (32, 32))
    px = im.load()
    for y in range(32):
        t = y / 31
        # Kvapkovitý plameň: hore úzky jazyk, ktorý sa vlní, dole okrúhla hlava, celkom dole roztrhnutý lem.
        w = 9.2 * math.sin(min(1, max(0, (t - 0.06) / 0.62)) * math.pi / 2) ** 1.7 if t < 0.68 else 9.2 * math.sqrt(max(0, 1 - ((t - 0.68) / 0.34) ** 2))
        sway = math.sin(frame * math.pi / 2 + t * 5.0) * 3.4 * (1 - t) ** 1.2
        for x in range(32):
            d = abs(x - 15.5 - sway) / max(w, 0.01)
            if w < 0.6 or d > 1:
                continue
            v = 255 if d < 0.5 else 214 if d < 0.74 else 156
            a = 235 if d < 0.74 else 170
            if t < 0.3:
                a = int(a * (0.45 + t * 1.8))
            px[x, y] = (v, v, v, a)
    # Tvár: dve šikmé očné jamy a ústa, tmavé, aby dušu bolo spoznať aj z diaľky.
    d = ImageDraw.Draw(im)
    s = round(math.sin(frame * math.pi / 2 + 3.3) * 0.6)
    ink = (26, 20, 30, 240)
    for ex, dr in ((11, 1), (18, -1)):
        d.rectangle([ex + s, 18, ex + 2 + s, 21], fill=ink)
        d.point([(ex + s + (2 if dr > 0 else 0), 17)], fill=ink)
        d.point([(ex + 1 + s, 22)], fill=ink)
    d.rectangle([14 + s, 24, 17 + s, 26 + (frame % 2)], fill=ink)
    # Samostatné iskry, ktoré sa odtŕhajú z jazyka.
    for k in range(3):
        y = (3 + k * 5 - frame * 2) % 14
        x = 15 + round(math.sin(frame + k * 2.1) * 5)
        px[x, y] = (255, 255, 255, 190)
    return im


def ring():
    """Kruh vzkriesenia: dvojitá obruč, sedem kostí a znaky medzi nimi."""
    n = 64
    im = Image.new('RGBA', (n, n))
    px = im.load()
    c = (n - 1) / 2
    for y in range(n):
        for x in range(n):
            r, a = math.hypot(x - c, y - c), math.atan2(y - c, x - c)
            if 29.6 < r < 31.2 or 21 < r < 22:
                px[x, y] = (255, 255, 255, 235)
            elif 22 <= r <= 29.6:
                k = (a / (2 * math.pi) * 14) % 2
                if k < 0.9 and 25 < r < 26.8:
                    px[x, y] = (255, 255, 255, 220)
                elif (0.02 < k < 0.2 or 0.7 < k < 0.88) and 23.7 < r < 28:
                    px[x, y] = (255, 255, 255, 220)
                elif 1.35 < k < 1.55 and 23.5 < r < 28.3 or 1.2 < k < 1.72 and 26.6 < r < 27.7:
                    px[x, y] = (255, 255, 255, 190)
            elif r < 21:
                # Sedemcípa hviezda z tenkých čiar.
                for i in range(7):
                    a0, a1 = 2 * math.pi * i / 7, 2 * math.pi * ((i + 3) % 7) / 7
                    x0, y0, x1, y1 = math.cos(a0) * 21, math.sin(a0) * 21, math.cos(a1) * 21, math.sin(a1) * 21
                    if abs((x1 - x0) * (y0 - y + c) - (x0 - x + c) * (y1 - y0)) / math.hypot(x1 - x0, y1 - y0) < 0.55:
                        px[x, y] = (255, 255, 255, 150)
    return im


# ---------------------------------------------------------------- svietiace vrstvy vojakov
class Glow:
    def __init__(self, w, h, tone):
        self.im = Image.new('RGBA', (w * 2, h * 2), (0, 0, 0, 0))
        self.mid, self.hi, self.low = TONES[tone]

    def dot(self, x, y, k, w=1, h=1):
        """Poloha v bodoch vanilla textúry, krok 0.5."""
        c = {'m': self.mid, 'h': self.hi, 'l': self.low}[k]
        for j in range(round(h * 2)):
            for i in range(round(w * 2)):
                self.im.putpixel((round(x * 2) + i, round(y * 2) + j), c + (255,))

    def rows(self, x, y, rows):
        for j, r in enumerate(rows):
            for i, k in enumerate(r):
                if k != '.':
                    self.dot(x + i / 2, y + j / 2, k, 0.5, 0.5)

    def eye(self, x, y):
        self.rows(x - 0.5, y - 0.5, ['.mmmm.', 'mhhhhm', 'mhhhhm', '.lmml.'])


# Znak Kosy: rukoväť a čepeľ, pod ňou kvapka duše.
MARK = ['...mmmmm.', '..mhhhhhm', '.mhm...mh', 'mhm.....m', 'mm..m....', 'm..mh....', '..mhm....', '.mhm..m..', 'mhm..mhm.', 'mm...mhm.', '......m..']
# Duša v hrudnom koši kostlivca.
HEART = ['....m....', '...mm....', '...mhm...', '..mhhm...', '..mhhhm..', '.mhhhhm..', '.mhlhlhm.', '.mhhhhhm.', '..mhlhm..', '...mmm...', '....l....']


def humanoid(tone, h, bones):
    g = Glow(64, h, tone)
    g.eye(9, 12)
    g.eye(13, 12)
    g.rows(21.5, 21.5, HEART if bones else MARK)
    if bones:
        # Žiara duše na chrbtici zozadu.
        for i in range(5):
            g.dot(35.5, 21 + i * 2, 'm' if i % 2 else 'l', 1, 0.5)
    else:
        # Obruč na oboch predlaktiach a puklina na lebke nad okom.
        g.dot(40, 28, 'm', 16, 0.5)
        g.dot(40, 29, 'l', 16, 0.5)
        if h == 64:
            g.dot(32, 60, 'm', 16, 0.5)
            g.dot(32, 61, 'l', 16, 0.5)
    g.rows(12.5, 8, ['..m', '.m.', '.mm', '..m', '.m.', 'm..'])
    return g.im


def horse(tone):
    g = Glow(64, 64, tone)
    for x in (3, 15):
        g.rows(x - 0.5, 20.5, ['.mmmm.', 'mhhhhm', 'mhhhhm', '.lmml.'])
    # Žiarivé kopytá a chrbtica.
    for x in range(48, 64):
        g.dot(x, 35, 'm' if x % 2 else 'l', 1, 0.5)
        g.dot(x, 34 + (x * 7 % 3) * 0.5, 'l', 0.5, 0.5)
    return g.im


def phantom(tone):
    g = Glow(64, 64, tone)
    for x in (5, 10):
        g.dot(x, 6, 'h', 2, 1)
        g.dot(x, 7, 'm', 2, 0.5)
    for i in range(9):
        g.dot(11, 8 + i, 'm' if i % 2 else 'h', 1, 0.5)
    return g.im


for i in range(4):
    save(soul(i), f'textures/particle/soul_{i}.png')
save(ring(), 'textures/particle/soul_ring.png')
json.dump({'textures': [f'realms_elite:soul_{i}' for i in range(4)] + ['realms_elite:fx_glow', 'realms_elite:fx_spark', 'realms_elite:soul_ring']}, open(A + 'particles/soul.json', 'w'))
for tone in TONES:
    for name, im in (('zombie', humanoid(tone, 64, False)), ('drowned', humanoid(tone, 64, False)), ('skeleton', humanoid(tone, 32, True)), ('wither_skeleton', humanoid(tone, 32, True)),
                     ('skeleton_horse', horse(tone)), ('phantom', phantom(tone))):
        save(im, f'textures/entity/army/{name}_{tone}.png')


# ---------------------------------------------------------------- definícia predmetu Kosa
def model(p):
    return {'type': 'minecraft:model', 'model': 'realms_elite:item/' + p}


def tinted(make):
    return {'type': 'minecraft:select', 'property': 'minecraft:custom_model_data', 'cases': [{'when': 'tyrkys', 'model': make('tyrkys')}], 'fallback': make('karmin')}


def held(c):
    cage = {'type': 'minecraft:range_dispatch', 'property': 'minecraft:custom_model_data',
            'entries': [{'threshold': n, 'model': model(f'scythe_{c}_soul_{n}')} for n in (1, 2, 3)], 'fallback': {'type': 'minecraft:empty'}}
    return {'type': 'minecraft:composite', 'models': [model(f'scythe_{c}'), cage]}


json.dump({'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context',
                     'cases': [{'when': ['gui', 'ground', 'fixed', 'on_shelf'], 'model': tinted(lambda c: model(f'scythe_{c}_icon'))}], 'fallback': tinted(held)}},
          open(A + 'items/scythe.json', 'w'))
