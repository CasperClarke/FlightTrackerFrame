package com.flightframe;

/**
 * How a train probably goes on from where it was last heard, second by second: it gains speed slowly, goes on evenly, and brakes for its next
 * stop so that it is there when it is expected. Hours are worked out in well under a millisecond.
 *
 * UP and DOWN come from 1,900 reports of Amtrak trains near their stops (January 2027). One minute after leaving they were at 15 mph, after
 * two at 27, three 42, four 46 to 68, five 59 to 65; the fastest tenth at 32, 56, 73 and 79. They brake about twice as fast.
 */
final class Run {
    static final float UP = 0.5f, DOWN = 0.8f;  // Km an hour in a second, at most.
    private static final float STEP = 5;        // Seconds.
    private static final int MOST = 50 * 12;    // Steps: without news for so long it leaves the map.

    private long from;
    private final double[] km = new double[MOST + 1];
    private int n;            // Steps worked out.
    private double at, speed;
    private final float top;

    /** top: what the line allows, in km an hour. */
    Run(long from, double at, float speed, float top) { this.from = from; this.at = at; this.speed = speed; this.top = top; km[0] = at; }

    /** What it gains in a second at this speed: less and less, as its engine has only so much power. */
    static double gain(double speed, float top) { return (top > 140 ? 1.3 : 1) * UP * Math.max(0.15, 1 - 0.6 * speed / Math.max(127, top)); }

    /** How fast it may be so many km before it has to stand. */
    static double before(double room) { return Math.sqrt(Math.max(0, 2 * 0.7 * DOWN * room * 3600)); }

    /** It stands so long. */
    Run stand(long until) {
        speed = 0;
        if (n == 0) { from = Math.max(from, until); return this; }  // That can be hours.
        while (n < MOST && from + (long) ((n + 1) * STEP * 1000) <= until) km[++n] = at;
        return this;
    }

    /** It keeps its speed for so many seconds, then goes at this one, and stands at the end. */
    Run go(double end, float keep, float cruise) {
        double[] o = {at, speed};
        for (float t = 0; n < MOST && end - o[0] > 0.003; t += STEP) { step(o, end, t < keep ? (float) speed : cruise); km[++n] = o[0]; }
        at = end; speed = 0;
        return this;
    }

    /** The speed with which it is there in so many seconds. */
    float cruise(double end, float keep, double seconds) {
        float low = 10, high = top;
        for (int i = 0; i < 9; i++) {
            float mid = (low + high) / 2;
            double[] o = {at, speed};
            float t = 0;
            for (; t < seconds && end - o[0] > 0.003; t += STEP) {
                step(o, end, t < keep ? (float) speed : mid);
                if (t > keep && Math.abs(o[1] - mid) < 0.5 && end - o[0] > 8) { float skip = (float) Math.floor((end - o[0] - 6) / mid * 3600 / STEP) * STEP; if (skip > 0) { o[0] += mid * skip / 3600; t += skip; } }
            }
            if (end - o[0] > 0.003) low = mid; else high = mid;
        }
        return high;
    }

    private void step(double[] o, double end, float want) {
        double to = Math.min(want, Math.max(3, before(end - o[0])));
        o[1] = to > o[1] ? Math.min(to, o[1] + gain(o[1], top) * STEP) : Math.max(to, o[1] - DOWN * STEP);
        o[0] = Math.min(end, o[0] + o[1] * STEP / 3600);
    }

    /** Where it is then, in km. */
    double at(long now) {
        double i = Math.max(0, (now - from) / 1000.0 / STEP);
        int k = (int) i;
        return k >= n ? km[n] : km[k] + (km[k + 1] - km[k]) * (i - k);
    }

    /** And how fast. */
    float speed(long now) {
        double i = (now - from) / 1000.0 / STEP;
        if (i < 0 || i >= n) return 0;
        int k = (int) i;
        double a = km[k + 1] - km[k], b = k + 2 <= n ? km[k + 2] - km[k + 1] : a;
        return (float) ((a + (b - a) * (i - k)) * 3600 / STEP);
    }

    /** How fast it is when it comes to this place, and how fast it goes most of the time for one before the first. */
    float there(double place) {
        if (n == 0 || place >= km[n]) return 0;
        if (place <= km[0] && km[1] > km[0]) return (float) ((km[1] - km[0]) * 3600 / STEP);
        int low = 0, high = n;  // The last step that isn't beyond it.
        while (high - low > 1) { int mid = (low + high) / 2; if (km[mid] <= place) low = mid; else high = mid; }
        return (float) ((km[high] - km[low]) * 3600 / STEP);
    }

    double begin() { return km[0]; }
    double end() { return km[n]; }
}
