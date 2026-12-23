package de.onyx.cosmetics;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Dev-only check of the item guard (run with ONYX_ONLY=itemguard): every way to drop an item with real keys and clicks
 * against a real server, protected, not protected and switched off, in survival and creative. Afterwards client and
 * server must agree about the inventory. Moving, wearing, spreading and storing must still work.
 */
public class ItemGuardTest implements FabricClientGameTest {
    private static final String STONE = "minecraft:stone", DIRT = "minecraft:dirt", ELYTRA = "minecraft:elytra";
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
    private static final int SURVIVAL = 0, CREATIVE_INVENTORY = 1, CREATIVE_LIST = 2;
    private static final String[] WINDOW = {"survival", "creative inventory", "creative list"};
    /** Size of the open window, to find its slots on the screen. */
    private static final int[] WIDE = {176, 195, 195}, HIGH = {166, 136, 136};
    private ClientGameTestContext ctx;
    private TestServerContext server;
    private int checks;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!"itemguard".equals(System.getenv("ONYX_ONLY"))) return;
        ctx = context;
        ctx.runOnClient(c -> c.options.framerateLimit().set(60));
        settings();
        try (var world = ctx.worldBuilder().create()) {
            server = world.getServer();
            for (String cmd : new String[]{"time set 6000", "fill -6 119 -6 6 119 6 minecraft:stone", "fill -6 120 -6 6 124 6 minecraft:air", "tp @p 0 120 0 0 25"}) server.runCommand(cmd);
            ctx.waitTicks(40);
            guard(true);
            hints();
            for (int w : new int[]{SURVIVAL, CREATIVE_INVENTORY, CREATIVE_LIST}) {
                server.runCommand("gamemode " + (w == SURVIVAL ? "survival" : "creative") + " @a");
                guard(true);
                drops(w, STONE, 16, true);
                drops(w, ELYTRA, 1, true);
                drops(w, DIRT, 16, false);
                everyday(w);
                guard(false);
                drops(w, STONE, 16, false);
                everyday(w);
            }
            creativeList();
            chest();
            death();
        }
        ctx.runOnClient(c -> ItemGuard.reset());
        System.out.println("[OBI-TEST] item guard: " + checks + " checks passed");
    }

    private void guard(boolean on) {
        ctx.runOnClient(c -> { ItemGuard.add(STONE); ItemGuard.setOn(on); });
    }

    private void settings() {
        ctx.runOnClient(c -> {
            ItemGuard.reset();
            check(!ItemGuard.isOn() && ItemGuard.items().equals(List.of(ELYTRA)), "normally off with the elytra");
            check(ItemGuard.add("othermod:thing") && !ItemGuard.add("othermod:thing"), "added once");
            ItemGuard.setOn(true);
            ItemGuard.load();
            check(ItemGuard.isOn() && ItemGuard.items().equals(List.of(ELYTRA, "othermod:thing")), "kept for the next start, unknown id too");
            var guarded = ItemGuard.search("", true);
            check(guarded.size() == 2 && guarded.get(1).item() == null, "unknown id in the list of protected items");
            check(ItemGuard.search("diamond_sword", false).size() == 1, "search by id");
            check(ItemGuard.search("sword", false) == ItemGuard.search("sword", false), "same search is kept");
            check(ItemGuard.search("", false).size() > 1000, "all items");
            check(ItemGuard.remove("othermod:thing") && !ItemGuard.has("othermod:thing"), "removed");
            ItemGuard.reset();
        });
    }

    // ---------------------------------------------------------------- hints

    private void hints() {
        server.runCommand("gamemode survival @a");
        give(ELYTRA, 1);
        ctx.waitTicks(50);
        int before = ctx.computeOnClient(c -> ItemGuardHint.shown);
        ctx.getInput().pressKey(o -> o.keyDrop);
        ctx.waitTicks(3);
        ctx.getInput().pressKey(o -> o.keyDrop);
        ctx.waitTicks(3);
        ctx.takeScreenshot("guard-hint-world");
        check(ctx.computeOnClient(c -> ItemGuardHint.shown) == before + 1, "one hint for two quick tries");
        ctx.waitTicks(50);
        open(SURVIVAL);
        point(SURVIVAL, slot(ELYTRA));
        ctx.getInput().pressKey(o -> o.keyDrop);
        ctx.waitTicks(20);
        ctx.takeScreenshot("guard-hint-window");
        check(ctx.computeOnClient(c -> ItemGuardHint.shown) == before + 2, "hint in a window");
        check(ctx.computeOnClient(c -> c.player.containerMenu.slots.stream().filter(ItemGuard::marks).count()) == 1, "one slot to mark");
        close();
    }

    // ---------------------------------------------------------------- every way to drop

    private void drops(int w, String item, int count, boolean blocked) {
        String what = WINDOW[w] + ", " + item + (blocked ? " protected: " : " free: ");
        for (boolean all : new boolean[]{false, true}) {
            give(item, count);
            if (all) ctx.getInput().holdControl();
            ctx.getInput().pressKey(o -> o.keyDrop);
            ctx.waitTick();
            if (all) ctx.getInput().releaseControl();
            result(what + "drop key" + (all ? " + ctrl" : ""), item, count, blocked, all ? count : 1, true);

            give(item, count);
            open(w);
            point(w, slot(item));
            // the test input reports no ctrl to windows: hand the key to the window with it
            if (all) ctx.runOnClient(c -> ctrlDrop(c));
            else ctx.getInput().pressKey(o -> o.keyDrop);
            result(what + "drop key over a slot" + (all ? " + ctrl" : ""), item, count, blocked, all ? count : 1, w == SURVIVAL);
        }
        for (int way = 0; way < 3; way++) { // left, right, shift + left
            give(item, count);
            open(w);
            int[] at = slot(item);
            point(w, at);
            ctx.getInput().pressMouse(LEFT);
            ctx.waitTicks(2);
            check(count(cursor(), item) == count, what + "taken with the mouse");
            ctx.getInput().setCursorPos(4, 4);
            ctx.waitTicks(2);
            if (way == 2) shiftClick();
            else ctx.getInput().pressMouse(way == 1 ? InputConstants.MOUSE_BUTTON_RIGHT : LEFT);
            ctx.waitTicks(2);
            int thrown = way == 1 && w != CREATIVE_INVENTORY ? 1 : count; // the creative inventory throws all with either button
            int left = blocked ? count : count - thrown;
            check(count(cursor(), item) == left, what + "left on the mouse: " + cursor());
            if (left > 0) {
                point(w, at);
                ctx.getInput().pressMouse(LEFT);
                ctx.waitTicks(2);
            }
            result(what + "thrown out " + way, item, count, blocked, thrown, true);
        }
    }

    /** What lies on the ground, and that both sides have the same inventory with the rest in its place. */
    private void result(String what, String item, int count, boolean blocked, int dropped, boolean exact) {
        ctx.waitTicks(5);
        int ground = ground(item);
        if (blocked) check(ground == 0, what + " -> nothing may drop, but " + ground);
        // creative drops a full stack for ctrl + drop, whatever the slot held: that is Minecraft's own way
        else check(exact ? ground == dropped : ground >= dropped, what + " -> dropped " + ground + " instead of " + dropped);
        int have = blocked ? count : count - dropped;
        List<String> c = client(), s = server();
        check(c.equals(s), what + " -> client " + c + " server " + s);
        check(c.equals(have == 0 ? List.of() : List.of("0 " + item + " " + have)), what + " -> inventory " + c);
        close();
    }

    // ---------------------------------------------------------------- what must keep working

    private void everyday(int w) {
        String what = WINDOW[w] + (ItemGuard.isOn() ? ", on: " : ", off: ");
        // move to another slot
        give(STONE, 16);
        open(w);
        point(w, slot(STONE));
        ctx.getInput().pressMouse(LEFT);
        ctx.waitTicks(2);
        point(w, hotbar(4));
        ctx.getInput().pressMouse(LEFT);
        same(what + "moved", List.of("4 " + STONE + " 16"));
        // spread by dragging over three slots
        point(w, hotbar(4));
        ctx.getInput().pressMouse(LEFT);
        ctx.waitTicks(2);
        point(w, hotbar(5));
        ctx.getInput().holdMouse(LEFT);
        ctx.waitTicks(2);
        ctx.getInput().moveCursor(2, 2);
        ctx.waitTicks(2);
        point(w, hotbar(6));
        point(w, hotbar(7));
        ctx.getInput().releaseMouse(LEFT);
        ctx.waitTicks(2);
        check(count(cursor(), STONE) == 1, what + "one stone left after spreading");
        point(w, hotbar(5));
        ctx.getInput().pressMouse(LEFT);
        same(what + "spread", List.of("5 " + STONE + " 6", "6 " + STONE + " 5", "7 " + STONE + " 5"));
        close();
        // wear
        if (w != CREATIVE_LIST) {
            give(ELYTRA, 1);
            open(w);
            point(w, slot(ELYTRA));
            shiftClick();
            same(what + "worn", List.of("38 " + ELYTRA + " 1"));
            close();
        }
        check(ground(STONE) + ground(ELYTRA) == 0, what + "nothing on the ground");
    }

    /** The creative list: its own items cannot be dropped either, putting something back into it still deletes it. */
    private void creativeList() {
        guard(true);
        server.runCommand("gamemode creative @a");
        give(STONE, 16);
        open(CREATIVE_LIST);
        Slot first = ctx.computeOnClient(c -> c.player.containerMenu.slots.stream().filter(s -> !(s.container instanceof Inventory) && !s.getItem().isEmpty()).findFirst().orElseThrow());
        String item = ctx.computeOnClient(c -> id(first.getItem()));
        int[] listed = at(first);
        ctx.runOnClient(c -> ItemGuard.add(item));
        point(CREATIVE_LIST, listed);
        ctx.getInput().pressKey(o -> o.keyDrop);
        ctx.waitTicks(5);
        check(ground(item) == 0, "creative list: protected item not dropped");
        ctx.runOnClient(c -> ItemGuard.remove(item));
        ctx.getInput().pressKey(o -> o.keyDrop);
        ctx.waitTicks(5);
        check(ground(item) == 1, "creative list: free item dropped");
        point(CREATIVE_LIST, slot(STONE));
        ctx.getInput().pressMouse(LEFT);
        ctx.waitTicks(2);
        point(CREATIVE_LIST, new int[]{listed[0] + 18, listed[1]});
        ctx.getInput().pressMouse(LEFT);
        same("creative list: put back into the list", List.of());
        check(cursor().isEmpty(), "creative list: mouse empty");
        close();
        give(STONE, 16);
        open(CREATIVE_INVENTORY);
        point(CREATIVE_INVENTORY, slot(STONE));
        ctx.getInput().pressMouse(LEFT);
        ctx.waitTicks(2);
        point(CREATIVE_INVENTORY, new int[]{173, 112});
        ctx.getInput().pressMouse(LEFT);
        same("creative inventory: delete slot", List.of());
        check(cursor().isEmpty(), "creative inventory: mouse empty");
        check(ground(STONE) == 0, "creative inventory: deleting drops nothing");
        close();
    }

    private void chest() {
        server.runCommand("gamemode survival @a");
        guard(true);
        give(STONE, 16);
        var chest = new SimpleContainer(27);
        server.runOnServer(s -> player(s).openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, chest), Component.literal("Chest"))));
        ctx.waitTicks(10);
        point(176, 168, slot(STONE));
        ctx.getInput().pressKey(o -> o.keyDrop);
        ctx.waitTicks(3);
        check(ground(STONE) == 0, "chest: drop key blocked");
        shiftClick();
        same("chest: stored", List.of());
        check(server.computeOnServer(s -> stones(chest)) == 16, "chest: the server has the stone");
        int[] stored = ctx.computeOnClient(c -> at(c.player.containerMenu.slots.get(0)));
        point(176, 168, stored);
        ctx.getInput().pressKey(o -> o.keyDrop);
        ctx.waitTicks(5);
        check(ground(STONE) == 0 && server.computeOnServer(s -> stones(chest)) == 16, "chest: drop key over the chest slot blocked");
        close();
    }

    /** Drops at death stay as they are. */
    private void death() {
        give(ELYTRA, 1);
        server.runCommand("kill @p");
        ctx.waitTicks(10);
        check(ground(ELYTRA) == 1, "death drops the elytra");
        ctx.runOnClient(c -> c.player.respawn());
        ctx.waitTicks(20);
    }

    // ---------------------------------------------------------------- tools

    private void give(String item, int count) {
        close();
        server.runCommand("clear @a");
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("item replace entity @p hotbar.0 with " + item + " " + count);
        ctx.runOnClient(c -> c.player.getInventory().setSelectedSlot(0));
        ctx.waitTicks(4);
        same("given", List.of("0 " + item + " " + count));
    }

    private void open(int w) {
        ctx.getInput().pressKey(o -> o.keyInventory);
        ctx.waitTicks(3);
        if (w == SURVIVAL) return;
        point(w, w == CREATIVE_LIST ? new int[]{5, -20} : new int[]{173, 140});
        ctx.getInput().pressMouse(LEFT);
        ctx.waitTicks(3);
        int slots = ctx.computeOnClient(c -> c.player.containerMenu.slots.size()); // 54 in the lists, 47 or 42 in the inventory
        check((slots == 54) == (w == CREATIVE_LIST), "the right creative tab: " + WINDOW[w] + ", slots " + slots);
    }

    private void close() {
        ctx.runOnClient(c -> { if (VersionTest.open(c) != null) c.player.closeContainer(); });
        ctx.waitTicks(2);
    }

    /** The test input reports no shift to windows either. */
    private void shiftClick() {
        ctx.runOnClient(c -> {
            var win = c.getWindow();
            var click = new net.minecraft.client.input.MouseButtonEvent(c.mouseHandler.getScaledXPos(win), c.mouseHandler.getScaledYPos(win), new net.minecraft.client.input.MouseButtonInfo(LEFT, InputConstants.MOD_SHIFT));
            VersionTest.open(c).mouseClicked(click, false);
            VersionTest.open(c).mouseReleased(click);
        });
    }

    /** KeyEvent has one more value in newer versions. */
    private static void ctrlDrop(Minecraft c) {
        try {
            var make = net.minecraft.client.input.KeyEvent.class.getConstructors()[0];
            Object[] values = {InputConstants.KEY_Q, 0, InputConstants.MOD_CONTROL, false};
            VersionTest.open(c).keyPressed((net.minecraft.client.input.KeyEvent) make.newInstance(java.util.Arrays.copyOf(values, make.getParameterCount())));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static int stones(SimpleContainer chest) {
        int n = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) n += count(chest.getItem(i), STONE);
        return n;
    }

    /** Moves the mouse to the middle of a slot at this place in the window. */
    private void point(int w, int[] at) {
        point(WIDE[w], HIGH[w], at);
    }

    private void point(int wide, int high, int[] at) {
        double[] p = ctx.computeOnClient(c -> {
            var win = c.getWindow();
            return new double[]{((win.getGuiScaledWidth() - wide) / 2 + at[0] + 8) * (double) win.getScreenWidth() / win.getGuiScaledWidth(),
                ((win.getGuiScaledHeight() - high) / 2 + at[1] + 8) * (double) win.getScreenHeight() / win.getGuiScaledHeight()};
        });
        ctx.getInput().setCursorPos(p[0], p[1]);
        ctx.waitTicks(2);
    }

    /** Where the player's stack of this item lies in the open window. */
    private int[] slot(String item) {
        return ctx.computeOnClient(c -> at(c.player.containerMenu.slots.stream().filter(s -> s.container instanceof Inventory && id(s.getItem()).equals(item)).findFirst().orElseThrow()));
    }

    /** The hotbar is the lowest row of the player's slots. */
    private int[] hotbar(int i) {
        return ctx.computeOnClient(c -> {
            var own = c.player.containerMenu.slots.stream().filter(s -> s.container instanceof Inventory && s.x >= 0).toList();
            int y = own.stream().mapToInt(s -> s.y).max().orElseThrow();
            return at(own.stream().filter(s -> s.y == y).sorted(java.util.Comparator.comparingInt(s -> s.x)).skip(i).findFirst().orElseThrow());
        });
    }

    private static int[] at(Slot s) {
        return new int[]{s.x, s.y};
    }

    private static String id(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    private ItemStack cursor() {
        return ctx.computeOnClient(c -> c.player.containerMenu.getCarried().copy());
    }

    private static int count(ItemStack s, String item) {
        return id(s).equals(item) ? s.getCount() : 0;
    }

    private int ground(String item) {
        return server.computeOnServer(s -> {
            int n = 0;
            for (Entity e : player(s).level().getAllEntities()) if (e instanceof ItemEntity i && i.isAlive()) n += count(i.getItem(), item);
            return n;
        });
    }

    private static ServerPlayer player(MinecraftServer s) {
        return s.getPlayerList().getPlayers().get(0);
    }

    private void same(String what, List<String> want) {
        ctx.waitTicks(4);
        List<String> c = client(), s = server();
        check(c.equals(want) && s.equals(want), what + " -> client " + c + " server " + s + " instead of " + want);
    }

    private List<String> client() {
        return ctx.computeOnClient(c -> stacks(c.player));
    }

    private List<String> server() {
        return server.computeOnServer(s -> stacks(player(s)));
    }

    private static List<String> stacks(Player p) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.isEmpty()) out.add(i + " " + id(s) + " " + s.getCount());
        }
        return out;
    }

    private void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("item guard: " + what);
        checks++;
    }
}
