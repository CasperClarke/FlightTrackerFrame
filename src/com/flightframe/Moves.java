package com.flightframe;

import java.util.HashMap;
import java.util.Map;

/**
 * Tells from the reports when an aircraft has just taken off or landed, and when a ship has just left a port or come into one.
 * What was only seen long afterwards, or never seen before, counts as neither. For the sounds, and whatever else tells of it.
 */
final class Moves {
    static final int NOTHING = 0, LEFT = 1, CAME = 2;
    private static final long MINUTE = 60000, LATELY = 10 * MINUTE, REST = 2 * MINUTE;  // REST: after a touch and go, or a bounce, one sound will do.
    private static final float LOW_FT = 3000, DOWN_FT = 1500, CLIMB_FPM = 200;
    private static final long HOUR = 60 * MINUTE, NEWS = 30 * MINUTE;
    private static final double SHIFT_KM = 0.2, OFF_KM = 0.05, NEAR_KM = 25;

    private static final class One { boolean here, tied; double lat, lon; long at, told = Long.MIN_VALUE / 2; }

    private final Map<String, One> planes = new HashMap<>();
    private final Map<Long, One> ships = new HashMap<>();

    /**
     * What an aircraft has just done. up: it flies. ground: it says itself that it doesn't. high: feet above the airfields around, NaN when
     * not known. looked: it was looked for all the time and not heard, so one that turns up low and climbing has just left a field without
     * a receiver. now: running time of the report.
     */
    int plane(String hex, boolean up, boolean ground, float high, float climb, boolean looked, long now) {
        if (!up && !ground && high > DOWN_FT) return NOTHING;  // Slow, but not down.
        One o = planes.get(hex);
        boolean known = o != null && now - o.at < LATELY, was = known && !o.here;
        if (o == null) { if (planes.size() > 40) planes.clear(); planes.put(hex, o = new One()); }
        o.here = !up;
        o.at = now;
        int did = up && !was && (known ? !(high > LOW_FT) : looked && high < LOW_FT && climb > CLIMB_FPM) ? LEFT : !up && was ? CAME : NOTHING;
        if (did == NOTHING || now - o.told < REST) return NOTHING;
        o.told = now;
        return did;
    }

    /**
     * What a ship has just done, by what it reported itself: a place that is only worked out says nothing. in: it lies in a port. tied: its
     * crew says that it is moored or at anchor. at: when it reported that. Clock milliseconds.
     *
     * Reports can be 5 minutes apart, so it has left with the first one that says so: under way, by its crew and its speed, where it was
     * tied up before. Many crews never say that they are tied up, and a ship can drift at its anchor. Those have to come a little farther.
     */
    int ship(long id, boolean in, boolean tied, double lat, double lon, float speed, long at, long now) {
        One o = ships.get(id);
        if (o != null && at <= o.at) return NOTHING;
        int did = NOTHING;
        if (o == null) ships.put(id, o = new One());
        else if (o.here && !in) {
            double km = Geo.km(o.lat, o.lon, lat, lon);
            if (speed < 1.5f || km < (o.tied && !tied ? OFF_KM : SHIFT_KM)) { o.at = at; return NOTHING; }  // It only moves at its ropes.
            if (km < NEAR_KM) did = LEFT;
        } else if (!o.here && in && at - o.at < HOUR) did = CAME;
        o.here = in; o.tied = tied; o.lat = lat; o.lon = lon; o.at = at;
        if (did == NOTHING || now - at > NEWS || now - o.told < NEWS) return NOTHING;
        o.told = now;
        return did;
    }
}
