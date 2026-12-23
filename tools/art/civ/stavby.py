"""Civilization C2 – návrhy stavieb osady v troch štýloch (zrubový, hrazdený, kamenný) nad stavebnicou tools/art/cb a podniky/lib.

Len návrh vzhľadu na schválenie: v mode nie je nič. Po schválení sa z tvarov urobia stavebné bloky REALMS a predlohy staviteľa.
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "podniky"))
from lib import *

kit.TEX.update({
    "shingle": ((118, 82, 50), 13, None), "shingle2": ((96, 66, 40), 12, None), "log_end": ((150, 110, 66), 9, None), "log": ((92, 62, 36), 9, "h"),
    "shut_green": ((58, 100, 72), 6, "v"), "shut_red": ((140, 50, 42), 6, "v"), "shut_blue": ((58, 86, 132), 6, "v"),
    "moss": ((88, 112, 66), 12, None), "linen": ((222, 212, 190), 5, None), "wool_red": ((150, 44, 40), 6, None), "pot": ((160, 92, 62), 7, None),
})
VENUES.clear()
STONE = mix(("stone_bricks", 50), ("cobblestone", 22), ("andesite", 18), ("mossy_stone_bricks", 10))
RUBBLE = mix(("cobblestone", 55), ("mossy_cobblestone", 20), ("andesite", 25))
STYLES = {
    "zrub": dict(name="zrubový", base=RUBBLE, roof=("shingle", "shingle2"), core="spruce_planks", pitch=.62, shut="shut_green", floor="spruce_planks",
                 gable=SPR, trim=None, note="Guľatina na kamennej podmurovke, strmá šindľová strecha, vyrezávané okenice."),
    "hrazda": dict(name="hrazdený", base=STONE, roof=("clay_roof", "clay_roof2"), core="terracotta", pitch=.72, shut="shut_red", floor="spruce_planks",
                   gable="minecraft:block/quartz_block_bottom", trim=None, note="Kamenné prízemie, omietnuté poschodie s trámami a presahom, škridla."),
    "kamen": dict(name="kamenný", base=STONE, roof=("slate_roof", "slate_roof2"), core="deepslate_tiles", pitch=.8, shut="shut_blue", floor="dark_oak_planks",
                  gable="minecraft:block/stone_bricks", trim=Q, note="Murivo s nárožiami a rímsou, bridlicová strecha, oblúkový vchod."),
}


def stavba(kind, tier, style, title, size, blocks, note):
    def deco(fn):
        VENUES[f"{fn.__name__}_{style}"] = dict(id=f"{fn.__name__}_{style}", kind=kind, tier=tier, name=f"{title} – {STYLES[style]['name']}", size=size, blocks=blocks,
                                                note=note + " " + STYLES[style]["note"], fn=lambda: fn(style))
        return fn
    return deco


def walls(st, x0, z0, x1, z1, y0, y1, upper=False):
    """Obvodové steny v materiáli štýlu; zrub má guľatinu po smere steny a nárožia."""
    if st == "zrub":
        room(x0, z0, x1, z1, y0, y1, "spruce_log[axis=x]")
        for z in range(z0 + 1, z1):
            for x in (x0, x1): fill(x, y0, z, x, y1, z, "spruce_log[axis=z]")
        for x in (x0, x1):
            for z in (z0, z1): fill(x, y0, z, x, y1, z, "stripped_spruce_log[axis=y]")
    elif st == "hrazda": room(x0, z0, x1, z1, y0, y1, "smooth_quartz" if upper else STONE)
    else: room(x0, z0, x1, z1, y0, y1, STONE)


def corners(st, fs, h):
    """Zrub: prečnievajúce konce guľatiny na nárožiach. Kameň: nárožné kvádre."""
    if st == "zrub":
        for k, (f, L) in fs.items():
            for r in range(h):
                for a in ((-5, 0), (L * 16, L * 16 + 5)):
                    if (r + (k in "sn")) % 2 == 0: f.box(a[0], r * 16 + 2, 3, a[1], r * 16 + 14, 15, "log"); f.box(a[0] - .6 if a[0] < 0 else a[1], r * 16 + 3, 4, a[0] if a[0] < 0 else a[1] + .6, r * 16 + 13, 14, "log_end")
    elif st == "kamen": quoins(fs, h)


def shutters(f, w, h, tex):
    """Okenice po stranách okna w×h blokov (f = ľavý dolný blok otvoru)."""
    W, H = w * 16, h * 16
    for a in (-9, W + 1):
        f.box(a, 1, 16, a + 8, H - 1, 17.4, tex)
        for y in (3, H - 6): f.box(a - .5, y, 16, a + 8.5, y + 2.5, 18, DOK)
        f.box(a + 3, H / 2 - 2, 17.4, a + 5, H / 2 + 2, 18, "iron_dark")


def win(st, f, w=1, h=2, box=True, shut=True):
    window(f, w, h, hood="flat" if st == "kamen" else "none", box=box)
    if shut and st != "kamen": shutters(f, w, h, STYLES[st]["shut"])


def gable(st, g, L, H, prof, lit=True):
    """Štít pod strechou so vzorom štýlu, okienkom a veternými doskami."""
    S = STYLES[st]
    gable_wall(g, L, H, prof, S["gable"], trim=S["trim"])
    W, c = L * 16, L * 8
    if st == "hrazda":
        for y, w in ((0, c), (34, c - 22), (66, max(8, c - 43))):
            if y < H * 16 - 20: g.box(c - w, y, 15, c + w, y + 5, 18.6, DOK)
        for x in (c - 16, c + 16): g.box(x - 2.5, 0, 15, x + 2.5, min(66, H * 16 - 30), 18, DOK)
        beam(g, 6, 4, c - 46, 34); beam(g, W - 6, 4, c + 46, 34)
    elif st == "zrub":
        for i in range(1, L * 2):
            hh = min(i, L * 2 - i) * 8 / S["pitch"] - 7
            if hh > 2: g.box(i * 8 - .7, 0, 15.4, i * 8 + .7, hh, 16.8, DOK)
        g.box(-2, -3, 15, W + 2, 3, 19, DOK)
    if lit:
        y = 22 if H >= 6 else 12
        g.box(c - 13.5, y, 16, c + 13.5, y + 27, 16.6, "glass_warm", 9); g.box(c - 1, y, 16, c + 1, y + 27, 18, DOK); g.box(c - 14, y + 12, 16, c + 14, y + 14, 18, DOK)
        for a, b in ((c - 16, c - 13.5), (c + 13.5, c + 16)): g.box(a, y - 2, 16, b, y + 29, 18.4, DOK)
        g.box(c - 16, y - 3, 16, c + 16, y - .5, 19, DOK); g.box(c - 16, y + 27, 16, c + 16, y + 29.5, 18.4, DOK)
    if st != "kamen":                                     # veterná doska
        for s in (0, 1):
            for k in range(H * 2):
                a = prof(k / 2) * 16 - 9
                if a > c - 4: break
                x0, x1 = (a, a + 11) if s == 0 else (W - a - 11, W - a)
                g.box(x0, k * 8 - 5, 24, x1, k * 8 + 5, 27.6, DOK)


def sleep(x, y, z, color="red", d="north"):
    dx, dz = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}[d]
    put(x, y, z, f"{color}_bed[facing={d},part=foot]"); put(x + dx, y, z + dz, f"{color}_bed[facing={d},part=head]")


def table(f, n=2):
    """Jedálenský stôl dlhý n blokov s lavicami a riadom."""
    f.box(1, 11, 2, n * 16 - 1, 13.5, 14, SPR)
    for a in (2, n * 16 - 5): f.box(a, 0, 4, a + 3, 11, 12, DOK)
    for i in range(n):
        f.oct(i * 16 + 8, 8, 2.6, 13.5, 14.3, "pot"); f.box(i * 16 + 3, 13.5, 4, i * 16 + 4.5, 16.5, 5.5, "wax", 6)
    for z in (-8, 18): f.box(1, 6, z, n * 16 - 1, 8, z + 6, SPR); [f.box(a, 0, z + 1, a + 2, 6, z + 5, DOK) for a in (3, n * 16 - 5)]


def stool_shelf(f, w=2):
    """Polica s hrncami a košmi na stene (z = 0)."""
    for y in (20, 34): f.box(0, y, 0, w * 16, y + 1.5, 6, DOK)
    for i in range(w * 3): f.oct(3 + i * 5.2, 3, 1.8, 21.5 if i % 2 else 35.5, (26 if i % 2 else 39.5), ("pot", "wax", "copper_dark")[i % 3])


def roofed(st, x0, z0, x1, z1, y0, lit=True, chim=None):
    """Sedlová strecha s hrebeňom v osi z, oba štíty, komín; vráti výšku strechy."""
    S = STYLES[st]
    half = (x1 - x0 + 1) / 2
    H = math.ceil(half / S["pitch"]) + 1
    prof = lambda h: h * S["pitch"] - .05
    roof(x0, z0, x1, z1, y0, H, lambda h: prof(h) - .45, S["roof"], axis="z", over=.6, core=S["core"], hole=lambda x, y, z: z in (z0, z1))
    top = y0 + math.floor(half / S["pitch"])
    ridge(Frame((x0 + x1) // 2, top, z1, "e"), (z1 - z0 + 1) * 16, S["roof"][1], tip=st == "kamen")
    L = x1 - x0 + 1
    for g in (Frame(x0, y0, z1, "s"), Frame(x1, y0, z0, "n")): gable(st, g, L, H, prof, lit)
    if chim: chimney(chim[0], chim[1], y0, top + 2, tex="bricks" if st != "kamen" else "stone_bricks")
    return H


# ---------------------------------------------------------------- malý dom (4 lôžka)
def maly_dom(st):
    S = STYLES[st]
    theme(None, ("sand", "sand_shade"))
    fill(-4, -1, -4, 4, 0, 3, S["base"]); fill(-3, 0, -3, 3, 0, 2, S["floor"])
    walls(st, -4, -4, 4, 3, 1, 4, upper=st == "hrazda")
    if st == "hrazda": fill(-4, 1, -4, 4, 1, 3, lambda x, y, z: STONE(x, y, z) if x in (-4, 4) or z in (-4, 3) else AIR)
    g = faces(-4, -4, 4, 3, 1)
    f = g["s"][0]
    plinth(g, 7, 2, gaps=(("s", 58, 86),), tex="minecraft:block/cobblestone")
    corners(st, g, 4)
    door(f.at(4, 0, 0), 3, 1, hood=st == "kamen")
    for i in (2, 6): win(st, f.at(i, 1, 0), 1, 2, box=st != "kamen")
    for k in "ew":
        for i in (2, 5): win(st, g[k][0].at(i, 1, 0), 1, 2, box=False)
    if st == "hrazda":
        timber(f.at(0, 1, 0), 9, 3, (2.5, 24, 56, 88, 120, 141.5), ((4, 4, 20, 44), (140, 4, 124, 44)), rails=(0, 43))
        for k in "ew": timber(g[k][0].at(0, 1, 0), 8, 3, (2.5, 24, 56, 72, 104, 125.5), ((58, 4, 70, 44),), rails=(0, 43))
        timber(g["n"][0].at(0, 1, 0), 9, 3, (2.5, 40, 104, 141.5), ((4, 4, 38, 44), (140, 4, 106, 44)), rails=(0, 21, 43))
    if st == "kamen": band(faces(-4, -4, 4, 3, 5), -5, 4, .7)
    wall_lamp(f.at(3, 1, 1)); fill(0, 0, 4, 0, 0, 4, "stone_brick_slab[type=bottom]")
    roofed(st, -4, -4, 4, 3, 5, chim=(1, -4))
    fill(-3, 5, -3, 3, 5, 2, "spruce_planks")
    # vnútro: izba s kozubom, stôl s lavicami, komora, štyri lôžka pri zadnej stene
    fitout(-3, -3, 3, 2, 1, 4, plaster="cream" if st != "zrub" else "wood_light", dado=10 if st != "zrub" else 0, crown=False)
    beams(-3, -3, 3, 2, 4)
    sleep(-3, 1, -2, "red"); sleep(-2, 1, -2, "red"); sleep(2, 1, -2, "green"); sleep(3, 1, -2, "green")
    fireplace(Frame(-1, 1, -4), 4)
    put(-3, 1, 2, "barrel[facing=up]"); put(-3, 1, 1, "chest[facing=east]"); put(-3, 2, 2, "barrel[facing=east]"); stool_shelf(Frame(-3, 1, 1, "e"), 2)
    table(Frame(1, 1, 1), 2); put(3, 1, 2, "crafting_table")
    rug(-1, -1, 1, 0, 1); hanging_lamp(Frame(0, 4, 0), 2); hanging_lamp(Frame(-2, 4, 1), 2); light(2, 3, -1, 12)
    # dvor
    street(-2, 4, 2, 6, curb=False); lamp_post(4, 0, 6); bed(-7, 4, -5, 5)
    put(5, 0, 1, "composter"); put(6, 0, -2, "hay_block[axis=y]"); put(6, 0, -3, "hay_block[axis=x]"); put(6, 1, -3, "hay_block[axis=x]"); tree(9, -3); tree(-9, -1)
    outside("ext", "Z ulice", 12, 11, 33, .14)
    outside("ext2", "Priečelie", 11, 9, -22, .04, at=(0, 4.5, 3))
    look("in1", "Izba", (2.6, 2.6, 2.4), (-1.6, 1.5, -3.0), 86)
    look("in2", "Komora a stôl", (-2.4, 2.6, -1.2), (1.6, 1.4, 2.6), 86)


# ---------------------------------------------------------------- rodinný dom (6 lôžok)
def rodinny_dom(st):
    S = STYLES[st]
    theme(None, ("sand", "sand_shade"))
    jet = 1 if st == "hrazda" else 0
    fill(-4, -1, -5, 4, 0, 4, S["base"]); fill(-3, 0, -4, 3, 0, 3, S["floor"])
    walls(st, -4, -5, 4, 4, 1, 4)
    walls(st, -4, -5, 4, 4 + jet, 5, 9, upper=True)
    fill(-3, 5, -4, 3, 5, 3 + jet, "spruce_planks")
    if jet: fill(-4, 5, 5, 4, 5, 5, "dark_oak_planks")
    g0, u = faces(-4, -5, 4, 4, 1), faces(-4, -5, 4, 4 + jet, 6)
    f, F = g0["s"][0], u["s"][0]
    plinth(g0, 9, 2, gaps=(("s", 58, 86),), tex="minecraft:block/cobblestone")
    corners(st, g0, 4); corners(st, u, 4)
    if st == "kamen":
        door(f.at(4, 0, 0), 3, 1, hood=True); band(u, -6, 5, .8)
    else: door(f.at(4, 0, 0), 3, 1, hood=st == "zrub")
    win(st, f.at(1, 1, 0), 2); win(st, f.at(6, 1, 0), 2)
    if jet:
        for a in (0, 2, 4, 6, 8): c = Frame(-4 + a, 4, 5); c.box(5, 4, 0, 11, 16, 14, DOK); c.box(5.5, -4, 0, 10.5, 4, 8, DOK); c.box(6, -9, 0, 10, -4, 4, DOK)
        F.box(-3, -16, 15, 147, -10, 20, DOK)
    win(st, F.at(1, 1, 0), 2); win(st, F.at(6, 1, 0), 2); win(st, F.at(4, 1, 0), 1, shut=False)
    if st == "zrub":                                      # pavlač nad vchodom
        F.box(40, -4, 16, 104, -1, 30, DOK)
        for x in (40, 101): F.box(x, -1, 27, x + 3, 13, 30, DOK); F.box(x, -22, 16, x + 3, -4, 19, DOK); beam(F, x + 1.5, -20, x + 1.5, -4, z=20)
        F.box(40, 11, 27, 104, 13.5, 30, DOK)
        for i in range(9): F.box(45 + i * 6.3, -1, 27.6, 48 + i * 6.3, 11, 29.4, SPR)
    for k in "ew":
        for i in (2, 6): win(st, g0[k][0].at(i, 1, 0), 2 if i == 2 else 1); win(st, u[k][0].at(i, 1, 0), 2 if i == 2 else 1)
    win(st, g0["n"][0].at(2, 1, 0), 1, box=False); win(st, u["n"][0].at(4, 1, 0), 1, box=False); door(g0["n"][0].at(6, 0, 0), 3, hood=False)
    if st == "hrazda":
        timber(F, 9, 4, (2.5, 60, 84, 141.5), ((4, 6, 14, 60), (140, 6, 130, 60)), rails=(0, 59))
        for k in "ew": timber(u[k][0], 11, 4, (2.5, 28, 76, 92, 124, 173.5), ((6, 6, 24, 58), (170, 6, 152, 58)), rails=(0, 59))
        timber(u["n"][0], 9, 4, (2.5, 60, 84, 141.5), ((4, 6, 42, 58), (140, 6, 102, 58)), rails=(0, 59))
    wall_lamp(f.at(3, 1, 1)); fill(0, 0, 5, 0, 0, 5, "stone_brick_slab[type=bottom]")
    roofed(st, -4, -5, 4, 4 + jet, 10, chim=(2, -5))
    fill(-3, 10, -4, 3, 10, 3 + jet, "spruce_planks")
    # prízemie: kuchyňa s kozubom, stôl pre šiestich, komora
    plaster = "cream" if st != "zrub" else "wood_light"
    fitout(-3, -4, 3, 3, 1, 4, plaster=plaster, dado=12 if st != "zrub" else 0, crown=False); fitout(-3, -4, 3, 3 + jet, 6, 9, plaster=plaster, dado=0, crown=False)
    beams(-3, -4, 3, 3, 4); beams(-3, -4, 3, 3 + jet, 9)
    fireplace(Frame(1, 1, -4), 4)
    table(Frame(-2, 1, 0), 3); stool_shelf(Frame(-3, 1, -3, "e"), 2)
    put(-3, 1, -4, "barrel[facing=up]"); put(-2, 1, -4, "barrel[facing=up]"); put(-3, 2, -4, "barrel[facing=south]"); put(-1, 1, -4, "chest[facing=south]")
    rug(-2, 2, 2, 3, 1); hanging_lamp(Frame(0, 4, 0), 2); hanging_lamp(Frame(0, 4, -2), 2)
    flight(3, 1, 3, "n", 5); fill(3, 5, -1, 3, 5, 2, AIR); railing(Frame(2, 6, 2, "e"), 64, tex=DOK, rail=DOK)
    # poschodie: tri spálne po dve lôžka
    sleep(-3, 6, -3, "red"); sleep(-2, 6, -3, "red"); sleep(0, 6, -3, "blue"); sleep(1, 6, -3, "blue")
    sleep(-2, 6, 2, "green", "west"); sleep(-2, 6, 3 + jet, "green", "west")
    put(-1, 6, -4, "chest[facing=south]"); put(-3, 6, 0, "bookshelf"); put(-3, 7, 0, "flower_pot")
    rug(-1, -2, 1, 1, 6); hanging_lamp(Frame(0, 9, 0), 2); hanging_lamp(Frame(-1, 9, -3), 2); light(1, 8, 2, 12)
    # dvor
    street(-3, 5 + jet, 3, 8 + jet, curb=False); lamp_post(-5, 0, 7 + jet); bed(5, 5, 7, 6); bed(-7, 5, -6, 6)
    put(6, 0, -3, "composter"); put(6, 0, -4, "hay_block[axis=y]"); put(7, 0, -4, "hay_block[axis=x]"); tree(10, 0); tree(-10, -3)
    outside("ext", "Z ulice", 17, 13, 33, .12)
    outside("ext2", "Priečelie", 14, 10, -24, .03, at=(0, 6, 4))
    look("in1", "Kuchyňa", (2.4, 2.6, 3.4), (-1.4, 1.6, -3.2), 84)
    look("in2", "Spálne", (2.4, 7.6, 3.2), (-1.6, 6.6, -3.2), 84)


# ---------------------------------------------------------------- radnica
def radnica(st):
    S = STYLES[st]
    theme("burg" if st == "hrazda" else "green" if st == "zrub" else None, ("sand", "sand_shade"))
    jet = 1 if st == "hrazda" else 0
    fill(-6, -1, -5, 6, 0, 5, S["base"]); fill(-5, 0, -4, 5, 0, 4, "polished_andesite" if st == "kamen" else S["floor"])
    walls(st, -6, -5, 6, 5, 1, 5)
    walls(st, -6, -5, 6, 5 + jet, 6, 10, upper=True)
    fill(-5, 6, -4, 5, 6, 4 + jet, "spruce_planks")
    if jet: fill(-6, 6, 6, 6, 6, 6, "dark_oak_planks")
    g0, u = faces(-6, -5, 6, 5, 1), faces(-6, -5, 6, 5 + jet, 7)
    f, F = g0["s"][0], u["s"][0]
    plinth(g0, 10, 3, gaps=(("s", 86, 122),), tex="minecraft:block/cobblestone")
    corners(st, g0, 5); corners(st, u, 4)
    # vchod s podstienkou
    if st == "kamen": arch(f.at(5, 0, 0), 3, 4, "minecraft:block/stone_bricks", kind="door"); band(u, -6, 6, 1.0, dent=True)
    else: door(f.at(6, 0, 0), 4, 1, hood=True); win(st, f.at(5, 1, 0), 1, 2, box=False, shut=False); win(st, f.at(7, 1, 0), 1, 2, box=False, shut=False)
    for i in (1, 10): win(st, f.at(i, 1, 0), 2, 3)
    if jet:
        for a in range(0, 13, 2): c = Frame(-6 + a, 5, 6); c.box(5, 4, 0, 11, 16, 14, DOK); c.box(5.5, -4, 0, 10.5, 4, 8, DOK); c.box(6, -9, 0, 10, -4, 4, DOK)
        F.box(-3, -16, 15, 211, -10, 20, DOK)
    for i in (1, 10): win(st, F.at(i, 1, 0), 2, 2)
    # balkón starostu nad vchodom
    B = F.at(4, 0, 0)
    B.box(-2, -4, 16, 82, -1, 34, DOK if st != "kamen" else Q)
    for x in (0, 74): B.box(x, -18, 16, x + 6, -4, 22, DOK if st != "kamen" else Q); beam(B, x + 3, -16, x + 3, -3, z=24, tex=DOK if st != "kamen" else Q)
    if st == "kamen": railing(Frame(-2, 7, 6 + jet), 80, y=-1)
    else:
        B.box(-2, 12, 31, 82, 14.5, 34, DOK)
        for i in range(12): B.box(1 + i * 6.8, -1, 31.6, 4 + i * 6.8, 12, 33.4, SPR)
        for x in (-2, 79): B.box(x, -1, 31, x + 3, 15, 34, DOK)
    door(F.at(6, 0, 0), 3, 1, hood=False)
    sign(F.at(3, 3, 0).at(0, 0, 0), 112, "RADNICA", 1, -2, z=17 + (0 if st != "zrub" else 1), back="blue_dark" if st != "kamen" else "marble_dark")
    for k in "ew":
        for i in (2, 5, 8): win(st, g0[k][0].at(i, 1, 0), 1 if i == 5 else 2, 3); win(st, u[k][0].at(i, 1, 0), 1 if i == 5 else 2, 2)
    for i in (2, 9): win(st, g0["n"][0].at(i, 1, 0), 2, 3, box=False); win(st, u["n"][0].at(i, 1, 0), 2, 2, box=False)
    door(g0["n"][0].at(6, 0, 0), 3, hood=False)
    if st == "hrazda":
        timber(F, 13, 4, (2.5, 56, 62, 146, 152, 205.5), ((4, 6, 14, 60), (204, 6, 194, 60)), rails=(0, 59))
        for k in "ew": timber(u[k][0], 12, 4, (2.5, 28, 68, 76, 100, 124, 164, 189.5), ((6, 6, 24, 58), (186, 6, 168, 58)), rails=(0, 59))
        timber(u["n"][0], 13, 4, (2.5, 28, 68, 140, 180, 205.5), ((70, 6, 100, 58), (138, 6, 108, 58)), rails=(0, 59))
    H = roofed(st, -6, -5, 6, 5 + jet, 11, chim=(-4, -5))
    fill(-5, 11, -4, 5, 11, 4 + jet, "spruce_planks")
    # vežička so zvonom a hodinami na hrebeni
    top = 11 + math.floor(6.5 / S["pitch"])
    tw = "dark_oak_planks" if st != "kamen" else "stone_bricks"
    fill(-1, top - 3, 0, 1, top + 1, 2, tw); fill(0, top - 3, 1, 0, top + 4, 1, AIR)
    for x in (-1, 1):
        for z in (0, 2): fill(x, top + 2, z, x, top + 4, z, "dark_oak_fence" if st != "kamen" else "iron_bars")
    T = Frame(-1, top + 5, 0)
    [T.box(-6 + k * 2.2, k * 3, -6 + k * 2.2, 54 - k * 2.2, k * 3 + 3, 54 - k * 2.2, S["roof"][k % 2]) for k in range(11)]
    T.oct(24, 24, 1.5, 33, 46, "gold_dark"); T.oct(24, 24, 3, 46, 51, "gold")
    bell(Frame(0, top + 3, 1), .8, frame=False)
    # prízemie: úradná sieň so stolom osady, archív, lavice pre ľudí
    plaster = "cream" if st != "zrub" else "wood_light"
    fitout(-5, -4, 5, 4, 1, 5, plaster=plaster, dado=14 if st != "zrub" else 0); fitout(-5, -4, 5, 4 + jet, 7, 10, plaster=plaster, dado=12 if st != "zrub" else 0)
    beams(-5, -4, 5, 4, 5); beams(-5, -4, 5, 4 + jet, 10)
    desk(Frame(-1, 1, -2), 3); npc(0, 1, -2.6, 0, "cartographer", level=5)
    ledger_shelf(Frame(-5, 1, -4), 4, 4, 3); ledger_shelf(Frame(2, 1, -4), 3, 4, 5); painting(Frame(-1, 1, -4), 30, 22, 9, 36, "map")
    bench(Frame(-5, 1, 2, "e"), 2); bench(Frame(5, 1, 3, "w"), 2); plant(Frame(-5, 1, 4), 2, .9)
    rug(-2, 0, 2, 3, 1); desk(Frame(-5, 1, -1, "e"), 2, seat=True)
    for x in (-3, 3): hanging_lamp(Frame(x, 5, 0), 3)
    hanging_lamp(Frame(0, 5, 2), 3)
    flight(5, 1, 3, "n", 6); fill(5, 6, -2, 5, 6, 2, AIR); railing(Frame(4, 7, 2, "e"), 80, tex=DOK, rail=DOK)
    # poschodie: zasadačka rady a stôl starostu
    meeting(Frame(-3, 7, 0), 5); fireplace(Frame(-5, 7, -4), 4); desk(Frame(1, 7, -3), 2); npc(2, 7, -3.6, 0, "librarian", level=5)
    painting(Frame(-5, 7, 1, "e"), 26, 20, -6, 30, "house"); rug(-3, -1, 2, 2, 7); filing(Frame(4, 7, -4), 1, 2)
    for x in (-2, 2): hanging_lamp(Frame(x, 10, 0), 2)
    light(0, 9, 3, 12)
    # námestie
    street(-8, 6 + jet, 8, 12 + jet); lamp_post(-7, 0, 10 + jet); lamp_post(7, 0, 10 + jet); bench(Frame(-5, 0, 11 + jet, "n"), 2); bench(Frame(4, 0, 11 + jet, "n"), 2)
    flag(-4, 0, 8 + jet); hedge(-8, -5, -8, 4); hedge(8, -5, 8, 4); tree(12, -2); tree(-12, 2)
    for x in (-1, 0, 1): put(x, 0, 6 + jet, "stone_brick_slab[type=bottom]")
    outside("ext", "Z námestia", 24, 19, 30, .12)
    outside("ext2", "Priečelie", 17, 15, -20, .03, at=(0, 7, 5))
    look("in1", "Úradná sieň", (3.6, 3.2, 4.2), (-2.2, 1.8, -3.2), 86)
    look("in2", "Zasadačka rady", (3.8, 9.0, 4.0), (-2.4, 7.6, -3.0), 86)


for _st in STYLES:
    stavba("Dom", 1, _st, "Malý dom", "9 × 8", ["4 lôžka"], "Prvý dom osady: jedna izba so stolom, komorou a štyrmi lôžkami.")(maly_dom)
    stavba("Dom", 2, _st, "Rodinný dom", "9 × 10", ["6 lôžok"], "Kuchyňa s kozubom a stolom dole, tri spálne hore.")(rodinny_dom)
    stavba("Radnica", 3, _st, "Radnica", "13 × 11", ["stôl osady", "archív", "zasadačka"], "Úradná sieň so stolom osady a archívom, hore zasadačka rady a stôl starostu, zvonica na hrebeni.")(radnica)
