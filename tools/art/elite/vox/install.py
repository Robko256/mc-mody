"""python3 install.py [názov...]: zapečené modely z out/ dá do modu Elite (assets/realms_elite/voxel a textures/voxel)."""
import json, pathlib, shutil, sys
from PIL import Image, ImageEnhance
here = pathlib.Path(__file__).parent; res = here.parents[3] / 'elite/src/main/resources/assets/realms_elite'
ASTRAL = tuple(f'astral_{n}{s}' for n in ('tien', 'hvezdar', 'hmlovina') for s in ('', '_balanced'))  # sklo má byť v hre svetlejšie
names = sys.argv[1:] or sorted(p.stem for p in (here / "out").glob("*.json"))
for n in names:
    j = json.loads((here / f'out/{n}.json').read_text()); (res / 'voxel').mkdir(exist_ok=True); (res / 'textures/voxel').mkdir(exist_ok=True)
    shutil.copyfile(here / f'out/{n}.json', res / f'voxel/{n}.json')
    for s in ('', '_glow'):
        im = Image.frombytes('RGBA', (j['width'], j['height']), (here / f'out/{n}{s}.rgba').read_bytes())
        if not s and n in ('mask', 'coat', 'mask_balanced', 'coat_balanced', 'cane', 'throne', 'chair', 'table') + ASTRAL:  # hra svieti slabšie než ateliér v náhľade, tmavé látky by splynuli do čiernej
            lift = [round(255 * (v / 255) ** (.66 if n in ASTRAL else .74)) for v in range(256)]; im = im.point(lift * 3 + list(range(256)))
        if n.endswith('_balanced'):  # veľké plochy bez obrysov potrebujú v hre sýtejšiu farbu
            rgb = ImageEnhance.Color(im.convert('RGB')).enhance(1.45); rgb.putalpha(im.getchannel('A')); im = rgb
        im.save(res / f'textures/voxel/{n}{s}.png', optimize=True)
if not sys.argv[1:]:
    for p in (here / 'out').glob('swarm_*.rgba'): Image.frombytes('RGBA', (32, 32), p.read_bytes()).save(res / f'textures/particle/{p.stem}.png')
