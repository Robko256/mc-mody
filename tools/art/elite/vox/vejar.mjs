// Páví vejár (rebrá sa otvárajú každé zvlášť), koleso z pierok za chrbtom a jedno pierko.
import { G } from './vox.mjs';
import { pero, ak } from './argos.mjs';
const SI = '#cfcde0', SD = '#8582a0', GO = '#e2b45c', GD = '#a5742e', NV = '#0d1536';
export const RIB = 11;
/** Rebro: tmavá čepeľ so zlatou hranou a pávie pero s okom na konci. */
function rebro(L, W, k) { const g = new G(); for (let y = 0; y < 17; y++) { const w = 1.2 + y * .13; for (let x = -Math.round(w); x <= Math.round(w); x++) { const e = Math.abs(x) >= Math.round(w); g.set(x, y, 0, e ? GO : x == 0 && y > 3 ? SI : NV, e || x == 0 ? 2 : 0); g.set(x, y, -1, NV); } } for (const v of pero(L, W, 0)) { const y = 14 + v.y; if (y < 17 && Math.abs(v.x) > 2) continue; g.set(v.x, y, 0, v.c, v.o); g.set(v.x, y, -1, v.c, v.o); } return g; }
export function vejar() { const h = new G(); // rukoväť: strieborná s modrým kameňom a krídelkami akumy
  h.fill(-2, -13, -2, 1, 0, 1, (x, y) => y == -13 || y == -5 ? GO : (y & 3) == 0 ? SD : SI); h.fill(-1, -16, -1, 0, -14, 0, () => GO);
  for (let x = -8; x < 8; x++) for (let y = -4; y < 8; y++) { const X = Math.abs(x + .5), w = y > 1 ? 7.6 - Math.abs(y - 5) * 1.1 : 5 - Math.abs(y + 1) * 1; if (X > w) continue; const e = X > w - 1.1, d = Math.hypot(x + .5, y - 1.5); const c = d < 1.6 ? ['#9cc4ff', 1] : d < 3 ? ['#2f6bff', 1] : d < 4 ? [GO, 2] : e ? [SI, 2] : [NV, 0]; for (const z of [6, 7]) h.set(x, y, z, c[0], c[1]); h.set(x, y, -7, e ? SI : NV, e ? 2 : 0); }
  h.fill(-2, 0, -6, 1, 3, 5, () => GD);
  const P = [{ name: 'body', pivot: [0, 0, 0], g: h }]; for (let i = 0; i < RIB; i++) { const p = i - (RIB - 1) / 2; P.push({ name: 'r' + i, pivot: [0, 1, 0], g: rebro(31 - Math.abs(p) * .8, 6, i) }); } return P; }
/** Koleso: dva rady dlhých pierok, korene má za chrbtom. */
export function koleso() { const P = [{ name: 'body', pivot: [0, 0, 0], g: new G() }]; [[15, 78, 8.6], [12, 56, 7.4]].forEach(([n, L, W], k) => { for (let i = 0; i < n; i++) { const g = new G(); for (const v of pero(L, W, 0)) { g.set(v.x, v.y, 0, v.c, v.o); g.set(v.x, v.y, -1, v.c, v.o); } P.push({ name: 'k' + k + '_' + i, pivot: [0, 0, 0], g }); } }); return P; }
/** Pierko, ktoré vyletí z vejára: žiari kráľovsky modro. */
export function pierko() { const g = new G(); for (const v of pero(26, 5, 0)) { g.set(v.x, v.y - 13, 0, v.c, 1); } return [{ name: 'body', pivot: [0, 0, 0], g }]; }

/** Akuma, ktorou letí sám Argos: krídla s krivkou zo schválenej mory, telo pozdĺž osi z, hlava dopredu. */
export function letka() { const C = { 1: ['#dcbcff', 1], 2: ['#7a3fe0', 1], 3: ['#a55fff', 1], 4: ['#f6ecff', 1], 5: ['#07050c', 0], 9: ['#1a1130', 0] }, P = [], b = new G(), H = 50, W = 30;
  for (let z = -16; z < 12; z++) { const r = z > 6 ? 2.6 : z > -2 ? 3.2 : 2.4 * (1 - (-2 - z) / 18) + .7; for (let x = -4; x < 4; x++) for (let y = -4; y < 4; y++) if (Math.hypot(x + .5, y + .5) < r) b.set(x, y, z, z < -1 && (z & 3) == 0 ? '#a55fff' : z > 6 ? '#2a1a48' : '#120b20', z < -1 && (z & 3) == 0 ? 1 : 0); }
  for (const s of [-1, 1]) { b.fill(s > 0 ? 1 : -2, 1, 11, s > 0 ? 1 : -2, 1, 11, () => ['#ffffff', 1][0], 1); b.set(s > 0 ? 1 : -2, 1, 12, '#f6ecff', 1); b.set(s > 0 ? 1 : -2, 0, 12, '#f6ecff', 1); for (let i = 0; i < 11; i++) { const x = Math.round((1 + i * .75) * s - (s < 0 ? 1 : 0)), y = 2 + Math.round(i * .55); b.set(x, y, 11 + Math.round(i * .7), '#c79bff', 1); if (i > 2 && i % 2) b.set(x, y - 1, 11 + Math.round(i * .7), '#7a3fe0', 1); } }
  P.push({ name: 'body', bone: 'body', pivot: [0, 0, 0], g: b });
  for (const s of [-1, 1]) { const g = new G(); for (let X = 0; X < W; X++) for (let q = 0; q < H; q++) { const k = ak(X + .5, (q + .5) / H, W, H); if (!k) continue; const x = s > 0 ? 2 + X : -3 - X, [c, o] = C[k]; g.set(x, 0, 16 - q, c, o); } P.push({ name: s > 0 ? 'wing_l' : 'wing_r', bone: s > 0 ? 'wing_l' : 'wing_r', pivot: [2 * s, 0, 0], g }); }
  return P; }
