package com.flightframe;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Aircraft anywhere that send an emergency code, from asking for each code now and then. A code is sometimes set by
 * mistake or passed through while turning to another, so only one that two answers in a row name counts. Main thread only.
 */
final class Distress {
    static final String GENERAL = "7700", RADIO = "7600", HIJACK = "7500";
    static final String[] CODES = {GENERAL, RADIO, HIJACK};
    private static final long APART_MS = 30000, OLD_MS = 90000, FRESH_MS = 8 * 60000, AGAIN_MS = 12 * 3600000L, HOUR_MS = 3600000;
    private static final int AN_HOUR = 3;

    static boolean is(String code) { return code.equals(GENERAL) || code.equals(RADIO) || code.equals(HIJACK); }

    static final class Case {
        Plane plane;     // As it was last reported.
        final String code;
        final long firstAt;
        long heardAt;    // Milliseconds of running time, as all here.
        boolean sure;
        Case(Plane p, String code, long now) { plane = p; this.code = code; firstAt = heardAt = now; }
    }

    private final Map<String, Case> cases = new HashMap<>();   // By address.
    private final Map<String, Long> told = new HashMap<>();    // Address and code of those that were told of, and when.
    private final Map<String, Long> skips = new HashMap<>();   // Addresses of those sent away by hand, and when.
    private final long[] notes = new long[AN_HOUR];
    private int noted;

    /** An answer: every aircraft that sends this code. True when one is new, so that it is worth asking again soon. */
    boolean heard(String code, List<Plane> all, long now) {
        Set<String> here = new HashSet<>();
        boolean fresh = false;
        for (Plane p : all) {
            // Not those on the ground, where the code is tried out, nor those without a real address.
            if (!p.squawk.equals(code) || !p.hex.matches("[0-9a-f]{6}") || !p.airborne() || p.age(now) > OLD_MS) continue;
            here.add(p.hex);
            Case c = cases.get(p.hex);
            if (c == null || !c.code.equals(code)) { cases.put(p.hex, new Case(p, code, now)); fresh = true; continue; }
            c.plane = p;
            c.heardAt = now;
            if (now - c.firstAt >= APART_MS) c.sure = true; else fresh |= !c.sure;
        }
        for (Iterator<Case> it = cases.values().iterator(); it.hasNext(); ) {
            Case c = it.next();
            if (c.code.equals(code) && !here.contains(c.plane.hex)) it.remove();
        }
        return fresh;
    }

    /** A report of its own, which may be newer than the last answer about its code: one that is down or has turned the code off is no case any more. */
    void seen(Plane p) {
        Case c = cases.get(p.hex);
        if (c == null) return;
        boolean off = p.fixAt > c.plane.fixAt && !p.squawk.isEmpty() && !p.squawk.equals(c.code);
        if (off || p.fixAt >= c.plane.fixAt && !p.airborne()) cases.remove(p.hex);
    }

    boolean knows(String hex) { return cases.containsKey(hex); }

    /** It is over for this one, unless two new answers name it again. */
    void drop(String hex) { cases.remove(hex); }

    /** Nothing was asked for a while, so what is known says nothing any more. */
    void forget() { cases.clear(); }

    private boolean counts(Case c, long now) { return c.sure && now - c.heardAt < FRESH_MS; }

    /** The one the map should go to by itself, or null: a general emergency over the US. nearKm: no further from there than this, or 0. */
    Case due(long now, double lat, double lon, double nearKm) {
        Case best = null;
        for (Case c : cases.values()) {
            if (!counts(c, now) || !c.code.equals(GENERAL) || recent(skips.get(c.plane.hex), now) || !Geo.american(c.plane.lat, c.plane.lon)) continue;
            if (nearKm > 0 && Geo.km(lat, lon, c.plane.lat, c.plane.lon) > nearKm) continue;
            if (best == null || c.firstAt < best.firstAt) best = c;
        }
        return best;
    }

    /** One that nobody was told of yet, general emergencies first, or null. At most a few an hour, but of a general emergency always. */
    Case news(long now) {
        Case best = null;
        for (Case c : cases.values()) {
            if (!counts(c, now) || known(c, now)) continue;
            if (best == null || c.code.equals(GENERAL) && !best.code.equals(GENERAL)) best = c;
        }
        return best != null && !best.code.equals(GENERAL) && noted >= AN_HOUR && now - notes[noted % AN_HOUR] < HOUR_MS ? null : best;
    }

    private boolean known(Case c, long now) { return recent(told.get(c.plane.hex + c.code), now); }

    private static boolean recent(Long at, long now) { return at != null && now - at < AGAIN_MS; }

    void told(Case c, long now) {
        if (told.size() > 200) told.clear();
        told.put(c.plane.hex + c.code, now);
        if (!c.code.equals(GENERAL)) notes[noted++ % AN_HOUR] = now;
    }

    /** Sent away by hand, and with it all others that are known by now. */
    void skip(long now) {
        if (skips.size() > 200) skips.clear();
        for (Case c : cases.values()) if (c.sure) skips.put(c.plane.hex, now);
    }

    /** Whether one that is followed for its code has turned it off for good. Hearing nothing of it says nothing about that. */
    static final class Watch {
        private static final long OFF_MS = 10 * 60000;
        private long since = -1, last;  // When it was first and last heard with an ordinary code, since its last emergency code.

        void heard(Plane p) {
            if (p.squawk.isEmpty()) return;
            for (String code : CODES) if (p.squawk.equals(code)) { since = -1; return; }
            if (since < 0) since = p.fixAt;
            last = p.fixAt;
        }

        boolean over() { return since >= 0 && last - since >= OFF_MS; }
    }

    static String title(String name, String code) {
        return name + (code.equals(GENERAL) ? " reports an emergency" : code.equals(RADIO) ? " reports a radio failure" : " sends the hijacking code");
    }
}
