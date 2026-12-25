// Kult Prízraka: porcelánová biela, čierna a striebro, maska namiesto mory a kusy, ktoré má len on. Používa ho furniture.mjs s parametrom phantom.
export const PALETTE = { pale: ['#8b8b95', '#b9b9c4', '#dedee6', '#f8f8fc'], stone: ['#0d0d11', '#17171d', '#25252e', '#3a3a46'], wood: ['#141216', '#221e24', '#352f37', '#524954'], cloth: ['#17171e', '#2a2a34', '#454552', '#767686'], silver: ['#62626e', '#a2a2b0', '#e8e8f0'], wax: ['#d2d2dc', '#f4f4f8'], lit: '#cdd8f2', core: '#ffffff', warm: '#ffd9a0' };
export const GLOW = '#dfe6fa', RAISE = 35;
/** Fialové odtiene spoločných modelov na sivú; svetlosť ostáva. */
export function hue(c) {
  const [r, g, b] = [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16) / 255), hi = Math.max(r, g, b), lo = Math.min(r, g, b), d = hi - lo, l = (hi + lo) / 2; if (!d) return c;
  const h = ((hi == r ? (g - b) / d + 6 : hi == g ? (b - r) / d + 2 : (r - g) / d + 4) * 60) % 360; if (h < 245 || h > 335) return c;
  return '#' + [l * .97, l * .97, Math.min(1, l * 1.05)].map(v => Math.round(v * 255).toString(16).padStart(2, '0')).join('');
}
/** Obrys tváre: hore široká, k brade sa zužuje; > 0 je vnútri. */
const oval = (u, v) => { const w = v > .1 ? .78 * Math.sqrt(Math.max(0, 1 - ((v - .1) / .9) ** 2 * .9)) : .78 - (.1 - v) ** 1.6 * .5; return v > 1 || v < -1 ? -1 : w - Math.abs(u); };
/** Maska spredu v kódoch mory: 5 kovový okraj, 4 oči, 2 ústa, 1 prasklina cez polovicu, 3 porcelán. */
const face = (u, v, e) => {
  const k = oval(u, v); if (k < 0) return 0; if (k < Math.max(.09, e * .9) || v > 1 - e) return 5;
  if (Math.abs(v - .22 - Math.abs(u) * .18) < Math.max(.13, e * .7) && Math.abs(Math.abs(u) - .36) < Math.max(.2, e)) return 4;
  if (Math.abs(v + .5 - u * u * .7) < Math.max(.06, e * .5) && Math.abs(u) < .4) return 2;
  return e < .2 && Math.abs(u) < e * .55 && v > .3 ? 1 : 3;
};
export const sign = (g, cx, cy, s, set) => { for (let x = -s; x <= s; x++) for (let y = -s; y <= s; y++) { const k = face(x / (s + .3), y / (s + .3), 1 / s); if (k) set(cx + x, cy + y, k); } };
/** Päť masiek pápeža podľa konceptu: pokoj, hnev, smútok, strach, závisť. Porcelán, tmavý porcelán a farba, ktorá svieti. */
const MASKS = [['#f1f0f4', '#c9c8d2', '#dfe8ff'], ['#efe9ea', '#c6bcc0', '#e8323f'], ['#edf0f5', '#bcc6d6', '#4f9dff'], ['#1b1b22', '#30303a', '#ffffff'], ['#f3ecd9', '#d0c29c', '#f2b12c']];
/**
 * Maska v priestore: vypuklá, s nosom a výrazom. {@code k} = ktorá z piatich, H = polovica výšky, {@code split} = pravá polovica z čierneho porcelánu.
 * {@code put(x, y, z, farba, svetlo)} dostane miesto od stredu masky.
 */
export function mask(put, k, H, split = 0, bold = 0) {
  const [A, B, C] = MASKS[k], W = Math.ceil(H * .82), e = 1 / H, thick = Math.max(1, Math.round(H * .12)), dark = ['#15151b', '#2a2a34'];
  for (let x = -W; x <= W; x++) for (let y = -H; y <= H; y++) {
    const u = x / H, v = y / H, a = Math.abs(u), d = oval(u, v); if (d < 0) continue;
    const bulge = Math.round(H * .34 * Math.sqrt(Math.max(0, 1 - (u / .8) ** 2)) * Math.sqrt(Math.max(0, 1 - v * v * .8))), nose = Math.abs(u) < .11 && v < .16 && v > -.26 ? Math.round(H * .13 * (1 - (v + .26) / .5)) + 1 : 0;
    const right = split && x > 0, main = right ? dark[0] : A, side = right ? dark[1] : B, line = right ? '#f4f4f8' : k == 3 ? '#0a0a0e' : '#1a1a22';
    let c = d < Math.max(.07, e * .8) || (hash(x, y) > .93) ? side : main, o = 0; const put2 = (cc, oo) => { c = cc; o = oo; };
    // Oči podľa výrazu.
    const tilt = [0, -.55, .4, 0, .15][k], ex = a - .37, ey = v - .2 - ex * tilt * (k == 1 ? -1 : 1), wide = [.24, .24, .2, .19, k == 4 && x > 0 ? .24 : .18][k], high = Math.max(e * .6, [.045, .1, .07, .2, x > 0 ? .035 : .12][k] + bold);
    const lid = H > 12 ? (1 - (ex / wide) ** 2) * (ey > 0 ? 2.6 : 1.2) : 1; // veľká maska má mandľové oči
    if (Math.abs(ex) < wide && Math.abs(ey) < high * lid) put2(k == 3 && Math.abs(ex) < .08 && Math.abs(ey) < .09 ? '#0a0a0e' : right || k == 0 ? '#ffffff' : C, 1);
    else if (k == 2 && Math.abs(ex + .04) < Math.max(.055, e * .5) && v < .2 && v > -.62) put2(C, 1); // slzy
    else if (Math.abs(ex) < wide + .04 && ey > high * Math.max(1, lid) + .1 && ey < high * Math.max(1, lid) + .1 + Math.max(.07, e)) put2(k == 1 || k == 2 || k == 4 ? C : line, k == 1 || k == 2 || k == 4 ? 1 : 0);
    // Ústa.
    const m = v + .56;
    if (k == 0 && Math.abs(m) < Math.max(.035, e * .5) && a < .22) put2(line, 0);
    if (k == 1 && Math.abs(m) < .13 && a < .36) put2(Math.floor((x + 99) / Math.max(1, Math.round(H * .13))) & 1 ? '#15151b' : '#fbfbff', 0);
    if (k == 2 && Math.abs(m - .06 + a * a * 1.2) < Math.max(.05, e * .5) && a < .32) put2(line, 0);
    if (k == 3 && Math.abs(m - .02) < .16 && a < .14) put2(Math.abs(m - .02) < .16 - e && a < .14 - e ? '#0a0a0e' : '#ffffff', Math.abs(m - .02) < .16 - e && a < .14 - e ? 0 : 1);
    if (k == 4 && Math.abs(m - .03 - u * .35 - a * a * .5) < Math.max(.06, e * .5) && a < .42) put2(C, 1);
    for (let z = 0; z <= thick; z++) put(x, y, bulge + nose - thick + z, z == thick ? c : side, z == thick ? o : 0);
    for (let z = 1; z <= nose; z++) put(x, y, bulge + z - 1, side, 0);
  }
  // Rohy hnevu, hroty koruny závisti a tykadlá strachu.
  if (k == 1) for (const s of [-1, 1]) for (let i = 0; i < H * .7; i++) for (let j = 0; j < Math.max(1, H * .2 - i * .28); j++) put(Math.round(s * (H * .42 + i * .3 + j)), Math.round(H * .72 + i), 0, i & 1 ? '#a3202c' : C, 1);
  if (k == 4) for (const q of [-.42, -.14, .14, .42]) for (let i = 0; i < H * (.5 - Math.abs(q) * .4); i++) for (let j = 0; j <= (i < H * .15 ? 1 : 0); j++) put(Math.round(q * H) + j, Math.round(H * (.98 - Math.abs(q) * .25)) + i, 0, C, 1);
  if (k == 3) for (const s of [-1, 1]) for (let i = 0; i < H * .45; i++) put(Math.round(s * (H * .2 + i * .5)), Math.round(H * .95) + i, 0, '#ffffff', 1);
}
const hash = (x, y) => { let h = Math.imul(x, 374761393) ^ Math.imul(y, 668265263); h = Math.imul(h ^ h >>> 13, 1274126177); return ((h ^ h >>> 16) >>> 0) / 4294967296; };

/** Vlastné kusy a doplnky k spoločným modelom. */
export function pieces(H) {
  const { P, G, box, disc, candle, stone, wood, hsh, base } = H, M = P.silver, RED = ['#4a1220', '#6e1a2c', '#96283e'];
  const at = (g, X, Y, Z, f = 1) => (x, y, z, c, o) => g.set(X + x * f, Y + y, Z + z * f, c, o);
  /** Zrkadlo v ráme v rovine x-y: sklo so šikmými odleskami. */
  const glass = (x, y) => { const d = (x + y * .8 + 200) % 13; return d < 2 ? [P.core, 1] : d < 3.2 ? [P.lit, 1] : [['#7f8798', '#949cad', '#aab2c2'][(hsh(x >> 1, y >> 1, 3) * 3) | 0], 2]; };
  const mirror = (g, cx, cy, z, a, b) => { for (let x = -a - 2; x <= a + 2; x++) for (let y = -b - 2; y <= b + 2; y++) { const r = Math.hypot(x / (a + .4), y / (b + .4)), R = Math.hypot(x / (a + 2.4), y / (b + 2.4)); if (r <= 1) { const [c, o] = glass(x, y); g.set(cx + x, cy + y, z, c, o); } else if (R <= 1) for (let k = 0; k < 2; k++) g.set(cx + x, cy + y, z + k, M[(Math.floor((Math.atan2(y, x) + 4) * 5) & 1) + 1], 2); } };
  /** Oltár: na stojane maska rozdelená na bielu a čiernu, po stranách zrkadlá, pred ňou dve zložené masky. */
  function altar() {
    const g = base.altar(); for (let x = -7; x <= 7; x++) for (let y = 18; y < 36; y++) for (let z = -8; z <= 8; z++) g.set(x, y, z, null);
    disc(g, 0, 18, -3, 4, M[1], 2); disc(g, 0, 19, -3, 2, M[2], 2); box(g, 0, 20, -4, 0, 23, -3, M[1], 2); mask(at(g, 0, 31, -4), 0, 9, 1);
    for (const s of [-1, 1]) { mirror(g, s * 10, 26, -5, 3, 5); box(g, s * 10, 17, -5, s * 10, 19, -4, M[1], 2); }
    for (const [x, k] of [[-10, 2], [10, 1]]) mask((a, y, z, c, o) => g.set(x + a, 17 + z, 4 - y, c, o), k, 4);
    return g;
  }
  /** Lavica divákov: na operadle tri malé masky v striebornom ráme. */
  function pew() {
    const g = base.pew(); for (const x of [-4, 3]) box(g, x, 12, -5, x, 15, -5, P.wood[1]); box(g, -1, 13, -4, 0, 14, -4, P.wood[1]);
    for (let y = 10; y <= 17; y++) for (let x = -7; x <= 6; x++) { const z = -4 - Math.floor((y - 8) / 5) + 2; g.set(x, y, z, y == 10 || y == 17 || x == -7 || x == 6 ? M[1] : P.stone[1], y == 10 || y == 17 || x == -7 || x == 6 ? 2 : 0); }
    for (const [x, k] of [[-5, 0], [-1, 3], [3, 4]]) for (let a = 0; a < 3; a++) for (let b = 0; b < 5; b++) { const y = 11 + b, z = -4 - Math.floor((y - 8) / 5) + 3; if (b == 0 && a != 1) continue; const eye = b == 3 && a != 1, mouth = b == 1 && a == 1; g.set(x + a, y, z, eye ? MASKS[k][2] : mouth ? '#15151b' : MASKS[k][0], eye ? 1 : 0); }
    return g;
  }
  /** Svietnik: na ramenách visia na stužkách štyri masky. */
  function candelabrum(on) {
    const g = base.candelabrum(on);
    for (const [x, y, k] of [[12, 13, 1], [-13, 13, 2], [6, 10, 4], [-7, 10, 3]]) { for (let i = 0; i < 5; i++) g.set(x + (i & 1), y + 4 + i, 1, k & 1 ? RED[2] : M[2]); mask((a, b, c, col, o) => g.set(x + a, y + b, 1 + c, o && !on ? M[1] : col, on ? o : 0), k, 4); }
    return g;
  }
  /** Stena za trónom (8 kociek na blok): javisko s oponou, v ňom obrovská maska z dvoch polovíc a okolo nej päť tvárí pápeža. */
  function window() {
    const g = new G();
    // Opona v záhyboch: čierny zamat s vínovým rubom, zviazaná striebrom; hore lambrekýn so strapcami.
    for (const s of [-1, 1]) for (let y = -24; y <= 37; y++) { const tie = Math.exp(-(((y + 4) / 9) ** 2)) * 8, inner = Math.round(27 + tie - Math.max(0, y - 14) * .55); for (let x = inner; x <= 41; x++) { const f = Math.sin((x + tie) * 1.15 + y * .04), z = 2 + Math.round(f * 1.6), edge = x - inner < 2; box(g, s * x, y, 0, s * x, y, z, edge ? RED[f > 0 ? 2 : 1] : Math.abs(y + 4) < 2 ? M[2] : P.cloth[f > .5 ? 3 : f > -.3 ? 2 : 1], !edge && Math.abs(y + 4) < 2 ? 2 : 0); } }
    for (let x = -41; x <= 41; x++) { const w = ((x + 410) % 14 - 6.5) / 7, y0 = 34 - Math.round((1 - w * w) * 6), z = 5 + Math.round((1 - w * w) * 2); for (let y = y0; y <= 40; y++) box(g, x, y, 1, x, y, z, y < y0 + 2 ? M[(x & 1) + 1] : y > 38 ? M[1] : RED[Math.min(2, Math.max(0, Math.round((1 - w * w) * 1.6 + hsh(x, y, 2) * .6)))], y < y0 + 2 || y > 38 ? 2 : 0); }
    for (let x = -26; x <= 26; x++) for (let y = -24; y <= 33; y++) if (!g.has(x, y, 0)) g.set(x, y, 0, hsh(x, y, 6) > .985 ? '#4a4a58' : P.stone[Math.abs(x) + Math.abs(y - 8) < 40 ? 1 : 0]);
    const big = at(g, 0, 8, 1); mask((x, y, z, c, o) => big(x, y, Math.round(z * .4), c, o), 0, 25, 1, .025); // plytšia, aby nezakryla trón
    // Prasklina medzi polovicami svieti.
    for (let y = -15; y <= 32; y++) { const x = Math.round(Math.sin(y * .9) * 1.2 + Math.sin(y * .37)); let z = 0; while (g.has(x, y, z + 1)) z++; if (z > 2) { g.set(x, y, z, P.core, 1); if (y % 3) g.set(x + 1, y, z, P.lit, 1); } }
    for (const [x, y, k] of [[-31, 20, 4], [31, 20, 1], [-34, 7, 2], [34, 7, 3]]) mask(at(g, x, y, 7), k, 6);
    return g;
  }
  /** Trón (14 kociek na blok): polovica biela, polovica čierna, operadlo je zrkadlo, na opierkach masky. */
  function throne() {
    const g = new G(), col = (x, y, z) => x < 0 ? P.pale[(hsh(x >> 1, y >> 1, z >> 1) * 2 | 0) + 1] : P.stone[(hsh(x >> 1, y >> 1, z >> 1) * 2 | 0) + 1];
    disc(g, 0, 0, 0, 14, stone); disc(g, 0, 1, 0, 14, (x, y, z) => x * x + z * z > 165 ? M[1] : P.stone[2]); disc(g, 0, 2, 0, 12, (x, y, z) => (x + z) & 2 ? P.pale[2] : P.stone[1]);
    box(g, -10, 3, -8, 10, 8, 6, col); box(g, -11, 9, -9, 11, 9, 7, M[1], 2); box(g, -9, 10, -7, 9, 11, 6, (x, y, z) => RED[(x + z) & 3 ? 1 : 2]); for (let x = -9; x <= 9; x += 3) g.set(x, 11, 6, M[2], 2);
    for (const s of [-1, 1]) {
      for (const z of [-7, 5]) for (let y = 3; y <= 17; y++) { const r = y > 14 || y < 6 ? 2 : 1; box(g, s * 12 - r, y, z - r + 1, s * 12 + r - 1, y, z + r - 1, y == 6 || y == 14 ? M[2] : s < 0 ? P.pale[2 + (y & 1)] : P.stone[1 + (y & 1)], y == 6 || y == 14 ? 2 : 0); }
      box(g, s * 12 - 2, 18, -9, s * 12 + 1, 19, 7, (x, y, z) => y == 19 ? M[2] : col(s * 5, y, z)); mask(at(g, s * 12, 17, 8), s < 0 ? 2 : 1, 5);
    }
    // Rám zrkadla: hrubý ovál so stuhami, vrch koruny je biela maska.
    for (let x = -12; x <= 12; x++) for (let y = 10; y <= 48; y++) { const u = x / 11.5, v = (y - 29) / 19, r = Math.hypot(u, v); if (r > 1.04) continue; if (r > .82) box(g, x, y, -12, x, y, r > .9 && r < .98 ? -7 : -8, (a, b, c) => c > -9 && r > .9 && r < .98 ? M[(a + b) & 1 ? 2 : 1] : x < 0 ? P.pale[2 + ((a + b) & 1)] : P.stone[1 + ((a + b) & 1)], 0); else { const [c, o] = glass(x, y); g.set(x, y, -10, c, o); g.set(x, y, -11, P.stone[1]); } }
    for (const s of [-1, 1]) for (let i = 0; i < 26; i++) { const t = i / 26, x = s * (12 + Math.round(Math.sin(t * 7) * 2 + t * 3)), y = 45 - i; box(g, x, y, -10, x + 1, y, -9, s < 0 ? P.pale[3] : RED[(i & 3) ? 1 : 2]); }
    mask(at(g, 0, 50, -9), 0, 7, 1); for (const s of [-1, 1]) for (let i = 0; i < 10; i++) for (let j = 0; j < 4 - i * .35; j++) g.set(s * (6 + i), 47 + i + j, -10, M[(i + j) & 1 ? 2 : 1], 2);
    return g;
  }
  /** Pult maskérne: zrkadlo so žiarovkami, dve hlavy s maskami, líčidlá a stuhy v otvorenej zásuvke. */
  function display() {
    const g = new G(), oak = ['#2c1a10', '#452a18', '#5f3d22', '#7d552f'], w = (x, y, z) => oak[Math.min(3, (hsh(x >> 2, y >> 1, z) * 2.4 + hsh(x, y, z) * 1.2) | 0)];
    box(g, -8, 0, -8, 7, 1, 4, oak[0]); box(g, -8, 2, -8, 7, 11, 3, w); for (let r = 0; r < 3; r++) for (const x of [-7, 1]) { const y = 2 + r * 3, out = r == 2 && x < 0 ? 7 : 4; box(g, x, y, 4, x + 5, y + 2, out, (a, b, z) => z == out ? oak[b == y + 2 ? 3 : 2] : a == x || a == x + 5 || b == y ? oak[1] : null); g.set(x + 2, y + 1, out + 1, M[2], 2); g.set(x + 3, y + 1, out + 1, M[2], 2); }
    for (const [x, c] of [[-6, RED[2]], [-5, P.pale[3]], [-4, '#4f9dff'], [-3, '#f2b12c']]) { box(g, x, 9, 5, x, 10 + (x & 1), 6, c); g.set(x, 11, 5, c); }
    box(g, -8, 12, -8, 7, 12, 5, (x, y, z) => z == 5 || Math.abs(x + .5) > 7 ? oak[3] : w(x, y, z));
    // Zrkadlo a svetlá okolo neho.
    box(g, -8, 13, -8, 7, 31, -8, oak[1]); for (let x = -8; x <= 7; x++) for (let y = 13; y <= 31; y++) { const e = x < -6 || x > 5 || y > 29 || y < 15; if (e) box(g, x, y, -7, x, y, -6, oak[(x + y) & 1 ? 2 : 3]); else { const [c, o] = glass(x, y); g.set(x, y, -7, c, o); } }
    for (let y = 16; y <= 30; y += 4) for (const x of [-7, 6]) { g.set(x, y, -5, P.warm, 1); g.set(x, y, -4, '#fff3dc', 1); } for (const x of [-3, 2]) { g.set(x, 30, -5, P.warm, 1); g.set(x, 30, -4, '#fff3dc', 1); }
    for (const [x, k] of [[-4, 4], [4, 0]]) { box(g, x - 1, 13, -2, x + 1, 13, 0, oak[0]); box(g, x, 14, -1, x, 16, -1, oak[2]); for (let a = -3; a <= 3; a++) for (let b = -4; b <= 4; b++) for (let c = -3; c <= 1; c++) if (Math.hypot(a / 3, b / 4.3, c / 3) < 1.02) g.set(x + a, 20 + b, c - 1, '#c9a27e'); mask(at(g, x, 20, 0), k, 4); }
    box(g, -1, 13, 1, 1, 14, 3, RED[1]); g.set(0, 15, 2, '#f1e8f5'); g.set(0, 16, 2, '#f1e8f5'); box(g, -8, 32, -8, 7, 32, -6, M[1], 2); return g;
  }
  /** Štít maskérne: smiech a plač vedľa seba. */
  function shopsign() {
    const g = base.shopsign();
    for (const x of [-2, 1]) for (let y = 0; y <= 15; y++) for (let z = 0; z <= 8; z++) if (y > 0 && y < 15 && z > 0 && z < 8) g.set(x, y, z, null);
    for (const f of [-1, 1]) for (const [Z, Y, happy] of [[2, 9, 1], [6, 5, 0]]) for (let a = -3; a <= 3; a++) for (let b = -4; b <= 4; b++) {
      if (oval(a / 4, b / 4.4) < 0) continue; const eye = b == 1 && Math.abs(a) == 1 || b == 1 && Math.abs(a) == 2, m = happy ? b == -2 && Math.abs(a) < 2 || b == -1 && Math.abs(a) == 2 : b == -1 && Math.abs(a) < 2 || b == -2 && Math.abs(a) == 2, tear = !happy && a == 2 && b < 1 && b > -2;
      for (let x = 1; x <= 2; x++) g.set(f > 0 ? x : -1 - x, Y + b, Z + a, x == 2 && eye ? P.core : x == 2 && tear ? '#4f9dff' : x == 2 && m ? '#15151b' : happy ? P.pale[3] : P.stone[3], x == 2 && (eye || tear) ? 1 : 0);
    }
    return g;
  }
  /** Tváre, ktoré krúžia okolo pápeža. */
  const faces = MASKS.map((_, k) => () => { const g = new G(); mask(at(g, 0, 0, 0), k, 8); return g; });
  return { altar, pew, candelabrum, window, throne, display, shopsign, faces };
}
/** Straka posol: čierna a biela, dlhý chvost, v zobáku ukradnutý prsteň. */
export function magpie(P, G) {
  const F = ['#0e0e13', '#1b1b24', '#2e2e3b', '#55556a'], W = '#f6f6fa', part = (name, bone, pivot, g) => ({ name, bone, pivot, g }), out = [];
  const ball = (g, cx, cy, cz, a, b, c, f) => { for (let x = -Math.ceil(a); x <= a; x++) for (let y = -Math.ceil(b); y <= b; y++) for (let z = -Math.ceil(c); z <= c; z++) if ((x / a) ** 2 + (y / b) ** 2 + (z / c) ** 2 <= 1) g.set(cx + x, cy + y, cz + z, f(x, y, z)); };
  const b = new G(); ball(b, 0, 11, 0, 5, 5.6, 8, (x, y, z) => y < 0 && z < 5 || Math.abs(x) > 3 && z > 0 && z < 5 ? (x + z) % 5 ? W : '#d4d4de' : (x * 2 + z) % 5 == 0 ? F[3] : F[y > 3 ? 2 : 1]);
  for (let i = 0; i < 22; i++) for (let x = -2; x <= 2; x++) if (Math.abs(x) <= (i < 16 ? 2 : (22 - i) / 3)) b.set(x, 12 + (i >> 3), -7 - i, Math.abs(x) == 2 ? F[1] : i % 6 == 5 ? '#6d7ba8' : F[(i >> 1) + x & 1 ? 2 : 3]);
  for (const s of [-2, 2]) { for (let y = 2; y < 6; y++) b.set(s, y, 1, F[1]); for (const d of [-1, 0, 1]) for (let z = 2; z < 4; z++) b.set(s + d, 2, z, F[0]); }
  out.push(part('body', 'body', [0, 10, 0], b));
  const h = new G(); ball(h, 0, 17, 7, 4.4, 4.4, 4.6, (x, y, z) => (x + y) % 4 == 0 ? F[2] : F[1]); for (const s of [-1, 1]) for (const [y, z] of [[17, 9], [18, 9], [17, 10], [18, 10]]) h.set(s * 4, y, z, y == 18 && z == 10 ? '#ffffff' : '#b8c2dc', 1);
  for (let i = 0; i < 6; i++) for (let x = -1; x <= 1; x++) for (const y of [16, 17]) if (Math.abs(x) <= 1.4 - i * .25 && !(y == 17 && i > 4)) h.set(x, y, 11 + i, y == 17 ? F[2] : F[0]);
  for (let i = 0; i < 28; i++) { const t = i / 28 * Math.PI * 2; h.set(Math.round(Math.cos(t) * 2.4), Math.round(13 + Math.sin(t) * 2.4), 15, P.silver[i & 1 ? 1 : 2], 2); } h.set(0, 10, 15, P.core, 1); h.set(0, 10, 16, P.lit, 1);
  out.push(part('head', 'head', [0, 14, 5], h));
  for (const s of [-1, 1]) { const g = new G(); for (let i = 0; i < 24; i++) { const L = i < 10 ? 10 : 10 - (i - 10) * .35, back = Math.floor(i * i * .012); for (let j = 0; j < L; j++) { g.set(s * (5 + i), 14, 5 - back - j, j < 3 ? F[2] : i > 9 && j > 2 && j < L - 2 && i % 4 ? W : i > 3 && i < 10 && j > 4 ? '#6d7ba8' : F[(i >> 1) + j & 1 ? 1 : 2]); if (j < L - 1) g.set(s * (5 + i), 13, 5 - back - j, i > 9 && j < L - 3 ? '#d4d4de' : F[1]); } } out.push(part(s < 0 ? 'wing_r' : 'wing_l', s < 0 ? 'wing_b' : 'wing_a', [s * 5, 14, 0], g)); }
  return out;
}
