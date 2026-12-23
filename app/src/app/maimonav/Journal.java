package app.maimonav;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.BatteryManager;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.RandomAccessFile;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * What happened on a ride: one text file a day and the pictures sent to the band, in the app's own
 * folder on the phone. Holds positions, so it is never sent anywhere.
 */
final class Journal {
    private static final String TAG = "MaimoNav";
    private static final int DAYS = 14;
    private static final int PICTURES = 400;
    private static final ExecutorService DISK = Executors.newSingleThreadExecutor();

    private static File dir;
    private static Context app;

    private Journal() {}

    /** Every entry point of the app calls this first. */
    static synchronized void open(Context c) {
        if (dir != null) {
            return;
        }
        app = c.getApplicationContext();
        dir = new File(c.getExternalFilesDir(null), "journal");
        new File(dir, "pictures").mkdirs();
        Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
            StringWriter s = new StringWriter();
            e.printStackTrace(new PrintWriter(s));
            // At once: the process is about to end.
            write(new Date(), "CRASH " + s);
            system.uncaughtException(thread, e);
        });
        DISK.execute(() -> {
            trim(dir, DAYS, ".txt");
            trim(new File(dir, "pictures"), PICTURES, ".png");
        });
        String version = "?";
        try {
            version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            Log.w(TAG, e);
        }
        add("--- Band_Navi " + version + " started, phone battery " + battery() + "%");
    }

    static int battery() {
        return app.getSystemService(BatteryManager.class)
                .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
    }

    static void add(String line) {
        Log.i(TAG, line);
        Date now = new Date();
        DISK.execute(() -> write(now, line));
    }

    static void add(String line, Throwable e) {
        Log.w(TAG, line, e);
        Date now = new Date();
        DISK.execute(() -> write(now, line + ": " + e));
    }

    /** Named by the time, as in the text. */
    static void picture(Bitmap b) {
        String name = time("yyyy-MM-dd_HH-mm-ss-SSS", new Date()) + ".png";
        DISK.execute(() -> {
            if (dir == null) {
                return;
            }
            try (FileOutputStream out = new FileOutputStream(new File(dir, "pictures/" + name))) {
                b.compress(Bitmap.CompressFormat.PNG, 100, out);
            } catch (IOException e) {
                Log.w(TAG, "picture not kept", e);
            }
        });
    }

    private static synchronized void write(Date when, String line) {
        if (dir == null) {
            return;
        }
        File f = new File(dir, time("yyyy-MM-dd", when) + ".txt");
        try (FileOutputStream out = new FileOutputStream(f, true)) {
            out.write((time("HH:mm:ss.SSS", when) + " " + line + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Log.w(TAG, "journal not written", e);
        }
    }

    /** The end of the newest day, for the app's screen. */
    static String tail() {
        File[] days = files(dir, ".txt");
        if (days.length == 0) {
            return "";
        }
        try (RandomAccessFile in = new RandomAccessFile(days[days.length - 1], "r")) {
            int size = (int) Math.min(in.length(), 30000);
            byte[] b = new byte[size];
            in.seek(in.length() - size);
            in.readFully(b);
            String s = new String(b, StandardCharsets.UTF_8);
            return size < 30000 ? s : s.substring(s.indexOf('\n') + 1);
        } catch (IOException e) {
            return String.valueOf(e);
        }
    }

    static void erase() {
        DISK.execute(() -> {
            trim(dir, 0, ".txt");
            trim(new File(dir, "pictures"), 0, ".png");
        });
    }

    private static void trim(File folder, int keep, String type) {
        File[] all = files(folder, type);
        for (int i = 0; i < all.length - keep; i++) {
            all[i].delete();
        }
    }

    /** Oldest first: the names begin with the date. */
    private static File[] files(File folder, String type) {
        File[] all = folder.listFiles((d, name) -> name.endsWith(type));
        if (all == null) {
            return new File[0];
        }
        Arrays.sort(all);
        return all;
    }

    private static String time(String pattern, Date when) {
        return new SimpleDateFormat(pattern, Locale.US).format(when);
    }
}
