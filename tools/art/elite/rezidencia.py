"""Bloky rezidencie na Dvore Siedmich: jantárové okná a lampáše, mreža klietkového výťahu, nočná obloha kupoly, domčeky na mape mesta a kamenné
textúry sôch. Sochy používajú modely akumov a amokov, svietia im len oči.
python3 tools/art/elite/rezidencia.py   (správanie: sk.realms.elite.astral.AstralBlocks a StatueBlock)"""
import glob, json, os, random
from PIL import Image

AS, DA = 'elite/src/main/resources/assets/realms_elite/', 'elite/src/main/resources/data/realms_elite/'
R = random.Random(11)
T = lambda n: f'realms_elite:block/residence/{n}'


def write(p, o): os.makedirs(os.path.dirname(p), exist_ok=True); open(p, 'w').write(json.dumps(o, ensure_ascii=False, separators=(',', ':')) + '\n')
def tex(name, fn, w=16, h=16):
    im = Image.new('RGBA', (w, h))
    for x in range(w):
        for y in range(h):
            c = fn(x, y); im.putpixel((x, y), tuple(max(0, min(255, int(v))) for v in (c if len(c) == 4 else (*c, 255))))
    os.makedirs(AS + 'textures/block/residence', exist_ok=True); im.save(AS + f'textures/block/residence/{name}.png')
def shade(c, k): return tuple(v * k for v in c)
def el(a, b, t, em=0, uv=None):
    o = {'from': list(a), 'to': list(b), 'faces': {f: {'texture': t, **({'uv': uv} if uv else {})} for f in ('north', 'south', 'east', 'west', 'up', 'down')}}
    if em: o['light_emission'] = em; o['shade'] = False
    return o
def model(n, o): write(AS + f'models/block/{n}.json', o)
def item(n, m): write(AS + f'items/{n}.json', {'model': {'type': 'minecraft:model', 'model': 'realms_elite:block/' + m}})
def loot(n): write(DA + f'loot_table/blocks/{n}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'realms_elite:{n}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


AMBER, LEAD, GOLD, IRON = (238, 164, 70), (58, 38, 26), (184, 140, 66), (40, 38, 44)
tex('amber_window', lambda x, y: LEAD if x in (0, 8) or y in (0, 8) else shade(AMBER, 1.08 - .05 * ((x // 8 + y // 8) % 2) + (.06 if x % 8 == 1 or y % 8 == 1 else 0) + R.uniform(-.02, .02)))
tex('amber_glow', lambda x, y: shade((255, 212, 128), 1.06 - .014 * ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** .5 * 1.6))
tex('iron', lambda x, y: shade(IRON, 1.25 if y == 0 else 1 + R.uniform(-.05, .05)))
tex('brass', lambda x, y: shade(GOLD, 1.18 if x == 0 or y == 0 else .8 if x == 15 or y == 15 else 1 + R.uniform(-.03, .03)))
tex('cage', lambda x, y: shade(GOLD, 1.15 if x % 4 == 1 or y % 8 == 3 else .8) if x % 4 in (1, 2) or y % 8 in (3, 4) else (0, 0, 0, 0))
STARS = [[(3, 4), (12, 11)], [(8, 2), (2, 13), (13, 7)], [], [(6, 9)]]
for i, stars in enumerate(STARS): tex(f'sky_{i}', lambda x, y: (236, 236, 255) if (x, y) in stars else shade((24, 30, 78), 1 + .06 * ((x // 4 + y // 4) % 2) + R.uniform(-.03, .03)))
tex('wall', lambda x, y: shade((176, 164, 146), 1 + R.uniform(-.04, .04))); tex('roof_0', lambda x, y: shade((104, 54, 44), .85 if y % 4 == 0 else 1)); tex('roof_1', lambda x, y: shade((62, 58, 66), .85 if y % 4 == 0 else 1))

model('amber_window', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T('amber_window')}}); write(AS + 'blockstates/amber_window.json', {'variants': {'': {'model': 'realms_elite:block/amber_window'}}}); item('amber_window', 'amber_window')
model('amber_lantern', {'parent': 'minecraft:block/block', 'textures': {'g': T('amber_glow'), 'i': T('iron'), 'b': T('brass'), 'particle': T('iron')}, 'elements': [
    el((3, 0, 3), (13, 1.5, 13), '#i'), el((4.5, 1.5, 4.5), (11.5, 10, 11.5), '#g', 15), *[el((x, 1.5, z), (x + 1, 10, z + 1), '#b') for x in (4, 11) for z in (4, 11)], el((3, 10, 3), (13, 11.5, 13), '#i'), el((5, 11.5, 5), (11, 12.5, 11), '#i'), el((7, 12.5, 7), (9, 14, 9), '#b')]})
write(AS + 'blockstates/amber_lantern.json', {'variants': {'': {'model': 'realms_elite:block/amber_lantern'}}}); item('amber_lantern', 'amber_lantern')
for i in range(4): model(f'star_vault_{i}', {'parent': 'minecraft:block/cube_all', 'textures': {'all': T(f'sky_{i}')}})
write(AS + 'blockstates/star_vault.json', {'variants': {'': [{'model': f'realms_elite:block/star_vault_{i}', 'weight': w} for i, w in enumerate((2, 2, 4, 3))]}}); item('star_vault', 'star_vault_1')
# Mreža klietky: tenká vodorovne aj zvislo, napája sa na susedov ako železné mreže
for n, a, b in (('post', (7.5, 0, 7.5), (8.5, 16, 8.5)), ('side', (7.75, 0, 0), (8.25, 16, 8))):
    model('lift_cage_' + n, {'ambientocclusion': False, 'textures': {'t': T('brass' if n == 'post' else 'cage'), 'particle': T('brass')}, 'elements': [el(a, b, '#t') if n == 'post' else {'from': list(a), 'to': list(b), 'faces': {f: {'texture': '#t', 'uv': [0, 0, 8, 16]} for f in ('east', 'west')}}]})
write(AS + 'blockstates/lift_cage.json', {'multipart': [{'when': {k: 'false' for k in ('north', 'east', 'south', 'west')}, 'apply': {'model': 'realms_elite:block/lift_cage_post'}}] + [{'when': {f: 'true'}, 'apply': {'model': 'realms_elite:block/lift_cage_side', **({'y': r} if r else {})}} for f, r in (('north', 0), ('east', 90), ('south', 180), ('west', 270))]})
write(AS + 'models/item/lift_cage.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': T('cage')}}); write(AS + 'items/lift_cage.json', {'model': {'type': 'minecraft:model', 'model': 'realms_elite:item/lift_cage'}})
# Mesto na stole: štyri skupiny domčekov
def house(x, z, w, d, h, r): return [el((x, 0, z), (x + w, h, z + d), '#w'), el((x - .4, h, z - .4), (x + w + .4, h + 1, z + d + .4), f'#r{r}'), el((x + .6, h + 1, z + .6), (x + w - .6, h + 2, z + d - .6), f'#r{r}'), el((x + w / 2 - .5, 1.2, z - .1), (x + w / 2 + .5, 2.4, z), '#g', 13)]
for i, hs in enumerate(([(2, 2, 5, 4, 4, 0), (9, 8, 5, 5, 3, 1)], [(3, 3, 4, 4, 7, 1), (9, 3, 5, 4, 3, 0), (4, 10, 6, 4, 3, 0)], [(2, 8, 5, 5, 3, 0), (10, 2, 4, 5, 5, 1)], [(4, 4, 8, 7, 4, 1), (6.5, 6, 3, 3, 9, 1)])):
    model(f'map_house_{i}', {'parent': 'minecraft:block/block', 'textures': {'w': T('wall'), 'r0': T('roof_0'), 'r1': T('roof_1'), 'g': T('amber_glow'), 'particle': T('wall')}, 'elements': [e for h in hs for e in house(*h)]})
write(AS + 'blockstates/map_house.json', {'variants': {f'part={i}': {'model': f'realms_elite:block/map_house_{i}'} for i in range(4)}}); item('map_house', 'map_house_1')
write(AS + 'blockstates/statue.json', {'variants': {'': {'model': 'realms_elite:block/statue'}}}); model('statue', {'textures': {'particle': 'minecraft:block/polished_deepslate'}})
for n in ('amber_window', 'amber_lantern', 'star_vault', 'lift_cage', 'map_house'): loot(n)

# ------------------------------------------------------------------ sochy: textúra tela v dvoch tónoch kameňa, oči svietia ďalej
LOW, MID, TOP = (38, 33, 33), (104, 92, 84), (196, 178, 158)
def stone(v): k = v / 255; a, b, t = (LOW, MID, k * 2) if k < .5 else (MID, TOP, k * 2 - 1); return tuple(int(p + (q - p) * t) for p, q in zip(a, b))
RAMP = [stone(v) for v in range(256)]
for f in sorted(glob.glob(AS + 'textures/entity/akuma/*.png') + glob.glob(AS + 'textures/entity/amok/*.png')):
    n = os.path.basename(f)
    if n.endswith('_b.png') or '_b_glowmask' in n or n.split('.')[0].replace('_glowmask', '') in ('kufor', 'pierko', 'red_moon', 'red_moon_lusk', 'red_moon_zmazanie', 'behemoth_zurivy'): continue
    im = Image.open(f).convert('RGBA')
    if not n.endswith('_glowmask.png'):
        g = im.convert('RGB').convert('L'); lo, hi = [v for v in (sorted(p for p, a in zip(g.getdata(), im.getchannel('A').getdata()) if a) or [0, 255])][:: max(1, sum(1 for a in im.getchannel('A').getdata() if a) - 1)][:2]
        out = Image.new('RGBA', im.size); out.putdata([(*RAMP[min(255, max(0, int((p - lo) * 235 / max(1, hi - lo)) + 14))], a) for p, a in zip(g.getdata(), im.getchannel('A').getdata())]); im = out
    p = AS + 'textures/entity/statue/' + f.split('textures/entity/')[1]; os.makedirs(os.path.dirname(p), exist_ok=True); im.save(p)

NAMES = {'amber_window': ('Jantárové okno', 'Amber Window'), 'amber_lantern': ('Jantárový lampáš', 'Amber Lantern'), 'star_vault': ('Nočná obloha', 'Starry Vault'), 'lift_cage': ('Mreža výťahu', 'Lift Cage'), 'map_house': ('Mesto na mape', 'Map Houses'), 'statue': ('Socha', 'Statue')}
MORE = {'realms_elite.home.floor.4': ('Sieň amokov', 'Hall of Amoks'), 'realms_elite.home.floor.5': ('Súkromné poschodie: kabinet, knižnica, jedáleň, spálňa, kúpele', 'Private floor: study, library, dining room, bedroom, baths'), 'realms_elite.home.floor.6': ('Sieň siedmich', 'Hall of Seven'),
    'realms_elite.statue.weak': ('Slabina: %s', 'Weakness: %s'), 'realms_elite.astral.moved': ('Veci zo starého trezora sú v knižnici rezidencie.', 'Items from the old vault are in the residence library.')}
for i, l in enumerate(('sk_sk', 'en_us')):
    p = AS + f'lang/{l}.json'; j = json.load(open(p)); j.update({'block.realms_elite.' + k: v[i] for k, v in NAMES.items()}); j.update({k: v[i] for k, v in MORE.items()}); open(p, 'w').write(json.dumps(j, ensure_ascii=False, indent=2) + '\n')
