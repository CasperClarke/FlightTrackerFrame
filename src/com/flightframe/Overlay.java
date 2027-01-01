package com.flightframe;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Picture;
import android.graphics.PorterDuff;
import android.os.Process;
import android.util.Log;
import java.nio.IntBuffer;

/**
 * The clock, the buttons and the cards as pictures for the graphics chip, which lays them over the map itself. In Android's own
 * window they would cost far more: Android lays all of that over the map each time, a million pixels, and nearly all of them are empty.
 * What to paint is taken down on the main thread. The painting itself is done on a thread of its own, and only the parts that changed are new.
 */
final class Overlay {
    /** A part of the screen with something on it. Never changed again: a change makes a new one. All in pixels. */
    static final class Part {
        Bitmap picture;
        int x, y, left, top, right, bottom;  // Where it belongs, and which part of the picture isn't empty.
        long sum;
    }

    static final int SIDE = 160;
    private final Runnable changed;
    private final Object lock = new Object();
    private Picture next;
    private int wide, tall, upTo;
    private Thread painter;
    volatile Part[] parts = {};
    volatile int painted;  // The newest that is in them.
    private int shown;

    Overlay(Runnable changed) { this.changed = changed; }

    /** Paints this as soon as it can, and says which one it is. Of several that come quickly only the last one is painted. upTo: only what is above this has changed, or 0. */
    int show(Picture p, int wide, int tall, int upTo) {
        synchronized (lock) {
            this.upTo = next == null ? upTo : upTo == 0 || this.upTo == 0 ? 0 : Math.max(upTo, this.upTo);
            next = p; this.wide = wide; this.tall = tall;
            if (painter == null) {
                painter = new Thread(this::work, "board");
                painter.setDaemon(true);
                painter.start();
            }
            lock.notifyAll();
            return ++shown;
        }
    }

    private void work() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT + 1);
        Bitmap row = null;
        IntBuffer dots = null;
        while (true) {
            Picture p;
            int w, h, to, number;
            synchronized (lock) {
                while (next == null) try { lock.wait(); } catch (InterruptedException e) { return; }
                p = next; w = wide; h = tall; number = shown;
                to = upTo > 0 ? Math.min(h, (upTo + SIDE - 1) / SIDE * SIDE) : h;
                next = null;
            }
            try {
                if (row == null || row.getWidth() != w || h != high) {
                    row = Bitmap.createBitmap(w, SIDE, Bitmap.Config.ARGB_8888);
                    dots = IntBuffer.allocate(w * SIDE);
                    parts = new Part[] {};
                    high = to = h;
                }
                boolean made = cut(p, row, dots, w, h, to);
                painted = number;
                if (made) changed.run();
            } catch (OutOfMemoryError e) {
                Log.w("FlightFrame", "board: " + e);
                row = null;
                dots = null;
            }
        }
    }

    private int high;  // The screen the parts are for. Only the painter's.

    /**
     * Paints what is above to, one row of parts after the other, as all of the screen and its dots would take 8 MB. Keeps the parts that are
     * as they were. Returns whether any are new or gone.
     */
    private boolean cut(Picture all, Bitmap row, IntBuffer into, int w, int h, int to) {
        Part[] old = parts, now = new Part[((w + SIDE - 1) / SIDE) * ((h + SIDE - 1) / SIDE)];
        int[] dots = into.array();
        int n = 0, made = 0;
        for (Part q : old) if (q.y >= to) now[n++] = q;
        for (int y0 = 0; y0 < to; y0 += SIDE) for (int x0 = 0; x0 < w; x0 += SIDE) {
            if (x0 == 0) {
                Canvas c = new Canvas(row);
                c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
                c.translate(0, -y0);
                all.draw(c);
                into.rewind();
                row.copyPixelsToBuffer(into);  // As they are kept: turning them into colors takes longer than all the rest.
            }
            int x1 = Math.min(w, x0 + SIDE), y1 = Math.min(h, y0 + SIDE), left = x1, right = x0, top = y1, bottom = y0;
            long sum = 7;
            for (int y = y0; y < y1; y++) for (int i = (y - y0) * w + x0, x = x0; x < x1; x++, i++) {
                int d = dots[i];
                if (d == 0) continue;
                if (x < left) left = x;
                if (x >= right) right = x + 1;
                if (y < top) top = y;
                bottom = y + 1;
                sum = (sum * 1000003 ^ d) * 31 + i;  // i: where in its row of parts.
            }
            if (right <= left) continue;
            Part p = null;
            for (Part q : old) if (q.x == x0 && q.y == y0 && q.sum == sum) { p = q; break; }
            if (p == null) {
                p = new Part();
                p.x = x0; p.y = y0; p.sum = sum;
                p.left = left - x0; p.top = top - y0; p.right = right - x0; p.bottom = bottom - y0;
                p.picture = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
                new Canvas(p.picture).drawBitmap(row, -x0, 0, null);
                made++;
            }
            now[n++] = p;
        }
        if (made == 0 && n == old.length) return false;
        parts = java.util.Arrays.copyOf(now, n);
        return true;
    }
}
