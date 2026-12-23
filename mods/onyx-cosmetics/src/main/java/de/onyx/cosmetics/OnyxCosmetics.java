package de.onyx.cosmetics;

import de.onyx.cosmetics.mixin.SpecialModelTypesAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/** Client-only. Reads the sky design once at start; the launcher rewrites it before each game start. */
public class OnyxCosmetics implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("obi-cosmetics");

    public static Path skyFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("sky.json");
    }

    public static Path visualsFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("visuals.json");
    }

    /** Once per client tick. */
    public static void tick() {
        Weapons.tick();
        ObiSocial.tick(net.minecraft.client.MinecraftClient.getInstance());
        ObiShop.tick();
        ObiPeers.tick(net.minecraft.client.MinecraftClient.getInstance());
        ItemDesigns.tick();
    }

    @Override
    public void onInitializeClient() {
        // 3D sword models: item definitions in the OBI resource pack refer to "onyx:mesh"
        SpecialModelTypesAccessor.onyx$idMapper().put(MeshModel.TYPE, MeshModel.Unbaked.CODEC);
        Kit.loadStyle();
        // item designs belong into the pack before the game reads its textures
        ItemDesigns.boot();
        // visuals first: the in-game switches belong to this launcher file
        Visuals.current = Visuals.load(visualsFile());
        SelfView.load();
        ItemScale.load();
        Zoom.load();
        ItemGuard.load();
        SkyStore.start();
        LOG.info("OBI Cosmetics: sky {}, visuals {}", SkyConfig.current == null ? "vanilla" : "loaded", Visuals.current == null ? "vanilla" : "loaded");
    }
}
