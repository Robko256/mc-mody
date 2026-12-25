"""python3 install.py <výstup modelov> [<priečinok s portrétmi>]: modely z people.cjs a furniture.mjs dá do modu Religion.
Portréty do okna: tools/art/elite/vox/shot.cjs s parametrami bg=none&floor=0, súbory p_<meno>.png."""
import json, pathlib, shutil, sys
from PIL import Image, ImageChops
src = pathlib.Path(sys.argv[1]); res = pathlib.Path(__file__).parents[3] / 'religion/src/main/resources/assets/realms_religion'
for d in ('voxel', 'textures/voxel', 'textures/gui'): (res / d).mkdir(parents=True, exist_ok=True)
for p in sorted(src.glob('*.json')):
    n = p.stem; j = json.loads(p.read_text()); shutil.copyfile(p, res / f'voxel/{n}.json')
    for s in ('', '_glow'):
        im = Image.frombytes('RGBA', (j['width'], j['height']), (src / f'{n}{s}.rgba').read_bytes())
        if not s:  # hra svieti slabšie než ateliér v náhľade, tmavé látky by splynuli do čiernej
            lift = [round(255 * (v / 255) ** .74) for v in range(256)]; im = im.point(lift * 3 + list(range(256)))
        if n.startswith('dimen_') and not s:  # teplé svetlo lampášov by striebro a modrú zafarbilo do béžovej, preto sú v textúre chladnejšie
            r, g, b, a = im.split(); cold = ImageChops.subtract(b, r, 1, 14).point(lambda v: 255 if v else 0)
            im = Image.composite(Image.merge('RGBA', (r.point(lambda v: round(v * .8)), g.point(lambda v: round(v * .93)), b.point(lambda v: min(255, round(v * 1.18))), a)), im, cold)
        if n.startswith('phantom_') and not s:  # z toho istého dôvodu je biely porcelán a čierna v textúre trochu do fialova, v krypte potom vyjde čisto
            rgb = im.convert('RGB'); L = rgb.convert('L'); r, g, b = rgb.split()
            grey = ImageChops.subtract(ImageChops.lighter(ImageChops.lighter(r, g), b), ImageChops.darker(ImageChops.darker(r, g), b)).point(lambda v: 255 if v < 52 else 0)
            im = Image.composite(Image.merge('RGBA', (L.point(lambda v: round(v * .98)), L.point(lambda v: round(v * .97)), L.point(lambda v: min(255, round(v * 1.01))), im.getchannel('A'))), im, grey)
        im.save(res / f'textures/voxel/{n}{s}.png', optimize=True)
for p in (pathlib.Path(sys.argv[2]).glob('p_*.png') if len(sys.argv) > 2 else ()):
    im = Image.open(p).convert('RGBA'); im = im.crop(im.getbbox()); k = 144 / im.height; im = im.resize((round(im.width * k), 144), Image.LANCZOS)
    o = Image.new('RGBA', (128, 144)); o.alpha_composite(im.crop((max(0, im.width - 128) // 2, 0, max(0, im.width - 128) // 2 + min(128, im.width), 144)), (max(0, 128 - im.width) // 2, 0)); o.save(res / f'textures/gui/{p.stem[2:]}.png', optimize=True)
    (res / f'textures/gui/{p.stem[2:]}.png.mcmeta').write_text('{"texture":{"blur":true}}\n')
for shot, item in (('i_seal', 'crypt_seal'), ('i_necro_seal', 'necro_crypt_seal'), ('i_judge_seal', 'judge_crypt_seal'), ('i_dimen_seal', 'dimen_crypt_seal'), ('i_phantom_seal', 'phantom_crypt_seal')):  # ikony pečatí do inventára
    if len(sys.argv) < 3 or not (f := pathlib.Path(sys.argv[2]) / f'{shot}.png').exists(): continue
    im = Image.open(f).convert('RGBA'); im = im.crop(im.getbbox()); im.thumbnail((32, 32), Image.LANCZOS); o = Image.new('RGBA', (32, 32)); o.alpha_composite(im, ((32 - im.width) // 2, (32 - im.height) // 2))
    a = o.getchannel('A').point(lambda v: 255 if v > 110 else 0); o.putalpha(a); (res / 'textures/item').mkdir(exist_ok=True); o.save(res / f'textures/item/{item}.png')
W, L, D, K = '#f4ecff', '#c58bff', '#7a3fd0', '#1a1024'
