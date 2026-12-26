#!/usr/bin/env python3
"""Verejné budovy v štýle moderný stredovek a antika (docs/civilization/35): radnica s hodinami, banka (pokladnica), kaviareň (krčma),
kúpele a aréna. Predok je na juhu (+z), bod (0, 0, 0) je prvý blok nad zemou.

Použitie: python3 tools/art/civ/verejne.py [druh …] (závesy, police a rámy doplní `zariadenie.py` samo; Hlavné mesto má len kúpele a arénu).
"""
import math, sys, zlib
import kontrola
from domy import D, OPP, RES, T as STYLE
from mesto import LOOK, Mesto, T
from detaily import save
from zariadenie import Dom

COPPER = "waxed_oxidized_cut_copper"
WOOD = {"craft": "spruce", "trade": "oak", "finance": "dark_oak", "university": "birch", "harbor": "spruce", "industry": "dark_oak"}      # nábytok, ako v zariadenie.py
C = "realms_civilization:"
LIFT = "realms_economy:lift"
SHARED = ("baths", "arena")                                                # nové druhy, starý plán nenahrádzajú
TILED = ("tavern", "bakery", "kitchen", "brewery", "smithy", "sawmill", "masonry", "builder", "warehouse", "farm", "forester", "mine", "port", "shipyard")      # škridla podľa zamerania, ostatné majú meď


class Stavba(Mesto):
    def __init__(self, focus, kind, x0, z0, x1, z1):
        self.focus, self.kind = focus, kind
        super().__init__("finance" if focus == "capital" else focus, True, "")
        self.x0, self.z0, self.x1, self.z1, self.door_at = x0, z0, x1, z1, 0
        self.set = C + WOOD[self.key]
        if self.rug == "orange": self.rug = "red"                          # oranžový koberec na podlahe vyzerá ako láva

    def c(self, part):
        return {"tile": COPPER, "tile_stairs": COPPER + "_stairs", "tile_slab": COPPER + "_slab"}.get(part) or super().c(part) if self.kind not in TILED else super().c(part)

    # ---- spoločné kusy
    def box(self, x0, z0, x1, z1, y0, y1, wall, corner=T + "marble"):
        """Štyri steny s mramorovými nárožiami."""
        for z in (z0, z1): self.fill(x0, y0, z, x1, y1, z, wall)
        for x in (x0, x1): self.fill(x, y0, z0, x, y1, z1, wall)
        if corner:
            for x in (x0, x1):
                for z in (z0, z1): self.fill(x, y0, z, x, y1, z, corner)

    def floors(self, x0, z0, x1, z1, y, s=None): self.fill(x0, y, z0, x1, y, z1, s or self.floor + "_planks")
    def belt(self, s, y, x0, z0, x1, z1): self.ring(y, s, x0, x1, z0, z1)

    def post(self, n, x, y0, y1, z, f="south"):
        for y in range(y0, y1 + 1): self.add(n, x, y, z, f)

    def bay(self, c, y, z, h=3, open=False, f="south", sill=None):
        """Pole na tri bloky: h blokov skla (alebo prázdna) a oblúk nad ním."""
        for d in (-1, 0, 1):
            x, zz = (c + d, z) if f in ("south", "north") else (z, c + d)
            for j in range(h):
                if open: self.put(x, y + j, zz, None)
                elif j == 0 and sill: self.put(x, y, zz, sill)
                else: self.add("glazing", x, y + j, zz, f)
            self.add("arcade" if open else "arch", x, y + h, zz, f)

    def gate(self, x, y, z, hinge="left"):
        for h in ("lower", "upper"): self.put(x, y + (h == "upper"), z, f"{T}door[facing=north,half={h},hinge={hinge},open=false,powered=false]")

    def inner(self, x, y, z, f="south"):
        """Dvere vo vnútornej stene."""
        for h in ("lower", "upper"): self.put(x, y + (h == "upper"), z, f"{super().c('door')}[facing={f},half={h},hinge=left,open=false,powered=false]")

    def lamp(self, x, top, z, chain=0):
        """Luster: visí na reťazi z pevného stropu vo výške top."""
        for i in range(chain): self.put(x, top - 1 - i, z, "iron_chain[axis=y,waterlogged=false]")
        self.put(x, top - 1 - chain, z, "lantern[hanging=true,waterlogged=false]")

    def piece(self, n, x, y, z, f=None, **st):
        st = ({"facing": f} if f else {}) | st
        self.put(x, y, z, f"{self.set}_{n}" + ("[" + ",".join(f"{k}={v}" for k, v in sorted(st.items())) + "]" if st else ""))
    def wardrobe(self, x, y, z, f): self.piece("wardrobe", x, y, z, f, half="lower"); self.piece("wardrobe", x, y + 1, z, f, half="upper")
    def seats(self, x, y, z, fs=("west", "east"), set=1):
        """Stôl so stoličkami okolo."""
        self.piece("table", x, y, z, set=set)
        for f in fs: self.piece("chair", x + D[f][0], y, z + D[f][1], OPP[f])
    def bench(self, x, y, z, f): self.piece("bench", x, y, z, f)
    def books(self, x0, y0, z0, x1, y1, z1): self.fill(x0, y0, z0, x1, y1, z1, "bookshelf")

    def stairs_x(self, x, y, z, f, n, rail):
        """Schodisko v smere osi x; rail = strana so zábradlím (−1 sever, 1 juh)."""
        dx = D[f][0]
        for i in range(n):
            a = x + dx * i
            if n - 4 <= i < n - 1: self.put(a, y + n - 1, z, None)
            if i > 1: self.put(a, y + i - 1, z, self.st(self.floor, OPP[f], True))
            self.put(a, y + i, z, self.st(self.floor, f))
        for i in range(0, n - 1): self.soft(x + dx * i, y + n, z + rail, self.fence())

    def dome(self, cx, cz, R, H, y):
        """Kupola z medených polblokov: škrupina hrubá jeden blok, bez medzier."""
        hh = {}
        for x in range(cx - int(R + 1), cx + int(R + 2)):
            for z in range(cz - int(R + 1), cz + int(R + 2)):
                r = math.hypot(x - cx, z - cz)
                if r <= R: hh[x, z] = max(1, round(2 * H * math.sqrt(1 - (r / (R + .35)) ** 2)))
        for (x, z), h in hh.items():
            low = min([hh.get((x + a, z + b), 0) for a, b in D.values()] + [h])
            for k in range(max(0, min(low, h - 2) // 2), (h + 1) // 2): self.put(x, y + k, z, COPPER + "_slab[type=bottom,waterlogged=false]" if h % 2 and k == h // 2 else COPPER)
        top = y + (hh[cx, cz] + 1) // 2
        self.put(cx, top, cz, super().c("ashlar_wall")); self.put(cx, top + 1, cz, "end_rod[facing=up]")
        return top

    def rugs(self, x0, z0, x1, z1, y): self.fill(x0, y, z0, x1, y, z1, self.rug + "_carpet")

    def flag(self, x, y, z, f="south", cloth=None, h=2):
        for j in range(h): self.put(x, y - j, z, self.t("banner_" + (cloth or self.cloth), f))

    def yard(self, x0, z0, x1, z1):
        """Pozemok: pod stavbou a pred ňou dlažba, inde tráva s kvetmi."""
        solid = {(x, z) for x, y, z in self.B if y == 0}
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if (x, -1, z) in self.B: continue
                if z > self.z1: self.put(x, -1, z, T + "paving"); continue
                self.put(x, -1, z, "grass_block"); h = zlib.crc32(f"{self.focus}{self.kind}:{x}:{z}".encode()) % 100
                if (x, z) not in solid and h < 60: self.put(x, 0, z, self.flowers[h % 3] if h < 30 else "short_grass" if h < 45 else self.hedge + "[persistent=true]")

    def save(self, door):
        self.fit(); pid = f"{self.focus}_{self.kind}" + ("" if self.kind in SHARED else "_m")
        before = dict(self.B); R = kontrola.audit(self.B, True)
        for c, s in list(self.B.items()):
            if s == LIFT and before.get(c) != LIFT:                         # výťah má len veža radnice
                if c in before: self.B[c] = before[c]
                else: self.B.pop(c)
            elif "wall_torch" in s:                                         # fakľu nahradí nástenný lampáš, pod rímsou vonku netreba nič
                x, y, z = c
                if self.x0 <= x <= self.x1 and self.z0 <= z <= self.z1: self.B[c] = self.t("lantern", s.split("facing=")[1].rstrip("]"))
                else: self.B.pop(c)
        B = {c: s if ":" in s.split("[")[0] else "minecraft:" + s for c, s in self.B.items()}
        save(pid, B); X, Y, Z = zip(*B)
        if self.focus != "capital" and self.kind != "cemetery":
            room = Dom(pid, self.focus, self.kind, (min(X), min(Z), max(X), max(Z)), own=True)
            for note in room.run(): print("!", pid, note)
            save(pid, room.B)
        if self.focus in ("trade", "capital"): print(pid, f"{max(X) - min(X) + 1}x{max(Z) - min(Z) + 1}x{max(Y) + 1}", len(B), "blokov, dostupné", R["dostupne"], "% postele", f"{R['postele_ok']}/{R['postele']}", "tma", R["tma"], "svetlá +", R["svetla"])
        return pid, f"{pid} {self.focus} {self.kind} {min(X)} {min(Z)} {max(X)} {max(Z)} {min(Y)} {max(Y)} south " + " ".join(map(str, door))


# ---------------------------------------------------------------- budovy
def radnica(focus):
    """Radnica: vežové hodiny idú podľa herného času, výťah vo veži vedie až k zvonu, hore je poradná sieň otvorená do krovu."""
    d = Stavba(focus, "town_hall", -9, -12, 8, 0); M = T + "marble"; W = d.paint
    # hlavná budova
    d.box(-9, -12, 8, 0, -1, 9, W); d.floors(-8, -11, 7, -1, -1, T + "paving")
    for x in (-4, 0, 4, 8): d.post("column", x, 0, 3, 0)
    for c in (-2, 6): d.bay(c, 0, 0, 3, sill=M)
    d.bay(2, 0, 0, 3); d.gate(2, 0, 0)
    d.belt("mosaic", 4, -9, -12, 8, 0); d.floors(-8, -11, 7, -1, 4)
    for x in (-4, 0, 4, 8): d.fill(x, 5, 0, x, 8, 0, M)
    for c in (-2, 2, 6): d.bay(c, 5, 0, 3)
    for z in (-10, -7, -3): d.tall("window", 8, 1, z, "east"); d.tall("window", 8, 6, z, "east")
    for z in (-10, -7): d.tall("window", -9, 1, z, "west"); d.tall("window", -9, 6, z, "west")
    for x in (-7, -2, 2, 6): d.tall("window", x, 1, -12, "north"); d.tall("window", x, 6, -12, "north")
    d.belt("cornice", 9, -9, -12, 8, 0)
    # strecha nad sieňou a stupňovitý štít
    d.fill(-5, 5, -11, -5, 9, -1, W); d.gable(-4, -12, 8, 0, 9, "z", "plaster", 0, False)
    for x in range(-5, 10):
        for y in range(10, 20): d.B.pop((x, y, 0), None)
    for z in (-12, 0):
        for x in range(-4, 9):
            k = 6 - abs(x - 2)
            d.fill(x, 10, z, x, 10 + k, z, W); d.put(x, 11 + k, z, M + "_slab[type=bottom]") if z == 0 else None
    d.put(2, 12, 1, d.t("medallion")); d.fill(-4, 9, 0, 8, 9, 0, None); [d.add("cornice", x, 9, 0) for x in range(-4, 9)]
    # terasa vedľa veže
    d.floors(-8, -11, -6, -5, 9, T + "paving")
    for z in range(-12, -4): d.put(-9, 10, z, d.t("balustrade", "west"))
    for x in range(-8, -5): d.put(x, 10, -12, d.t("balustrade", "north"))
    d.put(-9, 10, -12, d.t("pedestal"))
    # veža
    for y0, y1 in ((-1, 3), (5, 8), (10, 13)): d.box(-9, -4, -5, 0, y0, y1, W)
    for y, s in ((4, "mosaic"), (9, "cornice"), (14, "cornice"), (19, "cornice")): d.belt(s, y, -9, -4, -5, 0)
    for y in (-1, 4, 9, 14, 19): d.floors(-8, -3, -6, -1, y, T + "paving")
    d.tall("window", -7, 1, 0); d.tall("window", -7, 6, 0); d.tall("window", -9, 1, -2, "west"); d.tall("window", -9, 6, -2, "west")
    d.put(-7, 12, 1, d.t("tower_clock")); d.put(-10, 12, -2, d.t("tower_clock", "west"))
    for f, c, z in (("south", -7, 0), ("north", -7, -4), ("west", -2, -9), ("east", -2, -5)):
        d.bay(c, 15, z, 3, True, f)
        for k in (-1, 0, 1): d.put(*((c + k, 15, z) if f in ("south", "north") else (z, 15, c + k)), d.t("balustrade", f))
    for x in (-9, -5):
        for z in (-4, 0): d.fill(x, 15, z, x, 18, z, M)
    d.spire(-9, -4, -5, 0, 20)
    for y in (-1, 4, 9, 14): d.put(-7, y, -2, LIFT)
    d.put(-7, 18, -2, "bell[attachment=ceiling,facing=north,powered=false]"); d.put(-6, 18, -3, "lantern[hanging=true,waterlogged=false]")
    d.inner(-5, 0, -2, "east"); d.inner(-5, 5, -2, "east"); d.inner(-7, 10, -4, "north"); d.inner(-7, 0, -4, "north")
    for y in (4, 9, 14): d.lamp(-8, y, -1)
    # prízemie: vestibul s úradom, archív vo vedľajšom krídle, vzadu dve kancelárie
    d.fill(-5, 0, -11, -5, 3, -5, W); d.inner(-5, 0, -9, "east")
    d.fill(-4, 0, -8, 5, 3, -8, W); d.fill(1, 0, -11, 1, 3, -9, W); d.inner(-2, 0, -8, "north"); d.inner(4, 0, -8, "north")
    d.put(1, 0, -6, C + "town_hall[facing=south]"); d.piece("counter", 0, 0, -6, "south", kind=0); d.piece("counter", 2, 0, -6, "south", kind=0); d.piece("chair", 1, 0, -7, "south")
    d.bench(-3, 0, -7, "south")
    d.bench(-4, 0, -4, "east"); d.bench(-4, 0, -5, "east"); d.rugs(1, -4, 3, -2, 0)
    d.books(-8, 0, -11, -8, 2, -11); d.books(-6, 0, -11, -6, 2, -11); d.piece("counter", -8, 0, -9, "east", kind=3); d.seats(-7, 0, -7, ("west",), 3); d.put(-7, 0, -11, "lectern[facing=south,has_book=true,powered=false]")
    d.seats(-2, 0, -10, ("west", "east"), 3); d.wardrobe(-4, 0, -11, "south"); d.seats(4, 0, -10, ("west", "east"), 3); d.wardrobe(7, 0, -11, "south")
    for x, z in ((-2, -5), (5, -4), (2, -3), (-2, -10), (4, -10), (-7, -8)): d.lamp(x, 4, z)
    d.stairs(7, 0, -2, "north", 5)
    d.fill(6, 0, -7, 7, 3, -7, None)
    # poschodie: poradná sieň do krovu, byt starostu v krídle
    for z in (-9, -5, -2): d.fill(-3, 9, z, 7, 9, z, d.log("x")); [d.lamp(x, 9, z, 1) for x in (-1, 4)]
    for x in range(-1, 4): d.piece("table", x, 5, -6, set=3 if x % 2 else 0); d.piece("chair", x, 5, -7, "south"); d.piece("chair", x, 5, -5, "north")
    d.piece("chair", -2, 5, -6, "east"); d.piece("chair", 4, 5, -6, "west"); d.put(1, 5, -10, "lectern[facing=south,has_book=true,powered=false]"); d.rugs(-1, -10, 3, -9, 5)
    d.books(-4, 5, -11, -3, 6, -11); d.books(6, 5, -11, 7, 6, -11)
    d.bench(-4, 5, -9, "east")
    d.fill(-8, 5, -4, -6, 8, -4, W); d.inner(-5, 5, -10, "east")
    d.beds([(-7, 5, -7, "west"), (-7, 5, -9, "west")]); d.wardrobe(-8, 5, -11, "south"); d.piece("nightstand", -8, 5, -8, "east", lit="true"); d.lamp(-7, 9, -6)
    d.hang("lantern", 0, 2, 1); d.hang("lantern", 4, 2, 1); d.hang("lantern", -5, 2, 1)
    d.flag(0, 8, 1); d.flag(4, 8, 1); d.flag(-4, 8, 1)
    for x in (-1, 5): d.put(x, 0, 2, d.t("pedestal"))
    for x in (-9, 8): d.put(x, 0, 2, d.t("pedestal"))
    d.yard(-10, -13, 9, 4)
    return d, (2, 0, 0)


def banka(focus):
    """Banka osady: schody, šesť stĺpov, tympanón s medenou strechou a dva levy; vnútri sieň s prepážkami a trezor za mrežou."""
    d = Stavba(focus, "treasury", -8, -13, 8, 2); M = T + "marble"; W = d.paint2; F = 2
    d.fill(-8, 0, -13, 8, 0, 2, M); d.fill(-7, 0, -12, 7, 0, 1, "coarse_dirt"); d.fill(-8, 1, -13, 8, 1, 2, M); d.fill(-7, 1, -12, 7, 1, -2, T + "paving")
    for x in range(-6, 7): d.put(x, 1, 3, d.st(M, "north")); d.put(x, 0, 3, M); d.put(x, 0, 4, d.st(M, "north"))
    for x in (-8, -7, 7, 8): d.fill(x, 0, 3, x, 0, 4, M); d.put(x, 1, 3, M); d.put(x, 1, 4, M)
    for x in (-7, 7): d.put(x, F, 4, None); d.put(x, F, 3, d.t("lion"))
    d.box(-8, -13, 8, -1, F, 6, W)
    for x in (-8, -5, -2, 2, 5, 8): d.post("pillar", x, F, 6, 2)
    for c in (-5, 5): d.bay(c, F, -1, 3, sill=M)
    for x in (-1, 0, 1): d.gate(x, F, -1, "right" if x == 1 else "left"); d.add("glazing", x, F + 2, -1); d.add("arch", x, F + 3, -1)
    for x in (-7, -3, 3, 7): d.fill(x, F, -1, x, 6, -1, M)
    for x in (-2, 2): d.post("column", x, F, F + 3, -1)
    d.hang("lantern", -3, F + 2, 0); d.hang("lantern", 3, F + 2, 0)
    for f, x in (("west", -8), ("east", 8)):
        for z in (-11, -8, -5): d.tall("window", x, F + 1, z, f)
    for x in (-5, 5): d.tall("window", x, F + 1, -13, "north")
    d.fill(-7, 7, -12, 7, 7, 1, M); d.belt("cornice", 7, -8, -13, 8, 2)
    for x in range(-8, 9): d.add("mosaic", x, 7, 2)
    d.low(8, M); d.put(0, 9, 3, d.t("medallion"))
    # sieň: prepážky cez celú šírku, za nimi úrad a trezor
    for x in range(-7, 8):
        if x in (-6, 6): continue
        d.piece("counter", x, F, -7, "south", kind=0 if x % 3 else 3)
    d.put(0, F, -7, C + "city_treasury[facing=south]"); d.put(4, F, -7, C + "cadastre_book[facing=south]")
    for x in (-3, 0, 3): d.piece("chair", x, F, -8, "south")
    for x in (-6, 6): d.put(x, F, -7, f"{d.wood}_fence_gate[facing=north,in_wall=false,open=false,powered=false]")
    d.fill(-3, F, -10, 3, 6, -10, "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]")
    d.fill(-3, F, -12, -3, 6, -10, W); d.fill(3, F, -12, 3, 6, -10, W); d.fill(-1, F, -10, -1, F + 1, -10, None); d.put(-1, F + 2, -10, M)
    for x in (-2, 0, 1, 2): d.put(x, F, -12, "chest[facing=south,type=single,waterlogged=false]" if x % 2 == 0 else "barrel[facing=up,open=false]")
    d.put(1, F + 1, -12, d.t("medallion")); d.lamp(1, 7, -11, 1)
    d.wardrobe(-7, F, -12, "south"); d.seats(-5, F, -10, ("west", "east"), 3); d.books(6, F, -12, 7, F + 2, -12); d.seats(5, F, -10, ("west", "east"), 3)
    for x in (-7, 7): d.bench(x, F, -4, "east" if x < 0 else "west"); d.bench(x, F, -3, "east" if x < 0 else "west")
    d.rugs(-1, -5, 1, -3, F)
    for x in (-4, 0, 4): d.lamp(x, 7, -4, 1)
    for x in (-5, 5): d.lamp(x, 7, -9, 1); d.lamp(x, 7, 0, 1)
    d.z1 = 4; d.yard(-9, -14, 9, 5)
    return d, (0, F, -1)


def kaviaren(focus):
    """Kaviareň s terasou: dole pult a stoly, hore tri hosťovské izby, v podkroví čitáreň."""
    d = Stavba(focus, "tavern", -8, -11, 8, 0); x0, x1, z0, z1 = -8, 8, -11, 0; FR = 1
    d.fill(x0, -1, z0, x1, -1, z1, d.floor + "_planks"); d.box(x0, z0, x1, z1, 0, 3, d.c("ashlar"), None)
    for a, b in ((-7, -5), (3, 5)):
        for x in range(a, b + 1): d.put(x, 0, z1, d.wood + "_planks"); d.add("glazing", x, 1, z1); d.add("glazing", x, 2, z1); d.add("awning_" + d.cloth, x, 3, z1 + 1)
    d.fill(-3, 0, z1, 1, 3, z1, d.c("ashlar"))
    for x in (-2, -1, 0): d.add("arch", x, 2, z1)
    d.door("south", -1, 0, z1); d.add("glazing", -2, 1, z1); d.add("glazing", 0, 1, z1); d.put(-2, 0, z1, d.wood + "_planks"); d.put(0, 0, z1, d.wood + "_planks")
    d.door_at = -1
    d.put(1, 2, 1, d.t("lantern")); d.put(-3, 2, 1, d.t("lantern")); d.put(7, 2, 1, d.t("lantern"))
    # poschodie presadené nad terasu
    d.beam(x0, z0, x1, FR, 4); d.deck(x0, z0, x1, FR, 4); d.walls(x0, z0, x1, FR, 5, 7, "timber")
    for x in range(x0, x1 + 1, 2): d.soft(x, 3, FR, d.log("z"))
    for x in (-6, -2, 2, 6): d.tall("casement", x, 5, FR); d.hang("flower_box", x, 4, FR + 1)
    for x in (-6, -2, 2, 6): d.tall("casement", x, 5, z0, "north")
    for x in (-6, -2, 6): d.add("casement", x, 1, z0, "north")
    d.sides("casement", 5, (-9, -5, -1)); d.sides("casement", 1, (-9, -6), 1)
    d.beam(x0, z0, x1, FR, 8); d.deck(x0, z0, x1, FR, 8)
    def infill(x, h, z): return d.log() if abs(x) in (3, 6) else d.c("frame_rails") if h in (8 + 3, 8 + 6) else d.c("frame_brace" if x < 0 else "frame_brace_alt") if abs(x) in (4, 5) else d.c("plaster")
    ridge = d.pitched(8, infill, FR)
    for z, f in ((FR, "south"), (z0, "north")):
        for x in (-1, 1): d.tall("casement", x, 9, z, f)
    d.hang("flower_box", -1, 8, FR + 1); d.hang("flower_box", 1, 8, FR + 1)
    d.chimney(-6, -8, 0, ridge + 1)
    # prízemie: pult s výčapom vľavo vzadu, kuchyňa za ním, stoly pri výklade
    for x in range(-7, -1): d.piece("counter", x, 0, -7, "south", kind=(1, 2, 0)[x % 3]) if x != -2 else None
    d.put(-4, 0, -7, C + "tap[facing=south]"); d.B.pop((-2, 0, -7), None)
    d.put(-4, 0, -10, "smoker[facing=south,lit=true]"); d.put(-5, 0, -10, "crafting_table"); d.piece("counter", -3, 0, -10, "south", kind=2); d.piece("counter", -2, 0, -10, "south", kind=3); d.put(-7, 0, -10, "barrel[facing=up,open=false]"); d.put(-7, 1, -10, "barrel[facing=up,open=false]")
    d.books(1, 0, -10, 4, 1, -10); d.piece("wall_shelf", -3, 2, -10, "south", kind=1); d.piece("wall_shelf", -2, 2, -10, "south", kind=0)
    for x, z in ((-6, -3), (-3, -4), (4, -3), (1, -4), (3, -7)): d.seats(x, 0, z, ("west", "east"), 2 if x % 2 else 1)
    for x, z in ((-5, -9), (-4, -5), (2, -5), (4, -9)): d.lamp(x, 4, z)
    d.stairs(7, 0, -2, "north", 5)
    # izby hostí
    P = d.wood + "_planks"
    d.fill(-7, 5, -7, 6, 7, -7, P); d.fill(6, 5, -6, 6, 7, 0, P); d.fill(-3, 5, -6, -3, 7, 0, P); d.fill(2, 5, -6, 2, 7, 0, P)
    for x in (-5, 0, 4): d.inner(x, 5, -7, "north")
    d.beds([(-6, 5, z, "west") for z in (-5, -3, 0)] + [(-1, 5, z, "west") for z in (-5, -3, 0)] + [(4, 5, z, "east") for z in (-4, -1)])
    for x, z in ((-5, -2), (0, -2), (4, -5), (-5, -9), (1, -9)): d.lamp(x, 8, z)
    d.stairs_x(5, 5, -10, "west", 4, 1)
    # podkrovie: čitáreň
    d.books(-4, 9, -10, -4, 10, -8); d.books(4, 9, -3, 4, 10, -1); d.seats(-2, 9, -3, ("west", "east"), 3); d.seats(1, 9, -6, ("west", "east"), 1); d.rugs(-2, -1, 2, 0, 9)
    for z in (-7, -2): d.fill(-3, 12, z, 3, 12, z, d.log("x")); d.lamp(0, 12, z)
    # terasa: stoly pod vlajočkami
    for x in (-8, 8): d.fill(x, 0, 6, x, 3, 6, d.fence()); d.put(x, 4, 6, "lantern[hanging=false,waterlogged=false]")
    for x in range(-7, 8): d.put(x, 3, 6, d.t("garland"))
    for x, z in ((-6, 3), (3, 3), (6, 4), (-4, 5)): d.seats(x, 0, z, ("west", "east"), 1 if x > 0 else 2)
    for x in (-8, -3, 1, 8): d.put(x, 0, 2 if abs(x) == 8 else 6, d.t("pedestal"))
    d.yard(-9, -12, 9, 7)
    return d, (-1, 0, 0)


def kupele(focus):
    """Kúpele: bazén pod medenou kupolou, prezliekareň, odpočiváreň a dva bazény pred priečelím; pec v recepcii ich vyhrieva."""
    d = Stavba(focus, "baths", -10, -17, 10, 0); M = T + "marble"; W = d.paint2; P = T + "paving"
    d.box(-10, -17, 10, 0, -1, 3, W); d.floors(-9, -16, 9, -1, -1, P)
    for x in (-10, -6, -2, 2, 6, 10): d.post("column", x, 0, 3, 0)
    for c in (-8, -4, 4, 8): d.bay(c, 0, 0, 3, sill=M)
    d.bay(0, 0, 0, 3); d.gate(0, 0, 0)
    for z in (-14, -10, -6, -3): d.tall("window", -10, 1, z, "west"); d.tall("window", 10, 1, z, "east")
    for x in (-8, -3, 3, 8): d.tall("window", x, 1, -17, "north")
    d.belt("mosaic", 4, -10, -17, 10, 0); d.floors(-9, -16, 9, -1, 4, P); d.terrace(5, -10, 10, -17, 0)
    # druhý stupeň s kupolou nad bazénom
    a, b, z0, z1 = -5, 5, -14, -4
    d.fill(a + 1, 4, z0 + 1, b - 1, 4, z1 - 1, None); d.box(a, z0, b, z1, 4, 7, W); d.belt("cornice", 8, a, z0, b, z1)
    for k in (-3, 0, 3):
        for f, x, z in (("south", k, z1), ("north", k, z0), ("west", a, -9 + k), ("east", b, -9 + k)): d.tall("window", x, 5, z, f)
    d.dome(0, -9, 5.6, 5, 9)
    # bazén: hladina v úrovni podlahy, svetlá na dne, uprostred socha a štyri levie hlavy
    d.fill(-4, -1, -13, 4, -1, -5, "prismarine_bricks")
    d.fill(-3, -2, -12, 3, -2, -6, "prismarine_bricks"); d.fill(-3, -1, -12, 3, -1, -6, "water[level=0]")
    for x in (-4, 4): d.flag(x, 7, -10, "east" if x < 0 else "west", "teal"); d.flag(x, 7, -8, "east" if x < 0 else "west", "teal")
    for x in (-2, 2): d.flag(x, 7, -13, "south", "teal"); d.flag(x, 7, -5, "north", "teal")
    for x in (-2, 2):
        for z in (-11, -7): d.put(x, -2, z, "sea_lantern")
    d.fill(0, -1, -9, 0, 0, -9, M); d.put(0, 1, -9, d.t("statue"))
    for f, (dx, dz) in D.items(): d.put(dx, 0, -9 + dz, d.t("spout", f))
    for x in (a, b):
        for z in (z0, -9, z1): d.post("pillar", x, 0, 3, z)
    for x in (-2, 2): d.post("pillar", x, 0, 3, z1); d.post("pillar", x, 0, 3, z0)
    for x in (-4, 4):
        for z in (-13, -5): d.put(x, 0, z, d.t("pedestal"))
    for x in (-4, 4): d.bench(x, 0, -11, "east" if x < 0 else "west"); d.bench(x, 0, -7, "east" if x < 0 else "west")
    # recepcia s pecou, vľavo prezliekareň, vpravo odpočiváreň
    for x in (-6, 6): d.fill(x, 0, -16, x, 3, -4, W)
    d.inner(-6, 0, -5, "west"); d.inner(6, 0, -5, "east"); d.inner(-6, 0, -14, "west"); d.inner(6, 0, -14, "east")
    d.put(4, 0, -2, T + "bath_stove[facing=south]"); d.piece("counter", 3, 0, -2, "south", kind=0); d.piece("counter", 5, 0, -2, "south", kind=2)
    d.bench(-9, 0, -2, "east"); d.bench(9, 0, -2, "west"); d.seats(-4, 0, -2, ("west", "east"), 1)
    for z in (-16, -12, -8): d.wardrobe(-9, 0, z, "east" if z != -16 else "south")
    for z in (-10, -6): d.bench(-7, 0, z - 1, "west")
    for z in (-15, -11, -7): d.bench(9, 0, z, "west")
    d.seats(8, 0, -9, ("north", "south"), 1); d.seats(8, 0, -13, ("north", "south"), 2)
    d.bench(-2, 0, -16, "south"); d.bench(2, 0, -16, "south")
    for x, z in ((-8, -14), (-8, -8), (8, -14), (8, -8), (-4, -1), (4, -1), (0, -2), (-8, -3), (8, -3), (0, -15), (-4, -15), (4, -15)): d.lamp(x, 4, z)
    for x, f in ((a, "east"), (b, "west")):
        for z in (-12, -6): d.hang("lantern", x + (1 if x < 0 else -1), 5, z, f)
    # bazény pred priečelím
    for s in (-1, 1):
        for x in range(3, 10):
            for z in (1, 2): d.put(s * x, -1, z, "water[level=0]" if x not in (3, 9) else P)
        for x in (3, 9): d.put(s * x, 0, 1, d.t("pedestal"))
        d.put(s * 6, 1, 1, d.t("spout"))
    d.put(-2, 2, 1, d.t("lantern")); d.put(2, 2, 1, d.t("lantern"))
    d.yard(-11, -18, 11, 4)
    return d, (0, 0, 0)


def arena(focus):
    """Aréna: dve arkádové podlažia, stupňovité hľadisko, piesok uprostred, pod hľadiskom chodba so zázemím bojovníkov."""
    d = Stavba(focus, "arena", -13, -26, 13, 0); M = T + "marble"; P = T + "paving"; CZ = -13
    def n(x, z):
        """Vzdialenosť od stredu v osemuholníku: rovnaké číslo = rovnaký rad."""
        x, z = abs(x), abs(z - CZ); return max(x, z, -(-(x + z) * 13 // 20))
    cells = {(x, z): n(x, z) for x in range(-13, 14) for z in range(-26, 1) if n(x, z) <= 13}
    side = lambda x, z: ("south" if z > CZ else "north") if abs(z - CZ) >= abs(x) else ("east" if x > 0 else "west")
    edge = {c for c, k in cells.items() if any((c[0] + a, c[1] + b) not in cells for a in (-1, 0, 1) for b in (-1, 0, 1))}
    for (x, z), k in cells.items():
        f = side(x, z)
        d.put(x, -1, z, "sand" if k <= 6 else P)
        if (x, z) in edge:
            d.fill(x, 0, z, x, 9, z, M); d.add("mosaic", x, 4, z, f); d.add("cornice", x, 9, z, f)
        elif k == 7: d.put(x, 0, z, M); d.put(x, 1, z, M); d.put(x, 2, z, d.t("balustrade", OPP[f]))
        elif 8 <= k <= 11: d.put(x, k - 7, z, d.st(M, f)); d.put(x, k - 8, z, M)
        elif k >= 12: d.put(x, 5, z, P); d.put(x, 4, z, M)
    # arkády na rovných stranách: dole otvorené vstupy do chodby zasklené, hore vyhliadka zo zábradlím
    for f in D:
        ax = f in ("south", "north"); at = {"south": 0, "north": -26, "west": -13, "east": 13}[f]; mid = 0 if ax else CZ
        for k in (-6, -2, 2, 6):
            for y0 in (0, 5):
                for j in range(4): d.add("column", *((mid + k, y0 + j, at) if ax else (at, y0 + j, mid + k)), f)
        for k in (-4, 0, 4):
            if not (f == "south" and k == 0): d.bay(mid + k, 0, at, 3, f=f, sill=M)
            d.bay(mid + k, 5, at, 3, True, f)
            for e in (-1, 0, 1): d.put(*((mid + k + e, 5, at) if ax else (at, 5, mid + k + e)), M); d.put(*((mid + k + e, 6, at) if ax else (at, 6, mid + k + e)), d.t("balustrade", f))
        dx, dz = D[f]
        for i, k in enumerate((-6, -2, 2, 6)):
            x, z = (mid + k, at) if ax else (at, mid + k)
            d.flag(x + dx, 10, z + dz, f, ("red", "teal", "gold", "red")[i])
            d.flag(x - dx, 9, z - dz, OPP[f], ("gold", "red", "teal", "gold")[i])
    for c in [c for c in d.B if (c[0], c[2]) in edge and c[1] == 9]: d.put(c[0], 10, c[2], M + "_slab[type=bottom]")
    # šikmé strany: okná v oboch podlažiach
    for (x, z) in edge:
        u, v = abs(x), abs(z - CZ)
        if 8 <= u <= 12 and 8 <= v <= 12 and (u + v) == 20 and u in (9, 11):
            f = "south" if z > CZ else "north"
            if (x, z + D[f][1]) not in cells: d.tall("window", x, 1, z, f); d.tall("window", x, 6, z, f)
    # vstup: brána so zdvihnutou mrežou a tunel k piesku
    for x in (-1, 0, 1):
        d.fill(x, 0, 0, x, 2, 0, None); d.put(x, 2, 0, "iron_bars[east=true,north=false,south=false,waterlogged=false,west=true]"); d.add("arcade", x, 3, 0)
        for z in range(-6, 0): d.fill(x, 0, z, x, 2, z, None); d.B[x, 3, z] = M if (x, 3, z) not in d.B else d.B[x, 3, z]
        for z in (-6, -5, -4): d.put(x, 3, z, M)
        d.put(x, 4, -6, d.t("balustrade", "north"))
    for s in (-2, 2): d.fill(s, 0, -6, s, 2, -1, M)
    # chodba pod hľadiskom (rady 10 až 12), svetlá po stenách
    for (x, z), k in cells.items():
        if (x, z) in edge or not 10 <= k <= 12 or abs(x) <= 2 and z > CZ: continue
        for y in range(0, {10: 2, 11: 3, 12: 4}[k]): d.put(x, y, z, None)
        for y in range({10: 2, 11: 3, 12: 4}[k], k - 7): d.put(x, y, z, M)
    for s in (-2, 2): d.inner(s, 0, -2, "east" if s > 0 else "west")
    # nástupy do hľadiska z okraja piesku
    for s, f in ((-1, "west"), (1, "east")):
        for z in (CZ - 1, CZ, CZ + 1): d.put(s * 7, 0, z, d.st(M, f)); d.put(s * 7, 1, z, None); d.put(s * 7, 2, z, None); d.put(s * 8, 0, z, M)
    for f in D:
        for k in (-5, 5):
            x, z = (k, CZ + D[f][1] * 12) if f in ("south", "north") else (D[f][0] * 12, CZ + k)
            d.soft(x, 3, z, "lantern[hanging=true,waterlogged=false]"); d.soft(x, 6, z, "lantern[hanging=false,waterlogged=false]")
    d.put(0, 0, CZ - 6, T + "gong[facing=south]")
    d.put(1, 0, -2, None); d.lamp(0, 3, -3)
    for x in (-3, 3): d.put(x, 0, 2, d.t("statue"))
    d.hang("lantern", -2, 2, 1); d.hang("lantern", 2, 2, 1); d.put(0, 5, 1, d.t("medallion"))
    # zázemie bojovníkov po stranách vstupu
    for s, f in ((-1, "north"), (1, "north")):
        d.wardrobe(s * 5, 0, -1, "north"); d.bench(s * 7, 0, -1, "north"); d.bench(s * 4, 0, -1, "north")
    d.yard(-14, -27, 14, 4)
    return d, (0, 0, 0)


KINDS = {"town_hall": radnica, "treasury": banka, "tavern": kaviaren, "baths": kupele, "arena": arena}


def write(rows):
    """Nový plán zaberie v zozname miesto starého, poradie ostatných sa nemení; starý ostane pre staré svety."""
    lst, stare = RES / "stavby.txt", RES / "stare.txt"
    out, gone = [], []
    for l in lst.read_text().splitlines():
        pid = l.split(" ")[0]
        if f"{pid}_m" in rows: gone.append(l); out.append(rows.pop(f"{pid}_m"))
        elif l.strip(): out.append(rows.pop(pid, l))
    if gone: stare.write_text(stare.read_text().rstrip("\n") + "\n" + "\n".join(gone) + "\n")
    lst.write_text("\n".join(out + list(rows.values())) + "\n")


if __name__ == "__main__":
    rows = {}
    for kind in sys.argv[1:] or KINDS:
        for focus in list(LOOK) + (["capital"] if kind in SHARED else []):
            d, door = KINDS[kind](focus); pid, row = d.save(door); rows[pid] = row
    write(rows)
