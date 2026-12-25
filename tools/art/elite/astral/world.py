"""Astrál: lietajúci ostrov s palácom a sieňou siedmich ako kocky sveta. Z obrázkov zakladateľa (dimenzia-palac-ostrov, sien-siedmich).
Pravá polovica paláca sa kreslí, ľavá je zrkadlo; skleník, altánok a ostrovčeky sa pridávajú potom.
python3 tools/art/elite/astral/world.py  ->  elite/.../data/realms_elite/astral/island.bin (číta world/AstralGenerator)."""
from kit import *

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
import rooms
rooms.palace()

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

rooms.greenhouse()
CX, HW = 79, 12
for x in range(62, CX - HW): ground(x, 13, 'polished_deepslate'); ground(x, 14, 'polished_deepslate'); ground(x, 12, 'polished_deepslate')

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
rooms.vault()
rooms.hall()
rooms.outside()

save(sys.argv[1] if len(sys.argv) > 1 else 'elite/src/main/resources/data/realms_elite/astral/island.bin')
