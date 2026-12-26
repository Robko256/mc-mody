// Origin (volavka) a Finis (šakal) – jednoduchý štýl: textúra 1 bod na jednotku, málo veľkých kvádrov, jeden výrazný prvok, tri farby a jedna svietiaca.
const JM={};
const jm=(c,v=.07)=>JM[c+v]??=(()=>{const cv=document.createElement('canvas');cv.width=cv.height=16;const g=cv.getContext('2d'),b=new T.Color(c);let s=7;for(let x=0;x<16;x++)for(let y=0;y<16;y++){s=(s*16807)%2147483647;const k=1-v+2*v*(s%1000)/1000,q=b.clone().multiplyScalar(k);g.fillStyle='#'+q.getHexString();g.fillRect(x,y,1,1)}const t=new T.CanvasTexture(cv);t.magFilter=t.minFilter=T.NearestFilter;t.wrapS=t.wrapT=T.RepeatWrapping;t.colorSpace=T.SRGBColorSpace;return new T.MeshStandardMaterial({map:t,roughness:.9})})();
const O={b:'#f3efe6',t:'#ddd5c4',z:'#e0a83c',l:'#ffd36a',c:'#25222b'},N={b:'#1d1b22',t:'#34313c',s:'#8d8790',r:'#8e1f28',l:'#ff4b3a'};
/** Rameno a noha ako skupina s kĺbom hore; rx dopredu, rz do strany. */
const kon=(p,x,y,z,rx=0,rz=0,ry=0)=>{const g=new T.Group();g.position.set(x,y,z);g.rotation.set(-rx,ry,rz);p.add(g);return g};
const nohy=(g,c,boot,o={})=>{for(const s of[-1,1]){const n=kon(g,s*2.05,12,0,o.krok?s*o.krok:0,s*.03);tp(n,0,-12,0,4,12,4,jm(c));tp(n,0,-12,.3,4.4,3.4,5,jm(boot))}};
const pero=(p,x,y,z,l,c,rz,rx=0)=>{const f=kon(p,x,y,z,rx,rz);tp(f,0,-l,0,2.2,l,.7,jm(c));tp(f,0,-l-.8,0,1.4,1,.7,jm(c));return f};
const DV={
 origin(g,o={}){nohy(g,O.t,O.z,o);tp(g,0,12,0,8,12,4.2,jm(O.b));tp(g,0,11.6,0,8.6,1.6,4.8,jm(O.z));tp(g,0,21,0,8.6,3.2,4.8,jm(O.t));tp(g,0,17.6,2.2,2.2,2.2,.4,glow(O.l));
  // chvostové perá
  for(let i=-1;i<2;i++)pero(g,i*2.4,14,-2.4,13,i?O.b:O.t,i*.12,-.18);
  // ruky s krídlom z troch radov pier
  const R=o.ruky||[[.2,-.5],[.2,.5]];[-1,1].forEach((s,i)=>{const a=kon(g,s*5.6,23,0,R[i][0],R[i][1]);tp(a,0,-10,0,3.8,11.4,4,jm(O.b));tp(a,0,-12.4,0,3.6,2.6,3.8,jm(O.z));if(o.dotyk===s||o.dotyk===2){halo(a,0,-13,1,26,O.l,.8);tp(a,0,-13,0,3,1,3.2,glow(O.l))}
   for(let k=0;k<5;k++){const l=[7,10,13,15,16][4-k];const f=kon(a,s*1.6,-1-k*2.1,-1.6,0,s*(.5+(o.siroko?.75:0)-k*.06));tp(f,0,-l,0,2.6,l,.8,jm(k%2?O.t:O.b));tp(f,0,-l-1,0,1.8,1.2,.8,jm(k>2?O.c:O.b))}});
  // hlava: ľudská brada, maska s dlhým tenkým zobákom, vztýčené perá a slnečný kotúč Bennu
  const h=kon(g,0,24,0,-(o.hl||0),0,o.ot||0),k=jm(o.plet||'#c98f66');tp(h,0,0,0,7,4,7,k);tp(h,0,1.5,3.5,2.4,.6,.3,jm('#7a3f38'));tp(h,0,3.4,0,7.8,4.8,7.8,jm(O.b));for(const s of[-1,1]){tp(h,s*3.8,-1.6,-1.2,1.2,7,5.4,jm(O.b));tp(h,s*2.1,4.6,3.9,2.6,1.5,.4,glow(O.l));bar(h,V(s*.8,5.7,4),V(s*4.1,7.6,3.8),.9,.5,jm(O.c));bar(h,V(s*4,7.2,3.8),V(s*4.1,7.6,-5),.7,1.1,jm(O.c))}tp(h,0,-1.6,-3.6,7.6,8,1.2,jm(O.b));
  bar(h,V(0,4.4,3.6),V(0,2.9,9),1.7,1.8,jm(O.z),1.3,1.2);bar(h,V(0,2.9,9),V(0,1,15),1.3,1.2,jm(O.z),.5,.5);
  for(const[x,y,z]of[[-2.6,17,-7],[0,20,-6],[2.6,17,-7]]){bar(h,V(x*.4,7.6,1),V(x*.8,13,-2),1.7,1.2,jm(O.b));bar(h,V(x*.8,13,-2),V(x*1.3,y,z),1.7,1.2,jm(O.c),.7,.7)}
  for(let i=0;i<16;i++){const u=i/16*6.283;const e=kon(h,Math.cos(u)*9.4,5+Math.sin(u)*9.4,-5,0,u);tp(e,0,-1.95,0,1.6,3.9,1.2,jm(O.z))}halo(h,0,5,-5.6,30,O.l,.35)},
 finis(g,o={}){nohy(g,N.b,N.t,o);tp(g,0,12,0,8,12,4.2,jm(N.b));tp(g,0,11.4,0,8.6,1.8,4.8,jm(N.r));tp(g,0,3.4,2.5,3.6,8.4,.6,jm(N.r));tp(g,0,20,0,9.4,4,5.2,jm(N.t));tp(g,0,17.6,2.2,2.2,2.2,.4,glow(N.l));
  // roztrhaný plášť
  for(let i=-2;i<3;i++){const f=kon(g,i*2.1,23.4,-2.8,-.16-(o.vlaje||0),i*.07),l=[17,21,18,22,16][i+2];tp(f,0,-l,0,2.3,l,.8,jm(i%2?N.t:N.b))}
  const R=o.ruky||[[.1,-.18],[.1,.18]];[-1,1].forEach((s,i)=>{const a=kon(g,s*5.8,23,0,R[i][0],R[i][1]);tp(a,0,-10,0,4,11.4,4.2,jm(N.b));tp(a,0,-.6,0,5.2,2.8,5.4,jm(N.t));tp(a,0,-12.4,0,3.7,2.6,3.9,jm(N.t));tp(a,0,-9,0,4.7,2.4,4.9,jm(N.s));for(let k=0;k<(s>0?4:2);k++)tp(a,s*2.4,-10.4-k*1.9,0,k%2?.7:1.7,1.7,k%2?1.7:.7,jm(N.s));if(o.dotyk===s){halo(a,0,-13,1,30,N.l,.85);tp(a,0,-13,0,3,1,3.2,glow(N.l))}});
  const h=kon(g,0,24,0,-(o.hl||0),0,o.ot||0);tp(h,0,0,0,7.8,7.8,7.6,jm(N.b));tp(h,0,.8,6.4,4,3,6,jm(N.b),{w:3.4});tp(h,0,2.7,9,1.8,1.2,1,jm(N.t));for(const s of[-1,1]){tp(h,s*2.2,4.4,3.8,2.2,1.1,.4,glow(N.l),{sx:s*.2});tp(h,s*2.5,7.4,-.4,2.8,9.4,1.8,jm(N.b),{w:1,sx:s*.8});tp(h,s*2.5,8.2,.6,1.4,6,.3,jm(N.r),{w:.5,sx:s*.5});tp(h,s*4,-2.4,.4,1,8.6,6.6,jm(N.t))}tp(h,0,-2.4,-4,8,8.6,1,jm(N.t))}
};
/** Svetlý kameň, ktorý rastie sám z jedného dotyku. */
const rast=(p,x,y,z,n,f)=>{for(let i=0;i<n;i++){const[a,b,c,s=7]=f(i/n,i);tp(p,x+a,y+b,z+c,s,s,s,jm(i%3?O.b:O.t));if(i>n*.8)tp(p,x+a,y+b+s*.4,z+c+s/2,s*.5,s*.2,.4,glow(O.l))}};
