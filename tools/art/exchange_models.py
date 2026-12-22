"""Model kurzovej tabule burzy, 5×3 bloky (docs/economy/30).

Rovnaký postup ako tools/art/bank_models.py: každá stena má vlastnú namaľovanú plochu v atlase 1:1, pevný seed,
predok = sever (strana k hráčovi). Bridlica v mosadznom a orechovom ráme, dole polica makléra so súknom, knihou
obchodov, lístkami a mincami, zvonček, hore rímsa s erbom, po stranách lampáše. Kurzy, graf a farbu krízy kreslí v hre
ExchangeBoardRenderer; kriedový graf na textúre vidno len na predmete a z diaľky.

Model bloku smie mať súradnice len −16..32, preto sa tabuľa (x 0..80, y 0..48) krája na tri časti: ľavé dva stĺpce,
stred a pravé dva stĺpce.
"""
from bank_models import (BRASS, BRASS_DARK, BRASS_HI, GOLD_COIN, INK, IRON_DARK, PARCH, PARCH_DARK, RED_WAX,
                         WALNUT, WALNUT_DARK, WALNUT_DEEP, WALNUT_HI, WALNUT_LIGHT, brass, wood)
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


def board_cubes():
    def back(face, f, c):
        wood(f, vertical=False)

    def slate(face, f, c):
        f.noise(SLATE)
        if face != "north":
            return
        for y in range(4, f.h, 5):
            for x in range(1, f.w, 3):
                f.put(x, y, SLATE_HI)
        y = f.h - 9  # kriedový graf – rastie, s poklesmi
        for x in range(1, f.w - 1):
            y = max(4, min(f.h - 4, y + f.rng.choice((-1, -1, 0, 0, 1))))
            f.put(x, y, CHALK)
            f.put(x, y + 1, CHALK_DIM)

    def rail(face, f, c):
        wood(f, vertical=False, base=[WALNUT[1], WALNUT_LIGHT, WALNUT[2]])
        for x in range(f.w):
            f.put(x, 0, WALNUT_HI)
            f.put(x, f.h - 1, WALNUT_DEEP)

    def inlay(face, f, c):  # mosadzná lišta s klincami medzi rámom a bridlicou
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, BRASS_HI if (x + y) % 6 == 0 else BRASS[(x + y) % len(BRASS)])

    def post(face, f, c):
        wood(f, base=[WALNUT[1], WALNUT[2], WALNUT_LIGHT])
        for y in range(f.h):
            f.put(0, y, WALNUT_HI)
            f.put(f.w - 1, y, WALNUT_DARK)
        for y in (1, f.h // 2, f.h - 3):
            f.rect(0, y, f.w, y + 1, BRASS[2])
            f.rect(0, y + 1, f.w, y + 2, BRASS_DARK)

    def panel(face, f, c):  # bordové čalúnenie pod policou
        quilt(f, 0, 0, f.w, f.h)

    def felt(face, f, c):
        f.noise(FELT)
        if face == "up":
            for x in range(0, f.w, 2):
                f.put(x, 0, FELT_HI)

    def ledger(face, f, c):
        f.noise(PARCH)
        if face == "up":
            m = f.w // 2
            for y in range(f.h):
                f.put(m, y, PARCH_DARK)
                f.put(0, y, WINE[0])
                f.put(f.w - 1, y, WINE_DARK)
            for y in range(1, f.h - 1, 2):
                for x in range(2, f.w - 2):
                    if x != m and f.rng.random() < 0.62:
                        f.put(x, y, INK if f.rng.random() < 0.7 else RED_WAX)
        else:
            for x in range(f.w):
                f.put(x, f.h - 1, WINE_DARK)

    def coins(face, f, c):
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, GOLD_COIN[(y + (x == f.w - 1)) % 3])
        f.put(0, 0, BRASS_HI)

    def slips(face, f, c):
        f.noise(PARCH)
        if face in ("north", "up"):
            for x in range(1, f.w - 1):
                f.put(x, 0, INK)
            f.put(f.w - 1, f.h - 1, UP)
            f.put(0, f.h - 1, DOWN)

    def finial(face, f, c):
        brass(f, horizontal=False)

    def bell(face, f, c):
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, GOLD_COIN[1 if x == 0 else 2 if x == f.w - 1 else 0])
        f.put(0, 0, BRASS_HI)
        for x in range(f.w):
            f.put(x, f.h - 1, BRASS_DARK)

    def lamp(face, f, c):
        f.noise(LAMP)
        for x in range(f.w):
            f.put(x, 0, IRON_DARK)
            f.put(x, f.h - 1, IRON_DARK)

    def shield(face, f, c):  # znak burzy: šípka hore na bordovom poli
        f.noise(WINE)
        if face != "north":
            f.noise([BRASS[0]])
            return
        f.bevel(0, 0, f.w, f.h, BRASS_HI, BRASS[0])
        for i, (x, y) in enumerate(((2, 5), (3, 4), (4, 5), (5, 4), (6, 3), (7, 2))):
            f.put(x, y, CHALK)
        f.put(6, 2, CHALK)
        f.put(7, 3, CHALK)

    out = [
        ("back", [1, 5, 13], [79, 45, 16], back, None),
        ("slate", [4, 8, 12], [76, 42, 13], slate, None),
        ("inlay_b", [4, 7, 11], [76, 8, 13], inlay, None),
        ("inlay_t", [4, 42, 11], [76, 43, 13], inlay, None),
        ("apron", [2, 2, 12.5], [78, 5, 15.5], panel, None),
        ("shelf", [0, 5, 8], [80, 7, 16], rail, None),
        ("felt", [2, 7, 8.5], [78, 7.5, 11], felt, None),
        ("cornice", [0, 43, 10], [80, 45, 16], rail, None),
        ("cornice_top", [0, 45, 9], [80, 46, 16], rail, None),
        ("post_l", [0, 0, 10], [4, 43, 16], post, None),
        ("post_r", [76, 0, 10], [80, 43, 16], post, None),
        ("ledger", [58, 7.5, 8.2], [68, 8.5, 11.8], ledger, None),
        ("coins_a", [10, 7.5, 9], [12, 10.5, 11], coins, None),
        ("coins_b", [12.5, 7.5, 8.6], [14.5, 9.5, 10.6], coins, None),
        ("slips_a", [20, 7.5, 9], [24, 8.5, 11], slips, None),
        ("slips_b", [50, 7.5, 9], [54, 8.5, 11], slips, None),
        ("lamp_l", [0.5, 35, 7], [3.5, 39, 10], lamp, None),
        ("lamp_r", [76.5, 35, 7], [79.5, 39, 10], lamp, None),
        ("shield", [35, 41, 8.5], [45, 48, 9.5], shield, None),
        ("finial_l", [0.5, 46, 11], [3.5, 48, 14], finial, None),
        ("finial_r", [76.5, 46, 11], [79.5, 48, 14], finial, None),
        ("bell_base", [15, 7.5, 8.5], [19, 8.5, 11.5], bell, None),
        ("bell_dome", [16, 8.5, 9], [18, 10.5, 11], bell, None),
    ]
    return out


def section(x0, x1, origin):
    """Časť tabule medzi x0 a x1; {origin} = ľavý okraj bloku, ktorý ju kreslí (stredný riadok, y −16..32)."""
    out = []
    for name, a, b, painter, rot in board_cubes():
        lo, hi = max(a[0], x0), min(b[0], x1)
        if hi - lo > 0.01:
            out.append((name, [lo - origin, a[1] - 16, a[2]], [hi - origin, b[1] - 16, b[2]], painter, rot))
    return out


MODELS = {
    "exchange_left": (lambda: section(0, 32, 0), 128, "exchange_left", 3101),
    "exchange_center": (lambda: section(32, 48, 32), 128, "exchange_center", 3102),
    "exchange_right": (lambda: section(48, 80, 64), 128, "exchange_right", 3103),
}
