// Ľudia mesta: tvary z art/civilization/koncept/{ludia,praca,vek}.js rozoberie na odevy, účesy, tváre a veci do rúk, zapečie tiene a uloží jednu spoločnú
// textúru a súbor plôch pre economy/client/people/PersonMesh.
// THREE_DIR=<priečinok s node_modules/three@0.170.0> node ludia.cjs <výstup>; potom python3 -I ludia.py <výstup>
const { chromium } = require('playwright'), fs = require('fs'), http = require('http'), path = require('path');
const bake = require('../mesh/bake.js'), veci = fs.readFileSync(path.join(__dirname, 'veci.js'), 'utf8');
const ROOT = path.join(__dirname, '../../..'), out = process.argv[2] || 'out', three = process.env.THREE_DIR || '/tmp/rel';
const read = p => fs.readFileSync(path.join(ROOT, p), 'utf8'), swap = (s, a, b) => { if (!s.includes(a)) throw new Error('koncept sa zmenil: ' + a); return s.replace(a, b); };

let base = read('art/religion/koncept/postavy.html'); base = base.slice(0, base.indexOf('const SC={'));
base = swap(base, 'C[k]=new T.MeshStandardMaterial({map:t,', 'C[k]=new T.MeshStandardMaterial({userData:{c,kind},map:t,');
let ludia = read('art/civilization/koncept/ludia.js').replace(/const ROWS=.*\n?$/, '');
// Odvodený odtieň si pamätá farbu, z ktorej vznikol, aby sa prefarbil spolu s ňou.
ludia = swap(ludia, "const c2=(c,k)=>'#'+new T.Color(c).multiplyScalar(k).getHexString(), lite=(c,k)=>'#'+new T.Color(c).lerp(new T.Color('#fff'),k).getHexString();",
  "const DER=new Map(),der=(r,c)=>{if(r!=c&&!DER.has(r))DER.set(r,c);return r},c2=(c,k)=>der('#'+new T.Color(c).multiplyScalar(k).getHexString(),c),lite=(c,k)=>der('#'+new T.Color(c).lerp(new T.Color('#fff'),k).getHexString(),c);");
// Jedna pleť a jedny vlasy pre všetkých; skutočnú farbu dá až hra.
ludia = ludia.replace(/const SK=\{[^}]*\};/, m => m.replace(/#[0-9a-f]{6}/g, '#e9c1a1')).replace(/const HR=\{[^}]*\};/, m => m.replace(/#[0-9a-f]{6}/g, '#8c6b4d')).replaceAll("'#ece0dc'", "'#e9c1a1'");
// Ruky visia voľne, hlavu nahradí hlava človeka, každý diel vie, ku ktorej kosti patrí.
const tag = `const znac=(g,k,f)=>{for(const o of g.children.slice(k))o.userData.b=typeof f=='string'?f:f(o)},strana=(o,a)=>a+(new T.Box3().setFromObject(o).getCenter(V(0,0,0)).x<0?'_r':'_l');`;
ludia = swap(ludia, 'function dolu(g,', tag + 'function dolu(g,...a){const k=g.children.length;dolu0(g,...a);znac(g,k,o=>strana(o,"leg"))}\nfunction dolu0(g,');
ludia = swap(ludia, 'function ruka(g,', 'function ruka(g,s,q,...a){const k=g.children.length;ruka0(g,s,[[7.1,21.8,0],[7.3,15.6,.3]],...a);znac(g,k,"arm"+(s<0?"_r":"_l"))}\nfunction ruka0(g,');
ludia = swap(ludia, 'function hlava(g,', `function hlava(g,skin,hc,st,o={}){const h=new T.Group();h.position.set(0,31.2,0);h.userData.b='head';g.add(h);const hrive=g.userData;Object.assign(hrive,{st,o,hat:-1});
  if(o.shade){const F=mat(o.glasses);for(const s of[-1,1]){tp(h,s*1.95,3.3,3.75,2.9,2.1,.2,mat(o.shade));tp(h,s*1.95,5.2,3.85,3.1,.4,.3,F);tp(h,s*1.95,3.1,3.85,3.1,.3,.3,F);tp(h,s*3.6,4.6,1.6,.3,.5,4.4,F)}tp(h,0,4.6,3.85,1,.4,.3,F)}
  if(o.ear)for(const s of[-1,1])tp(h,s*4.15,1.6,.1,.5,1.3,.6,mat(o.ear,'metal'));hrive.bare=h.children.length;return h}\nfunction hlava0(g,`);
ludia = swap(ludia, ' buf=(g,s,c,c3)=>{', ' buf=(g,s,...a)=>{const k=g.children.length;buf0(g,s,...a);znac(g,k,"arm"+(s<0?"_r":"_l"))},buf0=(g,s,c,c3)=>{');
const scene = `
window.K={T,F,VECI,HLAVA,DER,hlava0,ok:1};document.title='ready';`;
// Odevy, účesy a vrásky podľa veku; čítajú sa až po veciach, lebo dopĺňajú hlavy.
const VEK = read('art/civilization/koncept/vek.js').replaceAll("'#ece0dc'", "'#e9c1a1'");
const html = base + '{' + ludia + read('art/civilization/koncept/praca.js') + veci + VEK + scene + '}</script>';
const srv = http.createServer((q, r) => { const p = q.url.split('?')[0]; if (p == '/') { r.writeHead(200, { 'content-type': 'text/html' }); return r.end(html); } fs.readFile(path.join(three, p), (e, d) => { r.writeHead(e ? 404 : 200, { 'content-type': 'text/javascript' }); r.end(d); }); });

/** Beží v prehliadači: jeden diel (druh, meno, pevné farby) -> ostrovy textúry a plochy po kostiach. */
function build([kind, name, fixed]) {
  const { T, F, VECI, HLAVA, DER } = window.K, g = new T.Group(), V = (x, y, z) => new T.Vector3(x, y, z), DENS = 2, meta = {};
  const SKIN = '#e9c1a1', HAIR = '#8c6b4d', IRIS = '#33241d', rootOf = c => { for (let i = 0; i < 6 && DER.has(c); i++) c = DER.get(c); return c; };
  if (kind == 'odev') { F[name](g); const u = g.userData; meta.hat = (g.children.find(o => o.userData.b == 'head')?.children.length ?? 0) > u.bare; meta.hair = u.st; meta.female = !!u.o?.lash; } else if (kind == 'vec') Object.assign(meta, VECI[name](g)); else HLAVA[name](g);
  g.updateMatrixWorld(true);
  const occ = []; if (kind == 'hlava' && name != 'lebka') { const h = new T.Group(); HLAVA.lebka(h); h.updateMatrixWorld(true); h.traverse(o => { if (o.isMesh) occ.push(o); }); }
  const faces = [], tris = [], areas = {}, pix = new Map();
  const verts = (o, f) => { const P = o.geometry.attributes.position, U = o.geometry.attributes.uv, I = o.geometry.index, n = I ? I.count : P.count, flip = o.matrixWorld.determinant() < 0; for (let i = 0; i < n; i += 3) { const t = [0, 1, 2].map(k => { const j = I ? I.getX(i + k) : i + k; return { p: new T.Vector3().fromBufferAttribute(P, j).applyMatrix4(o.matrixWorld), s: U ? U.getX(j) : 0, t: U ? U.getY(j) : 0 }; }); if (flip) t.reverse(); f(t); } };
  for (const o of occ) verts(o, t => tris.push(t[0].p, t[1].p, t[2].p));
  g.traverse(o => {
    if (!o.isMesh) return;
    let bone = ''; for (let a = o; a; a = a.parent) if (a.userData.b) { bone = a.userData.b; break; }
    const box = new T.Box3().setFromObject(o), mid = box.getCenter(V(0, 0, 0)), ax = Math.abs(mid.x), side = mid.x < 0 ? '_r' : '_l';
    if (kind == 'vec') bone = 'prop'; else if (kind == 'hlava') bone = 'head';
    if (!bone) {
      if (ax > 6.4 && ax < 10 && mid.y > 21.5 && mid.y < 31 && mid.z < 6) bone = 'arm' + side;
      else if (mid.z > 6.2 || ax > 8.3) return; // čo v koncepte držal v ruke, je v hre samostatná vec
      else if (ax > 4 && box.max.y < 9 && box.max.x - box.min.x < 3) bone = 'leg' + side;
      else bone = 'body';
    }
    const m = o.material, c = m.userData?.c, root = c && rootOf(c), lit = m.isMeshBasicMaterial;
    let own = [], sampler;
    if (!m.map) { const h = new T.Color(m.color.r, m.color.g, m.color.b).getHex(T.SRGBColorSpace), k = [h >> 16, h >> 8 & 255, h & 255]; sampler = () => k; }
    else { if (!pix.has(m)) { const i = m.map.image; pix.set(m, [i.getContext('2d').getImageData(0, 0, i.width, i.height).data, i.width, i.height]); } const [d, w, h] = pix.get(m); sampler = (s, t) => { const x = Math.floor((s - Math.floor(s)) * w) % w, y = Math.floor((1 - (t - Math.floor(t))) * h) % h, q = (y * w + x) * 4; return [d[q], d[q + 1], d[q + 2]]; }; }
    verts(o, t => {
      const N = V(0, 0, 0).crossVectors(t[1].p.clone().sub(t[0].p), t[2].p.clone().sub(t[0].p)), area = N.length(); if (area < 1e-5) return; N.normalize(); tris.push(t[0].p, t[1].p, t[2].p);
      if (root && m.userData.kind == 'n' && ![SKIN, HAIR].includes(root)) areas[root] = (areas[root] || 0) + area;
      const last = own[own.length - 1];
      if (last && last.p.length == 3 && last.N.dot(N) > .9999) {
        const eq = (a, b) => a.p.distanceToSquared(b.p) < 1e-6; let done = 0;
        for (let a = 0; a < 3 && !done; a++) for (let b = 0; b < 3 && !done; b++) if (eq(last.p[a], t[(b + 1) % 3]) && eq(last.p[(a + 1) % 3], t[b])) { const q = [last.p[a], t[(b + 2) % 3], last.p[(a + 1) % 3], last.p[(a + 2) % 3]]; let ok = 1; for (let k = 0; k < 4; k++) if (V(0, 0, 0).crossVectors(q[(k + 1) % 4].p.clone().sub(q[k].p), q[(k + 2) % 4].p.clone().sub(q[(k + 1) % 4].p)).dot(N) < -1e-6) ok = 0; if (ok) { last.p = q; done = 1; } }
        if (done) return;
      }
      own.push({ p: t, N, bone, c: sampler, lit, mesh: o.id, root });
    });
    faces.push(...own);
  });
  // Tri najväčšie farby odevu sa dajú prefarbiť, ostatné (koža, kov, ozdoby) sú pevné.
  const total = Object.values(areas).reduce((a, b) => a + b, 0), top = fixed || kind != 'odev' ? [] : Object.entries(areas).filter(e => e[1] > total * .06).sort((a, b) => b[1] - a[1]).slice(0, 3).map(e => e[0]), GREY = {};
  for (const f of faces) {
    f.slot = f.root == SKIN ? 1 : f.root == HAIR ? 2 : top.includes(f.root) ? 3 + top.indexOf(f.root) : kind == 'hlava' && f.root == IRIS ? 6 : 0;
    if (f.slot) { const r = GREY[f.root] ??= (h => (h >> 16) + (h >> 8 & 255) + (h & 255))(parseInt(f.root.slice(1), 16)), c = f.c; f.c = (s, t) => { const p = c(s, t), v = (p[0] + p[1] + p[2]) / r * 224; return [v, v, v]; }; }
  }
  const kept = window.bake(T, faces, tris, DENS), bones = {}, px = []; let area = 0;
  kept.forEach((s, id) => {
    for (let i = 0; i < s.px.length; i += 4) px.push(s.px[i], s.px[i + 1], s.px[i + 2], s.px[i + 3] ? 255 : 0); area += s.w * s.h;
    for (const f of s.f) {
      const P0 = f.p.map(v => [v.p.x, v.p.y, v.p.z, Math.min(s.w, v.a - s.a0), s.h - Math.min(s.h, v.b - s.b0)]); let parts = [[f.bone, P0]];
      if (f.bone == 'body') { const c = 15.6, up = [], dn = []; for (let i = 0; i < P0.length; i++) { const a = P0[i], b = P0[(i + 1) % P0.length], q = a[1] - c, r = b[1] - c; if (q >= -1e-4) up.push(a); if (q <= 1e-4) dn.push(a); if (q > 1e-4 && r < -1e-4 || q < -1e-4 && r > 1e-4) { const t = q / (q - r), m = a.map((x, k) => x + (b[k] - x) * t); up.push(m); dn.push(m); } } const flat = L => L.length < 3 || L.every(v => Math.abs(v[1] - c) < 1e-3); parts = flat(dn) ? [['body', up]] : flat(up) ? [['skirt', dn]] : [['body', up], ['skirt', dn]]; }
      for (const [b, P] of parts) for (let i = 1; i + 1 < P.length; i += 2) (bones[b] ??= []).push({ i: id, s: f.slot, l: f.lit ? 1 : 0, n: f.N.toArray(), v: [P[0], P[i], P[i + 1], P[i + 2] || P[i + 1]] });
    }
  });
  let bin = ''; const u8 = Uint8Array.from(px); for (let i = 0; i < u8.length; i += 32768) bin += String.fromCharCode(...u8.subarray(i, i + 32768));
  return { kind, name, meta, colors: top, isles: kept.map(s => [s.w, s.h]), px: btoa(bin), bones, area };
}

srv.listen(0, async () => {
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] }); fs.mkdirSync(out, { recursive: true });
  const open = async () => { const p = await b.newPage(); p.on('pageerror', e => console.log(e.message)); await p.goto(`http://localhost:${srv.address().port}/?m=x&w=64&h=64`); await p.waitForFunction(() => document.title == 'ready', null, { timeout: 60000 }); await p.evaluate(`window.bake=${bake}`); return p; };
  const pages = await Promise.all([0, 1, 2].map(open)), jobs = await pages[0].evaluate(() => { const { F, VECI, HLAVA } = window.K; return [...Object.keys(F).map(n => ['odev', n]), ...Object.keys(HLAVA).map(n => ['hlava', n]), ...Object.keys(VECI).map(n => ['vec', n])]; });
  const { SKIP, UNIFORMS } = eval('(' + veci.match(/const NASTAVENIE=(\{[\s\S]*?\});/)[1] + ')'), only = process.argv[3]?.split(','), todo = jobs.filter(j => !(j[0] == 'odev' && SKIP.includes(j[1])) && (!only || only.includes(j[1])));
  await Promise.all(pages.map(async p => { for (let j; j = todo.shift();) { const m = await p.evaluate(build, [...j, UNIFORMS.includes(j[1])]); fs.writeFileSync(`${out}/${m.kind}_${m.name}.json`, JSON.stringify(m)); console.log(m.kind, m.name, 'plôch', Object.entries(m.bones).map(([k, L]) => k + ':' + L.length).join(' '), 'bodov', m.area, m.colors.join(' '), JSON.stringify(m.meta)); } }));
  await b.close(); srv.close();
});
