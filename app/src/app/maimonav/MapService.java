package app.maimonav;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.IBinder;
import android.os.SystemClock;

import java.util.Locale;

/**
 * Follows the rider while the map is on the band. Android gives a hidden app its position only a few
 * times an hour, hence a service with a notification. Positions stay in memory on this phone.
 */
public class MapService extends Service implements LocationListener {
    private static final String CHANNEL = "map";
    private static final long FRESH_MS = 15000;

    /** 1e-6 degrees. */
    static int lat;
    static int lon;
    static double bearing = Double.NaN;
    private static long at;
    private static boolean running;
    /** How long to keep the position after the map was closed on the band. */
    private static final long UNUSED_MS = 20000;
    private static final long NOTE_MS = 10000;
    private long notedAt = -NOTE_MS;
    private long usedAt = SystemClock.elapsedRealtime();

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    static boolean known() {
        return at != 0 && SystemClock.elapsedRealtime() - at < FRESH_MS;
    }

    static void start(Context c) {
        if (!running && allowed(c)) {
            c.startForegroundService(new Intent(c, MapService.class));
        }
    }

    static void stop(Context c) {
        if (running) {
            c.stopService(new Intent(c, MapService.class));
        }
    }

    /** For tests over USB, without a real position. */
    static void pretend(int testLat, int testLon, double testBearing) {
        lat = testLat;
        lon = testLon;
        bearing = testBearing;
        at = SystemClock.elapsedRealtime();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        Journal.open(this);
        running = true;
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(
                CHANNEL, "Bản đồ trên vòng tay", NotificationManager.IMPORTANCE_LOW));
        // 1 is the Band 9 card, see Poster
        startForeground(2, new Notification.Builder(this, CHANNEL)
                .setSmallIcon(iconOf(this))
                .setContentTitle("Đang vẽ bản đồ lên vòng tay")
                .setContentText("Dùng vị trí trong lúc dẫn đường")
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), 0))
                .build());
        try {
            getSystemService(LocationManager.class)
                    .requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
            Journal.add("following position");
        } catch (SecurityException | IllegalArgumentException e) {
            Journal.add("no position", e);
            stopSelf();
        }
    }

    private static int iconOf(Context c) {
        return c.getApplicationInfo().icon;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        getSystemService(LocationManager.class).removeUpdates(this);
        super.onDestroy();
    }

    @Override
    public void onLocationChanged(Location l) {
        if (Drawing.active() || Cards.strip) {
            usedAt = SystemClock.elapsedRealtime();
        } else if (SystemClock.elapsedRealtime() - usedAt > UNUSED_MS) {
            // The next card starts it again.
            Journal.add("position not needed");
            stopSelf();
            return;
        }
        if (l.hasAccuracy() && l.getAccuracy() > 50) {
            return;
        }
        lat = (int) Math.round(l.getLatitude() * 1e6);
        lon = (int) Math.round(l.getLongitude() * 1e6);
        // Standing still the bearing is noise: keep the last one.
        if (l.hasBearing() && l.getSpeed() > 1.5) {
            bearing = l.getBearing();
        }
        at = SystemClock.elapsedRealtime();
        if (at - notedAt > NOTE_MS) {
            notedAt = at;
            Journal.add(String.format(Locale.US, "at %.5f,%.5f %.0f km/h bearing %.0f within %.0f m, phone battery %d%%",
                    lat / 1e6, lon / 1e6, l.getSpeed() * 3.6, bearing, l.getAccuracy(), Journal.battery()));
        }
        Cards.moved(this);
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(String provider) {}

    @Override
    public void onProviderDisabled(String provider) {}

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
