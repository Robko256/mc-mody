// Jednoduche podoby clenov Elity: 1 voxel = 1 pixel modelu, velke kvadre, jeden vyrazny prvok, 3-4 farby a jedna svietiaca
import{G,at,hsh,T}from'./lib.js';
const o={range:4,la:.5,v:.03};
export const grp=(...k)=>{const g=new T.Group();g.add(...k.filter(Boolean));return g};
export const tex=(a,b,c)=>(x,y,z)=>{const h=hsh(x,y>>1,z);return h>.86?b:h<.12?c:a};
// kvader w,h,d vycentrovany v x,z; rag = roztrhany spodok
export const box=(w,h,d,c,{x=0,y=0,z=0,rag=0,fn}={})=>{const g=new G(),X=x-(w>>1),Z=z-(d>>1);g.box(X,y,Z,X+w-1,y+h-1,Z+d-1,(a,b,e)=>rag&&b<y+Math.floor(hsh(a>>1,e>>1,7)*(rag+1))?undefined:typeof c=='function'?c(a,b,e):c);fn&&fn(g);return g};
export const m=(g,x=0,y=0,z=0,ry=0,rx=0,rz=0)=>at(g.mesh(o),x,y,z,ry,rx,rz);
const GLOW=(g,a,b,c,d,e,f,col)=>g.box(a,b,c,d,e,f,col,'flat',1);
// ---------------------------------------------------------------- Nekromant
const NK={r:['#ff3344','#ffb0a8'],t:['#2fe0dc','#c8fff8']};
export function kosa(k='r'){const[E,E2]=NK[k],IR=tex('#3f3a48','#4c4656','#332f3b'),BO='#e2d8c4';const g=new G();
 g.box(-1,-22,-1,0,20,0,tex('#4a2f2a','#5a3a32','#3c2622'));for(const y of[-22,-8,6])g.box(-1,y,-1,0,y+1,0,BO);
 g.box(-2,20,-2,1,24,1,IR);GLOW(g,-2,21,-2,1,22,1,E);
 const st=[[2,5,20,24],[6,9,20,25],[10,13,19,24],[14,16,17,22],[17,18,14,19],[19,20,10,15]];
 for(const[a,b,c,d]of st){g.box(a,c+2,-1,b,d,0,IR);g.box(a,c,-1,b,c+1,0,BO);GLOW(g,a,c+2,-1,b,c+2,0,E)}
 g.box(-6,22,-1,-3,23,0,IR);return g}
export function nekro(k='r'){const[E,E2]=NK[k],R=tex('#2a2634','#332e3f','#221f2b'),CL=tex(k=='r'?'#5e1524':'#0e4a4c',k=='r'?'#6e1a2b':'#125a5c',k=='r'?'#4d101c':'#0b3c3e'),BO=tex('#e2d8c4','#efe7d6','#cdc2ac'),IR='#4c4656';
 const skirt=box(12,14,8,R,{rag:3,fn:g=>g.box(-2,0,3,1,13,4,CL)}),body=box(8,12,5,R,{fn:g=>{for(const y of[3,6,9])g.box(-3,y,2,2,y,3,BO);g.box(-1,2,2,0,10,3,BO);GLOW(g,-1,6,3,0,7,3,E)}}),
 head=box(8,7,8,BO,{y:1,fn:g=>{g.box(-3,0,-2,2,0,3,BO);g.box(-4,1,3,3,1,3,(x)=>x&1?'#241d22':'#e2d8c4');for(const x of[-3,1])g.box(x,4,3,x+1,5,3,'#17121a'),GLOW(g,x,4,3,x+1,4,3,E);g.box(-1,3,3,0,3,3,'#17121a');g.box(-5,1,-5,4,9,2,(x,y,z)=>x==-5||x==4||y==9||z==-5?R(x,y,z):undefined)}}),
 crown=new G();for(let i=-4;i<=3;i++){crown.box(i,0,3,i,1,3,IR);crown.box(i,0,-4,i,1,-4,IR)}for(let z=-4;z<=3;z++){crown.box(-5,0,z,-5,1,z,IR);crown.box(4,0,z,4,1,z,IR)}for(const[x,h]of[[-5,4],[-2,3],[1,3],[4,4]])crown.box(x,2,3,x,1+h,3,IR);crown.box(-1,2,3,0,6,3,IR);GLOW(crown,-1,1,4,0,2,4,E);for(const x of[-5,4])crown.box(x,2,-4,x,4,-4,IR);
 const arm=()=>box(4,11,4,R,{y:-10,fn:g=>{g.box(-3,-10,-3,2,-6,2,(x,y,z)=>y==-10?CL(x,y,z):R(x,y,z));g.box(-1,-13,-1,0,-11,0,BO)}});
 return grp(m(skirt),m(body,0,13,0),m(box(18,4,8,CL,{y:22,rag:1})),m(box(5,3,5,BO,{y:25}),-8,0,0),m(box(5,3,5,BO,{y:25}),8,0,0),m(box(14,24,1,CL,{y:-24,rag:4}),0,25,-4,0,.13),m(head,0,26,0),m(crown,0,35,0),m(arm(),-7,24,0,0,-.75,-.15),m(arm(),7,24,0,0,-.1,.16),m(kosa(k),-9,22,9,2.75,0,-.05))}
export function duch(k='r'){const[E,E2]=NK[k];return m(box(5,5,5,'#f4efe6',{fn:g=>{GLOW(g,-2,2,2,-2,3,2,E);GLOW(g,1,2,2,1,3,2,E);g.box(-1,0,2,0,0,2,'#1a0b10');GLOW(g,-2,-2,-2,1,-1,1,E);GLOW(g,-1,-5,-1,0,-3,0,E)}}))}
// ---------------------------------------------------------------- Dimenzionista
const DB='#4f86ff',DW=tex('#eef2fc','#ffffff','#d9e1f2'),DN=tex('#17224e','#1d2b60','#121b40');
export function prsten(r,gap,c=DW,w=2){const g=new G();for(let x=-r;x<=r;x++)for(let y=-r;y<=r;y++){const d=Math.max(Math.abs(x),Math.abs(y),(Math.abs(x)+Math.abs(y))*.72);if(d<=r&&d>r-w&&!gap(x,y))g.set(x,y,0,typeof c=='function'?c(x,y,0):c)}return g}
export function astrolab(){const a=prsten(9,()=>0,'#93a3c9',2),b=prsten(6,()=>0,DW,2);for(const[x,y]of[[9,0],[-9,0],[0,9],[0,-9]])GLOW(a,x-1,y-1,-1,x,y,0,DB);const s=new G();GLOW(s,-2,-2,-2,1,1,1,DB);s.box(-1,-15,-1,0,-10,0,'#93a3c9');const w=(x,y,c)=>m(box(3,3,3,c),x,y,2);return grp(m(a),m(b,0,0,0,1.0),m(s),w(6,5,'#4fae4a'),w(-7,3,'#d2552a'),w(3,-7,'#8a5bd6'))}
export function dimen(){
 const legs=x=>m(box(4,12,4,DN,{fn:g=>g.box(-2,0,-2,1,3,2,DW)}),x,0,0),body=box(8,12,4,DN,{y:12,fn:g=>{g.box(-2,12,2,1,23,2,DW);g.box(-4,13,-2,3,14,2,DW);GLOW(g,-1,13,3,0,14,3,DB)}}),
 coat=box(10,14,6,DN,{fn:g=>{g.box(-2,0,2,1,13,3,undefined);for(let y=0;y<14;y++)for(const x of[-2,-1,0,1])g.set(x,y,2,null);g.box(-5,0,-3,4,1,2,(x,y,z)=>x>-3&&x<2&&z==2?undefined:DW(x,y,z))}}),
 head=box(8,8,8,DW,{fn:g=>{for(let i=-4;i<=3;i++)g.set(i,Math.round(4+i*.6),3,DB,'flat',1);g.box(-3,5,3,-2,5,3,'#17224e');g.box(1,3,3,2,3,3,'#17224e');g.box(-5,0,-5,4,8,1,(x,y,z)=>x==-5||x==4||y==8||z==-5?DN(x,y,z):undefined);g.box(-5,8,1,4,8,1,DW)}}),
 arm=()=>box(4,12,4,DN,{y:-10,fn:g=>{g.box(-3,-9,-3,2,-4,2,DW);g.box(-3,-6,-3,2,-6,2,DB,'flat',1);g.box(-2,-10,-2,1,-10,1,'#eef2fc')}}),
 halo=prsten(12,(x,y)=>y<-3||Math.abs(x-y-3)<2);GLOW(halo,-1,11,0,0,14,0,DB);GLOW(halo,-14,-1,0,-11,0,0,DB);GLOW(halo,11,-1,0,14,0,0,DB);
 const bits=new G();for(const[x,y,z,s]of[[-8,3,3,1],[8,6,-3,2],[-9,8,-4,2],[9,1,2,1],[-6,0,-5,1]])bits.box(x,y,z,x+s-1,y+s-1,z+s-1,s>1?'#17224e':DB,'flat',s>1?0:1);
 return grp(legs(-2),legs(2),m(coat,0,4,0),m(body),m(head,0,24,0),m(halo,0,30,-7),m(arm(),-6,22,0,0,-.1,-.14),m(arm(),6,22,0,0,-1.25,.1),m(box(6,3,6,DW),-7,22,0),m(box(6,3,6,DW),7,22,0),m(bits),at(astrolab(),13,27,15,.35,0,0,.8))}
// ---------------------------------------------------------------- Prizrak
const PK=tex('#211e28','#292532','#1a1720'),PS='#cfd3de',PW=tex('#f2f1f5','#ffffff','#dfdee6');
export const MASK={biela:()=>box(8,9,2,PW,{fn:g=>{g.box(-3,5,0,-2,5,0,'#17141c');g.box(1,5,0,2,5,0,'#17141c');g.box(-1,1,0,0,1,0,'#17141c');g.set(-4,0,0,null);g.set(3,0,0,null);g.set(-4,0,-1,null);g.set(3,0,-1,null)}}),
 liska:()=>box(8,7,2,tex('#d9702c','#e88240','#c05e20'),{fn:g=>{g.box(-4,7,-1,-3,9,0,'#d9702c');g.box(2,7,-1,3,9,0,'#d9702c');g.box(-2,-1,-1,1,2,0,'#f2e6d2');g.box(-1,1,1,0,1,1,'#17141c');g.box(-3,4,0,-2,4,0,'#17141c');g.box(1,4,0,2,4,0,'#17141c')}}),
 kral:()=>box(8,8,2,'#e0b090',{fn:g=>{g.box(-4,7,-1,3,8,0,'#e8b83a');for(const x of[-4,-1,0,3])g.box(x,9,-1,x,10,0,'#e8b83a');g.box(-3,5,0,-2,5,0,'#17141c');g.box(1,5,0,2,5,0,'#17141c');g.box(-1,2,0,0,2,0,'#b0303a')}}),
 rytier:()=>box(8,9,2,tex('#7f8aa0','#93a0b8','#6d778c'),{fn:g=>{g.box(-3,5,0,2,5,0,'#17141c');for(const x of[-2,0])g.box(x,1,0,x,3,0,'#3a4150');g.box(-1,9,-1,0,12,0,'#b0303a')}})};
export function prizrak(){
 const robe=box(12,15,8,PK,{rag:4,fn:g=>{g.box(-1,0,3,-1,14,4,(x,y,z)=>y>2?PS:undefined);g.box(1,0,3,1,14,4,(x,y,z)=>y>1?PS:undefined)}}),body=box(8,11,5,PK,{y:14}),mant=box(16,5,8,PK,{y:20,fn:g=>{for(let x=-8;x<8;x++)for(const z of[-4,3]){const t=20+(Math.abs(x)%4>1?1:0);g.set(x,t,z,PS);if(t>20)g.set(x,20,z,null)}}}),
 hood=new G();hood.box(-6,-1,-6,5,10,3,(x,y,z)=>x==-6||x==5||y>=9||z==-6?(z==3?PS:PK(x,y,z)):undefined);hood.box(-3,11,-7,2,12,1,PK);hood.box(-2,9,-10,1,11,-7,PK);hood.box(-5,-1,-5,4,8,0,'#0c0a10');
 const arm=()=>box(5,12,5,PK,{y:-10,fn:g=>{g.box(-3,-10,-3,2,-7,2,(x,y,z)=>y==-10?PS:PK(x,y,z));g.box(-1,-13,-1,0,-11,0,'#f2f1f5')}});
 const sm=new G();for(const[x,z,s]of[[-10,2,3],[8,5,4],[-7,-7,4],[9,-5,3],[-4,8,2],[2,9,3]])sm.box(x,0,z,x+s-1,s-1,z+s-1,'#4d4a58');
 return grp(m(robe),m(body),m(mant),m(hood,0,24,0),m(MASK.biela(),0,24,2),m(arm(),-7,23,0,0,-.1,-.18),m(arm(),7,23,0,0,-1.2,.15),m(MASK.liska(),9,22,15,.15),m(MASK.rytier(),-15,33,-2,.25,0,.15),m(MASK.kral(),14,35,-3,-.25,0,-.15),m(sm))}
// ---------------------------------------------------------------- Architekt mysle
const AW=tex('#ece4d2','#f7f0e0','#d8cfba'),AC='#b8743c',AE='#35e6d5';
export function hlavolam(){const g=box(6,6,6,'#ece4d2');for(let a=-3;a<3;a++)for(let b=0;b<6;b++)if((a==-2&&b<5)||(b==4&&a>-2&&a<2)||(a==1&&b>0&&b<4)){GLOW(g,a,b,2,a,b,2,AE);GLOW(g,2,b,a,2,b,a,AE);GLOW(g,a,b,-3,a,b,-3,AE);GLOW(g,-3,b,a,-3,b,a,AE)}return m(g)}
export function architekt(){
 const robe=box(12,16,8,AW,{fn:g=>{g.box(-6,0,-4,5,1,3,AC);const L=[[-2,2],[-1,2],[0,2],[1,2],[1,3],[1,4],[0,5],[-1,5],[-2,5],[-2,6],[-2,7],[-1,8],[0,8],[1,8],[1,9],[1,10],[0,11],[-1,11],[-2,11],[-2,12],[-2,13]];for(const[x,y]of L)g.set(x,y,3,AE,'flat',1)}}),body=box(8,9,5,AW,{y:15}),
 collar=grp(m(box(16,3,10,AW,{y:22})),m(box(18,1,12,AC,{y:25}))),
 head=box(8,8,8,AW,{fn:g=>{for(const x of[-3,1])GLOW(g,x,4,3,x+1,4,3,AE);g.box(-3,5,3,-2,5,3,AC);g.box(1,5,3,2,5,3,AC);g.box(-1,1,3,0,1,3,'#8a7a62');GLOW(g,-3,1,3,-3,3,3,AE);GLOW(g,2,1,3,2,3,3,AE)}}),
 tw=(w,h)=>box(w,h,w,AW,{fn:g=>{const k=w>>1;g.box(-k-1,h,-k-1,w-k,h,w-k,AC);g.box(-k,h+1,-k,w-k-1,h+1,w-k-1,AC);if(w>3)g.box(-1,h+2,-1,0,h+4,0,AC);GLOW(g,-1,h-4,-k+w-1,0,h-3,-k+w-1,AE)}}),
 arm=()=>box(5,12,5,AW,{y:-10,fn:g=>{g.box(-3,-10,-3,2,-9,2,AC);g.box(-3,-7,-3,2,-7,2,AE,'flat',1);g.box(-1,-13,-1,0,-11,0,'#f7f0e0')}});
 return grp(m(robe),m(body),collar,m(head,0,26,0),m(box(10,2,10,AC,{y:34})),m(tw(6,14),0,36,0),m(tw(4,7),-5,36,2),m(tw(4,7),5,36,2),m(tw(3,5),-4,36,-3),m(tw(3,5),4,36,-3),m(arm(),-8,23,0,0,-.15,-.2),m(arm(),8,23,0,0,-1.15,.15),at(hlavolam(),10,26,16,.4,.2))}
// ---------------------------------------------------------------- Sudca
const SK=tex('#231f1c','#2c2723','#1b1815'),SG=tex('#d9a02e','#ecb743','#bd8822'),SW=tex('#efe9da','#fbf7ec','#dad2bf'),SE='#ffc94a';
export function vahy(){const g=new G();g.box(-16,0,-1,15,1,0,SG);g.box(-2,-1,-2,1,3,1,SG);GLOW(g,-1,0,1,0,1,1,SE);g.box(-1,4,-1,0,7,0,SG);const pan=(x,y,f)=>{for(let i=1;i<7;i++){g.box(x-3+(i>>1),y-6+i-1,0,x-3+(i>>1),y-6+i-1,0,'#8a6a24');g.box(x+2-(i>>1),y-6+i-1,0,x+2-(i>>1),y-6+i-1,0,'#8a6a24')}g.box(x-4,y-8,-3,x+3,y-7,2,SG);f(x,y-6)};pan(-14,0,(x,y)=>g.box(x-2,y,-2,x+1,y+1,1,'#3a342e'));pan(14,0,(x,y)=>GLOW(g,x-2,y,-2,x+1,y+1,1,SE));return g}
export function pecat(){const g=box(10,14,1,SW,{y:-7});g.box(-6,7,-1,5,8,1,SG);g.box(-6,-9,-1,5,-8,1,SG);for(const y of[4,2,0])g.box(-3,y,1,2,y,1,'#8a7a52');GLOW(g,-2,-6,1,1,-3,1,SE);return g}
export function sudca(){
 const robe=box(14,16,9,SK,{fn:g=>{g.box(-7,0,-4,6,1,4,SG);g.box(-3,0,4,2,15,4,SW);for(const y of[4,7,10])g.box(-2,y,5,1,y,5,SG)}}),body=box(9,9,6,SK,{y:15,fn:g=>{g.box(-2,15,3,1,23,3,SW);GLOW(g,-2,17,4,1,20,4,SE);g.box(-3,16,3,2,21,3,SG)}}),
 head=box(8,8,8,SW,{fn:g=>{GLOW(g,-4,4,4,3,5,4,SE);g.box(-1,1,3,0,1,3,'#8a7a62');g.box(-5,4,-5,4,9,1,SW);g.box(-6,-3,-3,-5,8,2,(x,y,z)=>y%3==0?'#bfb59d':SW(x,y,z));g.box(4,-3,-3,5,8,2,(x,y,z)=>y%3==0?'#bfb59d':SW(x,y,z))}}),
 arm=()=>box(5,12,5,SK,{y:-10,fn:g=>{g.box(-3,-10,-3,2,-9,2,SG);g.box(-1,-13,-1,0,-11,0,'#efe9da')}});
 const ch=new G();for(let i=0;i<7;i++)i&1?ch.box(-1,-i*3-2,0,0,-i*3,0,'#e8b83a'):ch.box(-1,-i*3-2,-1,0,-i*3,1,(x,y,z)=>y==-i*3-1&&z==0?undefined:'#d9a02e');
 return grp(m(robe),m(body),m(box(18,4,9,SK,{y:21,fn:g=>g.box(-9,21,-4,8,21,4,SG)})),m(head,0,25,0),m(vahy(),0,40,0),m(box(2,6,2,SG,{y:34})),m(arm(),-9,23,0,0,-.5,-.2),m(arm(),9,23,0,0,-1.0,.2),m(ch,11,16,13))}
// ---------------------------------------------------------------- Supreme (bez ruk, cierne slnko)
export function supreme(){const YG='#ffd98a',core=new G();for(let x=-9;x<9;x++)for(let y=-9;y<9;y++)for(let z=-9;z<9;z++){const a=[Math.abs(x+.5),Math.abs(y+.5),Math.abs(z+.5)].sort((p,q)=>q-p);if(a[0]<9&&a[0]+a[1]<14&&a[0]+a[1]+a[2]<19)core.set(x,y,z,'#0a080c')}
 const rim=prsten(11,()=>0,YG,2);const r1=new G();for(const v of prsten(17,(x,y)=>y<-4&&x>-4||x>12&&y>2,tex('#c98f2c','#dba23a','#b07a20'),3).m.values())r1.set(v.x,v.y,v.z,v.c);const g0=new G();for(const v of rim.m.values())g0.set(v.x,v.y,v.z,YG,'flat',1);
 const ray=new G();for(let i=0;i<7;i++){}const rays=grp(...Array.from({length:7},(_,i)=>{const a=(i-3)*.42;return m(box(2,i==3?16:11,1,i%2?'#fff1cf':'#ffd98a',{y:-14-(i==3?16:11),fn:g=>{for(const v of g.m.values())v.e=true}}),0,0,-1,0,0,a)}));
 const col=['#b57bff','#ff4a62','#4f86ff','#e6e2ec','#35e6d5','#ffc94a','#ff7a22'],w=grp(...col.map((c,i)=>{const a=Math.PI/2+i*Math.PI*2/7;return m(box(4,4,4,c),Math.cos(a)*24,Math.sin(a)*24,2,.5,.4)}));
 return grp(m(core),m(g0),m(r1,0,0,-3,.0,0,.2),rays,w)}
// ---------------------------------------------------------------- mierka
export function hrac(){const s='#c99672';return grp(m(box(8,12,4,tex('#3f6a86','#477493','#375e77'),{y:12})),m(box(8,12,4,tex('#3a3a56','#424262','#32324b'),{fn:g=>{g.box(-4,0,-2,3,1,1,'#4a4a4a');for(let y=0;y<12;y++)g.set(0,y,1,'#2b2b40')}})),m(box(4,12,4,(x,y)=>y>-3?'#3f6a86':s,{y:-10}),-6,22,0),m(box(4,12,4,(x,y)=>y>-3?'#3f6a86':s,{y:-10}),6,22,0),m(box(8,8,8,(x,y,z)=>y>5||z<-1&&y>1?'#3a271c':s,{fn:g=>{for(const x of[-3,1]){g.set(x+(x<0?0:1),4,3,'#f4f0ea');g.set(x+(x<0?1:0),4,3,'#3b4c7a')}g.box(-1,1,3,0,1,3,'#8d5a42')}}),0,24,0))}
