"""Triedy: písacia tabuľa s lekciami a nábytok v dvoch úrovniach. Volá ho bloky_oxford.main po aule.

Bohatá trieda: vyrezávané lavice s koženou doskou, glóbus, zlatý rám tabule. Chudobná: surové drevo, dlhé lavice, vápenná omietka, drevený kríž.
"""
import math
from bloky_aula import Model
LEKCIE = [("Tabuľa je čistá", "The board is clean"), ("Lekcia: abeceda", "Lesson: the alphabet"), ("Lekcia: počítanie", "Lesson: sums"), ("Lekcia: tvary a merania", "Lesson: shapes and measures"), ("Lekcia: mapa kráľovstva", "Lesson: map of the realm"),
          ("Lekcia: peniaze a obchod", "Lesson: money and trade"), ("Lekcia: modlitba a latinčina", "Lesson: prayer and Latin"), ("Lekcia: emócie", "Lesson: emotions")]
PIS = dict(A="010101111101101", B="110101110101110", C="011100100100011", D="110101101101110", E="111100110100111", F="111100110100100", L="100100100100111", O="010101101101010", P="110101110100100", R="110101110101101", T="111010010010010", X="101101010101101",
           H="101101111101101", N="110101101101101", S="011100010001110", V="101101101101010", K="101101110101101", I="111010010010111", M="101111111101101", U="101101101101111")
PIS |= {"0": "111101101101111", "1": "010110010010111", "2": "110001010100111", "3": "110001010001110", "4": "101101111001001", "5": "111100110001110", "6": "011100111101111", "7": "111001010010010", "8": "111101111101111", "9": "111101111001110", "+": "000010111010000", "-": "000000111000000", "=": "000111000111000", " ": "0" * 15}


def lesson(T, i, rich):
    t = T("bd", 3, 48, 32); w = lambda x, y, p="kr", k=5: t(x, y, k, p) if 2 < x < 45 and 2 < y < 27 else None
    for y in range(32):
        for x in range(48): t(x, y, 3 + (((x * 3 + y * 7) // 11) % 5 == 0 and y % 6 < 2 and x % 16 < 9))       # zotretá krieda v pokojných ťahoch
    def text(s, x, y, p="kr", z=1):
        for c in s:
            for j, b in enumerate(PIS[c]):
                if b == "1": [w(x + j % 3 * z + a, y + j // 3 * z + e, p) for a in range(z) for e in range(z)]
            x += 4 * z
    def line(x0, y0, x1, y1, p="kr"):
        n = max(abs(x1 - x0), abs(y1 - y0), 1); [w(round(x0 + (x1 - x0) * q / n), round(y0 + (y1 - y0) * q / n), p) for q in range(n + 1)]
    def ring(cx, cy, r, p="kr", a0=0, a1=360): [w(round(cx + r * math.cos(math.radians(a))), round(cy + r * math.sin(math.radians(a))), p) for a in range(a0, a1, 6)]
    if i == 1: text("ABC", 6, 5, z=2); text("DEF", 31, 5, "kz"); text("HLA", 31, 11, "kb"); line(5, 17, 42, 17, "kc"); text("DOM", 6, 20); text("STROM", 23, 20, "kz")
    if i == 2: text("7+5=12", 5, 5); text("9-4=5", 5, 12); text("3+3=6", 5, 19); line(29, 5, 29, 25, "kc"); text("12", 32, 5, "kz", 2); text("+8", 33, 17, "kz"); line(32, 23, 41, 23)
    if i == 3: line(5, 23, 21, 23); line(5, 23, 13, 7); line(13, 7, 21, 23); line(13, 7, 13, 23, "kc"); text("H", 15, 16, "kc"); ring(32, 12, 7, "kb"); line(32, 12, 39, 12, "kz"); text("R", 34, 6, "kz"); text("3 4 5", 25, 21)
    if i == 4:
        P = [(6, 9), (12, 5), (21, 7), (29, 5), (39, 8), (42, 15), (37, 23), (27, 21), (19, 25), (9, 21), (6, 9)]
        [line(*P[a], *P[a + 1]) for a in range(10)]; [line(*a, *b, "kb") for a, b in (((21, 7), (19, 13)), ((19, 13), (24, 17)), ((24, 17), (27, 21)))]
        for x in (32, 35, 38): line(x - 2, 14, x, 11); line(x, 11, x + 2, 14)
        for x, y in ((12, 13), (31, 18), (13, 19)): line(x - 1, y - 1, x + 1, y + 1, "kc"); line(x - 1, y + 1, x + 1, y - 1, "kc")
        line(12, 13, 31, 18, "kz")
    if i == 5:
        line(7, 5, 7, 24); line(7, 24, 41, 24); [line(*a, *b, "kz") for a, b in (((7, 21), (15, 17)), ((15, 17), (21, 19)), ((21, 19), (30, 11)), ((30, 11), (40, 6)))]
        for a, x in enumerate((13, 21, 29, 37)): [line(x + q, 23, x + q, 22 - a * 3, "kb") for q in (0, 1)]
        ring(14, 9, 4, "kz"); text("1", 13, 7, "kz")
    if i == 6: line(10, 5, 10, 24, "kz"); line(11, 5, 11, 24, "kz"); line(5, 11, 16, 11, "kz"); line(5, 12, 16, 12, "kz"); text("PAX", 21, 5, z=2); text("AMEN", 21, 18)
    if i == 7:
        for x, p, m in ((9, "kc", "hnev"), (24, "kb", "strach"), (38, "kz", "radost")):
            ring(x, 11, 6, p); w(x - 2, 10, p); w(x + 2, 10, p)
            if m == "hnev": line(x - 4, 7, x - 1, 9, p); line(x + 4, 7, x + 1, 9, p); line(x - 2, 14, x + 2, 14, p)
            elif m == "strach": ring(x, 14, 1.4, p); w(x - 2, 9, p); w(x + 2, 9, p)
            else: ring(x, 12, 3, p, 20, 170)
        text("EMOCIE", 13, 20)
    for x in range(48):          # rám a polička na kriedu
        for y in range(32):
            e = min(x, 47 - x, y, 28 - y)
            if e < 2 and y < 29 or y >= 27: t(x, y, (5 if e == 0 or y == 27 else 3) if rich else (4 if e == 0 or y == 27 else 3), "a" if rich and (e == 1 and y < 27) else "w" if rich else "de")
            if y == 31: t(x, y, 1)
    return t


def build(ox, save, common, P0):
    T, tx, model, state, reg, cube, ramp = ox.T, ox.tx, ox.model, ox.state, ox.reg, ox.cube, ox.ramp
    P = P0 | {"bd": ramp("2f3540"), "kr": ramp("e9e6dc"), "kz": ramp("f0cf6a"), "kb": ramp("8fc0ee"), "kc": ramp("ee8f86"), "de": ramp("a98a62"), "va": ramp("ddd6c6")}
    def tex(n, fn, k=3, pal="de"):
        t = T(pal, k); fn(t); save("oxford_" + n, t, P); return n
    def deal(t):
        for x in range(16):
            for y in range(16): t(x, y, 3 - (y % 8 == 7) + (y % 8 == 0) - ((x + y // 8 * 5) % 16 == 3 and y % 8 != 7))
        for x, y in ((9, 3), (13, 11)): t(x, y, 1); t(x + 1, y, 2); t(x - 1, y, 2)
    tex("deal", deal); cube("oxford_deal", "Surové dosky", "Rough Boards", "wood")
    def raw(t): [t(x, y, 3 + (x % 8 == 1) - (x % 8 == 6)) for x in range(16) for y in range(16)]
    tex("m_deal", raw)
    def lime(t):
        for x0, y0, n, k in ((2, 3, 6, 4), (9, 6, 5, 2), (3, 11, 7, 4), (11, 13, 4, 2), (12, 2, 3, 4)):
            for a in range(n): t(x0 + a, y0, k)
    tex("plaster", lime, pal="va"); cube("oxford_plaster", "Vápenná omietka", "Limewash")
    # ---- tabuľa
    for n, rich, sk, en in (("oxford_board", True, "Tabuľa v zlatom ráme", "Gilded Blackboard"), ("oxford_board_plain", False, "Obyčajná tabuľa", "Plain Blackboard")):
        V = {}
        for i in range(8):
            save(f"{n}_{i}", lesson(T, i, rich), P)
            for part in range(6):
                x, y = part % 3, 1 - part // 3; m = f"{n}_{i}_{part}"; uv = [round(16 / 3 * x, 4), 8 * y, round(16 / 3 * (x + 1), 4), 8 * y + 8]
                F = {f: {"uv": [0, 0, 16, 2] if f in ("up", "down") else [0, 0, 2, 16], "texture": "#w"} for f in ("east", "west", "up", "down", "south")} | {"north": {"uv": uv, "texture": "#b"}}
                E = [{"from": [0, 0, 14], "to": [16, 16, 16], "faces": F}]
                if y == 1: E.append({"from": [0, 0, 12.4], "to": [16, 1.4, 14], "faces": {f: {"uv": [0, 0, 16, 1.4], "texture": "#w"} for f in ("north", "up", "down", "east", "west")}}); x == 1 and E.append({"from": [5, 1.4, 12.8], "to": [8, 2.2, 13.6], "faces": {f: {"uv": [0, 0, 3, 1], "texture": "#c"} for f in ("north", "up", "east", "west")}})
                model(m, {"parent": "minecraft:block/block", "textures": {"b": tx(f"{n}_{i}"), "w": tx("oxford_m_wood" if rich else "oxford_m_deal"), "c": tx("oxford_m_wax"), "particle": tx("oxford_m_wood")}, "elements": E, "display": {"gui": {"rotation": [0, 180, 0], "scale": [.9, .9, .9]}}})
                for f, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270)): V[f"facing={f},lesson={i},part={part}"] = {"model": tx(m), **({"y": r} if r else {})}
        state(n, {"variants": V}); reg(n, "board", "wood", sk, en, f"{n}_1_4")
        p = ox.D / f"loot_table/blocks/{n}.json"; o = ox.json.loads(p.read_text()); o["pools"][0]["entries"][0]["conditions"] = [{"condition": "minecraft:block_state_property", "block": f"{ox.NS}:{n}", "properties": {"part": "1"}}]; ox.dump(p, o)
    for i, (sk, en) in enumerate(LEKCIE): ox.LANG["sk_sk"][f"block.{ox.NS}.oxford_board.lesson_{i}"] = sk; ox.LANG["en_us"][f"block.{ox.NS}.oxford_board.lesson_{i}"] = en

    def turned(n, m, kind, stuff, sk, en, more="", particle="m_deal"):
        model(n, m.json(particle)); state(n, {"variants": {f"facing={f}": {"model": tx(n), **({"y": y} if y else {})} for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}}); reg(n, kind, stuff, sk, en, None, more)
    # ---- bohatá lavica: kožená doska, mosadzné rohy, kalamár a kniha
    m = Model(tx)
    for x in (.6, 12.8): m.add(x, 0, 3, x + 2.6, 2, 14, "m_hi").add(x + .4, 2, 4, x + 2.2, 11, 13, "m_wood")
    m.add(1, 5, 11.6, 15, 11, 12.8, "m_panel", south=("m_panel",)).add(.4, 11, 1.6, 15.6, 13, 15, "m_wood").add(0, 13, 1, 16, 14.2, 15.6, "m_hi").add(1.4, 14.2, 2.4, 14.6, 14.5, 14, "m_v_politika")
    for x in (0, 14.6): m.add(x - .1, 12.8, .9, x + 1.5, 14.5, 2.3, "m_brass")
    m.add(11.4, 14.5, 9.4, 13.4, 16.2, 11.4, "m_brass").add(12.1, 16, 10.1, 12.7, 20.4, 10.7, "m_wax", ("z", 22.5, (12, 16, 10))).add(3, 14.5, 3, 9.6, 15.4, 8.6, "m_v_pravo").add(3.3, 15.4, 3.3, 9.3, 15.8, 8.3, "m_paper")
    turned("oxford_desk", m, "piece", "wood", "Vyrezávaná školská lavica", "Carved School Desk", " box=0,0,1,16,14,16", "m_wood")
    # ---- chudobná: dlhý stôl a dlhá lavica zo surových dosiek
    m = Model(tx).add(0, 11.6, 3, 16, 13, 13, "m_deal").add(6.6, 0, 4, 9.4, 11.6, 12, "m_deal").add(0, 4, 7.4, 16, 5.4, 8.6, "m_deal").add(3, 13, 5, 8, 13.3, 11, "m_paper")
    turned("oxford_desk_plain", m, "piece", "wood", "Stôl zo surových dosiek", "Rough School Table", " box=0,0,3,16,13,13")
    m = Model(tx).add(0, 7.6, 4, 16, 9, 12, "m_deal").add(2, 0, 5, 4, 7.6, 11, "m_deal").add(12, 0, 5, 14, 7.6, 11, "m_deal").add(4, 3, 7.4, 12, 4.4, 8.6, "m_deal")
    turned("oxford_form", m, "bench", "wood", "Lavica bez operadla", "Backless Form")
    m = Model(tx).add(0, 7.6, 2, 16, 9, 12, "m_deal").add(2, 0, 3, 4, 7.6, 13, "m_deal").add(12, 0, 3, 14, 7.6, 13, "m_deal").add(0, 15, 12.4, 16, 19, 13.4, "m_deal").add(2, 7.6, 12.6, 3.6, 19, 14, "m_deal").add(12.4, 7.6, 12.6, 14, 19, 14, "m_deal")
    turned("oxford_pew", m, "seat", "wood", "Drevená lavica s operadlom", "Plain Pew")
    m = Model(tx).add(7, 0, 14.4, 9, 16, 15.6, "m_wood").add(3, 9.4, 14.2, 13, 11.4, 15.8, "m_wood")
    turned("oxford_cross", m, "piece", "wood", "Drevený kríž", "Wooden Cross", " box=3,0,14,13,16,16 open=1", "m_wood")
    m = Model(tx).add(7, 3, 11, 9, 4, 16, "m_dark").add(6.4, 4, 10.4, 9.6, 5, 13.6, "m_dark").add(7.2, 5, 11.2, 8.8, 10, 12.8, "m_wax").add(7.6, 10, 11.6, 8.4, 12, 12.4, "m_flame", glow=15)
    turned("oxford_taper", m, "piece", "wood", "Sviečka na stene", "Wall Candle", " light=11 box=6,3,10,10,12,16 open=1")
    # ---- glóbus v mosadznom kruhu
    def sea(t):
        land = ["................", "...##......##...", "..#####...####..", "..####...######.", "...###....#####.", "....##.....###..", "....###....##...", ".....##...###...", ".....##....##...", "............#...", "..##.........##.", "...#........###.", "................", "................", "................", "................"]
        for y in range(16):
            for x in range(16): t(x, y, 4 if land[y][x] == "#" else 3, "a" if land[y][x] == "#" else "pravo")
    tex("m_globe", sea, pal="pravo")
    m = Model(tx).add(3, 0, 3, 13, 1.6, 13, "m_hi").add(7, 1.6, 7, 9, 6, 9, "m_wood").add(4, 6.6, 4, 12, 14.6, 12, "m_globe", **{f: ("m_globe",) for f in ("north", "south", "east", "west", "up", "down")}).add(5, 5.6, 5, 11, 15.6, 11, "m_globe").add(3, 7.6, 5, 13, 13.6, 11, "m_globe").add(5, 7.6, 3, 11, 13.6, 13, "m_globe")
    m.add(7.5, 4.6, 7.5, 8.5, 5.6, 8.5, "m_brass").add(1.6, 5, 7.4, 2.6, 16.4, 8.6, "m_brass").add(2.6, 16.2, 7.4, 13.4, 17.2, 8.6, "m_brass").add(13.4, 5, 7.4, 14.4, 16.4, 8.6, "m_brass").add(1.6, 4.4, 7.4, 14.4, 5.4, 8.6, "m_brass")
    turned("oxford_globe", m, "piece", "wood", "Glóbus", "Globe", " box=2,0,2,14,17,14", "m_brass")
