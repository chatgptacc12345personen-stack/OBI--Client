import { defineConfig } from "vitest/config";
// some tests paint every item design; next to a running game that takes longer than the usual 5 s
export default defineConfig({ test: { include: ["tests/*.test.ts"], testTimeout: 20_000 } });
