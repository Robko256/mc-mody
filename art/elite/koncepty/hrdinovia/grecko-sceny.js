const plamen=(x,y,z,s=1)=>{tp(S,x,y,z,9*s,2.4,9*s,jm(AE.b),{w:11*s,d:11*s});for(let i=0;i<4;i++)tp(S,x+(i-1.5)*1.8*s,y+2.4,z+(i%2-.5)*2,2.6*s,(5+i%3*2.6)*s,2.6*s,glow(i%2?'#ffb040':'#ff7a2a'),{w:.6*s,d:.6*s});halo(S,x,y+8,z+3,36*s,'#ffa040',.6);pt(x,y+12,z+8,'#ffa850',900*s,150)};
Object.assign(SCN,{
 async boj2(){S.background=new T.Color('#3a2a4e');S.fog=new T.Fog('#5a3f62',380,950);slnko(330,'#ffb070',2.5,'#c0a8e8','#5a4048',1.3,[-150,150,190]);zem(-140,140,-420,260,18,['#c4b6a6','#b8aa9a','#ccbfae','#b0a294']);ulicka();
  await model('behemoth_zurivy',34,-74,2.5,-.2,'besnenie',.5);
  // kamenná hradba, ktorá rastie z dotyku, na nej had
  for(let r2=0;r2<9;r2++)for(let i=0;i<9-r2*.8;i++)tp(S,-98+i*8.4+(r2%2)*4,r2*8,-10-i*1.3,8.2,7.8,9,jm((i+r2)%3?AE.m:AE.k));for(let i=0;i<4;i++)tp(S,-98+i*15,72-i*16,-8-i*3,6,5,6,jm(AE.m));had(S,[[-96,60,0],[-84,52,1],[-74,57,0],[-62,46,1],[-54,50,2],[-46,38,4]],4.4,AE.b,AE.d);
  suma(38,(i,a,b,c)=>{const s=3+a*5;tp(S,46+a*60,3+b*90,-70+c*70,s,s,s,jm(i%3?'#b5583c':'#e8d3a4'),{rx:a*3,rz:b*3})});for(let i=0;i<9;i++)tp(S,44+Math.cos(i)*i*2.2,.1,52-i*6,2,.5,9,glow(HV.l),{ry:Math.sin(i*2.4)});
  DV.aegis(grp(-36,0,84,1.3,.3),{ruky:[[.95,-.1],[1.6,.3]],dotyk:1,krok:.3,plet:SK.c});DV.havoc(grp(36,0,74,1.3,Math.PI*.86),{ruky:[[.3,-.5],[2.5,.15]],mec:1,krok:.45});
  const Z=await model('zakladatel',-36,-70,1.25,.3,'krídla',.6);Z.position.y=100;halo(S,-36,130,-80,110,'#a45cff',.5);for(const[x,y,z]of[[-10,128,-20],[24,140,-30],[-76,118,-10],[8,112,0]])mora(S,x,y,z,1.9,x*.03);
  pt(-40,130,-30,'#a45cff',2600,220);pt(40,50,30,'#ff5a3a',2600,170);pt(-40,50,110,'#ffd9a0',1500,160);
  const k=new T.PerspectiveCamera(36,W/H,1,3000);k.position.set(0,42,270);k.lookAt(0,66,-40);r.toneMappingExposure=1.2;r.render(S,k)},
 async podoba(){const i=+q.get('i');stena0();(i?F.stavitel:F.studentka)(grp(-34,0,2,1,.25));halo(S,26,34,-30,130,i?HV.l:AE.l,.35);
  if(i)DV.havoc(grp(26,0,4,1.3,-.35),{ruky:[[.2,-.35],[.35,.3]],mec:-1,krok:.12});else DV.aegis(grp(26,0,4,1.3,-.2),{ruky:[[.75,-.1],[.9,.5]],dotyk:1,krok:.12,plet:SK.b});
  const k=new T.PerspectiveCamera(20,W/H,1,3000);k.position.set(0,42,262);k.lookAt(0,27,0);r.toneMappingExposure=1.05;r.render(S,k)},
 async posol(){S.background=new T.Color('#141322');S.fog=new T.Fog('#1c1a2c',260,620);slnko(220,'#9aa6e0',1.2,'#7a82b8','#2a2430',.95,[70,150,120]);zem(-190,190,-90,150,16,['#7a7082','#6e6478','#847a8c','#665c70']);
  dom(S,-132,-70,92,'hrazda','#e8a86a',{f:2,m:'#b3202f',s:1});dom(S,-40,-70,92,'stlpy','#f0dcc0',{f:2,s:3});dom(S,52,-70,92,'tehla','#a86a44',{f:2,m:'#7d1f30',s:2});dom(S,144,-70,92,'stlpy','#d98a6a',{f:2,s:0});for(const x of[-116,-34,46,124])lampion(x,14,1);
  F.studentka(grp(-74,0,48,1.15,.3));had(S,[[-104,2,62],[-96,2,70],[-86,2,66],[-80,2,74],[-70,2,72],[-62,4,76],[-58,10,76]],3.2,AE.b,AE.d);F.bankar(grp(-20,0,34,1.15,.5));F.dedicka(grp(20,0,58,1.15,-.3));F.stavitel(grp(56,0,46,1.15,-.35));kanec(97,46,1.45,-1.05);pt(100,34,84,'#ffb080',900,90);pt(-74,30,80,'#ffd890',600,90);
  const k=new T.PerspectiveCamera(25,W/H,1,3000);k.position.set(0,52,330);k.lookAt(0,34,-10);r.toneMappingExposure=1.25;r.render(S,k)},
 async chram(){S.background=new T.Color('#e9b98a');S.fog=new T.Fog('#e6b890',420,900);slnko(260,'#ffe2b0',2.8,'#ffe9d0','#8a6a50',1.4,[-150,170,190]);zem(-260,260,-200,240,18,['#dccfb8','#d0c2a8','#e4d8c4','#c8baa0']);dom(S,-164,-50,92,'hrazda','#f0d9b0',{f:2,m:'#b3202f',s:1});dom(S,164,-50,92,'stlpy','#d98a6a',{f:2,s:2});dom(S,-250,-50,80,'stlpy','#e8d3a4',{f:2,s:0});dom(S,250,-50,80,'tehla','#a86a44',{f:2,s:0});chram(0,-50);
  // socha Atény zo spojeného kameňa a pri nej Aegis medzi ľuďmi v civile
  const so=grp(0,12,-22,1.55,0);DV.aegis(so,{plet:AE.m,ruky:[[.6,-.1],[2.6,.25]],dotyk:1});plamen(-32,6,14);plamen(32,6,14);
  const L=[['studentka',-44,44,2.6],['bankar',-66,66,2.4],['lekarka',38,44,3.6],['kupec',60,62,3.8],['starena',-92,50,2.2]];for(const[n,x,z,a]of L)F[n](grp(x,0,z,1.1,a));
  // vyslanci kultu vpravo berú veriacich
  for(const[x,z,a]of[[92,30,-.9],[78,84,-1.2]]){const g=grp(x,0,z,1.15,a);tp(g,0,0,0,11,25,8,jm('#1d1526'),{w:8,d:5.6});tp(g,0,24,0,8.4,9,8.4,jm('#1d1526'),{w:6.4,d:6.4});tp(g,0,25.4,4,5,4.6,.5,jm('#0c0810'));for(const s of[-1,1])tp(g,s*1.3,27.4,4.4,1,.8,.3,glow('#b066ff'));tp(g,0,14,3.8,3,3,.5,glow('#8a4ae0'));for(const s of[-1,1])bar(g,V(s*5,22,0),V(s*3,16,6),3.4,3.4,jm('#2a1f38'))}mora(S,84,46,80,1.6,.4);mora(S,70,52,70,1.2,-.4);
  const k=new T.PerspectiveCamera(30,W/H,1,3000);k.position.set(0,56,290);k.lookAt(0,48,-30);r.toneMappingExposure=1.05;r.render(S,k)},
 async puto(){S.background=new T.Color('#120c1c');S.fog=new T.Fog('#1c1230',300,640);slnko(160,'#e0c8ff',1.8,'#a890e0','#2a1a3a',1.05,[-60,120,150]);zem(-220,220,-260,70,16,['#4a4258','#443c52','#524a62','#3e364c']);supreme(S,0,88,-110,1.7,0,{prazdne:0});
  for(const s of[-1,1])for(let i=0;i<3;i++){tp(S,s*(108+i*8),0,-20-i*55,12,6,12,mat('#6a5e80'));tp(S,s*(108+i*8),6,-20-i*55,8,110,8,mat('#4c4262'))}
  await model('zakladatel_pav',0,-6,1,Math.PI,'pokoj',0);DV.aegis(grp(-52,0,0,1.3,Math.PI*.72),{ruky:[[.9,-.1],[1.7,.2]],dotyk:1,plet:SK.b});DV.havoc(grp(52,0,0,1.3,-Math.PI*.75),{ruky:[[2.5,-.1],[.3,.3]],mec:-1});
  for(let i=0;i<12;i++){if(i==6||i==7)continue;const t=i/12;tp(S,(i>7?4:0)+Math.sin(i),38+t*34,-18-t*86,i%2?1.6:4.4,3.6,i%2?4.4:1.6,mat('#e2b04a'),{rz:i>7?.5:0})}halo(S,2,56,-64,40,HV.l,.7);pt(0,70,-60,'#ffd070',5000,320);pt(-52,40,50,'#ffd890',1300,120);pt(52,40,50,'#ff8a5a',1700,130);
  const k=new T.PerspectiveCamera(32,W/H,1,3000);k.position.set(0,60,236);k.lookAt(0,58,-30);r.toneMappingExposure=1.25;r.render(S,k)}
});
await SCN[q.get('s')]();document.title='ready';
