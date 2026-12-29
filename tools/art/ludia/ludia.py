"""python3 -I tools/art/ludia/ludia.py: ľudia mesta v jednoduchom štýle (vzor Vládca svorky). Zapíše textures/entity/people.png a people.bin v Economy.

Pravidlá štýlu: proporcie hráča, jeden bod textúry na jeden bod modelu, málo veľkých kvádrov, 3 až 4 farby a jeden výrazný prvok na odev.
Súradnice sú body modelu Minecraftu: x doprava, y nadol, z dozadu, človek hľadí do −z. Súbor číta economy/client/people/PersonMesh.
"""
import gzip, io, math, pathlib, struct
from PIL import Image

RES = pathlib.Path(__file__).parents[3] / 'economy/src/main/resources/assets/realms_economy'
W = 1024
# Priehradky farieb, ktoré dopĺňa hra: pleť, vlasy, tri farby odevu, oči.
SLOT = {'S': 1, 'H': 2, 'A': 3, 'B': 4, 'C': 5, 'I': 6}
SKIRT_Y = 11.4  # výška kĺbu sukne v PersonModel


def k(tok, m):
    """Tá istá farba svetlejšia alebo tmavšia."""
    return None if tok is None else (tok[0], tok[1] * m) if isinstance(tok, tuple) else (tok, m)


def noise(x, y, s):
    h = (x * 374761393 + y * 668265263 + s * 2147483647) & 0xFFFFFFFF
    h = (h ^ h >> 13) * 1274126177 & 0xFFFFFFFF
    return ((h ^ h >> 16) & 3) * .035 + .93


def pixel(tok, x, y, s):
    base, m = tok if isinstance(tok, tuple) else (tok, 1)
    m *= noise(x, y, s)
    if base in SLOT:
        v = min(255, round(238 * m))
        return SLOT[base], (v, v, v, 255)
    c = int(base[1:], 16)
    return 0, tuple(min(255, round(q * m)) for q in (c >> 16, c >> 8 & 255, c & 255)) + (255,)


class Part:
    def __init__(self, name, colors=(), covers=False, hides=False, hang=False, both=False, pitch=0):
        self.name, self.colors, self.covers, self.hides, self.hang, self.both, self.pitch = name, colors, covers, hides, hang, both, pitch
        self.bones, self.heads = {}, 0

    def count_head(self):
        self.heads += 1
        return self.heads

    def box(self, bone, x, y, z, w, h, d, paint, grow=0.0, faces='fblrtu', tex=None):
        """Kváder s rohom x, y, z. paint(strana, u, v, šírka, výška) dá farbu bodu alebo nič; strany: f predok, b chrbát, l/r boky, t vrch, u spodok."""
        fn = paint if callable(paint) else lambda *a: paint
        tw, th, td = tex or (max(1, math.ceil(w)), max(1, math.ceil(h)), max(1, math.ceil(d)))
        x0, y0, z0, x1, y1, z1 = x - grow, y - grow, z - grow, x + w + grow, y + h + grow, z + d + grow
        # Rohy: vľavo dole, vpravo dole, vpravo hore, vľavo hore pri pohľade zvonka.
        sides = {
            'f': (tw, th, (0, 0, -1), [(x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)]),
            'b': (tw, th, (0, 0, 1), [(x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1)]),
            'r': (td, th, (-1, 0, 0), [(x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)]),
            'l': (td, th, (1, 0, 0), [(x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)]),
            't': (tw, td, (0, -1, 0), [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)]),
            'u': (tw, td, (0, 1, 0), [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)])}
        # Na hlave sa stretnú vlasy, fúzy a klobúk v tej istej rovine a preblikávali by: každý ďalší kváder je o chlp vyššie, pokrývka hlavy vždy navrchu.
        lift = (.07 if self.name.startswith('odev_') else 0) + .05 * (self.count_head() - 1) if bone in ('head', 'top') and not self.name.startswith('hlava_lebka') else 0
        for f in faces:
            uw, vh, n, corners = sides[f]
            corners = [tuple(c + a * lift for c, a in zip(q, n)) for q in corners]
            layers = {}
            for v in range(vh):
                for u in range(uw):
                    tok = fn(f, u, v, uw, vh)
                    if tok is None: continue
                    slot, rgba = pixel(tok, u, v, ord(f) + len(self.name))
                    layers.setdefault(slot, {})[u, v] = rgba
            for slot, dots in layers.items():
                data = b''.join(bytes(dots.get((u, v), (0, 0, 0, 0))) for v in range(vh) for u in range(uw))
                self.bones.setdefault(bone, []).append((n, slot, corners, (uw, vh, data)))
        return self


# ------------------------------------------------------------------ telo a odev

def fold(tok, v, h, u=1, w=8):
    """Látka: dolu a na krajoch o niečo tmavšia."""
    return k(tok, 1.04 - .14 * v / max(1, h - 1) - (.05 if u in (0, w - 1) else 0))


def layers(*fs):
    def paint(f, u, v, w, h):
        out = None
        for g in fs:
            q = g(f, u, v, w, h) if callable(g) else g
            if q is not None: out = q
        return fold(out, v, h, u, w) if out not in (None, HOLE) else None
    return paint


def front(test, tok): return lambda f, u, v, w, h: tok if f == 'f' and test(u, v) else None
def rows(a, b, tok, sides='fblr'): return lambda f, u, v, w, h: tok if f in sides and a <= v < b else None
def belt(tok, buckle='#d8b04a', at=10): return lambda f, u, v, w, h: None if f not in 'fblr' or v != at else buckle if f == 'f' and u in (3, 4) else tok
HOLE = 'X'  # kabát je tu otvorený
def opening(tok, a=3, b=5, to=12): return front(lambda u, v: a <= u < b and v < to, tok or HOLE)
def vneck(tok): return front(lambda u, v: v < 3 and v <= u <= 7 - v and u > v - 1 and 1 + v <= u <= 6 - v, tok)
def buttons(tok, at=3): return front(lambda u, v: u == at and v % 3 == 1 and v > 1, tok)
def sash(tok): return lambda f, u, v, w, h: tok if f == 'f' and 0 <= v - u * 1.4 < 3 or f == 'b' and 0 <= v - (7 - u) * 1.4 < 3 else None
def apron(tok, top=3): return front(lambda u, v: 1 <= u <= 6 and v >= top or u in (1, 6) and v < top, tok)
def stripes(tok, step=3, sides='fblr'): return lambda f, u, v, w, h: tok if f in sides and v % step == 1 else None
def pleats(tok): return lambda f, u, v, w, h: tok if f in 'fblr' and u % 2 else None
def hem(tok, n=1): return lambda f, u, v, w, h: tok if f in 'fblr' and v >= h - n else None
def laces(tok): return front(lambda u, v: 2 <= v < 8 and (u in (3, 4) if v % 2 else u in (2, 5)), tok)
def gem(tok, at=2): return front(lambda u, v: u in (3, 4) and v in (at, at + 1), tok)
def patches(tok): return lambda f, u, v, w, h: tok if (u, v) in {(1, 3), (2, 3), (5, 8), (6, 8), (6, 9)} and f in 'fbl' else None


SHOE, LEATHER, GOLD, STEEL, CREAM, INK, RED, WOOD = '#4a2f1e', '#6a4526', '#d8b04a', '#9a9fa8', '#efe6d0', '#1d1b22', '#b3202f', '#7a5230'


def odev(name, colors, top, sleeve=('A', 10), cuff=None, legs='B', shoe=(SHOE, 3), skirt=None, coat=None, hat=None, more=(), covers=False, hides=False, puff=False):
    """top: farby trupu; sleeve: (farba, kam siaha); skirt: (dĺžka, farby, rozšírenie); coat: (farby, dĺžka pod pásom); hat a more: funkcie, ktoré pridajú kvádre."""
    p = Part('odev_' + name, [int(c[1:], 16) for c in colors], covers, hides)
    p.box('body', -4, 0, -2, 8, 12, 4, layers(*top))
    for side, x in (('arm_r', -3), ('arm_l', -1)):
        def arm(f, u, v, w, h):
            if f == 'u' or f in 'fblr' and v >= sleeve[1]: return k('S', 1.02 - .1 * v / 12)
            if cuff and f in 'fblr' and v == sleeve[1] - 1: return cuff
            return fold(sleeve[0], v, 12, u, 4) if sleeve[1] else k('S', 1.02)
        p.box(side, x, -2, -2, 4, 12, 4, arm)
        if puff: p.box(side, x, -2, -2, 4, 4, 4, lambda f, u, v, w, h: fold(sleeve[0], v, 5, u, 4), .7)
    for side in ('leg_r', 'leg_l'):
        def leg(f, u, v, w, h):
            if f == 'u' or f in 'fblr' and v >= 12 - shoe[1]: return k(shoe[0], .9 if v == 11 else 1)
            return fold(legs, v, 14, u, 4)
        p.box(side, -2, 0, -2, 4, 12, 4, leg)
    if skirt: under(p, *skirt)
    if coat:
        paint, length = coat
        p.box('body', -4, 0, -2, 8, 12, 4, layers(*paint), .45)
        if length: under(p, length, [lambda f, u, v, w, h: paint[0] if not callable(paint[0]) else None] + list(paint[1:2]), .5, gap=True)
    for f in more: f(p)
    if hat: hat(p)
    return p


def under(p, length, paint, wide=.4, gap=False):
    """Sukňa alebo šos kabáta: pás pri kĺbe, aby sa pri sedení zohla, a dolný diel."""
    y = 12 - SKIRT_Y
    def part(from_, full):
        g = layers(*paint)
        return lambda f, u, v, w, h: None if f in 'tu' and from_ == 0 or gap and f == 'f' and u in (3, 4) else g(f, u, v + from_, w, full)
    p.box('skirt', -4 - wide, y - .1, -2 - wide, 8 + 2 * wide, 2.1, 4 + 2 * wide, part(0, length), tex=(8, 2, 4), faces='fblr')
    if length > 2: p.box('skirt', -4 - wide * 1.6, y + 2, -2 - wide * 1.6, 8 + 3.2 * wide, length - 2, 4 + 3.2 * wide, part(2, length), tex=(8, length - 2, 4), faces='fblr' if gap else 'fblrtu')


# ------------------------------------------------------------------ výrazné prvky

def cape(tok, length=10, trim=None):
    def add(p):
        g = lambda o: lambda f, u, v, w, h: trim if trim and v + o >= 12 + length - 1 else fold(tok, v + o, 12 + length, u, w)
        p.box('body', -4.6, -.3, 2.5, 9.2, 12.3, 1, g(0))
        if length: p.box('skirt', -4.8, 12 - SKIRT_Y, 2.5, 9.6, length, 1, g(12))
    return add


def collar(tok, h=3, wide=1.0): return lambda p: p.box('body', -4, -.4, -2, 8, h, 4, lambda f, u, v, w, hh: fold(tok, v, hh, u, w), wide)
def strap(tok=LEATHER, bag=LEATHER):
    """Remeň cez plece a kapsa na boku."""
    def add(p):
        p.box('body', -4, 0, -2, 8, 12, 4, sash(tok), .6, 'fb')
        p.box('skirt', 3.6, 10.5 - SKIRT_Y, -2, 2, 4, 4, lambda f, u, v, w, h: GOLD if f == 'l' and v == 1 and u in (1, 2) else k(bag, .85 if v == 0 else 1))
    return add
def pads(tok, h=3):
    """Plecia z kože, kovu alebo kožušiny."""
    def add(p):
        for side, x in (('arm_r', -3), ('arm_l', -1)): p.box(side, x, -2, -2, 4, h, 4, lambda f, u, v, w, hh: k(tok, 1.05 - .15 * v / hh), .8)
    return add
def bib(tok, length=0, trim=None):
    """Zástera: predný diel cez hruď a stehná."""
    def add(p):
        p.box('body', -3, 2.5, -2.9, 6, 9.5, .6, lambda f, u, v, w, h: trim if trim and v == 0 else fold(tok, v, 16, u, w))
        if length: p.box('skirt', -3.4, 12 - SKIRT_Y, -2.9, 6.8, length, .6, lambda f, u, v, w, h: trim if trim and v == h - 1 else fold(tok, v + 9, 16, u, w))
    return add


def ring(y, h, tok, grow=.8, mask=None):
    return lambda p: p.box('head', -4, y, -4, 8, h, 8, lambda f, u, v, w, hh: None if mask and not mask(f, u, v) else tok(f, u, v, w, hh) if callable(tok) else k(tok, 1.05 - .1 * v / hh), grow)
def slab(x, y, z, w, h, d, tok, bone='head'): return lambda p: p.box(bone, x, y, z, w, h, d, tok if callable(tok) else lambda f, u, v, ww, hh: k(tok, 1 if f != 'u' else .8))
def both(*fs):
    def add(p):
        for f in fs: f(p)
    return add
def banded(tok, band): return lambda f, u, v, w, h: band if f in 'fblr' and v >= h - 1 else tok
def brim(tok, band, size=14, crown=4, y=-7): return both(slab(-size / 2, y, -size / 2, size, 1, size, tok), slab(-4.5, y - crown, -4.5, 9, crown, 9, banded(tok, band)))
def feather(tok, x=4.6, y=-13): return slab(x, y, -1, 1, 6, 3, lambda f, u, v, w, h: k(tok, 1 if u % 2 else .85))
def flat(tok, band=None): return both(slab(-5, -9.6, -5, 10, 2.6, 10, banded(tok, band) if band else tok), slab(-4.5, -7.6, -6.6, 9, 1, 3, k(tok, .8)))
def helmet(tok, crest=None): return both(ring(-8, 5, tok, .9, lambda f, u, v: f != 'f' or v < 3 or u in (0, 7)), *([slab(-1, -13, -5, 2, 4, 10, crest)] if crest else []))
def turban(tok, jewel=GOLD): return both(slab(-5, -10.6, -5, 10, 5, 10, lambda f, u, v, w, h: jewel if f == 'f' and u in (4, 5) and v in (2, 3) else k(tok, .88 if (u + v) % 4 == 0 else 1)))
def scarf(tok, band=None): return both(ring(-8, 8, lambda f, u, v, w, h: band if band and v == 0 and f in 'fblr' else fold(tok, v, 9, u, 8), .8, lambda f, u, v: f != 'f' or v < 2 or u in (0, 7)), slab(-4.6, -.4, -2.6, 9.2, 2.4, 7, tok))
def kerchief(tok): return both(ring(-8, 4, tok, .88, lambda f, u, v: f != 'f' or v < 2), slab(-1.7, -5.2, 4.7, 3.4, 4, 1.4, tok))
def circlet(tok, jewel=None): return ring(-7, 1, lambda f, u, v, w, h: jewel if jewel and f == 'f' and u in (3, 4) else tok, .9, lambda f, u, v: f not in 'tu')


# ------------------------------------------------------------------ zoznam odevov

def outfits():
    o = []
    def add(name, colors, *a, **kw): o.append(odev(name, colors, *a, **kw))
    # Peniaze, moc a služby
    add('bankar', ['#20242e', '#7d1f30', '#2b303d'], ['A', opening(CREAM, 2, 6, 5), gem('B', 1), belt(INK)], legs='C', coat=(['A', opening(None)], 0), more=[cape('B', 9, GOLD), slab(-4.6, -.4, -2.9, 9.2, 2, .8, 'B', 'body')])
    add('konzulka', ['#e9dfca', '#b3202f', '#1b1b20'], ['A', belt('B')], ('A', 4), 'B', 'S', (SHOE, 2), (7, ['A', hem('B', 2)]), more=[cape('B', 6, GOLD)], hat=circlet(GOLD, RED), covers=False)
    add('pravnicka', ['#2f3a57', '#eef1f6', '#17131a'], ['A', opening('B', 2, 6, 9), buttons('C')], cuff='B', legs='C', skirt=(8, ['A', pleats(k('A', .85))]), more=[slab(-1.5, 0, -2.8, 3, 5, .8, 'B', 'body')])
    add('uctovnik', ['#5f7f9a', '#3b4252', '#e8e2d2'], ['A', opening('C', 2, 6, 4), buttons(GOLD), belt(SHOE)], ('C', 10), 'A', 'B')
    add('dedicka', ['#f0e4d0', '#1f1b26', '#1b1b20'], ['B', gem(GOLD), belt(GOLD)], ('A', 9), 'A', 'B', skirt=(11, ['B', hem(GOLD)], .5), more=[collar('A', 4, 1.1)], hat=circlet(GOLD, RED))
    add('kupec', ['#2a5a86', '#f7f5f0', '#fbfbfb'], ['B', belt(GOLD)], cuff=GOLD, legs='B', skirt=(10, ['B']), coat=(['A', opening(None, 2, 6)], 9), hat=both(scarf('C'), circlet(INK)), covers=True, hides=True)
    add('strazkyna', [], ['#7a2028', gem(GOLD, 3), belt(LEATHER)], ('#7a2028', 5), legs='S', shoe=(LEATHER, 5), skirt=(5, [LEATHER, pleats(k(LEATHER, .8))]), more=[pads(STEEL), slab(-4, 0, -2.8, 8, 9, .8, lambda f, u, v, w, h: k(STEEL, 1.05 if v < 4 else .92), 'body')], hat=helmet(STEEL, RED), covers=True)
    add('hasic', [], ['#c2481f', stripes(GOLD, 5), belt(INK)], ('#c2481f', 10), GOLD, INK, (INK, 5), (3, ['#c2481f', hem(GOLD)]), hat=both(helmet('#8a2418'), slab(-5.5, -5.3, -7, 11, 1, 14, '#8a2418')), covers=True)
    add('lekarka', [], [CREAM, belt('#5a8ab0'), gem(RED, 3)], (CREAM, 10), '#5a8ab0', '#5a8ab0', skirt=(8, [CREAM, hem('#5a8ab0', 2)]), hat=scarf(CREAM, '#5a8ab0'), covers=True, hides=True)
    add('kapitan', [], ['#22335c', opening(CREAM, 2, 6, 8), belt(LEATHER)], ('#22335c', 10), GOLD, CREAM, (INK, 6), coat=(['#22335c', opening(None, 2, 6)], 6), more=[pads(GOLD, 1)], hat=both(slab(-6.5, -9, -5.5, 13, 3, 11, banded('#22335c', GOLD)), slab(-4, -11, -4, 8, 2, 8, '#22335c')), covers=True)
    add('stavitel', ['#efe4cc', '#4a5a78', '#d8741c'], ['C', opening('A', 3, 5), belt(LEATHER)], ('A', 6), hat=both(helmet('C'), slab(-5, -5, -7, 10, 1, 4, 'C')), covers=True)
    add('posol', [], ['#c2621f', hem(CREAM), belt(LEATHER)], ('#c2621f', 4), CREAM, 'S', (LEATHER, 5), (4, ['#c2621f', hem(CREAM)]), more=[strap()], hat=both(flat('#c2621f'), feather(CREAM)), covers=True)
    add('knaz', [], [CREAM, opening(GOLD, 3, 5)], (CREAM, 10), GOLD, CREAM, skirt=(11, [CREAM, front(lambda u, v: u in (3, 4), GOLD), hem(GOLD)], .5), more=[collar(RED, 3)], hat=both(ring(-8, 2, RED, .8), slab(-3, -13, -3, 6, 5, 6, lambda f, u, v, w, h: GOLD if f == 'f' and u in (2, 3) else CREAM)), covers=True)
    # Katolícka cirkev (docs/religion/06): každá hodnosť má vlastnú farbu a pokrývku hlavy, vždy na dlhom rúchu s bielou a zlatou.
    violet, white, scarlet = '#6b2f86', '#f4f0e4', '#c01f2e'
    add('biskup', [], [violet, opening(white, 3, 5), gem(GOLD, 3), belt(GOLD)], (violet, 10), GOLD, white, (GOLD, 2),
        skirt=(11, [white, front(lambda u, v: u in (3, 4), GOLD), hem(violet, 2)], .6), more=[cape(violet, 10, GOLD), collar(white, 2, .45)],
        hat=both(ring(-8, 2, violet, .8), slab(-3.5, -12, -2.5, 7, 4, 5, lambda f, u, v, w, h: GOLD if f in 'fb' and (u in (3, 4) or v == h - 1) else white),
                 slab(-2, -14, -2, 4, 2, 4, lambda f, u, v, w, h: GOLD if f == 'f' and u in (1, 2) else white)), covers=True)
    add('kardinal', [], [scarlet, opening(white, 3, 5), gem(GOLD, 3), belt(GOLD)], (scarlet, 10), white, scarlet, (scarlet, 3),
        skirt=(11, [scarlet, hem(white, 2), pleats(k(scarlet, .85))], .7), more=[collar(white, 2, .45), cape(scarlet, 9, GOLD)],
        hat=both(brim(scarlet, GOLD, 13, 3), slab(-6.6, -6.4, -1, 1, 6, 2, GOLD), slab(5.6, -6.4, -1, 1, 6, 2, GOLD)), covers=True)
    add('papez', [], [white, opening(GOLD, 3, 5), gem(scarlet, 2), belt(GOLD)], (white, 10), GOLD, white, (scarlet, 2),
        skirt=(11, [white, front(lambda u, v: u in (3, 4), GOLD), hem(GOLD, 2)], .6), more=[collar(white, 2, .45), cape(white, 10.8, GOLD)],
        hat=both(ring(-8, 2, GOLD, .9), slab(-3.5, -11, -3.5, 7, 3, 7, banded(white, GOLD)), slab(-2.5, -13.5, -2.5, 5, 2.5, 5, banded(white, GOLD)),
                 slab(-1.5, -15.5, -1.5, 3, 2, 3, banded(white, GOLD)), slab(-.5, -17.5, -.5, 1, 2, 1, GOLD)), covers=True)
    black, white2 = '#1d1a22', '#f4f0e4'
    add('seminarista', [], [black, opening(white2, 2, 6, 3), belt(SHOE)], (black, 10), None, black, skirt=(11, [black], .5), covers=True)
    add('farar', [], [black, opening(white2, 3, 5, 3), belt(SHOE), gem(GOLD, 3)], (black, 10), white2, black, skirt=(11, [black, front(lambda u, v: u in (3, 4), '#2e2a36')], .5), more=[collar(white2, 1, .45)], covers=True)
    add('arcibiskup', [], [violet, opening(white, 3, 5), gem(GOLD, 3), belt(GOLD)], (violet, 10), GOLD, white, (GOLD, 2),
        skirt=(11, [violet, front(lambda u, v: u in (3, 4), white), hem(GOLD, 2)], .7), more=[cape(white, 10, GOLD), collar(white, 2, .45), slab(-1, 0, -3.1, 2, 10, .6, lambda f, u, v, w, h: black if v in (2, 6, 9) else white, 'body')],
        hat=both(ring(-8, 2, GOLD, .8), slab(-3.5, -13, -2.5, 7, 5, 5, lambda f, u, v, w, h: GOLD if f in 'fb' and (u in (3, 4) or v == h - 1) else violet), slab(-2, -15, -2, 4, 2, 4, violet)), covers=True)
    # Rehole a exorcista: rúcho rehole a jeden výrazný prvok.
    add('exorcista', [], [black, opening(white2, 3, 5, 3), belt(SHOE), gem(GOLD, 2)], (black, 10), violet, black, skirt=(11, [black, hem(violet)], .6),
        more=[cape(violet, 8, GOLD), slab(-1, 1, -3.2, 2, 7, .6, lambda f, u, v, w, h: GOLD, 'body'), slab(-2.5, 2.5, -3.3, 5, 1.6, .6, lambda f, u, v, w, h: GOLD, 'body')], hat=both(ring(-8, 1.5, black, .7)), covers=True)
    add('benediktin', [], [black, belt('#100e14')], (black, 10), None, black, skirt=(11, [black], .6), more=[collar(black, 3, .6)], hat=scarf(black), covers=True, hides=True)
    brown, rope = '#6d4a2e', '#e8dcc4'
    add('frantiskan', [], [brown, belt(rope)], (brown, 10), None, brown, (LEATHER, 2), skirt=(11, [brown, front(lambda u, v: u == 5 and v < 8, rope)], .6), more=[collar(brown, 3, .7)], covers=True)
    add('dominikan', [], [white2, belt(SHOE)], (white2, 10), None, white2, skirt=(11, [white2], .6), more=[cape(black, 11), collar(black, 2, .6)], hat=scarf(black), covers=True, hides=True)
    add('jezuita', [], [black, opening(white2, 1, 3, 4), belt(scarlet)], (black, 10), None, black, skirt=(11, [black], .5),
        hat=both(slab(-4.5, -9.6, -4.5, 9, 2, 9, black), slab(-.6, -11.6, -4.5, 1.2, 2, 9, black)), covers=True)
    # Ulica
    add('doskarka', ['#f2c12e', '#8fa6c8', '#e0483a'], ['A', laces(LEATHER), hem('C')], cuff='C', shoe=(LEATHER, 2), hat=kerchief('C'), covers=True)
    add('versovnik', ['#7a1424', '#17171c', '#f7f4ec'], ['C', gem(GOLD, 3)], cuff=GOLD, shoe=('#ece8e0', 3), coat=(['A', opening(None, 2, 6), hem(GOLD)], 0), hat=both(brim(INK, GOLD, 12, 3), feather(CREAM)), covers=True)
    add('punkerka', ['#1b1b20', '#c8202a', '#121014'], ['A', belt('#c9ccd2'), front(lambda u, v: u in (1, 6) and v % 3 == 1, '#c9ccd2')], ('A', 8), 'B', 'C', (INK, 5), (3, ['B', pleats(k('B', .75))]), more=[pads('#5a5c66', 1)])
    add('gotik', ['#1b1722', '#4a2066', '#1c1722'], ['A', laces('B')], cuff='B', legs='C', skirt=(11, ['A', hem('B', 2)], .5), more=[collar('B', 2)], hat=both(brim('A', 'B', 13, 5)), covers=True)
    add('ohnostrojka', ['#7a3ff0', '#d8327a', '#d9a83a'], ['S', rows(0, 5, 'B'), gem('C'), belt('C', 'B')], ('B', 2), None, 'A', ('C', 2), hat=circlet('C', '#e8641f'))
    add('rytier', ['#3f5f8f', '#22242c', '#8f949e'], ['A', belt(LEATHER), gem(GOLD, 3)], ('C', 9), 'C', shoe=('C', 5), more=[pads('C')])
    add('lutnista', ['#f5f3ef', '#7a1f3a', '#1f3a6e'], ['A', stripes('C')], ('A', 10), 'C', hat=both(slab(-5.5, -9.4, -5, 11, 2.4, 10, RED)), covers=True)
    add('atletka', [], ['#d8641f', sash(CREAM), belt(LEATHER)], ('S', 0), legs='S', shoe=(LEATHER, 5), skirt=(4, ['#d8641f', hem(CREAM)]), hat=circlet(GOLD))
    add('maskara', ['#8fb8ea', '#17131a', '#f5f3ef'], ['C', gem(RED, 1)], ('A', 10), 'C', legs='B', skirt=(6, [RED, hem('B')], .9), coat=(['A', opening(None, 2, 6)], 0), hat=both(slab(2, -11, -4, 4, 5, 1, lambda f, u, v, w, h: INK if (u, v) in ((0, 2), (2, 2)) else CREAM)), puff=True)
    add('studentka', ['#d87a9a', '#6a2f6e', '#8a9ab8'], ['A', belt('B')], cuff='B', legs='C', skirt=(9, ['A', hem('B')]), hat=scarf('B'), covers=True, hides=True)
    add('svihak', ['#2a4a7a', '#e8dcc4', '#f7f2e6'], ['C', vneck(RED), buttons(GOLD)], cuff='C', legs='B', shoe=(LEATHER, 5), coat=(['A', opening(None, 2, 6)], 6), hat=both(brim('A', GOLD, 12, 4), feather('#e8963a')), covers=True)
    add('zapasnik', ['#8a2a2a', '#d9a83a', '#5a3420'], ['S', sash('C'), belt('C', 'B')], ('S', 0), legs='S', shoe=('C', 5), skirt=(5, ['A', hem('B')]), more=[lambda p: p.box('arm_l', -1, -2, -2, 4, 5, 4, k('B', .95), .7)])
    # Celý svet, rodiny a chudobní
    add('lagos', ['#1f5fc0', '#1b52a6', '#f2c12e'], ['A', opening('C', 3, 5, 9)], cuff='C', legs='B', skirt=(10, ['A', hem('C')], .6), hat=slab(-4.6, -10.5, -4.6, 9.2, 4, 9.2, banded('A', 'C')), covers=True)
    add('sari', ['#d01f6a', '#f0a020', '#e8478a'], ['B', sash('A')], ('B', 4), GOLD, 'A', skirt=(11, ['A', hem(GOLD, 2)]), more=[cape('A', 0, GOLD)], hat=circlet(GOLD, 'A'))
    add('kimono', ['#3a4a9a', '#d8506a', '#2c3878'], ['A', vneck(CREAM), rows(7, 11, 'B')], cuff='B', legs='C', skirt=(10, ['A', front(lambda u, v: u == 4, 'B')]), more=[slab(-3, 5, 2.2, 6, 5, 2, 'B', 'body')], hat=slab(-3.2, -9.3, 2.2, 6.4, 1, 1, GOLD))
    add('korenar', ['#2a5a78', '#c2ad86', '#e0701f'], ['A', opening(CREAM, 2, 6), belt('C')], ('A', 10), 'C', skirt=(5, ['A', hem('C')]), hat=turban('C', '#5ab0e0'), covers=True)
    add('par1', ['#2f3a57', '#22242a', '#e8e2d2'], ['C', opening('C'), belt(INK)], cuff='C', coat=(['A', opening(None, 2, 6)], 3), more=[slab(1.5, 2, -3, 2, 2, .8, RED, 'body')])
    add('par2', ['#b85a3a', '#8a7a5a', '#f0d890'], ['C', buttons(LEATHER), belt(LEATHER)], ('C', 10), 'A', coat=(['A', opening(None, 2, 6)], 0))
    add('mamka', ['#e8c04a', '#2f6a9a', '#5a7aa8'], ['A', rows(0, 1, 'B')], ('A', 6), 'B', 'C', skirt=(9, ['B', hem('A', 2)]), more=[bib(CREAM, 6)], hat=kerchief('B'))
    add('cestovatelka', ['#c86a3a', '#f2ead6', '#5a3420'], ['A', opening('B', 3, 5, 6), belt('C')], legs='C', shoe=(LEATHER, 5), coat=(['A', opening(None)], 7), more=[strap()], hat=brim('B', 'A', 14, 3), covers=True)
    add('chudak', ['#5a4c3e', '#6a5a48', '#7a7468'], ['A', patches('C'), belt('#8a7a5a', '#8a7a5a')], cuff='C', shoe=(SHOE, 2), skirt=(6, ['A', patches('B')]), more=[collar('C', 3)], hat=ring(-8, 3, 'B', .8), covers=True)
    add('patricij', ['#f4ecd8', '#8a2f3a', '#6a3a20'], ['A', sash('B')], ('A', 4), 'B', 'S', ('C', 2), (10, ['A', hem('B', 2)]), more=[cape('B', 6)])
    add('filozof', ['#e8e0cc', '#3a6a9a', '#7a4a26'], ['A', sash('B'), belt('C', 'C')], ('S', 0), legs='S', shoe=('C', 2), skirt=(10, ['A', hem('B')]))
    add('tanecnica', ['#e8a0b8', '#fbe6ee', '#d8587a'], ['A', vneck('S'), belt('C', GOLD)], ('S', 2), legs='B', shoe=('C', 3), skirt=(5, ['B', hem('C')], 1.3))
    add('ucenec', ['#2f3a6a', '#e8e2d2', '#c98a3a'], ['A', opening('B', 3, 5), rows(0, 1, 'C')], cuff='C', skirt=(11, ['A', hem('C')], .5), hat=both(ring(-8, 3, 'A', .88), slab(-6, -9.8, -6, 12, 1, 12, 'A'), slab(5, -9, -6.3, 1, 5, 1, GOLD)), covers=True)
    add('vdova', ['#26222e', '#4a3a5a', '#17131a'], ['A', gem(STEEL, 1)], cuff='B', legs='C', skirt=(11, ['A', hem('B', 2)], .5), hat=scarf('C', 'B'), covers=True, hides=True)
    add('starena', ['#c86a7a', '#7a5a8a', '#e8d0b8'], ['A', belt('B')], cuff='C', skirt=(10, ['B', pleats(k('B', .88))]), more=[collar('A', 4, .8)])
    add('babka', ['#d8ccb8', '#5a5a86', '#e8e0d0'], ['A', buttons('B')], cuff='C', skirt=(10, ['B', hem('C')]), more=[collar(RED, 4, .8), bib('C', 7)])
    add('dedko', ['#e8dcc4', '#5a5044', '#7a6a4a'], ['A', rows(0, 12, 'C', 'fb'), opening('A', 3, 5, 5), buttons(GOLD)], ('A', 10), 'C')
    # Deti a mladí
    add('batola', ['#f0d9a8', '#c86a4a', '#fbf4e4'], ['A', gem('B', 3)], ('A', 7), 'C', 'S', ('B', 2), (6, ['A', hem('B')]))
    add('batolka', ['#d88a9a', '#fbf4e4'], ['A', rows(0, 1, 'B')], ('A', 5), 'B', 'S', (SHOE, 2), (7, ['A', hem('B')], .7), puff=True)
    add('tunika', ['#f2ead6', '#7a4a26', '#3a6a9a'], ['A', belt('B', 'B'), sash('C')], ('A', 4), 'C', 'S', ('B', 2), (5, ['A', hem('C')]))
    add('chlapec', ['#2f6fe0', '#c8202a', '#7a4a26'], ['A', belt('C')], legs='B', shoe=('C', 3), skirt=(2, ['A']))
    add('skolak', ['#4a5a78', '#c8202a', '#f5f3ef'], ['A', opening('C', 2, 6, 4), gem('B', 1)], cuff='C', legs='A', hat=slab(-4.8, -9.6, -4.8, 9.6, 2.4, 9.6, 'B'), covers=True)
    add('ucnik', ['#e8dcc0', '#6a5a48', '#a8562a'], ['A'], ('A', 6), more=[bib('C', 4)])
    add('pastierik', ['#d8c49a', '#8a6a4a', '#f0e6d0'], ['A', belt('B', 'B')], ('A', 8), legs='B', shoe=(LEATHER, 2), more=[strap('B', 'B'), collar('C', 2)])
    add('kapucniak', ['#3f6fa8', '#8fa8c8', '#6a4526'], ['A', front(lambda u, v: 2 <= u <= 5 and 7 <= v <= 9, k('A', .75))], shoe=(RED, 2), more=[lambda p: p.box('body', -4, -1, 1, 8, 4, 3, 'A', .3)])
    add('dievca', ['#f7f2e6', '#e8823a'], ['A', rows(5, 12, 'B')], ('A', 5), legs='S', shoe=(SHOE, 2), skirt=(7, ['B', hem('A')], .7), puff=True)
    add('dcera', ['#3a6a9a', '#fbf6ea', '#f7f2e6'], ['A', vneck('B')], ('B', 9), 'A', 'S', (SHOE, 2), (8, ['A']), more=[bib('B', 6)])
    add('peplos', ['#e8a88a', '#b07a34'], ['A', gem('B', 0), belt('B')], ('S', 0), legs='S', shoe=('B', 2), skirt=(10, ['A', pleats(k('A', .9)), hem('B')]))
    add('student', ['#6a2f3a', '#3a3f52', '#f5f0e2'], ['C', belt(LEATHER)], cuff='C', coat=(['A', opening(None, 2, 6)], 4))
    add('slecna', ['#f7f2e6', '#8a4a7a', '#f0d0dc'], ['A', rows(4, 12, 'B'), laces('C')], ('A', 8), 'C', 'S', (SHOE, 2), (10, ['B', hem('C')], .6), puff=True)
    # Práca
    smock = lambda a, b, **kw: ([a, belt(LEATHER)], (a, 7), None, b)
    add('kovac', ['#6a4a3a', '#3a3a42', '#2a1f1a'], ['A'], ('S', 3), more=[bib('C', 6, STEEL)], hat=ring(-6, 1, RED, .88, lambda f, u, v: f not in 'tu'))
    add('kamenar', ['#d8d2c4', '#7f7a70', '#b8a88a'], *smock('A', 'B'), more=[bib('C', 4), pads('C', 2)], hat=ring(-8, 3, 'C', .8), covers=True)
    add('banik', ['#5a5348', '#4a4236', '#8a4a2a'], *smock('A', 'B'), more=[pads('C', 3)], hat=both(helmet('C'), slab(-1.5, -7.6, -6.4, 3, 3, 1.6, '#ffd766')), covers=True)
    add('tesar', ['#4f7fa8', '#7a6a4a', '#8a5a30'], ['A', rows(5, 12, 'C'), front(lambda u, v: u in (1, 6) and v < 5, 'C')], ('A', 6), hat=flat('C'), covers=True)
    add('remeselnicka', ['#e8c878', '#4a4a5a', '#3a5a7a'], ['A', belt(LEATHER)], ('A', 6), 'C', more=[bib('C', 4, GOLD)], hat=kerchief(RED), covers=True)
    add('rolnik', ['#d8a03c', '#6d7f9c', '#b3502f'], ['C', stripes(k('C', .8)), rows(5, 12, 'B'), front(lambda u, v: u in (1, 6) and v < 5, 'B')], ('C', 7), hat=brim('A', 'C', 15, 3), covers=True)
    add('rybar', ['#d8a02a', '#2a5a8a', '#f2ede0'], ['A', buttons(INK, 4)], legs='B', shoe=(INK, 6), skirt=(5, ['A']), hat=both(slab(-6, -6.2, -5.5, 12, 1, 13, 'A'), slab(-4.8, -9.6, -4.8, 9.6, 3.6, 9.6, 'A')), covers=True)
    add('lesnik', ['#a8562a', '#5a3a2a', '#5a4632'], ['A', belt(LEATHER)], ('C', 10), skirt=(4, ['A']), more=[collar('#8a7258', 3), strap()], hat=both(flat('A'), feather('#c9502a')), covers=True)
    add('lodiar', ['#f0e8d4', '#c8202a', '#2a5a8a'], ['A', stripes('C'), belt('B', 'B')], ('A', 8), legs='C', hat=kerchief('B'), covers=True)
    add('skladnik', ['#a8622a', '#5a6474', '#e8dcc0'], ['C', rows(4, 12, 'A'), belt(INK)], ('C', 6), hat=flat('B'), covers=True)
    add('kuchar', [], [CREAM, buttons(RED, 2), buttons(RED, 5)], (CREAM, 8), None, '#4a4a5a', more=[bib('#ffffff', 5)], hat=both(ring(-8, 2, '#ffffff', .8), slab(-5.2, -13, -5.2, 10.4, 4.6, 10.4, '#f7f4ec')), covers=True)
    add('pekar', [], ['#e8c890'], ('#e8c890', 6), None, '#7a5a40', more=[bib(CREAM, 6, '#c2621f')], hat=slab(-5, -10.4, -5, 10, 3, 10, CREAM), covers=True)
    add('pivovarnik', ['#c98a3a', '#3a4456', '#6a4526'], [CREAM, rows(3, 12, 'A'), buttons(GOLD)], (CREAM, 6), more=[bib('C', 5)], hat=flat('B'), covers=True)
    add('krcmarka', ['#f7f2e6', '#7a2a3a', '#f2ead6'], ['A', rows(4, 12, 'B'), laces('C')], ('A', 5), legs='S', skirt=(9, ['B', hem('C')]), more=[bib('C', 5)], puff=True)
    add('ucitelka', ['#8a4a6a', '#3a5a8a', '#2a2a32'], ['A', rows(0, 1, CREAM), buttons(GOLD)], cuff=CREAM, legs='C', skirt=(9, ['B', pleats(k('B', .88))]), more=[slab(-1, 0, -2.7, 2, 3, .7, CREAM, 'body')])
    add('bylinkarka', ['#e8dcc0', '#8a5a8a', '#6a4a6a'], ['A', belt('C', 'C')], ('A', 9), 'B', 'S', (LEATHER, 3), (9, ['B', hem('C')]), more=[bib('C', 5)], hat=brim('A', 'B', 14, 3), covers=True)
    return o


# ------------------------------------------------------------------ hlava, tvár, vlasy

def face(name, dots, lift):
    """Drobnosti tváre sú nakreslené body, nie kocky; z tváre nič netrčí."""
    rows_ = {(u, v): t for t, L in dots.items() for u, v in L}
    p = Part('hlava_' + name)
    return p.box('head', -4, -8, -4, 8, 8, 8, lambda f, u, v, w, h: rows_.get((u, v)), lift, 'f')


def heads():
    lines = lambda *a: list(a)
    skull = {**{(u, 4): '#f4f1ea' for u in (1, 6)}, **{(u, 4): 'I' for u in (2, 5)}, (3, 5): k('S', .9), (4, 5): k('S', .9)}
    out = [Part('hlava_lebka').box('head', -4, -8, -4, 8, 8, 8, lambda f, u, v, w, h: skull.get((u, v)) or k('S', 1.04 - .1 * v / 7) if f == 'f' else k('S', .84 if f == 'u' else 1 - .08 * v / 7))]
    d = lambda n, dots, z: out.append(face(n, dots, z))
    dark, lip = k('S', .66), k('S', .74)
    d('oboc0', {k('H', .7): [(1, 3), (2, 3), (5, 3), (6, 3)]}, .02); d('oboc1', {k('H', .6): [(1, 3), (2, 3), (5, 3), (6, 3), (0, 3), (7, 3)]}, .02); d('oboc2', {k('H', .7): [(2, 3), (5, 3)]}, .02)
    d('riasy', {'#2a1c18': [(0, 4), (7, 4)]}, .025)
    d('usta0', {lip: [(3, 6), (4, 6)]}, .03); d('usta1', {lip: [(2, 6), (3, 6), (4, 6), (5, 6)]}, .03); d('usta2', {lip: [(3, 6), (4, 6), (5, 6)]}, .03); d('usta3', {dark: [(3, 6), (4, 6)], lip: [(2, 6), (5, 6)]}, .03)
    for i, c in enumerate(('#b8404a', '#9a2a48', '#c8605a')): d(f'pery{i}', {c: [(3, 6), (4, 6)]}, .03)
    d('rumenec', {'#dc8a7a': [(1, 5), (6, 5)]}, .035)
    d('pehy', {k('S', .78): [(1, 5), (5, 5), (2, 6), (6, 6)]}, .04)
    d('skvrny', {'#f2dcc8': [(5, 1), (6, 1), (6, 2), (7, 2), (0, 6), (1, 6), (1, 7)]}, .015)
    d('jazva', {'#b8706a': [(6, 2), (6, 5)]}, .045)
    w1 = [(0, 5), (7, 5)]; w2 = w1 + [(2, 2), (3, 2), (4, 2), (5, 2)]; w3 = w2 + [(2, 6), (5, 6), (1, 1), (6, 1), (2, 7), (5, 7)]
    for n, w in (('vrasky1', w1), ('vrasky2', w2), ('vrasky', w3)): d(n, {k('S', .8): w}, .05)
    d('viecka', {k('S', .84): [(1, 5), (2, 5), (5, 5), (6, 5)]}, .042)
    d('flaky', {k('S', .74): [(6, 0), (1, 2), (7, 6)]}, .052)
    for i, c in enumerate((GOLD, '#2a2a32')): d(f'okuliare{i}', {c: [(0, 4), (3, 4), (4, 4), (7, 4), (1, 5), (2, 5), (5, 5), (6, 5)]}, .3)
    beard = lambda name, test, *boxes: [out.append(p := Part('hlava_' + name).box('head', -4, -8, -4, 8, 8, 8, lambda f, u, v, w, h: k('H', .92) if test(f, u, v) else None, .22, 'flru'))] + [p.box('head', *b, k('H', .95)) for b in boxes]
    mouth = lambda u, v: v == 6 and u in (3, 4)
    side = lambda f, u, a: (f == 'r' and u >= 8 - a) or (f == 'l' and u < a)
    beard('fuzy', lambda f, u, v: f == 'f' and v == 5 and 2 <= u <= 5)
    beard('strnisko', lambda f, u, v: f == 'f' and (v == 7 or v == 6 and u not in (3, 4)) and (u + v) % 2 == 0)
    beard('kozia', lambda f, u, v: f == 'f' and v == 7 and 2 <= u <= 5, (-1.5, -1, -4.8, 3, 3, 1.6))
    beard('bokom', lambda f, u, v: side(f, u, 3) and v >= 3 or f == 'f' and u in (0, 7) and v >= 4)
    beard('brada0', lambda f, u, v: f == 'f' and (v == 7 or v >= 5 and u in (0, 7) or v == 6 and not mouth(u, v)) or side(f, u, 4) and v >= 5 or f == 'u')
    full = lambda f, u, v: f == 'f' and v >= 5 and not mouth(u, v) and not (v == 5 and u in (1, 6)) or side(f, u, 5) and v >= 4 or f == 'u'
    beard('brada1', full, (-3, -.4, -4.8, 6, 2, 3)); beard('brada2', full, (-3, -.4, -4.8, 6, 5, 2.4), (-2, 4, -4.6, 4, 2, 2))
    return out + hair()


def hair():
    out = []
    def add(name, fringe='22222222', side='44444433', back=6, boxes=(), grow=.5, tight=False, curl=False):
        """fringe a side: koľko bodov zhora zakrývajú vlasy v každom stĺpci (bok zozadu dopredu); back: vzadu."""
        def tone(u, v): return k('H', (.86 if (u // 2 + v // 2) % 2 else 1.04) if curl else (.9 if u % 3 == 0 else 1.02))
        def cap(f, u, v, w, h):
            deep = {'f': int(fringe[u]), 'r': int(side[min(u, 7)]), 'l': int(side[7 - min(u, 7)]), 'b': back, 't': 9 if int(max(fringe)) or v < 6 else 0, 'u': 0}[f]
            return tone(u, v) if v < deep else None
        p = Part('hlava_vlas_' + name); p.box('head', -4, -8, -4, 8, 8, 8, cap, grow)
        for b in boxes: p.box('top' if b[1] + b[4] <= -7 else 'head', *b, lambda f, u, v, w, h: tone(u, v))
        out.append(p)
    long = lambda y=4, d=2.2: (-4.4, -6, 3, 8.8, 6 + y, d)
    locks = lambda y: [(-5, -5, -3, 1.4, 5 + y, 3), (3.6, -5, -3, 1.4, 5 + y, 3)]
    tuft = lambda: (-4.5, -9.6, -4.5, 9, 1.8, 9)
    # krátke
    add('kratke', '32222223'); add('fade', '11111111', '22222211', 3, grow=.3); add('cesar', '22222222', '33333332', 5); add('patka', '43322111', '44444433', 6, [(-4.6, -9.4, -5.2, 9.2, 1.6, 6)])
    add('ulizane', '10000001', '44444443', 7, grow=.35); add('undercut', '32211111', '22222222', 3, [(-3, -10, -4.8, 6, 2, 9)], .3); add('strapate', '32423243', '55455443', 7, [(-3.6, -10, -3, 3, 2, 3), (1, -10.4, 0, 3, 2.4, 3), (-1, -9.8, -4.6, 3, 1.6, 3)])
    add('misa', '33333333', '55555555', 5); add('pleska', '00000000', '00000000', 0); add('ustup', '10000001', '44444432', 6, grow=.35); add('veniec', '00000000', '05555540', 6, grow=.35)
    add('chmyri', '00111000', '11111100', 2, [(-1, -9.4, -1, 2, 1.6, 2)], .15); add('ciro', '00011000', '11111111', 2, [(-1, -12, -5, 2, 4, 10)], .15); add('palmicka', '11111111', '33333332', 4, [(-1.5, -11.6, -1.5, 3, 3.6, 3)], .3)
    add('kudry', '32323232', '55555544', 7, [tuft()], .8, curl=True); add('afro', '22222222', '66666655', 8, [(-5.4, -11.4, -5.2, 10.8, 5, 10.8), (-5.4, -6.6, -2, 10.8, 5, 7.6)], .6, curl=True); add('trvala', '33222233', '66666655', 7, [(-5, -10, -4.8, 10, 3, 10)], .8, curl=True)
    # dlhé
    add('bob', '43222234', '88888874', 8); add('mikado', '33333333', '88888888', 8); add('pazik', '33333333', '77777777', 8); add('vlny', '43211234', '88888875', 8, [long(3)]); add('rovne', '43211234', '88888875', 8, [long(8)])
    add('lokne', '43222234', '88888865', 8, [long(4), *locks(3)], curl=True); add('polovica', '44321111', '88888864', 8, [long(4)]); add('vlk', '34232343', '77777654', 8, [(-3.6, -1, 3, 7.2, 4, 2)]); add('mullet', '22222222', '44444433', 8, [(-3, -2, 3, 6, 5, 2)]); add('dredy', '22222222', '66666654', 8, [(-4.4 + i * 2.4, -5, 3.6, 1.6, 10, 1.6) for i in range(4)] + locks(2)[:2], curl=True)
    # zopnuté
    bun = lambda s=4, y=-9.5: (-s / 2, y, 3, s, s, s)
    add('drdol', '32111123', '55555553', 7, [bun()]); add('uzol', '21000012', '44444442', 6, [(-1.5, -11.4, -.5, 3, 3.2, 3)], .35); add('korunka', '22222222', '55555554', 7, [(-4.8, -10, -4.8, 9.6, 2, 9.6)]); add('uzliky', '22111122', '44444443', 6, [(-5.6, -11, -1.5, 3.6, 3.6, 3.6), (2, -11, -1.5, 3.6, 3.6, 3.6)])
    add('konsky', '32111123', '44444443', 6, [(-1.5, -9, 4, 3, 3, 3), (-1.5, -7, 5, 3, 11, 2.4)]); add('culik', '22222222', '44444443', 5, [(-1, -4, 4, 2, 4, 2)]); add('cop', '32111123', '55555554', 7, [(-1.5, -2, 3.8, 3, 9, 2)]); add('vrkoc', '43211122', '55555554', 7, [(2.6, -2, -3.6, 2.6, 9, 2.6)])
    add('copy', '32222223', '55555554', 7, [(-5.6, -3, -1.5, 2, 8, 2.6), (3.6, -3, -1.5, 2, 8, 2.6)]); add('dvacopy', '33333333', '44444444', 6, [(-6.6, -7.6, -1.5, 2.4, 7, 3), (4.2, -7.6, -1.5, 2.4, 7, 3)]); add('sivycop', '21000012', '55555553', 7, [bun(3.4, -5), (-1.2, -2, 4, 2.4, 6, 2)])
    return out


# ------------------------------------------------------------------ veci do ruky (stred je v dlani)

def props():
    out = []
    def add(name, *boxes, **kw):
        p = Part('vec_' + name, **kw)
        for b in boxes: p.box('prop', *b)
        out.append(p)
    pole = lambda up, tok=WOOD: (-.5, -up, -1.3, 1, up + 12, 1, tok)
    page = lambda f, u, v, w, h: k('#efe2c0', .75) if f in 'tf' and v % 2 and 0 < u < w - 1 else '#efe2c0'
    add('kufor', (-1.5, 1.6, -3.5, 3, 5, 7, lambda f, u, v, w, h: GOLD if v == 1 and u in (1, 5) and f in 'lr' else k('#6a3a20', .8 if v == 0 else 1)), (-.5, .4, -1.5, 1, 1.2, 3, SHOE), hang=True)
    add('kabelka', (-1, 2.6, -2.5, 2, 4, 5, lambda f, u, v, w, h: GOLD if v == 1 and u == 2 else '#8a1f34'), (-.4, 0, -1.5, .8, 2.6, 3, lambda f, u, v, w, h: '#5a1422' if f in 'fb' or u in (0, w - 1) else None), hang=True)
    add('kosik', (-2.5, 3, -3, 5, 3, 6, lambda f, u, v, w, h: k('#c99a5a', .82 if (u + v) % 2 else 1)), (-1.8, 2, -2.2, 3.6, 1.4, 4.4, lambda f, u, v, w, h: RED if (u + v) % 2 else '#e8a03a'), (-.4, 0, -3, .8, 3, 6, lambda f, u, v, w, h: WOOD if v == 0 or u in (0, w - 1) else None), hang=True)
    add('vedro', (-2, 2.6, -2, 4, 4.4, 4, lambda f, u, v, w, h: '#5a9ad8' if f == 't' else STEEL if v == 1 else WOOD), (-.4, 0, -2, .8, 2.6, 4, lambda f, u, v, w, h: STEEL if v == 0 or u in (0, w - 1) else None), hang=True)
    add('doskakolies', (.3, -3, -2, 1, 13, 4, lambda f, u, v, w, h: RED if v in (2, h - 3) else '#a86a34'), *[(1.3, y, z, 1, 1.4, 1.4, INK) for y in (-1, 7) for z in (-2, .8)], hang=True)
    add('kladivo', (-.5, -2, -.5, 1, 9, 1, WOOD), (-1, 7, -2.5, 2, 2.4, 5, STEEL), hang=True)
    add('palica', pole(3), (-.6, -3.6, -2.6, 1.2, 1.2, 3.2, GOLD), pitch=14)
    add('zezlo', pole(8), (-1, -10, -1.8, 2, 2.4, 2, GOLD), pitch=14)
    add('halapartna', pole(17), (-.4, -21, -1.4, .8, 4, 1.2, STEEL), (-.3, -17, -4, .6, 4, 2.8, STEEL), pitch=14)
    add('kniha', (-2.5, -1, -4, 5, 1.6, 4, lambda f, u, v, w, h: page(f, u, v, w, h) if f == 'l' else GOLD if f == 't' and u in (2,) else '#8a2a3a'), pitch=58)
    add('doska', (-2.5, -2, -3.6, 5, 6, .8, lambda f, u, v, w, h: k('#efe2c0', .7) if f in 'fb' and v % 2 and 0 < u < w - 1 else '#efe2c0' if f in 'fb' and 0 < u < w - 1 and 0 < v < h - 1 else WOOD), pitch=58)
    add('zvitok', (-3.5, -.6, -2, 7, 1.6, 1.6, lambda f, u, v, w, h: RED if u in (3,) else '#efe2c0'), pitch=55)
    add('list', (-2.5, -1, -3, 5, 3, .5, lambda f, u, v, w, h: RED if u == 2 and v == 1 else '#f4ead2'), pitch=70)
    add('sviecka', (-1.5, -.2, -2.4, 3, .8, 3, GOLD), (-.5, -3.2, -1.4, 1, 3, 1, CREAM), (-.4, -4.8, -1.3, .8, 1.6, .8, '#ffc850'), pitch=60)
    add('kvety', (-.5, -1, -1.4, 1, 4, 1, WOOD), (-2, -4, -2.8, 4, 3, 4, lambda f, u, v, w, h: ['#d8506a', '#f0c040', '#f5f0ea', '#8a5ac8'][(u + 2 * v) % 4]), pitch=62)
    add('pohar', (-1.5, -2.6, -2.6, 3, 4, 3, lambda f, u, v, w, h: '#7a1f30' if f == 't' else k(GOLD, .8) if v == 3 else GOLD), pitch=64)
    add('pocitadlo', (-4.5, -3, -4, 9, 6, .8, lambda f, u, v, w, h: WOOD if u in (0, 8) or v in (0, 5) else [RED, '#e8b03a', '#3f6fb0', CREAM][v % 4] if (u + v) % 3 else INK), both=True, pitch=58)
    add('podnos', (-5, .6, -6, 10, 1, 6, WOOD), (-4, -1.4, -5, 2, 2, 2, GOLD), (-1, -1, -4.6, 3, 1.6, 3, '#c98a4a'), (2.6, -1.4, -5, 2, 2, 2, RED), both=True, pitch=58)
    add('lutna', (-5.5, -2, -4, 5, 6, 2, lambda f, u, v, w, h: INK if f == 'f' and u in (2, 3) and v in (2, 3) else '#c9843a'), (-.6, 0, -3.6, 8, 1.4, 1, SHOE), (7, -.6, -3.8, 2, 2.4, 1.4, '#c9843a'), both=True, pitch=52)
    add('macka', (-2, -.6, -4.4, 4, 3.6, 3, '#2b2630'), (-1.8, -3.6, -5, 3.6, 3, 3, lambda f, u, v, w, h: '#ffc850' if f == 'f' and v == 1 and u in (0, 3) else '#2b2630'), (-1.8, -4.8, -4, 1, 1.2, 1, '#2b2630'), (.8, -4.8, -4, 1, 1.2, 1, '#2b2630'), both=True, pitch=58)
    return out


def main():
    parts = sorted(outfits() + heads() + props(), key=lambda p: p.name)
    isles = {q[3]: None for p in parts for L in p.bones.values() for q in L}
    # Najprv vysoké kusy, potom nízke, vedľa seba po policiach.
    shelves, high = [], 0
    for i in sorted(isles, key=lambda i: (-i[1], -i[0], i[2])):
        s = next((s for s in shelves if s[2] >= i[1] and s[0] + i[0] <= W), None)
        if not s:
            s = [0, high, i[1]]
            shelves.append(s)
            high += i[1]
        isles[i] = (s[0], s[1])
        s[0] += i[0]
    high = -(-high // 64) * 64
    sheet = Image.new('RGBA', (W, high))
    for (w, h, data), at in isles.items(): sheet.paste(Image.frombytes('RGBA', (w, h), data), at)
    out = io.BytesIO()
    text = lambda s: out.write(struct.pack('>H', len(s)) + s.encode())
    out.write(struct.pack('>HHH', W, high, len(parts)))
    total, most = 0, (0, '')
    for p in parts:
        text(p.name)
        out.write(struct.pack('>BBBiiiB', p.covers, p.hides, len(p.colors), *(list(p.colors) + [0xFFFFFF] * 3)[:3], len(p.bones)))
        out.write(struct.pack('>BBB', p.hang, p.both, p.pitch))
        mine = 0
        for bone, quads in p.bones.items():
            text(bone)
            n = len(quads)
            mine += n
            out.write(struct.pack('>HHH', n, n, n))
            for normal, slot, corners, (w, h, data) in quads:
                x, y = isles[w, h, data]
                e = .02
                uv = [(x + e, y + h - e), (x + w - e, y + h - e), (x + w - e, y + e), (x + e, y + e)]
                out.write(struct.pack('>bbbB', *(v * 127 for v in normal), slot))
                for c, (u, v) in zip(corners, uv): out.write(struct.pack('>hhhHH', *(round(q * 512) for q in c), round(u * 16), round(v * 16)))
        total += mine
        most = max(most, (mine, p.name))
    sheet.save(RES / 'textures/entity/people.png', optimize=True)
    (RES / 'people.bin').write_bytes(gzip.compress(out.getvalue(), 9, mtime=0))
    print(len(parts), 'dielov', total, 'plôch, najviac', most, sheet.size, (RES / 'textures/entity/people.png').stat().st_size // 1024, 'kB +', (RES / 'people.bin').stat().st_size // 1024, 'kB')


main()
