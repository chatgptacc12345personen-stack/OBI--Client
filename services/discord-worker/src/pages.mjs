// The fixed messages in the channels: a title picture, short sections, buttons. /setup writes them again, so a
// changed text here reaches the server without a second message. Pictures: apps/website/site/img/discord.
import { PARTNER_CREDITS, PARTNERS, SELF_ROLES, SITE, STEPS, VIOLET } from "./texts.mjs";

export const INVITE = "https://discord.gg/fTryNxRzvh";
const num = (n) => n.toLocaleString("en-US");
const text = (content) => ({ type: 10, content });
const line = () => ({ type: 14, divider: true, spacing: 2 });
const row = (...components) => ({ type: 1, components });
const go = (label, url, emoji) => ({ type: 2, style: 5, label, url, ...(emoji && { emoji: { name: emoji } }) });
const press = (style, label, custom_id, emoji) => ({ type: 2, style, label, custom_id, emoji: { name: emoji } });
/** Text on the left, a button next to it. */
const beside = (content, accessory) => ({ type: 9, components: [text(content)], accessory });
/** One message: picture on top, then the parts with a line between them. */
export const card = (picture, ...parts) => ({
  flags: 1 << 15,
  components: [{ type: 17, accent_color: VIOLET, components: [
    { type: 12, items: [{ media: { url: `${SITE}/img/discord/en-${picture}.jpg` } }] },
    ...parts.flatMap((p, n) => [...(n ? [line()] : []), ...[p].flat().map((x) => (typeof x === "string" ? text(x) : x))]),
  ] }],
  allowed_mentions: { parse: [] },
});

/** Channel (plain name) → message. at("rules") is a link to a channel, roles are the ids of the ping roles. */
export const PAGES = {
  rules: () => card("rules",
    "**🤝 Be kind.**\nNo insults, no hate, no discrimination.",
    "**🚫 No spam and no advertising.**\nOnly post invites to other servers if the team said yes.",
    "**🎮 No cheats, hacks or cracked accounts.**\nOBI does not support any of that.",
    "**🔑 Keep passwords, keys and codes to yourself.**\nThe team will never ask for them.",
    "**🧒 Keep it safe for everyone.**\nNo nudity, no gore, no shock content.",
    "**💬 Use the right channel.**\nQuestions and bugs belong in a ticket.",
    ["-# The Discord guidelines apply too. If you break the rules, you can be warned, muted or banned.", row(go("Discord guidelines", "https://discord.com/guidelines"))]),
  serverinfo: (at) => card("info",
    `### 👋 Start here\n${at("rules")} What applies here\n${at("announcements")} Important news\n${at("selfroles")} Choose what you want to be pinged for`,
    `### 💜 All about OBI\n${at("aboutclient")} What OBI can do\n${at("download")} Get OBI\n${at("installationguide")} How to set it up\n${at("clientupdates")} What is new`,
    `### 🌍 Join in\n${at("general")} Just chat\n${at("screenshots")} and ${at("videos")} Show what you build and play\n${at("lookingforteam")} Find people to play with\n${at("suggestions")} Your ideas for OBI`,
    `### 🎁 For you\n${at("tiktoktokens")} Credits for your TikToks\n${at("partnershiprequests")} Become a partner\n${at("createticket")} Help from the team`,
    ["### 🏅 OG role\nThe first 100 members get it automatically.", "### 🚀 Boost the server\nBoosters get the **Server Booster** role. Your boosts already unlocked our own emojis, stickers and better voice quality.", `### 💌 Invite your friends\n${INVITE}`]),
  selfroles: (at, roles) => card("roles",
    "Press a button to get the role. Press it again to remove it.",
    SELF_ROLES.map(([n, e, d]) => `${e} **${n}**\n${d}`).join("\n\n"),
    [row(...SELF_ROLES.map(([n, e]) => press(2, n, `role:${roles[n]}`, e)))]),
  aboutclient: () => card("about",
    "OBI is a free launcher for Minecraft Java that lets you make the game look the way you want.",
    "### ✨ What is inside\n**👕 Cosmetics:** More than 800, from wings to full outfits\n**🌅 Lobby:** Six worlds where your player waits for you\n**🎉 Party:** Bring up to four friends into your singleplayer world\n**⚡ More FPS:** Sodium, Lithium and other mods with one click\n**🎨 AI Studio:** Swords, skies and capes from one sentence\n**📦 Import:** Bring your profiles from other clients",
    "### ✅ What you need\nWindows 10 or 11 and Minecraft Java. The in-game menu, cosmetics and designs are available for **Minecraft 1.21.11**.",
    ["OBI is free. You earn credits for cosmetics by playing, or buy them.", row(go("Website", SITE, "🌐"), go("Prices", `${SITE}/premium.html`, "💎")), "-# OBI is not an official Minecraft product and is not approved by or associated with Mojang or Microsoft."]),
  download: (at) => card("download",
    [beside("### 📥 OBI for Windows\nFree, for Windows 10 and 11.", go("Download", SITE))],
    [beside("### 🛡️ Check the file\nSee for yourself that your download is genuine.", go("How to", `${SITE}/malware.html`))],
    "### ⚠️ Only from our website\nLinks from other sites or direct messages are not from us.",
    `What to do next is explained in ${at("installationguide")}.`),
  installationguide: (at) => card("installation",
    "### 1️⃣ Download\nGet OBI from our website and open the file.",
    "### 2️⃣ Windows may ask\nYou may see a blue window because OBI does not have a paid certificate yet. Use the second button below to check the file yourself first.",
    "### 3️⃣ Sign in\nYou sign in with your Microsoft account, directly at Microsoft in your browser.",
    "### 4️⃣ Choose a profile\nPick a ready-made profile or bring your old ones from other clients under **Profiles**.",
    "### 5️⃣ Play\nPress **Play**. Done!",
    [`Something not working? Open a ticket in ${at("createticket")}.`, row(go("Download", SITE, "📥"), go("Check the file", `${SITE}/malware.html`, "🛡️"))]),
  clientupdates: () => card("updates",
    "## OBI 1.0.5\nBring your old profiles, the OBI way",
    "**📦 Better import:** OBI now recognizes the built-in mods of other clients and leaves them out\n**🎨 OBI design first:** Mods that would draw over the OBI design come switched off, you can turn them on under Mods\n**🧹 Tidy up:** Profiles you already imported can be adjusted in the import window\n**🔔 Update message:** From now on OBI tells you once when a new version is out",
    ["Start OBI and press the update button at the bottom left.", row(go("All versions", `${SITE}/updates.html`, "📋"))]),
  createticket: () => card("support",
    [beside("### 🎫 Support\nYou need help with OBI.", press(1, "Open a ticket", "ticket:support", "🎫"))],
    [beside("### 🐛 Report a bug\nSomething does not work as it should.", press(4, "Report a bug", "ticket:bug", "🐛"))],
    [beside("### ❓ Common questions\nYou get the answer right away, no ticket needed.", press(2, "Open FAQ", "faq", "❓"))],
    "🔒 Only you and the team can see a ticket. When it is closed, the conversation is saved for the team. Never write your password in it.\n-# You can write in English or German."),
  tiktoktokens: () => card("tiktok",
    "Make a TikTok with OBI and earn credits for your views.",
    `### 💰 What you get per TikTok\n${STEPS.map(([v, t], n) => `${["🥉", "🥈", "🥇", "💎"][n]} **${num(t)} credits** from ${num(v)} views`).join("\n")}\n\nIf your video gets more views later, submit it again and you get the difference.`,
    "### 📝 How it works\n**1.** Press the button below and send the link to your video.\n**2.** Put the code from your ticket in your TikTok bio for a moment. That shows us it is your account.\n**3.** Upload a screenshot from TikTok Studio with the views to your ticket.\n**4.** The team checks everything, then you pick up your code.",
    "### 📌 Rules\n• The video is public and made by you.\n• OBI is clearly visible.\n• The video is marked as advertising.\n• No cheats and no bought views.",
    [row(press(1, "Submit a video", "ticket:tiktok", "🎬"))]),
  partnershiprequests: () => card("partner",
    "You make videos, stream or run your own server? Become an OBI partner.",
    `### 🎁 What you get\n🤝 The Partner role\n💎 ${num(PARTNER_CREDITS)} credits`,
    "### 🎬 What you do\nAt least 2 videos, streams or posts with OBI per month, marked as advertising. Your honest opinion is welcome, criticism too.",
    "### ✅ One of these is enough\n• 1,000 followers on TikTok, YouTube or Instagram\n• a video with 5,000 views\n• 250 followers on Twitch\n• a Minecraft or Discord server with 100 members",
    "### 📌 For everyone\n• Your content is about Minecraft and you were active in the last 30 days.\n• You use OBI yourself.\n• No cheats, no bought followers, no hate.",
    [row(press(3, "Apply now", "ticket:partner", "🤝")), `-# We start with ${PARTNERS} spots. After 3 months you can apply again.`]),
  partners: (at) => card("partners",
    "This is where we introduce our partners.",
    `There are still spots left. How to become a partner: ${at("partnershiprequests")}`),
  announcements: (at) => card("start",
    "## Welcome to the new official OBI Discord\nEverything happens here from now on: news, help and giveaways.",
    "### 🏅 Become an OG\nThe first 100 members get the **OG** role automatically.",
    `### 🎬 Credits for TikToks\nUp to **${num(STEPS.at(-1)[1])} credits** for one TikTok with OBI. How it works: ${at("tiktoktokens")}`,
    `### 🤝 Become a partner\nYour own role and ${num(PARTNER_CREDITS)} credits: ${at("partnershiprequests")}`,
    `### 🎫 Help from the team\nQuestions and bugs now go into a ticket: ${at("createticket")}`,
    `### 💌 Bring your friends\n${INVITE}`),
};
/** For a new member; the picture is his own avatar. */
export const hello = (user, count, og, at) => ({
  flags: 1 << 15,
  components: [{ type: 17, accent_color: VIOLET, components: [
    { type: 9, components: [text(`## Welcome, <@${user.id}>!\nGreat to have you here. You are member number ${count}.${og ? "\n🏅 You are one of the first 100 and have the **OG** role." : ""}`)], accessory: { type: 11, media: { url: user.avatar ? `https://cdn.discordapp.com/avatars/${user.id}/${user.avatar}.png?size=256` : `${SITE}/img/discord/obi.png` } } },
    line(),
    text([["rules", "📜 Read the rules"], ["selfroles", "🎭 Get your roles"], ["createticket", "🎫 Help from the team"]].filter(([k]) => at(k)).map(([k, t]) => `${t}: ${at(k)}`).join("\n") || "Have fun!"),
    row(go("Download OBI", SITE, "📥")),
  ] }],
  allowed_mentions: { users: [user.id] },
});
