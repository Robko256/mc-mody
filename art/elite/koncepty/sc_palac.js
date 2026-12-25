import{S,cam,light,grad,done,at,wisps,rn,reseed,hsh,P,G,T,q}from'./lib.js';
light({key:'#fff0dc',ki:3,kp:[-70,90,90],ri:2.4,rp:[80,50,-90],span:85,fn:170,ff:480,ai:1.8,amb:'#b9bfd6'});grad('#0c0e18','#2a2438','#0a0a10');reseed(11);const v=q.get('v')||'0',M={range:12,la:1.1},W='#d3d7e0',W2='#8d93a3',K='#2a2c36',R='#742a3c',Y='#d9b65c';
const isl=new G(),RR=46;for(let x=-RR-3;x<=RR+3;x++)for(let z=-RR-3;z<=RR+3;z++){const a=Math.atan2(z,x),d=Math.hypot(x,z)/(RR+Math.sin(a*5)*1.6);if(d>1)continue;const p=v=='0'&&Math.abs(x)<6&&z>10;isl.set(x,0,z,p?((x>>1)+(z>>1)&1?'#d3d7e0':'#2a2c36'):hsh(x>>2,z>>2,1)>.5?'#3c4152':'#363a4a',p?'pol':'ash',p?2:0);const h=Math.round((1-d)**.8*RR*.75+hsh(x>>1,z>>1,3)*7+2);for(let y=1;y<=h;y++)if(d>.78||y>h-5||y<3)isl.set(x,-y,z,y%8<2?'#262833':'#30333f','rock')}S.add(isl.mesh(M));
const b=new G();
if(v=='0'){// hlavna budova: divadlo, ktoreho priecelie je maska
 b.box(-26,1,-26,26,4,10,(x,y,z)=>y==4?W:W2,'pol');b.box(-24,5,-24,24,34,4,K,'brick');for(let x=-24;x<=24;x+=6)b.box(x,5,5,x+1,32,6,W,'pol');b.box(-26,33,-26,26,35,8,W,'pol');
 for(const s of[-1,1])for(let i=0;i<3;i++){const x=s*(15+0)+(s<0?-1:0);b.box(x-2,8+i*8,5,x+2,12+i*8,5,(a,c)=>Math.abs(a-x)==2||c==12+i*8?W2:P.g,'flat',1)}
 // kupola a dve veze so zavesmi
 b.ell(0,35,-10,17,16,17,(x,y,z)=>(Math.atan2(z+10,x)*57.3+360)%30<4?Y:R,'roof',0,(x,y)=>y>35);b.box(-1,51,-11,0,60,-10,Y,'flat',2);b.ell(0,62,-10,2.4,2.4,2.4,P.g2,'flat',1);
 for(const s of[-1,1]){const X=s*31;b.box(X-6,1,-8,X+6,46,4,(x,y,z)=>y%15==0?W:K,'brick');for(let i=0;i<3;i++)for(let a=-2;a<=2;a++)for(let c=0;c<8-Math.abs(a);c++)b.set(X+a,6+i*15+c,5,Math.abs(a)==2||c>6-Math.abs(a)?W:P.g,'flat',Math.abs(a)==2||c>6-Math.abs(a)?0:1);for(let i=0;i<18;i++){const w=8-Math.round(i*.45);b.box(X-w,47+i,-2-w,X+w,47+i,-2+w,(x,y,z)=>Math.abs(x-X)==w&&Math.abs(z+2)==w?Y:R,'roof')}b.box(X,65,-2,X,70,-2,Y,'flat',2)}
 // obria maska: lava polovica biela a pokojna, prava tmava a usmiata, cez usta sa vchadza
 for(let x=-19;x<=19;x++)for(let y=5;y<=46;y++){const u=x/19.5,t=(y-28)/(y>28?18.5:24),r=u*u+t*t;if(r>1)continue;const z=8+Math.round(Math.sqrt(1-r)*7),L=x<0,c=L?'#f1eee6':'#343743';const door=Math.abs(x)<=5&&y<15-Math.abs(x)*.5;const ex=Math.abs(x)-9,ey=y-(32+(L?-Math.abs(ex)*.25:Math.abs(ex)*.3-1)),eye=Math.abs(ex)<5&&Math.abs(ey)<2.4-Math.abs(ex)*.3;if(door){if(z>8)continue}for(let d=5;d<=z;d++){if(eye&&d>z-2){b.set(x,y,d,P.g2,'flat',1);continue}b.set(x,y,d,r>.9?(L?'#b9b4a6':Y):c,'flat',0)}if(Math.abs(x)<1&&y>16)b.set(x,y,z+1,Y,'flat',2);if(Math.abs(x)<=2&&y>20&&y<30)b.box(x,y,z,x,y,z+2+Math.round((30-y)*.25),c)}
 for(let i=0;i<30;i++){const a=i/29*3.14;for(const s of[1]){b.box(Math.cos(a)*8,6+Math.sin(a)*10,13,Math.cos(a)*8,7+Math.sin(a)*10,15,Y,'flat',2)}}
 for(let x=-5;x<=5;x++)for(let y=5;y<14-Math.abs(x)*.4;y++)b.set(x,y,6,(x+20)%3?R:'#5b2030','cloth');b.box(-7,5,10,7,5,22,R,'cloth');for(let i=0;i<4;i++)b.box(-9-i,4-i,11+i*3,9+i,4-i,14+i*3,W,'pol');
 // zavesy po bokoch priecelia
 for(const s of[-1,1])for(let y=8;y<34;y++){const w=4+Math.round(((y-20)/14)**2*3);for(let i=0;i<w;i++)b.set(s*(23-i)+0,y,7+(i%2),i%2?R:'#5b2030','cloth')}
 // rad masiek na zabradliach
 const mc=['#c98f5e','#8f98a6','#f0d6c4','#d9793a','#d8c3a8','#e9e6df'];for(const s of[-1,1])for(let i=0;i<4;i++){const x=s*9,z=20+i*7;b.box(x-1,1,z-1,x+1,6,z+1,W2,'pol');b.ell(x,10,z,2.6,3.6,1.6,mc[(i+(s>0?3:0))%6]);b.set(x-1,11,z+2,'#101014');b.set(x+1,11,z+2,'#101014')}}
else{// cudzinec vidi opusteny sklad
 b.box(-26,1,-26,26,22,10,(x,y,z)=>hsh(x>>1,y>>1,z>>1)>.9?'#4a4038':'#6b5a48','plank');for(let i=0;i<14;i++)b.box(-28+i*0,23+i,-28+i*1.4,28,23+i,12-i*1.4,(x,y,z)=>hsh(x>>2,y,z>>2)>.88?undefined:'#4c3a30','roof');b.box(-7,1,11,7,15,11,(x,y)=>Math.abs(x)==7||y==15||Math.abs(Math.abs(x)-y*.45)<1?'#3a2c22':'#554434','plank');for(const x of[-19,-13,13,19])b.box(x-2,10,11,x+2,15,11,(a,c)=>(a+c)%3==0?'#554434':'#16161a','plank');for(let i=0;i<40;i++){const x=-34+rn()*68,z=14+rn()*20;if(Math.abs(x)>8)b.box(x,1,z,x,2+rn()*3,z,'#4a5238')}for(const[x,z]of[[-31,2],[-31,8],[31,0],[33,6]])b.box(x-3,1,z-3,x+3,6,z+2,'#5a4632','chis')}
S.add(b.mesh(M));
wisps(90,()=>{const a=rn()*6.3,r=20+rn()*70;return[Math.cos(a)*r,-20+rn()*110,Math.sin(a)*r]},.7);
cam.fov=32;cam.updateProjectionMatrix();cam.position.set(46,42,205);cam.lookAt(0,20,0);done();
