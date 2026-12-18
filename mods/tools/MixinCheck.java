import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Checks the OBI mixins against one Minecraft jar without starting the game: target classes, injected methods,
 * INVOKE/FIELD targets inside them, shadows, accessors and invokers. A port to another Minecraft version shows all
 * its broken mixins at once instead of one crash per game start.
 *
 *   java -cp asm.jar:asm-tree.jar mods/tools/MixinCheck.java <minecraft named jar> <compiled mod classes dir> <mixins.json>
 *
 * Exit code 1 when something would fail with require = 1 (the default of the OBI mixins).
 */
public class MixinCheck {
    static final Map<String, ClassNode> MC = new HashMap<>();
    static ZipFile jar;
    static int errors, warnings;

    static ClassNode mc(String internal) throws IOException {
        if (MC.containsKey(internal)) return MC.get(internal);
        ZipEntry e = jar.getEntry(internal + ".class");
        ClassNode n = null;
        if (e != null) try (InputStream in = jar.getInputStream(e)) {
            n = new ClassNode();
            new ClassReader(in).accept(n, 0);
        }
        MC.put(internal, n);
        return n;
    }

    static ClassNode read(Path p) throws IOException {
        ClassNode n = new ClassNode();
        new ClassReader(Files.readAllBytes(p)).accept(n, 0);
        return n;
    }

    static Map<String, Object> values(AnnotationNode a) {
        Map<String, Object> m = new HashMap<>();
        if (a.values != null) for (int i = 0; i < a.values.size(); i += 2) m.put((String) a.values.get(i), a.values.get(i + 1));
        return m;
    }

    static List<AnnotationNode> annotations(List<AnnotationNode> a, List<AnnotationNode> b) {
        List<AnnotationNode> all = new ArrayList<>();
        if (a != null) all.addAll(a);
        if (b != null) all.addAll(b);
        return all;
    }

    @SuppressWarnings("unchecked")
    static <T> List<T> list(Object o) {
        if (o == null) return List.of();
        if (o instanceof List<?> l) return (List<T>) l;
        return List.of((T) o);
    }

    static void error(String where, String what) {
        errors++;
        System.out.println("ERROR " + where + ": " + what);
    }

    static void warn(String where, String what) {
        warnings++;
        System.out.println("warn  " + where + ": " + what);
    }

    /** Methods of the class and its supers (Minecraft only) with this name, or name+descriptor. */
    static List<MethodNode> find(ClassNode c, String selector) throws IOException {
        String name = selector, desc = null;
        int p = selector.indexOf('(');
        if (p >= 0) { name = selector.substring(0, p); desc = selector.substring(p); }
        if (name.startsWith("L") && name.contains(";")) name = name.substring(name.indexOf(';') + 1);
        List<MethodNode> out = new ArrayList<>();
        for (ClassNode k = c; k != null; k = k.superName == null ? null : mc(k.superName)) {
            for (MethodNode m : k.methods) if (m.name.equals(name) && (desc == null || m.desc.equals(desc))) out.add(m);
            if (!out.isEmpty()) break;
        }
        return out;
    }

    static boolean hasField(ClassNode c, String name, String desc) throws IOException {
        for (ClassNode k = c; k != null; k = k.superName == null ? null : mc(k.superName)) {
            for (FieldNode f : k.fields) if (f.name.equals(name) && (desc == null || f.desc.equals(desc))) return true;
        }
        return false;
    }

    static final Pattern MEMBER = Pattern.compile("L([^;]+);([^(:]+)(?:(\\(.*)|:(.*))?");

    public static void main(String[] args) throws Exception {
        jar = new ZipFile(args[0]);
        Path classes = Path.of(args[1]);
        String json = Files.readString(Path.of(args[2]));
        String pkg = matchOne(json, "\"package\"\\s*:\\s*\"([^\"]+)\"");
        String array = json.substring(json.indexOf('['), json.indexOf(']') + 1);
        Matcher names = Pattern.compile("\"([A-Za-z0-9_$.]+)\"").matcher(array);
        List<String> mixins = new ArrayList<>();
        while (names.find()) mixins.add(names.group(1));
        int defaultRequire = json.contains("\"defaultRequire\": 0") ? 0 : 1;
        for (String mixin : mixins) {
            Path file = classes.resolve((pkg + "." + mixin).replace('.', '/') + ".class");
            if (!Files.exists(file)) {
                error(mixin, "listed in the mixin config, but not compiled");
                continue;
            }
            ClassNode m = read(file);
            List<String> targets = new ArrayList<>();
            for (AnnotationNode a : annotations(m.visibleAnnotations, m.invisibleAnnotations)) {
                if (!a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")) continue;
                Map<String, Object> v = values(a);
                for (Object t : list(v.get("value"))) targets.add(((Type) t).getInternalName());
                for (Object t : list(v.get("targets"))) targets.add(((String) t).replace('.', '/'));
            }
            if (targets.isEmpty()) { warn(mixin, "no @Mixin target"); continue; }
            for (String t : targets) {
                ClassNode target = mc(t);
                if (target == null) { error(mixin, "target class " + t + " does not exist"); continue; }
                check(mixin, m, target, defaultRequire);
            }
        }
        System.out.println(errors + " errors, " + warnings + " warnings");
        System.exit(errors > 0 ? 1 : 0);
    }

    static String matchOne(String s, String re) {
        Matcher x = Pattern.compile(re).matcher(s);
        return x.find() ? x.group(1) : "";
    }

    static final List<String> INJECTORS = List.of("Inject", "Redirect", "ModifyArg", "ModifyArgs", "ModifyVariable", "ModifyConstant",
        "ModifyExpressionValue", "WrapOperation", "WrapWithCondition", "ModifyReturnValue", "ModifyReceiver", "WrapMethod");

    static void check(String mixin, ClassNode m, ClassNode target, int defaultRequire) throws IOException {
        for (FieldNode f : m.fields) {
            for (AnnotationNode a : annotations(f.visibleAnnotations, f.invisibleAnnotations)) {
                if (a.desc.equals("Lorg/spongepowered/asm/mixin/Shadow;") && !hasField(target, f.name, f.desc))
                    error(mixin, "@Shadow field " + f.name + " " + f.desc + " missing in " + target.name);
            }
        }
        for (MethodNode me : m.methods) {
            for (AnnotationNode a : annotations(me.visibleAnnotations, me.invisibleAnnotations)) {
                String simple = a.desc.substring(a.desc.lastIndexOf('/') + 1, a.desc.length() - 1);
                Map<String, Object> v = values(a);
                String where = mixin + "." + me.name;
                if (simple.equals("Shadow")) {
                    // Mixin needs name and descriptor exactly (a same-named method with other arguments does not count)
                    if (find(target, me.name + me.desc).isEmpty())
                        error(where, "@Shadow method " + me.name + me.desc + " missing in " + target.name);
                    continue;
                }
                if (simple.equals("Accessor") || simple.equals("Invoker")) {
                    String name = (String) v.getOrDefault("value", "");
                    if (simple.equals("Accessor")) {
                        if (name.isEmpty()) name = me.name.replaceFirst("^(get|set|is)", "");
                        if (!hasField(target, name, null)) error(where, "@Accessor field " + name + " missing in " + target.name);
                    } else {
                        if (name.isEmpty()) name = me.name.replaceFirst("^(call|invoke)", "");
                        if (find(target, name).isEmpty()) error(where, "@Invoker method " + name + " missing in " + target.name);
                    }
                    continue;
                }
                if (!INJECTORS.contains(simple)) continue;
                int require = v.containsKey("require") ? (Integer) v.get("require") : defaultRequire;
                List<String> sel = list(v.get("method"));
                List<MethodNode> hits = new ArrayList<>();
                for (String s : sel) {
                    List<MethodNode> f = find(target, s);
                    if (f.isEmpty()) {
                        if (require > 0) error(where, "@" + simple + " method " + s + " not in " + target.name);
                        else warn(where, "@" + simple + " method " + s + " not in " + target.name + " (require 0)");
                    }
                    hits.addAll(f);
                }
                if (hits.isEmpty()) continue;
                if (simple.equals("Inject")) checkInjectArgs(where, me, hits);
                List<AnnotationNode> ats = new ArrayList<>();
                for (Object o : list(v.get("at"))) if (o instanceof AnnotationNode an) ats.add(an);
                for (AnnotationNode at : ats) {
                    Map<String, Object> av = values(at);
                    String kind = (String) av.getOrDefault("value", "");
                    String tgt = (String) av.get("target");
                    if (tgt == null || !(kind.startsWith("INVOKE") || kind.equals("FIELD") || kind.equals("NEW"))) {
                        if (kind.equals("INVOKE_STRING") || kind.equals("CONSTANT")) checkLdc(where, hits, av, require, simple);
                        continue;
                    }
                    boolean found = false;
                    Matcher x = MEMBER.matcher(tgt);
                    if (kind.equals("NEW")) {
                        String type = tgt.startsWith("L") ? tgt.substring(1, tgt.length() - 1) : tgt;
                        for (MethodNode h : hits) for (AbstractInsnNode i : h.instructions) if (i instanceof org.objectweb.asm.tree.TypeInsnNode ti && ti.desc.equals(type)) found = true;
                    } else if (x.matches()) {
                        String owner = x.group(1), name = x.group(2), desc = x.group(3) != null ? x.group(3) : x.group(4);
                        for (MethodNode h : hits) for (AbstractInsnNode i : h.instructions) {
                            if (i instanceof MethodInsnNode mi && kind.startsWith("INVOKE") && mi.name.equals(name) && (desc == null || mi.desc.equals(desc))
                                && (mi.owner.equals(owner) || isSub(mi.owner, owner))) found = true;
                            if (i instanceof FieldInsnNode fi && kind.equals("FIELD") && fi.name.equals(name) && (desc == null || fi.desc.equals(desc))) found = true;
                        }
                    } else {
                        warn(where, "target not understood: " + tgt);
                        continue;
                    }
                    if (!found) {
                        if (require > 0) error(where, "@At(" + kind + ") " + tgt + " not found in " + target.name + "." + sel);
                        else warn(where, "@At(" + kind + ") " + tgt + " not found in " + target.name + "." + sel + " (require 0)");
                    }
                }
            }
        }
    }

    /** An @Inject handler takes either none or all of the target's arguments, then the CallbackInfo. */
    static void checkInjectArgs(String where, MethodNode me, List<MethodNode> hits) {
        org.objectweb.asm.Type[] h = org.objectweb.asm.Type.getArgumentTypes(me.desc);
        int ci = -1;
        for (int i = 0; i < h.length; i++) if (h[i].getInternalName().startsWith("org/spongepowered/asm/mixin/injection/callback/CallbackInfo")) { ci = i; break; }
        if (ci < 0) { error(where, "@Inject handler without CallbackInfo"); return; }
        checkReturnType(where, me, hits);
        if (ci == 0) return;
        for (MethodNode t : hits) {
            org.objectweb.asm.Type[] a = org.objectweb.asm.Type.getArgumentTypes(t.desc);
            boolean same = a.length == ci;
            for (int i = 0; same && i < ci; i++) same = a[i].equals(h[i]);
            if (!same) error(where, "@Inject handler arguments do not match " + t.name + t.desc);
        }
    }

    /**
     * CallbackInfoReturnable<X> must fit the target's return type: a wrong X compiles and passes Mixin's own
     * checks, but getReturnValueI() and friends throw ClassCastException in the game (1.21.1 getSkyColor: Vec3d, not int).
     */
    static void checkReturnType(String where, MethodNode me, List<MethodNode> hits) {
        if (me.signature == null) return;
        java.util.regex.Matcher m = Pattern.compile("Lorg/spongepowered/asm/mixin/injection/callback/CallbackInfoReturnable<(.+?)>;").matcher(me.signature);
        if (!m.find()) return;
        String g = m.group(1);
        if (g.startsWith("*")) return;
        String boxed = g.replaceAll("<.*", "").replaceAll(";$", "");
        Map<String, String> prim = Map.of("I", "Ljava/lang/Integer", "F", "Ljava/lang/Float", "Z", "Ljava/lang/Boolean", "D", "Ljava/lang/Double",
            "J", "Ljava/lang/Long", "S", "Ljava/lang/Short", "B", "Ljava/lang/Byte", "C", "Ljava/lang/Character");
        for (MethodNode t : hits) {
            String r = org.objectweb.asm.Type.getReturnType(t.desc).getDescriptor();
            if (r.equals("V")) continue;
            String want = prim.getOrDefault(r, r.replaceAll(";$", ""));
            if (!want.equals(boxed)) error(where, "CallbackInfoReturnable<" + g + "> but " + t.name + " returns " + r);
        }
    }

    static boolean isSub(String cls, String sup) throws IOException {
        for (ClassNode k = mc(cls); k != null; k = k.superName == null ? null : mc(k.superName)) {
            if (k.name.equals(sup) || k.interfaces.contains(sup)) return true;
        }
        return false;
    }

    static void checkLdc(String where, List<MethodNode> hits, Map<String, Object> av, int require, String simple) {
        List<String> args = list(av.get("args"));
        String want = null;
        for (String a : args) if (a.startsWith("ldc=")) want = a.substring(4);
        if (want == null) return;
        for (MethodNode h : hits) for (AbstractInsnNode i : h.instructions) if (i instanceof LdcInsnNode l && want.equals(String.valueOf(l.cst))) return;
        if (require > 0) error(where, "constant \"" + want + "\" not found");
        else warn(where, "constant \"" + want + "\" not found (require 0)");
    }
}
