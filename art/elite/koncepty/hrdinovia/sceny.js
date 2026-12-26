// Scény konceptu hrdinov. Zakladateľ a Behemoth sú súbory pre GeckoLib zo schválených konceptov.
const slnko=(k,c='#fff0d8',i=2.7,a='#e6f0ff',b='#9a8468',j=1.45,p=[-110,190,170])=>{S.add(new T.HemisphereLight(a,b,j));const L=new T.DirectionalLight(c,i);L.position.set(...p);L.castShadow=true;L.shadow.mapSize.set(4096,4096);Object.assign(L.shadow.camera,{left:-k,right:k,top:k,bottom:-k,far:1100});L.shadow.bias=-.0008;L.shadow.normalBias=.3;S.add(L)};
const zem=(x0,x1,z0,z1,s,C=['#d8cdb8','#cfc3ac','#e0d6c2','#c8bca6'])=>{tp(S,(x0+x1)/2,-2.2,(z0+z1)/2,x1-x0,2,z1-z0,mat('#a89c88'));let k=0;for(let x=x0;x<x1;x+=s)for(let z=z0;z<z1;z+=s*.8){k++;tp(S,x+s/2+(k%2)*.2,-1.2,z+s*.4,s-.7,1.2,s*.8-.7,mat(C[(k*7+(x*3|0))&3]))}};
const suma=(n,f)=>{for(let i=0;i<n;i++)f(i,rn(),rn(),rn())};
const model=async(n,x,z,s,ry,an,t)=>{const m=await GK.build(DATA[n]);if(an)GK.pose(m,an,t);const g=grp(x,0,z,s*1.25*16/(DATA[n].k||16),ry);m.rotation.y=Math.PI;g.add(m);return g};
const ulicka=(noc)=>{const L=[['stlpy','#e8d3a4',96,{f:2,stit:1,s:0,dvere:1}],['hrazda','#f0d9b0',72,{f:2,m:'#1f6f86',vyves:'#7d1f30',s:1}],['tehla','#b5583c',92,{f:2,m:'#2f3a57',s:2}],['stlpy','#d98a6a',96,{f:1,s:3}]],R=[['hrazda','#e6b77a',74,{f:2,m:'#b3202f',vyves:'#1f6f86',s:3}],['stlpy','#8fb4c4',96,{f:2,s:1,dvere:0}],['hrazda','#f2e4c8',72,{f:1,m:'#d08a1f',s:2}],['tehla','#a86a44',92,{f:2,m:'#7d1f30',s:1}]];for(const[s,A]of[[-1,L],[1,R]]){let z=150;for(const[t,c,w,o]of A){dom(S,s*102,z-w/2,w-1,t,c,{...o,ry:-s*Math.PI/2});z-=w}}};
const SCN={
 async boj(){S.background=new T.Color('#3a2a4e');S.fog=new T.Fog('#5a3f62',380,950);slnko(330,'#ffb070',2.6,'#c0a8e8','#5a4048',1.3,[-150,150,190]);zem(-140,140,-420,260,18,['#c4b6a6','#b8aa9a','#ccbfae','#b0a294']);ulicka();
  await model('behemoth_zurivy',14,-40,2.9,.1,'besnenie',.5);
  suma(54,(i,a,b,c)=>{const s=3+a*7;tp(S,-80+a*170,2+b*b*110,-90+c*70,s,s*.7,s*.8,mat(['#b5583c','#e8d3a4','#8a5a30','#cfc4b0'][i%4],'brick'),{rx:a*6,ry:b*6,rz:c*6})});suma(16,(i,a,b,c)=>halo(S,-70+a*150,6+b*36,-50+c*40,56,'#caa98a',.15));
  HD.keystone(grp(4,0,62,1.15,Math.PI-.25),{drzi:1});HD.lantern(grp(-58,0,96,1.15,.55),{hore:1});HD.anthem(grp(60,0,92,1.15,-.5),{});HD.verity(grp(-44,30,34,1.05,.75));
  const Z=await model('zakladatel',74,-60,1.25,-.35,'krídla',.6);Z.position.y=104;halo(S,74,132,-70,110,'#a45cff',.5);
  for(const[x,y,z]of[[-30,120,-20],[34,140,-10],[-6,150,-60],[52,104,40],[-70,96,10],[96,96,-40],[10,118,20]])mora(S,x,y,z,1.9,x*.03);
  pt(74,130,-20,'#a45cff',3000,240);pt(-70,50,120,'#a45cff',700,200);pt(14,60,10,'#ff6a4a',2600,220);pt(4,70,90,'#ffd070',1100,160);
  const k=new T.PerspectiveCamera(38,W/H,1,3000);k.position.set(0,40,270);k.lookAt(0,70,-40);r.toneMappingExposure=1.18;r.render(S,k)},
 async dvojice(){const N=['hasic','lekarka','versovnik','pisarka'],M=['keystone','lantern','anthem','verity'],i=+q.get('i');S.background=new T.Color('#1c1826');slnko(150,'#fff0d8',2.6,'#dcd6f5','#6a5a50',1.3,[-70,130,150]);
  zem(-150,150,-50,130,15,['#cfc4b4','#c4b8a6','#d8ccbc','#bcb09e']);tp(S,0,0,-44,400,160,4,mat('#4a4058','brick'));for(const x of[-62,0,62]){tp(S,x,0,-38,7,120,7,mat('#6a5e78'));tp(S,x,0,-37,9,5,9,mat('#7d708c'))}tp(S,0,5,-41,400,1.4,3,Au);
  halo(S,31,34,-30,120,['#ff9a5a','#5ad8d8','#ff5a6e','#5a9aff'][i],.42);
  F[N[i]](grp(-30,0,2,1,.22));HD[M[i]](grp(30,i==3?4:0,4,1.12,i==3?-.62:-.16),{});
  const k=new T.PerspectiveCamera(20,W/H,1,3000);k.position.set(0,40,262);k.lookAt(0,28.5,0);r.toneMappingExposure=1.05;r.render(S,k)},
 async stopa(){S.background=new T.Color('#15121f');S.fog=new T.Fog('#1c1a30',220,520);slnko(180,'#9ab0ff',1.5,'#8a98d8','#2a2438',1.05,[70,150,90]);zem(-100,100,-260,140,16,['#6e6880','#645e76','#78728a','#5c566e']);
  dom(S,-82,20,90,'hrazda','#e8a86a',{f:2,m:'#b3202f',s:1,ry:Math.PI/2});dom(S,82,10,90,'tehla','#a86a44',{f:2,m:'#7d1f30',s:2,ry:-Math.PI/2});dom(S,0,-150,120,'stlpy','#8fb4c4',{f:2,s:3});dom(S,-82,-74,90,'stlpy','#d98a6a',{f:2,ry:Math.PI/2});dom(S,82,-84,90,'hrazda','#f2e4c8',{f:2,ry:-Math.PI/2});
  const d=await model('zakladatel',26,-30,1.2,-.5,'pokoj',0);duch(d,'#8cc6ff',.7);const u=grp(-6,0,-50,1,.7);F.uctovnik(u);duch(u,'#6aa8f0',.6);
  for(let i=0;i<6;i++){const m=mora(S,18-i*4.4,44+Math.sin(i*1.4)*4,-34-i*2.4,1.1,.5);duch(m,'#d8a8ff',.9)}for(let i=0;i<9;i++)tp(S,22+i*3.4,.1,-6+i*8,2.4,.3,4.6,glow('#5aa6ff'),{ry:-.3});
  HD.verity(grp(-36,5,34,1.05,2.0));pt(0,40,-20,'#5a9aff',3200,240);pt(-30,60,70,'#ffd8a0',900,160);
  const k=new T.PerspectiveCamera(30,W/H,1,3000);k.position.set(8,44,150);k.lookAt(0,33,-20);r.toneMappingExposure=1.2;r.render(S,k)},
 async skrysa(){S.background=new T.Color('#120d0c');slnko(150,'#ffd9a0',1.5,'#e8c8a8','#3a2a20',.95,[-40,150,130]);zem(-160,160,-60,130,15,['#7a5a3c','#70523a','#825f42','#6a4c34']);tp(S,0,0,-44,300,130,4,mat('#5a4438','brick'));for(const x of[-96,96])tp(S,x,0,-38,8,130,8,mat('#4a3020','wood'));
  tp(S,0,30,-40,150,62,2,mat('#8a6238','wood'));tp(S,0,30,-39,153,2,3,mat('#4a3020'));tp(S,0,91,-39,153,2,3,mat('#4a3020'));
  // podozriví: papierové karty s tvárou, uprostred neznámy v maske
  const K=[[-54,60,'bankar',.92],[-27,66,'dedicka',.92],[27,66,'kupec',.92],[54,60,'konzulka',.92]];for(const[x,y,n,s]of K){const c=new T.Group();c.position.set(x,y,-37);c.rotation.z=(x%4)*.02;S.add(c);tp(c,0,-9,0,19,25,.5,mat('#efe4cc'));tp(c,0,-3,.3,16,17,.4,mat('#6a7088'));tp(c,0,14.6,.8,1.6,1.6,1.2,glow('#ff4a4a'));const f=new T.Group();f.scale.setScalar(1.05);f.position.set(0,-34.6,1);F[n](f);f.traverse(m=>{if(m.isMesh)m.castShadow=false});const h=f.children.filter(o=>!(o.isGroup&&Math.abs(o.position.y-31.2)<.1));h.forEach(o=>f.remove(o));f.scale.z=.35;c.add(f);for(let i=0;i<2;i++)tp(c,-1+i*2,-6-i*0-1.6*i,.4,11-i*3,.8,.3,mat('#7a6a58'))}
  const c=new T.Group();c.position.set(0,44,-37);S.add(c);tp(c,0,-10,0,21,26,.5,mat('#efe4cc'));tp(c,0,-3,.3,18,17,.4,mat('#2a1a3a'));maskM(c,0,6,1.2,1.5,'#b066ff');tp(c,0,15,.8,1.8,1.8,1.2,glow('#ff4a4a'));
  for(const[x,y]of K)bar(S,V(0,60,-35.4),V(x,y+15.4,-35.4),.5,.5,glow('#e0303a'));for(const[x,y,w]of[[-66,38,10],[-44,37,12],[-26,42,9],[30,40,11],[52,36,12],[68,42,9]]){tp(S,x,y,-38,w,8,.4,mat('#f6eeda'),{rz:(x%5)*.03});tp(S,x,y+5,-37.6,w*.7,.8,.3,mat('#8a7a68'));tp(S,x,y+3,-37.6,w*.6,.8,.3,mat('#8a7a68'));tp(S,x,y+7,-37.4,1,1,.8,glow('#5aa6ff'))}
  // stôl s úlomkami
  tp(S,0,15,34,74,2.4,26,mat('#6a4426','wood'));for(const x of[-32,32])for(const z of[25,43])tp(S,x,0,z,3,15,3,mat('#4a3020','wood'));for(let i=0;i<4;i++)ulomok(S,-15+i*10,22,36,.8,{rx:-.5});tp(S,-26,17.4,34,10,.4,8,mat('#efe4cc'),{ry:.3});tp(S,27,17.4,36,5,1.4,7,mat('#7d1f30'),{ry:-.3});candle(S,31,17.4,29,6);candle(S,-33,17.4,29,8);
  F.hasic(grp(-52,0,14,1.08,.75));F.lekarka(grp(-31,0,4,1.08,.35));F.versovnik(grp(38,0,4,1.08,-.4));F.pisarka(grp(60,0,24,1.08,-.8));
  pt(0,44,40,'#ffb860',2600,200);pt(-60,70,0,'#ffb060',900,140);pt(60,70,0,'#ffb060',900,140);
  const k=new T.PerspectiveCamera(30,W/H,1,3000);k.position.set(0,60,196);k.lookAt(0,41,-20);r.toneMappingExposure=1.1;r.render(S,k)},
 async ruka(){S.background=new T.Color('#120c1c');S.fog=new T.Fog('#1c1230',300,640);slnko(160,'#e0c8ff',1.7,'#a890e0','#2a1a3a',1.0,[-60,120,150]);zem(-220,220,-260,70,16,['#4a4258','#443c52','#524a62','#3e364c']);const n=+q.get('mam')||3;supreme(S,0,92,-110,1.75,n);
  for(const s of[-1,1])for(let i=0;i<3;i++){tp(S,s*(92+i*8),0,-20-i*55,12,6,12,mat('#6a5e80'));tp(S,s*(92+i*8),6,-20-i*55,8,110,8,mat('#4c4262'));tp(S,s*(92+i*8),64,-20-i*55,9,2,9,Au)}
  await model('zakladatel_pav',0,0,1,Math.PI-.0,'pokoj',0);for(let i=0;i<n;i++)if(i!=(n-1)/2)ulomok(S,(i-(n-1)/2)*30+(i==(n-1)/2?0:0),40+Math.abs(i-(n-1)/2)*4,24,1.1,{rz:.2*i});pt(0,70,-60,'#ffd070',5000,320);pt(0,30,60,'#ffd070',900,120);
  const k=new T.PerspectiveCamera(32,W/H,1,3000);k.position.set(0,64,236);k.lookAt(0,62,-30);r.toneMappingExposure=1.2;r.render(S,k)}
};
await SCN[q.get('s')]();document.title='ready';
