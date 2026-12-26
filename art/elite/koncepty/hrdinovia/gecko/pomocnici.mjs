// Pomocníci dvojice: Psyché, Proteus, Nemesis. Skladá sa za hrd.mjs (go.sh).
/** Telo, ktoré sa nehýbe trhane: spoločný pohyb rúcha z ľudia.mjs (sk_f, sk_b). */
const ruch = (t, k = 3) => ({ sk_f: { r: S(t, s => [s * k, 0, 0]) }, sk_b: { r: S(t, (s, c) => [c * k, 0, 0]) } });

// PSYCHÉ: slonovina, medené zlato a štyri motýlie krídla v marhuľovej farbe.
const PK = { o: E('#ffe2a8'), z: '#a8482a', k: E('#fff2d8'), p: '#e8895a', b: '#5a2032', e: E('#ffffff') }, PK2 = { ...PK, p: '#f0b48a', z: '#c4683e' };
const psyche = (name, o = {}) => { const SK = o.skin ?? '#d9a07c', HA = o.hair ?? '#5a2a1c', I = '#f3e6d2', I2 = '#d8c2a4', T2 = '#b04a34';
  const m = human(name, { L: 15, T: 11, aw: 3, al: 12, skin: SK,
    fn: (u, v) => v == 3 ? (u == 3 || u == 4 ? AU : I) : v == 4 ? (u == 1 || u == 2 || u == 5 || u == 6 ? E('#ffb060') : I) : v == 5 && (u < 3 || u > 4) ? (u == 0 || u == 7 ? I : I2) : v == 6 && u > 2 && u < 5 ? '#a8483c' : SK,
    coat: p => { const x = Math.abs(p.x - 3.5); if (p.y > 9) return SK; if (p.y < 2) return p.y ? AL : AD; if (p.f == 'north' && x < p.y - 7) return SK; if (p.f == 'north' && x < p.y - 5.4) return AU; return (p.x + (p.y >> 2)) % 3 ? I : I2; },
    sleeve: SK, glove: p => p.y == 5 || p.y == 1 ? AU : p.y < 5 ? I : SK, gh: 6,
    gown: p => p.y < 1 ? AD : p.y < 2 ? AL : p.y == 3 || p.y == 4 && (p.x + p.z) % 2 ? T2 : p.y == 6 && (p.x + p.z) % 4 == 1 ? '#e8895a' : (p.x + p.z) % 3 ? I : I2, flare: 11,
    hair: hair(HA, { fr: 1, sd: 5, bk: 8 }),
    body: (L, n) => [[-4.9, L - .4, -3.4, 9.8, 1.8, 6.8, p => p.y ? AL : AD], [-1.6, L - 1, -4, 3.2, 3.2, .7, kvt('#e8895a', AL, '#ffffff'), { q: 3 }]],
    arm: (s, x, n) => [[x - .5, n - 1.4, -2.5, 4, 1.2, 5, AU]],
    head: n => [[-4.5, n + 5.8, -4.6, 9, .8, 9.2, AU], [-2.4, n + 7.4, 1, 4.8, 4, 4.6, p => mix(HA, hsh(p.x, 2, p.z) > .5 ? '#ffffff' : '#000000', .1)], [-2.7, n + 7.2, .8, 5.4, .8, 5, AL],
      // tykadlá
      ...[1, -1].flatMap(s => [[s * 1.6 - .3, n + 6, -4.4, .6, 6, .6, AU, { r: [-14, 0, s * -24], p: [s * 1.6, n + 6, -4.4] }], [s * 4.3 - .7, n + 11, -6.2, 1.4, 1.4, 1.4, E('#ffe2a8')]])],
    more: (m, L, n) => {
      for (const s of [1, -1]) { const N = s > 0 ? 'r' : 'l', kr = (nm, y, c, a, z, q) => { const w = 26 / q, h = 48 / q; m.b(nm + N, 'body', [s * 1.2, n - 3, 2.6], [[s > 0 ? .8 : -.8 - w, y - h, z, w, h, .5, p => p.f == 'north' || p.f == 'south' ? wpx(Math.floor(s > 0 ? p.x : p.w - 1 - p.x), p.h - 1 - p.y, c) : null, { q }]], [0, s * a, 0]); };
        kr('kh_', n + 16, PK, 16, 3, 1.5); kr('kd_', n + 2, PK2, 24, 3.8, 1.95);
        m.b('sat_' + N, 'body', [s * 3.6, n - 2, 1], [[s > 0 ? 3 : -5, n - 15, 1.6, 2, 14, .6, p => p.y < 2 ? AU : I]], [6, 0, s * 7]); }
    } });
  const k = (t, a, b) => Object.fromEntries([1, -1].flatMap(s => { const N = s > 0 ? 'r' : 'l'; return [['kh_' + N, { r: S(t, q => [0, s * (a + q * b), 0]) }], ['kd_' + N, { r: S(t, (q, c) => [0, s * (a + c * b), 0]) }]]; }));
  m.a('pokoj', 4, { body: { r: S(4, s => [s * .7, 0, 0]) }, head: { r: S(4, (s, c) => [c, -5 + s * 2, 0]) }, arm_r: { r: S(4, s => [20, 0, 20 + s * 2]) }, arm_l: { r: S(4, s => [20, 0, -20 - s * 2]) }, ...k(4, 6, 7), ...ruch(4) });
  m.a('upokojí', 4, { body: { r: st4(4, [7, 0, 0]) }, head: { r: st4(4, [10, 0, 0]) }, arm_r: { r: S(4, s => [78 + s * 2, 0, -4]) }, arm_l: { r: S(4, s => [70 + s * 3, 0, -34]) }, ...k(4, -4, 5), ...ruch(4) }); return reg(m, 1.06); };

// PROTEUS: perleť, bridlica a koral. Tvár je hladká hladina bez čŕt, ruka a lem sa rozpúšťajú na vodu.
const MW = '#dfeaf2', MB = '#9fbdd0', MD = '#4a6278', MK = '#26323f', KO = '#f08a78', KL = '#ffc4b4';
const proteus = (name, o = {}) => { const vl = p => { const k = Math.sin((p.x + p.z) * .9 + p.y * .7) + Math.sin(p.y * .55 + p.x * .3); return k > 1.1 ? MB : k < -1 ? MK : MD; };
  const hl = p => { const x = p.x + .5 - p.w / 2, y = p.y + .5 - p.h / 2, r = Math.hypot(x * 1.15, y + 1); return Math.floor(r / 1.6) % 2 ? MB : MW; };
  const m = human(name, { L: 16, T: 12, aw: 4, al: 13, skin: MW, fn: () => MW, coat: p => p.f == 'north' && Math.abs(p.x - 3.5) < 2 - (11 - p.y) * .12 ? MW : p.y < 2 ? KO : vl(p), sleeve: vl, glove: p => p.y == 4 ? KO : MW, gh: 5,
    gown: p => p.y < 7 && hsh((p.x + p.z), p.y >> 1, 4) > .35 + p.y * .11 ? null : p.y < 5 && hsh(p.x + p.z, p.y, 6) > .6 ? E('#c8ecff') : vl(p), flare: 7,
    head: n => [[-4, n, -4, 8, 8, 8, p => p.f == 'north' ? (hl(p)) : p.f == 'up' ? MD : vl(p), { i: .45, q: 2 }], [-4.8, n + 5.6, -4.8, 9.6, 1, 9.6, p => p.f == 'up' || p.f == 'down' ? null : KO],
      // koralová koruna: konáre do strán, žiadne perie
      ...[[-3.4, 5, 24], [-1.2, 8, 8], [1.4, 7, -10], [3.6, 5.4, -26]].flatMap(([x, h, r]) => [[x - .55, n + 6.4, -4.8, 1.1, h, 1.1, p => p.y > p.h - 2 ? KL : KO, { r: [-6, 0, r], p: [x, n + 6.4, -4] }], [x + .3, n + 6.4 + h * .45, -4.7, 2.4, .9, .9, p => p.x > 1 ? KL : KO, { r: [0, 0, r + 38], p: [x, n + 6.4, -4] }]]), ...[1, -1].map(s => [s * 4.9 - .5, n + 6, -1, 1, 5, 1, KO, { r: [0, 0, s * -30] }])],
    body: (L, n) => [[-5.2, n - 2.2, -2.8, 10.4, 2.6, 5.6, p => p.y == 0 ? KO : p.f == 'up' ? MD : MB], [-1.4, n - 3.4, -3.2, 2.8, 2.8, .8, p => Math.hypot(p.x - 4, p.y - 4) < 2.2 ? E('#ffffff') : KO, { q: 3 }], [-4.9, L - .4, -3.4, 9.8, 1.8, 6.8, KO]],
    arm: (s, x, n, y) => [[x - .5, n - 2.6, -2.6, 5, 3, 5.2, p => p.y == 0 ? KO : MB]],
    more: (m, L, n) => { m.b('pl1', 'body', [0, n - 1, 2.6], [[-5, n - 14, 2.4, 10, 13.6, .8, p => p.x == 0 || p.x == p.w - 1 ? KO : vl(p)]], [6, 0, 0]).b('pl2', 'pl1', [0, n - 14, 2.8], [[-5.8, 1, 2.4, 11.6, 13.4, .8, p => p.y < 7 && hsh(p.x, p.y >> 1, 8) > .3 + p.y * .1 ? null : vl(p)]], [4, 0, 0]);
      // voda okolo ľavej ruky: kvapky, ktoré sa z nej odlepujú
      m.b('voda', 'arm_l', [-6, n - 12, 0], Array.from({ length: 16 }, (_, i) => { const a = i * 2.4, r = 3 + i * .45, s = 2 - i * .07; return [-6 + Math.cos(a) * r - s / 2, n - 8 - i * .9, Math.sin(a) * r - s / 2, s, s, s, i % 3 ? E('#c8ecff') : i % 2 ? KO : MB]; })); } });
  m.a('pokoj', 5, { body: { r: S(5, s => [s * .6, 0, 0]) }, head: { r: S(5, (s, c) => [c, 6 + s * 3, 0]) }, arm_r: { r: S(5, s => [6, 0, 10 + s]) }, arm_l: { r: S(5, s => [48 + s * 3, 0, -26]) }, voda: { r: S(5, s => [0, s * 30, 0]) }, pl1: { r: S(5, s => [-2 - s, 0, 0]) }, pl2: { r: S(5, (s, c) => [c * 3, 0, 0]) }, ...ruch(5) });
  return reg(m, 1.1); };

// NEMESIS: kosť a popol, tmavá meď. Koleso osudu na chrbte, meč a váhy.
const NB = '#e4dccc', NS = '#b8ad9c', ND = '#6e6358', NK = '#2b2522', CU = '#a8583a', CL = '#d88a5a', CD = '#5e2c20', NE = E('#ff6a2a');
const nemesis = (name, o = {}) => { const SK = o.skin ?? '#9c6a50', lt = p => hsh(p.x + p.z, 1, 7) > .62 ? NS : NB;
  const m = human(name, { L: 16, T: 12, aw: 3, al: 13, skin: SK, fn: (u, v) => v < 2 ? NK : v == 4 ? (u > 0 && u < 7 ? NE : CU) : v > 2 && v < 6 ? (v == 3 ? CL : CU) : v == 6 && u > 2 && u < 5 ? '#5a2a24' : v < 3 ? CD : SK,
    coat: p => { const x = p.x - 3.5, d = p.x + p.y; if (p.y < 2) return p.y ? CL : CD; if (p.f == 'north' || p.f == 'south') return d > 8 && d < 12 ? (d == 9 || d == 11 ? CL : CD) : (p.x + p.y * 2) % 7 == 0 ? NS : NB; return lt(p); }, sleeve: p => p.y > 9 ? NB : NK, glove: p => p.y == 6 || p.y == 1 ? CL : CU, gh: 7,
    gown: p => p.y < 1 ? CD : p.y < 2 ? CL : p.f == 'north' && Math.abs(p.x + .5 - p.w / 2) < 1.6 ? (p.y % 4 == 1 ? CL : CD) : lt(p), flare: 8,
    head: n => [[-4, n, -4, 8, 8, 8, p => p.f == 'down' ? null : p.f == 'north' ? (p.y > 13 || p.x < 1 || p.x > 14 ? NB : null) : lt(p), { i: .8, q: 2 }], [-4.9, n - 1.6, -3.4, 9.8, 2.4, 8, p => p.f == 'up' ? null : NS], [-1, n + 7.6, -5.4, 2, 3.4, 1, p => p.y > 1 ? CL : CU], ...[1, -1].map(s => [s * 2.6 - .7, n + 7.8, -5.1, 1.4, 2.2, .9, CU, { r: [0, 0, s * -18] }])],
    body: (L, n) => [[-4.9, L - .4, -3.4, 9.8, 1.8, 6.8, p => p.y ? CL : CU], ...[1, -1].map(s => [s > 0 ? 3 : -6, n - 1.4, -2.8, 3, 2, 5.6, p => p.y ? CL : CD, { r: [0, 0, s * -12] }])],
    arm: (s, x, n, y) => [[x - .3, y + 6.4, -2.3, 3.6, 1, 4.6, CL]],
    more: (m, L, n) => { const C = n + 1, R = 14, pr = [];
      for (let i = 0; i < 16; i++) { const a = i * 22.5, q = a * Math.PI / 180; pr.push([-3, C + R - 1.3, 4, 6, 2.6, 1.4, p => p.y == 0 || p.y == p.h - 1 ? CL : (p.x >> 1) % 2 ? CD : CU, { r: [0, 0, a], p: [0, C, 4.6], q: 2 }]); if (i % 2 == 0) pr.push([-.7, C + 2, 4.2, 1.4, R - 3, 1, p => p.x ? CU : CL, { r: [0, 0, a], p: [0, C, 4.6] }], [-3.4, C + R + .9, 4.3, 6.8, 6.4, .8, p => { if (p.f != 'north' && p.f != 'south') return null; const w = (p.h - p.y) / p.h, x = (p.x + .5) / p.w; return x < (1 - w) * .9 || x > .9 - (1 - w) * .1 + .1 * w ? null : p.y > p.h * .72 ? NE : p.y < 2 ? CL : x > .8 - (1 - w) * .1 ? CL : CU; }, { r: [0, 0, a], p: [0, C, 4.6], q: 2 }]); }
      m.b('koleso', 'body', [0, C, 4.6], [...pr, [-2.4, C - 2.4, 3.8, 4.8, 4.8, 1.8, CD]]);
      const X = 5.4, Y0 = n - 12.4; m.b('mec', 'arm_r', [X, Y0, 0], [[X - .5, Y0 - 3.4, -.5, 1, 5, 1, NK], [X - 2.8, Y0 - 4.4, -.7, 5.6, 1.1, 1.4, CL], [X - .9, Y0 + 1.4, -.9, 1.8, 1.6, 1.8, CU], [X - 1.1, Y0 - 22, -.3, 2.2, 18, .6, p => { if (p.f != 'north' && p.f != 'south') return NS; const w = Math.min(1, (p.y + 1) / 5) * p.w / 2, x = Math.abs(p.x + .5 - p.w / 2); return x > w ? null : x < .6 ? NE : '#d6d0c8'; }, { q: 2 }]]);
      m.b('vahy', 'arm_l', [-X, Y0, 0], [[-X - .4, Y0 - 1, -.4, .8, 4, .8, CL], [-X - 5.5, Y0 - 1.6, -.4, 11, .8, .8, CU], ...[1, -1].flatMap(s => { const d = s > 0 ? 7 : 4.4, x = -X + s * 5; return [[x - 1.6, Y0 - 1.6 - d, -.15, .3, d, .3, CL], [x + 1.3, Y0 - 1.6 - d, -.15, .3, d, .3, CL], [x - 2, Y0 - 2.6 - d, -2, 4, 1, 4, CU], ...(s > 0 ? [[x - 1, Y0 - 1.8 - d, -1, 2, 1.8, 2, E('#b472ff')]] : [])]; })]); } });
  const kl = t => ({ koleso: { r: Object.fromEntries([0, .5, 1].map(q => [q * t, [0, 0, q * 45]])) } });
  m.a('pokoj', 6, { body: { r: S(6, s => [s * .5, 0, 0]) }, head: { r: S(6, (s, c) => [c, s * 3, 0]) }, arm_r: { r: S(6, s => [10, 0, 10 + s]) }, mec: { r: st4(6, [-10, 0, -4]) }, arm_l: { r: S(6, s => [0, 0, -72 - s]) }, vahy: { r: S(6, s => [0, 0, 72 + s * 4]) }, ...kl(6), ...ruch(6, 2) });
  m.a('vracia úder', 3, { body: { r: st4(3, [4, 10, 0]) }, head: { r: st4(3, [-6, 8, 0]) }, arm_r: { r: S(3, s => [96 + s, 0, 8]) }, mec: { r: st4(3, [66, 0, 0]) }, arm_l: { r: st4(3, [0, 0, -84]) }, vahy: { r: S(3, s => [0, 0, 74 + s * 6]) }, ...kl(3), ...ruch(3, 5) }); return reg(m, 1.1); };
psyche('psyche'); proteus('proteus'); nemesis('nemesis');
