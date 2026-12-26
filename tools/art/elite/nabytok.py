"""Nábytok Argosa: tmavý lak, čierny mramor, hnedá koža a tlmená mosadz; znak mory len na skrinkách. Kresli sa kvádrami, predok kusa hľadí na sever.
python3 tools/art/elite/nabytok.py   zapíše modely, stavy, textúry a korisť blokov home_* (správanie: sk.realms.elite.home.Piece)."""
import json, math, os, random
from PIL import Image

ROOT = 'elite/src/main/resources/'
AS, DA = ROOT + 'assets/realms_elite/', ROOT + 'data/realms_elite/'
R = random.Random(7)


# ------------------------------------------------------------------ textúry 16 × 16
def tex(name, fn, w=16, h=16):
    im = Image.new('RGBA', (w, h))
    for x in range(w):
        for y in range(h):
            c = fn(x, y); im.putpixel((x, y), tuple(max(0, min(255, int(v))) for v in (c if len(c) == 4 else (*c, 255))))
    os.makedirs(AS + 'textures/block/home', exist_ok=True); im.save(AS + f'textures/block/home/{name}.png')


def shade(c, k): return tuple(v * k for v in c)
def grain(c, amp=.06, line=0): return lambda x, y: shade(c, 1 + R.uniform(-amp, amp) + (line if y % 5 == 0 else 0))


BLACK, GOLD, WHITE, BLUE = (30, 29, 33), (176, 132, 62), (46, 43, 48), (112, 62, 38)   # biela a modrá sú dnes čierny mramor a hnedá koža
def gold(x, y): return shade(GOLD, 1.18 if y == 0 or x == 0 else .8 if y == 15 or x == 15 else 1 + .1 * math.sin((x + y) * .9) + R.uniform(-.03, .03))
def marble(x, y): return (92, 82, 72) if y == (x * 5 // 4 + 3) % 16 or x == 11 and y in (4, 5, 6) else shade(WHITE, 1 + R.uniform(-.06, .06))
def velvet(x, y): return shade(BLUE, 1 + (.12 if (x + y) % 8 == 0 or (x - y) % 8 == 0 else 0) + R.uniform(-.05, .05))
def tufted(x, y): return GOLD if (x % 8, y % 8) in ((4, 4),) else shade(BLUE, .72 if (x + y) % 8 == 0 or (x - y) % 8 == 0 else 1.05 + R.uniform(-.04, .04))
BOOK = [(28, 52, 140), (210, 205, 196), (48, 47, 58), (176, 136, 60), (62, 96, 196), (120, 26, 40)]
def books(x, y):
    if y in (0, 7, 8, 15): return shade(BLACK, 1.5 if y in (0, 8) else 1)
    r = y // 8; k = x // 2 + r * 8; top = 1 + (k * 5 % 3 == 0)
    if y % 8 < top: return shade(BLACK, .6)
    c = BOOK[(k * 7 + r) % 6]; return GOLD if y % 8 in (3, 5) and k % 3 == 0 else shade(c, 1.1 if x % 2 == 0 else .82)
def glass(x, y): return (*shade((196, 214, 236), 1 + .18 * ((x + y) % 11 in (3, 4))), 255)
def keys(x, y): return (24, 24, 28) if x % 4 == 3 and y < 9 else (244, 242, 236) if y < 15 else (190, 188, 184)
def glow(x, y): return shade((255, 226, 176), 1.05 - .12 * math.hypot(x - 7.5, y - 7.5) / 8)
MORA = ["................", ".#............#.", ".##..........##.", ".###..#..#..###.", ".####..##..####.", ".#####.##.#####.", "..############..", "..############..", "...##########...", "....########....", "....########....", "...###.##.###...", "...##..##..##...", "....#..##..#....", ".......##.......", "................"]
def eye(x, y): return ((206, 198, 222) if (x + y) % 5 else (142, 104, 196)) if MORA[y][x] == '#' else BLACK
def arrows(x, y): return GOLD if (abs(x - 7.5) < (y - 2) and 3 <= y <= 6) or (abs(x - 7.5) < (13 - y) and 9 <= y <= 12) else shade(BLACK, 1.1)


tex('lacquer', lambda x, y: shade(BLACK, 1.35 if y == 0 else 1 + R.uniform(-.06, .06))); tex('gold', gold); tex('marble', marble); tex('velvet', velvet); tex('tufted', tufted)
tex('books', books); tex('mirror', glass); tex('keys', keys); tex('glow', glow); tex('dark', lambda x, y: shade((58, 62, 74), 1 + R.uniform(-.05, .05))); tex('eye', eye); tex('arrows', arrows)


# ------------------------------------------------------------------ modely
MODELS = {}
def model(name, *cubes, light=0):
    """cube = (x0, y0, z0, x1, y1, z1, textúra[, {strana: textúra}])"""
    used, out = {}, []
    for c in cubes:
        a, b, t, o = c[:3], c[3:6], c[6], c[7] if len(c) > 7 else {}
        f = {}
        for side in ('north', 'south', 'east', 'west', 'up', 'down'):
            i, j = (0, 1) if side in ('north', 'south') else (2, 1) if side in ('east', 'west') else (0, 2)
            w, h = b[i] - a[i], b[j] - a[j]
            if w <= 0 or h <= 0: continue
            q = o.get(side, t); used[q] = f'realms_elite:block/home/{q}'
            full = q in ('eye', 'keys', 'arrows', 'books') and side in o
            u0, v0 = (0, 0) if full else (min(a[i], 16 - min(16, w)) % 16, min((16 - b[j]) if j == 1 else a[j], 16 - min(16, h)) % 16)
            f[side] = {'uv': [0, 0, 16, 16] if full else [u0, v0, min(16, u0 + w), min(16, v0 + h)], 'texture': '#' + q}
        e = {'from': list(a), 'to': list(b), 'faces': f}
        if t == 'glow' and light: e['light_emission'] = light; e['shade'] = False
        out.append(e)
    m = {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': {'particle': f'realms_elite:block/home/{cubes[0][6]}', **used}, 'elements': out}
    MODELS[name] = m; write(AS + f'models/block/home/{name}.json', m)


def write(p, o): os.makedirs(os.path.dirname(p), exist_ok=True); open(p, 'w').write(json.dumps(o, separators=(',', ':')) + '\n')
def legs(x0, z0, x1, z1, h, t='gold', w=1): return [(x, 0, z, x + w, h, z + w, t) for x in (x0, x1 - w) for z in (z0, z1 - w)]


L, Gd, M, V, T = 'lacquer', 'gold', 'marble', 'velvet', 'tufted'
model('chair', *legs(3, 3, 13, 13, 7), (2.5, 7, 2.5, 13.5, 8, 13.5, L), (3, 8, 3, 13, 9.5, 12, V), (3, 9, 12, 13, 21, 13.5, L), (4, 11, 11.5, 12, 19.5, 12, T), (2.5, 21, 11.8, 13.5, 22, 13.7, Gd))
model('armchair', *legs(1, 1, 15, 15, 2.5), (1, 2.5, 1, 15, 5, 15, L), (3, 5, 1.5, 13, 9, 12, V), (1, 5, 1, 3, 12, 14, V), (13, 5, 1, 15, 12, 14, V), (1, 5, 12, 15, 19, 15, V), (3, 9, 11.6, 13, 18, 12, T), (1, 12, 1, 3, 12.6, 14, Gd), (13, 12, 1, 15, 12.6, 14, Gd), (1, 19, 12, 15, 19.6, 15, Gd))
for n, l, r in (('sofa_0', 1, 0), ('sofa_1', 0, 0), ('sofa_2', 0, 1)):
    c = [(0 if not l else 1, 2.5, 1, 16 if not r else 15, 5, 15, L), (0, 5, 1.5, 16, 9, 12, V), (0, 5, 12, 16, 17, 15, V), (0, 9, 11.6, 16, 16, 12, T), (0, 17, 12, 16, 17.6, 15, Gd)]
    if l: c += [(0, 5, 1, 2, 12, 15, V), (0, 12, 1, 2, 12.6, 15, Gd), (1, 0, 1, 2, 2.5, 2, Gd), (1, 0, 14, 2, 2.5, 15, Gd)]
    if r: c += [(14, 5, 1, 16, 12, 15, V), (14, 12, 1, 16, 12.6, 15, Gd), (14, 0, 1, 15, 2.5, 2, Gd), (14, 0, 14, 15, 2.5, 15, Gd)]
    model(n, *c)
model('stool', *legs(4, 4, 12, 12, 7), (3.5, 7, 3.5, 12.5, 8, 12.5, L), (4, 8, 4, 12, 10, 12, T))
for n, l, r in (('table_0', 1, 0), ('table_1', 0, 0), ('table_2', 0, 1), ('table_3', 1, 1)):
    c = [(0, 14, 0, 16, 16, 16, M), (0, 13.2, .5, 16, 14, 15.5, Gd)]
    if l: c += [(1, 0, 1.5, 3, 13.2, 3.5, L), (1, 0, 12.5, 3, 13.2, 14.5, L), (.8, 0, 1.3, 3.2, 1, 3.7, Gd), (.8, 0, 12.3, 3.2, 1, 14.7, Gd)]
    if r: c += [(13, 0, 1.5, 15, 13.2, 3.5, L), (13, 0, 12.5, 15, 13.2, 14.5, L), (12.8, 0, 1.3, 15.2, 1, 3.7, Gd), (12.8, 0, 12.3, 15.2, 1, 14.7, Gd)]
    model(n, *c)
top = lambda x0, x1: [(x0, 14, 1, x1, 15, 15, L), (x0, 15, 1, x1, 15.4, 15, Gd), (x0 + .5, 15.4, 2, x1 - .5, 15.7, 14, V)]
side = lambda x0, x1: [(x0, 0, 2, x1, 14, 14, L)] + [(x0 + 3, y, 14, x1 - 3, y + 3, 14.4, 'dark') for y in (1, 5.5, 10)] + [(x0 + 5.5, y + 1.2, 14.4, x1 - 5.5, y + 1.8, 15, Gd) for y in (1, 5.5, 10)] + [(x0, .5, 1.6, x1, 1.1, 2, Gd), (x0 + 4, 4, 1.6, x1 - 4, 12, 2, L, {'north': 'eye'})]
model('desk_0', *top(0, 16), *side(1, 15), (3, 15.7, 5, 9, 16.6, 9, 'books'), (10.5, 15.7, 4, 12.5, 16.2, 6, Gd), (11, 16.2, 4.5, 12, 19, 5.5, Gd), (10, 19, 3.5, 13, 21.5, 6.5, 'glow'), light=12)
model('desk_1', *top(0, 16), (0, 8, 2, 16, 14, 2.8, L), (0, 8, 1.6, 16, 8.5, 2, Gd), (5, 15.7, 7, 11, 15.9, 12, M), (12, 15.7, 8, 12.5, 16.2, 11.5, Gd))
model('desk_2', *top(0, 16), *side(1, 15), (4, 15.7, 5, 6, 18, 7, Gd), (9, 15.7, 4, 13, 17.5, 8, 'dark'), (9.5, 17.5, 4.5, 12.5, 18, 7.5, Gd))
for i in range(2):
    model(f'bookcase_{i}', (0, 0, 2, 16, 16, 16, L), (0, 0, 1, 1, 16, 2, L), (15, 0, 1, 16, 16, 2, L), (1, 0, 1.6, 15, 16, 2, 'books', {'north': 'books'}), (0, 7.6, 1, 16, 8.2, 1.7, Gd), *([(0, 15, .6, 16, 16, 2, Gd)] if i else []))
model('cabinet_0', *legs(1, 2, 15, 15, 2), (0, 2, 1.5, 16, 14, 16, L), (0, 14, 1, 16, 15.2, 16, M), (0, 13.4, 1.2, 16, 14, 1.5, Gd), (1, 3, 1, 7.6, 13, 1.5, 'dark'), (8.4, 3, 1, 15, 13, 1.5, 'dark'), (6.6, 7, .5, 7.2, 9.5, 1, Gd), (8.8, 7, .5, 9.4, 9.5, 1, Gd))
model('cabinet_1', *legs(2, 3, 14, 15, 2), (2, 2, 3, 14, 11, 15, L), (1.5, 11, 2.5, 14.5, 12, 15.5, M), (3, 3, 2.6, 13, 6.5, 3, 'dark'), (3, 7, 2.6, 13, 10.5, 3, 'dark'), (7, 4.5, 2, 9, 5, 2.6, Gd), (7, 8.5, 2, 9, 9, 2.6, Gd))
model('wardrobe_0', (0, 0, 2, 16, 16, 16, L), (.5, 1, 1.4, 7.8, 16, 2, 'dark'), (8.2, 1, 1.4, 15.5, 16, 2, 'dark'), (0, 0, 1.2, 16, 1, 2, Gd), (6.8, 13, .8, 7.4, 16, 1.4, Gd), (8.6, 13, .8, 9.2, 16, 1.4, Gd))
model('wardrobe_1', (0, 0, 2, 16, 15, 16, L), (.5, 0, 1.4, 7.8, 13.5, 2, 'dark'), (8.2, 0, 1.4, 15.5, 13.5, 2, 'dark'), (0, 13.5, 1.2, 16, 15, 2, Gd), (6.8, 0, .8, 7.4, 2, 1.4, Gd), (8.6, 0, .8, 9.2, 2, 1.4, Gd), (4, 3.5, 1.1, 12, 11.5, 1.4, V, {'north': 'eye'}))
model('mirror_0', (2, 0, 12, 14, 1, 16, Gd), (2, 1, 14, 14, 16, 15.5, Gd), (3, 2, 13.7, 13, 16, 14, 'mirror'))
model('mirror_1', (2, 0, 14, 14, 13, 15.5, Gd), (3, 0, 13.7, 13, 12, 14, 'mirror'), (4, 13, 14, 12, 14.5, 15.5, Gd), (6, 14.5, 14, 10, 15.8, 15.5, V))
for i, s in enumerate(('', '_off')):
    b = 'dark' if i else 'glow'
    model('lamp_0' + s, (5, 0, 5, 11, 1, 11, Gd), (7.4, 1, 7.4, 8.6, 16, 8.6, L))
    model('lamp_1' + s, (7.4, 0, 7.4, 8.6, 7, 8.6, L), (4.5, 6, 4.5, 11.5, 13, 11.5, b), (4.2, 5.6, 4.2, 11.8, 6, 11.8, Gd), (4.2, 13, 4.2, 11.8, 13.5, 11.8, Gd), light=14)
    model('sconce' + s, (6, 4, 15, 10, 12, 16, Gd), (7.5, 5, 12, 8.5, 6, 15, Gd), (6, 6, 10.5, 10, 12.5, 14.5, b), (5.7, 5.6, 10.2, 10.3, 6, 14.8, Gd), light=14)
    model('chandelier' + s, (7.5, 9, 7.5, 8.5, 16, 8.5, Gd), (6, 7, 6, 10, 9, 10, Gd), (-4, 7.5, 7.5, 20, 8.5, 8.5, Gd), (7.5, 7.5, -4, 8.5, 8.5, 20, Gd), *[(x - 1.2, 8.5, z - 1.2, x + 1.2, 12.5, z + 1.2, b) for x, z in ((-3, 8), (19, 8), (8, -3), (8, 19), (3, 8), (13, 8), (8, 3), (8, 13))], (7, 3.5, 7, 9, 7, 9, 'mirror'), light=15)
    model('panel' + s, (4, 2, 15, 12, 14, 16, Gd), (5, 3, 14.6, 11, 13, 15, L, {'north': 'arrows'}))
for i in range(2):
    x = lambda a, b: (a, b)
    model(f'piano_{i}', (0, 0, 7, 16, 16, 16, L), (0, 8.5, 1.5, 16, 10, 7, L), ((1 if not i else 0), 10, 2, (16 if not i else 15), 10.6, 6.6, 'keys', {'up': 'keys'}), (0, 16, 6.6, 16, 17, 16, Gd), ((0 if not i else 15), 0, 1.5, (1 if not i else 16), 11.5, 7, L), (3, 12, 6.4, 13, 12.6, 7, Gd), (4, 12.6, 6.5, 12, 15.6, 7, M))
model('dinner_bell', (5, 0, 5, 11, .8, 11, L), (6, .8, 6, 10, 3.5, 10, Gd), (6.7, 3.5, 6.7, 9.3, 4.6, 9.3, Gd), (7.5, 4.6, 7.5, 8.5, 6.4, 8.5, V))
model('gate_bell', (5, 5, 15, 11, 13, 16, L), (6, 6, 14.4, 10, 10, 15, Gd), (7.2, 7.2, 14, 8.8, 8.8, 14.4, V), (5.5, 11, 14.6, 10.5, 12, 15, Gd))
model('window_crank', (5, 3, 15, 11, 13, 16, L), (7, 7, 13, 9, 9, 15, Gd), (7.4, 7.4, 12, 8.6, 12.5, 13, Gd), (6.6, 12, 11, 9.4, 13.4, 13.4, V))

# ------------------------------------------------------------------ stavy, predmety, korisť
PIECES = {'chair': 1, 'armchair': 1, 'sofa': 3, 'stool': 1, 'table': 4, 'desk': 3, 'bookcase': 2, 'cabinet': 2, 'wardrobe': 2, 'mirror': 2, 'lamp': 2, 'sconce': 1, 'chandelier': 1, 'panel': 1, 'piano': 2, 'dinner_bell': 1, 'gate_bell': 1, 'window_crank': 1}
SHOW = {'sofa': 'sofa_1', 'table': 'table_3', 'desk': 'desk_0', 'bookcase': 'bookcase_0', 'cabinet': 'cabinet_0', 'wardrobe': 'wardrobe_1', 'mirror': 'mirror_1', 'lamp': 'lamp_1', 'piano': 'piano_0'}
for k, n in PIECES.items():
    v = {}
    for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for p in range(max(2, n)):
            q = min(p, n - 1); base = k if n == 1 else f'{k}_{q}'
            for lit in (True, False):
                name = base + '_off' if not lit and base + '_off' in MODELS else base
                if base + '_off' not in MODELS and not lit: continue
                key = f'facing={f},part={p}' + (f',lit={str(lit).lower()}' if base + '_off' in MODELS else '')
                v[key] = {'model': f'realms_elite:block/home/{name}', **({'y': y} if y else {})}
    write(AS + f'blockstates/home_{k}.json', {'variants': v})
    write(AS + f'items/home_{k}.json', {'model': {'type': 'minecraft:model', 'model': f'realms_elite:block/home/{SHOW.get(k, k)}'}})
    write(DA + f'loot_table/blocks/home_{k}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'realms_elite:home_{k}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})

# ------------------------------------------------------------------ závesy: čierna látka so zlatou niťou, zatiahnu sa v štyroch krokoch
def cloth(x, y): f = (1.25, 1.05, .8, .62, .8, 1.05, 1.2, .9)[x % 8]; return shade(GOLD, f * .8) if (x, y % 16) in ((4, 3), (3, 4), (5, 4), (4, 5), (12, 11), (11, 12), (13, 12), (12, 13)) else shade((40, 33, 44), f)
tex('cloth', cloth); tex('ember', lambda x, y: (255, 150 + (x * 7 + y * 3) % 60, 60) if (x * 5 + y * 3) % 7 < 3 else (58, 32, 22)); tex('bark', lambda x, y: shade((62, 42, 30), .8 + (x * 3 + y) % 4 * .1))
ROD = (0, 14.6, 12.2, 16, 15.6, 13.2, Gd)
def folds(x0, x1, top): return [(x, 0, 12.4 if (x // 4) % 2 else 13.2, min(x + 4, x1), 16, 14 if (x // 4) % 2 else 14.8, 'cloth') for x in range(x0, x1, 4)] + ([ROD] if top else [])
cur = {}
for t in (0, 1):
    n = '_t' if t else ''
    model('curtain_side' + n, *folds(0, 16, t)); model('curtain_full' + n, *folds(0, 16, t))
    model('curtain_left' + n, *folds(0, 8, t)); model('curtain_right' + n, *folds(8, 16, t))
    if t: model('curtain_none_t', ROD)
write(AS + 'models/block/home/curtain_none.json', {'textures': {'particle': 'realms_elite:block/home/cloth'}})
for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
    for part in ('side', 'left', 'mid', 'right'):
        for pull in range(4):
            for t in (0, 1):
                k = 'side' if part == 'side' else 'none' if pull == 0 or part == 'mid' and pull < 3 else part if pull == 1 else 'full'
                cur[f'facing={f},part={part},pull={pull},top={"true" if t else "false"}'] = {'model': 'realms_elite:block/home/curtain_' + k + ('_t' if t else ''), **({'y': y} if y else {})}
write(AS + 'blockstates/home_curtain.json', {'variants': cur}); write(AS + 'items/home_curtain.json', {'model': {'type': 'minecraft:model', 'model': 'realms_elite:block/home/curtain_side_t'}})

# ------------------------------------------------------------------ kozub: polená a skutočné plamene hry
fire = model('fire', (1, 0, 3, 15, 1, 13, 'dark'), (2, 1, 4, 14, 4, 7, 'bark'), (2, 1, 9, 14, 4, 12, 'bark'), (3, 3.6, 6, 13, 6.4, 10, 'ember'), light=15)
m = MODELS['fire']; m['textures'].update(f0='minecraft:block/fire_0', f1='minecraft:block/fire_1')
for i, (a, b) in enumerate((((0, 3, 5.5), (16, 19, 5.5)), ((0, 3, 10.5), (16, 19, 10.5)), ((4, 3, 0), (4, 19, 16)), ((12, 3, 0), (12, 19, 16)))):
    sides = ('north', 'south') if a[2] == b[2] else ('east', 'west')
    m['elements'].append({'from': a, 'to': b, 'shade': False, 'light_emission': 15, 'faces': {q: {'uv': [0, 0, 16, 16], 'texture': f'#f{i % 2}'} for q in sides}})
write(AS + 'models/block/home/fire.json', m); write(AS + 'blockstates/home_fire.json', {'variants': {'': {'model': 'realms_elite:block/home/fire'}}}); write(AS + 'items/home_fire.json', {'model': {'type': 'minecraft:model', 'model': 'realms_elite:block/home/fire'}})

# ------------------------------------------------------------------ obrazy dva krát dva bloky; výjavy sú z herných obrázkov akumov v art/elite/obrazy
var = {}
for n in range(8):
    src = f'art/elite/obrazy/obraz_{n}.png'
    im = Image.open(src).convert('RGBA'); im.save(AS + f'textures/block/home/picture_{n}.png')
    el = [{'from': [-8, -8, 14.4], 'to': [24, 24, 16], 'faces': {**{q: {'uv': [0, 0, 16, 1], 'texture': '#g'} for q in ('up', 'down', 'east', 'west')}, 'north': {'uv': [0, 0, 16, 16], 'texture': '#p'}}}]
    write(AS + f'models/block/home/picture_{n}.json', {'ambientocclusion': False, 'textures': {'particle': f'realms_elite:block/home/picture_{n}', 'p': f'realms_elite:block/home/picture_{n}', 'g': 'realms_elite:block/home/gold'}, 'elements': el})
    for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)): var[f'facing={f},n={n}'] = {'model': f'realms_elite:block/home/picture_{n}', **({'y': y} if y else {})}
write(AS + 'blockstates/home_picture.json', {'variants': var}); write(AS + 'items/home_picture.json', {'model': {'type': 'minecraft:model', 'model': 'realms_elite:block/home/picture_0'}})

# ------------------------------------------------------------------ predmety s amokmi: každý leží na polici a dá sa vziať do ruky
AU, CI, KO, SV = (176, 132, 62), (26, 25, 31), (122, 74, 44), (239, 230, 216)
PRED = {  # poradie = reign/Relic; kváder = (farba, stred x, spodok y, stred z, šírka, výška, hĺbka[, žiari])
 'brush': [(KO, 0, 0, 0, 1.6, 9, 1.6), (AU, 0, 9, 0, 2.4, 1.6, 2.4), ((74, 120, 255), 0, 10.6, 0, 2, 3, 2, 1)],
 'mirror': [(AU, 0, 0, 0, 1.6, 5, 1.2), (AU, 0, 5, 0, 8, 8, 1.2), ((207, 224, 255), 0, 6, -.7, 6, 6, .4, 1)],
 'purse': [((106, 42, 58), 0, 0, 0, 8, 6, 6), ((106, 42, 58), 0, 7, 0, 4, 2.4, 3.6), (AU, 0, 6, 0, 5, 1, 4.6), (AU, 4.6, 0, 2, 2.4, 1, 2.4)],
 'ring': [(AU, 0, 0, 0, 7, 1.6, 1.8), (AU, 0, 6, 0, 7, 1.6, 1.8), (AU, -2.7, 1.6, 0, 1.6, 4.4, 1.8), (AU, 2.7, 1.6, 0, 1.6, 4.4, 1.8), ((255, 215, 106), 0, 7.6, 0, 3, 3, 2.6, 1)],
 'medal': [(AU, 0, 1, 0, 7, 7.4, 1.6), (SV, 0, 2.2, -.9, 4.6, 5, .5), (AU, -2.4, 8.4, 0, .8, 5, .8), (AU, 2.4, 8.4, 0, .8, 5, .8), (AU, 0, 13, 0, 5.6, .8, .8)],
 'hilt': [((255, 90, 58), 0, 0, 0, 2.4, 2.2, 2.4, 1), (CI, 0, 2.2, 0, 1.8, 4, 1.8), (AU, 0, 6.2, 0, 9, 1.6, 2.4), ((184, 188, 200), 0, 7.8, 0, 2.4, 6.4, 1)],
 'case': [(KO, 0, 0, 0, 11, 7.4, 4.8), ((58, 34, 22), -3.4, -.1, 0, 1.2, 7.7, 5.1), ((58, 34, 22), 3.4, -.1, 0, 1.2, 7.7, 5.1), (AU, 0, 4, -2.5, 2.2, 1.8, .6), ((58, 34, 22), 0, 7.4, 0, 4, 1.6, 1.2)],
 'mask': [(SV, 0, .6, 0, 8, 9.4, 1.8), (CI, -1.9, 5.6, -1, 1.9, 1.4, .5), (CI, 1.9, 5.6, -1, 1.9, 1.4, .5), ((138, 31, 44), 0, 2.4, -1, 4, 1.1, .5), (AU, 0, 10, 0, 8, 1.1, 1.8)],
 'bell': [(AU, 0, 0, 0, 7.4, 1.7, 7.4), (AU, 0, 1.7, 0, 5.2, 4.4, 5.2), (CI, 0, 6.1, 0, 1.8, 5, 1.8)],
 'flask': [((58, 47, 154), 0, 0, 0, 6.4, 7, 6.4, 1), ((122, 134, 255), 0, 7, 0, 2.6, 2.4, 2.6, 1), (KO, 0, 9.4, 0, 3, 1.6, 3), (SV, 0, 1.6, -3.3, 4, 3.4, .4)],
 'sand': [(AU, 0, 0, 0, 7, 1.4, 7), (AU, 0, 11, 0, 7, 1.4, 7), ((207, 216, 240), 0, 1.4, 0, 4.6, 4.2, 4.6), ((207, 216, 240), 0, 6.8, 0, 4.6, 4.2, 4.6), ((255, 154, 74), 0, 5.4, 0, 1.6, 1.6, 1.6, 1), (AU, -2.9, 1.4, 2.9, .8, 9.6, .8), (AU, 2.9, 1.4, -2.9, .8, 9.6, .8)],
 'dice': [((138, 31, 44), 0, 0, 0, 7.4, 7.4, 7.4), ((255, 240, 216), -1.9, 5, -3.8, 1.3, 1.3, .4, 1), ((255, 240, 216), 0, 3, -3.8, 1.3, 1.3, .4, 1), ((255, 240, 216), 1.9, 1, -3.8, 1.3, 1.3, .4, 1)],
 'hammer': [(KO, 0, 0, 0, 1.8, 9, 1.8), ((74, 74, 84), 0, 8, 0, 9, 4.4, 4.4), (AU, 0, 7.8, 0, 2.2, 4.8, 4.8)],
 'razor': [(CI, -1.4, 0, 0, 2.2, 7, 1.7), (AU, 0, 5.8, 0, 2, 2, 2), ((216, 220, 230), 1.4, 6, 0, 2.8, 8, .8)],
 'doll': [((200, 162, 122), -1.4, 0, 0, 1.8, 2.8, 1.8), ((200, 162, 122), 1.4, 0, 0, 1.8, 2.8, 1.8), ((51, 54, 90), 0, 2.8, 0, 4.8, 5, 3), ((51, 54, 90), -3.4, 3.4, 0, 1.8, 4.2, 1.8), ((51, 54, 90), 3.4, 3.4, 0, 1.8, 4.2, 1.8), ((200, 162, 122), 0, 7.8, 0, 4.8, 4.6, 4.2), (CI, -1.2, 9.6, -2.2, .9, .9, .4), (CI, 1.2, 9.6, -2.2, .9, .9, .4)],
 'tooth': [((58, 42, 74), 0, 0, 0, 6.4, 1, 5.6), ((239, 226, 196), 0, 1, 0, 5.2, 4, 4.6), ((239, 226, 196), .5, 5, 0, 3.8, 3.4, 3.4), ((239, 226, 196), 1.2, 8.4, 0, 2, 3.4, 2)],
}
import hashlib
def dye(c):
    n = 'c_%02x%02x%02x' % c
    if n not in DYED: DYED.add(n); tex(n, lambda x, y: shade(c, 1 + (.08 if y == 0 else -.1 if y == 15 else R.uniform(-.05, .05))))
    return n
DYED = set(); shelf = {}
SHELF = [(0, 0, 2, 16, 16, 3, 'aubergine'), (0, 0, 3, 16, 1.4, 14, 'bark'), (0, 1, 14, 16, 1.6, 14.4, 'gold')]
tex('aubergine', lambda x, y: shade((54, 34, 66), 1 + R.uniform(-.05, .05)))
def turned(c): x0, y0, z0, x1, y1, z1, *t = c; return (16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0, *t)
for i, (k, parts) in enumerate(PRED.items()):
    cubes = [(8 + x - w / 2, y, 8 + z - d / 2, 8 + x + w / 2, y + h, 8 + z + d / 2, dye(c)) for c, x, y, z, w, h, d, *_ in parts]
    glow_ = [bool(q[7:]) for q in parts]
    def lit(name, off):
        m = MODELS[name]
        for e, g in zip(m['elements'][off:], glow_):
            if g: e['light_emission'] = 12
        return m
    model('relic_' + k, *cubes); m = lit('relic_' + k, 0); m['display'] = {'gui': {'rotation': [20, 215, 0], 'translation': [0, 1.2, 0], 'scale': [.95, .95, .95]}, 'ground': {'translation': [0, 3, 0], 'scale': [.5, .5, .5]}, 'fixed': {'scale': [.8, .8, .8]}, 'thirdperson_righthand': {'rotation': [70, 0, 0], 'translation': [0, 2.5, 1], 'scale': [.55, .55, .55]}, 'firstperson_righthand': {'rotation': [0, 190, 0], 'translation': [0, 3, 0], 'scale': [.6, .6, .6]}}
    m['gui_light'] = 'side'; write(AS + f'models/block/home/relic_{k}.json', m)
    write(AS + f'items/relic_{k}.json', {'model': {'type': 'minecraft:model', 'model': f'realms_elite:block/home/relic_{k}'}})
    model(f'shelf_{i}', *map(turned, SHELF), *[(x0, y0 + 1.4, z0, x1, y1 + 1.4, z1, t) for x0, y0, z0, x1, y1, z1, t in cubes]); write(AS + f'models/block/home/shelf_{i}.json', lit(f'shelf_{i}', len(SHELF)))
model('shelf_empty', *map(turned, SHELF))
for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
    for n in range(16):
        for t in (0, 1): shelf[f'facing={f},n={n},taken={"true" if t else "false"}'] = {'model': 'realms_elite:block/home/' + ('shelf_empty' if t else f'shelf_{n}'), **({'y': y} if y else {})}
write(AS + 'blockstates/home_relics.json', {'variants': shelf}); write(AS + 'items/home_relics.json', {'model': {'type': 'minecraft:model', 'model': 'realms_elite:block/home/shelf_empty'}})
for k in ('curtain', 'fire', 'picture'): write(DA + f'loot_table/blocks/home_{k}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'realms_elite:home_{k}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})

# ------------------------------------------------------------------ dvere výťahu a okno komnaty: textúry pre client/HomeRenderers
W, HH = 48, 96; im = Image.new('RGB', (W, HH))
for y in range(HH):
    for x in range(W):
        c = (32, 27, 31) if (x // 6 + y // 6) % 2 == 0 else (26, 22, 26)
        if 14 <= y < 62 and MORA[(y - 14) // 3][x // 3] == '#': c = (206, 198, 222) if (x // 3 + (y - 14) // 3) % 4 else (132, 96, 186)
        t = y - 58
        if t >= 0 and y < HH - 3:
            w = int(1 + 6 * math.sin(t / 34 * math.pi)) if t < 34 else 0
            if abs(x - 24) < w: c = (176, 132, 62) if x == 24 else (40, 64, 140) if x % 3 else (80, 110, 190)
        d = min(x, y, W - 1 - x, HH - 1 - y)
        if d < 3: c = [(90, 64, 26), (176, 132, 62), (110, 80, 34)][d]
        im.putpixel((x, y), c)
os.makedirs(AS + 'textures/home', exist_ok=True); im.save(AS + 'textures/home/lift_door.png')
im = Image.new('RGBA', (208, 208))
for i in range(169): im.paste(Image.open(AS + f'textures/block/moth_window_{i}.png').convert('RGBA'), (i % 13 * 16, i // 13 * 16))
im.save(AS + 'textures/home/window.png')
Image.new('RGBA', (16, 16), (255, 255, 255, 255)).save(AS + 'textures/home/plain.png')
for k in ('seal', 'gate', 'window', 'lift_door', 'lift'):
    write(AS + f'models/block/home/{k}.json', {'textures': {'particle': 'realms_elite:block/home/gold'}}); write(AS + f'blockstates/home_{k}.json', {'variants': {'': {'model': f'realms_elite:block/home/{k}'}}})
print(len(MODELS), 'modelov')
