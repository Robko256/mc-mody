"""Míľnik 2 (Mestská banka): procedurálne textúry + modely cez headless Blockbench.

Vygeneruje originálne textúry (prepážka banky, bankomat, platobný terminál, platobná karta, GUI) a postaví
.bbmodel súbory headless Blockbenchom (bbmodel_create → add_texture → edit → validate → export_java_block).
Deterministické (pevný seed). Štýl: .claude/skills/realms-vizualny-styl – stredovek/renesancia, 16 texelov na blok.
Farba Mestskej banky: tmavozelená (CB má modrú), mosadz a orech.

Použitie: python3 -I tools/art/gen_bank_assets.py <koreň repozitára> [--no-models]
"""
import json
import random
import shutil
import subprocess
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gen_economy_textures as base  # noqa: E402  (spoločná paleta a GUI)

put = base.put
OAK, OAK_DARK, OAK_LIGHT = base.OAK, base.OAK_DARK, base.OAK_LIGHT
IRON, IRON_DARK = base.IRON, base.IRON_DARK
BRASS, BRASS_HI = base.BRASS, base.BRASS_HI
PARCH, PARCH_DARK = base.PARCH, base.PARCH_DARK
WALNUT = [(60, 40, 26), (70, 47, 30), (80, 54, 34)]
WALNUT_DARK = (42, 28, 18)
GREEN = [(38, 74, 48), (46, 90, 58), (58, 108, 70)]
GREEN_DARK = (26, 52, 34)
GREEN_HI = (92, 140, 98)
STONE = [(104, 104, 104), (118, 118, 116), (132, 131, 128)]
STONE_DARK = (82, 82, 82)

BLOCKBENCH_REV = "97a8a80d3a37bf95c5e136d93d2c7da399fff753"

# Atlas 32×32: FRONT 0,0–16,16 · SIDE 16,0–32,16 · TOP 0,16–16,32 · BRASS 16,16–24,24 · IRON 24,16–32,24
#              EMBLEM 16,24–24,32 · DARK 24,24–32,32
REGIONS = {"front": (0, 0, 16, 16), "side": (16, 0, 32, 16), "top": (0, 16, 16, 32),
           "brass": (16, 16, 24, 24), "iron": (24, 16, 32, 24), "emblem": (16, 24, 24, 32), "dark": (24, 24, 32, 32)}


def fill(px, region, colors, rng, noise=0.0, dark=None):
    x0, y0, x1, y1 = REGIONS[region] if isinstance(region, str) else region
    for y in range(y0, y1):
        for x in range(x0, x1):
            c = colors[rng.randint(0, len(colors) - 1)]
            if dark and rng.random() < noise:
                c = dark
            put(px, x, y, c)


def rect(px, x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1):
            put(px, x, y, c)


def border(px, x0, y0, x1, y1, light, dark):
    for x in range(x0, x1):
        put(px, x, y0, light)
        put(px, x, y1 - 1, dark)
    for y in range(y0, y1):
        put(px, x0, y, light)
        put(px, x1 - 1, y, dark)


def emblem(px, x0, y0):
    """Znak Mestskej banky 8×8: mosadzný štít, zelené pole, zlatá minca a vežička mesta."""
    rect(px, x0, y0, x0 + 8, y0 + 8, PARCH[0])
    for y in range(8):
        for x in range(8):
            inside = 1 <= x <= 6 and 1 <= y <= 6 - max(0, y - 4) * 0 and not (y == 6 and x in (1, 6))
            if inside:
                put(px, x0 + x, y0 + y, GREEN[1])
    border(px, x0, y0, x0 + 8, y0 + 7, BRASS[2], BRASS[0])
    for (x, y) in ((3, 2), (4, 2), (2, 3), (5, 3), (2, 4), (5, 4), (3, 5), (4, 5)):
        put(px, x0 + x, y0 + y, BRASS[2])
    put(px, x0 + 3, y0 + 3, BRASS_HI)
    put(px, x0 + 4, y0 + 4, BRASS[1])
    put(px, x0 + 3, y0 + 4, BRASS[1])
    put(px, x0 + 4, y0 + 3, BRASS[1])
    rect(px, x0 + 1, y0 + 7, x0 + 7, y0 + 8, BRASS[0])


def details(px, rng):
    fill(px, "brass", BRASS[1:], rng)
    for x in range(16, 24):
        put(px, x, 16, BRASS_HI)
    fill(px, "iron", IRON, rng)
    for (x, y) in ((25, 17), (30, 17), (25, 22), (30, 22)):
        put(px, x, y, (150, 154, 162))
    emblem(px, 16, 24)
    fill(px, "dark", [WALNUT_DARK, (34, 22, 14)], rng)


def bank_counter_atlas(rng):
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    # Predok skrinky: orechový rám, dva zelené súknové panely, mosadzné kovanie, znak v strede.
    fill(px, "front", WALNUT, rng, 0.08, WALNUT_DARK)
    for (x0, x1) in ((1, 7), (9, 15)):
        rect(px, x0, 2, x1, 8, GREEN[1])
        for y in range(2, 8):
            for x in range(x0, x1):
                put(px, x, y, GREEN[rng.randint(0, 2)])
        border(px, x0, 2, x1, 8, GREEN_DARK, GREEN_HI)
    for (x, y) in ((0, 0), (15, 0), (0, 9), (15, 9), (7, 4), (8, 4), (7, 5), (8, 5)):
        put(px, x, y, BRASS[2])
    rect(px, 0, 9, 16, 10, WALNUT_DARK)
    rect(px, 0, 10, 16, 16, WALNUT[0])
    for x in range(0, 16, 4):
        rect(px, x, 10, x + 1, 16, WALNUT_DARK)
    # Bok: zvislé dosky s mosadznou lištou.
    for y in range(0, 16):
        for x in range(16, 32):
            c = WALNUT[((x - 16) // 4 + rng.randint(0, 1)) % 3]
            if (x - 16) % 4 == 3:
                c = WALNUT_DARK
            put(px, x, y, c)
    rect(px, 16, 9, 32, 10, BRASS[0])
    # Vrch: zelená koža s mosadzným okrajom.
    fill(px, "top", GREEN, rng, 0.05, GREEN_DARK)
    border(px, 0, 16, 16, 32, BRASS[2], BRASS[0])
    details(px, rng)
    return img


def atm_atlas(rng):
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    # Predok: kované železné dvierka, pergamenový štítok, štrbina na kartu, mosadzná štrbina na mince.
    fill(px, "front", IRON, rng, 0.06, IRON_DARK)
    border(px, 0, 0, 16, 16, IRON[2], IRON_DARK)
    rect(px, 3, 2, 13, 6, PARCH[0])
    border(px, 3, 2, 13, 6, PARCH_DARK, PARCH[2])
    for x in (5, 7, 9):
        put(px, x, 4, GREEN[0])  # „displej“: zelené číslice
    rect(px, 4, 8, 12, 9, IRON_DARK)  # štrbina na kartu
    put(px, 4, 9, BRASS[1]); put(px, 11, 9, BRASS[1])
    for (x, y) in ((5, 11), (7, 11), (9, 11), (5, 13), (7, 13), (9, 13)):
        put(px, x, y, BRASS[2])  # mosadzné tlačidlá
    rect(px, 11, 11, 14, 14, BRASS[0])
    put(px, 12, 12, IRON_DARK)
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        put(px, x, y, (150, 154, 162))
    # Bok: železo s pásmi a nitmi.
    fill(px, "side", IRON, rng, 0.05, IRON_DARK)
    for y in (3, 12):
        rect(px, 16, y, 32, y + 1, IRON_DARK)
        for x in range(17, 32, 4):
            put(px, x, y - 1, (150, 154, 162))
    # Kameň (podstava a strieška).
    fill(px, "top", STONE, rng, 0.1, STONE_DARK)
    for y in (19, 24, 29):
        rect(px, 0, y, 16, y + 1, STONE_DARK)
    details(px, rng)
    return img


def terminal_atlas(rng):
    img = Image.new("RGBA", (32, 32))
    px = img.load()
    # Predok tela: orech, mosadzná klávesnica 3×2, pergamenová štrbina na potvrdenku.
    fill(px, "front", WALNUT, rng, 0.06, WALNUT_DARK)
    rect(px, 1, 1, 15, 3, PARCH[2])
    rect(px, 2, 2, 14, 3, PARCH_DARK)
    for (x, y) in ((3, 5), (7, 5), (11, 5), (3, 8), (7, 8), (11, 8)):
        rect(px, x, y, x + 2, y + 2, BRASS[1])
        put(px, x, y, BRASS_HI)
    rect(px, 0, 12, 16, 16, WALNUT_DARK)
    fill(px, "side", WALNUT, rng, 0.08, WALNUT_DARK)
    rect(px, 16, 0, 32, 1, BRASS[0])
    # Vrch: zelená doska so znakom banky a mosadzným rámom (číta sa ako displej/pečať).
    fill(px, "top", GREEN, rng, 0.04, GREEN_DARK)
    border(px, 0, 16, 16, 32, BRASS[2], BRASS[0])
    for (x, y) in ((6, 21), (7, 21), (8, 21), (9, 21), (5, 22), (10, 22), (5, 23), (10, 23), (6, 24), (7, 24), (8, 24), (9, 24)):
        put(px, x, y, BRASS[2])
    rect(px, 7, 22, 9, 24, BRASS_HI)
    rect(px, 3, 27, 13, 28, GREEN_HI)
    details(px, rng)
    return img


def card_item():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(4, 13):
        for x in range(1, 15):
            corner = (x in (1, 14)) and (y in (4, 12))
            if corner:
                continue
            put(px, x, y, GREEN[1])
    for x in range(2, 14):
        put(px, x, 4, GREEN_HI)
        put(px, x, 12, GREEN_DARK)
    for y in range(5, 12):
        put(px, 1, y, GREEN_HI)
        put(px, 14, y, GREEN_DARK)
    rect(px, 3, 6, 6, 9, BRASS[1])  # mosadzný „čip“ – pečať banky
    put(px, 3, 6, BRASS_HI)
    put(px, 5, 8, BRASS[0])
    for x in range(3, 13):
        put(px, x, 10, PARCH[0])  # pergamenový prúžok s podpisom
    for x in (8, 10, 12):
        put(px, x, 7, PARCH[2])
    put(px, 9, 7, PARCH_DARK)
    put(px, 11, 7, PARCH_DARK)
    return img


def recolor_gui(rng, frame_colors, accent):
    """GUI 248×246 z pokladne CB v štýle Mestskej banky: iný rám a zelená pečať namiesto bordovej."""
    img = base.gui(rng)
    px = img.load()
    W, H = 248, 246
    for y in range(H):
        for x in range(W):
            border_px = x < 4 or y < 4 or x >= W - 4 or y >= H - 4
            if border_px and not (x in (3, W - 4) or y in (3, H - 4)):
                c = frame_colors[rng.randint(0, len(frame_colors) - 1)]
                if x in (0, W - 1) or y in (0, H - 1):
                    c = frame_colors[0]
                put(px, x, y, c)
    for (x, y) in ((114, 46), (115, 46), (113, 47), (116, 47), (113, 48), (116, 48), (114, 49), (115, 49)):
        put(px, x, y, accent[0])
    for (x, y) in ((114, 47), (115, 48)):
        put(px, x, y, accent[2])
    for (x, y) in ((115, 47), (114, 48)):
        put(px, x, y, accent[1])
    return img


def terminal_gui(rng):
    W, H = 196, 132
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()
    for y in range(H):
        for x in range(W):
            if x < 4 or y < 4 or x >= W - 4 or y >= H - 4:
                c = WALNUT[rng.randint(0, 2)]
                if x in (0, W - 1) or y in (0, H - 1):
                    c = WALNUT_DARK
                elif x in (3, W - 4) or y in (3, H - 4):
                    c = BRASS[1]
            else:
                c = PARCH[0] if rng.random() < 0.85 else PARCH[rng.randint(1, 2)]
            put(px, x, y, c)
    base.frame(px, 8, 15, 180, 54, PARCH[2], PARCH[2], PARCH_DARK)
    for x in range(8, W - 8):
        put(px, x, 70, BRASS[0])
        put(px, x, 110, BRASS[0])
    # Zelená pečať banky v rohu karty ceny.
    rect(px, 176, 56, 182, 62, GREEN[1])
    border(px, 176, 56, 182, 62, GREEN_HI, GREEN_DARK)
    put(px, 178, 58, BRASS_HI)
    put(px, 179, 59, BRASS[2])
    return img


# ------------------------------------------------------------------ modely (headless Blockbench)

def uv(region, w, h, ox=0, oy=0):
    x0, y0, x1, y1 = REGIONS[region]
    w = min(w, x1 - x0)
    h = min(h, y1 - y0)
    return [x0 + ox, y0 + oy, x0 + ox + w, y0 + oy + h]


def cube(name, frm, to, regions, rotation=None, origin=None):
    """regions: dict face → región (north/south = šírka×výška, east/west = hĺbka×výška, up/down = šírka×hĺbka)."""
    sx, sy, sz = (to[i] - frm[i] for i in range(3))
    size = {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}
    faces = {}
    for face, (w, h) in size.items():
        reg = regions.get(face, regions.get("*"))
        ox, oy = 0, 0
        if isinstance(reg, tuple):
            reg, ox, oy = reg
        faces[face] = {"uv": uv(reg, max(1, round(w)), max(1, round(h)), ox, oy), "texture": "TEX"}
    op = {"op": "add_cube", "name": name, "from": frm, "to": to, "faces": faces}
    if rotation:
        op["rotation"] = rotation
        op["origin"] = origin
    return op


MODELS = {
    "bank_counter": [
        cube("cabinet", [0, 0, 2], [16, 10, 16], {"north": "front", "south": "side", "east": "side", "west": "side", "*": "top"}),
        cube("desk", [0, 10, 0], [16, 11, 16], {"up": "top", "down": "top", "*": ("brass", 0, 0)}),
        cube("screen", [1, 11, 14], [15, 15, 15], {"north": ("front", 0, 10), "south": "side", "*": "side"}),
        cube("emblem", [6, 11, 13], [10, 15, 14], {"north": ("emblem", 2, 2), "*": "brass"}),
        cube("ledger", [3, 11, 4], [8, 12, 8], {"up": "emblem", "*": "dark"}),
        cube("bell", [11, 11, 5], [13, 13, 7], {"*": "brass"}),
    ],
    "atm": [
        cube("base", [1, 0, 1], [15, 3, 15], {"*": "top"}),
        cube("body", [2, 3, 2], [14, 14, 14], {"north": ("front", 2, 2), "*": "side"}),
        cube("cap", [1, 14, 1], [15, 16, 15], {"*": "top"}),
        cube("sign", [4, 10, 1], [12, 13, 2], {"north": "emblem", "*": "brass"}),
        cube("tray", [6, 4, 1], [10, 5, 2], {"*": "brass"}),
    ],
    "payment_terminal": [
        cube("base", [4, 0, 4], [12, 1, 12], {"*": "dark"}),
        cube("body", [5, 1, 6], [11, 6, 10], {"north": ("front", 5, 5), "up": "side", "*": "side"}),
        cube("plate", [5, 5, 5], [11, 6, 10], {"up": ("top", 5, 5), "*": "brass"}, rotation=[-22.5, 0, 0], origin=[8, 5, 10]),
        cube("receipt", [6, 6, 10], [10, 8, 11], {"*": ("front", 1, 1)}),
    ],
}


def bb(root, tool, args):
    tools = Path.home() / ".cache/realms-tools" / f"blockbench-mcp-{BLOCKBENCH_REV}"
    if not (tools / ".ready").exists():
        raise SystemExit("Chýba headless Blockbench – spusti tools/mcp/blockbench.sh --list-tools")
    out = subprocess.run(["bun", "run", str(tools / "headless/call.ts"), "--root", str(root), tool, json.dumps(args)],
                         capture_output=True, text=True)
    if out.returncode != 0:
        raise SystemExit(f"{tool} zlyhal: {out.stdout}\n{out.stderr}")
    return out.stdout


def build_model(root, name):
    art = f"art/economy/{name}.bbmodel"
    bb(root, "bbmodel_create", {"file": art, "format": "java_block", "name": name, "resolution": {"width": 32, "height": 32}, "overwrite": True})
    bb(root, "bbmodel_add_texture", {"file": art, "image": f"art/economy/{name}.png", "name": name})
    ops = json.loads(json.dumps(MODELS[name]).replace('"TEX"', json.dumps(name)))
    bb(root, "bbmodel_edit", {"file": art, "operations": ops})
    report = bb(root, "bbmodel_validate", {"file": art})
    out = f"economy/src/main/resources/assets/realms_economy/models/block/{name}.json"
    bb(root, "bbmodel_export_java_block", {"file": art, "output": out, "version": "1.21.6", "overwrite": True})
    model = json.loads((root / out).read_text())
    model["textures"] = {"0": f"realms_economy:block/{name}", "particle": f"realms_economy:block/{name}"}
    (root / out).write_text(json.dumps(model, indent="\t") + "\n")
    return report


def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
    art = root / "art/economy"
    tex = root / "economy/src/main/resources/assets/realms_economy/textures"
    rng = random.Random(20261221)
    outputs = {
        "bank_counter.png": (bank_counter_atlas(rng), "block"),
        "atm.png": (atm_atlas(rng), "block"),
        "payment_terminal.png": (terminal_atlas(rng), "block"),
        "payment_card.png": (card_item(), "item"),
        "bank_counter_gui.png": (recolor_gui(rng, [WALNUT_DARK] + WALNUT, GREEN), "gui/bank_counter.png"),
        "atm_gui.png": (recolor_gui(rng, [IRON_DARK] + IRON, GREEN), "gui/atm.png"),
        "payment_terminal_gui.png": (terminal_gui(rng), "gui/payment_terminal.png"),
    }
    for fname, (img, dest) in outputs.items():
        img.save(art / fname)
        target = tex / dest if dest.endswith(".png") else tex / dest / fname
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(art / fname, target)
    if "--no-models" not in sys.argv:
        for name in MODELS:
            print(name, build_model(root, name)[:300].replace("\n", " "))


if __name__ == "__main__":
    main()
