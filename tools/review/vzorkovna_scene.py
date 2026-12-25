#!/usr/bin/env python3
"""Vzorkovňa: všetky druhy blokov cudzích modov z <modul>/run-review/mods v radoch, aby sa dalo pozrieť, ako fungujú.

REVIEW_SCENE=vzorkovna tools/review/capture.sh economy sk_sk. Mody si stiahni sám (nikdy do repozitára); z farieb a driev sa berie len jedna.
"""
import pathlib, re, sys, zipfile

out = pathlib.Path(sys.argv[1])
COLORS = 'white orange magenta light_blue yellow lime pink light_gray cyan purple blue brown green red black'.split()
WOODS = 'spruce birch jungle acacia dark_oak mangrove cherry bamboo crimson warped pale_oak'.split()
skip = re.compile(r'(^|_)(%s)(_|$)' % '|'.join(COLORS + WOODS))
lines, z = ['CMD gamemode spectator @a', 'CMD time set 6000', 'CMD weather clear'], 0
for jar in sorted((out.parent / 'mods').glob('*.jar')):
    names = [re.search(r'assets/([^/]+)/blockstates/(.+)\.json$', n) for n in zipfile.ZipFile(jar).namelist()]
    ids = sorted({(m[1], m[2]) for m in names if m and not skip.search(m[2]) and not re.search(r'stripped|slab|stairs|wall$|bricks|planks|_log|_wood$', m[2])})
    for page in range(0, len(ids), 24):
        part = ids[page:page + 24]
        lines.append(f'CMD fill -14 -61 {z - 6} 14 -61 {z + 9} minecraft:smooth_quartz')
        for i, (mod, name) in enumerate(part):
            x, d = -11 + i % 8 * 3, i // 8 * 3
            if re.search('tall|wardrobe|fridge|freezer', name): lines.append(f'CMD setblock {x} -59 {z + d} {mod}:{name}[half=upper] strict')
            lines.append(f'CMD setblock {x} -60 {z + d} {mod}:{name} strict')
        lines += [f'LOOK 0 4.2 {z - 9} 0 24', f'SHOT vzorkovna/{jar.stem}_{page // 24 + 1}', 'TEXT ' + ', '.join(n for _, n in part)]
        z += 40
out.write_text('\n'.join(lines) + '\n')
