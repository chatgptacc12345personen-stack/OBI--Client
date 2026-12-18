package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;

/**
 * Your player as a real 3D model in the OBI main menu, with the skin you play with right now: the OBI
 * skin from the Studio if you wear one, otherwise your Minecraft skin. Posed by hand every frame (walk
 * cycle, reaching up, pulling, looking at the mouse) and drawn with Minecraft's own skin renderer.
 */
final class ObiActor {
    private ObiActor() {}

    /** Joint angles in radians; yaw of the whole body in degrees (0 = facing you, +90 = walking right), but a positive head yaw looks left. */
    static final class Pose {
        float bodyYaw, headYaw, headPitch, rightArm, rightArmRoll, leftArm, leftArmRoll, rightLeg, leftLeg, bob;
        /** Whole body tipped over in the screen plane, degrees around the feet (negative = falls to the left). */
        float roll;
    }

    private static PlayerEntityModel wide, slim;
    private static java.util.function.Supplier<SkinTextures> skin;

    static void reset() {
        skin = null;
    }

    /** The skin he wears. */
    static Identifier texture() {
        Visuals v = Visuals.current;
        if (v != null && v.skin) return Identifier.of("obi", "textures/entity/skin.png");
        MinecraftClient mc = MinecraftClient.getInstance();
        if (skin == null) skin = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
        return skin.get().body().texturePath();
    }

    /** Your own figure (it wears your outfit), not somebody else's. */
    static boolean own(PlayerEntityModel m) {
        return m != null && (m == wide || m == slim);
    }

    private static PlayerEntityModel model(boolean isSlim) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (wide == null) {
            wide = new PlayerEntityModel(mc.getLoadedEntityModels().getModelPart(EntityModelLayers.PLAYER), false);
            slim = new PlayerEntityModel(mc.getLoadedEntityModels().getModelPart(new net.minecraft.client.render.entity.model.EntityModelLayer(Identifier.ofVanilla("player_slim"), "main")), true);
        }
        return isSlim ? slim : wide;
    }

    /**
     * Draws the player standing with the feet at (feetX, feetY), s GUI units per block (about 2 blocks tall).
     */
    static void draw(DrawContext g, float feetX, float feetY, float s, Pose p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Identifier tex;
        boolean isSlim;
        Visuals v = Visuals.current;
        if (v != null && v.skin) {
            tex = Identifier.of("obi", "textures/entity/skin.png");
            isSlim = v.skinSlim;
        } else {
            if (skin == null) skin = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
            SkinTextures st = skin.get();
            tex = st.body().texturePath();
            isSlim = st.model() == PlayerSkinType.SLIM;
        }
        draw(g, feetX, feetY, s, p, model(isSlim), tex);
    }

    /** Somebody else's figure: every figure in a picture needs its own model. */
    static void draw(DrawContext g, float feetX, float feetY, float s, Pose p, PlayerEntityModel m, Identifier tex) {
        m.getRootPart().traverse().forEach(part -> part.resetTransform());
        m.head.yaw = p.headYaw;
        m.head.pitch = p.headPitch;
        m.rightArm.pitch = p.rightArm;
        m.rightArm.roll = p.rightArmRoll;
        m.leftArm.pitch = p.leftArm;
        m.leftArm.roll = p.leftArmRoll;
        m.rightLeg.pitch = p.rightLeg;
        m.leftLeg.pitch = p.leftLeg;

        // the renderer centres the model in the box; keep the box symmetric around the body centre
        float cy = feetY - 1.25f * s - p.bob * s;
        // (it hangs from the bottom edge: wings and halos get more room on top and beside him)
        float side = own(m) ? 2.4f : 1.3f, up = own(m) ? 1.2f : 0f;
        int half = Math.round(1.35f * s), x1 = Math.round(feetX - side * s), x2 = Math.round(feetX + side * s);
        int y1 = Math.round(cy) - half - Math.round(up * s), y2 = Math.round(cy) + half;
        if (p.roll == 0f) {
            g.addPlayerSkin(m, tex, s, -4f, p.bodyYaw, -1.0625f, x1, y1, x2, y2);
            return;
        }
        // tipped over: turn the finished picture around his feet, lifted by half his thickness so he lies on the ground
        float rad = (float) Math.toRadians(p.roll);
        var mat = g.getMatrices();
        mat.pushMatrix();
        mat.translate(feetX, feetY - 0.25f * s * Math.abs((float) Math.sin(rad)));
        mat.rotate(rad);
        mat.translate(-feetX, -feetY);
        g.addPlayerSkin(m, tex, s, -4f, p.bodyYaw, -1.0625f, x1, y1, x2, y2);
        mat.popMatrix();
    }
}
