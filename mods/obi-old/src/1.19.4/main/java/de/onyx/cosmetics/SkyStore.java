package de.onyx.cosmetics;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Up to 1.21.10 a sky chosen in the game is still written to sky.json, as before; only 1.21.11 keeps its own file. */
final class SkyStore {
    private SkyStore() {}

    /** sky: null = Minecraft's own. */
    record Look(String key, String name, SkyConfig sky) {}

    static void start() {
        SkyConfig.current = ObiMenu.off().contains("sky") ? null : SkyConfig.load(OnyxCosmetics.skyFile());
    }

    static List<Look> list() {
        List<Look> out = new ArrayList<>();
        out.add(new Look("", Ui.tr("Minecraft-Himmel", "Minecraft sky"), null));
        for (ObiHome.Sky s : ObiHome.skies()) {
            SkyConfig c = null;
            try {
                c = SkyConfig.parse(s.sky().toString());
            } catch (RuntimeException ignored) {
            }
            out.add(new Look(s.id(), s.name(), c));
        }
        return out;
    }

    static List<Look> lobby() {
        List<Look> all = list();
        return all.subList(0, Math.min(7, all.size()));
    }

    /** "" = no sky.json. */
    static String picked() {
        try {
            JsonElement cur = JsonParser.parseString(Files.readString(OnyxCosmetics.skyFile()));
            for (ObiHome.Sky s : ObiHome.skies()) if (s.sky().equals(cur)) return s.id();
            return "launcher";
        } catch (Exception e) {
            return "";
        }
    }

    static void pick(String key) {
        Path f = OnyxCosmetics.skyFile();
        try {
            Files.createDirectories(f.getParent());
            if (key.isEmpty()) Files.deleteIfExists(f);
            else for (ObiHome.Sky s : ObiHome.skies()) if (s.id().equals(key)) Files.writeString(f, s.sky().toString());
            ObiHome.choice("sky", key.isEmpty() ? "none" : key);
            SkyConfig.current = key.isEmpty() ? null : SkyConfig.load(f);
            if (!key.isEmpty() && ObiMenu.off().contains("sky")) ObiMenu.set("sky", true); // picking a sky switches the sky back on
        } catch (Exception e) {
            OnyxCosmetics.LOG.warn("OBI: could not switch sky: {}", e.toString());
        }
    }
}
