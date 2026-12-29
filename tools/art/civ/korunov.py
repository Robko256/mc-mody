#!/usr/bin/env python3
"""Stavby obchodného mesta (Korunov) z vlastných celých blokov `korun_*` (docs/civilization/41).

Použitie: python3 tools/art/civ/korunov.py [druh …]   (house, large_house, town_hall, bakery … bez mien všetky)
Domy majú vlastné priečelia (hrazdený, mešťanský, stupňovitý, kamenný). Verejné budovy, dielne a statky berú pôdorys, pracoviská a nábytok
z `verejne.py` a `osada.py`, ale steny, okná, oblúky, rímsy a strechy im kreslí trieda `Korun`. Predok je na juhu (+z).
"""
import sys, zlib
from concurrent.futures import ProcessPoolExecutor
import osada, verejne
from domy import D, OPP
from mesto import T
from osada import Budova

K = "realms_civilization:korun_"
SIDE = {"south": ("west", "east"), "north": ("west", "east"), "east": ("north", "south"), "west": ("north", "south")}
# druh: (stena, druhá stena, omietka hrazdenia, škridla, okenice/markíza)
LOOKS = {"town_hall": ("stone", "stone", "cream", "tile_plum", "blue"), "treasury": ("stone", "stone", "cream", "tile_plum", "blue"), "market": ("stone", "stone", "cream", "tile", "red"),
         "church": ("plaster_white", "plaster_white", "white", "tile_plum", "red"), "school": ("plaster_rose", "plaster_rose", "cream", "tile_plum", "blue"), "academy": ("stone", "stone", "cream", "tile_plum", "blue"),
         "infirmary": ("plaster_white", "plaster_white", "white", "tile", "red"), "guardhouse": ("stone", "stone", "cream", "tile_plum", "red"), "office": ("plaster_ochre", "plaster_ochre", "cream", "tile_plum", "blue"),
         "tavern": ("stone", "stone", "ochre", "tile", "gold"), "baths": ("plaster_white", "plaster_white", "white", "tile", "blue"), "arena": ("stone", "stone", "cream", "tile", "red"),
         "bakery": ("stone", "stone", "cream", "tile", "red"), "kitchen": ("stone", "stone", "white", "tile", "red"), "brewery": ("stone", "stone", "ochre", "tile_plum", "gold"), "smithy": ("stone", "stone", "white", "tile_plum", "blue"),
         "sawmill": ("stone", "stone", "ochre", "tile", "red"), "masonry": ("stone", "stone", "white", "tile", "blue"), "builder": ("stone", "stone", "cream", "tile", "blue"), "warehouse": ("stone", "stone", "white", "tile_plum", "red"),
         "farm": ("stone", "stone", "ochre", "tile", "red"), "forester": ("stone", "stone", "cream", "tile_plum", "red"), "mine": ("stone", "stone", "white", "tile_plum", "blue"), "port": ("stone", "stone", "white", "tile", "blue"), "shipyard": ("stone", "stone", "cream", "tile", "blue")}


class Korun(Budova):
    def __init__(self, focus, kind, x0, z0, x1, z1, look=None):
        super().__init__(focus, kind, x0, z0, x1, z1)
        a, b, self.pl, self.roof, self.accent = look or LOOKS.get(kind, ("stone", "stone", "cream", "tile", "red"))
        self.paint, self.paint2, self.cloth = K + a, K + b, "red"
        self.brick = K + "brick"
        self.awn = {"wine": "red"}.get(self.accent, self.accent); self.door_kind = {"red": "wine", "gold": "oak", "wine": "wine"}.get(self.accent, "blue")

    # ---- slovník
    def c(self, part):
        f = f"{K}frame_{self.pl}_"
        return {"ashlar": K + "stone", "ashlar_stairs": K + "smooth_stairs", "ashlar_slab": K + "smooth_slab", "ashlar_wall": K + "smooth_wall", "plaster": f"{K}plaster_{self.pl}",
                "frame": f + "cross", "frame_brace": f + "slash", "frame_brace_alt": f + "back", "frame_rails": f + "plain", "frame_posts": f + "plain", "frame_cross": f + "cross",
                "tile": K + self.roof, "tile_stairs": f"{K}{self.roof}_stairs", "tile_slab": f"{K}{self.roof}_slab", "door": f"{K}door_{self.door_kind}"}.get(part) or super().c(part)

    def log(self, axis="y"): return f"{K}beam[axis={axis}]"
    def st(self, mat, facing, top=False):
        return super().st(mat, facing, top) if not mat.endswith("smooth") else f"{K}smooth_stairs[facing={facing},half={'top' if top else 'bottom'},shape=straight]"
    def tile(self, facing, top=False): return super().tile(facing, top) if top else self.slope(facing)
    def slope(self, facing, part="slope", shape="straight"): return f"{K}{self.roof}_{part}[facing={facing},half=bottom,shape={shape}]"
    def ws(self, facing, top=False): return f"{K}boards_stairs[facing={facing},half={'top' if top else 'bottom'},shape=straight]"

    def box(self, x0, z0, x1, z1, y0, y1, wall, corner=K + "quoin"):
        wall = K + "stone" if wall == self.c("ashlar") else wall
        super().box(x0, z0, x1, z1, y0, y1, wall, K + "quoin" if corner is None or corner == T + "marble" else corner)

    def beam(self, x0, z0, x1, z1, y):
        super().beam(x0, z0, x1, z1, y)
        for z in (z0, z1): self.fill(x0, y, z, x1, y, z, K + "joists")

    def gate(self, x, y, z, hinge="left"):
        for h in ("lower", "upper"): self.put(x, y + (h == "upper"), z, f"{self.c('door')}[facing=north,half={h},hinge={hinge},open=false,powered=false]")

    def bay(self, c, y, z, h=3, open=False, f="south", sill=None):
        """Pole na tri bloky: kamenné okná s oblúkom, nad nimi hladký preklad; otvorené pole má skutočný oblúk z hladkých klinov."""
        a, b = SIDE[f]
        for d in (-1, 0, 1):
            x, zz = (c + d, z) if f in ("south", "north") else (z, c + d)
            for j in range(h):
                if open: self.put(x, y + j, zz, None)
                elif j == 0 and sill: self.put(x, y, zz, K + "smooth")
                else: self.add("window", x, y + j, zz, f)
            self.put(x, y + h, zz, (f"{K}stone_slope[facing={a if d < 0 else b},half=top,shape=straight]" if d else K + "smooth_slab[type=top]") if open else K + ("smooth" if d else "carved"))

    # ---- strechy: hladký sklon, žiadne schody
    def gable(self, x0, z0, x1, z1, y, axis="z", wall="timber", over=1, trim=True):
        a0, a1, b0, b1 = (x0, x1, z0, z1) if axis == "z" else (z0, z1, x0, x1)
        lo, hi = ("east", "west") if axis == "z" else ("south", "north")
        at = (lambda a, b: (a, b)) if axis == "z" else (lambda a, b: (b, a))
        l, r, h = a0 - 1, a1 + 1, y; face = self.gable_face(y)
        while l <= r:
            for b in range(b0 - over, b1 + over + 1):
                x, z = at(l, b)
                if l == r: self.put(x, h, z, f"{K}{self.roof}_slab[type=bottom]")
                else: self.put(x, h, z, self.slope(lo)); x, z = at(r, b); self.put(x, h, z, self.slope(hi))
            for b in (b0, b1):
                for a in range(max(l + 1, a0), min(r - 1, a1) + 1):
                    if h == y: continue
                    x, z = at(a, b); self.put(x, h, z, face(a, h, b) if wall == "timber" else self.c("plaster") if wall == "plaster" else wall)
            if h > y and over:                                              # štítová doska: pod presahom ide rovná šikmá lišta, nie zuby
                for b in (b0 - over, b1 + over):
                    x, z = at(l, b); self.put(x, h - 1, z, K + "boards" if l == r else f"{K}boards_slope[facing={hi},half=top,shape=straight]")
                    if l != r: x, z = at(r, b); self.put(x, h - 1, z, f"{K}boards_slope[facing={lo},half=top,shape=straight]")
            l += 1; r -= 1; h += 1
        return y + (a1 - a0 + 2) // 2

    def pitched(self, y, wall, z1, over=1, tile=None):
        top = self.gable(self.x0, self.z0, self.x1, z1, y, "z", "plaster", over)
        for z in (self.z0, z1):
            for x in range(self.x0, self.x1 + 1):
                for h in range(y + 1, y + 1 + min(x - self.x0, self.x1 - x)): self.put(x, h, z, wall(x, h, z) if callable(wall) else wall)
        return top

    def low(self, y, wall):
        """Štít do ulice s rímsou pod ním (namiesto plochého tympanónu)."""
        return self.gable(self.x0, self.z0, self.x1, self.z1, y - 1, "z", wall)

    def pyramid(self, x0, z0, x1, z1, y, steep=False, finial=True):
        h = y; parts = ("steep_low", "steep_high") if steep else ("slope",)
        while x0 <= x1 and z0 <= z1:
            if x0 == x1 or z0 == z1:
                self.fill(x0, h, z0, x1, h, z1, f"{K}{self.roof}_slab[type=bottom]"); break
            for k, p in enumerate(parts):
                for x in range(x0 + 1, x1): self.put(x, h + k, z1, self.slope("north", p)); self.put(x, h + k, z0, self.slope("south", p))
                for z in range(z0 + 1, z1): self.put(x0, h + k, z, self.slope("east", p)); self.put(x1, h + k, z, self.slope("west", p))
                for x, z, f in ((x0, z0, "east"), (x0, z1, "north"), (x1, z1, "west"), (x1, z0, "south")): self.put(x, h + k, z, self.slope(f, p, "outer_right"))
            x0 += 1; x1 -= 1; z0 += 1; z1 -= 1; h += len(parts)
        return h

    def hip(self, x0, z0, x1, z1, y, finial=True, step=1): return self.pyramid(x0 - 1, z0 - 1, x1 + 1, z1 + 1, y)
    def spire(self, x0, z0, x1, z1, y): return self.pyramid(x0 - 1, z0 - 1, x1 + 1, z1 + 1, y, True)
    def dome(self, cx, cz, R, H, y):
        r = int(R); return self.pyramid(cx - r - 1, cz - r - 1, cx + r + 1, cz + r + 1, y, self.kind == "church")

    def chimney(self, x, z, y0, y1, side=None):
        self.fill(x, y0, z, x, y1, z, K + "brick"); self.put(x, y1 + 1, z, K + "chimney")

    def dormer(self, x, y, z=0):
        """Vikier so stredom x na južnom svahu; y = výška strechy v rovine z."""
        pl = self.c("plaster") if "plaster" not in self.paint else self.paint; s = lambda *a: self.put(*a)
        for a in (-1, 1): self.fill(x + a, y, z, x + a, y + 1, z, pl); s(x + a, y + 1, z - 1, pl)
        s(x, y, z, f"{K}window_white[facing=south]"); s(x, y + 1, z, f"{K}window_white[facing=south]"); s(x, y + 1, z - 1, None); s(x, y + 3, z - 2, self.c("tile_slab") + "[type=bottom]")
        for c in range(z - 1, z + 2):
            s(x - 1, y + 2, c, self.slope("east")); s(x + 1, y + 2, c, self.slope("west"))
            s(x, y + 2, c, K + "boards" if c <= z else self.c("tile_slab") + "[type=top]"); s(x, y + 3, c, self.c("tile_slab") + "[type=bottom]")

    def pile(self, x, z, n, axis="z"):
        for i in range(n):
            a, b = (x, z + i) if axis == "z" else (x + i, z); s = f"{self.wood}_log[axis={'x' if axis == 'z' else 'z'}]"
            self.put(a, 0, b, s)
            if 0 < i < n and i % 3: self.put(a, 1, b, s)

    def rugs(self, x0, z0, x1, z1, y):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1): self.soft(x, y, z, "red_carpet")

    # ---- domy
    def win(self, x, y, h, kind, z=0, f="south", box=False):
        for j in range(h): self.put(x, y + j, z, f"{K}window_{kind}[facing={f}]")
        if box: self.soft(x, y, z + 1, f"{K}flowerbox[facing=south]")

    def around(self, kind, levels, xs=()):
        """Okná v bokoch a vzadu."""
        for y in levels:
            for z in (self.z0 + 2, self.z0 + 6): self.win(self.x0, y, 2, kind, z, "west"); self.win(self.x1, y, 2, kind, z, "east")
            for x in xs: self.win(x, y, 2, kind, self.z0, "north")

    def entry(self, x):
        self.door_at = x; self.door("south", x, 0, 0); self.put(x, 2, 0, f"{K}window_stone[facing=south]"); self.put(x, 3, 0, K + "carved")
        self.hang("lantern", x + (1 if x < 2 else -1), 2, 1)

    # ---- preklad hotovej stavby
    def fit(self):
        super().fit()
        B = self.B; name = lambda c: B.get(c, "").split("[")[0]; f_of = lambda s: s.split("facing=")[1].split(",")[0].rstrip("]")
        W, F = self.wood, self.floor
        whole = {T + "marble": "smooth", T + "paving": "flags", T + "marble_slab": "smooth_slab", T + "marble_stairs": "smooth_stairs", T + "paving_stairs": "flags_stairs", T + "cornice": "cornice", T + "mosaic": "carved",
                 T + "balustrade": "smooth_wall", W + "_planks": "boards", F + "_planks": "boards", W + "_stairs": "boards_stairs", F + "_stairs": "boards_stairs", W + "_slab": "boards_slab", F + "_slab": "boards_slab", "bamboo_mosaic": "boards", "dirt_path": "flags", T + "door": "door_" + self.door_kind,
                 "waxed_cut_copper": self.roof, "waxed_cut_copper_slab": self.roof + "_slab", "waxed_cut_copper_stairs": self.roof + "_slope"}
        if self.kind in ("farm", "forester", "mine", "sawmill"): whole.pop("dirt_path")
        for c, s in list(B.items()):
            if s == "gravel" and c[1] == -1: B[c] = "coarse_dirt" if (c[0], 0, c[2]) in B else "dirt_path"
        for c, s in sorted(B.items()):
            n, x, y, z = name(c), *c
            if n == T + "glazing": 
                low = c
                while name((x, low[1] - 1, z)) == T + "glazing" or name((x, low[1] - 1, z)) == K + "shopfront": low = (x, low[1] - 1, z)
                shop = name((x, low[1] - 1, z)).endswith("_planks") and low[1] == 1 or name((x, 0, z)) == K + "shopfront"
                f = f_of(s); B[c] = f"{K}{'shopfront' if shop else 'window_stone'}[facing={f}]"
                if shop and name((x, 0, z)).endswith("_planks"): B[x, 0, z] = f"{K}shopfront[facing={f}]"
            elif n in (T + "window", T + "casement"): B[c] = f"{K}window_{'stone' if n.endswith('window') else 'wood'}[facing={f_of(s)}]"
            elif n in (T + "column", T + "pillar"): B[c] = K + "pillar[axis=y]"
            elif n == T + "arch": B[c] = K + ("smooth" if c[0] % 2 else "carved")
            elif n == T + "arcade": B[c] = K + "smooth"
            elif n.startswith(T + "awning_"): B[c] = f"{K}awning_{self.awn}[facing={f_of(s)}]"
            elif n.startswith(T + "banner_") and "teal" in n: B[c] = s.replace("teal", "red")
        for c, s in sorted(B.items()):
            n = name(c); st = s[len(n):]
            if n in whole:
                if n == T + "balustrade" or n == T + "cornice" or n == T + "mosaic": st = ""
                B[c] = K + whole[n] + st
        for c, s in sorted(B.items(), reverse=True):                       # truhlík patrí pred spodok okna, nie pod neho
            if name(c) == T + "flower_box":
                f = f_of(s); del B[c]; up = (c[0], c[1] + 1, c[2])
                if up not in B: B[up] = f"{K}flowerbox[facing={f}]"
        solid = lambda q: name(q).startswith(K) and not any(t in name(q) for t in ("window", "slope", "slab", "steep", "door", "shop", "wall", "joists", "beam", "cornice", "crest", "clock"))
        for c, s in sorted(B.items()):                                      # hodiny a erb: deväť celých blokov v stene
            n = name(c)
            if n not in (T + "tower_clock", T + "medallion", T + "clock"): continue
            f = f_of(s); dx, dz = D[f]; x, y, z = c[0] - dx, c[1], c[2] - dz; a, b = {"south": (1, 0), "north": (-1, 0), "east": (0, -1), "west": (0, 1)}[f]
            grid = [(x + a * (i % 3 - 1), y + 1 - i // 3, z + b * (i % 3 - 1)) for i in range(9)]
            if all(map(solid, grid)):
                del B[c]
                for i, q in enumerate(grid): B[q] = f"{K}{'crest' if n.endswith('medallion') else 'clock'}_{i}[facing={f}]"
        for c, s in B.items():                                              # okno sa spája na výšku
            n = name(c)
            if "korun_window" not in n and "korun_shopfront" not in n: continue
            same = lambda q: name(q) == n and f_of(B[q]) == f_of(s)
            a, b = same((c[0], c[1] - 1, c[2])), same((c[0], c[1] + 1, c[2]))
            B[c] = f"{n}[facing={f_of(s)},part={2 if a and b else 3 if a else 1 if b else 0}]"

    def yard(self, x0, z0, x1, z1):
        super().yard(x0, z0, x1, z1)
        for c, s in list(self.B.items()):                                   # medzi domami mesta je dlažba, zeleň len v truhlíkoch
            if s == "grass_block": self.B[c] = K + "flags"
            elif c[1] == 0 and (c[0], -1, c[2]) in self.B and any(t in s for t in ("tulip", "short_grass", "dandelion", "azalea_leaves", "fern")) and "potted" not in s: self.B.pop(c)

    def lot(self, plants=True):
        for x in range(self.x0 - 1, self.x1 + 2):
            for z in range(self.z0 - 1, self.z1 + 4):
                if (x, -1, z) not in self.B: self.put(x, -1, z, K + "flags")
        for x in (self.x0, self.x1): self.soft(x, 0, 2, f"{T}pedestal[facing=south]") if plants else None

    def save(self, door):
        kind, suffix = self.kind, getattr(self, "letter_k", "k")
        SHARED, verejne.SHARED = verejne.SHARED, ()
        orig = verejne.save; files = {}
        def rename(pid, B): return orig(pid.removesuffix("_m") + "_" + suffix, B)
        dom = verejne.Dom
        verejne.save, verejne.Dom = rename, lambda pid, *a, **k: dom(pid.removesuffix("_m") + "_" + suffix, *a, **k)
        try: pid, row = super().save(door)
        finally: verejne.save, verejne.Dom, verejne.SHARED = orig, dom, SHARED
        new = pid.removesuffix("_m") + "_" + suffix
        return new, new + row[len(pid):]


# ---------------------------------------------------------------- domy
def base(d, wall, sokel=True):
    d.floors(d.x0 + 1, d.z0 + 1, d.x1 - 1, -1, -1); d.fill(d.x0, -1, d.z0, d.x1, -1, d.z0, K + "stone"); d.fill(d.x0, -1, 0, d.x1, -1, 0, K + "stone")
    for x in (d.x0, d.x1): d.fill(x, -1, d.z0, x, -1, 0, K + "stone")
    d.box(d.x0, d.z0, d.x1, 0, 0, 3, wall)
    if sokel:
        for x in range(d.x0 + 1, d.x1):
            for z in (d.z0, 0): d.put(x, 0, z, K + "rubble")
        for x in (d.x0, d.x1): d.fill(x, 0, d.z0 + 1, x, 0, -1, K + "rubble")


def inside(d):
    d.up(d.big); d.living(); d.sleep(5, 3)
    if d.big: d.sleep(9, 2)
    for y in (4, 8) if d.big else (4, 8):
        for x, z in ((0, -3), (0, d.z0 + 3)):
            if name_at(d, x, y, z) and (x, y - 1, z) not in d.B: d.lamp(x, y, z)


    attic(d)


def attic(d):
    """Rebrík na povalu: opiera sa o múr bez okna, hore sa pri ňom dá vystrieť. Na povale je svetlo a truhlica."""
    top = 12 if d.big else 8; B = d.B; best = None
    free = lambda x, y, z: (x, y, z) not in B
    for x in range(d.x0 + 1, d.x1):
        for z in range(d.z0 + 1, 0):
            for f, (dx, dz) in {"east": (1, 0), "west": (-1, 0), "south": (0, 1)}.items():
                back = [name_at(d, x - dx, y, z - dz) for y in range(top - 3, top)]
                if not all(b and not any(t in b for t in ("window", "bed", "ladder", "door", "stairs", "fence", "slab")) for b in back) or not all(free(x, y, z) and free(x + dx, y, z + dz) for y in range(top - 3, top)): continue
                if free(x, top - 4, z) or free(x + dx, top - 4, z + dz) or not all(free(x + a * dx, top + k, z + a * dz) for a in (0, 1) for k in (1, 2)): continue
                room = next(k for k in range(1, 12) if not free(x, top + k, z)); near = -abs(z - (d.z0 // 2)) * .1
                if best is None or room + near > best[0]: best = (room + near, x, z, f, dx, dz)
    if not best: print("  bez rebríka na povalu:", d.kind); return
    _, x, z, f, dx, dz = best
    for y in range(top - 3, top + 1): d.put(x, y, z, f"ladder[facing={f}]")
    cx, cz = 0, d.z0 // 2
    for a, b in ((cx, cz), (cx + 1, cz), (cx, cz + 1), (cx - 1, cz)):
        if free(a, top + 1, b) and (a, b) not in ((x, z), (x + dx, z + dz)): d.put(a, top + 1, b, "lantern"); break


def name_at(d, x, y, z): return d.B.get((x, y, z), "")


def hrazdeny(d, steep=False):
    """Hrazdený dom so štítom: kamenné prízemie, poschodia vysunuté o blok nad ulicu."""
    x0, x1 = d.x0, d.x1; base(d, K + "stone"); d.fill(x0, 3, 0, x1, 3, 0, K + "carved"); d.entry(x1 - 2 if d.big else 2)
    for x in ((-4, -3, 0, 1) if d.big else (-2, -1)): d.win(x, 1, 2, "stone", box=True)
    d.around("wood", (1,)); levels = (5, 9) if d.big else (5,)
    glass = (-4, -3, 0, 3, 4) if d.big else (-2, 2)
    for y in levels:
        d.beam(x0, d.z0, x1, 1, y - 1); d.deck(x0, d.z0, x1, 1, y - 1); d.walls(x0, d.z0, x1, 1, y, y + 2, "timber")
        for x in range(x0 + 1, x1):
            g = x in glass; how = "slash" if x < 0 else "back"
            for k in range(3): d.put(x, y + k, 1, d.c("frame") if g and k == 0 else d.c("frame_rails") if k == 1 else d.c({"slash": ("frame_brace", 0, "frame_brace_alt"), "back": ("frame_brace_alt", 0, "frame_brace")}[how][k]))
            if g: d.win(x, y + 1, 2, "wood", 1, box=y == 5)
        for z in (d.z0 + 2, d.z0 + 6): d.win(x0, y + 1, 2, "wood", z, "west"); d.win(x1, y + 1, 2, "wood", z, "east")
        for x in (-2, 2): d.win(x, y + 1, 2, "wood", d.z0, "north")
    top = levels[-1] + 3; d.beam(x0, d.z0, x1, 1, top); d.deck(x0, d.z0, x1, 1, top)
    def face(x, h, z):
        k = h - top
        if abs(x) == x1 - k: return d.c("frame_brace" if x < 0 else "frame_brace_alt")
        return d.c("frame") if k % 3 == 0 else d.c("frame_rails")
    ridge = d.pitched(top, face, 1)
    for x in ((-1, 1) if d.big else (0,)): d.win(x, top + 1, 2, "wood", 1)
    d.chimney(x1 - 2, d.z0 + 2, top + 1, ridge + 1); inside(d); d.lot()


def mestan(d, shutter=None, vine=False, base_wall=None):
    """Mešťanský dom: farebná omietka, nárožné kvádre, okenice, rímsa a vikiere, odkvap do ulice."""
    x0, x1, P = d.x0, d.x1, d.paint; base(d, base_wall or K + "stone"); d.entry(0 if d.big else 2)
    for x in ((-4, -3, 3, 4) if d.big else (-2, -1)): d.win(x, 1, 2, "stone", box=True)
    levels = (5, 9) if d.big else (5,); top = levels[-1] + 3; d.around("white", (1,))
    d.box(x0, d.z0, x1, 0, 4, top, P); d.fill(x0, 4, 0, x1, 4, 0, K + "smooth")
    for y in levels:
        d.floors(x0 + 1, d.z0 + 1, x1 - 1, -1, y - 1)
        for x in ((-4, 0, 4) if d.big else (-2, 2)):
            d.win(x, y, 2, "white", box=y == 5)
            if shutter:
                for e in (-1, 1):
                    for k in (0, 1): d.put(x + e, y + k, 1, f"{K}shutter_{shutter}[facing=south]")
        d.around("white", (y,), (-2, 2))
    if vine:
        for a, y0, y1 in ((x0, 0, 8), (x0 + 1, 3, 5), (x0 + 1, 7, 9)):
            for y in range(y0, y1): d.soft(a, y, 1, K + "vine[facing=south]")
    d.fill(x0, top, 0, x1, top, 0, K + "cornice"); d.fill(x0, top, d.z0, x1, top, d.z0, K + "cornice"); d.floors(x0 + 1, d.z0 + 1, x1 - 1, -1, top)
    ridge = d.gable(x0, d.z0, x1, 0, top, "x", P)
    for x in ((-3, 3) if d.big else (0,)): d.dormer(x, top + 1)
    d.chimney(x1 - 1, d.z0 + 3, top + 2, ridge + 1); inside(d); d.lot()


def stupnovity(d, mat):
    """Dom so stupňovitým štítom: vysoké kamenné okná, na stupňoch svetlé dosky."""
    x0, x1 = d.x0, d.x1; base(d, K + "smooth", True); d.entry(x0 + 2); d.fill(x0, 3, 0, x1, 3, 0, K + "carved")
    for x in ((-1, 0, 3, 4) if d.big else (1, 2)): d.win(x, 1, 2, "stone", box=True)
    for x in (x0, x1): d.fill(x, 1, d.z0 + 1, x, 3, -1, mat)
    d.fill(x0 + 1, 1, d.z0, x1 - 1, 3, d.z0, mat); d.around("stone", (1,)); levels = (5, 9) if d.big else (5,); top = levels[-1] + 3
    d.box(x0, d.z0, x1, 0, 4, top, mat)
    for y in levels:
        d.fill(x0, y - 1, 0, x1, y - 1, 0, K + "smooth"); d.floors(x0 + 1, d.z0 + 1, x1 - 1, -1, y - 1)
        for x in ((-4, -2, 0, 2, 4) if d.big else (-2, 0, 2)): d.win(x, y, 3 if y == 5 else 2, "stone")
        d.around("stone", (y,), (-2, 2))
    d.fill(x0, top, 0, x1, top, 0, K + "cornice"); d.floors(x0 + 1, d.z0 + 1, x1 - 1, -1, top)
    ridge = d.gable(x0, d.z0, x1, 0, top, "z", mat, 0)
    for x in (x0 - 1, x1 + 1): d.put(x, top, 0, None)
    for x in range(x0, x1 + 1):
        m = min(x - x0, x1 - x); t = top + 1 + m + (m == x1); d.fill(x, top + 1, 0, x, t, 0, mat); d.put(x, t + 1, 0, K + "smooth_slab[type=bottom]")
    for x in ((-2, 0, 2) if d.big else (0,)): d.win(x, top + 2, 2, "stone")
    d.chimney(x1 - 1, d.z0 + 2, top + 2, ridge); inside(d); d.lot()


def palac(d):
    """Kamenný dom bohatých: vysoké trojice okien, zlatá rímsa, erb nad vchodom."""
    x0, x1 = d.x0, d.x1; S = K + "stone"; base(d, S); d.entry(0)
    for x in (-2, 2): d.fill(x, 0, 0, x, 3, 0, K + "pillar[axis=y]")
    for c in (-4, 4):
        for x in (c - 1, c, c + 1): d.win(x, 1, 2, "stone", box=True)
    d.box(x0, d.z0, x1, 0, 4, 12, S); d.fill(x0, 4, 0, x1, 4, 0, K + "carved"); d.fill(x0, 8, 0, x1, 8, 0, K + "smooth"); d.around("stone", (1,))
    for y in (5, 9):
        d.floors(x0 + 1, d.z0 + 1, x1 - 1, -1, y - 1); d.around("stone", (y,), (-2, 2))
        for c in (-4, 4):
            for x in ((c - 1, c, c + 1) if y == 5 else (c - 1, c + 1)): d.win(x, y, 3 if y == 5 else 2, "stone")
    for i in range(9): d.put(i % 3 - 1, 7 - i // 3, 0, f"{K}crest_{i}[facing=south]")
    for x in (-1, 1): d.win(x, 9, 2, "stone")
    d.fill(x0, 12, 0, x1, 12, 0, K + "cornice"); d.fill(x0, 12, d.z0, x1, 12, d.z0, K + "cornice"); d.floors(x0 + 1, d.z0 + 1, x1 - 1, -1, 12)
    ridge = d.gable(x0, d.z0, x1, 0, 12, "x", S); d.dormer(-3, 13); d.dormer(3, 13); d.chimney(x1 - 1, d.z0 + 3, 14, ridge + 1); inside(d); d.lot()


HOMES = {("house", "ka"): (("stone", "stone", "cream", "tile", "wine"), hrazdeny, {}), ("house", "kb"): (("plaster_blue", "stone", "white", "tile_plum", "blue"), mestan, dict(shutter="blue")),
         ("house", "kc"): (("brick", "stone", "cream", "tile", "blue"), stupnovity, dict(mat=K + "brick")), ("house", "kd"): (("plaster_rose", "stone", "cream", "tile", "wine"), mestan, dict(shutter="wine", vine=True)),
         ("large_house", "ka"): (("stone", "stone", "white", "tile_plum", "blue"), hrazdeny, {}), ("large_house", "kb"): (("plaster_ochre", "stone", "cream", "tile", "wine"), mestan, dict(shutter="wine")),
         ("large_house", "kc"): (("stone", "stone", "cream", "tile_plum", "gold"), palac, {}), ("large_house", "kd"): (("plaster_rose", "stone", "ochre", "tile", "wine"), stupnovity, dict(mat=K + "plaster_rose"))}


# ---------------------------------------------------------------- čo má mať budova navyše
def school(d):
    for c in [c for c in d.B if c[1] >= 14 and abs(c[0]) <= 2 and -8 <= c[2] <= -4 and "slope" not in d.B[c] and "tile" not in d.B[c]]: d.B.pop(c)
    y = max(c[1] for c in d.B if "slab" in d.B[c] and c[0] == 0)
    d.box(-1, -7, 1, -5, y - 1, y, K + "smooth"); d.pillars((-1, 1), (-7, -5), y + 1, y + 2, K + "smooth"); d.fill(-1, y + 3, -7, 1, y + 3, -5, K + "boards"); d.put(0, y + 2, -6, "bell[attachment=ceiling,facing=north,powered=false]"); d.put(0, y, -6, K + "boards")
    d.pyramid(-2, -8, 2, -4, y + 4, True)


EXTRA = {"school": school}
ALL = {**osada.KINDS, **verejne.KINDS}


def build(job):
    kind, letter = job
    if letter:
        look, fn, more = HOMES[kind, letter]; big = kind == "large_house"
        d = Korun("trade", kind, *((-6, -9, 6, 0) if big else (-4, -8, 4, 0)), look); d.big, d.letter_k = big, letter; fn(d, **more); return d.save((d.door_at, 0, 0))
    osada.Budova = verejne.Stavba = Korun                                   # pôdorys a vnútro z pôvodného nástroja, vzhľad odtiaľto
    d, door = ALL[kind]("trade")
    if kind in EXTRA: EXTRA[kind](d)
    return d.save(door)


def main():
    want = sys.argv[1:]
    jobs = [j for j in HOMES] + [(k, "") for k in ALL if k != "cemetery"]
    with ProcessPoolExecutor(4) as pool: rows = dict(pool.map(build, [j for j in jobs if not want or j[0] in want]))
    lst, stare = verejne.RES / "stavby.txt", verejne.RES / "stare.txt"
    out, gone, done = [], [], set()
    for l in lst.read_text().splitlines():
        f = l.split(" ")
        mine = [r for r in rows.values() if f[1] == "trade" and r.split(" ")[2] == f[2]]
        if not mine: out.append(l); continue
        if f[0] not in rows: gone.append(l)
        if f[2] not in done: done.add(f[2]); out += mine
    known = {l.split(" ")[0] for l in stare.read_text().splitlines()}
    gone = [l for l in gone if l.split(" ")[0] not in known]
    if gone: stare.write_text(stare.read_text().rstrip("\n") + "\n" + "\n".join(gone) + "\n")
    lst.write_text("\n".join(out) + "\n")


if __name__ == "__main__": main()
