"""Zariadenie paláca zakladateľa: knižnica, spálňa, zbierka, kúpele, skleník s hniezdami chovu, trezor a svetlo. Len hotové bloky hry a bloky,
ktoré Astrál už mal; žiadne nové. Miestnosti sa kreslia v súradniciach pravého krídla (x 25..61), ľavé je zrkadlo."""
from kit import *

BRASS, BRASSB, GRATE = 'waxed_exposed_copper', 'waxed_exposed_cut_copper', 'waxed_exposed_copper_grate'
LAMP, CHAIN = 'waxed_exposed_copper_lantern[hanging=%s]', 'waxed_exposed_copper_chain[axis=y]'
LOG, STR = 'dark_oak_log[axis=%s]', 'stripped_dark_oak_log[axis=%s]'
FACE = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
BACK = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}


def trap(f, half='bottom', opened='true', wood='dark_oak'): return f'{wood}_trapdoor[facing={f},half={half},open={opened}]'
def candle(n, c='white'): return f'{c}_candle[candles={n},lit=true]' if c else f'candle[candles={n},lit=true]'
def light(n): return f'light[level={n}]'


class Side:
    """Kreslenie v pravom (1) alebo zrkadlovom ľavom (−1) krídle."""
    def __init__(self, sx): self.sx = sx
    def f(self, s): return s if self.sx > 0 or not isinstance(s, str) else s.replace('=east', '=@').replace('=west', '=east').replace('=@', '=west')
    def b(self, x0, y0, z0, x1, y1, z1, s): box(self.sx * x0, y0, z0, self.sx * x1, y1, z1, self.f(s))
    def p(self, x, y, z, s): put(self.sx * x, y, z, self.f(s))
    def g(self, x, y, z): return get(self.sx * x, y, z)
    def air(self, x, y, z): return self.g(x, y, z) == 'minecraft:air'
    def soft(self, x, y, z, s):
        if self.air(x, y, z): self.p(x, y, z, s)

    # ---- prvky
    def glow(self, x0, z0, x1, z1, ys, level=11, step=5):
        """Neviditeľné svetlo v pravidelnej sieti: miestnosť je rovnomerne presvetlená a lampy len dávajú smer."""
        for x in range(x0, x1 + 1, step):
            for z in range(z0, z1 + 1, step):
                for y in ys: self.soft(x, y, z, light(level))

    def floor(self, x0, z0, x1, z1, base='dark_oak_planks', inlay='spruce_planks', edge='polished_deepslate', line=PALE):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                e = min(x - x0, x1 - x, z - z0, z1 - z)
                s = edge if e == 0 else line if e == 1 else (base if ((x + z) // 2 + (x - z) // 2) % 2 else inlay)
                self.p(x, F, z, s)

    def carpet(self, x0, z0, x1, z1, rings=('black', 'purple', 'magenta', 'purple')):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                e = min(x - x0, x1 - x, z - z0, z1 - z)
                c = rings[min(e, len(rings) - 1)]
                if e >= len(rings) - 1:
                    q = (abs((x - x0) % 8 - 4) + abs((z - z0) % 8 - 4)); c = 'magenta' if q == 4 else 'black' if q == 0 else c
                self.p(x, F + 1, z, c + '_carpet')

    def coffer(self, x0, z0, x1, z1, y, mx=4, mz=4, lamps=True):
        """Kazetový strop: rošt trámov, v každom poli zapustený panel so schodíkmi a uprostred skryté svetlo."""
        self.b(x0, y + 1, z0, x1, y + 1, z1, 'dark_oak_planks'); self.b(x0, y, z0, x1, y, z1, None)
        nx, nz = max(1, round((x1 - x0) / mx)), max(1, round((z1 - z0) / mz))
        gx = [round(x0 + (x1 - x0) * i / nx) for i in range(nx + 1)]; gz = [round(z0 + (z1 - z0) * i / nz) for i in range(nz + 1)]
        for x in gx: self.b(x, y, z0, x, y, z1, STR % 'z')
        for z in gz: self.b(x0, y, z, x1, y, z, STR % 'x')
        for x in gx:
            for z in gz: self.p(x, y, z, BRASS)
        for i, (a, b) in enumerate(zip(gx, gx[1:])):
            for j, (c, d) in enumerate(zip(gz, gz[1:])):
                for x in range(a + 1, b): self.p(x, y, c + 1, stair('dark_oak', 'north', 'top')); self.p(x, y, d - 1, stair('dark_oak', 'south', 'top'))
                for z in range(c + 1, d): self.p(a + 1, y, z, stair('dark_oak', 'west', 'top')); self.p(b - 1, y, z, stair('dark_oak', 'east', 'top'))
                if lamps and (i + j) % 2 == 0: self.p((a + b) // 2, y + 1, (c + d) // 2, 'ochre_froglight[axis=y]')

    def cornice(self, x0, z0, x1, z1, y, m='smooth_quartz'):
        for x in range(x0, x1 + 1): self.soft(x, y, z0, stair(m, 'north', 'top')); self.soft(x, y, z1, stair(m, 'south', 'top'))
        for z in range(z0, z1 + 1): self.soft(x0, y, z, stair(m, 'west', 'top')); self.soft(x1, y, z, stair(m, 'east', 'top'))

    def wainscot(self, x0, z0, x1, z1, h=2):
        """Drevené obloženie pri zemi (poklopy ako panely) s mosadznou lištou; okná a dvere vynechá."""
        def wall(x, z, f):
            dx, dz = FACE[BACK[f]]
            for y in range(F + 1, F + 1 + h):
                n = self.g(x + dx, y, z + dz)
                if self.air(x, y, z) and n != 'minecraft:air' and 'window' not in n: self.p(x, y, z, trap(f, 'bottom' if y == F + 1 else 'top'))
        for x in range(x0 + 1, x1): wall(x, z0, 'south'); wall(x, z1, 'north')
        for z in range(z0 + 1, z1): wall(x0, z, 'east'); wall(x1, z, 'west')

    def pilaster(self, x, z, y1, f):
        """Pilaster pri stene s pätkou, mosadzným prstencom, hlavicou a svietnikom."""
        dx, dz = FACE[f]
        self.b(x, F + 1, z, x, y1, z, PIL); self.p(x, F + 1, z, PCH); self.p(x, y1, z, PCH); self.p(x, F + 8, z, BRASSB)
        self.p(x + dx, F + 1, z + dz, stair('smooth_quartz', BACK[f])); self.p(x + dx, y1, z + dz, stair('smooth_quartz', BACK[f], 'top'))
        self.p(x + dx, F + 4, z + dz, trap(f, 'top', 'false')); self.p(x + dx, F + 5, z + dz, LAMP % 'false')

    def column(self, x, z, y1):
        self.b(x, F + 1, z, x, y1, z, PIL); self.p(x, F + 2, z, PCH); self.p(x, y1 - 1, z, PCH); self.p(x, F + 1, z, PALE); self.p(x, y1, z, PALE)
        for f, (dx, dz) in FACE.items():
            self.p(x + dx, F + 1, z + dz, stair('smooth_quartz', BACK[f])); self.p(x + dx, y1, z + dz, stair('smooth_quartz', BACK[f], 'top'))

    def chandelier(self, x, z, top, y, r=2):
        """Mosadzný luster: reťaz, stred s ametystom, veniec lampášov a sviečok."""
        self.b(x, y + 2, z, x, top, z, CHAIN); self.p(x, y + 1, z, BRASS); self.p(x, y, z, AME); self.p(x, y - 1, z, 'amethyst_cluster[facing=down]')
        for a in range(-r, r + 1):
            for b in range(-r, r + 1):
                d = abs(a) + abs(b)
                if d == 0 or d > r + (r > 2): continue
                if d == r + (r > 2): self.p(x + a, y + 1, z + b, BRASSB); self.p(x + a, y + 2, z + b, candle(3)); self.p(x + a, y, z + b, LAMP % 'true')
                elif a == 0 or b == 0: self.p(x + a, y + 1, z + b, GRATE)

    def shelves(self, x0, x1, z, y0, y1, f):
        """Regál na stene kolmej na z: knihy striedané s vyrezávanými policami, stĺpiky z dreva, hore rímsa."""
        n = 0
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                k = (x * 7 + y * 13) % 11
                if (x - x0) % 4 == 0: s = STR % 'y'
                elif k == 0: s = LAN if y > y0 + 1 else 'bookshelf'
                elif k in (3, 7): s = f'chiseled_bookshelf[facing={f},slot_0_occupied=true,slot_1_occupied={"true" if k == 3 else "false"},slot_2_occupied=true,slot_3_occupied=true,slot_4_occupied={"false" if k == 3 else "true"},slot_5_occupied=true]'
                else: s = 'bookshelf'
                self.p(x, y, z, s)
            dx, dz = FACE[f]; self.p(x, y1 + 1, z, 'dark_oak_planks'); self.soft(x, y1 + 1, z + dz, stair('dark_oak', BACK[f], 'top'))


def shell(s, x0, x1, z0=-57, z1=-30, y1=F + 17):
    """Vyprázdni miestnosť; vežičky v rohoch krídla nechá tak."""
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            if x >= 59 and (z <= -54 or z >= -36) or x <= 29 and z >= -30: continue
            s.b(x, F + 1, z, x, y1, z, None)


def divide(s, x, y1):
    """Priečka medzi izbami s vysokým oblúkom a dvojkrídlovým priechodom uprostred."""
    s.b(x, F + 1, -57, x, y1, -30, BRICK); s.b(x, F + 1, -45, x, F + 7, -41, None)
    for d in (-1, 1):
        s.b(x + d, F + 1, -47, x + d, F + 8, -46, PIL); s.b(x + d, F + 1, -40, x + d, F + 8, -39, PIL)
        for z in (-47, -46, -40, -39): s.p(x + d, F + 1, z, PCH); s.p(x + d, F + 8, z, PCH)
        s.b(x + d, F + 9, -48, x + d, F + 9, -38, PALE); s.b(x + d, F + 10, -47, x + d, F + 10, -39, slab('smooth_quartz'))
        s.p(x + d, F + 10, -43, AME); s.p(x + d, F + 11, -43, 'amethyst_cluster[facing=up]')
    s.p(x, F + 7, -45, stair('smooth_quartz', 'north', 'top')); s.p(x, F + 7, -41, stair('smooth_quartz', 'south', 'top')); s.b(x, F, -45, x, F, -41, PALE)


def silk(s, x, face, y1, post, field='purple_wool', y0=F + 4):
    """Holá tehlová stena medzi izbami dostane polia z tmavej látky, stĺpiky, lištu a svietniky. face = strana, z ktorej sa na ňu pozerá."""
    wall = ('minecraft:' + BRICK, 'minecraft:' + DARK, 'minecraft:cracked_polished_blackstone_bricks', 'minecraft:' + PALE, 'minecraft:' + TILE)
    for z in range(-56, -30):
        if 47 > -z > 39: continue
        for y in range(F + 1, y1 + 1):
            if s.g(x, y, z) not in wall: continue
            k = (z + 56) % 5
            s.p(x, y, z, post if k == 0 else BRASSB if y == y0 - 1 or y == y1 else 'dark_oak_planks' if y < y0 - 1 else 'black_wool' if k in (1, 4) or y in (y0, y1 - 1) else field)
        if (z + 56) % 5 == 0:
            for f in face:
                dx = FACE[f][0]; s.soft(x + dx, F + 5, z, trap(f, 'top', 'false')); s.soft(x + dx, F + 6, z, LAMP % 'false')
    for z in range(-47, -38):
        for y in range(F + 11, y1 + 1):
            if s.g(x, y, z) in wall: s.p(x, y, z, field)


def library(s):
    """Knižnica na dve podlažia: police po steny, ochodza so zábradlím, točité schody, písací stôl a glóbus."""
    x0, x1, top = 25, 41, F + 15
    shell(s, x0, x1); divide(s, 42, F + 17); s.floor(x0, -57, x1, -30); s.coffer(x0, -57, x1, -30, top + 1)
    # Zadná stena: regály dole aj hore, bočná priečka tiež
    for y0, y1 in ((F + 1, F + 6), (F + 10, F + 14)): s.shelves(x0, x1, -57, y0, y1, 'south')
    for z in range(-56, -47):
        for y in list(range(F + 1, F + 7)) + list(range(F + 10, F + 15)): s.p(41, y, z, STR % 'y' if (z + 56) % 4 == 0 else LAN if (z * 5 + y) % 13 == 0 else 'bookshelf')
    # Ochodza
    s.b(x0, F + 8, -57, x1, F + 8, -51, 'dark_oak_planks'); s.b(36, F + 8, -57, x1, F + 8, -48, 'dark_oak_planks')
    for x in range(x0, 36): s.p(x, F + 8, -50, stair('dark_oak', 'north', 'top')); s.p(x, F + 9, -51, 'dark_oak_fence')
    for z in range(-50, -47): s.p(36, F + 9, z, 'dark_oak_fence'); s.p(35, F + 8, z, stair('dark_oak', 'east', 'top'))
    s.b(36, F + 9, -48, 41, F + 9, -48, 'dark_oak_fence'); s.p(36, F + 9, -51, None)
    for x in (25, 30, 35, 41):
        s.b(x, F + 1, -51, x, F + 7, -51, PIL); s.p(x, F + 1, -51, PCH); s.p(x, F + 7, -51, PCH); s.p(x, F + 9, -51, STR % 'y'); s.p(x, F + 10, -51, LAN)
    for x in range(27, 41, 4): s.p(x, F + 7, -53, LAMP % 'true')
    # Schody na ochodzu popri priečke
    for i in range(8): s.b(38, F + 1 + i, -40 - i, 40, F + 1 + i, -40 - i, stair('dark_oak', 'north')); s.b(38, F + 1, -40 - i, 40, F + i, -40 - i, 'dark_oak_planks') if i else None; s.p(37, F + 1 + i, -40 - i, STR % 'y'); s.p(37, F + 2 + i, -40 - i, 'dark_oak_fence')
    s.b(38, F + 9, -48, 40, F + 9, -48, None); s.b(38, F + 1, -47, 40, F + 7, -47, 'dark_oak_planks')
    # Stôl s glóbusom, kreslami a sviečkami
    s.carpet(27, -47, 35, -36)
    s.b(29, F + 1, -43, 33, F + 1, -41, STR % 'x'); s.b(29, F + 1, -42, 33, F + 1, -42, 'dark_oak_planks')
    for x in range(29, 34): s.p(x, F + 1, -43, stair('dark_oak', 'south', 'top')); s.p(x, F + 1, -41, stair('dark_oak', 'north', 'top'))
    for x, q in ((29, candle(4)), (30, 'lectern[facing=north,has_book=true]'), (33, candle(2, 'purple'))): s.p(x, F + 2, -42, q)
    s.p(32, F + 2, -42, 'decorated_pot[facing=south]')
    s.p(31, F + 1, -39, stair('dark_oak', 'south')); s.p(30, F + 1, -39, trap('west')); s.p(32, F + 1, -39, trap('east')); s.p(29, F + 1, -45, stair('dark_oak', 'north')); s.p(33, F + 1, -45, stair('dark_oak', 'north'))
    # Astrolábium v rohu pri okne: mosadzný podstavec, kruh a ametyst
    s.b(27, F + 1, -34, 27, F + 1, -34, PALE); s.p(27, F + 2, -34, 'waxed_exposed_lightning_rod[facing=up]'); s.p(27, F + 3, -34, AME)
    for d in (-1, 1): s.p(27 + d, F + 3, -34, 'waxed_exposed_copper_bars'); s.p(27, F + 3, -34 + d, 'waxed_exposed_copper_bars')
    for x in (29, 37): s.p(x, F + 1, -31, 'potted_azalea_bush')
    s.b(31, F + 1, -31, 35, F + 1, -31, stair('dark_oak', 'south')); s.p(31, F + 1, -31, 'dark_oak_planks'); s.p(35, F + 1, -31, 'dark_oak_planks'); s.p(31, F + 2, -31, candle(3)); s.p(35, F + 2, -31, candle(1))
    s.chandelier(31, -42, top, F + 9, 3); s.cornice(x0, -57, x1, -30, top); s.wainscot(x0, -57, x1, -30)
    s.glow(27, -55, 40, -31, (F + 4, F + 12), 14, 5)


def bedroom(s):
    """Spálňa zakladateľa: posteľ s nebesami na stupni, kozub, pracovný kút, šatník a sedenie pri okne."""
    x0, x1, top = 43, 61, F + 13
    shell(s, x0, x1); s.floor(x0, -57, x1, -30, 'dark_oak_planks', 'spruce_planks'); s.b(x0, top + 2, -57, x1, F + 17, -30, 'dark_oak_planks'); s.coffer(x0, -57, x1, -30, top + 1)
    s.carpet(45, -51, 57, -36, ('black', 'magenta', 'black', 'purple'))
    # Posteľ pri zadnej stene na dvojstupni
    cx = 51
    s.b(cx - 5, F + 1, -57, cx + 5, F + 1, -51, None); s.b(cx - 4, F + 1, -57, cx + 4, F + 1, -52, 'polished_deepslate'); s.b(cx - 5, F + 1, -51, cx + 5, F + 1, -51, stair('smooth_quartz', 'north'))
    for z in range(-57, -51): s.p(cx - 5, F + 1, z, stair('smooth_quartz', 'east')); s.p(cx + 5, F + 1, z, stair('smooth_quartz', 'west'))
    for x in range(cx - 1, cx + 2): s.p(x, F + 2, -56, 'purple_bed[facing=north,part=head]'); s.p(x, F + 2, -55, 'purple_bed[facing=north,part=foot]')
    for x in (cx - 2, cx + 2): s.p(x, F + 2, -56, 'dark_oak_planks'); s.p(x, F + 3, -56, candle(3)); s.p(x, F + 2, -55, trap('east' if x > cx else 'west')); 
    s.b(cx - 1, F + 2, -54, cx + 1, F + 2, -54, trap('south'))
    for x in (cx - 3, cx + 3):
        for z in (-57, -53): s.b(x, F + 2, z, x, F + 8, z, STR % 'y'); s.p(x, F + 9, z, AME); s.p(x, F + 10, z, 'amethyst_cluster[facing=up]')
        for z in (-56, -54): s.b(x, F + 6, z, x, F + 8, z, 'purple_wool'); s.b(x, F + 4, z, x, F + 5, z, 'purple_stained_glass_pane')
        s.b(x, F + 8, -57, x, F + 8, -53, STR % 'z')
    s.b(cx - 3, F + 8, -53, cx + 3, F + 8, -53, STR % 'x'); s.b(cx - 2, F + 9, -57, cx + 2, F + 9, -54, 'purple_wool'); s.b(cx - 1, F + 10, -57, cx + 1, F + 10, -55, 'magenta_wool')
    for x in range(cx - 2, cx + 3): s.p(x, F + 7, -53, stair('smooth_quartz', 'south', 'top') if abs(x - cx) == 2 else None); s.p(x, F + 9, -53, slab('smooth_quartz'))
    s.b(cx - 2, F + 2, -57, cx + 2, F + 7, -57, 'purple_wool'); s.b(cx - 1, F + 4, -57, cx + 1, F + 6, -57, 'magenta_wool'); s.p(cx, F + 5, -57, AME)
    for x in (cx - 1, cx, cx + 1): s.p(x, F + 9, -56, 'ochre_froglight[axis=y]') if x == cx else None
    # Kozub na čelnej stene
    s.b(61, F + 1, -48, 61, F + 12, -38, BRICK); s.b(60, F + 1, -47, 60, F + 5, -39, PALE); s.b(60, F + 1, -45, 60, F + 3, -41, None); s.p(60, F + 3, -45, stair('smooth_quartz', 'north', 'top')); s.p(60, F + 3, -41, stair('smooth_quartz', 'south', 'top'))
    s.b(61, F + 1, -45, 61, F + 3, -41, 'polished_blackstone_bricks'); s.b(60, F, -45, 60, F, -41, 'netherrack')
    for z in (-44, -42): s.p(60, F + 1, z, 'soul_campfire[lit=true,signal_fire=false]')
    s.p(60, F + 1, -43, 'soul_campfire[lit=true]'); s.b(59, F + 1, -45, 59, F + 1, -41, 'waxed_exposed_copper_bars')
    s.b(59, F, -47, 59, F, -39, 'polished_blackstone'); s.b(59, F + 1, -47, 59, F + 5, -47, PIL); s.b(59, F + 1, -39, 59, F + 5, -39, PIL); s.b(59, F + 6, -48, 60, F + 6, -38, slab('smooth_quartz'))
    for z, q in ((-47, candle(4)), (-45, 'decorated_pot[facing=west]'), (-43, 'amethyst_cluster[facing=up]'), (-41, 'decorated_pot[facing=west]'), (-39, candle(4))): s.p(59, F + 7, z, q) if q[0] != 'a' else s.p(59, F + 6, z, PALE) or s.p(59, F + 7, z, q)
    for z in (-45, -41): s.p(59, F + 6, z, PALE)
    for dz in range(-2, 3): s.b(60, F + 8, -43 + dz, 60, F + 11, -43 + dz, BRASSB if abs(dz) == 2 else GLASS); 
    s.b(60, F + 11, -45, 60, F + 11, -41, BRASSB); s.b(60, F + 7, -45, 60, F + 7, -41, BRASSB); s.b(61, F + 8, -44, 61, F + 10, -42, 'pearlescent_froglight[axis=y]')
    # Sedenie pri kozube
    for z, f in ((-46, 'north'), (-40, 'south')): s.b(54, F + 1, z, 56, F + 1, z, stair('dark_oak', f)); s.p(53, F + 1, z, trap('west')); s.p(57, F + 1, z, trap('east'))
    s.p(55, F + 1, -43, 'waxed_exposed_copper_grate'); s.p(56, F + 1, -43, 'waxed_exposed_copper_grate'); s.p(55, F + 2, -43, candle(3, 'purple'))
    # Pracovný kút a šatník pri priečke
    s.b(43, F + 1, -56, 44, F + 7, -49, 'dark_oak_planks')
    for z in range(-56, -48):
        s.b(45, F + 1, z, 45, F + 6, z, None)
        for y in range(F + 1, F + 7): s.p(44, y, z, STR % 'y' if (z + 56) % 3 == 0 else trap('east', 'bottom' if y % 2 else 'top')) if (z + 56) % 3 == 0 else (s.p(44, y, z, 'dark_oak_planks'), s.p(45, y, z, trap('east', 'bottom' if y % 2 else 'top')))
    for z in range(-37, -31): s.p(43, F + 1, z, 'dark_oak_planks') if z in (-37, -32) else s.p(43, F + 1, z, stair('dark_oak', 'west', 'top'))
    s.b(43, F + 1, -37, 43, F + 1, -32, 'dark_oak_planks'); s.p(43, F + 2, -36, candle(4)); s.p(43, F + 2, -33, 'potted_open_eyeblossom'); s.p(44, F + 1, -34, stair('dark_oak', 'east')); s.b(43, F + 4, -36, 43, F + 6, -33, BRASSB); s.b(43, F + 4, -35, 43, F + 6, -34, 'light_blue_stained_glass')
    # Okenná lavica s vankúšmi
    for x in range(46, 58): s.p(x, F + 1, -30, 'purple_wool' if x % 3 else 'dark_oak_planks'); s.p(x, F + 1, -31, trap('north', 'bottom')) if x % 3 else None
    s.p(45, F + 1, -31, 'potted_flowering_azalea_bush'); s.p(58, F + 1, -31, 'potted_flowering_azalea_bush')
    s.chandelier(51, -43, top, F + 8, 3); s.cornice(x0, -57, x1, -30, top); s.wainscot(x0, -57, x1, -30)
    for x, z, f in ((47, -57, 'south'), (56, -57, 'south')): s.pilaster(x, z, top - 1, f)
    s.glow(46, -54, 58, -32, (F + 4, F + 10), 14, 5)


def gallery(s):
    """Zbierka: dvanásť vitrín na podstavcoch (šesť môr, šesť motýľov), uprostred chodba s kobercom, strop so svetlíkom."""
    x0, x1, top = 25, 41, F + 14
    shell(s, x0, x1); divide(s, 42, F + 17); s.floor(x0, -57, x1, -30, TILE, 'polished_deepslate', DARK); s.coffer(x0, -57, x1, -30, top + 1)
    for x in range(31, 36):
        for z in range(-55, -32):
            s.p(x, top + 2, z, 'pearlescent_froglight[axis=y]' if z % 3 == 0 else 'magenta_stained_glass') if x in (31, 35) else s.p(x, top + 2, z, 'pearlescent_froglight[axis=y]' if (x + z) % 2 == 0 else GLASS); s.p(x, top + 1, z, GLASS if z % 4 else BRASSB)
    s.carpet(31, -55, 35, -33, ('black', 'purple', 'magenta'))
    for k in range(6):
        z = -54 + k * 4
        for x, f in ((28, 'east'), (38, 'west')):
            case(s, x, z, f)
    for z in range(-56, -30, 4):
        for x in (30, 36): s.p(x, F, z, 'ochre_froglight[axis=y]') if s.air(x, F + 1, z) else None
    # Čelo: veľká mora z ametystu a mosadze nad kamennou lavicou
    M = ['A.......A', 'AA.....AA', 'AMA.B.AMA', 'AMMABAMMA', '.AMMBMMA.', '..AABAA..', '.AMABAMA.', '.AA.B.AA.', '....B....']
    s.b(28, F + 2, -57, 38, F + 13, -57, 'black_concrete'); s.b(27, F + 1, -57, 27, F + 13, -57, PIL); s.b(39, F + 1, -57, 39, F + 13, -57, PIL)
    for r, row in enumerate(M):
        for c, q in enumerate(row):
            if q != '.': s.p(29 + c, F + 12 - r, -57, {'A': AME, 'M': 'pearlescent_froglight[axis=y]', 'B': BRASS}[q])
    s.b(30, F + 1, -57, 36, F + 1, -57, PALE); s.b(30, F + 1, -56, 36, F + 1, -56, stair('smooth_quartz', 'south'))
    for x in (31, 35): s.p(x, F + 1, -56, PALE); s.p(x, F + 2, -56, candle(4, 'purple'))
    s.cornice(x0, -57, x1, -30, top); s.wainscot(x0, -57, x1, -30, 3)
    s.chandelier(33, -49, top, F + 10, 2); s.chandelier(33, -37, top, F + 10, 2); s.glow(26, -55, 41, -31, (F + 4, F + 10), 14, 5)


def case(s, x, z, f):
    """Vitrína: podstavec 3 × 3, tmavý kôš, sklo a mosadzná strieška. Exponát stojí na (x, F+3, z), dopĺňa ho AstralService."""
    for a in range(-1, 2):
        for b in range(-1, 2):
            s.p(x + a, F + 1, z + b, PALE if a and b else stair('smooth_quartz', {(1, 0): 'west', (-1, 0): 'east', (0, 1): 'north', (0, -1): 'south'}.get((a, b), 'north')) if (a, b) != (0, 0) else BRICK)
    s.p(x, F + 2, z, 'ochre_froglight[axis=y]'); s.p(x, F + 3, z, 'purple_carpet')
    for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): s.p(x + a, F + 2, z + b, trap({(1, 0): 'east', (-1, 0): 'west', (0, 1): 'south', (0, -1): 'north'}[(a, b)], 'bottom', 'true')); s.p(x + a, F + 3, z + b, 'glass_pane'); s.p(x + a, F + 4, z + b, 'glass_pane')
    for a in (-1, 1):
        for b in (-1, 1): s.p(x + a, F + 2, z + b, 'waxed_exposed_copper_bars'); s.b(x + a, F + 3, z + b, x + a, F + 4, z + b, 'waxed_exposed_copper_bars')
    for a in range(-1, 2):
        for b in range(-1, 2): s.p(x + a, F + 5, z + b, slab('waxed_exposed_cut_copper'))
    s.p(x, F + 5, z, BRASSB); s.p(x, F + 6, z, 'amethyst_cluster[facing=up]')


def baths(s):
    """Kúpele: osemuholníkový bazén so svetlom vo vode, kaskáda s ametystom, ležadlá a vistéria."""
    x0, x1, top = 43, 61, F + 13
    shell(s, x0, x1); s.floor(x0, -57, x1, -30, 'polished_deepslate', TILE, DARK); s.b(x0, top + 2, -57, x1, F + 17, -30, 'dark_oak_planks'); s.coffer(x0, -57, x1, -30, top + 1)
    cx, cz = 51, -43
    for x in range(cx - 8, cx + 9):
        for z in range(cz - 9, cz + 10):
            a, b = abs(x - cx), abs(z - cz); q = max(a, b * .9, (a + b * .9) * .72)
            if q < 6.1:
                s.p(x, F - 4, z, 'sea_lantern' if (a + b) % 4 == 0 else 'purple_concrete' if q < 3 else 'purpur_block'); s.b(x, F - 3, z, x, F - 1, z, 'water') if q < 5.2 else s.b(x, F - 3, z, x, F - 1, z, 'purpur_block')
                s.p(x, F, z, 'water' if q < 5.2 else PALE)
                if q >= 5.2: s.p(x, F, z, PALE)
            elif q < 7.1: s.p(x, F, z, 'crying_obsidian' if (x + z) % 5 == 0 else DARK)
    for a, b in ((7, 7), (-7, 7), (7, -7), (-7, -7)):
        s.column(cx + a, cz + b, top - 1) if True else None
    # Kaskáda pri zadnej stene
    s.b(cx - 4, F + 1, -57, cx + 4, F + 9, -56, 'purpur_block'); s.b(cx - 3, F + 1, -57, cx + 3, F + 7, -57, DARK); s.b(cx - 2, F + 2, -56, cx + 2, F + 8, -56, None)
    s.b(cx - 2, F + 8, -57, cx + 2, F + 8, -57, 'water'); s.b(cx - 2, F + 2, -56, cx + 2, F + 8, -56, 'water[level=8]'); s.b(cx - 4, F + 1, -55, cx + 4, F + 1, -53, PALE); s.b(cx - 3, F + 1, -55, cx + 3, F + 1, -54, 'water')
    s.b(cx - 4, F + 10, -57, cx + 4, F + 10, -56, PALE); s.b(cx - 2, F + 9, -56, cx + 2, F + 9, -56, 'pearlescent_froglight[axis=y]')
    for x in (cx - 4, cx + 4): s.p(x, F + 10, -56, AME); s.p(x, F + 11, -56, 'amethyst_cluster[facing=up]'); s.p(x, F + 2, -54, candle(4, 'purple'))
    for x in (cx - 1, cx + 1): s.p(x, F + 11, -57, 'realms_elite:wisteria')
    # Ležadlá, uteráky, rastliny
    for z in (-48, -43, -38):
        s.p(60, F + 1, z, stair('smooth_quartz', 'east')); s.p(59, F + 1, z, slab('smooth_quartz')); s.p(60, F + 1, z + 2, PALE); s.p(60, F + 2, z + 2, candle(3))
    s.b(44, F + 1, -56, 44, F + 1, -51, 'purpur_block')
    for z in range(-56, -50): s.p(44, F + 2, z, ('white_wool', 'purple_carpet', 'magenta_carpet')[z % 3])
    for x, z in ((44, -33), (58, -33), (44, -37)): s.p(x, F + 1, z, 'moss_block'); s.p(x, F + 2, z, 'flowering_azalea'); [s.p(x + a, F + 1, z + b, trap(f)) for f, (a, b) in FACE.items() if s.air(x + a, F + 1, z + b)]
    for x, z in ((46, -31), (56, -31), (46, -55), (56, -55)):
        for j in range(3 + x % 3): s.soft(x, top - j, z, 'realms_elite:wisteria')
    s.cornice(x0, -57, x1, -30, top); s.chandelier(cx, cz, top, F + 9, 2); s.glow(45, -54, 58, -32, (F + 4, F + 10), 13, 5)


def palace():
    left, right = Side(-1), Side(1)
    library(left); bedroom(left); gallery(right); baths(right)
    for s, post, field in ((left, STR % 'y', 'purple_wool'), (right, PIL, 'purple_concrete')):
        silk(s, 24, ('east',), F + 14, post, field); silk(s, 42, ('east', 'west'), F + 13, post, field); silk(s, 62, ('west',), F + 12, post, field)
    for s in (left, right):                    # priechod zo siene
        s.b(22, F + 1, -45, 25, F + 6, -41, None); s.b(22, F, -45, 24, F, -41, PALE); s.b(22, F + 1, -46, 25, F + 6, -46, PIL); s.b(22, F + 1, -40, 25, F + 6, -40, PIL); s.b(22, F + 7, -46, 25, F + 7, -40, PALE)
        for x in (23, 24): s.p(x, F + 6, -45, stair('smooth_quartz', 'north', 'top')); s.p(x, F + 6, -41, stair('smooth_quartz', 'south', 'top')); s.p(x, F + 6, -43, LAMP % 'true')


# ------------------------------------------------------------------ skleník
CX, HW = 79, 12
NESTS = [(CX + sx * 7, z) for z in (4, 21, 27) for sx in (-1, 1)]          # dve hniezda pávov a štyri vetvy húseníc; poradie ako v astral/Nursery
GREENHOUSE_DRAWS = 1935                                                   # koľko náhody minul skleník druhej verzie


FIRST = (CX, 3)                                                            # prvé vajce uprostred dennej polovice


def greenhouse():
    """Virárium: denná polovica pávov (biele rebrá, číre sklo, zlato, biele a modré kvety) a nočná polovica môr (tmavé rebrá a sklo, ktoré
    neprepúšťa svetlo, tráva a bledý mach). Delí ich jazierko s mostíkom. Kukly visia zo stropu nočnej polovice (astral/Nursery)."""
    Z0, Z1, ZM = -6, 32, 13
    # Vlastná náhoda; ostrov kreslený po skleníku ostáva taký, aký bol v druhej verzii.
    own = np.random.default_rng(79); rng.bit_generator.advance(GREENHOUSE_DRAWS)
    night = lambda z: z > ZM
    rib = lambda z: DARK if night(z) else PALE
    trim = lambda z: 'polished_deepslate' if night(z) else 'gold_block'
    for z in range(Z0, Z1 + 1):
        n = night(z); base = BRICK if n else PBR; clear = 'tinted_glass' if n else 'glass'; low = 'black_stained_glass' if n else 'white_stained_glass'
        for x in range(CX - HW, CX + HW + 1):
            if not A[x + R, G - Y0, z + R]: box(x, G - 5, z, x, G, z, base)
            a = abs(x - CX); box(x, G + 1, z, x, G + 26, z, None)
            put(x, G, z, base if a == HW or z in (Z0, Z1) else 'moss_block')
            end, ribs = z in (Z0, Z1), (z - Z0) % 6 == 0
            for y in range(G + 1, G + 23):
                d = a if y <= G + 7 else math.hypot(a, (y - G - 7) * 1.02)
                if HW - .6 <= d < HW + .5:
                    put(x, y, z, rib(z) if ribs or end else trim(z) if y == G + 7 else base if y <= G + 2 else low if (z - Z0) % 6 == 3 else clear)
                elif end and d < HW - .6:
                    r = math.hypot(a, y - G - 9); ang = math.atan2(y - G - 9, x - CX); petal = abs(math.sin(ang * 4)) * 4.6
                    if a < 3 and y <= G + 5 + (a < 2): b = None
                    elif a == 3 and y <= G + 6 or y == G + 7 and a >= 5 or a == 8 and y < G + 7 or y <= G + 2: b = rib(z)
                    elif abs(r - 6) < .55: b = trim(z)
                    elif r < 5.5: b = ('gold_block' if r < 1.2 else 'light_blue_stained_glass' if r < petal else clear) if not n else 'polished_deepslate' if r < 1.2 else 'gray_stained_glass' if r < petal else clear
                    else: b = clear
                    put(x, y, z, b)
            if ribs and not end:               # rebro má hrúbku dovnútra
                for y in range(G + 1, G + 21):
                    d = a if y <= G + 7 else math.hypot(a, y - G - 7)
                    if HW - 1.6 <= d < HW - .6: put(x, y, z, rib(z) if y > G + 7 or a == HW - 1 else None)
                if a == HW - 1: put(x, G + 7, z, 'polished_deepslate' if n else 'gold_block'); put(x, G + 1, z, base)
    for z in range(Z0, Z1 + 1): put(CX, G + 20, z, rib(z)); put(CX, G + 21, z, rib(z) if night(z) or z % 3 else 'gold_block'); put(CX, G + 22, z, 'waxed_exposed_copper_bars')
    # Bočné dvere k zásahradám pri paláci
    for x in (CX - HW, CX - HW + 1): box(x, G + 1, 12, x, G + 4, 14, None)
    box(CX - HW, G + 1, 11, CX - HW, G + 5, 11, DARK); box(CX - HW, G + 1, 15, CX - HW, G + 5, 15, DARK); box(CX - HW, G + 5, 11, CX - HW, G + 5, 15, 'gold_block')
    # Chodníky: vo dne svetlý so zlatým stredom, v noci bridlicový
    for z in range(Z0, Z1 + 1):
        n = night(z)
        for x in range(CX - HW, CX + HW):
            a, b = abs(x - CX), abs(z - ZM)
            if a <= 2 or b <= 1 and x < CX: put(x, G, z, ('polished_deepslate' if a == 2 and b > 1 else TILE) if n else PALE if a == 2 and b > 1 else 'gold_block' if a == 0 and z % 6 == 0 else PBR if (x + z) % 2 else 'chiseled_quartz_block')
    # Jazierko uprostred s mostíkom ponad; delí deň od noci
    for x in range(CX - 6, CX + 7):
        for z in range(ZM - 5, ZM + 6):
            q = math.hypot((x - CX) / 6.2, (z - ZM) / 5.2)
            if q < .82: put(x, G - 3, z, 'sea_lantern' if (x + z) % 5 == 0 and not night(z) else TILE if night(z) else PBR); box(x, G - 2, z, x, G, z, 'water')
            elif q < 1.02: put(x, G, z, 'polished_deepslate' if night(z) else PALE); put(x, G + 1, z, ('deepslate_tile_slab[type=bottom]' if night(z) else slab('smooth_quartz')) if (x * 3 + z) % 4 else 'moss_carpet')
    for x in range(CX - 6, CX + 7):
        for z in range(ZM - 5, ZM + 6):
            if get(x, G, z) == 'minecraft:water' and (x * 5 + z * 3) % 7 == 0 and abs(x - CX) > 1: put(x, G + 1, z, 'lily_pad')
    for z in range(ZM - 6, ZM + 7):
        k = abs(z - ZM)
        for x in range(CX - 1, CX + 2):
            put(x, G + 1, z, None)
            if k == 4: put(x, G + 1, z, stair('smooth_quartz', 'south' if z < ZM else 'north'))
            if k <= 3: put(x, G + 1, z, slab('smooth_quartz', 'top')); put(x, G + 2, z, None)
        if k <= 3:
            for x in (CX - 2, CX + 2): put(x, G + 1, z, 'smooth_quartz'); put(x, G + 2, z, 'waxed_exposed_copper_bars')
        if k in (0, 3):
            for x in (CX - 2, CX + 2): put(x, G + 2, z, PCH if not night(z) else 'chiseled_deepslate'); put(x, G + 3, z, 'lantern[hanging=false]')
    # Záhony: vo dne biele, modré a zlaté kvety v skupinách, v noci paprade, bledý mach a tráva
    day = [['white_tulip', 'lily_of_the_valley'], ['cornflower', 'azure_bluet'], ['oxeye_daisy', 'dandelion'], ['blue_orchid', 'white_tulip']]
    for z in range(Z0 + 1, Z1):
        n = night(z)
        for x in range(CX - HW + 1, CX + HW):
            if get(x, G, z) != 'minecraft:moss_block' or get(x, G + 1, z) != 'minecraft:air': continue
            wall = HW - 1 - abs(x - CX); v = noise(x, z, 4, 8); q = own.random()
            if n:
                put(x, G, z, 'pale_moss_block' if v > .45 else 'moss_block')
                if wall == 0 and (z - Z0) % 6: put(x, G + 1, z, 'pale_oak_leaves[persistent=true]' if z % 3 else 'dark_oak_leaves[persistent=true]')
                elif wall == 1 and q < .6: put(x, G + 1, z, 'large_fern[half=lower]'); put(x, G + 2, z, 'large_fern[half=upper]')
                elif q < .5: put(x, G + 1, z, 'fern' if q < .3 else 'firefly_bush' if q < .36 else 'closed_eyeblossom')
                elif q < .75: put(x, G + 1, z, 'pale_moss_carpet')
                continue
            t = day[int(v * 3.99)]
            if wall == 0 and (z - Z0) % 6: put(x, G + 1, z, 'azalea_leaves[persistent=true]')
            elif wall == 1 and q < .5: put(x, G + 1, z, 'tall_grass[half=lower]'); put(x, G + 2, z, 'tall_grass[half=upper]')
            elif q < .6: put(x, G + 1, z, t[0 if q < .42 else 1])
            elif q < .8: put(x, G + 1, z, 'short_grass')
    # Strom v každej polovici, koruna ako guľa, nie doska
    for x, z, log, leaf in ((CX + 9, 9, 'birch_log', 'birch_leaves'), (CX - 8, 9, 'birch_log', 'birch_leaves'), (CX + 9, 17, 'pale_oak_log', 'pale_oak_leaves')):
        box(x, G + 1, z, x, G + 6, z, log + '[axis=y]'); put(x, G, z, 'dirt'); rr = 3.1 if x > CX else 2.4
        for a in range(-3, 4):
            for b in range(-3, 4):
                for c in range(-2, 4):
                    d = math.sqrt(a * a + b * b + (c * 1.25) ** 2) + own.random() * .7
                    if d < rr and get(x + a, G + 8 + c, z + b) == 'minecraft:air': put(x + a, G + 8 + c, z + b, leaf + '[persistent=true]')
    # Z rebier vo dne visia svietiace bobule, v noci bledý mach
    for z in range(Z0 + 6, Z1 - 1, 6):
        n = night(z)
        for sx in (-1, 1):
            for a, m in ((9, 3), (8, 2), (6, 1)):
                y = G + 7 + int(math.sqrt(max(0, (HW - 1.6) ** 2 - a * a))); m += int(own.random() * 2)
                for j in range(m):
                    last = j == m - 1
                    if get(CX + sx * a, y - j, z) == 'minecraft:air': put(CX + sx * a, y - j, z, 'pale_hanging_moss[tip=%s]' % str(last).lower() if n else ('cave_vines[berries=true]' if last else 'cave_vines_plant[berries=%s]' % ('true' if j % 2 else 'false')))
        if n: continue
        for y in range(G + 13, G + 18): put(CX, y, z, 'iron_chain[axis=y]')
        put(CX, G + 12, z, 'gold_block'); put(CX, G + 11, z, 'lantern[hanging=true]')
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): put(CX + a, G + 12, z + b, 'gold_block'); put(CX + a, G + 11, z + b, 'lantern[hanging=true]')
    # Prvé vajce: kvetný kruh so zlatým lôžkom uprostred chodníka
    x0, z0 = FIRST
    for a in range(-3, 4):
        for b in range(-3, 4):
            r = math.hypot(a, b)
            if r < 3.3: put(x0 + a, G, z0 + b, 'gold_block' if r < .5 else PCH if r < 1.5 else PALE if r < 2.5 else 'gold_block'); put(x0 + a, G + 1, z0 + b, None)
    for n, (x, z) in enumerate(NESTS): (nest if n < 2 else branch)(x, z)
    for sx in (-1, 1):
        for z in (Z0 + 3, Z1 - 2): put(CX + sx * 3, G + 1, z, stair('dark_oak', 'east' if sx > 0 else 'west'))
    for x in range(CX - 11, CX + 12, 5):
        for z in range(Z0 + 2, Z1 - 1, 5):
            for y in (G + 5, G + 11):
                if get(x, y, z) == 'minecraft:air': put(x, y, z, light(7 if night(z) else 14))


def nest(x, z):
    """Hniezdo pávov: okrúhly svetlý záhon so slamou a zlatými rohmi. Vajce leží na (x, G+2, z)."""
    for a in range(-2, 3):
        for b in range(-2, 3):
            m = max(abs(a), abs(b)); box(x + a, G + 1, z + b, x + a, G + 8, z + b, None); put(x + a, G, z + b, 'moss_block')
            if m == 2: put(x + a, G + 1, z + b, 'gold_block' if abs(a) == abs(b) else stair('smooth_quartz', 'west' if a == 2 else 'east' if a == -2 else 'north' if b == 2 else 'south'))
            else: put(x + a, G + 1, z + b, 'hay_block[axis=y]')
    for a in (-2, 2):
        for b in (-2, 2): put(x + a, G + 2, z + b, 'lantern[hanging=false]')


def branch(x, z):
    """Miesto húsenice: vyvýšený mach v tmavom kameni, na rohoch tenké stĺpiky s bledým machom. Vetva stojí na (x, G+2, z)."""
    for a in range(-2, 3):
        for b in range(-2, 3):
            m = max(abs(a), abs(b)); box(x + a, G + 1, z + b, x + a, G + 8, z + b, None); put(x + a, G, z + b, 'pale_moss_block')
            if m == 2: put(x + a, G + 1, z + b, 'chiseled_deepslate' if abs(a) == abs(b) else stair('deepslate_tile', 'west' if a == 2 else 'east' if a == -2 else 'north' if b == 2 else 'south'))
            else: put(x + a, G + 1, z + b, 'pale_moss_block'); put(x + a, G + 2, z + b, None if a == b == 0 else 'pale_moss_carpet' if (a + b) % 2 else 'fern')


# ------------------------------------------------------------------ trezor
ZN = -68


def vault():
    """Pokladnica pod sieňou: tajné schody za trónom, podesta s trezorom a valená klenba s pokladom, kanálmi svetla a kruhovými dverami."""
    B, T = F - 15, F - 2                       # podlaha a vrchol klenby
    W, Z0, Z1 = 13, -66, -38
    box(-W - 2, B - 1, Z0 - 1, W + 2, F - 1, Z1 + 2, 'polished_blackstone_bricks')
    for x in range(-W, W + 1):
        for z in range(Z0, Z1 + 1):
            h = F - 9 + int(round(math.sqrt(max(0, 1 - (x / (W + .6)) ** 2)) * 7)) - 0
            rib = (z - Z1) % 6 == 0
            box(x, B + 1, z, x, h - (1 if rib else 0), z, None)
            if rib: put(x, h, z, BRASSB if abs(x) % 4 == 0 else PALE)
            else: put(x, h + 1, z, 'deepslate_tiles' if (x + z) % 5 else 'gilded_blackstone')
            a = abs(x); s = TILE if (x + z) % 2 else 'polished_deepslate'
            if a == 5: s = BRASSB
            elif a in (6, 7): s = None
            elif a == 8: s = BRASSB
            elif a <= 1 and z % 4 == 0: s = AME if a == 0 else 'gilded_blackstone'
            elif a > 8: s = DARK
            put(x, B, z, s)
            if a in (6, 7): put(x, B - 1, z, 'pearlescent_froglight[axis=y]' if z % 2 else 'sea_lantern'); put(x, B, z, GLASS)
    # Stĺpy pri kanáloch s oblúkmi do bočných výklenkov
    for z in range(Z1, Z0, -6):
        for sx in (-1, 1):
            x = sx * 9
            box(x, B + 1, z, x, F - 5, z, PIL); put(x, B + 1, z, PCH); put(x, F - 5, z, PCH); put(x, B + 6, z, BRASSB)
            for f, (dx, dz) in FACE.items():
                put(x + dx, B + 1, z + dz, stair('polished_blackstone', BACK[f])) if get(x + dx, B + 1, z + dz) == 'minecraft:air' else None
                put(x + dx, F - 5, z + dz, stair('smooth_quartz', BACK[f], 'top')) if get(x + dx, F - 5, z + dz) == 'minecraft:air' else None
            put(x - sx, B + 5, z, LAMP % 'false'); put(x - sx, B + 4, z, trap('west' if sx > 0 else 'east', 'top', 'false'))
    # Bočné výklenky: poklad, police, debny
    heaps = [('gold', -41), ('ame', -47), ('gold', -53)]
    for sx in (-1, 1):
        for k, (what, z) in enumerate(heaps if sx > 0 else heaps[::-1]):
            z = heaps[k][1]
            for a in range(10, 14):
                for b in range(-2, 3):
                    h = int(round((a - 9) * .9 + 1.2 - abs(b) * .9 + noise(a * 3, z + b, 2, 4) * 1.2)); h = max(0, min(5, h)); x = sx * a
                    if what == 'gold':
                        for j in range(h): put(x, B + 1 + j, z + b, 'gold_block' if (a + b + j) % 4 else 'raw_gold_block')
                        q = rng.random(); f = ('north', 'south', 'east', 'west')[int(rng.random() * 4)]
                        put(x, B + 1 + h, z + b, 'light_weighted_pressure_plate' if q < .45 else 'decorated_pot[facing=west]' if q > .93 else 'yellow_candle[candles=2,lit=true]' if q > .85 else None)
                    else:
                        for j in range(h): put(x, B + 1 + j, z + b, AME if (a + b + j) % 3 else 'budding_amethyst' if False else 'crying_obsidian')
                        put(x, B + 1 + h, z + b, ('amethyst_cluster[facing=up]', 'large_amethyst_bud[facing=up]', 'medium_amethyst_bud[facing=up]')[int(rng.random() * 3)] if h or rng.random() < .4 else None)
            put(sx * 12, B + 8, z, 'ochre_froglight[axis=y]' if get(sx * 12, B + 8, z) != 'minecraft:air' else light(14))
    # Kruhové dvere v čele: mosadzné prstence a lúče (ozdoba, poklad sa otvára len rukou zakladateľa)
    for x in range(-8, 9):
        for y in range(B + 1, F - 2):
            r = math.hypot(x, y - (B + 6)); an = math.degrees(math.atan2(y - B - 6, x)) % 45
            if r < 5.7:
                s = BRASS if r < 1.3 else AME if r < 2.3 else 'iron_block' if min(an, 45 - an) * r < 26 and r < 4.4 else 'waxed_oxidized_cut_copper' if r < 4.4 else BRASSB
                put(x, y, Z1 + 1, s); put(x, y, Z1, None)
                if 4.4 < r and round(an) % 22 < 6: put(x, y, Z1, 'stone_button[face=wall,facing=north]')
    for f, x, y in (('u', 0, 7), ('d', 0, 5), ('l', -1, 6), ('r', 1, 6)): put(x, B + y, Z1, 'waxed_exposed_lightning_rod[facing=%s]' % {'u': 'up', 'd': 'down', 'l': 'west', 'r': 'east'}[f])
    put(0, B + 6, Z1, AME)
    # Podesta s trezorom a slávnostné schody k nej
    PF = F - 7
    box(-W, B + 1, Z0, W, PF, Z0 + 5, BRICK); box(-W, PF, Z0, W, PF, Z0 + 5, 'polished_deepslate')
    for x in range(-W, W + 1): put(x, PF, Z0 + 5, PALE) if abs(x) > 4 else None; put(x, PF + 1, Z0 + 5, 'waxed_exposed_copper_bars') if abs(x) > 5 and get(x, PF + 1, Z0 + 5) == 'minecraft:air' else None
    for i in range(PF - B):
        z = Z0 + 6 + i; y = PF - i
        box(-4, B + 1, z, 4, y - 1, z, BRICK); box(-4, y, z, 4, y, z, stair('polished_deepslate', 'north')); box(-1, y, z, 1, y, z, stair('purpur', 'north'))
        for x in (-5, 5): box(x, B + 1, z, x, y, z, BRICK); put(x, y + 1, z, stair('smooth_quartz', 'north'))
    for x in (-5, 5): put(x, PF + 1, Z0 + 5, PCH); put(x, PF + 2, Z0 + 5, LAN); z = Z0 + 6 + PF - B; box(x, B + 1, z, x, B + 2, z, PCH); put(x, B + 3, z, LAN)
    # Výklenok trezoru
    box(-3, PF + 1, Z0, 3, F - 2, Z0, 'polished_blackstone_bricks'); 
    for x in (-3, 3): box(x, PF + 1, Z0 + 1, x, F - 2, Z0 + 1, PIL); put(x, PF + 1, Z0 + 1, PCH); put(x, F - 2, Z0 + 1, PCH)
    for x in (-2, 2): box(x, PF + 1, Z0 + 1, x, PF + 3, Z0 + 1, 'realms_elite:star_window[tile=9]')
    box(-1, PF + 1, Z0 + 1, 1, PF + 1, Z0 + 1, BRASSB); box(-1, PF + 2, Z0 + 1, 1, PF + 4, Z0 + 1, 'purple_stained_glass'); box(-1, PF + 2, Z0, 1, PF + 4, Z0, 'pearlescent_froglight[axis=y]'); put(0, PF + 3, Z0 + 1, AME)
    box(-2, F - 2, Z0 + 1, 2, F - 2, Z0 + 1, PALE)
    put(0, PF + 1, Z0 + 2, 'realms_elite:astral_vault'); put(0, PF, Z0 + 2, BRASS)
    for x in (-1, 1): put(x, PF + 1, Z0 + 2, stair('smooth_quartz', 'east' if x < 0 else 'west')); 
    box(-2, PF, Z0 + 3, 2, PF, Z0 + 4, 'gilded_blackstone'); box(-1, PF, Z0 + 3, 1, PF, Z0 + 4, 'crying_obsidian')
    for x in (-2, 2): put(x, PF + 1, Z0 + 2, candle(4, 'purple'))
    # Tajné schody za trónom: dolu popri stene na podestu
    for i in range(11):
        z, y = Z0 + 8 - i, F + 3 - i
        if z < Z0: break
        for x in (5, 6):
            box(x, y + 1, z, x, min(y + 4, F + 6), z, None); put(x, y, z, stair('polished_blackstone_brick', 'south')); put(x, y - 1, z, BRICK)
        for x in (4, 7): box(x, y, z, x, min(y + 4, F + 2), z, 'polished_blackstone_bricks')
    zl = Z0; yl = F + 3 - 8                    # dolný koniec je na Z0; potom rampa späť k stredu
    box(4, F - 6, Z0, 6, F - 3, Z0 + 3, None); box(4, PF, Z0, 6, PF, Z0 + 4, 'polished_deepslate'); box(4, F - 6, Z0 + 1, 4, F - 3, Z0 + 4, None)
    for i in range(9):
        z, y = Z0 + 8 - i, F + 3 - i
        for x in (5, 6): put(x, y, z, stair('polished_blackstone_brick', 'south')); box(x, y + 1, z, x, y + 3, z, None) if y < F else None
    for y in range(PF + 1, F - 5): put(5, y, Z0, 'polished_blackstone_bricks'); put(6, y, Z0, 'polished_blackstone_bricks')
    put(4, F - 5, Z0, None)
    for k, (x, y, z) in enumerate(((4, F - 5, Z0 + 1), (4, F - 6, Z0 + 1))): put(x, y, z, stair('polished_blackstone_brick', 'east') if k else None)
    for z in range(Z0 + 2, Z1, 5):
        for x in (-10, -4, 0, 4, 10):
            for y in (B + 3, B + 8):
                if get(x, y, z) == 'minecraft:air': put(x, y, z, light(9))


# ------------------------------------------------------------------ sieň a okolie
def soften(x0, y0, z0, x1, y1, z1, block, m):
    """Zubaté šikmé hrany z celých kociek zjemní schodmi: spodná strana oblúka dostane schod smerom do otvoru."""
    todo = []
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(y0, y1 + 1):
                if get(x, y, z) != 'minecraft:air' or get(x, y + 1, z) != 'minecraft:' + block: continue
                for f in ('east', 'west'):
                    dx, dz = FACE[f]
                    if get(x + dx, y, z + dz) == 'minecraft:' + block: todo.append((x, y, z, stair(m, f, 'top')))
    for x, y, z, s in todo: put(x, y, z, s)


def hall():
    """Sieň: jemnejšie oblúky, zástavy, koberec od dverí k trónu, svietniky, teplé svetlo pod galériou a v klenbe."""
    ZS, HT = -23, F + 25
    soften(-15, F + 10, ZN + 3, 15, HT - 1, ZS - 2, 'smooth_quartz', 'smooth_quartz')
    for z in list(range(ZS - 1, -34, -1)):     # koberec od vchodu k stolu
        for x in range(-2, 3): put(x, F, z, 'purple_concrete' if abs(x) < 2 else BRASSB)
    for s in (Side(-1), Side(1)):
        for z in range(ZN + 4, ZS - 3, 8):
            s.p(13, F + 8, z, 'purple_wall_banner[facing=west]') if False else None
            for y in (F + 3,):
                s.p(13, y, z + 2, LAMP % 'false') if s.air(13, y, z + 2) else None
            s.p(13, F + 7, z, LAMP % 'false') if False else None
        for z in range(-58, -26, 8):           # svietniky medzi stĺpmi
            if s.air(14, F + 1, z + 1): s.p(14, F + 1, z + 1, PCH); s.p(14, F + 2, z + 1, 'waxed_exposed_copper_bars'); s.p(14, F + 3, z + 1, BRASS); s.p(14, F + 4, z + 1, candle(4))
        for z in range(-58, -25, 4): s.soft(18, F + 4, z, light(12)); s.soft(18, F + 13, z, light(11)); s.soft(11, F + 16, z, light(11)); s.soft(6, F + 8, z, light(10))
        for z in range(-56, -26, 8): s.soft(18, F + 8, z, LAMP % 'true')
        for y in range(F + 5, F + 20, 5): s.soft(4, y, ZN + 5, light(12))
        s.p(3, F + 4, ZN + 5, PCH); s.p(3, F + 5, ZN + 5, candle(4, 'purple')); s.p(7, F + 4, ZN + 8, 'waxed_exposed_copper_bars') if False else None
        for x in range(4, 8): s.soft(x, F + 4, ZN + 9 - 1, 'waxed_exposed_copper_bars') if x == 4 else None
        s.b(4, F + 4, ZN + 3, 4, F + 4, ZN + 7, 'waxed_exposed_copper_bars') if s.sx > 0 else None


def outside():
    """Večerné osvetlenie zvonka: fasáda, terasa, cesta a záhrady dostanú teplé svetlo, okná truhlíky a steny popínavú zeleň."""
    for s in (Side(-1), Side(1)):
        for x in range(26, 90, 5):
            for y in (F + 4, F + 11): s.soft(x, y, -26, light(13)) if x < 62 or y < F + 8 else None
            s.soft(x, G + 3, -7, light(12))
        for x in (3, 9, 15):
            for y in (F + 4, F + 12): s.soft(x, y, -17, light(13))
        for x in (10, 20): s.soft(x, F + 22, -20, light(12)); s.soft(x, F + 30, -22, light(12))
        for z in range(0, 60, 6): s.soft(4, G + 3, z, light(11))
        for x in range(42, 62, 6):
            for z in range(6, 34, 6): s.soft(x, G + 4, z, light(10))
        for z in range(TF_, 40, 8): s.soft(24, G + 2, z, light(10))
        for x in range(26, 62):                # truhlíky pod oknami krídla
            if s.air(x, F + 1, -27) and (x - 26) % 9 in (1, 2, 3, 4, 5) and s.g(x, F + 2, -28) != 'minecraft:air': s.p(x, F + 1, -27, 'moss_block'); s.p(x, F + 2, -27, 'realms_elite:lavender' if x % 2 else 'pink_tulip')
        for x in range(13, 88, 8):             # lampy na zábradlí terasy
            s.p(x + 2, F + 3, -11, LAMP % 'false') if s.air(x + 2, F + 3, -11) else None


TF_ = -11
