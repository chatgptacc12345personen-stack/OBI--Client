import { test, expect } from "@playwright/test";
// @ts-ignore plain ESM module without types
import { createCommunityServer } from "../../services/community-server/server.mjs";

let server: any, address = "";
test.beforeAll(async () => {
  ({ server } = createCommunityServer({ dataFile: "" }));
  await new Promise<void>((r) => server.listen(0, "127.0.0.1", r));
  address = `127.0.0.1:${server.address().port}`;
});
test.afterAll(() => server.close());

async function joinAs(page: any, name: string) {
  await page.goto("/");
  await page.getByRole("navigation").getByRole("button", { name: "Community", exact: true }).click();
  // without an own server OBI opens the public OBI Lobby; a self-hosted server comes from the settings
  // (toggle a setting twice so the config is stored, then point it at the local test server)
  await page.getByRole("navigation").getByRole("button", { name: "Einstellungen", exact: true }).click();
  const glass = page.getByRole("switch", { name: /Glaseffekt/ });
  await glass.click();
  await glass.click();
  await page.evaluate((url: string) => {
    const c = JSON.parse(localStorage.getItem("onyx.config") || "null");
    if (c) { c.settings.communityServer = url; localStorage.setItem("onyx.config", JSON.stringify(c)); }
  }, "http://" + address);
  await page.reload();
  await page.getByRole("navigation").getByRole("button", { name: "Community", exact: true }).click();
  await expect(page.getByRole("heading", { name: /Regeln von OBI Community/ })).toBeVisible();
  await page.getByRole("textbox", { name: "Dein Name im Chat" }).fill(name);
  await page.locator(".cc-setup").getByRole("button", { name: "Beitreten" }).click();
  await expect(page.locator(".cc-error")).toContainText("bestätige zuerst die Regeln");
  await page.getByRole("checkbox").check();
  await page.locator(".cc-setup").getByRole("button", { name: "Beitreten" }).click();
  await expect(page.getByRole("textbox", { name: "Nachricht" })).toBeVisible();
}

test("two players chat, the filter blocks insults and mute hides a player", async ({ browser }) => {
  const a = await (await browser.newContext()).newPage();
  const b = await (await browser.newContext()).newPage();
  await joinAs(a, "Alex");
  await joinAs(b, "Bea");
  await a.getByRole("textbox", { name: "Nachricht" }).fill("Hallo Bea, spielst du heute?");
  await a.keyboard.press("Enter");
  await expect(b.getByRole("log")).toContainText("Hallo Bea, spielst du heute?", { timeout: 10000 });
  // B sends right after A without polling in between: A's message must still show up for B.
  await a.getByRole("textbox", { name: "Nachricht" }).fill("Noch eine Frage");
  await a.keyboard.press("Enter");
  await b.getByRole("textbox", { name: "Nachricht" }).fill("Moment");
  await b.keyboard.press("Enter");
  await expect(b.getByRole("log")).toContainText("Noch eine Frage", { timeout: 10000 });
  await b.getByRole("textbox", { name: "Nachricht" }).fill("du w1chser");
  await b.keyboard.press("Enter");
  await expect(b.locator(".cc-error")).toContainText("gesperrtes Wort");
  await b.getByRole("textbox", { name: "Nachricht" }).fill("Klar, um 18 Uhr!");
  await b.keyboard.press("Enter");
  await expect(a.getByRole("log")).toContainText("Klar, um 18 Uhr!", { timeout: 10000 });
  await expect(a.getByRole("log")).not.toContainText("w1chser");
  // other channel is separate
  await a.getByRole("button", { name: "Hilfe", exact: true }).click();
  await expect(a.getByRole("log")).toContainText("Noch keine Nachrichten");
  await a.getByRole("button", { name: "Allgemein", exact: true }).click();
  // report and mute
  const klar = a.locator(".cc-msg", { hasText: "Klar" });
  await klar.hover();
  await klar.getByRole("button", { name: "Bea melden" }).click();
  await a.getByRole("button", { name: "Spam" }).click();
  await expect(a.locator(".cc-status")).toContainText("gemeldet");
  await klar.getByRole("button", { name: "Bea stummschalten" }).click();
  await expect(a.getByRole("log")).not.toContainText("Klar, um 18 Uhr!");
  await expect(a.getByRole("button", { name: /1 stummgeschaltet/ })).toBeVisible();
  await a.reload();
  await a.getByRole("navigation").getByRole("button", { name: "Community", exact: true }).click();
  await expect(a.getByRole("log")).toContainText("Hallo Bea");
  await expect(a.getByRole("log")).not.toContainText("Moment");
  await expect(a.getByRole("log")).not.toContainText("Klar, um 18 Uhr!");
});
