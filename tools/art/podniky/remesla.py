#!/usr/bin/env python3
"""Budovy pre nefinančné podniky (docs/economy/56): prevedie naše plány štýlu Hlavné mesto z Civilization na plány podnikov.

Tvary sady sú spoločné, mení sa len toto: pracovné bloky osady sa vymenia za bloky, ktoré v Economy fungujú, do vchodu prídu
posuvné dvere, dnu pult alebo stôl firmy so zamestnancom a von tabuľa s menom. Číslovanie tvarov sady ostáva, staré svety sú v poriadku.
Použitie: python3 tools/art/podniky/remesla.py (prepíše plány, zoznam stavieb a texty; po zmene treba nové obrázky, obrazky.py)."""
import functools, json, re, sys
from collections import deque
from dvere import DATA, RES, read, write

SRC = RES.parents[3] / "civilization/src/main/resources/data/realms_civilization/stavby"
SHOP, DEAL, DESK = "shop_counter", "contract_table", "office_desk"
# stavba → (plán osady, typy firiem, cena, funkčný blok, povolanie zamestnanca, meno sk, en, veta sk, en)
LOW_SIGN = {"sawmill", "mine", "smithy", "masonry", "bakery"}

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
SOFT = ("light[", "_carpet", "air")
WIDTH = ("farm", "warehouse")                             # vchod široký päť blokov: posuvné dvere majú po stranách stĺpiky
BACK = {"warehouse": -7}                                 # zadná brána
LADDER = {"kancelaria1": (8, 5, "north", 8)}             # rebrík v kúte pri okne (x, z, smer, spodok)
ATTIC = {"bakery": 6, "office": 12}                      # povala bez schodov: výška stropu pod ňou, pridá sa rebrík a svetlo
TALL = ("warehouse", "market")


def soft(s): return not s or any(t in s for t in SOFT)


@functools.cache
def clear(state):
    """Dá sa bunkou prejsť? Vzduch, koberec a tvary, ktoré nechajú stred bunky voľný (lišta, lampa pri stene)."""
    if soft(state): return True
    e = shape(state)
    return e is not None and all(b["to"][0] <= 5 or b["from"][0] >= 11 or b["to"][2] <= 5 or b["from"][2] >= 11 or b["to"][1] <= 1 for b in e)


@functools.cache
def variants(block): return list(json.loads((RES / f"assets/realms_economy/blockstates/{block}.json").read_text())["variants"].items())


def shape(state):
    """Kvádre tvaru sady v pixeloch bunky (bez otočenia smeru) alebo None pre blok hry."""
    m = re.fullmatch(r"realms_economy:(biz_\w+)\[facing=(\w+),part=(\d+)\]", state or "")
    if not m: return None
    v = next((v for k, v in variants(m[1]) if {f"facing={m[2]}", f"part={m[3]}"} <= set(k.split(","))), None)
    if v is None: return None
    return json.loads((RES / f"assets/realms_economy/models/{v['model'].split(':')[1]}.json").read_text())["elements"]


def swap(cells):
    for c, s in list(cells.items()):
        if not s.startswith("realms_civilization:"): continue
        name = s.split(":")[1].split("[")[0]
        f = (re.search(r"facing=(\w+)", s) or [0, "south"])[1]
        cells[c] = "minecraft:" + SWAP[name].format(f=f, **{"in": "east" if c[0] < 0 else "west"})


def entrance(cells, plan, z, back=False):
    """Posuvné dvere v rovine steny; zvyšky nakreslených krídel v nej a tesne za ňou zmiznú."""
    rows = 3 if plan in TALL else 2
    half = 2 if plan in WIDTH else 1
    inner, turn, facing = (1, -1, "north") if back else (-1, 1, "south")
    for y in range(1, rows + 1):
        for x in range(-half, half + 1):
            cells.pop((x, y, z), None)
            if abs(x) == 2: cells[x, y, z] = "minecraft:stripped_dark_oak_log[axis=y]"
    for y in range(1, rows + 1):                          # krídla otvorené dnu stáli v susedných bunkách
        for x in range(-half - 1, half + 2):
            s = cells.get((x, y, z + inner))
            e = shape(s)
            if e and "biz_window" in s and max(b["to"][0] for b in e) - min(b["from"][0] for b in e) <= 5: del cells[x, y, z + inner]
    name = "sliding_door" if rows == 3 else "sliding_door_low"
    for part in range(3 * rows): cells[turn * (1 - part % 3), 1 + part // 3, z] = f"realms_economy:{name}[facing={facing},open=false,part={part}]"


def reach(cells, z, y=1):
    """Voľné miesta prízemia, kam sa dá dôjsť od vchodu."""
    free = lambda x, q: clear(cells.get((x, y, q))) and clear(cells.get((x, y + 1, q))) and not soft(cells.get((x, y - 1, q)))
    seen, todo = {(0, z - 1)}, deque([(0, z - 1)])
    while todo:
        x, q = todo.popleft()
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + a, q + b)
            if n not in seen and n[1] < z and free(*n): seen.add(n); todo.append(n)
    return seen


def attic(cells, vid, z, roof):
    """Rebrík pri stene na uzavretú povalu, lampáše a sudy; bez neho je povala prázdna dutina bez vstupu."""
    top = roof
    while cells.get((0, top, 0)): top += 1                # podlaha povaly
    full = lambda c: (cells.get(c) or "").startswith("minecraft:") and not any(t in cells[c] for t in ("slab", "stairs", "door", "carpet", "light", "lantern", "chain", "barrel", "pane", "fence", "wall"))
    spots = []
    for (x, y, q) in [c for c in cells if c[1] == top - 1]:
        for f, a, b in (("north", 0, 1), ("south", 0, -1), ("west", 1, 0), ("east", -1, 0)):
            low = top - 1
            while full((x + a, low, q + b)) and (low >= roof or soft(cells.get((x, low, q)))): low -= 1
            low += 1
            if low < roof and full((x, low - 1, q)) and low <= roof - 4 and not cells.get((x, top, q)) and not cells.get((x - a, low, q - b)): spots.append((abs(x) + abs(q), x, q, f, low))
    if vid in LADDER: spots = [(0,) + LADDER[vid]]
    if not spots: raise SystemExit(f"{vid}: rebrík na povalu nemá miesto")
    _, x, q, f, low = max(spots)
    for y in range(low, top): cells[x, y, q] = f"minecraft:ladder[facing={f},waterlogged=false]"
    room = {c for c in ((a, top, b) for a in range(-12, 13) for b in range(-12, 13)) if not cells.get(c) and cells.get((c[0], top - 1, c[2])) and not cells.get((c[0], top + 1, c[2]))
            and any(cells.get((c[0], h, c[2])) for h in range(top + 2, top + 12))}
    for a, _, b in sorted(room):
        if a % 5 == 0 and b % 4 == 0 and abs(a - x) + abs(b - q) > 1: cells[a, top, b] = "minecraft:lantern[hanging=false,waterlogged=false]"
        elif a % 5 == 2 and (a, top, b - 1) not in room and abs(a - x) + abs(b - q) > 2: cells[a, top, b] = "minecraft:barrel[facing=up,open=false]"
    print(vid, "rebrík", (x, low, q), f, "povala", top, len(room))


def counter(cells, block, z):
    """Najlepšie miesto pre pult 3 × 1 čelom k vchodu: za ním miesto pre zamestnanca, pred ním dva bloky pre ľudí."""
    base = reach(cells, z)
    high = 3 if block == DESK else 1
    best = None
    for cx, cz in sorted(base):
        cols = [(cx + i, cz) for i in (-1, 0, 1)]
        if not all(c in base and all(soft(cells.get((c[0], 1 + h, c[1]))) for h in range(max(2, high))) for c in cols): continue
        back, front = (cx, cz - 1), [(cx + i, cz + 1) for i in (-1, 0, 1)]
        if back not in base or not all(c in base for c in front) or cz > z - 4: continue
        rest = {c: s for c, s in cells.items()}
        for x, q in cols: rest[x, 1, q] = "minecraft:stone"
        left = reach(rest, z)
        lost = len(base) - 3 - len(left)
        if lost > 0 or back not in left: continue
        score = -abs(cx) * 3 + sum((cx + i, cz + 2) in base for i in (-1, 0, 1)) * 2 - abs(cz - 0) * .5
        if best is None or score > best[0]: best = (score, cx, cz)
    if best is None: return None
    _, cx, cz = best
    parts = {SHOP: 3, DEAL: 3, DESK: 9}[block]
    for i in range(parts):
        c = (cx + 1 - i % 3, 1 + i // 3, cz)             # stĺpec 0 je pri pohľade spredu vpravo
        cells[c] = f"realms_economy:{block}[facing=south,part={i}]"
    return cx, cz


def main():
    rows, langs = [], {"sk_sk": {}, "en_us": {}}
    index = DATA / "stavby.txt"
    old = [l for l in index.read_text().splitlines() if l.split()[0] not in VENUES]
    plans = {l.split()[0]: l.split() for l in (SRC / "stavby.txt").read_text().splitlines()}
    for vid, (plan, kinds, price, block, job, sk, en, nsk, nen) in VENUES.items():
        info = plans["capital_" + plan]
        z = int(info[12])
        cells, rest = read(SRC / f"capital_{plan}.txt")
        swap(cells)
        entrance(cells, plan, z)
        if plan in BACK: entrance(cells, plan, BACK[plan], True)
        if plan in ATTIC: attic(cells, vid, z, ATTIC[plan])
        at = counter(cells, block, z)
        if at is None: raise SystemExit(f"{vid}: pult nemá miesto")
        lines = [f"E {at[0] + .5} 1 {at[1] - .5} 0 {job} 3"]
        lines += [board(cells, plan, z)]
        write(DATA / f"{vid}.txt", cells, lines)
        xs, ys, zs = zip(*cells)
        rows.append(f"{vid} {kinds} {price} {min(xs)} {min(zs)} {max(xs)} {max(zs)} {min(ys)} {max(ys)} {block}:1")
        langs["sk_sk"].update({f"realms_economy.venue.{vid}": sk, f"realms_economy.venue.{vid}.note": nsk})
        langs["en_us"].update({f"realms_economy.venue.{vid}": en, f"realms_economy.venue.{vid}.note": nen})
        print(vid, len(cells), "pult", at)
    index.write_text("\n".join(old + rows) + "\n")
    for l, add in langs.items():
        p = RES / f"assets/realms_economy/lang/{l}.json"
        s = p.read_text()
        for k in add: s = re.sub(rf'  "{re.escape(k)}": .*\n', "", s)
        i = s.index('  "realms_economy.venue.banka1"')
        p.write_text(s[:i] + "".join(f'  "{k}": {json.dumps(v, ensure_ascii=False)},\n' for k, v in add.items()) + s[i:])


def board(cells, plan, z):
    """Tabuľa s menom nad vchodom: doska pred prvou voľnou bunkou nad dverami."""
    low = plan in LOW_SIGN                               # vlastná zelená tabuľa je nízko, meno visí pod ňou
    for y in range(4, 5 if low else 9):
        for q in (z + 2, z + 3) if low else (z + 1, z + 2, z + 3):
            if all(soft(cells.get((x, y, q))) and soft(cells.get((x, y, q + 1))) for x in (-1, 0, 1)) and all(not soft(cells.get((x, y, q - 1))) for x in ((-1, 1) if low else (-1, 0, 1))):
                for x in (-1, 0, 1): cells[x, y, q] = "minecraft:dark_oak_trapdoor[facing=south,half=bottom,open=true,powered=false,waterlogged=false]"
                return f"S -1.0000 {y + .1:.4f} {q + .0:.4f} 2.0000 {y + .9:.4f} {q + .1875:.4f} s"
    raise SystemExit(f"{plan}: tabuľa nemá miesto")


if __name__ == "__main__": main()
