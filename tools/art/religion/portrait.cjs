// Podobenky hodností do okna kultu z tých istých telies ako modely v hre (128 × 144 bodov, priehľadné pozadie).
// THREE_DIR=<priečinok s node_modules/three@0.170.0> node portrait.cjs [mená]
const { chromium } = require('playwright'), fs = require('fs'), http = require('http'), path = require('path');
const { html, PEOPLE, themeOf } = require('./concept.cjs');
const out = path.join(__dirname, '../../../religion/src/main/resources/assets/realms_religion/textures/gui'), three = process.env.THREE_DIR || '/tmp/rel';
const srv = http.createServer((q, r) => { const p = q.url.split('?')[0]; if (p == '/') { r.writeHead(200, { 'content-type': 'text/html' }); return r.end(html); } fs.readFile(path.join(three, p), (e, d) => { r.writeHead(e ? 404 : 200, { 'content-type': 'text/javascript' }); r.end(d); }); });
srv.listen(0, async () => {
  const b = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] }), p = await b.newPage();
  let theme = null;
  for (const n of (process.argv[2] || Object.keys(PEOPLE).join()).split(',')) {
    const [fn, , big] = PEOPLE[n], want = themeOf(n)?.[0] || '';
    if (want !== theme) { theme = want; await p.goto(`http://localhost:${srv.address().port}/?m=z2&w=64&h=64&t=${theme}`); await p.waitForFunction(() => document.title == 'ready', null, { timeout: 60000 }); }
    const url = await p.evaluate(([fn, big]) => {
      const { T, RK } = window.K, W = 512, H = 576, r = window.PR ??= new T.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true }), S = new T.Scene(), g = new T.Group();
      r.setSize(W, H); r.shadowMap.enabled = true; r.setClearColor(0, 0); RK[fn](g, big); g.traverse(o => { if (o.isSprite) o.visible = false; }); g.rotation.y = -.42; S.add(g, new T.HemisphereLight('#ffffff', '#5a5060', 1.9));
      const l = new T.DirectionalLight('#fff4e6', 2.9); l.position.set(-40, 70, 90); l.castShadow = true; l.shadow.mapSize.set(2048, 2048); Object.assign(l.shadow.camera, { left: -40, right: 40, top: 60, bottom: -20, far: 300 }); l.shadow.normalBias = .25; S.add(l);
      const box = new T.Box3(); g.updateMatrixWorld(true); g.traverse(o => { if (o.isMesh) box.expandByObject(o); }); const h = Math.max(box.max.y, (box.max.x - box.min.x) * H / W) * 1.04, x = (box.max.x + box.min.x) / 2, c = new T.OrthographicCamera(x - h * W / H / 2, x + h * W / H / 2, h * .985, -h * .015, 1, 400); c.position.set(0, 26, 200); c.lookAt(0, 0, 0); c.position.y += 0; r.render(S, c);
      const o = document.createElement('canvas'); o.width = 128; o.height = 144; const q = o.getContext('2d'); q.imageSmoothingQuality = 'high'; q.drawImage(r.domElement, 0, 0, 128, 144); return o.toDataURL('image/png');
    }, [fn, big]);
    fs.writeFileSync(`${out}/${n}.png`, Buffer.from(url.split(',')[1], 'base64'));
  }
  await b.close(); srv.close();
});
