package app.maimonav;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

/** Runs inside each arrow package; only apps signed with our key may call it. */
public class PostReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (i.hasExtra(Poster.ICON)) {
            c.getPackageManager().setComponentEnabledSetting(
                    new ComponentName(c, ArrowActivity.class),
                    i.getBooleanExtra(Poster.ICON, true)
                            ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                            : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
            return;
        }
        if (i.getBooleanExtra(Poster.CANCEL, false)) {
            Poster.cancel(c);
            return;
        }
        String title = i.getStringExtra(Poster.TITLE);
        String text = i.getStringExtra(Poster.TEXT);
        if (title != null && text != null) {
            Poster.post(c, title, text);
        }
    }
}
