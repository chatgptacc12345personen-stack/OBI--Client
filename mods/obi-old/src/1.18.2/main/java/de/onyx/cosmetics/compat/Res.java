package de.onyx.cosmetics.compat;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

/** 1.18.2 resources: getResource throws when missing, findResources gives ids only, a resource has an InputStream. */
public final class Res {
    private Res() { }

    public static Reader reader(Resource r) {
        return new InputStreamReader(r.getInputStream(), StandardCharsets.UTF_8);
    }

    public static Reader reader(ResourceManager rm, Identifier id) throws IOException {
        return reader(rm.getResource(id));
    }

    /** Like findResources of 1.19+: every matching file with its resource (opened lazily by the caller via reader()). */
    public static Map<Identifier, Resource> find(ResourceManager rm, String dir, Predicate<Identifier> keep) {
        Map<Identifier, Resource> out = new LinkedHashMap<>();
        for (Identifier id : rm.findResources(dir, p -> true)) {
            if (!keep.test(id)) continue;
            try {
                out.put(id, rm.getResource(id));
            } catch (IOException ignored) {
                // gone between listing and opening: skip it
            }
        }
        return out;
    }
}
