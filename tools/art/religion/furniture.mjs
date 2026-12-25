// Zariadenie krypty: oltár, lavica, svietnik (horí / zhasnutý) a znak mory kriedou. 16 kociek na blok, predok hľadí do +z, y od podlahy.
// node furniture.mjs <výstup>; potom install.py
import fs from 'fs';
import { G, bake, atlas, hsh } from '../elite/vox/vox.mjs';
const P = { pale: ['#8f8490', '#b9adb6', '#d8ccd2', '#efe6e8'], stone: ['#0f0c14', '#1a1522', '#272032', '#3a3049'], wood: ['#1c1216', '#2b1b1e', '#3c2829', '#523a35'], cloth: ['#280c36', '#43174f', '#5f2369', '#86408e'], silver: ['#5d5a68', '#9a97a6', '#d5d2de'], wax: ['#cdb9d8', '#ecdff0'], lit: '#b06bff', core: '#efdcff', warm: '#ffd9a0' };
const pick = (r, x, y, z, k = 1.6) => r[Math.max(0, Math.min(r.length - 1, Math.floor(1 + hsh(x >> 1, y >> 1, z >> 1) * k + hsh(x, y, z) * .5)))];
const pale = (x, y, z) => pick(P.pale, x, y, z, 1.8), stone = (x, y, z) => pick(P.stone, x, y, z), wood = (x, y, z) => P.wood[Math.min(3, (hsh(x >> 2, y >> 1, z >> 1) * 2.2 + hsh(x >> 1, y, z) * 1.4) | 0)];
const box = (g, a, b, c, d, e, f, col, o) => { for (let x = a; x <= d; x++) for (let y = b; y <= e; y++) for (let z = c; z <= f; z++) g.set(x, y, z, typeof col == 'function' ? col(x, y, z) : col, o); };
const sym = (g, a, b, c, d, e, f, col, o) => { box(g, a, b, c, d, e, f, col, o); box(g, -d, b, c, -a, e, f, (x, y, z) => typeof col == 'function' ? col(-x, y, z) : col, o); };
const disc = (g, cx, cy, cz, r, col, o) => { for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) if (x * x + z * z <= r * r + r * .6) g.set(cx + x, cy, cz + z, typeof col == 'function' ? col(x, cy, z) : col, o); };
/** Sviečka so stečeným voskom; výška h, plameň alebo čierny knôt. */
const candle = (g, x, y, z, h, on = 1) => {
  for (let i = 0; i < h; i++) for (const [a, b] of [[0, 0], [1, 0], [0, 1], [1, 1]]) g.set(x + a, y + i, z + b, P.wax[i > h - 3 ? 1 : 0]);
  g.set(x - 1, y + h - 2, z, P.wax[0]); g.set(x - 1, y + h - 3, z, P.wax[0]); g.set(x + 2, y + h - 2, z + 1, P.wax[0]); g.set(x, y + h - 3, z + 2, P.wax[0]); g.set(x, y + h - 4, z + 2, P.wax[0]);
  if (!on) return void g.set(x, y + h, z, '#0c0a10');
  for (const [a, b] of [[0, 0], [1, 0], [0, 1], [1, 1]]) { g.set(x + a, y + h, z + b, P.lit, 1); g.set(x + a, y + h + 1, z + b, P.core, 1); } g.set(x, y + h + 2, z, P.core, 1); g.set(x, y + h + 3, z, P.lit, 1);
};
/** Krídlo mory v rovine (u od tela, v nahor): 0 nič, 1 okraj, 2 rebro, 3 plocha, 4 oko. */
const wing = (u, v, s) => { const x = u / s, y = v / s, f = (a, b) => { const top = .55 + .42 * Math.sin(a * 2.2) - (a > .82 ? (a - .82) * 1.6 : 0), low = .12 - a * .1 + a * a * .28, up = a > 0 && b < top && b > low && Math.hypot((a - .35) / .66, (b - .42) / .64) < 1, r = Math.hypot((a - .36) / 1.05, b + .2), down = a > 0 && b <= low + .02 && r < .36 && b > -.62; return up || down; }; if (!f(x, y)) return 0; const e = .055; if (!f(x + e, y) || !f(x, y + e) || !f(x, y - e) || !f(x - e, y) && x > .08) return 1; if (Math.hypot(x - .66, y - .5) < .13 || Math.hypot(x - .36, y + .24) < .09) return 4; return Math.floor((Math.atan2(y + .1, x) + 4) * 5.2) % 2 && Math.abs((Math.atan2(y + .1, x) + 4) * 5.2 % 1) < .28 ? 2 : 3; };
const moth = (g, cx, cy, s, set) => { for (let u = 1; u <= s; u++) for (let v = -s; v <= s; v++) { const k = wing(u, v, s); if (k) { set(cx + u, cy + v, k); set(cx - u, cy + v, k); } } for (let v = -Math.floor(s * .5); v <= Math.floor(s * .42); v++) set(cx, cy + v, 5); for (let i = 0; i < s * .3; i++) { set(cx + 1 + Math.floor(i * .55), cy + Math.floor(s * .42) + i, 1); set(cx - 1 - Math.floor(i * .55), cy + Math.floor(s * .42) + i, 1); } };

/** Oltár: sarkofág s reliéfom mory, zamatová pokrývka so strapcami, misa so svetlom a dve kopy sviečok. */
export function altar() {
  const g = new G();
  box(g, -21, 0, -8, 21, 1, 8, stone); box(g, -19, 2, -7, 19, 3, 7, (x, y, z) => P.stone[y == 3 ? 3 : 2]);
  box(g, -16, 4, -5, 16, 13, 5, stone);
  for (const x of [15, 16, 17]) for (const z of [-6, 6]) sym(g, x, 4, z - (z > 0 ? 1 : 0), x, 13, z + (z < 0 ? 1 : 0), (a, y) => y % 3 == 0 ? P.pale[1] : P.pale[2], 2);
  sym(g, 5, 4, 6, 5, 13, 6, pale); sym(g, 11, 4, 6, 11, 13, 6, pale); box(g, -16, 4, 6, 16, 4, 6, pale);
  box(g, -20, 14, -8, 20, 15, 8, stone); box(g, -21, 16, -9, 21, 16, 9, (x, y, z) => Math.abs(x) > 19 || Math.abs(z) > 7 ? P.pale[(x + z & 3) ? 2 : 1] : P.stone[2], 2);
  // Pokrývka: pás cez stred, padá dopredu a končí strapcami.
  box(g, -9, 17, -9, 9, 17, 9, (x, y, z) => Math.abs(x) == 9 ? P.silver[1] : P.cloth[(Math.abs(x) + Math.abs(z)) % 6 < 2 ? 3 : 2]);
  for (let y = 6; y <= 17; y++) for (let x = -9; x <= 9; x++) { const end = 6 + Math.floor(Math.abs(x) * .45); if (y < end) continue; g.set(x, y, 10, y == end ? P.silver[2] : Math.abs(x) == 9 ? P.silver[1] : P.cloth[(x * 3 + 40) % 7 == 0 ? 1 : 2], y == end ? 2 : 0); }
  moth(g, 0, 12, 7, (x, y, k) => { if (y > 7 && y < 17) g.set(x, y, 11, k == 3 ? P.cloth[3] : k == 4 ? P.core : k == 5 ? P.silver[2] : P.lit, k == 3 ? 0 : k == 5 ? 2 : 1); });
  // Strieborná misa so svetlom.
  for (const [y, r] of [[18, 3], [19, 1], [20, 1], [21, 3], [22, 5], [23, 5]]) disc(g, 0, y, 0, r, (x, yy, z) => P.silver[(x + z) & 1 ? 1 : 2], 2);
  disc(g, 0, 23, 0, 4, (x, y, z) => (x * x + z * z < 6 ? P.core : P.lit), 1); for (const [x, y, z] of [[0, 25, 0], [2, 26, -1], [-2, 27, 1], [1, 29, 1], [-1, 31, 0]]) g.set(x, y, z, P.lit, 1);
  for (const [x, z, h] of [[13, -5, 9], [16, -2, 6], [12, -1, 5], [17, 3, 4], [14, 4, 3]]) { candle(g, x, 17, z, h); candle(g, -x - 1, 17, z, h - (z & 1)); }
  return g;
}
/** Lavica: kratšia než blok, aby sa rad skladal; bočnice s gotickým oblúkom, kľačadlo vzadu. */
export function pew() {
  const g = new G();
  box(g, -8, 6, -3, 7, 7, 4, wood); box(g, -8, 7, 4, 7, 7, 5, P.wood[3]);
  for (let y = 8; y <= 18; y++) { const z = -4 - Math.floor((y - 8) / 5); box(g, -8, y, z, 7, y, z + 1, (x, yy, zz) => y == 18 || y == 9 ? P.wood[3] : (x + 80) % 4 == 0 ? P.wood[0] : wood(x, yy, zz)); }
  box(g, -8, 19, -7, 7, 19, -4, P.wood[3]);
  for (const x of [-8, 7]) { box(g, x, 0, -6, x, 5, 4, wood); box(g, x, 0, -7, x, 1, 5, P.wood[3]); for (const [y, z] of [[2, 0], [3, 0], [4, 0], [2, 1], [3, 1], [2, -1], [3, -1]]) g.set(x, y, z, null); }
  box(g, -8, 3, -8, 7, 3, -7, P.cloth[2]); box(g, -8, 2, -8, 7, 2, -7, P.wood[1]); // kľačadlo pre zadný rad
  for (const x of [-4, 3]) { box(g, x, 12, -5, x, 15, -5, P.silver[1], 2); } g.set(-1, 13, -4, P.lit, 1); g.set(0, 13, -4, P.lit, 1); g.set(-1, 14, -4, P.core, 1); g.set(0, 14, -4, P.core, 1);
  return g;
}
/** Vysoký svietnik so siedmimi ramenami, po jednom za každého boha. */
export function candelabrum(on = 1) {
  const g = new G();
  disc(g, 0, 0, 0, 5, stone); disc(g, 0, 1, 0, 4, (x, y, z) => P.silver[1], 2); disc(g, 0, 2, 0, 2, P.silver[2], 2);
  for (let y = 3; y < 30; y++) for (const [x, z] of [[0, 0], [1, 0], [0, 1], [1, 1]]) g.set(x, y, z, P.silver[(y >> 1) + x + z & 1 ? 0 : 1], 2);
  for (const y of [9, 18, 25]) box(g, -1, y, -1, 2, y + 1, 2, P.silver[2], 2);
  for (const [r, h] of [[4, 27], [8, 24], [12, 21]]) for (const s of [1, -1]) {
    for (let i = 0; i <= r; i++) { const y = h - 5 + Math.round(5 * Math.pow(i / r, 3)); for (const z of [0, 1]) g.set(s > 0 ? 1 + i : -i, y, z, P.silver[i & 1], 2); }
    const x = s > 0 ? r : -r - 1; box(g, x + (s > 0 ? 0 : 0) - 1, h + 1, -1, x + 2, h + 1, 2, P.silver[2], 2); candle(g, x, h + 2, 0, r == 8 ? 6 : 5, on);
  }
  box(g, -1, 30, -1, 2, 30, 2, P.silver[2], 2); candle(g, 0, 31, 0, 8, on);
  return g;
}
/** Znak mory kriedou na zemi: 2,6 bloku, dva kruhy, sedem bodiek a roztretá krieda. */
export function mark() {
  const g = new G(), chalk = (x, z) => { const h = hsh(x, 0, z); if (h > .2) g.set(x, 0, z, h > .75 ? '#f2e9f6' : h > .4 ? '#cfc0da' : '#a48fb6'); };
  for (let x = -21; x <= 21; x++) for (let z = -21; z <= 21; z++) { const d = Math.hypot(x, z); if (Math.abs(d - 20) < .6 || Math.abs(d - 17.4) < .5) chalk(x, z); }
  for (let i = 0; i < 7; i++) { const a = i * 2 * Math.PI / 7, x = Math.round(Math.sin(a) * 18.7), z = Math.round(-Math.cos(a) * 18.7); for (const [u, v] of [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]]) g.set(x + u, 0, z + v, u || v ? P.lit : P.core, 1); }
  moth(g, 0, 0, 15, (x, y, k) => { if (k == 1 || k == 2 || k == 5) chalk(x, y); else if (k == 4) g.set(x, 0, y, P.lit, 1); });
  return g;
}
/** Presvetlená mora na stenu za oltárom, 8 kociek na blok: strieborné žily, sklo od purpurovej po fialovú, v očiach svetlo. */
export function window_() {
  const g = new G(), R = 34, glass = ['#5a1fb0', '#7a34d8', '#9a4df0', '#b45cf0', '#d060d8'];
  for (const s of [1, -1]) for (let u = 0; u <= R + 2; u++) for (let v = -24; v <= 34; v++) {
    const k = u ? wing(u, v, R) : 0; if (!k) continue;
    const z = 1 + Math.floor(Math.max(0, u - 12) / 9), r = Math.hypot(u - 4, v) / R, eye1 = Math.hypot(u / R - .66, v / R - .5), eye2 = Math.hypot(u / R - .36, v / R + .24);
    if (k == 1 || k == 2) { box(g, Math.min(s * u, s * u), v, z - 1, s * u, v, z + (k == 1 ? 1 : 0), P.silver[k == 1 ? 2 : 1], 2); continue; }
    if (k == 4) { const e = Math.min(eye1 / .13, eye2 / .09); g.set(s * u, v, z, e > .75 ? P.silver[2] : e > .4 ? '#ff9be8' : P.core, e > .75 ? 2 : 1); g.set(s * u, v, z - 1, P.cloth[0]); continue; }
    g.set(s * u, v, z - 1, P.cloth[0]); g.set(s * u, v, z, glass[Math.min(4, Math.floor(r * 4 + hsh(u >> 1, v >> 1, 3) * 1.3))], 1);
  }
  for (let v = -18; v <= 16; v++) { const r = v < -8 ? 1 + Math.floor((v + 18) / 5) : v < 6 ? 3 : v < 12 ? 2 : 3; box(g, -r, v, 0, r, v, 3, (x) => v % 4 == 0 && v < 6 ? P.lit : P.stone[Math.abs(x) == r ? 3 : 2], v % 4 == 0 && v < 6 ? 1 : 0); }
  for (const s of [1, -1]) { for (let i = 0; i < 12; i++) box(g, s * (2 + Math.floor(i * .7)), 16 + i, 1, s * (2 + Math.floor(i * .7)), 17 + i, 1, P.silver[2], 2); g.set(s * 2, 14, 4, P.core, 1); g.set(s * 1, 14, 4, P.core, 1); g.set(s * 2, 13, 4, P.lit, 1); }
  return g;
}
/** Pečať krypty do ruky: čierny kotúč so strieborným okrajom a svietiacou morou, dole hrot, ktorým sa zapichne do zeme. */
export function seal() {
  const g = new G();
  for (let x = -14; x <= 14; x++) for (let y = -14; y <= 14; y++) { const d = Math.hypot(x, y); if (d > 14.2) continue; const rim = d > 12; for (let z = rim ? -2 : -1; z <= (rim ? 2 : 1); z++) g.set(x, y + 30, z, rim ? P.silver[Math.floor((Math.atan2(y, x) + 4) * 4) % 2 ? 1 : 2] : pick(P.stone, x, y, z), rim ? 2 : 0); }
  for (const z of [-2, 2]) moth(g, 0, 29, 10, (x, y, k) => g.set(x, y, z, k == 1 || k == 5 ? P.silver[2] : k == 2 ? P.cloth[1] : k == 4 ? P.core : P.lit, k == 1 || k == 5 ? 2 : k == 2 ? 0 : 1));
  for (let y = 1; y < 17; y++) { const r = y < 4 ? 0 : y < 11 ? 1 : 2; box(g, -r, y, -Math.min(r, 1), r, y, Math.min(r, 1), P.silver[y % 4 == 0 ? 2 : (y & 1)], 2); }
  box(g, -4, 15, -2, 4, 16, 2, P.silver[2], 2); for (const s of [1, -1]) box(g, s * 5, 14, -1, s * 5, 15, 1, P.silver[1], 2);
  return g;
}
/** Dar od ľudí: otvorená truhlička so zamatom, zväzky bankoviek s fialovou páskou a jedna sviečka na veku. */
export function gift() {
  const g = new G(), note = ['#8b7aa8', '#b9a9cf', '#ded2ea'];
  box(g, -7, 0, -4, 7, 1, 5, P.wood[0]); box(g, -7, 2, -4, 7, 6, 5, wood); box(g, -6, 2, -3, 6, 6, 4, null); box(g, -6, 2, -3, 6, 2, 4, P.cloth[2]);
  for (const x of [-7, 7]) for (const z of [-4, 5]) box(g, x, 0, z, x, 7, z, P.silver[1], 2);
  box(g, -7, 7, -4, 7, 7, -4, P.silver[1], 2); box(g, -7, 7, 5, 7, 7, 5, P.silver[2], 2); box(g, -7, 7, -3, -7, 7, 4, P.silver[1], 2); box(g, 7, 7, -3, 7, 7, 4, P.silver[1], 2);
  // Veko je odklopené dozadu.
  for (let y = 8; y <= 14; y++) { const z = -5 - Math.floor((y - 8) / 3); box(g, -7, y, z - 1, 7, y, z - 1, wood); box(g, -6, y, z, 6, y, z, P.cloth[y & 1 ? 2 : 1]); for (const x of [-7, 7]) g.set(x, y, z, P.silver[1], 2); }
  box(g, -7, 15, -8, 7, 15, -7, P.silver[2], 2);
  // Zväzky: vrstvy papiera, cez stred páska, navrchu číslo.
  const wad = (x, y, z, h) => { box(g, x, y, z, x + 3, y + h - 1, z + 6, (a, b, c) => c == z + 3 ? P.cloth[3] : b == y + h - 1 ? note[(a == x || a == x + 3 || c == z || c == z + 6) ? 2 : 1] : note[(b + a) & 1 ? 0 : 2]); g.set(x + 1, y + h - 1, z + 1, P.cloth[1]); g.set(x + 2, y + h - 1, z + 5, P.cloth[1]); };
  wad(-6, 3, -3, 5); wad(-2, 3, -2, 6); wad(3, 3, -3, 4); wad(-5, 8, -3, 2); wad(2, 7, -2, 2);
  // Bankovka cez okraj, mora na prednej stene a pečať.
  box(g, 3, 5, 6, 5, 8, 6, (x, y) => note[(x + y) & 1 ? 1 : 2]); moth(g, 0, 3, 4, (x, y, k) => { if (y > 0 && y < 7) g.set(x, y, 6, k == 3 ? P.cloth[3] : k == 5 ? P.silver[2] : P.lit, k == 3 ? 0 : 1); });
  return g;
}
/** Zapečatený list v nožičkách mory. */
export function letter() {
  const g = new G();
  box(g, -8, -5, 0, 7, 5, 1, (x, y, z) => x == -8 || x == 7 || y == -5 || y == 5 ? '#cbb8d6' : '#f1e8f5');
  for (let x = -7; x <= 6; x++) { const y = 5 - Math.floor((7.5 - Math.abs(x + .5)) * .8); for (const z of [-1, 2]) g.set(x, y, z, '#a78fb8'); }
  for (const z of [-1, 2]) { box(g, -2, -3, z, 1, 0, z, P.cloth[3], 1); box(g, -1, -2, z + (z < 0 ? -1 : 1), 0, -1, z + (z < 0 ? -1 : 1), P.lit, 1); }
  for (const s of [-3, 2]) box(g, s, 6, 0, s, 9, 0, P.silver[1], 2);
  return g;
}
const out = process.argv[2] ?? 'out'; fs.mkdirSync(out, { recursive: true });
for (const [n, g] of Object.entries({ altar: altar(), pew: pew(), candelabrum: candelabrum(1), candelabrum_off: candelabrum(0), mark: mark(), seal: seal(), window: window_(), gift: gift(), letter: letter() })) {
  const part = [{ name: 'body', bone: 'block', pivot: [0, 0, 0], g, quads: bake(g, { range: 9, power: .8 }) }], a = atlas(part, 256);
  fs.writeFileSync(`${out}/${n}.rgba`, a.base); fs.writeFileSync(`${out}/${n}_glow.rgba`, a.glow);
  fs.writeFileSync(`${out}/${n}.json`, JSON.stringify({ width: a.w, height: a.h, parts: part.map(d => ({ name: d.name, bone: d.bone, pivot: d.pivot, quads: d.quads.flatMap(q => [q.f, q.w, q.u, q.v, q.W, q.H, q.tx, q.ty, q.px.some(c => c.glowing) ? 1 : 0]) })) }));
  console.log(n, g.m.size, 'plôch', a.count, a.w + 'x' + a.h);
}
