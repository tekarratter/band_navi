package app.maimonav;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import com.samsung.android.sdk.cup.Scup;
import com.samsung.android.sdk.cup.ScupDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the whole Gear Fit screen instead of posting a notification, whose icon the band keeps
 * small. Goes through Samsung's old CUP library to Gear Fit Manager.
 */
final class Drawing {
    /** Setting: draw instead of text. */
    static final String DRAW = "gear_draw";
    /** The band's screen, held upright. */
    static final int WIDTH = 128;
    static final int HEIGHT = 432;
    /** Below this the band puts its back button. */
    private static final int BOTTOM = 344;
    /** Held sideways the button is on the right. */
    static final int RIGHT = 372;

    /** For tests over USB: asks the band for a copy of its screen after each picture. */
    static boolean capture;

    private static final String MANAGER = "com.samsung.android.wms";
    private static final int ANSWER_MS = 5000;
    /** Shortest time between two pictures, and between closing the drawing and opening another. */
    private static final int GAP_MS = 1000;
    private static final int REOPEN_MS = 3000;
    /** How long a silent band is left alone; it has hung once after many requests in a row. */
    private static final int QUIET_MS = 60000;
    /** The same for one that is not connected, which harms nothing. */
    private static final int AWAY_MS = 10000;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static long quietUntil;
    private static long closedAt = -REOPEN_MS;
    private static Runnable opening;

    private static boolean loaded;
    private static Screen screen;

    private Drawing() {}

    static boolean chosen(Context c) {
        SharedPreferences p = c.getSharedPreferences("band_navi", Context.MODE_PRIVATE);
        return Watch.receivers(c).contains(Watch.GEAR_FIT)
                && p.getBoolean(DRAW, false);
    }

    /** The band is worn with its screen upright. */
    static boolean tall(Context c) {
        return c.getSharedPreferences("band_navi", Context.MODE_PRIVATE)
                .getBoolean(MainActivity.TALL, false);
    }

    /** Runs instead when the band does not take the picture. */
    static void send(Context c, Bitmap picture, Runnable instead) {
        // To look at over USB after a ride.
        save(c, picture, "last.png");
        cancelOpening();
        long now = SystemClock.elapsedRealtime();
        if (now < quietUntil) {
            Journal.add("band left alone");
            instead.run();
            return;
        }
        if (screen != null) {
            if (screen.upright == upright(picture)) {
                screen.show(picture, instead);
                return;
            }
            screen.close();
        }
        opening = () -> {
            opening = null;
            try {
                load(c);
                screen = Screen.open(new ManagerContext(c.getApplicationContext()), picture, instead);
            } catch (Exception | LinkageError e) {
                Journal.add("drawing failed", e);
                screen = null;
                instead.run();
            }
        };
        MAIN.postDelayed(opening, Math.max(0, closedAt + REOPEN_MS - now));
    }

    private static boolean upright(Bitmap picture) {
        return picture.getHeight() > picture.getWidth();
    }

    private static void cancelOpening() {
        if (opening != null) {
            MAIN.removeCallbacks(opening);
            opening = null;
        }
    }

    private static void save(Context c, Bitmap b, String name) {
        try (FileOutputStream out = new FileOutputStream(new File(c.getExternalFilesDir(null), name))) {
            b.compress(Bitmap.CompressFormat.PNG, 100, out);
            if (name.equals("band.png")) {
                Journal.add(name + " saved");
            }
        } catch (IOException e) {
            Journal.add(name + " not saved", e);
        }
    }

    /** Replaces the picture without buzzing; nothing when the rider has closed it on the band. */
    static void refresh(Bitmap picture) {
        if (screen != null && screen.upright == upright(picture)) {
            save(screen.getContext(), picture, "last.png");
            screen.refresh(picture);
        }
    }

    /** On the band, or about to be. */
    static boolean active() {
        return screen != null || opening != null;
    }

    static void clear() {
        cancelOpening();
        Screen s = screen;
        screen = null;
        if (s != null) {
            s.close();
        }
    }

    private static void load(Context c) throws Exception {
        if (loaded) {
            return;
        }
        // The library looks for this in a folder Android no longer lets other apps open.
        System.load(c.getPackageManager().getApplicationInfo(MANAGER, 0).nativeLibraryDir
                + "/libSpiCodec.so");
        // Scup.initialize() would fail on that folder, and reports app use to Samsung; all else it
        // does is check the phone and set this.
        Field ready = Scup.class.getDeclaredField("mIsInitialized");
        ready.setAccessible(true);
        ready.setBoolean(null, true);
        loaded = true;
    }

    /** The library names no package when it connects, which Android has refused since version 5. */
    private static final class ManagerContext extends ContextWrapper {
        ManagerContext(Context base) {
            super(base);
        }

        @Override
        public Context getApplicationContext() {
            return this;
        }

        @Override
        public boolean bindService(Intent service, ServiceConnection conn, int flags) {
            return super.bindService(service.setPackage(MANAGER), conn, flags);
        }
    }

    /** Sends one picture at a time and waits until the band says it is on the screen. */
    private static final class Screen extends ScupDialog {
        private final Runnable noAnswer = () -> silent("no answer", QUIET_MS);
        private final Runnable next = this::draw;
        private final boolean upright;
        private Bitmap picture;
        private Runnable instead;
        private boolean open;
        private boolean closed;
        /** A picture is on its way to the band. */
        private boolean sending;
        /** There is a newer one than the last sent. */
        private boolean waiting = true;
        private boolean buzz = true;
        private long sentAt = -GAP_MS;

        /** Stands in the library's list of dialogs while one is being made. */
        private static final Object HOLD = new Object();
        private static boolean holding;

        /**
         * A dialog the same way round as the picture; in the other the picture is cut to its middle. The library has no public way to ask for it, and once it is connected its
         * constructor sends the request at once, sideways. So the request is held back until this
         * is set.
         */
        @SuppressWarnings("unchecked")
        static Screen open(Context c, Bitmap picture, Runnable instead) throws Exception {
            Field all = ScupDialog.class.getDeclaredField("mDialogArray");
            all.setAccessible(true);
            if (all.get(null) == null) {
                all.set(null, new ArrayList<Object>());
            }
            List<Object> dialogs = (List<Object>) all.get(null);
            Screen s;
            dialogs.add(HOLD);
            holding = true;
            try {
                s = new Screen(c, picture, instead);
            } finally {
                holding = false;
                dialogs.remove(HOLD);
            }
            Field upright = ScupDialog.class.getDeclaredField("mSupportPortraitMode");
            upright.setAccessible(true);
            upright.setBoolean(s, s.upright);
            Field com = ScupDialog.class.getDeclaredField("mCom");
            com.setAccessible(true);
            Method bound = com.getType().getDeclaredMethod("isBinded");
            bound.setAccessible(true);
            // Otherwise the library sends the request itself when it is connected.
            if ((Boolean) bound.invoke(com.get(null))) {
                Method add = ScupDialog.class.getDeclaredMethod("addDialog");
                add.setAccessible(true);
                add.invoke(s);
            }
            return s;
        }

        /** The library asks whether a dialog is in its list already before it sends the request. */
        @Override
        public boolean equals(Object o) {
            return o == this || holding && o == HOLD;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(this);
        }

        private Screen(Context c, Bitmap picture, Runnable instead) {
            super(c);
            upright = upright(picture);
            this.picture = picture;
            this.instead = instead;
            MAIN.postDelayed(noAnswer, ANSWER_MS);
        }

        @Override
        protected void onCreate() {
            super.onCreate();
            MAIN.removeCallbacks(noAnswer);
            if (closed) {
                finish();
                return;
            }
            open = true;
            setBackEnabled(true);
            setBackPressedListener(d -> {
                Journal.add("closed on the band");
                close();
            });
            setUpdateCompleteListener((d, tag) -> {
                if ("picture".equals(tag)) {
                    MAIN.removeCallbacks(noAnswer);
                    sending = false;
                    Journal.add("drawing shown after " + (SystemClock.elapsedRealtime() - sentAt) + " ms");
                    draw();
                }
            });
            draw();
        }

        @Override
        protected void onCreateFailed(String reason) {
            silent(reason, AWAY_MS);
        }

        @Override
        protected void onDestroy() {
            super.onDestroy();
            Journal.add("drawing closed");
            closed = true;
            forget();
        }

        /** A new instruction: buzzes, and falls back to the text card. */
        void show(Bitmap picture, Runnable instead) {
            this.instead = instead;
            buzz = true;
            refresh(picture);
        }

        void refresh(Bitmap picture) {
            this.picture = picture;
            waiting = true;
            draw();
        }

        void close() {
            boolean wasOpen = open;
            closed = true;
            forget();
            if (wasOpen) {
                finish();
            }
        }

        /** The band takes no pictures now: text card instead, and no new try for a while. */
        private void silent(String reason, int quiet) {
            if (closed) {
                return;
            }
            Journal.add("drawing not shown: " + reason);
            quietUntil = SystemClock.elapsedRealtime() + quiet;
            Runnable text = instead;
            close();
            text.run();
        }

        private void forget() {
            open = false;
            MAIN.removeCallbacks(noAnswer);
            MAIN.removeCallbacks(next);
            if (screen == this) {
                screen = null;
                closedAt = SystemClock.elapsedRealtime();
            }
        }

        private void draw() {
            MAIN.removeCallbacks(next);
            if (!open || sending || !waiting) {
                return;
            }
            long early = sentAt + GAP_MS - SystemClock.elapsedRealtime();
            if (early > 0) {
                MAIN.postDelayed(next, early);
                return;
            }
            sending = true;
            waiting = false;
            sentAt = SystemClock.elapsedRealtime();
            MAIN.postDelayed(noAnswer, ANSWER_MS);
            try {
                setBackgroundImage(picture);
                update("picture");
                if (buzz) {
                    vibrate(VIBRATION_TYPE_SHORT);
                    buzz = false;
                }
            } catch (IllegalStateException e) {
                // The band or Gear Fit Manager closed it a moment ago.
                silent("closed", 0);
                return;
            }
            Journal.add("drawing sent");
            Journal.picture(picture);
            if (capture) {
                capture = false;
                MAIN.postDelayed(this::copy, 1500);
            }
        }

        private void copy() {
            if (!open) {
                return;
            }
            try {
                requestCapture((d, b) -> save(getContext(), b, "band.png"));
            } catch (IllegalStateException e) {
                Journal.add("closed before the copy");
            }
        }
    }

    // --- the picture

    /** icon is Google Maps' own arrow, or null to use ours. */
    static Bitmap picture(boolean tall, String direction, String distance, String street, Bitmap icon) {
        return tall ? tall(direction, distance, street, icon) : wide(direction, distance, street, icon);
    }

    private static Bitmap wide(String direction, String distance, String street, Bitmap icon) {
        Bitmap bitmap = Bitmap.createBitmap(HEIGHT, WIDTH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.BLACK);
        arrow(canvas, direction, icon, new RectF(10, 14, 110, 114));
        float left = 122, room = RIGHT - 4 - left, middle = left + room / 2, y = 0;
        boolean far = distance.isEmpty() || Turn.metres(distance) == 0;
        if (!far) {
            Paint big = paint(Color.WHITE, true);
            big.setTextSize(46);
            canvas.drawText(distance, middle, 44, big);
            y = 52;
        }
        Paint small = paint(0xFFFFD27A, false);
        float size = far ? 40 : 34;
        List<String> lines;
        do {
            small.setTextSize(size--);
            lines = wrap(Turn.road(street), small, room);
        } while (size > 18 && (lines.size() * small.getTextSize() * 1.15f > WIDTH - 4 - y
                || widest(lines, small) > room));
        float line = small.getTextSize() * 1.15f;
        y += (WIDTH - 4 - y - lines.size() * line) / 2 + small.getTextSize() * 0.95f;
        for (String text : lines) {
            canvas.drawText(text, middle, y, small);
            y += line;
        }
        return bitmap;
    }

    private static Bitmap tall(String direction, String distance, String street, Bitmap icon) {
        Bitmap bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(Color.BLACK);
        arrow(canvas, direction, icon, new RectF(16, 12, WIDTH - 16, 104));


        float room = WIDTH - 12, y = 114;
        if (!distance.isEmpty() && Turn.metres(distance) != 0) {
            Paint big = paint(Color.WHITE, true);
            big.setTextSize(40);
            big.setTextSize(Math.min(40, 40 * room / big.measureText(distance)));
            y += 34;
            canvas.drawText(distance, WIDTH / 2f, y, big);
            y += 14;
        }
        String road = Turn.road(street);
        Paint small = paint(0xFFFFD27A, false);
        float size = 30;
        List<String> lines;
        do {
            small.setTextSize(size);
            lines = wrap(road, small, room);
            size -= 1;
        } while (size > 18 && (y + lines.size() * small.getTextSize() * 1.15f > BOTTOM - 6
                || widest(lines, small) > room));
        for (String line : lines) {
            y += small.getTextSize() * 1.15f;
            if (y > BOTTOM) {
                break;
            }
            canvas.drawText(line, WIDTH / 2f, y, small);
        }
        return bitmap;
    }

    /** Google Maps' arrow in our colours, or ours when there is none. */
    static void arrow(Canvas canvas, String direction, Bitmap icon, RectF box) {
        Arrow arrow = new Arrow(direction);
        Rect ink = icon == null ? null : bounds(icon);
        if (ink == null) {
            Rect r = new Rect();
            box.round(r);
            arrow.setBounds(r);
            arrow.draw(canvas);
            return;
        }
        float scale = Math.min(box.width() / ink.width(), box.height() / ink.height());
        float w = ink.width() * scale / 2, h = ink.height() * scale / 2;
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        // One colour; the side streets Maps draws half transparent come out darker.
        p.setColorFilter(new PorterDuffColorFilter(arrow.color(), PorterDuff.Mode.SRC_IN));
        canvas.drawBitmap(icon, ink, new RectF(box.centerX() - w, box.centerY() - h,
                box.centerX() + w, box.centerY() + h), p);
    }

    /** The drawn part, or null when the icon is empty or has a filled background. */
    private static Rect bounds(Bitmap icon) {
        int w = icon.getWidth(), h = icon.getHeight();
        int[] px = new int[w * h];
        icon.getPixels(px, 0, w, 0, 0, w, h);
        if (px[0] >>> 24 > 40) {
            return null;
        }
        Rect r = new Rect(w, h, 0, 0);
        for (int i = 0; i < px.length; i++) {
            if (px[i] >>> 24 > 40) {
                r.left = Math.min(r.left, i % w);
                r.right = Math.max(r.right, i % w + 1);
                r.top = Math.min(r.top, i / w);
                r.bottom = Math.max(r.bottom, i / w + 1);
            }
        }
        return r.width() < w / 8 || r.height() < h / 4 ? null : r;
    }

    static List<String> wrap(String text, Paint p, float room) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && p.measureText(longer) > room) {
                lines.add(line);
                longer = word;
            }
            line = longer;
        }
        lines.add(line);
        return lines;
    }

    static float widest(List<String> lines, Paint p) {
        float w = 0;
        for (String line : lines) {
            w = Math.max(w, p.measureText(line));
        }
        return w;
    }

    static Paint paint(int color, boolean bold) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(bold ? Typeface.DEFAULT_BOLD
                : Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return p;
    }
}
