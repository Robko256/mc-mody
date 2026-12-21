"""Modely blokov mestského trhu (míľnik 3): trhový stánok (dvojblok) a mestská nástenka (dvojblok).

Rovnaký postup ako tools/art/bank_models.py: každá stena každej kocky má vlastnú „namaľovanú“ plochu v atlase 1:1
(1 texel = 1 pixel, 16 texelov na blok), svetlo zhora-zľava, pevný seed. Predok bloku = sever (strana k hráčovi).
Stánok: dubový pult s doskami a výplňami, debna jabĺk, kôš obilia, vrecko múky, mince na pulte, mosadzné váhy,
stĺpiky, pruhovaná markíza so zúbkovaným lemom a vývesný štít so zlatým klasom na retiazkach.
Nástenka: kamenná pätka, dubové stĺpiky, rám s tabuľou, pripnuté vyhlášky (cenník, graf, oznam s pečaťou),
šindľová strieška s hrebeňom a malý lampáš.
"""
from bank_models import (BRASS, BRASS_DARK, BRASS_HI, GOLD_COIN, INK, IRON, IRON_DARK, IRON_HI, PARCH, PARCH_DARK, RED_WAX,
                         stone)

OAK = [(152, 110, 64), (164, 120, 70), (140, 100, 58)]
OAK_LIGHT = (186, 140, 86)
OAK_HI = (204, 160, 102)
OAK_DARK = (102, 72, 40)
OAK_DEEP = (74, 52, 28)
SPRUCE = [(92, 64, 40), (102, 72, 44), (84, 58, 36)]
SPRUCE_DARK = (58, 40, 24)
SPRUCE_HI = (124, 90, 56)
RED = [(168, 44, 40), (182, 52, 46), (156, 40, 36)]
RED_DARK = (112, 28, 26)
CREAM = [(236, 222, 190), (228, 212, 178), (242, 230, 202)]
CREAM_DARK = (196, 178, 140)
APPLE = [(196, 40, 36), (214, 58, 44), (172, 30, 30)]
LEAF = (70, 120, 46)
WHEAT = [(214, 176, 84), (228, 194, 102), (196, 156, 66)]
WHEAT_DARK = (160, 122, 48)
SACK = [(196, 170, 120), (206, 182, 132), (184, 158, 110)]
SACK_DARK = (150, 126, 84)
CORK = [(150, 112, 70), (160, 122, 78), (140, 104, 64)]
SHINGLE = [(70, 52, 40), (80, 60, 46), (62, 46, 36)]
SHINGLE_HI = (104, 80, 62)
SHINGLE_DARK = (44, 32, 26)
LAMP = [(250, 210, 110), (255, 230, 150)]


def oak(f, vertical=True, base=OAK, plank=4):
    """Dubové dosky: každá doska vlastný tón, letokruhy, tmavá škára."""
    length, across = (f.h, f.w) if vertical else (f.w, f.h)
    tones = [base[f.rng.randint(0, len(base) - 1)] for _ in range(across // plank + 2)]
    knots = {(f.rng.randint(0, max(0, length - 1)), f.rng.randint(0, max(0, across - 1))) for _ in range(max(1, length * across // 90))}
    for l in range(length):
        for a in range(across):
            c = tones[a // plank]
            if a % plank == plank - 1 and across > plank:
                c = OAK_DARK if base is OAK else SPRUCE_DARK
            elif (l + a * 3) % 7 == 0 and f.rng.random() < 0.5:
                c = tuple(max(0, v - 14) for v in c)
            elif (l, a) in knots:
                c = OAK_DEEP if base is OAK else SPRUCE_DARK
            x, y = (a, l) if vertical else (l, a)
            f.put(x, y, c)


def post(face, f, c):
    """Opracovaný stĺpik: svetlejšia hrana, tmavší kút."""
    oak(f, vertical=True, base=[OAK[0], OAK[2], OAK[2]], plank=8)
    if face in ("north", "south", "east", "west") and f.w >= 2:
        for y in range(f.h):
            f.put(0, y, OAK_LIGHT)
            f.put(f.w - 1, y, OAK_DARK)
    if face == "up":
        f.rect(0, 0, f.w, f.h, OAK_LIGHT)


def framed(f, x0, y0, x1, y1):
    """Zapustená rámová výplň s fazetou."""
    f.sunk(x0, y0, x1, y1, OAK_LIGHT, OAK_DEEP)
    f.bevel(x0 + 1, y0 + 1, x1 - 1, y1 - 1, OAK_HI, OAK_DARK)
    for y in range(y0 + 2, y1 - 2):
        for x in range(x0 + 2, x1 - 2):
            f.put(x, y, OAK[(x + y + f.rng.randint(0, 1)) % 3])


# ------------------------------------------------------------------ trhový stánok

def stall_lower_cubes():
    def body(face, f, c):
        oak(f, vertical=False)
        if face == "north":  # predok pre zákazníka: dve výplne a namaľovaný červeno-krémový pás s kruhom
            framed(f, 0, 3, 6, f.h - 1)
            framed(f, 8, 3, 14, f.h - 1)
            f.rect(6, 3, 8, f.h - 1, OAK_DARK)
            for x in range(f.w):
                f.put(x, 0, RED[x % 3] if (x // 2) % 2 == 0 else CREAM[x % 3])
                f.put(x, 1, RED[1] if (x // 2) % 2 == 0 else CREAM[1])
                f.put(x, 2, OAK_DEEP)
        elif face in ("east", "west"):
            framed(f, 1, 2, f.w - 1, f.h - 1)
        elif face == "south":  # strana predavača: police s vrecúškami
            f.sunk(0, 1, f.w, 5, OAK_LIGHT, OAK_DEEP)
            for x in range(1, f.w - 1, 3):
                f.rect(x, 2, x + 2, 5, SACK[x % 3])
                f.put(x, 2, SACK_DARK)
            f.sunk(0, 6, f.w, f.h - 1, OAK_LIGHT, OAK_DEEP)

    def top(face, f, c):
        oak(f, vertical=face != "up", base=[OAK[1], OAK_LIGHT, OAK[0]])
        if face == "up":
            for x in range(f.w):
                f.put(x, 0, OAK_HI)
        else:
            for x in range(f.w):
                f.put(x, 0, OAK_HI)
                f.put(x, f.h - 1, OAK_DARK)

    def crate(face, f, c):
        if face == "up":  # jablká v debne
            f.rect(0, 0, f.w, f.h, OAK_DARK)
            for y in range(1, f.h - 1):
                for x in range(1, f.w - 1):
                    f.put(x, y, APPLE[(x * 7 + y * 3) % 3])
                    if (x + y) % 3 == 0:
                        f.put(x, y, (238, 120, 96))
            f.put(2, 1, LEAF)
            f.put(f.w - 3, f.h - 2, LEAF)
        else:
            oak(f, vertical=False, base=[OAK[2], OAK[0], OAK[2]], plank=2)
            f.bevel(0, 0, f.w, f.h, OAK_LIGHT, OAK_DEEP)
            for y in range(1, f.h - 1):  # krížová latka
                x = 1 + (y - 1) * (f.w - 3) // max(1, f.h - 3)
                f.put(x, y, OAK_LIGHT)

    def basket(face, f, c):
        if face == "up":  # snopy obilia
            for y in range(f.h):
                for x in range(f.w):
                    f.put(x, y, WHEAT[(x + y * 2) % 3] if (x + y) % 4 else WHEAT_DARK)
        else:  # pletený kôš
            for y in range(f.h):
                for x in range(f.w):
                    f.put(x, y, SACK[0] if (x + (y % 2) * 2) % 4 < 2 else SACK_DARK)
            for x in range(f.w):
                f.put(x, 0, SACK[2])

    def ears(face, f, c):
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, WHEAT[(x * 3 + y) % 3] if (x + y) % 2 == 0 else WHEAT_DARK)
        for x in range(0, f.w, 2):
            f.put(x, 0, (240, 214, 130))

    def sack(face, f, c):
        f.noise(SACK)
        for x in range(f.w):
            f.put(x, 0, SACK_DARK)
        if face == "north":
            f.rect(1, 2, f.w - 1, 3, RED[0])  # stužka
            f.put(f.w // 2, 4, (240, 236, 224))

    def flour(face, f, c):
        f.noise([(240, 236, 224), (230, 226, 214)])

    def coins(face, f, c):
        f.noise(GOLD_COIN)
        if face != "up":
            for x in range(f.w):
                f.put(x, f.h - 1, BRASS_DARK)

    def scale_base(face, f, c):
        f.noise(BRASS)
        f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS_DARK)

    def scale_pole(face, f, c):
        f.noise(BRASS[1:])
        f.put(0, 0, BRASS_HI)

    return [
        ("post_nw", [0, 0, 0], [2, 16, 2], post, None),
        ("post_ne", [14, 0, 0], [16, 16, 2], post, None),
        ("post_sw", [0, 0, 14], [2, 16, 16], post, None),
        ("post_se", [14, 0, 14], [16, 16, 16], post, None),
        ("body", [1, 0, 1], [15, 10, 15], body, None),
        ("top", [0, 10, 0], [16, 12, 16], top, None),
        ("crate", [1.5, 12, 1.5], [7, 15, 6.5], crate, None),
        ("basket", [8.5, 12, 1.5], [13.5, 14, 5.5], basket, None),
        ("ears", [9.5, 14, 2.5], [12.5, 16, 4.5], ears, None),
        ("sack", [2, 12, 10], [6, 15, 14], sack, None),
        ("flour", [2.5, 15, 10.5], [5.5, 15.5, 13.5], flour, None),
        ("coins", [7, 12, 8], [9, 13, 10], coins, None),
        ("coins_b", [7.5, 13, 8.5], [8.5, 13.5, 9.5], coins, None),
        ("scale_base", [10, 12, 10], [13, 13, 13], scale_base, None),
        ("scale_pole", [11, 13, 11], [12, 16, 12], scale_pole, None),
    ]


def stall_upper_cubes(RED=RED, RED_DARK=RED_DARK):
    """Vrch stánku vo farbe majiteľa: markíza, lem a vlajka. Štít s menom je prázdny – meno kreslí renderer."""
    def awning(face, f, c):
        # Pruhované plátno: pruhy idú od zadu dopredu, šev a mierny tieň.
        for y in range(f.h):
            for x in range(f.w):
                red = (x // 3) % 2 == 0
                col = (RED if red else CREAM)[(x + y) % 3]
                if face == "down":
                    col = tuple(int(v * 0.78) for v in col)
                if face in ("north", "south", "east", "west"):
                    col = RED_DARK if red else CREAM_DARK
                f.put(x, y, col)
        if face == "up":
            for x in range(f.w):
                f.put(x, f.h - 1, RED_DARK if (x // 3) % 2 == 0 else CREAM_DARK)

    def valance(face, f, c):
        # Lem markízy so zúbkami (namaľované polkruhy na tmavom podklade).
        for y in range(f.h):
            for x in range(f.w):
                red = (x // 3) % 2 == 0
                col = (RED if red else CREAM)[1]
                if y == f.h - 1 and x % 3 == 1:
                    col = RED_DARK if red else CREAM_DARK
                f.put(x, y, col)
        for x in range(f.w):
            f.put(x, 0, BRASS[0])

    def rail(face, f, c):
        oak(f, vertical=False, base=[OAK[1], OAK[2], OAK[0]])
        for x in range(f.w):
            f.put(x, 0, OAK_LIGHT)

    def sign(face, f, c):
        if face in ("north", "south"):  # štít s menom majiteľa: svetlá doska v tmavom ráme (meno kreslí renderer)
            for y in range(f.h):
                for x in range(f.w):
                    f.put(x, y, CREAM[(x * 3 + y * 5 + f.rng.randint(0, 1)) % 3])
            f.bevel(0, 0, f.w, f.h, SPRUCE_DARK, SPRUCE_DARK)
            for x in range(1, f.w - 1):
                f.put(x, 1, RED[1])
                f.put(x, f.h - 2, RED[1])
            f.put(1, 1, BRASS_HI)
            f.put(f.w - 2, 1, BRASS_HI)
        else:
            f.noise(SPRUCE)

    def flag(face, f, c):  # vlajka v farbe stánku, viditeľná ponad rad stánkov
        for y in range(f.h):
            for x in range(f.w):
                col = RED[(x + y) % 3]
                if y in (0, f.h - 1):
                    col = RED_DARK
                if face in ("north", "south") and (x + y) % 5 == 0:
                    col = tuple(min(255, v + 18) for v in col)
                f.put(x, y, col)
        if face in ("north", "south") and f.w > 4:
            f.rect(f.w // 2 - 1, f.h // 2 - 1, f.w // 2 + 1, f.h // 2 + 1, GOLD_COIN[1])

    def flag_pole(face, f, c):
        f.noise(SPRUCE)
        f.put(0, 0, BRASS_HI)

    def chain(face, f, c):
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, IRON_HI if y % 2 == 0 else IRON_DARK)

    def scale_pole(face, f, c):
        f.noise(BRASS[1:])
        f.put(0, f.h - 1, BRASS_HI)

    def beam(face, f, c):
        f.noise(BRASS)
        for x in range(f.w):
            f.put(x, 0, BRASS_HI)

    def pan(face, f, c):
        f.noise(BRASS)
        f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS_DARK)
        if face == "up":
            f.rect(1, 1, f.w - 1, f.h - 1, BRASS[0])

    def string(face, f, c):
        f.rect(0, 0, f.w, f.h, (60, 50, 40))

    tilt = {"axis": "x", "angle": -22.5, "origin": [8, 9, 16]}
    return [
        ("post_nw", [0, 0, 0], [2, 9, 2], post, None),
        ("post_ne", [14, 0, 0], [16, 9, 2], post, None),
        ("post_sw", [0, 0, 14], [2, 13, 16], post, None),
        ("post_se", [14, 0, 14], [16, 13, 16], post, None),
        ("back_rail", [0, 12, 14], [16, 13, 16], rail, None),
        ("awning", [-1, 12, -2], [17, 13, 17], awning, tilt),
        ("valance", [-1, 9.5, -1.5], [17, 12, -0.5], valance, tilt),
        ("front_rail", [2, 7, 0], [14, 8, 2], rail, None),
        ("sign", [1, 13.25, 14.5], [14, 18.75, 15.5], sign, None),
        ("sign_cap", [0.5, 18.75, 14.25], [14.5, 19.5, 15.75], rail, None),
        ("flag_pole", [14.5, 13, 14.5], [15.5, 27, 15.5], flag_pole, None),
        ("pole_cap", [14.25, 27, 14.25], [15.75, 27.75, 15.75], scale_pole, None),
        ("flag", [7.5, 20.5, 14.75], [14.5, 26, 15.25], flag, None),
        ("scale_pole", [11, 0, 11], [12, 3, 12], scale_pole, None),
        ("beam", [8, 3, 11.25], [15, 3.5, 11.75], beam, None),
        ("string_l", [8.75, 1.5, 11.25], [9.25, 3, 11.75], string, None),
        ("string_r", [13.75, 1.5, 11.25], [14.25, 3, 11.75], string, None),
        ("pan_l", [8, 1, 10.5], [10, 1.5, 12.5], pan, None),
        ("pan_r", [13, 1, 10.5], [15, 1.5, 12.5], pan, None),
    ]


# ------------------------------------------------------------------ mestská nástenka

def frame_paint(face, f, open_top=False, open_bottom=False):
    oak(f, vertical=face in ("east", "west"), base=SPRUCE)
    if face in ("north", "south"):
        for y in range(f.h):
            f.put(0, y, SPRUCE_HI)
            f.put(f.w - 1, y, SPRUCE_DARK)
        if not open_top:
            for x in range(f.w):
                f.put(x, 0, SPRUCE_HI)
        if not open_bottom:
            for x in range(f.w):
                f.put(x, f.h - 1, SPRUCE_DARK)


def frame_lower(face, f, c):
    frame_paint(face, f, open_top=True)


def frame_upper(face, f, c):
    frame_paint(face, f, open_bottom=True)


def cork(face, f, c):
    if face == "north":
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, CORK[f.rng.randint(0, 2)])
                if f.rng.random() < 0.08:
                    f.put(x, y, (120, 88, 54))
    else:
        oak(f, vertical=True, base=SPRUCE)


def writing(f, x0, y0, x1, y1, step=2, right_col=False):
    for y in range(y0, y1, step):
        for x in range(x0, x1):
            if (x * 5 + y * 3) % 7 not in (0, 4):
                f.put(x, y, (104, 88, 68))
        if right_col:
            f.put(x1, y, INK)


def notice(face, f, c):  # vyhláška s pečaťou mesta
    f.noise(PARCH)
    if face != "north":
        return
    f.rect(1, 1, f.w - 1, 2, INK)
    writing(f, 1, 3, f.w - 1, f.h - 2)
    f.rect(f.w - 3, f.h - 3, f.w - 1, f.h - 1, RED_WAX)
    f.put(f.w // 2, 0, BRASS_HI)


def coin_note(face, f, c):  # oznam o sadzbe CB: minca a percentá
    f.noise(PARCH)
    if face != "north":
        return
    f.rect(1, 1, 3, 3, GOLD_COIN[1])
    f.put(1, 1, GOLD_COIN[2])
    writing(f, 4, 1, f.w - 1, 3)
    writing(f, 1, 4, f.w - 1, f.h - 1)
    f.put(f.w // 2, 0, BRASS_HI)


def board_lower_cubes():
    def foot(face, f, c):
        stone(f, course=3)

    def cap(face, f, c):
        stone(f, course=8)
        for x in range(f.w):
            f.put(x, 0, (176, 172, 162))

    def bar(face, f, c):
        oak(f, vertical=False, base=[OAK[2], OAK[0], OAK[1]])
        for x in range(f.w):
            f.put(x, 0, OAK_LIGHT)

    def crate(face, f, c):
        if face == "up":  # zvinuté vyhlášky v debničke
            f.rect(0, 0, f.w, f.h, OAK_DARK)
            for x in range(1, f.w - 1, 2):
                for y in range(1, f.h - 1):
                    f.put(x, y, PARCH[(x + y) % 3])
                f.put(x, 1, PARCH_DARK)
        else:
            oak(f, vertical=False, base=[OAK[2], OAK[0], OAK[2]], plank=2)
            f.bevel(0, 0, f.w, f.h, OAK_LIGHT, OAK_DEEP)

    def scroll(face, f, c):
        f.noise(PARCH)
        if face in ("east", "west"):
            f.put(f.w // 2, f.h // 2, PARCH_DARK)
        f.put(0, 0, RED_WAX)

    return [
        ("foot", [1, 0, 5], [15, 2, 11], foot, None),
        ("cap", [1.5, 2, 5.5], [14.5, 2.5, 10.5], cap, None),
        ("post_l", [2, 2.5, 7], [4, 16, 9], post, None),
        ("post_r", [12, 2.5, 7], [14, 16, 9], post, None),
        ("bar", [4, 5, 7.5], [12, 6, 8.5], bar, None),
        ("frame", [1, 8, 7.25], [15, 16, 8.75], frame_lower, None),
        ("cork", [2, 9, 7], [14, 16, 8.5], cork, None),
        ("notice", [2.5, 9.5, 6.75], [7.5, 15, 7], notice, None),
        ("coin_note", [8.5, 10, 6.75], [13.5, 15, 7], coin_note, None),
        ("crate", [5, 2.5, 5.5], [9, 5.5, 7], crate, None),
        ("scroll", [9.5, 2.5, 6], [12, 3.5, 7], scroll, None),
    ]


def board_upper_cubes():
    def price_list(face, f, c):  # cenník: červený nadpis, riadky so stĺpcom cien
        f.noise(PARCH)
        if face != "north":
            return
        f.rect(1, 1, f.w - 1, 2, RED[1])
        writing(f, 1, 3, f.w - 2, f.h - 1, right_col=True)
        f.put(f.w // 2, 0, BRASS_HI)

    def graph_note(face, f, c):  # graf cien: stĺpce
        f.noise(PARCH)
        if face != "north":
            return
        for i, h in enumerate((1, 2, 2, 3, 2, 4)):
            x = 1 + i * (f.w - 2) // 6
            for y in range(f.h - 1 - h, f.h - 1):
                f.put(x, y, (46, 79, 122) if i < 5 else BRASS[2])
        for x in range(1, f.w - 1):
            f.put(x, f.h - 1, INK)
        f.put(f.w // 2, 0, BRASS_HI)

    def roof(face, f, c):
        for y in range(f.h):
            for x in range(f.w):
                row = y // 2
                col = SHINGLE[(x // 2 + row) % 3]
                if y % 2 == 1:
                    col = SHINGLE_DARK
                elif (x + row * 2) % 4 == 0:
                    col = SHINGLE_HI
                f.put(x, y, col)

    def ridge(face, f, c):
        oak(f, vertical=False, base=SPRUCE)
        for x in range(f.w):
            f.put(x, 0, SPRUCE_HI)

    def finial(face, f, c):
        f.noise(BRASS)
        f.put(0, 0, BRASS_HI)

    left = {"axis": "x", "angle": -22.5, "origin": [8, 13, 8]}
    right = {"axis": "x", "angle": 22.5, "origin": [8, 13, 8]}
    return [
        ("post_l", [2, 0, 7], [4, 13, 9], post, None),
        ("post_r", [12, 0, 7], [14, 13, 9], post, None),
        ("frame", [1, 0, 7.25], [15, 12, 8.75], frame_upper, None),
        ("cork", [2, 0, 7], [14, 11, 8.5], cork, None),
        ("price_list", [2.5, 1, 6.75], [8, 10.5, 7], price_list, None),
        ("graph_note", [8.75, 3, 6.75], [13.5, 9, 7], graph_note, None),
        ("roof_front", [-0.5, 12.5, 3.5], [16.5, 13.5, 8.25], roof, left),
        ("roof_back", [-0.5, 12.5, 7.75], [16.5, 13.5, 12.5], roof, right),
        ("ridge", [-0.5, 13.5, 7.25], [16.5, 14.5, 8.75], ridge, None),
        ("finial_l", [-0.5, 14.5, 7.5], [0.5, 16, 8.5], finial, None),
        ("finial_r", [15.5, 14.5, 7.5], [16.5, 16, 8.5], finial, None),
    ]


def board_big_cubes():
    """Veľká nástenka 3×3 bloky: model je v strednom bloku (súradnice −16..32), zem je y = −16."""
    lower = {n: fn for n, _, _, fn, _ in board_lower_cubes()}
    upper = {n: fn for n, _, _, fn, _ in board_upper_cubes()}

    def frame(face, f, c):
        frame_paint(face, f)

    def header(face, f, c):  # erbová tabuľa „Mestská nástenka“: červený štít so zlatým lemom a písmom
        f.noise(RED)
        if face != "north":
            return
        f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS_DARK)
        for x in range(2, f.w - 2):
            if (x * 7) % 5 not in (0,) and x % 4 != 3:
                f.put(x, f.h // 2, GOLD_COIN[2])
                if x % 2 == 0:
                    f.put(x, f.h // 2 - 1, GOLD_COIN[1])
        f.rect(f.w // 2 - 1, 1, f.w // 2 + 1, f.h - 1, CREAM[0])

    def small_note(face, f, c):
        f.noise(CREAM)
        if face != "north":
            return
        writing(f, 1, 1, f.w - 1, f.h - 1)
        f.put(f.w // 2, 0, IRON_HI)

    def plinth(face, f, c):
        stone(f, course=3)
        if face == "up":
            f.rect(0, 0, f.w, f.h, (176, 172, 162))

    def beam(face, f, c):
        oak(f, vertical=False, base=SPRUCE)
        for x in range(f.w):
            f.put(x, 0, SPRUCE_HI)

    roof_l = {"axis": "x", "angle": -22.5, "origin": [8, 28.5, 8]}
    roof_r = {"axis": "x", "angle": 22.5, "origin": [8, 28.5, 8]}
    return [
        ("plinth_l", [-15.5, -16, 4.5], [-8.5, -13, 11.5], plinth, None),
        ("plinth_r", [24.5, -16, 4.5], [31.5, -13, 11.5], plinth, None),
        ("post_l", [-14.5, -13, 6], [-9.5, 28, 10], post, None),
        ("post_r", [25.5, -13, 6], [30.5, 28, 10], post, None),
        ("beam", [-9.5, -9, 7], [25.5, -7, 9.5], beam, None),
        ("frame", [-9.5, -6, 7], [25.5, 26, 9.5], frame, None),
        ("cork", [-8, -4.5, 6.5], [24, 24.5, 7], cork, None),
        ("header", [-3, 20, 6], [19, 24, 6.5], header, None),
        ("price_list", [-7, 2, 6.25], [5, 18.5, 6.5], upper["price_list"], None),
        ("graph_note", [7, 9.5, 6.25], [22.5, 18.5, 6.5], upper["graph_note"], None),
        ("coin_note", [7, 0.5, 6.25], [14, 8, 6.5], lower["coin_note"], None),
        ("notice", [15.5, 0, 6.25], [22.5, 8, 6.5], lower["notice"], None),
        ("note_a", [-7, -3.5, 6.25], [-1, 1, 6.5], small_note, None),
        ("note_b", [0.5, -3, 6.25], [5.5, 0.5, 6.5], small_note, None),
        ("crate", [-1, -16, 2.5], [5, -12, 7], lower["crate"], None),
        ("scroll", [6, -16, 3.5], [10, -14.5, 6.5], lower["scroll"], None),
        ("roof_front", [-16, 28, 1], [32, 29, 8.25], upper["roof_front"], roof_l),
        ("roof_back", [-16, 28, 7.75], [32, 29, 15], upper["roof_front"], roof_r),
        ("ridge", [-16, 29, 7.25], [32, 30.5, 8.75], upper["ridge"], None),
        ("finial_l", [-16, 30.5, 7.5], [-15, 32, 8.5], upper["finial_l"], None),
        ("finial_r", [31, 30.5, 7.5], [32, 32, 8.5], upper["finial_l"], None),
    ]

STALL_COLORS = {
    "red": (RED, RED_DARK),
    "orange": ([(214, 112, 40), (226, 126, 52), (200, 100, 34)], (150, 70, 22)),
    "yellow": ([(222, 186, 52), (232, 198, 70), (208, 172, 44)], (160, 128, 30)),
    "green": ([(70, 130, 60), (82, 144, 70), (60, 116, 52)], (40, 84, 34)),
    "blue": ([(52, 92, 170), (62, 104, 184), (46, 82, 154)], (30, 56, 110)),
    "purple": ([(120, 64, 150), (134, 76, 164), (108, 56, 136)], (76, 38, 96)),
}

MODELS = {
    "market_stall_lower": (stall_lower_cubes, 64, "market_stall_lower", 3101),
    **{f"market_stall_upper_{name}": ((lambda p=p, d=d: stall_upper_cubes(p, d)), 64, f"market_stall_upper_{name}", 3102)
       for name, (p, d) in STALL_COLORS.items()},
    "notice_board_big": (board_big_cubes, 128, "notice_board_big", 3105),
}
