"""Stavebnica návrhu budovy CB: vanilla bloky + „sochárske“ prvky z kvádrov na pixel presne.

Sochársky kváder sa zadá v pixeloch (1/16 bloku) vo vlastnom rámci (Frame). Export ho rozreže na bunky sveta,
z rovnakých buniek urobí jeden model a zapíše prototypový resource pack. V náhľade modely nesú stavy nepoužitých
múrikov (CARRIERS); v hre z nich po schválení budú vlastné bloky modu. Nič z toho nie je súčasť JAR-u.
"""
import json, math, random, shutil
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

CARRIERS = ["mud_brick_wall", "red_sandstone_wall", "sandstone_wall", "granite_wall", "end_stone_brick_wall", "prismarine_wall",
            "resin_brick_wall", "red_nether_brick_wall", "nether_brick_wall", "brick_wall", "mossy_cobblestone_wall", "tuff_wall",
            "tuff_brick_wall", "polished_tuff_wall", "cobblestone_wall", "blackstone_wall", "mossy_stone_brick_wall", "diorite_wall", "andesite_wall", "stone_brick_wall", "cobbled_deepslate_wall",
            "deepslate_brick_wall", "deepslate_tile_wall", "polished_deepslate_wall", "polished_blackstone_wall", "polished_blackstone_brick_wall"]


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


def summon(kind, x, y, z, nbt=""):
    if _mirror: x = -x
    entities.append(f"ENT {x} {y} {z} {kind} {{{nbt}}}")


def person(x, y, z, yaw, prof="none", level=3, kind="plains"):
    summon("minecraft:villager", x, y, z, f'NoAI:1b,Silent:1b,Rotation:[{-yaw if _mirror else yaw}f,0f],VillagerData:{{profession:"minecraft:{prof}",level:{level},type:"minecraft:{kind}"}}')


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
        boxes.append((min(a, b), y0 + self.y * 16, min(c, d), max(a, b), y1 + self.y * 16, max(c, d), tex, em, r))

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
def tex_noise(path, base, var=8, seed=1, streak=None, edge=None):
    rnd = random.Random(seed)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        row = rnd.randint(-var, var) if streak == "h" else 0
        for x in range(16):
            random_col = (random.Random(seed * 99 + x).randint(-var, var) if streak == "v" else 0)
            n = rnd.choice((-var, -var // 2, 0, 0, var // 2, var)) // (2 if streak else 1) + row + random_col
            a = base[3] if len(base) > 3 else 255
            im.putpixel((x, y), tuple(max(0, min(255, c + n)) for c in base[:3]) + (a,))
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
    for i, (n, (c, v, s)) in enumerate(TEX.items()): tex_noise(d / f"{n}.png", c, v, i + 3, s)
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
    n = s.split("[")[0].split(":")[-1]
    if s.startswith("realms_economy"): return False
    bad = ("stairs", "slab", "pane", "fence", "wall", "lantern", "chain", "door", "bars", "carpet", "candle", "potted", "leaves", "light", "rod",
           "torch", "flower", "tulip", "azalea", "grass", "fern", "bush", "bluet", "daisy", "poppy", "button", "head", "banner", "barrel_", "chest", "lectern", "glass", "bell", "path", "cornflower", "allium", "lilac", "peony", "rose", "vine", "ivy", "petals", "orchid")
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


def export(out_txt: Path, pack: Path, origin):
    if pack.exists(): shutil.rmtree(pack)
    cells: dict[tuple, list] = {}
    dropped = 0

    def tref(t): return t if ":" in t else f"cb:block/{t}"
    N6 = ((0, 0, 1), (0, 1, 0), (1, 0, 0), (-1, 0, 0), (0, 0, -1), (0, -1, 0))

    def carrier(c):
        s = blocks.get(c)
        if s is None: return c, (0, 0, 0)
        for d in N6:
            n = (c[0] + d[0], c[1] + d[1], c[2] + d[2])
            if n not in blocks: return n, d
        return None, None
    for b in boxes:
        x0, y0, z0, x1, y1, z1, tex, em, rot = b
        lo, hi = (x0, y0, z0), (x1, y1, z1)
        if rot:
            ctr = [(lo[i] + hi[i]) / 2 for i in range(3)]
            rng = [range(math.floor(c / 16), math.floor(c / 16) + 1) for c in ctr]
        else:
            rng = [range(math.floor(lo[i] / 16), math.ceil(hi[i] / 16)) for i in range(3)]
        for cx in rng[0]:
            for cy in rng[1]:
                for cz in rng[2]:
                    c = (cx, cy, cz)
                    o = (cx * 16, cy * 16, cz * 16)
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
                        faces[f] = (_uv(f, a, e), tref(tex))
                    if not faces: continue
                    sh = [-16 * v for v in d]
                    el = (tuple(round(a[i] + sh[i], 3) for i in range(3)), tuple(round(e[i] + sh[i], 3) for i in range(3)),
                          json.dumps(faces, sort_keys=True), em,
                          None if not rot else (rot[0], rot[1], tuple(round(rot[2][i] - o[i] + sh[i], 3) for i in range(3))))
                    if any(v < -16 or v > 32 for v in el[0] + el[1]): raise ValueError(f"mimo rozsahu {b}")
                    cells.setdefault(k, []).append(el)
    make_textures(pack / "assets/cb/textures/block")
    (pack / "pack.mcmeta").write_text(json.dumps({"pack": {"description": "CB prototyp", "min_format": [84, 0], "max_format": [84, 0]}}))
    md, bd = pack / "assets/cb/models/block", pack / "assets/minecraft/blockstates"
    md.mkdir(parents=True)
    bd.mkdir(parents=True)
    states = [f"east={e},north={n},south={s},up={u},west={w}" for u in ("true", "false") for n in ("none", "low", "tall") for e in ("none", "low", "tall")
              for s in ("none", "low", "tall") for w in ("none", "low", "tall")]
    slots = [(c, s) for c in CARRIERS for s in states]
    ids, variants, lines = {}, {c: {s: {"model": "minecraft:block/air"} for s in states} for c in CARRIERS}, []
    for k, els in cells.items():
        key = tuple(sorted(set(els), key=repr))
        if key not in ids:
            i = len(ids)
            car, st = slots[i]
            ids[key] = f"{car}[{st}]"
            variants[car][st] = {"model": f"cb:block/m{i}"}
            texs, out = {}, []
            for lo, hi, fs, em, rot in key:
                el = {"from": lo, "to": hi, "faces": {}}
                if em: el["light_emission"] = em
                if rot: el["rotation"] = {"axis": rot[0], "angle": rot[1], "origin": rot[2]}
                for f, (uv, t) in json.loads(fs).items():
                    texs.setdefault(t, f"t{len(texs)}")
                    el["faces"][f] = {"uv": uv, "texture": "#" + texs[t]}
                out.append(el)
            tm = {v: t for t, v in texs.items()}
            tm["particle"] = next(iter(texs))
            (md / f"m{i}.json").write_text(json.dumps({"ambientocclusion": True, "textures": tm, "elements": out}))
        lines.append("%d %d %d minecraft:%s" % (*k, ids[key]))
    for c, v in variants.items(): (bd / f"{c}.json").write_text(json.dumps({"variants": v}))
    nid = lambda s: s if ":" in s.split("[")[0] else "minecraft:" + s
    for k, s in blocks.items():
        if s.split("[")[0] in CARRIERS: raise ValueError(s)
        lines.append("%d %d %d %s" % (*k, nid(s)))
    lines += ["%d %d %d minecraft:air" % c for c in dug if c not in blocks and c not in cells]
    for (x, y, z), l in lights.items():
        for d in ((0, 0, 0),) + N6:
            c = (x + d[0], y + d[1], z + d[2])
            if c not in blocks and c not in cells:
                lines.append("%d %d %d minecraft:light[level=%d]" % (*c, l))
                break
    out_txt.write_text("\n".join(lines + entities + views) + "\n")
    xs = [k[0] for k in blocks]
    print(f"{len(blocks)} blokov, {len(cells)} tvarovaných buniek, {len(ids)}/{len(slots)} modelov, {len(boxes)} kvádrov, zahodené {dropped}")


def view(name, title, x, y, z, yaw, pitch, fov=70, time=6000):
    views.append(f"VIEW {name}|{title}|{x}|{y}|{z}|{yaw}|{pitch}|{fov}|{time}")


def look(name, title, frm, to, fov=70, time=6000):
    """Pohľad z bodu na bod (oči hráča sú 1,62 nad pozíciou)."""
    dx, dy, dz = (to[i] - frm[i] for i in range(3))
    view(name, title, frm[0], round(frm[1] - 1.62, 3), frm[2], round(math.degrees(math.atan2(-dx, dz)), 2), round(-math.degrees(math.atan2(dy, math.hypot(dx, dz))), 2), fov, time)
