package app.maimonav;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Puts a rider before real junctions in Ba Ria and checks the way found to the named street. */
public class RoadsTest {
    public static void main(String[] a) throws Exception {
        long t0 = System.nanoTime();
        Roads roads = new Roads(Files.readAllBytes(Paths.get(a[0])));
        System.out.println("load ms " + (System.nanoTime() - t0) / 1000000);
        same("Đường Cách Mạng Tháng Tám", "Cách Mạng Tháng 8");
        same("Quốc lộ 51", "QL51");
        same("QL.51", "Quốc Lộ 51");
        int lat = 10500000, lon = 107170000, tried = 0, found = 0, wrong = 0, onRoad = 0;
        long worst = 0;
        List<Roads.Road> all = roads.around(lat, lon, 2500);
        System.out.println("roads near the centre " + all.size());
        for (Roads.Road b : all) {
            if (b.name.isEmpty()) {
                continue;
            }
            Set<Long> on = new HashSet<>();
            for (int i = 0; i < b.lat.length; i++) {
                on.add((long) b.lat[i] << 32 | b.lon[i]);
            }
            for (Roads.Road r : all) {
                if (r == b || r.oneway != 0 || r.name.equals(b.name)) {
                    continue;
                }
                // Walk back about 100 m from where r meets b.
                for (int i = 1; i < r.lat.length; i++) {
                    if (!on.contains((long) r.lat[i] << 32 | r.lon[i])) {
                        continue;
                    }
                    double d = 0;
                    int k = i;
                    while (k > 0 && d < 100) {
                        d += len(r, k - 1, k);
                        k--;
                    }
                    if (d < 80 || d > 300) {
                        continue;
                    }
                    double bearing = Math.toDegrees(Math.atan2(
                            Roads.x(r.lon[k + 1] - r.lon[k], lat), (r.lat[k + 1] - r.lat[k]) * Roads.UNIT));
                    tried++;
                    long t = System.nanoTime();
                    // About 15 m beside the road, as GPS in a town is.
                    int north = r.lat[k] + (int) (-15 * Math.sin(Math.toRadians(bearing)) / Roads.UNIT);
                    int east = r.lon[k] + (int) (15 * Math.cos(Math.toRadians(bearing)) / Roads.UNIT);
                    Roads.Guide g = roads.guide(north, east, bearing, d, b.name, "right");
                    if (Math.hypot(g.lat - r.lat[k], g.lon - r.lon[k]) * Roads.UNIT < 6) {
                        onRoad++;
                    }
                    Roads.Guide u = roads.guide(north, east, bearing, d, b.name, "uturn");
                    if (!g.path.isEmpty() && u.path.size() > g.path.size()) {
                        throw new AssertionError("a U-turn must not run on");
                    }
                    worst = Math.max(worst, System.nanoTime() - t);
                    if (g.path.isEmpty()) {
                        continue;
                    }
                    boolean hit = false;
                    for (int[] p : g.path) {
                        hit |= p[0] == r.lat[i] && p[1] == r.lon[i];
                    }
                    if (hit) {
                        found++;
                    } else {
                        wrong++;
                    }
                    if (hit && b.name.equals("Cách Mạng Tháng Tám") && g.path.size() > 4) {
                        System.out.println("demo " + r.lat[k] + "," + r.lon[k] + "," + Math.round(bearing)
                                + " in " + Math.round(d) + " m from " + r.name + " path " + g.path.size());
                    }
                }
            }
        }
        System.out.println("put on the right road " + onRoad);
        System.out.println("junctions " + tried + " found " + found + " other way " + wrong
                + " none " + (tried - found - wrong) + " slowest ms " + worst / 1000000);
        if (tried == 0 || found < tried * 0.9) {
            throw new AssertionError("too few turns found");
        }
        System.out.println("ALL PASSED");
    }

    private static double len(Roads.Road r, int i, int k) {
        return Math.hypot(Roads.x(r.lon[k] - r.lon[i], r.lat[i]), (r.lat[k] - r.lat[i]) * Roads.UNIT);
    }

    private static void same(String a, String b) {
        if (!Roads.plain(a).equals(Roads.plain(b))) {
            throw new AssertionError(a + " / " + b + ": " + Roads.plain(a) + " / " + Roads.plain(b));
        }
    }
}