package de.onyx.cosmetics;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.resource.ResourceReload;

/** Dev-only check (run with ONYX_ONLY=party): loading screen, where he looks, the list of designs, news, friends and party. */
public class PartyTest implements FabricClientGameTest {
    static void cursor(ClientGameTestContext ctx, double kx, double ky) {
        double sf = ctx.computeOnClient(c -> (double) c.getWindow().getScaleFactor());
        ctx.getInput().setCursorPos(kx * Kit.U * sf, ky * Kit.U * sf);
    }

    static void click(ClientGameTestContext ctx, double kx, double ky) {
        cursor(ctx, kx, ky);
        ctx.waitTicks(4);
        ctx.getInput().pressMouse(0);
    }

    static void tap(ClientGameTestContext ctx, String name) {
        ctx.runOnClient(c -> {
            for (var e : java.util.List.copyOf(c.currentScreen.children())) if (e instanceof Tap t && t.getMessage().getString().matches(name)) {
                t.onClick(null, false);
                return;
            }
            System.out.println("OBI party test: no button " + name);
        });
    }

    private static final class Slow implements ResourceReload {
        final CompletableFuture<Object> done = new CompletableFuture<>();
        float p;

        @Override
        public CompletableFuture<?> whenComplete() {
            return done;
        }

        @Override
        public float getProgress() {
            return p;
        }
    }

    /** The surfaces of the launcher in the lobby, and the OBI menu in a world. */
    private static void look(ClientGameTestContext ctx) {
        ctx.runOnClient(c -> {
            ObiTitle.reset();
            ObiHome.vanilla = false;
            c.setScreen(new TitleScreen());
        });
        ctx.waitTicks(160);
        for (String s : new String[]{"obsidian", "carbon", "nebula", "crystal", "block", "contrast"}) {
            ctx.runOnClient(c -> Kit.style = s);
            ctx.waitTicks(8);
            ctx.takeScreenshot("look-1-" + s);
        }
        ctx.runOnClient(c -> Kit.style = "obsidian");
        try (var world = ctx.worldBuilder().create()) {
            world.getServer().runCommand("time set 6000");
            Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"crosshair\":{\"style\":\"circle\",\"smooth\":true},\"outline\":{\"on\":true},\"wings\":{\"on\":true},\"jump\":{\"on\":true},\"menu\":{\"on\":true}}").getAsJsonObject();
            Visuals.current = Visuals.withSwitches();
            ctx.waitTicks(40);
            ctx.runOnClient(c -> ObiMenu.testPage(0));
            ctx.waitTicks(30);
            cursor(ctx, 720, 480);
            ctx.waitTicks(15);
            ctx.takeScreenshot("look-2-mods");
            for (String s : new String[]{"carbon", "block", "crystal"}) {
                ctx.runOnClient(c -> Kit.style = s);
                ctx.waitTicks(5);
                ctx.takeScreenshot("look-3-" + s);
            }
            ctx.runOnClient(c -> Kit.style = "obsidian");
            ctx.runOnClient(c -> ObiMenu.testPage(1));
            ctx.waitTicks(25);
            ctx.takeScreenshot("look-4-sky");
            ctx.runOnClient(c -> ObiMenu.testSlot("axe"));
            ctx.waitTicks(25);
            ctx.takeScreenshot("look-5-designs");
            ctx.runOnClient(c -> ObiMenu.testDetail("outline"));
            ctx.waitTicks(25);
            ctx.takeScreenshot("look-6-detail");
            ctx.runOnClient(c -> c.setScreen(null));
            ctx.waitTicks(5);
        }
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        boolean look = "look".equals(System.getenv("ONYX_ONLY"));
        if (!look && !"party".equals(System.getenv("ONYX_ONLY"))) return;
        Visuals.raw = com.google.gson.JsonParser.parseString("{\"version\":1,\"menu\":{\"on\":true}}").getAsJsonObject();
        Visuals.current = Visuals.withSwitches();
        try {
            var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics");
            java.nio.file.Files.createDirectories(dir);
            for (String n : new String[]{"logo.png", "title.png", "actor.png", "actor.json"}) java.nio.file.Files.copy(java.nio.file.Path.of(System.getenv("ONYX_IMG")).resolve(n), dir.resolve(n), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException | RuntimeException ignored) {
        }
        try {
            var from = java.nio.file.Path.of(System.getenv("ONYX_IMG")).resolveSibling("pack");
            var game = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir();
            try (var all = java.nio.file.Files.walk(from)) {
                for (var p : (Iterable<java.nio.file.Path>) all::iterator) {
                    var to = game.resolve(from.relativize(p).toString());
                    if (java.nio.file.Files.isDirectory(p)) java.nio.file.Files.createDirectories(to);
                    else java.nio.file.Files.copy(p, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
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
            c.getResourcePackManager().scanPacks();
            c.getResourcePackManager().enable("file/OBI-Designs");
            c.reloadResources();
        });
        ctx.waitTicks(120);
        if (look) {
            look(ctx);
            Visuals.raw = null;
            Visuals.current = null;
            return;
        }
        // the loading screen at game start, with a loading we steer
        Slow slow = new Slow();
        ctx.runOnClient(c -> {
            ObiTitle.reset();
            ObiHome.vanilla = false;
            c.setScreen(new TitleScreen());
            c.setOverlay(new SplashOverlay(c, slow, (Optional<Throwable> e) -> {}, false));
        });
        ctx.waitTicks(10);
        slow.p = 0.37f;
        ctx.waitTicks(40);
        ctx.takeScreenshot("party-01-load");
        slow.p = 1f;
        slow.done.complete(null);
        for (int i = 0; i < 12; i++) {
            ctx.waitTicks(4);
            ctx.takeScreenshot(String.format("party-02-in-%02d", i));
        }
        ctx.waitTicks(80);
        double[][] at = {{200, 300}, {1281, 560}, {1800, 1000}};
        for (int i = 0; i < 3; i++) {
            cursor(ctx, at[i][0], at[i][1]);
            ctx.waitTicks(30);
            ctx.takeScreenshot("party-03-look-" + i);
        }
        tap(ctx, "Loadout ändern");
        ctx.waitTicks(20);
        ctx.takeScreenshot("party-04-designs");
        tap(ctx, "Spitzhacke");
        ctx.waitTicks(10);
        cursor(ctx, 1920 - 410 + 100, 104 + 358 + 56 + 20);
        ctx.waitTicks(20);
        ctx.takeScreenshot("party-05-pick");
        click(ctx, 1920 - 410 + 100, 104 + 358 + 56 + 20);
        ctx.waitTicks(10);
        System.out.println("OBI party test: chosen " + Weapons.current("pickaxe"));
        tap(ctx, "Axt");
        ctx.waitTicks(30);
        ctx.takeScreenshot("party-06-axe");
        tap(ctx, "Schließen");
        ctx.waitTicks(100);
        ctx.takeScreenshot("party-07-closed");
        // news
        tap(ctx, "News");
        ctx.waitTicks(100);
        ctx.takeScreenshot("party-08-news");
        // friends and party, against a server on this computer (scratchpad/bot.mjs plays the other one)
        if (System.getenv("OBI_SOCIAL_URL") != null) {
            tap(ctx, "Freunde");
            ctx.waitTicks(60);
            ctx.takeScreenshot("party-09-friends");
            // a click on a friend opens what you can do: the reason when he is offline, else the invitation
            String gone = ctx.computeOnClient(c -> ObiSocial.friends.stream().filter(f -> !f.online()).findFirst().map(f -> ObiSocial.person(f.id()).name).orElse("-"));
            tap(ctx, gone);
            ctx.waitTicks(20);
            ctx.takeScreenshot("party-09-offline");
            tap(ctx, "jeb_");
            ctx.waitTicks(20);
            ctx.takeScreenshot("party-09-open");
            tap(ctx, "In Party einladen");
            boolean[] in = new boolean[1];
            for (int i = 0; i < 200 && !in[0]; i++) {
                ctx.waitTicks(2);
                ctx.runOnClient(c -> in[0] = ObiSocial.party != null && ObiSocial.party.members().size() > 1);
            }
            System.out.println("OBI party test: joined " + in[0]);
            tap(ctx, "Schließen");
            for (int i = 0; i < 16; i++) {
                ctx.waitTicks(4);
                ctx.takeScreenshot(String.format("party-10-join-%02d", i));
            }
            ctx.waitTicks(160);
            ctx.takeScreenshot("party-11-all");
            // into a world: the party's tunnel opens
            try (var world = ctx.worldBuilder().create()) {
                ctx.waitTicks(200);
                ctx.runOnClient(c -> {
                    System.out.println("OBI party test: hosting " + ObiTunnel.hosting() + " port " + c.getServer().getServerPort() + " bound here only " + ObiTunnel.partyOnly);
                    c.setScreen(new net.minecraft.client.gui.screen.GameMenuScreen(true));
                });
                ctx.waitTicks(30);
                tap(ctx, "Freunde");
                ctx.waitTicks(30);
                ctx.takeScreenshot("party-12-pause");
                ctx.runOnClient(c -> c.setScreen(null));
                ctx.waitTicks(100);
            }
            ctx.waitTicks(60);
            ctx.runOnClient(c -> System.out.println("OBI party test: after the world, hosting " + ObiTunnel.hosting()));
            boolean[] asked = new boolean[1];
            for (int i = 0; i < 200 && !asked[0]; i++) {
                ctx.waitTicks(2);
                ctx.runOnClient(c -> asked[0] = !ObiSocial.invites.isEmpty());
            }
            ctx.waitTicks(20);
            ctx.takeScreenshot("party-12-invited");
            ctx.runOnClient(c -> {
                if (asked[0]) ObiSocial.act("join", "party", ObiSocial.invites.get(0).party());
            });
            // the other one opens a world
            for (int i = 0; i < 120; i++) {
                ctx.waitTicks(2);
                ctx.runOnClient(c -> in[0] = ObiSocial.joinAt > 0);
                if (in[0]) break;
            }
            ctx.waitTicks(10);
            ctx.takeScreenshot("party-13-open");
            tap(ctx, "Nicht beitreten");
            ctx.waitTicks(10);
            ctx.takeScreenshot("party-14-not");
        }
        Visuals.raw = null;
        Visuals.current = null;
    }
}
