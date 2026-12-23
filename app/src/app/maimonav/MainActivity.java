package app.maimonav;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.provider.Settings;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Set;
import java.util.function.IntConsumer;

/** Chooses the device, shows how a card will look on it, and sends sample cards. */
public class MainActivity extends Activity {
    private static final int REFRESH_MS = 3000;
    /** Setting: the Gear Fit is worn with its screen upright. */
    static final String TALL = "gear_tall";

    private LinearLayout page;
    private TextView connection;
    private PopupWindow menu;
    private Sample sample = Sample.RIGHT;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Journal.open(this);
        getWindow().setStatusBarColor(Ui.GROUND);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        page = Ui.column(this);
        int side = Ui.dp(this, 20);
        page.setPadding(side, side, side, side);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.GROUND);
        scroll.setFillViewport(true);
        scroll.addView(page);
        setContentView(scroll);
        if (state == null) {
            test(getIntent());
            run(getIntent().getStringExtra("test"));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        build();
        page.postDelayed(refresh, REFRESH_MS);
    }

    @Override
    protected void onPause() {
        super.onPause();
        page.removeCallbacks(refresh);
        closeMenu();
    }

    /** Keeps the connection line current while the screen is open. */
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            showConnection(connection, Watch.chosen(MainActivity.this).status().split("\n")[0]);
            page.postDelayed(this, REFRESH_MS);
        }
    };

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        test(intent);
        run(intent.getStringExtra("test"));
    }

    /** Over USB: "capture" copies the band's screen, "at" is a pretended "lat,lon,bearing". */
    private void test(Intent intent) {
        Drawing.capture = intent.getBooleanExtra("capture", false);
        String at = intent.getStringExtra("at");
        if (at != null) {
            String[] n = at.split(",");
            MapService.pretend(Integer.parseInt(n[0]), Integer.parseInt(n[1]), Double.parseDouble(n[2]));
        }
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] names, int[] results) {
        super.onRequestPermissionsResult(request, names, results);
        Cards.resend(this);
        build();
    }

    private void askPosition() {
        requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION}, 1);
    }

    /** Builds the whole page for the chosen device. */
    private void build() {
        page.removeAllViews();
        boolean gear = Watch.chosen(this) == Watch.GEAR_FIT;
        page.addView(header());
        page.addView(chooser(), Ui.below(this, Ui.size(this, -1, -2), 18));
        page.addView(receivers(), Ui.below(this, Ui.size(this, -1, -2), 14));
        page.addView(gear ? gearPreview() : textPreview(), Ui.below(this, Ui.size(this, -1, -2), 18));
        page.addView(Ui.text(this, "Gửi thử lên thiết bị", 16, Ui.INK, true),
                Ui.below(this, Ui.size(this, -1, -2), 18));
        page.addView(gear ? iconButtons() : wordButtons(), Ui.below(this, Ui.size(this, -1, -2), 10));
        View gap = new View(this);
        page.addView(gap, new LinearLayout.LayoutParams(-1, 0, 1));
        page.addView(settings(gear), Ui.below(this, Ui.size(this, -1, -2), 18));
    }

    private boolean canReadMaps() {
        return getSystemService(NotificationManager.class)
                .isNotificationListenerAccessGranted(new ComponentName(this, MapsListener.class));
    }

    private View header() {
        LinearLayout row = Ui.row(this);
        row.addView(Ui.text(this, "Band_Navi", 26, Ui.INK, true), Ui.share(this, -2));
        boolean ok = canReadMaps();
        View dot = new View(this);
        dot.setBackground(Ui.box(this, ok ? Ui.GREEN : Ui.RED, 4));
        row.addView(dot, Ui.size(this, 8, 8));
        TextView t = Ui.text(this, ok ? "Đã nối Google Maps" : "Chưa nối Google Maps",
                13, ok ? Ui.SOFT : Ui.RED, true);
        t.setPadding(Ui.dp(this, 7), 0, 0, 0);
        row.addView(t);
        return row;
    }

    // --- device chooser

    private View chooser() {
        Watch now = Watch.chosen(this);
        LinearLayout row = Ui.row(this);
        int pad = Ui.dp(this, 14);
        row.setPadding(pad, pad, pad, pad);
        row.addView(Preview.device(this, now), Ui.size(this, 40, 44));
        LinearLayout words = Ui.column(this);
        words.setPadding(pad, 0, pad / 2, 0);
        words.addView(Ui.text(this, now.label, 16, Ui.INK, true));
        connection = Ui.text(this, "", 13, Ui.GREEN, true);
        showConnection(connection, now.status().split("\n")[0]);
        words.addView(connection);
        row.addView(words, Ui.share(this, -2));
        row.addView(Ui.text(this, "\u25BE", 22, Ui.BLUE, true));
        row.setContentDescription("Chọn thiết bị, đang chọn " + now.label);
        Ui.button(row, Ui.outlined(this, 0xFFFFFFFF, 16, 2), () -> openMenu(row));
        return row;
    }

    private View receivers() {
        LinearLayout box = Ui.column(this);
        int mode = Watch.mode(this);
        box.addView(Ui.text(this, "Gửi chỉ đường tới", 13, Ui.SOFT, true));
        box.addView(choice(new String[] {"Thiết bị này", "Tất cả", "Tự chọn"}, mode,
                i -> Watch.setMode(this, i)), Ui.below(this, Ui.size(this, -1, -2), 6));
        if (mode != Watch.SOME) {
            return box;
        }
        LinearLayout list = Ui.column(this);
        list.setBackground(Ui.box(this, 0xFFFFFFFF, 14));
        Set<Watch> on = Watch.receivers(this);
        for (Watch w : Watch.values()) {
            CheckBox tick = new CheckBox(this);
            tick.setText(w.label);
            tick.setTextSize(15);
            tick.setTextColor(Ui.INK);
            tick.setButtonTintList(ColorStateList.valueOf(Ui.BLUE));
            tick.setPadding(Ui.dp(this, 8), 0, 0, 0);
            tick.setChecked(on.contains(w));
            tick.setOnClickListener(v -> {
                w.toggle(this);
                Cards.resend(this);
                build();
            });
            LinearLayout.LayoutParams p = Ui.size(this, -1, 48);
            p.leftMargin = Ui.dp(this, 10);
            list.addView(tick, p);
        }
        box.addView(list, Ui.below(this, Ui.size(this, -1, -2), 8));
        return box;
    }

    private void showConnection(TextView t, String status) {
        t.setText(status);
        t.setTextColor(status.startsWith("Đã kết nối") ? Ui.GREEN : Ui.RED);
    }

    private void openMenu(View under) {
        LinearLayout list = Ui.column(this);
        int pad = Ui.dp(this, 8);
        list.setPadding(pad, pad, pad, pad);
        list.setBackground(Ui.box(this, 0xFFFFFFFF, 16));
        Watch now = Watch.chosen(this);
        for (Watch w : Watch.values()) {
            LinearLayout item = Ui.row(this);
            item.setPadding(pad * 3 / 2, pad * 3 / 2, pad * 3 / 2, pad * 3 / 2);
            LinearLayout words = Ui.column(this);
            words.addView(Ui.text(this, w.label, 15, Ui.INK, true));
            String[] status = w.status().split("\n");
            TextView first = Ui.text(this, "", 13, Ui.GREEN, true);
            showConnection(first, status[0]);
            words.addView(first);
            if (status.length > 1) {
                words.addView(Ui.text(this, status[1], 12, Ui.SOFT, false));
            }
            item.addView(words, Ui.share(this, -2));
            if (w == now) {
                item.addView(Ui.text(this, "\u2713", 20, Ui.BLUE, true));
            }
            Ui.button(item, Ui.box(this, w == now ? Ui.BLUE_TINT : 0xFFFFFFFF, 10), () -> {
                closeMenu();
                Cards.switchTo(this, w);
                build();
            });
            list.addView(item, Ui.size(this, -1, -2));
        }
        menu = new PopupWindow(list, under.getWidth(), LinearLayout.LayoutParams.WRAP_CONTENT, true);
        menu.setElevation(Ui.dp(this, 12));
        menu.showAsDropDown(under, 0, pad);
    }

    private void closeMenu() {
        if (menu != null) {
            menu.dismiss();
            menu = null;
        }
    }

    // --- preview

    private SharedPreferences prefs() {
        return getSharedPreferences("band_navi", MODE_PRIVATE);
    }

    private View gearPreview() {
        boolean tall = prefs().getBoolean(TALL, false);
        boolean draw = prefs().getBoolean(Drawing.DRAW, false);
        boolean map = draw && prefs().getBoolean(MapPicture.MAP, false);
        View picture = draw ? Preview.gearDrawn(this, sample, tall, map)
                : tall ? Preview.gearTall(this, sample) : Preview.gearWide(this, sample);
        LinearLayout options = Ui.column(this);
        options.addView(Ui.text(this, "Hướng màn hình Gear Fit", 13, Ui.SOFT, true));
        options.addView(turnSwitch(tall), Ui.below(this, Ui.size(this, -1, -2), 6));
        options.addView(Ui.text(this, "Kiểu hiển thị", 13, Ui.SOFT, true),
                Ui.below(this, Ui.size(this, -1, -2), 14));
        options.addView(choice(new String[] {"Chữ", "Vẽ hình", "Bản đồ"}, map ? 2 : draw ? 1 : 0, i -> {
            prefs().edit().putBoolean(Drawing.DRAW, i > 0).putBoolean(MapPicture.MAP, i == 2).apply();
            if (i == 2 && !MapService.allowed(this)) {
                askPosition();
            }
        }), Ui.below(this, Ui.size(this, -1, -2), 6));
        LinearLayout box = tall ? Ui.row(this) : Ui.column(this);
        box.addView(picture);
        if (tall) {
            options.setPadding(Ui.dp(this, 20), 0, 0, 0);
            box.addView(options, Ui.share(this, -2));
        } else {
            box.addView(options, Ui.below(this, Ui.size(this, -1, -2), 14));
        }
        return box;
    }

    private View turnSwitch(boolean tall) {
        return choice(new String[] {"Ngang", "Dọc"}, tall ? 1 : 0,
                i -> prefs().edit().putBoolean(TALL, i == 1).apply());
    }

    /** One switch with a part for each name. */
    private View choice(String[] names, int value, IntConsumer save) {
        LinearLayout track = Ui.row(this);
        int pad = Ui.dp(this, 4);
        track.setPadding(pad, pad, pad, pad);
        track.setBackground(Ui.box(this, Ui.TRACK, 14));
        for (int i = 0; i < names.length; i++) {
            int side = i;
            TextView t = Ui.text(this, names[i], names.length > 2 ? 13 : 14, Ui.INK, true);
            t.setSingleLine();
            t.setGravity(Gravity.CENTER);
            t.setSelected(side == value);
            int star = names[i].indexOf('★');
            if (star >= 0) {
                SpannableString s = new SpannableString(names[i]);
                s.setSpan(new ForegroundColorSpan(0xFFF2A900), star, star + 1, 0);
                t.setText(s);
            }
            Ui.button(t, Ui.box(this, side == value ? 0xFFFFFFFF : Ui.TRACK, 10), () -> {
                if (side != value) {
                    save.accept(side);
                    Cards.resend(this);
                    build();
                }
            });
            track.addView(t, Ui.share(this, 44));
        }
        return track;
    }

    private View textPreview() {
        boolean huawei = Watch.chosen(this) == Watch.HUAWEI_BAND_9;
        LinearLayout box = Ui.row(this);
        boolean drawn = Watch.huaweiDrawn(this), map = Watch.huaweiMap(this);
        box.addView(huawei ? Preview.huawei(this, sample, drawn, map) : Preview.maimo(this, sample));
        if (huawei) {
            LinearLayout options = Ui.column(this);
            options.setPadding(Ui.dp(this, 18), 0, 0, 0);
            options.addView(Ui.text(this, "Kiểu hiển thị", 13, Ui.SOFT, true));
            options.addView(choice(new String[] {"Chữ", "Vẽ hình ★", "Bản đồ ★"}, map ? 2 : drawn ? 1 : 0, i -> {
                        prefs().edit().putBoolean(Watch.HUAWEI_DRAW, i > 0)
                                .putBoolean(Watch.HUAWEI_MAP, i == 2).apply();
                        if (i == 2 && !MapService.allowed(this)) {
                            askPosition();
                        }
                    }),
                    Ui.below(this, Ui.size(this, -1, -2), 6));
            options.addView(Ui.text(this, map ? "★ Bản thử nghiệm. Sơ đồ ngã rẽ: nét dày là đường đi, nét mỏng là các đường ngang. Chưa rõ đường thì hiện mũi tên to."
                    : drawn ? "★ Bản thử nghiệm. Đường thẳng và mũi tên chỉ hướng, hiện đủ khi thẻ vừa tới."
                    : "Band 9 sẽ hiện như thế này.", 14, Ui.SOFT, false),
                    Ui.below(this, Ui.size(this, -1, -2), 12));
            box.addView(options, Ui.share(this, -2));
            return box;
        }
        TextView note = Ui.text(this, "Maimo sẽ hiện như thế này. Đồng hồ này chỉ nhận chữ.",
                14, Ui.SOFT, false);
        note.setPadding(Ui.dp(this, 18), 0, 0, 0);
        box.addView(note, Ui.share(this, -2));
        return box;
    }

    // --- sample cards

    private View iconButtons() {
        LinearLayout row = new LinearLayout(this);
        for (Sample s : Sample.values()) {
            LinearLayout cell = Ui.column(this);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout tile = Ui.column(this);
            tile.setGravity(Gravity.CENTER);
            tile.setBackground(s == sample
                    ? Ui.outlined(this, 0xFF000000, 14, 3) : Ui.box(this, 0xFF000000, 14));
            tile.addView(Ui.arrow(this, s.id), Ui.size(this, 36, 36));
            cell.addView(tile, Ui.size(this, -1, 64));
            TextView label = Ui.text(this, s.label, 12, Ui.INK, true);
            label.setGravity(Gravity.CENTER);
            cell.addView(label, Ui.below(this, Ui.size(this, -1, -2), 6));
            cell.setContentDescription("Gửi thử " + s.label);
            Ui.button(cell, Ui.box(this, Ui.GROUND, 14), () -> run(s.id));
            LinearLayout.LayoutParams p = Ui.share(this, -2);
            p.leftMargin = s.ordinal() == 0 ? 0 : Ui.dp(this, 8);
            row.addView(cell, p);
        }
        return row;
    }

    private View wordButtons() {
        LinearLayout grid = Ui.column(this);
        Sample[] all = Sample.values();
        for (int i = 0; i < all.length; i += 2) {
            LinearLayout row = Ui.row(this);
            for (int k = i; k < i + 2; k++) {
                LinearLayout.LayoutParams p = Ui.share(this, 48);
                p.leftMargin = k == i ? 0 : Ui.dp(this, 8);
                if (k >= all.length) {
                    row.addView(new View(this), p);
                    continue;
                }
                Sample s = all[k];
                TextView t = Ui.text(this, s.label, 15, Ui.INK, true);
                t.setGravity(Gravity.CENTER);
                Ui.button(t, s == sample ? Ui.outlined(this, 0xFFFFFFFF, 12, 2)
                        : Ui.box(this, 0xFFFFFFFF, 12), () -> run(s.id));
                row.addView(t, p);
            }
            grid.addView(row, Ui.below(this, Ui.size(this, -1, -2), i == 0 ? 0 : 8));
        }
        return grid;
    }

    /** "card" (direction not recognised) has no button; it is for testing over adb. */
    private void run(String test) {
        if (test == null) {
            return;
        }
        if (test.equals("close")) {
            Drawing.clear();
            return;
        }
        if (test.equals("blocks")) {
            // Big arrows for the Huawei band. The right turn needs no blanks; for the left turn rows 3
            // to 5 try three kinds, a space being about a quarter of a block. Then more shapes.
            String b = "\u2588";
            Poster.post(this, "150 m", b + b + b + "\u25B61\n" + b + "\n" + b + "\n"
                    + "\u25C0" + b + b + b + "2\n"
                    + "            " + b + "3\n"
                    + "\u00A0\u00A0\u00A0\u00A0\u00A0\u00A0\u00A0\u00A0\u00A0\u00A0\u00A0\u00A0" + b + "4\n"
                    + "\u2591\u2591\u2591" + b + "5\n"
                    + "\u2580\u2584\u258C\u2590" + "6\n"
                    + "\u25E2\u25E3\u25E4\u25E5" + "7\n"
                    + "\u25BC\u250F\u2501\u2513\u2503" + "8");
            return;
        }
        if (test.equals("glyphs")) {
            // Which arrows can the Huawei band draw? Letters tell them apart in a photo.
            Poster.post(this, "A\u2B05 B\u27A1 C\u2B06 D\u21A9",
                    "E\u2190 F\u2192 G\u2191 H\u21B6 I\u25C0 K\u25B6 L\u25B2 M\u21B0 N\u21B1 O\u2934 P\uD83D\uDCCD Q\uD83D\uDD19 R\u2588\u2588");
            return;
        }
        if (test.equals("near")) {
            Cards.sample(this, Turn.APPROACH, "200 m", "12 Lê Lợi");
            return;
        }
        if (test.equals("card")) {
            Cards.send(this, Turn.UNKNOWN, "300 m", "Võ Văn Kiệt", "");
            return;
        }
        Sample s = Sample.of(test);
        if (s != null) {
            sample = s;
            Cards.sample(this, s.id, s.distance, s.street);
            build();
        }
    }

    // --- settings

    private View settings(boolean gear) {
        LinearLayout box = Ui.column(this);
        box.setBackground(Ui.box(this, 0xFFFFFFFF, 16));
        int pad = Ui.dp(this, 16);
        box.setPadding(pad, 0, pad, 0);
        addSetting(box, "Quyền đọc thông báo", canReadMaps() ? "Đã bật · Mở cài đặt" : "Bật trong cài đặt",
                () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        addLine(box);
        addSetting(box, "Nhật ký chuyến đi", "Xem", this::showJournal);
        if (gear && MapPicture.chosen(this)) {
            addLine(box);
            boolean allowed = MapService.allowed(this);
            addSetting(box, "Vị trí cho bản đồ", allowed ? "Đã cho phép" : "Cho phép", () -> {
                if (!allowed) {
                    askPosition();
                }
            });
            addLine(box);
            TextView from = Ui.text(this, "Bản đồ có Sài Gòn và Bà Rịa. Vị trí chỉ dùng trên máy này. "
                    + "Dữ liệu © những người đóng góp OpenStreetMap.", 13, Ui.SOFT, false);
            from.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
            box.addView(from);
        }
        if (Watch.chosen(this) == Watch.HUAWEI_BAND_9) {
            addLine(box);
            TextView tip = Ui.text(this, "Trong Huawei Health, mở Band 9 › Thông báo, bật thông báo "
                    + "rồi bật app “Band_Navi”.\n\n"
                    + "Trên Band 9, vào Cài đặt › Thông báo: bật mục sáng màn hình khi có tin nhắn, "
                    + "và bỏ chọn mục chỉ sáng khi đeo trên tay.", 13, Ui.SOFT, false);
            tip.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
            box.addView(tip);
        }
        if (gear) {
            addLine(box);
            boolean shown = getPackageManager()
                    .getLaunchIntentForPackage(Watch.GEAR_FIT.packages + ".left") != null;
            addSetting(box, "App mũi tên phụ", shown ? "Đang hiện · Ẩn" : "Đang ẩn · Hiện", () -> {
                Cards.showIcons(this, !shown);
                // The helper apps switch their own icons, which takes a moment.
                page.postDelayed(this::build, 700);
            });
            addLine(box);
            TextView tip = Ui.text(this, "Trong Gear Fit Manager, giữ tắt “Giữ màn hình tắt” và "
                    + "“Giới hạn thông báo” để Gear Fit tự sáng khi tới chỗ rẽ.", 13, Ui.SOFT, false);
            tip.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
            box.addView(tip);
        }
        return box;
    }

    private void showJournal() {
        String text = Journal.tail();
        TextView t = Ui.text(this, text.isEmpty() ? "Chưa có gì." : text, 11, Ui.INK, false);
        t.setTypeface(android.graphics.Typeface.MONOSPACE);
        t.setTextIsSelectable(true);
        int pad = Ui.dp(this, 16);
        t.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(t);
        new AlertDialog.Builder(this).setTitle("Nhật ký chuyến đi").setView(scroll)
                .setPositiveButton("Đóng", null)
                .setNegativeButton("Xóa hết", (d, w) -> askErase()).show();
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void askErase() {
        new AlertDialog.Builder(this)
                .setMessage("Xóa toàn bộ nhật ký và hình đã lưu? Không lấy lại được.")
                .setPositiveButton("Xóa", (d, w) -> Journal.erase())
                .setNegativeButton("Giữ lại", null).show();
    }

    private void addSetting(LinearLayout box, String name, String action, Runnable run) {
        LinearLayout row = Ui.row(this);
        row.addView(Ui.text(this, name, 15, Ui.INK, false), Ui.share(this, -2));
        row.addView(Ui.text(this, action, 14, Ui.BLUE, true));
        Ui.button(row, Ui.box(this, 0xFFFFFFFF, 0), run);
        box.addView(row, Ui.size(this, -1, 58));
    }

    private void addLine(LinearLayout box) {
        View line = new View(this);
        line.setBackgroundColor(Ui.LINE);
        box.addView(line, Ui.size(this, -1, 1));
    }
}
