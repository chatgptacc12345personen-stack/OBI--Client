// Node side of the OBI AI server: loads the prompt files from disk. Everything else is in core.mjs.
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { makePrompts } from "./core.mjs";

export * from "./core.mjs";

const HERE = path.dirname(fileURLToPath(import.meta.url));
export const loadPrompts = () => makePrompts((f) => fs.readFileSync(path.join(HERE, "prompts", f), "utf8"));
