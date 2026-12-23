package app.maimonav;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Strip maps for the Band 9 at real junctions in Ba Ria: which side they turn to, and their shape. */
public class StripTest {
    public static void main(String[] a) throws Exception {
        Roads roads = new Roads(Files.readAllBytes(Paths.get(a[0])));
        int lat = 10500000, lon = 107170000, made = 0, none = 0, wrongSide = 0, shown = 0;
        long worst = 0;
        Map<Integer, Integer> counts = new TreeMap<>();
        List<Roads.Road> all = roads.around(lat, lon, 2500);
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
                for (int i = 1; i < r.lat.length; i++) {
                    if (!on.contains((long) r.lat[i] << 32 | r.lon[i])) {
                        continue;
                    }
                    double d = 0;
                    int k = i;
                    while (k > 0 && d < 200) {
                        d += Math.hypot(Roads.x(r.lon[k] - r.lon[k - 1], lat), (r.lat[k] - r.lat[k - 1]) * Roads.UNIT);
                        k--;
                    }
                    if (d < 80) {
                        continue;
                    }
                    double heading = Math.toDegrees(Math.atan2(
                            Roads.x(r.lon[k + 1] - r.lon[k], lat), (r.lat[k + 1] - r.lat[k]) * Roads.UNIT));
                    for (String way : new String[] {"left", "right", "straight"}) {
                        long t = System.nanoTime();
                        String[] c = StripMap.cells(roads, r.lat[k], r.lon[k], heading, d, b.name, way);
                        worst = Math.max(worst, System.nanoTime() - t);
                        if (c == null) {
                            none++;
                            continue;
                        }
                        made++;
                        check(c, way);
                        Roads.Guide g = roads.guide(r.lat[k], r.lon[k], heading, d, b.name, way);
                        List<StripMap.Side> sides = StripMap.sides(roads.around(g.lat, g.lon, d + 200), g);
                        counts.merge(sides.size(), 1, Integer::sum);
                        int rows = 0;
                        for (int y = 2; y < StripMap.ROWS - 1; y++) {
                            rows += c[y].contains("=") ? 1 : 0;
                        }
                        if (rows != Math.min(3, sides.size())) {
                            throw new AssertionError("side streets " + sides.size() + " shown " + rows);
                        }
                        // The new street must really go to that side.
                        if (g.path.size() > g.turn + 1) {
                            double in = angle(g.path.get(g.turn - 1), g.path.get(g.turn));
                            double out = angle(g.path.get(g.turn), g.path.get(g.turn + 1));
                            double turn = Math.IEEEremainder(out - in, 360);
                            if (way.equals("left") && turn > 0 || way.equals("right") && turn < 0) {
                                wrongSide++;
                            }
                        }
                        if (shown < 5 && sides.size() == shown % 4 && r.name.length() > 0 && !way.equals("straight")
                                && g.path.size() > g.turn + 1) {
                            shown++;
                            System.out.println(r.name + " " + way + " " + b.name + " in " + Math.round(d)
                                    + " m, side streets " + sides.size() + "\n[" + String.join("]\n[", c) + "]");
                        }
                    }
                }
            }
        }
        if (StripMap.cells(roads, 10495380, 107169416, 21, 150, "Lê Lợi", "uturn") != null
                || StripMap.cells(roads, 10495380, 107169416, 21, 150, "Không Có Đường Này", "left") != null) {
            throw new AssertionError("a map was made up");
        }
        System.out.println("side streets " + counts);
        System.out.println("maps " + made + " none " + none + " wrong side " + wrongSide + " slowest ms " + worst / 1000000);
        if (made < 1000 || wrongSide > 0) {
            throw new AssertionError("too few maps or a wrong side");
        }
        System.out.println("ALL PASSED");
    }

    private static void check(String[] c, String way) {
        if (c.length != StripMap.ROWS || c[5].charAt(3) != '^') {
            throw new AssertionError("no rider");
        }
        for (String row : c) {
            if (row.length() != StripMap.COLUMNS) {
                throw new AssertionError("row width");
            }
        }
        for (int y = 2; y < 5; y++) {
            if (c[y].charAt(3) != '#') {
                throw new AssertionError("the way is broken");
            }
        }
        boolean ok = way.equals("left") ? c[1].startsWith("<###") : way.equals("right") ? c[1].endsWith("###>")
                : c[0].charAt(3) == '^';
        if (!ok) {
            throw new AssertionError(way + ": " + String.join("/", c));
        }
    }

    private static double angle(int[] a, int[] b) {
        return Math.toDegrees(Math.atan2(Roads.x(b[1] - a[1], a[0]), (b[0] - a[0]) * Roads.UNIT));
    }
}
