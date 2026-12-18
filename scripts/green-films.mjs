// Builds the OBI world films from the user's recordings with a GREEN stand-in player (plain green skin):
// 1. finds the green player in every frame (position of the feet, height in pixels) → track for your own skin,
// 2. paints the green player out of the picture (filled in from the pixels around him; his real shadow stays),
// 3. finds where the camera comes to rest, and writes the film like make-films.mjs (main + seamless loop blend).
// Output: apps/launcher/src-tauri/resources/films/<id>.obif, apps/launcher/src/prototype/assets/hold-<id>.jpg,
//         apps/launcher/src/studio/tracks/<id>.json (feet x/y and height in film pixels per film frame).
// Usage: node scripts/green-films.mjs "<folder with the world folders>" [only-id]
import { spawn, execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import { fileURLToPath } from "node:url";

const SRC = process.argv[2];
const ONLY = process.argv[3];
const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const OUT = path.join(ROOT, "apps/launcher/src-tauri/resources/films");
const HOLD = path.join(ROOT, "apps/launcher/src/prototype/assets");
const TRACKS = path.join(ROOT, "apps/launcher/src/studio/tracks");
const FPS = 30, W = 1280, H = 720, LOOP = 4, BLEND = 1, Q = 5;
const WORLDS = [
  { id: "Amethyst", file: "Amethyst/END.mp4" },
  { id: "Dunes", file: "Dunes/Dunes.mp4" },
  { id: "Alpine", file: "Alpines/ALPINO.mp4" },
  { id: "Golden Hour", file: "Golden Hour/golden hour.mp4" },
  { id: "Ocean", file: "Ocean/Ocean.mp4", water: true },
  { id: "Obsidian", file: "obsidian/Alpin.mp4", warm: true },
];
const slug = (id) => id.toLowerCase().replace(/\s+/g, "-");
const ff = (args) => execFileSync("ffmpeg", ["-loglevel", "error", "-y", ...args], { stdio: "inherit" });

/** Reads the video as raw RGB frames (30 fps, 1280x720) and calls fn(frame, index) for each, in order. */
function frames(src, seconds, fn) {
  return new Promise((ok, bad) => {
    const p = spawn("ffmpeg", ["-loglevel", "error", "-i", src, "-t", String(seconds), "-vf", `fps=${FPS},scale=${W}:${H}:flags=lanczos`, "-f", "rawvideo", "-pix_fmt", "rgb24", "-"]);
    const size = W * H * 3;
    let buf = Buffer.alloc(0), n = 0, chain = Promise.resolve();
    p.stdout.on("data", (d) => {
      buf = Buffer.concat([buf, d]);
      while (buf.length >= size) {
        const f = Buffer.from(buf.subarray(0, size));
        buf = buf.subarray(size);
        const i = n++;
        chain = chain.then(() => fn(f, i));
      }
    });
    p.on("close", (code) => (code === 0 ? chain.then(() => ok(n), bad) : bad(new Error("ffmpeg " + code))));
    p.stderr.pipe(process.stderr);
  });
}

/** Strongly green pixels (the stand-in skin, lit, in shade or in haze); grass, leaves and seagrass are not that pure. */
// Lava light warms it (red up to half of green). Under water the fog turns the skin blue-green (about 38/127/93): there blue may be higher, red must stay low.
let water = false, warm = false;
const isGreen = (f, i) => {
  const r = f[i], g = f[i + 1], b = f[i + 2];
  if (water) return g > 70 && g - Math.max(r, b) > 18 && r < g * 0.34 && b < g * 0.8;
  return g > 60 && g - Math.max(r, b) > 50 && r < g * (warm ? 0.55 : 0.38) && b < g * 0.34;
};

/** All green blobs of a frame (biggest first) and the green mask. */
function findBlobs(f) {
  const m = new Uint8Array(W * H);
  for (let p = 0, i = 0; p < W * H; p++, i += 3) if (isGreen(f, i)) m[p] = 1;
  const lab = new Int32Array(W * H), stack = [], blobs = [];
  let id = 0;
  for (let s = 0; s < W * H; s++) {
    if (!m[s] || lab[s]) continue;
    id++;
    let n = 0, x0 = W, y0 = H, x1 = 0, y1 = 0, sx = 0;
    stack.push(s); lab[s] = id;
    while (stack.length) {
      const p = stack.pop(), x = p % W, y = (p / W) | 0;
      n++; sx += x;
      if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y;
      for (const q of [p - 1, p + 1, p - W, p + W]) {
        if (q < 0 || q >= W * H || lab[q] || !m[q]) continue;
        if ((q === p - 1 && x === 0) || (q === p + 1 && x === W - 1)) continue;
        lab[q] = id; stack.push(q);
      }
    }
    if (n >= 6) blobs.push({ n, x0, y0, x1, y1, x: sx / n });
  }
  blobs.sort((p, q) => q.n - p.n);
  return { m, blobs: blobs.slice(0, 8) };
}

/** The player of a frame from his chosen box: every green pixel in and right around it. */
function playerIn(m, box) {
  const keep = new Uint8Array(W * H);
  const pad = Math.round((box.y1 - box.y0) * 0.15) + 4;
  const x0 = Math.max(0, box.x0 - pad), x1 = Math.min(W - 1, box.x1 + pad), y0 = Math.max(0, box.y0 - pad), y1 = Math.min(H - 1, box.y1 + pad);
  let n = 0;
  for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) if (m[y * W + x]) { keep[y * W + x] = 1; n++; }
  return { mask: keep, x0, y0, x1, y1, n, x: box.x, y: box.y1 };
}

/** Picks the player among the blobs of every frame so that his path is continuous (best path through all frames). */
function choose(cands) {
  const n = cands.length, NONE = 3.5;
  const opts = cands.map((c) => [null, ...c]);
  const cost = opts.map((o) => o.map((b) => (b ? -Math.log(b.n) : -Math.log(30) + NONE)));
  const acc = [cost[0].slice()], from = [cost[0].map(() => -1)];
  for (let t = 1; t < n; t++) {
    const row = [], fr = [];
    for (let j = 0; j < opts[t].length; j++) {
      const b = opts[t][j];
      let best = Infinity, bi = 0;
      for (let i = 0; i < opts[t - 1].length; i++) {
        const a = opts[t - 1][i];
        let tc;
        if (!a && !b) tc = 0;
        else if (!a || !b) tc = 2.5;
        else {
          const sz = Math.max(6, a.y1 - a.y0, b.y1 - b.y0);
          const d = Math.hypot(a.x - b.x, a.y1 - b.y1) / (sz * 0.6 + 12);
          const r = Math.abs(Math.log((b.n + 4) / (a.n + 4)));
          tc = d * d + r * 1.5;
        }
        const v = acc[t - 1][i] + tc;
        if (v < best) { best = v; bi = i; }
      }
      row.push(best + cost[t][j]); fr.push(bi);
    }
    acc.push(row); from.push(fr);
  }
  let j = acc[n - 1].indexOf(Math.min(...acc[n - 1]));
  const out = new Array(n);
  for (let t = n - 1; t >= 0; t--) { out[t] = opts[t][j]; j = from[t][j]; }
  return out;
}

/** Paints the masked pixels out: grow the mask by a few pixels (soft edges), fill from the border inwards. */
function paintOut(f, pl) {
  const g = 3, x0 = Math.max(0, pl.x0 - g - 2), x1 = Math.min(W - 1, pl.x1 + g + 2), y0 = Math.max(0, pl.y0 - g - 2), y1 = Math.min(H - 1, pl.y1 + g + 2);
  const bw = x1 - x0 + 1, bh = y1 - y0 + 1;
  const hole = new Uint8Array(bw * bh);
  for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
    let on = false;
    for (let dy = -g; dy <= g && !on; dy++) for (let dx = -g; dx <= g && !on; dx++) {
      const xx = x + dx, yy = y + dy;
      if (xx >= 0 && yy >= 0 && xx < W && yy < H && pl.mask[yy * W + xx]) on = true;
    }
    if (on) hole[(y - y0) * bw + (x - x0)] = 1;
  }
  // onion peel: each round fills the hole pixels that have filled neighbours with their average
  let left = hole.reduce((a, b) => a + b, 0), guard = 0;
  while (left > 0 && guard++ < 400) {
    const fill = [];
    for (let y = 0; y < bh; y++) for (let x = 0; x < bw; x++) {
      if (!hole[y * bw + x]) continue;
      let r = 0, gg = 0, b = 0, n = 0;
      for (const [dx, dy] of [[-1, 0], [1, 0], [0, -1], [0, 1], [-1, -1], [1, 1], [-1, 1], [1, -1]]) {
        const xx = x + dx, yy = y + dy;
        if (xx < 0 || yy < 0 || xx >= bw || yy >= bh || hole[yy * bw + xx]) continue;
        const i = ((yy + y0) * W + xx + x0) * 3;
        r += f[i]; gg += f[i + 1]; b += f[i + 2]; n++;
      }
      if (n >= 2 || (n === 1 && guard > 3)) fill.push([x, y, r / n, gg / n, b / n]);
    }
    for (const [x, y, r, gg, b] of fill) {
      const i = ((y + y0) * W + x + x0) * 3;
      f[i] = r; f[i + 1] = gg; f[i + 2] = b; hole[y * bw + x] = 0; left--;
    }
    if (!fill.length) break;
  }
}

/** How much the picture moved since the last frame (camera flight), on a coarse grid away from the player. */
function motion(f, last, pl) {
  if (!last) return 999;
  let d = 0, n = 0;
  for (let y = 8; y < H; y += 16) for (let x = 8; x < W; x += 16) {
    if (pl && x > pl.x0 - 40 && x < pl.x1 + 40 && y > pl.y0 - 40 && y < pl.y1 + 40) continue;
    const i = (y * W + x) * 3;
    d += Math.abs(f[i] - last[i]) + Math.abs(f[i + 1] - last[i + 1]) + Math.abs(f[i + 2] - last[i + 2]); n++;
  }
  return d / n / 3;
}

/** How far the ground around his feet moved since the last frame (the camera's share of his motion): [dx, dy]. */
function groundShift(f, last, pl) {
  if (!last || !pl) return [0, 0];
  const h = Math.max(8, pl.y1 - pl.y0), x0 = Math.round(pl.x - h * 0.9), x1 = Math.round(pl.x + h * 0.9);
  const y0 = Math.round(pl.y1 - h * 0.35), y1 = Math.round(pl.y1 + h * 0.25), R = Math.min(40, Math.round(h * 0.4) + 6);
  const pts = [];
  for (let y = y0; y <= y1; y += 3) for (let x = x0; x <= x1; x += 3) {
    if (x < R || y < R || x >= W - R || y >= H - R) continue;
    if (pl.mask[y * W + x] || (x > pl.x0 - 4 && x < pl.x1 + 4 && y > pl.y0 - 4 && y < pl.y1 + 4)) continue;
    pts.push(y * W + x);
  }
  if (pts.length < 20) return [0, 0];
  let best = [0, 0], bd = Infinity;
  const sad = (dx, dy) => { let d = 0; for (const p of pts) { const i = p * 3, j = (p - dy * W - dx) * 3; d += Math.abs(f[i] - last[j]) + Math.abs(f[i + 1] - last[j + 1]) + Math.abs(f[i + 2] - last[j + 2]); } return d; };
  for (let dy = -R; dy <= R; dy += 2) for (let dx = -R; dx <= R; dx += 2) { const d = sad(dx, dy); if (d < bd) { bd = d; best = [dx, dy]; } }
  const [bx, by] = best;
  for (let dy = by - 1; dy <= by + 1; dy++) for (let dx = bx - 1; dx <= bx + 1; dx++) { if (Math.abs(dx) > R || Math.abs(dy) > R) continue; const d = sad(dx, dy); if (d < bd) { bd = d; best = [dx, dy]; } }
  return best;
}

/** Turns the raw green boxes into the path of your player: gaps filled, smoothed, walking direction and step phase. */
function shape(raw, shift, rest) {
  const n = raw.length;
  // drop specks far from the player and boxes cut by the picture edge (size from the nearest whole box)
  const ok = raw.map((r) => r && r.n >= 10 ? r : null);
  for (let i = 1; i < n; i++) {
    const a = ok[i - 1], b = ok[i];
    if (a && b && Math.hypot(a.x - b.x, a.y1 - b.y1) > Math.max(120, (a.y1 - a.y0) * 1.5) && b.n < a.n * 0.4) ok[i] = null;
  }
  const pts = ok.map((r) => r ? { x: r.x, y: r.y1, s: r.y1 - r.y0, cut: r.y1 >= H - 2 || r.y0 <= 1 || r.x0 <= 1 || r.x1 >= W - 2 } : null);
  for (let i = 0; i < n; i++) {
    const p = pts[i];
    if (!p || !p.cut) continue;
    let s = 0;
    for (let d = 1; d < 30 && !s; d++) for (const j of [i - d, i + d]) if (pts[j] && !pts[j].cut && !s) s = pts[j].s;
    if (s && s > p.s) { if (raw[i].y1 >= H - 2) p.y = raw[i].y0 + s; p.s = s; }
  }
  // fill short gaps (he is briefly hidden), longer gaps stay empty (out of the picture)
  for (let i = 0; i < n; i++) {
    if (pts[i]) continue;
    let j = i; while (j < n && !pts[j]) j++;
    if (i > 0 && j < n && j - i <= 8) for (let k = i; k < j; k++) { const t = (k - i + 1) / (j - i + 1), a = pts[i - 1], b = pts[j]; pts[k] = { x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t, s: a.s + (b.s - a.s) * t }; }
    i = j;
  }
  const sm = (i, k) => { let a = 0, c = 0; for (let d = -2; d <= 2; d++) if (pts[i + d]) { a += pts[i + d][k]; c++; } return a / c; };
  const out = pts.map((p, i) => p ? { x: sm(i, "x"), y: sm(i, "y"), s: sm(i, "s") } : null);
  // his own motion = movement on screen minus the ground moving under the camera
  const v = out.map((p, i) => {
    if (!p || !out[i - 1]) return null;
    return [p.x - out[i - 1].x - shift[i][0], p.y - out[i - 1].y - shift[i][1]];
  });
  let phase = 0;
  return out.map((p, i) => {
    if (!p) return null;
    let vx = 0, vy = 0, c = 0;
    for (let d = -6; d <= 6; d++) if (v[i + d]) { vx += v[i + d][0]; vy += v[i + d][1]; c++; }
    if (c) { vx /= c; vy /= c; }
    const speed = Math.hypot(vx, vy * 1.8) / Math.max(8, p.s); // player heights per frame
    const walking = speed > 0.012;
    if (walking) phase = (phase + speed / 0.9) % 1;
    const dir = walking ? ((Math.round(Math.atan2(vx, vy * 1.8) / (Math.PI / 4)) % 8) + 8) % 8 : -1;
    return [Math.round(p.x), Math.round(p.y), Math.round(p.s), dir, +phase.toFixed(3)];
  });
}

fs.mkdirSync(OUT, { recursive: true });
fs.mkdirSync(TRACKS, { recursive: true });
for (const w of WORLDS) {
  if (ONLY && w.id !== ONLY) continue;
  water = !!w.water; warm = !!w.warm;
  const src = path.join(SRC, w.file);
  const dur = Number(execFileSync("ffprobe", ["-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", src]).toString());
  // ---- pass 1: track the player and the camera through the whole recording
  // pass 1: green blobs and camera motion; then the continuous path of the player through them
  const cands = [], move = [];
  let last = null;
  await frames(src, dur, (f) => { const { blobs } = findBlobs(f); cands.push(blobs); move.push(motion(f, last, null)); last = f; });
  const raw = choose(cands);
  // pass 2: how the ground around his feet moves (the camera's share of his motion)
  const shift = [];
  last = null;
  await frames(src, dur, (f, i) => { const { m } = findBlobs(f); shift.push(raw[i] ? groundShift(f, last, playerIn(m, raw[i])) : [0, 0]); last = f; });
  // the camera rests from the first frame after which the picture barely moves for a second
  let rest = move.length - 1;
  if (process.env.DEBUG_TRACK) fs.writeFileSync(path.join(os.tmpdir(), `raw-${slug(w.id)}.json`), JSON.stringify({ raw, shift, move }));
  for (let i = 1; i < move.length - FPS; i++) if (move.slice(i, i + FPS).every((m) => m < 1.2)) { rest = i; break; }
  const track = shape(raw, shift, rest);
  // the loop starts once he has also arrived and stands still
  let settle = rest;
  for (let i = rest; i < track.length - FPS; i++) if (track.slice(i, i + FPS).every((t) => t && t[3] < 0)) { settle = i; break; }
  const end = Math.min(settle + LOOP * FPS, track.length - BLEND * FPS - 1);
  rest = settle;
  fs.writeFileSync(path.join(TRACKS, `${slug(w.id)}.json`), JSON.stringify({ world: w.id, fps: FPS, rest, track: track.slice(0, end) }));
  // ---- pass 2: the film without the green player, 0 .. end + blend
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "obig-"));
  fs.mkdirSync(path.join(tmp, "m"));
  const enc = spawn("ffmpeg", ["-loglevel", "error", "-y", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", `${W}x${H}`, "-r", String(FPS), "-i", "-", "-q:v", "2", "-start_number", "0", path.join(tmp, "m", "%05d.jpg")], { stdio: ["pipe", "inherit", "inherit"] });
  await frames(src, (end + BLEND * FPS + 1) / FPS, (f, i) => new Promise((ok) => {
    const { m, blobs } = findBlobs(f);
    if (raw[i]) paintOut(f, playerIn(m, raw[i]));
    // also every other green blob: parts of the player the path missed (cut at the frame edge, a lost frame)
    for (const b of blobs) if (!raw[i] || b.x1 < raw[i].x0 || b.x0 > raw[i].x1 || b.y1 < raw[i].y0 || b.y0 > raw[i].y1) paintOut(f, playerIn(m, b));
    if (!enc.stdin.write(f)) enc.stdin.once("drain", ok); else ok();
  }));
  enc.stdin.end();
  await new Promise((ok) => enc.on("close", ok));
  const nb = BLEND * FPS;
  const seq = (start) => ["-framerate", String(FPS), "-start_number", String(start), "-i", path.join(tmp, "m", "%05d.jpg")];
  fs.mkdirSync(path.join(tmp, "b"));
  ff([...seq(end), ...seq(rest), "-filter_complex", `[0:v][1:v]blend=all_expr='A*(1-N/${nb})+B*(N/${nb})'`, "-frames:v", String(nb), "-q:v", String(Q), "-start_number", "0", path.join(tmp, "b", "%05d.jpg")]);
  fs.mkdirSync(path.join(tmp, "q"));
  ff([...seq(0), "-frames:v", String(end), "-q:v", String(Q), "-start_number", "0", path.join(tmp, "q", "%05d.jpg")]);
  const read = (d) => fs.readdirSync(d).filter((x) => x.endsWith(".jpg")).sort().map((x) => fs.readFileSync(path.join(d, x)));
  const main = read(path.join(tmp, "q")), blend = read(path.join(tmp, "b"));
  const all = [...main, ...blend];
  const head = Buffer.alloc(36 + all.length * 8);
  head.write("OBIF", 0, "latin1");
  [1, W, H, FPS, main.length, blend.length, rest + blend.length, rest].forEach((v, i) => head.writeInt32BE(v, 4 + i * 4));
  let off = head.length;
  all.forEach((b, i) => { head.writeInt32BE(off, 36 + i * 8); head.writeInt32BE(b.length, 40 + i * 8); off += b.length; });
  fs.writeFileSync(path.join(OUT, `${slug(w.id)}.obif`), Buffer.concat([head, ...all]));
  fs.copyFileSync(path.join(tmp, "m", String(rest + 15).padStart(5, "0") + ".jpg"), path.join(HOLD, `hold-${slug(w.id)}.jpg`));
  fs.rmSync(tmp, { recursive: true, force: true });
  const seen = track.filter(Boolean).length;
  console.log(`${w.id}: ${track.length} frames, player in ${seen}, camera rests at ${(rest / FPS).toFixed(2)} s, film ${main.length}+${blend.length} (${(off / 1048576).toFixed(1)} MB)`);
}
