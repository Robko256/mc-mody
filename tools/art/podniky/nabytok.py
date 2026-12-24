#!/usr/bin/env python3
"""Druh nábytku pre každý tvar stavebnej sady (`podniky/nabytok.txt`) a zhasnuté modely svietidiel.

Hra podľa druhu vie, čo má kus robiť: na stoličku sa sadá, regál sa otvára, sejf pýta PIN, lampa sa zhasína (Java `content/Fittings`).
Čísla tvarov sa NEMENIA: každá stavba sa len znova vygeneruje v pamäti a tvary sa nájdu podľa obsahu hotových modelov.
Použitie: `python3 tools/art/podniky/nabytok.py` (asi 2 minúty). Spúšťa sa po `plany.py` a `civ/palac.py`.
"""
import collections, json, os, subprocess, sys, tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
RES = HERE.parents[2] / "economy/src/main/resources"
MODELS = RES / "assets/realms_economy/models/block/biz"
sys.path[:0] = [str(HERE), str(HERE.parent / "civ"), str(HERE.parent / "cb")]

# funkcia generátora → druh v hre (ostatné tvary sú ozdoba a do zoznamu nejdú)
KIND = {"chair": "seat", "armchair": "seat", "bench": "seat", "ledger_shelf": "shelf", "filing": "shelf", "safe": "safe", "deposit_boxes": "boxes", "gold_bars": "gold", "coins": "gold",
        "desk_top": "desk", "writing_desk": "writing", "meeting_top": "meeting", "round_table": "table", "teller": "teller", "price_board": "prices", "globe": "globe", "tall_clock": "clock",
        "bell": "bell", "telescope": "telescope", "fireplace": "fire", "buckets": "buckets",
        **{n: "lamp" for n in "hanging_lamp wall_lamp chandelier lantern_box ceiling_lamp floor_lamp".split()}}
DARK = {"flame": "soot", "ember": "soot", "glow": "gold_dark"}   # textúra plameňa po zhasnutí


def one(source, name, out):
    import parts                                          # prvky CB sú obalené, bez mena by sa nedali rozlíšiť
    for n, f in vars(parts).items():
        if callable(f) and getattr(f, "__name__", "") == "wrapped": f.__name__ = n
    import lib, interier
    from lib import kit, sada
    if source == "podniky":
        import banka, banka_nove, poistovna, poistovna_nove, investicna, investicna_nove, moderne
        lib.VENUES[name]["fn"]()
        interier.dense()
        for late in lib.LATE: late()
        lib.bloky.finish()
        interier.autolight()
    else:
        import palac
        with tempfile.TemporaryDirectory() as t: palac.jedna(name, Path(t))
    got = {}
    for key, v in sada._cache.items():
        if key[0] not in KIND: continue
        for shape in v[0].values():
            if shape[0] != "box": continue
            m = kit._model([tuple(e[:5]) for e in json.loads(json.dumps(shape[1]))])
            m["textures"] = {a: t.replace("block/cb/", "block/biz/") for a, t in m["textures"].items()}
            got[json.dumps(m, separators=(",", ":"))] = KIND[key[0]]
    Path(out).write_text(json.dumps(got))


def unlit():
    """Ku každému svietidlu a kozubu model bez žiary a stav `lit=false`."""
    for block in ("biz_lamp", "biz_glow"):
        path = RES / f"assets/realms_economy/blockstates/{block}.json"
        var = {}
        for k, v in json.loads(path.read_text())["variants"].items():
            if "lit=" in k:
                if k.endswith("lit=false"): continue
                k = k.removesuffix(",lit=true")
            name = v["model"].split("/")[-1]
            m = json.loads((MODELS / f"{name}.json").read_text())
            var[f"{k},lit=true"] = v
            if not any(e.get("light_emission") for e in m.get("elements", ())):
                var[f"{k},lit=false"] = v
                continue
            for e in m["elements"]: e.pop("light_emission", None)
            m["textures"] = {a: t.rsplit("/", 1)[0] + "/" + DARK.get(t.split("/")[-1], t.split("/")[-1]) if "block/biz/" in t else t for a, t in m["textures"].items()}
            (MODELS / f"{name}_off.json").write_text(json.dumps(m, separators=(",", ":")))
            var[f"{k},lit=false"] = v | {"model": v["model"] + "_off"}
        path.write_text(json.dumps({"variants": var}, separators=(",", ":")))


def main():
    import lib, banka, banka_nove, poistovna, poistovna_nove, investicna, investicna_nove, moderne, palac
    jobs = [("podniky", n) for n in lib.VENUES] + [("palac", n) for n in palac.STAVBY]
    where = collections.defaultdict(list)
    for f in MODELS.glob("*.json"):
        if not f.stem.endswith("_off"): where[f.read_text()].append(f.stem)
    kinds = collections.defaultdict(collections.Counter)
    with tempfile.TemporaryDirectory() as t:
        run = []
        for i, j in enumerate(jobs):
            if len(run) >= (os.cpu_count() or 2) and run.pop(0).wait(): raise SystemExit("stavba zlyhala")
            run.append(subprocess.Popen([sys.executable, __file__, *j, f"{t}/{i}.json"], stdout=subprocess.DEVNULL))
        if any([p.wait() for p in run]): raise SystemExit("stavba zlyhala")
        for f in Path(t).glob("*.json"):
            for model, kind in json.loads(f.read_text()).items():
                for name in where.get(model, ()): kinds[name][kind] += 1
    rows = collections.defaultdict(lambda: collections.defaultdict(list))
    for name, c in kinds.items():
        block, part = name.rsplit("_", 1)
        if not block.startswith("own"): rows["biz_" + block][c.most_common(1)[0][0]].append(int(part))
    lines = [f"{b} {k} {','.join(map(str, sorted(p)))}" for b in sorted(rows) for k, p in sorted(rows[b].items())]
    (RES / "data/realms_economy/podniky/nabytok.txt").write_text("\n".join(lines) + "\n")
    unlit()
    print("\n".join(f"{l.split()[0]} {l.split()[1]}: {len(l.split()[2].split(','))}" for l in lines))
    for b in ("lamp", "seat", "table", "shelf", "safe", "teller", "glow"):
        miss = [p for f in MODELS.glob(f"{b}_*.json") if (p := f.stem.split("_", 1)[1]).isdigit() and f.stem not in kinds]
        if miss: print("bez druhu", b, sorted(map(int, miss)))


if __name__ == "__main__":
    if len(sys.argv) == 4: one(*sys.argv[1:])
    else: main()
