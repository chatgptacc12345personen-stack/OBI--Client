// What an AI request costs a player. First the free requests of the period, then credits, and credits only when his
// launcher allows it (X-OBI-Pay: the most one wish may cost). The counting itself happens in Guard (free requests) and in
// obi-social (credits), never in the launcher. Tested by tests/ai-credits.test.ts.
import { CREDITS } from "../../ai-proxy/core.mjs";

export class Bill {
  /** plan: owner | premium (keys that have their own limits) | free. shop: the Credits entrypoint of obi-social. */
  constructor({ plan, headers, take, giveBack, shop, uuid = () => crypto.randomUUID() }) {
    const account = headers.get("X-OBI-Account") || "", pay = headers.get("X-OBI-Pay");
    Object.assign(this, { plan, take, giveBack, uuid });
    this.shop = shop && /^[0-9a-f]{64}$/.test(account) ? shop : null;
    this.account = account;
    /** launchers up to 1.0.5 know nothing about credits */
    this.old = pay === null;
    this.max = /^\d{1,3}$/.test(pay ?? "") ? Number(pay) : 0;
    this.free = false;
    this.ref = null;
    this.paid = 0;
  }
  async spend(credits) {
    const ref = "ai:" + this.uuid();
    return this.shop && (await this.shop.spend(this.account, credits, ref)) ? ref : null;
  }
  /** His credits; null: not connected, or obi-social does not answer. */
  async balance() {
    return this.shop ? this.shop.balance(this.account).catch(() => null) : null;
  }

  /** Before the request: "ok", what Guard refuses with, or "credits-off" / "credits-needed" / "picture-premium" / "down". */
  async start(picture) {
    if (this.plan !== "free") return this.take(this.plan);
    if (!picture) {
      const v = await this.take("free");
      this.free = v === "ok";
      if (v !== "free" || this.max < CREDITS.normal) return v;
    } else if (this.old) return "picture-premium";
    else if (this.max < CREDITS.picture) return "credits-off";
    const price = picture ? CREDITS.picture : CREDITS.normal;
    if (((await this.balance()) ?? 0) < price) return "credits-needed";
    const v = await this.take("paid");
    if (v !== "ok") return v;
    try {
      this.ref = await this.spend(price);
    } catch {
      return "down";
    }
    if (!this.ref) return "credits-needed";
    this.paid = price;
    return "ok";
  }
  /** May this wish go on to something that costs so much altogether? */
  async allows(price) {
    if (this.plan !== "free") return true;
    return this.max >= price && ((await this.balance()) ?? 0) + this.paid >= price;
  }
  /** The AI looked something up: the wish costs the price for that, a free request is not used up by it. */
  async looked() {
    if (this.plan !== "free" || !(await this.spend(CREDITS.web - this.paid).catch(() => null))) return;
    if (this.free) await this.giveBack();
    this.free = false;
  }
  /** The picture is done; the credits for the wish that led to it are part of its price. */
  async partOf(ref) {
    if (this.paid && this.shop && /^ai:[0-9a-f-]{36}$/.test(ref ?? "") && ref !== this.ref) await this.shop.back(ref, CREDITS.normal, this.account).catch(() => false);
  }
  /** Nothing came out of it: nothing to pay. */
  async failed() {
    if (this.free) await this.giveBack();
    if (this.ref) await this.shop.back(this.ref, this.paid, this.account);
  }
}
