# Výhoda domu v rulete a blackjacku a čo spraví šťastie (presný výpočet, nekonečný balíček): python3 -I oko.py
from functools import lru_cache
C=[(v,1/13) for v in range(2,10)]+[(10,4/13),(11,1/13)]
def add(t,s,c):
    t+=c; s+=c==11
    while t>21 and s: t-=10; s-=1
    return t,s
@lru_cache(None)
def dealer(t,s):
    if t>=17: return {min(t,22):1.0}
    r={}
    for c,p in C:
        for k,q in dealer(*add(t,s,c)).items(): r[k]=r.get(k,0)+p*q
    return r
def dist(up): # krupiér bez Oka (Oko sa skontroluje hneď)
    r={}; w=0
    for c,p in C:
        if (up,c) in((10,11),(11,10)): continue
        w+=p
        for k,q in dealer(*add(*add(0,0,up),c)).items(): r[k]=r.get(k,0)+p*q
    return {k:v/w for k,v in r.items()},1-w
@lru_cache(None)
def best(t,s,up):
    d=D[up][0]; st=sum(p*(1 if k==22 or k<t else -1 if k>t else 0) for k,p in d.items())
    hit=0
    for c,p in C:
        n=add(t,s,c); hit+=p*(-1 if n[0]>21 else best(*n,up))
    return max(st,hit)
D={u:dist(u) for u,_ in C}
ev=0
for u,pu in C:
    nat=D[u][1]
    for a,pa in C:
        for b,pb in C:
            t,s=add(*add(0,0,a),b); oko=a+b==21
            ev+=pu*pa*pb*((1-nat)*(1.5 if oko else best(t,s,u))+nat*(0 if oko else -1))
print('Blackjack: výhoda domu %.2f %%'%(-ev*100))
print('Ruleta: %.2f %%'%(100/37))
# Šťastie a smola: každý stupeň posunie návratnosť o 2 body, šanca sa dopočíta z výplaty.
for meno,b in(('smola II',-4),('smola I',-2),('bez účinku',0),('šťastie I',2),('šťastie II',4)):
    r=36/37*100+b; print(f'{meno}: ruleta vráti {r:.1f} %, červená {r/2:.2f} %, číslo {r/36:.2f} %, automat vráti {92+b} %')
# Koľko zatočení po 1 € vydrží priemerný človek so 100 € (Waldova rovnosť).
for r in(60,80,92,97,99): print(f'automat {r} %: 100 € vydrží v priemere {100/(1-r/100):.0f} zatočení')
# 16 proti kráľovi: koľko zo 100 vyhrá, kto stojí, a kto potiahne raz a potom hrá najlepšie.
@lru_cache(None)
def vyhra(t,s,up,tah=False):
    d=D[up][0]; st=sum(p for k,p in d.items() if k==22 or k<t); re=d.get(t,0)
    def ho(): 
        w=e=0
        for c,p in C:
            n=add(t,s,c)
            if n[0]<=21: a,b=vyhra(*n,up); w+=p*a; e+=p*b
        return w,e
    if tah: return ho()
    a=sum(p*(1 if k==22 or k<t else -1 if k>t else 0) for k,p in d.items())
    return (st,re) if a>=best(t,s,up)-1e-12 else ho()
d=D[10][0]; print('16 proti K: stáť vyhrá %.1f zo 100; ťahať vyhrá %.1f, vráti stávku %.1f'%(100*d[22],*(100*x for x in vyhra(16,0,10,True))))
# Poker: A♦ K♣ na stole A♠ K♥ 10♦ 4♣ proti dvom náhodným hráčom.
import random; from collections import Counter
def sila(h):
    c=Counter(v for v,_ in h); r=sorted(c,key=lambda v:(-c[v],-v)); f=[v for v,s in h if Counter(x for _,x in h)[s]>=5]
    def post(V):
        V=set(V)|({1} if 14 in V else set()); return max((t for t in V if all(t-i in V for i in range(5))),default=0)
    n=sorted(c.values(),reverse=True)+[0]; st=post(c)
    if f and post(f): return 8,post(f)
    if n[0]==4: return 7,r[0],max(v for v in c if v!=r[0])
    if n[0]==3 and n[1]>=2: return 6,r[0],r[1]
    if f: return (5,*sorted(f,reverse=True)[:5])
    if st: return 4,st
    if n[0]==3: return (3,*r[:3])
    if n[0]==2 and n[1]==2: return 2,r[0],r[1],max(v for v in c if v not in r[:2])
    return (1,*r[:4]) if n[0]==2 else (0,*r[:5])
random.seed(7); ja=[(14,2),(13,3)]; stol=[(14,0),(13,1),(10,2),(4,3)]; B=[(v,s) for v in range(2,15) for s in range(4) if (v,s) not in ja+stol]; N=40000; w=0
for _ in range(N):
    x=random.sample(B,5); b=stol+x[:1]; m=sila(ja+b); w+=all(m>sila(x[i:i+2]+b) for i in(1,3))
print('Poker: vyhrá %.0f zo 100'%(100*w/N))
