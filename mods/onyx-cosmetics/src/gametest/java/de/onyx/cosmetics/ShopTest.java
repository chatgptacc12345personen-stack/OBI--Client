package de.onyx.cosmetics;

import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.TitleScreen;

/** Dev-only check (run with ONYX_ONLY=shop and a server on this computer): market, code, trying on, buying. */
public class ShopTest implements FabricClientGameTest {
    private static void check(ClientGameTestContext ctx, String what, java.util.function.BooleanSupplier ok) {
        for (int i = 0; i < 100; i++) {
            if (ctx.computeOnClient(c -> ok.getAsBoolean())) {
                System.out.println("OBI shop test: ok " + what);
                return;
            }
            ctx.waitTicks(2);
        }
        throw new IllegalStateException("OBI shop test: " + what + " (" + ctx.computeOnClient(c -> ObiShop.saying()) + ")");
    }

    private static void shot(ClientGameTestContext ctx, String n) {
        ctx.waitTicks(40);
        ctx.takeScreenshot("shop-" + n);
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"shop".equals(System.getenv("ONYX_ONLY"))) return;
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
            c.options.getMaxFps().setValue(60);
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
        ctx.waitTicks(120);
        ctx.setScreen(TitleScreen::new);
        ctx.waitTicks(100);
        Wear free = Wardrobe.get(Wear.Slot.WINGS, "angel"), dear = Wardrobe.of(Wear.Slot.WINGS).stream().filter(w -> !ObiShop.may(w) && !ObiShop.premiumOnly(w)).findFirst().orElseThrow(),
            prem = Wardrobe.of(Wear.Slot.HALO).stream().filter(ObiShop::premiumOnly).findFirst().orElseThrow();
        check(ctx, "most is locked, some is free", () -> ObiShop.may(free) && !ObiShop.may(prem));
        PartyTest.tap(ctx, "Markt");
        shot(ctx, "1-market-new");
        PartyTest.tap(ctx, "Konto verbinden");
        check(ctx, "connected", () -> ObiShop.known && ObiShop.tokens == 0);
        shot(ctx, "2-market");
        ctx.runOnClient(c -> ObiShop.redeem("OBI-2222-2222-2222-2222"));
        check(ctx, "a wrong code is refused", () -> ObiShop.saying().contains("Code"));
        ctx.runOnClient(c -> ObiShop.redeem(System.getenv("OBI_CODE")));
        check(ctx, "code", () -> ObiShop.tokens == 5000);
        shot(ctx, "3-market-code");
        PartyTest.tap(ctx, "Pass");
        check(ctx, "pass", () -> ObiShop.pass != null && !ObiShop.busy && ObiShop.pass.xp() == 0);
        ctx.runOnClient(c -> ObiShop.beat());
        check(ctx, "five minutes count", () -> !ObiShop.busy && ObiShop.pass.xp() == 5 && ObiShop.pass.today() == 5);
        ctx.runOnClient(c -> ObiShop.beat());
        ctx.waitTicks(40);
        check(ctx, "but not twice at once", () -> !ObiShop.busy && ObiShop.pass.xp() == 5);
        shot(ctx, "3-pass");
        ctx.runOnClient(c -> ObiWardrobe.slot = Wear.Slot.WINGS);
        PartyTest.tap(ctx, "Garderobe");
        shot(ctx, "4-wardrobe");
        ctx.runOnClient(c -> Outfit.wear(Wear.Slot.HALO, prem));
        shot(ctx, "5-premium");
        ctx.runOnClient(c -> Outfit.wear(Wear.Slot.WINGS, dear));
        check(ctx, "only tried on", () -> Outfit.trying == dear && Outfit.of(Wear.Slot.WINGS) == null);
        shot(ctx, "6-try");
        int price = ctx.computeOnClient(c -> ObiShop.price(dear));
        PartyTest.tap(ctx, "Kaufen");
        ctx.waitTicks(10);
        ctx.takeScreenshot("shop-7-sure");
        PartyTest.tap(ctx, "Ja, kaufen");
        check(ctx, "bought", () -> ObiShop.tokens == 5000 - price && ObiShop.may(dear) && Outfit.of(Wear.Slot.WINGS) == dear && Outfit.trying == null);
        shot(ctx, "8-bought");
        Wear set = Wardrobe.get(Wear.Slot.SET, "angel");
        int bundle = ctx.computeOnClient(c -> ObiShop.price(set)), left = ctx.computeOnClient(c -> ObiShop.tokens);
        ctx.runOnClient(c -> {
            Outfit.wear(Wear.Slot.SET, set);
            ObiShop.press(set, () -> {});
            ObiShop.press(set, () -> {});
        });
        if (bundle <= left) check(ctx, "outfit for " + bundle, () -> ObiShop.tokens == left - bundle && ObiShop.may(set));
        try (var world = ctx.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            ctx.runOnClient(c -> {
                ObiWardrobe.slot = Wear.Slot.HAT;
                c.setScreen(ObiMenu.page(null, 3));
            });
            ctx.waitTicks(20);
            ctx.runOnClient(c -> Outfit.wear(Wear.Slot.HAT, Wardrobe.of(Wear.Slot.HAT).stream().filter(w -> !ObiShop.may(w) && !ObiShop.premiumOnly(w)).findFirst().orElseThrow()));
            shot(ctx, "9-menu");
            ctx.runOnClient(c -> {
                c.setScreen(null);
                c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
            });
            shot(ctx, "10-world");
            ctx.runOnClient(c -> c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));
        }
        ctx.runOnClient(c -> Outfit.clear());
        System.out.println("OBI shop test: done");
        Visuals.raw = null;
        Visuals.current = null;
    }
}
