"""Tvarované prvky budovy CB (vlastné bloky modu cb_*): stĺpy, rímsy, okná, hodiny, trezorové dvere, lustre, nábytok."""
import math
from PIL import Image, ImageDraw
from kit import *

Q, QL, QP, QB = "marble", "marble_shade", "minecraft:block/quartz_pillar", "minecraft:block/quartz_bricks"
CAL, AND, DEEP = "minecraft:block/calcite", "minecraft:block/polished_andesite", "minecraft:block/deepslate_tiles"
SPR, DOK = "minecraft:block/spruce_planks", "minecraft:block/dark_oak_planks"

FONT = {"C": "01110 10001 10000 10000 10000 10001 01110", "E": "11111 10000 10000 11110 10000 10000 11111", "N": "10001 11001 11101 10111 10011 10001 10001",
        "T": "11111 00100 00100 00100 00100 00100 00100", "R": "11110 10001 10001 11110 10100 10010 10001", "A": "01110 10001 10001 11111 10001 10001 10001",
        "L": "10000 10000 10000 10000 10000 10000 11111", "B": "11110 10001 10001 11110 10001 10001 11110", "K": "10001 10010 10100 11000 10100 10010 10001", " ": "000 000 000 000 000 000 000"}


def text_img(t, s=2):
    """Nápis z pixelového písma; Á má dĺžeň."""
    w = sum(len(FONT["A" if c == "Á" else c].split()[0]) + 1 for c in t) - 1
    im = Image.new("L", (w * s, 9 * s))
    d, x = ImageDraw.Draw(im), 0
    for c in t:
        g = FONT["A" if c == "Á" else c].split()
        for y, r in enumerate(g):
            for i, v in enumerate(r):
                if v == "1": d.rectangle([(x + i) * s, (y + 2) * s, (x + i) * s + s - 1, (y + 2) * s + s - 1], fill=255)
        if c == "Á": d.rectangle([(x + 2) * s, 1, (x + 4) * s - 1, s], fill=255)
        x += len(g[0]) + 1
    return im


def with_role(name):
    """Prvok má v hre funkciu; vnorený prvok inej roly (vrecko v regáli) ju prevezme."""
    def deco(fn):
        def wrapped(*a, **k):
            import kit
            with role(kit._role or name): fn(*a, **k)
        return wrapped
    return deco


# ---------------------------------------------------------------- architektúra
def column(x, z, y0, y1, r=6, gold=True):
    """Kanelovaný stĺp s pätkou, prstencami a hlavicou s listami a volútami. y0..y1 vrátane."""
    f = Frame(x, y0, z)
    H = (y1 - y0 + 1) * 16
    f.box(-1, 0, -1, 17, 3, 17, Q)
    f.oct(8, 8, r + 2.5, 3, 6, Q)
    f.oct(8, 8, r + 1, 6, 8, QL)
    f.oct(8, 8, r + 1.5, 8, 10, Q)
    f.oct(8, 8, r + .5, 10, H * .36, QP)
    f.oct(8, 8, r, H * .36, H - 17, QP)
    f.oct(8, 8, r + 1, H - 19, H - 17, "gold" if gold else Q)
    f.oct(8, 8, r + .5, H - 17, H - 11, Q)
    f.oct(8, 8, r + 1.5, H - 11, H - 6, Q)
    f.oct(8, 8, r + 2.5, H - 6, H - 3, QL)
    f.box(-2, H - 3, -2, 18, H, 18, Q)
    for a, b in ((8, 0), (8, 16), (0, 8), (16, 8)):      # akantové listy
        w = (2, 1) if a == 8 else (1, 2)
        f.box(a - w[0], H - 17, b - w[1], a + w[0], H - 9, b + w[1], QL)
        f.box(a - w[0] - .5, H - 10, b - w[1] - .7, a + w[0] + .5, H - 8, b + w[1] + .7, Q)
    for a in (-.5, 13.5):                               # volúty
        for b in (-.5, 13.5):
            f.box(a, H - 8, b, a + 3, H - 3, b + 3, "gold" if gold else Q)


def cornice(f, x0, x1, y, depth=12, dent=True, ends=(True, True), tex=Q, scale=1.0, gold=True):
    """Profilovaná rímsa pred stenou: f = blok steny (predná hrana z=16), x0..x1 v pixeloch, y = spodok, výška 16."""
    prof = ((0, 3, .2, QL), (3, 5, .32, tex), (5, 9, .42, tex), (9, 13, .85, tex), (13, 16, 1.0, QL))
    for a, b, k, t in prof:
        d = max(1, round(depth * k))
        f.box(x0 - (d if ends[0] else 0), y + a * scale, 15, x1 + (d if ends[1] else 0), y + b * scale, 16 + d, t)
    if gold: f.box(x0 - (3 if ends[0] else 0), y + 3 * scale - 1, 15, x1 + (3 if ends[1] else 0), y + 3 * scale, 16 + 3.2, "gold")
    if dent:
        d = depth * .42
        n = int((x1 - x0) // 8)
        off = ((x1 - x0) - n * 8) / 2
        for i in range(n):
            f.box(x0 + off + i * 8 + 2, y + 5 * scale, 16 + d, x0 + off + i * 8 + 6, y + 9 * scale - .01, 16 + d + 3, QL)


def pilaster(f, h, w=12, d=4, gold=True):
    """Pilaster na stene: f = spodný blok pred stenou otočený von (stena je na z<0)."""
    H = h * 16
    a, b = 8 - w / 2, 8 + w / 2
    f.box(a - 2, 0, 0, b + 2, 8, d + 3, Q)
    f.box(a - 1, 8, 0, b + 1, 11, d + 1.5, QL)
    f.box(a, 11, 0, b, H - 12, d, QP)
    f.box(a + 2, 16, d, a + 3, H - 16, d + .8, Q)
    f.box(b - 3, 16, d, b - 2, H - 16, d + .8, Q)
    f.box(a - .5, H - 14, 0, b + .5, H - 12, d + 1, "gold" if gold else Q)
    f.box(a - 1, H - 12, 0, b + 1, H - 5, d + 1.5, QL)
    f.box(a - 2, H - 5, 0, b + 2, H, d + 3, Q)
    for v in (a - 1.5, b - 2.5): f.box(v, H - 9, d, v + 4, H - 5, d + 3.5, "gold" if gold else Q)


def window(f, w, h, arch=False, hood="flat", box=False, warm=False, wood=SPR, door=0):
    """Okno w×h blokov v stene (f = ľavý dolný blok otvoru): drevený rám, priečky, kamenné ostenie, parapet, nadokenník.
    door = výška otvoreného stredného krídla v px (prechod na balkón)."""
    for dx in range(w):
        for dy in range(h): f.put(dx, dy, 0, AIR)
    W, H = w * 16, h * 16
    glass = "glass_warm" if warm else "glass"
    if door:
        for a, b, lo in ((0, W / 3, 0), (W / 3, W * 2 / 3, door), (W * 2 / 3, W, 0)): f.box(a, lo, 7, b, H, 8, glass)
    else: f.box(0, 0, 7, W, H, 8, glass)
    # rám a priečky
    for a, b in ((0, 3), (W - 3, W)): f.box(a, 0, 4, b, H, 11, wood)
    for a, b in ((3, W / 3), (W * 2 / 3, W - 3)) if door else ((3, W - 3),): f.box(a, 0, 4, b, 3, 11, wood)
    f.box(3, H - 3, 4, W - 3, H, 11, wood)
    cols = 2 if w <= 2 else 3
    for i in range(1, cols):
        c = W * i / cols
        o = (-1.5 if c < W / 2 else 1.5) if door else 0      # stĺpik mimo prechodu
        f.box(c + o - 1.5, 3, 5, c + o + 1.5, H - 3, 10, wood)
    rows = max(2, round(h * 16 / 14))
    for i in range(1, rows):
        c = H * i / rows
        t = 1.5 if i == rows - 1 else .75
        for a, b in ((3, W / 3), (W * 2 / 3, W - 3)) if door and c - t < door else ((3, W - 3),): f.box(a, c - t, 6, b, c + t, 9, wood)
    if door: f.box(W / 3, door, 5, W * 2 / 3, door + 3, 10, wood)
    # kamenné ostenie
    for a, b in ((-5, 0), (W, W + 5)):
        f.box(a, 0, 15, b, H, 18, Q)
        f.box(a - 1, 0, 15, b + 1, 5, 19, QL)
        for k in range(1, h, 2): f.box(a - 1.5, k * 16 - 3, 15, b + 1.5, k * 16 + 3, 18.7, QL)
    f.box(-8, -5, 15, W + 8, 0, 22, Q)
    f.box(-6, -7, 15, W + 6, -5, 19, QL)
    for a in (-4, W - 1): f.box(a, -12, 15, a + 5, -7, 20, Q)
    f.box(-5, H, 15, W + 5, H + 4, 18, Q)
    c = W / 2
    if arch:
        R = W / 2 - 3
        for i in range(int(W / 2 / 2)):                  # oblúk v otvore
            x = i * 2
            t = math.sqrt(max(0, 1 - ((W / 2 - x - 1) / (W / 2)) ** 2)) * W / 2 * .8
            y = H - W / 2 * .8 + t
            if y < H - .5:
                for a, b in ((x, x + 2), (W - x - 2, W - x)): f.box(a, round(y), 3, b, H, 16, Q)
    if hood == "flat":
        f.box(-8, H + 4, 15, W + 8, H + 7, 22, Q)
        f.box(-7, H + 7, 15, W + 7, H + 9, 20, QL)
    elif hood == "gable":
        f.box(-9, H + 4, 15, W + 9, H + 7, 23, Q)
        n = int((W + 18) / 2 / 5)
        for i in range(n):
            f.box(-9 + i * 5, H + 7 + i * 2, 15, W + 9 - i * 5, H + 9 + i * 2, 22, Q)
        f.box(c - 3, H + 7, 22, c + 3, H + 13, 23.5, "gold")
    elif hood == "arch":
        n = 6
        for i in range(n):
            a = (W / 2 + 8) * math.sqrt(1 - (i / n) ** 2)
            f.box(c - a, H + 4 + i * 2, 15, c + a, H + 6 + i * 2, 21, Q)
        f.box(c - 4, H + 5, 21, c + 4, H + 13, 22, QL)
        f.box(c - 2, H + 7, 22, c + 2, H + 11, 23, "gold")
    f.box(c - 3, H - 4 if not arch else H - 2, 15, c + 3, H + 6, 23 if hood == "flat" else 19, QL)
    # vnútorné obloženie
    for a, b in ((-3, 0), (W, W + 3)): f.box(a, -2, -2, b, H + 3, 0, DOK)
    f.box(0, H, -2, W, H + 3, 0, DOK)
    f.box(-4, -3, -4, W + 4, 0, 0, DOK)
    if box: flower_box(f.at(0, 0, 1), W)


def flower_box(f, W, y=0):
    f.box(1, y, 1, W - 1, y + 6, 9, DOK)
    f.box(0, y + 5, 0, W, y + 7, 10, SPR)
    r = random.Random(f.x * 31 + f.z * 7 + f.y)
    for i in range(int(W / 3)):
        x = 1 + i * 3 + r.random()
        h = r.randint(2, 5)
        f.box(x, y + 6, 2 + r.randint(0, 2), x + 3, y + 7 + h, 8 + r.randint(0, 2), r.choice(("leaf", "leaf_dark")))
        if r.random() < .75:
            z = r.randint(3, 7)
            f.box(x + .5, y + 7 + h, z, x + 2.5, y + 9 + h, z + 2, r.choice(("bloom_red", "bloom_white", "bloom_blue")))
        if r.random() < .5: f.box(x, y - r.randint(1, 5), 9.2, x + 2, y + 7, 11, "leaf")


def balustrade(f, L, y=0, post=True, tex=Q):
    """Kamenné zábradlie dlhé L pixelov, výška 15."""
    f.box(0, y, 4, L, y + 3, 12, tex)
    f.box(0, y + 12, 3, L, y + 15, 13, tex)
    n = max(1, round(L / 6))
    for i in range(n):
        c = (i + .5) * L / n
        for a, b, r in ((3, 4, 2), (4, 8, 1.75), (8, 10, 1), (10, 12, 1.75)): f.box(c - r, y + a, 8 - r, c + r, y + b, 8 + r, QL)


def pedestal(f, y=0, ball=True, h=16):
    f.box(1, y, 1, 15, y + 3, 15, Q)
    f.box(2, y + 3, 2, 14, y + h - 2, 14, QL)
    f.box(4, y + 5, 13, 12, y + h - 4, 14.6, Q)
    f.box(1, y + h - 2, 1, 15, y + h + 1, 15, Q)
    if ball:
        f.oct(8, 8, 2, y + h + 1, y + h + 3, Q)
        f.oct(8, 8, 4, y + h + 4, y + h + 8, "gold")
        f.oct(8, 8, 2.5, y + h + 3, y + h + 9, "gold")
        f.box(7, y + h + 9, 7, 9, y + h + 12, 9, "gold")


def lantern_box(f, cx, y, cz, s=1.0):
    """Mosadzný lampáš so žiariacim sklom."""
    a = 4 * s
    f.box(cx - a, y, cz - a, cx + a, y + 1.5 * s, cz + a, "gold_dark")
    f.box(cx - a + 1, y + 1.5 * s, cz - a + 1, cx + a - 1, y + 9 * s, cz + a - 1, "glow", 15)
    for i in (-1, 1):
        for j in (-1, 1): f.box(cx + i * (a - .6) - .6, y + 1.5 * s, cz + j * (a - .6) - .6, cx + i * (a - .6) + .6, y + 9 * s, cz + j * (a - .6) + .6, "gold_dark")
    f.box(cx - a - 1, y + 9 * s, cz - a - 1, cx + a + 1, y + 10.5 * s, cz + a + 1, "gold")
    f.box(cx - a + 1, y + 10.5 * s, cz - a + 1, cx + a - 1, y + 12.5 * s, cz + a - 1, "gold_dark")
    f.box(cx - 1, y + 12.5 * s, cz - 1, cx + 1, y + 14.5 * s, cz + 1, "gold")


def hanging_lamp(f, chain):
    """Visiaci lampáš: f = blok lampáša, reťaz nahor o `chain` pixelov."""
    lantern_box(f, 8, 0, 8, 1.1)
    f.box(7.4, 15, 7.4, 8.6, 16 + chain, 8.6, "gold_dark")
    light(*f.cell(0, 0, 0), 15)


def wall_lamp(f):
    """Nástenná lampa: f = blok pred stenou."""
    f.box(6, 2, 0, 10, 13, 1.5, "gold_dark")
    f.box(7, 10, 1, 9, 12, 9, "gold")
    f.box(5, 6, 0, 11, 9, 2.2, "gold")
    lantern_box(f, 8, -5, 8, .95)
    light(*f.cell(0, 0, 0), 14)


def lamp_post(x, y, z):
    f = Frame(x, y, z)
    f.box(3, 0, 3, 13, 3, 13, AND)
    f.oct(8, 8, 3.5, 3, 7, "iron")
    f.oct(8, 8, 1.6, 7, 40, "iron_dark")
    f.oct(8, 8, 2.6, 22, 24, "gold")
    f.oct(8, 8, 2.6, 38, 40, "gold")
    f.box(0, 40, 7, 16, 42, 9, "iron_dark")
    lantern_box(f, 8, 42, 8, 1.25)
    for a in (0, 14): f.box(a, 38, 7, a + 2, 45, 9, "iron_dark")
    light(x, y + 2, z, 15)


def flag(x, y, z, L=60, h=26, em=None):
    """Zástava vo vetre z malých kvádrov (referencia 2) na mosadznej žrdi s guľou."""
    f = Frame(x, y, z)
    f.oct(8, 8, 1.4, 0, 46, "iron_dark")
    f.oct(8, 8, 2.8, 46, 50, "gold")
    f.box(7.4, 50, 7.4, 8.6, 54, 8.6, "gold")
    for i in range(0, L, 4):
        t = i / L
        dz = round(5 * math.sin(i / 7.5) * (.35 + t))
        dy = round(3 * math.sin(i / 11 + 1) * t)
        hh = h * (1 - .25 * t)
        top = 44 + dy
        cut = max(0, (t - .72) * hh * 1.3)               # vykrojený koniec
        z0 = 7 + dz
        X = 10 + i
        mid = top - hh / 2
        for a, b, c in ((top - 3, top, "gold"), (mid + cut, top - 3, "blue"), (top - hh + 3, mid - cut, "blue" if i % 8 else "velvet"), (top - hh, top - hh + 3, "gold")):
            if b - a > .5: f.box(X, a, z0, X + 4, b, z0 + 2, c)
        if 12 <= i <= 24: f.box(X, mid - 3, z0 - .4, X + 4, mid + 3, z0 + 2.4, "gold_lit")


def circle_img(S, r0, r1):
    im = Image.new("L", (S, S))
    p = im.load()
    c = (S - 1) / 2
    for y in range(S):
        for x in range(S):
            if r0 <= math.hypot(x - c, y - c) < r1: p[x, y] = 255
    return im


def clock(f, S=80):
    """Vežové hodiny 5×5 blokov: f = stredný blok steny, ciferník vystupuje. Ručičky kreslí hra podľa herného času."""
    x0, top = 8 - S / 2, 8 + S / 2
    R = S / 2
    f.relief(circle_img(S, 0, R - 5), x0, top, 16, 17.5, "marble", 11)
    f.relief(circle_img(S, R - 6, R), x0, top, 15, 21, "gold")
    f.relief(circle_img(S, R - 4, R - 2), x0, top, 21, 22, "gold_dark")
    f.relief(circle_img(S, R * .40, R * .40 + 2), x0, top, 17.5, 18.2, "gold")
    f.relief(circle_img(S, 0, R * .22), x0, top, 17.5, 18.2, "blue")
    im = Image.new("L", (S, S))
    d = ImageDraw.Draw(im)
    for h in range(12):
        a = math.radians(h * 30)
        long = h % 3 == 0
        for k in ((-2.4, 2.4) if long else (0,)):
            p = [(S / 2 - .5 + math.sin(a) * r + math.cos(a) * k, S / 2 - .5 - math.cos(a) * r + math.sin(a) * k) for r in (R * (.52 if long else .6), R - 9)]
            d.line(p, fill=255, width=2 if long else 3)
    f.relief(im, x0, top, 17.5, 19, "ink")
    f.oct(8, 8, 3, 5, 11, "gold")
    f.box(5.5, 5.5, 18, 10.5, 10.5, 19.2, "gold")
    anchor(f, "clock", 8, 8, 19.2)


def coin_img(S):
    """Znak € v kruhu S pixelov."""
    im = Image.new("L", (S, S))
    d = ImageDraw.Draw(im)
    k = S / 30
    d.arc([7 * k, 5 * k, 25 * k, 25 * k], 50, 310, fill=255, width=max(2, round(3 * k)))
    d.rectangle([4 * k, 12 * k, 17 * k, 13.5 * k], fill=255)
    d.rectangle([4 * k, 16 * k, 16 * k, 17.5 * k], fill=255)
    return im


def glyph(im):
    """Znak sa nesmie zrkadlovo obrátiť ani v zrkadlenej polovici budovy."""
    import kit
    return im.transpose(Image.FLIP_LEFT_RIGHT) if kit._mirror else im


EURO = "000111110 001111111 011000011 110000000 111111100 110000000 111111000 110000000 011000011 001111111 000111110"


def euro_img(k=1):
    """Čitateľný malý znak € (9×11 px × k)."""
    im = Image.new("L", (9 * k, 11 * k))
    d = ImageDraw.Draw(im)
    for y, r in enumerate(EURO.split()):
        for x, v in enumerate(r):
            if v == "1": d.rectangle([x * k, y * k, x * k + k - 1, y * k + k - 1], fill=255)
    return im


def big_coin(f, S, ytop, z, x=None):
    x0 = 8 - S / 2 if x is None else x
    f.relief(circle_img(S, 0, S / 2), x0, ytop, z, z + 4, "gold_dark")
    f.relief(circle_img(S, S / 2 - 3, S / 2), x0, ytop, z + 4, z + 6, "gold")
    if S < 22:
        f.relief(glyph(euro_img()), x0 + S / 2 - 4.5, ytop - S / 2 + 5.5, z + 4, z + 6.5, "gold_lit")
    else: f.relief(glyph(coin_img(S)), x0, ytop, z + 4, z + 6.5, "gold_lit")


def scroll_img(W, H):
    """Akantová úponka: špirály, listy a plody, ktoré sa smerom doprava zmenšujú (do štítu)."""
    im = Image.new("L", (W, H))
    d = ImageDraw.Draw(im)
    x, r, side = 0, H * .40, 1
    base = H - 1
    while r > 4 and x + 2 * r < W:
        cx, cy = x + r, base - r
        pts = []
        for i in range(60):
            t = i / 59
            a = math.pi * (1 + 3.3 * t) * side
            rr = r * (1 - .86 * t)
            pts.append((cx + math.cos(a) * rr, cy - math.sin(a) * rr))
        d.line(pts, fill=255, width=3 if r > 9 else 2, joint="curve")
        q = r * .28
        d.ellipse([cx - q, cy - q, cx + q, cy + q], fill=255)
        for k in (0, 1, 2):                                # listy pri obvode
            a = math.pi * (.30 + .22 * k)
            px, py = cx + math.cos(a) * r, cy - math.sin(a) * r
            s = r * .30
            if py - s > 0: d.ellipse([px - s * .6, py - s, px + s * .6, py + s * .5], fill=255)
        x += 2 * r - 2
        r *= .74
        side = -side
    d.line([(0, base), (x + 6, base)], fill=255, width=2)
    return im


def tympanum(f, half, rise):
    """Reliéf štítu: f = stredový blok zadnej steny štítu, half/rise v pixeloch."""
    big_coin(f, 46, 56, 16)
    # vavrínový veniec okolo mince
    im = Image.new("L", (80, 80))
    d = ImageDraw.Draw(im)
    for sd in (1, -1):
        for i in range(10):
            a = math.radians(262 - i * 16)
            for rr, q in ((27.5, 3), (32, 3.4)):
                cx, cy = 40 + sd * math.cos(a + (.12 if rr > 30 else 0)) * rr, 40 - math.sin(a + (.12 if rr > 30 else 0)) * rr
                d.ellipse([cx - q * .7, cy - q, cx + q * .7, cy + q], fill=255)
    f.relief(im, 8 - 40, 73, 16, 19, Q)
    im = scroll_img(int(half - 62), 36)
    f.relief(im, 8 + 44, 36, 16, 19, Q)
    f.relief(im.transpose(Image.FLIP_LEFT_RIGHT), 8 - 44 - im.size[0], 36, 16, 19, Q)


def rake(f, half, step_x=8, step_y=4, y=0, tex=Q):
    """Šikmá rímsa štítu: tri stupňovité vrstvy (vonkajšia najviac vpredu) v krokoch 8×4 px."""
    n = int(half // step_x)
    for i in range(n):
        x = half - (i + 1) * step_x
        t = y + i * step_y
        for sx in (1, -1):
            a, b = (8 + x, 8 + x + step_x) if sx > 0 else (8 - x - step_x, 8 - x)
            f.box(a, t + 6, 0, b, t + 13, 28, tex)          # koruna
            f.box(a, t + 13, 0, b, t + 16, 31, QL)
            f.box(a, t + 1, 0, b, t + 6, 22, QL)
            if i % 1 == 0: f.box(a + 2, t - 2, 0, b - 2, t + 1, 20, Q)   # zuborez
    top = y + n * step_y
    f.box(-4, top + 6, 0, 20, top + 16, 28, tex)


# ---------------------------------------------------------------- trezor a poklad
def vault_frame(f, S=88):
    """Rám kruhového trezora: f = stredný blok steny (5 × 5 buniek je otvor), prah, obloženie a pánty. Kotúč je pohyblivý (vault_disc)."""
    x0, top, R = 8 - S / 2, 8 + S / 2, S / 2
    c = lambda a, b: circle_img(S, a, b)
    with role("door"):
        im = circle_img(80, 0, 37.5).point(lambda v: 255 - v)
        f.relief(im, -32, 48, 0, 16, "minecraft:block/tuff_bricks")
        f.relief(circle_img(80, 35.5, 37.5), -32, 48, 0, 15, "iron_dark")
        f.box(-12, -32, 0, 28, -24, 16, "iron_dark")          # prah
        f.box(-10, -24, 1, 26, -23.5, 15, "steel")
        for dx in range(-2, 3):
            for dy in range(-2, 3): ghosts.setdefault(f.cell(dx, dy, 0), "door")
        anchor(f, "door", 8, 46, 8)
    with role("vault"):
        f.relief(c(R - 7, R), x0, top, 16, 21, "iron_dark")
        f.relief(c(R - 4, R - 2), x0, top, 21, 22, "gold")
        for i in range(24):
            a = math.radians(i * 15)
            x, y = 8 + math.cos(a) * (R - 5.5), 8 + math.sin(a) * (R - 5.5)
            f.box(x - 1, y - 1, 21, x + 1, y + 1, 22.4, "steel")
        for yy in (-22, 22):                                  # pánty
            f.box(8 - R - 4, 8 + yy - 3, 16, 8 - R + 7, 8 + yy + 3, 22.6, "steel")
            f.box(8 - R - 5, 8 + yy - 5, 16, 8 - R - 1, 8 + yy + 5, 20, "iron")
            f.box(8 - R - 4, 8 + yy - 1, 20, 8 - R - 2, 8 + yy + 1, 20.6, "gold")
    # koľajnica za stenou, po ktorej sa kotúč odvalí
    f.box(-120, -32, -11, 32, -29.5, -4, "iron")
    f.box(-120, -29.5, -11, 32, -29, -10, "gold_dark")
    f.box(-120, -29.5, -5, 32, -29, -4, "gold_dark")


def vault_disc():
    """Kotúč trezora (polomer 36 px) so závorami a kolesom z oboch strán; hra ho odvalí."""
    f, S, R = Frame(0, 0, 0), 72, 36
    c = lambda a, b: circle_img(S, a, b)
    with loose("vault_disc", 1.5):
        f.relief(c(0, R), 8 - R, 8 + R, 5, 11, "steel")
        for z0, z1, d in ((11, 13, 1), (3, 5, -1)):
            f.relief(c(R - 6, R - 2), 8 - R, 8 + R, z0, z1, "iron")
            f.relief(c(R * .58, R * .58 + 2), 8 - R, 8 + R, *((11, 12.5) if d > 0 else (3.5, 5)), "gold")
            f.relief(c(0, R * .36), 8 - R, 8 + R, *((11, 14) if d > 0 else (2, 5)), "iron")
            for i in range(12):                               # závory
                a = math.radians(i * 30 + 15)
                x, y = 8 + math.cos(a) * (R - 8), 8 + math.sin(a) * (R - 8)
                f.box(x - 2.5, y - 2.5, *((11,) if d > 0 else (1.5,)), x + 2.5, y + 2.5, 14.5 if d > 0 else 5, "gold_dark")
            z = (15, 17) if d > 0 else (-1, 1)
            for k in range(4): f.box(8 - 17, 8 - 1.3, z[0], 8 + 17, 8 + 1.3, z[1], "gold", 0, ("z", 45 * k, (8, 8, 8)))
            f.relief(circle_img(28, 11, 14), 8 - 14, 22, z[0] - .4, z[1] + .4, "gold")
            f.box(5, 5, 8 if d > 0 else z[0] - 1, 11, 11, z[1] + 1 if d > 0 else 8, "gold_lit")


def clock_hands():
    """Ručičky ciferníka s polomerom 40 px: ukazujú hore, otáčajú sa okolo (8, 8)."""
    f = Frame(0, 0, 0)
    with loose("clock_hour", 1.6):
        f.box(6, 2, 7.4, 10, 23, 8.8, "blue_dark")
        f.box(4.5, 21, 7.4, 11.5, 24, 8.8, "blue_dark")
        f.box(6.5, 24, 7.4, 9.5, 28, 8.8, "blue_dark")
    with loose("clock_minute", 1.6):
        f.box(6.7, 0, 8.8, 9.3, 34, 10, "blue_dark")
        f.box(5.4, 28, 8.8, 10.6, 30, 10, "gold_dark")
        f.box(5.5, 5.5, 9, 10.5, 10.5, 11.5, "gold")


@with_role("gold")
def gold_bars(f, nx=2, rows=3, x=1, z=2, y=0):
    """Úhľadný stoh zlatých tehličiek."""
    for r in range(rows):
        for i in range(nx):
            if r % 2 == 0:
                w = 14 / nx
                a = x + i * w
                f.box(a + .3, y + r * 3, z, a + w - .3, y + r * 3 + 2.7, z + 12, ("gold", "gold_lit")[(i + r) % 2])
            else:
                w = 12 / nx
                a = z + i * w
                f.box(x + .5, y + r * 3, a + .3, x + 13.5, y + r * 3 + 2.7, a + w - .3, ("gold_lit", "gold")[(i + r) % 2])


@with_role("gold")
def coins(f, n=6, seed=0, y=0, a=1, b=15):
    """Komínky a rozsypané mince."""
    r = random.Random(seed)
    for _ in range(n):
        x, z, h = r.uniform(a, b - 4), r.uniform(a, b - 4), r.choice((1, 1, 2, 3, 5, 7))
        f.box(x, y, z, x + 3.5, y + h, z + 3.5, r.choice(("gold", "gold_lit", "gold_dark")))


@with_role("gold")
def money_sack(f, cx, cz, y=0, s=1.0):
    f.oct(cx, cz, 5 * s, y, y + 6 * s, "leather")
    f.oct(cx, cz, 4 * s, y + 6 * s, y + 8 * s, "leather")
    f.oct(cx, cz, 2 * s, y + 8 * s, y + 9 * s, "gold_dark")
    f.oct(cx, cz, 3 * s, y + 9 * s, y + 11 * s, "leather")
    f.box(cx - 1.5 * s, y + 2 * s, cz + 5 * s, cx + 1.5 * s, y + 5 * s, cz + 5 * s + .5, "gold")


@with_role("box")
def deposit_boxes(f, w, h):
    """Stena bezpečnostných schránok w×h blokov (f = blok pred stenou)."""
    f.box(0, 0, 0, w * 16, h * 16, 3, "iron_dark")
    for i in range(w * 2):
        for j in range(h * 3):
            x, y = i * 8, j * 5.33
            f.box(x + .7, y + .6, 3, x + 7.3, y + 4.8, 4.2, "steel" if (i * 7 + j * 3) % 5 else "iron")
            f.box(x + 5, y + 2, 4.2, x + 6.4, y + 3.4, 5, "gold")
            f.box(x + 1.6, y + 2.2, 4.2, x + 3.8, y + 3.4, 4.5, "paper")


# ---------------------------------------------------------------- zariadenie sály
def teller(f, n):
    """Prepážka CB dlhá n blokov: pult s kazetami, mramorová doska a sklo v štíhlom mosadznom ráme s okienkami.

    Celá končí rovno na výške 48 px, aby sa tabuľa nad ňou nikdy neprekrývala s rámom."""
    W = n * 16
    f.box(0, 0, 3, W, 2, 14, "marble_dark")
    f.box(0, 2, 4, W, 15, 12.6, DOK)
    f.box(0, 2, 12.6, W, 3.6, 13.8, SPR)
    f.box(0, 13.2, 12.6, W, 14, 13.8, SPR)
    for i in range(n + 1):                                # lizény medzi kazetami
        x = min(W - 1.4, max(1.4, i * 16))
        f.box(x - 1.4, 3.6, 12.6, x + 1.4, 13.2, 14.2, SPR)
        f.box(x - .6, 5, 14.2, x + .6, 12, 14.6, "gold_dark")
    for i in range(n):
        f.box(i * 16 + 2.6, 4.8, 12.6, i * 16 + 13.4, 12, 13.2, "wood_light")
        f.box(i * 16 + 4, 6, 13.2, i * 16 + 12, 10.8, 13.8, SPR)
    f.box(-.6, 14, 1.4, W + .6, 15, 15.4, "gold_dark")
    f.box(-1, 15, 1, W + 1, 17, 16, "marble")
    f.box(-.4, 17, 1.8, W + .4, 18, 15.2, "marble")
    # rám: stĺpiky len medzi blokmi, jeden trám hore
    for i in range(n + 1):
        x = min(W - 1, max(1, i * 16))
        f.box(x - 1, 18, 6.4, x + 1, 43, 8.6, "gold")
        f.box(x - 1.5, 18, 5.9, x + 1.5, 20, 9.1, "gold_dark")
    f.box(0, 43, 5.6, W, 47, 9.4, SPR)
    f.box(-.5, 42.4, 5.2, W + .5, 43.4, 9.8, "gold_dark")
    f.box(-.5, 47, 5.2, W + .5, 48, 9.8, "gold")
    for i in range(n):
        x = i * 16
        a, b = 1, 15
        win = i % 2 == (0 if n % 2 else 1) if n > 1 else True
        if win:                                           # okienko: otvor dole, sklo nad ním
            for u, v in ((a, 3), (13, b)): f.box(x + u, 18, 7.2, x + v, 30, 7.8, "glass")
            f.box(x + a, 31, 7.2, x + b, 42.4, 7.8, "glass")
            f.box(x + 3, 18, 6.8, x + 4, 30, 8.2, "gold_dark")
            f.box(x + 12, 18, 6.8, x + 13, 30, 8.2, "gold_dark")
            f.box(x + a, 30, 6.6, x + b, 31, 8.4, "gold")
            f.box(x + 4, 28.6, 6.9, x + 5.4, 30, 8.1, "gold_dark")
            f.box(x + 10.6, 28.6, 6.9, x + 12, 30, 8.1, "gold_dark")
            f.box(x + 4.6, 18, 9.6, x + 11.4, 18.5, 14.4, "leather")            # podložka na peniaze
            f.box(x + 5.2, 18.5, 10.2, x + 8.4, 19, 13.6, "note")
            f.oct(x + 10, 11.6, 1, 18.5, 20.1, "gold_lit")
        else:
            f.box(x + a, 18, 7.2, x + b, 42.4, 7.8, "glass")
            desk_lamp(f, x + 8, 18, 12)


def teller_sign(f, n, r):
    """Tabuľa stojí priamo na tráme prepážky; nápis (služba okienka) kreslí hra v jazyku hráča."""
    c = n * 8
    f.box(c - 30, 48, 5, c + 30, 49.4, 10, "gold_dark")
    f.box(c - 28, 49.4, 5.4, c + 28, 60, 9.6, "blue_dark")
    for x in (c - 30, c + 28): f.box(x, 49.4, 5, x + 2, 60, 10, "gold")
    f.box(c - 31, 60, 4.6, c + 31, 61.6, 10.4, "gold")
    anchor(f, r, c, 54.8, 9.6, 52, 6)


def desk_lamp(f, cx, y, cz):
    """Bankárska lampa so zeleným sklom."""
    f.box(cx - 2.5, y, cz - 2, cx + 2.5, y + 1, cz + 2, "gold_dark")
    f.box(cx - .5, y + 1, cz - .5, cx + .5, y + 7, cz + .5, "gold")
    f.box(cx - 4, y + 6, cz - 2, cx + 4, y + 9, cz + 2, "green_glass", 9)
    f.box(cx - 3.4, y + 5.6, cz - 1.5, cx + 3.4, y + 6, cz + 1.5, "flame", 15)


def book_row(f, y, x0=1, x1=15, z0=2, z1=9, seed=0):
    r = random.Random(seed)
    x = x0
    while x < x1 - 1.5:
        w = r.choice((1.5, 2, 2, 2.5, 3))
        if x + w > x1: break
        h = r.uniform(7, 10.5)
        c = r.choice(("leather", "red", "blue", "teal", "blue_dark", "leather", "green_glass"))
        f.box(x, y, z0, x + w - .1, y + h, z1, c)
        if w >= 2: f.box(x, y + h * .65, z1, x + w - .1, y + h * .65 + 1, z1 + .3, "gold")
        x += w
        if r.random() < .12: x += 2


@with_role("shelf")
def ledger_shelf(f, w, h, seed=0):
    """Regál účtovných kníh w×h blokov so stĺpikmi a rímsou."""
    W, H = w * 16, h * 16
    f.box(0, 0, 0, W, H, 1.5, DOK)
    f.box(0, 0, 1, W, 3, 12, DOK)
    f.box(-1, H - 3, 0, W + 1, H, 13, SPR)
    for i in range(w + 1):
        x = min(W - 1.5, max(1.5, i * 16))
        f.box(x - 1.5, 3, 1, x + 1.5, H - 3, 11.5, DOK)
        f.box(x - 1, H - 6, 11.5, x + 1, H - 3, 12.5, "gold")
    n = h + (1 if h > 2 else 0)
    sh = (H - 6) / n
    for j in range(n):
        y = 3 + j * sh
        if j: f.box(1.5, y - 1.5, 1.5, W - 1.5, y, 11, SPR)
        for i in range(w):
            if (i * 5 + j * 3 + seed) % 7 == 3:
                money_sack(f, i * 16 + 8, 6, y, .8)
            else: book_row(f, y, i * 16 + 2, i * 16 + 14.5, 2, 9, seed * 17 + i * 5 + j)


@with_role("seat")
def bench(f, n):
    """Čalúnená lavica dlhá n blokov."""
    W = n * 16
    f.box(1, 5, 3, W - 1, 7, 15, DOK)
    f.box(2, 7, 4, W - 2, 9.5, 14.5, "velvet")
    f.box(1, 9, 1, W - 1, 21, 3.5, DOK)
    f.box(3, 10.5, 3.5, W - 3, 19, 5, "velvet")
    f.box(0, 21, .6, W, 23, 4, "gold_dark")
    for x in range(8, W, 8): f.box(x - .6, 14, 5, x + .6, 15.2, 5.5, "gold_lit")
    for x in (1, W - 4):
        for z in (3, 12): f.box(x, 0, z, x + 3, 5, z + 3, DOK)
        f.box(x, 7, 3, x + 3, 13, 14, DOK)
        f.box(x - .5, 13, 2.5, x + 3.5, 14.5, 15, SPR)


def rope_post(f, nxt=None):
    """Stĺpik so zamatovým lanom; nxt = vzdialenosť ďalšieho stĺpika v pixeloch (+x)."""
    f.oct(8, 8, 3.5, 0, 1.5, "gold_dark")
    f.oct(8, 8, 1.2, 1.5, 14, "gold")
    f.oct(8, 8, 2, 14, 17, "gold_lit")
    if nxt:
        n = 8
        for i in range(n):
            t = (i + .5) / n
            y = 13 - 5 * (1 - (2 * t - 1) ** 2)
            f.box(8 + i * nxt / n, y - 1, 7, 8 + (i + 1) * nxt / n, y + 1, 9, "red")


def plant(f, seed=0, h=1.0):
    """Palmička v mosadznom kvetináči."""
    f.oct(8, 8, 5, 0, 2, "gold_dark")
    f.oct(8, 8, 4.5, 2, 8, "blue")
    f.oct(8, 8, 5.5, 8, 10, "gold")
    f.oct(8, 8, 1, 10, 18 * h, "wood_v")
    r = random.Random(seed)
    for i in range(12):
        a = i * 30 + r.uniform(-8, 8)
        L = r.uniform(7, 10)
        y = 17 * h + (i % 3) * 4
        f.box(8, y, 7, 8 + L, y + 1, 9.4, ("leaf", "leaf_dark")[i % 2], 0, ("y", a, (8, y, 8)))
        dx, dz = math.cos(math.radians(a)), -math.sin(math.radians(a))
        f.box(8 + dx * L - 1.8, y - 3, 8 + dz * L - 1.8, 8 + dx * L + 1.8, y + .6, 8 + dz * L + 1.8, ("leaf", "leaf_dark")[i % 2])
    f.box(6.5, 26 * h, 6.5, 9.5, 30 * h, 9.5, "leaf")


@with_role("writing")
def writing_desk(f):
    """Písací pult klienta: kalamár, pero, tlačivá."""
    f.box(1, 14, 2, 31, 16, 14, "marble_dark")
    for x in (3, 26): f.box(x, 0, 5, x + 3, 14, 11, DOK)
    f.box(6, 8, 6, 26, 14, 10, DOK)
    f.box(5, 16, 4, 11, 16.5, 12, "paper")
    f.box(12, 16, 5, 18, 16.4, 13, "paper")
    f.box(6, 16.5, 6, 10, 16.7, 6.6, "ink")
    f.box(6, 16.5, 8, 10, 16.7, 8.6, "ink")
    f.box(22, 16, 6, 25, 18.5, 9, "ink")
    f.box(23, 18, 7, 24, 25, 8, "bloom_white", 0, ("z", -22.5, (23.5, 18, 7.5)))


def statue_scales(f):
    """Váhy – zlatá socha na podstavci (symbol poctivej meny)."""
    f.box(1, 0, 1, 15, 3, 15, "marble_dark")
    f.box(2, 3, 2, 14, 13, 14, "marble")
    f.box(1, 13, 1, 15, 15, 15, "marble_dark")
    f.oct(8, 8, 3.5, 15, 17, "gold_dark")
    f.oct(8, 8, 1.4, 17, 36, "gold")
    f.oct(8, 8, 2.4, 36, 39, "gold_lit")
    f.box(-6, 33, 7.2, 22, 35, 8.8, "gold")
    for x in (-5, 21):
        for d in (-3, 3): f.box(x + d - .4, 24, 7.6, x + d + .4, 33, 8.4, "gold_dark")
        f.box(x - 4.5, 22, 3.5, x + 4.5, 24, 12.5, "gold")
    for i in range(3): f.box(-7 + i * .5, 24 + i * 1.3, 6 + i * .5, -3 - i * .3, 25.3 + i * 1.3, 10 - i * .5, "gold_lit")
    f.box(18.5, 24, 5.5, 23.5, 27, 10.5, "steel")


def chandelier(f, R=40, chain=60):
    """Veľký luster: tri prstence, sviečky, krištáľové šnúry; f = stredový blok spodného prstenca."""
    for r, y, n in ((R, 0, 16), (R * .66, 16, 12), (R * .36, 30, 8)):
        S = int(r * 2)
        im = circle_img(S, r - 3, r)
        p = im.load()
        seen = [[p[x, z] > 0 for x in range(S)] for z in range(S)]
        for z in range(S):
            x = 0
            while x < S:
                if not seen[z][x]:
                    x += 1
                    continue
                e = x
                while e < S and seen[z][e]: e += 1
                h = z + 1
                while h < S and all(seen[h][x:e]): h += 1
                for a in range(z, h):
                    for b in range(x, e): seen[a][b] = False
                f.box(8 - r + x, y, 8 - r + z, 8 - r + e, y + 3, 8 - r + h, "gold")
                x = e
        for i in range(n):
            a = math.tau * i / n
            x, z = 8 + math.cos(a) * (r - 1.5), 8 + math.sin(a) * (r - 1.5)
            f.box(x - 2.2, y + 3, z - 2.2, x + 2.2, y + 4.2, z + 2.2, "gold_lit")
            f.box(x - 1.2, y + 4, z - 1.2, x + 1.2, y + 9, z + 1.2, "wax", 6)
            f.box(x - .7, y + 9, z - .7, x + .7, y + 12, z + .7, "flame", 15)
            b = a + math.tau / n / 2
            x, z = 8 + math.cos(b) * (r - 1.5), 8 + math.sin(b) * (r - 1.5)
            f.box(x - .8, y - 5, z - .8, x + .8, y, z + .8, "glass")
            f.box(x - 1.2, y - 8, z - 1.2, x + 1.2, y - 5, z + 1.2, "bloom_white", 10)
        for k in range(2): f.box(8 - r + 2, y + .5, 7, 8 + r - 2, y + 2.5, 9, "gold_dark", 0, None) if k == 0 else f.box(7, y + .5, 8 - r + 2, 9, y + 2.5, 8 + r - 2, "gold_dark")
    f.oct(8, 8, 3, -8, 34, "gold")
    f.oct(8, 8, 5, -6, 0, "gold_lit")
    f.oct(8, 8, 2, -14, -8, "gold")
    f.oct(8, 8, 1.3, 34, 34 + chain, "gold_dark")
    for dx in (-2, 0, 2):
        for dz in (-2, 0, 2): light(f.x + dx, f.y, f.z + dz, 15)


def lion(f):
    """Ležiaci bronzový lev na stráži s mincou medzi labami; hľadí dopredu (+z). Hriva sú dva vence prameňov okolo tváre."""
    B, M, L = "bronze", "bronze_dark", "gold_dark"
    f.box(3, 1.5, -15, 13, 9.5, 5, B)                     # trup
    f.box(4.2, 9.5, -14, 11.8, 11.2, 3, B)
    f.box(6.4, 11.2, -13, 9.6, 11.9, 0, B)                # chrbtica
    f.box(3.6, 0, -11, 12.4, 1.5, 5, M)
    f.box(3.2, 1, -18.6, 12.8, 8.6, -14, B)               # zadok
    f.box(4.6, 8.6, -17.4, 11.4, 10.4, -13, B)
    for s in (0, 1):
        def side(x0, y0, z0, x1, y1, z1, t): f.box(*((x0, y0, z0, x1) if not s else (16 - x1, y0, z0, 16 - x0)), y1, z1, t)
        side(1, .8, -16.6, 4.6, 8.4, -6.8, B)             # stehno: tri vrstvy
        side(.1, 1.6, -15.2, 1, 7, -8.2, B)
        side(2, 8.4, -15, 5, 10, -8.4, B)
        side(.2, 0, -9.4, 3.8, 2.4, -.4, B)               # zadná laba
        side(0, 0, -.4, 4, 2, 1.6, B)
        side(1, 3.4, .4, 4.4, 10.6, 7.6, B)               # plece
        side(.4, 4.6, 1.6, 1, 9.2, 6.4, B)
        side(.8, 0, 4, 4.4, 3.8, 16, B)                   # predná laba
        side(1.4, 3.8, 5, 4, 5, 12, B)
        side(.3, 0, 16, 4.9, 3.2, 20.6, B)
        side(.9, 3.2, 16.6, 4.3, 3.9, 19.6, B)
        for k in (1.7, 3.2): side(k, .4, 20.6, k + .4, 2.4, 20.8, "ink")
    f.box(4, 1.5, 5, 12, 11, 11.4, M)                     # hruď s prameňmi
    for x, y in ((4.4, 3), (7, 1.8), (9.6, 3)): f.box(x, y, 11.4, x + 2, y + 6, 12.2, M)
    f.box(3.4, 8, -1.6, 12.6, 20, 6, M)                   # hriva: jadro a dva vence
    f.box(4.6, 20, -.6, 11.4, 21.6, 6, M)
    c = (8, 16, 0)
    for i in range(14):
        a = i * 360 / 14
        f.box(6.3, 20, 3.4, 9.7, 25.4 - (i % 2) * 1.4, 7, M if i % 2 else "bronze_dark", 0, ("z", a, c))
    for i in range(12):
        a = i * 30 + 15
        f.box(6.5, 19.6, 7, 9.5, 23.6 - (i % 2), 10, B if i % 2 else M, 0, ("z", a, c))
    f.box(4.4, 11.8, 7, 11.6, 20.6, 13.6, B)              # hlava
    f.box(5, 20.6, 8, 11, 21.4, 13, B)
    f.box(4.2, 18.8, 13.2, 11.8, 20.4, 14.8, M)           # obočie
    f.box(6.9, 15.6, 13.6, 9.1, 19.6, 16, B)              # koreň nosa
    f.box(5.2, 12.4, 13.6, 10.8, 15.8, 17.8, L)           # papuľa
    f.box(4.7, 12.8, 13.6, 11.3, 15, 16.4, L)
    f.box(6.7, 14.8, 17.6, 9.3, 16.4, 18.6, "ink")
    f.box(7.8, 13, 17.7, 8.2, 14.8, 18.1, "ink")
    f.box(5.8, 12.6, 17.7, 10.2, 13.1, 18.1, "ink")
    f.box(6, 10.8, 12.6, 10, 12.4, 16.8, M)               # brada
    for x in (5, 9.4):                                    # oči hlboko pod obočím
        f.box(x, 17, 13.5, x + 1.6, 18.8, 13.9, "ink")
        f.box(x + .4, 17.3, 13.8, x + 1.2, 18.4, 14.1, "gold_lit")
    for x, a in ((3.4, 24), (10.2, -24)): f.box(x, 20.4, 8.4, x + 2.4, 23.4, 10.4, B, 0, ("z", a, (x + 1.2, 20.4, 9.4)))
    f.box(13.4, .4, -19.4, 15, 2, -9, B)                  # chvost ovinutý okolo stehna
    f.box(7, .4, -19.4, 13.4, 2, -17.8, B)
    f.box(12.9, 0, -9, 15.7, 3, -5, M)
    f.relief(circle_img(10, 0, 5), 3, 10.6, 13, 14.6, "gold")
    f.relief(circle_img(10, 4, 5), 3, 10.6, 14.6, 15.2, "gold_lit")
    f.box(6.4, 4.2, 14.6, 9.6, 7.2, 15.2, "gold_lit")


def dormer(f):
    """Vikier 2×2,5 bloku s okrúhlym oknom a medenou strieškou; f = ľavý blok v strešnej rovine, prednou stranou von."""
    f.box(1, 0, -30, 31, 30, 8, QL)
    f.box(-1, 0, 6, 33, 4, 11, Q)
    for x in (0, 27): f.box(x, 4, 8, x + 5, 26, 10.5, Q)
    S = 20
    f.relief(circle_img(S, 0, 8), 6, 27, 8, 8.8, "glass_warm", 12)
    f.relief(circle_img(S, 7, 10), 6, 27, 8, 11, "gold")
    f.box(15.2, 8, 8.8, 16.8, 26, 9.8, "gold_dark")
    f.box(7, 16.2, 8.8, 25, 17.8, 9.8, "gold_dark")
    f.box(-3, 28, -30, 35, 31, 13, Q)
    for i in range(6): f.box(-3 + i * 3, 31 + i * 2, -30, 35 - i * 3, 33 + i * 2, 12 - i * .5, "copper" if i % 2 == 0 else "copper_dark")
    f.oct(16, 6, 2, 43, 48, "gold")


def cresting(f, L):
    """Zlatá hrebeňová mreža na hrane strechy."""
    f.box(0, 0, 7, L, 2, 9, "gold_dark")
    n = round(L / 8)
    for i in range(n):
        x = (i + .5) * L / n
        f.box(x - .7, 2, 7.3, x + .7, 11, 8.7, "gold")
        f.box(x - 2.2, 5, 7.4, x + 2.2, 7, 8.6, "gold")
        f.box(x - 1.3, 10, 7, x + 1.3, 12.5, 9, "gold_lit")


def finial(f, s=1.0):
    f.oct(8, 8, 4 * s, 0, 3 * s, "copper")
    f.oct(8, 8, 2 * s, 3 * s, 8 * s, "gold_dark")
    f.oct(8, 8, 4 * s, 9 * s, 14 * s, "gold")
    f.oct(8, 8, 2.8 * s, 8 * s, 15.5 * s, "gold_lit")


def rug(x0, z0, x1, z1, y):
    """Kráľovský modrý koberec so zlatým lemom a vzorom (svetové bloky vrátane)."""
    f = Frame(x0, y, z0)
    W, D = (x1 - x0 + 1) * 16, (z1 - z0 + 1) * 16
    f.box(1, 0, 1, W - 1, .8, D - 1, "blue")
    for a in ((1, 1, 3, D - 1), (W - 3, 1, W - 1, D - 1), (3, 1, W - 3, 3), (3, D - 3, W - 3, D - 1)): f.box(a[0], .8, a[1], a[2], 1, a[3], "gold")
    for a in ((6, 6, 7, D - 6), (W - 7, 6, W - 6, D - 6)): f.box(a[0], .8, a[1], a[2], 1, a[3], "gold_dark")
    n = max(1, round(D / 24))
    for i in range(n):
        c, m = (i + .5) * D / n, W / 2
        for k in range(5): f.box(m - 1 - k, .8, c - 5 + k, m + 1 + k, 1 + k * .01, c + 5 - k, "gold")
        f.box(m - 2, .8, c - 2, m + 2, 1.1, c + 2, "blue_dark")


def oct_rows(r, s=4):
    """Pravidelný osemuholník s polomerom r rozložený na neprekrývajúce sa pásy (z0, z1, polovičná šírka)."""
    out, z = [], -r
    while z < r - .01:
        z1 = min(r, z + s)
        m = max(abs(z), abs(z1)) if abs(z + z1) > .1 else abs(z1)
        out.append((z, z1, round(min(r, r * 1.414 - m) * 2) / 2))
        z = z1
    return out


def shingle_spire(cx, cz, y0, H, prof, seed=0):
    """Prehnutá šindľová strecha veže: rady po 8 px, každý dole o kúsok širší; prof(h) = polomer v blokoch."""
    f = Frame(cx, y0, cz)
    n = H * 2
    for k in range(n):
        r = round(prof((k + .5) / 2) * 16)
        if r < 2: r = 2
        t = DEEP if (k * 7 + seed) % 5 else "minecraft:block/deepslate_bricks"
        for lo, hi, e in ((0, 3, 2), (3, 8, 0)):
            for z0, z1, w in oct_rows(r + (e if r > 6 else 0), 4 if r > 20 else 2 if r > 6 else 1):
                f.box(8 - w, k * 8 + lo, 8 + z0, 8 + w, k * 8 + hi, 8 + z1, t)
    # nosné jadro: plné bloky tam, kde je bunka celá vnútri
    for k in range(H):
        r = min(prof(k + .25), prof(k + .75)) * 16
        R = int(r // 16) + 1
        for dx in range(-R, R + 1):
            for dz in range(-R, R + 1):
                X, Z = abs(dx) * 16 + 8, abs(dz) * 16 + 8
                if max(X, Z) <= r and X + Z <= r * 1.414 - 5: put(cx + dx, y0 + k, cz + dz, "deepslate_tiles")


def oct_band(cx, cz, y, r, a, b, tex):
    """Osemboká lišta s polomerom r px medzi výškami a..b px bloku y."""
    f = Frame(cx, y, cz)
    for z0, z1, w in oct_rows(r, 4): f.box(8 - w, a, 8 + z0, 8 + w, b, 8 + z1, tex)


def long_banner(f, w=20, h=84):
    """Dlhá mestská zástava na žrdi: lem, znak €, strapce."""
    x = 8 - w / 2
    f.box(x - 4, 0, 3, x + w + 4, 2, 5, "gold")
    for a in (x - 6, x + w + 3): f.box(a, -1, 2, a + 3, 3, 6, "gold_lit")
    for a in (x + 1, x + w - 3): f.box(a, 0, 0, a + 2, 2, 3, "gold_dark")
    f.box(x, -h, 3.3, x + w, 0, 4.7, "blue")
    for a in (x + 1.5, x + w - 2.5): f.box(a, -h + 2, 4.7, a + 1, -1, 5, "gold")
    f.box(x + 1.5, -h + 1, 4.7, x + w - 1.5, -h + 2.5, 5, "gold")
    f.relief(circle_img(16, 6.6, 8), 0, -10, 4.7, 5.2, "gold")
    f.relief(glyph(euro_img()), 3.5, -12.5, 4.7, 5.4, "gold_lit")
    for i in range(3):
        y = -40 - i * 12
        for k in range(4): f.box(8 - 1 - k, y - 4 + k, 4.7, 8 + 1 + k, y + 4 - k, 5 + k * .01, "gold" if i % 2 == 0 else "velvet")
    for i in range(int(w / 4)): f.box(x + i * 4 + .5, -h - 4, 3.5, x + i * 4 + 3.5, -h, 4.5, "gold")


# Čo je pre hráča jeden predmet: obrys v hre ide okolo celku, nie okolo každej bunky.
for _name in ("column pilaster window balustrade pedestal hanging_lamp wall_lamp lamp_post clock tympanum vault_frame gold_bars coins money_sack deposit_boxes "
              "teller teller_sign ledger_shelf bench rope_post plant writing_desk statue_scales chandelier lion dormer finial long_banner").split():
    globals()[_name] = thing({"teller_sign": "teller", "vault_frame": "vault"}.get(_name, _name))(globals()[_name])
