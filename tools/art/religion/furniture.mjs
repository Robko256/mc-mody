// Zariadenie krypty: oltár, lavica, svietnik (horí / zhasnutý) a znak mory kriedou. 16 kociek na blok, predok hľadí do +z, y od podlahy.
// node furniture.mjs <výstup> [necro|judge|dimen|phantom]; potom install.py. S parametrom sú modely v podobe iného boha (bone.mjs, law.mjs, sky.mjs, mask.mjs) a dostanú jeho predponu.
import fs from 'fs';
import { G, bake, atlas, hsh } from '../elite/vox/vox.mjs';
import * as bone from './bone.mjs';
import * as court from './law.mjs';
import * as sky from './sky.mjs';
import * as masks from './mask.mjs';
/** Meno a vlastný modul boha; zakladateľ nemá nič a kreslí sa základ. */
const GOD = process.argv[3], OWN = { necro: bone, judge: court, dimen: sky, phantom: masks }[GOD];
/** Farba, ktorou svetlo modelu dopadá na jeho okolie. */
const GLOW = OWN ? { glow: OWN.GLOW, keep: GOD != 'necro' } : {};
const P = OWN ? OWN.PALETTE : { pale: ['#8f8490', '#b9adb6', '#d8ccd2', '#efe6e8'], stone: ['#0f0c14', '#1a1522', '#272032', '#3a3049'], wood: ['#1c1216', '#2b1b1e', '#3c2829', '#523a35'], cloth: ['#280c36', '#43174f', '#5f2369', '#86408e'], silver: ['#8a5f17', '#cf9c32', '#ffdf7a'], wax: ['#cdb9d8', '#ecdff0'], lit: '#b06bff', core: '#efdcff', warm: '#ffd9a0' };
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
/** Znak boha v rovine: mora, u ostatných to, čo kreslí ich modul. */
const moth = (g, cx, cy, s, set) => { if (OWN) return OWN.sign(g, cx, cy, s, set); for (let u = 1; u <= s; u++) for (let v = -s; v <= s; v++) { const k = wing(u, v, s); if (k) { set(cx + u, cy + v, k); set(cx - u, cy + v, k); } } for (let v = -Math.floor(s * .5); v <= Math.floor(s * .42); v++) set(cx, cy + v, 5); for (let i = 0; i < s * .3; i++) { set(cx + 1 + Math.floor(i * .55), cy + Math.floor(s * .42) + i, 1); set(cx - 1 - Math.floor(i * .55), cy + Math.floor(s * .42) + i, 1); } };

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
/** Skriňa archívu, dva bloky vysoká: zásuvky so štítkami a strieborným úchytom; plná svieti zo škár a z otvorenej zásuvky trčia listy. */
export function archive(on = 1) {
  const g = new G(), page = ['#cbb8d6', '#e3d6ea', '#f1e8f5'];
  box(g, -8, 0, -7, 7, 2, 4, stone); box(g, -8, 2, 5, 7, 2, 5, P.stone[3]);
  box(g, -8, 3, -7, 7, 29, 3, wood); for (const x of [-8, 7]) { box(g, x, 3, 4, x, 27, 4, (a, y) => y % 6 == 0 ? P.silver[1] : P.wood[3]); box(g, x, 26, 5, x, 27, 5, P.silver[2], 2); }
  box(g, -8, 28, 4, 7, 29, 5, (x) => P.wood[(x + 8) % 4 == 0 ? 3 : 2]); box(g, -8, 30, -7, 7, 30, 6, P.stone[3]); box(g, -7, 31, -6, 6, 31, 4, P.stone[1]);
  for (let r = 0; r < 6; r++) for (let c = 0; c < 2; c++) {
    const y = 4 + r * 4, x = c ? 1 : -6, open = on && (r == 3 && c == 1 || r == 1 && c == 0), d = open ? 8 : 4, lit = on && hsh(r, c, 5) > .35;
    if (open) { box(g, x, y, 4, x + 5, y + 2, d - 1, (a, b, z) => b == y ? P.wood[1] : a == x || a == x + 5 ? P.wood[2] : null); for (let z = 4; z < d - 1; z++) box(g, x + 1, y + 1, z, x + 4, y + 2 + (z & 1), z, z & 1 ? page[2] : page[0]); g.set(x + 2, y + 4, 5, P.lit, 1); }
    box(g, x, y, d, x + 5, y + 2, d, (a, b) => a == x || a == x + 5 || b == y + 2 ? P.wood[3] : P.wood[2]);
    box(g, x + 1, y + 1, d + 1, x + 2, y + 1, d + 1, page[1]); box(g, x + 4, y + 1, d + 1, x + 4, y + 1, d + 1, P.silver[2], 2);
    if (lit) box(g, x, y + 3, 4, x + 5, y + 3, 4, P.lit, 1); else box(g, x, y + 3, 4, x + 5, y + 3, 4, P.wood[0]);
  }
  for (let y = 4; y < 28; y++) g.set(0, y, 4, y % 4 ? P.wood[1] : P.silver[1]);
  moth(g, 0, OWN ? OWN.RAISE : 33, 6, (x, y, k) => { if (y > 30) for (const z of [4, 5]) g.set(x, y, z, k == 3 ? P.cloth[3] : k == 4 ? on ? P.core : P.silver[1] : k == 5 ? P.silver[2] : P.silver[1], k == 4 && on ? 1 : k == 3 ? 0 : 2); });
  return g;
}
/** Biskupov stôl, dva bloky široký: na doske je model mesta zo striebra, mory označujú domy, ktoré už patria kultu. */
export function desk() {
  const g = new G();
  for (const s of [1, -1]) { const a = s > 0 ? 8 : -15; box(g, a, 0, -6, a + 7, 1, 6, stone); box(g, a, 2, -5, a + 7, 12, 5, wood); for (let y = 3; y <= 10; y += 4) { box(g, a + 1, y, 6, a + 6, y + 2, 6, (x, yy) => x == a + 1 || x == a + 6 || yy == y + 2 ? P.wood[3] : P.wood[2]); box(g, a + 3, y + 1, 7, a + 4, y + 1, 7, P.silver[2], 2); } for (const x of [a, a + 7]) for (const z of [-5, 5]) box(g, x, 2, z, x, 12, z, P.silver[1], 2); }
  box(g, -7, 3, -5, 7, 12, -4, (x, y) => (x + 40) % 5 == 0 ? P.wood[0] : wood(x, y, 0)); moth(g, 0, 7, 6, (x, y, k) => { if (y > 2 && y < 13) g.set(x, y, -6, k == 3 ? P.cloth[3] : P.silver[2], k == 3 ? 0 : 2); });
  box(g, -17, 13, -8, 17, 14, 8, (x, y, z) => Math.abs(x) > 15 || Math.abs(z) > 6 ? P.wood[3] : P.cloth[(x + z & 3) ? 1 : 2]); box(g, -17, 13, -8, 17, 13, 8, (x, y, z) => Math.abs(x) == 17 || Math.abs(z) == 8 ? P.silver[1] : P.wood[1]);
  // Mesto: námestie, ulice, domy so sedlovou strechou a veža.
  box(g, -13, 15, -6, 3, 15, 5, (x, y, z) => x == -13 || x == 3 || z == -6 || z == 5 ? P.silver[1] : Math.abs(x + 5) < 1 || z == 0 ? P.pale[1] : P.stone[2]);
  const house = (x, z, w, h, own) => { box(g, x, 16, z, x + w, 15 + h, z + 2, (a, y) => own && y == 16 && a == x + 1 ? P.core : P.pale[y & 1 ? 1 : 2], 0); box(g, x, 16 + h, z, x + w, 16 + h, z + 2, P.cloth[2]); box(g, x, 17 + h, z + 1, x + w, 17 + h, z + 1, P.cloth[3]); if (own) { g.set(x + 1, 19 + h, z + 1, P.core, 1); for (const s of [0, 2]) { g.set(x + s, 20 + h, z + 1, P.lit, 1); g.set(x + s, 19 + h, z + 1, P.lit, 1); } } };
  house(-12, -5, 2, 2, 1); house(-9, -5, 2, 3, 0); house(-3, -5, 3, 2, 0); house(-12, 2, 3, 2, 0); house(-3, 2, 2, 3, 1); house(0, -5, 1, 4, 0); house(-8, 2, 1, 2, 0);
  box(g, 0, 16, 2, 1, 22, 3, (x, y) => P.pale[y % 3 == 0 ? 1 : 2]); g.set(0, 23, 2, P.silver[2], 2); g.set(1, 23, 3, P.silver[2], 2); g.set(0, 24, 2, P.lit, 1);
  // Otvorená kniha, brko v kalamári a dve sviečky.
  for (const s of [0, 1]) box(g, 6 + s * 4, 15, 0, 9 + s * 4, 15 + (s ? 1 : 1), 5, (x, y, z) => y == 15 ? P.cloth[3] : z % 2 ? '#a48fb6' : '#f1e8f5'); 
  box(g, 6, 15, -5, 8, 17, -3, P.stone[3]); g.set(7, 18, -4, P.stone[0]); for (let i = 0; i < 7; i++) g.set(7 + (i >> 1), 18 + i, -4, i > 2 ? '#efe6e8' : P.silver[1]); g.set(9, 23, -4, '#d8ccd2'); g.set(11, 23, -4, '#d8ccd2');
  candle(g, 13, 15, -5, 7); candle(g, 11, 15, -6, 4);
  return g;
}
/** Pápežov úrad, tri bloky široký: stôl so zlatými nohami, za ním mapa ľudí so špendlíkmi a niťami, listy s pečaťami, mory na bidielku a pávový vejár. */
export function office() {
  const g = new G(), gold = P.silver, page = ['#c9b48a', '#e8d9b0', '#f6ecd0'], blue = ['#1c2a6b', '#2b47a8', '#4f79e0'];
  for (const x of [-22, -7, 6, 21]) for (const z of [-2, 7]) { box(g, x, 0, z, x + 1, 1, z + 1, gold[1], 2); box(g, x, 2, z, x + 1, 11, z + 1, (a, y) => y % 4 == 2 ? gold[2] : P.wood[2]); }
  box(g, -22, 9, -2, 22, 11, -1, (x, y) => y == 10 && (x + 44) % 6 < 3 ? gold[1] : P.wood[1]);
  box(g, -23, 12, -3, 23, 13, 9, (x, y, z) => Math.abs(x) == 23 || z == 9 || z == -3 ? gold[y == 13 ? 2 : 1] : wood(x, y, z));
  box(g, -10, 14, -1, 10, 14, 8, (x, y, z) => Math.abs(x) == 10 || z == 8 ? gold[1] : P.cloth[(x + z & 3) ? 1 : 2]);
  // Mapa na stene za stolom: pergamen v zlatom ráme, cesty, rieka, ľudia ako špendlíky a nite medzi nimi.
  for (const x of [-18, 17]) box(g, x, 0, -7, x + 1, 33, -6, (a, y) => y % 7 == 0 ? gold[1] : P.wood[1]);
  box(g, -20, 17, -6, 20, 37, -5, (x, y) => Math.abs(x) > 18 || y < 19 || y > 35 ? gold[(x + y & 1) ? 1 : 2] : page[hsh(x >> 2, y >> 2, 1) > .5 ? 1 : 2]);
  for (let x = -18; x <= 18; x++) { g.set(x, 24 + Math.round(2.4 * Math.sin(x * .22)), -4, blue[2]); if (x % 2) g.set(x, 30 - (Math.abs(x) >> 3), -4, page[0]); }
  const pins = [[-14, 31, 0], [-8, 27, 0], [-1, 32, 1], [6, 28, 0], [13, 32, 0], [10, 22, 0], [-12, 21, 0], [1, 22, 0]];
  for (const [x, y] of pins) for (let t = 0; t <= 1; t += .05) g.set(Math.round(x + (-1 - x) * t), Math.round(y + (32 - y) * t), -4, P.cloth[3]);
  for (const [x, y, k] of pins) { box(g, x - 1, y - 1, -4, x, y, -3, k ? gold[2] : P.cloth[2], k ? 2 : 0); g.set(x, y, -2, k ? P.core : P.lit, 1); }
  moth(g, 0, 37, 6, (x, y, k) => { if (y > 34) for (const z of [-6, -5]) g.set(x, y, z, k == 3 ? P.cloth[3] : k == 4 ? P.core : gold[2], k == 4 ? 1 : k == 3 ? 0 : 2); });
  // Listy s pečaťami, kalamár s brkom a sviečky.
  for (const [x, z, n] of [[-9, 1, 3], [-4, 4, 1], [3, 0, 2]]) for (let i = 0; i < n; i++) { box(g, x + (i & 1), 15 + i, z, x + 5 + (i & 1), 15 + i, z + 3, page[i & 1 ? 1 : 2]); if (i == n - 1) box(g, x + 2, 16 + i, z + 1, x + 3, 16 + i, z + 2, P.cloth[3], 1); }
  box(g, 8, 14, 3, 10, 16, 5, P.stone[3]); for (let i = 0; i < 8; i++) g.set(9 + (i >> 2), 17 + i, 4, i > 2 ? '#f1e8f5' : gold[1]);
  candle(g, -21, 14, 0, 7); candle(g, -18, 14, 3, 4);
  // Bidielko s dvoma morami, ktoré nesú listy.
  box(g, -15, 14, 5, -14, 24, 5, gold[1], 2); box(g, -19, 24, 5, -10, 24, 5, gold[2], 2);
  for (const x of [-18, -11]) { box(g, x, 25, 5, x, 27, 5, P.stone[1]); for (const s of [-1, 1]) for (let u = 1; u <= 3; u++) box(g, x + s * u, 26, 4, x + s * u, 29 - (u >> 1), 4, u == 3 ? P.pale[2] : P.cloth[3]); box(g, x - 1, 23, 6, x + 1, 23, 6, page[2]); g.set(x, 23, 7, P.lit, 1); }
  // Pávový vejár: zlatá palica, lúče a kráľovsky modré oká.
  box(g, 17, 14, 2, 19, 15, 4, gold[1], 2); box(g, 18, 16, 3, 18, 21, 3, gold[2], 2);
  for (let i = -4; i <= 4; i++) {
    const a = i * .3, ex = Math.round(18 + Math.sin(a) * 12), ey = Math.round(21 + Math.cos(a) * 12), z = i & 1 ? 2 : 3;
    for (let t = 0; t < 1; t += .07) { const x = Math.round(18 + (ex - 18) * t), y = Math.round(21 + (ey - 21) * t); g.set(x, y, z, t > .55 ? blue[1] : gold[1], t > .55 ? 0 : 2); if (t > .55) { g.set(x + 1, y, z, blue[0]); g.set(x - 1, y, z, blue[0]); } }
    for (let u = -2; u <= 2; u++) for (let v = -2; v <= 2; v++) { const r = u * u + v * v; if (r < 7) g.set(ex + u, ey + v, z + 1, r == 0 ? '#0a1030' : r < 2 ? blue[2] : r < 5 ? gold[2] : blue[1], r == 0 ? 0 : r < 5 && r >= 2 ? 2 : 0); }
  }
  return g;
}
/** Záves cez tajný prechod, dva bloky vysoký: hlboké záhyby, strieborná tyč s krúžkami, dole lem; vyšitú moru zbadá len ten, kto sa pozerá. */
export function curtain() {
  const g = new G(), fold = x => [0, 1, 2, 2, 1, 0, 0, 1][(x + 16) % 8];
  for (let x = -8; x <= 7; x++) for (let y = 0; y <= 28; y++) { const f = fold(x), z = f - 1 + (y < 8 && (x + 16) % 8 == 3 ? 1 : 0); for (const q of [z, z - 1]) g.set(x, y, q, y == 1 || y == 3 ? P.silver[1] : P.cloth[Math.min(3, f + (hsh(x, y >> 2, 1) > .8 ? 1 : 0))], y == 1 || y == 3 ? 2 : 0); }
  moth(g, 0, 15, 6, (x, y, k) => { if (x > -8 && x < 8) { const z = fold(x); if (k != 3) g.set(x, y, z, k == 5 ? P.cloth[0] : '#a35cc0'); } });
  box(g, -8, 29, -1, 7, 30, 0, (x) => P.silver[(x + 8) % 4 == 0 ? 2 : 0], 2); for (let x = -7; x <= 7; x += 4) { box(g, x, 28, -2, x, 31, -2, P.silver[2], 2); box(g, x, 28, 1, x, 31, 1, P.silver[2], 2); g.set(x, 31, -1, P.silver[2], 2); g.set(x, 31, 0, P.silver[2], 2); }
  return g;
}
/** Pult s tovarom: stupňovitý stojan so sviečkami všetkých veľkostí, navrchu na niti schnú čerstvo namočené. */
export function display() {
  const g = new G(), oak = ['#3b2418', '#56361f', '#74492a', '#93643c'], w = (x, y, z) => oak[Math.min(3, (hsh(x >> 2, y >> 1, z) * 2.4 + hsh(x, y, z) * 1.2) | 0)], wax = ['#f3e4c6', '#e9c9a0', '#c98fa8', '#8f5bb5', '#efe9f2'];
  const plain = (x, y, z, h, c, big) => { const b = big ? 2 : 1; box(g, x, y, z, x + b, y + h - 1, z + b, (a, yy) => yy == y + h - 1 ? wax[4] : wax[c]); g.set(x, y + h, z, '#2a2024'); };
  for (let i = 0; i < 3; i++) { const y = 4 + i * 5, z = 5 - i * 5; box(g, -8, y, z - 4, 7, y, z, w); box(g, -8, y - 2, z, 7, y, z, (x, yy) => yy == y ? oak[3] : (x + 8) % 5 == 0 ? oak[0] : oak[2]); }
  for (const x of [-8, 7]) { box(g, x, 0, -8, x, 29, -7, oak[1]); box(g, x, 0, 4, x, 3, 5, oak[1]); box(g, x, 0, -1, x, 8, 0, oak[1]); for (let i = 0; i < 12; i++) g.set(x, 2 + i, 4 - i, oak[2]); }
  for (const [x, h, c, b] of [[-7, 4, 0, 1], [-3, 3, 2, 1], [1, 5, 0, 1], [5, 3, 3, 0]]) plain(x, 5, 2, h, c, b);
  for (const [x, h, c, b] of [[-7, 6, 3, 0], [-4, 7, 0, 0], [-1, 5, 1, 1], [3, 7, 2, 0], [6, 6, 0, 0]]) plain(x > 5 ? 5 : x, 10, -3, h, c, b);
  for (const [x, h, c, b] of [[-7, 8, 1, 1], [-3, 6, 4, 1], [1, 9, 3, 1]]) plain(x, 15, -8, h, c, b); candle(g, 5, 15, -8, 5);
  box(g, -8, 29, -8, 7, 29, -7, oak[3]); for (const [x, h, c] of [[-6, 6, 0], [-3, 7, 0], [0, 6, 2], [3, 7, 3]]) { box(g, x, 28 - h, -7, x, 27, -7, wax[c]); g.set(x, 28, -7, '#d8ccd2'); g.set(x, 27 - h, -7, wax[c]); }
  return g;
}
/** Vývesný štít obchodu: kovaná konzola so špirálou a na reťazi veľká sviečka v ráme. */
export function shopsign() {
  const g = new G(), iron = ['#1b1a20', '#2d2b35', '#45424f'], v = (x, y) => iron[(hsh(x, y, 2) * 3) | 0];
  box(g, -1, 8, -8, 0, 22, -8, iron[1]); box(g, -1, 20, -7, 0, 20, 14, (x, y, z) => iron[z % 5 == 0 ? 2 : 1]);
  for (let i = 0; i <= 14; i++) { const a = i / 14 * Math.PI / 2; box(g, -1, 9 + Math.round(Math.sin(a) * 10), -7 + Math.round((1 - Math.cos(a)) * 12), 0, 9 + Math.round(Math.sin(a) * 10), -7 + Math.round((1 - Math.cos(a)) * 12), v(i, 1)); }
  for (const [y, z] of [[21, 14], [22, 14], [23, 13], [23, 12], [22, 11], [21, 11]]) box(g, -1, y, z, 0, y, z, iron[2]);
  for (const z of [-1, 9]) for (let y = 17; y < 20; y++) g.set(y & 1 ? -1 : 0, y, z, iron[2]);
  // Štít hľadí na obe strany ulice (os x).
  for (let z = -4; z <= 12; z++) for (let y = -1; y <= 16; y++) { const d = Math.max(Math.abs(z - 4) - 5, 0) + Math.max(Math.abs(y - 7.5) - 5.5, 0); if (d > 4) continue; const edge = Math.abs(z - 4) == 8 || y == -1 || y == 16 || d > 3; box(g, edge ? -2 : -1, y, z, edge ? 1 : 0, y, z, edge ? '#8d8496' : P.cloth[(y + z & 3) ? 0 : 1], edge ? 2 : 0); }
  for (const x of [-2, 1]) { box(g, x, 2, 3, x, 8, 5, (a, y) => y == 8 ? '#efe9f2' : '#f3e4c6'); g.set(x, 7, 6, '#f3e4c6'); g.set(x, 6, 6, '#e9c9a0'); box(g, x, 1, 1, x, 1, 7, '#8d8496', 2); g.set(x, 2, 1, '#8d8496', 2); g.set(x, 2, 7, '#8d8496', 2); for (const [y, z, c] of [[9, 4, P.warm], [10, 4, P.warm], [11, 4, P.warm], [12, 4, '#ffb45c'], [10, 3, '#ffb45c'], [10, 5, '#ffb45c'], [13, 4, '#ffb45c'], [9, 3, '#ffb45c'], [9, 5, '#ffb45c'], [11, 3, '#ffb45c'], [11, 5, '#ffb45c'], [12, 3, null], [8, 4, P.warm]]) c && g.set(x, y, z, c, 1); }
  return g;
}
/** Podstavec moci: osemboký stĺp s vankúšom; {@code what} položí naň znak. Zhasnutý je zo striebra a bez svetla. */
function emblem(on, what) {
  const g = new G(), oct = (y, r, col, o) => { for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) if (Math.abs(x) + Math.abs(z) <= r * 1.5) g.set(x, y, z, typeof col == 'function' ? col(x, y, z) : col, o); };
  for (const [y, r] of [[0, 7], [1, 7], [2, 6]]) oct(y, r, (x, yy, z) => yy == 1 ? P.stone[3] : stone(x, yy, z));
  for (let y = 3; y <= 11; y++) oct(y, 4, stone); for (const [a, b] of [[4, 2], [4, -2], [-4, 2], [-4, -2], [2, 4], [-2, 4], [2, -4], [-2, -4]]) box(g, a, 3, b, a, 11, b, (x, y) => P.silver[y % 4 == 3 ? 2 : 1], 2);
  oct(12, 6, P.stone[2]); oct(13, 7, (x, y, z) => Math.abs(x) + Math.abs(z) >= 9 || Math.max(Math.abs(x), Math.abs(z)) == 7 ? P.silver[2] : P.stone[3], 2); oct(14, 5, (x, y, z) => P.cloth[(x + z) & 3 ? 2 : 3]); oct(15, 4, (x, y, z) => P.cloth[(x * z) % 3 ? 2 : 1]);
  for (const [x, z] of [[5, 5], [-5, 5], [5, -5], [-5, -5]]) { box(g, x, 13, z, x, 14, z, P.silver[2], 2); g.set(x, 15, z, on ? P.lit : P.silver[0], on); if (on) g.set(x, 16, z, P.core, 1); }
  for (const f of [1, -1]) moth(g, 0, 7, 4, (x, y, k) => { if (y > 2 && y < 12) g.set(x, y, 5 * f, k == 3 ? P.cloth[3] : k == 4 && on ? P.core : on && k != 5 ? P.lit : P.silver[2], k == 3 ? 0 : on && k != 5 ? 1 : 2); });
  what(g, on); return g;
}
const gold = ['#7d5a1e', '#b5872f', '#e0b64c', '#f6dc8a'];
/** Peniaze: stĺpce mincí rôznej výšky a na vrchole jedna postavená. */
const money = (g, on) => {
  const coin = (x, z, h) => { for (let i = 0; i < h; i++) for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) if (a * a + b * b < 7) { const dx = i % 3 == 1 ? 1 : 0; g.set(x + a + (i % 4 == 2 ? dx : 0), 16 + i, z + b, (a * a + b * b > 3 ? gold[i & 1 ? 1 : 2] : gold[i == h - 1 ? 3 : 1]), 2); } };
  coin(-2, -2, 9); coin(3, -2, 5); coin(-2, 3, 4); coin(3, 3, 2);
  for (let x = -3; x <= 3; x++) for (let y = -3; y <= 3; y++) { const r = x * x + y * y; if (r < 13) for (const z of [-2, -1]) g.set(x - 2, 28 + y, z, r > 6 ? gold[3] : r < 2 && on ? P.core : gold[1], r < 2 && on ? 1 : 2); }
};
/** Politika: volebná urna so vhodeným lístkom a korunou navrchu. */
const politics = (g, on) => {
  box(g, -4, 16, -3, 4, 23, 3, wood); for (const x of [-4, 4]) for (const z of [-3, 3]) box(g, x, 16, z, x, 23, z, P.silver[1], 2); box(g, -5, 24, -4, 5, 24, 4, P.silver[2], 2); box(g, -2, 24, 0, 2, 24, 0, '#0c0a10');
  box(g, -2, 25, 0, 2, 28, 0, (x, y) => y == 26 && x > -2 && x < 2 ? P.cloth[3] : '#f1e8f5'); moth(g, 0, 19, 3, (x, y, k) => { if (y > 16 && y < 24) g.set(x, y, 4, k == 3 ? P.cloth[3] : on ? P.lit : P.silver[2], k == 3 ? 0 : on ? 1 : 2); });
  for (const f of [-1]) for (let x = -3; x <= 3; x++) for (const z of [-3, -2]) { g.set(x, 25, z, gold[2], 2); if (x % 3 == 0) { g.set(x, 26, z, gold[2], 2); g.set(x, 27, -3, x ? gold[3] : on ? P.core : gold[3], x || !on ? 2 : 1); } }
};
/** Zákon: strieborné váhy, na jednej miske mora, na druhej kameň; misky visia na retiazkach. */
const law = (g, on) => {
  box(g, -2, 16, -2, 2, 16, 2, P.silver[1], 2); for (let y = 17; y <= 30; y++) box(g, 0, y, 0, y % 5 == 0 ? 1 : 0, y, 0, P.silver[2], 2); box(g, -1, 31, -1, 1, 32, 1, on ? P.core : P.silver[2], on ? 1 : 2);
  for (let x = -7; x <= 7; x++) g.set(x, 29 + Math.round(x / 5), 0, P.silver[x & 1 ? 1 : 2], 2);
  for (const s of [1, -1]) { const y0 = 21 + s; for (let y = y0 + 1; y < 29 + s; y++) if (y & 1) { g.set(6 * s - 1, y, 0, P.silver[1], 2); g.set(6 * s + 1, y, 0, P.silver[1], 2); } else g.set(6 * s, y, 0, P.silver[2], 2); for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) if (a * a + b * b < 7) g.set(6 * s + a, y0, b, P.silver[a * a + b * b > 3 ? 2 : 0], 2); }
  for (const [x, y] of [[-1, 0], [1, 0], [0, 0], [-1, 1], [1, 1]]) g.set(-6 + x, 21 + y, 0, on ? P.lit : P.cloth[3], on); box(g, 5, 23, -1, 7, 24, 1, (x, y, z) => pick(P.stone, x, y, z));
};
/** Noviny: stoh výtlačkov previazaný špagátom, navrchu brko v kalamári a svietiaca pečať. */
const press = (g, on) => {
  const page = ['#b9a9cf', '#ded2ea', '#f1e8f5'];
  for (let i = 0; i < 9; i++) { const dx = [0, 0, 1, 0, -1, 0, 0, 1, 0][i]; box(g, -5 + dx, 16 + i, -3, 4 + dx, 16 + i, 3, (x, y, z) => i == 8 ? (z == -3 ? P.stone[1] : z == -2 ? page[2] : z & 1 ? (x + z) % 5 ? '#8a7a9c' : page[2] : page[2]) : page[(i + (x == -5 ? 1 : 0)) % 3]); }
  box(g, 0, 16, 4, 0, 24, 4, P.cloth[3]); box(g, 0, 16, -4, 0, 24, -4, P.cloth[3]); box(g, 0, 25, -3, 0, 25, 3, P.cloth[3]);
  box(g, 2, 25, -2, 4, 27, 0, P.stone[3]); g.set(3, 28, -1, P.stone[0]); for (let i = 0; i < 8; i++) { g.set(3 + (i >> 1), 28 + i, -1, i > 1 ? '#efe6e8' : P.silver[1]); if (i > 2 && i < 7) g.set(4 + (i >> 1), 28 + i, -1, P.cloth[3]); }
  for (let x = -4; x <= -2; x++) for (let z = 0; z <= 2; z++) g.set(x, 25, z, on ? (x == -3 && z == 1 ? P.core : P.lit) : P.cloth[2], on);
};
/** Okrúhly stôl siene zasadnutí, tri bloky široký: v doske mapa štátu z purpuru, sedem svetiel je sedem bohov, uprostred plameň. */
export function council() {
  const g = new G(), R = 22;
  for (const [y, r] of [[0, 11], [1, 11], [2, 9]]) disc(g, 0, y, 0, r, (x, yy, z) => yy == 1 ? P.stone[3] : stone(x, yy, z)); for (let y = 3; y < 11; y++) disc(g, 0, y, 0, 7, (x, yy, z) => (Math.floor((Math.atan2(z, x) + 4) * 5) & 1) ? P.stone[1] : stone(x, yy, z));
  for (let i = 0; i < 7; i++) { const a = i * 2 * Math.PI / 7; for (let k = 8; k < 19; k++) { const x = Math.round(Math.sin(a) * k), z = Math.round(-Math.cos(a) * k); box(g, x, 10 - Math.round(Math.pow(1 - (k - 8) / 11, 2) * 7), z, x + 1, 11, z + 1, P.silver[k & 1], 2); } }
  disc(g, 0, 12, 0, R - 1, stone); disc(g, 0, 13, 0, R, (x, y, z) => x * x + z * z > (R - 1.4) ** 2 ? P.silver[2] : P.stone[2], 2);
  const land = (x, z) => Math.hypot(x, z) < 11.5 + 3 * Math.sin(Math.atan2(z, x) * 3 + 1) + 1.5 * Math.sin(Math.atan2(z, x) * 7);
  disc(g, 0, 14, 0, R - 2, (x, y, z) => { const d = Math.hypot(x, z); if (d > R - 4) return P.wood[(x + z) & 3 ? 2 : 3]; if (d > R - 5) return P.silver[1]; if (!land(x, z)) return P.stone[(x + z) & 1 ? 0 : 1]; const edge = !land(x + 1, z) || !land(x - 1, z) || !land(x, z + 1) || !land(x, z - 1); return edge ? P.silver[2] : (x * 3 + z * 5) % 17 == 0 ? P.pale[2] : P.cloth[1 + (hsh(x >> 2, 0, z >> 2) * 2.6 | 0)]; });
  for (let i = 0; i < 7; i++) { const a = i * 2 * Math.PI / 7, x = Math.round(Math.sin(a) * 9.5), z = Math.round(-Math.cos(a) * 9.5); for (let k = 3; k < 9; k++) g.set(Math.round(Math.sin(a) * k), 15, Math.round(-Math.cos(a) * k), P.lit, 1); box(g, x, 15, z, x, 16, z, P.silver[2], 2); g.set(x, 17, z, P.core, 1); g.set(x + 1, 17, z, P.lit, 1); g.set(x - 1, 17, z, P.lit, 1); g.set(x, 18, z, P.lit, 1); }
  for (const [y, r] of [[15, 3], [16, 2], [17, 1], [18, 1], [19, 3], [20, 4]]) disc(g, 0, y, 0, r, (x, yy, z) => P.silver[(x + z) & 1 ? 1 : 2], 2); disc(g, 0, 20, 0, 3, P.lit, 1); for (const [x, y, z] of [[0, 21, 0], [1, 21, 0], [0, 21, 1], [-1, 22, 0], [0, 22, 0], [0, 23, 1], [0, 24, 0], [1, 25, 0], [0, 27, 0]]) g.set(x, y, z, y > 23 ? P.lit : P.core, 1);
  for (const [x, z, t] of [[14, 9, 0], [-15, 8, 1], [6, -16, 1], [-12, -12, 0]]) box(g, x - 2, 15, z - 2, x + 2, 15, z + 1, (a, b, c) => a == x - 2 || a == x + 2 ? '#cbb8d6' : c == z + (t ? 0 : -1) ? '#8a7a9c' : '#f1e8f5');
  return g;
}
/** Kreslo siene zasadnutí: vysoké operadlo s krídlami mory, purpurový zamat a strieborné kovanie. */
export function chair() {
  const g = new G();
  for (const x of [-6, 5]) for (const z of [-6, 5]) box(g, x, 0, z, x + 1, 7, z + 1, (a, y) => y < 2 ? P.silver[1] : P.wood[y & 1 ? 1 : 2]);
  box(g, -6, 6, -5, 6, 7, 6, wood); box(g, -5, 8, -4, 5, 8, 5, (x, y, z) => P.cloth[(x + z) & 3 ? 2 : 3]); box(g, -4, 9, -3, 4, 9, 4, (x, y, z) => P.cloth[(x * z) % 4 ? 2 : 1]);
  box(g, -6, 8, -7, 6, 26, -6, (x, y) => Math.abs(x) == 6 ? P.wood[3] : wood(x, y, 0)); box(g, -4, 11, -5, 4, 24, -5, (x, y) => (x + y) % 6 == 0 && (x - y) % 6 == 0 ? P.silver[2] : P.cloth[(x + y) % 6 == 0 || (x - y + 60) % 6 == 0 ? 1 : 2]);
  for (const s of [1, -1]) { box(g, s * 6, 13, -5, s * 6, 14, 5, wood); box(g, s * 6, 8, 5, s * 6, 14, 5, P.wood[3]); g.set(s * 6, 15, 5, P.silver[2], 2); box(g, s * 6, 27, -7, s * 6, 28, -6, P.silver[2], 2); }
  for (const z of [-7, -6, -5]) moth(g, 0, 28, 6, (x, y, k) => { if (y > 24) g.set(x, y, z, k == 3 ? P.cloth[3] : k == 4 ? P.lit : P.silver[2], k == 3 ? 0 : k == 4 ? 1 : 2); });
  return g;
}
const out = process.argv[2] ?? 'out'; fs.mkdirSync(out, { recursive: true });
const own = OWN ? OWN.pieces({ P, G, box, disc, candle, stone, wood, hsh, base: { altar, pew, candelabrum, shopsign } }) : { altar, pew, candelabrum, window: window_, display, shopsign };
const ALL = { altar: own.altar(), pew: own.pew(), candelabrum: own.candelabrum(1), candelabrum_off: own.candelabrum(0), mark: mark(), seal: seal(), window: own.window(), gift: gift(), letter: letter(), archive: archive(1), archive_off: archive(0), desk: desk(), curtain: curtain(), display: own.display(), shopsign: own.shopsign(), power_money: emblem(1, money), power_money_off: emblem(0, money), power_politics: emblem(1, politics), power_politics_off: emblem(0, politics), power_law: emblem(1, law), power_law_off: emblem(0, law), power_press: emblem(1, press), power_press_off: emblem(0, press), council: council(), chair: chair() };
if (!OWN) ALL.office = office();
if (OWN) ALL.throne = own.throne();
if (own.soul) ALL.soul = own.soul();
own.faces?.forEach((f, i) => { ALL['face_' + i] = f(); });
for (const [name, g] of Object.entries(ALL)) {
  const n = OWN ? GOD + '_' + name : name; if (OWN) for (const c of g.m.values()) c.c = OWN.hue(c.c);
  const part = [{ name: 'body', bone: 'block', pivot: [0, 0, 0], g, quads: bake(g, { range: 9, power: .8, ...GLOW }) }], a = atlas(part, 256);
  fs.writeFileSync(`${out}/${n}.rgba`, a.base); fs.writeFileSync(`${out}/${n}_glow.rgba`, a.glow);
  fs.writeFileSync(`${out}/${n}.json`, JSON.stringify({ width: a.w, height: a.h, parts: part.map(d => ({ name: d.name, bone: d.bone, pivot: d.pivot, quads: d.quads.flatMap(q => [q.f, q.w, q.u, q.v, q.W, q.H, q.tx, q.ty, q.px.some(c => c.glowing) ? 1 : 0]) })) }));
  console.log(n, g.m.size, 'plôch', a.count, a.w + 'x' + a.h);
}
/** Posol z viacerých častí (telo, hlava, krídla). */
function courier(name, parts) {
  for (const p of parts) { for (const c of p.g.m.values()) c.c = OWN.hue(c.c); p.quads = bake(p.g, { range: 5, power: .5, ...GLOW }); }
  const a = atlas(parts, 128); fs.writeFileSync(`${out}/${name}.rgba`, a.base); fs.writeFileSync(`${out}/${name}_glow.rgba`, a.glow);
  fs.writeFileSync(`${out}/${name}.json`, JSON.stringify({ width: a.w, height: a.h, size: 2, parts: parts.map(d => ({ name: d.name, bone: d.bone, pivot: d.pivot, quads: d.quads.flatMap(q => [q.f, q.w, q.u, q.v, q.W, q.H, q.tx, q.ty, q.px.some(c => c.glowing) ? 1 : 0]) })) }));
}
if (GOD == 'necro') { // Havran s listom: telo z agentov Elity, karmínové svetlo a na prsiach lebka namiesto motýľa.
  const { raven } = await import('../elite/vox/forms.mjs'), parts = raven();
  const b = parts[0].g; for (const [k, c] of [...b.m]) if (c.z == 10 && c.o == 1) b.m.delete(k);
  bone.skull(b, 0, 14, 4, (x, y, k) => { for (const z of [8, 9]) b.set(x, y, z, k == 5 ? P.pale[3] : k == 4 ? P.lit : P.stone[0], k == 4 ? 1 : 0); });
  courier('necro_raven', parts);
}
if (GOD == 'judge') courier('judge_owl', court.owl(P, G));
if (GOD == 'dimen') courier('dimen_swallow', sky.swallow(P, G));
if (GOD == 'phantom') courier('phantom_magpie', masks.magpie(P, G));
