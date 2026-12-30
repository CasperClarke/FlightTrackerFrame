package com.flightframe;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.security.SecureRandom;
import java.util.Calendar;

/**
 * When a frame looks for new files by itself. Each has its own moment between 2 and 5 AM, drawn once and kept, so that
 * the frames don't all ask at the same time. The app and the liveries are never due together on one frame.
 */
final class Overnight {
    private static final long MINUTE = 60000L, HOUR = 60 * MINUTE, DAY = 24 * HOUR;
    private static final int FROM = 2, UNTIL = 5;
    static final int SPREAD = 150;  // Minutes. Leaves the last half hour for a frame in use at its moment, or a second try.
    private static final SecureRandom random = new SecureRandom();
    private static final long started = SystemClock.elapsedRealtime();

    /** Minutes after 2 AM. */
    static int slot(Context c, boolean app) {
        SharedPreferences s = c.getSharedPreferences("overnight", Context.MODE_PRIVATE);
        int at = s.getInt("slot", -1);
        if (at < 0 || at >= SPREAD) {
            at = random.nextInt(SPREAD);
            s.edit().putInt("slot", at).apply();
        }
        return app ? (at + SPREAD / 2) % SPREAD : at;
    }

    /** checked is when it last looked. A frame that is always off at night looks after three days instead. */
    static boolean due(Context c, long checked, boolean app) {
        int slot = slot(c, app);
        // After a power cut a whole neighborhood of frames starts at once: up to half an hour apart.
        if (SystemClock.elapsedRealtime() - started < slot / 5 * MINUTE) return false;
        Calendar now = Calendar.getInstance();
        int hour = now.get(Calendar.HOUR_OF_DAY), minute = (hour - FROM) * 60 + now.get(Calendar.MINUTE);
        long time = now.getTimeInMillis();
        if (Math.abs(time - checked) > 3 * DAY) return true;
        if (hour < FROM || hour >= UNTIL || minute < slot) return false;
        // Once a night. A look in the evening, by hand say, doesn't count: something may have come out since.
        now.set(Calendar.HOUR_OF_DAY, FROM);
        now.set(Calendar.MINUTE, 0);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);
        return checked < now.getTimeInMillis() || checked > time;
    }

    /** When to try again if this look comes to nothing: 20 to 60 minutes from now. After an outage, too, they spread out. */
    static long again() { return SystemClock.elapsedRealtime() + 20 * MINUTE + random.nextInt((int) (40 * MINUTE)); }

    private Overnight() {}
}
