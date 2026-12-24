"""Zariadenie miestností podľa účelu, schodiská, automatické osvetlenie a kontrola hotovej stavby (audit)."""
from collections import deque
from lib import *
import bloky
from lib import _full

ROOMS = []                    # všetky miestnosti stavby pre dozariadenie a audit
SOFT = ("carpet", "flower", "tulip", "grass", "poppy", "dandelion", "torch", "light[", "button", "daisy", "bluet", "allium", "cornflower", "_door[")
_D = {"s": (0, 1), "n": (0, -1), "e": (1, 0), "w": (-1, 0)}


def busy(c):
    return (c in sada.items and not sada.thin(sada.items[c])) or (c in blocks and not any(s in blocks[c] for s in SOFT))


def solid(c):
    return c in blocks and _full(blocks[c])


class Room:
    """Obdĺžniková miestnosť: vnútorné bunky x0..x1 × z0..z1, y = úroveň, na ktorej sa stojí, h = svetlá výška.

    Nábytok sa kladie k plným stenám tak, aby dvere, schody a priechod ostali voľné."""

    def __init__(self, x0, z0, x1, z1, y, h, name, *has):
        self.r, self.y, self.h, self.name = (x0, z0, x1, z1), y, h, name
        self.keep = set()
        ROOMS.append(self)
        open_ = {}
        for x in range(x0 - 1, x1 + 2):
            for z in range(z0 - 1, z1 + 2):
                inside = x0 <= x <= x1 and z0 <= z <= z1
                c = (x, y, z)
                if not inside:
                    if (x in (x0 - 1, x1 + 1)) == (z in (z0 - 1, z1 + 1)): continue
                    if solid(c) or solid((x, y + 1, z)): continue
                    if any(k in blocks.get(c, "") for k in ("glass", "_bars", "_wall[", "_fence")): continue                                 # presklená stena
                    if c in sada.items and (sada.items[c][0] not in ("biz_door", "biz_window") or top_of(sada.grid(sada.items[c][1])) > 2): continue      # okno až po zem nie sú dvere
                    dx, dz = (1 if x < x0 else -1 if x > x1 else 0), (1 if z < z0 else -1 if z > z1 else 0)
                    open_.setdefault((dx, dz), []).append((x, z))
                elif "stairs" in blocks.get(c, ""): self.keep |= {(x + a, z + b) for a in (-1, 0, 1) for b in (-1, 0, 1)}
                elif not (solid((x, y - 1, z)) or (x, y - 1, z) in sada.items):       # otvor schodiska v podlahe
                    self.keep |= {(x, z)}

        for (dx, dz), cells in open_.items():                    # priechody; celá otvorená strana (galéria, šikmina podkrovia) nie je priechod
            if len(cells) > .6 * ((z1 - z0 + 1) if dx else (x1 - x0 + 1)) and len(cells) > 3: continue
            self.keep |= {(x + dx * k, z + dz * k) for x, z in cells for k in (1, 2)}
        for a, b, c in LANDINGS:                                 # odpočívadlo a nástup schodov
            if b == y: self.keep |= {(a + i, c + j) for i in range(-2, 3) for j in range(-2, 3) if abs(i) + abs(j) <= 2}

        self.missing = [n for n in has if not self._install(n)]

    def _install(self, n):
        """Funkčný blok podniku dostane miesto skôr než nábytok."""
        if n == "exchange": return self.put(lambda f: panel(f.at(2, 1, 0), n, 5, 3), 5, 4, mid=True, front=0)
        one = lambda f: panel(f.at(1, 0, 0), n, 3, 1)
        return self.centre(3, 2, one) or self.put(one, 3, 2) or self.put(one, 3, 2, back=False, front=0)

    def wall(self, k):
        x0, z0, x1, z1 = self.r
        return {"n": (Frame(x0, self.y, z0, "s"), x1 - x0 + 1), "s": (Frame(x1, self.y, z1, "n"), x1 - x0 + 1), "w": (Frame(x0, self.y, z1, "e"), z1 - z0 + 1), "e": (Frame(x1, self.y, z0, "w"), z1 - z0 + 1)}[k]

    def _free(self, f, i, w, d, hh, back):
        for a in range(i, i + w):
            for q in range(d):
                x, _, z = f.cell(a, 0, q)
                if (x, z) in self.keep or not (self.r[0] <= x <= self.r[2] and self.r[1] <= z <= self.r[3]): return False
                if any(busy((x, self.y + j, z)) for j in range(max(hh, 2))): return False
            slope = any(is_roof(f.cell(a, j, -q)) for q in (1, 2) for j in range(-1, hh + 1))      # v podkroví stačí za chrbtom šikmina
            if back and not slope and any(not solid(f.cell(a, j, -1)) for j in range(hh)): return False
        return True

    def put(self, fn, w=1, hh=2, d=1, sides="nwes", n=1, back=True, mid=False, front=1):
        """Položí `fn(rámec)` n-krát k prvej vhodnej stene; mid = uprostred steny, inak od rohu. front = voľné bunky pred kusom."""
        done = 0
        for k in sides:
            f, L = self.wall(k)
            order = sorted(range(L - w + 1), key=lambda i: abs(i + w / 2 - L / 2)) if mid else range(L - w + 1)
            for i in order:
                if done >= n: return done
                if self._free(f, i, w, d, hh, back):
                    if front and any(busy((c[0], self.y, c[2])) and sada.items.get((c[0], self.y, c[2]), ("",))[0] != "biz_seat" for c in (f.cell(a, 0, d) for a in range(i, i + w))): continue
                    fn(f.at(i, 0, 0))
                    done += 1
        return done

    def centre(self, w, d, fn, f="s", dx=0, dz=0):
        """Kus w × d buniek do stredu miestnosti (f = natočenie), ak je tam voľno."""
        x0, z0, x1, z1 = self.r
        W, D = (w, d) if f in "sn" else (d, w)
        for off in sorted(((a, b) for a in range(-6, 7) for b in range(-6, 7)), key=lambda q: abs(q[0]) + abs(q[1])):
            a, b = (x0 + x1 + 1 - W) // 2 + dx + off[0], (z0 + z1 + 1 - D) // 2 + dz + off[1]
            if a < x0 or b < z0 or a + W - 1 > x1 or b + D - 1 > z1: continue
            if any((x, z) in self.keep or busy((x, self.y, z)) or busy((x, self.y + 1, z)) for x in range(a, a + W) for z in range(b, b + D)): continue
            fr = {"s": Frame(a, self.y, b, "s"), "n": Frame(a + W - 1, self.y, b + D - 1, "n"), "e": Frame(a, self.y, b + D - 1, "e"), "w": Frame(a + W - 1, self.y, b, "w")}[f]
            fn(fr)
            return True
        return False

    def rug(self, pad=1, kind=1):
        x0, z0, x1, z1 = self.r
        if x1 - x0 < 2 * pad + 1 or z1 - z0 < 2 * pad + 1: return
        for x in range(x0 + pad, x1 - pad + 1):
            for z in range(z0 + pad, z1 - pad + 1):
                c = (x, self.y, z)
                edge = x in (x0 + pad, x1 - pad) or z in (z0 + pad, z1 - pad)
                col = RUGS[THEME.get("blue", "blue")][edge]
                if c in blocks or not solid((x, self.y - 1, z)): continue
                if c in sada.items: Frame(*c).box(0, 0, 0, 16, 1, 16, f"minecraft:block/{col}_wool")
                else: put(*c, col + "_carpet")


RUGS = {"green": ("green", "brown"), "burg": ("red", "brown"), "petrol": ("cyan", "gray"), "blue": ("blue", "gray")}


def _paint(r, kinds="land ship house portrait chart map".split(), n=1):
    for i in range(n):
        k = kinds[(sum(map(abs, r.r)) + r.y + i) % len(kinds)]
        r.put(lambda f: painting(f, 28, 22, 2, 24, k, seed=i + r.y), 2, 3, front=0, sides="ewsn"[(i + r.y) % 2:] + "ew", mid=True)


def _small_desk(r):
    """Malá miestnosť: stôl so stoličkou tam, kde sa zmestí (najprv voľne, potom pri stene)."""
    def one(g): desk_top(g, 2, True); chair(Frame(*g.cell(0, 0, 1), sada.OPP[g.f]))
    for f in "sewn":
        if r.centre(2, 2, one, f): return
    if not r.put(one, 2, 2, 2, back=False, front=0): r.put(lambda f: round_table(f, 8, "papers"), 1, 2, back=False)


def office(r, chief=False):
    """Kancelária: stôl s úradníkom, stolička pre klienta, spisy."""
    side = max("snew", key=lambda k: sum(solid(r.wall(k)[0].cell(i, 1, -1)) for i in range(r.wall(k)[1])))
    x0, z0, x1, z1 = r.r
    f = "s" if z1 - z0 >= x1 - x0 else "e"

    def work(g):
        desk(g.at(0, 0, 1), 2)
        a = g.at(0, 0, 0)
        c = a.cell(0, 0, 0)
        npc(c[0], r.y, c[2] , {"s": 0, "e": -90, "n": 180, "w": 90}[g.f], "librarian" if not chief else "cartographer", level=5 if chief else 3)
        q = g.at(0, 0, 3)
        chair(Frame(q.x, q.y, q.z, sada.OPP[q.f]))
    n = max(1, (x1 - x0 + 1) * (z1 - z0 + 1) // 26)
    if not sum(r.centre(2, 4, work, f) for i in range(n if not chief else 1)) and not r.centre(2, 4, work, "e" if f == "s" else "s"): _small_desk(r)
    if chief: r.put(lambda f: fireplace(f, r.h), 3, r.h, 2, mid=True) if r.h >= 4 else None
    r.put(lambda f: ledger_shelf(f, 2, min(3, r.h), r.y), 2, min(3, r.h), n=2 if chief else 1)
    r.put(lambda f: filing(f, 1, 2), 1, 2, n=2)
    if chief: r.put(globe, 1, 1); r.put(lambda f: armchair(f), 1, 1, n=2)
    _paint(r, n=2); r.put(lambda f: plant(f, r.y), 1, 1, n=2, sides="sewn"); r.rug()


def board(r):
    """Zasadačka: dlhý stôl so stoličkami, knihy, obrazy."""
    x0, z0, x1, z1 = r.r
    W, D = x1 - x0 + 1, z1 - z0 + 1
    f, L, B = ("s", W, D) if W >= D else ("e", D, W)
    for n in range(min(7, L - 2), 1, -1):
        if B >= 5 and r.centre(n, 3, lambda g: meeting(g.at(0, 0, 1), n), f): break
    else: _small_desk(r)
    r.put(lambda f: ledger_shelf(f, 2, min(3, r.h), 5), 2, min(3, r.h), n=2); _paint(r, ("portrait", "map", "chart", "land"), 3)
    r.put(tall_clock, 1, 3); r.put(lambda f: plant(f, 4), 1, 1, n=3, sides="esnw"); r.rug()


def archive(r):
    """Archív: regály po stenách, stôl na štúdium uprostred."""
    h = min(4, r.h)
    r.centre(1, 3, lambda g: (chair(g), round_table(g.at(0, 0, 1), 9, "lamp"), chair(Frame(*g.cell(0, 0, 2), sada.OPP[g.f]))), "s")
    for w in (3, 2): r.put(lambda f: ledger_shelf(f, w, h, f.x + f.z), w, h, n=8)
    r.put(lambda f: filing(f, 1, 2), 1, 2, n=6)


def lounge(r):
    """Klubovňa a salónik: kozub, kreslá, stolík, knihy."""
    r.put(lambda f: fireplace(f, r.h), 3, r.h, 2, mid=True) if r.h >= 4 else None
    for _ in range(max(1, (r.r[2] - r.r[0] + 1) * (r.r[3] - r.r[1] + 1) // 30)):
        r.centre(3, 1, lambda g: (armchair(Frame(g.x, g.y, g.z, "e" if g.f == "s" else "s")), round_table(g.at(1, 0, 0), 8, "lamp"), armchair(Frame(*g.cell(2, 0, 0), "w" if g.f == "s" else "n"))), "s")
    r.put(lambda f: ledger_shelf(f, 2, min(3, r.h), 9), 2, min(3, r.h), n=2); _paint(r, ("land", "ship", "house", "portrait"), 3)
    r.put(globe, 1, 1); r.put(lambda f: plant(f, 7), 1, 1, n=3, sides="wsen"); r.put(lambda f: bench(f, 2), 2, 1); r.rug()


def waiting(r):
    """Čakáreň: lavice pri stenách, stolík s novinami, zeleň."""
    r.put(lambda f: bench(f, 2), 2, 1, n=3, mid=True); r.centre(1, 1, lambda g: round_table(g, 9)); r.put(lambda f: plant(f, 2), 1, 1, n=3)
    _paint(r, n=2); r.put(tall_clock, 1, 3); r.put(writing_desk, 2, 2, sides="ewsn")


def vault(r):
    """Trezor: schránky na stenách, zlato a vrecia peňazí."""
    h = min(3, r.h)
    for w in (4, 3, 2): r.put(lambda f: deposit_boxes(f, w, h), w, h, n=4)
    r.put(lambda f: safe(f, 2, 2), 2, 2); r.centre(1, 1, lambda g: gold_bars(g, 3, 5)); r.put(lambda f: gold_bars(f, 3, 4), 1, 1, n=3, back=False)


def kitchen(r):
    """Kuchynka zamestnancov: pec, sudy, polica, stôl so stoličkami."""
    r.put(lambda f: (f.put(0, 0, 0, f"smoker[facing={sada.FACE[f.f]},lit=true]"), f.put(1, 0, 0, "barrel[facing=up]"), f.put(2, 0, 0, "water_cauldron[level=3]"), f.put(1, 1, 0, "potted_fern")), 3, 2)
    r.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=up]")), 1, 2, n=2)
    r.centre(1, 3, lambda g: (chair(g), round_table(g.at(0, 0, 1), 9), chair(Frame(*g.cell(0, 0, 2), sada.OPP[g.f]))), "s")
    r.put(lambda f: ledger_shelf(f, 1, 2, 3), 1, 2); _paint(r, ("house", "land"), 1); r.put(lambda f: plant(f, 1), 1, 1)


def guard(r):
    """Izba strážnika: posteľ, truhla, stôl."""
    col = {"green": "green", "burg": "red", "petrol": "cyan"}.get(THEME.get("blue"), "blue")
    r.put(lambda f: (f.put(0, 0, 0, f"{col}_bed[facing={sada.FACE[sada.OPP[f.f]]},part=head]"), f.put(0, 0, 1, f"{col}_bed[facing={sada.FACE[sada.OPP[f.f]]},part=foot]"), f.put(1, 0, 0, f"chest[facing={sada.FACE[f.f]}]")), 2, 1, 2)
    r.put(lambda f: buckets(f, 2), 2, 3); r.centre(1, 2, lambda g: (round_table(g, 8, "lamp"), chair(Frame(*g.cell(0, 0, 1), sada.OPP[g.f]))), "s"); r.put(lambda f: filing(f, 1, 2), 1, 2); _paint(r, ("land",), 1)


def mail(r):
    """Podateľňa: triedenie listov, sudy a regály, písací pult."""
    r.put(writing_desk, 2, 2, n=2); r.put(lambda f: filing(f, 2, 2), 2, 2, n=3)
    r.put(lambda f: (f.put(0, 0, 0, "barrel[facing=up]"), f.put(1, 0, 0, "barrel[facing=up]"), f.put(0, 1, 0, "barrel[facing=south]")), 2, 2, n=2)
    r.put(lambda f: ledger_shelf(f, 2, min(3, r.h), 1), 2, min(3, r.h), n=2); r.centre(2, 2, lambda g: (desk_top(g, 2, True), chair(Frame(*g.cell(0, 0, 1), sada.OPP[g.f]))), "s"); _paint(r, ("map", "chart"), 2)


def maproom(r):
    """Mapová sieň: skutočný mapový stôl poisťovne, mapy na stenách, glóbus, ďalekohľad."""
    r.centre(3, 2, lambda g: panel(g.at(1, 0, 0), "insurance_table", 3, 1), "s"); r.put(globe, 1, 1, n=2); _paint(r, ("map", "ship"), 4)
    r.put(lambda f: ledger_shelf(f, 2, min(3, r.h), 6), 2, min(3, r.h), n=2); r.put(lambda f: filing(f, 1, 2), 1, 2, n=2); r.put(lambda f: plant(f, 3), 1, 1, n=2); r.rug()


def broker(r):
    """Maklérska izba: tabuľa cien, stoly maklérov."""
    w = min(5, max(3, max(r.r[2] - r.r[0], r.r[3] - r.r[1]) - 2))
    r.put(lambda f: price_board(f.at(0, 1, 0), w, min(3, r.h - 1), "TRH", r.y), w, min(4, r.h), mid=True, front=0)
    if not sum(r.centre(2, 3, lambda g: (desk(g.at(0, 0, 1), 2), chair(Frame(*g.cell(0, 0, 2), sada.OPP[g.f]))), "s") for _ in range(max(1, (r.r[2] - r.r[0] + 1) * (r.r[3] - r.r[1] + 1) // 22))): _small_desk(r)
    r.put(lambda f: filing(f, 1, 2), 1, 2, n=3); _paint(r, ("chart",), 2); r.put(lambda f: plant(f, 6), 1, 1, n=2); r.rug()


def _group(i, big):
    """Skupiny do voľného priestoru: posedenie, výstavka, zeleň."""
    def seats(g):
        round_table(g, 9, ("papers", "lamp", "coins")[i % 3])
        for dx, dz, fc in ((-1, 0, "e"), (1, 0, "w")): (armchair if i % 2 else chair)(Frame(g.x + dx, g.y, g.z + dz, fc))
    return (seats, globe, seats, lambda g: plant(g, i), lambda g: (bench(Frame(g.x - 1, g.y, g.z, "s"), 2)), statue_scales)[i % 6]


def empty_square(r):
    """Najväčší prázdny štvorec podlahy: (strana, x, z pravého dolného rohu)."""
    sq, best = {}, (0, 0, 0)
    for x in range(r.r[0], r.r[2] + 1):
        for z in range(r.r[1], r.r[3] + 1):
            if busy((x, r.y, z)) or not (solid((x, r.y - 1, z)) or (x, r.y - 1, z) in sada.items): continue
            sq[(x, z)] = 1 + min(sq.get((x - 1, z), 0), sq.get((x, z - 1), 0), sq.get((x - 1, z - 1), 0))
            best = max(best, (sq[(x, z)], x, z))
    return best


def dense():
    """Vyplní veľké prázdne plochy miestností (viac ako 4 × 4 bloky)."""
    for r in ROOMS:
        for i in range(12):
            n, x, z = empty_square(r)
            if n < 5: break
            spots = [(abs(a - (x - n / 2)) + abs(b - (z - n / 2)), a, b) for a in range(x - n + 2, x) for b in range(z - n + 2, z)
                     if not any((a + q, b) in r.keep or busy((a + q, r.y, b)) or busy((a + q, r.y + 1, b)) for q in (-1, 0, 1))]
            if not spots: break
            _, a, b = min(spots)
            _group(i + r.y, n)(Frame(a, r.y, b))


def fill_rest(r, n=6):
    """Doplní prázdne steny väčších miestností."""
    for i in range(n):
        r.put(lambda f: bench(f, 2), 2, 1, mid=True, sides="snwe"[i % 4:]); r.put(lambda f: plant(f, i), 1, 1, sides="ensw"[i % 4:])
        _paint(r, n=1)


# ---------------------------------------------------------------- schody
LANDINGS = set()             # odkiaľ a kam vedú schody; miestnosti tam nechajú voľno


def stairs(x, y, z, d, n, w=1, mat="spruce", rail=True):
    """Rameno schodov s voľnou výškou nad hlavou a zábradlím okolo otvoru; prvý stupeň v (x, y, z), n stupňov hore smerom d.

    Horná podlaha je v bunkách y + n - 1; šírka w ide doprava od smeru chôdze."""
    dx, dz = _D[d]
    sx, sz = -dz, dx
    hole = set()
    LANDINGS.update((x + dx * q + sx * j, Y, z + dz * q + sz * j) for j in range(w) for q, Y in ((-1, y), (n, y + n)))
    for i in range(n):
        for j in range(w):
            a, c = x + dx * i + sx * j, z + dz * i + sz * j
            sada.items.pop((a, y + i, c), None)
            for k in range(1, 4):
                q = (a, y + i + k, c)
                if is_roof(q): continue
                put(*q, AIR); sada.items.pop(q, None)
                if y + i + k == y + n - 1: hole.add((a, c))
            LATE.append(lambda a=a, c=c, Y=y + i: carve(0, a * 16 + 3, Y * 16 + 16, c * 16 + 3, a * 16 + 13, Y * 16 + 60, c * 16 + 13))      # trámy a rímsy nad schodmi
    flight(x, y, z, d, n, mat, w)
    if rail:
        Y = y + n
        for a, c in hole:
            for f, (ex, ez) in _D.items():
                q = (a + ex, c + ez)
                if q in hole or (f == d) or solid((q[0], Y, q[1])) or not solid((q[0], Y - 1, q[1])): continue
                if (q[0], Y, q[1]) not in sada.items: railing(Frame(q[0], Y, q[1], f), 16, z0=8)


LOWEST = 0                            # najnižšia úroveň, na ktorej sa stojí (pivnica paláca ju posunie)
LIFTS = {}                            # stĺpec výťahu → výšky, kde sa dá stáť


def lift(x, z, ys):
    """Výťah: svietiaci podlahový blok na každom poschodí (ys = výšky, kde sa stojí). Volať pred miestnosťami, aby pri ňom ostalo voľno."""
    LIFTS[(x, z)] = sorted(ys)
    for y in ys:
        put(x, y - 1, z, "realms_economy:lift")
        for j in (0, 1): put(x, y + j, z, AIR); sada.items.pop((x, y + j, z), None)
        LANDINGS.update({(x, y, z)} | {(x + a, y, z + b) for a, b in _D.values()})
        LATE.append(lambda y=y: carve(0, x * 16 + 2, y * 16, z * 16 + 2, x * 16 + 14, y * 16 + 32, z * 16 + 14))


# ---------------------------------------------------------------- svetlo a audit
def occupancy():
    """Bunka → kolízna mriežka (celý blok = -1)."""
    occ = {}
    for c, s in blocks.items():
        if any(k in s for k in SOFT) and "azalea" not in s: continue
        if _full(s): occ[c] = -1
        elif "stairs" in s: occ[c] = "top" if "half=top" in s else "stairs"
        elif "slab" in s: occ[c] = "slab" if "bottom" in s else "top"
        elif "light[" in s: continue
        elif s.startswith("realms_economy"): occ[c] = -1 if not any(k in s for k in ("plaque", "exchange", "holding_tree", "trade_board", "atm", "register")) else -1
        else: occ[c] = -1
    for c, (b, sh, f) in sada.items.items():
        if c in occ and occ[c] == -1: continue
        g = sada.grid(sh)
        for _ in range({"s": 0, "w": 1, "n": 2, "e": 3}[f]): g = _turn(g)
        occ[c] = g
    keep = dict(blocks)
    for c in sada.items: blocks.pop(c, None)
    own = {c: s for c, s in blocks.items() if not _full(s)}
    for c in own: del blocks[c]                                  # tvary aj v bunkách s neplným blokom
    cells, _, _ = kit._cells()
    blocks.clear(); blocks.update(keep)
    for c, e in cells.items():
        if occ.get(c) in (None,) or isinstance(occ.get(c), int) and occ[c] != -1: occ[c] = (occ.get(c) or 0) | kit._shape(e)
    return occ


def _turn(g):
    out = 0
    for y in range(8):
        for z in range(4):
            for x in range(4):
                if g >> (y * 16 + z * 4 + x) & 1: out |= 1 << (y * 16 + x * 4 + 3 - z)
    return out


CORE = sum(1 << (z * 4 + x) for z in (1, 2) for x in (1, 2))      # stred bunky: 8 × 8 px


def top_of(o):
    """Výška prekážky v strede bunky v osminách bloku a či je nad ňou v bunke voľno: (výška, voľno od)."""
    if o is None: return 0
    if o == -1 or o == "top": return 8
    if o == "stairs": return 5
    if o == "slab": return 4
    h = 0
    for y in range(8):
        if o >> (y * 16) & CORE: h = y + 1
    return h


def light_map(occ, extra=()):
    """Umelé svetlo (0–15) šírené cez neplné bunky."""
    L, q = {}, deque()

    def add(c, l):
        if l > L.get(c, 0): L[c] = l; q.append(c)
    for c, (b, _, _) in sada.items.items():
        if sada.ROLES[b][0]: add(c, sada.ROLES[b][0])
    for c, l in kit.lights.items(): add(c, l)
    for c, s in blocks.items():
        if any(k in s for k in ("lantern", "glowstone", "sea_lantern", "shroomlight", "froglight")): add(c, 15)
    for c in extra: add(c, 15)
    while q:
        c = q.popleft()
        l = L[c] - 1
        if l <= 0: continue
        for d in kit.N6:
            n = (c[0] + d[0], c[1] + d[1], c[2] + d[2])
            if occ.get(n) != -1 and l > L.get(n, 0): L[n] = l; q.append(n)
    return L


def floors(occ):
    """Miesta, kde sa dá stáť pod strechou: bunka → výška podlahy v osminách (v tejto bunke)."""
    xs = [c[0] for c in occ]; zs = [c[2] for c in occ]
    cover = {}
    for c, o in occ.items():
        if o == -1 and not any(k in blocks.get(c, "") for k in ("leaves", "_log")) or is_roof(c): cover[(c[0], c[2])] = max(cover.get((c[0], c[2]), -99), c[1])
    out = {}
    for c, o in occ.items():
        t = top_of(o)
        for cell, hh in ((c, t),) if t < 8 else ((( c[0], c[1] + 1, c[2]), 0),):
            if hh == 0 and cell == c: continue
            if top_of(occ.get(cell)) not in (hh, 0) or cell[1] < LOWEST: continue
            if top_of(occ.get((cell[0], cell[1] + 1, cell[2]))) > 0: continue
            if hh > 1 and occ.get((cell[0], cell[1] + 2, cell[2])) is not None and top_of(occ.get((cell[0], cell[1] + 2, cell[2]))) > 0 and hh >= 2: continue
            out[cell] = (hh, cover.get((cell[0], cell[2]), -99) > cell[1] + 1)
    return out


def walk(fl, start):
    """Kam sa dá dôjsť bez skákania (výstup najviac pol bloku a osmina, schody) od bunky start."""
    if start not in fl: start = min(fl, key=lambda c: sum(abs(a - b) for a, b in zip(c, start)))
    seen, q = {start}, deque([start])
    H = lambda c: c[1] * 8 + fl[c][0]
    st = lambda c: "stairs" in blocks.get(c, "")                # zo schodu sa odchádza z jeho hornej hrany
    while q:
        c = q.popleft()
        for y in LIFTS.get((c[0], c[2]), ()) if c[1] in LIFTS.get((c[0], c[2]), ()) else ():
            if (c[0], y, c[2]) in fl and (c[0], y, c[2]) not in seen: seen.add((c[0], y, c[2])); q.append((c[0], y, c[2]))
        for dx, dz in _D.values():
            for dy in (-1, 0, 1, -2):
                n = (c[0] + dx, c[1] + dy, c[2] + dz)
                if n in fl and n not in seen and H(n) - H(c) - (3 if st(c) else 0) <= 5 and H(c) - H(n) <= 20: seen.add(n); q.append(n)
    return seen


@piece("biz_lamp")
def floor_lamp(f):
    """Stojacia lampa so svetlým tienidlom."""
    f.oct(8, 8, 3.4, 0, 1.4, "gold_dark"); f.oct(8, 8, .8, 1.4, 22, "gold"); f.oct(8, 8, 3, 28, 29, "gold_dark")
    for r, a, b in ((5.4, 19, 21.6), (4.8, 21.6, 24.6), (4, 24.6, 28)): f.oct(8, 8, r, a, b, "glow", 15)


def indoor(occ, c):
    """Bunka v budove: strop nad ňou a prekážka (stena, okno) na všetky štyri strany; previs strechy sa neráta."""
    for dx, dz in _D.values():
        if not any((c[0] + dx * k, c[1] + 1, c[2] + dz * k) in occ for k in range(1, 40)): return False
    return True


LAMP = ["lantern"]                   # štýl svietidiel domu


def autolight(low=8):
    """Doplní stropné svietidlá všade, kde by bolo v noci príliš tmavo. Vracia počet pridaných."""
    occ = occupancy()
    F = floors(occ)
    inside = {(x, r.y, z) for r in ROOMS for x in range(r.r[0], r.r[2] + 1) for z in range(r.r[1], r.r[3] + 1)}
    near_ = {(x + a, y, z + b) for x, y, z in inside for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))}
    dark = {c for c, (h, cov) in F.items() if c in inside or h <= 1 and (cov and (c in near_ or not ROOMS) and indoor(occ, c))}
    L, added = light_map(occ), 0
    dark = {c for c in dark if L.get(c, 0) < low}
    by = {}
    for c in dark: by.setdefault(c[1], set()).add(c)

    steps = {(a + e, y + k, b + g) for (a, y, b), t in blocks.items() if "_stairs" in t and (a, y, b) not in bloky.ROOF for e in (-1, 0, 1) for g in (-1, 0, 1) for k in range(6)}

    def spot(c):
        for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (-1, -1), (1, -1), (-1, 1), (2, 0), (0, 2), (-2, 0), (0, -2)):
            x, z = c[0] + dx, c[2] + dz
            for y in range(c[1] + 2, c[1] + 6):
                if (x, y, z) in occ or (x, y, z) in steps or (x, y, z) in sada.items: break
                if (x, y - 1, z) in F or F.get((x, y - 2, z), (0,))[0] > 0: continue                      # nad hlavou musí ostať miesto
                if occ.get((x, y + 1, z)) == -1 or is_roof((x, y + 1, z)): return x, y, z
        return None

    def flood(b, level):
        L[b] = max(level, L.get(b, 0))
        q = deque([b])
        while q:
            e = q.popleft()
            l = L[e] - 1
            for d in kit.N6:
                n = (e[0] + d[0], e[1] + d[1], e[2] + d[2])
                if l > 0 and occ.get(n) != -1 and l > L.get(n, 0): L[n] = l; q.append(n)
    for y, S in sorted(by.items()):
        S = set(S)
        skip = set()
        while S - skip:
            c = max(sorted(S - skip), key=lambda c: sum(1 for d in S if abs(c[0] - d[0]) + abs(c[2] - d[2]) <= 4))
            b = spot(c)
            if b:
                ceiling_lamp(Frame(*b), LAMP[0], 0 if b[1] - y <= 2 else 2 if LAMP[0] == "lantern" else 6)
                q = (b[0], y + 2, b[2])                          # vysoká miestnosť: neviditeľné svetlo pod lampou, nech ich netreba les
                if b[1] - y >= 3 and q not in occ and q not in blocks: light(*q, 15); b = q
            else:                                                # vysoký strop: stojacia lampa pri stene
                near = [d for d in S if abs(d[0] - c[0]) + abs(d[2] - c[2]) <= 4 and F[d][0] == 0 and (d[0], d[1] + 1, d[2]) not in occ and sum(occ.get((d[0] + a, y, d[2] + e)) == -1 for a, e in _D.values()) in (1, 2)
                        and not any("door" in str(sada.items.get((d[0] + a, y, d[2] + e), "")) or "stairs" in blocks.get((d[0] + a, y, d[2] + e), "") for a, e in _D.values())]
                if not near: skip.add(c); continue
                b = min(near, key=lambda d: (abs(d[0] - c[0]) + abs(d[2] - c[2]), d))
                floor_lamp(Frame(*b))
            occ[b] = 0; added += 1
            flood(b, 15)
            S = {d for d in S if L.get(d, 0) < low}
            skip.add(c)
        for c in sorted(S):                                     # posledné tmavé kúty bez miesta na lampu
            q = (c[0], c[1] + 1, c[2])
            if L.get(c, 0) < low and q not in occ and q not in blocks: light(*q, 11); flood(q, 11)
    return added


def audit(start):
    """Kontrola hotovej stavby: dostupnosť, svetlo, prázdne plochy. Vracia slovník výsledkov."""
    occ = occupancy()
    fa = floors(occ)
    L = light_map(occ)
    seen = walk(fa, start)
    ins = {c for c, (h, cov) in fa.items() if cov and h <= 1 and indoor(occ, c)}
    res = {"lights": sum(1 for c in ins if L.get(c, 0) < 8), "minlight": min((L.get(c, 0) for c in ins), default=0), "rooms": []}
    for r in ROOMS:
        name, (x0, z0, x1, z1), y = r.name, r.r, r.y
        cells = [(x, y, z) for x in range(x0, x1 + 1) for z in range(z0, z1 + 1)]
        free = {c for c in cells if c in fa and fa[c][0] <= 2}
        ok = sum(1 for c in free if c in seen)
        big = 0                                                  # najväčší prázdny štvorec
        sq = {}
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                if (x, y, z) in free: sq[(x, z)] = 1 + min(sq.get((x - 1, z), 0), sq.get((x, z - 1), 0), sq.get((x - 1, z - 1), 0)); big = max(big, sq[(x, z)])
        res["rooms"].append(dict(name=name, area=len(cells), free=len(free), reach=ok, empty=big, light=min((L.get(c, 0) for c in free), default=0)))
    low = {}
    for c in ins:
        if c not in seen and solid((c[0], c[1] - 1, c[2])): low.setdefault(c[1], []).append(c)
    res["unreached"] = {k: len(v) for k, v in low.items()}
    return res


# ---------------------------------------------------------------- hrubá stavba
def gable_frame(f, sub_, y0, L, posts, tie=(48,)):
    """Hrázdenie štítu: stĺpiky a hambálky, ktoré nepresahujú šikminu strechy. f = ľavý dolný blok štítu, výšky v px nad y0."""
    def top(p):
        x, z = f._pt(p, 8)
        return (sub_[1](x / 16, z / 16)) * 16 - 7
    W = L * 16
    for p in posts:
        if top(p) > 4: f.box(p - 2.5, 0, 15, p + 2.5, top(p), 18, DOK)
    for t in (0, *tie):
        xs = [p for p in range(0, W + 1, 2) if top(p) > t + 5]
        if xs: f.box(xs[0], t, 15, xs[-1], t + 5, 18.6, DOK)
    for a, b in zip(posts, posts[1:]):                      # vzpery k stredu
        lo, hi = (a, b) if top(a) < top(b) else (b, a)
        if top(lo) > 12: beam(f, lo, 5, hi, min(top(hi) - 6, 44))


def wipe(x0, y0, z0, x1, y1, z1, s=AIR):
    """Odstráni všetko v oblasti (bloky, kusy aj kvádre) a vyplní ju blokom s."""
    for c in [c for c in sada.items if x0 <= c[0] <= x1 and y0 <= c[1] <= y1 and z0 <= c[2] <= z1]: del sada.items[c]
    fill(x0, y0, z0, x1, y1, z1, s)
    carve(0, x0 * 16, y0 * 16, z0 * 16, x1 * 16 + 16, y1 * 16 + 16, z1 * 16 + 16)


def step(f, w=1, s="smooth_stone_slab"):
    """Schodík pred dverami v úrovni 1 (terén je o blok nižšie)."""
    for i in range(-1, w + 1):
        c = f.cell(i, -1, 1)
        if not busy(c) or "bed" in blocks.get(c, ""): f.put(i, -1, 1, s + "[type=bottom]")


_door, _arch = door, arch


def door(f, *a, **k):
    _door(f, *a, **k)
    if f.y == 1: step(f, k.get("w", a[1] if len(a) > 1 else 1))


def arch(f, w, h, tex, kind="open", *a, **k):
    _arch(f, w, h, tex, kind, *a, **k)
    if f.y == 1 and kind == "door": step(f, w)


def levels(x0, z0, x1, z1, hs, wall, ground="polished_andesite", floor="spruce_planks", base="stone_bricks", y=1, fit=True, dado=13, plaster="cream"):
    """Múry x0..x1 × z0..z1 a stropy; hs = svetlé výšky poschodí. Vracia úrovne podláh a prvú výšku nad múrmi."""
    if y == 1: fill(x0, -1, z0, x1, 0, z1, base); fill(x0 + 1, 0, z0 + 1, x1 - 1, 0, z1 - 1, ground)
    ys = []
    for i, h in enumerate(hs):
        w = wall[min(i, len(wall) - 1)] if isinstance(wall, (list, tuple)) else wall
        room(x0, z0, x1, z1, y, y + h, w)
        fill(x0 + 1, y + h, z0 + 1, x1 - 1, y + h, z1 - 1, floor)
        if fit: fitout(x0 + 1, z0 + 1, x1 - 1, z1 - 1, y, y + h - 1, plaster=plaster, dado=dado)
        ys.append(y)
        y += h + 1
    return ys, y


def tower8(cx, cz, R, y0, y1, wall, floors=(), floor="spruce_planks", plaster="cream"):
    """Osemhranná vežička: steny medzi R - 1 a R, podlahy v daných výškach. Vracia vnútorné bunky."""
    T = lambda x, z: max(abs(x - cx), abs(z - cz), (abs(x - cx) + abs(z - cz)) * .72)
    n = math.ceil(R) + 1
    C = {(x, z) for x in range(cx - n, cx + n + 1) for z in range(cz - n, cz + n + 1) if T(x, z) <= R}
    I = {c for c in C if T(*c) <= R - .9}
    for x, z in C:
        for y in range(y0, y1): put(x, y, z, (floor if y in floors else AIR) if (x, z) in I else (wall(x, y, z) if callable(wall) else wall))
    lv = [y0 - 1, *sorted(floors)]
    for a, b in zip(lv, [*lv[1:], y1]):
        if b - a > 2 and R > 4: fitout(0, 0, 0, 0, a + 1, b - 1, cells=I, plaster=plaster)
    return I


def partition(x0, z0, x1, z1, y, h, doors=(), mat="stripped_spruce_wood"):
    """Vnútorná priečka s dvernými otvormi (x, z)."""
    fill(x0, y, z0, x1, y + h - 1, z1, mat)
    for x, z in doors:
        fill(x, y, z, x, y + 1, z, AIR)
        f = Frame(x, y, z, "s" if x0 != x1 else "e")
        for a, b in ((0, 1.6), (14.4, 16)): f.box(a, 0, -1, b, 32, 17, DOK)
        for a in (-1, 16): f.box(0, 32, a, 16, 34, a + 1, DOK)


def rows(f, y, idx, fn):
    for i in idx: fn(f.at(i, y, 0))


def peek(r, name, title=None, corner=None, fov=82):
    """Pohľad z najvoľnejšieho rohu miestnosti."""
    x0, z0, x1, z1 = r.r

    def free(x, z):
        if any(sada.items.get((x + a, r.y + k, z + b), ("",))[0] in ("biz_lamp", "biz_plant") for a in (-1, 0, 1) for b in (-1, 0, 1) for k in (1, 2, 3)): return False
        return not any(busy((x, r.y + k, z)) for k in (0, 1, 2)) and not solid((x, r.y + 1, z))
    best = None
    for i, (cx, cz) in enumerate(((x1, z1), (x0, z1), (x1, z0), (x0, z0))):
        if corner is not None and i != corner: continue
        for d in range(0, 4):
            for a in range(d + 1):
                x, z = cx + (-a if cx == x1 else a), cz + (-(d - a) if cz == z1 else (d - a))
                if x0 <= x <= x1 and z0 <= z <= z1 and free(x, z):
                    q = (d, i, x, z, cx, cz)
                    if best is None or q < best: best = q
    if not best: return
    _, _, x, z, cx, cz = best
    ex, ez = x + .5, z + .5
    look(name, title or r.name, (ex, r.y + min(2.3, r.h - .6), ez), ((x0 if cx == x1 else x1 + 1) * .8 + ex * .2, r.y + .9, (z0 if cz == z1 else z1 + 1) * .8 + ez * .2), fov)
