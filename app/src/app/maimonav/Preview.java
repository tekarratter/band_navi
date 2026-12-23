package app.maimonav;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Pictures of the card on each device, with the very words Cards sends. */
final class Preview {
    private static final String CLOCK = "10:42";

    private Preview() {}

    /** Keeps "1,2 km" on one line. */
    private static String unbroken(String s) {
        return s.replaceAll("(\\d) (k?m)\\b", "$1\u00A0$2");
    }

    /** As photographed on the band: arrow and count, title, clock, and the back button at the right. */
    static View gearWide(Context c, Sample s) {
        LinearLayout screen = Ui.row(c);
        screen.setBackground(Ui.box(c, 0xFF000000, 18));
        LinearLayout middle = Ui.column(c);
        middle.setGravity(Gravity.CENTER);
        LinearLayout top = Ui.row(c);
        top.addView(Ui.arrow(c, s.id), Ui.size(c, 28, 28));
        TextView count = Ui.text(c, "1", 20, Ui.AMBER, false);
        count.setPadding(Ui.dp(c, 6), 0, 0, 0);
        top.addView(count);
        middle.addView(top, Ui.size(c, -2, -2));
        TextView title = Ui.text(c, s.gearTitle(), 21, 0xFFFFFFFF, false);
        title.setGravity(Gravity.CENTER);
        middle.addView(title);
        middle.addView(Ui.text(c, CLOCK, 14, Ui.AMBER, false), Ui.size(c, -2, -2));
        screen.addView(middle, Ui.share(c, -1));
        View line = new View(c);
        line.setBackgroundColor(0xFF6B7681);
        screen.addView(line, Ui.size(c, 1, 74));
        TextView back = Ui.text(c, "\u21A9\uFE0E", 22, 0xFFFFFFFF, false);
        back.setGravity(Gravity.CENTER);
        screen.addView(back, Ui.size(c, 58, -1));
        screen.setLayoutParams(Ui.size(c, -1, 104));
        return screen;
    }

    /** As photographed on the band worn upright. */
    static View gearTall(Context c, Sample s) {
        LinearLayout screen = Ui.column(c);
        screen.setBackground(Ui.box(c, 0xFF000000, 16));
        screen.setGravity(Gravity.CENTER_HORIZONTAL);
        screen.setPadding(Ui.dp(c, 6), Ui.dp(c, 14), Ui.dp(c, 6), Ui.dp(c, 10));
        LinearLayout top = Ui.row(c);
        top.addView(Ui.arrow(c, s.id), Ui.size(c, 18, 20));
        TextView count = Ui.text(c, "1", 17, Ui.AMBER, false);
        count.setPadding(Ui.dp(c, 5), 0, 0, 0);
        top.addView(count);
        screen.addView(top, Ui.size(c, -2, -2));
        TextView title = Ui.text(c, unbroken(s.gearTallTitle()), 16, 0xFFFFFFFF, false);
        title.setGravity(Gravity.CENTER);
        screen.addView(title, new LinearLayout.LayoutParams(-1, 0, 1));
        screen.addView(Ui.text(c, CLOCK, 12, Ui.AMBER, false), Ui.size(c, -2, -2));
        screen.addView(Ui.text(c, "\u21A9\uFE0E", 18, 0xFFFFFFFF, false),
                Ui.below(c, Ui.size(c, -2, -2), 8));
        screen.setLayoutParams(Ui.size(c, 78, 232));
        return screen;
    }

    /** The very picture that is sent. */
    private static final Bitmap[] DEMO = new Bitmap[2];

    /** A real corner in Ba Ria. */
    private static Bitmap demo(Context c, boolean tall) {
        int i = tall ? 1 : 0;
        if (DEMO[i] == null) {
            DEMO[i] = MapPicture.draw(c, tall, "right", "140 m", "Cách Mạng Tháng Tám", null,
                    10496563, 107166041, 22);
        }
        return DEMO[i];
    }

    static View gearDrawn(Context c, Sample s, boolean tall, boolean map) {
        ImageView v = new ImageView(c);
        v.setImageBitmap(map ? demo(c, tall)
                : Drawing.picture(tall, s.id, s.distance, s.street, null));
        v.setBackground(Ui.box(c, 0xFF000000, 16));
        int pad = Ui.dp(c, 6);
        v.setPadding(pad, pad, pad, pad);
        v.setAdjustViewBounds(true);
        v.setLayoutParams(tall ? Ui.size(c, 80, 242) : Ui.size(c, -1, -2));
        return v;
    }

    /** As photographed on the band: its own message icon, title, street, age and a delete button. */
    static View huawei(Context c, Sample chosen, boolean drawn, boolean map) {
        // The map is of one real corner, so it needs that corner's words.
        String[] corner = map ? corner(c) : null;
        Sample s = corner != null ? Sample.RIGHT : chosen;
        LinearLayout screen = Ui.column(c);
        screen.setBackground(Ui.box(c, 0xFF000000, 24));
        screen.setGravity(Gravity.CENTER_HORIZONTAL);
        int side = Ui.dp(c, 10);
        screen.setPadding(side, Ui.dp(c, 16), side, side);
        TextView icon = Ui.text(c, "\u2261", 13, 0xFFFFFFFF, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(Ui.box(c, 0xFF1560E8, 11));
        screen.addView(icon, Ui.size(c, 22, 22));
        TextView title = Ui.text(c, unbroken(s.huaweiTitle().replaceAll("([\u25C0\u25B6])", "$1\uFE0E")), 12, 0xFFFFFFFF, false);
        title.setGravity(Gravity.CENTER);
        screen.addView(title, Ui.below(c, Ui.size(c, -1, -2), 6));
        String[] cells = corner != null ? corner : drawn ? Turn.huaweiCells(s.id) : null;
        screen.addView(Ui.text(c, cells != null ? Turn.road(s.street) : s.huaweiText(), 12, 0xFFFFFFFF, false),
                Ui.below(c, Ui.size(c, -1, -2), 8));
        if (cells != null) {
            ImageView arrow = new ImageView(c);
            arrow.setImageBitmap(blocks(cells));
            screen.addView(arrow, Ui.below(c, Ui.size(c, 91, cells.length * 14), 4));
        }
        screen.addView(Ui.text(c, "Vừa xong", 10, 0xFFB8BEC6, false),
                Ui.below(c, Ui.size(c, -2, -2), 6));
        View delete = new View(c);
        delete.setBackground(Ui.box(c, 0xFF3A3A40, 18));
        screen.addView(delete, Ui.below(c, Ui.size(c, 36, 36), 8));
        screen.setLayoutParams(Ui.size(c, 122, 232));
        return screen;
    }

    private static String[] strip;

    /** From Nguyễn Du into Lê Lợi in Ba Ria. */
    private static String[] corner(Context c) {
        if (strip == null) {
            strip = MapPicture.strip(c, Sample.RIGHT.id, Sample.RIGHT.distance, Sample.RIGHT.street,
                    10495380, 107169416, 21);
        }
        return strip;
    }

    /** The cells as the band shows them: 68 wide, 65 high, rows 77 apart. */
    private static Bitmap blocks(String[] cells) {
        Bitmap b = Bitmap.createBitmap(7 * 68, cells.length * 77, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        Paint white = new Paint();
        white.setColor(0xFFFFFFFF);
        for (int y = 0; y < cells.length; y++) {
            for (int x = 0; x < cells[y].length(); x++) {
                int left = x * 68, top = y * 77;
                Path p = new Path();
                switch (cells[y].charAt(x)) {
                    case '#':
                        canvas.drawRect(left, top, left + 68, top + 65, white);
                        break;
                    case '=':
                        canvas.drawRect(left, top + 33, left + 68, top + 65, white);
                        break;
                    case '|':
                        canvas.drawRect(left, top, left + 34, top + 65, white);
                        break;
                    case 'V':
                        p.moveTo(left - 34, top);
                        p.lineTo(left + 102, top);
                        p.lineTo(left + 34, top + 65);
                        break;
                    case '^':
                        p.moveTo(left + 34, top + 6);
                        p.lineTo(left + 64, top + 62);
                        p.lineTo(left + 4, top + 62);
                        break;
                    case '<':
                        p.moveTo(left + 4, top + 33);
                        p.lineTo(left + 60, top + 3);
                        p.lineTo(left + 60, top + 63);
                        break;
                    case '>':
                        p.moveTo(left + 64, top + 33);
                        p.lineTo(left + 8, top + 3);
                        p.lineTo(left + 8, top + 63);
                        break;
                    default:
                }
                canvas.drawPath(p, white);
            }
        }
        return b;
    }

    static View maimo(Context c, Sample s) {
        LinearLayout screen = Ui.column(c);
        screen.setBackground(Ui.box(c, 0xFF000000, 88));
        screen.setGravity(Gravity.CENTER);
        int side = Ui.dp(c, 18);
        screen.setPadding(side, side, side, side);
        // The plain arrow glyphs, not the coloured emoji some phones draw for them.
        String words = s.maimoTitle().replaceAll("([\u2B05\u27A1])", "$1\uFE0E");
        TextView title = Ui.text(c, unbroken(words), 17, 0xFFFFFFFF, true);
        title.setGravity(Gravity.CENTER);
        screen.addView(title);
        TextView body = Ui.text(c, s.maimoText(), 14, 0xFFFFFFFF, false);
        body.setGravity(Gravity.CENTER);
        screen.addView(body, Ui.below(c, Ui.size(c, -1, -2), 6));
        screen.setLayoutParams(Ui.size(c, 176, 176));
        return screen;
    }

    /** Small picture of the device itself, for the chooser. */
    static View device(Context c, Watch w) {
        FrameLayout f = new FrameLayout(c);
        View strap = new View(c);
        strap.setBackground(Ui.box(c, 0xFF8794A2, 4));
        f.addView(strap, new FrameLayout.LayoutParams(Ui.dp(c, 16), Ui.dp(c, 42), Gravity.CENTER));
        View face = new View(c);
        boolean gear = w == Watch.GEAR_FIT;
        boolean narrow = w != Watch.MAIMO;
        face.setBackground(Ui.box(c, Ui.INK, gear ? 5 : narrow ? 7 : 16));
        f.addView(face, new FrameLayout.LayoutParams(
                Ui.dp(c, narrow ? 22 : 32), Ui.dp(c, 32), Gravity.CENTER));
        if (gear) {
            ImageView arrow = Ui.arrow(c, "right");
            f.addView(arrow, new FrameLayout.LayoutParams(Ui.dp(c, 14), Ui.dp(c, 14), Gravity.CENTER));
        } else {
            TextView letters = Ui.text(c, "Aa", 12, 0xFFFFFFFF, true);
            f.addView(letters, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        }
        return f;
    }
}
