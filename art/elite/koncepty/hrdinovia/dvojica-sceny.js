const lampion=(x,z,on)=>{tp(S,x,0,z,4,3,4,mat('#2b2730'));tp(S,x,3,z,1.8,44,1.8,mat('#2b2730'));tp(S,x,46,z,6,1.4,6,mat('#2b2730'));tp(S,x,47.4,z,5,7,5,on?glow('#ffd890'):mat('#3a4050'));tp(S,x,54.4,z,6.4,2,6.4,mat('#2b2730'),{w:2,d:2});if(on){halo(S,x,51,z+3,44,'#ffc060',.6);pt(x,50,z+6,'#ffb860',900,120)}};
const kvietok=(x,z,c)=>{tp(S,x,0,z,.8,4+x%2,.8,mat('#8a7a4a'));tp(S,x,4,z,3,1.6,3,mat(c));tp(S,x,5.4,z,1.2,.8,1.2,glow('#ffe08a'))};
const stena0=()=>{S.background=new T.Color('#2a2433');slnko(150,'#fff0d8',2.7,'#e4def5','#6a5a50',1.35,[-70,130,150]);zem(-170,170,-50,130,15,['#cfc4b4','#c4b8a6','#d8ccbc','#bcb09e']);tp(S,0,0,-44,420,170,4,mat('#5a5068','brick'))};
Object.assign(SCN,{
 async dvaja(){S.background=new T.Color('#3a2a4e');S.fog=new T.Fog('#5a3f62',380,950);slnko(330,'#ffb070',2.5,'#c0a8e8','#5a4048',1.3,[-150,150,190]);zem(-140,140,-420,260,18,['#c4b6a6','#b8aa9a','#ccbfae','#b0a294']);ulicka();
  await model('behemoth_zurivy',34,-70,2.5,-.2,'besnenie',.5);suma(46,(i,a,b,c)=>{const s=3+a*6;tp(S,44+a*60,6+b*96,-70+c*70,s,s,s,jm(i%3?'#2a262f':'#5a4a44'),{rx:a*3,rz:b*3});if(i%4==0)tp(S,40+a*60,6+b*90,-50+c*60,2.4,2.4,2.4,glow(N.l))});
  // hradba, ktorú začal jeden blok
  for(let r2=0;r2<9;r2++)for(let i=0;i<9-r2*.6-(r2>5?2:0);i++)tp(S,-96+i*8.4+(r2%2)*4,r2*8,-6-i*1.5,8.2,7.8,8,jm((i+r2)%3?O.b:O.t));suma(9,(i,a,b)=>{tp(S,-60+a*46,40+b*50,-10,6,6,6,jm(O.b));halo(S,-60+a*46,43+b*50,-5,16,O.l,.45)});
  DV.origin(grp(-36,0,84,1.3,.35),{ruky:[[.7,-.5],[1.75,.25]],dotyk:1,siroko:1,krok:.3,plet:SK.c});DV.finis(grp(34,0,78,1.3,Math.PI*.93),{ruky:[[.2,-.35],[1.9,.05]],dotyk:1,krok:.45,vlaje:.35});
  const Z=await model('zakladatel',-40,-70,1.25,.3,'krídla',.6);Z.position.y=100;halo(S,-40,130,-80,110,'#a45cff',.5);for(const[x,y,z]of[[-10,128,-20],[24,140,-30],[-76,118,-10],[8,108,0],[-58,96,20]])mora(S,x,y,z,1.9,x*.03);
  pt(-40,130,-30,'#a45cff',2600,220);pt(34,50,40,'#ff5a3a',2600,170);pt(-40,50,60,'#ffd070',1800,160);
  const k=new T.PerspectiveCamera(36,W/H,1,3000);k.position.set(0,42,270);k.lookAt(0,66,-40);r.toneMappingExposure=1.2;r.render(S,k)},
 async premena(){const i=+q.get('i');stena0();const f=[()=>F.studentka(grp(-32,0,2,1,.25)),()=>F.stavitel(grp(-32,0,2,1,.25))][i];f();halo(S,28,34,-30,130,i?N.l:O.l,.4);
  // stred premeny: polovica človeka rastie, resp. odpadáva
  if(i)DV.finis(grp(28,0,4,1.25,-.35),{ruky:[[.15,-.3],[1.15,.6]],dotyk:1,krok:.12,ot:-.15});else DV.origin(grp(28,0,4,1.25,-.35),{ruky:[[.35,-.55],[1.1,.55]],dotyk:1,krok:.12,plet:SK.b,ot:.1});
  const k=new T.PerspectiveCamera(20,W/H,1,3000);k.position.set(0,42,262);k.lookAt(0,27,0);r.toneMappingExposure=1.05;r.render(S,k)},
 async chrbat(){stena0();DV.origin(grp(-26,0,0,1.25,Math.PI-.6),{});DV.finis(grp(26,0,0,1.25,Math.PI+.6),{});const k=new T.PerspectiveCamera(20,W/H,1,3000);k.position.set(0,42,262);k.lookAt(0,27,0);r.render(S,k)},
 async mesto(){S.background=new T.Color('#141322');S.fog=new T.Fog('#1c1a2c',260,620);slnko(220,'#9aa6e0',1.1,'#7a82b8','#2a2430',.85,[70,150,120]);zem(-190,190,-90,150,16,['#7a7082','#6e6478','#847a8c','#665c70']);
  dom(S,-132,-70,92,'hrazda','#e8a86a',{f:2,m:'#b3202f',s:1});dom(S,-40,-70,92,'stlpy','#f0dcc0',{f:2,s:3});dom(S,52,-70,92,'tehla','#a86a44',{f:2,m:'#7d1f30',s:2});dom(S,144,-70,92,'stlpy','#d98a6a',{f:2,s:0});
  lampion(-150,20,1);lampion(-72,20,1);lampion(4,20,1);lampion(58,20,0);lampion(150,20,1);
  tp(S,92,0,-24,78,110,50,new T.MeshBasicMaterial({color:'#07060c',transparent:true,opacity:.62,depthWrite:false}));
  F.studentka(grp(-74,0,48,1.15,.3));for(let i=0;i<22;i++){const a=i*2.4,R=9+i*1.1;kvietok(-74+Math.cos(a)*R*1.3,48+Math.sin(a)*R*.7,['#f4ece0','#f0a03a','#e85a5a'][i%3])}for(let i=0;i<5;i++)candle(S,-112+i*6,0,2+(i%2)*4,4+i%3*2);
  F.stavitel(grp(80,0,50,1.15,-.35));F.bankar(grp(-22,0,34,1.15,.5));F.dedicka(grp(18,0,58,1.15,-.3));F.kupec(grp(132,0,40,1.15,-.6));F.lekarka(grp(-134,0,50,1.15,.6));
  for(let i=0;i<4;i++){tp(S,58+i*6,0,6+(i%2)*4,2,5,2,mat('#cfc6b4'));halo(S,58+i*6,9+i*2,7+(i%2)*4,10,'#b0b0c0',.4)}
  pt(-74,30,70,'#ffd890',900,90);
  const k=new T.PerspectiveCamera(25,W/H,1,3000);k.position.set(0,52,330);k.lookAt(0,34,-10);r.toneMappingExposure=1.25;r.render(S,k)},
 async sloboda(){S.background=new T.Color('#120c1c');S.fog=new T.Fog('#1c1230',300,640);slnko(160,'#e0c8ff',1.8,'#a890e0','#2a1a3a',1.05,[-60,120,150]);zem(-220,220,-260,70,16,['#4a4258','#443c52','#524a62','#3e364c']);supreme(S,0,88,-110,1.7,0,{prazdne:0});
  for(const s of[-1,1])for(let i=0;i<3;i++){tp(S,s*(104+i*8),0,-20-i*55,12,6,12,mat('#6a5e80'));tp(S,s*(104+i*8),6,-20-i*55,8,110,8,mat('#4c4262'))}
  await model('zakladatel_pav',0,-6,1,Math.PI,'pokoj',0);DV.origin(grp(-48,0,6,1.25,Math.PI*.8),{ruky:[[.3,-.5],[1.9,.2]],dotyk:1,siroko:1,plet:SK.b});DV.finis(grp(48,0,6,1.25,-Math.PI*.8),{ruky:[[1.9,-.1],[.2,.3]],dotyk:-1,vlaje:.2});
  // reťaz k zakladateľovi: pri Finis praskla
  for(let i=0;i<12;i++){if(i==6||i==7)continue;const t=i/12;tp(S,(i>7?4:0)+Math.sin(i)*1,38+t*34,-18-t*86,i%2?1.6:4.4,3.6,i%2?4.4:1.6,mat('#e2b04a'),{rz:i>7?.5:0})}halo(S,2,56,-64,40,N.l,.7);
  pt(0,70,-60,'#ffd070',5000,320);pt(-48,40,40,'#ffd890',1200,120);pt(48,40,40,'#ff6a4a',1200,120);
  const k=new T.PerspectiveCamera(32,W/H,1,3000);k.position.set(0,60,236);k.lookAt(0,58,-30);r.toneMappingExposure=1.25;r.render(S,k)},
 async tvar(){const n=q.get('n');S.background=new T.Color('#2b2736');slnko(60,'#fff0d8',2.6,'#e4def5','#6a5a50',1.4,[-40,60,90]);if(DV[n])DV[n](grp(0,0,0,1,.45),{});else F[n](grp(0,0,0,1,.3));const k=new T.PerspectiveCamera(16,W/H,1,900);k.position.set(0,35,85);k.lookAt(0,DV[n]?31:33,0);r.render(S,k)}
});
await SCN[q.get('s')]();document.title='ready';
