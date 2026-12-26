// Hlavy, účesy a veci do rúk pre ludia.cjs. Vec do ruky je nakreslená okolo bodu [0,0,0], kde ju drží dlaň; hore je +y, od tela +z.
const NASTAVENIE={
  // Dve osoby alebo vozík: v hre ich zastupujú samostatné odevy (par1, par2, mamka).
  SKIP:['par','mama','pisarka'],
  // Uniformy a pracovné odevy, ktoré majú ostať na pohľad rovnaké.
  UNIFORMS:['strazkyna','hasic','lekarka','kapitan','posol','knaz','kuchar','pekar','atletka']};
const HL=f=>g=>{const h=new T.Group();h.position.set(0,31.2,0);g.add(h);f(h,mat(SK.a),mat(HR.hnede))},ucesy={};
/** Účes z hlava0: z hotovej hlavy ostanú len diely vlasov (všetko po lebke a tvári). */
const UCES=st=>g=>{const a=new T.Group(),b=new T.Group();hlava0(a,SK.a,HR.hnede,'holo',{});hlava0(b,SK.a,HR.hnede,st,{band:'#c8a24a'});const skip=a.children[0].children.length,h=b.children[0];h.children.slice(0,skip).forEach(o=>h.remove(o));g.add(h)},
 BRADA=o=>g=>{const a=new T.Group(),b=new T.Group();hlava0(a,SK.a,HR.hnede,'holo',{});hlava0(b,SK.a,HR.hnede,'holo',o);const h=b.children[0];h.children.slice(0,a.children[0].children.length).forEach(x=>h.remove(x));g.add(h)};
const HLAVA={
  lebka:HL((h,k)=>{tp(h,0,0,0,6.9,7.8,6.9,k,{w:7.5,d:7.3});for(const s of[-1,1]){tp(h,s*3.85,2.9,-.2,.5,1.8,1.5,k);tp(h,s*1.85,3.7,3.55,1.8,1.3,.2,mat('#f7f4f0'));tp(h,s*1.6,3.7,3.6,.95,1.3,.25,mat('#33241d'))}tp(h,0,2.5,3.52,1.3,.35,.06,mat(c2(SK.a,.82)))}),
  oboc0:HL((h,k,H)=>{for(const s of[-1,1])tp(h,s*1.85,5.4,3.6,2.2,.55,.3,H,{rz:-s*.06})}),
  oboc1:HL((h,k,H)=>{for(const s of[-1,1])tp(h,s*1.85,5.45,3.6,2.3,.8,.35,H,{rz:s*.1})}),
  oboc2:HL((h,k,H)=>{for(const s of[-1,1])tp(h,s*1.9,5.6,3.6,2,.4,.3,H,{rz:-s*.2})}),
  usta0:HL(h=>{tp(h,0,1.15,3.5,2.2,.6,.25,mat(c2(SK.a,.62)))}),
  usta1:HL(h=>{tp(h,0,1.1,3.5,2.6,.5,.25,mat(c2(SK.a,.6)));for(const s of[-1,1])tp(h,s*1.4,1.4,3.5,.6,.5,.25,mat(c2(SK.a,.66)))}),
  usta2:HL(h=>{tp(h,0,1,3.5,2.4,.8,.22,mat('#8a3a3a'));tp(h,0,1.35,3.6,1.8,.4,.24,mat('#efe6dc'))}),
  usta3:HL(h=>{tp(h,.2,1.2,3.5,1.7,.5,.25,mat(c2(SK.a,.58)))}),
  pery0:HL(h=>{tp(h,0,1.1,3.52,2.2,.75,.3,mat('#b3303f'))}),
  pery1:HL(h=>{tp(h,0,1.1,3.52,2.2,.75,.3,mat(c2(SK.a,.55)))}),
  pery2:HL(h=>{tp(h,0,1.1,3.52,2.4,.8,.3,mat('#c86a78'))}),
  riasy:HL(h=>{for(const s of[-1,1]){tp(h,s*1.9,4.95,3.62,2.1,.35,.3,mat('#17121d'));tp(h,s*2.9,4.7,3.6,.5,.5,.25,mat('#17121d'))}}),
  rumenec:HL(h=>{for(const s of[-1,1])tp(h,s*2.5,2.3,3.5,1.4,.7,.14,mat('#e08a80'))}),
  pehy:HL(h=>{for(const[x,y]of[[-2.7,2.8],[-2,2.2],[-1.4,2.8],[2.7,2.8],[2,2.2],[1.4,2.8],[-2.4,1.7],[2.4,1.7]])tp(h,x,y,3.5,.4,.35,.12,mat(c2(SK.a,.6)))}),
  jazva:HL(h=>{bar(h,V(2.9,1.6,3.66),V(1.9,6.4,3.72),.4,.15,mat(c2(SK.a,.7)));for(const y of[2.4,5.8])tp(h,2.9-(y-1.6)*.2,y,3.6,1,.25,.2,mat(c2(SK.a,.66)))}),
  skvrny:HL(h=>{for(const[x,y,z,w,q,d]of[[-2.5,4.6,3.5,2,2.4,.2],[-2.9,3.6,3.48,1.2,1.2,.2],[1.7,.3,3.42,1.6,.9,.2],[2.4,.9,3.42,1.2,.9,.2],[3.72,4,.8,.2,2.2,2.2],[3.7,3,1.4,.2,1.2,1.4]])tp(h,x,y,z,w,q,d,mat('#f6dccb'))}),
  vrasky:HL(h=>{for(const s of[-1,1]){tp(h,s*2.6,3.2,3.52,1.6,.25,.12,mat(c2(SK.a,.72)));bar(h,V(s*1.7,2.4,3.6),V(s*2.2,1.5,3.55),.25,.12,mat(c2(SK.a,.72)))}tp(h,0,6.3,3.5,3.6,.25,.2,mat(c2(SK.a,.78)))}),
  okuliare0:BRADA({glasses:'#d9a83a'}), okuliare1:BRADA({glasses:'#2a2a30'}),
  fuzy:BRADA({must:1}), brada0:BRADA({beard:.4}), brada1:BRADA({beard:1.2}), brada2:BRADA({beard:3.4}),
  vlas_kratke:UCES('kratke'),vlas_fade:UCES('fade'),vlas_vlny:UCES('vlny'),vlas_bob:UCES('bob'),vlas_afro:UCES('afro'),vlas_dredy:UCES('dredy'),vlas_copy:UCES('copy'),vlas_drdol:UCES('drdol'),vlas_cop:UCES('cop'),vlas_ciro:UCES('ciro'),vlas_undercut:UCES('undercut'),vlas_pleska:UCES('pleska'),
  vlas_ulizane:UCES('ulizane'),vlas_rovne:UCES('rovne'),vlas_dvacopy:UCES('dvacopy'),vlas_vrkoc:UCES('vrkoc'),vlas_kudry:UCES('kudry'),vlas_pazik:UCES('pazik'),vlas_mullet:UCES('mullet'),vlas_uzol:UCES('uzol'),vlas_polovica:UCES('polovica'),vlas_korunka:UCES('korunka'),vlas_strapate:UCES('strapate'),
};
const drevo=()=>mat('#7a4a26','wood');
/** pitch: o koľko stupňov je ruka zdvihnutá dopredu; both: držia obe ruky; hang: vec visí a hýbe sa s rukou. */
const VECI={
  kufor(g){tp(g,0,-8.6,0,3,6.4,8.6,mat('#5a3420'));for(const z of[-2.6,2.6])tp(g,0,-8.7,z,3.3,6.7,.8,Au);tp(g,0,-2.2,0,.7,1.8,3,mat('#3a2014'));return{hang:1}},
  kabelka(g){tp(g,0,-7,0,2.2,4.2,5.2,mat('#7d1f30'),{d:4.2});for(const z of[-1.6,1.6])bar(g,V(0,-3,z),V(0,.4,z*.3),.4,.4,mat('#5a1622'));tp(g,1.2,-5,0,.3,1.4,1.6,Au);return{hang:1}},
  kosik(g){tp(g,0,-8.4,0,5,4,6.4,mat('#c99a5a','wood'),{w:6,d:7.4});for(const[x,z,c]of[[-1.2,-1.6,'#c8202a'],[1.2,-1,'#e8a03a'],[-.8,1.4,'#c8202a'],[1.2,1.8,'#e8c04a']])tp(g,x,-5,z,2.2,1.9,2.2,mat(c));for(const s of[-1,1])bar(g,V(s*2.6,-4.6,0),V(s*.4,.5,0),.5,.6,mat('#a8783a'));return{hang:1}},
  vedro(g){tp(g,0,-9,0,4.4,5.4,4.4,drevo(),{w:5.6,d:5.6});tp(g,0,-7.6,0,5.2,.7,5.2,Ag);tp(g,0,-4,0,4.8,.4,4.8,mat('#5ab0e0'));for(const s of[-1,1])bar(g,V(s*2.6,-3.8,0),V(0,.4,0),.35,.35,Ag);return{hang:1}},
  doskakolies(g){tp(g,.9,-13,0,1,16,4.8,mat('#a86a34','wood'),{d:4.2});for(const y of[-10.4,-1])for(const z of[-1.6,1.6])tp(g,2,y,z,1.4,1.8,1.2,Au);return{hang:1}},
  kladivo(g){bar(g,V(0,2,0),V(0,-9,0),1.1,1.1,drevo());tp(g,0,-11.4,0,2.6,2.8,5.8,Ag);return{hang:1}},
  palica(g){bar(g,V(0,-14.7,1),V(0,4,1),.9,.9,mat('#6a4526'));tp(g,0,3.6,.6,1.3,1.4,3.6,Au);return{pitch:14}},
  zezlo(g){bar(g,V(0,-14.7,1),V(0,10,1),1,1,mat('#5a3420'));tp(g,0,10,1,2.2,2.6,2.2,Au);return{pitch:14}},
  halapartna(g){bar(g,V(0,-14.7,1),V(0,21,1),.9,.9,mat('#5a3420'));tp(g,0,21,1,1.8,4.8,.7,Ag,{w:.2});tp(g,0,16.4,2.6,.6,4,3.2,Ag,{d:4.4});tp(g,0,17.2,-.6,.6,1.6,2.2,Ag);return{pitch:14}},
  kniha(g){for(let i=0;i<2;i++)tp(g,0,-.4+i*1.7,1.6,6.2-i*.6,1.5,5,mat(['#1f6f86','#c8202a'][i]));for(let i=0;i<2;i++)tp(g,.3,-.1+i*1.7,1.7,5.8-i*.6,.9,5,mat('#ead9b0'));return{pitch:58}},
  doska(g){tp(g,0,-1.4,2,5.6,7.4,.6,drevo(),{rx:-.5});tp(g,0,-.8,2.1,4.4,6.2,.5,mat('#2f2a26'),{rx:-.5});for(let i=0;i<4;i++)tp(g,(i%2)*.3-.2,.2+i*1.15,1.95-i*.6,2.6+(i%2)*.8,.4,.35,mat('#ead9b0'),{rx:-.5});return{pitch:58}},
  zvitok(g){tp(g,0,-.6,1.4,8.4,1.9,1.9,mat('#ead9b0'));for(const s of[-1,1])tp(g,s*4.5,-.2,1.4,.9,1.1,1.1,drevo());tp(g,0,-.7,1.4,1,2.1,2.1,mat('#b3202f'));return{pitch:55}},
  list(g){tp(g,0,-.4,1.6,5.8,3.8,.5,mat('#f4ead2'),{rx:-.35});tp(g,0,.8,1.6,1.2,1.2,.6,mat('#c8202a'),{rx:-.35});return{pitch:70}},
  sviecka(g){tp(g,0,-.6,1.2,3.6,.7,3.6,Ag);tp(g,0,0,1.2,1.5,3.4,1.5,mat('#ece0c4'));tp(g,0,3.4,1.2,.8,1.9,.8,glow('#ffcf6a'),{w:.2,d:.2});return{pitch:60}},
  kvety(g){tp(g,0,-3,1.2,1.1,4.6,1.1,mat('#3f7a4a'));tp(g,0,-1.4,1.2,2.4,1.6,2.4,mat('#f5f0e2'),{w:3.6,d:3.6});for(const[x,z,c]of[[-1.2,.4,'#e0305a'],[1.1,.2,'#ffb0c0'],[0,2.4,'#e0305a'],[-1.6,2.2,'#f5f3ef'],[1.7,2,'#f2c12e']])tp(g,x,.4,z,1.9,1.9,1.9,mat(c));return{pitch:62}},
  pohar(g){kelimok(g,0,-1,1.2);return{pitch:64}},
  pocitadlo(g){for(const y of[-3,3.6])tp(g,0,y,3,11.4,.9,1.2,drevo());for(const x of[-5.4,5.4])tp(g,x,-3,3,.9,7.4,1.2,drevo());for(let i=0;i<4;i++){bar(g,V(-5.2,-1.6+i*1.4,3),V(5.2,-1.6+i*1.4,3),.25,.25,Au);for(let k=0;k<5;k++)tp(g,-4.2+k*1.3+(k>(i*2+1)%5?2.6:0),-2.1+i*1.4,3,1,1,1.1,mat(['#c8202a','#f2c12e','#2f6fe0','#f5f3ef'][i]))}return{pitch:58,both:1}},
  podnos(g){tp(g,0,-1.6,3.6,15,1.4,7.4,drevo());for(let i=0;i<4;i++)tp(g,-5.4+i*3.6,-.3,3.6,2.9,2,5.4,mat(['#d8741c','#c8202a','#f2c12e','#6a3a20'][i]),{w:.8,d:1.6});return{pitch:58,both:1}},
  lutna(g){const l=new T.Group();l.position.set(-4.4,.6,2.2);l.rotation.z=-1.05;g.add(l);tp(l,0,-5,0,6,4,3.4,mat('#c98a4a','wood'),{w:9});tp(l,0,-1,0,9,4,3.4,mat('#c98a4a','wood'),{w:7});tp(l,0,3,0,7,3.4,3.2,mat('#c98a4a','wood'),{w:2.4,d:1.6});tp(l,0,-.6,1.8,2.8,2.8,.3,mat('#4a2c1c'));bar(l,V(0,5,.6),V(0,15.6,.6),1.7,1,mat('#4a2c1c'));bar(l,V(0,15.4,.6),V(0,17,-3),2,1,mat('#4a2c1c'));for(const x of[-.5,0,.5])bar(l,V(x,-4,1.9),V(x*.7,15.4,1.3),.12,.12,mat('#fff6dc'));return{pitch:52,both:1}},
  macka(g){tp(g,0,-1.6,3,4.6,4.4,4,mat('#2b2630'));tp(g,0,1.8,4.6,4,3.4,3.2,mat('#2b2630'));for(const s of[-1,1]){tp(g,s*1.3,5,4.6,1.3,1.5,.8,mat('#2b2630'),{w:.2});tp(g,s*.95,3.2,6.3,.8,.8,.2,glow('#ffd45a'))}tp(g,0,.8,6.1,3.4,.6,.4,mat('#c8202a'));return{pitch:58,both:1}},
};
