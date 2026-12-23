import { describe, expect, it } from "vitest";
// @ts-expect-error plain ESM module without types
import { Budget, Limiter, checkDesign, checkPlan, costUsd, designRequest, loadPrompts, planRequest, validClient, designWithLookup, researchCostUsd, responseText, Quota, FREE, PREMIUM, planOf, tokenList, monthEnd, keyLimit } from "../services/ai-proxy/lib.mjs";

const prompts = loadPrompts();

describe("OBI AI server", () => {
  it("only accepts the fixed OBI tasks", () => {
    expect(checkDesign({ kind: "tool", text: "karambit", current: {} })).toBeNull();
    expect(checkDesign({ kind: "essay", text: "x" })).toBeTruthy();
    expect(checkDesign({ kind: "sky", text: "   " })).toBeTruthy();
    expect(checkDesign({ kind: "sky", text: "a".repeat(501) })).toBeTruthy();
    expect(checkDesign({ kind: "sky", text: "x", current: { a: "b".repeat(17000) } })).toBeTruthy();
    expect(checkPlan({ area: "HUD", text: "kompakt" })).toBeNull();
    expect(checkPlan({ area: "Shell", text: "x" })).toBeTruthy();
    expect(validClient("0123456789abcdef0123456789abcdef")).toBe(true);
    expect(validClient("../../etc")).toBe(false);
  });

  it("builds prompts with the shared knowledge first and a strict schema", () => {
    const a = designRequest(prompts, "gpt-6-luna", { kind: "tool", text: " vampir ", current: { model: "knife" } });
    const b = designRequest(prompts, "gpt-6-luna", { kind: "sky", text: "nacht", current: {} });
    expect(a.messages[0].content.startsWith(prompts.knowledge)).toBe(true);
    expect(b.messages[0].content.startsWith(prompts.knowledge)).toBe(true);
    expect(prompts.knowledge.length).toBeGreaterThan(4000); // long shared prefix = cached by OpenAI
    expect(a.response_format.json_schema.strict).toBe(true);
    expect(a.messages[1].content).toBe('CURRENT: {"model":"knife"}\nREQUEST: vampir');
    expect(Object.keys(prompts.kinds.sky.schema.properties)).toContain("meteors");
    const p = planRequest(prompts, "gpt-6-luna", { area: "HUD", text: "blau" });
    expect(p.messages.at(-1).content).toBe("[Area: HUD]\nblau");
  });

  it("limits per player and stops at the daily budget", () => {
    let t = 0;
    const l = new Limiter(2, 3, () => t);
    expect([l.take("a"), l.take("a"), l.take("a")]).toEqual([true, true, false]);
    expect(l.take("b")).toBe(true);
    t = 3_600_000;
    expect(l.take("a")).toBe(true);
    expect(l.take("a")).toBe(false); // day limit 3
    expect(l.take("a", 5)).toBe(true); // premium
    const bu = new Budget(0.001, () => t);
    expect(bu.open()).toBe(true);
    bu.add(costUsd("gpt-6-luna", { prompt_tokens: 3000, completion_tokens: 2000, prompt_tokens_details: { cached_tokens: 2000 } }));
    expect(bu.open()).toBe(false);
    t += 86_400_000;
    expect(bu.open()).toBe(true);
  });
});

describe("OBI AI server: own shapes and photo skies", () => {
  it("lets photo descriptions and big own models through, but still limits them", async () => {
    const { checkDesign, designRequest, MAX_BODY } = await import("../services/ai-proxy/core.mjs");
    const { loadPrompts } = await import("../services/ai-proxy/lib.mjs");
    const grid = "PHOTO\n" + "#112233 ".repeat(72);
    expect(checkDesign({ kind: "sky", text: grid })).toBeNull();
    expect(checkDesign({ kind: "tool", text: grid })).toBeTruthy(); // photo texts only for skies
    expect(checkDesign({ kind: "sky", text: "PHOTO\n" + "a".repeat(2100) })).toBeTruthy();
    expect(MAX_BODY).toBeGreaterThanOrEqual(16000 + 2000);
    const prompts = loadPrompts();
    const tool = designRequest(prompts, "gpt-6-luna", { kind: "tool", text: "banane als schwert", current: {} });
    expect(tool.max_completion_tokens).toBeGreaterThanOrEqual(4000);
    expect(JSON.stringify(tool.response_format.json_schema.schema)).toContain("\"free\"");
    expect(tool.messages[0].content).toContain("banana");
    const sky = designRequest(prompts, "gpt-6-luna", { kind: "sky", text: grid, current: {} });
    expect(sky.messages[0].content).toContain("PHOTO");
    expect(sky.response_format.json_schema.schema.required).toContain("auroraFlow");
  });
});

describe("web lookup", () => {
  const prompts = loadPrompts();
  const body = { kind: "sky", text: "schwarzes loch", current: {} };
  it("searches once when the designer asks, then builds again with WEB INFO", async () => {
    const calls: string[] = [];
    const chat = async (b: { messages: { content: string }[] }) => {
      const u = b.messages[1].content;
      calls.push(u);
      return u.includes("WEB INFO") ? { answer: { name: "second", lookup: "again?" }, usd: 0.001 } : { answer: { name: "first", lookup: "black hole accretion disk look" }, usd: 0.001 };
    };
    const research = async (b: { input: string; tools: { type: string }[] }) => {
      expect(b.tools[0].type).toBe("web_search");
      expect(b.input).toContain("black hole accretion disk look");
      return { text: "A black sphere with a glowing orange disk #ff9a3c.", usd: 0.03 };
    };
    const out = await designWithLookup(prompts, "gpt-6-luna", body, { chat, research });
    expect(calls).toHaveLength(2);
    expect(calls[1]).toContain("WEB INFO (black hole accretion disk look): A black sphere");
    expect(out.answer).toMatchObject({ name: "second", lookup: null, looked: "black hole accretion disk look" });
    expect(out.usd).toBeCloseTo(0.032);
  });
  it("never searches when it is off, for other kinds, or keeps the first design when search fails", async () => {
    let searched = 0;
    const chat = async () => ({ answer: { name: "first", lookup: "x" }, usd: 0 });
    const research = async () => { searched++; throw new Error("down"); };
    expect((await designWithLookup(prompts, "m", body, { chat, research, allowLookup: false })).answer).toMatchObject({ name: "first", lookup: null });
    expect((await designWithLookup(prompts, "m", { ...body, kind: "preset" }, { chat, research })).answer).toMatchObject({ name: "first" });
    expect(searched).toBe(0);
    expect((await designWithLookup(prompts, "m", body, { chat, research })).answer).toMatchObject({ name: "first", lookup: null });
    expect(searched).toBe(1);
  });
  it("reads the Responses API text and prices the search", () => {
    const j = { output: [{ type: "web_search_call" }, { type: "message", content: [{ type: "output_text", text: "hi" }] }], usage: { input_tokens: 1000, output_tokens: 100 } };
    expect(responseText(j)).toBe("hi");
    expect(researchCostUsd("gpt-6-luna", j)).toBeGreaterThan(0.03);
  });
});

describe("free AI requests", () => {
  it("20 per 30 days, then refused until the next period", () => {
    let t = 1_000_000_000_000;
    const q = new Quota(FREE.requests, FREE.periodMs, () => t);
    expect([FREE.requests, FREE.periodMs]).toEqual([20, 30 * 86_400_000]);
    for (let i = 0; i < 20; i++) expect(q.take("a")).toBe(true);
    expect(q.take("a")).toBe(false);
    expect(q.left("a")).toBe(0);
    expect(q.left("b")).toBe(20);
    t += FREE.periodMs;
    expect(q.left("a")).toBe(20);
  });
});

describe("plans", () => {
  it("tells owner, premium and free keys apart and ignores short tokens", () => {
    const owner = tokenList(" obi-own-0123456789abcdef , x ");
    const premium = tokenList("obi-pre-0123456789abcdef");
    expect(owner).toEqual(["obi-own-0123456789abcdef"]);
    expect(planOf("obi-own-0123456789abcdef", premium, owner)).toBe("owner");
    expect(planOf("obi-pre-0123456789abcdef", premium, owner)).toBe("premium");
    expect(planOf("x", premium, owner)).toBe("free");
    expect(planOf("", premium, owner)).toBe("free");
    // a friend's key with its own limit: key@10/14
    const raw = "obi-pre-0123456789abcdef,obi-pre-friend0123456789@10/14,obi-pre-toomany012345678@50/14";
    expect(planOf("obi-pre-friend0123456789", tokenList(raw), owner)).toBe("premium");
    expect(keyLimit("obi-pre-friend0123456789", raw)).toEqual({ max: 10, periodMs: 14 * 86_400_000 });
    expect(keyLimit("obi-pre-toomany012345678", raw).max).toBe(25); // never more than everyone else
    expect(keyLimit("obi-pre-owner01234567890", "obi-pre-owner01234567890@100/14!")).toEqual({ max: 100, periodMs: 14 * 86_400_000 }); // unless marked on purpose
    expect(keyLimit("obi-pre-0123456789abcdef", raw)).toEqual({ max: PREMIUM.monthly, periodMs: PREMIUM.periodMs });
    expect(keyLimit("obi-pre-x123456789abcdef@9/0", "obi-pre-x123456789abcdef@9/0").periodMs).toBe(PREMIUM.periodMs);
  });
  it("gives old keys 25 requests in two weeks and makes web lookups count more", () => {
    expect([PREMIUM.monthly, PREMIUM.periodMs]).toEqual([25, 14 * 86_400_000]);
    expect(PREMIUM.lookupWeight).toBeGreaterThan(1);
    expect(monthEnd(0)).toBe(PREMIUM.periodMs);
  });
});

describe("the right model per Studio area", () => {
  it("uses strong models only for drawing and building, and only in their share of the budget", async () => {
    const { modelFor, STRONG, STRONG_SHARE, PRICES, KINDS } = await import("../services/ai-proxy/core.mjs");
    const base = "gpt-6-luna", day = 0.18;
    for (const k of KINDS) expect(modelFor(k, base, 0, day)).toBe((STRONG as Record<string, { model: string }>)[k]?.model ?? base);
    for (const k of ["preset", "effects", "anim", "outline", "sky"]) expect(modelFor(k, base, 0, day)).toBe(base);
    expect(modelFor("tool", base, day * STRONG_SHARE, day)).toBe(base);
    expect(modelFor("tool", base, 0, day, false)).toBe(base);
    // every model has a known price, otherwise the daily budget would count wrong
    for (const r of Object.values(STRONG) as { model: string }[]) expect(Object.keys(PRICES)).toContain(r.model);
    expect(costUsd("gpt-6.1-sol", { prompt_tokens: 1e6, completion_tokens: 1e6 })).toBe(12);
  });

  it("has own prompts for tool animations and the block outline", () => {
    expect(checkDesign({ kind: "anim", text: "wirf es hoch", current: {} })).toBeNull();
    expect(checkDesign({ kind: "outline", text: "wie lava", current: {} })).toBeNull();
    expect(prompts.kinds.anim.schema.required).toEqual(["inspect", "inspectKeys", "swing", "reply"]);
    expect(prompts.kinds.outline.schema.required).toEqual(["outline", "reply"]);
    expect(designRequest(prompts, "gpt-6.1-terra", { kind: "crosshair", text: "herz", current: {} }).reasoning_effort).toBe("medium");
    expect(designRequest(prompts, "gpt-6-luna", { kind: "crosshair", text: "herz", current: {} }).reasoning_effort).toBe("low");
  });

  it("searches the web with the cheap model", async () => {
    let asked = "";
    await designWithLookup(prompts, "gpt-6.1-terra", { kind: "tool", text: "x", current: {} }, {
      chat: async () => ({ answer: { lookup: "axolotl" }, usd: 0 }),
      research: async (b: { model: string }) => { asked = b.model; return { text: "pink", usd: 0 }; },
      searchModel: "gpt-6-luna",
    } as never);
    expect(asked).toBe("gpt-6-luna");
  });
});

describe("a picture for the AI", () => {
  const prompts = loadPrompts(), image = "data:image/jpeg;base64,/9j/4AAQSkZJRg==";
  it("takes only small pictures of known kinds, never an address", async () => {
    const { MAX_IMAGE, maxBody, MAX_BODY } = await import("../services/ai-proxy/core.mjs");
    const ask = (i: unknown) => checkDesign({ kind: "items", text: "mach ein totem", current: {}, image: i });
    expect(ask(image)).toBeNull();
    expect(ask(undefined)).toBeNull();
    for (const bad of ["https://example.com/a.png", "data:image/svg+xml;base64,AAAA", "data:image/png;base64,", 5, "data:image/png;base64," + "A".repeat(MAX_IMAGE)]) expect(ask(bad)).toBe("invalid picture");
    expect(maxBody("/v1/design")).toBeGreaterThan(MAX_IMAGE + 16000);
    expect(maxBody("/v1/plan")).toBe(MAX_BODY);
  });
  it("asks for the figure's place only when there is a picture, with a strict schema", () => {
    const plain = designRequest(prompts, "gpt-6-luna", { kind: "items", text: "x", current: {} });
    expect(JSON.stringify(plain)).not.toContain("cutout");
    expect(typeof plain.messages[1].content).toBe("string");
    const r = designRequest(prompts, "gpt-6-luna", { kind: "items", text: "x", current: {}, image });
    const s = r.response_format.json_schema.schema;
    expect(s.required).toContain("cut");
    expect(s.properties.changes.items.required).toContain("picture");
    expect(r.messages[1].content[1].image_url.url).toBe(image);
    const sky = designRequest(prompts, "gpt-6-luna", { kind: "sky", text: "x", current: {}, image }).response_format.json_schema.schema;
    expect([...sky.required].sort()).toEqual(Object.keys(sky.properties).sort());
    const cape = designRequest(prompts, "gpt-6-luna", { kind: "cape", text: "x", current: {}, image });
    expect(cape.messages[0].content).toContain("PICTURE:");
    expect(cape.response_format.json_schema.schema.properties.cut).toBeUndefined();
  });
});

describe("talking about a picture (launcher 1.0.2)", () => {
  const prompts = loadPrompts(), image = "data:image/jpeg;base64,/9j/4AAQSkZJRg==";
  type Node = { type?: string; properties?: Record<string, Node>; required?: string[]; items?: Node; anyOf?: Node[]; additionalProperties?: boolean };
  /** OpenAI's strict mode: every object lists all its fields and allows no others. */
  const strict = (n: Node) => {
    if (n.properties) {
      expect([...(n.required ?? [])].sort()).toEqual(Object.keys(n.properties).sort());
      expect(n.additionalProperties).toBe(false);
      Object.values(n.properties).forEach(strict);
    }
    if (n.items) strict(n.items);
    n.anyOf?.forEach(strict);
  };
  const build = (b: object) => {
    const r = designRequest(prompts, "gpt-6-luna", { text: "x", current: {}, v: 2, ...b } as never, () => 0.5);
    return { rules: r.messages[0].content as string, user: r.messages[1].content, schema: r.response_format.json_schema.schema as Node };
  };
  it("looks first, then says what is wanted, with a strict schema in every area", () => {
    for (const kind of Object.keys(prompts.kinds)) for (const img of [image, undefined]) for (const paint of [true, false]) {
      const { schema } = build({ kind, image: img, paint });
      strict(schema);
      if (img) expect(Object.keys(schema.properties!).slice(0, 3)).toEqual(["seen", "wish", "plan"]);
      expect("redraw" in schema.properties!).toBe(paint && (!!img || kind === "items" || kind === "sky"));
    }
  });
  it("knows whether the picture is new or remembered and what was said before", () => {
    expect(build({ kind: "items", image, remembered: true }).rules).toContain("remembered from earlier");
    expect(build({ kind: "items", image }).rules).toContain("attached the picture with this REQUEST");
    const { user } = build({ kind: "items", earlier: [{ you: "den ritter als totem", did: "Der Ritter ist jetzt dein Totem." }] });
    expect(user).toContain("player: den ritter als totem");
    const c = (earlier: unknown) => checkDesign({ kind: "items", text: "x", current: {}, earlier });
    expect(c([{ you: "a", did: "b" }])).toBeNull();
    for (const bad of ["x", [{ you: "a" }], [{ you: "a".repeat(301), did: "" }], Array(7).fill({ you: "a", did: "b" })]) expect(c(bad)).toBe("invalid conversation");
  });
  it("offers the sky patterns the launcher and the game know, and old launchers see none of it", async () => {
    const { SKY_PATTERNS } = await import("../services/ai-proxy/core.mjs");
    const { PATTERNS, RETIRED_PATTERNS } = await import("../apps/launcher/src/studio/skyPattern");
    expect(SKY_PATTERNS).toEqual(PATTERNS.filter((p) => !RETIRED_PATTERNS.includes(p)));
    expect(build({ kind: "sky" }).user).toContain("SPARK");
    const old = JSON.stringify(designRequest(prompts, "gpt-6-luna", { kind: "sky", text: "x", current: {} } as never));
    for (const word of ["MOVING PATTERNS", "SPARK", "redraw"]) expect(old).not.toContain(word);
  });
  it("changes a picture with fixed settings and checks what comes in", async () => {
    const { checkPicture, pictureRequest, pictureCostUsd, pictureAnswer } = await import("../services/ai-proxy/core.mjs");
    expect(checkPicture({ text: "blue coat", image })).toBeNull();
    expect(checkPicture({ text: " ", image })).toBe("invalid text");
    expect(checkPicture({ text: "x", image: "https://example.com/a.png" })).toBe("invalid picture");
    expect(checkPicture({ text: "x", ratio: -1 })).toBe("invalid picture");
    const edit = pictureRequest({ text: "blue coat", image, ratio: 1.5 });
    expect(edit.path).toBe("images/edits");
    expect(edit.call).toMatchObject({ background: "opaque", images: [{ image_url: image }], n: 1 });
    for (const ratio of [0.1, 0.5, 1, 1.78, 9]) {
      const [w, h] = pictureRequest({ text: "x", ratio }).call.size.split("x").map(Number);
      expect([w % 16, h % 16, w * h > 655_360]).toEqual([0, 0, true]);
    }
    expect(pictureRequest({ text: "a dragon", cutout: true })).toMatchObject({ path: "images/generations", call: { background: "transparent" } });
    expect(pictureCostUsd({ input_tokens_details: { image_tokens: 1000, text_tokens: 100 }, output_tokens: 196 })).toBeCloseTo(0.01438, 5);
    expect(() => pictureAnswer({ data: [] })).toThrow();
  });
});