"""Okno Elity: rám v motíve siene (čierna tehla, svetlý kameň, vitráž mory), pozadia, ikony záložiek, stôl siedmich.
2 body textúry na 1 bod GUI, bez vyhladenia. Rám patrí spoločnému vzhľadu Skin.ELITE (mod Economy), ostatné modu Elite.
Spustenie z koreňa repozitára: python3 tools/art/elite/gui.py [obrázok siene na pozadie postavy]"""
import json, math, os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

ECO = 'economy/src/main/resources/assets/realms_economy/textures/gui/elite/'
ELI = 'elite/src/main/resources/assets/realms_elite/textures/gui/'
os.makedirs(ECO, exist_ok=True); os.makedirs(ELI, exist_ok=True)
S = 2
W, H, BOOK, SPINE = 400, 240, 14, 200          # Ui.W, Ui.H, Ui.BOOK_Y, Ui.SPINE
MX, MT, MB = 40, 50, 22                        # presah rámu; rovnaké čísla má Skin.ELITE_X, ELITE_TOP, ELITE_BOTTOM
FW, FH = W + 2 * MX, H + MT + MB
rng = np.random.default_rng(7)
STONE = ['#4c4252', '#8a7c8c', '#b8a9b4', '#d9cbd0', '#efe4e4']
BRICK = ['#0b0810', '#130e1a', '#1b1524', '#251d30', '#32283f']
GLASS = ['#240a4e', '#3f128c', '#5c1fc4', '#7f3cf0', '#a86cff', '#d3b0ff']
LAMP = ['#7a4a3a', '#e0b48c', '#fff0d8']


def hx(c, a=255): return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (a,)


def noise(w, h, step, k):
    """Hladký šum 0..1."""
    r = np.random.default_rng(k); g = r.random((h // step + 3, w // step + 3))
    y, x = np.mgrid[0:h, 0:w] / step; yi, xi = y.astype(int), x.astype(int); fy, fx = y - yi, x - xi
    fy, fx = fy * fy * (3 - 2 * fy), fx * fx * (3 - 2 * fx)
    return (g[yi, xi] * (1 - fx) + g[yi, xi + 1] * fx) * (1 - fy) + (g[yi + 1, xi] * (1 - fx) + g[yi + 1, xi + 1] * fx) * fy


def nebula(w, h, k, ramp, gain=1.0):
    """Hviezdna hmlovina z okien siene, stupňovaná do pár farieb s jemným rastrom."""
    n = noise(w, h, 60, k) * .5 + noise(w, h, 26, k + 1) * .3 + noise(w, h, 11, k + 2) * .2
    ridge = 1 - np.abs(noise(w, h, 44, k + 3) * 2 - 1); v = (n - .3) * 1.5 * gain + np.maximum(0, ridge - .86) * 2.2 * gain
    d = np.array([[0, 2], [3, 1]])[np.mgrid[0:h, 0:w][0] % 2, np.mgrid[0:h, 0:w][1] % 2] / 4 - .4
    i = np.clip((v * len(ramp) + d * .9).astype(int), 0, len(ramp) - 1)
    a = np.array([hx(c) for c in ramp], np.uint8)[i]
    st = np.random.default_rng(k + 9).random((h, w)); a[st > .9985] = hx('#cdb4f5'); return Image.fromarray(a, 'RGBA')


im = Image.new('RGBA', (FW * S, FH * S)); d = ImageDraw.Draw(im)
X = lambda x: int(round((x + MX) * S)); Y = lambda y: int(round((y + MT) * S))


def box(x0, y0, x1, y1, c, a=255): d.rectangle((X(x0), Y(y0), X(x1) - 1, Y(y1) - 1), fill=hx(c, a))


def bricks(mask):
    """Tmavé tehly s hranami len tam, kde maska platí."""
    w, h = im.size
    for r in range(0, h // 12 + 1):
        for c in range(-1, w // 28 + 1):
            x, y = c * 28 + (14 if r % 2 else 0), r * 12; t = rng.integers(0, 3)
            for yy in range(y, min(h, y + 12)):
                for xx in range(max(0, x), min(w, x + 28)):
                    if mask.getpixel((xx, yy)):
                        e = 0 if yy == y + 11 or xx == x + 27 else 4 if yy == y or xx == x else 1 + (t + (rng.random() > .93)) % 3
                        im.putpixel((xx, yy), hx(BRICK[e]))


def stone(x0, y0, x1, y1):
    """Kváder svetlého kameňa so skosením."""
    box(x0, y0, x1, y1, STONE[2]); box(x0, y0, x1, y0 + .5, STONE[4]); box(x0, y0, x0 + .5, y1, STONE[3]); box(x0, y1 - .5, x1, y1, STONE[0]); box(x1 - .5, y0, x1, y1, STONE[1])
    for _ in range(int((x1 - x0) * (y1 - y0) / 12)):
        px, py = rng.uniform(x0 + 1, x1 - 1), rng.uniform(y0 + 1, y1 - 1); box(px, py, px + .5, py + .5, STONE[1 if rng.random() > .5 else 3])


# ---------------------------------------------------------------- obrys: bočné veže, stupňovitý štít hore, sokel
peak = lambda x: -12 - 30 * max(0, 1 - abs(x - W / 2) / 118) ** .8
sil = Image.new('L', im.size); q = ImageDraw.Draw(sil)
q.rectangle((X(-30), Y(-8), X(W + 30) - 1, Y(H + 14) - 1), fill=1)
for x in range(60, 340, 6): q.rectangle((X(x), Y(math.floor(peak(x + 3) / 4) * 4), X(x + 6) - 1, Y(0)), fill=1)
for s in (0, 1):
    a = -36 if not s else W + 12; q.rectangle((X(a), Y(-24), X(a + 24) - 1, Y(H + 18) - 1), fill=1)
bricks(sil)
# Svetlý stupňovitý oblúk na štíte
last = None
for x in range(60, 340, 6):
    y = math.floor(peak(x + 3) / 4) * 4
    if abs(x + 3 - W / 2) > 14: stone(x, y - 3, x + 6, y + 1)
    if last is not None and last != y: stone(x if y > last else x - 3, min(y, last) - 3, x + 3 if y > last else x, max(y, last) + 1)
    last = y
stone(12, -11, 62, -7); stone(338, -11, W - 12, -7)
# Veže po stranách: hlavica, driek s vitrážou, lampa, pätka
for s in (0, 1):
    a = -36 if not s else W + 12
    stone(a - 2, -28, a + 26, -22); stone(a + 1, -22, a + 23, -18); stone(a - 2, H + 12, a + 26, H + 20); stone(a + 1, H + 7, a + 23, H + 12)
    stone(a + 4, 2, a + 6, H - 8); stone(a + 18, 2, a + 20, H - 8)
    glass = nebula(12 * S, (H - 72) * S, 40 + s, GLASS[:5], 1.35); im.paste(glass, (X(a + 6), Y(32)))
    for y in range(32, H - 40, 14): box(a + 6, y, a + 18, y + 1, BRICK[0])
    box(a + 11.5, 32, a + 12.5, H - 40, BRICK[0]); box(a + 6, 30, a + 18, 32, STONE[3]); box(a + 6, H - 40, a + 18, H - 38, STONE[3])
    for i in range(6): box(a + 6, 32, a + 6 + 6 - i, 32 + i + 1, BRICK[1]); box(a + 18 - 6 + i, 32, a + 18, 32 + i + 1, BRICK[1])
    for y in (8, H - 32):
        box(a + 8, y, a + 16, y + 17, BRICK[0]); box(a + 9, y + 1, a + 15, y + 16, LAMP[0]); box(a + 10, y + 1, a + 14, y + 16, LAMP[1]); box(a + 11, y + 2, a + 13, y + 15, LAMP[2])
    # Kryštál na veži
    d.polygon([(X(a + 12), Y(-44)), (X(a + 17), Y(-35)), (X(a + 12), Y(-27)), (X(a + 7), Y(-35))], fill=hx(GLASS[3])); d.polygon([(X(a + 12), Y(-44)), (X(a + 12), Y(-27)), (X(a + 7), Y(-35))], fill=hx(GLASS[4])); d.polygon([(X(a + 12), Y(-44)), (X(a + 12), Y(-35)), (X(a + 7), Y(-35))], fill=hx(GLASS[5]))
# Sokel
stone(-8, H + 3, W + 8, H + 7)
for x in range(4, W - 4, 28): box(x + 6, H + 9, x + 18, H + 11, GLASS[2]); box(x + 6, H + 9, x + 18, H + 9.5, GLASS[4])

# ---------------------------------------------------------------- dve strany: tmavé okná s hmlovinou v dvojitom striebornom ráme
PAGE = ['#120b1c', '#150d21', '#190f28', '#1d1230', '#221539', '#2a1a47']
box(-6, BOOK - 6, W + 6, H + 3, STONE[1]); box(-6, BOOK - 6, W + 6, BOOK - 5.5, STONE[4]); box(-5, BOOK - 5, W + 5, H + 2, STONE[2]); box(-4, BOOK - 4, W + 4, H + 1, STONE[0]); box(-3, BOOK - 3, W + 3, H, BRICK[0])
for half in (0, 1):
    x0, x1 = (0, SPINE - 5) if not half else (SPINE + 5, W); y0, y1 = BOOK, H - 3; w, h = (x1 - x0) * S, (y1 - y0) * S
    n = nebula(w, h, 60 + half * 7, PAGE, 1.05); a = np.array(n).astype(float); yy, xx = np.mgrid[0:h, 0:w]; e = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)) / 24.0
    a[..., :3] *= (.62 + .38 * np.clip(e, 0, 1))[..., None]; im.paste(Image.fromarray(a.astype(np.uint8), 'RGBA'), (X(x0), Y(y0)))
    r = lambda i, c, cut=0: [d.line(l, fill=hx(c)) for l in (((X(x0 + i + cut), Y(y0 + i)), (X(x1 - i - cut) - 1, Y(y0 + i))), ((X(x0 + i + cut), Y(y1 - i) - 1), (X(x1 - i - cut) - 1, Y(y1 - i) - 1)), ((X(x0 + i), Y(y0 + i + cut)), (X(x0 + i), Y(y1 - i - cut) - 1)), ((X(x1 - i) - 1, Y(y0 + i + cut)), (X(x1 - i) - 1, Y(y1 - i - cut) - 1)))]
    r(0, '#000000'); r(1, GLASS[2])
    # Rohy: krídlo mory zo strieborných oblúkov s kvapkou
    for cx, cy, sx, sy in ((x0, y0, 1, 1), (x0, y1, 1, -1)) if not half else ((x1, y0, -1, 1), (x1, y1, -1, -1)):
        P = lambda u, v: (X(cx + sx * u) - (sx < 0), Y(cy + sy * v) - (sy < 0))
        for pts, c in (([(3, 12), (4, 8), (8, 4), (12, 3)], '#a59db8'), ([(5, 12), (7, 9), (9, 7), (12, 5)], GLASS[3]), ([(3, 12), (6, 13), (8, 10), (7, 7)], '#7d7490'), ([(12, 3), (13, 6), (10, 8), (7, 7)], '#7d7490')): d.line([P(*p) for p in pts], fill=hx(c))
        for p in ((7, 7), (7.5, 7), (7, 7.5), (7.5, 7.5)): d.point(P(*p), fill=hx('#ff5cc0'))
# Stredný stĺp
stone(SPINE - 5, BOOK - 3, SPINE + 5, H); box(SPINE - 2, BOOK + 6, SPINE + 2, H - 9, BRICK[0])
im.paste(nebula(3 * S, (H - 17 - BOOK) * S, 90, GLASS[1:], 1.5), (X(SPINE - 1.5), Y(BOOK + 7)))
for y in range(BOOK + 30, H - 20, 44):
    for i in range(7): w = 3.5 - abs(i - 3); box(SPINE - w - 1, y + i - 1, SPINE + w + 1, y + i + 2, STONE[4 if i < 3 else 1])
    for i in range(7): w = 3.5 - abs(i - 3); box(SPINE - w, y + i, SPINE + w, y + i + 1, '#ff8ad2' if i < 2 else '#e0359c' if i < 5 else '#8a1460')

# ---------------------------------------------------------------- vitráž mory v štíte
def glasspoly(pts, c, lead=BRICK[0]):
    for s in (-1, 1): d.polygon([(X(W / 2 + s * x), Y(y)) for x, y in pts], fill=hx(c), outline=hx(lead))


fan = lambda c0, tips, cols: [glasspoly([c0, tips[i], tips[i + 1]], cols[i % len(cols)]) for i in range(len(tips) - 1)]
halo = Image.new('RGBA', im.size); hd = ImageDraw.Draw(halo)
for i in range(16, 0, -1): hd.ellipse((X(W / 2 - 58 * i / 16), Y(-22 - 21 * i / 16), X(W / 2 + 58 * i / 16), Y(-22 + 21 * i / 16)), fill=(120, 50, 230, 10 + (16 - i) * 5))
clip = np.array(sil) > 0; ha = np.array(halo); ha[~clip] = 0; im.alpha_composite(Image.fromarray(ha, 'RGBA')); d = ImageDraw.Draw(im)
up = [(4, -30), (14, -36), (28, -41), (44, -43), (54, -41), (50, -35), (43, -29), (33, -24), (20, -21), (4, -21)]
lo = [(4, -21), (17, -20), (25, -16), (23, -10), (17, -7), (13, -3), (9, -8), (4, -14)]
for pts in (up, lo):
    for s in (-1, 1):
        o = [(X(W / 2 + s * x), Y(y)) for x, y in pts]; d.line(o + [o[0]], fill=hx(BRICK[0]), width=7, joint='curve')
for pts in (up, lo):
    for s in (-1, 1): o = [(X(W / 2 + s * x), Y(y)) for x, y in pts]; d.line(o + [o[0]], fill=hx(STONE[2]), width=4, joint='curve')
fan((3, -26), up, [GLASS[4], GLASS[3], GLASS[5], GLASS[3], GLASS[2]]); fan((3, -20), lo, [GLASS[3], GLASS[2], GLASS[4]])
glasspoly([(26, -34), (34, -37), (37, -33), (30, -29)], '#ff6cc8'); glasspoly([(12, -15), (17, -16), (17, -11), (13, -11)], '#ff6cc8')
glasspoly([(0, -34), (3.5, -30), (3, -20), (0, -4)], GLASS[4], STONE[3]); glasspoly([(0, -40), (3, -37), (2.5, -33), (0, -31)], GLASS[5], STONE[3])
for s in (-1, 1): d.line([(X(W / 2 + s * a), Y(b)) for a, b in ((1.5, -39), (4, -43), (9, -45), (12, -43.5))], fill=hx(STONE[4]), width=2)
im.save(ECO + 'frame.png', optimize=True)

# ---------------------------------------------------------------- ikony záložiek 24x24 (12 bodov GUI)
def icon(name, fn):
    i = Image.new('RGBA', (24, 24)); fn(ImageDraw.Draw(i)); i.save(ELI + f'tab_{name}.png')


SV, SH, V, L, P = hx('#a9a3ba'), hx('#eeeaf6'), hx('#7f3cf0'), hx('#cda6ff'), hx('#ff5cc0')


def i_look(g):
    g.polygon([(3, 6), (12, 3), (21, 6), (20, 14), (16, 20), (12, 22), (8, 20), (4, 14)], fill=hx('#241a33'), outline=SV); g.line((12, 4, 12, 14), fill=SH)
    g.polygon([(5, 10), (10, 13), (6, 13)], fill=L); g.polygon([(19, 10), (14, 13), (18, 13)], fill=L); g.line((8, 19, 16, 19), fill=V)


def i_cane(g):
    g.line((3, 21, 14, 10), fill=hx('#2c2338'), width=3); g.line((3, 20, 13, 10), fill=SV); g.polygon([(12, 12), (13, 6), (21, 2), (18, 10)], fill=V, outline=L); g.line((14, 9, 19, 4), fill=SH)
    g.polygon([(11, 9), (5, 5), (5, 10)], fill=SV); g.polygon([(14, 13), (18, 19), (13, 18)], fill=SV)


def i_order(g):
    p = [(12 + 9.5 * math.sin(i * 2 * math.pi / 7), 12 - 9.5 * math.cos(i * 2 * math.pi / 7)) for i in range(7)]
    g.polygon(p, outline=SV); g.line([p[(i * 3) % 7] for i in range(8)], fill=V)
    for i, (x, y) in enumerate(p): g.rectangle((x - 1.5, y - 1.5, x + 1.5, y + 1.5), fill=P if i == 0 else L)


def i_world(g):
    g.ellipse((2, 2, 21, 21), fill=hx('#2a1460'), outline=SV); g.polygon([(5, 8), (10, 5), (13, 8), (9, 13), (6, 12)], fill=V); g.polygon([(13, 12), (18, 10), (19, 14), (14, 19)], fill=L)
    g.arc((7, 2, 16, 21), 0, 360, fill=hx('#6a5a92')); g.point((8, 6), fill=SH)


def i_name(g):
    g.polygon([(3, 7), (8, 12), (12, 4), (16, 12), (21, 7), (19, 18), (5, 18)], fill=V, outline=SH); g.rectangle((5, 19, 19, 21), fill=SV)
    for x, y in ((3, 6), (12, 3), (21, 6)): g.rectangle((x - 1, y - 1, x + 1, y + 1), fill=P)
    g.rectangle((11, 13, 13, 16), fill=P)



def i_press(g):
    """Noviny a mora, ktorá z nich vylieta."""
    g.polygon([(2, 9), (15, 6), (18, 19), (5, 22)], fill=hx('#d9cbd0'), outline=SH); g.line((5, 11, 14, 9), fill=hx('#241a33'), width=2)
    for y in (13, 15, 17, 19): g.line((6 + (y - 13) // 4, y + 1, 15 + (y - 13) // 4, y - 1), fill=SV)
    g.polygon([(16, 8), (22, 2), (22, 7), (19, 10)], fill=V, outline=L); g.polygon([(15, 8), (10, 1), (9, 5), (12, 9)], fill=V, outline=L); g.line((15, 6, 16, 11), fill=P)


for n, f in (('look', i_look), ('cane', i_cane), ('order', i_order), ('world', i_world), ('name', i_name), ('press', i_press)): icon(n, f)

def i_settlement(g):
    g.polygon([(3, 11), (12, 3), (21, 11)], fill=V, outline=SH); g.rectangle((5, 11, 19, 20), fill=hx('#8a7c8c'), outline=SV); g.rectangle((10, 14, 14, 20), fill=hx('#241a33')); g.rectangle((16, 13, 17, 15), fill=P)


def i_city(g):
    for x0, y0, x1, c in ((2, 9, 8, '#5a5064'), (9, 3, 15, '#8a7c8c'), (16, 7, 21, '#5a5064')):
        g.rectangle((x0, y0, x1, 20), fill=hx(c), outline=SV)
        for y in range(y0 + 3, 18, 4): g.point([(x0 + 2, y), (x0 + 4, y)], fill=L)
    g.line((12, 0, 12, 3), fill=P)


def i_state(g):
    g.line((5, 2, 5, 21), fill=SH, width=2); g.polygon([(7, 3), (20, 3), (17, 8), (20, 13), (7, 13)], fill=V, outline=SH); g.polygon([(9, 10), (10, 6), (12, 8), (14, 6), (15, 10)], fill=P); g.rectangle((2, 20, 9, 21), fill=SV)


for n, f in (('settlement', i_settlement), ('city', i_city), ('state', i_state)): icon(n, f)

# ---------------------------------------------------------------- stôl siedmich zhora (176 x 150 bodov GUI)
TW, TH = 176 * S, 150 * S; t = nebula(TW, TH, 120, PAGE[:4], .9); g = ImageDraw.Draw(t); cx, cy = TW / 2, TH / 2 + 6
hep = lambda r, k=0: [(cx + r * 1.08 * math.sin((i + k) * 2 * math.pi / 7), cy - r * math.cos((i + k) * 2 * math.pi / 7)) for i in range(7)]
for r, c in ((112, BRICK[0]), (108, STONE[1]), (105, STONE[2]), (102, BRICK[3]), (99, BRICK[2])): g.polygon(hep(r), fill=hx(c))
for r in (92, 91, 90, 89, 88): g.polygon(hep(r), outline=hx(GLASS[4 if r in (90, 91) else 2]))
g.polygon(hep(76), fill=hx(BRICK[1]), outline=hx(STONE[1])); im2 = nebula(TW, TH, 130, GLASS[:4], 1.0); m = Image.new('L', t.size); ImageDraw.Draw(m).polygon(hep(72), fill=255); t.paste(im2, (0, 0), m); g = ImageDraw.Draw(t)
star = hep(68); g.line([star[(i * 3) % 7] for i in range(8)], fill=hx(STONE[2]), width=2); g.line([star[(i * 2) % 7] for i in range(8)], fill=hx(GLASS[4]))
for i in range(12, 0, -1): g.ellipse((cx - i, cy - i, cx + i, cy + i), fill=hx(mixc := ('#ff5cc0' if i < 4 else GLASS[5] if i < 8 else GLASS[3])))
t.save(ELI + 'table.png', optimize=True)

# ---------------------------------------------------------------- pozadie postavy: zakladateľov obrázok siene, zmenšený na body GUI
if len(sys.argv) > 1:
    r = Image.open(sys.argv[1]).convert('RGB').crop((568, 10, 1102, 532)).resize((176 * S, 172 * S), Image.LANCZOS)
    r = ImageEnhance.Brightness(r.quantize(64, dither=0).convert('RGB')).enhance(.72); r.save(ELI + 'stage.png', optimize=True)

# ---------------------------------------------------------------- hmyz okolo okna (polovice z častíc kŕdľa)
import shutil
for i, n in enumerate(('moth_1', 'butterfly_0', 'moth_2', 'butterfly_4')): shutil.copyfile(f'elite/src/main/resources/assets/realms_elite/textures/particle/swarm_{n}.png', ECO + f'wing_{i}.png')
