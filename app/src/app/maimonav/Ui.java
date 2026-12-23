package app.maimonav;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Colours and small building blocks of the main screen. */
final class Ui {
    static final int GROUND = 0xFFE9EDF1;
    static final int INK = 0xFF10161D;
    static final int SOFT = 0xFF33414F;
    static final int LINE = 0xFFDCE2E8;
    static final int TRACK = 0xFFD3DAE1;
    static final int BLUE = 0xFF0A4FB3;
    static final int BLUE_TINT = 0xFFE3ECF9;
    static final int GREEN = 0xFF0B6B37;
    static final int RED = 0xFFB3261E;
    /** The Gear Fit prints its count and clock in this. */
    static final int AMBER = 0xFFFFA62B;

    private Ui() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return t;
    }

    static GradientDrawable box(Context c, int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return d;
    }

    static GradientDrawable outlined(Context c, int color, float radius, float width) {
        GradientDrawable d = box(c, color, radius);
        d.setStroke(dp(c, width), BLUE);
        return d;
    }

    /** Makes v a button: background with touch feedback, and the action. */
    static void button(View v, Drawable background, Runnable action) {
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x330A4FB3), background, background));
        v.setOnClickListener(x -> action.run());
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static ImageView arrow(Context c, String direction) {
        ImageView i = new ImageView(c);
        i.setImageDrawable(new Arrow(direction));
        return i;
    }

    /** Size in dp; -1 and -2 are MATCH_PARENT and WRAP_CONTENT. */
    static LinearLayout.LayoutParams size(Context c, float w, float h) {
        return new LinearLayout.LayoutParams(w < 0 ? (int) w : dp(c, w), h < 0 ? (int) h : dp(c, h));
    }

    /** Shares the row's free width. */
    static LinearLayout.LayoutParams share(Context c, float h) {
        return new LinearLayout.LayoutParams(0, h < 0 ? (int) h : dp(c, h), 1);
    }

    static LinearLayout.LayoutParams below(Context c, LinearLayout.LayoutParams p, float gap) {
        p.topMargin = dp(c, gap);
        return p;
    }
}
