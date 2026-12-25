#!/usr/bin/env python3
"""Vtáky osady: holub na námestí a hus pri statku. Kostra, textúry, pohyby pre GeckoLib a dva vypočítané zvuky.

Model má dvojnásobnú hustotu, v hre sa kreslí v polovici (client/BirdRenderer). Zobák k −z, y hore, zem v nule.
Krídlo má dve podoby: zložené (fold) a rozprestreté (open); pohyb vždy ukáže len jednu z nich.
Spustenie: python3 tools/art/civ/vtaky.py (treba Pillow; zvuky numpy a ffmpeg, bez nich ostanú pôvodné)."""
import json
import math
import random
import subprocess
from pathlib import Path

from PIL import Image

RES = Path(__file__).resolve().parents[3] / "civilization/src/main/resources/assets/realms_civilization"
SIZE = 128

# rozmery druhu: trup (šírka, výška, dĺžka), výška nôh, krk (hrúbka, dĺžka), hlava, zobák, rozpätie krídla
KINDS = {
    "pigeon": dict(body=(7, 6, 10), leg=4, neck=(4, 4), head=(4, 4, 4), beak=(1, 1, 2), wing=(8, 8), tail=6, lean=16),
    "goose": dict(body=(9, 8, 15), leg=6, neck=(4, 11), head=(4, 4, 6), beak=(3, 2, 4), wing=(12, 10), tail=4, lean=8),
}
# farby: chrbát, brucho, krk, letky, koniec letiek, zobák, noha, oko
SKINS = {
    "pigeon_grey": ((124, 134, 150), (156, 164, 176), (72, 96, 104), (92, 100, 116), (44, 48, 60), (70, 62, 66), (196, 92, 84), (226, 120, 44)),
    "pigeon_white": ((226, 226, 222), (242, 240, 234), (214, 212, 214), (206, 208, 212), (170, 174, 184), (206, 170, 150), (206, 104, 96), (52, 34, 30)),
    "pigeon_brown": ((150, 112, 88), (196, 164, 138), (120, 80, 72), (124, 90, 70), (74, 54, 48), (84, 68, 62), (192, 92, 80), (214, 128, 48)),
    "goose_white": ((238, 236, 228), (248, 246, 240), (240, 238, 232), (222, 222, 218), (196, 198, 200), (232, 142, 42), (228, 134, 44), (44, 74, 104)),
    "goose_grey": ((128, 118, 108), (206, 200, 190), (112, 98, 88), (100, 92, 86), (62, 56, 54), (226, 140, 70), (220, 132, 82), (54, 38, 30)),
}


class Model:
    def __init__(self):
        self.bones, self.faces, self.x, self.y, self.row = [], [], 0, 0, 0

    def bone(self, name, parent, pivot, rotation=None):
        b = {"name": name, "pivot": list(pivot)}
        if parent: b["parent"] = parent
        if rotation: b["rotation"] = list(rotation)
        b["cubes"] = []
        self.bones.append(b)
        return b

    def cube(self, bone, mat, x, y, z, w, h, d):
        """Kváder so stenami vlastnej textúry; mat = čo na nej je."""
        uv = {}
        for side, (a, b) in {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}.items():
            if not a or not b: continue
            if self.x + a > SIZE: self.x, self.y, self.row = 0, self.y + self.row, 0
            u, v = self.x, self.y
            assert v + b <= SIZE, "textúra je plná"
            self.x, self.row = self.x + a, max(self.row, b)
            uv[side] = {"uv": [u, v], "uv_size": [a, b]}
            self.faces.append((u, v, a, b, side, mat, (w, h, d)))
        bone["cubes"].append({"origin": [x, y, z], "size": [w, h, d], "uv": uv})


def build(k):
    m, (bw, bh, bl) = Model(), k["body"]
    leg, (nw, nl), (hw, hh, hl), (kw, kh, kl) = k["leg"], k["neck"], k["head"], k["beak"]
    mid = leg + bh / 2
    body = m.bone("body", None, (0, leg + 1, 1))
    trunk = m.bone("trunk", "body", (0, mid, 0), (-k["lean"], 0, 0))
    m.cube(trunk, "back", -bw / 2, leg, -bl / 2, bw, bh, bl - 2)
    m.cube(trunk, "back", -(bw - 2) / 2, leg + 1, bl / 2 - 2, bw - 2, bh - 2, 2)
    m.cube(trunk, "breast", -(bw - 2) / 2, leg + 1, -bl / 2 - 2, bw - 2, bh - 2, 2)
    m.cube(trunk, "belly", -(bw - 2) / 2, leg - 1, -bl / 2 + 1, bw - 2, 1, bl - 4)
    m.cube(trunk, "back", -(bw - 2) / 2, leg + bh, -bl / 2 + 2, bw - 2, 1, bl - 5)
    tail = m.bone("tail", "trunk", (0, mid + 1, bl / 2), (10, 0, 0))
    m.cube(tail, "tail", -(bw - 3) / 2, mid + 1, bl / 2 - 1, bw - 3, 1, k["tail"] + 1)
    m.cube(tail, "tail", -(bw - 1) / 2, mid + .2, bl / 2 + 1, bw - 1, 1, k["tail"] - 2)
    # krk v dvoch dieloch, aby sa vedel ohnúť k zemi
    ny, nz, half = leg + bh - 1, -bl / 2 + 1, nl // 2
    n1 = m.bone("neck", "body", (0, ny, nz), (6, 0, 0))
    m.cube(n1, "neck", -nw / 2 - .5, ny - 2, nz - nw / 2 - .5, nw + 1, half + 3, nw + 1)
    n2 = m.bone("throat", "neck", (0, ny + half, nz))
    m.cube(n2, "neck", -nw / 2, ny + half, nz - nw / 2, nw, nl - half + 1, nw)
    hy = ny + nl
    head = m.bone("head", "throat", (0, hy, nz))
    m.cube(head, "head", -hw / 2, hy, nz - hl + 2, hw, hh, hl)
    m.cube(head, "beak", -kw / 2, hy + (1 if kh == 1 else .5), nz - hl + 2 - kl, kw, kh, kl)
    if kh == 1: m.cube(head, "cere", -1, hy + 2, nz - hl + 1, 2, 1, 1)
    for s, side in ((1, "l"), (-1, "r")):
        sx, sy, sz = s * bw / 2, leg + bh - 1, -bl / 2 + 2
        fold = m.bone("fold_" + side, "trunk", (sx, sy, sz), (0, s * 3, 0))
        x = sx if s > 0 else sx - 1
        m.cube(fold, "cover", x, sy - bh + 3, sz - 1, 1, bh - 2, bl - 4)
        m.cube(fold, "flight", x + s * .3, sy - bh + 4, sz + bl - 6, 1, bh - 4, 6)
        inner, outer = k["wing"]
        root = m.bone("open_" + side, "body", (sx, sy, sz))
        x = sx if s > 0 else sx - inner
        m.cube(root, "cover", x, sy - .5, sz - 2, inner, 1, 5)
        m.cube(root, "flight", x, sy - .8, sz + 2, inner, 1, 5)
        tip = m.bone("tip_" + side, "open_" + side, (sx + s * inner, sy, sz))
        for i in range(4):                                # štyri prsty letiek, každý kratší
            wide = outer - i * 2
            m.cube(tip, "flight" if i else "cover", sx + s * inner if s > 0 else sx - inner - wide, sy - .4 - i * .15, sz - 2 + i * 2, wide, 1, 2)
        lx = s * (bw / 2 - 2)
        thigh = m.bone("leg_" + side, "body", (lx, leg, 1))
        m.cube(thigh, "leg", lx - .5, 0, .5, 1, leg, 1)
        foot = m.bone("foot_" + side, "leg_" + side, (lx, 1, 1))
        toe = 2 if k["leg"] < 6 else 3                    # hus má medzi prstami blanu
        m.cube(foot, "leg", lx - toe / 2, 0, -1.5, toe, 1, 3)
        m.cube(foot, "leg", lx - .5, 0, 1.5, 1, 1, 1)
    return m


def paint(m, name):
    back, belly, neck, flight, end, beak, leg, eye = SKINS[name]
    pigeon, rng, im = name.startswith("pigeon"), random.Random(name), Image.new("RGBA", (SIZE, SIZE))
    mix = lambda a, b, t: tuple(p + (q - p) * t for p, q in zip(a, b))
    for u, v, a, b, side, mat, (w, h, d) in m.faces:
        for y in range(b):
            for x in range(a):
                shade = {"up": 1.06, "down": .82, "south": .94}.get(side, 1.0)
                if mat in ("back", "breast", "belly"):
                    low = 1 if side == "down" or mat == "belly" else y / max(1, b - 1) if side not in ("up",) else 0
                    c = mix(back, belly, min(1, low * 1.1) if mat != "breast" else .35 + .5 * low)
                    if (x + 2 * (y % 2)) % 4 == 0 and y % 2 == 0: c = mix(c, (0, 0, 0), .07)    # šupinky peria
                    if mat == "breast" and pigeon: c = mix(c, neck, .35)
                elif mat == "neck":
                    c = mix(neck, belly if not pigeon else back, .1 + .25 * y / b)
                    if pigeon and (x + y) % 3 == 0: c = mix(c, (96, 160, 128) if y % 2 else (150, 96, 160), .45)   # kovový lesk
                    if not pigeon and y % 3 == 0: c = mix(c, (0, 0, 0), .06)
                elif mat == "head":
                    c = mix(neck, back, .35)
                    if side in ("east", "west"):
                        ex = 1 if side == "east" else a - 2      # oko bližšie k zobáku
                        if x == ex and y == 1: c = eye
                        elif not pigeon and abs(x - ex) + abs(y - 1) == 1: c = mix(c, (250, 246, 236), .25)
                elif mat == "cere": c = (236, 232, 226)
                elif mat == "beak": c = mix(beak, (0, 0, 0), .15 * (y == b - 1))
                elif mat == "leg": c = mix(leg, (0, 0, 0), .12 * ((x + y) % 2))
                elif mat == "tail":
                    along = y / max(1, b - 1) if side in ("up", "down") else x / max(1, a - 1)
                    c = mix(flight, end, 1 if along > .75 else along * .35)
                    if side in ("up", "down") and x % 2: c = mix(c, (0, 0, 0), .08)
                elif mat == "cover":
                    c = mix(back, flight, .25)
                    if (x + 2 * (y % 2)) % 4 == 0: c = mix(c, (255, 255, 255), .1)
                    if pigeon and side in ("east", "west") and (x // 2) % 3 == 1 and y > 0: c = mix(c, end, .75)  # dva pásy na krídle
                else:
                    long = a >= b
                    c = mix(flight, end, .7 if (y if long else x) % 3 == 2 else .15)
                    if (x == a - 1 or x == 0) and long: c = mix(c, end, .5)
                n = rng.uniform(-5, 5)
                im.putpixel((u + x, v + y), tuple(max(0, min(255, round(q * shade + n))) for q in c) + (255,))
    im.save(RES / f"textures/entity/bird/{name}.png")


# ---------------------------------------------------------------- pohyby

def sin(u): return math.sin(u * math.tau)


def bump(u, a, b): return math.sin((u - a) / (b - a) * math.pi) ** 2 if a < u < b else 0.0


def hold(u, a, b, soft=.06):
    """0..1..0 s pevným vrcholom medzi a a b."""
    s = lambda t: (lambda q: q * q * (3 - 2 * q))(min(1, max(0, t)))
    return s((u - a) / soft) * (1 - s((u - b + soft) / soft))


def moves(kind):
    goose = kind == "goose"
    dip = (62, 50, 20) if goose else (74, 34, 14)         # ohnutie krku, hrdla a hlavy k zemi

    def idle(u):
        look = 38 * hold(u, .1, .32) - 42 * hold(u, .52, .78)
        return {"body": (0, 0, 0), "trunk": (.8 * sin(u * 2), 0, 0), "neck": (2 * sin(u * 2), 0, 0), "throat": (0, 0, 0), "head": (6 * hold(u, .52, .78), look, 0), "tail": (0, 7 * sin(u * 8) * bump(u, .82, 1), 0)}

    def walk(u):
        # Holub pri chôdzi drží hlavu na mieste a potom ju hodí dopredu; hus sa kolíše.
        nod = (u * 2) % 1
        jerk = 9 - 18 * (nod / .7 if nod < .7 else 1 - (nod - .7) / .3)
        s = sin(u)
        out = {"body": (0, 0, (7 if goose else 3) * s), "trunk": (0, 0, 0), "neck": ((3 if goose else -jerk), 0, 0), "throat": (0 if goose else jerk * .6, 0, 0), "head": (-3 if goose else jerk * .4, 0, -(5 if goose else 0) * s), "tail": (0, 6 * s, 0)}
        for side, q in (("l", u), ("r", u + .5)):
            out["leg_" + side] = (-34 * sin(q), 0, 0)
            out["foot_" + side] = (24 * max(0, math.cos(q * math.tau)), 0, 0)
        return out

    def peck(u):
        down = hold(u, .08, .82, .1)
        tap = sum(bump(u, .2 + i * .15, .29 + i * .15) for i in range(4))
        return {"body": (14 * down, 0, 0), "trunk": (0, 0, 0), "neck": (dip[0] * down + 7 * tap, 0, 0), "throat": (dip[1] * down + 6 * tap, 0, 0), "head": (-dip[2] * down, 0, 0), "tail": (-10 * down, 0, 0), "leg_l": (-14 * down, 0, 0), "leg_r": (-14 * down, 0, 0)}

    def fly(u):
        f = sin(u)
        out = {"body@p": (0, -1.2 * f, 0), "body": (-6 if not goose else 0, 0, 0), "trunk": (k_lean(kind) * .8, 0, 0), "neck": (26 if not goose else 58, 0, 0), "throat": (-14 if not goose else 8, 0, 0), "head": (-8 if not goose else -50, 0, 0), "tail": (-8, 0, 0)}
        for s, side in ((1, "l"), (-1, "r")):
            # z: ľavé krídlo hore je záporné (hra osi x a z zrkadlí); koniec krídla sa oneskoruje
            out["open_" + side] = (0, 0, s * (12 + 48 * f))
            out["tip_" + side] = (0, 0, s * (4 + 34 * sin(u - .16)))
            out["leg_" + side] = (62, 0, 0)
            out["foot_" + side] = (40, 0, 0)
        return out

    def hiss(u):
        a = hold(u, .06, .9, .14)
        out = {"body": (10 * a, 0, 0), "trunk": (0, 0, 0), "neck": (64 * a, 6 * sin(u * 6) * a, 0), "throat": (-4 * a, 0, 0), "head": (-52 * a, 0, 4 * sin(u * 9) * a), "tail": (-14 * a, 0, 0)}
        for s, side in ((1, "l"), (-1, "r")):
            out["open_" + side] = (0, -s * 24, s * (-26 - 12 * sin(u * 5)))
            out["tip_" + side] = (0, -s * 14, s * (-10 - 10 * sin(u * 5 - .1)))
        return out
    clips = {"stoj": (6, idle, 60, False), "chod": (.6 if goose else .44, walk, 16, False), "zobe": (2.4, peck, 60, False), "let": (.5 if goose else .3, fly, 12, True)}
    if goose: clips["syci"] = (2.0, hiss, 50, True)
    return clips


def k_lean(kind): return KINDS[kind]["lean"]


def animate(kind):
    out = {}
    for name, (length, f, steps, spread) in moves(kind).items():
        bones = {}
        for i in range(steps + 1):
            for key, v in f(i / steps).items():
                bone, what = (key[:-2], "position") if key.endswith("@p") else (key, "rotation")
                bones.setdefault(bone, {}).setdefault(what, {})[f"{length * i / steps:.3f}" if i else "0.0"] = {"vector": [round(q, 2) for q in v], "easing": "linear"}
        for side in "lr":
            for bone, seen in (("fold_" + side, not spread), ("open_" + side, spread)):
                bones.setdefault(bone, {})["scale"] = {"0.0": {"vector": [1, 1, 1] if seen else [0, 0, 0], "easing": "linear"}}
        out[name] = {"loop": True, "animation_length": length, "bones": bones}
    return out


def main():
    for d in ("geckolib/models/entity", "geckolib/animations/entity", "textures/entity/bird"): (RES / d).mkdir(parents=True, exist_ok=True)
    for kind, k in KINDS.items():
        m = build(k)
        for b in m.bones:
            if not b["cubes"]: del b["cubes"]
        geo = {"format_version": "1.12.0", "minecraft:geometry": [{"description": {"identifier": "geometry." + kind, "texture_width": SIZE, "texture_height": SIZE, "visible_bounds_width": 4,
                                                                                   "visible_bounds_height": 3, "visible_bounds_offset": [0, 1, 0]}, "bones": m.bones}]}
        (RES / f"geckolib/models/entity/{kind}.geo.json").write_text(json.dumps(geo, separators=(",", ":")) + "\n")
        (RES / f"geckolib/animations/entity/{kind}.animation.json").write_text(json.dumps({"format_version": "1.8.0", "animations": animate(kind)}, separators=(",", ":")) + "\n")
        for name in SKINS:
            if name.startswith(kind): paint(m, name)
        print(kind, len(m.bones), "kostí", sum(len(b.get("cubes", ())) for b in m.bones), "kvádrov")
    try:
        sounds()
    except ImportError:
        print("bez numpy, zvuky ostali pôvodné")


def sounds():
    import numpy as np
    rate, out = 44100, RES / "sounds/bird"
    out.mkdir(parents=True, exist_ok=True)

    def save(name, x):
        pcm = (x / np.abs(x).max() * .7 * 32767).astype("<i2").tobytes()
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "s16le", "-ar", str(rate), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "3", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact", str(out / (name + ".ogg"))], input=pcm, check=True)

    def voice(f, partials):
        phase = 2 * np.pi * np.cumsum(f) / rate
        return sum(a * np.sin(n * phase) for n, a in partials)
    # Holub: tri hrdelné slabiky, tón okolo 300 Hz s rýchlym chvením.
    t = np.arange(int(rate * 1.3)) / rate
    x = np.zeros(len(t))
    for start, length, top in ((0, .28, 1), (.36, .5, 1.12), (.96, .28, .95)):
        q = np.clip((t - start) / length, 0, 1)
        x += np.sin(q * np.pi) ** 1.4 * voice(300 * top * (1 + .1 * np.sin(q * np.pi)) + 9 * np.sin(2 * np.pi * 27 * t), ((1, 1), (2, .22), (3, .06))) * (1 + .35 * np.sin(2 * np.pi * 27 * t))
    save("coo", x)
    # Hus: dve krátke zatrúbenia s prelomom hlasu.
    t = np.arange(int(rate * .75)) / rate
    x = np.zeros(len(t))
    for start, length in ((0, .26), (.36, .32)):
        q = np.clip((t - start) / length, 0, 1)
        f = np.where(q < .3, 430, 560) * (1 - .16 * q)
        x += np.minimum(1, np.sin(q * np.pi) * 2.2) * np.tanh(2.2 * voice(f, ((1, .7), (2, 1), (3, .8), (4, .45), (5, .3))))
    save("honk", x)
    (RES / "sounds.json").write_text(json.dumps({f"bird.{n}": {"subtitle": f"subtitles.realms_civilization.bird.{n}", "sounds": [f"realms_civilization:bird/{n}"]} for n in ("coo", "honk")}, indent=2) + "\n")


if __name__ == "__main__": main()
