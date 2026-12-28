"""Spoločné prvky podnikov hráča (banka, poisťovňa, investičná spoločnosť) nad stavebnicou budovy CB."""
import re, math, random, sys
from pathlib import Path
from PIL import Image, ImageDraw
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "cb"))
import kit
from kit import *
from kit import _full
import sada
from sada import piece, surface
import parts
for _b, _n in {"biz_teller": "teller", "biz_seat": "bench", "biz_shelf": "ledger_shelf", "biz_lamp": "hanging_lamp wall_lamp chandelier lantern_box", "biz_plant": "plant flower_box",
               "biz_trim": "rope_post pedestal column", "biz_table": "writing_desk", "biz_safe": "deposit_boxes gold_bars", "biz_decor": "coins statue_scales lion", "biz_window": "window"}.items():
    for _x in _n.split(): setattr(parts, _x, piece(_b)(getattr(parts, _x)))
from parts import *

kit.TEX.update({
    "green": ((116, 36, 48), 6, None), "green_dark": ((78, 24, 34), 5, None), "green_v": ((134, 44, 58), 5, "v"),
    "burg": ((128, 34, 48), 6, None), "burg_dark": ((86, 22, 34), 5, None), "burg_v": ((146, 44, 58), 5, "v"),
    "petrol": ((40, 58, 104), 6, None), "petrol_dark": ((26, 38, 72), 5, None), "petrol_v": ((52, 74, 128), 5, "v"),
    "sand": ((226, 208, 166), 5, None), "sand_shade": ((206, 184, 140), 5, None), "lime": ((206, 204, 196), 5, None), "lime_shade": ((182, 180, 172), 5, None),
    "cream": ((240, 230, 206), 4, None), "ochre": ((226, 186, 112), 5, None), "terra": ((178, 92, 60), 8, None), "terra_dark": ((146, 70, 46), 8, None),
    "clay_roof": ((168, 80, 52), 11, None), "clay_roof2": ((146, 66, 44), 10, None), "slate_roof": ((70, 76, 90), 8, None), "slate_roof2": ((58, 63, 76), 8, None),
    "cop_roof": ((92, 164, 142), 9, None), "cop_roof2": ((78, 146, 126), 9, None), "thatch": ((176, 146, 84), 14, "v"), "thatch2": ((156, 126, 70), 14, "v"),
    "white": ((238, 238, 232), 4, None), "chalk": ((38, 52, 46), 4, None), "sea": ((86, 136, 160), 6, "h"), "land": ((150, 162, 98), 9, None), "sky": ((170, 198, 214), 5, "h"),
    "teal": ((52, 68, 112), 7, None), "green_glass": ((176, 58, 62), 8, None),
    "skin": ((206, 160, 126), 4, None), "up": ((96, 200, 120), 6, None), "down": ((214, 88, 80), 6, None), "graphite": ((56, 58, 64), 5, None), "graphite2": ((72, 75, 82), 5, None),
    "ember": ((255, 142, 48), 18, None), "soot": ((34, 30, 30), 5, None), "rope": ((178, 148, 98), 10, None),
})

THEME = {}
_box = Frame.box


sada.RAW = _box


def _themed(self, x0, y0, z0, x1, y1, z1, tex, em=0, rot=None):
    _box(self, x0, y0, z0, x1, y1, z1, THEME.get(tex, tex), em, rot)


Frame.box = _themed


def theme(brand=None, stone=None, wood=None, metal=None, **kw):
    """Farby domu: brand = green/burg/petrol, stone = (svetlý, tieň), wood = (trám, výplň)."""
    THEME.clear()
    if brand: THEME.update({"blue": brand, "blue_dark": brand + "_dark", "velvet": brand + "_v"})
    if stone: THEME.update({Q: stone[0], QL: stone[1], QP: stone[0], QB: stone[0]})
    if wood: THEME.update({DOK: wood[0], SPR: wood[1]})
    if metal: THEME.update(metal)
    THEME.update(kw)


# ---------------------------------------------------------------- písmo a znaky
FONT.update({"D": "11110 10001 10001 10001 10001 10001 11110", "F": "11111 10000 10000 11110 10000 10000 10000", "G": "01110 10001 10000 10111 10001 10001 01110",
             "H": "10001 10001 10001 11111 10001 10001 10001", "I": "111 010 010 010 010 010 111", "J": "00111 00010 00010 00010 00010 10010 01100",
             "M": "10001 11011 10101 10101 10001 10001 10001", "O": "01110 10001 10001 10001 10001 10001 01110", "P": "11110 10001 10001 11110 10000 10000 10000",
             "S": "01111 10000 10000 01110 00001 00001 11110", "U": "10001 10001 10001 10001 10001 10001 01110", "V": "10001 10001 10001 10001 10001 01010 00100",
             "W": "10001 10001 10001 10101 10101 11011 10001", "Y": "10001 10001 01010 00100 00100 00100 00100", "Z": "11111 00001 00010 00100 01000 10000 11111",
             "&": "01100 10010 10100 01000 10101 10010 01101", ".": "0 0 0 0 0 0 1", "%": "11001 11001 00010 00100 01000 10011 10011"})
ACC = {"Á": "A'", "É": "E'", "Í": "I'", "Ó": "O'", "Ú": "U'", "Ý": "Y'", "Č": "Cv", "Š": "Sv", "Ž": "Zv", "Ť": "Tv", "Ň": "Nv", "Ď": "Dv", "Ľ": "L,", "Ĺ": "L'"}


def text(t, s=1):
    w = sum(len(FONT[ACC.get(c, c)[0]].split()[0]) + 1 for c in t) - 1
    im = Image.new("L", (w, 10))
    p, x = im.load(), 0
    for c in t:
        a = ACC.get(c, c + " ")
        g = FONT[a[0]].split()
        W = len(g[0])
        for y, r in enumerate(g):
            for i, v in enumerate(r):
                if v == "1": p[x + i, y + 3] = 255
        m = W // 2
        for i, y in {"'": ((m, 1), (m + 1, 0)), "v": ((m - 1, 0), (m, 1), (m + 1, 0)), ",": ((W - 1, 3), (W - 2, 4))}.get(a[1:] or " ", ()): p[x + i, y] = 255
        x += W + 1
    return glyph(im.resize((w * s, 10 * s), Image.NEAREST))


NAMES = ("BANKA", "POISŤOVŇA", "INVESTÍCIE", "KLUB", "KRYTIE")  # hlavná tabuľa, v hre meno firmy hráča
MOD_PLAN = "--mod" in sys.argv


def sign(f, W, t, s=1, y=0, tex="gold_lit", back="blue_dark", z=16):
    """Tabuľa s nápisom stredom na W px; vo hre tu bude meno firmy hráča."""
    im = text(t, s)
    H = 10 * s + 4 + s
    f.box(0, y, z, W, y + H, z + 1.6, back)
    for a, b in ((-1.5, y - 1.5), (-1.5, y + H)): f.box(a, b, z, W + 1.5, b + 1.5, z + 3, "gold")
    for a in (-1.5, W): f.box(a, y, z, a + 1.5, y + H, z + 3, "gold")
    if t in NAMES and MOD_PLAN:                          # v hre je tu meno firmy: text_display presne pred doskou
        b = kit.boxes[-5]
        side = {"e": "w", "w": "e"}.get(f.f, f.f) if kit._mirror else f.f
        kit.entities.append("SIGN " + " ".join(f"{v / 16:.4f}" for v in b[:6]) + f" {side}")
    else: f.relief(im, (W - im.size[0]) / 2, y + H - 2, z + 1.6, z + 2.8, tex)
    return H


def shield_img(S):
    im = Image.new("L", (S, S))
    ImageDraw.Draw(im).polygon([(S * .08, S * .05), (S * .92, S * .05), (S * .92, S * .5), (S * .72, S * .8), (S * .5, S * .98), (S * .28, S * .8), (S * .08, S * .5)], fill=255)
    return im


def umbrella_img(S):
    im = Image.new("L", (S, S))
    d = ImageDraw.Draw(im)
    d.pieslice([S * .14, S * .16, S * .86, S * .9], 180, 360, fill=255)
    for k in (.26, .5, .74): d.ellipse([S * (k - .1), S * .47, S * (k + .1), S * .62], fill=0)
    d.rectangle([S * .47, S * .5, S * .53, S * .84], fill=255)
    d.rectangle([S * .36, S * .8, S * .53, S * .86], fill=255)
    return im


def chart_img(S):
    im = Image.new("L", (S, S))
    d = ImageDraw.Draw(im)
    for i, h in enumerate((.2, .34, .28, .5)): d.rectangle([S * (.2 + i * .16), S * (.78 - h), S * (.2 + i * .16 + .1), S * .78], fill=255)
    d.line([(S * .16, S * .52), (S * .4, S * .36), (S * .54, S * .42), (S * .8, S * .16)], fill=255, width=max(1, round(S * .06)))
    return im


def emblem(f, S, cx, cy, kind, z=16, d=3):
    """Znak podniku: minca (banka), štít s dáždnikom (poisťovňa), rastúci graf (investičná)."""
    if kind == "coin":
        big_coin(f, S, cy + S / 2, z, cx - S / 2)
        return
    m = shield_img(S) if kind == "shield" else circle_img(S, 0, S / 2)
    f.relief(m, cx - S / 2, cy + S / 2, z, z + d, "gold")
    q = S - 4
    m = shield_img(q) if kind == "shield" else circle_img(q, 0, q / 2)
    f.relief(m, cx - q / 2, cy + q / 2, z + d, z + d + .8, "blue")
    f.relief(glyph(umbrella_img(q) if kind == "shield" else chart_img(q)), cx - q / 2, cy + q / 2, z + d + .8, z + d + 2, "gold_lit")


@piece("biz_decor")
def hang_sign(f, kind, S=20):
    """Vývesný štít na kovanom ramene; f = blok pred stenou, kolmo na ňu."""
    f.box(7, 14, 0, 9, 16, S + 6, "iron_dark")
    f.box(6.5, 6, 0, 9.5, 16, 1.5, "iron_dark")
    for i in range(5): f.box(7.4, 6 + i * 1.7, i * 1.7 + 1, 8.6, 8 + i * 1.7, i * 1.7 + 3, "iron_dark")
    f.oct(8, S + 6, 1.8, 13, 17, "gold")
    for z in (5, S + 1): f.box(7.6, 11, z, 8.4, 14, z + .8, "gold_dark")
    f.box(6.6, 11 - S, 3, 9.4, 11, 3 + S, "blue_dark")
    for a, b in ((11 - S - 1.2, 11 - S), (11, 12.2)): f.box(6.2, a, 2, 9.8, b, 4 + S, "gold")
    for a in (2, 3 + S): f.box(6.2, 11 - S, a, 9.8, 11, a + 1, "gold")
    im = {"coin": euro_img(), "shield": umbrella_img(S - 4), "chart": chart_img(S - 4)}[kind]
    w, h = im.size
    for nf, off in (("e", 0), ("w", 0)):                 # znak z oboch strán
        g = Frame(f.x, f.y, f.z, {"s": {"e": "e", "w": "w"}, "n": {"e": "w", "w": "e"}, "e": {"e": "n", "w": "s"}, "w": {"e": "s", "w": "n"}}[f.f][nf])
        m = 16 - (3 + S / 2) if nf == "e" else 3 + S / 2
        g.relief(im, m - w / 2, 11 - S / 2 + h / 2, 9.4, 10, "gold_lit")


# ---------------------------------------------------------------- hmota
def faces(x0, z0, x1, z1, y=0):
    """Štyri steny kvádra ako (rámec v ľavom dolnom rohu pri pohľade zvonka, dĺžka v blokoch)."""
    return {"s": (Frame(x0, y, z1, "s"), x1 - x0 + 1), "e": (Frame(x1, y, z1, "e"), z1 - z0 + 1), "n": (Frame(x1, y, z0, "n"), x1 - x0 + 1), "w": (Frame(x0, y, z0, "w"), z1 - z0 + 1)}


def room(x0, z0, x1, z1, y0, y1, wall):
    """Duté steny y0..y1 vrátane."""
    fill(x0, y0, z0, x1, y1, z1, wall)
    fill(x0 + 1, y0, z0 + 1, x1 - 1, y1, z1 - 1, AIR)


def mix(*w):
    """Zmes blokov podľa váh: mix(("bricks", 80), ("granite", 20))."""
    t = sum(b for _, b in w)

    def g(x, y, z):
        h = hsh(x, y, z) * t / 100
        for n, b in w:
            h -= b
            if h < 0: return n
        return w[0][0]
    return g


def checker(a, b, border=None, r=None):
    """Šachovnica; r = (x0, z0, x1, z1) orámuje okraj."""
    def g(x, y, z):
        if border and r and (x in (r[0], r[2]) or z in (r[1], r[3])): return border
        return a if (x + z) % 2 else b
    return g


def band(fs, y, depth=6, h=1.0, gold=False, dent=False, sides="senw", tex=Q):
    """Rímsa okolo celej budovy vo výške y px nad rámcami."""
    for k in sides:
        f, L = fs[k]
        cornice(f, 0, L * 16, y, depth=depth, scale=h, gold=gold, dent=dent, tex=tex)


def plinth(fs, h=12, d=3, tex=QL, sides="senw", gaps=()):
    for k in sides:
        f, L = fs[k]
        segs, a = [], -d
        for s, p, q in sorted(gaps):
            if s == k:
                segs.append((a, p))
                a = q
        segs.append((a, L * 16 + d))
        for a, b in segs:
            f.box(a, 0, 15, b, h, 16 + d, tex)
            f.box(a, h, 15, b, h + 2, 16 + d - 1, Q)


def quoins(fs, h, sides="senw", d=1.6, tex=Q, y=0):
    """Nárožné kvádre striedavo dlhé a krátke; h v blokoch."""
    for k in sides:
        f, L = fs[k]
        for i in range(h * 2):
            w = 13 if i % 2 else 8
            for a, b in ((-d, w), (L * 16 - w, L * 16 + d)): f.box(a, y + i * 8 + .5, 15, b, y + i * 8 + 7.5, 16 + d, tex)


def carve(n, x0, y0, z0, x1, y1, z1):
    """Vyreže z kvádrov pridaných od indexu n svetový kváder (pixely)."""
    lo, hi, out = (x0, y0, z0), (x1, y1, z1), []
    for b in kit.boxes[n:]:
        a, e, rest = list(b[:3]), list(b[3:6]), b[6:]
        if rest[2] or any(a[i] >= hi[i] or e[i] <= lo[i] for i in range(3)):
            out.append(b)
            continue
        for i in range(3):
            if a[i] < lo[i]:
                q = list(e); q[i] = lo[i]
                out.append((*a, *q, *rest)); a[i] = lo[i]
            if e[i] > hi[i]:
                q = list(a); q[i] = hi[i]
                out.append((*q, *e, *rest)); e[i] = hi[i]
    kit.boxes[n:] = out


# ---------------------------------------------------------------- strechy
def roof(x0, z0, x1, z1, y0, H, prof, tex=("slate_roof", "slate_roof2"), axis=None, over=.5, core="deepslate_tiles", hole=None, row=8, well=None):
    """Šindľová strecha po radoch `row` px, well = (x0, z0, x1, z1) otvor pre svetlík; prof(h) = odsadenie od steny v blokoch, axis = smer hrebeňa (štítová), inak valbová."""
    f = Frame(0, y0, 0)
    X0, Z0, X1, Z1 = x0 * 16, z0 * 16, (x1 + 1) * 16, (z1 + 1) * 16
    n0, st = len(kit.boxes), 16 // row
    for k in range(H * st):
        i = round(prof((k + .5) / st) * 16)
        ix, iz = (-round(over * 16) if axis == "x" else i), (-round(over * 16) if axis == "z" else i)
        if X1 - X0 - 2 * ix < 2 or Z1 - Z0 - 2 * iz < 2: break
        for lo, hi, e in ((0, row * .375, 2), (row * .375, row, 0)):
            t = tex[1] if (k * 7) % 5 == 0 else tex[0]
            ex, ez = (0 if axis == "x" else e), (0 if axis == "z" else e)
            f.box(X0 + ix - ex, k * row + lo, Z0 + iz - ez, X1 - ix + ex, k * row + hi, Z1 - iz + ez, t)
    if well:
        carve(n0, well[0] * 16, y0 * 16 - 1, well[1] * 16, well[2] * 16 + 16, (y0 + H) * 16 + 9, well[3] * 16 + 16)
        hole = lambda x, y, z: well[0] <= x <= well[2] and well[1] <= z <= well[3]
    for k in range(H):
        i = max(prof(k + .25), prof(k + .75))
        a = (0 if axis == "x" else i), (0 if axis == "z" else i)
        for x in range(x0 - 2, x1 + 3):
            for z in range(z0 - 2, z1 + 3):
                m = min(x - x0 - a[0], x1 - x - a[0], z - z0 - a[1], z1 - z - a[1])
                if m >= 0 and (hole is None or not hole(x, y0 + k, z)):
                    d = min([x - x0 - a[0], x1 - x - a[0]] if axis == "z" else [z - z0 - a[1], z1 - z - a[1]] if axis == "x" else [m])
                    if d < 1.6 or max(prof(k + 1.3), 0) >= i + min(d, 9) - .2: put(x, y0 + k, z, core)


def sub(x0, z0, x1, z1, axis=None, pitch=1.0, over=1, base=0.0, prof=None, ends=None):
    """Časť hladkej strechy nad stenami x0..x1 × z0..z1 (bloky vrátane). axis = smer hrebeňa sedlovej strechy, inak valbová;
    prof(d) = výška v závislosti od vzdialenosti od steny v blokoch (inak pitch·d); over = presah odkvapu, ends = presah štítov."""
    e = over if ends is None else ends
    ox, oz = (e if axis == "x" else over), (e if axis == "z" else over)
    r = (x0 - ox, z0 - oz, x1 + 1 + ox, z1 + 1 + oz)
    p = prof or (lambda d: pitch * d)

    def h(x, z):
        if not (r[0] <= x <= r[2] and r[1] <= z <= r[3]): return None
        dx, dz = min(x - x0, x1 + 1 - x), min(z - z0, z1 + 1 - z)
        return base + p(dz if axis == "x" else dx if axis == "z" else min(dx, dz))
    return r, h


def oct_sub(cx, cz, R, prof, over=1):
    """Osemhranná strecha veže okolo stredu bloku (cx, cz), R = polomer v blokoch; prof(d) = výška podľa vzdialenosti od okraja."""
    def h(x, z):
        a, b = abs(x - cx - .5), abs(z - cz - .5)
        d = max(a, b, (a + b) * .7071)
        return prof(R - d)
    n = R + over
    return (math.floor(cx + .5 - n), math.floor(cz + .5 - n), math.ceil(cx + .5 + n), math.ceil(cz + .5 + n)), lambda x, z: h(x, z) if max(abs(x - cx - .5), abs(z - cz - .5), (abs(x - cx - .5) + abs(z - cz - .5)) * .7071) <= n + .01 else None


def smooth(y0, mat, *subs, t=.34, hole=None, under=True):
    """Hladká strecha zložená z častí (vyššia plocha vyhráva); hole = množina stĺpcov, ktoré sa vynechajú."""
    def h(x, z):
        v = [q for q in (g(x, z) for _, g in subs) if q is not None]
        return max(v) if v else None
    reg = set()
    for (a, b, c, d), g in subs:
        for x in range(a, c):
            for z in range(b, d):
                if all(g(x + i, z + j) is not None for i in (0, 1) for j in (0, 1)) and not (hole and (x, z) in hole): reg.add((x, z))
    surface(reg, h, y0, mat, t, under)
    return h


def gable_end(f, L, sub_, y0, tex, k0=0):
    """Štítová stena pod časťou strechy `sub_`; f = ľavý dolný blok (y = y0), pri pohľade zvonka."""
    _, h = sub_

    def g(i):
        x, z = f._pt(i * 16, 8)
        return h((x if f.f in "sn" else x) / 16, z / 16) - .3
    sada.gable(f, L, g, y0, tex, k0)


def ridge(f, L, tex="iron_dark", tip=True):
    """Hrebenáč s guľami; f = začiatok, L px pozdĺž +x."""
    f.box(-2, 0, 5.5, L + 2, 3, 10.5, tex)
    for i in range(int(L // 8) + 1): f.box(i * 8 - 1, 3, 7, i * 8 + 1, 5, 9, tex)
    if tip:
        for a in (0, L): f.oct(a, 8, 2, 3, 6, "gold_dark"); f.oct(a, 8, 3, 6, 11, "gold")


def gable_wall(f, L, H, prof, tex, z=(0, 16), trim=Q, d=5, step=8):
    """Štít pod sedlovou strechou: rady 8 px v textúre steny, šikmý lem; f = ľavý dolný roh, L bloky."""
    W = L * 16
    for k in range(H * 2):
        i = max(0, round(prof((k + 1) / 2) * 16))
        if W - 2 * i > 1: f.box(i, k * 8, z[0], W - i, k * 8 + 8, z[1], tex)
        if trim:
            j = round(prof((k + .5) / 2) * 16)
            n = round(prof((k + 1.5) / 2) * 16)
            if j > W / 2: break
            for a, b in ((j - 3, min(n + 5, W / 2)), (max(W - n - 5, W / 2), W - j + 3)):
                if b > a: f.box(a, k * 8 - 3, z[1] - 1, b, k * 8 + 7, z[1] + d, trim)


def disc_rows(r, s=4):
    out, z = [], -r
    while z < r - .01:
        e = min(r, z + s)
        out.append((z, e, round(math.sqrt(max(0, r * r - ((z + e) / 2) ** 2)) * 2) / 2))
        z = e
    return out


def cyl(cx, cz, y, a, b, r, tex, ri=0, s=4, c=(8, 8), em=0):
    """Valec alebo prstenec (ri = vnútorný polomer) okolo stredu bunky, výšky a..b px nad blokom y."""
    f = Frame(cx, y, cz)
    for z0, z1, w in disc_rows(r, s):
        if w <= 0: continue
        m = min(abs(z0), abs(z1)) if z0 * z1 > 0 else 0
        m = abs((z0 + z1) / 2)
        wi = round(math.sqrt(ri * ri - m * m) * 2) / 2 if ri > m else 0
        if wi:
            f.box(c[0] - w, a, c[1] + z0, c[0] - wi, b, c[1] + z1, tex, em)
            f.box(c[0] + wi, a, c[1] + z0, c[0] + w, b, c[1] + z1, tex, em)
        else: f.box(c[0] - w, a, c[1] + z0, c[0] + w, b, c[1] + z1, tex, em)


def dome(cx, cz, y, R, H, tex=("cop_roof", "cop_roof2"), inner=None, ribs=8, t=6, top=0, c=(8, 8), s=4):
    """Kupola: škrupina po radoch 8 px, vnútro inner; R, H v px; top = polomer otvoru pre lucernu."""
    n = int(H // 8)
    for k in range(n):
        r = R * math.sqrt(max(0, 1 - ((k + .3) / n) ** 2))
        q = R * math.sqrt(max(0, 1 - (min(n, k + 1.3) / n) ** 2))
        if r < max(4, top): break
        r, q = round(r), max(top, min(round(r) - t, round(q) - 2))
        T = tex[1] if k % 4 == 0 else tex[0]
        cyl(cx, cz, y, k * 8, k * 8 + 8, r, T, max(0, q), s, c)
        cyl(cx, cz, y, k * 8, k * 8 + 2, r + 1.5, tex[1], r - 1, s, c)
        if inner and q > 6: cyl(cx, cz, y, k * 8, k * 8 + 7.9, q, inner, max(0, q - 5), s, c)
        f = Frame(cx, y, cz)
        for i in range(ribs):
            a = math.tau * i / ribs
            x, z = c[0] + math.cos(a) * r, c[1] + math.sin(a) * r
            f.box(x - 2, k * 8, z - 2, x + 2, k * 8 + 8, z + 2, "gold" if tex[0] != "gold" else "gold_dark")


def barrel(x0, x1, z0, z1, y, rise, tex="glass", rib="iron_dark", every=2, s=4):
    """Presklená valená klenba nad x0..x1 (hrebeň pozdĺž z); rise v px."""
    f = Frame(0, y, 0)
    A, B, W = z0 * 16, (z1 + 1) * 16, (x1 - x0 + 1) * 8
    c, n = (x0 + x1 + 1) * 8, int(rise // s)
    for k in range(n):
        w = round(W * math.sqrt(1 - (k / n) ** 2))
        q = round(W * math.sqrt(max(0, 1 - ((k + 1) / n) ** 2)))
        for e, (p, r) in ((-1, (c - w, max(c - w + 2, c - q))), (1, (min(c + w - 2, c + q), c + w))):
            f.box(p, k * s, A, r, k * s + s if r - p <= 3 else k * s + 2, B, tex)
            for z in range(z0, z1 + 2, every):
                Z = min(max(z * 16, A + 1.5), B - 1.5)
                f.box(p - 1, k * s - 1, Z - 1.5, r + 1, k * s + s + 1, Z + 1.5, rib)
        if k % 5 == 0 and k: 
            for p in (c - w, c + w): f.box(p - 1.5, k * s - 1, A, p + 1.5, k * s + 1, B, rib)
    f.box(c - 5, rise - 2, A, c + 5, rise + 2, B, rib)
    f.box(c - 2, rise + 2, A, c + 2, rise + 5, B, "gold_dark")


# ---------------------------------------------------------------- otvory
@piece("biz_window")
def arch(f, w, h, tex, kind="open", z=(0, 16), trim=Q, key=True, d=3, warm=False, wood=DOK, rise=None, sill=0, gothic=False):
    """Oblúkový otvor w×h blokov (vrátane oblúka). kind: open / glass / door. f = ľavý dolný blok otvoru."""
    for dx in range(w):
        for dy in range(h): f.put(dx, dy, 0, AIR)
    W, H = w * 16, h * 16
    R = W / 2
    rise = (R * 1.5 if gothic else R) if rise is None else rise
    if kind == "door": rise = min(rise, H - 36)            # nad priechodom musí ostať miesto na hlavu

    def top(x, g=0):                                      # výška oblúka v x (0..R), g = rozšírenie krivky
        x = min(x, W - x)
        q, r = R + g, rise + g
        t = min(1, max(0, (x + g) / q))
        return H - rise + r * (math.sqrt(max(0, 1 - ((2 - t) / 2) ** 2)) / .8660254 if gothic else math.sqrt(max(0, 1 - (1 - t) ** 2)))
    st = 2 if W <= 64 else 4
    for i in range(int(R // st)):
        y = round(top((i + .5) * st))
        if y < H:
            for a in (i * st, W - (i + 1) * st): f.box(a, y, z[0], a + st, H, z[1], tex)

    def curve(g, n):
        pts = []
        for i in range(n + 1):
            t = math.pi / 2 * i / n
            x = (1 - math.cos(t)) * (R + g) - g
            pts.append((x, top(x, g)))
        return pts
    if trim:                                              # archivolta a ostenie
        for a, b in ((-4, 0), (W, W + 4)):
            f.box(a, 0, 15, b, H - rise, 16 + d, trim)
            f.box(a - 1, H - rise - 4, 15, b + 1, H - rise, 17 + d, QL)
            f.box(a - 1, 0, 15, b + 1, 6, 17 + d, QL)
        P = curve(2, max(5, int(W / 6)))
        for i, ((xa, ya), (xb, yb)) in enumerate(zip(P, P[1:])):
            t, o = (trim, 0) if i % 2 else (QL, .6)
            for u, v in ((xa, xb), (W - xb, W - xa)): f.box(u - 1.6, max(H - rise, ya - 1.6), 15, v + 1.6, yb + 1.6, 16 + d - o, t)
        if key:
            f.box(R - 4, H - 3, 15, R + 4, H + 7, 18 + d, trim)
            f.box(R - 2, H - 1, 18 + d, R + 2, H + 5, 19 + d, "gold")
    if kind in ("glass", "door"):
        g = "glass_warm" if warm else "glass"
        lo = H - rise - 3 if kind == "door" else sill
        cols = max(2, round(W / 14))
        for i in range(int(W // st)):                    # sklo sleduje oblúk
            y = round(top((i + .5) * st))
            if y > lo: f.box(i * st, lo, 7, (i + 1) * st, y, 8, g)
        for i in range(1, cols):
            c = W * i / cols
            if top(c) > lo + 1: f.box(c - .9, lo, 5.5, c + .9, top(c), 9.5, wood)
        rows = max(1, round((H - rise - lo) / 18))
        for i in range(rows + 1):
            y = lo + (H - rise - lo) * i / rows
            f.box(0, y - (0 if i == 0 else 1.2), 5, W, y + (3 if i == 0 else 1.2), 10, wood)
        P = curve(-1, 7)
        for (xa, ya), (xb, yb) in zip(P, P[1:]):         # oblúkový rám
            for u, v in ((xa, xb), (W - xb, W - xa)): f.box(max(0, u - .6), ya - .6, 5, min(W, v + .6), yb + .6, 10, wood)
        if kind == "glass":
            f.box(-7, sill - 5, 15, W + 7, sill, 21, trim or Q)
            if sill: f.box(0, 0, 0, W, sill, 16, tex)
    if kind == "door":                                    # otvorené krídla dovnútra
        lw, lh = W / 2 - 1, H - rise - 4
        for x in (0, W - 4):
            f.box(x, 0, -lw + 4, x + 4, lh, 4, wood)
            for a, b in ((5, lh * .42), (lh * .5, lh - 5)): f.box(x - .6, a, -lw + 8, x + 4.6, b, 0, SPR)
            f.box(x - 1, lh * .45, -lw + 6, x + 5, lh * .45 + 2.5, -lw + 8.5, "gold")


@piece("biz_door")
def door(f, h=3, w=1, hood=True, tex=DOK, open=True):
    """Jednoduché drevené dvere s kamenným portálom a svetlíkom; krídlo otvorené dovnútra."""
    for dx in range(w):
        for dy in range(h): f.put(dx, dy, 0, AIR)
    W, H = w * 16, h * 16
    lh = 34 if h == 3 else H - 12
    f.box(0, lh, 4, W, lh + 3, 12, tex)
    f.box(0, lh + 3, 7, W, H, 8, "glass_warm", 8)
    for i in range(1, max(2, w * 2)): f.box(W * i / max(2, w * 2) - .8, lh + 3, 6, W * i / max(2, w * 2) + .8, H, 9, tex)
    for a, b in ((-5, 0), (W, W + 5)):
        f.box(a, 0, 14, b, H, 19, Q)
        f.box(a - 1, 0, 14, b + 1, 6, 20, QL)
        f.box(a - 1, H - 4, 14, b + 1, H, 20, QL)
    f.box(-6, H, 14, W + 6, H + 5, 20, Q)
    if hood:
        f.box(-9, H + 5, 14, W + 9, H + 8, 26, Q)
        for i in range(4): f.box(-7 + i * 3, H + 8 + i * 1.5, 14, W + 7 - i * 3, H + 9.5 + i * 1.5, 24 - i, QL)
        for a in (-7, W + 3): f.box(a, H - 2, 16, a + 4, H + 5, 23, Q)
    n = 1 if w == 1 else 2
    for s in range(n):
        lw = W / n
        x = 0 if s == 0 else W - 3
        f.box(x, 0, 4 - lw + 1, x + 3, lh, 5, tex)
        for a, b in ((4, 14), (17, lh - 3)): f.box(x - .6, a, 7 - lw + 1, x + 3.6, b, 2, SPR)
        f.box(x - 1.4, 15, 6 - lw, x + 4.4, 17, 8 - lw, "gold")


@piece("biz_window")
def shopfront(f, w, h=3, awn=True, warm=True, tex=DOK):
    """Výklad w×h blokov: kazetový sokel, veľké sklo, nadsvetlík, voliteľná pruhovaná markíza."""
    for dx in range(w):
        for dy in range(h): f.put(dx, dy, 0, AIR)
    W, H = w * 16, h * 16
    f.box(0, 0, 3, W, 10, 15, tex)
    for i in range(w): f.box(i * 16 + 2, 2, 15, i * 16 + 14, 8, 16, SPR); f.box(i * 16 + 5, 3.6, 16, i * 16 + 11, 6.4, 16.6, "gold_dark")
    f.box(-1, 10, 2, W + 1, 12, 18, tex)
    f.box(0, 12, 8, W, H, 9, "glass")
    f.box(0, H - 3, 5, W, H, 13, tex)
    f.box(0, H - 14, 6, W, H - 12, 12, tex)
    for i in range(w * 2 + 1):
        x = i * 8
        a, b = max(0, x - 1), min(W, x + 1)
        if i % 2 == 0 or i in (0, w * 2): f.box(a - (0 if a == 0 else .5), 12, 6, b + (0 if b == W else .5), H, 12, tex)
        else: f.box(x - .6, H - 12, 7, x + .6, H, 11, tex)
    if awn: awning(f.at(0, h - 1, 1), W, 8)


@piece("biz_window")
def awning(f, W, y=8, d=16, a="blue", b="white"):
    """Pruhovaná markíza s oblúčikmi; f = blok pred stenou."""
    n = max(3, round((W + 8) / 8))
    s = (W + 8) / n
    for i in range(n):
        x, t = -4 + i * s, (a if i % 2 == 0 else b)
        for k in range(4): f.box(x, y + 6 - k * 2, k * d / 4, x + s, y + 8 - k * 2, (k + 1) * d / 4 + .5, t)
        f.box(x, y - 4, d - .4, x + s, y + 1, d + .6, t)
        f.box(x + 1.2, y - 5.5, d - .4, x + s - 1.2, y - 4, d + .6, t)
    f.box(-4, y + 8, 0, W + 4, y + 9.5, 2, "gold_dark")


@piece("biz_window")
def oriel(f, w, h, d=12, tex=Q, roof_tex="slate_roof"):
    """Arkier w×h blokov vystupujúci o d px, na konzole, so strieškou; stenu za ním otvorí."""
    for dx in range(w):
        for dy in range(h): f.put(dx, dy, 0, AIR)
    W, H = w * 16, h * 16
    for i in range(5): f.box(4 + 0 - i * 1.6 + 4, -20 + i * 4, 15, W - 8 + i * 1.6, -16 + i * 4, 16 + (i + 1) * d / 5, QL if i % 2 else tex)
    f.box(-1, 0, 14, W + 1, 12, 16 + d, tex)
    for i in range(w): f.box(i * 16 + 2.5, 2.5, 16 + d, i * 16 + 13.5, 10, 17 + d, "blue"); f.box(i * 16 + 6, 5, 17 + d, i * 16 + 10, 7.5, 17.6 + d, "gold")
    f.box(-3, 12, 14, W + 3, 14, 18 + d, QL)
    f.box(0, 14, 15 + d - 2, W, H - 6, 15 + d - 1, "glass")
    for a in (0, W - 1): f.box(a, 14, 16, a + 1, H - 6, 14 + d, "glass")
    for i in range(w * 2 + 1):
        x = min(max(i * 8, 1.2), W - 1.2)
        f.box(x - 1.2, 14, 13 + d, x + 1.2, H - 6, 16 + d, DOK)
    f.box(0, H - 20, 13.5 + d, W, H - 18, 15.6 + d, DOK)
    for a in (0, W - 2): f.box(a, 14, 14, a + 2, H - 6, 17, DOK)
    f.box(-2, H - 6, 0, W + 2, H, 17 + d, tex)
    f.box(-4, H, 14, W + 4, H + 3, 20 + d, QL)
    for i in range(5): f.box(-2 + i * 3, H + 3 + i * 3, 14, W + 2 - i * 3, H + 6 + i * 3, 18 + d - i * d / 5, roof_tex)


# ---------------------------------------------------------------- drobná architektúra
@piece("biz_trim")
def railing(f, L, tex="iron_dark", rail="gold", y=0, h=15, z0=0):
    """Kované zábradlie dlhé L px; z0 = posun od osi bloku."""
    if z0: f.box(0, h - 2, 0, L, h, 2.4, rail); f.box(0, 1, .4, L, 2.4, 1.8, tex); [f.box(i * 4 + 1.4, 0, .6, i * 4 + 2.6, h - 2, 1.8, tex) for i in range(L // 4)]; return
    f.box(0, y + h - 2, 7, L, y + h, 9.4, rail)
    f.box(0, y + 1, 7.4, L, y + 2.4, 8.8, tex)
    n = max(1, round(L / 5))
    for i in range(n + 1):
        x = min(max(L * i / n, .6), L - .6)
        f.box(x - .6, y, 7.6, x + .6, y + h - 2, 8.8, tex)
        if i % 3 == 1: f.box(x - 1.4, y + 6, 7.2, x + 1.4, y + 8.6, 9.2, rail)


class Shallow(Frame):
    """Rámec, ktorý oreže zadnú časť kvádrov (aby vikier nevisel v podkroví)."""
    back = -14

    def box(self, x0, y0, z0, x1, y1, z1, *a): Frame.box(self, x0, y0, max(z0, self.back), x1, y1, z1, *a)


def dormer(f, back=-14):
    """Vikier na strmej streche; back = hĺbka za priečelím v pixeloch (menej strmá strecha potrebuje viac)."""
    g = Shallow(f.x, f.y, f.z, f.f)
    g.back = back
    n = len(kit.boxes)
    parts.dormer(g)
    kit.boxes[n:] = [q for b in kit.boxes[n:] for q in above_roof(b)]


def above_roof(b, step=4):
    """Kváder rozrezaný po `step` px, bez častí pod rovinou strechy (v podkroví by viseli)."""
    x0, y0, z0, x1, y1, z1, *rest = b
    if rest[2]: return [b]
    out = {}
    for i in range(math.floor(x0 / step), math.ceil(x1 / step)):
        for j in range(math.floor(z0 / step), math.ceil(z1 / step)):
            c = ((i + .5) * step, (j + .5) * step)
            pts = [(i * step + u, j * step + v) for u in (.01, step - .01) for v in (.01, step - .01)]
            low = None
            for reg, at, Y, t in sada.tops:
                if (math.floor(c[0] / 16), math.floor(c[1] / 16)) not in reg: continue
                h = [(Y + at(x / 16, z / 16)) * 16 for x, z in pts]
                e = min(max(h) - t * 16 + 1, min(h) - .5)
                if low is None or e > low: low = e
            out[i, j] = y0 if low is None else max(y0, round(low * 2) / 2)
    res = []                                                  # rovnaké výšky spojiť do pásov
    for along in (0, 1):
        run = {}
        for (i, j), y in out.items(): run.setdefault((i if along else j), {})[j if along else i] = y
        got = []
        for k, line in run.items():
            a = None
            for m in sorted(line):
                if a is not None and line[m] == line[a[0]]: a[1] = m; continue
                if a: got.append((k, *a, line[a[0]]))
                a = [m, m]
            got.append((k, *a, line[a[0]]))
        merged = {}
        for k, a, e, y in sorted(got):
            q = merged.setdefault((a, e, y), [])
            if q and q[-1][1] == k - 1: q[-1][1] = k
            else: q.append([k, k])
        boxes = [((p, a, q, e) if along else (a, p, e, q)) + (y,) for (a, e, y), ks in merged.items() for p, q in ks]
        if not res or len(boxes) < len(res): res = boxes
    return [(max(x0, i * step), y, max(z0, j * step), min(x1, (k + 1) * step), y1, min(z1, (l + 1) * step), *rest) for i, j, k, l, y in res if y < y1]


def chimney(x, z, y0, y1, w=1, d=1, tex="polished_tuff"):
    cells = [(-a if kit._mirror else a, b) for a in range(x, x + w) for b in range(z, z + d)]
    while any(is_roof((a, y0 - 1, b)) for a, b in cells): y0 -= 1      # murivo až pod strechu, inak ostane diera
    down = y0
    while y0 - down < 9 and not any((a, down - 1, b) in sada.items or blocks.get((a, down - 1, b), AIR) != AIR for a, b in cells): down -= 1
    if y0 - down < 9 and all(_full(blocks.get((a, down - 1, b), AIR)) for a, b in cells): y0 = down             # komín stojí na podlahe podkrovia, nevisí v streche
    fill(x, y0, z, x + w - 1, y1, z + d - 1, tex)
    f = Frame(x, y1, z)
    f.box(-2, 8, -2, w * 16 + 2, 12, d * 16 + 2, Q)
    f.box(-1, 5, -1, w * 16 + 1, 8, d * 16 + 1, QL)
    for i in range(w):
        for j in range(d): f.box(i * 16 + 4, 16, j * 16 + 4, i * 16 + 12, 24, j * 16 + 12, "terra")


def flight(x, y, z, d, n, mat="spruce", w=1, rail=True, under=True):
    """Schody: n stupňov smerom d, každý o blok vyššie. Šírka w doprava od smeru."""
    dx, dz = {"e": (1, 0), "w": (-1, 0), "s": (0, 1), "n": (0, -1)}[d]
    fx = {"e": "east", "w": "west", "s": "south", "n": "north"}
    op = {"e": "west", "w": "east", "s": "north", "n": "south"}
    for i in range(n):
        for j in range(w):
            a, c = x + dx * i - dz * j, z + dz * i + dx * j
            put(a, y + i, c, f"{mat}_stairs[facing={fx[d]},half=bottom]")
            if under and i: put(a, y + i - 1, c, f"{mat}_stairs[facing={op[d]},half=top]")


def beams(x0, z0, x1, z1, y, axis="x", every=3, tex=DOK, h=6):
    """Stropné trámy pod doskou (y = blok pod stropom)."""
    if axis == "x":
        for z in range(z0, z1 + 1, every): Frame(x0, y, z).box(0, 16 - h, 5, (x1 - x0 + 1) * 16, 16, 11, tex)
    else:
        for x in range(x0, x1 + 1, every): Frame(x, y, z0).box(5, 16 - h, 0, 11, 16, (z1 - z0 + 1) * 16, tex)


LATE = []


def fitout(x0, z0, x1, z1, y0, y1, plaster="cream", dado=13, crown=True, sides="nswe", cells=None):
    """Omietka, drevené obloženie a stropná lišta miestnosti (vnútorné bunky, alebo ľubovoľná množina `cells`). Robí sa až po oknách a dverách, tie vynechá."""
    S = cells or {(x, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)}

    def run():
        for x, z in sorted(S):
            for k, (dx, dz, fc) in {"n": (0, -1, "s"), "s": (0, 1, "n"), "w": (-1, 0, "e"), "e": (1, 0, "w")}.items():
                if k not in sides or (x + dx, z + dz) in S: continue
                for j in range(y1 - y0 + 1):
                    f, c = Frame(x, y0 + j, z, fc), (x, y0 + j, z)
                    if not _full(get(x + dx, y0 + j, z + dz) or "air_glass") or (c in blocks and "stairs" not in blocks[c]): continue
                    if j == 0 and dado:
                        f.box(0, 0, 0, 16, dado, 1, DOK); f.box(2.5, 3, 1, 13.5, dado - 3, 1.6, SPR); f.box(0, dado, 0, 16, dado + 1.5, 2, SPR)
                        if plaster: f.box(0, dado + 1.5, 0, 16, 16, .8, plaster)
                    elif plaster: f.box(0, 0, 0, 16, 16, .8, plaster)
                    if crown and j == y1 - y0: f.box(0, 12, 0, 16, 16, 3, SPR); f.box(0, 11, 0, 16, 12, 2, "gold_dark")
    LATE.append(run)


@piece("biz_lamp")
def ceiling_lamp(f, style, chain=0):
    """Stropné svietidlo: lantern (lampáš), globe (mliečna guľa), ring (kruh sviečok), basket (kovaný kôš)."""
    if style == "globe":
        f.oct(8, 8, 3, 14.6, 16, "gold_dark"); f.oct(8, 8, .8, 11 - chain, 14.6, "gold")
        for r, a, b in ((2.4, 10, 11), (4, 8.6, 10), (4.8, 5, 8.6), (4, 3.4, 5), (2.4, 2.4, 3.4)): f.oct(8, 8, r, a - chain, b - chain, "wax", 15)
        f.oct(8, 8, 1, 1.4 - chain, 2.4 - chain, "gold")
    elif style == "ring":
        f.box(7.5, 5 - chain, 7.5, 8.5, 16, 8.5, "iron_dark"); f.oct(8, 8, 2, 14.8, 16, "iron_dark")
        for a, b, c, d in ((0, 0, 16, 1.6), (0, 14.4, 16, 16), (0, 1.6, 1.6, 14.4), (14.4, 1.6, 16, 14.4)): f.box(a, 4 - chain, b, c, 6 - chain, d, "iron_dark")
        f.box(1.6, 4.4 - chain, 7.4, 14.4, 5.6 - chain, 8.6, "iron_dark"); f.box(7.4, 4.4 - chain, 1.6, 8.6, 5.6 - chain, 14.4, "iron_dark")
        for x, z in ((1, 1), (15, 1), (1, 15), (15, 15), (8, .8), (8, 15.2), (.8, 8), (15.2, 8)): f.box(x - .9, 6 - chain, z - .9, x + .9, 9 - chain, z + .9, "wax", 10); f.box(x - .5, 9 - chain, z - .5, x + .5, 10.6 - chain, z + .5, "flame", 15)
    elif style == "basket":
        f.oct(8, 8, 2.4, 14.8, 16, "iron_dark"); f.oct(8, 8, .8, 10 - chain, 14.8, "iron_dark"); f.oct(8, 8, 5.4, 9 - chain, 10 - chain, "iron_dark"); f.oct(8, 8, 3.6, 4 - chain, 9 - chain, "glow", 15)
        for x, z in ((3, 6), (3, 9), (12, 6), (12, 9), (6, 3), (9, 3), (6, 12), (9, 12)): f.box(x, 2.6 - chain, z, x + 1, 9 - chain, z + 1, "iron_dark")
        f.oct(8, 8, 4.6, 2 - chain, 3 - chain, "iron_dark")
    else:
        hanging_lamp.raw(f, chain)


# ---------------------------------------------------------------- zariadenie
@piece("biz_seat")
def chair(f, tex="velvet"):
    f.box(3, 7, 3, 13, 9, 13, tex)
    f.box(3, 6, 3, 13, 7, 13, DOK)
    for x in (3, 11.5):
        for z in (3, 11.5): f.box(x, 0, z, x + 1.5, 6, z + 1.5, DOK)
        f.box(x, 7, 2, x + 1.5, 22, 3.5, DOK)
    f.box(4.5, 12, 2.2, 11.5, 20, 3.4, tex)
    f.box(3, 20, 1.8, 13, 22, 3.6, SPR)


@piece("biz_seat")
def armchair(f, tex="velvet"):
    f.box(1, 2, 2, 15, 8, 15, tex)
    f.box(3.5, 8, 5, 12.5, 10, 15.4, tex)
    f.box(1, 8, 1, 15, 21, 5, tex)
    f.box(2, 21, 1.4, 14, 22.5, 4.6, "gold_dark")
    for x in (.5, 12.5): f.box(x, 4, 3, x + 3, 13, 15, tex); f.box(x - .2, 13, 3, x + 3.2, 14, 15.4, SPR)
    for x in (4, 7.4, 10.8): f.box(x, 14, 5, x + 1.2, 15.2, 5.5, "gold")
    for x in (1.5, 12.5):
        for z in (3, 12): f.box(x, 0, z, x + 2, 2, z + 2, DOK)


def desk(f, w=2, lamp=True, seat=True):
    """Pracovný stôl s priehradkami; f = ľavý blok, stolička je za ním (z menšie)."""
    desk_top(f, w, lamp)
    if seat: chair(f.at(w // 2 - (1 if w % 2 == 0 else 0) if w > 1 else 0, 0, -1))


@piece("biz_table")
def desk_top(f, w, lamp):
    W = w * 16
    f.box(0, 13, 1, W, 15.5, 15, "wood_light")
    f.box(1, 0, 2, 11, 13, 14, DOK)
    f.box(W - 11, 0, 2, W - 1, 13, 14, DOK)
    f.box(11, 4, 12, W - 11, 13, 13.5, SPR)
    for a in (1, W - 11):
        f.box(a + 1, 2, 14, a + 9, 11, 14.7, SPR)
        for y in (3, 7): f.box(a + 1.5, y, 1.4, a + 8.5, y + 3.2, 2, SPR); f.box(a + 4, y + 1, .8, a + 6, y + 2, 1.4, "gold")
    f.box(W / 2 - 5, 15.5, 4, W / 2 + 5, 15.9, 11, "paper")
    f.box(W / 2 - 3, 15.9, 5.5, W / 2 + 3, 16, 6, "ink"); f.box(W / 2 - 3, 15.9, 7.5, W / 2 + 2, 16, 8, "ink")
    f.box(W - 9, 15.5, 5, W - 3, 18, 11, "leather"); f.box(W - 8.5, 18, 5.5, W - 3.5, 20, 10.5, "red")
    f.box(W / 2 + 6, 15.5, 11, W / 2 + 8, 17.5, 13, "ink")
    if lamp: desk_lamp(f, 6, 15.5, 8)


def meeting(f, n, lamp=True):
    """Rokovací stôl dlhý n blokov so stoličkami z oboch strán (stoličky v radoch z = -1 a +1)."""
    meeting_top(f, n)
    for i in range(n):
        chair(f.at(i, 0, -1))
        g = f.at(i, 0, 1)
        chair(Frame(g.x, g.y, g.z, {"s": "n", "n": "s", "e": "w", "w": "e"}[g.f]))


@piece("biz_table")
def meeting_top(f, n):
    W = n * 16
    f.box(-3, 13, -1, W + 3, 15.5, 17, "wood_light")
    f.box(-2, 12, 0, W + 2, 13, 16, "gold_dark")
    f.box(4, 0, 3, 10, 12, 13, DOK); f.box(W - 10, 0, 3, W - 4, 12, 13, DOK)
    f.box(8, 3, 6, W - 8, 6, 10, DOK)
    for i in range(n):
        for a, b in ((0, 4), (12, 16)): f.box(i * 16 + 4, 15.5, a + .5, i * 16 + 12, 15.8, b + .5 - 1, "paper")
    f.oct(W / 2, 8, 2.5, 15.5, 20, "blue"); f.oct(W / 2, 8, 3.5, 20, 24, "leaf"); f.box(W / 2 - 1, 24, 7, W / 2 + 1, 26, 9, "bloom_white")


@piece("biz_table")
def round_table(f, r=9, item="papers"):
    f.oct(8, 8, 5, 0, 1.5, DOK); f.oct(8, 8, 1.6, 1.5, 12, DOK)
    f.oct(8, 8, r, 12, 14, "wood_light"); f.oct(8, 8, r - 1, 11, 12, "gold_dark")
    if item == "papers": f.box(3, 14, 4, 9, 14.4, 12, "paper"); f.oct(12, 6, 1.6, 14, 17, "white")
    if item == "lamp": desk_lamp(f, 8, 14, 8)
    if item == "coins": coins(f, 5, 3, 14, 4, 12)


@piece("biz_glow")
def fireplace(f, h=5):
    """Kozub 3 bloky široký, na stene (z = 0); f = ľavý blok, výška výmurovky h blokov."""
    f.box(2, 0, 0, 12, 26, 12, QL); f.box(36, 0, 0, 46, 26, 12, QL)
    f.box(12, 0, 0, 36, 26, 2, "soot"); f.box(0, 0, 0, 48, 2, 17, "marble_dark")
    f.box(2, 26, 0, 46, 32, 13, QL); f.box(-1, 32, 0, 49, 35, 16, Q)
    f.box(20, 27, 13, 28, 31, 14, "gold")
    for a in (4, 38): f.box(a, 3, 12, a + 6, 24, 13, Q); f.box(a - 1, 24, 12, a + 7, 26, 14, Q)
    for a, z in ((15, 5), (22, 7), (18, 3)): f.box(a, 2, z, a + 12, 5, z + 3, "wood_v")
    for a, y in ((17, 9), (22, 13), (27, 8)): f.box(a, 4, 4, a + 4, y, 7, "ember", 15); f.box(a + 1, 4, 7, a + 3, y - 3, 8, "flame", 15)
    f.box(6, 35, 0, 42, h * 16, 6, QL); f.box(4, h * 16 - 4, 0, 44, h * 16, 9, Q)
    f.oct(9, 10, 2, 35, 41, "gold"); f.oct(39, 10, 2, 35, 41, "gold")
    painting(f, 28, 26, 10, 39, "land", z=6)
    light(*f.cell(1, 0, 1), 13)


@piece("biz_decor")
def painting(f, w, h, x=0, y=0, kind="land", z=0, seed=1):
    """Obraz w×h px v zlatom ráme: krajina, loď, portrét, graf, mapa."""
    f.box(x, y, z, x + w, y + h, z + 1, "gold_dark")
    for a, b, c, d in ((x, y, x + w, y + 2), (x, y + h - 2, x + w, y + h), (x, y, x + 2, y + h), (x + w - 2, y, x + w, y + h)): f.box(a, b, z, c, d, z + 2, "gold")
    X, Y, W, H, Z = x + 2, y + 2, w - 4, h - 4, z + 1
    R = random.Random(seed)
    if kind in ("land", "ship", "house"):
        f.box(X, Y, Z, X + W, Y + H, Z + .3, "sky")
        if kind == "ship":
            f.box(X, Y, Z, X + W, Y + H * .35, Z + .5, "sea")
            m = X + W / 2
            f.box(m - 7, Y + H * .3, Z, m + 7, Y + H * .3 + 3, Z + .8, "wood_v"); f.box(m - .5, Y + H * .3, Z, m + .5, Y + H * .85, Z + .7, "wood_v")
            f.box(m + .5, Y + H * .45, Z, m + 6, Y + H * .8, Z + .7, "white"); f.box(m - 5, Y + H * .45, Z, m - .5, Y + H * .7, Z + .7, "white")
        else:
            i = 0
            while i < W:
                q = min(3, W - i)
                f.box(X + i, Y, Z, X + i + q, Y + H * (.3 + .16 * math.sin(i / 5 + seed)), Z + .5, "land"); i += 3
            f.box(X + W * .6, Y + 2, Z, X + W * .6 + 6, Y + H * .45, Z + .8, "leaf_dark" if kind == "land" else "terra")
    elif kind == "portrait":
        f.box(X, Y, Z, X + W, Y + H, Z + .3, "teal")
        m = X + W / 2
        f.box(m - 5, Y, Z, m + 5, Y + H * .4, Z + .6, "ink"); f.box(m - 1.5, Y + H * .3, Z, m + 1.5, Y + H * .42, Z + .8, "white")
        f.box(m - 3, Y + H * .42, Z, m + 3, Y + H * .75, Z + .8, "skin"); f.box(m - 3.5, Y + H * .7, Z, m + 3.5, Y + H * .85, Z + 1, "wood_v")
    elif kind == "chart":
        f.box(X, Y, Z, X + W, Y + H, Z + .3, "paper")
        y0 = H * .3
        for i in range(int(W // 2) - 1):
            y1 = max(2, min(H - 3, y0 + R.uniform(-2, 2.8)))
            f.box(X + 1 + i * 2, Y + min(y0, y1), Z, X + 3 + i * 2, Y + max(y0, y1) + 1.2, Z + .8, "blue"); y0 = y1
        for i in (1, 2, 3): f.box(X + 1, Y + H * i / 4, Z, X + W - 1, Y + H * i / 4 + .4, Z + .5, "gold_dark")
    elif kind == "map":
        f.box(X, Y, Z, X + W, Y + H, Z + .3, "sea")
        for _ in range(int(W * H / 60)):
            a, b, c, d = R.uniform(0, W - 8), R.uniform(0, H - 6), R.uniform(4, 8), R.uniform(3, 6)
            f.box(X + a, Y + b, Z, X + a + c, Y + b + d, Z + .6, R.choice(("land", "land", "sand_shade")))
        for _ in range(int(W / 8)):
            a, b = R.uniform(1, W - 3), R.uniform(1, H - 3)
            f.box(X + a, Y + b, Z, X + a + 1.6, Y + b + 1.6, Z + 1.8, "red")


@piece("biz_decor")
def price_board(f, w, h, title="BURZA", seed=2, live=True):
    """Veľká tabuľa cien: 5 × 3 je skutočná Kurzová tabuľa so živými číslami, iné rozmery sú tvarovaná maketa."""
    if live and (w, h) == (5, 3): return panel(f.at(2, 0, 0), "exchange", 5, 3)
    W, H = w * 16, h * 16
    f.box(-3, -3, 0, W + 3, H + 3, 2, DOK)
    f.box(0, 0, 2, W, H, 2.6, "chalk")
    for a, b, c, d in ((-3, -3, W + 3, 0), (-3, H, W + 3, H + 3), (-3, 0, 0, H), (W, 0, W + 3, H)): f.box(a, b, 2, c, d, 4, "gold_dark")
    t = text(title, 1 if W < 120 else 2)
    f.relief(t, (W - t.size[0]) / 2, H - 2, 2.6, 3.2, "gold_lit")
    R, top = random.Random(seed), H - t.size[1] - 6
    f.box(4, top, 2.6, W - 4, top + 1, 3, "gold_dark")
    rows = int(top // 7)
    for i in range(rows):
        y = top - 6 - i * 7
        if y < 2: break
        f.box(4, y, 2.6, 4 + R.randint(10, 20), y + 3, 3, "paper")
        up = R.random() < .62
        c = "up" if up else "down"
        x, v = W * .32, 1.5
        while x < W * .72:
            nv = max(0, min(4, v + R.choice((-1, 0, 1, 1) if up else (-1, -1, 0, 1))))
            f.box(x, y + min(v, nv), 2.6, x + 3, y + max(v, nv) + 1, 3.1, c); v = nv; x += 3
        f.box(W * .78, y, 2.6, W * .78 + R.randint(6, 10), y + 3, 3, c)
        f.box(W - 9, y + (0 if not up else 1), 2.6, W - 5, y + (2 if not up else 3), 3.2, c)


@piece("biz_shelf")
def filing(f, w=1, h=2):
    """Kartotéka: zásuvky s mosadznými úchytmi."""
    W, H = w * 16, h * 16
    f.box(0, 0, 0, W, H, 10, DOK); f.box(-.5, H - 1.5, 0, W + .5, H, 11, SPR)
    for i in range(w * 2):
        for j in range(h * 3):
            x, y = i * 8, j * 5
            if y + 5 > H - 2: continue
            f.box(x + .7, y + 1, 10, x + 7.3, y + 5, 10.8, "wood_light"); f.box(x + 2, y + 3, 10.8, x + 6, y + 4.4, 11, "paper"); f.box(x + 3.2, y + 1.6, 10.8, x + 4.8, y + 2.6, 11.5, "gold")


@piece("biz_safe")
def safe(f, w=2, h=2):
    """Kovaný trezor na kolese; f = ľavý blok pri stene."""
    W, H = w * 16, h * 16
    f.box(1, 2, 0, W - 1, H, 14, "iron_dark"); f.box(3, 4, 14, W - 3, H - 2, 15.4, "iron")
    for a in (4, W - 6):
        for b in (5, H - 5): f.box(a, b, 15.4, a + 2, b + 2, 16, "gold")
    c = (W / 2, H / 2 + 1)
    f.relief(circle_img(14, 4.6, 7), c[0] - 7, c[1] + 7, 16.4, 17.4, "gold")
    f.box(c[0] - 6, c[1] - .7, 15.4, c[0] + 6, c[1] + .7, 17, "gold"); f.box(c[0] - .7, c[1] - 6, 15.4, c[0] + .7, c[1] + 6, 17, "gold")
    for y in (H * .25, H * .7): f.box(0, y, 10, 3, y + 5, 16, "steel")
    f.box(1, 0, 1, 5, 2, 13, "iron"); f.box(W - 5, 0, 1, W - 1, 2, 13, "iron")


@piece("biz_decor")
def globe(f):
    f.oct(8, 8, 5, 0, 1.5, DOK); f.oct(8, 8, 1.4, 1.5, 8, "gold_dark")
    for k, r in enumerate((3, 5, 6.2, 6.6, 6.2, 5, 3)): f.oct(8, 8, r, 9 + k * 2, 11 + k * 2, "sea" if k % 3 else "land")
    for a in (0, 14.6): f.box(a, 9, 7.2, a + 1.4, 22, 8.8, "gold")
    f.box(0, 7.5, 7.2, 16, 9, 8.8, "gold"); f.box(3, 13, 13, 9, 18, 14.8, "land"); f.box(9, 11, 1.2, 13, 16, 3, "land")


@piece("biz_decor")
def tall_clock(f):
    f.box(3, 0, 1, 13, 5, 11, DOK); f.box(4, 5, 1, 12, 26, 9, SPR); f.box(5.5, 7, 9, 10.5, 24, 9.6, "glass"); f.box(7.5, 10, 8.9, 8.5, 22, 9.2, "gold"); f.oct(8, 9, 1.8, 9, 12, "gold")
    f.box(2.5, 26, 1, 13.5, 38, 11, DOK); f.relief(circle_img(9, 0, 4.5), 3.5, 36.5, 11, 11.6, "white"); f.box(7.6, 32, 11.6, 8.4, 35, 12, "ink"); f.box(8, 31.6, 11.6, 10.4, 32.4, 12, "ink")
    f.box(1.5, 38, 0, 14.5, 40, 12, SPR); f.oct(8, 6, 1.6, 40, 44, "gold")


@piece("biz_decor")
def bell(f, s=1.0, frame=True):
    """Bronzový zvon; f = blok zvona."""
    for a, b, r in ((0, 3, 7.4), (3, 6, 6.2), (6, 11, 5.2), (11, 13, 3.6)): f.oct(8, 8, r * s, a * s, b * s, "gold")
    f.oct(8, 8, 6.6 * s, 1.2 * s, 2 * s, "gold_dark"); f.box(7, 13 * s, 7, 9, 13 * s + 3, 9, "iron_dark"); f.oct(8, 8, 1.6, -3, 0, "iron_dark")
    if frame:
        for x in (-2, 16): f.box(x, -22, 6, x + 2, 19, 10, DOK)
        f.box(-3, 16, 5.5, 19, 19, 10.5, DOK)


@piece("biz_decor")
def ship_model(f):
    """Model lode vo vitríne na podstavci."""
    f.box(0, 0, 2, 32, 12, 14, DOK); f.box(-1, 12, 1, 33, 14, 15, SPR); f.box(3, 3, 14, 29, 9, 14.6, "gold_dark")
    for a, b, y in ((9, 23, 16), (6, 26, 18), (4, 28, 20)): f.box(a, y, 6, b, y + 2, 10, "wood_v")
    f.box(4, 22, 6, 9, 24, 10, "wood_light"); f.box(28, 21, 7.4, 32, 22, 8.6, "wood_light")
    for x, h in ((10, 38), (17, 42), (24, 36)):
        f.box(x - .5, 20, 7.5, x + .5, h, 8.5, "wood_v")
        for y0, w in ((25, 3.4), (31, 2.6)): f.box(x - w, y0, 7, x + w, y0 + 4.5, 9, "white")
        f.box(x, h - 2, 7.6, x + 3, h, 8.4, "blue")
    for a, b in ((0, 1), (31, 32)): f.box(a, 14, 2, b, 44, 3, "gold_dark"); f.box(a, 14, 13, b, 44, 14, "gold_dark")
    f.box(1, 14, 2.4, 31, 43, 2.8, "glass"); f.box(1, 14, 13.2, 31, 43, 13.6, "glass"); f.box(0, 43, 2, 32, 45, 14, SPR)


def hedge(x0, z0, x1, z1, y=0):
    fill(x0, y, z0, x1, y, z1, lambda x, yy, z: ("azalea_leaves[persistent=true]", "flowering_azalea_leaves[persistent=true]", "azalea_leaves[persistent=true]")[hsh(x, 3, z) % 3])


def bed(x0, z0, x1, z1):
    """Kvetinový záhon s kamenným lemom."""
    fill(x0, -1, z0, x1, -1, z1, "grass_block")
    for k, (f, L) in faces(x0, z0, x1, z1).items(): f.box(0, 0, 12, L * 16, 5, 16, Q)
    fill(x0, 0, z0, x1, 0, z1, lambda x, y, z: ("red_tulip", "white_tulip", "cornflower", "azure_bluet", "allium", "short_grass", "oxeye_daisy", "flowering_azalea_leaves[persistent=true]")[hsh(x, 11, z) % 8])


def tree(x, z, h=None, r=2.9):
    R = random.Random(x * 7 + z)
    h = h or R.randint(4, 5)
    for dx in range(-3, 4):
        for dy in range(-1, 4):
            for dz in range(-3, 4):
                if dx * dx + dz * dz + (dy - 1) ** 2 * 1.6 < r * r + R.uniform(-1.5, 1): put(x + dx, h + dy, z + dz, "oak_leaves[persistent=true]")
    fill(x, 0, z, x, h, z, "oak_log[axis=y]")


def cypress(x, z, h=6):
    f = Frame(x, 0, z)
    f.oct(8, 8, 2, 0, 6, "wood_v")
    n = h * 2
    for k in range(n):
        t = (k + .5) / n
        f.oct(8, 8, max(1.5, 8.5 * math.sin(math.pi * min(1, .22 + t * .78)) ** .8), 6 + k * 8, 14 + k * 8, "leaf_dark" if k % 2 else "leaf")


PAVE = mix(("polished_andesite", 62), ("smooth_stone", 38))


def street(x0, z0, x1, z1, mat=PAVE, curb=True):
    """Dlažba pred domom a úzky chodník okolo."""
    fill(x0, -1, z0, x1, -1, z1, mat)


def meadow(R=34):
    for x in range(-R, R + 1):
        for z in range(-R, R + 1):
            if (x, -1, z) in blocks or (x, 0, z) in blocks: continue
            h = hsh(x, 13, z)
            if h < 16: put(x, 0, z, "short_grass" if h < 13 else ("dandelion", "poppy", "cornflower")[h % 3])


def npc(x, y, z, yaw, prof="librarian", typ="plains", level=3):
    if kit._mirror: x, yaw = -x, -yaw
    kit.entities.append(f"ENT {x} {y} {z} minecraft:villager {{NoAI:1b,Silent:1b,Rotation:[{yaw}f,0f],VillagerData:{{profession:\"minecraft:{prof}\",level:{level},type:\"minecraft:{typ}\"}}}}")


# ---------------------------------------------------------------- skutočné bloky modu
def mod(f, name, dx=0, dy=0, dz=0, **st):
    face = {"s": "south", "n": "north", "e": "east", "w": "west"}[f.f]
    f.put(dx, dy, dz, f"realms_economy:{name}[facing={face}" + "".join(f",{k}={v}" for k, v in st.items()) + "]")


def atm(f):
    """Bankomat banky hráča vo výklenku s rámom a mincou; f = spodný blok steny."""
    mod(f, "player_bank_atm", half="lower"); mod(f, "player_bank_atm", dy=1, half="upper")
    for a, b in ((-4, 0), (16, 20)): f.box(a, 0, 15, b, 34, 19, Q)
    f.box(-6, 34, 15, 22, 38, 22, Q)
    for i in range(3): f.box(-5 + i * 4, 38 + i * 2, 15, 21 - i * 4, 40 + i * 2, 21, QL)
    light(*f.cell(0, 1, 1), 11)


def panel(f, name, cols, rows):
    """Viacblokový panel modu (kurzová tabuľa, mapový stôl…); f = spodný stredný blok."""
    for p in range(cols * rows): mod(f, name, dx=-(p % cols - cols // 2), dy=p // cols, part=p)


def vault_door(f):
    """Zatvorené kruhové dvere trezora v stene (otvor 5×5, f = jeho stred, podlaha 2 bloky pod stredom)."""
    for dx in range(-2, 3):
        for dy in range(-2, 3): f.put(dx, dy, 0, AIR)
    vault_frame(f)
    n = len(kit.boxes)
    vault_disc()
    for x0, y0, z0, x1, y1, z1, t, em, rot, _ in kit.loose_models["vault_disc"][1]: _box(f, x0, y0, z0, x1, y1, z1, t, em, rot)
    for d in (kit.anchors, kit.ghosts): d.clear()


@piece("biz_window")
def office_window(f, w, h, wood="iron_dark", lit=False, spandrel=True):
    """Pásové okno bez ostenia: rám, stredná priečka, farebný parapetný panel pod ním."""
    for dx in range(w):
        for dy in range(h): f.put(dx, dy, 0, AIR)
    W, H = w * 16, h * 16
    f.box(0, 0, 7, W, H, 8, "glass_warm" if lit else "glass")
    for a, b in ((0, 2), (W - 2, W)): f.box(a, 0, 5, b, H, 11, wood)
    for a, b in ((0, 2), (H - 2, H)): f.box(2, a, 5, W - 2, b, 11, wood)
    for i in range(1, w): f.box(i * 16 - .9, 2, 6, i * 16 + .9, H - 2, 10, wood)
    f.box(2, H * .68, 6, W - 2, H * .68 + 1.4, 10, wood)
    if spandrel:
        f.box(0, -16, 16, W, 0, 17, "blue_dark")
        f.box(2, -14, 17, W - 2, -2, 17.7, "blue")
        for i in range(w): f.box(i * 16 + 6, -11, 17.7, i * 16 + 10, -5, 18.4, "gold")
        f.box(0, -1.5, 14, W, 1, 19, Q)


def pier(f, h, w=8, d=5, x=8, tex=Q, base=True, cap=True, y=0):
    """Priebežný zvislý pilier cez viac poschodí; h v blokoch, x = os v px."""
    H = h * 16
    f.box(x - w / 2, y, 15, x + w / 2, H, 16 + d, tex)
    f.box(x - w / 2 + 2, y, 16 + d, x + w / 2 - 2, H, 17 + d, QL)
    if base: f.box(x - w / 2 - 1.5, y, 15, x + w / 2 + 1.5, y + 12, 18 + d, QL)
    if cap:
        f.box(x - w / 2 - 1.5, H - 6, 15, x + w / 2 + 1.5, H, 18 + d, QL)
        f.box(x - w / 2 - .5, H - 9, 15, x + w / 2 + .5, H - 6, 17.6 + d, "gold")


def lamps(y, pts, chain=10, l=14):
    for x, z in pts: hanging_lamp(Frame(x, y, z), chain)


def counter_sign(f, W, t, y=56):
    """Tabuľa služby nad prepážkou."""
    for x in (4, W - 6): f.box(x, y - 8, 7, x + 2, y, 8, "gold_dark")
    sign(f, W, t, 1, y, z=6)


# ---------------------------------------------------------------- register
VENUES = {}


def podnik(kind, tier, name, size, blocks, note):
    def deco(fn):
        VENUES[fn.__name__] = dict(id=fn.__name__, kind=kind, tier=tier, name=name, size=size, blocks=blocks, note=note, fn=fn)
        return fn
    return deco


@piece("biz_decor")
def banner(f, kind="coin", L=22):
    """Zástava podniku zavesená z galérie alebo stĺpa."""
    f.box(0, 0, 3, 16, 2, 5, "gold_dark")
    f.box(1, -L, 3.5, 15, 0, 4.5, "blue")
    for i in range(4): f.box(1 + i * 1.7, -L - 2 - i * 2, 3.5, 15 - i * 1.7, -L - i * 2, 4.5, "gold" if i == 3 else "blue")
    im = {"coin": euro_img(), "shield": umbrella_img(12), "chart": chart_img(12)}[kind]
    f.relief(glyph(im), 8 - im.size[0] / 2, -5, 4.5, 5.2, "gold_lit")


def outside(name, title, H, W, deg=35, up=.2, fov=48, at=None, k=1.0, time=6000):
    """Pohľad na celú stavbu: H, W = výška a šírka v blokoch, deg = uhol od osi priečelia."""
    v = math.tan(math.radians(fov / 2))
    d = max(H * .62 / v, W * .62 / (v * 1.78)) * k * (.9 if name == "ext" else .92) + W * .25
    c = at or (0, H * .47, 0)
    a, e = math.radians(deg), math.atan(up)
    look(name, title, (c[0] + math.sin(a) * d * math.cos(e), max(1.8, c[1] + d * math.sin(e)), c[2] + math.cos(a) * d * math.cos(e)), c, fov, time)


# ---------------------------------------------------------------- hrázdenie, dosky, veže
def beam(f, xa, ya, xb, yb, w=3, z=16, d=1.6, tex=DOK):
    """Šikmá vzpera medzi dvoma bodmi steny, rozrezaná po bunkách."""
    L = math.hypot(xb - xa, yb - ya)
    a = math.degrees(math.atan2(yb - ya, xb - xa))
    n = max(1, math.ceil(L / 12))
    for i in range(n):
        cx, cy = xa + (xb - xa) * (i + .5) / n, ya + (yb - ya) * (i + .5) / n
        f.box(cx - L / n / 2 - .2, cy - w / 2, z - 1, cx + L / n / 2 + .2, cy + w / 2, z + d, tex, 0, ("z", a, (cx, cy, z)))


def timber(f, L, h, posts, braces=(), rails=None, d=2, tex=DOK):
    """Hrázdenie steny: stĺpiky (px), vodorovné trámy (px od spodku), vzpery (xa, ya, xb, yb)."""
    H = h * 16
    for x in posts: f.box(x - 2.5, 0, 15, x + 2.5, H, 16 + d, tex)
    for y in rails if rails is not None else (0, H - 5): f.box(-d, y, 15, L * 16 + d, y + 5, 16.6 + d, tex)
    for b in braces: beam(f, *b, tex=tex)


def clapboard(f, L, h, tex="white"):
    """Prekladané dosky na stene (až po oknách)."""
    def run():
        for i in range(L):
            for j in range(h):
                if _full(get(*f.cell(i, j, 0)) or "air_glass"):
                    for k in range(4): f.box(i * 16, j * 16 + k * 4, 16, i * 16 + 16, j * 16 + k * 4 + 2, 17.2, tex); f.box(i * 16, j * 16 + k * 4 + 2, 16, i * 16 + 16, j * 16 + k * 4 + 4, 16.7, tex)
    LATE.append(run)


def cone(cx, cz, y, R, H, tex=("slate_roof", "slate_roof2"), c=(8, 8), bell=0, over=4):
    """Kužeľová strecha okrúhlej vežičky; R, H v px, bell = prehnutie."""
    n = int(H // 8)
    for k in range(n):
        t = (k + .5) / n
        r = max(2, R * ((1 - t) ** (1 + bell)) + (over * (1 - k / 2) if k < 2 else 0))
        cyl(cx, cz, y, k * 8, k * 8 + 3, r + 1.5, tex[(k * 7) % 5 == 0], 0, 4 if r > 14 else 2, c)
        cyl(cx, cz, y, k * 8 + 3, k * 8 + 8, r, tex[(k * 7) % 5 == 0], 0, 4 if r > 14 else 2, c)
    f = Frame(cx, y, cz)
    f.oct(c[0], c[1], 2, H - 2, H + 5, "gold_dark"); f.oct(c[0], c[1], 3.4, H + 5, H + 11, "gold"); f.box(c[0] - .8, H + 11, c[1] - .8, c[0] + .8, H + 18, c[1] + .8, "gold")


def pinnacle(f, h=30, s=1.0, tex=Q):
    """Gotická fiála so štvorhranným driekom a ihlancom; stred bloku f."""
    f.box(8 - 5 * s, 0, 8 - 5 * s, 8 + 5 * s, h * .4, 8 + 5 * s, tex); f.box(8 - 6.5 * s, h * .4, 8 - 6.5 * s, 8 + 6.5 * s, h * .4 + 3, 8 + 6.5 * s, QL)
    for i in range(6):
        r = 5 * s * (1 - i / 6)
        f.box(8 - r, h * .4 + 3 + i * h * .1, 8 - r, 8 + r, h * .4 + 3 + (i + 1) * h * .1, 8 + r, tex if i % 2 else QL)
    f.oct(8, 8, 2 * s, h + 3, h + 7, "gold")


def fence(f, L, h=26):
    """Kovaný plot s hrotmi dlhý L px."""
    for y in (4, h - 8): f.box(0, y, 7, L, y + 1.6, 9, "iron_dark")
    for i in range(int(L // 5)):
        f.box(i * 5 + 2, 0, 7.4, i * 5 + 3.2, h - 2, 8.6, "iron_dark"); f.box(i * 5 + 1.6, h - 2, 7, i * 5 + 3.6, h + 1, 9, "gold")


@piece("biz_decor")
def fire_engine(f):
    """Ručná hasičská striekačka na voze (3 × 2 bloky), f = ľavý zadný blok; dĺžka v osi x."""
    f.box(2, 9, 5, 46, 14, 27, "red"); f.box(1, 14, 4, 47, 16, 28, "gold_dark"); f.box(4, 16, 7, 26, 26, 25, "red"); f.box(3, 26, 6, 27, 28, 26, "gold_dark"); f.box(6, 18, 25, 24, 24, 25.6, "gold")
    f.oct(34, 16, 6, 16, 32, "gold"); f.oct(34, 16, 7.4, 21, 23, "gold_dark"); f.oct(34, 16, 3, 32, 37, "gold_lit"); f.box(12, 37, 14, 56, 39, 18, "wood_v")
    for x in (12, 54): f.box(x, 36, 4, x + 2, 40, 28, "wood_light")
    for x in (9, 38):
        for z0, z1 in ((1, 4), (28, 31)):
            f.relief(circle_img(20, 7, 10), x - 10, 20, z0, z1, "wood_v"); f.relief(circle_img(20, 9, 10), x - 10, 20, z0 - .4, z1 + .4, "iron_dark"); f.box(x - 9, 9, z0 + .5, x + 9, 11, z1 - .5, "wood_v"); f.box(x - 1, 1, z0 + .5, x + 1, 19, z1 - .5, "wood_v"); f.box(x - 2, 8, z0 - 1, x + 2, 12, z1 + 1, "gold")
    f.box(46, 9, 14, 62, 11, 18, "wood_v"); f.box(60, 8, 8, 62, 12, 24, "wood_v")


@piece("biz_decor")
def buckets(f, n=3):
    """Vešiak s hasičskými vedrami a prilbami na stene."""
    f.box(0, 30, 0, n * 16, 33, 2, DOK)
    for i in range(n):
        c = i * 16 + 8
        f.box(c - 1, 28, 2, c + 1, 31, 5, "gold_dark"); f.oct(c, 6, 4, 16, 26, "red"); f.oct(c, 6, 4.4, 25, 26.4, "gold"); f.box(c - .4, 26, 5.6, c + .4, 29, 6.4, "iron_dark")
        f.oct(c, 5, 4.6, 34, 36, "gold"); f.oct(c, 5, 3.4, 36, 40, "gold_lit"); f.box(c - .6, 40, 2, c + .6, 41.4, 8, "red")


@piece("biz_decor")
def telescope(f):
    for a in (0, 120, 240): f.box(7.2, 0, 7.2, 8.8, 17, 8.8, "wood_v", 0, ("x" if a == 0 else "z", 18 if a != 240 else -18, (8, 17, 8)))
    f.box(6.4, 17, -4, 9.6, 20.4, 12, "gold", 0, ("x", -18, (8, 18, 8))); f.box(5.8, 16.4, 12, 10.2, 21, 17, "gold_dark", 0, ("x", -18, (8, 18, 8)))


@piece("biz_decor")
def anchor_statue(f):
    f.box(-4, 0, -2, 20, 5, 18, "marble_dark"); f.box(-1, 5, 1, 17, 10, 15, "marble"); f.box(6.5, 10, 6.5, 9.5, 46, 9.5, "iron"); f.box(-2, 38, 6.8, 18, 41, 9.2, "iron")
    f.relief(circle_img(12, 3.6, 6), 2, 57, 7, 9, "iron")
    f.relief(circle_img(36, 14, 18).crop((0, 18, 36, 36)), -10, 28, 6.5, 9.5, "iron")
    for a in (-12, 22): f.box(a, 26, 6, a + 6, 32, 10, "iron")


# ---------------------------------------------------------------- obyčajné bloky hry namiesto tvarovaných kusov
import bloky
from bloky import dormer, style, stair, slab, trap, full, ring, is_roof
_KLASIKA = {n: globals()[n] for n in "window office_window door arch shopfront oriel band quoins plinth pier fitout".split()}


def _volba(n):
    def g(*a, **k): return (getattr(bloky, n) if bloky.S["modern"] else _KLASIKA[n])(*a, **k)
    g.__name__ = n
    g.__doc__ = getattr(bloky, n).__doc__
    return g


for _n in _KLASIKA: globals()[_n] = _volba(_n)


def smooth(y0, mat, *subs, t=0, hole=None, under=True):
    """Strecha zložená z častí (vyššia plocha vyhráva) zo schodov a polblokov. mat = kľúč z bloky.FAMS, rodina, alebo prechod rodín; sklo ostáva hladké."""
    def h(x, z):
        v = [q for q in (g(x, z) for _, g in subs) if q is not None]
        return max(v) if v else None
    reg = set()
    for (a, b, c, d), g in subs:
        for x in range(a, c):
            for z in range(b, d):
                if all(g(x + i, z + j) is not None for i in (0, 1) for j in (0, 1)) and not (hole and (x, z) in hole): reg.add((x, z))
    if mat == "glass": surface(reg, h, y0, mat, t or .34, under)
    else: bloky.roof(reg, h, y0, bloky.S["roof"] or bloky.FAMS.get(mat, mat) if isinstance(mat, str) else mat, bloky.S["rim"])
    return h


def gable_end(f, L, sub_, y0, tex, k0=0):
    """Štítová stena pod časťou strechy `sub_`; f = ľavý dolný blok (y = y0), pri pohľade zvonka."""
    bloky.gable(f, L, sub_[1], y0, tex, k0)
