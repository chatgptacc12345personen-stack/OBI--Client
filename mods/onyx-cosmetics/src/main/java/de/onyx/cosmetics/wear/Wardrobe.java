package de.onyx.cosmetics.wear;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything there is to wear. */
public final class Wardrobe {
    private Wardrobe() {}

    private static Map<String, Wear> all;

    private static synchronized Map<String, Wear> all() {
        if (all == null) {
            List<Wear> l = new ArrayList<>();
            Wings.all(l);
            Heads.all(l);
            Things.all(l);
            More.all(l);
            Capes.all(l);
            Limbs.all(l);
            Sets.all(l);
            Extra.all(l);
            Map<String, Wear> m = new LinkedHashMap<>();
            for (Wear w : l) if (m.put(key(w.slot, w.id), w) != null) throw new IllegalStateException("twice: " + w.slot + " " + w.id);
            all = m;
        }
        return all;
    }

    private static String key(Wear.Slot s, String id) {
        return s.name() + "/" + id;
    }

    public static List<Wear> of(Wear.Slot s) {
        List<Wear> out = new ArrayList<>();
        for (Wear w : all().values()) if (w.slot == s) out.add(w);
        return out;
    }

    public static Wear get(Wear.Slot s, String id) {
        return all().get(key(s, id));
    }

    public static int count() {
        return all().size();
    }
}
