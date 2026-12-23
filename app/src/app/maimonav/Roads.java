package app.maimonav;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * OpenStreetMap roads from roads.bin (format: map/make_roads.py). No Android classes, so it can be
 * tested on a PC. Positions are 1e-6 degrees.
 */
final class Roads {
    private static final int CELL = 5000;
    /** Metres in 1e-6 degrees of latitude. */
    static final double UNIT = 0.11132;

    static final class Road {
        /** 0 motorway and trunk, 1 primary and secondary, 2 tertiary, 3 small streets. */
        int kind;
        /** km/h, or 0 when the map does not say. */
        int speed;
        /** 0 both ways, 1 as drawn, 2 against. */
        int oneway;
        String name = "";
        int[] lat;
        int[] lon;
    }

    /** What to draw for the next instruction. */
    static final class Guide {
        /** The road the rider is on, or null. */
        Road current;
        /** The rider, moved onto that road when it is near. */
        int lat;
        int lon;
        /** The way to the turn and a little beyond, or empty when it could not be told. */
        List<int[]> path = new ArrayList<>();
        /** Which point of the path is the turn. */
        int turn;
    }

    private final ByteBuffer b;
    private final int cells;
    private final String[] names;

    Roads(byte[] file) {
        b = ByteBuffer.wrap(file);
        if (b.getInt(0) != 0x424E5231) {
            throw new IllegalArgumentException("not a roads file");
        }
        cells = b.getInt(4);
        int at = 8 + 12 * cells;
        names = new String[b.getInt(at)];
        at += 4;
        for (int i = 0; i < names.length; i++) {
            int n = b.getShort(at) & 0xFFFF;
            names[i] = new String(file, at + 2, n, StandardCharsets.UTF_8);
            at += 2 + n;
        }
    }

    /** Roads touching the square of that many metres around a place. */
    List<Road> around(int lat, int lon, double metres) {
        int dLat = (int) (metres / UNIT), dLon = (int) (metres / UNIT / cos(lat));
        Set<Integer> ways = new HashSet<>();
        for (int r = Math.floorDiv(lat - dLat, CELL); r <= Math.floorDiv(lat + dLat, CELL); r++) {
            for (int c = Math.floorDiv(lon - dLon, CELL); c <= Math.floorDiv(lon + dLon, CELL); c++) {
                int i = find(r * 100000 + c);
                for (int k = 0; i >= 0 && k < b.getInt(8 + 12 * i + 8); k++) {
                    ways.add(b.getInt(b.getInt(8 + 12 * i + 4) + 4 * k));
                }
            }
        }
        List<Road> out = new ArrayList<>();
        for (int at : ways) {
            out.add(road(at));
        }
        return out;
    }

    private int find(int key) {
        int lo = 0, hi = cells - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1, k = b.getInt(8 + 12 * mid);
            if (k == key) {
                return mid;
            }
            if (k < key) {
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return -1;
    }

    private Road road(int at) {
        Road r = new Road();
        r.kind = b.get(at);
        r.speed = b.getShort(at + 1);
        r.oneway = b.get(at + 3);
        int name = b.getInt(at + 4);
        if (name >= 0) {
            r.name = names[name];
        }
        int n = b.getShort(at + 8) & 0xFFFF;
        r.lat = new int[n];
        r.lon = new int[n];
        for (int i = 0; i < n; i++) {
            r.lat[i] = b.getInt(at + 10 + 8 * i);
            r.lon[i] = b.getInt(at + 14 + 8 * i);
        }
        return r;
    }

    // --- the way to the next turn

    /**
     * Follows the roads from the rider to where the street Maps names begins, about as far as Maps
     * says. bearing is in degrees, NaN when standing still. Leaves the path empty rather than guess.
     */
    Guide guide(int lat, int lon, double bearing, double metres, String street, String direction) {
        Guide g = new Guide();
        g.lat = lat;
        g.lon = lon;
        boolean search = metres > 0 && metres <= 1500 && !street.isEmpty();
        List<Road> roads = around(lat, lon, search ? metres + 200 : 60);
        double best = 45, off = 0;
        int seg = 0;
        double along = 0;
        for (Road r : roads) {
            for (int i = 0; i + 1 < r.lat.length; i++) {
                double ax = x(r.lon[i] - lon, lat), ay = (r.lat[i] - lat) * UNIT;
                double dx = x(r.lon[i + 1] - r.lon[i], lat), dy = (r.lat[i + 1] - r.lat[i]) * UNIT;
                double len = dx * dx + dy * dy;
                double t = len == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / len));
                double d = Math.hypot(ax + t * dx, ay + t * dy), away = d;
                if (!Double.isNaN(bearing)) {
                    double turn = Math.toRadians(Math.toDegrees(Math.atan2(dx, dy)) - bearing);
                    d += 25 * (r.oneway == 0 ? 1 - Math.abs(Math.cos(turn))
                            : (1 - Math.cos(turn) * (r.oneway == 1 ? 1 : -1)) / 2);
                }
                if (d < best) {
                    best = d;
                    off = away;
                    g.current = r;
                    seg = i;
                    along = t;
                }
            }
        }
        if (g.current != null && off < 35) {
            Road r = g.current;
            g.lat = (int) Math.round(r.lat[seg] + along * (r.lat[seg + 1] - r.lat[seg]));
            g.lon = (int) Math.round(r.lon[seg] + along * (r.lon[seg + 1] - r.lon[seg]));
        }
        if (g.current == null || !search) {
            return g;
        }

        Map<Long, List<long[]>> next = new HashMap<>();
        Set<Long> targets = new HashSet<>();
        String wanted = plain(street);
        for (Road r : roads) {
            boolean named = !r.name.isEmpty() && plain(r.name).equals(wanted);
            for (int i = 0; i < r.lat.length; i++) {
                long k = key(r.lat[i], r.lon[i]);
                if (named) {
                    targets.add(k);
                }
                if (i + 1 < r.lat.length) {
                    long n = key(r.lat[i + 1], r.lon[i + 1]);
                    if (r.oneway != 2) {
                        next.computeIfAbsent(k, z -> new ArrayList<>()).add(new long[] {n, named ? 1 : 0});
                    }
                    if (r.oneway != 1) {
                        next.computeIfAbsent(n, z -> new ArrayList<>()).add(new long[] {k, named ? 1 : 0});
                    }
                }
            }
        }

        Road c = g.current;
        long me = key(g.lat, g.lon);
        Map<Long, Double> dist = new HashMap<>();
        Map<Long, Long> from = new HashMap<>();
        PriorityQueue<double[]> queue = new PriorityQueue<>((p, q) -> Double.compare(p[0], q[0]));
        Map<Integer, Long> ids = new HashMap<>();
        double way = Math.toDegrees(Math.atan2(x(c.lon[seg + 1] - c.lon[seg], lat),
                (c.lat[seg + 1] - c.lat[seg]) * UNIT));
        boolean ahead = Double.isNaN(bearing) || Math.cos(Math.toRadians(way - bearing)) >= 0;
        double segment = metres(key(c.lat[seg], c.lon[seg]), key(c.lat[seg + 1], c.lon[seg + 1]));
        // Without a bearing either way is possible.
        if (c.oneway != 2 && ahead) {
            start(key(c.lat[seg + 1], c.lon[seg + 1]), (1 - along) * segment, me, dist, from, queue, ids);
        }
        if (c.oneway != 1 && (!ahead || Double.isNaN(bearing))) {
            start(key(c.lat[seg], c.lon[seg]), along * segment, me, dist, from, queue, ids);
        }
        Set<Long> done = new HashSet<>();
        long turn = 0;
        double miss = Math.max(60, metres * 0.25);
        while (!queue.isEmpty()) {
            double[] top = queue.poll();
            long k = ids.get((int) top[1]);
            if (!done.add(k)) {
                continue;
            }
            if (top[0] > metres * 1.25 + 60) {
                break;
            }
            // Where the street is first met: further points of it are already on it.
            Long before = from.get(k);
            if (targets.contains(k) && !targets.contains(before) && Math.abs(top[0] - metres) < miss) {
                miss = Math.abs(top[0] - metres);
                turn = k;
            }
            for (long[] e : next.getOrDefault(k, Collections.emptyList())) {
                double d = top[0] + metres(k, e[0]);
                Double old = dist.get(e[0]);
                if (e[0] != before && (old == null || d < old)) {
                    dist.put(e[0], d);
                    from.put(e[0], k);
                    ids.put(ids.size(), e[0]);
                    queue.add(new double[] {d, ids.size() - 1});
                }
            }
        }
        if (turn == 0) {
            return g;
        }
        for (long k = turn; ; k = from.get(k)) {
            g.path.add(0, point(k));
            if (k == me) {
                break;
            }
        }
        g.turn = g.path.size() - 1;
        // A U-turn goes back the same way: nothing to add.
        if (!direction.equals("uturn")) {
            long before = from.get(turn);
            beyond(g.path, turn, before != turn ? bearing(before, turn) : ahead ? way : way + 180,
                    next, direction);
        }
        return g;
    }

    private static void start(long k, double d, long me, Map<Long, Double> dist, Map<Long, Long> from,
            PriorityQueue<double[]> queue, Map<Integer, Long> ids) {
        dist.put(k, d);
        from.put(k, me);
        ids.put(ids.size(), k);
        queue.add(new double[] {d, ids.size() - 1});
    }

    /** Continues along the new street on the side Maps says, for a few houses. */
    private static void beyond(List<int[]> path, long at, double heading, Map<Long, List<long[]>> next,
            String direction) {
        double left = 150;
        double want = direction.equals("left") ? -90 : direction.equals("right") ? 90
                : 0;
        while (left > 0) {
            long to = 0;
            double off = want == 0 ? 60 : 75;
            for (long[] e : next.getOrDefault(at, Collections.emptyList())) {
                double d = Math.abs(turn(bearing(at, e[0]) - heading - want));
                if (e[1] == 1 && d < off) {
                    off = d;
                    to = e[0];
                }
            }
            if (to == 0) {
                return;
            }
            path.add(point(to));
            left -= metres(at, to);
            heading = bearing(at, to);
            at = to;
            want = 0;
        }
    }

    /** Lower case without "Đường", "về hướng" and the like, for comparing the two maps' names. */
    static String plain(String name) {
        return Normalizer.normalize(Turn.road(name), Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
                .replaceAll("^(đường|phố|đại lộ|đ\\.)\\s+", "")
                .replaceAll("^quốc lộ\\s*", "ql").replaceAll("^ql[.\\s]*", "ql")
                .replaceAll("^tỉnh lộ\\s*", "tl").replaceAll("\\btháng tám$", "tháng 8")
                .replaceAll("[\\s.-]+", " ").trim();
    }

    private static double cos(int lat) {
        return Math.cos(Math.toRadians(lat / 1e6));
    }

    static double x(int dLon, int lat) {
        return dLon * UNIT * cos(lat);
    }

    private static long key(int lat, int lon) {
        return (long) lat << 32 | lon & 0xFFFFFFFFL;
    }

    private static int[] point(long k) {
        return new int[] {(int) (k >> 32), (int) k};
    }

    private static double metres(long p, long q) {
        int[] a = point(p), c = point(q);
        return Math.hypot(x(c[1] - a[1], a[0]), (c[0] - a[0]) * UNIT);
    }

    private static double bearing(long p, long q) {
        int[] a = point(p), c = point(q);
        return Math.toDegrees(Math.atan2(x(c[1] - a[1], a[0]), (c[0] - a[0]) * UNIT));
    }

    /** Into -180..180. */
    private static double turn(double d) {
        return ((d + 180) % 360 + 360) % 360 - 180;
    }
}
