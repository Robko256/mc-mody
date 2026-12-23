#!/usr/bin/env python3
"""Návrhy stavieb Civilization. Použitie: python3 tools/art/civ/main.py <priečinok> [stavba …] (bez mien všetky, súbežne)."""
import json, subprocess, sys, time
from pathlib import Path
import os
if os.environ.get('CIV_SET') == 'mc': import minecolonies
elif os.environ.get('CIV_SET') == 'mesta': import zamerania
else: import stavby
import lib, proto

out = Path(sys.argv[1])
names = sys.argv[2:] or list(lib.VENUES)
if len(names) > 1:
    todo, run, bad = list(names), [], 0
    while todo or run:
        while todo and len(run) < 3: run.append((todo[0], subprocess.Popen([sys.executable, __file__, str(out), todo.pop(0)])))
        time.sleep(.1)
        for n, p in [r for r in run if r[1].poll() is not None]:
            bad |= p.returncode
            run.remove((n, p))
    sys.exit(bad)
v = lib.VENUES[names[0]]
v["fn"]()
for late in lib.LATE: late()
lib.meadow()
cells, models, dropped = proto.export(out / names[0], v["name"])
if "zamerania" in sys.modules: sys.modules["zamerania"].pack(out / names[0] / "pack")
solid = [k for k, s in lib.kit.blocks.items() if not any(w in s for w in ("leaves", "log[axis=y]", "tulip", "grass", "poppy", "dandelion", "cornflower", "allium", "bluet", "daisy"))]
xs, ys, zs = zip(*[k for k in solid if k[1] >= 0])
meta = {k: v[k] for k in ("id", "kind", "tier", "name", "size", "blocks", "note")} | {"count": len(solid), "shaped": cells, "height": max([max(ys)] + [b[4] / 16 for b in lib.kit.boxes])}
(out / names[0] / "meta.json").write_text(json.dumps(meta, ensure_ascii=False))
print(names[0], len(solid), "blokov,", cells, "tvarovaných,", models, "tvarov, zahodené", dropped, "výška", round(meta["height"]))
