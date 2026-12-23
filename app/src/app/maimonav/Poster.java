package app.maimonav;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;

/**
 * Posts the notifications Maimo Fit or Gear Fit Manager mirrors to the watch.
 *
 * Maimo Fit drops ongoing notifications and ones with a progress bar, needs both a title and a
 * text, and shows the icon of the posting package. So every arrow lives in its own tiny package
 * (app.maimonav.left, ...) and the main app asks that package to post.
 */
final class Poster {
    static final String PERMISSION = "app.maimonav.permission.POST";
    static final String TITLE = "title";
    static final String TEXT = "text";
    static final String CANCEL = "cancel";
    static final String ICON = "icon";

    private static final String CHANNEL = "nav";
    private static final int ID = 1;

    private Poster() {}

    /** Asks the arrow package ("left", "right", "straight", "uturn", "card") of one watch to post. */
    static void postVia(Context c, String watch, String arrow, String title, String text) {
        c.sendBroadcast(intentFor(watch, arrow).putExtra(TITLE, title).putExtra(TEXT, text));
    }

    static void cancelVia(Context c, String watch, String arrow) {
        c.sendBroadcast(intentFor(watch, arrow).putExtra(CANCEL, true));
    }

    /** Shows or hides the launcher icon of an arrow package. */
    static void showIcon(Context c, String watch, String arrow, boolean show) {
        c.sendBroadcast(intentFor(watch, arrow).putExtra(ICON, show));
    }

    private static Intent intentFor(String watch, String arrow) {
        return new Intent()
                .setClassName(watch + "." + arrow, "app.maimonav.PostReceiver")
                // Freshly installed packages without an activity stay "stopped" otherwise.
                .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES | Intent.FLAG_RECEIVER_FOREGROUND);
    }

    /** Posts from the calling package. */
    static void post(Context c, String title, String text) {
        post(c, title, text, false);
    }

    /** notMaimo: with an empty progress bar, which makes Maimo Fit leave the card alone. */
    static void post(Context c, String title, String text, boolean notMaimo) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        // LOW: silent on the phone; the watch does its own vibration.
        nm.createNotificationChannel(
                new NotificationChannel(CHANNEL, "Chỉ đường", NotificationManager.IMPORTANCE_LOW));
        nm.notify(ID, new Notification.Builder(c, CHANNEL)
                .setSmallIcon(c.getApplicationInfo().icon)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setProgress(notMaimo ? 100 : 0, 0, false)
                .build());
    }

    static void cancel(Context c) {
        c.getSystemService(NotificationManager.class).cancel(ID);
    }
}
