package de.onyx.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.onyx.cosmetics.wear.Wear;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * What of the wardrobe is yours. Prices come with the mod (assets/obi/shop.json); tokens, Premium and what you
 * bought are kept by the OBI server, which charges by the same list. Off until you connect your account.
 */
final class ObiShop {
    private ObiShop() {}

    record Pack(int tokens, int cents) {}

    /** "f" free, "p400" with Premium, "t900" for tokens. */
    private static final Map<String, String> ITEMS = new HashMap<>();
    static final java.util.List<Pack> PACKS = new java.util.ArrayList<>();
    static int premiumCents;
    private static int bundle = 100, bundleMin, bundleMax = Integer.MAX_VALUE;

    static {
        try (var in = ObiShop.class.getResourceAsStream("/assets/obi/shop.json")) {
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            o.getAsJsonObject("items").entrySet().forEach(e -> ITEMS.put(e.getKey(), e.getValue().getAsString()));
            for (JsonElement p : o.getAsJsonArray("packs")) PACKS.add(new Pack(p.getAsJsonObject().get("tokens").getAsInt(), p.getAsJsonObject().get("cents").getAsInt()));
            premiumCents = o.get("premiumCents").getAsInt();
            bundle = o.get("bundle").getAsInt();
            bundleMin = o.get("bundleMin").getAsInt();
            bundleMax = o.get("bundleMax").getAsInt();
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI shop: {}", e.toString());
        }
    }

    /** Game tests may wear everything. */
    static boolean test;
    /** Goes up whenever something to see changed; what the panel was built from. */
    static int version, built;
    /** You chose to connect. */
    static boolean on;
    static boolean known, busy;
    static int tokens;
    static boolean premium;
    private static final Set<String> owned = new HashSet<>();

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "OBI shop");
        t.setDaemon(true);
        return t;
    });
    private static boolean loaded;
    private static String token, say = "";
    private static long sayUntil, sureUntil, nextTry;

    // ------------------------------------------------------------------ what is whose

    private static String key(Wear w) {
        return w.slot.name() + "/" + w.id;
    }

    /** May be worn: free, bought, or with Premium. An outfit: all of it. */
    static boolean may(Wear w) {
        if (test) return true;
        if (w.slot == Wear.Slot.SET) return w.pieces().stream().allMatch(ObiShop::may);
        String t = ITEMS.getOrDefault(key(w), "t0");
        return t.equals("f") || owned.contains(key(w)) || premium && t.startsWith("p");
    }

    /** Belongs to Premium and cannot be bought alone. */
    static boolean premiumOnly(Wear w) {
        return w.slot != Wear.Slot.SET && ITEMS.getOrDefault(key(w), "").startsWith("p");
    }

    /** Price in tokens for what is still missing. */
    static int price(Wear w) {
        if (w.slot != Wear.Slot.SET) return worth(w);
        int sum = 0;
        for (Wear p : w.pieces()) if (!may(p)) sum += worth(p);
        return Math.min(sum, Math.min(bundleMax, Math.max(bundleMin, (sum * bundle + 999) / 1000 * 10)));
    }

    private static int worth(Wear w) {
        String t = ITEMS.getOrDefault(key(w), "t0");
        return t.equals("f") ? 0 : Integer.parseInt(t.substring(1));
    }

    static String num(int n) {
        return String.format(Ui.tr("de", "en").equals("de") ? Locale.GERMANY : Locale.UK, "%,d", n);
    }

    static String euro(int cents) {
        String s = String.format(Locale.ROOT, "%d.%02d", cents / 100, cents % 100);
        return Ui.tr(s.replace('.', ',') + " €", "€" + s);
    }

    /** What so many tokens cost in money (the small pack, so never too little). */
    static int cents(int n) {
        return PACKS.isEmpty() ? 0 : Math.round(n * (float) PACKS.get(0).cents() / PACKS.get(0).tokens());
    }

    // ------------------------------------------------------------------ buying

    static void say(String s) {
        say = s;
        sayUntil = Kit.ms() + 5000;
    }

    static String saying() {
        return Kit.ms() < sayUntil ? say : "";
    }

    static void calm() {
        sureUntil = 0;
    }

    /** The line under the name of what you try on. */
    static String line(Wear w) {
        String s = saying();
        if (!s.isEmpty()) return s;
        if (premiumOnly(w)) return Ui.tr("Gehört zu OBI Premium", "Part of OBI Premium");
        int p = price(w);
        return num(p) + " Tokens (" + euro(cents(p)) + ")" + (known ? Ui.tr(" · du hast ", " · you have ") + num(tokens) : "");
    }

    /** What the button says. */
    static String verb(Wear w) {
        if (busy) return "…";
        if (premiumOnly(w)) return Ui.tr("Zum Markt", "To the market");
        if (!known || tokens < price(w)) return Ui.tr("Tokens holen", "Get tokens");
        return Kit.ms() < sureUntil ? Ui.tr("Ja, kaufen", "Yes, buy") : Ui.tr("Kaufen", "Buy");
    }

    /** The button: asks once more, then buys; without tokens it leads to the market. */
    static void press(Wear w, Runnable market) {
        if (busy) return;
        if (premiumOnly(w) || !known || tokens < price(w)) market.run();
        else if (Kit.ms() >= sureUntil) {
            sureUntil = Kit.ms() + 5000;
            version++;
        } else {
            sureUntil = 0;
            JsonObject o = new JsonObject();
            o.addProperty("item", key(w));
            o.addProperty("price", price(w));
            ask("POST", "/shop/buy", o, () -> {
                if (may(w)) {
                    Outfit.wear(w.slot, w);
                    say(Ui.tr("Gehört jetzt dir", "It is yours now"));
                }
            });
        }
    }

    static void redeem(String code) {
        JsonObject o = new JsonObject();
        o.addProperty("code", code.strip());
        int before = tokens;
        ask("POST", "/shop/redeem", o, () -> say(tokens > before ? "+" + num(tokens - before) + " Tokens" : premium ? Ui.tr("OBI Premium ist aktiv", "OBI Premium is active") : Ui.tr("Eingelöst", "Redeemed")));
    }

    // ------------------------------------------------------------------ server

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("shop.json");
    }

    private static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("on", on);
        if (token != null) {
            o.addProperty("id", ObiSocial.me);
            o.addProperty("token", token);
        }
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI shop: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ the OBI Pass

    /** k: what counts, n of of done, xp: points for it. */
    record Task(String k, int n, int of, int xp) {}
    record Pass(int season, long ends, int xp, int per, int[] rewards, int today, int cap, java.util.List<Task> tasks) {
        int level() {
            return Math.min(rewards.length, xp / per);
        }
    }

    /** Where you are in the pass; null until the server told. */
    static Pass pass;
    private static int played;
    private static float lookYaw, lookPitch;
    private static double lookX, lookZ;
    private static long movedAt;

    /** Counts the time you really play: in a world, not paused, and not away for two minutes. */
    private static void playing(Minecraft mc) {
        var p = mc.player;
        if (p == null || mc.level == null || ObiStage.owning() || mc.isPaused()) return;
        if (p.getYRot() != lookYaw || p.getXRot() != lookPitch || Math.abs(p.getX() - lookX) + Math.abs(p.getZ() - lookZ) > 0.01) {
            lookYaw = p.getYRot();
            lookPitch = p.getXRot();
            lookX = p.getX();
            lookZ = p.getZ();
            movedAt = Kit.ms();
        }
        if (Kit.ms() - movedAt > 120_000) return;
        if (++played < 6000 || busy) return;
        played = 0;
        beat();
    }

    /** Tells the server that you played five more minutes. */
    static void beat() {
        JsonObject o = new JsonObject();
        boolean wear = false;
        for (Wear.Slot s : Wear.Slot.values()) wear |= s != Wear.Slot.SET && Outfit.has(s);
        o.addProperty("wear", wear);
        o.addProperty("party", ObiSocial.party != null && ObiSocial.party.members().size() > 1);
        int before = pass == null ? -1 : pass.level(), season = pass == null ? -1 : pass.season();
        quiet = true;
        ask("POST", "/shop/play", o, () -> {
            if (pass == null || before < 0 || pass.season() != season || pass.level() <= before) return;
            int sum = 0;
            for (int i = before; i < pass.level(); i++) sum += pass.rewards()[i];
            net.minecraft.client.gui.components.toasts.SystemToast.add(Minecraft.getInstance().gui.toastManager(), net.minecraft.client.gui.components.toasts.SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                net.minecraft.network.chat.Component.literal("OBI Pass · Level " + pass.level()), net.minecraft.network.chat.Component.literal("+" + num(sum) + " Tokens"));
        });
    }

    private static Pass pass(JsonObject o) {
        var r = o.getAsJsonArray("rewards");
        int[] rewards = new int[r.size()];
        for (int i = 0; i < rewards.length; i++) rewards[i] = r.get(i).getAsInt();
        var tasks = new java.util.ArrayList<Task>();
        for (JsonElement e : o.getAsJsonArray("tasks")) {
            JsonObject t = e.getAsJsonObject();
            tasks.add(new Task(t.get("k").getAsString(), t.get("n").getAsInt(), t.get("of").getAsInt(), t.get("xp").getAsInt()));
        }
        return new Pass(o.get("season").getAsInt(), o.get("ends").getAsLong(), o.get("xp").getAsInt(), Math.max(1, o.get("per").getAsInt()), rewards, o.get("today").getAsInt(), o.get("cap").getAsInt(), tasks);
    }

    /** Once per tick, after ObiSocial: asks what is yours when the game starts, and again until the server answers. */
    static void tick() {
        if (!loaded) {
            loaded = true;
            try {
                JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
                on = o.has("on") && o.get("on").getAsBoolean();
                if (o.has("token") && o.has("id") && o.get("id").getAsString().equals(ObiSocial.me) && o.get("token").getAsString().matches("[0-9a-f]{64}")) token = o.get("token").getAsString();
            } catch (Exception ignored) {
            }
        }
        if (on && known && ObiSocial.signedIn()) playing(Minecraft.getInstance());
        if (on && !known && !busy && Kit.ms() >= nextTry && ObiSocial.signedIn()) refresh();
    }

    static void connect() {
        on = true;
        save();
        refresh();
    }

    static void refresh() {
        nextTry = Kit.ms() + 120_000;
        if (on) ask("GET", "/shop/state", null, () -> {});
    }

    /** The next question to the server runs in the background: it says nothing when it fails. */
    private static boolean quiet;

    private static void ask(String method, String path, JsonObject body, Runnable then) {
        if (busy) return;
        boolean still = quiet;
        quiet = false;
        busy = true;
        version++;
        Minecraft mc = Minecraft.getInstance();
        String friends = ObiSocial.token(), own = token;
        IO.execute(() -> {
            String tk = friends != null ? friends : own, error = null;
            JsonObject got = null;
            try {
                for (int i = 0; i < 2 && got == null && error == null; i++) {
                    if (tk == null) tk = ObiSocial.login(mc);
                    var b = HttpRequest.newBuilder(URI.create(ObiSocial.url() + path)).timeout(Duration.ofSeconds(12)).header("user-agent", "OBI-Client").header("authorization", "Bearer " + tk);
                    if (body != null) b.header("content-type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString()));
                    var r = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
                    if (r.statusCode() == 200) got = JsonParser.parseString(r.body()).getAsJsonObject();
                    else if (r.statusCode() == 401) tk = null;
                    else error = r.statusCode() == 429 ? "rate_limited" : r.statusCode() == 400 ? JsonParser.parseString(r.body()).getAsJsonObject().get("error").getAsString() : "server";
                }
            } catch (Exception e) {
                OnyxCosmetics.LOG.info("OBI shop: {}", e.toString());
            }
            JsonObject state = got;
            String now = tk, err = error;
            mc.execute(() -> {
                busy = false;
                version++;
                if (now != null && !now.equals(friends) && !now.equals(token)) {
                    token = now;
                    save();
                }
                if (state != null) {
                    tokens = state.get("tokens").getAsInt();
                    premium = state.get("premium").getAsBoolean();
                    ItemDesigns.premium(premium);
                    owned.clear();
                    for (JsonElement e : state.getAsJsonArray("owned")) owned.add(e.getAsString());
                    if (state.has("pass")) pass = pass(state.getAsJsonObject("pass"));
                    known = true;
                    then.run();
                } else if (!still) say(explain(err));
            });
        });
    }

    private static String explain(String e) {
        return switch (e == null ? "" : e) {
            case "too_few" -> Ui.tr("Dafür reichen deine Tokens nicht", "You do not have enough tokens");
            case "price_changed" -> Ui.tr("Der Preis hat sich geändert. Bitte OBI aktualisieren", "The price changed. Please update OBI");
            case "bad_code" -> Ui.tr("Diesen Code gibt es nicht", "There is no such code");
            case "used_code" -> Ui.tr("Dieser Code ist schon eingelöst", "This code was used already");
            case "rate_limited" -> Ui.tr("Zu viele Versuche. Bitte später nochmal", "Too many tries. Please try later");
            default -> Ui.tr("OBI ist gerade nicht erreichbar", "OBI can't be reached right now");
        };
    }
}
