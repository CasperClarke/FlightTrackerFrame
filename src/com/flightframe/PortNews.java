package com.flightframe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tells when a cruise ship has come into a port that somebody watches, and when one has left. Only what a ship reported itself counts;
 * where it is thought to be says nothing. For a ship that isn't heard the port's own calendar speaks, and then the words say so.
 * Asks for nothing. Each arrival and departure is told once, also over a restart. Main thread only.
 */
final class PortNews {
    interface Host {
        /** Whether there is something else to read just now. */
        boolean reading();
        /** port: its code. horn: a ship was really heard, and nothing has sounded for it yet. */
        void tell(String port, String title, String detail, boolean horn);
    }

    static final int CAME = 0, LEFT = 1, DUE = 2, LEAVES = 3;
    private static final long MINUTE = 60000, GAP_MS = 45000, OLD_MS = 5 * MINUTE;  // As for airports, but ships take their time.
    private static final long LATE = 10 * MINUTE;            // So long after its time a call in the calendar is still news.
    private static final long CLOSE = 45 * MINUTE;           // Heard so lately that the next report will tell, not the calendar.
    private static final long ONCE = 12 * Ship.HOUR;         // No ship comes into the same port twice in this time.

    private static final class News { String port; int what; Ship ship; String far; boolean horn; long at; }

    private final Prefs prefs;
    private final Host host;
    private final Moves moves = new Moves();
    private final Map<Long, String> lay = new HashMap<>(), from = new HashMap<>();  // The port where a ship was last heard lying, and the one it came from while under way.
    private final Map<String, Long> since = new HashMap<>();  // When the watching of a port began.
    private final List<News> news = new ArrayList<>();
    private long toldAt = -GAP_MS, lookedAt;
    private List<Ship> visitors;  // Those with a watched port in their calendar.
    private Object visitorsOf;
    private int visitorsAt;
    private String visitorsFor = "";

    PortNews(Prefs prefs, Host host) { this.prefs = prefs; this.host = host; }

    private boolean watched(String code) { return code != null && prefs.portAlerts && prefs.ports.contains(code); }

    /** Takes in what a ship reported last. True when it has just left some port or come into one. sounded: whoever asks sounds the horn for it. */
    boolean heard(Ship s, long now, boolean sounded) {
        long id = s.ids[0];
        String before = lay.get(id);
        int did = moves.ship(id, s.in != null, s.moored(), s.lat, s.lon, s.speed, s.at, now);
        if (s.in == null) { if (s.from != null) from.put(id, s.from.code); } else lay.put(id, s.in.code);
        if (did == Moves.CAME) add(s.in.code, CAME, s, from.get(id), !sounded, now);
        if (did == Moves.LEFT) add(before, LEFT, s, s.to == null ? null : s.to.code, !sounded, now);
        return did != Moves.NOTHING;
    }

    /** About once a second. now: clock milliseconds. real: running time. */
    void tick(long now, long real) {
        for (String p : prefs.ports) if (!since.containsKey(p)) since.put(p, now);
        since.keySet().retainAll(prefs.ports);
        if (now / 1000 != lookedAt && now / 1000 % 10 == 0) { lookedAt = now / 1000; calendar(now); }
        for (Iterator<News> i = news.iterator(); i.hasNext(); ) { News n = i.next(); if (now - n.at > OLD_MS || now < n.at || !watched(n.port)) i.remove(); }
        if (news.isEmpty() || real - toldAt < GAP_MS || host.reading()) return;
        toldAt = real;
        News first = news.get(0);
        List<News> some = new ArrayList<>();
        for (Iterator<News> i = news.iterator(); i.hasNext(); ) { News n = i.next(); if (n.port.equals(first.port) && n.what == first.what) { some.add(n); i.remove(); } }
        tell(some);
    }

    private void calendar(long now) {
        if (!prefs.portAlerts || prefs.ports.isEmpty()) return;
        for (Ship s : visitors()) for (Calls.Call c : Calls.of(s)) {
            if (c.likely || !watched(c.port.code)) continue;
            boolean in = fresh(c.arrives, c.port.code, now), out = fresh(c.leaves, c.port.code, now);
            if (!in && !out || !Calls.fits(s, c) || s.at > 0 && !s.rough && now - s.at < CLOSE) continue;
            if (in && s.in != c.port) add(c.port.code, DUE, s, null, false, now);
            if (out && !(s.in == null && s.at > c.begins())) add(c.port.code, LEAVES, s, null, false, now);  // Else it was already heard on its way.
        }
    }

    private boolean fresh(long at, String port, long now) { return at > 0 && at <= now && now - at < LATE && at > since.get(port); }

    private List<Ship> visitors() {
        String all = prefs.ports.toString();
        if (visitors != null && visitorsOf == Tables.mark() && visitorsAt == Ship.version && visitorsFor.equals(all)) return visitors;
        visitorsOf = Tables.mark(); visitorsAt = Ship.version; visitorsFor = all;
        visitors = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (String[] f : Tables.of("calls")) for (String p : prefs.ports) if (f[2].contains(p)) ids.add(f[0]);
        for (Ship s : Ship.all) if (ids.contains(String.valueOf(s.ids[0]))) visitors.add(s);
        return visitors;
    }

    private void add(String port, int what, Ship s, String far, boolean horn, long now) {
        if (!watched(port) || told(s.ids[0] + (what == CAME || what == DUE ? " in " : " out ") + port, now)) return;
        News n = new News();
        n.port = port; n.what = what; n.ship = s; n.far = port.equals(far) ? null : far; n.horn = horn; n.at = now;
        news.add(n);
    }

    /** Whether that was told before. If not, it is from now on. */
    private boolean told(String what, long now) {
        StringBuilder kept = new StringBuilder();
        for (String t : prefs.portTold.split(";")) {
            int cut = t.lastIndexOf('@');
            long at = cut < 0 ? 0 : Long.parseLong(t.substring(cut + 1));
            if (Math.abs(now - at) > ONCE) continue;
            if (t.substring(0, cut).equals(what)) return true;
            kept.append(t).append(';');
        }
        prefs.portTold = kept + what + "@" + now;
        prefs.save();
        return false;
    }

    private static String name(String code) { Ship.Port p = code == null ? null : Ship.port(code); return p == null ? "" : p.name; }

    private void tell(List<News> some) {
        News n = some.get(0);
        String port = name(n.port), detail;
        if (port.isEmpty()) return;  // Another livery file came that doesn't have it.
        int many = some.size();
        String who = many == 1 ? n.ship.name : many + " ships", are = many == 1 ? " is" : " are";
        String title = who + (n.what == CAME ? " just arrived in " : n.what == LEFT ? " just left " : n.what == DUE ? are + " due in " : are + " due to leave ") + port;
        boolean horn = false;
        if (many == 1) {
            String far = name(n.far);
            detail = n.what >= DUE ? "By the port's calendar" : far.isEmpty() ? "" : (n.what == CAME ? "From " : "To ") + far;
            if (!n.ship.line.isEmpty()) detail += (detail.isEmpty() ? "" : " \u00b7 ") + n.ship.line;
        } else {
            StringBuilder names = new StringBuilder(n.what >= DUE ? "By the port's calendar: " : "");
            for (int i = 0; i < many && i < 3; i++) names.append(i > 0 ? ", " : "").append(some.get(i).ship.brief());
            if (many > 3) names.append(" and ").append(many - 3).append(" more");
            detail = names.toString();
        }
        for (News x : some) horn |= x.horn && x.what < DUE;
        host.tell(n.port, title, detail, horn);
    }
}
