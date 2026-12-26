"""python3 akumy_ikony.py <priečinok so snímkami ikony_*.png>: obrázky akumov do okna (textures/gui/moc/akuma_<druh>.png).
Snímky robí REVIEW_SCENE=akumovia_ikony; pozadie je zo svetlozeleného betónu, ktorý žiadny akuma nenosí."""
import pathlib, sys
import numpy as np
from PIL import Image
out = pathlib.Path(__file__).parents[3] / 'elite/src/main/resources/assets/realms_elite/textures/gui/moc'
for f in sorted(pathlib.Path(sys.argv[1]).glob('ikony_*.png')):
    a = np.asarray(Image.open(f).convert('RGB')).astype(int); r, g, b = a[..., 0], a[..., 1], a[..., 2]
    keep = ~((g > r * 1.35) & (g > b * 1.6) & (g > 40))
    ys, xs = np.nonzero(keep); y0, y1 = np.percentile(ys, 0.2), np.percentile(ys, 99.8); x0, x1 = np.percentile(xs, 0.2), np.percentile(xs, 99.8)
    h, w = y1 - y0, x1 - x0
    # Ľudia majú na obrázku hlavu a hruď, tvory celé telo.
    tall = h > w * 1.15 and f.stem[6:] not in ('cerberus', 'heist', 'pav'); side = max(h * 0.56 if tall else max(h, w), 40)
    cx = np.nonzero(keep[int(y0):int(y0 + h * 0.3)])[1]; mid = np.median(cx) if tall else (x0 + x1) / 2
    top = y0 - side * 0.04 if tall else (y0 + y1 - side) / 2
    im = Image.fromarray(np.dstack([a, keep * 255]).astype('uint8'))
    im.crop((int(mid - side / 2), int(top), int(mid + side / 2), int(top + side))).resize((96, 96), Image.BOX).save(out / ('akuma_' + f.stem.removeprefix('ikony_') + '.png'))
