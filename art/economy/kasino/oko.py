# Výhoda domu v hrách kasína (presný výpočet, nekonečný balíček): python3 -I oko.py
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
print('Oko: výhoda domu %.2f %%'%(-ev*100))
print('Ruleta: %.2f %%'%(100/37)); print('Kocky (vyšší súčet, 7:7 berie dom): %.2f %%'%(100/36))
