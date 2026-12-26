const mesto0=(bg='#3a2a4e',f='#5a3f62',c='#ffb070')=>{S.background=new T.Color(bg);S.fog=new T.Fog(f,380,950);slnko(330,c,2.5,'#c0a8e8','#5a4048',1.35,[-150,150,190]);zem(-140,140,-420,260,18,['#c4b6a6','#b8aa9a','#ccbfae','#b0a294'])};
const pan=async(x,y,z,ry=.1)=>{const Z=await model('zakladatel',x,z,1.25,ry,'krídla',.6);Z.position.y=y;halo(S,x,y+30,z-10,110,'#a45cff',.5);for(const[a,b]of[[30,24],[-34,14],[44,-6]])mora(S,x+a,y+b,z+30,1.8,a*.03);pt(x,y+30,z+40,'#a45cff',2400,200)};
const kam=(f,p,l,e=1.2)=>{const k=new T.PerspectiveCamera(f,W/H,1,3000);k.position.set(...p);k.lookAt(...l);r.toneMappingExposure=e;r.render(S,k)};
Object.assign(SCN,{
 async par(){const i=+q.get('i'),n=i?['persefona','hades']:['afrodita','ares'],z=i?['#2c2630','#8a8090']:['#3a2a30','#a07a70'];S.background=new T.Color(z[0]);slnko(150,'#fff0d8',2.8,'#e8def0','#6a5a50',1.4,[-70,130,150]);zem(-170,170,-50,130,15,i?['#6e6a76','#646070','#787480','#5a5666']:['#e2d2c0','#d6c4b2','#ecdccc','#cebca8']);tp(S,0,0,-44,420,170,4,mat(i?'#3c3a48':'#4c4054','brick'));
  halo(S,-20,34,-30,110,i?PP.l:PF.l,.4);halo(S,22,36,-30,110,i?PH.l:PA.l,.35);
  DV[n[0]](grp(-17,0,6,1.35,.22),{ruky:i?[[.5,-.45],[.45,.4]]:[[1.0,-.5],[.35,.35]],dotyk:-1});DV[n[1]](grp(19,0,0,1.38,-.2),{ruky:[[.2,-.16],[.55,.3]],zbran:1,uhol:-.55,dotyk:i?-1:0,ot:i?0:.5});
  if(i)for(let k=0;k<16;k++){const a=k*2.4,R=10+k*1.2;kvetina(S,-20+Math.cos(a)*R,1.4,16+Math.sin(a)*R*.5,1.2,k%2?PP.s:PP.r,PP.l,1.2)}
  kam(20,[0,42,250],[1,28,0],1.08)},
 async obciania(){const N=q.get('n').split('.');stena0();N.forEach((n,i)=>F[n](grp((i-(N.length-1)/2)*30,0,2,1.1,i?-.3:.3)));kam(18,[0,38,220],[0,20,0],1.05)},
 async ozivenie(){mesto0();ulicka();await model('behemoth_zurivy',30,-90,2.6,-.12,'besnenie',.5);
  // domy natiahli ruky z tehál a držia Behemotha
  for(const[A2,c]of[[[[-88,60,-60],[-62,70,-54],[-36,58,-46],[-14,48,-44]],['#f0d9b0','#e2c490']],[[[92,84,-84],[86,98,-60],[74,84,-48],[62,66,-46]],['#c06a44','#a85838']]]){for(let i=0;i<3;i++){const a=V(...A2[i]),b=V(...A2[i+1]);for(let t=0;t<4;t++)tp(S,a.x+(b.x-a.x)*t/4,a.y+(b.y-a.y)*t/4-6,a.z+(b.z-a.z)*t/4,11,11,11,jm(c[(i+t)%2],.12),{rz:t*.1})}const e=A2[3],s=e[0]<0?1:-1;for(let f=0;f<4;f++)bar(S,V(e[0],e[1]-4+f*4-4,e[2]+2),V(e[0]+s*13,e[1]-7+f*3.4-4,e[2]+7),3.4,3.4,jm(c[0]),2.6,2.6)}
  // dom s tvárou
  for(const s of[-1,1]){tp(S,-80,74,-28+s*9,3,7,6,glow(PF.l));halo(S,-74,78,-28+s*9,20,PF.l,.6)}
  // ožité sochy
  const so=(x,z,s,ry,o)=>{const g=grp(x,0,z,s,ry);nohy(g,'#d8d2c8','#c6bfb4',{krok:.5});tp(g,0,12,0,8.4,12,5,jm('#ddd7cd'));ruky2(g,o,6,4,'#ddd7cd','#cfc8bd');const h=kon(g,0,24,0);tp(h,0,0,0,7.4,7.6,7.4,jm('#e2dcd2'));tp(h,0,7,0,8,1.6,8,jm('#c6bfb4'));for(const s2 of[-1,1])tp(h,s2*1.9,3.6,3.7,1.7,1.1,.3,glow(PF.l))};
  so(-14,-6,1.9,.35,[[1.4,-.2],[2.4,.3]]);so(-66,22,1.5,.8,[[.6,-.3],[1.5,.2]]);
  suma(26,(i,a,b,c)=>{const s=3+a*5;tp(S,58+a*40,4+b*70,-40+c*50,s,s,s,jm(i%3?'#b5583c':'#e8d3a4'),{rx:a*3,rz:b*3})});
  DV.afrodita(grp(-40,0,98,1.35,.5),{ruky:[[2.1,-.7],[1.2,.6]],dotyk:-1});DV.ares(grp(34,0,86,1.35,Math.PI*.86),{ruky:[[.3,-.45],[2.2,.1]],zbran:1,uhol:-1.9,krok:.5,vlaje:.3});
  await pan(-8,88,-80);pt(-40,50,120,'#ffc0a8',500,130);pt(40,50,40,'#ff5a3a',2200,160);kam(36,[0,44,274],[0,62,-40])},
 async harmonia(){mesto0('#4a3448','#8a6070','#ffc090');ulicka();
  // kruh svetla od ich rúk, v ktorom sa mesto skladá
  for(const[R,c,n]of[[52,PF.l,44],[74,'#ffe0b0',60],[98,PA.l,80]])for(let i=0;i<n;i++){const a=i/n*6.283;const e=kon(S,Math.cos(a)*R,52+Math.sin(a)*R,-30-R*.3,0,a);tp(e,0,-2,0,1.4,4+i%3,1,glow(c))}
  halo(S,0,50,-20,230,'#ffc0a0',.35);halo(S,0,38,72,40,'#fff0e0',.6);suma(70,(i,a,b,c)=>{const u=a*6.283,R=58+b*60,s=3+c*5;if(Math.hypot(Math.cos(u)*R-34,Math.sin(u)*R*.75-40)<40)return;tp(S,Math.cos(u)*R,56+Math.sin(u)*R*.75,-60+c*50,s,s,s,jm(['#b5583c','#e8d3a4','#f0dcc0','#8fb4c4'][i%4]),{rx:a*3,rz:u})});
  DV.afrodita(grp(-17,0,64,1.5,.5),{ruky:[[.6,-1.0],[1.55,-.15]],dotyk:1});DV.ares(grp(18,0,60,1.5,-.5),{ruky:[[1.5,.15],[.4,.9]],dotyk:-1,vlaje:.35});
  F.uctovnik(grp(-66,0,56,1.2,.7));F.dedicka(grp(66,0,56,1.2,-.7));await pan(34,76,-90,-.3);pt(0,46,110,'#ffd8c0',900,150);kam(34,[0,44,262],[0,52,-20],1.15)},
 async priepast(){mesto0('#241c30','#3a2c44','#c8b0ff');ulicka();
  // zem sa otvorila: jama, hroty, ruky z podsvetia
  tp(S,4,-1.4,-56,128,3,112,new T.MeshBasicMaterial({color:'#050308'}));suma(54,(i,a,b,c)=>{const u=i/54*6.283,x=4+Math.cos(u)*64,z=-56+Math.sin(u)*56;tp(S,x,-1,z,9+a*7,4+b*13,9+c*6,jm(i%2?'#4a4452':'#6e6678'),{rx:Math.sin(u)*.45,rz:-Math.cos(u)*.45})});for(let i=0;i<16;i++){const u=i*2.4,R=12+i*2.6;tp(S,4+Math.cos(u)*R,.2,-56+Math.sin(u)*R*.8,7,.5,3,glow(i%2?PP.l:'#8a1830'),{ry:u})}
  const B=await model('behemoth_zurivy',4,-70,2.5,-.1,'besnenie',.5);B.position.y=-26;B.rotation.z=.07;
  for(const[x,z,h,s]of[[-52,-20,62,1],[60,-20,66,-1],[34,2,30,-1],[-28,2,26,1]]){bar(S,V(x,-6,z),V(x+s*5,h*.55,z-4),9,9,jm('#5d6172'),8,8);bar(S,V(x+s*5,h*.5,z-4),V(x+s*15,h,z-12),8,8,jm('#4a4d5c'),7,7);for(let f=0;f<4;f++)bar(S,V(x+s*13+(f-1.5)*2.4,h-1,z-12),V(x+s*22+(f-1.5)*2,h+2-(f%2)*3,z-18),2.8,2.8,jm(PH.m),1.4,1.4)}
  DV.hades(grp(58,0,84,1.42,-Math.PI*.86),{ruky:[[.4,-.4],[1.3,.15]],zbran:1,uhol:-1.3,vlaje:.25});DV.persefona(grp(-54,0,92,1.35,.4),{ruky:[[1.2,-.6],[1.7,.4]],dotyk:1,zrna:5});for(let k=0;k<26;k++){const a=k*2.4,R=8+k*1.3;kvetina(S,-56+Math.cos(a)*R,1.4,94+Math.sin(a)*R*.7,1.5,k%2?PP.s:PP.r,PP.l,1.2)}
  await pan(4,92,-80,.2);pt(4,14,-10,'#ff3a5a',4200,170);pt(-42,40,130,'#ffb0b8',1300,130);pt(30,50,130,'#d5f2ff',1000,130);kam(36,[0,48,274],[0,56,-40],1.3)},
 async jar(){mesto0('#5a3a4c','#b07a80','#ffd0a8');ulicka();
  // dom vyrastá zo zeme ako kvet
  for(const[x,z,s,n]of[[0,-70,1,0]]){for(let i=0;i<12;i++){const u=i/12*6.283,e=kon(S,x+Math.cos(u)*44,0,z+Math.sin(u)*34);e.rotation.y=Math.atan2(Math.cos(u),Math.sin(u));const f=kon(e,0,0,0,-.75);tp(f,0,0,0,20,44,2.4,jm(i%2?PP.r:PP.s),{w:27});tp(f,0,44,0,27,10,2.4,jm(i%2?PP.s:PP.b),{w:7})}}
  const g=new T.Group();g.position.y=12;S.add(g);dom(g,0,-72,58,'hrazda','#f4dfc0',{f:2,m:'#b3202f',s:1});suma(30,(i,a,b,c)=>{const s=2.5+a*4;tp(S,-60+a*120,60+b*76,-60+c*30,s,s,s,jm(['#b5583c','#f4dfc0','#e85a72'][i%3]),{rx:a*3,rz:b*3})});
  for(let i=0;i<6;i++){const a=(i-2.5)*.36;const x=Math.sin(a)*46,y=66+Math.cos(a)*24-14;const m=tp(S,x,y,60,5,7,5,glow(i<4?PP.l:'#5a2a38'),{w:2.4,d:2.4});if(i<4)halo(S,x,y+3,64,20,PP.l,.7)}
  DV.persefona(grp(-18,0,66,1.5,.15),{ruky:[[2.3,-.5],[1.5,-.1]],dotyk:-1,zrna:4});DV.hades(grp(22,0,60,1.5,-.35),{ruky:[[1.45,.1],[.25,.25]],zbran:1,uhol:-.35,zrna:4});for(let k=0;k<44;k++){const a=k*2.4,R=10+k*1.7;kvetina(S,Math.cos(a)*R,1.4,74+Math.sin(a)*R*.55,1.5,[PP.s,PP.r,PP.b][k%3],PP.l,1.2)}
  F.uctovnik(grp(-70,0,50,1.2,.7));F.dedicka(grp(70,0,50,1.2,-.7));pt(0,50,100,'#ffc8c8',2200,170);pt(0,40,-40,'#ff9aa8',3000,180);kam(34,[0,46,262],[0,50,-20],1.12)}
});
await SCN[q.get('s')]();document.title='ready';
