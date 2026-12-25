// Vyvážené podoby zakladateľa: detail doterajších modelov (founder.mjs, astral.mjs), ale menej tenkých čiar, svetlejšie látky
// a na každej postave jeden veľký čitateľný tvar (krídla, zvon kabáta, kruh, koruna). Mierka 3 kocky na bod.
import { G, hsh, mix } from './vox.mjs';
import { mask, coat } from './founder.mjs';
import { astral_tien, astral_hvezdar, astral_hmlovina } from './astral.mjs';
const part = (name, bone, pivot, g) => ({ name, bone, pivot, g });
const ED = '#9a52ff', HI = '#dcbcff', WH = '#fbf2ff', VEIL = ['#341766', '#43207f', '#552b9c', '#6a3aba'];
/** Prefarbí celý model podľa slovníka; hodnota je farba alebo [farba, druh]. */
const paint = (parts, map) => { for (const p of parts) for (const v of p.g.m.values()) { const c = map[v.c]; if (c === undefined) continue; if (Array.isArray(c)) { v.c = c[0]; v.o = c[1]; } else v.c = c; } return parts; };
const find = (parts, n) => parts.find(p => p.name == n), drop = (parts, ...n) => parts.filter(p => !n.includes(p.name));
const dist = (px, py, p) => { let m = 1e9; for (let i = 0, j = p.length - 1; i < p.length; j = i++) { const a = p[j], b = p[i], dx = b[0] - a[0], dy = b[1] - a[1], t = Math.max(0, Math.min(1, ((px - a[0]) * dx + (py - a[1]) * dy) / (dx * dx + dy * dy || 1))); m = Math.min(m, Math.hypot(px - a[0] - dx * t, py - a[1] - dy * t)); } return m; };
const inside = (x, y, p) => { let c = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > y) != (p[j][1] > y) && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) c = !c; return c; };
/** Krídlo z plochých listov: lem, žilky z koreňa ako jemný odtieň a voliteľné oko. depth(x, y) = ako ďaleko je za telom. */
function leaf(g, side, poly, { cloth, back, rim, rimGlow = 0, root, veins = 5, eye, depth, rw = 1.7, holes }) {
  const xs = poly.map(p => p[0]), ys = poly.map(p => p[1]);
  for (let x = Math.floor(Math.min(...xs)); x <= Math.max(...xs); x++) for (let y = Math.floor(Math.min(...ys)); y <= Math.max(...ys); y++) {
    const X = x + .5, Y = y + .5; if (!inside(X, Y, poly) || holes?.(X, Y)) continue;
    const d = dist(X, Y, poly), a = Math.atan2(Y - root[1], X - root[0]), r = Math.hypot(X - root[0], Y - root[1]), v = Math.abs(((a * veins + r * .012) % 1 + 1) % 1 - .5) * r / veins < .55;
    let c = cloth[Math.min(cloth.length - 1, Math.floor((r / 62 + hsh(Math.floor(a * veins + r * .012), r / 9 | 0, 3) * .45) * cloth.length))], o = 0;
    if (v) c = mix(c, '#0c0612', .35);
    if (d < rw) { c = rim; o = rimGlow; }
    if (eye) { const e = Math.hypot(X - eye[0], (Y - eye[1]) * .9); if (e < eye[2] * .38) { c = eye[4] ?? WH; o = 1; } else if (e < eye[2] * .66) c = '#160b22'; else if (e < eye[2]) { c = eye[3]; o = 1; } }
    const z = Math.round(depth(X, Y)), sx = side > 0 ? x : -1 - x; g.set(sx, y, z, c, o); g.set(sx, y, z + 1, d < rw ? rim : back[(r / 9 | 0) % back.length], d < rw ? rimGlow : 0);
    for (const n of [depth(X - 1, Y), depth(X, Y + 1)]) for (let q = Math.min(z, Math.round(n)) + 1; q < Math.max(z, Math.round(n)); q++) if (!g.has(sx, y, q)) g.set(sx, y, q, c, o);
  }
}
const UP = [[1, 70], [7, 71], [15, 67], [23, 57], [27, 45], [24, 36], [14, 34], [1, 40]], LO = [[1, 42], [13, 39], [21, 31], [21, 19], [16, 10], [12, 13], [9, 6], [5, 14], [1, 22]];
/** Plášť zo štyroch krídel mory: horný pár prekrýva dolný. */
function moths(o) {
  const g = new G(), curve = (k) => (x, y) => -8.5 - k - Math.pow((70 - y) / 66, 1.4) * 9 + Math.pow(x / 27, 2) * 4;
  for (const s of [-1, 1]) { leaf(g, s, LO, { ...o, root: [1, 44], eye: [12, 25, 3.4, o.mark, o.core], depth: curve(0) }); leaf(g, s, UP, { ...o, root: [1, 70], eye: [15.5, 50, 5, o.mark, o.core], depth: curve(2.4) }); }
  return g;
}
/** Kožušinový golier: strapaté chumáče okolo krku a pliec, vpredu otvorený. */
function fur(b, C) {
  for (let i = 0; i < 230; i++) {
    const a = i / 230 * Math.PI * 2 * 5, ring = Math.floor(i / 46), front = Math.sin(a), rx = 8.5 + ring * 1.7, rz = 6.5 + ring * 1.05; if (front > .86 && ring < 3 || front > .95) continue;
    const x = Math.round(Math.cos(a) * rx), z = Math.round(Math.sin(a) * rz), y = 75 - ring * 1.7 - Math.max(0, front) * 2, l = 3 + Math.floor(hsh(i, 1, 9) * 3);
    for (let k = 0; k < l; k++) b.box(x - (k < l - 1 ? 1 : 0), Math.round(y) - k, z - (k < l - 1 ? 1 : 0), x, Math.round(y) - k, z, C[k == 0 ? 3 : k == l - 1 ? 0 : 1 + (hsh(i, k, 2) > .5)]);
  }
}

export function mask_balanced() {
  const out = paint(drop(mask(), 'cape', 'mantle'), { '#2e1833': '#4a1f54', '#3b2142': '#5c2968', '#472950': '#6d327a', '#5b3567': '#874595', '#aba7be': '#c9c4da', '#7a3cb8': '#8d45d6' });
  // Pelerínka na pleci ustúpi kožušine
  const b = find(out, 'body'), n = new G(); for (const v of b.g.m.values()) if (!(v.y > 52 && v.x < 2 && ['#1a1621', '#221d2b', '#2a2435', '#362e45', '#8d45d6'].includes(v.c) && Math.abs(v.x + .5) > 7)) n.set(v.x, v.y, v.z, v.c, v.o);
  b.g = n; fur(n, ['#5a4a72', '#75628f', '#8d79a8', '#ad99c6']);
  out.push(part('cape', 'cape', [0, 71, -7], moths({ cloth: ['#33133d', '#451a52', '#5a2269', '#6f2c80'], back: ['#8c2a86', '#7a2377'], rim: '#a45be8', mark: '#b06cff', core: '#ff7ad0', veins: 4 })));
  return out;
}
export function coat_balanced() {
  const out = paint(coat(), { '#1a1621': '#211a2e', '#221d2b': '#2d243f', '#2a2435': '#392e50', '#362e45': '#4a3c66', '#7a3cb8': '#b86ae0', '#5b2c8a': '#8a45b8', '#521759': '#6d1f74', '#6f1d77': '#92289a', '#8c2894': '#b135b8' });
  // Šosy: širší zvon s pevným svetlým lemom na tri kocky
  for (const p of out) if (p.name.startsWith('skirt')) {
    const g = new G(); for (const v of p.g.m.values()) { const u = Math.pow(Math.max(0, 40 - v.y) / 33, 1.6), k = 1 + u * .3, hem = v.y < 9; for (const dx of [0, .5]) for (const dz of [0, .5]) g.set((v.x + dx) * k, v.y, (v.z + dz) * k, hem && v.c != '#6d1f74' && v.c != '#92289a' ? '#b86ae0' : v.c, 0); } p.g = g;
  }
  return out;
}
const GLASS = { '#1d0c3a': VEIL[0], '#2a1356': VEIL[1], '#3a1b74': VEIL[2], '#4e2896': VEIL[3], '#8a44e8': [ED, 1] };
export function astral_tien_balanced() {
  const out = paint(drop(astral_tien(), 'cape'), GLASS);
  out.push(part('cape', 'cape', [0, 71, -7], moths({ cloth: VEIL, back: ['#150c26', '#1e1136'], rim: ED, rimGlow: 1, mark: HI, core: WH, veins: 4 })));
  const h = find(out, 'head').g;               // špička kapucne dozadu
  for (let i = 0; i < 9; i++) { const w = 9 - i, y = 92 + Math.min(4, i), z = -3 - i * 1.6; h.fill(-w, y - 5, Math.round(z) - 2, w - 1, y, Math.round(z) + 1, (x, yy, zz) => h.has(x, yy, zz) ? undefined : VEIL[(x + 40 >> 2) + i & 1 ? 1 : 2]); }
  return out;
}
export function astral_hvezdar_balanced() {
  const out = paint(drop(astral_hvezdar(), 'halo'), GLASS), h = new G(), R = 35;
  for (let x = -48; x < 48; x++) for (let y = -48; y < 48; y++) {
    const X = x + .5, Y = y + .5, d = Math.hypot(X, Y), a = (Math.atan2(X, Y) * 57.2958 + 360) % 360, k = a % (360 / 7), m = Math.min(k, 360 / 7 - k) / 57.2958 * d;
    if (Math.abs(d - R) < 1.5) h.set(x, y + 76, -10, d < R + .4 ? WH : HI, 1);
    else if (d > R + 3 && d < R + 11 && m < 6.5 - Math.abs(d - R - 6) * .55) { const e = m > 5.1 - Math.abs(d - R - 6) * .55 || d < R + 4 || d > R + 10; for (const z of [-11, -10]) h.set(x, y + 76, z, e ? ED : VEIL[d > R + 7 ? 3 : 2], e ? 1 : 0); }
    else if (d < R - 2 && d > R - 6 && m < 1) h.set(x, y + 76, -10, HI, 1);
  }
  out.push(part('halo', 'halo', [0, 76, -10], h));
  const c = find(out, 'head').g; c.fill(-2, 88, 10, 1, 99, 11, (x, y, z) => Math.abs(x + .5) < 1 || y < 96 ? [y > 95 ? WH : z == 11 ? HI : ED, 1] : undefined); for (const s of [-1, 1]) c.box(s < 0 ? -7 : 5, 90, 10, s < 0 ? -6 : 6, 95, 10, ED, 1);
  return out;
}
export function astral_hmlovina_balanced() {
  const out = paint(drop(astral_hmlovina(), 'halo', 'ribbon_r', 'ribbon_l'), GLASS);
  const torn = (X, Y) => hsh(X / 2 | 0, Y / 2 | 0, 7) > .86 && X > 27, o = { cloth: VEIL, back: [VEIL[1], VEIL[0]], rim: HI, rimGlow: 1, veins: 5, rw: 1.4, holes: torn };
  for (const s of [-1, 1]) {
    const g = new G(); leaf(g, s, [[3, 66], [12, 80], [26, 92], [41, 98], [36, 86], [39, 76], [29, 70], [28, 60], [17, 57], [4, 54]], { ...o, root: [3, 60], depth: x => -9 - x * .16 });
    leaf(g, s, [[3, 54], [14, 53], [25, 45], [35, 30], [27, 32], [26, 21], [18, 27], [13, 15], [8, 28], [3, 36]], { ...o, root: [3, 50], depth: x => -7 - x * .12 });
    out.push(part(s < 0 ? 'ribbon_r' : 'ribbon_l', s < 0 ? 'ribbon_r' : 'ribbon_l', [s * 8, 66, -7], g));
  }
  const H = new G(); for (const [cx, cy, w, hh] of [[0, 107, 4, 9], [-12, 103, 3, 7], [11, 103, 3, 7], [-21, 96, 2, 5], [20, 96, 2, 5]]) for (let x = -w; x <= w; x++) for (let y = -hh; y <= hh; y++) { const q = Math.abs(x) / (w + .4) + Math.max(0, Math.abs(y) - hh * .35) / (hh * .7); if (q > 1.08) continue; const e = q > .74; for (const z of [-1, 0]) H.set(cx + x, cy + y, z - Math.abs(cx) / 5, e ? (y > 0 ? HI : ED) : VEIL[y > 0 ? 3 : 2], e ? 1 : 0); }
  out.push(part('halo', 'halo', [0, 90, 0], H));
  return out;
}
