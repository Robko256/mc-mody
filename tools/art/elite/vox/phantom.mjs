// Prízrak na hranie: schválená kresba (drafts.prizrak) so všetkými detailmi, len vyladená (zakladateľ 25. 12.: „nie im uberať, skôr to
// optimalizovať“). Látka má väčšie kusy a čitateľné záhyby, tváre a masky ostávajú jemné; plášť sa hýbe s krokom, masky sa vznášajú.
import { G } from './vox.mjs';
import { prizrak as draft } from './drafts.mjs';
/** Látka v kusoch 2 × 2 × 2: vyhrá najčastejšia farba, svetlý lem má prednosť, aby nezanikol. */
export const cloth = (g, trim) => {
  const cells = new Map(), out = new G();
  for (const v of g.m.values()) { const k = [v.x >> 1, v.y >> 1, v.z >> 1].join(); if (!cells.has(k)) cells.set(k, []); cells.get(k).push(v); }
  for (const [k, vs] of cells) {
    if (vs.length < 2) continue;
    const n = new Map(); for (const v of vs) n.set(v.c, (n.get(v.c) ?? 0) + (trim.includes(v.c) ? 1.7 : 1) + (v.o == 1 ? 9 : 0));
    const c = [...n].sort((a, b) => b[1] - a[1])[0][0], o = vs.find(v => v.c == c).o, [x, y, z] = k.split(',').map(i => i * 2);
    out.box(x, y, z, x + 1, y + 1, z + 1, c, o);
  }
  return out;
};
export function prizrak() {
  const parts = Object.fromEntries(draft({ held: 0 }).map(p => [p.name, p])), trim = ['#d8dee9', '#98a2b4'], tone = { '#14151c': '#171922', '#1e2029': '#232632', '#2b2e3a': '#383d4d' };
  for (const n of ['body', 'arm_r', 'arm_l']) for (const v of parts[n].g.m.values()) v.c = tone[v.c] ?? v.c;
  const body = new G(), cape = new G(), robe = new G(), halo = new G();
  // Vesta zo zrkadlových črepov a sponka ostávajú jemné.
  const fine = new G(), rough = new G(); for (const v of parts.body.g.m.values()) (Math.abs(v.x + .5) < 14 && v.y > 21 && v.y < 98 && v.z > 1 && v.z < 7 || v.z > 6 && v.y > 88 && Math.abs(v.x + .5) < 4 ? fine : rough).set(v.x, v.y, v.z, v.c, v.o);
  for (const v of cloth(rough, trim).add(fine).m.values()) (v.y < 78 && v.z < -10 ? cape : v.y < 50 && !(Math.abs(v.x + .5) < 14 && v.y > 21 && v.z > 1 && v.z < 9) ? robe : body).set(v.x, v.y, v.z, v.c, v.o);
  for (const n in parts) if (n.startsWith('mask_')) halo.add(parts[n].g);
  // Rukáv zjednotí látku, prsty ostanú tenké.
  const arm = p => { const hand = new G(), sleeve = new G(); for (const v of p.g.m.values()) (v.y < p.pivot[1] - 40 ? hand : sleeve).set(v.x, v.y, v.z, v.c, v.o); return { ...p, g: cloth(sleeve, trim).add(hand) }; };
  return [parts.head, { ...parts.body, g: body }, { name: 'cape', bone: 'cape', pivot: [0, 78, -11], g: cape }, arm(parts.arm_r), arm(parts.arm_l),
    { name: 'robe', bone: 'robe', pivot: [0, 50, 0], g: robe }, { name: 'halo', bone: 'halo', pivot: [0, 104, -34], g: halo }];
}
