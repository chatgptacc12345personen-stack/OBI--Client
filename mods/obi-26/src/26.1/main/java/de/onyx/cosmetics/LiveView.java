package de.onyx.cosmetics;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Shows you in the running game beside the settings: from the front (or behind), or your hand in first person. Only the
 * camera on this PC moves; the player never turns and nothing goes to the server. stop() is the one place that brings the
 * camera back, and tick() calls it as soon as no OBI menu wants the view any more, whatever closed it.
 */
public final class LiveView {
    private LiveView() {}

    /** What is shown: nothing, you from the front, you from behind, your hand, what is around you. */
    enum Look { OFF, FRONT, BEHIND, HAND, FREE }

    /** How high you stand in the picture, and the closest the camera may come before a drawn figure takes over. */
    private static final float SHARE = 0.52f, CLOSE = 1.15f, ROOM = 1.45f;

    private static Look look = Look.OFF;
    private static CameraType before, ours;
    private static ClientLevel world;
    private static float base, turn, tilt;
    private static boolean tight;

    /** Read every frame by the camera and the hand. */
    public static boolean active() {
        return look != Look.OFF;
    }

    /** A world of your own to look at: not the lobby, not its scene, not somebody else's eyes. */
    static boolean possible() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.player != null && !ObiStage.owning() && !mc.player.isDeadOrDying() && !mc.player.isSpectator() && mc.getCameraEntity() == mc.player;
    }

    static void show(Look want) {
        if (want == Look.OFF || !possible()) {
            stop();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (look == Look.OFF) {
            before = ours = mc.options.getCameraType();
            world = mc.level;
            tight = false;
        }
        if (want != look && want != Look.HAND) {
            base = mc.player.yBodyRot + (want == Look.FRONT ? 180f - 18f : 18f);
            turn = 0f;
            tilt = 7f;
        }
        if (want != look && want == Look.FREE) turn = tilt = 0f;
        look = want;
        set(want());
    }

    /** Your hand, looking around, or no room for the camera: through your own eyes; else from outside. */
    private static CameraType want() {
        return look == Look.HAND || look == Look.FREE || tight ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_FRONT;
    }

    private static void set(CameraType p) {
        Minecraft mc = Minecraft.getInstance();
        CameraType was = mc.options.getCameraType();
        ours = p;
        if (was == p) return;
        mc.options.setCameraType(p);
        if (was.isFirstPerson() != p.isFirstPerson()) mc.gameRenderer.checkEntityPostEffect(p.isFirstPerson() ? mc.getCameraEntity() : null);
        mc.levelRenderer.needsUpdate();
    }

    /** Everything as before; if something else changed the camera meanwhile, that stays. */
    static void stop() {
        if (look == Look.OFF) return;
        look = Look.OFF;
        if (Minecraft.getInstance().options.getCameraType() == ours) set(before);
        world = null;
    }

    /** Once per tick: nobody wants the view any more, you died, or this is another world. */
    static void tick(Minecraft mc) {
        if (look == Look.OFF) return;
        if (!(mc.screen instanceof ObiMenu m) || !m.live() || mc.level != world || !possible()) stop();
        else if (want() != ours) set(want()); // no room for the camera, or room again
    }

    /** The mouse walks around you, or pulls the view along. */
    static void drag(float dx, float dy) {
        if (look == Look.FREE) {
            float pitch = Minecraft.getInstance().player.getXRot();
            turn -= dx * 0.1f;
            tilt = Mth.clamp(tilt - dy * 0.1f, -90f - pitch, 90f - pitch);
            return;
        }
        turn += dx * 0.35f;
        tilt = Mth.clamp(tilt + dy * 0.25f, -30f, 60f);
    }

    /** No room for the camera (or no world): the menu draws a figure instead. */
    static boolean figure() {
        return look != Look.HAND && (look == Look.OFF || tight);
    }

    /** Looking around from your own eyes: {yaw, pitch}; null: the game's own view. The player does not turn. */
    public static float[] around(Entity me, float t) {
        return look != Look.FREE || turn == 0f && tilt == 0f ? null : new float[]{me.getViewYRot(t) + turn, Mth.clamp(me.getViewXRot(t) + tilt, -90f, 90f)};
    }

    private static float half() {
        return (float) Math.tan(Math.toRadians(Minecraft.getInstance().options.fov().get()) / 2.0);
    }

    private static float aspect() {
        var w = Minecraft.getInstance().getWindow();
        return w.getWidth() / (float) Math.max(1, w.getHeight());
    }

    /** Where the camera stands: {x, y, z, yaw, pitch}; null while the game keeps its own camera. */
    public static double[] camera(Level area, Entity me, float t) {
        if (look != Look.FRONT && look != Look.BEHIND) return null;
        float scale = me instanceof LivingEntity l ? l.getScale() : 1f, h = half();
        Vec3 mid = new Vec3(Mth.lerp(t, me.xo, me.getX()), Mth.lerp(t, me.yo, me.getY()) + me.getBbHeight() * 0.52f, Mth.lerp(t, me.zo, me.getZ()));
        float yaw = base + turn, dist = 1.8f * scale / (SHARE * 2f * h);
        double r = Math.toRadians(yaw);
        // you stand in the middle of what the menu leaves free
        double aside = dist * h * aspect() * (SettingsPanel.RIGHT / Kit.WM);
        Vec3 off = Vec3.directionFromRotation(tilt, yaw).scale(-dist).add(-Math.cos(r) * aside, 0, -Math.sin(r) * aside);
        // walls: the camera comes closer along the same line, so you stay at the same place of the picture
        double full = off.length(), free = full;
        for (int i = 0; i < 8; i++) {
            Vec3 a = mid.add(((i & 1) * 2 - 1) * 0.12, ((i >> 1 & 1) * 2 - 1) * 0.12, ((i >> 2 & 1) * 2 - 1) * 0.12);
            HitResult hit = area.clip(new ClipContext(a, a.add(off), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, me));
            if (hit.getType() != HitResult.Type.MISS) free = Math.min(free, hit.getLocation().distanceTo(a));
        }
        double room = dist * free / full / scale;
        tight = tight ? room < ROOM : room < CLOSE;
        Vec3 at = mid.add(off.scale(free / full));
        return new double[]{at.x, at.y, at.z, yaw, tilt};
    }

    /** How far the hand moves to the left so the settings do not cover it (blocks). */
    public static float handAside() {
        Minecraft mc = Minecraft.getInstance();
        if (look != Look.HAND || mc.options.mainHand().get() != HumanoidArm.RIGHT) return 0f;
        // the hand is drawn with a view of 70 degrees, its item 0.56 to the right and 0.72 in front of you
        float want = (Kit.WM - SettingsPanel.RIGHT) / Kit.WM * 0.62f * 2f - 1f;
        return Math.max(0f, 0.56f - want * 0.72f * 0.7f * aspect());
    }
}
