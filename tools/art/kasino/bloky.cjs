// Stoly, automat, recepcia, brána a kolesá kasína (docs/economy/59) ako hladké OBJ modely priamo z telies schváleného konceptu art/economy/kasino/kasino.js.
// Skryté plochy vypadnú, zvyšok dostane jednu textúru so zapečeným tieňom (tools/art/mesh/bake.js).
// THREE_DIR=<priečinok s node_modules/three@0.170.0> node tools/art/kasino/bloky.cjs <výstup> [mená]; potom bloky.py <výstup>
const { chromium } = require('playwright'), fs = require('fs'), http = require('http'), path = require('path');
const K = path.join(__dirname, '../../../art/civilization/koncept'), rd = f => fs.readFileSync(f, 'utf8'), base = rd(path.join(__dirname, '../../../art/religion/koncept/postavy.html')), bake = require('../mesh/bake.js');
const out = process.argv[2] || 'out';
// meno: kreslenie do skupiny g, mierka [x, y, z] na 1/16 bloku, posun [x, y, z] v 1/16 bloku, hustota textúry
const B = {
  roulette: ['stolRuletaBez(g)', [.75, .8, .74], [0, 0, 0]],
  blackjack: ['stolKarty(g)', [.62, .76, .72], [0, 0, -9]],
  poker: ['stolPoker(g)', [.78, .74, .78], [0, 0, 0]],
  slots: ['hraci(g,{c:"#8a1626",c2:"#c02a34",sym:[0,1,2],vrch:"ceresne",mena:"ČEREŠNE"})', [.68, .68, .8], [0, 0, 0]],
  slots_citrus: ['hraci(g,{c:"#c8741c",c2:"#f0b83a",sym:[1,2,6],vrch:"citrusy",mena:"CITRUSY"})', [.68, .68, .8], [0, 0, 0]],
  slots_grape: ['hraci(g,{c:"#3a1c66",c2:"#6a3ab0",sym:[4,5,3],vrch:"hrozno",mena:"HROZNO"})', [.68, .68, .8], [0, 0, 0]],
  slots_gold: ['hraci(g,{c:"#17121d",c2:"#3a2c40",sym:[10,12,11],vrch:"sedem",mena:"777"})', [.68, .68, .8], [0, 0, 0]],
  desk: ['pokladna(g,0,0)', [.81, .82, .9], [0, 0, 0]],
  stool: ['stolicka(g,0,0,0)', [1, .86, 1], [0, 0, 0]],
  gate: ['brana(g,0,0,0,30,0)', [1.02, 1.02, 1.02], [0, 37, 0]],
  gate_open: ['brana(g,0,0,0,30,1);g.children.slice(13,22).forEach(c=>g.remove(c))', [1.02, 1.02, 1.02], [0, 37, 0]],
  wheel: ['jamaKolo(g)', [1, 1, 1], [0, 0, 0]],
  wheel_rotor: ['rotor(g,36)', [1, .95, 1], [0, 0, 0]],
  roulette_rotor: ['rotor(g,15)', [.75, .8, .74], [0, 0, 0]],
  throne: ['tron(g)', [1, 1, 1], [0, 0, 0]],
  candelabra: ['svietnik(g)', [1, 1, 1], [0, 0, 0]],
  chips: ['hromada(g)', [1, 1, 1], [0, 0, 0]],
  shelf: ['regal(g)', [1, 1, 1], [0, 0, 0]],
  bar: ['barpult(g)', [1, 1, 1], [0, 0, 0]],
  sofa: ['gauc(g,"#8a1f2f")', [1, 1, 1], [0, 0, 0]],
  sofa_plum: ['gauc(g,"#4a2a86")', [1, 1, 1], [0, 0, 0]],
  sign: ['napis(g)', [1, 1, 1], [0, 0, 0]],
  luster: ['luster(g,0,0,0,24,{h:16,c:"#ffd07a",k:"#ffe6b0"})', [1, 1, 1], [0, 4, 0]],
  luster_violet: ['luster(g,0,0,0,24,{h:16,c:"#e0b0ff",k:"#b070ff"})', [1, 1, 1], [0, 4, 0]],
  crest: ['const w=new T.Group();w.rotation.x=Math.PI/2;g.add(w);ruletaKolo(w,0,0,0,30,{cisla:1})', [1, 1, .6], [0, 8, -4]],
  fortune: ['const f=g;f.scale.setScalar(1);tp(f,0,0,0,13,20,9,Au,{w:9,d:6});tp(f,0,20,0,10,12,6,Au,{w:12});tp(f,0,33,0,7,8,7,Au);for(const k of[-1,1])bar(f,V(k*6,30,0),V(k*10,42,3),3,3,Au);const w=new T.Group();w.position.set(0,46,3);w.rotation.x=Math.PI/2;f.add(w);ruletaKolo(w,0,0,0,9)', [1.1, 1.1, 1.1], [0, 0, 0]],
};

/** Beží v prehliadači: skupina konceptu -> plochy s miestom v textúre. */
function build(code, S, O) {
  const { T, F } = window.KAS, g = new T.Group(), V3 = (x, y, z) => new T.Vector3(x, y, z); F(code, g);
  const w = new T.Group(); w.scale.set(...S); w.position.set(...O); w.add(g); w.updateMatrixWorld(true);
  const faces = [], tris = [], pix = new Map();
  const color = m => { if (!m.map) { const s = new T.Color(m.color.r, m.color.g, m.color.b).getHex(T.SRGBColorSpace); return () => [s >> 16, s >> 8 & 255, s & 255]; } if (!pix.has(m)) { const c = m.map.image, k = document.createElement('canvas'); k.width = c.width; k.height = c.height; const x = k.getContext('2d'); x.drawImage(c, 0, 0); pix.set(m, [x.getImageData(0, 0, c.width, c.height).data, c.width, c.height]); } const [d, a, h] = pix.get(m); return (s, t) => { const x = Math.floor((s - Math.floor(s)) * a) % a, y = Math.floor((1 - (t - Math.floor(t))) * h) % h, o = (y * a + x) * 4; return [d[o], d[o + 1], d[o + 2]]; }; };
  g.traverse(o => {
    if (!o.isMesh || o.material.blending == T.AdditiveBlending || o.material.transparent && o.material.opacity < .9) return;
    const m = o.material, c = color(m), lit = m.isMeshBasicMaterial && !m.map || m.emissiveIntensity > .5 && m.emissive.getHex() > 0, plane = o.geometry.type == 'PlaneGeometry' && m.map;
    const P = o.geometry.attributes.position, U = o.geometry.attributes.uv, I = o.geometry.index, n = I ? I.count : P.count, flip = o.matrixWorld.determinant() < 0, own = [];
    let dens = 0;
    if (plane) { const q = o.geometry.parameters, e = o.matrixWorld.elements, sx = Math.hypot(e[0], e[1], e[2]); dens = Math.min(8, Math.max(2, m.map.image.width / (q.width * sx))); }
    for (let i = 0; i < n; i += 3) {
      const t = [0, 1, 2].map(k => { const j = I ? I.getX(i + k) : i + k; return { p: V3(0, 0, 0).fromBufferAttribute(P, j).applyMatrix4(o.matrixWorld), s: U ? U.getX(j) : 0, t: U ? U.getY(j) : 0 }; }); if (flip) t.reverse();
      const N = V3(0, 0, 0).crossVectors(t[1].p.clone().sub(t[0].p), t[2].p.clone().sub(t[0].p)), area = N.length(); if (area < 1e-5) continue; N.normalize(); tris.push(t[0].p, t[1].p, t[2].p);
      const last = own[own.length - 1];
      if (last && last.p.length == 3 && last.N.dot(N) > .9999) {
        const eq = (a, b) => a.p.distanceToSquared(b.p) < 1e-6; let done = 0;
        for (let a = 0; a < 3 && !done; a++) for (let b = 0; b < 3 && !done; b++) if (eq(last.p[a], t[(b + 1) % 3]) && eq(last.p[(a + 1) % 3], t[b])) { const q = [last.p[a], t[(b + 2) % 3], last.p[(a + 1) % 3], last.p[(a + 2) % 3]]; let ok = 1; for (let k = 0; k < 4; k++) if (V3(0, 0, 0).crossVectors(q[(k + 1) % 4].p.clone().sub(q[k].p), q[(k + 2) % 4].p.clone().sub(q[(k + 1) % 4].p)).dot(N) < -1e-6) ok = 0; if (ok) { last.p = q; done = 1; } }
        if (done) continue;
      }
      own.push({ p: t, N, c, lit, dens, mesh: o.id });
    }
    faces.push(...own);
  });
  const kept = window.bake(T, faces, tris, 1.5).filter(s => !(s.N.y < -.99 && Math.min(...s.f.flatMap(f => f.p.map(v => v.p.y))) < .05));
  kept.sort((a, b) => b.h - a.h || b.w - a.w); let area = 0; for (const s of kept) area += (s.w + 2) * (s.h + 2);
  let W = 64; while (W < Math.max(...kept.map(s => s.w + 2)) || W * W < area * 1.05) W *= 2;
  let x = 0, y = 0, row = 0; for (const s of kept) { if (x + s.w + 2 > W) { x = 0; y += row; row = 0; } s.x = x + 1; s.y = y + 1; x += s.w + 2; row = Math.max(row, s.h + 2); }
  let H = 32; while (H < y + row) H *= 2;
  const px = new Uint8ClampedArray(W * H * 4);
  for (const s of kept) for (let y = -1; y <= s.h; y++) for (let x = -1; x <= s.w; x++) { const X = Math.min(s.w - 1, Math.max(0, x)), Z = Math.min(s.h - 1, Math.max(0, y)), q = (Z * s.w + X) * 4, o = ((s.y + s.h - 1 - y) * W + s.x + x) * 4; if (s.px[q + 3]) px.set(s.px.subarray(q, q + 4), o); }
  const v = [], vt = [], vn = [], f = []; let count = 0;
  for (const s of kept) { vn.push(s.N.toArray().map(a => +a.toFixed(3)).join(' ')); for (const a of s.f) { const id = a.p.map(q => { v.push([q.p.x / 16 + .5, q.p.y / 16, q.p.z / 16 + .5].map(k => +k.toFixed(4)).join(' ')); vt.push(`${((s.x + Math.min(s.w, q.a - s.a0)) / W).toFixed(5)} ${((s.y + s.h - Math.min(s.h, q.b - s.b0)) / H).toFixed(5)}`); return `${v.length}/${vt.length}/${vn.length}`; }); for (let i = 1; i + 1 < id.length; i += 2) { f.push('f ' + [id[0], id[i], id[i + 1], id[i + 2]].filter(Boolean).join(' ')); count++; } } }
  return { W, H, px: Array.from(px), count, all: faces.length, obj: ['mtllib realms_economy:models/block/casino/casino.mtl', ...v.map(a => 'v ' + a), ...vt.map(a => 'vt ' + a), ...vn.map(a => 'vn ' + a), 'usemtl t', ...f].join('\n') + '\n', box: new T.Box3().setFromObject(w) };
}

(async () => {
  const srv = http.createServer((q, r) => { const p = q.url.split('?')[0]; if (p == '/') { r.writeHead(200, { 'content-type': 'text/html; charset=utf-8' }); return r.end(base.slice(0, base.indexOf('const SC={')) + '{' + ['ludia', 'praca', 'mesto', 'domy'].map(f => rd(path.join(K, f + '.js'))).join('\n') + rd(path.join(__dirname, '../../../art/economy/kasino/kasino.js')).replace("g:'#2f7a3f'", "g:'#8a5a2c'") + rd(path.join(__dirname, 'kusy.js')).replace('@SIGNS', 'data:image/png;base64,' + fs.readFileSync(path.join(__dirname, '../../../economy/src/main/resources/assets/realms_economy/textures/gui/casino/signs.png')).toString('base64')) + "\nwindow.KAS={T,F:(code,g)=>eval(code)};SG.decode().then(()=>document.title='ready');}</script>"); } fs.readFile(path.join(process.env.THREE_DIR, p), (e, d) => { r.writeHead(e ? 404 : 200, { 'content-type': 'text/javascript' }); r.end(d); }); }); await new Promise(f => srv.listen(0, f));
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] }), p = await b.newPage(); fs.mkdirSync(out, { recursive: true });
  p.on('pageerror', e => console.log(e.message));
  await p.goto(`http://localhost:${srv.address().port}/?m=x&w=64&h=64&s=x`); await p.waitForFunction(() => document.title == 'ready', null, { timeout: 60000 }); await p.evaluate(`window.bake=${bake};window.build=${build}`);
  for (const n of (process.argv[3] || Object.keys(B).join()).split(',')) {
    const m = await p.evaluate(a => window.build(...a), B[n]);
    fs.writeFileSync(`${out}/${n}.rgba`, Buffer.from(m.px)); fs.writeFileSync(`${out}/${n}.obj`, m.obj); fs.writeFileSync(`${out}/${n}.size`, `${m.W} ${m.H}`);
    console.log(n.padEnd(10), 'plôch', m.count, 'z', m.all, `${m.W}x${m.H}`, ['x', 'y', 'z'].map(k => m.box.min[k].toFixed(0) + '..' + m.box.max[k].toFixed(0)).join('  '));
  }
  await b.close(); srv.close();
})();
