import { readFileSync } from "node:fs";
import { expect, test } from "vitest";
import { obiMod, OBI_RANGE } from "../apps/launcher/src/obiVersions";

test("the launcher and its Rust side name the same Minecraft versions for the OBI mod", () => {
  const rs = readFileSync("apps/launcher/src-tauri/src/cosmetics.rs", "utf8");
  const list = (re: RegExp) => [...(re.exec(rs)?.[1] ?? "").matchAll(/"([^"]*)"/g)].map((m) => m[1]);
  const yes = list(/fn every_version_gets_its_own_mod\(\) \{\s*for v in \[([^\]]+)\]/);
  const no = list(/for v in \[("1\.20\.5"[^\]]+)\]/);
  expect(yes.length).toBeGreaterThan(8);
  expect(no.length).toBeGreaterThan(5);
  for (const v of yes) expect(obiMod(v), v).toBe(true);
  for (const v of no) expect(obiMod(v), v).toBe(false);
  for (const v of OBI_RANGE) expect(obiMod(v), v).toBe(true);
});
