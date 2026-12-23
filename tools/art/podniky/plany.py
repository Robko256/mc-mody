#!/usr/bin/env python3
"""Plány stavieb pre hru: `main.py <priečinok> --mod` pripraví podklady všetkých stavieb a `plany.py <priečinok>` z nich zapíše do modu
stavebnú sadu, jednorazové ozdoby (`biz_own_N`), zoznam `podniky/stavby.txt` a plán každej stavby `podniky/<kľúč>.txt`.

Riadky plánu: `P stav`, `B x y z počet číslo_stavu` (rad v smere x, zdola nahor), `E x y z otočenie povolanie úroveň`, `S x0 y0 z0 x1 y1 z1 smer` (tabuľa s menom firmy).
"""
import json, re, sys
from pathlib import Path
import lib                                               # farby podnikov a cesta k stavebnici
from lib import kit, sada

KIND = {"Komerčná banka": "bank", "Poisťovňa": "insurance", "Investičná spoločnosť": "investment_company", "Burza": "exchange"}
KEY = lambda shape: json.dumps(shape, separators=(",", ":"))


def collect(out: Path):
    """Bunky jednej stavby bez okolia: obyčajné bloky, kusy sady a jednorazové ozdoby (tvar bez ohľadu na natočenie)."""
    out.mkdir(parents=True, exist_ok=True)
    piece = {}
    for c, (b, shape, f) in sada.items.items():
        if c in kit.blocks and (kit._full(kit.blocks[c]) or kit.blocks[c].startswith("realms_economy:")): continue
        piece[c] = (b, KEY(shape), sada.FACE[f])
        kit.blocks[c] = f"realms_economy:{b}[facing=south]"
    old, kit.N6 = kit.N6, tuple(sorted(((x, y, z) for x in (0, 1, -1) for y in (0, 1, -1) for z in (0, 1, -1) if x or y or z), key=lambda d: sum(map(abs, d))))
    cells, _, dropped = kit._cells()
    kit.N6 = old
    kinds = set()
    for c, els in cells.items():
        shape, f = sada.canon(els)
        piece[c] = ("own", KEY(shape), sada.FACE[f])
        kinds.add(piece[c][1])
    plain = {c: s if ":" in s.split("[")[0] else "minecraft:" + s for c, s in kit.blocks.items() if c not in piece}
    for c in kit.dug:
        if c not in plain and c not in piece: plain[c] = "minecraft:air"
    for (x, y, z), l in kit.lights.items():
        for d in ((0, 0, 0),) + kit.N6:
            c = (x + d[0], y + d[1], z + d[2])
            if c not in plain and c not in piece:
                plain[c] = f"minecraft:light[level={l}]"
                break
    (out / "plan.json").write_text(json.dumps({"plain": [[*c, s] for c, s in plain.items()], "piece": [[*c, *p] for c, p in piece.items()], "extra": kit.entities}))
    return len(cells), len(kinds), dropped


def hanging(cells):
    """Odrezané okraje stromov, ktoré rastú tesne za pozemkom: malé kusy vo vzduchu bez dotyku so stavbou."""
    left = {c for c, s in cells.items() if not s.startswith(("minecraft:air", "minecraft:light"))}
    out = []
    while left:
        todo = [left.pop()]
        piece = list(todo)
        while todo:
            x, y, z = todo.pop()
            near = [n for a in (-1, 0, 1) for b in (-1, 0, 1) for d in (-1, 0, 1) if (n := (x + a, y + b, z + d)) in left]
            left.difference_update(near); todo += near; piece += near
        if len(piece) < 10 and min(c[1] for c in piece) > 0: out += piece
    return out


def register(src: Path):
    """Stavby z podkladov, čísla tvarov {(sada, tvar): (blok, číslo)} a celý register {blok: tvary}."""
    venues = []
    for d in sorted(src.iterdir()):
        if (d / "plan.json").exists(): venues.append((json.loads((d / "meta.json").read_text()), json.loads((d / "plan.json").read_text())))
    order = {k: i for i, k in enumerate(KIND)}
    venues.sort(key=lambda v: (order[v[0]["kind"]], v[0]["price"], v[0]["id"]))
    reg = {}
    for _, p in venues:
        for *_, b, k, _f in p["piece"]: reg.setdefault(b, set()).add(k)
    own = sorted(reg.pop("own", ()))
    where = {("own", k): (f"biz_own_{i // sada.OWN}", i % sada.OWN) for i, k in enumerate(own)}
    full = {b: sorted(v) for b, v in reg.items()}
    for i, k in enumerate(own): full.setdefault(f"biz_own_{i // sada.OWN}", []).append(k)
    for b, v in reg.items(): where.update({(b, k): (b, i) for i, k in enumerate(sorted(v))})
    return venues, where, {b: sorted(v) for b, v in full.items()}


def main(src: Path, res: Path):
    venues, where, full = register(src)
    tmp = src / "sada_mod.json"
    tmp.write_text(json.dumps(full))
    print({b: n for b, n in sada.export(tmp, res).items()}, "ozdôb", sum(b == "own" for b, _ in where))
    d = res / "data/realms_economy/podniky"
    index = []
    for m, p in venues:
        x0, z0, x1, z1 = m["lot"]
        ok = lambda x, z: x0 <= x <= x1 and z0 <= z <= z1
        cells = {(x, y, z): s for x, y, z, s in p["plain"] if ok(x, z)}
        for x, y, z, b, k, f in p["piece"]:
            if ok(x, z): cells[x, y, z] = "realms_economy:%s[facing=%s,part=%d]" % (where[b, k][0], f, where[b, k][1])
        for c in hanging(cells): del cells[c]
        pal, lines, run = {}, [], None
        for (x, y, z), s in sorted(cells.items(), key=lambda i: (i[0][1], i[0][2], i[0][0])):
            q = pal.setdefault(s, len(pal))
            if run and run[1:3] == [y, z] and run[4] == q and run[0] + run[3] == x: run[3] += 1; continue
            if run: lines.append("B " + " ".join(map(str, run)))
            run = [x, y, z, 1, q]
        lines.append("B " + " ".join(map(str, run)))
        for e in p["extra"]:
            if e.startswith("SIGN "): lines.append("S " + e[5:])
            else:
                g = re.match(r"ENT (\S+) (\S+) (\S+) .*Rotation:\[(\S+?)f,.*minecraft:(\w+)\",level:(\d)", e)
                lines.append("E " + " ".join(g.groups()))
        (d / f"{m['id']}.txt").write_text("\n".join(["P " + s for s in pal] + lines) + "\n")
        top, low = max(c[1] for c in cells), min(c[1] for c in cells)
        index.append(" ".join(map(str, (m["id"], KIND[m["kind"]], m["price"], x0, z0, x1, z1, low, top, ",".join(f"{k}:{n}" for k, n in m["parts"].items())))))
    (d / "stavby.txt").write_text("\n".join(index) + "\n")


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(__file__).resolve().parents[3] / "economy/src/main/resources")
