// The 3D figure: a player skin and whatever it wears, with plain WebGL. The models come from the mod
// (mods/onyx-cosmetics WebExportTest), so the website shows exactly what the game shows.
// Model space is Minecraft's: blocks, y down, face to -z, neck at 0, feet at y = 1.5.

const VS = `#version 300 es
in vec4 p0, p1, c0, c1;
uniform float blend;
uniform mat4 view, proj;
uniform mat3 headRot;
out vec4 col;
out vec3 at;
void main() {
  vec3 a = p0.xyz / 2048., b = p1.xyz / 2048.;
  float k = distance(a, b) > .4 ? step(.5, blend) : blend; // what starts again somewhere else does not fly there
  vec3 p = mix(a, b, k);
  if (p0.w > .5) p = headRot * p;
  vec4 v = view * vec4(p.x, -p.y, -p.z, 1.);
  at = v.xyz;
  col = mix(c0, c1, k);
  gl_Position = proj * v;
}`;
const FS = `#version 300 es
precision highp float;
in vec4 col;
in vec3 at;
uniform bool glass;
uniform bool portrait;
uniform float fade;
out vec4 o;
void main() {
  if (fade < 1. && fract(sin(dot(floor(gl_FragCoord.xy), vec2(12.9898, 78.233))) * 43758.5453) > fade) discard;
  float a = col.a;
  if (glass) { o = vec4(col.rgb * a, a); return; }
  vec3 n = normalize(cross(dFdx(at), dFdy(at)));
  if (n.z < 0.) n = -n;
  float li = a < .998 ? 1. : min(1., .56 + .5 * max(0., dot(n, vec3(-.35, .75, .55))) + .12 * n.z);
  vec3 rgb = col.rgb * li;
  if (portrait && a >= .998) {
    // Warm sky light, soft lilac bounce and a cool edge on the shadow side.
    float key = max(0., dot(n, normalize(vec3(-.5, .82, .64))));
    float rim = pow(1. - abs(n.z), 2.);
    rgb = col.rgb * (vec3(.69, .68, .78) + key * vec3(.49, .46, .39))
        + rim * vec3(.12, .09, .24);
  }
  o = vec4(rgb, 1.);
}`;

const ROOT = new URL("../", import.meta.url);
export const file = (key) => key.toLowerCase().replace("/", "-");

async function load(key) {
  const r = await fetch(new URL(`models/${file(key)}.bin`, ROOT));
  if (!r.ok) throw new Error(key);
  const b = await new Response(r.body.pipeThrough(new DecompressionStream("gzip"))).arrayBuffer(), d = new DataView(b);
  const quads = d.getUint32(0, true), solid = d.getUint32(4, true), frames = d.getUint8(8), colors = d.getUint8(9), mode = d.getUint8(10), dt = d.getFloat32(12, true);
  const head = new Uint8Array(b, 16, quads), rgba = new Uint8Array(b, 16 + quads, colors * quads * 4);
  const s = new Int16Array(b.slice(16 + quads + colors * quads * 4));
  const pos = new Int16Array(frames * quads * 16), col = new Uint8Array(colors * quads * 16);
  for (let f = 0; f < frames; f++) for (let q = 0; q < quads; q++) for (let c = 0; c < 4; c++) {
    const i = (f * quads + q) * 16 + c * 4, j = (f * quads + q) * 12 + c * 3;
    for (let x = 0; x < 3; x++) pos[i + x] = s[j + x] + (f ? pos[i + x - quads * 16] : 0);
    pos[i + 3] = head[q];
  }
  for (let f = 0; f < colors; f++) for (let q = 0; q < quads; q++) for (let c = 0; c < 4; c++) col.set(rgba.subarray((f * quads + q) * 4, (f * quads + q) * 4 + 4), ((f * quads + q) * 4 + c) * 4);
  return { quads, solid, frames, colors, loop: key.startsWith("AURA/"), dt, pos, col, mode };
}

/** A skin picture (64 x 64 or 64 x 32) as little coloured squares. */
function skinModel(img) {
  const { data, width: W, height: H } = img, old = H < 64, pos = [], col = [];
  const slim = !old && data[(20 * W + 54) * 4 + 3] === 0, aw = slim ? 3 : 4;
  const box = (u, v, x0, y0, z0, w, h, d, grow, head) => {
    const face = (tu, tv, fw, fh, put) => {
      for (let j = 0; j < fh; j++) for (let i = 0; i < fw; i++) {
        const o = ((tv + j) * W + tu + i) * 4;
        if (data[o + 3] < 20) continue;
        for (const [a, b] of [[0, 0], [1, 0], [1, 1], [0, 1]]) {
          const p = put(i + a, j + b);
          [w, h, d].forEach((size, k) => {
            const lo = [x0, y0, z0][k], t = (p[k] - lo) / size;
            pos.push(Math.round((lo - grow + t * (size + 2 * grow)) * 128));
          });
          pos.push(head ? 1 : 0);
          col.push(data[o], data[o + 1], data[o + 2], 255);
        }
      }
    };
    const x1 = x0 + w, y1 = y0 + h, z1 = z0 + d;
    face(u + d, v, w, d, (i, j) => [x0 + i, y0, z1 - j]);
    face(u + d + w, v, w, d, (i, j) => [x0 + i, y1, z1 - j]);
    face(u, v + d, d, h, (i, j) => [x0, y0 + j, z1 - i]);
    face(u + d, v + d, w, h, (i, j) => [x0 + i, y0 + j, z0]);
    face(u + d + w, v + d, d, h, (i, j) => [x1, y0 + j, z0 + i]);
    face(u + 2 * d + w, v + d, w, h, (i, j) => [x1 - i, y0 + j, z1]);
  };
  box(0, 0, -4, -8, -4, 8, 8, 8, 0, 1);
  box(32, 0, -4, -8, -4, 8, 8, 8, 0.5, 1);
  box(16, 16, -4, 0, -2, 8, 12, 4, 0);
  box(40, 16, -4 - aw, 0, -2, aw, 12, 4, 0);
  box(0, 16, -4, 12, -2, 4, 12, 4, 0);
  if (old) {
    box(40, 16, 4, 0, -2, 4, 12, 4, 0);
    box(0, 16, 0, 12, -2, 4, 12, 4, 0);
  } else {
    box(32, 48, 4, 0, -2, aw, 12, 4, 0);
    box(16, 48, 0, 12, -2, 4, 12, 4, 0);
    box(16, 32, -4, 0, -2, 8, 12, 4, 0.25);
    box(40, 32, -4 - aw, 0, -2, aw, 12, 4, 0.25);
    box(48, 48, 4, 0, -2, aw, 12, 4, 0.25);
    box(0, 32, -4, 12, -2, 4, 12, 4, 0.25);
    box(0, 48, 0, 12, -2, 4, 12, 4, 0.25);
  }
  const quads = pos.length / 16;
  return { quads, solid: quads, frames: 1, colors: 1, dt: 1, pos: new Int16Array(pos), col: new Uint8Array(col) };
}

/** OBI's own skin: dark hoodie with the ring, so no skin of anybody else is needed. */
function ownSkin(portrait) {
  const c = new OffscreenCanvas(64, 64), g = c.getContext("2d");
  const r = (x, y, w, h, f) => { g.fillStyle = f; g.fillRect(x, y, w, h); };
  const SKIN = "#d9a983", HAIR = "#2a2038", HOOD = "#201a2c", LINE = "#8f6bff", PANTS = "#2d3350", SHOE = "#e7e2f4";
  r(0, 0, 32, 16, HAIR); // head
  r(16, 0, 8, 8, SKIN);
  r(8, 10, 8, 6, SKIN);
  r(8, 10, 8, 1, "#3a2f4c"); r(8, 11, 2, 1, HAIR); r(12, 11, 1, 1, HAIR); r(15, 11, 1, 2, HAIR);
  r(3, 11, 2, 5, SKIN); r(5, 12, 3, 4, SKIN); r(16, 12, 3, 4, SKIN);
  r(9, 12, 1, 2, "#fff"); r(14, 12, 1, 2, "#fff"); r(10, 12, 1, 2, "#6b3df0"); r(13, 12, 1, 2, "#6b3df0");
  r(11, 13, 2, 1, "#cf9c76"); r(10, 15, 4, 1, "#b87c62");
  r(16, 16, 24, 16, HOOD); // body
  r(22, 20, 4, 1, LINE);
  r(22, 23, 4, 4, LINE); r(23, 24, 2, 2, HOOD);
  r(16, 31, 24, 1, "#181422");
  for (const [u, v] of [[40, 16], [32, 48]]) { r(u, v, 16, 16, HOOD); r(u, v + 12, 16, 1, LINE); r(u, v + 13, 16, 3, SKIN); r(u + 8, v, 4, 4, SKIN); }
  for (const [u, v] of [[0, 16], [16, 48]]) { r(u, v, 16, 16, PANTS); r(u + 4, v + 4, 4, 1, "#3c4468"); r(u + 4, v + 8, 4, 1, "#262b45"); r(u, v + 13, 16, 3, SHOE); r(u + 8, v, 4, 4, SHOE); r(u, v + 15, 16, 1, "#b9b2cc"); }
  if (portrait) {
    // Extra hair layer, jacket seams and embroidered details on the house skin.
    r(40, 0, 8, 8, "#3b2c52");
    r(32, 8, 32, 2, "#382947");
    for (const [x, h] of [[40, 2], [41, 1], [43, 1], [44, 2], [47, 2]]) r(x, 10, 1, h, "#30223e");
    r(36, 10, 3, 3, "#30223e"); r(48, 10, 4, 2, "#30223e");
    r(34, 8, 4, 1, "#533969"); r(41, 8, 3, 1, "#533969");
    r(45, 9, 2, 1, "#533969"); r(10, 13, 1, 1, "#412a7a"); r(13, 13, 1, 1, "#412a7a");
    r(10, 15, 4, 1, "#cd936d");
    r(16, 36, 24, 2, "#4a396f"); r(22, 36, 4, 1, SKIN);
    for (const x of [21, 26]) r(x, 37, 1, 3, "#e5dfff");
    r(22, 24, 4, 4, "#ad89ff"); r(23, 25, 2, 2, HOOD);
    r(21, 29, 6, 1, "#41345b"); r(19, 30, 10, 1, "#332a46");
    for (const [u, v] of [[40, 32], [48, 48]]) {
      r(u, v + 4, 16, 2, "#45356b"); r(u, v + 6, 16, 1, LINE);
      r(u, v + 10, 16, 1, "#312747"); r(u, v + 12, 16, 1, "#b19aff");
    }
  }
  const img = g.getImageData(0, 0, 64, 64);
  for (let i = 0; i < 4096; i++) { // a little grain, like every Minecraft picture has
    const n = 0.95 + (((i * 7919) ^ (i >> 3) * 104729) % 97) / 970;
    for (let k = 0; k < 3; k++) img.data[i * 4 + k] = Math.min(255, img.data[i * 4 + k] * n);
  }
  return img;
}

const loaded = new Map();
const model = (key) => {
  if (!loaded.has(key)) loaded.set(key, load(key).catch((e) => { loaded.delete(key); throw e; }));
  return loaded.get(key);
};
const still = matchMedia("(prefers-reduced-motion: reduce)");

export class Stage {
  /** zoom: how many blocks high and wide the picture is. */
  constructor(canvas, { yaw = -24, high = 2.7, wide = 4.1, mid = 0.42, drag = true, portrait = false } = {}) {
    this.portrait = portrait;
    Object.assign(this, { canvas, high, wide, mid, yaw, pitch: 8, goal: null, spin: 0, up: 0, rise: 0, head: [0, 0], look: [0, 0], things: new Map(), dirty: true });
    const gl = (this.gl = canvas.getContext("webgl2", { antialias: true, alpha: true, premultipliedAlpha: true }));
    if (!gl) throw new Error("no WebGL");
    const prog = gl.createProgram();
    for (const [t, s] of [[gl.VERTEX_SHADER, VS], [gl.FRAGMENT_SHADER, FS]]) {
      const h = gl.createShader(t);
      gl.shaderSource(h, s);
      gl.compileShader(h);
      if (!gl.getShaderParameter(h, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(h));
      gl.attachShader(prog, h);
    }
    ["p0", "p1", "c0", "c1"].forEach((n, i) => gl.bindAttribLocation(prog, i, n));
    gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(prog));
    gl.useProgram(prog);
    gl.uniform1i(gl.getUniformLocation(prog, "portrait"), portrait ? 1 : 0);
    this.u = Object.fromEntries(["blend", "view", "proj", "headRot", "glass", "fade"].map((n) => [n, gl.getUniformLocation(prog, n)]));
    const idx = new Uint32Array(16000 * 6);
    for (let q = 0; q < 16000; q++) idx.set([0, 1, 2, 0, 2, 3].map((k) => q * 4 + k), q * 6);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, idx, gl.STATIC_DRAW);
    for (let i = 0; i < 4; i++) gl.enableVertexAttribArray(i);
    this.add("skin", skinModel(ownSkin(portrait)));
    this.ready = Promise.resolve();
    new IntersectionObserver((e) => { this.seen = e.at(-1).isIntersecting; this.wake(); }, { rootMargin: "80px" }).observe(canvas);
    new ResizeObserver(() => { this.dirty = true; this.wake(); }).observe(canvas);
    document.addEventListener("visibilitychange", () => this.wake());
    if (drag) this.dragging();
    addEventListener("pointermove", (e) => {
      if (e.pointerType !== "mouse" || still.matches) return;
      const r = canvas.getBoundingClientRect(), cl = (v) => Math.max(-1, Math.min(1, v));
      this.look = [cl((e.clientX - r.left - r.width / 2) / 500), cl((e.clientY - r.top - r.height * 0.25) / 400)];
    }, { passive: true });
  }

  add(key, m) {
    const gl = this.gl, p = gl.createBuffer(), c = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, p);
    gl.bufferData(gl.ARRAY_BUFFER, m.pos, gl.STATIC_DRAW);
    gl.bindBuffer(gl.ARRAY_BUFFER, c);
    gl.bufferData(gl.ARRAY_BUFFER, m.col, gl.STATIC_DRAW);
    this.drop(key);
    this.things.set(key, { ...m, pos: null, col: null, p, c });
    this.dirty = true;
    this.wake();
  }

  drop(key) {
    const t = this.things.get(key);
    if (!t) return;
    this.gl.deleteBuffer(t.p);
    this.gl.deleteBuffer(t.c);
    this.things.delete(key);
    this.dirty = true;
    this.wake();
  }

  /** Wears exactly these things ("WINGS/galaxy"). Changes in one go when everything is there. */
  wear(keys) {
    const want = (this.want = new Set(keys));
    return (this.ready = Promise.all([...want].filter((k) => !this.things.has(k)).map((k) => model(k).then((m) => [k, m]))).then((got) => {
      if (this.want !== want) return;
      for (const k of [...this.things.keys()]) if (k !== "skin" && !want.has(k)) this.drop(k);
      for (const [k, m] of got) this.add(k, m);
    }));
  }

  async skin(blob) {
    const bmp = await createImageBitmap(blob);
    if (bmp.width !== 64 || (bmp.height !== 64 && bmp.height !== 32)) throw new Error("size");
    const g = new OffscreenCanvas(64, bmp.height).getContext("2d");
    g.drawImage(bmp, 0, 0);
    this.add("skin", skinModel(g.getImageData(0, 0, 64, bmp.height)));
  }

  /** A jump; spin: once around on the way. */
  hop(spin = false) {
    if (still.matches || this.up > 0) return;
    this.rise = 0.0042;
    if (spin) this.goal = (this.goal ?? this.yaw) + 360;
    this.dirty = true;
    this.wake();
  }

  /** Towards this angle as it is, for scrolling. */
  face(deg) {
    this.spin = 0;
    if (still.matches) this.yaw = deg;
    else this.goal = deg;
    this.dirty = true;
    this.wake();
  }

  /** Turns to an angle the short way. */
  turn(deg) {
    this.spin = 0;
    this.goal = this.yaw + ((((deg - this.yaw) % 360) + 540) % 360) - 180;
    if (still.matches) { this.yaw = this.goal; this.goal = null; }
    this.dirty = true;
    this.wake();
  }

  dragging() {
    const el = this.canvas;
    let last = null, trail = [], far = 0;
    el.style.touchAction = "pan-y";
    el.addEventListener("pointerdown", (e) => {
      if (e.button) return;
      el.setPointerCapture(e.pointerId);
      last = [e.clientX, e.clientY];
      far = 0;
      trail = [[e.timeStamp, e.clientX]];
      this.goal = null;
      this.spin = 0;
    });
    el.addEventListener("pointermove", (e) => {
      if (!last) return;
      far += Math.abs(e.clientX - last[0]) + Math.abs(e.clientY - last[1]);
      this.yaw += (e.clientX - last[0]) * 0.5;
      const to = this.pitch + (e.clientY - last[1]) * 0.25;
      this.pitch += (to - this.pitch) * (to < -12 || to > 38 ? 0.25 : 1);
      last = [e.clientX, e.clientY];
      trail = [...trail.filter((t) => e.timeStamp - t[0] < 90), [e.timeStamp, e.clientX]];
      this.dirty = true;
      this.wake();
    });
    const up = () => {
      if (!last) return;
      last = null;
      if (far < 6) this.hop();
      const a = trail[0], b = trail.at(-1);
      if (!still.matches && b[0] - a[0] > 8) this.spin = ((b[1] - a[1]) / (b[0] - a[0])) * 0.5; // degrees per ms, as fast as the hand was
      this.wake();
    };
    el.addEventListener("pointerup", up);
    el.addEventListener("pointercancel", up);
    el.addEventListener("keydown", (e) => {
      const by = { ArrowLeft: -30, ArrowRight: 30 }[e.key];
      if (!by) return;
      e.preventDefault();
      this.turn((this.goal ?? this.yaw) + by);
    });
  }

  wake() {
    if (this.going || !this.seen || document.hidden) return;
    this.going = true;
    let before = performance.now();
    const step = (now) => {
      const ms = Math.min(50, now - before);
      before = now;
      const busy = this.move(ms);
      if (this.dirty || busy || !still.matches) this.draw(now / 1000);
      this.dirty = false;
      if (this.seen && !document.hidden && (busy || !still.matches)) requestAnimationFrame(step);
      else this.going = false;
    };
    requestAnimationFrame(step);
  }

  move(ms) {
    if (this.goal !== null) {
      this.yaw += (this.goal - this.yaw) * (1 - Math.exp(-ms / 130));
      if (Math.abs(this.goal - this.yaw) < 0.1) { this.yaw = this.goal; this.goal = null; }
    }
    if (this.rise || this.up > 0) {
      this.up += this.rise * ms;
      this.rise -= 0.0000165 * ms;
      if (this.up <= 0) this.up = this.rise = 0;
    }
    this.yaw += this.spin * ms;
    this.spin *= 0.996 ** ms;
    if (Math.abs(this.spin) < 0.002) this.spin = 0;
    for (let i = 0; i < 2; i++) this.head[i] += (this.look[i] - this.head[i]) * (1 - Math.exp(-ms / 140));
    return this.goal !== null || this.spin !== 0 || this.up > 0;
  }

  draw(t) {
    const { gl, canvas: cv, u } = this, dpr = Math.min(2, devicePixelRatio || 1), W = Math.round(cv.clientWidth * dpr), H = Math.round(cv.clientHeight * dpr);
    if (!W || !H) return;
    if (cv.width !== W || cv.height !== H) { cv.width = W; cv.height = H; }
    gl.viewport(0, 0, W, H);
    gl.clearColor(0, 0, 0, 0);
    gl.depthMask(true);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    gl.enable(gl.DEPTH_TEST);
    const tan = Math.tan((14 * Math.PI) / 180), asp = W / H, dist = Math.max(this.high / 2 / tan, this.wide / 2 / (tan * asp)) + 0.6, n = 0.5, f = 60;
    gl.uniformMatrix4fv(u.proj, false, [1 / (tan * asp), 0, 0, 0, 0, 1 / tan, 0, 0, 0, 0, (f + n) / (n - f), -1, 0, 0, (2 * f * n) / (n - f), 0]);
    const idle = this.portrait && !still.matches ? Math.sin(t * 1.65) : 0;
    const y = ((this.yaw + 1.5 * idle) * Math.PI) / 180, p = (this.pitch * Math.PI) / 180, cy = Math.cos(y), sy = Math.sin(y), cp = Math.cos(p), sp = Math.sin(p);
    // up to the middle of the figure, turn, tilt, step back
    const v = [cy, sp * sy, -cp * sy, 0, 0, cp, sp, 0, sy, -sp * cy, cp * cy, 0];
    const center = this.mid + this.up * (this.portrait ? .28 : 1) + .038 * idle;
    gl.uniformMatrix4fv(u.view, false, [...v, 0, cp * center, sp * center - dist, 1]);
    // the head looks at the pointer, as far as a neck turns
    const facing = Math.cos(y) > 0 ? Math.cos(y) : 0, hy = -this.head[0] * 0.7 * facing, hx = this.head[1] * 0.35 * facing;
    const a = Math.cos(hy), b = Math.sin(hy), c = Math.cos(hx), d = Math.sin(hx);
    gl.uniformMatrix3fv(u.headRot, false, [a, 0, -b, b * d, c, a * d, b * c, -d, a * c]);
    const pass = (glass) => {
      gl.uniform1i(u.glass, glass ? 1 : 0);
      for (const m of this.things.values()) {
        const from = glass ? m.solid : 0, count = glass ? m.quads - m.solid : m.solid;
        if (!count) continue;
        let k = 0, fade = 1;
        if (m.frames > 1) {
          const len = (m.frames - 1) * m.dt, s = still.matches ? 0 : t;
          if (m.loop) {
            const w = s % len;
            k = w / m.dt;
            fade = Math.min(1, w / 0.35, (len - w) / 0.35);
          } else k = ((1 - Math.cos((Math.PI * s) / len)) / 2) * (m.frames - 1);
          if (still.matches) fade = 1;
        }
        const f0 = Math.min(m.frames - 1, Math.floor(k)), f1 = Math.min(m.frames - 1, f0 + 1), vb = m.quads * 32, cb = m.quads * 16;
        gl.bindBuffer(gl.ARRAY_BUFFER, m.p);
        gl.vertexAttribPointer(0, 4, gl.SHORT, false, 8, f0 * vb);
        gl.vertexAttribPointer(1, 4, gl.SHORT, false, 8, f1 * vb);
        gl.bindBuffer(gl.ARRAY_BUFFER, m.c);
        gl.vertexAttribPointer(2, 4, gl.UNSIGNED_BYTE, true, 4, m.colors > 1 ? f0 * cb : 0);
        gl.vertexAttribPointer(3, 4, gl.UNSIGNED_BYTE, true, 4, m.colors > 1 ? f1 * cb : 0);
        gl.uniform1f(u.blend, k - f0);
        gl.uniform1f(u.fade, fade);
        gl.drawElements(gl.TRIANGLES, count * 6, gl.UNSIGNED_INT, from * 24);
      }
    };
    gl.disable(gl.BLEND);
    pass(false);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
    gl.depthMask(false);
    pass(true);
  }
}
