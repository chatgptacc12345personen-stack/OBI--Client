// Proof of a Minecraft account without ever seeing its access token: the player sends the certificate Mojang
// issued for his chat key (public key signed by Mojang over uuid + expiry) and signs our nonce with that key.
import { KEYS, PROFILE_KEYS } from "./mojang-keys.mjs";

export const b64 = (s) => Uint8Array.from(atob(s), (c) => c.charCodeAt(0));
const RSA = (hash) => ({ name: "RSASSA-PKCS1-v1_5", hash });

export async function verifyIdentity({ id, expires, key, sig, nonce, proof }, now = Date.now(), keys = KEYS) {
  if (typeof id !== "string" || !/^[0-9a-f]{32}$/.test(id) || !Number.isSafeInteger(expires) || expires < now) return false;
  try {
    const der = b64(key), signed = new Uint8Array(24 + der.length), v = new DataView(signed.buffer);
    for (let i = 0; i < 16; i++) signed[i] = parseInt(id.slice(i * 2, i * 2 + 2), 16);
    v.setBigUint64(16, BigInt(expires));
    signed.set(der, 24);
    let ok = false;
    for (const k of keys) {
      const mojang = await crypto.subtle.importKey("spki", b64(k), RSA("SHA-1"), false, ["verify"]);
      if (await crypto.subtle.verify("RSASSA-PKCS1-v1_5", mojang, b64(sig), signed)) { ok = true; break; }
    }
    if (!ok) return false;
    const own = await crypto.subtle.importKey("spki", der, RSA("SHA-256"), false, ["verify"]);
    return await crypto.subtle.verify("RSASSA-PKCS1-v1_5", own, b64(proof), new TextEncoder().encode(`obi-social|${id}|${nonce}`));
  } catch {
    return false;
  }
}

/**
 * The real name of account `id`, or "". Mojang answers no requests from Cloudflare, so the player brings his profile
 * himself: the "textures" property Mojang signs, which holds his id, his name and when it was made.
 */
export async function verifyProfile(p, id, now = Date.now(), keys = PROFILE_KEYS) {
  if (!p || typeof p.value !== "string" || typeof p.signature !== "string" || p.value.length > 6000 || p.signature.length > 2000) return "";
  try {
    const sig = b64(p.signature), data = new TextEncoder().encode(p.value);
    let ok = false;
    for (const k of keys) {
      const key = await crypto.subtle.importKey("spki", b64(k), RSA("SHA-1"), false, ["verify"]);
      if (await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, sig, data)) { ok = true; break; }
    }
    if (!ok) return "";
    const v = JSON.parse(new TextDecoder().decode(b64(p.value)));
    // an old one could carry a name that belongs to somebody else by now
    if (v.profileId !== id || !(Math.abs(now - v.timestamp) < 86400_000)) return "";
    return /^[A-Za-z0-9_]{2,16}$/.test(v.profileName) ? v.profileName : "";
  } catch {
    return "";
  }
}
