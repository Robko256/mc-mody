// Dimenzionista: brána (rozrezaný prstenec), Astroláb a priestorová kotva. Brána 24 kociek na blok, Astroláb 64, kotva 32.
import { G as Base } from './vox.mjs';
class G extends Base {
  box(a, b, c, d, e, f, col, o = 0) { for (let x = a; x <= d; x++) for (let y = b; y <= e; y++) for (let z = c; z <= f; z++) { const v = typeof col == 'function' ? col(x, y, z) : col; if (v !== undefined) this.set(x, y, z, v, o); } return this; }
}
export const P = { g: '#4f86ff', g2: '#d3e4ff' };
const CU = '#93a3c9', CL = '#eef2fc', CD = '#2b48a8', ST = '#3b4156', SD = '#262b3d', SL = '#8f9ab8', NV = '#16224e';
const part = (name, g, pivot = [0, 0, 0]) => ({ name, bone: name, pivot, g });
const deg = (x, y) => (Math.atan2(y, x) * 57.2958 + 360) % 360;
/** Prstenec brány: vnútorný polomer 36 kociek (1,5 bloku), šikmo preseknutý; horná a dolná polovica na seba nesedia. */
export function gate() {
  const up = new G(), low = new G(), studs = new G(), R = 36, W = 8;
  for (let x = -50; x < 50; x++) for (let y = -50; y < 50; y++) {
    const X = x + .5, Y = y + .5, q = Math.hypot(X, Y), a = deg(X, Y), e = q - R;
    // Rez vedie zľava hore doprava dole, medzera svieti.
    const cut = Y + X * .42, g = cut > 0 ? up : low;
    if (e >= 0 && e < W && Math.abs(cut) > 1.6) {
      const seg = Math.floor(a / 15), t = a % 15, joint = t < 1.4;
      for (let z = -4; z < 4; z++) {
        const face = z == -4 || z == 3, deep = Math.abs(z + .5) > 2;
        if (e < 1) { if (Math.abs(z + .5) < 2) g.set(x, y, z, P.g2, 1); else if (!face) g.set(x, y, z, CU, 2); continue; }
        if (joint && deep) continue;
        if (face && (e < 1.8 || e > W - 1.2)) continue;
        // Vyfrézovaný kanál so svetelnými runami, vonku kobalt so striebornou hranou.
        const chan = e > 3 && e < 5.8;
        if (face && chan) { if (seg % 2 && t > 4 && t < 11 && Math.abs(e - 4.4) < .8) g.set(x, y, z, P.g, 1); continue; }
        g.set(x, y, z, Math.abs(cut) < 3 ? CL : chan ? SD : e > W - 1.4 ? SL : e < 3 ? CU : seg % 2 ? CD : ST, 2);
      }
    }
    // Dvanásť zámkov, ktoré sa okolo prstenca otáčajú.
    const s = ((a + 15) % 30) - 15, w = q > R + W + 6 ? 2.6 : q > R + W + 3 ? 4.6 : 3.4;
    if (e >= W + 1 && e < W + 8 && Math.abs(s) < w) for (let z = -3; z < 3; z++) {
      const rim = Math.abs(s) > w - 1.1, f = z == -3 || z == 2;
      if (rim && f) continue;
      studs.set(x, y, z, Math.abs(s) < 1 && e > W + 2.5 && e < W + 6 ? (f ? P.g : NV) : rim ? CL : e > W + 6 ? CL : f ? SL : CU, Math.abs(s) < 1 && f && e > W + 2.5 && e < W + 6 ? 1 : 2);
    }
  }
  // Pätka: dva klinové oblúky, ktoré prstenec držia pri zemi.
  const foot = new G();
  for (const m of [-1, 1]) for (let i = 0; i < 16; i++) { const h = Math.round(13 * (1 - (i / 16) ** 2)), x = m < 0 ? -20 - i : 19 + i; foot.box(x, -42, -5, x, -42 + h, 4, (a, y, z) => y == -42 ? SD : Math.abs(z + .5) > 4 ? (y > -43 + h - 1 ? CL : y < -40 ? SL : undefined) : y > -43 + h ? CL : i % 5 == 0 ? CD : ST, 2); if (i > 2 && i < 12) for (const z of [-5, 4]) foot.set(x, -39, z, P.g, 1); }
  return [part('up', up.move(2, 1, 0)), part('low', low), part('studs', studs), part('foot', foot)];
}
/** Astroláb nekonečna: päť prstencov s malými svetmi, kryštál a os s rúčkou. Stred je vo výške 66 kociek. */
export function astrolabe() {
  const C = [0, 66, 0], out = [], hs = (x, y, z) => { let h = (x * 374761 + y * 668265 + z * 214748) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
  const L = [[42, 5, CU, SD, 36, 8], [35, 4, SL, NV, 24, 6], [28, 4, CL, CD, 30, 5], [21, 3, SL, SD, 18, 4], [14, 3, CU, CD, 12, 3]], worlds = [['#8a4fe0', '#c9a2ff', 3.6], ['#3f8a4a', '#3b6fd0', .6], ['#a03a2c', '#ff9a3a', 2.5], ['#e2e0a6', '#5a4a80', 4.2]];
  L.forEach(([R, w, c1, c2, n, mark], i) => {
    const g = new G();
    for (let x = -R - w - 1; x <= R + w; x++) for (let y = -R - w - 1; y <= R + w; y++) {
      const q = Math.hypot(x + .5, y + .5), e = q - R; if (e < 0 || e >= w) continue;
      const a = deg(x + .5, y + .5), t = a % (360 / n) < 360 / n * .3, ed = e < 1 || e >= w - 1, rune = !ed && (a + 3) % (360 / mark) < 6;
      for (let z = -2; z < 2; z++) { const f = z == -2 || z == 1; if (f && !ed && !t && !rune) continue; g.set(x, y + 66, z, rune ? P.g : ed || f ? c1 : c2, rune ? 1 : 2); }
    }
    // Čapy osi a svet na prstenci.
    for (const s of [-1, 1]) g.box(s * (R + w) - 2, 64, -2, s * (R + w) + 1, 67, 1, CL, 2);
    if (worlds[i]) { const [a, b, t] = worlds[i], X = Math.round(Math.cos(t) * (R + w / 2)), Y = Math.round(Math.sin(t) * (R + w / 2)) + 66; for (let x = -5; x <= 5; x++) for (let y = -5; y <= 5; y++) for (let z = -5; z <= 5; z++) { const q = Math.hypot(x, y, z); if (q < 4.9) g.set(X + x, Y + y, z, hs(x >> 1, y >> 1, z >> 1) > .5 ? a : b); else if (q > 5 && q < 5.8 && y == 0) g.set(X + x, Y + y, z, CL, 2); } }
    if (i == 0) for (let k = 0; k < 8; k++) { const t = (k + .5) / 8 * 6.283, X = Math.round(Math.cos(t) * 49), Y = Math.round(Math.sin(t) * 49) + 66, r = k % 2 ? 2 : 3; g.box(X - r, Y - r, -2, X + r - 1, Y + r - 1, 1, (x, y) => Math.abs(x + .5 - X) + Math.abs(y + .5 - Y) > r + 1 ? undefined : k % 2 ? SL : CL, 2); }
    out.push(part('ring' + i, g, C));
  });
  const c = new G(); for (let y = -11; y < 11; y++) { const q = 5.6 * (1 - Math.abs(y + .5) / 12); for (let x = -6; x < 6; x++) for (let z = -6; z < 6; z++) if (Math.abs(x + .5) + Math.abs(z + .5) <= q) c.set(x, y + 66, z, x + z > 1 ? '#1b3fa8' : x < 0 || y > 5 ? P.g2 : P.g, 1); }
  out.push(part('crystal', c, C));
  const h = new G();
  for (let y = 0; y < 18; y++) { const q = y < 2 ? 1 : y < 5 ? 3 : y < 13 ? 2 : y < 15 ? 4 : 3; h.box(-q, y, -q, q - 1, y, q - 1, y < 5 ? CL : y % 3 == 0 ? SL : y > 12 ? CU : SD, 2); }
  for (let y = 0; y < 14; y++) { const q = Math.max(1, 3 - (y >> 2)); h.box(-q, 113 + y, -q, q - 1, 113 + y, q - 1, y > 10 ? P.g2 : y % 4 ? CL : CD, y > 10 ? 1 : 2); }
  out.push(part('handle', h, C));
  return out;
}
/** Priestorová kotva: oceľový klin pribitý do dlažby, okolo neho prasknutý prstenec, ktorý drží priestor na mieste. */
export function anchor() {
  const b = new G(), r = new G(), IR = '#4a4d58', IH = '#7b8294', ID = '#2a2c35', BR = '#b08434', BH = '#d4a84a';
  b.box(-14, 0, -14, 13, 2, 13, (x, y, z) => { const m = Math.max(Math.abs(x + .5), Math.abs(z + .5)), c = Math.abs(x + .5) + Math.abs(z + .5); return c > 24 ? undefined : m > 12.6 && y == 2 ? undefined : m > 11 ? IH : y == 2 && (Math.abs(x + .5) < 1 || Math.abs(z + .5) < 1) ? ID : '#5c6070'; }, 2);
  for (const [x, z] of [[-10, -6], [9, -6], [-10, 5], [9, 5], [-6, -10], [5, -10], [-6, 9], [5, 9]]) b.box(x - (x < 0 ? 0 : 1), 3, z - (z < 0 ? 0 : 1), x + (x < 0 ? 1 : 0), 3, z + (z < 0 ? 1 : 0), BH, 2);
  b.box(-8, 3, -8, 7, 6, 7, (x, y, z) => { const m = Math.max(Math.abs(x + .5), Math.abs(z + .5)), l = 8 - (y - 3) * .8; return m > l ? undefined : y == 6 ? BR : m > l - 1 ? IH : IR; }, 2);
  for (let y = 7; y < 34; y++) { const q = 2.6 + (y - 7) * .11; b.box(-7, y, -7, 6, y, 6, (x, _, z) => { const m = Math.abs(x + .5) + Math.abs(z + .5) * 1; return m > q * 1.55 || Math.max(Math.abs(x + .5), Math.abs(z + .5)) > q ? undefined : y % 9 == 7 ? BR : m > q * 1.2 ? IH : Math.abs(x + .5) < 1 || Math.abs(z + .5) < 1 ? ID : IR; }, 2); }
  b.box(-8, 34, -8, 7, 39, 7, (x, y, z) => { const m = Math.max(Math.abs(x + .5), Math.abs(z + .5)), c = Math.abs(x + .5) + Math.abs(z + .5); return c > 13 || (m > 6.8 && (y == 34 || y == 39)) ? undefined : y == 36 || y == 37 ? (m > 6.8 && Math.min(Math.abs(x + .5), Math.abs(z + .5)) < 2 ? ID : IR) : y == 39 ? IH : IR; }, 2);
  b.box(-3, 40, -3, 2, 41, 2, BH, 2);
  // Prstenec s tromi prasklinami; svieti tlmene, drží ho klin.
  for (let x = -14; x < 14; x++) for (let z = -14; z < 14; z++) { const q = Math.hypot(x + .5, z + .5), a = deg(x + .5, z + .5) % 120; if (q < 9.6 || q > 13.4 || a < 9 || (a < 13 && (x + z) & 1)) continue; for (let y = 20; y < 24; y++) { const e = q < 10.7 || q > 12.4; if (!e && (y == 20 || y == 23)) { if (a % 24 < 9) r.set(x, y, z, P.g, 1); continue; } r.set(x, y, z, e ? CU : SD, 2); } }
  return [part('body', b), part('ring', r, [0, 22, 0])];
}
