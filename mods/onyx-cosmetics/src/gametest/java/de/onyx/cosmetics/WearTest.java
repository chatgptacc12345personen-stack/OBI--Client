package de.onyx.cosmetics;

import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.Perspective;

/** Dev-only check (run with ONYX_ONLY=wear): the wardrobe in the world, the inventory, the lobby and the OBI menu. */
public class WearTest implements FabricClientGameTest {
    private static void on(ClientGameTestContext ctx, String... ids) {
        ctx.runOnClient(c -> {
            Outfit.clear();
            for (String i : ids) {
                Wear.Slot s = Wear.Slot.valueOf(i.split("/")[0]);
                Wear w = Wardrobe.get(s, i.split("/")[1]);
                if (w == null) throw new IllegalStateException(i);
                Outfit.wear(s, w);
            }
        });
    }

    private static void tap(ClientGameTestContext ctx, String name) {
        ctx.runOnClient(c -> {
            for (var e : java.util.List.copyOf(c.currentScreen.children())) if (e instanceof Tap t && t.getMessage().getString().equals(name)) {
                t.onClick(null, false);
                return;
            }
            throw new IllegalStateException("no " + name);
        });
        ctx.waitTicks(25);
    }

    private static int fps(ClientGameTestContext ctx) {
        ctx.waitTicks(60);
        return ctx.computeOnClient(c -> c.getCurrentFps());
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"wear".equals(System.getenv("ONYX_ONLY"))) return;
        ObiShop.test = true;
        Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"menu\":{\"on\":true}}").getAsJsonObject();
        Visuals.current = Visuals.withSwitches();
        try {
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
            java.nio.file.Files.createDirectories(dir);
            for (String n : new String[]{"logo.png", "title.png"}) java.nio.file.Files.copy(java.nio.file.Path.of(System.getenv("ONYX_IMG")).resolve(n), dir.resolve(n), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException | RuntimeException ignored) {
        }
        ctx.runOnClient(c -> {
            ObiImages.reset();
            c.options.getMaxFps().setValue(260);
            c.options.getEnableVsync().setValue(false);
            try {
                for (String n : new String[]{"width", "windowedWidth", "framebufferWidth", "height", "windowedHeight", "framebufferHeight"}) {
                    var fd = net.minecraft.client.util.Window.class.getDeclaredField(n);
                    fd.setAccessible(true);
                    fd.setInt(c.getWindow(), n.toLowerCase().endsWith("width") ? 1920 : 1080);
                }
                c.onResolutionChanged();
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
            c.getLanguageManager().setLanguage("de_de");
            c.options.language = "de_de";
            c.reloadResources();
        });
        ctx.waitTicks(100);
        try (var world = ctx.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            world.getServer().runCommand("time set noon");
            ctx.runOnClient(c -> {
                c.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                c.options.hudHidden = true;
            });
            on(ctx);
            int none = fps(ctx);
            String[] wings = {"angel", "demon"};
            int k = 0;
            for (Wear w : Wardrobe.of(Wear.Slot.WINGS)) {
                if (k++ % 10 != 0) continue;
                on(ctx, "WINGS/" + w.id, "PET/cat", "AURA/magic");
                ctx.waitTicks(10);
                ctx.takeScreenshot("wear-1-" + w.id);
            }
            on(ctx, "WINGS/" + Wardrobe.of(Wear.Slot.WINGS).get(0).id, "HALO/" + Wardrobe.of(Wear.Slot.HALO).get(0).id, "FACE/" + Wardrobe.of(Wear.Slot.FACE).get(0).id, "PET/dragon", "AURA/hearts", "HAT/" + Wardrobe.of(Wear.Slot.HAT).get(0).id);
            int full0 = fps(ctx);
            on(ctx, "SET/inferno");
            int full = fps(ctx);
            System.out.println("OBI wear test: fps wings outfit=" + full0);
            for (String s : new String[]{"obi", "king", "frost", "galaxy", "ocean", "goldangel", "samurai"}) {
                on(ctx, "SET/" + s);
                ctx.waitTicks(10);
                ctx.takeScreenshot("wear-1-set-" + s);
            }
            System.out.println("OBI wear test: fps none=" + none + " full outfit=" + full);
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(10);
            ctx.takeScreenshot("wear-2-front");
            on(ctx, "SET/frost");
            ctx.waitTicks(10);
            ctx.takeScreenshot("wear-2-set-front");
            on(ctx, "CAPE/galaxy", "SHOULDER/mech", "HANDS/goldgaunt", "FEET/sneakerred", "NECK/medal");
            ctx.getInput().holdKey(o -> o.forwardKey);
            ctx.getInput().holdKey(o -> o.sprintKey);
            ctx.waitTicks(20);
            ctx.takeScreenshot("wear-2-run-front");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_BACK));
            ctx.waitTicks(5);
            ctx.takeScreenshot("wear-2-run-back");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
            ctx.getInput().releaseKey(o -> o.forwardKey);
            ctx.getInput().releaseKey(o -> o.sprintKey);
            on(ctx, "BACK/jetpack", "HAT/" + Wardrobe.of(Wear.Slot.HAT).get(9).id, "PET/ghost", "AURA/firecircle");
            ctx.getInput().holdKey(o -> o.sneakKey);
            ctx.waitTicks(15);
            ctx.takeScreenshot("wear-3-sneak");
            ctx.getInput().releaseKey(o -> o.sneakKey);
            ctx.waitTicks(10);
            ctx.runOnClient(c -> {
                c.options.hudHidden = false;
                c.options.setPerspective(Perspective.FIRST_PERSON);
                c.setScreen(new InventoryScreen(c.player));
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("wear-4-inventory");
            ctx.runOnClient(c -> c.setScreen(new GameMenuScreen(true)));
            ctx.waitTicks(40);
            ctx.takeScreenshot("wear-5-pause");
            ctx.runOnClient(c -> {
                ObiWardrobe.slot = Wear.Slot.WINGS;
                c.setScreen(ObiMenu.page(null, 3));
            });
            ctx.waitTicks(60);
            ctx.takeScreenshot("wear-6-menu-wings");
            ctx.runOnClient(c -> {
                ObiWardrobe.slot = Wear.Slot.HAT;
                c.setScreen(ObiMenu.page(null, 3));
            });
            ctx.waitTicks(60);
            ctx.takeScreenshot("wear-7-menu-hats");
            ctx.runOnClient(c -> c.setScreen(null));
            ctx.waitTicks(10);
        }
        on(ctx, "WINGS/" + Wardrobe.of(Wear.Slot.WINGS).get(0).id, "HALO/" + Wardrobe.of(Wear.Slot.HALO).get(0).id, "PET/dragon", "AURA/magic");
        ctx.setScreen(TitleScreen::new);
        ctx.waitTicks(90);
        ctx.takeScreenshot("wear-8-lobby");
        ctx.runOnClient(c -> ObiWardrobe.slot = Wear.Slot.WINGS);
        tap(ctx, "Garderobe");
        ctx.waitTicks(40);
        ctx.takeScreenshot("wear-9-lobby-wings");
        for (String s : new String[]{"Outfits", "Heiligenschein", "Kopf", "Gesicht", "Hals", "Umhang", "Rücken", "Schultern", "Hände", "Schuhe", "Begleiter", "Aura"}) {
            tap(ctx, s);
            ctx.waitTicks(30);
            ctx.takeScreenshot("wear-9-" + s.substring(0, 3).replace("ü", "ue").replace("ä", "ae"));
        }
        ctx.runOnClient(c -> {
            for (var e : java.util.List.copyOf(c.currentScreen.children())) if (e instanceof Input i) {
                c.currentScreen.setFocused(i);
                break;
            }
        });
        ctx.getInput().typeChars("drache");
        ctx.waitTicks(30);
        ctx.takeScreenshot("wear-9-suche");
        tap(ctx, "Outfits");
        tap(ctx, "Zufall");
        ctx.takeScreenshot("wear-9-zufall");
        on(ctx);
        System.out.println("OBI wear test: done, items=" + Wardrobe.count());
    }
}
