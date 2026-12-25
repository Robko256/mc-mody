// Architekt mysle a Sudca: schválené kresby z konceptov (/mnt/project-files/elite/{architekt,sudca}/render), prevedené na hranie so všetkými
// detailmi. Látka je z väčších kusov (cloth), tváre, bludiská, mesto na hlave a váhy ostávajú jemné. Mierka 4 kocky na bod modelu hráča.
import { G as Base, hsh } from './vox.mjs';
import { cloth } from './phantom.mjs';
export const GLOW = { architekt: { g: '#35dcd6', g2: '#d8fffb' }, sudca: { g: '#ffb52e', g2: '#fff0c4' } };
class G extends Base {
  set(x, y, z, c, t, o = 0) { return super.set(x, y, z, c, o); }
  box(a, b, c, d, e, f, col, t, o = 0) { for (let x = a; x <= d; x++) for (let y = b; y <= e; y++) for (let z = c; z <= f; z++) { const v = typeof col == 'function' ? col(x, y, z) : col; if (v !== undefined) this.set(x, y, z, v, t, o); } return this; }
  ell(X, Y, Z, rx, ry, rz, col, t, o = 0) { for (let x = Math.floor(X - rx); x <= X + rx; x++) for (let y = Math.floor(Y - ry); y <= Y + ry; y++) for (let z = Math.floor(Z - rz); z <= Z + rz; z++) if (((x - X) / rx) ** 2 + ((y - Y) / ry) ** 2 + ((z - Z) / rz) ** 2 <= 1) this.set(x, y, z, col, t, o); return this; }
  /** Prevezme kocky iného dielu. */
  add(g) { for (const v of g.m.values()) super.set(v.x, v.y, v.z, v.c, v.o); return this; }
  mesh() { const m = { g: this, p: [0, 0, 0], position: { set: (...p) => { m.p = p; } }, add: (...ns) => { for (const n of ns) for (const v of n.g.m.values()) m.g.set(v.x + n.p[0], v.y + n.p[1], v.z + n.p[2], v.c, '', v.o); return m; } }; return m; }
}
/** Posunie a natočí diel (poradie osí ako three.js XYZ); natočený diel sa prekreslí do mriežky odzadu, aby nemal dierky. */
const at = (m, x, y, z, ry = 0, rx = 0, rz = 0) => {
  m.p = [x, y, z].map(Math.round);
  if (!ry && !rx && !rz) return m;
  const [a, b, c, d, e, f] = [Math.cos(rx), Math.sin(rx), Math.cos(ry), Math.sin(ry), Math.cos(rz), Math.sin(rz)];
  const M = [[c * e, -c * f, d], [a * f + b * e * d, a * e - b * f * d, -b * c], [b * f - a * e * d, b * e + a * f * d, a * c]], out = new G(), seen = new Set();
  for (const v of m.g.m.values()) {
    const q = M.map(r => Math.round(r[0] * v.x + r[1] * v.y + r[2] * v.z));
    for (let i = -1; i < 2; i++) for (let j = -1; j < 2; j++) for (let k = -1; k < 2; k++) {
      const p = [q[0] + i, q[1] + j, q[2] + k], key = p.join(); if (seen.has(key)) continue; seen.add(key);
      const s = m.g.get(...[0, 1, 2].map(n => Math.round(M[0][n] * p[0] + M[1][n] * p[1] + M[2][n] * p[2]))); if (s) out.set(...p, s.c, '', s.o);
    }
  }
  m.g = out; return m;
};
const o = {}, mv = (g, x = 0, y = 0, z = 0) => at(g.mesh(), x, y, z);
/** Reťaz: ohnivká po lomenej čiare, striedavo naplocho a na hranu. */
const chain = (g, pts, s) => {
  const seg = pts.slice(1).map((p, i) => ({ a: pts[i], d: p.map((v, k) => v - pts[i][k]) })), len = seg.map(e => Math.hypot(...e.d)), step = 4.6 * s;
  let at0 = 0, n = 0;
  seg.forEach((e, i) => { for (; at0 <= len[i]; at0 += step, n++) {
    const t = e.d.map(v => v / len[i]), c = e.a.map((v, k) => v + t[k] * at0), side = Math.abs(t[0]) > .8 ? [0, 0, 1] : [1, 0, 0], w = [t[1] * side[2] - t[2] * side[1], t[2] * side[0] - t[0] * side[2], t[0] * side[1] - t[1] * side[0]], u = n % 2 ? side : w;
    for (let x = -3; x <= 3; x++) for (let y = -2; y <= 2; y++) if (Math.abs(x) == 3 && Math.abs(y) < 2 || Math.abs(y) == 2 && Math.abs(x) < 3) g.set(...c.map((v, k) => v + (t[k] * x + u[k] * y) * s), n % 2 ? Z : Z2, '', 2);
  } at0 -= len[i]; });
};
const part = (name, bone, pivot, ...ms) => { const g = new Base(); for (const m of ms) for (const v of m.g.m.values()) g.set(v.x + m.p[0], v.y + m.p[1], v.z + m.p[2], v.c, v.o); return { name, bone, pivot, g }; };
const W = '#f3eee3', W2 = '#d8d0c0', W3 = '#b3a994', K = '#13262d', K2 = '#1c343c', K3 = '#294851', CU = '#c98a55', CU2 = '#8d5a35', AM = '#ffa24a', AM2 = '#ffe0b0';
const Z = '#c99a3a', Z2 = '#f2cf7a', Z3 = '#7d5a1c', B = '#191a1f', B2 = '#24262d', B3 = '#33363f', M = '#efe9dc', M2 = '#cfc6b4', M3 = '#a09681';
/** Látku zjednotí do väčších kusov, ostatné diely sa kreslia až potom. */
const weave = (g, trim) => { const c = cloth(g, trim); g.m.clear(); return g.add(c); };
/** Trup a zvonovité rúcho: pod pásom sa hýbe vcelku ako zvon, preto nemá švy. */
const halves = (g, y0) => { const up = new G(), low = new G(); for (const v of g.m.values()) Base.prototype.set.call(v.y < y0 ? low : up, v.x, v.y, v.z, v.c, v.o); return [up.mesh(), low.mesh()]; };
const limbs = (head, r, l) => [part('head', 'head', [0, 96, 0], head), part('arm_r', 'right_arm', [-20, 88, 0], r), part('arm_l', 'left_arm', [20, 88, 0], l)];
// bludisko: 0 chodba, 1 stena, 2 spravna cesta zdola hore
function maze(w,h,sd=1){const V=new Set(['0,0']),par={},A=Array.from({length:2*h+1},()=>Array(2*w+1).fill(1));const st=[[w>>1,0]];V.clear();V.add((w>>1)+',0');A[1][2*(w>>1)+1]=0;let n=0;while(st.length){const[x,y]=st.at(-1),d=[[1,0],[-1,0],[0,1],[0,-1]].map(([a,b])=>[x+a,y+b]).filter(([a,b])=>a>=0&&b>=0&&a<w&&b<h&&!V.has(a+','+b));if(!d.length){st.pop();continue}const c=d[Math.floor(hsh(n++,sd,5)*d.length)];V.add(c+'');par[c+'']=[x,y];A[2*c[1]+1][2*c[0]+1]=0;A[y+c[1]+1][x+c[0]+1]=0;st.push(c)}
 let c=[w>>1,h-1];A[2*h][2*c[0]+1]=2;while(c){A[2*c[1]+1][2*c[0]+1]=2;const p=par[c+''];if(p)A[c[1]+p[1]+1][c[0]+p[0]+1]=2;c=p}A[0][2*(w>>1)+1]=2;return A}
export function architekt(){const P=GLOW.architekt;const b=new G(),rx=y=>{const t=(98-y)/98;return 15+t**1.25*15},rz=y=>rx(y)*.66;
 // ruch
 for(let y=0;y<98;y++){const t=(98-y)/98;for(let i=0;i<520;i++){const a=i/520*6.2832,fo=Math.sin(a*11+y*.012)+Math.sin(a*19)*.4,r=1+fo*.045*t,x=Math.cos(a)*rx(y)*r,z=Math.sin(a)*rz(y)*r,s=Math.sin(a),front=s>.04,seam=Math.abs(s)<=.05;for(let d=0;d<2;d++){const tip=7+Math.abs(((a*57.3+7.5)%15)-7.5)*1.5;if(y<tip-7)continue;const q=1-d*1.2/rx(y);let c=front?(fo>.8?W:fo<-.7?W3:fo<0?W2:W):(fo>.8?K3:fo<-.6?'#0c1a20':K);let m=0;if(seam){c=CU;m=2}if(y<tip-5.4){c=CU;m=2}else if(y>tip+3&&y<tip+4.4){c=front?P.g:AM;m=front?1:3}b.set(x*q,y,z*q,c,'flat',m)}}}
 weave(b,[CU]);
 // stola s bludiskom vpredu a vzadu, spravna cesta svieti az do hlavy
 for(const s of[1,-1]){const M=maze(4,21,s>0?3:8),H=M.length*2;for(let v=0;v<H;v++)for(let u=-11;u<11;u++){const y=8+v,m=(u+9)>>1,ed=Math.abs(u+.5)>9,q=ed?-1:M[v>>1][m],z=Math.sqrt(Math.max(0,1-(u/rx(y))**2))*rz(y)*1.05+1;for(let d=0;d<2;d++){const top=d==1;if(top&&q!=1&&q!=-1)continue;b.set(u,y,s*(z+d),q==-1?CU:q==2?(s>0?P.g:AM):q==1?(s>0?W2:K3):(s>0?K:'#081216'),'flat',q==-1?2:q==2?(s>0?1:3):0)}}}
 // vysoky pas z troch kovanych obruci
 for(const Y of[56,61,66])for(let y=Y;y<Y+2;y++)for(let i=0;i<360;i++){const a=i/57.3,x=Math.cos(a)*(rx(y)+1.4),z=Math.sin(a)*(rz(y)+1.4);if(Math.abs(x)<11)continue;b.set(x,y,z,CU,'flat',2)}
 // plece ako obratene hladisko: stupne sa smerom hore rozsiruju, v kazdom rad svietiacich oblucikov
 for(let k=0;k<5;k++){const y0=74+k*5,R=20+k*5.4,E=.6;for(let x=-Math.ceil(R);x<=R;x++)for(let z=-Math.ceil(R*E);z<=R*E;z++){const q=Math.hypot(x+.5,z/E);if(q>R||q<R-9)continue;const fr=z>0,out=q>R-1.7;for(let y=0;y<5;y++){const top=y==4;if(!top&&!out&&y>0)continue;let c=fr?(top?W:W2):(top?K3:K),m=0;const an=(Math.atan2(z/E,x+.5)*57.3+360),st=360/(14+k*4),j=(an%st)/st;if(top&&q>R-1.2||y==0&&out){c=CU;m=2}else if(out&&y>0&&y<4&&j>.28&&j<.72&&(y<3||j>.38&&j<.62)){c=fr?P.g:AM;m=fr?1:3}else if(Math.abs(z)<1){c=CU2;m=2}b.set(x,y0+y+Math.round((Math.abs(x)/R)**3*k*1.2),z,c,'flat',m)}}}
 b.box(-9,96,-8,8,101,7,(x,y,z)=>z>0?W2:K);
 // hlava: dve tvare, nad celom otvorena
 const h=new G(),rr=(x,z)=>(Math.abs(x+.5)/16)**4.5+(Math.abs(z+.5)/16)**4.5;for(let x=-16;x<16;x++)for(let z=-16;z<16;z++){const q=rr(x,z);if(q>1)continue;for(let y=0;y<23;y++){const ch=z>8?Math.max(0,4-y)*1.1:0;if(Math.abs(x+.5)>16-ch)continue;const f=z>=0;h.set(x,y,z,Math.abs(z+.5)<1?CU:f?(z<6?W2:W):(z>-6?K2:K3),'flat',Math.abs(z+.5)<1?2:0)}}
 const fz=x=>{let z=15;while(rr(x,z)>1)z--;return z};
 // predna tvar: pokojna, zavrete oci
 for(const s of[-1,1]){for(let i=0;i<10;i++){const x=s<0?-13+i:12-i,y=12-Math.round(i*.32);h.set(x,y,fz(x),P.g,'flat',1);h.set(x,y+1,fz(x),'#16313a');h.set(x,y+2,fz(x)+1,i<8?W2:W);h.set(x,y+6-(i>7?1:0),fz(x)+1,CU,'flat',2);h.set(x,y+7,fz(x)+1,i<7?CU:W,'flat',i<7?2:0)}for(let y=0;y<9;y++){const x=s<0?-13+Math.round((8-y)*.7):12-Math.round((8-y)*.7);h.set(x,y,fz(x),W3)}for(let y=9;y>0;y--)h.set(s<0?-8:7,y,15,y%3?P.g:CU,'flat',y%3?1:2)}
 for(let y=5;y<21;y++)h.box(-1,y,15,0,y,y>13?16:16+(y<8?1:0),y>13?CU:y<8?W2:W,'flat',y>13?2:0);for(let x=-3;x<=2;x++)h.set(x,2,15,'#7d4a30');h.box(-1,-1,14,0,0,15,CU,'flat',2);
 // zadna tvar: bez ust, pat otvorenych oci
 const eye=(X,Y,w,hh)=>{for(let i=-w;i<=w;i++)for(let j=-hh-1;j<=hh+1;j++){const q=(i/(w+.4))**2+(j/(hh+.4))**2;const x=Math.round(X+i),z=-fz(Math.max(-15,Math.min(15,x)))-1;if(q<=1)h.set(x,Y+j,z,Math.abs(i)<=(w>4?1:0)&&Math.abs(j)<=hh-(w>4?0:1)?'#140904':q>.62?AM:AM2,'flat',Math.abs(i)<=(w>4?1:0)&&Math.abs(j)<=hh-(w>4?0:1)?0:3);else if(q<=1.75)h.set(x,Y+j,z-1,CU,'flat',2)}};
 eye(-7.5,10,5,3);eye(6.5,10,5,3);eye(-.5,18,3,2);eye(-9.5,3,2,1);eye(8.5,3,2,1);
 // z otvorenej hlavy rastie mesto: veze, obluky, schody; horne poschodia sa vznasaju
 for(let x=-19;x<19;x++)for(let z=-19;z<19;z++){const q=(Math.abs(x+.5)/19)**3.6+(Math.abs(z+.5)/19)**3.6;if(q>1)continue;h.set(x,23,z,q>.72?CU:z>0?W2:K2,'flat',q>.72?2:0);if(q>.78)h.set(x,24,z,z>0?W:K3)}
 const tow=(X,Z,r,H,gap)=>{const f=Z>=0,A=f?W:K3,B=f?W2:K,gl=f?P.g:AM,gm=f?1:3;let y=24;for(let fl=0;fl<3;fl++){const hh=Math.round(H*[.42,.3,.2][fl]),R=r-fl*(r>4?1:.6),dx=fl*gap[0],dz=fl*gap[1];for(let j=0;j<hh;j++)for(let x=-Math.ceil(R);x<=R;x++)for(let z=-Math.ceil(R);z<=R;z++){const e=Math.max(Math.abs(x),Math.abs(z));if(e>R||(Math.abs(x)>R-1&&Math.abs(z)>R-1&&r>4))continue;const led=j==0||j==hh-1,win=!led&&e>R-1&&(Math.abs(x)<=(r>4?1:0)||Math.abs(z)<=(r>4?1:0))&&j>1&&j<hh-2;if(!led&&e<=R-1&&!win){h.set(X+x+dx,y+j,Z+z+dz,gl,'flat',gm);continue}h.set(X+x+dx,y+j,Z+z+dz,led?CU:win?gl:(j%4==0?B:A),'flat',led?2:win?gm:0)}y+=hh;if(fl<2){for(let x=-1;x<=0;x++)for(let z=-1;z<=0;z++)for(let g=0;g<3;g++)h.set(X+x+dx,y+g,Z+z+dz,gl,'flat',gm);y+=3}else{for(let k=0;k<r*1.8+3;k++){const w=Math.max(0,Math.round(R+1-k*.62));h.box(X-w+dx,y+k,Z-w+dz,X+w+dx,y+k,Z+w+dz,k%4==0?CU:f?'#c98a55':'#8d5a35','flat',2)}}}};
 tow(0,6,6,50,[0,0]);tow(0,-7,6,44,[0,0]);for(const s of[-1,1]){tow(s*11,8,3.4,32,[s*1.2,0]);tow(s*12,-9,3.4,30,[s*1.2,0]);tow(s*14,0,2.6,20,[s*1.6,0])}
 for(const s of[-1,1])for(let i=0;i<14;i++)h.box(s*(4+i*.75),31+Math.round(Math.sin(i/13*3.14)*3+i*.3),11,s*(4+i*.75),32+Math.round(Math.sin(i/13*3.14)*3+i*.3),13,i%2?W:CU);
 const f=[mv(b),mv(h,0,101,0)];
 // zastavy s bludiskom, vznasaju sa po bokoch
 for(const s of[-1,1])for(const bk of[0,1]){const g=new G(),M=maze(3,17,s*3+bk+9);for(let v=0;v<70;v++)for(let u=-9;u<=8;u++){const tip=v<Math.abs(u+.5)*1.1;if(tip)continue;const ed=Math.abs(u+.5)>7,q=ed||v>66?1:M[Math.min(34,v>>1)][(u+7)>>1],z=Math.round(Math.sin(v*.09)*2.5);for(let d=0;d<2;d++)g.set(u,v-70,z+d,ed||v>67||v<Math.abs(u+.5)*1.1+1.4?CU:q==2?(bk?AM:P.g):q?(bk?K3:W2):(bk?'#081216':K),'flat',ed?2:q==2&&!ed?(bk?3:1):0)}f.push(at(g.mesh(o),s*(bk?30:37),bk?86:84,bk?-17:-6,bk?Math.PI:0))}
 // ulomky lebky krizia okolo
 const ri=new G();for(let i=0;i<16;i++){const a=i/16*6.2832,x=Math.cos(a)*29,z=Math.sin(a)*22;for(let j=0;j<(i%3+2);j++)ri.box(x-2,(i*7%9)+j,z-1,x+2-(j>>1),(i*7%9)+j,z+1,z>0?W:K3);ri.box(x-2,(i*7%9)-1,z-1,x+2,(i*7%9)-1,z+1,z>0?P.g:AM,'flat',z>0?1:3)}f.push(at(ri.mesh(o),0,130,0,0,.08,0));
 // ruky
 const arm=s=>{const a=new G();for(let y=-42;y<3;y++){const t=-y/42,w=6.5+t*t*7;for(let i=0;i<130;i++){const q=i/130*6.283,x=Math.cos(q)*w,z=Math.sin(q)*w,fr=Math.sin(q)>-.1,fo=Math.sin(q*6);for(let d=0;d<2;d++)a.set(x*(1-d*.13),y,z*(1-d*.13),y<-39?CU:y<-34&&y>-37?(fr?P.g:AM):fr?(fo>.5?W:fo<-.5?W3:W2):(fo>.4?K3:K),'flat',y<-39?2:y<-34&&y>-37&&i%9<5?(fr?1:3):0)}}weave(a,[CU,P.g,AM]);a.box(-3,-46,-3,2,-30,2,K);a.box(-4,-51,-2,3,-46,2,W);a.box(-5,-47,-3,4,-46,3,CU,'flat',2);for(let i=0;i<4;i++)a.box(-4+i*2.2,-60+(i%3?0:2),-1,-3+i*2.2,-51,1,i%2?W2:W);for(let i=0;i<5;i++)a.box(s<0?4:-5,-54+i,1,s<0?5:-4,-50+i,2,W);return a.mesh(o)};
 f.push(at(arm(-1),-27,86,2,0,0,0),at(arm(1),27,86,2,0,0,0));const[bd,hd,a0,a1,b0,b1,rim,aR,aL]=f,[up,low]=halves(bd.g,50);
 return[...limbs(hd,aR,aL),part('body','body',[0,96,0],up),part('robe','robe',[0,50,0],low),part('banner_r','ribbon_r',[-35,86,-10],a0,a1),part('banner_l','ribbon_l',[35,86,-10],b0,b1),part('halo','halo',[0,130,0],rim)]}
// pecat: kruh s vahou
const seal=(R=11,broken)=>{const P=GLOW.sudca;const g=new G();for(let x=-R-1;x<=R+1;x++)for(let y=-R-1;y<=R+1;y++){const q=Math.hypot(x,y),a=Math.atan2(y,x),r=R+Math.sin(a*9)*.7;if(q>r)continue;const crack=broken&&Math.abs(x-Math.sin(y*.9)*2)<1.2;if(crack)continue;const ed=q>r-1.8,ring=Math.abs(q-R*.72)<.6;for(let z=-1;z<=1;z++)g.set(x,y,z,ed?Z2:Z,'flat',2);if(ring)g.set(x,y,2,P.g2,'flat',1)}
 const k=R/11;const l=(x0,y0,x1,y1)=>{for(let i=0;i<=20;i++){const x=(x0+(x1-x0)*i/20)*k,y=(y0+(y1-y0)*i/20)*k;if(broken&&Math.abs(x)<1.4)continue;g.set(x,y,2,P.g2,'flat',1)}};l(0,-5,0,5);l(-5,3,5,3);l(-5,3,-6,-1);l(-5,3,-3,-1);l(5,3,6,-1);l(5,3,3,-1);l(-6,-1,-3,-1);l(3,-1,6,-1);l(-3,-5,3,-5);return g.mesh()};
const pan=(kind,R=15)=>{const P=GLOW.sudca;const g=new G();for(let y=0;y<7;y++){const r=R*Math.sqrt(1-((6-y)/7.5)**2);for(let x=-R;x<=R;x++)for(let z=-R;z<=R;z++){const q=Math.hypot(x,z);if(q<=r&&(q>r-2||y==0))g.set(x,y,z,y>5?Z2:y%3==2?Z3:Z,'flat',2)}}
 if(kind=='pecat')for(let y=2;y<17;y++){const w=y<5?6:(17-y)*.55;g.ell(Math.sin(y*.6),y,0,w,1,w,y<9?P.g2:P.g,'flat',1)}
 if(kind=='kamen'){g.box(-7,2,-6,6,11,5,(x,y,z)=>(y==2||y==11)?B3:hsh(x>>1,y>>1,z>>1)>.8?'#4a4e5a':B2);g.box(-3,12,-2,2,14,1,Z,'flat',2)}
 const f=g.mesh();for(let i=0;i<3;i++){const a=i/3*6.283+.5;chain(f.g,[[Math.cos(a)*(R-1),6,Math.sin(a)*(R-1)],[Math.cos(a)*(R-8),24,Math.sin(a)*(R-8)],[0,44,0]],.55)}return f};
const beam=(R=58,tilt=.1)=>{const P=GLOW.sudca,W=new G().mesh(),g=new G();for(let x=-R;x<=R;x++){const h=Math.abs(x)/R,y=Math.round(Math.cos(h*1.57)*7+Math.max(0,h-.82)*26),w=h<.12?5:h<.5?3:2;g.box(x,y-w,-2,x,y+w,2,(X,Y,z)=>Math.abs(Y-y)==w?Z2:Math.abs(z)==2&&Y==y&&Math.abs(x)%6<3&&h>.12?P.g:Z,'flat',2);if(Math.abs(x)%6<3&&h>.12)for(const z of[-3,3])g.set(x,y,z,P.g,'flat',1)}
 g.ell(0,7,0,9,9,4,Z,'flat',2);g.ell(0,7,4,5,5,2,P.g2,'flat',1);for(let i=0;i<24;i++){const w=i<4?3:i<8?2:i<18?1:0;g.box(-w,15+i,-1,w,15+i,1,i>19?P.g2:i%5==0?Z2:Z,'flat',i>19?1:2)}
 W.add(at(g.mesh(),0,0,0,0,0,tilt));const e=(s)=>[Math.cos(tilt)*s*(R-2)-Math.sin(tilt)*3,Math.sin(tilt)*s*(R-2)+3*Math.cos(tilt)];const[a,b]=[e(-1),e(1)];W.add(at(pan('kamen'),a[0],a[1]-46,0),at(pan('pecat'),b[0],b[1]-46,0));return W};
export function sudca(){const P=GLOW.sudca;const b=new G();
 // rucho: hlboke stlpove zahyby ako kaneluovany stlp, dole kamenny lem
 for(let y=0;y<96;y++){const t=(96-y)/96,R=15.5+t**1.25*17,rz=10+t**1.25*13;for(let i=0;i<620;i++){const a=i/620*6.2832,k=((a*57.2958+360)%15)/15,f=Math.sin(k*3.1416),fl=f*1.9*(.3+t),x=Math.cos(a)*(R+fl),z=Math.sin(a)*(rz+fl);const hem=y<7,band=y>=9&&y<11;for(let d=0;d<2;d++){const q=1-d*1.7/R;b.set(x*q,y,z*q,hem?(y==6||y==0?Z2:Z):band?Z3:f<.32?'#0c0d10':f>.93?B3:B2,'flat',hem||band?2:0)}}}
 // predny pruh zakona: slonovina s vyrytymi riadkami, ktore svietia
 for(let y=4;y<92;y++){const t=(96-y)/96,zf=Math.round(10+t**1.25*13+1.9*(.3+t))+1,w=8+t*2.6;for(let x=-Math.round(w);x<w;x++){const e=Math.min(x+Math.round(w),w-1-x),pt=y<4+Math.abs(x+.5)*.0+0;const row=(y%7)<2&&y<74&&y>12,len=hsh(y/7|0,1,2)*5+2,on=row&&e>2.2&&Math.abs(x+.5)<w-2&&(hsh(x>>1,y/7|0,3)>.18)&&(x<len||y%14<7);b.set(x,y,zf,e<1?Z2:e<2?Z3:M,'flat',e<2?2:0);b.set(x,y,zf-1,M3);if(on)b.set(x,y,zf,(y%21)<2?P.g2:P.g,'flat',(y%21)<9?1:0)}}
 weave(b,[Z,Z2,Z3]);const cp=new G();
 // plast: cierna kamenna doska, kazdy svietiaci riadok je jedna ziva prisaha
 for(let y=1;y<90;y++){const t=(90-y)/90,w=Math.round(25+t*15),z0=-Math.round(15+t**1.25*17);for(let x=-w;x<w;x++){const m=Math.abs(x+.5),z=z0+Math.round(Math.max(0,m-w+9)*.55),e=m>w-2||y<3,e2=m>w-4||y<5,col=Math.floor((x+w)/((2*w)/3)),r=y/5|0,on=y%5<2&&m<w-6&&y>9&&y<84&&((x+w)%Math.round(2*w/3))>3&&((x+w)%Math.round(2*w/3))<6+hsh(r,col,4)*Math.round(2*w/3-9)&&hsh(x>>1,r,7)>.12,lit=hsh(r,col,9);
   if(!e&&m<w-6&&(y%30)==7){cp.set(x,y,z,Z3,'flat',2);cp.set(x,y,z+1,B);continue}cp.set(x,y,z,e?Z2:e2?Z:on?(lit>.86?'#ff5a24':lit>.25?P.g:P.g2):B2,'flat',e||e2?2:on?1:0);cp.set(x,y,z+1,B);cp.set(x,y,z+2,B)}}
 // opasok s pecatou
 for(let i=0;i<360;i++){const a=i/57.3,t=(96-55)/96;for(let y=52;y<58;y++)for(let d=0;d<2;d++){const R=17+t**1.25*17-d,rz=11.5+t**1.25*13-d;b.set(Math.cos(a)*R,y,Math.sin(a)*rz,y==52||y==57?Z2:i%12<3?Z3:Z,'flat',2)}}
 // kamenny plast na pleciach: hranate stupne ako schody sudnej siene
 for(let k=0;k<4;k++){const w=40-k*7,d=16-k*1.6,y=82+k*5;b.box(-w,y,-d-2,w-1,y+4,d,(x,yy,z)=>{const e=Math.abs(x+.5)>w-1.2||z>d-1||z<-d-1;return yy==y+4?(e?Z2:B3):yy==y&&e?Z3:e&&((x+z+90)%10<1)?'#0c0d10':B2},'flat')}
 for(const s of[-1,1])for(let i=0;i<5;i++){const x=s*(37)-.5;b.box(Math.round(x)-2,87+i*0,-12+i*6,Math.round(x)+2,91+(i==2?7:4),-10+i*6,(X,Y)=>Y>93?Z2:Z,'flat',2)}
 // nahrdelnik z uradnych pecati
 for(let i=-6;i<=6;i++){const a=i/6*1.25,x=Math.sin(a)*23-.5,y=88-Math.cos(a)*16+4;b.ell(x,y,17+(i==0?0:0),i%2?1.6:2.7,i%2?1.6:2.7,1.6,i%2?Z3:Z2,'flat',2)}
 const f=[at(b.mesh(o),0,0,0)];const ms=seal(9);f.push(at(ms,0,66,24.5));
 // hlava: mramor
 const h=new G();for(let x=-15;x<15;x++)for(let y=0;y<34;y++)for(let z=-14;z<15;z++){const e=(Math.abs(x+.5)>13)+(Math.abs(z)>13)+(y<1||y>32);if(e>1)continue;const j=y<7&&Math.abs(x+.5)>13.5-(7-y)*.7;if(j)continue;if(Math.max(Math.abs(x+.5),Math.abs(z+.5))<11&&y>1&&y<32)continue;h.set(x,y,z,z==14?(y<4?M2:Math.abs(x+.5)>11?M2:M):M2)}
 h.box(-2,10,15,1,17,16,(x,y,z)=>y<12?M:M);h.box(-2,10,17,1,12,17,M2);h.box(-5,6,15,4,6,15,'#6e6350');h.box(-4,5,15,3,5,15,M2);h.box(-6,8,14,-6,9,14,M3);h.box(5,8,14,5,9,14,M3);h.box(-3,1,15,2,3,15,M);
 // prasklina vyplnena zlatom
 [[9,14],[9,13],[8,12],[8,11],[9,10],[9,9],[8,8],[8,7],[7,6],[7,5],[8,4],[8,3]].forEach(([x,y])=>h.set(x,y,14,P.g,'flat',1));
 // paska cez oci: jediny svetly rez
 for(let y=16;y<25;y++)for(let x=-17;x<17;x++)for(let z=-16;z<18;z++){const m=Math.max(Math.abs(x+.5)-16,z>0?z-16.5:-z-15.5);if(m>.6||m<-1.2)continue;h.set(x,y,z,y==16||y==24?Z2:(x+z+80)%8==0?Z3:Z,'flat',2)}
 for(let i=0;i<20;i++){const x=-10+i,d=Math.abs(i-9.5);h.set(x,20,18,P.g2,'flat',1);if(d<6)h.set(x,21,18,P.g,'flat',1),h.set(x,19,18,P.g,'flat',1)}h.box(-1,17,18,0,23,18,P.g2,'flat',1);
 // parochna: rady kamennych kuciar po plecia
 const curl=(x0,y,z0,dx,len)=>{for(let k=0;k<len;k++)for(let a=-3;a<=3;a++)for(let c=-3;c<=3;c++){const q=Math.hypot(a,c);if(q>3.3)continue;const z=dx?z0+a:z0+k,x=dx?x0+k:x0+a;h.set(x,y+c,z,(k==0||k==len-1)?(q<1.2?Z:q<2.2?M3:M):(c==-3?M3:c>1?'#fbf7ee':M2),'flat',q<1.2&&(k==0||k==len-1)?2:0)}};
 h.box(-16,30,-16,15,37,12,(x,y,z)=>y>35&&(Math.abs(x+.5)>13||z>10||z<-14)?undefined:Math.abs(x+.5)<1?Z3:((y+Math.abs(x)*.5|0)%4==0)?M3:M);h.box(-17,-12,-17,16,30,-13,(x,y)=>y%6==0?M3:Math.abs(x)%7==0?M2:M);
 for(const s of[-1,1]){const x=s<0?-20:14;for(let j=0;j<7;j++)for(const z of[-14,-7,0,7].slice(0,j>4?4:4))curl(x+(j>4?s*1:0),29-j*7,z,1,6);h.box(s<0?-17:15,-14,-14,s<0?-15:17,32,11,M2)}
 for(let j=0;j<5;j++)curl(-14+j*7,34,12,0,4);
 for(const s of[-1,1])for(let j=0;j<6;j++){const y=20-j*7,w=j<2?6:8;for(let a=-3;a<=3;a++)for(let c=-3;c<=3;c++){const q=Math.hypot(a,c);if(q>3.3)continue;for(let k=0;k<w;k++){const x=s<0?-18-(j>2?1:0)-3+k:17+(j>2?1:0)+3-k;h.set(x,y+c,14+a+(j>2?2:0),(k==0||k==w-1)?(q<1.2?Z:q<2.2?M3:M):(c==-3?M3:c>1?'#fbf7ee':M2),'flat',q<1.2&&(k==0||k==w-1)?2:0)}}}
 f.push(at(h.mesh({range:8,la:.7,v:.05}),0,101,2,0,0,0));
 // vahy za hlavou
 f.push(at(beam(68,.1),0,157,-26));
 // ruky
 const arm=(s,seal1)=>{const a=new G();for(let y=-38;y<4;y++){const t=-y/38,w=8+Math.max(0,t)**2*5.5;for(let i=0;i<150;i++){const q=i/150*6.283,k=Math.sin(q*6),x=Math.cos(q)*w,z=Math.sin(q)*w;for(let d=0;d<2;d++)a.set(x*(1-d*.14),y,z*(1-d*.14),y<-35?Z2:y<-32?Z3:k>.75?B3:k<-.6?'#0c0d10':B2,'flat',y<-32?2:0)}}
  weave(a,[Z2,Z3]);a.box(-4,-44,-4,3,-28,3,M2);a.box(-4,-38,-5,3,-36,4,Z,'flat',2);a.box(-5,-52,-2,4,-44,2,M);for(let i=0;i<4;i++)a.box(-5+i*2.7,-61+(i==0?3:i==3?2:0),-1,-4+i*2.7,-52,1,i%2?M:'#fbf7ee');a.box(s>0?-8:5,-51,-1,s>0?-6:7,-45,1,M);
  if(seal1){for(let x=-3;x<=2;x++)for(let y=-51;y<=-46;y++){const q=Math.hypot(x+.5,y+48.5);if(q<3.2)for(const z of[3,-3])a.set(x,y,z,q>2?P.g:P.g2,'flat',1)}}return a.mesh(o)};
 const R=at(arm(-1,1),-35,91,4,0,0,0),L=at(arm(1,0),35,91,4,0,0,0);f.push(R,L);
 chain(L.g,[[1,-52,3],[3,-62,6],[0,-72,5],[-2,-80,3],[2,-87,4]],.9);
 const[bd,sl,hd,bm,aR,aL]=f,[up,low]=halves(bd.g,52);
 return[...limbs(hd,aR,aL),part('body','body',[0,96,0],up,sl),part('robe','robe',[0,52,0],low),part('cape','cape',[0,90,-15],cp.mesh()),part('halo','halo',[0,157,-26],bm)]}
// ------------------------------------------------------------------ veci Sudcu v hre (client judge/client/Bonds)
const tint = (g, map) => { const n = new G(); for (const v of g.m.values()) n.set(v.x, v.y, v.z, map[v.c] ?? v.c, '', v.o); return n; };
const EMBER = { [Z]: '#5b4a3a', [Z2]: '#8d7252', [Z3]: '#33291f', [GLOW.sudca.g]: '#ff5a24', [GLOW.sudca.g2]: '#ff9a5c' };
/** Pečať prísahy: celá, a prasknutá v dvoch poloviciach, ktoré sa od seba odchýlia. */
export function sudca_pecat() { return [part('seal', 'seal', [0, 0, 0], seal(13))]; }
export function sudca_pecat_zlom() {
  const g = tint(seal(13, true).g, EMBER), l = new G(), r = new G();
  for (const v of g.m.values()) (v.x < Math.sin(v.y * .9) * 2 ? l : r).set(v.x, v.y, v.z, v.c, '', v.o);
  // Žeravá hrana lomu.
  for (let y = -12; y <= 12; y++) { const c = Math.sin(y * .9) * 2; l.set(Math.floor(c - 1.4), y, 0, '#ff5a24', '', 1); r.set(Math.ceil(c + 1.4), y, 0, '#ff5a24', '', 1); }
  return [part('left', 'left', [0, -13, 0], l.mesh()), part('right', 'right', [0, -13, 0], r.mesh())];
}
/** Jedno ohnivko reťaze; v hre sa kladú za sebou, každé druhé pootočené. Dĺžka v osi x. */
export function sudca_ohnivko() {
  const g = new G();
  for (let x = -7; x <= 7; x++) for (let y = -4; y <= 4; y++) for (let z = -1; z <= 1; z++) { const q = Math.hypot(Math.max(0, Math.abs(x) - 3.5), y); if (q <= 4.4 && q >= 2.2) g.set(x, y, z, y > 1 && z == 1 ? Z2 : z == -1 ? Z3 : Z, '', 2); }
  for (const x of [-5, 0, 5]) for (const y of [-3, 3]) g.set(x, y, 2, GLOW.sudca.g, '', 1);
  return [part('link', 'link', [0, 0, 0], g.mesh())];
}
/** Zvitok prísahy: slonovinový pás so svietiacimi riadkami medzi dvoma zlatými valčekmi. */
export function sudca_zvitok() {
  const g = new G(), P = GLOW.sudca;
  for (let y = -17; y <= 17; y++) for (let x = -11; x <= 11; x++) {
    const z = Math.round(Math.sin(y * .16) * 1.4), edge = Math.abs(x) == 11, row = y % 4 == 0 && Math.abs(x) < 9 && y > -13 && y < 14 && x < 3 + hsh(y, 1, 2) * 6 && hsh(x >> 1, y, 5) > .15;
    g.set(x, y, z, edge ? Z2 : M, '', edge ? 2 : 0); g.set(x, y, z - 1, M3);
    if (row) g.set(x, y, z, y % 12 == 0 ? P.g2 : P.g, '', 1);
  }
  for (const y of [-19, 19]) { for (let x = -14; x <= 14; x++) for (let a = -3; a <= 3; a++) for (let b = -3; b <= 3; b++) if (Math.hypot(a, b) <= 3.2) g.set(x, y + a, b, Math.abs(x) > 12 ? Z3 : Math.abs(x) > 10 ? Z2 : a > 1 ? '#fbf7ee' : M2, '', Math.abs(x) > 10 ? 2 : 0); for (const s of [-1, 1]) for (let k = 15; k < 18; k++) for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) g.set(s * k, y + a, b, k == 17 ? Z2 : Z, '', 2); }
  const s = seal(5).g; for (const v of s.m.values()) g.set(v.x, v.y - 21, v.z + 4, v.c, '', v.o);
  return [part('scroll', 'scroll', [0, 0, 0], g.mesh())];
}
/** Váhy tribunálu: rameno sa v hre kolíše okolo stredu. */
export function sudca_vahy() { return [part('beam', 'beam', [0, 0, 0], at(beam(62, 0), 0, 0, 0))]; }
/** Doska zákona na stĺpiku: znak pravidla kreslí hra na jej čelo. */
export function sudca_doska() {
  const g = new G(), P = GLOW.sudca;
  // podstavec a kanelovaný stĺpik
  for (let y = 0; y < 5; y++) { const r = 11 - y; g.box(-r, y, -r, r, y, r, (x, _, z) => Math.max(Math.abs(x), Math.abs(z)) == r ? (y % 2 ? Z3 : Z2) : B2, '', 0); }
  for (let y = 5; y < 34; y++) for (let x = -6; x <= 6; x++) for (let z = -6; z <= 6; z++) { const q = Math.hypot(x, z), a = Math.atan2(z, x), r = 5.6 + (Math.sin(a * 8) > .2 ? .6 : 0); if (q <= r) g.set(x, y, z, y < 7 || y > 31 ? Z : Math.sin(a * 8) > .2 ? B3 : B, '', y < 7 || y > 31 ? 2 : 0); }
  g.box(-9, 34, -7, 9, 36, 7, (x, y, z) => y == 36 || Math.abs(x) == 9 || Math.abs(z) == 7 ? Z2 : Z3, '', 2);
  // doska s oblúkovým vrchom
  for (let y = 37; y < 76; y++) for (let x = -16; x <= 16; x++) {
    const top = 66 + Math.round(Math.sqrt(Math.max(0, 1 - (x / 17) ** 2)) * 9), e = Math.min(16 - Math.abs(x), y - 37, top - y); if (e < 0) continue;
    for (let z = -3; z <= 3; z++) g.set(x, y, z, e == 0 ? Z2 : e == 1 ? Z : e == 2 ? Z3 : (x * 3 + y * 2 + ((x * y) >> 4)) % 29 == 0 ? B3 : B2, '', e < 3 ? 2 : 0);
    if (e < 2) { g.set(x, y, 4, e == 0 ? Z2 : Z, '', 2); g.set(x, y, -4, e == 0 ? Z2 : Z, '', 2); }
    // spodné riadky textu
    if (e > 4 && y < 46 && y % 3 == 0 && hsh(x >> 1, y, 3) > .2) for (const z of [3, -3]) g.set(x, y, z, P.g, '', 1);
  }
  for (const s of [-1, 1]) { g.box(s * 15 - 2, 34, -5, s * 15 + 2, 41, 5, (x, y) => y == 41 ? Z2 : Z3, '', 2); }
  return [part('plate', 'plate', [0, 0, 0], g.mesh())];
}
