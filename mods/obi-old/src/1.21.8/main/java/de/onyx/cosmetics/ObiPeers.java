package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import de.onyx.cosmetics.fx.WingMotion;
import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

/**
 * Other players with the OBI Client: while you are on a server, the game tells the OBI server what you wear
 * from the wardrobe and asks which of the players there use OBI too. Their cosmetics are drawn on them, and
 * "OBI" stands before their name in the player list. The game server and players without OBI notice nothing;
 * which server you are on is not sent. Servers that make up their own player ids (offline ids) are asked about by
 * name; whose name it is proves the profile Mojang signed, which every player brings himself. One switch ("OBI-Spieler" in the OBI menu) turns all of it off.
 */
public final class ObiPeers {
    private ObiPeers() {}

    static final String ID = "peers";

    /** Somebody else with OBI. */
    static final class Peer {
        final EnumMap<Wear.Slot, Wear> look = new EnumMap<>(Wear.Slot.class);
        String role = "", raw = "";
        WingMotion wings = new WingMotion();
    }

    private static final int MAX = 200, FAR = 48;
    private static final long EVERY = 30_000, SOON = 6_000, LIST = 20_000;
    private static Map<UUID, Peer> peers = new HashMap<>();
    /** Your own role from the OBI team ("erfinder", "beta" or ""). */
    static String role = "";
    private static Set<UUID> asked = new HashSet<>();
    private static String sent = "", token, tokenOf = "";
    private static long next, last;
    private static int quick, fails, shown = -1, profiles;
    private static boolean loaded, busy, told, named;
    private static Object world;

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "OBI players");
        t.setDaemon(true);
        return t;
    });

    static boolean on() {
        return !ObiMenu.off().contains(ID);
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("peers.json");
    }

    private static void load() {
        loaded = true;
        try {
            JsonObject o = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            told = o.has("told") && o.get("told").getAsBoolean();
            if (o.has("token") && o.get("token").getAsString().matches("[0-9a-f]{64}")) {
                token = o.get("token").getAsString();
                tokenOf = o.get("id").getAsString();
            }
        } catch (Exception ignored) {
        }
    }

    private static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("told", told);
        if (token != null) {
            o.addProperty("id", tokenOf);
            o.addProperty("token", token);
        }
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), o.toString());
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI players: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ what is drawn

    static Peer of(UUID id) {
        return id == null || peers.isEmpty() ? null : peers.get(id);
    }

    /** The OBI player this picture belongs to, if it is somebody else and near enough to see details. */
    static Peer of(PlayerEntityRenderState s) {
        if (peers.isEmpty() || s.squaredDistanceToCamera > FAR * FAR) return null;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || s.id == mc.player.getId()) return null;
        return mc.world.getEntityById(s.id) instanceof PlayerEntity p ? of(p.getUuid()) : null;
    }

    /** Puts OBI before the names of OBI players in the player list; gold for the inventor, with a beta for testers. */
    public static Text tab(PlayerListEntry e, Text name) {
        if (!on() || name == null) return name;
        UUID id = e.getProfile().getId();
        MinecraftClient mc = MinecraftClient.getInstance();
        String r;
        if (mc.player != null && id.equals(mc.player.getUuid())) r = role;
        else {
            Peer p = of(id);
            if (p == null) return name;
            r = p.role;
        }
        return badge(r).append(name);
    }

    static MutableText badge(String r) {
        return Text.empty().append(Text.literal("OBI " + title(r)).styled(x -> x.withColor(color(r)).withBold(true)));
    }

    /** A role as a word before the name ("" without one). */
    static String title(String r) {
        return switch (r) {
            case "erfinder" -> Ui.tr("Erfinder ", "Inventor ");
            case "beta" -> "Beta ";
            default -> "";
        };
    }

    static int color(String r) {
        return r.equals("erfinder") ? 0xFFC94D : r.equals("beta") ? 0x5AD7FF : 0xB08CFF;
    }

    // ------------------------------------------------------------------ once per tick

    private static boolean onServer(MinecraftClient mc) {
        if (mc.world == null || mc.player == null || mc.getNetworkHandler() == null || ObiStage.owning()) return false;
        return !mc.isIntegratedServerRunning() || mc.getNetworkHandler().getPlayerList().size() > 1;
    }

    static void tick(MinecraftClient mc) {
        if (!loaded) load();
        if (!on() || !onServer(mc) || ObiSocial.me.isEmpty() || !ObiSocial.signedIn()) {
            if (!peers.isEmpty()) peers = new HashMap<>();
            world = null;
            return;
        }
        if (world != mc.getNetworkHandler()) {
            world = mc.getNetworkHandler();
            asked = new HashSet<>();
            next = Kit.ms() + 2000;
            last = 0;
            fails = 0;
            shown = -1;
            if (!told) {
                told = true;
                save();
                SystemToast.add(mc.getToastManager(), SystemToast.Type.PERIODIC_NOTIFICATION, Text.literal(Ui.tr("OBI-Spieler", "OBI players")),
                    Text.literal(Ui.tr("Ihr seht eure Cosmetics. Aus: OBI-Menü, OBI-Spieler", "You see each other's cosmetics. Off: OBI menu, OBI players")));
            }
        }
        if (busy || mc.player.age % 10 != 0) return;
        long now = Kit.ms();
        if (now < next && (fails > 0 || now - last < SOON)) return;
        Map<UUID, String> near = new LinkedHashMap<>();
        for (PlayerEntity p : mc.world.getPlayers()) add(near, p.getGameProfile(), p.getUuid(), mc);
        Map<UUID, String> all = new LinkedHashMap<>(near); // the nearest first
        for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) add(all, e.getProfile(), e.getProfile().getId(), mc);
        JsonObject look = Outfit.look();
        // somebody came near: his game may tell what he wears a moment later, so ask a few times in a row
        boolean met = last == 0 || !asked.containsAll(near.keySet());
        if (now < next && !met && look.toString().equals(sent) && (now - last < LIST || asked.containsAll(all.keySet()))) return;
        if (met) quick = 3;
        ask(mc, all, look);
    }

    /** Real accounts (4) and players of servers that make up ids from the name (3); the figures of a server have others. */
    private static void add(Map<UUID, String> out, GameProfile p, UUID id, MinecraftClient mc) {
        if (out.size() < MAX && !id.equals(mc.player.getUuid()) && (id.version() == 4 || id.version() == 3 && p.getName().matches("[A-Za-z0-9_]{2,16}"))) out.putIfAbsent(id, p.getName().toLowerCase(Locale.ROOT));
    }

    /** Your own profile as Mojang signed it: shows the OBI server which name is yours. */
    private static JsonObject profile(MinecraftClient mc) {
        try {
            var r = mc.getSessionService().fetchProfile(ObiSocial.uuid(ObiSocial.me), true);
            if (r != null) for (var t : r.profile().getProperties().get("textures")) if (t.signature() != null) {
                JsonObject o = new JsonObject();
                o.addProperty("value", t.value());
                o.addProperty("signature", t.signature());
                return o;
            }
        } catch (RuntimeException e) {
            OnyxCosmetics.LOG.info("OBI players: no signed profile ({})", e.toString());
        }
        return null;
    }

    private static void ask(MinecraftClient mc, Map<UUID, String> who, JsonObject look) {
        busy = true;
        last = Kit.ms();
        next = last + (quick-- > 0 ? 9_000 : EVERY);
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray(), names = new JsonArray();
        Map<String, UUID> byName = new HashMap<>();
        who.forEach((id, name) -> {
            if (id.version() == 4) a.add(ObiSocial.hex(id));
            else {
                names.add(name);
                byName.put(name, id);
            }
        });
        o.add("look", look);
        o.add("ids", a);
        o.add("names", names);
        boolean prove = !named && profiles < 3;
        if (prove) profiles++;
        String friends = ObiSocial.token(), own = tokenOf.equals(ObiSocial.me) ? token : null;
        Object where = world;
        IO.execute(() -> {
            String tk = friends != null ? friends : own;
            JsonObject got = null;
            try {
                JsonObject mine = prove ? profile(mc) : null;
                if (mine != null) o.add("profile", mine);
                for (int i = 0; i < 2 && got == null; i++) {
                    if (tk == null) tk = ObiSocial.login(mc);
                    var r = HTTP.send(HttpRequest.newBuilder(URI.create(ObiSocial.url() + "/api/players")).timeout(Duration.ofSeconds(12)).header("user-agent", "OBI-Client")
                        .header("authorization", "Bearer " + tk).header("content-type", "application/json").POST(HttpRequest.BodyPublishers.ofString(o.toString())).build(), HttpResponse.BodyHandlers.ofString());
                    if (r.statusCode() == 200) got = JsonParser.parseString(r.body()).getAsJsonObject();
                    else if (r.statusCode() == 401) tk = null;
                    else {
                        OnyxCosmetics.LOG.info("OBI players: the OBI server answered {}", r.statusCode());
                        break;
                    }
                }
            } catch (Exception e) {
                OnyxCosmetics.LOG.info("OBI players: {}", e.toString());
            }
            JsonObject answer = got;
            String now = tk;
            mc.execute(() -> {
                busy = false;
                if (now != null && !now.equals(friends) && !now.equals(token)) {
                    token = now;
                    tokenOf = ObiSocial.me;
                    save();
                }
                if (answer == null) {
                    next = Kit.ms() + Math.min(120_000, 10_000L << Math.min(fails++, 4));
                    return;
                }
                fails = 0;
                named = answer.has("name") && !answer.get("name").getAsString().isEmpty();
                if (where != world) return;
                asked = new HashSet<>(who.keySet());
                sent = look.toString();
                take(answer, byName);
                if (peers.size() != shown) {
                    shown = peers.size();
                    OnyxCosmetics.LOG.info("OBI players: {} of {} players here use OBI", shown, who.size());
                }
            });
        });
    }

    /** The answer of the server: {"role", "players": {id: {"look": {SLOT: id}, "role"}}, "named": the same by name}. */
    static void take(JsonObject o, Map<String, UUID> byName) {
        try {
            role = o.get("role").getAsString();
            Map<UUID, Peer> m = new HashMap<>();
            Map<UUID, JsonElement> found = new HashMap<>();
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("players").entrySet()) if (e.getKey().matches("[0-9a-f]{32}")) found.put(ObiSocial.uuid(e.getKey()), e.getValue());
            if (o.has("named")) for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("named").entrySet()) if (byName.containsKey(e.getKey())) found.put(byName.get(e.getKey()), e.getValue());
            for (Map.Entry<UUID, JsonElement> e : found.entrySet()) {
                UUID id = e.getKey();
                JsonObject x = e.getValue().getAsJsonObject(), look = x.getAsJsonObject("look");
                Peer p = peers.get(id);
                if (p == null || !p.raw.equals(look.toString())) {
                    Peer before = p;
                    p = new Peer();
                    if (before != null) p.wings = before.wings; // other clothes, the same beat
                    p.raw = look.toString();
                    for (Wear.Slot s : Wear.Slot.values()) {
                        Wear w = s != Wear.Slot.SET && look.has(s.name()) ? Wardrobe.get(s, look.get(s.name()).getAsString()) : null;
                        if (w != null) p.look.put(s, w);
                    }
                }
                p.role = x.get("role").getAsString();
                m.put(id, p);
            }
            peers = m;
        } catch (RuntimeException e) {
            OnyxCosmetics.LOG.warn("OBI players: {}", e.toString());
        }
    }
}