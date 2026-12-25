"""python3 geo.py: kostry tvorov (geo.mjs) a ich textúry vloží do modu Elite."""
import json, pathlib, subprocess, tempfile
from PIL import Image
here = pathlib.Path(__file__).parent; res = here.parents[3] / 'elite/src/main/resources/assets/realms_elite'
with tempfile.TemporaryDirectory() as t:
    subprocess.run(['node', str(here / 'geo.mjs'), t], check=True)
    (res / 'geckolib/models/entity').mkdir(parents=True, exist_ok=True); (res / 'textures/entity/beast').mkdir(parents=True, exist_ok=True)
    for p in sorted(pathlib.Path(t).glob('*.geo.json')):
        n = p.name[:-9]; d = json.loads(p.read_text())['minecraft:geometry'][0]['description']
        (res / f'geckolib/models/entity/{p.name}').write_text(p.read_text() + '\n')
        for s in ('', '_glowmask'):
            Image.frombytes('RGBA', (d['texture_width'], d['texture_height']), (pathlib.Path(t) / f'{n}{s}.rgba').read_bytes()).save(res / f'textures/entity/beast/{n}{s}.png', optimize=True)
