#!/usr/bin/env python3
"""Plány stavieb osady pre mod Civilization: tvary MineColonies (GPL-3.0, upravené) v blokoch miest `city_*`.

Použitie: python3 tools/art/civ/plany.py [plán …]   (bez mien všetky, súbežne). Klon plánov podľa README (MC_BLUEPRINTS).
Zapisuje `civilization/src/main/resources/data/realms_civilization/stavby/<zameranie>_<druh>.txt` a zoznam `stavby.txt`.
Riadky plánu: `P stav`, `B x y z počet číslo_stavu` (rad v smere x). Bod (0, 0, 0) je prvý blok nad trávou.
Zoznam: id zameranie druh x0 z0 x1 z1 najnižšie najvyššie predok dvere_x dvere_y dvere_z.
"""
import collections, os, subprocess, sys
from pathlib import Path
import zamerania as zm
import minecolonies as mc
import kontrola

RES = Path(__file__).resolve().parents[3] / "civilization/src/main/resources/data/realms_civilization/stavby"
KINDS = {"house": ("fundamentals/{a}residence3", "home_book"), "large_house": ("fundamentals/{a}residence5", "home_book"), "builder": ("fundamentals/{a}builder2", "drafting_table"),
         "warehouse": ("craftsmanship/storage/{a}warehouse2", "warehouse"), "town_hall": ("fundamentals/{a}townhall5", "town_hall"),
         # C3: práca a jedlo
         "forester": ("fundamentals/{a}lumberjack3", "sawhorse"), "farm": ("agriculture/horticulture/{a}farmer3", "granary"), "kitchen": ("fundamentals/{a}cook3", "stove"),
         "tavern": ("fundamentals/tavern2", "tap"), "brewery": ("craftsmanship/luxury/alchemist3", "brew_vat"),
         # C4: ľudia a rodiny
         "school": ("education/school3", "teacher_desk"), "infirmary": ("fundamentals/hospital3", "medicine_cabinet"), "cemetery": ("mystic/graveyard3", "memorial_stone"),
         # C5: remeslá a baňa
         "sawmill": ("craftsmanship/carpentry/{a}sawmill3", "saw_bench"), "smithy": ("craftsmanship/metallurgy/{a}blacksmith3", "forge"), "masonry": ("craftsmanship/masonry/stonemason3", "mason_bench"),
         "bakery": ("craftsmanship/luxury/{a}baker3", "bread_oven"), "mine": ("fundamentals/{a}miner3", "ore_board"),
         # C6: tržnica a pokladnica
         "market": ("craftsmanship/luxury/dyer3", "market_stall"), "treasury": ("education/library1", "city_treasury"),
         # C7: strážnica
         "guardhouse": ("military/{a}guardtower3", "guard_post"),
         # C9: inštitúcie pre ďalšie mody
         "port": ("agriculture/husbandry/fisherman3", "harbor_desk"), "shipyard": ("craftsmanship/metallurgy/mechanic3", "ship_table"), "church": ("education/library3", "altar"),
         "academy": ("education/university3", "rune_lectern"), "office": ("education/library3", "office_desk")}
# Plán sa stavia zo surovín osady: bloky s cennosťou, ktorá by sa dala zo stavby vyniesť, majú lacnú náhradu.
CHEAP = {"emerald_block": "green_terracotta", "enchanting_table": "cartography_table", "jukebox": "crafting_table",
         "light_weighted_pressure_plate[powered=false]": "stone_pressure_plate[powered=false]", "light_weighted_pressure_plate": "stone_pressure_plate",
         "nether_wart_block": "hay_block[axis=y]", "soul_sand": "coarse_dirt", "brewing_stand": "flower_pot", "carved_pumpkin": "hay_block[axis=y]"}
# Oheň, láva a kovové bloky do osady nepatria: horí od nich dom a dali by sa vybrať.
_FIRE = "minecraft:campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]"
SWAP = {"minecraft:fire": _FIRE, "minecraft:lava": _FIRE, "minecraft:netherrack": "minecraft:granite", "minecraft:gold_block": "minecraft:cut_sandstone",
        "minecraft:iron_block": "minecraft:polished_andesite", "minecraft:coal_block": "minecraft:polished_blackstone", "minecraft:cobweb": "minecraft:air",
        # Vzácne a ťažené kusy by sa zo stavby dali vykopať zadarmo.
        "minecraft:diamond_block": "minecraft:polished_diorite", "minecraft:redstone_block": "minecraft:red_terracotta", "minecraft:redstone_lamp": "minecraft:glowstone",
        "minecraft:blue_ice": "minecraft:light_blue_concrete", "minecraft:packed_ice": "minecraft:white_concrete", "minecraft:hopper": "minecraft:cauldron", "minecraft:dispenser": "minecraft:chiseled_stone_bricks",
        "minecraft:detector_rail": "minecraft:air", "minecraft:redstone_wire": "minecraft:air", "minecraft:dried_kelp_block": "minecraft:green_terracotta", "minecraft:jack_o_lantern": "minecraft:glowstone"}
CHANGED = {**{(k, "church"): "medievaloak/education/library3" for k in ("financne", "univerzitne", "namorne", "obchodne", "vyrobne")},   # loď s vežou a suterénom
           **{(k, "office"): "medievaloak/fundamentals/grachtenpand3" for k in ("financne", "obchodne", "remeselne", "vyrobne")},              # mestský dom s vysokým štítom
           ("vyrobne", "mine"): "medievaloak/fundamentals/miner3",                          # altminer má podlahu nad zemou
           ("namorne", "cemetery"): "medievaloak/mystic/graveyard3",                  # nordic má ako cintorín loď
           ("namorne", "market"): "nordic/craftsmanship/luxury/cookery3",              # nordic dyer je loď s neprístupným podpalubím
           ("financne", "treasury"): "medievaldarkoak/fundamentals/residence4",       # knižnica tu má holú pergolu a hnedú strechu
           ("vyrobne", "town_hall"): "medievaloak/fundamentals/alttownhall3"}          # úroveň 5 (hrad) nemá prístup dovnútra
LOWYARD = {k for k, t in zm.Z.items() if t["pack"].startswith("medieval") and zm.TID[k] != "industry"}
SIDE = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
kit = zm.kit

themed = mc.convert
def marked(name, td, p):
    if name.startswith("minecolonies:blockhut"): return "lectern[facing=%s,hut]" % p.get("facing", "north")
    return themed(name, td, p)
mc.convert = marked


def front(B, x0, z0, x1, z1):
    """Strana s vchodom z ulice: dvere, pred ktorými je voľno a nič nad hlavou."""
    air = lambda c: c not in B or B[c] == "minecraft:air" or any(w in B[c] for w in ("carpet", "torch", "flower", "grass]", "short_grass"))
    votes, doors = collections.Counter(), {}
    for (x, y, z), s in B.items():
        if "door[" not in s or "trapdoor" in s or "half=lower" not in s or not -1 <= y <= 4: continue
        axis = s.split("facing=")[1].split(",")[0].split("]")[0]
        for side in (axis, {"north": "south", "south": "north", "west": "east", "east": "west"}[axis]):
            dx, dz = SIDE[side]
            for k in (1, 2, 3, 4):
                c = (x + dx * k, z + dz * k)
                if not air((c[0], y + 1, c[1])): break
                if not any((c[0], h, c[1]) in B for h in range(y + 2, y + 30)):
                    edge = {"north": z - z0, "south": z1 - z, "west": x - x0, "east": x1 - x}[side]
                    votes[side] += 100 - edge * 4
                    doors.setdefault(side, []).append((edge, (x, y, z)))
                    break
    if not votes: return None
    side = votes.most_common(1)[0][0]
    return side, min(doors[side])[1]


def side_of(s):
    f = s.split("facing=")[1].split(",")[0].split("]")[0] if "facing=" in s else "north"
    return f if f in SIDE else "north"


def lod(key, pack, B):
    """Rozostavaná loď na sklze vedľa dielne: trup lode z balíka bez plachiet a s nedokončeným sťažňom, na podperách."""
    hut = dict(B)
    mc.UNDER.clear()
    zm.themed_build(key, pack + "/decorations/supplies/ship")
    ship = {c: s for c, s in kit.blocks.items() if s != "air"}
    B.clear(); B.update(hut)
    skip = ("wool", "banner", "lantern", "torch", "chest", "barrel", "lectern", "_bed", "water", "campfire", "carpet")
    ship = {c: s for c, s in ship.items() if c[1] <= 11 and not any(w in s.split("[")[0] for w in skip)}
    low, z0, x0 = min(c[1] for c in ship), min(c[2] for c in ship), min(c[0] for c in ship)
    hx, hz = max(c[0] for c in hut if c[1] >= -1), max(c[2] for c in hut if c[1] >= -1)
    dx, dy, dz = hx + 3 - x0, 1 - low, hz - max(c[2] for c in ship)      # prova pri ulici, trup blok nad zemou
    moved = {(x + dx, y + dy, z + dz): s for (x, y, z), s in ship.items()}
    keel = {(x, z): min(y for (a, y, b) in moved if (a, b) == (x, z)) for x, _, z in moved}
    B.update({c: CHEAP.get(s, s) for c, s in moved.items()})
    xs, zs = [x for x, _ in keel], [z for _, z in keel]
    mid = (min(xs) + max(xs)) // 2
    for z in range(min(zs), max(zs) + 1):
        for x in range(min(xs), max(xs) + 1): B.setdefault((x, -1, z), "coarse_dirt" if (x * 7 + z * 3) % 5 else "gravel")
        if z % 5 == 0:                                               # podpery a priečne trámy sklzu
            for x in range(mid - 3, mid + 4): B[x, 0, z] = "stripped_spruce_log[axis=x]"
            for x in (min(xs), max(xs)):
                for y in range(0, min(6, keel.get((x, z), 6))): B[x, y, z] = "spruce_fence[east=false,north=false,south=false,waterlogged=false,west=false]"


def plan(key, kind):
    rel, hut = KINDS[kind]
    t = zm.Z[key]
    rel = CHANGED.get((key, kind)) or t["pack"] + "/" + rel.format(a="alt" if t.get("alt") else "")
    mc.UNDER.clear()
    zm.themed_build(key, rel)
    B = {c: CHEAP.get(s, CHEAP.get(s.split("[")[0], s)) for c, s in kit.blocks.items() if s != "air"}
    under = set(mc.UNDER)
    if (key, kind) not in CHANGED and rel.endswith("warehouse2") and key in LOWYARD:
        # Dvor týchto skladov je v pláne o blok nižšie než dom: bez zdvihnutia by z cesty boli jamy v tráve.
        B, under = {(x, y + 1, z): s for (x, y, z), s in B.items()}, {(x, y + 1, z) for x, y, z in under if y < -1}
    if kind == "builder" and key in LOWYARD:
        # Pod strechou úradu je dlážka, nie tráva a hlina.
        planks = collections.Counter(s for s in B.values() if s.split("[")[0].endswith("_planks")).most_common(1)[0][0]
        roofed = {(x, z) for (x, y, z), s in B.items() if y >= 2 and "torch" not in s}
        for (x, y, z), s in list(B.items()):
            if y == -1 and (x, z) in roofed and s.split("[")[0] in ("dirt_path", "gravel", "coarse_dirt", "grass_block", "dirt"): B[x, y, z] = planks
    used = [c for c, s in B.items() if s.endswith(",hut]")]
    for c in used: B[c] = f"realms_civilization:{hut}[" + B[c].split("[")[1].replace(",hut", "")
    if kind == "warehouse":
        for c, s in B.items():
            if s.startswith("barrel"): B[c] = "realms_civilization:storage_shelf"
    if kind == "treasury":
        B = {c: s for c, s in B.items() if "_bed[" not in s}   # úrad nie je byt
        # Kniha katastra stojí pri pokladni: voľné miesto na dlážke v tej istej miestnosti, otočené rovnako.
        hx, hy, hz = used[0]; f = side_of(B[used[0]]); dx, dz = SIDE[f]
        free = lambda c: B.get(c, "minecraft:air") in ("air", "minecraft:air") or "carpet" in B[c]
        spots = [(abs(a) + abs(b), hx + a, hz + b) for a in range(-3, 4) for b in range(-3, 4) if (a or b) and (a, b) != (dx, dz)]
        for _, x, z in sorted(spots):
            if free((x, hy, z)) and free((x, hy + 1, z)) and (x, hy - 1, z) in B and not free((x, hy - 1, z)) and any(not free((x + i, hy, z + j)) for i, j in SIDE.values()):
                B[x, hy, z] = f"realms_civilization:cadastre_book[facing={f}]"; break
        else: sys.exit(f"{key}: kniha katastra nemá miesto")
    if kind == "shipyard": lod(key, t["pack"], B)
    if kind in ("academy", "office"): B = {c: s for c, s in B.items() if "_bed[" not in s}
    if kind == "brewery":
        for c, s in B.items():
            if s.split("[")[0] in ("barrel", "cauldron"): B[c] = "realms_civilization:brew_vat[facing=%s]" % side_of(s)
    B = {c: s.replace("soul_campfire", "campfire").replace("potted_crimson_roots", "potted_fern") for c, s in B.items()}
    # Zem pod trávnikom je zem sveta: pod prvou vrstvou necháme len to, čo nie je hlina.
    for c in [c for c, s in B.items() if c[1] < -1 and s.split("[")[0] in ("dirt", "grass_block", "coarse_dirt", "stone")]: del B[c]
    solid = [c for c, s in B.items() if c[1] >= -1 and s.split("[")[0] not in ("dirt", "grass_block", "short_grass")]
    x0, x1, z0, z1 = min(c[0] for c in solid), max(c[0] for c in solid), min(c[2] for c in solid), max(c[2] for c in solid)
    B = {c: s if ":" in s.split("[")[0] else "minecraft:" + s for c, s in B.items() if x0 <= c[0] <= x1 and z0 <= c[2] <= z1}
    B = {c: SWAP.get(s.split("[")[0], s) for c, s in B.items()}
    for x, y, z in under:                                # pivnica: vzduch, pod ktorým je ešte niečo postavené
        if (x, y, z) not in B and x0 <= x <= x1 and z0 <= z <= z1 and any((x, h, z) in B for h in range(y - 8, y)): B[x, y, z] = "minecraft:air"
    side, door = front(B, x0, z0, x1, z1) or ("south", (0, 0, z1))
    pal, lines, run = {}, [], None
    for (x, y, z), s in sorted(B.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
        q = pal.setdefault(s, len(pal))
        if run and run[1:3] == [y, z] and run[4] == q and run[0] + run[3] == x: run[3] += 1; continue
        if run: lines.append("B " + " ".join(map(str, run)))
        run = [x, y, z, 1, q]
    lines.append("B " + " ".join(map(str, run)))
    pid = zm.TID[key] + "_" + kind
    RES.mkdir(parents=True, exist_ok=True)
    (RES / (pid + ".txt")).write_text("\n".join(["P " + s for s in pal] + lines) + "\n")
    print("IDX", pid, zm.TID[key], kind, x0, z0, x1, z1, min(c[1] for c in B), max(c[1] for c in B), side, *door)
    R = zm.REPORT
    print("INFO", pid, len(B), "blokov, prístup", R["dostupne"], "%, postele", R["postele"], "pult", len(used), "predok", side)


if __name__ == "__main__":
    todo = sys.argv[1:] or [f"{k}/{kind}" for k in zm.Z for kind in KINDS if kind not in ("house", "large_house")]     # domy: domy.py
    if len(todo) == 1: plan(*todo[0].split("/")); sys.exit()
    run, idx = [], {}
    order = list(todo)
    while todo or run:
        while todo and len(run) < (os.cpu_count() or 2): n = todo.pop(0); run.append((n, subprocess.Popen([sys.executable, __file__, n], stdout=subprocess.PIPE, text=True)))
        n, p = run.pop(0)
        out = p.communicate()[0]
        if p.returncode: sys.exit(f"{n} zlyhalo")
        for line in out.splitlines():
            if line.startswith("IDX "): idx[n] = line[4:]
            elif line.startswith("INFO "): print(line[5:], flush=True)
    # Pri čiastočnom prepočte ostanú ostatné riadky zoznamu nezmenené.
    lst = RES / "stavby.txt"
    rows = {l.split(" ")[0]: l for l in (lst.read_text().splitlines() if lst.exists() else [])}
    rows.update({idx[n].split(" ")[0]: idx[n] for n in order})
    lst.write_text("\n".join(rows.values()) + "\n")
