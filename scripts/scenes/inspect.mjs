// node scripts/scenes/inspect.mjs <replay.zip> : player and moving entities of a Flashback replay
import fs from "node:fs"; import os from "node:os"; import path from "node:path"; import { execFileSync } from "node:child_process";
import { readSegment, moveEntities, createLocalPlayer } from "./flashback.mjs";
const zip = process.argv[2];
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "fbi-"));
execFileSync("unzip", ["-q", "-o", zip, "c0.flashback", "metadata.json", "-d", tmp]);
const buf = fs.readFileSync(path.join(tmp, "c0.flashback"));
let lp; const ents = {}; let dims = new Set();
readSegment(buf, (n, p, t) => {
  if (n.endsWith("create_local_player")) lp = createLocalPlayer(p);
  if (n.endsWith("move_entities")) for (const e of moveEntities(p)) { dims.add(e.dim); (ents[e.id] ??= []).push([t, e.x, e.y, e.z, e.yaw, e.pitch, e.head, e.ground]); }
});
const d = (a, b) => Math.hypot(a[1] - b[1], a[2] - b[2], a[3] - b[3]);
let pid = null, best = 1e9;
for (const [id, a] of Object.entries(ents)) { const dd = Math.hypot(a[0][1] - lp.x, a[0][2] - lp.y, a[0][3] - lp.z); if (dd < best) { best = dd; pid = id; } }
console.log("dims", [...dims], "player", pid, "start", lp.x.toFixed(1), lp.y.toFixed(1), lp.z.toFixed(1));
for (const [id, a] of Object.entries(ents)) {
  let path_ = 0; for (let i = 1; i < a.length; i++) path_ += d(a[i - 1], a[i]);
  if (path_ < 2 && id !== pid) continue;
  console.log(id === pid ? "PLAYER" : "ent", id, "n", a.length, "ticks", a[0][0], "-", a.at(-1)[0], "path", path_.toFixed(1), "from", a[0].slice(1, 4).map((v) => v.toFixed(1)).join(","), "to", a.at(-1).slice(1, 4).map((v) => v.toFixed(1)).join(","));
}
fs.writeFileSync(path.join(os.tmpdir(), "fbi-" + path.basename(zip) + ".json"), JSON.stringify({ lp, pid, ents }));
