// Zariadenie siene siedmich: trón, kreslo a sedemstranný stôl. 8 kociek na blok, predná strana hľadí do +z, y od podlahy.
import { G, hsh, mix } from './vox.mjs';
const P = { pale: ['#8f8490', '#b9adb6', '#d8ccd2', '#efe6e8'], wood: ['#22161a', '#33211f', '#443029', '#573d30'], cloth: ['#2e0f3c', '#4a1a58', '#64276f', '#82398a'], stone: ['#16121b', '#221c29', '#302839', '#42384c'], lit: '#a45cff', core: '#e2c8ff', warm: '#ffe2b0' };
const part = g => [{ name: 'body', bone: 'block', pivot: [0, 0, 0], g }];
const tone = (r, x, y, z, k = 1.4) => r[Math.max(0, Math.min(r.length - 1, Math.floor(1 + hsh(x >> 1, y >> 1, z >> 1) * k + hsh(x, y, z) * .5)))];
const pale = (x, y, z) => tone(P.pale, x, y, z, 1.8), wood = (x, y, z) => P.wood[Math.min(3, (hsh(x >> 1, 0, z >> 1) * 2.4 + hsh(x, y >> 2, z) * 1.3) | 0)], stone = (x, y, z) => (y % 5 == 0 ? P.stone[0] : tone(P.stone, x, y, z));
const cloth = (x, y, z) => { const a = Math.abs(x) + (y % 8), d = (a % 8); return P.cloth[d == 0 ? 3 : d < 3 ? 2 : 1]; };
const box = (g, x0, y0, z0, x1, y1, z1, c, o) => { for (const s of x0 >= 0 && x0 > 0 ? [1, -1] : [1]) for (let x = x0; x <= x1; x++) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) g.set(s * x, y, z, typeof c == 'function' ? c(x, y, z) : c, o); };
const sym = (g, x0, y0, z0, x1, y1, z1, c, o) => { for (const s of [1, -1]) for (let x = x0; x <= x1; x++) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) g.set(s * x, y, z, typeof c == 'function' ? c(x, y, z) : c, o); };
const gem = (g, cx, cy, z, w, h) => { for (let y = -h; y <= h; y++) { const r = Math.floor(w * (1 - Math.abs(y) / (h + 1))); for (const s of [1, -1]) for (let x = 0; x <= r; x++) g.set(cx + s * x, cy + y, z, x == 0 && Math.abs(y) < h - 1 ? P.core : P.lit, 1); } };
/** Kreslo člena: podnož, bočnice zo svetlého kameňa, opierka so stupňovitým oblúkom, drahokam člena vzadu aj na opierkach. */
export function chair() {
  const g = new G();
  sym(g, 0, 0, -6, 8, 1, 7, stone); sym(g, 0, 2, -5, 6, 5, 5, wood); sym(g, 0, 6, -4, 5, 7, 6, cloth); sym(g, 5, 6, 5, 5, 7, 6, P.cloth[0]);
  sym(g, 6, 2, -5, 8, 10, -2, pale); sym(g, 6, 2, 3, 8, 10, 6, pale); sym(g, 6, 9, -5, 8, 11, 7, pale); sym(g, 7, 3, -1, 7, 8, 2, wood);
  for (let y = 2; y < 24; y++) { const w = y < 18 ? 7 : y < 20 ? 6 : y < 22 ? 5 : 3; sym(g, 0, y, -7, w, y, -5, (x, yy, z) => x >= w - 1 || y > 21 ? pale(x, yy, z) : wood(x, yy, z)); }
  for (let y = 8; y < 21; y++) sym(g, 0, y, -4, y < 17 ? 4 : y < 19 ? 3 : 2, y, -4, cloth);
  for (const y of [18, 20, 22]) sym(g, y == 18 ? 7 : y == 20 ? 6 : 4, y - 1, -8, y == 18 ? 8 : y == 20 ? 7 : 5, y, -4, pale);
  gem(g, 0, 13, -8, 2, 5); sym(g, 3, 6, -8, 3, 20, -8, pale); sym(g, 0, 6, -8, 3, 6, -8, pale); sym(g, 0, 20, -8, 3, 20, -8, pale);
  sym(g, 7, 4, 7, 7, 8, 7, P.lit, 1); gem(g, 0, 22, -4, 1, 1);
  return part(g);
}
/** Trón zakladateľa: dvojnásobný, s krídlami mory po stranách opierky a svetlom v hlavici. */
export function throne() {
  const g = new G();
  sym(g, 0, 0, -11, 15, 1, 12, stone); sym(g, 0, 2, -10, 13, 3, 10, stone); sym(g, 0, 4, -9, 10, 8, 8, wood); sym(g, 0, 9, -8, 9, 11, 9, cloth); sym(g, 0, 8, 9, 10, 8, 9, pale);
  for (const z of [-9, 5]) sym(g, 10, 2, z, 14, 18, z + 4, pale);
  sym(g, 10, 17, -9, 14, 19, 11, pale); sym(g, 11, 4, -4, 13, 15, 4, wood); sym(g, 9, 20, 6, 13, 20, 11, (x, y, z) => P.pale[3]); sym(g, 11, 5, 10, 13, 15, 10, P.stone[0]); sym(g, 12, 6, 11, 12, 14, 11, P.lit, 1);
  // Opierka: stupňovitý gotický oblúk
  const w = y => y < 34 ? 12 : y < 38 ? 11 : y < 41 ? 9 : y < 44 ? 7 : y < 47 ? 5 : 3;
  for (let y = 2; y < 50; y++) sym(g, 0, y, -13, w(y), y, -9, (x, yy, z) => x > w(y) - 3 || y > 45 ? pale(x, yy, z) : wood(x, yy, z));
  for (const y of [34, 38, 41, 44, 47]) sym(g, w(y - 1) - 1, y - 2, -14, w(y - 1) + 1, y, -8, pale);
  for (let y = 12; y < 40; y++) sym(g, 0, y, -8, Math.min(8, w(y + 3) - 3), y, -8, cloth);
  // Mora v opierke
  const wing = (x, y) => { const u = x / 15, top = 37 + 9 * Math.sin(u * 2.1), low = 33 - 2 * u + 3 * u * u; return x >= 9 && x <= 21 && y <= top - (x > 18 ? (x - 18) * 1.5 : 0) && y >= low + (x - 9) * .3; };
  for (let x = 9; x < 23; x++) for (let y = 24; y < 52; y++) if (wing(x, y)) { const e = !wing(x + 1, y) || !wing(x, y + 1) || !wing(x, y - 1), rib = (x * 2 - y * 3 + 200) % 11 < 2; sym(g, x, y, -12 - Math.floor((x - 9) / 5), x, y, -11 - Math.floor((x - 9) / 5), e ? P.pale[3] : rib ? P.stone[1] : (x + y) % 9 == 0 ? P.core : P.lit, e || rib ? 2 : 1); }
  gem(g, 0, 43, -8, 2, 5); gem(g, 0, 53, -11, 2, 4); sym(g, 0, 49, -12, 2, 50, -10, P.pale[3]);
  gem(g, 0, 26, -14, 4, 10); for (const y of [14, 38]) sym(g, 0, y, -14, 6, y, -14, pale); sym(g, 6, 14, -14, 6, 38, -14, pale);
  return part(g);
}
/** Stôl: prstenec so siedmimi stranami, na každej strane svetelný žliabok a lampa pod doskou. Prvý vrchol hľadí k trónu (-z). */
export function table() {
  const g = new G(), n = [...Array(7)].map((_, i) => (i + .5) * 2 * Math.PI / 7), hep = (x, z) => { let m = -99, k = 0; n.forEach((a, i) => { const d = x * Math.sin(a) - z * Math.cos(a); if (d > m) { m = d; k = i; } }); return [m, k]; };
  for (let x = -58; x <= 58; x++) for (let z = -58; z <= 58; z++) {
    const [q, k] = hep(x, z); if (q > 51 || q < 28) continue; const a = n[k], t = Math.abs(x * Math.cos(a) + z * Math.sin(a));
    for (let y = 7; y <= 9; y++) { const lit = y == 9 && q > 41.2 && q < 43.4, rim = q > 49 || q < 30; if (y == 7 && q > 49.5) continue; if (y == 9 && q > 50.2) continue; if (y < 9 && q > 32 && q < 47 && y > 7) continue; g.set(x, y, z, lit ? (Math.round(t) % 9 == 0 ? P.core : P.lit) : rim ? P.stone[3] : ((Math.floor(t / 8) + Math.floor(q / 7)) % 2 ? P.stone[2] : tone(P.stone, x, y, z)), lit ? 1 : rim ? 2 : 0); }
    if (q > 45 && q < 47.2) for (let y = 0; y < 7; y++) { const post = t > 17, lamp = t < 2.4 && y > 0 && y < 6; g.set(x, y, z, lamp && q > 46 ? P.warm : t < 4.6 ? pale(x, y, z) : post ? P.stone[3] : stone(x, y, z), lamp && q > 46 ? 1 : 0); }
    if (q > 31 && q < 33) for (let y = 0; y < 7; y++) g.set(x, y, z, stone(x, y, z));
  }
  return part(g);
}
