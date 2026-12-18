package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The friends list at the right of the lobby (who is online, what they play, party), and the card your player stands on. */
final class ObiFriends {
    private ObiFriends() {}

    private enum Kind { INVITE, REQUEST, MS_REQUEST, FRIEND, PENDING }

    private record Row(Kind kind, String id, ObiSocial.Friend f, String party) {}

    /** What the list was built from (ObiSocial.version). */
    static int built = -1;
    private static int from;
    /** The friend that was clicked: his row shows what you can do. */
    static String open = "";
    private static String typed = "", sure;
    private static long sureUntil;
    private static Input field;
    private static final float ROW = 64;

    private static List<Row> rows() {
        List<Row> out = new ArrayList<>();
        for (ObiSocial.Invite i : ObiSocial.invites) out.add(new Row(Kind.INVITE, i.from(), null, i.party()));
        for (String r : ObiSocial.requests) out.add(new Row(Kind.REQUEST, r, null, null));
        for (String r : ObiSocial.msRequests) if (!ObiSocial.requests.contains(r)) out.add(new Row(Kind.MS_REQUEST, r, null, null));
        for (ObiSocial.Friend f : ObiSocial.all()) out.add(new Row(Kind.FRIEND, f.id(), f, null));
        for (String r : ObiSocial.pending) out.add(new Row(Kind.PENDING, r, null, null));
        return out;
    }

    /** Height of what sits at the bottom: the party, and the Microsoft switch. */
    private static float foot() {
        return 40 + (ObiSocial.party != null ? 74 : 0) + (Boolean.FALSE.equals(ObiSocial.msOn) ? 56 : 0);
    }

    static void build(Consumer<AbstractWidget> add, Screen sc, float y, float h, Supplier<float[]> motion, Runnable close, Runnable reinit, Runnable join) {
        float x = Kit.WM - 410;
        built = ObiSocial.version;
        boolean focused = field != null && field.isFocused();
        field = null;
        add.accept(Kit.closeTap(x + 328, y + 12, motion, close));
        if (!ObiSocial.on) {
            if (ObiSocial.signedIn()) add.accept(new Tap(x + 40, y + 372, 300, 58, Ui.tr("Freunde einschalten", "Switch friends on"), motion, primary(null), () -> {
                ObiSocial.set(true);
                reinit.run();
            }));
            return;
        }
        // add somebody by name
        Input f = new Input(x + 21, y + 60, 284, 48, Ui.tr("Microsoft-Freund hinzufügen …", "Add a Microsoft friend …"), typed, 16, motion, s -> typed = s, ObiFriends::addTyped);
        field = f;
        add.accept(f);
        if (focused) sc.setFocused(f);
        add.accept(new Tap(x + 316, y + 64, 40, 40, Ui.tr("Hinzufügen", "Add"), motion, round("plus"), ObiFriends::addTyped));

        List<Row> all = rows();
        int n = Math.max(1, (int) ((h - 148 - foot()) / ROW));
        boolean wide = n > 1 && all.stream().anyMatch(ObiFriends::opened); // an open row takes two places
        from = Math.max(0, Math.min(from, all.size() + (wide ? 1 : 0) - n));
        for (int i = from, at = 0; i < all.size() && at < n; i++) {
            Row r = all.get(i);
            boolean big = n > 1 && opened(r);
            if (big && at + 2 > n) break;
            row(add, r, big, x + 21, y + 148 + at * ROW, motion, reinit, () -> {
                from -= 1;
                reinit.run();
            }, () -> {
                from += 1;
                reinit.run();
            });
            at += big ? 2 : 1;
        }
        if (all.size() + (wide ? 1 : 0) > n) Kit.pager(add, x + 222, y + 16, n, motion, d -> {
            from += d;
            reinit.run();
        });

        // bottom: party, Microsoft, off
        float by = y + h - foot();
        if (Boolean.FALSE.equals(ObiSocial.msOn)) {
            add.accept(new Tap(x + 21, by, 338, 46, Ui.tr("Microsoft-Freunde einschalten", "Switch Microsoft friends on"), motion, (g, b, bx, yy, w, hh, a) -> {
                Kit.field(g, bx, yy, w, hh, 20, a, b.hover, 0f);
                Kit.icon(g, "globe", bx + 26, yy + hh / 2f, 18, Kit.al(0xFFB4AEC6, a));
                Kit.text(g, Ui.t(b.getMessage().getString()), bx + 46, yy + hh / 2f, 14, Kit.al(Soft.mix(0xFFB4AEC6, 0xFFFFFFFF, b.hover), a));
            }, ObiSocial::msEnable));
            by += 56;
        }
        if (ObiSocial.party != null) {
            var host = ObiSocial.party.host();
            boolean canJoin = host != null && !host.id().equals(ObiSocial.me);
            if (canJoin) add.accept(new Tap(x + 180, by + 12, 88, 40, Ui.tr("Beitreten", "Join"), motion, primary(null), join));
            add.accept(new Tap(x + 276, by + 12, 70, 40, Ui.tr("Verlassen", "Leave"), motion, (g, b, bx, yy, w, hh, a) -> {
                Kit.field(g, bx, yy, w, hh, 18, a, b.hover, 0f);
                Kit.textC(g, Ui.t(b.getMessage().getString()), bx + w / 2f, yy + hh / 2f, 12.5f, Kit.al(Soft.mix(0xFFB4AEC6, 0xFFFFFFFF, b.hover), a));
            }, () -> ObiSocial.act("leave", null, null)));
        }
        add.accept(new Tap(x + 240, y + h - 36, 120, 26, Ui.tr("Ausschalten", "Switch off"), motion, (g, b, bx, yy, w, hh, a) ->
            Kit.textR(g, Ui.t(b.getMessage().getString()), bx + w - 6, yy + hh / 2f, 12, Kit.al(Soft.mix(0xFF77718A, 0xFFECE8F5, b.hover), a)), () -> {
            ObiSocial.set(false);
            reinit.run();
        }));
    }

    private static void addTyped() {
        if (typed.isBlank()) return;
        ObiSocial.addByName(typed);
        typed = "";
        if (field != null) field.set("");
    }

    /** A button in the accent colour. */
    private static Tap.Paint primary(String icon) {
        return (g, b, x, y, w, h, a) -> {
            int acc = Ui.accent();
            float r = Math.min(20, h / 2f);
            Kit.glow(g, x + 4, y + 6, w - 8, h - 6, r, 12, Kit.al(0x50000000 | acc, a * (0.6f + 0.4f * b.hover)));
            Kit.fillD(g, x, y, w, h, r, Kit.al(0xFF000000 | Ui.light(acc, 0.5f), a), Kit.al(0xFF000000 | Ui.light(acc, 0.2f + 0.1f * b.hover), a), Kit.al(0xFF000000 | acc, a));
            Kit.textC(g, Ui.b(b.getMessage().getString()), x + w / 2f, y + h / 2f, h > 50 ? 16 : 13, Kit.al(0xFF1A0F2E, a));
        };
    }

    private static Tap.Paint round(String icon) {
        return (g, b, x, y, w, h, a) -> {
            Kit.fill(g, x, y, w, h, w / 2f, Kit.al(Soft.mix(Kit.acc(0x40), Kit.acc(0x90), b.hover), a));
            Kit.icon(g, icon, x + w / 2f, y + h / 2f, w * 0.45f, Kit.al(0xFFFFFFFF, a));
        };
    }

    private static Tap.Paint quiet(String icon) {
        return (g, b, x, y, w, h, a) -> {
            Kit.fill(g, x, y, w, h, w / 2f, Kit.al(Soft.mix(0x0CFFFFFF, 0x24FFFFFF, b.hover), a));
            Kit.icon(g, icon, x + w / 2f, y + h / 2f, w * 0.42f, Kit.al(Soft.mix(0xFF8F89A3, 0xFFFFFFFF, b.hover), a));
        };
    }

    private static boolean sure(String id) {
        return id.equals(sure) && Kit.ms() < sureUntil;
    }

    private static boolean opened(Row r) {
        return r.kind() == Kind.FRIEND && r.id().equals(open);
    }

    private static void row(Consumer<AbstractWidget> add, Row r, boolean big, float x, float y, Supplier<float[]> motion, Runnable reinit, Runnable up, Runnable down) {
        // the buttons first, so they are asked before the row
        Runnable yes = switch (r.kind()) {
            case INVITE -> () -> ObiSocial.act("join", "party", r.party());
            case REQUEST -> () -> ObiSocial.act("add", "id", r.id());
            case MS_REQUEST -> () -> ObiSocial.msAnswer(r.id(), true);
            case FRIEND -> ObiSocial.canInvite(r.f()) ? () -> ObiSocial.invite(r.id()) : null;
            case PENDING -> null;
        };
        boolean kick = r.kind() == Kind.FRIEND && ObiSocial.inParty(r.id());
        boolean mayKick = kick && ObiSocial.party.leader().equals(ObiSocial.me);
        Runnable no = switch (r.kind()) {
            case INVITE -> () -> ObiSocial.act("refuse", "party", r.party());
            case MS_REQUEST -> () -> ObiSocial.msAnswer(r.id(), false);
            case REQUEST -> () -> ObiSocial.act("remove", "id", r.id());
            case PENDING -> () -> ObiSocial.remove(r.id());
            default -> kick && !mayKick ? null : () -> {
                if (!sure(r.id())) {
                    sure = r.id();
                    sureUntil = Kit.ms() + 3000;
                } else if (kick) ObiSocial.act("kick", "id", r.id());
                else ObiSocial.remove(r.id());
            };
        };
        float right = 338 - 46;
        if (no != null) {
            add.accept(new Tap(x + right, y + 12, 34, 34, Ui.tr("Entfernen", "Remove"), motion, quiet("close"), no));
            right -= 42;
        }
        if (yes != null) {
            add.accept(new Tap(x + right, y + 12, 34, 34, r.kind() == Kind.FRIEND ? Ui.tr("In die Party einladen", "Invite to the party") : Ui.tr("Annehmen", "Accept"), motion, round("plus"), yes));
            right -= 42;
        }
        float space = right + 34 - 66;
        String why = big ? ObiSocial.whyNot(r.f()) : null;
        if (big && why == null) add.accept(new Tap(x + 12, y + 66, 314, 44, Ui.tr("In Party einladen", "Invite to party"), motion, primary(null), () -> {
            ObiSocial.invite(r.id());
            open = "";
            reinit.run();
        }));
        Tap t = new Tap(x, y, 338, big ? 2 * ROW - 6 : ROW - 6, ObiSocial.person(r.id()).name, motion, (g, b, bx, by, w, h, a) -> {
            boolean here = r.kind() == Kind.FRIEND && ObiSocial.inParty(r.id()), ask = r.kind() == Kind.INVITE || r.kind() == Kind.REQUEST || r.kind() == Kind.MS_REQUEST;
            boolean online = r.f() != null && r.f().online(), obi = r.f() != null && r.f().game();
            Kit.field(g, bx, by, w, h, 22, a, b.hover, here || ask ? 0.6f : 0f);
            float dim = r.kind() == Kind.FRIEND && !online || r.kind() == Kind.PENDING ? 0.5f : 1f;
            Kit.face(g, r.id(), bx + 12, by + 10, 38, a * dim);
            if (online) {
                int c = obi ? 0xFF000000 | Ui.light(Ui.accent(), 0.3f) : 0xFF7BDCA0;
                Kit.fill(g, bx + 38, by + 37, 13, 13, 6.5f, Kit.al(0xFF15121D, a));
                Kit.fill(g, bx + 40, by + 39, 9, 9, 4.5f, Kit.al(c, a));
            }
            Kit.text(g, Kit.fit(ObiSocial.person(r.id()).name, space, 15.5f, true), bx + 62, by + 20, 15.5f, Kit.al(0xFFECE8F5, a * (0.5f + 0.5f * dim)));
            String sub = sure(r.id()) ? Ui.tr("Nochmal klicken zum Entfernen", "Click again to remove") : switch (r.kind()) {
                case INVITE -> Ui.tr("Lädt dich in die Party ein", "Invites you to the party");
                case REQUEST, MS_REQUEST -> Ui.tr("Möchte dein Freund sein", "Wants to be your friend");
                case PENDING -> Ui.tr("Anfrage verschickt", "Request sent");
                case FRIEND -> obi && r.f().v().isEmpty() ? Ui.tr("Braucht noch das Update", "Still needs the update") : here ? Ui.tr("In deiner Party · ", "In your party · ") + ObiSocial.doing(r.f()) : ObiSocial.doing(r.f());
            };
            int c = sure(r.id()) ? 0xFFFF9D9D : ask || here ? 0xFF000000 | Ui.light(Ui.accent(), 0.45f) : 0xFFA59FB9;
            Kit.text(g, Kit.fit(sub, space, 12.5f, false), bx + 62, by + 39, 12.5f, Kit.al(c, a));
            if (why != null) Kit.textC(g, Kit.fit(why, 314, 13, false), bx + w / 2f, by + 88, 13, Kit.al(0xFFB4AEC6, a));
        }, () -> {
            if (r.kind() != Kind.FRIEND) return;
            open = big ? "" : r.id();
            reinit.run();
        });
        if (r.kind() != Kind.FRIEND) t.plain();
        t.wheel = v -> (v > 0 ? up : down).run();
        add.accept(t);
    }

    static void draw(GuiGraphicsExtractor g, float y, float h, float[] m) {
        float x = Kit.WM - 410 + m[1], a = m[0];
        Kit.panel(g, x, y, 380, h, 30, a);
        Kit.spaced(g, Ui.tr("FREUNDE", "FRIENDS"), x + 24, y + 31, 13, 2.2f, Kit.al(0xFF9A94AD, a));
        if (!ObiSocial.on) {
            Kit.icon(g, "friends", x + 190, y + 120, 64, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.3f), a));
            Kit.textC(g, Ui.d(Ui.tr("Zusammen spielen", "Play together")), x + 190, y + 190, 19, Kit.al(0xFFECE8F5, a));
            String s = ObiSocial.signedIn()
                ? Ui.tr("Hier siehst du deine Microsoft-Freunde und holst sie in deine Party. Deine Freunde sehen dann, ob du online bist und wo du spielst. Dafür meldet sich OBI mit deinem Minecraft-Namen an, nie mit deinem Passwort.",
                    "See your Microsoft friends here and bring them into your party. Your friends then see whether you are online and where you play. OBI signs in with your Minecraft name for that, never with your password.")
                : Ui.tr("Freunde gehen nur, wenn du mit deinem Microsoft-Konto angemeldet bist.", "Friends need you to be signed in with your Microsoft account.");
            List<String> l = ObiNews.wrap(s, 310, 14, 7);
            for (int i = 0; i < l.size(); i++) Kit.textC(g, Ui.t(l.get(i)), x + 190, y + 226 + i * 22, 14, Kit.al(0xFFB4AEC6, a));
            return;
        }
        String say = ObiSocial.saying();
        Component line = Ui.t(!say.isEmpty() ? say : !ObiSocial.connected() ? Ui.tr("Verbinde mit OBI …", "Connecting to OBI …") : "");
        Kit.text(g, line, x + 28, y + 127, 13, Kit.al(say.isEmpty() ? 0xFF8F89A3 : 0xFF000000 | Ui.light(Ui.accent(), 0.45f), a));
        if (ObiSocial.connected() && rows().isEmpty()) {
            Kit.icon(g, "friends", x + 190, y + 240, 52, Kit.al(0xFF5F5A70, a));
            Kit.textC(g, Ui.t(Boolean.FALSE.equals(ObiSocial.msOn) ? Ui.tr("Microsoft-Freunde sind in deinem Konto aus.", "Microsoft friends are off in your account.") : Ui.tr("Noch keine Freunde. Gib oben einen Namen ein.", "No friends yet. Type a name above.")), x + 190, y + 300, 13.5f, Kit.al(0xFFA59FB9, a));
        }
        if (ObiSocial.party != null) {
            float by = y + h - foot() + (Boolean.FALSE.equals(ObiSocial.msOn) ? 56 : 0);
            Kit.fill(g, x + 21, by, 338, 64, 22, Kit.al(Kit.acc(0x24), a));
            Kit.ring(g, x + 21, by, 338, 64, 22, 1f, Kit.al(Kit.acc(0x70), a), Kit.al(Kit.acc(0x40), a));
            Kit.text(g, Ui.b("Party · " + ObiSocial.party.members().size() + "/4"), x + 40, by + 23, 15, Kit.al(0xFFECE8F5, a));
            var host = ObiSocial.party.host();
            boolean mine = ObiSocial.party.leader().equals(ObiSocial.me);
            String s = host != null ? Ui.tr("Welt ist offen", "World is open") : ObiSocial.party.members().size() < 2 ? Ui.tr("Warte auf Freunde", "Waiting for friends")
                : mine ? Ui.tr("Starte deine Welt", "Start your world") : Ui.tr("Warte auf die Welt", "Waiting for the world");
            Kit.text(g, Ui.t(s), x + 40, by + 43, 12.5f, Kit.al(0xFFB4AEC6, a));
        }
    }

    /** The card your player stands on. */
    static void card(GuiGraphicsExtractor g, Tap b, float x, float y, float w, float h, float a) {
        Kit.panel(g, x, y, w, h, 30, a);
        if (b.hover > 0.01f) Kit.fill(g, x, y, w, h, 30, Kit.al(0x0CFFFFFF, a * b.hover));
        String head, l1 = null, l2 = null;
        List<String> faces = new ArrayList<>();
        if (!ObiSocial.on) {
            head = Ui.tr("FREUNDE", "FRIENDS");
            l1 = Ui.tr("Freunde hinzufügen", "Add friends");
            l2 = Ui.tr("und zusammen spielen", "and play together");
        } else if (!ObiSocial.invites.isEmpty()) {
            head = Ui.tr("PARTY-EINLADUNG", "PARTY INVITATION");
            faces.add(ObiSocial.invites.get(0).from());
            l1 = ObiSocial.person(faces.get(0)).name;
            l2 = Ui.tr("lädt dich ein", "invites you");
        } else if (ObiSocial.party != null) {
            head = Ui.tr("DEINE PARTY · ", "YOUR PARTY · ") + ObiSocial.party.members().size() + "/4";
            for (String id : ObiSocial.party.members()) if (!id.equals(ObiSocial.me)) faces.add(id);
            if (faces.isEmpty()) l1 = Ui.tr("Einladung ist unterwegs", "Invitation is on its way");
        } else {
            for (ObiSocial.Friend f : ObiSocial.all()) if (f.online()) faces.add(f.id());
            head = Ui.tr("FREUNDE ONLINE", "FRIENDS ONLINE") + (faces.isEmpty() ? "" : " · " + faces.size());
            if (faces.isEmpty()) l1 = ObiSocial.connected() ? Ui.tr("Gerade ist niemand online", "Nobody is online right now") : Ui.tr("Verbinde mit OBI …", "Connecting to OBI …");
        }
        Kit.spaced(g, head, x + 24, y + 28, 12.5f, 2.2f, Kit.al(0xFF9A94AD, a));
        Kit.icon(g, "chevron", x + w - 30 + 3 * b.hover, y + 28, 18, Kit.al(Soft.mix(0xFF8F89A3, 0xFFFFFFFF, b.hover), a));
        int n = Math.min(l1 == null ? 3 : 1, faces.size());
        for (int i = 0; i < n; i++) {
            float fx = x + 24 + i * 132;
            Kit.face(g, faces.get(i), fx, y + 54, 42, a);
            if (l1 == null) Kit.text(g, Kit.fit(ObiSocial.person(faces.get(i)).name, 80, 13, true), fx + 50, y + 75, 13, Kit.al(0xFFECE8F5, a));
        }
        if (n == 0 && !ObiSocial.on) for (int i = 0; i < 3; i++) {
            Kit.fill(g, x + 24 + i * 46, y + 54, 38, 38, 19, Kit.al(0x14FFFFFF, a));
            Kit.icon(g, i == 2 ? "plus" : "user", x + 43 + i * 46, y + 73, 18, Kit.al(0xFF8F89A3, a));
        }
        if (l1 == null) return;
        float tx = x + 24 + (n > 0 ? 58 : !ObiSocial.on ? 152 : 0);
        Kit.text(g, l2 == null ? Ui.t(l1) : Ui.b(l1), tx, y + (l2 == null ? 72 : 64), 14.5f, Kit.al(0xFFECE8F5, a));
        if (l2 != null) Kit.text(g, Ui.t(l2), tx, y + 84, 13.5f, Kit.al(0xFFA59FB9, a));
    }
}
