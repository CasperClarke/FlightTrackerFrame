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
 * On trial: only with "adb shell setprop debug.flightframe.gpu 1", until the frame or the app is started again without it.
 * With 2 it also writes to the log how many it draws.
 */
final class Ground extends GLSurfaceView implements GLSurfaceView.Renderer {
    private static final String SWITCH = "debug.flightframe.gpu";
    static boolean wanted() { long n = Props.number(SWITCH); return n == 1 || n == 2; }  // 2: with how it does in the log. 3: the same for the old way.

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

        private void round(float x, float y, float hw, float hh, float r, Paint paint) {
            if (paint.getAlpha() == 0) return;
            // A little rounded, so that a zoom doesn't take a new picture at every step.
            float by = unit * (float) Math.hypot(a, b), stroke = paint.getStyle() == Paint.Style.FILL ? 0 : paint.getStrokeWidth();
            boolean circle = hw == hh && hw == r;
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
            piece(b, true, null, x - kx, y - ky, x + kx, y - ky, x - kx, y + ky, x + kx, y + ky, 0, 0, 1, 1, tone(paint.getColor()));
        }

        @Override public void drawLine(float x0, float y0, float x1, float y1, Paint paint) {
            float dx = x1 - x0, dy = y1 - y0, len = (float) Math.hypot(dx, dy), wide = paint.getStrokeWidth();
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
    static void soft(Canvas c, boolean on) {
        if (!is(c)) return;
        Notes n = (Notes) c;
        if (on) n.sheet.softFrom = n.sheet.used; else n.sheet.softTo = n.sheet.used;
        n.cut = true;
    }

    static boolean is(Canvas c) { return c instanceof Notes; }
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
    private static final class Go { int name, from, count; boolean blend, over; float[] filter; }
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
        while (gone.poll() != null) { }
        try {
            plain = program("void main() { gl_FragColor = texture2D(picture, spot) * tint; }");
            tinted = program("uniform mat3 by; uniform vec3 plus; void main() { vec4 c = texture2D(picture, spot) * tint; float a = max(c.a, 0.004);"
                    + "gl_FragColor = vec4(clamp(by * (c.rgb / a) + plus, 0.0, 1.0) * c.a, c.a); }");
        } catch (IllegalStateException e) {
            Log.w("FlightFrame", "graphics chip: " + e.getMessage());
            broken = true;
            post(failed);
            return;
        }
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
        if (soft > 1) {
            glBindFramebuffer(GL_FRAMEBUFFER, eraser);
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, softName, 0);
            glViewport(0, 0, softWide, softTall);
            glClearColor(0, 0, 0, 0);
            glClear(GL_COLOR_BUFFER_BIT);
            draw(s, 0, soft);
            glBindFramebuffer(GL_FRAMEBUFFER, 0);
        }
        glViewport(0, 0, wide, tall);
        int back = s == null ? 0xff000000 : s.back;
        glClearColor((back >> 16 & 255) / 255f, (back >> 8 & 255) / 255f, (back & 255) / 255f, 1);
        glClear(GL_COLOR_BUFFER_BIT);
        if (filled > 0) draw(s, soft > 1 ? soft : 0, going);
        if (heldKb > ROOM_KB) tidy();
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
                g.name = h.name; g.blend = step.blend; g.over = over; g.filter = step.filter; g.from = filled; g.count = 0;
            }
            g.count += n;
            filled += n;
        }
    }

    private int soft, softName, softWide, softTall;  // How many goes are mixed first, and the picture they are mixed in.
    private boolean apart;  // The next piece begins a go of its own.

    /** Lays the small picture over all of the map. */
    private void mixed(Sheet s) {
        int w = Math.max(1, wide * 2 / 5), h = Math.max(1, tall * 2 / 5);
        if (softName == 0 || softWide != w || softTall != h) {
            if (softName != 0) glDeleteTextures(1, new int[] {softName}, 0);
            softName = fresh();
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, softWide = w, softTall = h, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
        }
        if (all.length < (filled + 1) * 4 * CORNER) all = Arrays.copyOf(all, 2 * all.length);
        for (int k = 0; k < 4; k++) {
            int i = (4 * filled + k) * CORNER, right = k & 1, below = k >> 1;
            all[i] = Float.floatToRawIntBits(right * s.w); all[i + 1] = Float.floatToRawIntBits(below * s.h);
            all[i + 2] = Float.floatToRawIntBits(right); all[i + 3] = Float.floatToRawIntBits(1 - below);
            all[i + 4] = 0xffffffff;
        }
        if (going == goes.size()) goes.add(new Go());
        Go g = goes.get(going++);
        g.name = softName; g.blend = true; g.over = false; g.filter = null; g.from = filled++; g.count = 1;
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
        int program = 0, name = 0;
        boolean blend = false, over = false;
        float[] filter = null;
        glDisable(GL_BLEND);
        for (int i = first; i < last; i++) {
            Go g = goes.get(i);
            int wants = g.filter == null ? plain : tinted;
            if (wants != program || g.over != over) {
                boolean fresh = wants != program;
                if (fresh) {
                    glUseProgram(program = wants);
                    glUniform2f(wants == plain ? plainSize : tintedSize, 2 / s.w, 2 / s.h);
                }
                over = g.over;
                glUniform3f(wants == plain ? plainMove : tintedMove, over ? s.overX : 0, over ? s.overY : 0, over ? s.overBy : 1);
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
        begun = System.nanoTime() - begun;
        sending += begun;
        spent += begun;
        return h;
    }

    /** Puts a small picture on a page, a pixel away from its neighbors. */
    private boolean place(Bitmap b, Held h) {
        int bw = b.getWidth(), bh = b.getHeight();
        if (bw < 8 || bw > SMALL_WIDE || bh > SMALL_TALL || b.getConfig() != Bitmap.Config.ARGB_8888) return false;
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
        if (h.paged || h.name == 0) return;  // Its place on the page stays empty until they are begun anew.
        heldKb -= h.kb;
        glDeleteTextures(1, new int[] {h.name}, 0);
    }

    /** Forgets pictures that haven't been drawn for a while, or all but those in this drawing if that isn't enough. */
    private void tidy() {
        for (int old = OLD_DRAWINGS; old >= 0 && heldKb > ROOM_KB; old -= OLD_DRAWINGS) {
            for (Iterator<Held> it = held.values().iterator(); it.hasNext(); ) {
                Held h = it.next();
                if (h == null || h.paged || h.used >= drawings - old) continue;
                it.remove();
                drop(h);
            }
        }
    }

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
            for (int i = 0; i < told; i++) sum += gaps[i];
            Log.i("FlightFrame", who + ": moving " + told * 1000 / Math.max(1, sum) + " a second, gaps " + gaps[told / 2] + "/" + gaps[told * 9 / 10] + "/" + gaps[told - 1] + " ms of " + told + "; " + more);
            toldAt = lastAt;
            told = drawn = 0;
        }
    }
}
