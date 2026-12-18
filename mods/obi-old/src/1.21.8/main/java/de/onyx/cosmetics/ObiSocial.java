package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Signature;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.text.Text;

/**
 * Friends and parties. Off until you switch it on. Then the game tells the OBI server who you are (proved with
 * the certificate Mojang gives every player, never with your sign-in) and where you play; only friends on both
 * sides see it. The friends are those of your Microsoft account: adding and removing happens in Minecraft's own list.
 */
final class ObiSocial {
    private ObiSocial() {}

    record Friend(String id, boolean obi, boolean online, boolean game, String mode, String server, String v) {}

    record Host(String id, String room) {}

    record Party(String id, String leader, List<String> members, Host host) {}

    record Invite(String party, String from) {}

    /** Somebody's name and skin, asked from Mojang. */
    static final class Person {
        String name = "…";
        Supplier<SkinTextures> skin;
        final CompletableFuture<String> ready = new CompletableFuture<>();
    }

    static boolean on;
    static String me = "";
    static List<Friend> friends = List.of();
    static List<String> pending = List.of(), requests = List.of();
    static List<Invite> invites = List.of();
    static Party party;
    /** Goes up whenever something to see changed. */
    static int version;
    /** Microsoft friends: null = not asked yet, false = switched off in the account. */
    static Boolean msOn;
    static List<String> msRequests = List.of();
    private static List<Friend> msFriends = List.of();

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final ExecutorService IO = pool("OBI friends"), NAMES = pool("OBI names");
    private static final Map<String, Person> people = new HashMap<>();
    private static boolean loaded, connecting, replaced;
    private static String token;
    private static WebSocket ws;
    private static CompletableFuture<?> sending = CompletableFuture.completedFuture(null);
    private static long nextTry, nextPing, nextStatus, nextMs, sayUntil, wait = 5000;
    private static String lastStatus = "", say = "", seenRoom = "";
    /** The leader's world opened: joins by itself at this time (0 = no). */
    static long joinAt;

    private static ExecutorService pool(String name) {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, name);
            t.setDaemon(true);
            return t;
        });
    }

    /** Game tests run against a server on this computer. */
    private static String dev(String key) {
        return FabricLoader.getInstance().isDevelopmentEnvironment() ? System.getenv(key) : null;
    }

    static boolean testing() {
        return dev("OBI_SOCIAL_TOKEN") != null;
    }

    static String url() {
        String d = dev("OBI_SOCIAL_URL");
        return d != null && d.startsWith("http://127.0.0.1") ? d : "https://obi-social.obiclient.workers.dev";
    }

    static String token() {
        return token;
    }

    static boolean connected() {
        return ws != null;
    }

    static boolean signedIn() {
        String t = MinecraftClient.getInstance().getSession().getAccessToken();
        return dev("OBI_SOCIAL_TOKEN") != null || t != null && t.length() > 40;
    }

    // ------------------------------------------------------------------ on and off

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("social.json");
    }

    private static void load() {
        loaded = true;
        UUID id = MinecraftClient.getInstance().getSession().getUuidOrNull();
        me = id == null ? "" : hex(id);
        try {
            JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            on = o.has("on") && o.get("on").getAsBoolean();
            if (o.has("token") && o.has("id") && o.get("id").getAsString().equals(me) && o.get("token").getAsString().matches("[0-9a-f]{64}")) token = o.get("token").getAsString();
        } catch (Exception ignored) {
        }
        String d = dev("OBI_SOCIAL_TOKEN");
        if (d != null) {
            on = true;
            token = d;
        }
    }

    private static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("on", on);
        if (token != null && dev("OBI_SOCIAL_TOKEN") == null) {
            o.addProperty("id", me);
            o.addProperty("token", token);
        }
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI friends: {}", e.toString());
        }
    }

    static void set(boolean v) {
        on = v;
        replaced = false;
        nextTry = nextMs = 0;
        wait = 5000;
        ObiHome.choice("friends", v ? "on" : "off"); // the launcher keeps it for all profiles
        if (!v) {
            if (ws != null) ws.sendClose(1000, "off");
            ws = null;
            token = null;
            friends = msFriends = List.of();
            pending = requests = msRequests = List.of();
            invites = List.of();
            party = null;
            joinAt = 0;
        }
        save();
        version++;
    }

    /** The friends list was opened: try again at once. */
    static void wake() {
        replaced = false;
        if (ws == null) nextTry = Math.min(nextTry, Kit.ms() + 500);
        if (Boolean.TRUE.equals(msOn)) nextMs = Math.min(nextMs, Kit.ms() + 1000);
    }

    // ------------------------------------------------------------------ people

    static String hex(UUID id) {
        return id.toString().replace("-", "");
    }

    static UUID uuid(String hex) {
        return UUID.fromString(hex.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
    }

    static Person person(String id) {
        Person have = people.get(id);
        if (have != null) return have;
        Person p = new Person();
        people.put(id, p);
        MinecraftClient mc = MinecraftClient.getInstance();
        NAMES.execute(() -> {
            GameProfile g = null;
            try {
                var r = mc.getSessionService().fetchProfile(uuid(id), false);
                if (r != null) g = r.profile();
            } catch (RuntimeException ignored) {
            }
            GameProfile found = g;
            mc.execute(() -> {
                p.name = found == null ? "Player-" + id.substring(0, 4) : found.getName();
                if (found != null) p.skin = mc.getSkinProvider().getSkinTexturesSupplier(found);
                version++;
                p.ready.complete(p.name);
            });
        });
        return p;
    }

    /** Everyone to list: your Microsoft friends, with what OBI knows about those who play with it. Those playing on top. */
    static List<Friend> all() {
        Map<String, Friend> obi = new HashMap<>();
        for (Friend f : friends) obi.put(f.id(), f);
        List<Friend> out = new ArrayList<>();
        if (dev("OBI_SOCIAL_TOKEN") != null) out.addAll(friends); // game tests have no Microsoft account
        else for (Friend f : msFriends) {
            Friend o = obi.get(f.id());
            out.add(o != null && (o.online() || !f.online()) ? o : f);
        }
        out.sort(Comparator.comparing((Friend f) -> f.game() ? 0 : f.online() ? 1 : 2).thenComparing(f -> person(f.id()).name.toLowerCase()));
        return out;
    }

    /** What somebody is doing right now. */
    static String doing(Friend f) {
        if (!f.online()) return "Offline";
        return switch (f.mode()) {
            case "single" -> Ui.tr("Spielt Einzelspieler", "Playing singleplayer");
            case "multi" -> f.server().isEmpty() ? Ui.tr("Auf einem Server", "On a server") : f.server().equals("LAN") ? Ui.tr("Auf einem LAN-Server", "On a LAN server") : Ui.tr("Auf ", "On ") + f.server();
            case "realm" -> Ui.tr("Auf einem Realm", "On a Realm");
            case "party" -> Ui.tr("In einer Party-Welt", "In a party world");
            case "launcher" -> Ui.tr("Im Launcher", "In the launcher");
            case "online" -> Ui.tr("Online in Minecraft", "Online in Minecraft");
            default -> Ui.tr("In der Lobby", "In the lobby");
        };
    }

    static boolean inParty(String id) {
        return party != null && party.members().contains(id);
    }

    /** Why somebody can't be asked into the party right now (null = he can). */
    static String whyNot(Friend f) {
        if (inParty(f.id())) return Ui.tr("Ist schon in deiner Party", "Is already in your party");
        if (!connected()) return Ui.tr("Keine Verbindung zu OBI", "No connection to OBI");
        if (party != null && !party.leader().equals(me)) return explain("not_leader");
        if (party != null && party.members().size() >= 4) return explain("party_full");
        if (!f.online()) return Ui.tr("Einladen geht, wenn dein Freund online ist", "You can invite when your friend is online");
        if (f.obi() && !f.game()) return Ui.tr("Einladen geht, sobald sein Spiel läuft", "You can invite once the game is running");
        return f.obi() ? null : Ui.tr("Spielt ohne OBI oder hat Freunde dort noch aus", "Plays without OBI or has friends switched off there");
    }

    static boolean canInvite(Friend f) {
        return whyNot(f) == null;
    }

    /** The version of OBI that runs here. */
    static String obi() {
        return FabricLoader.getInstance().getModContainer("obi-cosmetics").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
    }

    // ------------------------------------------------------------------ actions

    private static JsonObject msg(String t, String key, String value) {
        JsonObject o = new JsonObject();
        o.addProperty("t", t);
        if (key != null) o.addProperty(key, value);
        return o;
    }

    private static void send(String s) {
        WebSocket w = ws;
        if (w == null) say(Ui.tr("Keine Verbindung zu OBI", "No connection to OBI"));
        else sending = sending.handle((a, b) -> null).thenCompose(v -> w.sendText(s, true));
    }

    static void act(String t, String key, String value) {
        send(msg(t, key, value).toString());
    }

    static void invite(String id) {
        act("invite", "id", id);
        say(Ui.tr("Einladung verschickt", "Invitation sent"));
    }

    static void world(boolean open) {
        JsonObject o = msg("world", null, null);
        o.addProperty("open", open);
        send(o.toString());
    }

    /** Looks a name up at Mojang and asks that player to be your Microsoft friend. */
    static void addByName(String name) {
        String n = name.strip();
        if (!n.matches("[A-Za-z0-9_]{2,16}")) {
            say(Ui.tr("So heißt kein Minecraft-Spieler", "That is not a Minecraft name"));
            return;
        }
        if (Boolean.FALSE.equals(msOn)) {
            say(Ui.tr("Schalte unten zuerst Microsoft-Freunde ein", "Switch Microsoft friends on below first"));
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        say(Ui.tr("Suche ", "Looking for ") + n + " …");
        NAMES.execute(() -> {
            String id = null;
            try {
                GameProfile[] hit = new GameProfile[1];
                mc.authenticationService.createProfileRepository().findProfilesByNames(new String[]{n}, new com.mojang.authlib.ProfileLookupCallback() {
                    @Override
                    public void onProfileLookupSucceeded(GameProfile p) {
                        hit[0] = p;
                    }

                    @Override
                    public void onProfileLookupFailed(String name, Exception e) {}
                });
                if (hit[0] != null) id = hex(hit[0].getId());
            } catch (RuntimeException ignored) {
            }
            String found = id;
            mc.execute(() -> {
                if (found == null) say(Ui.tr("Diesen Spieler gibt es nicht", "There is no such player"));
                else if (found.equals(me)) say(Ui.tr("Das bist du selbst", "That is you"));
                else {
                    ms("PUT", "friends", friendAction(found, "ADD"), r -> {
                        say(Ui.tr("Anfrage verschickt", "Request sent"));
                        nextMs = 0;
                    });
                }
            });
        });
    }

    static void say(String s) {
        say = s;
        sayUntil = Kit.ms() + 4500;
    }

    static String saying() {
        return Kit.ms() < sayUntil ? say : "";
    }

    private static String explain(String error) {
        return switch (error) {
            case "not_in_obi" -> Ui.tr("Ist gerade nicht im OBI Client", "Is not in the OBI Client right now");
            case "party_full" -> Ui.tr("Die Party ist voll", "The party is full");
            case "not_leader" -> Ui.tr("Das darf nur, wer die Party leitet", "Only the party leader can do that");
            case "already_in" -> Ui.tr("Ist schon in der Party", "Is already in the party");
            case "not_found" -> Ui.tr("Das gibt es nicht mehr", "That is gone");
            case "not_friends" -> Ui.tr("Ihr seid keine Freunde", "You are not friends");
            case "too_many" -> Ui.tr("Deine Freundesliste ist voll", "Your friends list is full");
            default -> Ui.tr("Das hat nicht geklappt", "That did not work");
        };
    }

    // ------------------------------------------------------------------ connection

    private static JsonObject http(String path, JsonObject body) throws Exception {
        var b = HttpRequest.newBuilder(URI.create(url() + path)).timeout(Duration.ofSeconds(10)).header("user-agent", "OBI-Client");
        if (body != null) b.header("content-type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        HttpResponse<String> r = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IllegalStateException(path + " " + r.statusCode());
        return JsonParser.parseString(r.body()).getAsJsonObject();
    }

    /** Proves who we are with the certificate Mojang gave this player; returns the server's token. */
    static String login(MinecraftClient mc) throws Exception {
        var keys = mc.getProfileKeys().fetchKeyPair().get(20, TimeUnit.SECONDS).orElseThrow(() -> new IllegalStateException("no player certificate"));
        var pub = keys.publicKey().data();
        String nonce = http("/api/nonce", null).get("nonce").getAsString();
        if (!nonce.matches("[0-9a-f.]{10,80}")) throw new IllegalStateException("nonce");
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(keys.privateKey());
        s.update(("obi-social|" + me + "|" + nonce).getBytes(StandardCharsets.UTF_8));
        Base64.Encoder b64 = Base64.getEncoder();
        JsonObject o = new JsonObject();
        o.addProperty("id", me);
        o.addProperty("expires", pub.expiresAt().toEpochMilli());
        o.addProperty("key", b64.encodeToString(pub.key().getEncoded()));
        o.addProperty("sig", b64.encodeToString(pub.keySignature()));
        o.addProperty("nonce", nonce);
        o.addProperty("proof", b64.encodeToString(s.sign()));
        return http("/api/login", o).get("token").getAsString();
    }

    private static final class Wire implements WebSocket.Listener {
        private final StringBuilder text = new StringBuilder();

        @Override
        public void onOpen(WebSocket w) {
            MinecraftClient.getInstance().execute(() -> {
                ws = w;
                w.request(1); // the first message only once we know whose it is
            });
        }

        @Override
        public CompletionStage<?> onText(WebSocket w, CharSequence d, boolean last) {
            text.append(d);
            if (last) {
                String s = text.toString();
                text.setLength(0);
                if (!s.equals("pong")) MinecraftClient.getInstance().execute(() -> {
                    if (w == ws) take(s);
                });
            }
            w.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket w, int code, String reason) {
            MinecraftClient.getInstance().execute(() -> closed(w, code));
            return null;
        }

        @Override
        public void onError(WebSocket w, Throwable e) {
            MinecraftClient.getInstance().execute(() -> closed(w, 1006));
        }
    }

    private static void closed(WebSocket w, int code) {
        if (w != ws) return;
        ws = null;
        if (code == 4001) replaced = true; // the same account in another game: that one has it now
        nextTry = Kit.ms() + wait;
        version++;
    }

    private static void connect(MinecraftClient mc) {
        connecting = true;
        String had = token;
        IO.execute(() -> {
            String tk = had;
            boolean ok = false, refused = false;
            try {
                if (tk == null) tk = login(mc);
                HTTP.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(10)).header("Authorization", "Bearer " + tk)
                    .buildAsync(URI.create(url().replaceFirst("^http", "ws") + "/ws"), new Wire()).get(15, TimeUnit.SECONDS);
                ok = true;
            } catch (Exception e) {
                Throwable c = e.getCause() != null ? e.getCause() : e;
                refused = c instanceof WebSocketHandshakeException h && h.getResponse().statusCode() == 401;
                OnyxCosmetics.LOG.info("OBI friends: not connected ({})", c.toString());
            }
            String now = refused ? null : tk;
            boolean good = ok;
            mc.execute(() -> {
                connecting = false;
                if (!on) {
                    if (ws != null) ws.abort();
                    ws = null;
                    return;
                }
                boolean fresh = now != null && !now.equals(token);
                token = now;
                if (fresh) save();
                wait = good ? 5000 : Math.min(120_000, wait * 2);
                nextTry = Kit.ms() + wait;
                lastStatus = "";
                version++;
            });
        });
    }

    private static List<String> strings(JsonElement e) {
        List<String> out = new ArrayList<>();
        if (e != null && e.isJsonArray()) for (JsonElement x : e.getAsJsonArray()) if (x.getAsString().matches("[0-9a-f]{32}")) out.add(x.getAsString());
        return out;
    }

    private static void toast(String id, String de, String en) {
        person(id).ready.thenAccept(n -> SystemToast.add(MinecraftClient.getInstance().getToastManager(), SystemToast.Type.PERIODIC_NOTIFICATION, Text.literal(n), Text.literal(Ui.tr(de, en))));
    }

    static boolean inLobby() {
        return MinecraftClient.getInstance().currentScreen instanceof TitleScreen && ObiHome.active() && !ObiHome.vanilla;
    }

    /** A message from the server. */
    static void take(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            if (o.get("t").getAsString().equals("error")) {
                say(explain(o.get("error").getAsString()));
                return;
            }
            me = o.get("me").getAsString();
            List<Friend> fs = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("friends")) {
                JsonObject f = e.getAsJsonObject();
                String id = f.get("id").getAsString();
                if (id.matches("[0-9a-f]{32}")) fs.add(new Friend(id, true, f.get("online").getAsBoolean(), f.get("game").getAsBoolean(), f.get("mode").getAsString(), f.get("server").getAsString(), f.has("v") ? f.get("v").getAsString() : ""));
            }
            friends = fs;
            if (dev("OBI_SOCIAL_TOKEN") != null) {
                pending = strings(o.get("pending"));
                requests = strings(o.get("requests"));
            }
            List<Invite> inv = new ArrayList<>();
            for (JsonElement e : o.getAsJsonArray("invites")) inv.add(new Invite(e.getAsJsonObject().get("party").getAsString(), e.getAsJsonObject().get("from").getAsString()));
            for (Invite i : inv) if (!invites.contains(i) && !inLobby()) toast(i.from(), "lädt dich in die Party ein", "invites you to a party");
            invites = inv;
            Party was = party;
            party = null;
            if (o.has("party") && o.get("party").isJsonObject()) {
                JsonObject p = o.getAsJsonObject("party");
                Host h = null;
                if (p.has("host") && p.get("host").isJsonObject()) {
                    JsonObject x = p.getAsJsonObject("host");
                    if (x.get("room").getAsString().matches("[0-9a-f]{16}")) h = new Host(x.get("id").getAsString(), x.get("room").getAsString());
                }
                party = new Party(p.get("id").getAsString(), p.get("leader").getAsString(), strings(p.get("members")), h);
            }
            ObiParty.changed(was, party);
            opened(party == null ? null : party.host());
            version++;
        } catch (RuntimeException e) {
            OnyxCosmetics.LOG.warn("OBI friends: {}", e.toString());
        }
    }

    /** The leader's world opened or closed. */
    private static void opened(Host h) {
        if (h == null || h.id().equals(me)) {
            joinAt = 0;
            seenRoom = "";
            return;
        }
        if (h.room().equals(seenRoom)) return;
        seenRoom = h.room();
        if (inLobby()) joinAt = Kit.ms() + 5000;
        else toast(h.id(), "hat eine Welt für die Party geöffnet", "opened a world for the party");
    }

    /** Goes into the leader's world. */
    static void joinWorld(Screen parent) {
        joinAt = 0;
        if (party == null || party.host() == null || party.host().id().equals(me)) return;
        try {
            if (ObiTunnel.guest == null || !ObiTunnel.guest.room.equals(party.host().room())) {
                if (ObiTunnel.guest != null) ObiTunnel.guest.close();
                ObiTunnel.guest = new ObiTunnel.Guest(party.host().room());
            }
            String at = "127.0.0.1:" + ObiTunnel.guest.port();
            ConnectScreen.connect(parent, MinecraftClient.getInstance(), ServerAddress.parse(at),
                new ServerInfo(Ui.tr("Welt von ", "World of ") + person(party.host().id()).name, at, ServerInfo.ServerType.OTHER), false, null);
        } catch (java.io.IOException e) {
            say(Ui.tr("Das hat nicht geklappt", "That did not work"));
        }
    }

    // ------------------------------------------------------------------ once per tick

    private static JsonObject status(MinecraftClient mc) {
        String mode = "menu", server = "";
        if (mc.world != null && !ObiStage.owning()) {
            var e = mc.getCurrentServerEntry();
            if (mc.isIntegratedServerRunning()) mode = "single";
            else if (ObiTunnel.inside(mc)) mode = "party";
            else if (e != null && e.isRealm()) mode = "realm";
            else {
                mode = "multi";
                if (e != null) server = e.isLocal() ? "LAN" : e.address;
            }
        }
        JsonObject o = msg("status", "mode", mode);
        o.addProperty("server", server);
        o.addProperty("v", obi());
        return o;
    }

    static void tick(MinecraftClient mc) {
        if (!loaded) load();
        if (!on || me.isEmpty() || !signedIn()) return;
        long now = Kit.ms();
        if (ws == null) {
            if (!connecting && !replaced && now >= nextTry) connect(mc);
        } else if (!connecting) {
            if (now >= nextPing) {
                nextPing = now + 30_000;
                send("ping");
            }
            if (now >= nextStatus) {
                nextStatus = now + 2000;
                String s = status(mc).toString();
                if (!s.equals(lastStatus)) {
                    lastStatus = s;
                    send(s);
                    nextStatus = now + 5000;
                }
            }
        }
        if (now >= nextMs && dev("OBI_SOCIAL_TOKEN") == null) {
            nextMs = now + (Boolean.TRUE.equals(msOn) ? 60_000 : 600_000);
            msRefresh(mc);
        }
        ObiTunnel.tick(mc);
    }

    // ------------------------------------------------------------------ Microsoft friends

    /** Minecraft's own services, with the sign-in the game already has. */
    private static void ms(String method, String path, JsonObject body, Consumer<JsonObject> then) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var b = HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/" + path)).timeout(Duration.ofSeconds(10))
            .header("authorization", "Bearer " + mc.getSession().getAccessToken()).header("accept", "application/json");
        if (body != null) b.header("content-type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body.toString()));
        HTTP.sendAsync(b.build(), HttpResponse.BodyHandlers.ofString()).whenComplete((r, e) -> mc.execute(() -> {
            if (e != null || r.statusCode() / 100 != 2) {
                OnyxCosmetics.LOG.info("OBI friends: Microsoft {} {}", path, e != null ? e.getClass().getSimpleName() : r.statusCode());
                nextMs = Math.max(nextMs, Kit.ms() + 300_000);
                if (!method.equals("GET") && !path.equals("presence")) say(Ui.tr("Microsoft hat das abgelehnt", "Microsoft refused that"));
                return;
            }
            try {
                if (on) then.accept(r.body().isBlank() ? new JsonObject() : JsonParser.parseString(r.body()).getAsJsonObject());
            } catch (RuntimeException x) {
                OnyxCosmetics.LOG.info("OBI friends: Microsoft {}: {}", path, x.toString());
            }
        }));
    }

    private static JsonObject friendAction(String id, String type) {
        JsonObject o = new JsonObject();
        o.addProperty("profileId", uuid(id).toString());
        o.addProperty("updateType", type);
        return o;
    }

    private static List<String> ids(JsonObject o, String key) {
        List<String> out = new ArrayList<>();
        if (o.has(key) && o.get(key).isJsonArray()) for (JsonElement e : o.getAsJsonArray(key)) {
            String id = e.getAsJsonObject().get("profileId").getAsString().replace("-", "").toLowerCase();
            if (id.matches("[0-9a-f]{32}")) out.add(id);
        }
        return out;
    }

    private static void msRefresh(MinecraftClient mc) {
        if (!Boolean.TRUE.equals(msOn)) {
            ms("GET", "player/attributes", null, r -> {
                JsonElement p = r.get("friendsPreferences");
                msOn = p != null && p.isJsonObject() && p.getAsJsonObject().has("friends") && p.getAsJsonObject().get("friends").getAsString().equals("ENABLED");
                version++;
                if (msOn) nextMs = 0;
            });
            return;
        }
        ms("GET", "friends", null, r -> {
            List<String> ids = ids(r, "friends");
            List<String> req = ids(r, "incomingRequests");
            for (String q : req) if (!msRequests.contains(q)) toast(q, "möchte dein Freund sein", "wants to be your friend");
            msRequests = req;
            pending = ids(r, "outgoingRequests");
            Map<String, Friend> before = new HashMap<>();
            for (Friend f : msFriends) before.put(f.id(), f);
            List<Friend> list = new ArrayList<>();
            for (String id : ids) list.add(before.getOrDefault(id, new Friend(id, false, false, false, "", "", "")));
            msFriends = list;
            version++;
            JsonObject o = msg("ms", null, null);
            JsonArray a = new JsonArray();
            ids.forEach(a::add);
            o.add("ids", a);
            if (ws != null) send(o.toString());
            JsonObject st = new JsonObject();
            st.addProperty("status", switch (status(mc).get("mode").getAsString()) {
                case "single" -> "PLAYING_OFFLINE";
                case "multi", "party" -> "PLAYING_SERVER";
                case "realm" -> "PLAYING_REALMS";
                default -> "ONLINE";
            });
            ms("POST", "presence", st, pr -> {
                Map<String, String> where = new HashMap<>();
                if (pr.has("presence")) for (JsonElement e : pr.getAsJsonArray("presence")) {
                    JsonObject x = e.getAsJsonObject();
                    if (x.has("profileId") && x.get("profileId").isJsonPrimitive()) where.put(x.get("profileId").getAsString().replace("-", "").toLowerCase(), x.get("status").getAsString());
                }
                List<Friend> out = new ArrayList<>();
                for (String id : ids) {
                    String s = where.getOrDefault(id, "OFFLINE");
                    out.add(new Friend(id, false, !s.equals("OFFLINE"), false, switch (s) {
                        case "PLAYING_OFFLINE" -> "single";
                        case "PLAYING_SERVER", "PLAYING_HOSTED_SERVER" -> "multi";
                        case "PLAYING_REALMS" -> "realm";
                        default -> "online";
                    }, "", ""));
                }
                msFriends = out;
                version++;
            });
        });
    }

    /** Switches the friends list of the Microsoft account on (only ever by a click). */
    static void msEnable() {
        JsonObject p = new JsonObject(), o = new JsonObject();
        p.addProperty("friends", "ENABLED");
        p.addProperty("acceptInvites", "ENABLED");
        o.add("friendsPreferences", p);
        say(Ui.tr("Wird eingeschaltet …", "Switching on …"));
        ms("POST", "player/attributes", o, r -> {
            msOn = true;
            nextMs = 0;
            version++;
            say(Ui.tr("Microsoft-Freunde sind an", "Microsoft friends are on"));
        });
    }

    static void msAnswer(String id, boolean yes) {
        msRequests = new ArrayList<>(msRequests);
        msRequests.remove(id);
        version++;
        ms("PUT", "friends", friendAction(id, yes ? "ADD" : "REMOVE"), r -> nextMs = 0);
    }

    static void remove(String id) {
        for (Friend f : friends) if (f.id().equals(id)) act("remove", "id", id);
        if (dev("OBI_SOCIAL_TOKEN") == null) ms("PUT", "friends", friendAction(id, "REMOVE"), r -> nextMs = 0);
    }
}
