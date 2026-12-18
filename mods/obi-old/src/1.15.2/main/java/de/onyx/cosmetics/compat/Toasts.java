package de.onyx.cosmetics.compat;

import net.minecraft.client.toast.SystemToast;
import net.minecraft.client.toast.ToastManager;
import net.minecraft.text.Text;

/** SystemToast.add of 1.16: 1.15.2 makes the toast and adds it to the manager. */
public final class Toasts {
    private Toasts() {}

    public static void add(ToastManager manager, SystemToast.Type type, Text title, Text description) {
        manager.add(new SystemToast(type, title, description));
    }
}
