/** Minecraft versions the OBI mod exists for. Must match MODS and mod_jar in src-tauri/src/cosmetics.rs (tested). */
export const obiMod = (version: string) => /^(1\.15(\.[12])?|1\.16(\.[1-5])?|1\.17(\.1)?|1\.18(\.[12])?|1\.19(\.[1-4])?|1\.20(\.[1-46])?|1\.21(\.(1|[3-9]|1[01]))?|26\.[1-4](\.\d+)?)$/.test(version);
export const OBI_RANGE = ["1.15", "26.4"];
