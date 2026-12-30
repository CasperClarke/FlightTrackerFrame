package com.flightframe;

import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Which clock a place on earth goes by, and how a time is written: always with its zone, and with the frame's own time beside it
 * where that is another one, "6:40 PM PST (9:40 PM EST)". Prefs.time and Prefs.when are what the rest of the app uses.
 * assets/zones.bin, made by tools/make_zones.py, has the borders and the rules: those of Android 6 are from 2016.
 */
final class Times {
    /** The clock of a part of the world. */
    static final class Zone {
        private final long[] from;      // When each spell begins; the first one also counts for whatever was before.
        private final int[] minutes;    // East of Greenwich.
        private final String[] names;   // "PST", or "GMT+8" where the letters would mean something else to most people.

        Zone(long[] from, int[] minutes, String[] names) { this.from = from; this.minutes = minutes; this.names = names; }

        private int spell(long at) { int i = from.length - 1; while (i > 0 && at < from[i]) i--; return i; }
        /** Milliseconds from UTC at that moment. */
        int offset(long at) { return minutes[spell(at)] * 60000; }
        String name(long at) { return names[spell(at)]; }
        /** The date there, in days since 1970. */
        int day(long at) { return (int) Math.floor((at + offset(at)) / 86400000.0); }
    }

    private static final int SEA = 255;
    private static final double FAR = 1.5;  // In degrees. A platform or a splashdown off the coast goes by the clock of the land.

    private static volatile Times map;

    private Zone[] zones;
    private final Map<String, Zone> named = new HashMap<>();
    private int rows, cells;
    private int[] row;        // Where each row's runs begin.
    private char[] first;     // The first cell of each run,
    private byte[] clock;     // and its zone.
    private final Map<Long, Zone> apart = new HashMap<>();  // Airports and ports right by a border.

    private Times() {}

    /** Once, and quick enough for the start of the app. Without it times still show the frame's own zone. */
    static void load(android.content.res.AssetManager assets) {
        if (map != null) return;
        try (InputStream in = assets.open("zones.bin")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(300000);
            byte[] part = new byte[32768];
            for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
            map = read(ByteBuffer.wrap(out.toByteArray()));
        } catch (IOException | RuntimeException e) { Log.w("FlightFrame", "time zones", e); }
    }

    static Times read(ByteBuffer b) {
        Times t = new Times();
        t.zones = new Zone[b.getChar()];
        for (int i = 0; i < t.zones.length; i++) {
            String[] ids = new String[b.get() & 255];
            for (int k = 0; k < ids.length; k++) ids[k] = text(b);
            int n = b.getChar();
            long[] from = new long[n];
            int[] minutes = new int[n];
            String[] names = new String[n];
            for (int k = 0; k < n; k++) { from[k] = b.getInt() * 60000L; minutes[k] = b.getShort(); names[k] = text(b); }
            t.zones[i] = new Zone(from, minutes, names);
            for (String id : ids) t.named.put(id, t.zones[i]);
        }
        t.rows = b.getChar(); t.cells = b.getChar();
        t.row = new int[t.rows + 1];
        t.first = new char[b.remaining() / 3];
        t.clock = new byte[t.first.length];
        int at = 0;
        for (int r = 0; r < t.rows; r++) {
            t.row[r] = at;
            for (int n = b.getChar(); n > 0; n--, at++) { t.first[at] = b.getChar(); t.clock[at] = b.get(); }
        }
        t.row[t.rows] = at;
        for (int n = b.getChar(); n > 0; n--) { long key = key(b.getInt(), b.getInt()); t.apart.put(key, t.zones[b.get() & 255]); }
        return t;
    }

    private static String text(ByteBuffer b) {
        byte[] s = new byte[b.get() & 255];
        b.get(s);
        return new String(s, Charset.forName("US-ASCII"));
    }

    private static long key(int lat, int lon) { return (long) lat << 32 | lon & 0xffffffffL; }

    /** The clock at a place, or null when that isn't known, as far out at sea. */
    static Zone at(double lat, double lon) {
        Times t = map;
        return t == null || Double.isNaN(lat) || Double.isNaN(lon) ? null : t.find(lat, lon);
    }

    Zone find(double lat, double lon) {
        // The airport list keeps its places as floats, which are a little off. A meter or so.
        int y = (int) Math.round(lat * 10000), x = (int) Math.round(lon * 10000);
        if (!apart.isEmpty()) for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) { Zone z = apart.get(key(y + i, x + k)); if (z != null) return z; }
        double size = rows / 180.0;
        int r = Math.max(0, Math.min(rows - 1, (int) Math.floor((90 - lat) * size))), c = turn((int) Math.floor((lon + 180) * size));
        int here = cell(r, c);
        if (here != SEA) return zones[here];
        // The nearest land. Cells are narrower toward the poles.
        double narrow = Math.max(0.1, Math.cos(Math.toRadians(lat))), best = FAR * size * FAR * size;
        int reach = (int) (FAR * size);
        for (int d = 0; d <= reach && d * d <= best; d++) for (int side = -1; side <= 1; side += 2) {
            int at = r + side * d;
            if (at < 0 || at >= rows) continue;
            for (int i = row[at]; i < row[at + 1]; i++) {
                if ((clock[i] & 255) == SEA) continue;
                int from = first[i], until = i + 1 < row[at + 1] ? first[i + 1] - 1 : cells - 1;
                int away = c >= from && c <= until ? 0 : Math.min(Math.min(Math.abs(from - c), cells - Math.abs(from - c)), Math.min(Math.abs(until - c), cells - Math.abs(until - c)));
                double off = away * narrow * away * narrow + d * d;
                if (off < best) { best = off; here = clock[i] & 255; }
            }
        }
        return here == SEA ? null : zones[here];
    }

    private int turn(int c) { return (c % cells + cells) % cells; }

    private int cell(int r, int c) {
        int low = row[r], high = row[r + 1] - 1;
        while (low < high) { int mid = (low + high + 1) >>> 1; if (first[mid] <= c) low = mid; else high = mid - 1; }
        return clock[low] & 255;
    }

    // ------------------------------------------------------------ the frame's own

    private static String hereFor = "";
    private static Zone here;

    /**
     * The clock on the frame. Android's says what time it is there now, and a stand-in for a zone it has wrong only knows
     * that (see Zones). So the place counts, or the zone that was picked, as long as it agrees with Android today.
     */
    static synchronized Zone here(Prefs p, long now) {
        TimeZone own = TimeZone.getDefault();
        String key = own.getID() + own.getRawOffset() + " " + p.zone + " " + p.hasHome + p.homeLat + " " + p.homeLon + " " + now / 60000 + (map == null);
        if (key.equals(hereFor)) return here;
        hereFor = key;
        int off = own.getOffset(now);
        Zone z = map == null ? null : !p.zone.isEmpty() ? map.named.get(p.zone) : p.hasHome ? at(p.homeLat, p.homeLon) : null;
        if (z == null || z.offset(now) != off) z = map == null ? null : map.named.get(own.getID());
        if (z == null || z.offset(now) != off) z = android(own, now);
        return here = z;
    }

    /** What Android says, for as long as nothing better is known. */
    private static Zone android(TimeZone own, long now) {
        long next = now;
        int off = own.getOffset(now), then = off;
        for (int i = 0; i < 366 && then == off; i++) then = own.getOffset(next += 86400000L);
        if (then == off) return new Zone(new long[] {0}, new int[] {off / 60000}, new String[] {plain(off / 60000)});
        long low = next - 86400000L;
        while (next - low > 60000) { long mid = (low + next) / 2; if (own.getOffset(mid) == off) low = mid; else next = mid; }
        next = next / 60000 * 60000;
        return new Zone(new long[] {0, next}, new int[] {off / 60000, then / 60000}, new String[] {plain(off / 60000), plain(then / 60000)});
    }

    /** "GMT-5", "GMT+5:30". */
    static String plain(int minutes) {
        int m = Math.abs(minutes);
        return "GMT" + (m == 0 ? "" : (minutes > 0 ? "+" : "-") + m / 60 + (m % 60 == 0 ? "" : String.format(Locale.US, ":%02d", m % 60)));
    }

    // ------------------------------------------------------------ in words

    /** "6:40 PM" or "18:40", without a zone: only for the half of something that has one. */
    static String bare(long at, Zone z, boolean wholeDay) {
        int m = (int) (Math.floor((at + z.offset(at)) / 60000.0) % 1440 + 1440) % 1440, h = m / 60;
        return wholeDay ? String.format(Locale.US, "%02d:%02d", h, m % 60) : String.format(Locale.US, "%d:%02d %s", h % 12 == 0 ? 12 : h % 12, m % 60, h < 12 ? "AM" : "PM");
    }

    /** Today's date on the frame, in days since 1970. */
    static int today(long now) { return (int) Math.floor((now + TimeZone.getDefault().getOffset(now)) / 86400000.0); }

    /** The clock of a zone by its name, or null. */
    static Zone named(String id) { Times t = map; return t == null ? null : t.named.get(id); }

    static String week(int day) { return new java.text.DateFormatSymbols(Locale.getDefault()).getShortWeekdays()[((day + 4) % 7 + 7) % 7 + 1]; }

    /** Whether the clock there shows the same as the frame's at that moment. Then only the frame's is written. */
    static boolean same(long at, Zone place, Zone here) { return place == null || place.offset(at) == here.offset(at); }

    /** "6:40 PM PST (9:40 PM EST)", "11:40 PM PST (Thu 2:40 AM EST)" or, on the same clock, "9:40 PM EST". */
    static String both(long at, Zone place, Zone here, boolean wholeDay) {
        String own = bare(at, here, wholeDay) + " " + here.name(at);
        if (same(at, place, here)) return own;
        int there = place.day(at), day = here.day(at);
        return bare(at, place, wholeDay) + " " + place.name(at) + " (" + (there == day ? "" : week(day) + " ") + own + ")";
    }

    /** From one time to another: "8:30 AM – 6:00 PM AST" and, second, "7:30 AM – 5:00 PM EST" or null when that is the same. */
    static String[] span(long from, long until, Zone place, Zone here, boolean wholeDay) {
        Zone z = same(from, place, here) && same(until, place, here) ? here : place;
        return new String[] {span(from, until, z, z.day(from), wholeDay), z == here ? null : span(from, until, here, z.day(from), wholeDay)};
    }

    private static String span(long from, long until, Zone z, int day, boolean wholeDay) {
        int a = z.day(from), b = z.day(until);
        String one = z.name(from), two = z.name(until);
        return (a == day ? "" : week(a) + " ") + bare(from, z, wholeDay) + (one.equals(two) ? "" : " " + one) + " \u2013 " + (b == a ? "" : week(b) + " ") + bare(until, z, wholeDay) + " " + two;
    }

    /** The two halves of what both() wrote, for where they go below each other; the second is null when there is one time only. */
    static String[] halves(String s) {
        int i = s.lastIndexOf(" (");
        return i < 0 || !s.endsWith(")") ? new String[] {s, null} : new String[] {s.substring(0, i), s.substring(i + 2, s.length() - 1)};
    }
}
