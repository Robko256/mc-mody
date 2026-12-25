"""Astrál: lietajúci ostrov s palácom a sieňou siedmich ako kocky sveta. Z obrázkov zakladateľa (dimenzia-palac-ostrov, sien-siedmich).
Pravá polovica paláca sa kreslí, ľavá je zrkadlo; skleník, altánok a ostrovčeky sa pridávajú potom.
python3 tools/art/elite/astral/world.py  ->  elite/.../data/realms_elite/astral/island.bin (číta world/AstralGenerator)."""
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


# ------------------------------------------------------------------ ostrov
def hept(x, z, turn=0.0):
    """Vzdialenosť od stredu meraná k stranám sedemuholníka."""
    return max(x * math.sin(turn + (i + .5) * 2 * math.pi / 7) - z * math.cos(turn + (i + .5) * 2 * math.pi / 7) for i in range(7))


def erode(mask):
    """Vzdialenosť od okraja (striedavo 4 a 8 susedov)."""
    d = np.zeros(mask.shape, int); m = mask.copy(); k = 0
    while m.any():
        k += 1; d[m] = k; e = m.copy()
        e[1:] &= m[:-1]; e[:-1] &= m[1:]; e[:, 1:] &= m[:, :-1]; e[:, :-1] &= m[:, 1:]
        if k % 2: e[1:, 1:] &= m[:-1, :-1]; e[:-1, :-1] &= m[1:, 1:]; e[1:, :-1] &= m[:-1, 1:]; e[:-1, 1:] &= m[1:, :-1]
        m = e
    return d


def island(mask, top, depth, k):
    d = erode(mask); xs, zs = np.nonzero(mask)
    for i, j in zip(xs, zs):
        x, z = i - R, j - R; e = d[i, j]
        col = 3 + depth * min(1, e / (depth * 1.15)) ** .75 * (.62 + .55 * noise(x // 3, z // 3, 5, k)) + 5 * noise(x // 2, z // 2, 1.3, k + 1)
        bot = int(top - col)
        A[i, max(0, bot - Y0):top - Y0 - 7, j] = 0
        for y in range(max(Y0, bot), top + 1):
            q = top - y; r = noise(x + y * 3, z - y * 2, 3, k + 2)
            s = 'grass_block' if q == 0 else 'dirt' if q < 3 else 'coarse_dirt' if q < 5 and r > .5 else 'deepslate' if r > .62 else 'blackstone' if r > .3 else 'cobbled_deepslate'
            put(x, y, z, s)
        # Visiace ametysty
        if noise(x, z, 6, k + 5) > .8 and e > 3 and bot > Y0 + 14:
            for y in range(bot - 1 - int(9 * rng.random()), bot): put(x, y, z, AME if rng.random() > .2 else 'budding_amethyst')


X, Z = np.mgrid[-R:R + 1, -R:R + 1]
wob = np.array([[noise(x, z, 9, 3) for z in range(-R, R + 1)] for x in range(-R, R + 1)]) * .10
main = (np.abs(X) / 104.0) ** 2.6 + (np.abs(Z + 20) / 76.0) ** 2.6 + wob < 1.02
front = (np.abs(X) / 35.0) ** 2.6 + (np.abs(Z - 68) / 34.0) ** 2.6 + wob * 1.5 < 1.03
island(main | front, G, 46, 1)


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


# ------------------------------------------------------------------ terasa paláca
TF = -11                                       # čelo terasy
for x in range(0, 91):
    for z in range(-78, TF + 1):
        if (x / 92) ** 5 + (abs(z + 38) / 41) ** 7 > 1.0: continue
        edge = z == TF or (x + 1) / 92 >= 1 or ((x + 1) / 92) ** 5 + (abs(z + 38) / 41) ** 7 > 1.0 or (x / 92) ** 5 + ((abs(z + 38) + 1) / 41) ** 7 > 1.0
        for y in range(G, F + 1): put(x, y, z, BRICK if edge else ('deepslate' if y < F else (TILE if (x + z) % 9 and (x - z) % 9 else DARK)))
        if edge:
            put(x, F, z, PALE); put(x, F + 1, z, 'diorite_wall'); put(x, F + 2, z, slab('smooth_quartz'))
for x in range(11, 88, 8):                     # osvetlené výklenky a zástavy
    if x < 80:
        box(x - 1, G + 1, TF - 1, x + 1, G + 4, TF, None); put(x, G + 5, TF, None); box(x - 1, G + 1, TF - 2, x + 1, G + 5, TF - 2, 'ochre_froglight[axis=y]')
        box(x - 1, G + 1, TF - 1, x + 1, G + 5, TF - 1, 'brown_stained_glass'); box(x - 2, G + 1, TF, x - 2, G + 5, TF, PALE); box(x + 2, G + 1, TF, x + 2, G + 5, TF, PALE); box(x - 1, G + 6, TF, x + 1, G + 6, TF, PALE); put(x - 1, G + 5, TF, stair('smooth_quartz', 'west', 'top')); put(x + 1, G + 5, TF, stair('smooth_quartz', 'east', 'top'))
        put(x, F + 1, TF, BRICK); put(x, F + 2, TF, BRICK); put(x, F + 3, TF, LAN)
        box(x + 4, G + 1, TF + 1, x + 4, F, TF + 1, BRICK); put(x + 4, F, TF + 1, PALE)
        put(x + 4, F - 1, TF + 2, 'purple_wall_banner[facing=south]')
# Veľké schodisko
for i in range(1, 9):
    box(0, F - i, TF + i, 8, F - i, TF + i, stair('polished_deepslate', 'north')); box(0, G, TF + i, 8, F - i - 1, TF + i, 'polished_deepslate')
    box(9, G, TF + i, 10, F - i + 1, TF + i, BRICK); box(9, F - i + 2, TF + i, 10, F - i + 2, TF + i, stair('smooth_quartz', 'north'))
box(0, F, TF, 8, F, TF, 'polished_deepslate'); box(0, F + 1, TF, 8, F + 2, TF, None)
for z in (TF, TF + 9):
    y = F if z == TF else G
    box(9, y, z, 10, y + 3, z, BRICK); box(9, y + 4, z, 10, y + 4, z, PALE); put(9, y + 5, z, LAN); put(10, y + 5, z, LAN)

# ------------------------------------------------------------------ palác: krídla, veže, bočné pavilóny
wing(62, 86, -52, -32, F + 11, bay=6, w=3, h=5, roof=5)
wing(24, 62, -58, -29, F + 18, bay=8, w=5, h=10, roof=7)
tower(65, -31, 5, F, F + 38, 24)
tower(26, -27, 3, F, F + 30, 17)
tower(86, -33, 2, F, F + 16, 11, 1); tower(86, -51, 2, F, F + 16, 11, 1); tower(62, -57, 3, F, F + 28, 16)
# Stĺporadie pred bočným krídlom
for x in range(70, 90, 4): column(x, -27, F + 1, F + 8); 
box(68, F + 9, -30, 88, F + 9, -26, PALE); box(68, F + 10, -31, 88, F + 10, -25, slab('deepslate_tile')); box(68, F + 9, -25, 88, F + 9, -25, stair('smooth_quartz', 'north', 'top'))

# ------------------------------------------------------------------ stredná budova so sieňou siedmich
ZN, ZS, HT = -68, -23, F + 25                  # severná a južná stena, strop
box(0, F, ZN, 23, HT, ZS, BRICK); box(0, F + 1, ZN + 2, 21, HT - 1, ZS - 2, None)
for x in range(0, 24):
    for y in range(F, HT):
        for z in (ZN, ZS):
            if rng.random() < .07: put(x, y, z, 'cracked_polished_blackstone_bricks')
for z in (ZS, ZN):
    s = 1 if z == ZS else -1; box(0, HT, z, 23, HT, z + s, PALE); box(0, HT - 1, z + s, 23, HT - 1, z + s, stair('smooth_quartz', 'north' if s > 0 else 'south', 'top')); box(0, F + 14, z + s, 23, F + 14, z + s, stair('smooth_quartz', 'north' if s > 0 else 'south', 'top'))
    for x in range(0, 24): put(x, HT + 1, z + s, 'diorite_wall'); put(x, HT + 2, z + s, slab('smooth_quartz'))
    for x in (19,): window(x, F + 3, z, 3, 8, 'z', s); window(x, F + 16, z, 3, 5, 'z', s)
for z in range(-64, -26, 9): window(z + 1, F + 14, 23, 3, 7, 'x', 1)
box(0, HT, ZN, 23, HT, ZS, TILE)
tower(23, -24, 3, F, HT + 8, 16); tower(23, -67, 3, F, HT + 8, 16)

# Bubon a kupola
CZ, RD = -45, 19
for x in range(0, RD + 3):
    for z in range(CZ - RD - 2, CZ + RD + 3):
        d = math.hypot(x, z - CZ)
        if d < 16.5: put(x, HT, z, None)
        for y in range(HT + 1, HT + 9):
            if RD - 1 <= d < RD + .6:
                a = math.degrees(math.atan2(z - CZ, x)); k = abs((a + 11.25) % 22.5 - 11.25)
                put(x, y, z, PALE if y in (HT + 1, HT + 8) else BRICK if k > 6 or y == HT + 7 else STAR % (int(k) % 4 + (HT + 8 - y) * 4))
            elif d < RD - 1: put(x, y, z, None)
        if RD + .6 <= d < RD + 1.8:
            put(x, HT + 8, z, slab('smooth_quartz', 'top')); put(x, HT + 1, z, slab('smooth_quartz'))
DY = HT + 8
for x in range(0, RD + 1):
    for z in range(CZ - RD, CZ + RD + 1):
        for y in range(DY, DY + RD + 2):
            d = math.sqrt(x * x + (z - CZ) ** 2 + ((y - DY) * 1.02) ** 2)
            if RD - 1.05 <= d < RD + .05:
                a = math.degrees(math.atan2(z - CZ, x)); h = math.hypot(x, z - CZ); k = abs((a + 11.25) % 22.5 - 11.25) * math.pi / 180 * h
                put(x, y, z, DARK if k < .75 or (y - DY) % 6 == 5 or h < 3 else GLASS if (x + y + z) % 5 else 'magenta_stained_glass')
            elif d < RD - 1.05: put(x, y, z, None)
top = DY + RD
for x in range(0, 4):
    for z in range(CZ - 3, CZ + 4):
        d = math.hypot(x, z - CZ)
        if d < 3.6: put(x, top, z, PALE)
        if 2.2 < d < 3.6: box(x, top + 1, z, x, top + 4, z, PIL if (x + z - CZ) % 2 else GLASS)
        if d < 1.5: box(x, top + 1, z, x, top + 4, z, LAN)
        if d < 3.6: put(x, top + 5, z, PALE)
spire(0, CZ, 3, top + 6, 9)

# Portikus: osem stĺpov, kladie, štít s morou
box(0, F, ZS + 1, 16, F, -12, 'polished_deepslate')
for x in (4, 7, 11, 15): column(x, -14, F + 1, F + 16)
for x in (4, 15): column(x, -19, F + 1, F + 16)
box(0, F + 17, -22, 17, F + 18, -13, PALE); box(0, F + 19, -22, 18, F + 19, -12, PALE); box(0, F + 18, -12, 18, F + 18, -12, stair('smooth_quartz', 'north', 'top'))
box(0, F + 17, -21, 16, F + 17, -14, BEAM + '[axis=x]')
for j in range(9):
    e = 18 - j * 2
    box(0, F + 20 + j, -22, max(0, e - 1), F + 20 + j, -13, BRICK)
    for x in (e, e - 1):
        if x >= 0: box(x, F + 20 + j, -22, x, F + 20 + j, -12, PALE); put(x, F + 21 + j, -12, slab('smooth_quartz')) if x == e else None
for x, y in ((0, 22), (0, 23), (0, 24), (0, 25), (1, 24), (2, 25), (3, 25), (4, 26), (2, 24), (3, 24), (1, 23), (2, 22), (3, 22)): put(x, F + y, -13, AME if (x + y) % 3 else LAN)
# Hlavný vchod
for i in range(0, 4):
    h = 9 + (3 - i); box(i, F + 1, ZS - 1, i, F + h, ZS + 1, None); box(i, F + h + 1, ZS, i, F + h + 1, ZS + 1, PALE)
box(4, F + 1, ZS, 4, F + 10, ZS + 1, PALE); put(4, F + 5, ZS + 2, STRIP % 'south')
window(10, F + 3, ZS, 5, 8, 'z', 1)

# ------------------------------------------------------------------ sieň siedmich (vnútro)
TZ = -43                                       # stred stola
for x in range(0, 22):
    for z in range(ZN + 2, ZS - 1):
        q = hept(x, z - TZ); s = TILE if (x // 2 + z // 2) % 2 else 'polished_deepslate'
        if 10.6 <= q < 11.7 or 15.2 <= q < 16.0 or (x <= 0 and q > 15.6 and z > TZ): s = PALE
        elif 11.7 <= q < 12.2: s = 'crying_obsidian'
        elif x == 13 or x == 21: s = PALE
        put(x, F, z, s)
for z in range(ZN + 4, ZS - 3, 8):             # stĺpy, galéria, oblúky
    x = 14
    box(x, F + 1, z, x + 1, HT - 8, z + 1, BRICK); box(x - 1, F + 1, z - 1, x + 2, F + 2, z + 2, PALE); box(x - 1, F + 9, z - 1, x + 1, F + 9, z + 2, PALE); box(x - 1, HT - 9, z - 1, x + 1, HT - 9, z + 2, PALE)
    box(x - 1, F + 4, z, x - 1, F + 6, z, STRIP % 'west'); box(x - 1, F + 12, z, x - 1, F + 14, z, STRIP % 'west'); put(x - 1, F + 5, z + 1, STRIP % 'west')
    for i in range(0, 9): xx = 14 - i; yy = HT - 8 + min(7, int(i * .95)); box(xx, yy, z, xx, yy, z + 1, PALE); box(xx, yy + 1, z, xx, HT - 1, z + 1, WOOD) if xx > 10 and yy < HT - 1 else None
box(15, F + 9, ZN + 9, 21, F + 9, ZS - 2, WOOD); box(14, F + 9, ZN + 9, 14, F + 9, ZS - 2, 'stripped_dark_oak_log[axis=z]')
for z in range(ZN + 9, ZS - 1):
    if get(14, F + 10, z) == 'minecraft:air': put(14, F + 10, z, 'dark_oak_fence')
    if z % 8 == 1: put(18, F + 8, z, 'ochre_froglight[axis=y]')
for x in range(16, HT - F, 6): pass
for z in range(ZN + 2, ZS - 1):                # trámy stropu okolo kupoly
    if z % 4 == 0:
        for x in range(0, 22):
            if math.hypot(x, z - CZ) >= 17: put(x, HT - 1, z, 'dark_oak_log[axis=x]')
for z in range(-60, -26, 8):                   # výklenky pod galériou s kvetmi
    box(21, F + 1, z - 1, 21, F + 4, z + 1, DARK); put(21, F + 3, z, STAR % 6); put(21, F + 2, z, STAR % 10); put(20, F + 1, z, 'rooted_dirt'); put(20, F + 2, z, 'realms_elite:lavender'); put(20, F + 3, z - 1, STRIP % 'west')
# Severná stena: vitráž mory, stupne k trónu, schody na galériu
box(0, F + 1, ZN + 2, 13, F + 3, ZN + 8, BRICK)
for i in range(3): box(0, F + 1 + i, ZN + 9 + 2 - i, 7, F + 1 + i, ZN + 11 - i, stair('polished_blackstone_brick', 'north')); box(0, F + 1, ZN + 8, 7, F + 3, ZN + 8, BRICK)
for i in range(3): box(0, F + 1, ZN + 9, 7, F + 3 - i, ZN + 9 + i, BRICK) if False else None
for i in range(2): box(0, F + 1, ZN + 9 + i, 7, F + 2 - i, ZN + 9 + i, BRICK)
box(0, F + 3, ZN + 2, 13, F + 3, ZN + 8, 'polished_deepslate'); box(0, F + 3, ZN + 6, 1, F + 3, ZN + 8, 'purple_concrete')
for i in range(9):                             # schody hore po stranách trónu
    z = ZN + 11 - i if i < 3 else None
for i in range(9): box(9, F + 1 + i, ZN + 13 - i, 13, F + 1 + i, ZN + 13 - i, stair('polished_blackstone_brick', 'north')); box(9, F + 1, ZN + 13 - i, 13, F + i, ZN + 13 - i, BRICK); put(8, F + 2 + i, ZN + 13 - i, stair('smooth_quartz', 'north')); box(8, F + 1, ZN + 13 - i, 8, F + 1 + i, ZN + 13 - i, BRICK)
box(8, F + 1, ZN + 2, 21, F + 9, ZN + 4, BRICK); box(8, F + 9, ZN + 2, 21, F + 9, ZN + 4, WOOD); box(14, F + 9, ZN + 2, 21, F + 9, ZN + 9, WOOD)
for x in range(0, 7):
    for j in range(17): put(x, F + 5 + j, ZN + 1, 'realms_elite:moth_window[tile=%d]' % (x + 6 + (16 - j) * 13))
box(7, F + 4, ZN + 1, 7, HT - 3, ZN + 2, PALE); box(0, F + 4, ZN + 1, 7, F + 4, ZN + 2, PALE); box(0, HT - 3, ZN + 1, 7, HT - 3, ZN + 2, PALE)
for y in range(F + 6, HT - 6, 5): put(7, y, ZN + 3, STRIP % 'south')
window(11, F + 12, ZN + 1, 3, 7, 'z', 1)
window(18, F + 12, ZN + 1, 3, 7, 'z', 1)
for z in range(-62, -26, 8): window(z, F + 12, 22, 3, 6, 'x', -1)
# Lustre z kupoly
for x, z in ((0, CZ), (8, CZ - 8), (8, CZ + 8)):
    y = HT - 4 if x == 0 else HT - 2
    for yy in range(y + 1, DY + 10 if x == 0 else HT + 7): put(x, yy, z, 'iron_chain[axis=y]')
    for a in range(-2, 3):
        for b in range(-2, 3):
            if abs(a) + abs(b) == 2 and x + a >= 0: put(x + a, y, z + b, LAN)
            elif abs(a) + abs(b) < 2 and x + a >= 0: put(x + a, y, z + b, DARK)
    for yy in range(DY + 10, DY + RD): put(0, yy, CZ, 'iron_chain[axis=y]')
# Trezor pod trónom
box(0, F - 7, ZN + 2, 7, F - 1, ZN + 12, 'obsidian'); box(0, F - 6, ZN + 3, 6, F - 2, ZN + 11, None); box(0, F - 7, ZN + 3, 6, F - 7, ZN + 11, 'polished_blackstone_bricks'); box(1, F - 7, ZN + 3, 1, F - 7, ZN + 11, 'gilded_blackstone')
for z in (ZN + 3, ZN + 11): box(6, F - 6, z, 6, F - 2, z, PIL); put(5, F - 6, z, LAN)
for z in range(ZN + 5, ZN + 10, 2): put(6, F - 6, z, 'gold_block'); put(6, F - 5, z, 'amethyst_cluster[facing=up]')

# Krídlo: súkromná rezidencia (podlažie, knižnica, svetlá)
box(25, F, -57, 61, F, -30, 'dark_oak_planks'); box(25, F + 9, -57, 61, F + 9, -30, WOOD); box(25, F + 17, -57, 61, F + 17, -30, 'dark_oak_planks')
box(22, F + 1, -44, 25, F + 5, -42, None); box(24, F, -44, 25, F, -42, TILE)
for x in range(28, 60, 8):
    for z in range(-54, -32, 7): put(x, F + 8, z, LAN); put(x, F + 16, z, LAN)
    box(x, F + 1, -57, x + 5, F + 5, -57, 'bookshelf'); box(x, F + 6, -57, x + 5, F + 6, -57, slab('dark_oak'))
for x0, x1 in ((28, 40), (45, 58)):            # dva koberce s lemom
    box(x0, F + 1, -48, x1, F + 1, -38, 'black_carpet'); box(x0 + 1, F + 1, -47, x1 - 1, F + 1, -39, 'purple_carpet'); box(x0 + 2, F + 1, -46, x1 - 2, F + 1, -40, 'magenta_carpet'); box(x0 + 3, F + 1, -45, x1 - 3, F + 1, -41, 'purple_carpet')
for x in (34, 43, 52):                         # stĺpy, trámy a lustre
    for z in (-50, -36):
        box(x, F + 1, z, x, F + 8, z, PIL); put(x, F + 1, z, PALE); put(x, F + 7, z - 1, stair('smooth_quartz', 'south', 'top')); put(x, F + 7, z + 1, stair('smooth_quartz', 'north', 'top')); put(x, F + 5, z + 1, STRIP % 'south'); put(x, F + 5, z - 1, STRIP % 'north')
    box(x, F + 8, -56, x, F + 8, -31, 'dark_oak_log[axis=z]')
    put(x, F + 7, -43, 'iron_chain[axis=y]'); put(x, F + 6, -43, DARK)
    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)): put(x + dx, F + 6, -43 + dz, LAN)
for x in range(27, 60, 8):                     # lavica pod oknom a kvetináče
    box(x + 1, F + 1, -31, x + 4, F + 1, -31, stair('dark_oak', 'south')); put(x + 6, F + 1, -31, 'rooted_dirt'); put(x + 6, F + 2, -31, 'realms_elite:lavender')
# Kozub na konci krídla, pred ním sedenie
box(60, F + 1, -47, 60, F + 5, -39, PALE); box(59, F + 1, -47, 59, F + 4, -46, PIL); box(59, F + 1, -40, 59, F + 4, -39, PIL); box(60, F + 1, -44, 60, F + 3, -42, None); box(61, F + 1, -44, 61, F + 3, -42, DARK)
box(60, F, -44, 60, F, -42, 'polished_blackstone'); put(60, F + 1, -43, 'soul_campfire[lit=true]'); box(59, F + 5, -47, 60, F + 5, -39, slab('smooth_quartz')); box(60, F + 6, -45, 60, F + 8, -41, STAR % 13)
for z in (-46, -40): put(60, F + 6, z, 'amethyst_cluster[facing=up]')
box(53, F + 1, -45, 53, F + 1, -41, stair('dark_oak', 'west')); put(56, F + 1, -43, 'dark_oak_slab[type=top]'); put(56, F + 2, -43, 'candle[candles=3,lit=true]')
for i in range(9): box(56 - i, F + 1 + i, -56, 56 - i, F + 1 + i, -54, stair('dark_oak', 'west')); box(56 - i, F + 9, -56, 56 - i, F + 9, -54, None)

# ------------------------------------------------------------------ zrkadlo
def flip(s): return s.replace('=east', '=@').replace('=west', '=east').replace('=@', '=west')
def tileflip(s):
    if 'moth_window' in s: t = int(s.split('=')[1][:-1]); return s.split('=')[0] + '=%d]' % (t // 13 * 13 + 12 - t % 13)
    return flip(s)
m = np.array([S(tileflip(s)) for s in list(PAL)], np.uint16)
half = A[R + 1:].copy(); land = [S(q) for q in ('grass_block', 'dirt', 'coarse_dirt', 'deepslate', 'blackstone', 'cobbled_deepslate', 'air')]
left = A[:R][::-1]; mir = m[half]
zone = np.zeros(half.shape, bool); zone[:, G - Y0:, :R - 2 + 1] = True      # palác, terasa a schodisko; prírodný okraj ostrova ostáva svoj
zone[:91, F - 8 - Y0:, :R + TF + 11] = True
keep = np.isin(half, land[:3])
left[zone & ~keep] = mir[zone & ~keep]; A[:R] = left[::-1]
# Vľavo spálňa zakladateľa: posteľ s baldachýnom na stupni. Vpravo zbierka: šesť podstavcov pre trofeje.
box(-41, F + 1, -56, -35, F + 1, -52, 'dark_oak_planks'); box(-41, F + 1, -51, -35, F + 1, -51, stair('dark_oak', 'north')); box(-41, F + 2, -56, -35, F + 5, -52, None)
for x in (-39, -38, -37): put(x, F + 2, -56, 'purple_bed[facing=north,part=head]'); put(x, F + 2, -55, 'purple_bed[facing=north,part=foot]')
for x in (-41, -35):
    for z in (-56, -53): box(x, F + 2, z, x, F + 5, z, 'dark_oak_fence')
    put(x, F + 2, -55, 'dark_oak_planks'); put(x, F + 3, -55, LAN)
box(-41, F + 6, -56, -35, F + 6, -53, 'purple_wool'); box(-41, F + 5, -53, -35, F + 5, -53, 'purple_stained_glass_pane') ; box(-40, F + 2, -57, -36, F + 5, -57, 'purple_wool'); box(-39, F + 3, -57, -37, F + 4, -57, 'magenta_wool')
for i, x in enumerate((30, 34, 38, 46, 50, 54)):
    z = -52; box(x, F + 1, z, x, F + 1, z, PALE); put(x, F + 2, z, PIL); put(x, F + 3, z, ('realms_elite:astral_lantern', 'amethyst_cluster[facing=up]')[i % 2])

# ------------------------------------------------------------------ záhrady
def ground(x, z, s, clear=6):
    if A[x + R, G - Y0, z + R]: put(x, G, z, s)
def post(x, z, h=2, y=G):
    if not A[x + R, G - Y0, z + R]: return
    box(x, y + 1, z, x, y + h, z, BRICK); put(x, y + h, z, CHIS); put(x, y + h + 1, z, LAN)
def cypress(x, z, h=8, y=G):
    if not A[x + R, G - Y0, z + R]: return
    put(x, y + 1, z, 'dark_oak_log[axis=y]')
    for j in range(h):
        r = 0 if j > h - 2 else 1 if j > h - 4 or j == 0 else 1.5
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                if abs(a) + abs(b) <= r * 1.35: put(x + a, y + 2 + j, z + b, 'spruce_leaves[persistent=true]')
def lavender(x, z, y=G):
    put(x, y, z, 'grass_block'); put(x, y + 1, z, 'realms_elite:lavender')
def balus(x, z, y=G): put(x, y + 1, z, 'diorite_wall'); put(x, y + 2, z, slab('smooth_quartz'))

for x in range(-7, 8):                         # hlavná cesta k schodisku
    for z in range(TF + 9, 102):
        a = abs(x)
        if a > (6 if z < 62 else 5): continue
        zz = z % 10 - 5; di = a + abs(zz)
        ground(x, z, PALE if a in (4,) or di == 3 else AME if di < 2 else PUR if di == 2 else TILE if (x + z) % 2 else 'polished_deepslate')
for s in (-1, 1):
    # Bazény so svetlým okrajom
    for x in range(12, 37):
        for z in range(4, 38):
            e = min(x - 12, 36 - x, z - 4, 37 - z); q = s * x
            if e == 0: put(q, G, z, PALE); put(q, G + 1, z, slab('smooth_quartz'))
            elif e == 1: put(q, G, z, BRICK)
            else:
                box(q, G - 4, z, q, G - 4, z, 'sea_lantern' if x % 6 == 0 and z % 6 == 0 else 'purple_concrete' if (x + z) % 7 == 0 else DARK); box(q, G - 3, z, q, G - 1, z, 'water'); put(q, G, z, None)
                if rng.random() < .025: put(q, G, z, 'lily_pad')
    for x in (12, 24, 36):
        for z in (4, 37): put(s * x, G + 1, z, BRICK); put(s * x, G + 2, z, LAN)
    # Levanduľové parterre
    for x in range(41, 62):
        for z in range(6, 34):
            e = min(x - 41, 61 - x, z - 6, 33 - z); q = s * x
            if not A[q + R, G - Y0, z + R]: continue
            if e == 0: put(q, G, z, BRICK); balus(q, z) if (x not in (51,) and z not in (19, 20)) else None
            elif e in (1, 5) or x == 51 or z in (19, 20): put(q, G, z, 'polished_deepslate')
            elif e == 4 or e == 8: put(q, G, z, 'grass_block'); put(q, G + 1, z, 'spruce_leaves[persistent=true]')
            else: lavender(q, z)
    for x in (41, 61):
        for z in (6, 33): post(s * x, z, 2)
    for x, z in ((39, 2), (39, 38), (64, 2), (10, 40), (10, 1), (38, 20), (64, 36), (22, 41), (50, 37), (30, 41)): cypress(s * x, z, 8 + (x + z) % 3)
    for x in range(8, 11):                     # pás levandule pri ceste
        for z in range(3, 58):
            if A[s * x + R, G - Y0, z + R] and z % 12 not in (0, 1) and not (z in range(38, 41)): lavender(s * x, z)
    for z in range(3, 58, 12): post(s * 9, z, 2); cypress(s * 9, z + 6, 6) if z < 50 else None
    for x in range(12, 32):                    # predné záhony
        for z in range(43, 52):
            if A[s * x + R, G - Y0, z + R] and hept(x - 21, z - 47) < 4.2: lavender(s * x, z)

# Nádvorie pred bránou: sedemcípa hviezda (miesto pre Supreme ostáva voľné) a brána
PZ = 80
star = [(PZ, 0)] ; pts = [(8.6 * math.sin(i * 2 * math.pi / 7), PZ - 8.6 * math.cos(i * 2 * math.pi / 7)) for i in range(7)]
def seg(px, pz, a, b):
    vx, vz = b[0] - a[0], b[1] - a[1]; t = max(0, min(1, ((px - a[0]) * vx + (pz - a[1]) * vz) / (vx * vx + vz * vz))); return math.hypot(px - a[0] - vx * t, pz - a[1] - vz * t)
for x in range(-28, 29):
    for z in range(54, 101):
        if not A[x + R, G - Y0, z + R]: continue
        q = hept(x, z - PZ) if z > 62 else 99; d = math.hypot(x, z - PZ)
        if q < 17 or (abs(x) < 14 and 56 < z < 72):
            line = min(seg(x, z, pts[i], pts[(i + 3) % 7]) for i in range(7))
            s = TILE if (x + z) % 2 else 'polished_deepslate'
            if 15.6 < q < 16.6 or 9.4 < d < 10.4: s = PALE
            elif d < 9.4 and line < .62: s = AME
            elif d < 1.6: s = 'crying_obsidian'
            elif 10.4 <= d < 11: s = PUR
            put(x, G, z, s); box(x, G + 1, z, x, G + 4, z, None)
for i in range(7):
    a = (i + .5) * 2 * math.pi / 7; x, z = round(18.5 * math.sin(a)), round(PZ - 18.5 * math.cos(a)); post(x, z, 3)
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            xx, zz = x + dx, z + dz
            if 17 < hept(xx, zz - PZ) and dx * dx + dz * dz < 11 and A[xx + R, G - Y0, zz + R] and get(xx, G + 1, zz) == 'minecraft:air' and get(xx, G, zz) == 'minecraft:grass_block': lavender(xx, zz)
for x, z in ((23, 62), (-23, 62), (24, 92), (-24, 92), (17, 97), (-17, 97)): cypress(x, z, 9)
GZ = 62
for x in range(-7, 8):                         # brána: tri stupňovité oblúky, hrubá 3
    a = abs(x); hi = 11 - (0 if a < 2 else (a - 1) if a < 5 else a)
    box(x, G + 1, GZ - 1, x, G + hi, GZ + 1, BRICK); box(x, G + hi + 1, GZ - 1, x, G + hi + 1, GZ + 1, PALE)
    if a == 5: box(x, G + 1, GZ - 2, x, G + 5, GZ - 2, PALE); box(x, G + 1, GZ + 2, x, G + 5, GZ + 2, PALE); 
    if a == 7: box(x, G + 1, GZ - 1, x, G + 4, GZ + 1, BRICK); put(x, G + 5, GZ, PCH); put(x, G + 6, GZ, LAN); put(x, G + 5, GZ - 1, slab('smooth_quartz')); put(x, G + 5, GZ + 1, slab('smooth_quartz'))
    if a <= 3:
        h = 7 - max(0, a - 1); box(x, G + 1, GZ - 1, x, G + h, GZ + 1, None); box(x, G + 1, GZ, x, G + h, GZ, GATE % 'x'); box(x, G + h + 1, GZ - 2, x, G + h + 1, GZ - 2, PALE); put(x, G + h + 1, GZ + 2, PALE)
    if a == 4:
        box(x, G + 1, GZ + 2, x, G + 5, GZ + 2, PALE); box(x, G + 1, GZ - 2, x, G + 5, GZ - 2, PALE)
    if a == 6: box(x, G + 1, GZ - 2, x, G + 3, GZ - 2, BRICK); put(x, G + 4, GZ - 2, slab('smooth_quartz')); box(x, G + 1, GZ + 2, x, G + 3, GZ + 2, BRICK); put(x, G + 4, GZ + 2, slab('smooth_quartz')); put(x, G + 3, GZ + 3, STRIP % 'south')
for z in (GZ - 2, GZ + 2): put(0, G + 10, z, AME); put(0, G + 11, z, LAN); put(1, G + 10, z, PUR); put(-1, G + 10, z, PUR)

# Skleník vpravo
CX, HW = 79, 12
for z in range(-6, 33):
    for x in range(CX - HW, CX + HW + 1):
        if not A[x + R, G - Y0, z + R]: box(x, G - 5, z, x, G, z, BRICK)
        a = abs(x - CX); put(x, G, z, BRICK if a == HW or z in (-6, 32) else 'polished_deepslate' if a < 2 or abs(z - 13) < 2 else 'grass_block'); box(x, G + 1, z, x, G + 24, z, None)
        end = z in (-6, 32); rib = (z + 6) % 6 == 0 or z == 32
        for y in range(G + 1, G + 22):
            d = a if y <= G + 7 else math.hypot(a, y - G - 7)
            shell = HW - .6 <= d < HW + .5
            if shell: put(x, y, z, DARK if rib or y == G + 7 else BRICK if y == G + 1 else 'glass')
            elif end and d < HW - .6:
                fr = a in (3, 7) or y in (G + 7,) or y == G + 1 or abs(math.hypot(a, y - G - 7) - 6) < .5 and y > G + 7
                door = a < 2 and y <= G + 5
                put(x, y, z, None if door else DARK if fr else 'purple_stained_glass' if y > G + 7 else 'glass')
        if a == 0 and rib: put(x, G + 20, z, DARK)
for z in range(-6, 33): put(CX, G + 20, z, DARK); put(CX, G + 21, z, slab('polished_blackstone'))
FL = ['allium', 'azure_bluet', 'pink_tulip', 'white_tulip', 'cornflower', 'lily_of_the_valley', 'oxeye_daisy', 'realms_elite:lavender', 'realms_elite:lavender']
for z in range(-4, 31):
    for x in range(CX - HW + 1, CX + HW):
        if get(x, G, z) == 'minecraft:grass_block' and get(x, G + 1, z) == 'minecraft:air' and rng.random() < .62: put(x, G + 1, z, FL[int(noise(x, z, 4, 8) * 8.99)])
for x, z in ((CX - 6, 4), (CX + 6, 4), (CX - 6, 22), (CX + 6, 22)):
    box(x, G + 1, z, x, G + 5, z, 'cherry_log[axis=y]')
    for a in range(-3, 4):
        for b in range(-3, 4):
            for c in range(0, 3):
                if a * a + b * b + c * c * 2 < 10: put(x + a, G + 5 + c, z + b, 'cherry_leaves[persistent=true]' if (a + b + c) % 3 else 'realms_elite:wisteria')
for z in (1, 13, 25): put(CX, G + 17, z, 'iron_chain[axis=y]'); put(CX, G + 18, z, 'iron_chain[axis=y]'); put(CX, G + 19, z, 'iron_chain[axis=y]'); put(CX, G + 16, z, LAN)
for a in range(-2, 3):                          # fontánka uprostred
    for b in range(-2, 3): put(CX + a, G, 13 + b, PALE); put(CX + a, G + 1, 13 + b, slab('smooth_quartz') if max(abs(a), abs(b)) == 2 else 'water')
box(CX, G + 1, 13, CX, G + 3, 13, PIL); put(CX, G + 4, 13, LAN)
for x in range(62, CX - HW): ground(x, 13, 'polished_deepslate'); ground(x, 14, 'polished_deepslate')

# Altánok vľavo s vistériou
def temple(cx, cz, y, r, n, h, vines=False):
    for x in range(cx - r - 2, cx + r + 3):
        for z in range(cz - r - 2, cz + r + 3):
            d = math.hypot(x - cx, z - cz)
            if d < r + 1.6: put(x, y, z, PALE if d > r + .4 else TILE if (x + z) % 2 else 'polished_deepslate'); box(x, y + 1, z, x, y + h + 8, z, None)
            if r - .8 <= d < r + 1.5: put(x, y + h + 1, z, PALE)
            for j in range(r):
                q = (r + 1.5) * math.sqrt(max(0, 1 - (j / r) ** 2))
                if q - 1.6 <= d < q: put(x, y + h + 2 + j, z, TILE)
    for i in range(n):
        a = i * 2 * math.pi / n; x, z = round(cx + r * math.sin(a)), round(cz + r * math.cos(a)); box(x, y + 1, z, x, y + h, z, PIL); put(x, y + 1, z, PCH); put(x, y + h, z, PCH)
        if vines:
            for q in range(5):
                xx, zz = round(cx + (r + 1.4) * math.sin(a + (q - 2) * .16)), round(cz + (r + 1.4) * math.cos(a + (q - 2) * .16)); L = 1 + int(rng.random() * 4)
                box(xx, y + h + 1 - L, zz, xx, y + h + 1, zz, 'realms_elite:wisteria')
    put(cx, y + h, cz, LAN); put(cx, y + h + 1, cz, 'iron_chain[axis=y]'); put(cx, y + h + r + 2, cz, 'polished_blackstone_brick_wall'); put(cx, y + h + r + 3, cz, 'amethyst_cluster[facing=up]')
temple(-79, 12, G + 1, 6, 10, 7, True)
for z in range(10, 15):
    for x in range(-72, -62): ground(x, z, 'polished_deepslate') if z in (11, 12, 13) else None
for x, z in ((-70, 2), (-88, 4), (-72, 24), (-88, 20), (72, 40), (88, 38)): cypress(x, z, 9)

# Okraj ostrova: zábradlie s lampášmi, vodopády
mask = A[:, G - Y0, :] != 0; d = erode(mask)
for i, j in zip(*np.nonzero(d == 4)):
    x, z = i - R, j - R
    if z > 38 or (z > -8 and abs(x) > 40):
        if get(x, G + 1, z) in ('minecraft:air', 'realms_elite:lavender') and get(x, G, z) in ('minecraft:grass_block',):
            if (x * 7 + z * 3) % 11 == 0: post(x, z, 2)
            else: balus(x, z)
def fall(x, z0, dz, w=3, low=24):
    """Vodopád: koryto z trávnika cez okraj, voda padá pod ostrov."""
    z = z0
    while 0 <= z + R < N and A[x + R, G - Y0, z + R]: z += dz
    for q in range(x - w // 2, x + w // 2 + 1):
        for k in range(0, 9): zz = z - dz * (k + 1); box(q, G - 1, zz, q, G - 1, zz, PALE); put(q, G, zz, 'water'); box(q, G + 1, zz, q, G + 3, zz, None)
        for k in range(0, 3): box(q, low, z + dz * k, q, G, z + dz * k, None)
        box(q, low, z, q, G, z, 'water[level=8]')
    for q in (x - w // 2 - 1, x + w // 2 + 1):
        for k in range(1, 10): put(q, G, z - dz * k, PALE); box(q, G + 1, z - dz * k, q, G + 3, z - dz * k, None)
        post(q, z - dz * 9, 2)
for x in (-47, 47, -58, 58): fall(x, 40, 1, 5 if abs(x) == 47 else 3)

# Vzdialené ostrovčeky
for k, (cx, cy, cz, r) in enumerate(((-150, 138, -95, 15), (-158, 112, 10, 9), (148, 132, -100, 14), (160, 116, -10, 8), (120, 92, 110, 10), (-118, 96, 104, 11), (0, 150, -160, 13), (-70, 82, 160, 8))):
    m2 = (X - cx) ** 2 + (Z - cz) ** 2 + (wob - .05) * 1500 * r / 15 < r * r; island(m2, cy, int(r * 1.5), 10 + k); temple(cx, cz, cy, max(3, r // 3), 8, 5)
    for a in (0.7, 2.4, 4.4): x, z = round(cx + r * .72 * math.sin(a)), round(cz + r * .72 * math.cos(a)); y = cy; cyp = A[x + R, cy - Y0, z + R]; (put(x, y + 1, z, 'dark_oak_log[axis=y]'), box(x, y + 2, z, x, y + 6, z, 'spruce_leaves[persistent=true]')) if cyp else None
    z = cz
    while A[cx + r // 2 + R, cy - Y0, z + R]: z += 1
    box(cx + r // 2, cy - 45, z, cx + r // 2 + 1, cy, z, 'water[level=8]') if k % 2 == 0 else None

# ------------------------------------------------------------------ zariadenie siene: trón, stôl a šesť kresiel ako 3D modely
Y = F + 1
for x in range(-8, 9):
    for z in range(-8, 9):
        q = hept(x, z)
        if 3.4 < q < 6.4: put(x, Y, TZ + z, 'barrier')
for x in range(-4, 5):                         # hviezda na dlažbe vnútri prstenca stola
    for z in range(-4, 5):
        d = math.hypot(x, z)
        if d < 3.9: put(x, F, TZ + z, 'crying_obsidian' if d < .5 else AME if d < 1.5 or min(abs(math.sin((math.atan2(x, -z) - i * 2 * math.pi / 7) / 2)) for i in range(7)) < .1 else PALE)
put(0, Y, TZ, 'realms_elite:hall_table')
for i in range(1, 7):
    a = i * 2 * math.pi / 7; put(round(8.6 * math.sin(a)), Y, TZ - round(8.6 * math.cos(a)), f'realms_elite:hall_chair[seat={i}]')
put(0, F + 4, ZN + 5, 'realms_elite:throne')
put(0, F - 6, ZN + 4, 'realms_elite:astral_vault')
# Zostup k trezoru za trónom
for i in range(0, 9): z = ZN + 3; 
box(-3, F - 6, ZN + 3, -3, F + 3, ZN + 3, 'ladder[facing=south]'); box(-3, F - 6, ZN + 2, -3, F + 3, ZN + 2, BRICK); 

# ------------------------------------------------------------------ zápis po chunkoch
used = np.unique(A); re = np.zeros(len(PAL), np.uint16); re[used] = np.arange(len(used)); B = re[A]; pal = [PAL[i] for i in used]
blobs = []; c0 = -(R // 16) - 1
for cx in range(c0, -c0 + 1):
    for cz in range(c0, -c0 + 1):
        c = np.zeros((16, HH, 16), np.uint16); xa, za = cx * 16 + R, cz * 16 + R
        i0, i1, j0, j1 = max(0, xa), min(N, xa + 16), max(0, za), min(N, za + 16)
        if i0 >= i1 or j0 >= j1: continue
        c[i0 - xa:i1 - xa, :, j0 - za:j1 - za] = B[i0:i1, :, j0:j1]
        if c.any(): blobs.append((cx, cz, zlib.compress(c.transpose(1, 2, 0).astype('>u2').tobytes(), 9)))   # poradie y, z, x
out = sys.argv[1] if len(sys.argv) > 1 else 'elite/src/main/resources/data/realms_elite/astral/island.bin'
import os; os.makedirs(os.path.dirname(out), exist_ok=True)
p = json.dumps(pal).encode()
with open(out, 'wb') as f:
    f.write(struct.pack('>iiii', len(p), Y0, HH, len(blobs))); f.write(p)
    for cx, cz, b in blobs: f.write(struct.pack('>iii', cx, cz, len(b)))
    for _, _, b in blobs: f.write(b)
print('paleta', len(pal), 'chunkov', len(blobs), 'kociek', int((A > 0).sum()), 'kB', os.path.getsize(out) // 1024)
np.save('/tmp/fr/astral.npy', B.astype(np.uint16)); json.dump(pal, open('/tmp/fr/astral.json', 'w'))
