#!/usr/bin/env bash
# Obrázky do okna Elity z tých istých modelov (po node build.mjs): 12 druhov, dva portréty a celá palica.
set -euo pipefail
cd "$(dirname "$0")"; T=$(mktemp -d); J=()
for k in moth butterfly; do for i in 0 1 2 3 4 5; do J+=("${k}_$i?m=${k}_${i}_own&cols=1&w=288&h=288&a=0&tilt=1.2&up=.28&cam=0,-1,112,0,-1,0,20&floor=0&bg=none&ex=2.7"); done; done
for l in mask coat mask_balanced coat_balanced; do J+=("look_$l?m=$l&cane=0&a=-.18&w=672&h=448&cam=0,82,200,0,75,0,14&floor=0&bg=%23805ab8&bg2=%2330204a&ex=2"); done
for l in tien hvezdar hmlovina tien_balanced hvezdar_balanced hmlovina_balanced; do J+=("look_$l?m=astral_$l&cane=0&a=-.18&w=432&h=672&cam=0,80,230,0,72,0,16&floor=0&bg=%235a3498&bg2=%23180c30&ex=1.6"); done
J+=("cane?m=cane&a=.3&w=368&h=1080&cam=0,52,300,0,49,0,20&floor=0&bg=none&ex=2")
node shot.cjs out "$T" "${J[@]}" > /dev/null
python3 comp.py "$T" look_mask look_coat look_tien look_hvezdar look_hmlovina look_mask_balanced look_coat_balanced look_tien_balanced look_hvezdar_balanced look_hmlovina_balanced
python3 - "$T" <<'P'
import sys, pathlib, json
from PIL import Image
t = pathlib.Path(sys.argv[1]); o = pathlib.Path('../../../../elite/src/main/resources/assets/realms_elite/textures/gui'); o.mkdir(exist_ok=True)
for p in sorted(t.glob('*.png')):
    n = p.stem; w, h = (96, 96) if n[-1].isdigit() else (336, 224) if n.startswith(('look_mask', 'look_coat')) else (216, 336) if n.startswith('look') else (184, 540)
    (Image.open(t / f'{n}.jpg') if n.startswith('look') else Image.open(p).convert('RGBA')).resize((w, h), Image.LANCZOS).save(o / f'{n}.png', optimize=True)
    (o / f'{n}.png.mcmeta').write_text(json.dumps({'texture': {'blur': True, 'clamp': True}}))
P
rm -rf "$T"
