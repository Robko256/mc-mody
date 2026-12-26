"""Dom Argosa na kopci vo svete ľudí (schválený koncept 26. 12.): dole hala, pracovňa a jedáleň, na poschodí knižnica, spálňa a kúpeľňa,
v streche tajná komnata s oknom, portálom a policami na predmety amokov. Vnútri tmavé drevo, kameň a kozuby. Všetko v ňom funguje (sk.realms.elite.home).
python3 tools/art/elite/astral/home.py elite/src/main/resources/data/realms_elite/astral/dom.bin  (stavia astral/ManorService)

ManorService sa spolieha na: pozemok x ±44, z −36..64, kopec vysoký HILL blokov nad terénom, portál pri [-7, C2+1, 0]."""
import sys
from kit import *

P = G + 1                                      # podlaha prízemia
C1, C2 = P + 7, P + 13                         # podlaha poschodia a kupoly
HX, HZ, WX, WZ = 18, 12, 13, 12                # polovica šírky a hĺbky domu, vnútorná hrana a čelo krídel
CY, WR = C2 + 8, 6.4                           # stred a polomer okrúhleho okna
AIR = 'cave_air'                               # vzduch, ktorý pri stavbe vyprázdni miesto (obyčajný sa vynecháva)
WALL, TRIM, BASE, BLACK = 'smooth_quartz', 'quartz_bricks', 'polished_andesite', 'black_concrete'
ROOF, ROOF2, PANE, WOODF = 'cyan_terracotta', 'deepslate_tiles', 'gray_stained_glass', 'dark_oak_planks'
Z0, Z1, X1 = -14, 30, 21                       # pozemok
GLASSY, STEEL = 'black_stained_glass_pane', 'iron_bars'
soft = lambda x, y, z, s: put(x, y, z, s) if get(x, y, z) in ('minecraft:air', 'minecraft:cave_air') else None
def light(x, y, z, n=14): soft(x, y, z, f'light[level={n}]')
def empty(x, y, z): return get(x, y, z) in ('minecraft:air', 'minecraft:cave_air')
def inside_plan(x, z): return abs(x) < HX and abs(z) < HZ or WX < abs(x) < HX and 0 < z < WZ


def shell():
    parts = [(-HX, -HZ, HX, HZ)]
    for x0, z0, x1, z1 in parts:
        for x in range(x0 - 1, x1 + 2):
            for z in range(z0 - 1, z1 + 2): box(x, G - 9, z, x, G, z, 'cobbled_deepslate' if (x + z) % 3 else 'deepslate_bricks')
        box(x0, P, z0, x1, C2, z1, WALL); box(x0, P, z0, x1, P + 1, z1, BASE)
    for y0, y1 in ((P + 1, C1 - 1), (C1 + 1, C2 - 1)):
        for x0, z0, x1, z1 in parts: box(x0 + 1, y0, z0 + 1, x1 - 1, y1, z1 - 1, AIR)
    # Rímsy a nárožné piliere
    for y in (C1, C2 + 1):
        for x in range(-HX - 1, HX + 2):
            for z in range(-HZ - 1, WZ + 2):
                if inside_plan(x, z) or get(x, C2, z) != 'minecraft:air': continue
                near = [f for f, dx, dz in (('north', 0, -1), ('south', 0, 1), ('west', -1, 0), ('east', 1, 0)) if get(x + dx, C2, z + dz) != 'minecraft:air']
                if near: put(x, y, z, stair('smooth_quartz', near[0], 'top'))
    for x, z, dx, dz in [(s * HX, z, s, t) for s in (-1, 1) for z, t in ((-HZ, -1), (WZ, 1))] + [(s * WX, WZ, -s, 1) for s in (-1, 1)]:
        for y in range(P, C2 + 1):
            if y == C1: continue
            m = TRIM if y > P + 1 else 'polished_deepslate'
            put(x, y, z + dz, m); put(x + dx, y, z, m); put(x, y, z, m)
    for x in (-HX, HX):                        # zvislé členenie bokov
        for z in (-4, 2, 9): [put(x + (1 if x > 0 else -1), y, z, TRIM) for y in range(P + 1, C2 + 1) if y != C1]
    for sx in (-1, 1):
        for x in (3, 7, 12): [put(sx * x, y, HZ + 1, TRIM) for y in range(P + 1, C2 + 1) if y != C1 and x < WX]
        for x in (10, 16): [put(sx * x, y, -HZ - 1, TRIM) for y in range(P + 1, C2 + 1) if y != C1]
        for z in (): [put(sx * (WX - 1), y, z, TRIM) for y in range(P + 1, C2 + 1) if y != C1]


def win(c, y, z, h, s, axis='z', w=3, rail=False):
    """Vysoké francúzske okno: tmavý rám, delenie v hornej štvrtine, svetlá rímsa, na poschodí nízke zábradlie."""
    def at(i, j, d, m): put(*((c + i, y + j, z + d * s) if axis == 'z' else (z + d * s, y + j, c + i)), m)
    lo = -(w // 2); hi = lo + w - 1
    f = {('z', 1): 'north', ('z', -1): 'south', ('x', 1): 'west', ('x', -1): 'east'}[axis, s]
    for i in range(lo, hi + 1):
        for j in range(h): at(i, j, 0, PANE)
        at(i, h, 1, stair('smooth_quartz', f, 'top')); at(i, -1, 1, slab('smooth_quartz', 'top'))
        if rail: at(i, 0, 1, STEEL)
    at(lo + w // 2, h, 1, 'chiseled_quartz_block')


def windows():
    for sx in (-1, 1):
        for x in (5, 10): win(sx * x, P + 2, HZ, 4, 1); win(sx * x, C1 + 1, HZ, 4, 1, rail=True)
        for x in (15, 20): win(sx * x, P + 2, WZ, 4, 1)
        for x in (13, 19):
            if sx > 0: win(sx * x, P + 2, -HZ, 4, -1)
            win(sx * x, C1 + 1, -HZ, 4, -1, rail=True)
        for z in (-7, -1, 5, 13):
            if sx > 0 or z > -5: win(z, P + 2, sx * HX, 4, sx, 'x')
            win(z, C1 + 1, sx * HX, 4, sx, 'x', rail=True)
    for x in (-20, -15): win(x, C1 + 1, WZ, 4, 1, rail=True)
    for x in (-6, -2, 2, 6): [put(x, y, -HZ - 1, TRIM) for y in range(P + 1, C2 + 1) if y != C1]
    for x in (-4, 0, 4):                       # slepé okná za schodiskom
        for y in (P + 2, C1 + 1):
            box(x - 1, y, -HZ, x + 1, y + 3, -HZ, 'black_stained_glass'); box(x - 1, y, -HZ + 1, x + 1, y + 3, -HZ + 1, BLACK)
            for i in (-1, 0, 1): put(x + i, y + 4, -HZ - 1, stair('smooth_quartz', 'south', 'top')); put(x + i, y - 1, -HZ - 1, slab('smooth_quartz', 'top'))
    # Sklená stena spálne na čele pravého krídla
    for x in range(14, 22):
        for y in range(C1 + 1, C2): put(x, y, WZ, BLACK if x in (16, 19) or y == C2 - 2 else 'light_gray_stained_glass')
        put(x, C2, WZ + 1, stair('smooth_quartz', 'north', 'top'))


def roofs():
    parts = [(-HX, -HZ, HX, HZ)]
    for hollow in (0, 1):
        for x0, z0, x1, z1 in parts:
            for j in range(3 - hollow):
                q = (j + 1) // 2 + hollow; b = 0 if z0 == 0 else q
                box(x0 + q, C2 + 2 + j, z0 + b, x1 - q, C2 + 2 + j, z1 - q, AIR if hollow else ROOF if j % 3 else ROOF2)
    for x in range(-HX, HX + 1):               # kovaný hrebeň po obvode plochej časti
        for z in range(-HZ, WZ + 1):
            if get(x, C2 + 4, z) == 'minecraft:air' or get(x, C2 + 5, z) != 'minecraft:air': continue
            if any(get(x + a, C2 + 4, z + b) == 'minecraft:air' for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): put(x, C2 + 5, z, STEEL)
    def dormer(cx, z, s):
        for d in range(4):
            Z = z - s * d
            box(cx - 1, C2 + 2, Z, cx + 1, C2 + 5, Z, WALL); box(cx, C2 + 3, Z, cx, C2 + 4, Z, AIR if d else PANE)
            put(cx - 1, C2 + 6, Z, stair('deepslate_tile', 'east')); put(cx + 1, C2 + 6, Z, stair('deepslate_tile', 'west')); put(cx, C2 + 6, Z, ROOF); put(cx, C2 + 4, Z, slab('deepslate_tile'))
        put(cx, C2 + 5, z, 'chiseled_quartz_block')
    for sx in (-1, 1):
        dormer(sx * 15, WZ, 1); dormer(sx * 20, WZ, 1); dormer(sx * 13, -HZ, -1); dormer(sx * 19, -HZ, -1)
        for z in (-6, 5): box(sx * 18, C2 + 4, z, sx * 17, C2 + 11, z + 1, TRIM); box(sx * 18, C2 + 12, z, sx * 17, C2 + 12, z + 1, 'polished_deepslate'); put(sx * 17, C2 + 13, z, 'flower_pot'); put(sx * 18, C2 + 13, z + 1, 'flower_pot')


def dome():
    """Bubon a kupola nad stredom; vpredu valený štít s okrúhlym oknom mory. Zvonka svetlé, zvnútra tmavé."""
    top = C2 + 12
    for x in range(-11, 12):
        for z in range(-11, 12):
            r = math.hypot(x, z)
            for y in range(C2 + 1, top + 12):
                if y <= top: R1 = 10.4
                else:
                    k = (y - top) / 10.6
                    if k >= 1: continue
                    R1 = 10.4 * math.sqrt(1 - k * k)
                if r > R1: continue
                if r > R1 - 1.25 or y > top + 9: m = (WALL if y < top - 1 else TRIM) if y <= top else ROOF2 if min(abs(x), abs(z), abs(abs(x) - abs(z))) < 1 else ROOF
                elif r > R1 - 2.3 or y > top + 8: m = BRICK
                else: m = AIR
                put(x, y, z, m)
    for x in range(-12, 13):
        for z in range(-12, 13):
            if 10.4 < math.hypot(x, z) <= 11.4 and z < HZ: put(x, top, z, slab('smooth_quartz', 'top')); put(x, top + 1, z, slab('deepslate_tile'))
    for a in range(8):                         # pilastre bubna
        x, z = round(10.9 * math.cos(math.pi * (a + .5) / 4)), round(10.9 * math.sin(math.pi * (a + .5) / 4))
        if z < 8: box(x, C2 + 6, z, x, top - 1, z, TRIM)
    box(0, top + 10, 0, 0, top + 11, 0, TRIM); put(0, top + 12, 0, 'chiseled_quartz_block'); put(0, top + 13, 0, 'polished_blackstone_brick_wall'); put(0, top + 14, 0, 'lightning_rod')
    for z in range(2, HZ + 2):                 # valený štít
        for x in range(-9, 10):
            for y in range(C2 + 1, CY + 10):
                d = math.hypot(x, y - CY) if y > CY else abs(x)
                if d > 9.3: continue
                outside = math.hypot(x, z) > 8.2 or y > top
                if z < 9 and not outside: continue
                if math.hypot(x, z) <= 10.4 * math.sqrt(max(0, 1 - (max(0, y - top) / 10.6) ** 2)) - 2.3 and z < 9: continue
                if z >= 10: m = WALL if d <= 8.4 else TRIM
                elif d > 8.4: m = ROOF if y > CY else WALL
                elif d > 7.4: m = BRICK
                else: m = AIR
                put(x, y, z, m)
    for x in range(-8, 9):                     # okno: 13 × 13 výrez vitráže, dvojitý svetlý prstenec, tmavý rub
        for y in range(CY - 8, CY + 9):
            d = math.hypot(x, y - CY)
            if d <= WR: put(x, y, HZ, f'realms_elite:moth_window[tile={x + 6 + (CY + 6 - y) * 13}]'); put(x, y, HZ + 1, AIR); put(x, y, HZ - 1, AIR)
            elif d <= 7.5: put(x, y, HZ, 'polished_deepslate'); put(x, y, HZ + 1, TRIM); put(x, y, HZ - 1, 'polished_blackstone')
            elif y > C2 and (d <= 8.4 or y <= CY): put(x, y, HZ - 1, BRICK)


def grid(x0, z0, x1, z1, y, a, b, step):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): put(x, y, z, b if (x - x0) % step == 0 or (z - z0) % step == 0 else a)


def door():
    y = P + 1
    box(-2, y, HZ, 2, y + 5, HZ, 'polished_blackstone'); box(-1, y, HZ, 1, y + 4, HZ, PANE); box(-1, y + 2, HZ, 1, y + 2, HZ, BLACK)
    for x in (-1, 1): box(x, y, HZ, x, y + 1, HZ, WOODF)
    for k, half in ((0, 'lower'), (1, 'upper')): put(0, y + k, HZ, f'dark_oak_door[facing=north,half={half},hinge=left]')
    # Široké schody a hladký prístrešok
    box(-5, G - 6, HZ + 1, 5, P, HZ + 3, BASE)
    for x in range(-5, 6): put(x, P, HZ + 4, stair('polished_andesite', 'north'))
    for z in range(HZ + 1, HZ + 4): put(-6, P, z, stair('polished_andesite', 'east')); put(6, P, z, stair('polished_andesite', 'west'))
    box(-4, C1, HZ + 1, 4, C1, HZ + 3, WALL)
    for x in range(-4, 5): put(x, C1, HZ + 4, stair('smooth_quartz', 'north', 'top')); put(x, C1 + 1, HZ + 3, STEEL)
    for z in (HZ + 1, HZ + 2): put(-4, C1 + 1, z, STEEL); put(4, C1 + 1, z, STEEL)
    for sx in (-1, 1): column(sx * 4, HZ + 3, P + 1, C1 - 1); put(sx * 2, C1 - 1, HZ + 2, 'lantern[hanging=true]')
    win(0, C1 + 1, HZ, 4, 1)


def garden():
    for x in range(-X1, X1 + 1):
        for z in range(Z0, Z1 + 1):
            if get(x, G, z) != 'minecraft:air': continue
            box(x, G - 9, z, x, G - 3, z, 'stone'); box(x, G - 2, z, x, G - 1, z, 'dirt'); put(x, G, z, 'pale_moss_block')
    for x in range(-12, 13):                   # čestný dvor
        for z in range(HZ + 1, Z1):
            if get(x, G, z) == 'minecraft:pale_moss_block' and (z < WZ + 2 or abs(x) < 4 or math.hypot(x, z - 22) < 7.5):
                put(x, G, z, 'polished_andesite' if abs(x) in (3, 12) or z % 5 == 0 else 'smooth_stone')
    for x in range(-5, 6):                     # nízky kruhový bazén so stupňovitou fontánou
        for z in range(17, 28):
            d = math.hypot(x, z - 22)
            if d < 4.6: put(x, G, z, 'polished_deepslate'); put(x, G + 1, z, WALL if d > 3.6 else 'water')
    box(-1, G + 1, 21, 1, G + 1, 23, TRIM); box(0, G + 2, 22, 0, G + 3, 22, 'quartz_pillar'); put(0, G + 4, 22, 'chiseled_quartz_block'); put(0, G + 5, 22, 'polished_blackstone_wall'); put(0, G + 6, 22, LAN)
    for a, b, f in ((1, 0, 'west'), (-1, 0, 'east'), (0, 1, 'north'), (0, -1, 'south')): put(a, G + 4, 22 + b, stair('smooth_quartz', f, 'top')); put(a, G + 2, 22 + b, stair('smooth_quartz', f))
    for sx in (-1, 1):
        for x0, x1, z0, z1 in ((9, 19, 20, 28),):   # strihaný živý plot okolo bielych ruží
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    e = min(x - x0, x1 - x, z - z0, z1 - z); X = sx * x
                    if math.hypot(x, z - 22) < 8.6: continue
                    if e == 0: put(X, G + 1, z, 'pale_oak_leaves[persistent=true]')
                    elif e == 1: put(X, G, z, 'smooth_stone')
                    elif e == 2: put(X, G + 1, z, 'closed_eyeblossom')
                    elif e == 3: put(X, G + 1, z, 'pale_oak_leaves[persistent=true]')
        for x, z in ((14, 24),):      # ihlany z tisu
            for j in range(6): [put(sx * x + a, G + 1 + j, z + b, 'pale_oak_leaves[persistent=true]') for a in (-1, 0, 1) for b in (-1, 0, 1) if abs(a) + abs(b) <= (1 if j < 4 else 0)]
        for z in (WZ + 1, 28): lamp(sx * 6, z)
        lamp(sx * 10, HZ + 3)
    # Vysoký múr a otvorená kovaná brána
    for x in range(-X1, X1 + 1):
        for z in range(Z0, Z1 + 1):
            if not (abs(x) == X1 or z in (Z0, Z1)): continue
            if z == Z1 and abs(x) <= 3: continue
            post = abs(x) == X1 and (z - Z0) % 11 == 0 or z in (Z0, Z1) and (abs(x) - 4) % 7 == 0
            put(x, G + 1, z, 'polished_deepslate'); box(x, G + 2, z, x, G + 4 + post, z, TRIM if post else WALL); put(x, G + 5 + post, z, slab('deepslate_tile') if not post else 'polished_deepslate')
    for sx in (-1, 1):
        box(sx * 4, G + 1, Z1, sx * 5, G + 6, Z1, TRIM); box(sx * 4, G + 7, Z1, sx * 5, G + 7, Z1, 'polished_deepslate'); put(sx * 4, G + 8, Z1, 'lantern')
        for z in range(Z1 - 3, Z1): box(sx * 4, G + 1, z, sx * 4, G + 5 - (Z1 - 1 - z) // 2, z, STEEL)
    for z in (Z1,): [put(x, G, z, 'polished_andesite') for x in range(-3, 4)]


def lamp(x, z): put(x, G + 1, z, 'polished_deepslate'); box(x, G + 2, z, x, G + 4, z, 'polished_blackstone_wall'); put(x, G + 5, z, LAN)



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
def windows():
    for sx in (-1, 1):
        for x in (9, 14): win(sx * x, P + 2, HZ, 4, 1); win(sx * x, C1 + 1, HZ, 4, 1, rail=True); win(sx * x, C1 + 1, -HZ, 4, -1, rail=True); win(sx * x, P + 2, -HZ, 4, -1)
        for z in (-6, 0, 6): win(z, P + 2, sx * HX, 4, sx, 'x'); win(z, C1 + 1, sx * HX, 4, sx, 'x', rail=True)
shell()
p, u, a = P + 1, C1 + 1, C2 + 1
# nízka strecha bez povaly: tri vrstvy a kovaný hrebeň
for j in range(3): box(-HX + (j + 1) // 2, C2 + 2 + j, -HZ + (j + 1) // 2, HX - (j + 1) // 2, C2 + 2 + j, HZ - (j + 1) // 2, ROOF if j % 3 else ROOF2)
for x in range(-HX + 1, HX):
    for z in range(-HZ + 1, HZ):
        if abs(x) == HX - 1 or abs(z) == HZ - 1: put(x, C2 + 5, z, STEEL)
for sx in (-1, 1):
    for z in (-7, 6): box(sx * 14, C2 + 5, z, sx * 15, C2 + 8, z + 1, TRIM); box(sx * 14, C2 + 9, z, sx * 15, C2 + 9, z + 1, 'polished_deepslate')
dome(); windows()
for x in range(-9, 10): put(x, C2 + 5, HZ, WALL) if get(x, C2 + 5, HZ).endswith('bars') else None
box(-HX + 1, C2, -HZ + 1, HX - 1, C2, HZ - 1, WALL); garden()
# ------------------------------------------------ steny haly a šachta výťahu v strede zadnej steny
box(-7, p, -10, -7, C2 - 1, 10, WALL); box(7, p, -10, 7, C2 - 1, 10, WALL); box(-6, C1, -10, 6, C1, 10, AIR)
for sx in (-1, 1):
    for z in (-3, 3, 9): box(sx * 7, p, z, sx * 7, C2 - 1, z, TRIM)
LZ, DZ = -9, -7
def lift_door(y, n):
    box(-1, y, DZ, 1, y + 2, DZ, AIR); put(0, y, DZ, f'realms_elite:home_lift_door[facing=south,floor={n}]')
    for x in (-2, 2): box(x, y, DZ, x, y + 3, DZ, 'gold_block')
    box(-1, y + 3, DZ, 1, y + 3, DZ, 'gold_block'); put(3, y + 1, DZ + 1, H('panel', 'south', 0, 'true'))
RING = a + 3                                   # podlaha ochodze je na RING − 1
for x in range(-2, 3):
    for z in range(-10, DZ + 1):
        for y in range(P, RING + 4): put(x, y, z, AIR if abs(x) < 2 and z < DZ and y > P else BRICK if y >= C2 else WALL)
box(-2, p, DZ, 2, C2 - 1, DZ, 'polished_blackstone')
# ------------------------------------------------ hala: dve bočné ramená schodov na galériu pred výťahom
for x in range(-6, 7):
    for z in range(-6, 11): put(x, P, z, BLACK if abs(x) == 6 or z in (-6, 10) or (abs(x) + abs(z - 3)) % 5 == 0 else WALL)
box(-6, p, -10, -3, C2 - 1, -7, WALL); box(3, p, -10, 6, C2 - 1, -7, WALL)
box(-6, C1, -6, 6, C1, -4, WALL)
for x in range(-6, 7): put(x, C1 - 1, -4, slab('smooth_quartz', 'top')) if abs(x) < 5 else None
for sx in (-1, 1):
    for i in range(7):
        z = 3 - i
        for x in (5, 6): box(sx * x, p, z, sx * x, p + i, z, WALL); put(sx * x, p + i, z, stair('polished_blackstone' if x == 5 else 'smooth_quartz', 'north'))
        if i: put(sx * 4, p + i, z, GLASSY); 
    for q in (5, 6): box(sx * q, C1, -4, sx * q, C1, -4, WALL)
for x in range(-4, 5): put(x, u, -4, GLASSY)
lift_door(p, 1); lift_door(u, 2)
for x in (-1, 0, 1):
    for z in range(-5, 11): put(x, p, z, ('gray' if x == 0 else 'black') + '_carpet')
for sx in (-1, 1):
    box(sx * 7, p, 5, sx * 7, p + 3, 7, AIR); box(sx * 7, u, -6, sx * 7, u + 2, -5, AIR); put(sx * 4, p, 9, H('cabinet', 'north')); put(sx * 4, p + 1, 9, 'potted_closed_eyeblossom'); tall('lamp', sx * 3, p, -5, 'south'); sofa(sx * 6, p, 8 if sx > 0 else 6 + 2, 'west' if sx > 0 else 'east', 1) if False else None
    put(sx * 6, u + 1, 2, H('sconce', 'west' if sx > 0 else 'east', 0, 'true')); put(sx * 6, p + 2, 9, H('sconce', 'west' if sx > 0 else 'east', 0, 'true'))
put(0, C2 - 1, 2, H('chandelier', 'south', 0, 'true')); put(0, C2 - 1, 7, H('chandelier', 'south', 0, 'true'))
# ------------------------------------------------ prízemie vľavo: pracovňa
grid(-16, -10, -8, 10, P, WOODF, 'stripped_dark_oak_log[axis=x]', 4)
row('desk', -11, p, -5, 'south', 3); put(-12, p, -7, H('armchair', 'south')); put(-14, p, -2, H('armchair', 'north')); put(-10, p, -2, H('armchair', 'north'))
for x in range(-16, -7):
    if x not in (-15, -14, -13, -10, -9, -8): books(x, -10, 'south', p, p + 4)
for z in (3, 9, -3): books(-16, z, 'east', p, p + 4)
row('sofa', -11, p, 8, 'north', 3); put(-10, p, 5, H('table', 'north', 3)); put(-13, p, 5, H('armchair', 'east')); tall('lamp', -8, p, 10, 'west'); tall('lamp', -16, p, -8, 'east')
rug(-15, -7, -9, -1, p); rug(-14, 3, -9, 8, p); put(-12, C1 - 1, -4, H('chandelier', 'south', 0, 'true')); put(-12, C1 - 1, 5, H('chandelier', 'south', 0, 'true'))
# ------------------------------------------------ prízemie vpravo: jedáleň s kuchynskou linkou
grid(8, -10, 16, 10, P, 'polished_deepslate', 'polished_blackstone', 4)
for x in (11, 12):
    for z in range(-5, 6): put(x, p, z, H('table', 'north', 3 if z in (-5, 5) else 1))
for z in range(-4, 5, 2): put(10, p, z, H('chair', 'east')); put(13, p, z, H('chair', 'west'))
put(11, p, -6, H('armchair', 'south')); put(12, p, 6, H('armchair', 'north')); put(12, p + 1, -4, H('dinner_bell', 'north'))
for z in (-2, 2): put(11, p + 1, z, 'white_candle[candles=4,lit=true]')
put(12, p + 1, 0, 'potted_closed_eyeblossom'); rug(9, -7, 14, 7, p)
for i, x in enumerate(range(8, 17)): put(x, p, -10, ('barrel[facing=up]', H('cabinet', 'south'), 'smoker[facing=south,lit=true]', H('cabinet', 'south'), 'crafting_table', H('cabinet', 'south'), 'water_cauldron[level=3]', H('cabinet', 'south'), 'barrel[facing=up]')[i])
tall('lamp', 16, p, 9, 'west'); tall('lamp', 8, p, 9, 'east'); put(12, C1 - 1, -3, H('chandelier', 'south', 0, 'true')); put(12, C1 - 1, 3, H('chandelier', 'south', 0, 'true'))
# ------------------------------------------------ poschodie: vľavo knižnica s klavírom, vpravo spálňa
grid(-16, -10, -8, 10, C1, WOODF, 'stripped_dark_oak_log[axis=x]', 4); grid(8, -10, 16, 10, C1, 'light_gray_concrete', WALL, 4)
for z in range(-2, 10): books(-8, z, 'west', u, C2 - 2)
for z in (3, 9, -3): books(-16, z, 'east', u, C2 - 2)
row('piano', -12, u, -7, 'north', 2); put(-11, u, -8, H('stool', 'south')); sofa(-10, u, 7, 'north'); put(-11, u, 4, H('table', 'north', 3)); put(-13, u, 1, H('armchair', 'south')); put(-10, u, 1, H('armchair', 'south')); tall('lamp', -16, u, 6, 'east')
rug(-14, 0, -9, 7, u); put(-12, C2 - 1, -5, H('chandelier', 'south', 0, 'true')); put(-12, C2 - 1, 4, H('chandelier', 'south', 0, 'true'))
for x in (11, 12): put(x, u, 9, 'blue_bed[facing=south,part=foot]'); put(x, u, 10, 'blue_bed[facing=south,part=head]')
for x in (10, 13): put(x, u, 10, H('cabinet', 'north', 1))
NEBESA(10, 13, 8, 10, u)
tall('lamp', 16, u, 9, 'west'); tall('lamp', 8, u, 9, 'east'); rug(9, 3, 14, 8, u)
for z in (-2, -1, 0, 1, 2): tall('wardrobe', 8, u, z, 'east')
put(12, C2 - 1, 4, H('chandelier', 'south', 0, 'true'))
# kúpeľňa za priečkou: vaňa s vodou, zrkadlá, skrinky
box(8, u, -4, 16, C2 - 1, -4, WALL); box(9, u, -4, 10, u + 2, -4, AIR)
grid(8, -10, 16, -5, C1, 'polished_blackstone', WALL, 3)
box(12, u, -9, 15, u, -6, WALL); box(13, u, -8, 14, u, -7, 'water'); put(12, u + 1, -9, 'white_candle[candles=4,lit=true]'); put(15, u + 1, -9, 'potted_closed_eyeblossom')
for x in (8, 9, 10): put(x, u, -10, H('cabinet', 'south'))
tall('mirror', 11, u, -10, 'south'); put(8, u + 2, -6, H('sconce', 'east', 0, 'true')); put(12, C2 - 1, -7, H('chandelier', 'south', 0, 'true')); rug(10, -8, 11, -6, u)
row('sofa', 13, u, 0, 'south', 3); put(12, u, 2, H('table', 'north', 3)); tall('mirror', 16, u, -2, 'west'); tall('mirror', 16, u, -1, 'west'); row('desk', 13, u, -3, 'south', 3)
for x in (14, 15): put(x, u, 10, H('cabinet', 'north'))
# pracovňa a jedáleň: využitá aj vnútorná stena
for z in range(-9, 4): books(-8, z, 'west', p, p + 4)
for z in list(range(-8, 4)): put(8, p, z, H('cabinet', 'east'))
for z in (-6, -2, 2): put(8, p + 1, z, 'white_candle[candles=4,lit=true]'); put(8, p + 3, z, H('sconce', 'east', 0, 'true'))
for z in (-3, 3, 9): put(16, p, z, 'barrel[facing=west]'); put(16, p + 1, z, 'barrel[facing=west]')
door()
put(0, u + 3, HZ, get(1, u + 3, HZ))
# ------------------------------------------------ komnata v streche
for x in range(-10, 11):
    for z in range(-10, 11):
        r = math.hypot(x, z)
        if r <= 9 or abs(x) < 9 and 0 < z < HZ:
            if not (abs(x) < 2 and z < DZ): put(x, C2, z, 'gold_block' if 4.5 < r < 5.4 else TILE if (x + z) % 2 else 'polished_deepslate')
for x in range(-9, 10):                        # veľké okno: otvor a svetlý prstenec
    for y in range(CY - 8, CY + 9):
        d = math.hypot(x, y - CY)
        if d <= 7.4 and y > C2:
            for z in range(HZ - 2, HZ + 4): put(x, y, z, AIR)
        elif d <= 8.5 and y > C2: put(x, y, HZ, 'polished_deepslate'); put(x, y, HZ + 1, TRIM); put(x, y, HZ - 1, BRICK)
for x in range(-7, 8):                         # balkón
    for z in range(HZ + 1, HZ + 6):
        d = math.hypot(x, (z - HZ) * 1.35)
        if d < 7.6:
            put(x, C2, z, WALL); put(x, C2 - 1, z, slab('smooth_quartz', 'top') if d > 5 else WALL)
            if d > 6.2 or math.hypot(x, (z + 1 - HZ) * 1.35) >= 7.6: put(x, a, z, STEEL)
for x in range(-2, 3):                         # šachta vnútri kupoly
    for z in range(-10, DZ + 1):
        for y in range(C2, RING + 4): put(x, y, z, AIR if abs(x) < 2 and z < DZ else BRICK)
box(-2, RING + 4, -10, 2, RING + 4, DZ, BRICK); lift_door(a, 3)
# bez ochodze a sôch; dve police na predmety s amokmi po stranách výťahu
free = lambda x, y, z: get(x, y, z) in AIRS
n = 0
for s in (-1, 1): box(s * 3, a, -6, s * 6, a + 3, -6, 'polished_blackstone'); [put(s * x, a, -5, AIR) for x in range(3, 7)]
# portál vľavo, premena vpravo, kľuka a pohodlie pri okne
for z in range(-2, 3):
    for y in range(6): put(-7, a + y, z, 'gold_block' if abs(z) == 2 or y == 5 else GATE % 'z'); put(-8, a + y, z, BRICK)
for z in (0, 1): tall('mirror', 7, a, z, 'west')
for z in (-2, -1, 2): tall('wardrobe', 7, a, z, 'west')
put(6, a, 8, 'polished_deepslate'); put(6, a + 1, 8, H('window_crank', 'west')); put(-5, a, 6, H('armchair', 'south')); tall('lamp', -7, a, 6, 'south'); tall('lamp', 7, a, 6, 'south')
for z in range(-6, 11): [put(x, a, z, ('gray' if abs(x) < 2 else 'black') + '_carpet') for x in range(-2, 3) if free(x, a, z)]
for z in (-1, 0, 1): [put(x, a, z, 'black_carpet') for x in range(-6, -2) if free(x, a, z)]
for y in range(CY + 9, CY + 14): soft(0, y, 0, 'iron_chain[axis=y]')
for z in range(27, 30): box(-4, G + 1, z, -4, G + 6, z, AIR); box(4, G + 1, z, 4, G + 6, z, AIR)

# ------------------------------------------------ tmavé obloženie: drevo do pol steny, tkanina, stĺpiky; steny majú vlastnú vnútornú vrstvu
FAB = {(0, 0): 'gray_terracotta', (1, 0): 'black_terracotta', (-1, 0): 'dark_oak_planks', (-1, 1): 'dark_oak_planks', (1, 1): 'gray_terracotta', (0, 1): 'gray_terracotta'}
def mat(x, y, z, c):
    f = int(y > C1); r = y - (C1 if f else P) - 1; top = (C2 if f else C1) - 1; k = 0 if abs(x) < 7 else 1 if x > 0 else -1
    if c % 4 == 0: return 'stripped_dark_oak_log[axis=y]'
    return 'dark_oak_planks' if r < 2 else 'stripped_dark_oak_log[axis=x]' if r == 2 or y == top else FAB[k, f]
for y in range(P, C2):
    for x in range(-17, 18):
        for z in range(-11, 12):
            if abs(x) == 17 or abs(z) == 11:
                if y in (P, C1): put(x, y, z, 'dark_oak_planks'); continue
                o = [get(x + (1 if x > 0 else -1), y, z)] if abs(x) == 17 and abs(z) < 11 else [get(x, y, z + (1 if z > 0 else -1))] if abs(x) < 17 else ['s']
                if 'glass' in o[0] or 'door' in o[0] or o[0] in AIRS: continue
                n = [get(x + a_, y, z + (1 if z > 0 else -1)) for a_ in (-1, 1)] if abs(x) < 17 else [get(x + (1 if x > 0 else -1), y, z + a_) for a_ in (-1, 1)]
                put(x, y, z, 'realms_elite:home_curtain' if any('glass' in q for q in n) else mat(x, y, z, z if abs(x) == 17 else x))
            else:
                b = get(x, y, z)
                if b in ('minecraft:smooth_quartz', 'minecraft:quartz_bricks'): put(x, y, z, 'polished_deepslate' if y == P and abs(x) < 7 else 'dark_oak_planks' if y in (P, C1) else mat(x, y, z, z if abs(x) == 7 else x))
                elif 'smooth_quartz_stairs' in b: put(x, y, z, b.replace('smooth_quartz', 'dark_oak'))
                elif 'smooth_quartz_slab' in b: put(x, y, z, b.replace('smooth_quartz', 'dark_oak'))
                elif 'light_gray_concrete' in b: put(x, y, z, 'spruce_planks')
for x in range(-17, 18):
    for z in range(-11, 12):
        if get(x, C2, z) == 'minecraft:smooth_quartz' or abs(x) > 8 and 'tile' in get(x, C2, z): put(x, C2, z, 'stripped_dark_oak_log[axis=z]' if x % 4 == 0 else 'dark_oak_planks')
for x in range(12, 16):                        # vaňa z čierneho kameňa
    for z in range(-9, -5):
        if 'water' not in get(x, u, z): put(x, u, z, 'polished_blackstone')
def krb(sx, zc, y, n):
    """Kozub na vnútornej stene s obrazom nad rímsou."""
    f = 'east' if sx > 0 else 'west'; x = sx * 8; top = (C2 if y > C1 else C1) - 1
    box(x, y, zc - 2, x, top, zc + 2, AIR); box(x, y, zc - 2, x, y + 2, zc + 2, 'polished_blackstone_bricks'); box(x, y, zc - 1, x, y + 1, zc + 1, AIR); box(x, y, zc - 1, x, y, zc + 1, 'realms_elite:home_fire')
    for z in range(zc - 2, zc + 3): put(x, y + 3, z, 'stripped_dark_oak_log[axis=z]')
    put(sx * 8, y + 4, zc, f'realms_elite:home_picture[facing={f},n={n}]')
krb(-1, -3, p, 0); krb(1, -2, p, 1); krb(-1, 4, u, 2); krb(1, 6, u, 3)
for sx in (-1, 1): put(sx * 6, p + 3, 8, f"realms_elite:home_picture[facing={'west' if sx > 0 else 'east'},n={5 + (sx > 0)}]")
for x in range(-10, 11):
    for z in range(-10, HZ + 1):
        for y in range(C2 + 1, C2 + 20):
            if get(x, y, z) in ('minecraft:smooth_quartz', 'minecraft:quartz_bricks') and any(get(x + q, y + w, z + e) in AIRS for q, w, e in ((1, 0, 0), (-1, 0, 0), (0, 0, -1), (0, 1, 0), (0, -1, 0))) and z < HZ: put(x, y, z, BRICK)

# ------------------------------------------------ čo sa hýbe: závesy, police, výťah, okno, brána
SIDE = {'north': -1, 'south': 1, 'east': -1, 'west': 1}   # na ktorej strane leží ľavý kraj okna pri pohľade z izby
def curtains():
    for y in range(P + 1, C2):
        for x in range(-17, 18):
            for z in range(-11, 12):
                if (abs(x) == 17) == (abs(z) == 11) or z == 11 and abs(x) < 3 and y < C1: continue
                ax = abs(x) == 17; f = ('west' if x > 0 else 'east') if ax else ('north' if z > 0 else 'south')
                out = lambda q: get(x + (1 if x > 0 else -1), y, z + q) if ax else get(x + q, y, z + (1 if z > 0 else -1))
                here, me = 'glass' in out(0), get(x, y, z)
                if me == 'realms_elite:home_curtain': part = 'side'
                elif here and me in AIRS: s_ = SIDE[f]; part = 'left' if 'glass' not in out(s_) else 'right' if 'glass' not in out(-s_) else 'mid'
                else: continue
                up = 'glass' not in (get(x + (1 if x > 0 else -1), y + 1, z) if ax else get(x, y + 1, z + (1 if z > 0 else -1))) if here else not any('glass' in (get(x + (1 if x > 0 else -1), y + 1, z + q) if ax else get(x + q, y + 1, z + (1 if z > 0 else -1))) for q in (-1, 1))
                NEW.append((x, y, z, f'realms_elite:home_curtain[facing={f},part={part},pull=0,top={str(up).lower()}]'))
NEW = []; curtains()
for q in NEW: put(*q)
for s_ in (-1, 1):                             # dve police po stranách výťahu, na každej osem predmetov
    for i in range(4):
        for j in range(2):
            put(s_ * 3 + (i if s_ > 0 else i - 3), a + 1 + j, -5, f'realms_elite:home_relics[facing=south,n={(0 if s_ < 0 else 8) + (1 - j) * 4 + i},taken=false]')
    box(s_ * 3, a, -5, s_ * 6, a, -5, 'dark_oak_planks'); box(s_ * 3, a + 3, -5, s_ * 6, a + 3, -5, slab('dark_oak'))
put(0, p, LZ, 'realms_elite:home_lift[facing=south]')
put(0, CY, HZ, 'realms_elite:home_window[facing=south]')
put(0, G + 1, Z1, 'realms_elite:home_gate[facing=south]'); put(5, G + 3, Z1 + 1, 'realms_elite:home_gate_bell[facing=south,part=0]')

# ------------------------------------------------ kopec: rovný vrch pod pozemkom, skala, vpredu cesta k bráne
HILL, REACH = 12, 21
BASE_Y = G - HILL
ROCK = ['stone', 'andesite', 'cobblestone', 'deepslate', 'stone']
road = []
P0 = [(0, 30), (0, 34), (9, 40), (13, 46), (4, 53), (0, 64)]
for (x0, z0), (x1, z1) in zip(P0, P0[1:]): road += [(x0 + (x1 - x0) * i / 16, z0 + (z1 - z0) * i / 16) for i in range(16)]
def rd(x, z): b = min(range(len(road)), key=lambda i: (road[i][0] - x) ** 2 + (road[i][1] - z) ** 2); return math.hypot(road[b][0] - x, road[b][1] - z), b / len(road)
def top(x, z):
    dx, dz = max(0, abs(x) - 22), max(0, z - 32 if z > 0 else -15 - z); d = math.hypot(dx, dz)
    if d <= 0: return G
    d += (noise(x, z, 7) - .5) * 5 * min(1, d / 4); k = max(0, d) / (30 if z > 32 and abs(x) < 26 else REACH)
    return round(G - HILL * min(1, k) ** .8 + (noise(x, z, 5, 2) - .5) * 2 * min(1, k * 3)) if k < 1 else BASE_Y
hill = {}
for x in range(-44, 45):
    for z in range(-36, 65):
        if abs(x) <= X1 and Z0 <= z <= Z1:
            for y in range(BASE_Y - 9, G + 1):
                if get(x, y, z) == 'minecraft:air': put(x, y, z, 'stone' if y < G else 'pale_moss_block')
            for y in range(G + 1, G + 9): put(x, y, z, AIR) if get(x, y, z) == 'minecraft:air' else None
            continue
        h, m = top(x, z), None
        if z > Z1 and abs(x) < 26:
            r, k = rd(x, z)
            if r < 5:
                t = round(G - HILL * min(1, k * 1.04))
                if r < 2.6: h, m = t, 'smooth_stone' if (x + z) % 3 else 'polished_andesite'
                else: h = round(h + (t - h) * (5 - r) / 2.4)
        if h <= BASE_Y and m is None: continue
        hill[x, z] = h
        flat = all(abs(h - top(x + i, z + j)) < 2 for i, j in ((1, 0), (0, 1)))
        for y in range(BASE_Y - 9, h + 1): put(x, y, z, m if y == h and m else 'pale_moss_block' if y == h and flat and noise(x, z, 7, 5) > .32 else ROCK[int(noise(x + y * .6, z + y * .7, 4, 3) * 4.99)])
        for y in range(h + 1, G + 9): put(x, y, z, AIR) if get(x, y, z) == 'minecraft:air' else None
import random; rr = random.Random(4)
for _ in range(90):                            # bledé stromy na svahu
    x, z = rr.randint(-41, 41), rr.randint(-33, 60)
    if (x, z) not in hill or abs(x) < 26 and -19 < z < 36 or z > 30 and rd(x, z)[0] < 5: continue
    h = hill[x, z]
    if not get(x, h, z).endswith('moss_block'): continue
    H_ = rr.randint(4, 6)
    for i in range(-2, 3):
        for j in range(-2, 3):
            for k in range(-2, 2):
                if abs(i) + abs(j) + abs(k) * 1.3 < 3.6 and get(x + i, h + H_ + k, z + j) in AIRS: put(x + i, h + H_ + k, z + j, 'pale_oak_leaves[persistent=true]')
    box(x, h + 1, z, x, h + H_, z, 'pale_oak_log')
# ------------------------------------------------ svetlo, aby v dome nič nevzniklo, a noc pri okne
for y in (P + 5, C1 + 5):
    for x in range(-14, 15, 4):
        for z in range(-9, 11, 4): light(x, y, z, 15)
for x in (-5, 0, 5):
    for z in (-4, 2, 8): light(x, C2 + 4, z, 14); light(x, C2 + 11, z, 13)
print('P', P, 'C1', C1, 'C2', C2, 'CY', CY, 'HZ', HZ)
save(sys.argv[1])
