// Drobné kocky (voxely): stavanie tvarov, zapečenie svetla do textúry a spojenie plôch do čo najmenšieho počtu štvoruholníkov.
// Ten istý výstup kreslí náhľad (view.html) aj hra (client/voxel/VoxelMesh).
export const hsh = (x, y, z) => { let h = (x * 374761393 + y * 668265263 + z * 2147483647 + x * z * 1274126177) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
const K = (x, y, z) => (x + 512) + (y + 512) * 1024 + (z + 512) * 1048576;
const rgb = c => [1, 3, 5].map(i => parseInt(c.slice(i, i + 2), 16));
export const mix = (a, b, t) => { const p = rgb(a), q = rgb(b); return '#' + p.map((v, i) => Math.round(v + (q[i] - v) * t).toString(16).padStart(2, '0')).join(''); };
export class G {
  constructor() { this.m = new Map(); }
  /** c = farba alebo null (zmaž); o: 1 = svieti, 2 = kov (výraznejšie hrany), 3 = svieti, ale nefarbí okolie. */
  set(x, y, z, c, o = 0) { x = Math.round(x); y = Math.round(y); z = Math.round(z); if (c === undefined) return this; if (c === null) this.m.delete(K(x, y, z)); else this.m.set(K(x, y, z), { x, y, z, c, o }); return this; }
  has(x, y, z) { return this.m.has(K(x, y, z)); }
  get(x, y, z) { return this.m.get(K(x, y, z)); }
  box(a, b, c, d, e, f, col, o) { for (let x = a; x <= d; x++) for (let y = b; y <= e; y++) for (let z = c; z <= f; z++) this.set(x, y, z, typeof col == 'function' ? col(x, y, z) : col, o); return this; }
  /** Vyplní oblasť podľa predpisu: fn vráti farbu, [farbu, druh] alebo undefined. */
  fill(a, b, c, d, e, f, fn) { for (let x = a; x <= d; x++) for (let y = b; y <= e; y++) for (let z = c; z <= f; z++) { const v = typeof fn == "function" ? fn(x, y, z) : fn; if (v !== undefined) Array.isArray(v) ? this.set(x, y, z, v[0], v[1]) : this.set(x, y, z, v); } return this; }
  line(pts, col, o, r = 0) { for (let i = 0; i < pts.length - 1; i++) { const a = pts[i], b = pts[i + 1], n = Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1], b[2] - a[2]) * 2) || 1; for (let k = 0; k <= n; k++) { const u = k / n, p = a.map((v, j) => Math.round(v + (b[j] - v) * u)); r ? this.box(p[0] - r, p[1] - r, p[2] - r, p[0] + r, p[1] + r, p[2] + r, col, o) : this.set(...p, typeof col == "function" ? col(...p) : col, o); } } return this; }
  move(dx, dy, dz) { const n = new G(); for (const v of this.m.values()) n.set(v.x + dx, v.y + dy, v.z + dz, v.c, v.o); return n; }
  mirror() { const n = new G(); for (const v of this.m.values()) n.set(-1 - v.x, v.y, v.z, v.c, v.o); return n; }
  add(g) { for (const v of g.m.values()) this.set(v.x, v.y, v.z, v.c, v.o); return this; }
}
const D = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
/** Zapečie časť: vráti štvoruholníky {f, u0,v0,w,h, d} a farby plôch. glow = farba svetla od svietiacich kociek. */
export function bake(g, { glow = '#a35cff', range = 9, power = .85, keep = false } = {}) {
  const m = g.m, L = new Map(), solid = (x, y, z) => m.has(K(x, y, z)) ? 1 : 0;
  let front = [...m.values()].filter(v => v.o == 1).map(v => [v.x, v.y, v.z]);
  for (let l = range; l > 0 && front.length; l--) { const n = []; for (const [x, y, z] of front) for (const d of D) { const a = x + d[0], b = y + d[1], c = z + d[2], k = K(a, b, c); if (m.has(k) || (L.get(k) ?? 0) >= l) continue; L.set(k, l); n.push([a, b, c]); } front = n; }
  const G3 = rgb(glow), quads = [];
  for (let f = 0; f < 6; f++) {
    const d = D[f], ax = f >> 1, ua = ax == 0 ? 2 : 0, va = ax == 1 ? 2 : 1, planes = new Map();
    for (const v of m.values()) {
      const p = [v.x, v.y, v.z]; if (solid(p[0] + d[0], p[1] + d[1], p[2] + d[2])) continue;
      const q = p.map((c, i) => c + d[i]), e = (du, dv) => { const r = [...q]; r[ua] += du; r[va] += dv; return r; }, flat = (du, dv) => { const r = [...p]; r[ua] += du; r[va] += dv; return r; };
      let col = rgb(v.c), glowing = v.o == 1 || v.o == 3;
      if (!glowing) {
        // Zatienenie kútov zo ôsmich susedov pred plochou, svetlá hrana tam, kde sa povrch láme von.
        let ao = 0; for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) if (a || b) ao += solid(...e(a, b)) * (a && b ? .6 : 1);
        let edge = 0; for (const [a, b] of [[0, 1], [1, 0], [-1, 0], [0, -1]]) if (!solid(...flat(a, b)) && !solid(...e(a, b))) edge += b == 1 ? 1.2 : b == -1 ? -.35 : .55;
        const shade = [.9, .9, 1.16, .62, 1, .94][f] * (1 - Math.min(.55, ao * .1)) * (1 + Math.min(1.6, edge) * (v.o == 2 ? .22 : .17)) * (.95 + hsh(v.x, v.y, v.z) * .1);
        const l = Math.pow((L.get(K(...q)) ?? 0) / range, 1.7) * power;
        col = col.map((c, i) => c * shade + G3[i] * l * (.35 + c / 255));
        const over = keep ? Math.max(1, Math.max(...col) / 255) : 1; // keep: presvetlená farba si drží odtieň (zlatá neprejde do zelenej)
        col = col.map(c => Math.min(255, c / over));
      }
      const pk = p[ax]; let pl = planes.get(pk); if (!pl) planes.set(pk, pl = new Map()); pl.set(p[ua] + ',' + p[va], { u: p[ua], v: p[va], col, glowing });
    }
    for (const [w, cells] of planes) {
      const left = new Map([...cells.entries()].sort((a, b) => a[1].v - b[1].v || a[1].u - b[1].u));
      while (left.size) {
        const c = left.values().next().value, has = (u, v) => left.has(u + ',' + v); let W = 1, H = 1;
        while (has(c.u + W, c.v)) W++;
        grow: while (true) { for (let i = 0; i < W; i++) if (!has(c.u + i, c.v + H)) break grow; H++; }
        const px = []; for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) { const k = (c.u + i) + ',' + (c.v + j); px.push(left.get(k)); left.delete(k); }
        quads.push({ f, w, u: c.u, v: c.v, W, H, px });
      }
    }
  }
  return quads;
}
/** Poskladá textúru všetkých častí (police podľa výšky) a vráti geometriu pre hru. */
export function atlas(parts, size) {
  const all = parts.flatMap(p => p.quads.map(q => q)); all.sort((a, b) => b.H - a.H || b.W - a.W);
  let x = 0, y = 0, row = 0; for (const q of all) { if (x + q.W > size) { x = 0; y += row; row = 0; } if (!row) row = q.H; q.tx = x; q.ty = y; x += q.W; }
  const h = y + row; let H = 16; while (H < h) H *= 2;
  const base = new Uint8Array(size * H * 4), glow = new Uint8Array(size * H * 4);
  for (const q of all) for (let j = 0; j < q.H; j++) for (let i = 0; i < q.W; i++) { const c = q.px[j * q.W + i], o = ((q.ty + j) * size + q.tx + i) * 4; for (const t of c.glowing ? [base, glow] : [base]) { c.col.forEach((v, k) => t[o + k] = v); t[o + 3] = 255; } }
  return { w: size, h: H, base, glow, count: all.length };
}
