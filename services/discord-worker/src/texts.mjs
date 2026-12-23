// What the bot says. Everything here is checked against the website and the launcher: no promises, no made-up numbers.
export const SITE = "https://obi-client.obiclient.workers.dev";
export const VIOLET = 0x8b5cf6;

export const FAQ = [
  { id: "was", q: "What is OBI?", a: `OBI is a free launcher for Minecraft Java with its own designs and cosmetics, built for high FPS. It runs on Windows 10 and 11. OBI is not an official Minecraft product and does not belong to Mojang or Microsoft.` },
  { id: "laden", q: "Where do I download OBI?", a: `Only on the OBI website: ${SITE}\nNever download OBI from other sites or from direct messages.` },
  { id: "update", q: "How do I get updates?", a: `OBI looks for updates when it starts. What is new: ${SITE}/updates.html` },
  { id: "kosten", q: "How much does OBI cost?", a: `The launcher is free. Cosmetics cost credits, which you can earn by playing (OBI Pass) or buy. All prices: ${SITE}/premium.html` },
  { id: "import", q: "Can I bring my old profiles?", a: "Yes. Open **Profiles** in the launcher and choose **Import from other clients**. OBI copies mods, settings and, if you like, your worlds. The old folders stay unchanged." },
  { id: "absturz", q: "My game crashes, what now?", a: "First turn off the mods you added last and start again. If that does not help, press **Report a bug** and tell us your OBI version and your Minecraft version." },
  { id: "sicher", q: "Is OBI safe?", a: `How to check the download yourself: ${SITE}/malware.html\nThe team will never ask for your password.` },
];

const button = (style, label, custom_id, emoji) => ({ type: 2, style, label, custom_id, ...(emoji && { emoji: { name: emoji } }) });

/** Roles members give themselves: only for pings, without any rights. */
export const SELF_ROLES = [["Updates", "🔔", "New OBI versions"], ["Giveaways", "🎉", "New giveaways"], ["Videos", "🎬", "New clips and videos"]];
/** Credits for views, per TikTok video (user decision 2026-12-15): the highest step counts, never more than the last one. */
export const STEPS = [[1000, 80], [5000, 300], [10000, 600], [50000, 2000]];
export const PARTNERS = 10, PARTNER_DAYS = 90, PARTNER_CREDITS = 1500, OG = 100;
const num = (n) => n.toLocaleString("en-US");

export const faqMenu = () => ({
  content: "How can I help?",
  components: [{ type: 1, components: [{ type: 3, custom_id: "faq:pick", placeholder: "Choose a question", options: FAQ.map((f) => ({ label: f.q, value: f.id })) }] }],
});

const field = (custom_id, label, style, max, required = true, placeholder) => ({ type: 1, components: [{ type: 4, custom_id, label, style, max_length: max, required, ...(placeholder && { placeholder }) }] });
export const form = (kind) => kind === "tiktok"
  ? { custom_id: "open:tiktok", title: "Submit a TikTok", components: [field("link", "Link to your video", 1, 300, true, "https://www.tiktok.com/@name/video/..."), field("what", "How many views does it have now?", 1, 40, true, "e.g. 12,000")] }
  : kind === "partner"
  ? { custom_id: "open:partner", title: "Become a partner", components: [field("link", "Link to your channel or server", 1, 300), field("size", "How many followers or members?", 1, 80), field("what", "What do you do, what do you plan with OBI?", 2, 1200)] }
  : kind === "bug"
  ? { custom_id: "open:bug", title: "Report a bug", components: [field("what", "What does not work?", 2, 1500), field("steps", "How can we reproduce it?", 2, 1000, false), field("version", "OBI version and Minecraft version", 1, 80, true, "e.g. OBI 1.0.4, Minecraft 1.21.11")] }
  : { custom_id: "open:support", title: "Support ticket", components: [field("what", "What do you need help with?", 2, 1500), field("version", "OBI version (if you know it)", 1, 80, false)] };

const end = () => ({ type: 1, components: [button(2, "Claim", "claim", "🙋"), button(4, "Close", "close", "🔒")] });
/** Ticket for a TikTok or a partner: what to prove, and below the decision of the team. */
const askIntro = (user, kind, f) => ({
  content: `<@${user}>`,
  embeds: [{
    color: VIOLET,
    title: kind === "tiktok" ? "Credits for a TikTok" : "Partner application",
    description: kind === "tiktok"
      ? `${f.link}\n\n**What we still need:**\n1. Put this code in your TikTok bio: **${f.proof}**\n2. Upload a screenshot from TikTok Studio here that shows this video and its views.\n\nOnce the team has decided, you can remove the code from your bio.`
      : `${f.what}\n\n**What we still need:**\n1. Put this code in the description of your channel or server: **${f.proof}**\n2. Upload a screenshot here that shows your followers or members.`,
    fields: kind === "tiktok"
      ? [{ name: "Views according to the sender", value: f.what }, ...(f.paid ? [{ name: "Already paid for this video", value: `${num(f.paid)} credits` }] : [])]
      : [{ name: "Link", value: f.link }, { name: "Followers or members", value: f.size }],
    footer: { text: kind === "tiktok" ? "Team: open the link, compare bio and screenshot, then press the reward that was reached." : "Admins decide on applications." },
  }],
  components: [
    { type: 1, components: [...(kind === "tiktok" ? STEPS.map(([v, t], n) => button(3, `${num(v)} views: ${num(t)}`, `pay:${n + 1}`)) : [button(3, "Accept", "partner:yes")]), button(2, "Decline", kind === "tiktok" ? "pay:0" : "partner:no")] },
    end(),
  ],
  allowed_mentions: { users: [user] },
});
export const decided = () => [end()];
export const codeReady = (user, text) => ({ content: `<@${user}> ${text}`, components: [{ type: 1, components: [button(3, "Get your code", "codes", "🎁")] }], allowed_mentions: { users: [user] } });

export const ticketIntro = (user, kind, f) => kind === "tiktok" || kind === "partner" ? askIntro(user, kind, f) : ({
  content: `<@${user}>`,
  embeds: [{
    color: VIOLET,
    title: kind === "bug" ? "Bug report" : "Support ticket",
    description: f.what,
    fields: [f.steps && { name: "How to reproduce", value: f.steps }, f.version && { name: "Version", value: f.version }].filter(Boolean),
    footer: { text: "The team will reply here. You can attach pictures and logs." },
  }],
  components: [{ type: 1, components: [button(2, "Claim", "claim", "🙋"), button(4, "Close", "close", "🔒")] }],
  allowed_mentions: { users: [user] },
});

export const giveaway = (g, joined, winners) => g.prize==="OBI-DROP-202612" ? {
  content:"-# Auslosung nur bei mindestens 10 Teilnehmenden.",
  embeds:[{color:VIOLET,title:"💎  2 × 1.000 INGAME-CREDITS",
    description:winners ? (winners.length ? "🎉 **Gewonnen haben** "+winners.map(u=>"<@"+u+">").join(" und ")+"!" : "Beendet · Die Mindestzahl von 10 wurde nicht erreicht.") :
    "Zwei von euch gewinnen je **1.000 Credits** für den OBI Market.\n\n🎟️ Klick auf **Mitmachen**, um in den Lostopf zu kommen. Ein zweiter Klick nimmt dich wieder raus.\n\n⏳ **Ende** <t:"+Math.floor(g.ends/1000)+":f> · <t:"+Math.floor(g.ends/1000)+":R>\nWir ziehen zufällig zwei Gewinner und schicken die Codes per DM.",
    footer:{text:"OBI CLIENT   •   "+joined+" dabei   •   2 Gewinne"}}],
  components:winners ? (winners.length ? [{type:1,components:[button(1,"Meinen Code privat abrufen","drop26","💎")]}] : []) : [{type:1,components:[button(1,"Mitmachen","join:"+g.id,"🎉")]}]
} : ({
  embeds: [{
    color: VIOLET,
    title: `🎉 ${g.prize}`,
    description: winners
      ? (winners.length ? `**Winners:** ${winners.map((w) => `<@${w}>`).join(", ")}` : "Nobody joined.")
      : `Ends <t:${Math.floor(g.ends / 1000)}:R> (<t:${Math.floor(g.ends / 1000)}:f>)\nWinners: ${g.winners}`,
    footer: { text: `${joined} joined. Winners are drawn at random.` },
  }],
  components: winners ? [] : [{ type: 1, components: [button(1, "Join", `join:${g.id}`, "🎉")] }],
});

export const COMMANDS = [
  { name: "faq", description: "Common questions about OBI" },
  { name: "ticket", description: "Open a ticket", options: [{ type: 3, name: "type", description: "Support or bug", required: true, choices: [{ name: "Support", value: "support" }, { name: "Report a bug", value: "bug" }] }] },
  { name: "codes", description: "See your codes from TikToks and the partnership" },
  { name: "giveaway", description: "Manage giveaways (team)", default_member_permissions: "32", options: [
    { type: 1, name: "start", description: "Start a giveaway in this channel", options: [
      { type: 3, name: "prize", description: "What people can win", required: true, max_length: 200 },
      { type: 3, name: "duration", description: "For example 30m, 12h or 7d (30 days at most)", required: true },
      { type: 4, name: "winners", description: "Number of winners", min_value: 1, max_value: 20 } ] },
    { type: 1, name: "end", description: "End a giveaway now", options: [{ type: 4, name: "number", description: "Number of the giveaway (empty: the latest)" }] },
    { type: 1, name: "reroll", description: "Draw a new winner", options: [{ type: 4, name: "number", description: "Number of the giveaway (empty: the latest)" }] } ] },
  { name: "setup", description: "Create missing channels for the bot (admins only)", default_member_permissions: "8" },
];

/** What the audit log says, in plain words. Everything else stays out of the log channel. */
export const ACTIONS = {
  1: "changed the server", 10: "created a channel", 11: "changed a channel", 12: "deleted a channel",
  20: "kicked someone", 22: "banned someone", 23: "removed a ban", 24: "changed a member (name or timeout)",
  25: "changed the roles of a member", 28: "added a bot", 30: "created a role", 31: "changed a role", 32: "deleted a role",
  50: "created a webhook", 72: "deleted messages", 73: "deleted many messages",
};
