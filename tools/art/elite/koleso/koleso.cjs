// Koleso mocí Elity (docs/elite/17): hladké dieliky, znaky a krúžok pokoja pre kláves R.
// node tools/art/elite/koleso/koleso.cjs   → textures/gui/koleso/<koleso>/{pokoj,<i>,hlbka_<i>}.png, znak/*.png; spoločné krúžky idú do Economy
// Výrez dielika počíta rovnako economy/client/ui/Wheel.box, preto k obrázkom netreba žiadny zoznam rozmerov.
const fs=require('fs'),path=require('path'),{chromium}=require('playwright');
const ROOT=path.join(__dirname,'../../../..'),OUT=path.join(ROOT,'elite/src/main/resources/assets/realms_elite/textures/gui/koleso'),ECO=path.join(ROOT,'economy/src/main/resources/assets/realms_economy/textures/gui/koleso');
// znaky mocí Argosa, 100x100 so stredom v 0
const moth=(x,y,s)=>`<g transform="translate(${x} ${y}) scale(${s})"><path d="M0-14C-10-34-40-36-44-22-46-6-26 2-4 0-22 4-30 18-20 28-10 34-2 16 0 6 2 16 10 34 20 28 30 18 22 4 4 0 26 2 46-6 44-22 40-36 10-34 0-14Z" fill="currentColor"/></g>`;
const G=[
 `<path d="M-26 36C-20 10-10-6 2-16M-12 8C-22-14-2-40 30-40 34-10 16 14-12 8Z" class="l"/><circle cx="12" cy="-20" r="7" fill="currentColor"/>`,
 `<circle cx="0" cy="-22" r="14" class="l"/><path d="M-32 38C-32 8-18 0 0 0S32 8 32 38" class="l"/><circle cx="0" cy="24" r="6" fill="currentColor"/>`,
 `<path d="M-40 0C-22-28 22-28 40 0 22 28-22 28-40 0Z" class="l"/><circle r="12" fill="currentColor"/>`,
 `<path d="M-30-30C-10-36 10-36 30-30 32 6 20 28 0 38-20 28-32 6-30-30Z" class="l"/><path d="M0-34C10-34 20-33 30-30 32 6 20 28 0 38Z" fill="currentColor"/><path d="M-20-8h12" class="l"/>`,
 `<path d="M12-36A37 37 0 1 0 34 18 30 30 0 0 1 12-36Z" class="l" /><circle cx="22" cy="-14" r="4.500" fill="currentColor"/>`,
 `<circle r="34" class="l"/><circle cx="7" cy="-5" r="24" fill="currentColor"/>`,
 moth(-16,-18,.5)+moth(20,-2,.42)+moth(-8,24,.36),
 moth(0,2,.95)];
const P=(r,a)=>[r*Math.cos(a),r*Math.sin(a)].map(v=>v.toFixed(1)).join(' ');
// bunka: a0..a1 v radiánoch, okraj R(t), rovnobežná medzera
function cell(a0,a1,r0,R,k=1,gap=5){let p=[];const N=120;
 for(let i=0;i<=N;i++){const t=i/N,r=R(t)*k,g=gap/r;p.push(P(r,a0+g+(a1-a0-2*g)*t))}
 for(let i=N;i>=0;i-=12){const t=i/N,g=gap/r0;p.push(P(r0,a0+g+(a1-a0-2*g)*t))}
 return 'M'+p.join('L')+'Z'}
const edge=(a0,a1,R,k,gap=16)=>{let p=[];for(let i=0;i<=120;i++){const t=i/120,r=R(t)*k,g=gap/r;p.push(P(r,a0+g+(a1-a0-2*g)*t))}return 'M'+p.join('L')};
const rays=(a0,a1,R,n,b,k0,k1)=>{let s='';for(let i=1;i<n;i++){const t=i/n,a=a0+(a1-a0)*t,m=(a0+a1)/2;s+=`M${P(R(t)*k0,m+(a-m)*.55)}Q${P(R(t)*(k0+k1)/2,m+(a-m)*b)} ${P(R(t)*k1,a)}`}return s};
const bez=(...v)=>t=>{const x=t*(v.length-1),i=Math.min(v.length-2,Math.floor(x)),u=x-i,q=(1-Math.cos(u*Math.PI))/2;return v[i]*(1-q)+v[i+1]*q};

const HALF=460,R0=74;
/** Obal dielika: rohy výseku a najkrajnejšie body oblúka. */
function box(n,off,i){const st=2*Math.PI/n,m=-Math.PI/2+(i+off)*st,a0=m-st/2,a1=m+st/2;let x0=1e9,y0=1e9,x1=-1e9,y1=-1e9;
 const add=a=>{for(const r of [60,HALF]){const x=r*Math.cos(a),y=r*Math.sin(a);x0=Math.min(x0,x);x1=Math.max(x1,x);y0=Math.min(y0,y);y1=Math.max(y1,y)}};
 add(a0);add(a1);for(let q=-4;q<=4;q++){const a=q*Math.PI/2;if(a>a0&&a<a1)add(a)}
 return [Math.floor(x0+1e-6)-4,Math.floor(y0+1e-6)-4,Math.ceil(x1-1e-6)+4,Math.ceil(y1-1e-6)+4]}
// najširšie miesto dielika; oblúk hlbšej podoby leží až za ním (rovnaké čísla má PlumeWheel.RIM)
const top=R=>{let m=0;for(let t=0;t<=1;t+=.02)m=Math.max(m,R(t));return Math.round(m)};
/** Jeden dielik; rovnaký výpočet pre pokojnú aj vybranú podobu. */
function sector(o,i,on){const st=2*Math.PI/o.n,m=-Math.PI/2+(i+o.off)*st,a0=m-st/2,a1=m+st/2,R=o.R(i),c=o.c(i),[f,fo]=o.f(i),k=on?1.06:1,mid=(o.mid||R(.5)*.7)*k;
 return `<path d="${cell(a0,a1,R0,R,k)}" fill="url(#${on?fo:f})" stroke="${on?'#fff':c}" stroke-opacity="${on?1:.55}" stroke-width="${on?2.500:1.400}" stroke-linejoin="round"/><path d="${o.deco(i,a0,a1,t=>R(t)*k)}" fill="none" stroke="${on?'#fff':c}" stroke-opacity="${on?.42:.3}" stroke-width="1.300"/>${o.eye?o.eye(i,on,mid,m,c):''}`}
const RR=[bez(262,326,338,300),bez(300,338,338,300),bez(300,338,338,300),bez(300,338,326,262)];
const MM=[bez(226,276,262,300,286),bez(286,300,268,262,214),bez(214,330,372,396,392),bez(392,392,352,318,262)];
const pav=(i,on,r,m,c,s=1)=>{const [x,y]=P(r,m).split(' '),q=(on?1.12:.92)*s;return `<g transform="translate(${x} ${y}) rotate(${m*180/Math.PI+90}) scale(${q})"><ellipse rx="58" ry="66" fill="#070b22" fill-opacity=".7" stroke="${c}" stroke-opacity=".9" stroke-width="1.600"/><ellipse rx="49" ry="56" fill="${on?'#2f55e6':'#14246e'}" fill-opacity=".85"/></g>`};
const mora=(i,on,r,m,c,s=1)=>{const [x,y]=P(r,m).split(' '),q=(on?1.12:.92)*s;return `<g transform="translate(${x} ${y}) scale(${q})"><circle r="54" fill="#12061f" fill-opacity=".6" stroke="${c}" stroke-opacity=".9" stroke-width="1.600"/><circle r="46" fill="${on?'#7a3fd6':'#371a66'}" fill-opacity=".85"/></g>`};
const kridlo=(a,b,R)=>edge(a,b,R,.93)+edge(a,b,R,.88)+rays(a,b,R,5,.75,.3,.87);
const W={
 argos:{n:8,off:.5,R:i=>i<4?RR[i]:MM[i-4],c:i=>i<4?'#5f86ff':'#a874ff',f:i=>i<4?['pi','po']:['mi','mo'],deco:(i,a,b,R)=>i<4?rays(a,b,R,12,.8,.34,.97):kridlo(a,b,R),eye:(i,...v)=>(i<4?pav:mora)(i,...v),
  rim:(a0,a1,r)=>cell(a0,a1,r*1.06+9,t=>r*1.06+27,1,12)},
 // Amoky sú z páva: sedemnásť úzkych pier.
 amoky:{n:17,off:0,mid:292,R:()=>bez(330,362,362,330),c:()=>'#5f86ff',f:()=>['pi','po'],deco:(i,a,b,R)=>rays(a,b,R,6,.8,.4,.97),eye:(...v)=>pav(...v,.74)},
 // City našepkáva mora: dvanásť krídel.
 city:{n:12,off:0,mid:262,R:i=>i%2?bez(300,352,330):bez(330,352,300),c:()=>'#a874ff',f:()=>['mi','mo'],deco:(i,a,b,R)=>kridlo(a,b,R),eye:(...v)=>mora(...v,.8)},
 judge:{n:6,c:'#e2b95c',R:i=>t=>298+(t>.16&&t<.84?34:0),deco:(a,b,R)=>edge(a,b,R,.94)+edge(a,b,t=>290,.42)},
 dimen:{n:8,c:'#7aa2f5',R:i=>t=>{const p=i%2?.3:.68,h=i%2?392:352;return t<p?270+(h-270)*t/p:h-(h-270)*(t-p)/(1-p)},deco:(a,b,R)=>{const m=(a+b)/2;return `M${P(100,m)}L${P(R(.35)*.9,a+(b-a)*.35)}M${P(100,m)}L${P(R(.7)*.9,a+(b-a)*.7)}`}},
 phantom:{n:6,c:'#d6d4e2',R:i=>t=>318+34*Math.abs(Math.sin(t*2*Math.PI)),deco:(a,b,R)=>edge(a,b,R,.95)+edge(a,b,R,.9)+edge(a,b,R,.85)},
 necro:{n:5,c:'#e8616b',R:i=>t=>262+150*Math.pow(t,2.2),deco:(a,b,R)=>edge(a,b,R,.94)},
 architect:{n:6,c:'#9fd2ff',R:i=>t=>280+Math.floor(t*4.99)*22,deco:(a,b,R)=>[1,2,3,4].map(q=>{const x=a+(b-a)*q/5;return `M${P(150,(a+b)/2+(x-(a+b)/2)*.8)}L${P(R(q/5-.01),x)}`}).join('')},
 beast:{n:8,c:'#ff8a3c',R:i=>t=>{const x=(t*3)%1.0001;return 296+58*Math.pow(1-Math.abs(x-.5)*2,1.300)},deco:(a,b,R)=>edge(a,b,t=>290,1)}};
for(const k in W){const o=W[k];if(typeof o.c==='string'){const c=o.c,d=o.deco;Object.assign(o,{off:0,hex:c,c:()=>c,f:()=>['off','on'],deco:(i,a,b,R)=>d(a,b,R)})}}
const necro=[`<path d="M0 36V-34M-24-10L0-34 24-10M-24 14L0-10 24 14" class="l"/>`,`<path d="M-30-30L0-38 30-30C32 6 20 28 0 38-20 28-32 6-30-30Z" class="l"/><circle r="9" cy="-4" fill="currentColor"/>`,`<path d="M-34 36H34M0 36V-10M-20-38H20V-10H-20Z" class="l"/>`,`<path d="M-30 6A30 30 0 1 1 6 34M-30 6L-42-10M-30 6L-14-6" class="l"/>`,`<path d="M0-38V18M-22-2L0 20 22-2M-32 38H32" class="l"/>`];
const mid={oko:'<path d="M-46 0C-24-32 24-32 46 0 24 32-24 32-46 0Z" fill="#080a18" fill-opacity=".9" stroke="#fff" stroke-opacity=".75" stroke-width="2.200"/><circle r="17" fill="#3e6bff"/><circle r="7" fill="#fff"/>',
 stred:'<path d="M0-40L25 0 0 40-25 0Z" fill="#0a0a12" fill-opacity=".9" stroke="#fff" stroke-width="2.600"/>',
 kruh:'<circle r="46" fill="none" stroke="#fff" stroke-width="5"/>',plocha:'<circle r="46" fill="#fff"/>'};
const might=['genesis','hollow','argus','metamorphosis','nocturne','eclipse','mothfall','akuma'],cmd=['follow','defend','guard','free','recall'];
const defs=c=>`<defs><style>.l{fill:none;stroke:currentColor;stroke-linecap:round;stroke-linejoin:round}</style>${[['pi','#1b2f8f','#080c22',.9],['po','#4a78ff','#101c5c',.9],['mi','#4a2390','#10071f',.9],['mo','#a86cff','#34146c',.9],['off','#1c1c28','#07070c',.9],['on',c||'#fff','#0b0b12',.62]].map(([i,a,b,o])=>`<radialGradient id="${i}" gradientUnits="userSpaceOnUse" cx="0" cy="0" r="380"><stop offset=".2" stop-color="${b}" stop-opacity=".92"/><stop offset="1" stop-color="${a}" stop-opacity="${o}"/></radialGradient>`).join('')}</defs>`;
(async()=>{const br=await chromium.launch(),p=await br.newPage();
 fs.rmSync(OUT,{recursive:true,force:true});
 const save=async(f,x,y,w,h,body,c,s=1)=>{const file=f[0]==='/'?f+'.png':path.join(OUT,f+'.png');fs.mkdirSync(path.dirname(file),{recursive:true});await p.setViewportSize({width:Math.round(w*s),height:Math.round(h*s)});
  await p.setContent(`<!doctype html><style>*{margin:0}svg{display:block}</style><svg xmlns="http://www.w3.org/2000/svg" width="${w*s}" height="${h*s}" viewBox="${x} ${y} ${w} ${h}">${defs(c)}${body}</svg>`);
  await p.screenshot({path:file,omitBackground:true});fs.writeFileSync(file+'.mcmeta','{"texture":{"blur":true,"clamp":true}}\n')};
 for(const k in W){const o=W[k];let all='';for(let i=0;i<o.n;i++)all+=sector(o,i,false);
  await save(k+'/pokoj',-HALF,-HALF,2*HALF,2*HALF,all,o.hex);
  for(let i=0;i<o.n;i++){const [x0,y0,x1,y1]=box(o.n,o.off,i);await save(k+'/'+i,x0,y0,x1-x0,y1-y0,sector(o,i,true),o.hex);
   if(o.rim){const st=2*Math.PI/o.n,m=-Math.PI/2+(i+o.off)*st;await save(k+'/hlbka_'+i,x0,y0,x1-x0,y1-y0,`<path d="${o.rim(m-st/2,m+st/2,top(o.R(i)))}" fill="#fff" fill-opacity=".62" stroke="#fff" stroke-width="1.300"/>`)}}}
 const sign=(f,g,w=5.5)=>save(mid[f]&&f!=='oko'?path.join(ECO,f):'znak/'+f,-50,-50,100,100,`<g color="#fff" stroke-width="${w}">${g}</g>`,null,1.28);
 for(let i=0;i<8;i++)await sign(might[i],G[i]);
 for(let i=0;i<5;i++)await sign(cmd[i],necro[i]);
 for(const k in mid)await sign(k,mid[k]);
 await br.close()})();
