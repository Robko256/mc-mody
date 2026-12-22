"""Model bloku Burza (dvojblok): maklérsky pult a kurzová tabuľa so zvonom.

Rovnaký postup ako tools/art/bank_models.py: každá stena má vlastnú namaľovanú plochu v atlase 1:1, pevný seed,
predok = sever (strana k hráčovi).
Pult: kamenný sokel, orechové telo s bordovým čalúnením a mosadznými klincami, zelené súkno s mosadzným lemom,
otvorená kniha obchodov, stĺpiky mincí, zväzok lístkov a páska s kurzami, ktorá visí cez hranu.
Tabuľa: dva sústružené stĺpiky, bridlicová tabuľa s kriedovým grafom a kurzami v mosadznom ráme, rímsa,
strieška so zlatým zvonom, ktorým sa otvára obchodovanie, a dva lampáše.
"""
from bank_models import (BRASS, BRASS_DARK, BRASS_HI, GOLD_COIN, INK, IRON, IRON_DARK, PARCH, PARCH_DARK, RED_WAX,
                         STONE_HI, WALNUT, WALNUT_DARK, WALNUT_DEEP, WALNUT_HI, WALNUT_LIGHT, brass, stone, wood)

WINE = [(104, 28, 36), (116, 34, 42), (92, 24, 32)]
WINE_DARK = (62, 14, 20)
WINE_HI = (150, 56, 62)
FELT = [(34, 84, 54), (38, 92, 60), (30, 76, 48)]
FELT_HI = (58, 118, 80)
SLATE = [(38, 46, 52), (42, 51, 57), (35, 42, 48)]
SLATE_HI = (66, 78, 86)
CHALK = (226, 230, 222)
CHALK_DIM = (140, 152, 154)
UP = (112, 200, 116)
DOWN = (224, 104, 88)
LAMP = [(250, 210, 110), (255, 232, 158)]


def quilt(f, x0, y0, x1, y1):
    """Bordové čalúnenie: kosoštvorcové prešitie a mosadzné klince v uzloch."""
    for y in range(y0, y1):
        for x in range(x0, x1):
            a, b = (x - x0 + y - y0) % 6, (x - x0 - y + y0) % 6
            c = WINE[f.rng.randint(0, 2)]
            if a == 0 or b == 0:
                c = WINE_DARK
            elif a == 1 or b == 5:
                c = WINE_HI if f.rng.random() < 0.7 else WINE[1]
            if a == 0 and b == 0:
                c = BRASS_HI
            f.put(x, y, c)


def desk_cubes():
    def plinth(face, f, c):
        stone(f, oy=13)
        for x in range(f.w):
            f.put(x, 0, STONE_HI)

    def body(face, f, c):
        wood(f)
        if face in ("north", "south", "east", "west"):
            f.sunk(2, 1, f.w - 2, f.h - 1, WALNUT_LIGHT, WALNUT_DEEP)
            quilt(f, 3, 2, f.w - 3, f.h - 2)
            for x in range(f.w):
                f.put(x, 0, WALNUT_DEEP)

    def pilaster(face, f, c):
        wood(f, base=[WALNUT[1], WALNUT[2], WALNUT_LIGHT])
        for y in range(f.h):
            f.put(0, y, WALNUT_HI)
            f.put(f.w - 1, y, WALNUT_DARK)
        for x in range(f.w):
            f.put(x, 0, BRASS_HI)
            f.put(x, 1, BRASS[1])
            f.put(x, f.h - 1, BRASS_DARK)

    def top(face, f, c):
        if face == "up":
            f.noise(FELT)
            for x in range(2, f.w - 2):
                f.put(x, 2, FELT_HI)
            for (x0, y0, x1, y1, col) in ((0, 0, f.w, f.h, WALNUT_LIGHT), (1, 1, f.w - 1, f.h - 1, BRASS[2])):
                f.bevel(x0, y0, x1, y1, col, BRASS_DARK if col is BRASS[2] else WALNUT_DARK)
        else:
            wood(f, vertical=False)
            for x in range(f.w):
                f.put(x, 0, BRASS_HI if x % 5 else BRASS[1])

    def ledger(face, f, c):
        if face == "up":  # otvorená kniha: dve strany, chrbát, stĺpce čísel, záložka
            f.noise(PARCH)
            m = f.w // 2
            for y in range(f.h):
                f.put(m, y, PARCH_DARK)
                f.put(0, y, WINE[0])
                f.put(f.w - 1, y, WINE_DARK)
            for y in range(1, f.h - 1, 2):
                for x in range(2, f.w - 2):
                    if x != m and f.rng.random() < 0.62:
                        f.put(x, y, INK if f.rng.random() < 0.7 else RED_WAX)
            f.put(m + 1, f.h - 1, RED_WAX)
        else:
            f.noise(PARCH)
            for x in range(f.w):
                f.put(x, f.h - 1, WINE_DARK)

    def coins(face, f, c):
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, GOLD_COIN[(y + (x == f.w - 1)) % 3])
        f.put(0, 0, BRASS_HI)

    def slips(face, f, c):
        f.noise(PARCH)
        if face == "up":
            for x in range(1, f.w - 1):
                f.put(x, 1, INK)
            f.put(f.w - 1, f.h - 1, UP)
            f.put(0, f.h - 1, DOWN)
        else:
            for x in range(f.w):
                if (x + f.h) % 2:
                    f.put(x, 0, PARCH_DARK)

    def tape(face, f, c):  # páska s kurzami cez hranu pultu
        f.noise([PARCH[0], PARCH[2]])
        for y in range(f.h):
            for x in range(f.w):
                if y % 3 == 1 and (x + y // 3) % 3 != 2:
                    f.put(x, y, INK)
                if y % 3 == 2 and x == f.w - 1:
                    f.put(x, y, UP if (y // 3) % 2 else DOWN)

    return [
        ("plinth", [0, 0, 1], [16, 2, 16], plinth, None),
        ("body", [1, 2, 3], [15, 13, 15], body, None),
        ("pilaster_l", [0, 2, 2], [2, 13, 4], pilaster, None),
        ("pilaster_r", [14, 2, 2], [16, 13, 4], pilaster, None),
        ("pilaster_bl", [0, 2, 14], [2, 13, 16], pilaster, None),
        ("pilaster_br", [14, 2, 14], [16, 13, 16], pilaster, None),
        ("top", [0, 13, 0], [16, 15, 16], top, None),
        ("ledger", [6, 15, 2], [14, 16, 7], ledger, None),
        ("coins_a", [2, 15, 5], [4, 18, 7], coins, None),
        ("coins_b", [4, 15, 4], [6, 17, 6], coins, None),
        ("slips", [11, 15, 7.5], [15, 16, 9.5], slips, None),
        ("tape", [2, 9, -0.5], [5, 15.5, 0], tape, None),
        ("tape_top", [2, 15, -0.5], [5, 15.5, 4], tape, None),
    ]


def board_cubes():
    def foot(face, f, c):
        wood(f, base=[WALNUT[0], WALNUT[1], WALNUT_DARK])
        for x in range(f.w):
            f.put(x, 0, WALNUT_HI)

    def post(face, f, c):
        wood(f, base=[WALNUT[1], WALNUT[2], WALNUT_LIGHT])
        for y in range(f.h):
            f.put(0, y, WALNUT_HI)
            if f.w > 1:
                f.put(f.w - 1, y, WALNUT_DARK)
        for y in (1, f.h - 3):
            f.rect(0, y, f.w, y + 1, BRASS[2])
            f.rect(0, y + 1, f.w, y + 2, BRASS_DARK)

    def slate(face, f, c):
        f.noise(SLATE)
        if face not in ("north", "south"):
            return
        f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS_DARK)
        for y in range(2, f.h - 1, 3):
            for x in range(1, f.w - 1, 2):
                f.put(x, y, SLATE_HI)
        line = [7, 6, 7, 5, 6, 4, 5, 3, 4, 2, 2]  # kriedový graf – rastie, s poklesmi
        prev = line[0]
        for i, y in enumerate(line[: f.w - 2]):
            for yy in range(min(prev, y) + 1, max(prev, y)):
                f.put(1 + i, yy, CHALK_DIM)
            f.put(1 + i, y, CHALK)
            prev = y
        for i, up in enumerate((1, 1, 0, 1, 0)):  # kurzy pod grafom
            f.put(1 + i * 2, f.h - 2, UP if up else DOWN)
            f.put(2 + i * 2, f.h - 2, CHALK_DIM)

    def cornice(face, f, c):
        wood(f, vertical=False, base=[WALNUT[1], WALNUT_LIGHT, WALNUT[2]])
        for x in range(f.w):
            f.put(x, 0, WALNUT_HI)
            f.put(x, f.h - 1, BRASS[1] if x % 3 else BRASS_HI)

    def arch(face, f, c):
        brass(f, horizontal=False)

    def bell(face, f, c):
        if face == "down":
            f.noise([BRASS_DARK, (60, 40, 14)])
            return
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, GOLD_COIN[0] if x else GOLD_COIN[1])
            f.put(f.w - 1, y, GOLD_COIN[2])
        f.put(0, 0, BRASS_HI)
        for x in range(f.w):
            f.put(x, f.h - 1, BRASS_DARK)

    def clapper(face, f, c):
        f.noise([IRON_DARK, IRON[0]])

    def lamp(face, f, c):
        f.noise(LAMP)
        for x in range(f.w):
            f.put(x, 0, IRON_DARK)

    def shield(face, f, c):  # znak burzy: šípka hore na bordovom poli
        f.noise(WINE)
        if face == "north":
            f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS[0])
            f.put(1, 2, BRASS_HI)
            f.put(2, 1, BRASS_HI)
        else:
            f.noise([BRASS[0]])

    return [
        ("foot", [0, 0, 9], [16, 1, 14], foot, None),
        ("post_l", [0, 1, 10], [2, 12, 13], post, None),
        ("post_r", [14, 1, 10], [16, 12, 13], post, None),
        ("slate", [2, 1, 11], [14, 12, 12], slate, None),
        ("cornice", [-1, 12, 9], [17, 14, 14], cornice, None),
        ("arch_l", [5, 14, 11], [6, 18, 12], arch, None),
        ("arch_r", [10, 14, 11], [11, 18, 12], arch, None),
        ("arch_t", [5, 18, 11], [11, 19, 12], arch, None),
        ("bell_top", [7, 17, 10.5], [9, 18, 12.5], bell, None),
        ("bell", [6.5, 15, 10], [9.5, 17, 13], bell, None),
        ("clapper", [7.5, 14.5, 11], [8.5, 15, 12], clapper, None),
        ("lamp_l", [0, 8, 8], [2, 11, 10], lamp, None),
        ("lamp_r", [14, 8, 8], [16, 11, 10], lamp, None),
        ("shield", [6, 11, 8], [10, 14, 9], shield, None),
    ]


MODELS = {
    "exchange_lower": (desk_cubes, 64, "exchange_lower", 3101),
    "exchange_upper": (board_cubes, 64, "exchange_upper", 3102),
}
