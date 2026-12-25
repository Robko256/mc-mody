// node geo.mjs <výstup> [mená]: tvor z drobných kociek -> kostra a plochy pre GeckoLib (formát Blockbench/Bedrock) + textúry RGBA.
// Dá sa otvoriť v Blockbenchi. Pohyby k tomu píše tools/art/motion/tvory.py, PNG spraví geo.py.
import fs from 'node:fs';
import { bake, atlas } from './vox.mjs';
import { KOSTRY, kostra, E } from './beast.mjs';
const out = process.argv[2], deg = v => +(v * 180 / Math.PI).toFixed(3), r3 = v => +v.toFixed(4);
/** Naše osi (z dopredu) -> osi GeckoLib (x aj z otočené); poradie otočenia Z, Y, X. */
function euler(t) {
  const s = [-1, 1, -1], q = (i, j) => t[i * 4 + j] * s[i] * s[j], y = Math.asin(Math.max(-1, Math.min(1, -q(2, 0))));
  return [-deg(Math.atan2(q(2, 1), q(2, 2))), -deg(y), deg(Math.atan2(q(1, 0), q(0, 0)))];
}
for (const n of (process.argv[3] || Object.keys(KOSTRY).join()).split(',')) {
  const bones = kostra(KOSTRY[n]()).map(b => b.g ? { ...b, quads: bake(b.g, { range: 4, power: .3, glow: E }) } : b), a = atlas(bones.filter(b => b.g), 128);
  const json = bones.map(b => {
    if (!b.g) return { name: b.name, ...(b.parent ? { parent: b.parent } : {}), pivot: [r3(b.pivot[0]), r3(b.pivot[1]), r3(-b.pivot[2])] };
    const p = [b.turn[3], b.turn[7], b.turn[11]];
    const cubes = b.quads.map(q => {
      const ax = q.f >> 1, ua = ax == 0 ? 2 : 0, va = ax == 1 ? 2 : 1, lo = [0, 0, 0], sz = [0, 0, 0];
      lo[ax] = q.w + (q.f & 1 ^ 1); lo[ua] = q.u; lo[va] = q.v; sz[ua] = q.W; sz[va] = q.H;
      const flipU = q.f == 0 || q.f == 5, flipV = q.f != 2, face = ['west', 'east', 'up', 'down', 'north', 'south'][q.f];
      return { origin: [r3(p[0] + lo[0]), r3(p[1] + lo[1]), r3(-(p[2] + lo[2] + sz[2]))], size: sz, uv: { [face]: { uv: [q.tx + (flipU ? q.W : 0), q.ty + (flipV ? q.H : 0)], uv_size: [flipU ? -q.W : q.W, flipV ? -q.H : q.H] } } };
    });
    return { name: b.name, parent: b.parent, pivot: [r3(p[0]), r3(p[1]), r3(-p[2])], rotation: euler(b.turn), cubes };
  });
  fs.writeFileSync(`${out}/${n}.geo.json`, JSON.stringify({ format_version: '1.12.0', 'minecraft:geometry': [{ description: { identifier: 'geometry.' + n, texture_width: a.w, texture_height: a.h, visible_bounds_width: 5, visible_bounds_height: 4, visible_bounds_offset: [0, 1, 0] }, bones: json }] }));
  fs.writeFileSync(`${out}/${n}.rgba`, a.base); fs.writeFileSync(`${out}/${n}_glowmask.rgba`, a.glow);
  console.log(n, 'kostí', bones.filter(b => !b.g).length, 'plôch', a.count, 'textúra', a.w + 'x' + a.h);
}
