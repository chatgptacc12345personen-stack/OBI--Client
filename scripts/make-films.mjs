// Builds the OBI world films for the in-game main menu from the user's own recordings.
// Each recording: camera flight into the scene, then a still camera (water, clouds, light keep moving).
// Output per world: apps/launcher/src-tauri/resources/films/<id>.obif (JPEG frames, 1280x720, 30 fps):
//   main  = the recording from 0 to hold+LOOP seconds (flight, then the first loop pass)
//   blend = BLEND seconds that fade the loop's end back into its start, so the still part loops seamlessly:
//           playback goes main[0..n), then forever: blend[0..b), main[loopFrom..n)
// plus apps/launcher/src/prototype/assets/hold-<id>.jpg (the frame where the camera has stopped: title picture, glass blur).
// Usage: node scripts/make-films.mjs "<folder with the world folders>" [only-id]
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import os from "node:os";
import { fileURLToPath } from "node:url";

const SRC = process.argv[2];
const ONLY = process.argv[3];
const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const OUT = path.join(ROOT, "apps/launcher/src-tauri/resources/films");
const HOLD = path.join(ROOT, "apps/launcher/src/prototype/assets");
const FPS = 30, W = 1280, H = 720, LOOP = 4, BLEND = 1, Q = 5;
// world id (as in the launcher) → recording, second where the camera has come to rest
const WORLDS = [
  { id: "Amethyst", file: "Amethyst/REAL END.mp4", rest: 3.5 },
  { id: "Dunes", file: "Dunes/Dunes Design V2.mp4", rest: 5.5 },
  { id: "Alpine", file: "Alpines/Alpines V1.mp4", rest: 5.25 },
  { id: "Golden Hour", file: "Golden Hour/Golden Hour V1.mp4", rest: 8.75 },
  { id: "Ocean", file: "Ocean/Ocean V1.mp4", rest: 4.0 },
  { id: "Obsidian", file: "obsidian/obsidian V1.mp4", rest: 4.25 },
];

const ff = (args) => execFileSync("ffmpeg", ["-loglevel", "error", "-y", ...args], { stdio: "inherit" });
const slug = (id) => id.toLowerCase().replace(/\s+/g, "-");

function frames(dir) {
  return fs.readdirSync(dir).filter((f) => f.endsWith(".jpg")).sort().map((f) => fs.readFileSync(path.join(dir, f)));
}

fs.mkdirSync(OUT, { recursive: true });
for (const w of WORLDS) {
  if (ONLY && w.id !== ONLY) continue;
  const src = path.join(SRC, w.file);
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "obif-"));
  const end = w.rest + LOOP;
  const scale = `fps=${FPS},scale=${W}:${H}:flags=lanczos`;
  // decode 0 .. rest+LOOP+BLEND once from the start (seeking in AV1 recordings is not frame exact)
  fs.mkdirSync(path.join(tmp, "m"));
  ff(["-i", src, "-t", String(end + BLEND), "-vf", scale, "-q:v", "2", "-start_number", "0", path.join(tmp, "m", "%05d.jpg")]);
  const restFrame = Math.round(w.rest * FPS), endFrame = Math.round(end * FPS), nb = Math.round(BLEND * FPS);
  const seq = (start) => ["-framerate", String(FPS), "-start_number", String(start), "-i", path.join(tmp, "m", "%05d.jpg")];
  // blend part: frame t = mix(frame(end+t), frame(rest+t), t/nb)
  fs.mkdirSync(path.join(tmp, "b"));
  ff([...seq(endFrame), ...seq(restFrame), "-filter_complex", `[0:v][1:v]blend=all_expr='A*(1-N/${nb})+B*(N/${nb})'`,
    "-frames:v", String(nb), "-q:v", String(Q), "-start_number", "0", path.join(tmp, "b", "%05d.jpg")]);
  // main part: 0 .. rest+LOOP at the film quality
  fs.mkdirSync(path.join(tmp, "q"));
  ff([...seq(0), "-frames:v", String(endFrame), "-q:v", String(Q), "-start_number", "0", path.join(tmp, "q", "%05d.jpg")]);
  const main = frames(path.join(tmp, "q")), blend = frames(path.join(tmp, "b"));
  const loopFrom = restFrame + blend.length;
  // .obif: "OBIF", version, w, h, fps, main count, blend count, loopFrom, rest frame, then offsets + lengths, then JPEGs
  const all = [...main, ...blend];
  const head = Buffer.alloc(4 + 4 * 8 + all.length * 8);
  head.write("OBIF", 0, "latin1");
  [1, W, H, FPS, main.length, blend.length, loopFrom, restFrame].forEach((v, i) => head.writeInt32BE(v, 4 + i * 4));
  let off = head.length;
  all.forEach((b, i) => { head.writeInt32BE(off, 36 + i * 8); head.writeInt32BE(b.length, 40 + i * 8); off += b.length; });
  const file = path.join(OUT, `${slug(w.id)}.obif`);
  fs.writeFileSync(file, Buffer.concat([head, ...all]));
  // the resting frame as the title picture (taken from the decoded frames: seeking in AV1 recordings is not exact)
  fs.copyFileSync(path.join(tmp, "m", String(restFrame + 6).padStart(5, "0") + ".jpg"), path.join(HOLD, `hold-${slug(w.id)}.jpg`));
  fs.rmSync(tmp, { recursive: true, force: true });
  console.log(`${w.id}: ${main.length}+${blend.length} frames, loop from ${loopFrom}, ${(off / 1048576).toFixed(1)} MB`);
}
