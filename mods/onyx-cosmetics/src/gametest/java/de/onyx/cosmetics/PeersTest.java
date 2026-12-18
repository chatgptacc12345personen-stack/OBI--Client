package de.onyx.cosmetics;

import com.mojang.authlib.GameProfile;
import de.onyx.cosmetics.wear.Wardrobe;
import de.onyx.cosmetics.wear.Wear;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;

/** Dev-only check (run with ONYX_ONLY=peers, scratchpad/peers.ps1): cosmetics and the OBI mark of other players, against a server on this computer. */
public class PeersTest implements FabricClientGameTest {
    private static final String[] IDS = {"853c80ef3c3749fdaa49938b674adae6", "069a79f444e94726a5befca90e38aaf5", "61699b2ed3274a019f1e0ea8c3f06bc6", "11111111222233338444555555555555"};
    private static final String[] NAMES = {"jeb_", "Notch", "Dinnerbone", "Offline_OBI"}; // the last one as on a server that makes up its own ids

    @SuppressWarnings("unchecked")
    private static void join(net.minecraft.client.MinecraftClient c, int i) {
        GameProfile g = new GameProfile(ObiSocial.uuid(IDS[i]), NAMES[i]);
        PlayerListEntry e = new PlayerListEntry(g, false);
        try {
            for (var f : ClientPlayNetworkHandler.class.getDeclaredFields()) {
                f.setAccessible(true);
                if (f.getName().equals("playerListEntries")) ((Map<UUID, PlayerListEntry>) f.get(c.getNetworkHandler())).put(g.id(), e);
                if (f.getName().equals("listedPlayerListEntries")) ((Set<PlayerListEntry>) f.get(c.getNetworkHandler())).add(e);
            }
        } catch (ReflectiveOperationException x) {
            throw new RuntimeException(x);
        }
        OtherClientPlayerEntity p = new OtherClientPlayerEntity(c.world, g);
        p.setId(90_000 + i);
        p.refreshPositionAndAngles(c.player.getX() - 3.3 + 2.2 * i, c.player.getY(), c.player.getZ() + 4, i == 1 ? 0f : 180f, 0f);
        p.setBodyYaw(p.getYaw());
        p.setHeadYaw(p.getYaw());
        p.setOnGround(true);
        c.world.addEntity(p);
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        if (!"peers".equals(System.getenv("ONYX_ONLY"))) return;
        ctx.runOnClient(c -> {
            c.getLanguageManager().setLanguage("de_de");
            c.options.language = "de_de";
            c.reloadResources();
            c.options.playerListKey.setPressed(false);
        });
        ctx.waitTicks(80);
        try (var world = ctx.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            world.getServer().runCommand("time set noon");
            ctx.runOnClient(c -> {
                c.player.setYaw(0f);
                c.player.setPitch(5f);
                Outfit.clear();
                Outfit.wear(Wear.Slot.HALO, Wardrobe.get(Wear.Slot.HALO, "classic"));
                for (int i = 0; i < 4; i++) join(c, i);
            });
            ctx.waitTicks(40);
            ctx.takeScreenshot("peers-0-before");
            boolean[] got = new boolean[1];
            for (int i = 0; i < 150 && !got[0]; i++) {
                ctx.waitTicks(4);
                ctx.runOnClient(c -> got[0] = ObiPeers.of(ObiSocial.uuid(IDS[0])) != null && ObiPeers.of(ObiSocial.uuid(IDS[1])) != null && ObiPeers.of(ObiSocial.uuid(IDS[3])) != null);
            }
            ctx.runOnClient(c -> {
                var a = ObiPeers.of(ObiSocial.uuid(IDS[0]));
                System.out.println("OBI peers test: found " + got[0] + " own role '" + ObiPeers.role + "' jeb " + (a == null ? null : a.raw + " " + a.role) + " by name " + (ObiPeers.of(ObiSocial.uuid(IDS[3])) != null) + " dinnerbone " + (ObiPeers.of(ObiSocial.uuid(IDS[2])) != null));
            });
            ctx.waitTicks(10);
            ctx.takeScreenshot("peers-1-seen");
            ctx.getInput().holdKey(o -> o.playerListKey);
            ctx.waitTicks(10);
            ctx.takeScreenshot("peers-2-tab");
            ctx.getInput().releaseKey(o -> o.playerListKey);
            // switched off: nothing of the others is left
            ctx.runOnClient(c -> ObiMenu.set(ObiPeers.ID, false));
            ctx.waitTicks(10);
            ctx.runOnClient(c -> System.out.println("OBI peers test: off leaves " + (ObiPeers.of(ObiSocial.uuid(IDS[0])) != null)));
            ctx.takeScreenshot("peers-3-off");
            ctx.runOnClient(c -> {
                ObiMenu.set(ObiPeers.ID, true);
                ObiMenu.testPage(0);
            });
            ctx.waitTicks(30);
            ctx.takeScreenshot("peers-4-menu");
            ctx.runOnClient(c -> c.setScreen(null));
            ctx.waitTicks(5);
        }
    }
}