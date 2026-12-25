// Prízrak, Architekt mysle a Sudca v strednej podrobnosti (zakladateľ 25. 12., 12:56: „prienik, že neprídeme o detaily, ale zároveň nebudú také
// náročné“): rovnaká mierka a stavba ako Nekromant, 2 kocky na bod modelu hráča. Znaky každého ostávajú, drobné vzory sa zväčšili.
import { G, hsh } from './vox.mjs';
const part = (name, bone, pivot, g) => ({ name, bone, pivot, g });
const R = Math.round, sgn = [-1, 1];
/** Obrázok z riadkov; key: znak → farba alebo [farba, druh]. */
const pic = (g, rows, X, Y, Z, key, dz = 0) => rows.forEach((r, j) => [...r].forEach((c, i) => { const k = key[c]; if (k) { const [col, o] = [].concat(k); for (let z = 0; z <= Math.abs(dz); z++) g.set(X + i, Y - j, Z - Math.sign(dz) * z, col, z ? 0 : o); } }));
/** Zvonovité rúcho s hranatými záhybmi širokými 4 kocky; col(x, y, z, záhyb, okraj zdola). */
const bell = (g, { top, bot, w, d, fw, fd, col, fold = 4, rag = () => 0, open = () => 0 }) => {
  for (let y = bot; y <= top; y++) { const t = (top - y) / (top - bot || 1), W = w + t * fw, D = d + t * fd;
    for (let x = -Math.ceil(W); x < W; x++) for (let z = -Math.ceil(D); z < D; z++) {
      const a = Math.abs(x + .5) / W, b = Math.abs(z + .5) / D, q = a ** 4 + b ** 4, side = a > b, i = Math.floor(((side ? z : x) + 100 + fold / 2) / fold) + (side ? 7 : 0), odd = i & 1;
      if (q > 1 || Math.abs(x + .5) < W - 2.6 && Math.abs(z + .5) < D - 2.6) continue;
      if (odd && t > .12 && Math.max(a * W - W, b * D - D) > -1) continue;
      if (z > 0 && Math.abs(x + .5) < open(y) || y < bot + rag(i, x, z)) continue;
      const c = col(x, y, z, odd, i); if (c) g.set(x, y, z, ...[].concat(c));
    } }
};
/** Rukáv s rukou; col(y zdola rukáva, vpredu, záhyb). */
const arm = (s, { col, hand, hand2, len = 20, flare = .16, extra }) => {
  const g = new G(), px = s * 13;
  for (let y = 0; y <= len + 2; y++) { const w = 4 + Math.max(0, 12 - y) * flare; for (let x = -R(w); x < w; x++) for (let z = -R(w); z < w; z++) { const o = Math.max(Math.abs(x + .5), Math.abs(z + .5)); if (y < 3 && o < w - 1.4) continue; const c = col(y, z, ((x + z + 40) >> 1) & 1, x); g.set(x + px, 45 - len + y, z, ...[].concat(c)); } }
  const b = 45 - len; g.box(px - 3, b - 6, -3, px + 2, b + 2, 2, hand); for (let i = 0; i < 3; i++) g.box(px - 3 + i * 2, b - 9 + (i == 1 ? -1 : 0), 0, px - 3 + i * 2 + (i == 2 ? 1 : 0), b - 6, 2, i & 1 ? hand2 : hand); g.box(px - s * 4 - (s > 0 ? 0 : 1), b - 6, 0, px - s * 4 + (s > 0 ? 0 : 0), b - 3, 2, hand2);
  extra?.(g, px, b); return g;
};
const leg = (X, c, c2, t) => { const g = new G(); g.box(X, 0, -4, X + 7, 2, 5, c2); g.box(X, 3, -4, X + 7, 24, 3, (x, y) => y == 12 ? t : c); return g; };
const body = (g, c) => g.box(-8, 24, -4, 7, 47, 3, c);

// ---------------------------------------------------------------- Prízrak
export const GLOW = { prizrak: '#e8f0ff', architekt: '#35dcd6', sudca: '#ffb52e' };
export function prizrak() {
  const C = '#232632', D = '#171922', L = '#383d4d', T = '#d8dee9', S = '#98a2b4', S2 = '#68728a', EY = '#f4f8ff', IV = '#eef0f4', I2 = '#cdd2dc', I3 = '#9da4b4', b = new G(), h = new G(), robe = new G(), cape = new G(), halo = new G();
  body(b, D);
  // Vesta zo zrkadlových črepov: päť veľkých plôch, jeden sa blyští
  pic(b, ['abbbcccc', 'aabbccce', 'aaabccee', 'ddabceee', 'dddagfee', 'dddggfff', 'hddgggff', 'hhdigggf', 'hhhiiggj', 'hhiiiijj', 'hiiiijjj', 'iiiiijjj'], -4, 44, 5, { a: S, b: T, c: S2, d: S2, e: S, f: '#525b72', g: [EY, 1], h: S, i: '#525b72', j: T }, 1);
  for (const s of sgn) for (let y = 26; y < 47; y++) b.box(s < 0 ? -7 : 5, y, 4, s < 0 ? -6 : 6, y, 6, (x) => x == (s < 0 ? -6 : 5) ? T : C);
  b.box(-9, 25, -5, 8, 28, 5, (x, y) => y == 25 || y == 28 ? S : D, 2); b.box(-2, 24, 6, 1, 29, 6, T, 2); b.box(-1, 25, 7, 0, 28, 7, D);
  // Rúcho: vpredu otvorené, okraj po veľkých cípoch
  bell(robe, { top: 27, bot: 1, w: 9, d: 6, fw: 8, fd: 7, open: y => 1.5 + (27 - y) * .24, rag: (i, x) => [0, 4, 1, 6, 2, 5][((i % 6) + 6) % 6] * (Math.abs(x) > 4 ? 1 : .5), col: (x, y, z, odd) => z > 3 && Math.abs(x + .5) < 1.5 + (27 - y) * .24 + 1.6 ? T : odd ? D : y > 20 ? C : L === 0 ? C : (y % 9 == 0 ? D : C) });
  bell(cape, { top: 46, bot: 2, w: 10, d: 7, fw: 9, fd: 8, rag: i => [0, 3, 1, 5][((i % 4) + 4) % 4], col: (x, y, z, odd) => z > -5 - (46 - y) * .12 ? undefined : odd ? D : C });
  // Pelerína s bielym zubatým lemom
  const zig = x => { const k = ((x + 100) % 6); return Math.min(k, 6 - k); };
  bell(b, { top: 48, bot: 36, w: 15.5, d: 6, fw: 4.5, fd: 3.5, open: y => 3.4 + (48 - y) * .22, col: (x, y, z) => { if (z > 0 && Math.abs(x + .5) < 5 + (48 - y) * .22) return T; const side = Math.abs(x + .5) / 16 > Math.abs(z + .5) / 10, u = zig(side ? z : x), lo = 36 + u; return y < lo ? undefined : y < lo + 2 ? T : (y == 44 ? L : C); }, fold: 100 });
  // Kapucňa s bielym lemom a hladká tvár
  for (let y = 46; y < 69; y++) for (let z = -11; z <= 10; z++) for (let x = -11; x < 11; x++) { const X = Math.abs(x + .5), t = y > 58 ? (y - 58) / 10 : 0, w = 10.8 * Math.sqrt(Math.max(0, 1 - t * t)), zf = y > 62 ? 10 - (y - 62) * .5 : 10; if (X > w || z > zf || X < w - 2 && z > -9 && y < 66.4 && z < 5 || z > 4 && X < 7.4 - (y < 50 ? (50 - y) * .5 : 0) && y < 64.5) continue; h.set(x, y, z, z >= Math.floor(zf) && z > 6 ? (X > 9 || y > 65 ? C : T) : (x + 40) % 6 == 0 ? D : C); }
  for (let i = 0; i < 5; i++) h.box(-4 + (i >> 1), 66 + (i >> 1), -12 - i * 2, 3 - (i >> 1), 69 - (i >> 1), -11 - i * 2, i & 1 ? D : C);
  h.box(-8, 48, -8, 7, 64, 4, '#0b0c11');
  pic(h, ['..##########..', '.############.', '##########+###', '#########+####', '#..#####+##..#', '##oo####+#oo##', '##.oo###+oo.##', '###..#####..+#', '######vv#####+', '##%###vv####%#', '##%###vv###+%#', '.#%%######%%#.', '.###%mmmm%###.', '..###%%%%###..', '...########...', '....######....'], -7, 64, 7, { '#': IV, '+': I3, '.': 0, o: [EY, 1], v: I2, '%': I2, m: '#3a3f50' }, 2);
  for (const s of sgn) for (let i = 0; i < 3; i++) h.set(s < 0 ? -5 + i : 4 - i, 60 - (i > 1 ? 1 : 0), 7, '#20232e');
  // Päť cudzích tvárí: veľké, čitateľné, každá z jedného obrázka
  const M = {
    klobuk: [['...rrrrrr...', '...rrrrrr...', '...yyyyyy...', 'rrrrrrrrrrrr', '.bbbbbbbbbb.', '.bbbbbbbbbb.', '.bkkbbbbkkb.', '.bkkbbbbkkb.', '.bbbbddbbbb.', '.bkbbddbbkb.', '.bbkkkkkkbb.', '..bbbbbbbb..', '...bbbbbb...'], { r: '#8a3428', y: '#e0b04a', b: '#b5713c', d: '#8f5529', k: '#2a1810' }],
    rytier: [['.....RR.....', '.....RR.....', '...ssssss...', '..sssllsss..', '.ssssllssss.', '.ssssllssss.', '.kkkkllkkkk.', '.ssssllssss.', '.skskllksks.', '.ssssllssss.', '.skskllksks.', '..sssllsss..', '...ssssss...'], { R: '#c8323c', s: '#8b94a8', l: '#c5ccda', k: '#1c1f29' }],
    starec: [['..wwwwwwww..', '.wwwwwwwwww.', 'wwvwwvwwvwww', 'wwsssssssssw', 'wwsssssssssw'.slice(0, 11) + 'w', 'wwskkssskksw', 'wwsssssssssw', 'wwssssddsssw', 'wwssssddsssw', 'wwsssssssssw', '.wsskkkkssw.', '..ssssssss..', '...ssssss...'], { w: '#eceff5', v: '#b9c0ce', s: '#dcb48c', d: '#b98c66', k: '#4a3426' }],
    liska: [['oo........oo', 'ooo......ooo', '.oooooooooo.', '.oooooooooo.', '.okkoooookk.'.replace('ookk', 'okko'), '.ookkookkoo.', '.oooooooooo.', '.wwooooooww.', '.wwwookowww.'.replace('ookow', 'okkow'), '..wwwkkwww..', '...wwwwww...', '....wwww....'], { o: '#d9642a', w: '#f4ece2', k: '#241410' }],
    duch: [['...wwwwww...', '..wwwwwwww..', '.wwwwwwwwww.', '.wwwwwwwwww.', '.wkkwwwwkkw.', '.wwkkwwkkww.', '.wwwwwwwwww.', '.wgwwwwwwgw.', '.wgwwkkwwgw.', '..wwwkkwww..', '...wwwwww...', '..gwwwwwwg..', '...gwwwwg...', '....gwwg....', '.....ww.....'], { w: '#e6eaf2', g: '#a8b2c6', k: '#2b303e' }] };
  Object.values(M).forEach(([rows, key], i) => { const a = (i - 2) * .62, X = R(Math.sin(a) * 33), Y = R(54 + Math.cos(a) * 34); pic(halo, rows, X - 6, Y + 6, -14, key, 2); });
  const sl = (y, z, f) => y < 2 ? T : y == 3 ? S : f ? C : D;
  return [part('head', 'head', [0, 48, 0], h), part('body', 'body', [0, 48, 0], b), part('cape', 'cape', [0, 46, -6], cape), part('robe', 'robe', [0, 26, 0], robe), part('halo', 'halo', [0, 52, -14], halo),
    part('leg_r', 'right_leg', [-3.8, 24, 0], leg(-8, '#1b1d27', D, S2)), part('leg_l', 'left_leg', [3.8, 24, 0], leg(0, '#1b1d27', D, S2)), part('arm_r', 'right_arm', [-10, 44, 0], arm(-1, { col: sl, hand: IV, hand2: I2, flare: .3 })), part('arm_l', 'left_arm', [10, 44, 0], arm(1, { col: sl, hand: IV, hand2: I2, flare: .3 }))];
}

// ---------------------------------------------------------------- Architekt mysle
/** Jedna široká cesta bludiskom: 8 × 24, každé políčko je 1 kocka; # stena, o cesta. */
const MAZE = ['##oo####', '##oo####', '##oooooo', '######oo', '#.###.oo', '#.###.oo', 'oooooooo', 'oo######', 'oo.####.', 'oo.####.', 'oooooo##', '####oo##', '.##.oo##', '.##.oo##'];
export function architekt() {
  const W = '#f3eee3', W2 = '#dcd4c4', W3 = '#b8ae9a', K = '#13262d', K2 = '#1c343c', K3 = '#2b4c56', CU = '#c98a55', CU2 = '#8d5a35', G1 = ['#35dcd6', 1], AM = ['#ffa24a', 3], b = new G(), h = new G(), robe = new G();
  const cloth = (x, y, z, odd) => Math.abs(z + .5) < 1 ? [CU, 2] : z > 0 ? (odd ? W3 : W) : (odd ? K : K2);
  body(b, (x, y, z) => z > 0 ? W2 : K);
  bell(b, { top: 47, bot: 27, w: 8.6, d: 5, fw: 1, fd: 1.4, col: cloth });
  bell(robe, { top: 28, bot: 0, w: 9.6, d: 6.4, fw: 5.6, fd: 4, rag: i => (i & 1) * 2, col: (x, y, z, odd) => y < 2 + (odd ? 2 : 0) ? [CU, 2] : y > 4 && y < 7 ? (z > 0 ? G1 : AM) : cloth(x, y, z, odd) });
  // Štóla s jednou veľkou cestou bludiskom, vpredu svetlá a vzadu tmavá
  const stole = (g, y0, y1, zf, s) => { for (let y = y0; y < y1; y++) for (let x = -5; x < 5; x++) { const e = x == -5 || x == 4, c = e ? '|' : MAZE[(y1 + 100 - y) % 14][x + 4], z = zf(y); g.set(x, y, s * z - (s < 0 ? 1 : 0), ...(e ? [CU, 2] : c == 'o' ? (s > 0 ? G1 : AM) : c == '#' ? [s > 0 ? K2 : '#0c1a20'] : [s > 0 ? W2 : K3])); g.set(x, y, s * (z - 1) - (s < 0 ? 1 : 0), K); } };
  for (const s of sgn) { stole(b, 28, 46, y => R(5.6 + (47 - y) / 20 * 1.4), s); stole(robe, 3, 28, y => R(7 + (28 - y) / 28 * 4), s); }
  for (const y of [26, 30]) b.box(-11, y, -8, 10, y + 1, 7, (x, _, z) => (Math.abs(x + .5) > 9.4 || Math.abs(z + .5) > 6.4) && Math.abs(x + .5) + Math.abs(z + .5) < 16.6 && (Math.abs(x + .5) > 5 || Math.abs(z) < 6) ? CU : undefined, 2);
  // Plecia ako tri veľké stupne hľadiska so svietiacimi oknami
  for (let k = 0; k < 3; k++) { const y = 36 + k * 4, w = 11 + k * 4, d = 7 + k * 2; b.box(-w, y, -d, w - 1, y + 3, d - 1, (x, yy, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5); if (X + Z > w + d - 3 || X < w - 5 && Z < d - 4 && yy < y + 3) return undefined; const out = X > w - 1 || Z > d - 1 || X + Z > w + d - 4, u = Z > d - 1 ? x : z, f = z >= 0; if (yy == y + 3) return X > w - 2 || Z > d - 2 || X + Z > w + d - 5 ? CU : f ? W : K3; return f ? W2 : K2; }); 
    for (let x = -w + 4; x < w - 5; x += 5) for (const s of sgn) b.box(x, y + 1, s > 0 ? d - 1 : -d, x + 1, y + 2, s > 0 ? d - 1 : -d, s > 0 ? G1[0] : AM[0], s > 0 ? 1 : 3); }
  // Dve tváre: vpredu porcelán so zavretými očami, vzadu tma s tromi očami
  h.box(-8, 49, -8, 7, 63, 7, (x, y, z) => (Math.abs(x + .5) > 7) + (Math.abs(z + .5) > 7) > 1 ? undefined : z == 0 || z == -1 ? CU : z > 0 ? (z == 7 ? W : W2) : z == -8 ? K2 : K);
  pic(h, ['....wwCCww....'.replaceAll('.', 'w'), 'wwwwwwCCwwwwww', 'CCCCwwCCwwCCCC', 'wwwCCwCCwCCwww', 'wwwwwwwwwwwwww', 'wwwwwwwwwwwwww', 'gggvwwwwwwvggg', 'wwggggwwggggww', 'wwwwgwwwwgwwww', 'vwwwgwvvwgwwwv', 'vvwwwwvvwwwwvv', 'wvvwgwwwwgwvvw', 'wwvwwwmmwwwvww', 'wwwwwwwwwwwwww', '.wwwwwCCwwwww.'], -7, 63, 8, { w: W, v: W3, C: [CU, 2], g: G1, m: '#7d4a30' });
  pic(h, ['kkkkkkCCkkkkkk', 'kkkkkaaaakkkkk', 'kkkkaapppaakkk'.replace('ppp', 'pp').padEnd(14, 'k'), 'kkkkkaaaakkkkk', 'kkkkkkCCkkkkkk', 'kaaaakkkkaaaak', 'aaaaaakkaaaaaa', 'aapppakkapppaa'.replace(/ppp/g, 'ppa'), 'aaaaaakkaaaaaa', 'kaaaakkkkaaaak', 'kkkkkkkkkkkkkk', 'kkkkkkkkkkkkkk', 'kkkCCCCCCCCkkk', 'kkkkkkkkkkkkkk'], -7, 63, -9, { k: K2, a: AM, p: '#140904', C: [CU, 2] });
  // Mesto na hlave: jedna hlavná veža a štyri menšie, s veľkými oknami
  h.box(-10, 64, -10, 9, 66, 9, (x, y, z) => { const X = Math.abs(x + .5), Z = Math.abs(z + .5); return X + Z > 17 ? undefined : y == 65 && (X > 8.6 || Z > 8.6 || X + Z > 16) ? CU : y == 66 && X < 9 && Z < 9 && X + Z < 16 ? (z >= 0 ? W : K3) : y == 64 && X < 9 && Z < 9 ? (z >= 0 ? W2 : K) : y < 66 ? (z >= 0 ? W2 : K2) : undefined; });
  const tower = (X, Z, w, H, roof) => { const n = w >> 1, y0 = 67; h.box(X - n, y0, Z - n, X + n - 1, y0 + H - 1, Z + n - 1, (x, y, z) => { const j = y - y0, f = z >= (Z == 0 ? 0 : Z) || Z > 0 ? Z >= 0 && (Z > 0 || z >= 0) : false, corner = (x == X - n || x == X + n - 1) && (z == Z - n || z == Z + n - 1); if (j == H - 1 || j == 0) return CU; return f ? (corner ? W3 : W) : (corner ? K : K3); });
    for (let j = 2; j + 3 < H; j += 6) for (const s of sgn) { const f = Z > 0 || Z == 0 && s > 0; const ww = w > 5 ? 1 : 0; h.box(X - 1 - 0 * ww, y0 + j, s > 0 ? Z + n - 1 : Z - n, X, y0 + j + 2, s > 0 ? Z + n - 1 : Z - n, f ? G1[0] : AM[0], f ? 1 : 3); h.box(s > 0 ? X + n - 1 : X - n, y0 + j, Z - 1, s > 0 ? X + n - 1 : X - n, y0 + j + 2, Z, f ? G1[0] : AM[0], f ? 1 : 3); }
    for (let k = 0; k < roof; k++) { const q = Math.max(1, n + 1 - Math.floor(k * (n + 1) / roof)); h.box(X - q, y0 + H + k, Z - q, X + q - 1, y0 + H + k, Z + q - 1, k & 1 ? CU2 : CU, 2); } h.box(X - 1, y0 + H + roof, Z - 1, X, y0 + H + roof + 1, Z, G1[0], 1); };
  tower(0, 0, 8, 20, 7); for (const s of sgn) { tower(s * 7, 5, 4, 11, 5); tower(s * 7, -5, 4, 14, 5); }
  // Dve zástavy po bokoch
  const flag = s => { const g = new G(); for (let v = 0; v < 34; v++) for (let u = -5; u < 5; u++) { const m = Math.abs(u + .5), t = v < 4 ? 4.5 - v : 0; if (m < t * 0 || v < m * .9 - .5) continue; const e = m > 4 || v > 32 || v < m * .9 + 1, c = MAZE[v % 14][u + 4] ?? '#', X = s * 23 + u, Z = -5; g.set(X, 10 + v, Z, ...(e ? [CU, 2] : c == 'o' ? G1 : [K2])); g.set(X, 10 + v, Z - 1, ...(e ? [CU, 2] : c == 'o' ? AM : ['#0c1a20'])); } return g; };
  const sl = (y, z, f) => y < 2 ? [CU, 2] : y > 2 && y < 5 ? (z >= 0 ? G1 : AM) : z >= 0 ? (f ? W : W2) : (f ? K2 : K), o = { col: sl, hand: W, hand2: W3, flare: .22 };
  return [part('head', 'head', [0, 48, 0], h), part('arm_r', 'right_arm', [-10, 44, 0], arm(-1, o)), part('arm_l', 'left_arm', [10, 44, 0], arm(1, o)), part('body', 'body', [0, 48, 0], b), part('robe', 'robe', [0, 27, 0], robe),
    part('banner_r', 'ribbon_r', [-23, 44, -5], flag(-1)), part('banner_l', 'ribbon_l', [23, 44, -5], flag(1))];
}

// ---------------------------------------------------------------- Sudca
export function sudca() {
  const Z = '#c99a3a', Z2 = '#f2cf7a', Z3 = '#7d5a1c', B = '#17181d', B2 = '#24262d', B3 = '#363a45', M = '#efe9dc', M2 = '#d3cab8', M3 = '#a69c86', Y = ['#ffb52e', 1], Y2 = ['#fff0c4', 1], b = new G(), h = new G(), robe = new G(), cape = new G(), halo = new G();
  const cloth = (x, y, z, odd) => odd ? B : B2;
  body(b, B); bell(b, { top: 47, bot: 27, w: 8.6, d: 5, fw: 1, fd: 1.4, col: cloth });
  bell(robe, { top: 28, bot: 0, w: 9.6, d: 6.4, fw: 6.6, fd: 5, col: (x, y, z, odd) => y < 4 ? [y == 0 || y == 3 ? Z2 : Z, 2] : y == 6 ? [Z3, 2] : cloth(x, y, z, odd) });
  // Pás zákona: slonovina so zlatým okrajom a veľkými riadkami
  const law = (g, y0, y1, zf) => { for (let y = y0; y < y1; y++) for (let x = -5; x < 5; x++) { const e = x == -5 || x == 4, k = (y + 1) % 5, i = Math.floor((y + 1) / 5), on = !e && k < 2 && x > -4 && x < (i & 1 ? 3 : 1); g.set(x, y, zf(y), ...(e ? [Z2, 2] : on ? (i % 3 ? Y : [Z3, 0]) : [k == 4 ? M2 : M])); g.set(x, y, zf(y) - 1, M3); } };
  law(b, 28, 46, y => R(5.6 + (47 - y) / 20 * 1.4)); law(robe, 4, 28, y => R(7 + (28 - y) / 28 * 5));
  b.box(-11, 26, -8, 10, 29, 7, (x, y, z) => { const X = Math.abs(x + .5), W = Math.abs(z + .5); return X + W > 16.6 || X < 9 && W < 6 ? undefined : y == 26 || y == 29 ? Z2 : (X + 1 | 0) % 4 == 0 ? Z3 : Z; }, 2);
  // Veľká pečať s váhami na hrudi
  pic(b, ['....zzzzz....', '..zzooooozz..', '.zoooo+oooooz'.slice(0, 11) + 'z.', '.zo+++++++oz.', 'zoo+oo+oo+ooz', 'zo+++o+o+++oz', 'zo+++o+o+++oz', 'zoooooo+ooooz'.replace('oo+oooo', 'o+ooooo'), 'zooooo+oooooz', '.zooo+++oooz.', '.zooooooooz..'.slice(0, 10) + 'oz.', '..zzooooozz..', '....zzzzz....'], -7, 44, 9, { z: [Z2, 2], o: [Z, 2], '+': Y2 }, 2);
  // Dva kamenné stupne na pleciach so zlatou hranou
  for (let k = 0; k < 2; k++) { const w = 18 - k * 5, d = 8 - k, y = 42 + k * 3; b.box(-w, y, -d, w - 1, y + 2, d - 1, (x, yy, z) => { const e = Math.abs(x + .5) > w - 1 || Math.abs(z + .5) > d - 1; return yy == y + 2 ? (e ? Z2 : B3) : yy == y && e ? Z3 : B2; }); }
  for (const s of sgn) for (const z of [-6, -1, 4]) b.box(s > 0 ? 15 : -17, 45, z, s > 0 ? 16 : -16, z == -1 ? 48 : 47, z + 1, (x, y) => y > 46 ? Z2 : Z, 2);
  // Plášť: každý svietiaci riadok je jedna živá prísaha, len veľké a málo
  for (let y = 1; y < 46; y++) { const t = (46 - y) / 45, w = R(12 + t * 7), z0 = -R(9 + t ** 1.2 * 7); for (let x = -w; x < w; x++) { const m = Math.abs(x + .5), z = z0 + R(Math.max(0, m - w + 5) * .6), e = m > w - 2 || y < 3, k = y % 6, i = Math.floor(y / 6), c = Math.floor((x + 19) / 13), on = !e && k > 1 && k < 4 && y > 6 && m < w - 4 && (x + 19) % 13 > 1 && (x + 19) % 13 < 6 + hsh(i, c, 4) * 6; cape.set(x, y, z, ...(e ? [m > w - 1 || y == 1 ? Z2 : Z, 2] : on ? (hsh(i, c, 9) > .85 ? ['#ff5a24', 1] : Y) : [B2])); cape.set(x, y, z + 1, B); } }
  // Mramorová hlava, páska cez oči, zlatá prasklina
  h.box(-8, 48, -8, 7, 63, 7, (x, y, z) => (Math.abs(x + .5) > 7) + (Math.abs(z + .5) > 7) > 1 ? undefined : M2);
  pic(h, ['MMMMMMMMMMMMMM', 'MMMMMMMMMMMMMM', 'MMMMMMMMMMMMMM', 'MMMMMMMMMMMMMM', 'MMMMMMMMMMMMMM', 'MMMMMMMMMMMMMM', 'MMMMMMMMMMMMMM', 'MMMMMmMMmMMyMM', 'MMMMMmMMmMMyMM', 'MMMMMmmmmMyMMM', 'mMMMMMMMMMyMMm', 'mmMMkkkkkkMyMm', 'MmmMMmmmmMMymM', '.MMMMMMMMMMyM.', '..MMMMMMMMMM..'], -7, 62, 8, { M, m: M3, y: Y, k: '#6e6350' }); h.box(-1, 53, 9, 0, 56, 9, M);
  h.box(-9, 56, -9, 8, 60, 9, (x, y, z) => { const X = Math.abs(x + .5), W = z > 0 ? z + .5 : -z - .5; return X < 8 && W < (z > 0 ? 9 : 8) ? undefined : y == 56 || y == 60 ? Z2 : Z; }, 2);
  h.box(-1, 57, 10, 0, 59, 10, Y2[0], 1); h.box(-5, 58, 10, 4, 58, 10, Y2[0], 1);
  // Parochňa z veľkých kučier
  const curl = (x, y, z, w, dx) => { for (let a = -2; a < 2; a++) for (let c = -2; c < 2; c++) { if (Math.abs(a + .5) + Math.abs(c + .5) > 2) continue; for (let k = 0; k < w; k++) h.set(dx ? x + k : x + a, y + c, dx ? z + a : z + k, (k == 0 || k == w - 1) && Math.abs(a + .5) + Math.abs(c + .5) < 1.5 ? Z : c == 1 ? '#fbf7ee' : c == -2 ? M3 : M); } };
  h.box(-9, 61, -9, 8, 67, 7, (x, y, z) => Math.abs(x + .5) > 8 && y > 66 || y > 66 && z < -8 ? undefined : (y + (x == -1 || x == 0 ? 1 : 0)) % 3 == 0 ? M2 : M); h.box(-9, 43, -10, 8, 63, -9, (x, y) => y % 4 == 0 ? M3 : (x + 20) % 6 == 0 ? M2 : M);
  for (let i = 0; i < 4; i++) curl(-7 + i * 4 + 1, 64, 6, 4, 0);
  for (const s of sgn) { h.box(s > 0 ? 8 : -10, 44, -8, s > 0 ? 9 : -9, 62, 4, (x, y) => y % 4 == 0 ? M3 : M2); for (let j = 0; j < 5; j++) { curl(s > 0 ? 8 : -12, 62 - j * 4, 7 + (j > 2 ? 1 : 0), 4, 1); if (j < 4) curl(s > 0 ? 9 : -12, 60 - j * 4, 1, 3, 1); } }
  // Váhy za hlavou: hrubé rameno, dve misky, ľavá s kameňom a pravá s plameňom
  const Zb = -13, bm = x => 78 + R(x * .1) - R((Math.abs(x) / 30) ** 2 * 3); for (let x = -30; x < 30; x++) { const y = bm(x), w = Math.abs(x + .5) < 4 ? 3 : 1; halo.box(x, y - w, Zb - 1, x, y + w, Zb, (X, q) => q == y + w ? Z2 : q == y - w ? Z3 : Z, 2); }
  halo.box(-3, 76, Zb - 2, 2, 81, Zb + 1, (x, y) => Math.abs(x + .5) + Math.abs(y - 78.5) < 4 ? Y2[0] : Z2, 1); for (let i = 0; i < 9; i++) halo.box(i < 5 ? -2 : -1, 82 + i, Zb - 1, i < 5 ? 1 : 0, 82 + i, Zb, i > 6 ? Y2[0] : Z, i > 6 ? 1 : 2);
  for (const s of sgn) { const X = s * 28, y0 = bm(X) - 19; for (let i = 0; i < 17; i++) { const o = R((16 - i) * .42); for (const q of [-1, 1]) if (i % 3 < 2) halo.box(X + q * o - (q < 0 ? 1 : 0), y0 + 3 + i, Zb - 1, X + q * o - (q < 0 ? 1 : 0), y0 + 3 + i, Zb, i % 3 ? Z : Z2, 2); }
    for (let j = 0; j < 3; j++) halo.box(X - 6 - j + 0, y0 + j, Zb - 6 - j + 1, X + 5 + j, y0 + j, Zb + 5 + j - 1, (x, y, z) => Math.abs(x + .5 - X) + Math.abs(z + .5 - Zb) > 9 + j ? undefined : j == 2 ? (Math.abs(x + .5 - X) + Math.abs(z + .5 - Zb) > 9 || Math.abs(x + .5 - X) > 7 ? Z2 : Z3) : Z, 2);
    if (s < 0) halo.box(X - 4, y0 + 3, Zb - 3, X + 3, y0 + 8, Zb + 2, (x, y) => y == y0 + 8 ? B3 : y == y0 + 5 ? Z : B2); else for (let i = 0; i < 9; i++) { const w = [2, 3, 3, 3, 2, 2, 1, 1, 1][i]; halo.box(X - w, y0 + 3 + i, Zb - w, X + w - 1, y0 + 3 + i, Zb + w - 1, i < 4 ? Y2[0] : Y[0], 1); } }
  const sl = (y, z, f) => y < 3 ? [y == 1 ? Z : Z2, 2] : f ? B2 : B, o = { col: sl, hand: M, hand2: M2, flare: .24 };
  const links = (g, px, y) => { for (let i = 0; i < 5; i++) { const q = y - 11 - i * 4; g.box(px - 2, q, 0, px + 1, q + 3, 1, (x, yy) => i & 1 ? (x == px - 1 || x == px ? Z2 : undefined) : (x == px - 2 || x == px + 1 || yy == q || yy == q + 3 ? Z : undefined), 2); } };
  return [part('head', 'head', [0, 48, 0], h), part('arm_r', 'right_arm', [-10, 44, 0], arm(-1, { ...o, extra: (g, px, y) => g.box(px - 2, y - 5, 3, px + 1, y - 2, 3, (x, q) => (x == px - 2 || x == px + 1) && (q == y - 5 || q == y - 2) ? undefined : Y[0], 1) })), part('arm_l', 'left_arm', [10, 44, 0], arm(1, { ...o, extra: links })),
    part('body', 'body', [0, 48, 0], b), part('robe', 'robe', [0, 27, 0], robe), part('cape', 'cape', [0, 45, -8], cape), part('halo', 'halo', [0, 78, Zb], halo)];
}
