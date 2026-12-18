package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;

/**
 * The CHAT box in the main menu: the general chat and your own chats from the launcher. Reads
 * config/obi-cosmetics/chat.json ({chats: [{name, server, token?}]}) written by the launcher at start;
 * a chat without a token can only be read. Polls the open chat every few seconds while the box is open.
 */
final class ObiChat {
    private ObiChat() {}

    record Msg(long id, String name, String tag, String role, String text) {}

    record Chat(String name, String server, String token) {}

    static final List<Chat> chats = new ArrayList<>();
    static int cur;

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build();
    static final List<Msg> messages = new ArrayList<>();
    static String server, token, channel, status = "";
    private static long latest, nextPoll, statusUntil;
    private static boolean busy, tried;
    private static int gen; // bumps on every chat switch: late answers of the old chat are dropped

    static boolean canWrite() {
        return token != null && channel != null;
    }

    private static Chat parse(JsonObject o, String fallbackName) {
        String s = o.get("server").getAsString();
        if (!(s.startsWith("https://") || s.startsWith("http://127.0.0.1") || s.startsWith("http://localhost"))) return null;
        String tok = o.has("token") && !o.get("token").isJsonNull() && o.get("token").getAsString().matches("[A-Za-z0-9_-]{16,128}") ? o.get("token").getAsString() : null;
        String name = o.has("name") && !o.get("name").isJsonNull() ? o.get("name").getAsString() : fallbackName;
        return new Chat(name.length() > 24 ? name.substring(0, 24) : name, s.replaceAll("/+$", ""), tok);
    }

    private static void config() {
        if (tried) return;
        tried = true;
        try {
            JsonObject o = JsonParser.parseString(Files.readString(FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("chat.json"))).getAsJsonObject();
            if (o.has("chats")) {
                for (JsonElement e : o.getAsJsonArray("chats")) {
                    Chat c = parse(e.getAsJsonObject(), "Chat");
                    if (c != null && chats.size() < 13) chats.add(c);
                }
            } else {
                Chat c = parse(o, "Allgemein");
                if (c != null) chats.add(c);
            }
        } catch (Exception e) {
            chats.clear();
        }
        select(0);
    }

    /** Opens another chat of the list (messages are fetched anew). */
    static void select(int i) {
        if (i < 0 || i >= chats.size()) {
            server = null;
            token = null;
            return;
        }
        if (i == cur && server != null) return;
        cur = i;
        gen++;
        server = chats.get(i).server();
        token = chats.get(i).token();
        channel = null;
        latest = 0;
        nextPoll = 0;
        messages.clear();
    }

    private static void say(String s) {
        status = s;
        statusUntil = Util.getMeasuringTimeMs() + 5000;
    }

    static String status() {
        return Util.getMeasuringTimeMs() < statusUntil ? status : "";
    }

    static boolean available() {
        config();
        return server != null;
    }

    private static HttpRequest.Builder req(String path) {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(server + path)).timeout(Duration.ofSeconds(8)).header("user-agent", "OBI-Client-Menu");
        if (token != null) b.header("authorization", "Bearer " + token);
        return b;
    }

    /** Called every frame while the menu shows the chat; fetches new messages every 4 s. */
    static void tick() {
        if (!available() || busy) return;
        long now = Util.getMeasuringTimeMs();
        if (now < nextPoll) return;
        nextPoll = now + 4000;
        busy = true;
        int g = gen;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (channel == null) {
            HTTP.sendAsync(req("/api/info").GET().build(), HttpResponse.BodyHandlers.ofString()).whenComplete((r, e) -> mc.execute(() -> {
                busy = false;
                if (g != gen) return;
                try {
                    channel = JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("channels").get(0).getAsJsonObject().get("id").getAsString();
                    nextPoll = 0;
                } catch (Exception ex) {
                    say(Ui.tr("Chat nicht erreichbar", "Chat unreachable"));
                }
            }));
            return;
        }
        HTTP.sendAsync(req("/api/messages?channel=" + channel + "&after=" + latest).GET().build(), HttpResponse.BodyHandlers.ofString()).whenComplete((r, e) -> mc.execute(() -> {
            busy = false;
            if (g != gen) return;
            try {
                JsonArray list = JsonParser.parseString(r.body()).getAsJsonObject().getAsJsonArray("messages");
                for (JsonElement el : list) {
                    JsonObject m = el.getAsJsonObject(), u = m.getAsJsonObject("user");
                    long id = m.get("id").getAsLong();
                    if (id <= latest) continue;
                    latest = id;
                    messages.add(new Msg(id, u.get("name").getAsString(), u.get("tag").getAsString(), u.has("role") ? u.get("role").getAsString() : "", m.get("text").getAsString()));
                }
                while (messages.size() > 60) messages.remove(0);
            } catch (Exception ex) {
                say(Ui.tr("Chat nicht erreichbar", "Chat unreachable"));
            }
        }));
    }

    static void send(String text) {
        String t = text.strip();
        if (t.isEmpty() || !canWrite()) return;
        JsonObject body = new JsonObject();
        body.addProperty("channel", channel);
        body.addProperty("text", t);
        MinecraftClient mc = MinecraftClient.getInstance();
        HTTP.sendAsync(req("/api/messages").header("content-type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(),
            HttpResponse.BodyHandlers.ofString()).whenComplete((r, e) -> mc.execute(() -> {
                if (r == null) {
                    say(Ui.tr("Senden fehlgeschlagen", "Sending failed"));
                    return;
                }
                try {
                    JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
                    String err = o.has("error") ? o.get("error").getAsString() : "";
                    switch (err) {
                        case "" -> nextPoll = 0;
                        case "rate_limited" -> say(Ui.tr("Slow-Mode: noch ", "Slow mode: ") + o.get("retryAfter").getAsInt() + " s");
                        case "muted" -> say(Ui.tr("Du bist gerade stummgeschaltet", "You are muted"));
                        case "rejected" -> say(o.has("mutedUntil") ? Ui.tr("Regelverstoß: der OBI-Bot schaltet dich stumm", "Rule break: the OBI bot mutes you")
                            : Ui.tr("Nachricht abgelehnt", "Message rejected"));
                        case "banned" -> say(Ui.tr("Du bist in diesem Chat gesperrt", "You are banned in this chat"));
                        case "unauthorized", "rules_changed" -> say(Ui.tr("Im Launcher dem Chat neu beitreten", "Join the chat again in the launcher"));
                        default -> say(Ui.tr("Senden fehlgeschlagen", "Sending failed"));
                    }
                } catch (Exception ex) {
                    say(Ui.tr("Senden fehlgeschlagen", "Sending failed"));
                }
            }));
    }
}
