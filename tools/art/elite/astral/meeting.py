"""Miesto spojenia: hladina bez brehu, na nej kruh pre dvoch a kruh zlomených oblúkov. Stred [0, G, 0]; hra ho posunie o Meeting.CHUNK.
python3 tools/art/elite/astral/meeting.py  ->  elite/.../data/realms_elite/astral/meeting.bin"""
import sys
from kit import *
import kit

W0 = G                                         # hladina
RO = 46
FROG, GLOW = 'pearlescent_froglight[axis=y]', 'sea_lantern'


def moth(x, z):
    """Znak mory v dlažbe (krídla ako dva páry elíps, telo pozdĺž z)."""
    a, w = abs(x), 0
    if a <= 0 and -7 <= z <= 6: return 2
    for cx, cz, rx, rz in ((5.2, 2.6, 4.9, 3.2), (3.9, -4, 3.3, 3)):
        d = math.hypot((a - cx) / rx, (z - cz) / rz); w = max(w, 2 if .82 < d <= 1.04 else 1 if d <= .82 else 0)
    if math.hypot(a - 6, z - 2.6) < 1.1: return 2
    return w


for x in range(-RO - 2, RO + 3):
    for z in range(-RO - 2, RO + 3):
        d = math.hypot(x, z); wob = RO - 3 + 4 * noise(x + 60, z + 60, 7, 4)
        if d > wob: continue
        depth = 3 + int(5 * (1 - d / RO) + 3 * noise(x, z, 5, 9))
        # Zospodu sa miesto rozpadá do ametystových cencúľov
        for y in range(W0 - 2 - depth, W0 - 1): put(x, y, z, AME if noise(x, y + z, 3, 2) > .8 else 'blackstone' if noise(x, z + y, 4, 1) > .4 else 'obsidian')
        if d > wob - 1.6: put(x, W0 - 1, z, 'obsidian'); put(x, W0, z, 'crying_obsidian' if (x * 3 + z) % 5 == 0 else 'obsidian'); continue
        # Hviezdy pod hladinou: riedke body a dve špirály
        a = math.degrees(math.atan2(z, x)); arm = min(abs((a - d * 6.5 + s) % 360 - 180) for s in (0, 180)); star = hash((x * 7919 + z * 104729) & 0xffff) % 100
        put(x, W0 - 1, z, GLOW if star < 2 else FROG if arm < 9 and star < 34 else AME if arm < 18 and star < 50 else 'purple_concrete' if arm < 30 and star < 60 else 'black_concrete')
        put(x, W0, z, 'water')

# Kruh pre dvoch: znak mory v dlažbe, svetlý lem, dva ostrovčeky oproti sebe a nízke schodíky do vody
for x in range(-15, 16):
    for z in range(-15, 16):
        d = math.hypot(x, z)
        if d > 13.6: continue
        m = moth(x, z)
        box(x, W0 - 1, z, x, W0 - 1, z, DARK)
        s = FROG if m == 2 else 'amethyst_block' if m == 1 else PALE if 11.6 < d <= 12.6 else 'crying_obsidian' if 10.6 < d <= 11.6 and int(math.degrees(math.atan2(z, x)) + 360) % 24 < 12 else TILE if (x + z) % 2 else 'polished_deepslate'
        put(x, W0, z, s if d <= 12.6 else 'polished_blackstone_slab[type=bottom,waterlogged=true]')

# Sedem zlomených oblúkov okolo; každý iná výška, za hosťom vysoká vitráž mory
for i in range(7):
    a = (i + .5) * 2 * math.pi / 7; h = (15, 10, 13, 19, 12, 9, 16)[i]; pts = []
    for s in (-1, 1):
        x, z = round(25 * math.sin(a + s * .15)), round(-25 * math.cos(a + s * .15)); hh = h if s < 0 or i % 3 == 0 else int(h * (.45 + .1 * i % .4))
        box(x - 1, W0 - 1, z - 1, x + 1, W0 + 1, z + 1, BRICK); box(x - 1, W0 + 2, z - 1, x + 1, W0 + 2, z + 1, slab('smooth_quartz')); box(x, W0 + 2, z, x, W0 + hh, z, PIL); put(x, W0 + hh + 1, z, PCH)
        for dx, dz, f in ((1, 0, 'west'), (-1, 0, 'east'), (0, 1, 'north'), (0, -1, 'south')): put(x + dx, W0 + hh + 1, z + dz, stair('smooth_quartz', f, 'top'))
        put(x, W0 + hh + 2, z, LAN); pts.append((x, z, hh))
    (x0, z0, h0), (x1, z1, h1) = pts
    if abs(h0 - h1) < 2:                       # celý oblúk
        n = 24
        for k in range(n + 1):
            t = k / n; y = W0 + h0 + 2 + round(3.6 * math.sin(math.pi * t)); x, z = round(x0 + (x1 - x0) * t), round(z0 + (z1 - z0) * t)
            put(x, y, z, PALE); put(x, y + 1, z, slab('smooth_quartz'))
        xm, zm = round((x0 + x1) / 2), round((z0 + z1) / 2)
        for y in range(1, 5): put(xm, W0 + h0 + 5 - y, zm, 'iron_chain[axis=y]')
        put(xm, W0 + h0, zm, AME); put(xm, W0 + h0 - 1, zm, 'amethyst_cluster[facing=down]')
    else:                                      # zvyšok oblúka visí vo vzduchu
        for k in range(8):
            t = k / 24; y = W0 + h0 + 2 + round(3.6 * math.sin(math.pi * t)); put(round(x0 + (x1 - x0) * t), y, round(z0 + (z1 - z0) * t), PALE)

for side in (-1, 1):                           # vitráže za oboma: rám, sklo, svetlo zozadu
    z = side * 33
    for x in range(-8, 9):
        for j in range(-1, 21):
            y = W0 + 4 + j; top = 17 + (2 if abs(x) < 3 else 1 if abs(x) < 5 else 0)
            if abs(x) <= 6 and 0 <= j <= 16: put(x, y, z, 'realms_elite:moth_window[tile=%d]' % ((x + 6 if side < 0 else 6 - x) + (16 - j) * 13)); put(x, y, z + side * 2, 'light[level=13]')
            elif abs(x) <= 7 and j <= top: put(x, y, z, PALE if (x + j) % 6 else PCH)
    for x in (-8, 8): box(x, W0 - 1, z, x, W0 + 23, z, PIL); put(x, W0 + 24, z, PCH); put(x, W0 + 25, z, LAN)
    box(-8, W0 - 1, z - 1, 8, W0 + 1, z + 1, BRICK); box(-8, W0 + 2, z - 1, 8, W0 + 2, z + 1, PALE); box(-7, W0 + 3, z, 7, W0 + 3, z, PALE)

for i in range(26):                            # úlomky, ktoré sa vznášajú okolo
    a = rng.random() * 2 * math.pi; r = 17 + rng.random() * 24; y = W0 + 8 + int(rng.random() * 26); q = 1 + int(rng.random() * 2)
    cx, cz = round(r * math.sin(a)), round(r * math.cos(a)); s = (BRICK, PALE, AME, TILE)[i % 4]
    if abs(cx) < 12 and abs(cz) > 28: continue
    for x in range(cx - q, cx + q + 1):
        for z in range(cz - q, cz + q + 1):
            for yy in range(y, y + q + 1):
                if abs(x - cx) + abs(z - cz) + (yy - y) <= q and get(x, yy, z) == 'minecraft:air': put(x, yy, z, s)
    if s == AME: put(cx, y - 1, cz, 'amethyst_cluster[facing=down]') if get(cx, y - 1, cz) == 'minecraft:air' else None
for i in range(14):                            # sviece na hladine a tlmené svetlo nad kruhom
    a = i * 2 * math.pi / 14; x, z = round(17 * math.sin(a)), round(17 * math.cos(a)); put(x, W0, z, BRICK); put(x, W0 + 1, z, 'purple_candle[candles=%d,lit=true]' % (2 + i % 3))
for x, z in ((0, 0), (7, 7), (-7, 7), (7, -7), (-7, -7)): put(x, W0 + 6, z, 'light[level=11]')
save(sys.argv[1])
