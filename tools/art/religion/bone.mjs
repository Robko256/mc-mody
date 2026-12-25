// Kult Nekromanta: paleta kosti a karmínu, lebka namiesto mory a kusy, ktoré má len on. Používa ho furniture.mjs s parametrom necro.
export const PALETTE = { pale: ['#8f7f66', '#b8a88a', '#d8cab0', '#efe5d2'], stone: ['#110c0e', '#1f181b', '#2e2528', '#463a3d'], wood: ['#1a1110', '#2a1a17', '#3b2722', '#553a30'], cloth: ['#2a070e', '#4a0d18', '#741629', '#a3243a'], silver: ['#8d7d64', '#c4b494', '#ece2cc'], wax: ['#cfbf9f', '#efe4cc'], lit: '#ff3f55', core: '#ffd9d4', warm: '#ffb070' };
/** Fialové a ružové odtiene spoločných modelov: sýte na karmín, bledé na pergamen. */
export function hue(c) {
  const [r, g, b] = [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16) / 255), hi = Math.max(r, g, b), lo = Math.min(r, g, b), d = hi - lo, l = (hi + lo) / 2; if (!d) return c;
  const h = ((hi == r ? (g - b) / d + 6 : hi == g ? (b - r) / d + 2 : (r - g) / d + 4) * 60) % 360; if (h < 245 || h > 335) return c;
  const s = d / (1 - Math.abs(2 * l - 1)), [H, S] = s > .42 ? [352, Math.min(.8, s)] : [38, .3], C = (1 - Math.abs(2 * l - 1)) * S, X = C * (1 - Math.abs(H / 60 % 2 - 1)), m = l - C / 2, [R, G, B] = H > 300 ? [C, 0, X] : [C, X, 0];
  return '#' + [R, G, B].map(v => Math.round((v + m) * 255).toString(16).padStart(2, '0')).join('');
}
/** Lebka spredu: 0 nič, 3 diera, 4 oko, 5 kosť (rovnaké kódy, aké dáva mora). */
const face = (u, v) => {
  const skull = u * u + ((v - .32) / .9) ** 2 < 1 || Math.abs(u) < .7 && v > -.78 && v < .2 || Math.abs(u) < .56 && v > -1.12 && v < -.7; if (!skull) return 0;
  const eye = Math.hypot(Math.abs(u) - .42, (v - .05) * 1.1); if (eye < .29) return eye < .15 ? 4 : 3;
  if (v < -.18 && v > -.45 && Math.abs(u) < .2 + v * .1) return 3;
  if (v < -.6 && v > -.92 && Math.abs(Math.abs(u * 3.4) % 1 - .5) < .22) return 3;
  return 5;
};
export const GLOW = '#ff3a48', RAISE = 36;
export const skull = (g, cx, cy, s, set) => { for (let x = -s; x <= s; x++) for (let y = -Math.ceil(s * 1.15); y <= Math.ceil(s * 1.25); y++) { const k = face(x / (s + .3), y / (s + .3)); if (k) set(cx + x, cy + y, k); } };
/** Lebka ako znak kultu; oproti more je širšia, preto menšia. */
export const sign = (g, cx, cy, s, set) => skull(g, cx, cy, Math.max(3, Math.round(s * .75)), set);
/** Priestorová lebka: klenba, tvár, sánka, očné jamky so svetlom, zuby. {@code flat} ju splošťuje na stenu. */
export function head(P, g, cx, cy, cz, s, { on = 1, flat = 1, hsh }) {
  const S = s + .3, D = Math.round(s * 1.15 * flat);
  for (let x = -s; x <= s; x++) for (let y = -Math.ceil(s * 1.15); y <= Math.ceil(s * 1.25); y++) for (let z = -D; z <= D; z++) {
    const u = x / S, v = y / S, w = z / S / flat, vault = u * u + ((v - .32) / .9) ** 2 + ((w + .12) / 1.05) ** 2 < 1, cheek = Math.abs(u) < .7 - (v < -.45 ? .06 : 0) && v > -.78 && v < .2 && w > -.35 && w < .84 - Math.abs(u) * .25, jaw = Math.abs(u) < .56 && v > -1.12 && v < -.7 && w > -.2 && w < .8 - Math.abs(u) * .25;
    if (!vault && !cheek && !jaw) continue;
    const k = face(u, v), front = w > .5;
    if (front && k == 4) { if (w < .62) g.set(cx + x, cy + y, cz + z, on ? P.lit : P.cloth[1], on); continue; }
    if (front && k == 3) { if (w < .66) g.set(cx + x, cy + y, cz + z, '#0b0709'); continue; }
    const crack = s > 5 && Math.abs(u - .3 - .12 * Math.sin(v * 9)) < .05 && v > .55;
    g.set(cx + x, cy + y, cz + z, crack ? P.pale[0] : P.pale[Math.max(0, Math.min(3, Math.floor(1.4 + v * .8 + hsh(x >> 1, y >> 1, z >> 1) * 1.2)))]);
  }
}
/** Dlhá kosť s hlavicami medzi dvoma bodmi. */
export function bone(P, g, a, b, r = 1) {
  const n = Math.ceil(Math.hypot(...a.map((v, i) => b[i] - v)) * 1.5);
  for (let i = 0; i <= n; i++) { const t = i / n, R = r + (t < .09 || t > .91 ? 1 : 0), [x, y, z] = a.map((v, j) => Math.round(v + (b[j] - v) * t)); for (let X = -R; X <= R; X++) for (let Y = -R; Y <= R; Y++) for (let Z = -R; Z <= R; Z++) if (X * X + Y * Y + Z * Z <= R * R + .5) g.set(x + X, y + Y, z + Z, P.pale[Y > 0 ? 3 : Y < 0 ? 1 : 2]); }
}
/** Vlastné kusy a doplnky k spoločným modelom. */
export function pieces(H) {
  const { P, G, box, disc, candle, stone, wood, hsh, base } = H, sk = (g, x, y, z, s, o) => head(P, g, x, y, z, s, { hsh, ...o }), B = (g, a, b, r) => bone(P, g, a, b, r);
  /** Oltár: na pokrývke veľká lebka s plameňom v temene, pred ňou skrížené kosti, po stranách menšie lebky. */
  function altar() {
    const g = base.altar(); for (let x = -7; x <= 7; x++) for (let y = 18; y < 34; y++) for (let z = -8; z <= 8; z++) g.set(x, y, z, null);
    sk(g, 0, 26, -1, 7); B(g, [-9, 19, 8], [8, 20, 5]); B(g, [9, 19, 8], [-8, 20, 4]);
    for (const [y, r] of [[35, 3], [36, 2], [37, 2], [38, 1], [40, 0], [41, 0]]) disc(g, 0, y, -2, r, (x, yy, z) => x * x + (z + 2) ** 2 < r ? P.core : P.lit, 1);
    for (const s of [-1, 1]) { sk(g, s * 19, 20, 5, 3); for (let i = 0; i < 4; i++) box(g, s > 0 ? 7 : -10, 5 + i * 2, 6, s > 0 ? 10 : -7, 5 + i * 2, 7, P.pale[2]); }
    return g;
  }
  /** Lavica: operadlo z rebier na chrbtici, na bočnici lebka. */
  function pew() {
    const g = base.pew(); for (let x = -7; x <= 6; x += 3) for (let y = 9; y <= 17; y++) g.set(x, y, -3 - Math.floor((y - 8) / 5), P.pale[y & 1 ? 1 : 2]);
    for (let y = 11; y <= 16; y++) for (let x = -3; x <= 2; x++) for (const z of [-5, -4, -3]) g.set(x, y, z, z == -3 ? null : P.wood[2]);
    sk(g, 0, 14, -3, 3, { flat: .6 }); return g;
  }
  /** Svietnik: stĺp je chrbtica, v strede lebka, ktorá zhasne so sviečkami. */
  function candelabrum(on) {
    const g = base.candelabrum(on); for (let y = 4; y < 29; y += 3) { box(g, -1, y, -1, 2, y, 2, P.pale[2]); box(g, -2, y, 0, 3, y, 1, P.pale[1]); g.set(0, y, -2, P.pale[1]); g.set(1, y, -2, P.pale[1]); }
    sk(g, 0, 15, 2, 4, { on }); return g;
  }
  /** Stena za oltárom (8 kociek na blok): za trónom rozprestreté rebrá ako krídla a skrížené kosy s karmínovým svetlom na ostrí. */
  function window() {
    const g = new G();
    for (const s of [1, -1]) {
      for (let i = 0; i <= 74; i++) { const x = Math.round(s * (-24 + i * .62)), y = -23 + Math.round(i * .72); box(g, x - 1, y, 0, x + 1, y + 1, 1, i % 12 < 2 ? P.pale[2] : P.wood[i % 5 ? 2 : 3]); }
      for (let i = 0; i <= 40; i++) { const a = i / 40, x = s * (22 + 14 * Math.sin(a * 2.4)), y = 32 - a * 34 + 4 * Math.sin(a * 3), w = Math.round(6 * Math.sin(Math.min(1, a * 1.15 + .25) * Math.PI * .92) + 1); for (let k = 0; k <= w; k++) g.set(Math.round(x - s * k), Math.round(y), k == 0 ? 1 : 2, k == 0 ? P.lit : k == w ? P.pale[1] : k == 1 ? P.core : P.stone[3], k < 2 ? 1 : 2); for (let k = 1; k <= w; k++) g.set(Math.round(x - s * k), Math.round(y) - 1, 1, P.stone[2]); }
    }
// Rebrá ako krídla: šesť párov z chrbtice, na koncoch karmínové svetlo. Stred zakrýva trón.
    for (const s of [1, -1]) for (let r = 0; r < 6; r++) { const L = [15, 20, 23, 23, 20, 15][r], y0 = 19 - r * 6; for (let i = 0; i <= L * 2; i++) { const a = i / L / 2, x = s * (2 + a * L), y = y0 + 6 * Math.sin(a * 2.6) - a * a * 11, z = 1 + Math.round(3.4 * Math.sin(a * 2.7)), w = a < .86 ? 1 : 0; for (let k = -w; k <= w; k++) g.set(x, y + k, z, a > .93 ? P.lit : P.pale[k > 0 ? 3 : k < 0 ? 1 : 2], a > .93 ? 1 : 0); g.set(x, y, z - 1, P.pale[0]); } }
    for (let y = -22; y <= 26; y++) box(g, -2, y, 0, 2, y, y % 5 < 3 ? 3 : 1, P.pale[y % 5 == 1 ? 3 : y % 5 < 3 ? 2 : 0]);
    return g;
  }
  /** Trón (14 kociek na blok): sedadlo na stehenných kostiach, operadlo z chrbtice a rebier na karmíne, nad ním lebka s korunou. */
  function throne() {
    const g = new G(); box(g, -13, 0, -11, 13, 1, 9, stone); box(g, -12, 2, -10, 12, 2, 8, P.stone[3]);
    for (const s of [1, -1]) { for (const z of [-7, 5]) { B(g, [s * 9, 3, z], [s * 9, 8, z], 1); } B(g, [s * 11, 14, -7], [s * 11, 14, 5], 1); B(g, [s * 11, 4, 5], [s * 11, 13, 5], 1); sk(g, s * 11, 16, 6, 3); }
    box(g, -10, 7, -8, 10, 8, 6, wood); box(g, -9, 9, -7, 9, 9, 6, (x, y, z) => P.cloth[(x + z) & 3 ? 2 : 3]); box(g, -9, 4, 6, 9, 8, 6, (x, y) => y == 4 ? P.pale[2] : P.cloth[(x + 20) % 4 ? 2 : 1]);
    for (let y = 9; y <= 38; y++) { const w = Math.round(y < 30 ? 9 + (y - 9) * .1 : 11 - (y - 30) * .5); box(g, -w, y, -10, w, y, -9, (x, yy, z) => Math.abs(x) >= w - 1 ? P.pale[y % 4 ? 2 : 1] : z == -9 ? P.cloth[(x + y) % 5 ? 1 : 2] : P.wood[1]); }
    for (let y = 10; y <= 34; y++) box(g, -1, y, -9, 1, y, y % 3 ? -8 : -7, P.pale[y % 3 ? 1 : 3]);
    for (let r = 0; r < 5; r++) for (let i = 0; i <= 10; i++) for (const s of [1, -1]) { const a = i / 10, x = Math.round(s * (1 + (8 - Math.abs(r - 3)) * Math.sin(a * 1.9))), y = 31 - r * 4 - Math.round(a * 3 + a * a * 2), z = -8 + Math.round(3 * Math.sin(a * 3)); g.set(x, y, z, P.pale[3]); g.set(x, y - 1, z, P.pale[1]); }
    for (const s of [1, -1]) for (let i = 0; i < 5; i++) B(g, [s * (6 + i), 36 - i * 2, -9], [s * (13 + i * 1.5), 47 - i * 6, -10], 0);
    sk(g, 0, 41, -6, 7); for (let i = -3; i <= 3; i++) { const h = 7 - Math.abs(i) + (i ? 0 : 2); for (let y = 0; y < h; y++) box(g, i * 2, 48 - Math.abs(i) + y, -5, i * 2 + (y < 3 ? 1 : 0), 48 - Math.abs(i) + y, -4, P.pale[y > h - 3 ? 3 : 2]); } g.set(0, 57, -5, P.lit, 1);
    return g;
  }
  /** Tovar pohrebníctva: otvorená rakva opretá o stojan, karmínová výstelka, pri nohách urny a lampáš. */
  function display() {
    const g = new G(), oak = ['#2c1a14', '#44291d', '#5e3a28', '#7a5036'], half = y => y < 20 ? 4.2 + (y - 3) * .19 : 7.4 - (y - 20) * .42, tilt = y => -2 - Math.floor(y / 6);
    box(g, -8, 0, -8, 7, 1, 7, stone); box(g, -8, 2, -7, 7, 2, 6, P.stone[3]);
    for (let y = 3; y <= 30; y++) { const w = Math.round(half(y)); for (let x = -w; x < w; x++) for (let d = 0; d < 5; d++) { const wall = x == -w || x == w - 1 || y == 3 || y == 30 || d == 0; if (wall) g.set(x, y, tilt(y) + d - 1, d == 4 ? oak[3] : oak[(hsh(x, y >> 2, d) * 3) | 0]); else if (d == 1) g.set(x, y, tilt(y) + d - 1, P.cloth[(x + y) % 4 == 0 && (x - y) % 4 == 0 ? 3 : (x + y) % 4 == 0 ? 1 : 2]); } }
    box(g, -3, 24, -4, 2, 27, -4, P.pale[3]); for (const s of [-8, 7]) box(g, s, 3, -8, s, 26, -7, oak[1]); box(g, -8, 26, -8, 7, 26, -8, oak[2]);
    const urn = (x, z, c) => { for (const [y, r] of [[3, 1], [4, 2], [5, 2], [6, 2], [7, 1], [8, 2], [9, 1]]) disc(g, x, y, z, r, (a, yy, b) => yy == 6 ? P.pale[3] : c[(a + b) & 1], 2); g.set(x, 10, z, P.pale[3]); };
    urn(-5, 4, [P.stone[3], P.stone[2]]); urn(5, 4, [P.cloth[2], P.cloth[1]]); box(g, -1, 3, 3, 1, 3, 5, P.silver[0], 2); box(g, -1, 4, 3, 1, 7, 5, (x, y, z) => Math.abs(x) == 1 && z != 4 ? P.silver[0] : P.warm, 1); box(g, -1, 8, 3, 1, 8, 5, P.silver[1], 2);
    return g;
  }
  /** Štít pohrebníctva: namiesto sviečky rakva s lebkou. */
  function shopsign() {
    const g = base.shopsign();
    for (const x of [-2, 1]) for (let y = 1; y <= 14; y++) for (let z = 0; z <= 8; z++) { const w = y < 9 ? 1.9 + (y - 1) * .2 : 3.6 - (y - 9) * .42, d = Math.abs(z - 4); g.set(x, y, z, null); if (d <= w) g.set(x, y, z, d > w - 1 || y == 1 || y == 14 ? P.pale[2] : P.stone[1]); }
    for (const x of [-2, 1]) skull(g, 4, 9, 2, (z, y, k) => g.set(x + (x < 0 ? -1 : 1), y, z, k == 4 ? P.lit : k == 3 ? P.stone[0] : P.pale[3], k == 4 ? 1 : 0)); return g;
  }
  /** Duša okolo pápeža: malá lebka, za ktorou horí chvost plameňa. */
  function soul() {
    const g = new G(); sk(g, 0, 0, 0, 5);
    for (let i = 0; i < 16; i++) { const r = Math.max(0, Math.round(4 - i * .28)), dx = Math.round(Math.sin(i * .55) * i * .16); for (let x = -r; x <= r; x++) for (let y = -r; y <= r; y++) if (x * x + y * y <= r * r + .5 && !g.has(x + dx, y + 2 + (i >> 2), -5 - i) && hsh(x, y, i) > i * .035) g.set(x + dx, y + 2 + (i >> 2), -5 - i, i < 4 && x * x + y * y < 5 ? P.core : i > 11 ? P.cloth[3] : P.lit, 1); }
    return g;
  }
  return { soul, altar, pew, candelabrum, window, throne, display, shopsign };
}
