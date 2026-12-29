"""python3 tools/art/ludia/prekrytie.py: všetky kombinácie odevu, účesu a tváre, ktoré by v hre preblikávali (spusti po ludia.py)."""
import gzip,struct,io,sys
from PIL import Image
R='economy/src/main/resources/assets/realms_economy/'
f=io.BytesIO(gzip.open(R+'people.bin').read())
u=lambda n,F:struct.unpack('>'+F,f.read(n))
utf=lambda:f.read(u(2,'H')[0]).decode()
w,h=u(4,'HH');N=u(2,'H')[0];P={}
tex=Image.open(R+'textures/entity/people.png').convert('RGBA');px=tex.load();sx=tex.width/w;sy=tex.height/h
for _ in range(N):
    n=utf();cov,hid=u(2,'??');f.read(1+12);b=u(1,'B')[0];f.read(3);m={}
    for _ in range(b):
        bn=utf();c,_,_=u(6,'HHH');qs=[]
        for _ in range(c):
            nm=u(3,'bbb');sl=u(1,'B')[0];cs=[u(10,'hhhHH') for _ in range(4)]
            qs.append((nm,sl,[(a/512,b_/512,c_/512,U/16*sx,V/16*sy) for a,b_,c_,U,V in cs]))
        m[bn]=qs
    P[n]=(cov,hid,m)
def cells(q):
    nm,sl,c=q;ax=max(range(3),key=lambda i:abs(nm[i]));return ax,(nm[ax]>0),c[0][ax]
def op(q,p,ax):
    c=q[2];o=[i for i in range(3) if i!=ax]
    # bilinear: corners 0->1 is u, 0->3 is v
    r=[]
    for i,j in ((0,1),(0,3)):
        d=[c[j][k]-c[i][k] for k in o];L=sum(x*x for x in d) or 1e-9
        r.append(sum((p[t]-c[i][o[t]])*d[t] for t in (0,1))/L)
    s,t=r
    if not(0<s<1 and 0<t<1):return None
    U=c[0][3]+(c[1][3]-c[0][3])*s+(c[3][3]-c[0][3])*t;V=c[0][4]+(c[1][4]-c[0][4])*s+(c[3][4]-c[0][4])*t
    q_=px[min(tex.width-1,int(U)),min(tex.height-1,int(V))];return q_ if q_[3]>25 else None
def clash(A,B,eps=.045):
    out=0
    for a in A:
        xa=cells(a)
        for b in B:
            if a is b:continue
            xb=cells(b)
            if xa[:2]!=xb[:2] or abs(xa[2]-xb[2])>=eps:continue
            o=[i for i in range(3) if i!=xa[0]]
            lo=[max(min(c[k] for c in a[2]),min(c[k] for c in b[2])) for k in o];hi=[min(max(c[k] for c in a[2]),max(c[k] for c in b[2])) for k in o]
            if hi[0]-lo[0]<.05 or hi[1]-lo[1]<.05:continue
            n=8
            for i in range(n):
                for j in range(n):
                    p=(lo[0]+(hi[0]-lo[0])*(i+.5)/n,lo[1]+(hi[1]-lo[1])*(j+.5)/n)
                    ca,cb=op(a,p,xa[0]),op(b,p,xa[0])
                    if ca and cb and (a[1]!=b[1] or ca!=cb): out+=(hi[0]-lo[0])*(hi[1]-lo[1])/n/n
    return out
if __name__=='__main__':
    od=[n for n in P if n.startswith('odev_')];hr=[n for n in P if 'vlas_' in n];fc=[n for n in P if n.startswith('hlava_') and 'vlas_' not in n]
    bad={}
    for n in P:
        for b,q in P[n][2].items():
            c=clash(q,q)/2
            if c>.3:print('VNUTRI',n,b,round(c,1))
    for o in od:
        cov,hid,m=P[o]
        U='kratke fade vlny bob copy cop dredy undercut rovne dvacopy vrkoc pazik mullet polovica ulizane cesar patka culik ustup veniec sivycop chmyri vlk'.split()
        for x in (fc if 1 else [])+([] if hid else hr):
            if cov and 'vlas_' in x and x[11:] not in U: continue
            c=clash(m.get('head',[]),P[x][2].get('head',[]))
            if not cov: c+=clash(m.get('head',[]),P[x][2].get('top',[]))
            if c>.3: bad.setdefault((o),[]).append((x[6:],round(c,1)))
    for k,v in bad.items():print(k,len(v),v[:6])
    for a in hr:
        for x in fc:
            c=clash(sum(P[a][2].values(),[]),P[x][2].get('head',[]))
            if c>.3:print('TVAR/VLASY',a,x,round(c,1))
