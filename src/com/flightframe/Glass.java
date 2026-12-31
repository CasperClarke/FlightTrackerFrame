package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;

/**
 * Frosted glass: panels show the map behind them, blurred and darkened enough to read white text on. The blur works on
 * a picture of the map a sixth of its size, and is redone no more often than the frame's processor can spare.
 */
final class Glass {
    interface Source { void draw(Canvas c); }

    boolean simple;  // Dark panels that let a little of the map through, not frosted ones: where the graphics chip draws the map there is no picture of it to blur.
    private static final int SMALL = 8, SPREAD = 3;
    private Bitmap picture;
    private Canvas into;
    private int[] pixels, spare, plain, blurred;  // plain: the map that is in the glass now, before and after it was blurred.
    private BitmapShader shader;
    private final Matrix matrix = new Matrix();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF edge = new RectF();
    private long drawnAt, cost;
    private double lastX, lastY;
    private float lastZoom;

    /** Brings the picture up to date if it is due. Returns whether it changed. Sizes are in layout units. */
    boolean refresh(float w, float h, double cx, double cy, float zoom, boolean still, Source map) {
        if (simple) return false;
        int pw = (int) Math.ceil(w / SMALL), ph = (int) Math.ceil(h / SMALL);
        boolean fresh = picture == null || picture.getWidth() != pw || picture.getHeight() != ph;
        long now = SystemClock.uptimeMillis();
        // It is blurred over about 100 pixels, so by this little nobody can tell. Behind a followed aircraft the map moves all the time, and
        // each time all the panels are drawn again too.
        double scale = Geo.TILE * Math.pow(2, zoom);
        boolean moved = Math.hypot(cx - lastX, cy - lastY) * scale > 12 || Math.abs(zoom - lastZoom) > 0.005f;
        if (!fresh && still && !moved) return false;  // Settings are open, where the map moves only when asked to, and then in one go.
        // A slow processor redoes it less often: a tenth of its time at most, and far less once each go would show as a hitch.
        if (!fresh && !still && now - drawnAt < Math.max(moved ? 200 : 4000, cost * (cost < 10 ? 9 : 30))) return false;
        if (fresh) {
            picture = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
            into = new Canvas(picture);
            pixels = new int[pw * ph];
            spare = new int[pw * ph];
            plain = new int[pw * ph];
            blurred = new int[pw * ph];
            shader = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        }
        lastX = cx; lastY = cy; lastZoom = zoom;
        into.save();
        into.scale(1f / SMALL, 1f / SMALL);
        map.draw(into);
        into.restore();
        picture.getPixels(pixels, 0, pw, 0, 0, pw, ph);
        if (!fresh && alike(pw, ph)) {  // Then the blur can stay, and so can the panels on it.
            picture.setPixels(blurred, 0, pw, 0, 0, pw, ph);
            drawnAt = SystemClock.uptimeMillis();
            return false;
        }
        System.arraycopy(pixels, 0, plain, 0, pixels.length);
        for (int i = 0; i < 3; i++) {  // Three plain averages look like one smooth blur.
            average(pixels, spare, pw, ph);  // Each pass also turns the picture on its side, so two are one round.
            average(spare, pixels, ph, pw);
        }
        for (int i = 0; i < pixels.length; i++) pixels[i] = tone(pixels[i]);
        picture.setPixels(pixels, 0, pw, 0, 0, pw, ph);
        System.arraycopy(pixels, 0, blurred, 0, pixels.length);
        drawnAt = SystemClock.uptimeMillis();
        cost = drawnAt - now;
        return true;
    }

    private static final int PART = 12, SAME = 3;  // Pixels, and steps of brightness out of 255.

    /** Whether the map looks nearly as it did when it was last blurred, in every part of it. */
    private boolean alike(int wide, int tall) {
        for (int top = 0; top < tall; top += PART) for (int left = 0; left < wide; left += PART) {
            int off = 0, n = 0;
            for (int y = top; y < Math.min(tall, top + PART); y++) for (int i = y * wide + left, end = y * wide + Math.min(wide, left + PART); i < end; i++, n++) {
                int a = pixels[i], b = plain[i];
                off += Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255));
            }
            if (off > 3 * SAME * n) return false;
        }
        return true;
    }

    long cost() { return cost; }

    private static final int RB = 0xff00ff, G = 0xff00, PART_OF = 65536 / (2 * SPREAD + 1) + 1;  // Sixteen bits up: exactly the same as dividing, without a division for each color of each pixel.

    /** Averages along each row and writes the rows out as columns. */
    private static void average(int[] from, int[] to, int wide, int tall) {
        for (int y = 0; y < tall; y++) {
            final int row = y * wide, first = from[row], last = from[row + wide - 1];
            // Red and blue are added up side by side in one number: neither sum gets anywhere near 16 bits.
            int rb = (first & RB) * (SPREAD + 1), g = (first & G) * (SPREAD + 1);
            for (int x = 1; x <= SPREAD; x++) { int p = from[row + Math.min(wide - 1, x)]; rb += p & RB; g += p & G; }
            for (int x = 0, at = y; x < wide; x++, at += tall) {
                to[at] = (rb >> 16) * PART_OF & 0xff0000 | (g >> 8) * PART_OF >> 8 & G | (rb & 0xffff) * PART_OF >> 16;
                int out = x < SPREAD ? first : from[row + x - SPREAD], in = x + SPREAD + 1 < wide ? from[row + x + SPREAD + 1] : last;
                rb += (in & RB) - (out & RB);
                g += (in & G) - (out & G);
            }
        }
    }

    /** Stronger color, and never brighter than white text can stand: snow and clouds end up a middling grey. */
    private static int tone(int p) {
        int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
        float light = 0.3f * r + 0.59f * g + 0.11f * b, by = 0.9f / (1 + light / 150);
        return 0xff000000 | level(r, light, by) << 16 | level(g, light, by) << 8 | level(b, light, by);
    }
    private static int level(int v, float light, float by) { return Math.max(0, Math.min(255, (int) ((light + (v - light) * 1.6f) * by + 16))); }

    /** Fills a rounded shape. (x, y) is where the drawing's own corner sits on the map; scale is its pixels per layout unit. */
    void panel(Canvas c, RectF r, float radius, float x, float y, float scale) {
        paint.setStyle(Paint.Style.FILL);
        // A soft shadow, in a few steps.
        for (int i = 4; i >= 1; i--) {
            float by = i * 3 * scale;
            paint.setColor(0x0e000000);
            edge.set(r.left - by, r.top - by + 3 * scale, r.right + by, r.bottom + by + 3 * scale);
            c.drawRoundRect(edge, radius + by, radius + by, paint);
        }
        paint.setColor(0xff1a2022);
        if (simple) paint.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xeb263036, 0xeb12181c, Shader.TileMode.CLAMP));
        else if (shader != null) {
            matrix.setScale(SMALL * scale, SMALL * scale);
            matrix.postTranslate(-x, -y);
            shader.setLocalMatrix(matrix);
            paint.setShader(shader);
        }
        c.drawRoundRect(r, radius, radius, paint);
        // Light catches the top edge.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.3f * scale);
        paint.setColor(0xffffffff);
        paint.setShader(new LinearGradient(0, r.top, 0, r.bottom, new int[] {0x7affffff, 0x33ffffff, 0x2effffff}, new float[] {0, Math.min(0.5f, 40 * scale / Math.max(1, r.height())), 1}, Shader.TileMode.CLAMP));
        float in = 0.65f * scale;
        edge.set(r.left + in, r.top + in, r.right - in, r.bottom - in);
        c.drawRoundRect(edge, radius - in, radius - in, paint);
        paint.setShader(null);
    }
}
