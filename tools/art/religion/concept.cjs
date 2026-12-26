// Schválené postavy kultu z konceptu art/religion/koncept/postavy.html (funkcie RK.*) a čo z nich hra potrebuje vedieť.
const fs = require('fs'), path = require('path');
// Meno v hre, funkcia konceptu, kociek na bod modelu hráča. Vlastnosti v ruke patria ruke.
const PEOPLE = { pope: ['kr1', 3], archcardinal: ['cpap', 3], cardinal: ['kb1', 3], bishop: ['zbis', 3], priest: ['kc2', 3], fanatic: ['zfan', 2.5], believer: ['vk1', 2.5],
  // Nekromantov kult: téma n konceptu (karmín a kosť).
  necro_pope: ['kost', 3], necro_archcardinal: ['mars', 3], necro_cardinal: ['hrob', 3], necro_bishop: ['bisk', 3], necro_priest: ['mknaz', 3], necro_fanatic: ['fana', 2.5], necro_believer: ['mucti', 2.5],
  // Sudcov kult: téma j (čierna, zlato a slonovina). Veľký zvitok za pápežom visí v hre na stene siene.
  judge_pope: ['ppecat', 3, 0], judge_archcardinal: ['zaloba', 3], judge_cardinal: ['notar', 3], judge_bishop: ['bisk', 3], judge_priest: ['mknaz', 3], judge_fanatic: ['fana', 2.5], judge_believer: ['mucti', 2.5],
  // Dimenzionistov kult: téma d (nočná modrá a striebro). Brána za pápežom je menšia než v koncepte, aby prešiel sieňou.
  dimen_pope: ['pbran', 3], dimen_archcardinal: ['karto', 3], dimen_cardinal: ['mytnik', 3], dimen_bishop: ['bisk', 3], dimen_priest: ['mknaz', 3], dimen_fanatic: ['fana', 2.5], dimen_believer: ['mucti', 2.5],
  // Prízrakov kult: téma f (biela, čierna a striebro). Masky okolo pápeža kreslí hra sama, lietajú.
  phantom_pope: ['bezt', 3], phantom_archcardinal: ['reziser', 3], phantom_cardinal: ['dvojnik', 3], phantom_bishop: ['bisk', 3], phantom_priest: ['mknaz', 3], phantom_fanatic: ['fana', 2.5], phantom_believer: ['mucti', 2.5] };
/** Téma konceptu a farba svetla podľa predpony mena. */
const THEMES = { necro: ['n', '#ff3a48'], judge: ['j', '#ffb83a'], dimen: ['d', '#4f97ff'], phantom: ['f', '#dfe6fa'] }, themeOf = n => THEMES[n.split('_')[0]];
/** Čo ruka drží, ale koncept to kreslí mimo nej: podľa stredu telesa. */
const HELD = {
  bishop: (x, y) => x > 9.5 ? 'arm_l' : x < -6 ? 'arm_r' : 0, archcardinal: (x, y) => x < -10.5 ? 'arm_r' : x > 10.5 || (y > 38 && x > 1.5) ? 'arm_l' : 0, priest: (x, y) => x > 9 ? 'arm_l' : 0, pope: (x, y) => x > 12.5 && y < 60 ? 'arm_l' : 0, fanatic: (x, y) => y > 24 && x > 9.5 ? 'arm_l' : 0,
  necro_pope: (x, y, z) => x > 9 && z > 8 ? 'arm_l' : x < -7 && z > 8 ? 'arm_r' : 0, necro_archcardinal: (x, y, z) => x > 11.5 && z > 8 ? 'arm_l' : x < -8 && z > 8 ? 'arm_r' : 0, necro_cardinal: (x, y, z) => x > 9.5 && z > 8 ? 'arm_l' : x < -7.5 && z > 6 ? 'arm_r' : 0,
  necro_bishop: (x, y, z) => x > 9.5 && z > 6 ? 'arm_l' : x < -6 && z > 8 ? 'arm_r' : 0, necro_fanatic: (x, y) => y > 21 && x > 10.5 ? 'arm_l' : 0,
  judge_pope: (x, y, z) => x > 9.5 && z > 7 ? 'arm_l' : x < -7.5 && z > 8.5 ? 'arm_r' : 0, judge_archcardinal: (x, y, z) => x > 5 && z > 5 && (x > 9 || y > 34) ? 'arm_l' : x < -7 && z > 7 ? 'arm_r' : 0, judge_cardinal: (x, y, z) => x > 5.5 && z > 4 && y < 45 ? 'arm_l' : 0,
  judge_bishop: (x, y, z) => x > 9.5 && z > 6 ? 'arm_l' : x < -6 && z > 8 ? 'arm_r' : 0, judge_fanatic: (x, y) => y > 21 && x > 10.5 ? 'arm_l' : 0,
  dimen_pope: (x, y, z) => z > -3 && x > 11 ? 'arm_l' : z > -3 && x < -9.8 ? 'arm_r' : 0, dimen_cardinal: (x, y, z) => x > 5.5 && z > 8 ? 'arm_l' : x < -1 && z > 8 ? 'arm_r' : 0,
  dimen_bishop: (x, y, z) => x > 9.5 && z > 6 ? 'arm_l' : x < -6 && z > 8 ? 'arm_r' : 0, dimen_fanatic: (x, y) => y > 21 && x > 10.5 ? 'arm_l' : 0,
  phantom_pope: (x, y, z) => y < 28 && z > 9.5 ? 'arm_l' : 0, phantom_archcardinal: (x, y, z) => x > 12 && y > 27 ? 'arm_l' : x < -4 && z > 9 ? 'arm_r' : 0, phantom_cardinal: (x, y, z) => z > 10 && y > 14 && y < 32 ? 'arm_l' : 0,
  phantom_bishop: (x, y, z) => x > 9.5 && z > 6 ? 'arm_l' : x < -6 && z > 8 ? 'arm_r' : 0, phantom_fanatic: (x, y) => y > 21 && x > 10.5 ? 'arm_l' : 0 };
let html = fs.readFileSync(path.join(__dirname, '../../../art/religion/koncept/postavy.html'), 'utf8');
const put = (a, b) => { if (html.split(a).length != 2) throw new Error('koncept sa zmenil: ' + a); html = html.replace(a, b); };
// Diely sa podpíšu kosťou, na ktorej visia: rameno, predlaktie, ruka, hlava, nohy, plášť. Zvyšok je telo.
put('function arm(g,s,', "function arm(g,s,E,Wr,...a){const n=g.children.length,G=arm0(g,s,E,Wr,...a),k=s<0?'_r':'_l';for(let i=n;i<g.children.length;i++)g.children[i].userData.b=(g.children[i]==G?'hand':i<n+2?'arm':'fore')+k;(g.userData.J??={})[s]=[E.clone(),Wr.clone()];return G}function arm0(g,s,");
put('const legs=(g,c,b=', "const legs=(g,...a)=>{const n=g.children.length;legs0(g,...a);for(let i=n;i<g.children.length;i++)g.children[i].userData.b=i<n+(g.children.length-n)/2?'leg_r':'leg_l'};const legs0=(g,c,b=");
put('const cape=(g,c,o={})=>{', "const cape=(g,...a)=>{const n=g.children.length;cape0(g,...a);for(let i=n;i<g.children.length;i++)g.children[i].userData.b='cape'};const cape0=(g,c,o={})=>{");
put('function head(g,o={}){', "function head(g,o={}){const h=head0(g,o);h.userData.b??='head';return h}function head0(g,o={}){");
// Ľuďom z tváre netrčí nos (rozhodnutie zakladateľa, docs/civilization/31).
put('tp(h,0,2.4,3.6,1.1,2.1,1,k,{d:.4});', '');
// Voľne lietajúce mory a motýle kreslí hra sama (živé), do modelu nepatria.
put('const roj=(g,L)=>', 'const roj=(g,L)=>0&&');
put("mor(g,x,y,5,k,c?Vi:Ru,Math.sin(x*3+y)*.45)", '0');
put('mor(g,6,31,9,.5,Ru)', '0');
put('if(SC[m]){', "window.K={T,RK,Ag};document.title='ready';if(0){");
// Zelenú kult nenosí.
put("if(!N||c[0]!='#'", "if(N&&c=='#4d6b45')return'#5c1220';if(TM=='d'&&c=='#4d6b45')return'#24428a';if(TM=='f'&&c=='#4d6b45')return'#4a4a58';if(!N||c[0]!='#'");
put("w=q.get('w5')||'pokoj',arc=1", "w='pokoj',arc=0");
put('gate(g,0,37,-9,15.5);ring(B,0,0,-.4,18.4,28', 'gate(g,0,35,-8,11.4);ring(B,0,0,-.4,13.6,22');
put('Math.cos(a)*20.2,Math.sin(a)*20.2-.8', 'Math.cos(a)*15.4,Math.sin(a)*15.4-.8');
html = html.replace(/if\(ROW\[m\]\)/g, 'if(0)');
/** Ako drží ruky, keď to z polohy zápästí nevyplýva: both = obe na jednej veci, free = každá zvlášť. */
const HANDS = { dimen_archcardinal: 'both' };
module.exports = { html, PEOPLE, HELD, THEMES, themeOf, HANDS };
