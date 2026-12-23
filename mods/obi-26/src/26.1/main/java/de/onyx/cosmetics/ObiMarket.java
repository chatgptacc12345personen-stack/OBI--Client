package de.onyx.cosmetics;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The market in the lobby: your credits, the credit packs and codes. Buying happens on the OBI website,
 * which gives a code that is redeemed here. */
final class ObiMarket {
    private ObiMarket() {}

    /** The OBI website; only its own pages are opened. */
    static final String SITE = "https://obi-client.obiclient.workers.dev/";

    /** Opens a page of the OBI website in the normal browser. */
    static void site(String page) {
        try {
            net.minecraft.util.Util.getPlatform().openUri(java.net.URI.create(SITE + page));
        } catch (RuntimeException e) {
            OnyxCosmetics.LOG.warn("OBI: could not open the website: {}", e.toString());
        }
    }

    private static String code = "";
    private static Input field;

    static void build(Consumer<AbstractWidget> add, float y, float h, Supplier<float[]> motion, Runnable close) {
        float x = Kit.WM - 410;
        add.accept(Kit.closeTap(x + 328, y + 12, motion, close));
        field = null;
        if (!ObiShop.known) {
            if (ObiSocial.signedIn()) add.accept(new Tap(x + 40, y + 372, 300, 58, ObiShop.busy ? "…" : Ui.tr("Konto verbinden", "Connect account"), motion, primary(), ObiShop::connect));
            return;
        }
        for (int i = 0; i < ObiShop.PACKS.size(); i++) {
            ObiShop.Pack p = ObiShop.PACKS.get(i);
            add.accept(new Tap(x + 21, y + 206 + i * 82, 338, 70, ObiShop.num(p.tokens()) + " Credits", motion, (g, b, bx, by, w, hh, a) -> {
                Kit.field(g, bx, by, w, hh, 20, a, b.hover * 0.4f, 0f);
                coin(g, bx + 30, by + hh / 2f, 22, a);
                Kit.text(g, Ui.b(b.getMessage().getString()), bx + 52, by + hh / 2f, 15.5f, Kit.al(0xFFECE8F5, a));
                Kit.textR(g, Ui.t(ObiShop.euro(p.cents())), bx + w - 44, by + hh / 2f, 14.5f, Kit.al(0xFFB4AEC6, a));
                Kit.icon(g, "globe", bx + w - 24, by + hh / 2f, 14, Kit.al(b.hover > 0.5f ? 0xFFECE8F5 : 0xFF8F89A3, a));
            }, () -> site("kauf.html?was=t" + p.tokens())));
        }
        Input f = new Input(x + 21, y + 606, 338, 48, Ui.tr("Dein Code", "Your code"), code, 128, motion, s -> code = s, ObiMarket::redeem);
        field = f;
        add.accept(f);
        add.accept(new Tap(x + 21, y + 666, 338, 48, ObiShop.busy ? "…" : Ui.tr("Einlösen", "Redeem"), motion, primary(), ObiMarket::redeem));
    }

    private static void redeem() {
        if (code.isBlank() || ObiShop.busy) return;
        ObiShop.redeem(code);
        code = "";
        if (field != null) field.set("");
    }

    /** A button in the accent colour. */
    static Tap.Paint primary() {
        return (g, b, x, y, w, h, a) -> accent(g, b.getMessage().getString(), x, y, w, h, b.hover, a);
    }

    static void accent(GuiGraphicsExtractor g, String s, float x, float y, float w, float h, float hover, float a) {
        int acc = Ui.accent();
        float r = Math.min(20, h / 2f);
        Kit.glow(g, x + 4, y + 6, w - 8, h - 6, r, 12, Kit.al(0x50000000 | acc, a * (0.6f + 0.4f * hover)));
        Kit.fillD(g, x, y, w, h, r, Kit.al(0xFF000000 | Ui.light(acc, 0.5f), a), Kit.al(0xFF000000 | Ui.light(acc, 0.2f + 0.1f * hover), a), Kit.al(0xFF000000 | acc, a));
        Kit.textC(g, Ui.b(s), x + w / 2f, y + h / 2f, h > 50 ? 16 : 14, Kit.al(0xFF1A0F2E, a));
    }

    /** A little coin. */
    static void coin(GuiGraphicsExtractor g, float cx, float cy, float s, float a) {
        int acc = Ui.accent();
        Kit.fillD(g, cx - s / 2f, cy - s / 2f, s, s, s / 2f, Kit.al(0xFF000000 | Ui.light(acc, 0.6f), a), Kit.al(0xFF000000 | Ui.light(acc, 0.25f), a), Kit.al(0xFF000000 | acc, a));
        float k = s * 0.5f;
        Kit.ring(g, cx - k / 2f, cy - k / 2f, k, k, k * 0.3f, Math.max(1f, s * 0.09f), Kit.al(0xFF1A0F2E, a), Kit.al(0xFF1A0F2E, a));
    }

    /** On a card in the wardrobe: what it costs, when it is not yours. */
    static void tag(GuiGraphicsExtractor g, de.onyx.cosmetics.wear.Wear w, float right, float top, float a) {
        if (w == null || ObiShop.may(w)) return;
        var t = Ui.b(ObiShop.num(ObiShop.price(w)));
        float tw = Kit.width(t, 10.5f) + 28, x = right - tw;
        Kit.fill(g, x, top, tw, 20, 10, Kit.al(0xD0120E1A, a));
        coin(g, x + 11, top + 10, 12, a);
        Kit.text(g, t, x + 21, top + 10, 10.5f, Kit.al(0xFFECE8F5, a));
    }

    static void draw(GuiGraphicsExtractor g, float y, float h, float[] m) {
        float x = Kit.WM - 410 + m[1], a = m[0];
        Kit.panel(g, x, y, 380, h, 30, a);
        Kit.spaced(g, Ui.tr("MARKT", "MARKET"), x + 24, y + 31, 13, 2.2f, Kit.al(0xFF9A94AD, a));
        String say = ObiShop.saying();
        if (!ObiShop.known) {
            Kit.icon(g, "market", x + 190, y + 120, 64, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.3f), a));
            Kit.textC(g, Ui.d(Ui.tr("Dein Konto", "Your account")), x + 190, y + 190, 19, Kit.al(0xFFECE8F5, a));
            String s = ObiSocial.signedIn()
                ? Ui.tr("Damit deine Credits und Cosmetics dir gehören, meldet sich OBI mit deinem Minecraft-Namen am OBI-Server an, nie mit deinem Passwort. Für den OBI Pass zählt der Server deine Spielminuten.",
                    "So that your credits and cosmetics are yours, OBI signs in to the OBI server with your Minecraft name, never with your password. For the OBI Pass the server counts your minutes of play.")
                : Ui.tr("Den Markt gibt es nur, wenn du mit deinem Microsoft-Konto angemeldet bist.", "The market needs you to be signed in with your Microsoft account.");
            lines(g, s, x + 190, y + 226, 14, 0xFFB4AEC6, a);
            Kit.textC(g, Ui.t(say), x + 190, y + 462, 13.5f, Kit.al(0xFFFF9D9D, a));
            return;
        }
        // credits
        int acc = Ui.accent();
        Kit.fill(g, x + 21, y + 60, 338, 88, 24, Kit.al(Kit.acc(0x24), a));
        Kit.ring(g, x + 21, y + 60, 338, 88, 24, 1f, Kit.al(Kit.acc(0x70), a), Kit.al(Kit.acc(0x40), a));
        coin(g, x + 66, y + 104, 44, a);
        Kit.text(g, Ui.d(ObiShop.num(ObiShop.tokens)), x + 104, y + 94, 24, Kit.al(0xFFFFFFFF, a));
        Kit.text(g, Ui.t(Ui.tr("Credits auf deinem Konto", "credits on your account")), x + 104, y + 122, 13, Kit.al(0xFFB4AEC6, a));
        Kit.spaced(g, "CREDITS", x + 24, y + 182, 12.5f, 2.2f, Kit.al(0xFF9A94AD, a));
        Kit.textR(g, Ui.t(Ui.tr("Kaufen auf der OBI-Webseite", "Buy on the OBI website")), x + 356, y + 182, 12, Kit.al(0xFF8F89A3, a));
        Kit.spaced(g, Ui.tr("CODE EINLÖSEN", "REDEEM A CODE"), x + 24, y + 580, 12.5f, 2.2f, Kit.al(0xFF9A94AD, a));
        Kit.textC(g, Ui.b(say), x + 190, y + 740, 14, Kit.al(0xFF000000 | Ui.light(acc, 0.45f), a));
        lines(g, Ui.tr("Deine Cosmetics sehen nur Spieler mit OBI. OBI ist kein offizielles Minecraft-Produkt und nicht von Mojang oder Microsoft genehmigt.",
            "Only players with OBI see your cosmetics. OBI is not an official Minecraft product and not approved by Mojang or Microsoft."), x + 190, y + h - 66, 12, 0xFF77718A, a);
    }

    private static void lines(GuiGraphicsExtractor g, String s, float cx, float y, float px, int c, float a) {
        List<String> l = ObiNews.wrap(s, 316, px, 7);
        for (int i = 0; i < l.size(); i++) Kit.textC(g, Ui.t(l.get(i)), cx, y + i * px * 1.55f, px, Kit.al(c, a));
    }
}
