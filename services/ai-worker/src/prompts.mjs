// The prompt files of services/ai-proxy/prompts, bundled into the Worker as text (wrangler.toml rules).
import knowledge from "../../ai-proxy/prompts/knowledge.md";
import designSystem from "../../ai-proxy/prompts/design/system.txt";
import swordRules from "../../ai-proxy/prompts/design/sword-rules.txt";
import swordSchema from "../../ai-proxy/prompts/design/sword.schema.json";
import skyRules from "../../ai-proxy/prompts/design/sky-rules.txt";
import skySchema from "../../ai-proxy/prompts/design/sky.schema.json";
import skinRules from "../../ai-proxy/prompts/design/skin-rules.txt";
import skinSchema from "../../ai-proxy/prompts/design/skin.schema.json";
import toolRules from "../../ai-proxy/prompts/design/tool-rules.txt";
import toolSchema from "../../ai-proxy/prompts/design/tool.schema.json";
import crosshairRules from "../../ai-proxy/prompts/design/crosshair-rules.txt";
import crosshairSchema from "../../ai-proxy/prompts/design/crosshair.schema.json";
import capeRules from "../../ai-proxy/prompts/design/cape-rules.txt";
import capeSchema from "../../ai-proxy/prompts/design/cape.schema.json";
import soundRules from "../../ai-proxy/prompts/design/sound-rules.txt";
import soundSchema from "../../ai-proxy/prompts/design/sound.schema.json";
import presetRules from "../../ai-proxy/prompts/design/preset-rules.txt";
import presetSchema from "../../ai-proxy/prompts/design/preset.schema.json";
import effectsRules from "../../ai-proxy/prompts/design/effects-rules.txt";
import effectsSchema from "../../ai-proxy/prompts/design/effects.schema.json";
import animRules from "../../ai-proxy/prompts/design/anim-rules.txt";
import animSchema from "../../ai-proxy/prompts/design/anim.schema.json";
import outlineRules from "../../ai-proxy/prompts/design/outline-rules.txt";
import outlineSchema from "../../ai-proxy/prompts/design/outline.schema.json";
import itemsRules from "../../ai-proxy/prompts/design/items-rules.txt";
import itemsSchema from "../../ai-proxy/prompts/design/items.schema.json";
import planner from "../../ai-proxy/prompts/system.txt";
import plannerSchema from "../../ai-proxy/prompts/schema.json";
import fewshot from "../../ai-proxy/prompts/fewshot.json";

export const FILES = {
  "knowledge.md": knowledge,
  "design/system.txt": designSystem,
  "design/sword-rules.txt": swordRules,
  "design/sword.schema.json": swordSchema,
  "design/sky-rules.txt": skyRules,
  "design/sky.schema.json": skySchema,
  "design/skin-rules.txt": skinRules,
  "design/skin.schema.json": skinSchema,
  "design/tool-rules.txt": toolRules,
  "design/tool.schema.json": toolSchema,
  "design/crosshair-rules.txt": crosshairRules,
  "design/crosshair.schema.json": crosshairSchema,
  "design/cape-rules.txt": capeRules,
  "design/cape.schema.json": capeSchema,
  "design/sound-rules.txt": soundRules,
  "design/sound.schema.json": soundSchema,
  "design/preset-rules.txt": presetRules,
  "design/preset.schema.json": presetSchema,
  "design/effects-rules.txt": effectsRules,
  "design/effects.schema.json": effectsSchema,
  "design/anim-rules.txt": animRules,
  "design/anim.schema.json": animSchema,
  "design/outline-rules.txt": outlineRules,
  "design/items-rules.txt": itemsRules,
  "design/outline.schema.json": outlineSchema,
  "design/items.schema.json": itemsSchema,
  "system.txt": planner,
  "schema.json": plannerSchema,
  "fewshot.json": fewshot,
};
