#!/usr/bin/env python3
"""Návrh budovy Centrálnej banky (CB) – verzia 2 podľa referencií zakladateľa (21.12.2026).

Stredoveká/renesančná banka s dušou: kamenné prízemie, hrázdené poschodie, strmá bridlicová strecha,
vstupná veža s hodinami a ihlanom, dve nárožné vežičky so zástavami. Vnútri dvojpodlažná sála s galériou,
veľkým lustrom, prepážkami CB za mrežami, trezorom so zlatom, lavicami, knihami a rastlinami.
CB sa stavia automaticky (zakladateľ 21.12.), hráč nič nedodáva.

Výstup: economy/review/cb_building.txt – riadky „x y z blok“ alebo „x y z summon:<entita> <nbt>“
(relatívne od rohu stavby), economy/review/cb_building.json – súhrn blokov.
Súradnice: x 0..20 (západ → východ), z 0 (zadná strana) .. 19 (schody), y 0 = podlaha na teréne.
"""
import json
from collections import Counter
from pathlib import Path

blocks: dict[tuple[int, int, int], str] = {}
entities: list[str] = []


def put(x, y, z, s):
    blocks[(x, y, z)] = s


def box(x0, y0, z0, x1, y1, z1, s):
    for x in range(min(x0, x1), max(x0, x1) + 1):
        for y in range(min(y0, y1), max(y0, y1) + 1):
            for z in range(min(z0, z1), max(z0, z1) + 1):
                put(x, y, z, s)


def clear(x0, y0, z0, x1, y1, z1):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                blocks.pop((x, y, z), None)


def stone(x, y, z):
    """Kamenné tehly s pár machovými a popraskanými (deterministicky)."""
    h = (x * 73856093 ^ y * 19349663 ^ z * 83492791) % 100
    if h < 9 and y < 4:
        return "minecraft:mossy_stone_bricks"
    return "minecraft:cracked_stone_bricks" if h < 15 else "minecraft:stone_bricks"


X0, X1, Z0, Z1 = 0, 20, 2, 14      # hlavné teleso
GF, BAND, UF, TOPB = 6, 7, 12, 13  # prízemie do y6, rímsa y7, poschodie y8–12, trám y13
CX = 10

# ---------------------------------------------------------------- podlaha
for x in range(X0, X1 + 1):
    for z in range(Z0, Z1 + 1):
        edge = x in (X0 + 1, X1 - 1) or z in (Z0 + 1, Z1 - 1)
        put(x, 0, z, "minecraft:spruce_planks" if edge else ("minecraft:calcite" if (x + z) % 2 == 0 else "minecraft:polished_deepslate"))


# ---------------------------------------------------------------- obvodové steny
def wall(x, z, axis):
    put(x, 0, z, "minecraft:cobbled_deepslate")
    for y in range(1, GF + 1):
        put(x, y, z, stone(x, y, z))
    put(x, BAND, z, f"minecraft:dark_oak_log[axis={axis}]")
    for y in range(BAND + 1, UF + 1):
        put(x, y, z, "minecraft:calcite")
    put(x, TOPB, z, f"minecraft:dark_oak_log[axis={axis}]")


for x in range(X0, X1 + 1):
    wall(x, Z0, "x")
    wall(x, Z1, "x")
for z in range(Z0, Z1 + 1):
    wall(X0, z, "z")
    wall(X1, z, "z")
# hrázdenie: stĺpiky na poschodí
for x in (X0, 4, 7, 13, 16, X1):
    for z in (Z0, Z1):
        box(x, BAND + 1, z, x, UF, z, "minecraft:stripped_dark_oak_log[axis=y]")
for z in (Z0, 6, 10, Z1):
    for x in (X0, X1):
        box(x, BAND + 1, z, x, UF, z, "minecraft:stripped_dark_oak_log[axis=y]")
# nárožné kvádre
for x in (X0, X1):
    for z in (Z0, Z1):
        box(x, 1, z, x, GF, z, "minecraft:polished_andesite")


def window_low(x, z, face):
    box(x, 2, z, x, 5, z, "minecraft:glass_pane")
    put(x, 6, z, "minecraft:chiseled_stone_bricks")
    out = z + 1 if face == "south" else z - 1
    put(x, 1, out, "minecraft:stone_brick_slab[type=top]")
    put(x, 2, out, "minecraft:potted_red_tulip" if x % 2 else "minecraft:potted_azure_bluet")


def window_up(x, z, face):
    box(x, 9, z, x, 11, z, "minecraft:glass_pane")
    out = z + 1 if face == "south" else z - 1
    put(x, 8, out, f"minecraft:spruce_trapdoor[facing={face},half=top]")
    put(x, 9, out, "minecraft:flowering_azalea_leaves[persistent=true]")


for x in (2, 5, 15, 18):
    window_low(x, Z1, "south")
    window_low(x, Z0, "north")
for x in (2, 5, 9, 11, 15, 18):
    window_up(x, Z0, "north")
for x in (2, 5, 15, 18):
    window_up(x, Z1, "south")
for z in (4, 8, 12):
    for x in (X0, X1):
        box(x, 2, z, x, 5, z, "minecraft:glass_pane")
        box(x, 9, z, x, 11, z, "minecraft:glass_pane")

# ---------------------------------------------------------------- strecha (strmá, hrebeň pozdĺž x)
RIDGE_Y = TOPB + 1 + 6
for i in range(7):
    y = TOPB + 1 + i
    for x in range(X0 - 1, X1 + 2):
        put(x, y, Z1 + 1 - i, "minecraft:deepslate_tile_stairs[facing=north]")
        put(x, y, Z0 - 1 + i, "minecraft:deepslate_tile_stairs[facing=south]")
for x in range(X0 - 1, X1 + 2):
    put(x, RIDGE_Y, 8, "minecraft:deepslate_tile_slab[type=bottom]")
    put(x, RIDGE_Y - 1, 8, "minecraft:deepslate_tiles")
# štíty na bokoch: hrázdené trojuholníky
for i in range(6):
    y = TOPB + 1 + i
    for z in range(Z0 + i, Z1 - i + 1):
        for x in (X0, X1):
            put(x, y, z, "minecraft:stripped_dark_oak_log[axis=y]" if z == 8 else "minecraft:calcite")
for x in (X0, X1):
    put(x, TOPB + 3, 8, "minecraft:glass_pane")
# vikiere na prednej strane strechy
for dx in (4, 16):
    for y in range(TOPB + 1, TOPB + 4):
        for x in (dx - 1, dx + 1):
            put(x, y, Z1 - 1, "minecraft:calcite")
        clear(dx, y, Z1 - 1, dx, y, Z1)
    box(dx, TOPB + 1, Z1 - 1, dx, TOPB + 2, Z1 - 1, "minecraft:glass_pane")
    put(dx - 2, TOPB + 4, Z1 - 1, "minecraft:deepslate_tile_stairs[facing=east]")
    put(dx - 1, TOPB + 4, Z1 - 1, "minecraft:deepslate_tile_stairs[facing=east]")
    put(dx, TOPB + 4, Z1 - 1, "minecraft:deepslate_tiles")
    put(dx, TOPB + 5, Z1 - 1, "minecraft:deepslate_tile_slab[type=bottom]")
    put(dx + 1, TOPB + 4, Z1 - 1, "minecraft:deepslate_tile_stairs[facing=west]")
    put(dx + 2, TOPB + 4, Z1 - 1, "minecraft:deepslate_tile_stairs[facing=west]")
# komín
box(17, TOPB + 4, 5, 17, RIDGE_Y + 2, 5, "minecraft:bricks")
put(17, RIDGE_Y + 3, 5, "minecraft:campfire[lit=false]")

# ---------------------------------------------------------------- vstupná veža s hodinami
TX0, TX1, TZ0, TZ1 = 8, 12, 12, 17
TTOP = 22
clear(TX0, 1, TZ0, TX1, RIDGE_Y + 1, TZ1)
for y in range(0, TTOP + 1):
    for x in range(TX0, TX1 + 1):
        for z in range(TZ0, TZ1 + 1):
            corner = x in (TX0, TX1) and z in (TZ0, TZ1)
            if x in (TX0, TX1) or z in (TZ0, TZ1):
                if y == 0:
                    s = "minecraft:cobbled_deepslate"
                elif y <= 14:
                    s = "minecraft:polished_andesite" if corner else stone(x, y, z)
                elif y in (15, 21):
                    s = "minecraft:dark_oak_log[axis=y]" if corner else "minecraft:dark_oak_planks"
                else:
                    s = "minecraft:dark_oak_log[axis=y]" if corner else "minecraft:calcite"
                put(x, y, z, s)
            elif y == 0:
                put(x, y, z, "minecraft:spruce_planks")
# prechod z veže do haly
clear(TX0 + 1, 1, TZ0, TX1 - 1, 5, Z1)
# portál: oblúk a trojkrídlové dvere
clear(CX - 1, 1, TZ1, CX + 1, 5, TZ1)
for x, hinge in ((CX - 1, "left"), (CX, "right"), (CX + 1, "right")):
    put(x, 1, TZ1, f"minecraft:dark_oak_door[facing=north,half=lower,hinge={hinge}]")
    put(x, 2, TZ1, f"minecraft:dark_oak_door[facing=north,half=upper,hinge={hinge}]")
    put(x, 3, TZ1, "minecraft:dark_oak_planks")
put(CX - 1, 4, TZ1, "minecraft:stone_brick_stairs[facing=east,half=top]")
put(CX + 1, 4, TZ1, "minecraft:stone_brick_stairs[facing=west,half=top]")
put(CX, 4, TZ1, "minecraft:dark_oak_planks")
put(CX, 5, TZ1, "minecraft:chiseled_stone_bricks")
put(CX, 8, TZ1 + 1, "minecraft:blue_wall_banner[facing=south]")
box(CX, 10, TZ1, CX, 12, TZ1, "minecraft:glass_pane")
for x in (TX0, TX1):
    box(x, 9, 15, x, 11, 15, "minecraft:glass_pane")
# hodiny na troch stranách: ciferník a skutočné hodiny v ráme
for face, (fx, fz) in {"south": (CX, TZ1), "east": (TX1, 15), "west": (TX0, 15)}.items():
    for d in (-1, 0, 1):
        for dy in (-1, 0, 1):
            s = "minecraft:smooth_quartz" if (d or dy) else "minecraft:gold_block"
            if face == "south":
                put(fx + d, 18 + dy, fz, s)
            else:
                put(fx, 18 + dy, fz + d, s)
    ox, oz, facing = {"south": (0, 1, 3), "east": (1, 0, 5), "west": (-1, 0, 4)}[face]
    entities.append(f"{fx + ox} 18 {fz + oz} summon:item_frame {{Facing:{facing}b,Fixed:1b,Invisible:1b,Item:{{id:\"minecraft:clock\",count:1}}}}")
# ochodza a ihlan
for x in range(TX0 - 1, TX1 + 2):
    for z in range(TZ0 - 1, TZ1 + 2):
        if x in (TX0 - 1, TX1 + 1) or z in (TZ0 - 1, TZ1 + 1):
            put(x, TTOP, z, "minecraft:dark_oak_slab[type=top]")
            put(x, TTOP + 1, z, "minecraft:dark_oak_fence")
y = TTOP + 1
for inset, kind in ((0, "stairs"), (0, "full"), (1, "stairs"), (1, "full"), (2, "stairs")):
    xa, xb, za, zb = TX0 + inset, TX1 - inset, TZ0 + inset, TZ1 - inset
    for x in range(xa, xb + 1):
        for z in range(za, zb + 1):
            on_edge = x in (xa, xb) or z in (za, zb)
            if kind == "full" or not on_edge:
                put(x, y, z, "minecraft:deepslate_tiles")
            else:
                f = "north" if z == zb else "south" if z == za else "west" if x == xb else "east"
                put(x, y, z, f"minecraft:deepslate_tile_stairs[facing={f}]")
    y += 1
for i in range(3):
    put(CX, y + i, 14, "minecraft:deepslate_tiles")
    put(CX, y + i, 15, "minecraft:deepslate_tiles")
put(CX, y + 3, 14, "minecraft:dark_oak_fence")
put(CX, y + 4, 14, "minecraft:dark_oak_fence")
put(CX, y + 5, 14, "minecraft:blue_banner[rotation=4]")

# ---------------------------------------------------------------- nárožné vežičky so zástavami
for cx in (X0, X1):
    cz = Z1
    for y in range(0, 17):
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                corner = dx and dz
                if y == 0:
                    s = "minecraft:cobbled_deepslate"
                elif y <= 12:
                    s = "minecraft:polished_andesite" if corner else stone(cx + dx, y, cz + dz)
                elif y == 13:
                    s = "minecraft:dark_oak_planks"
                else:
                    s = "minecraft:dark_oak_log[axis=y]" if corner else "minecraft:calcite"
                put(cx + dx, y, cz + dz, s)
    for dx, dz in ((0, 1), (1, 0), (-1, 0)):
        box(cx + dx, 14, cz + dz, cx + dx, 15, cz + dz, "minecraft:glass_pane")
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            f = "north" if dz == 1 else "south" if dz == -1 else ("west" if dx == 1 else "east")
            put(cx + dx, 17, cz + dz, "minecraft:deepslate_tiles" if not (dx or dz) else f"minecraft:deepslate_tile_stairs[facing={f}]")
    box(cx, 18, cz, cx, 20, cz, "minecraft:deepslate_tiles")
    put(cx, 21, cz, "minecraft:dark_oak_fence")
    put(cx, 22, cz, "minecraft:blue_banner[rotation=4]")

# ---------------------------------------------------------------- schody, lampy, bankomaty, záhon
box(TX0 - 1, 0, 18, TX1 + 1, 0, 18, "minecraft:stone_bricks")
box(TX0 - 1, 0, 19, TX1 + 1, 0, 19, "minecraft:stone_brick_stairs[facing=north]")
for x in (TX0 - 1, TX1 + 1):
    box(x, 1, 18, x, 2, 18, "minecraft:stone_brick_wall")
    put(x, 3, 18, "minecraft:lantern")
for x in (6, 14):
    put(x, 1, Z1 + 1, "realms_economy:atm[facing=south,half=lower]")
    put(x, 2, Z1 + 1, "realms_economy:atm[facing=south,half=upper]")
for x in (3, 4, 16, 17):
    put(x, 1, Z1 + 1, "minecraft:azalea_leaves[persistent=true]")
for x in (X0 - 2, X1 + 2):
    put(x, 0, Z1 + 2, "minecraft:flowering_azalea_leaves[persistent=true]")

# ---------------------------------------------------------------- interiér
# galéria (vzadu a po bokoch) so zábradlím
for x in range(X0 + 1, X1):
    for z in range(Z0 + 1, Z0 + 4):
        put(x, BAND, z, "minecraft:dark_oak_slab[type=top]")
    put(x, BAND + 1, Z0 + 4, "minecraft:dark_oak_fence")
for z in range(Z0 + 4, Z1):
    for x in (X0 + 1, X0 + 2, X1 - 2, X1 - 1):
        put(x, BAND, z, "minecraft:dark_oak_slab[type=top]")
    put(X0 + 3, BAND + 1, z, "minecraft:dark_oak_fence")
    put(X1 - 3, BAND + 1, z, "minecraft:dark_oak_fence")
# trámy pod strechou
for x in (4, 7, 13, 16):
    box(x, TOPB, Z0 + 1, x, TOPB, Z1 - 1, "minecraft:dark_oak_log[axis=z]")
# prepážky CB za mrežami (rad z = 7), v strede prechod k trezoru
for x in range(X0 + 1, X1):
    if x == CX:
        continue
    put(x, 1, 7, "minecraft:dark_oak_planks")
    put(x, 2, 7, "minecraft:dark_oak_slab[type=bottom]")
    box(x, 3, 7, x, 4, 7, "minecraft:iron_bars")
    put(x, 5, 7, "minecraft:dark_oak_slab[type=bottom]")
for x in (3, 7, 13, 17):
    put(x, 1, 7, "realms_economy:central_bank_counter[facing=south]")
    clear(x, 2, 7, x, 4, 7)
    put(x, 5, 7, "minecraft:dark_oak_planks")
    put(x, 4, 8, "minecraft:lantern[hanging=true]")
    put(x, 5, 8, "minecraft:chain")
put(CX, 5, 7, "minecraft:dark_oak_planks")
# trezor v zadnej stene: kovové dvere s kolesom, zlato a smaragdy za prepážkami
for dx, dy in ((-1, 1), (0, 1), (1, 1), (-1, 2), (1, 2), (-1, 3), (0, 3), (1, 3)):
    put(CX + dx, dy, Z0 + 1, "minecraft:iron_block")
put(CX, 2, Z0 + 1, "minecraft:heavy_core")
put(CX, 4, Z0 + 1, "minecraft:chiseled_stone_bricks")
for x, s in ((3, "minecraft:gold_block"), (4, "minecraft:raw_gold_block"), (5, "minecraft:barrel[facing=up]"),
             (15, "minecraft:barrel[facing=up]"), (16, "minecraft:gold_block"), (17, "minecraft:chest[facing=south]")):
    put(x, 1, Z0 + 1, s)
put(4, 2, Z0 + 1, "minecraft:gold_block")
put(16, 2, Z0 + 1, "minecraft:emerald_block")
put(6, 1, Z0 + 2, "minecraft:lectern[facing=south,has_book=true]")
put(14, 1, Z0 + 2, "minecraft:cartography_table")
# knižnice so sviečkami po bokoch
for z in (9, 10, 11):
    for x in (X0 + 1, X1 - 1):
        box(x, 1, z, x, 3, z, "minecraft:bookshelf")
    put(X0 + 1, 4, z, "minecraft:candle[candles=3,lit=true]" if z == 10 else "minecraft:potted_fern")
    put(X1 - 1, 4, z, "minecraft:candle[candles=3,lit=true]" if z == 10 else "minecraft:potted_fern")
# lavice pre klientov a rastliny
for x in (4, 5, 6, 14, 15, 16):
    put(x, 1, 11, "minecraft:spruce_stairs[facing=north]")
for x, z in ((3, 13), (17, 13), (3, 11), (17, 11)):
    put(x, 1, z, "minecraft:potted_azalea_bush")
# koberec od dverí k trezoru
for z in range(8, TZ1):
    put(CX, 1, z, "minecraft:red_carpet")
for x in (CX - 1, CX + 1):
    put(x, 1, 8, "minecraft:red_carpet")
# zástavy nad trezorom
for x in (CX - 3, CX + 3):
    put(x, 11, Z0 + 1, "minecraft:blue_wall_banner[facing=south]")
# veľký luster: drevený rám, sviečky a lampáše
LZ = 10
box(CX, 10, LZ, CX, RIDGE_Y - 2, LZ, "minecraft:chain")
for dx in (-1, 0, 1):
    for dz in (-1, 0, 1):
        put(CX + dx, 9, LZ + dz, "minecraft:dark_oak_slab[type=top]" if (dx or dz) else "minecraft:dark_oak_planks")
for dx, dz in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
    put(CX + dx, 10, LZ + dz, "minecraft:candle[candles=4,lit=true]")
    put(CX + dx, 8, LZ + dz, "minecraft:lantern[hanging=true]")
put(CX, 8, LZ, "minecraft:chain")
put(CX, 7, LZ, "minecraft:lantern[hanging=true]")
# menšie lustre nad galériou
for x, z in ((5, 5), (15, 5)):
    box(x, 10, z, x, TOPB + 3, z, "minecraft:chain")
    put(x, 9, z, "minecraft:lantern[hanging=true]")

# ---------------------------------------------------------------- výstup
root = Path(__file__).resolve().parents[2]
out_dir = root / "economy" / "review"
lines = [f"{x} {y} {z} {s}" for (x, y, z), s in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0]))]
(out_dir / "cb_building.txt").write_text("\n".join(lines + entities) + "\n")
mats = Counter(s.split("[")[0] for s in blocks.values())
xs = [k[0] for k in blocks]
ys = [k[1] for k in blocks]
zs = [k[2] for k in blocks]
size = [max(xs) - min(xs) + 1, max(ys) - min(ys) + 1, max(zs) - min(zs) + 1]
(out_dir / "cb_building.json").write_text(json.dumps({"version": 2, "size": size, "blocks": len(blocks),
                                                       "materials": dict(mats.most_common())}, indent=2) + "\n")
print(len(blocks), "blokov, rozmer", size)
