"""python3 -I tools/art/prekrytie_tvory.py [--oprav]: kocky tvorov (GeckoLib) s plochami v tej istej rovine a rôznou farbou; oprava menšiu kocku o chlp nafúkne.

Spúšťa sa po každom generátore tvorov.
"""
import sys
FIX = '--oprav' in sys.argv
import json,glob,collections,re,os
from PIL import Image
AX={'west':(0,0),'east':(0,1),'down':(1,0),'up':(1,1),'north':(2,0),'south':(2,1)}
rep=[];notex=0
T={}
for t in glob.glob('*/src/main/resources/assets/*/textures/**/*.png',recursive=True): T.setdefault(os.path.basename(t)[:-4],[]).append(t)
for f in glob.glob('*/src/main/resources/assets/**/*.geo.json',recursive=True):
    n=os.path.basename(f)[:-9]; c=[t for t in T.get(n,[])]
    im=Image.open(c[0]).convert('RGBA') if c else None
    if not im: notex+=1; continue
    raw=open(f,encoding='utf8').read();J=json.loads(raw);worst=0
    for G in J['minecraft:geometry']:
        D=G['description'];k=im.width/D['texture_width'];tot=0
        for b in G['bones']:
            up={}
            g=collections.defaultdict(list)
            for c_ in b.get('cubes',[]):
                r=str(c_.get('rotation',''))+(str(c_.get('pivot','')) if any(c_.get('rotation',[0])) else '');i=c_.get('inflate',0);o=c_['origin'];s=c_['size']
                if not any(c_.get('rotation',[0])): r=''
                lo=[x-i for x in o];hi=[x+y+i for x,y in zip(o,s)]
                uv=c_['uv']
                for d,(a,h) in AX.items():
                    if isinstance(uv,dict):
                        if d not in uv: continue
                        u=uv[d]['uv'];z=uv[d]['uv_size']
                    else:
                        w,H,l=s;U,V=uv
                        u,z={'north':([U+l,V+l],[w,H]),'south':([U+2*l+w,V+l],[w,H]),'east':([U,V+l],[l,H]),'west':([U+l+w,V+l],[l,H]),'up':([U+l,V],[w,l]),'down':([U+l+w,V+l],[w,-l])}[d]
                    g[d,r].append(((hi if h else lo)[a],lo,hi,u,z,id(c_),s[0]*s[1]*s[2]))
            for (d,_),L in g.items():
                a=AX[d][0];oo=[q for q in range(3) if q!=a]
                for x in range(len(L)):
                    for y in range(x):
                        A,B=L[x],L[y]
                        if abs(A[0]-B[0])>.02: continue
                        w=[min(A[2][q],B[2][q])-max(A[1][q],B[1][q]) for q in oo]
                        if min(w)<.05: continue
                        def c2(Q,p):
                            fr=[(p[j]-Q[1][q])/(Q[2][q]-Q[1][q]) for j,q in enumerate(oo)]
                            if a==0: s_,t_=fr[1],1-fr[0]
                            elif a==1: s_,t_=fr[0],fr[1]
                            else: s_,t_=fr[0],1-fr[1]
                            if d in('south','west') : s_=1-s_
                            X=int((Q[3][0]+Q[4][0]*s_)*k);Y=int((Q[3][1]+Q[4][1]*t_)*k)
                            px=im.getpixel((max(0,min(im.width-1,X)),max(0,min(im.height-1,Y))));return px if px[3]>25 else None
                        seen=0
                        for q in range(4):
                            for r in range(4):
                                p=[max(A[1][oo[j]],B[1][oo[j]])+w[j]*(v+.5)/4 for j,v in ((0,q),(1,r))]
                                e,h_=c2(A,p),c2(B,p)
                                if e and h_ and sum(abs(m-n_) for m,n_ in zip(e,h_))>45: seen+=w[0]*w[1]/16
                        tot+=seen
                        if seen>.3:
                            lo_,hi_=(A,B) if (A[6],x)<(B[6],y) else (B,A)
                            up.setdefault(lo_[5],set()).add(hi_[5])
            if FIX and up:
                order={}
                def level(i,deep=0): return 0 if i not in up or deep>12 else 1+max(level(j,deep+1) for j in up[i])
                for c_ in b.get('cubes',[]):
                    if id(c_) in up: c_['inflate']=round(c_.get('inflate',0)+.05*level(id(c_)),3)
        worst+=tot
    if worst>2:
        rep.append((round(worst,1),f))
        if FIX: open(f,'w',encoding='utf8').write(json.dumps(J,ensure_ascii=False,indent=2 if '\n  ' in raw else None,separators=None if '\n  ' in raw else (',',':')))
rep.sort(reverse=True);print(len(rep),'bez textury',notex)
for r in rep[:25]:print(*r)
sys.exit(1 if rep and not FIX else 0)
