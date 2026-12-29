"""Kontrola a dotiahnutie prevzatej stavby: dostupnosť z ulice, svetlo, výťah, funkčné bloky. Pracuje nad kit.blocks."""
import collections

FLOWERS = ("poppy", "dandelion", "cornflower", "allium", "azure_bluet", "oxeye_daisy", "short_grass", "tall_grass", "fern", "dead_bush", "lily_of_the_valley", "blue_orchid")
THIN = ("torch", "carpet", "pressure_plate", "button", "ladder", "vine", "sign", "banner", "rail", "lever", "candle", "sapling", "tulip", "mushroom", "redstone_wire", "tripwire", "lantern", "flower_pot", "chain", "town_banner_red", "town_banner_teal", "town_banner_gold", "town_awning_red", "town_awning_teal", "town_awning_gold", "flower_box", "town_clock", "town_tower_clock", "town_medallion", "town_garland", "town_spout",
        "korun_awning_red", "korun_awning_blue", "korun_awning_gold", "korun_shutter_wine", "korun_shutter_blue", "korun_flowerbox", "korun_sign_bread", "korun_sign_mug", "korun_sign_scissors", "korun_sign_coin", "korun_vine")
SEE = ("stairs", "slab", "glass", "fence", "wall", "trapdoor", "door", "leaves", "bars", "pane", "chest", "bed", "lectern", "barrel", "anvil", "cauldron", "campfire", "lift", "scaffolding", "shutter", "town_window", "casement", "glazing", "town_arch", "town_arcade", "town_pillar", "town_lion", "town_statue", "town_gong", "balustrade", "pedestal", "town_goods", "korun_window", "shopfront", "_slope", "_steep_")
GLOW = {"torch": 14, "wall_torch": 14, "lantern": 15, "town_lantern": 15, "glowstone": 15, "shroomlight": 15, "sea_lantern": 15, "campfire": 15, "jack_o_lantern": 15, "fire": 15, "lava": 15, "end_rod": 14, "town_bath_stove": 11,
        "soul_lantern": 10, "soul_torch": 10, "soul_wall_torch": 10, "ochre_froglight": 15, "pearlescent_froglight": 15, "verdant_froglight": 15, "lift": 10}
N6 = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))


def plain(s):
    """Holé meno bloku; farba dverí mesta sa neberie do úvahy."""
    n = s.split("[")[0].split(":")[-1]
    return "korun_door" if n.startswith("korun_door_") else n


def audit(B, fix=True):
    """B = {(x, y, z): 'blok[stavy]'}. Vráti správu; pri fix doplní svetlá a výťah priamo do B."""
    name = lambda c: plain(B[c]) if c in B else "air"

    def free(c):
        if c not in B: return c[1] >= 0
        n = name(c)
        if n in ("air", "light", "water") or n in FLOWERS or any(n.endswith(t) or n == t for t in THIN) or n.endswith("_door") or n.endswith("fence_gate"): return True
        return (n.endswith("trapdoor") or n.endswith("shutter")) and "open=true" in B[c]
    clear = lambda c: free(c) or any(t in name(c) for t in SEE)
    stand = lambda c: free(c) and free((c[0], c[1] + 1, c[2])) and not free((c[0], c[1] - 1, c[2]))
    climb = lambda c: name(c) in ("ladder", "vine", "scaffolding", "water")
    body = [c for c in B if c[1] >= 0 and name(c) not in ("air", "light") and name(c) not in FLOWERS]
    x0, x1, z0, z1 = min(c[0] for c in body), max(c[0] for c in body), min(c[2] for c in body), max(c[2] for c in body)
    box = lambda c: x0 - 3 <= c[0] <= x1 + 3 and z0 - 3 <= c[2] <= z1 + 3 and -4 <= c[1] <= 80
    top = max(c[1] for c in body)
    roofed = lambda c: any(not free((c[0], y, c[2])) for y in range(c[1] + 2, top + 1))

    def walk(starts):
        seen, q = set(starts), collections.deque(starts)
        while q:
            x, y, z = q.popleft()
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                for dy in (0, 1, -1, -2, -3):
                    c = (x + dx, y + dy, z + dz)
                    if c in seen or not box(c) or not stand(c): continue
                    if dy > 0 and not free((x, y + 2, z)): continue
                    if dy < 0 and not all(free((c[0], yy, c[2])) for yy in range(c[1], y + 2)): continue
                    seen.add(c); q.append(c); break
            for dy in (1, -1):
                c = (x, y + dy, z)
                if c not in seen and box(c) and (climb(c) or climb((x, y, z))) and free(c) and (free((x, c[1] + 1, z)) or dy < 0): seen.add(c); q.append(c)
        return seen
    street = [c for c in ((x, y, z) for x in (x0 - 3, x1 + 3) for z in range(z0 - 3, z1 + 4) for y in range(0, 4)) if stand(c)][:8]
    seen = walk(street)
    rooms = [c for c in ((x, y, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1) for y in range(0, top + 1)) if stand(c) and roofed(c)]
    inside = [c for c in rooms if c in seen]

    def light():
        L, q = {}, collections.deque()
        for c in B:
            g = GLOW.get(name(c), 0)
            if g and "lit=false" not in B[c]: L[c] = g; q.append(c)
        while q:
            c = q.popleft()
            for d in N6:
                n = (c[0] + d[0], c[1] + d[1], c[2] + d[2])
                if box(n) and clear(n) and L.get(n, 0) < L[c] - 1: L[n] = L[c] - 1; q.append(n)
        return L
    L = light()
    dark0 = [c for c in inside if L.get(c, 0) <= 7]
    added = 0
    while fix and added < 80:
        dark = [c for c in inside if L.get(c, 0) <= 7]
        if not dark: break
        best = None
        for c in dark:
            x, y, z = c
            h = next((k for k in range(2, 7) if not free((x, y + k, z))), 0)
            if h >= 3 and (x, y + h - 1, z) not in B or h >= 3 and name((x, y + h - 1, z)) == "air": best = ((x, y + h - 1, z), "lantern[hanging=true]"); break
            for d, f in (((1, 0), "west"), ((-1, 0), "east"), ((0, 1), "north"), ((0, -1), "south")):
                wc = (x + d[0], y + 1, z + d[1])
                if not clear(wc) and name((x, y + 1, z)) == "air": best = ((x, y + 1, z), f"wall_torch[facing={f}]"); break
            if best: break
        if not best: break
        B[best[0]] = best[1]; added += 1; L = light()
    dark = [c for c in inside if L.get(c, 0) <= 7]
    # výťah: stĺpec, ktorý je voľný na čo najviac poschodiach
    lift = 0
    floors = sorted({c[1] for c in inside})
    if fix and floors and floors[-1] - floors[0] >= 10:
        col = collections.defaultdict(list)
        for c in inside:
            if all(name((c[0] + dx, c[1], c[2] + dz)) == "air" or (c[0] + dx, c[1], c[2] + dz) not in B for dx in (-1, 0, 1) for dz in (-1, 0, 1)) or True: col[(c[0], c[2])].append(c[1])
        ok = lambda ys: [y for i, y in enumerate(sorted(ys)) if i == 0 or y - sorted(ys)[i - 1] >= 3]
        (x, z), ys = max(col.items(), key=lambda kv: (len(ok(kv[1])), max(kv[1]) - min(kv[1])))
        ys = ok(ys)
        if len(ys) >= 3 and all(name((x, y, z)) == "air" or (x, y, z) not in B for y in ys):
            for y in ys: B[(x, y - 1, z)] = "realms_economy:lift"
            lift = len(ys)
    beds = [c for c in B if name(c).endswith("_bed") and "part=head" in B[c]]
    near = lambda c: any((c[0] + dx, c[1] + dy, c[2] + dz) in seen for dx in (-1, 0, 1) for dz in (-1, 0, 1) for dy in (-1, 0, 1))
    huts = [c for c in B if name(c) == "lectern"]
    return dict(rozmer=f"{x1 - x0 + 1} × {z1 - z0 + 1}", vyska=top + 1, blokov=len(body), miest=len(rooms), dostupne=round(100 * len(inside) / max(1, len(rooms))), postele=len(beds), postele_ok=sum(map(near, beds)),
                tma_pred=len(dark0), svetla=added, tma=len(dark), vytah=lift, najvyssie=(floors[-1] if floors else 0), pult=len(huts), pult_ok=sum(map(near, huts)))
