package de.onyx.cosmetics;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import org.lwjgl.glfw.GLFW;

/** Dev-only check (run with ONYX_ONLY=itemscale): item sizes in hand, on the ground and in slots, slots and hitboxes unchanged. */
public class ItemScaleTest implements FabricClientGameTest {
    private static final float[] SIZES = {0.25f, 1f, 2f};

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"itemscale".equals(System.getenv("ONYX_ONLY"))) return;
        ctx.runOnClient(c -> { c.options.getMaxFps().setValue(40); settings(); });
        ctx.getInput().resizeWindow(1280, 720);
        String pos = System.getenv("ONYX_WINPOS");
        if (pos != null && pos.contains(",")) ctx.runOnClient(c -> {
            GLFW.glfwSetWindowSize(c.getWindow().getHandle(), 854, 480);
            GLFW.glfwSetWindowPos(c.getWindow().getHandle(), Integer.parseInt(pos.split(",")[0].trim()), Integer.parseInt(pos.split(",")[1].trim()));
        });
        try (var world = ctx.worldBuilder().create()) {
            var s = world.getServer();
            for (String k : new String[]{"time set 6000", "gamemode survival @a", "fill -6 119 -6 6 119 9 minecraft:smooth_stone", "fill -6 120 -6 6 125 9 minecraft:air", "tp @p 0 120 0 0 25", "setblock 0 120 2 minecraft:chest",
                "item replace entity @p hotbar.0 with minecraft:diamond_sword[minecraft:damage=700]", "item replace entity @p hotbar.1 with minecraft:cobblestone 64", "item replace entity @p hotbar.2 with minecraft:iron_pickaxe[minecraft:damage=125]",
                "item replace entity @p hotbar.3 with minecraft:ender_pearl 16", "item replace entity @p hotbar.4 with minecraft:arrow 64", "item replace entity @p hotbar.5 with minecraft:bow[minecraft:damage=300]", "item replace entity @p hotbar.6 with minecraft:oak_log 64",
                "item replace entity @p hotbar.7 with minecraft:golden_apple 64", "item replace entity @p hotbar.8 with minecraft:torch 64", "item replace entity @p weapon.offhand with minecraft:shield[minecraft:damage=200]",
                "item replace entity @p armor.head with minecraft:iron_helmet[minecraft:damage=80]"}) s.runCommand(k);
            for (int i = 0; i < 27; i++) {
                String what = i % 3 == 0 ? "minecraft:stone 64" : i % 3 == 1 ? "minecraft:iron_axe[minecraft:damage=" + (20 + i * 8) + "]" : "minecraft:redstone 64";
                s.runCommand("item replace entity @p inventory." + i + " with " + what);
                s.runCommand("item replace block 0 120 2 container." + i + " with " + what);
            }
            ctx.waitTicks(40);

            // hand: item only, other things as before
            for (float f : SIZES) { hand(ctx, f); shot(ctx, "hand-first-" + pct(f)); }
            ctx.runOnClient(c -> c.player.getInventory().setSelectedSlot(1));
            ctx.waitTicks(15);
            for (float f : SIZES) { hand(ctx, f); shot(ctx, "hand-first-block-" + pct(f)); }
            ctx.runOnClient(c -> { c.player.getInventory().setSelectedSlot(0); c.options.setPerspective(Perspective.THIRD_PERSON_BACK); });
            ctx.waitTicks(15);
            for (float f : SIZES) { hand(ctx, f); shot(ctx, "hand-third-" + pct(f)); }
            ctx.runOnClient(c -> { c.options.setPerspective(Perspective.FIRST_PERSON); ItemScale.on = false; });
            shot(ctx, "hand-main-switch-off");

            // hotbar with a cooldown running
            for (float f : SIZES) {
                inventory(ctx, f);
                ctx.runOnClient(c -> c.player.getItemCooldownManager().set(new ItemStack(Items.ENDER_PEARL), 60));
                shot(ctx, "hotbar-" + pct(f));
            }

            // slots of a chest and of the own inventory: same slot under every point of the screen
            chest(ctx);
            List<Integer> chest = null;
            for (float f : SIZES) {
                inventory(ctx, f);
                hover(ctx, 13);
                List<Integer> now = ctx.computeOnClient(ItemScaleTest::slotMap);
                if (chest == null) chest = now;
                check(chest.equals(now), "other slots under the mouse at " + pct(f));
                check(ctx.computeOnClient(c -> focused(c)) == 13, "slot 13 is not marked at " + pct(f));
                shot(ctx, "chest-" + pct(f));
            }
            check(chest.stream().distinct().count() == 64, "slot map saw " + chest.stream().distinct().count());
            ctx.getInput().pressMouse(0); // take the axe: item at the mouse, a click still hits its slot
            ctx.waitTicks(3);
            check(ctx.computeOnClient(c -> c.player.currentScreenHandler.getCursorStack().isOf(Items.IRON_AXE)), "the click took nothing");
            hover(ctx, 40);
            shot(ctx, "chest-mouse-200");
            hover(ctx, 13);
            ctx.getInput().pressMouse(0);
            ctx.waitTicks(3);
            ctx.runOnClient(c -> c.player.closeHandledScreen());
            ctx.waitTicks(5);
            for (float f : SIZES) {
                inventory(ctx, f);
                ctx.runOnClient(c -> c.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player)));
                hover(ctx, 20);
                shot(ctx, "inventory-" + pct(f));
                ctx.runOnClient(c -> c.setScreen(null));
            }
            s.runCommand("gamemode creative @a");
            ctx.waitTicks(10);
            for (float f : SIZES) {
                inventory(ctx, f);
                ctx.getInput().pressKey(o -> o.inventoryKey);
                ctx.waitTicks(3);
                hover(ctx, 12);
                shot(ctx, "creative-" + pct(f));
                ctx.runOnClient(c -> c.setScreen(null));
            }

            // ground
            s.runCommand("setblock 0 120 2 minecraft:air");
            s.runCommand("kill @e[type=item]");
            String[] ground = {"diamond_sword\",count:1", "cobblestone\",count:64", "oak_stairs\",count:1", "apple\",count:16"};
            for (int i = 0; i < ground.length; i++) s.runCommand("summon item " + (-2.25 + i * 1.5) + " 120 3 {PickupDelay:32767,Age:-32768,Item:{id:\"minecraft:" + ground[i] + "}}");
            ctx.waitTicks(30);
            List<String> boxes = null;
            for (float f : SIZES) {
                only(ctx, ItemScale.ground, f);
                List<String> now = ctx.computeOnClient(ItemScaleTest::boxes);
                if (boxes == null) boxes = now;
                check(now.size() == 4 && boxes.equals(now), "hitboxes at " + pct(f) + ": " + now + " instead of " + boxes);
                shot(ctx, "ground-" + pct(f));
            }

            // the turning tools on the design page use the same renderer as items on the ground and stay, flat items too
            for (int page : new int[]{2, 4}) for (float f : new float[]{1f, 2f}) {
                ctx.runOnClient(c -> { for (var a : new ItemScale.Area[]{ItemScale.hand, ItemScale.ground, ItemScale.inventory}) { a.on = true; a.size(f); } ObiMenu.testPage(page); });
                ctx.waitTicks(40);
                shot(ctx, "obi-menu-" + page + "-" + pct(f));
                ctx.runOnClient(c -> c.setScreen(null));
            }
            ctx.runOnClient(c -> ItemScale.reset());
        }
    }

    /** Broken, old and foreign files never stop the game. */
    private static void settings() {
        Path f = FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("itemscale.json");
        try {
            Files.createDirectories(f.getParent());
            Files.deleteIfExists(f);
            ItemScale.load();
            check(!ItemScale.on && !ItemScale.hand.on && ItemScale.hand.size() == 1f, "not off without a file");
            for (String bad : new String[]{"", "[]", "null", "{", "{\"on\":\"yes\",\"hand\":3,\"ground\":{\"size\":\"big\",\"on\":[]},\"new\":{}}"}) {
                Files.writeString(f, bad);
                ItemScale.load();
                check(!ItemScale.on && ItemScale.hand.size() == 1f && ItemScale.ground.size() == 1f, "wrong after " + bad);
            }
            Files.writeString(f, "{\"on\":true,\"hand\":{\"on\":true,\"size\":99},\"ground\":{\"size\":0.01}}");
            ItemScale.load();
            check(ItemScale.on && ItemScale.hand.on && ItemScale.hand.size() == 2f && !ItemScale.ground.on && ItemScale.ground.size() == 0.25f, "limits");
            ItemScale.inventory.size(1.5f);
            ItemScale.hand.reset();
            ItemScale.load();
            check(ItemScale.hand.on && ItemScale.hand.size() == 1f && ItemScale.inventory.size() == 1.5f, "not kept");
            ItemScale.reset();
            check(!ItemScale.on && ItemScale.inventory.size() == 1f, "reset");
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static void only(ClientGameTestContext ctx, ItemScale.Area area, float f) {
        ctx.runOnClient(c -> {
            ItemScale.on = true;
            for (var a : new ItemScale.Area[]{ItemScale.hand, ItemScale.ground, ItemScale.inventory}) a.on = a == area;
            area.size(f);
        });
    }

    private static void hand(ClientGameTestContext ctx, float f) { only(ctx, ItemScale.hand, f); }
    private static void inventory(ClientGameTestContext ctx, float f) { only(ctx, ItemScale.inventory, f); }

    private static void chest(ClientGameTestContext ctx) {
        ctx.getInput().pressKey(o -> o.useKey);
        ctx.waitTicks(10);
        check(ctx.computeOnClient(c -> c.currentScreen instanceof HandledScreen<?>), "the chest did not open");
    }

    private static <T> T field(Object of, String name) {
        try {
            var f = HandledScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            @SuppressWarnings("unchecked") T t = (T) f.get(of);
            return t;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static int focused(MinecraftClient c) {
        Slot s = field(c.currentScreen, "focusedSlot");
        return s == null ? -1 : s.id;
    }

    private static void hover(ClientGameTestContext ctx, int slot) {
        double[] at = ctx.computeOnClient(c -> {
            var h = (HandledScreen<?>) c.currentScreen;
            Slot s = h.getScreenHandler().slots.get(slot);
            int x = ItemScaleTest.<Integer>field(h, "x"), y = ItemScaleTest.<Integer>field(h, "y"), k = c.getWindow().getScaleFactor();
            return new double[]{(x + s.x + 8) * k, (y + s.y + 8) * k};
        });
        ctx.getInput().setCursorPos(at[0], at[1]);
        ctx.waitTicks(3);
    }

    /** Which slot the game finds at every second point of the window. */
    private static List<Integer> slotMap(MinecraftClient c) {
        try {
            var m = HandledScreen.class.getDeclaredMethod("getSlotAt", double.class, double.class);
            m.setAccessible(true);
            List<Integer> out = new ArrayList<>();
            for (int y = 0; y < c.currentScreen.height; y += 2) for (int x = 0; x < c.currentScreen.width; x += 2) {
                Slot s = (Slot) m.invoke(c.currentScreen, (double) x, (double) y);
                out.add(s == null ? -1 : s.id);
            }
            return out;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private static List<String> boxes(MinecraftClient c) {
        List<String> out = new ArrayList<>();
        for (var e : c.world.getEntities()) if (e instanceof ItemEntity) out.add(e.getId() + " " + e.getBoundingBox());
        out.sort(null);
        return out;
    }

    private static String pct(float f) { return Integer.toString(Math.round(f * 100)); }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("itemscale: " + what);
    }

    private static void shot(ClientGameTestContext ctx, String name) {
        ctx.waitTicks(6);
        ctx.takeScreenshot("itemscale-" + name);
    }
}
