package de.onyx.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.onyx.cosmetics.fx.SkyMath;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The sky design written by the OBI launcher (config/obi-cosmetics/sky.json). Immutable.
 * Version 2 carries a 4-stop gradient (zenith, mid, horizon, fog); version 1 only top/horizon/fog.
 * auroraAcross: northern lights colored left (auroraA) to right (auroraB) instead of bottom to top.
 * objects: AI-placed black holes, galaxies, comets and stars (SkyMath.objectsMesh), at most 6.
 * figure: optional figure cut out of a picture, standing in the sky (SkyMath.figureMesh), null = none.
 * layers: moving patterns over the gradient, drawn by a shader (SkyDome.drawPattern), at most 2.
 * photo: optional panorama from a photo, SkyMath.PHOTO_W × PHOTO_H RGB pixels (row 0 = lowest), null = gradient.
 */
public record SkyConfig(int zenith, int mid, int horizon, int fog, boolean dark, float aurora, int auroraA, int auroraB,
                        float stars, boolean milkyway, boolean sun, boolean moon, boolean clouds, boolean planets,
                        boolean nebula, float meteors, int[] photo, boolean auroraAcross,
                        java.util.List<SkyMath.SkyObj> objects, Figure figure, java.util.List<Layer> layers) {

    /** Order = the numbers in shaders/include/sky_patterns.glsl and PATTERNS in the launcher (skyPattern.ts). */
    public static final java.util.List<String> PATTERNS = java.util.List.of("web", "strands", "cells", "hex", "grid", "silk", "lightning", "vortex", "smoke",
            "rain", "bokeh", "crystal", "ripples", "mandala", "circuit", "embers", "beams", "warp");
    public static final int MAX_LAYERS = 2;

    /** scale: density, speed: 0 stands still, strength: brightness. */
    public record Layer(int type, int color, int color2, float scale, float speed, float strength) {}

    static java.util.List<Layer> layers(JsonObject o) {
        java.util.List<Layer> out = new java.util.ArrayList<>();
        try {
            if (!o.has("layers") || !o.get("layers").isJsonArray()) return out;
            for (var e : o.getAsJsonArray("layers")) {
                if (out.size() >= MAX_LAYERS) break;
                if (!e.isJsonObject()) continue;
                JsonObject j = e.getAsJsonObject();
                int type = PATTERNS.indexOf(j.has("type") ? j.get("type").getAsString() : "");
                if (type < 0) continue;
                out.add(new Layer(type, rgb(j, "color", 0x2F6BFF), rgb(j, "color2", 0xFFFFFF),
                        (float) clampNum(j, "scale", 1, 0.4, 3), (float) clampNum(j, "speed", 1, 0, 3), (float) clampNum(j, "strength", 1, 0.15, 1.5)));
            }
        } catch (RuntimeException e) {
            // keep what parsed so far
        }
        return java.util.List.copyOf(out);
    }


    /** px: w·h ARGB pixels, row 0 = top; size: height in degrees; copies: how often it stands around you. */
    public record Figure(int w, int h, int[] px, double size, int copies) {}

    static Figure figure(JsonObject o) {
        try {
            if (!o.has("figure") || o.get("figure").isJsonNull()) return null;
            JsonObject p = o.getAsJsonObject("figure");
            int w = p.get("w").getAsInt(), h = p.get("h").getAsInt();
            if (w < 4 || h < 4 || w > 200 || h > 200) return null;
            byte[] b = java.util.Base64.getDecoder().decode(p.get("rgba").getAsString());
            if (b.length != w * h * 4) return null;
            int[] px = new int[w * h];
            for (int i = 0; i < px.length; i++) px[i] = ((b[i * 4 + 3] & 255) << 24) | ((b[i * 4] & 255) << 16) | ((b[i * 4 + 1] & 255) << 8) | (b[i * 4 + 2] & 255);
            return new Figure(w, h, px, clampNum(p, "size", 60, 20, 80), (int) clampNum(p, "copies", 1, 1, 4));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** null = no design selected, vanilla sky. */
    public static volatile SkyConfig current;

    /** v1 name of the zenith color. */
    public int top() {
        return zenith;
    }

    public static float luminance(int rgb) {
        return (0.2126f * ((rgb >> 16) & 255) + 0.7152f * ((rgb >> 8) & 255) + 0.0722f * (rgb & 255)) / 255f;
    }

    public static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    static int rgb(JsonObject o, String key, int fallback) {
        try {
            return Integer.parseInt(o.get(key).getAsString(), 16) & 0xFFFFFF;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    static float num(JsonObject o, String key, float fallback, float max) {
        try {
            return Math.max(0f, Math.min(max, o.get(key).getAsFloat()));
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    static boolean bool(JsonObject o, String key, boolean fallback) {
        try {
            return o.get(key).getAsBoolean();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    /** Base64 of PHOTO_W·PHOTO_H·3 bytes; anything else = no photo. */
    static int[] photo(JsonObject o) {
        try {
            if (!o.has("photo") || o.get("photo").isJsonNull()) return null;
            JsonObject p = o.getAsJsonObject("photo");
            if (p.get("w").getAsInt() != SkyMath.PHOTO_W || p.get("h").getAsInt() != SkyMath.PHOTO_H) return null;
            byte[] b = java.util.Base64.getDecoder().decode(p.get("rgb").getAsString());
            if (b.length != SkyMath.PHOTO_W * SkyMath.PHOTO_H * 3) return null;
            int[] out = new int[b.length / 3];
            for (int i = 0; i < out.length; i++) out[i] = ((b[i * 3] & 255) << 16) | ((b[i * 3 + 1] & 255) << 8) | (b[i * 3 + 2] & 255);
            return out;
        } catch (RuntimeException e) {
            return null;
        }
    }

    static double clampNum(JsonObject o, String key, double fallback, double lo, double hi) {
        try {
            double d = o.get(key).getAsDouble();
            return Double.isFinite(d) ? Math.max(lo, Math.min(hi, d)) : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    /** Known types only, numbers clamped like the launcher (sky.ts objectsOk); broken entries are skipped. */
    static java.util.List<SkyMath.SkyObj> objects(JsonObject o) {
        java.util.List<SkyMath.SkyObj> out = new java.util.ArrayList<>();
        try {
            if (!o.has("objects") || !o.get("objects").isJsonArray()) return out;
            for (var e : o.getAsJsonArray("objects")) {
                if (out.size() >= 6) break;
                if (!e.isJsonObject()) continue;
                JsonObject j = e.getAsJsonObject();
                String type = j.has("type") ? j.get("type").getAsString() : "";
                if (!java.util.List.of("black_hole", "galaxy", "comet", "star").contains(type)) continue;
                double az = ((clampNum(j, "az", 0, -720, 720) % 360) + 360) % 360;
                out.add(new SkyMath.SkyObj(type, az, clampNum(j, "el", 30, 3, 88), clampNum(j, "size", 10, 1, 35),
                        rgb(j, "color", 0xFFB366), rgb(j, "color2", 0xFFFFFF), clampNum(j, "tilt", 0, -360, 360)));
            }
        } catch (RuntimeException e) {
            // keep what parsed so far
        }
        return java.util.List.copyOf(out);
    }

    public static SkyConfig parse(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        int zenith = o.has("zenith") ? rgb(o, "zenith", 0x3466D9) : rgb(o, "top", 0x78A7FF);
        int horizon = rgb(o, "horizon", 0xC0D8FF);
        int fog = rgb(o, "fog", horizon);
        int mid = o.has("mid") ? rgb(o, "mid", mix(zenith, horizon, 0.5f)) : mix(zenith, horizon, 0.45f);
        boolean dark = o.has("dark") ? bool(o, "dark", false) : luminance(zenith) < 0.12f;
        return new SkyConfig(zenith, mid, horizon, fog, dark,
                num(o, "aurora", 0f, 1.5f), rgb(o, "auroraA", 0x1FBF7A), rgb(o, "auroraB", 0x1F9E95),
                num(o, "stars", 0.5f, 1f), bool(o, "milkyway", false), bool(o, "sun", true), bool(o, "moon", true), bool(o, "clouds", true),
                bool(o, "planets", false), bool(o, "nebula", false), num(o, "meteors", 0.5f, 1f), photo(o),
                bool(o, "auroraAcross", false), objects(o), figure(o), layers(o));
    }

    public static SkyConfig load(Path file) {
        try {
            return Files.isRegularFile(file) ? parse(Files.readString(file)) : null;
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("ONYX sky design could not be read, using the vanilla sky: {}", e.toString());
            return null;
        }
    }
}
