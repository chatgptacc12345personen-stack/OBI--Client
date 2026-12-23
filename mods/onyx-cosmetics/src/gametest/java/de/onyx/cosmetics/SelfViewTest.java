package de.onyx.cosmetics;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.EquipmentSlot;

/** Dev-only check (run with ONYX_ONLY=selfview): hide armour, hand size and place, and their page in the OBI menu. */
public class SelfViewTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"selfview".equals(System.getenv("ONYX_ONLY"))) return;
        ctx.runOnClient(c -> c.options.getMaxFps().setValue(40));
        try (var world = ctx.worldBuilder().create()) {
            var s = world.getServer();
            s.runCommand("time set 6000");
            s.runCommand("gamerule doDaylightCycle false");
            String trim = "[minecraft:trim={pattern:\"minecraft:silence\",material:\"minecraft:gold\"}]";
            s.runCommand("item replace entity @p armor.head with minecraft:diamond_helmet" + trim);
            s.runCommand("item replace entity @p armor.chest with minecraft:diamond_chestplate" + trim);
            s.runCommand("item replace entity @p armor.legs with minecraft:diamond_leggings[minecraft:enchantments={\"minecraft:protection\":4}]");
            s.runCommand("item replace entity @p armor.feet with minecraft:diamond_boots");
            s.runCommand("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
            s.runCommand("item replace entity @p weapon.offhand with minecraft:shield");
            ctx.waitTicks(40);
            ctx.runOnClient(c -> { SelfView.reset(); c.options.setPerspective(Perspective.THIRD_PERSON_FRONT); });
            shot(ctx, "self-armor-100");
            ctx.runOnClient(c -> java.util.Arrays.fill(SelfView.armor, 0.4f));
            shot(ctx, "self-armor-40");
            ctx.runOnClient(c -> { SelfView.armor[0] = 0f; SelfView.armor[1] = 0f; SelfView.armor[2] = 1f; SelfView.armor[3] = 1f; });
            shot(ctx, "self-armor-mixed");
            ctx.runOnClient(c -> { java.util.Arrays.fill(SelfView.armor, 0f); ObiMenu.set(SelfView.ID, false); });
            shot(ctx, "self-armor-switched-off");
            ctx.runOnClient(c -> { ObiMenu.set(SelfView.ID, true); SelfView.reset(); c.options.setPerspective(Perspective.FIRST_PERSON); });
            shot(ctx, "self-hand-normal");
            ctx.runOnClient(c -> { SelfView.hand[0] = 0.6f; SelfView.hand[1] = 0.2f; });
            shot(ctx, "self-hand-small");
            ctx.runOnClient(c -> { SelfView.hand[0] = 1.4f; SelfView.hand[1] = 0f; SelfView.hand[2] = 0.2f; SelfView.hand[3] = 0.15f; });
            shot(ctx, "self-hand-big");
            // kept for the next start
            ctx.runOnClient(c -> { SelfView.armor[1] = 0.35f; SelfView.save(); SelfView.armor[1] = 1f; SelfView.hand[0] = 1f; SelfView.load(); });
            if (SelfView.armor[1] != 0.35f || SelfView.hand[0] != 1.4f) throw new AssertionError("armour and hand settings were not kept");
            ctx.runOnClient(c -> ObiMenu.testPage(0));
            shot(ctx, "self-menu-cards");
            ctx.runOnClient(c -> ObiMenu.testDetail(SelfView.ID));
            shot(ctx, "self-menu-page");
            ctx.runOnClient(c -> ((SelfSettings) ((ObiMenu) c.currentScreen).panel()).hand(true));
            shot(ctx, "self-menu-hand");
            ctx.runOnClient(c -> { ((SelfSettings) ((ObiMenu) c.currentScreen).panel()).hand(false); SelfView.reset(); c.setScreen(null); });
            ctx.waitTicks(5);
            parts(ctx, s::runCommand);
        }
    }

    /** You in the middle, an armour stand on one side and another player on the other, all wearing the same. */
    private static void parts(ClientGameTestContext ctx, Consumer<String> run) {
        for (String k : new String[]{"gamemode survival @a", "fill -6 119 -6 6 119 6 minecraft:stone", "tp @p 0 120 0 0 10", "summon minecraft:armor_stand 1.6 120 0 {Rotation:[0f,0f],NoGravity:1b}"}) run.accept(k);
        wear(run, "minecraft:diamond_helmet", "minecraft:diamond_chestplate");
        ctx.waitTicks(40);
        ctx.runOnClient(c -> {
            SelfView.reset();
            OtherClientPlayerEntity p = new OtherClientPlayerEntity(c.world, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Other"));
            p.setId(90_000);
            p.refreshPositionAndAngles(-1.6, 120, 0, 0f, 0f);
            p.setBodyYaw(0f);
            p.setHeadYaw(0f);
            p.setOnGround(true);
            c.world.addEntity(p);
            c.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        });
        like(ctx);
        shot(ctx, "parts-0-all");
        String[] names = {"helmet", "chestplate", "leggings", "boots"};
        for (int i = 0; i < 4; i++) {
            int n = i;
            ctx.runOnClient(c -> { SelfView.armor[n] = 0.4f; SelfView.hide[n] = true; });
            ctx.runOnClient(c -> {
                for (int j = 0; j < 4; j++) check(SelfView.armor(state(c, c.player), SLOTS[j]) == (j == n ? 0f : 1f), names[n] + " hides the wrong piece");
                others(c, true);
            });
            shot(ctx, "parts-1-" + names[i]);
            ctx.runOnClient(c -> {
                SelfView.hide[n] = false;
                check(SelfView.armor(state(c, c.player), SLOTS[n]) == 0.4f, "the slider is lost");
                SelfView.armor[n] = 1f;
            });
        }
        // the elytra has its own switch: the chestplate's leaves it alone
        wear(run, "minecraft:diamond_helmet", "minecraft:elytra");
        like(ctx);
        ctx.runOnClient(c -> { c.options.setPerspective(Perspective.THIRD_PERSON_BACK); SelfView.hide[SelfView.CHESTPLATE] = true; check(!SelfView.elytraHidden(state(c, c.player)), "chestplate hides the elytra"); });
        shot(ctx, "parts-2-elytra-shown");
        ctx.runOnClient(c -> { SelfView.hide[SelfView.CHESTPLATE] = false; SelfView.hide[SelfView.ELYTRA] = true; check(SelfView.elytraHidden(state(c, c.player)), "elytra not hidden"); others(c, true); });
        shot(ctx, "parts-2-elytra-hidden");
        ctx.runOnClient(c -> { c.options.setPerspective(Perspective.THIRD_PERSON_FRONT); c.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player)); });
        shot(ctx, "parts-2-elytra-inventory");
        ctx.runOnClient(c -> { c.setScreen(null); SelfView.reset(); });
        // what is worn as a helmet follows the helmet
        for (String item : new String[]{"skeleton_skull", "carved_pumpkin"}) {
            wear(run, "minecraft:" + item, "minecraft:diamond_chestplate");
            like(ctx);
            shot(ctx, "parts-3-" + item + "-shown");
            ctx.runOnClient(c -> { SelfView.armor[0] = 0.4f; check(!SelfView.headItemHidden(state(c, c.player)), "head gone at 40 %"); SelfView.armor[0] = 0f; });
            shot(ctx, "parts-3-" + item + "-slider-0");
            ctx.runOnClient(c -> { SelfView.armor[0] = 1f; SelfView.hide[SelfView.HELMET] = true; check(SelfView.headItemHidden(state(c, c.player)), "head not hidden"); others(c, true); });
            shot(ctx, "parts-3-" + item + "-hidden");
            ctx.runOnClient(c -> SelfView.reset());
        }
        // everything off in the inventory, then "other players too": the armour stand still keeps its armour
        wear(run, "minecraft:skeleton_skull", "minecraft:elytra");
        like(ctx);
        ctx.runOnClient(c -> { java.util.Arrays.fill(SelfView.hide, true); c.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(c.player)); });
        shot(ctx, "parts-4-inventory");
        ctx.runOnClient(c -> { c.setScreen(null); SelfView.everyone = true; others(c, false); });
        shot(ctx, "parts-4-everyone");
        ctx.runOnClient(c -> { ObiMenu.set(SelfView.ID, false); check(!SelfView.elytraHidden(state(c, c.player)) && !SelfView.headItemHidden(state(c, c.player)), "hidden although the card is off"); ObiMenu.set(SelfView.ID, true); SelfView.reset(); });
        ctx.runOnClient(c -> files());
        ctx.runOnClient(c -> c.world.removeEntity(90_000, net.minecraft.entity.Entity.RemovalReason.DISCARDED));
        run.accept("kill @e[type=minecraft:armor_stand]");
    }

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static void wear(Consumer<String> run, String head, String chest) {
        for (String who : new String[]{"@p", "@e[type=minecraft:armor_stand,limit=1]"}) {
            run.accept("item replace entity " + who + " armor.head with " + head);
            run.accept("item replace entity " + who + " armor.chest with " + chest);
            run.accept("item replace entity " + who + " armor.legs with minecraft:diamond_leggings");
            run.accept("item replace entity " + who + " armor.feet with minecraft:diamond_boots");
        }
    }

    /** The other player puts on what you wear. */
    private static void like(ClientGameTestContext ctx) {
        ctx.waitTicks(10);
        ctx.runOnClient(c -> {
            for (var e : c.world.getEntities()) if (e instanceof OtherClientPlayerEntity p) for (EquipmentSlot s : SLOTS) p.equipStack(s, c.player.getEquippedStack(s).copy());
        });
    }

    private static net.minecraft.client.render.entity.state.EntityRenderState state(MinecraftClient c, net.minecraft.entity.Entity e) {
        return c.getEntityRenderDispatcher().getAndUpdateRenderState(e, 1f);
    }

    /** The armour stand always keeps everything, the other player unless "everyone" is on. */
    private static void others(MinecraftClient c, boolean playerToo) {
        int seen = 0;
        for (var e : c.world.getEntities()) {
            boolean stand = e instanceof net.minecraft.entity.decoration.ArmorStandEntity;
            if (!stand && !(e instanceof OtherClientPlayerEntity)) continue;
            seen++;
            var s = state(c, e);
            boolean all = !SelfView.elytraHidden(s) && !SelfView.headItemHidden(s);
            for (EquipmentSlot slot : SLOTS) all &= SelfView.armor(s, slot) == 1f;
            check(all == (stand || playerToo), (stand ? "armour stand" : "other player") + " drawn wrongly");
        }
        check(seen == 2, "armour stand or other player missing");
    }

    /** Files from before load unchanged, broken ones do not hurt, the switches are kept. */
    private static void files() {
        try {
            var f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("obi-cosmetics").resolve("selfview.json");
            java.nio.file.Files.writeString(f, "{\"armor\":[1.0,0.35,1.0,0.0],\"hand\":[1.4,0.0,0.0,0.0],\"everyone\":true}");
            SelfView.load();
            boolean none = true;
            for (boolean h : SelfView.hide) none &= !h;
            check(none && SelfView.armor[1] == 0.35f && SelfView.armor[3] == 0f && SelfView.hand[0] == 1.4f && SelfView.everyone, "old file read wrongly");
            SelfView.hide[SelfView.CHESTPLATE] = SelfView.hide[SelfView.ELYTRA] = true;
            SelfView.save();
            java.util.Arrays.fill(SelfView.hide, false);
            SelfView.load();
            check(SelfView.hide[1] && SelfView.hide[4] && !SelfView.hide[0] && SelfView.armor[1] == 0.35f, "switches were not kept");
            java.nio.file.Files.writeString(f, "{\"armor\":[\"x\",0.5],\"hide\":\"yes\",\"new\":{}}");
            SelfView.load();
            check(SelfView.armor[1] == 0.5f && !SelfView.hide[1], "broken file read wrongly");
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        SelfView.reset();
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    private static void shot(ClientGameTestContext ctx, String name) {
        ctx.waitTicks(12);
        ctx.takeScreenshot(name);
    }
}