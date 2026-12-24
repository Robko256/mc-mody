#!/usr/bin/env python3
"""Civilization C7: model, textúra a recept strážneho stanovišťa (stojan so zbraňami, štít a kniha hlásení).

Použitie: python3 tools/art/civ/bloky_c7.py   (deterministické, žiadne cudzie aktíva; spúšťať po bloky_c6.py)
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
import bloky_c2 as c2
import bloky_c5 as c5
import bloky_c6 as c6
from bloky_c2 import bm, post, board, solid

STEEL = [(176, 180, 188), (160, 165, 174), (190, 194, 202)]


def shield(face, f, c):
    """Červeno-krémový štít s mosadzným kovaním."""
    f.noise(c6.RED)
    if face != "north": return
    for x in range(f.w):
        for y in range(f.h):
            if (x < f.w // 2) != (y < f.h // 2): f.put(x, y, c6.CREAM[(x + y) % 2])
            if x in (0, f.w - 1) or y in (0, f.h - 1): f.put(x, y, bm.BRASS[0])


def guard_post():
    spears = [q for i, x in enumerate((1.6, 4.2, 11.2, 13.8)) for q in ((f"shaft_{i}", [x, 1, 11.4], [x + .7, 25, 12.1], post, None), (f"tip_{i}", [x - .3, 25, 11.2], [x + 1, 28.4, 12.3], solid(*STEEL), None))]
    return [("base", [0, 0, 3], [16, 2, 15], board, None), ("back", [0, 2, 13], [16, 22, 14.4], board, None), ("cap", [-.4, 22, 12.4], [16.4, 23.4, 15], post, None),
            ("post_l", [0, 2, 10.6], [1.2, 22, 13], post, None), ("post_r", [14.8, 2, 10.6], [16, 22, 13], post, None), ("rail", [1.2, 16, 10.8], [14.8, 17.2, 11.4], post, None), ("rail_b", [1.2, 5, 10.8], [14.8, 6.2, 11.4], post, None), *spears,
            ("shield", [5.4, 8, 10], [10.6, 15.6, 10.9], shield, None), ("boss", [7.2, 11, 9.4], [8.8, 12.6, 10], solid(*bm.BRASS), None),
            ("desk", [1, 9, 3.4], [6.6, 10, 9], board, None), ("leg", [3, 2, 5.4], [4.6, 9, 7], post, None), ("book", [1.6, 10, 4], [6, 10.8, 8.4], solid(*c6.RED), None), ("pages", [1.9, 10.8, 4.3], [5.7, 11.2, 8.1], solid(*c6.PAPER), None),
            ("anvil", [10, 2, 4.4], [14.6, 6.4, 8.8], post, None), ("helm", [10.6, 6.4, 4.8], [14, 9.6, 8.4], solid(*STEEL), None), ("rim", [10.2, 6.4, 4.4], [14.4, 7.2, 8.8], c5.iron, None), ("crest", [12, 9.6, 4.8], [12.7, 11, 8.6], solid(*c6.RED), None)]


def main():
    c6.MODELS = {"guard_post": (guard_post, 4701, "back")}
    c6.c2 = type("Bez", (), {"recipe": staticmethod(lambda *a: None)})   # recepty C6 už existujú
    c6.main()
    c2.recipe("guard_post", ["ISI", "PBP", "PPP"], {"I": "minecraft:iron_ingot", "S": "minecraft:stick", "B": "minecraft:book", "P": "#minecraft:planks"}, "minecraft:iron_ingot")


if __name__ == "__main__": main()
