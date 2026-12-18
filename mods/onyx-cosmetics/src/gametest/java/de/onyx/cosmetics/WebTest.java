package de.onyx.cosmetics;

import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.TitleScreen;

/** Dev-only (run with ONYX_ONLY=web): the pictures of the game for the website. */
public class WebTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"web".equals(System.getenv("ONYX_ONLY"))) return;
        Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"menu\":{\"on\":true}}").getAsJsonObject();
        Visuals.current = Visuals.withSwitches();
        ObiShop.test = true;
        try {
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
            java.nio.file.Files.createDirectories(dir);
            for (String n : new String[]{"logo.png", "title.png", "actor.png", "actor.json"}) java.nio.file.Files.copy(java.nio.file.Path.of(System.getenv("ONYX_IMG")).resolve(n), dir.resolve(n), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException | RuntimeException ignored) {
        }
        ctx.runOnClient(c -> {
            ObiImages.reset();
            c.options.getMaxFps().setValue(60);
            try {
                for (String n : new String[]{"width", "windowedWidth", "framebufferWidth", "height", "windowedHeight", "framebufferHeight"}) {
                    var fd = net.minecraft.client.util.Window.class.getDeclaredField(n);
                    fd.setAccessible(true);
                    fd.setInt(c.getWindow(), n.toLowerCase().endsWith("width") ? 2560 : 1440);
                }
                c.onResolutionChanged();
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
            c.getLanguageManager().setLanguage("de_de");
            c.options.language = "de_de";
            c.reloadResources();
        });
        ctx.waitTicks(120);
        ctx.setScreen(TitleScreen::new);
        ctx.waitTicks(120);
        String[] sets = {"galaxy", "king", "frost", "saiyan", "ocean", "inferno"};
        for (int i = 0; i < Worlds.ALL.size(); i++) {
            Worlds.D d = Worlds.ALL.get(i);
            Wear set = Wardrobe.get(Wear.Slot.SET, sets[i % sets.length]);
            ctx.runOnClient(c -> {
                Outfit.wear(Wear.Slot.SET, set);
                Worlds.pick(d);
            });
            ctx.waitTicks(50);
            ctx.takeScreenshot("web-" + d.key());
        }
        ctx.runOnClient(c -> {
            Worlds.pick(Worlds.ALL.get(0));
            Outfit.wear(Wear.Slot.SET, Wardrobe.get(Wear.Slot.SET, "galaxy"));
            ObiWardrobe.slot = Wear.Slot.WINGS;
        });
        PartyTest.tap(ctx, "Garderobe");
        ctx.waitTicks(80);
        ctx.takeScreenshot("web-wardrobe");
        try (var world = ctx.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            ctx.runOnClient(c -> {
                ObiWardrobe.slot = Wear.Slot.HALO;
                c.setScreen(ObiMenu.page(null, 3));
            });
            ctx.waitTicks(60);
            ctx.takeScreenshot("web-menu");
        }
        ctx.runOnClient(c -> Outfit.clear());
        Visuals.raw = null;
        Visuals.current = null;
    }
}
