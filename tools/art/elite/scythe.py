"""Kosa smrti (Signature): zdroj geometrie, textúr, ikony a .bbmodel.

Tvar je mriežka bodov (rovnaká ako v schválenom koncepte): stočená násada s kosteným chrbtom, klietka na duše, kovaná
polmesačná čepeľ so žiariacou drážkou, ostne a protizobák. Mriežka sa rozloží na čo najmenej kvádrov a každá viditeľná
stena dostane vlastné miesto v textúre 256 × 64, takže jeden bod mriežky = jeden bod textúry.
Spustenie z koreňa repozitára: python3 tools/art/elite/scythe.py
Výstup: models/item/scythe_{karmin,tyrkys}.json, scythe_soul_{1..3}_*.json, textures/item/scythe*.png, art/elite/scythe.bbmodel."""
import base64
import io
import json
import math
import os
import uuid

import numpy as np
from PIL import Image

RES = 'elite/src/main/resources/assets/realms_elite'
UNIT = 0.355                     # veľkosť bodu mriežky v jednotkách modelu
SIZE, HIGH = 256, 64
COLORS = {'karmin': {'g': '#ff3344', 'g2': '#ffb0a6', 'd': '#7d0f1e'}, 'tyrkys': {'g': '#2fe0dc', 'g2': '#c8fffa', 'd': '#0d5a66'}}
IL, IR, ID = '#9aa0b2', '#5d6170', '#2f313c'
BO, BD = '#d8cdb4', '#a3957a'


class Grid(dict):
    """(x, y, z) -> (farba, svieti)"""

    def put(self, x, y, z, c, glow=False):
        self[(round(x), round(y), round(z))] = (c, glow)


def scythe():
    g = Grid()

    def sx(y): return round(math.sin(y / 104 * math.pi * 1.7) * 2.4)

    for y in range(100):
        x = sx(y)
        for a in range(-1, 2):
            for c in range(-1, 2):
                if abs(a) + abs(c) < 2:
                    g.put(x + a, y, c, '#5b3a2c' if (y + a + c + 99) % 7 < 2 and 24 < y < 58 else '#2e2630' if a < 0 or c > 0 else '#1c171f')
        if any(k <= y < k + 3 for k in (6, 22, 60)):
            for a in range(-2, 3):
                for c in range(-2, 3):
                    if abs(a) + abs(c) < 4:
                        g.put(x + a, y, c, IL if y % 3 == 1 else IR)
        if 62 < y < 92:
            k = (y - 63) % 6
            if k < 4:
                for a in range(-2, 3):
                    for c in range(-2, 3):
                        if abs(a) + abs(c) < (4 if k in (1, 2) else 3):
                            g.put(x + a, y, c, BD if k == 0 else BO)
            if k == 2:
                g.put(x - 3, y, 0, BO)
                g.put(x - 4, y + 1, 0, BO)
                g.put(x - 5, y + 2, 0, BD)
                g.put(x, y, 3, BO)
                g.put(x, y, -3, BO)
    for y in range(-9, 0):
        w = 2 if y > -3 else 1 if y > -6 else 0
        for a in range(-w, w + 1):
            for c in range(-w, w + 1):
                if abs(a) + abs(c) <= w:
                    g.put(a, y, c, IL if a < 0 else IR)
    hx = sx(99)

    def bez(p, t): return [(1 - t) ** 3 * p[0][i] + 3 * (1 - t) ** 2 * t * p[1][i] + 3 * (1 - t) * t * t * p[2][i] + t ** 3 * p[3][i] for i in (0, 1)]

    up = [[hx - 2, 111], [hx + 26, 124], [hx + 58, 112], [hx + 72, 66]]
    lo = [[hx - 2, 95], [hx + 24, 107], [hx + 50, 98], [hx + 72, 66]]
    cell = {}
    for i in range(901):
        t = i / 900
        u, l = bez(up, t), bez(lo, t)
        for k in range(61):
            v = k / 60
            at = (round(l[0] + (u[0] - l[0]) * v), round(l[1] + (u[1] - l[1]) * v))
            o = cell.setdefault(at, [0, 0, 0])
            o[0] += t
            o[1] += v
            o[2] += 1
    for (x, y), (t, v, n) in cell.items():
        t /= n
        v /= n
        if v < .13:
            c, h = '#e4e8f2', 0
        elif v < .3:
            c, h = '#9aa1b3', 0
        elif v < .4 and t < .86:
            g.put(x, y, 0, ID)
            g.put(x, y, 1, 'g', True)
            g.put(x, y, -1, 'g', True)
            continue
        elif v < .78:
            c = '#6b7080' if round(t * 34) % 5 == 0 and v > .5 else '#5a5e6c' if v < .5 else '#3b3e49'
            h = 1
        else:
            c, h = ('#6b7080' if v > .92 else '#23242c'), (1 if t > .8 else 2)
        for z in range(-h, h + 1):
            g.put(x, y, z, c)
    for t in (.16, .3, .44, .58, .71):
        u, n = bez(up, t), round(9 - t * 4)
        for i in range(-2, n):
            for a in range(int((n - i) / 1.8) + 1):
                for z in (-1, 0, 1):
                    if z == 0 or i < n / 2:
                        g.put(u[0] + a - i * .4, u[1] + i, z, IL if i > n - 3 else '#2d2f39')
    for i in range(24):
        y, w, d = 106 - round(i * i * .022) + round(i * .35), max(0, round(4 - i * .18)), 2 if i < 9 else 1 if i < 17 else 0
        for a in range(-w, w + 1):
            for z in range(-d, d + 1):
                g.put(hx - 5 - i, y + a, z, '#aab0c0' if a == -w else '#23242c' if a == w else '#4a4d58')
    # Klietka na duše: dva kruhy a mreže, vnútro prázdne.
    for a in range(-4, 5):
        for b in range(-5, 6):
            for c in range(-5, 6):
                g.pop((hx + a, 103 + b, c), None)
                q = math.hypot(b, c)
                if (q < 5.6 and abs(a) == 4) or (max(abs(b), abs(c)) == 5 and (abs(a) == 4 or abs(b) == abs(c) or (b == 0 and abs(c) == 5))):
                    g.put(hx + a, 103 + b, c, IL if abs(a) == 4 and max(abs(b), abs(c)) == 5 else IR)
    for y in range(92, 98):
        for a in range(-4, 5):
            for c in range(-3, 4):
                if abs(a) + abs(c) < 6:
                    g.put(hx + a, y, c, IL if y in (92, 97) else ID)
    # Uhlík na dne klietky tlie vždy, aj keď je prázdna.
    for a in range(-1, 2):
        for c in range(-1, 2):
            g.put(hx + a, 99, c, 'd', True)
    return g, hx


def soul(hx, n):
    """n-tá duša v klietke: plamienok s bielym jadrom."""
    g = Grid()
    x, y = [(-2, 101), (2, 101), (0, 105)][n]
    for dy in range(4):
        w = [1, 1, 1, 0][dy]
        for a in range(-w, w + 1):
            for c in range(-w, w + 1):
                if abs(a) + abs(c) <= w:
                    g.put(hx + x + a, y + dy, c, 'g2' if a == 0 and dy in (1, 2) else 'g', True)
    return g


def boxes(cells):
    """Rozklad množiny bodov na kvádre: vždy najväčší rast z prvého voľného bodu, najprv najdlhšia os."""
    left, out = set(cells), []
    while left:
        best = None
        x, y, z = min(left, key=lambda p: (p[2], p[1], p[0]))
        for order in ((0, 1, 2), (1, 0, 2), (2, 0, 1), (0, 2, 1), (1, 2, 0), (2, 1, 0)):
            lo, hi = [x, y, z], [x + 1, y + 1, z + 1]
            for ax in order:
                while True:
                    r = [range(lo[i], hi[i]) for i in range(3)]
                    r[ax] = range(hi[ax], hi[ax] + 1)
                    if all((i, j, k) in left for i in r[0] for j in r[1] for k in r[2]):
                        hi[ax] += 1
                    else:
                        break
            vol = math.prod(hi[i] - lo[i] for i in range(3))
            if best is None or vol > best[0]:
                best = (vol, tuple(lo), tuple(hi))
        _, lo, hi = best
        left -= {(i, j, k) for i in range(lo[0], hi[0]) for j in range(lo[1], hi[1]) for k in range(lo[2], hi[2])}
        out.append((lo, hi))
    return out


DIR = {'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}


def texels(face, lo, hi):
    """Body steny po riadkoch tak, ako ich hra číta z textúry."""
    X, Y, Z = (range(lo[i], hi[i]) for i in range(3))
    top = list(reversed(Y))
    return {'north': [[(x, y, lo[2]) for x in reversed(X)] for y in top], 'south': [[(x, y, hi[2] - 1) for x in X] for y in top],
            'east': [[(hi[0] - 1, y, z) for z in reversed(Z)] for y in top], 'west': [[(lo[0], y, z) for z in Z] for y in top],
            'up': [[(x, hi[1] - 1, z) for x in X] for z in Z], 'down': [[(x, lo[1], z) for x in X] for z in reversed(Z)]}[face]


def shade(g, p, face):
    """Tieň v kútoch a jemná hrana: ručne riadené, žiadny šum."""
    n = DIR[face]
    solid = near = 0
    for ax in range(3):
        if n[ax]:
            continue
        for s in (-1, 1):
            d = [0, 0, 0]
            d[ax] = s
            q = tuple(p[i] + n[i] + d[i] for i in range(3))
            solid += q in g
            near += tuple(p[i] + d[i] for i in range(3)) not in g
    return (1 - .13 * solid) * (1.12 if near and not solid and face in ('up', 'south', 'north') else 1)


class Atlas:
    def __init__(self):
        self.tiles, self.x, self.y, self.row = [], 0, 0, 0

    def add(self, rows):
        h, w = len(rows), len(rows[0])
        if self.x + w > SIZE:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        at = (self.x, self.y)
        assert self.y + h <= HIGH, 'textúra je plná'
        self.x += w
        self.row = max(self.row, h)
        self.tiles.append((at, rows))
        return at, w, h

    def paint(self, pal):
        img = Image.new('RGBA', (SIZE, HIGH))
        px = img.load()
        for (x0, y0), rows in self.tiles:
            for j, row in enumerate(rows):
                for i, (c, k) in enumerate(row):
                    c = pal.get(c, c)
                    px[x0 + i, y0 + j] = tuple(min(255, round(int(c[a:a + 2], 16) * k)) for a in (1, 3, 5)) + (255,)
        return img


def build(g, atlas, world, offset):
    els = []
    for glow in (False, True):
        for lo, hi in boxes([p for p, v in g.items() if v[1] == glow]):
            faces = {}
            for f, n in DIR.items():
                rows = texels(f, lo, hi)
                if all(tuple(p[i] + n[i] for i in range(3)) in world for r in rows for p in r):
                    continue
                faces[f] = [[(g[p][0], 1 if glow else shade(world, p, f)) for p in r] for r in rows]
            if faces:
                els.append((lo, hi, glow, faces))
    # Najvyššie steny prvé: riadky textúry sa zaplnia bez dier.
    todo = sorted(((len(r), i, f) for i, e in enumerate(els) for f, r in e[3].items()), reverse=True)
    uv = {}
    for _, i, f in todo:
        (x, y), w, h = atlas.add(els[i][3][f])
        uv[i, f] = [round(v * 16 / n, 5) for v, n in ((x, SIZE), (y, HIGH), (x + w, SIZE), (y + h, HIGH))]
    out = []
    for i, (lo, hi, glow, faces) in enumerate(els):
        e = {'from': [round(lo[k] * UNIT + offset[k], 4) for k in range(3)], 'to': [round(hi[k] * UNIT + offset[k], 4) for k in range(3)],
             'faces': {f: {'uv': uv[i, f], 'texture': '#0'} for f in faces}}
        if glow:
            e.update(shade=False, light_emission=15)
        out.append(e)
    return out


def icon(g, pal):
    """Ikona 32 × 32: bočný pohľad zrkadlovo otočený, aby násada stúpala doprava ako pri iných zbraniach; tmavý obrys."""
    S = 32
    front = {}
    for (x, y, z), v in g.items():
        if (x, y) not in front or front[x, y][0] < z:
            front[x, y] = (z, v)
    ca, sa = math.cos(math.radians(38)), math.sin(math.radians(38))
    pts = {(-x * ca + y * sa, x * sa + y * ca): v[1] for (x, y), v in front.items()}
    x0, x1, y0, y1 = min(p[0] for p in pts), max(p[0] for p in pts), min(p[1] for p in pts), max(p[1] for p in pts)
    k = max(x1 - x0, y1 - y0) / (S - 2.6)
    votes = {}
    for (u, v), (c, glow) in pts.items():
        at = (int((u - (x0 + x1) / 2) / k + S / 2), int(S / 2 - (v - (y0 + y1) / 2) / k))
        cell = votes.setdefault(at, {})
        cell[c] = cell.get(c, 0) + (3 if glow else 1.6 if c in ('#e4e8f2', BO) else 1)
    img = np.zeros((S, S, 4), np.uint8)
    for (i, j), cell in votes.items():
        if sum(cell.values()) >= k * k * .34:
            c = max(cell, key=cell.get)
            c = pal.get(c, c)
            img[j, i] = [min(255, int(int(c[a:a + 2], 16) * 1.15)) for a in (1, 3, 5)] + [255]
    solid = np.pad(img[..., 3] > 0, 1)
    edge = (np.roll(solid, 1, 0) | np.roll(solid, -1, 0) | np.roll(solid, 1, 1) | np.roll(solid, -1, 1)) & ~solid
    img[edge[1:-1, 1:-1]] = [0x12, 0x0d, 0x16, 255]
    return Image.fromarray(img)


def main():
    g, hx = scythe()
    xs, ys = [p[0] for p in g], [p[1] for p in g]
    # Úchop (y = 46) je v strede výšky; os násady je na x = 6, aby sa celá čepeľ zmestila do rozsahu modelu.
    offset = (6 - UNIT / 2, round(32 - (max(ys) + 1) * UNIT - .1, 3), 8 - UNIT / 2)
    assert min(ys) * UNIT + offset[1] >= -16 and max(xs) * UNIT + offset[0] < 32, 'model presahuje povolený rozsah'
    atlas = Atlas()
    base = build(g, atlas, g, offset)
    souls = [build(s, atlas, s, offset) for s in (soul(hx, n) for n in range(3))]
    third = {'rotation': [0, -90, 0], 'translation': [0, 1.5, 1], 'scale': [1.12, 1.12, 1.12]}
    first = {'rotation': [4, -82, 14], 'translation': [2.2, 1.5, -2], 'scale': [.78, .78, .78]}
    show = {'thirdperson_righthand': third, 'thirdperson_lefthand': third, 'firstperson_righthand': first, 'firstperson_lefthand': first,
            'ground': {'translation': [0, 6, 0], 'scale': [.6, .6, .6]}, 'fixed': {'rotation': [0, 180, 0], 'scale': [.62, .62, .62]},
            'head': {'translation': [0, 12, 0]}}
    os.makedirs(f'{RES}/models/item', exist_ok=True)
    for name, pal in COLORS.items():
        tex = f'realms_elite:item/scythe_{name}'
        atlas.paint(pal).save(f'{RES}/textures/item/scythe_{name}.png')
        icon(g, pal).save(f'{RES}/textures/item/scythe_{name}_icon.png')
        head = {'credit': 'REALMS Elite, vlastný model (tools/art/elite/scythe.py)', 'textures': {'0': tex, 'particle': tex}, 'display': show}
        json.dump({**head, 'elements': base}, open(f'{RES}/models/item/scythe_{name}.json', 'w'), separators=(',', ':'))
        for n, s in enumerate(souls):
            json.dump({**head, 'elements': s}, open(f'{RES}/models/item/scythe_{name}_soul_{n + 1}.json', 'w'), separators=(',', ':'))
        json.dump({'parent': 'minecraft:item/generated', 'textures': {'layer0': tex + '_icon'}}, open(f'{RES}/models/item/scythe_{name}_icon.json', 'w'))
    bbmodel(base, souls, atlas)
    print(len(base), 'kvádrov,', sum(len(e['faces']) for e in base), 'stien, textúra zaplnená po riadok', atlas.y + atlas.row)


def bbmodel(base, souls, atlas):
    """Editovateľný zdroj pre Blockbench s vloženými textúrami oboch farieb."""
    ns = uuid.UUID('7a2f7c1e-0000-4000-8000-000000000000')
    tex = []
    for i, (name, pal) in enumerate(COLORS.items()):
        buf = io.BytesIO()
        atlas.paint(pal).save(buf, 'PNG')
        tex.append({'name': f'scythe_{name}.png', 'folder': 'item', 'namespace': 'realms_elite', 'id': str(i), 'particle': i == 0, 'uuid': str(uuid.uuid5(ns, name)),
                    'uv_width': SIZE, 'uv_height': HIGH, 'width': SIZE, 'height': HIGH, 'source': 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()})
    els, groups = [], []
    for part, list_ in [('kosa', base)] + [(f'dusa_{i + 1}', s) for i, s in enumerate(souls)]:
        ids = []
        for i, e in enumerate(list_):
            u = str(uuid.uuid5(ns, f'{part}{i}'))
            ids.append(u)
            els.append({'name': f'{part}_{i}', 'type': 'cube', 'uuid': u, 'from': e['from'], 'to': e['to'], 'autouv': 0, 'origin': [8, 8, 8], 'light_emission': e.get('light_emission', 0),
                        'faces': {f: {'uv': [round(v * n / 16) for v, n in zip(d['uv'], (SIZE, HIGH) * 2)], 'texture': 0} for f, d in e['faces'].items()}})
        groups.append({'name': part, 'origin': [8, 8, 8], 'uuid': str(uuid.uuid5(ns, part)), 'export': True, 'children': ids})
    os.makedirs('art/elite', exist_ok=True)
    json.dump({'meta': {'format_version': '4.10', 'model_format': 'java_block', 'box_uv': False}, 'name': 'scythe', 'resolution': {'width': SIZE, 'height': HIGH},
               'elements': els, 'outliner': groups, 'textures': tex}, open('art/elite/scythe.bbmodel', 'w'), separators=(',', ':'))


main()
