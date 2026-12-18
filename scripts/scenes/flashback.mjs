// Reads a Flashback replay segment (c0.flashback): action registry, then entries (varint id, int size, payload).
// Only what the OBI scenes need: per tick, every entity's position and rotation (move_entities) and the local player.
export class Buf {
  constructor(b) { this.b = b; this.o = 0; }
  u8() { return this.b[this.o++]; }
  int() { const v = this.b.readInt32BE(this.o); this.o += 4; return v; }
  long() { const v = this.b.readBigInt64BE(this.o); this.o += 8; return v; }
  dbl() { const v = this.b.readDoubleBE(this.o); this.o += 8; return v; }
  flt() { const v = this.b.readFloatBE(this.o); this.o += 4; return v; }
  vint() { let v = 0, s = 0, c; do { c = this.u8(); v |= (c & 0x7f) << s; s += 7; } while (c & 0x80); return v; }
  str() { const n = this.vint(); const s = this.b.toString("utf8", this.o, this.o + n); this.o += n; return s; }
  bool() { return this.u8() !== 0; }
  slice(n) { const s = this.b.subarray(this.o, this.o + n); this.o += n; return s; }
}

/** Calls fn(name, payloadBuf, tick, inSnapshot) for every action. */
export function readSegment(buf, fn) {
  const r = new Buf(buf);
  if (r.int() !== (0xd780e884 | 0)) throw new Error("not a flashback segment");
  const names = Array.from({ length: r.vint() }, () => r.str());
  const snap = r.int(), snapEnd = r.o + snap;
  let tick = 0;
  const entry = (inSnap) => { const id = r.vint(), n = r.int(); const p = new Buf(r.slice(n)); const name = names[id]; if (name.endsWith("next_tick")) tick++; else fn(name, p, tick, inSnap); };
  while (r.o < snapEnd) entry(true);
  tick = 0;
  while (r.o < buf.length) entry(false);
  return { names, ticks: tick };
}

export function moveEntities(p) {
  const out = [];
  for (let d = p.vint(); d > 0; d--) {
    const dim = p.str();
    for (let n = p.vint(); n > 0; n--) out.push({ dim, id: p.vint(), x: p.dbl(), y: p.dbl(), z: p.dbl(), yaw: p.flt(), pitch: p.flt(), head: p.flt(), ground: p.bool() });
  }
  return out;
}

export function createLocalPlayer(p) {
  const uuid = p.slice(16).toString("hex");
  return { uuid, x: p.dbl(), y: p.dbl(), z: p.dbl(), pitch: p.flt(), yaw: p.flt(), head: p.flt() };
}
