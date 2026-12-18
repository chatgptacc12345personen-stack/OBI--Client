// Draws the scene actor of a moment onto a canvas the same way the mod does (ObiScene.java), for the
// Studio preview and the dev check of every world. Kept in step with ObiScene by hand.
export interface SceneStep {
  row: number; frames: number; frameMs: number; loop: boolean; start: number; dur: number;
  from: [number, number]; to: [number, number]; size: [number, number]; shadow: boolean; behind: boolean;
  fadeIn: number; fadeOut: number; fx: string; bobber: [number, number] | null;
}
export interface SceneMeta { cell: number; view: number; anchor: number; film: [number, number]; shadow: [number, number, number]; steps: SceneStep[]; tips: ([number, number] | null)[][]; track?: { fps: number; pts: ([number, number, number, number, number] | null)[] } | null }

/** Same numbers as ObiScene. */
export const UNDERWATER = "rgb(120,170,205)", UNDERWATER_ALPHA = 0.72;
export function flicker(ms: number) {
  const fl = 0.5 + 0.5 * Math.sin(ms / 230) * Math.sin(ms / 517 + 1.3);
  const gb = 232 - Math.round(26 * fl);
  return `rgb(255,${gb},${gb - 22})`;
}

const ease = (x: number) => { x = Math.min(1, Math.max(0, x)); return x < 0.5 ? 2 * x * x : 1 - Math.pow(-2 * x + 2, 2) / 2; };

/** Which step plays at ms, and how far into it (ms); null before the first step. */
export function stepAt(m: SceneMeta, ms: number): [SceneStep, number] | null {
  let cur: SceneStep | null = null;
  for (const s of m.steps) if (ms >= s.start) cur = s;
  if (!cur) return null;
  const into = ms - cur.start;
  return [cur, cur.dur > 0 ? Math.min(into, cur.dur) : into];
}

export function frameOf(s: SceneStep, into: number): number {
  const f = Math.floor(into / s.frameMs);
  return s.loop ? f % s.frames : Math.min(s.frames - 1, f);
}

/** Draws the player of moment ms into x (canvas in film pixels). sheet = sprite sheet, front = foreground. */
export function drawScene(x: CanvasRenderingContext2D, m: SceneMeta, sheet: CanvasImageSource, front: CanvasImageSource | null, ms: number) {
  const tr = m.track;
  if (tr && (ms * tr.fps) / 1000 < tr.pts.length) {
    // the stand-in's path from the recording, frame by frame (as ObiScene.drawTrack)
    const at = (ms * tr.fps) / 1000, i = Math.floor(at), a = tr.pts[i];
    if (!a) return;
    const b = tr.pts[i + 1] ?? a, k = at - i;
    const fx = a[0] + (b[0] - a[0]) * k, fy = a[1] + (b[1] - a[1]) * k, size = a[2] + (b[2] - a[2]) * k;
    let seen = 0;
    while (seen < 5 && i - seen - 1 >= 0 && tr.pts[i - seen - 1]) seen++;
    const cellPx = (size * m.view) / 32, frame = a[4] >= 0 ? a[4] : Math.floor(ms / 180) % 8;
    x.save(); x.globalAlpha = Math.min(1, (seen + k) / 5);
    x.drawImage(sheet, frame * m.cell, a[3] * m.cell, m.cell, m.cell, fx - cellPx / 2, fy - m.anchor * cellPx, cellPx, cellPx);
    x.restore();
    return;
  }
  const at = stepAt(m, ms);
  if (!at) return;
  const [s, into] = at;
  const k = s.dur > 0 ? ease(into / s.dur) : 0;
  const fx = s.from[0] + (s.to[0] - s.from[0]) * k, fy = s.from[1] + (s.to[1] - s.from[1]) * k;
  const size = s.size[0] + (s.size[1] - s.size[0]) * k;
  const cellPx = (size * m.view) / 32;
  const cx = fx - cellPx / 2, cy = fy - m.anchor * cellPx;
  let alpha = 1;
  if (s.fadeIn > 0) alpha = Math.min(alpha, into / s.fadeIn);
  if (s.fadeOut > 0 && s.dur > 0) alpha = Math.min(alpha, (s.dur - into) / s.fadeOut);
  alpha = Math.max(0, Math.min(1, alpha));
  const frame = frameOf(s, into);
  if (s.shadow) {
    const [dx, dy, a] = m.shadow;
    x.save();
    x.globalAlpha = a * alpha;
    x.fillStyle = "#000";
    x.filter = `blur(${Math.max(1, size * 0.03)}px)`;
    x.beginPath();
    x.ellipse(fx + dx * size, fy + dy * size, size * 0.2, size * 0.055, 0, 0, Math.PI * 2);
    x.fill();
    x.restore();
  }
  if (s.fx === "bobber" && s.bobber) {
    const tip = m.tips[s.row]?.[frame];
    if (tip) {
      const tx = cx + tip[0] * cellPx, ty = cy + tip[1] * cellPx;
      const [bx, by] = s.bobber;
      x.save(); x.globalAlpha = 0.75 * alpha; x.strokeStyle = "#e8e8e8"; x.lineWidth = 1;
      x.beginPath(); x.moveTo(tx, ty); x.quadraticCurveTo((tx + bx) / 2, Math.max(ty, by) + 18, bx, by); x.stroke();
      x.fillStyle = "#d33"; x.fillRect(bx - 2, by - 4, 4, 3); x.fillStyle = "#eee"; x.fillRect(bx - 2, by - 1, 4, 2);
      x.restore();
    }
  }
  if (s.fx === "teleport") {
    // purple ender sparks rising around him while he appears
    const life = Math.max(1, s.fadeIn * 1.8);
    if (into <= life) {
      const a = 1 - into / life;
      for (let i = 0; i < 18; i++) {
        const seed = i * 12.9898, ox = Math.sin(seed) * size * 0.32, rise = (into / life + (i % 5) * 0.13) % 1;
        const y = fy - size * (0.1 + 0.9 * rise) + Math.cos(seed * 1.7) * size * 0.05, d = size * 0.035 + (i % 3);
        x.save(); x.globalAlpha = a * (1 - rise * 0.6); x.fillStyle = i % 2 === 0 ? "#c77dff" : "#8a3fd9";
        x.fillRect(fx + ox - d / 2, y - d / 2, d, d); x.restore();
      }
    }
  }
  // colour over him like the mod: lava light breathing (flicker), blue water outside the glass (underwater)
  const tint = s.fx === "flicker" ? flicker(ms) : s.fx === "underwater" ? UNDERWATER : null;
  const a2 = s.fx === "underwater" ? alpha * UNDERWATER_ALPHA : alpha;
  if (tint) {
    const t = document.createElement("canvas"); t.width = m.cell; t.height = m.cell;
    const tx = t.getContext("2d")!;
    tx.drawImage(sheet, frame * m.cell, s.row * m.cell, m.cell, m.cell, 0, 0, m.cell, m.cell);
    tx.globalCompositeOperation = "multiply"; tx.fillStyle = tint; tx.fillRect(0, 0, m.cell, m.cell);
    tx.globalCompositeOperation = "destination-in";
    tx.drawImage(sheet, frame * m.cell, s.row * m.cell, m.cell, m.cell, 0, 0, m.cell, m.cell);
    x.save(); x.globalAlpha = a2; x.drawImage(t, cx, cy, cellPx, cellPx); x.restore();
  } else {
    x.save();
    x.globalAlpha = a2;
    x.drawImage(sheet, frame * m.cell, s.row * m.cell, m.cell, m.cell, cx, cy, cellPx, cellPx);
    x.restore();
  }
  if (s.behind && front) x.drawImage(front, cx, cy, cellPx, cellPx, cx, cy, cellPx, cellPx);
}
