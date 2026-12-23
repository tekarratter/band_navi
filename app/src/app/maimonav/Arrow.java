package app.maimonav;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** The arrows the Gear Fit shows, in the same shapes and colours, drawn sharp at any size. */
final class Arrow extends Drawable {
    /** Side of the square the shapes are described in: the pixel size of the band's icons. */
    private static final float UNIT = 63;

    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final boolean mirrored;

    Arrow(String direction) {
        mirrored = direction.equals("right");
        switch (direction) {
            case "left":
            case "right":
                paint.setColor(0xFFFFD600);
                line(1, 24.5f, 29.5f, 1, 29.5f, 18, 54, 18);
                path.arcTo(new RectF(49, 18, 59, 28), 270, 90);
                path.lineTo(59, 62);
                path.lineTo(46, 62);
                path.lineTo(46, 31);
                path.lineTo(29.5f, 31);
                path.lineTo(29.5f, 48);
                break;
            case "straight":
                paint.setColor(0xFF00E65A);
                line(31.5f, 1, 57, 33, 38, 33, 38, 62, 25, 62, 25, 33, 6, 33);
                break;
            case "uturn":
                paint.setColor(0xFFFF6A4A);
                line(59.5f, 62, 59.5f, 25);
                path.arcTo(new RectF(12.5f, 1.5f, 59.5f, 48.5f), 0, -180);
                path.lineTo(12.5f, 37);
                path.lineTo(0.5f, 37);
                path.lineTo(18, 62);
                path.lineTo(36, 37);
                path.lineTo(24, 37);
                path.lineTo(24, 25);
                path.arcTo(new RectF(24, 13, 48, 37), 180, 180);
                path.lineTo(48, 62);
                break;
            default:
                paint.setColor(0xFF3CBEFF);
                path.setFillType(Path.FillType.EVEN_ODD);
                line(31.5f, 62, 14, 33);
                path.arcTo(new RectF(11, 1.8f, 52, 42.8f), 148.6f, 242.8f);
                path.close();
                path.addCircle(31.5f, 21.5f, 8.5f, Path.Direction.CW);
                break;
        }
        path.close();
    }

    private void line(float... xy) {
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            path.lineTo(xy[i], xy[i + 1]);
        }
    }

    int color() {
        return paint.getColor();
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.save();
        canvas.translate(getBounds().left, getBounds().top);
        canvas.scale(getBounds().width() / UNIT, getBounds().height() / UNIT);
        if (mirrored) {
            canvas.translate(UNIT, 0);
            canvas.scale(-1, 1);
        }
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
