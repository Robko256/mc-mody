#!/usr/bin/env python3
"""Tanečníci, hudobníci a publikum kamenného paláca (P2): model pre GeckoLib a všetky pohyby.

Pohyb sa píše na doby (120 úderov za minútu ako hudba v hre). Chodidlá majú pevné miesta na zemi a nohy sa k nim
dopočítajú, ruky partnerov držia spoločný bod, vlasy, sukňa a stuhy sa simulujú ako závažie na niti. Súradnice sú
ako v modeloch hry: y dole, tvár k −z, pravá ruka na −x.
Spustenie: python3 tools/art/civ/tanec.py [--nahlad priečinok [názvy…]]
"""
import json
import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
from postavy import BOX  # noqa: E402

RES = Path(__file__).resolve().parents[3] / "civilization/src/main/resources/assets/realms_civilization"
BEAT, DT = 0.5, 0.05
R, L = "r", "l"
SIGN = {R: -1, L: 1}


# ---------------------------------------------------------------- matematika

def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def rot(d):
    """Natočenie dielu ako v hre: z · y · x, v stupňoch."""
    a = [math.radians(v) for v in d]
    return rz(a[2]) @ ry(a[1]) @ rx(a[0])


def hang(d):
    """Natočenie dielu, ktorý visí smerom d (bez vlastného otočenia okolo osi)."""
    b = math.atan2(-d[0], d[1])
    return math.degrees(math.atan2(d[2], math.hypot(d[0], d[1]))), math.degrees(b)


def reach(joint, target, pole, u=6.0, l=6.0):
    """Ruka alebo noha z dvoch dielov k bodu. pole > 0: koleno (ohyb dozadu), pole < 0: lakeť (dopredu)."""
    d = np.asarray(target, float) - joint
    n = min(np.linalg.norm(d), u + l - 0.02)
    k = math.acos(max(-1, min(1, (n * n - u * u - l * l) / (2 * u * l))))
    p, b = hang(d)
    return p - pole * math.degrees(k) / 2, b, pole * math.degrees(k)


# ---------------------------------------------------------------- kostra

# kosť: (rodič, os v súradniciach hry)
BONES = {
    "hips": (None, (0, 12, 0)), "chest": ("hips", (0, 8, 0)), "neck": ("chest", (0, 0, 0)), "head": ("neck", (0, 0, 0)),
    "hair": ("head", (0, -1, 3.6)), "hair_tip": ("hair", (0, 2.5, 3.6)),
    "arm_r": ("chest", (-5, 2, 0)), "fore_r": ("arm_r", (-6, 6, 0)), "arm_l": ("chest", (5, 2, 0)), "fore_l": ("arm_l", (6, 6, 0)),
    "leg_r": ("hips", (-1.9, 12, 0)), "shin_r": ("leg_r", (-1.9, 18, 0)), "leg_l": ("hips", (1.9, 12, 0)), "shin_l": ("leg_l", (1.9, 18, 0)),
    "skirt": ("hips", (0, 9.3, 0)), "skirt_low": ("skirt", (0, 14.3, 0)),
    "ribbon_r1": ("fore_r", (-6, 12, 0)), "ribbon_r2": ("ribbon_r1", (-6, 17, 0)), "ribbon_r3": ("ribbon_r2", (-6, 22, 0)),
    "ribbon_l1": ("fore_l", (6, 12, 0)), "ribbon_l2": ("ribbon_l1", (6, 17, 0)), "ribbon_l3": ("ribbon_l2", (6, 22, 0)),
    "cup": ("fore_r", (-6, 12, -1)), "bottle": ("fore_l", (6, 12, -1)), "quill": ("fore_r", (-6, 12, -1)),
    "stick_r": ("fore_r", (-6, 12, -1)), "stick_l": ("fore_l", (6, 12, -1)),
    "lute": ("chest", (0, 6, -3)), "drum": ("hips", (0, 9, -6)),
}


def part(name, u, v, x, y, z, w, h, d, r0=0, r1=None, grow=0.0):
    """Diel z pôvodnej textúry; r0 až r1 vyberie len riadky (napríklad hornú polovicu ruky)."""
    r1 = h if r1 is None else r1
    f = {"north": [u + d, v + d + r0, w, r1 - r0], "east": [u, v + d + r0, d, r1 - r0], "west": [u + d + w, v + d + r0, d, r1 - r0],
         "south": [u + 2 * d + w, v + d + r0, w, r1 - r0], "up": [u + d, v, w, d], "down": [u + d + w, v + d, w, -d]}
    # Rez nemá vlastnú plochu v textúre: vezme prúžok, kde diel prerezali.
    if r0 > 0:
        f["up"] = [u + d, v + d + r0, w, 1]
    if r1 < h:
        f["down"] = [u + d, v + d + r1 - 1, w, 1]
    return name, (x, y + r0, z), (w, r1 - r0, d), f, grow


def cubes():
    out = []

    def add(bone, box, x, y, z, r0=0, r1=None, grow=0.0):
        u, v, w, h, d = BOX[box]
        out.append(part(bone, u, v, x, y, z, w, h, d, r0, r1, grow))
    add("head", "head", -4, -8, -4)
    add("head", "hat", -4, -8, -4, grow=0.5)
    add("head", "nose", -1, -4, -5)
    add("head", "bun", -2, -7.5, 3.6)
    add("head", "beard", -3, -1.5, -4.6)
    add("hair", "braid", -1, -2, 3, 0, 5)
    add("hair_tip", "braid", -1, -2, 3, 5, 10)
    add("hair", "long", -4, -0.5, 2.6, 0, 3, 0.3)
    add("hair_tip", "long", -4, -0.5, 2.6, 3, 7, 0.28)
    for box, grow in (("body", 0), ("jacket", 0.25)):
        add("chest", box, -4, 0, -2, 0, 8, grow)
        add("hips", box, -4, 0, -2, 7, 12, grow - 0.06)
    for s in (R, L):
        ax, lx = (-8 if s == R else 4), (-3.9 if s == R else -0.1)
        for box, grow in (("arm_", 0), ("sleeve_", 0.25)):
            add("arm_" + s, box + s, ax, 0, -2, 0, 6, grow)
            add("fore_" + s, box + s, ax, 0, -2, 5, 12, grow - 0.06)
        for box, grow in (("leg_", 0), ("pants_", 0.25)):
            add("leg_" + s, box + s, lx, 12, -2, 0, 6, grow)
            add("shin_" + s, box + s, lx, 12, -2, 5, 12, grow - 0.06)
    add("skirt", "skirt", -4.5, 9.3, -2.5, 0, 5)
    add("skirt_low", "skirt", -4.5, 9.3, -2.5, 5, 11, 0.12)
    return out


class Props:
    """Rekvizity: vlastné malé plochy textúry v mieste klobúkov, ktoré sa večer nenosia."""

    def __init__(self):
        self.im, self.x, self.y, self.row, self.rng = Image.new("RGBA", (128, 64)), 64, 16, 0, random.Random(5)
        self.cubes = []

    def spot(self, w, h):
        if self.x + w > 128:
            self.x, self.y, self.row = 64, self.y + self.row, 0
        assert self.y + h <= 44, "rekvizity sa nezmestia"
        at = self.x, self.y
        self.x, self.row = self.x + w, max(self.row, h)
        return at

    def cube(self, bone, x, y, z, w, h, d, c, trim=None):
        faces = {}
        # Protiľahlé strany majú spoločnú plochu, miesta je málo.
        for sides, a, b, light in (("north south", w, h, 0), ("east west", d, h, -10), ("up down", w, d, 12)):
            a, b = max(1, math.ceil(a)), max(1, math.ceil(b))
            u, v = self.spot(a, b)
            for py in range(b):
                for px in range(a):
                    k = c if trim is None or 0 < py < b - 1 else trim
                    n = self.rng.randint(-6, 6) + light
                    self.im.putpixel((u + px, v + py), tuple(max(0, min(255, q + n)) for q in k) + (255,))
            for side in sides.split():
                faces[side] = [u, v, a, b]
        self.cubes.append((bone, (x, y, z), (w, h, d), faces, 0.0))


def props():
    p = Props()
    wood, dark, gold, wine, red, skin = (156, 98, 50), (88, 52, 30), (222, 180, 76), (120, 24, 44), (176, 36, 62), (230, 214, 180)
    p.cube("lute", -3, 3, -4, 6, 7, 2, wood, dark)
    p.cube("lute", -1, 5, -4.15, 2, 2, 0.2, dark)
    p.cube("lute", -1, -7, -3.6, 2, 10, 1, dark)
    p.cube("lute", -1.5, -9, -3.6, 3, 2, 1, gold)
    p.cube("drum", -4, 8, -10, 8, 5, 7, red, gold)
    p.cube("drum", -3.5, 7.8, -9.5, 7, 0.3, 6, skin)
    for s, x in ((R, -6.5), (L, 5.5)):
        p.cube("stick_" + s, x, 11, -8, 1, 1, 7, wood)
        n = "ribbon_" + s
        for i in range(3):
            p.cube(n + str(i + 1), x - 0.5, 12 + 5 * i, -0.1, 2, 5, 0.2, (206, 52, 82) if i < 2 else (232, 178, 88))
    p.cube("cup", -7, 10.6, -4, 2, 3, 2, gold, (178, 134, 46))
    p.cube("bottle", 5, 9, -4, 2, 5, 2, (46, 88, 58), wine)
    p.cube("bottle", 5.5, 6.6, -3.5, 1, 2.4, 1, (46, 88, 58))
    p.cube("quill", -6.5, 6, -3.4, 1, 6, 0.4, (244, 240, 230))
    return p


# ---------------------------------------------------------------- zápis tanca

class Dance:
    """Stopy hodnôt na doby. Kto kľúč nenapíše, ostáva v pokoji; medzi kľúčmi je hladký oblúk, konce slučky na seba nadväzujú."""

    def __init__(self, name, beats, loop=True, ribbons=False):
        self.name, self.beats, self.loop, self.ribbons = name, beats, loop, ribbons
        self.keys, self.add, self.hold, self.delay = {}, {}, {}, {}
        self.feet = {R: [(0, -2.4, 0, 0)], L: [(0, 2.4, 0, 0)]}

    def k(self, channel, *pairs):
        """k("chest.rz", (0, 5), (2, -5)) – hodnota v dobe."""
        self.keys.setdefault(channel, []).extend(pairs)
        return self

    def also(self, channel, f):
        """Pripočíta k stope funkciu času v dobách (pohupovanie, dych)."""
        self.add.setdefault(channel, []).append(f)
        return self

    def arm(self, side, *poses):
        """(doba, dopredu, do strany, vytočenie dnu, lakeť) – stupne; lakeť 0 = vystretá ruka."""
        for b, fwd, out, twist, elbow in poses:
            self.k(f"arm_{side}.rx", (b, -fwd)).k(f"arm_{side}.rz", (b, -SIGN[side] * out)).k(f"arm_{side}.ry", (b, SIGN[side] * twist)).k(f"fore_{side}.rx", (b, -elbow))
        return self

    def arms(self, *poses, shift=0.0):
        self.arm(R, *poses)
        self.arm(L, *[((p[0] + shift) % self.beats, *p[1:]) for p in poses])
        return self

    def step(self, side, *steps):
        """(doba dopadu, x, z, výška nohy počas kroku) – noha dopadne a drží miesto až po ďalší krok."""
        self.feet[side] = [self.feet[side][0]] if False else list(steps)
        return self

    def grab(self, side, f):
        """Ruka drží bod: f(doba) vráti miesto v súradniciach postavy alebo None."""
        self.hold[side] = f
        return self

    # -------------------------------------------------------- hodnoty

    def value(self, channel, b):
        pairs = sorted(self.keys.get(channel, []))
        base = 0.0
        if pairs:
            base = self.curve(pairs, b)
        return base + sum(f(b) for f in self.add.get(channel, []))

    def curve(self, p, b):
        n = len(p)
        if n == 1:
            return p[0][1]
        if self.loop:
            b %= self.beats
            i = max([j for j in range(n) if p[j][0] <= b], default=-1)
            at = lambda j: (p[j % n][0] + self.beats * (j // n), p[j % n][1])
        else:
            i = max([j for j in range(n) if p[j][0] <= b], default=-1)
            if i < 0:
                return p[0][1]
            if i >= n - 1:
                return p[-1][1]
            at = lambda j: p[max(0, min(n - 1, j))]
        a, c, e, g = at(i - 1), at(i), at(i + 1), at(i + 2)
        t = (b - c[0]) / max(1e-6, e[0] - c[0])

        def slope(q0, q1, q2):
            # Bez prekmitov: v krajnej polohe sa pohyb zastaví.
            s0, s1 = (q1[1] - q0[1]) / max(1e-6, q1[0] - q0[0]), (q2[1] - q1[1]) / max(1e-6, q2[0] - q1[0])
            return 0 if s0 * s1 <= 0 else 2 * s0 * s1 / (s0 + s1)
        w = e[0] - c[0]
        m0, m1 = slope(a, c, e) * w, slope(c, e, g) * w
        return (2 * t ** 3 - 3 * t * t + 1) * c[1] + (t ** 3 - 2 * t * t + t) * m0 + (3 * t * t - 2 * t ** 3) * e[1] + (t ** 3 - t * t) * m1

    def foot(self, side, b):
        st = sorted(self.feet[side])
        n = len(st)
        if n == 1:
            return np.array([st[0][1], 24.0, st[0][2]])
        if self.loop:
            b %= self.beats
        i = max([j for j in range(n) if st[j][0] <= b], default=-1)
        if not self.loop and i >= n - 1:
            return np.array([st[-1][1], 24.0, st[-1][2]])
        cur, nxt = st[i % n] if i >= 0 or self.loop else st[0], st[(i + 1) % n]
        land = nxt[0] + (self.beats if i >= n - 1 else 0)
        swing = min(0.7, (land - (cur[0] if i >= 0 else st[-1][0] - self.beats)) * 0.7)
        t = max(0.0, min(1.0, (b - (land - swing)) / swing))
        e = t * t * (3 - 2 * t)
        return np.array([cur[1] + (nxt[1] - cur[1]) * e, 24.0 - nxt[3] * math.sin(math.pi * t) ** 0.8, cur[2] + (nxt[2] - cur[2]) * e])

    # -------------------------------------------------------- celý pohyb

    def frames(self):
        n = round(self.beats * BEAT / DT)
        lag = {"chest": 0.06, "neck": 0.10, "head": 0.16, "arm_r": 0.10, "arm_l": 0.10, "fore_r": 0.24, "fore_l": 0.24}
        out = []
        for i in range(n + 1):
            b = i * DT / BEAT
            pose = {}
            for bone in ("hips", "chest", "neck", "head", "arm_r", "arm_l", "fore_r", "fore_l", "lute", "bottle", "cup", "quill", "stick_r", "stick_l"):
                q = b - (lag.get(bone, 0) if self.delay.get(bone, True) else 0)
                q = q if self.loop else max(0, q)
                pose[bone] = {"r": [self.value(f"{bone}.r{a}", q) for a in "xyz"], "p": [self.value(f"{bone}.p{a}", q) for a in "xyz"], "s": [1, 1, 1]}
            # Mäkké kolená: telo nikdy nestojí na vystretých nohách.
            pose["hips"]["p"][1] += 0.55
            w = Rig(pose)
            hips = w.m["hips"]
            for s in (R, L):
                joint = np.array([SIGN[s] * 1.9, 12, 0]) - np.array([0, 12, 0])
                local = hips[0].T @ (self.foot(s, b) - hips[1])
                a, z, knee = reach(joint, local, 1)
                pose["leg_" + s] = {"r": [a, 0, z], "p": [0, 0, 0], "s": [1, 1, 1]}
                pose["shin_" + s] = {"r": [knee, 0, 0], "p": [0, 0, 0], "s": [1, 1, 1]}
            for s, f in self.hold.items():
                target = f(b)
                if target is None:
                    continue
                target, mix = (target[0], target[1]) if isinstance(target, tuple) else (target, 1.0)
                chest = w.m["chest"]
                # Ruka má dlaň o jeden diel ďalej od osi ramena.
                local = chest[0].T @ (np.asarray(target, float) - chest[1]) + np.array([0, 8, 0])
                r, e = grip(s, local)
                old = pose["arm_" + s]["r"]
                pose["arm_" + s]["r"] = [o + (v - o) * mix for o, v in zip(old, r)]
                pose["fore_" + s]["r"][0] += (e - pose["fore_" + s]["r"][0]) * mix
            out.append(pose)
        self.cloth(out)
        return out

    def cloth(self, frames):
        """Vlasy, sukňa a stuhy: závažia na niti, dve kolá, aby slučka nadväzovala."""
        rigs = [Rig(p) for p in frames]
        yaw = np.unwrap([math.atan2(r.m["hips"][0][0, 2], r.m["hips"][0][2, 2]) for r in rigs])
        n = len(frames)
        chains = [("hair", ["hair", "hair_tip"], [3.5, 4.0], "head", 0.86, 1.5), ("skirt", ["skirt", "skirt_low"], [5.0, 6.0], "hips", 0.80, 2.4)]
        if self.ribbons:
            chains += [("ribbon_" + s, [f"ribbon_{s}{i}" for i in (1, 2, 3)], [5.0, 5.0, 5.0], "fore_" + s, 0.93, 0.55) for s in (R, L)]
        for _, bones, lengths, parent, damp, weight in chains:
            pts = old = None
            order = list(range(n - 1)) * 3 + [n - 1] if self.loop else [0] * 20 + list(range(n))
            tail = len(order) - n
            for q, i in enumerate(order):
                a = rigs[i].point(parent, BONES[bones[0]][1])
                if pts is None:
                    pts = [a + np.array([0, sum(lengths[:j + 1]), 0]) for j in range(len(bones))]
                    old = [p.copy() for p in pts]
                for _ in range(2):
                    for j in range(len(bones)):
                        v = (pts[j] - old[j]) * damp
                        old[j] = pts[j]
                        pts[j] = pts[j] + v + np.array([0, 0.18 * weight, 0])
                    last = a
                    for j in range(len(bones)):
                        d = pts[j] - last
                        pts[j] = last + d / max(1e-6, np.linalg.norm(d)) * lengths[j]
                        last = pts[j]
                if q < tail:
                    continue
                m = rigs[i].m[parent][0]
                last = a
                for j, bone in enumerate(bones):
                    d = m.T @ (pts[j] - last)
                    x, z = hang(d)
                    if parent == "head":
                        # Vlasy neprejdú cez chrbát, len od neho odskočia.
                        x, z = max(-6 if j == 0 else -14, min(75, x)), max(-38, min(38, z))
                    elif parent == "hips":
                        x, z = max(-13, min(13, x)), max(-13, min(13, z))
                    frames[i][bone] = {"r": [x, 0, z], "p": [0, 0, 0], "s": [1, 1, 1]}
                    m = m @ rot([x, 0, z])
                    last = pts[j]
        for i, p in enumerate(frames):
            j = min(n - 1, i + 1)
            spin = abs(yaw[j] - yaw[max(0, j - 1)]) / DT if n > 1 else 0
            legs = [abs(p["leg_" + s]["r"][0]) for s in (R, L)]
            side = [abs(p["leg_" + s]["r"][2]) for s in (R, L)]
            flare = min(0.42, spin * 0.055)
            deep = 1 + max(legs) / 62 + flare
            wide = 1 + max(side) / 80 + flare
            p["skirt"]["s"] = [1 + (wide - 1) * 0.45, 1, 1 + (deep - 1) * 0.55]
            p["skirt_low"]["s"] = [wide / p["skirt"]["s"][0] * (1 + flare * 0.5), 1 - flare * 0.35, deep / p["skirt"]["s"][2] * (1 + flare * 0.5)]


GUESS = {}


def grip(side, target):
    """Natočenie ramena a lakťa, aby dlaň držala bod v súradniciach hrude; lakeť mieri von a dole."""
    from scipy.optimize import least_squares
    x0 = GUESS.get(side, np.array([-40.0, 0.0, -SIGN[side] * 15.0, -50.0]))
    rest = np.array([-40.0, SIGN[side] * 25.0, -SIGN[side] * 22.0, -60.0])
    joint = np.array([SIGN[side] * 5, 2, 0])
    arm, fore = np.array([SIGN[side], 4, 0]), np.array([0, 5.6, -0.6])

    def cost(v):
        hand = joint + rot(v[:3]) @ (arm + rx(math.radians(v[3])) @ fore)
        over = max(0, v[3]) + max(0, -v[3] - 135)
        return np.concatenate([(hand - target) * 3, (v - rest) * 0.012, [over]])
    v = least_squares(cost, x0, method="lm", max_nfev=60).x
    GUESS[side] = v
    return list(v[:3]), v[3]


class Rig:
    """Polohy kostí v priestore postavy."""

    def __init__(self, pose):
        self.pose, self.m = pose, {}
        for name, (parent, pivot) in BONES.items():
            if name not in pose and parent not in self.m and parent is not None:
                continue
            q = pose.get(name, {"r": [0, 0, 0], "p": [0, 0, 0], "s": [1, 1, 1]})
            r = rot(q["r"])
            at = np.array(pivot, float)
            if parent is None:
                self.m[name] = (r, at + q["p"], at, np.array(q["s"], float))
            else:
                pr, pp, pv, ps = self.m[parent]
                self.m[name] = (pr @ r, pp + pr @ ((at - pv) * ps + q["p"]), at, np.array(q["s"], float))

    def point(self, bone, at):
        r, p, pivot, s = self.m[bone]
        return p + r @ ((np.array(at, float) - pivot) * s)


# ---------------------------------------------------------------- pohyby

def sin(period, size, phase=0.0):
    return lambda b: size * math.sin(2 * math.pi * (b / period + phase))


def bounce(size, every=1.0):
    """Pruženie v kolenách: na dobu dole."""
    return lambda b: size * (0.5 + 0.5 * math.cos(2 * math.pi * b / every))


def wave():
    d = Dance("dance_wave", 32)
    d.also("hips.py", bounce(0.75)).also("hips.px", sin(4, 1.25)).also("hips.rz", sin(4, 7.5, 0.02)).also("chest.rz", sin(4, -9, -0.02)).also("neck.rz", sin(4, 6, -0.06))
    d.also("hips.ry", sin(8, 13)).also("chest.ry", sin(8, -9, -0.04)).also("head.ry", sin(16, 14, 0.1))
    # Vlna rukami: ide z pleca do lakťa, druhá ruka o dve doby neskôr.
    arc = [(0, 8, 28, -30, 35), (1.5, 6, 82, -10, 18), (3, 0, 128, 40, 42), (4, 0, 150, 70, 66), (5.5, 0, 112, 30, 22), (7, 12, 58, -25, 48)]
    d.arm(R, *arc, *[(b + 8, *q) for b, *q in arc]).arm(L, *[((b + 2) % 8, *q) for b, *q in arc], *[((b + 2) % 8 + 8, *q) for b, *q in arc])
    # Druhá polovica: ruky prejdú po bokoch nahor a telo sa zvlní od kolien po hlavu.
    d.arms((16.5, 28, 14, 40, 80), (18, 42, 34, 60, 104), (19.5, 20, 118, 80, 96), (21, 0, 162, 60, 34), (22.5, 4, 170, 20, 14), (24, 0, 120, -20, 12), (25.5, 18, 66, -30, 40), (27, 60, 44, 40, 70), (28.5, 30, 100, 20, 30), (30, 10, 72, -20, 24))
    d.k("chest.rx", (0, 0), (15.5, 0), (17, 13), (18.5, -11), (20, 6), (22, -13), (24, 3), (26, 9), (28, -9), (30, 0)).k("hips.rx", (0, 0), (15.5, 0), (17, -9), (18.5, 11), (20, -4), (22, 8), (24, 0), (26, -7), (28, 7), (30, 0))
    d.k("hips.pz", (0, 0), (15.5, 0), (17, 1.1), (18.5, -1.4), (20, 0.4), (22, -1.2), (24, 0), (26, 0.9), (28, -0.9), (30, 0))
    d.k("head.rx", (0, -4), (15, -4), (17, 14), (19, -10), (22, -22), (24, -4), (26, 10), (28, -12), (30, -4))
    d.step(R, (2, -2.6, 0.2, 0.8), (6, -3.4, -0.8, 0.9), (10, -2.4, 0.2, 0.8), (14, -3.2, -0.6, 0.9), (18, -3.0, -1.6, 1.0), (24, -2.6, 0.8, 1.0), (30, -2.6, 0, 0.8))
    d.step(L, (0, 2.6, 0.2, 0.8), (4, 3.4, -0.8, 0.9), (8, 2.4, 0.2, 0.8), (12, 3.2, -0.6, 0.9), (16, 2.8, 1.0, 1.0), (22, 3.0, -0.8, 1.0), (28, 2.8, 0.4, 0.8))
    return d


def spin():
    d = Dance("dance_spin", 32)
    d.also("hips.py", bounce(0.6))
    # Dve otočky doprava, dve doľava; hlava sa drží diváka a dobehne posledná.
    turn = [(0, 0), (3, 0), (4, -26), (6, 170), (8, 360), (9, 372), (10, 360), (13, 360), (14, 384), (16, 190), (18, 0), (19, -10), (20, 0), (22.5, 0), (23.3, -22), (25, 190), (26.6, 360), (27.4, 366), (28.6, 180), (30.2, 0), (31, -6)]
    d.k("hips.ry", *turn)

    def spot(b):
        # Hlava zostáva vpredu, kým môže, potom prebehne rýchlejšie než telo.
        y = d.curve(sorted(d.keys["hips.ry"]), b) % 360
        lead = y if y <= 180 else y - 360
        return -lead * (0.42 if abs(lead) < 150 else 0.42 * (180 - abs(lead)) / 30)
    d.also("neck.ry", lambda b: spot(b) * 0.5).also("head.ry", lambda b: spot(b) * 0.5)
    d.also("hips.rz", sin(4, 4)).also("chest.rz", sin(4, -5, -0.03))
    d.k("chest.rx", (0, 0), (3, 0), (4, 8), (6, -7), (8, -5), (10, 4), (13, 0), (14, 8), (16, -7), (18, -4), (20, 4), (22.5, 6), (24, -8), (27, -8), (30, -4), (31, 0))
    d.k("chest.ry", (0, 0), (3.6, 24), (5, -14), (8, 0), (13.6, -24), (15, 14), (18, 0), (22.9, 20), (24.5, -12), (27.4, 14), (29, 12), (31, 0))
    open_, up, close = (12, 84, -15, 20), (0, 150, 70, 62), (62, 30, 60, 88)
    d.arms((0, *open_), (2, 16, 70, -20, 30), (3.7, 6, 96, -10, 10), (5, *close), (7, *up), (8.6, 0, 160, 30, 20), (10, *open_), (12, 22, 58, -25, 44), (13.7, 6, 96, -10, 10), (15, *up), (17, *close), (18.6, 14, 92, -15, 14), (20, 24, 52, -20, 40),
           (21.5, 12, 88, -10, 16), (23, 4, 100, -10, 8), (25, *up), (26.6, 0, 168, 40, 20), (28.4, *close), (30, 8, 104, -15, 12), (31, 14, 80, -15, 24))
    # Drobné kroky pod otáčajúcim sa telom: chodidlo vždy dopadne tam, kde je bok.
    feet = {R: [], L: []}
    for b in np.arange(0, 32, 0.5):
        side = R if round(b * 2) % 2 == 0 else L
        y, y2 = (d.curve(sorted(d.keys["hips.ry"]), q) for q in (b, min(31.9, b + 0.5)))
        moving = abs(y2 - y) > 8 or abs(y - d.curve(sorted(d.keys["hips.ry"]), max(0, b - 0.5))) > 8
        if not moving and b % 2 != (0 if side == R else 0.5):
            continue
        a = math.radians((y + y2) / 2 if moving else y)
        stance = (2.0 if moving else 2.8) * SIGN[side], (0.4 if side == R else -0.4) if moving else (0.8 if b % 4 < 2 else -0.8) * (1 if side == R else -1)
        q = ry(a) @ np.array([stance[0], 0, stance[1]])
        feet[side].append((float(b), q[0], q[2], 0.8))
    d.step(R, *feet[R]).step(L, *feet[L])
    return d


def steps():
    d = Dance("dance_step", 32)
    d.also("hips.py", bounce(1.0)).also("chest.rz", sin(2, 4)).also("hips.rz", sin(2, -4))
    # Krok, prísun, výkop; potom prekračovanie do strany s tlesknutím.
    fr, fl = [], []
    for bar in range(4):
        o, m = bar * 4, 1 if bar % 2 == 0 else -1
        a, b = (fr, fl) if m == 1 else (fl, fr)
        s = -1 if m == 1 else 1
        a += [(o + 1, s * 2.2, -1.6, 1.2), (o + 2, s * 2.6, -6.5, 4.6), (o + 3, s * 2.4, 0.8, 1.6)]
        b += [(o + 0, -s * 2.4, 0.2, 1.0), (o + 3.5, -s * 2.4, -0.6, 1.4)]
    for bar in range(4, 8):
        o, s = bar * 4, 1 if bar % 2 == 0 else -1
        lead, trail = (fl, fr) if s == 1 else (fr, fl)
        lead += [(o + 0.0, s * 4.4, 0, 1.3), (o + 2.0, s * 5.6, 0.4, 1.3)]
        trail += [(o + 1.0, -s * 0.2, 2.2, 1.5), (o + 3.0, -s * 1.2, -0.4, 2.8)]
    d.step(R, *fr).step(L, *fl)
    d.k("hips.px", (0, 0), (15, 0), (17, 1.8), (19, 2.4), (21, -1.8), (23, -2.4), (25, 1.8), (27, 2.4), (29, -1.8), (31, -2.2))
    d.k("hips.ry", (0, -10), (2, 14), (4, 10), (6, -14), (8, -10), (10, 14), (12, 10), (14, -14), (17, 26), (19, 8), (21, -26), (23, -8), (25, 26), (27, 8), (29, -26), (31, -8))
    d.k("chest.rx", (0, 4), (2, -9), (3, 5), (6, -9), (7, 5), (10, -9), (11, 5), (14, -9), (15, 5), (18, 8), (19, -4), (22, 8), (23, -4), (26, 8), (27, -4), (30, 8), (31, -2))
    d.also("head.rx", bounce(6)).also("head.ry", sin(8, 12))
    for s, off in ((R, 0), (L, 4)):
        d.arm(s, *[((b + off) % 16, *q) for b, *q in [(0, 20, 38, 30, 80), (2, 4, 96, -10, 26), (3, 26, 60, 20, 70), (4.5, 52, 16, 20, 84), (6, 66, 12, 10, 40), (7.2, 30, 24, 30, 80)]],
              *[((b + off) % 16, *q) for b, *q in [(8, 20, 38, 30, 80), (10, 4, 128, 30, 30), (11, 26, 60, 20, 70), (12.5, 52, 16, 20, 84), (14, 66, 12, 10, 40), (15.2, 30, 24, 30, 80)]])
        for o in range(16, 32, 4):
            d.arm(s, (o + 0.2, 12, 78, -15, 26), (o + 1.5, 6, 100, -10, 12), (o + 2.6, 72, 24, 45, 58), (o + 3.0, 78, 2, 52, 46), (o + 3.4, 66, 30, 40, 60))
    return d


def veil():
    d = Dance("dance_veil", 32, ribbons=True)
    d.also("hips.py", bounce(0.5, 2)).also("hips.px", sin(8, 1.7)).also("hips.rz", sin(8, 8, 0.03)).also("chest.rz", sin(8, -12, -0.02)).also("neck.rz", sin(8, 9, -0.05))
    d.k("hips.ry", (0, 0), (4, 32), (8, 0), (12, -32), (16, 0), (18, -14), (21, 180), (24, 360), (26, 374), (28.5, 180), (31, 0))
    # Stuhy kreslia ležaté osmičky, potom kruh nad hlavou pri otočke.
    eight = [(0, 50, 20, 0, 30), (1, 78, 52, -20, 12), (2, 100, 74, 0, 8), (3, 74, 92, -10, 14), (4, 34, 70, -30, 24), (5, 22, 40, -10, 40), (6, 52, 8, 30, 50), (7, 74, -4, 40, 34)]
    for o in (0, 8):
        d.arm(R, *[(b + o, *q) for b, *q in eight]).arm(L, *[((b + 4) % 8 + o, *q) for b, *q in eight])
    d.arm(R, (16.5, 60, 30, 10, 36), (18, 40, 98, -10, 12), (20, 0, 152, 30, 16), (22, 0, 172, 40, 30), (24, 0, 148, 20, 20), (25.5, 30, 92, -20, 10), (27, 10, 150, 20, 16), (29, 0, 168, 30, 30), (30.6, 40, 70, 0, 26))
    d.arm(L, (16.5, 40, 60, 10, 30), (18, 60, 60, -10, 14), (20, 10, 124, 10, 12), (22, 0, 166, 40, 34), (24, 0, 158, 20, 20), (25.5, 20, 108, -20, 10), (27, 10, 132, 20, 16), (29, 0, 170, 30, 26), (30.6, 24, 92, 0, 20))
    d.k("chest.rx", (0, -4), (3, -12), (6, 7), (9, -10), (12, 8), (16, -4), (19, 8), (22, -15), (25, -6), (28, -13), (31, -2)).k("head.rx", (0, 0), (3, -16), (6, 12), (9, -14), (12, 10), (16, 0), (22, -20), (26, 0), (28, -16), (31, 0))
    d.also("head.ry", sin(8, 16, 0.1))
    fr, fl = [], []
    for b in range(0, 32):
        side = R if b % 2 == 0 else L
        q0 = d.curve(sorted(d.keys["hips.ry"]), min(31.9, b + 0.5))
        a = math.radians(q0)
        reach_ = 3.6 if b % 4 in (0, 1) else 2.2
        z = (-1.6 if b % 8 < 4 else 1.4) * (1 if side == R else -1)
        q = ry(a) @ np.array([SIGN[side] * reach_, 0, z])
        (fr if side == R else fl).append((b, q[0], q[2], 1.0))
    d.step(R, *fr).step(L, *fl)
    return d


APART = 17.07  # vzdialenosť partnerov: jeden blok pri mierke postavy


def pair(lead):
    d = Dance("pair_lead" if lead else "pair_follow", 32)
    # Dvojica obieha okolo spoločného stredu tam a späť, v prostriedku partnerka prejde popod ruku.
    orbit = [(0, 0), (2, 8), (12, 172), (14, 180), (18, 180), (20, 172), (30, 8)]

    def turn(b):
        return Dance("", 32).curve(orbit, b % 32)
    mid = np.array([0, 0, -APART / 2])

    def place(b):
        a = math.radians(turn(b))
        return a, mid - ry(a) @ mid
    d.also("hips.ry", turn).also("hips.px", lambda b: place(b)[1][0]).also("hips.pz", lambda b: place(b)[1][2])
    sway = 1 if lead else -1
    d.also("hips.py", bounce(0.7, 2)).also("hips.rz", sin(4, 4 * sway)).also("chest.rz", sin(4, 5 * sway, -0.04)).also("neck.rz", sin(4, -4 * sway, -0.05))
    under = [(0, 0), (13.6, 0), (15.8, 180), (18, 360), (31.9, 360)]
    raised = lambda b: math.exp(-((b % 32 - 16) / 1.7) ** 4)
    if not lead:
        d.also("hips.ry", lambda b: Dance("", 32, False).curve(under, b % 32) % 360 if b % 32 < 18 else 0)
        d.k("head.rx", (0, -6), (13, -6), (16, 10), (19, -6), (26, -14)).also("chest.rx", lambda b: -5 - 5 * math.sin(math.pi * b / 8) ** 2)
        d.also("head.ry", lambda b: -22 * (1 - raised(b)))
    else:
        d.k("head.rx", (0, 2), (13, 2), (16, -10), (19, 2)).also("head.ry", lambda b: -14 * (1 - raised(b))).also("chest.rx", lambda b: 2 - 4 * raised(b))

    def world(p, b):
        a, t = place(b)
        return ry(a) @ np.array(p, float) + t

    def joined(b):
        """Spojené ruky: pre vedúceho vľavo, pre partnerku vpravo; pri otočke nad jej hlavou."""
        k, lift = raised(b), 0.8 * math.sin(math.pi * b / 2)
        x = 8.6 * (1 - k)
        y = (3.4 + lift) * (1 - k) - 9.6 * k
        z = -APART / 2 * (1 - k) - (11.2 if lead else APART - 11.2) * k
        return world([x if lead else -x, y, z], b)

    def frame(b):
        """Druhá ruka: na lopatke partnerky, jej ruka na jeho ramene."""
        k = raised(b)
        p = [-4.2, 4.6, -APART / 2 - 2.4] if lead else [5.6, 1.4, -APART / 2 - 1.6]
        return world(p, b), 1 - k
    d.grab(L if lead else R, joined).grab(R if lead else L, frame)
    d.arm(R if lead else L, (0, 20, 40, 20, 60), (14, 20, 40, 20, 60), (16, 6, 62 if lead else 84, -10, 30), (18, 20, 40, 20, 60))
    feet = {R: [], L: []}
    for b in range(32):
        first = b % 2 == 0
        side = (L if first else R) if lead else (R if first else L)
        a, t = place(b + 0.5)
        z = 2.2 * math.sin(math.pi * b / 4) * (1 if lead else -1)
        own = 0 if lead or not 13.6 <= b < 18 else math.radians(Dance("", 32, False).curve(under, b + 0.5))
        q = ry(a) @ (ry(own) @ np.array([SIGN[side] * 2.4, 0, z if own == 0 else 0.6])) + t
        feet[side].append((b, q[0], q[2], 0.8))
        if own and b < 17:
            other, own2 = (R if side == L else L), math.radians(Dance("", 32, False).curve(under, b + 1.0))
            q = ry(a) @ (ry(own2) @ np.array([SIGN[other] * 2.0, 0, -0.4])) + t
            feet[other].append((b + 0.5, q[0], q[2], 0.7))
    d.step(R, *feet[R]).step(L, *feet[L])
    return d


def bow():
    d = Dance("bow", 8, False)
    d.k("chest.rx", (0, 0), (1, -6), (2.6, 46), (4.2, 48), (5.8, -4), (8, 0)).k("hips.rx", (0, 0), (1, -2), (2.6, 24), (4.2, 25), (5.8, 0)).k("hips.pz", (0, 0), (2.6, 2.6), (4.2, 2.6), (5.8, 0)).k("hips.py", (0, 0), (2.6, 1.8), (4.2, 1.8), (5.8, 0))
    d.k("head.rx", (0, 0), (1, -8), (2.6, 18), (4.2, 20), (5.8, -10), (8, -2)).k("head.ry", (0, 0), (5.8, 0), (6.6, 18), (7.4, -14), (8, 0))
    d.arm(R, (0, 4, 10, 0, 12), (1, 8, 120, 0, 24), (2.6, 64, 8, 60, 92), (4.2, 64, 8, 60, 96), (5.8, 10, 128, 0, 30), (6.4, 10, 146, 0, 16), (7, 10, 126, 0, 36), (8, 4, 14, 0, 14))
    d.arm(L, (0, 4, 10, 0, 12), (1, 0, 40, 0, 20), (2.6, -34, 62, 0, 16), (4.2, -36, 66, 0, 14), (5.8, 0, 34, 0, 24), (8, 4, 10, 0, 12))
    d.step(R, (0, -2.4, 0, 0), (2, -2.0, 4.2, 1.0), (6, -2.4, 0, 1.0)).step(L, (0, 2.4, 0, 0))
    return d


def tired():
    d = Dance("tired", 16)
    # Zrýchlený dych sa počas oddychu upokojuje, ruka zotrie pot z čela.
    breath = lambda b: math.sin(2 * math.pi * b / 2)
    d.also("chest.rx", lambda b: 9 + 4 * breath(b)).also("hips.py", lambda b: 0.5 + 0.25 * breath(b)).also("neck.rx", lambda b: 6 - 3 * breath(b))
    d.k("hips.rz", (0, 5), (6, 5), (8, -5), (14, -5)).k("hips.px", (0, 0.9), (6, 0.9), (8, -0.9), (14, -0.9)).k("chest.rz", (0, -6), (6, -6), (8, 6), (14, 6))
    d.k("head.rx", (0, 14), (3, 10), (5, -6), (7, 4), (10, 16), (14, 12)).k("head.ry", (0, 0), (5, -10), (9, 16), (13, -8))
    d.arm(R, (0, 10, 16, 10, 30), (3, 30, 20, 20, 70), (4.5, 96, 26, 58, 112), (5.5, 98, 14, 68, 116), (6.5, 92, 34, 46, 108), (8.5, 10, 18, 10, 30), (14, 6, 14, 10, 24))
    d.arm(L, (0, -22, 42, 70, 92), (7, -22, 42, 70, 92), (9.5, 10, 14, 10, 26), (13, 10, 14, 10, 26), (15, -22, 42, 70, 92))
    d.step(R, (0, -2.8, 0.4, 0.4), (8, -2.4, -0.4, 0.6)).step(L, (1, 2.4, -0.4, 0.4), (7, 2.8, 0.4, 0.6))
    return d


def lute():
    d = Dance("lute", 16)
    d.also("hips.py", bounce(0.35)).also("hips.rz", sin(4, 3)).also("chest.rz", sin(4, -4)).also("neck.rz", sin(8, 7)).also("head.rx", bounce(7)).k("head.ry", (0, 12), (5, 18), (8, -10), (12, 20))
    d.also("chest.ry", lambda b: 10)
    d.k("lute.rz", (0, 62)).k("lute.ry", (0, 0)).k("lute.px", (0, -1.0)).k("lute.py", (0, 1.2)).k("lute.pz", (0, -1.4))
    # Pravá brnká po každej pol dobe, ľavá prebieha po hmatníku; obe držia miesto na nástroji.
    fret = [(0, 10.0), (2, 7.4), (4, 8.8), (6, 6.4), (8, 9.6), (10, 7.0), (12, 8.2), (14, 6.0)]
    turn = lambda b, p: ry(math.radians(10 + 0 * b)) @ np.array(p, float)

    def left(b):
        x = Dance("", 16).curve(fret, b % 16)
        return turn(b, [x, 6.6 - x * 0.53 + 0.8, -5.0]) + np.array([0, 0.55, 0])

    def right(b):
        s = math.sin(2 * math.pi * b)
        return turn(b, [-3.0, 9.0 + 1.7 * s, -6.4 - 0.5 * abs(s)]) + np.array([0, 0.55, 0])
    d.grab(L, left).grab(R, right)
    d.step(R, (0, -2.6, -1.2, 0), (1, -2.6, -1.2, 1.1), (2, -2.6, -1.2, 0), (3, -2.6, -1.2, 1.1), (4, -2.6, -1.2, 0), (5, -2.6, -1.2, 1.1), (6, -2.6, -1.2, 0), (7, -2.6, -1.2, 1.1), (8, -2.6, -1.2, 0), (9, -2.6, -1.2, 1.1), (10, -2.6, -1.2, 0), (11, -2.6, -1.2, 1.1), (12, -2.6, -1.2, 0), (13, -2.6, -1.2, 1.1), (14, -2.6, -1.2, 0), (15, -2.6, -1.2, 1.1))
    d.step(L, (0, 2.6, 0.6, 0))
    return d


def drum():
    d = Dance("drum", 16)
    d.also("hips.py", bounce(0.5)).also("head.rx", bounce(9)).also("chest.rz", sin(2, 3)).also("head.ry", sin(8, 16)).also("chest.rx", bounce(3))
    hits = {R: [0, 1, 2, 3, 3.5, 4, 5, 6, 7, 7.5, 8, 9, 10, 11, 12, 13, 13.5, 14, 15], L: [0.5, 1.5, 2.5, 4.5, 5.5, 6.5, 8.5, 9.5, 10.5, 11.5, 12.5, 14.5, 15.5]}
    for s in (R, L):
        for n, b in enumerate(hits[s]):
            lift = 34 if b % 4 != 0 else 62
            after = hits[s][(n + 1) % len(hits[s])] + (16 if n == len(hits[s]) - 1 else 0)
            d.arm(s, (b, 26, 12, 24, 58)).k(f"stick_{s}.rx", (b, 98))
            top = (b + (after - b) * 0.5) % 16
            d.arm(s, (top, 26 + lift * 0.45, 18, 16, 58 + lift * 0.6)).k(f"stick_{s}.rx", (top, 62))
        d.delay["arm_" + s] = d.delay["fore_" + s] = False
    d.step(R, (0, -3.0, 0.4, 0)).step(L, (0, 3.0, -0.4, 0))
    return d


def pour():
    d = Dance("pour", 24)
    d.k("chest.rx", (0, 4), (4, 12), (9, 12), (12, 3), (15, 10), (21, 10), (23, 4)).k("chest.ry", (0, 0), (4, 8), (9, 8), (12, 0), (15, -14), (17, 14), (19, -14), (21, 10)).k("head.rx", (0, 4), (4, 20), (9, 20), (12, -8), (15, 14), (21, 12)).k("head.ry", (0, 0), (4, 4), (9, 0), (12, 22), (14, 10), (18, -8))
    # Naleje z fľaše do pohára, podá ho a utrie pult.
    d.arm(R, (0, 28, 8, 10, 50), (3, 50, -2, 22, 52), (9, 50, -2, 22, 52), (11, 66, 12, 0, 22), (12.5, 66, 12, 0, 22), (14, 44, 14, 10, 40), (15, 50, 34, 0, 30), (16, 56, 4, 20, 32), (17, 50, 36, 0, 30), (18, 56, 4, 20, 32), (19, 50, 34, 0, 30), (21, 40, 10, 10, 46))
    d.arm(L, (0, 10, 12, 0, 40), (2, 40, 20, 10, 74), (3.5, 58, 22, 36, 64), (4.5, 60, 26, 50, 52), (8, 60, 26, 50, 52), (9, 50, 24, 30, 64), (11, 14, 14, 0, 44), (22, 10, 12, 0, 40))
    d.k("bottle.ry", (0, 0), (3.5, 10), (4.5, 96), (8, 106), (9, 10), (11, 0)).k("bottle.rx", (0, 50), (3.5, 120), (8, 112), (11, 58), (22, 52)).k("cup.rx", (0, 78), (3, 102), (9, 102), (11, 66), (12.5, 66), (15, 80), (21, 86))
    d.also("hips.py", sin(12, 0.2))
    d.step(R, (0, -2.6, 0, 0)).step(L, (0, 2.6, 0, 0))
    return d


def stand_guard():
    d = Dance("stand_guard", 24)
    d.also("chest.rx", lambda b: -3 + 1.3 * math.sin(2 * math.pi * b / 6)).also("hips.py", sin(6, 0.12))
    d.k("head.ry", (0, 0), (4, 0), (5, 34), (9, 34), (10.5, -8), (13, -8), (14, -40), (18, -38), (19.5, 0)).k("head.rx", (0, 3), (10, 3), (12, 8), (19, 3)).k("chest.ry", (0, 0), (5, 8), (10, 0), (14, -9), (19, 0))
    d.k("hips.px", (0, 0.7), (10, 0.7), (12, -0.7), (22, -0.7)).k("hips.rz", (0, 3), (10, 3), (12, -3), (22, -3)).k("chest.rz", (0, -3), (10, -3), (12, 3), (22, 3))
    # Prekrížené ruky držia tvar aj pri otáčaní trupu.
    def cross(side):
        def f(b):
            a = math.radians(d.value("chest.ry", b - 0.06))
            return ry(a) @ np.array([-SIGN[side] * 3.0, 5.6 if side == R else 6.8, -4.6 if side == R else -3.7]) + np.array([d.value("hips.px", b), 0.6, 0])
        return f
    d.grab(R, cross(R)).grab(L, cross(L))
    d.step(R, (0, -3.2, 0, 0)).step(L, (0, 3.2, 0, 0))
    return d


def talk():
    d = Dance("talk", 16)
    d.also("chest.rx", sin(6, 2)).also("hips.py", sin(8, 0.15)).k("hips.rz", (0, 4), (6, 4), (8, -4), (14, -4)).k("hips.px", (0, 0.8), (6, 0.8), (8, -0.8), (14, -0.8)).k("chest.rz", (0, -5), (6, -5), (8, 5), (14, 5))
    d.k("head.rx", (0, 4), (2, 10), (2.8, 0), (3.6, 9), (6, -4), (9, 8), (12, -8), (14, 3)).k("head.rz", (0, 6), (5, 8), (8, -8), (13, -6)).k("head.ry", (0, -6), (4, 8), (8, 4), (12, -10))
    d.arm(R, (0, 30, 12, 20, 84), (1.5, 44, 26, -10, 62), (3, 34, 14, 20, 90), (5, 52, 34, -20, 50), (6.5, 20, 14, 10, 60), (10, 16, 12, 10, 50), (13, 36, 16, 10, 80))
    d.arm(L, (0, -20, 40, 70, 92), (6, -20, 40, 70, 92), (8, 30, 14, 20, 80), (9.5, 48, 30, -15, 56), (11, 34, 12, 20, 92), (13, -18, 38, 66, 92))
    d.step(R, (0, -2.4, -0.8, 0), (7, -2.8, 0.2, 0.6), (15, -2.4, -0.8, 0.6)).step(L, (0, 2.4, 0.6, 0))
    return d


def write():
    d = Dance("write", 24)
    d.k("chest.rx", (0, 14), (15, 14), (17, 2), (21, 2), (23, 14)).k("head.rx", (0, 24), (14, 26), (16.5, -6), (20, -2), (23, 24)).k("head.ry", (0, 6), (7, -6), (8, 6), (14, -6), (17, 26), (20, -18), (23, 6))
    # Pero ide po riadku doprava a vráti sa.
    line = lambda b: (b % 7) / 7 if b < 14 else 0.0

    def hand(b):
        b %= 24
        p = np.array([-4.2 + 5.0 * line(b), 7.4 + 0.25 * math.sin(b * 16), -9.4])
        k = 1.0 if b < 14 else max(0.0, 1 - (b - 14)) if b < 22.5 else (b - 22.5) / 1.5
        return p, k
    d.grab(R, hand)
    d.k("quill.rx", (0, 72))
    d.arm(R, (0, 44, 6, 10, 50), (15, 58, 18, 30, 100), (21, 60, 18, 34, 104)).arm(L, (0, 40, 14, 40, 60))
    d.step(R, (0, -2.4, 0, 0)).step(L, (0, 2.4, 0, 0))
    return d


def clap():
    d = Dance("clap", 16)
    d.also("hips.py", bounce(0.5)).also("head.rx", bounce(6)).also("chest.rz", sin(4, 4)).also("head.rz", sin(8, 6)).also("chest.rx", lambda b: 2)

    def hand(side):
        def f(b):
            quick = 8 <= b % 16 < 12
            t = (b * (2 if quick else 1)) % 1.0
            gap = 0.7 + (3.0 if not quick else 2.0) * math.sin(math.pi * t) ** 0.7
            high = 2.0 * math.exp(-((b % 16 - 13.5) / 1.4) ** 2)
            return np.array([SIGN[side] * gap, 4.0 - high * 2.2 + d.value("hips.py", b), -8.4])
        return f
    d.grab(R, hand(R)).grab(L, hand(L))
    d.step(R, (0, -2.6, 0, 0)).step(L, (0, 2.6, 0, 0))
    return d


def sway():
    d = Dance("sway", 16)
    d.also("hips.py", bounce(0.35, 2)).also("hips.px", sin(4, 0.9)).also("hips.rz", sin(4, 4)).also("chest.rz", sin(4, -6, -0.03)).also("neck.rz", sin(4, 6, -0.06)).also("head.rx", bounce(5, 2)).also("head.ry", sin(16, 14))
    d.also("arm_r.rx", sin(4, 7)).also("arm_l.rx", sin(4, -7))
    d.arms((0, 8, 10, 10, 26), (8, 12, 14, 10, 34))
    d.step(R, (0, -2.6, 0.3, 0)).step(L, (0, 2.6, -0.3, 0))
    return d


def drink():
    d = Dance("drink", 14)
    d.k("chest.rx", (0, 2), (4, 0), (5.5, -9), (8, -10), (10, 3)).k("head.rx", (0, 4), (4, -4), (5.5, -24), (8, -28), (9.5, 8), (12, 0)).k("head.ry", (0, 14), (4, 0), (9, 0), (11, -16))
    d.arm(R, (0, 34, 12, 16, 84), (2, 38, 14, 16, 82), (4, 74, 18, 40, 104), (5.5, 84, 20, 44, 112), (8, 90, 20, 44, 114), (10, 40, 12, 16, 84), (11.2, 46, 20, 4, 66))
    d.arm(L, (0, 6, 12, 6, 24), (7, 10, 14, 6, 30)).also("hips.rz", sin(14, 3)).also("chest.rz", sin(14, -3))
    d.k("cup.rx", (0, 118), (2, 120), (4, 172), (5.5, 160), (8, 130), (10, 124), (11.2, 112))
    d.step(R, (0, -2.6, 0.2, 0)).step(L, (0, 2.6, -0.4, 0))
    return d


def laugh():
    d = Dance("laugh", 14)
    shake = lambda b: math.sin(2 * math.pi * b * 1.5) * (1 if b % 14 < 9 else max(0.0, 1 - (b % 14 - 9) / 2))
    d.k("chest.rx", (0, 4), (1.5, -16), (4, -18), (6, 20), (8.5, 22), (11, 4)).also("chest.rx", lambda b: 2.4 * shake(b)).k("head.rx", (0, 0), (1.5, -20), (4, -24), (6, 10), (8.5, 14), (11, 0)).also("head.rx", lambda b: 2.5 * shake(b)).also("hips.py", lambda b: 0.3 + 0.25 * shake(b))
    d.k("head.rz", (0, 0), (3, 8), (7, -7), (11, 0))
    d.arm(R, (0, 14, 12, 10, 40), (2, 30, 14, 62, 96), (5, 30, 14, 62, 96), (6.5, 50, 22, 0, 30), (7.2, 22, 16, 0, 44), (7.9, 50, 22, 0, 30), (8.6, 22, 16, 0, 44), (11, 14, 12, 10, 40))
    d.arm(L, (0, 10, 12, 10, 30), (2, 26, 12, 64, 92), (8, 30, 12, 64, 94), (11, 10, 12, 10, 30))
    d.step(R, (0, -2.6, 0.3, 0)).step(L, (0, 2.6, -0.3, 0))
    return d


def whisper():
    d = Dance("whisper", 14)
    d.k("chest.rz", (0, 0), (2, 15), (9, 17), (11, 0)).k("chest.ry", (0, 0), (2, 22), (9, 22), (11, 0)).k("neck.ry", (0, 0), (2, 24), (9, 24), (11, -6)).k("head.rx", (0, 2), (2, 8), (3, 4), (4, 9), (5, 4), (6, 9), (7, 4), (9, 8), (11, -4)).k("hips.px", (0, 0), (2, 1.0), (9, 1.0), (11, 0))
    d.arm(L, (0, 8, 12, 10, 30), (2, 100, 24, 40, 122), (9, 100, 24, 40, 122), (11, 8, 12, 10, 30)).arm(R, (0, 10, 10, 10, 30), (3, 20, 8, 30, 50), (11, 10, 10, 10, 30))
    d.step(R, (0, -2.6, 0, 0)).step(L, (0, 2.6, 0, 0))
    return d


def cheer():
    d = Dance("cheer", 8)
    d.also("hips.py", lambda b: 0.9 - 3.4 * max(0.0, math.sin(math.pi * b)) if b % 4 < 3 else 0.4)
    d.k("chest.rx", (0, 4), (0.5, -9), (3, -9), (3.6, 3), (4.5, -9), (7, -9), (7.6, 3)).k("head.rx", (0, 0), (0.5, -14), (3, -14), (3.6, 2), (4.5, -14), (7, -14)).also("head.ry", sin(8, 14))
    for o in (0, 4):
        d.arm(R, (o + 0, 60, 30, 20, 90), (o + 0.5, 10, 158, 10, 16), (o + 1.5, 10, 140, 10, 40), (o + 2.5, 10, 160, 10, 14), (o + 3.5, 50, 40, 20, 80)).arm(L, (o + 0, 60, 30, 20, 90), (o + 0.5, 10, 148, 10, 26), (o + 1.5, 10, 160, 10, 12), (o + 2.5, 10, 144, 10, 30), (o + 3.5, 50, 40, 20, 80))
    hop = lambda b: max(0.0, math.sin(math.pi * b)) * 1.6 if b % 4 < 3 else 0.0
    base = d.foot
    d.foot = lambda s, b: base(s, b) - np.array([0, hop(b), 0])
    return d


ALL = [wave, spin, steps, veil, lambda: pair(True), lambda: pair(False), bow, tired, lute, drum, pour, stand_guard, talk, write, clap, sway, drink, laugh, whisper, cheer]


# ---------------------------------------------------------------- zápis

def thin(times, values, tol):
    """Vynechá kľúče, ktoré leží na priamke medzi susedmi."""
    keep = {0, len(times) - 1}
    stack = [(0, len(times) - 1)]
    v = np.array(values)
    while stack:
        a, b = stack.pop()
        if b - a < 2:
            continue
        t = (np.array(times[a + 1:b]) - times[a]) / (times[b] - times[a])
        err = np.abs(v[a + 1:b] - (v[a] + (v[b] - v[a]) * t[:, None])).max(axis=1)
        i = int(err.argmax())
        if err[i] > tol:
            keep.add(a + 1 + i)
            stack += [(a, a + 1 + i), (a + 1 + i, b)]
    return sorted(keep)


def bake(d):
    GUESS.clear()
    frames = d.frames()
    times = [round(i * DT, 3) for i in range(len(frames))]
    bones = {}
    for bone in sorted(set().union(*[f.keys() for f in frames])):
        track = {}
        for key, name, tol, rest in (("r", "rotation", 0.5, 0), ("p", "position", 0.04, 0), ("s", "scale", 0.01, 1)):
            vals = [f[bone][key] for f in frames]
            if key == "p":
                vals = [[v[0], -v[1], v[2]] for v in vals]
            if all(abs(x - rest) < 1e-3 for v in vals for x in v):
                continue
            track[name] = {f"{times[i]:g}" if times[i] % 1 else f"{times[i]:.1f}": [round(x, 2 if key != "r" else 1) for x in vals[i]] for i in thin(times, vals, tol)}
        if track:
            bones[bone] = track
    return {"loop": True if d.loop else "hold_on_last_frame", "animation_length": round(d.beats * BEAT, 3), "bones": bones}, frames


def geometry(boxes):
    bones = []
    for name, (parent, (x, y, z)) in BONES.items():
        b = {"name": name, "pivot": [x, 24 - y, z]}
        if parent:
            b["parent"] = parent
        cs = []
        for bone, (cx, cy, cz), (w, h, dd), faces, grow in boxes:
            if bone != name:
                continue
            c = {"origin": [round(cx, 3), round(24 - cy - h, 3), cz], "size": [w, h, dd], "uv": {k: {"uv": v[:2], "uv_size": v[2:]} for k, v in faces.items()}}
            if grow:
                c["inflate"] = round(grow, 3)
            cs.append(c)
        if cs:
            b["cubes"] = cs
        bones.append(b)
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {"identifier": "geometry.dancer", "texture_width": 128, "texture_height": 64, "visible_bounds_width": 4, "visible_bounds_height": 4, "visible_bounds_offset": [0, 1, 0]}, "bones": bones}]}


def draw(frame, boxes, size=150, yaw=25):
    """Rýchly náhľad tvaru bez hry."""
    im = Image.new("RGB", (size, size), (58, 34, 40))
    g = ImageDraw.Draw(im)
    rig, view = Rig(frame), rx(math.radians(-14)) @ ry(math.radians(yaw))
    g.ellipse([size * 0.24, size * 0.80, size * 0.76, size * 0.94], fill=(80, 50, 54))
    quads = []
    for bone, (x, y, z), (w, h, dd), _, grow in boxes:
        if grow > 0 and bone != "skirt_low" or bone not in rig.m or bone.startswith(("cup", "bottle", "quill", "stick", "lute", "drum")) and bone not in SHOW or bone.startswith("ribbon") and bone not in frame:
            continue
        p = {(i, j, k): view @ (rig.point(bone, (x + w * i, y + h * j, z + dd * k)) - np.array([0, 12, 0])) for i in (0, 1) for j in (0, 1) for k in (0, 1)}
        base = {"head": (232, 190, 160), "hair": (90, 56, 34), "skirt": (170, 40, 70), "ribbo": (236, 176, 80), "arm_r": (190, 60, 90), "arm_l": (160, 46, 74), "leg_r": (90, 84, 110), "leg_l": (70, 66, 90), "shin_": (110, 80, 60), "fore_": (226, 184, 150)}.get(bone[:5], (180, 130, 70) if bone in SHOW else (150, 40, 66))
        for f, light in ((((0, 0, 0), (1, 0, 0), (1, 1, 0), (0, 1, 0)), 1.0), (((0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)), 0.6), (((0, 0, 0), (0, 0, 1), (0, 1, 1), (0, 1, 0)), 0.8), (((1, 0, 0), (1, 0, 1), (1, 1, 1), (1, 1, 0)), 0.75), (((0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)), 1.1), (((0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)), 0.5)):
            q = [p[c] for c in f]
            k = size / 44
            quads.append((np.mean([v[2] for v in q]), [(size / 2 + v[0] * k, size / 2 + v[1] * k) for v in q], tuple(min(255, int(c * light)) for c in base)))
    for _, q, c in sorted(quads, key=lambda e: -e[0]):
        g.polygon(q, fill=c, outline=tuple(int(v * 0.7) for v in c))
    return im


SHOW = set()


def main():
    boxes, p = cubes(), props()
    boxes += p.cubes
    args = sys.argv[1:]
    preview = Path(args[1]) if args[:1] == ["--nahlad"] else None
    out = {}
    for f in ALL:
        d = f()
        if preview and args[2:] and d.name not in args[2:]:
            continue
        out[d.name], frames = bake(d)
        if preview:
            SHOW.clear()
            SHOW.update({"lute": {"lute"}, "drum": {"drum", "stick_r", "stick_l"}, "pour": {"cup", "bottle"}, "drink": {"cup"}, "write": {"quill"}}.get(d.name, set()))
            n = 24
            sheet = Image.new("RGB", (8 * 150, 3 * 150))
            for i in range(n):
                sheet.paste(draw(frames[min(len(frames) - 1, i * (len(frames) - 1) // n)], boxes), (i % 8 * 150, i // 8 * 150))
            preview.mkdir(parents=True, exist_ok=True)
            sheet.save(preview / f"{d.name}.png")
    if preview:
        return
    geo, anim = RES / "geckolib/models/entity/dancer.geo.json", RES / "geckolib/animations/entity/dancer.animation.json"
    for path, data in ((geo, geometry(boxes)), (anim, {"format_version": "1.8.0", "animations": out})):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(data, separators=(",", ":"), ensure_ascii=False) + "\n")
        print(path.name, path.stat().st_size // 1024, "kB")
    p.im.save(RES.parents[5] / "economy/src/main/resources/assets/realms_economy/textures/entity/person/props.png")


if __name__ == "__main__":
    main()
