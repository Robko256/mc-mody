"""Stavba z obyčajných blokov hry: strechy zo schodov a polblokov, okná zo skla, padacie dvierka, dvere, rímsy.

Tvarované kusy sady ostávajú len pre nábytok, svietidlá a nápisy. Vzhľad domu určuje `style(…)`, ktorý nastaví materiály fasády.
"""
import math
import kit, sada
from kit import AIR, blocks, put, hsh, _full

FACE = sada.FACE
ROOF = set()                       # bunky strechy (schody a polbloky), aby ich interiér a audit poznali
PLAIN = dict(modern=True, glass="glass_pane", sill="spruce", shutter=None, lintel=None, trim="smooth_quartz", pillar=None, door="spruce", rim=None, awning="waxed_oxidized_copper_trapdoor", spandrel=None, planter=True, roof=None)
S = dict(PLAIN)


def style(**k):
    """Materiály fasády. sill/shutter = drevo alebo celé meno dvierok, lintel/trim/rim = rodina schodov, glass = sklenená tabuľa alebo blok."""
    S.clear(); S.update(PLAIN); S.update(k)


# ---------------------------------------------------------------- rodiny blokov
WOODS = ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "bamboo", "crimson", "warped")
_FULL = {"quartz": "quartz_block", "purpur": "purpur_block", "smooth_quartz": "smooth_quartz", "stone": "stone"}


def full(fam):
    """Celý blok rodiny schodov."""
    if fam in WOODS: return fam + "_planks"
    if fam in _FULL: return _FULL[fam]
    if fam.endswith("brick") or fam.endswith("tile"): return fam + "s"
    return fam


def stair(fam, facing, top=False): return f"{fam}_stairs[facing={FACE.get(facing, facing)},half={'top' if top else 'bottom'}]"
def slab(fam, top=False): return f"{fam}_slab[type={'top' if top else 'bottom'}]"
def trap(m, facing, top=False, open_=False): return f"{m if 'trapdoor' in m else m + '_trapdoor'}[facing={FACE.get(facing, facing)},half={'top' if top else 'bottom'},open={'true' if open_ else 'false'}]"


def free(c): return c not in blocks and c not in sada.items


def pick(fam, c, k=0.0):
    """Zmes rodín: meno, alebo ((rodina, od výšky), …) s mäkkým prechodom; k = výška 0..1."""
    if isinstance(fam, str): return fam
    if callable(fam): return fam(*c)
    t = k + (hsh(*c) - 50) / 420
    out = fam[0][0]
    for m, a in fam:
        if t >= a: out = m
    return out


# ---------------------------------------------------------------- strecha
FAMS = {"slate": "deepslate_tile", "clay": "waxed_cut_copper", "copper": "waxed_oxidized_cut_copper", "thatch": "bamboo", "wood": "dark_oak", "lead": "polished_tuff", "green": "dark_prismarine",
        "blue": "warped", "plum": "mangrove", "gold": "waxed_exposed_cut_copper"}


def cell(h, x, z):
    """Čo patrí do stĺpca strechy: (druh, spodok v blokoch, smer hore do svahu)."""
    c = h(x + .5, z + .5)
    gx, gz = h(x + .98, z + .5) - h(x + .02, z + .5), h(x + .5, z + .98) - h(x + .5, z + .02)
    p = max(abs(gx), abs(gz))
    if p < .8:
        t = round(c * 2 + .001) / 2
        return ("slab", math.floor(t), None) if t % 1 else ("top" if p > .1 else "full", int(t) - 1, None)
    d = ("s" if gz > 0 else "n") if abs(gz) >= abs(gx) - .01 else ("e" if gx > 0 else "w")
    return "stair", math.floor(c - .5 + .501), d


def roof(region, h, y0, fam, rim=None):
    """Strecha z výškového poľa: region = stĺpce, h(x, z) = výška nad y0. Strmšie časti sa podložia celými blokmi."""
    K = {c: cell(h, *c) for c in region}
    hi = max((k[1] for k in K.values()), default=1) or 1
    lo = min((k[1] for k in K.values()), default=0)
    top = lambda q: q[1] + (.5 if q[0] in ("slab", "stair") else 1)
    for (x, z), (kind, k, d) in K.items():
        near = [K[n] for n in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)) if n in K]
        down = min([n[1] for n in near] + [k])
        m = pick(fam, (x, k, z), (k - lo) / max(1, hi - lo))
        if rim and kind != "full":
            out = [n for n in ((x + 1, z, "x"), (x - 1, z, "x"), (x, z + 1, "z"), (x, z - 1, "z")) if n[:2] not in region]
            if out: m = rim
        if kind in ("slab", "top"):                                # medzi polblokmi nesmie ostať škára
            low = min([top(n) for n in near] + [k])
            if kind == "top" and low < k + .5: kind = "full"
            if low < k: down = min(down, math.floor(low) - 1)
        for y in range(down + 1, k):
            c = (x, y0 + y, z)
            if not (c in blocks and _full(blocks[c])): put(*c, full(m)); ROOF.add(c)
        c = (x, y0 + k, z)
        ROOF.add(c); sada.roofs.add(c)
        if c in blocks and _full(blocks[c]): continue
        sada.items.pop(c, None)
        put(*c, stair(m, d) if kind == "stair" else slab(m) if kind == "slab" else slab(m, True) if kind == "top" else full(m))
    _close(K, y0)


def _close(K, y0):
    """Dotiahne obvodový múr až pod strechu, aby pod odkvapom neostala škára."""
    F = lambda x, z: _full(blocks.get((x, y0 - 1, z), AIR)) and blocks.get((x, y0 - 1, z), AIR) != AIR
    for (x, z), (_, k, _) in K.items():
        if k > 0 and F(x, z) and not all(F(*n) for n in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1))):
            for y in range(y0, y0 + k):
                if blocks.get((x, y, z), AIR) == AIR: put(x, y, z, blocks[(x, y0 - 1, z)])


def gable(f, L, h, y0, tex, k0=0):
    """Štít z celých blokov až pod strechu; f = ľavý dolný blok pri pohľade zvonka."""
    for i in range(L):
        x, _, z = f.cell(i, 0, 0)
        for y in range(k0, cell(h, x, z)[1]):
            if (x, y0 + y, z) in ROOF and (x, y0 + y, z) in blocks: continue
            t = tex(x, y0 + y, z) if callable(tex) else tex.split("/")[-1]
            put(x, y0 + y, z, t)


def is_roof(c): return c in ROOF and c in blocks or c in sada.items and sada.items[c][0].startswith("biz_roof")


# ---------------------------------------------------------------- otvory
def _glass(f, w, h, y=0):
    for i in range(w):
        for j in range(y, h): f.put(i, j, 0, S["glass"])


def _hang(f, i, j, k, s):
    if free(f.cell(i, j, k)): f.put(i, j, k, s)


def window(f, w, h, arch=False, hood="flat", box=False, warm=False, wood=None, door=0):
    """Okno w × h: sklo, parapet z dvierok, voliteľné okenice, preklad zo schodov alebo polblokov, kvetináč."""
    for i in range(w):
        for j in range(h): f.put(i, j, 0, AIR)
    _glass(f, w, h)
    o = f.f
    if door:
        c = w // 2
        for j in range(3): f.put(c, j, 0, AIR)
        return
    for i in range(w):
        if box and S["planter"]: _hang(f, i, -1, 1, ("flowering_azalea_leaves" if hsh(f.x + i, f.y, f.z) % 3 else "azalea_leaves") + "[persistent=true]"); _hang(f, i, -1, 2, trap(S["sill"], o, False, True))
        elif S["sill"]: _hang(f, i, -1, 1, trap(S["sill"], sada.OPP[o], True))
    if S["shutter"]:
        for i in (-1, w):
            for j in range(h): _hang(f, i, j, 1, trap(S["shutter"], o, False, True))
    if S["lintel"] and hood:
        L = S["lintel"]
        l, r = {"s": "ew", "n": "we", "e": "ns", "w": "sn"}[o]
        for i in range(w):
            s = slab(L) if hood == "flat" or w == 1 or 0 < i < w - 1 else stair(L, l if i == 0 else r)
            _hang(f, i, h, 1, s)


def office_window(f, w, h, wood=None, lit=False, spandrel=True):
    """Pásové okno: sklo cez celú šírku, pod ním farebný pás."""
    _glass(f, w, h)
    if spandrel and S["spandrel"]:
        for i in range(w): f.put(i, -1, 0, S["spandrel"])


def door(f, h=3, w=1, hood=True, tex=None, open=True):
    """Skutočné dvere, ktoré sa dajú otvárať, nadsvetlík a strieška."""
    for i in range(w):
        for j in range(h): f.put(i, j, 0, AIR)
    n = sada.OPP[f.f]
    a = w // 2 - (0 if w % 2 else 1)
    for i in range(w):
        if i in ((a,) if w % 2 else (a, a + 1)):
            hinge = "left" if i == a else "right"
            for j, q in ((0, "lower"), (1, "upper")): f.put(i, j, 0, f"{S['door']}_door[facing={FACE[n]},half={q},hinge={hinge},open=false]")
            for j in range(2, h): f.put(i, j, 0, S["glass"])
        else:
            for j in range(h): f.put(i, j, 0, S["glass"])
    if hood:
        for i in range(-1, w + 1): _hang(f, i, h, 1, slab(S["lintel"] or S["trim"]))


def arch(f, w, h, tex, kind="open", z=None, trim=None, key=True, d=3, warm=False, wood=None, rise=None, sill=0, gothic=False):
    """Oblúk zo schodov: horné rohy otvoru zaoblia obrátené schody rodiny S['trim']."""
    for i in range(w):
        for j in range(h): f.put(i, j, 0, AIR)
    if kind == "glass": _glass(f, w, h)
    if kind == "door":
        a = (w - 1) // 2
        two = w % 2 == 0
        _glass(f, w, h)
        door(f.at(a, 0, 0), h, 2 if two else 1, hood=False)
    l, r = {"s": "we", "n": "ew", "e": "sn", "w": "ns"}[f.f]
    m = S["trim"]
    if w >= 3 or kind == "open" and w == 2:
        f.put(0, h - 1, 0, stair(m, l, True)); f.put(w - 1, h - 1, 0, stair(m, r, True))
    if kind == "glass" and S["sill"]:
        for i in range(w): _hang(f, i, -1, 1, trap(S["sill"], sada.OPP[f.f], True))


def shopfront(f, w, h=3, awn=True, warm=True, tex=None):
    """Výklad: sklo od pása, plechová markíza z medených dvierok."""
    _glass(f, w, h)
    if awn:
        for i in range(-1, w + 1): _hang(f, i, h - 1 + 1, 1, trap(S["awning"], sada.OPP[f.f], False))


def oriel(f, w, h, d=12, tex=None, roof_tex=None):
    """Arkier z blokov: vystupuje o jeden blok."""
    m = S["trim"]
    o = f.f
    for i in range(w):
        for j in range(h): f.put(i, j, 0, AIR); f.put(i, j, 1, S["glass"] if 0 < j < h - 1 or h < 3 else full(m))
        f.put(i, -1, 1, stair(m, sada.OPP[o], True)); f.put(i, h, 1, stair(S["roof"] or m, sada.OPP[o]))


# ---------------------------------------------------------------- členenie fasády
def ring(fs, y, s, sides="senw"):
    """Pás blokov pred stenami vo výške bloku y (aj na nárožiach); s(smer) = stav."""
    for k in sides:
        f, L = fs[k]
        for i in range(-1 if k in "sn" else 0, L + (1 if k in "sn" else 0)): _hang(f, i, y - f.y, 1, s(k))


def band(fs, y, depth=6, h=1.0, gold=False, dent=False, sides="senw", tex=None):
    """Rímsa: hlavná (gold/dent) z obrátených schodov, medzi poschodiami polblok."""
    Y = next(iter(fs.values()))[0].y + int(y // 16)
    m = S["trim"]
    if gold or dent or depth >= 8: ring(fs, Y, lambda k: stair(m, sada.OPP[k], True), sides)
    else: ring(fs, Y, lambda k: slab(m, True), sides)


def quoins(fs, h, sides="senw", d=0, tex=None, y=0):
    """Nárožia z iného bloku."""
    if not S["pillar"]: return
    for k in sides:
        f, L = fs[k]
        for i in (0, L - 1):
            for j in range(y // 16, y // 16 + h):
                c = f.cell(i, j, 0)
                if c in blocks and _full(blocks[c]): f.put(i, j, 0, S["pillar"])


def plinth(*a, **k): pass


def pier(f, h, w=8, d=5, x=8, tex=None, base=True, cap=True, y=0):
    """Pilier pred stenou cez viac poschodí."""
    m = S["pillar"] or full(S["trim"])
    for j in range(y // 16, h): _hang(f, x // 16, j, 1, m)


def fitout(*a, **k): pass


# ---------------------------------------------------------------- dokončenie: tvary schodov a napojenie skla
_CCW = {"north": "west", "west": "south", "south": "east", "east": "north"}
_OPP = {"north": "south", "south": "north", "east": "west", "west": "east"}
_VEC = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}


def _prop(s, k):
    i = s.find(k + "=")
    return s[i + len(k) + 1:].split(",")[0].split("]")[0] if i >= 0 else None


def finish():
    """Rovnaké pravidlá ako hra: rohové schody a napojené tabule, mreže, ploty a múriky."""
    st = {c: (_prop(s, "facing"), _prop(s, "half")) for c, s in blocks.items() if "_stairs" in s}
    for c, (d, half) in st.items():
        at = lambda q: st.get((c[0] + _VEC[q][0], c[1], c[2] + _VEC[q][1]))
        ok = lambda q: at(q) is None or at(q) != (d, half)
        shape = "straight"
        a, b = at(d), at(_OPP[d])
        ax = lambda q: q in ("north", "south")
        if a and a[1] == half and ax(a[0]) != ax(d) and ok(_OPP[a[0]]): shape = "outer_left" if a[0] == _CCW[d] else "outer_right"
        elif b and b[1] == half and ax(b[0]) != ax(d) and ok(b[0]): shape = "inner_left" if b[0] == _CCW[d] else "inner_right"
        blocks[c] = f"{blocks[c].split('[')[0]}[facing={d},half={half},shape={shape}]"
    thin = lambda s: any(k in s for k in ("_pane", "_bars"))
    for c, s in list(blocks.items()):
        n = s.split("[")[0]
        if not (thin(n) or n.endswith("_fence")) or ":" in n: continue
        con = {}
        for q, (x, z) in _VEC.items():
            t = blocks.get((c[0] + x, c[1], c[2] + z), "")
            m = t.split("[")[0]
            con[q] = bool(t) and (_full(t) and "leaves" not in t or m.endswith("glass") or (thin(m) if thin(n) else m.endswith("_fence"))
                                  or "_stairs" in t and _prop(t, "facing") == q)
        blocks[c] = n + "[" + ",".join(f"{q}={'true' if v else 'false'}" for q, v in sorted(con.items())) + "]"


def dormer(f, back=0):
    """Vikier v strmej streche: okno 2 × 2 v rovine steny, bočné múriky a strieška. f = blok steny pod strechou."""
    m = full(S["roof"] if isinstance(S["roof"], str) else "deepslate_tile")
    for i in range(-1, 3):
        for j in (0, 1, 2):
            for k in (0, -1):
                c = f.cell(i, j, k)
                ROOF.discard(c); sada.roofs.discard(c); sada.items.pop(c, None)
                f.put(i, j, k, (S["glass"] if k == 0 and j else m if j == 0 else AIR) if 0 <= i < 2 else m)
        for k in (0, -1):
            c = f.cell(i, 3, k)
            ROOF.add(c); f.put(i, 3, k, slab(S["roof"] if isinstance(S["roof"], str) else "deepslate_tile") if k == 0 else m)
