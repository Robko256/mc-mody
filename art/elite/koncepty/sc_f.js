import{S,cam,light,grad,done,at,wisps,rn,P,G,q}from'./lib.js';import*as F from'./fig.js';import{astrolab}from'./dim.js';
const n=q.get('f'),v=+(q.get('v')||0);light({kp:[-50,90,110],ki:3,ri:3.4,rp:[70,60,-80],span:90,ff:0,amb:'#c4cbe0',ai:1.9});grad('#070912',P.fog,'#04060c');
S.add(at(F[n](),0,0,0,[.42,2.6,-.5,0][v]));if(n=='dimen2'&&v!=1&&q.get('as')!='0')S.add(at(astrolab(),27,46,34,-.2,.15,0,.24));
const g=new G();for(let x=-60;x<60;x++)for(let z=-60;z<60;z++){const d=Math.hypot(x,z);if(d<46)g.set(x,-1,z,d>43?'#8791ac':d>35&&d<36.6?P.g:'#1a2038','flat',d>35&&d<36.6?1:0)}S.add(g.mesh());
cam.fov=22;cam.updateProjectionMatrix();cam.position.set(0,52,262);cam.lookAt(0,39,0);wisps(26,()=>[(rn()-.5)*140,rn()*100,-40-rn()*40],.8);done();
