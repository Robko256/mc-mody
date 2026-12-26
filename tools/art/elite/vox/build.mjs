// node build.mjs <výstupný priečinok>: zapečie modely zakladateľa do JSON + RGBA (PNG z nich spraví build.py).
import fs from 'node:fs';
import { bake, atlas } from './vox.mjs';
import * as founder from './founder.mjs';
import * as necro from './necro.mjs';
import * as drafts from './drafts.mjs';
import * as dimen from './dimen.mjs';
import * as hall from './hall.mjs';
import * as astral from './astral.mjs';
import * as council from './council.mjs';
import * as mind from './mind.mjs';
import * as phantom from './phantom.mjs';
// Stredne podrobné podoby v hre; staré jemné ostávajú v phantom.mjs a council.mjs ako predloha.
import * as mid from './mid.mjs';
import * as balanced from './balanced.mjs';
import * as brood from './brood.mjs';
import * as forms from './forms.mjs';
import * as agents from './agents.mjs';
import * as beast from './beast.mjs';
import pav, * as peafowl from './pav.mjs';
const AGENTS = Object.keys(agents.GLOW);
import { SPECIES, insect } from './insects.mjs';
const out = process.argv[2] || 'out', size = { mask: 256, cane: 128, necro_karmin: 256, necro_tyrkys: 256, dimenzionista: 512, prizrak: 256, throne: 256, chair: 128, table: 512, astral_tien: 512, astral_hvezdar: 512, astral_hmlovina: 512, brood_branch: 256, brood_egg_moth: 128, brood_egg_butterfly: 128, brood_larva_moth: 128, brood_larva_butterfly: 128, brood_pupa_moth: 128, brood_pupa_butterfly: 128, gate: 256, astrolabe: 256, anchor: 128, ...Object.fromEntries(AGENTS.map(n => [n, 512])), guard: 256, hound: 256, raven: 128, bubble: 512, ultrakuma: 256, amok: 256, architekt: 256, sudca: 256, sudca_pecat: 128, sudca_pecat_zlom: 128, sudca_ohnivko: 64, sudca_zvitok: 128, sudca_vahy: 256, sudca_doska: 256, architekt_ram: 128, architekt_ram_zly: 128, architekt_kolo: 256, architekt_oko: 128, architekt_veza: 256, architekt_mesiac: 128, ...Object.fromEntries(beast.NAMES.map(n => [n, 256])), ...Object.fromEntries(peafowl.NAMES.map(n => [n, ['mask', 'vejar'].includes(n) ? 512 : 256])) }, all = { ...beast, ...forms, ...agents, ...brood, ...dimen, ...drafts, ...hall, ...astral, ...necro, ...founder, ...phantom, ...council, ...mid, ...mind, astral_tien: balanced.astral_tien_balanced, astral_hvezdar: balanced.astral_hvezdar_balanced, ...pav }, models = Object.fromEntries(Object.keys(size).map(n => [n, all[n]]));
// Kociek na bod modelu hráča (predvolene 3) a farba svetla od svietiacich kociek.
const grain = { ...Object.fromEntries(peafowl.NAMES.filter(n => peafowl.grain(n) != 3).map(n => [n, peafowl.grain(n)])), guard: 2, hound: 2, raven: 2, bubble: 2, necro_karmin: 2, necro_tyrkys: 2, dimenzionista: 4, prizrak: 2, architekt: 2, sudca: 2, ...Object.fromEntries(beast.NAMES.map(n => [n, beast.GRAIN[n] ?? 1])) }, glow = { ...Object.fromEntries(peafowl.NAMES.filter(n => !['mask', 'kukla', 'husenica', 'kuklicka'].includes(n)).map(n => [n, '#3d7bff'])), ...Object.fromEntries(beast.NAMES.map(n => [n, beast.E])), ...agents.GLOW, ...forms.GLOW, necro_karmin: necro.PAL.karmin.g, necro_tyrkys: necro.PAL.tyrkys.g, dimenzionista: drafts.GLOW.dimenzionista.g, prizrak: drafts.GLOW.prizrak.g, gate: dimen.P.g, astrolabe: dimen.P.g, anchor: dimen.P.g, brood_egg_butterfly: '#ff5cc0', brood_larva_butterfly: '#ff5cc0', brood_pupa_butterfly: '#ff5cc0', architekt: council.GLOW.architekt.g, sudca: council.GLOW.sudca.g, sudca_pecat: council.GLOW.sudca.g, sudca_pecat_zlom: '#ff5a24', sudca_ohnivko: council.GLOW.sudca.g, sudca_zvitok: council.GLOW.sudca.g, sudca_vahy: council.GLOW.sudca.g, sudca_doska: council.GLOW.sudca.g, architekt_ram: mind.GLOW.cold, architekt_ram_zly: mind.GLOW.warm, architekt_kolo: mind.GLOW.cold, architekt_oko: mind.GLOW.warm, architekt_veza: mind.GLOW.cold, architekt_mesiac: mind.GLOW.cold };
// Argosove podoby a vejár robí clanky.mjs (látky rozdelené na články).
for (const n of ['mask', 'astral_tien', 'astral_hvezdar', 'astral_hmlovina']) delete models[n];
// Hmyz: moth_0 až moth_5 a butterfly_0 až butterfly_5, premenený s koncovkou _own
for (const k in SPECIES) SPECIES[k].forEach((s, i) => { for (const own of [false, true]) models[`${k}_${i}${own ? '_own' : ''}`] = () => insect(k, i, own); });
for (const n of (process.argv[3] || Object.keys(models).join()).split(',')) {
  const parts = models[n]().map(p => ({ ...p, quads: bake(p.g, peafowl.NAMES.includes(n) && n != 'mask' ? { range: peafowl.grain(n) == 1 ? 3 : 5, power: .3, glow: glow[n] } : n == 'cane' || hall[n] ? { range: 4, power: .3 } : ['agent_kolos', 'guard', 'hound', 'raven', 'ultrakuma', 'amok', 'prizrak', 'architekt', 'sudca', ...beast.NAMES].includes(n) ? { range: 4, power: .3, glow: glow[n] } : size[n] ? { range: 7, power: .5, glow: glow[n] } : { range: 2, power: .25, glow: n.startsWith('b') ? '#ff5cc0' : '#a35cff' }) })), a = atlas(parts, size[n] ?? 128);
  fs.writeFileSync(`${out}/${n}.rgba`, a.base); fs.writeFileSync(`${out}/${n}_glow.rgba`, a.glow);
  // Štvoruholník: stena, rovina, u, v, šírka, výška, x a y v textúre, svieti
  fs.writeFileSync(`${out}/${n}.json`, JSON.stringify({ width: a.w, height: a.h, ...(grain[n] ? { size: grain[n] } : {}), ...(n.startsWith('alfa') ? { free: true } : {}), parts: parts.map(p => ({ name: p.name, bone: p.bone, pivot: p.pivot, ...(p.turn ? { turn: p.turn } : {}), quads: p.quads.flatMap(q => [q.f, q.w, q.u, q.v, q.W, q.H, q.tx, q.ty, q.px.some(c => c.glowing) ? 1 : 0]) })) }));
  console.log(n, 'kociek', parts.reduce((s, p) => s + p.g.m.size, 0), 'plôch', a.count, 'textúra', a.w + 'x' + a.h);
}
