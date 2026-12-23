package app.maimonav;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;

/** The devices a rider may wear. One is open in the app; cards go to it, to all, or to a list. */
enum Watch {
    MAIMO("Maimo Watch R", "app.maimonav", "70mai"),
    /** Its first screen shows only the title, so its cards put the street there. */
    GEAR_FIT("Samsung Galaxy Gear Fit (SM-R350)", "app.gearnav2", "Gear Fit"),
    /** Only text cards, through Huawei Health, posted by this app itself. */
    HUAWEI_BAND_9("Huawei Band 9", null, "HUAWEI Band 9");

    private static final String PREFS = "band_navi";
    /** Setting: the Band 9 gets a big arrow made of blocks instead of the sentence. */
    static final String HUAWEI_DRAW = "huawei_draw";
    /** Setting: a strip map where the way is known. Only counts together with HUAWEI_DRAW. */
    static final String HUAWEI_MAP = "huawei_map";
    private static final String KEY = "watch";
    private static final String MODE = "send_mode";
    private static final String LIST = "send_list";
    static final int ONE = 0;
    static final int ALL = 1;
    static final int SOME = 2;

    final String label;
    /** Prefix of the arrow packages switched on in this device's own phone app; null: no such packages. */
    final String packages;

    /** Start of the name it pairs under, e.g. "70mai 1234", "Gear Fit (1234)". */
    private final String bluetoothName;

    Watch(String label, String packages, String bluetoothName) {
        this.label = label;
        this.packages = packages;
        this.bluetoothName = bluetoothName;
    }

    static boolean huaweiDrawn(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(HUAWEI_DRAW, false);
    }

    static boolean huaweiMap(Context c) {
        return huaweiDrawn(c)
                && c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(HUAWEI_MAP, false);
    }

    /**
     * Connection and Bluetooth identity. The factory serial number is not readable by other apps:
     * Maimo Fit and Gear Fit Manager keep it to themselves.
     */
    String status() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null || !adapter.isEnabled()) {
            return "Bluetooth \u0111ang t\u1EAFt";
        }
        BluetoothDevice found = null;
        for (BluetoothDevice b : adapter.getBondedDevices()) {
            String name = b.getName();
            if (name != null && name.startsWith(bluetoothName)
                    && (found == null || isConnected(b))) {
                found = b;
            }
        }
        if (found == null) {
            return "Ch\u01B0a gh\u00E9p \u0111\u00F4i v\u1EDBi \u0111i\u1EC7n tho\u1EA1i";
        }
        return (isConnected(found) ? "\u0110\u00E3 k\u1EBFt n\u1ED1i" : "Ch\u01B0a k\u1EBFt n\u1ED1i") + " \u00B7 " + found.getName()
                + "\nM\u00E3 Bluetooth: " + found.getAddress();
    }

    /** Hidden in the SDK but callable on Android 9; says "not connected" where it is blocked. */
    private static boolean isConnected(BluetoothDevice b) {
        try {
            return (Boolean) BluetoothDevice.class.getMethod("isConnected").invoke(b);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static int mode(Context c) {
        return prefs(c).getInt(MODE, ONE);
    }

    static void setMode(Context c, int mode) {
        prefs(c).edit().putInt(MODE, mode).apply();
    }

    /** Where cards go now; never empty. */
    static Set<Watch> receivers(Context c) {
        int mode = mode(c);
        if (mode == ALL) {
            return EnumSet.allOf(Watch.class);
        }
        Set<Watch> set = EnumSet.noneOf(Watch.class);
        if (mode == SOME) {
            Set<String> names = prefs(c).getStringSet(LIST, new HashSet<>());
            for (Watch w : values()) {
                if (names.contains(w.name())) {
                    set.add(w);
                }
            }
        }
        if (set.isEmpty()) {
            set.add(chosen(c));
        }
        return set;
    }

    /** Puts this device on the list or takes it off; the last one stays. */
    void toggle(Context c) {
        Set<Watch> set = receivers(c);
        if (!set.remove(this)) {
            set.add(this);
        }
        if (set.isEmpty()) {
            return;
        }
        Set<String> names = new HashSet<>();
        for (Watch w : set) {
            names.add(w.name());
        }
        prefs(c).edit().putStringSet(LIST, names).apply();
    }

    /** The one open in the app. */
    static Watch chosen(Context c) {
        String name = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
        for (Watch w : values()) {
            if (w.name().equals(name)) {
                return w;
            }
        }
        return MAIMO;
    }

    void choose(Context c) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, name()).apply();
    }
}