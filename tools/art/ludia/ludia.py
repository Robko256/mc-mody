"""python3 -I ludia.py <výstup ludia.cjs>: diely ľudí mesta zloží do jednej textúry (textures/entity/people.png) a jedného súboru plôch (people.bin) v Economy.

Súbor číta economy/client/people/PersonMesh. Koncept má postavu tvárou do +z a výšku 39,6; hra ju chce tvárou do −z, y nadol a v bodoch modelu.
"""
import base64, gzip, io, json, pathlib, struct, sys
from PIL import Image
src = pathlib.Path(sys.argv[1]); res = pathlib.Path(__file__).parents[3] / 'economy/src/main/resources/assets/realms_economy'
S = 96 / 39.6 / 3; W = 2048
PIVOT = {'body': (0, 0, 0), 'skirt': (0, 24 - 15.6 * S, 0), 'arm_r': (-5, 2, 0), 'arm_l': (5, 2, 0), 'leg_r': (-1.9, 12, 0), 'leg_l': (1.9, 12, 0), 'head': (0, 0, 0), 'top': (0, 0, 0), 'prop': (0, 24, 0)}
LIFT = [round(255 * (v / 255) ** .86) for v in range(256)]; GREY = [min(255, round(224 * (v / 224) ** .86)) for v in range(256)]  # hra svieti slabšie než ateliér


def area(v):
    a, b, c, d = (p[:3] for p in v)
    def tri(p, q, r):
        u = [q[i] - p[i] for i in range(3)]; w = [r[i] - p[i] for i in range(3)]
        return .5 * sum(x * x for x in (u[1] * w[2] - u[2] * w[1], u[2] * w[0] - u[0] * w[2], u[0] * w[1] - u[1] * w[0])) ** .5
    return tri(a, b, c) + tri(a, c, d)


def main():
    parts = [json.loads(p.read_text()) for p in sorted(src.glob('*.json'))]; isles = {}; place = []
    for m in parts:
        raw = base64.b64decode(m['px']); o = 0; slot = {q['i']: q['s'] for L in m['bones'].values() for q in L}
        for i, (w, h) in enumerate(m['isles']):
            d = raw[o:o + w * h * 4]; o += w * h * 4; k = (w, h, slot.get(i, 0) > 0, d); isles.setdefault(k, None); place.append(k)
    # Najprv vysoké kusy, potom nízke; každý má okolo seba bod rovnakej farby, aby sa farby nemiešali.
    order = sorted(isles, key=lambda k: (-k[1], -k[0])); shelves = []; H = 0
    for k in order:
        w, h = k[0] + 1, k[1] + 1
        s = next((s for s in shelves if s[2] >= h and s[0] + w <= W), None)
        if not s: s = [0, H, h]; shelves.append(s); H += h
        isles[k] = (s[0], s[1]); s[0] += w
    H = -(-H // 64) * 64; im = Image.new('RGBA', (W, H))
    for (w, h, grey, d), at in isles.items(): im.paste(Image.frombytes('RGBA', (w, h), d).transpose(Image.Transpose.FLIP_TOP_BOTTOM).point((GREY if grey else LIFT) * 3 + [0] * 128 + [255] * 128), at)
    out = io.BytesIO(); st = lambda s: out.write(struct.pack('>H', len(s)) + s.encode()); total = 0
    out.write(struct.pack('>HHH', W, H, len(parts))); n = 0
    for m in parts:
        meta, hair = m['meta'], m['kind'] == 'hlava' and m['name'].startswith('vlas_'); at = [isles[place[n + i]] for i in range(len(m['isles']))]; n += len(at); bones = {}
        # Pokrývka zakrýva temeno, keď má hore dosť plochy; potom sa vrch účesu nekreslí.
        cover = sum(area(q['v']) for q in m['bones'].get('head', []) if q['n'][1] > .6 and min(p[1] for p in q['v']) > 37 and max(abs(p[0]) for p in q['v']) < 9) > 22 if m['kind'] == 'odev' else False
        for b, L in m['bones'].items():
            for q in L:
                k = 'top' if hair and sum(p[1] for p in q['v']) / 4 > 37 else b; bones.setdefault(k, []).append(q)
        st(m['kind'] + '_' + m['name'])
        cols = [int(c[1:], 16) for c in m['colors']] + [0xFFFFFF] * (3 - len(m['colors']))
        out.write(struct.pack('>BBBiiiB', cover, cover and meta.get('hair') == 'holo', len(m['colors']), *cols, len(bones)))
        out.write(struct.pack('>BBB', meta.get('hang', 0), meta.get('both', 0), meta.get('pitch', 0)))
        for b, L in bones.items():
            L.sort(key=lambda q: -area(q['v'])); px, py, pz = PIVOT[b]; st(b); total += len(L)
            sizes = [area(q['v']) for q in L]; out.write(struct.pack('>HHH', len(L), sum(a > 1.2 for a in sizes), sum(a > 5 for a in sizes)))
            for q in L:
                nx, ny, nz = q['n']; ix, iy = at[q['i']]; out.write(struct.pack('>bbbB', round(nx * 127), round(-ny * 127), round(-nz * 127), q['s'] | q['l'] << 4))
                w, h = m['isles'][q['i']]
                for x, y, z, u, v in q['v']: u = min(max(u, .07), w - .07); v = min(max(v, .07), h - .07); out.write(struct.pack('>hhhHH', round((x * S - px) * 512), round((24 - y * S - py) * 512), round((-z * S - pz) * 512), round((ix + u) * 16), round((iy + v) * 16)))
    (res / 'textures/entity').mkdir(parents=True, exist_ok=True); im.save(res / 'textures/entity/people.png', optimize=True)
    data = gzip.compress(out.getvalue(), 9, mtime=0); (res / 'people.bin').write_bytes(data)
    print(len(parts), 'dielov', total, 'plôch', im.size, (res / 'textures/entity/people.png').stat().st_size // 1024, 'kB', len(data) // 1024, 'kB')


main()
