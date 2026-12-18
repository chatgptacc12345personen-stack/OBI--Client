package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;

/** The sky colours of the active design, in step with Minecraft's own day and night. Overworld only. */
public final class SkyTint {
    private SkyTint() {}

    private static SkyConfig active() {
        var w = MinecraftClient.getInstance().world;
        return w == null || w.getRegistryKey() != World.OVERWORLD ? null : SkyConfig.current;
    }

    public static int sky(int c) {
        SkyConfig s = active();
        return s == null ? c : 0xFF000000 | scale(s.top(), dayFactor(s, c));
    }

    public static int fog(int c) {
        SkyConfig s = active();
        return s == null ? c : (c & 0xFF000000) | scale(s.fog(), dayFactor(s, c));
    }

    /** Keeps Minecraft's timing (alpha) and tints the glow with the design's horizon colour. */
    public static int sunset(int c) {
        SkyConfig s = active();
        return s == null ? c : (c & 0xFF000000) | (s.horizon() & 0xFFFFFF);
    }

    public static float stars(float f) {
        SkyConfig s = active();
        if (s == null) return f;
        return s.stars() <= 0f ? 0f : Math.min(1f, (s.dark() ? Math.max(f, 0.5f) : f) * (0.4f + 1.2f * s.stars()));
    }

    /** 1 at noon, low at night: taken from how bright Minecraft's own colour is right now. */
    private static float dayFactor(SkyConfig sky, int vanilla) {
        if (sky.dark()) return 1f;
        return Math.max(0.12f, Math.min(1f, SkyConfig.luminance(vanilla) / 0.55f));
    }

    private static int scale(int rgb, float f) {
        int r = Math.round(((rgb >> 16) & 255) * f), g = Math.round(((rgb >> 8) & 255) * f), b = Math.round((rgb & 255) * f);
        return (r << 16) | (g << 8) | b;
    }
}
