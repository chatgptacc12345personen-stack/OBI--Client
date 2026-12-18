package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.Perspective;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/**
 * Dev-only check (run with ONYX_ONLY=picture, ONYX_IMG = dir with sky.json and items.json as the launcher
 * writes them): the figure from a picture in the sky, own pixels on totem, obsidian and diamond sword, a neon axe.
 */
public class PictureTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"picture".equals(System.getenv("ONYX_ONLY"))) return;
        Path from = Path.of(System.getenv("ONYX_IMG"));
        String sky;
        try {
            sky = Files.readString(from.resolve("sky.json"));
            Path to = FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("items.json");
            Files.createDirectories(to.getParent());
            Files.copy(from.resolve("items.json"), to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        ctx.runOnClient(c -> {
            ItemDesigns.test = true;
            ItemDesigns.boot();
            ItemDesigns.choose(ItemDesigns.slot("axe"), new ItemDesigns.Design("neon", 0xff2fd6, 0x00e5ff, false));
        });
        try (var world = ctx.worldBuilder().create()) {
            var server = world.getServer();
            for (String cmd : new String[]{"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamemode creative @a", "weather clear",
                    "fill -4 119 -4 4 119 4 minecraft:stone", "setblock 2 120 3 minecraft:obsidian", "setblock -2 120 3 minecraft:obsidian", "time set 6000"}) server.runCommand(cmd);
            ctx.waitTicks(40);
            ctx.waitFor(c -> c.getOverlay() == null);
            SkyConfig.current = SkyConfig.parse(sky);
            if (SkyConfig.current.figure() == null) throw new AssertionError("the figure is missing");
            for (int y : new int[]{0, 180}) {
                server.runCommand("tp @p 0 120 0 " + y + " -30");
                ctx.waitTicks(10);
                ctx.takeScreenshot("picture-sky-yaw" + y);
            }
            server.runCommand("tp @p 0 120 0 0 10");
            Item[] items = {Items.TOTEM_OF_UNDYING, Items.DIAMOND_SWORD, Items.NETHERITE_AXE};
            for (Item it : items) {
                server.runOnServer(s -> s.getPlayerManager().getPlayerList().forEach(p -> p.setStackInHand(Hand.MAIN_HAND, new ItemStack(it))));
                ctx.waitTicks(40);
                ctx.takeScreenshot("picture-hand-" + it.toString().replace("minecraft:", ""));
            }
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(10);
            ctx.takeScreenshot("picture-third-person");
            ctx.runOnClient(c -> c.options.setPerspective(Perspective.FIRST_PERSON));
            SkyConfig.current = null;
        }
        ctx.runOnClient(c -> { for (ItemDesigns.Slot s : ItemDesigns.SLOTS) ItemDesigns.choose(s, null); });
    }
}