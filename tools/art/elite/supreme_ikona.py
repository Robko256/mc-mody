"""Ikona Supreme do hlavného menu: čierne slnko, zlatý okraj, lúče a zlomený kruh (32×32)."""
import math
from pathlib import Path
from PIL import Image

HOT, GOLD, STONE, BLACK = (255, 233, 168, 255), (217, 168, 58, 255), (232, 225, 210, 255), (2, 2, 3, 255)
im = Image.new('RGBA', (32, 32))
for y in range(32):
    for x in range(32):
        dx, dy = x - 15.5, y - 15.5
        d, a = math.hypot(dx, dy), math.degrees(math.atan2(dy, dx)) % 360
        if d <= 6.4: c = BLACK
        elif d <= 7.7: c = HOT
        elif 13.3 <= d <= 15.3 and not (20 < a < 62 or 150 < a < 178 or 250 < a < 290): c = STONE if int(a) % 45 > 10 else GOLD
        elif 8.6 < d < 11.8 and min(a % 45, 45 - a % 45) * d * math.pi / 180 < 0.62: c = HOT if round(a / 45) % 2 == 0 else GOLD
        else: continue
        im.putpixel((x, y), c)
im.save(Path(__file__).parents[3] / 'elite/src/main/resources/assets/realms_elite/textures/gui/supreme.png')
