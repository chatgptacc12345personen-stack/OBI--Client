// Builds the live OBI menu scenes from the user's Flashback recordings (OneClient) and the world they were made in.
//   node scripts/scenes/build-scenes.mjs <minecraft dir with flashback/ and saves/> [World]
// Per world it writes apps/launcher/src-tauri/resources/scenes/<slug>.zip with
//   scene.json  camera keyframes (Flashback's smooth path), the player's path tick by tick (position, look,
//               sneaking, the boat he sits in), time of day, dimension
//   world/      a small copy of the save: only the chunks the camera can see, level.dat cleaned up
//               (vanilla data pack only, no inventory, nothing ticks, spectators do not generate chunks)
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import zlib from "node:zlib";
import { execFileSync } from "node:child_process";
import { readSegment, moveEntities, createLocalPlayer } from "./flashback.mjs";
import * as nbt from "./nbt.mjs";

const MC = process.argv[2];
const ONLY = process.argv[3];
const SAVE = "Neue Welt";
const WORLDS = [
  { id: "Amethyst", replay: "Amethyst_V5" },
  { id: "Dunes", replay: "Dunes_V5" },
  { id: "Alpine", replay: "Alpin_V5" },
  { id: "Golden Hour", replay: "Golden_Hour_V5" },
  { id: "Ocean", replay: "Ocean_V5" },
  { id: "Obsidian", replay: "Obsidian_V5" },
];
const RADIUS = 13; // chunks around everything the camera passes (the game shows at most 12 in the menu, so no edge is visible)
const OUT = path.resolve("apps/launcher/src-tauri/resources/scenes");
const slug = (id) => id.toLowerCase().replace(/\s+/g, "-");
const DIM_DIR = { "minecraft:overworld": "", "minecraft:the_nether": "DIM-1", "minecraft:the_end": "DIM1" };
// clientbound play packet ids of 1.21.11 (protocol 774) that the scene uses
const P = { ADD_ENTITY: 0x01, SET_ENTITY_DATA: 0x61, SET_PASSENGERS: 0x69, SET_TIME: 0x6f };

function replayData(zip) {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "obiscene-"));
  execFileSync("unzip", ["-q", "-o", zip, "c0.flashback", "metadata.json", "-d", tmp]);
  const meta = JSON.parse(fs.readFileSync(path.join(tmp, "metadata.json"), "utf8"));
  const buf = fs.readFileSync(path.join(tmp, "c0.flashback"));
  fs.rmSync(tmp, { recursive: true, force: true });
  let lp = null, dim = null, dayTime = null, dayAt = 0;
  const moves = {}, types = {}, riding = [], data = {};
  readSegment(buf, (name, p, tick) => {
    if (name.endsWith("create_local_player")) lp = createLocalPlayer(p);
    else if (name.endsWith("move_entities")) for (const e of moveEntities(p)) { dim = e.dim; (moves[e.id] ??= []).push([tick, e.x, e.y, e.z, e.yaw, e.pitch, e.head]); }
    else if (name.endsWith("game_packet")) {
      const id = p.vint();
      if (id === P.ADD_ENTITY) { const e = p.vint(); p.slice(16); types[e] = p.vint(); }
      else if (id === P.SET_PASSENGERS) { const v = p.vint(); const n = p.vint(); riding.push([tick, v, Array.from({ length: n }, () => p.vint())]); }
      else if (id === P.SET_TIME) { p.long(); const d = Number(p.long()); if (dayTime === null || tick <= 1) { dayTime = d; dayAt = tick; } }
      else if (id === P.SET_ENTITY_DATA) {
        const e = p.vint();
        for (let i = p.u8(); i !== 0xff; i = p.u8()) {
          const type = p.vint();
          // byte, varint, boolean and pose are all we need (flags, pose, the boat's paddles); other sizes vary
          let val;
          if (type === 0 || type === 8) val = p.u8();
          else if (type === 1 || type === 20) val = p.vint();
          else break;
          ((data[e] ??= {})[i] ??= []).push([tick, val]);
        }
      }
    }
  });
  // the recorded player: the entity that starts where the local player was created
  let pid = null, best = Infinity;
  for (const [id, a] of Object.entries(moves)) { const d = Math.hypot(a[0][1] - lp.x, a[0][2] - lp.y, a[0][3] - lp.z); if (a[0][0] <= 1 && d < best) { best = d; pid = +id; } }
  return { meta, lp, pid, dim, dayTime, dayAt, moves, types, riding, data };
}

/** Value of a sparse per-tick list at tick t (last one at or before t). */
function at(list, t, d = null) {
  let r = d;
  if (list) for (const x of list) { if (x[0] <= t) r = x; else break; }
  return r;
}

// ---------------------------------------------------------------- region files
function readRegion(file) {
  if (!fs.existsSync(file) || fs.statSync(file).size < 8192) return null;
  return fs.readFileSync(file);
}
function chunkBytes(reg, cx, cz) {
  const i = 4 * ((cx & 31) + (cz & 31) * 32);
  const off = (reg.readUInt32BE(i) >>> 8) * 4096, sec = reg[i + 3];
  if (!off || !sec) return null;
  const len = reg.readUInt32BE(off);
  if ((reg[off + 4] & 0x80) !== 0) return null; // stored outside (.mcc): too big for a menu scene, skip
  return reg.subarray(off, off + 4 + len);
}
function writeRegion(file, chunks) {
  const head = Buffer.alloc(8192), body = [];
  let sector = 2;
  for (const [[cx, cz], data] of chunks) {
    const n = Math.ceil(data.length / 4096);
    const i = 4 * ((cx & 31) + (cz & 31) * 32);
    head.writeUInt32BE((sector << 8) | n, i);
    head.writeUInt32BE(Math.floor(Date.now() / 1000), 4096 + i);
    const pad = Buffer.alloc(n * 4096); data.copy(pad);
    body.push(pad); sector += n;
  }
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, Buffer.concat([head, ...body]));
}
function copyChunks(srcDir, dstDir, keep, copied = []) {
  const byRegion = new Map();
  for (const k of keep) { const [cx, cz] = k.split(",").map(Number); const r = `r.${cx >> 5}.${cz >> 5}.mca`; if (!byRegion.has(r)) byRegion.set(r, []); byRegion.get(r).push([cx, cz]); }
  let n = 0;
  for (const [r, list] of byRegion) {
    const reg = readRegion(path.join(srcDir, r));
    if (!reg) continue;
    const chunks = [];
    for (const [cx, cz] of list) { const b = chunkBytes(reg, cx, cz); if (b) { chunks.push([[cx, cz], b]); copied.push([cx, cz]); } }
    if (chunks.length) { writeRegion(path.join(dstDir, r), chunks); n += chunks.length; }
  }
  return n;
}

// ---------------------------------------------------------------- level.dat
function levelDat(src, dst, { dim, pos, dayTime }) {
  const root = nbt.read(zlib.gunzipSync(fs.readFileSync(src)));
  const d = root.v.Data.v;
  const B = (v) => ({ t: nbt.T.BYTE, v }), I = (v) => ({ t: nbt.T.INT, v }), F = (v) => ({ t: nbt.T.FLOAT, v });
  d.LevelName = { t: nbt.T.STRING, v: "OBI Szene" };
  d.DataPacks = { t: nbt.T.COMPOUND, v: { Enabled: { t: nbt.T.LIST, v: { et: nbt.T.STRING, a: ["vanilla"] } }, Disabled: { t: nbt.T.LIST, v: { et: nbt.T.STRING, a: [] } } } };
  d.GameType = I(3);
  d.allowCommands = B(1);
  d.DayTime = { t: nbt.T.LONG, v: BigInt(dayTime) };
  d.raining = B(0); d.thundering = B(0); d.clearWeatherTime = I(1000000);
  delete d.WanderingTraderId; delete d.CustomBossEvents; delete d.ScheduledEvents;
  const off = { advance_time: 0, advance_weather: 0, spawn_mobs: 0, spawn_monsters: 0, spawn_patrols: 0, spawn_phantoms: 0, spawn_wandering_traders: 0, spawn_wardens: 0,
    random_tick_speed: 0, mob_griefing: 0, fire_spread_radius_around_player: 0, spectators_generate_chunks: 1, show_advancement_messages: 0, send_command_feedback: 0,
    log_admin_commands: 0, command_block_output: 0, show_death_messages: 0, locator_bar: 0, raids: 0 };
  for (const [k, v] of Object.entries(off)) { const key = "minecraft:" + k; const t = d.game_rules.v[key]?.t ?? nbt.T.BYTE; d.game_rules.v[key] = { t, v } }
  // the player: a spectator at the first camera position, nothing in his pockets
  const old = d.Player.v;
  d.Player = { t: nbt.T.COMPOUND, v: {
    DataVersion: old.DataVersion, UUID: old.UUID,
    Dimension: { t: nbt.T.STRING, v: dim },
    Pos: { t: nbt.T.LIST, v: { et: nbt.T.DOUBLE, a: pos.slice(0, 3) } },
    Rotation: { t: nbt.T.LIST, v: { et: nbt.T.FLOAT, a: [pos[3], pos[4]] } },
    Motion: { t: nbt.T.LIST, v: { et: nbt.T.DOUBLE, a: [0, 0, 0] } },
    playerGameType: I(3), OnGround: B(0), Health: F(20), foodLevel: I(20),
    abilities: { t: nbt.T.COMPOUND, v: { walkSpeed: F(0.1), flySpeed: F(0.05), flying: B(1), mayfly: B(1), invulnerable: B(1), instabuild: B(0), mayBuild: B(0) } },
    Inventory: { t: nbt.T.LIST, v: { et: nbt.T.COMPOUND, a: [] } }, EnderItems: { t: nbt.T.LIST, v: { et: nbt.T.COMPOUND, a: [] } },
    seenCredits: B(1),
  } };
  d.spawn = { t: nbt.T.COMPOUND, v: { pos: { t: nbt.T.INTS, v: pos.slice(0, 3).map(Math.floor) }, pitch: F(0), yaw: F(0), dimension: { t: nbt.T.STRING, v: dim } } };
  fs.writeFileSync(dst, zlib.gzipSync(nbt.write(root)));
}

// ---------------------------------------------------------------- Flashback camera path (centripetal Catmull-Rom with time-adjusted knots)
const lerp = (a, b, t) => a + (b - a) * t;
const wrap = (a) => { a %= 360; if (a >= 180) a -= 360; if (a < -180) a += 360; return a; };
function catmull(p, times, amount, dist) {
  const [t0, t1, t2, t3] = times;
  const time1 = t1 - t0, time2 = t2 - t0, time3 = t3 - t0;
  const tj = [dist(p[0], p[1]), dist(p[1], p[2]), dist(p[2], p[3])];
  const avg = (tj[0] + tj[1] + tj[2]) / 3 || 1, rel = time3 / 3 / avg;
  const spans = [time1, time2 - time1, time3 - time2];
  const dt = tj.map((v, i) => { const s = spans[i] || 1; const f = Math.min(2.5, Math.max(0.4, (v * rel) / s)); return (v * rel) / f || s; });
  const k0 = 0, k1 = dt[0], k2 = k1 + dt[1], k3 = k2 + dt[2];
  const t = k1 + (k2 - k1) * amount;
  const q = (ta, tb) => (tb - ta === 0 ? 0.5 : (t - ta) / (tb - ta));
  return (i) => {
    const a1 = lerp(p[0][i], p[1][i], q(k0, k1)), a2 = lerp(p[1][i], p[2][i], q(k1, k2)), a3 = lerp(p[2][i], p[3][i], q(k2, k3));
    const b1 = lerp(a1, a2, q(k0, k2)), b2 = lerp(a2, a3, q(k1, k3));
    return lerp(b1, b2, q(k1, k2));
  };
}
export function cameraAt(keys, tick) {
  if (tick <= keys[0].tick) return keys[0];
  const last = keys[keys.length - 1];
  if (tick >= last.tick) return last;
  let i = 0;
  while (keys[i + 1].tick < tick) i++;
  const k0 = keys[Math.max(0, i - 1)], k1 = keys[i], k2 = keys[i + 1], k3 = keys[Math.min(keys.length - 1, i + 2)];
  const amount = (tick - k1.tick) / (k2.tick - k1.tick);
  const times = [k0.tick, k1.tick, k2.tick, k3.tick];
  const pos = [k0, k1, k2, k3].map((k) => [k.x, k.y, k.z]);
  const fp = catmull(pos, times, amount, (a, b) => Math.pow((a[0] - b[0]) ** 2 + (a[1] - b[1]) ** 2 + (a[2] - b[2]) ** 2, 0.25));
  // angles unwrapped against their neighbours first
  const y0 = wrap(k0.yaw), y1 = y0 + wrap(k1.yaw - k0.yaw), y2 = y1 + wrap(k2.yaw - k1.yaw), y3 = y2 + wrap(k3.yaw - k2.yaw);
  const p0 = wrap(k0.pitch), p1 = p0 + wrap(k1.pitch - k0.pitch), p2 = p1 + wrap(k2.pitch - k1.pitch), p3 = p2 + wrap(k3.pitch - k2.pitch);
  const ang = [[y0, p0], [y1, p1], [y2, p2], [y3, p3]];
  const fy = catmull(ang.map((a) => [a[0]]), times, amount, (a, b) => Math.sqrt(Math.abs(wrap(a[0] - b[0]))));
  const fpi = catmull(ang.map((a) => [a[1]]), times, amount, (a, b) => Math.sqrt(Math.abs(wrap(a[0] - b[0]))));
  return { x: fp(0), y: fp(1), z: fp(2), yaw: fy(0), pitch: fpi(0) };
}

/** Takes the shake of the hand out of the look (yaw, pitch, head): a short centred average over 5 ticks. */
function smoothAngles(rows, cols) {
  for (const c of cols) {
    const un = []; let prev = null;
    for (const r of rows) { const v = prev === null ? r[c] : prev + wrap(r[c] - prev); un.push(v); prev = v; }
    const w = [1, 2, 3, 2, 1];
    rows.forEach((r, i) => { let s = 0, n = 0; for (let k = -2; k <= 2; k++) { const j = i + k; if (j >= 0 && j < un.length) { s += un[j] * w[k + 2]; n += w[k + 2]; } } r[c] = r6(s / n); });
  }
}

// ---------------------------------------------------------------- main
const r6 = (v) => Math.round(v * 1e4) / 1e4;
fs.mkdirSync(OUT, { recursive: true });
for (const w of WORLDS) {
  if (ONLY && w.id !== ONLY) continue;
  const zip = path.join(MC, "flashback", "replays", w.replay + ".zip");
  const rd = replayData(zip);
  const editor = JSON.parse(fs.readFileSync(path.join(MC, "flashback", "editor_states", rd.meta.uuid + ".json"), "utf8"));
  const sc = editor.scenes[0];
  const cam = sc.keyframeTracks.find((t) => t.keyframeType === "CAMERA");
  const keysAbs = Object.entries(cam.keyframesByTick).map(([t, k]) => ({ tick: +t, x: k.position[0], y: k.position[1], z: k.position[2], yaw: k.yaw, pitch: k.pitch })).sort((a, b) => a.tick - b.tick);
  const start = sc.exportStartTicks >= 0 ? sc.exportStartTicks : keysAbs[0].tick;
  const end = sc.exportEndTicks >= 0 ? sc.exportEndTicks : rd.meta.total_ticks;
  const pm = rd.moves[rd.pid];

  // the player tick by tick: x, y, z, yaw, pitch, head yaw, sneaking (0/1), vehicle index (-1 none)
  const vehicles = [], vIndex = new Map();
  const player = [];
  for (let t = start; t <= end; t++) {
    const m = at(pm, t, pm[0]);
    const pose = at(rd.data[rd.pid]?.[6], t, [0, 0])[1]; // 0 standing, 3 swimming, 5 crouching
    const ride = at(rd.riding.filter((r) => r[2].includes(rd.pid) || vIndex.has(r[1])), t);
    let v = -1;
    if (ride && ride[2].includes(rd.pid)) {
      const vid = ride[1];
      if (!vIndex.has(vid)) { vIndex.set(vid, vehicles.length); vehicles.push({ id: vid, type: rd.types[vid] ?? -1, track: [] }); }
      v = vIndex.get(vid);
    }
    player.push([r6(m[1]), r6(m[2]), r6(m[3]), r6(m[4]), r6(m[5]), r6(m[6]), pose, v]);
  }
  for (const v of vehicles) for (let t = start; t <= end; t++) { const m = at(rd.moves[v.id], t, rd.moves[v.id]?.[0]); const d = rd.data[v.id] ?? {}; v.track.push(m ? [r6(m[1]), r6(m[2]), r6(m[3]), r6(m[4]), at(d[11], t, [0, 0])[1], at(d[12], t, [0, 0])[1]] : null); }
  smoothAngles(player, [3, 4, 5]);
  const keys = keysAbs.map((k) => ({ ...k, tick: k.tick - start }));

  // chunks: around every camera position (sampled each tick) and the player's path
  const keep = new Set();
  const addAround = (x, z) => { const cx = Math.floor(x / 16), cz = Math.floor(z / 16); for (let dx = -RADIUS; dx <= RADIUS; dx++) for (let dz = -RADIUS; dz <= RADIUS; dz++) if (dx * dx + dz * dz <= RADIUS * RADIUS + 1) keep.add(`${cx + dx},${cz + dz}`); };
  for (let t = 0; t <= end - start; t += 5) { const c = cameraAt(keys, t); addAround(c.x, c.z); }
  for (let i = 0; i < player.length; i += 10) addAround(player[i][0], player[i][2]);

  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "obiscene-w-"));
  const world = path.join(dir, "world");
  const src = path.join(MC, "saves", SAVE);
  const sub = DIM_DIR[rd.dim] ?? "";
  const copied = [];
  const nBlocks = copyChunks(path.join(src, sub, "region"), path.join(world, sub, "region"), keep, copied);
  const nEnt = copyChunks(path.join(src, sub, "entities"), path.join(world, sub, "entities"), keep);
  const c0 = cameraAt(keys, 0);
  levelDat(path.join(src, "level.dat"), path.join(world, "level.dat"), { dim: rd.dim, pos: [c0.x, c0.y, c0.z, c0.yaw, c0.pitch], dayTime: rd.dayTime ?? 6000 });

  const scene = {
    world: w.id, dimension: rd.dim, ticks: end - start, dayTime: rd.dayTime ?? 6000, fov: 100,
    // chunks of the copy within 10 of the first camera spot: the menu waits for them before the flight starts
    startChunks: (() => { const c = cameraAt(keys, 0), cx = Math.floor(c.x / 16), cz = Math.floor(c.z / 16); return copied.filter(([x, z]) => Math.max(Math.abs(x - cx), Math.abs(z - cz)) <= 10).length; })(),
    // the camera every tick on Flashback's smooth path (the game draws a smooth curve through these)
    camera: Array.from({ length: end - start + 1 }, (_, t) => { const c = cameraAt(keys, t); return [r6(c.x), r6(c.y), r6(c.z), r6(c.yaw), r6(c.pitch)]; }),
    keys: keys.map((k) => k.tick),
    player, vehicles: vehicles.map((v) => ({ type: v.type, track: v.track })),
  };
  fs.writeFileSync(path.join(dir, "scene.json"), JSON.stringify(scene));
  const out = path.join(OUT, slug(w.id) + ".zip");
  fs.rmSync(out, { force: true });
  execFileSync(path.join(process.env.SystemRoot || "C:/Windows", "System32", "tar.exe"), ["-a", "-c", "-f", out, "scene.json", "world"], { cwd: dir });
  fs.rmSync(dir, { recursive: true, force: true });
  const vs = vehicles.map((v) => "type " + v.type).join(", ");
  console.log(`${w.id}: ${rd.dim}, ${scene.ticks} ticks, ${keys.length} camera keys, ${nBlocks} chunks, ${nEnt} entity chunks${vs ? ", rides " + vs : ""}, ${(fs.statSync(out).size / 1e6).toFixed(1)} MB`);
}
