// Ľudia kultu ako hladké modely s kĺbmi (GeckoLib, elite/client/mesh): telesá konceptu art/religion/koncept/postavy.html sa neštiepia na kocky,
// berú sa priamo ich plochy. Každá plocha dostane vlastné miesto v textúre so zapečeným tieňom, skryté plochy vypadnú.
// THREE_DIR=<priečinok s node_modules/three@0.170.0> node mesh.cjs <výstup> [mená]; potom mesh.py
const { chromium } = require('playwright'), fs = require('fs'), http = require('http'), path = require('path');
const { html, PEOPLE, HELD, themeOf, HANDS } = require('./concept.cjs');
const out = process.argv[2] || 'out', three = process.env.THREE_DIR || '/tmp/rel';
const srv = http.createServer((q, r) => { const p = q.url.split('?')[0]; if (p == '/') { r.writeHead(200, { 'content-type': 'text/html' }); return r.end(html); } fs.readFile(path.join(three, p), (e, d) => { r.writeHead(e ? 404 : 200, { 'content-type': 'text/javascript' }); r.end(d); }); });

/** Beží v prehliadači: postava konceptu -> kosti s plochami a textúra. */
function build([fn, big, held, hold]) {
  const { T, RK } = window.K, g = new T.Group(), DENS = 2, V = (x, y, z) => new T.Vector3(x, y, z);
  RK[fn](g, big); g.updateMatrixWorld(true);
  held = held && eval(held);
  // Kĺby rúk, ako ich nakreslil koncept.
  const J = {}; g.traverse(o => { if (o.userData.J) for (const [s, [E, W]] of Object.entries(o.userData.J)) J[s] = [o.localToWorld(V(s * 6.7, 28, 0)), o.localToWorld(E.clone()), o.localToWorld(W.clone())]; });
  const both = hold == 'both' || hold != 'free' && J[1] && J[-1] && J[1][2].distanceTo(J[-1][2]) < 11.5;
  // 1. mnohouholníky
  const faces = [], pix = new Map(), tris = [];
  const color = m => { if (!m.map) { const c = m.color; const s = new T.Color(c.r, c.g, c.b).getHex(T.SRGBColorSpace); return () => [s >> 16, s >> 8 & 255, s & 255]; } if (!pix.has(m)) { const c = m.map.image; pix.set(m, [c.getContext('2d').getImageData(0, 0, c.width, c.height).data, c.width, c.height]); } const [d, w, h] = pix.get(m); return (s, t) => { const x = Math.floor((s - Math.floor(s)) * w) % w, y = Math.floor((1 - (t - Math.floor(t))) * h) % h, o = (y * w + x) * 4; return [d[o], d[o + 1], d[o + 2]]; }; };
  let loose = 0;
  g.traverse(o => {
    if (!o.isMesh) return;
    let bone = ''; for (let a = o; a; a = a.parent) if (a.userData.b) { bone = a.userData.b; break; }
    const box = new T.Box3().setFromObject(o), mid = box.getCenter(V(0, 0, 0));
    if (!bone) {
      const h = held && held(mid.x, mid.y, mid.z);
      if (h) bone = (both ? 'arm' : 'hand') + h.slice(3);
      else if (both && mid.z > 8.2 && mid.y > 11 && mid.y < 37) bone = 'arm_r';
      else bone = 'body';
      if (bone == 'body') loose++;
    }
    const stiff = bone == 'body' && mid.z < -5.2 && box.max.y > 24;
    const m = o.material, c = color(m), lit = m.isMeshBasicMaterial || m.emissiveIntensity > .5 && m.emissive.getHex() > 0;
    const P = o.geometry.attributes.position, U = o.geometry.attributes.uv, I = o.geometry.index, n = I ? I.count : P.count, flip = o.matrixWorld.determinant() < 0, own = [];
    for (let i = 0; i < n; i += 3) {
      const t = [0, 1, 2].map(k => { const j = I ? I.getX(i + k) : i + k; return { p: new T.Vector3().fromBufferAttribute(P, j).applyMatrix4(o.matrixWorld), s: U ? U.getX(j) : 0, t: U ? U.getY(j) : 0 }; }); if (flip) t.reverse();
      const N = V(0, 0, 0).crossVectors(t[1].p.clone().sub(t[0].p), t[2].p.clone().sub(t[0].p)), area = N.length(); if (area < 1e-5) continue; N.normalize(); tris.push(t[0].p, t[1].p, t[2].p);
      // Dva trojuholníky tej istej steny sú jeden štvoruholník.
      const last = own[own.length - 1];
      if (last && last.p.length == 3 && last.N.dot(N) > .9999) {
        const eq = (a, b) => a.p.distanceToSquared(b.p) < 1e-6; let done = 0;
        for (let a = 0; a < 3 && !done; a++) for (let b = 0; b < 3 && !done; b++) if (eq(last.p[a], t[(b + 1) % 3]) && eq(last.p[(a + 1) % 3], t[b])) { const q = [last.p[a], t[(b + 2) % 3], last.p[(a + 1) % 3], last.p[(a + 2) % 3]]; let ok = 1; for (let k = 0; k < 4; k++) if (V(0, 0, 0).crossVectors(q[(k + 1) % 4].p.clone().sub(q[k].p), q[(k + 2) % 4].p.clone().sub(q[(k + 1) % 4].p)).dot(N) < -1e-6) ok = 0; if (ok) { last.p = q; done = 1; } }
        if (done) continue;
      }
      own.push({ p: t, N, bone, stiff, c, lit, mesh: o.id });
    }
    faces.push(...own);
  });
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
  for (const f of faces) { const d = f.N.dot(f.p[0].p), key = [f.mesh, ...f.N.toArray().map(x => x.toFixed(2)), d.toFixed(1)].join(); if (!isles.has(key)) { const t = Math.abs(f.N.y) > .97 ? V(1, 0, 0) : V(0, 0, 0).crossVectors(Y, f.N).normalize(), b = V(0, 0, 0).crossVectors(f.N, t); isles.set(key, { f: [], t, b, N: f.N, c: f.c, lit: f.lit }); } isles.get(key).f.push(f); }
  const kept = [];
  for (const s of isles.values()) {
    for (const f of s.f) for (const v of f.p) { v.a = v.p.dot(s.t) * DENS; v.b = v.p.dot(s.b) * DENS; }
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
  // 4. uloženie do textúry po poličkách
  kept.sort((a, b) => b.h - a.h || b.w - a.w); let area = 0; for (const s of kept) area += (s.w + 2) * (s.h + 2);
  let W = 64; while (W * W < area * 1.1) W *= 2; let H = 0;
  for (;;) { let x = 0, y = 0, row = 0; for (const s of kept) { if (x + s.w + 2 > W) { x = 0; y += row; row = 0; } s.x = x + 1; s.y = y + 1; x += s.w + 2; row = Math.max(row, s.h + 2); } H = y + row; break; }
  H = Math.ceil(H / 16) * 16;
  const base = new Uint8ClampedArray(W * H * 4), glow = new Uint8ClampedArray(W * H * 4);
  for (const s of kept) for (let y = -1; y <= s.h; y++) for (let x = -1; x <= s.w; x++) { const X = Math.min(s.w - 1, Math.max(0, x)), Z = Math.min(s.h - 1, Math.max(0, y)), q = (Z * s.w + X) * 4, o = ((s.y + s.h - 1 - y) * W + s.x + x) * 4; if (!s.px[q + 3]) continue; base.set(s.px.subarray(q, q + 4), o); if (s.lit) glow.set(s.px.subarray(q, q + 4), o); }
  // 5. plochy do kostí; látka sa prereže vo výškach, v ktorých sa má ohýbať
  const CUT = { body: [17, 14.5, 12, 10, 8.5, 7, 5, 2.5], cape: [22, 17, 13, 10.5, 9, 7.5, 5], leg_l: [10, 8.5, 7], leg_r: [10, 8.5, 7] }, bones = {}; let count = 0;
  for (const s of kept) for (const f of s.f) {
    let parts = [f.p.map(v => ({ x: v.p.x, y: v.p.y, z: v.p.z, u: s.x + Math.min(s.w, v.a - s.a0), v: s.y + s.h - Math.min(s.h, v.b - s.b0) }))];
    if (CUT[f.bone] && !f.stiff) for (const c of CUT[f.bone]) parts = parts.flatMap(P => { const up = [], dn = []; for (let i = 0; i < P.length; i++) { const a = P[i], b = P[(i + 1) % P.length], q = a.y - c, r = b.y - c; if (q >= -1e-4) up.push(a); if (q <= 1e-4) dn.push(a); if (q > 1e-4 && r < -1e-4 || q < -1e-4 && r > 1e-4) { const t = q / (q - r), m = {}; for (const k of 'xyzuv') m[k] = a[k] + (b[k] - a[k]) * t; up.push(m); dn.push(m); } } const flat = L => L.length < 3 || L.every(v => Math.abs(v.y - c) < 1e-3) && Math.abs(f.N.y) < .9; return flat(up) ? [dn] : flat(dn) ? [up] : [up, dn]; });
    const L = bones[f.stiff ? 'back' : f.bone] ??= [];
    for (const P of parts) for (let i = 1; i + 1 < P.length; i += 2) { const q = [P[0], P[i], P[i + 1], P[i + 2] || P[i + 1]]; count++; L.push(...f.N.toArray().map(x => Math.round(x * 100)), ...q.flatMap(v => [v.x, v.y, v.z].map(x => Math.round(x * 100)).concat(Math.round(v.u * 10), Math.round(v.v * 10)))); }
  }
  // Čo ruka drží, siaha niekedy až po zem (berla, kosa).
  const low = {}; for (const [k, L] of Object.entries(bones)) { let y = 1e9; for (let i = 0; i < L.length; i += 23) for (let v = 0; v < 4; v++) y = Math.min(y, L[i + 4 + v * 5]); low[k] = y / 100; }
  return { W, H, base: Array.from(base), glow: Array.from(glow), bones, both: !!both, low, joints: Object.fromEntries(Object.entries(J).map(([s, a]) => [s < 0 ? 'r' : 'l', a.map(v => v.toArray().map(x => +x.toFixed(2)))])), count, all: faces.length };
}

srv.listen(0, async () => {
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] }), p = await b.newPage();
  p.on('pageerror', e => console.log(e.message)); fs.mkdirSync(out, { recursive: true });
  let theme = null;
  for (const n of (process.argv[3] || Object.keys(PEOPLE).join()).split(',')) {
    const [fn, , big] = PEOPLE[n], look = themeOf(n), want = look ? look[0] : '';
    if (want !== theme) { theme = want; await p.goto(`http://localhost:${srv.address().port}/?m=z2&w=64&h=64&t=${theme}`); await p.waitForFunction(() => document.title == 'ready', null, { timeout: 60000 }); }
    const m = await p.evaluate(build, [fn, big, HELD[n]?.toString(), HANDS[n]]);
    fs.writeFileSync(`${out}/${n}.rgba`, Buffer.from(m.base)); fs.writeFileSync(`${out}/${n}_glow.rgba`, Buffer.from(m.glow)); delete m.base; delete m.glow;
    fs.writeFileSync(`${out}/${n}.json`, JSON.stringify(m));
    console.log(n.padEnd(22), 'plôch', m.count, 'z', m.all, `${m.W}x${m.H}`, m.both ? 'obe ruky' : 'ruky voľné', Object.entries(m.bones).map(([k, L]) => k + ':' + L.length / 23 + '/' + m.low[k].toFixed(0)).join(' '), Object.keys(m.joints).join(''));
  }
  await b.close(); srv.close();
});
