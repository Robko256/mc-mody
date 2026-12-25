"""python3 install.py <názov>...: zapečené modely z out/ dá do modu Elite (assets/realms_elite/voxel a textures/voxel)."""
import json, pathlib, shutil, sys
from PIL import Image
here = pathlib.Path(__file__).parent; res = here.parents[3] / 'elite/src/main/resources/assets/realms_elite'
for n in sys.argv[1:]:
    j = json.loads((here / f'out/{n}.json').read_text()); (res / 'voxel').mkdir(exist_ok=True); (res / 'textures/voxel').mkdir(exist_ok=True)
    shutil.copyfile(here / f'out/{n}.json', res / f'voxel/{n}.json')
    for s in ('', '_glow'):
        im = Image.frombytes('RGBA', (j['width'], j['height']), (here / f'out/{n}{s}.rgba').read_bytes())
        if not s:  # hra svieti slabšie než ateliér v náhľade, tmavé látky by splynuli do čiernej
            lift = [round(255 * (v / 255) ** .74) for v in range(256)]; im = im.point(lift * 3 + list(range(256)))
        im.save(res / f'textures/voxel/{n}{s}.png', optimize=True)
