// Aegis (Aténa, had) a Havoc (Ares, kanec) – jednoduchý štýl z dvojica.js: málo veľkých kvádrov, jeden výrazný prvok, tri farby a jedna svietiaca.
const AE={m:'#ece6da',k:'#a8a196',b:'#b87a3a',d:'#7d4c22',c:'#26222a',l:'#ffd98a'},HV={z:'#2a2628',s:'#4a4346',r:'#9c1f1a',k:'#e9dcc0',b:'#a5642c',l:'#ff5a2a'};
/** Had z článkov po bodoch; posledný je hlava so žltými očami. */
const had=(p,B,w,c,c3)=>{for(let i=0;i<B.length-1;i++){const a=V(...B[i]),b=V(...B[i+1]);bar(p,a,b.clone().lerp(a,-.12),w,w,jm(i%2?c:c3||c))}const h=V(...B[B.length-1]),q=V(...B[B.length-2]),d=h.clone().sub(q).normalize(),e=h.clone().add(d.multiplyScalar(w*1.9));bar(p,h,e,w*1.6,w*1.2,jm(c),w*.9,w*.8);const m=h.clone().lerp(e,.55);for(const s of[-1,1])tp(p,m.x+s*w*.62,m.y,m.z+w*.35,w*.35,w*.35,w*.35,glow(AE.l))};
/** Hlava Medúzy s vlasmi z hadov. */
const meduza=(p,x,y,z,s)=>{const g=new T.Group();g.position.set(x,y,z);g.scale.setScalar(s);p.add(g);for(let i=0;i<9;i++){const a=-.55+i/8*4.24,r=i%2?7.6:6.4;had(g,[[Math.cos(a)*2.8,Math.sin(a)*2.8,0],[Math.cos(a+.18)*5,Math.sin(a+.18)*5,.6],[Math.cos(a-.05)*r,Math.sin(a-.05)*r,1]],1.1,AE.b,AE.d)}tp(g,0,-3.4,0,5.6,6.6,2,jm(AE.m));for(const q of[-1,1]){tp(g,q*1.4,.2,1,1.5,1.1,.5,glow(AE.l));tp(g,q*1.5,1.7,1,2.1,.7,.6,jm(AE.k),{rz:q*.25})}tp(g,0,-2.3,1,2.8,1,.4,jm(AE.c));for(const q of[-1,1])tp(g,q*.9,-2.7,1.2,.6,1.2,.4,jm('#fffdf6'))};
const G2={
 aegis(g,o={}){nohy(g,AE.m,AE.b,o);tp(g,0,12,0,8,12,4.2,jm(AE.m));tp(g,0,17.4,0,8.8,6.6,5,jm(AE.b));for(let r2=0;r2<3;r2++)for(let i=0;i<4;i++)tp(g,-3+i*2+(r2%2?.5:-.3),18+r2*1.9,2.5,1.7,1.7,.4,jm((i+r2)%2?AE.b:AE.d));tp(g,0,11.4,0,8.6,1.6,4.8,jm(AE.b));
  // sukňa z pruhov
  for(let i=0;i<5;i++)for(const z of[-2.4,2.4])tp(g,-3.4+i*1.7,5.6,z,1.5,6.4,.7,jm(i%2?AE.m:AE.k));
  // plášť lemovaný hadmi
  for(let i=-2;i<3;i++){const f=kon(g,i*2,23.6,-2.8,-.14-(o.vlaje||0),i*.06);tp(f,0,-18,0,2.2,18,.8,jm(i%2?AE.k:AE.m));had(f,[[0,-18,0],[(i%2?.8:-.8),-19.8,.4],[0,-21.4,1]],1,AE.b,AE.d)}
  const R=o.ruky||[[.7,-.12],[.15,.2]];[-1,1].forEach((s,i)=>{const a=kon(g,s*5.8,23,0,R[i][0],R[i][1]);tp(a,0,-10,0,3.8,11.4,4,jm(AE.m));tp(a,0,-.8,0,4.8,2.6,5,jm(AE.b));tp(a,0,-10,0,4.4,4.6,4.6,jm(AE.b));tp(a,0,-12.2,0,3.4,2.4,3.6,jm(o.plet||'#a86d45'));
   if(s<0&&!o.bez){const D=kon(a,-2.6,-8,1.6,R[i][0]*-1,0,o.st??-.35);for(let k=0;k<16;k++){const u=k/16*6.283,e=kon(D,Math.cos(u)*8.6,Math.sin(u)*8.6,2,0,u);tp(e,0,-1.9,0,2,3.8,1.6,jm(k%2?AE.b:AE.d))}const q=new T.Mesh(new T.CylinderGeometry(8.4,8.4,1.2,16),jm(AE.d));q.rotation.x=Math.PI/2;q.position.z=1.6;D.add(q);meduza(D,0,0,2.6,.92)}
   if(o.dotyk===s){halo(a,0,-13,1,28,AE.l,.85);tp(a,0,-13,0,3,1,3.2,glow(AE.l))}});
  // korintská prilba, hrebeň z hadov
  const h=kon(g,0,24,0,-(o.hl||0),0,o.ot||0);tp(h,0,0,0,7,7.4,7,jm(o.plet||'#a86d45'));tp(h,0,3.9,-.3,8.4,4.6,8.4,jm(AE.m));tp(h,0,-.6,-1.6,8.4,5,5.6,jm(AE.m));for(const s of[-1,1]){tp(h,s*3,-1.4,3,2.4,5.4,1.6,jm(AE.m),{w:3});tp(h,s*1.9,3,3.7,2.1,1.1,.5,glow(AE.l));tp(h,s*2.2,4.4,4.1,3.6,.8,.5,jm(AE.b),{rz:s*.12})}tp(h,0,1.2,3.9,1.1,4,.8,jm(AE.m));
  for(let i=0;i<9;i++){const a=-.18+i/8*3.5,q=i%2?1:-1,c=Math.cos(a),n=Math.sin(a),R=i%2?12.6:15.2,z=i%2?1.6:-1.6;had(h,[[c*3.6,4.6+n*3.6,z],[c*7+n*1.2*q,4.6+n*7-c*1.2*q,z],[c*10-n*1.3*q,4.6+n*10+c*1.3*q,z+.6],[c*R+n*1.4*q,4.6+n*R-c*1.4*q,z+1.8]],2.1,i%2?AE.d:AE.b,i%2?'#5e3818':AE.d)}},
 havoc(g,o={}){nohy(g,HV.z,HV.b,o);tp(g,0,12,0,9,12,5,jm(HV.z),{w:10.6});tp(g,0,18,0,10.8,5.6,5.8,jm(HV.s));tp(g,0,11.2,0,9.6,2,5.6,jm(HV.b));tp(g,0,3,2.8,4,8.6,.7,jm(HV.r));tp(g,0,3.6,-2.8,7,8,.7,jm(HV.r));tp(g,0,17.6,2.9,2.4,2.4,.5,glow(HV.l));
  for(let i=0;i<4;i++)for(const s of[-1,1])bar(g,V(s*(1.6+i*1.1),22.6-i*.5,3),V(s*(2+i*1.1),19.8-i*.4,3.6),1,.8,jm(HV.k),.3,.3);
  // štetiny od hlavy po pás
  for(let i=0;i<7;i++){const f=kon(g,0,24.4-i*2,-3,-(.9-i*.05),0);tp(f,0,0,0,2.2-i*.12,6.2-i*.5,1.6,jm(i%2?HV.r:'#6e1512'),{w:.6})}
  const R=o.ruky||[[.1,-.22],[.15,.22]];[-1,1].forEach((s,i)=>{const a=kon(g,s*7,23,0,R[i][0],R[i][1]);tp(a,0,-10,0,4.6,11.6,4.8,jm(o.plet||'#8a5636'));tp(a,0,-2,0,6.4,4.4,6.6,jm(HV.s));bar(a,V(s*2.6,1,1.6),V(s*6.4,3.4,2.4),1.7,1.7,jm(HV.k),.4,.4);bar(a,V(s*2.6,1,-1.6),V(s*5.8,3.8,-2.4),1.5,1.5,jm(HV.k),.4,.4);tp(a,0,-9.4,0,5.4,3.6,5.6,jm(HV.b));tp(a,0,-12.8,0,4.4,3,4.6,jm(HV.z));
   if(s>0)for(let k=0;k<4;k++)tp(a,s*2.9,-11-k*2,0,k%2?.8:1.9,1.9,k%2?1.9:.8,jm(HV.b));
   if(o.mec===s){const m=kon(a,0,-12,0,-1.35,0);tp(m,0,-3,0,1.4,7,1.4,jm(HV.b));tp(m,0,4,0,6,1.4,2,jm(HV.b));tp(m,0,5.4,0,4.4,15,1.2,jm('#8a868a'),{w:5.6});tp(m,1.6,5.4,.1,1.2,15,1.3,glow(HV.l),{w:1.6});tp(m,0,20.4,0,5.6,4,1.2,jm('#8a868a'),{w:.6})}
   if(o.dotyk===s){halo(a,0,-13,1,30,HV.l,.85);tp(a,0,-13.4,0,3.6,1,3.8,glow(HV.l))}});
  // prilba z klov, rypák a dva veľké kly
  const h=kon(g,0,24,0,-(o.hl||0),0,o.ot||0);tp(h,0,0,0,7.6,7.4,7.4,jm(HV.z));for(let r2=0;r2<3;r2++){tp(h,0,4.6+r2*1.7,0,9-r2*1.4,1.6,9-r2*1.4,jm(HV.s));for(let i=0;i<6-r2;i++){const x=(i-(5-r2)/2)*1.45;for(const z of[1,-1])tp(h,x,4.7+r2*1.7,z*(4.5-r2*.7),1.05,1.5,.5,jm(HV.k),{w:.6})}for(let i=0;i<5-r2;i++)for(const s of[-1,1])tp(h,s*(4.5-r2*.7),4.7+r2*1.7,(i-(4-r2)/2)*1.6,.5,1.5,1.05,jm(HV.k),{d:.6})}
  tp(h,0,-.2,3.6,4.6,3.8,3.4,jm(HV.s),{w:4,d:2.8});tp(h,0,.4,6.9,4,2.4,.6,jm('#6a4a44'));for(const s of[-1,1]){tp(h,s*1,1,7.3,.8,1,.3,jm(HV.z));tp(h,s*2.4,3.3,3.8,2,1,.4,glow(HV.l),{sx:s*.2});bar(h,V(s*2.6,-.2,5.2),V(s*5.4,.6,7.4),1.8,1.8,jm(HV.k),1.6,1.6);bar(h,V(s*5.3,.4,7.3),V(s*6.2,6,8.2),1.7,1.7,jm(HV.k),.4,.4);tp(h,s*4.4,6.4,-1,1,4,2.6,jm(HV.z),{d:.8,sx:s*1.4})}
  for(let i=0;i<6;i++)tp(h,0,8.4-Math.max(0,i-3)*1.3,3-i*1.7,1.8,5.4-Math.abs(i-2)*.7,1.6,jm(i%2?HV.r:'#6e1512'),{w:.7,sz:-1.2})}
};
/** Kanec na štyroch nohách, posol Area. */
const kanec=(x,z,s,ry)=>{const g=grp(x,0,z,s,ry);for(const a of[-1,1])for(const b of[-1,1])tp(g,a*3,0,b*6,2.4,5,2.6,jm(HV.z));tp(g,0,4.4,-1,8.6,9,16,jm(HV.z));tp(g,0,5,8,7,7.4,6,jm(HV.s));tp(g,0,5.2,12.6,4,3.8,5,jm(HV.s));tp(g,0,5.6,15,4,2.6,.6,jm('#6a4a44'));for(const a of[-1,1]){tp(g,a*2.6,9.4,11,1.3,.9,.4,glow(HV.l));bar(g,V(a*2.2,6,13.6),V(a*4,9.6,15),1.1,1.1,jm(HV.k),.3,.3);tp(g,a*2.8,12,7.6,1.8,3,1.2,jm(HV.z),{w:.6})}for(let i=0;i<8;i++)tp(g,0,12.8,8-i*2.3,1.4,3,1.8,jm(HV.r),{w:.4,sz:-1});return g};
/** Chrám: schody, stĺpy, štít a socha bohyne. */
const chram=(x,z,s=1)=>{const g=grp(x,0,z,s);for(let i=0;i<4;i++)tp(g,0,i*3,-i*2,150-i*7,3,84-i*7,jm(i%2?AE.m:'#ddd5c6'));tp(g,0,12,-30,104,62,3,jm('#8a4a34'));for(const y of[18,60])tp(g,0,y,-28,104,2.4,1,jm(AE.b));for(let i=0;i<6;i++){const x2=[-54,-37,-21,21,37,54][i];tp(g,x2,12,22,11,3,11,jm(AE.m));tp(g,x2,15,22,8,54,8,jm(AE.m),{w:7,d:7});for(const k of[-2.2,0,2.2])tp(g,x2+k,15,26,.8,54,.3,jm(AE.k));tp(g,x2,69,22,11,4,11,jm(AE.m))}tp(g,0,73,-4,122,8,64,jm(AE.m));for(let i=0;i<14;i++)tp(g,-55+i*8.5,74.4,28.4,4,5.2,.8,jm(i%2?AE.b:'#8a3a2a'));for(let i=0;i<8;i++)tp(g,0,81+i*3,-4,126-i*15.6,3,66,jm(i%2?'#ddd5c6':AE.m));meduza(g,0,89,30,1.25);for(const s2 of[-1,1])had(g,[[s2*48,82.6,30],[s2*38,84,31],[s2*30,83,30],[s2*20,86.6,31]],2.4,AE.b,AE.d);return g};
Object.assign(DV,G2);
