package de.onyx.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

/**
 * News in the lobby: Mojang's own list of new Minecraft versions and snapshots (the one the official launcher
 * shows, asked once when the panel opens) and what is new in the OBI Client (comes with the mod).
 */
final class ObiNews {
    private ObiNews() {}

    private static final String FEED = "https://launchercontent.mojang.com/v2/javaPatchNotes.json";

    /** kind: obi, release or snapshot. */
    record Item(String kind, String title, String date, String text) {}

    static List<Item> items;
    private static boolean busy, failed;
    private static int from;

    private static void load(Runnable reinit) {
        if (busy || items != null && !failed) return;
        busy = true;
        Minecraft mc = Minecraft.getInstance();
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
        http.sendAsync(HttpRequest.newBuilder(URI.create(FEED)).timeout(Duration.ofSeconds(15)).header("user-agent", "OBI-Client").build(), HttpResponse.BodyHandlers.ofString()).handle((r, e) -> {
            List<Item> out = new ArrayList<>();
            try {
                if (e == null && r.statusCode() == 200 && r.body().length() < 4_000_000) {
                    for (JsonElement el : JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("entries")) {
                        JsonObject o = el.getAsJsonObject();
                        out.add(new Item(str(o, "type").equals("release") ? "release" : "snapshot", str(o, "title"), str(o, "date"), str(o, "shortText").replaceAll("\\s+", " ").strip()));
                    }
                }
            } catch (RuntimeException x) {
                OnyxCosmetics.LOG.warn("OBI news: {}", x.toString());
            }
            mc.execute(() -> {
                busy = false;
                failed = out.isEmpty();
                out.sort(Comparator.comparing(Item::date).reversed());
                List<Item> all = new ArrayList<>(out.subList(0, Math.min(14, out.size())));
                all.addAll(own());
                all.sort(Comparator.comparing((Item i) -> i.date().substring(0, Math.min(10, i.date().length()))).reversed());
                items = all;
                reinit.run();
            });
            return null;
        });
    }

    private static List<Item> own() {
        List<Item> out = new ArrayList<>();
        try (var in = ObiNews.class.getResourceAsStream("/assets/obi/news.json")) {
            String l = Ui.de() ? "de" : "en";
            for (JsonElement el : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonArray()) {
                JsonObject o = el.getAsJsonObject();
                out.add(new Item("obi", "OBI " + str(o, "version") + ": " + str(o.getAsJsonObject("title"), l), str(o, "date"), str(o.getAsJsonObject("text"), l)));
            }
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI news: {}", e.toString());
        }
        return out;
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : "";
    }

    private static String when(String date) {
        try {
            LocalDate d = date.length() > 10 ? OffsetDateTime.parse(date).toLocalDate() : LocalDate.parse(date);
            return d.format(DateTimeFormatter.ofPattern(Ui.de() ? "dd.MM.yyyy" : "yyyy-MM-dd"));
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** Breaks a text into at most n lines of width w. */
    static List<String> wrap(String s, float w, float px, int n) {
        List<String> out = new ArrayList<>();
        String line = "";
        for (String word : s.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (Kit.width(Ui.t(next), px) <= w || line.isEmpty()) {
                line = next;
                continue;
            }
            if (out.size() == n - 1) {
                while (line.contains(" ") && Kit.width(Ui.t(line + " …"), px) > w) line = line.substring(0, line.lastIndexOf(' '));
                out.add(line + " …");
                return out;
            }
            out.add(line);
            line = word;
        }
        if (!line.isEmpty()) out.add(line);
        return out;
    }

    private static final float ROW = 142;

    static void build(Consumer<AbstractWidget> add, float y, float h, Supplier<float[]> motion, Runnable close, Runnable reinit) {
        float x = Kit.WM - 410;
        add.accept(Kit.closeTap(x + 328, y + 12, motion, close));
        load(reinit);
        if (items == null) return;
        int rows = Math.max(1, (int) ((h - 76) / ROW));
        from = Math.max(0, Math.min(from, items.size() - rows));
        for (int i = 0; i < rows && from + i < items.size(); i++) {
            Item it = items.get(from + i);
            List<String> lines = wrap(it.text(), 304, 13, 3);
            Tap t = new Tap(x + 21, y + 60 + i * ROW, 338, ROW - 8, it.title(), motion, (g, b, bx, by, w, hh, a) -> {
                boolean obi = it.kind().equals("obi");
                Kit.field(g, bx, by, w, hh, 22, a, b.hover, obi ? 0.6f : 0f);
                String k = obi ? "OBI" : it.kind().equals("release") ? "RELEASE" : "SNAPSHOT";
                float kw = Kit.width(Ui.b(k), 10.5f) + 18;
                int c = obi ? 0xFF000000 | Ui.light(Ui.accent(), 0.3f) : it.kind().equals("release") ? 0xFF86D9A6 : 0xFFFFC97A;
                Kit.fill(g, bx + 16, by + 14, kw, 20, 10, Kit.al(c & 0xFFFFFF | 0x2C000000, a));
                Kit.text(g, Ui.b(k), bx + 25, by + 24, 10.5f, Kit.al(c, a));
                Kit.textR(g, Ui.t(when(it.date())), bx + w - 16, by + 24, 12, Kit.al(0xFF8F89A3, a));
                Kit.text(g, Kit.fit(it.title(), w - 32, 15, true), bx + 16, by + 52, 15, Kit.al(0xFFECE8F5, a));
                for (int l = 0; l < lines.size(); l++) Kit.text(g, Ui.t(lines.get(l)), bx + 16, by + 77 + l * 19, 13, Kit.al(0xFFB4AEC6, a));
            }, () -> {}).plain();
            t.wheel = v -> {
                from -= v;
                reinit.run();
            };
            add.accept(t);
        }
        if (items.size() > rows) Kit.pager(add, x + 222, y + 16, rows, motion, d -> {
            from += d;
            reinit.run();
        });
    }

    static void draw(GuiGraphicsExtractor g, float y, float h, float[] m) {
        float x = Kit.WM - 410 + m[1], a = m[0];
        Kit.panel(g, x, y, 380, h, 30, a);
        Kit.spaced(g, "NEWS", x + 24, y + 31, 13, 2.2f, Kit.al(0xFF9A94AD, a));
        if (items == null) Kit.text(g, Ui.t(Ui.tr("Lädt …", "Loading …")), x + 24, y + 80, 14, Kit.al(0xFF8F89A3, a));
        else if (failed) Kit.textC(g, Ui.t(Ui.tr("Minecraft-News gerade nicht erreichbar.", "Minecraft news can't be reached right now.")), x + 190, y + h - 20, 12.5f, Kit.al(0xFF8F89A3, a));
    }
}
