// Ľudia kultu ako hladké modely s kĺbmi (GeckoLib, elite/client/mesh): telesá konceptu art/religion/koncept/postavy.html sa neštiepia na kocky,
// berú sa priamo ich plochy. Každá plocha dostane vlastné miesto v textúre so zapečeným tieňom, skryté plochy vypadnú.
// THREE_DIR=<priečinok s node_modules/three@0.170.0> node mesh.cjs <výstup> [mená]; potom mesh.py
const { chromium } = require('playwright'), fs = require('fs'), http = require('http'), path = require('path');
const { html, PEOPLE, HELD, themeOf, HANDS } = require('./concept.cjs');
const bake = require('../mesh/bake.js'), out = process.argv[2] || 'out', three = process.env.THREE_DIR || '/tmp/rel';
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
  // 2. a 3. tiene, skryté plochy a kusy textúry (tools/art/mesh/bake.js)
  const kept = window.bake(T, faces, tris, DENS);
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
    if (want !== theme) { theme = want; await p.goto(`http://localhost:${srv.address().port}/?m=z2&w=64&h=64&t=${theme}`); await p.waitForFunction(() => document.title == 'ready', null, { timeout: 60000 }); await p.evaluate(`window.bake=${bake}`); }
    const m = await p.evaluate(build, [fn, big, HELD[n]?.toString(), HANDS[n]]);
    fs.writeFileSync(`${out}/${n}.rgba`, Buffer.from(m.base)); fs.writeFileSync(`${out}/${n}_glow.rgba`, Buffer.from(m.glow)); delete m.base; delete m.glow;
    fs.writeFileSync(`${out}/${n}.json`, JSON.stringify(m));
    console.log(n.padEnd(22), 'plôch', m.count, 'z', m.all, `${m.W}x${m.H}`, m.both ? 'obe ruky' : 'ruky voľné', Object.entries(m.bones).map(([k, L]) => k + ':' + L.length / 23 + '/' + m.low[k].toFixed(0)).join(' '), Object.keys(m.joints).join(''));
  }
  await b.close(); srv.close();
});
