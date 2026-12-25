// Chov v skleníku: kvitnúca vetva s veľkým listom a na nej tri štádiá. 26 kociek = 1 blok, stred záhona je [0, 0, 0].
import { G, hsh, mix } from './vox.mjs';
const BARK = ['#2a1a26', '#3d2838', '#543a4c'], LEAF = ['#1f4030', '#2f5e42', '#478058', '#74a878'], C = {
  moth: { d: '#2a0a6a', m: '#7a24f0', l: '#b27cff', g: '#e2c4ff', s: '#4a1f96' }, butterfly: { d: '#7a0448', m: '#f0249c', l: '#ff86cc', g: '#ffd6f0', s: '#a81468' } };
const part = (name, bone, pivot, g) => ({ name, bone, pivot, g });
/** List v rovine: od stopky a smerom dir, dĺžka n, prehnutý nadol. */
function leaf(g, a, dir, n, w, drop) {
  const px = -dir[1], pz = dir[0];
  for (let i = 0; i <= n * 2; i++) { const t = i / (n * 2), h = w * Math.sin(Math.PI * Math.min(1, t * 1.05) ** .7) + .4; for (let q = -h; q <= h; q += .5) { const y = a[1] + Math.sin(t * Math.PI * .6) * 2 - drop * t * t + Math.abs(q) * .16; g.set(a[0] + dir[0] * t * n + px * q, y, a[2] + dir[1] * t * n + pz * q, Math.abs(q) < .5 ? LEAF[3] : Math.abs(q) > h - .8 ? LEAF[0] : LEAF[1 + (((i >> 2) + Math.round(Math.abs(q))) % 2)]); } }
}
function ball(g, c, r, f) { for (let x = Math.floor(c[0] - r[0]); x <= c[0] + r[0]; x++) for (let y = Math.floor(c[1] - r[1]); y <= c[1] + r[1]; y++) for (let z = Math.floor(c[2] - r[2]); z <= c[2] + r[2]; z++) { const d = Math.hypot((x - c[0]) / r[0], (y - c[1]) / r[1], (z - c[2]) / r[2]); if (d <= 1) { const v = f(x, y, z, d); if (v) Array.isArray(v) ? g.set(x, y, z, ...v) : g.set(x, y, z, v); } } }
export function brood_branch() {
  const g = new G(), bark = (x, y, z) => BARK[Math.floor(hsh(x, y >> 1, z) * 3)];
  const spine = [[0, 0, 0], [1, 8, 0], [-1, 16, 1], [0, 23, 0], [-5, 31, -1], [-6, 40, -2], [-1, 46, -2], [5, 45, -1], [8, 41, 0]];
  for (let i = 0; i < spine.length - 1; i++) { const a = spine[i], b = spine[i + 1], n = 24, r = Math.max(.7, 2.2 - i * .24); for (let k = 0; k <= n; k++) { const p = a.map((v, q) => v + (b[q] - v) * k / n); ball(g, p, [r, r, r], bark); } }
  for (const a of [.4, 2.3, 4.3]) g.line([[0, 2, 0], [Math.cos(a) * 6, 0, Math.sin(a) * 6]], BARK[1], 0, 1);
  // Veľký list je stôl chovu, dva menšie a púčiky dávajú vetve siluetu
  leaf(g, [-2, 24, -12], [0, 1], 26, 8, 2); leaf(g, [-6, 34, -1], [-.94, .34], 13, 3.6, 5); leaf(g, [-4, 44, -2], [-.5, -.86], 12, 3.2, 5); leaf(g, [1, 12, 0], [.85, .5], 12, 3.2, 4);
  for (const [x, y, z, r] of [[-13, 33, 4, 2.2], [-7, 47, -4, 2.4], [2, 48, -2, 1.8]]) ball(g, [x, y, z], [r, r, r], (a, b, c, d) => b > y + r * .45 ? ['#ffe6fb', 1] : (a + c) % 2 ? '#c9a2ec' : '#a678d8');
  return [part('branch', 'body', [0, 0, 0], g)];
}
const egg = k => () => { const p = C[k], g = new G(); [[0, 0, 3.2], [5, 2, 2.6], [-5, 1, 2.7], [1, 6, 2.5], [-3, -5, 2.6], [4, -4, 2.3], [-1, 10, 1.9]].forEach(([x, z, r], i) => ball(g, [x, 27.5 + r * 1.1, z], [r, r * 1.35, r], (a, b, c, d) => { const h = (b - 27.5) / (r * 2.6); return h > .82 ? [p.g, 1] : (a + c + i) % 3 == 0 && h > .25 ? [p.l, 1] : mix(p.d, p.l, Math.min(1, h * 1.1)); })); return [part('egg', 'body', [0, 0, 0], g)]; };
const larva = k => () => {
  const p = C[k], out = [];
  // Deväť článkov v oblúku, hlava hore; každý druhý svetlý pás, na chrbte svietiace tŕne
  const g = new G(), at = i => { const t = i / 8; return [Math.sin(t * 5) * 1.6, 30.5 + (t > .62 ? (t - .62) * 24 : 0), -11 + t * 20 - (t > .62 ? (t - .62) * 7 : 0)]; };
  for (let i = 0; i < 9; i++) { const c = at(i), r = i == 8 ? 3.5 : 2.4 + Math.sin(Math.PI * (i + 1) / 10) * 1.3; ball(g, c, [r, r, r * .85], (x, y, z) => y < c[1] - r * .45 ? mix(p.l, '#ffffff', .35) : i % 2 ? p.m : mix(p.d, p.m, .35 + (y - c[1] + r) / (r * 5)));
    if (i < 8) { g.set(c[0] - .5, c[1] + r + .5, c[2], p.l); g.set(c[0] - .5, c[1] + r + 1.5, c[2] - 1, p.g, 1); for (const s of [-1, 1]) { g.set(c[0] + s * r, c[1] + .5, c[2], p.g, 1); if (i < 6) g.box(Math.round(c[0] + s * r * .7), 27, Math.round(c[2]), Math.round(c[0] + s * r * .7), 28, Math.round(c[2]), p.d); } } }
  const h = at(8); for (const s of [-1, 1]) { g.line([[h[0] + s * 2, h[1] + 3, h[2]], [h[0] + s * 4, h[1] + 7, h[2] + 1], [h[0] + s * 3.4, h[1] + 9, h[2] + 3]], p.d); g.set(h[0] + s * 3.4, h[1] + 9, h[2] + 3, p.g, 1); g.box(Math.round(h[0] + s * 1.8 - .5), Math.round(h[1]), Math.round(h[2] + 3), Math.round(h[0] + s * 1.8 - .5), Math.round(h[1]) + 1, Math.round(h[2] + 3), '#fff6ff', 1); }
  out.push(part('larva', 'body', [0, 0, 0], g)); return out;
};
const pupa = k => () => {
  const p = C[k], g = new G();
  // Visí z hrotu vetvy; rebrá sa stáčajú, škárami presvitá budúce krídlo
  for (let y = -17; y <= 0; y++) { const t = -y / 17, r = 5.2 * Math.sin(Math.PI * Math.min(1, .1 + t * .92)) ** .62 * (t > .5 ? 1.06 - (t - .5) * .5 : 1); for (let x = -7; x <= 7; x++) for (let z = -7; z <= 7; z++) { const d = Math.hypot(x, z); if (d > r) continue; const a = Math.atan2(z, x) + t * 1.7, rib = Math.abs(Math.sin(a * 3)); const edge = d > r - 1.3; g.set(x, y, z, !edge ? p.d : rib < .2 ? p.g : rib < .45 ? p.l : t > .72 && y % 2 ? p.l : mix(p.d, p.m, .25 + rib * .6), edge && rib < .2 ? 1 : 0); } }
  g.box(-1, 0, -1, 0, 2, 0, '#e8dcf4'); for (const s of [-1, 1]) g.line([[s * 4, -5, 0], [s * 6, -3, 0]], p.l);
  return [part('pupa', 'sway', [8, 41, 0], g)];
};
export const brood_egg_moth = egg('moth'), brood_egg_butterfly = egg('butterfly'), brood_larva_moth = larva('moth'), brood_larva_butterfly = larva('butterfly'), brood_pupa_moth = pupa('moth'), brood_pupa_butterfly = pupa('butterfly');
