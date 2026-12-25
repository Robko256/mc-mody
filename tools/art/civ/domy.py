#!/usr/bin/env python3
"""Vlastné obytné domy osady (docs/civilization/29): malý a rodinný dom pre šesť zameraní, návrh REALMS bez cudzích plánov.

Použitie: python3 tools/art/civ/domy.py [zameranie …]
Zapisuje plány `<zameranie>_house2.txt` a `<zameranie>_large_house2.txt` a ich riadky v `stavby.txt`. Predok je na juhu (+z),
bod (0, 0, 0) je prvý blok nad trávou. Spoje plotov, tabúľ a rohy schodov dopočíta hra pri stavaní (BuildService.put).
"""
import sys, zlib
from pathlib import Path
import kontrola

RES = Path(__file__).resolve().parents[3] / "civilization/src/main/resources/data/realms_civilization/stavby"
D = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
OPP = {"north": "south", "south": "north", "west": "east", "east": "west"}
# drevo trámov, dlážka, posteľ, koberec, kvety, živý plot
T = {"craft": ("spruce", "spruce", "orange", "brown", ("poppy", "dandelion", "oxeye_daisy"), "oak_leaves"),
     "trade": ("oak", "oak", "red", "orange", ("red_tulip", "orange_tulip", "dandelion"), "azalea_leaves"),
     "finance": ("dark_oak", "dark_oak", "green", "green", ("white_tulip", "lily_of_the_valley", "allium"), "flowering_azalea_leaves"),
     "university": ("spruce", "birch", "purple", "purple", ("cornflower", "allium", "pink_tulip"), "birch_leaves"),
     "harbor": ("dark_oak", "spruce", "blue", "light_blue", ("oxeye_daisy", "azure_bluet", "cornflower"), "spruce_leaves"),
     "industry": ("dark_oak", "spruce", "gray", "gray", ("dandelion", "azure_bluet", "poppy"), "oak_leaves")}
POTS = {"craft": "poppy", "trade": "red_tulip", "finance": "white_tulip", "university": "allium", "harbor": "cornflower", "industry": "dandelion"}


class Dom:
    def __init__(self, key, big):
        self.key, self.big, self.B = key, big, {}
        self.wood, self.floor, self.bed, self.rug, self.flowers, self.hedge = T[key]

    # ---- bloky
    def c(self, part): return f"realms_economy:city_{self.key}_{part}"
    def put(self, x, y, z, s):
        if s is None: self.B.pop((x, y, z), None)
        else: self.B[x, y, z] = s
    def soft(self, x, y, z, s):
        if (x, y, z) not in self.B: self.B[x, y, z] = s
    def fill(self, x0, y0, z0, x1, y1, z1, s):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(y0, y1 + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1): self.put(x, y, z, s)
    def log(self, axis="y"): return f"{self.wood}_log[axis={axis}]"
    def st(self, mat, facing, top=False): return f"{mat}_stairs[facing={facing},half={'top' if top else 'bottom'},shape=straight]"
    def tile(self, facing, top=False): return self.st(self.c("tile"), facing, top)
    def ash(self, facing, top=False): return self.st(self.c("ashlar"), facing, top)
    def ws(self, facing, top=False): return self.st(self.wood, facing, top)
    def trap(self, facing, half="bottom", open=True): return f"{self.wood}_trapdoor[facing={facing},half={half},open={str(open).lower()},powered=false]"
    def fence(self): return self.wood + "_fence"

    # ---- steny
    def walls(self, x0, z0, x1, z1, y0, y1, kind, skip=()):
        """Obvodové steny; kind: stone, timber, plaster, board. Rohy a stĺpy po štyroch blokoch sú trámy."""
        for f in D:
            if f in skip: continue
            n = (x1 - x0) if f in ("north", "south") else (z1 - z0)
            for k in range(n + 1):
                x, z = (x0 + k, z1 if f == "south" else z0) if f in ("north", "south") else (x1 if f == "east" else x0, z0 + k)
                for y in range(y0, y1 + 1): self.put(x, y, z, self.cell(kind, k, n, y - y0, y1 - y0))

    def cell(self, kind, k, n, r, h):
        corner, m = k in (0, n), k % 4 if n % 4 == 0 else (0 if k in (0, n) else 1 + (k - 1) % 3)
        if kind == "stone": return self.c("ashlar")
        if kind == "quoin": return self.c("ashlar") if corner and r % 2 == 0 or r == 0 else self.c("plaster")
        if corner or kind == "timber" and m == 0: return self.log()
        if kind == "board": return self.floor + "_planks"
        if kind == "plaster": return self.c("plaster")
        if r == 0: return self.c({1: "frame_brace", 2: "frame", 3: "frame_brace_alt"}[m])
        if r == h: return self.c("frame_rails")
        return self.c("frame_posts") if m == 2 else self.c("plaster")

    def beam(self, x0, z0, x1, z1, y):
        """Veniec: vodorovný trám okolo celej stavby na výške stropu."""
        self.fill(x0, y, z0, x1, y, z0, self.log("x")); self.fill(x0, y, z1, x1, y, z1, self.log("x"))
        self.fill(x0, y, z0 + 1, x0, y, z1 - 1, self.log("z")); self.fill(x1, y, z0 + 1, x1, y, z1 - 1, self.log("z"))

    def deck(self, x0, z0, x1, z1, y): self.fill(x0 + 1, y, z0 + 1, x1 - 1, y, z1 - 1, self.floor + "_planks")

    def window(self, f, x, y, z, h=2, w=1, shut=True, sill=True, lintel=True):
        """Okno v stene: olovené sklo, parapet s kvetináčom, okenice na stene a rímsa nad ním. (x, z) je ľavý blok okna."""
        dx, dz = D[f]; sx, sz = (1, 0) if dz else (0, 1)
        for i in range(w):
            for j in range(h): self.put(x + sx * i, y + j, z + sz * i, self.c("glass_pane"))
            ox, oz = x + sx * i + dx, z + sz * i + dz
            if sill:
                self.soft(ox, y - 1, oz, self.ws(OPP[f], True))
                if (i + x + z + y) % 2 == 0: self.soft(ox, y, oz, "potted_" + POTS[self.key])
            if lintel: self.soft(ox, y + h, oz, self.wood + "_slab[type=bottom]")
        if shut:
            for e in (-1, w):
                for j in range(h): self.soft(x + sx * e + dx, y + j, z + sz * e + dz, f"{self.c('shutter')}[facing={f},half={'top' if j else 'bottom'},open=true]")

    def door(self, f, x, y, z, hinge="left"):
        for h in ("lower", "upper"): self.put(x, y + (h == "upper"), z, f"{self.c('door')}[facing={OPP[f]},half={h},hinge={hinge},open=false,powered=false]")

    # ---- strechy
    def gable(self, x0, z0, x1, z1, y, axis="z", wall="timber", over=1, trim=True):
        """Sedlová strecha nad stenami končiacimi na y; hrebeň v smere axis. Štíty vyplní hrazdením, okraj lemuje drevom."""
        a0, a1, b0, b1 = (x0, x1, z0, z1) if axis == "z" else (z0, z1, x0, x1)
        lo, hi = ("east", "west") if axis == "z" else ("south", "north")
        at = (lambda a, b: (a, b)) if axis == "z" else (lambda a, b: (b, a))
        span = a1 - a0
        for i in range(0, (span + 2) // 2 + 1):
            l, r, yy = a0 - 1 + i, a1 + 1 - i, y + i
            if l > r: break
            for b in range(b0 - over, b1 + over + 1):
                edge = trim and b in (b0 - over, b1 + over)
                mk = (lambda q, top=False: self.ws(q, top)) if edge else (lambda q, top=False: self.tile(q, top))
                if l == r:
                    x, z = at(l, b); self.put(x, yy, z, (self.wood + "_planks") if edge else self.c("tile")); self.put(x, yy + 1, z, (self.wood if edge else self.c("tile")) + "_slab[type=bottom]")
                else:
                    x, z = at(l, b); self.put(x, yy, z, mk(lo)); x2, z2 = at(r, b); self.put(x2, yy, z2, mk(hi))
                    if edge and i:
                        self.soft(x, yy - 1, z, self.ws(hi, True)); self.soft(x2, yy - 1, z2, self.ws(lo, True))
            for b in (b0, b1):
                for a in {l, r}:
                    if a0 <= a <= a1:
                        for h in range(y + 1, yy):
                            x, z = at(a, b); mid = abs(2 * a - a0 - a1) <= 1
                            self.put(x, h, z, self.c("ashlar") if wall == "stone" else self.floor + "_planks" if wall == "board" else self.c("plaster") if wall in ("plaster", "quoin") else self.log() if mid else
                                     self.c("frame_rails") if (h - y) % 3 == 0 else self.c("frame_brace" if a < (a0 + a1) / 2 else "frame_brace_alt"))
        return y + (span + 2) // 2

    def hip(self, x0, z0, x1, z1, y, finial=True, step=1):
        i = 0
        while True:
            a0, a1, b0, b1, yy = x0 - 1 + i, x1 + 1 - i, z0 - 1 + i, z1 + 1 - i, y + i
            if a0 > a1 or b0 > b1: break
            if a0 == a1 or b0 == b1:
                self.fill(a0, yy, b0, a1, yy, b1, self.c("tile")); self.fill(a0, yy + 1, b0, a1, yy + 1, b1, self.c("tile_slab") + "[type=bottom]")
                if finial:
                    for x, z in {(a0, b0), (a1, b1)}: self.put(x, yy + 1, z, self.c("ashlar_wall")); self.put(x, yy + 2, z, self.fence())
                break
            for x in range(a0, a1 + 1): self.put(x, yy, b0, self.tile("south")); self.put(x, yy, b1, self.tile("north"))
            for z in range(b0 + 1, b1): self.put(a0, yy, z, self.tile("east")); self.put(a1, yy, z, self.tile("west"))
            i += 1
        return yy

    def spire(self, x0, z0, x1, z1, y):
        """Strmá strieška vežičky: každý krok je blok aj schod, dvakrát vyššia než bežná."""
        i = 0
        while x0 - 1 + i <= x1 + 1 - i:
            a0, a1, b0, b1, yy = x0 - 1 + i, x1 + 1 - i, z0 - 1 + i, z1 + 1 - i, y + 2 * i
            if a0 == a1:
                self.put(a0, yy - 1, b0, self.c("tile")); self.put(a0, yy, b0, self.c("tile")); self.put(a0, yy + 1, b0, self.c("ashlar_wall")); self.put(a0, yy + 2, b0, self.fence()); self.put(a0, yy + 3, b0, self.fence()); return
            for x in range(a0, a1 + 1):
                for z in range(b0, b1 + 1):
                    if x not in (a0, a1) and z not in (b0, b1): continue
                    f = "south" if z == b0 else "north" if z == b1 else "east" if x == a0 else "west"
                    if i: self.put(x, yy - 1, z, self.c("tile"))
                    self.put(x, yy, z, self.tile(f))
            i += 1

    def dormer(self, x, z, y, wall="timber", deep=4):
        """Vikier na južnom svahu: okno medzi trámami so sedlovou strieškou."""
        for dx in (-1, 0, 1):
            for h in (0, 1): self.put(x + dx, y + h, z, self.log() if dx else self.c("glass_pane"))
        for k in range(-1, deep):
            zz = z - k
            if k > 0:
                for h in (0, 1): self.put(x, y + h, zz, None)
                for dx in (-1, 1):
                    for h in (0, 1): self.soft(x + dx, y + h, zz, self.c("plaster"))
            m = self.ws if k == -1 else self.tile
            self.put(x - 2, y + 1, zz, m("east")); self.put(x + 2, y + 1, zz, m("west"))
            self.put(x - 1, y + 2, zz, m("east")); self.put(x + 1, y + 2, zz, m("west"))
            self.put(x, y + 2, zz, (self.wood + "_planks") if k == -1 else self.c("tile")); self.put(x, y + 3, zz, (self.wood if k == -1 else self.c("tile")) + "_slab[type=bottom]")
        self.soft(x, y - 1, z + 1, self.ws("north", True)); self.soft(x, y, z + 1, "potted_" + POTS[self.key])

    def chimney(self, x, z, y0, y1, side=None):
        """Komín s ohniskom; side = vonkajšia strana, kde sa pri zemi rozširuje do stupňov."""
        self.fill(x, y0, z, x, y1, z, self.c("ashlar"))
        if side:
            dx, dz = D[side]; sx, sz = (0, 1) if dx else (1, 0)
            for e, f in ((-1, 0), (1, 1)):
                a, b = x + sx * e, z + sz * e
                self.fill(a, y0, b, a, y0 + 3, b, self.c("ashlar"))
                self.put(a, y0 + 4, b, self.ash({(0, -1): "south", (0, 1): "north", (-1, 0): "east", (1, 0): "west"}[(sx * e, sz * e)]))
        self.put(x, y1 + 1, z, "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
        for f, (dx, dz) in D.items():
            self.soft(x + dx, y1, z + dz, self.ash(OPP[f], True)); self.soft(x + dx, y1 + 1, z + dz, self.trap(f))

    def jetty(self, x0, x1, z, y):
        """Podpery presahu poschodia: konce trámov a obrátené schody."""
        for x in range(x0, x1 + 1): self.soft(x, y, z, self.log("z") if (x - x0) % 4 == 0 else self.ws("north", True))

    # ---- vnútro
    def steps(self, x, y, z, f):
        """Schodisko z podlahy y (prvý voľný blok) o štyri vyššie v smere f; vyreže strop."""
        dx, dz = D[f]
        for i in range(4):
            a, b = x + dx * i, z + dz * i
            if i < 3: self.put(a, y + 3, b, None)
            for h in range(i): self.put(a, y + h, b, self.floor + "_planks") if h == i - 1 and i > 1 else None
            self.put(a, y + i, b, self.st(self.floor, f))

    def beds(self, spots, color=None):
        for x, y, z, f in spots:
            dx, dz = D[f]; c = color or self.bed
            self.put(x, y, z, f"{c}_bed[facing={f},occupied=false,part=foot]"); self.put(x + dx, y, z + dz, f"{c}_bed[facing={f},occupied=false,part=head]")

    def table(self, x, y, z, seats=("west", "east")):
        self.put(x, y, z, self.fence()); self.put(x, y + 1, z, self.wood + "_pressure_plate[powered=false]")
        for f in seats: self.soft(x + D[f][0], y, z + D[f][1], self.st(self.floor, f))

    def rugs(self, x0, z0, x1, z1, y):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1): self.soft(x, y, z, (self.rug if x in (x0, x1) or z in (z0, z1) else "white") + "_carpet")

    def kitchen(self, x, y, z, f, n=3):
        """Kuchynská linka pri stene; f = kam sa pozerá."""
        sx, sz = (1, 0) if D[f][1] else (0, 1)
        row = [f"furnace[facing={f},lit=false]", "crafting_table", f"barrel[facing=up,open=false]", "water_cauldron[level=3]"][:n]
        for i, s in enumerate(row): self.put(x + sx * i, y, z + sz * i, s)
        for i in range(1, n): self.soft(x + sx * i, y + 2, z + sz * i, self.trap(f, "top", False))

    def book(self, x, y, z, f): self.put(x, y, z, f"realms_civilization:home_book[facing={f}]")
    def lamp(self, x, y, z, hang=True): self.put(x, y, z, f"lantern[hanging={str(hang).lower()}]")
    def bracket(self, f, x, y, z):
        """Lampáš na drevenom ramene pri stene."""
        self.put(x, y, z, self.fence()); self.soft(x, y - 1, z, "lantern[hanging=true]")

    def furnish(self, x0, x1, z, y):
        """Veľká izba: knižnica, stavy a truhlica pri severnej stene (z) a druhé posedenie, len na voľné miesta."""
        row = ["bookshelf", "bookshelf", "loom[facing=south]", "barrel[facing=up,open=false]", "chest[facing=south,type=single]"]
        for x in range(x0, x1 + 1):
            if row and (x, y, z) not in self.B and (x, y + 1, z) not in self.B:
                s = row.pop(0); self.put(x, y, z, s)
                if s == "bookshelf": self.put(x, y + 1, z, s)
                elif s.startswith("barrel"): self.put(x, y + 1, z, "potted_" + POTS[self.key])
        m = (x0 + x1) // 2 + 1
        if all((m + a, y + h, z + 3 + b) not in self.B for a in (-1, 0, 1) for b in (-1, 0, 1) for h in (0, 1)): self.table(m, y, z + 3, ("west", "east", "north"))

    # ---- záhrada
    def garden(self, x0, z0, x1, z1, door, props=()):
        solid = {(x, z) for x, y, z in self.B if y in (0, 1)}
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if (x, -1, z) not in self.B: self.put(x, -1, z, "grass_block")
        path = {(door[0] + e, z) for z in range(door[2] + 1, z1 + 1) for e in (-1, 0, 1)}
        for x, z in path:
            if self.B.get((x, -1, z)) == "grass_block" and (x, 0, z) not in self.B:
                self.put(x, -1, z, "dirt_path" if zlib.crc32(f"{x}.{z}".encode()) % 4 else "gravel")
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if self.B.get((x, -1, z)) != "grass_block" or (x, 0, z) in self.B: continue
                h = zlib.crc32(f"{self.key}{self.big}:{x}:{z}".encode()) % 100
                if z == z1:
                    self.put(x, 0, z, self.fence())
                    if abs(x - door[0]) == 2: self.put(x, 1, z, "lantern[hanging=false]")
                elif x in (x0, x1) or z == z0: self.put(x, 0, z, self.hedge + "[persistent=true]")
                elif any((x + a, z + b) in solid for a, b in D.values()) and h < 62: self.put(x, 0, z, self.flowers[h % 3] if h < 48 else "fern")
                elif h < 7: self.put(x, 0, z, self.flowers[h % 3])
                elif h < 16: self.put(x, 0, z, "short_grass")

    def patch(self, x0, z0, x1, z1):
        """Zeleninový záhon v drevenom ráme."""
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1): self.put(x, -1, z, "coarse_dirt"); self.put(x, 0, z, ("fern", "short_grass", "azalea_leaves[persistent=true]")[(x + z) % 3] if (z - z0) % 2 == 0 else None)

    def pile(self, x, z, n, axis="z"):
        for i in range(n):
            a, b = (x, z + i) if axis == "z" else (x + i, z)
            self.put(a, 0, b, self.log("x" if axis == "z" else "z"))
            if 0 < i < n: self.put(a, 1, b, self.log("x" if axis == "z" else "z")) if i % 3 else self.put(a, 1, b, self.wood + "_slab[type=bottom]")

    # ---- zápis
    def save(self, front_door):
        kind = "large_house" if self.big else "house"
        pid = f"{self.key}_{kind}2"
        plain = dict(self.B)
        R = kontrola.audit(self.B, True)
        for c, s in list(self.B.items()):                                             # výťah do obytného domu nepatrí
            if s == "realms_economy:lift":
                if c in plain: self.B[c] = plain[c]
                else: del self.B[c]
        B = {c: s if ":" in s.split("[")[0] else "minecraft:" + s for c, s in self.B.items()}
        pal, lines, run = {}, [], None
        for (x, y, z), s in sorted(B.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
            q = pal.setdefault(s, len(pal))
            if run and run[1:3] == [y, z] and run[4] == q and run[0] + run[3] == x: run[3] += 1; continue
            if run: lines.append("B " + " ".join(map(str, run)))
            run = [x, y, z, 1, q]
        lines.append("B " + " ".join(map(str, run)))
        (RES / (pid + ".txt")).write_text("\n".join(["P " + s for s in pal] + lines) + "\n")
        X, Y, Z = zip(*B)
        print(pid, f"{max(X) - min(X) + 1}x{max(Z) - min(Z) + 1}x{max(Y) + 1}", "blokov", R["blokov"], "miest", R["miest"], "dostupné", R["dostupne"], "% postele", f"{R['postele_ok']}/{R['postele']}", "tma", R["tma"], "svetlá +", R["svetla"])
        return pid, f"{pid} {self.key} {kind} {min(X)} {min(Z)} {max(X)} {max(Z)} {min(Y)} {max(Y)} south " + " ".join(map(str, front_door))


# ---------------------------------------------------------------------------------------------------------------- domy

def craft(d):
    """Remeselník: kamenné prízemie, hrazdené poschodie presadené do ulice a prístrešok dielne pri boku."""
    W = 6 if d.big else 4
    x0, x1, z0, z1 = -W - 1, W - 1, -6, 2
    d.fill(x0, -1, z0, x1, -1, z1, d.floor + "_planks")
    d.walls(x0, z0, x1, z1, -1, 2, "stone")
    for x in (x0, x1):
        for z in (z0, z1): d.fill(x, 0, z, x, 2, z, d.log())
    d.beam(x0, z0, x1, z1 + 1, 3); d.deck(x0, z0, x1, z1 + 1, 3)
    d.walls(x0, z0, x1, z1 + 1, 4, 6, "timber"); d.jetty(x0, x1, z1 + 1, 2)
    dx = -1
    d.door("south", dx, 0, z1)
    for x in (dx - 1, dx + 1): d.put(x, 2, z1 + 1, d.log("z")); d.put(x, 1, z1 + 1, None)
    d.window("south", x0 + 1, 1, z1, 1, 2, shut=False); d.window("south", x1 - 2, 1, z1, 1, 2, shut=False)
    if d.big:
        d.beam(x0, z0, x1, z1 + 1, 7); d.deck(x0, z0, x1, z1 + 1, 7)
        top = d.gable(x0, z0, x1, z1 + 1, 7, "x")
        # priečny štít nad vchodom
        d.walls(-3, z1 - 3, 1, z1 + 2, 4, 6, "timber", skip=("north",)); d.fill(-2, 4, z1 + 1, 0, 6, z1 + 1, None); d.fill(-3, 3, z1 + 2, 1, 3, z1 + 2, d.log("x"))
        d.fill(-3, 2, z1 + 2, 1, 2, z1 + 2, d.ws("north", True)); d.fill(-2, 3, z1 + 1, 0, 3, z1 + 1, d.floor + "_planks")
        for x in (-3, 1): d.put(x, 7, z1 + 2, d.log("z")); d.fill(x, 0, z1 + 2, x, 2, z1 + 2, d.fence()); d.put(x, 2, z1 + 2, d.log("z"))
        d.fill(-2, 7, z1 + 2, 0, 7, z1 + 2, d.log("x"))
        d.gable(-3, z1 - 2, 1, z1 + 2, 7, "z")
        d.fill(-2, 8, z1 - 2, 0, 8, z1 - 1, None); d.window("south", -1, 8, z1 + 2, 1, 1, shut=False)
        for x in (x0 + 2, x1 - 2): d.window("south", x, 5, z1 + 1, 2)
        d.window("south", -2, 5, z1 + 2, 1, 3, shut=False)
        d.steps(x1 - 1, 0, z1 - 1, "north"); d.steps(x1 - 1, 4, z0 + 1, "south")
        d.beds([(x0 + 2, 4, z0 + 1, "west"), (x0 + 2, 4, z0 + 2, "west"), (x0 + 2, 8, z0 + 4, "west"), (x0 + 2, 8, z0 + 5, "west"), (x0 + 5, 8, z0 + 4, "west")])
        d.put(x0 + 1, 4, z0 + 4, "chest[facing=east,type=single]"); d.put(x0 + 1, 4, z0 + 6, "bookshelf"); d.put(x0 + 1, 5, z0 + 6, "bookshelf")
        d.table(-2, 4, z0 + 4); d.rugs(x0 + 4, z0 + 2, x0 + 6, z0 + 5, 4)
        for x in (x0, x1): d.window("west" if x == x0 else "east", x, 9, z0 + 4, 1, 1, shut=False)
    else:
        top = d.gable(x0, z0, x1, z1 + 1, 7, "z") ; d.beam(x0, z0, x1, z1 + 1, 7)
        d.window("south", x0 + 2, 5, z1 + 1, 2); d.window("south", x1 - 2, 5, z1 + 1, 2); d.window("south", -1, 9, z1 + 1, 1, 1, shut=False)
        d.steps(x1 - 1, 0, z1 - 1, "north")
        d.beds([(x0 + 2, 4, z0 + 1, "west"), (x0 + 2, 4, z0 + 2, "west"), (x0 + 2, 4, z0 + 7, "west")])
        d.put(x0 + 1, 4, z0 + 4, "chest[facing=east,type=single]"); d.rugs(-2, z0 + 3, 0, z0 + 6, 4)
    for x in range(x0 + 2, x1 - 1, 4): d.window("north", x, 5, z0, 2)
    for z in (z0 + 2,): d.window("west", x0, 5, z, 2)
    d.window("east", x1, 5, z0 + 6, 2)
    d.chimney(x0 - 1, z0 + 5, 0, top + 2, "west")
    d.put(x0, 0, z0 + 5, "campfire[facing=east,lit=true,signal_fire=false,waterlogged=false]"); d.put(x0, 1, z0 + 5, "iron_bars"); 
    d.kitchen(x0 + 1, 0, z0 + 1, "south", 4); d.table(x0 + 3, 0, z0 + 5); d.book(x0 + 1, 0, z1 - 1, "east")
    d.rugs(-1, z0 + 4, 0, z0 + 6, 0)
    if d.big: d.furnish(0, x1 - 2, z0 + 1, 0)
    # dielňa pod prístreškom
    a0, a1 = x1 + 1, x1 + 3
    for z in (z0 + 1, z0 + 4, z0 + 7): d.fill(a1, 0, z, a1, 1, z, d.log())
    d.fill(a1, 2, z0 + 1, a1, 2, z0 + 7, d.log("z"))
    for z in range(z0, z1 + 1):
        m = d.ws if z in (z0, z1) else d.tile
        d.put(a1 + 1, 2, z, m("west")); d.put(a1, 3, z, m("west")); d.put(a1 - 1, 4, z, m("west"))
        d.put(a0, 4, z, (d.wood if z in (z0, z1) else d.c("tile")) + "_slab[type=top]")
    d.fill(a0, -1, z0 + 1, a1, -1, z0 + 7, "gravel")
    d.put(a0, 0, z0 + 2, "smithing_table"); d.put(a0, 0, z0 + 3, "grindstone[face=floor,facing=east]"); d.put(a0, 0, z0 + 4, "barrel[facing=up,open=false]"); d.pile(a0 + 1, z0 + 1, 2)
    d.put(a0 + 1, 3, z0 + 4, "lantern[hanging=true]")
    return (dx, 0, z1), (x0 - 3, z0 - 2, a1 + 2, z1 + 5)


def trade(d):
    """Kupec: podlubie do ulice, dve poschodia, štít s kladkou; rodinný dom má dva štíty vedľa seba."""
    x0, x1, z0, z1 = (-7, 5, -6, 2) if d.big else (-5, 3, -6, 2)
    d.fill(x0, -1, z0, x1, -1, z1 + 2, d.c("ashlar")); d.fill(x0 + 1, -1, z0 + 1, x1 - 1, -1, z1 - 1, d.floor + "_planks")
    d.walls(x0, z0, x1, z1, 0, 3, "stone"); F = z1 + 2
    for x in range(x0, x1 + 1, 4):
        d.put(x, 0, F, d.c("ashlar")); d.fill(x, 1, F, x, 2, F, d.log()); d.put(x, 3, F, d.log())
        if x < x1:
            d.put(x + 1, 3, F, d.ws("west", True)); d.put(x + 3, 3, F, d.ws("east", True)); d.put(x + 2, 3, F, d.wood + "_slab[type=top]")
    d.beam(x0, z0, x1, F, 4); d.deck(x0, z0, x1, F, 4); d.fill(x0 + 1, 4, z1, x1 - 1, 4, z1, d.floor + "_planks")
    d.walls(x0, z0, x1, F, 5, 7, "timber"); d.beam(x0, z0, x1, F, 8)
    # druhé schodisko začína o blok vyššie: prízemie má štyri bloky
    dx = -1
    d.door("south", dx, 0, z1); d.window("south", x0 + 1, 1, z1, 2, 2 if not d.big else 3, shut=False); d.window("south", x1 - 2, 1, z1, 2, 2, shut=False)
    for x in (x0 + 1, x1 - 1): d.put(x, 0, F - 1, "barrel[facing=up,open=false]")
    d.put(x0 + 2, 0, F - 1, "hay_block[axis=y]"); d.lamp(dx, 3, F - 1)
    # striežka nad výkladom
    for x in range(x0, x1 + 1): d.soft(x, 4, F + 1, (d.tile("north") if x % 2 else d.st(d.c("ashlar"), "north")))
    if d.big:
        m = -1
        d.fill(x0 + 1, 8, z0 + 1, x1 - 1, 8, F - 1, d.floor + "_planks")
        t = d.gable(x0, z0, m, F, 8, "z"); d.gable(m, z0, x1, F, 8, "z")
        for z in range(z0 - 1, F + 2): d.put(m, 9, z, d.c("tile_slab") + "[type=bottom]"); d.put(m, 8, z, d.log("z"))
        for cx in (x0 + 3, x1 - 3): d.window("south", cx, 9, F, 2, 1, shut=False, sill=False); d.window("north", cx, 9, z0, 1, 1, shut=False, sill=False)
        [d.window("south", x, 6, F, 2) for x in (-5, -1, 3)]
        hoist = [x0 + 3, x1 - 3]
    else:
        d.fill(x0 + 1, 8, z0 + 1, x1 - 1, 8, F - 1, d.floor + "_planks")
        t = d.gable(x0, z0, x1, F, 8, "z")
        for x in (x0 + 2, x1 - 2): d.window("south", x, 6, F, 2)
        d.window("south", -1, 9, F, 2, 1, shut=False, sill=False); hoist = [-1]
    for cx in hoist:
        y = t - 1
        d.put(cx, y - 1, F + 1, d.log("z")); d.put(cx, y - 1, F + 2, d.log("z")); d.put(cx, y - 2, F + 2, "iron_chain[axis=y]"); d.put(cx, y - 3, F + 2, "iron_chain[axis=y]")
        if cx == hoist[0]: d.put(cx, y - 4, F + 2, "hay_block[axis=y]")
    for x in range(x0 + 2, x1 - 1, 4): d.window("north", x, 6, z0, 2)
    for z in (z0 + 3, z0 + 7): d.window("west", x0, 6, z, 2); d.window("east", x1, 6, z, 2)
    d.window("east", x1, 1, z0 + 5, 2)
    # schodisko: prízemie je o blok vyššie, preto má na začiatku podstupeň
    s = x1 - 1
    d.put(s, 0, z1 - 1, d.st(d.floor, "north"))
    for i in range(1, 5): d.put(s, i, z1 - 1 - i, d.st(d.floor, "north")); d.put(s, i - 1, z1 - 1 - i, d.floor + "_planks")
    for i in (1, 2, 3): d.put(s, 4, z1 - 1 - i, None)
    d.put(s, 4, z1 - 5, d.st(d.floor, "north"))
    d.steps(-4 if d.big else -3, 5, z1 - 1, "north")
    if d.big:
        for y in range(5, 9): d.put(2, y, z0 + 1, "ladder[facing=south]")
    d.chimney(x1 + 1, z0 + 2, 0, t, "east")
    d.put(x1, 0, z0 + 2, "campfire[facing=west,lit=true,signal_fire=false,waterlogged=false]"); d.put(x1, 1, z0 + 2, d.c("ashlar"))
    d.kitchen(x0 + 1, 0, z0 + 1, "south", 4); d.table(x0 + 3, 0, z0 + 4); d.book(x0 + 1, 0, z1 - 2, "east"); d.rugs(-2, z0 + 5, 0, z0 + 6, 0)
    if d.big: d.furnish(-1, x1 - 3, z0 + 1, 0)
    b = x1 - 2
    if d.big: d.beds([(0, 5, F - 2, "south"), (1, 5, F - 2, "south"), (3, 5, F - 2, "south"), (x0 + 1, 5, F - 2, "south"), (-4, 9, z0 + 2, "north")])
    else: d.beds([(0, 5, F - 2, "south"), (1, 5, F - 2, "south"), (-1, 9, z0 + 2, "north")])
    d.put(-1, 5, z0 + 1, "chest[facing=south,type=single]"); d.put(x0 + 1, 5, z0 + 1, "bookshelf"); d.put(x0 + 1, 6, z0 + 1, "bookshelf"); d.rugs(-2, z0 + 3, 0, z0 + 5, 5)
    return (dx, 0, z1), (x0 - 2, z0 - 2, x1 + 3, F + 4)


def finance(d):
    """Bankár: omietnutý mestský dom s kvádrovými nárožiami, valbovou strechou, nárožnou vežičkou a stĺpovým vchodom."""
    x0, x1, z0, z1 = (-6, 6, -6, 2) if d.big else (-4, 4, -6, 2)
    d.fill(x0, -1, z0, x1, -1, z1, d.floor + "_planks")
    d.walls(x0, z0, x1, z1, -1, 2, "quoin"); d.fill(x0, 3, z0, x1, 3, z1, d.c("ashlar")); d.deck(x0, z0, x1, z1, 3)
    d.walls(x0, z0, x1, z1, 4, 6, "quoin")
    d.fill(x0 - 1, 7, z0 - 1, x1 + 1, 7, z1 + 1, d.c("ashlar_slab") + "[type=bottom]"); d.fill(x0, 7, z0, x1, 7, z1, d.c("ashlar")); d.deck(x0, z0, x1, z1, 7)
    for f, (dx, dz) in D.items():                                                     # rímsa medzi poschodiami
        for k in range(x0, x1 + 1) if dz else range(z0, z1 + 1):
            x, z = (k, z1 + 1 if f == "south" else z0 - 1) if dz else (x1 + 1 if f == "east" else x0 - 1, k)
            d.soft(x, 3, z, d.c("ashlar_slab") + "[type=top]"); d.soft(x, 6, z, d.ash(OPP[f], True))
    top = d.hip(x0, z0, x1, z1, 8)
    # okná v osiach
    ax = [-3, 3] if d.big else [2]
    for x in ax: d.window("south", x, 0, z1, 2, 1); d.window("south", x, 4, z1, 2, 1)
    d.window("south", 0, 4, z1, 2, 1)
    for x in range(x0 + 2, x1 - 1, 4): d.window("north", x, 0, z0, 2); d.window("north", x, 4, z0, 2)
    for z in (z0 + 2, z0 + 6): d.window("east", x1, 4, z, 2); d.window("west", x0, 4, z, 2)
    d.window("east", x1, 0, z0 + 6, 2)
    # vchod so stĺpikmi a balkónom
    d.door("south", 0, 0, z1)
    d.fill(-1, -1, z1 + 1, 1, -1, z1 + 2, d.c("ashlar"))
    for x in (-1, 1): d.fill(x, 0, z1 + 2, x, 2, z1 + 2, d.c("ashlar_wall"))
    d.fill(-1, 3, z1 + 1, 1, 3, z1 + 2, d.c("ashlar")); d.lamp(0, 2, z1 + 1)
    for x, z in ((-1, z1 + 1), (-1, z1 + 2), (0, z1 + 2), (1, z1 + 2), (1, z1 + 1)): d.put(x, 4, z, "iron_bars")
    d.put(0, 4, z1 + 1, None); d.put(0, 6, z1 + 1, d.ash("north", True)); d.door("south", 0, 4, z1); d.put(0, 7, z1 + 1, d.c("ashlar_slab") + "[type=bottom]")
    # nárožná vežička na konzole
    tx, tz = x0, z1
    for y in range(3, 11):
        for a in (-1, 0, 1):
            for b in (-1, 0, 1):
                if a == b == 0: d.put(tx, y, tz, None if y > 3 else d.c("ashlar")); continue
                corner = a and b
                inside = a == 1 and b == -1
                s = d.c("ashlar") if y in (3, 7, 10) or corner else d.c("plaster")
                if y == 3 and not inside: s = d.ash({(0, 1): "north", (-1, 0): "east", (-1, 1): "north", (1, 1): "north", (-1, -1): "east", (1, 0): "west", (0, -1): "south"}[(a, b)], True)
                if not corner and (a, b) in ((0, 1), (-1, 0)) and y in (4, 5, 8, 9): s = d.c("glass_pane")
                if inside and y < 7: s = None
                if y in (4, 5) and (a, b) in ((1, 0), (0, -1)): s = None
                d.put(tx + a, y, tz + b, s)
    d.fill(tx, 3, tz, tx, 3, tz, d.c("ashlar")); d.put(tx, 7, tz, d.c("ashlar")); d.lamp(tx, 6, tz)
    d.put(tx + 1, 3, tz - 1, d.floor + "_planks"); d.put(tx, 9, tz, "lantern[hanging=false]"); d.put(tx, 8, tz, d.c("ashlar_wall"))
    d.spire(tx - 1, tz - 1, tx + 1, tz + 1, 11)
    # komín, vikier, vnútro
    d.chimney(x1 - 2, z0 + 2, 8, top)
    if d.big: d.dormer(2, z1, 10)
    d.steps(x1 - 1, 0, z1 - 1, "north")
    d.kitchen(x0 + 1, 0, z0 + 1, "south", 4); d.table(x0 + 3, 0, z0 + 5); d.book(-1, 0, z1 - 1, "north"); d.rugs(0, z0 + 3, 1, z0 + 6, 0)
    d.put(x0 + 1, 0, z0 + 4, "bookshelf"); d.put(x0 + 1, 1, z0 + 4, "bookshelf")
    if d.big:
        d.furnish(0, x1 - 2, z0 + 1, 0)
        d.steps(x1 - 1, 4, z0 + 1, "south")
        d.beds([(x0 + 2, 4, z0 + 1, "west"), (x0 + 2, 4, z0 + 2, "west"), (0, 4, z0 + 2, "north"), (x0 + 4, 8, z0 + 4, "west"), (x0 + 4, 8, z0 + 5, "west")])
        d.put(2, 4, z0 + 1, "chest[facing=south,type=single]")
    else:
        d.beds([(x0 + 2, 4, z0 + 1, "west"), (x0 + 2, 4, z0 + 2, "west"), (0, 4, z0 + 2, "north")])
        d.put(1, 4, z0 + 1, "chest[facing=south,type=single]"); d.fill(x0 + 1, 7, z0 + 1, x1 - 1, 7, z1 - 1, d.floor + "_planks")
    d.rugs(x0 + 4, z0 + 4, x0 + 5, z0 + 6, 4)
    return (0, 0, z1), (x0 - 3, z0 - 2, x1 + 2, z1 + 5)


def university(d):
    """Učenec: svetlý hrazdený dom s arkierom cez poschodie a hvezdárskou vežou pri boku."""
    x0, x1, z0, z1 = (-7, 5, -6, 2) if d.big else (-6, 2, -6, 2)
    d.fill(x0, -1, z0, x1, -1, z1, d.floor + "_planks")
    d.walls(x0, z0, x1, z1, 0, 2, "plaster"); d.fill(x0, -1, z0, x1, -1, z0, d.c("ashlar")); d.fill(x0, -1, z1, x1, -1, z1, d.c("ashlar"))
    for f in ("south", "north"): 
        for x in range(x0 + 1, x1): d.put(x, 0, z1 if f == "south" else z0, d.c("ashlar"))
    for z in range(z0 + 1, z1): d.put(x0, 0, z, d.c("ashlar")); d.put(x1, 0, z, d.c("ashlar"))
    d.beam(x0, z0, x1, z1, 3); d.deck(x0, z0, x1, z1, 3); d.walls(x0, z0, x1, z1, 4, 6, "timber"); d.beam(x0, z0, x1, z1, 7); d.deck(x0, z0, x1, z1, 7)
    top = d.gable(x0, z0, x1, z1, 7, "x")
    dx = x1 - 2
    # arkier
    o0, o1, oz = x0 + 1, x0 + 5, z1 + 1
    d.fill(o0, 3, oz, o1, 3, oz, d.log("x")); d.fill(o0, 2, oz, o1, 2, oz, d.ws("north", True))
    for x in range(o0, o1 + 1):
        for y in (4, 5, 6): d.put(x, y, oz, d.log() if x in (o0, o1) else d.c("frame") if y == 4 else d.c("glass_pane"))
        if o0 < x < o1:
            for y in (4, 5, 6): d.put(x, y, z1, None)
    d.fill(o0 + 1, 3, z1, o1 - 1, 3, z1, d.floor + "_planks"); d.fill(o0, 7, oz, o1, 7, oz, d.log("x"))
    d.gable(o0, z1 - 1, o1, oz, 7, "z"); d.window("south", o0 + 2, 8, oz, 1, 1, shut=False)
    # vežička so schodiskom
    t0, t1, u0, u1 = x1 + 1, x1 + 5, z0 + 1, z0 + 5
    H = 13 if d.big else 11
    d.fill(t0, -1, u0, t1, -1, u1, d.c("ashlar")); d.walls(t0, u0, t1, u1, 0, H, "stone")
    for y in range(4, H + 1):
        for x in range(t0, t1 + 1):
            for z in range(u0, u1 + 1):
                if (x, y, z) in d.B: d.put(x, y, z, d.c("ashlar") if (x in (t0, t1) and z in (u0, u1)) or y in (7, H) else d.c("plaster"))
    for y in (0, 4, 8) if d.big else (0, 4): 
        for h in (0, 1): d.put(t0, y + h, u0 + 2, None); d.put(x1, y + h, u0 + 2, None)
    d.fill(t0 + 1, 3, u0 + 1, t1 - 1, 3, u1 - 1, d.floor + "_planks"); d.fill(t0 + 1, 7, u0 + 1, t1 - 1, 7, u1 - 1, d.floor + "_planks")
    for y in range(0, H - 1): d.put(t1 - 1, y, u0 + 2, "ladder[facing=west]")
    d.fill(t0 + 1, H - 2, u0 + 1, t1 - 1, H - 2, u1 - 1, d.floor + "_planks"); d.put(t1 - 1, H - 2, u0 + 2, "ladder[facing=west]")
    for y in (4, 8): 
        d.window("south", t0 + 2, y, u1, 2, shut=False)
    d.window("east", t1, 5, u0 + 1, 1, shut=False, sill=False); d.window("north", t0 + 2, 4, u0, 2, shut=False)
    # ochodza hvezdárne
    y = H + 1
    d.fill(t0 - 1, H, u0 - 1, t1 + 1, H, u1 + 1, d.wood + "_slab[type=top]"); d.fill(t0, H, u0, t1, H, u1, d.c("ashlar"))
    for f, (a, b) in D.items():
        for k in range(-1, 6):
            x, z = (t0 + k, u1 + 1 if f == "south" else u0 - 1) if b else (t1 + 1 if f == "east" else t0 - 1, u0 + k)
            d.put(x, y, z, d.fence())
    for x, z in ((t0, u0), (t0, u1), (t1, u0), (t1, u1)): d.fill(x, y, z, x, y + 2, z, d.log())
    d.put(t1 - 1, H, u0 + 2, "ladder[facing=west]"); d.put(t1, H, u0 + 2, d.c("ashlar"))
    d.put(t0 + 2, y, u0 + 2, d.fence()); d.put(t0 + 2, y + 1, u0 + 2, "iron_bars"); d.lamp(t0 + 2, y + 3, u0 + 3)
    d.spire(t0, u0, t1, u1, y + 3); d.fill(t0 + 1, y + 3, u0 + 1, t1 - 1, y + 3, u1 - 1, d.floor + "_planks"); d.lamp(t0 + 2, y + 2, u0 + 3)
    # otvory
    d.door("south", dx, 0, z1); d.bracket("south", dx + 1, 2, z1 + 1)
    d.fill(dx - 1, 3, z1 + 1, dx + 1, 3, z1 + 1, d.tile("north"))
    d.window("south", o0 + 1, 1, z1, 1, 3, shut=False)
    if d.big: d.window("south", o1 + 2, 5, z1, 2); d.window("south", x1 - 2, 5, z1, 2); d.dormer(x1 - 3, z1, 9)
    else: d.window("south", x1 - 1, 5, z1, 1, 1, shut=False)
    for x in range(x0 + 2, x1 - 1, 4): d.window("north", x, 5, z0, 2); d.window("north", x, 1, z0, 1, shut=False)
    d.window("west", x0, 5, z0 + 2, 2); d.window("west", x0, 5, z0 + 6, 2); d.window("west", x0, 9, z0 + 4, 1, shut=False)
    d.chimney(x0 + 2, z0 + 2, 8, top + 2)
    # vnútro
    d.kitchen(x0 + 1, 0, z0 + 1, "south", 4); d.table(x0 + 3, 0, z0 + 5); d.book(x1 - 1, 0, z1 - 1, "west"); d.rugs(x0 + 5, z0 + 3, x0 + 6, z0 + 5, 0)
    for z in (z0 + 4, z0 + 5):
        for y in (0, 1): d.put(x0 + 1, y, z, "bookshelf")
    d.put(o0 + 2, 4, z1, "lectern[facing=north,has_book=false,powered=false]")
    d.beds([(x0 + 2, 4, z0 + 1, "west"), (x0 + 2, 4, z0 + 2, "west"), (x0 + 4, 4, z0 + 2, "north")])
    d.put(x0 + 1, 4, z0 + 4, "chest[facing=east,type=single]"); d.rugs(x0 + 3, z0 + 4, x0 + 5, z0 + 6, 4)
    if d.big: d.beds([(x0 + 5, 8, z0 + 4, "west"), (x0 + 5, 8, z0 + 5, "west")]); d.furnish(x0 + 6, x1 - 1, z0 + 1, 0); d.furnish(x0 + 6, x1 - 1, z0 + 1, 4)
    for y in (0, 1): d.put(t0 + 1, y, u0 + 1, "bookshelf"); d.put(t0 + 1, y + 4, u1 - 1, "bookshelf")
    d.patch(t0 + 1, z1 - 0, t1, z1 + 2)
    return (dx, 0, z1), (x0 - 2, z0 - 2, t1 + 2, z1 + 5)


def harbor(d):
    """Rybár: dom z dosiek na kamenných pilieroch s ochodzou, strmým štítom, balkónom a čln na dvore."""
    x0, x1, z0, z1 = (-5, 5, -6, 2) if d.big else (-4, 4, -6, 1)
    # kamenná podnož a ochodza
    d.fill(x0, -1, z0, x1, 0, z1, d.c("ashlar")); d.fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, d.floor + "_planks"); d.fill(x0 + 1, -1, z0 + 1, x1 - 1, -1, z1 - 1, d.c("ashlar"))
    d.fill(x0 - 1, 0, z1 + 1, x1 + 1, 0, z1 + 2, d.floor + "_slab[type=top]")
    for x in (x0 - 1, x1 + 1): d.put(x, 0, z1 + 2, d.log())
    P = z1 + 2
    for x in range(x0 - 1, x1 + 2):
        if abs(x) > 1: d.put(x, 1, P, d.fence())
    for x in (x0 - 1, x1 + 1): d.put(x, 1, z1 + 1, d.fence()); d.fill(x, 1, P, x, 3, P, d.log())
    for x in (-2, 2): d.fill(x, 1, P, x, 3, P, d.log())
    for x in (-1, 0, 1): d.put(x, 0, P + 1, d.ash("north"))
    d.walls(x0, z0, x1, z1, 1, 3, "board")
    for x in range(x0 + 1, x1): d.put(x, 1, z1, d.c("plaster")); d.put(x, 1, z0, d.c("plaster"))
    for z in range(z0 + 1, z1): d.put(x0, 1, z, d.c("plaster")); d.put(x1, 1, z, d.c("plaster"))
    d.beam(x0 - 1, z0, x1 + 1, P, 4); d.fill(x0, 4, z0, x0, 4, z1, d.log("z")); d.fill(x1, 4, z0, x1, 4, z1, d.log("z")); d.fill(x0, 4, z0 + 1, x1, 4, P - 1, d.floor + "_planks")
    # poschodie priamo v strmej streche
    d.walls(x0, z0, x1, z1, 5, 6, "board")
    d.fill(x0 + 1, 5, z1, x1 - 1, 6, z1, d.c("plaster")); d.fill(x0 + 1, 5, z0, x1 - 1, 6, z0, d.c("plaster"))
    top = d.gable(x0, z0, x1, z1, 6, "z", "board", over=2)
    for z in (z0 - 2, z1 + 2):                                                        # skrížené štítové dosky
        d.put(0, top + 1, z, d.fence()); d.put(0, top + 2, z, d.fence())
    # balkón nad ochodzou
    for x in range(x0 - 1, x1 + 2): d.put(x, 5, P, d.fence()) if abs(x) <= x1 else None
    for z in (z1 + 1,): d.put(x0, 5, z, d.fence()); d.put(x1, 5, z, d.fence())
    d.door("south", 0, 5, z1); d.door("south", 0, 1, z1); d.lamp(0, 3, z1 + 1)
    for x in (-3, 2): d.window("south", x, 2, z1, 1, 2, shut=False, lintel=False)
    for x in (-3, 3) if d.big else (-2, 2): d.window("south", x, 5, z1, 2, shut=True, sill=False, lintel=False)
    d.window("south", 0, 9, z1, 1, shut=False, lintel=False, sill=False)
    for x in (-2, 2): d.window("north", x, 2, z0, 1, 1); d.window("north", x, 5, z0, 2, sill=False)
    d.window("north", 0, 9, z0, 1, shut=False, sill=False)
    for z in (z0 + 2, z0 + 5): d.window("west", x0, 2, z, 1, 1); d.window("east", x1, 2, z, 1, 1) if z > z0 + 2 else None
    d.chimney(x1 + 1, z0 + 2, 0, top, "east")
    d.put(x1, 1, z0 + 2, "campfire[facing=west,lit=true,signal_fire=false,waterlogged=false]"); d.put(x1, 2, z0 + 2, d.c("ashlar"))
    # vnútro
    d.steps(x0 + 1, 1, z1 - 1, "north")
    d.kitchen(x0 + 1, 1, z0 + 1, "south", 3); d.table(1, 1, z0 + 4); d.book(x1 - 1, 1, z1 - 1, "west"); d.put(x1 - 1, 1, z0 + 4, "barrel[facing=up,open=false]"); d.rugs(-1, z1 - 2, 1, z1 - 1, 1)
    d.beds([(x1 - 2, 5, z0 + 1, "east"), (x1 - 2, 5, z0 + 2, "east"), (x1 - 2, 5, z0 + 4, "east")])
    d.put(x0 + 1, 5, z0 + 1, "chest[facing=south,type=single]"); d.rugs(-1, z0 + 3, 1, z0 + 5, 5)
    if d.big:
        # podkrovie a rozhľadňa na hrebeni
        d.fill(x0 + 3, 9, z0 + 1, x1 - 3, 9, z1 - 1, d.floor + "_planks")
        for y in range(5, 10): d.put(0, y, z0 + 1, "ladder[facing=south]")
        d.beds([(-1, 10, z0 + 5, "south"), (1, 10, z0 + 5, "south")])
        q = z0 + 3
        for x in (-2, 2):
            for z in (q - 2, q + 2): d.fill(x, top - 1, z, x, top + 3, z, d.log())
        d.fill(-1, top - 1, q - 1, 1, top + 1, q + 1, None); d.fill(-2, top, q - 1, -2, top, q + 1, d.c("plaster")); d.fill(2, top, q - 1, 2, top, q + 1, d.c("plaster"))
        for k in (-1, 0, 1):
            for x, z in ((-2, q + k), (2, q + k), (k, q - 2), (k, q + 2)): d.put(x, top + 1, z, d.c("plaster")); d.put(x, top + 2, z, d.c("glass_pane")); d.put(x, top + 3, z, d.log("z" if x in (-2, 2) else "x"))
        d.fill(-1, top, q - 1, 1, top, q + 1, d.floor + "_planks") ; d.lamp(0, top + 1, q, False)
        d.hip(-2, q - 2, 2, q + 2, top + 3)
    # čln na podperách a stojan na siete
    bx, bz = x0 - 4, z0 + 1
    for i in range(5):
        d.put(bx, 0, bz + i, d.st(d.floor, "east", True)) if 0 < i < 4 else None
        d.put(bx + 1, 0, bz + i, d.st(d.floor, "south" if i == 4 else "north", True) if i in (0, 4) else d.floor + "_slab[type=bottom]")
        d.put(bx + 2, 0, bz + i, d.st(d.floor, "west", True)) if 0 < i < 4 else None
    for x in (bx, bx + 2): d.fill(x, 0, z1, x, 1, z1, d.fence())
    d.put(bx + 1, 1, z1, d.fence()); d.put(bx + 1, 0, z1, "iron_bars")
    return (0, 1, z1), (bx - 1, z0 - 3, x1 + 3, P + 4)


def industry(d):
    """Hutník: tmavý kamenný dom so stupňovitými štítmi, veľkým dvojkomínom a svetlíkom v streche."""
    x0, x1, z0, z1 = (-6, 6, -6, 2) if d.big else (-4, 4, -6, 2)
    d.fill(x0, -1, z0, x1, -1, z1, d.floor + "_planks")
    d.walls(x0, z0, x1, z1, -1, 6, "stone")
    for x in range(x0, x1 + 1, 4):                                                    # piliere medzi oknami
        for z, f in ((z1 + 1, "north"), (z0 - 1, "south")): d.fill(x, 0, z, x, 5, z, d.c("ashlar")); d.put(x, 6, z, d.ash(f))
    for z in (z1 + 1, z0 - 1):
        for x in range(x0 + 1, x1): 
            if (x - x0) % 4: d.put(x, 6, z, d.ash("north" if z > 0 else "south", True))
    d.fill(x0, 3, z0, x1, 3, z1, d.log("x")); d.deck(x0, z0, x1, z1, 3)
    d.fill(x0, 7, z0, x1, 7, z1, d.floor + "_planks") 
    top = d.gable(x0, z0, x1, z1, 7, "x", "stone", over=0, trim=False)
    for x in (x0, x1):                                                                # stupňovité štíty nad strechu
        for i in range(0, 6):
            for z in {z0 - 1 + i, z1 + 1 - i}:
                if z0 - 1 + i <= z1 + 1 - i: d.fill(x, 7, z, x, 8 + i, z, d.c("ashlar")); d.put(x, 9 + i, z, d.c("ashlar_slab") + "[type=bottom]")
        for z in (z0 - 1, z1 + 1): d.fill(x, 5, z, x, 6, z, d.c("ashlar"))
        f = "west" if x == x0 else "east"
        d.window(f, x, 9, -2, 2, shut=False)
        for z in (z0 + 2, z0 + 5): d.window(f, x, 4, z, 2, 1, shut=False)
    d.window("west", x0, 0, z0 + 2, 2, shut=False)
    bays = list(range(x0 + 1, x1, 4)); dx = bays[1] + 1
    for b in bays:
        d.window("south", b, 4, z1, 2, 3, shut=False, sill=False, lintel=False); d.window("north", b, 4, z0, 2, 3, shut=False, sill=False, lintel=False)
        d.fill(b, 3, z1 + 1, b + 2, 3, z1 + 1, d.trap("south", "top", False))
        if b + 1 != dx: d.window("south", b, 0, z1, 2, 3, shut=False, sill=False, lintel=False)
        d.window("north", b, 1, z0, 1, 3, shut=False, sill=False, lintel=False)
    d.door("south", dx, 0, z1); d.fill(dx - 1, 3, z1 + 1, dx + 1, 3, z1 + 2, d.tile("north")); d.fill(dx - 1, 3, z1 + 1, dx + 1, 4, z1 + 1, None); d.fill(dx - 1, 4, z1 + 1, dx + 1, 4, z1 + 1, d.tile("north"))
    d.fill(dx - 1, 3, z1 + 1, dx + 1, 3, z1 + 1, d.log("x")); d.lamp(dx, 2, z1 + 1)
    # svetlík na hrebeni
    cz = (z0 + z1) // 2; L0, L1 = (x0 + 3, x1 - 3) if d.big else (x0 + 2, x1 - 3)
    for x in range(L0, L1 + 1):
        d.fill(x, top - 1, cz - 1, x, top + 1, cz + 1, None)
        for z in (cz - 1, cz + 1): d.fill(x, top - 1, z, x, top, z, d.c("tile")); d.put(x, top + 1, z, d.c("glass_pane") if L0 < x < L1 else d.log())
        if x in (L0, L1): d.fill(x, top, cz, x, top + 1, cz, d.floor + "_planks")
        d.put(x, top + 2, cz - 2, d.tile("south")); d.put(x, top + 2, cz + 2, d.tile("north")); d.put(x, top + 3, cz - 1, d.tile("south")); d.put(x, top + 3, cz + 1, d.tile("north")); d.put(x, top + 3, cz, d.c("tile")); d.put(x, top + 4, cz, d.c("tile_slab") + "[type=bottom]")
    # dvojkomín pri štíte
    for z in (z0 + 1, z0 + 3): d.chimney(x1 + 1, z, 0, top + 3 - (z - z0) // 2)
    d.fill(x1 + 1, 0, z0, x1 + 2, 4, z0 + 4, d.c("ashlar")); d.fill(x1 + 1, 5, z0 + 1, x1 + 1, 9, z0 + 3, d.c("ashlar"))
    for z in range(z0, z0 + 5): d.put(x1 + 2, 5, z, d.ash("west"))
    for z, f in ((z0, "south"), (z0 + 4, "north")): d.put(x1 + 1, 5, z, d.ash(f))
    d.put(x1, 0, z0 + 2, "campfire[facing=west,lit=true,signal_fire=false,waterlogged=false]"); d.put(x1, 1, z0 + 2, "iron_bars")
    d.put(x1 + 2, 1, z0 + 5, None)
    # vnútro
    d.steps(x1 - 1, 0, z1 - 1, "north")
    d.kitchen(x0 + 1, 0, z0 + 1, "south", 4); d.table(x0 + 2, 0, z0 + 5, ("west", "east") if d.big else ("east",)); d.book(x0 + 1, 0, z1 - 1, "east"); d.rugs(dx - 1, z0 + 4, dx, z0 + 6, 0)
    d.beds([(x0 + 2, 4, z0 + 2, "west"), (x0 + 2, 4, z0 + 3, "west"), (x0 + 2, 4, z0 + 6, "west")])
    d.put(x0 + 4, 4, z0 + 1, "chest[facing=south,type=single]"); d.rugs(-1, z0 + 3, 0, z0 + 5, 4)
    if d.big: d.steps(x1 - 1, 4, z0 + 1, "south"); d.beds([(x0 + 3, 8, z0 + 4, "west"), (x0 + 3, 8, z0 + 5, "west")]); d.furnish(0, x1 - 2, z0 + 1, 0)
    d.pile(x0 - 2, z0 + 2, 4); d.put(x0 - 2, 0, z0 + 7, "barrel[facing=up,open=false]")
    return (dx, 0, z1), (x0 - 3, z0 - 3, x1 + 4, z1 + 5)


DOMY = {"craft": craft, "trade": trade, "finance": finance, "university": university, "harbor": harbor, "industry": industry}

if __name__ == "__main__":
    rows = {}
    for key in sys.argv[1:] or DOMY:
        for big in (False, True):
            d = Dom(key, big)
            door, lot = DOMY[key](d)
            d.garden(*lot, door)
            pid, row = d.save(door)
            rows[pid] = row
    lst = RES / "stavby.txt"
    old = {l.split(" ")[0]: l for l in lst.read_text().splitlines() if l.strip()}
    old.update(rows)
    lst.write_text("\n".join(old.values()) + "\n")
