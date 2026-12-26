"""python3 amoky.py: sedemnásť amokov Argosa (amoky/models.mjs) vloží do modu Elite: kostry, textúry a pohyby pre GeckoLib.
Pohyby sa v hre volajú všade rovnako: pokoj, chod, moc."""
import json, pathlib, shutil, subprocess
from cas import usporiadaj
here = pathlib.Path(__file__).parent / 'amoky'; res = here.parents[3] / 'elite/src/main/resources/assets/realms_elite'
subprocess.run(['node', 'models.mjs'], cwd=here, check=True)
for d in ('geckolib/models/entity/amok', 'geckolib/animations/entity/amok', 'textures/entity/amok'): (res / d).mkdir(parents=True, exist_ok=True)
SHOWN = {'behemoth', 'behemoth_zurivy', 'butler', 'dare', 'doctor', 'doomsday', 'idol', 'kufor', 'lodger', 'midas', 'muse', 'pierko', 'pozierac', 'red_moon', 'red_moon_lusk', 'red_moon_zmazanie', 'ripper', 'saint', 'sentidouble', 'slayer', 'theatre', 'widow'}
sizes = {}
for n in sorted(SHOWN):
    p = here / 'out' / f'{n}.geo.json'
    shutil.copy(p, res / f'geckolib/models/entity/amok/{n}.geo.json')
    a = json.loads((here / 'out' / f'{n}.animation.json').read_text()); out = {}
    for k, v in a['animations'].items():
        name = 'pokoj' if k == 'pokoj' else 'chod' if k in ('chôdza', 'beh') else 'moc'
        if name == 'moc': v['loop'] = False
        out.setdefault(name, v)
    a['animations'] = usporiadaj(out)
    (res / f'geckolib/animations/entity/amok/{n}.animation.json').write_text(json.dumps(a, ensure_ascii=False, separators=(',', ':')) + '\n')
    for s in ('', '_glowmask'): shutil.copy(here / 'out' / f'{n}{s}.png', res / f'textures/entity/amok/{n}{s}.png')
    g = json.loads(p.read_text())['minecraft:geometry'][0]; c = [q for b in g['bones'] for q in b.get('cubes', [])]
    lo = [min(q['origin'][i] for q in c) for i in range(3)]; hi = [max(q['origin'][i] + q['size'][i] for q in c) for i in range(3)]
    sizes[n] = [round((h - l) / 16, 2) for l, h in zip(lo, hi)], {k: v.get('animation_length') for k, v in out.items()}
for n, s in sizes.items(): print(n, *s)
