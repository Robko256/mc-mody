#!/usr/bin/env python3
"""Mestské domy osady v štýle moderný stredovek a antika (docs/civilization/34): štyri podoby malého a štyri rodinného domu
pre šesť zameraní. Predok je na juhu (+z), bod (0, 0, 0) je prvý blok nad zemou.

Použitie: python3 tools/art/civ/mesto.py [zameranie …], potom `zariadenie.py` na tie isté plány.
Každá podoba jedného druhu má rovnaký pozemok, preto ich osada na ulici strieda.
"""
import sys, zlib
import kontrola
from domy import Dom, RES, D, OPP, POTS

T = "realms_civilization:town_"
# omietka paláca, omietka vily a domčeka, tehla, látka, mozaikové steny vily
LOOK = {"craft": ("ochre", "cream", "amber", "red"), "trade": ("sky", "cream", "red", "red"), "finance": ("cream", "sky", "red", "teal"),
        "university": ("rose", "cream", "red", "gold"), "harbor": ("sky", "rose", "amber", "teal"), "industry": ("sage", "ochre", "red", "gold")}
UPRIGHT, WIDE = ("column", "window", "casement", "banner_red", "banner_teal", "banner_gold"), ("arch", "awning_red", "awning_teal", "awning_gold")


class Mesto(Dom):
    def __init__(self, key, big, letter):
        super().__init__(key, big)
        self.letter = letter
        a, b, brick, cloth = LOOK[key]
        self.paint, self.paint2, self.brick, self.cloth = f"{T}plaster_{a}", f"{T}plaster_{b}", f"{T}brick_{brick}", cloth
        self.x1, self.z0, self.z1 = (6, -9, 0) if big else (4, -8, 0)
        self.x0 = -self.x1
        self.bays = (-4, 0, 4) if big else (-2, 2)                        # stredy polí medzi stĺpmi
        self.posts = (-6, -2, 2, 6) if big else (-4, 0, 4)

    # ---- kusy fasády
    def t(self, n, f="south"): return f"{T}{n}[facing={f}]"
    def add(self, n, x, y, z, f="south"): self.put(x, y, z, self.t(n, f))
    def hang(self, n, x, y, z, f="south"): self.soft(x, y, z, self.t(n, f))

    def shell(self, y0, y1, wall, x0=None, x1=None, z1=None):
        x0, x1, z1 = self.x0 if x0 is None else x0, self.x1 if x1 is None else x1, self.z1 if z1 is None else z1
        for z in (self.z0, z1): self.fill(x0, y0, z, x1, y1, z, wall)
        for x in (x0, x1): self.fill(x, y0, self.z0, x, y1, z1, wall)

    def ring(self, y, s, x0=None, x1=None, z0=None, z1=None):
        """Rímsa alebo vlys okolo domu; rohy patria predku a zadku."""
        x0, x1, z0, z1 = [a if a is not None else b for a, b in zip((x0, x1, z0, z1), (self.x0, self.x1, self.z0, self.z1))]
        for z in range(z0, z1 + 1): self.add(s, x0, y, z, "west"); self.add(s, x1, y, z, "east")
        for x in range(x0, x1 + 1): self.add(s, x, y, z0, "north"); self.add(s, x, y, z1)

    def plank(self, y, z1=None, x0=None, x1=None):
        self.fill((self.x0 if x0 is None else x0) + 1, y, self.z0 + 1, (self.x1 if x1 is None else x1) - 1, y, (self.z1 if z1 is None else z1) - 1, self.floor + "_planks")

    def arcade(self, door, wall, sill=None, goods=True):
        """Prízemie: polstĺpy, zasklené oblúky, výklady a vchod. door = poradie poľa s dverami."""
        z = self.z1
        for x in self.posts:
            for y in range(4): self.add("column", x, y, z)
        for i, c in enumerate(self.bays):
            for x in (c - 1, c, c + 1):
                self.add("arch", x, 3, z)
                if i == door:
                    if x == c: self.add("glazing", x, 2, z)
                    else: self.fill(x, 0, z, x, 2, z, wall)
                else:
                    self.put(x, 0, z, sill or T + "marble"); self.add("glazing", x, 1, z); self.add("glazing", x, 2, z)
            if i == door: self.door("south", c, 0, z)
            elif goods: self.crates(c + (1 if i % 2 else -1), z + 1, i)
        self.door_at = self.bays[door]
        self.hang("lantern", self.door_at + 2, 2, z + 1); self.hang("lantern", self.door_at - 2, 2, z + 1)

    def crates(self, x, z, i): self.soft(x, 0, z, f"{T}goods[facing=south,part={zlib.crc32(f'{self.key}{self.letter}{i}'.encode()) % 4}]")

    def tall(self, kind, x, y, z, f="south", h=2):
        for j in range(h): self.add(kind, x, y + j, z, f)

    def sides(self, kind, y, zs, h=2):
        for z in zs: self.tall(kind, self.x0, y, z, "west", h); self.tall(kind, self.x1, y, z, "east", h)

    # ---- strechy
    def pitched(self, y, wall, z1, over=1, tile=None):
        """Sedlová strecha so štítom do ulice; štíty vyplní `wall`."""
        keep, w = self.c, self.wood
        if tile: self.c = lambda part: {"tile": tile[0], "tile_stairs": tile[1] + "_stairs", "tile_slab": tile[1] + "_slab"}.get(part) or keep(part)
        top = self.gable(self.x0, self.z0, self.x1, z1, y, "z", "plaster", over)
        self.c = keep
        for z in (self.z0, z1):
            for x in range(self.x0, self.x1 + 1):
                for h in range(y + 1, y + 1 + min(x - self.x0, self.x1 - x)): self.put(x, h, z, wall(x, h, z) if callable(wall) else wall)
        return top

    def stepped(self, y, wall):
        """Stupňovitý tehlový štít s mramorovými krytkami; strecha za ním."""
        self.pitched(y, wall, self.z1, 0)
        for x in range(self.x0 - 1, self.x1 + 2):
            for h in range(y, y + self.x1 + 4): self.B.pop((x, h, self.z1), None) if h > y or abs(x) > self.x1 else None
        for x in range(self.x0, self.x1 + 1):
            k = self.x1 - abs(x)
            self.fill(x, y + 1, self.z1, x, y + 1 + k, self.z1, wall); self.put(x, y + 2 + k, self.z1, T + "marble_slab[type=bottom]")
        return y + 2 + self.x1

    def low(self, y, wall):
        """Nízky trojuholníkový štít (tympanón) a strecha s polovičným sklonom."""
        slab, r = self.c("tile_slab"), self.x1 + 1
        for x in range(-r, r + 1):
            d = r - abs(x); h, half = y + d // 2, "top" if d % 2 else "bottom"
            for z in range(self.z0 - 1, self.z1 + 2):
                self.put(x, h, z, f"{T}marble_slab[type={half}]" if z in (self.z0 - 1, self.z1 + 1) else f"{slab}[type={half}]")
                if z in (self.z0, self.z1) and abs(x) < r:
                    self.fill(x, y, z, x, h - 1, z, wall) if h > y else None
                    if half == "top": self.put(x, h, z, wall)
        for z in range(self.z0 - 1, self.z1 + 2): self.put(0, y + r // 2 + (1 if r % 2 else 0), z, (T + "marble_slab" if z in (self.z0 - 1, self.z1 + 1) else slab) + "[type=bottom]")
        return y + r // 2 + 1

    def terrace(self, y, x0, x1, z0, z1, every=4):
        """Zábradlie okolo strechy, v rohoch a po štyroch blokoch podstavce s kvetmi."""
        for x in range(x0, x1 + 1):
            for z, f in ((z1, "south"), (z0, "north")): self.soft(x, y, z, self.t("pedestal" if x in (x0, x1) else "balustrade", f))
        for z in range(z0 + 1, z1):
            for x, f in ((x0, "west"), (x1, "east")): self.soft(x, y, z, self.t("balustrade", f))

    # ---- vnútro
    def stairs(self, x, y, z, f, n):
        """Schodisko z prvého voľného bloku y o n vyššie; strop nad ním vyreže a dieru ohradí."""
        dx, dz = D[f]
        for i in range(n):
            a, b = x + dx * i, z + dz * i
            if n - 4 <= i < n - 1: self.put(a, y + n - 1, b, None)
            if i > 1: self.put(a, y + i - 1, b, self.st(self.floor, OPP[f], True))
            self.put(a, y + i, b, self.st(self.floor, f))
        side = -1 if x > 0 else 1
        for i in range(0, n - 1): self.soft(x + side, y + n, z + dz * i, self.fence())
        self.soft(x, y + n, z, self.fence())

    def living(self, stair=True):
        x0, x1, z0, z1 = self.x0, self.x1, self.z0, self.z1
        self.kitchen(x0 + 1, 0, z0 + 1, "south", 4 if self.big else 3); self.table(x0 + 2, 0, z0 + 4, ("west", "east", "south") if self.big else ("east", "south"))
        self.book(x0 + 1, 0, z1 - 1, "east"); self.rugs(self.door_at - 1, z1 - 3, self.door_at + 1, z1 - 2, 0)

    def sleep(self, y, n):
        """Spálňa s n posteľami pri západnej stene."""
        zs = [self.z0 + 1, self.z0 + 3, self.z0 + 5, self.z0 + 7][:min(n, 4 if self.big else 3)]
        self.beds([(self.x0 + 2, y, z, "west") for z in zs])
        if n > len(zs): self.beds([(0, y, self.z0 + 2, "north")])
        self.soft(self.x0 + 1, y, self.z0 + 2, "chest[facing=east,type=single]"); self.rugs(self.x0 + 4, self.z0 + 3, self.x0 + 5, self.z0 + 5, y)

    def up(self, U2=False):
        """Schody pri východnej stene, v rodinnom dome aj druhé poschodie."""
        self.stairs(self.x1 - 1, 0, self.z1 - 2, "north", 5)
        if U2: self.stairs(self.x1 - 2, 5, self.z0 + 3, "south", 4)

    # ---- pozemok
    def lot(self, plants=True):
        a, b = self.x0 - 1, self.x1 + 1; z0, z1 = self.z0 - 1, self.z1 + 3
        solid = {(x, z) for x, y, z in self.B if y == 0}
        for x in range(a, b + 1):
            for z in range(z0, z1 + 1):
                if (x, -1, z) in self.B: continue
                if z > -1 and abs(x - self.door_at) <= 1: self.put(x, -1, z, T + "paving"); continue
                if z > self.z1 or (x, z) in solid: self.put(x, -1, z, T + "paving" if z > self.z1 else "grass_block"); continue
                self.put(x, -1, z, "grass_block"); h = zlib.crc32(f"{self.key}{self.letter}:{x}:{z}".encode()) % 100
                if (x, 0, z) not in self.B and h < 60: self.put(x, 0, z, self.flowers[h % 3] if h < 30 else "short_grass" if h < 45 else self.hedge + "[persistent=true]")
        if plants:
            for x in (a, b): self.soft(x, 0, self.z1 + 1, self.t("pedestal"))

    def fit(self):
        """Dopočíta `part` spojených kusov."""
        name = lambda c: self.B.get(c, "").split("[")[0]
        for c, s in list(self.B.items()):
            n = s.split("[")[0]
            if not n.startswith(T) or n[len(T):] not in UPRIGHT + WIDE: continue
            f = s.split("facing=")[1].split(",")[0].rstrip("]")
            same = lambda q: name(q) == n and f"facing={f}" in self.B[q]
            x, y, z = c
            if n[len(T):] in UPRIGHT: a, b = same((x, y - 1, z)), same((x, y + 1, z))
            else:
                dx, dz = {"south": (-1, 0), "north": (1, 0), "east": (0, 1), "west": (0, -1)}[f]
                a, b = same((x + dx, y, z + dz)), same((x - dx, y, z - dz))
            self.B[c] = f"{n}[facing={f},part={2 if a and b else 3 if a else 1 if b else 0}]"

    def save(self, door):
        self.fit()
        kind = "large_house" if self.big else "house"; pid = f"{self.key}_{kind}_{self.letter}"
        R = kontrola.audit(self.B, True)
        for c, s in list(self.B.items()):
            if s == "realms_economy:lift": self.B[c] = self.floor + "_planks"
        B = {c: s if ":" in s.split("[")[0] else "minecraft:" + s for c, s in self.B.items()}
        from detaily import save
        save(pid, B)
        X, Y, Z = zip(*B)
        print(pid, f"{max(X) - min(X) + 1}x{max(Z) - min(Z) + 1}x{max(Y) + 1}", "dostupné", R["dostupne"], "% postele", f"{R['postele_ok']}/{R['postele']}", "tma", R["tma"], "svetlá +", R["svetla"])
        return pid, f"{pid} {self.key} {kind} {min(X)} {min(Z)} {max(X)} {max(Z)} {min(Y)} {max(Y)} south " + " ".join(map(str, door))


# ---------------------------------------------------------------- podoby
def hrazdeny(d):
    """a – hrazdený dom s obchodom: kamenné prízemie, markíza a poschodia presadené do ulice."""
    x0, x1, z0, z1 = d.x0, d.x1, d.z0, d.z1
    d.plank(-1); d.shell(-1, 3, d.c("ashlar")); d.plank(-1)
    dx, shops = (0, ((-5, -3), (3, 5))) if d.big else (-2, ((0, 3),))
    d.door_at = dx
    d.door("south", dx, 0, z1); d.add("arch", dx, 2, z1)
    for a, b in shops:
        for x in range(a, b + 1): d.add("glazing", x, 1, z1); d.add("glazing", x, 2, z1); d.add("awning_" + d.cloth, x, 3, z1 + 1); d.put(x, 0, z1, d.floor + "_planks")
        d.crates(a, z1 + 1, a); d.crates(b, z1 + 1, b)
    d.put(dx - 1, 2, z1 + 1, d.t("lantern"))
    if d.big: d.put(dx + 1, 2, z1 + 1, d.t("lantern"))
    F, levels = z1 + 1, (5, 9) if d.big else (5,)
    for y in levels:
        d.beam(x0, z0, x1, F, y - 1); d.deck(x0, z0, x1, F, y - 1); d.walls(x0, z0, x1, F, y, y + 2, "timber")
        for x in ((-4, 0, 4) if d.big else (-2, 2)): d.tall("casement", x, y, F); d.hang("flower_box", x, y - 1, F + 1)
        for x in ((-4, 4) if d.big else (-2, 2)): d.tall("casement", x, y, z0, "north")
        d.sides("casement", y, (z0 + 2, z0 + 6))
    for x in range(x0, x1 + 1, 2): d.soft(x, 3, F, d.log("z"))
    top = levels[-1] + 3
    d.beam(x0, z0, x1, F, top); d.deck(x0, z0, x1, F, top)
    def infill(x, h, z):
        mid = abs(x) == (2 if d.big else 1)
        return d.log() if mid else d.c("frame_rails") if h == top + 3 else d.c("frame_brace" if x < 0 else "frame_brace_alt") if x and not mid else d.c("plaster")
    ridge = d.pitched(top, infill, F)
    d.tall("casement", 0, top + 1, F); d.hang("flower_box", 0, top, F + 1)
    d.chimney(x1 - 2, z0 + 3, top + 1, ridge + 1)
    d.sides("casement", 1, (z0 + 3,), 1); d.add("casement", 0, 1, z0, "north")
    d.up(d.big); d.living(); d.sleep(5, 3)
    if d.big: d.sleep(9, 2)
    d.lot(False)
    return dx, 0, z1


def tehlovy(d):
    """b – tehlový dom s ateliérmi: arkády, okná cez dve poschodia, stupňovitý štít a hodiny."""
    x0, x1, z0, z1 = d.x0, d.x1, d.z0, d.z1
    d.shell(-1, 3, d.brick); d.plank(-1)
    d.arcade(1 if d.big else 0, d.brick, d.floor + "_planks")
    d.ring(4, "cornice"); d.plank(4)
    top = 12 if d.big else 8
    d.shell(5, top - 1, d.brick)
    for c in d.bays:
        for x in (c - 1, c, c + 1):
            for y in range(5, top - 1): d.add("glazing", x, y, z1)
            d.add("arch", x, top - 1, z1)
    if d.big: d.plank(8)
    d.shell(top, top, d.brick); d.plank(top)
    for x in range(x0, x1 + 1): d.add("cornice", x, top, z1); d.add("cornice", x, top, z0, "north")
    for x in d.posts[1:-1] if d.big else (0,): d.tall("banner_" + d.cloth, x, 5, z1 + 1, h=2)
    for y in (5, 9) if d.big else (5,):
        d.sides("window", y, (z0 + 2, z0 + 6))
        for x in ((-4, 4) if d.big else (-2, 2)): d.tall("window", x, y, z0, "north")
    d.add("window", 0, 1, z0, "north"); d.sides("window", 1, (z0 + 3,), 1)
    ridge = d.stepped(top, d.brick)
    d.hang("clock", 0, top + 3, z1 + 1)
    d.chimney(x1 - 2, z0 + 3, top + 1, ridge)
    d.up(d.big); d.living(); d.sleep(5, 3)
    if d.big: d.sleep(9, 2)
    d.lot()
    return d.door_at, 0, z1


def palac(d):
    """c – mestský palác: arkády, mozaiková rímsa a farebné poschodia; malý má terasu, rodinný tympanón."""
    x0, x1, z0, z1 = d.x0, d.x1, d.z0, d.z1
    d.shell(-1, 3, d.paint); d.plank(-1)
    d.arcade(1 if d.big else 1, d.paint)
    d.ring(4, "mosaic"); d.plank(4)
    levels = (5, 9) if d.big else (5,)
    for y in levels:
        d.shell(y, y + 2, d.paint); d.fill(x0, y + 3, z1, x1, y + 3, z1, T + "marble"); d.shell(y + 3, y + 3, T + "marble"); d.plank(y + 3)
        for x in (x0, x1):
            for z in (z0, z1): d.fill(x, y, z, x, y + 2, z, T + "marble")
        for x in d.posts[1:-1]: d.fill(x, y, z1, x, y + 2, z1, T + "marble")
        for c in d.bays: d.tall("window", c, y, z1); d.tall("window", c, y, z0, "north")
        d.sides("window", y, (z0 + 2, z0 + 6))
    top = levels[-1] + 3
    d.ring(top, "cornice")
    d.add("window", 0, 1, z0, "north"); d.sides("window", 1, (z0 + 3,), 1)
    if d.big:
        d.low(top + 1, T + "marble"); d.hang("medallion", 0, top + 2, z1 + 1); d.put(0, top + 2, z1 + 1, d.t("medallion"))
    else:
        d.terrace(top + 1, x0, x1, z0, z1); d.fill(x0, top, z0 + 1, x1, top, z1 - 1, None); d.ring(top, "cornice"); d.fill(x0 + 1, top, z0 + 1, x1 - 1, top, z1 - 1, d.floor + "_planks")
        d.hip(x0 + 2, z0 + 2, x1 - 2, z1 - 2, top + 1)
    d.up(d.big); d.living()
    if not d.big: d.B.pop((d.x1 - 1, 0, z1 - 1), None)
    d.sleep(5, 3)
    if d.big: d.sleep(9, 2)
    d.lot()
    return d.door_at, 0, z1


def vila(d):
    """d (rodinný) – vila bohatých: mramor, stĺporadie, terasy so zábradlím a jazierko pred vchodom."""
    x0, x1, z0, z1 = d.x0, d.x1, d.z0, d.z1
    d.shell(-1, 3, T + "marble"); d.plank(-1)
    d.arcade(1, d.paint2, goods=False)
    d.ring(4, "mosaic"); d.plank(4); d.fill(x0 + 1, 4, z0 + 1, x0 + 2, 4, z1 - 1, T + "paving"); d.fill(x1 - 2, 4, z0 + 1, x1 - 1, 4, z1 - 1, T + "paving")
    a, b = -5, 5
    d.shell(5, 7, d.paint2, a, b, z1 - 1); d.plank(4, z1 - 1, a, b)
    for x in (a, b):
        for z in (z0, z1 - 1): d.fill(x, 5, z, x, 7, z, T + "marble")
    for c in (-3, 0, 3): d.tall("window", c, 5, z1 - 1); d.tall("window", c, 5, z0, "north")
    for z in (z0 + 2, z0 + 6): d.tall("window", a, 5, z, "west"); d.tall("window", b, 5, z, "east")
    d.fill(a + 1, 8, z0 + 1, b - 1, 8, z1 - 2, d.floor + "_planks"); d.ring(8, "cornice", a, b, None, z1 - 1)
    for x in range(x0, x1 + 1): d.soft(x, 5, z1, d.t("pedestal" if x in d.posts else "balustrade"))
    for z in range(z0, z1): d.soft(x0, 5, z, d.t("balustrade", "west")); d.soft(x1, 5, z, d.t("balustrade", "east"))
    d.terrace(9, a, b, z0, z1 - 1)
    d.hip(a + 2, z0 + 2, b - 2, z1 - 3, 9)
    d.add("window", 0, 1, z0, "north"); d.sides("window", 1, (z0 + 2, z0 + 5), 2)
    d.stairs(4, 0, z1 - 2, "north", 5); d.living(); d.x0, d.x1 = a, b; d.sleep(5, 5); d.x0, d.x1 = x0, x1
    d.lot(False)
    for x in list(range(-6, -2)) + list(range(3, 7)): d.put(x, -1, z1 + 2, "water[level=0]"); 
    for x in (-7, -2, 2, 7): d.put(x, 0, z1 + 2, d.t("pedestal"))
    return 0, 0, z1


def domcek(d):
    """d (malý) – domček chudobných: hrubá omietka, slamená strecha, bielizeň na šnúre a kopa dreva."""
    x0, x1, z0, z1 = d.x0, d.x1, d.z0, d.z1
    d.z1 = z1 = -1
    d.shell(-1, 0, d.c("ashlar")); d.plank(-1); d.shell(1, 2, d.paint2)
    for x in (x0, x1):
        for z in (z0, z1): d.fill(x, 0, z, x, 2, z, d.log())
    d.beam(x0, z0, x1, z1, 3); d.deck(x0, z0, x1, z1, 3)
    d.door_at = -1
    d.door("south", -1, 0, z1); d.add("casement", 2, 1, z1); d.hang("flower_box", 2, 0, z1 + 1); d.add("casement", -3, 1, z1)
    d.add("casement", -2, 1, z0, "north"); d.add("casement", 2, 1, z0, "north"); d.sides("casement", 1, (z0 + 3,), 1)
    d.put(0, 2, z1 + 1, d.t("lantern"))
    ridge = d.pitched(3, d.paint2, z1, tile=("bamboo_mosaic", "bamboo_mosaic"))
    d.add("casement", 0, 5, z1)
    d.chimney(x1 - 1, z0 + 2, 4, ridge + 1)
    d.kitchen(x0 + 1, 0, z0 + 1, "south", 2); d.table(x0 + 2, 0, z0 + 4, ("east",)); d.book(x0 + 1, 0, z1 - 1, "east")
    d.beds([(x1 - 2, 0, z0 + 1, "east"), (x1 - 2, 0, z0 + 3, "east"), (x1 - 2, 0, z0 + 5, "east")])
    d.rugs(-1, z0 + 2, 0, z0 + 4, 0)
    d.pile(x0, z1 + 1, 2, "x"); d.put(x1, 0, z1 + 1, "barrel[facing=up,open=false]")
    d.z1 = 0
    d.lot(False)
    for x in (1, 5): d.fill(x, 0, 2, x, 1, 2, d.fence())
    for x in (2, 3, 4): d.put(x, 1, 2, d.t("garland"))
    for x in range(-5, 6):
        for z in (0, 1, 2, 3):
            if abs(x + 1) > 1 and d.B.get((x, -1, z), "").endswith("paving"): d.put(x, -1, z, "grass_block"); d.soft(x, 0, z, (d.flowers[x % 3], "short_grass", "fern")[(x + z) % 3]) if (x * 3 + z) % 4 == 0 else None
    return -1, 0, z1


MALE, RODINNE = (("a", hrazdeny), ("c", palac), ("b", tehlovy), ("d", domcek)), (("a", hrazdeny), ("c", palac), ("b", tehlovy), ("d", vila))

if __name__ == "__main__":
    rows = {}
    for key in sys.argv[1:] or LOOK:
        for big, kinds in ((False, MALE), (True, RODINNE)):
            for letter, fn in kinds:
                d = Mesto(key, big, letter)
                pid, row = d.save(fn(d)); rows[pid] = row
    lst, stare = RES / "stavby.txt", RES / "stare.txt"
    old = [l for l in lst.read_text().splitlines() if l.strip() and l.split(" ")[0] not in rows]
    gone = [l for l in old if any(l.split(" ")[0] == f"{k}_{h}2" for k in LOOK for h in ("house", "large_house"))]
    if gone: stare.write_text(stare.read_text().rstrip("\n") + "\n" + "\n".join(gone) + "\n")
    lst.write_text("\n".join([l for l in old if l not in gone] + list(rows.values())) + "\n")
