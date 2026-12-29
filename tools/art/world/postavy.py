#!/usr/bin/env python3
"""Postavy národov: obyvateľ, strážca a vládca (boss). Telo je postava hráča v inej mierke, k nej jeden či dva výrazné prvky.

Použitie: python3 tools/art/world/postavy.py   → geckolib modely, pohyby, textúry, svietiace masky, vajíčka zoznamu postavy.txt
Predok modelu je na severe (−z), jeden bod textúry = jeden bod modelu.
"""
import json, math, random, shutil, sys
from pathlib import Path
from PIL import Image
sys.path.insert(0, str(Path(__file__).resolve().parent))
from narody import N
from bloky import ramp
A = Path(__file__).resolve().parents[3] / "world/src/main/resources/assets/realms_world"; D = A.parents[1] / "data/realms_world"
LIST = []


class M:
    def __init__(s, name, P): s.name, s.P, s.bones, s.cubes, s.wig, s.seed = name, {k: ramp(v) for k, v in P.items()}, {}, [], {}, sum(map(ord, name))
    def bone(s, n, p=None, piv=(0, 0, 0), rot=(0, 0, 0), wig=None):
        s.bones[n] = {"name": n, "pivot": list(piv), "rotation": list(rot), "cubes": [], **({"parent": p} if p else {})}
        if wig: s.wig[n] = wig
        return n
    def box(s, b, x, y, z, w, h, d, pal, art=None, inf=0, both=None, flat=False): s.cubes.append((b, x, y, z, int(w), int(h), int(d), pal, art or {}, inf, both, flat)); return s

    def save(s, w, h, health, dmg, speed, boss, scale=1.):
        W, X, Y, R, px, r = 128, 0, 0, 0, [], random.Random(s.seed)
        for b, x, y, z, w0, h0, d0, pal, art, inf, both, flat in s.cubes:
            uv = {}
            for f, (a, c) in {"north": (w0, h0), "south": (w0, h0), "east": (d0, h0), "west": (d0, h0), "up": (w0, d0), "down": (w0, d0)}.items():
                if X + a > W: X, Y, R = 0, Y + R, 0
                R = max(R, c); rows = art.get(f) or (both if f in ("north", "south", "east", "west") else None)
                spots = {(r.randrange(max(1, a)) + i, r.randrange(max(1, c))): r.choice((-1, 1)) for _ in range(a * c // 26) for i in range(r.randint(1, 3))}
                for j in range(c):
                    for i in range(a):
                        k = {"up": 4, "down": 1, "north": 3, "south": 3, "east": 2.6, "west": 2.6}[f]; p, g = pal, 0
                        if f not in ("up", "down") and not flat: k += (1 if j == 0 else 0) - (1 if j == c - 1 and c > 2 else 0) + (.5 if j < c * .3 else -.4 if j > c * .75 else 0)
                        k += spots.get((i, j), 0) * .7
                        if rows:
                            o = (a - len(rows[0])) // 2
                            ch = rows[j][i - o] if j < len(rows) and 0 <= i - o < len(rows[0]) else "."
                            if ch == "_": continue
                            if ch != ".":
                                if ch in "0123456": k = int(ch)
                                else: p = ch; k = 3.4 if ch.islower() else 5; g = ch in "EFL"
                        px.append((X + i, Y + j, s.P[p][max(0, min(6, int(k + .5)))], g))
                uv[f] = {"uv": [X, Y], "uv_size": [a, c]}; X += a
            s.bones[b]["cubes"].append({"origin": [x, y, z], "size": [w0, h0, d0], "uv": uv, **({"inflate": inf} if inf else {})})
        H = 32
        while H < Y + R: H *= 2
        im, gl = Image.new("RGBA", (W, H)), Image.new("RGBA", (W, H))
        for i, j, c, g in px: im.putpixel((i, j), c); g and gl.putpixel((i, j), c)
        # mierka celej postavy
        if scale != 1:
            for b in s.bones.values():
                b["pivot"] = [v * scale for v in b["pivot"]]
                for q in b["cubes"]: q["origin"] = [v * scale for v in q["origin"]]; q["size"] = [v * scale for v in q["size"]]
        for p in ("textures/entity", "geckolib/models/entity", "geckolib/animations/entity"): (A / p).mkdir(parents=True, exist_ok=True)
        im.save(A / f"textures/entity/{s.name}.png"); gl.save(A / f"textures/entity/{s.name}_glowmask.png"); rn = lambda v: [round(q, 3) for q in v]
        for b in s.bones.values(): b["pivot"], b["rotation"] = rn(b["pivot"]), rn(b["rotation"]); [q.update(origin=rn(q["origin"]), size=rn(q["size"])) for q in b["cubes"]]
        wr = lambda p, o: (A / p).write_text(json.dumps(o, separators=(",", ":")) + "\n")
        wr(f"geckolib/models/entity/{s.name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{"description": {"identifier": "geometry." + s.name, "texture_width": W, "texture_height": H, "visible_bounds_width": 8, "visible_bounds_height": 8, "visible_bounds_offset": [0, 2, 0]}, "bones": list(s.bones.values())}]})
        wave = lambda v, L, ph=0., n=8: {"rotation": {f"{L * i / n:.3f}": rn([a * math.sin(2 * math.pi * (i / n + ph)) for a in v]) for i in range(n + 1)}}
        idle = {n: wave(v, 4, i * .13) for i, (n, v) in enumerate(s.wig.items())}; walk = {n: wave([q * 1.6 for q in v], 1, i * .13) for i, (n, v) in enumerate(s.wig.items())}
        sw = 24 if scale > 1.4 else 34
        idle |= {"hrud": wave((.9, 0, 0), 4), "ruka_r": wave((1.6, 0, 1.4), 4, .1), "ruka_l": wave((1.6, 0, -1.4), 4, .1)}
        walk |= {"noha_r": wave((sw, 0, 0), 1), "noha_l": wave((-sw, 0, 0), 1), "ruka_r": wave((-sw * .5, 0, 0), 1), "ruka_l": wave((sw * .8, 0, 0), 1), "body": {"position": {f"{i / 8:.3f}": [0, round(abs(math.sin(2 * math.pi * i / 8)) * .7 * scale, 2), 0] for i in range(9)}}, "hrud": wave((0, 5, 0), 1, .25)}
        # úder: nápriah dozadu, rýchly sek, doznenie
        hit = {"ruka_r": {"rotation": {"0.0": [0, 0, 0], "0.25": [-150, 10, 18], "0.32": [-158, 10, 20], "0.45": [-20, -18, -6], "0.55": [-12, -18, -6], "0.8": [0, 0, 0]}}, "hrud": {"rotation": {"0.0": [0, 0, 0], "0.28": [-7, 22, 0], "0.45": [14, -24, 0], "0.58": [12, -20, 0], "0.8": [0, 0, 0]}}}
        wr(f"geckolib/animations/entity/{s.name}.animation.json", {"format_version": "1.8.0", "animations": {"stoj": {"loop": True, "animation_length": 4, "bones": idle}, "chod": {"loop": True, "animation_length": 1, "bones": walk}, "utok": {"animation_length": .8, "bones": hit}}})
        LIST.append(f"{s.name} {w * scale:.2f} {h * scale:.2f} {health} {dmg} {speed} {int(boss)}")


def body(name, P, face, W=8, L=12, T=12, arm=4, hw=8, hh=8, pose=(-4, 0, 6), legs="t", sleeve="c", shirt="c", hand="s", boot="b", chest=None, back=None, sleeves=None):
    """Postava hráča s vlastnými mierkami: W šírka hrude, L nohy, T trup, arm hrúbka ruky, hw × hh hlava."""
    m = M(name, P); D0 = 4 if W < 11 else 6; m.W, m.L, m.T, m.D0, m.hw, m.hh, m.arm = W, L, T, D0, hw, hh, arm; lw = W // 2
    for n, s in (("r", -1), ("l", 1)):
        m.bone("noha_" + n, None, (s * W / 4, L, 0)); x = -lw if s < 0 else 0; bh = max(2, L // 3); m.box("noha_" + n, x, bh, -D0 / 2, lw, L - bh, D0, legs); m.box("noha_" + n, x, 0, -D0 / 2, lw, bh, D0, boot, inf=.25)
    m.bone("body", None, (0, L, 0)); m.bone("hrud", "body", (0, L, 0)); m.box("hrud", -W / 2, L, -D0 / 2, W, T, D0, shirt, {"north": chest, "south": back})
    m.top = L + T; m.bone("head", "hrud", (0, m.top, 0)); m.box("head", -hw / 2, m.top, -hw / 2, hw, hh, hw, hand, {"north": face})
    for n, s in (("r", -1), ("l", 1)):
        x = -W / 2 - arm if s < 0 else W / 2; m.bone("rameno_" + n, "hrud", (s * (W + arm) / 2, m.top - 2, 0), (pose[0] if s < 0 else pose[1], 0, -s * pose[2] * -1 if False else s * -pose[2])); m.bone("ruka_" + n, "rameno_" + n, (s * (W + arm) / 2, m.top - 2, 0)); k = max(2, T // 4)
        m.box("ruka_" + n, x, m.top - T + k, -arm / 2, arm, T - k, arm, sleeve, both=sleeves); m.box("ruka_" + n, x, m.top - T, -arm / 2, arm, k, arm, hand)
        m.__dict__["h" + n] = (s * (W + arm) / 2, m.top - T + 1, 0)
    return m


def skirt(m, l, pal="c", trim=None, both=None):
    """Suknica alebo rúcho pod pásom; predný a zadný diel sa hýbu."""
    rows = [["."] * 1]; w = m.W + 1; art = lambda q: ["." * q] * (l - 1) + [trim * q] if trim else None; y = m.L + 1
    for n, z, s in (("pred", -m.D0 / 2 - .5, -1), ("zad", m.D0 / 2 - .5, 1)): m.bone(n, "body", (0, y, z), (s * 5, 0, 0), (3, 0, 0)); m.box(n, -w / 2, y - l, z, w, l, 1, pal, both=art(w))
    for s in (-1, 1): b = f"bok{s}"; m.bone(b, "body", (s * w / 2, y, 0), (0, 0, s * 4), (0, 0, 2)); m.box(b, s * w / 2 - .5, y - l, -m.D0 / 2, 1, l, m.D0, pal, both=art(m.D0))
def cape(m, l, pal="k", trim="g", w=None, art=None): w = w or m.W + 2; m.bone("plast", "hrud", (0, m.top, m.D0 / 2), (7, 0, 0), (3, 0, 0)); m.box("plast", -w / 2, m.top - l, m.D0 / 2, w, l, 1, pal, {"south": art or ["." * w] * (l - 2) + [trim * w] * 2, "north": ["." * w] * l})
def belt(m, pal="b", buckle="g"): w = m.W + 1; m.box("body", -w / 2, m.L, -(m.D0 + 1) / 2, w, 2, m.D0 + 1, pal, {"north": ["." * (w // 2 - 1) + buckle * (2 + w % 2) + "." * (w // 2 - 1)] * 2})
def pads(m, pal="g", q=2, h=4, spike=None):
    for n, s in (("r", -1), ("l", 1)):
        a = m.arm + q; x = m.hr[0] if s < 0 else m.hl[0]; m.box("ruka_" + n, x - a / 2 + s * .5, m.top - h + 1.5, -a / 2, a, h, a, pal)
        if spike: m.bone("hrot" + n, "ruka_" + n, (x, m.top + 1, 0), (0, 0, -s * 24)); m.box("hrot" + n, x - 1, m.top + 1, -1, 2, 5, 2, spike)
def hair(m, pal="h", back=0, top=2, side=4):
    w = m.hw; y = m.top + m.hh; m.box("head", -w / 2 - .5, y - top + .5, -w / 2 - .5, w + 1, top, w + 1, pal); m.box("head", -w / 2 - .5, m.top + 1, w / 2 - 2.5, w + 1, m.hh - 1, 3, pal); [m.box("head", s * w / 2 - .5, y - top - side + .5, -w / 2 + 1, 1, side, w - 1, pal) for s in (-1, 1)]
    if back: m.bone("vlasy", "head", (0, m.top + 2, w / 2), (6, 0, 0), (3, 0, 0)); m.box("vlasy", -w / 2, m.top + 2 - back, w / 2 - .5, w, back, 2, pal)
def ears(m, l, pal="s", up=18, y=3, h=3):
    for s in (-1, 1): b = f"ucho{s}"; m.bone(b, "head", (s * m.hw / 2, m.top + y + 1, 0), (0, s * 24, s * up), (0, 3, 2)); m.box(b, s * m.hw / 2 if s > 0 else -m.hw / 2 - l, m.top + y, -.5, l, h - 1, 1, pal); m.box(b, s * (m.hw / 2) if s > 0 else -m.hw / 2 - l // 2, m.top + y - 1, -.5, l // 2, 1, 1, pal)
def catears(m, pal="s", h=4, w=3, inner="p"):
    for s in (-1, 1): b = f"ucho{s}"; m.bone(b, "head", (s * (m.hw / 2 - 1.5), m.top + m.hh, 0), (0, 0, -s * -8), (0, 3, 2)); m.box(b, s * (m.hw / 2 - 1.5) - w / 2, m.top + m.hh - .5, -.5, w, h, 2, pal, {"north": [("_" * ((w - 1) // 2 - 0) + "." + "_" * (w // 2)) if j == 0 else ("." + inner * (w - 2) + ".") for j in range(h)], "south": [("_" * ((w - 1) // 2) + "." + "_" * (w // 2)) if j == 0 else "." * w for j in range(h)]})
def horns(m, segs, pal="n", x=3, y=None, z=0, spread=24):
    for s in (-1, 1):
        p, X, Y, Z = "head", s * x, m.top + (y if y is not None else m.hh - 1), z
        for i, (w, l, rx, rz) in enumerate(segs): b = f"roh{s}{i}"; m.bone(b, p, (X, Y, Z), (rx, 0, -s * rz * -1 if False else s * -rz)); m.box(b, X - w / 2, Y - .5, Z - w / 2, w, l + 1, w, pal); Y += l; p = b
def tail(m, segs, pal="s", tip=None, x=0, y=None, rz=0, n="ch"):
    p, Y, Z = "body", m.L + 1 if y is None else y, m.D0 / 2
    for i, (w, l, rx) in enumerate(segs): b = f"{n}{i}"; m.bone(b, p, (x, Y, Z), (rx, 0, rz if i == 0 else 0), (2, 0, 4)); m.box(b, x - w / 2, Y - .5, Z - w / 2, w, l + 1, w, tip if tip and i == len(segs) - 1 else pal); Y += l; p = b
def crown(m, pal="g", h=3, spikes=(4, 6, 4), gem="L"):
    w = m.hw + 1; y = m.top + m.hh - 1; m.box("head", -w / 2, y, -w / 2, w, 2, w, pal, {"north": ["." * (w // 2 - 1) + gem * (2 + w % 2) + "." * (w // 2 - 1)] * 2}); n = len(spikes)
    for i, l in enumerate(spikes): X = -w / 2 + (w - 2) * i / max(1, n - 1); [m.box("head", X, y + 2, z, 2, l if z < 0 else max(2, l - 1), 1, pal) for z in (-w / 2, w / 2 - 1)]
    [m.box("head", s * (w / 2 - .5) - .5, y + 2, -1, 1, h, 2, pal) for s in (-1, 1)]
def helm(m, pal="g", visor=None, crest=None):
    w = m.hw + 1; h = m.hh // 2 + 1; y = m.top + m.hh - h + 1; m.box("head", -w / 2, y, -w / 2, w, h, w, pal); m.box("head", -1, y - 3, -w / 2 - .5, 2, 4, 1, pal); [m.box("head", s * (w / 2 - .5) - .5, y - 3, -w / 2, 1, 3, w, pal) for s in (-1, 1)]; m.box("head", -w / 2, y - 3, w / 2 - 1, w, 3, 1, pal)
    if crest: m.box("head", -1, y + h, -w / 2, 2, 3, w + 1, crest)
def beard(m, l, pal="h", w=None, ring=None, parts=2):
    w = w or m.hw + 1; p, Y = "head", m.top + 3; h = l // parts
    for i in range(parts): b = f"brada{i}"; m.bone(b, p, (0, Y, -m.hw / 2), (-6 if i == 0 else 4, 0, 0), (2, 0, 0)); m.box(b, -w / 2, Y - h, -m.hw / 2 - 2, w, h, 3, pal); (m.box(b, -w / 2, Y - h, -m.hw / 2 - 2, w, 1, 3, ring, inf=.3) if ring else 0); Y -= h; p = b; w -= 2
def snout(m, w, h, l, pal="s", art=None, y=1): m.box("head", -w / 2, m.top + y, -m.hw / 2 - l, w, h, l, pal, {"north": art} if art else None)
def grip(m, hand="r", rot=(80, 0, 0)): x, y, z = getattr(m, "h" + hand); b = "zbran_" + hand; m.bone(b, "ruka_" + hand, (x, y, z), rot); return b, x, y
def pole(m, l, low=8, pal="w", hand="r", rot=(80, 0, 0)): b, x, y = grip(m, hand, rot); m.box(b, x - .5, y - low, -.5, 1, l, 1, pal, inf=.2); return b, x, y - low + l
def spear(m, l=34, pal="g", hand="r"): b, x, y = pole(m, l, 14, hand=hand, rot=(86, 0, 0)); m.box(b, x - 1.5, y, -.5, 3, 5, 1, pal); m.box(b, x - .5, y + 5, -.5, 1, 3, 1, pal); m.box(b, x - 2.5, y - 1, -.5, 5, 1, 1, pal)
def hammer(m, q=1): b, x, y = pole(m, 18 * q, 6 * q, rot=(12, 0, 0)); m.box(b, x - 4 * q, -0 + y - 20 * q, -2.5 * q, 8 * q, 5 * q, 5 * q, "k"); [m.box(b, x + s * 4 * q - q, y - 20.5 * q, -3 * q, 2 * q, 6 * q, 6 * q, "g") for s in (-1, 1)]
def axe(m, q=1): b, x, y = pole(m, int(24 * q), int(8 * q)); m.box(b, x - .5, y - 7 * q, -7 * q, 1, 7 * q, 6 * q, "n", inf=.1); m.box(b, x - .5, y - 9 * q, -9 * q, 1, 11 * q, 2, "n"); m.box(b, x - 1, y - 6 * q, -1.5, 2, 5 * q, 3, "b")
def sword(m, l=20, pal="n", w=3): b, x, y = grip(m); m.box(b, x - .5, y - 3, -.5, 1, 6, 1, "b", inf=.3); m.box(b, x - 1, y + 3, -3.5, 2, 1, 7, "g"); m.box(b, x - .5, y + 4, -w / 2, 1, l, w, pal, {"east": ["." * (w // 2) + "6" + "." * (w - w // 2 - 1)] * l, "west": ["." * (w // 2) + "6" + "." * (w - w // 2 - 1)] * l}); m.box(b, x - .5, y + 4 + l, -.5, 1, 2, 1, pal)
def wings(m, pal="s", tip="g", n=5, l=16, sweep=20):
    for s in (-1, 1):
        a = f"kridlo{s}"; m.bone(a, "hrud", (s * 2, m.top - 2, m.D0 / 2), (0, -s * sweep * -1 if False else s * sweep, 0), (0, 5, 0)); m.box(a, 2 if s > 0 else -2 - l, m.top - 3, m.D0 / 2, l, 3, 2, pal)
        for i in range(n): x = s * (3 + (i + .5) * (l - 1) / n); h = 9 + i * 2; b = f"pero{s}{i}"; m.bone(b, a, (x, m.top - 3, m.D0 / 2), (0, 0, s * i * 3), (0, 0, 1)); m.box(b, x - 2, m.top - 3 - h, m.D0 / 2 + .5 + i * .06, 4, h, 1, pal, both=["...."] * (h - 3) + [tip * 4] * 3)
def tri(m, l=36): b, x, y = pole(m, l, 14, "g", rot=(86, 0, 0)); m.box(b, x - 3.5, y, -.5, 7, 1, 1, "g"); [m.box(b, x + q * 3 - .5, y + 1, -.5, 1, 5 if q else 7, 1, "g") for q in (-1, 0, 1)]


# ---------------------------------------------------------------- tváre: E = svietiace oči, o = bielko, i = dúhovka, h = vlasy, m = ústa
def face(ey="..oi.io..", brow=".", mouth="mm", w=8, nose="2"):
    e = {"n": "oi....io", "E": ".E....E.", "EE": ".EE..EE."}.get(ey, ey); p = lambda q: q.center(w, ".")
    return [p(""), p(""), p({"h": "hhh..hhh", "k": "kk....kk"}.get(brow, "")), p(e), p(e if ey == "EE" and False else ""), p(nose * 2 if nose else ""), p(mouth), p("")]


def pal(nation, skin, hr, /, **k):
    c = N[nation]; d = {"s": skin, "h": hr, "c": c["stena"], "k": c["druha"], "g": c["doplnok"], "t": "4a4048", "b": "3a2a26", "n": "d8dce4", "w": "6a4a34", "o": "f4f0ea", "i": "3a4a78", "m": "8a4a44", "p": "e8a0a0", "E": c["ziar"], "L": c["ziar"], "r": c["strecha"], "F": c["ziar"]}; d.update(k); return d
def art(rows): return rows


def dwarf():
    F = face(brow="h", mouth="..", nose="4", w=10); base = dict(W=12, L=7, T=10, arm=5, hw=10, hh=8, face=F)
    P = pal("dwarf", "d09a78", "b8502c", c="7a4a34", k="3d4454"); m = body("dwarf_folk", P, **base); hair(m, top=2); beard(m, 10, ring="g"); belt(m); m.box("hrud", -5, 7, -4, 10, 9, 1, "b"); m.box("head", -1.5, m.top + 2, -7, 3, 3, 2, "s"); m.save(.8, 1.6, 24, 3, .22, 0)
    P = pal("dwarf", "c98f6c", "4a3226", c="59637a"); m = body("dwarf_guard", P, sleeve="k", **base); beard(m, 10, ring="g"); helm(m, "k"); horns(m, ((3, 3, 0, 60), (2, 4, 0, -45)), x=5, y=6); pads(m, "g"); belt(m, "b"); skirt(m, 4, "k", "g"); m.box("head", -1.5, m.top + 2, -7, 3, 3, 2, "s"); axe(m, 1); m.save(.85, 1.7, 40, 6, .22, 0)
    P = pal("dwarf", "c98f6c", "e6e0d4", c="8c3428", k="3d4454"); m = body("dwarf_king", P, sleeve="c", chest=[".." * 6, "gg........gg", ".gg......gg.", "..gg....gg..", "...ggLLgg...", ".....LL....."] + ["." * 12] * 4, **base); hair(m, top=2, back=8); beard(m, 14, ring="g", parts=3, w=12); crown(m, spikes=(3, 5, 7, 5, 3)); pads(m, "g", 3, 5); belt(m); skirt(m, 5, "c", "g"); cape(m, 15, "c", "g", 14); m.box("head", -1.5, m.top + 2, -7, 3, 3, 2, "s"); hammer(m, 1); m.save(.95, 1.75, 320, 14, .24, 1, 2.0)
def elf(n="elf", skin="f0d4b8", hr="ecd89c", eye="n", c="ece7dc", k="46589c", l="f0ece4"):
    base = dict(W=8, L=13, T=12, arm=3, hw=8, hh=8); d = n == "dusk"; F = face(eye, "h", "mm")
    m = body(n + "_folk", pal(n, skin, hr, c=k, t=c), F, sleeve="c", **base); hair(m, back=7); ears(m, 6, up=16); skirt(m, 10, "c", "g"); belt(m, "g", "L"); m.save(.6, 2.0, 24, 4, .27, 0)
    m = body(n + "_guard", pal(n, skin, hr, c=k if d else c, k=N[n]["druha"]), F, sleeve="k", sleeves=["...", "ggg"] if not d else None, chest=["g......g", ".g....g.", "..gLLg..", "...LL...", "...gg...", "...gg..."] + ["." * 8] * 6, **base); ears(m, 5, up=20); helm(m, "g" if not d else "k", crest="r" if not d else "g"); pads(m, "g" if not d else "k", 2, 3, spike="n" if d else None); skirt(m, 8, "k", "g"); belt(m); cape(m, 18, "r" if not d else "g", "g" if not d else "k"); (spear(m) if not d else (sword(m, 18, "g", 3))); m.save(.6, 2.1, 36, 6, .28, 0)
    m = body(n + "_king", pal(n, skin, hr if not d else "f0ecf4", c=l, k=N[n]["druha"], r="46589c" if not d else "1f2030"), face("EE" if d else eye, "h", "mm"), sleeve="c", sleeves=["...", "...", "ggg"], chest=["gg....gg", ".gg..gg.", "..gLLg..", "..gLLg..", "...gg...", "...gg..."] + ["." * 8] * 6, **base); hair(m, back=14, side=6); ears(m, 7, up=18); skirt(m, 12, "c", "g"); belt(m, "g", "L"); cape(m, 24, "r" if not d else "g", "g" if not d else "k", 12)
    if d: horns(m, ((2, 5, 10, 40), (2, 5, 0, -30), (1, 5, 0, -30)), "k", x=3); m.box("head", -5, m.top + 7, -5, 10, 1, 10, "g"); b, x, y = pole(m, 40, 16, "k", rot=(88, 0, 0)); [m.box(b, x - .5, y - 1 - abs(i - 3) * .0 - i * 1.1, -2 - i * 2, 1, 4 - i // 2, 3, "g") for i in range(6)]
    else: crown(m, spikes=(2, 5, 8, 5, 2), h=5); [(m.bone(f"paroh{s}", "head", (s * 4, m.top + 8, 0), (0, 0, -s * 30)), m.box(f"paroh{s}", s * 4 - .5, m.top + 8, -.5, 1, 9, 1, "g"), m.box(f"paroh{s}", s * 4 + (1 if s > 0 else -4), m.top + 12, -.5, 3, 1, 1, "g")) for s in (-1, 1)]; b, x, y = pole(m, 38, 15, "n", rot=(88, 0, 0)); m.box(b, x - 1.5, y, -1.5, 3, 4, 3, "L", {f: ["LLL"] * 4 for f in ("north", "south", "east", "west")}); [m.box(b, x + s * 2.5 - .5, y - 2, -.5, 1, 8, 1, "g") for s in (-1, 1)]
    m.save(.7, 2.1, 300, 12, .3, 1, 1.6)
def dusk(): elf("dusk", "8c86a4", "e8e4f0", ".E....E.", "343448", "54405c", "343448")
def hill():
    F = face(brow="h", mouth="mmmm", nose="4"); base = dict(W=9 // 1 + 1, L=7, T=8, arm=3, hw=8, hh=8, face=F, boot="s"); curls = lambda m: [m.box("head", x - 1.5, m.top + 7 - abs(x) % 2, z - 1.5, 3, 3, 3, "h") for x in (-3.5, 0, 3.5) for z in (-3, .5, 3.5)]
    m = body("hill_folk", pal("hill", "e4ac84", "7a4428", c="c4562c", t="5a6078"), sleeve="o", hand="s", **base); curls(m); belt(m); m.box("hrud", -4, 7, -3, 8, 7, 1, "o"); ears(m, 2, up=25); m.box("head", -7, m.top + 7, -7, 14, 1, 14, "g"); m.box("head", -4, m.top + 8, -4, 8, 3, 8, "g", both=["cccccccc", "........", "........"][::-1]); m.save(.6, 1.35, 18, 2, .25, 0)
    m = body("hill_guard", pal("hill", "e4ac84", "4a3020", c="8a5a34", k="b08838"), sleeve="o", **base); curls(m); belt(m); pads(m, "k", 1, 3); ears(m, 2, up=25); m.box("head", -5, m.top + 6, -5, 10, 4, 10, "n"); m.box("head", -6, m.top + 6, -6, 12, 1, 12, "n"); b, x, y = pole(m, 26, 10, rot=(86, 0, 0)); m.box(b, x - 2.5, y, -.5, 5, 1, 1, "n"); [m.box(b, x + q * 2 - .5, y + 1, -.5, 1, 5, 1, "n") for q in (-1, 0, 1)]; m.save(.6, 1.4, 30, 5, .26, 0)
    m = body("hill_king", pal("hill", "5a3a24", "5a3a24", c="6e3a2c", k="e07a28", E="ffe07a"), **{**base, "W": 12, "face": [""] * 0 or [".." * 5] * 8, "hw": 10, "hh": 9}, sleeve="c", chest=["g..........g", ".g........g.", "..g......g..", "...gg..gg...", ".....LL.....", ".....LL....."] + ["." * 12] * 2); J = ["..........", "..EE..EE..", ".EEE..EEE.", ".EE....EE.", "....EE....", ".E......E.", ".EEEEEEEE.", "..E.EE.E..", ".........."]
    m.box("head", -7, m.top - 1, -6.5, 14, 11, 13, "k", {"north": ["." * 14] + [".." + r + ".." for r in J] + ["." * 14]}, both=["..2...2...2...2"[:14]] * 11); m.box("head", -1, m.top + 10, -1, 3, 4, 3, "w"); m.box("head", 1, m.top + 13, -1, 4, 2, 2, "w"); belt(m); skirt(m, 6, "c", "g"); cape(m, 14, "w", "g", 14, ["." * 14] * 11 + ["._.._..__.._._"[:14]] * 3); pads(m, "g", 2, 4); b, x, y = pole(m, 34, 12, rot=(86, 0, 0)); [m.box(b, x - .5, y - 1 - i, -3 - i * 2, 1, 3, 3, "n") for i in range(5)]; m.save(.9, 1.7, 260, 12, .28, 1, 1.9)
def drake():
    F = ["........", "k.k..k.k", "kk....kk", ".E....E.", "........", "........", "........", "........"]; base = dict(W=10, L=11, T=12, arm=4, hw=8, hh=7, face=F, legs="s", boot="k", hand="s"); jaw = lambda m: (snout(m, 6, 3, 6, "s", ["......", ".b..b.", "......"], 1), m.bone("celust", "head", (0, m.top + 1, -3), (6, 0, 0), (3, 0, 0)), m.box("celust", -2.5, m.top - .5, -9, 5, 1, 6, "o"), tail(m, ((5, 7, -125), (4, 7, 15), (3, 7, 15), (2, 6, 15)), "s"))
    m = body("drake_folk", pal("drake", "a8482e", "a8482e", c="5b4a48"), **base); jaw(m); horns(m, ((2, 3, -50, 15), (1, 3, -10, 0)), "n", x=2.5); skirt(m, 7, "c", "g"); belt(m); m.save(.7, 2.0, 30, 5, .25, 0)
    m = body("drake_guard", pal("drake", "7c2c2c", "7c2c2c", c="3b3338"), sleeve="s", chest=["gggggggggg", ".g......g.", "..g.LL.g..", "..g.LL.g..", "...gggg..."] + ["." * 10] * 7, **base); jaw(m); horns(m, ((3, 4, -45, 20), (2, 4, -20, -5), (1, 4, 25, 0)), "n", x=2.5); pads(m, "g", 2, 4, "n"); skirt(m, 8, "k", "g"); belt(m); axe(m, 1.4); m.save(.75, 2.1, 50, 8, .25, 0)
    m = body("drake_king", pal("drake", "3b3338", "3b3338", c="7c2c2c", k="a4342c"), sleeve="s", chest=["gggggggggg", "gg..LL..gg", ".gg.LL.gg.", "..gLLLLg..", "...gLLg...", "....gg...."] + ["." * 10] * 6, **{**base, "W": 12, "arm": 5, "hw": 8}); jaw(m); horns(m, ((3, 5, -40, 25), (3, 5, -20, -5), (2, 5, 20, -5), (1, 4, 25, 0)), "g", x=2.5); pads(m, "g", 3, 5, "g"); skirt(m, 9, "c", "g"); belt(m)
    for s in (-1, 1):
        a = f"kridlo{s}"; m.bone(a, "hrud", (s * 3, m.top - 2, 3), (10, s * 28, -s * 24), (0, 6, 3)); m.box(a, 3 if s > 0 else -25, m.top - 3, 3, 22, 2, 2, "s"); rows = [("." * max(0, 21 - j * 2 // 3 - (3 if j % 5 > 2 else 0))).ljust(21, "_") for j in range(18)]; m.box(a, 3 if s > 0 else -24, m.top - 21, 3.8, 21, 18, 1, "c", {"north": rows if s < 0 else [r[::-1] for r in rows], "south": [r[::-1] for r in rows] if s < 0 else rows, "east": ["_"] * 18, "west": ["_"] * 18, "down": ["_" * 21], "up": ["_" * 21]}); [m.box(a, s * q - .5, m.top - 3 - h, 3.4, 1, h, 1, "s") for q, h in ((9, 14), (16, 10), (23, 5))]
    sword(m, 26, "E", 4); m.save(.95, 2.1, 380, 16, .26, 1, 1.9)
def orc():
    F = ["..........", "..........", "hhhh..hhhh", ".oi....io.", "..........", "...2..2...", ".mmmmmmmm.", ".........."]; base = dict(W=14, L=10, T=13, arm=6, hw=10, hh=8, face=F, hand="s", sleeve="s"); tusk = lambda m: (m.box("head", -5, m.top, -6.5, 10, 3, 3, "s"), [m.box("head", s * 3.5 - .5, m.top + 2, -7, 1, 3, 1, "n") for s in (-1, 1)], ears(m, 3, up=12))
    m = body("orc_folk", pal("orc", "a86a4c", "3a2a24", c="8b573a", t="6a4432"), **base); tusk(m); m.box("head", -1.5, m.top + 8, -1, 3, 3, 3, "h"); m.bone("cop", "head", (0, m.top + 10, 1), (-30, 0, 0), (4, 0, 0)); m.box("cop", -1, m.top + 2, 5, 2, 9, 2, "h"); belt(m, "b", "n"); skirt(m, 6, "c", "n"); m.save(.95, 1.95, 40, 6, .23, 0)
    m = body("orc_guard", pal("orc", "96584a", "3a2a24", c="6c4a3a", k="8b573a", n="e8dcc0"), chest=["." * 14, ".nnnnnnnnnnnn.", "......nn......", ".nnnnnnnnnnnn.", "......nn......", "..nnnnnnnnnn..", "......nn......"] + ["." * 14] * 6, **base); tusk(m); m.box("head", -5.5, m.top + 4, -5.5, 11, 5, 11, "n", {"north": ["...........", "...........", ".bbb...bbb.", ".bbb...bbb.", "....b.b...."]}); pads(m, "n", 2, 4, "n"); belt(m); skirt(m, 7, "k", "n"); axe(m, 1.3); m.save(1, 2.0, 60, 9, .23, 0)
    m = body("orc_king", pal("orc", "8a4a3c", "2a2020", c="6c3a30", k="5a3a2c", n="efe4c8", E="ff5a30"), chest=["." * 14, "..nnn....nnn..", "...nnn..nnn...", "....ggLLgg....", "....ggLLgg....", "......gg......"] + ["." * 14] * 7, **{**base, "face": [r.replace("oi", "EE").replace("io", "EE") for r in F]}); tusk(m); m.box("head", -5.5, m.top + 5, -5.5, 11, 4, 11, "n", {"north": ["...........", "..b.....b..", ".bbb...bbb.", "..........."]}); horns(m, ((4, 5, 0, 70), (3, 6, 0, -45), (2, 6, 0, -25)), "n", x=5, y=6); pads(m, "k", 4, 6, "n"); belt(m, "g", "L"); skirt(m, 8, "k", "n"); cape(m, 22, "h", "n", 18, ["." * 18] * 18 + ["_..__.._...__..__."] * 4); axe(m, 2); m.save(1.05, 2.05, 420, 18, .24, 1, 2.1)
def goblin():
    F = ["..........", "..........", "..........", ".oi....io.", "..........", "..........", "..mmmmmm..", "...o..o..."]; base = dict(W=8, L=6, T=8, arm=3, hw=10, hh=8, face=F, hand="s"); hd = lambda m: (m.box("head", -1, m.top + 2, -8, 2, 2, 3, "s"), ears(m, 8, up=8, y=3, h=4))
    gog = lambda m: (m.box("head", -5.5, m.top + 6, -5.5, 11, 1, 11, "b"), [m.box("head", s * 2.5 - 1.5, m.top + 5.5, -6.5, 3, 3, 2, "g", {"north": ["...", ".L.", "..."]}) for s in (-1, 1)])
    m = body("goblin_folk", pal("goblin", "c8a850", "4a3a20", c="7a4a30"), **base); hd(m); gog(m); belt(m); m.box("hrud", -4, 7, 2, 8, 8, 5, "k"); m.box("hrud", 1, 15, 3, 2, 6, 2, "g"); m.save(.55, 1.3, 16, 3, .3, 0)
    m = body("goblin_guard", pal("goblin", "b89a48", "4a3a20", c="7d6f78", k="a5542c"), **base); hd(m); m.box("head", -5.5, m.top + 5, -5.5, 11, 4, 11, "c", {"north": ["...........", ".5.5.5.5.5.", "...........", "..........."]}); m.box("head", -1, m.top + 9, -1, 2, 3, 2, "g"); pads(m, "g", 2, 3); belt(m); b, x, y = grip(m, "r", (75, 0, 0)); m.box(b, x - 1, y - 5, -1.5, 3, 12, 3, "k"); m.box(b, x - 1.5, y + 7, -2, 4, 4, 4, "g"); m.box(b, x - .5, y + 10, -1, 2, 2, 2, "L"); m.save(.6, 1.35, 26, 5, .3, 0)
    # kráľ sedí v kráčajúcom stroji
    m = M("goblin_king", pal("goblin", "c8a850", "4a3a20", c="95835e", k="a5542c")); 
    for n, s in (("r", -1), ("l", 1)): m.bone("noha_" + n, None, (s * 7, 15, 0)); b = "noha_" + n; m.box(b, s * 7 - 2, 8, -2, 4, 8, 4, "k"); m.box(b, s * 7 - 3, 2, -3, 6, 7, 6, "g"); m.box(b, s * 7 - 4, 0, -6, 8, 3, 12, "c")
    m.bone("body", None, (0, 15, 0)); m.bone("hrud", "body", (0, 15, 0)); T = ["." * 20, ".5................5.", "...LLLL......LLLL...", "..LLLLLL....LLLLLL..", "..LLLLLL....LLLLLL..", "...LLLL......LLLL...", "." * 20, "..gggggggggggggggg..", "..g.b.b.b.b.b.b.bg..", "..gggggggggggggggg..", ".5................5.", "." * 20]
    m.box("hrud", -10, 15, -8, 20, 12, 16, "c", {"north": T}); m.box("hrud", -11, 26, -9, 22, 2, 18, "g"); m.box("hrud", -9, 28, 3, 18, 8, 4, "k"); [(m.box("hrud", s * 7 - 1.5, 28, 7, 3, 14, 3, "r"), m.box("hrud", s * 7 - 2, 41, 6.5, 4, 2, 4, "g")) for s in (-1, 1)]
    m.top, m.hw, m.hh, m.W, m.D0, m.L = 34, 10, 8, 8, 4, 28; m.box("hrud", -4, 28, -2, 8, 7, 4, "r"); m.bone("head", "hrud", (0, 34, 0)); m.box("head", -5, 34, -5, 10, 8, 10, "s", {"north": F}); hd(m); crown(m, spikes=(3, 5, 3))
    for n, s in (("r", -1), ("l", 1)): m.bone("ruka_" + n, "hrud", (s * 12, 24, 0), (0, 0, 0)); b = "ruka_" + n; m.box(b, s * 13 - 3.5, 20, -4, 7, 7, 8, "g"); m.box(b, s * 13 - 2, 11, -2, 4, 10, 4, "k"); m.box(b, s * 13 - 4, 5, -4, 8, 7, 8, "c"); [m.box(b, s * 13 + q * 2.6 - 1, 1, -4 + (q == 0) * 6, 2, 5, 2, "g") for q in (-1, 0, 1)]
    m.save(1.3, 2.6, 340, 15, .25, 1, 1.6)
def sea():
    F = face("oi....io", ".", "mm", nose=None); base = dict(W=8, L=12, T=12, arm=4, hw=8, hh=8, face=F, hand="s", sleeve="s", legs="k", boot="k")
    fin = lambda m, c="h": ([(m.bone(f"pl{s}", "head", (s * 4, m.top + 4, 0), (0, s * 30, 0), (0, 4, 0)), m.box(f"pl{s}", 4 if s > 0 else -8, m.top + 1, 0, 4, 6, 1, c, {f: r for f, r in (("north", ["__..", "_...", "....", "....", "_...", "__.."] if s < 0 else ["..__", "..._", "....", "....", "..._", "..__"]), ("south", ["..__", "..._", "....", "....", "..._", "..__"] if s < 0 else ["__..", "_...", "....", "....", "_...", "__.."]))})) for s in (-1, 1)], m.box("head", -.5, m.top + 6, -4, 1, 5, 9, c, both=None))
    m = body("sea_folk", pal("sea", "7cc4cc", "f0887c", c="f3e4dc", k="3a86ac"), **base); fin(m); skirt(m, 9, "k", "g"); belt(m, "c", "L"); m.save(.6, 1.95, 24, 4, .26, 0)
    m = body("sea_guard", pal("sea", "5cb0c0", "f0887c", c="f3e4dc", k="3a86ac"), chest=["cccccccc", "c.c..c.c", "c.c..c.c", ".c.cc.c.", "..cccc..", "...LL..."] + ["." * 8] * 6, **base); fin(m); helm(m, "c"); pads(m, "c", 2, 4); skirt(m, 8, "k", "c"); belt(m, "c", "L"); tri(m); m.save(.6, 2.0, 38, 6, .26, 0)
    m = body("sea_king", pal("sea", "4aa0b4", "f0887c", c="f3e4dc", k="2c6c98"), chest=["gg....gg", ".g.LL.g.", "..gLLg..", "...gg...", "...gg..."] + ["." * 8] * 7, **{**base, "W": 10, "arm": 5}); fin(m); beard(m, 12, "h", 9, parts=3); crown(m, spikes=(5, 8, 5), h=6); pads(m, "c", 3, 5, "h"); skirt(m, 12, "k", "g"); belt(m, "g", "L"); cape(m, 24, "h", "c", 14); [(m.bone(f"kor{s}", "head", (s * 4, m.top + 8, 1), (0, 0, -s * 25)), m.box(f"kor{s}", s * 4 - 1, m.top + 8, 0, 2, 9, 2, "h"), m.box(f"kor{s}", s * 4 + (1 if s > 0 else -5), m.top + 12, 0, 4, 2, 2, "h")) for s in (-1, 1)]; tri(m, 40); m.save(.8, 2.1, 320, 13, .27, 1, 1.9)
def giant():
    F = ["..........", "..........", "hhhh..hhhh", ".EE....EE.", "....44....", "....44....", "..........", ".........."]; base = dict(W=14, L=11, T=14, arm=6, hw=10, hh=9, face=F, hand="s")
    m = body("giant_folk", pal("giant", "a8c4dc", "eef6ff", c="6a5648", k="8a7460", t="5a4c44"), sleeve="s", **base); hair(m, back=6); beard(m, 10); belt(m); m.box("hrud", -7.5, m.top - 4, -4, 15, 5, 8, "o"); skirt(m, 7, "c", "o"); m.save(1, 2.15, 60, 8, .22, 0, 1.6)
    m = body("giant_guard", pal("giant", "98b8d4", "eef6ff", c="64748c", k="4a586c", g="a4cbe8"), sleeve="k", chest=["." * 14, "..gg......gg..", "...gg....gg...", "....ggLLgg....", ".....gLLg....."] + ["." * 14] * 9, **base); beard(m, 10); helm(m, "k", crest="g"); horns(m, ((3, 4, 0, 60), (2, 5, 0, -50)), "g", x=5, y=6); pads(m, "g", 3, 5, "g"); belt(m, "b"); skirt(m, 7, "k", "g"); axe(m, 1.6); m.save(1.05, 2.2, 90, 12, .22, 0, 1.7)
    m = body("giant_king", pal("giant", "88aed0", "f4faff", c="4a6a94", k="3a4e70", g="cfe8fa"), sleeve="k", chest=["g............g", ".gg........gg.", "..gg......gg..", "...gg.LL.gg...", "....ggLLgg....", ".....gLLg....."] + ["." * 14] * 8, **base); hair(m, back=12); beard(m, 15, parts=3, w=12); crown(m, "g", 6, (6, 8, 11, 8, 6)); pads(m, "g", 4, 6, "g"); belt(m, "g", "L"); skirt(m, 9, "c", "g"); cape(m, 24, "o", "g", 18); sword(m, 30, "g", 5); m.save(1.1, 2.3, 480, 20, .23, 1, 2.8)
def bird():
    F = ["........", "........", "........", "kE....Ek", "........", "........", "........", "........"]; base = dict(W=8, L=11, T=11, arm=3, hw=7 + 1, hh=8, face=F, hand="g", boot="g", legs="s", sleeve="s"); bk = lambda m: (m.box("head", -1.5, m.top + 1, -8, 3, 3, 4, "g"), m.box("head", -1, m.top, -7, 2, 1, 3, "g"), [m.box("head", -1, m.top + 7 + i, -1 + i * 3, 2, 3, 3, "h") for i in range(3)])
    m = body("bird_folk", pal("bird", "f5f3f6", "e88a8c", c="96bfe6", E="3a3a58"), **base); bk(m); wings(m, "s", "k", 4, 13); skirt(m, 6, "c", "g"); m.save(.65, 1.9, 20, 4, .3, 0)
    m = body("bird_guard", pal("bird", "f5f3f6", "e88a8c", c="96bfe6", k="5a86c0", E="fff2b0"), chest=["gg....gg", "ggg..ggg", ".gggggg.", "..gLLg..", "...gg..."] + ["." * 8] * 6, **base); bk(m); m.box("head", -4.5, m.top + 5, -4.5, 9, 3, 9, "g"); wings(m, "s", "g", 5, 16); pads(m, "g", 1, 3); skirt(m, 7, "k", "g"); belt(m, "g", "L"); spear(m, 36); m.save(.65, 2.0, 34, 6, .32, 0)
    m = body("bird_king", pal("bird", "fbf8fa", "efc048", c="f5f3f6", k="e88a8c", E="fff2b0"), chest=["gg....gg", "ggg..ggg", ".ggLLgg.", "..gLLg..", "...gg..."] + ["." * 8] * 6, **base); bk(m); wings(m, "s", "g", 8, 26, 14); pads(m, "g", 2, 4); skirt(m, 10, "c", "g"); belt(m, "g", "L"); m.bone("ziara", "head", (0, m.top + 8, 6), (0, 0, 0), (0, 0, 8)); [m.box("ziara", 9 * math.cos(i * math.pi / 6) - 1, m.top + 8 + 9 * math.sin(i * math.pi / 6) - 1, 6, 2 if i % 3 else 3, 2 if i % 3 else 3, 1, "L" if i % 3 == 0 else "g") for i in range(12)]; spear(m, 40); m.save(.75, 2.1, 280, 12, .34, 1, 1.8)
def fox():
    F = ["........", "........", "........", ".E....E.", "oo....oo", "oo....oo", "oo....oo", "oooooooo"]; base = dict(W=8, L=11, T=11, arm=3, hw=8, hh=8, face=F, hand="s", sleeve="c"); hd = lambda m: (snout(m, 4, 3, 4, "o", [".bb.", "....", "...."], 0), m.box("head", -2, m.top + 3, -7, 4, 1, 3, "s"), catears(m, "s", 5, 4, "b"))
    ob = ["k.o..o.k", "kk.oo.kk", ".kk..kk.", "..kkkk..", "...kk..."]
    m = body("fox_folk", pal("fox", "d8682c", "38333c", c="5a7aa0", k="38507a", E="4a2a10"), chest=ob + ["." * 8] * 6, **base); hd(m); tail(m, ((4, 5, -110), (6, 7, 20), (4, 4, 10)), "s", "o"); skirt(m, 8, "c", "k"); belt(m, "k", "o"); m.save(.6, 1.85, 20, 4, .31, 0)
    m = body("fox_guard", pal("fox", "d8682c", "38333c", c="38333c", k="ab2e2c"), chest=ob + ["." * 8] * 6, **base); hd(m); tail(m, ((4, 5, -110), (6, 7, 20), (4, 4, 10)), "s", "o"); pads(m, "k", 3, 5); skirt(m, 7, "k", "g"); belt(m, "g", "L"); m.box("head", -6, m.top + 7, -6, 12, 1, 12, "k"); m.box("head", -4, m.top + 8, -4, 8, 2, 8, "k"); m.box("head", -1, m.top + 9, -5, 2, 3, 1, "g"); sword(m, 22, "n", 2); m.save(.6, 2.0, 34, 7, .33, 0)
    m = body("fox_king", pal("fox", "f6f0ea", "38333c", c="ab2e2c", k="f1e4c8", o="ffffff", E="ff8a30"), chest=ob + ["." * 8] * 6, **base); hd(m); [tail(m, ((3, 7, -70 - abs(i - 4) * 8), (5, 9, 14), (6, 8, 14), (4, 5, 10)), "s", "g", (i - 4) * .5, m.L + 2, (i - 4) * 17, f"t{i}_") for i in range(9)]; skirt(m, 11, "c", "g"); belt(m, "g", "L"); m.box("head", -4.5, m.top + 7, -4.5, 9, 1, 9, "g"); [m.box("head", x, m.top + 8, -4.5, 1, h, 1, "g") for x, h in ((-2.5, 2), (-.5, 4), (1.5, 2))]; pads(m, "g", 2, 3); b, x, y = grip(m, "r", (80, 0, 0)); [m.box(b, x - .5, y + 1 + i, -7 + abs(i - 3), 1, 1, 14 - 2 * abs(i - 3), "c" if i % 3 else "g") for i in range(8)]; m.save(.7, 2.0, 300, 13, .34, 1, 1.8)
def dune():
    F = ["........", "..2..2..", "........", "bE....Eb", "........", "........", "........", "........"]; base = dict(W=8, L=12, T=12, arm=3, hw=8, hh=7, face=F, hand="s"); hd = lambda m: (snout(m, 4, 2, 2, "o", [".pp.", "...."], 1), catears(m, "s", 5, 3, "p"), tail(m, ((2, 7, -140), (2, 7, 20), (2, 7, 40)), "s"))
    m = body("dune_folk", pal("dune", "b88c64", "4a3020", c="f5ece0", k="28a4b2", E="3a5a28"), **base); hd(m); skirt(m, 10, "c", "k"); belt(m, "k", "g"); m.save(.6, 1.9, 22, 4, .3, 0)
    m = body("dune_guard", pal("dune", "4a4048", "2a2428", c="28a4b2", k="1f7a8a", g="e4b23c"), sleeve="s", chest=["gggggggg", "gkgkgkgk", ".gggggg.", "..gLLg.."] + ["." * 8] * 8, **base); hd(m); pads(m, "g", 1, 3); skirt(m, 9, "o", "g"); belt(m, "g", "L"); spear(m, 36); m.save(.6, 2.0, 36, 7, .31, 0)
    m = body("dune_king", pal("dune", "3c3640", "2a2428", c="f5ece0", k="1f94a6", g="e4b23c"), sleeve="s", sleeves=["...", "ggg", "...", "...", "...", "...", "ggg"], chest=["gggggggg", "gkgkgkgk", "gggggggg", ".gkLLkg.", "..gLLg.."] + ["." * 8] * 7, **base); hd(m); S = ["ggkk" * 3] * 12; m.box("head", -4.5, m.top + 5, -4.5, 9, 3, 9, "g"); [m.box("head", s * 5 - 1, m.top - 5, -2, 2, 12, 5, "g", both=[("ggggg" if j % 2 else "kkkkk") for j in range(12)]) for s in (-1, 1)]; m.box("head", -5, m.top - 6, 3, 10, 13, 2, "g", both=[("g" * 10 if j % 2 else "k" * 10) for j in range(13)]); m.box("head", -.5, m.top + 6, -6, 1, 4, 2, "k"); pads(m, "g", 2, 3); skirt(m, 12, "c", "g"); belt(m, "g", "L"); cape(m, 24, "k", "g", 12); b, x, y = pole(m, 40, 16, "g", rot=(88, 0, 0)); [m.box(b, x - .5, y + 5 + 5 * math.sin(i * math.pi / 5) - 1, 5 * math.cos(i * math.pi / 5) - 1, 1, 2, 2, "k" if i % 2 else "g") for i in range(10)]; m.box(b, x - 1, y + 3.5, -1.5, 2, 3, 3, "L"); m.save(.7, 2.0, 300, 13, .32, 1, 1.9)


NAMES = {"dwarf": ("Trpaslík", "Strážca hory", "Podhorský kráľ", "Dwarf", "Mountain Guard", "King Under the Peaks"), "elf": ("Elf", "Strážca lesa", "Strieborný kráľ", "Elf", "Forest Guard", "The Silver King"), "dusk": ("Temný elf", "Nočná čepeľ", "Kráľovná súmraku", "Dusk Elf", "Night Blade", "The Dusk Queen"),
         "hill": ("Polovičník", "Poľný strážca", "Pán žatvy", "Hillfolk", "Field Warden", "Lord of the Harvest"), "drake": ("Drakorodý", "Šupinatá garda", "Popolavý cisár", "Drakeborn", "Scale Guard", "The Ashen Emperor"), "orc": ("Ork", "Kostený bojovník", "Kráľ kostí", "Orc", "Bone Warrior", "The Bone King"),
         "goblin": ("Goblin", "Šrotový strelec", "Šrotový barón", "Goblin", "Scrap Gunner", "The Scrap Baron"), "sea": ("Morský človek", "Perlová stráž", "Vládca prílivu", "Tidefolk", "Pearl Guard", "Lord of Tides"), "giant": ("Obor", "Ľadový strážca", "Zamrznutý kráľ", "Giant", "Frost Guard", "The Frozen King"),
         "bird": ("Vtáčí človek", "Nebeská garda", "Slnečný vládca", "Skyfolk", "Sky Guard", "The Sun Regent"), "fox": ("Líščí človek", "Karmínový meč", "Deväťchvostá", "Foxkin", "Crimson Blade", "The Nine-Tailed"), "dune": ("Mačací človek", "Strážca chrámu", "Sklenený faraón", "Dunefolk", "Temple Guard", "The Glass Pharaoh")}


def main():
    for p in ("textures/entity", "geckolib"): shutil.rmtree(A / p, ignore_errors=True)
    for n in N: globals()[n]()
    (D / "postavy.txt").write_text("\n".join(LIST) + "\n")
    for l, o in (("sk_sk", 0), ("en_us", 3)):
        f = A / f"lang/{l}.json"; t = json.loads(f.read_text())
        for n, v in NAMES.items():
            for i, k in enumerate(("folk", "guard", "king")): t[f"entity.realms_world.{n}_{k}"] = v[o + i]
        t["realms_world.go.none"] = ("Toto miesto v okolí nie je.", "No such place nearby.")[o // 3]; t["realms_world.go.done"] = ("Si na mieste (%s, %s).", "You have arrived (%s, %s).")[o // 3]
        for n in N: t[f"biome.realms_world.{n}"] = {"dwarf": ("Medené hory", "Copper Mountains"), "elf": ("Strieborný les", "Silver Forest"), "dusk": ("Súmračný les", "Dusk Forest"), "hill": ("Zlaté kopce", "Golden Hills"), "drake": ("Sopečný kraj", "Ember Lands"), "orc": ("Kostená step", "Bone Steppe"), "goblin": ("Šrotové močiare", "Scrap Marsh"), "sea": ("Perlový záliv", "Pearl Bay"), "giant": ("Modrý ľadovec", "Blue Glacier"), "bird": ("Lietajúce ostrovy", "Floating Isles"), "fox": ("Karmínové sady", "Crimson Orchards"), "dune": ("Sklenená púšť", "Glass Desert")}[n][o // 3]
        f.write_text(json.dumps(t, ensure_ascii=False, separators=(",", ":")) + "\n")
    print(len(LIST), "postáv")


if __name__ == "__main__": main()
