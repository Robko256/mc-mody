// Tri astrálne podoby zakladateľa podľa jeho obrázkov astral-1, astral-2 a astral-3 (/mnt/project-files/elite/skiny).
// Čierne telo, na ňom diely z fialového skla so svietiacimi hranami. Mierka 3 kocky na bod (chodidlá 0, bedrá 36, krk 72).
import { G, hsh } from './vox.mjs';
import { torso, front, lerp } from './founder.mjs';
const BK = ['#07040d', '#0d0818', '#150c26', '#1e1136'], GL = ['#1d0c3a', '#2a1356', '#3a1b74', '#4e2896'], ED = '#8a44e8', HI = '#d9b4ff', WH = '#fbf2ff';
const part = (name, bone, pivot, g) => ({ name, bone, pivot, g });
const pn = (a, b, w, h, s) => hsh(Math.floor(a / w), Math.floor((b + Math.floor(a / w) * 3) / h), s);
const dark = (a, b, s = 0) => BK[[0, 1, 1, 2, 2, 3][Math.floor(pn(a, b, 4, 8, s) * 6)]];
/** Sklo: dole svetlejšie, po paneloch rôzne husté. t = 0 hore až 1 dole. */
const glass = (a, b, t = .4, s = 0) => GL[Math.max(0, Math.min(3, Math.floor(t * 2.2 + pn(a, b, 5, 14, s + 9) * 1.3)))];
/** Prúd hviezd cez telo (tretia podoba). */
const stream = (x, y, k = 0) => { const q = Math.abs(Math.sin(y * .1 + k) * 6 - x + Math.sin(y * .31) * 1.6); return q < .8 ? 2 : q < 2.6 ? 1 : 0; };

/** Trup a krk; col(x, y, z) smie prefarbiť čiernu. */
function trunk(col = () => undefined, lo = 34) {
  const b = new G();
  b.fill(-12, lo, -8, 11, 72, 8, (x, y, z) => torso(x, y, z) ? col(x, y, z) ?? dark(x + z + 40, y, 7) : undefined);
  b.fill(-5, 70, -5, 4, 75, 4, (x, y, z) => Math.abs(x + .5) + Math.abs(z + .5) < 8 ? BK[1] : undefined);
  return b;
}
/** Hlava: čierna kocka, sklenený plášť podľa cover(x, y, z), svietiace oči. */
function head(cover, eyes) {
  const h = new G();
  h.fill(-9, 74, -9, 8, 91, 8, (x, y, z) => dark(x + z + 60, y, 11));
  h.fill(-10, 73, -10, 9, 92, 9, (x, y, z) => {
    const e = (Math.abs(x + .5) > 9) + (Math.abs(z + .5) > 9) + (y == 73 || y == 92); if (!e) return; const c = cover(x, y, z); if (!c) return;
    return e > 1 || c == 2 ? [ED, 1] : glass(x + z + 60, y, .35 + (92 - y) / 40, 3);
  });
  eyes(h); return h;
}
/** Ruka: čierny hranol, sklenený rukáv podľa sleeve(o, y, z) → 1 sklo, 2 hrana; prsty vystreté. s = strana von. */
function arm(s, sleeve, cuff) {
  const g = new G();
  g.fill(-8, 38, -8, 7, 72, 7, (x, y, z) => {
    const X = Math.abs(x + .5), Z = Math.abs(z + .5), o = (x + .5) * s, w = lerp(y, [[38, 3.8], [46, 4.2], [58, 4], [66, 4.8], [72, 4.6]]), top = 72 - Math.max(0, o - 1) * .6; if (y > top) return;
    if (X < w && Z < w + .4 && X + Z < 2 * w - 1) return dark(x + z + 40, y, 5 + s);
    const k = sleeve(o, y, z); if (k && X < w + 1.4 && Z < w + 1.8 && X + Z < 2 * w + 1.2) return k == 2 ? [ED, 1] : glass(x + z + 40, y, (72 - y) / 34, 2);
  });
  g.fill(-4, 32, -5, 3, 38, 4, (x, y, z) => Math.abs(x + .5) + Math.abs(z + .5) < 7 ? (cuff && y == 37 ? [ED, 1] : BK[2]) : undefined);
  for (let i = 0; i < 4; i++) { const z = -5 + i * 2.6; g.box(-2, 27 + (i % 3 ? 0 : 1), z, 0, 32, z + 1, cuff ? GL[2] : BK[2]); g.box(-2, 27 + (i % 3 ? 0 : 1), z, 0, 27 + (i % 3 ? 0 : 1), z + 1, ED, 1); }
  g.box(s > 0 ? -5 : 3, 29, 2, s > 0 ? -4 : 4, 35, 4, cuff ? GL[2] : BK[2]);
  return g;
}
/** Cípy látky okolo tela. Každý má uhol od–do (0 = bok, 90 = vpredu), výšku od–do, zošikmenie lemu, odstup od tela; hrany svietia. */
function strips(side, list) {
  const g = new G();
  for (const s of list) for (let y = Math.floor(s.lo); y <= s.hi; y++) {
    const u = Math.max(0, (s.hi - y) / 60), rx = (s.r ?? 9.5) + Math.pow(u, 1.1) * (s.fl ?? 12), rz = (s.rz ?? 6.5) + Math.pow(u, 1.1) * (s.fl ?? 12) * .95, R = Math.max(rx, rz) * 1.1 | 0;
    for (let x = 0; x <= R; x++) for (let z = -R - 1; z <= R; z++) {
      const q = Math.hypot((x + .5) / rx, (z + .5) / rz), t = .75 / Math.min(rx, rz); if (Math.abs(q - 1) > t) continue;
      const a = Math.atan2((z + .5) / rz, (x + .5) / rx) * 57.2958, m = (a - s.a) / (s.b - s.a), tap = s.tip ? Math.max(0, 1 - (y - s.lo) / s.tip) * .5 : 0; if (m < tap || m > 1 - tap) continue;
      const lo = s.lo + (s.cut ?? 0) * m; if (y < lo) continue; const wide = (s.b - s.a) / 57.3 * rx, d = Math.min((m - tap) * wide, (1 - tap - m) * wide);
      const edge = d < 1.05 || y < lo + 1.4; g.set(side > 0 ? x : -1 - x, y, z, edge ? (y < lo + 1.4 ? HI : ED) : glass(m * 9 + 40, y, u * 1.5 + .1, s.a + 90), edge ? 1 : 0);
    }
  }
  return g;
}
/** Stuha pozdĺž krivky: w = šírka zvislo, hrany svietia. */
function ribbon(g, pts, w) {
  const C = (i, t) => [0, 1, 2].map(k => { const p = [-1, 0, 1, 2].map(j => pts[Math.max(0, Math.min(pts.length - 1, i + j))][k]); return .5 * (2 * p[1] + (p[2] - p[0]) * t + (2 * p[0] - 5 * p[1] + 4 * p[2] - p[3]) * t * t + (3 * p[1] - p[0] - 3 * p[2] + p[3]) * t * t * t); });
  const n = pts.length - 1; for (let i = 0; i < n; i++) for (let t = 0; t < 1; t += .025) { const c = C(i, t), v = (i + t) / n, W = w * (1 - Math.pow(v, 4) * .5), tw = Math.cos(v * 4) * .3; for (let j = -W / 2; j <= W / 2; j += .5) { const e = Math.abs(j) > W / 2 - .7, x = Math.round(c[0] + j * tw * .5), y = Math.round(c[1] + j), z = Math.round(c[2] + j * tw); if (e || !g.has(x, y, z)) g.set(x, y, z, e ? (j < 0 ? HI : ED) : glass(v * 30, j + 20, .5 + v * .5, 4), e ? 1 : 0); } }
}
/** Črep: kosoštvorcová tenká platňa so svietiacou hranou. dx, dy = zošikmenie. */
function shard(g, cx, cy, cz, w, h, sk, dz = 0) {
  for (let x = -w; x <= w; x++) for (let y = -h; y <= h; y++) { const e = Math.abs(x) == w || Math.abs(y) == h; g.set(cx + x, cy + y + Math.round(x * sk), cz + Math.round(x * dz), e ? ED : glass(x + 20, y + 20, .7, 6), e ? 1 : 0); }
}
const mir = g => g.mirror();
/** Prívesok mory na hrudi. */
function sign(b, cy, k, col = HI) {
  for (let x = -9; x < 9; x++) for (let y = cy - 8; y <= cy + 6; y++) {
    const X = Math.abs(x + .5), Y = y - cy, z = front(x, Math.min(71, y)) + 1; if (z < 2) continue;
    const body = X < 1 && Y > -7 + X && Y < 2, w1 = X > 1.2 && X < 8 * k && Y < X * .5 + .9 && Y > X * .5 - 1.5 + Math.max(0, X - 5 * k) * .7, w2 = X > 1.2 && X < 5 * k && Y > -X * .8 - 2.4 && Y < -X * .5 - .9;
    if (body) b.set(x, y, z, WH, 1); else if (w1 || w2) b.set(x, y, z, col, 1);
  }
}
const both = f => [-1, 1].flatMap(f), nm = s => s < 0 ? 'r' : 'l', long = s => s < 0 ? 'right' : 'left';

/** Prvá podoba: Tieň v sklenenom plášti, polmesiac s morou na hrudi. */
export function astral_tien() {
  const b = trunk();
  sign(b, 57, .72);
  for (let x = -6; x < 6; x++) for (let y = 58; y < 70; y++) { const d = Math.hypot(x + .5, y - 65), e = Math.hypot(x + .5, y - 66.6); if (d < 4.6 && e > 4) b.set(x, y, front(x, y) + 1, HI, 1); }
  for (const y of [47, 43, 39]) b.box(-1, y, front(0, y) + 1, 0, y + 1, front(0, y) + 1, y > 40 ? HI : ED, 1);
  // Golier a cípy plášťa na hrudi
  b.fill(-13, 66, -10, 12, 74, 9, (x, y, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5), top = 73.6 - Math.max(0, X - 7) * .6; if (y > top || !torso(x, Math.min(y, 68), z, 2.6) || torso(x, Math.min(y, 68), z, 1.2)) return; if (z > 0 && X < 4.5) return; return y > top - 1 || (z > 0 && X < 5.6) ? [ED, 1] : glass(x + 30, y, .3, 4); });
  for (const s of [-1, 1]) for (let y = 50; y < 67; y++) for (let i = 0; i < 4; i++) { const x = s > 0 ? 5 + i : -6 - i, lo = 50 + i * 1.5; if (y < lo) continue; const e = i == 0 || i == 3 || y < lo + 1; b.set(x, y, front(x, y) + 2, e ? ED : GL[2], e ? 1 : 0); }
  const cover = (x, y, z) => { const X = Math.abs(x + .5); if (y == 92) return z < 7 || X > 5 ? 1 : 0; if (y == 73) return z < -6; if (z == 9) { const lo = X > 8 ? 76 : X > 6 ? 84 : 99; return y >= lo || y > 90 ? (y == lo ? 2 : 1) : 0; } const lo = z > 4 ? 77 : z > -1 ? 81 : z > -5 ? 74 : 73; return y < lo ? 0 : y == lo ? 2 : 1; };
  const h = head(cover, h => { for (const s of [-1, 1]) for (let i = 0; i < 5; i++) for (let j = 0; j < 2; j++) h.set(s < 0 ? -3 - i : 2 + i, 82 + j + (i > 2 ? 1 : 0), 9, j ? HI : WH, 1); });
  for (const s of [-1, 1]) for (const [z, d, y0, y1] of [[-6, 6, 78, 89], [1, 4, 82, 91]]) h.fill(s < 0 ? -12 : 11, y0, z, s < 0 ? -12 : 11, y1, z + d - 1, (x, y, c) => y == y0 || y == y1 || c == z || c == z + d - 1 ? [ED, 1] : GL[2]);
  const out = [part('head', 'head', [0, 72, 0], h), part('body', 'body', [0, 72, 0], b)];
  for (const s of [-1, 1]) {
    const g = arm(s, (o, y) => y == 50 || y == 49 ? 2 : 0, false);
    // Pláštik cez plece: tri vrstvy, každá dlhšia
    for (const [k, lo] of [[0, 58], [1, 46], [2, 34]]) for (let y = lo; y < 74; y++) for (let x = -2; x < 16; x++) for (let z = -13; z < 12; z++) { const o = x + .5, Z = Math.abs(z + .5), u = (74 - y) / 34, w = 6.4 - k * .5 + u * 6, d = 7 - k * .6 + u * 4, q = Math.max(o / w, Z / d, (Math.max(0, o) + Z) / (w + d - 2.6)), l2 = lo + (z + 13) * (k == 1 ? .5 : -.1) + (o < 2 ? 6 : 0); if (q > 1 || q < 1 - 1.15 / w || y < l2 || y > 73 - o * .55 || (z > 0 && o < k * 2)) continue; const e = y < l2 + 1.3 || y > 72 - o * .55; g.set(s > 0 ? x : -1 - x, y, z, e ? (y < l2 + 1.3 ? HI : ED) : glass(z + 30, y, u, k), e ? 1 : 0); }
    out.push(part('arm_' + nm(s), long(s) + '_arm', [s * 15, 66, 0], g.move(s * 15, 0, 0)));
    const l = new G(); l.fill(-5, 3, -5, 4, 36, 4, (x, y, z) => { const w = lerp(y, [[3, 3], [10, 3.8], [36, 4.8]]), X = Math.abs(x + .5), Z = Math.abs(z + .5); if (X > w || Z > w) return; return y == 13 ? [GL[3], 0] : y == 3 || (y < 12 && X > w - 1 && Z > w - 1) ? [ED, 1] : dark(x + z + 20, y, 2); }); l.box(-4, 3, 4, 3, 6, 7, BK[2]);
    out.push(part('leg_' + nm(s), long(s) + '_leg', [s * 5.7, 36, 0], l.move(s * 5, 0, 0)));
    out.push(part('skirt_' + nm(s), 'skirt_' + nm(s), [s * 6, 40, 0], strips(s, [{ a: 34, b: 86, hi: 42, lo: 8, cut: 10, fl: 8 }, { a: -30, b: 30, hi: 41, lo: 10, cut: -7, fl: 13 }, { a: -89, b: -34, hi: 42, lo: 4, cut: 10, fl: 12 }])));
  }
  const c = new G(); for (const s of [-1, 1]) c.add(strips(s, [{ a: -89, b: -58, hi: 70, lo: 12, cut: 9, r: 10, rz: 9.5, fl: 9 }, { a: -56, b: -24, hi: 70, lo: 24, cut: -9, r: 11, rz: 9.5, fl: 12 }]));
  out.push(part('cape', 'cape', [0, 71, -7], c));
  return out;
}

/** Druhá podoba: Hvezdár. Vznáša sa bez nôh, na hrudi slnko, po stranách dva svietiace oblúky. */
export function astral_hvezdar() {
  const out = [], b = trunk();
  // Trup prechádza do hrotu
  b.fill(-10, 2, -7, 9, 34, 6, (x, y, z) => { const w = 1.2 + y * .2, d = 1 + y * .13, X = Math.abs(x + .5), Z = Math.abs(z + .5); return X < w && Z < d && X + Z < w + d - .6 ? (hsh(x, y, z) > .985 ? [HI, 1] : dark(x + 30, y, 3)) : undefined; });
  for (const [x, y, q, r] of [[1, 47, -3, 42], [-2, 30, 2, 35]]) b.line([[x, y, front(x, Math.max(y, 35)) + 1], [q, r, front(q, Math.max(r, 35)) + 1]], ED, 1);
  for (let x = -11; x < 11; x++) for (let y = 48; y < 71; y++) { const d = Math.hypot(x + .5, y - 60.5), a = (Math.atan2(y - 60.5, x + .5) * 57.3 + 360) % 45, z = front(x, y) + 1; if (z < 1) continue; const c = d < 2 ? WH : d < 3.2 ? HI : d > 4.4 && d < 5.4 ? ED : d > 6.6 && d < 8 && a > 9 && a < 36 ? ED : (Math.abs(x + .5) < 1 || Math.abs(y - 60.5) < .6) && d < 10.5 && d > 5 ? HI : 0; if (c) { b.set(x, y, z, c, 1); if (d < 3.2) b.set(x, y, z + 1, c, 1); } else if (d < 9.5) b.set(x, y, z - 1, GL[d < 6 ? 2 : 1]); }
  // Bočné sklá na trupe a vznášajúce sa črepy na pleciach
  for (const s of [-1, 1]) { for (let y = 36; y < 60; y++) for (let z = -5; z < 6; z++) { const w = Math.ceil(lerp(y, [[34, 8.6], [45, 7.6], [58, 9.8]])), e = z == -5 || z == 5 || y == 59 || y < 37 + (z + 5) * .6; if (y >= 36 + (z + 5) * .6) b.set(s > 0 ? w : -1 - w, y, z, e ? ED : glass(z + 20, y, .5, 5), e ? 1 : 0); } }
  const sh = new G(); shard(sh, 14, 76, 3, 5, 2, -.35, -.3); shard(sh, 21, 73, 5, 5, 3, -.5, -.4); shard(sh, 27, 78, 0, 4, 3, -.6, -.5); shard(sh, 17, 77, -7, 4, 2, -.4, .3); b.add(sh).add(mir(sh));
  out.push(part('head', 'head', [0, 72, 0], head((x, y, z) => z == 9 ? (Math.abs(x + .5) > 9 || y == 92 || y == 73 ? 1 : 0) : 1, h => { for (const s of [-1, 1]) h.box(s < 0 ? -7 : 3, 83, 9, s < 0 ? -4 : 6, 84, 9, WH, 1); })), part('body', 'body', [0, 72, 0], b));
  for (const s of [-1, 1]) {
    out.push(part('arm_' + nm(s), long(s) + '_arm', [s * 15, 66, 0], arm(s, (o, y, z) => { const Z = Math.abs(z + .5); if (y > 60) return y > 70 || y == 61 || Z > 5.4 ? 2 : 1; if (y > 38 && y < 55) return y == 54 || y == 39 || (Math.abs(o) > 4.6 && Z > 4.6) ? 2 : 1; return 0; }, true).move(s * 15, 0, 0)));
    out.push(part('skirt_' + nm(s), 'skirt_' + nm(s), [s * 6, 48, 0], strips(s, [{ a: 14, b: 72, hi: 50, lo: 14, cut: 6, tip: 20, fl: 10 }, { a: -46, b: 10, hi: 50, lo: 20, cut: -4, tip: 18, fl: 14 }, { a: -89, b: -48, hi: 48, lo: 8, cut: 4, tip: 22, fl: 8 }, { a: 20, b: 88, hi: 26, lo: -5, tip: 24, r: 7, rz: 5.4, fl: -6 }])));
  }
  const h = new G(), R = 37; for (let x = 8; x <= 46; x++) for (let y = -34; y <= 34; y++) { const d = Math.hypot(x, y), a = Math.atan2(y, x) * 57.3; if (Math.abs(a) > 58) continue; const th = 1.7 * Math.cos(a / 58 * 1.45), k = pn(a + 90, 1, 13, 9, 2); if (Math.abs(d - R) < th) h.set(x, y + 74, -9, Math.abs(d - R) < th - .8 ? WH : HI, 1); else if (d > R + 2 && d < R + 6 && k > .52 && Math.abs(a) < 50) { const f = (a + 90) % 13, e = d < R + 3 || d > R + 5 || f < 1.8 || f > 11.2; h.set(x, y + 74, -9, e ? ED : GL[2], e ? 1 : 0); } else if (Math.abs(d - R - 9) < .6 && k < .3) h.set(x, y + 74, -9, ED, 1); }
  out.push(part('halo', 'halo', [0, 74, -9], h.add(mir(h))));
  return out;
}

/** Tretia podoba: Hmlovina. Telom tečie prúd hviezd, z pliec vejú stuhy, nohy sa rozpadajú na úlomky. */
export function astral_hmlovina() {
  const flow = (x, y, z) => { const k = stream(z < 0 ? -x : x, y, z < 0 ? 2 : 0); return Math.abs(z + .5) > 3 && k ? (k == 2 ? [hsh(x, y, z) > .7 ? HI : ED, 1] : GL[2]) : hsh(x, y, z + 4) > .985 ? [HI, 1] : pn(x + 30, y, 4, 6, 8) > .72 ? GL[0] : undefined; };
  const out = [], b = trunk(flow);
  for (let y = 0; y < 34; y++) for (let x = -10; x < 10; x++) for (let z = -7; z < 7; z++) { const w = 3 + y * .17, d = 2 + y * .1, X = Math.abs(x + .5), Z = Math.abs(z + .5); if (X > w || Z > d || X + Z > w + d - 1) continue; if (y < 22 && hsh(x >> 1, y >> 1, z >> 1) > (y + 3) / 22) continue; const c = flow(x, y, z) ?? (y < 14 ? GL[1 + (y & 1)] : dark(x + 30, y, 3)); Array.isArray(c) ? b.set(x, y, z, c[0], c[1]) : b.set(x, y, z, c); }
  for (let i = 0; i < 34; i++) { const a = hsh(i, 1, 1) * 6.28, r = 4 + hsh(i, 2, 1) * 9, y = -4 + hsh(i, 3, 1) * 30, s = hsh(i, 4, 1) > .6 ? 1 : 0, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r * .8); b.box(x, y, z, x + s, y + s, z + s, i % 3 ? ED : GL[3], i % 3 ? 1 : 0); }
  sign(b, 62, 1.12); b.fill(-2, 66, 8, 1, 70, 8, (x, y) => Math.abs(x + .5) + Math.abs(y - 68) < 2.2 ? [HI, 1] : undefined);
  // Sklenené obrysy trupu
  for (const s of [-1, 1]) for (let y = 34; y < 70; y++) { const w = Math.ceil(lerp(y, [[34, 8.6], [45, 7.6], [58, 9.8], [66, 10.5], [70, 10]])); for (const z of [-3, -2, -1, 0, 1, 2, 3]) { const e = Math.abs(z) == 3 || y == 34 || y == 69; b.set(s > 0 ? w : -1 - w, y, z, e ? ED : glass(z + 20, y, .4, 7), e ? 1 : 0); } }
  const cover = (x, y, z) => { const X = Math.abs(x + .5); if (z == 9) return X > 9 || y == 92 || y == 73 ? 1 : X + Math.abs(y - 82.5) > 13.6 ? 1 : 0; return 1; };
  const h = head(cover, h => { for (const s of [-1, 1]) for (let i = 0; i < 6; i++) { const x = s < 0 ? -2 - i : 1 + i, y = 81 + Math.round(i * .6), t = i > 0 && i < 5 ? 1 : 0; h.box(x, y, 9, x, y + t, 9, i > 1 && i < 4 ? WH : HI, 1); } });
  h.fill(-10, 74, -10, 9, 91, 8, (x, y, z) => { if (Math.abs(x + .5) < 9 || !h.has(x, y, z)) return; const k = Math.abs(Math.sin(y * .33) * 5 - z); return k < .9 ? [HI, 1] : k < 2.4 ? GL[3] : undefined; });
  out.push(part('head', 'head', [0, 72, 0], h), part('body', 'body', [0, 72, 0], b));
  for (const s of [-1, 1]) {
    const a = arm(s, (o, y, z) => { const Z = Math.abs(z + .5); return y < 40 ? 0 : Math.abs(stream(z, y, 1)) == 2 ? 2 : (Math.abs(o) > 4.4 && Z > 4.4) || y == 40 || y == 71 ? 2 : (o > 0 || y < 56) ? 1 : 0; }, true); out.push(part('arm_' + nm(s), long(s) + '_arm', [s * 15, 66, 0], a.move(s * 15, 0, 0)));
    const r = new G(); ribbon(r, [[4, 72, 5], [13, 73, 3], [22, 62, -6], [33, 57, -10], [38, 46, -8], [34, 34, -12]], 9); ribbon(r, [[6, 71, -8], [12, 60, -12], [19, 44, -15], [32, 36, -14], [35, 24, -12]], 9); ribbon(r, [[3, 66, -8], [7, 48, -14], [16, 28, -17], [12, 14, -18], [21, 4, -16]], 8);
    out.push(part('ribbon_' + nm(s), 'ribbon_' + nm(s), [s * 8, 70, -5], s > 0 ? r : mir(r)));
    out.push(part('skirt_' + nm(s), 'skirt_' + nm(s), [s * 6, 40, 0], strips(s, [{ a: -20, b: 58, hi: 42, lo: 16, cut: 8, fl: 5 }, { a: -89, b: -26, hi: 42, lo: 14, cut: 8, fl: 5 }])));
  }
  const H = new G(); shard(H, -17, 98, 1, 5, 2, .7, .2); shard(H, 13, 101, -2, 4, 3, -.8, .2); shard(H, 20, 80, 3, 5, 3, .6, -.3); shard(H, -21, 86, 0, 2, 4, -.4); shard(H, 21, 94, -3, 2, 3, -.5); shard(H, 3, 99, -8, 3, 1, -.3); for (let i = 0; i < 12; i++) { const a = i / 12 * 6.28 + hsh(i, 1, 5), r = 17 + hsh(i, 2, 5) * 9, x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r * .5), y = 80 + Math.round(hsh(i, 3, 5) * 24); H.box(x, y, z, x + (i & 1), y + (i & 1), z, i % 3 ? ED : HI, 1); }
  out.push(part('halo', 'halo', [0, 82, 0], H));
  return out;
}
