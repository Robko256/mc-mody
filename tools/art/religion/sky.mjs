// Kult Dimenzionistu: paleta nočnej modrej a striebra, brána namiesto mory a kusy, ktoré má len on. Používa ho furniture.mjs s parametrom dimen.
export const PALETTE = { pale: ['#6c7690', '#98a3bf', '#c8d1e5', '#eef2fb'], stone: ['#0b0e18', '#131828', '#1e263c', '#303b5a'], wood: ['#16131a', '#272028', '#3b3038', '#57464c'], cloth: ['#0f1a38', '#17295a', '#24428a', '#4274d8'], silver: ['#5f677b', '#9ba4b8', '#e0e6f2'], wax: ['#c6d2ea', '#f0f4fc'], lit: '#5aa2ff', core: '#eaf4ff', warm: '#ffd9a0' };
export const GLOW = '#4f97ff', RAISE = 35;
/** Fialové odtiene spoločných modelov na modrú; svetlosť ostáva. */
export function hue(c) {
  const [r, g, b] = [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16) / 255), hi = Math.max(r, g, b), lo = Math.min(r, g, b), d = hi - lo, l = (hi + lo) / 2; if (!d) return c;
  const h = ((hi == r ? (g - b) / d + 6 : hi == g ? (b - r) / d + 2 : (r - g) / d + 4) * 60) % 360; if (h < 245 || h > 335) return c;
  const s = d / (1 - Math.abs(2 * l - 1)), C = (1 - Math.abs(2 * l - 1)) * Math.min(.85, s), m = l - C / 2; // odtieň 217
  return '#' + [0, C * .38, C].map(v => Math.round((v + m) * 255).toString(16).padStart(2, '0')).join('');
}
/** Brána spredu v kódoch mory: 5 kamenný prstenec, 4 kryštál, 1 vnútorný kruh, 2 osi kompasu, 3 tma za bránou. */
const face = (u, v, e) => {
  const r = Math.hypot(u, v); if (r > 1.02) return 0;
  if (r > 1 - Math.max(.2, e * 1.05)) return 5;
  if (Math.abs(u) + Math.abs(v) * .75 < Math.max(.24, e * 1.4)) return 4;
  if (e < .18 && Math.abs(r - .58) < Math.max(.05, e * .55)) return 1;
  return e < .18 && Math.min(Math.abs(u), Math.abs(v)) < e * .55 ? 2 : 3;
};
export const sign = (g, cx, cy, s, set) => { for (let x = -s; x <= s; x++) for (let y = -s; y <= s; y++) { const k = face(x / (s + .3), y / (s + .3), 1 / s); if (k) set(cx + x, cy + y, k); } };

/** Vlastné kusy a doplnky k spoločným modelom. */
export function pieces(H) {
  const { P, G, box, disc, candle, stone, wood, hsh, base } = H, M = P.silver;
  const put = (g, x, y, z, c, o = 2) => g.set(Math.round(x), Math.round(y), Math.round(z), c, o);
  /** Kruh v ľubovoľnej rovine danej dvoma kolmými vektormi. */
  const hoop = (g, c, R, a, b, col, o = 2) => { const n = Math.ceil(R * 9); for (let i = 0; i < n; i++) { const t = i / n * Math.PI * 2, s = Math.sin(t) * R, k = Math.cos(t) * R; put(g, c[0] + a[0] * k + b[0] * s, c[1] + a[1] * k + b[1] * s, c[2] + a[2] * k + b[2] * s, typeof col == 'function' ? col(i / n) : col, o); } };
  const gem = (g, x, y, z, r) => { for (let a = -r; a <= r; a++) for (let b = -r - 1; b <= r + 1; b++) for (let c = -r; c <= r; c++) { const d = Math.abs(a) + Math.abs(b) * .75 + Math.abs(c); if (d <= r) g.set(x + a, y + b, z + c, d < r * .55 ? P.core : P.lit, 1); } };
  /** Glóbus vesmíru: tri prstence okolo kryštálu. */
  const sphere = (g, x, y, z, R) => {
    const seg = t => M[Math.floor(t * 24) & 1 ? 1 : 2], q = Math.SQRT1_2;
    hoop(g, [x, y, z], R, [1, 0, 0], [0, 1, 0], seg); hoop(g, [x, y, z], R, [1, 0, 0], [0, .35, .94], seg); hoop(g, [x, y, z], R - 1, [q, q, 0], [0, 0, 1], P.lit, 1); gem(g, x, y, z, Math.max(1, Math.round(R / 3)));
  };
  /** Hviezdna mapa: tmavé pole, hviezdy a cesta medzi štyrmi miestami. */
  const chart = (x, y, w, h) => {
    const u = x / w, v = y / h, way = [[-.75, -.4], [-.25, .45], [.2, -.1], [.75, .55]];
    for (const [a, b] of way) if (Math.abs(x - Math.round(a * w)) + Math.abs(y - Math.round(b * h)) < (h > 3 ? 1.1 : .5)) return [P.core, 1];
    for (let i = 0; i < 3; i++) { const [a, b] = way[i], [c, d] = way[i + 1]; if (u >= a && u <= c && Math.abs(v - b - (d - b) * (u - a) / (c - a)) < .6 / h && x % 3 == 0) return [P.lit, 1]; }
    return hsh(x, y, 7) > .93 ? [P.pale[3], 0] : [P.cloth[hsh(x >> 1, y >> 1, 4) > .6 ? 1 : 0], 0];
  };
  const parcel = (g, x, y, z, w, h, d) => box(g, x, y, z, x + w, y + h, z + d, (a, b, c) => a == x + (w >> 1) || c == z + (d >> 1) ? P.cloth[3] : b == y + h ? '#c79a62' : hsh(a, b, c) > .8 ? '#8a5f38' : '#a87a48');
  const roll = (g, x, y, z, n) => { for (let i = 0; i < n; i++) for (const [a, b] of [[0, 0], [1, 0], [0, 1], [1, 1]]) g.set(x + a, y + b, z + i, i == n >> 1 ? P.cloth[3] : i == 0 || i == n - 1 ? '#b8a888' : (a ^ b) ? '#e4d9bf' : '#d3c5a4'); };
  /** Oltár: nad pokrývkou sa vznáša glóbus vesmíru, vedľa rozvinutá mapa, kompas a zvitky. */
  function altar() {
    const g = base.altar(); for (let x = -7; x <= 7; x++) for (let y = 18; y < 36; y++) for (let z = -8; z <= 8; z++) g.set(x, y, z, null);
    disc(g, 0, 18, -2, 4, M[1], 2); disc(g, 0, 19, -2, 2, M[2], 2); disc(g, 0, 20, -2, 1, P.lit, 1); sphere(g, 0, 29, -2, 8);
    for (let x = -7; x <= 7; x++) for (let z = 3; z <= 8; z++) { const [c, o] = chart(x, z - 5, 7, 3); g.set(x, 18, z, Math.abs(x) == 7 ? P.pale[2] : c, Math.abs(x) == 7 ? 0 : o); }
    disc(g, 11, 17, 5, 2, M[1], 2); disc(g, 11, 18, 5, 1, P.core, 1); g.set(11, 18, 4, '#c23b4a'); roll(g, -13, 17, 3, 6); roll(g, -11, 17, 2, 6); roll(g, -12, 19, 3, 6);
    return g;
  }
  /** Lavica pútnikov: na operadle pás hviezdnej mapy so strieborným rámom. */
  function pew() {
    const g = base.pew(); for (let y = 10; y <= 17; y++) for (let x = -7; x <= 6; x++) for (const z of [-5, -4, -3]) if (z > -4 - Math.floor((y - 8) / 5)) { const e = y == 10 || y == 17 || x == -7 || x == 6; g.set(x, y, z, null); if (z == -3 - Math.floor((y - 8) / 5)) { const [c, o] = e ? [M[1], 2] : chart(x, y - 13, 6, 3); g.set(x, y, z, c, o); } }
    return g;
  }
  /** Svietnik ako planetárium: okolo drieku šikmá dráha s tromi kryštálmi. */
  function candelabrum(on) {
    const g = base.candelabrum(on);
    hoop(g, [.5, 13, .5], 9, [1, 0, 0], [0, .3, .95], t => M[Math.floor(t * 30) & 1 ? 2 : 1]);
    for (const a of [.2, 2.4, 4.4]) { const x = Math.round(.5 + Math.cos(a) * 9), y = Math.round(13 + Math.sin(a) * 2.7), z = Math.round(.5 + Math.sin(a) * 8.6); for (let i = -1; i <= 1; i++) { g.set(x + i, y, z, i ? P.lit : P.core, on); g.set(x, y + i, z, i ? P.lit : P.core, on); g.set(x, y, z + i, i ? P.lit : P.core, on); } }
    return g;
  }
  /** Stena za trónom (8 kociek na blok): otvorená brána, v nej sa točí galaxia, okolo nej visia odlomené kamene. */
  function window() {
    const g = new G(), cy = 5, arms = ['#0a1634', '#0f2150', '#173a86', '#2a63c8', '#5aa2ff', '#a9d0ff', '#f2f8ff'];
    for (let x = -40; x <= 40; x++) for (let y = -29; y <= 35; y++) {
      const r = Math.hypot(x, y), a = Math.atan2(y, x), Y = cy + y; if (Y < -24 || r > 31.4) continue;
      if (r > 25.6) { // prstenec z klinov
        const k = (a + Math.PI) / (Math.PI * 2) * 24, f = k % 1, i = Math.floor(k), key = i % 6 == 0; if (f < .06) continue;
        const c = r > 30.2 || r < 27 || f < .14 || f > .94 ? M[key ? 2 : 1] : key ? P.cloth[2] : P.pale[(hsh(x >> 1, y >> 1, 2) * 1.6 | 0) + 1]; box(g, x, Y, 0, x, Y, key ? 6 : 4, c, key || c == M[1] ? 2 : 0); continue;
      }
      if (r > 24) { box(g, x, Y, 0, x, Y, 3, r > 24.8 ? P.lit : P.core, 1); continue; }
      const swirl = Math.cos(a * 2 - Math.log(r + 1) * 4.2), t = (1 - r / 26) * 3.2 + swirl * 1.7 * Math.min(1, r / 5) + hsh(x, y, 5) * .9 + (r < 5 ? 2.5 : 0), star = hsh(x, y, 9) > .975;
      g.set(x, Y, 0, star ? '#ffffff' : arms[Math.max(0, Math.min(6, Math.round(t + .4)))], 1); if (star && r > 8) g.set(x, Y, 1, '#ffffff', 1);
    }
    for (const a of [.785, 2.356, 3.93, 5.5]) { const x = Math.round(Math.cos(a) * 32.5), y = Math.round(cy + Math.sin(a) * 32.5); if (y > -22) gem(g, x, y, 5, 3); }
    // Kamene, ktoré z brány odlietajú.
    for (let i = 0; i < 16; i++) { const a = -.35 + i / 15 * (Math.PI + .7), r = 35 + hsh(i, 1, 2) * 5, x = Math.round(Math.cos(a) * r), y = Math.round(cy + Math.sin(a) * (r - 3)), s = 1 + (hsh(i, 3, 4) * 2 | 0); if (y > 38 || Math.abs(x) > 41) continue; box(g, x, y, 1, x + s, y + s + (i & 1), 2 + s, (p, q, z) => i % 4 == 2 ? P.lit : P.pale[1 + (p + q + z & 1)], i % 4 == 2 ? 1 : 0); }
    return g;
  }
  /** Trón (14 kociek na blok) rozdelený ako pápež: sedadlo, operadlo aj opierky sa vznášajú nad svetlom, za hlavou brána. */
  function throne() {
    const g = new G(); disc(g, 0, 0, 0, 14, stone); disc(g, 0, 1, 0, 14, (x, y, z) => x * x + z * z > 165 ? M[1] : P.stone[2]); disc(g, 0, 2, 0, 11, (x, y, z) => x * x + z * z > 98 ? M[2] : P.stone[3]);
    disc(g, 0, 3, -1, 8, (x, y, z) => x * x + z * z > 40 ? P.lit : P.core, 1); for (const [x, y, z] of [[-6, 4, 5], [5, 4, 6], [0, 5, 7], [-3, 4, 7], [7, 5, 2], [-8, 5, 0]]) g.set(x, y, z, P.core, 1);
    box(g, -10, 6, -8, 10, 7, 7, (x, y, z) => Math.abs(x) == 10 || z == 7 ? M[y == 7 ? 2 : 1] : P.stone[2]); box(g, -9, 8, -7, 9, 8, 6, (x, y, z) => P.cloth[(x + z) & 3 ? 2 : 3]); box(g, -8, 9, -6, 8, 10, 5, (x, y, z) => P.cloth[(x * z) % 4 ? 2 : 1]);
    // Opierky: vznášajú sa po stranách, vpredu na nich svieti hviezda v miske.
    for (const s of [1, -1]) { box(g, s * 12 - 1, 14, -7, s * 12 + 1, 15, 6, (x, y, z) => x == s * 12 ? P.cloth[2] : M[y & 1 ? 2 : 1]); box(g, s * 12, 12, -4, s * 12, 13, 3, M[0], 2); disc(g, s * 12, 16, 5, 2, M[2], 2); gem(g, s * 12, 19, 5, 2); box(g, s * 12, 9, -1, s * 12, 10, 0, P.lit, 1); }
    // Operadlo v troch kusoch, medzi nimi svetlo; hore hrot.
    const back = (y0, y1, w) => { for (let y = y0; y <= y1; y++) { const W = w(y); box(g, -W, y, -11, W, y, -9, (x, yy, z) => Math.abs(x) == W || y == y0 || y == y1 ? M[y == y1 || Math.abs(x) == W ? 2 : 1] : z == -9 ? hsh(x, yy, 3) > .94 ? P.pale[3] : (x + yy) % 6 == 0 || (x - yy + 60) % 6 == 0 ? P.cloth[1] : P.cloth[2] : P.stone[1]); } };
    back(10, 20, () => 9); back(23, 33, () => 9); back(36, 48, y => Math.max(1, Math.round((49 - y) * .72))); for (const y of [21, 22, 34, 35]) box(g, -6, y, -10, 6, y, -10, y & 1 ? P.lit : P.core, 1); sign(g, 0, 28, 4, (x, y, k) => box(g, x, y, -8, x, y, k == 4 ? -7 : -8, k == 5 ? M[2] : k == 4 ? P.core : P.cloth[0], k == 4 ? 1 : k == 5 ? 2 : 0)); gem(g, 0, 40, -8, 2);
    // Brána za operadlom.
    for (let x = -18; x <= 18; x++) for (let y = -18; y <= 18; y++) { const r = Math.hypot(x, y); if (r > 18.3 || r < 13.4) continue; const k = (Math.atan2(y, x) + Math.PI) / (Math.PI * 2) * 16, f = k % 1; if (r < 14.6) box(g, x, 34 + y, -13, x, 34 + y, -13, P.lit, 1); else if (f > .1) box(g, x, 34 + y, -14, x, 34 + y, -12, r > 17.3 || r < 15.5 ? M[1] : Math.floor(k) % 4 ? P.pale[2] : P.cloth[2], r > 17.3 || r < 15.5 ? 2 : 0); }
    return g;
  }
  /** Pult obchodu s mapami: zásuvky na mapy, rozložená mapa, glóbus, balíky a na zadnej doske mapa sveta. */
  function display() {
    const g = new G(), oak = ['#2c1a10', '#452a18', '#5f3d22', '#7d552f'], w = (x, y, z) => oak[Math.min(3, (hsh(x >> 2, y >> 1, z) * 2.4 + hsh(x, y, z) * 1.2) | 0)], sea = ['#8fb0d6', '#a9c4e2'], land = ['#d9c79c', '#c4ab74'];
    box(g, -8, 0, -8, 7, 1, 4, oak[0]); box(g, -8, 2, -8, 7, 11, 3, w); for (let r = 0; r < 4; r++) { const y = 2 + r * 2, out = r == 2 ? 6 : 4; box(g, -7, y, 4, 0, y + 1, out, (x, b, z) => z == out ? oak[b == y ? 2 : 3] : '#e4d9bf'); g.set(-5, y + 1, out + 1, M[2], 2); g.set(-2, y + 1, out + 1, M[2], 2); }
    box(g, 2, 2, 0, 6, 9, 3, null); parcel(g, 2, 2, -1, 4, 3, 4); parcel(g, 3, 6, -1, 3, 2, 3); box(g, 1, 2, 4, 1, 11, 4, oak[3]); box(g, 7, 2, 4, 7, 11, 4, oak[3]);
    box(g, -8, 12, -8, 7, 12, 5, (x, y, z) => z == 5 || Math.abs(x + .5) > 7 ? oak[3] : w(x, y, z)); const ground = (x, y) => Math.sin(x * .55 + 1) + Math.cos(y * .7 + x * .2) > .35;
    for (let x = -7; x <= 1; x++) for (let z = -3; z <= 4; z++) g.set(x, 13, z, x == -7 || x == 1 ? '#c9b98f' : ground(x, z) ? land[(x + z) & 1] : sea[(x + z) & 1]); for (const [x, z] of [[-5, 2], [-3, 0], [-1, 1]]) g.set(x, 14, z, '#c23b4a'); box(g, -4, 13, 5, -2, 13, 5, '#e4d9bf');
    // Glóbus na strieborných nôžkach.
    box(g, 3, 13, -1, 5, 13, 1, M[1], 2); g.set(4, 14, 0, M[2], 2); for (let a = -4; a <= 4; a++) for (let b = -4; b <= 4; b++) for (let c = -4; c <= 4; c++) if (Math.hypot(a, b, c) < 3.7) g.set(4 + a, 19 + b, c, ground(a * 2 + c, b * 2 + c) ? land[(a + b + c) & 1] : '#3f6fb8'); hoop(g, [4, 19, 0], 4.6, [.4, .92, 0], [.92, -.4, 0], M[2]);
    box(g, -8, 13, -8, 7, 31, -8, oak[1]); for (let x = -8; x <= 7; x++) for (let y = 15; y <= 31; y++) { const e = x == -8 || x == 7 || y == 15 || y == 31; g.set(x, y, -7, e ? oak[3] : ground(x * .8, y * .8) ? land[hsh(x >> 1, y >> 1, 2) > .6 ? 1 : 0] : sea[(x >> 1) + (y >> 1) & 1]); }
    for (const [x, y] of [[-6, 18], [-4, 22], [-1, 24], [3, 27]]) { g.set(x, y, -6, '#c23b4a'); g.set(x, y + 1, -6, M[2], 2); } for (const [a, b, c, d] of [[-6, 18, -4, 22], [-4, 22, -1, 24], [-1, 24, 3, 27]]) for (let i = 1; i < 5; i += 2) g.set(Math.round(a + (c - a) * i / 5), Math.round(b + (d - b) * i / 5), -6, P.cloth[2]);
    for (const [x, n] of [[-7, 6], [-4, 5]]) roll(g, x, 13, -6 , n > 5 ? 2 : 2); box(g, -8, 32, -8, 7, 32, -6, M[1], 2); return g;
  }
  /** Štít obchodu: na nočnom poli strieborná ružica kompasu so svetlom v strede. */
  function shopsign() {
    const g = base.shopsign();
    for (const x of [-2, 1]) for (let y = 0; y <= 15; y++) for (let z = 0; z <= 8; z++) { if (y > 0 && y < 15 && z > 0 && z < 8) g.set(x, y, z, null); }
    for (const x of [-3, -2, 1, 2]) for (let y = -7; y <= 7; y++) for (let z = -3; z <= 3; z++) { const a = Math.abs(y), b = Math.abs(z), long = b <= (6.6 - a) * .28, side = a <= (3.9 - b) * .5, r = Math.hypot(y, z); if (x > -3 && x < 2 && Math.abs(y) < 7) { if (!g.has(x, 7 + y, 4 + z)) g.set(x, 7 + y, 4 + z, P.cloth[0]); } if (long || side) g.set(x, 7 + y, 4 + z, r < 1.2 ? P.core : (y >= 0) == (z >= 0) ? M[2] : M[1], r < 1.2 ? 1 : 2); }
    return g;
  }
  /** Úlomok brány, ktorý krúži okolo pápeža: kryštál a okolo neho kúsky prstenca. */
  function soul() {
    const g = new G(); gem(g, 0, 0, 0, 2); for (let i = 0; i < 5; i++) { const a = i / 5 * Math.PI * 2; box(g, Math.round(Math.cos(a) * 5), Math.round(Math.sin(a) * 1.4), Math.round(Math.sin(a) * 5), Math.round(Math.cos(a) * 5) + (i & 1), Math.round(Math.sin(a) * 1.4) + 1, Math.round(Math.sin(a) * 5) + 1, i % 2 ? P.pale[2] : M[1], i % 2 ? 0 : 2); }
    return g;
  }
  return { altar, pew, candelabrum, window, throne, display, shopsign, soul };
}
/** Lastovička posol: dlhé úzke krídla, vidlicový chvost, hrdzavé hrdlo a na prsiach bránka. */
export function swallow(P, G) {
  const F = ['#101c40', '#1c3168', '#2d4c96', '#5a82cf'], W = '#eef2fb', R = '#b5532c', part = (name, bone, pivot, g) => ({ name, bone, pivot, g }), out = [];
  const oval = (g, cx, cy, cz, a, b, c, f) => { for (let x = -Math.ceil(a); x <= a; x++) for (let y = -Math.ceil(b); y <= b; y++) for (let z = -Math.ceil(c); z <= c; z++) if ((x / a) ** 2 + (y / b) ** 2 + (z / c) ** 2 <= 1) g.set(cx + x, cy + y, cz + z, f(x, y, z)); };
  const b = new G(); oval(b, 0, 11, 0, 4.4, 5, 9, (x, y, z) => y < 0 || z > 6 && y < 2 ? (x + z) % 4 ? W : '#cfd8ea' : (x * 2 + z) % 5 == 0 ? F[3] : F[y > 3 ? 2 : 1]);
  for (const s of [-1, 1]) for (let i = 0; i < 16; i++) for (let k = 0; k < (i < 9 ? 2 : 1); k++) { b.set(s * (1 + k + Math.floor(i * .38)), 12 - (i >> 3), -8 - i, i % 5 == 4 ? W : F[i & 1]); if (i < 7) b.set(s * k, 12, -8 - i, F[1]); }
  for (const s of [-2, 2]) for (let y = 4; y < 7; y++) b.set(s, y, 1, '#3a2c2c');
  for (let i = 0; i < 40; i++) { const t = i / 40 * Math.PI * 2; b.set(Math.round(Math.cos(t) * 2.6), Math.round(9 + Math.sin(t) * 2.6), 9, P.silver[i & 1 ? 1 : 2], 2); } for (const [x, y] of [[0, 9], [1, 9], [-1, 9], [0, 10], [0, 8]]) b.set(x, y, 9, x || y != 9 ? P.lit : P.core, 1);
  out.push(part('body', 'body', [0, 10, 0], b));
  const h = new G(); oval(h, 0, 16, 7, 4.2, 4, 4.4, (x, y, z) => y < 1 && z > 0 ? R : z > 2 && y < 3 ? '#c96a3c' : (x + y) % 4 == 0 ? F[3] : F[2]); for (const s of [-1, 1]) for (const [y, z] of [[17, 9], [18, 9], [17, 10], [18, 10]]) h.set(s * 4, y, z, y == 18 && z == 10 ? '#ffffff' : '#0b0e18', y == 18 && z == 10 ? 1 : 0); for (let i = 0; i < 4; i++) for (let x = -1; x <= 1; x++) if (Math.abs(x) <= 1.3 - i * .35) h.set(x, 16, 11 + i, '#1a1c24');
  out.push(part('head', 'head', [0, 14, 5], h));
  for (const s of [-1, 1]) { const g = new G(); for (let i = 0; i < 34; i++) { const L = i < 8 ? 9 : 9 - (i - 8) * .3, back = Math.floor(i * i * .013); for (let j = 0; j < L; j++) { g.set(s * (4 + i), 14, 5 - back - j, j < 2 ? F[3] : j > L - 2 ? F[0] : F[(i >> 1) + j & 1 ? 1 : 2]); if (j < L - 1) g.set(s * (4 + i), 13, 5 - back - j, j > L - 4 ? F[0] : i % 5 == 0 ? '#cfd8ea' : W); } } out.push(part(s < 0 ? 'wing_r' : 'wing_l', s < 0 ? 'wing_b' : 'wing_a', [s * 4, 14, 0], g)); }
  return out;
}
