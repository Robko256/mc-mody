"""Stavebná sada podnikov: zdieľané bloky modu (`biz_*`), z ktorých sa skladajú všetky stavby.

Kus nábytku alebo strechy sa vyrobí raz v základnom natočení (na juh), rozreže na bunky a uloží ako stav bloku `part`; otáča ho stav `facing`.
Strecha je hladká plocha z výškového poľa (OBJ model), nie schodíky z kvádrov: pár trojuholníkov na blok a hŕstka tvarov na celú strechu.
Počas návrhu sa tvary zbierajú do registra (`sada.json` pri snímkach) a modely idú do resource packu. Zápis do modu:
`python3 tools/art/podniky/sada.py <sada.json>` (`--vsetky` pridá aj zatiaľ nepoužité bloky, aby sa dali skúšať bez reštartu hry).
"""
import fcntl, json, math, shutil, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "cb"))
import kit

ROLES = {  # blok: (svetlo, zvuk, čo robí)
    "biz_lamp": (15, "metal", "decor"), "biz_glow": (12, "wood", "decor"), "biz_seat": (0, "wood", "seat"), "biz_table": (0, "wood", "decor"),
    "biz_shelf": (0, "wood", "decor"), "biz_teller": (0, "wood", "decor"), "biz_safe": (0, "metal", "decor"), "biz_decor": (0, "stone", "decor"), "biz_plant": (0, "grass", "decor"),
    "biz_window": (0, "glass", "decor"), "biz_door": (0, "wood", "decor"), "biz_trim": (0, "stone", "decor")}
ROOFS = {"slate": ((74, 80, 96), 9), "clay": ((172, 84, 54), 12), "copper": ((92, 162, 140), 9), "thatch": ((184, 152, 88), 14), "wood": ((112, 76, 46), 9), "lead": ((128, 134, 142), 7),
         "green": ((48, 104, 78), 9), "blue": ((58, 82, 132), 9), "plum": ((104, 58, 82), 8), "glass": None, "gold": ((214, 164, 62), 10)}
OWN = 512                            # jednorazové ozdoby: najviac toľko tvarov v jednom bloku `biz_own_N`
for _r in range(16): ROLES[f"biz_own_{_r}"] = (0, "stone", "decor")
for _r in ROOFS: ROLES["biz_roof_" + _r] = (0, "glass" if _r == "glass" else "stone", "roof")

items: dict[tuple, tuple] = {}      # bunka → (blok, kľúč tvaru, smer); kľúč = ("box", prvky) alebo ("mesh", plochy, textúry)
_depth = 0
_cache = {}
OPP = {"s": "n", "n": "s", "e": "w", "w": "e"}
FACE = {"s": "south", "n": "north", "e": "east", "w": "west"}


_put, _airs = kit.put, []


def _record(x, y, z, s):
    if _depth and s == kit.AIR: _airs.append((x, y, z))
    _put(x, y, z, s)


kit.put = _record                    # otvory v stene (okno, dvere) si kus pamätá spolu s tvarom


def _cut(bx):
    """Kvádre v pixeloch → bunka: prvky (rovnaký rez ako kit._cells, bez okolia)."""
    old = kit.boxes[:], kit.blocks.copy()
    kit.boxes[:] = bx
    kit.blocks.clear()
    cells, _, _ = kit._cells()
    kit.boxes[:] = old[0]
    kit.blocks.update(old[1])
    return {c: ("box", tuple(sorted(e, key=repr))) for c, e in cells.items()}


def piece(block):
    """Dekorátor: funkcia nábytku `fn(f, …)` položí bloky sady. Vnorené volania patria vonkajšiemu kusu; svietidlá ostávajú samostatné."""
    def deco(fn):
        def run(f, *a, **k):
            global _depth
            if _depth or not type(f) is kit.Frame: return fn(f, *a, **k)
            if any(isinstance(v, kit.Frame) for v in a): return fn(f, *a, **k)
            import lib
            key = (fn.__name__, repr(a), repr(sorted(k.items())), repr(sorted(lib.THEME.items())))
            if key not in _cache:
                n, m, lt, bl = len(kit.boxes), kit._mirror, dict(kit.lights), dict(kit.blocks)
                kit._mirror, _depth = False, 1
                kit.lights.clear()
                kit.blocks.clear()
                _airs.clear()
                try: fn(kit.Frame(0, 0, 0, "s"), *a, **k)
                finally: kit._mirror, _depth = m, 0
                got, gl, gb = kit.boxes[n:], dict(kit.lights), dict(kit.blocks)
                del kit.boxes[n:]
                kit.lights.clear(); kit.lights.update(lt)
                kit.blocks.clear(); kit.blocks.update(bl)
                parts = _cut(got)
                xs = [c[0] for c in parts] or [0]
                _cache[key] = (parts, min(xs) + max(xs), gl, gb, _airs[:], got)
            parts, sx, gl, gb, airs, got = _cache[key]
            flip = kit._mirror                               # zrkadlo: kus sa neotáča naopak, len sa posunie na druhý koniec
            mx = lambda x: sx - x if flip else x
            for c in airs: f.put(mx(c[0]), c[1], c[2], kit.AIR)
            for c, shape in parts.items(): _place(block, shape, f, c, sx, flip, got)
            if not ROLES[block][0]:
                for c, l in gl.items(): kit.light(*f.cell(mx(c[0]), *c[1:]), l)
            for c, s in gb.items(): f.put(mx(c[0]), c[1], c[2], s)
        run.__name__, run.raw = fn.__name__, fn
        return run
    return deco


_thin = {}


def thin(it):
    """Tenká lišta okna v bunke miestnosti (parapet, ostenie): nábytok ju smie nahradiť."""
    if it[0] != "biz_window": return False
    if it[1] not in _thin: _thin[it[1]] = grid(it[1]) == 0
    return _thin[it[1]]


def _place(block, shape, f, c, sx, flip, got):
    x, y, z = f.cell(sx - c[0] if flip else c[0], c[1], c[2])
    face = f.f
    if flip: x, face = -x, {"e": "w", "w": "e"}.get(face, face)
    if (x, y, z) not in items or (block != "biz_window" and thin(items[(x, y, z)])):
        items[(x, y, z)] = (block, shape, face)
        return
    # bunka je už obsadená iným kusom: zvyšok sa dokreslí ako jednorazová ozdoba pri susednej bunke
    lo = [v * 16 for v in c]
    for b in got:
        if b[8]:
            if [math.floor((b[i] + b[i + 3]) / 32) for i in range(3)] != list(c): continue
            p, q = b[:3], b[3:6]
        else:
            p, q = [max(b[i], lo[i]) for i in range(3)], [min(b[i + 3], lo[i] + 16) for i in range(3)]
            if any(q[i] - p[i] < .01 for i in range(3)): continue
        rot = b[8]
        if flip:
            W = (sx + 1) * 16
            p, q = [W - q[0], p[1], p[2]], [W - p[0], q[1], q[2]]
            if rot: rot = (rot[0], rot[1] if rot[0] == "x" else -rot[1], (W - rot[2][0], *rot[2][1:]))
        RAW(f, *p, *q, b[6], b[7], rot)


RAW = kit.Frame.box                  # pôvodný zápis kvádra bez farieb domu (lib ho neskôr obalí)


# ---------------------------------------------------------------- hladké strechy
def _clip(poly, axis, lim, keep_above):
    out = []
    for i, p in enumerate(poly):
        q = poly[(i + 1) % len(poly)]
        a, b = (p[axis] - lim, q[axis] - lim) if keep_above else (lim - p[axis], lim - q[axis])
        if a >= -1e-9: out.append(p)
        if (a > 1e-9 and b < -1e-9) or (a < -1e-9 and b > 1e-9):
            t = a / (a - b)
            out.append(tuple(p[j] + (q[j] - p[j]) * t for j in range(3)))
    clean = [p for i, p in enumerate(out) if max(abs(p[j] - out[i - 1][j]) for j in range(3)) > 1e-6]
    return clean if len(clean) >= 3 else []


def _norm(p):
    n = [0, 0, 0]
    for i, a in enumerate(p):
        b = p[(i + 1) % len(p)]
        n[0] += (a[1] - b[1]) * (a[2] + b[2]); n[1] += (a[2] - b[2]) * (a[0] + b[0]); n[2] += (a[0] - b[0]) * (a[1] + b[1])
    l = math.sqrt(sum(v * v for v in n)) or 1
    return tuple(v / l for v in n)


def _rot(p, k):
    """Otočenie polygónu bunky o k × 90° (juh → východ)."""
    for _ in range(k): p = [(q[2], q[1], 1 - q[0]) for q in p]
    return p


def _canon(polys):
    best = None
    for k in range(4):
        c = tuple(sorted((s, _start([tuple(round(v, 4) + 0.0 for v in q) for q in _rot(p, k)])) for s, p in polys))
        if best is None or repr(c) < repr(best[0]): best = (c, k)
    # tvar je otočený o k smerom juh→východ, vo svete ho treba vrátiť
    return best[0], "swne"[best[1]]


def _start(p):
    i = p.index(min(p))
    return tuple(p[i:] + p[:i])


tops = []                     # plochy striech (stĺpce, výška, základ, hrúbka) na orezanie vikierov
roofs = set()                 # všetky bunky hladkých striech, aby kontrola našla diery


def surface(region, h, y0, mat, t=.34, under=True, skirt=None):
    """Hladká strecha: region = množina stĺpcov (x, z), h(x, z) = výška v bodoch mriežky (bloky nad y0), t = hrúbka.

    Plochy sa rozrežú na bunky; susedné rovnaké bunky sú ten istý stav bloku. Bunky obsadené plným blokom (štít, komín) sa vynechajú."""
    H = {}

    def at(x, z):
        if (x, z) not in H: H[(x, z)] = h(x, z)
        return H[(x, z)]
    region = set(region)
    tops.append((region, at, y0, t))
    got = {}
    def quads(x, z, a, b, w, d):
        """Časť bunky (a, b, šírka, hĺbka) ako jedna rovina alebo dva trojuholníky; None = treba ju deliť."""
        P = [(a, at(x + a, z + b), b), (a, at(x + a, z + b + d), b + d), (a + w, at(x + a + w, z + b + d), b + d), (a + w, at(x + a + w, z + b), b)]      # proti smeru hodín zhora
        m = at(x + a + w / 2, z + b + d / 2)
        p, q = (P[0][1] + P[2][1]) / 2, (P[1][1] + P[3][1]) / 2
        mid = (at(x + a, z + b + d / 2), at(x + a + w / 2, z + b + d), at(x + a + w, z + b + d / 2), at(x + a + w / 2, z + b))
        if any(abs(e - (P[i][1] + P[(i + 1) % 4][1]) / 2) > .02 for i, e in enumerate(mid)): return None       # oblá hrana: inak škára k susedovi
        if abs(p - q) < 1e-6 and abs(p - m) < .02: return [P]
        if abs(p - m) < .02: return [[P[0], P[1], P[2]], [P[0], P[2], P[3]]]
        if abs(q - m) < .02: return [[P[0], P[1], P[3]], [P[1], P[2], P[3]]]
        return None

    for x, z in region:
        tris = None
        for cut in (((0, 0, 1, 1),), ((0, 0, .5, 1), (.5, 0, .5, 1)), ((0, 0, 1, .5), (0, .5, 1, .5)), ((0, 0, .5, .5), (.5, 0, .5, .5), (0, .5, .5, .5), (.5, .5, .5, .5))):
            got_ = [quads(x, z, *c) for c in cut]
            if all(got_): tris = [t_ for g in got_ for t_ in g]; break
        if tris is None:
            m, ring, c = at(x + .5, z + .5), [], [(0, 0), (0, 1), (1, 1), (1, 0)]              # vejár okolo stredu, hrany sedia so susedmi
            for i in range(4):
                (ax, az), (bx, bz) = c[i], c[(i + 1) % 4]
                p, q, e = at(x + ax, z + az), at(x + bx, z + bz), at(x + (ax + bx) / 2, z + (az + bz) / 2)
                ring.append((ax, p, az))
                if abs(e - (p + q) / 2) > .02: ring.append(((ax + bx) / 2, e, (az + bz) / 2))
            tris = [[ring[i], ring[(i + 1) % len(ring)], (.5, m, .5)] for i in range(len(ring))]
        polys = []
        for p in tris:
            polys.append(("t", p))
            if under: polys.append(("u", [(q[0], q[1] - t, q[2]) for q in reversed(p)]))
        C = [(0, 0), (0, 1), (1, 1), (1, 0)]
        for i, (dx, dz) in enumerate(((-1, 0), (0, 1), (1, 0), (0, -1))):                                  # bočné hrany na okraji
            if (x + dx, z + dz) in region: continue
            (ax, az), (bx, bz) = C[i], C[(i + 1) % 4]
            for u, v in ((0, .5), (.5, 1)) if abs(at(x + (ax + bx) / 2, z + (az + bz) / 2) - (at(x + ax, z + az) + at(x + bx, z + bz)) / 2) > .02 else ((0, 1),):
                p, q = ((ax + (bx - ax) * w, at(x + ax + (bx - ax) * w, z + az + (bz - az) * w), az + (bz - az) * w) for w in (u, v))
                polys.append(("e", [p, (p[0], p[1] - t, p[2]), (q[0], q[1] - t, q[2]), q]))
        for s, p in polys:
            lo, hi = min(q[1] for q in p), max(q[1] for q in p)
            for k in range(math.floor(lo + 1e-6), math.ceil(hi - 1e-6) if hi > lo + 1e-6 else math.floor(lo) + 1):
                c = _clip(_clip(p, 1, k, True), 1, k + 1, False) if hi > lo + 1e-6 else p
                if c: got.setdefault((x, y0 + k, z), []).append((s, [(q[0], q[1] - k, q[2]) for q in c]))
    for c, polys in got.items():
        if c in kit.blocks and kit._full(kit.blocks[c]): continue
        shape, face = _canon(polys)
        x, y, z = c
        if kit._mirror:                                       # zrkadlená strecha: prerátaj polygóny
            shape, face = _canon([(s, [(1 - q[0], q[1], q[2]) for q in reversed(p)]) for s, p in polys])
            x = -x
        items[(x, y, z)] = ("biz_roof_" + mat, ("mesh", shape), face)
        roofs.add((x, y, z))


def gable(f, L, h, y0, tex, k0=0, z=(0, 1), trim=None):
    """Štítová stena pod strechou: plné bunky sú blok `tex`, šikmé zvyšky hladký klin. h(x) = výška strechy nad y0 v blokoch, f = ľavý dolný blok."""
    name = tex if ":" in tex else "minecraft:" + tex
    for i in range(L):
        a, m, b = h(i), h(i + .5), h(i + 1)
        lo = min(a, b)
        for k in range(k0, math.ceil(max(a, b, m))):
            if lo >= k + 1 - 1e-6: f.put(i, k, 0, name.split(":")[1]); continue
            line = [(0, a - k), (.5, m - k), (1, b - k)] if abs((a + b) / 2 - m) > .02 else [(0, a - k), (1, b - k)]
            poly = [(0, -9, 0), (1, -9, 0)] + [(x, y, 0) for x, y in reversed(line)]
            poly = _clip(_clip(poly, 1, 0, True), 1, 1, False)
            if not poly: continue
            front = [(q[0], q[1], 1.0) for q in poly]
            back = [(q[0], q[1], 0.0) for q in reversed(poly)]
            x, y, zz = f.cell(i, k, 0)
            kit.blocks.pop((x, y, zz), None)
            if kit._mirror: raise ValueError("štít v zrkadle")
            if (x, y, zz) in items and items[(x, y, zz)][1][0] == "mesh":            # klin a strecha v jednej bunke
                rb, rs, rf = items[(x, y, zz)]
                world = [(s, _rot([tuple(q) for q in p], (4 - "swne".index(rf)) % 4)) for s, p in rs[1]] + [("w", _rot(p, (4 - "swne".index(f.f)) % 4)) for p in (front, back)]
                shape, rf = _canon(world)
                items[(x, y, zz)] = (rb, ("mesh", shape, GABLE.get(tex, f"minecraft:block/{tex}")), rf)
                continue
            shape = ("mesh", tuple(sorted((("w", _start([tuple(round(v, 4) + 0.0 for v in q) for q in p])) for p in (front, back)))), GABLE.get(tex, f"minecraft:block/{tex}"))
            items[(x, y, zz)] = ("biz_trim", shape, f.f)


GABLE = {"smooth_sandstone": "minecraft:block/sandstone_top", "smooth_quartz": "minecraft:block/quartz_block_bottom", "cut_sandstone": "minecraft:block/cut_sandstone", "quartz_bricks": "minecraft:block/quartz_bricks"}


def _uv(s, p, n):
    """Zvislo v textúre ide spád strechy; strmá plocha berie výšku, plytká vodorovnú vzdialenosť."""
    ax = 0 if abs(n[0]) >= abs(n[2]) else 2
    out = []
    for q in p:
        u = q[2 - ax] if (n[ax] > 0) == (ax == 2) else 1 - q[2 - ax]
        if abs(n[1]) > .72: v = q[ax] if n[ax] > 0 or abs(n[1]) > .999 else 1 - q[ax]
        else: v = 1 - q[1]
        out.append((min(1, max(0, u)), min(1, max(0, v))))
    return out


def obj(shape):
    v, vt, vn, body, last = [], [], [], [], None
    for s, p in shape[1]:
        if s != last: body.append(f"usemtl {s}"); last = s
        n = _norm(p)
        uv = _uv(s, p, n)
        vn.append(n)
        idx = []
        for q, w in zip(p, uv):
            v.append(q); vt.append(w); idx.append(f"{len(v)}/{len(vt)}/{len(vn)}")
        if len(idx) <= 4: body.append("f " + " ".join(idx))
        else:
            for i in range(1, len(idx) - 1, 2): body.append("f " + " ".join([idx[0]] + idx[i:i + 3]))
    r = lambda t: " ".join(f"{a:.4g}" for a in t)
    return "\n".join(["mtllib realms_economy:models/block/biz/roof.mtl"] + ["v " + r(q) for q in v] + ["vt " + r(q) for q in vt] + ["vn " + r(q) for q in vn] + body) + "\n"


MTL = "\n".join(f"newmtl {s}\nKa 0 0 0\nKd 1 1 1\nmap_Kd #{s}\n" for s in "tuew")


def grid(shape):
    """Kolízna mriežka 4 × 8 × 4 ako v kit._shape."""
    if shape[0] == "box": return kit._shape([(e[0], e[1], e[2], e[3], None if e[4] is None else e[4]) for e in shape[1]])
    bits = 0
    if len(shape) > 2 and all(s == "w" for s, _ in shape[1]):   # štítový klin: stĺpce pod šikmou hranou
        p = shape[1][0][1]
        for i in range(4):
            c = _clip(_clip([tuple(q) for q in p], 0, i / 4, True), 0, (i + 1) / 4, False)
            top = max((q[1] for q in c), default=0)
            for q in range(8):
                if (q + .5) / 8 < top: bits |= sum(1 << (q * 16 + j * 4 + i) for j in range(4))
        return bits
    for s, p in shape[1]:
        if s != "t": continue
        n = _norm(p)
        if abs(n[1]) < .02: continue
        for i in range(4):
            for j in range(4):
                x, z = (i + .5) / 4, (j + .5) / 4
                if not all((b[0] - a[0]) * (z - a[2]) - (b[2] - a[2]) * (x - a[0]) <= 1e-6 for a, b in zip(p, p[1:] + p[:1])): continue
                y = p[0][1] - (n[0] * (x - p[0][0]) + n[2] * (z - p[0][2])) / n[1]
                for q in range(8):
                    if y - .36 <= (q + .5) / 8 <= y + .02: bits |= 1 << (q * 16 + j * 4 + i)
    return bits


# ---------------------------------------------------------------- textúry striech
def textures(d: Path):
    from PIL import Image
    import random
    for n, c in ROOFS.items():
        im = Image.new("RGBA", (16, 16))
        r = random.Random(n)
        if n == "glass":
            for y in range(16):
                for x in range(16):
                    fr = x in (0, 15) or y in (0, 15)
                    im.putpixel((x, y), (66, 70, 80, 255) if fr else (188, 216, 230, 78 if (x + y) % 9 else 130))
        else:
            (R, G, B), var = c
            for y in range(16):
                row = y // 4
                for x in range(16):
                    if n == "thatch": s, k = r.randint(-var, var) + (-26 if y % 8 == 7 else 0), 0
                    elif n in ("copper", "lead", "gold"): s = r.randint(-var // 2, var // 2) + (22 if x % 8 == 0 else -20 if x % 8 == 1 else 0) + (-12 if y == 15 else 0)
                    elif n == "clay": q = (x + row * 0) % 4; s = (14, 6, -4, -26)[q] + (-22 if y % 4 == 3 else 0) + random.Random(row * 31 + x // 4).randint(-var, var)
                    else:
                        o = (x + (2 if row % 2 else 0)) % 16
                        s = random.Random(row * 57 + o // 4).randint(-var, var) + (-20 if o % 4 == 3 else 0) + (-24 if y % 4 == 3 else 6 if y % 4 == 0 else 0)
                    im.putpixel((x, y), tuple(max(0, min(255, v + s)) for v in (R, G, B)) + (255,))
        im.save(d / f"roof_{n}.png")


# ---------------------------------------------------------------- register tvarov
class Registry:
    def __init__(self, path: Path): self.path = path

    def __enter__(self):
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self.lock = open(self.path.with_suffix(".lock"), "w")
        fcntl.flock(self.lock, fcntl.LOCK_EX)
        self.data = json.loads(self.path.read_text()) if self.path.exists() else {}
        self.idx = {b: {k: i for i, k in enumerate(v)} for b, v in self.data.items()}
        return self

    def id(self, block, shape):
        k = json.dumps(shape, separators=(",", ":"))
        l, ix = self.data.setdefault(block, []), self.idx.setdefault(block, {})
        if k not in ix:
            ix[k] = len(l)
            l.append(k)
        return ix[k]

    def __exit__(self, *a):
        self.path.write_text(json.dumps(self.data))
        self.lock.close()


def write_models(reg: dict, assets: Path, dump):
    """Modely a stavy blokov sady do priečinka assets/realms_economy."""
    md, bd = assets / "models/block/biz", assets / "blockstates"
    md.mkdir(parents=True, exist_ok=True)
    bd.mkdir(parents=True, exist_ok=True)
    (md / "roof.mtl").write_text(MTL)
    objs = {}
    for b, shapes in reg.items():
        var = {}
        for i, k in enumerate(shapes):
            s = json.loads(k)
            name = f"{b[4:]}_{i}"
            if s[0] == "mesh":
                mat = b[len("biz_roof_"):]
                if len(s) > 2 and not b.startswith("biz_roof"):
                    n = k.rsplit(",", 1)[0]
                    if n not in objs:
                        objs[n] = f"wedge_{len(objs)}.obj"
                        (md / objs[n]).write_text(obj(s))
                    dump(md / f"{name}.json", {"loader": "neoforge:obj", "model": f"realms_economy:models/block/biz/{objs[n]}", "emissive_ambient": False, "textures": {"w": s[2], "particle": s[2]}})
                    for f, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
                        var[f"facing={f},part={i}"] = {"model": f"realms_economy:block/biz/{name}"} | ({"y": y} if y else {})
                    continue
                if k not in objs:
                    objs[k] = f"roof_{len(objs)}.obj"
                    (md / objs[k]).write_text(obj(s))
                tx = lambda t: f"realms_economy:block/biz/{t}"
                edge = {"glass": "iron_dark", "thatch": "thatch", "clay": "clay_roof2", "copper": "cop_roof2", "gold": "gold_dark", "wood": "wood"}.get(mat, "slate_roof2")
                dump(md / f"{name}.json", {"loader": "neoforge:obj", "model": f"realms_economy:models/block/biz/{objs[k]}", "flip_v": False, "emissive_ambient": False,
                                           "textures": {"t": tx("roof_" + mat), "u": tx("roof_glass" if mat == "glass" else "wood"), "e": tx(edge), "particle": tx("roof_" + mat)} | ({"w": s[2]} if len(s) > 2 else {})})
            else:
                m = kit._model([(e[0], e[1], e[2], e[3], e[4]) for e in s[1]])
                m["textures"] = {a: t.replace("block/cb/", "block/biz/") for a, t in m["textures"].items()}
                dump(md / f"{name}.json", m)
            for f, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270)):
                var[f"facing={f},part={i}"] = {"model": f"realms_economy:block/biz/{name}"} | ({"y": y} if y else {})
        if len(shapes) == 1:
            for f in FACE.values(): var[f"facing={f},part=1"] = var[f"facing={f},part=0"]
        dump(bd / f"{b}.json", {"variants": var})


def export(reg_path: Path, res: Path, spare=False, clean=True):
    """Zapíše sadu do zdrojov modu: modely, textúry, stavy blokov a tvary (`podniky/sada.txt`). clean=False: poradie tvarov je dané a plány stavieb ostanú."""
    reg = json.loads(reg_path.read_text())
    a, d = res / "assets/realms_economy", res / "data/realms_economy/podniky"
    for p in (a / "models/block/biz", a / "textures/block/biz", d):
        if p.exists() and (clean or p != d): shutil.rmtree(p)
        p.mkdir(parents=True, exist_ok=True)
    for f in (a / "blockstates").glob("biz_*.json"): f.unlink()
    reg = {b: sorted(reg.get(b, [])) if clean else reg[b] for b in ROLES if b in reg or spare}      # poradie nezávisí od toho, ktorá stavba sa vygenerovala prvá
    write_models(reg, a, lambda p, o: p.write_text(json.dumps(o, separators=(",", ":"))))
    used = {t.split("/")[-1] for f in (a / "models/block/biz").glob("*.json") for t in json.loads(f.read_text())["textures"].values() if "block/biz/" in t}
    td = a / "textures/block/biz"
    kit.make_textures(td)
    textures(td)
    missing = {t for t in used if not (td / f"{t}.png").exists()}
    if missing: raise SystemExit(f"chýbajú textúry: {sorted(missing)}")
    for f in td.glob("*.png"):
        if f.stem not in used: f.unlink()
    lines = []
    for b, shapes in reg.items():
        l, snd, role = ROLES[b]
        lines.append(f"N {b} {len(shapes)} {l} {snd} {role}")
        lines += [f"{b} {i} {grid(json.loads(k)):x}" for i, k in enumerate(shapes)]
    (d / "sada.txt").write_text("\n".join(lines) + "\n")
    return {b: len(v) for b, v in reg.items()}


# ---------------------------------------------------------------- jednorazové ozdoby
def _quarter(el):
    """Prvok otočený o štvrť kruhu juh → západ (ako `y: 90` v stave bloku)."""
    a, b, fs, em, rot = el
    na, nb = (16 - b[2], a[1], a[0]), (16 - a[2], b[1], b[0])
    turn = {"south": "west", "west": "north", "north": "east", "east": "south"}
    if rot:
        ax, ang, o = rot
        rot = ({"x": "z", "z": "x", "y": "y"}[ax], -ang if ax == "z" else ang, (16 - o[2], o[1], o[0]))
    return na, nb, tuple(sorted((turn.get(f, f), t) for f, t in fs)), em, rot


def canon(els):
    """Tvar bunky bez ohľadu na natočenie: (kľúč ako v registri, smer), aby súmerné časti budovy zdieľali jeden stav."""
    cur = [(a, b, tuple(sorted((f, t) for f, (_, t) in json.loads(fs).items())), em, rot) for a, b, fs, em, rot in els]
    best = None
    for k in range(4):
        # cur = pôvodný tvar otočený k-krát; základ otočený o (4 - k) je pôvodný tvar
        key = sorted(cur, key=repr)
        r = repr(key)
        if best is None or r < best[0]: best = (r, key, ("s", "w", "n", "e")[(4 - k) % 4])
        cur = [_quarter(e) for e in cur]
    out = []
    for a, b, fs, em, rot in best[1]:
        o = [16 * math.floor((a[i] + b[i]) / 32) for i in range(3)]
        faces = {f: (kit._uv(f, [a[i] - o[i] for i in range(3)], [b[i] - o[i] for i in range(3)]), t) for f, t in fs}
        out.append(([round(v, 3) for v in a], [round(v, 3) for v in b], json.dumps(faces, sort_keys=True), em, None if not rot else (rot[0], rot[1], [round(v, 3) for v in rot[2]])))
    return ("box", out), best[2]


if __name__ == "__main__":
    import lib                                           # farby podnikov dopĺňa lib do kit.TEX
    print(lib.sada.export(Path(sys.argv[1]), Path(__file__).resolve().parents[3] / "economy/src/main/resources", "--vsetky" in sys.argv))
