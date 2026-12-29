#!/usr/bin/env python3
"""Dom pekárky Etely (docs/civilization/41): mestský dom `trade_house_c`, v ktorom je prestreté pre dvoch a hore je zamknutá detská izba.

Použitie: python3 tools/art/civ/etela.py   (po `mesto.py` a `zariadenie.py`; výsledok je vždy rovnaký)
Miesta stôp číta v hre `world/TaleService` z blokov plánu, nie z čísel.
"""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from detaily import load, save, RES

PID, NS = "trade_house_etela", "realms_civilization:"
STONE, WALL, DOOR = "minecraft:oak_planks", NS + "town_plaster_sky", "realms_economy:city_trade_door[facing=%s,half=%s,hinge=left,open=false,powered=false]"


def main():
    B = load("trade_house_c")
    put = B.__setitem__
    def name(c): return B.get(c, "air").split("[")[0].split(":")[-1]
    def clear(x0, x1, y0, y1, z0, z1):
        for c in [c for c in B if x0 <= c[0] <= x1 and y0 <= c[1] <= y1 and z0 <= c[2] <= z1]: del B[c]
    # Prízemie: stôl pre dvoch, jej stolička a oproti nízka
    clear(-3, 2, 0, 0, -5, -2)
    for x, side in ((-2, "east=true,north=false,set=0,south=false,west=false"), (-1, "east=false,north=false,set=0,south=false,west=true")): put((x, 0, -4), f"{NS}oak_table[{side}]")
    put((-1, 1, -4), NS + "place_setting[facing=west,full=true]"); put((-2, 1, -4), NS + "place_setting[facing=east,full=true]")
    put((0, 0, -4), NS + "oak_chair[facing=west]"); put((-3, 0, -4), NS + "low_chair[facing=east]")
    put((-3, 0, -2), NS + "height_marks[facing=east]"); B.pop((-3, 1, -2), None)
    # Za domom hrob s bielymi kvetmi
    for x in (-1, 0, 1): put((x, 0, -9), NS + "headstone[facing=north]" if x == 0 else "minecraft:white_tulip")
    # Poschodie: vpredu izba chlapca za stenou a zamknutými dverami, vzadu jej izba
    clear(-3, 1, 5, 7, -5, -1); clear(2, 3, 5, 7, -4, -1)
    for y in (5, 6, 7):
        for c in [(x, y, -4) for x in range(-3, 3)] + [(2, y, -3), (2, y, -2), (3, y, -2)]: put(c, WALL)
        put((4, y, -2), WALL)
    put((0, 5, -4), DOOR % ("north", "lower")); put((0, 6, -4), DOOR % ("north", "upper"))
    put((-3, 5, -3), NS + "child_bed[facing=east]"); put((-1, 6, -3), NS + "child_drawing[facing=south]"); put((0, 5, -1), NS + "wooden_horse[facing=west]")
    put((3, 5, -1), NS + "oak_wardrobe[facing=west,half=lower]"); put((3, 6, -1), NS + "oak_wardrobe[facing=west,half=upper]")
    put((-2, 5, -2), "minecraft:light_blue_carpet"); put((-1, 5, -2), "minecraft:light_blue_carpet")
    put((-3, 7, -2), "minecraft:lantern[hanging=true]")
    put((2, 5, -5), "minecraft:oak_fence[east=false,north=false,south=true,waterlogged=false,west=false]")
    put((-3, 7, -5), "minecraft:lantern[hanging=true]")
    # Jediná posteľ v dome je jej
    beds = [c for c, s in B.items() if "_bed[" in s and s.startswith("minecraft:")]
    assert len(beds) == 2, beds
    save(PID, B)
    row = next(l for l in (RES / "stavby.txt").read_text().splitlines() if l.startswith("trade_house_c ")).replace("trade_house_c", PID)
    stare = RES / "stare.txt"
    stare.write_text("\n".join([l for l in stare.read_text().splitlines() if l and not l.startswith(PID + " ")] + [row]) + "\n")
    print(PID, len(B), "blokov")


if __name__ == "__main__": main()
