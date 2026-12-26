"""python3 akumy.py [zdroj]: dvadsaťosem akumov Argosa vloží do modu Elite: kostry, textúry a pohyby pre GeckoLib.
Zdroj sú modely z akumy/zdroj; z priečinka návrhu sa berú pri prvom vložení. Pohyby sa v hre volajú všade rovnako:
pokoj, chod, moc (na cieľ), velka (na celé mesto) a let (len nočný páv). Prípona _b je druhé pohlavie."""
import json, pathlib, shutil, sys
from cas import usporiadaj
here = pathlib.Path(__file__).parent / 'akumy' / 'zdroj'; res = here.parents[4] / 'elite/src/main/resources/assets/realms_elite'
BOTH = 'governess bride martyr majority overtime rematch forecast postscript blueprint montecristo strings frostbite gorgon stitched hyde verbatim undertow plusone freefall sisyphus'.split()
ONE = 'blackout elder bastion cerberus insomnia echo heist pav_noc'.split()
WALK = {'chôdza', 'beh', 'ide', 'kĺže', 'letí', 'doručuje', 'kráča', 'padá hore', 'plazí sa', 'pláva', 'visí a ide', 'krivý krok', 'zakráda sa', 'beh beštie', 'beží'}
OWN = {'hyde': {'otočí sa': 'moc', 'beštia': 'velka'}, 'pav_noc': {'let': 'let'}, 'echo': {'let': 'chod'}}
SWAP = ('strings', 'gorgon')  # tu je pôvodná kresba žena, v hre má príponu _b vždy žena
names = BOTH + [n + '_b' for n in BOTH] + ONE
if len(sys.argv) > 1:
    here.mkdir(parents=True, exist_ok=True)
    for n in names:
        src = next(pathlib.Path(sys.argv[1]) / d for d in ('ludia/pohlavia/subory', 'vseobecni/subory', 'ludia/subory', 'tvory/subory') if (pathlib.Path(sys.argv[1]) / d / f'{n}.geo.json').exists())
        for s in ('.geo.json', '.animation.json', '.png', '_glowmask.png'): shutil.copy(src / (n + s), here / (n + s))
for d in ('geckolib/models/entity/akuma', 'geckolib/animations/entity/akuma', 'textures/entity/akuma'): (res / d).mkdir(parents=True, exist_ok=True)
for n in names:
    m = n if n.removesuffix('_b') not in SWAP else n.removesuffix('_b') if n.endswith('_b') else n + '_b'
    a = json.loads((here / f'{n}.animation.json').read_text()); out = {}
    for i, (k, v) in enumerate(a['animations'].items()):
        own = OWN.get(n.removesuffix('_b'), {}).get(k)
        name = own or ('pokoj' if i == 0 and not (n == 'pav_noc') or k == 'pokoj' else 'chod' if k in WALK else 'velka' if 'moc' in out else 'moc')
        if name in ('moc', 'velka'): v['loop'] = False
        out.setdefault(name, v)
    # Kto vlastnú chôdzu nemá, kĺže v pokoji.
    out.setdefault('chod', out['pokoj'])
    a['animations'] = usporiadaj(out)
    (res / f'geckolib/animations/entity/akuma/{m}.animation.json').write_text(json.dumps(a, ensure_ascii=False, separators=(',', ':')) + '\n')
    shutil.copy(here / f'{n}.geo.json', res / f'geckolib/models/entity/akuma/{m}.geo.json')
    for s in ('', '_glowmask'): shutil.copy(here / f'{n}{s}.png', res / f'textures/entity/akuma/{m}{s}.png')
    g = json.loads((here / f'{n}.geo.json').read_text())['minecraft:geometry'][0]; c = [q for b in g['bones'] for q in b.get('cubes', [])]
    lo = [min(q['origin'][i] for q in c) for i in range(3)]; hi = [max(q['origin'][i] + q['size'][i] for q in c) for i in range(3)]
    if not n.endswith('_b'): print(n, [round((h - l) / 16, 2) for l, h in zip(lo, hi)], [b['name'] for b in g['bones'] if 'head' in b['name'] or 'hlava' in b['name']], {k: v.get('animation_length') for k, v in out.items()})
