#!/usr/bin/env python3
"""Návrhy stavieb pre podniky hráča. Použitie: python3 tools/art/podniky/main.py <priečinok> [stavba …] (bez mien všetky, súbežne).
S `--mod` zapíše podklad plánov do hry, ktorý spracuje `plany.py`."""
import json, subprocess, sys, time
from pathlib import Path
import lib, interier, plany, proto, banka, banka_nove, poistovna, poistovna_nove, investicna, investicna_nove, moderne

out = Path(sys.argv[1])
names = [a for a in sys.argv[2:] if a != "--mod"] or list(lib.VENUES)
if len(names) > 1:
    todo, run, bad = list(names), [], 0
    while todo or run:
        while todo and len(run) < 3: run.append((todo[0], subprocess.Popen([sys.executable, __file__, str(out), todo.pop(0), *(["--mod"] if lib.MOD_PLAN else [])])))
        time.sleep(.1)
        for n, p in [r for r in run if r[1].poll() is not None]:
            bad |= p.returncode
            run.remove((n, p))
    sys.exit(bad)
# blok modu: (dielikov v jednom kuse, 1, 2 až 4, 5 a viac)
PARTS = {"player_bank_branch": (1, "pobočka banky", "pobočky banky", "pobočiek banky"), "player_bank_atm": (2, "bankomat", "bankomaty", "bankomatov"),
         "contract_table": (3, "zmluvný stôl", "zmluvné stoly", "zmluvných stolov"), "credit_register": (9, "úverový register", "úverové registre", "úverových registrov"),
         "holding_tree": (20, "strom holdingu", "stromy holdingu", "stromov holdingu"), "insurance_table": (3, "mapový stôl", "mapové stoly", "mapových stolov"),
         "insurance_plaque": (1, "značka poisťovne", "značky poisťovne", "značiek poisťovne"), "trade_board": (9, "obchodná tabuľa", "obchodné tabule", "obchodných tabúľ"),
         "exchange": (15, "kurzová tabuľa", "kurzové tabule", "kurzových tabúľ"), "fund_hourglass": (12, "presýpacie hodiny fondu", "presýpacie hodiny fondu", "presýpacích hodín fondu"),
         "fund_scales": (25, "váhy dvoch miest", "váhy dvoch miest", "váh dvoch miest"), "chess_table": (3, "šachový stôl", "šachové stoly", "šachových stolov")}


def functional(states):
    n = {}
    for s in states:
        if s.startswith("realms_economy:") and ":biz_" not in s: n[s.split(":")[1].split("[")[0]] = n.get(s.split(":")[1].split("[")[0], 0) + 1
    out = []
    for k, (p, a, b, c) in PARTS.items():
        if k in n: q = n[k] // p; out.append(f"{q} {a if q == 1 else b if q < 5 else c}")
    return out


def price(s):
    """Cena bloku v eurách rovnako ako v poisťovni (FinanceWorld.price): materiál krát 3 za prácu."""
    if any(w in s for w in ("grass", "dirt", "leaves", "light[", "air")) and "stairs" not in s: return 0
    m = 8 if s.startswith("bricks") else 1 if "spruce" in s or "oak" in s else 3 if "brick" in s or "glass" in s or "terracotta" in s else 2
    return m * 3


v = lib.VENUES[names[0]]
v["fn"]()
interier.dense()
for late in lib.LATE: late()
lib.bloky.finish()
added = interier.autolight()
check = interier.audit(v.get("start") or (0, 1, 12))
holes = [c for c in lib.sada.roofs if not lib.is_roof(c) and (lib.kit.blocks.get(c, lib.AIR) == lib.AIR or not lib.kit._full(lib.kit.blocks[c]))]
if lib.MOD_PLAN: cells, models, dropped = plany.collect(out / names[0])
else:
    lib.meadow()
    cells, models, dropped = proto.export(out / names[0], v["name"])
solid = [k for k, s in lib.kit.blocks.items() if not any(w in s for w in ("leaves", "log[", "tulip", "grass", "poppy", "dandelion", "cornflower", "allium", "bluet", "daisy"))]
xs, ys, zs = zip(*[k for k in solid if k[1] >= 0])
lot = [min(xs), min(zs), max(xs), max(zs)]
meta = {k: v[k] for k in ("id", "kind", "tier", "name", "size", "blocks", "note")} | {"count": len(solid), "shaped": cells, "price": round((sum(price(lib.kit.blocks[k]) for k in solid) + cells * 6) / 1000) * 1000, "height": max(max(ys), max((b[4] / 16 for b in lib.kit.boxes), default=0), max((c[1] + 1 for c in lib.sada.items), default=0))}
meta["audit"] = check | {"added": added, "shapes": models}
meta["lot"] = lot
meta["parts"] = {k: n for k, (p, *_) in PARTS.items() if (n := sum(f":{k}[" in s for s in lib.kit.blocks.values()) // p)}
meta["blocks"] = functional(lib.kit.blocks.values())
(out / names[0] / "meta.json").write_text(json.dumps(meta, ensure_ascii=False))
print(names[0], len(solid), "blokov,", cells, "tvarovaných,", models, "tvarov, sada", len(lib.sada.items), "blokov, zahodené", dropped, "výška", round(meta["height"]), "rozsah", min(xs), max(xs), min(zs), max(zs))
print("  svetlá +%d, tmavé %d (min %d), nedostupné %s" % (added, check["lights"], check["minlight"], check["unreached"]))
KINDS = {"Komerčná banka": ("player_bank_branch", "player_bank_atm"), "Poisťovňa": ("insurance_plaque", "insurance_table"), "Investičná spoločnosť": ("contract_table", "exchange"), "Burza": ("exchange",)}
count = {k: sum(f":{k}[" in s for s in lib.kit.blocks.values()) for k in PARTS}
bad = [k for k in KINDS.get(v["kind"], ()) if not count[k]] + [f"{k} {n}/{PARTS[k][0]}" for k, n in count.items() if n % PARTS[k][0]]
if bad: print("  chýbajúce alebo neúplné funkčné bloky", bad, "<<<")
if holes: print("  diery v streche", sorted(holes)[:6], [lib.sada.items.get(c, ("",))[0] or lib.kit.blocks.get(c) for c in sorted(holes)[:6]], "<<<")
for r in check["rooms"]: print("  %-28s plocha %3d voľné %3d dostupné %3d prázdny štvorec %d svetlo %d" % (r["name"], r["area"], r["free"], r["reach"], r["empty"], r["light"]), "" if r["reach"] >= r["free"] * .9 and r["empty"] < 6 and r["light"] > 7 else "  <<<")
