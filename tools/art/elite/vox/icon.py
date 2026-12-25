"""python3 icon.py <render.png> <cieľ.png>: ikona palice do inventára z renderu s priehľadným pozadím."""
import sys
from PIL import Image, ImageEnhance
i = Image.open(sys.argv[1]).rotate(-45, Image.BICUBIC); w = i.width
i = i.crop((int(w * .15), int(w * .1), int(w * .87), int(w * .82))).resize((32, 32), Image.LANCZOS)
a = i.getchannel('A').point(lambda v: 255 if v > 90 else 0); i = ImageEnhance.Contrast(i.convert('RGB')).enhance(1.15).convert('RGBA'); i.putalpha(a); i.save(sys.argv[2])
