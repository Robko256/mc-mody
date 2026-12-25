// node build.mjs <výstupný priečinok>: zapečie modely zakladateľa do JSON + RGBA (PNG z nich spraví build.py).
import fs from 'node:fs';
import { bake, atlas } from './vox.mjs';
import * as founder from './founder.mjs';
import * as necro from './necro.mjs';
import * as drafts from './drafts.mjs';
const F = { ...founder, ...necro, ...drafts }, out = process.argv[2] || 'out', size = { mask: 256, coat: 256, cane: 128, necro_karmin: 256, necro_tyrkys: 256, dimenzionista: 512, prizrak: 512 };
// Kociek na bod modelu hráča (predvolene 3) a farba svetla od svietiacich kociek.
const grain = { necro_karmin: 2, necro_tyrkys: 2, dimenzionista: 4, prizrak: 4 }, glow = { necro_karmin: necro.PAL.karmin.g, necro_tyrkys: necro.PAL.tyrkys.g, dimenzionista: drafts.GLOW.dimenzionista.g, prizrak: drafts.GLOW.prizrak.g };
for (const n of (process.argv[3] || 'mask,coat,cane,necro_karmin,necro_tyrkys,dimenzionista,prizrak').split(',')) {
  const parts = F[n]().map(p => ({ ...p, quads: bake(p.g, n == 'cane' ? { range: 4, power: .3 } : { range: 7, power: .5, glow: glow[n] }) })), a = atlas(parts, size[n]);
  fs.writeFileSync(`${out}/${n}.rgba`, a.base); fs.writeFileSync(`${out}/${n}_glow.rgba`, a.glow);
  // Štvoruholník: stena, rovina, u, v, šírka, výška, x a y v textúre, svieti
  fs.writeFileSync(`${out}/${n}.json`, JSON.stringify({ width: a.w, height: a.h, ...(grain[n] ? { size: grain[n] } : {}), parts: parts.map(p => ({ name: p.name, bone: p.bone, pivot: p.pivot, quads: p.quads.flatMap(q => [q.f, q.w, q.u, q.v, q.W, q.H, q.tx, q.ty, q.px.some(c => c.glowing) ? 1 : 0]) })) }));
  console.log(n, 'kociek', parts.reduce((s, p) => s + p.g.m.size, 0), 'plôch', a.count, 'textúra', a.w + 'x' + a.h);
}
