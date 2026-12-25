// Ľudia kultu do hry: vezme schválené postavy z konceptu (art/religion/koncept/postavy.html, funkcie RK.*), rozreže ich na kocky,
// rozdelí na kosti a zapečie tým istým nástrojom ako Elitu (tools/art/elite/vox/vox.mjs).
// THREE_DIR=<priečinok s node_modules/three@0.170.0> node people.cjs <výstup> [mená]; potom install.py
const { chromium } = require('playwright'), fs = require('fs'), http = require('http'), path = require('path');
const out = process.argv[2] || 'out', three = process.env.THREE_DIR || '/tmp/rel';
// Meno v hre, funkcia konceptu, kociek na bod modelu hráča. Vlastnosti v ruke patria ruke.
const PEOPLE = { pope: ['kr1', 3], archcardinal: ['cpap', 3], cardinal: ['kb1', 3], bishop: ['zbis', 3], priest: ['kc2', 3], fanatic: ['zfan', 2.5], believer: ['vk1', 2.5],
  // Nekromantov kult: téma n konceptu (karmín a kosť).
  necro_pope: ['kost', 3], necro_archcardinal: ['mars', 3], necro_cardinal: ['hrob', 3], necro_bishop: ['bisk', 3], necro_priest: ['mknaz', 3], necro_fanatic: ['fana', 2.5], necro_believer: ['mucti', 2.5],
  // Sudcov kult: téma j (čierna, zlato a slonovina). Veľký zvitok za pápežom visí v hre na stene siene.
  judge_pope: ['ppecat', 3, 0], judge_archcardinal: ['zaloba', 3], judge_cardinal: ['notar', 3], judge_bishop: ['bisk', 3], judge_priest: ['mknaz', 3], judge_fanatic: ['fana', 2.5], judge_believer: ['mucti', 2.5],
  // Dimenzionistov kult: téma d (nočná modrá a striebro). Brána za pápežom je menšia než v koncepte, aby prešiel sieňou.
  dimen_pope: ['pbran', 3], dimen_archcardinal: ['karto', 3], dimen_cardinal: ['mytnik', 3], dimen_bishop: ['bisk', 3], dimen_priest: ['mknaz', 3], dimen_fanatic: ['fana', 2.5], dimen_believer: ['mucti', 2.5],
  // Prízrakov kult: téma f (biela, čierna a striebro). Masky okolo pápeža kreslí hra sama, lietajú.
  phantom_pope: ['bezt', 3], phantom_archcardinal: ['reziser', 3], phantom_cardinal: ['dvojnik', 3], phantom_bishop: ['bisk', 3], phantom_priest: ['mknaz', 3], phantom_fanatic: ['fana', 2.5], phantom_believer: ['mucti', 2.5] };
/** Téma konceptu a farba svetla podľa predpony mena. */
const THEMES = { necro: ['n', '#ff3a48'], judge: ['j', '#ffb83a'], dimen: ['d', '#4f97ff'], phantom: ['f', '#dfe6fa'] }, themeOf = n => THEMES[n.split('_')[0]];
/** Čo ruka drží, ale koncept to kreslí mimo nej: podľa stredu telesa. */
const HELD = {
  bishop: (x, y) => x > 9.5 ? 'arm_l' : x < -6 ? 'arm_r' : 0, archcardinal: (x, y) => x < -10.5 ? 'arm_r' : x > 10.5 || (y > 38 && x > 1.5) ? 'arm_l' : 0, priest: (x, y) => x > 9 ? 'arm_l' : 0, pope: (x, y) => x > 12.5 && y < 60 ? 'arm_l' : 0, fanatic: (x, y) => y > 24 && x > 9.5 ? 'arm_l' : 0,
  necro_pope: (x, y, z) => x > 9 && z > 8 ? 'arm_l' : x < -7 && z > 8 ? 'arm_r' : 0, necro_archcardinal: (x, y, z) => x > 11.5 && z > 8 ? 'arm_l' : x < -8 && z > 8 ? 'arm_r' : 0, necro_cardinal: (x, y, z) => x > 9.5 && z > 8 ? 'arm_l' : x < -7.5 && z > 6 ? 'arm_r' : 0,
  necro_bishop: (x, y, z) => x > 9.5 && z > 6 ? 'arm_l' : x < -6 && z > 8 ? 'arm_r' : 0, necro_fanatic: (x, y) => y > 21 && x > 10.5 ? 'arm_l' : 0,
  judge_pope: (x, y, z) => x > 9.5 && z > 7 ? 'arm_l' : x < -7.5 && z > 8.5 ? 'arm_r' : 0, judge_archcardinal: (x, y, z) => x > 5 && z > 5 && (x > 9 || y > 34) ? 'arm_l' : x < -7 && z > 7 ? 'arm_r' : 0, judge_cardinal: (x, y, z) => x > 5.5 && z > 4 && y < 45 ? 'arm_l' : 0,
  judge_bishop: (x, y, z) => x > 9.5 && z > 6 ? 'arm_l' : x < -6 && z > 8 ? 'arm_r' : 0, judge_fanatic: (x, y) => y > 21 && x > 10.5 ? 'arm_l' : 0,
  dimen_pope: (x, y, z) => z > -3 && x > 11 ? 'arm_l' : z > -3 && x < -9.8 ? 'arm_r' : 0, dimen_cardinal: (x, y, z) => x > 5.5 && z > 8 ? 'arm_l' : x < -1 && z > 8 ? 'arm_r' : 0,
  dimen_bishop: (x, y, z) => x > 9.5 && z > 6 ? 'arm_l' : x < -6 && z > 8 ? 'arm_r' : 0, dimen_fanatic: (x, y) => y > 21 && x > 10.5 ? 'arm_l' : 0,
  phantom_pope: (x, y, z) => y < 28 && z > 9.5 ? 'arm_l' : 0, phantom_archcardinal: (x, y, z) => x > 12 && y > 27 ? 'arm_l' : x < -4 && z > 9 ? 'arm_r' : 0, phantom_cardinal: (x, y, z) => z > 10 && y > 14 && y < 32 ? 'arm_l' : 0,
  phantom_bishop: (x, y, z) => x > 9.5 && z > 6 ? 'arm_l' : x < -6 && z > 8 ? 'arm_r' : 0, phantom_fanatic: (x, y) => y > 21 && x > 10.5 ? 'arm_l' : 0 };
let html = fs.readFileSync(path.join(__dirname, '../../../art/religion/koncept/postavy.html'), 'utf8');
const put = (a, b) => { if (html.split(a).length != 2) throw new Error('koncept sa zmenil: ' + a); html = html.replace(a, b); };
put('function arm(g,s,', "function arm(g,s,...a){const n=g.children.length;arm0(g,s,...a);for(let i=n;i<g.children.length;i++)g.children[i].userData.b=s<0?'arm_r':'arm_l'}function arm0(g,s,");
put('function head(g,o={}){', "function head(g,o={}){const h=head0(g,o);h.userData.b='head';return h}function head0(g,o={}){");
// Voľne lietajúce mory a motýle kreslí hra sama (živé), do modelu nepatria.
put('const roj=(g,L)=>', 'const roj=(g,L)=>0&&');
put("mor(g,x,y,5,k,c?Vi:Ru,Math.sin(x*3+y)*.45)", '0');
put('mor(g,6,31,9,.5,Ru)', '0');
put('if(SC[m]){', "window.K={T,RK,Ag};document.title='ready';if(0){");
// Zelenú kult nenosí.
put("if(!N||c[0]!='#'", "if(N&&c=='#4d6b45')return'#5c1220';if(TM=='d'&&c=='#4d6b45')return'#24428a';if(TM=='f'&&c=='#4d6b45')return'#4a4a58';if(!N||c[0]!='#'");
put("w=q.get('w5')||'pokoj',arc=1", "w='pokoj',arc=0");
put('gate(g,0,37,-9,15.5);ring(B,0,0,-.4,18.4,28', 'gate(g,0,35,-8,11.4);ring(B,0,0,-.4,13.6,22');
put('Math.cos(a)*20.2,Math.sin(a)*20.2-.8', 'Math.cos(a)*15.4,Math.sin(a)*15.4-.8');
html = html.replace(/if\(ROW\[m\]\)/g, 'if(0)');
const srv = http.createServer((q, r) => { const p = q.url.split('?')[0]; if (p == '/') { r.writeHead(200, { 'content-type': 'text/html' }); return r.end(html); } fs.readFile(path.join(three, p), (e, d) => { r.writeHead(e ? 404 : 200, { 'content-type': 'text/javascript' }); r.end(d); }); });
/** Vyplní dutiny: steny telies sú duté a vnútorné plochy by hra kreslila zbytočne. */
function fill(g) {
  const v = [...g.m.values()], lo = ['x', 'y', 'z'].map(k => Math.min(...v.map(c => c[k])) - 1), hi = ['x', 'y', 'z'].map(k => Math.max(...v.map(c => c[k])) + 1), w = hi.map((h, i) => h - lo[i] + 1), seen = new Uint8Array(w[0] * w[1] * w[2]), at = (x, y, z) => ((z - lo[2]) * w[1] + y - lo[1]) * w[0] + x - lo[0], todo = [lo];
  seen[0] = 1;
  while (todo.length) { const [x, y, z] = todo.pop(); for (const [a, b, c] of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) { const X = x + a, Y = y + b, Z = z + c; if (X < lo[0] || Y < lo[1] || Z < lo[2] || X > hi[0] || Y > hi[1] || Z > hi[2] || seen[at(X, Y, Z)] || g.has(X, Y, Z)) continue; seen[at(X, Y, Z)] = 1; todo.push([X, Y, Z]); } }
  for (let z = lo[2]; z <= hi[2]; z++) for (let y = lo[1]; y <= hi[1]; y++) for (let x = lo[0]; x <= hi[0]; x++) if (!seen[at(x, y, z)] && !g.has(x, y, z)) g.set(x, y, z, '#120d18');
}
srv.listen(0, async () => {
  const { G, bake, atlas } = await import('../elite/vox/vox.mjs');
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] }), p = await b.newPage();
  p.on('pageerror', e => console.log(e.message));
  let theme = null;
  for (const n of (process.argv[3] || Object.keys(PEOPLE).join()).split(',')) {
    const [fn, size, big] = PEOPLE[n], unit = 96 / 39.6 * size / 3, look = themeOf(n), want = look ? look[0] : '';
    if (want !== theme) { theme = want; await p.goto(`http://localhost:${srv.address().port}/?m=z2&w=64&h=64&t=${theme}`); await p.waitForFunction(() => document.title == 'ready', { timeout: 60000 }); }
    const cells = await p.evaluate(([fn, unit, big]) => {
      const { T, RK, Ag } = window.K, g = new T.Group(), out = new Map(); RK[fn](g, big); g.updateMatrixWorld(true);
      const v = [0, 1, 2].map(() => new T.Vector3()), u = [0, 1, 2].map(() => new T.Vector2()), pix = new Map();
      const color = m => { if (!m.map) return () => m.color.getHexString(); if (!pix.has(m)) { const c = m.map.image; pix.set(m, [c.getContext('2d').getImageData(0, 0, c.width, c.height).data, c.width, c.height]); } const [d, w, h] = pix.get(m); return (s, t) => { const x = Math.floor((s - Math.floor(s)) * w), y = Math.floor((1 - (t - Math.floor(t))) * h) % h, o = (y * w + x) * 4; return ((1 << 24) + (d[o] << 16) + (d[o + 1] << 8) + d[o + 2]).toString(16).slice(1); }; };
      g.traverse(o => {
        if (!o.isMesh) return; let bone = 'body'; for (let a = o; a; a = a.parent) if (a.userData.b) { bone = a.userData.b; break; }
        const P = o.geometry.attributes.position, U = o.geometry.attributes.uv, I = o.geometry.index, n = I ? I.count : P.count, m = o.material, c = color(m), lit = m.isMeshBasicMaterial || m.emissiveIntensity > .5 && m.emissive.getHex() > 0 ? 1 : m.metalness > .3 ? 2 : 0;
        const box = new T.Box3().setFromObject(o), mid = box.getCenter(new T.Vector3());
        for (let i = 0; i < n; i += 3) {
          for (let k = 0; k < 3; k++) { const j = I ? I.getX(i + k) : i + k; v[k].fromBufferAttribute(P, j).applyMatrix4(o.matrixWorld).multiplyScalar(unit); u[k].fromBufferAttribute(U, j); }
          const N = new T.Vector3().crossVectors(v[1].clone().sub(v[0]), v[2].clone().sub(v[0])).normalize(), s = Math.ceil(Math.max(v[0].distanceTo(v[1]), v[1].distanceTo(v[2]), v[0].distanceTo(v[2])) * 2.2) + 1;
          for (let a = 0; a <= s; a++) for (let b = 0; a + b <= s; b++) {
            const A = a / s, B = b / s, C = 1 - A - B, q = v[0].clone().multiplyScalar(C).addScaledVector(v[1], A).addScaledVector(v[2], B);
            // Kúsok dovnútra telesa, aby plochy presne na hranici kocky padli vždy na tú istú stranu.
            const e = mid.clone().multiplyScalar(unit).sub(q); if (e.lengthSq()) q.addScaledVector(N, Math.sign(N.dot(e)) * .3);
            const key = Math.floor(q.x) + ',' + Math.floor(q.y) + ',' + Math.floor(q.z), old = out.get(key), front = lit == 1 ? 1e4 : lit == 2 ? 10 : 0;
            if (old && old[6] >= front && old[6] > 0) continue;
            out.set(key, [bone, c(u[0].x * C + u[1].x * A + u[2].x * B, u[0].y * C + u[1].y * A + u[2].y * B), lit, mid.x, mid.y, mid.z, front]);
          }
        }
      });
      return [...out].map(([k, d]) => [...k.split(',').map(Number), ...d.slice(0, 6)]);
    }, [fn, unit, big]);
    const neck = 24 * size, parts = {}, part = k => parts[k] ??= new G();
    for (const [x, y, z, bone, c, o, mx, my, mz] of cells) {
      let k = bone;
      if (k == 'body') k = HELD[n]?.(mx, my, mz) || k;
      part(k).set(x, y, z, '#' + c, o);
    }
    for (const g of Object.values(parts)) fill(g);
    const S = unit, PIVOT = { head: [0, Math.round(31 * S), 0], body: [0, neck, 0], arm_r: [Math.round(-6.7 * S), Math.round(28 * S), 0], arm_l: [Math.round(6.7 * S), Math.round(28 * S), 0] }, BONE = { arm_r: 'right_arm', arm_l: 'left_arm' };
    const done = Object.entries(parts).map(([k, g]) => ({ name: k, bone: BONE[k] || k, pivot: PIVOT[k], g, quads: bake(g, { range: 7, power: .5, ...(look ? { glow: look[1] } : {}) }) })), a = atlas(done, 512);
    fs.mkdirSync(out, { recursive: true }); fs.writeFileSync(`${out}/${n}.rgba`, a.base); fs.writeFileSync(`${out}/${n}_glow.rgba`, a.glow);
    fs.writeFileSync(`${out}/${n}.json`, JSON.stringify({ width: a.w, height: a.h, ...(size == 3 ? {} : { size }), parts: done.map(d => ({ name: d.name, bone: d.bone, pivot: d.pivot, quads: d.quads.flatMap(q => [q.f, q.w, q.u, q.v, q.W, q.H, q.tx, q.ty, q.px.some(c => c.glowing) ? 1 : 0]) })) }));
    console.log(n, Object.entries(parts).map(([k, g]) => k + ':' + g.m.size).join(' '), 'plôch', a.count, a.w + 'x' + a.h);
  }
  await b.close(); srv.close();
});
