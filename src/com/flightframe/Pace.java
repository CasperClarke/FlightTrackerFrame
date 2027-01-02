package com.flightframe;

import java.util.Arrays;

/**
 * When Open Waters may be asked for ships. It allows one connection 20 such questions a minute, all devices there together, and who goes on asking when it refuses is kept out for longer
 * and longer, up to a day. So a frame asks 4 times a minute, and 6 times when somebody waits for the answer: three frames that start together fit, and four that are running.
 * Times are elapsed milliseconds.
 */
final class Pace {
    static final long MINUTE = 60000, SLOW = 15000, QUICK = 4000, DAY = 24 * 60 * MINUTE, APART = 20000;
    static final int MOST = 6;  // In a minute.

    private final long[] last = new long[MOST];  // When the last ones were answered, the oldest at "at".
    private int at;
    private long rest, until = Long.MIN_VALUE;

    Pace() { Arrays.fill(last, -DAY); }

    /** quick: somebody waits for it. */
    boolean may(long now, boolean quick) { return !rests(now) && now - last[at] >= MINUTE && now - last[(at + MOST - 1) % MOST] >= (quick ? QUICK : SLOW); }

    boolean rests(long now) { return now < until; }

    void asked(long now) { last[at] = now; at = (at + 1) % MOST; }

    void answered() { rest = 0; }

    /** wait: how long the service says to stay away, or 0. All of it counts, but never more than its longest penalty of a day. chance: 0 to 1, so that the frames of one house don't come back at the same moment. Returns how long it rests. */
    long refused(long now, long wait, double chance) {
        rest = Math.min(30 * MINUTE, Math.max(MINUTE, rest * 2));
        long ms = Math.max(rest, Math.min(DAY, wait)) + (long) (chance * APART);
        until = Math.max(until, now + ms);
        return until - now;
    }

    /** It was told to stay away before the app started again. */
    void rest(long now, long ms) { if (ms > 0 && ms <= DAY + APART) until = Math.max(until, now + ms); }
}
