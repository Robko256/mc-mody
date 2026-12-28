#!/usr/bin/env python3
"""Štátny dom (docs/governance/12): radnica štýlu Hlavné mesto prerobená na sídlo štátu s blokmi Governance.

PÔVODNÝ nástroj, nespúšťaj ho: vznikol ním plán podniky/stare/statnydom1.txt. Dnešný dom z celých blokov robí cele.py práve z neho (docs/economy/61).
Bez modu Governance ostanú miesta jeho blokov prázdne, stavbu vtedy nikto neponúka."""
import re
import remesla as r
from dvere import DATA, read, write

ID, KIND, PRICE = "statnydom1", "state", 15000
GOV = {  # miesto → blok Governance a kam hľadí
    (0, 1, -5): ("state_desk", "south"), (-4, 1, -5): ("judge_bench", "south"), (-2, 1, -5): ("charter_stand", "south"),
    (-4, 1, 4): ("ballot_box", "south"), (4, 1, 4): ("map_table", "south"),
    (-9, 1, 5): ("treasury", "east"), (-9, 1, -5): ("archive", "east"), (9, 1, 5): ("alarm_bell", "west"), (9, 1, -5): ("globe", "west"),
    (-9, 0, 11): ("state_flag", "south"), (9, 0, 11): ("state_flag", "south"), (-5, 1, -6): ("state_flag", "south"), (5, 1, -6): ("state_flag", "south"),
}
AWAY = [(-5, -3, -5, -3), (-5, -2, 3, 5), (2, 6, 3, 5)]   # stoly radnice, na ktorých mieste je súd, voľby a mapa (x0, x1, z0, z1)


SCRAPS = [(-4, 1, -6), (-4, 1, -2), (-3, 1, 2), (-3, 1, 6), (1, 1, 4), (1, 2, 4), (6, 1, 2), (6, 2, 2)]   # presahy tých istých stolov a kresiel
BENCH = [(-5, -2), (-3, -2)]                              # kreslá pred súdom, čelom k stolcu (x ľavej bunky, z)


def main():
    cells, _ = read(r.SRC / "capital_town_hall.txt")
    cells = {c: s for c, s in cells.items() if not s.startswith("realms_civilization:town_hall")}
    r.swap(cells)
    r.entrance(cells, "town_hall", 8)
    for x0, x1, z0, z1 in AWAY:
        for c in [c for c in cells if x0 <= c[0] <= x1 and z0 <= c[2] <= z1 and 1 <= c[1] <= 3]: del cells[c]
    for c in SCRAPS: del cells[c]
    for x, z in BENCH:
        for (dx, y), part in {(1, 1): 14, (1, 2): 7, (0, 1): 4, (0, 2): 1}.items(): cells[x + dx, y, z] = f"realms_economy:biz_seat[facing=north,part={part}]"
    for x in (-1, 0, 1): cells[x, 9, 12] = "realms_economy:biz_own_13[facing=south,part=55]"   # prázdna doska namiesto nápisu radnice
    rod, cap = cells[0, 20, 0], cells.pop((0, 21, 0))     # luster radnice končí dva bloky pod kupolou: tyč sa predĺži až k nej
    cells.update({(0, 21, 0): rod, (0, 22, 0): rod, (0, 23, 0): cap})
    for c, (block, facing) in GOV.items():
        if c in cells: raise SystemExit(f"{block} {c}: miesto je obsadené ({cells[c]})")
        cells[c] = f"realms_governance:{block}[facing={facing}]"
    lines = ["E 0.5 1 -5.5 0 librarian 5", "S -3.0000 9.2800 12.0000 4.0000 10.0000 12.1700 s"]
    write(DATA / f"{ID}.txt", cells, lines)
    xs, ys, zs = zip(*cells)
    index = DATA / "stavby.txt"
    old = [l for l in index.read_text().splitlines() if l.split()[0] != ID]
    index.write_text("\n".join(old + [f"{ID} {KIND} {PRICE} {min(xs)} {min(zs)} {max(xs)} {max(zs)} {min(ys)} {max(ys)} biz_lamp:1"]) + "\n")
    print(ID, len(cells), min(ys), max(ys))


if __name__ == "__main__": main()
