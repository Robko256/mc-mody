// Vlastné druhy hmyzu Elity: šesť môr a šesť motýľov. Každý má iný tvar krídel, kresbu, tykadlá a telo.
// Premenený kus si tvar aj kresbu nechá, farby prejdú do sýtej fialovej (akuma) alebo ružovej (amok) a kresba svieti.
// Mierka: krídlo asi 26 kociek; telo pozdĺž z (hlava +z), krídla v rovine y = 0, pánt pri x = ±2.
import { G, hsh, mix } from './vox.mjs';
const inside = (x, y, p) => { let c = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > y) != (p[j][1] > y) && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) c = !c; return c; };
const seg = (px, py, a, b) => { const dx = b[0] - a[0], dy = b[1] - a[1], t = Math.max(0, Math.min(1, ((px - a[0]) * dx + (py - a[1]) * dy) / (dx * dx + dy * dy || 1))); return Math.hypot(px - a[0] - dx * t, py - a[1] - dy * t); };
const line = (x, y, p) => { let m = 99; for (let i = 0; i < p.length - 1; i++) m = Math.min(m, seg(x, y, p[i], p[i + 1])); return m; };
/** Zaoblí obrys (Catmull–Rom). */
const curve = p => { const o = []; for (let i = 0; i < p.length; i++) { const [a, b, c, d] = [-1, 0, 1, 2].map(k => p[(i + k + p.length) % p.length]); for (let t = 0; t < 1; t += .2) o.push([0, 1].map(k => .5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t))); } return o; };
const AK = { ramp: ['#12022e', '#2c0a72', '#5a16d8', '#8d3dff', '#b985ff'], glow: ['#c79aff', '#ff5cd0'], body: ['#1b0a33', '#32155c', '#5a2a9c'] };
const AM = { ramp: ['#36021f', '#840650', '#e0128c', '#ff4db4', '#ff9bd6'], glow: ['#ffc4ea', '#b06cff'], body: ['#2a0a1e', '#571440', '#9c2a74'] };

// Kresba: f(x, z, e, r, a, w) → [odtieň 0..4, svieti (0 nie, 1, 2)] alebo undefined (diera). x od pántu von, z dopredu, e = vzdialenosť od okraja, r = od pántu, a = uhol, w = 0 predné, 1 zadné krídlo.
const vein = (a, n, r, k = .09) => Math.abs((((a / Math.PI) * n + 50.5) % 1) - .5) < k * 12 / Math.max(6, r);
const eye = (x, z, cx, cz, s) => { const d = Math.hypot(x - cx, z - cz) / s; return d < .8 ? [4, 2] : d < 1.7 ? [0, 0] : d < 2.5 ? [4, 1] : d < 3.3 ? [1, 0] : null; };
export const SPECIES = {
  moth: [
    { id: 'lebkonos', antennae: 'comb', body: 'fat', skull: true, wild: { ramp: ['#1d140c', '#3b2716', '#6b451f', '#a8742c', '#e0b45c'], glow: ['#e0b45c', '#f4ead0'], body: ['#1d140c', '#c98f2e', '#e6b95a'] },
      fore: [[0, 2], [4, 6], [14, 10], [25, 11], [22, 4], [15, -2], [0, -3]], hind: [[0, -1], [12, -3], [15, -8], [9, -13], [0, -11]],
      f: (x, z, e, r, a, w) => w ? [e < 2 ? 1 : Math.abs(r - 9) < 1 || Math.abs(r - 5) < .8 ? 0 : 3, 0] : e < 1 ? [0, 0] : eye(x, z, 13, 5, 1) ?? [Math.sin(r * 1.1 + Math.sin(a * 6) * 1.5) > .45 ? 0 : Math.sin(r * 1.1 + Math.sin(a * 6) * 1.5) < -.7 ? 3 : 1, 0] },
    { id: 'mesacnica', antennae: 'comb', body: 'fur', wild: { ramp: ['#4c7a5c', '#7fb48a', '#aedcae', '#d3f2c8', '#f3ffe6'], glow: ['#fffbd0', '#b58ce0'], body: ['#d8d2c0', '#f2eee0', '#ffffff'] },
      fore: [[0, 3], [6, 9], [15, 12], [26, 14], [23, 7], [17, 0], [8, -3], [0, -2]], hind: [[0, -1], [9, -2], [14, -6], [12, -12], [9, -18], [9, -26], [13, -33], [15, -36], [11, -36], [7, -30], [5, -20], [2, -13], [0, -9]],
      f: (x, z, e, r, a, w) => { const m = w ? null : Math.hypot(x - 14, z - 5) < 2.8 && Math.hypot(x - 15.4, z - 5.8) > 2.2 ? [4, 1] : null; if (m) return m; if (w && Math.hypot(x - 8, z + 7) < 1.8) return [4, 2]; if (e < 1) return [w && z < -16 ? 1 : 0, 0]; return [z < -14 && w ? (e < 2 ? 2 : 3) : vein(a, 9, r, .05) ? 1 : r > 20 ? 1 : 2 + (r > 9 ? 1 : 0), 0]; } },
    { id: 'hadokridla', antennae: 'comb', body: 'fur', big: 1.15, wild: { ramp: ['#3a130c', '#7a2a14', '#b8501e', '#e08a3a', '#f8dcae'], glow: ['#f8dcae', '#ffffff'], body: ['#5a1f10', '#a8431c', '#e8c49a'] },
      fore: [[0, 3], [7, 9], [17, 12], [25, 15], [29, 12], [28, 8], [24, 7], [21, 1], [12, -3], [0, -3]], hind: [[0, -2], [13, -2], [20, -6], [19, -13], [12, -17], [4, -15], [0, -10]],
      f: (x, z, e, r, a, w) => { const cx = w ? 10 : 13, cz = w ? -8 : 4; if (!w && Math.hypot(x - 26, z - 12) < 1.1) return [0, 2]; if (!w && x > 22) return [e < 1 ? 1 : 4, 0]; const tri = Math.abs(x - cx) + Math.abs(z - cz) * 1.3; if (tri < 2.4) return [4, 1]; if (tri < 4) return [0, 0]; if (e < 1) return [4, 0]; if (e < 2.2) return [0, 0]; const b = r - 15 + Math.sin(a * 14) * 1.1; return [Math.abs(b) < 1 ? 4 : b < -9 ? 1 : b < 0 ? 2 : 3 - (b > 5 ? 1 : 0), 0]; } },
    { id: 'popolavka', antennae: 'comb', body: 'fat', wild: { ramp: ['#17151a', '#2c2930', '#4a454e', '#77707a', '#aaa3a8'], glow: ['#ff7a24', '#ffd060'], body: ['#201d22', '#3a363c', '#6a646c'] },
      fore: [[0, 2], [6, 8], [15, 9], [23, 13], [21, 7], [24, 4], [18, 1], [17, -4], [11, -2], [0, -3]], hind: [[0, -2], [10, -3], [16, -5], [13, -8], [15, -13], [10, -12], [8, -17], [5, -12], [0, -11]], sharp: true,
      f: (x, z, e, r, a) => { const c = Math.abs(Math.sin(r * .55 + Math.sin(a * 5) * 2 + Math.cos(x * .5) * .8)); if (c < .13 && r > 4) return [4, hsh(x, z, 3) > .6 ? 2 : 1]; if (e < 1 && r > 11 && hsh(x, z, 9) > .55) return [4, 1]; if (e > 1 && hsh(x, z, 4) > .97) return; return [e < 1.2 ? 0 : c < .3 ? 0 : hsh(x >> 1, z >> 1, 2) > .6 ? 2 : 1, 0]; } },
    { id: 'cipkarka', antennae: 'comb', body: 'fur', wild: { ramp: ['#6b5f7a', '#9a8fae', '#c9c0d8', '#e8e2f2', '#ffffff'], glow: ['#ffffff', '#c8a8ff'], body: ['#8a7f9c', '#d8d0e6', '#ffffff'] },
      fore: [[0, 3], [8, 10], [18, 13], [26, 11], [25, 4], [18, -1], [8, -3], [0, -2]], hind: [[0, -2], [11, -3], [18, -7], [17, -13], [11, -17], [4, -15], [0, -9]],
      f: (x, z, e, r, a, w) => { if (e < 1.2) return [3, 0]; const c = eye(x, z, w ? 10 : 16, w ? -9 : 6, 1.05); if (c) return c; if (vein(a, 8, r, .1) || Math.abs(((r + Math.sin(a * 16) * 1.2) % 5) - 2.5) < .55 || r < 5) return [r < 7 ? 1 : e < 3 ? 4 : 2, 0]; return undefined; } },
    { id: 'suhvezdnica', antennae: 'comb', body: 'fur', wild: { ramp: ['#070b24', '#0f1840', '#1c2c68', '#33489a', '#7e9ae0'], glow: ['#fff6c8', '#8fd0ff'], body: ['#0a1030', '#26346e', '#c8d2f0'] },
      fore: [[0, 2], [5, 9], [13, 14], [22, 15], [27, 9], [25, 2], [16, -3], [0, -3]], hind: [[0, -2], [14, -3], [21, -8], [18, -15], [9, -18], [2, -14], [0, -9]],
      f: (x, z, e, r, a, w) => { const S = w ? [[5, -5], [9, -9], [15, -8], [12, -13], [6, -13]] : [[6, 4], [11, 9], [17, 6], [21, 10], [20, 3]]; for (const s of S) if (Math.hypot(x - s[0], z - s[1]) < 1.1) return [4, 1]; if (line(x, z, S) < .45) return [3, 0]; if (e < 1) return [(x + z) & 1 ? 4 : 2, 0]; if (e < 2) return [0, 0]; if (hsh(x, z, w + 7) > .965) return [4, 2]; return [hsh(x >> 2, z >> 2, 5) > .72 ? 2 : r > 17 ? 1 : Math.sin(x * .4 + z * .3) > .5 ? 2 : 1, 0]; } },
  ],
  butterfly: [
    { id: 'chvostovka', antennae: 'club', body: 'slim', wild: { ramp: ['#04141e', '#063a5c', '#0c78b4', '#28b4e8', '#a8f0ff'], glow: ['#a8f0ff', '#ff8a3c'], body: ['#04141e', '#0c2c40', '#2a6a8c'] },
      fore: [[0, 3], [6, 11], [14, 17], [22, 18], [22, 12], [17, 4], [9, -2], [0, -2]], hind: [[0, -1], [10, -2], [16, -6], [17, -11], [14, -15], [15, -22], [18, -27], [14, -27], [11, -21], [10, -16], [7, -18], [6, -24], [4, -24], [4, -16], [0, -10]],
      f: (x, z, e, r, a, w) => { if (e < 1.1) return [0, 0]; if (w && Math.hypot(x - 7, z + 13) < 1.3) return [4, 2]; if (e < 3 && (x + z * 2 & 3) == 0) return [4, 1]; if (e < 3) return [0, 0]; if (vein(a, 9, r, .07)) return [0, 0]; return [r < 5 ? 1 : r < 11 ? 2 : r < 17 ? 3 : 2, 0]; } },
    { id: 'listkovec', antennae: 'club', body: 'slim', wild: { ramp: ['#1c3010', '#356020', '#5a9430', '#90c848', '#d6f08a'], glow: ['#f4ffb0', '#ffb84a'], body: ['#2c2010', '#5a4020', '#8c6a38'] },
      fore: [[0, 1], [4, 7], [11, 13], [19, 17], [27, 24], [24, 14], [20, 6], [12, 0], [0, -2]], hind: [[0, -1], [11, -1], [17, -5], [16, -11], [10, -15], [5, -21], [3, -22], [3, -14], [0, -8]],
      f: (x, z, e, r, a, w) => { const m = line(x, z, w ? [[0, -2], [8, -8], [4, -21]] : [[0, 0], [12, 7], [26, 22]]); if (m < .7) return [4, 1]; const side = w ? x + z * .5 : x - z; if (Math.abs(((side * .55 + m * .5 + 60) % 4) - 2) < .32 && e > 1) return [3, 0]; if (e < 1) return [0, 0]; if (hsh(x >> 1, z >> 1, 6) > .95) return [4, 2]; return [m < 3 ? 3 : m < 7 ? 2 : 1, 0]; } },
    { id: 'vitraznik', antennae: 'club', body: 'slim', wild: { ramp: ['#0c0a10', '#c02a3c', '#e8a020', '#2a9a78', '#3a6ad0'], glow: ['#fff0b0', '#ffffff'], body: ['#0c0a10', '#2a2630', '#5a5464'] }, panels: true,
      fore: [[0, 3], [7, 11], [16, 15], [24, 14], [26, 8], [21, 2], [11, -2], [0, -2]], hind: [[0, -1], [12, -2], [19, -6], [19, -12], [13, -17], [6, -16], [0, -10]],
      f: (x, z, e, r, a, w) => { const ring = r < 6 ? 0 : r < 13 ? 1 : r < 20 ? 2 : 3, s = Math.floor(a / Math.PI * (4 + ring * 2) + 20); if (e < 1 || Math.min(Math.abs(r - 6), Math.abs(r - 13), Math.abs(r - 20)) < .55 || (ring && Math.abs(((a / Math.PI * (4 + ring * 2) + 20) % 1)) * r * .5 / (1 + ring * .3) < .42)) return [0, 0]; if (ring == 1 && s % 3 == 0) return [4, 1]; return [1 + ((s + ring * 2 + w) & 3), 0]; } },
    { id: 'pavooka', antennae: 'club', body: 'slim', wild: { ramp: ['#2c0c1c', '#7a1c34', '#b8323c', '#d8683c', '#f4c060'], glow: ['#8ae0ff', '#fff4c0'], body: ['#2c0c1c', '#5a2030', '#a05848'] },
      fore: [[0, 3], [5, 10], [13, 14], [23, 15], [25, 9], [20, 3], [11, -2], [0, -2]], hind: [[0, -1], [13, -2], [21, -7], [20, -14], [12, -18], [4, -15], [0, -9]],
      f: (x, z, e, r, a, w) => { const d = Math.hypot(x - (w ? 12 : 16), (z - (w ? -9.5 : 8)) * 1.05); if (d < 1) return [4, 2]; if (d < 2.6) return [0, 0]; if (d < 3.7) return [4, 1]; if (d < 4.6) return [0, 0]; if (d < 5.4) return [4, 0]; if (e < 1) return [0, 0]; if (e < 2) return [3, 0]; return [vein(a, 12, r, .05) ? 1 : r < 6 ? 1 : 2, 0]; } },
    { id: 'plamienka', antennae: 'club', body: 'slim', sharp: true, wild: { ramp: ['#4a0c04', '#a82408', '#f05a10', '#ffa020', '#ffe070'], glow: ['#ffe070', '#ffffff'], body: ['#2a0a04', '#6a1c08', '#c85a18'] },
      fore: [[0, 2], [5, 9], [9, 10], [14, 18], [17, 13], [24, 20], [23, 11], [28, 10], [20, 4], [21, 0], [11, -2], [0, -2]], hind: [[0, -1], [12, -2], [21, -5], [15, -8], [19, -14], [12, -12], [12, -21], [7, -14], [4, -18], [3, -11], [0, -8]],
      f: (x, z, e, r, a) => { const t = r + Math.sin(a * 13) * 2.2; if (e < 1) return [0, 0]; if (t < 6) return [4, 1]; return [t < 9 ? 4 : t < 13 ? 3 : t < 19 ? 2 : 1, 0]; } },
    { id: 'ladovka', antennae: 'club', body: 'slim', sharp: true, wild: { ramp: ['#3a6a9c', '#6aa6d6', '#9cd2f0', '#cceefc', '#ffffff'], glow: ['#ffffff', '#9ce8ff'], body: ['#4a6a8c', '#8ab4d6', '#e0f4ff'] },
      fore: [[0, 3], [7, 8], [10, 16], [16, 12], [25, 19], [22, 9], [27, 5], [18, 3], [14, -3], [0, -2]], hind: [[0, -1], [11, -3], [19, -3], [15, -8], [20, -15], [12, -12], [9, -21], [6, -13], [0, -11]],
      f: (x, z, e, r, a, w) => { const m = line(x, z, w ? [[0, -3], [19, -14]] : [[0, 1], [24, 18]]), n = line(x, z, w ? [[4, -4], [9, -20]] : [[4, 3], [26, 5]]); if (Math.min(m, n) < .6) return [4, 1]; if (Math.abs(((m + 1) % 5) - 2.5) < .4 && r > 6 && e > 1) return [4, 0]; if (e < 1) return [0, 0]; const s = Math.floor((x + z * .7) / 5) + Math.floor((x - z) / 6); return [1 + ((s & 3) == 0 ? 2 : (s & 1)), 0]; } },
  ],
};
/** Časti jedného druhu; own = premenený zakladateľom. */
export function insect(kind, i, own) {
  const s = SPECIES[kind][i], pal = own ? (kind == 'moth' ? AK : AM) : s.wild, parts = [];
  // Vitráž má v divokej podobe rôzne sklá, premenená odtiene jednej farby.
  const col = v => v[1] ? [pal.glow[v[1] - 1], 1] : [pal.ramp[v[0]], 0];
  const wing = (pts, w) => { const p = s.sharp ? pts : curve(pts), closed = [...p, p[0]], g = new G(); for (let x = 0; x < 32; x++) for (let z = -38; z < 26; z++) { if (!inside(x + .5, z + .5, p)) continue; const v = s.f(x, z, line(x + .5, z + .5, closed), Math.hypot(x, z - (w ? -2 : 1)), Math.atan2(z - (w ? -2 : 1), x + .5), w); if (v) { const c = col(v); g.set(x, 0, z, c[0], c[1]); } } return g; };
  for (const [name, pts, w, z0] of [['fore', s.fore, 0, 2], ['hind', s.hind, 1, -3]]) { const g = wing(pts, w); parts.push({ name: name + '_l', bone: name + '_l', pivot: [2, w ? -1 : 0, z0], g: g.move(2, w ? -1 : 0, z0) }, { name: name + '_r', bone: name + '_r', pivot: [-2, w ? -1 : 0, z0], g: g.mirror().move(-2, w ? -1 : 0, z0) }); }
  const b = new G(), B = pal.body, fat = s.body == 'fat' ? 1 : s.body == 'fur' ? .4 : -.4;
  // Zadoček po článkoch, hruď s kožuškom, hlava s očami
  b.fill(-4, -4, -16, 3, 3, -1, (x, y, z) => { const u = (z + 16) / 15, r = (1.1 + Math.sin(Math.min(1, u * 1.15) * Math.PI * .62) * 1.6) + fat * .7; if (Math.hypot(x + .5, y + .5) > r) return; return z % 3 == 0 ? B[0] : y > 0 ? B[2] : B[1]; });
  b.fill(-5, -5, -2, 4, 4, 7, (x, y, z) => { const q = Math.hypot((x + .5) / (3 + fat), (y + .3) / (2.8 + fat), (z - 2) / 4.4); if (q > 1 + (s.body == 'slim' ? 0 : (hsh(x, y, z) - .5) * .35)) return; return hsh(x, y, z + 3) > .6 ? B[2] : B[s.body == 'slim' ? 0 : 1]; });
  b.fill(-3, -3, 6, 2, 2, 10, (x, y, z) => Math.hypot((x + .5) / 2.6, (y + .5) / 2.4, (z - 8) / 2.4) > 1 ? undefined : B[1]);
  for (const x of [-3, 2]) b.box(x, -1, 8, x, 0, 9, own ? pal.glow[0] : '#100c14', own ? 1 : 2);
  if (s.skull) b.fill(-3, 3, -1, 2, 5, 5, (x, y, z) => { const X = Math.abs(x + .5), top = y == 3 || !b.has(x, y + 1, z); if (!b.has(x, y, z) || !top) return; const c = own ? [pal.glow[0], 1] : ['#f4ead0', 0]; if (z > 1) return X < 2 && z == 3 && X > .6 ? ['#120c10', 0] : X < 2.6 ? c : undefined; return X < 1.6 && z >= 0 ? (z == 0 && X > 1 ? undefined : c) : undefined; });
  for (const d of [-1, 1]) for (let k = 0; k < 11; k++) { const x = d * (1.5 + k * .75) - .5, y = 1 + k * .3, z = 10 + k * .75 - (k * k) * .03, moth = s.antennae == 'comb'; b.set(x, y, z, moth ? B[2] : B[0]); if (moth && k > 1) { const n = Math.round(2.6 * Math.sin((k + 1) / 12 * Math.PI)); for (let j = 1; j <= n; j++) { b.set(x + d * j * .6, y, z - j, own && j == n ? pal.glow[0] : B[2], own && j == n ? 1 : 0); b.set(x - d * j * .5, y, z + j, B[1]); } } if (!moth && k > 8) b.box(Math.round(x), Math.round(y), Math.round(z), Math.round(x), Math.round(y) + 1, Math.round(z), own ? pal.glow[0] : B[2], own ? 1 : 0); }
  parts.push({ name: 'body', bone: 'body', pivot: [0, 0, 0], g: b });
  return parts;
}
