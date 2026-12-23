package app.maimonav;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The way to the next turn in 7 x 6 characters, for a band that shows text only: the rider at the
 * bottom, the way straight up, the real side streets before the turn on their real sides. Not to
 * scale, like the strip maps of rally drivers. No Android classes, so it can be tested on a PC.
 */
final class StripMap {
    static final int COLUMNS = 7;
    static final int ROWS = 6;
    private static final int MIDDLE = 3;
    private static final int TURN = 1;
    /** Side streets fit between the rider and the turn. */
    private static final int SIDES = 3;
    /** Metres: the two halves of a wide road are one crossing. */
    private static final double SAME = 18;

    /** A crossing on the way. */
    static final class Side {
        double at;
        boolean left;
        boolean right;
    }

    private StripMap() {}

    /**
     * Rows of: # the way, = a street to the side, | the road going on, ^ &lt; &gt; arrow heads.
     * Null when the way is not known, so that nothing is made up.
     */
    static String[] cells(Roads roads, int lat, int lon, double bearing, double metres, String street,
            String direction) {
        boolean left = direction.equals("left"), right = direction.equals("right");
        if (!left && !right && !direction.equals("straight")) {
            return null;
        }
        Roads.Guide g = roads.guide(lat, lon, bearing, metres, street, direction);
        if (g.path.isEmpty() || g.turn < 1) {
            return null;
        }
        List<Roads.Road> near = roads.around(g.lat, g.lon, metres + 200);
        char[][] c = new char[ROWS][COLUMNS];
        for (char[] row : c) {
            Arrays.fill(row, ' ');
        }
        c[ROWS - 1][MIDDLE] = '^';
        for (int y = TURN; y < ROWS - 1; y++) {
            c[y][MIDDLE] = '#';
        }

        List<Side> sides = sides(near, g);
        // The ones just before the turn matter most: they are where one turns too early.
        List<Side> last = sides.subList(Math.max(0, sides.size() - SIDES), sides.size());
        double way = length(g);
        int below = ROWS - 1;
        for (int i = 0; i < last.size(); i++) {
            int y = ROWS - 1 - (int) Math.round(last.get(i).at / way * (ROWS - 1 - TURN));
            // Each in a row of its own, in order.
            y = Math.max(TURN + last.size() - i, Math.min(below - 1, y));
            below = y;
            side(c[y], last.get(i).left, last.get(i).right);
        }

        Side there = crossing(near, g, g.turn);
        boolean on = goesOn(near, g);
        if (left || right) {
            for (int x = left ? 1 : MIDDLE; x <= (left ? MIDDLE : COLUMNS - 2); x++) {
                c[TURN][x] = '#';
            }
            c[TURN][left ? 0 : COLUMNS - 1] = left ? '<' : '>';
            if (left ? there.right : there.left) {
                side(c[TURN], !left, left);
            }
            if (on) {
                c[TURN - 1][MIDDLE] = '|';
            }
        } else {
            side(c[TURN], there.left, there.right);
            c[TURN - 1][MIDDLE] = '^';
        }
        String[] out = new String[ROWS];
        for (int y = 0; y < ROWS; y++) {
            out[y] = new String(c[y]);
        }
        return out;
    }

    private static void side(char[] row, boolean left, boolean right) {
        for (int x = 0; x < COLUMNS; x++) {
            if (x < MIDDLE && left || x > MIDDLE && right) {
                row[x] = '=';
            }
        }
    }

    /** Crossings between the rider and the turn, nearest first. */
    static List<Side> sides(List<Roads.Road> near, Roads.Guide g) {
        List<Side> out = new ArrayList<>();
        double at = 0, whole = length(g);
        for (int i = 1; i < g.turn; i++) {
            at += metres(g.path.get(i - 1), g.path.get(i));
            // Too close to the rider, or part of the turn itself.
            if (at < 10 || whole - at < SAME) {
                continue;
            }
            Side s = crossing(near, g, i);
            if (!s.left && !s.right) {
                continue;
            }
            Side before = out.isEmpty() ? null : out.get(out.size() - 1);
            if (before != null && at - before.at < SAME) {
                before.left |= s.left;
                before.right |= s.right;
            } else {
                s.at = at;
                out.add(s);
            }
        }
        return out;
    }

    static double length(Roads.Guide g) {
        double d = 0;
        for (int i = 1; i <= g.turn; i++) {
            d += metres(g.path.get(i - 1), g.path.get(i));
        }
        return d;
    }

    /** Streets leaving this point of the way to the sides, seen in the direction of travel. */
    private static Side crossing(List<Roads.Road> near, Roads.Guide g, int i) {
        Side s = new Side();
        double heading = bearing(g.path.get(i - 1), g.path.get(i));
        for (int[] to : neighbours(near, g.path.get(i))) {
            if (onWay(g, to, i)) {
                continue;
            }
            double turn = Math.IEEEremainder(bearing(g.path.get(i), to) - heading, 360);
            if (turn > 35 && turn < 150) {
                s.right = true;
            } else if (turn < -35 && turn > -150) {
                s.left = true;
            }
        }
        return s;
    }

    /** The road ridden so far continues beyond the turn. */
    private static boolean goesOn(List<Roads.Road> near, Roads.Guide g) {
        double heading = bearing(g.path.get(g.turn - 1), g.path.get(g.turn));
        for (int[] to : neighbours(near, g.path.get(g.turn))) {
            if (!onWay(g, to, g.turn) && Math.abs(Math.IEEEremainder(
                    bearing(g.path.get(g.turn), to) - heading, 360)) <= 35) {
                return true;
            }
        }
        return false;
    }

    private static boolean onWay(Roads.Guide g, int[] p, int i) {
        for (int k = Math.max(0, i - 1); k <= Math.min(g.path.size() - 1, i + 1); k++) {
            if (g.path.get(k)[0] == p[0] && g.path.get(k)[1] == p[1]) {
                return true;
            }
        }
        return false;
    }

    /** Points next to this one on any road through it. */
    private static List<int[]> neighbours(List<Roads.Road> near, int[] p) {
        List<int[]> out = new ArrayList<>();
        for (Roads.Road r : near) {
            for (int i = 0; i < r.lat.length; i++) {
                if (r.lat[i] != p[0] || r.lon[i] != p[1]) {
                    continue;
                }
                if (i > 0) {
                    out.add(new int[] {r.lat[i - 1], r.lon[i - 1]});
                }
                if (i + 1 < r.lat.length) {
                    out.add(new int[] {r.lat[i + 1], r.lon[i + 1]});
                }
            }
        }
        return out;
    }

    private static double metres(int[] a, int[] b) {
        return Math.hypot(Roads.x(b[1] - a[1], a[0]), (b[0] - a[0]) * Roads.UNIT);
    }

    private static double bearing(int[] a, int[] b) {
        return Math.toDegrees(Math.atan2(Roads.x(b[1] - a[1], a[0]), (b[0] - a[0]) * Roads.UNIT));
    }
}
