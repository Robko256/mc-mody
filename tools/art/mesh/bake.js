// Beží v prehliadači: plochy telies -> ostrovy s vlastným kusom textúry a zapečeným tieňom, skryté plochy vypadnú.
// Spoločné pre ľudí kultu (tools/art/religion/mesh.cjs) a ľudí mesta (tools/art/ludia/ludia.cjs).
// face = { p: [{ p, s, t }], N, bone, stiff, c(s, t), lit, mesh, slot }; dens = vlastná hustota plochy (nepovinná); tris = vrcholy všetkého, čo vrhá tieň; DENS = body textúry na jednotku.
function bake(T, faces, tris, DENS) {
  const V = (x, y, z) => new T.Vector3(x, y, z);
  // 2. strom na lúče (tiene v kútoch a skryté plochy)
  const nT = tris.length / 3, B = new Float32Array(nT * 6), idx = Array.from({ length: nT }, (_, i) => i);
  for (let i = 0; i < nT; i++) for (let a = 0; a < 3; a++) { const k = 'xyz'[a], q = [tris[i * 3][k], tris[i * 3 + 1][k], tris[i * 3 + 2][k]]; B[i * 6 + a] = Math.min(...q); B[i * 6 + 3 + a] = Math.max(...q); }
  const node = L => { const b = [1e9, 1e9, 1e9, -1e9, -1e9, -1e9]; for (const i of L) for (let a = 0; a < 3; a++) { b[a] = Math.min(b[a], B[i * 6 + a]); b[a + 3] = Math.max(b[a + 3], B[i * 6 + 3 + a]); } if (L.length <= 6) return { b, L }; let ax = 0; for (let a = 1; a < 3; a++) if (b[a + 3] - b[a] > b[ax + 3] - b[ax]) ax = a; L.sort((i, j) => B[i * 6 + ax] + B[i * 6 + 3 + ax] - B[j * 6 + ax] - B[j * 6 + 3 + ax]); const h = L.length >> 1; return { b, l: node(L.slice(0, h)), r: node(L.slice(h)) }; };
  const root = node(idx), TR = tris.map(v => [v.x, v.y, v.z]);
  const ray = (o, d) => { // najbližší zásah, 1e9 = nič
    let best = 1e9; const st = [root], inv = d.map(x => 1 / (Math.abs(x) < 1e-9 ? 1e-9 : x));
    while (st.length) { const n = st.pop(); let a = 0, z = best; for (let k = 0; k < 3; k++) { let x = (n.b[k] - 1e-4 - o[k]) * inv[k], y = (n.b[k + 3] + 1e-4 - o[k]) * inv[k]; if (x > y) [x, y] = [y, x]; if (x > a) a = x; if (y < z) z = y; } if (a > z) continue; if (n.l) { st.push(n.l, n.r); continue; }
      for (const i of n.L) { const A = TR[i * 3], Q = TR[i * 3 + 1], R = TR[i * 3 + 2], e0 = Q[0] - A[0], e1 = Q[1] - A[1], e2 = Q[2] - A[2], f0 = R[0] - A[0], f1 = R[1] - A[1], f2 = R[2] - A[2], p0 = d[1] * f2 - d[2] * f1, p1 = d[2] * f0 - d[0] * f2, p2 = d[0] * f1 - d[1] * f0, det = e0 * p0 + e1 * p1 + e2 * p2; if (Math.abs(det) < 1e-10) continue; const iv = 1 / det, t0 = o[0] - A[0], t1 = o[1] - A[1], t2 = o[2] - A[2], u = (t0 * p0 + t1 * p1 + t2 * p2) * iv; if (u < 0 || u > 1) continue; const q0 = t1 * e2 - t2 * e1, q1 = t2 * e0 - t0 * e2, q2 = t0 * e1 - t1 * e0, v = (d[0] * q0 + d[1] * q1 + d[2] * q2) * iv; if (v < 0 || u + v > 1) continue; const t = (f0 * q0 + f1 * q1 + f2 * q2) * iv; if (t > 1e-3 && t < best) best = t; } }
    return best; };
  const DIR = Array.from({ length: 18 }, (_, i) => { const r = Math.sqrt((i + .5) / 18), a = i * 2.39996; return [r * Math.cos(a), r * Math.sin(a), Math.sqrt(1 - r * r)]; });
  // 3. ostrovy: plochy jedného telesa v jednej rovine majú spoločné miesto v textúre
  const isles = new Map(), Y = V(0, 1, 0);
  for (const f of faces) { const d = f.N.dot(f.p[0].p), key = [f.mesh, ...f.N.toArray().map(x => x.toFixed(2)), d.toFixed(1)].join(); if (!isles.has(key)) { const t = Math.abs(f.N.y) > .97 ? V(1, 0, 0) : V(0, 0, 0).crossVectors(Y, f.N).normalize(), b = V(0, 0, 0).crossVectors(f.N, t); isles.set(key, { f: [], t, b, N: f.N, c: f.c, lit: f.lit, slot: f.slot }); } isles.get(key).f.push(f); }
  const kept = [];
  for (const s of isles.values()) {
    for (const f of s.f) for (const v of f.p) { v.a = v.p.dot(s.t) * (f.dens || DENS); v.b = v.p.dot(s.b) * (f.dens || DENS); }
    const all = s.f.flatMap(f => f.p), a0 = Math.min(...all.map(v => v.a)), b0 = Math.min(...all.map(v => v.b)), w = Math.max(1, Math.ceil(Math.max(...all.map(v => v.a)) - a0 - .02)), h = Math.max(1, Math.ceil(Math.max(...all.map(v => v.b)) - b0 - .02)), px = new Uint8ClampedArray(w * h * 4); let open = 0;
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const A = a0 + x + .5, C = b0 + y + .5; let hit = null, near = 1e9;
      for (const f of s.f) { let out = -1e9; const n = f.p.length; for (let k = 0; k < n; k++) { const p = f.p[k], q = f.p[(k + 1) % n], L = Math.hypot(q.a - p.a, q.b - p.b); if (L < 1e-6) continue; out = Math.max(out, -((q.a - p.a) * (C - p.b) - (q.b - p.b) * (A - p.a)) / L); } if (out < near) { near = out; hit = f; } }
      if (near > .75) continue;
      // poloha v ploche: barycentricky z jej trojuholníkov
      let best = null, bw = -1e9; for (let k = 1; k + 1 < hit.p.length; k++) { const p = hit.p[0], q = hit.p[k], r = hit.p[k + 1], D = (q.a - p.a) * (r.b - p.b) - (r.a - p.a) * (q.b - p.b); if (Math.abs(D) < 1e-9) continue; const u = ((A - p.a) * (r.b - p.b) - (r.a - p.a) * (C - p.b)) / D, v = ((q.a - p.a) * (C - p.b) - (A - p.a) * (q.b - p.b)) / D, m = Math.min(u, v, 1 - u - v); if (m > bw) { bw = m; best = [p, q, r, u, v]; } }
      if (!best) continue; let [p, q, r, u, v] = best; u = Math.max(0, u); v = Math.max(0, v); if (u + v > 1) { const z = u + v; u /= z; v /= z; } const W = 1 - u - v, mix = k => p[k] * W + q[k] * u + r[k] * v;
      const at = p.p.clone().multiplyScalar(W).addScaledVector(q.p, u).addScaledVector(r.p, v).lerp(p.p.clone().add(q.p).add(r.p).divideScalar(3), .02).addScaledVector(s.N, .03);
      let col = s.c(mix('s'), mix('t')), k = 1, free = 0;
      { let sum = 0; for (const e of DIR) { const d = [0, 1, 2].map(i => { const z = 'xyz'[i]; return s.t[z] * e[0] + s.b[z] * e[1] + s.N[z] * e[2]; }), far = ray([at.x, at.y, at.z], d); if (far > 60) free++; sum += Math.min(1, far / 7); } k = .42 + .58 * Math.pow(sum / DIR.length, .8); }
      if (free) open++;
      if (!s.lit) { if (w > 5 && h > 5) { if (y >= h - 1) k *= 1.16; else if (y == 0) k *= .82; else if (near > -1 && (x == 0 || x == w - 1)) k *= .92; } k *= .86 + .14 * Math.min(1, at.y / 15); } else k = 1;
      const o = (y * w + x) * 4; px[o] = col[0] * k; px[o + 1] = col[1] * k; px[o + 2] = col[2] * k; px[o + 3] = 255;
    }
    if (!open) continue;
    // Prázdne body okraja prevezmú susedov, aby na hrane nepresvital cudzí kus textúry.
    for (let r = 0; r < 3; r++) { const c = px.slice(); for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const o = (y * w + x) * 4; if (c[o + 3]) continue; for (const [i, j] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const X = x + i, Z = y + j; if (X < 0 || Z < 0 || X >= w || Z >= h) continue; const q = (Z * w + X) * 4; if (c[q + 3]) { px.set(c.subarray(q, q + 4), o); break; } } } }
    Object.assign(s, { a0, b0, w, h, px }); kept.push(s);
  }
  return kept;
}
if (typeof module != 'undefined') module.exports = bake;
