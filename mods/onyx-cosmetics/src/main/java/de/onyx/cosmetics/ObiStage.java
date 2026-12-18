package de.onyx.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.vehicle.AbstractBoatEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.integrated.IntegratedServerLoader;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.level.storage.LevelStorage;

/**
 * The live scene behind the OBI main menu: a small copy of your OBI world runs as a real singleplayer
 * world while the menu is open. The camera flies the path you set in Flashback, and your player (with
 * your skin) walks, glides, swims or rides the boat exactly as in your recording, then stands and
 * follows the mouse with his head. Made by scripts/scenes/build-scenes.mjs; the launcher puts it in
 * config/obi-cosmetics/scene.zip. Off with "menu.scene" (then the still picture stays) or without the file.
 *
 * The title screen stays open the whole time: loading and saving screens of this world are not shown,
 * and buttons that lead elsewhere (singleplayer, multiplayer, Realms, quit) leave the scene world first.
 */
public final class ObiStage {
    private ObiStage() {}

    private enum State { OFF, LOADING, LIVE, LEAVING }

    private static State state = State.OFF;
    /** The scene failed this session (bad file, world would not start): the still picture stays. */
    private static boolean failed;
    private static long loadStart, joinedAt, lastChange;
    private static int lastCount = -1;
    private static Runnable after;
    private static Screen keep;
    private static int leaveTicks;

    // the scene
    private static float[][] sCam, sPlayer, boat;
    private static int boatType = -1, sTicks, startChunks;
    private static float fov = 100f;
    private static boolean glides;

    // while it plays
    private static Actor actor;
    private static AbstractBoatEntity boatEntity;
    /** Scene sTicks since the world became visible (counted only while the game is not paused). */
    private static int clock = -1;
    /** Menu time (ms) when the world was ready to be seen; -1 before. */
    private static float readyAt = -1f;
    private static boolean hudWas;
    private static float lookYaw = Float.NaN, lookPitch;
    private static long lastFrame;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("scene.zip");
    }

    private static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve("obi-scene");
    }

    static boolean enabled() {
        Visuals v = Visuals.current;
        return v != null && v.menu && v.menuScene && Boolean.getBoolean("obi.scene") && Worlds.picked() == null && Files.isRegularFile(file());
    }

    /** True while the scene world belongs to the menu (loading, playing or being left). */
    public static boolean owning() {
        return state != State.OFF;
    }

    /** True when the menu will show (or shows) the live scene, so the menu's own drawn player stays away. */
    public static boolean planned() {
        return owning() || (!failed && enabled() && MinecraftClient.getInstance().world == null);
    }

    /** True once the scene world runs and the camera is ours. */
    public static boolean live() {
        return state == State.LIVE && actor != null;
    }

    /**
     * How much of the still picture still covers the world: 1 while it loads, fading to 0 once the
     * first view is built.
     */
    public static float cover() {
        if (!owning()) return 1f;
        if (state != State.LIVE || readyAt < 0) return 1f;
        return 1f - MathHelper.clamp((ObiTitle.tick() - readyAt) / 700f, 0f, 1f);
    }

    // ------------------------------------------------------------------ start and leave

    /** Called while the OBI title screen is shown: starts the scene once (again after you come back). */
    public static void maybeStart(MinecraftClient mc) {
        if (state != State.OFF || failed || mc.world != null || mc.getServer() != null || !enabled()) return;
        if (!(mc.currentScreen instanceof TitleScreen)) return;
        try {
            Path d = dir();
            unpack(file(), d);
            read(Files.readString(d.resolve("scene.json"), StandardCharsets.UTF_8));
            state = State.LOADING;
            loadStart = System.currentTimeMillis();
            clock = -1;
            readyAt = -1f;
            lastCount = -1;
            lookYaw = Float.NaN;
            OnyxCosmetics.LOG.info("OBI scene: loading");
            LevelStorage storage = LevelStorage.create(d);
            new IntegratedServerLoader(mc, storage).start("world", () -> fail(mc, "start was cancelled"));
        } catch (Exception | LinkageError e) {
            fail(mc, e.toString());
        }
    }

    private static void fail(MinecraftClient mc, String why) {
        OnyxCosmetics.LOG.warn("OBI scene not shown: {}", why);
        failed = true;
        State was = state;
        state = State.OFF;
        cleanup(mc);
        if (was != State.OFF && mc.world != null) {
            try {
                if (mc.world != null) mc.world.disconnect(net.minecraft.text.Text.translatable("menu.savingLevel")); // like "Save and quit"
                mc.disconnect(new TitleScreen(), false);
            } catch (RuntimeException ignored) {
            }
        }
    }

    /**
     * Runs a menu action that leaves the title screen for good (another world, a server, quit): the
     * scene world is closed first, without any saving screen. Screens that come back to the title
     * (options, language) do not need this.
     */
    public static void leaveThen(Runnable action) {
        MinecraftClient mc = MinecraftClient.getInstance();
        switch (state) {
            case OFF -> action.run();
            case LEAVING -> after = action;
            case LOADING -> after = action; // the world is still starting: leave as soon as it is there
            case LIVE -> leave(mc, action);
        }
    }

    private static void leave(MinecraftClient mc, Runnable action) {
        state = State.LEAVING;
        Screen title = mc.currentScreen instanceof TitleScreen t ? t : new TitleScreen();
        cleanup(mc);
        keep = title;
        try {
            if (mc.world != null) mc.world.disconnect(net.minecraft.text.Text.translatable("menu.savingLevel")); // like "Save and quit"
            mc.disconnect(title, false);
        } catch (RuntimeException e) {
            OnyxCosmetics.LOG.warn("OBI scene: closing failed: {}", e.toString());
        }
        // the closed connection still reports back in the next ticks (it would open the title screen again):
        // only then the action runs, so its screen stays
        leaveTicks = 3;
        after = action;
    }

    private static void cleanup(MinecraftClient mc) {
        if (actor != null || boatEntity != null) mc.options.hudHidden = hudWas;
        actor = null;
        boatEntity = null;
        after = null;
    }

    /** Keeps the title screen in front while the scene world loads, plays and closes. */
    public static boolean blockScreen(Screen next) {
        if (state == State.OFF) return false;
        if (state == State.LEAVING) {
            if (next != keep) OnyxCosmetics.LOG.info("OBI scene: kept the title screen instead of {}", next == null ? "no screen" : next.getClass().getSimpleName());
            return next != keep;
        }
        return next == null || next instanceof LevelLoadingScreen || next instanceof MessageScreen || next instanceof ProgressScreen;
    }

    // ------------------------------------------------------------------ every tick

    /** Start of a client tick: advances the scene clock (not while the game is paused). */
    public static void tickStart(MinecraftClient mc) {
        if (state == State.LIVE && actor != null && readyAt >= 0 && !mc.isPaused()) clock++;
    }

    /** End of a client tick. */
    public static void tickEnd(MinecraftClient mc) {
        if (state == State.OFF) {
            if (mc.currentScreen instanceof TitleScreen && ObiHome.active()) maybeStart(mc);
            return;
        }
        if (state == State.LEAVING) {
            if (--leaveTicks > 0 || mc.world != null) return;
            state = State.OFF;
            keep = null;
            Runnable a = after;
            after = null;
            OnyxCosmetics.LOG.info("OBI scene: closed");
            if (a != null) a.run();
            return;
        }
        if (state == State.LOADING) {
            if (mc.world != null && mc.player != null) {
                state = State.LIVE;
                joinedAt = System.currentTimeMillis();
                OnyxCosmetics.LOG.info("OBI scene: world is there after {} ms", System.currentTimeMillis() - loadStart);
                if (after != null) {
                    Runnable a = after;
                    after = null;
                    leave(mc, a);
                    return;
                }
                enter(mc);
            } else if (System.currentTimeMillis() - loadStart > 30000) {
                fail(mc, "the world took too long to start");
            }
            return;
        }
        // LIVE
        if (mc.world == null || mc.player == null) { // closed from elsewhere (error, kicked)
            state = State.OFF;
            failed = true;
            cleanup(mc);
            if (mc.currentScreen == null) mc.setScreen(new TitleScreen());
            return;
        }
        if (readyAt < 0) {
            // first view built: the chunks around the first camera spot are there (scene.json knows how many)
            // and drawn, and nothing new came for a moment (at most 10 s); then the picture fades, the flight starts
            int done = mc.worldRenderer.getCompletedChunkCount();
            long now = System.currentTimeMillis();
            int loaded = mc.world.getChunkManager().getLoadedChunkCount();
            if (loaded != lastCount) {
                lastCount = loaded;
                lastChange = now;
            }
            // all of them, or as many as your view distance brings and no new ones for a moment
            boolean built = done > 0 && mc.worldRenderer.isTerrainRenderComplete() && now - joinedAt > 1000
                && (loaded >= startChunks * 0.9 || now - lastChange > 800);
            if (built || now - joinedAt > 10000) {
                OnyxCosmetics.LOG.info("OBI scene: first view after {} ms ({} of {} chunks there, {} built)", now - joinedAt, loaded, startChunks, done);
                readyAt = ObiTitle.tick();
                clock = 0;
            }
        }
        int t = Math.max(0, Math.min(sTicks, clock));
        // the spectator follows the camera, so the server sends the chunks around it
        float[] c = sCam[t];
        mc.player.setPosition(c[0], c[1] - mc.player.getStandingEyeHeight(), c[2]);
        mc.player.setYaw(c[3]);
        mc.player.setPitch(c[4]);
        mc.player.setVelocity(Vec3d.ZERO);
        // the boat is moved here (after it ticked), so the game draws it gliding from the last spot to this one
        if (boatEntity != null && boat != null) {
            float[] b = boat[Math.min(boat.length - 1, t)];
            if (b != null) {
                boatEntity.setPosition(b[0], b[1], b[2]);
                boatEntity.setYaw(b[3]);
                boatEntity.setPaddlesMoving(b[4] > 0, b[5] > 0);
            }
        }
    }

    private static void enter(MinecraftClient mc) {
        ClientWorld w = mc.world;
        hudWas = mc.options.hudHidden;
        mc.options.hudHidden = true; // no hotbar, no name tags
        float[] p = sPlayer[0];
        actor = new Actor(w);
        actor.setId(-73_101);
        actor.refreshPositionAndAngles(p[0], p[1], p[2], p[3], p[4]);
        actor.setHeadYaw(p[5]);
        actor.setBodyYaw(p[3]);
        if (glides) actor.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        w.addEntity(actor);
        if (boat != null && boatType >= 0) {
            EntityType<?> type = Registries.ENTITY_TYPE.get(boatType);
            Entity e = type == null ? null : type.create(w, SpawnReason.LOAD);
            if (e instanceof AbstractBoatEntity b) {
                float[] b0 = firstBoat();
                // the boat of the recording may still lie in the saved world where it was left: that one goes
                float[] bl = lastBoat();
                java.util.List<Entity> olds = new java.util.ArrayList<>();
                for (Entity old : w.getEntities()) olds.add(old);
                for (Entity old : olds) {
                    if (old.getType() == type && old.squaredDistanceTo(bl[0], bl[1], bl[2]) < 9) w.removeEntity(old.getId(), Entity.RemovalReason.DISCARDED);
                }
                b.setId(-73_102);
                b.refreshPositionAndAngles(b0[0], b0[1], b0[2], b0[3], 0f);
                w.addEntity(b);
                boatEntity = b;
                if (p[7] >= 0) actor.startRiding(b, true, true);
            } else {
                OnyxCosmetics.LOG.warn("OBI scene: boat type {} unknown, he walks", boatType);
            }
        }
        mc.player.setPosition(sCam[0][0], sCam[0][1] - mc.player.getStandingEyeHeight(), sCam[0][2]);
    }

    private static float[] firstBoat() {
        for (float[] b : boat) if (b != null) return b;
        return new float[6];
    }

    private static float[] lastBoat() {
        for (int i = boat.length - 1; i >= 0; i--) if (boat[i] != null) return boat[i];
        return new float[6];
    }

    // ------------------------------------------------------------------ every frame

    /**
     * The camera of this frame: {x, y, z, yaw, pitch} on a smooth curve through the camera of every tick
     * (the path Flashback flies), or null when the scene does not drive the camera.
     */
    public static double[] camera(float tickProgress) {
        if (!live()) return null;
        // entities show the step from the last tick to this one during this frame; the camera follows the same clock
        float t = readyAt < 0 ? 0f : Math.max(0f, clock - 1 + tickProgress);
        int i = (int) Math.floor(t);
        float f = t - i;
        double[] r = new double[5];
        for (int k = 0; k < 5; k++) {
            float p0 = at(i - 1, k), p1 = at(i, k), p2 = at(i + 1, k), p3 = at(i + 2, k);
            if (k >= 3) { // angles: unwrap around p1
                p0 = p1 + MathHelper.wrapDegrees(p0 - p1);
                p2 = p1 + MathHelper.wrapDegrees(p2 - p1);
                p3 = p2 + MathHelper.wrapDegrees(p3 - p2);
            }
            r[k] = catmull(p0, p1, p2, p3, f);
        }
        head();
        return r;
    }

    private static float at(int i, int k) {
        return sCam[MathHelper.clamp(i, 0, sCam.length - 1)][k];
    }

    private static double catmull(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t, t3 = t2 * t;
        return 0.5 * (2 * p1 + (-p0 + p2) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2 + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }

    public static float fov() {
        return fov;
    }

    /** At the end of the recording he looks where the mouse points (smoothly, every frame). */
    private static void head() {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        if (actor == null || clock < sTicks || readyAt < 0) {
            lookYaw = Float.NaN;
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        float[] c = sCam[sCam.length - 1];
        // the mouse as a ray from the camera into the scene
        double sw = mc.getWindow().getScaledWidth(), shh = mc.getWindow().getScaledHeight();
        double nx = ObiHome.mouseX() / sw * 2 - 1, ny = 1 - ObiHome.mouseY() / shh * 2;
        double tan = Math.tan(Math.toRadians(fov) / 2), aspect = sw / shh;
        Vec3d fwd = Vec3d.fromPolar(c[4], c[3]);
        Vec3d right = fwd.crossProduct(new Vec3d(0, 1, 0)).normalize();
        Vec3d up = right.crossProduct(fwd);
        Vec3d dir = fwd.add(right.multiply(nx * tan * aspect)).add(up.multiply(ny * tan)).normalize();
        Vec3d eye = actor.getEyePos(), camPos = new Vec3d(c[0], c[1], c[2]);
        // he looks at a point on that ray between you and him: on him the cursor means "look at me"
        Vec3d target = camPos.add(dir.multiply(camPos.distanceTo(eye) * 0.6));
        Vec3d d = target.subtract(eye);
        float wantYaw = (float) (MathHelper.atan2(d.z, d.x) * 180 / Math.PI) - 90f;
        float wantPitch = (float) -(MathHelper.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180 / Math.PI);
        // not further than a real neck turns
        float body = actor.getBodyYaw();
        wantYaw = body + MathHelper.clamp(MathHelper.wrapDegrees(wantYaw - body), -75f, 75f);
        wantPitch = MathHelper.clamp(wantPitch, -60f, 60f);
        if (Float.isNaN(lookYaw)) {
            lookYaw = actor.getHeadYaw();
            lookPitch = actor.getPitch();
        }
        float k = 1f - (float) Math.exp(-dt * 7f);
        lookYaw += MathHelper.wrapDegrees(wantYaw - lookYaw) * k;
        lookPitch += (wantPitch - lookPitch) * k;
        actor.lookAt(lookYaw, lookPitch);
    }

    // ------------------------------------------------------------------ the player

    /** Your player in the scene: a client-only player that plays the recorded path tick by tick. */
    static final class Actor extends OtherClientPlayerEntity {
        Actor(ClientWorld w) {
            super(w, new GameProfile(UUID.randomUUID(), "OBI"));
            MinecraftClient mc = MinecraftClient.getInstance();
            // hat, jacket and sleeves of the skin like you show them
            byte parts = mc.player != null ? mc.player.getDataTracker().get(PLAYER_MODE_CUSTOMIZATION_ID) : (byte) 0x7f;
            this.getDataTracker().set(PLAYER_MODE_CUSTOMIZATION_ID, parts);
        }

        @Override
        public void tick() {
            if (sPlayer != null) {
                int t = Math.max(0, Math.min(sTicks, clock));
                float[] p = sPlayer[Math.min(sPlayer.length - 1, t)];
                boolean ride = p[7] >= 0 && boatEntity != null;
                if (!ride && hasVehicle()) stopRiding();
                else if (ride && !hasVehicle()) startRiding(boatEntity, true, true);
                // before the vanilla clock, so arms and legs swing with the step (it measures how far he moved)
                if (!hasVehicle()) setPosition(p[0], p[1], p[2]);
                float lastHead = getHeadYaw();
                if (clock < sTicks || Float.isNaN(lookYaw)) {
                    setYaw(p[3]);
                    setPitch(p[4]);
                    setHeadYaw(p[5]);
                }
                int pose = (int) p[6];
                setPose(pose == 1 ? EntityPose.GLIDING : pose == 3 ? EntityPose.SWIMMING : pose == 5 ? EntityPose.CROUCHING : EntityPose.STANDING);
                setSneaking(pose == 5);
                setSwimming(pose == 3);
                setFlag(GLIDING_FLAG_INDEX, pose == 1);
                super.tick();
                this.lastHeadYaw = lastHead;
            } else {
                super.tick();
            }
        }

        /** Head and look of this frame, without the step from the last clock. */
        void lookAt(float yaw, float pitch) {
            this.setHeadYaw(yaw);
            this.lastHeadYaw = yaw;
            this.setPitch(pitch);
            this.lastPitch = pitch;
        }
    }

    public static boolean isActor(Object e) {
        return e != null && e == actor;
    }

    // ------------------------------------------------------------------ files

    private static void read(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        sTicks = o.get("ticks").getAsInt();
        fov = o.has("fov") ? MathHelper.clamp(o.get("fov").getAsFloat(), 30f, 110f) : 100f;
        sCam = rows(o.getAsJsonArray("camera"));
        startChunks = o.has("startChunks") ? o.get("startChunks").getAsInt() : 0;
        sPlayer = rows(o.getAsJsonArray("player"));
        glides = false;
        for (float[] p : sPlayer) if ((int) p[6] == 1) glides = true;
        boat = null;
        boatType = -1;
        JsonArray v = o.getAsJsonArray("vehicles");
        if (v != null && !v.isEmpty()) {
            JsonObject b = v.get(0).getAsJsonObject();
            boatType = b.get("type").getAsInt();
            boat = rows(b.getAsJsonArray("track"));
        }
        if (sCam.length == 0 || sPlayer.length == 0) throw new IllegalStateException("empty scene");
        sTicks = Math.min(sTicks, Math.min(sCam.length, sPlayer.length) - 1);
    }

    private static float[][] rows(JsonArray a) {
        float[][] r = new float[a.size()][];
        for (int i = 0; i < r.length; i++) {
            if (a.get(i).isJsonNull()) continue;
            JsonArray row = a.get(i).getAsJsonArray();
            r[i] = new float[row.size()];
            for (int k = 0; k < row.size(); k++) r[i][k] = row.get(k).getAsFloat();
        }
        return r;
    }

    /** Unpacks the scene fresh each time (the world is changed by playing it), only into its own folder. */
    private static void unpack(Path zip, Path to) throws IOException {
        if (Files.exists(to)) {
            try (var s = Files.walk(to)) {
                for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
            }
        }
        Files.createDirectories(to);
        Path root = to.toAbsolutePath().normalize();
        long total = 0;
        try (InputStream in = Files.newInputStream(zip); ZipInputStream z = new ZipInputStream(in)) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                Path out = root.resolve(e.getName()).normalize();
                if (!out.startsWith(root)) throw new IOException("bad path in scene: " + e.getName());
                if (e.isDirectory()) {
                    Files.createDirectories(out);
                    continue;
                }
                Files.createDirectories(out.getParent());
                total += Files.copy(z, out);
                if (total > 200L * 1024 * 1024) throw new IOException("scene too big");
            }
        }
    }
}
