"""Textúry, modely blokov a obloha Astrálu. python3 tools/art/elite/astral/tex.py [obrázok siene na vitráž]"""
import json, math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance, ImageFilter
RES = 'elite/src/main/resources/'; A = RES + 'assets/realms_elite/'; D = RES + 'data/realms_elite/'
hx = lambda c, a=255: tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)
def w(path, o): os.makedirs(os.path.dirname(path), exist_ok=True); open(path, 'w').write(json.dumps(o, ensure_ascii=False))
def save(im, name): os.makedirs(A + 'textures/block', exist_ok=True); im.save(A + f'textures/block/{name}.png', optimize=True)
def noise(W, H, step, k, wrap=False):
    r = np.random.default_rng(k); gw = W // step; g = r.random((H // step + 3, gw + 3))
    if wrap: g[:, gw:] = g[:, :3]
    y, x = np.mgrid[0:H, 0:W] / step; yi, xi = y.astype(int), x.astype(int); fy, fx = y - yi, x - xi; fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    return (g[yi, xi] * (1 - fx) + g[yi, xi + 1] * fx) * (1 - fy) + (g[yi + 1, xi] * (1 - fx) + g[yi + 1, xi + 1] * fx) * fy
rng = np.random.default_rng(3)
GLASS = ['#2a0c5c', '#43149a', '#5f22c8', '#7c3cec', '#a066ff', '#d0a8ff']; LEAD = ['#0c0912', '#1b1524']

# Hviezdne okno: 4 x 8 dielikov, hmlovina s bleskami a olovom medzi tabuľkami
W, H = 64, 128; n = noise(W, H, 32, 1) * .5 + noise(W, H, 16, 2) * .3 + noise(W, H, 4, 3) * .2; rid = 1 - np.abs(noise(W, H, 16, 4) * 2 - 1)
v = np.clip(((n - .2) * 1.45 + np.maximum(0, rid - .82) * 2.6) * 5.6 + (rng.random((H, W)) - .5) * .5, 0, 5).astype(int); im = Image.fromarray(np.array([hx(c) for c in GLASS], np.uint8)[v], 'RGBA'); d = ImageDraw.Draw(im)
for _ in range(26): d.point((int(rng.integers(W)), int(rng.integers(H))), fill=hx('#f2e6ff'))
for x in range(0, W, 16): d.line((x, 0, x, H), fill=hx(LEAD[0])); d.line((x + 15, 0, x + 15, H), fill=hx(LEAD[1])) if x % 32 == 16 else None
for y in range(0, H, 32): d.line((0, y, W, y), fill=hx(LEAD[0]))
for i in range(32): save(im.crop((i % 4 * 16, i // 4 * 16, i % 4 * 16 + 16, i // 4 * 16 + 16)), f'star_window_{i}')

# Vitráž mory z obrázka zakladateľa: 13 x 17 dielikov, ľavá polovica zrkadlená
if len(sys.argv) > 1:
    src = Image.open(sys.argv[1]).convert('RGB'); cx, half, top, bot = 837, 158, 18, 432; k = 208 / (2 * half)
    L = src.crop((cx - half, top, cx, bot)).resize((104, 272), Image.LANCZOS); px = np.array(L)
    px[236:, 60:] = px[190:226, 60:][:, :] if px[236:, 60:].shape == px[190:226, 60:].shape else px[236:, 60:]
    im = Image.fromarray(np.concatenate([px, px[:, ::-1]], 1)); im = ImageEnhance.Color(ImageEnhance.Brightness(im).enhance(1.75)).enhance(1.25).quantize(40, dither=0).convert('RGBA')
    for i in range(221): save(im.crop((i % 13 * 16, i // 13 * 16, i % 13 * 16 + 16, i // 13 * 16 + 16)), f'moth_window_{i}')

# Lampáš, svetelný pás, levanduľa, vistéria, brána, trezor
im = Image.new('RGBA', (32, 32)); d = ImageDraw.Draw(im)
for y in range(16):
    for x in range(16): q = max(abs(x - 7.5), abs(y - 7.5)); im.putpixel((x, y), hx('#f7eaff' if q < 2 else '#d9aaff' if q < 4 else '#ad62ff' if q < 6 else '#8436ea'))
for y in range(16):
    for x in range(16): im.putpixel((16 + x, y), hx(['#17121d', '#221a2b', '#2e2439', '#3d314b'][int(rng.integers(4))])); im.putpixel((x, 16 + y), hx(['#a99fb0', '#c9bfcc', '#e6dde4'][int(rng.integers(3))]))
save(im, 'astral_lantern')
im = Image.new('RGBA', (16, 16)); [im.putpixel((x, y), hx('#fffaf0' if x in (7, 8) else '#ffe3b4' if x in (6, 9) else '#8f7d70' if y % 15 == 0 else '#d3a878')) for x in range(16) for y in range(16)]; save(im, 'strip_light')
im = Image.new('RGBA', (16, 16)); d = ImageDraw.Draw(im)
for x0, h in ((1, 11), (3, 14), (5, 12), (7, 15), (9, 13), (11, 15), (13, 11), (14, 13)):
    for y in range(h): t = y / h; c = ['#3f6b3a', '#4f7f45'][y % 2] if t < .45 else ['#6a33b8', '#8a4fe0', '#a873f5', '#c89cff'][min(3, int((t - .45) * 7))]; im.putpixel((x0, 15 - y), hx(c)); (x0 + 1 < 16 and t > .5 and y % 2 == 0) and im.putpixel((x0 + 1, 15 - y), hx('#9a5cf0'))
save(im, 'lavender')
im = Image.new('RGBA', (16, 16)); [im.putpixel((x, y), hx(['#6f38bd', '#8a50dd', '#a972f2', '#cfa6ff', '#5a2a9a'][int(rng.integers(5))])) for x in range(16) for y in range(16) if rng.random() > .2 + .25 * (y > 11)]; save(im, 'wisteria')
F = 24; im = Image.new('RGBA', (16, 16 * F))
for f in range(F):
    for y in range(16):
        for x in range(16):
            a = f * 2 * math.pi / F; s = math.sin(x * math.pi / 8 + a) + math.sin(y * math.pi / 8 - a) + math.sin((x + y) * math.pi / 8 + a) * .8 + math.cos((x - y) * math.pi / 8) * .7
            im.putpixel((x, y + f * 16), hx(['#4a14a8', '#6a26d8', '#8f45f7', '#b57cff', '#e4c4ff'][max(0, min(4, int((s + 3.5) / 7 * 5)))], 215))
save(im, 'astral_gate'); w(A + 'textures/block/astral_gate.png.mcmeta', {'animation': {'frametime': 3, 'interpolate': True}})
def vault(face):
    im = Image.new('RGBA', (32, 32)); d = ImageDraw.Draw(im)
    for y in range(32):
        for x in range(32): im.putpixel((x, y), hx(['#17121d', '#1e1826', '#262031'][int(rng.integers(3))]))
    d.rectangle((0, 0, 31, 31), outline=hx('#4b4058')); d.rectangle((2, 2, 29, 29), outline=hx('#b9adb6')); d.rectangle((3, 3, 28, 28), outline=hx('#6f6574'))
    for x, y in ((3, 3), (27, 3), (3, 27), (27, 27)): d.rectangle((x, y, x + 1, y + 1), fill=hx('#ff5cc0'))
    if face:
        d.ellipse((8, 8, 23, 23), outline=hx('#e6dde4'), fill=hx('#2c2338')); d.polygon([(16, 14), (10, 10), (9, 15), (13, 18), (15, 18)], fill=hx('#8a45f5')); d.polygon([(15, 14), (21, 10), (22, 15), (18, 18), (16, 18)], fill=hx('#8a45f5')); d.line((15, 12, 15, 20), fill=hx('#f0e2ff')); d.line((16, 12, 16, 20), fill=hx('#f0e2ff'))
    return im
save(vault(True), 'astral_vault_front'); save(vault(False), 'astral_vault_side')

def model(n, o): w(A + f'models/block/{n}.json', o)
def state(n, o): w(A + f'blockstates/{n}.json', o)
def item(n, m=None): w(A + f'items/{n}.json', {'model': {'type': 'minecraft:model', 'model': m or f'realms_elite:block/{n}'}})
T = lambda n: f'realms_elite:block/{n}'
for name, N in (('star_window', 32), ('moth_window', 221)):
    for i in range(N): model(f'{name}_{i}', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T(f'{name}_{i}')}})
    state(name, {'variants': {f'tile={i}': {'model': T(f'{name}_{i}')} for i in range(N)}})
item('star_window', T('star_window_9'))
def el(a, b, tex, uv=None, faces='north south east west up down', em=0):
    o = {'from': a, 'to': b, 'faces': {f: ({'texture': tex, 'uv': uv} if uv else {'texture': tex}) for f in faces.split()}}
    if em: o['light_emission'] = em; o['shade'] = False
    return o
DK, PL, GL = [8, 0, 16, 8], [0, 8, 8, 16], [0, 0, 8, 8]
E = [el([4, 0, 4], [12, 1, 12], '#t', DK), el([5, 1, 5], [11, 2, 11], '#t', PL), el([5.5, 2, 5.5], [10.5, 9, 10.5], '#t', GL, 'north south east west up down', 15)]
E += [el([x, 2, z], [x + 1, 10, z + 1], '#t', DK) for x in (4.5, 10.5) for z in (4.5, 10.5)] + [el([4, 9, 4], [12, 10, 12], '#t', DK), el([5, 10, 5], [11, 11.5, 11], '#t', DK), el([6, 11.5, 6], [10, 12.5, 10], '#t', PL), el([7, 12.5, 7], [9, 14, 9], '#t', DK)]
model('astral_lantern', {'parent': 'minecraft:block/block', 'textures': {'t': T('astral_lantern'), 'particle': T('astral_lantern')}, 'elements': E}); state('astral_lantern', {'variants': {'': {'model': T('astral_lantern')}}}); item('astral_lantern')
model('strip_light', {'parent': 'minecraft:block/block', 'textures': {'t': T('strip_light'), 'particle': T('strip_light')}, 'elements': [el([6.5, 0, 14.5], [9.5, 16, 16], '#t', [6, 0, 10, 16], em=15)]}); item('strip_light')
state('strip_light', {'variants': {f'facing={f}': {'model': T('strip_light'), 'y': r} for f, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))}})
P = []
for ang, ax in ((45, 'x'), (-45, 'x'), (0, 'x'), (0, 'z')):
    e = {'from': [0, 0, 8] if ax == 'x' else [8, 0, 0], 'to': [16, 16, 8] if ax == 'x' else [8, 16, 16], 'shade': False, 'faces': {f: {'texture': '#t', 'uv': [0, 0, 16, 16]} for f in (('north', 'south') if ax == 'x' else ('east', 'west'))}}
    if ang: e['rotation'] = {'origin': [8, 8, 8], 'axis': 'y', 'angle': ang}
    P.append(e)
model('lavender', {'ambientocclusion': False, 'textures': {'t': T('lavender'), 'particle': T('lavender')}, 'elements': P}); state('lavender', {'variants': {'': {'model': T('lavender')}}}); model('lavender_item', {'parent': 'minecraft:item/generated', 'textures': {'layer0': T('lavender')}}); item('lavender', T('lavender_item'))
model('wisteria', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('wisteria')}}); state('wisteria', {'variants': {'': {'model': T('wisteria')}}}); item('wisteria')
model('astral_gate', {'textures': {'t': T('astral_gate'), 'particle': T('astral_gate')}, 'elements': [el([0, 0, 6], [16, 16, 10], '#t', [0, 0, 16, 16], 'north south', 15)]}); state('astral_gate', {'variants': {'axis=x': {'model': T('astral_gate')}, 'axis=z': {'model': T('astral_gate'), 'y': 90}}})
model('astral_vault', {'parent': 'minecraft:block/cube', 'textures': {'particle': T('astral_vault_side'), 'up': T('astral_vault_side'), 'down': T('astral_vault_side'), 'north': T('astral_vault_front'), 'south': T('astral_vault_front'), 'east': T('astral_vault_side'), 'west': T('astral_vault_side')}}); state('astral_vault', {'variants': {'': {'model': T('astral_vault')}}}); item('astral_vault')
for n, vox in (('throne', 'throne'), ('hall_chair', 'chair'), ('hall_table', 'table')):
    model(n, {'textures': {'particle': 'minecraft:block/quartz_block_side'}}); state(n, {'variants': {'': {'model': T(n)}}})
    s = {'throne': .3, 'hall_chair': .5, 'hall_table': .11}[n]
    model(n + '_item', {'gui_light': 'side', 'textures': {'particle': 'minecraft:block/quartz_block_side'}, 'display': {'gui': {'rotation': [20, 35, 0], 'scale': [s] * 3, 'translation': [0, -5 if n != 'hall_table' else -1, 0]}, 'ground': {'scale': [.2] * 3}, 'fixed': {'scale': [s] * 3}, 'firstperson_righthand': {'scale': [s * .7] * 3}, 'thirdperson_righthand': {'scale': [s * .6] * 3}}})
    w(A + f'items/{n}.json', {'model': {'type': 'minecraft:special', 'base': T(n + '_item'), 'model': {'type': 'realms_elite:voxel', 'voxel': f'realms_elite:{vox}', 'size': .5}}})
for n in ('star_window', 'astral_lantern', 'strip_light', 'lavender', 'wisteria', 'throne', 'hall_chair', 'hall_table', 'astral_vault'):
    w(D + f'loot_table/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'realms_elite:{n}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})

# Obloha: dookola 1024 x 512, hore noc s hmlovinou, na obzore ružová, pod ostrovom more oblakov
W, H = 1024, 512; yy = (np.mgrid[0:H, 0:W][0] + .5) / H
stops = [(0, '#12062e'), (.18, '#1d0a48'), (.32, '#3a1580'), (.42, '#6a2fb4'), (.485, '#c06ad0'), (.505, '#d98ad8'), (.54, '#9a62cc'), (.7, '#6b44ac'), (1, '#3c2478')]
sky = np.zeros((H, W, 3))
for (a, c), (b, e) in zip(stops, stops[1:]):
    m = (yy >= a) & (yy < b); t = ((yy - a) / (b - a))[..., None]; sky = np.where(m[..., None], np.array(hx(c)[:3]) * (1 - t) + np.array(hx(e)[:3]) * t, sky)
fb = lambda k, s: noise(W, H, s, k, True) * .55 + noise(W, H, s // 2, k + 1, True) * .3 + noise(W, H, s // 4, k + 2, True) * .15
xx = np.mgrid[0:H, 0:W][1]
band = np.exp(-((yy - (.21 + .09 * np.sin(xx / W * 2 * math.pi * 2 + 1))) / .085) ** 2); neb = band * np.clip((fb(11, 64) - .33) * 2.6, 0, 1) + .35 * np.clip((fb(21, 128) - .5) * 3, 0, 1) * np.clip((.44 - yy) * 7, 0, 1); fil = np.clip((1 - np.abs(fb(31, 64) * 2 - 1) - .86) * 5, 0, 1) * band * np.clip((fb(71, 64) - .4) * 3, 0, 1) * .6
sky += neb[..., None] * np.array([150, 50, 190]) + fil[..., None] * np.array([110, 80, 90])
st = rng.random((H, W)); bright = (st > 1 - .003 * np.sin(yy * math.pi)) & (yy < .47); sky[bright] = sky[bright] * .3 + np.array([235, 215, 255]) * .75
cl = fb(41, 128) * .6 + fb(51, 32) * .4; clo = np.clip((cl - .42) * 4, 0, 1) * np.clip((yy - .5) * 14, 0, 1); sky = sky * (1 - .5 * clo[..., None]) + np.array([214, 160, 236]) * .5 * clo[..., None]
hi = np.clip((fb(61, 64) - .56) * 5, 0, 1) * np.exp(-((yy - .455) / .035) ** 2); sky = sky * (1 - .6 * hi[..., None]) + np.array([240, 150, 214]) * .6 * hi[..., None]
sky = np.clip(np.round(sky / 6) * 6, 0, 255).astype(np.uint8); os.makedirs(A + 'textures/environment', exist_ok=True); Image.fromarray(sky).resize((512, 256), Image.BOX).resize((1024, 512), Image.NEAREST).save(A + 'textures/environment/astral_sky.png', optimize=True)

w(D + 'dimension_type/astral.json', {'ambient_light': .32, 'attributes': {'neoforge:custom_skybox': 'realms_elite:astral',
    'minecraft:gameplay/bed_rule': {'can_set_spawn': 'never', 'can_sleep': 'never'}, 'minecraft:gameplay/respawn_anchor_works': False, 'minecraft:visual/ambient_light_color': '#3a2c55', 'minecraft:visual/cloud_color': '#c0b880e0', 'minecraft:visual/cloud_height': 44.0,
    'minecraft:visual/fog_color': '#7a45b4', 'minecraft:visual/sky_color': '#3a1580', 'minecraft:visual/sky_light_color': '#c9a4ff', 'minecraft:visual/sky_light_factor': .62, 'minecraft:visual/fog_start_distance': 90.0, 'minecraft:visual/fog_end_distance': 620.0,
    'minecraft:audio/background_music': {'default': {'min_delay': 3000, 'max_delay': 9000, 'replace_current_music': True, 'sound': 'minecraft:music.end'}},
    'minecraft:visual/ambient_particles': [{'particle': {'type': 'minecraft:end_rod'}, 'probability': .0009}, {'particle': {'type': 'minecraft:reverse_portal'}, 'probability': .0012}]},
    'coordinate_scale': 1.0, 'default_clock': 'minecraft:overworld', 'has_ceiling': False, 'has_ender_dragon_fight': False, 'has_fixed_time': True, 'has_skylight': True, 'height': 256, 'infiniburn': '#minecraft:infiniburn_overworld', 'logical_height': 256, 'min_y': 0, 'monster_spawn_block_light_limit': 0, 'monster_spawn_light_level': 0, 'skybox': 'overworld'})
w(D + 'dimension/astral.json', {'type': 'realms_elite:astral', 'generator': {'type': 'realms_elite:astral', 'biome_source': {'type': 'minecraft:fixed', 'biome': 'realms_elite:astral'}}})
w(D + 'worldgen/biome/astral.json', {'attributes': {}, 'carvers': [], 'downfall': .5, 'temperature': .7, 'has_precipitation': False, 'effects': {'water_color': '#5a3fd0', 'grass_color': '#4f7f45', 'foliage_color': '#3f7040'}, 'features': [], 'spawn_costs': {}, 'spawners': {}})
for f, t in (('sk_sk', {'star_window': 'Hviezdne okno', 'moth_window': 'Vitráž mory', 'astral_lantern': 'Astrálny lampáš', 'strip_light': 'Svetelný pás', 'lavender': 'Levanduľa', 'wisteria': 'Vistéria', 'astral_gate': 'Brána Astrálu', 'throne': 'Trón zakladateľa', 'hall_chair': 'Kreslo člena Elity', 'hall_table': 'Stôl siedmich', 'astral_vault': 'Trezor zakladateľa'}),
             ('en_us', {'star_window': 'Star Window', 'moth_window': 'Moth Stained Glass', 'astral_lantern': 'Astral Lantern', 'strip_light': 'Light Strip', 'lavender': 'Lavender', 'wisteria': 'Wisteria', 'astral_gate': 'Astral Gate', 'throne': "Founder's Throne", 'hall_chair': 'Elite Seat', 'hall_table': 'Table of the Seven', 'astral_vault': "Founder's Vault"})):
    p = A + f'lang/{f}.json'; j = json.load(open(p)); j.update({'block.realms_elite.' + k: v for k, v in t.items()}); sk = f == 'sk_sk'
    j.update({'realms_elite.astral.vault.locked': 'Trezor pozná len ruku zakladateľa.' if sk else 'The vault knows only the founder.', 'realms_elite.astral.throne.locked': 'Na trón si sadne len zakladateľ.' if sk else 'Only the founder may sit here.', 'realms_elite.astral.spared': 'Nezomrel si. Prebral si sa na svojom tróne a nič si nestratil. Bránou sa vrátiš domov.' if sk else 'You did not die. You awake on your throne and lost nothing. The gate leads home.',
        'realms_elite.screen.astral.enter': 'Vstúpiť do Astrálu' if sk else 'Enter the Astral', 'realms_elite.screen.astral.leave': 'Vrátiť sa do sveta' if sk else 'Return to the world', 'realms_elite.guide.astral': 'Vstúp do Astrálu' if sk else 'Enter the Astral', 'realms_elite.guide.astral.text': 'V okne Elita na záložke Elita je vchod do tvojho sveta: palác na lietajúcom ostrove, sieň siedmich a skleník so všetkými druhmi. Pod trónom máš trezor, ktorý neotvorí nikto iný. Späť ťa vráti brána pred palácom.' if sk else 'The Elite tab of your window leads to your world: a palace on a floating island, the hall of the seven and a greenhouse with every species. Your vault lies under the throne. The gate in front of the palace leads back.', 'realms_elite.guide.astral.where': 'Ak ťa niečo zabije, preberieš sa na tróne a nič nestratíš.' if sk else 'If something kills you, you wake on the throne and lose nothing.'})
    open(p, 'w').write(json.dumps(j, ensure_ascii=False, indent=2) + '\n')
