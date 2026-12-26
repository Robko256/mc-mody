"""Spoločné stavebné prvky pre ostrov (world.py), izby (rooms.py), miesto stretnutia (meeting.py) a dom vo svete ľudí (home.py)."""
import json, math, struct, sys, zlib
import numpy as np

R, Y0, HH = 184, 8, 192                        # svet x a z v rozsahu -R..R, y v rozsahu Y0..Y0+HH-1
N = 2 * R + 1
G, F = 100, 108                                # výška trávnika a podlahy paláca (posledná plná kocka)
A = np.zeros((N, HH, N), np.uint16)
PAL, IDX = ['minecraft:air'], {'minecraft:air': 0}
rng = np.random.default_rng(25)


def S(s):
    if s is None: return 0
    if ':' not in s: s = 'minecraft:' + s
    if s not in IDX: IDX[s] = len(PAL); PAL.append(s)
    return IDX[s]


def box(x0, y0, z0, x1, y1, z1, s):
    if x1 < x0: x0, x1 = x1, x0
    if z1 < z0: z0, z1 = z1, z0
    if y1 >= y0: A[x0 + R:x1 + R + 1, y0 - Y0:y1 - Y0 + 1, z0 + R:z1 + R + 1] = S(s)


def put(x, y, z, s): A[x + R, y - Y0, z + R] = S(s)
def get(x, y, z): return PAL[A[x + R, y - Y0, z + R]]
def noise(x, z, s, k=0):
    def h(a, b): return (math.sin(a * 127.1 + b * 311.7 + k * 74.7) * 43758.5453) % 1
    x, z = x / s, z / s; a, b = math.floor(x), math.floor(z); u, v = x - a, z - b; u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
    return (h(a, b) * (1 - u) + h(a + 1, b) * u) * (1 - v) + (h(a, b + 1) * (1 - u) + h(a + 1, b + 1) * u) * v


# ------------------------------------------------------------------ materiály
BRICK, TILE, DARK, CHIS = 'polished_blackstone_bricks', 'deepslate_tiles', 'polished_blackstone', 'chiseled_polished_blackstone'
PALE, PIL, PCH, PBR = 'smooth_quartz', 'quartz_pillar[axis=y]', 'chiseled_quartz_block', 'quartz_bricks'
WOOD, BEAM = 'dark_oak_planks', 'stripped_dark_oak_log'
GLASS, AME, PUR = 'purple_stained_glass', 'amethyst_block', 'purpur_block'
LAN, STAR, GATE = 'realms_elite:astral_lantern', 'realms_elite:star_window[tile=%d]', 'realms_elite:astral_gate[axis=%s]'
STRIP = 'realms_elite:strip_light[facing=%s]'
def stair(m, f, half='bottom'): return f'{m}_stairs[facing={f},half={half}]'
def slab(m, t='bottom'): return f'{m}_slab[type={t}]'
def bricks(x, y, z): return BRICK if rng.random() > .06 else ('cracked_polished_blackstone_bricks' if rng.random() > .4 else DARK)


# ------------------------------------------------------------------ stavebné prvky (len pravá polovica, x >= 0)
def window(cx, y, z, w, h, axis='z', out=1, lit=True):
    """Gotické okno: svetlý rám, hviezdna výplň, stupňovitý hrot. axis z = stena kolmá na z."""
    r = w // 2
    for i in range(-r - 1, r + 2):
        for j in range(-1, h + r + 2):
            lim = h + r - abs(i) * (1 if r < 3 else 1)          # hrot
            inside = abs(i) <= r and 0 <= j <= lim - 1
            edge = not inside and abs(i) <= r + 1 and j <= lim + (1 if abs(i) <= r else 0)
            if not inside and not edge: continue
            px, pz = (cx + i, z) if axis == 'z' else (z, cx + i)
            if inside: put(px, y + j, pz, STAR % ((i + r) % 4 + (31 // 4 - j % 8) * 4))
            else:
                put(px, y + j, pz, PALE)
                if j == -1:
                    f = ({1: 'north', -1: 'south'} if axis == 'z' else {1: 'west', -1: 'east'})[out]
                    put(px + (0 if axis == 'z' else out), y + j, pz + (out if axis == 'z' else 0), stair('smooth_quartz', f, 'top'))


def spire(cx, cz, r, y, h, tip=True):
    """Ihlan z tmavých škridiel so svetlou hranou a ametystom na hrote."""
    for j in range(h):
        q = r * (1 - j / h) ** 1.15
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                a, b = abs(x - cx), abs(z - cz)
                if max(a, b, (a + b) * .72) <= q + .3 and x >= -R: put(x, y + j, z, TILE if (j % 6) else 'deepslate_bricks')
    if tip:
        put(cx, y + h, cz, 'polished_blackstone_brick_wall'); put(cx, y + h + 1, cz, 'amethyst_cluster[facing=up]')


def tower(cx, cz, r, y0, y1, sp, win=3):
    box(cx - r, y0, cz - r, cx + r, y1, cz + r, BRICK)
    box(cx - r + 1, y0, cz - r + 1, cx + r - 1, y1 - 1, cz + r - 1, None)
    for sx in (-1, 1):
        for sz in (-1, 1):
            box(cx + sx * r, y0, cz + sz * r, cx + sx * r, y1, cz + sz * r, DARK)
            box(cx + sx * (r + 1), y0, cz + sz * (r - 0), cx + sx * (r + 1), y1 - 5, cz + sz * r, BRICK)
            box(cx + sx * r, y0, cz + sz * (r + 1), cx + sx * r, y1 - 5, cz + sz * (r + 1), BRICK)
            put(cx + sx * (r + 1), y1 - 4, cz + sz * r, slab('smooth_quartz')); put(cx + sx * r, y1 - 4, cz + sz * (r + 1), slab('smooth_quartz'))
    for y in (y0 + 17, y1 - 11, y1): ring(cx, cz, r, y, PALE, 'smooth_quartz')
    y = y0 + 2
    while y + win + 9 < y1 - 1:
        if y + 9 < y0 + 17 or y > y0 + 17:
            for s in (-1, 1): window(cx, y + 1, cz + s * r, win, 7, 'z', s); window(cz, y + 1, cx + s * r, win, 7, 'x', s)
        y += 12 if y < y0 + 10 else 11
    for sx in (-1, 1):
        for sz in (-1, 1):
            box(cx + sx * r, y1 + 1, cz + sz * r, cx + sx * r, y1 + 3, cz + sz * r, BRICK); spire(cx + sx * r, cz + sz * r, 1, y1 + 4, 5, False)
    spire(cx, cz, r, y1 + 1, sp)


def ring(cx, cz, r, y, s, st=None):
    for x in range(cx - r, cx + r + 1):
        for z in range(cz - r, cz + r + 1):
            if max(abs(x - cx), abs(z - cz)) == r: put(x, y, z, s)
    if st:
        for i in range(-r, r + 1):
            put(cx + i, y, cz + r + 1, stair(st, 'north', 'top')); put(cx + i, y, cz - r - 1, stair(st, 'south', 'top'))
            put(cx + r + 1, y, cz + i, stair(st, 'west', 'top')); put(cx - r - 1, y, cz + i, stair(st, 'east', 'top'))


def column(x, z, y0, y1, big=False):
    """Stĺp s pätkou a hlavicou."""
    box(x, y0, z, x, y1, z, PIL)
    for y, half in ((y0, 'bottom'), (y1, 'top')):
        put(x, y, z, PCH)
        for dx, dz, f in ((1, 0, 'west'), (-1, 0, 'east'), (0, 1, 'north'), (0, -1, 'south')): put(x + dx, y, z + dz, stair('smooth_quartz', f, half))
    if big: box(x, y1 + 1, z, x, y1 + 1, z, PALE)


def wing(x0, x1, z0, z1, y1, bay=8, w=3, h=9, roof=7, back=True):
    """Krídlo paláca: stena s piliermi a gotickými oknami, svetlá rímsa, mansardová strecha s vikiermi."""
    box(x0, F, z0, x1, y1, z1, BRICK); box(x0 + 1, F + 1, z0 + 1, x1 - 1, y1 - 1, z1 - 1, None)
    box(x0 + 1, F, z0 + 1, x1 - 1, F, z1 - 1, TILE)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if (x == x0 or x == x1 or z == z0 or z == z1) and rng.random() < .08: box(x, F + 1 + int(rng.random() * (y1 - F - 1)), z, x, F + 1, z, None) if False else put(x, F + 1 + int(rng.random() * (y1 - F - 1)), z, 'cracked_polished_blackstone_bricks')
    for z, s in ((z1, 1),) + (((z0, -1),) if back else ()):
        box(x0, F + 1, z + s, x1, F + 1, z + s, stair('polished_blackstone_brick', 'north' if s > 0 else 'south'))
        n = max(1, round((x1 - x0) / bay))
        for i in range(n):
            a = x0 + (x1 - x0) * i / n; m = round(a + (x1 - x0) / n / 2); window(m, F + 3, z, w, h, 'z', s)
            put(m, F + 2, z + s, stair('smooth_quartz', 'north' if s > 0 else 'south', 'top'))
        for i in range(n + 1):
            p = round(x0 + (x1 - x0) * i / n)
            box(p, F + 1, z + s, p, y1 - 3, z + s, BRICK); box(p, F + 1, z + 2 * s, p, F + 6, z + 2 * s, BRICK); put(p, F + 7, z + 2 * s, slab('smooth_quartz')); put(p, y1 - 2, z + s, PALE)
            box(p, y1 + 1, z + s, p, y1 + 3, z + s, BRICK); put(p, y1 + 4, z + s, 'polished_blackstone_brick_wall'); put(p, y1 + 5, z + s, slab('polished_blackstone_brick'))
            put(p, F + 9, z + 2 * s, STRIP % ('south' if s > 0 else 'north'))
        box(x0, y1 - 1, z + s, x1, y1 - 1, z + s, stair('smooth_quartz', 'north' if s > 0 else 'south', 'top')); box(x0, y1, z, x1, y1, z + s, PALE)
        for x in range(x0 + 1, x1): put(x, y1 + 1, z + s, 'polished_blackstone_brick_wall') if get(x, y1 + 1, z + s) == 'minecraft:air' else None
    for j in range(roof):
        a, b = z0 + 1 + j // 2, z1 - 1 - j // 2
        box(x0, y1 + 1 + j, a, x1, y1 + 1 + j, b, TILE)
        if j % 2 == 0: box(x0, y1 + 1 + j, a, x1, y1 + 1 + j, a, stair('deepslate_tile', 'south')); box(x0, y1 + 1 + j, b, x1, y1 + 1 + j, b, stair('deepslate_tile', 'north'))
    box(x0 + 1, y1 + 1, z0 + 5, x1 - 1, y1 + roof - 1, z1 - 5, None)
    for x in range(x0, x1 + 1): put(x, y1 + roof + 1, z1 - 1 - roof // 2, 'iron_bars'); put(x, y1 + roof + 1, z0 + 1 + roof // 2, 'iron_bars')
    n = max(1, round((x1 - x0) / bay))
    for i in range(n):  # vikiere
        m = round(x0 + (x1 - x0) * (i + .5) / n); z = z1 - 1
        box(m - 1, y1 + 2, z - 3, m + 1, y1 + 4, z, PALE); put(m, y1 + 2, z, STAR % 9); put(m, y1 + 3, z, STAR % 5); box(m, y1 + 5, z - 3, m, y1 + 5, z, TILE)
        for zz in range(z - 3, z + 1): put(m - 1, y1 + 5, zz, stair('deepslate_tile', 'east')); put(m + 1, y1 + 5, zz, stair('deepslate_tile', 'west'))


# ------------------------------------------------------------------ nábytok Argosa (bloky home_*, spoločné pre dom aj rezidenciu)
AIRS = {'minecraft:air', 'minecraft:cave_air'}
H = lambda k, f='south', p=0, lit=None: f'realms_elite:home_{k}[facing={f},part={p}' + (f',lit={lit}' if lit else '') + ']'
RIGHT = {'north': (1, 0), 'east': (0, 1), 'south': (-1, 0), 'west': (0, -1)}
def row(k, x, y, z, f, n, part=None):
    for i in range(n): put(x + RIGHT[f][0] * i, y, z + RIGHT[f][1] * i, H(k, f, i if part is None else part(i)))
def tall(k, x, y, z, f): put(x, y, z, H(k, f, 0)); put(x, y + 1, z, H(k, f, 1))
def sofa(x, y, z, f, n=3): row('sofa', x, y, z, f, n, lambda i: 0 if i == 0 else 2 if i == n - 1 else 1)
def rug(x0, z0, x1, z1, y, a='light_gray', b='black'):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if get(x, y, z) in AIRS: put(x, y, z, (b if x in (x0, x1) or z in (z0, z1) else a) + '_carpet')
def books(x, z, f, y0, y1):
    for y in range(y0, y1 + 1): put(x, y, z, H('bookcase', f, 1 if y == y1 else 0))
def NEBESA(x0, x1, z0, z1, y):
    """Nebesá nad posteľou: štyri stĺpiky, zlatý veniec a modrá látka."""
    for x in (x0, x1):
        for q in range(1, 3): put(x, y + q, z1, 'dark_oak_fence')
        for q in range(0, 3): put(x, y + q, z0, 'dark_oak_fence')
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): put(x, y + 3, z, 'stripped_dark_oak_log[axis=y]' if x in (x0, x1) and z in (z0, z1) else 'black_wool')


def save(out, keep_empty=False):
    """Zapíše kocky po chunkoch (číta astral/AstralGenerator.Island)."""
    import os
    used = np.unique(A); re = np.zeros(len(PAL), np.uint16); re[used] = np.arange(len(used)); B = re[A]; pal = [PAL[i] for i in used]
    for p in pal:
        n = p.split('[')[0]
        if n.startswith('minecraft:') and os.path.isdir('/tmp/src/assets/minecraft/blockstates') and n != 'minecraft:air' and not os.path.exists('/tmp/src/assets/minecraft/blockstates/%s.json' % n[10:]): raise SystemExit('neznáma kocka ' + p)
    blobs = []; c0 = -(R // 16) - 1
    for cx in range(c0, -c0 + 1):
        for cz in range(c0, -c0 + 1):
            c = np.zeros((16, HH, 16), np.uint16); xa, za = cx * 16 + R, cz * 16 + R
            i0, i1, j0, j1 = max(0, xa), min(N, xa + 16), max(0, za), min(N, za + 16)
            if i0 >= i1 or j0 >= j1: continue
            c[i0 - xa:i1 - xa, :, j0 - za:j1 - za] = B[i0:i1, :, j0:j1]
            if c.any(): blobs.append((cx, cz, zlib.compress(c.transpose(1, 2, 0).astype('>u2').tobytes(), 9)))   # poradie y, z, x
    os.makedirs(os.path.dirname(out) or '.', exist_ok=True)
    p = json.dumps(pal).encode()
    with open(out, 'wb') as f:
        f.write(struct.pack('>iiii', len(p), Y0, HH, len(blobs))); f.write(p)
        for cx, cz, b in blobs: f.write(struct.pack('>iii', cx, cz, len(b)))
        for _, _, b in blobs: f.write(b)
    print(os.path.basename(out), 'paleta', len(pal), 'chunkov', len(blobs), 'kociek', int((A > 0).sum()), 'kB', os.path.getsize(out) // 1024)
