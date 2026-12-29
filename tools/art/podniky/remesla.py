#!/usr/bin/env python3
"""Budovy pre nefinančné podniky (docs/economy/61): prevedie mestské stavby Civilization (`korunov.py`) na plány podnikov.

Domy sú z celých blokov, nič sa v nich nekrája na kúsky. Mení sa len toto: pracovné bloky osady sa vymenia za bloky, ktoré v Economy
fungujú, dnu príde pult alebo stôl firmy so zamestnancom a von jedna tabuľa s menom. Bloky `korun_*` a nábytok sú z Civilization;
čo ich zastúpi bez nej, hovorí `podniky/nahrady.txt`. Plány postavené pred 28. 12. ostávajú v `podniky/stare/`, tie z 28. 12. v `podniky/stare/mesto/`.
Použitie: python3 tools/art/podniky/remesla.py (prepíše plány, zoznam stavieb a texty; po zmene treba nové obrázky, obrazky.py)."""
import json, re
from collections import deque
from dvere import DATA, RES, read, write

SRC = RES.parents[3] / "civilization/src/main/resources/data/realms_civilization/stavby"
SHOP, DEAL, DESK = "shop_counter", "contract_table", "office_desk"
# stavba → (plán osady, typy firiem, cena, funkčný blok, povolanie zamestnanca, meno sk, en, veta sk, en)
PLANS = {"house": "house_ka", "large_house": "large_house_kc"}       # ostatné majú plán `trade_<druh>_k`

VENUES = {
    "statok1": ("farm", "farm", 5000, SHOP, "farmer", "Statok so sýpkou", "Farmstead with granary", "Dom gazdu, sýpka a pult, z ktorého sa predáva úroda.", "The farmer's house, a granary and a counter to sell the harvest."),
    "pristav1": ("port", "fishery,transport", 9000, SHOP, "fisherman", "Prístavný dom", "Harbour house", "Sklad pri vode s vežou na výhľad. Dole pult, hore kancelária.", "A waterside store with a lookout tower. Counter below, office above."),
    "horaren1": ("forester", "forestry", 4500, SHOP, "fletcher", "Horáreň", "Forester's lodge", "Drevený dom pod lesom s dielňou na guľatinu.", "A timber house by the woods with a log workshop."),
    "pila1": ("sawmill", "forestry,workshop", 4000, SHOP, "toolsmith", "Píla", "Sawmill", "Otvorený dvor na drevo a hala s pílou.", "An open timber yard and a hall with a saw."),
    "bana1": ("mine", "mining", 6000, SHOP, "mason", "Banský dom", "Mine house", "Dom nad šachtou so skladom rudy.", "A house above the shaft with an ore store."),
    "vyhna1": ("smithy", "workshop", 4500, SHOP, "weaponsmith", "Vyhňa", "Smithy", "Kováčska dielňa s pecou a pultom na hotové náradie.", "A forge with a furnace and a counter for finished tools."),
    "kamenar1": ("masonry", "workshop,construction", 4000, SHOP, "mason", "Kamenárstvo", "Stonecutter's yard", "Dielňa na kameň s dvorom na bloky.", "A stone workshop with a yard for blocks."),
    "pekaren1": ("bakery", "bakery", 5000, SHOP, "butcher", "Pekáreň", "Bakery", "Pec vzadu, pult vpredu a voňavá ulica.", "Oven at the back, counter in front and a street that smells good."),
    "pivovar1": ("brewery", "brewery", 7500, SHOP, "cleric", "Pivovar", "Brewery", "Hala s deviatimi kaďami a výčapom.", "A hall with nine vats and a taproom."),
    "krajcir1": ("house", "tailor,shop", 5500, SHOP, "shepherd", "Krajčírsky dom", "Tailor's house", "Dole krajčírska dielňa s pultom, hore byt majstra.", "Workshop and counter below, the master's flat above."),
    "stavitel1": ("builder", "construction,developer", 5500, DEAL, "cartographer", "Dom staviteľa", "Builder's house", "Rysovacie dosky a stôl, pri ktorom sa podpisujú zákazky.", "Drafting tables and a desk to sign contracts."),
    "trznica1": ("market", "shop,marketplace", 7000, SHOP, "farmer", "Tržnica", "Market hall", "Krytá hala so stánkami po oboch stranách.", "A covered hall with stalls on both sides."),
    "sklad1": ("warehouse", "department_store,transport", 8500, SHOP, "toolsmith", "Veľký sklad", "Great warehouse", "Hala plná regálov s pultom hneď pri vchode.", "A hall full of shelves with a counter by the door."),
    "krcma1": ("tavern", "tavern", 12000, SHOP, "butcher", "Krčma", "Tavern", "Výčap, stoly a izby na poschodí.", "A taproom, tables and rooms upstairs."),
    "restauracia1": ("kitchen", "restaurant", 10000, SHOP, "butcher", "Reštaurácia", "Restaurant", "Jedáleň s otvorenou kuchyňou a salónikom.", "A dining room with an open kitchen and a lounge."),
    "hotel1": ("large_house", "hotel", 12000, DEAL, "librarian", "Hotel", "Hotel", "Recepcia dole, izby pre hostí na dvoch poschodiach.", "Reception below, guest rooms on two floors."),
    "klinika1": ("infirmary", "clinic", 7000, DEAL, "cleric", "Klinika", "Clinic", "Príjem, lôžka a skriňa s liekmi.", "Reception, beds and a medicine cabinet."),
    "straznica1": ("guardhouse", "security", 8000, DEAL, "weaponsmith", "Strážnica", "Guardhouse", "Veža s výhľadom, ubikácia a stôl na zákazky.", "A lookout tower, quarters and a desk for contracts."),
    "kancelaria1": ("office", "developer,bailiff,auditor,holding", 14000, DESK, "librarian", "Kancelársky dom", "Office house", "Písárne na troch poschodiach a stôl pre klientov.", "Offices on three floors and a desk for clients."),
    "pokladnica1": ("treasury", "moneylender,bailiff", 9000, DESK, "cartographer", "Dom s pokladnicou", "Treasury house", "Pevný dom, kde sa požičiava a vymáha.", "A solid house for lending and collecting."),
    "akademia1": ("academy", "publisher,auditor,holding", 20000, DESK, "librarian", "Palác s knižnicou", "Library palace", "Najväčší dom v ponuke: sála, knižnica a pracovne.", "The largest house on offer: a hall, a library and studies."),
}
# pracovný blok osady → blok Economy alebo hry; {f} = smer, {o} = opačný smer
SWAP = {"home_book": "loom[facing={f}]", "drafting_table": "cartography_table", "warehouse": "barrel[facing=up,open=false]", "storage_shelf": "barrel[facing={in},open=false]",
        "sawhorse": "stonecutter[facing={f}]", "saw_bench": "stonecutter[facing={f}]", "mason_bench": "stonecutter[facing={f}]", "granary": "composter[level=7]", "stove": "smoker[facing={f},lit=true]",
        "tap": "barrel[facing={f},open=false]", "brew_vat": "water_cauldron[level=3]", "medicine_cabinet": "brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=false]",
        "forge": "blast_furnace[facing={f},lit=true]", "bread_oven": "smoker[facing={f},lit=true]", "ore_board": "chiseled_bookshelf[facing={f},slot_0_occupied=false,slot_1_occupied=false,slot_2_occupied=false,slot_3_occupied=false,slot_4_occupied=false,slot_5_occupied=false]",
        "market_stall": "barrel[facing=up,open=false]", "city_treasury": "chest[facing={f},type=single,waterlogged=false]", "cadastre_book": "lectern[facing={f},has_book=false,powered=false]",
        "guard_post": "smithing_table", "harbor_desk": "lectern[facing={f},has_book=false,powered=false]", "rune_lectern": "lectern[facing={f},has_book=false,powered=false]", "office_desk": "lectern[facing={f},has_book=false,powered=false]"}
SOFT = ("light[", "korun_vine", "_carpet", "air", "short_grass", "tulip", "dandelion")
# bloky, ktorých ozdoba presahuje do susednej bunky: tabuľa s menom sa pred ne nesmie dať
RELIEF = ("arch", "arcade", "column", "cornice", "casement", "window", "mosaic", "awning", "banner", "clock", "medallion", "lantern", "shopfront", "carved", "crest", "pillar", "sign_", "shutter", "vine", "chimney", "flowerbox")

CLUTTER = ("garland", "chain", "lantern", "banner", "awning", "flower_box", "clock", "casement", "crest", "flowerbox", "sign_", "shutter")      # čo by z ulice tabuľu zakrývalo alebo sa s ňou krížilo

TRAP = "minecraft:dark_oak_trapdoor[facing=south,half=bottom,open=true,powered=false,waterlogged=false]"
STAND = {"trznica1": (0, 6, 0)}       # celá fasáda je oblúk a rímsa: tabuľa stojí na rímse na troch doskách


def own(s, part): return ("town_" in s or "korun_" in s) and part in s


def soft(s): return not s or any(t in s for t in SOFT)


def swap(cells):
    """Pracovné bloky osady; mestské bloky a nábytok (`town_*`, `oak_*`) ostávajú."""
    for c, s in list(cells.items()):
        if not s.startswith("realms_civilization:"): continue
        name = s.split(":")[1].split("[")[0]
        if name not in SWAP: continue
        f = (re.search(r"facing=(\w+)", s) or [0, "south"])[1]
        cells[c] = "minecraft:" + SWAP[name].format(f=f, **{"in": "east" if c[0] < 0 else "west"})


def hanging(cells):
    """Lampáš na retiazke, ktorá nie je na ničom zavesená, ide preč."""
    for (x, y, z), s in sorted(cells.items(), key=lambda i: -i[0][1]):
        if ("chain" in s or "lantern[hanging=true" in s) and (x, y + 1, z) not in cells: del cells[x, y, z]


def reach(cells, door):
    """Voľné miesta prízemia, kam sa dá dôjsť od vchodu."""
    dx, y, dz = door
    free = lambda x, q: soft(cells.get((x, y, q))) and soft(cells.get((x, y + 1, q))) and not soft(cells.get((x, y - 1, q)))
    seen, todo = {(dx, dz - 1)}, deque([(dx, dz - 1)])
    while todo:
        x, q = todo.popleft()
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + a, q + b)
            if n not in seen and n[1] < dz and free(*n): seen.add(n); todo.append(n)
    return seen


def counter(cells, block, door):
    """Najlepšie miesto pre pult 3 × 1 čelom k vchodu: za ním miesto pre zamestnanca, pred ním dva bloky pre ľudí."""
    dx, y, dz = door
    base = reach(cells, door)
    high = 3 if block == DESK else 1
    best = None
    for cx, cz in sorted(base):
        cols = [(cx + i, cz) for i in (-1, 0, 1)]
        if not all(c in base and all(soft(cells.get((c[0], y + h, c[1]))) for h in range(max(2, high))) for c in cols): continue
        back, front = (cx, cz - 1), [(cx + i, cz + 1) for i in (-1, 0, 1)]
        if back not in base or not all(c in base for c in front) or cz > dz - 3: continue
        rest = dict(cells)
        for x, q in cols: rest[x, y, q] = "minecraft:stone"
        left = reach(rest, door)
        if len(base) - 3 > len(left) or back not in left: continue
        score = -abs(cx - dx) * 3 + sum((cx + i, cz + 2) in base for i in (-1, 0, 1)) * 2 - abs(dz - 5 - cz) * .5
        if best is None or score > best[0]: best = (score, cx, cz)
    if best is None: return None
    _, cx, cz = best
    for i in range({SHOP: 3, DEAL: 3, DESK: 9}[block]):
        cells[cx + 1 - i % 3, y + i // 3, cz] = f"realms_economy:{block}[facing=south,part={i}]"     # stĺpec 0 je pri pohľade spredu vpravo
    return cx, cz


def board(cells, vid, door):
    """Jedna tabuľa s menom nad vchodom: tri celé bloky pred rovnou stenou, na ktorej nič iné nie je."""
    dx, y, dz = door
    front = max(c[2] for c in cells)
    if vid in STAND:
        x0, h, q = STAND[vid]
        for x in (x0 - 1, x0, x0 + 1): cells[x, h, q] = "minecraft:dark_oak_planks"; cells[x, h, q + 1] = TRAP
        return f"S {x0 - 1:.4f} {h + .1:.4f} {q + 1:.4f} {x0 + 2:.4f} {h + .9:.4f} {q + 1.1875:.4f} s"
    plain = lambda s: not soft(s) and not any(own(s, t) for t in RELIEF) and not any(t in s for t in CLUTTER) and not any(t in s for t in ("fence", "lantern", "stairs", "slab", "trapdoor", "door"))
    for far in (0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5):
        for h in range(y + 3, y + 9):
            x0 = dx + far
            for q in range(front, dz - 3, -1):
                row = [cells.get((x, h, q)) for x in (x0 - 1, x0, x0 + 1)]
                if all(soft(s) for s in row): continue
                if not all(plain(s) for s in row): break
                if any(not soft(cells.get((x, h, q + k))) for x in (x0 - 1, x0, x0 + 1) for k in (1, 2)): break
                if any(any(own(cells.get((x, h + k, q)) or "", t) for t in RELIEF) for x in (x0 - 1, x0, x0 + 1) for k in (-1, 1)) and far == 0 and h < y + 5: break
                if any(t in (cells.get((x, h + k, q + d)) or "") for x in range(x0 - 2, x0 + 3) for k in (-1, 0, 1) for d in range(1, 9) for t in CLUTTER): break
                for x in (x0 - 1, x0, x0 + 1): cells[x, h, q + 1] = TRAP
                return f"S {x0 - 1:.4f} {h + .1:.4f} {q + 1:.4f} {x0 + 2:.4f} {h + .9:.4f} {q + 1.1875:.4f} s"
    raise SystemExit(f"{vid}: tabuľa nemá miesto")


def nahrada(name):
    """Blok hry, ktorý zastúpi blok `korun_*`, keď Civilization chýba; ozdoby na stene sa vynechajú."""
    n = name.split("korun_")[1]
    if n.startswith(("awning", "shutter", "flowerbox", "sign", "vine")): return None
    if n.startswith(("window", "shopfront")): return "glass"
    if n.startswith("door"): return "dark_oak_door"
    if n in ("beam", "joists"): return "stripped_dark_oak_log"
    if n.startswith("frame") or n == "boards": return "dark_oak_planks"
    if n == "pillar": return "quartz_pillar"
    if n.startswith("plaster"): return {"cream": "white", "white": "white", "ochre": "yellow", "rose": "pink", "blue": "light_blue"}[n.split("_")[1]] + "_terracotta"
    if n.startswith(("clock", "crest")): return "chiseled_sandstone"
    base = "dark_oak" if n.startswith("boards") else "brick" if n.startswith(("tile", "brick", "chimney")) else "cobblestone" if n.startswith("rubble") else "smooth_sandstone" if n.startswith(("smooth", "flags", "quoin", "cornice", "carved")) else "sandstone"
    kind = "_stairs" if n.endswith(("stairs", "slope", "steep_low", "steep_high")) else "_slab" if n.endswith("slab") else "_wall" if n.endswith("wall") else ""
    if kind == "_wall": return {"smooth_sandstone": "sandstone"}.get(base, base) + kind
    return base + kind if kind else {"brick": "bricks"}.get(base, base)


def main():
    used = set()
    rows, langs = [], {"sk_sk": {}, "en_us": {}}
    index = DATA / "stavby.txt"
    old = [l for l in index.read_text().splitlines() if l.split()[0] not in VENUES]
    plans = {l.split()[0]: l.split() for l in (SRC / "stavby.txt").read_text().splitlines()}
    for vid, (plan, kinds, price, block, job, sk, en, nsk, nen) in VENUES.items():
        name = "trade_" + PLANS.get(plan, plan + "_k")
        door = tuple(map(int, plans[name][10:13]))
        cells, _ = read(SRC / f"{name}.txt")
        swap(cells)
        hanging(cells)
        at = counter(cells, block, door)
        if at is None: raise SystemExit(f"{vid}: pult nemá miesto")
        sign = board(cells, vid, door)
        write(DATA / f"{vid}.txt", cells, [f"E {at[0] + .5} {door[1]} {at[1] - .5} 0 {job} 3", sign])
        used |= {re.match(r"[\w:]+", b)[0] for b in cells.values() if "korun_" in b}
        xs, ys, zs = zip(*cells)
        rows.append(f"{vid} {kinds} {price} {min(xs)} {min(zs)} {max(xs)} {max(zs)} {min(ys)} {max(ys)} {block}:1")
        langs["sk_sk"].update({f"realms_economy.venue.{vid}": sk, f"realms_economy.venue.{vid}.note": nsk})
        langs["en_us"].update({f"realms_economy.venue.{vid}": en, f"realms_economy.venue.{vid}.note": nen})
        print(vid, name, len(cells), "dvere", door, cells.get(door), "pult", at, sign)
    index.write_text("\n".join(old + rows) + "\n")
    sub = DATA / "nahrady.txt"
    sub.write_text("\n".join([l for l in sub.read_text().splitlines() if "korun_" not in l] + [f"{b} minecraft:{nahrada(b)}" for b in sorted(used) if nahrada(b)]) + "\n")
    for l, add in langs.items():
        p = RES / f"assets/realms_economy/lang/{l}.json"
        s = p.read_text()
        for k in add: s = re.sub(rf'  "{re.escape(k)}": .*\n', "", s)
        i = s.index('  "realms_economy.venue.banka1"')
        p.write_text(s[:i] + "".join(f'  "{k}": {json.dumps(v, ensure_ascii=False)},\n' for k, v in add.items()) + s[i:])


if __name__ == "__main__": main()
