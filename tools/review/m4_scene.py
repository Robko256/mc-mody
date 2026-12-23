"""Scéna snímok míľnika 4 (REVIEW_SCENE=m4): vydavateľstvo, stánok s plagátmi, holubník, príchod magnáta a šachový stôl podľa schváleného návrhu.

Riadky výstupu ako v m3_scene.py: príkaz Minecraftu, „PANEL blok x y z“, „EXCHANGE x z“ alebo „VIEW meno|popis|x|y|z|yaw|pitch“."""
import sys
from pathlib import Path

from scene_kit import *

def paper(x, y, z, s=.55): L.append(f'summon item_display {x} {Y + y} {z} {{item:{{id:"realms_economy:newspaper",count:1}},item_display:"fixed",transformation:{{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[{s}f,{s}f,{s}f]}},brightness:{{sky:15,block:12}}}}')

# vydavateľstvo
x = 0; room(x, -6, 10, "bricks", "spruce_planks"); panel("printing_press", x + 5, 0, -3)
for sx in (x + 1.8, x + 3.2, x + 6.9, x + 8.3): paper(sx, 3.05, -4.3, 1.35)
fill(x + 1, 3, -5, x + 9, 3, -5, "dark_oak_trapdoor[half=top,facing=south]"); fill(x + 1, 0, -5, x + 1, 1, -5, "bookshelf"); fill(x + 8, 0, -5, x + 9, 0, -5, "barrel[facing=up]"); b(x + 9, 1, -5, "barrel[facing=up]"); b(x + 8, 1, -5, "lantern"); b(x + 1, 0, -3, "white_wool"); b(x + 1, 0, -4, "white_wool"); b(x + 1, 1, -4, "white_wool")
person(x + 7.6, -1.5, 60, "librarian", 4); person(x + 2.3, -1.9, -70, "cartographer")
view("press/room", "Vydavateľstvo: tlačiarenský lis, na ktorom vychádzajú tvoje noviny", x + 5.4, 1.3, 1.6, 179, 7)
view("press/close", "Lis zblízka: hotové výtlačky, atrament a páka", x + 7.6, 1.2, -.2, 140, 18)
# stánok a plagáty
x = 40; cottage(x - 6, -6); cottage(x + 7, -7); tree_(x - 9, 1); tree_(x + 16, 1, 6); fill(x - 10, -1, 0, x + 18, -1, 6, "gravel"); panel("news_stand", x + 1, 0, 0); panel("poster_board", x + 6, 0, 0)
person(x + 3.9, 2.4, 140, "farmer"); person(x + 8.3, 2.6, 150, "mason", 2); person(x - 1.3, 2.2, 215, "weaponsmith", 2); b(x - 2, 0, 0, "barrel[facing=up]"); b(x - 2, 1, 0, "lantern")
view("kiosk/street", "Stánok s menom tvojich novín a tabuľa s plagátmi, ktoré si firmy zaplatili", x + 3.7, 2.1, 6.7, 180, 1)
view("kiosk/close", "Stánok zblízka: predavač a dnešné vydanie na pulte", x + 1.5, 1.2, 3.4, 180, 4)
# holubník
x = 80; cottage(x - 9, -3); tree_(x + 6, -6, 6); tree_(x + 9, -2); panel("dovecote", x + 2, 0, 1); fill(x - 2, -1, 3, x + 8, -1, 5, "dirt_path"); b(x + 5, 0, 1, "hay_block"); b(x + 4, 0, -1, "azalea"); b(x, 0, 0, "flowering_azalea"); person(x + 7.3, 1.8, 100, "nitwit", 1)
view("dovecote/yard", "Holubník: s licenciou prinesie správu o deň skôr, než ju vie mesto", x + 2.4, 2.3, 7.6, 178, 0)
# magnát s kočom (postavy a koč pridá hra)
x = 120; cottage(x - 8, -4); cottage(x + 4, -5); tree_(x - 11, 3); tree_(x + 16, 2, 6); fill(x - 12, -1, 1, x + 18, -1, 7, "gravel")
view("magnate/coach", "Magnát prišiel kočom s ponukou na tvoju firmu; hovorí sa s ním klikom", x + 2.2, 1.9, 9.9, 180, 1)
view("magnate/close", "Magnát na koberci so strážou", x + 4.2, 1.3, 7.6, 172, 6)
# šachový stôl
x = 160; room(x, -6, 10, "stripped_dark_oak_wood", "polished_blackstone_bricks"); fill(x + 2, 0, -5, x + 8, 0, 1, "purple_carpet"); fill(x + 1, 4, -5, x + 9, 4, 3, "air"); fill(x + 1, 5, -1, x + 9, 5, 3, "air"); fill(x + 4, 0, -3, x + 6, 0, -3, "air"); panel("chess_table", x + 5, 0, -3)
fill(x + 1, 0, -5, x + 1, 2, -5, "bookshelf"); fill(x + 9, 0, -5, x + 9, 2, -5, "bookshelf"); b(x + 5, 0, -5, "dark_oak_stairs[facing=north]"); b(x + 3, 0, -5, "gold_block"); b(x + 7, 0, -5, "gold_block"); b(x + 3, 1, -5, "candle[candles=4,lit=true]"); b(x + 7, 1, -5, "candle[candles=4,lit=true]")
view("chess/room", "Šachový stôl: svetlé figúrky sú tvoje banky, firmy a noviny, tmavé súperi", x + 5.5, 2.75, .1, 180, 44)
view("chess/board", "Doska zblízka: kráľ si ty, figúrky pribúdajú s podielom v meste", x + 5.5, 1.6, -.9, 180, 38)
# len na otvorenie okien
panel("printing_press", 200, 0, 0); L.append("EXCHANGE 212 0"); panel("news_stand", 225, 0, 0)
Path(sys.argv[1]).write_text("\n".join(L), encoding="utf-8")
