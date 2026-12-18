import { describe, expect, it } from "vitest";
import { merge } from "../apps/launcher/src/studio/design";
import { defaultTool } from "../apps/launcher/src/studio/toolSpec";

describe("AI switches topic", () => {
  it("typed model and finish win over a stale AI answer", () => {
    const karambit = { ...defaultTool("blade", "karambit"), finish: "solid" as const };
    const stale = { ...karambit, model: "karambit" };
    const { spec } = merge(karambit, stale, "Butterfly Regenbogen");
    expect(spec.kind === "tool" && spec.model).toBe("butterfly");
    expect(spec.kind === "tool" && spec.finish).toBe("rainbow");
  });
});
