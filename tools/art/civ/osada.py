#!/usr/bin/env python3
"""Ostatné budovy osady v štýle moderný stredovek a antika (docs/civilization/37): úrady a služby, dielne, vidiek a prístav.
Predok je na juhu (+z), bod (0, 0, 0) je prvý blok nad zemou.

Použitie: python3 tools/art/civ/osada.py [druh …] [zameranie …] (nábytok aj svetlo si rieši samo, `zariadenie.py` ho preskočí).
Tri základy: `hala` (hrazdená dielňa s otvoreným krovom), `mestiansky` (dielňa s výkladom a poschodím) a `palac` (mramorové arkády).
"""
import math, sys
from concurrent.futures import ProcessPoolExecutor
from domy import D, OPP
from mesto import LOOK, T
from verejne import C, Stavba, write

M, P = T + "marble", T + "paving"
THATCH = ("bamboo_mosaic", "bamboo_mosaic")
BARREL = "barrel[facing=up,open=false]"
HAY = "hay_block[axis=y]"


class Budova(Stavba):
    # ---- základy
    def gable_face(self, y):
        """Hrazdená výplň štítu nad výškou y."""
        def cell(x, h, z):
            if x % 4 == 0: return self.log()
            if (h - y) % 3 == 0: return self.c("frame_rails")
            return self.c("frame_brace" if x < 0 else "frame_brace_alt") if abs(x) % 4 == 1 else self.c("plaster")
        return cell

    def hala(self, h=4, stone=2, tile=None, floor=None, trusses=True, over=1):
        """Vysoká dielňa: kamenný sokel, hrazdené steny do výšky h, otvorený krov s väznými trámami. Vráti výšku hrebeňa."""
        x0, x1, z0, z1 = self.x0, self.x1, self.z0, self.z1
        self.floors(x0, z0, x1, z1, -1, floor or P)
        self.box(x0, z0, x1, z1, 0, stone, self.c("ashlar"), None); self.walls(x0, z0, x1, z1, stone + 1, h, "timber"); self.beam(x0, z0, x1, z1, h + 1)
        ridge = self.pitched(h + 1, self.gable_face(h + 1), z1, over, tile)
        if trusses:
            for z in range(z1 - 3, z0 + 1, -4):
                self.fill(x0 + 1, h + 1, z, x1 - 1, h + 1, z, self.log("x"))
                for x in (x0 // 2, x1 // 2): self.lamp(x, h + 1, z)
        return ridge

    def mestiansky(self, shops, door, casements):
        """Dielňa s výkladom: kamenné prízemie, poschodie presadené nad ulicu a otvorený krov."""
        x0, x1, z0, z1, F = self.x0, self.x1, self.z0, self.z1, self.z1 + 1
        self.floors(x0, z0, x1, z1, -1); self.box(x0, z0, x1, z1, 0, 3, self.c("ashlar"), None)
        for a, b in shops:
            for x in range(a, b + 1): self.put(x, 0, z1, self.wood + "_planks"); self.add("glazing", x, 1, z1); self.add("glazing", x, 2, z1); self.add("awning_" + self.cloth, x, 3, F)
        self.door("south", door, 0, z1); self.add("arch", door, 2, z1); self.door_at = door
        for s in (-1, 1): self.hang("lantern", door + s, 2, F)
        self.beam(x0, z0, x1, F, 4); self.deck(x0, z0, x1, F, 4); self.walls(x0, z0, x1, F, 5, 7, "timber"); self.beam(x0, z0, x1, F, 8)
        for x in range(x0, x1 + 1, 2): self.soft(x, 3, F, self.log("z"))
        for x in casements: self.tall("casement", x, 5, F); self.hang("flower_box", x, 4, F + 1); self.tall("casement", x, 5, z0, "north")
        self.sides("casement", 5, range(z0 + 2, z1, 4)); self.sides("casement", 1, range(z0 + 2, z1 - 4, 4), 1)
        ridge = self.pitched(8, self.gable_face(8), F)
        self.tall("casement", -1, 9, F); self.tall("casement", 1, 9, F); self.tall("casement", 0, 9, z0, "north")
        for z in range(z1 - 3, z0 + 1, -4): self.fill(x0 + 1, 8, z, x1 - 1, 8, z, self.log("x")); [self.lamp(x, 8, z) for x in (x0 // 2, x1 // 2)]
        return ridge

    def palac(self, door, wall, upper=True, back=(), sills=True):
        """Mramorové arkády po štyroch blokoch, nad nimi mozaika a (voliteľne) poschodie s vysokými oknami. Vráti výšku strechy."""
        x0, x1, z0, z1 = self.x0, self.x1, self.z0, self.z1
        self.box(x0, z0, x1, z1, -1, 3, wall); self.floors(x0 + 1, z0 + 1, x1 - 1, z1 - 1, -1, P)
        for x in range(x0, x1 + 1, 4): self.post("column", x, 0, 3, z1)
        for c in range(x0 + 2, x1, 4): self.bay(c, 0, z1, 3, sill=M if c != door else None)
        self.gate(door, 0, z1)
        for s in (-2, 2): self.hang("lantern", door + s, 2, z1 + 1)
        zs = range(z0 + 3, z1 - 1, 4)
        for z in zs: self.tall("window", x0, 1, z, "west"); self.tall("window", x1, 1, z, "east")
        for x in range(x0 + 2, x1, 4): self.tall("window", x, 1, z0, "north") if x not in back else None
        self.belt("mosaic", 4, x0, z0, x1, z1); self.floors(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 4, None if upper else P)
        if not upper: return 5
        self.box(x0, z0, x1, z1, 5, 7, wall)
        for x in range(x0 + 4, x1, 4): self.fill(x, 5, z1, x, 7, z1, M)
        for c in range(x0 + 2, x1, 4): self.tall("window", c, 5, z1); self.tall("window", c, 5, z0, "north")
        for z in zs: self.tall("window", x0, 5, z, "west"); self.tall("window", x1, 5, z, "east")
        self.belt("cornice", 8, x0, z0, x1, z1); self.floors(x0 + 1, z0 + 1, x1 - 1, z1 - 1, 8, M)
        return 9

    def tower(self, x0, z0, h, wall, floors=(), doors=(), top="spire", clock=(), light=False):
        """Veža 5 × 5 s rebríkom a otvoreným podlažím (zvon alebo maják) vo výške h."""
        x1, z1 = x0 + 4, z0 + 4; cx, cz = x0 + 2, z0 + 2
        self.box(x0, z0, x1, z1, -1, h - 1, wall); self.fill(x0 + 1, 0, z0 + 1, x1 - 1, h, z1 - 1, None); self.floors(x0 + 1, z0 + 1, x1 - 1, z1 - 1, -1, P)
        for y in (*floors, h): self.floors(x0 + 1, z0 + 1, x1 - 1, z1 - 1, y, P); self.lamp(cx + 1, y, cz + 1)
        self.belt("cornice", h, x0, z0, x1, z1)
        for y in range(2, h - 3, 5): self.tall("window", cx, y, z1); self.tall("window", cx, y, z0, "north")
        self.box(x0, z0, x1, z1, h + 1, h + 4, M)
        for f, c, at in (("south", cx, z1), ("north", cx, z0), ("west", cz, x0), ("east", cz, x1)):
            self.bay(c, h + 1, at, 3, True, f)
            for k in (-1, 0, 1): self.put(*((c + k, h + 1, at) if f in ("south", "north") else (at, h + 1, c + k)), self.t("balustrade", f))
        self.belt("cornice", h + 5, x0, z0, x1, z1); self.floors(x0 + 1, z0 + 1, x1 - 1, z1 - 1, h + 5, P)
        if light: self.put(cx, h + 1, cz, M); self.put(cx, h + 2, cz, "sea_lantern"); self.put(cx, h + 3, cz, "sea_lantern"); self.put(cx, h + 4, cz, M)
        else: self.put(cx, h + 4, cz, "bell[attachment=ceiling,facing=north,powered=false]"); self.put(cx + 1, h + 4, cz + 1, "lantern[hanging=true,waterlogged=false]")
        for f in clock: self.put(*((cx, h - 2, z1 + 1) if f == "south" else (cx, h - 2, z0 - 1) if f == "north" else (x0 - 1, h - 2, cz) if f == "west" else (x1 + 1, h - 2, cz)), self.t("tower_clock", f))
        for y in range(h + 1): self.put(x0 + 1, y, cz, "ladder[facing=east,waterlogged=false]")
        for y, f in doors:
            dx, dz = D[f]; self.inner(cx + 2 * dx, y, cz + 2 * dz, f)
        if top == "dome": self.dome(cx, cz, 2.9, 3, h + 6)
        else: self.spire(x0, z0, x1, z1, h + 6)

    # ---- drobnosti
    def row(self, n, x0, x1, y, z, f, **st):
        for x in range(x0, x1 + 1): self.piece(n, x, y, z, f, **st)

    def pillars(self, xs, zs, y0, y1, s=None):
        for x in xs:
            for z in zs: self.fill(x, y0, z, x, y1, z, s or self.log())

    def barrels(self, x, y, z, n=2):
        """Pyramída sudov popri osi x."""
        for i in range(n): self.put(x + i, y, z, "barrel[facing=south,open=false]")
        for i in range(n - 1): self.put(x + i, y + 1, z, "barrel[facing=south,open=false]")

    def crane(self, x, z, h, reach, f="south", load=None):
        """Drevený žeriav: stĺp, rameno so vzperou a bremeno na reťazi."""
        dx, dz = D[f]; ax = "x" if dx else "z"
        self.fill(x, 0, z, x, h, z, self.log())
        for k in range(-1, reach + 1):
            if k: self.put(x + dx * k, h, z + dz * k, self.log(ax))
        self.put(x + dx, h - 1, z + dz, self.st(self.wood, OPP[f], True)); self.put(x - dx, h - 1, z - dz, self.c("ashlar"))
        for y in range(3, h): self.put(x + dx * reach, y, z + dz * reach, "iron_chain[axis=y,waterlogged=false]")
        self.put(x + dx * reach, 2, z + dz * reach, load or BARREL)

    def wheel(self, x, y, z, r, axle):
        """Koleso v rovine y–z: obruč, špice a lopatky."""
        for a in range(-r - 1, r + 2):
            for b in range(-r - 1, r + 2):
                k = math.hypot(a, b)
                if abs(k - r) < .55: self.put(x, y + a, z + b, self.floor + "_planks")
                elif k < r and (a == 0 or b == 0): self.put(x, y + a, z + b, self.log("y" if b == 0 else "z") if (a, b) != (0, 0) else self.log("x"))
        for q in axle: self.put(q, y, z, self.log("x"))

    def cypress(self, x, z, h=5):
        self.put(x, 0, z, "spruce_log[axis=y]"); self.fill(x, 1, z, x, h, z, "spruce_leaves[persistent=true]")
        for dx, dz in D.values(): self.fill(x + dx, 1, z + dz, x + dx, h - 2, z + dz, "spruce_leaves[persistent=true]")

    def dirt(self, keep=lambda x, z: False):
        """Vidiecky dvor: namiesto dlažby udupaná zem a tráva."""
        for (x, y, z), s in list(self.B.items()):
            if y != -1 or z <= self.z1 or s != P or keep(x, z): continue
            under = (x, 0, z) in self.B                                    # pod plným blokom by sa chodník zmenil na hlinu
            self.put(x, y, z, "gravel" if under or (x * 7 + z * 13) % 6 == 0 else "dirt_path")

    def stamp(self, n, x, y, z, f="south"): self.put(x, y, z, f"{C}{n}[facing={f}]")
    def shelf(self, x, y, z): self.put(x, y, z, C + "storage_shelf")


# ---------------------------------------------------------------- úrady a služby
def trznica(focus):
    """Tržnica: otvorená mramorová hala, pod arkádami stánky s markízami, na streche vežička s hodinami."""
    d = Budova(focus, "market", -10, -12, 10, 0)
    d.box(-10, -12, 10, 0, -1, 3, M); d.floors(-9, -11, 9, -1, -1, P)
    for z in (0, -12):
        f = "south" if z == 0 else "north"
        for x in range(-10, 11, 4): d.post("column", x, 0, 3, z, f)
        for c in range(-8, 9, 4): d.bay(c, 0, z, 3, True, f)
    for x, f in ((-10, "west"), (10, "east")):
        for z in (-4, -8): d.post("column", x, 0, 3, z, f)
        for c in (-2, -6, -10): d.bay(c, 0, x, 3, True, f)
    d.belt("mosaic", 4, -10, -12, 10, 0); d.floors(-9, -11, 9, -1, 4)
    d.belt("cornice", 5, -10, -12, 10, 0)
    d.hip(-8, -10, 8, -2, 6, False); d.floors(-9, -11, 9, -1, 5, M)
    d.pillars((-6, 6, -2, 2), (-4, -8), 0, 3, M)
    # vežička s hodinami
    d.box(-2, -8, 2, -4, 9, 14, M); d.belt("cornice", 15, -2, -8, 2, -4)
    for f, x, z in (("south", 0, -3), ("north", 0, -9), ("west", -3, -6), ("east", 3, -6)): d.put(x, 13, z, d.t("tower_clock", f))
    d.fill(-1, 15, -7, 1, 15, -5, P); d.spire(-2, -8, 2, -4, 16)
    # stánky: pult, tovar a látková striežka
    cloths = ("red", "teal", "gold")
    for i, c in enumerate((-8, -4, 4, 8)):
        for z, f in ((-3, "south"), (-9, "north")):
            for k in (-1, 0, 1): d.piece("counter", c + k, 0, z, f, kind=(1, 0, 2)[(i + k) % 3])
            for k in (-1, 0, 1): d.put(c + k, 3, z + D[f][1], d.t("awning_" + cloths[i % 3], f))
            d.put(c, 1, z, None)
    for x, z in ((-6, -5), (6, -5), (-6, -7), (6, -7)): d.put(x, 0, z, f"{T}goods[facing=south,part={(x + z) % 4}]")
    d.stamp("market_stall", 0, 0, -6); d.barrels(-1, 0, -10, 3); d.put(-9, 0, -6, BARREL); d.put(9, 0, -6, BARREL)
    for x in (-8, -4, 0, 4, 8):
        for z in (-2, -6, -10): d.lamp(x, 4, z)
    for i, x in enumerate((-8, -3, 3, 7)): d.put(x, 0, 2, f"{T}goods[facing=south,part={i}]")
    for x in (-10, 10): d.fill(x, 0, 4, x, 3, 4, d.fence()); d.put(x, 4, 4, "lantern[hanging=false,waterlogged=false]")
    for x in range(-9, 10): d.put(x, 3, 4, d.t("garland"))
    for x in (-5, 5): d.put(x, 0, 3, d.t("pedestal"))
    d.yard(-11, -13, 11, 5)
    return d, (0, 0, 0)


def kostol(focus):
    """Kostol: stĺporadie s tympanónom, loď medzi dvoma radmi stĺpov, medená kupola nad oltárom a zvonica s hodinami."""
    d = Budova(focus, "church", -7, -26, 7, 0); W = d.paint2
    d.fill(-7, -1, -26, 7, -1, 0, P); d.box(-7, -26, 7, -3, 0, 7, W)
    for x in (-7, -4, -2, 2, 4, 7): d.post("pillar", x, 0, 6, 0)
    d.fill(-7, 7, -2, 7, 7, 0, M)
    for x in (-1, 0, 1): d.gate(x, 0, -3, "right" if x == 1 else "left"); d.add("glazing", x, 2, -3); d.add("arch", x, 3, -3)
    for x in (-2, 2): d.post("column", x, 0, 4, -3)
    for x in (-5, 5): d.tall("window", x, 1, -3, h=3)
    for c in (-1, 0, 1): d.add("glazing", c, 5, -3); d.add("arch", c, 6, -3)
    for z in range(-24, -4, 4):
        for x, f in ((-7, "west"), (7, "east")): d.tall("window", x, 2, z, f, 4); d.fill(x, 0, z + 2, x, 7, z + 2, M)
    for x in (-4, 4): d.tall("window", x, 2, -26, "north", 4)
    d.floors(-6, -25, 6, -4, 7, M); d.belt("cornice", 7, -7, -26, 7, 0); d.low(8, M); d.put(0, 9, 1, d.t("medallion"))
    # kupola nad oltárom
    for x in range(-3, 4):
        for z in range(-23, -16):
            for y in range(7, 15): d.put(x, y, z, None)
    d.box(-4, -24, 4, -16, 7, 12, W); d.belt("cornice", 13, -4, -24, 4, -16)
    for k in (-2, 0, 2):
        for f, x, z in (("south", k, -16), ("north", k, -24), ("west", -4, -20 + k), ("east", 4, -20 + k)): d.tall("window", x, 10, z, f)
    d.dome(0, -20, 4.8, 4, 14)
    for z in (-6, -10, -14): [d.post("pillar", x, 0, 6, z) for x in (-4, 4)]
    for x in (-4, 4): d.fill(x, 0, -16, x, 6, -16, M); d.fill(x, 0, -24, x, 6, -24, M)
    # oltár na stupni, lavice, dlhý koberec
    d.fill(-3, 0, -24, 3, 0, -20, M)
    for x in range(-3, 4): d.put(x, 0, -19, d.st(M, "north"))
    d.stamp("altar", 0, 1, -22); d.put(0, 3, -25, d.t("medallion"))
    for x in (-2, 2): d.put(x, 1, -23, d.t("statue"))
    for x in (-3, 3): d.put(x, 1, -21, d.t("pedestal"))
    for z in range(-17, -5, 2):
        for x in (-3, -2, 2, 3):
            if (x, 0, z) not in d.B: d.bench(x, 0, z, "north")
    d.fill(0, 0, -18, 0, 0, -4, d.rug + "_carpet")
    for z in (-5, -8, -12): d.lamp(0, 7, z, 2)
    for x in (-6, 6):
        for z in (-8, -14, -21): d.lamp(x, 7, z, 2)
    d.lamp(-3, 7, -1, 1); d.lamp(3, 7, -1, 1)
    d.books(-6, 0, -25, -5, 1, -25); d.wardrobe(6, 0, -25, "south")
    for i, z in enumerate((-6, -10, -14)):
        for x, f in ((-6, "east"), (6, "west")): d.flag(x, 6, z, f, ("red", "gold", "teal")[i], 3)
    for x in (-2, 2): d.flag(x, 6, -25, "south", "gold", 3)
    # zvonica
    d.tower(-12, -7, 15, W, doors=((0, "south"),), clock=("south", "west"))
    for x in (-8, 8): d.put(x, 0, 2, d.t("pedestal"))
    d.flag(-3, 6, 1, h=3); d.flag(3, 6, 1, h=3)
    d.yard(-13, -27, 8, 4)
    for x in range(-12, -7): d.fill(x, 0, -2, x, 0, 0, None); d.fill(x, -1, -2, x, -1, 0, P)
    return d, (0, 0, -3)


def skola(focus):
    """Škola: dole dve triedy, hore knižnica a kabinet; v tympanóne hodiny, na hrebeni zvonček."""
    d = Budova(focus, "school", -10, -12, 10, 0); W = d.paint
    top = d.palac(0, W); d.low(top, W); d.put(0, 11, 1, d.t("clock"))
    # zvonček na hrebeni
    d.box(-1, -7, 1, -5, 14, 14, M); d.pillars((-1, 1), (-7, -5), 15, 16, M); d.fill(-1, 17, -7, 1, 17, -5, M); d.put(0, 16, -6, "bell[attachment=ceiling,facing=north,powered=false]")
    d.put(0, 18, -6, d.c("tile")); [d.put(dx, 18, -6 + dz, d.tile(OPP[f])) for f, (dx, dz) in D.items()]; d.put(0, 14, -6, M)
    # prízemie: chodba, trieda vľavo, trieda vpravo
    for x in (-3, 3): d.fill(x, 0, -11, x, 3, -1, W); d.inner(x, 0, -3, "west" if x < 0 else "east")
    d.stamp("teacher_desk", -6, 0, -10); d.piece("chair", -6, 0, -11, "south"); d.books(-9, 0, -11, -8, 2, -11)
    for s in (-1, 1):
        for x in (5, 8):
            for z in (-7, -5): d.piece("table", s * x, 0, z, set=3); d.piece("chair", s * x, 0, z + 1, "north")
        d.put(s * 6, 2, -11, d.t("medallion")) if s > 0 else None
    d.put(6, 0, -10, "lectern[facing=south,has_book=true,powered=false]"); d.books(8, 0, -11, 9, 2, -11)
    for x in (-8, -5, 5, 8):
        for z in (-3, -8): d.lamp(x, 4, z)
    for z in (-2, -8): d.lamp(0, 4, z)
    d.bench(-2, 0, -4, "east"); d.bench(2, 0, -2, "west"); d.wardrobe(-2, 0, -11, "south"); d.wardrobe(-2, 0, -7, "east")
    d.stairs(2, 0, -5, "north", 5)
    # poschodie: knižnica s čitárňou, vpravo kabinet
    d.fill(4, 5, -11, 4, 7, -1, W); d.inner(4, 5, -2, "east")
    for z in (-10, -7): d.books(-8, 5, z, -4, 7, z)
    d.books(-9, 5, -5, -9, 7, -4)
    for x in (-7, -3): d.seats(x, 5, -3, ("west", "east"), 3)
    d.put(-1, 5, -10, "lectern[facing=south,has_book=true,powered=false]")
    d.seats(7, 5, -5, ("west", "east", "north", "south"), 3); d.put(6, 5, -11, "cartography_table"); d.wardrobe(8, 5, -11, "south")
    for x in (-7, -2, 7):
        for z in (-3, -8): d.lamp(x, 8, z)
    # dvor: lavičky a stromčeky v kvetináčoch
    for x in (-10, 10): d.put(x, 0, 2, d.t("pedestal"))
    for x in (-7, -4, 4, 7): d.bench(x, 0, 2, "south")
    d.flag(-4, 7, 1); d.flag(4, 7, 1)
    d.yard(-11, -13, 11, 5)
    return d, (0, 0, 0)


def akademia(focus):
    """Akadémia: sieň s kupolou cez dve podlažia, okolo ochodza s knižnicou, dole pracovne učencov."""
    d = Budova(focus, "academy", -10, -16, 10, 0); W = d.paint2
    top = d.palac(0, W)
    d.fill(-4, 4, -12, 4, 4, -4, None); d.fill(-4, 8, -12, 4, 8, -4, None)
    d.box(-5, -13, 5, -3, 8, 11, W); d.belt("cornice", 12, -5, -13, 5, -3)
    for k in (-3, 0, 3):
        for f, x, z in (("south", k, -3), ("north", k, -13), ("west", -5, -8 + k), ("east", 5, -8 + k)): d.tall("window", x, 9, z, f)
    d.dome(0, -8, 5.6, 5, 13); d.terrace(top, -10, 10, -16, 0)
    for x in range(-5, 6): d.put(x, 5, -3, d.t("balustrade", "north")); d.put(x, 5, -13, d.t("balustrade", "south"))
    for z in range(-12, -3): d.put(-5, 5, z, d.t("balustrade", "east")); d.put(5, 5, z, d.t("balustrade", "west"))
    for x in (-5, 5):
        for z in (-13, -8, -3): d.post("pillar", x, 0, 3, z); d.post("pillar", x, 5, 7, z)
    # sieň: pult s runami, lavice do oblúka
    d.stamp("rune_lectern", 0, 0, -10)
    for z in (-7, -5):
        for x in (-3, -2, 2, 3): d.bench(x, 0, z, "north")
    for x in (-3, 3): d.put(x, 0, -12, d.t("statue"))
    # pracovne po stranách
    for s in (-1, 1):
        f = "east" if s < 0 else "west"
        d.books(s * 9, 0, -15, s * 9, 2, -11)
        for z in (-14, -9): d.seats(s * 7, 0, z, ("west", "east"), 3)
        d.put(s * 9, 0, -7, "cartography_table") if s < 0 else d.put(9, 0, -9, "lectern[facing=west,has_book=true,powered=false]")
        d.books(s * 9, 5, -15, s * 9, 7, -9); d.books(s * 8, 5, -15, s * 6, 7, -15)
        d.seats(s * 7, 5, -11, ("north", "south"), 3)
        for z in (-3, -8, -13): d.lamp(s * 7, 4, z); d.lamp(s * 7, 8, z)
    d.books(-3, 5, -15, 3, 6, -15); d.bench(-2, 5, -1, "north"); d.bench(2, 5, -1, "north")
    d.wardrobe(-9, 0, -4, "east"); d.bench(-9, 0, -2, "east")
    for x in (-2, 2): d.lamp(x, 4, -2); d.lamp(x, 4, -14); d.lamp(x, 8, -2); d.lamp(x, 8, -14)
    for f, x, z in (("east", -4, -8), ("west", 4, -8), ("south", 0, -12), ("north", 0, -4)): d.hang("lantern", x, 9, z, f)
    d.stairs(9, 0, -2, "north", 5)
    for x in (-4, 4): d.put(x, 0, 2, d.t("statue"))
    for x in (-10, 10): d.put(x, 0, 2, d.t("pedestal"))
    d.flag(-4, 7, 1, h=2); d.flag(4, 7, 1, h=2)
    d.yard(-11, -17, 11, 4)
    return d, (0, 0, 0)


def osetrovna(focus):
    """Ošetrovňa: vysoká vstupná sieň s lekárňou, po stranách dve izby po troch lôžkach, na streche terasa s kvetmi."""
    d = Budova(focus, "infirmary", -10, -12, 10, 0); W = d.paint2
    d.palac(0, W, False); d.terrace(5, -10, 10, -12, 0)
    d.fill(-3, 4, -11, 3, 4, -1, None); d.box(-4, -12, 4, 0, 4, 7, W); d.belt("cornice", 8, -4, -12, 4, 0); d.floors(-3, -11, 3, -1, 8, M)
    for x in range(-4, 5): d.add("mosaic", x, 4, 0); d.add("mosaic", x, 4, -12, "north")
    for x in (-2, 0, 2): d.tall("window", x, 5, 0); d.tall("window", x, 5, -12, "north")
    for z in (-9, -6, -3): d.tall("window", -4, 6, z, "west"); d.tall("window", 4, 6, z, "east")
    x0, x1 = d.x0, d.x1; d.x0, d.x1 = -4, 4; d.low(9, W); d.x0, d.x1 = x0, x1; d.put(0, 10, 1, d.t("medallion"))
    # sieň: príjem a lekáreň
    for x in (-4, 4): d.fill(x, 0, -11, x, 3, -1, W); d.inner(x, 0, -3, "west" if x < 0 else "east"); d.inner(x, 0, -9, "west" if x < 0 else "east")
    d.stamp("medicine_cabinet", 0, 0, -7)
    for x in (-2, -1, 1): d.piece("counter", x, 0, -7, "south", kind=(1, 0, 2)[x % 3])
    d.piece("chair", 0, 0, -8, "south"); d.books(-3, 0, -11, -2, 1, -11); d.put(1, 0, -11, "cauldron"); d.put(2, 0, -11, BARREL); d.put(3, 0, -11, "crafting_table")
    d.bench(-3, 0, -5, "east"); d.bench(3, 0, -5, "west"); d.bench(3, 0, -4, "west")
    d.fill(0, 0, -5, 0, 0, -1, "red_carpet")
    # izby
    for s in (-1, 1):
        f = "west" if s < 0 else "east"
        d.beds([(s * 8, 0, z, f) for z in (-11, -7, -2)], "white")
        for z in (-10, -6, -1): d.piece("nightstand", s * 9, 0, z, OPP[f], lit="true")
        d.wardrobe(s * 5, 0, -11, "south"); d.bench(s * 5, 0, -6, OPP[f] if s > 0 else "east")
        for z in (-3, -9): d.lamp(s * 7, 4, z)
    for z in (-3, -9): d.lamp(0, 8, z, 2)
    for x, f in ((-3, "east"), (3, "west")):
        for z in (-7, -5): d.flag(x, 6, z, f, "red", 3)
    for x in (-10, 10): d.put(x, 0, 2, d.t("pedestal"))
    for x in (-6, 6): d.bench(x, 0, 2, "south")
    d.flag(-4, 7, 1, cloth="red"); d.flag(4, 7, 1, cloth="red")
    d.yard(-11, -13, 11, 4)
    return d, (0, 0, 0)


def strazny(focus):
    """Strážnica: kamenná budova s cimburím a vyššou vežou; z veže sa vychádza na strešnú hliadku."""
    d = Budova(focus, "guardhouse", -4, -9, 6, 0); A = d.c("ashlar")
    d.box(-4, -9, 6, 0, -1, 8, A); d.floors(-3, -8, 5, -1, -1, P)
    d.bay(1, 0, 0, 3); d.gate(1, 0, 0)
    for x in (-1, 3): d.post("column", x, 0, 3, 0); d.hang("lantern", x, 2, 1)
    d.belt("cornice", 4, -4, -9, 6, 0); d.floors(-3, -8, 5, -1, 4)
    for x in (-2, 1, 4): d.tall("window", x, 5, 0); d.tall("window", x, 5, -9, "north")
    for z in (-7, -4, -2): d.tall("window", 6, 1, z, "east"); d.tall("window", 6, 5, z, "east")
    d.add("window", 4, 1, 0); d.add("window", 4, 2, 0)
    d.floors(-3, -8, 5, -1, 8, P); d.belt("cornice", 8, -4, -9, 6, 0)
    for x in range(-4, 7):
        for z in (-9, 0): d.put(x, 9, z, A); d.put(x, 10, z, A) if (x + 4) % 2 == 0 else None
    for z in range(-8, 0):
        d.put(6, 9, z, A); d.put(6, 10, z, A) if z % 2 == 0 else None
        d.put(-4, 9, z, A); d.put(-4, 10, z, A) if z % 2 == 0 else None
    d.tower(-8, -8, 14, A, floors=(4, 8), doors=((0, "east"), (5, "east"), (9, "east")))
    for y in (0, 5, 9): d.fill(-4, y, -6, -4, y + 1, -6, None)
    d.inner(-4, 0, -6, "east"); d.inner(-4, 5, -6, "east"); d.fill(-4, 9, -6, -4, 10, -6, None)
    d.inner(-4, 9, -6, "east")
    # dole hliadka, hore zbrojnica
    d.stamp("guard_post", 1, 0, -6); d.piece("counter", 0, 0, -6, "south", kind=3); d.piece("counter", 2, 0, -6, "south", kind=0); d.piece("chair", 1, 0, -7, "south")
    d.seats(-1, 0, -3, ("west", "east"), 1); d.bench(5, 0, -2, "west"); d.wardrobe(-3, 0, -8, "south"); d.put(5, 0, -8, BARREL); d.put(4, 0, -8, "chest[facing=south,type=single,waterlogged=false]")
    d.fill(4, 0, -8, 5, 0, -8, None); d.stairs(5, 0, -3, "north", 5)
    d.seats(0, 5, -3, ("west", "east", "south"), 2); d.put(-3, 5, -8, "smithing_table"); d.put(-2, 5, -8, "grindstone[face=floor,facing=north]"); d.put(0, 5, -8, "chest[facing=south,type=single,waterlogged=false]"); d.wardrobe(2, 5, -8, "south"); d.bench(-3, 5, -2, "east")
    for x in (-1, 3): d.lamp(x, 4, -5); d.lamp(x, 4, -2); d.lamp(x, 8, -5); d.lamp(x, 8, -2)
    d.put(1, 9, -4, M); d.put(1, 10, -4, "campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
    d.flag(-2, 7, 1, h=3); d.flag(6, 7, 1, h=3)
    for x in (-3, 6): d.put(x, 0, 2, d.t("lion"))
    d.yard(-9, -10, 7, 3)
    return d, (1, 0, 0)


def urad(focus):
    """Úrad: mestský palác, dole prepážky, hore archív a pracovňa; na streche terasa a stan z medi."""
    d = Budova(focus, "office", -6, -12, 6, 0); W = d.paint
    top = d.palac(0, W); d.terrace(top, -6, 6, -12, 0); d.hip(-4, -10, 4, -2, top)
    for x in (-3, -2, -1, 1, 2): d.piece("counter", x, 0, -6, "south", kind=3 if x % 2 else 0)
    d.stamp("office_desk", 0, 0, -6); d.piece("chair", 0, 0, -7, "south"); d.piece("chair", -2, 0, -7, "south"); d.piece("counter", -5, 0, -6, "south", kind=0); d.piece("counter", -4, 0, -6, "south", kind=3)
    d.bench(-5, 0, -2, "east"); d.bench(-5, 0, -3, "east"); d.fill(-1, 0, -4, 1, 0, -2, d.rug + "_carpet")
    d.books(-5, 0, -11, -2, 2, -11); d.wardrobe(1, 0, -11, "south"); d.seats(-3, 0, -9, ("west", "east"), 3)
    d.stairs(5, 0, -2, "north", 5)
    d.fill(-5, 5, -8, 5, 7, -8, W); d.inner(-1, 5, -8, "north")
    for x in (-5, -3, 2, 4): d.books(x, 5, -11, x, 7, -10)
    d.seats(-3, 5, -3, ("west", "east"), 3)
    d.wardrobe(-5, 5, -5, "south")
    d.put(1, 5, -1, "cartography_table")
    for x in (-3, 2):
        for z in (-3, -8): d.lamp(x, 4, z)
        for z in (-3, -6, -10): d.lamp(x + 1, 8, z)
    d.flag(-2, 7, 1); d.flag(2, 7, 1)
    for x in (-6, 6): d.put(x, 0, 2, d.t("pedestal"))
    d.yard(-7, -13, 7, 3)
    return d, (0, 0, 0)


# ---------------------------------------------------------------- dielne
def pekaren(focus):
    """Pekáreň: obchod s výkladom, za pultom pece, hore múčnica; vzadu kamenná pec s vlastným komínom."""
    d = Budova(focus, "bakery", -6, -11, 6, 0); A = d.c("ashlar")
    ridge = d.mestiansky(((-5, -3), (3, 5)), 0, (-4, 0, 4))
    # kamenná pec presahujúca von
    d.fill(-4, 0, -13, 0, 2, -12, A); d.fill(-3, 3, -13, -1, 3, -12, A); d.fill(-2, 4, -13, -2, ridge, -12, A); d.fill(-2, 5, -12, -2, ridge, -12, None); d.chimney(-2, -13, 4, ridge)
    d.stamp("bread_oven", -2, 0, -10); d.put(-3, 0, -10, "furnace[facing=south,lit=true]"); d.put(-1, 0, -10, "smoker[facing=south,lit=true]")
    d.piece("counter", -5, 0, -10, "south", kind=1); d.piece("counter", -4, 0, -10, "south", kind=3); d.put(1, 0, -10, BARREL); d.put(2, 0, -10, BARREL); d.put(2, 1, -10, BARREL)
    for x in range(-5, 2): d.piece("counter", x, 0, -5, "south", kind=(1, 2, 1, 0)[x % 4])
    d.seats(-4, 0, -8, ("east",), 2); d.crates(-5, -1, 1); d.crates(-4, -1, 2); d.crates(2, -1, 3)
    d.stairs(5, 0, -2, "north", 5)
    # múčnica
    for x, z in ((-5, -10), (-4, -10), (-5, -9), (-2, -10), (-1, -10)): d.put(x, 5, z, BARREL)
    d.put(-5, 6, -10, BARREL); d.put(1, 5, -10, HAY); d.put(2, 5, -10, HAY); d.put(1, 6, -10, HAY)
    d.seats(-3, 5, -4, ("west", "east"), 2)
    for x, z in ((-3, -3), (1, -3), (-3, -8), (1, -8)): d.lamp(x, 4, z)
    # stolíky pred obchodom
    for x in (-4, 4): d.seats(x, 0, 3, ("west", "east"), 1)
    for x in (-7, 7): d.put(x, 0, 2, d.t("pedestal"))
    d.yard(-7, -14, 7, 4)
    return d, (0, 0, 0)


def kuchyna(focus):
    """Kuchyňa osady: jedáleň s dlhými stolmi pod otvoreným krovom, vzadu ohniská s dvoma komínmi, vpredu krytá veranda."""
    d = Budova(focus, "kitchen", -7, -14, 7, 0)
    ridge = d.hala(4, 2, floor=d.floor + "_planks")
    d.door("south", 0, 0, 0); d.add("glazing", -1, 1, 0); d.add("glazing", 1, 1, 0)
    for c in (-4, 4): d.tall("casement", c - 1, 1, 0, h=1); d.tall("casement", c + 1, 1, 0, h=1)
    d.sides("casement", 1, (-3, -7, -11), 1); d.sides("casement", 3, (-5, -9), 2); d.tall("casement", 0, 7, 0); d.tall("casement", 0, 7, -14, "north")
    # veranda
    d.pillars((-7, -3, 3, 7), (3,), 0, 2); d.fill(-7, 3, 3, 7, 3, 3, d.log("x"))
    for x in range(-8, 9): d.put(x, 4, 3, d.tile("north")) ; d.put(x, 4, 2, d.c("tile_slab") + "[type=top]"); d.put(x, 5, 1, d.c("tile_slab") + "[type=bottom]")
    d.hang("lantern", -2, 2, 1); d.hang("lantern", 2, 2, 1)
    for x in (-5, 5): d.bench(x, 0, 1, "south")
    # stoly
    for x in (-4, 3):
        for z in range(-8, -2): d.piece("table", x, 0, z, set=(1, 2, 0)[z % 3]); d.piece("chair", x - 1, 0, z, "east"); d.piece("chair", x + 1, 0, z, "west")
    # ohniská
    d.stamp("stove", 0, 0, -13)
    for x, s in ((-3, "furnace[facing=south,lit=true]"), (-2, "smoker[facing=south,lit=true]"), (2, "smoker[facing=south,lit=true]"), (3, "furnace[facing=south,lit=false]"), (-6, BARREL), (6, BARREL), (5, "water_cauldron[level=3]")): d.put(x, 0, -13, s)
    d.piece("counter", -5, 0, -13, "south", kind=1); d.piece("counter", -4, 0, -13, "south", kind=2); d.piece("counter", -1, 0, -13, "south", kind=3); d.piece("counter", 1, 0, -13, "south", kind=1); d.piece("counter", 4, 0, -13, "south", kind=2)
    for x in (-3, -2, -1, 1, 2): d.piece("counter", x, 0, -10, "south", kind=x % 3)
    for x in (-3, 3): d.fill(x, 1, -14, x, ridge - 2, -14, d.c("ashlar")); d.chimney(x, -14, 1, ridge)
    d.yard(-8, -16, 8, 5)
    return d, (0, 0, 0)


def pivovar(focus):
    """Pivovar: kade popri stenách pod vysokým krovom, chmeľ na trámoch, medená vežička na hrebeni a šenk na dvore."""
    d = Budova(focus, "brewery", -6, -13, 6, 0)
    ridge = d.hala(5, 2)
    d.bay(0, 0, 0, 3); d.gate(0, 0, 0)
    for x in (-2, 2): d.fill(x, 0, 0, x, 3, 0, d.log()); d.hang("lantern", x, 2, 1)
    for x in (-4, 4): d.tall("casement", x, 1, 0, h=1); d.tall("casement", x, 4, 0)
    d.sides("casement", 1, (-3, -7, -11), 1); d.sides("casement", 4, (-3, -7, -11)); d.tall("casement", 0, 8, 0)
    # vežička na hrebeni
    d.box(-1, -8, 1, -6, ridge, ridge + 2, d.floor + "_planks", d.log()); d.fill(0, ridge + 1, -8, 0, ridge + 1, -6, d.trap("south")); d.put(0, ridge + 1, -7, None)
    for (x, z) in ((0, -8), (0, -6), (-1, -7), (1, -7)): d.put(x, ridge + 1, z, d.fence())
    d.B.update({(x, ridge + 3, z): "waxed_oxidized_cut_copper" for x in (-1, 0, 1) for z in (-8, -7, -6)}); d.put(0, ridge + 4, -7, "waxed_oxidized_cut_copper"); d.put(0, ridge + 5, -7, "end_rod[facing=up]")
    for f, (dx, dz) in D.items(): d.put(dx, ridge + 4, -7 + dz, d.st("waxed_oxidized_cut_copper", OPP[f]))
    # kade
    for z in (-11, -8, -5): d.stamp("brew_vat", -5, 0, z, "east"); d.stamp("brew_vat", 5, 0, z, "west")
    for z in (-10, -6): d.put(-5, 0, z, BARREL); d.put(5, 0, z, BARREL); d.put(-5, 1, z, BARREL)
    d.barrels(-3, 0, -12, 3); d.barrels(1, 0, -12, 3)
    d.put(0, 0, -12, "furnace[facing=south,lit=true]"); d.chimney(0, -13, 1, ridge + 1)
    d.seats(0, 0, -7, ("west", "east"), 1); d.piece("counter", -3, 0, -2, "south", kind=2); d.piece("counter", -4, 0, -2, "south", kind=0); d.stamp("tap", -5, 0, -2, "east")
    d.put(4, 0, -2, HAY); d.put(5, 0, -2, HAY); d.put(5, 1, -2, HAY)
    # šenk
    for x in (-4, 4): d.seats(x, 0, 3, ("west", "east"), 2)
    d.barrels(-6, 0, 1, 2); d.barrels(5, 0, 1, 2)
    for x in (-7, 7): d.fill(x, 0, 5, x, 3, 5, d.fence()); d.put(x, 4, 5, "lantern[hanging=false,waterlogged=false]")
    for x in range(-6, 7): d.put(x, 3, 5, d.t("garland"))
    d.yard(-8, -15, 8, 6)
    return d, (0, 0, 0)


def kovacna(focus):
    """Kováčňa: tri otvorené oblúky do ulice, veľká vyhňa s komínom, vzadu sklad železa."""
    d = Budova(focus, "smithy", -6, -11, 6, 0); A = d.c("ashlar")
    d.floors(-6, -11, 6, 0, -1, A); d.box(-6, -11, 6, 0, 0, 4, A, None)
    for x in (-6, -2, 2, 6): d.fill(x, 0, 0, x, 3, 0, A); d.put(x, 0, 1, d.ash("north")) if x in (-6, 6) else None
    for c in (-4, 0, 4): d.bay(c, 0, 0, 3, True)
    d.beam(-6, -11, 6, 0, 5); ridge = d.pitched(5, d.gable_face(5), 0)
    d.tall("casement", 0, 7, 0); d.sides("casement", 2, (-3, -9), 1)
    for z in (-3, -7): d.fill(-5, 5, z, 5, 5, z, d.log("x")); [d.lamp(x, 5, z) for x in (-3, 3)]
    # vyhňa
    d.fill(-3, 0, -9, 1, 0, -7, None)
    d.fill(-3, 0, -7, 1, 4, -7, None)
    d.fill(-5, 0, -8, 5, 4, -8, d.c("plaster")); d.inner(4, 0, -8, "north")
    d.fill(-3, 0, -7, 1, 2, -7, A); d.fill(-2, 3, -7, 0, 4, -7, A); d.fill(-1, 5, -7, -1, ridge, -7, A); d.chimney(-1, -7, 5, ridge + 1)
    d.stamp("forge", -1, 0, -7); d.put(-1, 1, -7, "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]")
    d.put(-3, 0, -7, "blast_furnace[facing=south,lit=true]"); d.put(1, 0, -7, "blast_furnace[facing=south,lit=true]")
    d.put(-1, 0, -4, "anvil[facing=east]"); d.put(-5, 0, -4, "water_cauldron[level=3]"); d.put(-5, 0, -6, "smithing_table"); d.put(-5, 0, -5, "grindstone[face=floor,facing=north]")
    d.put(3, 0, -4, "anvil[facing=east]"); d.piece("counter", 5, 0, -4, "west", kind=0); d.piece("counter", 5, 0, -5, "west", kind=3)
    # sklad
    for x in (-5, -4, -2): d.put(x, 0, -10, BARREL)
    d.put(-5, 1, -10, BARREL); d.put(0, 0, -10, "chest[facing=south,type=single,waterlogged=false]"); d.wardrobe(2, 0, -10, "south")
    d.hang("lantern", -2, 2, 1); d.hang("lantern", 2, 2, 1)
    d.put(-6, 0, 2, BARREL); d.put(6, 0, 2, "anvil[facing=north]"); d.flag(0, 4, 1, h=1)
    d.yard(-7, -12, 7, 3)
    return d, (0, 0, 0)


def pila(focus):
    """Píla: krytá hala bez bočných stien, vodné koleso v žľabe a dvor s kmeňmi."""
    d = Budova(focus, "sawmill", -6, -14, 6, 0); Q = d.floor + "_planks"
    d.floors(-6, -14, 6, 0, -1, Q)
    d.pillars((-6, 6), (0, -4, -8, -14), 0, 4); d.beam(-6, -14, 6, 0, 5); ridge = d.pitched(5, d.gable_face(5), 0)
    for x in (-6, 6):
        for z in (0, -4, -8): d.put(x, 4, z - 1, d.st(d.wood, "south", True)); d.put(x, 4, z + 1, d.st(d.wood, "north", True)) if z else None
    for x, f in ((-5, "west"), (5, "east")): d.put(x, 4, 0, d.st(d.wood, f, True))
    for z in (-4, -8): d.fill(-5, 5, z, 5, 5, z, d.log("x")); [d.lamp(x, 5, z) for x in (-3, 3)]
    # vzadu uzavretý sklad dosiek
    d.box(-6, -14, 6, -10, 0, 4, Q, d.log()); d.inner(0, 0, -10, "south"); d.fill(-5, 5, -10, 5, 5, -10, d.log("x"))
    d.add("casement", -3, 1, -10); d.add("casement", 3, 1, -10); d.add("casement", -3, 1, -14, "north"); d.add("casement", 3, 1, -14, "north")
    d.fill(-5, 0, -13, -3, 1, -13, Q); d.fill(3, 0, -13, 5, 0, -13, d.log("x")); d.wardrobe(1, 0, -13, "south"); d.piece("counter", -1, 0, -13, "south", kind=0); d.lamp(-2, 5, -12, 1); d.lamp(2, 5, -12, 1)
    # rezacie stoly a kmeň na posuve
    d.stamp("saw_bench", 0, 0, -6); d.put(-1, 0, -6, d.log("x")); d.put(1, 0, -6, d.log("x")); d.put(2, 0, -6, d.log("x"))
    d.fill(-5, 0, -7, -4, 0, -5, d.log("z")); d.fill(-5, 1, -7, -5, 1, -5, d.log("z")); d.put(4, 0, -3, "crafting_table")
    d.fill(3, 0, -9, 5, 1, -9, Q)
    # vodné koleso
    d.fill(7, -1, -11, 9, -1, -1, d.c("ashlar")); d.fill(8, -2, -11, 8, -2, -1, d.c("ashlar")); d.fill(8, -1, -10, 8, -1, -2, "water[level=0]")
    d.wheel(8, 4, -6, 4, (6, 7, 9)); d.fill(9, 0, -6, 9, 3, -6, d.fence())
    # dvor
    d.pile(-8, -9, 6, "z"); d.pile(-5, 3, 4, "x"); d.crane(5, 3, 5, 3, "west", d.log("x"))
    d.yard(-9, -15, 10, 5); d.dirt(lambda x, z: abs(x) < 2)
    return d, (0, 0, 0)


def kamenarstvo(focus):
    """Kamenárstvo: dielňa pod mramorovým štítom a dvor s kvádrami, žeriavom a rozrobenou sochou."""
    d = Budova(focus, "masonry", -6, -10, 6, 0); A = d.c("ashlar")
    d.box(-6, -10, 6, 0, -1, 4, A); d.floors(-5, -9, 5, -1, -1, P)
    for x in (-6, -2, 2, 6): d.post("column", x, 0, 3, 0)
    for c in (-4, 4): d.bay(c, 0, 0, 3, True)
    d.bay(0, 0, 0, 3); d.gate(0, 0, 0)
    for z in (-3, -7): d.tall("window", -6, 1, z, "west"); d.tall("window", 6, 1, z, "east")
    d.belt("cornice", 5, -6, -10, 6, 0); d.floors(-5, -9, 5, -1, 5); d.low(6, M); d.put(0, 7, 1, d.t("medallion"))
    d.stamp("mason_bench", -2, 0, -7); d.put(-3, 0, -7, "stonecutter[facing=south]"); d.put(-1, 0, -7, "stonecutter[facing=south]")
    d.fill(3, 0, -9, 5, 0, -9, M); d.put(4, 1, -9, M); d.put(5, 1, -9, d.t("pedestal")); d.put(3, 0, -5, d.t("pillar")); d.put(3, 1, -5, d.t("pillar")); d.put(5, 0, -3, d.t("lion", "west"))
    d.wardrobe(-5, 0, -9, "south"); d.piece("counter", -5, 0, -4, "east", kind=0); d.piece("counter", -5, 0, -5, "east", kind=3); d.bench(5, 0, -6, "west"); d.put(0, 0, -9, BARREL)
    for x in (-3, 3):
        for z in (-3, -7): d.lamp(x, 5, z)
    # dvor
    d.fill(-6, 0, 4, -4, 0, 5, M); d.fill(-6, 1, 4, -5, 1, 4, M); d.crane(-3, 6, 6, 3, "east", M)
    d.put(5, 0, 3, d.t("pedestal")); d.put(3, 0, 5, M); d.put(3, 1, 5, d.t("statue")); d.fill(4, 0, 6, 4, 3, 6, d.fence()); d.fill(2, 0, 6, 2, 3, 6, d.fence()); d.put(3, 3, 6, d.floor + "_planks"); d.put(2, 3, 6, d.floor + "_planks"); d.put(4, 3, 6, d.floor + "_planks")
    d.put(6, 0, 5, A); d.put(6, 0, 6, d.st(M, "south"))
    d.yard(-7, -11, 7, 7)
    return d, (0, 0, 0)


def stavitel(focus):
    """Staviteľ: dom s rysovňou, hore sklad náradia, vedľa žeriav a lešenie."""
    d = Budova(focus, "builder", -4, -8, 4, 0); Q = d.floor + "_planks"
    d.mestiansky(((1, 3),), -2, (-2, 2))
    d.stamp("drafting_table", -1, 0, -5); d.piece("chair", -1, 0, -6, "south"); d.piece("counter", -3, 0, -7, "south", kind=3); d.piece("counter", -2, 0, -7, "south", kind=0); d.books(0, 0, -7, 1, 1, -7)
    d.bench(-3, 0, -3, "east"); d.stairs(3, 0, -2, "north", 5)
    d.lamp(-1, 4, -3); d.lamp(-1, 4, -6)
    d.wardrobe(-3, 5, -7, "south"); d.put(-1, 5, -7, "cartography_table"); d.put(0, 5, -7, "chest[facing=south,type=single,waterlogged=false]"); d.seats(-1, 5, -3, ("west", "east"), 3)
    # dvor: žeriav, dosky, kameň, lešenie
    d.crane(7, -3, 7, 3, "south", d.c("ashlar"))
    d.fill(6, 0, -7, 8, 0, -6, Q); d.fill(6, 1, -7, 7, 1, -7, Q); d.fill(8, 0, 1, 9, 0, 1, d.c("ashlar")); d.put(8, 1, 1, d.c("ashlar"))
    d.yard(-5, -9, 9, 3)
    for x in range(5, 10):
        for z in range(-8, 1): d.put(x, -1, z, P); d.put(x, 0, z, None) if any(k in d.B.get((x, 0, z), "") for k in ("tulip", "grass", "leaves", "dandelion", "poppy", "allium", "bluet", "daisy", "cornflower", "lily")) else None
    return d, (-2, 0, 0)


def sklad(focus):
    """Sklad: dve podlažia regálov, stupňovitý štít s kladkou a široká brána pre vozy."""
    d = Budova(focus, "warehouse", -8, -15, 8, 0); W = d.paint2; A = d.c("ashlar"); Q = d.floor + "_planks"
    d.box(-8, -15, 8, 0, -1, 3, A); d.floors(-7, -14, 7, -1, -1, Q)
    for c in (-6, 6): d.bay(c, 0, 0, 3, sill=M)
    d.fill(-3, 0, 0, 3, 3, 0, A); d.fill(-2, 0, 0, 2, 2, 0, None)
    for x in range(-2, 3): d.add("arcade", x, 3, 0)
    for x in (-3, 3): d.hang("lantern", x, 2, 1)
    d.belt("cornice", 4, -8, -15, 8, 0); d.floors(-7, -14, 7, -1, 4, Q); d.walls(-8, -15, 8, 0, 5, 7, "board", ("south",)); d.fill(-8, 5, 0, 8, 7, 0, W); [d.fill(x, 5, 0, x, 7, 0, M) for x in (-8, 8)]; d.beam(-8, -15, 8, 0, 8)
    for x in (-6, -3, 3, 6): d.tall("window", x, 5, 0); d.tall("window", x, 5, -15, "north"); d.tall("window", x, 1, -15, "north")
    d.sides("window", 5, (-3, -7, -11)); d.sides("window", 1, (-7, -11))
    ridge = d.stepped(8, W)
    d.barrels(-1, 0, -10, 3); d.put(0, 0, -11, HAY); d.put(1, 0, -11, HAY); d.put(1, 1, -11, HAY)
    # nakladacie dvere s kladkou
    for y in (5, 6): d.put(0, y, 0, d.trap("south")); d.put(-1, y, 0, d.log()); d.put(1, y, 0, d.log())
    d.put(0, 5, 0, d.t("window")); d.put(0, 6, 0, d.t("window"))
    d.fill(0, 11, 1, 0, 11, 2, d.log("z")); d.fill(0, 8, 2, 0, 10, 2, "iron_chain[axis=y,waterlogged=false]"); d.put(0, 7, 2, BARREL)
    d.put(0, 13, 1, d.t("clock"))
    # regály: dole štyri rady, hore pri stenách
    d.stamp("warehouse", 0, 0, -5); d.piece("counter", -1, 0, -5, "south", kind=3); d.piece("counter", 1, 0, -5, "south", kind=0); d.piece("chair", 0, 0, -6, "south")
    for z in range(-13, -7):
        for x in (-7, -4, 4): d.shelf(x, 0, z)
    for z in range(-5, -1): d.shelf(-7, 0, z)
    for x in range(-2, 3): d.shelf(x, 0, -14)
    for z in range(-13, -1):
        if z not in (-7,): d.shelf(-7, 5, z)
    for x in range(-5, 5): d.shelf(x, 5, -14)
    for x, z in ((-3, -10), (-3, -9), (-3, -4), (2, -10), (2, -9)): d.put(x, 5, z, BARREL)
    d.put(-3, 6, -10, BARREL); d.put(2, 6, -10, BARREL); d.seats(1, 5, -4, ("west", "east"), 3)
    d.stairs(7, 0, -3, "north", 5)
    for x in (-5, 0, 4):
        for z in (-3, -8, -12): d.lamp(x, 4, z)
    for z in (-3, -7, -11): d.fill(-7, 8, z, 7, 8, z, d.log("x")); [d.lamp(x, 8, z) for x in (-4, 4)]
    d.barrels(-7, 0, 2, 2); d.put(5, 0, 2, BARREL); d.put(6, 0, 2, HAY); d.put(7, 0, 2, BARREL)
    d.yard(-9, -16, 9, 4)
    return d, (0, 0, 0)


# ---------------------------------------------------------------- vidiek
def statok(focus):
    """Statok: slamená stodola s otvorenou bránou, okrúhle silo a ohrada so záhonmi."""
    d = Budova(focus, "farm", -5, -11, 5, 0); Q = d.floor + "_planks"
    ridge = d.hala(3, 1, THATCH, Q)
    d.fill(-2, 0, 0, 2, 3, 0, None); d.pillars((-3, 3), (0,), 0, 3)
    for x, f in ((-2, "west"), (2, "east")): d.put(x, 3, 0, d.st(d.wood, f, True))
    d.sides("casement", 2, (-3, -7), 1); d.tall("casement", 0, 6, 0); d.add("casement", 0, 2, -11, "north")
    d.stamp("granary", 0, 0, -7)
    for x, y, z in ((-4, 0, -10), (-3, 0, -10), (-4, 1, -10), (-4, 0, -9), (4, 0, -10), (3, 0, -10), (4, 1, -10), (4, 0, -9)): d.put(x, y, z, HAY)
    d.piece("counter", -4, 0, -2, "east", kind=1); d.piece("counter", -4, 0, -3, "east", kind=0); d.put(-4, 0, -4, "composter[level=0]"); d.put(4, 0, -2, BARREL); d.put(4, 0, -3, BARREL); d.put(4, 1, -3, BARREL); d.bench(4, 0, -5, "west")
    d.put(3, 0, -7, HAY); d.put(4, 0, -7, HAY); d.put(4, 1, -7, HAY); d.put(-3, 0, -7, HAY); d.seats(-1, 0, -4, ("west", "east"), 2)
    # silo
    for x in range(6, 11):
        for z in range(-10, -5):
            k = max(abs(x - 8), abs(z + 8)); corner = abs(x - 8) == 2 and abs(z + 8) == 2
            if not corner: d.fill(x, -1, z, x, 8, z, d.log() if k == 2 and (x == 8 or z == -8) else Q if k == 2 else HAY)
    for x in range(5, 12):
        for z in range(-11, -4):
            r = abs(x - 8) + abs(z + 8)
            if r <= 4 and max(abs(x - 8), abs(z + 8)) <= 3: d.put(x, 9, z, "bamboo_mosaic")
            if r <= 2: d.put(x, 10, z, "bamboo_mosaic")
            if r <= 1: d.put(x, 11, z, "bamboo_mosaic")
    d.put(8, 12, -8, "bamboo_mosaic_slab[type=bottom,waterlogged=false]"); d.put(8, 13, -8, None)
    for y in range(0, 9): d.put(8, y, -5, "ladder[facing=south,waterlogged=false]")
    d.put(8, 9, -5, "bamboo_mosaic")
    # záhony a ohrada pred stodolou
    d.yard(-6, -12, 11, 8); d.dirt()
    d.patch(-5, 3, -3, 7)
    for x in range(4, 11):
        for z in (1, 7): d.put(x, 0, z, d.fence())
    for z in range(2, 7): d.put(10, 0, z, d.fence()); d.put(4, 0, z, d.fence() if z != 4 else f"{d.wood}_fence_gate[facing=west,in_wall=false,open=false,powered=false]")
    for x in range(5, 10):
        for z in range(2, 7): d.put(x, -1, z, "grass_block")
    d.put(8, 0, 5, HAY); d.put(6, 0, 6, "water_cauldron[level=3]"); d.put(3, 0, 1, BARREL)
    d.put(4, 1, 1, "lantern[hanging=false,waterlogged=false]"); d.put(10, 1, 7, "lantern[hanging=false,waterlogged=false]")
    return d, (0, 0, 0)


def lesnik(focus):
    """Lesník: zrubová chata so slamenou strechou, prístrešok na drevo a škôlka stromčekov."""
    d = Budova(focus, "forester", -4, -7, 4, 0); Q = d.floor + "_planks"
    d.floors(-4, -7, 4, 0, -1, Q)
    for y in range(3):
        for x in range(-4, 5): d.put(x, y, 0, d.log("x")); d.put(x, y, -7, d.log("x"))
        for z in range(-6, 0): d.put(-4, y, z, d.log("z")); d.put(4, y, z, d.log("z"))
    d.beam(-4, -7, 4, 0, 3); ridge = d.pitched(3, Q, 0, tile=THATCH)
    d.door("south", 0, 0, 0); d.add("casement", -2, 1, 0); d.add("casement", 2, 1, 0); d.hang("flower_box", -2, 0, 1); d.hang("flower_box", 2, 0, 1); d.hang("lantern", 1, 2, 1); d.add("casement", 0, 5, 0)
    d.sides("casement", 1, (-3,), 1)
    d.fill(-3, 3, -4, 3, 3, -4, d.log("x")); d.lamp(-1, 3, -4)
    d.put(-3, 0, -6, "furnace[facing=south,lit=true]"); d.chimney(-3, -7, 0, ridge + 1); d.piece("counter", -2, 0, -6, "south", kind=1); d.piece("bench", 3, 0, -6, "west"); d.seats(2, 0, -5, ("west",), 2)
    d.stamp("sawhorse", 6, 0, -2)
    # prístrešok
    d.pillars((8,), (0, -6), 0, 2, d.fence())
    for z in range(-7, 2):
        for x, t in ((5, "top"), (6, "top"), (7, "bottom"), (8, "bottom")): d.put(x, 3 if t == "top" else 3, z, f"bamboo_mosaic_slab[type={t},waterlogged=false]")
    d.pile(6, -6, 3, "z"); d.pile(7, -6, 3, "z")
    d.yard(-5, -8, 9, 5); d.dirt(lambda x, z: False)
    for i, x in enumerate((-4, -2, 3, 5, 7)): d.put(x, -1, 4, "grass_block"); d.put(x, 0, 4, ("spruce_sapling[stage=0]", "oak_sapling[stage=0]", "birch_sapling[stage=0]")[i % 3])
    return d, (0, 0, 0)


def bana(focus):
    """Baňa: ťažná veža s kolesom, skala so štôlňou, koľaje na dvor a kamenná kancelária."""
    d = Budova(focus, "mine", -4, -8, 4, 0); A = d.c("ashlar")
    d.x0, d.x1, d.z0, d.z1 = -10, -2, -8, 0
    # kancelária vľavo: hala okolo osi x = -6
    d.floors(-10, -8, -2, 0, -1, P); d.box(-10, -8, -2, 0, 0, 3, A, None); d.beam(-10, -8, -2, 0, 4); ridge = d.gable(-10, -8, -2, 0, 4, "z", "timber")
    d.door("south", -6, 0, 0)
    for x in (-8, -4): d.tall("casement", x, 1, 0); d.hang("flower_box", x, 0, 1); d.tall("casement", x, 1, -8, "north")
    d.tall("casement", -10, 1, -4, "west"); d.tall("casement", -2, 1, -6, "east"); d.hang("lantern", -5, 2, 1); d.hang("lantern", -7, 2, 1)
    d.fill(-9, 4, -4, -3, 4, -4, d.log("x")); d.lamp(-8, 4, -4); d.lamp(-4, 4, -4)
    d.stamp("ore_board", -6, 0, -6); d.piece("counter", -7, 0, -6, "south", kind=0); d.wardrobe(-9, 0, -7, "south"); d.bench(-9, 0, -4, "east"); d.seats(-4, 0, -3, ("west",), 3); d.put(-3, 0, -7, "chest[facing=south,type=single,waterlogged=false]"); d.put(-4, 0, -7, BARREL)
    # skala so štôlňou
    for x in range(0, 13):
        for z in range(-14, -5):
            k = math.hypot((x - 6) / 6.6, (z + 11) / 5.4)
            if k < 1:
                for y in range(-1, max(0, round(6.4 * math.sqrt(1 - k * k) + ((x * 5 + z * 3) % 3) * .5))): d.soft(x, y, z, ("stone", "andesite", "cobblestone", "stone", "tuff")[(x * 3 + y * 5 + z * 7) % 5])
    d.fill(5, 0, -12, 7, 2, -5, None); d.fill(5, -1, -12, 7, -1, -5, "gravel")
    for z in (-6, -9, -12): d.fill(5, 0, z, 5, 2, z, d.log()); d.fill(7, 0, z, 7, 2, z, d.log()); d.fill(5, 3, z, 7, 3, z, d.log("x"))
    d.fill(5, 3, -11, 7, 3, -7, "stone"); d.fill(4, 0, -13, 8, 3, -13, "stone")
    for z in (-7, -10): d.put(6, 2, z, "lantern[hanging=true,waterlogged=false]")
    for z in range(-12, 4): d.put(6, 0, z, "rail[shape=north_south,waterlogged=false]"); d.put(6, -1, z, "gravel" if z < 1 else P)
    # ťažná veža
    for x in (3, 9):
        for z in (-4, 0): d.fill(x, 0, z, x, 9, z, d.log())
    for y in (4, 9):
        for z in (-4, 0): d.fill(3, y, z, 9, y, z, d.log("x"))
        for x in (3, 9): d.fill(x, y, -3, x, y, -1, d.log("z"))
    for x, f in ((4, "west"), (8, "east")):
        for z in (-4, 0): d.put(x, 3, z, d.st(d.wood, f, True)); d.put(x, 8, z, d.st(d.wood, f, True))
    d.fill(4, 9, -3, 8, 9, -1, d.floor + "_planks"); d.wheel(6, 13, -2, 3, (5, 7)); d.fill(5, 10, -2, 5, 12, -2, d.fence()); d.fill(7, 10, -2, 7, 12, -2, d.fence())
    d.fill(3, 10, -4, 9, 10, -4, d.fence()); d.fill(3, 10, 0, 9, 10, 0, d.fence()); [d.fill(x, 10, -3, x, 10, -1, d.fence()) for x in (3, 9)]
    d.put(4, 8, -2, "lantern[hanging=true,waterlogged=false]"); d.put(8, 8, -2, "lantern[hanging=true,waterlogged=false]")
    d.x0, d.x1, d.z0 = -10, 12, -14
    d.put(1, 0, 1, BARREL); d.put(10, 0, 1, "cobblestone"); d.put(11, 0, 1, "stone"); d.put(10, 1, 1, "cobblestone"); d.put(1, 0, -1, BARREL)
    d.yard(-11, -15, 13, 4); d.dirt(lambda x, z: -8 < x < -4)
    return d, (-6, 0, 0)


def cintorin(focus):
    """Cintorín: mramorový chrámik s pamätnou stenou, náhrobky v radoch, cyprusy a múrik so zábradlím."""
    d = Budova(focus, "cemetery", -10, -11, 10, 11)
    d.fill(-3, -1, -10, 3, -1, -4, P); d.box(-3, -10, 3, -6, 0, 4, M); d.fill(-1, 0, -6, 1, 3, -6, None)
    for x in (-3, -1, 1, 3): d.post("pillar", x, 0, 3, -4)
    d.fill(-3, 4, -6, 3, 4, -4, M); d.belt("cornice", 4, -3, -10, 3, -4); d.floors(-2, -9, 2, -5, 4, M)
    for x in (-1, 0, 1): d.add("arcade", x, 3, -6)
    for z in (-8,): d.tall("window", -3, 1, z, "west"); d.tall("window", 3, 1, z, "east")
    x0, x1, z0, z1 = d.x0, d.x1, d.z0, d.z1; d.x0, d.x1, d.z0, d.z1 = -3, 3, -10, -4; d.low(5, M); d.x0, d.x1, d.z0, d.z1 = x0, x1, z0, z1
    d.stamp("memorial_stone", 0, 0, -9); d.put(-2, 0, -9, d.t("pedestal")); d.put(2, 0, -9, d.t("pedestal")); d.lamp(0, 4, -8)
    # múrik a brána
    for x in range(-10, 11):
        for z, f in ((-11, "north"), (11, "south")):
            if z == 11 and abs(x) <= 1: continue
            d.put(x, 0, z, d.t("pedestal" if x % 5 == 0 or (z == 11 and abs(x) == 2) else "balustrade", f))
    for z in range(-10, 11):
        for x, f in ((-10, "west"), (10, "east")): d.put(x, 0, z, d.t("pedestal" if z % 5 == 0 else "balustrade", f))
    for x in (-2, 2): d.fill(x, 0, 11, x, 3, 11, M); d.put(x, 4, 11, "lantern[hanging=false,waterlogged=false]")
    for x in (-1, 0, 1): d.add("arcade", x, 3, 11)
    # cesta, náhrobky, cyprusy, sochy
    d.fill(-1, -1, -3, 1, -1, 11, P); d.fill(-8, -1, 0, 8, -1, 0, P)
    for x in (-8, -6, -4, 4, 6, 8):
        for z in (-3, 3, 6, 9): d.stamp("headstone", x, 0, z)
    for x in (-8, 8): d.cypress(x, -8, 6)
    for x in (-9, 9): d.put(x, 0, 0, d.t("statue", "east" if x < 0 else "west"))
    for x in (-3, 3): d.put(x, 0, 1, "lantern[hanging=false,waterlogged=false]")
    for x in (-3, 3): d.put(x, 0, 7, "lantern[hanging=false,waterlogged=false]")
    d.yard(-10, -11, 10, 11)
    for (x, y, z), s in list(d.B.items()):                                 # nízka zeleň, aby bolo vidno náhrobky
        if y == 0 and "leaves" in s and max(abs(x), abs(z)) < 10 and d.B.get((x, 1, z)) is None: d.put(x, 0, z, d.flowers[(x + z) % 3])
    return d, (0, 0, 11)


# ---------------------------------------------------------------- voda
def pristav(focus):
    """Prístav: maják, dom rybárov a nábrežie s bazénom pre člny a žeriavom."""
    d = Budova(focus, "port", -5, -10, 5, 0); W = d.paint2
    ridge = d.hala(4, 2, floor=d.floor + "_planks")
    d.door("south", -2, 0, 0); d.hang("lantern", -1, 2, 1); d.hang("lantern", -3, 2, 1)
    for x in (1, 2, 3): d.put(x, 0, 0, d.wood + "_planks"); d.add("glazing", x, 1, 0); d.add("glazing", x, 2, 0); d.add("awning_teal", x, 3, 1)
    d.sides("casement", 1, (-3,), 1); d.tall("casement", -5, 3, -7, "west"); d.tall("casement", 0, 7, 0); d.add("casement", 0, 1, -10, "north")
    d.stamp("harbor_desk", 0, 0, -6); d.piece("counter", -1, 0, -6, "south", kind=3); d.piece("counter", 1, 0, -6, "south", kind=0); d.piece("chair", 0, 0, -7, "south")
    d.seats(3, 0, -3, ("west", "east"), 2); d.put(-4, 0, -9, BARREL); d.put(-3, 0, -9, BARREL); d.put(-4, 1, -9, BARREL); d.wardrobe(-1, 0, -9, "south"); d.bench(-4, 0, -5, "east"); d.books(2, 0, -9, 3, 1, -9)
    d.tower(6, -9, 16, W, floors=(5, 10), doors=((0, "south"),), light=True)
    # nábrežie s bazénom
    d.fill(-7, -3, 4, 3, -3, 9, "prismarine_bricks")
    for x in range(-7, 4):
        for z in range(4, 10): d.fill(x, -2, z, x, -1, z, M if x in (-7, 3) or z in (4, 9) else "water[level=0]")
    d.fill(-7, -3, 4, 3, -3, 9, None); d.fill(-6, -3, 5, 2, -3, 8, "prismarine_bricks")
    for x in (-7, -2, 3): d.put(x, 0, 9, d.t("pedestal"))
    for x in (-7, 3): d.put(x, 0, 4, d.log()); d.put(x, 1, 4, "lantern[hanging=false,waterlogged=false]")
    # čln
    for x in range(-4, 1):
        d.put(x, 0, 6, d.st(d.wood, "east" if x == 0 else "west") if x in (-4, 0) else f"{d.wood}_slab[type=bottom,waterlogged=false]")
        if x not in (-4, 0): d.put(x, 0, 5, d.trap("north", "bottom", True)); d.put(x, 0, 7, d.trap("south", "bottom", True))
    d.fill(-2, 1, 6, -2, 4, 6, d.fence()); d.fill(-2, 2, 7, -2, 4, 7, "white_wool"); d.fill(-2, 3, 8, -2, 3, 8, "white_wool")
    d.crane(7, 3, 6, 3, "south")
    d.barrels(8, 0, 1, 2); d.put(5, 0, 2, BARREL); d.crates(6, 1, 1)
    d.yard(-8, -11, 11, 10)
    return d, (-2, 0, 0)


def lodenica(focus):
    """Lodenica: vysoká krytá hala bez stien a v nej rozostavaná loď, po stranách dielne a žeriav."""
    d = Budova(focus, "shipyard", -8, -23, 8, 0); Q = d.floor + "_planks"
    d.floors(-8, -23, 8, 0, -1, P)
    zs = (0, -6, -12, -18, -23)
    d.pillars((-8, 8), zs, 0, 8); d.beam(-8, -23, 8, 0, 9); ridge = d.pitched(9, d.gable_face(9), 0)
    for x, f in ((-7, "west"), (7, "east")):
        for z in zs: d.put(x, 8, z, d.st(d.wood, f, True))
    for x in (-8, 8):
        for z in zs[1:]: d.put(x, 8, z + 1, d.st(d.wood, "north", True))
        for z in zs[:-1]: d.put(x, 8, z - 1, d.st(d.wood, "south", True))
    for z in (-6, -12, -18): d.fill(-7, 9, z, 7, 9, z, d.log("x")); [d.lamp(x, 9, z, 1) for x in (-5, 5)]
    # zadná stena s nárečím a police
    d.fill(-7, 0, -23, 7, 3, -23, Q); d.fill(-7, 4, -23, 7, 4, -23, d.log("x"))
    # trup: päť vrstiev, vpredu ostrý, vzadu len rebrá
    def half(z, y):
        t = (z + 20) / 16.0                                                # 0 = zadok, 1 = predok
        w = 3.3 * (1 - max(0, t - .45) ** 2 / .3025) if t > .45 else 3.3 - (.45 - t) * 1.6
        return round(max(0, w) * (0.45, .75, .95, 1.05, 1.1)[y])
    for z in range(-20, -3):
        d.put(0, 0, z, d.log("z"))
        for y in range(5):
            w = half(z, y)
            for x in range(-w, w + 1):
                skin = abs(x) == w or y == 0
                bare = z < -14 and y >= 2
                if bare: d.put(x, y + 1, z, d.log()) if abs(x) == w and z % 2 == 0 else None
                elif skin or y <= 2: d.put(x, y + 1, z, Q if y != 3 else d.wood + "_planks")
    d.fill(0, 4, -4, 0, 7, -4, d.log()); d.put(0, 7, -3, d.log("z"))
    d.fill(0, 4, -11, 0, 12, -11, d.log()); d.put(0, 9, -12, d.log("x"))
    for x in (-3, 3):
        for z in (-8, -13): d.fill(x, 0, z, x, 0, z, d.log())
    # schody na palubu
    for i in range(5):
        d.put(5, i, -14 + i, d.st(d.floor, "south"))
        if i: d.fill(5, 0, -14 + i, 5, i - 1, -14 + i, Q)
    d.fill(4, 4, -9, 5, 4, -9, Q)
    # pracovisko
    d.stamp("ship_table", -5, 0, -3); d.piece("counter", -6, 0, -3, "south", kind=0); d.piece("chair", -5, 0, -4, "south")
    d.pile(-7, -20, 6, "z"); d.fill(6, 0, -22, 7, 1, -20, Q); d.put(-4, 0, -22, "crafting_table"); d.put(-3, 0, -22, "smithing_table"); d.wardrobe(0, 0, -22, "south"); d.put(2, 0, -22, BARREL); d.put(3, 0, -22, BARREL); d.put(3, 1, -22, BARREL)
    d.bench(7, 0, -3, "west"); d.put(6, 0, -17, "anvil[facing=east]"); d.put(-6, 0, -9, BARREL)
    d.crane(5, 3, 7, 4, "west", d.log("x"))
    for x in (-8, 8): d.hang("lantern", x, 3, 1)
    d.yard(-9, -24, 9, 5)
    return d, (-4, 0, 0)


KINDS = {"market": trznica, "church": kostol, "school": skola, "academy": akademia, "infirmary": osetrovna, "guardhouse": strazny, "office": urad,
         "bakery": pekaren, "kitchen": kuchyna, "brewery": pivovar, "smithy": kovacna, "sawmill": pila, "masonry": kamenarstvo, "builder": stavitel, "warehouse": sklad,
         "farm": statok, "forester": lesnik, "mine": bana, "cemetery": cintorin, "port": pristav, "shipyard": lodenica}


def build(job):
    kind, focus = job
    d, door = KINDS[kind](focus)
    return d.save(door)


if __name__ == "__main__":
    kinds, places = [a for a in sys.argv[1:] if a in KINDS] or KINDS, [a for a in sys.argv[1:] if a in LOOK] or LOOK
    with ProcessPoolExecutor() as pool: write(dict(pool.map(build, [(k, f) for k in kinds for f in places])))
