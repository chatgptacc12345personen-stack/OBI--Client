package de.onyx.cosmetics;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/** The OBI Pass in the lobby: your level this season, what the next levels give, and what brings points. */
final class ObiPass {
    private ObiPass() {}

    private static final int DIM = 0xFFB4AEC6, ASH = 0xFF8F89A3, INK = 0xFFECE8F5;

    static void build(Consumer<AbstractWidget> add, float y, float h, Supplier<float[]> motion, Runnable close, Runnable market) {
        float x = Kit.WM - 410;
        add.accept(Kit.closeTap(x + 328, y + 12, motion, close));
        if (ObiShop.pass == null) {
            if (ObiSocial.signedIn()) add.accept(new Tap(x + 40, y + 396, 300, 58, ObiShop.busy ? "…" : ObiShop.on ? Ui.tr("Nochmal versuchen", "Try again") : Ui.tr("Konto verbinden", "Connect account"), motion, ObiMarket.primary(), ObiShop::connect));
            return;
        }
        add.accept(new Tap(x + 21, y + h - 128, 338, 48, Ui.tr("Credits ausgeben", "Spend credits"), motion, ObiMarket.primary(), market));
    }

    private static void bar(GuiGraphicsExtractor g, float x, float y, float w, float h, float part, float a) {
        int acc = Ui.accent();
        Kit.fill(g, x, y, w, h, h / 2f, Kit.al(0x24FFFFFF, a));
        float f = w * Math.max(0f, Math.min(1f, part));
        if (f > 0.5f) Kit.fillH(g, x, y, Math.max(f, h), h, h / 2f, Kit.al(0xFF000000 | acc, a), Kit.al(0xFF000000 | Ui.light(acc, 0.45f), a));
    }

    private static String task(ObiShop.Task t) {
        return switch (t.k()) {
            case "dplay" -> Ui.tr(t.of() + " Minuten spielen", "Play " + t.of() + " minutes");
            case "dwear" -> Ui.tr(t.of() + " Minuten mit Cosmetic spielen", "Play " + t.of() + " minutes with a cosmetic");
            case "wdays" -> Ui.tr("An " + t.of() + " Tagen spielen", "Play on " + t.of() + " days");
            case "wplay" -> Ui.tr(t.of() / 60 + " Stunden spielen", "Play " + t.of() / 60 + " hours");
            case "wparty" -> Ui.tr(t.of() + " Minuten in der Party", "Play " + t.of() + " minutes in a party");
            default -> Ui.tr("Bitte OBI aktualisieren", "Please update OBI");
        };
    }

    static void draw(GuiGraphicsExtractor g, float y, float h, float[] m) {
        float x = Kit.WM - 410 + m[1], a = m[0];
        int acc = Ui.accent(), hi = 0xFF000000 | Ui.light(acc, 0.4f);
        Kit.panel(g, x, y, 380, h, 30, a);
        Kit.spaced(g, "OBI PASS", x + 24, y + 31, 13, 2.2f, Kit.al(0xFF9A94AD, a));
        ObiShop.Pass p = ObiShop.pass;
        if (p == null) {
            Kit.icon(g, "star", x + 190, y + 120, 64, Kit.al(hi, a));
            Kit.textC(g, Ui.d(Ui.tr("Spielen lohnt sich", "Playing pays off")), x + 190, y + 190, 19, Kit.al(INK, a));
            lines(g, ObiSocial.signedIn()
                ? Ui.tr("Sammle Punkte durch Spielzeit und Aufgaben. Jedes Level bringt dir Credits. Dafür meldet sich OBI mit deinem Minecraft-Namen am OBI-Server an und zählt dort deine Spielminuten.",
                    "Collect points by playing and with tasks. Every level gives you credits. For this, OBI signs in to the OBI server with your Minecraft name and counts your minutes there.")
                : Ui.tr("Den Pass gibt es nur, wenn du mit deinem Microsoft-Konto angemeldet bist.", "The pass needs you to be signed in with your Microsoft account."), x + 190, y + 226, 14, DIM, a);
            Kit.textC(g, Ui.t(ObiShop.saying()), x + 190, y + 486, 13.5f, Kit.al(0xFFFF9D9D, a));
            return;
        }
        int lv = p.level(), max = p.rewards().length;
        long left = Math.max(0, p.ends() - System.currentTimeMillis()), days = left / 86_400_000L;
        // level
        Kit.fill(g, x + 21, y + 60, 338, 132, 24, Kit.al(Kit.acc(0x24), a));
        Kit.ring(g, x + 21, y + 60, 338, 132, 24, 1f, Kit.al(Kit.acc(0x70), a), Kit.al(Kit.acc(0x40), a));
        Kit.text(g, Ui.d("Level " + lv), x + 42, y + 94, 25, Kit.al(0xFFFFFFFF, a));
        Kit.textR(g, Ui.t(Ui.tr("von ", "of ") + max), x + 338, y + 97, 14, Kit.al(DIM, a));
        bar(g, x + 42, y + 121, 296, 10, lv >= max ? 1f : (p.xp() % p.per()) / (float) p.per(), a);
        Kit.text(g, Ui.t(lv >= max ? Ui.tr("Alles geschafft", "All done") : p.xp() % p.per() + " / " + p.per() + Ui.tr(" Punkte", " points")), x + 42, y + 155, 13, Kit.al(DIM, a));
        Kit.textR(g, Ui.t("Season " + p.season() + " · " + (days > 0 ? Ui.tr("noch " + days + (days == 1 ? " Tag" : " Tage"), days + (days == 1 ? " day" : " days") + " left") : Ui.tr("endet heute", "ends today"))), x + 338, y + 155, 13, Kit.al(DIM, a));
        // what the next levels give
        Kit.spaced(g, Ui.tr("BELOHNUNGEN", "REWARDS"), x + 24, y + 222, 12.5f, 2.2f, Kit.al(0xFF9A94AD, a));
        int from = Math.max(0, Math.min(max - 5, lv - 1));
        for (int i = 0; i < 5 && from + i < max; i++) {
            int n = from + i + 1;
            boolean got = n <= lv, next = n == lv + 1, big = p.rewards()[n - 1] >= 20;
            float bx = x + 21 + i * 69f, by = y + 242;
            Kit.field(g, bx, by, 62, 96, 18, a, 0f, next ? 1f : 0f);
            Kit.textC(g, Ui.t(String.valueOf(n)), bx + 31, by + 18, 12.5f, Kit.al(next ? hi : ASH, a));
            float k = got ? a * 0.45f : a;
            ObiMarket.coin(g, bx + 31, by + 46, big ? 28 : 22, k);
            Kit.textC(g, Ui.b("+" + p.rewards()[n - 1]), bx + 31, by + 77, 14, Kit.al(INK, k));
        }
        // tasks
        float ty = y + 372;
        String head = "";
        for (ObiShop.Task t : p.tasks()) {
            String hd = t.k().startsWith("d") ? Ui.tr("HEUTE", "TODAY") : Ui.tr("DIESE WOCHE", "THIS WEEK");
            if (!hd.equals(head)) {
                Kit.spaced(g, head = hd, x + 24, ty, 12.5f, 2.2f, Kit.al(0xFF9A94AD, a));
                if (hd.equals(Ui.tr("HEUTE", "TODAY"))) Kit.textR(g, Ui.t(Ui.tr("Spielzeit ", "played ") + Math.min(p.today(), p.cap()) + " / " + p.cap() + " min"), x + 356, ty, 12, Kit.al(ASH, a));
                ty += 20;
            }
            boolean done = t.n() >= t.of();
            Kit.field(g, x + 21, ty, 338, 58, 18, a, 0f, done ? 0.6f : 0f);
            Kit.text(g, Kit.fit(task(t), 238, 14, false), x + 38, ty + 21, 14, Kit.al(done ? DIM : INK, a));
            Kit.textR(g, Ui.b(done ? Ui.tr("Geschafft", "Done") : "+" + t.xp()), x + 342, ty + 21, 13, Kit.al(hi, a));
            boolean hours = t.k().equals("wplay");
            bar(g, x + 38, ty + 39, 230, 6, t.n() / (float) t.of(), a);
            Kit.textR(g, Ui.t(hours ? Kit.num(t.n() / 60.0, 1) + " / " + t.of() / 60 + " h" : t.n() + " / " + t.of()), x + 342, ty + 42, 12, Kit.al(ASH, a));
            ty += 65;
            if (t == p.tasks().get(p.tasks().size() - 1) || !p.tasks().get(p.tasks().indexOf(t) + 1).k().startsWith(t.k().substring(0, 1))) ty += 18;
        }
        Kit.textC(g, Ui.t(Ui.tr("1 Minute spielen = 1 Punkt, bis " + p.cap() + " am Tag", "1 minute of play = 1 point, up to " + p.cap() + " a day")), x + 190, y + h - 156, 12.5f, Kit.al(ASH, a));
        ObiMarket.coin(g, x + 150 - Kit.width(Ui.b(ObiShop.num(ObiShop.tokens)), 15) / 2f, y + h - 42, 18, a);
        Kit.text(g, Ui.b(ObiShop.num(ObiShop.tokens) + " Credits"), x + 168 - Kit.width(Ui.b(ObiShop.num(ObiShop.tokens)), 15) / 2f, y + h - 42, 15, Kit.al(INK, a));
    }

    private static void lines(GuiGraphicsExtractor g, String s, float cx, float y, float px, int c, float a) {
        List<String> l = ObiNews.wrap(s, 316, px, 8);
        for (int i = 0; i < l.size(); i++) Kit.textC(g, Ui.t(l.get(i)), cx, y + i * px * 1.55f, px, Kit.al(c, a));
    }
}
