// Minimal NBT (Java edition, big endian) read/write. Values: {t:type, v:value}; compounds are plain objects of tagged values.
const END = 0, BYTE = 1, SHORT = 2, INT = 3, LONG = 4, FLOAT = 5, DOUBLE = 6, BYTES = 7, STRING = 8, LIST = 9, COMPOUND = 10, INTS = 11, LONGS = 12;
export const T = { END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTES, STRING, LIST, COMPOUND, INTS, LONGS };

export function read(buf) {
  let o = 0;
  const str = () => { const n = buf.readUInt16BE(o); o += 2; const s = buf.toString("utf8", o, o + n); o += n; return s; };
  const val = (t) => {
    switch (t) {
      case BYTE: return buf.readInt8(o++);
      case SHORT: { const v = buf.readInt16BE(o); o += 2; return v; }
      case INT: { const v = buf.readInt32BE(o); o += 4; return v; }
      case LONG: { const v = buf.readBigInt64BE(o); o += 8; return v; }
      case FLOAT: { const v = buf.readFloatBE(o); o += 4; return v; }
      case DOUBLE: { const v = buf.readDoubleBE(o); o += 8; return v; }
      case BYTES: { const n = buf.readInt32BE(o); o += 4; const v = Buffer.from(buf.subarray(o, o + n)); o += n; return v; }
      case STRING: return str();
      case LIST: { const et = buf[o++]; const n = buf.readInt32BE(o); o += 4; const a = []; for (let i = 0; i < n; i++) a.push(val(et)); return { et, a }; }
      case COMPOUND: { const c = {}; for (;;) { const tt = buf[o++]; if (tt === END) return c; const k = str(); c[k] = { t: tt, v: val(tt) }; } }
      case INTS: { const n = buf.readInt32BE(o); o += 4; const a = []; for (let i = 0; i < n; i++) { a.push(buf.readInt32BE(o)); o += 4; } return a; }
      case LONGS: { const n = buf.readInt32BE(o); o += 4; const a = []; for (let i = 0; i < n; i++) { a.push(buf.readBigInt64BE(o)); o += 8; } return a; }
      default: throw new Error("nbt tag " + t);
    }
  };
  const t = buf[o++]; str();
  return { t, v: val(t) };
}

export function write(root) {
  const parts = [];
  const b = (n, f) => { const x = Buffer.alloc(n); f(x); parts.push(x); };
  const str = (s) => { const x = Buffer.from(s, "utf8"); b(2, (y) => y.writeUInt16BE(x.length)); parts.push(x); };
  const val = (t, v) => {
    switch (t) {
      case BYTE: return b(1, (y) => y.writeInt8(v));
      case SHORT: return b(2, (y) => y.writeInt16BE(v));
      case INT: return b(4, (y) => y.writeInt32BE(v));
      case LONG: return b(8, (y) => y.writeBigInt64BE(BigInt(v)));
      case FLOAT: return b(4, (y) => y.writeFloatBE(v));
      case DOUBLE: return b(8, (y) => y.writeDoubleBE(v));
      case BYTES: b(4, (y) => y.writeInt32BE(v.length)); return parts.push(Buffer.from(v));
      case STRING: return str(v);
      case LIST: b(1, (y) => (y[0] = v.a.length ? v.et : END)); b(4, (y) => y.writeInt32BE(v.a.length)); for (const e of v.a) val(v.et, e); return;
      case COMPOUND: for (const [k, e] of Object.entries(v)) { b(1, (y) => (y[0] = e.t)); str(k); val(e.t, e.v); } return b(1, (y) => (y[0] = END));
      case INTS: b(4, (y) => y.writeInt32BE(v.length)); for (const e of v) b(4, (y) => y.writeInt32BE(e)); return;
      case LONGS: b(4, (y) => y.writeInt32BE(v.length)); for (const e of v) b(8, (y) => y.writeBigInt64BE(e)); return;
    }
  };
  b(1, (y) => (y[0] = root.t)); str(""); val(root.t, root.v);
  return Buffer.concat(parts);
}
