// Kostým Argosa (schválený 26. 12.): maska, oblek, plášť z pierok s akumou na podšívke. 3 kocky na bod.
import { G, hsh, mix } from './vox.mjs';
import { mask, front, torso } from './founder.mjs';
export const SI = '#cfcde0', SD = '#8582a0', GO = '#e2b45c', GD = '#a5742e', V = ['#0e0a17', '#151022', '#1d162f', '#2f2350'], VI = '#a55fff', VH = '#dcbcff', VD = '#6a34c8', BL = '#5f94ff';
const seg = (px, py, a, b) => { const dx = b[0] - a[0], dy = b[1] - a[1], t = Math.max(0, Math.min(1, ((px - a[0]) * dx + (py - a[1]) * dy) / (dx * dx + dy * dy || 1))); return Math.hypot(px - a[0] - dx * t, py - a[1] - dy * t); };
const line = (x, y, p) => { let m = 99; for (let i = 0; i < p.length - 1; i++) m = Math.min(m, seg(x, y, p[i], p[i + 1])); return m; };
const inside = (x, y, p) => { let c = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > y) != (p[j][1] > y) && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) c = !c; return c; };
// krivka krídla akumy, tá istá ako na schválenej more
const CW = [[0, .3], [.06, .5], [.16, .82], [.27, 1], [.36, .97], [.44, .74], [.5, .56], [.56, .62], [.68, .78], [.78, .74], [.88, .5], [.95, .3], [1, .12]], cw = t => { if (t < 0 || t > 1) return 0; for (let i = 1; i < CW.length; i++) if (t <= CW[i][0]) { const [a, b] = CW[i - 1], [c, d] = CW[i]; return b + (d - b) * (t - a) / (c - a); } return 0; };
/** Kresba akumy v ľubovoľnej veľkosti: X od stredu von, t zhora nadol (0–1), W šírka v kockách, H výška. */
export const ak = (X, t, W, H) => { const w = cw(t) * W; if (X > w) return 0; const y = t * 48, x = X / W * 26, e = Math.min(Math.hypot(x - 18, y - 13) / 4.6, Math.hypot(x - 13, y - 34) / 4); if (w - X < 1.3 || t * H < 1 || (1 - t) * H < 1.2 || cw(t - 1.2 / H) * W < X || cw(t + 1.2 / H) * W < X) return 1; if (e < .34) return 4; if (e < .7) return 5; if (e < 1) return 3; return Math.abs((Math.atan2(y - 4, x + 1) * 3.4) % 1) < .06 + .7 / Math.hypot(x, y - 4) ? 2 : 9; };
/** Pávie pero s okom: koreň hore v (0,0), hrot dole v dĺžke L. Vráti body {x, y, c, o}. */
export function pero(L, W, bend) { const P = new Map(), put = (x, y, c, o = 0) => P.set(Math.round(x) + ',' + Math.round(y), { x: Math.round(x), y: Math.round(y), c, o }), R = W * .92, cy = L - R * 1.05;
  for (let y = 0; y <= L; y++) for (let x = -Math.ceil(W); x <= W; x++) { const t = y / L, w = y > cy ? Math.sqrt(Math.max(0, 1 - ((y - cy) / (L - cy)) ** 2)) * W : W * (.45 + .55 * Math.pow(y / cy, .6)); if (Math.abs(x) > w + .1) continue; const d = Math.hypot(x / (R * .82), (y - cy) / R), b = Math.floor((y + Math.abs(x) * 1.2) / 2.2) % 2, e = Math.abs(x) > w - 1.1;
    const c = d < .26 ? '#070b1c' : d < .5 ? [BL, 1] : d < .7 ? '#1a3fd0' : d < .92 ? GO : x == 0 ? '#c9a566' : mix(b ? '#1636a8' : '#1c45cf', '#0a1646', (1 - t) * .55 + (e ? .35 : 0)); put(x + bend * L * t * t, y, ...(Array.isArray(c) ? c : [c])); } return [...P.values()]; }

function hlava() { const h = new G(), sh = (a, b, s) => V[[0, 1, 1, 2][Math.floor(hsh(Math.floor(a / 7), Math.floor(b / 9), s) * 4)]];
  h.fill(-10, 73, -10, 9, 92, 9, (x, y, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5); if ((X > 9 && Z > 9) || (y > 91 && (X > 8.5 || Z > 8.5)) || (y < 75 && z > 7 && X > 7)) return; return sh(x + 40, y, z > 8 ? 1 : 2); });
  // tvár ostáva jeho pôvodná maska, len s čistejším striebrom a užšími očami
  for (const v of mask().find(p => p.name == 'head').g.m.values()) if (v.z >= 9 && v.y > 72) h.set(v.x, v.y, v.z, { '#aba7be': SI, '#757088': SD, '#1a1621': V[0], '#221d2b': V[1], '#2a2435': V[1], '#362e45': V[2] }[v.c] ?? v.c, v.o);
  // krídla masky pokračujú po spánkoch dozadu
  const S1 = [[10, 91.4], [2, 91], [-7, 88], [-1, 85.6], [-5, 81.6], [3, 81], [10, 84.6]]; for (let z = -9; z < 10; z++) for (let y = 74; y < 93; y++) { const l = line(z, y + .5, [...S1, S1[0]]) < .55, on = inside(z, y + .5, S1), e = Math.hypot(z - 1, y - 87.4); if (l || on) for (const x of [-11, 10]) h.set(x, y, z, l ? SI : e < 1 ? '#f3e6ff' : e < 2.4 ? VI : '#22163c', l ? 2 : e < 2.4 ? 1 : 0); }
  
  for (let x = -9; x < 9; x++) for (let y = 74; y < 92; y++) { const k = ak(Math.abs(x + .5), (91 - y) / 17, 9, 17); if (k && k != 9 && k != 5) h.set(x, y, -11, k == 1 ? SD : k == 4 ? '#f3e6ff' : k == 3 ? VI : VD, k == 1 ? 2 : k > 2 ? 1 : 0); }
  h.fill(-6, 68, -6, 5, 73, 4, () => V[0]); return { name: 'head', bone: 'head', pivot: [0, 72, 0], g: h }; }

/** Plášť: vonku pávie perá, zvnútra žiariaca akuma. */
function plast() { const g = new G(), top = new Map(), rows = [[5, 45, 11.4, 46, 7.4], [6, 37, 9, 54, 6.6], [5, 28, 8, 62, 5.8], [4, 19, 7, 70, 5]];
  rows.forEach(([n, L, gap, y0, W], k) => { for (let i = 0; i < n; i++) { const p = i - (n - 1) / 2, a = p * (.085 - k * .012), ca = Math.cos(a), sa = Math.sin(a); for (const v of pero(L - Math.abs(p) * 2.4, W, p * .012)) for (const dx of [0, .5]) { const X = Math.round(p * gap + v.x * ca + v.y * sa + dx), Y = Math.round(y0 - v.y * ca + v.x * sa); if (Y < 1 || Y > 71) continue; const e = top.get(X + ',' + Y), K = k + (i % 2 ? .4 : 0) - Math.abs(p) * .01; if (!e || e.k < K) top.set(X + ',' + Y, { X, Y, c: v.c, o: v.o, k: K }); } } });
  for (const v of top.values()) { let q = 0; for (let dx = -2; dx <= 2; dx++) for (let dy = 0; dy <= 2; dy++) { const e = top.get((v.X + dx) + ',' + (v.Y + dy)); if (e && e.k > v.k) q = Math.max(q, 3 - Math.max(Math.abs(dx), dy)); } v.q = q; } for (const v of top.values()) if (v.q) { v.c = mix(v.c, '#030614', v.q * .28); if (v.q > 1) v.o = 0; }
  const zz = (X, Y, k) => Math.round(-11.5 - Math.pow((71 - Y) / 70, 1.6) * 8 - k * .7 + Math.pow(Math.abs(X) / 30, 3) * 7); const C = { 1: [VI, 1], 2: ['#4c229a', 3], 3: [VD, 1], 4: ['#f3e6ff', 1], 5: ['#07050c', 0], 9: ['#150e26', 0] };
  for (const v of top.values()) { const z = zz(v.X, v.Y, v.k); g.set(v.X, v.Y, z, v.c, v.o); for (let q = z + 1; q <= zz(v.X, v.Y, 0) + 1; q++) if (!g.has(v.X, v.Y, q)) g.set(v.X, v.Y, q, '#070d24'); }
  for (const v of top.values()) { const no = [[1, 0], [-1, 0], [0, -1]].some(([a, b]) => !top.has((v.X + a) + ',' + (v.Y + b))), k = no ? 1 : ak(Math.abs(v.X + .5), (70 - v.Y) / 68, 25, 68), z = zz(v.X, v.Y, 0) + 2, dd = Math.hypot(Math.abs(v.X + .5) - 19, v.Y - 21), [c, o] = !no && dd < 5 ? (dd < 1.4 ? C[4] : dd < 3.2 ? C[5] : dd < 4.4 ? C[3] : C[5]) : C[k] ?? ['#0d0918', 0]; g.set(v.X, v.Y, z, c, o); }
  return { name: 'cape', bone: 'cape', pivot: [0, 71, -7], g }; }

export function kostym() { const P = mask().filter(p => !['cape', 'head'].includes(p.name)), M = { '#2e1833': V[0], '#3b2142': V[1], '#472950': V[2], '#5b3567': V[3], '#7a3cb8': GO, '#5b2c8a': '#1a3fd0', '#aba7be': SI, '#757088': SD };
  for (const p of P) for (const v of p.g.m.values()) v.c = M[v.c] ?? v.c;
  const f = n => P.find(p => p.name == n).g, B = f('body');
  for (const v of [...B.m.values()]) if (v.x >= -8 && v.x <= -2 && v.y >= 64 && v.y <= 72 && v.z >= 9 && v.o != 1) B.set(v.x, v.y, v.z, null);
  // brošňa: kameň drží strieborná akuma, na lemoch saka zlatá niť
  for (let x = -11; x < 11; x++) for (let y = 55; y < 70; y++) { const X = Math.abs(x + .5), k = ak(X, (69.5 - y) / 15, 10.5, 15); if (!k || X < 2) continue; const z = front(x, y) + 3; B.set(x, y, z, k == 1 ? SI : k == 3 || k == 4 ? VI : '#2a1b48', k == 1 ? 2 : k == 3 || k == 4 ? 1 : 0); B.set(x, y, z - 1, V[0]); }
  // šosy: žilky a oči akumy na spodnom leme
  for (const n of ['skirt_r', 'skirt_l']) { const g = f(n), out = {}; for (const v of g.m.values()) { const a = Math.atan2(v.z + .5, Math.abs(v.x + .5)), r = Math.hypot(v.x + .5, v.z + .5), k = Math.round(a * 14) + ',' + v.y; if (!out[k] || out[k].r < r) out[k] = { r, v, a }; }
    for (const { v, a, r } of Object.values(out)) { if (v.o) continue; const s = a * r, d = Math.min(Math.hypot(s - 9, v.y - 25), Math.hypot(s + 9, v.y - 24)); if (d < 1) { v.c = '#dcbcff'; v.o = 1; } else if (d < 2) v.c = '#07050c'; else if (d < 3) { v.c = VD; v.o = 1; } else if (v.y < 36 && Math.abs(((a * 5.2) % 1 + 1) % 1 - .5) < .09) { v.c = '#4c229a'; v.o = 3; } } }
  // lakte: zlatý a modrý prúžok nad manžetou
  for (const n of ['arm_r', 'arm_l']) for (const v of f(n).m.values()) if (v.y == 49) { v.c = GO; v.o = 2; } else if (v.y == 48 || v.y == 47) v.c = '#1a3fd0';
  // golier: vysoké perá za hlavou, oči do vejára
  const N = 7; for (let i = 0; i < N; i++) { const p = i - (N - 1) / 2, a = p * .36, L = 27 - Math.abs(p) * 1.6; for (const v of pero(L, 5.6, 0)) for (const q of [0, .5]) { const X = Math.round(p * 1.9 + v.x * Math.cos(a) + v.y * Math.sin(a) + q), Y = Math.round(69 + v.y * Math.cos(a) - v.x * Math.sin(a)), z = -12 - (i % 2 ? 2 : 0) - Math.round(Math.max(0, Y - 78) * .12); const e = B.get(X, Y, z); B.set(X, Y, z, v.c, v.o); B.set(X, Y, z - 1, v.c, v.o); } }
  P.push(hlava(), plast()); return P; }
