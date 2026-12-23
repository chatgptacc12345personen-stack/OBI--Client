import { beforeEach, describe, expect, it, vi } from "vitest";

const aiDesign = vi.fn(), aiPicture = vi.fn();
vi.mock("../apps/launcher/src/api", () => ({ aiDesign: (...a: unknown[]) => aiDesign(...a), aiPicture: (...a: unknown[]) => aiPicture(...a) }));
vi.mock("../apps/launcher/src/studio/picture", async (orig) => ({
  ...(await orig<object>()),
  pictureFromUrl: async (url: string, name: string) => ({ name, url, pic: { width: 2, height: 2, data: new Uint8ClampedArray(16).fill(url.includes("clear") ? 0 : 255) } }),
}));
const { askAi, earlierFor, rememberPicture, undoPicture } = await import("../apps/launcher/src/studio/aiTalk");

const photo = { name: "foto", url: "data:photo", pic: { width: 4, height: 2, data: new Uint8ClampedArray(32).fill(255) } };
const box = { box: [10, 10, 50, 90], outline: [] };
const asked = () => aiDesign.mock.lastCall![3];

describe("the AI chats remember the picture", () => {
  beforeEach(() => { rememberPicture(null); aiDesign.mockReset(); aiPicture.mockReset(); });

  it("sends it with every wish, with what was said before, in every area", async () => {
    rememberPicture(photo);
    aiDesign.mockResolvedValue({ reply: "Der Ritter ist dein Totem.", changes: [], redraw: null });
    await askAi("items", "den ritter als totem", {}, true);
    expect(asked()).toMatchObject({ image: "data:photo", remembered: false });
    await askAi("sky", "jetzt in den himmel", {}, true);
    expect(asked()).toMatchObject({ image: "data:photo", remembered: true });
    expect(asked().earlier.at(-1)).toEqual({ you: "den ritter als totem", did: "Der Ritter ist dein Totem." });
    expect(aiPicture).not.toHaveBeenCalled();
    rememberPicture(null); // forgotten: neither the picture nor the talk about it goes along
    expect(earlierFor("items", true)).toEqual([]);
    await askAi("items", "rot", {}, true);
    expect(asked().image).toBeNull();
  });

  it("changes the picture, keeps the new one and can take it back", async () => {
    rememberPicture(photo);
    aiDesign.mockResolvedValue({ reply: "ok", changes: [{ items: ["totem"], picture: "cutout", cut: box }], redraw: { how: "edit", prompt: "blue coat", cutout: false } });
    aiPicture.mockResolvedValue({ image: "data:edited" });
    const tell = vi.fn(), a = await askAi("items", "mantel blau", {}, true, tell);
    expect(tell).toHaveBeenCalledOnce();
    expect(aiPicture).toHaveBeenCalledWith("blue coat", "data:photo", false, 2, null);
    expect(a.painted?.url).toBe("data:edited");
    expect((a.raw.changes as { cut: unknown }[])[0].cut).toEqual(box); // the figure stands where it stood
    await askAi("items", "und größer", {}, true);
    expect(asked()).toMatchObject({ image: "data:edited", remembered: true });
    undoPicture();
    undoPicture();
    aiDesign.mockResolvedValue({ reply: "ok", redraw: null });
    await askAi("items", "x", {}, true);
    expect(asked().image).toBe("data:photo");
  });

  it("uses the whole picture when only the figure comes back, also without an attached one", async () => {
    aiDesign.mockResolvedValue({ reply: "ok", use: "figure", redraw: { how: "new", prompt: "a dragon", cutout: true } });
    aiPicture.mockResolvedValue({ image: "data:clear" });
    const a = await askAi("sky", "ein drache", {}, true);
    expect(aiPicture).toHaveBeenCalledWith("a dragon", null, true, 1, null);
    expect(a.raw.cut).toEqual({ box: [0, 0, 100, 100], outline: [] });
    expect(a.pic?.url).toBe("data:clear");
  });

  it("keeps the picture when the change fails", async () => {
    rememberPicture(photo);
    aiDesign.mockResolvedValue({ reply: "ok", redraw: { how: "edit", prompt: "x", cutout: false } });
    aiPicture.mockRejectedValue(new Error("picture-blocked"));
    await expect(askAi("items", "x", {}, true)).rejects.toThrow("picture-blocked");
    aiDesign.mockResolvedValue({ reply: "ok", redraw: null });
    await askAi("items", "y", {}, true);
    expect(asked().image).toBe("data:photo");
  });
});