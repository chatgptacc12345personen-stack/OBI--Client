package de.onyx.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** Pictures made by OBI itself, given to the game as textures. */
public final class Pictures {
    private Pictures() {}

    private static final Map<Identifier, TextureResources> MADE = new HashMap<>();

    /** Takes the picture over: it is copied to the graphics card and closed. */
    static void put(Identifier id, String label, NativeImage img, boolean smooth) {
        try (img) {
            keep(id, label, img, smooth);
        }
    }

    /** Like put, but the picture stays open so that it can be changed and sent again. */
    static TextureResources keep(Identifier id, String label, NativeImage img, boolean smooth) {
        var samplers = RenderSystem.getSamplerCache();
        TextureResources t = TextureResources.from2dImage(() -> label, img, smooth ? samplers.getClampToEdge(FilterMode.LINEAR) : samplers.getRepeat(FilterMode.NEAREST));
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(t));
        TextureResources old = MADE.put(id, t);
        if (old != null) old.close();
        return t;
    }

    static void release(Identifier id) {
        Minecraft.getInstance().getTextureManager().release(id);
        TextureResources old = MADE.remove(id);
        if (old != null) old.close();
    }
}
