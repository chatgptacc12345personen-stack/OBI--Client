package de.onyx.cosmetics;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** Menus draw "simple" models since 26.2: this one is a player model that we pose, and it remembers which. */
public final class Figure extends Model.Simple {
    private static final Map<PlayerModel, Figure> ALL = new WeakHashMap<>();
    public final PlayerModel of;

    private Figure(PlayerModel m) {
        super(m.root(), RenderTypes::entityTranslucent);
        of = m;
    }

    static Figure of(PlayerModel m) {
        return ALL.computeIfAbsent(m, Figure::new);
    }
}
