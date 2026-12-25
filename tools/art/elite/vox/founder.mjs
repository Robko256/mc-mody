// Zakladateľ Elity: dve magické podoby podľa jeho obrázkov a palica. Mierka 3 kocky na 1 bod modelu hráča
// (chodidlá 0, bedrá 36, krk 72). Postava je štíhlejšia a hlava menšia než u hráča, kĺby ostávajú na mieste.
import { G, hsh } from './vox.mjs';
const BK = ['#1a1621', '#221d2b', '#2a2435', '#362e45'], PL = ['#2e1833', '#3b2142', '#472950', '#5b3567'], LN = ['#521759', '#6f1d77', '#8c2894'];
const SI = '#aba7be', SD = '#757088', SK = '#565067', VI = '#a55fff', VH = '#cda6ff', VD = '#7437dc', PK = '#ff52bd', RIM = '#7a3cb8', RD = '#5b2c8a';
const SKIN = ['#b87f63', '#d49b7d', '#e6b193', '#f2c4a6'], HR = ['#16121d', '#1e1928', '#282136', '#382e4b'];
/** Odtieň po paneloch, nie po kockách: látka pôsobí ako strihané diely. */
const pn = (p, a, b, w = 4, h = 7, s = 0) => p[[0, 1, 1, 1, 2, 2][Math.floor(hsh(Math.floor(a / w), Math.floor((b + Math.floor(a / w) * 3) / h), s) * 6)]];
const part = (name, bone, pivot, g) => ({ name, bone, pivot, g });
const seg = (px, py, a, b) => { const dx = b[0] - a[0], dy = b[1] - a[1], t = Math.max(0, Math.min(1, ((px - a[0]) * dx + (py - a[1]) * dy) / (dx * dx + dy * dy || 1))); return Math.hypot(px - a[0] - dx * t, py - a[1] - dy * t); };
const poly = (x, y, p) => { let m = 99; for (let i = 0; i < p.length - 1; i++) m = Math.min(m, seg(x, y, p[i], p[i + 1])); return m; };
export const lerp = (y, t) => { for (let i = 1; i < t.length; i++) if (y <= t[i][0]) { const a = t[i - 1], b = t[i], u = Math.max(0, (y - a[0]) / (b[0] - a[0])); return a[1] + (b[1] - a[1]) * u; } return t[t.length - 1][1]; };
const HW = [[34, 8.6], [45, 7.6], [58, 9.8], [66, 10.5], [70, 10], [72, 7]], HD = [[34, 5], [45, 4.6], [58, 5.8], [68, 5.4], [72, 4]];
/** Trup: vráti true vo vnútri zrezaného hranola; o = nafúknutie. */
export const torso = (x, y, z, o = 0) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5), w = lerp(y, HW) + o, d = lerp(y, HD) + o; return X < w && Z < d && X + Z < w + d - 2.2; };
export const front = (x, y, o = 0) => { let z = 12; while (z > -2 && !torso(x, y, z, o)) z--; return z; };

function leg(cloth, trim, tall) {
  const g = new G(), top = tall ? 15 : 9;
  g.fill(-7, 0, -8, 6, 36, 13, (x, y, z) => {
    const X = Math.abs(x + .5), Z = Math.abs(z + .5);
    if (y < 2) { if (X > 5 || z < -5 || z > 9 || (X > 4 && z > 7)) return; if (y == 0 && z > -2 && z < 1) return; return BK[0]; }
    if (y < 7) { const f = y < 4 ? 8 : 8 - (y - 3) * 1.4; if (X > 4.6 || z < -5 || z > f || (X > 4 && (z < -4 || z > f - 1))) return; return z > 6 && y == 2 ? [SD, 2] : BK[y < 4 ? 2 : 1]; }
    const w = y <= top ? 4.8 : 4.4 + (y > 26 ? (y - 26) * .07 : 0), d = y <= top ? 5 : 4.6; if (X > w || Z > d || X + Z > w + d - 1.6) return;
    return y <= top ? (y == 11 || y == 12 ? BK[0] : pn(BK, x + 20, y, 4, 5, 3)) : z >= 3 && x == 0 ? cloth[3] : pn(cloth, x + z + 40, y, 4, 9, 1);
  });
  g.fill(-7, top - 1, -7, 6, top + 1, 6, (x, y, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5); if (X > 5.6 || Z > 5.6 || X + Z > 9.6 || (X < 4.6 && Z < 4.6)) return; return y == top + 1 ? BK[3] : BK[2]; });
  if (tall) { g.box(-1, 11, 5, 0, 12, 5, trim, 2); g.fill(-6, 11, 4, 5, 12, 5, (x, y, z) => g.has(x, y, z) ? undefined : Math.abs(x + .5) < 4.5 && z == 5 ? BK[3] : undefined); }
  else for (const y of [4, 6, 8]) g.box(-1, y, y < 5 ? 8 : y < 7 ? 5 : 5, 0, y, y < 5 ? 8 : 5, SD, 2);
  return g;
}
/** Ruka: rukáv s ramenným dielom, manžeta, rukavica s prstami. s = strana von (−1 pravá, 1 ľavá). */
function arm(cloth, trim, s, seam) {
  const g = new G();
  g.fill(-7, 44, -7, 6, 73, 6, (x, y, z) => {
    const X = Math.abs(x + .5), Z = Math.abs(z + .5), o = (x + .5) * s, w = lerp(y, [[44, 4.6], [50, 4.2], [58, 4.4], [66, 5], [71, 5]]), d = lerp(y, [[44, 5], [50, 4.6], [58, 4.8], [66, 5.4], [71, 5.2]]);
    if (y > 72 - Math.max(0, o - 1) * .55 - Math.max(0, Z - 3) * .5 || X > w || Z > d || X + Z > w + d - 1.7) return;
    // Ramenný diel ako samostatný panel, švy na lakti.
    if (y == 63 + (o > 0 ? 0 : 1)) return seam ?? cloth[0]; if (y > 63) return y > 70 ? cloth[3] : cloth[2];
    if (y == 55 || y == 56) return cloth[0]; return pn(cloth, x + z + 40, y, 4, 8, 5 + s);
  });
  g.fill(-8, 39, -8, 7, 46, 7, (x, y, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5), k = y == 46 || y == 40 ? .7 : 0, w = 5.6 - (y == 39 ? 1 : 0); if (X > w || Z > w + .4 || X + Z > 2 * w - 1.8) return; return y == 45 ? [trim, 2] : y == 46 || y < 41 ? cloth[3] : cloth[1]; });
  // Rukavica
  g.fill(-5, 33, -5, 4, 39, 4, (x, y, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5); if (X > 3.6 || Z > 4.6 || X + Z > 7) return; return y == 37 ? BK[0] : BK[(x + .5) * s > 2.5 ? 3 : 2]; });
  for (let i = 0; i < 4; i++) { const z = -4 + i * 2; g.box(-3, 28 + (i == 0 || i == 3 ? 1 : 0), z, 0, 33, z + 1, (x, y) => y == 31 ? BK[1] : BK[i & 1 ? 2 : 3]); g.box(-3, 32, z, 2, 33, z + 1, BK[3]); }
  g.box(s > 0 ? -5 : 3, 30, 1, s > 0 ? -4 : 4, 36, 3, BK[2]);
  return g;
}
/** Šos: diel zvona pod pásom. top/bottom, flare, predný otvor a rozparok vzadu. */
function skirt(side, { cloth, lining, trim, flare, open, hem, gap, folds = 7, metal = 2 }) {
  const g = new G();
  for (let y = 0; y < 41; y++) {
    const u = (40 - Math.floor(y / 3) * 3) / 40, w = 8.8 + Math.pow(u, 1.15) * flare, d = 5.4 + Math.pow(u, 1.15) * flare * .9;
    for (let x = -30; x < 30; x++) if ((x + .5) * side > 0) for (let z = -28; z <= 26; z++) {
      const X = Math.abs(x + .5), Z = z + .5, a = Math.atan2(Z, X), k = Math.sin(a * folds), f = k * u * 1.3, q = Math.pow((X / (w + f)) ** 3 + (Math.abs(Z) / (d + f)) ** 3, 1 / 3), t = 1 / Math.min(w, d);
      if (q > 1 || q < 1 - 2.1 * t) continue; const op = open(y); if ((Z > 0 && X < op) || (Z < 0 && X < gap(y)) || y < hem(a)) continue;
      const out = q > 1 - 1.15 * t, edge = (Z > 0 && X < op + 1) || y < hem(a) + 1;
      g.set(x, y, z, out ? (edge ? trim : cloth[k > .75 ? 3 : k < -.6 ? 0 : hsh(Math.floor(a * folds / 3), y >> 3, 2) > .5 ? 1 : 2]) : lining[k > 0 ? 1 : 0], out && edge ? metal : 0);
    }
  }
  return g;
}
/** Znak mory z tenkých línií: 1 línia, 2 telo, 3 oko. */
function moth(X, Y, s = 1) {
  const x = Math.abs(X) / s, y = Y / s, t = .52 / s;
  if (Math.abs(X) < 1 && y > -5 && y < 3) return 2;
  const e1 = Math.hypot(x - 8.4, y - 5.6) * s, e2 = Math.hypot(x - 5.6, y + 4.6) * s;
  if (e1 < 1.2 || e2 < 1) return 3; if (Math.abs(e1 - 2.8) < .5) return 1;
  const L = [[[.8, 1], [3, 6], [8, 9.8], [14, 10.5], [12.6, 5.6], [9.4, 1.5], [1, -.8]], [[1.2, -1], [7.4, -1.4], [9.8, -4.6], [8.6, -8.4], [6.4, -10], [6, -16], [4.4, -10], [2, -6], [.8, -3]], [[.8, 0], [6, 4]], [[1, -1.6], [4, -3.6]], [[.6, 3], [1.4, 5.8], [3.2, 8.6]]];
  return L.some(p => poly(x, y, p) < t) ? 1 : 0;
}
/** Plášť zložený ako krídla mory: široké pokojné záhyby, dva cípy, tenký znak a lem s kosoštvorcami. */
function cape() {
  const g = new G(), H = X => X < 4 ? 11 - X * .5 : X < 14 ? 9 - (X - 4) * .7 : 2 + (X - 14) * .55;
  for (let y = 1; y < 72; y++) {
    const u = (71 - Math.floor(y / 3) * 3) / 70, w = 10.5 + Math.pow(u, .8) * 12.5;
    for (let x = -Math.ceil(w); x < w; x++) {
      const X = Math.abs(x + .5); if (X > w) continue; const h = H(X); if (y < h) continue;
      const F = Math.sin(X / w * 9.6 + .6), z = Math.round(-7.5 - Math.pow(u, 1.5) * 9 - F * u * 1.7 + Math.pow(X / w, 4) * (3 + u * 7));
      const dh = y - h, dw = w - X, e = dh < 1.2 || dw < 1.2, l2 = Math.abs(Math.min(dh, dw * 1.1) - 3.6) < .62, dia = Math.abs(((X + 100) % 8) - 4) + Math.abs(dh - 8) , k = moth(x + .5, y - 41, 1.16);
      const rune = X > 2 && X < w - 5 && (Math.abs(dia - 3) < .5 || dia < .8);
      const c = k == 1 ? VI : k == 2 ? VH : k == 3 ? PK : e ? RIM : l2 ? RD : rune ? VI : BK[F > .7 ? 3 : F < -.6 ? 0 : hsh(Math.floor(X / 5), y >> 4, 1) > .5 ? 1 : 2];
      g.set(x, y, z, c, k || rune ? 1 : 0); g.set(x, y, z + 1, dw < 1.2 ? RD : F > 0 ? '#431650' : '#371141');
      const p = Math.round(-7.5 - Math.pow(u, 1.5) * 9 - Math.sin((X - 1) / w * 9.6 + .6) * u * 1.7 + Math.pow((X - 1) / w, 4) * (3 + u * 7)); for (let q = Math.min(p, z) + 2; q < Math.max(p, z); q++) g.set(x, y, q, BK[1]);
    }
  }
  return g;
}

export function mask() {
  const out = [];
  for (const s of [-1, 1]) out.push(part(s < 0 ? 'leg_r' : 'leg_l', s < 0 ? 'right_leg' : 'left_leg', [s * 5.7, 36, 0], leg(PL, SI, true).move(s * 5, 0, 0)));
  const b = new G();
  b.fill(-12, 34, -8, 11, 72, 8, (x, y, z) => torso(x, y, z) ? pn(PL, x + z + 40, y, 4, 9, 7) : undefined);
  // Košeľa a kravata vo výreze, vesta s gombíkmi
  const lapel = y => y < 46 ? 1.6 + (46 - y) * .05 : 1.6 + (y - 46) * .2;
  for (let y = 36; y < 72; y++) for (let x = -11; x < 11; x++) { const X = Math.abs(x + .5), z = front(x, y), e = lapel(y); if (z < 0) continue; if (X < e) { b.set(x, y, z, X < 1.6 && y > 57 ? PL[0] : BK[y > 57 ? 0 : 1]); continue; }
    b.set(x, y, z + 1, pn(PL, x + 30, y, 5, 10, 9)); const lw = y > 48 ? Math.min(5.2, (y - 48) * .55) * (y > 64 ? 1 - (y - 64) * .11 : 1) : 0;
    if (X < e + 1) b.set(x, y, z + (lw > 1 ? 2 : 1), SI, 2); else if (X < e + lw) b.set(x, y, z + 2, PL[X > e + lw - 1 ? 3 : 2]); else if (lw > 1 && X < e + lw + 1) b.set(x, y, z + 1, PL[0]); }
  for (const y of [41, 47, 53]) b.box(-1, y, front(0, y) + 1, 0, y + 1, front(0, y) + 1, SI, 2);
  b.fill(-12, 36, -8, 11, 38, 8, (x, y, z) => torso(x, y, z, 1.4) && !torso(x, y, z, .3) ? BK[y == 37 ? 2 : 0] : undefined);
  { const z = front(0, 37, 1.4) + 1; b.fill(-3, 35, z, 2, 39, z, (x, y) => Math.abs(x + .5) > 2 || y == 35 || y == 39 ? [SI, 2] : BK[0]); b.box(-1, 37, z, 0, 37, z, SD, 2); }
  // Golier a kosoštvorcový prívesok
  b.fill(-8, 69, -7, 7, 74, 6, (x, y, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5), w = 6.6 + (y - 69) * .15; if (X > w || Z > 6 || X + Z > w + 4.4 || (X < w - 1.6 && Z < 4.6)) return; if (z > 2 && X < 2 + (y - 69) * .3) return; return y > 73 ? PL[3] : BK[2]; });
  { const z = front(0, 64) + 2; b.fill(-4, 58, z, 3, 69, z + 1, (x, y, c) => { const q = Math.abs(x + .5) * 1.7 + Math.abs(y - 63.5); if (q > 5.9) return; return q > 4.4 ? (c == z ? [SI, 2] : undefined) : [x < 0 ? (y > 63 ? VH : VI) : (y > 63 ? VI : VD), 1]; }); b.line([[-6, 71, z - 1], [-2, 69, z]], SD, 2); b.line([[5, 71, z - 1], [1, 69, z]], SD, 2); }
  // Horná vrstva pelerínky na tele: cez pravé rameno, šikmo k spone.
  b.fill(-14, 52, -10, 12, 74, 10, (x, y, z) => { const lo = 63 + (x + 11) * (z > 0 ? .62 : .2), hi = 73.4 - Math.max(0, Math.abs(x + .5) - 7) * .5; if (y > hi || y < lo || x > (z > 0 ? 2 : 10)) return; if (!torso(x, Math.min(y, 68), z, 3) || torso(x, Math.min(y, 68), z, 1.3)) return; const Z = Math.abs(z + .5); if (y > 70 && Math.abs(x + .5) < 6.5 && Z < 6) return; return y < lo + 1 ? RIM : pn(BK, x + 30, y - x * .5, 5, 5, 4); });
  b.fill(-7, 65, 8, -2, 70, 10, (x, y, z) => { const o = Math.max(Math.abs(x + 4), Math.abs(y - 67.5)); if (z == 10 && o < 1.6) return; return o > 1.6 ? [z == 10 && x + y > 64 ? SI : SD, 2] : BK[0]; });
  out.push(part('body', 'body', [0, 72, 0], b));
  out.push(part('arm_r', 'right_arm', [-15, 66, 0], arm(PL, SI, -1).move(-15, 0, 0)), part('arm_l', 'left_arm', [15, 66, 0], arm(PL, SI, 1).move(15, 0, 0)));
  // Pelerínka cez pravé rameno: dve vrstvy so šikmým okrajom a tenkými pásmi
  const p = new G();
  for (let k = 0; k < 2; k++) for (let y = 74 - k * 6; y > 40; y--) for (let x = -24; x <= -6; x++) for (let z = -11; z <= 10; z++) {
    const X = x + 14.5, Z = z + .5, top = 73.6 - Math.max(0, -X - 1) * .55 - Math.max(0, Math.abs(Z) - 4) * .4, lo = (k ? 47 : 57) + (X + 6) * .9 + (Z > 0 ? 0 : -2), u = Math.max(0, 70 - y) / 26, w = 6.1 - k * .9 + u * 3.4, d = 6.6 - k * .9 + u * 3.2; if (y > top || y < lo || X > 6) continue;
    const q = Math.max(X < 0 ? -X / w : 0, Math.abs(Z) / d, X < 0 ? (-X + Math.abs(Z)) / (w + d - 2.4) : 0); if (q > 1 || (q < 1 - 1.5 / w && y < top - 1.4)) continue; const s = y - lo;
    p.set(x, y, z, s < 1 ? RIM : s >= 3 && s < 4 ? RD : pn(BK, Math.floor(Math.atan2(Z, -X) * 5) + 30, y + X, 3, 7, k), 0);
  }
  out.push(part('mantle', 'mantle', [-15, 68, 0], p));
  const sk = { cloth: PL, lining: BK, trim: SI, flare: 6, open: y => y > 38 ? 1.6 : 1.6 + (38 - y) * .36, hem: a => a > 0 ? 18 + Math.max(0, .9 - a) * 5 : 17, gap: y => y < 30 ? 1 : 0, folds: 6 };
  out.push(part('skirt_r', 'skirt_r', [-6, 38, 0], skirt(-1, sk)), part('skirt_l', 'skirt_l', [6, 38, 0], skirt(1, sk)));
  out.push(part('cape', 'cape', [0, 71, -7], cape()));
  // Hlava: hranatá maska, jemné strieborné línie, šikmé oči, vzadu vrstvená kapucňa
  const h = new G();
  h.fill(-10, 73, -10, 9, 92, 9, (x, y, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5); if (X > 9 && (Z > 9 || y > 91)) return; if (y == 73 && z == 9) return; return pn(BK, x + z + 60, y, 5, 6, 11); });
  h.fill(-8, 74, 10, 7, 91, 10, (x, y) => { const X = Math.abs(x + .5); if (X > 7.6 - Math.max(0, 77 - y) * .8) return; return BK[X < 3 ? (y > 84 ? 2 : 1) : y > 84 ? 1 : y < 79 ? 2 : 0]; });
  h.fill(-2, 76, 11, 1, 84, 11, (x, y) => Math.abs(x + .5) < (y < 80 ? 2 : 1) ? BK[2] : undefined);
  const LL = [[[0, 91], [0, 80]], [[9, 88], [6, 88], [3.4, 85.2], [2, 85.2]], [[9, 79], [6.5, 79], [4.6, 77], [4.6, 73]], [[6, 91], [6, 88]]];
  for (let y = 73; y < 93; y++) for (let x = -10; x < 10; x++) if (LL.some(q => poly(Math.abs(x + .5) - .5, y, q) < .5) && !(x == 0 && y > 85)) { let z = 11; while (z > 8 && !h.has(x, y, z)) z--; h.set(x, y, z, SI, 2); if (Math.abs(x + .5) > 9 && y > 78) for (let k = 0; k < 5; k++) h.set(x < 0 ? -10 : 9, y, 9 - k, SI, 2); }
  for (const s of [-1, 1]) for (let i = 0; i < 5; i++) for (let j = 0; j < 2; j++) { const x = s < 0 ? -3 - i : 2 + i, y = 81 + (i > 2 ? 1 : 0) + j; if ((i == 0 && j) || (i == 4 && !j)) { h.set(x, y, 10, BK[0]); continue; } h.set(x, y, 10, i < 3 ? VH : VI, 1); }
  // Kapucňa: prekladané diely, každý ďalší dozadu o kocku širší
  const plate = (y0, y1, zf, o, c) => h.fill(-13, y0, -14, 12, y1, 9, (x, y, z) => { const X = Math.abs(x + .5), w = 9.6 + o, bk = -10.4 - o; if (X > w || z < bk || z > zf || (X > w - 1 && z < bk + 1) || (y > y1 - 1 && y1 > 91 && (X > w - 1 || z < bk + 1))) return; if (X < w - 1 && z > bk + 1 && y < 93) return; return y == y0 || z == zf ? BK[3] : c; });
  plate(76, 92, 4, 1, BK[1]); plate(74, 84, 0, 1.4, BK[2]); plate(82, 93, 1, 1.6, BK[2]); plate(73, 79, -4, 2.4, BK[1]); plate(80, 87, -3, 2.6, BK[2]); plate(88, 94, -4, 2.4, BK[1]);
  h.fill(-4, 93, -8, 3, 94, 5, (x, y, z) => y == 94 && (z > 2 || z < -6) ? undefined : BK[y == 94 ? 3 : 2]);
  h.fill(-6, 68, -6, 5, 73, 4, () => BK[0]);
  out.push(part('head', 'head', [0, 72, 0], h));
  return out;
}

export function coat() {
  const out = [];
  for (const s of [-1, 1]) out.push(part(s < 0 ? 'leg_r' : 'leg_l', s < 0 ? 'right_leg' : 'left_leg', [s * 5.7, 36, 0], leg(BK, SD, false).move(s * 5, 0, 0)));
  const b = new G();
  b.fill(-12, 34, -8, 11, 72, 8, (x, y, z) => torso(x, y, z) ? (z < -2 && (Math.abs(x + .5) < 1 || Math.abs(Math.abs(x + .5) - 6 + (y - 50) * .04) < .5) ? BK[0] : pn(BK, x + z + 40, y, 4, 9, 7)) : undefined);
  const op = y => y < 44 ? 3.6 + (44 - y) * .12 : 3.6 + (y - 44) * .1;
  for (let y = 32; y < 72; y++) for (let x = -11; x < 11; x++) {
    const X = Math.abs(x + .5), z = front(x, Math.max(y, 35)), e = op(y); if (z < 0) continue;
    if (X < e) { const lo = 33 + (X < 1 ? 2 : Math.abs(X - 2.4) * 1.1); if (y >= lo) b.set(x, y, z, y < lo + 1 ? RIM : X < 1 ? '#2b2438' : ['#2f2740', '#352c49', '#3b3151'][(x + 20) % 3]); continue; }
    if (y < 34) continue; const lw = y > 47 ? Math.min(5, (y - 47) * .7) * (y > 66 ? .8 : 1) : 0; b.set(x, y, z + 1, pn(BK, x + 30, y, 5, 10, 9));
    if (X < e + 1) b.set(x, y, z + (lw > 1 ? 2 : 1), RIM); else if (X < e + lw) b.set(x, y, z + 2, BK[X > e + lw - 1 ? 3 : 2]); else if (lw > 1 && X < e + lw + 1 && y < 60) b.set(x, y, z + 2, RIM);
  }
  for (const y of [39, 45, 51]) b.box(-1, y, front(0, y) + 1, 0, y + 1, front(0, y) + 1, SI, 2);
  for (const s of [-1, 1]) b.box(s < 0 ? -8 : 6, 43, front(6, 43) + 1, s < 0 ? -7 : 7, 44, front(6, 43) + 2, SI, 2);
  // Náprsenka, šatka a brošňa mory
  { const z = front(0, 64) + 1; b.fill(-3, 66, z - 1, 2, 73, z + 1, (x, y, c) => c == z + 1 && y < 69 ? undefined : x == -1 || x == 0 ? '#c9c4d8' : '#efedf6');
    b.fill(-4, 53, z, 3, 65, z + 2, (x, y, c) => { const X = Math.abs(x + .5), w = 1.6 + (65 - y) * .2, lo = 53 + (X < 1 ? 0 : X < 2 ? 2 : 4), d = z + ((x + 20) % 2 ? 1 : 0) + (y > 60 ? 1 : 0); return X > w || y < lo || c > d ? undefined : LN[(x + 20) % 2 ? 2 : 0]; });
    b.fill(-9, 58, z + 3, 8, 67, z + 3, (x, y) => { const X = Math.abs(x + .5), Y = y - 62.5; if (X < 1 && Y > -4 && Y < 3) return [Y > 0 ? VI : SI, Y > 0 ? 1 : 2]; if (X < 1) return; const a = X * .5; return Y <= a + .6 && Y >= a - 1.6 + Math.max(0, X - 5) * .8 && X < 8 ? [Y > a - .5 ? SI : SD, 2] : Y < 0 && Y > -3.2 + X * .6 && X < 4 ? [SD, 2] : undefined; });
    b.fill(-4, 60, z + 1, 3, 64, z + 2, (x, y, c) => b.has(x, y, c) ? undefined : LN[0]); }
  // Chrbát: znak mory a pásik
  for (let y = 40; y < 70; y++) for (let x = -10; x < 10; x++) { const k = moth(x + .5, y - 57, .62); if (k) { let z = -8; while (z < 0 && !b.has(x, y, z)) z++; b.set(x, y, z, k == 3 ? PK : k == 2 ? VH : VI, 1); } }
  b.fill(-12, 41, -8, 11, 43, -3, (x, y, z) => torso(x, y, z, 1.2) && !torso(x, y, z, .2) ? (y == 42 ? BK[3] : BK[0]) : undefined); for (const x of [-6, 4]) b.box(x, 41, -7, x + 1, 43, -7, SI, 2);
  // Vysoký golier: vzadu po temeno krku, vpredu roztvorené cípy
  for (let y = 68; y < 82; y++) for (let x = -17; x <= 16; x++) for (let z = -14; z <= 10; z++) {
    const X = Math.abs(x + .5), u = (y - 68) / 13, w = 9 + u * 5, bk = -7 - u * 4, fr = 6.5 + u * 1.5; if (X > w || z < bk || z > fr) continue; const wall = X > w - 1.6 || z < bk + 1.6; if (!wall || (X > w - 1 && z < bk + 1)) continue;
    const top = 81.5 - Math.max(0, 6 - X) * .5 - (z < 0 ? 1.5 : 1.5 - z * .25); if (y > top) continue; const e = y > top - 1 || z > fr - 1, inn = X < w - 1 && z >= bk + 1; b.set(x, y, z, e ? RIM : inn ? LN[0] : BK[z < 0 ? 1 : 2]);
  }
  out.push(part('body', 'body', [0, 72, 0], b));
  out.push(part('arm_r', 'right_arm', [-15, 66, 0], arm(BK, RIM, -1, RD).move(-15, 0, 0)), part('arm_l', 'left_arm', [15, 66, 0], arm(BK, RIM, 1, RD).move(15, 0, 0)));
  const sk = { cloth: BK, lining: LN, trim: RIM, flare: 11.5, open: y => 3.6 + (40 - y) * .17, hem: a => a > 0 ? 7 + Math.max(0, 1 - a) * 2 : 7, gap: y => y < 32 ? .6 + (32 - y) * .1 : 0, folds: 7, metal: 0 };
  out.push(part('skirt_r', 'skirt_r', [-6, 40, 0], skirt(-1, sk)), part('skirt_l', 'skirt_l', [6, 40, 0], skirt(1, sk)));
  // Hlava
  const h = new G();
  h.fill(-9, 74, -8, 8, 91, 8, (x, y, z) => { const X = Math.abs(x + .5); if ((X > 8 && Math.abs(z + .5) > 7.6) || (y < 75 && X > 7)) return; return SKIN[y < 76 ? 0 : X > 8 ? 1 : y < 78 && X > 4 ? 1 : 2]; });
  h.fill(-5, 68, -5, 4, 74, 4, () => SKIN[0]);
  h.box(-2, 77, 8, 1, 77, 8, '#a5695b'); h.box(-1, 76, 8, 0, 76, 8, SKIN[1]); h.box(-1, 79, 9, 0, 81, 9, SKIN[3]); h.box(-10, 79, -1, -10, 82, 1, SKIN[1]); h.box(9, 79, -1, 9, 82, 1, SKIN[1]);
  h.fill(-10, 79, 0, 9, 87, 10, (x, y, z) => { const X = Math.abs(x + .5), lo = X < 1 ? 80 : X < 3 ? 81 : X < 6 ? 80 : 82, hi = X < 1 ? 85 : X < 3 ? 86 : X < 8 ? 86 : 85; if (y < lo || y > hi) return; if (X > 9) return z < 9 && y > 82 ? BK[0] : undefined; if (z == 10 ? X > 2 || y < 82 : z != 9) return; return y == hi ? BK[3] : BK[X < 2 ? 2 : 1]; });
  for (const s of [-1, 1]) for (let i = 0; i < 4; i++) { const x = s < 0 ? -4 - i : 3 + i; h.set(x, 83 + (i > 1 ? 1 : 0), 9, i < 2 ? VH : VI, 1); if (i > 0) h.set(x, 82 + (i > 1 ? 1 : 0), 9, VI, 1); }
  // Vlasy po prameňoch: každý prameň samostatný hranol s tmavším koreňom a fialovým leskom
  const lock = (x, z, w, d, y0, y1, c) => h.fill(x, y0, z, x + w - 1, y1, z + d - 1, (a, y) => { if (y == y0 && w > 2 && (a == x || a == x + w - 1)) return; return HR[y == y1 ? 3 : y < y0 + 2 ? 0 : 1 + (c & 1)]; });
  h.fill(-10, 87, -9, 9, 94, 8, (x, y, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5), r = y > 93 ? 2 : y > 92 ? 1 : 0; if (X > 10 - r || Z > 9 - r || (z > 7 && y < 90)) return; if (y < 91 && X < 9 && Z < 8) return; return HR[1 + ((x >> 1) + (z >> 1) & 1)]; });
  h.fill(-10, 74, -10, 9, 90, -4, (x, y, z) => { const X = Math.abs(x + .5); if (X < 9 && z > -9) return; if (y < 74 + ((x + 40) % 5 < 2 ? 1 : 0) + (z > -8 ? (z + 8) * 1.2 : 0)) return; return HR[1 + ((x >> 2) & 1)]; });
  let i = 0; for (const s of [-1, 1]) for (const [z, d, a, c, o] of [[5, 3, 84, 92, 0], [2, 4, 81, 93, 1], [-2, 4, 83, 92, 0], [-2, 3, 86, 94, 1], [-5, 4, 77, 90, 1], [-9, 5, 75, 87, 0], [-8, 5, 84, 93, 1]]) lock(s < 0 ? -11 - o : 10, z, 1 + o, d, a, c, i++);
  for (const [x, w, a, c, o] of [[-10, 5, 76, 86, 0], [-6, 4, 73, 84, 1], [-3, 5, 75, 88, 0], [1, 4, 73, 85, 1], [5, 5, 76, 87, 0], [-8, 5, 84, 92, 1], [-2, 5, 86, 93, 1], [4, 5, 83, 92, 1]]) lock(x, -11 - o, w, 1 + o, a, c, i++);
  for (const [x, w, a, c, o] of [[-10, 3, 84, 93, 1], [-8, 3, 86, 95, 2], [-5, 3, 88, 95, 1], [-3, 2, 90, 96, 2], [2, 3, 89, 96, 2], [4, 4, 87, 95, 1], [7, 3, 84, 94, 2]]) lock(x, 8, w, o + 1, a, c, i++);
  for (const [x, z, w, d, c] of [[-9, 0, 6, 8, 95], [-4, -2, 5, 10, 96], [1, 1, 6, 8, 96], [5, -2, 5, 8, 95], [-8, -7, 7, 7, 95], [0, -8, 7, 8, 95]]) lock(x, z, w, d, 94, c, i++);
  out.push(part('head', 'head', [0, 72, 0], h));
  return out;
}

/** Palica (4 kocky na bod): štíhly čierny driek, strieborné objímky, brúsený kryštál, ktorý drží strieborná mora. */
export function cane() {
  const g = new G(), ring = (y, r, c, o = 2) => { for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) if (Math.abs(x) + Math.abs(z) <= r * 1.5 + .1) g.set(x, y, z, c, o); };
  ring(0, 1, SK); for (let y = 1; y < 8; y++) ring(y, y < 2 ? 1 : 1, y & 1 ? SD : SI); ring(8, 2, SI); ring(9, 2, SD);
  // Driek s tenkou svietiacou drážkou vpredu a vzadu
  for (let y = 10; y < 66; y++) for (let x = -1; x <= 1; x++) for (let z = -1; z <= 1; z++) { const c = Math.abs(x) + Math.abs(z) == 2; if (y > 47 && y < 62) { g.set(x, y, z, (y + (x + z)) % 4 == 0 ? PL[3] : BK[1]); continue; } g.set(x, y, z, !c && x == 0 && z && y % 12 < 3 && y < 42 ? VI : BK[c ? 3 : 1], !c && x == 0 && z && y % 12 < 3 && y < 42 ? 1 : 0); }
  for (const y of [44, 62]) { ring(y, 2, SD); ring(y + 1, 2, SI); ring(y + 2, 2, SD); }
  ring(65, 2, SK); ring(66, 3, SI); ring(67, 3, SD); ring(68, 2, SI); ring(69, 3, SD);
  // Kryštál: osemboký, svetlé hrany, ružové srdce
  for (let y = 70; y < 77; y++) ring(y, y < 72 ? 1 : 2, y & 1 ? SK : SD);
  for (let y = 77; y < 98; y++) { const r = 4.7 * (y < 86 ? .3 + (y - 77) / 12.8 : (98 - y) / 12); for (let x = -5; x <= 5; x++) for (let z = -5; z <= 5; z++) { const q = Math.max(Math.abs(x), Math.abs(z), (Math.abs(x) + Math.abs(z)) * .7); if (q > r) continue; const e = Math.abs(Math.abs(x) - Math.abs(z)) == 0 && y > 79 || y == 86; g.set(x, y, z, e ? VH : (x < 0) == (y > 86) ? '#8a45f0' : '#5f27c4', 1); } }
  // Mora: telo na prednej strane, krídla z tmavého skla v striebornom ráme obopínajú kryštál
  const W = [[1, 73], [3, 78], [7, 83], [12.4, 86], [13, 82], [11, 78], [8.6, 75], [5, 72.6], [1, 71]], V = [[1, 71], [5, 71], [8, 69], [8.4, 66], [7, 63.6], [6.4, 60], [5.4, 64], [3.4, 67], [1, 69]];
  const inside = (x, y, p) => { let c = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > y) != (p[j][1] > y) && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) c = !c; return c; };
  for (const s of [-1, 1]) for (const [P, ex, ey] of [[W, 9.4, 81], [V, 5.8, 67.6]]) for (let x = 1; x < 15; x++) for (let y = 58; y < 88; y++) {
    const d = poly(x, y, [...P, P[0]]); if (!inside(x, y, P) && d > .5) continue; const z = 4 - Math.round(Math.pow(x / 13, 1.5) * 8) + (P == V ? -1 : 0), e = Math.hypot(x - ex, y - ey), rib = poly(x, y, [[1, 72], [ex, ey]]) < .5;
    g.set(s * x, y, z, d < .62 ? SI : e < 1.1 ? PK : rib ? SD : y > 76 || (P == V && y < 67) ? '#51307c' : '#37215a', d < .62 || (rib && e >= 1.1) ? 2 : e < 1.1 ? 1 : 0); g.set(s * x, y, z - 1, d < .62 ? SD : '#2a1b42', 2);
  }
  for (let y = 66; y < 78; y++) { const r = y < 68 || y == 77 ? 0 : 1; for (let x = -r; x <= r; x++) for (let z = 5; z <= 6; z++) if (z == 5 || !x) g.set(x, y, z, y < 74 && y % 3 == 0 ? SK : SI, 2); } g.set(-1, 76, 6, PK, 1); g.set(1, 76, 6, PK, 1);
  for (const s of [-1, 1]) g.line([[s, 77, 5], [s * 3, 79, 6], [s * 5, 82, 6]], SD, 2);
  return [part('cane', 'item', [0, 0, 0], g)];
}
