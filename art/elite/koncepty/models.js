import{G,GR,at,P,hsh}from'./lib.js';
const IR='#4f525e',ID='#30323c',IL='#959aab',BO='#d8ccb0',BD='#a39678',CL='#2a2634',CK='#1b1822',SI='#a9adbb';
export function scythe(){const g=new G();const sx=y=>Math.round(Math.sin(y/104*Math.PI*1.7)*2.4);
 for(let y=0;y<100;y++){const x=sx(y),b=y>62&&y<92;for(let a=-1;a<=1;a++)for(let c=-1;c<=1;c++)if(Math.abs(a)+Math.abs(c)<2)g.set(x+a,y,c,(y+a+c+99)%7<2&&y>24&&y<58?'#5b3a2c':a<0||c>0?'#2e2630':'#1c171f');
  if([6,22,60].some(k=>y>=k&&y<k+3))for(let a=-2;a<=2;a++)for(let c=-2;c<=2;c++)if(Math.abs(a)+Math.abs(c)<4)g.set(x+a,y,c,y%3==1?IL:IR,'flat',2);
  if(b){const k=(y-63)%6;if(k<4)for(let a=-2;a<=2;a++)for(let c=-2;c<=2;c++)if(Math.abs(a)+Math.abs(c)<(k==1||k==2?4:3))g.set(x+a,y,c,k==0?BD:BO);if(k==2){g.set(x-3,y,0,BO);g.set(x-4,y+1,0,BO);g.set(x-5,y+2,0,BD);g.set(x,y,3,BO);g.set(x,y,-3,BO)}}}
 for(let y=-9;y<0;y++){const w=y>-3?2:y>-6?1:0;for(let a=-w;a<=w;a++)for(let c=-w;c<=w;c++)if(Math.abs(a)+Math.abs(c)<=w)g.set(a,y,c,a<0?IL:IR,'flat',2)}
 const hx=sx(99),B=(p,t)=>[0,1].map(i=>(1-t)**3*p[0][i]+3*(1-t)**2*t*p[1][i]+3*(1-t)*t*t*p[2][i]+t**3*p[3][i]);
 const U=[[hx-2,111],[hx+26,124],[hx+58,112],[hx+72,66]],L=[[hx-2,95],[hx+24,107],[hx+50,98],[hx+72,66]];
 const cell=new Map();for(let i=0;i<=900;i++){const t=i/900,u=B(U,t),l=B(L,t);for(let k=0;k<=60;k++){const v=k/60,x=Math.round(l[0]+(u[0]-l[0])*v),y=Math.round(l[1]+(u[1]-l[1])*v);const K=x+','+y,o=cell.get(K)??[0,0,0];cell.set(K,[o[0]+t,o[1]+v,o[2]+1])}}for(const[k,o]of cell)cell.set(k,[o[0]/o[2],o[1]/o[2]]);
 for(const[k,[t,v]]of cell){const[x,y]=k.split(',').map(Number);let c,h,m=2;if(v<.13){c='#e4e8f2';h=0}else if(v<.3){c='#9aa1b3';h=0}else if(v<.4&&t<.86){c=P.g;h=0;m=1}else if(v<.78){c=(Math.round(t*34)%5==0&&v>.5)?'#6b7080':v<.5?'#5a5e6c':'#3b3e49';h=1}else{c=v>.92?'#6b7080':'#23242c';h=t>.8?1:2}
  if(m==1){g.set(x,y,0,ID);g.set(x,y,1,c,'flat',1);g.set(x,y,-1,c,'flat',1)}else for(let z=-h;z<=h;z++)g.set(x,y,z,c,'flat',m)}
 for(const t of[.16,.3,.44,.58,.71]){const u=B(U,t),n=Math.round(9-t*4);for(let i=-2;i<n;i++)for(let a=0;a<=(n-i)/1.8;a++)for(let z=-1;z<=1;z++)if(z==0||i<n/2)g.set(u[0]+a-i*.4,u[1]+i,z,i>n-3?IL:'#2d2f39','flat',2)}
 for(let i=0;i<24;i++){const y=106-Math.round(i*i*.022)+Math.round(i*.35),w=Math.max(0,Math.round(4-i*.18));for(let a=-w;a<=w;a++)for(let z=-(i<9?2:i<17?1:0);z<=(i<9?2:i<17?1:0);z++)g.set(hx-5-i,y+a,z,a==-w?'#aab0c0':a==w?'#23242c':'#4a4d58','flat',2)}
 for(let a=-4;a<=4;a++)for(let b=-5;b<=5;b++)for(let c=-5;c<=5;c++){const R=Math.abs(a),Q=Math.hypot(b,c);if(Math.hypot(a,b,c)<3.6)g.set(hx+a,103+b,c,Math.hypot(a,b,c)<2.2?P.g2:P.g,'flat',1);else if(Q<5.6&&R==4||(Math.max(Math.abs(b),Math.abs(c))==5&&(R==4||Math.abs(b)==Math.abs(c)||b==0&&Math.abs(c)==5)))g.set(hx+a,103+b,c,R==4&&Math.max(Math.abs(b),Math.abs(c))==5?IL:IR,'flat',2)}
 for(let y=92;y<98;y++)for(let a=-4;a<=4;a++)for(let c=-3;c<=3;c++)if(Math.abs(a)+Math.abs(c)<6)g.set(hx+a,y,c,y==92||y==97?IL:ID,'flat',2);
 return g}
export function necro(){const b=new G(),fold=(x,z)=>Math.sin(Math.atan2(z,x)*13);const cl=(f)=>f>.55?'#3a3447':f>-.3?CL:CK;
 // cizmy a nohy
 for(const s of[0,1]){const X=s?1:-8;b.box(X,0,-5,X+7,2,6,'#25222c');b.box(X,3,-4,X+7,21,3,(x,y)=>y==12||y==13?IL:y<12?'#292631':'#1a1820','flat');b.box(X+1,4,4,X+6,13,4,(x,y)=>y>11?IL:x-X<3?IR:ID,'flat',2);b.box(X+2,8,5,X+4,15,5,IL,'flat',2);b.box(X,0,7,X+7,1,7,IR,'flat',2)}
 // plast: dlhy kabat, vpredu otvoreny
 for(let y=2;y<27;y++){const w=9+(27-y)*.36,d=6+(27-y)*.32;for(let x=-Math.ceil(w);x<=w;x++)for(let z=-Math.ceil(d);z<=d;z++){const q=(Math.abs(x/w))**3+(Math.abs(z/d))**3;if(q>1||q<.62)continue;const op=(26-y)*.3+1.5;if(z>0&&Math.abs(x)<op)continue;const F=fold(x,z);if(y<2+Math.floor((F+1)*1.6))continue;const tr=(z>0&&Math.abs(x)<op+1.3)||y==5+Math.floor((F+1)*.8);b.set(x,y,z,tr?SI:cl(F))}}
 // trup
 b.box(-8,24,-5,7,47,4,(x,y,z)=>y<28?'#17141c':Math.abs(x+.5)<2?'#100e14':CL);
 for(let y=27;y<48;y++){const e=Math.round((y-27)*.22)+2;for(const s of[-1,1]){const X=s<0?-1-e:e;b.set(X,y,5,SI);for(let i=1;i<3;i++)b.set(X+s*i,y,5,i==1?'#3a3345':'#2b2634')}}
 // kostene rebra ako brnenie, hrudny kryštal
 for(let k=0;k<4;k++)for(let i=0;i<6-(k==3?1:0);i++){const y=42-k*4-Math.round(i*i*.09);for(const s of[-1,1]){const X=s<0?-2-i:1+i;b.set(X,y,6,i>4?BD:BO);if(i<4)b.set(X,y-1,6,BD)}}
 b.box(-1,28,5,0,44,6,BO);b.box(-3,38,6,2,44,7,(x,y)=>Math.abs(x+.5)+Math.abs(y-41)<4?IL:undefined,'flat',2);b.box(-2,39,8,1,43,8,(x,y)=>Math.abs(x+.5)+Math.abs(y-41)<2.6?(y>41?P.g2:P.g):undefined,'flat',1);
 // opasok, retaz a kluce od ciel
 b.box(-9,24,-6,8,26,5,(x,y)=>y==25?IR:ID,'flat',2);b.box(-3,23,6,2,27,6,IL,'flat',2);b.box(-2,24,7,1,26,7,ID,'flat',2);
 for(let i=0;i<9;i++){b.set(4+i*.5,23-Math.round(Math.sin(i/8*3.1)*3),8,i%2?IL:IR,'flat',2)}for(const[x,h]of[[8,8],[10,10],[12,7]]){b.box(x,22-h,9,x,22,9,IL,'flat',2);b.box(x,22-h,9,x+1,22-h+1,9,IL,'flat',2);b.set(x+1,22-h+3,9,IL,'flat',2);b.box(x-1,21,9,x+1,23,9,IR,'flat',2)}
 // plast vzadu
 for(let y=1;y<48;y++){const u=(47-y)/46,w=11+u*10,z0=-7-u*u*9;for(let x=-Math.round(w);x<=w;x++){const F=Math.sin(x*.9),z=z0-F*.9+Math.abs(x)*.12*(1-u);if(y<1+Math.abs(Math.sin(x*1.7))*5)continue;const n=Math.abs(x),e=w-n<1.4,z1=Math.round(z);b.set(x,y,z1,e?SI:F>.4?'#383245':F<-.5?CK:CL);b.set(x,y,z1+1,e?SI:F>0?P.cl:P.d);if(y>8&&y<14&&((n+y)%9==0||(n-y+90)%9==0))b.set(x,y,z1-1,SI)}}
 // naramenniky: tri vrstvy
 for(const s of[-1,1])for(let k=0;k<3;k++){const cx=s*(10.5+k*1.8)-.5,cy=47-k*3.4,rx=7.4-k*.3;b.ell(cx,cy,-.5,rx,5,8.2-k*.5,(x,y,z)=>y<cy-1?undefined:(y<cy+.5?SI:hsh(x>>1,y,z>>1)>.75?'#3b3d49':'#2a2b35'),'flat',2,(x,y,z,v)=>v>.55&&(s>0?x>5:x<-6))}
 for(const s of[-1,1])for(let i=0;i<8;i++){const w=i<3?1:0;b.box(Math.round(s*(13+i*.7)-.5)-w,51+i,-1-w,Math.round(s*(13+i*.7)-.5)+w,51+i,w,i>5?BO:BD)}
 // golier
 for(let y=46;y<58;y++){const w=9+(y-46)*.55;for(let x=-Math.round(w);x<=w-1;x++){const z=-7-(y-46)*.3+Math.max(0,Math.abs(x+.5)-6)*.9;if(y>54+Math.abs(x)*.25-1&&y>55)continue;b.set(x,y,z,y>=54?SI:'#1a1720');b.set(x,y,z+1,P.cl)}}
 // hlava: ciernota, kostena polmaska
 b.box(-8,48,-8,7,63,6,'#0a090c');
 const M=['................','.....######.....','...##########...','..############..','..#+########+#..','.##..######..##.','.#....####....#.','.#....#..#....#.','.##..+#..#+..##.','..####....####..','...##########...','....#.#..#.#....','....#.#..#.#....','................','................','................'];
 M.forEach((r,j)=>[...r].forEach((c,i)=>{if(c=='.')return;const y=63-j,x=i-8;b.set(x,y,7,c=='+'?BD:'#ded4bc');if((j==4||j==3)&&i>1&&i<14)b.set(x,y,8,'#e8dfc8');if(j==8||j==9)if(i<5||i>10)b.set(x,y,8,'#cdc1a3')}));
 for(const s of[-1,1])for(let i=0;i<3;i++){const X=s<0?-3-i:2+i;b.set(X,56+(i>1?1:0),7,P.g2,'flat',1)}
 // kapucna
 for(let y=46;y<70;y++)for(let z=-13;z<=10;z++)for(let x=-11;x<=10;x++){const X=x+.5,top=y>58?(y-58)/10.5:0,w=10.6*Math.sqrt(Math.max(0,1-top*top)),zb=-11-(y>56?(y-56)*.18:0),zf=y>60?10-(y-60)*.35:9;if(Math.abs(X)>w||z<zb||z>zf)continue;const in1=Math.abs(X)<w-1.7&&z>zb+1.8&&y<66.2;if(in1)continue;if(z>6&&Math.abs(X)<8.6&&y<64.6-(Math.abs(X)>6?2:0))continue;const ed=z>=Math.floor(zf)-0&&true;b.set(x,y,z,ed?SI:Math.sin(z*.8+y*.25)>.5?'#383245':CL)}
 // zelezna koruna
 const sp=[[-10,11],[-7,8],[-4,12],[0,17],[4,12],[7,8],[10,11]];for(const[x,h]of sp){const z=Math.round(9-Math.abs(x)*.35),X=x>0?x-1:x;for(let i=0;i<h;i++){const w=i<3?1:0;b.box(X-w,63+i-Math.round(Math.abs(x)*.12),z,X+w,63+i-Math.round(Math.abs(x)*.12),z+(i<h*.5?1:0),i>h-3?'#c2c7d6':i%4==0?IL:'#3a3c48','flat',2)}}
 b.box(-11,61,8,10,63,9,(x,y,z)=>Math.abs(x+.5)>10&&z>8?undefined:y==62?IR:IL,'flat',2);for(const s of[-1,1]){b.box(s<0?-12:11,61,-6,s<0?-12:11,63,8,(x,y)=>y==62?IR:IL,'flat',2);for(const z of[2,-4])for(let i=0;i<8;i++)b.set(s<0?-12:11,64+i,z,i>5?'#c2c7d6':'#3a3c48','flat',2)}
 b.box(-2,60,10,1,64,10,(x,y)=>Math.abs(x+.5)+Math.abs(y-62)<3?P.g:undefined,'flat',1);
 // ruky (pivot v ramene)
 const arm=()=>{const a=new G();for(let y=-22;y<3;y++){const w=4+(y<-8?(-8-y)*.13:0);for(let x=-Math.round(w);x<w;x++)for(let z=-Math.round(w);z<w;z++){const o=Math.max(Math.abs(x+.5),Math.abs(z+.5));if(y<-19&&o<w-1.2)continue;a.set(x,y,z,y==-22||y==-20?SI:Math.sin((x+z)*1.2)>.4?'#3a3447':CL)}}
  a.box(-3,-26,-3,2,-17,2,(x,y,z)=>y<-22?BO:ID);a.box(-3,-22,-3,2,-22,2,IL,'flat',2);for(let i=0;i<4;i++){a.box(-3+i*1.6|0,-30,2,-3+i*1.6|0,-26,2,i%2?BD:BO);a.box(-3+i*1.6|0,-30,-1,-3+i*1.6|0,-30,2,BO)}a.box(-4,-27,-2,-4,-25,1,BD);return a};
 const o={range:9,la:.9,v:.1};const f=GR(b.mesh(o));const ra=at(arm().mesh(o),-13,45,0,0,-.62,-.62),la=at(arm().mesh(o),13,45,0,0,-.95,.42);f.add(ra,la);
 const s=f.kosa=at(scythe().mesh(o),-35,8,17,-.3,.02,.03,.86);f.add(s);
 const fl=new G();for(let y=0;y<13;y++){const w=y<3?y+1:y<7?3.4:(13-y)*.5;for(let x=-4;x<=4;x++)for(let z=-4;z<=4;z++)if(Math.hypot(x-Math.sin(y*.7)*.8,z)<w)fl.set(x,y,z,Math.hypot(x,z)<w*.5&&y<8?P.g2:P.g,'flat',1)}f.add(at(fl.mesh({light:0}),24,34,27));
 return f}
// ---- nemrtvi, 1 px = 1 voxel, vlastne textury
const px=(c,v=.22)=>(x,y,z)=>c[Math.floor(hsh(x>>1,y>>1,z>>1)*c.length)];
export function mob(k,stone,plain){const g=new G(),o={range:6,la:.7};const St=stone?['#3a3a44','#43434e','#34343d']:0;const pal={zombie:['#6d8a63','#5d7955','#7a966d'],skeleton:['#c9c7bf','#b6b4ac','#d6d4cc'],wither:['#2b2b2f','#36363b','#222226'],drowned:['#5f9088','#4e7d77','#6fa197']}[k];const e=(x,y,z)=>g.set(x,y,z,plain?'#16161c':P.g,'flat',plain?0:1);
 const head=(Y,c)=>{g.box(-4,Y,-4,3,Y+7,3,c);if(k!='zombie'&&k!='drowned'||0){g.box(-3,Y+3,3,-2,Y+4,3,'#0d0d10');g.box(1,Y+3,3,2,Y+4,3,'#0d0d10');g.box(-1,Y+2,3,0,Y+2,3,'#1a1a1e');g.box(-3,Y,3,2,Y,3,(x)=>x%2?'#1a1a1e':undefined)}e(-3,Y+3,3);e(-2,Y+3,3);e(1,Y+3,3);e(2,Y+3,3)};
 const c=px(St||pal||['#777']);const collar=(Y)=>{if(plain)return;for(let x=-5;x<=4;x++)for(let z=-3;z<=2;z++)if(x==-5||x==4||z==-3||z==2)g.set(x,Y,z,(x+z)%2?'#8b90a0':'#4a4d58','flat',2);g.set(-1,Y-1,3,P.g,'flat',1);g.set(0,Y-1,3,P.g,'flat',1)};
 if(k=='zombie'||k=='drowned'){const sh=px(St||(k=='zombie'?['#3a4c58','#33434e','#425663']:['#6a5a3c','#5a4c33','#3f6a5c'])),tr=px(St||(k=='zombie'?['#34304a','#2c2940']:['#3d4a3a','#4a3f2c']));g.box(-4,0,-2,3,11,1,(x,y,z)=>(x==-1||x==0)&&y<10?(x==0&&0?0:'#1a1822'):y<2?c(x,y,z):tr(x,y,z));g.box(-4,12,-2,3,23,1,sh);head(24,c);for(const X of[-8,4])if(k=='zombie'){g.box(X,20,-2,X+3,23,9,(x,y,z)=>z>2?c(x,y,z):sh(x,y,z))}else g.box(X,12,-2,X+3,23,1,(x,y,z)=>y<17?c(x,y,z):sh(x,y,z));
  if(k=='drowned'){g.box(5,2,2,5,38,2,'#7fb0a4','flat',2);for(const X of[3,5,7])g.box(X,36,2,X,42,2,'#a7d6c8','flat',2);g.box(3,36,2,7,36,2,'#7fb0a4','flat',2)}else{g.box(-4,31,-4,3,32,3,'#4a4d58','flat',2);g.box(-5,30,-5,4,30,4,(x,y,z)=>x==-5||x==4||z==-5||z==4?'#8b90a0':undefined,'flat',2)}collar(23)}
 if(k=='skeleton'||k=='wither'){const n=k=='wither';for(const X of[-3,1])g.box(X,0,-1,X+1,11,0,c);g.box(-3,10,-1,2,11,0,c);g.box(-1,12,-1,0,23,0,c);for(const y of[14,17,20,22])g.box(-4,y,-2,3,y,1,(x,z0,z)=>x==-4||x==3||z==-2||z==1?c(x,y,z):undefined);g.box(-5,22,-1,4,23,0,c);head(24,c);g.box(-6,12,-1,-5,23,0,c);for(let i=0;i<11;i++)g.box(4,21,i,5,22,i,c);
  if(n){g.box(4,18,9,5,25,10,'#5b3a2c');g.box(3,25,8,6,26,11,'#8b90a0','flat',2);g.box(4,27,8,5,46,10,(x,y,z)=>z==8||y>44?'#777c8a':'#3a3c46','flat',2);g.box(-6,24,-3,-5,24,2,'#8b90a0');g.box(-9,8,1,-3,22,2,(x,y,z)=>z==2?(x==-9||x==-3||y==8||y==22?'#8b90a0':Math.abs(x+6)+Math.abs(y-15)<3?P.d:'#26262c'):'#26262c','flat',2)}
  else for(let i=-9;i<=9;i++){const z=12+Math.round(Math.sqrt(90-i*i)*.42);g.set(4,21+i,z,'#6b4a34');g.set(5,21+i,z,'#6b4a34');g.set(5,21+i,12,'#cfcfd6')}collar(23)}
 if(k=='horse'){const d=px(St||['#cdcbc2','#bdbbb2','#dad8d0']);for(const[X,Z]of[[-4,-10],[2,-10],[-4,8],[2,8]]){g.box(X,0,Z,X+2,15,Z+2,(x,y,z)=>y<3?'#5b5a55':(x==X+1&&z==Z+1)||y>12||y==7?d(x,y,z):d(x,y,z))}
  g.box(-1,24,-11,1,26,11,d);for(let z=-9;z<=9;z+=3)g.box(-5,15,z,4,25,z,(x,y)=>x==-5||x==4||y==15&&Math.abs(x+.5)>1||y==25?d(x,y,z):undefined);g.box(-4,20,-12,3,25,-10,d);g.box(-4,18,9,3,25,11,d);
  for(let i=0;i<11;i++){g.box(-2,20+i,9+i,1,25+i,13+i,d);g.box(-1,26+i,8+i,0,27+i,9+i,'#4a4752')}g.box(-3,29,18,2,35,24,d);g.box(-2,27,25,1,32,31,d);g.box(-2,26,25,1,26,30,(x)=>x%2?'#1a1a1e':'#cdcbc2');for(const X of[-3,2]){e(X,33,22);e(X,33,23)}for(const X of[-2,1])g.set(X,30,31,'#1a1a1e');g.box(-3,36,18,-2,38,19,d);g.box(1,36,18,2,38,19,d);
  g.box(-5,26,-5,4,27,5,'#25222c');g.box(-6,16,-4,-6,26,4,(x,y)=>y<18?'#a9adbb':P.cl);g.box(5,16,-4,5,26,4,(x,y)=>y<18?'#a9adbb':P.cl);g.box(-4,27,-5,3,29,-4,'#4a4d58','flat',2);for(let i=0;i<12;i++)g.box(-1,24-i,-12-(i>>2),0,24-i,-12-(i>>2),d)}
 if(k=='phantom'){const d=px(St||['#3c4a7a','#33406b','#465588']);g.box(-3,0,-6,2,2,7,d);g.box(-3,0,8,2,3,13,d);for(const X of[-3,-2,1,2])e(X,2,13);for(const s of[-1,1])for(let i=0;i<22;i++){const X=s<0?-4-i:3+i,y=1+Math.round(Math.sin(i/22*3)*5),w=i<11?0:3;g.box(X,y,-5+w,X,y,4-(i>14?i-14:0)*.4|0,(x,yy,z)=>z==4-(i>14?i-14:0)*.4|0||i%7==6?'#c9c7bf':d(x,yy,z));if(i<12)g.set(X,y+1,3,'#c9c7bf')}for(let i=0;i<14;i++)g.box(-1,1,-7-i,0,1+(i<7?1:0),-7-i,d)}
 return g.mesh(o)}
