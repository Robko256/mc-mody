"""python3 -I tools/art/prekrytie.py [--oprav]: plochy modelov blokov a predmetov, ktoré ležia v tej istej rovine a preblikávali by.

Oprava posunie menšiu plochu (detail) o 0,04 bodu pred väčšiu. Spúšťa sa po každom generátore modelov.
"""
import json,glob,os,collections
from PIL import Image
AX={'west':(0,0),'east':(0,1),'down':(1,0),'up':(1,1),'north':(2,0),'south':(2,1)}
ims={}
def img(t,ns):
    if ':' in t: n,p=t.split(':')
    else: n,p='minecraft',t
    k=(n,p)
    if k not in ims:
        f=glob.glob(f'*/src/main/resources/assets/{n}/textures/{p}.png'); ims[k]=Image.open(f[0]).convert('RGBA') if f else None
    return ims[k]
def col(fc,a,o,e,d,T,p,ns):
    t=ts(fc['texture'],T)
    if not isinstance(t,str) or t.startswith('#'): return None
    im=img(t,ns)
    if im is None: return ('x',t,)
    x0,y0,z0=e['from'];x1,y1,z1=e['to'];x,y,z=p
    uv=fc.get('uv') or {'north':[16-x1,16-y1,16-x0,16-y0],'south':[x0,16-y1,x1,16-y0],'west':[z0,16-y1,z1,16-y0],'east':[16-z1,16-y1,16-z0,16-y0],'up':[x0,z0,x1,z1],'down':[x0,16-z1,x1,16-z0]}[d]
    fx=lambda v,a,b:(v-a)/((b-a) or 1)
    s,t2={'north':(1-fx(x,x0,x1),1-fx(y,y0,y1)),'south':(fx(x,x0,x1),1-fx(y,y0,y1)),'west':(fx(z,z0,z1),1-fx(y,y0,y1)),'east':(1-fx(z,z0,z1),1-fx(y,y0,y1)),'up':(fx(x,x0,x1),fx(z,z0,z1)),'down':(fx(x,x0,x1),1-fx(z,z0,z1))}[d]
    for _ in range(fc.get('rotation',0)//90): s,t2=t2,1-s
    U=uv[0]+(uv[2]-uv[0])*s;V=uv[1]+(uv[3]-uv[1])*t2
    c=im.getpixel((min(im.width-1,max(0,int(U*im.width/16))),min(im.width-1,im.height-1,max(0,int(V*im.width/16)))))
    return c if c[3]>25 else None
def ts(n,T):
    while isinstance(n,str) and n.startswith('#') and n[1:] in T:
        n=T[n[1:]]
        if isinstance(n,dict): n=n.get('sprite')
    return n
import sys
STEP = .04
FIX = '--oprav' in sys.argv
def same(a, b): return a == b or a[0] != 'x' and b[0] != 'x' and sum(abs(i - j) for i, j in zip(a, b)) <= 24
total = 0
for f in sorted(glob.glob('*/src/main/resources/assets/*/models/**/*.json', recursive=True)):
    raw = open(f, encoding='utf8').read(); m = json.loads(raw); E = m.get('elements')
    # own_ a cb sú len pre staré svety.
    if not E or '/own_' in f or '/cb/' in f: continue
    T = m.get('textures', {}); g = collections.defaultdict(list)
    for e in E:
        r = e.get('rotation'); rk = json.dumps(r, sort_keys=True) if r and any(r.get(k) for k in ('angle', 'x', 'y', 'z')) else ''
        for d, fc in e.get('faces', {}).items():
            a, h = AX[d]; o = [k for k in range(3) if k != a]
            lo, hi = [min(e['from'][k], e['to'][k]) for k in o], [max(e['from'][k], e['to'][k]) for k in o]
            g[d, rk].append(dict(at=e['to' if h else 'from'][a], lo=lo, hi=hi, fc=fc, e=e, size=(hi[0] - lo[0]) * (hi[1] - lo[1]), up=0))
    bad = 0
    for (d, _), L in g.items():
        a, h = AX[d]; o = [k for k in range(3) if k != a]
        L.sort(key=lambda q: -q['size'])
        for i, A in enumerate(L):
            for B in L[:i]:
                if abs(A['at'] - B['at']) >= STEP / 2: continue
                w = [min(A['hi'][k], B['hi'][k]) - max(A['lo'][k], B['lo'][k]) for k in (0, 1)]
                if min(w) <= .05: continue
                n, seen = 5, 0
                for q in range(n):
                    for r in range(n):
                        p = [0, 0, 0]
                        for k, c in ((0, q), (1, r)): p[o[k]] = max(A['lo'][k], B['lo'][k]) + w[k] * (c + .5) / n
                        x, y = (col(z['fc'], 0, 0, z['e'], d, T, p, '') for z in (A, B))
                        if x and y and not same(x, y): seen += w[0] * w[1] / n / n
                if seen > .3:
                    bad += seen; A['up'] = max(A['up'], B['up'] + 1)
        if FIX:
            for A in L:
                # Na okraji (−16 až 32) sa už von posunúť nedá, preto ide väčšia plocha dovnútra.
                edge = A['at'] >= 32 - STEP * 3 or A['at'] <= -16 + STEP * 3
                up = A['up'] - max(q['up'] for q in L if abs(q['at'] - A['at']) < STEP / 2) if edge else A['up']
                if up:
                    s = 'to' if h else 'from'
                    A['e'][s][a] = round(A['e'][s][a] + (STEP if h else -STEP) * up, 3)
    if bad:
        total += 1
        if not FIX: print(round(bad, 1), f)
        else: open(f, 'w', encoding='utf8').write(json.dumps(m, ensure_ascii=False, separators=(',', ':')) if '\n ' not in raw else json.dumps(m, ensure_ascii=False, indent=2) + '\n')
print(total, 'modelov', 'opravených' if FIX else 's prekrytím')
sys.exit(1 if total and not FIX else 0)
