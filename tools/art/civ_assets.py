"""Civilization – míľnik C1 (založenie osady): originálne textúry a modely.

Radnica (správcovský stôl s mapou územia, kronikou, pečaťou a zástavou osady), centrálny sklad (okovaná truhlica
s tabuľkou evidencie a vrecami), kronika (predmet), 12 obyvateľov (stredoveké odevy, rôzne pleti a vlasy) a GUI
prehľadu osady. Každá stena každej kocky má vlastnú plochu v atlase (bank_models.Face/bake), modely sa zapíšu priamo
ako Java block model (UV prepočítané na 0–16). Deterministické (pevný seed), žiadne cudzie aktíva.

Použitie: python3 -I tools/art/civ_assets.py <koreň repozitára>
"""
import json
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bank_models as bm  # noqa: E402  (Face, bake, paleta, materiály)

Face, bake = bm.Face, bm.bake
OAK = [(98, 66, 40), (108, 73, 44), (118, 80, 48)]
OAK_HI = (142, 100, 62)
OAK_DARK = (70, 46, 28)
OAK_DEEP = (52, 34, 20)
CLOTH = [(122, 34, 40), (134, 40, 46), (110, 30, 36)]  # bordová súkenná podložka
BLUE = [(44, 62, 112), (52, 72, 126), (38, 54, 98)]
GOLD = [(206, 160, 58), (232, 192, 86), (176, 130, 44)]
ROPE = [(176, 150, 98), (160, 134, 84), (190, 164, 110)]
SACK = [(196, 172, 122), (184, 160, 110), (206, 184, 134)]
SACK_DARK = (150, 128, 86)
GRAIN = (222, 190, 92)
WATER = (82, 126, 168)
FOREST = (64, 110, 60)
ROAD = (160, 128, 84)


def planks(f, vertical=False, base=OAK, gap=4):
    bm.wood(f, vertical=vertical, base=base)


# ------------------------------------------------------------------ radnica (správcovský stôl)

def town_hall_cubes():
    def plinth(face, f, c):
        planks(f, base=[OAK_DARK, OAK[0], OAK_DARK])
        for x in range(f.w):
            f.put(x, 0, OAK_HI)

    def pedestal(face, f, c):
        planks(f, vertical=True)
        if face == "north":  # tri zásuvky s mosadznými úchytkami
            for (y0, y1) in ((0, 3), (3, 6), (6, 10)):
                f.sunk(0, y0, f.w, y1, OAK_HI, OAK_DEEP)
                f.put(f.w // 2, (y0 + y1) // 2, bm.BRASS_HI)
                f.put(f.w // 2 - 1, (y0 + y1) // 2, bm.BRASS[1])
        elif face in ("east", "west"):
            bm.raised_panel(f, 1, 1, f.w - 1, f.h - 1)

    def kneehole(face, f, c):
        planks(f, vertical=True, base=[OAK_DARK, OAK[0], OAK_DEEP])

    def top(face, f, c):
        if face == "up":  # bordové súkno s mosadznými cvočkami a dubovým lemom
            planks(f, base=[OAK[1], OAK[2], OAK_HI])
            for y in range(1, f.h - 1):
                for x in range(1, f.w - 1):
                    f.put(x, y, CLOTH[f.rng.randint(0, 2)])
            f.sunk(1, 1, f.w - 1, f.h - 1, (160, 64, 70), (80, 20, 26))
            for x in range(2, f.w - 2, 3):
                f.put(x, 0, bm.BRASS_HI)
                f.put(x, f.h - 1, bm.BRASS[1])
        else:
            planks(f, base=[OAK[2], OAK_HI, OAK[1]])
            for x in range(f.w):
                f.put(x, 0, OAK_HI)
                f.put(x, f.h - 1, OAK_DEEP)

    def territory_map(face, f, c):
        if face != "up":
            f.noise(bm.PARCH)
            return
        # mapa územia: rieka, cesty, les, polia, domy a radnica v strede
        f.noise(bm.PARCH)
        for y in range(f.h):
            x = 1 + (y * 3) // 4 + (1 if y % 3 == 0 else 0)
            f.put(x, y, WATER)
            f.put(x + 1, y, (110, 150, 186))
        for x in range(f.w):
            f.put(x, f.h // 2, ROAD)
        for y in range(f.h):
            f.put(f.w // 2 + 1, y, ROAD)
        for (x, y) in ((f.w - 2, 1), (f.w - 3, 1), (f.w - 2, 2), (f.w - 3, 2), (f.w - 2, 0)):
            f.put(x, y, FOREST)
        for (x, y) in ((f.w - 3, f.h - 2), (f.w - 2, f.h - 2), (f.w - 3, f.h - 3), (f.w - 2, f.h - 3)):
            f.put(x, y, GRAIN)
        for (x, y) in ((f.w // 2 - 1, f.h // 2 - 2), (f.w // 2 + 3, f.h // 2 + 2), (f.w // 2 + 3, f.h // 2 - 2)):
            f.put(x, y, bm.RED_WAX)
        f.put(f.w // 2 + 1, f.h // 2, bm.INK)
        f.bevel(0, 0, f.w, f.h, bm.PARCH[2], bm.PARCH_DARK)

    def book(face, f, c):
        if face == "up":  # kožená väzba kroniky s mosadznými rohmi a znakom osady
            f.noise([(92, 44, 30), (102, 50, 34), (84, 40, 28)])
            for (x, y) in ((0, 0), (f.w - 1, 0), (0, f.h - 1), (f.w - 1, f.h - 1)):
                f.put(x, y, bm.BRASS_HI)
            cx, cy = f.w // 2, f.h // 2
            for (x, y) in ((cx, cy - 1), (cx - 1, cy), (cx, cy), (cx, cy + 1)):
                f.put(x, y, GOLD[1])
        elif face in ("north", "south", "east"):
            for y in range(f.h):
                for x in range(f.w):
                    f.put(x, y, bm.PARCH[(x + y) % 3] if y not in (0, f.h - 1) else (92, 44, 30))
        else:  # chrbát
            f.noise([(84, 40, 28), (96, 46, 32)])
            for y in range(f.h):
                f.put(f.w // 2, y, GOLD[2])

    def inkwell(face, f, c):
        if face == "up":
            f.noise([bm.IRON_DARK])
            f.bevel(0, 0, f.w, f.h, bm.BRASS[2], bm.BRASS[0])
        else:
            f.noise([(30, 34, 52), (36, 40, 62)])
            for x in range(f.w):
                f.put(x, 0, bm.BRASS[1])

    def quill(face, f, c):
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, (236, 232, 222) if y > 1 else (60, 60, 70))
        f.put(0, f.h - 1, (200, 196, 186))

    def seal(face, f, c):
        if face == "down":
            f.noise([bm.RED_WAX])
        elif face == "up":
            f.noise([OAK_DARK])
            f.put(f.w // 2, f.h // 2, OAK_HI)
        else:
            for y in range(f.h):
                for x in range(f.w):
                    f.put(x, y, bm.BRASS[1] if y >= f.h - 1 else (OAK[1] if y > 0 else OAK_HI))

    def hutch(face, f, c):
        planks(f, vertical=True, base=[OAK[0], OAK[1], OAK_DARK])
        if face == "north":  # priečinky so zvitkami listín
            for i, x0 in enumerate(range(1, f.w - 1, 3)):
                f.rect(x0, 1, x0 + 2, f.h - 1, OAK_DEEP)
                if i % 2 == 0:
                    f.put(x0, f.h - 2, bm.PARCH[0])
                    f.put(x0 + 1, f.h - 2, bm.PARCH[2])
                    f.put(x0, f.h - 3, bm.PARCH_DARK)
                else:
                    f.put(x0 + 1, f.h - 2, bm.RED_WAX)
            for x in range(f.w):
                f.put(x, 0, OAK_HI)
        elif face == "up":
            for x in range(f.w):
                f.put(x, 0, OAK_HI)

    def pole(face, f, c):
        f.noise([OAK_DARK, OAK[0]])
        f.put(0, 0, GOLD[1])

    def finial(face, f, c):
        f.noise(GOLD)
        f.put(0, 0, bm.BRASS_HI)

    def banner(face, f, c):
        # zástava osady: modré pole, zlatý klas a žltý lem; spodok zastrihnutý do špičky (priehľadné rohy)
        for y in range(f.h):
            for x in range(f.w):
                col = BLUE[(x + y) % 3]
                if y == 0 or x == 0 or x == f.w - 1:
                    col = GOLD[2]
                cut = y >= f.h - 2 and (x < (y - (f.h - 3)) or x >= f.w - (y - (f.h - 3)))
                if y == f.h - 1 and abs(x - (f.w - 1) / 2) > 0.6:
                    cut = True
                if not cut:
                    f.put(x, y, col)
        if face in ("north", "south") and f.w >= 5:
            cx = f.w // 2
            for y in range(2, f.h - 2):
                f.put(cx, y, GOLD[1])
            for y in range(2, f.h - 3, 2):
                f.put(cx - 1, y, GOLD[0])
                f.put(cx + 1, y, GOLD[0])

    return [
        ("plinth", [0, 0, 0], [16, 1, 16], plinth, None),
        ("pedestal_l", [1, 1, 2], [6, 11, 14], pedestal, None),
        ("pedestal_r", [10, 1, 2], [15, 11, 14], pedestal, None),
        ("kneehole", [6, 1, 12], [10, 11, 13], kneehole, None),
        ("top", [0, 11, 0], [16, 12, 16], top, None),
        ("map", [2, 12, 2], [10, 12.25, 9], territory_map, {"angle": 22.5, "axis": "y", "origin": [6, 12, 5.5]}),
        ("book", [10.5, 12, 3], [14.5, 13.5, 8], book, None),
        ("inkwell", [3, 12, 9.5], [4.5, 13.5, 11], inkwell, None),
        ("quill", [3.6, 13, 10], [3.9, 16, 10.3], quill, {"angle": -22.5, "axis": "x", "origin": [3.75, 13, 10.15]}),
        ("seal", [7, 12, 9.5], [8.5, 14, 11], seal, None),
        ("hutch", [1, 12, 12], [15, 15, 16], hutch, None),
        ("pole", [14.25, 15, 14.25], [15, 25, 15], pole, None),
        ("finial", [14.1, 25, 14.1], [15.15, 26, 15.15], finial, None),
        ("banner", [8.5, 18, 14.5], [14.25, 24.5, 14.75], banner, None),
    ]


# ------------------------------------------------------------------ centrálny sklad

def warehouse_cubes():
    def body(face, f, c):
        planks(f, vertical=(face in ("north", "south", "east", "west")))
        if face in ("north", "south", "east", "west"):
            for y in (1, f.h - 2):  # železné obruče
                for x in range(f.w):
                    f.put(x, y, bm.IRON[1] if x % 4 else bm.BRASS[1])
                    f.put(x, y + (1 if y == 1 else -1), bm.IRON_DARK)
            if face == "north":  # mosadzný štítok s klasom (znak skladu osady)
                f.rect(5, 4, 11, 9, bm.BRASS[0])
                f.bevel(5, 4, 11, 9, bm.BRASS_HI, bm.BRASS_DARK)
                for y in range(5, 8):
                    f.put(8, y, GRAIN)
                f.put(7, 6, GRAIN)
                f.put(9, 6, GRAIN)
                f.put(7, 10, bm.IRON_DARK)  # kľúčová dierka
                f.put(8, 10, bm.IRON_DARK)

    def lid(face, f, c):
        if face == "up":
            planks(f, base=[OAK[1], OAK[2], OAK_HI])
            for x in range(f.w):
                f.put(x, 0, bm.IRON[2])
                f.put(x, f.h - 1, bm.IRON_DARK)
            for y in range(f.h):
                f.put(3, y, bm.IRON[1])
                f.put(f.w - 4, y, bm.IRON[1])
        else:
            planks(f, base=[OAK[2], OAK_HI, OAK[1]])
            for x in range(f.w):
                f.put(x, f.h - 1, OAK_DEEP)

    def corner(face, f, c):
        bm.iron(f, rivets=False)
        for y in range(1, f.h, 3):
            f.put(f.w // 2, y, bm.BRASS[2])

    def tag(face, f, c):
        f.noise(bm.PARCH)
        if face == "north":
            for x in range(1, f.w - 1):
                f.put(x, 1, bm.INK)
            f.put(f.w // 2, 2, bm.RED_WAX)
            f.put(0, 0, bm.IRON_DARK)
            f.put(f.w - 1, 0, bm.IRON_DARK)

    def sack(face, f, c):
        f.noise(SACK)
        if face == "up":
            f.put(f.w // 2, f.h // 2, ROPE[0])
            f.put(f.w // 2 - 1, f.h // 2, GRAIN)
        else:
            for x in range(f.w):
                f.put(x, f.h - 1, SACK_DARK)
            f.put(f.w // 2, 0, ROPE[1])
            if face in ("north", "south") and f.w >= 4:
                for x in range(f.w):
                    f.put(x, 1, ROPE[x % 3])  # previazané hrdlo vreca

    def rope(face, f, c):
        for y in range(f.h):
            for x in range(f.w):
                f.put(x, y, ROPE[(x + y) % 3])

    return [
        ("body", [0.5, 0, 0.5], [15.5, 13, 15.5], body, None),
        ("lid", [0, 13, 0], [16, 15, 16], lid, None),
        ("corner_nw", [0, 0, 0], [1.5, 13, 1.5], corner, None),
        ("corner_ne", [14.5, 0, 0], [16, 13, 1.5], corner, None),
        ("corner_sw", [0, 0, 14.5], [1.5, 13, 16], corner, None),
        ("corner_se", [14.5, 0, 14.5], [16, 13, 16], corner, None),
        ("tag", [11, 8, 0], [14, 11, 0.5], tag, None),
        ("sack_a", [2, 15, 2], [7, 19, 7], sack, None),
        ("sack_b", [7.5, 15, 3], [11, 18, 6.5], sack, {"angle": 22.5, "axis": "y", "origin": [9, 15, 5]}),
        ("rope", [10, 15, 10], [14, 16, 14], rope, None),
    ]


MODELS = {
    "town_hall": (town_hall_cubes, 64, "town_hall", 3101),
    "warehouse": (warehouse_cubes, 64, "warehouse", 3102),
}


def java_model(cubes, uvs, atlas, texture, particle_uv=None):
    scale = 16.0 / atlas
    elements = []
    for (name, frm, to, painter, rot) in cubes:
        faces = {}
        for face in ("north", "south", "east", "west", "up", "down"):
            u0, v0, u1, v1 = uvs[(name, face)]
            faces[face] = {"uv": [round(u0 * scale, 4), round(v0 * scale, 4), round(u1 * scale, 4), round(v1 * scale, 4)], "texture": "#0"}
        el = {"name": name, "from": frm, "to": to, "faces": faces}
        if rot:
            el["rotation"] = {"angle": rot["angle"], "axis": rot["axis"], "origin": rot["origin"]}
        elements.append(el)
    return {
        "parent": "block/block",
        "texture_size": [atlas, atlas],
        "textures": {"0": f"realms_civilization:block/{texture}", "particle": f"realms_civilization:block/{texture}_particle"},
        "elements": elements,
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, -1.5, 0], "scale": [0.5, 0.5, 0.5]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
        },
    }


def particle(atlas, uvs, name, face):
    u0, v0, u1, v1 = uvs[(name, face)]
    tile = atlas.crop((u0, v0, u1, v1)).resize((16, 16), Image.NEAREST)
    return tile


# ------------------------------------------------------------------ kronika (predmet)

def chronicle_item(rng):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    f = Face(16, 16, rng)
    f.img = img
    f.px = img.load()
    leather = [(96, 46, 32), (106, 52, 36), (88, 42, 30)]
    # hrubá kniha šikmo: väzba 3..13 × 2..14, strany vpravo
    for y in range(2, 14):
        for x in range(3, 13):
            f.put(x, y, leather[rng.randint(0, 2)])
    for y in range(3, 15):
        f.put(13, y, bm.PARCH[y % 3])
        f.put(14, y, bm.PARCH_DARK if y % 2 else bm.PARCH[1])
    for x in range(4, 14):
        f.put(x, 14, bm.PARCH[x % 3])
        f.put(x, 15, bm.PARCH_DARK)
    for y in range(2, 14):
        f.put(3, y, (70, 32, 22))
        f.put(4, y, GOLD[2] if y in (4, 11) else (78, 36, 26))
    for x in range(3, 13):
        f.put(x, 2, (130, 70, 48))
    for (x, y) in ((11, 2), (12, 2), (12, 3), (11, 13), (12, 13), (12, 12)):
        f.put(x, y, bm.BRASS_HI)
    # zlatý klas osady na obálke
    for y in range(5, 11):
        f.put(8, y, GOLD[1])
    for y in (6, 8):
        f.put(7, y, GOLD[0])
        f.put(9, y, GOLD[0])
    # pečať na stuhe
    for y in range(13, 16):
        f.put(6, y, bm.RED_WAX if y < 15 else (0, 0, 0, 0))
    for (x, y) in ((5, 15), (6, 15), (7, 15)):
        f.put(x, y, bm.RED_WAX)
    f.put(6, 15, (178, 60, 60))
    return img


# ------------------------------------------------------------------ obyvatelia (64×64, rozloženie postavy hráča)

SKIN_TONES = [(244, 214, 190), (232, 190, 160), (214, 168, 132), (186, 136, 100), (150, 104, 72), (112, 76, 52)]
HAIR = [(64, 42, 26), (40, 30, 24), (150, 104, 54), (196, 160, 96), (120, 52, 30), (30, 26, 24)]
CLOTHES = [
    # (tunika, tunika tmavá, nohavice/sukňa, opasok, zástera alebo None)
    ((132, 62, 42), (104, 46, 30), (88, 72, 54), (58, 40, 26), None),
    ((60, 96, 58), (44, 74, 42), (96, 82, 62), (70, 48, 28), (214, 204, 180)),
    ((180, 140, 64), (146, 110, 46), (74, 62, 52), (88, 56, 30), None),
    ((54, 70, 120), (40, 52, 94), (86, 80, 72), (60, 40, 24), None),
    ((128, 124, 116), (100, 96, 90), (70, 58, 46), (52, 36, 22), (196, 184, 160)),
    ((120, 38, 48), (94, 28, 38), (64, 54, 46), (176, 136, 60), None),
]
BOOTS = (66, 46, 32)
BOOTS_DARK = (48, 34, 24)


def body_parts(slim):
    a = 3 if slim else 4
    return {
        "head": (0, 0, 8, 8, 8),
        "body": (16, 16, 8, 12, 4),
        "rarm": (40, 16, a, 12, 4),
        "larm": (32, 48, a, 12, 4),
        "rleg": (0, 16, 4, 12, 4),
        "lleg": (16, 48, 4, 12, 4),
    }


def faces_of(ox, oy, w, h, d):
    """Plochy kocky v rozložení skinu: top, bottom, right, front, left, back → (x0, y0, w, h)."""
    return {
        "top": (ox + d, oy, w, d),
        "bottom": (ox + d + w, oy, w, d),
        "right": (ox, oy + d, d, h),
        "front": (ox + d, oy + d, w, h),
        "left": (ox + d + w, oy + d, d, h),
        "back": (ox + d + w + d, oy + d, w, h),
    }


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3])


def citizen_skin(index):
    rng = random.Random(4200 + index)
    female = index % 2 == 1
    pair = index // 2
    tone = SKIN_TONES[(pair + (2 if female else 0)) % len(SKIN_TONES)]
    hair = HAIR[(pair * 2 + (1 if female else 0)) % len(HAIR)]
    tunic, tunic_dark, legs_col, belt, apron = CLOTHES[(pair + (3 if female else 0)) % len(CLOTHES)]
    if female and apron is None and pair % 2 == 0:
        apron = (220, 210, 186)
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    px = img.load()

    def put(x, y, c):
        px[x, y] = (*c[:3], 255)

    def noisy(c):
        return shade(c, 0.94 + rng.random() * 0.1)

    parts = body_parts(female)
    # --- hlava
    ox, oy, w, h, d = parts["head"]
    for name, (x0, y0, fw, fh) in faces_of(ox, oy, w, h, d).items():
        for y in range(fh):
            for x in range(fw):
                c = noisy(tone)
                if name == "top":
                    c = noisy(hair)
                elif name == "bottom":
                    c = shade(tone, 0.85)
                elif name == "back":
                    c = noisy(hair) if y < (8 if female else 6) else shade(tone, 0.9)
                elif name in ("left", "right"):
                    near_back = (x < 3) if name == "right" else (x >= fw - 3)
                    if y < 3 or (near_back and y < (8 if female else 5)) or (female and y < 7 and ((x == 0) if name == "right" else (x == fw - 1))):
                        c = noisy(hair)
                    elif y == 4 and ((x == fw - 2) if name == "right" else (x == 1)):
                        c = shade(tone, 0.85)  # ucho
                elif name == "front":
                    if y < 2 or (y == 2 and x in (0, fw - 1)) or (female and x in (0, fw - 1) and y < 7):
                        c = noisy(hair)
                    if female and y == 1 and x in (3, 4):
                        c = shade(hair, 1.15)  # pútec
                    if y == 3 and x in (1, 2, 5, 6):
                        c = shade(hair, 0.8)  # obočie
                    if y == 4:
                        if x in (1, 6):
                            c = (238, 238, 232)
                        elif x in (2, 5):
                            c = (58, 84, 120) if pair % 3 == 0 else ((86, 60, 36) if pair % 3 == 1 else (70, 98, 62))
                    if y == 5 and x in (3, 4):
                        c = shade(tone, 0.88)  # nos
                    if y == 6 and x in (3, 4):
                        c = (156, 84, 76) if female else shade(tone, 0.72)
                    if not female and pair % 2 == 1 and y >= 6 and x not in (0, 7):
                        c = noisy(shade(hair, 0.9))  # brada
                put(x0 + x, y0 + y, c)
    # --- trup (tunika/šaty, opasok, výstrih, zástera)
    ox, oy, w, h, d = parts["body"]
    for name, (x0, y0, fw, fh) in faces_of(ox, oy, w, h, d).items():
        for y in range(fh):
            for x in range(fw):
                c = noisy(tunic)
                if name in ("top",):
                    c = noisy(tunic_dark)
                if name in ("front", "back", "left", "right") and y in (7, 8) and not female:
                    c = noisy(belt)
                if name in ("front", "back", "left", "right") and y == 5 and female:
                    c = noisy(belt)
                if name == "front":
                    if y < 2 and x in (3, 4):
                        c = shade(tone, 0.95)  # výstrih
                    if y == 2 and x in (3, 4):
                        c = noisy(tunic_dark)
                    if not female and y in (2, 4) and x == 4:
                        c = (200, 190, 160)  # šnurovanie
                    if apron and y >= 6 and 1 <= x <= 6:
                        c = noisy(apron)
                    if not female and y == 7 and x == 3:
                        c = (196, 160, 70)  # pracka
                if name in ("left", "right") and x in (0, fw - 1) and y > 0:
                    c = shade(c, 0.88)
                put(x0 + x, y0 + y, c)
    # --- ruky (rukávy, dlane)
    for part in ("rarm", "larm"):
        ox, oy, w, h, d = parts[part]
        for name, (x0, y0, fw, fh) in faces_of(ox, oy, w, h, d).items():
            for y in range(fh):
                for x in range(fw):
                    c = noisy(tunic)
                    if y >= 9 or name == "bottom":
                        c = noisy(tone)
                    elif y == 8:
                        c = noisy(tunic_dark)  # manžeta
                    if name == "top":
                        c = noisy(tunic_dark)
                    put(x0 + x, y0 + y, c)
    # --- nohy (nohavice/sukňa, čižmy)
    for part in ("rleg", "lleg"):
        ox, oy, w, h, d = parts[part]
        for name, (x0, y0, fw, fh) in faces_of(ox, oy, w, h, d).items():
            for y in range(fh):
                for x in range(fw):
                    if female:
                        c = noisy(legs_col if y < 9 else BOOTS)
                        if y < 9 and name == "front" and apron:
                            c = noisy(apron) if y < 5 else noisy(legs_col)
                        if y == 8:
                            c = noisy(shade(legs_col, 0.8))  # lem sukne
                    else:
                        c = noisy(legs_col) if y < 8 else noisy(BOOTS)
                        if y == 8:
                            c = noisy(BOOTS_DARK)  # zvršok čižmy
                    if name == "bottom":
                        c = BOOTS_DARK
                    put(x0 + x, y0 + y, c)
    return img


# ------------------------------------------------------------------ GUI prehľadu osady

def gui(rng):
    W, H = 256, 214
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()

    def put(x, y, c):
        if 0 <= x < 256 and 0 <= y < 256:
            px[x, y] = (*c[:3], 255)

    for y in range(H):
        for x in range(W):
            border = x < 4 or y < 4 or x >= W - 4 or y >= H - 4
            if border:
                c = OAK[rng.randint(0, 2)]
                if x in (0, W - 1) or y in (0, H - 1):
                    c = OAK_DEEP
                elif x in (3, W - 4) or y in (3, H - 4):
                    c = bm.BRASS[1]
            else:
                c = bm.PARCH[0] if rng.random() < 0.86 else bm.PARCH[rng.randint(1, 2)]
            put(x, y, c)
    # mosadzné rohy
    for (cx, cy) in ((0, 0), (W - 7, 0), (0, H - 7), (W - 7, H - 7)):
        for y in range(7):
            for x in range(7):
                if x < 2 or y < 2 or x > 4 or y > 4:
                    put(cx + x, cy + y, bm.BRASS[2] if (x + y) % 3 else bm.BRASS_HI)
    # hlavička (meno osady) – tmavší pergamen
    for y in range(4, 19):
        for x in range(4, W - 4):
            put(x, y, bm.PARCH[1] if rng.random() < 0.8 else bm.PARCH_DARK)
    for x in range(4, W - 4):
        put(x, 19, bm.BRASS[0])
        put(x, 41, bm.BRASS[0])
        put(x, 186, bm.BRASS[0])
    # obsahová plocha s jemným rámom
    for x in range(7, W - 7):
        put(x, 43, bm.PARCH_DARK)
        put(x, 184, bm.PARCH[2])
    for y in range(43, 185):
        put(7, y, bm.PARCH_DARK)
        put(W - 8, y, bm.PARCH[2])
    return img


def main(root):
    root = Path(root)
    assets = root / "civilization/src/main/resources/assets/realms_civilization"
    art = root / "art/civilization"
    for d in (assets / "textures/block", assets / "textures/item", assets / "textures/entity/citizen", assets / "textures/gui",
              assets / "models/block", art):
        d.mkdir(parents=True, exist_ok=True)
    for name, (cubes_fn, size, tex, seed) in MODELS.items():
        cubes = cubes_fn()
        atlas, uvs = bake(cubes, size, seed)
        atlas.save(assets / f"textures/block/{tex}.png")
        part = "top" if name == "town_hall" else "body"
        particle(atlas, uvs, part, "north").save(assets / f"textures/block/{tex}_particle.png")
        model = java_model(cubes, uvs, size, tex)
        (assets / f"models/block/{name}.json").write_text(json.dumps(model, indent=1, ensure_ascii=False) + "\n", "utf-8")
        atlas.save(art / f"{tex}_atlas.png")
    chronicle_item(random.Random(3103)).save(assets / "textures/item/chronicle.png")
    for i in range(12):
        citizen_skin(i).save(assets / f"textures/entity/citizen/citizen_{i}.png")
    gui(random.Random(3104)).save(assets / "textures/gui/town_hall.png")
    print("OK", assets)


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else ".")
