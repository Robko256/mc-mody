"""Textúry modu Elite: mory a motýle, častice kŕdľa, palica a dve magické podoby zakladateľa (skin 64x64 + plášť 64x32).
Spustenie z koreňa repozitára: python3 tools/art/elite/gen.py"""
from PIL import Image, ImageDraw
import os
OUT = 'elite/src/main/resources/assets/realms_elite/textures/'
def hx(c): c = c.lstrip('#'); return tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
def save(im, p): os.makedirs(os.path.dirname(OUT + p), exist_ok=True); im.save(OUT + p)

# ---------------------------------------------------------------- hmyz: telo 2x2x6 a dve krídla 7x0x8 (rozloženie v InsectModel)
PAL = {'moth_wild': ('#5c544a', '#8a8072', '#b8ae9c', '#2a2622', '#4a4238'), 'moth': ('#4a3480', '#7a5cbe', '#c4a8f8', '#1a1426', '#f0c65a'),
       'butterfly_wild': ('#a8a498', '#ece8dc', '#ffffff', '#6a665e', '#c8c4b8'), 'butterfly': ('#96681a', '#e2b246', '#ffeca0', '#3a2a10', '#7a5cbe')}
for name, (dark, mid, light, body, eye) in PAL.items():
    im = Image.new('RGBA', (32, 32)); d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 15, 7), fill=hx(body)); d.rectangle((6, 6, 7, 7), fill=hx(mid))            # telo (rozbalená kocka 2x2x6)
    moth = name.startswith('moth')
    for ox in (8, 15):                                                                         # krídla: horná a dolná strana
        for z in range(8):
            for x in range(7):
                edge = x == 6 or z == 0 or z == 7 or (moth and x + z // 2 > 7) or (not moth and z in (3, 4) and x > 3)
                c = dark if edge else mid if (x + z) % 3 else light
                im.putpixel((ox + x, 16 + z), hx(c))
        cx, cz = (3, 5) if moth else (4, 2)
        d.rectangle((ox + cx - 1, 16 + cz - 1, ox + cx + 1, 16 + cz + 1), fill=hx(eye)); im.putpixel((ox + cx, 16 + cz), hx(light))
        if not moth: im.putpixel((ox + 3, 22), hx(eye)); im.putpixel((ox + 2, 21), hx(light))
    save(im, 'entity/insect/' + name + '.png')

# ---------------------------------------------------------------- častice kŕdľa: dve fázy mávnutia
def sprite(rows, pal, squeeze):
    w = len(rows[0]); im = Image.new('RGBA', (16, 16))
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == '.': continue
            xs = x if not squeeze else 2 + x * 2 // 3
            for sx in ({xs, 2 * w - 1 - xs} if not squeeze else {xs, 2 * w - xs - 1}):
                if 0 <= sx + 1 < 16: im.putpixel((sx + 1, y + 3), hx(pal[ch]))
    return im
M = ["......o", ".oooo.o", "obbbboa", "obcrbba", "oabrbbb", ".oabbbb", "..oabab", ".oabbob", ".obbo.a", "..oo..o"]
B = ["o.....o", ".ooo..o", "obbbo.a", "obcbboa", "obccbba", ".obbbba", "..oobba", ".obcboa", ".obbo.o", "..oo..."]
MP = {'o': '#2a1c4a', 'a': '#4a3480', 'b': '#9a7fd0', 'c': '#d8c8ff', 'r': '#f0c65a'}
BP = {'o': '#6a4a10', 'a': '#96681a', 'b': '#f0c65a', 'c': '#fff2b0'}
for n, rows, pal in (('moth', M, MP), ('butterfly', B, BP)):
    save(sprite(rows, pal, False), f'particle/swarm_{n}_0.png'); save(sprite(rows, pal, True), f'particle/swarm_{n}_1.png')

# ---------------------------------------------------------------- palica (predmet)
im = Image.new('RGBA', (16, 16)); d = ImageDraw.Draw(im)
for i in range(10): im.putpixel((3 + i, 14 - i), hx('#14111a')); im.putpixel((4 + i, 14 - i), hx('#2c2638'))
im.putpixel((2, 15), hx('#8a8894')); im.putpixel((3, 15), hx('#8a8894'))
d.rectangle((11, 4, 13, 5), fill=hx('#b8b6c4')); d.polygon([(12, 0), (15, 2), (13, 4), (11, 3)], fill=hx('#9a6ff0')); im.putpixel((13, 1), hx('#e2d2ff')); im.putpixel((12, 2), hx('#6a3fc0'))
save(im, 'item/cane.png')

# ---------------------------------------------------------------- skiny
class Skin:
    def __init__(s): s.im = Image.new('RGBA', (64, 64)); s.d = ImageDraw.Draw(s.im)
    def box(s, u, v, w, h, dp, c):
        """Vyplní všetkých šesť stien kocky s rozbalením na (u, v)."""
        s.d.rectangle((u + dp, v, u + dp + 2 * w - 1, v + dp - 1), fill=hx(c)); s.d.rectangle((u, v + dp, u + 2 * dp + 2 * w - 1, v + dp + h - 1), fill=hx(c))
    def px(s, x, y, c): s.im.putpixel((x, y), hx(c))
    def rect(s, x0, y0, x1, y1, c): s.d.rectangle((x0, y0, x1, y1), fill=hx(c))
PARTS = {'head': (0, 0, 8, 8, 8), 'hat': (32, 0, 8, 8, 8), 'body': (16, 16, 8, 12, 4), 'jacket': (16, 32, 8, 12, 4), 'rarm': (40, 16, 4, 12, 4), 'larm': (32, 48, 4, 12, 4),
         'rsleeve': (40, 32, 4, 12, 4), 'lsleeve': (48, 48, 4, 12, 4), 'rleg': (0, 16, 4, 12, 4), 'lleg': (16, 48, 4, 12, 4), 'rpants': (0, 32, 4, 12, 4), 'lpants': (0, 48, 4, 12, 4)}
def front(p): u, v, w, h, dp = PARTS[p]; return u + dp, v + dp
def back(p): u, v, w, h, dp = PARTS[p]; return u + 2 * dp + w, v + dp
def limb(s, p, base, cuff, glove, stripe=None, boots=False):
    u, v, w, h, dp = PARTS[p]; s.box(u, v, w, h, dp, base)
    s.rect(u, v + dp + (8 if not boots else 7), u + 15, v + dp + (8 if not boots else 7), cuff); s.rect(u, v + dp + (9 if not boots else 8), u + 15, v + dp + 11, glove)
    if stripe:
        for fx in (front(p)[0], back(p)[0]): s.rect(fx + 1, v + dp, fx + 1, v + dp + (7 if not boots else 6), stripe)
    s.rect(u + dp, v, u + dp + 3, v + dp - 1, base); s.rect(u + dp + 4, v, u + dp + 7, v + dp - 1, glove)

# 1: maska a plášť (obrázok „Maskovaný zakladateľ s fialovým kryštálom“)
s = Skin(); K, P, P2, SI, VI, EY = '#14111a', '#2a1838', '#3a2450', '#b8b6c4', '#8a5fe0', '#d8c0ff'
s.box(0, 0, 8, 8, 8, K)
for x in range(8, 16):
    for y in range(8, 16):
        if (x + y) % 5 == 0: s.px(x, y, '#1e1830')
fx, fy = front('head'); s.rect(fx + 3, fy, fx + 4, fy + 3, K); s.rect(fx + 4, fy, fx + 4, fy + 2, SI)
for x, y in ((0, 2), (1, 2), (2, 3), (7, 2), (6, 2), (5, 3), (1, 6), (1, 7), (6, 6), (6, 7), (0, 5), (7, 5)): s.px(fx + x, fy + y, SI)
for x in (1, 2, 5, 6): s.px(fx + x, fy + 4, EY)
s.px(fx + 1, fy + 4, VI); s.px(fx + 6, fy + 4, VI)
s.rect(0, 8, 7, 15, K); s.rect(16, 8, 31, 15, K); s.rect(2, 10, 5, 13, '#2a1838'); s.rect(18, 10, 21, 13, '#2a1838')
s.box(16, 16, 8, 12, 4, P); bx, by = front('body')
s.rect(bx + 3, by, bx + 4, by + 8, K)
for i in range(6): s.px(bx + 2 - i // 3, by + i, SI); s.px(bx + 5 + i // 3, by + i, SI)
s.rect(bx + 3, by + 1, bx + 4, by + 2, VI); s.px(bx + 3, by + 1, EY)
s.px(bx + 4, by + 5, SI); s.px(bx + 4, by + 7, SI); s.rect(bx, by + 9, bx + 7, by + 9, K); s.rect(bx + 3, by + 9, bx + 4, by + 9, SI)
s.rect(bx, by + 10, bx + 7, by + 11, P2)
kx, ky = back('body'); s.rect(kx, ky + 9, kx + 7, ky + 9, K)
for p in ('rarm', 'larm'): limb(s, p, P, SI, K)
for p in ('rleg', 'lleg'): limb(s, p, P, K, K, stripe=P2, boots=True)
ju, jv = PARTS['jacket'][:2]                                                               # plecia plášťa na vrchnej vrstve
s.rect(ju, jv + 4, ju + 23, jv + 6, '#0e0b14'); s.rect(ju + 4, jv, ju + 11, jv + 3, '#0e0b14')
for x in range(ju, ju + 24): s.px(x, jv + 7 - (x % 2), VI)
for p in ('rsleeve', 'lsleeve'):
    u, v = PARTS[p][:2]; s.rect(u, v + 4, u + 15, v + 6, '#0e0b14'); s.rect(u + 4, v, u + 7, v + 3, '#0e0b14')
    for x in range(u, u + 16): s.px(x, v + 7 - (x % 2), VI)
save(s.im, 'entity/look/mask.png')

# 2: kabát a polmaska (obrázok „Maskovaný zakladateľ s ametystovou palicou“)
s = Skin(); SK, HA, HA2, CO, TR, CR = '#e2b48c', '#18141f', '#2c2240', '#121018', '#7a3fb8', '#5a2a8a'
s.box(0, 0, 8, 8, 8, SK); s.rect(8, 0, 15, 7, HA); s.rect(0, 8, 7, 15, HA); s.rect(16, 8, 31, 15, HA)
fx, fy = front('head'); s.rect(fx, fy, fx + 7, fy + 1, HA); s.px(fx, fy + 2, HA); s.px(fx + 7, fy + 2, HA); s.px(fx + 2, fy + 2, HA2); s.px(fx + 5, fy + 2, HA2)
s.rect(fx, fy + 3, fx + 7, fy + 4, K); s.px(fx + 3, fy + 5, K); s.px(fx + 4, fy + 5, K)
for x in (1, 2, 5, 6): s.px(fx + x, fy + 4, EY)
s.px(fx + 1, fy + 4, VI); s.px(fx + 6, fy + 4, VI); s.px(fx + 3, fy + 7, '#b88462'); s.px(fx + 4, fy + 7, '#b88462')
s.rect(0, 12, 1, 15, SK); s.rect(22, 12, 23, 15, SK)
hu, hv = PARTS['hat'][:2]; s.rect(hu + 8, hv, hu + 15, hv + 7, HA2)                              # objem vlasov na vrchnej vrstve
s.rect(hu, hv + 8, hu + 31, hv + 9, HA2); s.rect(hu, hv + 10, hu + 7, hv + 12, HA); s.rect(hu + 16, hv + 10, hu + 31, hv + 13, HA)
for x in (hu + 8, hu + 10, hu + 13, hu + 15): s.px(x, hv + 10, HA)
s.box(16, 16, 8, 12, 4, CO); bx, by = front('body')
s.rect(bx + 3, by, bx + 4, by, '#f0eee8'); s.rect(bx + 3, by + 1, bx + 4, by + 4, CR); s.px(bx + 2, by + 2, CR); s.px(bx + 5, by + 2, CR); s.rect(bx + 3, by + 1, bx + 4, by + 1, SI)
for i in range(5): s.px(bx + 1 + i // 3, by + i, TR); s.px(bx + 6 - i // 3, by + i, TR)
for y in (6, 8): s.px(bx + 3, by + y, SI)
s.px(bx + 2, by + 10, TR); s.px(bx + 5, by + 10, TR); s.px(bx + 3, by + 11, TR); s.px(bx + 4, by + 11, TR)
for p in ('rarm', 'larm'): limb(s, p, CO, TR, K)
for p in ('rleg', 'lleg'): limb(s, p, CO, '#2a2634', K, boots=True)
ju, jv = PARTS['jacket'][:2]                                                               # šosy kabáta na vrchnej vrstve
s.rect(ju, jv + 4, ju + 3, jv + 15, CO); s.rect(ju + 12, jv + 4, ju + 23, jv + 15, CO); s.rect(ju + 4, jv + 14, ju + 5, jv + 15, CO); s.rect(ju + 10, jv + 14, ju + 11, jv + 15, CO)
for x in (ju + 4, ju + 11): s.rect(x, jv + 4, x, jv + 15, TR)
s.rect(ju, jv + 15, ju + 3, jv + 15, TR); s.rect(ju + 12, jv + 15, ju + 23, jv + 15, TR)
for p in ('rpants', 'lpants'):
    u, v = PARTS[p][:2]; s.rect(u, v + 4, u + 3, v + 9, CO); s.rect(u + 8, v + 4, u + 15, v + 9, CO); s.rect(u, v + 10, u + 3, v + 10, TR); s.rect(u + 8, v + 10, u + 15, v + 10, TR)
    s.rect(u + 4, v + 4, u + 7, v + 6, CR)
save(s.im, 'entity/look/coat.png')

# plášte 64x32: predok (1,1) a chrbát (12,1), každý 10x16
def cape(base, line, lining, name):
    im = Image.new('RGBA', (64, 32)); d = ImageDraw.Draw(im); d.rectangle((0, 0, 21, 16), fill=hx(base)); d.rectangle((1, 1, 10, 16), fill=hx(lining))
    for x0 in (1, 12):
        d.line((x0, 13, x0 + 3, 13), fill=hx(line)); d.line((x0 + 6, 13, x0 + 9, 13), fill=hx(line)); d.line((x0 + 3, 13, x0 + 4, 11), fill=hx(line)); d.line((x0 + 6, 13, x0 + 5, 11), fill=hx(line))
        d.line((x0, 15, x0 + 9, 15), fill=hx(line)); im.putpixel((x0 + 4, 9), hx(line)); im.putpixel((x0 + 5, 9), hx(line))
    save(im, 'entity/look/' + name + '.png')
cape('#0e0b14', '#8a5fe0', '#1c1428', 'mask_cape'); cape('#121018', '#7a3fb8', '#5a2a8a', 'coat_cape')

# náhľad spredu
def view(path):
    s = Image.open(OUT + path).convert('RGBA'); v = Image.new('RGBA', (16, 32), (60, 60, 70, 255))
    def part(p, x, y):
        u, vv, w, h, dp = PARTS[p]; c = s.crop((u + dp, vv + dp, u + dp + w, vv + dp + h)); v.alpha_composite(c, (x, y))
    for base, over, x, y in (('head', 'hat', 4, 0), ('body', 'jacket', 4, 8), ('rarm', 'rsleeve', 0, 8), ('larm', 'lsleeve', 12, 8), ('rleg', 'rpants', 4, 20), ('lleg', 'lpants', 8, 20)): part(base, x, y); part(over, x, y)
    return v.resize((160, 320), 0)
if os.environ.get('PREVIEW'):
    sh = Image.new('RGBA', (700, 330), (60, 60, 70, 255)); sh.paste(view('entity/look/mask.png'), (5, 5)); sh.paste(view('entity/look/coat.png'), (175, 5))
    for i, n in enumerate(PAL): sh.paste(Image.open(OUT + f'entity/insect/{n}.png').resize((128, 128), 0), (345 + (i % 2) * 135, 5 + (i // 2) * 135))
    for i, n in enumerate(('swarm_moth_0', 'swarm_moth_1', 'swarm_butterfly_0', 'swarm_butterfly_1', '../item/cane')): sh.paste(Image.open(OUT + f'particle/{n}.png').resize((64, 64), 0), (620, 5 + i * 64))
    sh.save(os.environ['PREVIEW'])
