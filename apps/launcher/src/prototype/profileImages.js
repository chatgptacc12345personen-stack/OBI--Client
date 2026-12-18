// Profile pictures: real Minecraft shots (shader screenshots of the OBI worlds and scenes), one per profile.
// A name that fits a motif gets it first; every other profile gets a different free picture, so two profiles
// never share one while pictures are left.
import world0 from "./assets/world-0.webp";
import world1 from "./assets/world-1.webp";
import world2 from "./assets/world-2.webp";
import world3 from "./assets/world-3.webp";
import world4 from "./assets/world-4.webp";
import world5 from "./assets/world-5.webp";
import scene1 from "./assets/scene-1.jpg";
import scene2 from "./assets/scene-2.jpg";
import scene3 from "./assets/scene-3.jpg";
import scene4 from "./assets/scene-4.jpg";
import scene5 from "./assets/scene-5.jpg";
import grove from "./assets/cherry-grove.jpg";
import trail from "./assets/cherry-trail.jpg";
import valley from "./assets/cherry-valley.jpg";
import panorama from "./assets/cherry-panorama.jpg";

const POOL = [world3, world0, world4, world2, scene1, world1, grove, scene2, world5, scene3, valley, scene4, trail, scene5, panorama];
const MOTIFS = [
  [/crystal|pvp|combat|duel|arena|bedwars/, world5],
  [/build|creative|bau|architekt/, scene2],
  [/survival|vanilla|hardcore|smp|default|standard/, world3],
  [/cherry|kirsch|sakura/, grove],
  [/explor|adventure|reise|abenteuer/, world2],
  [/ocean|meer|wasser|insel|island/, world4],
  [/fps|optim|sodium|performance|lunar/, world0],
];

const hash = (s) => [...s].reduce((a, c) => (a * 31 + c.charCodeAt(0)) >>> 0, 7);

/** Picture per profile id; stable for the same list of profiles. own: your own pictures by profile id. */
export function profileImages(profiles, own = {}) {
  const out = {}, used = new Set();
  for (const p of profiles) {
    if (own[p.id]) { out[p.id] = own[p.id]; continue; }
    const n = (p.name || "").toLowerCase();
    const m = MOTIFS.find(([re, img]) => re.test(n) && !used.has(img));
    if (m) { out[p.id] = m[1]; used.add(m[1]); }
  }
  for (const p of profiles) {
    if (out[p.id]) continue;
    const start = hash(p.id || p.name || "");
    let img = POOL[start % POOL.length];
    for (let i = 0; i < POOL.length && used.has(img); i++) img = POOL[(start + i) % POOL.length];
    out[p.id] = img;
    used.add(img);
  }
  return out;
}

/** Single profile (old callers). */
export function profileImage(name) {
  return profileImages([{ id: name, name }])[name];
}
