// Nekromant podľa schváleného návrhu (docs/magic/elite/necromancer.md, artefakt „REALMS Nekromant“): tie isté kocky ako v návrhu,
// rozdelené na časti tela. Mierka 2 kocky na 1 bod modelu hráča (chodidlá 0, bedrá 24, krk 48), tvár do +z, pravá ruka v −x.
import { G, hsh } from './vox.mjs';
const IR = '#4f525e', ID = '#30323c', IL = '#959aab', BO = '#d8ccb0', BD = '#a39678', CL = '#2a2634', CK = '#1b1822', SI = '#a9adbb';
export const PAL = { karmin: { g: '#ff3344', g2: '#ffa29a', d: '#7d0f1e', cl: '#5c1220' }, tyrkys: { g: '#2fe0dc', g2: '#b4fff6', d: '#0d5a66', cl: '#0f4550' } };
/** Elipsoid; fn = ďalšia podmienka (x, y, z, vzdialenosť). */
const ell = (g, X, Y, Z, rx, ry, rz, col, o, fn) => { for (let x = Math.floor(X - rx); x <= X + rx; x++) for (let y = Math.floor(Y - ry); y <= Y + ry; y++) for (let z = Math.floor(Z - rz); z <= Z + rz; z++) { const v = ((x - X) / rx) ** 2 + ((y - Y) / ry) ** 2 + ((z - Z) / rz) ** 2; if (v <= 1 && fn(x, y, z, v)) g.set(x, y, z, col(x, y, z), o); } };
const part = (name, bone, pivot, g) => ({ name, bone, pivot, g });

function leg(X) {
  const g = new G();
  g.box(X, 0, -5, X + 7, 2, 6, '#25222c'); g.box(X, 3, -4, X + 7, 23, 3, (x, y) => y == 12 || y == 13 ? IL : y < 12 ? '#292631' : '#1a1820');
  g.box(X + 1, 4, 4, X + 6, 13, 4, (x, y) => y > 11 ? IL : x - X < 3 ? IR : ID, 2); g.box(X + 2, 8, 5, X + 4, 15, 5, IL, 2); g.box(X, 0, 7, X + 7, 1, 7, IR, 2);
  return g;
}
function arm(px) {
  const g = new G(), a = { set: (x, y, z, c, o) => g.set(x + px, y + 45, z, c, o), box: (x, y, z, X, Y, Z, c, o) => { for (let i = x; i <= X; i++) for (let j = y; j <= Y; j++) for (let k = z; k <= Z; k++) a.set(i, j, k, typeof c == 'function' ? c(i, j, k) : c, o); } };
  for (let y = -22; y < 3; y++) { const w = 4 + (y < -8 ? (-8 - y) * .13 : 0); for (let x = -Math.round(w); x < w; x++) for (let z = -Math.round(w); z < w; z++) { const o = Math.max(Math.abs(x + .5), Math.abs(z + .5)); if (y < -19 && o < w - 1.2) continue; a.set(x, y, z, y == -22 || y == -20 ? SI : Math.sin((x + z) * 1.2) > .4 ? '#3a3447' : CL); } }
  a.box(-3, -26, -3, 2, -17, 2, (x, y) => y < -22 ? BO : ID); a.box(-3, -22, -3, 2, -22, 2, IL, 2);
  for (let i = 0; i < 4; i++) { const x = Math.trunc(-3 + i * 1.6); a.box(x, -30, 2, x, -26, 2, i % 2 ? BD : BO); a.box(x, -30, -1, x, -30, 2, BO); } a.box(-4, -27, -2, -4, -25, 1, BD);
  return g;
}
function necro(P) {
  const coat = [new G(), new G()], b = new G(), h = new G(), cape = new G();
  // Kabát: vpredu otvorený, riasený, so striebornou lemovkou
  const fold = (x, z) => Math.sin(Math.atan2(z, x) * 13), cl = f => f > .55 ? '#3a3447' : f > -.3 ? CL : CK;
  for (let y = 2; y < 27; y++) { const w = 9 + (27 - y) * .36, d = 6 + (27 - y) * .32; for (let x = -Math.ceil(w); x <= w; x++) for (let z = -Math.ceil(d); z <= d; z++) { const q = Math.abs(x / w) ** 3 + Math.abs(z / d) ** 3; if (q > 1 || q < .62) continue; const op = (26 - y) * .3 + 1.5; if (z > 0 && Math.abs(x) < op) continue; const F = fold(x, z); if (y < 2 + Math.floor((F + 1) * 1.6)) continue; const tr = (z > 0 && Math.abs(x) < op + 1.3) || y == 5 + Math.floor((F + 1) * .8); coat[x < 0 ? 0 : 1].set(x, y, z, tr ? SI : cl(F)); } }
  // Trup, klopy, rebrá ako brnenie a kryštál
  b.box(-8, 24, -5, 7, 47, 4, (x, y) => y < 28 ? '#17141c' : Math.abs(x + .5) < 2 ? '#100e14' : CL);
  for (let y = 27; y < 48; y++) { const e = Math.round((y - 27) * .22) + 2; for (const s of [-1, 1]) { const X = s < 0 ? -1 - e : e; b.set(X, y, 5, SI); for (let i = 1; i < 3; i++) b.set(X + s * i, y, 5, i == 1 ? '#3a3345' : '#2b2634'); } }
  for (let k = 0; k < 4; k++) for (let i = 0; i < 6 - (k == 3 ? 1 : 0); i++) { const y = 42 - k * 4 - Math.round(i * i * .09); for (const s of [-1, 1]) { const X = s < 0 ? -2 - i : 1 + i; b.set(X, y, 6, i > 4 ? BD : BO); if (i < 4) b.set(X, y - 1, 6, BD); } }
  b.box(-1, 28, 5, 0, 44, 6, BO); b.box(-3, 38, 6, 2, 44, 7, (x, y) => Math.abs(x + .5) + Math.abs(y - 41) < 4 ? IL : undefined, 2); b.box(-2, 39, 8, 1, 43, 8, (x, y) => Math.abs(x + .5) + Math.abs(y - 41) < 2.6 ? (y > 41 ? P.g2 : P.g) : undefined, 1);
  // Opasok, reťaz a kľúče od ciel
  b.box(-9, 24, -6, 8, 26, 5, (x, y) => y == 25 ? IR : ID, 2); b.box(-3, 23, 6, 2, 27, 6, IL, 2); b.box(-2, 24, 7, 1, 26, 7, ID, 2);
  for (let i = 0; i < 9; i++) b.set(4 + i * .5, 23 - Math.round(Math.sin(i / 8 * 3.1) * 3), 8, i % 2 ? IL : IR, 2);
  for (const [x, l] of [[8, 8], [10, 10], [12, 7]]) { b.box(x, 22 - l, 9, x, 22, 9, IL, 2); b.box(x, 22 - l, 9, x + 1, 23 - l, 9, IL, 2); b.set(x + 1, 25 - l, 9, IL, 2); b.box(x - 1, 21, 9, x + 1, 23, 9, IR, 2); }
  // Plášť vzadu
  for (let y = 1; y < 48; y++) { const u = (47 - y) / 46, w = 11 + u * 10, z0 = -7 - u * u * 9; for (let x = -Math.round(w); x <= w; x++) { const F = Math.sin(x * .9), z = z0 - F * .9 + Math.abs(x) * .12 * (1 - u); if (y < 1 + Math.abs(Math.sin(x * 1.7)) * 5) continue; const n = Math.abs(x), e = w - n < 1.4, z1 = Math.round(z); cape.set(x, y, z1, e ? SI : F > .4 ? '#383245' : F < -.5 ? CK : CL); cape.set(x, y, z1 + 1, e ? SI : F > 0 ? P.cl : P.d); if (y > 8 && y < 14 && ((n + y) % 9 == 0 || (n - y + 90) % 9 == 0)) cape.set(x, y, z1 - 1, SI); } }
  // Náramenníky v troch vrstvách s kostenými hrotmi
  for (const s of [-1, 1]) for (let k = 0; k < 3; k++) { const cy = 47 - k * 3.4; ell(b, s * (10.5 + k * 1.8) - .5, cy, -.5, 7.4 - k * .3, 5, 8.2 - k * .5, (x, y, z) => y < cy + .5 ? SI : hsh(x >> 1, y, z >> 1) > .75 ? '#3b3d49' : '#2a2b35', 2, (x, y, z, v) => v > .55 && y >= cy - 1 && (s > 0 ? x > 5 : x < -6)); }
  for (const s of [-1, 1]) for (let i = 0; i < 8; i++) { const w = i < 3 ? 1 : 0, X = Math.round(s * (13 + i * .7) - .5); b.box(X - w, 51 + i, -1 - w, X + w, 51 + i, w, i > 5 ? BO : BD); }
  // Golier
  for (let y = 46; y < 58; y++) { const w = 9 + (y - 46) * .55; for (let x = -Math.round(w); x <= w - 1; x++) { const z = Math.round(-7 - (y - 46) * .3 + Math.max(0, Math.abs(x + .5) - 6) * .9); if (y > 52 && Math.abs(x + .5) < 11) continue; /* za kapucňou končí nižšie, aby pri záklone neprerazil */ b.set(x, y, z, y >= 54 ? SI : '#1a1720'); b.set(x, y, z + 1, P.cl); } }
  // Hlava: tma pod kapucňou a kostená polmaska so svietiacimi očami
  h.box(-8, 48, -8, 7, 63, 6, '#0a090c');
  ['................', '.....######.....', '...##########...', '..############..', '..#+########+#..', '.##..######..##.', '.#....####....#.', '.#....#..#....#.', '.##..+#..#+..##.', '..####....####..', '...##########...', '....#.#..#.#....', '....#.#..#.#....'].forEach((r, j) => [...r].forEach((c, i) => { if (c == '.') return; const y = 63 - j, x = i - 8; h.set(x, y, 7, c == '+' ? BD : '#ded4bc'); if ((j == 4 || j == 3) && i > 1 && i < 14) h.set(x, y, 8, '#e8dfc8'); if ((j == 8 || j == 9) && (i < 5 || i > 10)) h.set(x, y, 8, '#cdc1a3'); }));
  for (const s of [-1, 1]) for (let i = 0; i < 3; i++) h.set(s < 0 ? -3 - i : 2 + i, 56 + (i > 1 ? 1 : 0), 7, P.g2, 1);
  for (let y = 46; y < 70; y++) for (let z = -13; z <= 10; z++) for (let x = -11; x <= 10; x++) { const X = Math.abs(x + .5), top = y > 58 ? (y - 58) / 10.5 : 0, w = 10.6 * Math.sqrt(Math.max(0, 1 - top * top)), zb = -11 - (y > 56 ? (y - 56) * .18 : 0), zf = y > 60 ? 10 - (y - 60) * .35 : 9; if (X > w || z < zb || z > zf || (X < w - 1.7 && z > zb + 1.8 && y < 66.2) || (z > 6 && X < 8.6 && y < 64.6 - (X > 6 ? 2 : 0))) continue; h.set(x, y, z, z >= Math.floor(zf) ? SI : Math.sin(z * .8 + y * .25) > .5 ? '#383245' : CL); }
  // Železná koruna
  for (const [x, l] of [[-10, 11], [-7, 8], [-4, 12], [0, 17], [4, 12], [7, 8], [10, 11]]) { const z = Math.round(9 - Math.abs(x) * .35), X = x > 0 ? x - 1 : x, y0 = 63 - Math.round(Math.abs(x) * .12); for (let i = 0; i < l; i++) { const w = i < 3 ? 1 : 0; h.box(X - w, y0 + i, z, X + w, y0 + i, z + (i < l * .5 ? 1 : 0), i > l - 3 ? '#c2c7d6' : i % 4 == 0 ? IL : '#3a3c48', 2); } }
  h.box(-11, 61, 8, 10, 63, 9, (x, y, z) => Math.abs(x + .5) > 10 && z > 8 ? undefined : y == 62 ? IR : IL, 2);
  for (const X of [-12, 11]) { h.box(X, 61, -6, X, 63, 8, (x, y) => y == 62 ? IR : IL, 2); for (const z of [2, -4]) for (let i = 0; i < 8; i++) h.set(X, 64 + i, z, i > 5 ? '#c2c7d6' : '#3a3c48', 2); }
  h.box(-2, 60, 10, 1, 64, 10, (x, y) => Math.abs(x + .5) + Math.abs(y - 62) < 3 ? P.g : undefined, 1);
  return [part('head', 'head', [0, 48, 0], h), part('body', 'body', [0, 48, 0], b), part('arm_r', 'right_arm', [-10, 44, 0], arm(-13)), part('arm_l', 'left_arm', [10, 44, 0], arm(13)),
    part('leg_r', 'right_leg', [-3.8, 24, 0], leg(-8)), part('leg_l', 'left_leg', [3.8, 24, 0], leg(1)), part('skirt_r', 'skirt_r', [-4, 26, 0], coat[0]), part('skirt_l', 'skirt_l', [4, 26, 0], coat[1]), part('cape', 'cape', [0, 47, -7], cape)];
}
export const necro_karmin = () => necro(PAL.karmin), necro_tyrkys = () => necro(PAL.tyrkys);
