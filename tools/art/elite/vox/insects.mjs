// Vlastné druhy hmyzu Elity: šesť môr a šesť motýľov. Pripomienka zakladateľa 25. 12.: málo kociek a detailov, netradičný tvar.
// Druh spoznáš podľa siluety, nie podľa kresby: každé krídlo má najviac štyri farby a jeden svietiaci bod.
// Premenený kus si tvar nechá, farby prejdú do sýtej fialovej (akuma) alebo ružovej (amok).
// Mierka: krídlo asi 14 kociek (InsectRenderer.CUBE); telo pozdĺž z (hlava +z), krídla v rovine y = 0, x od pántu von.
import { G } from './vox.mjs';
const hyp = Math.hypot;
const poly = (...p) => (x, y) => { let c = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > y) != (p[j][1] > y) && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) c = !c; return c; };
const disc = (cx, cz, r, hole = -1) => (x, z) => { const d = hyp(x - cx, z - cz); return d < r && d > hole; };
const gem = (cx, cz, s) => (x, z) => Math.abs(x - cx) + Math.abs(z - cz) < s;
/** Pás od a po b; w(t) = polovica šírky v časti t. */
const blade = (a, b, w) => (x, z) => { const dx = b[0] - a[0], dz = b[1] - a[1], t = ((x - a[0]) * dx + (z - a[1]) * dz) / (dx * dx + dz * dz); if (t < 0 || t > 1) return false; return Math.abs((x - a[0]) * dz - (z - a[1]) * dx) / hyp(dx, dz) < (typeof w == 'function' ? w(t) : w); };
const leaf = (a, b, w) => blade(a, b, t => w * Math.sin(Math.PI * Math.min(1, t * 1.02) ** .8) + .15);
const cut = (f, g) => (x, z) => f(x, z) && !g(x, z);
const ray = (deg, r) => [r * Math.cos(deg * Math.PI / 180), r * Math.sin(deg * Math.PI / 180)];
const AK = { ramp: ['#2a0a6a', '#7a24f0', '#b27cff'], glow: '#e2c4ff', body: ['#1c0a3a', '#4a1f96'] };
const AM = { ramp: ['#7a0448', '#f0249c', '#ff86cc'], glow: '#ffd6f0', body: ['#34081f', '#8c1c60'] };
// Vrstvy krídla: [farba 0 tmavá, 1 hlavná, 2 svetlá, 3 svieti; tvar]. Neskoršia vrstva prekryje skoršiu.
export const SPECIES = {
  moth: [
    { id: 'kosak', wild: { ramp: ['#4a2c10', '#d89a2c', '#f6dc8c'], glow: '#fff2b8', body: ['#3a2410', '#8a5a1e'] },   // dve kosy
      fore: [[1, poly([0, -1], [0, 2], [5, 6], [11, 7], [15, 4], [16, -2], [14, -9], [12.6, -3], [10, 1], [5, 1.5])], [2, poly([3, 1], [10, 2.6], [13, -1.5], [14, -9], [12.6, -3], [10, 1], [5, 1.4])], [3, gem(11, 5, 1.6)]],
      hind: [[0, poly([0, -3], [5, -1], [9, -4], [9, -12], [6.5, -7], [3, -5])]] },
    { id: 'mesacnica', wild: { ramp: ['#6aa07c', '#c4ecc0', '#f2ffe8'], glow: '#fffbd0', body: ['#b8c4a8', '#f0f4e4'] },  // polmesiac a stuha
      fore: [[1, cut(disc(7.5, 3, 7.6), disc(10.4, 5.6, 5.6))], [2, cut(cut(disc(7.5, 3, 7.6), disc(10.4, 5.6, 5.6)), disc(9, 4.4, 6.7))], [3, gem(11, 6, 1.9)]],
      hind: [[0, blade([1, -4], [4, -12], .8)], [0, blade([4, -11], [2, -18], .8)], [2, gem(2, -18.5, 2.4)], [3, gem(2, -18.5, 1)]] },
    { id: 'plastovka', wild: { ramp: ['#5a1a10', '#c04a24', '#f4b878'], glow: '#ffe2b0', body: ['#4a140c', '#a0401c'] }, // plášť so zubatým lemom
      fore: [[1, poly([0, 4], [6, 4], [13, 0], [16, -9], [12.5, -6.5], [11, -13], [8, -8.5], [5.5, -15], [3.5, -9.5], [0, -12])], [0, poly([0, 4], [6, 4], [13, 0], [16, -9], [12, -2], [6, 1.6], [0, 2])], [3, gem(8, -3, 1.9)]], hind: [] },
    { id: 'perovka', wild: { ramp: ['#2a272e', '#6a6470', '#b0a8b0'], glow: '#ff8a2c', body: ['#201d22', '#524c56'] },    // samostatné perá
      fore: [[0, blade([0, 1], [8, 7], .7)], [1, leaf([5, 4.6], [15, 12.4], 1.9)], [3, gem(14, 11.6, 1.5)], [0, blade([0, 0], [9, 1], .7)], [1, leaf([6, .6], [17, 2], 1.9)], [3, gem(15.8, 1.9, 1.5)]],
      hind: [[0, blade([0, -2], [7, -6], .7)], [1, leaf([5, -5], [14, -10], 1.9)], [3, gem(13, -9.4, 1.5)], [0, blade([0, -4], [3, -9], .7)], [1, leaf([2, -7], [6.5, -16], 1.8)], [3, gem(6, -15, 1.5)]] },
    { id: 'prstencovka', wild: { ramp: ['#8a7cae', '#dcd4ee', '#ffffff'], glow: '#c8a8ff', body: ['#8a7f9c', '#e8e2f2'] }, // duté prstence
      fore: [[1, disc(8, 4, 7, 4.3)], [0, disc(8, 4, 5.2, 4.3)], [3, gem(8, 4, 2)]], hind: [[1, disc(6, -7.5, 4.8, 2.4)], [3, gem(6, -7.5, 1.1)]] },
    { id: 'suhvezdnica', wild: { ramp: ['#16225a', '#3a5cc0', '#8fb8ff'], glow: '#fff6c8', body: ['#0c1438', '#2c3c80'] }, // plávajúce úlomky
      fore: [[1, gem(4, 3, 4)], [2, gem(4, 3, 1.6)], [1, gem(10, 8, 3.4)], [3, gem(10, 8, 1.4)], [2, gem(15, 11.5, 2)], [0, gem(11, 1, 2.8)], [2, gem(15.5, 4.5, 1.5)]],
      hind: [[1, gem(5, -5.5, 3.4)], [3, gem(5, -5.5, 1.3)], [0, gem(10, -8, 2.5)], [2, gem(7, -12.5, 2)], [2, gem(12, -13, 1.2)]] },
  ],
  butterfly: [
    { id: 'chvostovka', wild: { ramp: ['#063a6c', '#18a0e0', '#9cecff'], glow: '#ff9a4c', body: ['#04141e', '#164a6c'] },  // lastovičí chvost
      fore: [[1, poly([0, 0], [3, 8], [10, 16], [13, 14], [9, 5], [4, -1])], [0, poly([3, 8], [10, 16], [13, 14], [11, 13.4], [8, 11], [3, 5])]],
      hind: [[1, poly([0, -1], [7, -2], [9, -7], [6.6, -13], [9, -22], [7, -23], [4, -13], [3, -8], [0, -7])], [0, poly([9, -7], [6.6, -13], [9, -22], [7, -23], [4, -13], [6, -8])], [3, gem(7.6, -21.5, 1.6)]] },
    { id: 'listkovec', wild: { ramp: ['#2f6420', '#74b83c', '#d6f08a'], glow: '#f4ffb0', body: ['#3a2810', '#7a5a2c'] },   // tri listy na stonke
      fore: [[1, leaf([1, 1], [12, 14], 3.6)], [3, blade([1, 1], [11, 12.8], .6)], [0, leaf([2, 0], [17, 1], 2.6)], [2, blade([2, 0], [15, .9], .55)]], hind: [[1, leaf([1, -2], [11, -14], 3.4)], [3, blade([1, -2], [10, -12.8], .6)]] },
    { id: 'vitraznik', wild: { ramp: ['#d8304c', '#f0b428', '#2ca88c'], glow: '#fff0b0', body: ['#0c0a10', '#3a3444'] },   // ostré sklá
      fore: [[1, poly([0, 0], [5, 12], [9.4, 3])], [0, poly([6.4, 12], [16, 10], [10.8, 3.4])], [3, poly([11, 2], [16, 8], [16, 2])]], hind: [[2, poly([1, -1.6], [12, .4], [9, -9])], [0, poly([0, -3.4], [7.4, -9.6], [2, -15])]] },
    { id: 'pavooka', wild: { ramp: ['#7a1428', '#e04a38', '#ffc060'], glow: '#8ae0ff', body: ['#2c0c1c', '#803040'] },     // vejár s okami
      fore: [[1, (x, z) => hyp(x, z) < 11 && Math.atan2(z, x) > -.05 && Math.atan2(z, x) < 1.3], ...[66, 38, 10].flatMap(d => [[2, disc(...ray(d, 11.5), 3.1)], [0, disc(...ray(d, 11.8), 2)], [3, gem(...ray(d, 11.8), 1.2)]])],
      hind: [[1, (x, z) => hyp(x, z) < 10 && Math.atan2(z, x) > -1.25 && Math.atan2(z, x) < 0], ...[-20, -52].flatMap(d => [[2, disc(...ray(d, 10.5), 3)], [0, disc(...ray(d, 10.8), 1.9)], [3, gem(...ray(d, 10.8), 1.2)]])] },
    { id: 'plamienka', wild: { ramp: ['#c02c08', '#ff8418', '#ffd850'], glow: '#fff0a0', body: ['#3a0c04', '#a03c10'] },    // jazyky ohňa
      fore: [[0, poly([0, 1], [3, 7], [3, 15], [8, 10], [11, 18], [12.5, 9], [18, 11], [14, 2], [9, -2], [0, -2])], [1, poly([0, 0], [4, 7], [5, 11], [8, 7], [11, 13], [11, 7], [14, 8], [11, 2], [6, -1], [0, -1])], [3, poly([0, 0], [4, 5], [7, 5], [9, 7], [8, 2], [4, 0])]],
      hind: [[0, poly([0, -2], [9, -3], [15, -7], [9, -8], [9, -15], [5, -9], [2, -13], [0, -7])], [1, poly([0, -2], [7, -4], [9, -6], [6, -7], [6, -10], [3, -7], [0, -6])]] },
    { id: 'ladovka', wild: { ramp: ['#4c90cc', '#a8dcf6', '#ffffff'], glow: '#d8fbff', body: ['#4a6a8c', '#b8dcf0'] },     // lúče snehovej vločky
      fore: [68, 14].flatMap(d => arm(d, 16)), hind: [-38].flatMap(d => arm(d, 15)) },
  ],
};
function arm(d, n) { const p = ray(d, n), q = ray(d, n * .52), r = [ray(d + 50, 5), ray(d - 50, 5)]; return [[1, blade([0, 0], p, 1)], ...r.map(v => [2, blade(q, [q[0] + v[0], q[1] + v[1]], .8)]), [2, gem(...p, 2.4)], [3, gem(...p, 1.1)]]; }
/** Časti jedného druhu; own = premenený zakladateľom. */
export function insect(kind, i, own) {
  const s = SPECIES[kind][i], moth = kind == 'moth', pal = own ? (moth ? AK : AM) : s.wild, parts = [];
  for (const [name, layers, z0] of [['fore', s.fore, 1], ['hind', s.hind, 0]]) {
    const g = new G(); for (const [c, f] of layers) for (let x = 0; x < 20; x++) for (let z = -26; z < 21; z++) if (f(x + .5, z + .5)) g.set(x, 0, z, c == 3 ? pal.glow : pal.ramp[c], c == 3 ? 1 : 0);
    if (g.m.size) parts.push({ name: name + '_l', bone: name + '_l', pivot: [1, 0, z0], g: g.move(1, 0, z0) }, { name: name + '_r', bone: name + '_r', pivot: [-1, 0, z0], g: g.mirror().move(-1, 0, z0) });
  }
  // Telo z pár kociek: mora bacuľatá s golierom, motýľ štíhly; oči a konce tykadiel svietia po premene.
  const b = new G(), B = pal.body, w = moth ? 1 : 0, eye = own ? pal.glow : '#0c0a10';
  b.box(-1 - w, -1, -4, w, w, -1, B[1]); b.box(-1, -1, moth ? -7 : -10, 0, 0, -5, B[0]); if (moth) b.box(-2, -1, -3, 1, 1, -3, B[0]);
  b.box(-2, -1, 0, 1, 1, 3, moth ? B[1] : B[0]); if (moth) b.box(-2, -1, 3, 1, 1, 3, pal.ramp[2]);
  b.box(-1, -1, 4, 0, 0, 5, B[0]); b.set(-2, 0, 5, eye, own ? 1 : 0); b.set(1, 0, 5, eye, own ? 1 : 0);
  for (const d of [-1, 1]) for (let k = 0; k < 4; k++) { const x = d > 0 ? 1 + k : -2 - k; b.set(x, 1, 6 + k, k == 3 ? (own ? pal.glow : pal.ramp[2]) : B[1], k == 3 && own ? 1 : 0); if (moth && k) b.set(x + d, 1, 5 + k, B[1]); }
  parts.push({ name: 'body', bone: 'body', pivot: [0, 0, 0], g: b });
  return parts;
}
