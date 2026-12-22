"""Vygeneruje textúry a modely kurzovej tabule (tri časti), blockstate a ikony tabule a maklérskej knihy.

Použitie: python3 tools/art/gen_exchange_assets.py [koreň] [--no-models]
Modely stavia headless Blockbench (tools/mcp/blockbench.sh), rovnako ako gen_market_assets.py.
"""
import json
import sys
from pathlib import Path

from PIL import Image

import exchange_models
import gen_bank_assets as bank

RES = "economy/src/main/resources/assets/realms_economy"

def blockstate(root):
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for part in range(15):
            model = {5: "exchange_left", 7: "exchange_center", 9: "exchange_right"}.get(part, "exchange_part")
            variants[f"facing={facing},part={part}"] = {"model": f"realms_economy:block/{model}", **({"y": y} if y else {})}
    (root / RES / "blockstates/exchange.json").write_text(json.dumps({"variants": variants}, indent=2) + "\n")
    part = {"texture_size": [128, 128], "textures": {"particle": "realms_economy:block/exchange_left"}, "elements": []}
    (root / RES / "models/block/exchange_part.json").write_text(json.dumps(part, indent=2) + "\n")


def icon(root, name, rows, colors):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), (*colors[ch], 255))
    img.save(root / RES / f"textures/item/{name}.png")
    (root / RES / f"models/item/{name}.json").write_text(json.dumps(
        {"parent": "minecraft:item/generated", "textures": {"layer0": f"realms_economy:item/{name}"}}, indent=2) + "\n")
    (root / RES / f"items/{name}.json").write_text(json.dumps(
        {"model": {"type": "minecraft:model", "model": f"realms_economy:item/{name}"}}, indent=2) + "\n")


def board_icon(root):
    """Tabuľa v inventári: celý model 5×3 by bol v ikone len tmavý pásik, preto kreslená ikona."""
    icon(root, "exchange", [
        "......bwwb......",
        "oooooobwwbooooo.",
        "ohhhhhhbbhhhhho.",
        "obbbbbbbbbbbbbo.",
        "obsssssssssssbo.",
        "obsttttsssgssbo.",
        "obssssssgsgssbo.",
        "obsttssgsgsssbo.",
        "obssssgsssrssbo.",
        "obstttsssssrsbo.",
        "obsssssssssssbo.",
        "obbbbbbbbbbbbbo.",
        "ohffffffffffhho.",
        "oooooooooooooo..",
        "oh..........ho..",
        "oo..........oo.."],
        {"o": (44, 28, 18), "h": (124, 84, 54), "b": (214, 164, 66), "w": (128, 38, 46), "s": (38, 46, 52), "t": (206, 214, 206),
         "g": (124, 220, 128), "r": (240, 124, 104), "f": (42, 100, 66)})


def book_icon(root):
    """Maklérska kniha 16×16: bordová väzba s mosadznými rohmi, na obale bridlicový štítok s rastúcim grafom."""
    rows = [
        "................",
        "..ooooooooooo...",
        ".obwwwwwwwwbbo..",
        ".odwwwwwwwwwbpo.",
        ".odwsssssssswpo.",
        ".odwssssssgswpo.",
        ".odwssssgssgwpo.",
        ".odwsggsgsssgpo.",
        ".odwgssgsssswpo.",
        ".odwsssssssswpo.",
        ".odwwwwwwwwwwpo.",
        ".odwwwbbbwwwwpo.",
        ".odbwwwwwwwwbpo.",
        ".obbbwwwwwwbbpo.",
        "..oooooooroooo..",
        "........rr......"]
    colors = {"o": (38, 16, 20), "w": (116, 34, 42), "d": (78, 18, 26), "b": (226, 178, 72), "s": (38, 46, 52), "g": (124, 220, 128),
              "p": (236, 222, 186), "r": (196, 44, 44)}
    icon(root, "broker_book", rows, colors)


def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 and not sys.argv[1].startswith("--") else ".").resolve()
    with_models = "--no-models" not in sys.argv
    bank.bank_models.MODELS = exchange_models.MODELS
    for name in exchange_models.MODELS:
        print(name, bank.build_model(root, name, with_models)[:300].replace("\n", " "))
    blockstate(root)
    board_icon(root)
    book_icon(root)


if __name__ == "__main__":
    main()
