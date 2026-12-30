package com.flightframe;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.util.Log;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Paints the map's small pictures, such as aircraft and names, beside the main thread. While the map moves dozens of them
 * can be needed at once, and on a weak frame each one painted in between two drawings is a hitch. Until one is ready the
 * map shows the last one, or nothing. All but the painting itself happens on the main thread.
 */
final class Easel {
    interface Work { Bitmap[] paint(); }
    interface Done { void take(Bitmap[] made); }

    private static final class Job { volatile long askedAt; }

    private static final int OLD_MS = 1500;  // Not asked for again for this long: the map has moved on.

    private final Map<String, Job> asked = new HashMap<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor(beside("pictures"));
    private final Runnable ready;
    private boolean closed;

    Easel(Runnable ready) { this.ready = ready; }

    /** Call it at every drawing that misses this picture: one that nobody asks for any more is left out. */
    void ask(final String key, final Work work, final Done done) {
        if (closed) return;
        Job have = asked.get(key);
        if (have != null) { have.askedAt = SystemClock.uptimeMillis(); return; }
        final Job job = new Job();
        job.askedAt = SystemClock.uptimeMillis();
        asked.put(key, job);
        worker.execute(() -> {
            Bitmap[] made = null;
            boolean failed = false;
            if (SystemClock.uptimeMillis() - job.askedAt < OLD_MS) try {
                made = work.paint();
            } catch (RuntimeException e) {
                Log.w("FlightFrame", "picture " + key, e);
                failed = true;
            } catch (OutOfMemoryError e) {
                Log.w("FlightFrame", "no memory for a picture");
            }
            if (failed) return;  // Stays asked for, so that it isn't tried over and over.
            final Bitmap[] got = made;
            main.post(() -> {
                asked.remove(key);
                if (closed) return;
                if (got != null) done.take(got);
                ready.run();
            });
        });
    }

    void close() { closed = true; worker.shutdownNow(); }

    /** For threads that work beside the map: they give way to it, but aren't held back as much as those that may take their time. */
    static ThreadFactory beside(final String name) {
        return r -> new Thread(() -> {
            Process.setThreadPriority(5);
            r.run();
        }, name);
    }
}
