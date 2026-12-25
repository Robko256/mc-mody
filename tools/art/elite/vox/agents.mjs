// Dvanásť agentov Autority (docs/elite/07): každý má vlastnú siluetu, predmet a farbu; spája ich fialová mora na hrudi a žiariace oči.
// Mierka 3 kocky na bod modelu hráča (chodidlá 0, bedrá 36, krk 72), kosti ako pri zakladateľovi.
import { G, hsh, mix } from './vox.mjs';
import { torso, front, lerp } from './founder.mjs';
const part = (name, bone, pivot, g) => ({ name, bone, pivot, g });
const VI = '#a55fff', VH = '#d9bcff', INK = '#15111c', DK = ['#17131e', '#211b2a', '#2b2437', '#3a314a'];
const A = v => Math.abs(v + .5), hyp = Math.hypot;
/** Štyri odtiene látky z jednej farby. */
const ramp = c => [mix(c, '#0a0812', .45), mix(c, '#0a0812', .22), c, mix(c, '#fff4e0', .2)];
const pick = (p, a, b, s = 0) => p[[1, 1, 2, 2, 2, 3][Math.floor(hsh(Math.floor(a / 4), Math.floor((b + Math.floor(a / 4) * 3) / 8), s) * 6)]];
const MOTH = ['....11', '...111', '2.1111', '211111', '21111.', '2.11..', '2111..', '21111.', '..111.', '...11.', '....1.'];
/** Znak mory: 2 = telo, 1 = krídlo. */
const moth = (X, Y) => +(MOTH[5 - Math.floor(Y + .5)]?.[Math.floor(Math.abs(X))] ?? 0) || 0;

/** Noha: nohavice, vysoká čižma a jej lem. k = hrúbka. */
function leg(C, B, trim, k = 1, extra) {
  const g = new G();
  g.fill(-9, 0, -10, 8, 36, 13, (x, y, z) => {
    const X = A(x), Z = A(z);
    if (y < 3) return X < 5 * k && z > -6 * k && z < 9 && X + Math.max(0, z - 5) < 6 * k ? (y == 0 ? INK : B[y == 2 ? 2 : 1]) : undefined;
    const w = (y < 17 ? 4.7 : 4.4) * k, d = (y < 17 ? 5 : 4.7) * k; if (X > w || Z > d || X + Z > w + d - 1.6) return;
    if (y == 17 || y == 16) return [trim, 2]; if (y < 16) return y == 8 ? B[0] : pick(B, x + 20, y, 3);
    return extra?.(x, y, z) ?? pick(C, x + z + 40, y, 1);
  });
  g.fill(-8, 15, -8, 7, 17, 7, (x, y, z) => { const X = A(x), Z = A(z), w = 5.8 * k; return X < w && Z < w && X + Z < 2 * w - 2 && (X > w - 1.3 || Z > w - 1.3) ? y == 16 ? [trim, 2] : B[3] : undefined; });
  return g;
}
/** Ruka: rukáv, manžeta, rukavica s prstami. o.wide = rozšírený rukáv, o.k = hrúbka. s = strana von. */
function arm(C, H, trim, s, o = {}) {
  const g = new G(), k = o.k ?? 1;
  g.fill(-11, 38, -11, 10, 73, 10, (x, y, z) => {
    const X = A(x), Z = A(z), out = (x + .5) * s, bell = o.wide && y < 56 ? (56 - y) * .2 * o.wide : 0, w = (y > 64 ? 5 : 4.4) * k + bell, d = (y > 64 ? 5.2 : 4.7) * k + bell;
    if (y > 72.6 - Math.max(0, out - 1) * .55 - Math.max(0, Z - 3) * .5 || X > w || Z > d || X + Z > w + d - 1.7) return;
    if (o.wide && y < 50 && X < w - 1.6 && Z < d - 1.6) return;
    if (y == 38 || y == 39) return [trim, 2]; if (y == 64) return C[0];
    return o.skin && y < 62 ? o.skin[y & 3 ? 1 : 2] : pick(C, x + z + 40, y, 5 + s);
  });
  if (!o.wide) g.fill(-8, 39, -8, 7, 46, 7, (x, y, z) => { const X = A(x), Z = A(z), w = 5.6 * k; return X < w && Z < w && X + Z < 2 * w - 1.8 ? y == 45 || y == 39 ? [trim, 2] : H[y > 43 ? 3 : 1] : undefined; });
  const h = Math.max(1, k * .95);
  g.fill(-7, 31, -7, 6, 39, 6, (x, y, z) => { const X = A(x), Z = A(z); return X < 3.7 * h && Z < 4.7 * h && X + Z < 7 * h ? H[(x + .5) * s > 2 ? 3 : 2] : undefined; });
  for (let i = 0; i < 4; i++) { const z = Math.round((-4 + i * 2) * h); g.box(-3, 28 + (i % 3 ? 0 : 1), z, 0, 32, z + 1, H[i & 1 ? 1 : 3]); }
  g.box(s > 0 ? -5 : 3, 30, 1, s > 0 ? -4 : 4, 36, 3, H[1]);
  return g;
}
/** Trup; paint(X, y, z, vpredu) vráti farbu prednej vrstvy. Vždy nesie moru. */
function chest(C, trim, o = {}) {
  const g = new G(), f = o.fat ?? 0;
  g.fill(-20, 34, -16, 19, 72, 16, (x, y, z) => torso(x, y, z, f * (y > 44 ? 1 : .5)) ? pick(C, x + z + 40, y, 7) : undefined);
  const zf = y => { let z = 16; while (z > 0 && !g.has(0, y, z)) z--; return z; };
  if (o.paint) for (let y = 36; y < 72; y++) for (let x = -14; x < 14; x++) for (const d of [1, -1]) { let z = d * 16; while (d * z > -2 && !g.has(x, y, z)) z -= d; const c = o.paint(x, y, d > 0); if (c && d * z > 0) Array.isArray(c) ? g.set(x, y, z + d, c[0], c[1]) : g.set(x, y, z + d, c); }
  g.fill(-20, 36, -16, 19, 39, 16, (x, y, z) => torso(x, y, z, 1.4 + f * .5) && !torso(x, y, z, .3 + f * .5) ? y == 36 || y == 39 ? [trim, 2] : DK[1] : undefined);
  const m = zf(60) + 1 + (o.paint ? 1 : 0); if (o.moth !== false) g.fill(-6, 55, m, 5, 66, m, (x, y) => { const k = moth(x + .5, y - 60); return k == 2 ? [VH, 1] : k ? [VI, 1] : undefined; });
  const b = zf(37) + 2; g.fill(-3, 35, b, 2, 40, b, (x, y) => A(x) > 2 || y == 35 || y == 40 ? [trim, 2] : [VI, 1]);
  return g;
}
/** Dve polovice šosu alebo rúcha. len = po akú výšku od zeme, flare = rozšírenie, open = predný otvor. */
function skirts(C, L, trim, { len = 12, flare = 8, open = 2, folds = 6, tatter = 0, deco } = {}) {
  return [-1, 1].map(s => {
    const g = new G();
    for (let y = 0; y < 41; y++) { const u = (40 - Math.floor(y / 3) * 3) / 40, w = 9 + Math.pow(u, 1.1) * flare, d = 6 + Math.pow(u, 1.1) * flare * .85;
      for (let x = -32; x < 32; x++) if ((x + .5) * s > 0) for (let z = -30; z < 30; z++) {
        const X = A(x), Z = z + .5, a = Math.atan2(Z, X), k = Math.sin(a * folds), q = hyp(X / (w + k * u * 1.4), Z / (d + k * u * 1.4)), t = 1 / Math.min(w, d);
        if (q > 1 || q < 1 - 2.2 * t || (Z > 0 && X < open + (38 - y) * .12 * (open > 0)) ) continue;
        const h = len + (tatter ? Math.floor(hsh(Math.floor(a * 5), s, 3) * tatter) : 0); if (y < h) continue;
        const out = q > 1 - 1.15 * t; g.set(x, y, z, ...(out && y < h + 2 ? [trim, tatter ? 0 : 2] : [out ? deco?.(a, y) ?? C[k > .7 ? 3 : k < -.6 ? 0 : 1 + (hsh(Math.floor(a * 3), y >> 3, 2) > .5)] : L[1]]));
      } }
    return part(s < 0 ? 'skirt_r' : 'skirt_l', s < 0 ? 'skirt_r' : 'skirt_l', [s * 6, 38, 0], g);
  });
}
/** Plášť: záhyby, lem a vlastný vzor pat(x, y). */
function cape(C, L, trim, { low = 6, wide = 22, tatter = 0, pat } = {}) {
  const g = new G();
  for (let y = 0; y < 72; y++) { const u = (71 - y) / 70, w = 10.5 + Math.pow(u, .8) * (wide - 10); for (let x = -Math.ceil(w); x < w; x++) { const X = A(x); if (X > w) continue; const h = low + (tatter ? Math.floor(hsh(x >> 1, 7, 1) * tatter) + (X > w - 3 ? 4 : 0) : (X / w) ** 2 * 5); if (y < h) continue; const F = Math.sin(X / w * 9), z = Math.round(-8 - Math.pow(u, 1.5) * 9 - F * u * 1.6), e = y < h + 1.6 || X > w - 1.4, p = pat?.(x, y, u); const c = p ?? (e ? trim : C[F > .6 ? 3 : F < -.6 ? 0 : hsh(Math.floor(X / 4), y >> 4, 1) > .5 ? 1 : 2]); Array.isArray(c) ? g.set(x, y, z, c[0], c[1]) : g.set(x, y, z, c); g.set(x, y, z + 1, L[1]); } }
  return part('cape', 'cape', [0, 71, -7], g);
}
/** Tvár: hlava s maskou okolo očí, vlasy podľa potreby. */
function face(S, mask, o = {}) {
  const g = new G();
  g.box(-5, 68, -5, 4, 73, 4, S[0]);
  g.fill(-9, 73, -9, 8, 91, 8, (x, y, z) => { const X = A(x), Z = A(z); return X + Z > 16 - (y > 89 ? 2 : 0) || (y < 75 && X + Z > 13) ? undefined : S[z > 6 || y > 82 ? 2 : 1]; });
  g.box(-1, 78, 9, 0, 81, 9, S[3]); g.box(-3, 76, 8, 2, 76, 8, mix(S[1], '#5a1a2a', .5));
  g.fill(-9, 81, 9, 8, 86, 9, (x, y) => { const X = A(x), t = 86 - Math.max(0, 5 - X) * .3 + (X > 7 ? 1 : 0); return X < 9 && y < t && !(X < 1.5 && y < 82) ? mask : undefined; });
  for (const s of [-1, 1]) g.fill(-7, 82, 9, 6, 85, 9, (x, y) => { const X = (x + .5) * s; return X > 2 && X < 6.6 && y >= 82 + (X < 3 ? 1 : 0) && y < 84 + (X > 4 ? 1 : 0) ? [X < 4 ? '#ffffff' : VH, 1] : undefined; });
  if (o.hair) g.fill(-11, 78, -11, 10, 90, 4, (x, y, z) => { const X = A(x), Z = z + .5; return X + Math.abs(Z) < 18.5 && (z < -8 && X < 10 || X > 8.6 && X < 10 && z < 1 - (90 - y) * .5) ? o.hair[(x + z + 40) % 3 == 0 ? 3 : 1] : undefined; });
  if (o.hair) g.fill(-11, 78, -11, 10, 95, 9, (x, y, z) => { const X = A(x), Z = z + .5, r = hyp(X / 10.2, (y - 85) / 9.6, Z / 10); if (r > 1 || (z > 6 && y < 88) || (X < 8.6 && Math.abs(Z) < 8.6 && y < 91) || (y < 82 && z > -2)) return; return o.hair[(x + 20 + (z >> 1)) % 4 == 0 ? 0 : (x + z + 40) % 3 == 0 ? 3 : 1]; });
  return g;
}
/** Kapucňa so špicou dozadu a hlbokým tieňom. */
function hood(C, trim, o = {}) {
  const g = new G();
  g.fill(-13, 70, -15, 12, 98, 12, (x, y, z) => { const X = A(x), Z = z + .5, top = 97 + (Z > 0 ? -Z * .15 : Z * .12), r = hyp(X / 11.6, (y - 83) / (top - 83.4), (Z + 1) / 12.4); if (y < 83 ? X > 11.6 || Math.abs(Z + 1) > 12.4 || X + Math.abs(Z + 1) > 19 : r > 1) return; const inn = X < 9.4 && Z > -9.5 && y > (z > 6 ? 72 : 73) && (y < 84 || hyp(X / 9.4, (y - 84) / (z > 5 ? 8 : 9)) < 1); if (inn) return z < 8 && z > 6 && !o.face ? INK : undefined; return z > 9 ? trim : pick(C, x + z + 40, y, 9); });
  for (let i = 0; i < 9; i++) { const w = 8 - i * .8; g.fill(-9, 84 + i, -14 - i, 8, 94, -12 - i, (x, y) => A(x) < w && y < 95 - i * .4 ? C[2 - (i & 1)] : undefined); }
  if (!o.face) for (const s of [-1, 1]) g.fill(-7, 82, 9, 6, 85, 9, (x, y) => { const X = (x + .5) * s; return X > 2 && X < 6.6 && y >= 82 + (X < 3 ? 1 : 0) && y < 84 + (X > 4 ? 1 : 0) ? [X < 4 ? '#ffffff' : o.eye ?? VH, 1] : undefined; }), g.fill(-9, 73, 7, 8, 92, 8, (x, y, z) => g.has(x, y, z) || y > 84 && hyp(A(x) / 9.6, (y - 84) / 8.4) > 1 ? undefined : DK[0]);
  return g;
}
const disc = (g, cx, cy, z, r, fn) => g.fill(Math.floor(cx - r), Math.floor(cy - r), z, Math.ceil(cx + r), Math.ceil(cy + r), z, (x, y) => { const d = hyp(x + .5 - cx, y + .5 - cy); return d < r ? fn(d, Math.atan2(y + .5 - cy, x + .5 - cx), x, y) : undefined; });
const ball = (g, cx, cy, cz, r, fn, sy = 1) => g.fill(Math.floor(cx - r), Math.floor(cy - r * sy), Math.floor(cz - r), Math.ceil(cx + r), Math.ceil(cy + r * sy), Math.ceil(cz + r), (x, y, z) => { const d = hyp(x + .5 - cx, (y + .5 - cy) / sy, z + .5 - cz) / r; return d <= 1 ? typeof fn == 'function' ? fn(d, x, y, z) : fn : undefined; });
/** Celá postava z dielov; o = {C, L, B, H, S, trim, leg, arm, chest, head, more}. */
function figure(o) {
  const L = o.L ?? DK, B = o.B ?? DK, H = o.H ?? DK, out = [], k = o.k ?? 1, ax = 15 + (o.spread ?? 0);
  for (const s of [-1, 1]) out.push(part(s < 0 ? 'leg_r' : 'leg_l', s < 0 ? 'right_leg' : 'left_leg', [s * 5.7, 36, 0], leg(o.P ?? L, B, o.trim, k, o.legs).move(s * 5, 0, 0)));
  out.push(part('body', 'body', [0, 72, 0], o.body(chest(o.C, o.trim, o.chest))));
  for (const s of [-1, 1]) { const g = arm(o.C, H, o.trim, s, { k, ...o.arm }); o.arms?.(g, s); out.push(part(s < 0 ? 'arm_r' : 'arm_l', s < 0 ? 'right_arm' : 'left_arm', [s * 15, 66, 0], g.move(s * ax, 0, 0))); }
  out.push(part('head', 'head', [0, 72, 0], o.head), ...(o.more ?? []));
  return out;
}
const SKIN = c => [mix(c, '#3a1a1a', .3), mix(c, '#3a1a1a', .12), c, mix(c, '#fff2dc', .25)], same = g => g;
/** Predmet v ruke; počiatok je dlaň, y hore pozdĺž predlaktia dole. */
const held = (s, g, dz = 0) => part('prop', s < 0 ? 'right_arm' : 'left_arm', [s * 15, 66, 0], g.move(s * 15, 32, 1 + dz));

function herold() {
  const C = ramp('#8a2130'), Y = '#f0c65a', D = '#a8782a', w = ramp('#f0e4c8');
  const h = face(SKIN('#d8a780'), C[0], { hair: ramp('#4a2a1a') });
  // Klobúk s prehnutou strechou a dlhým perom.
  h.fill(-15, 90, -14, 14, 93, 13, (x, y, z) => { const r = hyp(A(x) / 14, (z + .5) / 13), up = 90 + Math.round(Math.pow(A(x) / 14, 3) * 3); return r < 1 && (y == up || y == up + 1 && r > .9) ? r > .9 ? [Y, 2] : C[2] : undefined; });
  h.fill(-10, 91, -10, 9, 101, 9, (x, y, z) => hyp(A(x), A(z)) < 9.6 - (y - 91) * .22 ? y < 94 ? [y == 92 ? Y : D, 2] : pick(C, x + z + 30, y, 2) : undefined);
  for (let i = 0; i < 26; i++) { const y = 95 + Math.sin(i / 25 * 2.2) * 13, z = 6 - i * 1.05, r = i < 4 ? 1 : i > 21 ? 1 : 2; h.fill(8, Math.round(y) - r, Math.round(z), 9, Math.round(y) + r, Math.round(z) + 1, (x, yy) => w[yy > y ? 3 : i & 1 ? 1 : 2]); }
  // Dve zástavy na chrbte.
  const b = new G(); for (const s of [-1, 1]) { b.line([[s * 9, 48, -11], [s * 15, 112, -13]], D, 2, 0); b.line([[s * 9 + 1, 48, -11], [s * 15 + 1, 112, -13]], Y, 2); for (let y = 66; y < 107; y++) { const x0 = 9 + (y - 48) * .094, hem = 66 + Math.abs((y, 0)); for (let i = 1; i < 17; i++) { const cut = 66 + Math.abs(i - 8.5) * -0.9 + 8; if (y < cut) continue; const x = Math.round(s * (x0 + i)), z = -13 + Math.round(Math.sin(i * .6) * 1.2), e = i == 1 || i == 16 || y > 104 || y < cut + 1.5, m = moth((i - 8.5) * .8, (y - 88) * .7); b.set(x, y, z, e ? Y : m == 2 ? VH : m ? VI : pick(C, i + 20, y, 4), e ? 2 : m ? 1 : 0); b.set(x, y, z - 1, C[0]); } } ball(b, s * 15 + .5, 114, -13, 2.6, Y); }
  // Pozauna: mosadzné telo so slučkou a rozšíreným ústím.
  const p = new G(); p.line([[0, 0, -10], [0, 0, 26]], Y, 2, 0); p.line([[0, 1, -10], [0, 1, 26]], D, 2); p.line([[0, 0, -6], [0, -6, -4], [0, -7, 12], [0, 0, 16]], Y, 2); for (let z = 20; z < 34; z++) { const r = 1.2 + Math.pow((z - 20) / 13, 2) * 6.4; p.fill(-8, -8, z, 8, 9, z, (x, y) => { const d = hyp(x, y - .5); return d < r + .3 && d > r - 1.3 ? [z > 31 ? '#ffe9a0' : Y, 2] : d <= r - 1.3 && z < 23 ? INK : undefined; }); } p.fill(-1, -1, -12, 1, 2, -11, () => [D, 2]); p.fill(0, -8, 1, 0, -1, 9, (x, y, z) => y > -7 && z > 2 && z < 8 ? undefined : undefined); for (let z = 0; z < 14; z++) for (let y = -9 - (z % 5 < 2 ? 2 : 0); y < -1; y++) p.set(0, y, z + 1, z == 0 || z == 13 || y < -9 ? Y : C[2]);
  return figure({ C, P: ramp('#3a2030'), trim: Y, B: ramp('#3a2018'), H: w, chest: { paint: (x, y, f) => { const X = A(x), W = 8.6 - (y < 48 ? 1 : 0); return X < W ? X > W - 1.2 || y < 37 ? [Y, 2] : (x < 0) == (y > 54) ? C[2] : w[2] : undefined; } }, body: g => { g.fill(-8, 68, -8, 7, 74, 7, (x, y, z) => hyp(A(x), A(z)) > 5.6 && hyp(A(x), A(z)) < 8 ? w[y & 1 ? 3 : 2] : undefined); return g; },
    arms: g => g.fill(-8, 60, -8, 7, 74, 7, (x, y, z) => { const r = hyp(A(x), (y - 66) * .95, A(z)); return r < 7.6 && r > 5 ? (Math.floor((Math.atan2(z + .5, x + .5) + 3.2) * 3) & 1 ? w[2] : C[2]) : undefined; }),
    head: h, more: [part('banners', 'body', [0, 72, 0], b), held(-1, p), ...skirts(C, w, Y, { len: 24, flare: 7, open: 3, deco: a => Math.floor((a + 3.2) * 4) & 1 ? w[2] : undefined })] });
}
function kadidlar() {
  const C = ramp('#6a3f70'), R = ramp('#f09ac0'), Y = '#e8c070', D = '#9a6a3a';
  const h = hood(C, Y, { face: false, eye: '#ffc8e6' });
  // Závoj pod očami a misky s dymom na pleciach.
  h.fill(-9, 66, 9, 8, 81, 10, (x, y, z) => A(x) < 8.4 - (y < 70 ? (70 - y) : 0) && z == 9 + (y < 76) ? y == 80 ? [Y, 2] : R[(x + y & 3) == 0 ? 3 : 1] : undefined);
  const b = new G(); for (const s of [-1, 1]) { b.fill(-24, 70, -6, 23, 78, 5, (x, y, z) => { const r = hyp(x + .5 - s * 14, z + .5), w = 3 + (y - 70) * .55; return r < w && (r > w - 1.4 || y < 73) ? [y > 76 ? Y : D, 2] : r < w && y == 75 ? [R[3], 1] : undefined; }); for (let i = 0; i < 16; i++) { const a = i * .55; ball(b, s * 14 + Math.sin(a) * (1 + i * .16), 78 + i * 1.7, Math.cos(a) * (1 + i * .16), Math.max(.8, 2.4 - i * .1), () => [i & 1 ? '#f7c6de' : '#e08ab4', i % 3 == 0 ? 1 : 0]); } }
  const p = new G(); for (const [a, c] of [[0, 0], [2.1, 1], [4.2, 2]]) for (let i = 0; i < 22; i++) { const u = Math.max(0, (i - 8) / 14); p.set(Math.cos(a) * 3.6 * u, -2 - i, Math.sin(a) * 3.6 * u, i & 1 ? Y : D, 2); }
  p.fill(-6, -40, -6, 6, -22, 6, (x, y, z) => { const r = hyp(x, z), v = y + 32, w = v > 4 ? 5.4 - (v - 4) * .9 : v > -4 ? 5.6 : 5.6 - (-4 - v) * 1.1; if (r > w) return; const hole = v > 0 && v < 5 && (Math.floor((Math.atan2(z, x) + 3.2) * 2.2) & 1); return r < w - 1.2 ? [R[2], 1] : hole ? [R[3], 1] : [v == 0 || v == 5 ? Y : D, 2]; });
  return figure({ C, trim: Y, H: ramp('#caa0b8'), arm: { wide: 1.2 }, chest: { paint: (x, y) => A(x) < 4 ? A(x) > 2.8 ? [Y, 2] : R[y % 6 < 2 ? 3 : 2] : y > 62 && (x + y) % 5 == 0 ? R[1] : undefined }, body: g => g.add(b), head: h, more: [held(-1, p), ...skirts(C, R, Y, { len: 2, flare: 13, open: 0, folds: 9, deco: (a, y) => y % 9 == 0 && y < 34 ? R[1] : undefined }), cape(C, R, Y, { low: 14, wide: 17 })] });
}
function prach() {
  const C = ramp('#7a7468'), W = ramp('#cfc6b0'), Y = '#e8dcb8', GL = '#ffe9b0';
  const h = hood(C, W[1], { eye: GL }); h.fill(-9, 72, 9, 8, 80, 11, (x, y, z) => A(x) + (80 - y) * .25 < 9 && z <= 10 ? W[(y + (x >> 2)) % 3 ? 2 : 0] : undefined);
  // Veľké presýpacie hodiny na chrbte.
  const b = new G(), hx = (y) => { const v = Math.abs(y - 60) / 17; return 2 + Math.pow(v, .8) * 9; };
  b.fill(-14, 40, -26, 13, 80, -8, (x, y, z) => { const r = hyp(x + .5, z + 17); if (y < 43 || y > 77) return r < 13 ? [y == 42 || y == 78 ? '#c9a24a' : '#6a4a20', 2] : undefined; const w = hx(y); if (r > w) return; const sand = y < 56 && y < 44 + 12 - r * .7 || y > 62 && y < 72 - Math.max(0, 5 - r); return r > w - 1.1 ? sand ? '#d8b878' : (Math.floor((Math.atan2(z + 17, x + .5) + 3.2) * 2) % 3 ? undefined : '#a8c0c8') : sand ? [GL, 1] : r < 1.2 ? [GL, 1] : undefined; });
  for (const [x, z] of [[-11, -10], [10, -10], [-11, -24], [10, -24]]) b.box(x, 43, z, x + 1, 77, z + 1, (a, y) => y % 9 == 0 ? '#c9a24a' : '#6a4a20', 2);
  // Prášok sa sype z dlane.
  const p = new G(); ball(p, 0, -1, 2, 4, (d, x, y) => y < 0 ? W[2] : [GL, 1], .6); for (let i = 0; i < 46; i++) { const a = i * 2.4, y = -4 - i * .55, r = 1 + i * .07; p.set(Math.cos(a) * r, y, 2 + Math.sin(a) * r, i % 3 ? W[3] : GL, i % 3 ? 0 : 1); }
  return figure({ C, trim: '#a89868', H: W, arm: { wide: .9 }, chest: { paint: (x, y) => (Math.abs(x * .8 + y - 58) < 3 || Math.abs(x * .8 - y + 52) < 2.4) ? W[(x + y) & 3 ? 2 : 0] : undefined }, body: g => g.add(b), head: h, more: [held(-1, p), ...skirts(C, W, W[0], { len: 4, flare: 9, open: 3, tatter: 13, folds: 7 })] });
}
function nakaza() {
  const C = ramp('#2f4a34'), GR = '#a8f05a', BN = ramp('#d8cfae'), LE = ramp('#5a4228');
  const h = face(ramp('#241f1a'), INK); 
  // Morová maska: zahnutý zobák, okrúhle sklá, široký klobúk.
  h.fill(-9, 74, 7, 8, 89, 9, (x, y, z) => A(x) < 8.6 ? BN[y % 5 == 0 ? 0 : 2] : undefined);
  for (let i = 0; i < 20; i++) { const r = 5.4 - i * .24, y = 80 - Math.pow(i / 19, 2) * 7, z = 9 + i; h.fill(-6, Math.floor(y - r), z, 5, Math.ceil(y + r), z, (x, yy) => { const d = hyp(x + .5, (yy + .5 - y) * 1.05); return d < r ? i % 5 == 4 ? LE[1] : BN[yy > y ? 3 : 1] : undefined; }); } h.box(-1, 72, 28, 0, 74, 29, INK);
  for (const s of [-1, 1]) disc(h, s * 5.2, 85, 10, 3.7, d => d > 2.5 ? ['#8a6a30', 2] : [d < 1.2 ? '#f4ffd8' : GR, 1]), disc(h, s * 5.2, 85, 11, 3.7, d => d > 2.7 ? ['#c9a24a', 2] : undefined);
  h.fill(-18, 90, -18, 17, 92, 17, (x, y, z) => { const r = hyp(x + .5, z + .5); return r < 17.4 && y == 91 - (r > 14 ? 1 : 0) ? LE[r > 16 ? 0 : 1] : undefined; }); h.fill(-10, 91, -10, 9, 102, 9, (x, y, z) => hyp(x + .5, z + .5) < 9.4 - (y - 91) * .16 - (y > 100 ? 1.5 : 0) ? y < 95 ? C[1] : LE[(x + z + y & 7) == 0 ? 0 : 1] : undefined); h.fill(-2, 92, 9, 1, 95, 10, () => ['#c9a24a', 2]);
  // Fľaše s kvapalinou na chrbte a hadička k ruke.
  const b = new G(); for (const [cx, H0, y0] of [[-7, 22, 46], [2, 28, 43], [10, 18, 49]]) { b.fill(cx - 5, y0, -19, cx + 4, y0 + H0, -9, (x, y, z) => { const r = hyp(x + .5 - cx, z + 14), v = y - y0, w = v > H0 - 6 ? 4.4 - (v - H0 + 6) * .7 : 4.4; if (r > w) return; return v < 2 || v > H0 - 3 ? ['#8a6a30', 2] : v % 8 == 0 ? ['#c9a24a', 2] : v < H0 * .66 ? [hsh(x, y, z) > .86 ? '#e6ffb0' : '#7ad03a', 1] : '#5a7a5a'; }); } b.line([[10, 66, -14], [18, 62, -8], [19, 50, -2]], '#6ab02a', 1);
  // Vredy na pravom pleci.
  return figure({ C, trim: '#8a7a3a', H: LE, B: LE, L: ramp('#26302a'), chest: { paint: (x, y) => A(x) < 1 ? LE[0] : A(x) < 6 && y > 44 ? LE[(y % 7) ? 1 : 0] : undefined }, body: g => g.add(b), arms: (g, s) => { if (s > 0) return; for (const [x, y, z, r] of [[-4, 70, 2, 4.6], [1, 73, -3, 3.4], [-6, 62, -2, 3.6], [-4, 54, 3, 3], [2, 66, 5, 2.8]]) ball(g, x, y, z, r, (d, a, b, c) => { const v = hsh(a, b, c); return v > .86 ? [GR, 1] : ['#3f6a2e', '#54863a', '#6aa048'][Math.floor(v * 3.4)]; }), ball(g, x - r * .5, y + r * .45, z + r * .5, r * .55, () => [GR, 1]); }, head: h, more: skirts(C, LE, '#8a7a3a', { len: 5, flare: 10, open: 3, folds: 5 }) });
}
function fatamorgana() {
  const C = ramp('#c86a2a'), W = ramp('#ffe4b0'), Y = '#ffd06a', SK = SKIN('#c98a5a'), T = ramp('#2a8a90');
  const h = face(SK, C[0]);
  // Vysoký turban so šperkom a šatkou.
  h.fill(-13, 86, -13, 12, 106, 11, (x, y, z) => { const X = x + .5, Z = z + .5, r = hyp(X / 11.8, (y - 91) / (y > 91 ? 13 : 6), (Z + .5) / 11.8); if (r > 1 || r < .62 && y < 90 || z > 7 && y < 88) return; const k = Math.floor((X * .55 + y * 1.1 + Z * .2) / 3.2); return W[k & 1 ? 1 : k % 4 ? 2 : 3]; }); ball(h, 0, 95, 11, 3.4, d => d > .7 ? [Y, 2] : [VI, 1]); for (let i = 0; i < 13; i++) h.fill(-1, 97 + i, 9 - Math.floor(i * i * .05), 0, 98 + i, 10 - Math.floor(i * i * .05), () => i > 9 ? T[3] : T[1]);
  h.fill(-9, 70, 8, 8, 80, 10, (x, y, z) => z == (y > 77 ? 9 : 10) && A(x) < 8.6 - Math.max(0, 74 - y) ? T[(x + y) % 4 ? 2 : 3] : undefined);
  // Kruh zrkadiel za chrbtom.
  const m = new G(); for (let i = 0; i < 9; i++) { const a = Math.PI / 2 + (i - 4) * .56, cx = Math.cos(a) * 27, cy = 66 + Math.sin(a) * 27, r = i & 1 ? 5.2 : 7.4; for (const z of [-15, -14]) disc(m, cx, cy, z, r, (d, b, x, y) => { const q = Math.abs(x + .5 - cx) + Math.abs(y + .5 - cy); return q > r * 1.25 ? undefined : q > r * 1.25 - 2 ? [Y, 2] : z == -15 ? C[0] : [(x + y & 7) < 2 ? '#ffffff' : i & 1 ? '#8fe0e0' : '#ffdca0', 1]; }); } disc(m, 0, 66, -16, 28, d => d > 26.4 ? [Y, 2] : undefined);
  const rb = s => { const g = new G(); for (let i = 0; i < 54; i++) { const y = 68 - i, x = s * (12 + Math.sin(i * .16) * 4 + i * .2); g.fill(Math.round(x) - 2, y, -9 - (i >> 3), Math.round(x) + 2, y, -9 - (i >> 3), xx => i > 50 ? [Y, 2] : T[(i >> 2) + xx & 3 ? 2 : 3]); } return part(s < 0 ? 'ribbon_r' : 'ribbon_l', s < 0 ? 'ribbon_r' : 'ribbon_l', [s * 12, 68, -9], g); };
  const p = new G(); disc(p, 0, 9, 2, 8, d => d > 6 ? [Y, 2] : [d < 2 ? '#ffffff' : '#ffdca0', 1]); disc(p, 0, 9, 1, 8, () => [C[1], 2]); p.box(-1, -8, 1, 0, 2, 2, Y, 2);
  return figure({ C, P: W, trim: Y, H: SK, arm: { skin: SK }, chest: { paint: (x, y) => y < 47 ? SK[y == 43 && A(x) < 1 ? 0 : 2] : A(x) < 2.4 || (y - 47) < 2 ? [Y, 2] : undefined }, body: g => { g.fill(-13, 64, -10, 12, 73, 11, (x, y, z) => { const r = hyp((x + .5) / 12, (z + .5) / 9.6); return r < 1 && r > .62 && y < 73 - r * 5 ? W[(x + z + y) % 5 ? 2 : 3] : undefined; }); return g; }, head: h, more: [part('halo', 'halo', [0, 70, -12], m), rb(-1), rb(1), held(-1, p), ...skirts(W, C, Y, { len: 9, flare: 9, open: 4, folds: 8, deco: (a, y) => y % 12 < 2 ? C[2] : undefined })] });
}
function kolos() {
  const R = ['#3a3a44', '#4c4c57', '#62626e', '#7c7c88'], GL = '#b57bff', MO = ['#3f5230', '#546b3c'];
  const crack = (x, y, z) => Math.abs(Math.sin(x * .42 + Math.sin(y * .23) * 2.1) * 5 + Math.sin(z * .5 + y * .31) * 3) < .17, rock = (x, y, z, m) => crack(x, y, z) ? [GL, 1] : m && y > m && hsh(x >> 1, 3, z >> 1) > .45 ? MO[(x + z) & 1] : R[Math.min(3, Math.floor(hsh(Math.floor((x + Math.floor(y / 5) * 3) / 6), Math.floor(y / 5), Math.floor(z / 6)) * 4))];
  const lump = (g, cx, cy, cz, r, sy, m) => g.fill(Math.floor(cx - r - 1), Math.floor(cy - r * sy - 1), Math.floor(cz - r - 1), Math.ceil(cx + r), Math.ceil(cy + r * sy), Math.ceil(cz + r), (x, y, z) => { const X = Math.abs(x + .5 - cx), Y = Math.abs(y + .5 - cy) / sy, Z = Math.abs(z + .5 - cz); return Math.max(X, Y, Z) < r && X + Y + Z < r * 2.15 && X + Z < r * 1.65 && X + Y < r * 1.65 && Y + Z < r * 1.65 ? rock(x, y, z, m) : undefined; });
  const out = [];
  for (const s of [-1, 1]) { const g = new G(); lump(g, s * 7, 6, 1, 8.4, .8); lump(g, s * 7, 20, 0, 7, 1.1); lump(g, s * 6.4, 31, 0, 6.6, .8); out.push(part(s < 0 ? 'leg_r' : 'leg_l', s < 0 ? 'right_leg' : 'left_leg', [s * 5.7, 36, 0], g)); }
  const b = new G(); lump(b, 0, 40, 0, 12.5, .62); lump(b, 0, 58, -1, 17.4, .9, 71); for (const s of [-1, 1]) lump(b, s * 7.4, 61, 9.4, 7.4, .82); for (const [x, y, z, r] of [[-8, 74, -11, 6], [7, 76, -10, 7], [0, 66, -17, 7], [-4, 82, -13, 4]]) lump(b, x, y, z, r, 1.25, y - 2);
  b.fill(-6, 53, 17, 5, 65, 18, (x, y) => { const k = moth(x + .5, y - 59); return k == 2 ? [VH, 1] : k ? [VI, 1] : undefined; }); out.push(part('body', 'body', [0, 72, 0], b));
  for (const s of [-1, 1]) { const g = new G(); lump(g, s * 21, 68, 0, 10.6, .92, 73); lump(g, s * 22, 53, 0, 7, 1.15); lump(g, s * 22, 36, 2, 10.4, 1.02); for (let i = 0; i < 4; i++) lump(g, s * 22 + (i - 1.5) * 4.7, 25, 6, 3.2, 1.2); out.push(part(s < 0 ? 'arm_r' : 'arm_l', s < 0 ? 'right_arm' : 'left_arm', [s * 15, 66, 0], g)); }
  const h = new G(); lump(h, 0, 80, 3, 9.4, .92, 86); h.fill(-9, 84, 9, 8, 87, 13, (x, y, z) => A(x) < 8.4 && z < 13 - (y > 85 ? 1 : 0) ? R[y > 85 ? 3 : 2] : undefined); for (const s of [-1, 1]) h.box(s < 0 ? -7 : 3, 80, 11, s < 0 ? -4 : 6, 82, 12, (x, y) => y == 82 ? '#ffffff' : VH, 1); h.fill(-8, 71, 8, 7, 76, 13, (x, y, z) => A(x) < 7.4 && z < 12 + (y > 73) ? R[(x + 9) % 4 == 0 ? 0 : 2] : undefined); out.push(part('head', 'head', [0, 72, 0], h));
  return out;
}
function lovec() {
  const C = ramp('#4a5a2c'), LE = ramp('#7a4f28'), BN = ramp('#e6dcc0'), F = ramp('#6a4a34'), GL = '#ffb84a';
  const h = hood(C, LE[1], { eye: GL });
  // Jelenia lebka ako maska a parožie.
  h.fill(-8, 74, 9, 7, 92, 13, (x, y, z) => { const X = A(x), w = y > 82 ? 7.6 : 7.6 - (82 - y) * .42, d = y > 84 ? 11 : 13; if (X > w || z > d) return; if (X > 2.6 && X < 6 && y > 82 && y < 86) return z > 9 ? undefined : [GL, 1]; if (X < 2 && X > .6 && y < 78 && z > 11) return INK; return BN[X < 1 || y == 87 ? 0 : z > 11 ? 3 : 2]; });
  for (const s of [-1, 1]) { const T = [[6, 91, 3], [10, 98, 0], [17, 103, -3], [21, 112, -4], [19, 122, -3]], L = p => p.map(([x, y, z]) => [s * x, y, z]); h.line(L(T), BN[1], 0, 1); for (const q of [[[12, 100, -1], [12, 109, 4], [10, 114, 5]], [[17, 103, -3], [24, 105, 1], [27, 111, 2]], [[21, 112, -4], [27, 118, -4]], [[8, 95, 1], [6, 101, 6]]]) h.line(L(q), BN[2]), h.line(L(q).map(([x, y, z]) => [x, y, z - 1]), BN[1]); }
  const b = new G(); b.fill(-3, 42, -18, 8, 70, -9, (x, y, z) => { const c = 2 + (y - 56) * .12, r = hyp(x + .5 - c, z + 13.5); return r < 4.6 ? r > 3.3 || y < 44 ? LE[y % 8 == 0 ? 3 : 1] : y < 66 ? LE[0] : undefined : undefined; }); for (const [dx, dz] of [[-1, -12], [2, -15], [4, -12], [1, -10], [5, -15]]) { b.line([[dx + 1, 64, dz], [dx + 2, 78, dz]], LE[2]); b.fill(dx + 1, 75, dz - 1, dx + 3, 82, dz + 1, (x, y, z) => x == dx + 2 || z == dz ? [y > 80 ? GL : '#c9483a', 0] : undefined); }
  b.fill(-14, 60, -11, 13, 73, 11, (x, y, z) => { const r = hyp((x + .5) / 13, (z + .5) / 9.6), y1 = 72.5 - r * 4, lo = 62 + hsh(x >> 1, z >> 1, 3) * 5; return r < 1 && r > .66 && y < y1 && y > lo ? F[Math.floor(hsh(x, y >> 1, z) * 4)] : undefined; });
  // Dlhý luk v ľavej ruke.
  const p = new G(); for (let i = -34; i <= 34; i++) { const u = i / 34, z = Math.round(10 - u * u * 15 + (Math.abs(u) > .9 ? (Math.abs(u) - .9) * 40 : 0)); p.fill(-1, i, z - 1, 0, i, z + 1, () => Math.abs(i) < 5 ? LE[0] : Math.abs(i) % 11 == 0 ? ['#c9a24a', 2] : LE[2]); } p.line([[0, -34, -2], [0, 34, -2]], '#f2e8d0'); 
  return figure({ C, P: ramp('#4a3a28'), trim: '#c9a24a', B: LE, H: LE, chest: { paint: (x, y, f) => Math.abs(x + (f ? 1 : -1) * (y - 55) * .7) < 1.8 ? LE[1] : A(x) < 1 && y % 5 < 2 && y < 54 ? LE[3] : undefined }, body: g => g.add(b), arms: g => g.fill(-7, 47, -7, 6, 58, 6, (x, y, z) => { const X = A(x), Z = A(z); return X < 5.4 && Z < 5.8 && X + Z < 9.6 && (X > 4 || Z > 4.4) ? y % 4 == 0 ? ['#c9a24a', 2] : LE[2] : undefined; }), head: h, more: [held(1, p.move(0, -1, 4)), ...skirts(C, F, LE[1], { len: 20, flare: 6, open: 4, tatter: 6 })] });
}
function strazca() {
  const M = ['#3a4654', '#50606f', '#6d7f90', '#93a8ba'], GL = '#a8dcff', Y = '#d8c48a', C = ramp('#2f4a7a');
  const h = new G(); h.box(-5, 68, -5, 4, 73, 4, M[0]);
  h.fill(-11, 71, -11, 10, 97, 12, (x, y, z) => { const X = A(x), Z = z + .5, w = 10.2 - (y > 90 ? (y - 90) * .9 : 0) - (y < 74 ? 74 - y : 0) * .6, d = Z > 0 ? w + 1.2 - X * .22 : w; if (X > w || Math.abs(Z) > d || X + Math.abs(Z) > w * 1.72) return; const f = z > 5; if (f && y > 81 && y < 85 && X < 8.4 && X > .8) return z > 8 ? undefined : [y == 83 ? '#ffffff' : GL, 1]; if (f && X < 1) return [Y, 2]; if (f && y < 80 && y % 3 == 0 && X > 3 && X < 7) return INK; return [M[y == 81 || y == 85 ? 3 : (y + (x >> 2)) % 9 == 0 ? 1 : 2], 2]; });
  h.fill(-1, 94, -13, 0, 106, 9, (x, y, z) => { const v = hyp((z + 2) / 11, (y - 94) / 12); return v < 1 ? [y > 94 + Math.sqrt(Math.max(0, 1 - ((z + 2) / 11) ** 2)) * 9 ? '#ffffff' : z & 1 ? C[3] : C[2], 0] : undefined; }); for (const s of [-1, 1]) disc(h.fill(0, 0, 0, 0, 0, 0, () => undefined), s * 10, 84, 0, .1, () => undefined);
  const pad = (g, s) => { for (let i = 0; i < 3; i++) g.fill(-12, 58 + i * 5, -10, 11, 70 + i * 4, 9, (x, y, z) => { const o = (x + .5) * s, r = hyp((x + .5 - s * 1) / (10 - (2 - i) * 1.1), (y - 58 - i * 4) / 12, (z + .5) / (9.6 - (2 - i) * .7)); return r < 1 && r > .78 && o > -4 && y > 58 + i * 4 ? [y == 59 + i * 4 ? Y : M[i + 1], 2] : undefined; }); };
  // Vežový štít: vrstvený, s morou a žiariacim lemom.
  const p = new G(); for (let y = -36; y < 30; y++) for (let x = -17; x < 17; x++) { const X = A(x), w = y > -18 ? 16 - Math.max(0, y - 22) * .6 : 16 - Math.pow((-18 - y) / 18, 1.6) * 15; if (X > w || y > 26 + (1 - X / 16) * 4) continue; const z = 9 - Math.round(X * X * .018), e = w - X < 2 || y > 24, q = moth((x + .5) * .5, (y - 0) * .5), rv = w - X > 3 && w - X < 5 && y % 8 == 0; p.set(x, y, z, q == 2 ? '#ffffff' : q ? GL : e ? Y : rv ? '#f0e0b0' : X < 1 ? M[3] : (y + 60) % 20 < 1 ? M[0] : C[x < 0 == y > 0 ? 1 : 2], q ? 1 : 2); p.set(x, y, z - 1, M[1], 2); if (e) p.set(x, y, z + 1, Y, 2); else if (w - X < 3) p.set(x, y, z + 1, GL, 1); } p.box(-1, -6, 3, 0, 6, 7, M[0]);
  return figure({ C: M, P: M, trim: Y, B: M, H: M, k: 1.18, spread: 1, chest: { fat: 2.2, paint: (x, y) => A(x) < 1 ? [M[3], 2] : y < 48 && y % 4 == 0 ? M[0] : y > 66 ? [Y, 2] : undefined }, body: g => { g.fill(-11, 68, -10, 10, 77, 9, (x, y, z) => { const r = hyp((x + .5) / 10.6, (z + .5) / 9.4); return r < 1 && r > .8 && (z < 4 || y < 73) ? [y == 76 || y == 72 && z > 3 ? Y : M[2], 2] : undefined; }); return g; }, arms: pad, legs: (x, y) => y > 24 && y < 27 ? [Y, 2] : undefined, head: h, more: [held(1, p.move(4, 3, 0)), cape(C, M, Y, { low: 8, wide: 18 }), ...skirts(M, C, Y, { len: 25, flare: 7, open: 3, folds: 0, deco: (a, y) => y % 5 == 0 ? M[0] : undefined })] });
}
function roj() {
  const Y = ramp('#f2b824'), K = ['#14101a', '#1e1822', '#2a222e', '#3a303c'], GL = '#ffdc5a', WG = ['#f8e8b0', '#e8c868'];
  const h = face(K, K[0]);
  h.fill(-11, 72, -11, 10, 94, 10, (x, y, z) => { const X = A(x), r = hyp(X / 10.4, (y - 83) / 10.6, (z + .5) / 10); if (r > 1) return; return y > 88 || z < -3 ? (y % 6 < 3 ? Y[2] : K[1]) : K[X < 1 ? 2 : 1]; });
  for (const s of [-1, 1]) { h.fill(-12, 78, 2, 11, 90, 11, (x, y, z) => { const X = (x + .5) * s, r = hyp((X - 7) / 4.4, (y - 84 - (X - 7) * .5) / 6, (z - 6) / 5); return r < 1 ? r > .85 ? K[0] : [(x + y + z) % 3 ? GL : '#fff6c8', 1] : undefined; }); h.line([[s * 3, 92, 6], [s * 6, 102, 9], [s * 12, 107, 15], [s * 15, 105, 19]], K[2], 0, 0); h.line([[s * 3 + 1, 92, 6], [s * 6 + 1, 102, 9], [s * 12 + 1, 107, 15]], K[3]); ball(h, s * 15, 105, 20, 1.8, () => [GL, 1]); h.line([[s * 3, 75, 9], [s * 5, 72, 12], [s * 2, 70, 14]], K[3], 0, 0); }
  // Bruško s pruhmi a žihadlom, krídla.
  const b = new G(); for (let i = 0; i < 40; i++) { const u = i / 39, r = Math.sin(Math.min(1, u * 1.15 + .12) * Math.PI) * 9.4 + .6, cy = 46 - i * .72, cz = -9 - Math.sin(u * 2.4) * 17 + (u > .8 ? (u - .8) * 14 : 0); ball(b, 0, cy, cz, Math.max(.8, r * .9), () => (i % 9 < 5 ? Y[i % 9 == 0 ? 3 : 2] : K[1])); } b.line([[0, 18, -21], [0, 9, -14]], '#f0e8d0', 2);
  const wing = s => { const g = new G(); for (const [L, H, a, y0] of [[46, 11, .62, 66], [32, 9, -.12, 60]]) for (let i = 0; i < L; i++) for (let j = -H; j <= H; j++) { const u = i / L, w = Math.sin(Math.pow(u, .7) * Math.PI) * H; if (Math.abs(j) > w) continue; const X = i * Math.cos(a) - j * Math.sin(a), y = y0 + i * Math.sin(a) + j * Math.cos(a), e = Math.abs(j) > w - 1.3, v = Math.abs(j - w * .35) < .6 || Math.abs(j + w * .4) < .6 || i % 11 == 0; g.set(s * (4 + X), y, -11 - i * .22, e || v ? WG[1] : i > L * .6 ? '#a87a2c' : '#7a5420', e || v && i % 11 ? 1 : 0); } return part(s < 0 ? 'ribbon_r' : 'ribbon_l', s < 0 ? 'ribbon_r' : 'ribbon_l', [s * 4, 66, -9], g); };
  const p = new G(); p.fill(-1, -34, -1, 1, 30, 1, (x, y, z) => Math.abs(x) + Math.abs(z) < 2 ? y % 10 < 5 ? K[2] : Y[1] : undefined); for (let i = 0; i < 18; i++) { const r = 3 - i / 6; p.fill(-3, 30 + i, -3, 3, 30 + i, 3, (x, y, z) => hyp(x, z) < r ? [i < 3 ? Y[2] : GL, i < 3 ? 2 : 1] : undefined); }
  return figure({ C: K, trim: Y[2], H: K, B: K, chest: { paint: (x, y) => { const v = (y + A(x) * .45) % 8; return v < 4 && y < 57 ? Y[v < 1 ? 1 : 2] : undefined; } }, body: g => { g.add(b); g.fill(-14, 63, -12, 13, 75, 12, (x, y, z) => { const r = hyp((x + .5) / 13, (z + .5) / 10.6); return r < 1 && r > .6 && y < 74 - r * 4 && y > 64 + hsh(x, 1, z) * 4 ? Y[Math.floor(hsh(x, y, z) * 3) + 1] : undefined; }); return g; }, arms: (g, s) => { g.fill(-9, 66, -9, 8, 76, 8, (x, y, z) => hyp((x + .5 - s) / 8, (y - 66) / 9, (z + .5) / 8) < 1 && hyp(x + .5 - s, y - 66, z + .5) > 6 ? y % 4 < 2 ? Y[2] : K[1] : undefined); g.line([[s * 5, 50, -3], [s * 9, 56, -6]], Y[3], 0, 0); }, legs: (x, y) => y % 9 < 3 ? Y[1] : undefined, head: h, more: [wing(-1), wing(1), held(-1, p, 7)] });
}
function burkar() {
  const C = ramp('#2a4a7a'), I = ramp('#bfe4ff'), GL = '#e8f8ff', Y = '#9fd4ff', SK = SKIN('#a8d0e8');
  const h = face(SK, C[0]);
  // Vlasy z ľadu vyčesané nahor.
  for (let i = 0; i < 26; i++) { const a = i * 2.399, r = 2 + (i / 26) * 7.6, x = Math.cos(a) * r, z = Math.sin(a) * r - 1.5, L = 20 - r * 1.1 + hsh(i, 1, 2) * 6; if (z > 5.5) continue; h.line([[x, 86, z], [x * 1.25, 91, z * 1.2 - 1], [x * 1.5, 88 + L, z * 1.6 - 6]], I[i % 3 + 1], 0, i % 4 == 0 ? 1 : 0); h.set(x * 1.5, 88 + L, z * 1.6 - 6, GL, 1); } h.fill(-10, 82, -10, 9, 93, 6, (x, y, z) => { const r = hyp((x + .5) / 10, (y - 84) / 9.6, (z + 1.5) / 9.4); return r < 1 && (y > 89 || z < -4 || A(x) > 8.6 && z < 2) ? I[(x + z & 3) ? 1 : 2] : undefined; }); h.fill(-5, 66, 8, 4, 77, 10, (x, y, z) => A(x) < 1 + (y - 66) * .34 && z < 9 + (y > 72) ? I[(x + y) % 3 ? 2 : 3] : undefined);
  // Mrak na pleciach a kruh blesku.
  const b = new G(); for (const [x, y, z, r] of [[-15, 74, -4, 7], [-9, 78, -9, 7], [0, 79, -13, 8], [9, 78, -9, 7], [15, 74, -4, 7], [-19, 71, 2, 5], [19, 71, 2, 5]]) ball(b, x, y, z, r, (d, a, yy) => ['#5a6a80', '#74869c', '#94a6ba', '#c4d2e0'][Math.min(3, Math.max(0, Math.floor((yy - y + r) / r * 2)))], .75);
  const bolt = (g, pts) => { g.line(pts, GL, 1, 0); for (const [a, b] of [[1, 0], [0, 1], [1, 1]]) g.line(pts.map(([x, y, z]) => [x + a, y + b, z]), Y, 1); };
  const m = new G(); for (let i = 0; i < 7; i++) { const a = Math.PI * i / 6, c = Math.cos(a), s = Math.sin(a) * .95 + .12, q = r => [Math.round(c * r), Math.round(78 + s * r), -16]; bolt(m, [q(22), [q(27)[0] + 3, q(27)[1] - 2, -16], [q(29)[0] - 2, q(29)[1] + 2, -16], q(i & 1 ? 35 : 42)]); }
  disc(m, 0, 80, -16, 24, d => d > 21.6 ? [d > 23 ? Y : GL, 1] : undefined); const p = new G(); p.line([[0, -30, 0], [0, 26, 0]], C[3], 2, 0); p.line([[1, -30, 0], [1, 26, 0]], C[1], 2); for (const y of [-30, -8, 8, 25]) p.fill(-1, y, -1, 2, y + 1, 1, () => [I[2], 2]); bolt(p, [[0, 27, 0], [5, 33, 0], [0, 36, 0], [4, 43, 0], [0, 48, 0]]); bolt(p, [[0, 27, 0], [-5, 31, 0], [-4, 38, 0]]);
  return figure({ C, trim: I[2], H: I, chest: { paint: (x, y) => { const X = A(x); return X < 2 + (y - 40) * .1 ? I[y % 6 == 0 ? 0 : 2] : X < 3.2 + (y - 40) * .1 ? [Y, 2] : undefined; } }, body: g => g.add(b), head: h, more: [part('halo', 'halo', [0, 78, -14], m), held(-1, p, 7), cape(C, I, I[2], { low: 5, wide: 24, tatter: 8, pat: (x, y) => Math.abs(Math.sin(y * .22) * 5 - (((x + 100) % 16) - 8)) < .55 && y < 56 ? [Y, 1] : undefined }), ...skirts(C, I, I[2], { len: 10, flare: 8, open: 4 })] });
}
function zvonar() {
  const C = ramp('#1f7070'), Y = ['#6a4a1a', '#9a7028', '#c89a3c', '#f0cc6c'], GL = '#9affec';
  // Hlava je zvon: vidno len oči v štrbine pod okrajom.
  const h = face(ramp('#16282a'), INK); h.fill(-20, 76, -20, 19, 106, 19, (x, y, z) => { const r = hyp(x + .5, z + .5), v = (y - 84) / 20, w = v < .1 ? 16.5 - (y - 84) * .7 : 14 - Math.pow(Math.max(0, v), 2.2) * 7; if (y < 84 || y > 103 || r > w || r < w - 2.4 && y < 101) return; const n = Math.floor((Math.atan2(z + .5, x + .5) + 3.2) * 2.55); return y == 84 || y == 88 || y == 99 ? [Y[3], 2] : y > 90 && y < 97 && n % 2 && Math.abs(y - 93.5) + Math.abs(((Math.atan2(z + .5, x + .5) + 3.2) * 2.55 % 1) - .5) * 7 < 3 ? [GL, 1] : [Y[y < 87 ? 1 : 2], 2]; }); for (let a = 0; a < 6.28; a += .1) for (let k = 0; k < 6.28; k += .5) h.set(Math.cos(a) * 4 , 107 + Math.sin(a) * 4 , Math.cos(k), Y[2], 2);
  // Reťaz zvončekov cez hruď, rukávy a rúcho v tvare zvona.
  const b = new G(); for (const s of [-1, 1]) for (let i = 0; i < 9; i++) { const x = s * (13 - i * 1.5), y = 70 - i * 2.4, z = 10; b.set(x, y, z, Y[3], 2); if (i % 3 == 1) ball(b, x, y - 3, z + 1, 2.6, (d, a, yy) => [yy < y - 4 ? Y[3] : Y[2], 2]); }
  const m = new G(); for (let k = 0; k < 2; k++) for (let a = 0; a < 6.28; a += .02) { const R = 25 + k * 7, x = Math.cos(a) * R, z = Math.sin(a) * R * .8, y = 60 - k * 16 + Math.sin(a * 2 + k) * 4; if (Math.floor(a * 6) % 5 == 4) continue; m.set(x, y, z, GL, 1); m.set(x, y + 1, z, '#4ac0b4'); }
  const bell = (g, y0, R) => { g.fill(-R - 3, y0 - R * 2, -R - 3, R + 3, y0, R + 3, (x, y, z) => { const v = (y0 - y) / (R * 2), w = R * (.45 + v * .35 + (v > .8 ? (v - .8) * 2.2 : 0)), r = hyp(x, z); return r < w && (r > w - 1.6 || v < .12) ? [v > .86 || Math.abs(v - .3) < .05 ? Y[3] : Y[2], 2] : undefined; }); g.line([[0, y0 - 3, 0], [0, y0 - R * 2 - 2, 0]], Y[0]); ball(g, 0, y0 - R * 2 - 2, 0, 2.2, () => [GL, 1]); };
  const p = new G(); p.fill(-1, -4, -1, 1, 6, 1, () => ['#5a3a1a']); bell(p, -4, 5);
  return figure({ C, trim: Y[2], H: ramp('#2a4a4a'), arm: { wide: 1.6 }, chest: { paint: (x, y) => A(x) < 2 ? Y[y % 4 == 0 ? 1 : 2] : y % 11 == 0 ? C[3] : undefined }, body: g => g.add(b), head: h, more: [part('halo', 'halo', [0, 60, 0], m), held(-1, p), ...skirts(C, Y, Y[2], { len: 2, flare: 18, open: 0, folds: 0, deco: (a, y) => y == 9 || y == 24 ? Y[3] : y > 9 && y < 24 && Math.abs(y - 16.5) + Math.abs(((a * 3.8 + 40) % 1) - .5) * 14 < 5.4 ? Y[2] : undefined })] });
}
function priechodnik() {
  const C = ramp('#23235a'), S = '#cfc4ff', GL = '#8f7aff', Y = '#c8b8f0', star = (x, y) => { const v = hsh(x, y, 5); return v > .988 ? ['#ffffff', 1] : v > .97 ? [GL, 1] : undefined; };
  const h = hood(C, Y, { eye: '#e6dcff' }); h.fill(-3, 96, -2, 2, 97, 9, (x, y, z) => z > 4 ? [Y, 2] : undefined); disc(h, 0, 92, 11, 3, d => d > 1.8 ? [Y, 2] : [GL, 1]);
  // Brána na chrbte: kruh s runami a vírom vnútri.
  const m = new G(); for (const z of [-17, -16, -15]) disc(m, 0, 66, z, 34, (d, a, x, y) => { const n = (a + 6.2832) * 16 / 6.2832; if (d > 29) return z == -16 || d > 31 && d < 33 ? [d > 33 || d < 30 ? '#6a5a9a' : n % 2 < .5 && z == -15 ? '#ffffff' : '#4a3f78', n % 2 < .5 && z == -15 ? 1 : 2] : undefined; if (z != -17) return; const v = Math.sin(a * 3 + d * .42); return v > .55 ? [d < 10 ? '#ffffff' : S, 1] : v > .1 ? [GL, 1] : v > -.35 ? ['#4a36b0', 1] : d < 27 ? '#17123a' : undefined; }); for (let i = 0; i < 8; i++) { const a = i * Math.PI / 4; ball(m, Math.cos(a) * 34, 66 + Math.sin(a) * 34, -16, 2.6, d => d > .7 ? [Y, 2] : [GL, 1]); }
  // Palica – kľúč: krúžok hore, zuby dole.
  const p = new G(); p.fill(-1, -34, -1, 1, 26, 1, (x, y, z) => Math.abs(x) + Math.abs(z) < 2 ? [y % 12 == 0 ? Y : '#6a5a9a', 2] : undefined); for (const z of [-1, 0, 1]) { disc(p, 0, 35, z, 9.6, (d, a) => d > 7 ? [Y, 2] : d < 3 && z == 0 ? [GL, 1] : Math.abs(Math.sin(a * 2)) < .16 && d > 2 ? ['#6a5a9a', 2] : undefined); p.fill(1, -34, z, 9, -20, z, (x, y) => y > -24 || y < -30 && x < 8 || x < 3 || x > 6 && y > -28 && y < -22 ? [Y, 2] : undefined); }
  return figure({ C, trim: Y, H: ramp('#4a3f78'), arm: { wide: .8 }, chest: { paint: (x, y) => A(x) < 1 ? [Y, 2] : star(x, y) }, body: same, head: h, more: [part('halo', 'halo', [0, 66, -14], m), held(-1, p, 7), ...skirts(C, ramp('#3a2a7a'), Y, { len: 3, flare: 9, open: 3, deco: (a, y) => star(Math.floor(a * 12), y) }), cape(C, ramp('#3a2a7a'), Y, { low: 3, wide: 16, pat: star })] });
}
export const agent_herold = herold, agent_kadidlar = kadidlar, agent_prach = prach, agent_nakaza = nakaza, agent_fatamorgana = fatamorgana, agent_kolos = kolos, agent_lovec = lovec, agent_strazca = strazca, agent_roj = roj, agent_burkar = burkar, agent_zvonar = zvonar, agent_priechodnik = priechodnik;
export const GLOW = { agent_herold: '#ffcf6a', agent_kadidlar: '#ff9ac8', agent_prach: '#ffe9b0', agent_nakaza: '#a8f05a', agent_fatamorgana: '#ffc86a', agent_kolos: '#a55fff', agent_lovec: '#ffb84a', agent_strazca: '#a8dcff', agent_roj: '#ffdc5a', agent_burkar: '#bfe8ff', agent_zvonar: '#7af0dc', agent_priechodnik: '#8f7aff' };
