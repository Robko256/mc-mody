import{S,cam,light,grad,done,at,wisps,rn,reseed,hsh,P,G,T,q}from'./lib.js';import{folk,icon,thread,ghost}from'./mind.js';
import{mask}from'./founder.mjs';import*as F from'./founder.mjs';import{insect}from'./insects.mjs';
const k=q.get('k'),ink=q.get('i')||'';reseed(6);const s0=.036;
const put=(m,x,z,ry=0,s=s0,y=.5)=>{S.add(at(m,x,y,z,ry,0,0,s));return m};
// vox -> G
const cv=(g,o={})=>{const n=new G();for(const v of g.m.values())n.set(v.x,v.y,v.z,v.c,'flat',v.o);return n.mesh({range:6,la:.5,v:.05,...o})};
export const parts=(ps,o)=>{const r=new T.Group();r.by={};for(const p of ps){const h=new T.Group(),m=cv(p.g,o);h.position.set(...p.pivot);m.position.set(...p.pivot.map(v=>-v));h.add(m);r.add(h);r.by[p.name]=h}return r};
const bug=(kind,i,x,y,z,s,ry=0,up=.5,rx=.5,own=true)=>{const o=parts(insect(kind,i,own),{light:0});for(const n in o.by)if(n!='body')o.by[n].rotation.z=(n.endsWith('_l')?1:-1)*(up-(n[0]=='h'?.12:0));S.add(at(o,x,y,z,ry,rx,0,s));o.traverse(m=>{if(m.isMesh){m.castShadow=false}});return o};
const INK={strach:'#9a4dff',pokoj:'#ff5cc0',hnev:'#9a4dff',nadsenie:'#ff5cc0'};const IC=INK[ink]||'#9a4dff';
// noviny: titulna strana smerom k +z
export const paper=(c,w=26,h=34)=>{const g=new G(),W=w>>1;for(let x=-W;x<W;x++)for(let y=0;y<h;y++){let a='#efe9d8',m=0;const Y=h-1-y,e=x==-W||x==W-1||y==0||Y==0;if(!e){if(Y>=2&&Y<=5&&Math.abs(x+.5)<W-3)a='#2a2226';else if(Y>=8&&Y<=17&&x<W-2&&x>=-W+2){a=c||'#8a4a3a';m=c?1:0;if(Math.abs(x+.5)+Math.abs(Y-12.5)*1.3<4)a='#efe9d8',m=0}else if(Y>=20&&Y%3==0&&Math.abs(x+.5)>1&&Math.abs(x+.5)<W-2)a='#8d867a'}g.set(x,y,0,a,'flat',m);g.set(x,y,-1,y%3==1&&!e?'#b8b0a0':'#e2dac6')}return g.mesh({range:5,la:.35,light:c?1:0,v:.02})};
const reader=(n,x,z,ry,c,o={})=>{const f=folk(n,{ra:-1.15,la:-1.15,rz:.18,lz:-.18,hx:.16,...o});const p=paper(c);p.scale.setScalar(.5*(n=='dieta'?.66:1));const b=n=='dieta'?.66:1;f.add(at(p,0,(82-17)*.5*b,46*.5*b,0,-.2,0,.5*b));return put(f,x,z,ry)};
const floor=(a,b,X,Z)=>{const g=new G();for(let x=-X;x<=X;x++)for(let z=-Z;z<=Z;z++){g.set(x,0,z,(x+z)&1?a:b,'cob');g.set(x,-1,z,'#22202a','rock')}S.add(g.mesh())};
const house=(X,Z,w,h,wl,rf,ry=0,lit=1,shut=0)=>{const g=new G();g.box(-w,0,-6,w,h,6,(x,y,z)=>x%6==0||y%9==0?'#4a3220':wl,'plank');for(let i=0;i<w+2;i++)g.box(-w-1+i,h+1+i,-7,w+1-i,h+1+i,7,rf,'roof');for(const x of[-w+3,w-5])for(const y of[4,13])if(y+4<h){g.box(x,y,7,x+2,y+4,7,shut?'#5a3b22':lit?'#ffcf80':'#20262c',shut?'plank':'flat',lit&&!shut?3:0)}g.box(-2,0,7,2,7,7,'#4a2f1c','plank');S.add(at(g.mesh({range:8}),X,.5,Z,ry,0,0,.17))};
// stanok KURIER
const FO={K:['#..#','#.#.','##..','#.#.','#..#'],U:['#..#','#..#','#..#','#..#','####'],R:['###.','#..#','###.','#.#.','#..#'],I:['#','#','#','#','#'],É:['..#.','####','#...','###.','#...','####'],E:['####','#...','###.','#...','####']};
const stand=(x,z,s=.09,ry=0,c)=>{const g=new G();g.box(-22,0,-7,22,12,7,(x,y,z)=>x%8==0||y==12?'#5a3b22':'#7a5230','plank');g.box(-24,13,-9,24,14,9,'#8a6238','plank');for(const X of[-23,22])for(const Z of[-8,7])g.box(X,14,Z,X+1,44,Z+1,'#4a2f1c','wood');g.box(-22,14,-8,22,43,-8,'#6b4426','plank');
 for(let X=-27;X<=27;X++)for(let i=0;i<22;i++){const y=48-Math.round(i*.42);g.set(X,y,-10+i,((X+30)>>2)&1?'#22365c':'#f0e6d0','cloth');if(i==21&&(X+30)%4<3)g.box(X,y-3,12,X,y-1,12,((X+30)>>2)&1?'#22365c':'#f0e6d0','cloth')}
 g.box(-19,49,1,19,59,3,'#c9983a','flat',2);g.box(-18,50,3,18,58,4,'#1a2a4a');let X=-15;for(const l of['K','U','R','I','É','R']){const L=FO[l],u=L.length-5;L.forEach((r,j)=>[...r].forEach((q,i)=>q=='#'&&g.box(X+i,56-j+u,5,X+i,56-j+u,5,'#ffdf80','flat',3)));X+=L[0].length+2}
 const m=g.mesh({range:8});const o=new T.Group();o.add(m);
 for(let i=0;i<4;i++){const p=paper(c,20,26);o.add(at(p,-16.5+i*11,1.2,8.2,0,0,0,.42))}for(let i=0;i<5;i++){const st=new G();const n=3+(i*2)%3;for(let j=0;j<n;j++)st.box(-4+(j%2),j,-5,3+(j%2),j,4,j%2?'#d8d0bc':'#efe9d8');if(1){st.box(-3+((n-1)%2),n-1,-4,2,n-1,-1,c||'#8a4a3a','flat',c?1:0)}o.add(at(st.mesh({range:4,la:.4}),-18+i*9,15.5,1,0,0,0,1))}
 for(let i=0;i<4;i++)o.add(at(paper(c,20,26),-16.5+i*11,24,-6.8,0,0,0,.45));S.add(at(o,x,.5,z,ry,0,0,s));return o};
const founder=(x,y,z,s,ry=0,ra=-1.2)=>{const o=parts(mask(),{range:7,la:.7});window.NM=Object.keys(o.by);if(o.by.arm_r)o.by.arm_r.rotation.x=ra;S.add(at(o,x,y,z,ry,0,0,s));return o};
const lampPost=(x,z)=>{const g=new G();g.box(-1,0,-1,0,30,0,'#2b2a30','flat',2);g.box(-3,30,-3,2,36,2,(a,b,c)=>Math.abs(a+.5)>2&&Math.abs(c+.5)>2||b==30||b==36?'#2b2a30':'#ffd890','flat',0);g.box(-2,31,-2,1,35,1,'#ffd890','flat',3);S.add(at(g.mesh({range:9}),x,.5,z,0,0,0,.09));const l=new T.PointLight('#ffb870',7,8);l.position.set(x,3.6,z+.4);S.add(l)};
let C=[30,[0,5,16],[0,2,0]];
if(k=='hero'){light({key:'#c9b8ff',ki:1.7,kp:[-10,18,14],ri:2.6,rim:'#b27cff',rp:[12,9,-14],span:17,ff:0,ai:1.35,amb:'#8f82b8'});grad('#07040f','#2a1650','#0a0614');floor('#4a4458','#3c374a',19,8);
 [[-14.5,-5.6,8,16,'#cbb892','#5b3a8a'],[-10,-6.6,8,21,'#b9a684','#3b3f78'],[10,-6.6,8,20,'#d6c6a4','#3b3f78'],[14.5,-5.6,8,16,'#cbb892','#5b3a8a']].forEach(([x,z,w,h,a,b])=>house(x,z,w,h,a,b,-x*.03));
 stand(0,-.4,.105,0,'#9a4dff');founder(0,5.1,-3.2,.05,0,-.9);for(const[x,c,i]of[[-3,'#c79bff',26],[3,'#ffffff',22],[0,'#e6d2ff',16]]){const l=new T.PointLight(c,i,9);l.position.set(x,9.5,.8);S.add(l)}
 const pl=new G();pl.box(-22,0,-8,22,46,6,(x,y,z)=>y%12==0||y==46?'#3a3150':'#241d36','brick');for(const x of[-22,20])pl.box(x,0,6,x+2,48,8,'#6f6788','pol');S.add(at(pl.mesh(),0,.5,-3.6,0,0,0,.1));
 const R=[['stary',-8.6,1.2,.45],['zena',-6,2.6,.3],['kupec',-3.4,3.2,.12],['ucenec',3.4,3.2,-.12],['kovac',6,2.6,-.3],['straz',8.6,1.2,-.45]];
 R.forEach(([n,x,z,r],i)=>{reader(n,x,z,r,'#9a4dff',{eye:'tyrk'});thread([Math.sin(r)*.9+x,2.1,z+.7],[Math.sign(x)*.5,7.5,-.2],2.5-Math.abs(x)*.12,'#c79bff',.032,170)});
 [[-4.4,8.6,-2,0],[4.6,8.4,-2,3],[-7.5,6.6,-1,5],[7.6,6.9,-1,1],[-2.9,9.6,-2.6,2],[3,9.7,-2.6,4],[-11,8.6,-3,0],[11,8.8,-3,3]].forEach(([x,y,z,i],j)=>bug('moth',i,x,y,z,.045,x*.12,.55,.9));
 wisps(120,()=>[(rn()-.5)*34,rn()*13,-5+rn()*9,.7],.05,'#e0c8ff');C=[34,[0,5.2,19],[0,5.1,0]]}
if(k=='trh'){const N=ink=='strach',H=ink=='hnev',J=ink=='nadsenie',A=ink=='pokoj',Z=!ink;
 light(N?{key:'#c0b4ee',ki:2.5,kp:[-10,18,14],ri:2.8,rim:'#9a4dff',rp:[12,9,-14],span:15,ff:0,ai:1.9,amb:'#8f82c0'}:H?{key:'#ffb08a',ki:2.4,kp:[-10,14,14],ri:2.4,rim:'#ff5a3a',rp:[12,9,-14],span:15,ff:0,ai:1.2,amb:'#a87a70'}:J?{key:'#ffe6b0',ki:3.3,kp:[-10,18,14],ri:2,rim:'#ffc04a',rp:[12,9,-14],span:15,ff:0,ai:1.7,amb:'#c8bfa0'}:{key:'#fff0e8',ki:3,kp:[-10,18,14],ri:2,rim:A?'#ff9ad4':'#cfe0ff',rp:[12,9,-14],span:15,ff:0,ai:1.7,amb:A?'#d0b4cc':'#b8c0cc'});
 N?grad('#07040f','#2a1650','#0a0614'):H?grad('#2a0c0c','#a8432c','#2a0c0c'):J?grad('#5fa2d8','#f6dc9a','#d9b060'):A?grad('#8fb0e0','#f4bcd8','#c890b0'):grad('#7ab0e0','#cfe4f2','#a0b8c8');
 floor(N?'#4a4458':'#8a8580',N?'#3c374a':'#787370',13,7);[[-8.4,-4.6,9,17,'#cbb892','#a8483a'],[8.6,-4.6,9,17,'#b9a684','#3b5688']].forEach(([x,z,w,h,a,b])=>house(x,z,w,h,a,b,-x*.03,1,N));
 // banka v strede
 {const g=new G();g.box(-26,0,-10,26,6,12,'#c9c2b4','pol');g.box(-24,6,-10,24,40,4,'#ded7c8','brick');for(let i=0;i<5;i++)g.box(-23+i*11,6,7,-20+i*11,36,10,'#f0eadc','chis');g.box(-26,37,-10,26,41,12,'#c9c2b4','pol');for(let i=0;i<9;i++)g.box(-26+i*3,42+i,-8,26-i*3,42+i,11,'#b8b0a0','flat');g.box(-4,6,4,4,24,5,N?'#3a2a1c':'#6b4426','plank');if(!N)g.box(-3,8,6,3,22,6,'#ffcf80','flat',3);else for(const y of[10,16,22])g.box(-7,y,6,7,y+1,6,'#4a3220','wood');g.ell(0,46,11,3,3,1.5,'#e3bd55','flat',2);S.add(at(g.mesh({range:8}),0,.5,-4.6,0,0,0,.115))}
 const st=stand(-5.6,-.4,.075,.35,ink?IC:0);
 const pose=(n,x,z,r,o)=>put(folk(n,o),x,z,r);
 if(Z){reader('kupec',-2.6,2.2,.2);reader('zena',5.6,2.4,-.35);pose('kovac',2.4,.6,-.5,{});pose('straz',4.2,-.6,-.2,{});pose('stary',-.4,.2,.6,{});pose('dieta',1.2,2.6,0,{smile:1})}
 if(N){reader('kupec',-2.9,2,.25,IC,{eye:'open'});pose('zena',6.4,1.8,1.25,{ra:.7,la:-.8,rz:-.2});pose('dieta',7.6,2.4,1.25,{ra:-.7,la:.7});pose('stary',1,2.8,.1,{kneel:1,ra:-2.5,la:-2.5,rz:.35,lz:-.35});pose('kovac',4.4,-.4,2.6,{ra:-1.9,la:-1.9});pose('straz',-.4,-1.2,.1,{hold:0,ra:-.9})}
 if(H){[['kovac',-1.8,1.7,2.9],['kupec',.2,2.3,3.1],['ucenec',2.2,1.8,3.35],['stary',-.9,.2,3],['zena',1.3,.3,3.2]].forEach(([n,x,z,r],i)=>pose(n,x,z,r,{ra:-2.7,la:i%2?-2.4:-.2,rz:-.2}));reader('dieta',-3.6,3,.3,IC);pose('straz',-2.6,-1.1,.2,{ra:-1.4,la:-.3,hold:'kopija'});pose('straz',2.7,-1.1,-.2,{ra:-1.4,la:-.3,hold:'kopija'})}
 if(J){[['kupec',0,-.6],['zena',.5,.7],['kovac',1.3,1.9],['ucenec',2.6,2.8],['stary',4.2,3.2]].forEach(([n,x,z],i)=>pose(n,x,z,3.3+i*.14,{ra:i%2?-.3:-1.2,la:i%2?-1.1:0}));reader('straz',-2.7,2.4,.25,IC);pose('dieta',6.4,1.8,-.4,{ra:-2.8,la:-2.8,rz:-.3,lz:.3,smile:1});for(let i=0;i<9;i++)S.add(at(icon('minca'),-1.5+rn()*8,3.4+rn()*2.6,rn()*3-1,rn()*3,0,0,.017))}
 if(A){reader('kupec',-2.6,2.2,.2,IC,{smile:1});pose('zena',2.2,1.7,.75,{smile:1,ra:-1.1});pose('kovac',3.9,1.8,-.8,{ra:-1.1});pose('stary',-.2,.4,.3,{smile:1,ra:-2.6});pose('dieta',.8,2.9,.2,{smile:1,ra:-2.8,la:-2.8,rz:-.3,lz:.3});pose('straz',5.9,-.2,-.3,{});}
 if(ink){const kd=A||J?'butterfly':'moth';[[-4,5.4,1.5,0],[-1.2,6.2,-.5,3],[2.6,5.6,.5,5],[6.4,5.2,0,1]].forEach(([x,y,z,i])=>{const b=bug(kd,i,x,y,z,.03,x*.1,.6,.8);if(0)b.traverse(m=>{if(m.isMesh){const c=m.geometry.attributes.color,t=new T.Color(IC);for(let j=0;j<c.count;j++){const v=Math.max(c.getX(j),c.getY(j),c.getZ(j));c.setXYZ(j,t.r*v*1.3,t.g*v*1.3,t.b*v*1.3)}}})});wisps(60,()=>[(rn()-.5)*22,rn()*8,-3+rn()*7,.7],.045,IC)}
 C=[32,[0,4.6,17],[0,3.35,0]]}
if(k=='lis'){light({key:'#d8c8ff',ki:1.3,kp:[-8,14,12],ri:3,rim:'#b27cff',rp:[10,8,-10],span:12,ff:0,ai:1.1,amb:'#8f82b8'});grad('#06030c','#160c2a','#06030c');
 {const g=new G();for(let x=-60;x<=60;x++)for(let z=-30;z<=50;z++)g.set(x,-1,z,(x>>3)+(z>>3)&1?'#2a2238':'#1f192c','tile');g.box(-60,0,-31,60,80,-30,'#2c2440','brick');for(const X of[-44,-22,22,44]){g.box(X-3,0,-30,X+3,80,-27,'#7d7596','chis');}
  for(const X of[-33,33])for(let y=22;y<66;y++)for(let x=-7;x<=7;x++){if(y>56&&Math.abs(x)>7-(y-56)*.75)continue;const e=Math.abs(x)==7||y==22||(y>56&&Math.abs(x)>6-(y-56)*.75)||x==0||y%11==0;g.set(X+x,y,-29,e?'#4a4260':((x+y)>>2)&1?'#7a35e0':'#5a22b8','flat',e?0:1)}S.add(at(g.mesh({range:12,la:.9}),0,.5,-1.5,0,0,0,.09))}
 {const g=new G(),B='#1c1724',ST='#b9b0cc';// ram
  for(const X of[-24,19]){g.box(X,0,-6,X+5,66,5,(x,y,z)=>x==X||x==X+5?ST:B,'pol',2);g.box(X-2,0,-9,X+7,5,8,'#3a3150','chis')}g.box(-28,66,-8,28,74,7,(x,y)=>y==66||y==74?ST:B,'pol',2);for(let i=0;i<5;i++)g.box(-18+i*3,75+i*2,-6,18-i*3,76+i*2,5,i%2?ST:'#2c2440','pol',2);
  // krystal hore
  for(let y=0;y<16;y++){const r=y<5?y*.7+1:(16-y)*.36+.4;g.box(-Math.round(r),85+y,-Math.round(r),Math.round(r),85+y,Math.round(r),y%5==0?'#e6d2ff':'#9a4dff','flat',1)}
  // skrutka + kridla mory ako paka
  g.box(-3,40,-3,2,66,2,(x,y)=>y%4<2?'#e0d8f0':'#8d85a6','flat',2);g.box(-16,36,-9,15,40,8,ST,'pol',2);g.box(-15,34,-8,14,35,7,'#2c2440');
  for(const s of[-1,1])for(let i=0;i<20;i++){const hh=Math.round(7*Math.sin((i+3)/23*3.14)+2);for(let y=-hh;y<=hh;y++){const e=Math.abs(y)>=hh-1||i==19;g.set(s*(4+i),52+Math.round(i*.45)+y,6,e?ST:(i>8&&i<14&&Math.abs(y)<3)?'#ffd6f0':'#7a35e0','flat',e?2:1);}}
  // stol
  g.box(-22,14,-10,21,18,26,(x,y)=>y==18?'#3a3150':'#241d30','pol');for(const X of[-20,17])g.box(X,0,18,X+3,14,21,ST,'pol',2);g.box(-13,19,-6,12,20,20,'#efe9d8');
  S.add(at(g.mesh({range:9,la:.8}),0,.5,-.5,0,0,0,.085));const p=paper('#9a4dff',26,30);S.add(at(p,0,.5+21*.085,1.45,0,-1.5,0,.085))}
 // kalamar s atramentom, mora v nom
 {const g=new G();for(let y=0;y<15;y++){const r=y<2?9:y<11?11-Math.max(0,3-y):9.6;for(let x=-12;x<=12;x++)for(let z=-12;z<=12;z++){const d=Math.hypot(x,z);if(d<=r&&(d>r-2||y<2))g.set(x,y,z,y==2||y==10?'#b9b0cc':y>4&&y<8&&Math.round(Math.atan2(z,x)*6)%3==0?'#9a4dff':'#3a3150','flat',y>4&&y<8&&Math.round(Math.atan2(z,x)*6)%3==0?1:2)}}for(let x=-8;x<=8;x++)for(let z=-8;z<=8;z++)if(x*x+z*z<66)g.set(x,14,z,'#a35cff','flat',1);for(let i=0;i<60;i++){const a=i/60*6.283;g.box(Math.cos(a)*9.6,14,Math.sin(a)*9.6,Math.cos(a)*9.6,15,Math.sin(a)*9.6,'#b9b0cc','flat',2)}S.add(at(g.mesh({range:9}),-3.3,.5,2.3,0,0,0,.085))}
 thread([-3.3,1.9,2.3],[-.6,2.5,1.5],1.1,'#c79bff',.05,70);bug('moth',0,-3.3,2.75,2.3,.032,.5,.75,.7);
 // stohy novin
 for(const[x,z,n]of[[2.2,3.1,9],[5.6,-.2,18],[-5.1,.2,15]]){const g=new G();for(let j=0;j<n;j++)g.box(-9+(j%3==1),j,-7,8+(j%3==1),j,6,j%2?'#cfc6b0':'#efe9d8');g.box(-1,0,-8,1,n-1,-8,'#7a35e0');g.box(-1,0,7,1,n-1,7,'#7a35e0');g.box(-1,n,-8,1,n,7,'#7a35e0');S.add(at(g.mesh(),x,.5,z,.2,0,0,.075))}
 // sušiace sa výtlačky
 {const g=new G();g.box(-62,0,0,62,0,0,'#6b6480');S.add(at(g.mesh(),0,6.35,-2.6,0,0,0,.085));for(const x of[-5.6,-4.2,4.2,5.6]){S.add(at(paper('#9a4dff',20,26),x,5,-2.5,0,0,0,.052))}}
 founder(3.6,.5,.9,.036,-.7,-1.0);for(const[x,y,z,c,i]of[[2,3.6,4,'#fff',14],[5.6,3,2.6,'#c79bff',16],[-4,3,4.6,'#d8c8ff',12]]){const l=new T.PointLight(c,i,8);l.position.set(x,y,z);S.add(l)}
 bug('moth',3,-2.2,4.9,.6,.028,-.4);bug('moth',5,2.1,5.4,1,.028,.5);wisps(70,()=>[(rn()-.5)*12,rn()*7,-2+rn()*5,.7],.035,'#e0c8ff');const l=new T.PointLight('#9a4dff',14,9);l.position.set(0,3.5,2.6);S.add(l);
 C=[37,[.8,4.6,15.2],[0,4.25,0]]}
if(k=='posol'){light({key:'#a89adf',ki:1.6,kp:[-10,18,14],ri:2.8,rim:'#b27cff',rp:[12,9,-14],span:16,ff:0,ai:1,amb:'#7a6cab'});grad('#06030c','#2a1650','#120a22');
 [[-9,-3,8,15],[-5.4,-5,8,20],[-1.2,-4,8,13],[3.6,-5,8,18],[8,-3,9,15],[-7,1.4,8,8],[6.6,2,9,8]].forEach(([x,z,w,h],i)=>house(x,z-1,w,h,['#a89878','#b9a684'][i%2],['#4a3278','#33376a'][i%2],-x*.02,i%3!=1));floor('#3a3550','#2f2a42',14,7);
 {const g=new G();for(let x=-13;x<=13;x++)for(let y=-13;y<=13;y++)if(x*x+y*y<170)g.set(x,y,0,(x*3+y*5)%17==0?'#cbbfe6':'#efe6ff','flat',1);S.add(at(g.mesh({light:0}),6.4,9.6,-12,0,0,0,.13))}
 const drop=(kd,i,x,y,z,s,ry)=>{bug(kd,i,x,y,z,s,ry,.6,.35);const g=new G();for(let a=-14;a<=14;a++)for(let y=-4;y<=4;y++)for(let z=-4;z<=4;z++){const d=Math.hypot(y,z);if(d<=4.3)g.set(a,y,z,Math.abs(a)<2?'#9a4dff':Math.abs(a)==14?(Math.round(d)%2?'#8d867a':'#efe9d8'):(a+20)%4==0&&y%2==0?'#a79f90':'#efe9d8')}g.box(-1,-5,-4,1,-3,4,'#c79bff','flat',1);for(const u of[-6,6])g.line([[u,3,0],[u*.3,14,0]],.4,'#6b6480');S.add(at(g.mesh({range:5,la:.5}),x,y-s*19,z,ry+.25,0,.1,s*1.15))};
 drop('moth',4,-.4,5.9,3.2,.1,.2);drop('moth',2,-6.6,7.4,-.5,.045,-.2);drop('moth',5,5.8,6.6,0,.045,.35);drop('moth',1,2.6,8.4,-3,.03,0);wisps(90,()=>[(rn()-.5)*26,1+rn()*10,-5+rn()*8,.7],.05,'#e0c8ff');C=[36,[0,5.2,14.5],[0,4.6,0]]}
if(k=='ja'){light({key:'#e6dcff',ki:2.6,kp:[-6,12,12],ri:4,rim:'#b27cff',rp:[8,8,-10],span:8,ff:0,ai:1.5,amb:'#8f82b8'});grad('#07040f','#2a1650','#0a0614');founder(0,.5,0,.055,.3,-.35);{const l=new T.PointLight('#e6d2ff',30,9);l.position.set(1.5,6.5,4);S.add(l)}[[-2.6,5.4,0,0],[2.6,5.9,-1,3],[2.4,2.8,.6,5],[-2.7,2.7,.4,2]].forEach(([x,y,z,i])=>bug('moth',i,x,y,z,.034,x*.2,.55,.9));wisps(40,()=>[(rn()-.5)*9,rn()*7,-2+rn()*3,.7],.04,'#e0c8ff');C=[30,[0,4.4,9],[0,4.1,0]]}
cam.fov=C[0];cam.position.set(...C[1]);cam.lookAt(...C[2]);cam.updateProjectionMatrix();done();
