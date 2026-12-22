"""Scéna snímok míľnika 2 (REVIEW_SCENE=m2): domy, miestnosti a obchodná stanica so skutočnými blokmi modu.

Riadky výstupu: príkaz Minecraftu, „PANEL blok x y z smer“ (veľký blok) alebo „VIEW meno|popis|x|y|z|yaw|pitch“."""
import sys
from pathlib import Path

L = []
Y = -60
def b(x, y, z, s): L.append(f"setblock {x} {Y + y} {z} minecraft:{s}")
def fill(x0, y0, z0, x1, y1, z1, s): L.append(f"fill {x0} {Y + y0} {z0} {x1} {Y + y1} {z1} minecraft:{s}")
def panel(block, x, y, z, facing="south"): L.append(f"PANEL {block} {x} {Y + y} {z} {facing}")
def wall(block, x, y, z, **state): b2 = ",".join(["facing=south"] + [f"{k}={v}" for k, v in state.items()]); L.append(f"setblock {x} {Y + y} {z} realms_economy:{block}[{b2}]")
def mob(kind, x, z, yaw, extra=""): L.append(f"summon {kind} {x} {Y} {z} {{NoAI:1b,Silent:1b,Rotation:[{yaw}f,0f]{extra}}}")
def view(name, title, x, y, z, yaw, pitch): L.append(f"VIEW {name}|{title}|{x}|{Y + y}|{z}|{yaw}|{pitch}")

def cottage(x, z):
    """Hrázdený dom 9×7, predok na juh (z)."""
    fill(x, 0, z - 6, x + 8, 0, z, "stone_bricks"); fill(x, 1, z - 6, x + 8, 4, z, "white_terracotta"); fill(x + 1, 0, z - 5, x + 7, 4, z - 1, "air"); fill(x + 1, -1, z - 5, x + 7, -1, z - 1, "spruce_planks")
    for px in (x, x + 4, x + 8):
        for pz in (z, z - 6): fill(px, 0, pz, px, 4, pz, "dark_oak_log")
    fill(x, 4, z, x + 8, 4, z, "dark_oak_log[axis=x]"); fill(x, 4, z - 6, x, 4, z, "dark_oak_log[axis=z]"); fill(x + 8, 4, z - 6, x + 8, 4, z, "dark_oak_log[axis=z]")
    for i in range(5):
        fill(x - 1, 5 + i - 1, z + 1 - i, x + 9, 5 + i - 1, z + 1 - i, "spruce_stairs[facing=north]"); fill(x - 1, 5 + i - 1, z - 7 + i, x + 9, 5 + i - 1, z - 7 + i, "spruce_stairs[facing=south]")
        if i:
            for gx in (x, x + 8): fill(gx, 4 + i, z - 6 + i, gx, 4 + i, z - i, "white_terracotta")
    fill(x - 1, 8, z - 3, x + 9, 8, z - 3, "spruce_slab[type=top]")
    fill(x + 1, 2, z, x + 2, 3, z, "glass_pane[east=true,west=true]"); fill(x + 6, 2, z, x + 7, 3, z, "glass_pane[east=true,west=true]")
    b(x + 4, 0, z, "spruce_door[half=lower,facing=north]"); b(x + 4, 1, z, "spruce_door[half=upper,facing=north]")
    for fx in (x + 1, x + 2, x + 6, x + 7): b(fx, 1, z + 1, "spruce_trapdoor[half=top,facing=south,open=false]"); b(fx, 0, z + 1, "flowering_azalea" if fx % 2 else "azalea")
    b(x + 3, 3, z + 1, "wall_torch[facing=south]")
    fill(x + 3, -1, z + 1, x + 5, -1, z + 9, "dirt_path")
def room(x, z, w, wall="stripped_dark_oak_wood", floor="polished_andesite", trim="dark_oak_planks", ceil="spruce_planks", rug=None):
    """Miestnosť so stropom, trámami a lampášmi; predná stena je za kamerou."""
    fill(x, -1, z, x + w, -1, z + 9, floor); fill(x, 0, z, x + w, 4, z, wall); fill(x, 0, z, x, 4, z + 9, wall); fill(x + w, 0, z, x + w, 4, z + 9, wall); fill(x, 0, z + 9, x + w, 4, z + 9, wall)
    fill(x, 0, z, x + w, 0, z, trim); fill(x, 0, z, x, 0, z + 9, trim); fill(x + w, 0, z, x + w, 0, z + 9, trim); fill(x, 5, z, x + w, 5, z + 9, ceil)
    for bz in (z + 2, z + 5): fill(x + 1, 4, bz, x + w - 1, 4, bz, "dark_oak_log[axis=x]")
    for lx in (x + 2, x + w - 2): b(lx, 3, z + 5, "lantern[hanging=true]"); b(lx, 3, z + 2, "lantern[hanging=true]")
    fill(x + 1, 3, z + 8, x + w - 1, 3, z + 8, "light[level=15]"); fill(x + 1, 3, z + 4, x + w - 1, 3, z + 4, "light[level=14]")
    if rug: fill(x + 3, 0, z + 3, x + w - 3, 0, z + 7, rug)
def tree_(x, z, h=5):
    fill(x - 2, h - 2, z - 2, x + 2, h - 1, z + 2, "oak_leaves[persistent=true]"); fill(x - 1, h, z - 1, x + 1, h + 1, z + 1, "oak_leaves[persistent=true]"); fill(x, 0, z, x, h - 1, z, "oak_log")

# poisťovňa: poistený dom, dom po výbuchu, kancelária
cottage(0, 0); wall("insurance_plaque", 5, 2, 1); cottage(-13, -5); cottage(15, -8); tree_(11, 3); tree_(-3, 3, 6); fill(-14, -1, 9, 16, -1, 10, "dirt_path")
view("insurance/house", "Poistený dom má pri dverách značku poisťovne", 5.4, 1.0, 7.4, 176, 0)
cottage(24, 0); wall("insurance_plaque", 27, 2, 1); tree_(36, 3); tree_(20, 2, 6); fill(22, -1, 9, 38, -1, 10, "dirt_path")
view("insurance/damage", "Creeper: likvidátor zapisuje škodu, trosky dymia, okolo je páska a na značke ŠKODA", 30.4, 1.0, 8.6, 182, 0)
view("insurance/repair", "Stavbári poisťovne vracajú dom blok po bloku: lešenie, materiál a páska", 30.4, 1.0, 8.6, 182, 0)
room(48, -6, 10, "spruce_planks", "dark_oak_planks", rug="blue_carpet"); panel("insurance_table", 53, 0, -2)
for x in (50, 51, 55, 56): fill(x, 1, -5, x, 3, -5, "bookshelf")
fill(50, 0, -5, 51, 0, -5, "barrel"); fill(55, 0, -5, 56, 0, -5, "barrel"); b(49, 2, -5, "wall_torch[facing=south]"); b(57, 2, -5, "wall_torch[facing=south]")
wall("insurance_plaque", 53, 2, -5); mob("villager", 50.6, -2.6, -60, ',VillagerData:{profession:"minecraft:cartographer",level:4,type:"minecraft:plains"}')
view("insurance/table", "Mapový stôl poisťovne: mesto v malom, horiaci dom je škoda", 53.6, .7, .7, 172, 34)
# holding
room(72, -6, 10, "stripped_dark_oak_wood", "polished_blackstone_bricks"); fill(75, 0, -3, 79, 0, 2, "red_carpet"); panel("holding_tree", 77, 0, -4); panel("holding_portrait", 73, 1, -5); panel("holding_portrait", 81, 1, -5)
for x in (73, 81): b(x, 0, -5, "chiseled_bookshelf")
mob("villager", 80.9, -1.2, 40, ',VillagerData:{profession:"minecraft:librarian",level:5,type:"minecraft:plains"}')
view("holding/tree", "Strom holdingu: každá vetva je dcéra, listy ukazujú, ako sa jej darí", 77.5, .0, 1.2, 180, -3)
room(95, -6, 10, "stripped_dark_oak_wood", "polished_blackstone_bricks"); panel("holding_portrait", 98, 1, -5); panel("holding_portrait", 101, 1, -5); L.append(f"OPEN 101 {Y + 1} -5")
b(96, 2, -5, "wall_torch[facing=south]"); b(104, 2, -5, "wall_torch[facing=south]"); b(103, 0, -5, "barrel")
view("holding/safe", "Portrét zakladateľa: po kliknutí sa odklopí a za ním je trezor", 100, .2, -1.4, 180, 5)
# register
room(120, -6, 10, "stone_bricks", "polished_andesite", "polished_deepslate"); panel("credit_register", 124, 0, -5); b(122, 0, -5, "polished_deepslate"); b(122, 1, -5, "lantern"); fill(127, 0, -5, 129, 0, -5, "barrel"); b(128, 1, -5, "lantern")
fill(127, 1, -5, 127, 2, -5, "bookshelf"); fill(129, 1, -5, 129, 2, -5, "bookshelf"); mob("villager", 128.4, -3.6, 40, ',VillagerData:{profession:"minecraft:librarian",level:3,type:"minecraft:plains"}')
view("register/cabinet", "Kartotéka úverového registra", 125.2, .2, -.4, 178, 4)
cottage(144, 0); fill(145, 0, 1, 152, 1, 1, "air"); fill(145, 2, 0, 146, 3, 0, "white_terracotta"); fill(150, 2, 0, 151, 3, 0, "white_terracotta")
for i, x in ((1, 146), (2, 147), (3, 149)): wall("reminder_letter", x, 1, 1, level=i)
fill(145, 1, 0, 147, 1, 0, "stone_bricks")
view("register/letters", "Upomienky na dome dlžníka: jedna, dve a tri pečate", 147.9, .0, 4.0, 180, 2)
# obchodná stanica
fill(166, -1, -5, 186, -1, 6, "dirt_path"); fill(166, -1, -5, 170, -1, 6, "gravel"); cottage(176, -8)
panel("trade_cart", 175, 0, -1); panel("trade_signpost", 181, 0, 1); panel("trade_board", 170, 0, 0); tree_(164, -6); tree_(189, -5, 6)
mob("horse", 172.6, -1.4, 90, ',Tame:1b,Variant:3'); mob("villager", 178.2, .8, 30, ',VillagerData:{profession:"minecraft:leatherworker",level:3,type:"minecraft:plains"}')
fill(178, 0, -4, 179, 0, -4, "barrel[facing=up]"); b(182, 0, -3, "hay_block"); b(183, 0, -3, "hay_block"); b(183, 1, -3, "hay_block")
view("trade/station", "Obchodná stanica: tabuľa príchodov, voz s tovarom a smerovník do dvoch miest", 175.6, 1.2, 7.4, 180, 2)
view("trade/station_away", "Voz je na ceste: na mieste ostala rampa a debny, tabuľa ukazuje, kedy príde", 173.4, .6, 6.0, 180, 2)
# obhliadka
X = 212
fill(X - 1, -1, -7, X + 11, -1, 1, "coarse_dirt"); fill(X, 0, -6, X + 7, 3, -6, "stone_bricks"); fill(X, 0, -6, X, 3, 0, "stone_bricks"); fill(X + 7, 0, -6, X + 7, 3, 0, "stone_bricks")
for i in range(5): fill(X - 1 + i, 4 + i, -7, X - 1 + i, 4 + i, 1, "spruce_stairs[facing=east]"); fill(X + 8 - i, 4 + i, -7, X + 8 - i, 4 + i, 1, "spruce_stairs[facing=west]")
for i in range(1, 4): fill(X + i, 3 + i, -6, X + 7 - i, 3 + i, -6, "spruce_planks")
for px in (X, X + 7): fill(px, 0, 0, px, 3, 0, "dark_oak_log")
fill(X, 4, 0, X + 7, 4, 0, "dark_oak_log[axis=x]"); fill(X + 1, 0, -5, X + 2, 1, -4, "barrel"); fill(X + 4, 0, -5, X + 6, 0, -4, "hay_block"); b(X + 1, 0, -2, "chest[facing=east]")
fill(X + 9, 0, 0, X + 11, 0, 2, "stone_bricks"); b(X + 10, 0, 1, "water"); tree_(X - 5, -3); tree_(X + 15, -5, 6)
fill(X + 9, 3, 0, X + 11, 3, 2, "spruce_slab")
for dx, dz in ((9, 0), (11, 0), (9, 2), (11, 2)): b(X + dx, 1, dz, "dark_oak_fence"); b(X + dx, 2, dz, "dark_oak_fence")
mob("villager", X + 1.6, 2.6, -40, ',VillagerData:{profession:"minecraft:cartographer",level:3,type:"minecraft:plains"}')
view("insurance/survey", "Obhliadka so zápisníkom: farebné rámy a prirážky priamo na stavbe", X + 5.4, 2.2, 11.5, 180, -4)
Path(sys.argv[1]).write_text("\n".join(L), encoding="utf-8")
