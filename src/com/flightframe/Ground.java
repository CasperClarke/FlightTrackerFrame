package com.flightframe;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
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
import java.util.List;
import java.util.WeakHashMap;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

import static android.opengl.GLES20.*;

/**
 * The map below everything else, drawn by the graphics chip itself. MapView draws it as ever, but onto a sheet that only
 * notes down which picture goes where. A thread of its own then has the chip draw what is on the sheet, in few steps.
 *
 * On trial: only with "adb shell setprop debug.flightframe.gpu 1", until the frame or the app is started again without it.
 * With 2 it also writes to the log how many it draws.
 */
final class Ground extends GLSurfaceView implements GLSurfaceView.Renderer {
    private static final String SWITCH = "debug.flightframe.gpu";
    static boolean wanted() { return Props.number(SWITCH) > 0; }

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
    }

    /** Takes down what is drawn on it. Only what the map needs: anything else drawn on it is lost. */
    private static final class Notes extends Canvas {
        Sheet sheet;
        boolean solid;

        @Override public boolean isHardwareAccelerated() { return true; }

        /** It covers all that was drawn before. */
        @Override public void drawColor(int color) {
            sheet.used = sheet.corners = 0;
            sheet.back = color;
        }

        private Step step(Bitmap b, boolean blend, ColorFilter filter) {
            float[] f = World.numbers(filter);
            Step s = sheet.used > 0 ? sheet.steps.get(sheet.used - 1) : null;
            if (s != null && s.picture == b && s.blend == blend && s.filter == f) return s;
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

        /** color: as Android has it. The chip wants the bytes the other way round, and the color already as faint as it is to be. */
        private void corner(float x, float y, float u, float v, int color) {
            int[] at = sheet.at;
            int i = sheet.corners++ * CORNER, a = color >>> 24;
            at[i] = Float.floatToRawIntBits(x);
            at[i + 1] = Float.floatToRawIntBits(y);
            at[i + 2] = Float.floatToRawIntBits(u);
            at[i + 3] = Float.floatToRawIntBits(v);
            at[i + 4] = a << 24 | (color & 255) * a / 255 << 16 | (color >> 8 & 255) * a / 255 << 8 | (color >> 16 & 255) * a / 255;
        }

        private static boolean gone(Bitmap b) { return b == null || b.isRecycled(); }

        @Override public void drawBitmap(Bitmap b, Rect part, RectF to, Paint paint) {
            int a = paint == null ? 255 : paint.getAlpha(), color = a << 24 | 0xffffff;
            if (gone(b) || a == 0 || to.left >= sheet.w || to.top >= sheet.h || to.right <= 0 || to.bottom <= 0 || full()) return;
            Step s = step(b, a < 255 || !solid && b.hasAlpha(), paint == null ? null : paint.getColorFilter());
            // Half a pixel in: what is beside the part must not shine through at its edges.
            float w = b.getWidth(), h = b.getHeight();
            float u0 = part == null ? 0 : (part.left + 0.5f) / w, u1 = part == null ? 1 : (part.right - 0.5f) / w;
            float v0 = part == null ? 0 : (part.top + 0.5f) / h, v1 = part == null ? 1 : (part.bottom - 0.5f) / h;
            corner(to.left, to.top, u0, v0, color);
            corner(to.right, to.top, u1, v0, color);
            corner(to.left, to.bottom, u0, v1, color);
            corner(to.right, to.bottom, u1, v1, color);
            s.count++;
        }

        @Override public void drawBitmapMesh(Bitmap b, int wide, int tall, float[] at, int offset, int[] colors, int colorOffset, Paint paint) {
            int a = paint == null ? 255 : paint.getAlpha(), all = (wide + 1) * (tall + 1);
            if (gone(b) || a == 0) return;
            boolean faint = a < 255;
            int most = colors == null ? 255 : 0;
            if (colors != null) for (int i = 0; i < all; i++) { int one = colors[colorOffset + i] >>> 24; faint |= one < 255; most = Math.max(most, one); }
            if (most == 0) return;
            Step s = step(b, faint || !solid && b.hasAlpha(), paint == null ? null : paint.getColorFilter());
            for (int j = 0; j < tall; j++) for (int i = 0; i < wide; i++) {
                int first = j * (wide + 1) + i;
                float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
                for (int k = 0; k < 4; k++) {
                    int n = offset + 2 * (first + (k & 1) + (k >> 1) * (wide + 1));
                    x0 = Math.min(x0, at[n]); x1 = Math.max(x1, at[n]); y0 = Math.min(y0, at[n + 1]); y1 = Math.max(y1, at[n + 1]);
                }
                if (x0 >= sheet.w || y0 >= sheet.h || x1 <= 0 || y1 <= 0 || full()) continue;
                for (int k = 0; k < 4; k++) {
                    int n = first + (k & 1) + (k >> 1) * (wide + 1), color = colors == null ? 0xffffffff : colors[colorOffset + n];
                    if (a < 255) color = (color >>> 24) * a / 255 << 24 | color & 0xffffff;
                    corner(at[offset + 2 * n], at[offset + 2 * n + 1], (float) (i + (k & 1)) / wide, (float) (j + (k >> 1)) / tall, color);
                }
                s.count++;
            }
        }
    }

    // ---------------------------------------------------------------- the map's side

    private final Notes notes = new Notes();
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

    /** An empty sheet for a map of this size. */
    Canvas begin(float w, float h) {
        synchronized (sheets) { for (Sheet s : sheets) if (s != waiting && s != drawing) { notes.sheet = s; break; } }
        notes.sheet.w = w;
        notes.sheet.h = h;
        notes.drawColor(0xff000000);
        return notes;
    }

    void end() {
        Sheet s = notes.sheet;
        for (int i = s.used; i < s.steps.size() && s.steps.get(i).picture != null; i++) s.steps.get(i).picture = null;  // Not kept from being cleared away.
        synchronized (sheets) { waiting = s; }
        requestRender();
    }

    /** Whether the pictures that follow cover what is below them, whatever Android was told about them. */
    static void solid(Canvas c, boolean on) { if (c instanceof Notes) ((Notes) c).solid = on; }

    // ---------------------------------------------------------------- the thread that draws

    private static final class Held extends WeakReference<Bitmap> {
        final int name, kb;
        int version;
        long used;
        Held(Bitmap b, ReferenceQueue<Bitmap> gone, int name) { super(b, gone); this.name = name; kb = b.getByteCount() / 1024; }
    }

    private final WeakHashMap<Bitmap, Held> held = new WeakHashMap<>();  // What the chip has. Bitmaps are only the same if they are the same one.
    private final ReferenceQueue<Bitmap> gone = new ReferenceQueue<>();
    private int heldKb, wide, tall, plain, tinted, plainSize, tintedSize, tintedBy, tintedPlus, room;
    private long drawings;
    private IntBuffer corners;
    private ShortBuffer order;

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
        glAttachShader(p, shader(GL_VERTEX_SHADER, "attribute vec4 at; attribute vec4 tone; uniform vec2 size; varying vec2 spot; varying lowp vec4 tint;"
                + "void main() { spot = at.zw; tint = tone; gl_Position = vec4(at.x * size.x - 1.0, 1.0 - at.y * size.y, 0.0, 1.0); }"));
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
        glViewport(0, 0, wide, tall);
        int back = s == null ? 0xff000000 : s.back;
        glClearColor((back >> 16 & 255) / 255f, (back >> 8 & 255) / 255f, (back & 255) / 255f, 1);
        glClear(GL_COLOR_BUFFER_BIT);
        if (s == null || s.corners == 0) return;
        drawings++;
        for (Object h; (h = gone.poll()) != null; ) { drop((Held) h); }
        if (room < s.corners * CORNER) {
            room = Math.max(4096, s.corners * CORNER * 3 / 2);
            corners = ByteBuffer.allocateDirect(room * 4).order(ByteOrder.nativeOrder()).asIntBuffer();
        }
        corners.clear();
        corners.put(s.at, 0, s.corners * CORNER);
        corners.position(0);
        glVertexAttribPointer(0, 4, GL_FLOAT, false, CORNER * 4, corners);
        corners.position(4);
        glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, true, CORNER * 4, corners);
        int program = 0;
        boolean blend = false;
        float[] filter = null;
        glDisable(GL_BLEND);
        for (int i = 0; i < s.used; i++) {
            Step step = s.steps.get(i);
            if (step.count == 0 || !show(step.picture)) continue;
            int wants = step.filter == null ? plain : tinted;
            if (wants != program) {
                glUseProgram(program = wants);
                glUniform2f(wants == plain ? plainSize : tintedSize, 2 / s.w, 2 / s.h);
            }
            if (step.filter != null && step.filter != filter) {
                filter = step.filter;
                float[] f = filter;
                glUniformMatrix3fv(tintedBy, 1, false, new float[] {f[0], f[5], f[10], f[1], f[6], f[11], f[2], f[7], f[12]}, 0);
                glUniform3f(tintedPlus, f[4] / 255, f[9] / 255, f[14] / 255);
            }
            if (step.blend != blend) { blend = step.blend; if (blend) glEnable(GL_BLEND); else glDisable(GL_BLEND); }
            order.position(step.from * 6);
            glDrawElements(GL_TRIANGLES, step.count * 6, GL_UNSIGNED_SHORT, order);
        }
        if (heldKb > ROOM_KB) tidy();
        tell();
    }

    /** Has the chip use this picture, sending it over if it is new or has changed. */
    private boolean show(Bitmap b) {
        if (b == null || b.isRecycled()) return false;
        Held h = held.get(b);
        boolean fresh = h == null;
        if (fresh) {
            int[] name = new int[1];
            glGenTextures(1, name, 0);
            held.put(b, h = new Held(b, gone, name[0]));
            heldKb += h.kb;
        }
        glBindTexture(GL_TEXTURE_2D, h.name);
        h.used = drawings;
        int version = b.getGenerationId();
        if (!fresh && version == h.version) return true;
        h.version = version;
        try {
            if (fresh) {
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
                glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
                GLUtils.texImage2D(GL_TEXTURE_2D, 0, b, 0);
            } else GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, 0, 0, b);
        } catch (IllegalArgumentException e) {  // Cleared away this very moment.
            held.remove(b);
            drop(h);
            return false;
        }
        return true;
    }

    private void drop(Held h) {
        if (h.used < 0) return;
        h.used = -1;
        heldKb -= h.kb;
        glDeleteTextures(1, new int[] {h.name}, 0);
    }

    /** Forgets pictures that haven't been drawn for a while, or all but those in this drawing if that isn't enough. */
    private void tidy() {
        for (int old = OLD_DRAWINGS; old >= 0 && heldKb > ROOM_KB; old -= OLD_DRAWINGS) {
            for (java.util.Iterator<Held> all = held.values().iterator(); all.hasNext(); ) {
                Held h = all.next();
                if (h == null || h.used >= drawings - old) continue;
                all.remove();
                drop(h);
            }
        }
    }

    // How many it draws, for the log.
    private final boolean telling = Props.number(SWITCH) > 1;
    private final long[] gaps = new long[600];
    private int told;
    private long lastAt, toldAt;

    private void tell() {
        if (!telling) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastAt < 1000 && told < gaps.length) gaps[told++] = now - lastAt;
        lastAt = now;
        if (now - toldAt < 3000 || told == 0) return;
        Arrays.sort(gaps, 0, told);
        Log.i("FlightFrame", "gpu: " + told * 1000 / Math.max(1, now - toldAt) + " a second, gaps " + gaps[told / 2] + "/" + gaps[told * 9 / 10] + "/" + gaps[told - 1] + " ms, " + heldKb / 1024 + " MB");
        toldAt = now;
        told = 0;
    }
}
