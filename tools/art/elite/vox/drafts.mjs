// Dimenzionista a Prízrak: NÁVRHY podoby z vlákna o členoch Elity (/mnt/project-files/elite/prizrak/render/fig.js), zakladateľ ich
// ešte neschválil. Kresba je prevzatá, len rozdelená na časti tela; natočené diely stoja rovno.
// Mierka 4 kocky na 1 bod modelu hráča (chodidlá 0, bedrá 48, krk 96).
import { G as Base, hsh } from './vox.mjs';
class G extends Base {
  set(x, y, z, c, t, o = 0) { return super.set(x, y, z, c, o); }
  box(a, b, c, d, e, f, col, t, o = 0) { for (let x = a; x <= d; x++) for (let y = b; y <= e; y++) for (let z = c; z <= f; z++) { const v = typeof col == 'function' ? col(x, y, z) : col; if (v !== undefined) this.set(x, y, z, v, t, o); } return this; }
  ell(X, Y, Z, rx, ry, rz, col, t, o = 0) { for (let x = Math.floor(X - rx); x <= X + rx; x++) for (let y = Math.floor(Y - ry); y <= Y + ry; y++) for (let z = Math.floor(Z - rz); z <= Z + rz; z++) if (((x - X) / rx) ** 2 + ((y - Y) / ry) ** 2 + ((z - Z) / rz) ** 2 <= 1) this.set(x, y, z, col, t, o); return this; }
  mesh() { const m = { g: this, p: [0, 0, 0], position: { set: (...p) => { m.p = p; } } }; return m; }
}
const at = (m, x, y, z) => { m.p = [x, y, z]; return m; };
const part = (name, bone, pivot, ...ms) => { const g = new Base(); for (const m of ms) for (const v of m.g.m.values()) g.set(v.x + m.p[0], v.y + m.p[1], v.z + m.p[2], v.c, v.o); return { name, bone, pivot, g }; };
/** Zacelí dierky v stenách kreslených po kružnici: prázdna kocka s aspoň štyrmi plnými susedmi dostane ich farbu. */
const heal = (m, passes = 2) => { const g = m.g, D = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]; for (let i = 0; i < passes; i++) { const seen = new Set(), add = []; for (const v of g.m.values()) for (const d of D) { const x = v.x + d[0], y = v.y + d[1], z = v.z + d[2], k = x + ',' + y + ',' + z; if (seen.has(k) || g.has(x, y, z)) continue; seen.add(k); const n = D.map(e => g.get(x + e[0], y + e[1], z + e[2])).filter(Boolean); if (n.length >= 4) add.push([x, y, z, n[0].c, n[0].o]); } for (const a of add) Base.prototype.set.call(g, ...a); } return m; };
export const GLOW = { dimenzionista: { g: '#4f86ff', g2: '#d3e4ff', d: '#1b3fa8', cl: '#223a80' }, prizrak: { g: '#dfe8f6', g2: '#ffffff', d: '#6d7a92', cl: '#3a4152' } }, P = {};
const o={range:9,la:.8,v:.05};
const mv=(g,x,y,z)=>{const m=g.mesh(o);m.position.set(x,y,z);return m};
export const lathe=(g,fn)=>fn(g);
const thin=(g,R,z0,cx,cy,w,fn,a0=0,a1=360)=>{for(let x=-R-1;x<=R+1;x++)for(let y=-R-1;y<=R+1;y++){const q=Math.hypot(x,y),a=(Math.atan2(y,x)*57.2958+360)%360;if(q>R||q<R-w||a<a0||a>a1)continue;const[c,e]=fn(a,q);if(c)g.set(cx+x,cy+y,z0,c,'flat',e)}};

const star2=(x,y,k)=>{const d=Math.hypot(x+.5,(y-62)*.9),rg=[13,15,24].some(q=>Math.abs(d-q)<.7),sp=Math.abs(((Math.atan2(y-62,x+.5)*57.3+360)%30)-15)<1.1&&d>15&&d<24;return rg?'#e6ebfa':sp?'#5a86ff':hsh(x>>1,y>>1,3)>.97?'#cfe0ff':k>.1?'#1b2650':'#141c3c'};
export function dimenzionista(opt={}){Object.assign(P,GLOW.dimenzionista);
 const W='#f1f3fa',W2='#d5dbea',W3='#aeb8d0',N='#0a0f24',N2='#141c3c',B='#2450e0',B2='#1a349a',S='#8d9bbd';
 const star=(x,y,z)=>{const h=hsh(x>>1,y>>1,z>>2);return h>.965?P.g2:h>.9?'#5a86ff':h>.72?'#16224e':h>.4?'#0e1636':N};
 const b=new G(),lg=[new G(),new G()],sk=[new G(),new G()],cp=new G();
 // nohy: nocne nohavice, biele cizmy s vyrezanou holenou
 for(const s of[-1,1]){const x0=s<0?-15:1;lg[s<0?0:1].box(x0,0,-7,x0+13,47,6,(x,y,z)=>{const u=x-x0;if(y<27){if(y<3)return N;const top=24+(z>0?Math.max(0,4-Math.abs(u-6.5))*.8:0);if(y>top)return N2;if(y>top-1.5)return B;if(z==6&&Math.abs(u-6.5)<1.2&&y>5&&y<22)return'#3f6dff';return u<2||u>11?W2:W}return(u+y*.12|0)%7==0?N2:N});lg[s<0?0:1].box(x0,3,7,x0+13,5,8,W2);lg[s<0?0:1].box(x0+1,0,7,x0+12,2,10,N);lg[s<0?0:1].box(x0+1,3,7,x0+12,4,10,W);for(let i=0;i<5;i++)lg[s<0?0:1].box(x0+3+i*.5,24+i,7,x0+10-i*.5,24+i,7,i==4?B:W)}
 // trup: priliehavy biely kabat, sikme zapinanie odhali hviezdnu tmu
 b.box(-16,48,-8,15,95,7,(x,y,z)=>{const e=(y-60)*.62-9;if(z==7){const d=x-e;if(y>58&&d>0&&d<13-(y-58)*.06)return star(x,y,z);if(y>58&&(d>-1.6&&d<=0||d>=13-(y-58)*.06&&d<14.4-(y-58)*.06))return B}const m=Math.abs(x+.5),wst=9.5+Math.abs(y-62)*.16;if(z>-8&&m>wst&&y<90)return m-wst<1.2?B:N2;if(z==-8)return N2;return m>wst-2?W2:(z==7&&m<.7&&y<60)?W3:W});
 for(const[x,y]of[[-3,66],[1,70],[-1,75],[4,79],[8,84],[6,89],[2,85]])b.box(x,y,8,x+1,y+1,8,P.g2,'flat',1);
 b.box(-17,50,-9,16,56,8,(x,y,z)=>y==50||y==56?S:N,'flat',2);b.box(-5,49,9,4,57,9,S,'flat',2);b.box(-3,51,10,2,55,10,P.g,'flat',1);
 // sukna kabata: dlha, vpredu rozovreta, spodok sa rozpada na stvorce
 for(let y=6;y<51;y++){const t=(51-y)/45,rx=17+t*9,rz=9+t*10,op=1.5+t*13;for(let x=-28;x<=27;x++)for(let z=-20;z<=20;z++){const q=Math.max(Math.abs(x+.5)/rx,Math.abs(z)/rz),qi=Math.max(Math.abs(x+.5)/(rx-1.7),Math.abs(z)/(rz-1.7));if(q>1||qi<=1)continue;if(z>0&&Math.abs(x+.5)<op)continue;const cr=((x+.5)/rx)**8+(z/rz)**8>1.3;if(cr)continue;
   const cu=hsh(x>>2,y>>2,z>>2),lim=12+Math.abs(x+z)*.12;if(y<lim+14&&cu>(y-6)/24+.05)continue;const inn=Math.max(Math.abs(x+.5)/(rx-.9),Math.abs(z)/(rz-.9))<=1,ed=z>0&&Math.abs(x+.5)<op+1.5;sk[x<0?0:1].set(x,y,z,ed?B:inn?star(x,y,z):t<.12?W:(Math.abs(Math.round(y-20-Math.abs(x)*.5)%14)<1?B2:Math.round((x+z)/5)%2?N2:'#1b2650'),'flat',ed&&y%2?1:0)}}
 // ulomky, ktore odletuju
 for(let i=0;i<46;i++){const a=hsh(i,1,1)*6.28,r=20+hsh(i,2,1)*17,s=1+(hsh(i,3,1)*2.4|0),x=Math.cos(a)*r,z=Math.sin(a)*r-4,y=2+hsh(i,4,1)*20;if(z>8&&Math.abs(x)<18)continue;sk[x<0?0:1].box(x,y,z,x+s,y+s,z+s,i%4==0?P.g:i%3?W:B2,'flat',i%4==0?1:0)}
 // plast: zvonka biely, vnutri hviezdna obloha
 for(let y=10;y<98;y++){const t=(98-y)/88,h=17+t*16;for(let x=-Math.round(h);x<=Math.round(h)-1;x++){const z=-11-Math.round(t*9+Math.cos((x+.5)/h*1.4)*3*t+Math.sin(x*.42)*1.4*t);if(y<42&&hsh(x>>2,y>>2,5)>(y-8)/36)continue;const ed=Math.abs(x+.5)>h-2;cp.set(x,y,z-1,ed?W:star2(x,y,Math.sin(x*.42)));cp.set(x,y,z,star(x,y,1))}}
 // vysoky golier
 for(let y=94;y<110;y++){const k=(y-94)*.55;for(let x=-20-k;x<=19+k;x++){const e=Math.abs(x+.5);if(e<8)continue;const z=-11+Math.max(0,e-13)*1.5;if(z>9)continue;if(y>100+Math.min(9,(e-8)*.8))continue;for(let d=0;d<2;d++)b.set(x,y,z+d*(e<13?1:0),d||e>17+k?(e>18+k?B:W):N2)}}
 b.box(-9,94,-9,8,97,8,N);
 // vznasajuce sa naplecniky: tri platne s medzerou
 const pl=(s,n)=>{const g=new G();for(let i=0;i<n;i++){const w=17-i*3,y=i*5;for(let x=0;x<w;x++)for(let z=-10+i;z<=9-i;z++){const yy=y+Math.round(Math.sqrt(Math.max(0,1-(x/w)**2))*3-1),ed=x>w-2.2||Math.abs(z+.5)>8.4-i;for(let k=0;k<2;k++)g.set(s*x,yy-k,z,ed?(k?P.g:B):k?W3:i%2?W2:W,'flat',ed&&k?1:0)}}return g};
 const f=[mv(b,0,0,0)];const L=pl(1,3).mesh(o),R=pl(-1,2).mesh(o);f.push(at(L,17,97,0,0,0,-.16),at(R,-18,97,0,0,0,.12));
 // hlava: hladka porcelanova maska, sikmo rozrezana; horna cast je posunuta
 const h=new G(),cut=(x)=>17+x*.42;for(let x=-16;x<16;x++)for(let y=0;y<32;y++)for(let z=-16;z<16;z++){const e=Math.max(Math.abs(x+.5),Math.abs(z+.5));if((Math.abs(x+.5)>14.4)+(Math.abs(z+.5)>14.4)+(y<1||y>30)>1)continue;const s=y-cut(x);if(Math.abs(s)<1.4)continue;const up=s>0,X=x+(up?4:0),Y=y+(up?1:0);if(Math.abs(s)<2.5){h.set(X,Y,z,e>14?P.g2:P.g,'flat',1);continue}
  let c=W;if(z<-9||y>29)c=(x+y)%9==0?N2:N;else if(z==15){const m=Math.abs(x+.5);c=m>12.5-Math.max(0,8-y)*.9?N:m>11-Math.max(0,8-y)*.9?W3:y<2?W3:m<1&&y>4&&y<13?W2:W}else c=z<-4?W2:W;h.set(X,Y,z,c)}
 // oci: velke mandlove jamy; rez ich rozdelil, kazde je v inej vyske
 const eye=(x,y,dir)=>{for(let i=0;i<10;i++){const X=dir>0?x+i:x+9-i,t=Math.round(i*.42),hgt=i<1?2:i>8?2:3;for(let j=-1;j<=hgt;j++){const g=j>=0&&j<hgt&&i>0&&i<9;h.set(X,y-t-j,15,g?(i>2&&i<7&&j==1?'#ffffff':P.g):'#0a1030','flat',g?1:0)}}};eye(-9,27,1);eye(1,15,-1);
 h.box(3,28,16,3,30,16,P.g,'flat',1);
 // kapucna: noc zvonka, biely lem, vzadu do spicky
 for(let y=-3;y<37;y++)for(let x=-23;x<=22;x++)for(let z=-23;z<=17;z++){const m=Math.abs(x+.5),top=34.5-m*m*.028,w=19.5-(y>24?(y-24)**2*.05:0)+(y<4?(4-y)*.5:0);const out=m>w||y>top||z<-20+Math.max(0,y-22)*.12;const inn=m<w-2&&y<top-2&&z>-18;if(out||inn)continue;if(z>12&&m<14&&y<28)continue;const front=z>=16;const gl=front&&!(m>w-1||y>top-1);if(gl){h.set(x,y,z,P.g,'flat',1);continue}if(z>17-Math.max(0,(12-y)*.2))continue;h.set(x,y,z,front?(m>w-1||y>top-1?W:P.g):z>14?W2:hsh(x>>1,y>>1,z>>1)>.985?'#cfe0ff':(x+z)%7==0?'#1b2650':N2)}
 f.push(mv(h,0,96,0));
 // jemna obruc za hlavou, preseknuta tym istym rezom
 const c=new G();thin(c,38,0,0,0,2.2,(a,q)=>a>14&&a<24||a>196&&a<206?[0]:[Math.floor(a/6)%5==0?P.g:q>37?S:W,Math.floor(a/6)%5==0?1:2]);thin(c,31,0,0,0,.9,a=>[a%30<20?P.g:0,1]);for(let i=0;i<12;i++){const a=i/12*6.283,l=i%3?3:7;for(let k=0;k<l;k++)c.set(Math.cos(a)*(39+k),Math.sin(a)*(39+k),0,k==l-1?P.g2:W,'flat',k==l-1?1:2)}f.push(at(c.mesh(o),0,115,-27,0,.08,0));
 // ruky
 const arm=(s,cutA)=>{const a=new G();for(let y=-44;y<4;y++)for(let x=-8;x<8;x++)for(let z=-8;z<8;z++){if((Math.abs(x+.5)>6.9)&&(Math.abs(z+.5)>6.9))continue;const e=Math.max(Math.abs(x+.5),Math.abs(z+.5));if(y<-34&&e>6.4)continue;if(cutA&&y<-14&&y>-19)continue;if(cutA&&(y==-14||y==-19)){a.set(x,y,z,e>6?P.g2:P.g,'flat',1);continue}let c=W;if(y<-34)c=N;else if(y<-32)c=B;else if(y<-26)c=z>5||Math.abs(x+.5)>5?W2:W;else if(y>-13&&y<-10)c=B;else if(y>-13)c=(x+z)%8==0?'#1b2650':N2;else if((x+z)%8==0)c=W2;if(y>-26&&y<-19&&s*x>5)c=star(x,y,z);a.set(x,y,z,c)}
  // siroka manzeta a prsty
  for(let y=-34;y<-27;y++){const w=8+(-27-y)*.35;for(let x=-11;x<=10;x++)for(let z=-11;z<=10;z++){const e=Math.max(Math.abs(x+.5),Math.abs(z+.5));if(e<=w+1&&e>w-.6)a.set(x,y,z,y<-32.5?B:W)}}
  for(let i=0;i<4;i++)a.box(-6+i*3.3,-50+(i==0||i==3?1:0),1-(i%2),-4.4+i*3.3,-45,3-(i%2),N2);a.box(-6,-47,-4,-4,-43,-2,N2);return a.mesh(o)};
 f.push(at(arm(-1,0),-24,92,0,0,opt.ra??-.12,-.1));f.push(at(arm(1,1),24,92,0,opt.ly??0,opt.la??-1.02,opt.lz??.3));
 const[bd,pL,pR,hd,halo,aR,aL]=f;
 return[part('head','head',[0,96,0],hd),part('body','body',[0,96,0],bd,pL,pR,halo),part('arm_r','right_arm',[-20,88,0],aR),part('arm_l','left_arm',[20,88,0],aL),
  part('leg_r','right_leg',[-7.6,48,0],lg[0].mesh()),part('leg_l','left_leg',[7.6,48,0],lg[1].mesh()),part('skirt_r','skirt_r',[-9,51,0],sk[0].mesh()),part('skirt_l','skirt_l',[9,51,0],sk[1].mesh()),part('cape','cape',[0,96,-11],cp.mesh())]}
// ---- Prizrak: dym, ziadna tvar, okolo neho masky inych ludi
export const MASKS={
 biela:{c:'#f4f1ea',d:'#c9c3b8',e:'slit'},kupec:{c:'#c98f5e',d:'#8a5a36',e:'round',m:'#5a3420',hat:'#7a2f2a'},straz:{c:'#8f98a6',d:'#5b6370',e:'visor',crest:'#b03a34'},kralovna:{c:'#f0d6c4',d:'#c79a86',e:'slit',lip:'#b0304a',crown:'#e3bd55'},liska:{c:'#d9793a',d:'#f3e6d4',e:'cat',ears:'#a9501f'},starena:{c:'#d8c3a8',d:'#a08a70',e:'sad',hair:'#d9dbe0'},sud:{c:'#e9e6df',d:'#b8b2a6',e:'sad',beard:'#cfd2d8'}};
export function mask(k,glow){const M=MASKS[k],g=new G();for(let x=-12;x<12;x++)for(let y=-15;y<16;y++){const u=Math.abs(x+.5),w=y>0?12.4-(y/15)**4*4:12.4-(-y/15)**2.2*6.5;if(u>w)continue;const z=Math.round(Math.sqrt(Math.max(0,1-(u/14)**2))*6-2);for(let d=0;d<2;d++)g.set(x,y,z-d,u>w-1.4||(M.e!='visor'&&y<-10)?M.d:M.c)}
 const top=(x)=>Math.round(Math.sqrt(Math.max(0,1-(Math.abs(x+.5)/14)**2))*6-2),hole=(x,y)=>{const z=top(x);g.set(x,y,z,null);g.set(x,y,z-1,glow?P.g2:'#0a0b10','flat',glow?1:0)};
 for(const s of[-1,1])for(let i=0;i<7;i++){const x=s<0?-9+i:8-i,t=Math.abs(i-3);if(M.e=='slit'){for(let j=0;j<3-(t>2);j++)hole(x,3-Math.round(i*.35)+j)}else if(M.e=='round'){for(let j=-2;j<=2;j++)if(t+Math.abs(j)<4&&t<3)hole(x,3+j)}else if(M.e=='cat'){for(let j=0;j<3;j++)hole(x,2+j-Math.round(i*.6)+2)}else if(M.e=='sad'){for(let j=0;j<2;j++)hole(x,2+j+Math.round(i*.35))}}
 if(M.e=='visor'){for(let x=-10;x<10;x++)for(let j=0;j<2;j++)hole(x,3+j);for(let y=-12;y<1;y+=3)for(const x of[-6,-3,2,5])hole(x,y);for(let y=-15;y<17;y++)g.set(-1,y,top(0)+1,'#c5ccd6','flat',2),g.set(0,y,top(0)+1,'#c5ccd6','flat',2);for(let i=0;i<22;i++)g.box(-1,14+Math.sin(i/21*3.14)*7,5-i,0,17+Math.sin(i/21*3.14)*9,5-i,M.crest)}
 else{for(let y=-4;y<3;y++)g.box(-1,y,top(0)+1,0,y,top(0)+1+(y<-1?1:0),M.d);for(let x=-4;x<=3;x++){const y=-9+(M.e=='sad'?-Math.round(Math.abs(x+.5)*.4):Math.round(Math.abs(x+.5)*.3));g.set(x,y,top(x),M.lip??'#0a0b10')}}
 if(M.m)for(const s of[-1,1])for(let i=0;i<7;i++)g.box(s<0?-1-i:i,-7+Math.round(i*i*.09),top(i)+1,s<0?-1-i:i,-6+Math.round(i*i*.09),top(i)+1,M.m);
 if(M.hat){g.box(-17,13,-12,16,14,10,M.hat);g.box(-11,15,-8,10,22,6,M.hat);g.box(-11,16,-8,10,17,7,'#e3bd55','flat',2)}
 if(M.crown)for(let x=-12;x<12;x++)g.box(x,13,top(x)-1,x,16+[5,1,2,3,2,1][(x+24)%6],top(x)+1,M.crown,'flat',2);
 if(M.ears){for(const s of[-1,1])for(let i=0;i<9;i++)g.box(s<0?-12+i*.4:3+i*.6,13+i,-1,s<0?-4-i*.6:11-i*.4,13+i,1,i>6?'#2a1a14':M.ears);for(let i=0;i<6;i++)g.box(-3+i*.5,-6,5+i,2-i*.5,-3-i*.2,5+i,i>4?'#1a1210':'#f3e6d4')}
 if(M.hair)for(let y=-13;y<18;y++)for(const s of[-1,1])for(let i=0;i<4;i++)g.set(s<0?-11-i:10+i,y,0+hsh(i,y>>2,1)*3,y%4?M.hair:'#b9bcc4');if(M.hair)g.box(-13,13,-3,12,18,5,(x,y)=>x%3?M.hair:'#b9bcc4');
 if(M.beard)for(let y=0;y<18;y++){const w=8-y*.4;g.box(-w,-9-y,3-(y>>3),w-1,-9-y,5-(y>>3),x=>x%3?M.beard:'#a9adb6')}
 return g.mesh(o)}
export function prizrak(opt={held:0,smoke:0}){Object.assign(P,GLOW.prizrak);const K='#14151c',K2='#1e2029',K3='#2b2e3a',V='#d8dee9',V2='#98a2b4',b=new G(),hg=new G(),fold=(a,y)=>Math.sin(a*9+y*.02)+Math.sin(a*17)*.5;
 // plast: siroky, do spicky k plecam, dole sa rozpusta do dymu
 for(let y=-2;y<98;y++){const t=(98-y)/100,R=17+t**1.5*22;for(let i=0;i<460;i++){const a=i/460*6.2832,f=fold(a,y),r=R+f*1.5*(t+.15),x=Math.cos(a)*r,z=Math.sin(a)*r*.72-2,fr=Math.sin(a)>.2&&Math.abs(x)<3+t*9;if(fr&&y<84)continue;if(y<30&&hsh(x>>2,y>>2,z>>2)>(y+6)/34)continue;const ed=Math.sin(a)>.2&&Math.abs(x)<5.5+t*9;for(let d=0;d<2;d++){const q=1-d*1.6/r;b.set(x*q,y,z*q,ed?(d?V2:V):f>.7?K3:f<-.5?K:K2)}}}
 // vnutri: vesta zo zrkadlovych crepov
 for(let y=22;y<94;y++){const w=13-Math.abs(y-62)*.06;for(let x=-w;x<w;x++){const s=hsh(((x+y*.4)>>2)+40,((y-x*.5)>>3),7),e=((x+y*.4)&3)==0||Math.abs((y-x*.5)%8)<1;b.set(x,y,3+Math.round(Math.sqrt(1-(x/15)**2)*3),y<48?(x%4==0?K3:K2):e?'#0c0d13':s>.72?V:s>.45?V2:s>.2?'#5d6679':'#3b4253','flat',y<48||e?0:2)}}
 b.box(-14,47,-4,13,50,8,V2,'flat',2);
 // masky ako rad na opasku su male tvare
 // pelerina a golier
 for(let y=76;y<102;y++){const t=(102-y)/26,R=11+Math.sqrt(t)*20;for(let i=0;i<360;i++){const a=i/360*6.2832,x=Math.cos(a)*R*1.02,z=Math.sin(a)*R*.72-2,j=((a*57.3+3600)%24),tip=76+Math.abs(j-12)*.7;if(y<tip)continue;for(let d=0;d<2;d++)b.set(x*(1-d*.05),y,z*(1-d*.05),y<tip+1.6?V:j<1.5?K3:K)}}
 b.ell(0,92,10,3,3,2,V,'flat',2);b.box(-1,91,12,0,92,12,P.g,'flat',1);
 // kapucna: prazdna, vnutri len hlbka
 for(let y=94;y<142;y++)for(let x=-24;x<24;x++)for(let z=-26;z<22;z++){const Y=y-96,m=Math.abs(x+.5),top=38-m*m*.045+Math.max(0,-z-4)*.18,w=20-Math.max(0,Y-20)**2*.045+(Y<3?(3-Y):0),zb=-20+Math.max(0,Y-24)*.2;const out=m>w||Y>top||z<zb,inn=m<w-2.2&&Y<top-2.2&&z>zb+2;if(out||inn)continue;const zf=17+Math.max(0,Y-20)*.22-Math.max(0,10-Y)*.4;if(z>zf)continue;hg.set(x,y,z,z>zf-1.3?V:z>zf-2.6?V2:hsh(x>>2,y>>3,z>>2)>.7?K3:K2)}
 hg.box(-17,97,-12,16,128,-4,'#050608');
 // maska: visi vo vnutri kapucne, za nou nic
 const f=[mv(b,0,0,0)];const mk=opt.mask??'biela';const main=mask(mk,1);f.push(at(main,0,113,12,0,-.04,opt.tilt??.05,1.06));
 // puklina na maske, cez ktoru uteka svetlo
 if(mk=='biela'){const c=new G();[[4,14],[4,13],[5,12],[5,11],[4,10],[5,9],[6,8],[6,7],[6,-2],[7,-3],[7,-4],[6,-5],[6,-6]].forEach(([x,y])=>c.set(x,y,Math.round(Math.sqrt(1-(x/14)**2)*6-1),P.g,'flat',1));f.push(at(c.mesh({light:0}),0,113,12,0,-.04,.05,1.06))}
 // ruky z rukavov, jedna sklada druhu masku
 const arm=(s)=>{const a=new G();for(let y=-40;y<3;y++){const t=-y/40,w=7+t*t*6;for(let i=0;i<120;i++){const q=i/120*6.283,x=Math.cos(q)*w,z=Math.sin(q)*w;for(let d=0;d<2;d++)a.set(x*(1-d*.14),y,z*(1-d*.14),y<-38?V:Math.sin(q*5)>.6?K3:K2)}}a.box(-3,-46,-3,2,-30,2,'#08090d');a.box(-5,-50,-2,4,-45,2,V);for(let i=0;i<4;i++){a.box(-5+i*2.7,-58+(i%3?0:2),-1,-4+i*2.7,-50,1,V);a.box(-5+i*2.7,-62+(i%3?0:2),-1,-4+i*2.7,-59+(i%3?0:2),0,V2)}a.box(6,-53,0,7,-46,2,V);return a.mesh(o)};
 f.push(at(arm(-1),-27,88,2,0,opt.ra??-.55,-.32));const la=at(arm(1),27,88,2,0,opt.la??-1.5,.32);f.push(la);
 if(opt.held!==0)f.push(at(mask(opt.held??'kralovna'),opt.hx??40,opt.hy??90,opt.hz??64,.28,-.1,-.12));
 // kruh masiek za nim
 if(opt.orbit!==0)['kupec','straz','starena','liska','sud'].forEach((k,i)=>{const a=(158-i*34)/57.3;f.push(at(mask(k),Math.cos(a)*68,104+Math.sin(a)*54,-34,-Math.cos(a)*.35,0,Math.cos(a)*-.12,.88))});
 const[bd,main1,crack,aR,aL,...orbit]=f;
 return[part('head','head',[0,96,0],hg.mesh(),main1,crack),part('body','body',[0,96,0],heal(bd)),part('arm_r','right_arm',[-20,88,0],heal(aR)),part('arm_l','left_arm',[20,88,0],heal(aL)),...orbit.map((m,i)=>part('mask_'+i,'body',[0,96,0],m))]}
