import de.onyx.cosmetics.fx.InspectAnim;
import de.onyx.cosmetics.fx.ToolSwing;

/** Prints swing and inspect poses of the mod as JSON for tests/animPose.test.ts. */
public class AnimPrint {
    public static void main(String[] a) {
        String[] swings = {"stab", "hook", "flip", "slash", "chop", "cleave", "scoop", "smash", "thrust", a[0]};
        String[] inspects = {"show", "fingerspin", "flip", "spin", "toss", "heft", "edge", "raise", "twirl", a[0], "keys:broken"};
        StringBuilder sb = new StringBuilder("{\"swing\":[");
        for (int i = 0; i < swings.length; i++) for (int k = 0; k <= 20; k++) sb.append(json(ToolSwing.pose(swings[i], k / 20f))).append(',');
        sb.setLength(sb.length() - 1);
        sb.append("],\"inspect\":[");
        for (int i = 0; i < inspects.length; i++) for (int k = 0; k <= 20; k++) sb.append(json(InspectAnim.pose(inspects[i], k / 20f))).append(',');
        sb.setLength(sb.length() - 1);
        System.out.println(sb.append("]}"));
    }

    static String json(InspectAnim.Pose p) {
        return "[" + p.x() + "," + p.y() + "," + p.z() + "," + p.rx() + "," + p.ry() + "," + p.rz() + "," + p.spin() + "]";
    }
}
