"""Stavebnica budovy CB: vanilla bloky + „sochárske“ prvky z kvádrov na pixel presne.

Sochársky kváder sa zadá v pixeloch (1/16 bloku) vo vlastnom rámci (Frame). Export ho rozreže na bunky sveta, z rovnakých
buniek urobí jeden model a zapíše ich ako stavy blokov modu (cb_*). Rola (`with role("box")`) určí, ktorý blok bunka dostane,
a tým aj jej funkciu v hre. Výstup: modely, textúry, stavy blokov, `building.txt` (stavba) a `parts.txt` (tvary a kotvy).
"""
import collections, functools, hashlib, json, math, random, shutil
from pathlib import Path
from PIL import Image

blocks: dict[tuple, str] = {}
lights: dict[tuple, int] = {}
boxes: list[tuple] = []      # (x0,y0,z0,x1,y1,z1,tex,emission,rot)
entities: list[str] = []
dug: set[tuple] = set()       # vyhĺbené bunky pod terénom
views: list[str] = []
_mirror = False
AIR = "air"

# rola → blok modu; bunky bez roly sú ozdoba (cb_part_*)
ROLES = {"buyback": "cb_teller_buyback", "exchange": "cb_teller_exchange", "register": "cb_teller_register", "city": "cb_teller_city",
         "desk": "cb_governor_desk", "writing": "cb_writing_desk", "shelf": "cb_ledger_shelf", "seat": "cb_bench", "box": "cb_deposit_boxes",
         "gold": "cb_treasure", "rate": "cb_rate_board", "clock": "cb_clock", "vault": "cb_vault_frame", "door": "cb_vault_door"}
PARTS = 1024                  # najviac tvarov na jeden ozdobný blok
_role = None
anchors: dict[tuple, tuple] = {}   # bunka → (rola, smer, posun x y z v pixeloch, šírka, výška) pre živé prvky
ghosts: dict[tuple, str] = {}      # bunky bez modelu, ktoré majú funkciu (otvor trezora)
loose_models: dict[str, tuple] = {}


class role:
    def __init__(self, name): self.name = name

    def __enter__(self):
        global _role
        self.old, _role = _role, self.name

    def __exit__(self, *a):
        global _role
        _role = self.old


kinds: list[tuple] = []            # (od, do, druh): kvádre jedného predmetu; hra ho obkreslí ako jeden celok
_kind = None


def thing(name):
    """Prvok je pre hráča jeden predmet (lev, stĺp, prepážka), aj keď zaberá viac buniek. Vnorený prvok patrí vonkajšiemu."""
    def deco(fn):
        @functools.wraps(fn)
        def run(*a, **k):
            global _kind
            if _kind: return fn(*a, **k)
            _kind, n = name, len(boxes)
            try: return fn(*a, **k)
            finally:
                _kind = None
                kinds.append((n, len(boxes), name))
        return run
    return deco


class loose:
    """Voľný model pre pohyblivý prvok (kotúč trezora, ručičky): kvádre v pixeloch okolo bodu (8, 8, 8), mierka px na jednotku."""

    def __init__(self, name, scale): self.name, self.scale = name, scale

    def __enter__(self): self.n = len(boxes)

    def __exit__(self, *a):
        loose_models[self.name] = (self.scale, boxes[self.n:])
        del boxes[self.n:]


def anchor(f, r, px, py, pz, w=0, h=0):
    """Bod živého prvku (nápis, ručičky, dvere) v pixeloch rámca; patrí bunke tesne pod povrchom."""
    x, z = f._pt(px, pz)
    y = py + f.y * 16
    cx, cz = f._pt(px - 1, pz)                         # stred na hrane dvoch buniek patrí ľavej
    face = {"e": "w", "w": "e"}.get(f.f, f.f) if _mirror else f.f
    bx, bz = {"s": (0, -.6), "n": (0, .6), "e": (-.6, 0), "w": (.6, 0)}[face]
    c = (math.floor((cx + bx) / 16), math.floor(y / 16), math.floor((cz + bz) / 16))
    anchors[c] = (r, face, round(x - c[0] * 16, 2), round(y - c[1] * 16, 2), round(z - c[2] * 16, 2), w, h)


class mirror:
    def __enter__(self):
        global _mirror
        _mirror = True

    def __exit__(self, *a):
        global _mirror
        _mirror = False


def both(f):
    """Vykoná f dvakrát: normálne a zrkadlovo podľa osi budovy (x = 0)."""
    f()
    with mirror():
        f()
    return f


def _flip(s):
    if "[" not in s: return s
    n, p = s[:-1].split("[")
    out = []
    for kv in p.split(","):
        k, v = kv.split("=")
        k = {"east": "west", "west": "east"}.get(k, k)
        v = {"east": "west", "west": "east"}.get(v, v) if k == "facing" else v
        if k in ("hinge", "shape"): v = v.replace("left", "#").replace("right", "left").replace("#", "right")
        if k == "rotation": v = str((16 - int(v)) % 16)
        out.append(f"{k}={v}")
    return f"{n}[{','.join(out)}]"


def put(x, y, z, s):
    if _mirror: x, s = -x, _flip(s)
    if s == AIR:
        blocks.pop((x, y, z), None)
        if y < 0: dug.add((x, y, z))
    else: blocks[(x, y, z)] = s


def get(x, y, z):
    return blocks.get((-x if _mirror else x, y, z))


def fill(x0, y0, z0, x1, y1, z1, s):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                put(x, y, z, s(x, y, z) if callable(s) else s)


def light(x, y, z, l=15):
    lights[(-x if _mirror else x, y, z)] = l


def clerk(x, y, z, yaw, job, prof="none", level=3):
    """Zamestnanec CB; job = rola, ktorej okno otvorí."""
    entities.append(f"E {-x if _mirror else x} {y} {z} {-yaw if _mirror else yaw} {ROLES[job]} {prof} {level}")


def hsh(x, y, z):
    return ((x * 73856093) ^ (y * 19349663) ^ (z * 83492791)) % 9973 % 100


class Frame:
    """Rámec prvku: lokálne pixely od rohu bloku (x,y,z), f = kam prvok pozerá (s/e/n/w). Lokálne +z = dopredu."""

    def __init__(self, x, y, z, f="s"):
        self.x, self.y, self.z, self.f = x, y, z, f

    def _pt(self, x, z):
        x, z = {"s": (x, z), "e": (z, 16 - x), "n": (16 - x, 16 - z), "w": (16 - z, x)}[self.f]
        x, z = x + self.x * 16, z + self.z * 16
        return (16 - x if _mirror else x), z

    def box(self, x0, y0, z0, x1, y1, z1, tex, em=0, rot=None):
        a, c = self._pt(x0, z0)
        b, d = self._pt(x1, z1)
        r = None
        if rot:
            axis, ang, (ox, oy, oz) = rot
            px, pz = self._pt(ox, oz)
            if axis != "y":
                q = self._pt(ox + (axis == "x"), oz + (axis == "z"))
                vx, vz = q[0] - px, q[1] - pz
                axis2 = "x" if vx else "z"
                sgn = vx + vz
                if _mirror: sgn = -sgn
                axis, ang = axis2, ang * sgn
            elif _mirror: ang = -ang
            r = (axis, ang, (px, oy + self.y * 16, pz))
        if x0 >= x1 or y0 >= y1 or z0 >= z1: raise ValueError((x0, y0, z0, x1, y1, z1, tex))
        boxes.append((min(a, b), y0 + self.y * 16, min(c, d), max(a, b), y1 + self.y * 16, max(c, d), tex, em, r, _role))

    def oct(self, cx, cz, r, y0, y1, tex, em=0):
        """Osemuholníkový hranol (zaoblený prvok)."""
        a = round(r * .42 * 2) / 2
        m = round(r * .72 * 2) / 2
        self.box(cx - r, y0, cz - a, cx + r, y1, cz + a, tex, em)
        self.box(cx - a, y0, cz - r, cx + a, y1, cz + r, tex, em)
        if r > 1.5: self.box(cx - m, y0, cz - m, cx + m, y1, cz + m, tex, em)

    def relief(self, img, x0, ytop, z0, z1, tex, em=0):
        """Maska (PIL „1“/„L“) ako reliéf: pixel = 1/16 bloku; susedné pixely sa zlúčia do kvádrov."""
        W, H = img.size
        p = img.convert("L").load()
        g = [[p[x, y] > 127 for x in range(W)] for y in range(H)]
        for y in range(H):
            x = 0
            while x < W:
                if not g[y][x]:
                    x += 1
                    continue
                e = x
                while e < W and g[y][e]: e += 1
                h = y + 1
                while h < H and all(g[h][x:e]): h += 1
                for yy in range(y, h):
                    for xx in range(x, e): g[yy][xx] = False
                self.box(x0 + x, ytop - h, z0, x0 + e, ytop - y, z1, tex, em)
                x = e

    def cell(self, dx, dy, dz):
        x, z = {"s": (dx, dz), "e": (dz, -dx), "n": (-dx, -dz), "w": (-dz, dx)}[self.f]
        return self.x + x, self.y + dy, self.z + z

    def put(self, dx, dy, dz, s):
        put(*self.cell(dx, dy, dz), s)

    def at(self, dx, dy, dz):
        return Frame(*self.cell(dx, dy, dz), self.f)


# ---------------------------------------------------------------- textúry
def _soft(rnd, size, cells):
    """Hladký šum 16 × 16, ktorý sa dá skladať vedľa seba: body mriežky `cells` a prechod medzi nimi, hodnoty 0..1."""
    cx, cy = cells
    g = [[rnd.random() for _ in range(cx)] for _ in range(cy)]
    s = lambda t: t * t * (3 - 2 * t)
    out = []
    for y in range(size):
        v = y * cy / size
        a, p = int(v), s(v % 1)
        for x in range(size):
            u = x * cx / size
            b, q = int(u), s(u % 1)
            top = g[a % cy][b % cx] * (1 - q) + g[a % cy][(b + 1) % cx] * q
            low = g[(a + 1) % cy][b % cx] * (1 - q) + g[(a + 1) % cy][(b + 1) % cx] * q
            out.append(top * (1 - p) + low * p)
    lo, hi = min(out), max(out)
    return [(v - lo) / (hi - lo or 1) for v in out]


METAL = {"gold", "gold_dark", "gold_lit", "bronze", "bronze_dark", "iron", "iron_dark", "steel", "copper", "copper_dark"}
STONE = {"marble", "marble_shade", "marble_dark", "sand", "sand_shade", "lime", "lime_shade", "white", "cream"}
CLOTH = {"velvet", "leather", "red", "blue", "blue_dark", "teal", "green", "green_dark", "green_v", "burg", "burg_dark", "burg_v", "petrol", "petrol_dark", "petrol_v"}


def tex_paint(path, name, base, var=8, seed=1, streak=None):
    """Materiál namiesto náhodných bodiek: päť odtieňov v súvislých plôškach, tieň do studena a svetlo do tepla.

    Kov má šikmý odlesk a zriedkavé ryhy, mramor žilky, drevo letokruhy a škáry dosiek, látka jemnú väzbu."""
    rnd = random.Random(seed * 7919 + 13)
    metal, stone, cloth, wood = name in METAL, name in STONE, name in CLOTH, name.startswith("wood")
    warm = base[0] >= base[2]
    k = 1.7 if metal else 1.1 if stone else 1.25
    steps = [-2, -1, 0, 1, 2]
    tone = []
    for i, v in enumerate(_soft(rnd, 16, (4, 4) if not streak else (2, 8) if streak == "h" else (8, 2))):
        x, y = i % 16, i // 16
        if metal: v = v * .45 + .55 * (.5 + .5 * math.sin((x + y) * math.tau / 16 + .6))
        t = min(4, int(v * 5))
        if cloth and not streak and (x + y) % 4 == 0 and y % 2: t = max(0, t - 1)
        tone.append(t)
    if stone:                                            # žilky: dve šikmé lomené čiary cez celú dlaždicu
        for _ in range(2):
            x, drift = rnd.randrange(16), rnd.choice((-1, 1))
            for y in range(16):
                tone[y * 16 + x % 16] = 0
                if rnd.random() < .3: tone[y * 16 + (x + 1) % 16] = min(tone[y * 16 + (x + 1) % 16], 1)
                if rnd.random() < .55: x += drift
    if metal:                                            # ryhy
        for _ in range(3):
            x, y, n = rnd.randrange(16), rnd.randrange(16), rnd.randint(2, 4)
            for q in range(n): tone[((y + q) % 16) * 16 + (x + q) % 16] = 4 if rnd.random() < .6 else 0
    if wood:
        for q in range(16):                              # škára dosiek a uzol
            a, b = (q, 0) if streak != "v" else (0, q)
            tone[b * 16 + a] = 0
            a, b = (q, 8) if streak != "v" else (8, q)
            tone[b * 16 + a] = min(tone[b * 16 + a], 1)
        kx, ky = rnd.randint(3, 6), rnd.randint(11, 13)
        for a, b, v in ((0, 0, 0), (1, 0, 0), (-1, 0, 1), (2, 0, 1), (0, -1, 1), (1, -1, 1), (0, 1, 1), (1, 1, 1)): tone[(ky + b) * 16 + kx + a] = v
    im = Image.new("RGBA", (16, 16))
    a = base[3] if len(base) > 3 else 255
    for i, t in enumerate(tone):
        d = steps[t] * var * k / 2
        cool, hot = (-d * .25, d * .1) if d > 0 else (-d * .22, d * .12)      # svetlo dožlta, tieň domodra
        c = (base[0] + d + (hot if warm else 0), base[1] + d, base[2] + d + (cool if warm else 0))
        im.putpixel((i % 16, i // 16), tuple(max(0, min(255, round(v))) for v in c) + (a,))
    im.save(path)


TEX = {  # názov: (farba, rozptyl, smer)
    "gold": ((222, 170, 62), 14, None), "gold_dark": ((168, 116, 38), 10, None), "gold_lit": ((250, 214, 110), 10, None),
    "bronze": ((158, 112, 62), 8, None), "bronze_dark": ((108, 72, 40), 8, "v"), "iron": ((74, 77, 86), 7, None), "iron_dark": ((44, 46, 54), 5, None), "steel": ((142, 148, 158), 9, "h"),
    "blue": ((44, 64, 122), 6, None), "blue_dark": ((30, 43, 86), 5, None), "teal": ((36, 104, 100), 7, None),
    "velvet": ((52, 74, 146), 5, "v"), "red": ((126, 38, 48), 6, None), "green_glass": ((52, 142, 92), 8, None),
    "marble": ((236, 232, 226), 4, None), "marble_shade": ((217, 210, 199), 4, None), "marble_dark": ((48, 60, 62), 6, None),
    "wax": ((240, 228, 198), 5, None), "flame": ((255, 216, 120), 12, None), "glow": ((255, 226, 160), 8, None),
    "paper": ((236, 222, 184), 6, "h"), "ink": ((38, 34, 40), 4, None), "note": ((112, 158, 112), 10, None),
    "leaf": ((66, 122, 58), 16, None), "leaf_dark": ((44, 90, 46), 12, None), "leather": ((120, 66, 40), 8, None),
    "copper": ((98, 170, 146), 12, None), "copper_dark": ((70, 134, 118), 10, None), "wood": ((78, 48, 28), 7, "h"), "wood_v": ((82, 51, 30), 7, "v"),
    "wood_light": ((132, 90, 52), 8, "v"), "bloom_red": ((206, 60, 66), 16, None), "bloom_white": ((244, 240, 236), 8, None), "bloom_blue": ((96, 116, 214), 14, None),
}


def make_textures(d: Path):
    d.mkdir(parents=True, exist_ok=True)
    for i, (n, (c, v, s)) in enumerate(TEX.items()): tex_paint(d / f"{n}.png", n, c, v, i + 3, s)
    # sklo: jemný modrý nádych a dva odlesky
    im = Image.new("RGBA", (16, 16), (176, 206, 224, 62))
    for i in range(16):
        for o, a in ((0, 120), (1, 95), (7, 90)):
            im.putpixel((i, (15 - i + o) % 16), (232, 243, 250, a))
    im.save(d / "glass.png")
    im = Image.new("RGBA", (16, 16), (255, 214, 130, 150))
    for i in range(16): im.putpixel((i, (15 - i) % 16), (255, 236, 180, 190))
    im.save(d / "glass_warm.png")


# ---------------------------------------------------------------- export
def _full(s):
    n = s.split("[")[0].split(":")[-1].replace("light_gray_", "").replace("light_blue_", "")
    if s.startswith("realms_economy"): return s == "realms_economy:lift"
    bad = ("stairs", "slab", "pane", "fence", "wall", "lantern", "chain", "door", "bars", "carpet", "candle", "potted", "leaves", "light", "rod",
           "torch", "flower", "tulip", "azalea", "grass", "fern", "bush", "bluet", "daisy", "poppy", "button", "head", "banner", "barrel_", "chest", "lectern", "glass", "bell", "path", "cornflower", "allium", "lilac", "peony", "rose", "vine", "ivy", "petals", "orchid", "_bed", "cauldron")
    return not any(b in n for b in bad)


def _uv(d, a, b, wrap=True):
    """UV strany d kvádra v lokálnych pixeloch bunky (0..16), textúra drží svetovú mriežku."""
    (x0, y0, z0), (x1, y1, z1) = a, b
    r = {"north": (16 - x1, 16 - y1, 16 - x0, 16 - y0), "south": (x0, 16 - y1, x1, 16 - y0), "west": (z0, 16 - y1, z1, 16 - y0),
         "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0), "up": (x0, z0, x1, z1), "down": (x0, 16 - z1, x1, 16 - z0)}[d]
    u0, v0, u1, v1 = r

    def fit(p, q):
        w = min(q - p, 16)
        p = p % 16
        if p + w > 16: p = 16 - w
        return p, p + w
    (u0, u1), (v0, v1) = fit(u0, u1), fit(v0, v1)
    return [round(v, 3) for v in (u0, v0, u1, v1)]


cell_kinds: dict[tuple, collections.Counter] = {}
N6 = ((0, 0, 1), (0, 1, 0), (1, 0, 0), (-1, 0, 0), (0, 0, -1), (0, -1, 0))
MOD = "realms_economy"


def _cells():
    """Rozreže kvádre na bunky: bunka → {prvky}, bunka → rola."""
    cells, roles, dropped = {}, {}, 0

    def carrier(c):
        if c not in blocks: return c, (0, 0, 0)
        for d in N6:
            n = (c[0] + d[0], c[1] + d[1], c[2] + d[2])
            if n not in blocks: return n, d
        return None, None
    of = [None] * len(boxes)
    for a, b, n in kinds:
        for i in range(a, min(b, len(of))): of[i] = n
    cell_kinds.clear()
    for (x0, y0, z0, x1, y1, z1, tex, em, rot, rl), kd in zip(boxes, of):
        lo, hi = (x0, y0, z0), (x1, y1, z1)
        if rot:
            ctr = [(lo[i] + hi[i]) / 2 for i in range(3)]
            rng = [range(math.floor(c / 16), math.floor(c / 16) + 1) for c in ctr]
        else:
            rng = [range(math.floor(lo[i] / 16), math.ceil(hi[i] / 16)) for i in range(3)]
        for c in [(i, j, l) for i in rng[0] for j in rng[1] for l in rng[2]]:
            o = [v * 16 for v in c]
            if rot: a, e = [lo[i] - o[i] for i in range(3)], [hi[i] - o[i] for i in range(3)]
            else: a, e = [max(0, lo[i] - o[i]) for i in range(3)], [min(16, hi[i] - o[i]) for i in range(3)]
            if c in blocks and _full(blocks[c]) and not rot:
                dropped += 1
                continue
            k, d = carrier(c)
            if rot:                                          # celý kváder musí ostať v dosahu modelu (-16..32)
                k = None
                for q in [(i, j, l) for i in (0, 1, -1) for j in (0, 1, -1) for l in (0, 1, -1)]:
                    n = tuple(c[i] + q[i] for i in range(3))
                    if n not in blocks and all(a[i] - 16 * q[i] >= -16 and e[i] - 16 * q[i] <= 32 for i in range(3)):
                        k, d = n, q
                        break
            if k is None:
                dropped += 1
                continue
            faces = {}
            for f, ax, side in (("west", 0, 0), ("east", 0, 1), ("down", 1, 0), ("up", 1, 1), ("north", 2, 0), ("south", 2, 1)):
                if not rot:
                    v = (a, e)[side][ax]
                    if v == (0, 16)[side] and ((lo, hi)[side][ax] != v + o[ax]): continue      # rez, kváder pokračuje
                    if v == (0, 16)[side]:
                        q = list(c)
                        q[ax] += 1 if side else -1
                        if tuple(q) in blocks and _full(blocks[tuple(q)]): continue             # zakryté plným blokom
                faces[f] = (_uv(f, a, e), tex)
            if not faces and not rl: continue
            sh = [-16 * v for v in d]
            el = (tuple(round(a[i] + sh[i], 3) for i in range(3)), tuple(round(e[i] + sh[i], 3) for i in range(3)), json.dumps(faces, sort_keys=True), em,
                  None if not rot else (rot[0], rot[1], tuple(round(rot[2][i] - o[i] + sh[i], 3) for i in range(3))))
            if any(v < -16 or v > 32 for v in el[0] + el[1]): raise ValueError(f"mimo rozsahu {c} {tex}")
            cells.setdefault(k, set()).add(el)
            cell_kinds.setdefault(k, collections.Counter())[kd] += 1
            if rl: roles.setdefault(k, rl)
    return cells, roles, dropped


def _model(els):
    tref = lambda t: t if ":" in t else f"{MOD}:block/cb/{t}"
    texs, out = {}, []
    for lo, hi, fs, em, rot in els:
        fs = json.loads(fs)
        if not fs: continue
        el = {"from": lo, "to": hi, "faces": {}}
        if em: el["light_emission"] = em
        if rot: el["rotation"] = {"axis": rot[0], "angle": rot[1], "origin": rot[2]}
        for f, (uv, t) in fs.items():
            texs.setdefault(tref(t), f"t{len(texs)}")
            el["faces"][f] = {"uv": uv, "texture": "#" + texs[tref(t)]}
        out.append(el)
    tm = {v: t for t, v in texs.items()}
    tm["particle"] = next(iter(texs), "minecraft:block/quartz_block_bottom")
    return {"textures": tm, "elements": out}


def _shape(els):
    """Kolízny tvar: mriežka 4 × 8 × 4 (4 px vodorovne, 2 px zvislo), bit = y * 16 + z * 4 + x."""
    g = bytearray(4096)
    for lo, hi, _, _, rot in els:
        if rot: continue
        r = [range(max(0, round(lo[i])), min(16, max(round(hi[i]), round(lo[i]) + 1))) for i in range(3)]
        for y in r[1]:
            for z in r[2]:
                for x in r[0]: g[y * 256 + z * 16 + x] = 1
    bits = 0
    for y in range(8):
        for z in range(4):
            for x in range(4):
                n = sum(g[(y * 2 + b) * 256 + (z * 4 + c) * 16 + x * 4 + a] for a in range(4) for b in range(2) for c in range(4))
                if n >= 8: bits |= 1 << (y * 16 + z * 4 + x)
    return bits


def export(res: Path, lot):
    """Zapíše všetko do zdrojov modu; `lot` = (x0, z0, x1, z1) pozemok, ktorý stavba celý prevezme."""
    assets, data = res / "assets" / MOD, res / "data" / MOD / "central_bank"
    md, td, bd = assets / "models/block/cb", assets / "textures/block/cb", assets / "blockstates"
    for d in (md, td, data):
        if d.exists(): shutil.rmtree(d)
        d.mkdir(parents=True)
    for f in bd.glob("cb_*.json"): f.unlink()
    make_textures(td)
    cells, roles, dropped = _cells()
    for c, r in ghosts.items():
        cells.setdefault(c, set())
        roles[c] = r
    for c, a in anchors.items():
        if c not in cells: raise ValueError(f"kotva bez bunky {c} {a}")
        roles[c] = a[0]
    dump = lambda p, o: p.write_text(json.dumps(o, separators=(",", ":")))
    ids, count, parts, variants, rows = {}, {}, [], {}, []
    things = {}
    for k in sorted(cells, key=lambda c: (c[1], c[2], c[0])):
        rl = roles.get(k)
        key = (rl, anchors.get(k), tuple(sorted(cells[k], key=repr)))
        if key not in ids:
            if rl: b = ROLES[rl]
            else:
                n = sum(v for q, v in count.items() if q.startswith("cb_part_"))
                b = "cb_part_" + "abcdefgh"[n // PARTS]
            i = count.get(b, 0)
            count[b] = i + 1
            ids[key] = (b, i)
            dump(md / f"{b[3:]}_{i}.json", _model(key[2]))
            variants.setdefault(b, {})[f"part={i}"] = {"model": f"{MOD}:block/cb/{b[3:]}_{i}"}
            parts.append(f"{b} {i} {_shape(key[2]):x}" + (" %s %s %s %s %s %s" % key[1][1:] if key[1] else ""))
        rows.append((k, f"{MOD}:%s[part=%d]" % ids[key]))
        things.setdefault(ids[key], collections.Counter()).update(cell_kinds.get(k, {}))
    by = {}
    for (b, i), c in things.items():
        n = c.most_common(1)[0][0] if c else None
        if n: by.setdefault((n, b), []).append(i)
    groups = [f"O {n} {b} " + " ".join(map(str, sorted(v))) for (n, b), v in sorted(by.items())]
    for b in count: variants[b].setdefault("part=0", variants[b]["part=0"])
    for b, v in variants.items(): dump(bd / f"{b}.json", {"variants": v})
    (data / "parts.txt").write_text("\n".join([f"N {b} {n}" for b, n in sorted(count.items())] + parts + groups) + "\n")
    for n, (scale, bx) in loose_models.items():
        els = []
        for x0, y0, z0, x1, y1, z1, tex, em, rot, _ in bx:
            u = lambda v: round((v - 8) / scale + 8, 3)
            a, e = [u(v) for v in (x0, y0, z0)], [u(v) for v in (x1, y1, z1)]
            els.append((a, e, json.dumps({f: (_uv(f, a, e), tex) for f in ("north", "south", "east", "west", "up", "down")}), em,
                        None if not rot else (rot[0], rot[1], [u(v) for v in rot[2]])))
        dump(md / f"{n}.json", _model(els))
        (assets / "items" / f"cb_{n}.json").write_text(json.dumps({"model": {"type": "minecraft:model", "model": f"{MOD}:block/cb/{n}"}}))
    inside = lambda c: lot[0] <= c[0] <= lot[2] and lot[1] <= c[2] <= lot[3]
    nid = lambda s: s if ":" in s.split("[")[0] else "minecraft:" + s
    rows += [(k, nid(s)) for k, s in blocks.items()]
    rows += [(c, "minecraft:air") for c in dug if c not in blocks and c not in cells]
    for (x, y, z), l in lights.items():
        for d in ((0, 0, 0),) + N6:
            c = (x + d[0], y + d[1], z + d[2])
            if c not in blocks and c not in cells:
                rows.append((c, f"minecraft:light[level={l}]"))
                break
    rows = sorted({c: (c, s) for c, s in rows if inside(c)}.values(), key=lambda r: (r[0][1], r[0][2], r[0][0]))
    pal = {}
    for _, s in rows: pal.setdefault(s, len(pal))
    body = ["L %d %d %d %d" % tuple(lot)] + [f"P {s}" for s in pal] + ["B %d %d %d %d" % (*c, pal[s]) for c, s in rows] + entities
    h = hashlib.sha256("\n".join(body + parts).encode()).hexdigest()[:12]
    (data / "building.txt").write_text("\n".join([f"V {h}"] + body) + "\n")
    print(f"{len(rows)} blokov, z toho {len(cells)} tvarovaných, {len(ids)} modelov, {len(boxes)} kvádrov, zahodené {dropped}, {count}, verzia {h}")


def view(name, title, x, y, z, yaw, pitch, fov=70, time=6000):
    views.append(f"VIEW {name}|{title}|{x}|{y}|{z}|{yaw}|{pitch}|{fov}|{time}")


def look(name, title, frm, to, fov=70, time=6000):
    """Pohľad z bodu na bod (oči hráča sú 1,62 nad pozíciou)."""
    dx, dy, dz = (to[i] - frm[i] for i in range(3))
    view(name, title, frm[0], round(frm[1] - 1.62, 3), frm[2], round(math.degrees(math.atan2(-dx, dz)), 2), round(-math.degrees(math.atan2(dy, math.hypot(dx, dz))), 2), fov, time)
