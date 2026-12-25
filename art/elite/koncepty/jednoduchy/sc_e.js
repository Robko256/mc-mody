import{S,cam,light,grad,done,at,wisps,rn,G,q,hsh}from'./lib.js';import*as A from'./si.js';
const k=q.get('k'),BG={nekro:['#0d0610','#3a141f'],nekrot:['#060d10','#113136'],dimen:['#060a18','#182650'],prizrak:['#0b0a0f','#2c2a35'],architekt:['#071214','#1b4346'],sudca:['#0f0c07','#40300f'],supreme:['#0b0710','#33204a'],veci:['#0d0c14','#2c2638'],rad:['#0d0c14','#2c2638']}[k];
const X=k=='rad'||k=='veci'?170:75;light({key:'#fff4e6',kp:[-60,90,110],ki:3,ri:2,rp:[80,60,-90],span:X>99?160:70,ff:0,amb:'#c4c6da',ai:2});grad(BG[0],BG[1],BG[0]);
const f=new G();for(let x=-X;x<=X;x+=1)for(let z=-34;z<=70;z++)f.set(x,-1,z,hsh(x>>2,z>>2,3)>.5?'#3b3744':'#35313d');S.add(f.mesh({v:.03}));
const F={nekro:()=>A.nekro(),nekrot:()=>A.nekro('t'),dimen:A.dimen,prizrak:A.prizrak,architekt:A.architekt,sudca:A.sudca};
cam.fov=24;cam.updateProjectionMatrix();
if(k=='rad'){const L=['nekro','dimen','prizrak','architekt','sudca'];S.add(at(A.hrac(),-132,0,4,.3));L.forEach((n,i)=>S.add(at(F[n](),-88+i*49,0,0,.22-i*.1)));S.add(at(A.supreme(),0,86,-30,0,0,0,.8));cam.position.set(-6,56,345);cam.lookAt(-6,52,0)}
else if(k=='veci'){S.add(at(A.m(A.kosa()),-128,38,0,.25,0,-.1),at(A.duch(),-93,30,8,.3,0,0,1.8),at(A.astrolab(),-58,42,0,.35,0,0,1.5));['biela','liska','kral','rytier'].forEach((n,i)=>S.add(at(A.m(A.MASK[n]()),-14+(i%2)*20,20+(i>>1)*22,0,.3-(i%2)*.5,0,0,1.6)));S.add(at(A.hlavolam(),42,24,0,.5,.2,0,2.4),at(A.m(A.vahy()),88,46,0,.2,0,0,1.15),at(A.m(A.pecat()),134,32,0,-.3,0,0,2));cam.position.set(4,46,300);cam.lookAt(4,38,0)}
else if(k=='supreme'){S.add(at(A.supreme(),0,38,0),at(A.hrac(),-36,0,20,.4));cam.position.set(0,44,215);cam.lookAt(0,35,0)}
else{S.add(at(F[k](),-22,0,0,.3),at(F[k](),27,0,-6,2.8));cam.position.set(0,44,k=='sudca'||k=='nekro'||k=='nekrot'?212:k=='dimen'?180:195);cam.lookAt(0,k=='architekt'?28:24,0)}
wisps(20,()=>[(rn()-.5)*X*2,rn()*100,-55],.7);done();
