"""python3 install.py <výstup modelov> [<priečinok s portrétmi>]: modely z people.cjs a furniture.mjs dá do modu Religion.
Portréty do okna: tools/art/elite/vox/shot.cjs s parametrami bg=none&floor=0, súbory p_<meno>.png."""
import json, pathlib, shutil, sys
from PIL import Image
src = pathlib.Path(sys.argv[1]); res = pathlib.Path(__file__).parents[3] / 'religion/src/main/resources/assets/realms_religion'
for d in ('voxel', 'textures/voxel', 'textures/gui'): (res / d).mkdir(parents=True, exist_ok=True)
for p in sorted(src.glob('*.json')):
    n = p.stem; j = json.loads(p.read_text()); shutil.copyfile(p, res / f'voxel/{n}.json')
    for s in ('', '_glow'):
        im = Image.frombytes('RGBA', (j['width'], j['height']), (src / f'{n}{s}.rgba').read_bytes())
        if not s:  # hra svieti slabšie než ateliér v náhľade, tmavé látky by splynuli do čiernej
            lift = [round(255 * (v / 255) ** .74) for v in range(256)]; im = im.point(lift * 3 + list(range(256)))
        im.save(res / f'textures/voxel/{n}{s}.png', optimize=True)
for p in (pathlib.Path(sys.argv[2]).glob('p_*.png') if len(sys.argv) > 2 else ()):
    im = Image.open(p).convert('RGBA'); im = im.crop(im.getbbox()); k = 144 / im.height; im = im.resize((round(im.width * k), 144), Image.LANCZOS)
    o = Image.new('RGBA', (128, 144)); o.alpha_composite(im.crop((max(0, im.width - 128) // 2, 0, max(0, im.width - 128) // 2 + min(128, im.width), 144)), (max(0, 128 - im.width) // 2, 0)); o.save(res / f'textures/gui/{p.stem[2:]}.png', optimize=True)
    (res / f'textures/gui/{p.stem[2:]}.png.mcmeta').write_text('{"texture":{"blur":true}}\n')
if len(sys.argv) > 2 and (pathlib.Path(sys.argv[2]) / 'i_seal.png').exists():  # ikona pečate do inventára
    im = Image.open(pathlib.Path(sys.argv[2]) / 'i_seal.png').convert('RGBA'); im = im.crop(im.getbbox()); im.thumbnail((32, 32), Image.LANCZOS); o = Image.new('RGBA', (32, 32)); o.alpha_composite(im, ((32 - im.width) // 2, (32 - im.height) // 2))
    a = o.getchannel('A').point(lambda v: 255 if v > 110 else 0); o.putalpha(a); (res / 'textures/item').mkdir(exist_ok=True); o.save(res / 'textures/item/crypt_seal.png')
# Ikony záložiek 24 x 24: mora, ľudia, sviečka v dlaniach, list s pečaťou.
W, L, D, K = '#f4ecff', '#c58bff', '#7a3fd0', '#1a1024'
def icon(name, rows, colors):
    i = Image.new('RGBA', (24, 24))
    for y, r in enumerate(rows):
        for x, c in enumerate(r):
            for q in {x, 23 - x} if len(r) == 12 else {x}:
                if c in colors: i.putpixel((q, y + (24 - len(rows)) // 2), tuple(int(colors[c][k:k + 2], 16) for k in (1, 3, 5)) + (255,))
    i.save(res / f'textures/gui/tab_{name}.png')
C = {'w': W, 'l': L, 'd': D, 'k': K}
icon('cult', ['.........w..', '.wwww.....w.', 'wlllwww...ww', 'wlwwllww..ww', 'wlwwlldlwwww', '.wllldllldww', '.wldllldldww', '..wllddllwww', '...wwllldwww', '...wllldldww', '...wlwwlldww', '...wlwwllwww', '....wllllw.w', '.....wllw..w', '......ww....'], C)
icon('people', ['...........w', '..........ww', '.........wll', '........wlkk', '...ww...wlkk', '..wllw..wwkk', '..wkkw...wll', '..wkkw..wlll', '..wllw.wllll', '.wldlwwlldll', '.wldlwwldldl', '.wldlwwldldl', '.wldlwwldldl', '.wldlwwldldl', '.wwwwwwwwwww'], C)
icon('ready', ['...........w', '..........ww', '..........wl', '.........wll', '..........ww', '...........k', '..........ww', '..........ww', '..........ww', '..w.......ww', '.wlw......ww', '.wllw..wwlww', '..wllwwlllww', '...wlllldlll', '....wllllddl', '.....wwllllw', '.......wwww.'], C)
icon('orders', ['.wwwwwwwwwwwwwwwww...', 'wllwwwwwwwwwwwwwwwww.', 'wldwwwwwwwwwwwwwwwwlw', '.wwwkkkkkkkkkkwwwwwdw', '...wwwwwwwwwwwwwwwww.', '...wwkkkkkkkkkkkkww..', '...wwwwwwwwwwwwwwww..', '...wwkkkkkkkkwwwwww..', '...wwwwwwwwwwwwwwww..', '...wwkkkkkwwwddddww..', '...wwwwwwwwwdlllldw..', '...wwwwwwwwwdlwwld...', '.wwwwwwwwwwwdllllddw.', 'wllllllllllllddddllw.', '.wwwwwwwwwwwwd..dww..', '.............d..d....'], C)
icon('archive', ['.wwwwwwwwwwwwwwww.', 'wllllllllllllllllw', 'wwwwwwwwwwwwwwwwww', '.wkkkkkkkwkkkkkkkw', '.wkdwwdkkwkdwwdkkw', '.wkkkkkkkwkkkkkkkw', '.wwwwwwwwwwwwwwwww', '.wkkkkkkkwlllllllw', '.wkdwwdkkwlwwwwwlw', '.wkkkkkkkwlllllllw', '.wwwwwwwwwwwwwwwww', '.wkkkkkkkwkkkkkkkw', '.wkdwwdkkwkdwwdkkw', '.wkkkkkkkwkkkkkkkw', '.wwwwwwwwwwwwwwwww', '..ww..........ww..'], C)
