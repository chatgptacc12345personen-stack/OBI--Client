// The rules of friends and parties, without any network: tested by tests/social.test.ts, run by the Hub object.
// Players are Minecraft uuids (32 hex). Names and skins are never stored: every client asks Mojang itself.
export const MAX_PARTY = 4, MAX_FRIENDS = 300;
export const isId = (x) => typeof x === "string" && /^[0-9a-f]{32}$/.test(x);

/** Roles the OBI team gives to Minecraft accounts. The inventor may appoint others, nobody else. */
export const ROLES = ["erfinder", "beta"];
export function mayAppoint(mine, theirs, role) {
  return mine === "erfinder" && theirs !== "erfinder" && (role === "" || (ROLES.includes(role) && role !== "erfinder"));
}

/** What somebody wears, cleaned: only things from the OBI wardrobe that are free or his, one per place, as {SLOT: id}. */
export function cleanLook(look, catalog, owned = [], premium = false) {
  const out = {}, has = new Set(owned);
  if (!look || typeof look !== "object" || Array.isArray(look)) return out;
  for (const [slot, id] of Object.entries(look).slice(0, 20)) {
    const key = `${slot}/${id}`, price = typeof id === "string" && Object.hasOwn(catalog.items, key) ? catalog.items[key] : "";
    if (price && (price[0] === "f" || has.has(key) || (premium && price[0] === "p"))) out[slot] = id;
  }
  return out;
}

export class SocialError extends Error {
  constructor(code) { super(code); this.code = code; }
}

/** Where somebody plays, cleaned: private addresses never leave (only "LAN"). */
export function cleanStatus(s) {
  const mode = ["menu", "single", "multi", "realm", "party", "launcher"].includes(s?.mode) ? s.mode : "menu";
  let server = "";
  if (mode === "multi" && typeof s.server === "string") {
    server = s.server.toLowerCase().trim().replace(/[^a-z0-9.:_-]/g, "").slice(0, 80);
    const host = server.split(":")[0];
    if (/^(localhost|.*\.local|10\..*|127\..*|192\.168\..*|169\.254\..*|172\.(1[6-9]|2\d|3[01])\..*)$/.test(host) || !host.includes(".")) server = server ? "LAN" : "";
  }
  return { mode, server };
}

/** db: { friends(id) ids he lists (own or Microsoft), lists(a,b), own(a,b,on), ownBy(id) who added him, setMs(id, ids), blocked(a,b), block(a,b,on), party(pid), partyOf(id), saveParty(p), dropParty(pid), invites(id), invite(pid,id,from), uninvite(pid,id) }
 *  live: { status(id) → null or {mode, server, game} } */
export class Social {
  constructor(db, live, random) { this.db = db; this.live = live; this.random = random; }

  friends(a, b) {
    return a !== b && this.db.lists(a, b) && this.db.lists(b, a) && !this.db.blocked(a, b) && !this.db.blocked(b, a);
  }

  state(id) {
    const friends = [], pending = [];
    for (const f of this.db.friends(id)) {
      if (this.friends(id, f.id)) {
        const s = this.live.status(f.id);
        friends.push({ id: f.id, obi: true, online: !!s, game: !!s?.game, mode: s?.mode || "", server: s?.server || "", v: s?.v || "" });
      } else if (f.own) pending.push(f.id);
    }
    const requests = this.db.ownBy(id).filter((a) => !this.db.lists(id, a) && !this.db.blocked(id, a) && !this.db.blocked(a, id));
    const p = this.db.partyOf(id);
    return {
      t: "state", me: id, friends, pending, requests,
      invites: this.db.invites(id).filter((i) => this.db.party(i.pid)).map((i) => ({ party: i.pid, from: i.from })),
      party: p ? { id: p.id, leader: p.leader, members: p.members, host: p.host || null } : null,
    };
  }

  /** Runs an action; returns the ids whose view may have changed. */
  act(id, m) {
    const db = this.db, p = db.partyOf(id), other = m.id;
    const need = (ok, code) => { if (!ok) throw new SocialError(code); };
    const touched = new Set([id]);
    const everyone = (x) => x && x.members.forEach((y) => touched.add(y));
    switch (m.t) {
      case "ms":
        db.setMs(id, (Array.isArray(m.ids) ? m.ids : []).filter((x) => isId(x) && x !== id).slice(0, MAX_FRIENDS));
        db.friends(id).forEach((f) => touched.add(f.id));
        break;
      case "add":
        need(isId(other) && other !== id, "bad_request");
        need(db.friends(id).length < MAX_FRIENDS, "too_many");
        need(!db.blocked(other, id), "not_found");
        db.block(id, other, false);
        db.own(id, other, true);
        touched.add(other);
        break;
      case "remove":
        need(isId(other), "bad_request");
        db.own(id, other, false);
        db.own(other, id, false); // also refuses a request
        touched.add(other);
        break;
      case "block":
        need(isId(other) && other !== id, "bad_request");
        db.own(id, other, false);
        db.own(other, id, false);
        db.block(id, other, true);
        if (p && p.leader === id && p.members.includes(other)) this.out(p, other, touched);
        touched.add(other);
        break;
      case "invite": {
        need(isId(other) && this.friends(id, other), "not_friends");
        need(this.live.status(id)?.game, "start_first");
        need(this.live.status(other)?.game, "not_in_obi");
        need(!p || p.leader === id, "not_leader");
        let party = p;
        if (!party) db.saveParty((party = { id: this.random(), leader: id, members: [id], host: null }));
        need(!party.members.includes(other), "already_in");
        need(party.members.length < MAX_PARTY, "party_full");
        db.invite(party.id, other, id);
        everyone(party);
        touched.add(other);
        break;
      }
      case "join": {
        const inv = db.invites(id).find((i) => i.pid === m.party), party = inv && db.party(inv.pid);
        need(party, "not_found");
        need(party.members.length < MAX_PARTY, "party_full");
        if (p) this.out(p, id, touched);
        party.members.push(id);
        db.saveParty(party);
        db.uninvite(party.id, id);
        everyone(party);
        break;
      }
      case "refuse":
        db.uninvite(String(m.party), id);
        break;
      case "leave":
        if (p) this.out(p, id, touched);
        break;
      case "kick":
        need(p && p.leader === id && other !== id && p.members.includes(other), "not_leader");
        this.out(p, other, touched);
        break;
      case "world":
        // the leader's world: opens for the party, or closes again
        need(p, "no_party");
        if (m.open) {
          need(p.leader === id, "not_leader");
          p.host = { id, room: this.random(), name: "" };
        } else if (p.host?.id === id) p.host = null;
        db.saveParty(p);
        everyone(p);
        break;
      default:
        throw new SocialError("bad_request");
    }
    return touched;
  }

  /** Somebody goes: a new leader takes over, a party of one ends. */
  out(p, id, touched) {
    p.members.forEach((x) => touched.add(x));
    p.members = p.members.filter((x) => x !== id);
    if (p.host?.id === id) p.host = null;
    if (p.leader === id) p.leader = p.members[0];
    if (p.members.length < 2) this.db.dropParty(p.id);
    else this.db.saveParty(p);
  }

  /** The game closed and did not come back. */
  gone(id) {
    const touched = new Set([id]), p = this.db.partyOf(id);
    if (p) this.out(p, id, touched);
    return touched;
  }

  /** Friends who see a change of status. */
  watchers(id) {
    return this.db.friends(id).map((f) => f.id).filter((f) => this.friends(id, f));
  }
}
