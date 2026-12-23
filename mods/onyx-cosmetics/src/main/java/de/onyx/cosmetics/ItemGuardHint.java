package de.onyx.cosmetics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.toast.SystemToast;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** "Elytra is protected": above the hotbar, or as a toast while a window hides that place. */
final class ItemGuardHint {
    private ItemGuardHint() {}

    /** An own kind, so a repeated hint replaces the last one and no other message. */
    private static final SystemToast.Type TOAST = new SystemToast.Type();
    private static long last = -ItemGuardRules.HINT_EVERY_MS;
    /** For the game test. */
    static int shown;

    static void show(ItemStack stack) {
        long now = Util.getMeasuringTimeMs();
        if (!ItemGuardRules.hintDue(now, last)) return;
        last = now;
        shown++;
        MinecraftClient mc = MinecraftClient.getInstance();
        String item = stack.getItemName().getString();
        Text text = Text.literal(Ui.tr(item + " ist geschützt", item + " is protected"));
        if (mc.currentScreen == null) mc.inGameHud.setOverlayMessage(text, false);
        else SystemToast.show(mc.getToastManager(), TOAST, Text.literal(Ui.tr("Item-Schutz", "Item guard")), text);
    }
}
