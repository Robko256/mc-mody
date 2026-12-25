"""Dom zakladateľa vo svete ľudí: chladné, prísne súmerné parížske sídlo módneho magnáta (nálada domu Gabriela Agresta, vlastný návrh).
Biely kameň, modrosivá mansarda, čestný dvor medzi krídlami, vysoký múr. Nad stredom kupola s okrúhlym oknom mory: tajná komnata
s bránou na Dvor Siedmich, kam vedú skryté dvere pod zlatým portrétom v ateliéri. Priečelie je na +z, trávnik na y = G.
python3 tools/art/elite/astral/home.py elite/src/main/resources/data/realms_elite/astral/manor.bin  (stavia astral/ManorService)

ManorService a testy sa spoliehajú na: pozemok x ±25, z −14..30, dvere [0, P+1, 11], brána pred [0, C2+1, 0]."""
import sys
from kit import *

P = G + 1                                      # podlaha prízemia
C1, C2 = P + 7, P + 13                         # podlaha poschodia a kupoly
HX, HZ, WX, WZ = 22, 11, 13, 17                # polovica šírky a hĺbky domu, vnútorná hrana a čelo krídel
CY, WR = C2 + 8, 6.4                           # stred a polomer okrúhleho okna
AIR = 'cave_air'                               # vzduch, ktorý pri stavbe vyprázdni miesto (obyčajný sa vynecháva)
WALL, TRIM, BASE, BLACK = 'smooth_quartz', 'quartz_bricks', 'polished_andesite', 'black_concrete'
ROOF, ROOF2, PANE, WOODF = 'cyan_terracotta', 'deepslate_tiles', 'gray_stained_glass', 'dark_oak_planks'
GLASSY, STEEL = 'black_stained_glass_pane', 'iron_bars'
soft = lambda x, y, z, s: put(x, y, z, s) if get(x, y, z) in ('minecraft:air', 'minecraft:cave_air') else None
def light(x, y, z, n=14): soft(x, y, z, f'light[level={n}]')
def empty(x, y, z): return get(x, y, z) in ('minecraft:air', 'minecraft:cave_air')
def inside_plan(x, z): return abs(x) < HX and abs(z) < HZ or WX < abs(x) < HX and 0 < z < WZ


def shell():
    parts = [(-HX, -HZ, HX, HZ), (WX, 0, HX, WZ), (-HX, 0, -WX, WZ)]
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
        for z in (HZ + 3,): [put(sx * (WX - 1), y, z, TRIM) for y in range(P + 1, C2 + 1) if y != C1]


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
    parts = [(-HX, -HZ, HX, HZ), (WX, 0, HX, WZ), (-HX, 0, -WX, WZ)]
    for hollow in (0, 1):
        for x0, z0, x1, z1 in parts:
            for j in range(6 - hollow):
                q = (j + 1) // 2 + hollow; b = 0 if z0 == 0 else q
                box(x0 + q, C2 + 2 + j, z0 + b, x1 - q, C2 + 2 + j, z1 - q, AIR if hollow else ROOF if j % 3 else ROOF2)
    for x in range(-HX, HX + 1):               # kovaný hrebeň po obvode plochej časti
        for z in range(-HZ, WZ + 1):
            if get(x, C2 + 7, z) == 'minecraft:air' or get(x, C2 + 8, z) != 'minecraft:air': continue
            if any(get(x + a, C2 + 7, z + b) == 'minecraft:air' for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): put(x, C2 + 8, z, STEEL)
    def dormer(cx, z, s):
        for d in range(4):
            Z = z - s * d
            box(cx - 1, C2 + 2, Z, cx + 1, C2 + 5, Z, WALL); box(cx, C2 + 3, Z, cx, C2 + 4, Z, AIR if d else PANE)
            put(cx - 1, C2 + 6, Z, stair('deepslate_tile', 'east')); put(cx + 1, C2 + 6, Z, stair('deepslate_tile', 'west')); put(cx, C2 + 6, Z, ROOF); put(cx, C2 + 7, Z, slab('deepslate_tile'))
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


def lair():
    """Komnata za oknom: brána, svetelné rebrá, kruh na podlahe; vstup po rebríku zo skrytej miestnosti ateliéru."""
    a = C2 + 1
    for x in range(-10, 11):
        for z in range(-10, 11):
            r = math.hypot(x, z)
            if r <= 10.4 or abs(x) < 9 and 0 < z < HZ: put(x, C2, z, AME if 5.4 < r < 6.4 else TILE if (x + z) % 2 else 'polished_deepslate')
    for x, z, f in ((-7, 3, 'east'), (7, 3, 'west'), (-4, -6, 'south'), (4, -6, 'south')):
        for y in (a + 2, a + 5): soft(x, y, z, STRIP % f)
    for x in range(-2, 3):                     # brána
        for y in range(6): put(x, a + y, -1, PALE if abs(x) == 2 or y == 5 else GATE % 'x')
        put(x, a + 6, -1, slab('smooth_quartz'))
    for x in (-3, 3): put(x, a, -1, BRICK); put(x, a + 1, -1, LAN)
    for z in range(9): [put(x, a, z, ('magenta' if x == 0 else 'purple' if abs(x) == 1 else 'black') + '_carpet') for x in range(-2, 3)]
    for sx in (-1, 1):
        for z in (7,): put(sx * 5, a, z, BRICK); put(sx * 5, a + 1, z, LAN)
        put(sx * 6, a, 4, 'polished_blackstone'); put(sx * 6, a + 1, 4, 'potted_white_tulip')
    for z in (3,):
        for y in range(a + 14, a + 20): soft(0, y, z, 'iron_chain[axis=y]')
        put(0, a + 13, z, LAN)
    # Chodba od rebríka
    for x in range(-14, -6):
        for z in range(-8, -3):
            for y in range(a, a + 5):
                core = -7 <= z <= -5 and x > -14 and y < a + 3
                if math.hypot(x, z) < 8.1 and not core: continue
                put(x, y, z, AIR if core else BRICK)
    for z in (-7, -5): put(-9, a, z, BRICK); put(-9, a + 1, z, LAN)


def grid(x0, z0, x1, z1, y, a, b, step):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): put(x, y, z, b if (x - x0) % step == 0 or (z - z0) % step == 0 else a)


def chandelier(x, y, z, r=2):
    """Moderný krištáľový luster z tenkých svetiel."""
    k = y + 1
    while empty(x, k, z) and k < y + 8: put(x, k, z, 'iron_chain[axis=y]'); k += 1
    put(x, y, z, 'polished_blackstone')
    for i in range(1, r + 1):
        for a, b, f in ((1, 0, 'east'), (-1, 0, 'west'), (0, 1, 'south'), (0, -1, 'north')): put(x + a * i, y, z + b * i, f'end_rod[facing={f}]')
    for a in (-1, 1):
        for b in (-1, 1): put(x + a, y, z + b, 'end_rod[facing=down]')
    put(x, y - 1, z, 'end_rod[facing=down]')


def picture(x0, y0, z, rows, legend):
    """Obraz zo štvorčekov vo zvislej stene, prvý riadok hore, s tenkým zlatým rámom."""
    h, w = len(rows), len(rows[0])
    for j in range(-1, h + 1):
        for i in range(-1, w + 1):
            put(x0 + i, y0 + j, z, legend[rows[h - 1 - j][i]] if 0 <= i < w and 0 <= j < h else 'polished_blackstone' if (i in (-1, w)) == (j in (-1, h)) else 'gold_block')


def foyer():
    p, u = P + 1, C1 + 1
    box(-9, C1, -HZ + 1, 9, C1, HZ - 1, AIR)
    for sx in (-1, 1):                         # steny haly s pilastrami a prechodmi
        X = sx * 10
        for z in range(-HZ + 1, HZ): box(X, p, z, X, C2 - 1, z, TRIM if z % 4 == 2 else WALL)
        box(X, p, 4, X, p + 3, 6, AIR); box(X, u, 0, X, u + 2, 1, AIR)
        for z in (3, 7): box(X, p, z, X, p + 4, z, 'polished_blackstone')
        box(X, p + 4, 4, X, p + 4, 6, 'polished_blackstone'); box(X, u + 3, 0, X, u + 3, 1, 'polished_blackstone')
        box(sx * 7, C1, -HZ + 1, sx * 9, C1, HZ - 1, WALL)     # galéria so skleneným zábradlím
        for z in range(-HZ + 1, HZ):
            if not -7 <= z <= -3: put(sx * 7, u, z, GLASSY)
        for z in (-8, -2, 4, 9): put(sx * 7, C1, z, 'sea_lantern'); put(sx * 7, C1 - 1, z, slab('smooth_quartz', 'top'))
    for x in range(-9, 10):                    # čierno-biely mramor vo veľkých kosoštvorcoch
        for z in range(-HZ + 1, HZ): put(x, P, z, BLACK if abs(x) == 9 or abs(z) == HZ - 1 or (abs(x) + abs(z - 5)) % 6 == 0 else WALL)
    # Schodisko: široké rameno na podestu s portrétom, odtiaľ dve bočné na galériu
    for i in range(4):
        z = 1 - i
        for x in range(-3, 4): box(x, p, z, x, p + i, z, WALL); put(x, p + i, z, stair('polished_blackstone' if abs(x) < 2 else 'smooth_quartz', 'north'))
        for sx in (-1, 1): box(sx * 4, p, z, sx * 4, p + i, z, WALL); put(sx * 4, p + i + 1, z, GLASSY)
    box(-9, p, -10, 9, p + 2, -3, WALL); box(-3, p + 3, -7, 3, p + 3, -3, 'polished_blackstone'); box(-9, p + 3, -10, 9, p + 3, -8, WALL)
    box(-3, p + 4, -7, 3, C2 - 1, -3, AIR); box(-9, p + 4, -10, 9, C2 - 1, -9, WALL); box(-3, p + 4, -8, 3, C2 - 1, -8, WALL)
    for sx in (-1, 1):
        for i in range(3):
            x = sx * (4 + i)
            for z in range(-7, -2): box(x, p + 3, z, x, p + 4 + i, z, WALL) if z in (-7, -3) or i else put(x, p + 3, z, WALL); put(x, p + 4 + i, z, stair('smooth_quartz', 'east' if sx > 0 else 'west')); box(x, p + 5 + i, z, x, C2 - 1, z, AIR)
            put(x, p + 5 + i, -3, GLASSY); box(x, p + 4, -8, x, C2 - 1, -8, WALL)
        put(sx * 3, p + 4, -3, GLASSY); box(sx * 7, C1, -7, sx * 9, C1, -3, WALL); box(sx * 7, u, -8, sx * 9, C2 - 1, -8, WALL)
        put(sx * 5, p, 2, 'polished_blackstone'); put(sx * 5, p + 1, 2, 'potted_white_tulip'); put(sx * 8, p, -1, 'polished_blackstone'); put(sx * 8, p + 1, -1, LAN)
    box(-1, p + 4, -3, 1, p + 4, -3, AIR)
    for z in range(2, HZ): [put(x, p, z, ('gray' if abs(x) == 1 else 'black') + '_carpet') for x in (-1, 0, 1)]
    box(-9, C2 - 1, -HZ + 1, 9, C2 - 1, HZ - 1, WALL)
    picture(-2, p + 5, -8, ['ggwgg', 'gwwwg', 'gsksg', 'dbpbd', 'bbpbb'], {'g': 'gray_concrete', 'w': 'white_wool', 's': 'white_terracotta', 'k': 'light_gray_concrete', 'd': 'gray_concrete', 'b': BLACK, 'p': 'purple_concrete'})
    chandelier(0, C2 - 4, 4, 3)


def atelier():
    p = P + 1
    grid(-21, -4, -11, 10, P, WALL, BLACK, 5); grid(-21, 11, -14, 16, P, WALL, BLACK, 5)
    # Priečka s portrétom: spodné dva štvorčeky v strede sú skryté dvere
    box(-21, p, -5, -11, C1 - 1, -5, WOODF)
    for x in (-21, -18, -14, -11): box(x, p, -5, x, C1 - 1, -5, 'stripped_dark_oak_log')
    put(-16, p, -5, 'dark_oak_door[facing=south,half=lower,hinge=left]'); put(-16, p + 1, -5, 'dark_oak_door[facing=south,half=upper,hinge=left]')
    L = {'o': 'gold_block', 'y': 'raw_gold_block', 'c': 'honeycomb_block', 'f': 'smooth_sandstone', 'h': 'yellow_concrete', 'v': 'purple_terracotta'}
    for j, row in enumerate(('ohhho', 'yhfhc', 'cvvvo')):
        for i, k in enumerate(row): put(-18 + i, p + 4 - j, -5, L[k])
    for x in (-19, -13): box(x, p + 2, -5, x, p + 4, -5, 'polished_blackstone')
    box(-21, P, -10, -11, P, -6, TILE); box(-21, p, -10, -11, C1 - 1, -10, BRICK); box(-21, p, -9, -21, C1 - 1, -6, BRICK); box(-11, p, -10, -11, C1 - 1, -6, BRICK)
    for x in (-19, -18, -17): put(x, p, -9, 'chest[facing=south]' if x == -18 else 'barrel[facing=up]')
    for x in (-15, -14): box(x, p, -9, x, p + 2, -9, 'bookshelf')
    put(-20, p, -9, BRICK); put(-20, p + 1, -9, LAN); put(-19, p + 1, -9, 'potted_allium')
    # Sklený pracovný stôl, figuríny a police s látkami
    for x in (-18, -14): put(x, p, 3, 'polished_blackstone_wall')
    for x in range(-18, -13): put(x, p + 1, 3, 'light_gray_stained_glass'); put(x, p + 1, 4, slab('smooth_quartz', 'top'))
    put(-17, p + 2, 3, 'white_candle[candles=2,lit=true]'); put(-14, p + 2, 4, 'potted_white_tulip')
    for x, z, a in ((-19, 9, 'white'), (-16, 9, 'purple'), (-13, 9, 'black'), (-16, 14, 'magenta')): put(x, p, z, 'polished_blackstone'); put(x, p + 1, z, a + '_wool'); put(x, p + 2, z, 'dark_oak_fence')
    col = ('white', 'light_gray', 'gray', 'black', 'purple', 'magenta', 'pink', 'red')
    for i, z in enumerate(range(-4, 3)):
        for y in (p, p + 1, p + 2): soft(-11, y, z, col[(i + 3 * (y - p)) % 8] + '_wool')
        soft(-11, p + 3, z, slab('dark_oak'))
    put(-20, p, 15, 'loom[facing=east]'); put(-20, p, 14, 'cartography_table'); put(-15, p, 15, 'potted_flowering_azalea_bush')
    for x in range(-18, -13): [put(x, p, z, 'light_gray_carpet') for z in (0, 1)]
    chandelier(-16, C1 - 2, 3); chandelier(-17, C1 - 2, 13, 1)


def dining():
    p = P + 1
    grid(11, -10, 21, 10, P, 'polished_deepslate', 'polished_blackstone', 4); grid(14, 11, 21, 16, P, WALL, 'light_gray_concrete', 3)
    for z in range(-6, 7):                     # dlhý stôl, stoličky na oboch koncoch a dve po bokoch
        for x in (15, 16, 17): put(x, p, z, 'smooth_quartz' if abs(z) in (6, 0) and x == 16 else slab('smooth_quartz', 'top'))
        if z % 4 == 0: put(16, p + 1, z, 'white_candle[candles=4,lit=true]' if z else 'potted_white_tulip')
    for z, f in ((-8, 'north'), (8, 'south')): put(16, p, z, stair('polished_blackstone', f))
    for z in (-3, 3): put(13, p, z, stair('polished_blackstone', 'west')); put(19, p, z, stair('polished_blackstone', 'east'))
    for x in range(13, 20):
        for z in range(-8, 9): soft(x, p, z, 'gray_carpet' if x not in (13, 19) else 'black_carpet')
    chandelier(16, C1 - 2, -3); chandelier(16, C1 - 2, 4)
    for x in range(14, 22): put(x, p, 16, ('smooth_quartz', 'smoker[facing=north,lit=true]', 'smooth_quartz', 'barrel[facing=up]')[x % 4])
    for z in range(12, 16): put(21, p, z, ('water_cauldron[level=3]', 'smooth_quartz', 'crafting_table', 'smooth_quartz')[z - 12])
    for x in (12, 20): put(x, p, -10, 'polished_blackstone'); put(x, p + 1, -10, LAN)


def study():
    """Ľavé poschodie: knižnica a súkromná pracovňa. Šachta rebríka je zakrytá policami."""
    u = C1 + 1
    grid(-21, -10, -11, 10, C1, WOODF, 'stripped_dark_oak_log[axis=x]', 5); box(-21, C1, 11, -14, C1, 16, WOODF)
    for z in range(-10, 1): box(-11, u, z, -11, C2 - 1, z, 'stripped_dark_oak_log' if z % 4 == 0 else 'bookshelf') if z < -1 else None
    box(-13, u, -8, -11, C2 - 1, -5, 'bookshelf')
    for x in range(-18, -13): put(x, u, 3, slab('polished_blackstone', 'top') if -18 < x < -14 else 'polished_blackstone')
    put(-16, u, 1, stair('polished_blackstone', 'north')); put(-17, u + 1, 3, 'white_candle[candles=3,lit=true]'); put(-14, u + 1, 3, 'potted_white_tulip')
    for x in range(-19, -12):
        for z in range(-1, 7): soft(x, u, z, 'black_carpet' if x in (-19, -13) or z in (-1, 6) else 'gray_carpet')
    for z in (12, 14): put(-18, u, z, stair('quartz', 'west')); put(-15, u, z, stair('quartz', 'east'))
    put(-17, u, 13, slab('polished_blackstone', 'top')); put(-16, u, 13, slab('polished_blackstone', 'top')); put(-20, u, 16, 'potted_flowering_azalea_bush'); put(-20, u, -9, 'potted_flowering_azalea_bush')
    chandelier(-16, C2 - 2, 3); chandelier(-17, C2 - 2, 13, 1)


def bedroom():
    """Pravé poschodie: spálňa so sklenou stenou, krídlo a priestor na sedenie."""
    u = C1 + 1
    grid(11, -10, 21, 10, C1, 'light_gray_concrete', WALL, 5); box(14, C1, 11, 21, C1, 16, 'light_gray_concrete')
    for dz in (0, 1): put(20, u, -1 + dz, 'black_bed[facing=east,part=foot]'); put(21, u, -1 + dz, 'black_bed[facing=east,part=head]')
    for z in (-2, 1): put(21, u, z, 'polished_blackstone'); put(21, u + 1, z, LAN)
    for x in range(15, 21):
        for z in range(-4, 4): soft(x, u, z, 'white_carpet' if x > 15 and -4 < z < 3 else 'light_gray_carpet')
    # Klavír pred sklenou stenou
    box(16, u, 13, 18, u, 14, BLACK); [put(x, u, 12, slab('smooth_quartz', 'top')) for x in (16, 17, 18)]; put(17, u, 10, stair('polished_blackstone', 'north')); put(18, u + 1, 14, 'white_candle[candles=3,lit=true]')
    for z in range(-10, -5): box(11, u, z, 11, C2 - 1, z, 'bookshelf' if z % 2 else 'stripped_dark_oak_log')
    for z in (5, 6, 7): put(12, u, z, stair('quartz', 'west'))
    put(14, u, 6, slab('polished_blackstone', 'top')); put(14, u + 1, 6, 'potted_white_tulip'); put(21, u, 16, 'potted_flowering_azalea_bush'); put(14, u, 16, 'potted_flowering_azalea_bush')
    box(12, u, -10, 12, C2 - 1, -10, WOODF); chandelier(16, C2 - 2, -1); chandelier(17, C2 - 2, 8, 1)


def ladder():
    for y in range(P + 1, C2 + 1): box(-13, y, -7, -11, y, -5, BRICK) if y >= C1 else None; put(-12, y, -7, BRICK); put(-12, y, -6, 'ladder[facing=south]')
    for y in range(C1 + 1, C2): put(-12, y, -5, 'bookshelf')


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
    Z0, Z1, X1 = -14, 30, 25
    for x in range(-X1, X1 + 1):
        for z in range(Z0, Z1 + 1):
            if get(x, G, z) != 'minecraft:air': continue
            box(x, G - 9, z, x, G - 3, z, 'stone'); box(x, G - 2, z, x, G - 1, z, 'dirt'); put(x, G, z, 'grass_block')
    for x in range(-12, 13):                   # čestný dvor
        for z in range(HZ + 1, Z1):
            if get(x, G, z) == 'minecraft:grass_block' and (z < WZ + 2 or abs(x) < 4 or math.hypot(x, z - 22) < 7.5):
                put(x, G, z, 'polished_andesite' if abs(x) in (3, 12) or z % 5 == 0 else 'smooth_stone')
    for x in range(-5, 6):                     # nízky kruhový bazén so stupňovitou fontánou
        for z in range(17, 28):
            d = math.hypot(x, z - 22)
            if d < 4.6: put(x, G, z, 'polished_deepslate'); put(x, G + 1, z, WALL if d > 3.6 else 'water')
    box(-1, G + 1, 21, 1, G + 1, 23, TRIM); box(0, G + 2, 22, 0, G + 3, 22, 'quartz_pillar'); put(0, G + 4, 22, 'chiseled_quartz_block'); put(0, G + 5, 22, 'polished_blackstone_wall'); put(0, G + 6, 22, LAN)
    for a, b, f in ((1, 0, 'west'), (-1, 0, 'east'), (0, 1, 'north'), (0, -1, 'south')): put(a, G + 4, 22 + b, stair('smooth_quartz', f, 'top')); put(a, G + 2, 22 + b, stair('smooth_quartz', f))
    for sx in (-1, 1):
        for x0, x1, z0, z1 in ((9, 23, 20, 28),):   # strihaný živý plot okolo bielych ruží
            for x in range(x0, x1 + 1):
                for z in range(z0, z1 + 1):
                    e = min(x - x0, x1 - x, z - z0, z1 - z); X = sx * x
                    if math.hypot(x, z - 22) < 8.6: continue
                    if e == 0: put(X, G + 1, z, 'azalea_leaves[persistent=true]')
                    elif e == 1: put(X, G, z, 'smooth_stone')
                    elif e == 2: put(X, G + 1, z, 'white_tulip')
                    elif e == 3: put(X, G + 1, z, 'azalea_leaves[persistent=true]')
        for x, z in ((12, 24), (20, 24)):      # ihlany z tisu
            for j in range(6): [put(sx * x + a, G + 1 + j, z + b, 'dark_oak_leaves[persistent=true]') for a in (-1, 0, 1) for b in (-1, 0, 1) if abs(a) + abs(b) <= (1 if j < 4 else 0)]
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


shell(); roofs(); dome(); windows()
box(-HX + 1, C2, -HZ + 1, HX - 1, C2, HZ - 1, WALL); garden(); foyer(); atelier(); dining(); study(); bedroom(); lair(); ladder(); door()
for y in (P + 5, C1 + 5):                      # svetlo, aby v dome nič nevzniklo
    for x in range(-20, 21, 5):
        for z in range(-9, 17, 4): light(x, y, z) if inside_plan(x, z) else None
for x in (-20, -16, -12): light(x, P + 5, -8)
for x in (-6, 0, 6):
    for z in (-5, 3, 8): light(x, C2 + 5, z, 14); light(x, C2 + 11, z, 14)
for x in range(-20, 21, 5):
    for z in (-7, 0, 7, 13): light(x, C2 + 4, z, 8) if inside_plan(x, z) else None
save(sys.argv[1])
