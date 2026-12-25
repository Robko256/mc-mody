// Veci Architekta mysle v hre (client architect/client/Thoughts): rám myšlienky, bludisko, oko, veža a mesiac. Farby ako jeho podoba.
import { G, hsh } from './vox.mjs';
const W = '#f3eee3', W2 = '#d8d0c0', W3 = '#b3a994', K = '#13262d', K2 = '#1c343c', K3 = '#294851', CU = '#c98a55', CU2 = '#8d5a35', CU3 = '#5e3a22', T = '#35dcd6', T2 = '#d8fffb', AM = '#ffa24a', AM2 = '#ffe0b0', BR = '#4a3022', BR2 = '#2b1a14';
export const GLOW = { cold: T, warm: AM };
const part = (name, g) => ({ name, bone: name, pivot: [0, 0, 0], g });
/** Rám myšlienky: medené kovanie s nitmi, svietiaci pás a tmavé sklo, na ktoré hra kreslí, čo človek cíti. */
function frame(edge, edge2, edge3, light, glass, glass2) {
  const g = new G();
  for (let x = -13; x <= 13; x++) for (let y = -12; y <= 12; y++) {
    const e = Math.min(13 - Math.abs(x), 12 - Math.abs(y)), corner = 13 - Math.abs(x) + 12 - Math.abs(y);
    if (corner < 2) continue;
    if (e < 2) for (let z = -2; z <= 2; z++) g.set(x, y, z, Math.abs(z) == 2 && e == 1 ? edge3 : y > 9 || x < -11 ? edge2 : edge, 2);
    else if (e == 2) for (let z = -1; z <= 1; z++) g.set(x, y, z, light, 1);
    else g.set(x, y, 0, (x + y * 3) % 11 == 0 || hsh(x >> 2, y >> 2, 4) > .82 ? glass2 : glass);
  }
  for (const s of [-1, 1]) for (const t of [-1, 1]) for (let a = 0; a < 3; a++) for (let b = 0; b < 3; b++) for (const z of [-3, 3]) g.set(s * (12 - a), t * (11 - b), z, a == 1 && b == 1 ? light : edge2, a == 1 && b == 1 ? 1 : 2);
  // závesný krúžok a hrot dolu, aby bolo jasné, komu myšlienka patrí
  for (let x = -3; x <= 3; x++) for (let y = 0; y < 5; y++) { const q = Math.hypot(x, y - 1); if (q > 1.8 && q < 3.5) g.set(x, 13 + y, 0, edge2, 2); }
  for (let k = 0; k < 5; k++) for (let x = -4 + k; x <= 4 - k; x++) for (let z = -1; z <= 1; z++) g.set(x, -13 - k, z, k > 2 ? light : edge, k > 2 ? 1 : 2);
  return g;
}
export const architekt_ram = () => [part('frame', frame(CU2, CU, CU3, T, K, K2))];
export const architekt_ram_zly = () => [part('frame', frame(BR, CU2, BR2, AM, '#1d110d', '#2f1a12'))];
/** Okrúhle bludisko: porcelánové steny v troch kruhoch, jedna svietiaca cesta od okraja do stredu. Leží v rovine xz. */
export function architekt_kolo() {
  const g = new G(), R = [5, 9, 13, 17], gap = [.6, 3.4, 5.2, 1.9], wall = [2.1, 4.6, .9, 3.9];
  const off = (a, b) => Math.abs(Math.atan2(Math.sin(a - b), Math.cos(a - b)));
  for (let x = -19; x <= 19; x++) for (let z = -19; z <= 19; z++) {
    const q = Math.hypot(x, z), a = Math.atan2(z, x); if (q > 18.6) continue;
    const k = R.findIndex(r => Math.abs(q - r) < 1), ring = k >= 0 && off(a, gap[k]) * q > 2.2, zone = R.findIndex(r => q < r - 1),
      spoke = zone > 0 && off(a, wall[zone]) * q < 1 && q > R[zone - 1];
    if (ring || spoke) { const h = k == 3 ? 4 : 3; for (let y = -1; y < h; y++) g.set(x, y, z, k == 3 ? y == h - 1 ? CU : CU2 : y == h - 1 ? W : W2, k == 3 ? 2 : 0); }
    else {
      // cesta: v každom kruhu oblúk medzi dvoma bránami, kratšou stranou
      const from = gap[zone < 0 ? 3 : zone], to = zone > 0 ? gap[zone - 1] : from, d = Math.atan2(Math.sin(to - from), Math.cos(to - from)), t = Math.atan2(Math.sin(a - from), Math.cos(a - from)),
        on = zone > 0 && q > R[zone - 1] + 1 && q < R[zone] - 1 && (d > 0 ? t > -.2 && t < d + .2 : t < .2 && t > d - .2), door = k >= 0 && off(a, gap[k]) * q <= 1.2;
      g.set(x, -1, z, on || door || q < 3 ? T : (x + z) % 5 == 0 ? K3 : K2, on || door || q < 3 ? 1 : 0);
    }
  }
  for (let y = 0; y < 5; y++) for (let x = -1; x <= 1; x++) for (let z = -1; z <= 1; z++) if (y < 3 || !x && !z) g.set(x, y, z, y == 4 ? T2 : T, 1);
  return [part('wheel', g)];
}
/** Oko podvedomia: bronzové viečka, jantárová dúhovka so zvislou zrenicou. */
export function architekt_oko() {
  const g = new G();
  for (let x = -14; x <= 14; x++) {
    const h = 8 * Math.sqrt(Math.max(0, 1 - (x / 14.5) ** 2)) ** 1.4;
    for (let y = -10; y <= 10; y++) {
      const e = h - Math.abs(y), q = Math.hypot(x, y);
      if (e < -1.4) continue;
      if (e < 1) for (let z = -1; z <= 2; z++) g.set(x, y, z, y > 0 ? CU : z == 2 ? CU2 : CU3, 2);
      else for (const z of [0, 1]) {
        const iris = q < 5.6;
        g.set(x, y, z, iris ? Math.abs(x) < 1 && Math.abs(y) < 5 ? BR2 : q > 4.6 ? CU2 : hsh(x, y, 2) > .6 ? AM2 : AM : (Math.abs(x) + Math.abs(y)) % 6 == 0 ? '#7a4a2c' : BR, iris && !(Math.abs(x) < 1) && q < 4.7 ? 1 : 0);
      }
    }
  }
  // mihalnice ako lúče
  for (let k = -3; k <= 3; k++) { const a = Math.PI / 2 + k * .32; for (let r = 9; r < 14 - Math.abs(k) % 2 * 2; r++) for (const s of [1, -1]) if (s > 0 || k % 2 == 0) g.set(Math.round(Math.cos(a) * r * 1.15), Math.round(Math.sin(a) * r * s * .95), 0, r > 11 ? AM : CU, r > 11 ? 1 : 2); }
  return [part('eye', g)];
}
/** Veža mesta mysle: tri poschodia oddelené svetlom, medená strecha. */
export function architekt_veza() {
  const g = new G(); let y = 0;
  for (const [r, h] of [[6, 13], [5, 11], [4, 9]]) {
    for (let k = 0; k < h; k++, y++) for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) {
      const q = Math.hypot(x, z); if (q > r + .4) continue;
      const rim = k == 0 || k == h - 1, side = q > r - 1, win = side && (Math.abs(x) < 1 || Math.abs(z) < 1 || Math.abs(Math.abs(x) - Math.abs(z)) < 1 && r > 4) && k > 2 && k < h - 3;
      if (side || rim) g.set(x, y, z, win ? T : rim ? CU : (k + x + z) % 7 == 0 ? W2 : x + z > r ? W3 : W, win ? 1 : rim ? 2 : 0);
    }
    for (let k = 0; k < 2; k++, y++) for (let x = -r + 2; x <= r - 2; x++) for (let z = -r + 2; z <= r - 2; z++) if (Math.hypot(x, z) <= r - 1.6) g.set(x, y, z, T, 1);
  }
  for (let r = 6; r > 0; r--) for (let k = 0; k < 2; k++, y++) for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) { const q = Math.hypot(x, z); if (q <= r + .3 && q > r - 2.2) g.set(x, y, z, k ? CU : (x + z) % 3 == 0 ? CU3 : CU2, 2); }
  for (let k = 0; k < 6; k++, y++) g.set(0, y, 0, k == 5 ? T2 : CU, k == 5 ? 1 : 2);
  return [part('tower', g)];
}
/** Mesiac nad spiacim: porcelánový kosák s krátermi, zavreté oko a hviezda na nitke. */
export function architekt_mesiac() {
  const g = new G();
  for (let x = -12; x <= 12; x++) for (let y = -12; y <= 12; y++) {
    const a = Math.hypot(x, y), b = Math.hypot(x - 5.5, y - 1.5); if (a > 12 || b < 9.2) continue;
    for (let z = -2; z <= 2; z++) { if (a + Math.abs(z) > 13) continue; const edge = b < 10.4, c = Math.hypot(x + 9, y - 3) < 1.8 || Math.hypot(x + 5, y + 8) < 1.6; g.set(x, y, z, edge ? T : c ? W3 : a > 11 ? W2 : W, edge ? 1 : 0); }
  }
  for (let k = 0; k < 4; k++) { g.set(-10 + k, -1 - (k == 1 || k == 2 ? 1 : 0), 3, K); g.set(-10 + k, -1 - (k == 1 || k == 2 ? 1 : 0), -3, K); }
  for (let y = 4; y < 9; y++) g.set(4, y, 0, CU, 2);
  for (let k = -3; k <= 3; k++) { g.set(4 + k, 0, 0, Math.abs(k) > 1 ? T : T2, 1); g.set(4, k, 0, Math.abs(k) > 1 ? T : T2, 1); if (Math.abs(k) < 2) { g.set(4 + k, k, 0, T2, 1); g.set(4 + k, -k, 0, T2, 1); } }
  return [part('moon', g)];
}
