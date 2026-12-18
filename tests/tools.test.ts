import { describe, expect, it } from "vitest";
import { readFileSync } from "node:fs";
import { join } from "node:path";
import { ALL_MODELS, defaultTool, MODELS, normalizeTool, readToolRequest, applyToolRequest, slotOfItem, slotOfModel, SLOTS, toolThemeLook, applyToolLook } from "../apps/launcher/src/studio/toolSpec";
import type { Slot } from "../apps/launcher/src/studio/toolSpec";
import { assemble } from "../apps/launcher/src/studio/toolModel";
import { gameMesh, gameTriangles } from "../apps/launcher/src/studio/toolExport";
import { _test, apply, handFrame, itemToView, uprightToView } from "../apps/launcher/src/studio/firstPerson";
import { forAi, fresh, merge, summary } from "../apps/launcher/src/studio/design";

const finite = (a: number[]) => a.every((n) => Number.isFinite(n));

describe("tool specs", () => {
  it("has several base models per slot and maps items to slots", () => {
    for (const s of SLOTS) expect(MODELS[s].length).toBeGreaterThanOrEqual(s === "shovel" ? 2 : 3);
    expect(ALL_MODELS.length).toBe(24);
    expect(slotOfModel("karambit")).toBe("blade");
    expect(slotOfItem("netherite_pickaxe")).toBe("pickaxe");
    expect(slotOfItem("mace")).toBe("mace");
    expect(slotOfItem("bow")).toBe("bow");
  });

  it("normalizes junk to a safe spec", () => {
    const s = normalizeTool({ slot: "axe", model: "karambit", finish: "lava", colors: { main: "red", glove: "nope" }, name: "x".repeat(99) });
    expect(s.slot).toBe("axe");
    expect(MODELS.axe).toContain(s.model);
    expect(s.finish).toBe("solid");
    expect(s.colors).toEqual({ main: "red" });
    expect(s.name.length).toBe(40);
  });

  it("reads German and English requests without the AI", () => {
    const r = readToolRequest("lila zu türkis fade karambit, rückwärts gehalten, pulsierend");
    expect(r.model).toBe("karambit");
    expect(r.finish).toBe("fade");
    expect(r.pose).toBe("flipped");
    expect(r.idle).toBe("pulse");
    expect(r.colors?.main).toBe("purple");
    const e = readToolRequest("chrome katana with a black handle, no hand");
    expect(e.model).toBe("katana");
    expect(e.shine).toBe("mirror");
    expect(e.hand).toBe("off");
    expect(e.colors?.handle).toBe("black");
  });

  it("reads the new options: edge, wear, detail, swing and inspect", () => {
    const base = defaultTool("blade", "karambit");
    const a = applyToolRequest(base, readToolRequest("gezahnte klinge mit kampfspuren und runen, mit dem finger drehen", base));
    expect([a.edge, a.wear, a.detail, a.inspect]).toEqual(["serrated", "battle", "runes", "fingerspin"]);
    const b = applyToolRequest(base, readToolRequest("serrated, engraved, slash swing, toss inspect, scratches", base));
    expect([b.edge, b.detail, b.swing, b.inspect, b.wear]).toEqual(["serrated", "engraved", "slash", "flip", "used"]);
    expect(readToolRequest("spitzhacken mit stabilem griff", defaultTool("pickaxe")).swing).toBeUndefined();
    const n = normalizeTool({ ...base, edge: "laser", swing: "dance" }, base);
    expect([n.edge, n.swing, n.inspect]).toEqual(["plain", "auto", "auto"]);
  });

  it("switches model by words and keeps the paint", () => {
    const red = applyToolRequest(defaultTool(), readToolRequest("rot"));
    const axe = applyToolRequest(red, readToolRequest("als tomahawk"));
    expect(axe.slot).toBe("axe");
    expect(axe.model).toBe("tomahawk");
    expect(axe.colors.main).toBe("red");
  });

  it("themes give a full look", () => {
    const look = toolThemeLook("feuer messer");
    expect(look).not.toBeNull();
    const s = applyToolLook(defaultTool(), look!);
    expect(Object.keys(s.colors).length).toBeGreaterThan(0);
  });
});

describe("tool meshes", () => {
  for (const slot of SLOTS)
    for (const model of MODELS[slot] as readonly string[])
      it(`${slot}/${model} builds a clean mesh with hand under budget`, () => {
        const spec = defaultTool(slot as Slot, model as never);
        const a = assemble(spec);
        expect(a.tool.length).toBeGreaterThan(0);
        expect(a.hand.length).toBeGreaterThan(0);
        for (const p of [...a.tool, ...a.hand]) {
          expect(finite(p.pos) && finite(p.nrm) && finite(p.uv)).toBe(true);
          expect(p.pos.length % 3).toBe(0);
          expect(p.idx.every((i) => i >= 0 && i < p.pos.length / 3)).toBe(true);
        }
        const g = gameMesh(spec);
        expect(g.v).toBe(2);
        expect(g.hand).toBeDefined();
        expect(gameTriangles(g)).toBeLessThan(40000);
        // the item stays roughly inside the vanilla item box
        for (let i = 0; i < g.pos.length; i++) expect(Math.abs(g.pos[i])).toBeLessThan(3);
      });

  it("bows ship three pull stages, and 'no hand' drops the hand", () => {
    const g = gameMesh(defaultTool("bow"));
    expect(g.pulls?.length).toBe(3);
    const off = gameMesh({ ...defaultTool("blade"), hand: "off" });
    expect(off.hand).toBeUndefined();
  });

  it("the hand is the normal Minecraft arm with skin uvs, wide and slim", () => {
    const g = gameMesh(defaultTool("blade", "karambit"));
    expect(g.handSkin).toBe(true);
    expect(g.hand!.idx.length / 3).toBe(20); // two box segments (16 side + 4 cap triangles)
    expect(g.handSlim).toBeDefined();
    // uvs stay inside the right arm area of a 64×64 skin (x 40..56, y 16..32)
    for (const m of [g.hand!, g.handSlim!]) for (let i = 0; i < m.uv.length; i += 2) {
      expect(m.uv[i] * 64).toBeGreaterThanOrEqual(40 - 1e-6); expect(m.uv[i] * 64).toBeLessThanOrEqual(56 + 1e-6);
      expect(m.uv[i + 1] * 64).toBeGreaterThanOrEqual(16 - 1e-6); expect(m.uv[i + 1] * 64).toBeLessThanOrEqual(32 + 1e-6);
    }
    // old glove values still mean "hand on"
    expect(gameMesh({ ...defaultTool("pickaxe"), hand: "armored" }).handSkin).toBe(true);
  });
});

describe("realistic details", () => {
  it("serrations and the fuller change the blade, the karambit spins around its ring", () => {
    const knife = defaultTool("blade", "knife");
    const plain = assemble(knife), serr = assemble({ ...knife, edge: "serrated" });
    const xs = (a: typeof plain) => a.tool.filter((p) => p.part === "blade").flatMap((p) => p.pos.filter((_, i) => i % 3 === 0));
    expect(Math.max(...xs(serr))).toBeLessThanOrEqual(Math.max(...xs(plain)) + 1e-9);
    expect(JSON.stringify(xs(serr))).not.toBe(JSON.stringify(xs(plain)));
    const k = gameMesh(defaultTool("blade", "karambit"));
    expect(k.spin!.at.every((n) => Number.isFinite(n))).toBe(true);
    expect(Math.hypot(...k.spin!.axis)).toBeCloseTo(1, 3);
    // the ring pivot is not the fist: the knife turns around the finger, not around the palm
    const kn = gameMesh(knife);
    expect(kn.spin).toBeTruthy();
    const ka = assemble(defaultTool("blade", "karambit"));
    expect(Math.hypot(ka.spin.at[0] - ka.grip[0], ka.spin.at[1] - ka.grip[1], ka.spin.at[2] - ka.grip[2])).toBeGreaterThan(0.02);
  });
});

describe("first-person math", () => {
  it("pick points and axe blades face forward, away from the player", () => {
    // the head piece that sticks out furthest from the handle must lie deeper in the view than the
    // opposite end (pick point vs chisel, blade vs poll), not point back at the camera
    for (const model of ["classic", "warpick", "bearded", "tomahawk"]) {
      const slot = slotOfModel(model) as Slot;
      const spec = { ...defaultTool(slot), model, pose: "normal" } as ReturnType<typeof defaultTool>;
      const a = assemble(spec);
      const v = a.tool.find((p) => p.part === "blade")!.pos;
      let far = 0, near = 0, farZ = 0, nearZ = 0;
      const m = uprightToView(slot, a.grip, model);
      for (let i = 0; i < v.length; i += 3) {
        const dx = v[i] - a.grip[0];
        const z = apply(m, [v[i], v[i + 1], v[i + 2]])[2];
        if (dx > far) { far = dx; farZ = z; }
        if (dx < near) { near = dx; nearZ = z; }
      }
      const [workZ, backZ] = Math.abs(far) > Math.abs(near) ? [farZ, nearZ] : [nearZ, farZ];
      expect(workZ, model).toBeLessThan(backZ);
    }
  });
  it("matrix helpers invert cleanly", () => {
    const m = _test.mul(_test.T(0.3, -0.2, 0.5), _test.mul(_test.R(0, 10), _test.R(1, -90)));
    const back = _test.mul(_test.invert(m), m);
    for (let i = 0; i < 16; i++) expect(back[i]).toBeCloseTo(i % 5 === 0 ? 1 : 0, 6);
  });

  it("handheld item sits in the lower right in front of the camera", () => {
    const p = apply(itemToView("blade"), [0.5, 0.5, 0.5]);
    expect(p[0]).toBeGreaterThan(0);
    expect(p[1]).toBeLessThan(0);
    expect(p[2]).toBeLessThan(0);
  });

  it("hand frame is orthonormal", () => {
    for (const slot of SLOTS) {
      const f = handFrame(slot, [0, 0, 0], MODELS[slot][0]);
      const vs = [f.arm, f.up, f.back];
      for (const v of vs) expect(Math.hypot(...v)).toBeCloseTo(1, 4);
    }
  });
});

describe("tools in the design flow", () => {
  it("sends the trained field order to the AI", () => {
    const keys = ["model", "size", "finish", "shine", "handle", "glow", "pose", "idle", "hand", "skin", "edge", "wear", "detail", "swing", "inspect", "swingKeys", "inspectKeys", "colors", "name", "free"];
    expect(Object.keys(forAi(fresh("tool")))).toEqual(keys);
    // the grammar the launcher sends has the same fields in the same order, plus the AI's own answer fields
    const schema = JSON.parse(readFileSync(join(__dirname, "../services/ai-proxy/prompts/design/tool.schema.json"), "utf8"));
    expect(Object.keys(schema.properties)).toEqual([...keys, "reply", "lookup"]);
    expect(schema.required).toEqual([...keys, "reply", "lookup"]);
  });

  it("merges AI output and summarizes", () => {
    const { spec, changed } = merge(fresh("tool"), { model: "butterfly", finish: "galaxy", colors: { main: "blue" } }, "galaxy butterfly blau");
    expect(changed).toBe(true);
    expect(spec.kind).toBe("tool");
    if (spec.kind !== "tool") return;
    expect(spec.model).toBe("butterfly");
    expect(spec.finish).toBe("galaxy");
    expect(summary(spec, true)).toMatch(/Butterfly/);
  });
});
