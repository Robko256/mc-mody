"""Modely, stavy, recepty, korisť a ikona blokov Governance (G1): štátny stôl, sudcovský stolec, stojan s ústavou, stožiar, pečať.

Kocky sú v súradniciach bloku 0–16 (smú presahovať −16..32), predok = sever. Spustenie: python3 tools/art/gov_models.py"""
import json, random, sys
from pathlib import Path
from PIL import Image
sys.dont_write_bytecode = True
from bank_models import *

MOD = "realms_governance"
RES = Path(__file__).resolve().parents[2] / "governance/src/main/resources"
ASSETS, DATA = RES / f"assets/{MOD}", RES / f"data/{MOD}"
CRIMSON, CRIMSON_HI, CRIMSON_LO = [(126, 31, 43), (138, 36, 48), (114, 27, 38)], (176, 62, 70), (74, 16, 26)
MARBLE, WHITE, MARBLE_LO = [(214, 212, 206), (222, 220, 214), (206, 203, 197)], (244, 240, 228), (158, 154, 146)
JADE, JADE_HI, JADE_LO = [(47, 79, 69), (52, 88, 76), (42, 71, 62)], (92, 134, 116), (24, 42, 36)
SCRIPT = (110, 88, 64)
CROWN = ["g..g..g", "gg.g.gg", "ggggggg", "gGgGgGg", "ggggggg"]
SCALES = ["....g....", "ggggggggg", "g...g...g", "g...g...g", "ggg.g.ggg", ".g..g..g.", "....g....", "..ggggg.."]


def write(root, path, data):
    p = root / path; p.parent.mkdir(parents=True, exist_ok=True); p.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")


def plain(cols, hi=None, lo=None):
    def p(face, f):
        f.noise(cols)
        if hi and f.w > 2 and f.h > 2: f.bevel(0, 0, f.w, f.h, hi, lo or cols[-1])
    return p
def W(vertical=True): return lambda face, f: wood(f, vertical)
def B(face, f): brass(f, False)
def art(rows, back, colors={"g": GOLD_COIN[1], "G": BRASS_DARK}):
    """Znak uprostred predku."""
    def p(face, f):
        back(face, f)
        if face != "north": return
        ox, oy = (f.w - len(rows[0])) // 2, (f.h - len(rows)) // 2
        for y, r in enumerate(rows):
            for x, ch in enumerate(r):
                if ch in colors: f.put(ox + x, oy + y, colors[ch])
    return p
def panelled(face, f):
    wood(f)
    if f.w >= 6 and f.h >= 6: raised_panel(f, 1, 1, f.w - 1, f.h - 1)
def page(face, f):
    """Popísaný pergamen; riadky vidno zhora."""
    f.noise(PARCH)
    if face != "up": return
    for y in range(1, f.h - 1, 2): f.rect(1, y, f.w - 1 - y % 3, y + 1, SCRIPT)
    f.rect(1, 0, min(3, f.w), 1, CRIMSON[0])
def cloth(face, f):
    """Karmínové súkno so zlatým lemom."""
    f.noise(CRIMSON)
    if f.w > 4:
        f.rect(0, 0, 1, f.h, GOLD_COIN[0]); f.rect(f.w - 1, 0, f.w, f.h, GOLD_COIN[0])
    if face == "north" and f.h > 3:
        f.rect(0, f.h - 1, f.w, f.h, GOLD_COIN[0])
        ox = (f.w - 7) // 2
        for y, r in enumerate(CROWN):
            for x, ch in enumerate(r):
                if ch != ".": f.put(ox + x, 1 + y, GOLD_COIN[1] if ch == "g" else CRIMSON_LO)
def book(cols, hi): return lambda face, f: (f.noise(cols), f.bevel(0, 0, f.w, f.h, hi, cols[-1]) if f.w > 2 and f.h > 1 else None, f.rect(f.w // 2, 0, f.w // 2 + 1, f.h, GOLD_COIN[0]))


def desk():
    c = [([0, 0, 2], [16, 1.5, 16], W(False)), ([1, 1.5, 3], [15, 12, 15], panelled),
         ([0, 1.5, 2], [2, 12, 4], W()), ([14, 1.5, 2], [16, 12, 4], W()), ([0, 1.5, 14], [2, 12, 16], W()), ([14, 1.5, 14], [16, 12, 16], W()),
         ([-.2, 10.5, 1.8], [2.2, 11.5, 4.2], B), ([13.8, 10.5, 1.8], [16.2, 11.5, 4.2], B), ([-.2, 1.5, 1.8], [2.2, 2.3, 4.2], B), ([13.8, 1.5, 1.8], [16.2, 2.3, 4.2], B),
         ([-.5, 12, 1], [16.5, 13.5, 16.5], W(False)), ([-.6, 12.4, .9], [16.6, 12.9, 1], B),
         ([3, 13.5, .8], [13, 13.8, 16.6], cloth), ([3, 5, .5], [13, 13.8, .8], cloth)]
    c += [([4.5, 13.8, 4], [11.5, 14, 13], page), ([4.2, 13.8, 12.6], [11.8, 14.8, 13.6], plain(PARCH, PARCH[2], PARCH_DARK)), ([3.8, 13.9, 12.8], [4.2, 14.7, 13.4], B), ([11.8, 13.9, 12.8], [12.2, 14.7, 13.4], B),
          ([9.6, 14, 4.6], [11, 14.4, 6], plain([RED_WAX]))]
    # Kalamár s perom, pečatidlo, knihy a svietnik.
    c += [([13.6, 13.5, 3], [15.6, 15, 5], plain([IRON_DARK, IRON[0]])), ([14.1, 15, 3.5], [15.1, 15.3, 4.5], B), ([14.5, 15, 4], [14.8, 19.5, 4.3], plain([WHITE])), ([14.8, 16.5, 4], [15.6, 19.8, 4.2], plain([WHITE, MARBLE[0]])),
          ([.6, 13.5, 3], [2.6, 14.3, 5], B), ([1.1, 14.3, 3.5], [2.1, 16.6, 4.5], plain([WALNUT_LIGHT, WALNUT_HI])), ([.9, 16.6, 3.3], [2.3, 17.4, 4.7], B),
          ([.3, 13.5, 9], [2.8, 14.6, 14], book(JADE, JADE_HI)), ([.5, 14.6, 9.4], [2.7, 15.6, 13.6], book(CRIMSON, CRIMSON_HI)),
          ([13.6, 13.5, 11], [15.8, 14, 13.2], B), ([14.4, 14, 11.8], [15, 17, 12.4], B), ([14, 17, 11.4], [15.4, 17.4, 12.8], B), ([14.3, 17.4, 11.7], [15.1, 20, 12.5], plain([PARCH[2], WHITE])), ([14.55, 20, 11.95], [14.85, 20.8, 12.25], plain([(250, 190, 70)]))]
    return c


def bench():
    c = [([-.5, 0, 1], [16.5, 2, 16], plain(MARBLE, WHITE, MARBLE_LO)), ([1, 2, 2.5], [15, 15, 9], art(SCALES, plain(JADE, JADE_HI, JADE_LO)))]
    for x in (0, 13):
        c += [([x, 2, 1.5], [x + 3, 3.2, 4.5], plain(MARBLE, WHITE, MARBLE_LO)), ([x + .5, 3.2, 2], [x + 2.5, 13.8, 4], plain(MARBLE)), ([x, 13.8, 1.5], [x + 3, 15, 4.5], B)]
    c += [([-.5, 15, .8], [16.5, 16.5, 10], W(False)), ([-.6, 15.4, .7], [16.6, 15.9, .8], B), ([0, 16.5, 1], [16, 18, 2.2], W(False)), ([5.5, 16.5, .9], [10.5, 19, 1.8], art(["ggg"], plain(CRIMSON, GOLD_COIN[0], GOLD_COIN[2]))),
          ([0, 2, 9], [1.5, 15, 16], W()), ([14.5, 2, 9], [16, 15, 16], W()), ([1.5, 5, 10.5], [14.5, 6.5, 16], cloth), ([1.5, 2, 11], [14.5, 5, 16], W())]
    # Kladivko na podložke, zákonník, váhy.
    c += [([1.5, 16.5, 4], [5, 17.2, 7.5], W(False)), ([2, 17.2, 4.8], [4.5, 18.9, 6.6], plain([WALNUT_LIGHT, WALNUT_HI], WALNUT_HI, WALNUT_DARK)), ([2.7, 17.1, 4.7], [3.1, 19, 6.7], B), ([3, 17.7, 6.6], [3.6, 18.3, 9.8], plain([WALNUT_HI])),
          ([6, 16.5, 4], [10.5, 17.6, 9], book(CRIMSON, CRIMSON_HI)), ([6.2, 17.6, 4.2], [10.3, 17.9, 8.8], page),
          ([12.4, 16.5, 4.6], [15, 17, 7.2], B), ([13.4, 17, 5.6], [14, 22, 6.2], B), ([11, 21.4, 5.7], [16.4, 21.9, 6.1], B), ([13.3, 22, 5.5], [14.1, 22.8, 6.3], plain(GOLD_COIN))]
    for x in (11, 15.6): c += [([x + .2, 19.2, 5.8], [x + .5, 21.4, 6], B), ([x - .8, 18.8, 4.9], [x + 1.6, 19.2, 6.9], plain(GOLD_COIN))]
    return c


def stand():
    c = [([2, 0, 2], [14, 1.6, 14], plain(MARBLE, WHITE, MARBLE_LO)), ([3, 1.6, 3], [13, 3, 13], plain(JADE, JADE_HI, JADE_LO)), ([4, 3, 4], [12, 4, 12], B),
         ([5.4, 4, 5.4], [10.6, 11, 10.6], plain(MARBLE)), ([4.9, 4, 4.9], [6, 11, 6], plain([WHITE])), ([10, 4, 4.9], [11.1, 11, 6], plain([WHITE])), ([4.9, 4, 10], [6, 11, 11.1], plain([WHITE])), ([10, 4, 10], [11.1, 11, 11.1], plain([WHITE])),
         ([4.4, 11, 4.4], [11.6, 12, 11.6], B), ([5.9, 5.5, 5.1], [10.1, 9.5, 5.4], art(["g.g.g", "ggggg", "ggggg"], plain(CRIMSON, GOLD_COIN[0], GOLD_COIN[2])))]
    r = {"origin": [8, 13, 8], "axis": "x", "angle": -22.5}
    # Šikmý pult s otvorenou ústavou; obe polovice sú naklonené k čitateľovi.
    c += [([1.5, 12, 2.5], [14.5, 13.2, 13.5], W(False), r), ([1.5, 13.2, 2.3], [14.5, 14.2, 3.2], B, r), ([2, 13.2, 3.4], [14, 13.7, 13], plain(CRIMSON, GOLD_COIN[0], GOLD_COIN[2]), r),
          ([2.5, 13.7, 3.8], [7.8, 14.6, 12.6], page, r), ([8.2, 13.7, 3.8], [13.5, 14.6, 12.6], page, r), ([7.8, 13.7, 3.8], [8.2, 14.3, 12.6], plain([PARCH_DARK]), r),
          ([10.4, 14.6, 4.2], [11, 14.7, 6], plain([CRIMSON_HI]), r), ([10, 14.6, 5.2], [11.4, 15, 6.6], plain([RED_WAX]), r)]
    return c


def pole():
    c = [([4, 0, 4], [12, 1.5, 12], plain(STONE, STONE_HI, STONE_DARK)), ([5, 1.5, 5], [11, 3, 11], plain(MARBLE, WHITE, MARBLE_LO)), ([6, 3, 6], [10, 4, 10], B),
         ([7.2, 4, 7.2], [8.8, 30, 8.8], W()), ([6.9, 12, 6.9], [9.1, 12.6, 9.1], B), ([6.9, 28.9, 6.9], [9.1, 29.6, 9.1], B), ([6.7, 29.8, 6.7], [9.3, 31, 9.3], plain(GOLD_COIN)), ([7.2, 31, 7.2], [8.8, 32, 8.8], plain([BRASS_HI]))]
    return c


def banner():
    """Ikona vlajky: stožiar s jednoduchou látkou; skutočnú vlajku štátu kreslí hra až na postavenom stožiari."""
    return pole() + [([8.8, 13, 7.7], [24, 18.4, 8.3], plain(CRIMSON)), ([8.8, 18.4, 7.7], [24, 23.6, 8.3], plain(MARBLE)), ([8.8, 23.6, 7.7], [24, 29, 8.3], plain(CRIMSON))]


BALLOT = ["..ggggg..", "..g...g..", "ggg.g.ggg", "g..g.g..g", "g...g...g", "ggggggggg"]


def urn():
    """Volebná urna: drevená skrinka s mosadzným kovaním, štrbinou na veku, hlasovacím lístkom a zámkom."""
    c = [([1, 0, 1], [15, 1.5, 15], W(False)), ([2, 1.5, 2], [14, 11, 14], art(BALLOT, plain(CRIMSON, CRIMSON_HI, CRIMSON_LO)))]
    for x in (1.4, 12.6):
        for z in (1.4, 12.6): c += [([x, 1.5, z], [x + 2, 11, z + 2], W()), ([x - .2, 1.5, z - .2], [x + 2.2, 2.4, z + 2.2], B), ([x - .2, 10.1, z - .2], [x + 2.2, 11, z + 2.2], B)]
    c += [([1, 11, 1], [15, 12.6, 15], W(False)), ([.8, 11.5, .8], [15.2, 12, 15.2], B), ([3, 12.6, 3], [13, 13.4, 13], W(False)), ([4, 13.4, 6.6], [12, 13.8, 9.4], B), ([5, 13.8, 7.7], [11, 13.9, 8.3], plain([(22, 14, 10)])),
          ([6, 13.6, 7.8], [10, 18.2, 8.2], ballot_paper), ([7, 9.4, 1.2], [9, 11.6, 2], plain(GOLD_COIN, BRASS_HI, BRASS_DARK)), ([7.7, 9.9, 1.1], [8.3, 10.8, 1.2], plain([(22, 14, 10)]))]
    return c
def ballot_paper(face, f):
    f.noise(PARCH)
    if face in ("north", "south"):
        for y in range(1, f.h - 1): f.rect(1, y, f.w - 1, y + 1, SCRIPT if y % 2 else PARCH[0])


KEYHOLE = ["..gg..", ".gGGg.", ".gGGg.", "..GG..", "..GG..", "..GG.."]


def vault():
    """Štátna pokladnica: okovaná truhla na podstavci, zámok s korunou, pootvorené vrecia a stĺpce mincí."""
    iron = plain([IRON_DARK, IRON[0]])
    c = [([0, 0, 1], [16, 2, 16], plain(MARBLE, WHITE, MARBLE_LO)), ([1, 2, 3], [15, 9, 15], panelled), ([.6, 8.8, 2.6], [15.4, 9.8, 15.4], B), ([1, 9.8, 3], [15, 12, 15], W(False)), ([1.6, 12, 4.2], [14.4, 13.4, 13.8], W(False))]
    for x in (2.4, 11.6): c += [([x, 2, 2.6], [x + 2, 12.3, 3], iron), ([x, 12, 2.9], [x + 2, 12.3, 4.4], iron), ([x, 13.4, 4], [x + 2, 13.8, 14], iron), ([x + .6, 4, 2.4], [x + 1.4, 4.8, 2.6], B), ([x + .6, 7, 2.4], [x + 1.4, 7.8, 2.6], B)]
    for x in (.7, 14.3): c += [([x, 2, 2.7], [x + 1, 9, 3.7], B), ([x, 2, 14.3], [x + 1, 9, 15.3], B)]
    c += [([5.5, 5, 2], [10.5, 11, 3], art(KEYHOLE, plain(CRIMSON, GOLD_COIN[0], GOLD_COIN[2]))), ([5, 13.4, 6], [11, 14, 12], cloth)]
    # Mince na veku a vrece pri truhle.
    for x, z, h in ((5.6, 6.6, 2.4), (8, 6.4, 1.4), (6.6, 9, 3.4), (9, 9, 2)): c.append(([x, 14, z], [x + 1.8, 14 + h, z + 1.8], plain(GOLD_COIN, BRASS_HI, BRASS_DARK)))
    c += [([12, 2, .4], [15.6, 5, 2.4], plain([(150, 118, 76), (140, 108, 68), (160, 128, 84)])), ([12.8, 5, .8], [14.8, 6, 2], plain([(130, 98, 60)])), ([12.6, 4.7, .6], [15, 5.2, 2.2], plain([CRIMSON_HI])), ([.6, 2, .8], [2.4, 3, 2.4], plain(GOLD_COIN, BRASS_HI, BRASS_DARK))]
    return c


LAMP, LAMP_HI, LAMP_LO = [(46, 107, 71), (52, 116, 78), (40, 96, 63)], (95, 163, 119), (22, 58, 38)
def drawer(face, f):
    """Zásuvka so štítkom."""
    wood(f, False)
    if face != "north": return
    f.bevel(0, 0, f.w, f.h, WALNUT_HI, WALNUT_DARK)
    m = f.w // 2
    f.rect(m - 2, 0, m + 2, 2, PARCH[0]); f.rect(m - 1, 1, m + 1, 2, SCRIPT)
def folder(col, seal=False):
    def p(face, f):
        f.noise(col)
        if face == "up" and f.w > 4 and f.h > 4:
            f.rect(1, 1, f.w - 1, 2, SCRIPT); f.rect(1, 3, f.w - 2, 4, SCRIPT)
            if seal: f.rect(f.w - 3, f.h - 3, f.w - 1, f.h - 1, RED_WAX)
    return p


def archive():
    """Spisová skriňa vyšetrovateľa: tri zásuvky (jedna vysunutá so spismi), lupa, spisy a stolná lampa."""
    paper, red, tan = folder(PARCH), folder(CRIMSON), folder([(201, 180, 134), (192, 170, 124), (208, 188, 144)], True)
    c = [([1, 0, 3], [15, 1.4, 16], W(False)), ([1.6, 1.4, 4], [14.4, 11.4, 15.6], panelled), ([1, 11.4, 2.8], [15, 12.6, 16], W(False)), ([.8, 11.8, 2.6], [15.2, 12.2, 2.9], B)]
    for x in (1.2, 13.4): c.append(([x, 1.4, 3.4], [x + 1.4, 11.4, 4.8], W()))
    for i, y in enumerate((1.8, 5, 8.2)):
        z = .9 if i == 1 else 3.2
        c += [([2.8, y, z], [13.2, y + 2.8, z + .9], drawer), ([6.8, y + .5, z - .5], [9.2, y + 1.1, z], B)]
    # Vysunutá zásuvka so zakladačmi.
    c += [([3, 5, 1.8], [13, 5.3, 4], W(False)), ([3, 5.3, 1.8], [3.4, 7.4, 4], W()), ([12.6, 5.3, 1.8], [13, 7.4, 4], W())]
    for i, z in enumerate((2, 2.6, 3.2)): c.append(([3.8, 5.3, z], [12.2, 8.3 - i * .2, z + .35], [paper, red, tan][i]))
    # Spisy a lupa.
    c += [([2, 12.6, 5], [8, 13.2, 13], tan), ([2.4, 13.2, 5.6], [8, 13.7, 13.2], red), ([1.9, 13.7, 5.2], [7.6, 14.2, 12.8], paper),
          ([3, 14.2, 6.6], [6, 14.5, 7], B), ([3, 14.2, 9.2], [6, 14.5, 9.6], B), ([2.6, 14.2, 7], [3, 14.5, 9.2], B), ([6, 14.2, 7], [6.4, 14.5, 9.2], B), ([3, 14.2, 7], [6, 14.3, 9.2], plain([(180, 206, 214), (196, 218, 224)])), ([4.2, 14.2, 9.6], [4.8, 14.6, 12.6], plain([WALNUT_DARK]))]
    # Lampa so zeleným tienidlom.
    c += [([9.8, 12.6, 9], [13.8, 13.3, 13], B), ([11.4, 13.3, 10.6], [12.2, 18, 11.4], B), ([9, 18, 8.6], [14.6, 20.4, 13.4], plain(LAMP, LAMP_HI, LAMP_LO)), ([9.8, 20.4, 9.4], [13.8, 21, 12.6], plain(LAMP, LAMP_HI, LAMP_LO)), ([10.6, 17.4, 9.8], [13, 18, 12.2], plain([(255, 233, 168)]))]
    return c


def globe():
    """Glóbus štátnika: nízka skrinka so zvitkami máp, mosadzný stojan s poludníkom a vrstvená guľa s moriami a pevninou."""
    sea, land, sand = [(63, 134, 160), (58, 126, 152), (70, 142, 168)], [(124, 154, 74), (112, 142, 66), (136, 164, 84)], [(185, 154, 85), (174, 144, 78)]
    def earth(face, f):
        f.noise(sea)
        for y in range(f.h):
            for x in range(f.w):
                v = (x * 7 + y * 5 + {"north": 0, "south": 9, "east": 4, "west": 13}.get(face, 6)) % 17
                if v < 6 and (x + y) % 5 != 4: f.put(x, y, land[v % 3])
                elif v == 6: f.put(x, y, sand[0])
    c = [([2.5, 0, 2.5], [13.5, 1.2, 13.5], W(False)), ([3.2, 1.2, 3.2], [12.8, 4.6, 12.8], panelled), ([2.8, 4.6, 2.8], [13.2, 5.4, 13.2], W(False)), ([2.7, 4.8, 2.6], [13.3, 5.2, 2.9], B)]
    for x in (4.4, 7.2, 10): c.append(([x, 2, 2.4], [x + 1.6, 3.6, 5], plain(PARCH, PARCH[2], PARCH_DARK)))
    c += [([6, 5.4, 6], [10, 6, 10], B), ([7.4, 6, 7.4], [8.6, 7.2, 8.6], B)]
    # Guľa z vrstiev; stred je v (8, 13, 8).
    for y0, y1, r in ((8.4, 9.2, 2.4), (9.2, 10.4, 3.5), (10.4, 15.6, 4.3), (15.6, 16.8, 3.5), (16.8, 17.6, 2.4)): c.append(([8 - r, y0, 8 - r], [8 + r, y1, 8 + r], earth))
    for r in (3.4,): c += [([8 - r, 10.9, 8 - 4.8], [8 + r, 15.1, 8 + 4.8], earth), ([8 - 4.8, 10.9, 8 - r], [8 + 4.8, 15.1, 8 + r], earth)]
    # Mosadzný poludník a obzor.
    c += [([7.7, 7.2, 2.4], [8.3, 7.9, 13.6], B), ([7.7, 18.1, 2.4], [8.3, 18.8, 13.6], B), ([7.7, 7.9, 2.4], [8.3, 18.1, 3], B), ([7.7, 7.9, 13], [8.3, 18.1, 13.6], B), ([7.6, 17.6, 7.6], [8.4, 19.4, 8.4], B),
          ([2.4, 12.7, 2.4], [13.6, 13.3, 3.1], B), ([2.4, 12.7, 12.9], [13.6, 13.3, 13.6], B), ([2.4, 12.7, 3.1], [3.1, 13.3, 12.9], B), ([12.9, 12.7, 3.1], [13.6, 13.3, 12.9], B)]
    for x in (2.5, 12.8):
        for z in (2.5, 12.8): c.append(([x, 5.4, z], [x + .7, 12.7, z + .7], W()))
    return c


BELL_HI, BELL = (232, 200, 120), [(196, 152, 66), (204, 160, 74), (186, 142, 58)]


def bell():
    """Poplašný zvon: kamenný podstavec, dubová stolica so strieškou, bronzový zvon so srdcom a lanom."""
    bronze, iron, rope = plain(BELL, BELL_HI, BRASS_DARK), plain([IRON_DARK, IRON[0]]), plain([(186, 158, 108), (168, 140, 92)])
    c = [([1, 0, 3], [15, 2, 13], plain(MARBLE, WHITE, MARBLE_LO)), ([1.8, 2, 4], [14.2, 2.8, 12], W(False))]
    for x in (1.6, 12.4): c += [([x, 2.8, 6.9], [x + 2, 17.6, 9.1], W()), ([x + .3, 2.8, 4.6], [x + 1.7, 4.4, 11.4], W(False)), ([x + .4, 4.4, 5.6], [x + 1.6, 6.6, 10.4], W(False)), ([x - .2, 13.8, 6.7], [x + 2.2, 14.6, 9.3], iron)]
    c += [([2, 15.6, 7.2], [14, 17.2, 8.8], W(False))]
    # Strieška z dosiek so šindľom.
    for i, (y, z) in enumerate(((17.4, 3.4), (18.4, 4.6), (19.4, 5.8), (20.4, 7))): c.append(([.2, y, z], [15.8, y + 1.1, 16 - z], plain(CRIMSON, CRIMSON_HI, CRIMSON_LO)))
    c += [([.6, 16.8, 3.8], [15.4, 17.4, 12.2], W(False)), ([7.4, 21.5, 7.4], [8.6, 22.6, 8.6], B)]
    # Zvon.
    c += [([7.2, 14.2, 7.2], [8.8, 15.7, 8.8], iron), ([6.4, 13.2, 6.4], [9.6, 14.3, 9.6], bronze), ([5.6, 9.8, 5.6], [10.4, 13.3, 10.4], bronze), ([5, 7.8, 5], [11, 9.9, 11], bronze), ([4.3, 6.8, 4.3], [11.7, 7.9, 11.7], bronze),
          ([5.4, 11, 5.4], [10.6, 11.5, 10.6], plain([BRASS_DARK])), ([7.5, 5.4, 7.5], [8.5, 7, 8.5], iron), ([7.8, 3.6, 7.8], [8.2, 5.4, 8.2], rope), ([7.5, 3.1, 7.5], [8.5, 3.8, 8.5], rope)]
    return c


def map_table():
    """Mapový stôl: dubový stôl s mosadznými rohmi, na ňom pergamenová mapa s krajinami, figúrky vojsk, zvitky a lampa."""
    felt, sea, land, own, port, high = plain([(70, 92, 62), (64, 84, 56)]), (147, 188, 203), [(211, 214, 162), (200, 206, 150), (157, 181, 127)], (168, 50, 46), (31, 122, 140), (107, 63, 160)
    def chart(face, f):
        f.noise(PARCH)
        if face != "up": return
        w, h = f.w, f.h
        for x in range(w):
            for y in range(h):
                if 0 < x < w - 1 and 0 < y < h - 1: f.put(x, y, land[(x * 7 + y * 3) % 3])
                if 0 < y < h - 1 and 0 < x < w - 1 and abs(x - w * .62 - (y % 4 > 1)) < 1.1: f.put(x, y, sea)
        for x0, y0, x1, y1, c in ((4, 4, 8, 8, own), (10, 5, 13, 9, port), (1, 1, 4, 4, high)):
            for x in range(x0, min(x1, w - 1)):
                for y in range(y0, min(y1, h - 1)): f.put(x, y, tuple((a * 3 + b) // 4 for a, b in zip(c, f.img.getpixel((x, y))[:3])))
    c = [([.4, 9.4, 1.2], [15.6, 11, 14.8], W(False)), ([1, 11, 1.8], [15, 11.2, 14.2], felt), ([1.6, 11.2, 2.4], [14.6, 11.5, 13.4], chart), ([1.2, 7.6, 2], [14.8, 9.4, 14], panelled)]
    for x in (.8, 13): 
        for z in (1.6, 12.2): c += [([x, 0, z], [x + 2.2, 7.6, z + 2.2], W()), ([x - .2, 0, z - .2], [x + 2.4, 1, z + 2.4], B)]
    for x in (.2, 14.4):
        for z in (1, 13.6): c.append(([x, 9.2, z], [x + 1.4, 11.3, z + 1.4], B))
    c += [([2.4, 2.4, 3], [13.6, 3.2, 13], W(False))]
    # Zvitky na spodnej polici.
    for i, x in enumerate((3.4, 6, 8.8)): c += [([x, 3.2, 3.4 + i * .3], [x + 1.8, 5, 12.2 - i * .5], plain(PARCH, PARCH[2], PARCH_DARK)), ([x - .1, 3.1, 7], [x + 1.9, 5.1, 7.8], plain([RED_WAX]))]
    # Figúrky vojsk s farebnými zástavkami.
    for x, z, k in ((6.4, 7.2, own), (8, 8.8, own), (11.6, 8, port), (3.6, 4, high)):
        c += [([x, 11.5, z], [x + 1.2, 11.9, z + 1.2], plain([WALNUT_LIGHT])), ([x + .35, 11.9, z + .35], [x + .85, 14.4, z + .85], plain([WALNUT_LIGHT])), ([x + .85, 13.1, z + .45], [x + 2.4, 14.4, z + .75], plain([k]))]
    # Olejová lampa a kružidlo.
    c += [([12.4, 11.2, 11.2], [14.2, 11.8, 13], B), ([12.7, 11.8, 11.5], [13.9, 13.6, 12.7], plain([(255, 226, 150), (255, 206, 110)])), ([12.5, 13.6, 11.3], [14.1, 14.2, 12.9], B), ([13, 14.2, 11.8], [13.6, 14.9, 12.4], B),
          ([3, 11.5, 11.4], [6.4, 11.8, 11.7], B), ([3, 11.5, 12.2], [6.2, 11.8, 12.5], B), ([6.2, 11.5, 11.4], [6.8, 12.2, 12.5], B)]
    return c


def emit(name, cubes, size=128):
    rng = random.Random(name); atlas = Image.new("RGBA", (size, size)); x = y = row = 0; els = []; cache = {}
    for a, b, paint, *turn in cubes:
        d = [max(1, round(b[i] - a[i])) for i in range(3)]; faces = {}
        for face, (u, v) in SIZE_BY_FACE.items():
            w, h = d[u], d[v]; key = (id(paint), face if face in ("north", "south", "up") else "o", w, h, len(els) % 5)
            if key not in cache:
                f = Face(w, h, rng); paint(face, f)
                if x + w > size: x, y, row = 0, y + row, 0
                assert y + h <= size, name
                atlas.paste(f.img, (x, y)); cache[key] = [round(c * 16 / size, 4) for c in (x, y, x + w, y + h)]; x += w; row = max(row, h)
            faces[face] = {"uv": cache[key], "texture": "#t"}
        for c in (*a, *b): assert -16 <= c <= 32, (name, a, b)
        el = {"from": [round(v, 3) for v in a], "to": [round(v, 3) for v in b], "faces": faces}
        if turn: el["rotation"] = turn[0]
        els.append(el)
    p = ASSETS / f"textures/block/{name}.png"; p.parent.mkdir(parents=True, exist_ok=True); atlas.save(p)
    write(ASSETS, f"models/block/{name}.json", {"parent": "minecraft:block/block", "ambientocclusion": False, "texture_size": [size, size],
                                                "textures": {"t": f"{MOD}:block/{name}", "particle": "#t"}, "elements": els})


def block(name, cubes, scale, lift, recipe, icon=None):
    emit(name, cubes)
    if icon: emit(name + "_icon", icon)
    write(ASSETS, f"blockstates/{name}.json", {"variants": {f"facing={d}": {"model": f"{MOD}:block/{name}"} | ({"y": y} if y else {}) for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    write(ASSETS, f"items/{name}.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:item/{name}"}})
    write(ASSETS, f"models/item/{name}.json", {"parent": f"{MOD}:block/{name}_icon" if icon else f"{MOD}:block/{name}", "display": {
        "gui": {"rotation": [24, 205, 0], "translation": [3 if icon else 0, lift, 0], "scale": [scale] * 3}, "ground": {"translation": [0, 3, 0], "scale": [scale * .5] * 3}, "fixed": {"rotation": [0, 180, 0], "scale": [scale] * 3},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [scale * .6] * 3}, "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [scale * .6] * 3}, "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [scale * .6] * 3}}})
    write(DATA, f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "conditions": [{"condition": "minecraft:survives_explosion"}],
                                                   "entries": [{"type": "minecraft:item", "name": f"{MOD}:{name}"}]}], "random_sequence": f"{MOD}:blocks/{name}"})
    craft(name, *recipe)


def craft(name, pattern, key, unlock):
    write(DATA, f"recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern, "key": key, "result": {"id": f"{MOD}:{name}"}})
    write(DATA, f"advancement/recipes/{name}.json", {"parent": "minecraft:recipes/root", "criteria": {
        "has_item": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": unlock}]}},
        "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipe": f"{MOD}:{name}"}}}, "requirements": [["has_the_recipe", "has_item"]], "rewards": {"recipes": [f"{MOD}:{name}"]}})


PLANKS = "#minecraft:planks"
block("state_desk", desk(), .62, -1.5, (["RPR", "WWW", "W W"], {"R": "minecraft:red_carpet", "P": "minecraft:paper", "W": PLANKS}, "minecraft:paper"))
block("judge_bench", bench(), .6, -2, (["WIW", "SWS", "S S"], {"I": "minecraft:iron_ingot", "S": "minecraft:stone", "W": PLANKS}, "minecraft:iron_ingot"))
block("charter_stand", stand(), .72, 0, ([" B ", " W ", "SSS"], {"B": "minecraft:book", "S": "minecraft:stone_slab", "W": PLANKS}, "minecraft:book"))
block("ballot_box", urn(), .74, 0, (["IPI", "WWW", "WRW"], {"I": "minecraft:iron_nugget", "P": "minecraft:paper", "R": "minecraft:red_dye", "W": PLANKS}, "minecraft:paper"))
block("treasury", vault(), .68, -1, (["GIG", "WCW", "SSS"], {"G": "minecraft:gold_ingot", "I": "minecraft:iron_ingot", "C": "minecraft:chest", "S": "minecraft:stone", "W": PLANKS}, "minecraft:gold_ingot"))
block("archive", archive(), .66, -1.5, (["GIG", "WCW", "WCW"], {"G": "minecraft:glass_pane", "I": "minecraft:gold_ingot", "C": "minecraft:book", "W": PLANKS}, "minecraft:book"))
block("globe", globe(), .7, -1.5, (["GIG", " M ", "WWW"], {"G": "minecraft:gold_nugget", "I": "minecraft:iron_ingot", "M": "minecraft:paper", "W": PLANKS}, "minecraft:paper"))
block("alarm_bell", bell(), .64, -2.5, (["RRR", "WGW", "S S"], {"R": "minecraft:red_terracotta", "G": "minecraft:gold_ingot", "S": "minecraft:stone", "W": PLANKS}, "minecraft:gold_ingot"))
block("map_table", map_table(), .66, -.5, (["PRP", "WWW", "W W"], {"P": "minecraft:paper", "R": "minecraft:red_dye", "W": PLANKS}, "minecraft:paper"))
block("state_flag", pole(), .46, -3.5, (["CCC", "CCC", "S  "], {"C": "#minecraft:wool", "S": "minecraft:stick"}, "#minecraft:wool"), banner())
craft("state_seal", ["S", "I", "R"], {"S": "minecraft:stick", "I": "minecraft:iron_ingot", "R": "minecraft:red_dye"}, "minecraft:iron_ingot")
write(RES / "data/minecraft", "tags/block/mineable/axe.json", {"values": [f"{MOD}:{n}" for n in ("state_desk", "judge_bench", "charter_stand", "ballot_box", "treasury", "archive", "globe", "alarm_bell", "map_table", "state_flag")]})

SEAL = ["................", "......oooo......", ".....obbbbo.....", ".....obBbbo.....", "......obbo......", "......obbo......", ".....obBbbo.....", ".....obBbbo.....",
        "....oggggggo....", "...ogyyyyyggo...", "...oGGGGGGGGo...", "..orrRRrrrrrro..", ".orrRrrgrgrrrro.", ".orrrrrgggrrrro.", "..oorrrrrrrroo..", "....oooooooo...."]
COL = {"o": (44, 20, 18), "b": WALNUT_LIGHT, "B": (150, 108, 72), "g": BRASS[2], "y": BRASS_HI, "G": BRASS_DARK, "r": RED_WAX, "R": (206, 84, 70)}
img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for y, r in enumerate(SEAL):
    assert len(r) == 16
    for x, ch in enumerate(r):
        if ch != ".": img.putpixel((x, y), (*COL[ch], 255))
(ASSETS / "textures/item").mkdir(parents=True, exist_ok=True); img.save(ASSETS / "textures/item/state_seal.png")
write(ASSETS, "models/item/state_seal.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/state_seal"}})
write(ASSETS, "items/state_seal.json", {"model": {"type": "minecraft:model", "model": f"{MOD}:item/state_seal"}})
