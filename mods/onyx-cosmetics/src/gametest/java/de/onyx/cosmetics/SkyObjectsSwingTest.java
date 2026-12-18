package de.onyx.cosmetics;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * Dev-only check (run with ONYX_ONLY=round2): the AI's black-hole sky, the katana from the OBI pack and
 * the own swings for axe (cleave), shovel (scoop) and mace (smash), caught at rest and mid-swing.
 */
public class SkyObjectsSwingTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"round2".equals(System.getenv("ONYX_ONLY"))) return;
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("gamerule doDaylightCycle false");
            server.runCommand("gamerule doWeatherCycle false");
            server.runCommand("gamemode creative @a");
            server.runCommand("weather clear");
            server.runCommand("fill -4 119 -4 4 119 4 minecraft:stone");
            ctx.runOnClient(c -> {
                String src = System.getenv("ONYX_TEST_PACK");
                if (src == null) return;
                var dst = c.getResourcePackDir().resolve("OBI-Designs");
                try (var walk = java.nio.file.Files.walk(java.nio.file.Path.of(src))) {
                    for (var p : walk.toList()) {
                        var t = dst.resolve(java.nio.file.Path.of(src).relativize(p).toString());
                        if (java.nio.file.Files.isDirectory(p)) java.nio.file.Files.createDirectories(t);
                        else java.nio.file.Files.copy(p, t, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (java.io.IOException e) {
                    throw new RuntimeException(e);
                }
                var packs = c.getResourcePackManager();
                packs.scanPacks();
                if (packs.hasProfile("file/OBI-Designs")) packs.enable("file/OBI-Designs");
            });
            ctx.runOnClient(c -> c.reloadResources());
            ctx.waitFor(c -> c.getOverlay() == null);

            // 1. "himmel mit schwarzem loch wie gargantua": the OBI AI's live answer (2026-12-06), as skyForGame writes it
            SkyConfig.current = SkyConfig.parse("{\"version\":2,\"zenith\":\"020208\",\"mid\":\"070a1c\",\"horizon\":\"14183a\",\"fog\":\"0c0f24\",\"dark\":true,"
                    + "\"aurora\":0,\"stars\":1,\"milkyway\":true,\"sun\":false,\"moon\":false,\"clouds\":false,\"nebula\":true,\"meteors\":0.5,"
                    + "\"objects\":[{\"type\":\"black_hole\",\"az\":180,\"el\":35,\"size\":19,\"color\":\"ffd08a\",\"color2\":\"d65a24\",\"tilt\":0}]}");
            server.runCommand("time set 18000");
            int[] yaws = {0, 90, 180, 270};
            for (int y : yaws) {
                server.runCommand("tp @p 0 120 0 " + y + " -32");
                ctx.waitTicks(10);
                ctx.takeScreenshot("round2-sky-black-hole-yaw" + y);
            }
            // galaxy, comet and a bright star next to each other
            SkyConfig.current = SkyConfig.parse("{\"version\":2,\"zenith\":\"020208\",\"mid\":\"070a1c\",\"horizon\":\"14183a\",\"fog\":\"0c0f24\",\"dark\":true,"
                    + "\"aurora\":0,\"stars\":1,\"sun\":false,\"moon\":false,\"clouds\":false,"
                    + "\"objects\":[{\"type\":\"galaxy\",\"az\":150,\"el\":40,\"size\":16,\"color\":\"9fb8ff\",\"color2\":\"ff9ad5\",\"tilt\":25},"
                    + "{\"type\":\"comet\",\"az\":190,\"el\":30,\"size\":12,\"color\":\"bfe8ff\",\"color2\":\"ffffff\",\"tilt\":-30},"
                    + "{\"type\":\"star\",\"az\":215,\"el\":45,\"size\":6,\"color\":\"fff2b0\",\"color2\":\"ffffff\",\"tilt\":0}]}");
            for (int y : yaws) {
                server.runCommand("tp @p 0 120 0 " + y + " -35");
                ctx.waitTicks(10);
                ctx.takeScreenshot("round2-sky-objects-yaw" + y);
            }
            SkyConfig.current = null;
            server.runCommand("time set 6000");

            // 2. katana from the pack (netherite sword), first and third person
            server.runCommand("tp @p 0 120 0 0 0");
            server.runOnServer(s -> s.getPlayerManager().getPlayerList().forEach(p -> p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD))));
            ctx.waitTicks(50);
            ctx.takeScreenshot("round2-katana-first-person");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(10);
            ctx.takeScreenshot("round2-katana-third-person");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.FIRST_PERSON));

            // 3. own swings: axe cleave, shovel scoop, mace smash (rest, early, hit, late)
            Visuals.current = Visuals.parse("{\"version\":1,\"toolSwing\":{\"iron_axe\":\"cleave\",\"diamond_shovel\":\"scoop\",\"mace\":\"smash\"}}");
            var items = new net.minecraft.item.Item[]{Items.IRON_AXE, Items.DIAMOND_SHOVEL, Items.MACE};
            String[] names = {"axe-cleave", "shovel-scoop", "mace-smash"};
            for (int i = 0; i < items.length; i++) {
                var item = items[i];
                server.runOnServer(s -> s.getPlayerManager().getPlayerList().forEach(p -> p.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(item))));
                ctx.waitTicks(40);
                ctx.takeScreenshot("round2-swing-" + names[i] + "-0rest");
                ctx.runOnClient(c -> c.player.swingHand(net.minecraft.util.Hand.MAIN_HAND));
                for (int k = 1; k <= 4; k++) {
                    ctx.waitTicks(1);
                    ctx.takeScreenshot("round2-swing-" + names[i] + "-" + k);
                }
            }
            Visuals.current = null;
        }
    }
}
