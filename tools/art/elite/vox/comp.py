"""python3 comp.py <priečinok> <názov>...: k renderu pridá žiaru svietiacich kociek a stmavenie okrajov."""
import sys
from PIL import Image, ImageFilter, ImageChops, ImageDraw
d, *names = sys.argv[1:]
for n in names:
    a = Image.open(f'{d}/{n}.png').convert('RGB'); g = Image.open(f'{d}/{n}_g.jpg').convert('RGB'); w, h = a.size; s = max(1, h / 1200)
    q = g.resize((w // 4, h // 4), Image.BOX)
    for r, k in ((1, .3), (4, .32), (14, .3)):
        b = q.filter(ImageFilter.GaussianBlur(r * s)).resize((w, h), Image.BILINEAR).point(lambda v, k=k: int(v * k)); a = ImageChops.screen(a, b)
    m = Image.new('L', (64, 64), 0); ImageDraw.Draw(m).ellipse((-8, -8, 72, 72), fill=255); m = m.filter(ImageFilter.GaussianBlur(9)).resize((w, h), Image.BICUBIC).point(lambda v: 140 + v * 115 // 255)
    ImageChops.multiply(a, Image.merge('RGB', (m, m, m))).save(f'{d}/{n}.jpg', quality=90)
