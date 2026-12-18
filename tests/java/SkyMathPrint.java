import de.onyx.cosmetics.fx.SkyMath;

/** Prints the same fingerprint as fingerprint() in skyMath.ts (used by tests/skyMath.test.ts). */
public class SkyMathPrint {
    static void pick(StringBuilder out, String name, SkyMath.Mesh m, int step) {
        out.append('"').append(name).append("\":[").append(m.size());
        for (int i = 0; i < m.size(); i += step) {
            double[] p = m.pos.get(i);
            out.append(',').append(p[0]).append(',').append(p[1]).append(',').append(p[2]).append(',').append(m.rgb.get(i)).append(',').append(m.a.get(i));
        }
        out.append("],");
    }

    public static void main(String[] args) {
        StringBuilder out = new StringBuilder("{");
        pick(out, "aurora", SkyMath.auroraMesh(0x3fae4f, 0x7a3fd1, 12.5), 197);
        pick(out, "auroraAcross", SkyMath.auroraMesh(0xff4fd8, 0x39ff88, 3.5, true), 211);
        pick(out, "milky", SkyMath.milkyWayMesh(), 89);
        pick(out, "dust", SkyMath.milkyDustMesh(), 61);
        pick(out, "field", SkyMath.starFieldMesh(), 131);
        pick(out, "nebula", SkyMath.nebulaMesh(0x9a4fe0, 0x1f9e95), 71);
        pick(out, "planets", SkyMath.planetsMesh(), 313);
        int[] photo = new int[SkyMath.PHOTO_W * SkyMath.PHOTO_H];
        for (int i = 0; i < photo.length; i++) photo[i] = (int) ((i * 2654435761L) & 0xffffff);
        int[] fig = new int[40 * 60];
        for (int i = 0; i < fig.length; i++) fig[i] = (((i * 4 + 3) * 7919 % 256) << 24) | (((i * 4) * 7919 % 256) << 16) | (((i * 4 + 1) * 7919 % 256) << 8) | ((i * 4 + 2) * 7919 % 256);
        pick(out, "figure", SkyMath.figureMesh(40, 60, fig, 60), 701);
        pick(out, "photo", SkyMath.photoDomeMesh(photo, 0x123456), 997);
        var objs = java.util.List.of(
                new SkyMath.SkyObj("black_hole", 30, 35, 14, 0xffa040, 0x7a2fd1, 12),
                new SkyMath.SkyObj("galaxy", 200, 50, 10, 0xffe0b0, 0x5f8bff, -30),
                new SkyMath.SkyObj("comet", 120, 25, 4, 0xbfe8ff, 0x3fa0ff, 200),
                new SkyMath.SkyObj("star", 300, 70, 3, 0xfff2c0, 0x9fd0ff, 20));
        SkyMath.ObjectLayers L = SkyMath.objectsMesh(objs);
        pick(out, "objBack", L.back(), 173);
        pick(out, "objBody", L.body(), 37);
        pick(out, "objFront", L.front(), 151);
        double[] sun = SkyMath.sunDir(SkyMath.skyAngle(1000)), st = SkyMath.starToWorld(new double[]{0.2, 0.3, 0.9}, 0.3);
        double[] time = {SkyMath.skyAngle(0), SkyMath.skyAngle(6000), SkyMath.skyAngle(13000), SkyMath.daylight(0), SkyMath.daylight(12500), sun[0], sun[1], sun[2], st[0], st[1], st[2]};
        out.append("\"time\":[");
        for (int i = 0; i < time.length; i++) out.append(i > 0 ? "," : "").append(time[i]);
        out.append("]}");
        System.out.println(out);
    }
}
