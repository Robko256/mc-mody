// Kult Sudcu: paleta čiernej, zlata a slonoviny, váhy namiesto mory a kusy, ktoré má len on. Používa ho furniture.mjs s parametrom judge.
export const PALETTE = { pale: ['#a3936c', '#c9b98f', '#e6dabd', '#f5eeda'], stone: ['#0e0d0f', '#1a191c', '#28262a', '#403c3f'], wood: ['#1d120c', '#2f1d12', '#462c1a', '#65421f'], cloth: ['#1a100a', '#352012', '#5a371c', '#93612a'], silver: ['#85561c', '#c98a2e', '#f0bb5e'], wax: ['#d8c09a', '#f3e6d2'], lit: '#ffc23f', core: '#fff3c8', warm: '#ffd27a' };
export const GLOW = '#ffb83a', RAISE = 34;
const INK = '#4a3a26';
/** Fialové odtiene spoločných modelov: tmavé na čiernu, sýte na zlatú, bledé na slonovinu. */
export function hue(c) {
  const [r, g, b] = [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16) / 255), hi = Math.max(r, g, b), lo = Math.min(r, g, b), d = hi - lo, l = (hi + lo) / 2; if (!d) return c;
  const h = ((hi == r ? (g - b) / d + 6 : hi == g ? (b - r) / d + 2 : (r - g) / d + 4) * 60) % 360; if (h < 245 || h > 335) return c;
  const s = d / (1 - Math.abs(2 * l - 1)), S = l < .2 ? .1 : s > .42 ? .6 : .35, C = (1 - Math.abs(2 * l - 1)) * S, m = l - C / 2;
  return '#' + [C, C * .7, 0].map(v => Math.round((v + m) * 255).toString(16).padStart(2, '0')).join('');
}
/** Váhy spredu v kódoch mory: 1 retiazka, 3 miska, 4 svetlo, 5 kov. */
const face = (u, v, e) => {
  const a = Math.abs(u);
  if (Math.hypot(u, v - .7) < .2) return 4;
  if (a < Math.max(.09, e * .6) && v > -.85 && v < .62 || a < .42 && v <= -.78 && v > -1) return 5;
  if (a < .98 && Math.abs(v - .48 - .06 * Math.cos(u * 3)) < Math.max(.08, e * .6)) return 5;
  const q = a - .68; if (v <= -.12 && Math.hypot(q, v + .12) < .33) return v > -.12 - e * 1.1 ? 5 : 3;
  if (v > -.12 && v < .48 && Math.abs(Math.abs(q) - .28 * (.48 - v) / .6) < e * .55) return 1;
  return 0;
};
export const sign = (g, cx, cy, s, set) => { for (let x = -s; x <= s; x++) for (let y = -s; y <= s; y++) { const k = face(x / (s + .3), y / (s + .3), 1 / s); if (k) set(cx + x, cy + y, k); } };
/** Priestorové váhy: stĺpik, rameno, misky na retiazkach; w = polovica šírky, tip = o koľko je pravá miska nižšie. */
function scales(P, g, cx, y0, cz, h, w, { tip = 1, on = 1, r = 3 } = {}) {
  const M = P.silver, put = (x, y, z, c, o = 2) => g.set(Math.round(cx + x), Math.round(y), Math.round(cz + z), c, o);
  for (let y = 0; y < h; y++) for (const [a, b] of [[0, 0], [1, 0], [0, 1], [1, 1]]) put(a, y0 + y, b, y % 6 == 0 ? M[2] : M[(y + a + b) & 1]);
  for (const k of [Math.round(h * .25), Math.round(h * .6)]) for (let a = -1; a <= 2; a++) for (let b = -1; b <= 2; b++) put(a, y0 + k, b, M[2]);
  for (let x = -w; x <= w; x++) { const y = y0 + h - 1 - Math.round(x / w * tip) + Math.round(1.5 * Math.cos(x / w * 1.6)); for (const b of [0, 1]) { put(x, y, b, M[x % 4 ? 1 : 2]); if (Math.abs(x) < w - 2) put(x, y - 1, b, M[0]); } }
  for (let a = -1; a <= 2; a++) for (let b = -1; b <= 2; b++) for (let c = 0; c < 4; c++) if (!((a == -1 || a == 2) && (b == -1 || b == 2))) put(a, y0 + h + c, b, on ? c == 1 || c == 2 ? P.core : P.lit : M[2], on ? 1 : 2);
  for (const s of [-1, 1]) {
    const top = y0 + h - 2 - s * tip, drop = Math.round(h * .5), bowl = top - drop;
    for (let i = 0; i < drop; i++) { const q = i / drop * r; for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) if ((i + (a ? 0 : 1)) & 1) put(s * w + a * q, top - i, b * q, M[2]); }
    for (let a = -r - 1; a <= r + 1; a++) for (let b = -r - 1; b <= r + 1; b++) { const d = Math.hypot(a, b); if (d <= r + .8) put(s * w + a, bowl, b, d > r - .3 ? M[2] : M[0]); if (d <= r - .3) put(s * w + a, bowl - 1, b, M[1]); if (d < r - 1) put(s * w + a, bowl + 1, b, on ? P.lit : P.pale[2], on ? 1 : 0); }
  }
}
/** Riadky písma na slonovine; niektorý je zlatý. */
const line = (P, x, y, from, to, hsh) => { const n = (hsh(y, 3, 1) * (to - from) * .35) | 0; return y % 3 == 0 && x >= from && x <= to - n ? y % 12 == 0 ? P.silver[1] : INK : 0; };

/** Vlastné kusy a doplnky k spoločným modelom. */
export function pieces(H) {
  const { P, G, box, disc, candle, stone, wood, hsh, base } = H, M = P.silver;
  /** Kniha prísah: otvorená, čierne dosky so zlatými rohmi; w = polovica šírky. */
  const book = (g, x, y, z, w, d) => {
    box(g, x - w - 1, y, z - d - 1, x + w + 1, y, z + d + 1, (a, b, c) => Math.abs(a - x) > w - 1 && Math.abs(c - z) > d - 1 ? M[2] : P.stone[1]);
    for (let a = -w; a <= w; a++) { const lift = 1 + Math.round(1.6 * Math.sin(Math.abs(a) / w * 2.6)); for (let c = -d; c <= d; c++) for (let k = 1; k <= lift; k++) g.set(x + a, y + k, z + c, a == 0 ? P.pale[0] : k == lift ? c % 2 == 0 && Math.abs(a) > 1 && Math.abs(a) < w && Math.abs(c) < d ? (c == 0 ? M[1] : INK) : P.pale[3] : P.pale[1]); }
  };
  /** Sudcovské kladivko ležiace na boku. */
  const gavel = (g, x, y, z) => { box(g, x - 2, y, z - 1, x + 2, y + 2, z + 1, (a) => Math.abs(a - x) == 2 ? M[2] : P.wood[2]); box(g, x, y + 1, z + 2, x, y + 1, z + 8, P.wood[3]); g.set(x, y + 1, z + 9, M[2], 2); };
  const roll = (g, x, y, z, n, horizontal = 1) => { for (let i = 0; i < n; i++) for (const [a, b] of [[0, 0], [1, 0], [0, 1], [1, 1]]) { const c = i == 0 || i == n - 1 ? P.pale[1] : i == n >> 1 ? M[1] : P.pale[3 - (a ^ b)]; if (horizontal) g.set(x + a, y + b, z + i, c); else g.set(x + a, y + i, z + b, c); } };
  /** Oltár: na pokrývke otvorená kniha prísah, za ňou svietiace váhy, kladivko a zvitky. */
  function altar() {
    const g = base.altar(); for (let x = -7; x <= 7; x++) for (let y = 18; y < 34; y++) for (let z = -8; z <= 8; z++) g.set(x, y, z, null);
    disc(g, 0, 18, -4, 4, M[1], 2); disc(g, 0, 19, -4, 3, M[2], 2); scales(P, g, 0, 20, -4, 17, 9, { tip: 0, r: 3 });
    book(g, 0, 18, 4, 7, 4); gavel(g, 11, 17, 4); roll(g, -12, 17, 3, 6); roll(g, -10, 17, 2, 6); roll(g, -11, 19, 3, 6);
    for (const s of [-1, 1]) for (let y = 4; y <= 13; y++) box(g, s > 0 ? 6 : -10, y, 6, s > 0 ? 10 : -6, y, 6, (x) => line(P, Math.abs(x), y, 7, 10, hsh) || P.pale[2]);
    return g;
  }
  /** Lavica prísediacich: na operadle doska so zápisom prísahy. */
  function pew() {
    const g = base.pew(); for (let y = 11; y <= 16; y++) for (let x = -3; x <= 2; x++) for (const z of [-5, -4]) g.set(x, y, z, P.wood[2]);
    for (const x of [-7, 3]) for (let y = 10; y <= 17; y++) box(g, x, y, -4 - Math.floor((y - 8) / 5) + 2, x + 3, y, -4 - Math.floor((y - 8) / 5) + 2, (a) => y == 10 || y == 17 ? M[1] : y % 2 == 0 && a > x && a < x + 3 ? INK : P.pale[2]);
    sign(g, 0, 13, 3, (x, y, k) => g.set(x, y, -3, k == 4 ? P.lit : M[k == 5 ? 2 : 1], k == 4 ? 1 : 2)); return g;
  }
  /** Svietnik ako váhy: na krajných ramenách visia misky. */
  function candelabrum(on) {
    const g = base.candelabrum(on);
    for (const s of [12, -13]) { for (let i = 0; i < 8; i++) for (const e of [-1, 1]) { const q = Math.round(i / 8 * 3); if (i & 1) { g.set(s + e * q, 20 - i, 0, M[2], 2); g.set(s, 20 - i, e * q, M[2], 2); } } disc(g, s, 12, 0, 3, (x, y, z) => x * x + z * z > 5 ? M[2] : M[0], 2); disc(g, s, 11, 0, 2, M[1], 2); }
    for (let y = 11; y < 17; y++) box(g, -2, y, 3, 3, y, 3, (x) => y == 11 || y == 16 ? M[1] : y & 1 ? INK : P.pale[3]);
    return g;
  }
  /** Stena za trónom (8 kociek na blok): obrovský zvitok prísah a pred ním zlaté váhy, ktorých misky visia po stranách trónu. */
  function window() {
    const g = new G();
    for (let y = -22; y <= 30; y++) for (let x = -17; x <= 17; x++) { const e = Math.abs(x) == 17, z = Math.round(.7 + .7 * Math.sin(y * .22)), t = line(P, Math.abs(x) - (x < 0 ? 0 : 1), y + 60, 5, 15, hsh); g.set(x, y, z, e ? M[1] : t || P.pale[(hsh(x >> 2, y >> 2, 3) * 1.4 | 0) + 2], e ? 2 : 0); }
    for (const y of [-24, 32]) { for (let x = -21; x <= 21; x++) for (let a = -2; a <= 2; a++) for (let b = -1; b <= 2; b++) if (Math.hypot(a, b - .5) < 2.6) g.set(x, y + a, 1 + b, Math.abs(x) > 18 ? M[a > 0 ? 2 : 1] : P.pale[a > 0 ? 3 : 1], Math.abs(x) > 18 ? 2 : 0); }
    // Rameno váh s dvojitou volutou, misky, v ktorých horí svetlo.
    for (let x = -36; x <= 36; x++) { const u = Math.abs(x) / 36, y = 24 + Math.round(5 * Math.cos(u * 1.5) - 2 + (u > .86 ? (u - .86) * 22 : 0)); box(g, x, y - 1, 4, x, y + 1, 5, (a, b) => M[b > y ? 2 : b < y ? 0 : 1], 2); if (x % 9 == 0) box(g, x, y, 6, x, y, 6, P.lit, 1); }
    for (let x = -5; x <= 5; x++) for (let y = -5; y <= 5; y++) { const r = Math.hypot(x, y); if (r < 5.4) box(g, x, 28 + y, 4, x, 28 + y, r > 3.6 ? 6 : 7, r > 3.6 ? M[2] : r > 2 ? P.lit : P.core, r > 3.6 ? 2 : 1); }
    for (const s of [-1, 1]) {
      const X = s * 32, top = 23, low = -6;
      for (let i = 0; i <= top - low; i++) for (const e of [-1, 0, 1]) { const x = X + Math.round(e * i / (top - low) * 9); if ((i >> 1) + e & 1) { g.set(x, top - i, 4, M[2], 2); g.set(x + 1, top - i, 4, M[1], 2); } else g.set(x, top - i, 5, M[1], 2); }
      for (let x = -11; x <= 11; x++) for (let y = 0; y <= 6; y++) { const q = Math.hypot(x, y * 1.7); if (q > 11.3) continue; for (let z = 1; z <= 7; z++) if (Math.hypot(q, (z - 4) * 2.6) < 11.6) g.set(X + x, low - y, z, y == 0 ? M[2] : (x + 22) % 5 == 0 ? M[2] : M[y > 3 ? 0 : 1], 2); }
      for (const [x, h] of [[-6, 4], [-2, 7], [2, 5], [5, 3]]) { box(g, X + x, low + 1, 3, X + x + 1, low + h, 5, P.wax[1]); box(g, X + x, low + h + 1, 4, X + x + 1, low + h + 2, 5, P.core, 1); g.set(X + x, low + h + 3, 4, P.lit, 1); }
    }
    return g;
  }
  /** Sudcovská stolica (14 kociek na blok): čierne stĺpy so zlatom, operadlo s textom zákona, štít s váhami, na opierkach knihy. */
  function throne() {
    const g = new G(); box(g, -14, 0, -11, 14, 1, 10, stone); box(g, -13, 2, -10, 13, 2, 9, (x, y, z) => Math.abs(x) == 13 || z == 9 ? M[1] : P.stone[2]);
    box(g, -10, 3, -8, 10, 7, 6, (x, y, z) => z == 6 && y == 5 && x % 4 == 0 ? M[2] : stone(x, y, z)); box(g, -10, 8, -8, 10, 8, 7, M[1], 2); box(g, -9, 9, -7, 9, 9, 6, (x, y, z) => P.cloth[(x + z) & 3 ? 2 : 3]); box(g, -8, 10, -6, 8, 10, 5, (x, y, z) => P.cloth[(x * z) % 4 ? 2 : 1]);
    for (const s of [1, -1]) {
      for (const z of [-7, 5]) for (let y = 3; y <= 14; y++) box(g, s * 11 - 1, y, z - 1, s * 11 + 1, y, z + 1, (x, yy, c) => yy == 3 || yy == 14 ? M[2] : (x == s * 11) != (c == z) ? P.stone[3] : P.stone[1]);
      box(g, s * 11 - 1, 15, -8, s * 11 + 1, 15, 7, M[1], 2); for (let k = 0; k < 3; k++) box(g, s * 11 - 2 + (k & 1), 16 + k * 2, -2 + (k & 1), s * 11 + 1 + (k & 1), 17 + k * 2, 5 - (k & 1), (x, y, z) => z == 5 - (k & 1) ? P.pale[(y & 1) + 1] : [P.stone[1], P.cloth[2], P.wood[2]][k]);
      // Stĺp po boku operadla s hlavicou a kladivom navrchu.
      for (let y = 3; y <= 42; y++) box(g, s * 13 - 2, y, -12, s * 13 + 1, y, -9, (x, yy, z) => yy < 6 || yy > 39 ? M[yy & 1 ? 2 : 1] : (x + z) & 1 ? P.stone[1] : P.stone[3]);
      box(g, s * 13 - 4, 44, -12, s * 13 + 3, 48, -9, (x) => x < s * 13 - 2 || x > s * 13 + 1 ? M[2] : P.wood[2]); box(g, s * 13 - 1, 43, -11, s * 13, 43, -10, M[1], 2); box(g, s * 13 - 1, 45, -8, s * 13, 47, -8, P.lit, 1);
    }
    for (let y = 9; y <= 42; y++) for (let x = -10; x <= 10; x++) { const e = Math.abs(x) > 8 || y > 40; g.set(x, y, -11, P.stone[1]); g.set(x, y, -10, e ? M[1] : P.wood[1]); if (e) g.set(x, y, -9, M[(x + y) & 1 ? 2 : 1], 2); else g.set(x, y, -9, line(P, Math.abs(x), y, 1, 7, hsh) || P.pale[2 + (hsh(x >> 1, y >> 2, 1) > .5 ? 1 : 0)]); }
    // Trojuholníkový štít a na ňom váhy.
    for (let i = 0; i <= 8; i++) box(g, -15 + i * 2, 43 + i, -12, 14 - i * 2, 43 + i, -9, (x, y) => x < -13 + i * 2 || x > 12 - i * 2 || i == 0 ? M[2] : P.stone[2]);
    for (let x = -3; x <= 3; x++) for (let y = -3; y <= 3; y++) { const r = Math.hypot(x, y); if (r < 3.5) g.set(x, 47 + y, -8, r > 2.4 ? M[2] : r > 1 ? P.lit : P.core, r > 2.4 ? 2 : 1); }
    scales(P, g, 0, 51, -11, 13, 11, { tip: 0, r: 3 });
    return g;
  }
  /** Notárska kancelária: šikmý pult s listinou a pečatidlom, nad ním priehradky plné zvitkov. */
  function display() {
    const g = new G(), oak = ['#2c1a10', '#452a18', '#5f3d22', '#7d552f'], w = (x, y, z) => oak[Math.min(3, (hsh(x >> 2, y >> 1, z) * 2.4 + hsh(x, y, z) * 1.2) | 0)];
    box(g, -8, 0, -8, 7, 1, 4, stone); box(g, -8, 2, -8, 7, 9, 2, w); for (const x of [-8, 7]) box(g, x, 2, 3, x, 10, 3, M[1], 2); for (const a of [-7, 1]) box(g, a, 3, 3, a + 5, 8, 3, (x, y) => x == a || x == a + 5 || y == 3 || y == 8 ? oak[3] : oak[1]);
    for (let z = -2; z <= 5; z++) { const y = 10 + Math.floor((5 - z) / 3); box(g, -8, y, z, 7, y, z, z == 5 ? oak[3] : w); box(g, -5, y + 1, z, 2, y + 1, z, (x) => z == 5 || z == -2 ? P.pale[1] : z & 1 && x > -5 && x < 2 ? INK : P.pale[3]); }
    box(g, -1, 13, 2, 1, 13, 4, P.lit, 1); g.set(0, 14, 3, P.core, 1); box(g, 4, 12, 1, 6, 14, 3, P.stone[3]); g.set(5, 15, 2, P.stone[0]); for (let i = 0; i < 8; i++) { g.set(5, 15 + i, 2 - (i >> 1), i > 1 ? P.pale[3] : M[1]); if (i > 2 && i < 7) { g.set(4, 15 + i, 2 - (i >> 1), P.pale[2]); g.set(6, 15 + i, 2 - (i >> 1), P.pale[2]); } }
    box(g, -7, 13, 0, -6, 15, 1, oak[2]); box(g, -7, 16, 0, -6, 16, 1, M[2], 2);
    // Priehradky: štyri krát tri, z každej trčia zvitky s pečaťou.
    box(g, -8, 10, -8, 7, 30, -8, oak[0]); for (const y of [15, 20, 25, 30]) box(g, -8, y, -8, 7, y, -3, (x, yy, z) => z == -3 ? oak[3] : w(x, yy, z)); for (const x of [-8, -3, 2, 7]) box(g, x, 10, -8, x, 30, -3, (a, y, z) => z == -3 ? oak[3] : oak[1]);
    for (let r = 0; r < 3; r++) for (let c = 0; c < 3; c++) { const x = -7 + c * 5, y = 16 + r * 5; for (const [a, b] of [[0, 0], [2, 0], [1, 2]]) { if (hsh(r, c, a) < .2) continue; const out = (hsh(a, r, c) * 3) | 0; roll(g, x + a, y + b, -7, 4 + out); if ((a + r + c) % 3 == 0) g.set(x + a, y + b, -3 + out, P.lit, 1); } }
    box(g, -8, 31, -8, 7, 31, -3, M[1], 2); return g;
  }
  /** Štít kancelárie: na reťazi zvitok s pečaťou a brkom. */
  function shopsign() {
    const g = base.shopsign();
    for (const x of [-2, 1]) for (let y = 0; y <= 15; y++) for (let z = 0; z <= 8; z++) { g.set(x, y, z, null); if (y > 1 && y < 14 && z > 0 && z < 8) g.set(x, y, z, y == 2 || y == 13 ? M[1] : y & 1 && z > 1 && z < 7 && y > 5 ? INK : P.pale[3]); }
    for (const x of [-3, 2]) { for (const [y, z] of [[3, 4], [4, 3], [4, 4], [4, 5], [5, 4]]) g.set(x, y, z, y == 4 && z == 4 ? P.core : P.lit, 1); for (let i = 0; i < 9; i++) { g.set(x, 5 + i, 1 + (i >> 1) + 3, i > 1 ? P.pale[2] : M[1]); if (i > 3) g.set(x, 5 + i, (i >> 1) + 3, P.pale[1]); } }
    return g;
  }
  return { altar, pew, candelabrum, window, throne, display, shopsign };
}
/** Sova posol: kosti ako havran z agentov Elity, zlaté oči a obojok s pečaťou. */
export function owl(P, G) {
  const F = ['#4a3a24', '#6e5836', '#a08656', '#d9c79c'], W = '#f5eeda', out = [], oval = (g, cx, cy, cz, a, b, c, f) => { for (let x = -Math.ceil(a); x <= a; x++) for (let y = -Math.ceil(b); y <= b; y++) for (let z = -Math.ceil(c); z <= c; z++) if ((x / a) ** 2 + (y / b) ** 2 + (z / c) ** 2 <= 1) g.set(cx + x, cy + y, cz + z, f(cx + x, cy + y, cz + z)); };
  const fe = (x, y, z) => z > 4 && Math.abs(x) < 5 ? (y + (x & 1)) % 3 == 0 ? F[2] : W : (y * 2 + x) % 5 == 0 ? F[3] : (x + z + y) % 3 == 0 ? F[0] : F[1], part = (name, bone, pivot, g) => ({ name, bone, pivot, g });
  const b = new G(); oval(b, 0, 11, 0, 6, 8, 6.4, fe); for (const s of [-3, 3]) { for (let y = 1; y < 4; y++) for (const z of [1, 2]) b.set(s, y, z, F[3]); for (const d of [-1, 0, 1]) for (let z = 2; z < 6; z++) b.set(s + d, 0, z, z > 4 ? '#1a191c' : '#d8a03a'); }
  for (let i = -3; i <= 3; i++) for (let j = 0; j < 8; j++) b.set(i, 7 - (j >> 1) - (Math.abs(i) >> 1), -6 - j, j > 5 ? P.silver[2] : F[(i + j + 9) % 3 ? 1 : 2], j > 5 ? 2 : 0);
  for (let a = 0; a < 48; a++) { const t = a / 48 * Math.PI * 2; b.set(Math.round(Math.sin(t) * 5.6), 17, Math.round(Math.cos(t) * 5.8), P.silver[a & 1 ? 1 : 2], 2); } for (let x = -1; x <= 1; x++) for (let y = 13; y <= 15; y++) b.set(x, y, 7, x || y != 14 ? P.lit : P.core, 1);
  out.push(part('body', 'body', [0, 10, 0], b));
  const h = new G(); oval(h, 0, 23, 0, 7.4, 6.2, 6.4, (x, y, z) => (x + y * 2) % 5 == 0 ? F[2] : F[1]);
  for (const s of [-1, 1]) for (let x = -4; x <= 4; x++) for (let y = -4; y <= 4; y++) { const r = Math.hypot(x, y), X = s * 3.5 + x + (s > 0 ? .5 : -.5); if (r > 4.2 || X * s < 0) continue; h.set(Math.trunc(X), 23 + y, r > 3.2 ? 6 : 7, r < 1.2 ? '#0e0d0f' : r < 2.5 ? P.lit : r > 3.4 ? F[0] : W, r >= 1.2 && r < 2.5 ? 1 : 0); }
  for (let i = 0; i < 4; i++) for (let x = -1; x <= 1; x++) if (Math.abs(x) <= 1.4 - i * .4) h.set(x, 21 - i, 8, i < 3 ? '#d8a03a' : '#8a6420'); for (const s of [-1, 1]) for (let i = 0; i < 6; i++) for (const z of [1, 2]) { h.set(s * (4 + (i >> 1)), 28 + i, z, i > 4 ? P.silver[2] : F[i & 1]); if (i < 3) h.set(s * (5 + (i >> 1)), 28 + i, z, F[0]); }
  out.push(part('head', 'head', [0, 18, 0], h));
  for (const s of [-1, 1]) { const g = new G(); for (let i = 0; i < 24; i++) { const L = i < 10 ? 9 + i * .5 : 14 - (i - 10) * .5; for (let j = 0; j < L; j++) { if (j > L - (i % 4) * .9) continue; const c = j > L - 3 ? W : j % 4 == 3 ? F[3] : F[(i >> 1) + j & 1 ? 1 : 2]; g.set(s * (6 + i), 15 + (j < 3 ? 1 : 0), 4 - j, c); g.set(s * (6 + i), 14 + (j < 3 ? 1 : 0), 4 - j, F[0]); } } out.push(part(s < 0 ? 'wing_r' : 'wing_l', s < 0 ? 'wing_b' : 'wing_a', [s * 5.5, 15, 0], g)); }
  return out;
}
