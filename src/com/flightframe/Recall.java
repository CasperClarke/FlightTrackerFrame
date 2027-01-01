package com.flightframe;

import java.util.ArrayList;
import java.util.List;

/**
 * The stops of the world tour in the last 24 hours, for going back to one: somebody saw it take off and wants to see it land. Kept over
 * restarts as one line each, and at most MOST of them. Main thread only.
 */
final class Recall {
    static final long KEPT_MS = 24 * 3600000L;
    static final int MOST = 120;  // A day has about 100; the Next button can make it more.

    static final class One {
        long at;             // When the map came there, by the clock.
        String id = "";      // An aircraft's address, or a ship's or a train's id as the map follows it.
        String title = "", what = "";  // What it is, and what there was to see.
        String type = "", reg = "", call = "";
        String from = "", to = "";     // Airport codes, "" when not known.
        long due;            // When it should land, by the clock, or 0.
        // Only known while the list is open.
        Plane now;           // As it was heard last, or null.
        boolean asked;       // Whether it was asked about since the start.

        boolean ship() { return id.startsWith("B"); }  // Addresses are in small letters.
        boolean train() { return Railway.mine(id); }

        /** An aircraft as far as its picture needs it. */
        Plane plane() {
            if (looks != null) return looks;
            looks = new Plane();
            looks.hex = id; looks.type = type; looks.reg = reg; looks.callsign = call;
            return looks;
        }
        private Plane looks;
    }

    private final List<One> all = new ArrayList<>();  // Oldest first.
    int version;  // Changes with everything that the list shows.

    /** Newest first. */
    List<One> last(long clock) {
        List<One> out = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) if (clock - all.get(i).at < KEPT_MS) out.add(all.get(i));
        return out;
    }

    boolean any(long clock) { return !all.isEmpty() && clock - all.get(all.size() - 1).at < KEPT_MS; }

    /** Once more at the same one: only the newest stays. */
    void add(One o) {
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).id.equals(o.id) || o.at - all.get(i).at >= KEPT_MS) all.remove(i);
        all.add(o);
        if (all.size() > MOST) all.remove(0);
        version++;
    }

    /** The one where the map was last, or null. */
    One newest() { return all.isEmpty() ? null : all.get(all.size() - 1); }

    /** The addresses of all aircraft in it, with commas in between, for one question. */
    String hexes(long clock) {
        StringBuilder out = new StringBuilder();
        for (One o : last(clock)) if (!o.ship() && !o.train()) out.append(out.length() > 0 ? "," : "").append(o.id);
        return out.toString();
    }

    void heard(List<Plane> flying) {
        for (One o : all) {
            if (o.ship() || o.train()) continue;
            o.asked = true;
            o.now = null;
            for (Plane p : flying) if (p.hex.equals(o.id)) o.now = p;
        }
        version++;
    }

    /** What was heard is too old to be shown. */
    void unknown() {
        for (One o : all) { o.now = null; o.asked = false; }
        version++;
    }

    String pack() {
        StringBuilder out = new StringBuilder();
        for (One o : all) {
            out.append(out.length() > 0 ? "\n" : "").append(o.at).append('\t').append(o.due);
            for (String s : new String[] {o.id, o.title, o.what, o.type, o.reg, o.call, o.from, o.to}) out.append('\t').append(s.replace('\t', ' ').replace('\n', ' '));
        }
        return out.toString();
    }

    /** What pack() made before the start. */
    void unpack(String from, long clock) {
        all.clear();
        for (String l : from.split("\n")) try {
            String[] f = l.split("\t", -1);
            if (f.length < 10 || f[2].isEmpty()) continue;
            One o = new One();
            o.at = Long.parseLong(f[0]); o.due = Long.parseLong(f[1]);
            o.id = f[2]; o.title = f[3]; o.what = f[4]; o.type = f[5]; o.reg = f[6]; o.call = f[7]; o.from = f[8]; o.to = f[9];
            if (clock - o.at < KEPT_MS) all.add(o);
        } catch (NumberFormatException e) { }
        version++;
    }
}
