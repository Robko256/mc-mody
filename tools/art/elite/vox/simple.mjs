// Jednoduchý štýl zakladateľa (25. 12.): 1 kocka = 1 bod modelu hráča, málo veľkých tvarov, jeden výrazný prvok na podobu, 3 až 4 farby
// a jedna svietiaca. Detailné podoby ostávajú vo founder.mjs a astral.mjs. Chodidlá 0, bedrá 12, krk 24; tvár hľadí do +z, pravá strana je −x.
import { G, hsh } from './vox.mjs';
const part = (name, bone, pivot, g) => ({ name, bone, pivot, g });
const tone = (a, b, c) => (x, y, z) => { const h = hsh(x, y >> 1, z); return h > .84 ? b : h < .13 ? c : a; };
const INK = tone('#2b2338', '#352c45', '#241d30'), DEEP = tone('#1d1728', '#251e33', '#181322'), PLUM = tone('#5a2c74', '#693788', '#4d2464'), WING = tone('#43265f', '#4f2f70', '#392052'), WINE = tone('#6d2472', '#7f2d83', '#5c1d61'), SKIN = tone('#e3ae90', '#ebbca0', '#d7a083'), FUR = tone('#7d61a8', '#9076ba', '#6b5095');
const SI = '#d6d1e6', GL = '#b56dff', HOT = '#ecd6ff';
const VOID = tone('#120b20', '#180f2a', '#0e0819'), GLASS = tone('#5423a4', '#6530bd', '#471c8d'), PANE = tone('#7a43d6', '#8b55e4', '#6c38c4');
/** Kváder; rag = strapatý spodok do toľkých bodov. */
const box = (g, x0, y0, z0, x1, y1, z1, c, { rag = 0, o = 0 } = {}) => { for (let x = x0; x <= x1; x++) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) if (!rag || y >= y0 + Math.floor(hsh(x >> 1, z >> 1, 7) * (rag + 1))) g.set(x, y, z, typeof c == 'function' ? c(x, y, z) : c, o); return g; };
/** Oba boky naraz: x sa počíta od stredu von (0 = prvý bod vpravo aj vľavo). */
const both = (g, X0, y0, z0, X1, y1, z1, c, k) => { box(g, X0, y0, z0, X1, y1, z1, c, k); box(g, -1 - X1, y0, z0, -1 - X0, y1, z1, c, k); return g; };
/** Manžety a ramená netrčia dovnútra, inak by sa bili s kabátom. */
const inner = (g, s) => { for (const v of [...g.m.values()]) if (s > 0 ? v.x < -2 : v.x > 1) g.set(v.x, v.y, v.z, null); return g; };
const limbs = (leg, arm) => [-1, 1].flatMap(s => { const n = s < 0 ? 'r' : 'l', b = s < 0 ? 'right' : 'left'; return [leg && part('leg_' + n, b + '_leg', [s * 1.9, 12, 0], leg(new G(), s).move(s * 2, 0, 0)), part('arm_' + n, b + '_arm', [s * 5, 22, 0], inner(arm(new G(), s), s).move(s * 6, 0, 0))].filter(Boolean); });
const eyes = (g, y = 27, z = 4, c = GL) => { both(g, 1, y, z, 2, y, z, c, { o: 1 }); both(g, 3, y + 1, z, 3, y + 1, z, c, { o: 1 }); return g; };
/** Krídlo mory ako rovinný obrys: pre výšku y pod ramenami (0 dole) vráti polovičnú šírku a spodný okraj podľa x. */
function wings({ top = 24, z = -4, c = WING, edge = PLUM, spot = GL, lit = false } = {}) {
  const g = new G(), w = y => y > 20 ? 5 + (22 - y) : y > 9 ? 7 + Math.round((20 - y) * .45) : y > 7 ? 10 : 9, low = X => X < 2 ? 8 : X < 5 ? 1 : X < 8 ? 2 : 3 + (X - 8) * 2;
  for (let y = 0; y < top; y++) for (let X = 0; X <= w(y); X++) { if (y < low(X) || (y < 10 && y > 7 && X > 8)) continue; const rim = X == w(y) || y == low(X) || (y == 10 && X > 8), k = Math.floor(z - (top - y) * .16 + (X > 6 ? 1 : 0));
    for (const x of [X, -1 - X]) { g.set(x, y, k, rim ? edge(x, y, 0) : c(x, y, 0), rim && lit ? 1 : 0); g.set(x, y, k + 1, (lit ? VOID : WINE)(x, y, 1)); }
    
    const d1 = Math.max(Math.abs(X - 6.5), Math.abs(y - 14.5)), d2 = Math.max(Math.abs(X - 4.5), Math.abs(y - 5.5)); if (spot && (d1 == 1.5 || d2 == .5)) for (const x of [X, -1 - X]) g.set(x, y, k, spot, 1); }
  return g;
}

/** Maska: hladká tmavá maska so strieborným krížom, golier z kožušiny mory a plášť z dvoch krídel s očami. */
export function mask_simple() {
  const h = new G(); box(h, -4, 24, -4, 3, 31, 3, INK); box(h, -5, 25, -5, 4, 32, 2, DEEP); box(h, -4, 24, 4, 3, 31, 4, DEEP);
  box(h, -1, 29, 4, 0, 32, 4, SI); both(h, 2, 31, 4, 3, 31, 4, SI); both(h, 3, 25, 4, 3, 26, 4, SI); both(h, 2, 24, 4, 2, 24, 4, SI); eyes(h);
  const b = new G(); box(b, -4, 12, -2, 3, 23, 1, PLUM); box(b, -1, 14, 2, 0, 22, 2, DEEP); both(b, 1, 12, 2, 3, 22, 2, PLUM); both(b, 1, 13, 2, 1, 20, 2, SI); box(b, -4, 13, 2, -3, 13, 2, INK); box(b, -1, 13, 2, 0, 13, 2, SI);
  box(b, -8, 21, -6, 7, 24, 3, FUR, { rag: 1 }); box(b, -1, 20, 4, 0, 21, 4, GL, { o: 1 }); box(b, -4, 25, -4, 3, 25, 3, FUR); box(b, -4, 20, 3, 3, 21, 3, FUR, { rag: 1 });
  const s = side => { const g = new G(), X = side < 0 ? [-5, -1] : [0, 4]; box(g, X[0], 7, -3, X[1], 11, 2, PLUM); box(g, side < 0 ? -1 : 0, 7, 2, side < 0 ? -1 : 0, 11, 2, null); box(g, X[0], 7, -3, X[1], 7, 2, SI); box(g, X[0] + 1, 7, -2, X[1] - 1, 10, 1, null); return g; };
  return [part('head', 'head', [0, 24, 0], h), part('body', 'body', [0, 24, 0], b), part('skirt_r', 'skirt_r', [-2, 12, 0], s(-1)), part('skirt_l', 'skirt_l', [2, 12, 0], s(1)), part('cape', 'cape', [0, 23, -3], wings()),
    ...limbs((g, s) => { box(g, -2, 0, -2, 1, 11, 1, PLUM); box(g, -2, 0, -2, 1, 5, 2, DEEP); box(g, s > 0 ? -2 : -3, 5, -3, s > 0 ? 2 : 1, 6, 2, INK); box(g, s > 0 ? -2 : 1, 0, 2, s > 0 ? -2 : 1, 6, 2, null); return g; }, g => { box(g, -2, 12, -2, 1, 23, 1, PLUM); box(g, -3, 14, -3, 2, 16, 2, INK); box(g, -3, 16, -3, 2, 16, 2, SI); box(g, -2, 12, -2, 1, 13, 1, DEEP); return g; })];
}

/** Kabát: strapaté vlasy, polmaska, vysoký golier so svetlým lemom a dlhý rozšírený kabát s ružovofialovou podšívkou. */
export function coat_simple() {
  const h = new G(); box(h, -4, 24, -4, 3, 31, 3, SKIN);
  box(h, -5, 30, -5, 4, 33, 4, INK); box(h, -5, 27, -5, 4, 30, -2, INK, { rag: 1 }); both(h, 4, 27, -2, 4, 30, 3, INK, { rag: 1 }); both(h, 3, 29, 4, 4, 30, 4, INK); box(h, 1, 29, 4, 2, 31, 4, INK); box(h, -4, 34, -4, 3, 34, 2, INK); box(h, 0, 31, 5, 3, 33, 5, INK); box(h, -5, 32, 5, -2, 33, 5, INK); box(h, -1, 32, 5, -1, 32, 5, INK);
  box(h, -4, 26, 4, 3, 28, 4, DEEP); box(h, -1, 25, 4, 0, 25, 4, DEEP); eyes(h);
  const b = new G(); box(b, -4, 12, -2, 3, 23, 1, DEEP); both(b, 1, 12, 2, 4, 23, 2, INK); both(b, 4, 12, -3, 4, 23, 2, INK); box(b, -5, 12, -3, 4, 23, -3, INK); both(b, 1, 13, 2, 1, 21, 2, GL); for (const y of [13, 15]) box(b, 0, y, 2, 0, y, 2, SI);
  box(b, -1, 18, 2, 0, 23, 3, WINE); box(b, -2, 20, 3, 1, 21, 3, SI); 
  // Golier: tri platne rozložené od hlavy, svetlá horná hrana
  box(b, -5, 22, -4, 4, 24, 2, INK); box(b, -5, 24, -6, 4, 27, -6, INK); both(b, 6, 24, -5, 6, 26, 1, INK); both(b, 5, 23, 2, 5, 25, 3, INK); box(b, -5, 27, -6, 4, 27, -6, GL); both(b, 6, 26, -5, 6, 27, 1, GL); both(b, 6, 24, 1, 6, 26, 1, GL); both(b, 5, 23, 3, 5, 25, 3, GL);
  const skirt = side => { const g = new G(), put = (X, y, z, c, o) => g.set(side < 0 ? -1 - X : X, y, z, typeof c == 'function' ? c(X, y, z) : c, o);
    const ring = (y, fn) => { const f = Math.floor((12 - y) / 2.6), w = 5 + f, d = 3 + f, open = 1 + f; for (let X = 0; X < w; X++) for (let z = -d - 1; z < d; z++) if ((X == w - 1 || z == d - 1 || z == -d - 1) && !(z == d - 1 && X < open)) fn(X, z, w, d, open); };
    for (let y = 1; y < 12; y++) ring(y, (X, z, w, d) => put(X - (X == w - 1), y, z - Math.sign(z + .5) * (z == d - 1 || z == -d - 1), WINE));
    for (let y = 1; y < 12; y++) ring(y, (X, z, w, d, open) => put(X, y, z, y == 1 || (z == d - 1 && X == open) ? GL : INK));
    return g; };
  return [part('head', 'head', [0, 24, 0], h), part('body', 'body', [0, 24, 0], b), part('skirt_r', 'skirt_r', [-2, 12, 0], skirt(-1)), part('skirt_l', 'skirt_l', [2, 12, 0], skirt(1)),
    ...limbs(g => { box(g, -2, 0, -2, 1, 11, 1, DEEP); box(g, -2, 0, -2, 1, 3, 2, INK); box(g, -1, 1, 3, 0, 1, 3, SI); return g; }, g => { box(g, -2, 12, -2, 1, 23, 1, INK); box(g, -3, 21, -3, 2, 23, 2, INK); box(g, -3, 14, -3, 2, 16, 2, INK); box(g, -3, 16, -3, 2, 16, 2, GL); box(g, -2, 12, -2, 1, 13, 1, DEEP); return g; })];
}

/** Tieň: hlboká kapucňa, dve veľké krídla namiesto plášťa a rúcho, z ktorého nevidno nohy. */
export function astral_tien_simple() {
  const h = new G(); box(h, -4, 24, -4, 3, 31, 2, VOID); box(h, -5, 24, -5, 4, 33, 4, GLASS); box(h, -4, 24, 2, 3, 30, 4, null); box(h, -4, 24, 1, 3, 30, 1, VOID); box(h, -4, 33, -6, 3, 34, 0, GLASS); box(h, -3, 34, -8, 2, 35, -3, GLASS); box(h, -2, 33, -10, 1, 34, -8, GLASS);
  both(h, 4, 24, 4, 4, 30, 4, GL, { o: 1 }); box(h, -5, 31, 4, 4, 31, 4, GL, { o: 1 }); both(h, 1, 27, 2, 2, 27, 2, HOT, { o: 1 }); both(h, 2, 28, 2, 3, 28, 2, HOT, { o: 1 });
  const b = new G(); box(b, -4, 12, -2, 3, 23, 1, VOID); both(b, 3, 12, -3, 4, 23, 2, GLASS); both(b, 2, 12, 2, 2, 22, 2, GL, { o: 1 }); box(b, -1, 17, 2, 0, 20, 2, HOT, { o: 1 }); both(b, 1, 19, 2, 1, 20, 2, HOT, { o: 1 }); box(b, -7, 22, -4, 6, 24, 3, GLASS);
  const robe = side => { const g = new G(); for (let y = 0; y < 13; y++) { const f = Math.floor((12 - y) / 4), X1 = 4 + f; for (let X = 0; X <= X1; X++) for (let z = -3 - f; z <= 2 + f; z++) { if (y < Math.floor(hsh(X >> 1, z >> 1, 3) * 3)) continue; const x = side < 0 ? -1 - X : X, split = X < 2 && z > 1; g.set(x, y, z, split ? VOID(x, y, z) : X == 2 && z == 2 + f ? GL : GLASS(x, y, z), !split && X == 2 && z == 2 + f ? 1 : 0); } } return g; };
  return [part('head', 'head', [0, 24, 0], h), part('body', 'body', [0, 24, 0], b), part('skirt_r', 'skirt_r', [-2, 12, 0], robe(-1)), part('skirt_l', 'skirt_l', [2, 12, 0], robe(1)), part('cape', 'cape', [0, 23, -3], wings({ z: -5, c: GLASS, edge: () => GL, spot: HOT, lit: true })),
    ...limbs(null, (g, s) => { box(g, -2, 12, -2, 1, 23, 1, VOID); box(g, -3, 13, -3, 2, 19, 2, GLASS, { rag: 2 }); box(g, -3, 19, -3, 2, 19, 2, GL, { o: 1 }); return g; })];
}

/** Hvezdár: veľký hranatý kruh za hlavou, hviezda na hrudi a sklenené ramená. */
export function astral_hvezdar_simple() {
  const h = new G(); box(h, -4, 24, -4, 3, 31, 3, VOID); box(h, -5, 30, -5, 4, 32, 4, GLASS); box(h, -5, 24, -5, 4, 30, -4, GLASS); both(h, 1, 27, 4, 3, 27, 4, HOT, { o: 1 }); box(h, -1, 31, 5, 0, 34, 5, GL, { o: 1 });
  const b = new G(); box(b, -4, 12, -2, 3, 23, 1, VOID); both(b, 3, 12, -3, 4, 23, 2, GLASS); box(b, -4, 12, -3, 3, 23, -3, GLASS); both(b, 4, 21, -4, 8, 25, 3, PANE); both(b, 5, 26, -3, 8, 26, 2, GLASS);
  box(b, -1, 15, 2, 0, 22, 2, GL, { o: 1 }); box(b, -4, 18, 2, 3, 19, 2, GL, { o: 1 }); box(b, -1, 18, 2, 0, 19, 3, HOT, { o: 1 }); both(b, 1, 16, 2, 1, 21, 2, PANE); both(b, 2, 17, 2, 2, 20, 2, PANE); both(b, 1, 18, 2, 3, 19, 2, GL, { o: 1 });
  const H = new G(); for (let x = -17; x < 17; x++) for (let y = 11; y < 45; y++) { const X = Math.abs(x + .5), Y = Math.abs(y - 27.5), d = Math.max(X, Y, (X + Y) * .72); if (d >= 13 && d < 14) box(H, x, y, -7, x, y, -7, HOT, { o: 1 }); else if (d >= 14.6 && d < 17 && (Math.min(X, Y) < 3 || Math.abs(X - Y) < 3)) box(H, x, y, -8, x, y, -7, PANE); }
  const strip = side => { const g = new G(), X = side < 0 ? [-6, -3] : [2, 5]; box(g, X[0], 2, -4, X[1], 12, 3, GLASS); box(g, X[0] + (side < 0 ? 1 : 0), 2, -3, X[1] - (side < 0 ? 0 : 1), 11, 2, null); box(g, X[0], 2, 3, X[1], 2, 3, GL, { o: 1 }); box(g, side < 0 ? -6 : 5, 2, -4, side < 0 ? -6 : 5, 2, 3, GL, { o: 1 }); return g; };
  return [part('head', 'head', [0, 24, 0], h), part('body', 'body', [0, 24, 0], b), part('halo', 'halo', [0, 26, -7], H), part('skirt_r', 'skirt_r', [-2, 12, 0], strip(-1)), part('skirt_l', 'skirt_l', [2, 12, 0], strip(1)),
    ...limbs(g => { box(g, -2, 0, -2, 1, 11, 1, VOID); box(g, -2, 5, 2, 1, 7, 2, PANE); return g; }, g => { box(g, -2, 12, -2, 1, 23, 1, VOID); box(g, -3, 13, -3, 2, 17, 2, GLASS); box(g, -3, 17, -3, 2, 17, 2, GL, { o: 1 }); return g; })];
}

/** Hmla: bez nôh, telo sa dole rozpadáva, koruna z črepov a štyri široké stuhy. */
export function astral_hmlovina_simple() {
  const h = new G(); box(h, -4, 24, -4, 3, 31, 3, VOID); both(h, 4, 24, -5, 4, 31, 1, GLASS); box(h, -5, 24, -5, 4, 31, -5, GLASS); box(h, -5, 32, -5, 4, 32, 1, GLASS); both(h, 1, 27, 4, 1, 27, 4, HOT, { o: 1 }); both(h, 2, 28, 4, 3, 28, 4, HOT, { o: 1 });
  const H = new G(); for (const [x, y, k] of [[0, 35, 6], [4, 34, 5], [8, 32, 4]]) { both(H, x, y, -2, x + 1, y + k, -1, PANE); both(H, x, y + k, -2, x + 1, y + k, -1, HOT, { o: 1 }); }
  const b = new G(); box(b, -4, 14, -2, 3, 23, 1, VOID); both(b, 3, 16, -3, 4, 23, 2, GLASS); both(b, 4, 21, -3, 6, 24, 2, GLASS); for (let i = 0; i < 10; i++) box(b, -3 + (i >> 1), 14 + i, 2, -2 + (i >> 1), 14 + i, 2, GL, { o: 1 }); box(b, -1, 19, 2, 0, 20, 3, HOT, { o: 1 });
  box(b, -3, 9, -2, 2, 13, 1, VOID); box(b, -3, 5, -1, 0, 8, 1, VOID); box(b, -1, 1, -1, 1, 4, 0, GLASS); for (const [x, y, z, s] of [[-6, 7, 0, 1], [4, 5, -1, 1], [3, 1, 1, 0], [-4, 2, -2, 1], [1, -2, 0, 0], [-2, -1, 1, 0]]) box(b, x, y, z, x + s, y + s, z + s, PANE); both(b, 2, 11, 2, 3, 13, 2, GLASS);
  // Stuha: súvislý pás v oblúku von a dole, svieti len vonkajší okraj
  const ribbon = side => { const g = new G(), put = (X, y, z, c, o) => g.set(side < 0 ? -1 - X : X, y, z, c, o);
    // Horný pár stúpa ako krídla, dolný vlaje dozadu a dole; hrúbka sa k cípu stráca.
    for (const [x0, y0, reach, w, fy] of [[3, 19, 13, 9, u => u * 13 - u * u * 3], [3, 13, 8, 8, u => -u * 5]]) for (let k = 0; k <= 60; k++) { const u = k / 60, X = Math.round(x0 + u * reach), y = Math.round(y0 + fy(u)), n = Math.max(1, Math.round(w * (1 - u * .8)));
      for (let i = 0; i < n; i++) { const e = i == 0, yy = y - i, z = -4 - Math.round(u * 3); if (e || !g.get(side < 0 ? -1 - X : X, yy, z)?.o) put(X, yy, z, e ? GL : GLASS(X, yy, z), e ? 1 : 0); } }
    return g; };
  return [part('head', 'head', [0, 24, 0], h), part('halo', 'halo', [0, 34, -1], H), part('body', 'body', [0, 24, 0], b), part('ribbon_r', 'ribbon_r', [-5, 20, -3], ribbon(-1)), part('ribbon_l', 'ribbon_l', [5, 20, -3], ribbon(1)),
    ...limbs(null, g => { box(g, -2, 13, -2, 1, 23, 1, VOID); box(g, -3, 14, -3, 2, 18, 2, GLASS); box(g, -3, 18, -3, 2, 18, 2, GL, { o: 1 }); box(g, -1, 11, -1, 0, 12, 0, VOID); return g; })];
}
