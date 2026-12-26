// Kusy kasína, ktoré koncept nemal alebo mal len naznačené: ovocné automaty, trón, svietnik, bar, pohovka, nápis, kolesá rozobraté na stôl a rotor.
// Pomôcky (tp, bar, ex, gem, ctex…) sú z art/religion/koncept/postavy.html a art/economy/kasino/kasino.js. Jednotka je 1/16 bloku, pred kusom je +z.
const SG = new Image(); SG.src = '@SIGNS';
const guľa = (p, x, y, z, r, m, sx = 1, sy = 1, sz = 1) => { const b = add(new T.SphereGeometry(r, 12, 9), m, p); b.position.set(x, y, z); b.scale.set(sx, sy, sz); return b; };
const obraz = (k, w, h, fn, em) => ctex('kus' + k, w, h, c => { c.imageSmoothingEnabled = false; fn(c, (i, x, y, s) => c.drawImage(SG, i * 16, 0, 16, 16, x, y, s, s)); }, em);
const VRCH = {
  ceresne(g) { const R = mat('#d8202e', 'n', .2), H = mat('#8a5414'); for (const s of [-1, 1]) { guľa(g, s * 5, 5, 0, 5.4, R); guľa(g, s * 5 - 1.8, 7.4, 4, 1.2, glow('#ffd8c8')); bar(g, V(s * 5, 9.6, 0), V(1, 17, 0), .9, .9, H); } const l = guľa(g, 5.6, 16.6, 0, 3.6, mat('#dca648'), 1.3, .4, .8); l.rotation.z = -.3; },
  citrusy(g) { const c = guľa(g, -5.4, 5.4, 0, 5.2, mat('#f8cc28', 'n', .25), 1.3, 1, 1); c.rotation.z = .5; guľa(g, 5.4, 5.6, .6, 5.6, mat('#f68a1c', 'n', .25)); guľa(g, 3.4, 8.2, 4.8, 1.2, glow('#fff0c8')); guľa(g, 5.6, 11.4, .6, 2, mat('#dca648'), 1.5, .4, .9);
    // plátok citróna navrchu
    const k = new T.Group(); k.position.set(0, 14, 0); g.add(k); const d = (r, h, m) => { const b = add(new T.CylinderGeometry(r, r, h, 16), m, k); b.rotation.x = Math.PI / 2; }; d(4.6, 1.6, mat('#f8cc28')); d(3.9, 1.9, mat('#fff6d0')); for (let i = 0; i < 6; i++) { const a = i * Math.PI / 3; ex(k, [[Math.cos(a + .1) * .7, Math.sin(a + .1) * .7], [Math.cos(a + .1) * 3.4, Math.sin(a + .1) * 3.4], [Math.cos(a + .94) * 3.4, Math.sin(a + .94) * 3.4]], -1.1, 2.2, mat('#ffe04a')); } },
  hrozno(g) { const G = mat('#942c9c', 'n', .2), B = mat('#6a34b8', 'n', .2); [[-7, 11], [-2.4, 11.6], [2.4, 11.6], [7, 11], [-4.8, 7.4], [0, 7.6], [4.8, 7.4], [-2.4, 3.6], [2.4, 3.6]].forEach(([x, y], i) => { guľa(g, x, y, i % 2 ? 1.4 : 0, 3, i % 3 ? G : B); guľa(g, x - .9, y + 1.2, i % 2 ? 4 : 2.6, .6, glow('#ffdcf8')); }); bar(g, V(0, 13, 0), V(1, 18, 0), 1.1, 1.1, mat('#6a3f1a')); for (const s of [-1, 1]) { const l = guľa(g, s * 4.4, 15.6, 0, 3.6, mat('#dca648'), 1.2, .35, .9); l.rotation.z = s * .35; } },
  sedem(g) { for (const [x, y, s, z] of [[-7.4, 1.4, .72, -.6], [7.4, 1.4, .72, -.6], [0, 1.6, 1, .6]]) { const S7 = [[-4, 14], [4.4, 14], [4.4, 11], [.8, 0], [-2.8, 0], [.8, 10.6], [-4, 10.6]].map(([a, b]) => [a * s + x, b * s + y]); ex(g, S7, z - 1.4, 2.8, mat('#d8202e', 'n', .3)); ex(g, S7.map(([a, b]) => [(a - x) * 1.16 + x, (b - y - 7 * s) * 1.1 + y + 7 * s]), z - 1.8, 2, Au); } gem(g, 0, 19, 0, 2.2, '#58a8f8'); },
};
/** Ovocný automat: skriňa s krytom valcov (valce a páka sa hýbu, kreslí ich hra), výherná tabuľa, sklo s ovocím, tlačidlá a miska s mincami. */
const hraci = (g, o) => {
  const D = mat(o.c, 'wood'), E = mat(o.c2, 'wood'), K = mat('#0c080e');
  tp(g, 0, 0, 0, 22, 2.6, 16, Au); tp(g, 0, 2.6, 0, 20.6, 14, 13.6, D);
  // sklo s ovocím
  tp(g, 0, 4, 6.9, 17.4, 11.4, .7, Au); pl(g, 0, 9.7, 7.35, 15.6, 9.8, obraz('sklo' + o.mena, 48, 30, (c, s) => { const q = c.createLinearGradient(0, 0, 0, 30); q.addColorStop(0, o.c2); q.addColorStop(1, o.c); c.fillStyle = q; c.fillRect(0, 0, 48, 30); c.fillStyle = 'rgba(255,240,190,.25)'; for (let i = 0; i < 8; i++) c.fillRect(i * 6 + (i % 2), 0, 1, 30); s(o.sym[1], 1, 11, 16); s(o.sym[2], 31, 11, 16); s(o.sym[0], 12, 3, 24); }, 1));
  // miska s mincami a doska s tlačidlami
  tp(g, 0, 2.6, 8.2, 13, 1.2, 4, Au); tp(g, 0, 3.8, 10, 13, 1.4, .6, Au); for (let i = 0; i < 5; i++) zeton(g, -4.4 + i * 2.2, 3.8, 8.6 + (i % 2) * .5, 1 + i * 2 % 3, '#eab838', 1.1);
  tp(g, 0, 16.6, 1, 22, 1.4, 15.6, Au); tp(g, 0, 18, 6.4, 20, 1.6, 4.4, E); [['#f4584a', -6.6], ['#ffe078', -2.2], ['#ffe078', 2.2], ['#f6efe0', 6.6]].forEach(([c, x]) => { tp(g, x, 19.4, 6.6, 3.4, .5, 2.8, Au); tp(g, x, 19.7, 6.6, 2.6, .8, 2, glow(c)); });
  // skriňa okolo valcov: vzadu tma, po bokoch stĺpiky, medzi valcami lišty
  tp(g, 0, 18, -6.2, 20, 20, 1.6, D); for (const s of [-1, 1]) { tp(g, s * 9.2, 18, -.6, 2.4, 20, 11.6, D); tp(g, s * 9.2, 18, 5.4, 2.4, 20, 1.2, Au); for (let i = 0; i < 6; i++) guľa(g, s * 9.2, 20 + i * 3.2, 6.2, .8, glow(i % 2 ? '#fff0b4' : '#ffc84a')); }
  tp(g, 0, 18, 1.4, 16.2, 3.4, 8, D); tp(g, 0, 21.4, 5, 16.4, .7, 1.6, Au); tp(g, 0, 33.6, 5, 16.4, .7, 1.6, Au); tp(g, 0, 34.2, 1, 16.4, 4, 8, D);
  for (const s of [-1, 1]) tp(g, s * 2.6, 22, 5.2, .5, 11.8, .5, Au);
  for (const s of [-1, 1]) { tp(g, s * 8.2, 27.2, 5.8, 1.6, 1.2, .8, mat('#d8202e')); }
  // tabuľa výhier a názov
  tp(g, 0, 38, -.6, 22.4, 1.2, 14, Au); tp(g, 0, 39.2, -1, 20.6, 9, 11.4, E); tp(g, 0, 39.8, 4.6, 19, 7.8, .5, Au);
  pl(g, 0, 43.7, 4.95, 17.6, 6.6, obraz('nap' + o.mena, 64, 24, c => { c.fillStyle = '#1a0d14'; c.fillRect(0, 0, 64, 24); c.fillStyle = '#ffd860'; c.font = 'bold ' + (o.mena.length > 5 ? 12 : 18) + 'px sans-serif'; c.textAlign = 'center'; c.fillText(o.mena, 32, o.mena.length > 5 ? 16 : 18); c.fillStyle = '#ff8a5a'; for (let i = 0; i < 16; i++) { c.fillRect(i * 4 + 1, 1, 1, 1); c.fillRect(i * 4 + 1, 22, 1, 1); } }, 1));
  tp(g, 0, 48.2, -1, 22, 1.4, 13, Au);
  const v = new T.Group(); v.position.set(0, 49.4, -.6); v.scale.setScalar(.95); g.add(v); VRCH[o.vrch](v);
  for (const s of [-1, 1]) { tp(g, s * 10, 2.6, 6.4, 1.6, 14, 1.6, Au); }
  bar(g, V(10.4, 24, 0), V(12.4, 24, 0), 3, 3, Au);
};
/** Miska kolesa bez rotora a rotor s číslami, krížom a deliacimi lištami. */
const miska = (g, x, y, z, R) => { const n = []; ruletaKolo(g, x, y, z, R, { cisla: 0 }); const k = g.children[g.children.length - 1]; [...k.children].forEach((c, i) => { if (i > 2) k.remove(c); }); const d = add(new T.CylinderGeometry(R * 1.04, R * 1.04, R * .02, 37), mat('#2a1410', 'wood'), k); d.position.y = R * .19; };
const rotor = (g, R) => { ruletaKolo(g, 0, 0, 0, R, { cisla: 1 }); const k = g.children[0]; [k.children[0], k.children[1], k.children[2], k.children[k.children.length - 1]].forEach(c => k.remove(c)); };
const stolRuletaBez = g => { stolRuleta(g, { cisla: 0 }); const i = g.children.findIndex(c => c.type == 'Group' && c.position.x == -32); g.remove(g.children[i]); miska(g, -32, 21.2, 0, 15); };
const jamaKolo = g => { const R = 36; miska(g, 0, 0, 0, R); const n = 24, q = R * 1.42; for (let i = 0; i < n; i++) { const a = i / n * Math.PI * 2, b = (i + 1) / n * Math.PI * 2; tp(g, Math.cos(a) * q, 0, Math.sin(a) * q, 3, 1.4, 3, Au); tp(g, Math.cos(a) * q, 1.4, Math.sin(a) * q, 1.8, 11, 1.8, Au); guľa(g, Math.cos(a) * q, 14, Math.sin(a) * q, 1.7, i % 2 ? Au : mat('#a45cff', 'n', .2)); for (const y of [12, 6]) bar(g, V(Math.cos(a) * q, y, Math.sin(a) * q), V(Math.cos(b) * q, y, Math.sin(b) * q), y > 6 ? 1.6 : .8, y > 6 ? 1.6 : .8, Au); } };
const tron = g => {
  const F = mat('#5a34a8'), Fl = mat('#7a50d0'), Bl = mat('#1a1322', 'wood');
  tp(g, 0, 0, 1, 44, 3, 29, Bl); tp(g, 0, 3, 0, 45, .8, 29, Au);
  tp(g, 0, 3.8, 0, 30, 6.4, 20, Bl, { w: 26 }); for (const s of [-1, 1]) for (const k of [-1, 1]) { guľa(g, s * 13.4, 5.6, k * 9, 2.6, Au); tp(g, s * 13.4, 7, k * 9, 3, 4, 3, Au); }
  tp(g, 0, 9.4, 1, 27, 1.4, 19, Au); tp(g, 0, 10.4, 1.6, 23, 2.2, 17, F, { w: 21, d: 15 });
  // operadlo: zlatý rám, prešívaný zamat, koruna s pikou
  tp(g, 0, 9, -10, 28, 40, 3.4, Au); tp(g, 0, 11, -8.4, 22.6, 36, 1.4, F);
  for (const s of [-1, 1]) { tp(g, s * 15, 3.8, -10, 5, 48, 5, Au); tp(g, s * 15, 51.8, -10, 6.4, 1.8, 6.4, Au); gem(g, s * 15, 58, -10, 4, '#b070ff'); tp(g, s * 14.4, 10, 0, 4.4, 9, 17, Bl); tp(g, s * 14.4, 19, .4, 5.4, 1.8, 19, Au); guľa(g, s * 14.4, 19.6, 9.6, 3, Au); }
  ex(g, [[-14, 0], [-14, 7], [-8, 4], [-5, 11], [0, 7], [5, 11], [8, 4], [14, 7], [14, 0]].map(([x, y]) => [x, y + 48.6]), -11.4, 3, Au);
  const P = BM.pika; P.forEach((r, j) => [...r].forEach((c, i) => { if (c != '.') tp(g, (i - 4) * 1.1, 56 - j * 1.1 - 4, -8, 1.12, 1.12, 1, mat('#1a0f28')); }));
};
const svietnik = g => { const B = mat('#17121d'); tp(g, 0, 0, 0, 11, 1.6, 11, Au); tp(g, 0, 1.6, 0, 3, 32, 3, B); tp(g, 0, 33, 0, 16, 1.6, 2.4, Au);
  for (const [x, h] of [[-6.6, 0], [0, 3], [6.6, 0]]) { tp(g, x, 34.6, 0, 3, 5 + h, 3, mat('#f4ecff')); tp(g, x, 39.6 + h, 0, 2.2, 3.4, 2.2, glow('#c890ff'), { w: .6, d: .6 }); } };
/** Luster: jeden zlatý kruh, osem hrubých sviečok, štyri ramená. */
const lustrik = (g, c) => { const t = add(new T.TorusGeometry(24, 1.5, 4, 16), Au, g); t.rotation.x = Math.PI / 2; bar(g, V(0, 14, 0), V(0, 22, 0), 1.4, 1.4, Au); tp(g, 0, 11, 0, 5, 4, 5, Au);
  for (let i = 0; i < 4; i++) { const a = i * Math.PI / 2; bar(g, V(Math.cos(a) * 24, 0, Math.sin(a) * 24), V(0, 13, 0), 1.2, 1.2, Au); }
  for (let i = 0; i < 8; i++) { const a = (i + .5) * Math.PI / 4, x = Math.cos(a) * 24, z = Math.sin(a) * 24; tp(g, x, 1, z, 3, 5.4, 3, mat('#f7f0dc')); tp(g, x, 6.4, z, 2.2, 3.6, 2.2, glow(c), { w: .6, d: .6 }); } };
const hromada = g => { const C = ['#eab838', '#c8202a', '#7a3f9a', '#f2ead6']; [[-4, -3, 14, 0], [0, -4.4, 20, 1], [4, -2.4, 9, 2], [-5, 2, 7, 3], [-.6, 1, 12, 0], [4, 3, 5, 1], [-2.4, 5.4, 4, 2], [6.4, 5.8, 2, 0], [1, 6, 1, 3]].forEach(([x, z, n, c]) => zeton(g, x, 0, z, n, C[c], 2.1)); };
const FL = ['#a8233a', '#d89a2c', '#5a2f8a', '#2f4f9a', '#efe4cc', '#c4602a'];
const regal = g => { const B = mat('#2a1a38', 'wood'), S = mat('#0f0a16'); tp(g, 0, 0, -3, 80, 20, 9, B); tp(g, 0, 20, -3, 80, 1.6, 10, Au); for (let i = 0; i < 5; i++) { tp(g, -32 + i * 16, 3, 1.6, 13, 14, .8, mat('#3f2858', 'wood')); guľa(g, -32 + i * 16, 10, 2.6, 1, Au); }
  tp(g, 0, 21.6, -7, 80, 38, 1.6, S); for (const x of [-39, -13, 13, 39]) tp(g, x, 21.6, -4, 2.6, 38, 7, Au); tp(g, 0, 59, -4, 82, 3, 9, Au);
  for (let k = 0; k < 3; k++) { tp(g, 0, 21.6 + k * 12.4, -4, 78, 1, 6.6, mat('#5a3a1c', 'wood')); for (const m of [-26, 0, 26]) for (let i = -1; i < 2; i++) { const c = mat(FL[(i + 1 + k + (m ? m > 0 ? 2 : 1 : 0)) % 4], 'n', .15), x = m + i * 7; tp(g, x, 22.6 + k * 12.4, -4, 4, 5.4, 4, c); tp(g, x, 28 + k * 12.4, -4, 1.6, 2.8, 1.6, Au); } } };
const barpult = g => { const B = mat('#2a1a38', 'wood'); tp(g, 0, 0, 0, 80, 2, 12, Au); tp(g, 0, 2, -.4, 79.6, 12, 11, B); for (let i = 0; i < 5; i++) { tp(g, -32 + i * 16, 3.4, 5.2, 13, 9, .8, Au); tp(g, -32 + i * 16, 4.2, 5.7, 11.4, 7.4, .6, mat('#4a2a86')); } tp(g, 0, 14, 0, 80, 2, 15, mat('#1a1322', 'n', .2)); tp(g, 0, 13.6, 7.4, 80, 1, .8, Au);
  [[-30, 2], [-9, 3], [14, 1], [31, 4]].forEach(([x, k], i) => { tp(g, x, 16, 1, 2.4, .4, 2.4, Au); tp(g, x, 16.4, 1, .7, 2, .7, Au); tp(g, x, 18.4, 1, 2, 2.4, 2, mat(FL[i % 4], 'n', .15), { w: 3, d: 3 }); }); tp(g, 22, 16, 0, 3, 7, 3, mat('#a8233a', 'n', .15)); tp(g, 22, 23, 0, 1.2, 3, 1.2, Au); tp(g, -20, 16, 0, 6, .6, 5, Au); for (let i = 0; i < 4; i++) guľa(g, -21.6 + i % 2 * 3, 17.8, -1.2 + (i >> 1) * 2.4, 1.4, mat(['#d8202e', '#f68a1c', '#f8cc28', '#942c9c'][i])); };
const gauc = (g, c) => { const m = mat(c), l = mat(lite(c, .16)); for (const s of [-1, 1]) for (const k of [-1, 1]) guľa(g, s * 20, 1.4, k * 5, 1.5, Au); tp(g, 0, 2.6, 0, 46, 5, 14.6, m); tp(g, 0, 2.4, 7, 46, 1, .8, Au); for (const x of [-12.4, 0, 12.4]) tp(g, x, 7.4, 1.4, 12, 2.6, 11.4, l, { w: 11, d: 10 }); ex(g, [[-23, 0], [-23, 12], [-14, 15.4], [0, 17], [14, 15.4], [23, 12], [23, 0]].map(([x, y]) => [x, y + 7]), -7.4, 3.4, m); ex(g, [[-23.6, 11.4], [-14.2, 14.9], [0, 16.6], [14.2, 14.9], [23.6, 11.4], [23.6, 13], [14.2, 16.8], [0, 18.5], [-14.2, 16.8], [-23.6, 13]].map(([x, y]) => [x, y + 7]), -7.8, 4.2, Au); for (const s of [-1, 1]) { tp(g, s * 21.4, 7, .4, 4, 6.4, 13.4, m); const b = add(new T.CylinderGeometry(2.6, 2.6, 14, 12), l, g); b.rotation.x = Math.PI / 2; b.position.set(s * 21.4, 14, .4); const e = add(new T.CylinderGeometry(1.4, 1.4, 14.6, 10), Au, g); e.rotation.x = Math.PI / 2; e.position.copy(b.position); } };
/** Nápis ALL IN so žiarovkami, šírka päť blokov. */
const napis = g => { tp(g, 0, -4, -6.6, 80, 24, 2, Au); tp(g, 0, -2.6, -5.4, 76.6, 21.2, 1.4, mat('#120a1c')); const F = { A: ['.###.', '#...#', '#...#', '#####', '#...#', '#...#', '#...#'], L: ['#....', '#....', '#....', '#....', '#....', '#....', '#####'], I: ['###', '.#.', '.#.', '.#.', '.#.', '.#.', '###'], N: ['#...#', '##..#', '#.#.#', '#.#.#', '#..##', '#...#', '#...#'], ' ': Array(7).fill('..') }; let x = -29; for (const l of 'ALL IN') { F[l].forEach((r, j) => [...r].forEach((c, i) => { if (c == '#') { tp(g, x + i * 2.1 + 1, 13.4 - j * 2.1, -4.4, 2.12, 2.12, 1.4, glow('#ffd860')); tp(g, x + i * 2.1 + 1.5, 12.9 - j * 2.1, -4.7, 2.12, 2.12, .8, mat('#a45cff')); } })); x += (F[l][0].length + 1) * 2.1; }
  for (let i = 0; i < 10; i++) for (const y of [-3.3, 19.3]) guľa(g, -36 + i * 8, y, -5, 1.3, glow(i % 2 ? '#fff0b4' : '#c890ff')); };
