#!/usr/bin/env bash
# Obrázky do okna a kolesa Vládcu svorky z tých istých modelov (po node build.mjs): moci, aspekty a portréty tvorov.
set -euo pipefail
cd "$(dirname "$0")"; T=$(mktemp -d); C='cane=0&floor=0&bg=none&w=256&h=256&ex=1.8&warm=1'
node shot.cjs out "$T" "alpha?m=alfa&a=-.35&$C&cam=0,92,150,0,88,0,34" "bond?m=pahrebnik&a=-.6&$C&ex=3&cam=0,52,130,6,30,0,36" "eyes?m=sepotka&a=-.35&$C&cam=0,44,95,3,28,0,36" "aspect?m=alfa_pahreba&a=-.4&$C&cam=0,95,190,0,78,0,34" "border?m=svorka_znak&a=-.3&$C&cam=0,95,190,0,72,0,36" "gate?m=svorka_brana&a=-.15&$C&cam=0,110,420,0,92,0,28" \
  "wings?m=alfa_kridla&a=2.7&$C&cam=0,110,260,0,84,0,30" "stone?m=alfa_skala&a=-.35&$C&cam=0,95,190,0,76,0,34" "deep?m=alfa_hlbina&a=-.35&$C&cam=0,95,190,0,76,0,34" "ember?m=alfa_pahreba&a=.3&$C&cam=0,95,220,0,70,0,34" \
  "lovec?m=lovec&a=-.35&$C&cam=0,84,130,0,82,0,34" "pahrebnik?m=pahrebnik&a=-.75&$C&ex=3&cam=0,60,180,0,28,0,30" "sepotka?m=sepotka&a=-.75&$C&cam=0,50,125,0,28,0,30&up=.4" "perorozec?m=perorozec&a=-.75&$C&cam=0,95,300,0,66,0,30" "balvanec?m=balvanec&a=-.75&$C&cam=0,90,280,0,44,0,30" > /dev/null
python3 - "$T" <<'P'
import sys, pathlib, json
from PIL import Image, ImageDraw
t = pathlib.Path(sys.argv[1]); o = pathlib.Path('../../../../elite/src/main/resources/assets/realms_elite/textures/gui/beast'); o.mkdir(exist_ok=True)
def out(n, im):
    im.resize((96, 96), Image.LANCZOS).save(o / f'{n}.png', optimize=True)
    (o / f'{n}.png.mcmeta').write_text(json.dumps({'texture': {'blur': True, 'clamp': True}}))
for p in sorted(t.glob('*.png')): out(p.stem, Image.open(p).convert('RGBA'))
# Znaky, ktoré nie sú tvor: labka, roh a tri rozkazy.
E, I, K = (255, 122, 34, 255), (239, 226, 198, 255), (38, 23, 26, 255)
def draw(n, f):
    im = Image.new('RGBA', (256, 256)); f(ImageDraw.Draw(im)); out(n, im)
def paw(d, x=0, y=0, s=1., c=E):
    e = lambda a, b, w, h: d.ellipse((x + (a - w) * s, y + (b - h) * s, x + (a + w) * s, y + (b + h) * s), fill=c)
    e(128, 164, 52, 42); e(60, 112, 20, 28); e(102, 72, 20, 30); e(154, 72, 20, 30); e(196, 112, 20, 28)
draw('trail', lambda d: (paw(d, -14, 74, .62, (255, 122, 34, 150)), paw(d, 100, -6, .62)))
def horn(d):
    for i in range(60):
        u = i / 59; a = 2.5 + u * 2.9; r = 82; w = 9 + 25 * u
        x, y = 128 + __import__('math').cos(a) * r, 150 + __import__('math').sin(a) * r * .9
        d.ellipse((x - w, y - w, x + w, y + w), fill=E if i in range(14, 19) or i in range(40, 45) else I)
    d.ellipse((186, 74, 240, 128), fill=K)
draw('order', horn)
draw('follow', lambda d: (paw(d, 0, 90, .5, (255, 122, 34, 130)), paw(d, 62, 40, .5, (255, 122, 34, 190)), paw(d, 128, -10, .5)))
draw('guard', lambda d: (d.polygon([(128, 24), (216, 56), (208, 150), (128, 232), (48, 150), (40, 56)], fill=I), paw(d, 48, 44, .62)))
draw('free', lambda d: (d.ellipse((24, 24, 232, 232), outline=I, width=16), d.polygon([(178, 78), (142, 142), (114, 114)], fill=E), d.polygon([(78, 178), (142, 142), (114, 114)], fill=I)))
P
rm -rf "$T"
