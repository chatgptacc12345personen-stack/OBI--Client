// Dev-only page (actor-lab.html): renders a world's scene actor and draws moments of it over the still,
// so every world can be checked without starting the game.
import { makeSceneActor } from "./worldActor";
import { drawScene, type SceneMeta } from "./sceneComposite";

const load = (src: string) => new Promise<HTMLImageElement>((ok, bad) => { const i = new Image(); i.onload = () => ok(i); i.onerror = bad; i.src = src; });
const url = (b: Uint8Array) => URL.createObjectURL(new Blob([b as BlobPart], { type: "image/png" }));

let meta: SceneMeta | null = null, sheet: HTMLImageElement | null = null, front: HTMLImageElement | null = null, still: HTMLImageElement | null = null;
let rawSheet: Uint8Array | null = null, rawFront: Uint8Array | null = null;

(window as unknown as Record<string, unknown>).lab = {
  async render(world: string, skin: string, stillUrl: string, restMs: number) {
    const a = await makeSceneActor(world, skin, null, stillUrl, restMs);
    if (!a) throw new Error("no scene for " + world);
    meta = a.meta as unknown as SceneMeta; rawSheet = a.png; rawFront = a.front;
    sheet = await load(url(a.png)); front = a.front ? await load(url(a.front)) : null; still = await load(stillUrl);
    return { meta: a.meta, end: (meta.steps.at(-1)?.start ?? 0) };
  },
  async preview(ms: number, bg?: string) {
    const c = document.getElementById("out") as HTMLCanvasElement, x = c.getContext("2d")!;
    x.drawImage(bg ? await load(bg) : still!, 0, 0, 1280, 720);
    drawScene(x, meta!, sheet!, front, ms);
    return c.toDataURL("image/jpeg", 0.85);
  },
  files() {
    const b64 = (u: Uint8Array | null) => { if (!u) return null; let s = ""; for (let i = 0; i < u.length; i++) s += String.fromCharCode(u[i]); return btoa(s); };
    return { sheet: b64(rawSheet), front: b64(rawFront), meta };
  },
};
