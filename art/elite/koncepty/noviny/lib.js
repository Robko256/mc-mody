import * as T from 'three';
export const q=new URLSearchParams(location.search);export const PAL={
 e:{g:'#9a4dff',g2:'#e6d2ff',d:'#4a1f96',fog:'#1a1030',sky:'#080510',rim:'#b27cff',cl:'#3a1f63'},
 m:{g:'#35dcd6',g2:'#d8fffb',d:'#0f5f69',fog:'#0a222b',sky:'#050b10',rim:'#7fe9e6',cl:'#123b45'},
 p:{g:'#ffa24a',g2:'#ffe6c0',d:'#7a3a12',fog:'#25130b',sky:'#0b0604',rim:'#ffb878',cl:'#4a2412'},
 d:{g:'#4f86ff',g2:'#d3e4ff',d:'#1b3fa8',fog:'#0b1330',sky:'#05070f',rim:'#7fa6ff',cl:'#223a80'},
 f:{g:'#dfe8f6',g2:'#ffffff',d:'#6d7a92',fog:'#11131a',sky:'#07080b',rim:'#cfdcf2',cl:'#3a4152'},
 a:{g:'#ff3344',g2:'#ff8a80',d:'#7d0f1e',fog:'#1d0910',sky:'#0b0508',rim:'#ff5a66',cl:'#5c1220'},
 b:{g:'#2fe0dc',g2:'#b4fff6',d:'#0d5a66',fog:'#071c22',sky:'#04090d',rim:'#5cf0ec',cl:'#0f4550'},
 c:{g:'#86d98a',g2:'#dcffd2',d:'#2d4a33',fog:'#10141a',sky:'#07090c',rim:'#b9c7d6',cl:'#2a3039'}};
export const P=PAL[q.get('c')||'d'];
let seed=7;export const rn=()=>(seed=(seed*16807)%2147483647)/2147483647;export const reseed=s=>seed=s;
export const hsh=(x,y,z)=>{let h=(x*374761393+y*668265263+z*2147483647+x*z*1274126177)|0;h=Math.imul(h^(h>>>13),1274126177);return((h^(h>>>16))>>>0)/4294967296};
// ---- atlas 8x4 dlazdic 16px, sedy odtien nasobeny farbou
const TN=['flat','brick','tile','rock','bone','plank','roof','chis','glass','pol','cob','ash','bars','lay','cloth','wood'];export const TI=Object.fromEntries(TN.map((n,i)=>[n,i]));
function atlas(){const c=document.createElement('canvas');c.width=128;c.height=32;const g=c.getContext('2d'),d=g.createImageData(128,32);
 const f={flat:()=>1,
 brick:(x,y)=>{const r=y>>2,ox=(x+(r%2)*4)%8,yy=y%4;if(yy==3||ox==7)return .5;const b=.8+hsh((x+(r%2)*4)>>3,r,1)*.22;return yy==0?b+.14:ox==0?b+.06:yy==2?b-.1:b},
 tile:(x,y)=>{const ox=x%8,oy=y%8;if(ox==7||oy==7)return .52;const b=.84+hsh(x>>3,y>>3,5)*.2;return oy==0||ox==0?b+.13:oy==6||ox==6?b-.12:b},
 rock:(x,y)=>{const v=Math.sin(x*.9+Math.sin(y*.7)*2.2)+Math.sin(y*1.25+x*.35);return v>1.05?1.12:v>.1?.96:v>-1?.82:.64},
 bone:(x,y)=>x==0||x==15?.74:((x==4||x==11)&&y%8<6)?.8:(y%8==7)?.84:(x==5||x==12)?1.08:1,
 plank:(x,y)=>y%4==3?.55:(x==((y>>2)*5+3)%16)?.62:.86+((y%4==0)?.14:0)-(hsh(x>>2,y,3)>.7?.12:0),
 roof:(x,y)=>{const r=y>>2,ox=(x+(r%2)*2)%4,yy=y%4;return yy==3?.48:ox==3?.66:yy==0?1.14:.92-(yy==2?.1:0)},
 chis:(x,y)=>{const m=Math.min(x,y,15-x,15-y);if(m==0)return 1.08;if(m==1)return .6;const a=Math.abs(x-7.5)+Math.abs(y-7.5);return a<2?1.25:a<4?.62:a<5.2?1.1:.84},
 glass:(x,y)=>x==0||y==0||(x+y)%8==0||(x-y+16)%8==0?.34:hsh(x>>1,y>>1,9)>.6?1.1:.92,
 pol:(x,y)=>x==0||y==0?1.14:x==15||y==15?.62:.94,
 cob:(x,y)=>{const a=[[3,3],[10,2],[14,7],[6,8],[1,11],[11,12],[6,14]];let m=9,k=0,s=9;a.forEach(([u,v],i)=>{const D=Math.hypot(Math.min(Math.abs(x-u),16-Math.abs(x-u)),Math.min(Math.abs(y-v),16-Math.abs(y-v)));if(D<m){s=m;m=D;k=i}else if(D<s)s=D});return s-m<.8?.5:.8+k*.05+(m<1.5?.1:0)},
 ash:(x,y)=>{const h=hsh(x>>1,y,4);return h>.86?1.18:h>.3?.98:.84},
 bars:(x,y)=>1,lay:(x,y)=>[1.08,1,.9,.7][y%4]-(hsh(x>>2,y>>2,2)>.75?.1:0),cloth:(x,y)=>x%4==0?.82:x%4==2?1.08:.96,
 wood:(x,y)=>x%5==4?.6:.82+((x+(y>>3))%5==0?.2:0)};
 TN.forEach((n,i)=>{for(let y=0;y<16;y++)for(let x=0;x<16;x++){const v=Math.max(0,Math.min(255,f[n](x,y)*200))|0,X=(i%8)*16+x,Y=(i>>3)*16+y,o=(Y*128+X)*4;d.data[o]=d.data[o+1]=d.data[o+2]=v;d.data[o+3]=255}});
 g.putImageData(d,0,0);const t=new T.CanvasTexture(c);t.magFilter=t.minFilter=T.NearestFilter;t.generateMipmaps=false;t.flipY=false;t.colorSpace=T.NoColorSpace;return t}
const AT=atlas();export const mats=[];
export const lit=(o={})=>{const m=new T.MeshStandardMaterial({map:AT,vertexColors:true,roughness:o.r??.82,metalness:o.m??.05});m.onBeforeCompile=s=>{s.vertexShader='attribute vec3 bl;varying vec3 vBl;\n'+s.vertexShader.replace('#include <begin_vertex>','#include <begin_vertex>\nvBl=bl;');s.fragmentShader='varying vec3 vBl;\n'+s.fragmentShader.replace('#include <emissivemap_fragment>','totalEmissiveRadiance+=diffuseColor.rgb*vBl;')};return m};
const ML=lit(),MM=lit({r:.38,m:.55});export const GL=new T.MeshBasicMaterial({vertexColors:true,toneMapped:false,fog:false});
export const BLK=new T.MeshBasicMaterial({color:0,fog:false});
const D=[[1,0,0],[-1,0,0],[0,1,0],[0,-1,0],[0,0,1],[0,0,-1]];
// rohy stien (proti smeru hodin zvonku) + uv
const C=[[[1,0,1],[1,0,0],[1,1,0],[1,1,1]],[[0,0,0],[0,0,1],[0,1,1],[0,1,0]],[[0,1,1],[1,1,1],[1,1,0],[0,1,0]],[[0,0,0],[1,0,0],[1,0,1],[0,0,1]],[[0,0,1],[1,0,1],[1,1,1],[0,1,1]],[[1,0,0],[0,0,0],[0,1,0],[1,1,0]]];
const UV=[[0,1],[1,1],[1,0],[0,0]];const K=(x,y,z)=>(x+512)+(y+512)*1024+(z+512)*1048576;
export class G{constructor(){this.m=new Map()}
 set(x,y,z,c,t='flat',o){x=Math.round(x);y=Math.round(y);z=Math.round(z);if(c==null)this.m.delete(K(x,y,z));else this.m.set(K(x,y,z),{x,y,z,c,t:TI[t],e:o==1,k:o==2,w:o==3})}
 has(x,y,z){return this.m.has(K(x,y,z))}get(x,y,z){return this.m.get(K(x,y,z))}
 box(a,b,c,d,e,f,col,t,o){for(let x=a;x<=d;x++)for(let y=b;y<=e;y++)for(let z=c;z<=f;z++){const v=typeof col=='function'?col(x,y,z):col;if(v!==undefined)this.set(x,y,z,v,t,o)}return this}
 ell(X,Y,Z,rx,ry,rz,col,t,o,fn){for(let x=Math.floor(X-rx);x<=X+rx;x++)for(let y=Math.floor(Y-ry);y<=Y+ry;y++)for(let z=Math.floor(Z-rz);z<=Z+rz;z++){const v=((x-X)/rx)**2+((y-Y)/ry)**2+((z-Z)/rz)**2;if(v<=1&&(!fn||fn(x,y,z,v))){const c=typeof col=='function'?col(x,y,z):col;if(c!==undefined)this.set(x,y,z,c,t,o)}}return this}
 line(pts,r,col,t,o){for(let i=0;i<pts.length-1;i++){const[a,b]=[pts[i],pts[i+1]],n=Math.ceil(Math.hypot(b[0]-a[0],b[1]-a[1],b[2]-a[2])*1.5)||1;for(let k=0;k<=n;k++){const u=k/n,R=typeof r=='function'?r((i+u)/(pts.length-1)):r,x=a[0]+(b[0]-a[0])*u,y=a[1]+(b[1]-a[1])*u,z=a[2]+(b[2]-a[2])*u;R<.6?this.set(x,y,z,col,t,o):this.ell(Math.round(x),Math.round(y),Math.round(z),R,R,R,col,t,o)}}return this}
 mesh(opt={}){const m=this.m,lightA=new Map(),lightW=new Map(),R=opt.range??11;
  const flood=(L,src)=>{let f=src;for(let l=R;l>0&&f.length;l--){const n=[];for(const[x,y,z]of f)for(const d of D){const a=x+d[0],b=y+d[1],c=z+d[2],k=K(a,b,c),h=m.get(k);if((h&&!h.e)||(L.get(k)??0)>=l)continue;L.set(k,l);n.push([a,b,c])}f=n}};
  if(opt.light!==0){const A=[],W=[];for(const v of m.values())if(v.e||v.w)(v.w?W:A).push([v.x,v.y,v.z]);flood(lightA,A);flood(lightW,W)}
  const cA=new T.Color(P.g).multiplyScalar(opt.la??1.5),cW=new T.Color('#ffb066').multiplyScalar(1.5),out=[mk(),mk(),mk()];function mk(){return{p:[],n:[],c:[],u:[],b:[],i:[]}}
  const cache=new Map(),col=c=>{let r=cache.get(c);if(!r)cache.set(c,r=new T.Color(c));return r};const vr=opt.v??.12;
  const solid=(x,y,z)=>{const h=m.get(K(x,y,z));return h&&!h.e&&!h.w?1:0};
  for(const v of m.values()){const em=v.e||v.w,o=out[em?2:v.k?1:0],cc=col(v.c),j=em?1:1-vr/2+hsh(v.x,v.y,v.z)*vr;
   for(let f=0;f<6;f++){const d=D[f],nx=v.x+d[0],ny=v.y+d[1],nz=v.z+d[2],h=m.get(K(nx,ny,nz));if(h&&(em||(!h.e&&!h.w)))continue;const b=o.p.length/3,ao=[];
    for(let i=0;i<4;i++){const c=C[f][i],s=[c[0]*2-1,c[1]*2-1,c[2]*2-1],ax=d[0]?[[0,s[1],0],[0,0,s[2]]]:d[1]?[[s[0],0,0],[0,0,s[2]]]:[[s[0],0,0],[0,s[1],0]];
     const a1=solid(nx+ax[0][0],ny+ax[0][1],nz+ax[0][2]),a2=solid(nx+ax[1][0],ny+ax[1][1],nz+ax[1][2]),kx=nx+ax[0][0]+ax[1][0],ky=ny+ax[0][1]+ax[1][1],kz=nz+ax[0][2]+ax[1][2],a3=solid(kx,ky,kz),n=a1&&a2?3:a1+a2+a3,q=[1,.74,.55,.4][n];ao.push(n);
     let la=0,lw=0;for(const k of[K(nx,ny,nz),K(nx+ax[0][0],ny+ax[0][1],nz+ax[0][2]),K(nx+ax[1][0],ny+ax[1][1],nz+ax[1][2]),K(kx,ky,kz)]){la+=lightA.get(k)??0;lw+=lightW.get(k)??0}la=(la/4/R)**2;lw=(lw/4/R)**2;
     o.p.push(v.x+c[0]-.5,v.y+c[1]-.5,v.z+c[2]-.5);o.n.push(...d);const g=em?1:q*j*1.28;o.c.push(cc.r*g,cc.g*g,cc.b*g);o.b.push(cA.r*la+cW.r*lw,cA.g*la+cW.g*lw,cA.b*la+cW.b*lw);o.u.push(((v.t%8)+.004+UV[i][0]*.992)/8,((v.t>>3)+.004+UV[i][1]*.992)/2)}
    ao[0]+ao[2]>ao[1]+ao[3]?o.i.push(b+1,b+2,b+3,b+1,b+3,b):o.i.push(b,b+1,b+2,b,b+2,b+3)}}
  const g=new T.Group();out.forEach((o,i)=>{if(!o.i.length)return;const e=new T.BufferGeometry();for(const[k,a,n]of[['position',o.p,3],['normal',o.n,3],['color',o.c,3],['uv',o.u,2],['bl',o.b,3]])e.setAttribute(k,new T.Float32BufferAttribute(a,n));e.setIndex(o.i);const M=new T.Mesh(e,i==2?GL:i==1?MM:ML);M.castShadow=i<2;M.receiveShadow=i<2;g.add(M)});return g}}
export const GR=(...k)=>{const g=new T.Group();g.add(...k.filter(Boolean));return g};
export const at=(o,x,y,z,ry=0,rx=0,rz=0,s=1)=>{o.position.set(x,y,z);o.rotation.set(rx,ry,rz);o.scale.setScalar(s);return o};
// ---- scena a dvojity render (obraz + iba svetlo pre ziaru)
export const W=+q.get('w'),H=+q.get('h'),S=new T.Scene(),cam=new T.PerspectiveCamera(30,W/H,.5,1200);
export const r=new T.WebGLRenderer({antialias:true,preserveDrawingBuffer:true});r.setSize(W,H);r.shadowMap.enabled=true;r.shadowMap.type=T.PCFSoftShadowMap;r.toneMapping=T.ACESFilmicToneMapping;r.toneMappingExposure=1.25;document.body.append(r.domElement);
export function light({key='#cfd6ff',ki=2.4,kp=[-40,80,60],rim=P.rim,ri=3,rp=[50,40,-60],amb='#8d8aa6',ai=1.1,gr='#0a080c',span=60,sky=P.sky,fog=P.fog,fn=90,ff=260,ex}){S.background=new T.Color(sky);if(ff)S.fog=new T.Fog(fog,fn,ff);S.add(new T.HemisphereLight(amb,gr,ai));for(const[c,i,p,s]of[[key,ki,kp,1],[rim,ri,rp,0]]){const l=new T.DirectionalLight(c,i);l.position.set(...p);if(s){l.castShadow=true;l.shadow.mapSize.set(3072,3072);Object.assign(l.shadow.camera,{left:-span,right:span,top:span,bottom:-span,near:1,far:400});l.shadow.bias=-.0006;l.shadow.normalBias=.03*span/20}S.add(l)}if(ex)r.toneMappingExposure=ex}
export function grad(a,b,c){const k=document.createElement('canvas');k.width=2;k.height=512;const g=k.getContext('2d'),l=g.createLinearGradient(0,0,0,512);l.addColorStop(0,a);l.addColorStop(.55,b);l.addColorStop(1,c??a);g.fillStyle=l;g.fillRect(0,0,2,512);const t=new T.CanvasTexture(k);t.colorSpace=T.SRGBColorSpace;S.background=t}
export function wisps(n,fn,s=.35,col=P.g2){const g=new T.BoxGeometry(1,1,1),I=new T.InstancedMesh(g,new T.MeshBasicMaterial({color:col,toneMapped:false,fog:false}),n),M=new T.Matrix4();for(let i=0;i<n;i++){const[x,y,z,k=1]=fn(i),u=s*k*(.5+rn());M.makeScale(u,u*1.5,u).setPosition(x,y,z);I.setMatrixAt(i,M)}I.userData.g=1;S.add(I)}
export function done(){r.render(S,cam);const a=r.domElement.toDataURL('image/png');S.background=new T.Color(0);S.traverse(o=>{if(o.userData.smoke)o.visible=false;else if(o.isMesh&&o.material!==GL&&!o.userData.g)o.material=BLK});r.render(S,cam);window.OUT=[a,r.domElement.toDataURL('image/jpeg',.95)];document.title='ok'}
export{T};
