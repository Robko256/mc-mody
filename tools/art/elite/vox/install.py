"""python3 install.py [názov...]: zapečené modely z out/ dá do modu Elite (assets/realms_elite/voxel a textures/voxel)."""
import json, pathlib, shutil, sys
from PIL import Image, ImageEnhance
here = pathlib.Path(__file__).parent; res = here.parents[3] / 'elite/src/main/resources/assets/realms_elite'
ASTRAL = ('astral_tien', 'astral_hvezdar', 'astral_hmlovina')  # sklo má byť v hre svetlejšie
GECKO = ('pahrebnik', 'balvanec', 'perorozec', 'sepotka')  # v hre idú cez GeckoLib (geo.py), tu len na obrázky
names = sys.argv[1:] or sorted(p.stem for p in (here / "out").glob("*.json") if p.stem not in GECKO)
for n in names:
    if n == 'svetlo':  # obrazy bez modelu
        for f in (here / 'out').glob('svetlo_*.rgba'):
            name, size = f.stem.rsplit('_', 1); (res / 'textures/svetlo').mkdir(exist_ok=True)
            Image.frombytes('RGBA', tuple(map(int, size.split('x'))), f.read_bytes()).save(res / f'textures/svetlo/{name[7:]}.png', optimize=True)
        continue
    j = json.loads((here / f'out/{n}.json').read_text()); (res / 'voxel').mkdir(exist_ok=True); (res / 'textures/voxel').mkdir(exist_ok=True)
    shutil.copyfile(here / f'out/{n}.json', res / f'voxel/{n}.json')
    for s in ('', '_glow'):
        im = Image.frombytes('RGBA', (j['width'], j['height']), (here / f'out/{n}{s}.rgba').read_bytes())
        if not s and n in ('mask', 'letka', 'cane', 'throne', 'chair', 'table', 'architekt', 'sudca') + ASTRAL:  # hra svieti slabšie než ateliér v náhľade, tmavé látky by splynuli do čiernej
            lift = [round(255 * (v / 255) ** (.66 if n in ASTRAL else .74)) for v in range(256)]; im = im.point(lift * 3 + list(range(256)))
        if n in ASTRAL[:2]:  # veľké plochy bez obrysov potrebujú v hre sýtejšiu farbu
            rgb = ImageEnhance.Color(im.convert('RGB')).enhance(1.45); rgb.putalpha(im.getchannel('A')); im = rgb
        im.save(res / f'textures/voxel/{n}{s}.png', optimize=True)
