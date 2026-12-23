package app.maimonav;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Sends cards to the chosen watches and keeps only the newest one on the phone. */
final class Cards {
    /** Package suffixes; "card" is the one labelled "look at the map". */
    private static final String[] KINDS = {"left", "right", "straight", "uturn", "card"};

    /** Last card, so that a newly chosen watch gets it at once: direction, distance, street, trip. */
    private static String[] last;
    /** Google Maps' own arrow for it, or null. */
    private static Bitmap lastIcon;

    /** Reading and drawing the map takes too long for the main thread. */
    private static final ExecutorService MAPS = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** The band's battery is small: the map moves only on the way to a near turn, seldom before. */
    private static final int NEAR = 300;
    private static final int SAMPLE_MS = 45000;
    /** Marks the end of a sample among the waiting tasks. */
    private static final Object SAMPLE = new Object();
    private static final int NEAR_MS = 5000;
    private static final int FAR_MS = 30000;
    /** Counts cards, so that a map drawn for an older one is dropped. */
    private static int count;
    private static boolean busy;
    /** The Band 9 gets strip maps on this route, so the position is needed. */
    static boolean strip;
    private static long drawnAt;
    private static int drawnLat;
    private static int drawnLon;
    private static double drawnBearing;

    private Cards() {}

    /** A sample from the app's screen: goes away by itself unless a real card follows. */
    static void sample(Context c, String direction, String distance, String street) {
        Context ctx = c.getApplicationContext();
        Journal.add("sample " + direction);
        send(ctx, direction, distance, street, "");
        MAIN.removeCallbacksAndMessages(SAMPLE);
        MAIN.postAtTime(() -> clear(ctx), SAMPLE, SystemClock.uptimeMillis() + SAMPLE_MS);
    }

    /** A real instruction; icon may be null. */
    static void fromMaps(Context ctx, String direction, String distance, String street, String trip,
            Bitmap icon) {
        MAIN.removeCallbacksAndMessages(SAMPLE);
        Journal.add("instruction: " + direction + " " + distance + " " + street + " (" + trip + ")");
        send(ctx, direction, distance, street, trip, icon);
    }

    /** distance, street and trip as Google Maps words them; trip may be empty. */
    static void send(Context ctx, String direction, String distance, String street, String trip) {
        send(ctx, direction, distance, street, trip, null);
    }

    static void send(Context ctx, String direction, String distance, String street, String trip,
            Bitmap icon) {
        lastIcon = icon;
        last = new String[] {direction, distance, street, trip};
        count++;
        // The map looks for a turn, and here there is none.
        boolean atEnd = direction.equals(Turn.ARRIVED) || direction.equals(Turn.APPROACH);
        boolean map = MapPicture.chosen(ctx) && !atEnd;
        Set<Watch> receivers = Watch.receivers(ctx);
        strip = receivers.contains(Watch.HUAWEI_BAND_9) && Watch.huaweiMap(ctx) && !atEnd;
        if (map || strip) {
            MapService.start(ctx);
        } else {
            MapService.stop(ctx);
        }
        boolean drawn = Drawing.chosen(ctx);
        for (Watch w : Watch.values()) {
            if (receivers.contains(w) && !(drawn && w == Watch.GEAR_FIT)) {
                if (w == Watch.HUAWEI_BAND_9 && strip && MapService.known()) {
                    postStrip(ctx);
                } else {
                    post(ctx, w, direction, distance, street, trip);
                }
            } else {
                cancel(ctx, w);
            }
        }
        if (drawn) {
            Runnable text = () -> post(ctx, Watch.GEAR_FIT, direction, distance, street, trip);
            if (map && MapService.known()) {
                drawMap(ctx, text);
            } else {
                // Without a position yet: the arrow now, the map as soon as there is one.
                Drawing.send(ctx, Drawing.picture(Drawing.tall(ctx), direction, distance, street, icon), text);
            }
        } else {
            Drawing.clear();
        }
    }

    /** One card with the map as it is now: redrawing on the way would buzz the band each time. */
    private static void postStrip(Context c) {
        Context ctx = c.getApplicationContext();
        int card = count;
        String[] now = last;
        int lat = MapService.lat, lon = MapService.lon;
        double bearing = MapService.bearing;
        MAPS.execute(() -> {
            String[] cells = MapPicture.strip(ctx, now[0], now[1], now[2], lat, lon, bearing);
            MAIN.post(() -> {
                if (card == count && last != null) {
                    post(ctx, Watch.HUAWEI_BAND_9, now[0], now[1], now[2], now[3], cells);
                }
            });
        });
    }

    /** instead is null for a redraw on the way, which must not buzz. */
    private static void drawMap(Context c, Runnable instead) {
        Context ctx = c.getApplicationContext();
        int card = count;
        String[] now = last;
        Bitmap icon = lastIcon;
        int lat = MapService.lat, lon = MapService.lon;
        double bearing = MapService.bearing;
        boolean tall = Drawing.tall(ctx);
        busy = true;
        drawnAt = SystemClock.elapsedRealtime();
        drawnLat = lat;
        drawnLon = lon;
        drawnBearing = bearing;
        MAPS.execute(() -> {
            Bitmap map = MapPicture.draw(ctx, tall, now[0], now[1], now[2], icon, lat, lon, bearing);
            MAIN.post(() -> {
                busy = false;
                if (card != count || last == null) {
                    return;
                }
                Bitmap b = map != null ? map : Drawing.picture(tall, now[0], now[1], now[2], icon);
                if (instead != null) {
                    Drawing.send(ctx, b, instead);
                } else {
                    Drawing.refresh(b);
                }
            });
        });
    }

    /** The rider has a new position. */
    static void moved(Context ctx) {
        if (last == null || busy || !MapPicture.chosen(ctx)) {
            return;
        }
        double left = Turn.metres(last[1]);
        boolean near = left > 0 && left <= NEAR;
        if (SystemClock.elapsedRealtime() - drawnAt < (near ? NEAR_MS : FAR_MS)) {
            return;
        }
        double metres = Math.hypot((MapService.lat - drawnLat) * Roads.UNIT,
                Roads.x(MapService.lon - drawnLon, MapService.lat));
        double turned = Double.isNaN(MapService.bearing) ? 0 : Double.isNaN(drawnBearing) ? 180
                : Math.abs(Math.IEEEremainder(MapService.bearing - drawnBearing, 360));
        if (metres > (near ? 25 : 150) || turned > (near ? 30 : 60)) {
            drawMap(ctx, null);
        }
    }

    /** Every distance Maps counts down, for the next redraw of the map. */
    static void distance(String distance) {
        if (last != null && !distance.isEmpty()) {
            last = new String[] {last[0], distance, last[2], last[3]};
        }
    }

    private static void post(Context ctx, Watch watch, String direction, String distance, String street,
            String trip) {
        post(ctx, watch, direction, distance, street, trip, null);
    }

    /** cells: a strip map for the Band 9, or null. */
    private static void post(Context ctx, Watch watch, String direction, String distance, String street,
            String trip, String[] cells) {
        Journal.add("text card for " + watch.label + ": " + direction + " " + distance + " " + street);
        boolean pin = direction.equals(Turn.UNKNOWN) || direction.equals(Turn.ARRIVED)
                || direction.equals(Turn.APPROACH);
        String kind = pin ? "card" : direction;
        String title;
        String body;
        switch (watch) {
            case GEAR_FIT:
                title = Drawing.tall(ctx) ? Turn.gearTallTitle(direction, distance, street)
                        : Turn.gearTitle(direction, distance, street);
                body = street;
                break;
            case HUAWEI_BAND_9:
                title = Turn.huaweiTitle(direction, distance);
                if (Watch.huaweiDrawn(ctx) && Turn.huaweiCells(direction) != null) {
                    body = cells != null ? Turn.huaweiPicture(street, cells)
                            : Turn.huaweiDrawn(direction, distance, street);
                    // Under the arrow there is no room for the rest of the trip.
                    trip = "";
                } else {
                    body = Turn.huaweiBody(direction, distance, street);
                }
                break;
            default:
                title = Turn.title(direction, distance, street);
                body = Turn.sentence(direction, distance, street);
        }
        String text = Turn.text(distance, body, trip);
        if (watch.packages == null) {
            Poster.post(ctx, title, text, true);
            return;
        }
        for (String k : KINDS) {
            if (!k.equals(kind)) {
                Poster.cancelVia(ctx, watch.packages, k);
            }
        }
        Poster.postVia(ctx, watch.packages, kind, title, text);
    }

    private static void cancel(Context ctx, Watch watch) {
        if (watch.packages == null) {
            Poster.cancel(ctx);
            return;
        }
        for (String k : KINDS) {
            Poster.cancelVia(ctx, watch.packages, k);
        }
    }

    static void switchTo(Context ctx, Watch watch) {
        watch.choose(ctx);
        if (Watch.mode(ctx) == Watch.ONE) {
            resend(ctx);
        }
    }

    /** After a change of settings. */
    static void resend(Context ctx) {
        if (last != null) {
            send(ctx, last[0], last[1], last[2], last[3], lastIcon);
        }
    }

    /** Gear Fit Manager lists only apps with an icon: show them to tick them there, then hide. */
    static void showIcons(Context ctx, boolean show) {
        for (Watch w : Watch.values()) {
            if (w.packages == null) {
                continue;
            }
            for (String k : KINDS) {
                Poster.showIcon(ctx, w.packages, k, show);
            }
        }
    }

    static void clear(Context ctx) {
        last = null;
        strip = false;
        count++;
        MapService.stop(ctx);
        Drawing.clear();
        cancelAll(ctx);
    }

    private static void cancelAll(Context ctx) {
        for (Watch w : Watch.values()) {
            cancel(ctx, w);
        }
    }
}