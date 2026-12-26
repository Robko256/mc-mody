"""Znaky vojakov Nekromanta: svietiace vrstvy vanilla nemŕtvych. Duša je model z kociek (arts/client/SoulModel).
Svietiaca vrstva má dvojnásobnú hustotu a rovnaké rozloženie ako vanilla textúra danej bytosti; nič z vanilla sa nekopíruje.
Spustenie z koreňa repozitára: python3 tools/art/elite/souls.py"""
from PIL import Image, ImageDraw
import json, math, os

A = 'elite/src/main/resources/assets/realms_elite/'
TONES = {'karmin': ((255, 46, 78), (255, 168, 178), (128, 8, 32)), 'tyrkys': ((30, 224, 206), (196, 255, 248), (4, 92, 98))}


def save(im, p):
    os.makedirs(os.path.dirname(A + p), exist_ok=True)
    im.save(A + p)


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
