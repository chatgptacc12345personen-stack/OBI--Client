package de.onyx.cosmetics.mixin;

import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 1.15.2: a widget's height has no getter yet. */
@Mixin(ClickableWidget.class)
public interface ClickableWidgetAccessor {
    @Accessor("height")
    int obi$height();
}
