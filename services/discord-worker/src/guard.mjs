// Protection against raids and spam: AutoMod rules of Discord (they act at once, before anybody sees the message) and
// the limits the bot itself watches. Content: 1 hour time-out every time. Spam: 1 hour, the next time a ban.
export const HOUR = 3600, SLOW = 10, AGAIN = 30 * 864e5;
/** Messages of one person in all chats within a minute, and the same text within two minutes. */
export const FLOOD = 9, SAME = 4;
/** So many people joining within a minute is a raid: invites pause for half an hour and the team is told. */
export const RAID = 10;

const WORDS = [
  "hurensohn*", "hurensöhn*", "missgeburt*", "schwuchtel*", "kanake*", "fotze*", "spasti", "spast", "wichser*", "heil hitler", "sieg heil", "vergas*", "judensau*",
  "bring dich um", "häng dich auf", "geh sterben", "kill yourself", "kill urself", "kys", "hang yourself", "go die",
  "porn*", "hentai*", "onlyfans*", "nudes", "child porn*", "kinderporn*", "cp link*", "vergewaltig*", "gore video*", "rape", "raped", "rapist",
  "free nitro*", "nitro gratis", "gratis nitro", "steam gift 50*",
];
const PATTERNS = ["\\bn[i1!|]+gg+(?:[e3]+r*|[a4@]+)[sz]?\\b", "\\bf[a4@]gg+[o0]t+s?\\b", "\\bh[u*]+r[e3*]+n?s[o0*]hn"];

/** The rules, found again by their name. team: roles the words do not apply to; alert: private channel for the team. */
export const rules = (team, alert) => {
  const stop = (text) => ({ type: 1, metadata: { custom_message: text } }), tell = { type: 2, metadata: { channel_id: alert } }, out = { type: 3, metadata: { duration_seconds: HOUR } };
  const rule = (name, trigger_type, trigger_metadata, actions) => ({ name, event_type: 1, trigger_type, trigger_metadata, actions, enabled: true, exempt_roles: team.slice(0, 20), exempt_channels: [] });
  return [
    rule("OBI: hate, sex and threats", 1, { keyword_filter: WORDS, regex_patterns: PATTERNS, allow_list: [] }, [stop("This is not allowed here. You are timed out for 1 hour."), tell, out]),
    rule("OBI: invites to other servers", 1, { keyword_filter: [], regex_patterns: ["(?:discord(?:app)?\\.com/invite|discord\\.gg|dsc\\.gg)/[a-z0-9-]+"], allow_list: ["*discord.gg/fTryNxRzvh*"] }, [stop("Invites to other servers are not allowed here."), tell]),
    // Discord's own word lists cannot time out: the bot does that when it sees the block
    rule("OBI: slurs and sexual content", 4, { presets: [2, 3], allow_list: [] }, [stop("This is not allowed here."), tell]),
    rule("OBI: spam", 3, {}, [stop("This looks like spam."), tell]),
    rule("OBI: mass mentions", 5, { mention_total_limit: 5, mention_raid_protection_enabled: true }, [stop("Too many mentions."), tell, out]),
  ];
};
