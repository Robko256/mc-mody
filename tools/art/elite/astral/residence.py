"""Rezidencia Argosa na Dvore Siedmich (schválený koncept 26. 12.): most lemovaný sochami akumov, chrám so sochami amokov, klietkový výťah,
súkromné poschodie a Sieň siedmich pod nočnou kupolou. Všetko v nej funguje (sk.realms.elite.home a sk.realms.elite.astral).
python3 tools/art/elite/astral/residence.py elite/src/main/resources/data/realms_elite/astral/island.bin

AstralService sa spolieha na: príchod [0, F+1, 90], trón [0, L2+1, CZ+8], knižnicu s regálmi pri [-15..-7, L1+1.., -34]."""
import sys
from kit import *

AIR = 'cave_air'
# Poradie sôch: číslo podoby podľa core/Akuma (0 až 27) a po nich core/Senti (28 = Red Moon)
AKUMA = 'montecristo strings frostbite gorgon stitched hyde verbatim undertow plusone freefall sisyphus governess bride martyr majority overtime rematch forecast postscript blackout blueprint elder bastion cerberus insomnia echo heist pav'.split()
SENTI = 'red_moon sentidouble devourer muse idol saint midas widow slayer lodger theatre butler doctor doomsday dare behemoth ripper'.split()
AK = 'governess bride martyr majority overtime rematch forecast postscript blackout blueprint montecristo strings frostbite gorgon stitched hyde verbatim undertow plusone freefall sisyphus elder echo cerberus bastion heist insomnia pav'.split()
AM = 'midas widow butler doctor muse idol saint slayer lodger dare ripper sentidouble behemoth devourer theatre doomsday'.split()
def kind(n): return AKUMA.index(n) if n in AKUMA else 28 + SENTI.index(n)
ST, ST2, BR = 'polished_deepslate', 'deepslate_tiles', 'gold_block'
def socha(x, y, z, f, n, r=1, h=2):
    box(x - r, y, z - r, x + r, y, z + r, 'polished_blackstone'); box(x - r, y + 1, z - r, x + r, y + h - 1, z + r, BRICK)
    if n: put(x, y + h, z, f'realms_elite:statue[facing={f},kind={kind(n)}]')
# ------------------------------------------------ skala pod chrámom a mostom
for x in range(-34, 35):
    for z in range(-52, 14):
        d = math.hypot(x / 30, (z + 18) / 30) + (noise(x, z, 8, 3) - .5) * .16
        if d < 1:
            dep = int((1 - d) ** .7 * 46 + noise(x // 2, z // 2, 3, 6) * 9) + 2
            for y in range(F - dep, F + 1):
                q = F - y; put(x, y, z, ST2 if q == 0 else 'polished_deepslate' if q < 3 else ('deepslate', 'blackstone', 'cobbled_deepslate', 'basalt[axis=y]')[int(noise(x + y, z - y, 4, 2) * 3.99)])
for z in range(4, 78):                         # most na oblúkoch
    k = (z - 4) % 18; arch = int(9 - math.sqrt(max(0, 81 - (k - 8.5) ** 2))) if 1 <= k <= 16 else 14
    for x in range(-9, 10): box(x, F - 3 - arch, z, x, F - 1, z, BRICK if abs(x) > 7 or arch < 9 else ST); put(x, F, z, 'polished_blackstone' if abs(x) in (4, 9) else BR if abs(x) == 5 and z % 5 == 0 else ST2 if (x + z) % 2 else ST)
    if k in (0, 17):
        for x in range(-7, 8): n = int(18 + 10 * (1 - abs(x) / 8) + noise(x, z, 2, 4) * 6); box(x, F - 3 - arch - n, z, x, F - 3 - arch, z, 'blackstone')
    for s in (-1, 1): put(s * 9, F + 1, z, 'polished_blackstone_brick_wall') if (z - 7) % 5 else (box(s * 9, F + 1, z, s * 9, F + 2, z, BRICK), put(s * 9, F + 3, z, 'realms_elite:amber_lantern'))
for i, n in enumerate(AK):                     # 28 podstavcov, na každom socha
    s = -1 if i % 2 else 1; socha(s * 6, F + 1, 7 + (i // 2) * 5, 'west' if s > 0 else 'east', n)
for x in range(-15, 16):                       # koncová plošina s bránou
    for z in range(74, 104):
        d = math.hypot(x, z - 89)
        if d < 14.5:
            dep = int((1 - d / 15) ** .7 * 22 + noise(x, z, 3, 6) * 5) + 2; box(x, F - dep, z, x, F - 1, z, 'blackstone'); a = math.atan2(x, 89 - z)
            star = min(abs(math.sin((a - i * 2 * math.pi / 7) / 2)) * d for i in range(7)); put(x, F, z, BR if 11 < d < 12 or star < .32 and d < 11 else ST2 if d < 11 else ST)
            if d > 13.4 and not (abs(x) < 9 and z < 80): put(x, F + 1, z, 'polished_blackstone_brick_wall')
for x in range(-4, 5):
    for y in range(1, 10):
        r = math.hypot(x, max(0, y - 5))
        if r < 3.2 and y < 8: put(x, F + y, 97, 'realms_elite:astral_gate[axis=x]')
        elif r < 4.6: box(x, F + y, 96, x, F + y, 98, BRICK if r > 3.9 else BR)
# ------------------------------------------------ chrám
X0, Z0, Z1 = 17, -36, 0; L1, L2 = F + 14, F + 22; TOP = L2 + 9
box(-X0, F, Z0, X0, TOP, Z1, BRICK); 
for lo, hi in ((F + 1, L1 - 1), (L1 + 1, L2 - 1), (L2 + 1, TOP)): box(-X0 + 2, lo, Z0 + 2, X0 - 2, hi, Z1 - 2, AIR)
for y in (F, L1, L2, TOP): 
    for x in range(-X0 - 1, X0 + 2):
        for z in range(Z0 - 1, Z1 + 2):
            if abs(x) == X0 + 1 or z in (Z0 - 1, Z1 + 1): put(x, y, z, 'polished_blackstone')
def okna(c, y, w, h, ax, s):
    """Vysoké jantárové okno s kamenným rámom a hrotom."""
    for i in range(-w - 1, w + 2):
        for j in range(-1, h + 2):
            lim = h - abs(i); e = abs(i) > w or j < 0 or j >= lim
            if j > lim + 1: continue
            for d in (0, 1): 
                q = (c + i, y + j, (Z1 if s > 0 else Z0) - d * s) if ax == 'z' else (s * (X0 - d), y + j, c + i)
                put(*q, 'polished_blackstone' if e else ('realms_elite:amber_window' if d == 0 else AIR))
for s in (-1, 1):
    for z in (-31, -24, -17, -10, -4): okna(z, F + 3, 1, 8, 'x', s); okna(z, L1 + 2, 1, 5, 'x', s); okna(z, L2 + 2, 1, 6, 'x', s)
    for z in (-36, -28, -21, -13, -7, 0): box(s * (X0 + 1), F, z, s * (X0 + 1), TOP, z, 'polished_basalt[axis=y]'); box(s * (X0 + 2), F, z, s * (X0 + 2), L1 + 1, z, BRICK); box(s * (X0 + 1), TOP + 1, z, s * (X0 + 1), TOP + 4, z, BRICK); put(s * (X0 + 1), TOP + 5, z, BR)
for x in (-12, -6, 6, 12): okna(x, F + 3, 1, 8, 'z', -1); okna(x, L1 + 2, 1, 5, 'z', -1)
for x in (-12, 12): okna(x, L1 + 2, 1, 5, 'z', 1); okna(x, F + 3, 1, 8, 'z', 1)
# priečelie: brána a okrúhle okno mory cez dve poschodia
CYR = L1 + 9
for x in range(-9, 10):
    for y in range(CYR - 9, CYR + 10):
        d = math.hypot(x, y - CYR)
        if d < 7.4 and y > L1: box(x, y, Z1 - 1, x, y, Z1 + 1, AIR)
        elif d < 8.8: put(x, y, Z1 + 1, 'polished_blackstone' if d > 8 else BR); box(x, y, Z1 - 1, x, y, Z1, BRICK)
for x in range(-3, 4):
    for y in range(F + 1, F + 10):
        if y < F + 10 - max(0, abs(x) - 1): box(x, y, Z1 - 1, x, y, Z1 + 1, AIR)
    
for s in (-1, 1):                              # stĺpy priečelia, veže v nároží
    for x in (5, 9, 15): box(s * x, F + 1, 3, s * x, L1 - 1, 3, 'polished_basalt[axis=y]'); box(s * x - 1, F + 1, 2, s * x + 1, F + 1, 4, 'polished_blackstone'); box(s * x - 1, L1 - 1, 2, s * x + 1, L1 - 1, 4, 'polished_blackstone'); put(s * x, F + 2, 3, BR); put(s * x, L1 - 2, 3, BR)
    for z in (Z0, Z1): box(s * X0 - 2, F, z - 2, s * X0 + 2, TOP + 6, z + 2, BRICK); box(s * X0 - 3, TOP + 6, z - 3, s * X0 + 3, TOP + 6, z + 3, 'polished_blackstone'); spire(s * X0, z, 2, TOP + 7, 12, False); put(s * X0, TOP + 19, z, BR); [box(s * X0, y, z + 2 * (1 if z else 1), s * X0, y + 4, z + 2, 'realms_elite:amber_window') for y in (F + 4, L1 + 3, TOP) if z == 0]
box(-17, L1, 1, 17, L1, 5, 'polished_blackstone'); box(-16, L1 + 1, 5, 16, L1 + 1, 5, 'polished_blackstone_brick_wall')
# strecha a kupola
CZ, RD = -18, 14
box(-X0 + 1, TOP + 1, Z0 + 1, X0 - 1, TOP + 1, Z1 - 1, ST2)
for x in range(-RD - 1, RD + 2):
    for z in range(CZ - RD - 1, CZ + RD + 2):
        d = math.hypot(x, z - CZ); ang = math.degrees(math.atan2(z - CZ, x)) % (360 / 14); rib = min(ang, 360 / 14 - ang) * math.pi / 180 * max(d, 1) < .8
        if d < RD - 1: box(x, TOP, z, x, TOP + 1, z, AIR)
        for y in range(TOP + 1, TOP + 6):
            if RD - 1 <= d < RD + .5: put(x, y, z, BRICK if rib or y in (TOP + 1, TOP + 5) else 'realms_elite:amber_window')
            elif d < RD - 1: put(x, y, z, AIR)
        for y in range(TOP + 6, TOP + 22):
            e = math.sqrt(d * d + ((y - TOP - 6) * .95) ** 2)
            if RD - 1 <= e < RD + .5: put(x, y, z, BR if rib or (y - TOP) % 6 == 5 else 'realms_elite:star_vault' if d > 3 else BR)
            elif e < RD - 1: put(x, y, z, AIR)
box(-1, TOP + 20, CZ - 1, 1, TOP + 24, CZ + 1, 'realms_elite:amber_window'); spire(0, CZ, 2, TOP + 25, 7, False); put(0, TOP + 32, CZ, BR)
# ------------------------------------------------ vnútro: obloženie a podlahy
def steny(y0, y1, up, pas=3):
    for y in range(y0, y1 + 1):
        for x in range(-X0 + 1, X0):
            for z in range(Z0 + 1, Z1):
                if (abs(x) == X0 - 1 or z in (Z0 + 1, Z1 - 1)) and get(x, y, z) == 'minecraft:' + BRICK:
                    c = z if abs(x) == X0 - 1 else x; r = y - y0
                    put(x, y, z, 'stripped_dark_oak_log[axis=y]' if c % 7 == 0 else 'dark_oak_planks' if r < pas else 'stripped_dark_oak_log[axis=x]' if r == pas or y == y1 else up)
steny(L1 + 1, L2 - 1, 'light_gray_terracotta', 2); steny(L2 + 1, TOP - 1, 'light_gray_terracotta')
for x in range(-15, 16):
    for z in range(Z0 + 2, Z1 - 1):
        put(x, F, z, BR if abs(x) in (4,) and z % 4 == 0 else 'polished_blackstone' if abs(x) == 4 else 'black_concrete' if abs(x) < 4 and (x + z) % 2 else ST2 if (x // 2 + z // 2) % 2 else ST)
        put(x, L1, z, 'dark_oak_planks' if (x // 3 + z // 3) % 2 else 'spruce_planks'); d = math.hypot(x, z - CZ)
        put(x, L2, z, BR if 9.5 < d < 10.4 else 'polished_blackstone' if d < 9.5 and (x + z) % 2 else ST2 if d < 13 else 'dark_oak_planks')
# loď: stĺpy, rebrá, sochy amokov
for s in (-1, 1):
    for z in (-33, -25, -17, -9, -2):
        box(s * 9, F + 1, z, s * 9, L1 - 1, z, 'polished_basalt[axis=y]') if z not in (-33,) else None
        for i in range(5): put(s * (9 - i), L1 - 4 + min(3, i), z, 'polished_blackstone'); box(s * (9 - i), L1 - 3 + min(3, i), z, s * (9 - i), L1 - 1, z, BRICK) if i < 3 else None
    for i in range(8): socha(s * 12, F + 1, -5 - i * 4 + (0 if i < 7 else 1), 'west' if s > 0 else 'east', AM[i * 2 + (s > 0)])
for z in (-6, -13, -21): put(0, L1 - 1, z, H('chandelier', 'south', 0, 'true'))
for z in range(-26, 1): [put(x, F + 1, z, ('gray' if abs(x) < 2 else 'black') + '_carpet') for x in range(-2, 3) if get(x, F + 1, z) in AIRS]
put(0, F + 8, -14, f"realms_elite:statue[facing=south,kind={kind('red_moon')}]")
# klietkový výťah: mosadzné stĺpy a mreže cez všetky podlažia, kabína je 3 × 3
LX, LZ = 0, -30
for y in range(F + 1, L2 + 6):
    for x in range(-2, 3):
        for z in range(LZ - 2, LZ + 3):
            c, d = abs(x), abs(z - LZ); e = max(c, d)
            door = z == LZ + 2 and c < 2 and any(fl < y < fl + 4 for fl in (F, L1, L2))
            put(x, y, z, BR if c == d == 2 else BR if e == 2 and y in (F + 4, L1, L1 + 4, L2, L2 + 4) and not door else 'realms_elite:lift_cage' if e == 2 and not door else AIR)
box(-2, L2 + 6, LZ - 2, 2, L2 + 6, LZ + 2, BR); box(-1, L2 + 7, LZ - 1, 1, L2 + 7, LZ + 1, BR)
for n, fl in ((4, F), (5, L1), (6, L2)): put(0, fl + 1, LZ + 2, f'realms_elite:home_lift_door[facing=south,floor={n}]'); put(2, fl + 2, LZ + 3, H('panel', 'south', 0, 'true'))
put(0, F + 1, LZ, 'realms_elite:home_lift[facing=south]')
# ------------------------------------------------ súkromné poschodie: vľavo kabinet a knižnica, vpravo spálňa a kúpeľ, stredom jedáleň
def stena(x0, z0, x1, z1):
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(L1 + 1, L2): r = y - L1 - 1; c = x + z; put(x, y, z, 'stripped_dark_oak_log[axis=y]' if c % 5 == 0 else 'dark_oak_planks' if r < 2 else 'stripped_dark_oak_log[axis=x]' if r in (2, 6) else 'light_gray_terracotta')
q = L1 + 1
stena(-6, -34, -6, -2); stena(6, -34, 6, -2); stena(-15, -19, -7, -19); stena(7, -19, 15, -19)
for x, z0, z1 in ((-6, -9, -7), (6, -9, -7), (-6, -27, -25), (6, -27, -25)): box(x, q, z0, x, q + 2, z1, AIR)
for x in (-11, 11): box(x - 1, q, -19, x + 1, q + 2, -19, AIR)
for x in range(-15, 16):
    for z in range(-34, -1): put(x, L2, z, get(x, L2, z))
def krb(s, zc, n):
    """Kozub na vnútornej stene s obrazom nad rímsou; s = strana chrámu."""
    x = s * 7; f = 'east' if s > 0 else 'west'
    box(x, q, zc - 2, x, q + 6, zc + 2, AIR); box(x, q, zc - 2, x, q + 2, zc + 2, BRICK); box(x, q, zc - 1, x, q + 1, zc + 1, AIR); box(x, q, zc - 1, x, q, zc + 1, 'realms_elite:home_fire'); box(x, q + 3, zc - 2, x, q + 3, zc + 2, 'stripped_dark_oak_log[axis=z]')
    put(x, q + 4, zc, f'realms_elite:home_picture[facing={f},n={n}]')
krb(-1, -22, 0); krb(1, -14, 2)
# kabinet
for z in range(-14, -5):
    for x in range(-13, -8): put(x, q, z, H('table', 'north', 1)) if -13 <= z <= -8 else None
for x in range(-13, -8):
    for z in range(-13, -7): put(x, q + 1, z, 'realms_elite:map_house[part=%d]' % ((x * 7 + z * 5) % 4)) if x != -11 and z not in (-10,) else None
for z in (-12, -9): put(-14, q, z, H('armchair', 'east')); put(-7, q, z - 1, H('armchair', 'west'))
row('desk', -10, q, -4, 'north', 3); put(-9, q, -3, H('armchair', 'north')); rug(-14, -15, -7, -5, q)
for x in (-15, -14, -13, -9, -8, -7): books(x, -18, 'south', q, q + 5)
tall('lamp', -15, q, -3, 'north')
# knižnica s kozubom
for x in range(-15, -6): books(x, -34, 'south', q, q + 5)
for z in (-33, -32, -28, -27, -22, -21): books(-15, z, 'east', q, q + 4)
row('sofa', -12, q, -22, 'north', 3); put(-11, q, -25, H('table', 'north', 3)); put(-13, q, -27, H('armchair', 'south')); put(-9, q, -27, H('armchair', 'south')); rug(-14, -30, -8, -22, q); row('piano', -9, q, -32 + 0, 'south', 2); tall('lamp', -14, q, -21, 'west')
# spálňa
for x in (10, 11): put(x, q, -4, 'blue_bed[facing=south,part=foot]'); put(x, q, -3, 'blue_bed[facing=south,part=head]')
for x in (9, 12): put(x, q, -3, H('cabinet', 'north', 1))
NEBESA(9, 12, -5, -3, q); rug(8, -14, 13, -6, q)
for z in range(-16, -11): tall('wardrobe', 15, q, z, 'west')
for z in (-11, -10): tall('mirror', 15, q, z, 'west')
put(9, q, -13, H('armchair', 'east')); put(12, q, -13, H('armchair', 'west')); put(8, q, -17, H('cabinet', 'south')); put(7, q, -17, H('cabinet', 'south')); tall('lamp', 15, q, -3, 'north')
# kúpele
box(9, q, -33, 14, q, -27, 'polished_blackstone'); box(10, q, -32, 13, q, -28, 'water')
for x, z in ((9, -33), (14, -33), (9, -27), (14, -27)): put(x, q + 1, z, 'white_candle[candles=4,lit=true]')
for x in range(8, 10): tall('mirror', x + 4, q, -20, 'north')
for z in (-24, -23, -22): put(15, q, z, H('cabinet', 'west'))
rug(8, -25, 13, -22, q)
# jedáleň členov v strede, priamo pod oknom mory
for z in range(-20, -5):
    for x in (-1, 0, 1): put(x, q, z, H('table', 'north', 1)) if x else put(x, q, z, H('table', 'north', 1))
for z in range(-19, -6, 2): put(-2, q, z, H('chair', 'east')); put(2, q, z, H('chair', 'west'))
put(0, q, -4, H('armchair', 'north'))
for z in (-18, -13, -8): put(0, q + 1, z, 'white_candle[candles=4,lit=true]')
put(0, q + 1, -6, H('dinner_bell', 'south')); rug(-4, -22, 4, -3, q)
# strop súkromného poschodia: vzor podlahy siene zhora nemá byť vidieť
for x in range(-15, 16):
    for z in range(-33, -2):
        if get(x, L2 - 1, z) in AIRS and not (abs(x) < 3 and z < -27): put(x, L2 - 1, z, 'stripped_dark_oak_log[axis=x]' if z % 6 == 0 else 'spruce_planks')
for z in (-18, -9): put(0, L2 - 2, z, H('chandelier', 'south', 0, 'true'))
for x in (-11, 11): 
    for z in (-10, -27): put(x, L2 - 2, z, H('chandelier', 'south', 0, 'true'))
for z in (-22, -17, -12):
    for t in (-5, 5): put(t, q + 3, z, H('sconce', 'east' if t < 0 else 'west', 0, 'true'))
for z in list(range(-24, -10)): put(-5, q, z, H('cabinet', 'east')); put(5, q, z, H('cabinet', 'west'))
# ------------------------------------------------ Sieň siedmich
w = L2 + 1; put(0, w, CZ, 'realms_elite:hall_table')
for i in range(7):                             # Argos sedí chrbtom k oknu mory, tvárou k výťahu; ostatní dookola
    a = i * 2 * math.pi / 7; x, z = round(7.6 * math.sin(a)), CZ + round(7.6 * math.cos(a))
    put(x, w, z, 'realms_elite:throne[seat=7]' if i == 0 else f'realms_elite:hall_chair[seat={7 + (7 - i) % 7}]')
for s in (-1, 1):                              # pri stenách skrinky so sviečkami, medzi oknami svietniky a obrazy
    for z in (-33, -28, -21, -14, -7):
        put(s * 15, w, z, H('cabinet', 'west' if s > 0 else 'east')); put(s * 15, w + 1, z, 'white_candle[candles=3,lit=true]')
    for z in (-28, -14): put(s * 15, w + 3, z, H('sconce', 'west' if s > 0 else 'east', 0, 'true'))
    for i, z in enumerate((-21, -7)): put(s * 15, w + 2, z, f"realms_elite:home_picture[facing={'west' if s > 0 else 'east'},n={3 + i + (s > 0)}]")
    tall('lamp', s * 14, w, -3, 'north'); tall('lamp', s * 14, w, -34, 'south')

# ------------------------------------------------ okno mory (otvára sa kľukou v jedálni), sochy majú svetlo, v rezidencii nič nevznikne
put(0, CYR, Z1, 'realms_elite:home_window[facing=south]'); put(5, q + 1, -3, 'polished_deepslate'); put(5, q, -3, 'polished_deepslate'); put(5, q + 2, -3, H('window_crank', 'west'))
def light(x, y, z, n): put(x, y, z, f'light[level={n}]') if get(x, y, z) in AIRS else None
for x in range(-14, 15, 4):
    for z in range(-33, -2, 4):
        light(x, F + 6, z, 15); light(x, L1 + 4, z, 15); light(x, L2 + 5, z, 15)
for x in (-11, 11):
    for z in range(-33, -2, 4): light(x, F + 4, z, 15)
for z in range(6, 78, 6):
    for x in (-3, 3): light(x, F + 6, z, 13)
for x, z in ((-7, 84), (7, 84), (0, 80), (-8, 92), (8, 92), (0, 91)): light(x, F + 5, z, 13)
for x in (-8, 0, 8):
    for z in (CZ - 8, CZ, CZ + 8): light(x, TOP + 8, z, 15)
print('F', F, 'L1', L1, 'L2', L2, 'TOP', TOP, 'CYR', CYR, 'CZ', CZ)
save(sys.argv[1])
