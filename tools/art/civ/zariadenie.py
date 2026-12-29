#!/usr/bin/env python3
"""Zariadenie stavieb osady skutočným nábytkom (docs/civilization/30).

Použitie: python3 tools/art/civ/zariadenie.py [plán …]   (bez mien všetky plány okrem Hlavného mesta a verejných budov, tie si zariadi `verejne.py`; spúšťať ako posledné, po `detaily.py` a `domy.py`).
1. Náhradky sa vymenia: schod s tabuľkami = stolička, plot s nášľapnou platňou alebo kobercom = stôl, prázdny kvetináč dostane kvet.
2. Izby sa zariadia podľa toho, na čo sú: spálňa, kuchyňa, krčma, dielňa, úrad. Kus sa položí len k plnému múru, nikdy k dverám, schodom
   a rebríku, a len ak po ňom ostane dostupné všetko, čo bolo (rovnaká chôdza ako v `kontrola.py`).
Dá sa spustiť opakovane, výsledok je rovnaký.
"""
import sys, zlib, collections
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from detaily import load, save, outside, base, RES
from okolie import soft
import kontrola

NS = "realms_civilization:"
DIRS = {"north": (0, -1), "east": (1, 0), "south": (0, 1), "west": (-1, 0)}
OPP = {"north": "south", "south": "north", "west": "east", "east": "west"}
WOOD = {"craft": "spruce", "trade": "oak", "finance": "dark_oak", "university": "birch", "harbor": "spruce", "industry": "dark_oak"}
POT = {"craft": "poppy", "trade": "red_tulip", "finance": "white_tulip", "university": "allium", "harbor": "cornflower", "industry": "dandelion"}
# druh stavby: (kusy k múru, police, závesné rámy, prestretie stolov, závesy)
FLOOR, SHELF, HANG, SET, CURTAIN = range(5)
FOOD, WORK, DESK = (2, 1, 2), (0, 0, 1), (3, 3, 1)
KINDS = {
    "kitchen": (("counter3", "counter2", "counter0", "counter1"), (0, 1), (1, 0, 2), FOOD, False), "bakery": (("counter3", "counter0", "counter1"), (1, 0), (2, 0), FOOD, False),
    "tavern": (("counter2", "bench", "counter1", "bench"), (0, 1), (1,), FOOD, True), "brewery": (("counter0", "wardrobe"), (1,), (0,), FOOD, False),
    "infirmary": (("counter2", "nightstand", "wardrobe", "counter0"), (1, 1, 2), (0,), DESK, True), "farm": (("counter0", "bench"), (3, 1), (0,), FOOD, False), "forester": (("wardrobe", "bench"), (3,), (0,), FOOD, False),
    "smithy": (("counter0", "bench"), (3,), (), WORK, False), "sawmill": (("counter0", "bench"), (3,), (), WORK, False), "masonry": (("counter0", "bench"), (3,), (), WORK, False), "mine": (("wardrobe", "bench"), (3,), (), FOOD, False),
    "builder": (("wardrobe", "counter0", "bench"), (3, 2), (), DESK, False), "warehouse": (("bench", "wardrobe"), (3,), (), DESK, False), "shipyard": (("counter0", "bench"), (3, 2), (), DESK, False), "port": (("bench", "wardrobe"), (3, 2), (), DESK, False),
    "guardhouse": (("wardrobe", "bench"), (3, 0), (), FOOD, False), "market": (("counter0", "bench"), (1, 0), (0,), FOOD, False), "school": (("wardrobe", "bench"), (2,), (), DESK, True), "academy": (("wardrobe", "bench"), (2,), (), DESK, True),
    "office": (("wardrobe", "bench"), (2,), (), DESK, True), "town_hall": (("wardrobe", "bench"), (2,), (), DESK, True), "treasury": (("wardrobe", "bench"), (2,), (), DESK, True), "church": (("bench",), (2,), (), DESK, False),
    "baths": (("bench", "wardrobe", "nightstand"), (1, 2), (), FOOD, False), "arena": (("bench", "wardrobe"), (3,), (), WORK, False)}
HOME = (("counter3", "counter2", "counter0", "counter1"), (0, 1, 2), (0, 2, 1), FOOD, True)
BEDROOM = (("wardrobe", "bench"), (2,), (), DESK, True)
AUTO = ("_counter", "_wall_shelf", "_wardrobe", "_nightstand", "_hanger", "_curtain", "_bench")
THINGS = ("chest", "barrel", "furnace", "smoker", "blast_furnace", "crafting_table", "lectern", "loom", "cartography_table", "smithing_table", "anvil", "composter", "brewing_stand", "cauldron", "water_cauldron")
WINDOWS = ("glass_pane", "town_window", "town_casement", "korun_window_wood", "korun_window_stone", "korun_window_white")
AIRY = ("_wall_shelf", "_hanger", "_curtain")


def h(*a): return zlib.crc32(":".join(map(str, a)).encode())


class Dom:
    def __init__(self, pid, focus, kind, bounds, own=False):
        """own = stavba už má nábytok z vlastného nástroja (`verejne.py`): nič sa neodstraňuje, doplnia sa len závesy, police a rámy."""
        self.own = own
        self.pid, self.kind, self.B, self.w = pid, kind, load(pid), WOOD[focus]
        self.pot, self.bounds = POT[focus], bounds
        for c in [] if own else [c for c, s in self.B.items() if s.startswith(NS) and base(s).split(":")[-1].endswith(AUTO) and base(s).split(":")[-1].startswith(tuple(WOOD.values()))]: self.drop(c)
        self.count = collections.Counter()

    def drop(self, c):
        """Uvoľní bunku; pod zemou musí ostať zapísaný vzduch, inak by sa pivnica zasypala."""
        if c[1] < 0: self.B[c] = "minecraft:air"
        else: self.B.pop(c, None)

    def name(self, c): return kontrola.plain(self.B[c]) if c in self.B else "air"
    def free(self, c):
        if c not in self.B: return c[1] >= 0
        n, s = self.name(c), self.B[c]
        if n in ("air", "light", "water") or n in kontrola.FLOWERS or n.endswith(AIRY) or any(n.endswith(t) for t in kontrola.THIN) or n.endswith("_door") or n.endswith("fence_gate"): return True
        return (n.endswith("trapdoor") or n.endswith("shutter")) and "open=true" in s
    def empty(self, c): return self.name(c) == "air"
    def full(self, c):
        """Plný múr, na ktorom drží nábytok."""
        n = self.name(c)
        return c in self.B and not self.free(c) and not any(t in n for t in kontrola.SEE) and n not in THINGS and (n.startswith(("town_brick", "town_plaster", "town_marble", "korun_")) or not self.B[c].startswith(NS)) and "biz_" not in n and n != "bookshelf"
    def stand(self, c): return self.free(c) and self.free((c[0], c[1] + 1, c[2])) and not self.free((c[0], c[1] - 1, c[2]))
    def put(self, c, piece, **st):
        self.B[c] = f"{NS}{self.w}_{piece}" + ("[" + ",".join(f"{k}={v}" for k, v in sorted(st.items())) + "]" if st else "")

    # ---- 1. náhradky
    def swap(self):
        B, sets = self.B, self.rules(None)[SET]
        for c, s in sorted(B.items()):
            n, (x, y, z) = self.name(c), c
            if (n.endswith("pressure_plate") or n.endswith("carpet")) and self.name((x, y - 1, z)).endswith("_fence") and not self.name((x, y - 2, z)).endswith("_fence"):
                self.drop(c)
                self.put((x, y - 1, z), "table", set=sets[h(self.pid, x, z) % 3] if h(self.pid, "s", x, z) % 5 else 0); self.count["stôl"] += 1
            elif n == "flower_pot": B[c] = "minecraft:potted_" + self.pot
        tables = {c for c in B if self.name(c).endswith("_table") and B[c].startswith(NS + self.w)}
        for c, s in sorted(B.items()):
            if c not in B or not self.name(c).endswith("_stairs") or "half=bottom" not in s: continue
            x, y, z = c
            back = s.split("facing=")[1].split(",")[0].rstrip("]")
            signs = [(x + dx, y, z + dz) for f, (dx, dz) in DIRS.items() if self.name((x + dx, y, z + dz)).endswith("wall_sign") and f"facing={f}" in B[x + dx, y, z + dz]]
            dx, dz = DIRS[OPP[back]]
            if not signs and (x + dx, y, z + dz) not in tables or not self.free((x, y + 1, z)): continue
            for q in signs: self.drop(q)
            self.put(c, "chair", facing=OPP[back]); self.count["stolička"] += 1

    # ---- 2. izby
    def walk(self):
        x0, z0, x1, z1 = self.bounds
        top = max(c[1] for c in self.B)
        starts = [c for c in ((x, y, z) for x in range(x0 - 2, x1 + 3) for z in range(z0 - 2, z1 + 3) if x < x0 or x > x1 or z < z0 or z > z1 for y in (0,))]
        ok = lambda c: x0 - 2 <= c[0] <= x1 + 2 and z0 - 2 <= c[2] <= z1 + 2 and -5 <= c[1] <= top + 2
        ground = lambda c: c[1] == 0 and not (x0 <= c[0] <= x1 and z0 <= c[2] <= z1)
        stand = lambda c: ground(c) or self.stand(c)
        climb = lambda c: self.name(c) in ("ladder", "vine", "scaffolding", "water")
        seen, q = set(starts), collections.deque(starts)
        while q:
            x, y, z = q.popleft()
            for dx, dz in DIRS.values():
                for dy in (0, 1, -1, -2, -3):
                    c = (x + dx, y + dy, z + dz)
                    if c in seen or not ok(c) or not stand(c): continue
                    if dy > 0 and not self.free((x, y + 2, z)): continue
                    if dy < 0 and not all(self.free((c[0], k, c[2])) for k in range(c[1], y + 2)): continue
                    seen.add(c); q.append(c); break
            for dy in (1, -1):
                c = (x, y + dy, z)
                if c not in seen and ok(c) and (climb(c) or climb((x, y, z))) and self.free(c): seen.add(c); q.append(c)
        return seen

    def rules(self, room):
        home = self.kind in ("house", "large_house")
        if room is not None and any(self.name((x + dx, y, z + dz)).endswith("_bed") for x, y, z in room for dx, dz in DIRS.values()) and self.kind != "infirmary": return BEDROOM
        return HOME if home else KINDS[self.kind]

    def rooms(self, seen):
        out = outside(self.B, *self.bounds)
        top = max(c[1] for c in self.B)
        roof = lambda c: any(self.name((c[0], k, c[2])) not in ("air", "light") and not self.name((c[0], k, c[2])).endswith("leaves") for k in range(c[1] + 2, top + 1))
        inside = {c for c in seen if c not in out and roof(c) and self.stand(c) and not self.name(c).endswith("_door") and not self.name(c).endswith("fence_gate")}
        while inside:
            first = min(inside); inside.remove(first); room, q = {first}, [first]
            while q:
                x, y, z = q.pop()
                for dx, dz in DIRS.values():
                    c = (x + dx, y, z + dz)
                    if c in inside: inside.remove(c); room.add(c); q.append(c)
            if len(room) >= 4: yield room

    def near(self, c, *ends, r=1):
        x, y, z = c
        return any(self.name((x + a, y + k, z + b)).endswith(ends) for a in range(-r, r + 1) for b in range(-r, r + 1) if abs(a) + abs(b) <= r for k in (0, 1, -1))

    def blocks_way(self, room, cells):
        """Zavadziaš? Susedné voľné bunky musia ostať spojené aj bez obsadených a zariadenie musí ostať dostupné."""
        for c in cells:
            x, y, z = c
            near = [(x + a, y, z + b) for a in range(-2, 3) for b in range(-2, 3)]
            left = {n for n in near if n not in cells and self.stand(n)}
            need = [n for n in ((x + dx, y, z + dz) for dx, dz in DIRS.values()) if n in left]
            if not need: return True
            got, q = {need[0]}, [need[0]]
            while q:
                a, _, b = q.pop()
                for dx, dz in DIRS.values():
                    n = (a + dx, y, b + dz)
                    if n in left and n not in got: got.add(n); q.append(n)
            if any(n not in got for n in need): return True
            for dx, dz in DIRS.values():                       # truhlica, posteľ, pracovný stôl
                for dy in (0, 1):
                    t = (x + dx, y + dy, z + dz)
                    if t not in self.B: continue
                    n = self.name(t)
                    thing = n in THINGS or n.endswith("_bed") or self.B[t].startswith(NS) and not n.endswith(AUTO + ("_table", "_chair"))
                    if thing and sum((t[0] + a, y, t[2] + b) in left for a, b in DIRS.values()) < (1 if n.endswith("_bed") else 2): return True
        return False

    def furnish(self, room, tag):
        floor, shelves, hang, sets, curtain = self.rules(room)
        if self.own: floor = ()
        B, pid = self.B, self.pid
        y = next(iter(room))[1]
        bad = lambda c: self.near(c, "_door", "ladder", "fence_gate", "lift") or self.near(c, "_stairs") and any(self.name((c[0] + dx, c[1] + k, c[2] + dz)).endswith("_stairs") for dx, dz in DIRS.values() for k in (0, -1))
        wall = []
        for c in room:
            for f, (dx, dz) in DIRS.items():
                if self.full((c[0] + dx, y, c[2] + dz)) and (c[0] - dx, y, c[2] - dz) in room: wall.append((h(pid, "múr", *c), c, OPP[f])); break
        wall.sort()
        # Závesy na okná.
        if curtain:
            for (px, py, pz), s in sorted(B.items()):
                if not base(s).endswith(WINDOWS) or not y <= py <= y + 2: continue
                for f, (dx, dz) in DIRS.items():
                    c = (px - dx, py, pz - dz)
                    if (c[0], y, c[2]) not in room or not self.empty(c) or self.name((px + dx, py, pz + dz)).endswith(WINDOWS): continue
                    if self.name((c[0], py + 1, c[2])).endswith("_curtain") is False and py == y + 2 and not self.empty(c): continue
                    self.put(c, "curtain", facing=OPP[f], open="true"); self.count["záves"] += 1; break
        busy = lambda c: not self.empty(c) and not self.name(c).endswith("_curtain")
        placed = 0
        def place(c, piece, f):
            nonlocal placed
            tall = piece == "wardrobe"
            up = (c[0], y + 1, c[2]); dx, dz = DIRS[OPP[f]]
            if busy(c) or bad(c) or (busy(up) or not self.empty(up) or not self.full((up[0] + dx, y + 1, up[2] + dz))) and tall or self.blocks_way(room, {c}): return False
            if self.name(c).endswith("_curtain"): return False
            if tall and sum(self.name(q).endswith("_wardrobe") for q in room) > (len(room) >= 40): return False      # jedna skriňa, vo veľkej izbe dve
            if piece.startswith("counter"): self.put(c, "counter", facing=f, kind=piece[-1])
            elif tall: self.put(c, piece, facing=f, half="lower"); self.put(up, piece, facing=f, half="upper")
            elif piece == "nightstand": self.put(c, piece, facing=f, lit="true")
            else: self.put(c, piece, facing=f)
            self.count[piece.rstrip("0123")] += 1; placed += 1
            return True
        # Stôl so stoličkami do väčšej prázdnej izby.
        if not self.own and len(room) >= 16 and not any(self.name((x + a, y, z + b)).endswith("_table") for x, _, z in room for a, b in DIRS.values()) and self.kind != "church":
            for c in sorted(room, key=lambda c: (h(pid, "stôl", *c))):
                x, _, z = c
                ring = [(x + a, y, z + b) for a in range(-2, 3) for b in range(-2, 3)]
                if sum(q in room and self.empty(q) for q in ring) < 23 or bad(c): continue
                self.put(c, "table", set=sets[h(pid, "t", x, z) % 3])
                ax = ("west", "east") if h(pid, "os", x, z) % 2 else ("north", "south")
                for f in ax: self.put((x + DIRS[f][0], y, z + DIRS[f][1]), "chair", facing=OPP[f])
                self.count["stôl"] += 1; self.count["stolička"] += 2
                break
        # Nočný stolík vedľa hlavy postele.
        for _, c, f in list(wall):
            if any("part=head" in B.get((c[0] + dx, y, c[2] + dz), "") for dx, dz in DIRS.values()) and placed < 3: place(c, "nightstand", f)
        limit = placed + min(8, max(1, round(len(wall) * .3)))
        cooks = [c for c in B if c[1] == y and self.name(c) in ("furnace", "smoker", "stove", "crafting_table", "bread_oven")]
        order = sorted(wall, key=lambda t: (min([abs(t[1][0] - a) + abs(t[1][2] - b) for a, _, b in cooks] or [0]), t[0])) if floor and floor[0].startswith("counter") and cooks else wall
        i = 0
        for _, c, f in order:
            if placed >= limit: break
            for k in range(len(floor)):
                if place(c, floor[(i + k) % len(floor)], f): i += k + 1; break
        # Police vo výške očí, najradšej nad linku.
        spots = sorted(wall, key=lambda t: (not self.name(t[1]).endswith(("_counter", "_bench")), t[0]))
        n, most = 0, min(6, max(1, len(wall) // 4))
        for _, c, f in spots:
            if n >= most: break
            up, (dx, dz) = (c[0], y + 1, c[2]), DIRS[OPP[f]]
            if not self.empty(up) or not self.full((up[0] + dx, y + 1, up[2] + dz)) or self.near(c, "_door", "ladder", "_stairs"): continue
            self.put(up, "wall_shelf", facing=f, kind=shelves[(n + h(pid, tag)) % len(shelves)]); n += 1; self.count["polica"] += 1
        # Závesný rám pod strop.
        n = 0
        for c in sorted(room, key=lambda c: h(pid, "rám", *c)):
            if not hang or n >= min(3, max(1, len(room) // 14)): break
            up = (c[0], y + 2, c[2])
            if not self.empty(up) or not self.full((c[0], y + 3, c[2])) or self.near(c, "_door", "ladder", "_stairs", r=2) or self.near(up, "lantern", "_hanger", r=2): continue
            self.put(up, "hanger", facing=("north", "east")[h(pid, *c) % 2], kind=hang[n % len(hang)]); n += 1; self.count["rám"] += 1

    def run(self):
        before = kontrola.audit(dict(self.B), fix=False)
        self.swap()
        seen = self.walk()
        for room in list(self.rooms(seen)):
            keep, count = dict(self.B), self.count.copy()
            self.furnish(room, min(room))
            now = self.walk()
            if any(c not in now and self.stand(c) for c in seen): self.B, self.count = keep, count      # radšej prázdna izba než zatarasená cesta
        after = self.walk()
        lost = [c for c in seen if c not in after and self.stand(c)]
        audit = kontrola.audit({c: s for c, s in self.B.items() if not self.name(c).endswith(AIRY)}, fix=False)
        note = []
        if lost: note.append(f"nedostupné {lost[:4]}")
        if audit["postele_ok"] < before["postele_ok"]: note.append(f"postele {before['postele_ok']} → {audit['postele_ok']}")
        if audit["tma"] > before["tma"] + 2: note.append(f"tma {before['tma']} → {audit['tma']}")
        return note


def own(pid, kind): return pid.endswith(("_m", "_k")) or kind in ("baths", "arena")


if __name__ == "__main__":
    want, total, problems = set(sys.argv[1:]), collections.Counter(), 0
    for r in (l.split(" ") for l in (RES / "stavby.txt").read_text().splitlines() if l.strip()):
        if want and r[0] not in want or r[1] == "capital" or own(r[0], r[2]) or r[2] == "cemetery" or r[2] not in KINDS and r[2] not in ("house", "large_house"): continue
        d = Dom(r[0], r[1], r[2], tuple(map(int, r[3:7])))
        note = d.run()
        if note: problems += 1; print("!", r[0], *note)
        total += d.count
        if want: print(r[0], dict(d.count))
        save(r[0], d.B)
    print(dict(total), "problémov", problems)
