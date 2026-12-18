package de.onyx.cosmetics;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * The party members' figures in the lobby. Somebody who joins falls from the sky beside your own player, the two
 * turn to each other and clap hands. The newest always stands next to you, the others make room.
 */
public final class ObiParty {
    private ObiParty() {}

    /** Where they stand, in Kit pixels from your own player. */
    private static final float[] SLOT = {-175, 158, -335};
    private static final float FALL = 650, LAND = 1350, CLAP = 1950, END = 2700;

    private static final class Member {
        final String id;
        final PlayerEntityModel wide, slim;
        float x;
        long start;
        /** Claps hands after landing (only when he joins, not when the menu opens again). */
        boolean greets = true;
        long gone;
        float yaw, pitch;

        Member(String id) {
            this.id = id;
            var models = MinecraftClient.getInstance().getLoadedEntityModels();
            wide = new PlayerEntityModel(models.getModelPart(EntityModelLayers.PLAYER), false);
            slim = new PlayerEntityModel(models.getModelPart(new EntityModelLayer(Identifier.ofVanilla("player_slim"), "main")), true);
        }
    }

    /** Standing there, newest first; waiting: still to fall in. */
    private static final List<Member> here = new ArrayList<>(), waiting = new ArrayList<>();
    private static long nextFall;

    /** Which of the party renderers draws this model, -1 = none (your own player). */
    public static int rendererOf(PlayerEntityModel m) {
        for (int i = 0; i < here.size(); i++) if (here.get(i).wide == m || here.get(i).slim == m) return i;
        return -1;
    }

    /** The party is a different one now. */
    static void changed(ObiSocial.Party was, ObiSocial.Party now) {
        Set<String> want = new HashSet<>();
        if (now != null) want.addAll(now.members());
        want.remove(ObiSocial.me);
        waiting.removeIf(m -> !want.contains(m.id));
        for (Member m : here) if (m.gone == 0 && !want.contains(m.id)) m.gone = Kit.ms();
        for (Member m : here) if (m.gone == 0) want.remove(m.id);
        for (Member m : waiting) want.remove(m.id);
        here.removeIf(m -> m.gone != 0 && want.contains(m.id));
        for (String id : want) if (here.size() + waiting.size() < 3) waiting.add(new Member(id));
    }

    /** The lobby opened: everybody drops in again, after your own player. */
    static void opened() {
        here.removeIf(m -> m.gone != 0);
        for (Member m : here) m.greets = false;
        waiting.addAll(0, here);
        here.clear();
        nextFall = Kit.ms() + 1500;
    }

    private static float in(float t, float a, float b) {
        return Kit.ease((t - a) / (b - a));
    }

    private static Member greeting() {
        if (here.isEmpty()) return null;
        Member m = here.get(0);
        return m.greets && m.gone == 0 && Kit.ms() - m.start < END ? m : null;
    }

    /** Somebody is about to clap your hand. */
    static boolean busy() {
        Member m = greeting();
        return m != null && Kit.ms() - m.start > FALL;
    }

    /** The moves of the clap: facing each other, the hand near the viewer up and together. */
    private static void clap(ObiActor.Pose p, float t, int side) {
        float turn = in(t, LAND, LAND + 300) * (1f - in(t, CLAP + 350, END));
        float up = in(t, LAND + 150, CLAP - 120) * (1f - in(t, CLAP + 150, CLAP + 500));
        float hit = in(t, CLAP - 120, CLAP) * (1f - in(t, CLAP + 60, CLAP + 260));
        if (turn <= 0f) return;
        p.bodyYaw = MathHelper.lerp(turn, p.bodyYaw, 64f * side);
        p.headYaw = MathHelper.lerp(turn, p.headYaw, 0f);
        p.headPitch = MathHelper.lerp(turn, p.headPitch, -0.1f);
        float arm = -2.75f * up + 0.75f * hit;
        if (side > 0) p.rightArm = MathHelper.lerp(Math.max(up, hit), p.rightArm, arm);
        else p.leftArm = MathHelper.lerp(Math.max(up, hit), p.leftArm, arm);
        p.bob += 0.1f * (float) Math.sin(Math.PI * Kit.clamp01((t - CLAP + 180) / 360f));
    }

    /** Your own player joins in. */
    static void own(ObiActor.Pose p) {
        Member m = greeting();
        if (m != null) clap(p, Kit.ms() - m.start, -1);
    }

    /** Draws everyone; feetX, feetY and s as for your own player (GUI units), a = how visible, jump = 0..1 on the way out. */
    static void draw(DrawContext g, float feetX, float feetY, float s, int mx, int my, float jump) {
        long now = Kit.ms();
        if (!waiting.isEmpty() && now >= nextFall && jump < 0.02f) {
            Member m = waiting.remove(0);
            m.start = now;
            m.x = SLOT[0];
            here.add(0, m);
            nextFall = now + (m.greets ? 3000 : 900);
        }
        here.removeIf(m -> m.gone != 0 && now - m.gone > 600);
        for (int i = here.size() - 1; i >= 0; i--) {
            Member m = here.get(i);
            float t = now - m.start, to = SLOT[Math.min(i, 2)], step = to - m.x;
            m.x += MathHelper.clamp(step * 0.09f, -9f, 9f);
            boolean walks = Math.abs(step) > 6f;
            float fx = feetX + m.x * Kit.U;
            ObiActor.Pose p = new ObiActor.Pose();
            if (t < FALL) {
                float k = t / FALL, fl = t / 45f;
                p.bob = (feetY / s + 2.4f) * (1f - k * k);
                p.rightArm = -2.6f + 0.5f * (float) Math.sin(fl);
                p.leftArm = -2.4f + 0.5f * (float) Math.sin(fl + 1.3f);
                p.rightArmRoll = 0.35f;
                p.leftArmRoll = -0.35f;
                p.rightLeg = 0.5f * (float) Math.sin(fl * 0.8f);
                p.leftLeg = -p.rightLeg;
                p.headPitch = 0.35f;
            } else {
                float d = Kit.clamp01((t - FALL) / (LAND - FALL)), dip = (float) Math.sin(Math.PI * Kit.clamp01(d * 1.5f));
                p.bob = -0.24f * dip;
                p.rightArm = MathHelper.lerp(Kit.ease((d - 0.45f) / 0.55f), MathHelper.lerp(Kit.ease(d * 4f), -2.6f, -1.1f), 0f);
                p.leftArm = p.rightArm * 0.9f;
                p.rightLeg = -0.4f * dip;
                p.leftLeg = 0.25f * dip;
                float lk = Kit.ease((d - 0.7f) / 0.3f), rest = m.x < 0 ? 14f : -18f;
                float tx = MathHelper.clamp((mx - fx) / (s * 4.5f), -1f, 1f) * 0.7f, ty = MathHelper.clamp((my - (feetY - 1.7f * s)) / (s * 5f), -1f, 1f) * 0.4f;
                m.yaw += (tx - m.yaw) * 0.11f;
                m.pitch += (ty - m.pitch) * 0.11f;
                p.bodyYaw = rest * lk;
                p.headYaw = (-m.yaw + (float) Math.toRadians(rest)) * lk;
                p.headPitch = MathHelper.lerp(lk, 0.35f * dip, m.pitch);
                float breath = (float) Math.sin(t / 850.0);
                p.rightArmRoll = 0.05f + breath * 0.02f;
                p.leftArmRoll = -p.rightArmRoll;
                if (walks) {
                    float sw = (float) Math.sin(t / 95.0);
                    p.bodyYaw = step > 0 ? 70f : -70f;
                    p.headYaw = 0f;
                    p.rightArm = sw * 0.7f;
                    p.leftArm = -sw * 0.7f;
                    p.rightLeg = -sw * 0.8f;
                    p.leftLeg = sw * 0.8f;
                }
                if (m.greets && i == 0) clap(p, t, 1);
                if (t > END) m.greets = false;
            }
            float a = 1f;
            if (m.gone != 0) { // leaves the way he came
                float q = (now - m.gone) / 600f;
                p.bob += q * q * (feetY / s + 2.4f);
                p.rightArm = p.leftArm = -2.9f;
                a = 1f - q;
            }
            p.bob += jump * jump * 4.5f;
            if (jump > 0f) p.rightArm = p.leftArm = -2.9f * Math.min(1f, jump * 3f);
            float air = Kit.clamp01(p.bob / 1.2f), kx = fx / Kit.U, ky = feetY / Kit.U;
            if (jump < 0.02f) Kit.glow(g, kx - 46, ky - 2, 92, 8, 4, 10, Kit.al(0x90000000, a * (1f - air)));
            SkinTextures st = skin(m.id);
            ObiActor.draw(g, fx, feetY, s, p, st.model() == PlayerSkinType.SLIM ? m.slim : m.wide, st.body().texturePath());
            float ta = Kit.ease((t - LAND) / 500f) * a * (jump < 0.02f ? 1f : 0f);
            if (ta > 0.01f) Kit.tag(g, kx, ky - (2.0f + Math.max(-0.5f, p.bob)) * 168f - 34 + 8 * (1f - ta), ta, ObiSocial.person(m.id).name,
                ObiSocial.party != null && ObiSocial.party.leader().equals(m.id) ? Ui.tr("Leitung", "Leader") : "Party");
        }
        // a flash of light where the hands meet
        Member m = greeting();
        if (m != null) {
            float q = (now - m.start - CLAP) / 420f;
            if (q > 0f && q < 1f) {
                float cx = feetX / Kit.U + SLOT[0] / 2f, cy = feetY / Kit.U - 1.72f * 168f, r = 14 + 54 * Kit.easeOut(q);
                Kit.glow(g, cx - r / 2, cy - r / 2, r, r, r / 2, 26, Kit.al(0xFF000000 | Ui.light(Ui.accent(), 0.55f), 0.9f * (1f - q)));
                for (int i = 0; i < 8; i++) {
                    double w = i * Math.PI / 4 + 0.3;
                    float px = cx + (float) Math.cos(w) * r, py = cy + (float) Math.sin(w) * r, z = 6f * (1f - q);
                    Kit.fill(g, px - z / 2, py - z / 2, z, z, z / 2, Kit.al(0xFFFFFFFF, 1f - q));
                }
            }
        }
    }

    static SkinTextures skin(String id) {
        ObiSocial.Person who = ObiSocial.person(id);
        return who.skin != null ? who.skin.get() : DefaultSkinHelper.getSkinTextures(ObiSocial.uuid(id));
    }
}
