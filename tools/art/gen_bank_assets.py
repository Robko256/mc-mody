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
import bank_models  # noqa: E402  (modely blokov, verzia 2)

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


CARD_COLORS = {
    # farba: (tmavá, stredná, svetlá) – stredná je plocha karty
    "green": (GREEN_DARK, GREEN[1], GREEN_HI),
    "blue": ((30, 42, 86), (46, 63, 110), (88, 108, 162)),
    "burgundy": ((70, 20, 30), (110, 36, 48), (156, 72, 84)),
    "black": ((18, 18, 22), (40, 40, 46), (86, 86, 96)),
    "gold": ((120, 86, 28), (196, 150, 60), (240, 208, 122)),
    "silver": ((104, 108, 118), (160, 164, 172), (212, 216, 224)),
}


def card_item(colors=None):
    dark, mid, light = colors or CARD_COLORS["green"]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(4, 13):
        for x in range(1, 15):
            corner = (x in (1, 14)) and (y in (4, 12))
            if corner:
                continue
            put(px, x, y, mid)
    for x in range(2, 14):
        put(px, x, 4, light)
        put(px, x, 12, dark)
    for y in range(5, 12):
        put(px, 1, y, light)
        put(px, 14, y, dark)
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


def bank_gui(rng, frame_colors, accent, branch=False):
    """GUI 248×246 Mestskej banky (pobočka aj bankomat): rám, pergamen, karta zostatku, slot na mince,
    riadok so sumou (y 56–101), výpis vľavo a služby vpravo (y 101–160), inventár hráča."""
    W, H = 248, 246
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    px = img.load()
    for y in range(H):
        for x in range(W):
            if x < 4 or y < 4 or x >= W - 4 or y >= H - 4:
                c = frame_colors[rng.randint(1, len(frame_colors) - 1)]
                if x in (0, W - 1) or y in (0, H - 1):
                    c = frame_colors[0]
                elif x in (3, W - 4) or y in (3, H - 4):
                    c = BRASS[1]
            else:
                c = PARCH[0] if rng.random() < 0.85 else PARCH[rng.randint(1, 2)]
            put(px, x, y, c)
    base.frame(px, 8, 15, 114, 40, PARCH[2], PARCH[2], PARCH_DARK)
    base.frame(px, 125, 15, 117, 40, PARCH[2], PARCH[2], PARCH_DARK)
    for x in range(8, W - 8):
        put(px, x, 56, BRASS[0])
        put(px, x, 101, BRASS[0])
        put(px, x, 160, BRASS[0])
    for y in list(range(103, 158)) + (list(range(58, 99)) if branch else []):
        put(px, 153, y, BRASS[0])
    if not branch:
        base.slot(px, 129, 17)  # slot na mince len v bankomate (hotovosť je len tam)
    for row in range(3):
        for col in range(9):
            base.slot(px, 43 + col * 18, 163 + row * 18)
    for col in range(9):
        base.slot(px, 43 + col * 18, 221)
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

def bb(root, tool, args):
    tools = Path.home() / ".cache/realms-tools" / f"blockbench-mcp-{BLOCKBENCH_REV}"
    if not (tools / ".ready").exists():
        raise SystemExit("Chýba headless Blockbench – spusti tools/mcp/blockbench.sh --list-tools")
    out = subprocess.run(["bun", "run", str(tools / "headless/call.ts"), "--root", str(root), tool, json.dumps(args)],
                         capture_output=True, text=True)
    if out.returncode != 0:
        raise SystemExit(f"{tool} zlyhal: {out.stdout}\n{out.stderr}")
    return out.stdout


MODEL_DIR = "economy/src/main/resources/assets/realms_economy/models"


def build_model(root, name, with_models=True):
    """Atlas (1 texel = 1 pixel) + .bbmodel cez headless Blockbench + export Java modelu s parent block/block."""
    cubes_fn, size, texture, seed = bank_models.MODELS[name]
    cubes = cubes_fn()
    atlas, uvs = bank_models.bake(cubes, size, seed)
    png = root / f"art/economy/{texture}.png"
    atlas.save(png)
    shutil.copyfile(png, root / f"economy/src/main/resources/assets/realms_economy/textures/block/{texture}.png")
    if not with_models:
        return ""
    art = f"art/economy/{name}.bbmodel"
    bb(root, "bbmodel_create", {"file": art, "format": "java_block", "name": name, "resolution": {"width": size, "height": size}, "overwrite": True})
    bb(root, "bbmodel_add_texture", {"file": art, "image": f"art/economy/{texture}.png", "name": texture})
    bb(root, "bbmodel_edit", {"file": art, "operations": bank_models.operations(cubes, uvs, texture)})
    report = bb(root, "bbmodel_validate", {"file": art})
    out = f"{MODEL_DIR}/block/{name}.json"
    bb(root, "bbmodel_export_java_block", {"file": art, "output": out, "version": "1.21.6", "overwrite": True})
    model = json.loads((root / out).read_text())
    model = {"parent": "block/block", **{k: v for k, v in model.items() if k != "parent"}}
    model["textures"] = {"0": f"realms_economy:block/{texture}", "particle": f"realms_economy:block/{texture}"}
    (root / out).write_text(json.dumps(model, indent="\t") + "\n")
    return report


def atm_item_model(root):
    """Model bankomatu v ruke/inventári: obe polovice nad sebou, zmenšené."""
    lower = json.loads((root / f"{MODEL_DIR}/block/atm_lower.json").read_text())
    upper = json.loads((root / f"{MODEL_DIR}/block/atm_upper.json").read_text())
    # Súradnice modelu musia byť v rozsahu -16..32, inak sa model nenačíta (fialovo-čierna kocka).
    # Hrot strechy siaha do y 34, preto celý bankomat posunieme o 2 nadol.
    elements = []
    for el in lower["elements"]:
        el = json.loads(json.dumps(el))
        el["from"][1] -= 2
        el["to"][1] -= 2
        if "rotation" in el and "origin" in el["rotation"]:
            el["rotation"]["origin"][1] -= 2
        elements.append(el)
    for el in upper["elements"]:
        el = json.loads(json.dumps(el))
        el["from"][1] += 14
        el["to"][1] += 14
        if "rotation" in el and "origin" in el["rotation"]:
            el["rotation"]["origin"][1] += 14
        for face in el["faces"].values():
            face["texture"] = "#1"
        elements.append(el)
    model = {
        "parent": "block/block",
        "texture_size": lower.get("texture_size", [64, 64]),
        "textures": {"0": "realms_economy:block/atm_lower", "1": "realms_economy:block/atm_upper", "particle": "realms_economy:block/atm_lower"},
        "elements": elements,
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, -3, 0], "scale": [0.4, 0.4, 0.4]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, -4, 0], "scale": [0.35, 0.35, 0.35]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.25, 0.25, 0.25]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -2, 0], "scale": [0.3, 0.3, 0.3]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -2, 0], "scale": [0.3, 0.3, 0.3]},
        },
    }
    (root / f"{MODEL_DIR}/item/atm.json").parent.mkdir(parents=True, exist_ok=True)
    (root / f"{MODEL_DIR}/item/atm.json").write_text(json.dumps(model, indent="\t") + "\n")


def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
    art = root / "art/economy"
    tex = root / "economy/src/main/resources/assets/realms_economy/textures"
    rng = random.Random(20261221)
    outputs = {
        "payment_card.png": (card_item(), "item"),
        **{f"payment_card_{c}.png": (card_item(v), "item") for c, v in CARD_COLORS.items()},
        "bank_counter_gui.png": (bank_gui(rng, [WALNUT_DARK] + WALNUT, GREEN, branch=True), "gui/bank_counter.png"),
        "atm_gui.png": (bank_gui(rng, [IRON_DARK] + IRON, GREEN), "gui/atm.png"),
        "payment_terminal_gui.png": (terminal_gui(rng), "gui/payment_terminal.png"),
    }
    for fname, (img, dest) in outputs.items():
        img.save(art / fname)
        target = tex / dest if dest.endswith(".png") else tex / dest / fname
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(art / fname, target)
    with_models = "--no-models" not in sys.argv
    for name in bank_models.MODELS:
        print(name, build_model(root, name, with_models)[:300].replace("\n", " "))
    if with_models:
        atm_item_model(root)


if __name__ == "__main__":
    main()
