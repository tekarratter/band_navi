package app.maimonav;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/**
 * Launcher entry of an arrow package. Maimo Fit lists only launcher apps, and it sends an app's
 * icon to the watch only when that app is switched on in the list.
 */
public class ArrowActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView info = new TextView(this);
        info.setPadding(48, 48, 48, 48);
        info.setText("App ph\u1EE5 c\u1EE7a Band_Navi: gi\u1EEF h\u00ECnh m\u0169i t\u00EAn cho \u0111\u1ED3ng h\u1ED3.\n\n"
                + "B\u1EADt app n\u00E0y trong ph\u1EA7n th\u00F4ng b\u00E1o c\u1EE7a Maimo Fit (ho\u1EB7c Gear Fit Manager "
                + "n\u1EBFu t\u00EAn b\u1EAFt \u0111\u1EA7u b\u1EB1ng Gear).");
        setContentView(info);
    }
}
