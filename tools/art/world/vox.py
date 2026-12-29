"""Stavebnica modu World: tvary sa maľujú v polovičných blokoch a na konci sa preložia na celé bloky, schody a polbloky.

V(ox) má mriežku 2 × na blok. Maľuje sa výrazom nad súradnicami v blokoch (stredy polovičných buniek), takže oblúky, kupoly
a sochy sú hladké, ale v hre ostávajú len celé tvary hry – nič menšie než schod.
"""
import gzip, math, struct
import numpy as np
NS = "realms_world:"


class V:
    def __init__(s, n, w, h, d, y0=0):
        """n = národ, w × h × d v blokoch; y0 = výška podlahy (0 v príkazoch), stred je v x = z = 0."""
        s.n, s.w, s.h, s.d, s.y0 = n, w, h, d, y0
        s.g = np.zeros((2 * w, 2 * h, 2 * d), np.int16); s.names = [None]; s.ids = {}; s.over = {}; s.ents = []; s.keep = np.zeros((w, h, d), bool)
        s.X = (np.arange(2 * w) / 2 + .25 - w / 2)[:, None, None]; s.Y = (np.arange(2 * h) / 2 + .25 - y0)[None, :, None]; s.Z = (np.arange(2 * d) / 2 + .25 - d / 2)[None, None, :]

    def m(s, name):
        if name is None: return 0
        if name not in s.ids: s.ids[name] = len(s.names); s.names.append(name)
        return s.ids[name]

    def win(s, x0, y0, z0, x1, y1, z1):
        """Výrez mriežky, aby sa nepočítal celý svet."""
        f = lambda v, o, n: max(0, min(n, int(math.floor((v + o) * 2))))
        g = lambda v, o, n: max(0, min(n, int(math.ceil((v + o) * 2))))
        return (slice(f(x0, s.w / 2, 2 * s.w), g(x1, s.w / 2, 2 * s.w)), slice(f(y0, s.y0, 2 * s.h), g(y1, s.y0, 2 * s.h)), slice(f(z0, s.d / 2, 2 * s.d), g(z1, s.d / 2, 2 * s.d)))

    def put(s, box, fn, mat, only=None):
        """box = hranice, fn(x, y, z) → maska, mat = meno, None (vyrezať) alebo funkcia (x, y, z) → pole čísel."""
        w = s.win(*box); x, y, z = s.X[w[0]], s.Y[:, w[1]], s.Z[:, :, w[2]]
        sub = s.g[w]
        if sub.size == 0: return s
        k = np.broadcast_to(fn(x, y, z), sub.shape)
        if only == "air": k = k & (sub == 0)
        elif only == "solid": k = k & (sub != 0)
        elif only: k = k & np.isin(sub, [s.m(o) for o in ([only] if isinstance(only, str) else only)])
        if callable(mat): sub[k] = np.broadcast_to(mat(x, y, z), sub.shape)[k]
        else: sub[k] = s.m(mat)
        return s

    # -------- základné telesá
    def box(s, x0, y0, z0, x1, y1, z1, mat, only=None): return s.put((x0, y0, z0, x1, y1, z1), lambda x, y, z: (x > x0) & (x < x1) & (y > y0) & (y < y1) & (z > z0) & (z < z1), mat, only)

    def rot(s, cx, cz, y0, y1, r, mat, sides=0, turn=0, only=None, ex=1, ez=1):
        """Rotačné teleso: r = číslo alebo funkcia výšky t (0 dole, 1 hore) → polomer; sides = mnohouholník."""
        R = r if callable(r) else (lambda t: r + 0 * t)
        top = float(np.max(R(np.linspace(0, 1, 64)))) * (1.0 if not sides else 1 / math.cos(math.pi / sides)) + 1
        def fn(x, y, z):
            t = (y - y0) / max(.01, y1 - y0); dx, dz = (x - cx) / ex, (z - cz) / ez
            if sides:
                a = np.arctan2(dz, dx) + turn; k = 2 * math.pi / sides; a = (a + k / 2) % k - k / 2; q = np.hypot(dx, dz) * np.cos(a)
            else: q = np.hypot(dx, dz)
            return (y > y0) & (y < y1) & (q < R(np.clip(t, 0, 1)))
        return s.put((cx - top * ex, y0, cz - top * ez, cx + top * ex, y1, cz + top * ez), fn, mat, only)

    def ell(s, cx, cy, cz, rx, ry, rz, mat, only=None, cut=None):
        return s.put((cx - rx, cy - ry, cz - rz, cx + rx, cy + ry, cz + rz), lambda x, y, z: (((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 + ((z - cz) / rz) ** 2 < 1) & (True if cut is None else cut(x, y, z)), mat, only)

    def tube(s, pts, r, mat, only=None, flat=None):
        """Hadica cez body (x, y, z[, polomer]); vetvy, korene, rebrá, chvosty."""
        P = [tuple(p) + ((r,) if len(p) == 3 else ()) for p in pts]
        for a, b in zip(P, P[1:]):
            q = max(a[3], b[3]) + .6; lo = [min(a[i], b[i]) - q for i in range(3)]; hi = [max(a[i], b[i]) + q for i in range(3)]
            v = np.array(b[:3]) - np.array(a[:3]); L = float(v @ v) or 1e-6
            def fn(x, y, z):
                t = np.clip(((x - a[0]) * v[0] + (y - a[1]) * v[1] + (z - a[2]) * v[2]) / L, 0, 1); R = a[3] + (b[3] - a[3]) * t
                return (x - a[0] - v[0] * t) ** 2 + ((y - a[1] - v[1] * t) * (flat or 1)) ** 2 + (z - a[2] - v[2] * t) ** 2 < R * R
            s.put((*lo, *hi), fn, mat, only)
        return s

    def curve(s, pts, r, mat, n=14, **k):
        """Hladká krivka (Catmull–Rom) cez body."""
        P = np.array([tuple(p) + ((r,) if len(p) == 3 else ()) for p in pts], float); P = np.vstack([2 * P[0] - P[1], P, 2 * P[-1] - P[-2]]); out = []
        for i in range(1, len(P) - 2):
            for t in np.linspace(0, 1, n, endpoint=False):
                out.append(.5 * ((2 * P[i]) + (-P[i - 1] + P[i + 1]) * t + (2 * P[i - 1] - 5 * P[i] + 4 * P[i + 1] - P[i + 2]) * t * t + (-P[i - 1] + 3 * P[i] - 3 * P[i + 1] + P[i + 2]) * t ** 3))
        return s.tube([*map(tuple, out), tuple(P[-2])], r, mat, **k)

    def poly(s, pts, y0, y1, mat, only=None):
        """Hranol nad ľubovoľným pôdorysom."""
        xs, zs = [p[0] for p in pts], [p[1] for p in pts]
        def fn(x, y, z):
            ins = np.zeros(np.broadcast(x, z).shape, bool)
            for (ax, az), (bx, bz) in zip(pts, pts[1:] + pts[:1]):
                if az != bz: ins ^= ((az > z) != (bz > z)) & (x < (bx - ax) * (z - az) / (bz - az) + ax)
            return ins & (y > y0) & (y < y1)
        return s.put((min(xs), y0, min(zs), max(xs), y1, max(zs)), fn, mat, only)

    def plate(s, pts, axis, c0, c1, mat, only=None):
        """Hranol z obrysu v zvislej rovine: axis 'z' = obrys (x, y) hrubý v z, axis 'x' = obrys (z, y) hrubý v x."""
        us, vs = [p[0] for p in pts], [p[1] for p in pts]
        def fn(x, y, z):
            u, c = (x, z) if axis == "z" else (z, x); ins = np.zeros(np.broadcast(u, y).shape, bool)
            for (au, av), (bu, bv) in zip(pts, pts[1:] + pts[:1]):
                if av != bv: ins ^= ((av > y) != (bv > y)) & (u < (bu - au) * (y - av) / (bv - av) + au)
            return ins & (c > c0) & (c < c1)
        b = (min(us), min(vs), c0, max(us), max(vs), c1) if axis == "z" else (c0, min(vs), min(us), c1, max(vs), max(us))
        return s.put(b, fn, mat, only)

    def arch(s, x, y, z, w, h, depth, mat=None, axis="z", point=1.0, only=None):
        """Oblúkový otvor: šírka w, výška h, do hĺbky depth na obe strany; point > 1 = lomený."""
        r = w / 2; hh = h - r * point
        def fn(X, Y, Z):
            u, c = (X - x, Z - z) if axis == "z" else (Z - z, X - x)
            top = np.abs(u) < r * np.sqrt(np.clip(1 - ((Y - y - hh) / (r * point)) ** 2, 0, 1)) if point <= 1 else (np.hypot(np.abs(u) + r * (point - 1), (Y - y - hh)) < r * point)
            return (np.abs(c) < depth) & (Y > y) & np.where(Y < y + hh, np.abs(u) < r, top)
        q = (x - r, y, z - depth, x + r, y + h + r, z + depth) if axis == "z" else (x - depth, y, z - r, x + depth, y + h + r, z + r)
        return s.put(q, fn, mat, only)

    def terrain(s, height, r, mats=("turf", "soil", "rock"), bottom=None, soil=2, cliff=1.6):
        """Zem podľa výškovej funkcie height(x, z); strmé miesta sú skala. bottom(x, z) = spodok (ostrovy)."""
        x, y, z = s.X, s.Y, s.Z; H = np.broadcast_to(height(x[:, 0, :], z[0, :, :].reshape(1, -1)), (2 * s.w, 2 * s.d))[:, None, :]
        gx = np.abs(np.gradient(H[:, 0, :], .5, axis=0)); gz = np.abs(np.gradient(H[:, 0, :], .5, axis=1)); st = (np.hypot(gx, gz) > cliff)[:, None, :]
        B = -1e9 if bottom is None else np.broadcast_to(bottom(x[:, 0, :], z[0, :, :].reshape(1, -1)), (2 * s.w, 2 * s.d))[:, None, :]
        In = (r(x, z) if callable(r) else (np.hypot(x, z) < r)) & (y < H) & (y > B)
        T, S, R = (s.m(k) for k in mats); g = np.where(y < H - 1 - soil, R, np.where(y < H - 1, S, T)); g = np.where(st, R, g); s.g[np.broadcast_to(In, s.g.shape)] = np.broadcast_to(g, s.g.shape)[np.broadcast_to(In, s.g.shape)]
        return s

    # -------- celé bloky (lampy, znaky, okná, rastliny)
    def idx(s, x, y, z): return int(math.floor(x + s.w / 2)), int(math.floor(y + s.y0)), int(math.floor(z + s.d / 2))

    def b(s, x, y, z, state):
        i = s.idx(x, y, z)
        if 0 <= i[0] < s.w and 0 <= i[1] < s.h and 0 <= i[2] < s.d: s.over[i] = state
        return s

    def ent(s, x, y, z, kind, yaw=0): s.ents.append((x + s.w / 2, y + s.y0, z + s.d / 2, kind, yaw)); return s

    def crest(s, x, y, z, face):
        """Znak 3 × 3 na stene; x, y, z = stred, face = svetová strana, z ktorej sa naň pozerá."""
        r = {"south": (1, 0), "north": (-1, 0), "east": (0, -1), "west": (0, 1)}[face]
        for i in range(9): s.b(x + (i % 3 - 1) * r[0], y + 1 - i // 3, z + (i % 3 - 1) * r[1], f"crest_{i}")
        return s

    def surface(s):
        """Najvyšší plný blok v stĺpci (−1 = nič)."""
        f = (s.g[::2, ::2, ::2] > 0) | (s.g[1::2, 1::2, 1::2] > 0); return np.where(f.any(1), s.h - 1 - np.argmax(f[:, ::-1, :], 1), -1)

    # -------- preklad na bloky hry
    def solve(s):
        """Osem osmín bloku → plný blok, polblok alebo schody (rovné, vnútorné, vonkajšie)."""
        w, h, d = s.w, s.h, s.d; O = np.stack([s.g[a::2, b::2, c::2] for a in (0, 1) for b in (0, 1) for c in (0, 1)], -1)     # poradie: x, y, z
        fill = O > 0; bits = (fill * (1 << np.arange(8))).sum(-1); out = {}
        LUT = lut(); srt = np.sort(O, -1); best = srt[..., -1].copy(); cnt = np.zeros(best.shape, int)
        for q in range(8): k = O[..., q:q + 1]; c = (O == k).sum(-1) * (O[..., q] > 0); up = c > cnt; best = np.where(up, O[..., q], best); cnt = np.where(up, c, cnt)
        for i, j, k in np.argwhere(bits > 0):
            name = s.names[best[i, j, k]]; sh = LUT[bits[i, j, k]] if name in SHAPED else ("full" if bin(bits[i, j, k]).count("1") >= 4 else None)
            if sh is None: continue
            if sh == "full": out[i, j, k] = name
            elif sh in ("bottom", "top"): out[i, j, k] = f"{name}_slab[type={sh}]"
            else: out[i, j, k] = f"{name}_stairs[facing={sh[0]},half={sh[1]},shape={sh[2]}]"
        for p, st in s.over.items():
            if st is None: out.pop(p, None)
            else: out[p] = st
        return out

    def save(s, path, air=None, be=None, tags=(), tile=0):
        """Zapíše štruktúru hry (.nbt). air = maska/True: kde sa má vyrezať vzduch (miestnosti v zemi)."""
        B = s.solve(); pal, order, rows = {}, [], []
        full = lambda t: t if ":" in t.split("[")[0] else NS + s.n + "_" + t
        for p, st in sorted(B.items(), key=lambda q: (q[0][1], q[0][0], q[0][2])):
            st = full(st)
            if st not in pal: pal[st] = len(order); order.append(st)
            rows.append((p, pal[st]))
        if air is not None:
            pal["minecraft:air"] = len(order); order.append("minecraft:air")
            for p in np.argwhere(air): 
                p = tuple(int(v) for v in p)
                if p not in B: rows.append((p, pal["minecraft:air"]))
        ents = [{"pos": [float(x), float(y), float(z)], "blockPos": [int(x), int(y), int(z)], "nbt": {"id": NS + k, "Rotation": F([yaw, 0.0]), **({"Tags": list(tags)} if tags else {})}} for x, y, z, k, yaw in s.ents]
        path.parent.mkdir(parents=True, exist_ok=True); be = be or {}
        def write(to, size, rows, ents):
            use = sorted({i for _, i, _ in rows}); idx = {o: k for k, o in enumerate(use)}
            root = {"DataVersion": 4786, "size": size, "palette": [state(order[o]) for o in use], "blocks": [{"pos": list(p), "state": idx[i], **({"nbt": q} if q else {})} for p, i, q in rows], "entities": ents}
            with open(to, "wb") as f: f.write(gzip.compress(b"\x0a\x00\x00" + nbt(root), 6, mtime=0))
        rows = [(p, i, be.get(p)) for p, i in rows]
        if not tile: write(path, [s.w, s.h, s.d], [((p), i, None if q is None else q) for p, i, q in rows], ents); return B
        # dlaždice pre gen/Tiles.java
        T, E = {}, {}
        for p, i, q in rows: T.setdefault((p[0] // tile, p[2] // tile), []).append(((p[0] % tile, p[1], p[2] % tile), i, q))
        for e in ents: x, y, z = e["blockPos"]; k = (x // tile, z // tile); E.setdefault(k, []).append({**e, "pos": [e["pos"][0] - k[0] * tile, e["pos"][1], e["pos"][2] - k[1] * tile], "blockPos": [x % tile, y, z % tile]})
        for old in path.parent.glob(f"{path.stem}*.nbt"): old.unlink()
        for k, r in T.items(): write(path.with_name(f"{path.stem}_{k[0]}_{k[1]}.nbt"), [min(tile, s.w - k[0] * tile), s.h, min(tile, s.d - k[1] * tile)], r, E.get(k, []))
        return B


class F(list): pass


SHAPED = {"wall", "dark", "floor", "metal", "roof", "rock", "planks"}
_L = None


def lut():
    """Pre každú z 256 kombinácií osmín najbližší tvar hry."""
    global _L
    if _L: return _L
    q = lambda x, y, z: 1 << (x * 4 + y * 2 + z); S = {"full": 255, "bottom": sum(q(x, 0, z) for x in (0, 1) for z in (0, 1)), "top": sum(q(x, 1, z) for x in (0, 1) for z in (0, 1))}
    side = {"east": lambda x, z: x, "west": lambda x, z: 1 - x, "south": lambda x, z: z, "north": lambda x, z: 1 - z}; ccw = {"north": "west", "west": "south", "south": "east", "east": "north"}; cw = {v: k for k, v in ccw.items()}
    for half, base, y in (("bottom", "bottom", 1), ("top", "top", 0)):
        for f in side:
            for sh in ("straight", "outer_left", "outer_right", "inner_left", "inner_right"):
                o = ccw[f] if sh.endswith("left") else cw[f]; v = S[base]
                for x in (0, 1):
                    for z in (0, 1):
                        a, b = side[f](x, z), side[o](x, z)
                        if (a if sh == "straight" else a and b if "outer" in sh else a or b): v |= q(x, y, z)
                S[(f, half, sh)] = v
    _L = [None] * 256
    for m in range(1, 256):
        n = bin(m).count("1"); c = min(S.items(), key=lambda e: (bin(e[1] ^ m).count("1"), abs(bin(e[1]).count("1") - n))); _L[m] = c[0] if bin(c[1] ^ m).count("1") < n and n >= 2 else None
    return _L


def state(t):
    n, _, p = t.partition("["); o = {"Name": n}
    if p: o["Properties"] = {k: v for k, v in (q.split("=") for q in p.rstrip("]").split(","))}
    return o


def nbt(o):
    """Malý zapisovač NBT: slovníky, zoznamy, celé čísla, texty a desatinné čísla."""
    def tag(v): return 10 if isinstance(v, dict) else 9 if isinstance(v, (list, tuple)) else 8 if isinstance(v, str) else 6 if isinstance(v, float) else 3
    def st(v): b = v.encode(); return struct.pack(">H", len(b)) + b
    def body(v):
        t = tag(v)
        if t == 10: return b"".join(bytes([tag(w)]) + st(k) + body(w) for k, w in v.items()) + b"\0"
        if isinstance(v, F): return b"\x05" + struct.pack(">i", len(v)) + b"".join(struct.pack(">f", w) for w in v)
        if t == 9: return bytes([tag(v[0]) if v else 0]) + struct.pack(">i", len(v)) + b"".join(body(w) for w in v)
        return st(v) if t == 8 else struct.pack(">d", v) if t == 6 else struct.pack(">i", v)
    return body(o)


# ---------------------------------------------------------------- hodnotový šum
def noise(seed, scale):
    r = np.random.RandomState(seed); G = r.rand(256, 256)
    def f(x, z):
        x, z = np.broadcast_arrays(np.asarray(x, float) / scale + 97, np.asarray(z, float) / scale + 53); i, j = np.floor(x).astype(int), np.floor(z).astype(int); u, v = x - i, z - j; u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v); i, j = i % 255, j % 255
        return (G[i, j] * (1 - u) + G[i + 1, j] * u) * (1 - v) + (G[i, j + 1] * (1 - u) + G[i + 1, j + 1] * u) * v
    return f


def fbm(seed, scale, o=3):
    N = [noise(seed + k, scale / 2 ** k) for k in range(o)]; return lambda x, z: sum(n(x, z) / 2 ** k for k, n in enumerate(N)) / sum(1 / 2 ** k for k in range(o))


# ---------------------------------------------------------------- rýchly náhľad bez hry
def preview(v, B, path, view=(1, 1), scale=5):
    """Axonometria zo skutočných textúr blokov (priemerná farba): hore, vľavo, vpravo; view = z ktorého rohu."""
    from PIL import Image
    from pathlib import Path
    tex = Path(__file__).resolve().parents[3] / "world/src/main/resources/assets/realms_world/textures/block"; col = {}
    def c(name):
        n = name.split("[")[0]; n = n.split(":")[-1] if ":" in n else v.n + "_" + n
        for s in ("_stairs", "_slab"): n = n.removesuffix(s)
        if n.endswith("_wall_wall"): n = n[:-5]
        if n.endswith("_wall") and not (tex / (n + ".png")).exists(): n = n[:-5]
        if n not in col:
            if name.startswith("minecraft:"): col[n] = {"water": (60, 120, 220), "lava": (255, 120, 20)}.get(n, (150, 150, 150))
            else: im = Image.open(tex / (n + ".png")).convert("RGBA"); px = [p for p in im.getdata() if p[3] > 60]; col[n] = tuple(sum(p[i] for p in px) // max(1, len(px)) for i in range(3))
        return col[n]
    w, h, d = v.w, v.h, v.d; W, H = (w + d) * scale + 4, int((w + d) * scale / 2 + h * scale * 1.15) + 8; img = np.zeros((H, W, 3), np.uint8); img[:] = (150, 185, 225)
    fx, fz = view; P = sorted(B.items(), key=lambda q: (q[0][0] * fx + q[0][2] * fz + q[0][1]))
    s2 = scale
    for (x, y, z), st in P:
        if st.startswith("minecraft:air"): continue
        a = x if fx > 0 else w - 1 - x; b = z if fz > 0 else d - 1 - z; lo = .5 if "type=bottom" in st else 0
        if any(k in st for k in ("sprout", "bloom")): lo = .5
        if (x + fx, y, z) in B and (x, y, z + fz) in B and (x, y + 1, z) in B: continue
        sx = int((a - b + d) * s2); sy = int((a + b) * s2 / 2 + (h - y) * s2 * 1.15); r, g, bl = c(st); hh = int(s2 * 1.15 * (1 - lo)) + 1; k = 1.6 if "lamp" in st else 1
        q = lambda f: [min(255, int(t * f * k)) for t in (r, g, bl)]
        top = sy - hh + 1
        for i in range(-s2, s2 + 1):
            e = int(abs(i) / 2); X = sx + i
            if 0 <= X < W:
                img[max(0, top + e - s2 // 2 - 0):max(0, top + s2 - e - s2 // 2 + 1), X] = q(1.08)
                y0 = top + s2 - e - s2 // 2; img[max(0, y0):max(0, y0 + hh), X] = q(.62 if i < 0 else .82)
    Image.fromarray(img).save(path)
