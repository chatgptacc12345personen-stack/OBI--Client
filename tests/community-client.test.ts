import { describe, it, expect } from "vitest";
import { normalizeServerUrl, mergeMessages, client, explainCommunity, CommunityError } from "../apps/launcher/src/community";
import { validate, defaults, validServerUrl } from "../packages/configuration";

describe("community client", () => {
  it("normalizes the server address the user types", () => {
    expect(normalizeServerUrl("192.168.1.20:8787/")).toBe("http://192.168.1.20:8787");
    expect(normalizeServerUrl(" HTTPS://chat.example.org ")).toBe("https://chat.example.org");
    expect(normalizeServerUrl("")).toBe("");
    for (const bad of ["ftp://x", "http://a:b@c", "http://host/path", "javascript:alert(1)", "http://host:99999999"])
      expect(normalizeServerUrl(bad), bad).toBe("");
  });
  it("merges polled messages without duplicates", () => {
    const m = (id: number) => ({ id, channel: "a", user: { id: "u", name: "A", tag: "u" }, text: String(id), at: id });
    expect(mergeMessages([m(1), m(2)], [m(2), m(3)]).map((x) => x.id)).toEqual([1, 2, 3]);
    expect(mergeMessages([m(1), m(2), m(3)], [m(4)], 2).map((x) => x.id)).toEqual([3, 4]);
  });
  it("turns server errors into readable messages", async () => {
    const api = client("http://x", async () => ({ status: 422, body: { error: "rejected", reason: "blocked_word" } }));
    const e = await api.send("t", "allgemein", "x").catch((e) => e);
    expect(e).toBeInstanceOf(CommunityError);
    expect(explainCommunity(e, "de")).toContain("gesperrtes Wort");
    expect(explainCommunity(e, "en")).toContain("blocked word");
    const off = client("http://x", async () => { throw new Error("Community server unreachable"); });
    expect(explainCommunity(await off.info().catch((e) => e), "de")).toContain("nicht erreichbar");
    const none = client("", async () => { throw new Error("Community: no server set"); });
    expect(explainCommunity(await none.info().catch((e) => e), "de")).toContain("Server-Adresse");
    expect(explainCommunity(new CommunityError("rate_limited", { retryAfter: 7 }), "de")).toContain("7 Sekunden");
  });
  it("keeps old configs loading and validates the server field", () => {
    const c: any = defaults();
    delete c.settings.communityServer;
    expect(validate(c).settings.communityServer).toBe("");
    c.settings.communityServer = "http://192.168.1.20:8787";
    expect(() => validate(c)).not.toThrow();
    c.settings.communityServer = "http://evil/path";
    expect(() => validate(c)).toThrow();
    expect(validServerUrl("https://a..b")).toBe(false);
  });
});
