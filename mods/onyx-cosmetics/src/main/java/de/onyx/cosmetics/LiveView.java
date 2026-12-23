package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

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
    private static Perspective before, ours;
    private static ClientWorld world;
    private static float base, turn, tilt;
    private static boolean tight;

    /** Read every frame by the camera and the hand. */
    public static boolean active() {
        return look != Look.OFF;
    }

    /** A world of your own to look at: not the lobby, not its scene, not somebody else's eyes. */
    static boolean possible() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.world != null && mc.player != null && !ObiStage.owning() && !mc.player.isDead() && !mc.player.isSpectator() && mc.getCameraEntity() == mc.player;
    }

    static void show(Look want) {
        if (want == Look.OFF || !possible()) {
            stop();
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (look == Look.OFF) {
            before = ours = mc.options.getPerspective();
            world = mc.world;
            tight = false;
        }
        if (want != look && want != Look.HAND) {
            base = mc.player.bodyYaw + (want == Look.FRONT ? 180f - 18f : 18f);
            turn = 0f;
            tilt = 7f;
        }
        if (want != look && want == Look.FREE) turn = tilt = 0f;
        look = want;
        set(want());
    }

    /** Your hand, looking around, or no room for the camera: through your own eyes; else from outside. */
    private static Perspective want() {
        return look == Look.HAND || look == Look.FREE || tight ? Perspective.FIRST_PERSON : Perspective.THIRD_PERSON_FRONT;
    }

    private static void set(Perspective p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Perspective was = mc.options.getPerspective();
        ours = p;
        if (was == p) return;
        mc.options.setPerspective(p);
        if (was.isFirstPerson() != p.isFirstPerson()) mc.gameRenderer.onCameraEntitySet(p.isFirstPerson() ? mc.getCameraEntity() : null);
        mc.worldRenderer.scheduleTerrainUpdate();
    }

    /** Everything as before; if something else changed the camera meanwhile, that stays. */
    static void stop() {
        if (look == Look.OFF) return;
        look = Look.OFF;
        if (MinecraftClient.getInstance().options.getPerspective() == ours) set(before);
        world = null;
    }

    /** Once per tick: nobody wants the view any more, you died, or this is another world. */
    static void tick(MinecraftClient mc) {
        if (look == Look.OFF) return;
        if (!(mc.currentScreen instanceof ObiMenu m) || !m.live() || mc.world != world || !possible()) stop();
        else if (want() != ours) set(want()); // no room for the camera, or room again
    }

    /** The mouse walks around you, or pulls the view along. */
    static void drag(float dx, float dy) {
        if (look == Look.FREE) {
            float pitch = MinecraftClient.getInstance().player.getPitch();
            turn -= dx * 0.1f;
            tilt = MathHelper.clamp(tilt - dy * 0.1f, -90f - pitch, 90f - pitch);
            return;
        }
        turn += dx * 0.35f;
        tilt = MathHelper.clamp(tilt + dy * 0.25f, -30f, 60f);
    }

    /** No room for the camera (or no world): the menu draws a figure instead. */
    static boolean figure() {
        return look != Look.HAND && (look == Look.OFF || tight);
    }

    /** Looking around from your own eyes: {yaw, pitch}; null: the game's own view. The player does not turn. */
    public static float[] around(Entity me, float t) {
        return look != Look.FREE || turn == 0f && tilt == 0f ? null : new float[]{me.getYaw(t) + turn, MathHelper.clamp(me.getPitch(t) + tilt, -90f, 90f)};
    }

    private static float half() {
        return (float) Math.tan(Math.toRadians(MinecraftClient.getInstance().options.getFov().getValue()) / 2.0);
    }

    private static float aspect() {
        var w = MinecraftClient.getInstance().getWindow();
        return w.getFramebufferWidth() / (float) Math.max(1, w.getFramebufferHeight());
    }

    /** Where the camera stands: {x, y, z, yaw, pitch}; null while the game keeps its own camera. */
    public static double[] camera(World area, Entity me, float t) {
        if (look != Look.FRONT && look != Look.BEHIND) return null;
        float scale = me instanceof LivingEntity l ? l.getScale() : 1f, h = half();
        Vec3d mid = new Vec3d(MathHelper.lerp(t, me.lastX, me.getX()), MathHelper.lerp(t, me.lastY, me.getY()) + me.getHeight() * 0.52f, MathHelper.lerp(t, me.lastZ, me.getZ()));
        float yaw = base + turn, dist = 1.8f * scale / (SHARE * 2f * h);
        double r = Math.toRadians(yaw);
        // you stand in the middle of what the menu leaves free
        double aside = dist * h * aspect() * (SettingsPanel.RIGHT / Kit.WM);
        Vec3d off = Vec3d.fromPolar(tilt, yaw).multiply(-dist).add(-Math.cos(r) * aside, 0, -Math.sin(r) * aside);
        // walls: the camera comes closer along the same line, so you stay at the same place of the picture
        double full = off.length(), free = full;
        for (int i = 0; i < 8; i++) {
            Vec3d a = mid.add(((i & 1) * 2 - 1) * 0.12, ((i >> 1 & 1) * 2 - 1) * 0.12, ((i >> 2 & 1) * 2 - 1) * 0.12);
            HitResult hit = area.raycast(new RaycastContext(a, a.add(off), RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, me));
            if (hit.getType() != HitResult.Type.MISS) free = Math.min(free, hit.getPos().distanceTo(a));
        }
        double room = dist * free / full / scale;
        tight = tight ? room < ROOM : room < CLOSE;
        Vec3d at = mid.add(off.multiply(free / full));
        return new double[]{at.x, at.y, at.z, yaw, tilt};
    }

    /** How far the hand moves to the left so the settings do not cover it (blocks). */
    public static float handAside() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (look != Look.HAND || mc.options.getMainArm().getValue() != Arm.RIGHT) return 0f;
        // the hand is drawn with a view of 70 degrees, its item 0.56 to the right and 0.72 in front of you
        float want = (Kit.WM - SettingsPanel.RIGHT) / Kit.WM * 0.62f * 2f - 1f;
        return Math.max(0f, 0.56f - want * 0.72f * 0.7f * aspect());
    }
}
