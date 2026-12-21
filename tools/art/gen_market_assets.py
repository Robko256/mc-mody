"""Míľnik 3 (mestský trh): textúry GUI trhoviska a nástenky + modely blokov cez headless Blockbench.

Modely: tools/art/market_models.py (rovnaký postup ako bankové bloky). Predmety (ruka/inventár) skladajú obe polovice
dvojbloku nad seba. Deterministické (pevný seed).

Použitie: python3 -I tools/art/gen_market_assets.py <koreň repozitára> [--no-models]
"""
import json
import random
import shutil
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import bank_models  # noqa: E402
import gen_bank_assets as bank  # noqa: E402  (headless Blockbench, atlas)
import gen_economy_textures as base  # noqa: E402
import market_models  # noqa: E402

put = base.put
PARCH, PARCH_DARK, BRASS = base.PARCH, base.PARCH_DARK, base.BRASS
MODEL_DIR = bank.MODEL_DIR


def stripes(px, x0, x1, y0, y1):
    for y in range(y0, y1):
        for x in range(x0, x1):
            red = (x // 6) % 2 == 0
            c = (market_models.RED if red else market_models.CREAM)[(x + y) % 3]
            if y == y1 - 1:
                c = market_models.RED_DARK if red else market_models.CREAM_DARK
            put(px, x, y, c)


def frame_bg(rng, W, H, frame_colors):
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
    return img, px


def market_gui(rng):
    """Trhovisko 248×246: pruhovaná markíza hore, mriežka tovarov, karta tovaru, sklad/ponuky, obchod, inventár."""
    W, H = 248, 246
    oak = [market_models.OAK_DEEP] + market_models.OAK
    img, px = frame_bg(rng, W, H, oak)
    # Lem markízy nad obsahom (pod názvom)
    for x in range(4, W - 4):
        for y in (14,):
            put(px, x, y, market_models.RED_DARK if (x // 6) % 2 == 0 else market_models.CREAM_DARK)
    # Mriežka tovarov 6×2 (zapustené políčka)
    for r in range(2):
        for col in range(6):
            base.slot(px, 8 + col * 18, 16 + r * 18)
    # Karta tovaru vpravo
    base.frame(px, 120, 15, 122, 39, PARCH[2], PARCH[2], PARCH_DARK)
    for x in range(8, W - 8):
        put(px, x, 55, BRASS[0])
        put(px, x, 99, BRASS[0])
        put(px, x, 147, BRASS[0])
        put(px, x, 160, BRASS[0])
    for y in range(57, 98):
        put(px, 121, y, BRASS[0])
    for row in range(3):
        for col in range(9):
            base.slot(px, 43 + col * 18, 163 + row * 18)
    for col in range(9):
        base.slot(px, 43 + col * 18, 221)
    return img


def board_gui(rng):
    """Nástenka 248×210: korkový podklad pod pergamenom, mosadzné pripináčiky v rohoch, pole grafu."""
    W, H = 248, 210
    img, px = frame_bg(rng, W, H, [market_models.SPRUCE_DARK] + market_models.SPRUCE)
    for x in range(8, W - 8):
        put(px, x, 28, BRASS[0])
        put(px, x, 152, BRASS[0])
    for (x, y) in ((6, 16), (W - 8, 16), (6, H - 8), (W - 8, H - 8)):
        for dx in (0, 1):
            for dy in (0, 1):
                put(px, x + dx, y + dy, base.BRASS_HI if dx == dy == 0 else BRASS[0])
    # Svetlá plocha grafu
    for y in range(164, 202):
        for x in range(10, 238):
            if px[x, y][0] > 200:
                put(px, x, y, PARCH[2])
    return img


def tall_item_model(root, name, lower_tex, upper_tex):
    """Model predmetu dvojbloku: obe polovice nad sebou, zmenšené (súradnice v rozsahu −16..32)."""
    lower = json.loads((root / f"{MODEL_DIR}/block/{name}_lower.json").read_text())
    upper = json.loads((root / f"{MODEL_DIR}/block/{name}_upper.json").read_text())
    elements = []
    for part, dy, tex in ((lower, -1, "#0"), (upper, 15, "#1")):
        for el in part["elements"]:
            el = json.loads(json.dumps(el))
            el["from"][1] += dy
            el["to"][1] += dy
            if "rotation" in el and "origin" in el["rotation"]:
                el["rotation"]["origin"][1] += dy
            for face in el["faces"].values():
                face["texture"] = tex
            if max(el["to"]) > 32:  # vlajka stánku by v predmete vyšla mimo rozsahu – ikona je bez nej
                continue
            elements.append(el)
    for el in elements:
        for k in ("from", "to"):
            for v in el[k]:
                if not -16 <= v <= 32:
                    raise SystemExit(f"{name}: prvok mimo rozsahu −16..32: {el['name'] if 'name' in el else el}")
    model = {
        "parent": "block/block",
        "texture_size": lower.get("texture_size", [64, 64]),
        "textures": {"0": f"realms_economy:block/{lower_tex}", "1": f"realms_economy:block/{upper_tex}", "particle": f"realms_economy:block/{lower_tex}"},
        "elements": elements,
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, -3.5, 0], "scale": [0.38, 0.38, 0.38]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, -4, 0], "scale": [0.35, 0.35, 0.35]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.25, 0.25, 0.25]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -2, 0], "scale": [0.3, 0.3, 0.3]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -2, 0], "scale": [0.3, 0.3, 0.3]},
        },
    }
    (root / f"{MODEL_DIR}/item/{name}.json").write_text(json.dumps(model, indent="\t") + "\n")


def big_item_model(root, name, block_model):
    """Model predmetu veľkej nástenky 3×3: ten istý model bloku, v ruke a v inventári zmenšený."""
    model = json.loads((root / f"{MODEL_DIR}/block/{block_model}.json").read_text())
    model["display"] = {
        "gui": {"rotation": [30, 225, 0], "translation": [0, -0.5, 0], "scale": [0.2, 0.2, 0.2]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.12, 0.12, 0.12]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0, -1, 0], "scale": [0.22, 0.22, 0.22]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.14, 0.14, 0.14]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -1, 0], "scale": [0.18, 0.18, 0.18]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -1, 0], "scale": [0.18, 0.18, 0.18]},
    }
    (root / f"{MODEL_DIR}/item/{name}.json").write_text(json.dumps(model, indent="\t") + "\n")


def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 else ".").resolve()
    art = root / "art/economy"
    tex = root / "economy/src/main/resources/assets/realms_economy/textures"
    rng = random.Random(20261222)
    for fname, img, dest in (("market_stall_gui.png", market_gui(rng), "gui/market_stall.png"),
                             ("notice_board_gui.png", board_gui(rng), "gui/notice_board.png")):
        img.save(art / fname)
        shutil.copyfile(art / fname, tex / dest)
    with_models = "--no-models" not in sys.argv
    # Bankové nástroje stavajú modely z bank_models.MODELS – dočasne použijeme katalóg trhu.
    bank.bank_models.MODELS = market_models.MODELS
    for name in market_models.MODELS:
        print(name, bank.build_model(root, name, with_models)[:300].replace("\n", " "))
    if with_models:
        tall_item_model(root, "market_stall", "market_stall_lower", "market_stall_upper_red")
        big_item_model(root, "notice_board", "notice_board_big")


if __name__ == "__main__":
    main()
