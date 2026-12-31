package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a ship usually does: how long it stays in a port and where it goes from there. Lines Q usual of the livery file, worked out from
 * where it really stopped in the last months; tools/liveries/ship_usual.py explains them. Only for a ship that nobody hears.
 */
final class Habits {
    static final double STAY = 9.5;  // Hours in a port, when nothing else is known.

    private static final double FAR = 3000;  // In km. Its home from last season, more likely.

    static final class Step {
        String before, at, next;     // The port before, or "" for any; this one, or "*" for any; and the next.
        double stays, sails;         // In hours; sails is 0 when that follows from the distance.
        double trip;                 // Or how long after it left that next port, its home, it is back there. 0 when not known.
    }

    private static final Map<Long, List<Step>> read = new HashMap<>();
    private static Object from;

    /** Main thread. */
    private static List<Step> of(Ship s) {
        if (from != Tables.mark()) { read.clear(); from = Tables.mark(); }
        List<Step> l = read.get(s.ids[0]);
        if (l == null) {
            l = Collections.emptyList();
            for (String[] f : Tables.of("usual")) if (f[0].equals(String.valueOf(s.ids[0]))) l = read(f[1]);
            read.put(s.ids[0], l);
        }
        return l;
    }

    /** "KYGEC 9.5 JMOCJ 17;USMIA>KYGEC 9 MXCZM 20;* 9.5 USMIA ~158". What makes no sense is left out. */
    static List<Step> read(String all) {
        List<Step> out = new ArrayList<>();
        for (String one : all.split(";")) try {
            String[] f = one.split(" ");
            Step s = new Step();
            int cut = f[0].indexOf('>');
            s.before = cut < 0 ? "" : f[0].substring(0, cut);
            s.at = f[0].substring(cut + 1);
            s.stays = Tables.number(f[1], 3, 72);
            s.next = f[2];
            if (f[3].startsWith("~")) s.trip = Tables.number(f[3].substring(1), 24, 1000);
            else s.sails = f[3].equals("-") ? 0 : Tables.number(f[3], 1, 400);
            out.add(s);
        } catch (RuntimeException e) { }
        return out;
    }

    /** What it does in that port when it comes from the other, which may be null. Null when nobody knows. */
    static Step in(Ship s, Ship.Port p, Ship.Port before) {
        Step any = null, home = null;
        for (Step t : of(s)) {
            if (t.next.equals(p.code) || Ship.port(t.next) == null) continue;
            if (t.at.equals(p.code) && before != null && t.before.equals(before.code)) return t;
            if (t.at.equals(p.code) && t.before.isEmpty() && any == null) any = t;
            if (t.at.equals("*") && home == null && Geo.km(p.lat, p.lon, Ship.port(t.next).lat, Ship.port(t.next).lon) < FAR) home = t;
        }
        return any != null ? any : home;
    }

    private Habits() {}
}
