// Draws the pixel items of the OBI menu (puzzle piece, purple sword, slash, magnifier, shield, lever, little figures)
// and writes their models. Run from the repo root: node scripts/make-menu-items.mjs
import fs from "node:fs";
import path from "node:path";
import zlib from "node:zlib";

const res = path.join(process.cwd(), "mods/onyx-cosmetics/src/main/resources/assets/obi");
const write = (f, d) => { fs.mkdirSync(path.dirname(path.join(res, f)), { recursive: true }); fs.writeFileSync(path.join(res, f), d); };
const chunk = (t, d) => {
  const b = Buffer.concat([Buffer.from(t), d]), o = Buffer.alloc(b.length + 8);
  o.writeUInt32BE(d.length, 0); b.copy(o, 4); o.writeUInt32BE(zlib.crc32(b), b.length + 4);
  return o;
};
/** at(x, y) gives 0xRRGGBB or null for nothing. */
function png(name, n, at) {
  const raw = Buffer.alloc(n * (n * 4 + 1));
  for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
    const c = at(x, y);
    if (c != null) raw.set([c >> 16 & 255, c >> 8 & 255, c & 255, 255], y * (n * 4 + 1) + 1 + x * 4);
  }
  const h = Buffer.alloc(13);
  h.writeUInt32BE(n, 0); h.writeUInt32BE(n, 4); h[8] = 8; h[9] = 6;
  write(`textures/item/menu/${name}.png`, Buffer.concat([Buffer.from("89504e470d0a1a0a", "hex"), chunk("IHDR", h), chunk("IDAT", zlib.deflateSync(raw)), chunk("IEND", Buffer.alloc(0))]));
}
function item(name, model) {
  write(`models/item/menu/${name}.json`, JSON.stringify(model));
  write(`items/menu/${name}.json`, JSON.stringify({ model: { type: "minecraft:model", model: `obi:item/menu/${name}` } }));
}
const flat = (name) => item(name, { parent: "minecraft:item/generated", textures: { layer0: `obi:item/menu/${name}` } });
const box = (x, y, a, b, c, d) => x >= a && x <= c && y >= b && y <= d;

// puzzle piece: knobs above and right, holes left and below
const solid = (x, y) => {
  if (box(x, y, 5, 0, 6, 0) || box(x, y, 4, 1, 7, 2) || box(x, y, 5, 3, 6, 3)) return true;
  if (box(x, y, 12, 9, 12, 10) || box(x, y, 13, 8, 14, 11) || box(x, y, 15, 9, 15, 10)) return true;
  if (box(x, y, 0, 8, 1, 11) || box(x, y, 2, 9, 2, 10) || box(x, y, 4, 14, 7, 15) || box(x, y, 5, 13, 6, 13)) return false;
  return box(x, y, 0, 4, 11, 15);
};
png("puzzle", 16, (x, y) => {
  if (!solid(x, y)) return null;
  if (!solid(x, y + 1) || !solid(x + 1, y)) return 0x1c7a3f;
  if (!solid(x, y - 1) || !solid(x - 1, y)) return 0xa8f7b4;
  return (x + y) % 5 === 0 ? 0x4fd873 : 0x43c767;
});
flat("puzzle");

// purple sword from bottom left to top right
png("sword", 16, (x, y) => {
  const u = x + 15 - y, v = x - (15 - y), w = Math.abs(v);
  if (u <= 3 && w <= 1) return u === 0 ? 0x7a4a10 : 0xffc93c; // pommel
  if (u >= 4 && u <= 7 && w <= 1) return w === 0 ? 0x8a5a2c : 0x4a2c14; // grip
  if (u >= 8 && u <= 10 && w <= 5) return w >= 4 ? 0xb87a14 : u === 10 ? 0xffe27a : 0xf2b02c; // guard
  if (u < 11 || w > 2 || u > 30) return null;
  if (w === 2 || u >= 29) return 0x5a149c;
  return v === 0 ? 0xc45cff : v < 0 ? 0xf7ccff : 0x9a34ea;
});
flat("sword");

// the trail of a blade: two streaks that begin at its tip and thin out behind it
png("slash", 32, (x, y) => {
  const dx = x + 0.5 - 10, dy = 22 - y - 0.5, r = Math.hypot(dx, dy), deg = Math.atan2(dy, dx) * 180 / Math.PI;
  const streak = (out, thick, from, to) => {
    const t = (deg - from) / (to - from);
    return t >= 0 && t <= 1 && r <= out && r >= out - Math.max(0.8, thick * (1 - t));
  };
  if (streak(22, 6, 40, 122)) return r > 20 ? 0xffffff : 0xb8f0ff;
  return streak(13, 3.5, 52, 115) ? 0xb8f0ff : null;
});
flat("slash");

// magnifier: a ring you can look through
png("lens", 16, (x, y) => {
  const r = Math.hypot(x + 0.5 - 6.5, y + 0.5 - 6.5);
  if (r <= 6.4 && r > 4.6) return x + y < 11 ? 0xffe9a0 : 0xf0ae2c;
  if (r <= 4.6) return (x === 4 && y === 5) || (x === 5 && y === 4) || (x === 4 && y === 4) ? 0xffffff : null;
  const v = x - y, u = x + y;
  if (u >= 21 && Math.abs(v) <= 1) return v > 0 ? 0xb07038 : v < 0 ? 0x5c3414 : 0x8a5426;
  return null;
});
flat("lens");

// shield: a coat of arms with a golden rim, halves in two purples
const crest = (x, y) => y >= 1 && y <= 15 && Math.abs(x - 7.5) < (y < 2 ? 6 : y < 8 ? 7 : [7, 6, 6, 5, 4, 3, 2, 1][y - 8]);
png("shield", 16, (x, y) => {
  if (!crest(x, y)) return null;
  if (!crest(x - 1, y) || !crest(x + 1, y) || !crest(x, y - 1) || !crest(x, y + 1)) return x + y < 14 ? 0xffe27a : 0xe09a20;
  return x < 8 ? 0xb06bff : 0x7a34e0;
});
flat("shield");

// lever: a stone foot, a wooden stick and a red end
const noise = (x, y, c) => {
  const k = [0.82, 1, 0.92, 1.08][(x * 7 + y * 13 + (x * y) % 5) % 4];
  return [16, 8, 0].reduce((o, s) => o | Math.min(255, Math.round((c >> s & 255) * k)) << s, 0);
};
png("lever", 16, (x, y) => noise(x, y, y < 8 ? 0x9a9aa2 : x < 8 ? 0xa8713a : 0xff3b46));
const faces = (uv) => Object.fromEntries(["north", "south", "east", "west", "up", "down"].map((f) => [f, { uv: uv[f] ?? uv.all, texture: "#t" }]));
const tilt = { origin: [8, 2, 8], axis: "z", angle: 45 };
item("lever", { textures: { t: "obi:item/menu/lever", particle: "obi:item/menu/lever" }, elements: [
  { from: [2, 0, 4], to: [14, 4, 12], faces: faces({ all: [0, 0, 12, 4], up: [0, 0, 12, 8], down: [0, 0, 12, 8], east: [0, 0, 8, 4], west: [0, 0, 8, 4] }) },
  { from: [6.75, 2, 6.75], to: [9.25, 13, 9.25], rotation: tilt, faces: faces({ all: [0, 8, 3, 16], up: [0, 8, 3, 11], down: [0, 8, 3, 11] }) },
  { from: [6, 13, 6], to: [10, 17, 10], rotation: tilt, faces: faces({ all: [8, 8, 12, 12] }) },
] });

// little players, 32 x 32: face 0,0 / hair 8,0 / side 16,0 / shirt 0,8 / arm 8,8 / trousers 12,8
const person = (name, hair, shirt, legs, eyes) => png(name, 32, (x, y) => {
  const skin = 0xd9a07a;
  if (y < 8) {
    if (x < 8) return y < 2 || (y === 2 && (x === 0 || x === 7)) ? noise(x, y, hair) : y === 4 && (x === 1 || x === 6) ? 0xffffff : y === 4 && (x === 2 || x === 5) ? eyes : y === 6 && x > 2 && x < 5 ? 0x9c5a44 : skin;
    if (x < 16) return noise(x, y, hair);
    return x < 24 ? (y < 4 || x > 20 ? noise(x, y, hair) : skin) : null;
  }
  if (y >= 20) return null;
  if (x < 8) return noise(x, y, shirt);
  if (x < 12) return y < 13 ? noise(x, y, shirt) : skin;
  if (x < 16) return y > 17 ? 0x3a3a44 : noise(x, y, legs);
  return null;
});
person("player_a", 0x5a3820, 0x9a4dff, 0x3b3f8f, 0x4a2a9a);
person("player_b", 0xf0c04a, 0x21c4b4, 0x4a4a58, 0x1d6a4a);
const px = (x, y, w, h) => [x / 2, y / 2, (x + w) / 2, (y + h) / 2];
function figure(name, texture, back) {
  const face = px(0, 0, 8, 8), hair = px(8, 0, 8, 8), side = px(16, 0, 8, 8);
  const arm = { all: px(8, 8, 4, 12), up: px(8, 8, 4, 4), down: px(8, 16, 4, 4) }, leg = { all: px(12, 8, 4, 12), up: px(12, 8, 4, 4), down: px(12, 8, 4, 4) };
  item(name, { textures: { t: `obi:item/menu/${texture}`, particle: `obi:item/menu/${texture}` }, elements: [
    { from: [6, 12, 6], to: [10, 16, 10], faces: faces({ all: hair, north: back ? hair : face, south: back ? face : hair, east: side, west: [side[2], side[1], side[0], side[3]] }) },
    { from: [6, 6, 7], to: [10, 12, 9], faces: faces({ all: px(0, 8, 8, 12), east: px(0, 8, 4, 12), west: px(0, 8, 4, 12), up: px(0, 8, 8, 4), down: px(0, 8, 8, 4) }) },
    { from: [4, 6, 7], to: [6, 12, 9], faces: faces(arm) },
    { from: [10, 6, 7], to: [12, 12, 9], faces: faces(arm) },
    { from: [6, 0, 7], to: [7.95, 6, 9], faces: faces(leg) },
    { from: [8.05, 0, 7], to: [10, 6, 9], faces: faces(leg) },
  ] });
}
figure("player_a", "player_a", false);
figure("player_b", "player_b", false);
figure("player_back", "player_a", true);
console.log("menu items ok");
