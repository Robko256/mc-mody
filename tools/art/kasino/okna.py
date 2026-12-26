#!/usr/bin/env python3
"""Obrázky do okien kasína: ruletové koleso, farby kariet, zadná strana karty a obrázky automatu (docs/economy/59). Bez zelenej.
Použitie: python3 tools/art/kasino/okna.py"""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

RES = Path(__file__).resolve().parents[3] / "economy/src/main/resources/assets/realms_economy"
OUT = RES / "textures/gui/casino"
WHEEL = [0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26]
RED = {1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36}
C = {"r": (200, 32, 42), "k": (23, 19, 26), "y": (240, 196, 72), "o": (176, 122, 28), "b": (47, 111, 224), "w": (255, 255, 255), "h": (138, 90, 44), "s": (255, 226, 140)}
SUITS = ["......... .rr...rr. rrrr.rrrr rrrrrrrrr rrrrrrrrr .rrrrrrr. ..rrrrr.. ...rrr... ....r....", "....k.... ...kkk... ..kkkkk.. .kkkkkkk. kkkkkkkkk kkkkkkkkk .kk.k.kk. ....k.... ..kkkkk..",
         "....r.... ...rrr... ..rrrrr.. .rrrrrrr. rrrrrrrrr .rrrrrrr. ..rrrrr.. ...rrr... ....r....", "...kkk... ...kkk... .kkkkkkk. kkkkkkkkk kkkkkkkkk .kk.k.kk. ....k.... ....k.... ..kkkkk.."]
# čerešňa, minca, hviezda, zvon, koruna, sedmička (poradie ako Odds.SYMBOLS)
SIGNS = [".....hhhh...|....h..h....|...h....h...|...h....h...|.rrrr..rrrr.|rrsrrrrrsrrr|rrrrrrrrrrrr|rrrrrrrrrrrr|rrrrrr.rrrrr|.rrrr..rrrr.|............|............",
         "...yyyyyy...|..ysssssyy..|.ysyyyyyyoy.|ysyyooooyyoy|ysyooyyyyyoy|yyyooooyyyoy|yyyooyyyyyoy|yyyooooyyyoy|yyyyooooyyoy|.yyyyyyyyoy.|..yoooooyy..|...yyyyyy...",
         ".....yy.....|.....ys.....|....yssy....|....yssy....|yyyyssssyyyy|.yyssssssyy.|..yyssssyy..|..yssssssy..|..yssyyssy..|.yssy..yssy.|.yy......yy.|............",
         ".....yy.....|....yyyy....|...ysyyoy...|..ysyyyyoy..|..ysyyyyoy..|..ysyyyyoy..|..ysyyyyoy..|.yysyyyyyoy.|.yyyyyyyyyy.|yyyyyyyyyyyy|.....oo.....|.....oo.....",
         "............|y....yy....y|yy...yy...yy|ysy.yssy.yoy|yssyyssyyyoy|ysssssyyyyoy|yryybyyryybo|yyyyyyyyyyyo|.yyyyyyyyyo.|.ssssssssss.|.yyyyyyyyyo.|............",
         ".rrrrrrrrrr.|.rwwwwwwrrr.|.rrrrrrrrrr.|.rr....rrrr.|......rrrr..|.....rrrr...|.....rrr....|....rrrr....|....rrr.....|...rrrr.....|...rrrr.....|............"]


def wheel(S=512):
    k, c = 4, S * 2
    im = Image.new("RGBA", (S * k // 2, S * k // 2)); c = im.width / 2
    d = ImageDraw.Draw(im); ring = lambda r, f: d.ellipse([c - c * r, c - c * r, c + c * r, c + c * r], fill=f)
    ring(1, (74, 38, 20)); ring(.985, (212, 160, 60)); ring(.955, (104, 56, 30)); ring(.93, (212, 160, 60))
    font = ImageFont.truetype(str(RES / "font/inter_bold.ttf"), int(c * .105))
    step = 360 / 37
    for i, n in enumerate(WHEEL):                       # políčko i má stred na uhle i × step od vrchu v smere hodín
        a = i * step - 90
        d.pieslice([c - c * .915, c - c * .915, c + c * .915, c + c * .915], a - step / 2, a + step / 2, fill=(196, 146, 42) if n == 0 else (194, 40, 54) if n in RED else (26, 22, 30), outline=(212, 160, 60), width=int(c * .008))
    for i, n in enumerate(WHEEL):
        t = Image.new("RGBA", (int(c * .2), int(c * .14))); ImageDraw.Draw(t).text((t.width / 2, t.height / 2), str(n), font=font, fill="white", anchor="mm")
        t = t.rotate(-i * step, expand=True, resample=Image.BICUBIC); a = math.radians(i * step)
        im.alpha_composite(t, (int(c + math.sin(a) * c * .83 - t.width / 2), int(c - math.cos(a) * c * .83 - t.height / 2)))
    ring(.62, (212, 160, 60)); ring(.6, (122, 66, 34)); ring(.44, (140, 80, 42)); ring(.42, (112, 60, 32))
    for a in range(0, 180, 90):
        x, y = math.cos(math.radians(a)) * c * .4, math.sin(math.radians(a)) * c * .4
        d.line([c - x, c - y, c + x, c + y], fill=(232, 190, 92), width=int(c * .05))
    ring(.13, (232, 190, 92)); ring(.09, (250, 220, 140))
    return im.resize((S, S), Image.LANCZOS)


def pixels(rows, n):
    im = Image.new("RGBA", (n, n))
    for y, r in enumerate(rows):
        assert len(r) == n, (r, len(r), n)
        for x, v in enumerate(r):
            if v != ".": im.putpixel((x, y), (*C[v], 255))
    return im


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    wheel().quantize(200, method=Image.Quantize.FASTOCTREE).save(OUT / "wheel.png")
    for name, all_, n, cut in (("suits", SUITS, 9, None), ("signs", SIGNS, 12, "|")):
        sheet = Image.new("RGBA", (n * len(all_), n))
        for i, s in enumerate(all_): sheet.paste(pixels(s.split(cut), n), (i * n, 0))
        sheet.save(OUT / f"{name}.png")


if __name__ == "__main__": main()
