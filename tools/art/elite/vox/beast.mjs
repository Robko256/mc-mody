// Vládca svorky (docs/magic/elite/beastlord-1.md): Lovec, Alfa so štyrmi aspektmi, štyri tvory, brána z parohov a znak hranice.
// Jednoduchý štýl schválený 25. 12.: jedna kocka = jeden bod modelu hráča, málo veľkých hranolov, jedna svietiaca farba.
import { G, hsh } from './vox.mjs';
export const E = '#ff7a22', E2 = '#ffd27a';
const tex = (a, b, c) => (x, y, z) => { const h = hsh(x, y >> 1, z); return h > .84 ? b : h < .12 ? c : a; };
const F = tex('#4a3428', '#5a4132', '#3d2a20'), DF = tex('#33272a', '#3f3135', '#291f22'), OR = tex('#c4581f', '#d96f2c', '#a34416'), CR = tex('#e3d3b4', '#efe2c6', '#cfbc98'), LE = tex('#6b4630', '#785139', '#5c3a27'), WD = x => (x + 64) % 4 == 0 ? '#5b3a26' : '#7a5236', BO = (x, y, z) => hsh(x, y, z) > .8 ? '#c9b88f' : '#dccda8', RK = tex('#77757d', '#85838b', '#66646c'), RKD = tex('#5c5b63', '#6b6a72', '#4b4a52');

// ---- strom dielov: každý uzol má posun a otočenie (poradie osí x, y, z), listy sú mriežky kociek
const mul = (a, b) => { const r = Array(12); for (let i = 0; i < 3; i++) for (let j = 0; j < 4; j++) r[i * 4 + j] = a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j] + (j == 3 ? a[i * 4 + 3] : 0); return r; };
const mat = (x, y, z, rx, ry, rz) => { const [a, b, c, d, e, f] = [Math.cos(rx), Math.sin(rx), Math.cos(ry), Math.sin(ry), Math.cos(rz), Math.sin(rz)]; return [c * e, -c * f, d, x, a * f + b * e * d, a * e - b * f * d, -b * c, y, b * f - a * e * d, b * e + a * f * d, a * c, z]; };
const m = (g, x = 0, y = 0, z = 0, ry = 0, rx = 0, rz = 0) => ({ k: [g], t: mat(x, y, z, rx, ry, rz) });
const grp = (...k) => m0(k.flat().filter(Boolean)), m0 = k => ({ k, t: mat(0, 0, 0, 0, 0, 0) });
/** Kosti aj diely pre GeckoLib: kosť má rodiča a absolútny kĺb, diel má vlastné natočenie v kosti. */
export function kostra(root) {
  const bones = [], leaf = {};
  (function walk(n, t, b) {
    if (n instanceof G) { bones.push({ name: b + '_g' + (leaf[b] = (leaf[b] ?? 0) + 1), parent: b, turn: t, g: n }); return; }
    const u = mul(t, n.t); if (n.bone) { bones.push({ name: n.bone, parent: b, pivot: [u[3], u[7], u[11]] }); b = n.bone; }
    n.k.forEach(k => walk(k, u, b));
  })(root, mat(0, 0, 0, 0, 0, 0), null);
  return bones;
}
/** Kosť s kĺbom na danom mieste; deti sú vzhľadom na kĺb. */
const bone = (name, x, y, z, ...k) => ({ k: k.filter(Boolean), t: mat(x, y, z, 0, 0, 0), bone: name });
function parts(root) {
  const out = [];
  (function walk(n, t, b, pivot) {
    if (n instanceof G) { out.push({ name: b + out.length, bone: b, pivot, g: n, turn: t.map(v => +v.toFixed(5)) }); return; }
    const u = mul(t, n.t); if (n.bone) { b = n.bone; pivot = [u[3], u[7], u[11]].map(v => +v.toFixed(3)); }
    n.k.forEach(k => walk(k, u, b, pivot));
  })(root, mat(0, 0, 0, 0, 0, 0), 'body', [0, 0, 0]);
  return out;
}
const box = (w, h, d, col, { x = 0, y = 0, z = 0, rag = 0, o = 0, fn } = {}) => { const c = typeof col == 'string' ? () => col : col, g = new G(), X = x - (w >> 1), Z = z - (d >> 1); g.box(X, y, Z, X + w - 1, y + h - 1, Z + d - 1, (a, b, e) => rag && b < y + Math.floor(hsh(a >> 1, e >> 1, 7) * (rag + 1)) ? undefined : c(a, b, e), o); fn && fn(g); return g; };
const antl = (s, k = 1) => { const a = new G(), r = Math.round, b = (x, y, z, X, Y, Z) => a.box(s > 0 ? x : -X - 1, y, z, s > 0 ? X : -x - 1, Y, Z, BO); b(0, 0, 0, 1, r(4 * k), 1); b(1, r(4 * k), 0, r(6 * k), r(4 * k) + 1, 1); b(r(5 * k), r(4 * k), 0, r(5 * k) + 1, r(12 * k), 1); b(r(2 * k), r(4 * k), 0, r(2 * k) + 1, r(8 * k), 1); b(r(5 * k) + 1, r(8 * k), 0, r(8 * k) + 1, r(8 * k) + 1, 1); if (k > 1.2) b(r(8 * k), r(8 * k), 0, r(8 * k) + 1, r(10.5 * k), 1); return a; };
const eyes = (g, z, y, x0, w = 2) => { for (let i = 0; i < w; i++) { g.set(x0 + i, y, z, E, 1); g.set(-x0 - 1 - i, y, z, E, 1); } };
/** Krídlo z jednotlivých pier v rovine y–z, otáča ho až kosť. */
const feathers = (s, rows, L, c, tip) => { const g = new G(), K = [.42, .6, .78, .92, 1, .86, .66, .5]; for (let r = 0; r < rows; r++) { const l = Math.round(L * K[Math.round(r * (K.length - 1) / (rows - 1)) - (r == rows - 1 ? 1 : 0)]), X = r % 2 ? s : 0; for (let k = 0; k < 3; k++) for (let z = 0; z < l - (k == 0 ? 1 : 0); z++) g.set(X, r * 3 + k, -z - Math.round(r * .7), z >= l - 3 ? tip : z > l * .55 ? c[2] : z > l * .28 ? c[1] : c[0]); } for (let y = -1; y < rows * 3; y++) { const z = 1 - Math.round(y / 3 * .7); g.box(Math.min(0, s), y, z - 1, Math.max(0, s), y, z, c[0]); } return g; };

// ---- Vládca
export function lovec() {
  const leg = box(4, 12, 4, tex('#3d3230', '#463a37', '#332927'), { y: -12, fn: g => g.box(-3, -12, -3, 2, -9, 2, F) }), arm = box(4, 12, 4, LE, { y: -10, fn: g => { g.box(-3, -9, -3, 2, -6, 2, F); g.box(-2, -10, -2, 1, -10, 1, '#c99672'); } });
  return parts(grp(
    bone('body', 0, 24, 0, m(box(8, 12, 4, LE, { fn: g => { g.box(-4, 0, -2, 3, 1, 1, '#33231b'); g.box(-1, 0, 2, 0, 1, 2, '#d0a04a'); } }), 0, -12, 0), m(box(18, 5, 9, F, { rag: 2 }), 0, -4, 0)),
    bone('right_leg', -2, 12, 0, leg), bone('left_leg', 2, 12, 0, leg), bone('right_arm', -5, 22, 0, m(arm, -1)), bone('left_arm', 5, 22, 0, m(arm, 1)),
    bone('cape', 0, 23, -4, m(box(12, 20, 1, DF, { y: -20, rag: 4 }), 0, 0, 0, 0, .06)),
    bone('head', 0, 24, 0, box(8, 8, 8, WD, { fn: g => { g.box(-5, 1, -5, 4, 9, 1, F); g.box(-5, 8, 2, 4, 9, 3, F); g.box(-2, 0, 4, 1, 2, 6, '#8d6344'); g.box(-1, 2, 6, 0, 2, 6, '#241813'); eyes(g, 4, 4, 1, 2); g.box(-1, 5, 4, 0, 7, 4, '#dccda8'); } }), m(antl(1), 2, 9, -1), m(antl(-1), -2, 9, -1))));
}
export function alfa(asp = '') {
  const FI = (x, y, z) => hsh(x, y >> 1, z) > .5 ? E : '#ffb84a', BL = tex('#2c5472', '#356384', '#244862'), PALE = tex('#6a4c39', '#745542', '#5e4231');
  const leg = grp(m(box(6, 10, 7, F, { y: -8 }), 0, 0, 0, 0, -.3), m(box(4, 9, 4, DF, { y: -9 }), 0, -6, 2, 0, .42), m(box(6, 3, 8, DF, { fn: g => { for (const x of [-3, -1, 1]) g.box(x, 0, 4, x, 0, 5, BO); } }), 0, -16, 1));
  const arm = s => { const k = [m(box(6, 11, 6, F, { y: -9 })), m(box(7, 12, 7, DF, { y: -12, fn: g => g.box(-4, -2, -4, 3, -1, 3, (x, y, z) => x + z & 1 ? '#dccda8' : '#c4581f') }), 0, -8, 0, 0, -.28), m(box(7, 4, 7, DF, { y: -4, fn: g => { for (const x of [-3, -1, 1]) g.box(x, -6, 2, x, -4, 3, BO); } }), 0, -19, 3.4)];
    if (asp == 'skala') k.push(m(box(9, 8, 9, RK, { y: -4 })), m(box(9, 8, 9, RK, { y: -9 }), 0, -8, 0, 0, -.28), m(box(3, 7, 3, () => E, { o: 1 }), s * 2, 3, 0, 0, 0, -s * .4));
    if (asp == 'hlbina') k.push(m(box(9, 9, 9, BL, { y: -10 }), 0, -8, 0, 0, -.28), m(box(9, 14, 1, (p, y) => y % 4 == 0 ? E : '#c8643a'), s * 7, -20, 0));
    if (asp == 'pahreba') { const h = new G(); h.box(-4, -5, -4, 4, -1, 4, FI, 1); for (const q of [-3, -1, 1]) h.box(q, -10, 2, q, -5, 5, E2, 1); k.push(m(box(9, 10, 9, FI, { y: -12, o: 1 }), 0, -8, 0, 0, -.28), m(h, 0, -19, 3.4)); }
    return bone(s > 0 ? 'left_arm' : 'right_arm', s * 11, 34, 1, ...k); };
  const extra = asp == 'skala' ? [m(box(14, 10, 3, RK), 0, 26, 7, 0, .16), m(box(16, 6, 4, RK), 0, 30, -8)] : asp == 'hlbina' ? [m(box(1, 20, 12, (x, y) => y % 4 == 0 ? E : '#c8643a', { z: -4 }), 0, 18, -8, 0, .2), m(box(14, 9, 1, BL), 0, 26, 7.6, 0, .16)] : [];
  const crown = asp == 'skala' ? [m(box(12, 4, 8, RK), 0, 8, 0, 0, .08)] : asp == 'hlbina' ? [-1, 1].map(s => m(box(9, 11, 1, x => x % 3 == 0 ? '#2c5472' : '#c8643a'), s * 9, 2, -2, s * -.4)) : asp == 'pahreba' ? [(() => { const h = new G(); [[-8, 9], [-5, 13], [-1, 16], [3, 13], [7, 9]].forEach(([x, H]) => h.box(x, 0, 0, x + 2, H, 2, (a, y) => y > H - 4 ? E2 : E, 1)); return m(h, 0, 11, -10, 0, -.2); })()] : [];
  const wings = asp == 'kridla' ? [1, -1].map(s => bone(s > 0 ? 'wing_a' : 'wing_b', s * 5, 34, -7, feathers(s, 9, 30, ['#6b4629', '#a5774a', '#ead9b8'], '#4a2f1e'))) : [];
  return parts(grp(
    bone('body', 0, 23, 0, grp(m(box(11, 8, 8, F, { fn: g => g.box(-6, 2, -5, 5, 4, 4, (x, y) => y == 3 ? '#7a5236' : '#33231b') }), 0, -6, -1), m(box(16, 13, 11, F, { rag: 1, fn: g => g.box(-5, 1, 6, 4, 11, 6, (x, y, z) => (x == -5 || x == 4) && y < 4 ? undefined : PALE(x, y, z)) }), 0, 0, -1, 0, .16), ...extra.map(e => ({ k: [e], t: mat(0, -23, 0, 0, 0, 0) })))),
    bone('right_leg', -5, 17, 0, leg), bone('left_leg', 5, 17, 0, leg), arm(-1), arm(1), ...wings,
    bone('head', 0, 35, 8, box(10, 9, 9, F, { fn: g => { g.box(-3, 0, 5, 2, 3, 10, CR); g.box(-1, 3, 10, 0, 3, 11, '#1c1412'); g.box(-3, -1, 5, 2, -1, 9, (x, y, z) => x == -3 || x == 2 || z == 9 ? '#5e4231' : '#7a2a22'); g.set(-3, -1, 10, '#efe2c6'); g.set(2, -1, 10, '#efe2c6'); eyes(g, 5, 5, 2, 2); g.box(-6, 8, -1, -4, 12, 0, F); g.box(3, 8, -1, 5, 12, 0, F); } }), m(box(18, 17, 4, OR, { y: -7, rag: 3, fn: g => g.box(-7, 10, -2, 6, 11, 1, OR) }), 0, 1, -5, 0, .12), m(antl(1, 1.3), 3, 9, -2), m(antl(-1, 1.3), -3, 9, -2), ...crown),
    bone('body', 0, 23, 0, m(box(14, 12, 5, tex('#8d3a16', '#a34416', '#742d10'), { y: -8, rag: 3 }), 0, 11, -2, 0, .3)),
    bone('tail', 0, 19, -4, m(box(4, 4, 13, DF, { z: -6 }), 0, 0, 0, 0, -.5))));
}
export const alfa_kridla = () => alfa('kridla'), alfa_skala = () => alfa('skala'), alfa_hlbina = () => alfa('hlbina'), alfa_pahreba = () => alfa('pahreba');

// ---- tvory: kostra pre GeckoLib (geo.mjs). Nohy: f/b = predná a zadná, l/r = strana (x > 0 = ľavá), dolná časť má vlastný kĺb.
const legs = (at, up, low) => at.flatMap(([x, y, z]) => { const n = (z > 0 ? 'f' : 'b') + (x > 0 ? 'l' : 'r'); return bone('leg_' + n, x, y, z, up(z < 0), low && bone('shin_' + n, 0, low.y, low.z?.(z < 0) ?? 0, low.g(z < 0))); });
function pahrebnik_kostra() {
  const D = tex('#322d33', '#3d373e', '#29252a');
  const ear = s => m(box(2, 3, 1, D, { fn: g => g.set(s > 0 ? 0 : -1, 0, 1, '#5a4a50') }), 0, 0, 0);
  return grp(bone('body', 0, 12, 0,
    m(box(8, 8, 8, D, { z: 5, y: -4, rag: 1, fn: g => { g.box(-1, 4, 1, 0, 5, 8, E, 1); for (const [x, y, z] of [[3, 0, 5], [3, -1, 4], [3, -2, 5], [-4, 1, 3], [-4, 0, 4], [-4, -1, 3]]) g.set(x, y, z, E, 1); } })), m(box(6, 6, 11, D, { z: -4, y: -3, fn: g => g.box(-1, 3, -9, 0, 3, 1, E, 1) })),
    bone('tail', 0, 1, -9, m(box(3, 3, 5, D, { z: -2 }), 0, 0, 0, 0, -.45), bone('tail_tip', 0, -2.1, -4.4, m(box(3, 3, 5, D, { z: -2, fn: g => g.box(-1, -1, -7, 1, 1, -4, (x, y, z) => z < -6 ? E2 : E, 1) }), 0, 0, 0, 0, -.45))),
    bone('head', 0, 1, 11, box(7, 6, 6, D, { fn: g => { g.box(-2, 1, 3, 1, 2, 6, '#6a6570'); g.box(-1, 2, 7, 0, 2, 7, '#1c1412'); eyes(g, 3, 3, 1, 2); } }), bone('jaw', 0, 1, 2, box(4, 1, 5, '#57525d', { z: 2, y: -1, fn: g => { g.set(-2, 0, 4, '#efe2c6'); g.set(1, 0, 4, '#efe2c6'); g.box(-1, 0, 1, 0, 0, 3, '#7a2a22'); } })),
      bone('ear_r', -3, 6, -1, ear(-1)), bone('ear_l', 2, 6, -1, ear(1)))),
    ...legs([[-2, 9, 7], [2, 9, 7], [-2, 9, -7], [2, 9, -7]], () => box(3, 5, 3, D, { y: -5 }), { y: -5, g: () => box(3, 4, 3, D, { y: -4, fn: g => g.box(-1, -3, -1, 1, -3, 1, E, 1) }) }));
}
function balvanec_kostra() {
  const B = tex('#5f4838', '#6b5241', '#543f31');
  return grp(bone('body', 0, 18, 0, m(box(18, 16, 26, B), 0, -8, 0),
    ...[8, 0, -8].map((z, i) => bone('plate_' + i, 0, 3 - i, z, m(box(20, 7, 7, RK)), m(box(2, 6 - i, 2, () => E, { o: 1 }), 0, 7, 0, 0, -.3))),
    bone('head', 0, -3, 17, box(12, 11, 9, B, { fn: g => { g.box(-3, 1, 4, 2, 4, 9, tex('#8d6f58', '#997a62', '#806450')); g.box(-2, 4, 9, 1, 5, 10, '#1c1412'); eyes(g, 5, 6, 2, 2); g.box(-6, 9, -4, 5, 12, 3, RK); } }), bone('jaw', 0, 1, 4, box(5, 2, 6, tex('#806450', '#8d6f58', '#735943'), { z: 2, y: -2, fn: g => { g.set(-2, 0, 4, '#efe2c6'); g.set(1, 0, 4, '#efe2c6'); } })),
      bone('ear_r', -6, 10, 0, box(3, 4, 2, B, { x: -1, y: -1 })), bone('ear_l', 6, 10, 0, box(3, 4, 2, B, { y: -1 })))),
    ...legs([[-6, 12, 8], [6, 12, 8], [-5, 12, -8], [5, 12, -8]], () => box(7, 7, 8, B, { y: -7, fn: g => g.box(-4, -6, -5, 3, -2, 4, RK) }), { y: -6, g: () => box(7, 6, 8, B, { y: -6, fn: g => { for (const x of [-3, -1, 1]) g.box(x, -6, 4, x, -5, 5, BO); } }) }));
}
const horn = s => { const a = new G(), b = (x, y, X, Y) => a.box(s > 0 ? x : -X - 1, y, 0, s > 0 ? X : -x - 1, Y, 0, BO); b(0, 0, 0, 3); b(1, 3, 1, 6); b(2, 6, 2, 12); b(3, 5, 5, 5); b(5, 6, 5, 9); b(3, 10, 4, 10); b(4, 11, 4, 13); return a; };
function perorozec_kostra() {
  const C = tex('#a8794c', '#b48558', '#9a6d43'), W = '#ead9b8', D = tex('#5d3d28', '#694730', '#513422'), w = ['#6b4629', '#a5774a', '#ead9b8'];
  const ear = box(2, 3, 1, D, { fn: g => g.box(-1, 0, 1, -1, 1, 1, W) });
  return grp(bone('body', 0, 18, 0, m(box(8, 8, 17, (x, y, z) => y < 2 ? W : C(x, y, z), { fn: g => { for (const [y, z] of [[7, -5], [6, -2], [7, 1], [5, -6], [7, 4]]) for (const x of [-4, 3]) g.set(x, y, z, W); } }), 0, -3, -1), m(box(9, 9, 6, (x, y, z) => z > 0 && Math.abs(x + .5) < 3 ? W : D(x, y, z), { rag: 2 }), 0, -3, 7),
    bone('neck', 0, 3, 8, m(box(5, 10, 5, (x, y, z) => z > 0 ? W : D(x, y, z)), 0, 0, 0, 0, .38),
      bone('head', 0, 8, 3, box(8, 8, 6, D, { fn: g => { g.box(-4, 0, 3, 3, 6, 3, W); g.box(-1, 5, 3, 0, 7, 3, D); for (const x of [-4, 3]) { g.set(x, 0, 3, D(x, 0, 3)); g.set(x, 6, 3, D(x, 6, 3)); } for (const s of [-1, 1]) { const x = s < 0 ? -3 : 1; g.box(x, 3, 4, x + 1, 4, 4, E, 1); g.set(s < 0 ? -2 : 1, 3, 4, '#1c1412'); g.set(s < 0 ? -2 : 1, 4, 4, '#1c1412'); } g.box(-1, 1, 4, 0, 2, 5, '#2c1c14'); } }), m(horn(1), 1, 8, 0, -.25, -.15), m(horn(-1), -1, 8, 0, .25, -.15),
        bone('ear_l', 4, 6, 1, m(ear, 1, 0, 0, 0, 0, -.9)), bone('ear_r', -4, 6, 1, m(ear, -1, 0, 0, 0, 0, .9)))),
    bone('tail', 0, 3, -10, m(box(5, 2, 7, (x, y, z) => z < -5 ? W : D(x, y, z), { z: -3 }), 0, 0, 0, 0, -.5)),
    bone('wing_l', 3.5, 4, 6, feathers(1, 7, 17, w, '#4a2f1e')), bone('wing_r', -3.5, 4, 6, feathers(-1, 7, 17, w, '#4a2f1e'))),
    ...legs([[-2.6, 16, 9], [2.6, 16, 9], [-2.6, 16, -7], [2.6, 16, -7]], b => box(b ? 4 : 3, 8, b ? 5 : 4, C, { y: -7 }), { y: -7, z: b => b ? -1 : 0, g: () => box(2, 10, 2, (x, y) => y < -8 ? '#2c1c14' : D(x, y, 1), { y: -10 }) }));
}
function sepotka_kostra() {
  const C = tex('#d9702c', '#e5803c', '#c96322'), W = '#f6ead6', K = '#33201a', w = ['#a84a18', '#d9702c', '#f3c795'], ear = new G();
  [4, 4, 4, 2, 2].forEach((n, i) => { for (let x = -n / 2; x < n / 2; x++) for (const z of [0, 1]) ear.set(x, i, z, i > 3 ? K : z && i < 3 && (x == -1 || x == 0) ? '#f3b9a0' : C(x, i, z)); });
  return grp(bone('body', 0, 6, 0, m(box(5, 5, 8, (x, y, z) => y < 1 || z > 2 && y < 3 ? W : C(x, y, z)), 0, -2, 0),
    bone('head', 0, 1, 6, box(8, 6, 6, (x, y, z) => y < 2 && z > -1 ? W : C(x, y, z), { fn: g => { g.box(-2, 0, 3, 1, 1, 5, W); g.box(-1, 2, 3, 0, 2, 5, C); g.box(-1, 1, 6, 0, 1, 6, '#1c1412'); for (const s of [-1, 1]) { const x = s < 0 ? -3 : 2; g.box(x, 2, 3, x, 3, 3, E, 1); g.box(x - s, 2, 3, x - s, 3, 3, '#1c1412'); } } }), bone('ear_l', 2.6, 5.6, -1, m(ear, 0, 0, 0, 0, 0, -.25)), bone('ear_r', -2.6, 5.6, -1, m(ear, 0, 0, 0, 0, 0, .25))),
    bone('tail', 0, 0, -4, m(box(3, 3, 4, C, { z: -2 }), 0, 0, 0, 0, -.4), bone('tail_tip', 0, 1, -3, m(box(5, 5, 8, (x, y, z) => z < -5 ? W : C(x, y, z), { z: -4 }), 0, 0, 0, 0, -.55))),
    bone('wing_l', 2, 3, 2, feathers(1, 4, 10, w, W)), bone('wing_r', -2, 3, 2, feathers(-1, 4, 10, w, W))),
    ...legs([[-1.4, 4, 3], [1.4, 4, 3], [-1.4, 4, -3], [1.4, 4, -3]], () => box(2, 4, 2, (x, y) => y < -1 ? K : C(x, y, 0), { y: -4 })));
}
/** Kostry tvorov pre geo.mjs; do náhľadu a obrázkov idú ako obyčajné diely. */
export const KOSTRY = { pahrebnik: pahrebnik_kostra, balvanec: balvanec_kostra, perorozec: perorozec_kostra, sepotka: sepotka_kostra };
export const pahrebnik = () => parts(pahrebnik_kostra()), balvanec = () => parts(balvanec_kostra()), perorozec = () => parts(perorozec_kostra()), sepotka = () => parts(sepotka_kostra());

// ---- brána z parohov a znak hranice
export function svorka_brana() {
  const g = new G(), base = s => { const b = new G(); b.box(s > 0 ? 17 : -26, 0, -5, s > 0 ? 25 : -18, 2, 4, RKD); b.box(s > 0 ? 18 : -25, 3, -4, s > 0 ? 24 : -19, 5, 3, RK); b.box(s > 0 ? 20 : -23, 3, 4, s > 0 ? 22 : -21, 4, 4, E, 1); return b; };
  // Dva mohutné parohy sa stretnú nad hlavou, vetvy idú von.
  const arc = [[21, 6], [23, 14], [24, 23], [23, 32], [19, 40], [12, 46], [3, 49]], tine = [[[24, 18], [31, 24], [32, 31]], [[23, 30], [31, 36], [33, 44]], [[18, 41], [24, 49], [23, 57]], [[9, 47], [12, 55], [9, 62]]];
  for (const s of [1, -1]) { const p = ([x, y]) => [s > 0 ? x : -x - 1, y, 0]; arc.slice(0, -1).forEach((a, i) => g.line([p(a), p(arc[i + 1])], BO, 0, i < 3 ? 2 : 1)); tine.forEach(t => t.slice(0, -1).forEach((a, i) => g.line([p(a), p(t[i + 1])], BO, 0, i ? 0 : 1))); g.box(s > 0 ? 19 : -26, 10, -3, s > 0 ? 25 : -20, 11, 3, '#7a5236'); g.box(s > 0 ? 21 : -24, 25, -3, s > 0 ? 27 : -28, 26, 3, '#c4581f'); }
  g.box(-2, 45, -2, 1, 48, 2, WD); g.box(-1, 46, 3, 0, 47, 3, E, 1);
  return parts(grp(m(base(1)), m(base(-1)), m(g)));
}
export function svorka_znak() {
  const g = new G(); g.box(-1, 0, -1, 0, 26, 0, WD); g.box(-4, 0, -4, 3, 1, 3, RKD); g.box(-3, 2, -3, 2, 2, 2, RK); g.box(-2, 14, -2, 1, 15, 1, '#c4581f');
  const skull = box(8, 7, 7, CR, { fn: q => { q.box(-2, -3, 1, 1, 1, 5, CR); eyes(q, 4, 3, 1, 2); q.box(-1, 0, 6, 0, 0, 6, '#5e4231'); } });
  return parts(grp(m(g), m(skull, 0, 24, 1), m(antl(1, 1.4), 2, 30, 0), m(antl(-1, 1.4), -2, 30, 0)));
}
export const NAMES = ['lovec', 'alfa', 'alfa_kridla', 'alfa_skala', 'alfa_hlbina', 'alfa_pahreba', 'pahrebnik', 'balvanec', 'perorozec', 'sepotka', 'svorka_brana', 'svorka_znak'];
/** Kociek na bod modelu; Alfa je vyšší než hráč, telo mu dorovná veľkosť hráča (Beastlord.ALPHA_SIZE). */
export const GRAIN = { alfa: 1.35, alfa_kridla: 1.35, alfa_skala: 1.35, alfa_hlbina: 1.35, alfa_pahreba: 1.35 };
