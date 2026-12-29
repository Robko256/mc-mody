"""python3 vyjavy.py: malé 3D modely, z ktorých sú výjavy mocí (mora, páví brko, minca, kotva, blesk…).
Kostra a textúra pre GeckoLib; pohyb im dáva reign/client/Acts. Obrázok z písmen sa vytiahne do hĺbky: každé písmeno má farbu a hrúbku."""
import json, pathlib
from PIL import Image
RES = pathlib.Path(__file__).resolve().parents[3] / 'elite/src/main/resources/assets/realms_elite'
MODELS = {}


def rgb(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
def mul(c, k): return tuple(max(0, min(255, round(v * k))) for v in c)


class Model:
    def __init__(s, name, look=None):
        s.bones, s.px, s.lit, s.x, s.y, s.row = {}, {}, {}, 0, 0, 0
        s.bone('root'); MODELS[name] = s

    def bone(s, name, parent=None, pivot=(0, 0, 0), rot=None):
        s.bones[name] = b = {'name': name, 'pivot': list(pivot), 'cubes': []}
        if parent: b['parent'] = parent
        if rot: b['rotation'] = list(rot)
        return s

    def place(s, w, h):
        w, h = max(1, w), max(1, h)
        if s.x + w > 64: s.x, s.y, s.row = 0, s.y + s.row, 0
        at = (s.x, s.y); s.x += w; s.row = max(s.row, h)
        return at

    def cube(s, bone, origin, size, paint, glow=False, pivot=None, rot=None):
        """paint(face, u, v, w, h) = farba bodu plochy."""
        uv = {}
        for f, (w, h) in {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}.items():
            w, h = max(1, round(size[w])), max(1, round(size[h])); a, b = s.place(w, h)
            for v in range(h):
                for u in range(w):
                    c = paint(f, u, v, w, h); s.px[a + u, b + v] = c
                    if glow: s.lit[a + u, b + v] = c
            uv[f] = {'uv': [a, b], 'uv_size': [w, h]}
        c = {'origin': list(origin), 'size': list(size), 'uv': uv}
        if rot: c['pivot'], c['rotation'] = list(pivot or [o + d / 2 for o, d in zip(origin, size)]), list(rot)
        s.bones[bone]['cubes'].append(c)
        return s

    def box(s, bone, origin, size, color, glow=False, pivot=None, rot=None, mark=None):
        """Hranol s kresbou: svetlá horná hrana, tmavý spodok, zriedkavé škrabance."""
        base = rgb(color)

        def paint(f, u, v, w, h):
            k = 1.0
            if h > 2 and v == 0 or w > 3 and u == 0: k = 1.16
            if h > 2 and v == h - 1 or w > 3 and u == w - 1: k = 0.78
            if f == 'up': k *= 1.08
            if f == 'down': k *= 0.72
            if w > 4 and h > 4 and (u * 7 + v * 13 + len(f)) % 23 == 0: k *= 0.86
            return rgb(mark[1]) if mark and mark[0](f, u, v, w, h) else mul(base, k)
        return s.cube(bone, origin, size, paint, glow, pivot, rot)

    def art(s, bone, rows, colors, at=(0, 0, 0), plane='xy', thick=1.0, deep=None, glow='', px=1.0, flip=False):
        """Obrázok z písmen; rovnaké susedné písmená sa spoja do jedného hranola."""
        deep = deep or {}; rows = [r[::-1] if flip else r for r in rows]; used = set()
        W = len(rows[0])
        for y, r in enumerate(rows):
            assert len(r) == W, (r, W)
            for x, ch in enumerate(r):
                if ch == '.' or (x, y) in used: continue
                w = 1
                while x + w < W and r[x + w] == ch and (x + w, y) not in used: w += 1
                h = 1
                while y + h < len(rows) and all(rows[y + h][x + i] == ch and (x + i, y + h) not in used for i in range(w)): h += 1
                used |= {(x + i, y + j) for i in range(w) for j in range(h)}
                t = deep.get(ch, thick); c = rgb(colors[ch])

                def paint(f, u, v, a, b, c=c, x=x, y=y):
                    return mul(c, (0.8 if f in ('east', 'west', 'down') else 1.0) * (0.94 if (u + v + x + y) % 2 else 1.04))
                left = at[0] - (W if flip else 0) * px + x * px
                o, d = ([left, at[1] + (len(rows) - y - h) * px, at[2] - t / 2], [w * px, h * px, t]) if plane == 'xy' else ([left, at[1] - t / 2, at[2] + y * px], [w * px, t, h * px])
                s.cube(bone, o, d, paint, ch in glow)
        return s


# ---------------------------------------------------------------- mory a perá
KRIDLO = ["......vvv", "...vvvVVd", ".vvVVwwVd", "vVVVwKwVd", "vVVVVwwd.", "dVVVVVd..", ".dVVVd...", "..vVwVd..", "..dVVVd..", "...ddd..."]


def mora(name, body, col, glow='w'):
    m = Model(name)
    m.box('root', (-1, -1, -3), (2, 2, 6), body).box('root', (-1.5, -1.2, -5), (3, 2.4, 2.4), body)
    m.box('root', (-0.8, -0.8, 3), (1.6, 1.6, 2.5), col['V'], mark=(lambda f, u, v, w, h: (u + v) % 2 == 0, col['d']))
    for s in (-1, 1): m.box('root', (s * 1.0 - 0.25, 0.8, -8), (0.5, 0.5, 3.5), col['v'], rot=(-25, s * -22, 0), pivot=(s, 1, -5))
    m.bone('kr_r', 'root', (0.8, 0.5, 0)).bone('kr_l', 'root', (-0.8, 0.5, 0))
    m.art('kr_r', KRIDLO, col, (0.8, 0.5, -5), 'xz', 0.6, {'w': 0.9, 'K': 1.2}, glow)
    m.art('kr_l', KRIDLO, col, (-0.8, 0.5, -5), 'xz', 0.6, {'w': 0.9, 'K': 1.2}, glow, flip=True)


mora('mora', '3A1F66', dict(d='4A2290', V='8A3FF0', v='BE8CFF', w='F6ECFF', K='2A1550'))
mora('mora_biela', 'BDB2D6', dict(d='A79BC6', V='E6E0F5', v='FFFFFF', w='B58CFF', K='3B2A5A'))
PERO = ["...bbb...", "..bBBBb..", ".bBcccBb.", ".bccgccb.", "bBcgKgcBb", "bBcgKgcBb", ".bccgccb.", ".bBcccBb.", "..bBQBb..", ".bBBQBBb.", "..bBQBb..", ".bBBQBBb.", "..bBQBb..", "..bBQBb..", "...bQb...", "...bQb...", "....Q....", "....Q....", "....q....", "....q...."]
Model('pero').art('root', PERO, dict(b='1B2F9E', B='2F55E0', c='6DB6FF', g='F0C65A', K='0B1030', Q='E0B040', q='9A7420'), (-4.5, 0, 0), thick=0.8, deep=dict(c=1.4, g=1.9, K=2.4, Q=1.5, q=1.2), glow='cg')

# ---------------------------------------------------------------- drobné veci
Model('minca').art('root', ["...rrrr...", ".rrGGGGrr.", ".rGGllGGr.", "rGGlGGlGGr", "rGGlGGGGGr", "rGGlGGGGGr", "rGGlGGlGGr", ".rGGllGGr.", ".rrGGGGrr.", "...rrrr..."], dict(r='B07A18', G='F2C230', l='FFF0A0'), (-5, -5, 0), thick=1.4, deep=dict(r=2, l=1.9), glow='l')
k = Model('kamen')
k.box('root', (-4, -3, -3), (8, 6, 6), '7E7B78', rot=(12, 20, 8)).box('root', (-2, 1, -4), (6, 5, 5), '94908A', rot=(-18, 40, 15)).box('root', (-5, -4, -1), (5, 4, 5), '625F5E', rot=(25, -15, 30))
i = Model('lad')
i.box('root', (-3, 0, -3), (6, 9, 6), '8FC4EE').box('root', (-2, 9, -2), (4, 8, 4), 'B8DEFA', True).box('root', (-1, 17, -1), (2, 6, 2), 'EAF7FF', True)
i.box('root', (1, 0, -2), (4, 11, 4), 'A4D2F4', rot=(0, 20, -24), pivot=(2, 0, 0)).box('root', (-5, 0, -1), (3, 9, 3), '7FB6E6', rot=(10, 0, 28), pivot=(-3, 0, 0)).box('root', (-1, 0, 1), (3, 8, 3), 'C9E7FB', rot=(28, 0, 0), pivot=(0, 0, 2))
l = Model('list').bone('chlopna', 'root', (0, 4, -0.5))
l.box('root', (-6, -4, -0.5), (12, 8, 1), 'EADBB4').box('root', (-5, -3, -0.8), (10, 0.6, 0.4), 'B79E6C').box('root', (-5, -1.4, -0.8), (7, 0.6, 0.4), 'B79E6C')
l.art('chlopna', ["pppppppppppp", ".pppppppppp.", "..pppppppp..", "...pppppp...", "....pppp...."], dict(p='D8C492'), (-6, -1, -0.9), thick=0.6).box('chlopna', (-1.5, -2, -2), (3, 3, 1.4), '6E33C8', True)
r = Model('ruza')
r.box('root', (-0.5, -12, -0.5), (1, 11, 1), '6B5436').box('root', (0.5, -8, -0.5), (3, 1, 2), '8A7048', rot=(0, 0, 28)).box('root', (-3.5, -5, -0.5), (3, 1, 2), '8A7048', rot=(0, 0, -28))
r.box('root', (-2, -1, -2), (4, 5, 4), 'F1E6EE')
for a in range(5): r.box('root', (-1.8, -1, 1.6), (3.6, 4, 1), 'FFFFFF' if a % 2 else 'E3CFE0', rot=(24, a * 72, 0), pivot=(0, -1, 0))
r.box('root', (-1, 3.4, -1), (2, 1.4, 2), 'C9A0C4')
Model('srdce').art('root', [".hhh...hhh.", "hHHHh.hHHHh", "hHlHHhHHHHh", "hHlHHHHHHHh", "hHHHHHHHHHh", ".hHHHHHHHh.", "..hHHHHHh..", "...hHHHh...", "....hHh....", ".....h....."], dict(h='A8386E', H='E0588F', l='FFC4DC'), (-5.5, -5, 0), thick=2.4, deep=dict(H=4, l=4.6), glow='l')
j = Model('jantar')
j.box('root', (-3, -3, -3), (6, 6, 6), 'E89A1E', True).box('root', (-4, -2, -2), (8, 4, 4), 'F2B03A').box('root', (-2, -4, -2), (4, 8, 4), 'F2B03A').box('root', (-2, -2, -4), (4, 4, 8), 'F2B03A').box('root', (-2.4, 1.4, -3.6), (2, 2, 1), 'FFF0B0', True)
for n, a, b, c in (('crepina', '4A2390', '8A4BE8', 'E2CCFF'), ('crepina_modra', '1B2F9E', '3F6BF0', 'CFE2FF')):
    Model(n).box('root', (-1.5, -6, -1), (3, 8, 2), b).box('root', (-1, 2, -0.7), (2, 4, 1.4), c, True).box('root', (0.5, -5, -0.6), (3, 6, 1.4), a, rot=(0, 0, -24)).box('root', (-0.6, -9, -0.5), (1.4, 3, 1), a)
b = Model('bublina')
b.box('root', (-3, -4, -3), (6, 8, 6), '4E86D6').box('root', (-4, -3, -3), (8, 6, 6), '4E86D6').box('root', (-3, -3, -4), (6, 6, 8), '4E86D6').box('root', (-2.4, 0.6, -4.4), (2, 2, 1), 'F2FAFF', True).box('root', (0.6, -2, -4.3), (1, 1, 0.6), 'BFE0FF', True)

# ---------------------------------------------------------------- nite, reťaze a zbrane
Model('nit').box('root', (-0.5, -0.5, 0), (1, 1, 16), 'F2DDA6', True)
c = Model('retaz')
for x in (-3, 1.4): c.box('root', (x, -1, 0), (1.6, 2, 9), '6B7078')
for z in (-1, 8.4): c.box('root', (-3, -1, z), (6, 2, 1.6), '8B919B')
# Symbiont, ktorý sa tiahne z kukly do človeka: nerovná čierna hmota s fialovými žilami.
l = Model('sluz').box('root', (-1.2, -1.2, 0), (2.4, 2.4, 16), '100C18').box('root', (-1.8, -1.5, 3), (3.4, 3, 5), '17111F').box('root', (-1.4, -1.9, 10), (3, 3.4, 4), '0C0912')
l.box('root', (-0.4, 1, 0), (0.8, 0.8, 9), 'A56BF2', True).box('root', (1, -0.4, 7), (0.8, 0.8, 9), 'A56BF2', True).box('root', (-1.9, 0.2, 9), (0.8, 0.8, 6), '6E33C8', True)
a = Model('kotva')
a.box('root', (-1, 0, -1), (2, 20, 2), '4C525C').box('root', (-5, 16, -1), (10, 2, 2), '6B7078').box('root', (-2, 20, -0.8), (4, 1.4, 1.6), '8B919B').box('root', (-2, 23, -0.8), (4, 1.4, 1.6), '8B919B')
for s in (-2.4, 1): a.box('root', (s, 20, -0.8), (1.4, 4, 1.6), '8B919B')
for s in (-1, 1):
    a.box('root', (s * 4 - 4, -1, -1), (8, 2.6, 2), '5A606B', rot=(0, 0, s * -28), pivot=(0, 0, 0)).box('root', (s * 8 - 1.5, 2, -1.6), (3, 6, 3.2), '7A818C', rot=(0, 0, s * -12))
Model('ihla').box('root', (-0.6, -0.6, -10), (1.2, 1.2, 16), 'D9DEE8').box('root', (-0.3, -0.3, -13), (0.6, 0.6, 3), 'FFFFFF', True).box('root', (-1.2, -0.5, 6), (0.8, 1, 4), 'C0C6D2').box('root', (0.4, -0.5, 6), (0.8, 1, 4), 'C0C6D2').box('root', (-1.2, -0.5, 10), (2.4, 1, 0.8), 'C0C6D2').box('root', (-0.4, -0.4, 7), (0.8, 0.8, 14), 'FFA63A', True)
x = Model('kriz').bone('nite', 'root', (0, 0, 0))
x.box('root', (-9, 0, -1.5), (18, 2, 3), '6B4426').box('root', (-1.5, 0.2, -9), (3, 2, 18), '7C5230').box('root', (-2, 1.6, -2), (4, 2, 4), 'D4A84A')
for q, z in ((-8, 0), (8, 0), (0, -8), (0, 8)): x.box('nite', (q - 0.3, -40, z - 0.3), (0.6, 40, 0.6), 'FFF0CC', True)
m = Model('mec')
m.box('root', (-1.5, 4, -0.6), (3, 22, 1.2), 'C9CFDA').box('root', (-0.4, 5, -0.8), (0.8, 20, 1.6), '8E95A3').box('root', (-1, 1, -0.5), (2, 3, 1), 'F2F5FA', True).box('root', (-5, 26, -1), (10, 2, 2), 'D4A84A').box('root', (-1, 28, -1), (2, 6, 2), '3A2A5C').box('root', (-1.6, 34, -1.6), (3.2, 3, 3.2), 'D4A84A')
Model('cepel').box('root', (-1, -0.4, 0), (2, 0.8, 9), '3B3F48').box('root', (-1.4, -0.3, -2), (2.8, 0.6, 2), '8E95A3').art('root', ["..s.", ".ss.", ".sse", "ssse", "ssse", ".sse"], dict(s='C9CFDA', e='FFFFFF'), (-2, 0, -8), 'xz', 0.5, glow='e')
SEK = ["...........eeeeee...........", ".......eeeewwwwwweeee.......", "....eeewwwwmmmmmmwwwweee....", "..eewwwmmmmmddddmmmmmwwwee..", ".ewwmmmddd........dddmmmwwe.", "ewmmdd................ddmmwe", "emd......................dme", "d..........................d"]
for n, col in (('sek', dict(e='F4E8FF', w='C79BFF', m='7B3BD8', d='3A1C78')), ('sek_ocel', dict(e='FFFFFF', w='D5DAE4', m='8E95A3', d='4A1018'))): Model(n).art('root', SEK, col, (-14, 0, -8), 'xz', 0.8, dict(w=1.3, e=0.6, m=1.6), 'ew')

# ---------------------------------------------------------------- výjavy, ktoré stoja na mieste
f = Model('flasa')
f.box('root', (-4, 0, -4), (8, 7, 8), '6E33C8', True).box('root', (-4.5, 7, -4.5), (9, 2, 9), 'A9B6C6').box('root', (-2, 9, -2), (4, 4, 4), 'A9B6C6').box('root', (-1.6, 13, -1.6), (3.2, 2, 3.2), '7C5230').box('root', (-3, 2, -4.6), (6, 4, 0.8), 'EADBB4')
p = Model('prsten').bone('druhy', 'root', (0, 0, 0))
for bone, col, ox, rot in (('root', 'F2C230', -3, None), ('druhy', 'E9A6C6', 3, None)):
    for o, d in (((-4, 3, -1), (8, 2, 2)), ((-4, -5, -1), (8, 2, 2)), ((-5, -4, -1), (2, 8, 2)), ((3, -4, -1), (2, 8, 2))): p.box(bone, (o[0] + ox, o[1], o[2]) if bone == 'root' else (o[0] + ox, o[1], o[2] - 0.2), d, col)
p.box('druhy', (1.5, 5, -1.5), (3, 3, 3), 'FFFFFF', True)
t = Model('pasca').bone('cel_r', 'root', (0, 1, 0)).bone('cel_l', 'root', (0, 1, 0))
t.box('root', (-4, 0, -4), (8, 1.4, 8), '4C525C').box('root', (-1.5, 1.2, -1.5), (3, 0.8, 3), 'D4A84A', True)
for s, bn in ((1, 'cel_r'), (-1, 'cel_l')):
    t.box(bn, (s * 11 - 1, 0.4, -8), (2, 2, 16), '6B7078')
    for z in (-9, 7): t.box(bn, (min(0, s * 11), 0.4, z), (11, 2, 2), '6B7078')
    for z in (-7, -3, 1, 5): t.box(bn, (s * 11 - 0.8, 2.4, z), (1.6, 3, 2), 'C9CFDA')
o = Model('mrak').bone('blesk', 'root', (0, 0, 0))
for q, d, col in (((-10, 0, -5), (20, 6, 10), '5C6A8C'), ((-7, 5, -4), (9, 5, 8), '7C8BB0'), ((0, 5, -3), (8, 4, 7), '9AA8CC'), ((-13, 1, -3), (5, 4, 6), '4E5A7A'), ((8, 1, -4), (6, 4, 7), '4E5A7A')): o.box('root', q, d, col)
o.art('blesk', ["...yyy", "..yyy.", ".yyy..", "yyyyyy", "...yyy", "..yyy.", ".yyy..", "yyyyy.", "..yy..", ".yy...", ".y....", "y....."], dict(y='FFE680'), (-6, -24, 0), thick=1.6, glow='y', px=2)
h = Model('svatoziara').bone('luce', 'root', (0, 0, 0))
for g in range(12): h.box('root', (-2.4, -0.8, 7), (4.8, 1.6, 2), 'F2D468', True, (0, 0, 0), (0, g * 30, 0))
for g in range(8): h.box('luce', (-0.6, -0.5, 9), (1.2, 1, 6 if g % 2 else 9), 'FFF4C4', True, (0, 0, 0), (0, g * 45, 0))
s = Model('stit')
s.box('root', (-7, 0, -2), (14, 22, 4), '7D7E88').box('root', (-7, 22, -2), (4, 4, 4), '8F909A').box('root', (3, 22, -2), (4, 4, 4), '8F909A').box('root', (-8, 0, -3), (16, 4, 6), '5E5F69').box('root', (-5, 8, -2.6), (10, 1.2, 0.8), 'D4A84A').box('root', (-0.6, 5, -2.6), (1.2, 14, 0.8), 'D4A84A')
CIF = [".....rrrrrr.....", "...rrFFIIFFrr...", "..rFFFFIIFFFFr..", ".rFFFFFFFFFFFFr.", ".rFFFFFFFFFFFFr.", "rFFFFFFFFFFFFFFr", "rFFFFFFFFFFFFFFr", "rIIFFFFFFFFFFIIr", "rIIFFFFFFFFFFIIr", "rFFFFFFFFFFFFFFr", "rFFFFFFFFFFFFFFr", ".rFFFFFFFFFFFFr.", ".rFFFFFFFFFFFFr.", "..rFFFFIIFFFFr..", "...rrFFIIFFrr...", ".....rrrrrr....."]
w = Model('hodiny').bone('velka', 'root', (0, 0, -1)).bone('mala', 'root', (0, 0, -1))
w.art('root', CIF, dict(r='C79A3A', F='1C2350', I='F0D27A'), (-8, -8, 0), thick=1.6, deep=dict(r=3, I=2.4), glow='I').box('velka', (-0.5, 0, -1.8), (1, 6.5, 0.8), 'F4F0FF', True).box('mala', (-0.6, 0, -2.4), (1.2, 4, 0.8), 'F0D27A', True).box('root', (-1, -1, -2.8), (2, 2, 1.6), 'C79A3A')
for z in (1.6, 1.9): w.box('velka' if z < 1.8 else 'mala', (-0.5, 0, z), (1, 6.5 if z < 1.8 else 4.5, 0.8), 'F4F0FF' if z < 1.8 else 'F0D27A', True)
Model('maska').art('root', ["..vvvvbbbb..", ".vVVVVBBBBb.", "vVVVVVBBBBBb", "vVKKVVBBKKBb", "vVKKKVBKKKBb", "vVVVVVBBBBBb", ".vVVVVBBBBb.", ".vVVKKKKBBb.", "..vVVKKBBb..", "...vVVBBb...", "....vvbb...."], dict(v='A56BF2', V='6E33C8', b='6DB6FF', B='2F55E0', K='0B0818'), (-6, -5, 0), thick=1.6, deep=dict(V=2.4, B=2.4, K=0.8), glow='vb')

for d in ('geckolib/models/entity/vyjav', 'textures/entity/vyjav'): (RES / d).mkdir(parents=True, exist_ok=True)
for n, m in MODELS.items():
    H = 16
    while H < m.y + m.row: H *= 2
    assert H <= 256, (n, m.y)
    for suffix, px in (('', m.px), ('_glowmask', m.lit)):
        im = Image.new('RGBA', (64, H))
        for at, c in px.items(): im.putpixel(at, c + (255,))
        im.save(RES / f'textures/entity/vyjav/{n}{suffix}.png')
    geo = {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {'identifier': f'geometry.{n}', 'texture_width': 64, 'texture_height': H, 'visible_bounds_width': 4, 'visible_bounds_height': 4, 'visible_bounds_offset': [0, 1, 0]}, 'bones': list(m.bones.values())}]}
    (RES / f'geckolib/models/entity/vyjav/{n}.geo.json').write_text(json.dumps(geo, separators=(',', ':')) + '\n')
print(len(MODELS), {n: sum(len(b['cubes']) for b in m.bones.values()) for n, m in MODELS.items()}, ' '.join(MODELS))
