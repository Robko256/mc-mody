// Dve dvojice na výber: Afrodita + Ares, Persefona + Hádes. Jednoduchý štýl ako dvojica.js.
const PF={p:'#f4e6da',r:'#de8672',z:'#e2a55a',v:'#b5532e',l:'#ff9d86',k:'#b97a55'},PA={c:'#231d20',t:'#3f353a',r:'#b01c20',b:'#b9762f',l:'#ff4326',k:'#a8704a'},PP={c:'#241318',r:'#c2203a',s:'#e85a72',b:'#ffd3d8',z:'#d8a24a',l:'#ff4a6a',k:'#d9a07c'},PH={c:'#15161b',t:'#2b2d36',s:'#aeb6c2',m:'#e4e9ee',l:'#d5f2ff',k:'#b9a79a'};
/** Tvár pod polmaskou: ľudská brada a ústa, hore maska so svietiacimi očami. */
const polo=(h,k,m,l,o={})=>{tp(h,0,0,0,7.4,7.6,7.2,jm(k));tp(h,0,1.5,3.6,o.u||2.4,.7,.3,jm(o.pery||'#8a3a3a'));tp(h,0,3.2,3.4,8,2.5,.9,jm(m),{w:8.4});for(const s of[-1,1]){tp(h,s*2,3.7,4,2.1,1.1,.3,glow(l),{sx:s*.25});tp(h,s*4.1,3.5,2,.6,2,4,jm(m))}};
const pramen=(h,B,c,w,w2)=>{for(let i=0;i<B.length-1;i++){const t=i/(B.length-1),u=(i+1)/(B.length-1);bar(h,V(...B[i]),V(...B[i+1]),w+(w2-w)*t,w*.8,jm(i%2?c[1]:c[0]),w+(w2-w)*u,w*.7)}};
const zena=(g,c,c3)=>{tp(g,0,12,0,7.6,3.4,4.4,jm(c));tp(g,0,15.2,0,6,3.4,3.8,jm(c),{w:7,d:4.2});tp(g,0,18.4,0,7,4.8,4.4,jm(c3||c),{w:7.8,d:4.2})};
const ruky2=(g,R,x,w,c,k,f)=>[-1,1].forEach((s,i)=>{const a=kon(g,s*x,22.8,0,R[i][0],R[i][1]);tp(a,0,-10,0,w,11,w+.2,jm(c));tp(a,0,-12,0,w-.3,2.4,w-.1,jm(k));f&&f(a,s,i)});
const kvetina=(p,x,y,z,s,c,c3,rx=0)=>{const g=kon(p,x,y,z,rx);for(let i=0;i<5;i++){const e=kon(g,0,0,0,0,i*1.257);tp(e,0,.4*s,0,1.8*s,2.4*s,.7*s,jm(c),{w:1.2*s})}tp(g,0,-.6*s,.3*s,1.2*s,1.2*s,.8*s,glow(c3));return g};
const PAR={
 afrodita(g,o={}){for(const s of[-1,1]){const n=kon(g,s*1.9,12,0,o.krok?s*o.krok:0,s*.03);tp(n,0,-12,0,3.6,12,3.8,jm(o.plet||PF.k));tp(n,0,-12,.3,4,2.6,4.6,jm(PF.z))}zena(g,PF.p,PF.r);tp(g,0,14.8,0,7.2,1.2,4.6,jm(PF.z));
  // sukňa ako vlna: dlhé pásy vzadu, vpredu rozstrih
  for(let i=0;i<11;i++){const u=-.62+i/10*4.38,x=Math.cos(u),z=-Math.sin(u);const e=kon(g,x*3.4,13.6,z*2);e.rotation.set(-z*.0,Math.atan2(x,z),0);const f=kon(e,0,0,0,.3+(i>2&&i<8?.12:0));const l=11.6+(i%2);tp(f,0,-l,0,2.6,l,.8,jm(i%2?PF.p:'#ffe3d6'),{w:1.9});tp(f,0,-l-.9,.1,2.9,1.4,1.1,jm(i%2?PF.r:'#fffaf4'))}
  // čarovný pás Afrodity: žiariaca stuha okolo nej
  {const P=[];for(let i=0;i<=34;i++){const t=i/34,u=-1.9+t*9.2;P.push([Math.cos(u)*(9+t*8+Math.sin(t*9)),6+t*40+Math.sin(u*2)*1.4,Math.sin(u)*(8+t*3)-2])}for(let i=0;i<34;i++){const a=V(...P[i]),b=V(...P[i+1]);bar(g,a,b.clone().lerp(a,-.1),1,4.2-i*.06,jm(i%2?PF.r:'#cf6a58'));bar(g,a.clone().add(V(0,1.5,0)),b.clone().add(V(0,1.5,0)),1.2,.9,glow(PF.l))}}
  ruky2(g,o.ruky||[[.3,-.35],[.3,.35]],4.9,3.2,o.plet||PF.k,o.plet||PF.k,(a,s)=>{tp(a,0,-9.6,0,3.8,2.2,4,jm(PF.z));tp(a,0,-1.6,0,3.9,2.6,4.1,jm(PF.r));if(o.dotyk===s){halo(a,0,-13,1,30,PF.l,.85);tp(a,0,-12.8,0,2.8,.8,3,glow(PF.l))}});
  const h=kon(g,0,23.6,0,-(o.hl||0),0,o.ot||0);polo(h,o.plet||PF.k,PF.p,PF.l,{pery:'#c23a3a'});const c=[PF.v,'#cf6a38'];tp(h,0,5.8,-.6,8.2,2.8,8,jm(PF.v),{w:7,d:6.4});for(const s of[-1,1]){pramen(h,[[s*3.4,7.6,1],[s*5.2,4,.4],[s*5,0,-.4],[s*7,-4.5,.6],[s*5.8,-9.5,1.8],[s*7.4,-14,1.4]],c,3,1.6);pramen(h,[[s*3,7.6,-2],[s*6,3,-3],[s*6.4,-3,-3.4],[s*9,-8,-3],[s*8,-14,-3.4],[s*10,-18,-3]],c,3.6,1.6);pramen(h,[[s*2,7.4,-3],[s*3.2,2,-4.6],[s*2.4,-4,-5],[s*4,-9,-5.4],[s*3,-13,-5]],c,3.6,2)}tp(h,0,-6,-4.6,4.4,13,2.2,jm(PF.v),{w:7});
  for(let i=-2;i<3;i++)tp(h,i*1.7,8-Math.abs(i)*.5,2.4,1.3,1.6+(2-Math.abs(i))*.7,1.3,jm(i%2?PF.z:'#fffaf4'));tp(h,0,5.6,3.9,1.4,1.4,.5,glow(PF.l))},
 ares(g,o={}){nohy(g,PA.c,PA.b,o);tp(g,0,12,0,8.2,5.6,4.6,jm(PA.t),{w:9.2});tp(g,0,17.4,0,9.4,6.6,5.4,jm(PA.b),{w:11,d:5.6});tp(g,-2.5,19.4,2.6,4.6,3.6,.7,jm('#cf8c42'));tp(g,2.5,19.4,2.6,4.6,3.6,.7,jm('#cf8c42'));for(const y of[13.4,15.4])for(const x of[-1.7,1.7])tp(g,x,y,2.2,2.8,1.5,.7,jm(PA.b));tp(g,0,11.4,0,8.8,1.6,5,jm(PA.r));for(let i=0;i<5;i++)for(const z of[-2.5,2.5])tp(g,-3.5+i*1.75,5.4,z,1.5,6.6,.7,jm(i%2?PA.r:PA.c));
  // roztrhaný červený plášť
  for(let i=-3;i<4;i++){const f=kon(g,i*1.7,23.6,-3,-.2-(o.vlaje||0),i*.07),l=[17,21,19,22,18,21,16][i+3];tp(f,0,-l,0,2.1,l,.8,jm(i%2?PA.r:'#8a1418'))}
  ruky2(g,o.ruky||[[.15,-.16],[.15,.16]],6.4,4,o.plet||PA.k,PA.c,(a,s)=>{tp(a,0,-1.6,0,6,4,6,jm(PA.b),{w:5});tp(a,0,-2.2,0,6.4,1,6.4,jm(PA.r));tp(a,0,-9.8,0,4.8,4.4,4.9,jm(PA.b));if(o.zbran===s){const m=kon(a,0,-12,0,o.uhol??-1.45);tp(m,0,-17,0,1.2,40,1.2,jm('#5a3424'));tp(m,0,22,0,3.6,2,1.4,jm(PA.b));tp(m,0,24,0,4.4,9,1.1,jm('#9b979c'),{w:.5});tp(m,0,24.4,.1,1.2,7,1.2,glow(PA.l),{w:.3})}if(o.dotyk===s){halo(a,0,-13,1,30,PA.l,.9);tp(a,0,-13,0,3.4,1,3.6,glow(PA.l))}});
  // korintská prilba s obrovským hrebeňom
  const h=kon(g,0,24,0,-(o.hl||0),0,o.ot||0);tp(h,0,0,0,7.2,7.4,7.2,jm(o.plet||PA.k));tp(h,0,1.3,3.6,2.8,.6,.3,jm('#5a2a24'));tp(h,0,4.6,-.2,8.6,4,8.6,jm(PA.b),{w:8,d:8});tp(h,0,-1,-2,8.6,6,5.4,jm(PA.b));for(const s of[-1,1]){tp(h,s*3.5,-1.2,2.6,1.7,6.4,3.2,jm(PA.b));tp(h,s*1.9,3.2,3.8,2.2,1,.5,glow(PA.l),{sx:s*.3});tp(h,s*2,4.4,4.1,3.6,.9,.6,jm(PA.c),{rz:s*.2})}tp(h,0,1.8,4,1.1,3.6,.7,jm(PA.b));tp(h,0,8.4,-.4,1.8,1.4,9,jm(PA.c));
  for(let i=0;i<11;i++){const a=-.35+i/10*3.0,e=kon(h,0,4.4,-1,0,0);e.rotation.x=-a+1.57-.0;tp(e,0,4.6,0,1.7,8.4-Math.abs(i-5)*.35,2.4,jm(i%2?PA.r:'#d62a28'),{w:1.3,d:3.4})}},
 persefona(g,o={}){const k=o.plet||PP.k;for(const s of[-1,1]){const n=kon(g,s*1.9,12,0,0,s*.03);tp(n,0,-12,0,3.6,12,3.8,jm(PP.c));tp(n,0,-12,.3,4,2.6,4.6,jm(PP.z))}zena(g,PP.c,PP.r);
  // sukňa ako obrátený kvet
  for(const[n,R,l,rx,c,c3,y]of[[9,2.4,12.5,.62,PP.c,'#38161f',13.4],[9,2.6,9.4,.92,PP.r,'#a5182f',14],[7,2.6,6,1.18,PP.s,PP.b,14.6]])for(let i=0;i<n;i++){const e=kon(g,0,y,0,0,0,i/n*6.283+(l%2?.3:0));const f=kon(e,0,0,R,rx);tp(f,0,-l,0,5.6*l/12+1,l,.8,jm(i%2?c:c3),{w:2});tp(f,0,-l-1.3,0,2.4*l/12+.6,1.4,.8,jm(i%2?c:c3),{w:5*l/12+1})}
  tp(g,0,14.4,0,7,1.4,4.8,jm(PP.z));
  // šesť zrniek ako náhrdelník
  for(let i=0;i<6;i++){const x=(i-2.5)*1.15;if(i<(o.zrna??6)){tp(g,x,21.4-(2.6-Math.abs(i-2.5))*.7,2.4,1,1.3,.7,glow(PP.l),{w:.5})}}
  ruky2(g,o.ruky||[[.3,-.4],[.3,.4]],4.9,3.2,k,k,(a,s)=>{for(let i=0;i<3;i++)tp(a,0,-10.6+i*1.5,0,3.7,.8,3.9,jm(i%2?PP.z:PP.c));kvetina(a,s*1.4,-.4,1,1.1,PP.s,PP.l);if(o.dotyk===s){halo(a,0,-13,1,30,PP.l,.8);tp(a,0,-12.8,0,2.8,.8,3,glow(PP.l))}});
  const h=kon(g,0,23.6,0,-(o.hl||0),0,o.ot||0);polo(h,k,PP.c,PP.l,{pery:'#8e1630'});const c=['#1c1014','#33181f'];tp(h,0,5.8,-.6,8.2,2.8,8,jm(c[0]),{w:7,d:6.4});for(const s of[-1,1])pramen(h,[[s*3.6,7.4,.4],[s*4.8,3,0],[s*4.4,-2,-1],[s*5.2,-7,-.4],[s*4.4,-11,.4]],c,2.4,1.4);tp(h,0,-9,-4.6,4,16,2.4,jm(c[0]),{w:7.4});
  // koruna z konárov a kvetov granátovníka
  for(let i=0;i<7;i++){const a=(i-3)*.42,L=i%2?8:5;const e=kon(h,Math.sin(a)*3.2,7.6,1.4,-.15,-a);tp(e,0,0,0,.9,L,.9,jm(PP.z),{w:.4,d:.4});if(i%2)kvetina(e,0,L,0,1.05,i==3?PP.b:PP.r,PP.l);else tp(e,0,L-.4,0,1.3,1.6,1.3,glow(PP.l),{w:.5,d:.5})}},
 hades(g,o={}){nohy(g,PH.c,PH.t,o);tp(g,0,12,0,8,5.6,4.6,jm(PH.c),{w:9});tp(g,0,17.4,0,9.2,6.6,5.2,jm(PH.t),{w:10.6});for(let i=0;i<3;i++)for(const s of[-1,1])bar(g,V(0,21.6-i*2,2.9),V(s*4,22.6-i*2,2.4),.8,.7,jm(PH.s));tp(g,0,11.4,0,8.8,1.5,5,jm(PH.s));
  // dlhý kabát s vysokým golierom, spodok sa mení na dym
  for(let i=0;i<9;i++){const u=.25+i/8*2.64+3.1416,x=Math.cos(u),z=Math.sin(u);const e=kon(g,x*4.8,21.8,z*2.9-.2);e.rotation.y=Math.atan2(x,z);const f=kon(e,0,0,0,.17+(o.vlaje||0)*(Math.abs(i-4)<3?1:.3)),l=20.6-(i%2);tp(f,0,-l,0,3.1,l,.9,jm(i%2?PH.c:PH.t),{w:2.2});tp(f,0,-l,.2,3.3,.8,.9,jm(PH.s))}
  for(const s of[-1,1])tp(g,s*3.4,22.6,-1.6,3.6,6.4,1,jm(PH.t),{sx:s*1.4,w:3});tp(g,0,22.6,-2.6,8,6.6,1,jm(PH.c),{w:10});
  for(let i=0;i<6;i++)if(i<(o.zrna??6))tp(g,-3.1+i*1.25,11.6,2.6,.8,1.1,.5,glow(PP.l));
  ruky2(g,o.ruky||[[.15,-.16],[.15,.16]],6,3.9,PH.c,PH.m,(a,s)=>{tp(a,0,-.8,0,4.9,2.6,5,jm(PH.t));tp(a,s*2,.6,0,2,2.6,4,jm(PH.s),{w:.4,d:1});tp(a,0,-9.6,0,4.5,1.4,4.6,jm(PH.s));if(o.zbran===s){const m=kon(a,0,-12,0,o.uhol??-1.5);tp(m,0,-18,0,1.1,40,1.1,jm(PH.s));tp(m,0,21.6,0,8,1.5,1.5,jm(PH.s));for(const k of[-1,1]){tp(m,k*3.3,22.6,0,1.5,11,1.3,jm(PH.m),{w:.4,sx:-k*.8});halo(m,k*2.8,32,0,8,PH.l,.7)}tp(m,0,20.6,0,2.4,3.4,2.4,glow(PH.l))}if(o.dotyk===s){halo(a,0,-13,1,30,PH.l,.8);tp(a,0,-12.8,0,3,.8,3.2,glow(PH.l))}});
  const h=kon(g,0,24,0,-(o.hl||0),0,o.ot||0);polo(h,o.plet||PH.k,PH.m,PH.l,{pery:'#5a4a4a'});tp(h,0,5.8,-.6,8.2,2.6,8,jm(PH.c),{w:7.4,d:7});tp(h,0,-.6,-3.6,8,8,1.6,jm(PH.c));for(const s of[-1,1])pramen(h,[[s*3.8,7.4,1.6],[s*4.4,4,1.8],[s*4.2,1,1]],[PH.c,PH.t],1.8,1.1);
  // koruna z čiernych hrotov
  for(let i=0;i<9;i++){const u=i/9*6.283+1.5708,x=Math.cos(u),z=Math.sin(u),L=i==0?9:i%2?5:7;const b=V(x*3.8,7.6,z*3.6-.4);bar(h,b,V(x*4.9,8+L,z*4.7-.4),2,1.6,jm(i%2?PH.t:PH.c),.4,.4)}tp(h,0,7.4,3.6,1.6,1.8,.6,glow(PH.l))}
};
Object.assign(DV,PAR);
