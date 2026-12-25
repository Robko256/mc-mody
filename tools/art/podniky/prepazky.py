#!/usr/bin/env python3
"""Samostatné prepážky (pokladňa CB, Mestská banka, pobočka banky hráča) v rovnakom vzhľade ako prepážky v stavbách.

Jeden blok = jeden diel: dubový pult s kazetou, mramorová doska a mosadzná mreža s okienkom. Diely vedľa seba plynulo nadväzujú.
Použitie: python3 tools/art/podniky/prepazky.py (prepíše modely a textúry v zdrojoch modu; predok hľadí na sever)."""
import json, sys
from pathlib import Path
from lib import *

RES = Path(__file__).resolve().parents[3] / "economy/src/main/resources/assets/realms_economy"


def module(f, brand, sign):
    f.box(0, 0, 3, 16, 2, 14, "marble_dark"); f.box(0, 2, 4, 16, 15, 13, DOK)
    f.box(2, 4, 13, 14, 13, 13.8, SPR); f.box(3.5, 5.5, 13.8, 12.5, 11.5, 14.3, brand)
    f.box(0, 14, 2, 16, 15, 14.6, "gold_dark"); f.box(0, 15, 1, 16, 18, 16, "marble")
    for x in (0, 14.6): f.box(x, 18, 6.4, x + 1.4, 29, 8.6, "gold")
    f.box(0, 28.4, 5.2, 16, 29.2, 9.8, "gold_dark"); f.box(0, 29.2, 5.6, 16, 31.2, 9.4, SPR); f.box(0, 31.2, 5.2, 16, 32, 9.8, "gold")
    for a, b in ((1.4, 3), (13, 14.6)): f.box(a, 18, 7.2, b, 28.4, 7.8, "glass")
    for x in (3, 12): f.box(x, 18, 6.8, x + 1, 27, 8.2, "gold_dark")
    f.box(1.4, 26.2, 6.6, 14.6, 27, 8.4, "gold")
    f.box(9, 18, 10.5, 13, 18.5, 15, "note"); f.box(3.4, 18, 11, 6, 20, 13.6, "gold_lit")
    if sign == "euro":                                    # razená minca na kazete
        for a, b, c, d in ((6, 6.2, 10.6, 7), (6, 10, 10.6, 10.8), (5.2, 7, 6.2, 10), (4.6, 7.4, 9, 8.1), (4.6, 8.9, 9, 9.6)): f.box(a, b, 14.3, c, d, 14.8, "gold_lit")
    elif sign == "crown":
        f.box(5, 6.4, 14.3, 11, 7.8, 14.8, "gold_lit")
        for x in (5, 7.4, 9.8): f.box(x, 7.8, 14.3, x + 1.2, 10.4, 14.8, "gold_lit")
    else:                                                 # dom mesta
        f.box(5.4, 6.2, 14.3, 10.6, 8.8, 14.8, "gold_lit"); f.box(6.6, 8.8, 14.3, 9.4, 10.2, 14.8, "gold_lit"); f.box(7.5, 10.2, 14.3, 8.5, 11, 14.8, "gold_lit")
    # strana úradníka: zásuvky a knihy
    for x in (1.5, 8.5): f.box(x, 9, 3.4, x + 6, 13, 4, SPR); f.box(x + 2.4, 10.6, 2.9, x + 3.6, 11.4, 3.4, "gold")
    f.box(2, 18, 2, 6, 19.4, 5.4, "leather"); f.box(9, 18, 2, 14, 18.4, 5, "paper")


def main():
    made = {}
    for name, brand, sign in (("central_bank_counter", "blue", "crown"), ("bank_counter", "burg", "city"), ("player_bank_branch", "green", "euro")):
        kit.boxes.clear(); THEME.clear()
        module(Frame(0, 0, 0, "n"), brand, sign)
        els = []
        for x0, y0, z0, x1, y1, z1, tex, em, rot, _ in kit.boxes:
            a, e = (x0, y0, z0), (x1, y1, z1)
            els.append((a, e, json.dumps({f: (kit._uv(f, a, e), tex) for f in ("north", "south", "east", "west", "up", "down")}), em, None))
        m = kit._model(els)
        made.update({t.split("/")[-1]: 1 for t in m["textures"].values() if "block/cb/" in t})
        m["textures"] = {k: t.replace("block/cb/", "block/counter/") for k, t in m["textures"].items()}
        m["textures"]["particle"] = "minecraft:block/dark_oak_planks"
        m["parent"] = "block/block"
        m["display"] = {"gui": {"rotation": [30, 225, 0], "translation": [0, -2.6, 0], "scale": [.44] * 3}, "ground": {"translation": [0, 3, 0], "scale": [.22] * 3}, "fixed": {"translation": [0, -4, 0], "scale": [.44] * 3},
                        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2, 0], "scale": [.32] * 3}, "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [.34] * 3}}
        (RES / f"models/block/{name}.json").write_text(json.dumps(m, separators=(",", ":")))
    d = RES / "textures/block/counter"
    kit.make_textures(d)
    for f in d.glob("*.png"):
        if f.stem not in made: f.unlink()


main()
