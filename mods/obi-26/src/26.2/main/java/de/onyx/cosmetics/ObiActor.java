package de.onyx.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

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

    private static PlayerModel wide, slim;
    private static java.util.function.Supplier<PlayerSkin> skin;

    static void reset() {
        skin = null;
    }

    /** The skin he wears. */
    static Identifier texture() {
        Visuals v = Visuals.current;
        if (v != null && v.skin) return Identifier.fromNamespaceAndPath("obi", "textures/entity/skin.png");
        Minecraft mc = Minecraft.getInstance();
        if (skin == null) skin = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
        return skin.get().body().texturePath();
    }

    /** Your own figure (it wears your outfit), not somebody else's. */
    static boolean own(PlayerModel m) {
        return m != null && (m == wide || m == slim);
    }

    private static PlayerModel model(boolean isSlim) {
        Minecraft mc = Minecraft.getInstance();
        if (wide == null) {
            wide = new PlayerModel(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            slim = new PlayerModel(mc.getEntityModels().bakeLayer(new net.minecraft.client.model.geom.ModelLayerLocation(Identifier.withDefaultNamespace("player_slim"), "main")), true);
        }
        return isSlim ? slim : wide;
    }

    /**
     * Draws the player standing with the feet at (feetX, feetY), s GUI units per block (about 2 blocks tall).
     */
    static void draw(GuiGraphicsExtractor g, float feetX, float feetY, float s, Pose p) {
        Minecraft mc = Minecraft.getInstance();
        Identifier tex;
        boolean isSlim;
        Visuals v = Visuals.current;
        if (v != null && v.skin) {
            tex = Identifier.fromNamespaceAndPath("obi", "textures/entity/skin.png");
            isSlim = v.skinSlim;
        } else {
            if (skin == null) skin = mc.getSkinManager().createLookup(mc.getGameProfile(), false);
            PlayerSkin st = skin.get();
            tex = st.body().texturePath();
            isSlim = st.model() == PlayerModelType.SLIM;
        }
        draw(g, feetX, feetY, s, p, model(isSlim), tex);
    }

    /** Somebody else's figure: every figure in a picture needs its own model. */
    static void draw(GuiGraphicsExtractor g, float feetX, float feetY, float s, Pose p, PlayerModel m, Identifier tex) {
        m.root().getAllParts().forEach(part -> part.resetPose());
        m.head.yRot = p.headYaw;
        m.head.xRot = p.headPitch;
        m.rightArm.xRot = p.rightArm;
        m.rightArm.zRot = p.rightArmRoll;
        m.leftArm.xRot = p.leftArm;
        m.leftArm.zRot = p.leftArmRoll;
        m.rightLeg.xRot = p.rightLeg;
        m.leftLeg.xRot = p.leftLeg;

        // the renderer centres the model in the box; keep the box symmetric around the body centre
        float cy = feetY - 1.25f * s - p.bob * s;
        // (it hangs from the bottom edge: wings and halos get more room on top and beside him)
        float side = own(m) ? 2.4f : 1.3f, up = own(m) ? 1.2f : 0f;
        int half = Math.round(1.35f * s), x1 = Math.round(feetX - side * s), x2 = Math.round(feetX + side * s);
        int y1 = Math.round(cy) - half - Math.round(up * s), y2 = Math.round(cy) + half;
        if (p.roll == 0f) {
            g.skin(Figure.of(m), tex, s, -4f, p.bodyYaw, -1.0625f, x1, y1, x2, y2);
            return;
        }
        // tipped over: turn the finished picture around his feet, lifted by half his thickness so he lies on the ground
        float rad = (float) Math.toRadians(p.roll);
        var mat = g.pose();
        mat.pushMatrix();
        mat.translate(feetX, feetY - 0.25f * s * Math.abs((float) Math.sin(rad)));
        mat.rotate(rad);
        mat.translate(-feetX, -feetY);
        g.skin(Figure.of(m), tex, s, -4f, p.bodyYaw, -1.0625f, x1, y1, x2, y2);
        mat.popMatrix();
    }
}
