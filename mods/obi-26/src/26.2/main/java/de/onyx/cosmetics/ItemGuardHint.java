package de.onyx.cosmetics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

/** "Elytra is protected": above the hotbar, or as a toast while a window hides that place. */
final class ItemGuardHint {
    private ItemGuardHint() {}

    /** An own kind, so a repeated hint replaces the last one and no other message. */
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId();
    private static long last = -ItemGuardRules.HINT_EVERY_MS;
    /** For the game test. */
    static int shown;

    static void show(ItemStack stack) {
        long now = Util.getMillis();
        if (!ItemGuardRules.hintDue(now, last)) return;
        last = now;
        shown++;
        Minecraft mc = Minecraft.getInstance();
        String item = stack.getItemName().getString();
        Component text = Component.literal(Ui.tr(item + " ist geschützt", item + " is protected"));
        if (mc.gui.screen() == null) mc.gui.hud.setOverlayMessage(text, false);
        else SystemToast.addOrUpdate(mc.gui.toastManager(), TOAST, Component.literal(Ui.tr("Item-Schutz", "Item guard")), text);
    }
}
