package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.RectF;
import android.opengl.GLSurfaceView;
import android.opengl.GLUtils;
import android.os.SystemClock;
import android.util.Log;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.WeakHashMap;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

import static android.opengl.GLES20.*;

/**
 * The map and all that moves on it, drawn by the graphics chip itself. MapView draws it as ever, but onto a sheet that only
 * notes down which picture goes where. A thread of its own then has the chip draw what is on the sheet, in few steps: small
 * pictures lie side by side on a page or two, so that hundreds of aircraft are one step.
 *
 * Where the chip can't do it, MapView draws the map itself, the old way. To have that anywhere, until the frame is started again:
 * "adb shell setprop debug.flightframe.gpu -1", and then start the app again. With 2 it writes to the log how many it draws, with 3 the same for the old way.
 */
final class Ground extends GLSurfaceView implements GLSurfaceView.Renderer {
    private static final String SWITCH = "debug.flightframe.gpu";
    static boolean wanted(Context context) { long n = Props.number(SWITCH); return n >= 0 && n != 3 && !givenUp(context); }

    private static final String TIMES = "chipFailed", WHEN = "chipFailedAt", BY = "chipFailedIn";
    private static final long REST_MS = 24 * 3600000L;

    private static android.content.SharedPreferences notebook(Context context) { return context.getSharedPreferences("chip", Context.MODE_PRIVATE); }

    /** Two crashes of the chip's side within a day, and the map is drawn the old way for a day. Else the app would crash and start again without end. */
    private static boolean givenUp(Context context) {
        android.content.SharedPreferences p = notebook(context);
        return p.getInt(TIMES, 0) >= 2 && recent(p) && Updates.version(context).equals(p.getString(BY, ""));
    }

    private static boolean recent(android.content.SharedPreferences p) { return Math.abs(System.currentTimeMillis() - p.getLong(WHEN, 0)) < REST_MS; }

    /** The app is about to end. If it was over the chip that is written down, for the next start. */
    static void crashed(Context context, Thread in, Throwable error) {
        boolean ours = in.getName().startsWith("GLThread");
        for (Throwable t = error; t != null && !ours; t = t.getCause()) for (StackTraceElement e : t.getStackTrace()) ours |= e.getClassName().startsWith(Ground.class.getName()) || e.getClassName().startsWith(Overlay.class.getName());
        if (!ours) return;
        android.content.SharedPreferences p = notebook(context);
        String version = Updates.version(context);
        int before = recent(p) && version.equals(p.getString(BY, "")) ? p.getInt(TIMES, 0) : 0;
        p.edit().putInt(TIMES, before + 1).putLong(WHEN, System.currentTimeMillis()).putString(BY, version).commit();  // At once: there is no later.
    }

    private static final int MOST = 16384;  // Four corners each, and they are counted with 16 bits.
    private static final int CORNER = 5;    // Numbers for each: where, where in the picture, and its color.
    private static final int ROOM_KB = 40 * 1024, OLD_DRAWINGS = 30;

    /** One picture, or several pieces of the same one. */
    private static final class Step { Bitmap picture; int from, count; boolean blend; float[] filter; }

    /** What to draw. */
    private static final class Sheet {
        final List<Step> steps = new ArrayList<>();
        int used, corners, back;
        int[] at = new int[4 * CORNER * 256];
        float w, h;
        boolean moving;  // For the log.
        double softX, softY, softScale;  // Where the map was then.
        int softFrom, softTo;  // Steps that are mixed in a small picture first.
        // Another sheet that is drawn as well, before this step, moved and stretched like this.
        Sheet over;
        int overAt;
        float overX, overY, overBy;
    }

    /** Takes down what is drawn on it. Only what the map needs: text, paths and the like are lost. */
    private static final class Notes extends Canvas {
        Sheet sheet;
        boolean solid, cut;
        float unit = 1, room;  // Pixels to a layout unit, and how far beyond the edge still counts.

        // How the canvas is moved, turned and scaled now, and before each save().
        private float a = 1, b, c, d = 1, e, f;
        private float[] saved = new float[60];
        private int saves;

        void open(Sheet s, float w, float h, float unit, float room) {
            sheet = s;
            s.w = w; s.h = h; s.over = null;
            this.unit = unit; this.room = room;
            a = d = 1; b = c = e = f = 0;
            saves = 0;
            solid = cut = false;
            drawColor(0xff000000);
        }

        @Override public boolean isHardwareAccelerated() { return true; }

        @Override public int save() {
            if (6 * saves + 6 > saved.length) saved = Arrays.copyOf(saved, 2 * saved.length);
            int i = 6 * saves;
            saved[i] = a; saved[i + 1] = b; saved[i + 2] = c; saved[i + 3] = d; saved[i + 4] = e; saved[i + 5] = f;
            return ++saves;
        }
        @Override public void restore() {
            if (saves == 0) return;
            int i = 6 * --saves;
            a = saved[i]; b = saved[i + 1]; c = saved[i + 2]; d = saved[i + 3]; e = saved[i + 4]; f = saved[i + 5];
        }
        @Override public void translate(float x, float y) { e += a * x + c * y; f += b * x + d * y; }
        @Override public void scale(float x, float y) { a *= x; b *= x; c *= y; d *= y; }
        @Override public void rotate(float degrees) {
            double t = Math.toRadians(degrees);
            float cos = (float) Math.cos(t), sin = (float) Math.sin(t), a0 = a, b0 = b;
            a = a0 * cos + c * sin; b = b0 * cos + d * sin;
            c = c * cos - a0 * sin; d = d * cos - b0 * sin;
        }

        /** It covers all that was drawn before. */
        @Override public void drawColor(int color) {
            sheet.used = sheet.corners = sheet.softFrom = sheet.softTo = 0;
            sheet.back = color;
        }

        private Step step(Bitmap b, boolean blend, ColorFilter filter) {
            float[] f = World.numbers(filter);
            Step s = sheet.used > 0 && !cut ? sheet.steps.get(sheet.used - 1) : null;
            if (s != null && s.picture == b && s.blend == blend && s.filter == f) return s;
            cut = false;
            if (sheet.used == sheet.steps.size()) sheet.steps.add(new Step());
            s = sheet.steps.get(sheet.used++);
            s.picture = b; s.blend = blend; s.filter = f; s.from = sheet.corners / 4; s.count = 0;
            return s;
        }

        private boolean full() {
            if (sheet.corners / 4 >= MOST) return true;
            if ((sheet.corners + 4) * CORNER > sheet.at.length) sheet.at = Arrays.copyOf(sheet.at, 2 * sheet.at.length);
            return false;
        }

        /** As the chip wants a color: the bytes the other way round, and already as faint as it is to be. */
        private static int tone(int color) {
            int a = color >>> 24;
            return a == 255 ? 0xff000000 | (color & 255) << 16 | color & 0xff00 | color >> 16 & 255
                    : a << 24 | (color & 255) * a / 255 << 16 | (color >> 8 & 255) * a / 255 << 8 | (color >> 16 & 255) * a / 255;
        }

        /** Where it is on the map already. tone: see there. */
        private void corner(float x, float y, float u, float v, int tone) {
            int[] at = sheet.at;
            int i = sheet.corners++ * CORNER;
            at[i] = Float.floatToRawIntBits(x);
            at[i + 1] = Float.floatToRawIntBits(y);
            at[i + 2] = Float.floatToRawIntBits(u);
            at[i + 3] = Float.floatToRawIntBits(v);
            at[i + 4] = tone;
        }

        private static boolean gone(Bitmap b) { return b == null || b.isRecycled(); }

        /** A four-sided piece, its corners given before the canvas was turned: upper left, upper right, lower left, lower right. */
        private void piece(Bitmap b, boolean blend, ColorFilter filter, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, float u0, float v0, float u1, float v1, int tone) {
            float ax = a * x0 + c * y0 + e, ay = this.b * x0 + d * y0 + f, bx = a * x1 + c * y1 + e, by = this.b * x1 + d * y1 + f;
            float cx = a * x2 + c * y2 + e, cy = this.b * x2 + d * y2 + f, dx = a * x3 + c * y3 + e, dy = this.b * x3 + d * y3 + f;
            if (Math.min(Math.min(ax, bx), Math.min(cx, dx)) >= sheet.w + room || Math.max(Math.max(ax, bx), Math.max(cx, dx)) <= -room
                    || Math.min(Math.min(ay, by), Math.min(cy, dy)) >= sheet.h + room || Math.max(Math.max(ay, by), Math.max(cy, dy)) <= -room || full()) return;
            Step s = step(b, blend, filter);
            corner(ax, ay, u0, v0, tone);
            corner(bx, by, u1, v0, tone);
            corner(cx, cy, u0, v1, tone);
            corner(dx, dy, u1, v1, tone);
            s.count++;
        }

        private final java.util.WeakHashMap<Bitmap, Bitmap> white = new java.util.WeakHashMap<>();

        /** Android lets the paint color a picture that is only a shape. The chip gets a white one, and colors that. */
        private Bitmap white(Bitmap shape) {
            Bitmap w = white.get(shape);
            if (w == null) {
                w = Bitmap.createBitmap(shape.getWidth(), shape.getHeight(), Bitmap.Config.ARGB_8888);
                Paint p = new Paint();
                p.setColor(0xffffffff);
                new Canvas(w).drawBitmap(shape, 0, 0, p);
                white.put(shape, w);
            }
            return w;
        }

        private static int tone(Bitmap b, Paint paint) {
            if (paint == null) return 0xffffffff;
            if (b.getConfig() == Bitmap.Config.ALPHA_8) return tone(paint.getColor());
            int a = paint.getAlpha(), t = a << 24 | a << 16 | a << 8 | a;
            return paint.getXfermode() == null ? t : t & 0xffffff;  // The map only adds light so: then nothing of what is below is taken away.
        }

        @Override public void drawBitmap(Bitmap b, Rect part, RectF to, Paint paint) {
            if (gone(b)) return;
            int tone = tone(b, paint);
            if (tone == 0) return;
            // Half a pixel in: what is beside the part must not shine through at its edges.
            float w = b.getWidth(), h = b.getHeight();
            float u0 = part == null ? 0 : (part.left + 0.5f) / w, u1 = part == null ? 1 : (part.right - 0.5f) / w;
            float v0 = part == null ? 0 : (part.top + 0.5f) / h, v1 = part == null ? 1 : (part.bottom - 0.5f) / h;
            boolean blend = tone >>> 24 < 255 || !solid && b.hasAlpha();
            if (b.getConfig() == Bitmap.Config.ALPHA_8) b = white(b);
            piece(b, blend, paint == null ? null : paint.getColorFilter(), to.left, to.top, to.right, to.top, to.left, to.bottom, to.right, to.bottom, u0, v0, u1, v1, tone);
        }

        private final float[] nine = new float[9];

        @Override public void drawBitmap(Bitmap b, Matrix by, Paint paint) {
            if (gone(b)) return;
            int tone = tone(b, paint);
            if (tone == 0) return;
            by.getValues(nine);
            float w = b.getWidth(), h = b.getHeight(), p = nine[0], q = nine[1], x = nine[2], r = nine[3], s = nine[4], y = nine[5];
            if (b.getConfig() == Bitmap.Config.ALPHA_8) b = white(b);
            piece(b, true, paint == null ? null : paint.getColorFilter(), x, y, p * w + x, r * w + y, q * h + x, s * h + y, p * w + q * h + x, r * w + s * h + y, 0, 0, 1, 1, tone);
        }

        /** A part of what lies on top, dot for dot. */
        void part(Overlay.Part p) {
            float x0 = (p.x + p.left) / unit, y0 = (p.y + p.top) / unit, x1 = (p.x + p.right) / unit, y1 = (p.y + p.bottom) / unit, w = p.picture.getWidth(), h = p.picture.getHeight();
            piece(p.picture, true, null, x0, y0, x1, y0, x0, y1, x1, y1, p.left / w, p.top / h, p.right / w, p.bottom / h, -1);
        }

        /** The same for a square picture around a place, size times as large and turned by so many degrees. */
        void spin(Bitmap b, float x, float y, float size, float degrees, float alpha) {
            int a = (int) (alpha * 255);
            if (a <= 0 || gone(b)) return;
            double t = Math.toRadians(degrees);
            float half = b.getWidth() / 2f * size, u = (float) Math.cos(t) * half, v = (float) Math.sin(t) * half;
            piece(b, true, null, x - u + v, y - v - u, x + u + v, y + v - u, x - u - v, y - v + u, x + u - v, y + v + u, 0, 0, 1, 1, a << 24 | a << 16 | a << 8 | a);
        }

        @Override public void drawBitmapMesh(Bitmap b, int wide, int tall, float[] at, int offset, int[] colors, int colorOffset, Paint paint) {
            int a = paint == null ? 255 : paint.getAlpha(), all = (wide + 1) * (tall + 1);
            if (gone(b) || a == 0) return;
            boolean faint = a < 255;
            int most = colors == null ? 255 : 0;
            if (colors != null) for (int i = 0; i < all; i++) { int one = colors[colorOffset + i] >>> 24; faint |= one < 255; most = Math.max(most, one); }
            if (most == 0) return;
            boolean blend = faint || !solid && b.hasAlpha(), still = this.a == 1 && this.b == 0 && c == 0 && d == 1 && e == 0 && f == 0;
            ColorFilter filter = paint == null ? null : paint.getColorFilter();
            for (int j = 0; j < tall; j++) for (int i = 0; i < wide; i++) {
                int first = j * (wide + 1) + i;
                float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
                for (int k = 0; k < 4; k++) {
                    int n = offset + 2 * (first + (k & 1) + (k >> 1) * (wide + 1));
                    float x = at[n], y = at[n + 1];
                    if (!still) { float z = x; x = this.a * x + c * y + e; y = this.b * z + d * y + f; }
                    x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
                }
                if (x0 >= sheet.w + room || y0 >= sheet.h + room || x1 <= -room || y1 <= -room || full()) continue;
                Step s = step(b, blend, filter);
                for (int k = 0; k < 4; k++) {
                    int n = first + (k & 1) + (k >> 1) * (wide + 1), color = colors == null ? 0xffffffff : colors[colorOffset + n];
                    if (a < 255) color = (color >>> 24) * a / 255 << 24 | color & 0xffffff;
                    float x = at[offset + 2 * n], y = at[offset + 2 * n + 1];
                    if (!still) { float z = x; x = this.a * x + c * y + e; y = this.b * z + d * y + f; }
                    corner(x, y, (float) (i + (k & 1)) / wide, (float) (j + (k >> 1)) / tall, tone(color));
                }
                s.count++;
            }
        }

        // Circles, lines and round boxes are pictures too: white ones, one for each size.
        private final android.util.LruCache<Long, Bitmap> shapes = new android.util.LruCache<>(150);
        private final RectF box = new RectF();
        private Bitmap line;

        @Override public void drawCircle(float x, float y, float r, Paint paint) { round(x, y, r, r, r, paint); }

        @Override public void drawRoundRect(RectF to, float rx, float ry, Paint paint) { round(to.centerX(), to.centerY(), to.width() / 2, to.height() / 2, rx, paint); }

        /** The last circles: a map full of stations has hundreds of them, in two or three sizes. */
        private final class Dot { float r, by; Bitmap b; float reach; }
        private final Dot[] dots = new Dot[32];

        private void round(float x, float y, float hw, float hh, float r, Paint paint) {
            if (paint.getAlpha() == 0) return;
            // A little rounded, so that a zoom doesn't take a new picture at every step.
            float by = b == 0 ? unit * Math.abs(a) : unit * (float) Math.sqrt(a * a + b * b), stroke = paint.getStyle() == Paint.Style.FILL ? 0 : paint.getStrokeWidth();
            boolean circle = hw == hh && hw == r;
            Dot dot = null;
            if (circle && stroke == 0) {
                int i = (int) (r * by * 8) & 31;
                dot = dots[i];
                if (dot == null) dot = dots[i] = new Dot();
                else if (dot.r == r && dot.by == by) { float k = dot.reach; piece(dot.b, true, null, x - k, y - k, x + k, y - k, x - k, y + k, x + k, y + k, 0, 0, 1, 1, tone(paint.getColor())); return; }
            }
            // A large circle that widens takes one of every twentieth of its size, stretched to fit.
            float real = r;
            if (circle && r * by > 10) hw = hh = r = (float) Math.exp(Math.round(Math.log(r * by) * 20) / 20.0) / by;
            int w = Math.max(1, Math.round(hw * by * 4)), h = Math.max(1, Math.round(hh * by * 4)), s = Math.round(stroke * by * 8), q = Math.round(r * by * 4);
            long key = (long) w << 45 | (long) h << 30 | (long) Math.min(q, 4095) << 18 | s;
            Bitmap b = shapes.get(key);
            float pw = w / 4f, ph = h / 4f, edge = s / 16f + 1.5f;
            int wide = 2 * (int) Math.ceil(pw + edge), tall = 2 * (int) Math.ceil(ph + edge);
            if (b == null) {
                if (wide > 2048 || tall > 2048) return;
                b = Bitmap.createBitmap(wide, tall, Bitmap.Config.ARGB_8888);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(0xffffffff);
                if (s > 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s / 8f); }
                box.set(wide / 2f - pw, tall / 2f - ph, wide / 2f + pw, tall / 2f + ph);
                new Canvas(b).drawRoundRect(box, q / 4f, q / 4f, p);
                shapes.put(key, b);
            }
            if (circle) hw = hh = real;
            float kx = wide / 2f * hw / pw, ky = tall / 2f * hh / ph;
            if (dot != null) { dot.r = real; dot.by = by; dot.b = b; dot.reach = kx; }
            piece(b, true, null, x - kx, y - ky, x + kx, y - ky, x - kx, y + ky, x + kx, y + ky, 0, 0, 1, 1, tone(paint.getColor()));
        }

        @Override public void drawLine(float x0, float y0, float x1, float y1, Paint paint) {
            float dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy), wide = paint.getStrokeWidth();
            if (line == null) {  // Solid along the middle and clear at both edges, which smooths them.
                line = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888);
                for (int i = 0; i < 48; i++) line.setPixel(i % 8, 1 + i / 8, 0xffffffff);
            }
            if (len > 0) {
                float nx = -dy / len * wide * 4 / 7, ny = dx / len * wide * 4 / 7;
                piece(line, true, null, x0 + nx, y0 + ny, x1 + nx, y1 + ny, x0 - nx, y0 - ny, x1 - nx, y1 - ny, 0.5f, 0, 0.5f, 1, tone(paint.getColor()));
            }
            if (paint.getStrokeCap() != Paint.Cap.ROUND) return;
            Paint.Style style = paint.getStyle();
            paint.setStyle(Paint.Style.FILL);
            drawCircle(x0, y0, wide / 2, paint);
            drawCircle(x1, y1, wide / 2, paint);
            paint.setStyle(style);
        }

        @Override public void drawLines(float[] at, int offset, int count, Paint paint) {
            for (int i = offset; i + 3 < offset + count; i += 4) drawLine(at[i], at[i + 1], at[i + 2], at[i + 3], paint);
        }

        // What the chip doesn't know. Android would close the app over it: there is nothing below that it could draw on.
        private boolean told;
        private void lost(String what) {
            if (told) return;
            told = true;
            Log.w("FlightFrame", "graphics chip: can't draw " + what, new Throwable());
        }
        @Override public void drawText(String s, float x, float y, Paint p) { lost("text"); }
        @Override public void drawText(String s, int from, int to, float x, float y, Paint p) { lost("text"); }
        @Override public void drawText(CharSequence s, int from, int to, float x, float y, Paint p) { lost("text"); }
        @Override public void drawText(char[] s, int from, int count, float x, float y, Paint p) { lost("text"); }
        @Override public void drawPath(android.graphics.Path path, Paint p) { lost("a path"); }
        @Override public void drawRect(RectF r, Paint p) { lost("a box"); }
        @Override public void drawRect(Rect r, Paint p) { lost("a box"); }
        @Override public void drawRect(float x0, float y0, float x1, float y1, Paint p) { lost("a box"); }
        @Override public void drawOval(RectF r, Paint p) { lost("an oval"); }
        @Override public void drawArc(RectF r, float from, float by, boolean center, Paint p) { lost("an arc"); }
        @Override public void drawPicture(android.graphics.Picture p) { lost("a recording"); }
        @Override public void drawPaint(Paint p) { lost("paint"); }

        private Bitmap plain;

        /** From one color at the top to another at the bottom. */
        void fade(float x0, float y0, float x1, float y1, int top, int bottom) {
            if (plain == null) { plain = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888); plain.eraseColor(0xffffffff); }
            if (full()) return;
            Step s = step(plain, true, null);
            corner(x0, y0, 0.5f, 0.5f, tone(top));
            corner(x1, y0, 0.5f, 0.5f, tone(top));
            corner(x0, y1, 0.5f, 0.5f, tone(bottom));
            corner(x1, y1, 0.5f, 0.5f, tone(bottom));
            s.count++;
        }
    }

    // ---------------------------------------------------------------- the map's side

    private final Notes notes = new Notes(), aside = new Notes();
    private final Sheet[] spare = {new Sheet(), new Sheet(), new Sheet(), new Sheet()};  // For what is kept: these can be on two of the others at once.
    private Sheet kept;
    private final Sheet[] sheets = {new Sheet(), new Sheet(), new Sheet()};  // One being written, one waiting, one being drawn.
    private Sheet waiting, drawing;  // Under the lock of sheets.
    volatile boolean broken;  // The chip can't do it: MapView has to draw the map itself.
    private final Runnable failed;

    Ground(Context context, Runnable failed) {
        super(context);
        this.failed = failed;
        setEGLContextClientVersion(2);
        // 16 bits a pixel: about a tenth faster than 24, and the fine grain is hard to see.
        setEGLConfigChooser(5, 6, 5, 0, 0, 0);
        getHolder().setFormat(PixelFormat.RGB_565);
        setPreserveEGLContextOnPause(true);
        setRenderer(this);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
    }

    /** Whether the last sheet still waits for the chip. Another would only take its place. */
    boolean busy() { synchronized (sheets) { return waiting != null; } }

    /** An empty sheet for a map of this size. unit: pixels to a layout unit. */
    Canvas begin(float w, float h, float unit) {
        Sheet free = null;
        synchronized (sheets) { for (Sheet s : sheets) if (s != waiting && s != drawing) free = s; }
        opened = System.nanoTime();
        notes.open(free, w, h, unit, 0);
        return notes;
    }

    void end(boolean moving) {
        notes.sheet.moving = moving;
        long took = System.nanoTime() - opened;
        noted += took;
        worstNoted = Math.max(worstNoted, took);
        sheetsMade++;
        Sheet s = notes.sheet;
        forget(s);
        synchronized (sheets) { waiting = s; }
        requestRender();
    }

    private static void forget(Sheet s) { for (int i = s.used; i < s.steps.size() && s.steps.get(i).picture != null; i++) s.steps.get(i).picture = null; }  // Not kept from being cleared away.

    /** A sheet beside the others, that is laid over many of them. room: how far it reaches beyond the edge. */
    Canvas keep(float w, float h, float unit, float room) {
        Sheet free = null;
        synchronized (sheets) { for (Sheet s : spare) if (s != kept && (waiting == null || waiting.over != s) && (drawing == null || drawing.over != s)) free = s; }
        aside.open(free, w, h, unit, room);
        return aside;
    }

    void kept() { kept = aside.sheet; forget(kept); }

    /** Lays the sheet that was kept on top of what is drawn so far, moved and stretched like this. */
    void lay(float x, float y, float by) {
        Sheet s = notes.sheet;
        s.over = kept; s.overAt = s.used; s.overX = x; s.overY = y; s.overBy = by;
        notes.cut = true;
    }

    /**
     * What is drawn from here on is soft, like clouds and rain: it is mixed in a small picture first, and only that is laid over the
     * map. Laying each over the whole screen by itself was a third of the chip's work.
     */
    static void soft(Canvas c, boolean on, double x, double y, double scale) {
        if (!is(c)) return;
        Notes n = (Notes) c;
        if (on) {
            n.sheet.softFrom = n.sheet.used;
            n.sheet.softX = x; n.sheet.softY = y; n.sheet.softScale = scale;
            n.room = SPARE * Math.max(n.sheet.w, n.sheet.h);  // Some around the screen as well, so that it can be moved along with the map.
        } else { n.sheet.softTo = n.sheet.used; n.room = 0; }
        n.cut = true;
    }
    private static final float SPARE = 0.12f;

    static boolean is(Canvas c) { return c instanceof Notes; }

    /** Lines as they were noted down, for a map that stands still: thousands of pieces of road are copied in one go. */
    static final class Strip { private int[] at; private Bitmap line; private int corners; }
    /** Before the first of the lines. -1: this canvas keeps none. */
    static int mark(Canvas c) { return is(c) ? ((Notes) c).sheet.corners : -1; }
    /** All since then, which were only lines. Null when not all of them had room. */
    static Strip strip(Canvas c, int from) {
        Notes n = is(c) ? (Notes) c : null;
        if (n == null || from < 0 || n.line == null || n.sheet.corners / 4 >= MOST) return null;
        Strip s = new Strip();
        s.corners = n.sheet.corners - from; s.line = n.line;
        s.at = Arrays.copyOfRange(n.sheet.at, from * CORNER, n.sheet.corners * CORNER);
        return s;
    }
    /** Whether it could. */
    static boolean again(Canvas c, Strip s) {
        if (s == null || !is(c)) return false;
        Notes n = (Notes) c;
        if ((n.sheet.corners + s.corners) / 4 > MOST) return false;
        if (s.corners == 0) return true;
        while ((n.sheet.corners + s.corners) * CORNER > n.sheet.at.length) n.sheet.at = Arrays.copyOf(n.sheet.at, 2 * n.sheet.at.length);
        Step t = n.step(s.line, true, null);
        System.arraycopy(s.at, 0, n.sheet.at, n.sheet.corners * CORNER, s.corners * CORNER);
        n.sheet.corners += s.corners;
        t.count += s.corners / 4;
        return true;
    }
    /** What is on the board, dot for dot. */
    static void parts(Canvas c, Overlay.Part[] all) { for (Overlay.Part p : all) ((Notes) c).part(p); }
    static void spin(Canvas c, Bitmap b, float x, float y, float size, float degrees, float alpha) { ((Notes) c).spin(b, x, y, size, degrees, alpha); }
    static void fade(Canvas c, float x0, float y0, float x1, float y1, int top, int bottom) { ((Notes) c).fade(x0, y0, x1, y1, top, bottom); }

    /** Whether the pictures that follow cover what is below them, whatever Android was told about them. */
    static void solid(Canvas c, boolean on) { if (c instanceof Notes) ((Notes) c).solid = on; }

    // ---------------------------------------------------------------- the thread that draws

    private static final int PAGE = 1024, PAGES = 2, SMALL_WIDE = 300, SMALL_TALL = 160;

    /** What the chip has of a picture: a piece of a page, or one of its own. */
    private static final class Held extends WeakReference<Bitmap> {
        int name, kb, version;
        boolean paged;
        float u, v, wide, tall;  // Where it is on its page.
        long used;
        Held(Bitmap b, ReferenceQueue<Bitmap> gone) { super(b, gone); }
    }

    /** A page is filled row by row, each as high as the first picture in it needs. */
    private static final class Page { int name, below; final List<int[]> rows = new ArrayList<>(); }

    private final WeakHashMap<Bitmap, Held> held = new WeakHashMap<>();  // Bitmaps are only the same if they are the same one.
    private final ReferenceQueue<Bitmap> gone = new ReferenceQueue<>();
    private final List<Page> pages = new ArrayList<>();
    private boolean crammed;  // No room on the pages: they are begun anew with the next drawing.
    private int heldKb, wide, tall, plain, tinted, plainSize, tintedSize, plainMove, tintedMove, tintedBy, tintedPlus, room, eraser;
    private long drawings;
    private IntBuffer corners;
    private ShortBuffer order;

    /** What is drawn in one go. */
    private static final class Go { int name, from, count; boolean blend, over, white; float[] filter; }  // white: in the picture's own colors, not tinted or faint.
    private long sending, playing;  // Nanoseconds, for the log.
    private int sent;
    private long spent;  // In this drawing.
    private static final int FAINT = 150, SPARE_NS = 4000000;
    private volatile long noted;
    private volatile int sheetsMade;
    private long opened, worstSent;
    private volatile long worstNoted;
    private final List<Go> goes = new ArrayList<>();
    private int going, filled;
    private int[] all = new int[4 * CORNER * 1024];

    private static int shader(int kind, String text) {
        int s = glCreateShader(kind);
        glShaderSource(s, text);
        glCompileShader(s);
        int[] ok = new int[1];
        glGetShaderiv(s, GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(glGetShaderInfoLog(s));
        return s;
    }

    private static int program(String color) {
        int p = glCreateProgram();
        glAttachShader(p, shader(GL_VERTEX_SHADER, "attribute vec4 at; attribute vec4 tone; uniform vec2 size; uniform vec3 move; varying vec2 spot; varying lowp vec4 tint;"
                + "void main() { spot = at.zw; tint = tone; vec2 to = at.xy * move.z + move.xy; gl_Position = vec4(to.x * size.x - 1.0, 1.0 - to.y * size.y, 0.0, 1.0); }"));
        glAttachShader(p, shader(GL_FRAGMENT_SHADER, "precision mediump float; varying vec2 spot; varying lowp vec4 tint; uniform sampler2D picture; " + color));
        glBindAttribLocation(p, 0, "at");
        glBindAttribLocation(p, 1, "tone");
        glLinkProgram(p);
        int[] ok = new int[1];
        glGetProgramiv(p, GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException(glGetProgramInfoLog(p));
        return p;
    }

    @Override public void onSurfaceCreated(GL10 old, EGLConfig config) {
        held.clear();  // Whatever the chip had is lost.
        heldKb = 0;
        pages.clear();
        softName = 0;
        softSame = 0;
        synchronized (desk) {
            there.clear();
            for (Iterator<Parcel> it = parcels.iterator(); it.hasNext(); ) { Parcel p = it.next(); if (p.copied) { it.remove(); back(p); } }
        }
        while (gone.poll() != null) { }
        try {
            bare = program("void main() { gl_FragColor = texture2D(picture, spot); }");
            plain = program("void main() { gl_FragColor = texture2D(picture, spot) * tint; }");
            tinted = program("uniform mat3 by; uniform vec3 plus; void main() { vec4 c = texture2D(picture, spot) * tint; float a = max(c.a, 0.004);"
                    + "gl_FragColor = vec4(clamp(by * (c.rgb / a) + plus, 0.0, 1.0) * c.a, c.a); }");
        } catch (IllegalStateException e) {
            Log.w("FlightFrame", "graphics chip: " + e.getMessage());
            broken = true;
            post(failed);
            return;
        }
        bareSize = glGetUniformLocation(bare, "size");
        bareMove = glGetUniformLocation(bare, "move");
        plainSize = glGetUniformLocation(plain, "size");
        tintedSize = glGetUniformLocation(tinted, "size");
        plainMove = glGetUniformLocation(plain, "move");
        tintedMove = glGetUniformLocation(tinted, "move");
        int[] one = new int[1];
        glGenFramebuffers(1, one, 0);
        eraser = one[0];
        tintedBy = glGetUniformLocation(tinted, "by");
        tintedPlus = glGetUniformLocation(tinted, "plus");
        order = ByteBuffer.allocateDirect(MOST * 12).order(ByteOrder.nativeOrder()).asShortBuffer();
        for (int i = 0; i < MOST * 4; i += 4) order.put((short) i).put((short) (i + 1)).put((short) (i + 2)).put((short) (i + 2)).put((short) (i + 1)).put((short) (i + 3));
        glEnableVertexAttribArray(0);
        glEnableVertexAttribArray(1);
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    }

    @Override public void onSurfaceChanged(GL10 old, int wide, int tall) { this.wide = wide; this.tall = tall; }

    @Override public void onDrawFrame(GL10 old) {
        Sheet s;
        synchronized (sheets) {
            if (waiting != null) drawing = waiting;  // Else once more what was there: Android lost it.
            waiting = null;
            s = drawing;
        }
        if (broken) return;
        long begun = System.nanoTime(), sentBefore = sending;
        drawings++;
        for (Object h; (h = gone.poll()) != null; ) drop((Held) h);
        if (crammed) clean();
        going = filled = soft = 0;
        spent = 0;
        if (s != null) {
            int at = s.over == null ? s.used : Math.min(s.used, s.overAt), from = 0;
            if (s.softTo > s.softFrom + 1) {
                add(s, s.softFrom, s.softTo, false);
                soft = going;
                if (soft > 1) {
                    apart = true;
                    add(s, 0, s.softFrom, false);
                    mixed(s);
                    from = s.softTo;
                } else going = filled = soft = 0;  // One alone goes straight onto the map, in its turn.
            }
            add(s, from, at, false);
            if (s.over != null) { add(s.over, 0, s.over.used, true); add(s, at, s.used, false); }
        }
        if (filled > 0) ready();
        if (soft > 1 && mixAgain) {
            glBindFramebuffer(GL_FRAMEBUFFER, eraser);
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, softName, 0);
            glViewport(0, 0, softWide, softTall);
            glClearColor(0, 0, 0, 0);
            glClear(GL_COLOR_BUFFER_BIT);
            mixing = true;
            draw(s, 0, soft);
            mixing = false;
            glBindFramebuffer(GL_FRAMEBUFFER, 0);
        }
        glViewport(0, 0, wide, tall);
        int back = s == null ? 0xff000000 : s.back;
        glClearColor((back >> 16 & 255) / 255f, (back >> 8 & 255) / 255f, (back & 255) / 255f, 1);
        glClear(GL_COLOR_BUFFER_BIT);
        if (filled > 0) draw(s, soft > 1 ? soft : 0, going);
        if (heldKb > ROOM_KB) tidy();
        if (resting) { resting = false; forget(OLD_DRAWINGS); }
        long sendAt = System.nanoTime();
        deliver(sendAt + (s != null && s.moving ? 4000000 : 12000000));
        sending += System.nanoTime() - sendAt;
        playing += System.nanoTime() - begun - (sending - sentBefore);
        worstSent = Math.max(worstSent, sending - sentBefore);
        tell(s != null && s.moving);
    }

    /** Puts these steps with the others, and as many as can be in one go. */
    private void add(Sheet s, int from, int to, boolean over) {
        for (int i = from; i < to; i++) {
            Step step = s.steps.get(i);
            int n = Math.min(step.count, MOST - filled);
            if (n <= 0) continue;
            Held h = hold(step.picture, s.at[(step.from + step.count / 2) * 4 * CORNER + 4] >>> 24 < FAINT);
            if (h == null) continue;
            int start = filled * 4 * CORNER, size = n * 4 * CORNER;
            if (all.length < start + size) all = Arrays.copyOf(all, Math.max(2 * all.length, start + size));
            System.arraycopy(s.at, step.from * 4 * CORNER, all, start, size);
            if (h.paged) for (int k = start; k < start + size; k += CORNER) {
                all[k + 2] = Float.floatToRawIntBits(h.u + Float.intBitsToFloat(all[k + 2]) * h.wide);
                all[k + 3] = Float.floatToRawIntBits(h.v + Float.intBitsToFloat(all[k + 3]) * h.tall);
            }
            Go g = going > 0 ? goes.get(going - 1) : null;
            if (g == null || apart || g.name != h.name || g.blend != step.blend || g.over != over || g.filter != step.filter) {
                if (going == goes.size()) goes.add(new Go());
                g = goes.get(going++);
                apart = false;
                g.name = h.name; g.blend = step.blend; g.over = over; g.filter = step.filter; g.from = filled; g.count = 0; g.white = true;
            }
            if (g.white) for (int k = start + 4; k < start + size; k += CORNER) if (all[k] != -1) { g.white = false; break; }
            g.count += n;
            filled += n;
        }
    }

    private int bare, bareSize, bareMove;
    private double softX, softY, softScale;
    private long softAt;
    private int softSame;
    private boolean mixAgain, mixing;
    private int soft, softName, softWide, softTall;  // How many goes are mixed first, and the picture they are mixed in.
    private boolean apart;  // The next piece begins a go of its own.

    /** Lays the small picture over all of the map. */
    private void mixed(Sheet s) {
        float edge = SPARE * Math.max(s.w, s.h), x0 = -edge, y0 = -edge, x1 = s.w + edge, y1 = s.h + edge;
        int w = Math.max(1, Math.round((x1 - x0) * wide / s.w / 3)), h = Math.max(1, Math.round((y1 - y0) * tall / s.h / 3));
        // The one from before does as long as it shows the same and reaches over the whole screen: then it only moves along.
        int same = 17;
        for (int i = s.softFrom; i < s.softTo; i++) {
            Step t = s.steps.get(i);
            same = same * 31 + System.identityHashCode(t.picture);
            same = same * 31 + s.at[(t.from + t.count / 2) * 4 * CORNER + 4];
        }
        long now = SystemClock.uptimeMillis();
        double by = s.softScale / softScale, dx = softX - s.softX;
        dx = (dx - Math.round(dx)) * s.softScale;
        double dy = (softY - s.softY) * s.softScale;
        float mx = s.w / 2, my = s.h / 2, a0 = (float) ((x0 - mx) * by + mx + dx), a1 = (float) ((x1 - mx) * by + mx + dx), b0 = (float) ((y0 - my) * by + my + dy), b1 = (float) ((y1 - my) * by + my + dy);
        mixAgain = softName == 0 || softWide != w || softTall != h || same != softSame || now - softAt > 1000 || a0 > 0 || b0 > 0 || a1 < s.w || b1 < s.h || by > 1.15;
        if (mixAgain) {
            softSame = same; softAt = now; softX = s.softX; softY = s.softY; softScale = s.softScale;
            a0 = x0; a1 = x1; b0 = y0; b1 = y1;
        }
        if (softName == 0 || softWide != w || softTall != h) {
            if (softName != 0) glDeleteTextures(1, new int[] {softName}, 0);
            softName = fresh();
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, softWide = w, softTall = h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
        }
        if (all.length < (filled + 1) * 4 * CORNER) all = Arrays.copyOf(all, 2 * all.length);
        for (int k = 0; k < 4; k++) {
            int i = (4 * filled + k) * CORNER, right = k & 1, below = k >> 1;
            all[i] = Float.floatToRawIntBits(right == 0 ? a0 : a1); all[i + 1] = Float.floatToRawIntBits(below == 0 ? b0 : b1);
            all[i + 2] = Float.floatToRawIntBits(right); all[i + 3] = Float.floatToRawIntBits(1 - below);
            all[i + 4] = 0xffffffff;
        }
        if (going == goes.size()) goes.add(new Go());
        Go g = goes.get(going++);
        g.name = softName; g.blend = true; g.over = false; g.white = true; g.filter = null; g.from = filled++; g.count = 1;
        apart = true;
    }

    private void ready() {
        int need = filled * 4 * CORNER;
        if (room < need) {
            room = need * 3 / 2;
            corners = ByteBuffer.allocateDirect(room * 4).order(ByteOrder.nativeOrder()).asIntBuffer();
        }
        corners.clear();
        corners.put(all, 0, need);
        corners.position(0);
        glVertexAttribPointer(0, 4, GL_FLOAT, false, CORNER * 4, corners);
        corners.position(4);
        glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, true, CORNER * 4, corners);
    }

    private void draw(Sheet s, int first, int last) {
        final float edge = mixing ? SPARE * Math.max(s.w, s.h) : 0;
        int program = 0, name = 0;
        boolean blend = false, over = false;
        float[] filter = null;
        glDisable(GL_BLEND);
        for (int i = first; i < last; i++) {
            Go g = goes.get(i);
            int wants = g.filter != null ? tinted : g.white ? bare : plain;  // Coloring each dot takes the chip a sixth of its time.
            if (wants != program || g.over != over) {
                boolean fresh = wants != program;
                if (fresh) {
                    glUseProgram(program = wants);
                    glUniform2f(wants == bare ? bareSize : wants == plain ? plainSize : tintedSize, 2 / (s.w + 2 * edge), 2 / (s.h + 2 * edge));
                }
                over = g.over;
                glUniform3f(wants == bare ? bareMove : wants == plain ? plainMove : tintedMove, over ? s.overX : edge, over ? s.overY : edge, over ? s.overBy : 1);
            }
            if (g.filter != null && g.filter != filter) {
                filter = g.filter;
                float[] f = filter;
                glUniformMatrix3fv(tintedBy, 1, false, new float[] {f[0], f[5], f[10], f[1], f[6], f[11], f[2], f[7], f[12]}, 0);
                glUniform3f(tintedPlus, f[4] / 255, f[9] / 255, f[14] / 255);
            }
            if (g.blend != blend) { blend = g.blend; if (blend) glEnable(GL_BLEND); else glDisable(GL_BLEND); }
            if (g.name != name) glBindTexture(GL_TEXTURE_2D, name = g.name);
            order.position(g.from * 6);
            glDrawElements(GL_TRIANGLES, g.count * 6, GL_UNSIGNED_SHORT, order);
        }
    }

    private static int fresh() {
        int[] name = new int[1];
        glGenTextures(1, name, 0);
        glBindTexture(GL_TEXTURE_2D, name[0]);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        return name[0];
    }

    private static final int LARGE = 100000, STRIP = 64;  // Bytes, and rows.

    /** A large picture on its way to the chip: copied by a thread of its own, then sent over a few rows at a time, between two drawings. */
    private static final class Parcel {
        final Bitmap of;
        final int version;
        long asked;
        ByteBuffer dots;
        boolean copied;
        int name, row;
        Parcel(Bitmap of, int version) { this.of = of; this.version = version; }
    }

    private final Object desk = new Object();
    private final WeakHashMap<Bitmap, Integer> there = new WeakHashMap<>();  // Which large pictures the chip has, and as they were when.
    private final List<Parcel> parcels = new ArrayList<>();
    private final List<ByteBuffer> buffers = new ArrayList<>();  // To be used again.
    private static final int ROOM = 1 << 20;
    private Thread copier;

    /** Whether the chip has this picture already. If not it is sent for: in one go, one of the map's held up everything for 20 ms. */
    boolean ready(Bitmap b) {
        if (b == null || b.isRecycled() || b.getByteCount() < LARGE || b.getByteCount() > ROOM || b.getConfig() != Bitmap.Config.ARGB_8888) return true;
        int version = b.getGenerationId();
        long now = SystemClock.uptimeMillis();
        synchronized (desk) {
            Integer had = there.get(b);
            if (had != null && had == version) return true;
            for (Parcel p : parcels) if (p.of == b && p.version == version) { p.asked = now; return false; }
            Parcel p = new Parcel(b, version);
            p.asked = now;
            parcels.add(p);
            if (copier == null) {
                copier = new Thread(this::copy, "copier");
                copier.setDaemon(true);
                copier.start();
            }
            desk.notifyAll();
        }
        return false;
    }

    private void copy() {
        // Made once, and without holding up the others: making room can take Android most of a second.
        for (int i = 0; i < 2; i++) {
            ByteBuffer room = ByteBuffer.allocateDirect(ROOM).order(ByteOrder.nativeOrder());
            synchronized (desk) { buffers.add(room); }
        }
        while (true) {
            Parcel p = null;
            ByteBuffer room;
            synchronized (desk) {
                while (true) {
                    if (!buffers.isEmpty()) for (Parcel q : parcels) if (q.dots == null) { p = q; break; }
                    if (p != null) break;
                    try { desk.wait(); } catch (InterruptedException e) { return; }
                }
                room = p.dots = buffers.remove(buffers.size() - 1);
            }
            boolean good;
            try {
                room.clear();
                p.of.copyPixelsToBuffer(room);
                good = p.of.getGenerationId() == p.version;
            } catch (RuntimeException e) { good = false; }  // Cleared away or used for another one meanwhile.
            synchronized (desk) { if (good) p.copied = true; else { parcels.remove(p); back(p); } }
        }
    }

    /** Its room can be used for another. */
    private void back(Parcel p) {
        if (p.dots == null) return;
        buffers.add(p.dots);
        p.dots = null;
        desk.notifyAll();
    }

    /** Sends what there is time for. */
    private void deliver(long until) {
        do {
            Parcel p = null;
            long now = SystemClock.uptimeMillis();
            synchronized (desk) {
                for (Iterator<Parcel> it = parcels.iterator(); it.hasNext(); ) {
                    Parcel q = it.next();
                    if (now - q.asked > 700 && (q.copied || q.dots == null)) {  // Out of view again.
                        it.remove();
                        if (q.name != 0) glDeleteTextures(1, new int[] {q.name}, 0);
                        back(q);
                    } else if (p == null && q.copied) p = q;
                }
            }
            if (p == null) return;
            int w = p.of.getWidth(), h = p.of.getHeight(), rows = Math.min(STRIP, h - p.row);
            if (p.name == 0) {
                p.name = fresh();
                glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
            } else glBindTexture(GL_TEXTURE_2D, p.name);
            p.dots.position(p.row * w * 4);
            glTexSubImage2D(GL_TEXTURE_2D, 0, 0, p.row, w, rows, GL_RGBA, GL_UNSIGNED_BYTE, p.dots);
            p.row += rows;
            if (p.row < h) continue;
            Held had = held.remove(p.of);
            if (had != null) drop(had);
            Held n = new Held(p.of, gone);
            n.name = p.name; n.version = p.version; n.used = drawings; n.kb = w * h / 256;
            held.put(p.of, n);
            heldKb += n.kb;
            synchronized (desk) { parcels.remove(p); back(p); there.put(p.of, p.version); }
        } while (System.nanoTime() < until);
    }

    /** What the chip has of this picture. It is sent over if it is new or has changed. */
    private Held hold(Bitmap b, boolean faint) {
        if (b == null || b.isRecycled()) return null;
        Held h = held.get(b);
        int version = b.getGenerationId();
        if (h != null) {
            h.used = drawings;
            if (version == h.version) return h;
        }
        // Large ones that are only beginning to show come by and by: all at once they would hold up the map for a tenth of a second.
        if (faint && spent > SPARE_NS && b.getByteCount() > 100000) return null;
        long begun = System.nanoTime();
        sent++;
        try {
            if (h == null) {
                h = new Held(b, gone);
                h.used = drawings;
                if (!place(b, h)) {
                    h.name = fresh();
                    h.kb = b.getByteCount() / 1024;
                    GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0);
                    heldKb += h.kb;
                }
                held.put(b, h);
            } else {
                glBindTexture(GL_TEXTURE_2D, h.name);
                GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, h.paged ? Math.round(h.u * PAGE) : 0, h.paged ? Math.round(h.v * PAGE) : 0, b);
            }
        } catch (IllegalArgumentException e) {  // Cleared away this very moment.
            held.remove(b);
            drop(h);
            return null;
        }
        h.version = version;
        if (b.getByteCount() >= LARGE) synchronized (desk) { there.put(b, version); }
        begun = System.nanoTime() - begun;
        sending += begun;
        spent += begun;
        return h;
    }

    /** Puts a small picture on a page, a pixel away from its neighbors. */
    private boolean place(Bitmap b, Held h) {
        int bw = b.getWidth(), bh = b.getHeight();
        if (bw < 8 || bw == Overlay.SIDE && bh == Overlay.SIDE || bw > SMALL_WIDE || bh > SMALL_TALL || b.getConfig() != Bitmap.Config.ARGB_8888) return false;
        for (int i = 0; ; i++) {
            if (i == pages.size()) {
                if (i == PAGES) { crammed = true; return false; }
                Page p = new Page();
                p.name = fresh();
                glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, PAGE, PAGE, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
                erase(p);
                pages.add(p);
            }
            Page p = pages.get(i);
            int[] in = null;  // A row: its top, its height, and how much of it is used.
            for (int[] row : p.rows) if (row[1] >= bh + 1 && row[1] <= (bh + 1) * 3 / 2 + 4 && row[2] + bw + 1 <= PAGE && (in == null || row[1] < in[1])) in = row;
            if (in == null) {
                int high = Math.min((bh + 4) / 4 * 4, PAGE);
                if (p.below + high > PAGE) continue;
                p.rows.add(in = new int[] {p.below, high, 0});
                p.below += high;
            }
            glBindTexture(GL_TEXTURE_2D, p.name);
            GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, in[2], in[0], b);
            h.name = p.name; h.paged = true;
            h.u = (float) in[2] / PAGE; h.v = (float) in[0] / PAGE;
            h.wide = (float) bw / PAGE; h.tall = (float) bh / PAGE;
            in[2] += bw + 1;
            return true;
        }
    }

    private void erase(Page p) {
        glBindFramebuffer(GL_FRAMEBUFFER, eraser);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, p.name, 0);
        glClearColor(0, 0, 0, 0);
        glClear(GL_COLOR_BUFFER_BIT);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, 0, 0);
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
    }

    /** Begins the pages anew. What is still needed comes back by itself. */
    private void clean() {
        crammed = false;
        for (Iterator<Held> it = held.values().iterator(); it.hasNext(); ) { Held h = it.next(); if (h != null && h.paged) it.remove(); }
        for (Page p : pages) { p.rows.clear(); p.below = 0; erase(p); }
        if (Pace.TELLING) Log.i("FlightFrame", "gpu: pages begun anew");
    }

    private void drop(Held h) {
        if (h.used < 0) return;
        h.used = -1;
        Bitmap b = h.get();
        if (b != null) synchronized (desk) { there.remove(b); }
        if (h.paged || h.name == 0) return;  // Its place on the page stays empty until they are begun anew.
        heldKb -= h.kb;
        glDeleteTextures(1, new int[] {h.name}, 0);
    }

    /** Forgets pictures that haven't been drawn for a while, or all but those in this drawing if that isn't enough. */
    private void tidy() {
        for (int old = OLD_DRAWINGS; old >= 0 && heldKb > ROOM_KB; old -= OLD_DRAWINGS) forget(old);
    }

    private void forget(int old) {
        for (Iterator<Held> it = held.values().iterator(); it.hasNext(); ) {
            Held h = it.next();
            if (h == null || h.paged || h.used >= drawings - old) continue;
            it.remove();
            drop(h);
        }
    }

    private volatile boolean resting;

    /** Nobody has moved the map for a while: with the next drawing the chip forgets what isn't on it. */
    void rest() { resting = true; }

    // How many it draws, for the log.
    private final Pace pace = new Pace("gpu");

    private void tell(boolean moving) {
        if (!Pace.TELLING || !pace.at(moving)) return;
        int n = pace.all();
        pace.tell(heldKb / 1024 + " MB, " + going + " goes, " + filled + " pieces; for one: noting " + noted / 1000000 / Math.max(1, sheetsMade) + " ms, sending " + sending / 1000000 / n + ", drawing " + playing / 1000000 / n + "; sent " + sent + "; worst " + worstNoted / 1000000 + " and " + worstSent / 1000000);
        worstNoted = worstSent = 0;
        noted = sending = playing = 0;
        sheetsMade = sent = 0;
        // How often each pixel is painted: once for each whole screen.
        StringBuilder by = new StringBuilder("gpu: screens painted");
        for (int i = 0; i < going; i++) {
            Go g = goes.get(i);
            float area = 0;
            for (int k = g.from; k < g.from + g.count; k++) {
                float[] x = new float[4], y = new float[4];
                for (int j = 0; j < 4; j++) {
                    x[j] = Math.max(0, Math.min(1280, Float.intBitsToFloat(all[(4 * k + j) * CORNER])));
                    y[j] = Math.max(0, Math.min(800, Float.intBitsToFloat(all[(4 * k + j) * CORNER + 1])));
                }
                area += Math.abs((x[3] - x[0]) * (y[2] - y[1]) - (x[2] - x[1]) * (y[3] - y[0])) / 2;
            }
            if (area > 20000) by.append(String.format(java.util.Locale.US, " %.2f%s%s", area / 1280 / 800, g.blend ? "b" : "", g.filter != null ? "t" : ""));
        }
        Log.i("FlightFrame", by.toString());
    }

    /** Counts how evenly the map is drawn while it moves, for the log. */
    static final class Pace {
        static final boolean TELLING = Props.number(SWITCH) > 1;
        private final String who;
        private final long[] gaps = new long[600];
        private int told, drawn;
        private long lastAt, toldAt;
        private boolean moved;

        Pace(String who) { this.who = who; }

        /** Whether it is time to tell. */
        boolean at(boolean moving) {
            long now = SystemClock.uptimeMillis();
            if (moving && moved && told < gaps.length) gaps[told++] = now - lastAt;  // The time between two swipes doesn't count.
            moved = moving;
            lastAt = now;
            drawn++;
            return now - toldAt >= 3000 && told > 0;
        }

        int all() { return drawn; }

        void tell(String more) {
            Arrays.sort(gaps, 0, told);
            long sum = 0;
            int late = 0;
            for (int i = 0; i < told; i++) { sum += gaps[i]; if (gaps[i] > 45) late++; }
            Log.i("FlightFrame", who + ": moving " + told * 1000 / Math.max(1, sum) + " a second, gaps " + gaps[told / 2] + "/" + gaps[told * 9 / 10] + "/" + gaps[told - 1] + " ms of " + told + ", late " + late + "; " + more);
            toldAt = lastAt;
            told = drawn = 0;
        }
    }
}
