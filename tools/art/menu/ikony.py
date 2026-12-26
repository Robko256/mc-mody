"""Ikony dlaždíc hlavného menu (docs/economy/58): 16 × 16, vlastná kresba, tmavý obrys sa pridá sám.

Spustenie: python3 tools/art/menu/ikony.py  →  economy/.../textures/gui/menu/*.png
"""
from pathlib import Path

from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[3] / "economy/src/main/resources/assets/realms_economy/textures/gui/menu"
EDGE = (42, 26, 16, 255)
CREAM, SAND, GOLD, AMBER, BROWN, WOOD = "#F0E4C4", "#C9B78E", "#F2C14E", "#C98A2B", "#6B4226", "#8E5E36"
RED, WINE, BLUE, NAVY, SKY = "#D0473F", "#8C2B2B", "#3F6FB5", "#24406F", "#9CC3E6"
VIOLET, LILAC, STEEL, IRON, WHITE, INK = "#7C4DE0", "#C6A8FF", "#B9BEC8", "#747B88", "#FFFFFF", "#2A1A10"
SKIN = "#E3A97B"
ICONS = {}


def icon(f):
    ICONS[f.__name__] = f
    return f


def r(d, x0, y0, x1, y1, c): d.rectangle((x0, y0, x1, y1), fill=c)


@icon
def stats(d):
    r(d, 2, 9, 4, 13, SKY); r(d, 6, 6, 8, 13, BLUE); r(d, 10, 2, 12, 13, GOLD)
    r(d, 2, 9, 4, 9, WHITE); r(d, 6, 6, 8, 6, SKY); r(d, 10, 2, 12, 2, CREAM)


@icon
def crate(d):
    r(d, 2, 3, 13, 13, WOOD); r(d, 2, 3, 13, 4, SAND); r(d, 2, 12, 13, 13, BROWN); r(d, 2, 3, 3, 13, SAND); r(d, 12, 3, 13, 13, BROWN)
    d.line((4, 11, 11, 5), fill=SAND, width=2)


@icon
def star(d):
    d.polygon([(8, 1), (10, 5), (14, 6), (11, 9), (12, 13), (8, 11), (4, 13), (5, 9), (2, 6), (6, 5)], fill=GOLD)
    d.line((8, 3, 6, 6), fill=CREAM); r(d, 9, 8, 10, 10, AMBER)


@icon
def key(d):
    r(d, 2, 2, 8, 8, GOLD); r(d, 4, 4, 6, 6, (0, 0, 0, 0)); d.line((8, 8, 13, 13), fill=GOLD, width=2); r(d, 12, 10, 13, 11, AMBER); r(d, 10, 12, 11, 13, AMBER); r(d, 2, 2, 8, 2, CREAM)


@icon
def scroll(d):
    r(d, 3, 2, 12, 13, CREAM); r(d, 2, 2, 13, 3, SAND); r(d, 2, 12, 13, 13, SAND)
    for y in (5, 7, 9): r(d, 5, y, 10 if y < 9 else 8, y, BROWN)
    r(d, 10, 9, 11, 11, RED)


@icon
def bulb(d):
    d.ellipse((3, 1, 12, 10), fill=GOLD); r(d, 6, 10, 9, 11, AMBER); r(d, 6, 12, 9, 13, IRON); r(d, 5, 3, 6, 5, WHITE); r(d, 7, 6, 8, 10, CREAM)


@icon
def coins(d):
    for i, y in enumerate((11, 8, 5)):
        r(d, 2 + i % 2, y, 9 + i % 2, y + 2, GOLD); r(d, 2 + i % 2, y + 2, 9 + i % 2, y + 2, AMBER); r(d, 3 + i % 2, y, 6 + i % 2, y, CREAM)
    r(d, 11, 9, 13, 13, GOLD); r(d, 11, 9, 11, 13, CREAM); r(d, 13, 9, 13, 13, AMBER)


@icon
def loan(d):
    r(d, 2, 9, 9, 12, SKIN); r(d, 9, 8, 12, 9, SKIN); r(d, 1, 9, 2, 13, NAVY); r(d, 5, 2, 10, 6, GOLD); r(d, 5, 2, 10, 2, CREAM); r(d, 7, 3, 8, 5, AMBER)


@icon
def cart(d):
    r(d, 2, 4, 12, 9, WOOD); r(d, 2, 4, 12, 4, SAND); r(d, 2, 7, 12, 7, BROWN); r(d, 4, 2, 6, 3, CREAM); r(d, 8, 1, 10, 3, RED); r(d, 12, 6, 14, 6, BROWN)
    for x in (3, 9): d.ellipse((x, 9, x + 4, 13), fill=IRON); r(d, x + 2, 11, x + 2, 11, STEEL)


@icon
def hammer(d):
    d.line((4, 13, 10, 5), fill=WOOD, width=2); d.polygon([(5, 2), (11, 2), (14, 6), (12, 8), (9, 5), (5, 5)], fill=STEEL); r(d, 5, 2, 10, 2, WHITE)


@icon
def road(d):
    d.polygon([(5, 2), (10, 2), (14, 13), (1, 13)], fill=IRON)
    for y in (3, 7, 11): r(d, 7, y, 8, y + 1, CREAM)


@icon
def house(d):
    d.polygon([(7, 1), (8, 1), (14, 7), (1, 7)], fill=RED); r(d, 3, 8, 12, 13, CREAM); r(d, 7, 9, 9, 13, BROWN); r(d, 4, 9, 5, 10, SKY); r(d, 3, 8, 12, 8, SAND); d.line((7, 2, 3, 6), fill="#F07A6E")


@icon
def bell(d):
    r(d, 7, 1, 8, 2, AMBER); d.pieslice((3, 2, 12, 14), 180, 360, fill=GOLD); r(d, 3, 8, 12, 10, GOLD); r(d, 2, 11, 13, 11, AMBER); r(d, 7, 12, 8, 13, BROWN); r(d, 5, 5, 5, 9, CREAM)


@icon
def scales(d):
    r(d, 7, 2, 8, 12, GOLD); r(d, 5, 13, 10, 13, AMBER); r(d, 2, 3, 13, 3, GOLD)
    for x in (1, 10): d.line((x, 8, x + 2, 4), fill=SAND); d.line((x + 4, 8, x + 2, 4), fill=SAND); r(d, x, 8, x + 4, 9, STEEL)


@icon
def gavel(d):
    d.polygon([(3, 5), (7, 1), (11, 5), (7, 9)], fill=WOOD); d.line((5, 3, 9, 7), fill=SAND); d.line((9, 7, 13, 11), fill=BROWN, width=2); r(d, 2, 12, 9, 13, AMBER)


@icon
def flag(d):
    r(d, 2, 1, 3, 14, SAND); r(d, 4, 2, 13, 8, BLUE); r(d, 4, 4, 13, 5, CREAM); r(d, 12, 7, 13, 8, (0, 0, 0, 0)); r(d, 4, 2, 13, 2, SKY)


@icon
def crown(d):
    d.polygon([(2, 4), (5, 8), (7, 2), (8, 2), (10, 8), (13, 4), (12, 12), (3, 12)], fill=GOLD); r(d, 3, 11, 12, 12, AMBER); r(d, 7, 8, 8, 9, RED); r(d, 4, 9, 4, 9, SKY); r(d, 11, 9, 11, 9, SKY)


@icon
def map(d):
    r(d, 2, 3, 5, 12, CREAM); r(d, 6, 2, 9, 11, SAND); r(d, 10, 3, 13, 12, CREAM); d.line((3, 10, 7, 6), fill=BROWN); d.line((7, 6, 10, 8), fill=BROWN); r(d, 11, 5, 12, 6, RED); r(d, 3, 5, 4, 6, SKY)


@icon
def swords(d):
    d.line((3, 2, 12, 11), fill=STEEL, width=2); d.line((12, 2, 3, 11), fill=WHITE, width=2); r(d, 2, 12, 4, 13, WOOD); r(d, 11, 12, 13, 13, WOOD); r(d, 1, 10, 3, 11, GOLD); r(d, 12, 10, 14, 11, GOLD)


@icon
def ballot(d):
    r(d, 2, 7, 13, 13, BLUE); r(d, 2, 7, 13, 7, SKY); r(d, 5, 8, 10, 8, INK); r(d, 5, 1, 10, 7, CREAM); d.line((6, 4, 7, 5), fill=RED); d.line((7, 5, 9, 2), fill=RED); r(d, 2, 12, 13, 13, NAVY)


@icon
def mask(d):
    d.polygon([(2, 3), (13, 3), (12, 9), (8, 13), (7, 13), (3, 9)], fill=IRON); r(d, 4, 6, 6, 7, INK); r(d, 9, 6, 11, 7, INK); r(d, 2, 3, 13, 3, STEEL); r(d, 7, 10, 8, 10, WINE)


@icon
def treaty(d):
    r(d, 2, 2, 11, 12, CREAM); r(d, 4, 4, 9, 4, BROWN); r(d, 4, 6, 9, 6, BROWN); r(d, 4, 8, 6, 8, BROWN); d.ellipse((8, 7, 13, 12), fill=RED); r(d, 10, 9, 11, 10, WINE); r(d, 9, 12, 10, 14, WINE)


@icon
def globe(d):
    d.ellipse((2, 1, 12, 11), fill=BLUE); r(d, 5, 3, 8, 5, SAND); r(d, 7, 6, 10, 8, SAND); r(d, 3, 6, 4, 7, SAND); r(d, 4, 2, 5, 2, SKY); r(d, 6, 12, 8, 12, AMBER); r(d, 4, 13, 10, 13, GOLD)


@icon
def plus(d):
    r(d, 6, 2, 9, 13, GOLD); r(d, 2, 6, 13, 9, GOLD); r(d, 6, 2, 9, 2, CREAM); r(d, 2, 6, 5, 6, CREAM); r(d, 6, 13, 9, 13, AMBER)


@icon
def people(d):
    r(d, 9, 3, 12, 6, SKIN); r(d, 9, 2, 12, 3, BROWN); r(d, 8, 8, 14, 13, BLUE)
    r(d, 3, 4, 7, 8, SKIN); r(d, 3, 3, 7, 4, WOOD); r(d, 1, 9, 9, 13, RED); r(d, 1, 9, 9, 9, "#F07A6E"); r(d, 4, 6, 4, 6, INK); r(d, 6, 6, 6, 6, INK)


@icon
def office(d):
    d.polygon([(7, 1), (8, 1), (14, 5), (1, 5)], fill=CREAM); r(d, 2, 12, 13, 13, SAND)
    for x in (3, 7, 11): r(d, x, 6, x + 1, 11, CREAM)
    r(d, 1, 5, 14, 5, SAND)


@icon
def shield(d):
    d.polygon([(2, 2), (13, 2), (13, 8), (8, 14), (7, 14), (2, 8)], fill=BLUE); d.polygon([(8, 2), (13, 2), (13, 8), (8, 13)], fill=NAVY); r(d, 7, 4, 8, 10, GOLD); r(d, 5, 6, 10, 7, GOLD)


@icon
def news(d):
    r(d, 2, 2, 12, 13, CREAM); r(d, 13, 5, 13, 13, SAND); r(d, 3, 3, 11, 4, INK); r(d, 3, 6, 6, 9, BLUE)
    for y in (6, 8, 10, 12): r(d, 8 if y < 10 else 3, y, 11, y, WOOD)


@icon
def tent(d):
    r(d, 2, 3, 13, 6, CREAM)
    for x in (2, 6, 10): r(d, x, 3, x + 1, 7, RED)
    r(d, 3, 8, 3, 13, WOOD); r(d, 12, 8, 12, 13, WOOD); r(d, 3, 10, 12, 12, WOOD); r(d, 5, 9, 6, 9, GOLD); r(d, 8, 9, 10, 9, RED)


@icon
def tag(d):
    d.polygon([(2, 7), (7, 2), (13, 2), (13, 8), (8, 13), (7, 13), (2, 8)], fill=GOLD); r(d, 10, 4, 11, 5, INK); d.line((5, 8, 8, 5), fill=BROWN); d.line((7, 10, 10, 7), fill=BROWN)


@icon
def quest(d):
    r(d, 3, 2, 12, 13, NAVY); r(d, 4, 3, 11, 12, CREAM); r(d, 6, 1, 9, 3, GOLD)
    for y in (5, 8, 11): r(d, 5, y, 6, y + (0 if y == 11 else 1), RED if y < 11 else SAND); r(d, 8, y, 10, y, WOOD)


@icon
def tax(d):
    r(d, 3, 6, 12, 13, WOOD); d.ellipse((4, 4, 11, 9), fill=WOOD); r(d, 6, 2, 9, 4, SAND); r(d, 5, 4, 10, 4, AMBER); r(d, 6, 8, 9, 11, GOLD); r(d, 7, 9, 8, 10, AMBER); r(d, 4, 7, 4, 11, SAND)


@icon
def card(d):
    r(d, 1, 3, 14, 12, GOLD); r(d, 1, 3, 14, 3, CREAM); r(d, 3, 6, 5, 8, SAND); r(d, 1, 12, 14, 12, AMBER)
    for x in (3, 6, 9): r(d, x, 10, x + 1, 10, BROWN)
    r(d, 11, 5, 12, 5, WHITE)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, draw in ICONS.items():
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        draw(ImageDraw.Draw(im))
        out = im.copy()
        for y in range(16):
            for x in range(16):
                if im.getpixel((x, y))[3]: continue
                if any(0 <= x + a < 16 and 0 <= y + b < 16 and im.getpixel((x + a, y + b))[3] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    out.putpixel((x, y), EDGE)
        out.save(OUT / f"{name}.png")


if __name__ == "__main__":
    main()
