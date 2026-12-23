package de.onyx.cosmetics;

import de.onyx.cosmetics.mixin.DrawContextAccessor;
import de.onyx.cosmetics.mixin.SpecialGuiElementRendererAccessor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.TexturedQuadGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.EntityGuiElementRenderState;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Real 3D items in the menu that stand still: each one is drawn once into its own small picture and only again when
 * something about it changed, so a page full of tiles costs hardly more than a page of pictures. Growing, gliding and
 * fading move the finished picture.
 */
public final class Still {
    private Still() {}

    /** Counts up when textures may have changed: every picture is drawn again. */
    static int version;
    /** Game tests: how many pictures were really drawn. */
    static int drawn;

    /** One item; number picks its picture, key says what is in it. */
    public static final class Model extends ItemEntityRenderState {
        public final int number;
        private final ItemStack stack;
        private final float yaw;
        private final int made;
        private final Object extra;
        private Matrix3x2f pose;
        private float alpha;

        private Model(int number, ItemStack stack, float yaw, Object extra) {
            this.number = number;
            this.stack = stack;
            this.yaw = yaw;
            this.extra = extra;
            made = version;
        }

        private boolean like(Model o) {
            return o != null && made == o.made && yaw == o.yaw && java.util.Objects.equals(extra, o.extra) && ItemStack.areItemsAndComponentsEqual(stack, o.stack);
        }
    }

    /** Keeps the finished picture of one number (made by GuiRendererMixin). */
    public static final class Renderer extends EntityGuiElementRenderer {
        private Model last;
        private float size;

        public Renderer(VertexConsumerProvider.Immediate out) {
            super(out, MinecraftClient.getInstance().getEntityRenderDispatcher());
        }

        @Override
        protected boolean shouldBypassScaling(EntityGuiElementRenderState e) {
            return e.scale() == size && ((Model) e.renderState()).like(last);
        }

        @Override
        protected void render(EntityGuiElementRenderState e, MatrixStack m) {
            super.render(e, m);
            last = (Model) e.renderState();
            size = e.scale();
            drawn++;
        }

        @Override
        protected void renderElement(EntityGuiElementRenderState e, GuiRenderState out) {
            Model o = (Model) e.renderState();
            int c = Math.round(255f * Kit.clamp01(o.alpha)) * 0x01010101; // the picture's colours already carry their alpha
            var view = ((SpecialGuiElementRendererAccessor) (Object) this).obi$picture();
            out.addSimpleElementToCurrentLayer(new TexturedQuadGuiElementRenderState(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                TextureSetup.of(view, RenderSystem.getSamplerCache().get(FilterMode.LINEAR)), o.pose, e.x1(), e.y1(), e.x2(), e.y2(), 0f, 1f, 1f, 0f, c, e.scissorArea(), e.bounds()));
        }
    }

    /**
     * cx, cy: its middle, size: Kit pixels per block, zoom: how much bigger right now (1 = as drawn), a: how visible.
     * extra: what else decides how it looks (a skin that is still loading), or null.
     */
    static void draw(DrawContext g, ItemStack stack, float cx, float cy, float size, float zoom, float yaw, int number, Object extra, float a) {
        if (a <= 0.01f || stack.isEmpty()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        Model st = new Model(number, stack, yaw, extra);
        st.entityType = EntityType.ITEM;
        st.light = 0xF000F0;
        st.renderedAmount = 1;
        mc.getItemModelManager().clearAndUpdate(st.itemRenderState, stack, ItemDisplayContext.FIXED, mc.world, null, 0);
        if (st.itemRenderState.isEmpty()) return;
        var box = st.itemRenderState.getModelBoundingBox();
        // everything fills its place the same, however big it was modelled
        float big = (float) Math.max(box.getLengthY(), Math.max(box.getLengthX(), box.getLengthZ()));
        if (big > 0.01f) size /= Math.max(0.5f, Math.min(2.5f, big));
        int half = Math.max(1, Math.round(size * Math.max(0.9f, big * 0.95f) * Kit.U));
        // its own middle in the middle of the picture (an item is drawn standing on its lower edge)
        Vector3f mid = new Vector3f((float) box.getCenter().x, 0.1625f + (float) box.getLengthY() / 2f, (float) box.getCenter().z);
        Quaternionf rot = turned(yaw);
        st.pose = new Matrix3x2f(g.getMatrices()).translate(cx * Kit.U, cy * Kit.U).scale(zoom);
        st.alpha = a;
        ScreenRect clip = g.scissorStack.peekLast(), at = new ScreenRect(-half, -half, 2 * half, 2 * half).transformEachVertex(st.pose);
        if (clip != null) at = clip.intersection(at);
        if (at == null) return;
        ((DrawContextAccessor) g).obi$state().addSpecialElement(new EntityGuiElementRenderState(st, rot.transform(mid, new Vector3f()).negate(), rot, null, -half, -half, half, half, size * Kit.U, clip, at));
    }

    /** A little from above, turned around its own axis. */
    static Quaternionf turned(float yaw) {
        return new Quaternionf().rotateZ((float) Math.PI).rotateX(-0.35f).rotateY(yaw);
    }
}
