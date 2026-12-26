"""python3 mesh.py <výstup mesh.cjs> [mená]: hladké modely ľudí kultu vloží do modu Religion (kostra, ohyb látky, textúra, svietiaca maska).

Koncept má postavu tvárou do +z a výšku 40; hra ju chce tvárou do −z a v bodoch modelu, preto sa otočí o pol kruhu a zmenší.
"""
import json, pathlib, sys
from PIL import Image, ImageChops
src = pathlib.Path(sys.argv[1]); res = pathlib.Path(__file__).parents[3] / 'religion/src/main/resources/assets/realms_religion'
S = 96 / 39.6 / 3  # konceptová jednotka -> bod modelu


def at(x, y, z): return [round(-x * S, 2), round(y * S, 2), round(-z * S, 2)]


def paint(im, n):
    lift = [round(255 * (v / 255) ** .72) for v in range(256)]; im = im.point(lift * 3 + list(range(256)))  # hra svieti slabšie než ateliér, tmavé látky by splynuli do čiernej
    if n.startswith('dimen_'):  # teplé svetlo lampášov by striebro a modrú zafarbilo do béžovej, preto sú v textúre chladnejšie
        r, g, b, a = im.split(); cold = ImageChops.subtract(b, r, 1, 14).point(lambda v: 255 if v else 0)
        im = Image.composite(Image.merge('RGBA', (r.point(lambda v: round(v * .8)), g.point(lambda v: round(v * .93)), b.point(lambda v: min(255, round(v * 1.18))), a)), im, cold)
    if n.startswith('phantom_'):  # biely porcelán a čierna bez nádychu do fialova
        rgb = im.convert('RGB'); L = rgb.convert('L'); r, g, b = rgb.split()
        grey = ImageChops.subtract(ImageChops.lighter(ImageChops.lighter(r, g), b), ImageChops.darker(ImageChops.darker(r, g), b)).point(lambda v: 255 if v < 52 else 0)
        im = Image.composite(Image.merge('RGBA', (L.point(lambda v: round(v * .98)), L.point(lambda v: round(v * .97)), L.point(lambda v: min(255, round(v * 1.01))), im.getchannel('A'))), im, grey)
    return im


def main():
    for d in ('mesh', 'textures/entity/cult'): (res / d).mkdir(parents=True, exist_ok=True)
    names = sys.argv[2].split(',') if len(sys.argv) > 2 else [p.stem for p in sorted(src.glob('*.json'))]
    for n in names:
        m = json.loads((src / f'{n}.json').read_text()); quads = {}
        for k, L in m['bones'].items():
            out = quads[k] = []
            for i in range(0, len(L), 23):
                q = L[i:i + 23]; out += [-q[0], q[1], -q[2]]
                for v in range(4): x, y, z, a, b = q[3 + v * 5:8 + v * 5]; out += [round(-x * S), round(y * S), round(-z * S), a, b]
        j = m['joints']
        if not j:  # koncept má ruky z jedného kusu, hýbu sa celé od ramena
            for s in 'lr': quads['arm_' + s] = quads.pop('hand_' + s)
        side = {s: j.get(s) or [[x * (1 if s == 'l' else -1), y, z] for x, y, z in ((6.7, 28, 0), (10.4, 20.4, 2), (9, 18, 8))] for s in 'lr'}
        bone = lambda name, parent, pivot, bends=(): {'name': name, **({'parent': parent} if parent else {}), 'pivot': at(*pivot), **({'bends': [{'by': b, 'from': round(f * S, 2), 'to': round(t * S, 2)} for b, f, t in bends]} if bends else {}), **({'quads': quads.pop(name)} if name in quads else {})}
        bones = [bone('root', None, (0, 0, 0)), bone('body', 'root', (0, 17, 0), (('hem', 11, 7), ('robe', 17.5, 1))), bone('robe', 'body', (0, 17, 0)), bone('hem', 'body', (0, 9.5, 2.5)), bone('back', 'body', (0, 24, -6)),
                 bone('head', 'body', (0, 31, 0)), bone('cape', 'body', (0, 28, -3.8), (('train', 12, 7),)), bone('train', 'cape', (0, 9.5, -6))]
        for s in 'lr':
            x = 2.3 if s == 'l' else -2.3; sh, el, wr = side[s]
            bones += [bone('leg_' + s, 'root', (x, 17, 0), (('shin_' + s, 10.5, 8),)), bone('shin_' + s, 'leg_' + s, (x, 9.25, 0)), bone('arm_' + s, 'body', sh), bone('fore_' + s, 'arm_' + s, el), bone('hand_' + s, 'fore_' + s, wr)]
        assert not quads, (n, quads.keys())
        (res / f'mesh/{n}.json').write_text(json.dumps({'width': m['W'], 'height': m['H'], 'bones': bones}, separators=(',', ':')) + '\n')
        im = Image.frombytes('RGBA', (m['W'], m['H']), (src / f'{n}.rgba').read_bytes()); paint(im, n).save(res / f'textures/entity/cult/{n}.png', optimize=True)
        Image.frombytes('RGBA', (m['W'], m['H']), (src / f'{n}_glow.rgba').read_bytes()).save(res / f'textures/entity/cult/{n}_glowmask.png', optimize=True)
        # Čo potrebujú vedieť pohyby (tools/art/motion/kult.py): či ruky držia jednu vec a ktorá ruka má palicu až po zem.
        staff = ''.join(s for s in 'lr' if min(m['low'].get('hand_' + s, 9), m['low'].get('arm_' + s, 9)) < 4)
        yield n, {'both': m['both'], 'staff': staff}


if __name__ == '__main__':
    f = pathlib.Path(__file__).with_name('people.json'); known = json.loads(f.read_text()) if f.exists() else {}
    known.update(main()); f.write_text('{\n' + ',\n'.join(f'  "{k}": {json.dumps(v)}' for k, v in sorted(known.items())) + '\n}\n'); print(f.read_text())
