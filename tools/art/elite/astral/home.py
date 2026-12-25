"""Dom zakladateľa vo svete ľudí: mestské sídlo bankára s veľkou strechou stredného pavilónu. Zvonka nič neprezrádza,
v podkroví za tajnými dverami pracovne je vitráž mory a brána do Astrálu. Priečelie je na +z, trávnik na y = G.
python3 tools/art/elite/astral/home.py  ->  elite/.../data/realms_elite/astral/manor.bin (stavia world/ManorService)"""
import sys
from kit import *

P = G + 1                                      # podlaha prízemia
C1, C2 = P + 7, P + 13                         # stropy (podlaha poschodia a podkrovia)
WALL, BASE, TRIM = 'calcite', 'polished_deepslate', 'smooth_quartz'
ROOF, ROOF2 = 'deepslate_tiles', 'deepslate_bricks'
HX, HZ, CX = 22, 11, 10                        # polovica šírky, hĺbky a šírky stredu
AIR = 'cave_air'                               # vzduch, ktorý pri stavbe vyprázdni miesto (obyčajný sa vynecháva)
PANE, OAK, SPR = 'gray_stained_glass', 'dark_oak_planks', 'spruce_planks'
soft = lambda x, y, z, s: put(x, y, z, s) if get(x, y, z) in ('minecraft:air', 'minecraft:cave_air') else None
def light(x, y, z, n=14): soft(x, y, z, f'light[level={n}]')


def shell():
    # Základ, ktorý vyrovná svah, podlahy a obvodové steny
    for x in range(-HX - 1, HX + 2):
        for z in range(-HZ - 1, HZ + 2): box(x, G - 9, z, x, G, z, 'cobbled_deepslate' if (x + z) % 3 else 'deepslate_bricks')
    box(-HX, P, -HZ, HX, C2, HZ, WALL); box(-HX, P, -HZ, HX, P + 1, HZ, BASE)
    box(-HX + 1, P + 1, -HZ + 1, HX - 1, C1 - 1, HZ - 1, AIR); box(-HX + 1, C1 + 1, -HZ + 1, HX - 1, C2 - 1, HZ - 1, AIR)
    for y in (P, C1, C2): box(-HX + 1, y, -HZ + 1, HX - 1, y, HZ - 1, OAK)
    for z in range(-HZ + 1, HZ):               # parkety a trámy
        for x in range(-HX + 1, HX): put(x, P, z, SPR if (x // 2 + z // 2) % 2 else OAK); put(x, C1, z, 'dark_oak_log[axis=z]' if x % 5 == 0 else OAK)
    # Medziposchodová a hlavná rímsa po celom obvode
    for y, m in ((C1, TRIM), (C2 + 1, TRIM)):
        for x in range(-HX - 1, HX + 2): put(x, y, HZ + 1, stair('smooth_quartz', 'north', 'top')); put(x, y, -HZ - 1, stair('smooth_quartz', 'south', 'top')); put(x, y, HZ, PALE); put(x, y, -HZ, PALE)
        for z in range(-HZ, HZ + 1): put(HX + 1, y, z, stair('smooth_quartz', 'west', 'top')); put(-HX - 1, y, z, stair('smooth_quartz', 'east', 'top')); put(HX, y, z, PALE); put(-HX, y, z, PALE)
    for x in (-HX, -CX - 1, CX + 1, HX):       # nárožné piliere so zárezmi
        for z in (-HZ, HZ):
            s = 1 if z > 0 else -1
            for y in range(P, C2 + 1): put(x, y, z, 'quartz_bricks' if y % 3 else BASE); put(x, y, z + s, 'quartz_bricks' if y % 3 else TRIM) if y not in (C1,) else None


def pane(cx, y, z, w, h, s, axis='z', arch=False, balcony=False):
    """Okno domu: svetlá šambrána, delené sklo, parapet s kvetmi, okenice."""
    r = w // 2
    for i in range(-r - 1, r + 2):
        for j in range(-1, h + 1):
            def at(d, m):
                if axis == 'z': put(cx + i, y + j, z + d * s, m)
                else: put(z + d * s, y + j, cx + i, m)
            edge = abs(i) > r or j < 0 or j == h
            if edge: at(0, TRIM if (abs(i) <= r) else 'quartz_bricks')
            elif arch and j == h - 1 and abs(i) == r: at(0, TRIM)
            else: at(0, PANE if (i + j) % 2 or w < 3 else 'light_gray_stained_glass')
            if j == h: at(1, slab('smooth_quartz') if abs(i) else 'chiseled_quartz_block')
            if j == -1: at(1, stair('smooth_quartz', {('z', 1): 'north', ('z', -1): 'south', ('x', 1): 'west', ('x', -1): 'east'}[axis, s], 'top'))
            if abs(i) == r + 1 and 0 <= j < h and axis == 'z': at(1, f"dark_oak_trapdoor[facing={'south' if s > 0 else 'north'},half=bottom,open=true]")
            if j == 0 and abs(i) <= r and not balcony: at(1, ('potted_allium', 'potted_azure_bluet', 'potted_allium')[abs(i) % 3])


def roofs():
    # Bočné krídla: strmá mansarda s vikiermi a plochým vrchom
    for j in range(8):
        q = (j + 1) // 3
        for sx in (-1, 1):
            a, b = sorted((sx * (CX + 1), sx * (HX - q)))
            box(a, C2 + 2 + j, -HZ + q, b, C2 + 2 + j, HZ - q, ROOF if j % 3 else ROOF2)
            if j < 7: box(a + (sx < 0) * 1, C2 + 2 + j, -HZ + q + 1, b - (sx > 0) * 1, C2 + 2 + j, HZ - q - 1, AIR)
    for sx in (-1, 1):
        for x in range(CX + 2, HX - 2):
            for z in (-HZ + 3, HZ - 3): put(sx * x, C2 + 10, z, 'iron_bars')
        for z in range(-HZ + 3, HZ - 2): put(sx * (HX - 3), C2 + 10, z, 'iron_bars')
        for x in (CX + 4, CX + 9):             # vikiere
            for s in (-1, 1):
                z = s * HZ; X = sx * x
                box(X - 1, C2 + 2, min(z, z - 3 * s), X + 1, C2 + 5, max(z, z - 3 * s), PALE); box(X, C2 + 3, min(z, z - 3 * s), X, C2 + 4, max(z, z - 3 * s), AIR); box(X, C2 + 3, z, X, C2 + 4, z, PANE)
                for d in range(4): put(X - 1, C2 + 6, z - d * s, stair('deepslate_tile', 'east')); put(X + 1, C2 + 6, z - d * s, stair('deepslate_tile', 'west')); put(X, C2 + 6, z - d * s, ROOF); put(X, C2 + 7, z - d * s, slab('deepslate_tile'))
        for z in (-5, 5):                      # komíny
            X = sx * (HX - 5); box(X, C2 + 6, z - 1, X + 1, C2 + 14, z, 'deepslate_bricks'); box(X, C2 + 15, z - 1, X + 1, C2 + 15, z, TRIM); put(X, C2 + 16, z, 'campfire[lit=true]') if z > 0 else put(X, C2 + 16, z, 'flower_pot')
    # Stredný pavilón: vysoká strecha, v nej podkrovie
    H = 19
    for j in range(H):
        q = (j + 1) // 4; a, b = CX - q + 1, HZ - q
        for x in range(-a, a + 1):
            for z in range(-b, b + 1):
                e = min(a - abs(x), b - abs(z)); corner = a - abs(x) < 1 and b - abs(z) < 1
                put(x, C2 + 2 + j, z, TRIM if corner or e < 1 and j == 9 else (ROOF if j % 4 else ROOF2) if e < 1 or j == H - 1 else AIR)
    T = C2 + 2 + H; a, b = CX - 4 + 1, HZ - 4
    box(-a, T, -b, a, T, b, TRIM); box(-a + 1, T + 1, -b + 1, a - 1, T + 1, b - 1, ROOF)
    for x in range(-a, a + 1): put(x, T + 1, b, 'iron_bars'); put(x, T + 1, -b, 'iron_bars')
    for z in range(-b, b + 1): put(a, T + 1, z, 'iron_bars'); put(-a, T + 1, z, 'iron_bars')
    for x in (-a, a):
        for z in (-b, b): put(x, T + 1, z, TRIM); put(x, T + 2, z, 'polished_blackstone_brick_wall'); put(x, T + 3, z, 'lightning_rod')
    # Okrúhle okná v bočných a zadnej ploche vysokej strechy
    def oculus(cx, y, cz, axis, s):
        for a in range(-2, 3):
            for k in range(-2, 3):
                d = math.hypot(a, k)
                if d > 2.5: continue
                m = TRIM if d > 1.5 else 'magenta_stained_glass' if d < .5 else GLASS
                for t in (0, 1): put(*((cx + s * t, y + k, cz + a) if axis == 'x' else (cx + a, y + k, cz + s * t)), m if t == 0 or d > 1.5 else AIR)
    for sx in (-1, 1):
        for z in (-1, 5): oculus(sx * (CX), C2 + 7, z, 'x', sx)
        oculus(sx * (CX - 2), C2 + 15, 2, 'x', sx); oculus(sx * 5, C2 + 7, -HZ + 1, 'z', -1)
    # Štít nad vchodom s okrúhlym oknom
    for j in range(9):
        w = 7 - max(0, j - 2)
        if w < 0: break
        for z in range(HZ - 2, HZ + 2): box(-w, C2 + 2 + j, z, w, C2 + 2 + j, z, WALL if z > HZ - 2 or True else None)
        for z in range(HZ - 3, HZ + 3):
            for s in (-1, 1): put(s * (w + 1), C2 + 2 + j, z, stair('smooth_quartz', 'west' if s > 0 else 'east')) if j >= 2 else put(s * (w + 1), C2 + 2 + j, z, TRIM) if z == HZ + 1 else None
    for x in range(-3, 4):
        for y in range(-3, 4):
            r = math.hypot(x, y)
            if r < 3.5:
                for z in range(HZ - 2, HZ + 2): put(x, C2 + 6 + y, z, None if False else AIR)
                put(x, C2 + 6 + y, HZ + 1, TRIM if r > 2.6 else 'magenta_stained_glass' if r < 1.2 else GLASS if (x + y) % 2 else 'black_stained_glass')
    put(0, C2 + 11, HZ + 1, 'chiseled_quartz_block'); put(0, C2 + 12, HZ + 1, 'polished_blackstone_brick_wall')


def front():
    for sx in (-1, 1):
        for x in (CX + 4, CX + 9):
            for s in (-1, 1): pane(sx * x, P + 3, s * HZ, 3, 3, s); pane(sx * x, C1 + 2, s * HZ, 3, 3, s, arch=True)
        pane(sx * 7, P + 3, HZ, 3, 3, 1); pane(sx * 7, C1 + 2, HZ, 3, 3, 1, arch=True); pane(sx * 6, P + 3, -HZ, 3, 3, -1); pane(sx * 6, C1 + 2, -HZ, 3, 3, -1, arch=True)
        for z in (-5, 5): pane(z, P + 3, sx * HX, 3, 3, sx, 'x'); pane(z, C1 + 2, sx * HX, 3, 3, sx, 'x')
    # Portikus: schody, štyri stĺpy, balkón
    box(-6, G - 6, HZ + 1, 6, P, HZ + 5, BASE)
    for x in range(-6, 7):
        for z in range(HZ + 1, HZ + 6): put(x, P, z, PALE if max(abs(x) - 1, 0) == 5 or z == HZ + 5 else BASE if (x + z) % 2 else TILE)
    for x in range(-4, 5): put(x, P, HZ + 6, stair('smooth_quartz', 'north'))
    for x in (-5, -3, 3, 5): column(x, HZ + 4, P + 1, C1 - 1)
    box(-6, C1, HZ + 1, 6, C1, HZ + 5, PALE)
    for x in range(-6, 7): put(x, C1 + 1, HZ + 5, 'diorite_wall'); put(x, C1, HZ + 6, stair('smooth_quartz', 'north', 'top'))
    for z in range(HZ + 1, HZ + 5): put(-6, C1 + 1, z, 'diorite_wall'); put(6, C1 + 1, z, 'diorite_wall')
    for x in (-6, 0, 6): put(x, C1 + 1, HZ + 5, 'quartz_pillar[axis=y]'); put(x, C1 + 2, HZ + 5, 'lantern' if x else 'flowering_azalea')
    # Vchod a balkónové dvere
    for y0, w in ((P + 1, 1), (C1 + 1, 1)):
        box(-2, y0, HZ, 2, y0 + 4, HZ, 'quartz_bricks'); box(-1, y0 + 2, HZ, 1, y0 + 3, HZ, GLASS if y0 < C1 else PANE); put(0, y0 + 4, HZ, 'chiseled_quartz_block')
        for x in (-1, 1): put(x, y0, HZ, OAK); put(x, y0 + 1, HZ, GLASS if y0 < C1 else PANE)
        for k, half in ((0, 'lower'), (1, 'upper')): put(0, y0 + k, HZ, f'dark_oak_door[facing=north,half={half},hinge=left]')
    for x in (-2, 2): put(x, P + 3, HZ + 1, 'purple_wall_banner[facing=south]')
    for x in (-4, 4): put(x, C1 - 1, HZ + 2, 'lantern[hanging=true]')


def garden():
    Z1 = HZ + 19
    for x in range(-HX - 3, HX + 4):
        for z in range(-HZ - 3, Z1 + 1):
            if get(x, G, z) != 'minecraft:air': continue
            box(x, G - 9, z, x, G - 3, z, 'stone'); box(x, G - 2, z, x, G - 1, z, 'dirt'); put(x, G, z, 'grass_block')
    for z in range(HZ + 6, Z1 + 1):
        for x in range(-2, 3): put(x, G, z, PALE if abs(x) == 2 else 'polished_andesite' if (x + z) % 2 else 'andesite')
    for x in range(-7, 8):                     # fontána v krížení chodníkov
        for z in range(HZ + 7, HZ + 18):
            d = math.hypot(x, z - HZ - 12)
            if d < 5.6: put(x, G, z, PALE if d > 4.7 else 'andesite')
            if d < 3.4: put(x, G, z, 'sea_lantern' if d < 1 else BASE); put(x, G + 1, z, TRIM if d > 2.5 else 'water')
    z = HZ + 12; box(0, G + 1, z, 0, G + 3, z, PIL); put(0, G + 4, z, 'chiseled_quartz_block'); put(0, G + 5, z, 'amethyst_cluster[facing=up]')
    for sx in (-1, 1):
        for x in range(8, HX + 1):             # záhony s nízkym plotom z listov
            for z in range(HZ + 4, Z1 - 2):
                e = min(x - 8, HX - x, z - HZ - 4, Z1 - 3 - z); X = sx * x
                if e == 0: put(X, G + 1, z, 'azalea_leaves[persistent=true]')
                elif e == 2: put(X, G, z, 'andesite')
                elif e == 1 or e > 2: put(X, G + 1, z, ('allium', 'white_tulip', 'azure_bluet', 'allium', 'short_grass')[int(hsh(X, z) * 5)])
        x = sx * 15; z = HZ + 10
        box(x, G + 1, z, x, G + 5, z, 'cherry_log[axis=y]')
        for a in range(-3, 4):
            for b in range(-3, 4):
                for c in range(-2, 3):
                    if math.hypot(a, b, c * 1.4) < 3.4 and (a or b or c > -1): put(x + a, G + 6 + c, z + b, 'cherry_leaves[persistent=true]')
        for x in (3, 9): lamp(sx * x, HZ + 7 if x == 3 else Z1 - 1)
        for z in (-HZ - 3, 0, HZ + 3):  # stĺpiky plota po stranách
            pass
    for x in range(-HX - 3, HX + 4):           # plot okolo pozemku s bránou
        for z in (Z1, -HZ - 3):
            if z == Z1 and abs(x) <= 2: continue
            put(x, G + 1, z, BRICK); put(x, G + 2, z, 'iron_bars'); put(x, G + 3, z, 'iron_bars')
    for z in range(-HZ - 3, Z1 + 1):
        for x in (-HX - 3, HX + 3): put(x, G + 1, z, BRICK); put(x, G + 2, z, 'iron_bars'); put(x, G + 3, z, 'iron_bars')
    for x, z in [(s * (HX + 3), z) for s in (-1, 1) for z in (-HZ - 3, -2, 9, 20, Z1)] + [(s * k, Z1) for s in (-1, 1) for k in (3, 14)] + [(s * k, -HZ - 3) for s in (-1, 1) for k in (3, 14)]:
        box(x, G + 1, z, x, G + 3, z, BRICK); put(x, G + 4, z, TRIM); put(x, G + 5, z, 'lantern' if z == Z1 and abs(x) < 4 else 'polished_blackstone_brick_wall')


def hsh(a, b): return (math.sin(a * 127.1 + b * 311.7) * 43758.5453) % 1
def lamp(x, z): put(x, G + 1, z, BRICK); box(x, G + 2, z, x, G + 3, z, 'polished_blackstone_brick_wall'); put(x, G + 4, z, 'lantern')


def fire(x, z, f, y, up):
    """Kozub: f = kam sa pozerá (east alebo west)."""
    d = 1 if f == 'east' else -1
    box(x, y, z - 2, x, y + up, z + 2, 'deepslate_bricks'); box(x, y, z, x, y + 1, z, 'campfire[lit=true]') if False else None
    for k in (-1, 0, 1): put(x, y, z + k, 'netherrack' if False else 'magma_block' if k == 0 else 'deepslate_bricks'); put(x, y + 1, z + k, 'deepslate_bricks')
    put(x, y, z, 'campfire[lit=true]'); put(x, y + 1, z, AIR); put(x, y + 1, z - 1, 'chiseled_deepslate'); put(x, y + 1, z + 1, 'chiseled_deepslate')
    for k in range(-2, 3): put(x + d, y + 2, z + k, slab('smooth_quartz', 'top'))
    for k in (-2, 2): put(x + d, y + 3, z + k, 'white_candle[candles=3,lit=true]')
    put(x + d, y + 3, z, 'potted_allium')


def carpet(x0, z0, x1, z1, y, inner, rim):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): soft(x, y, z, (rim if min(x - x0, x1 - x, z - z0, z1 - z) == 0 else inner) + '_carpet')


def chandelier(x, y, z):
    for k in (1, 2): put(x, y + k, z, 'iron_chain[axis=y]') if get(x, y + k, z).endswith('air') else None
    put(x, y, z, 'dark_oak_fence')
    for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): put(x + a, y, z + b, 'dark_oak_fence'); put(x + a, y + 1, z + b, 'candle[candles=3,lit=true]')
    put(x, y - 1, z, 'lantern[hanging=true]')


def inside():
    p, u = P + 1, C1 + 1
    for sx in (-1, 1):                         # priečky medzi halou a krídlami, so širokým prechodom
        X = sx * CX
        for z in range(-HZ + 1, HZ):
            for y in list(range(p, C1)) + list(range(u, C2)): put(X, y, z, 'quartz_pillar[axis=y]' if z % 5 == 0 else OAK if y in (p, p + 1, u, u + 1) else 'purple_terracotta' if y < C1 else 'light_gray_terracotta')
        box(X, p, 5, X, p + 3, 7, AIR); box(X, p + 4, 5, X, p + 4, 7, PALE); box(X, u, 5, X, u + 2, 5, AIR)
    # Hala: dvojité schodisko na galériu, lustre, šach na podlahe
    for x in range(-CX + 1, CX):
        for z in range(-HZ + 1, HZ): put(x, P, z, 'polished_diorite' if (x + z) % 2 else 'polished_deepslate')
    box(-6, C1, -4, 6, C1, 7, AIR)
    for i in range(7):
        for sx in (-1, 1):
            z = 1 - i
            for x in (7, 8): put(sx * x, p + i, z, stair('dark_oak', 'north')); box(sx * x, p, z, sx * x, p + i - 1, z, OAK) if i else None; box(sx * x, p + i + 1, z, sx * x, C1 if i > 1 else p + i + 3, z, AIR)
            put(sx * 6, p + i, z, 'dark_oak_fence' if i else 'dark_oak_log[axis=y]'); box(sx * 6, p, z, sx * 6, p + i - 1, z, OAK) if i else None
            put(sx * 6, p + i + 1, z, 'dark_oak_fence')
    box(-9, C1, -HZ + 1, 9, C1, -6, OAK)
    for x in range(-6, 7): put(x, u, -5, 'dark_oak_fence') if abs(x) < 6 else None; put(x, C1, -5, 'dark_oak_log[axis=x]')
    for x in range(-6, 7): put(x, u, 8, 'dark_oak_fence'); put(x, C1, 8, 'dark_oak_log[axis=x]')
    for sx in (-1, 1):
        for z in range(2, 9): put(sx * 6, u, z, 'dark_oak_fence')
    for z in (-1, 4): chandelier(0, C2 - 4, z)
    for x in (-3, 3): put(x, p, -9, 'potted_flowering_azalea_bush'); 
    box(-2, p, -10, 2, p, -10, stair('dark_oak', 'south', 'top')); put(0, p + 1, -10, 'white_candle[candles=4,lit=true]'); box(-2, p + 2, -10, 2, p + 4, -10, 'purple_wool'); box(-1, p + 2, -10, 1, p + 4, -10, 'black_wool'); put(0, p + 3, -10, AME)
    for z in range(-4, HZ): soft(-1, p, z, 'purple_carpet'); soft(0, p, z, 'magenta_carpet' if z % 4 == 0 else 'purple_carpet'); soft(1, p, z, 'purple_carpet')
    # Salón (vľavo dole): kozub, pohovky, knihy, klavír
    fire(-HX + 1, 0, 'east', p, 4); carpet(-19, -3, -13, 3, p, 'purple', 'black')
    for z in (-2, 2):
        for x in range(-18, -14): put(x, p, z, stair('dark_oak', 'north' if z < 0 else 'south'))
    put(-16, p, 0, 'dark_oak_fence'); put(-16, p + 1, 0, 'dark_oak_pressure_plate'); put(-17, p, 0, 'dark_oak_fence'); put(-17, p + 1, 0, 'white_candle[candles=3,lit=true]')
    for x in range(-20, -11):
        if x not in (-19, -18, -20, -14, -13, -15): continue
        put(x, p, -HZ + 1, 'bookshelf') if x not in (-19, -14) else None
    for x in (-12, -11): box(x, p, -HZ + 1, x, p + 3, -HZ + 1, 'bookshelf')
    box(-14, p, 8, -12, p, 9, OAK); box(-14, p + 1, 9, -12, p + 1, 9, 'smooth_quartz_slab[type=bottom]'); put(-13, p, 7, stair('dark_oak', 'south')); put(-20, p, 8, 'jukebox'); put(-20, p, -8, 'potted_flowering_azalea_bush')
    chandelier(-16, C1 - 2, 0); 
    # Jedáleň a kuchyňa (vpravo dole)
    box(14, p, -1, 19, p, 1, slab('dark_oak', 'top'))
    for x in (14, 16, 18): put(x, p, -2, stair('dark_oak', 'north')); put(x + 1, p, 2, stair('dark_oak', 'south')); put(x, p + 1, 0, ('white_candle[candles=3,lit=true]', 'potted_azure_bluet', 'cake')[(x - 14) // 2])
    chandelier(16, C1 - 2, 0)
    for z in range(-10, -5): put(21, p, z, ('smoker[facing=west,lit=true]', 'barrel[facing=up]', 'crafting_table', 'water_cauldron[level=3]', 'smooth_quartz')[z + 10])
    for x in range(12, 21): put(x, p, -10, ('barrel[facing=south]', 'smooth_quartz', 'barrel[facing=up]')[x % 3]); 
    for x in (11, 12, 20): put(x, p + 3, -10, 'dark_oak_slab[type=bottom]'); put(x, p + 4, -10, 'potted_oxeye_daisy')
    fire(HX - 1, 5, 'west', p, 4); put(11, p, 9, 'chiseled_bookshelf[facing=north]')
    # Pracovňa (vľavo hore): stôl bankára, knižnica a tajné dvere
    carpet(-19, -3, -12, 4, u, 'black', 'purple')
    box(-17, u, 0, -14, u, 0, stair('dark_oak', 'north', 'top')); put(-14, u, 1, 'dark_oak_planks'); put(-17, u, 1, 'dark_oak_planks'); put(-16, u, -2, stair('dark_oak', 'north')); put(-17, u + 1, 0, 'white_candle[candles=4,lit=true]'); put(-14, u + 1, 0, 'lectern[facing=south]') if False else put(-14, u + 1, 0, 'potted_allium')
    for x in range(-21, -11):
        if x in (-20, -19, -18, -15, -14, -13): put(x, u, -10, 'bookshelf')
        else: box(x, u, -10, x, C2 - 1, -10, 'bookshelf' if (x % 2) else 'chiseled_bookshelf[facing=south]')
    for z in range(-10, -5): box(-21, u, z, -21, C2 - 1, z, 'bookshelf') if z not in (-7, -6, -5) else None
    chandelier(-16, C2 - 2, 2); put(-20, u, 8, 'cartography_table'); put(-19, u, 9, 'barrel[facing=north]'); put(-12, u, 9, 'potted_flowering_azalea_bush')
    # Spálňa (vpravo hore)
    carpet(13, -3, 19, 4, u, 'purple', 'magenta'); fire(HX - 1, 0, 'west', u, 4)
    for dx in (0, 1): put(15 + dx, u, -9, 'purple_bed[facing=north,part=head]'); put(15 + dx, u, -8, 'purple_bed[facing=north,part=foot]')
    for x in (14, 17): put(x, u, -9, 'dark_oak_planks'); put(x, u + 1, -9, 'lantern'); box(x, u + 2, -9, x, C2 - 1, -9, 'dark_oak_fence') if False else None
    for x in range(14, 18): put(x, C2 - 1, -9, 'purple_wool'); put(x, C2 - 1, -8, slab('dark_oak', 'top'))
    box(12, u, 9, 13, u + 1, 9, 'barrel[facing=north]'); box(19, u, 8, 20, u, 9, 'dark_oak_planks'); put(19, u + 1, 9, 'potted_allium'); chandelier(16, C2 - 2, 2)
    for z in (-2, 2): put(18, u, z, stair('dark_oak', 'north' if z < 0 else 'south')); put(17, u, z, stair('dark_oak', 'north' if z < 0 else 'south'))
    put(18, u, 0, 'dark_oak_fence'); put(18, u + 1, 0, 'dark_oak_pressure_plate')
    for x in (11, 12): box(x, u, -10, x, C2 - 1, -10, 'dark_oak_planks'); put(x, u, -9, f'dark_oak_trapdoor[facing=south,half=bottom,open=true]'); put(x, u + 1, -9, f'dark_oak_trapdoor[facing=south,half=bottom,open=true]')
    box(20, u, -10, 21, C2 - 1, -10, 'bookshelf'); box(20, u, 5, 21, u, 5, slab('dark_oak', 'top')); put(21, u + 1, 5, 'potted_flowering_azalea_bush'); put(14, u, 9, 'potted_flowering_azalea_bush')
    # Salón a hala: rastliny a stolíky, aby rohy neboli prázdne
    for x, z in ((-20, 5), (-12, -8), (-8, 9), (8, 9)): put(x, p, z, 'potted_flowering_azalea_bush' if abs(x) < 10 else 'flowering_azalea')
    # Podkrovie: schody za tajnými dverami vedú z pracovne pod strechu stredu
    a = C2 + 1
    for z in range(8, 11): pass
    for x in range(-CX - 1, CX + 2): 
        for z in range(-HZ + 1, HZ):
            if get(x, a, z) == 'minecraft:air' or get(x, a, z).endswith(WALL): put(x, a, z, AIR)
    box(-13, u, -9, -11, C2 - 1, -5, OAK); box(-12, u, -8, -11, C2 - 1, -6, AIR); box(-12, C2, -8, -11, C2, -8, AIR)
    for y in range(u, C2 + 1): put(-12, y, -8, 'ladder[facing=south]'); put(-12, y, -9, OAK)
    for k, half in ((0, 'lower'), (1, 'upper')): put(-12, u + k, -5, f'dark_oak_door[facing=south,half={half},hinge=left]')
    box(-13, C2 + 1, -9, -9, C2 + 4, -5, AIR); box(-14, C2 + 1, -10, -14, C2 + 4, -4, OAK); box(-13, C2 + 1, -10, -11, C2 + 4, -10, OAK); box(-13, C2 + 1, -4, -11, C2 + 4, -4, OAK); box(-13, C2 + 5, -10, -11, C2 + 5, -4, OAK); put(-13, C2 + 1, -7, 'lantern'); put(-12, C2, -9, OAK)
    attic(C2 + 1)


def attic(a):
    """Tajné podkrovie: vitráž mory svieti zozadu, pred ňou brána do Astrálu, po stranách svetlo a klietky."""
    for x in range(-CX + 1, CX):
        for z in range(-HZ + 2, HZ - 1): put(x, C2, z, TILE if (x + z) % 2 else 'polished_deepslate') if get(x, C2, z) != 'minecraft:ladder[facing=south]' else None
    z = -4                                     # stena s vitrážou
    for x in range(-9, 10):
        for y in range(a, a + 20):
            if get(x, y, z) != 'minecraft:cave_air': continue
            put(x, y, z, BRICK)
    for j in range(17):
        for x in range(-6, 7): put(x, a + 1 + j, z, 'realms_elite:moth_window[tile=%d]' % (x + 6 + (16 - j) * 13)); put(x, a + 1 + j, z - 1, 'light[level=14]') if get(x, a + 1 + j, z - 1).endswith('air') else None
        for x in (-7, 7): put(x, a + 1 + j, z, PALE) if get(x, a + 1 + j, z) != 'minecraft:air' else None
    box(-10, a, -9, -8, a + 3, -5, AIR); box(-9, a, -4, -8, a + 2, -4, AIR); put(-12, C2, -8, 'ladder[facing=south]')
    for x in range(-2, 3):                     # brána
        for y in range(0, 6):
            e = abs(x) == 2 or y == 5
            put(x, a + y, -1, PALE if e else GATE % 'x')
        put(x, a + 6, -1, slab('smooth_quartz'))
    for x in (-3, 3): put(x, a, -1, BRICK); put(x, a + 1, -1, LAN)
    for x in range(-2, 3):
        for z in range(0, 8): put(x, a, z, ('magenta' if abs(x) == 0 else 'purple' if abs(x) == 1 else 'black') + '_carpet')
    for sx in (-1, 1):
        for z in (1, 7): put(sx * 7, a, z, 'dark_oak_planks'); put(sx * 7, a + 1, z, 'potted_allium' if z else 'potted_azure_bluet'); put(sx * 6, a, z, 'dark_oak_planks'); put(sx * 6, a + 1, z, LAN)
        box(sx * 8, a, 3, sx * 8, a + 2, 5, 'bookshelf'); put(sx * 5, a, 8, 'flowering_azalea'); 
        for z in (0, 4): put(sx * 8, a + 4, z, STRIP % ('west' if sx > 0 else 'east'))
    for z in (3, 7):
        for y in range(a + 9, a + 18): put(0, y, z, 'iron_chain[axis=y]')
        put(0, a + 8, z, LAN)


shell(); roofs(); front(); garden(); inside()
for y in (P + 4, C1 + 4):                      # svetlo, aby v dome nič nevzniklo
    for x in range(-20, 21, 5):
        for z in range(-8, 10, 4): light(x, y, z)
for y in (C2 + 4, C2 + 10):
    for x in (-8, -4, 4, 8):
        for z in (-3, 2, 7): light(x, y, z, 11)
for sx in (-1, 1):
    for x in (14, 18):
        for z in (-6, 0, 6): light(sx * x, C2 + 4, z, 8)
save(sys.argv[1])
