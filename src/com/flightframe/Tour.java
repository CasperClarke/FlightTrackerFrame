package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Where the world tour goes next: to a rare aircraft, one in a special paint, or one of the types in assets/tour.txt, and
 * now and then to a cruise ship. Never soon to the same one or the same kind again, and rather far away than close by.
 * Main thread only, but for some().
 */
final class Tour {
    static final long STAY_MS = 15 * 60000;
    private static final long HOUR_MS = 3600000, FRESH_MS = 3 * 60000, LIST_MS = HOUR_MS, AGAIN_MS = 24 * HOUR_MS, KIND_MS = 3 * HOUR_MS, OLD_MS = 60000;
    private static final int FEW = 6, OF_A_TYPE = 4, MOST = 90, MOST_TAILS = 300, DRAWS = 4, SHIP_EVERY = 3, AT_ONCE = 12;

    static final class Stop {
        final Plane plane;   // One of these three.
        final Ship ship;
        final String train;  // As the map follows it.
        double lat, lon;     // Of a train.
        final String title, about;
        final boolean rare;
        private final String kind;  // Those of one kind take turns with others.
        long at;  // When it was last known to be there.

        Stop(String train, double lat, double lon, String title, String about, String kind) {
            plane = null; ship = null; rare = false;
            this.train = train; this.lat = lat; this.lon = lon; this.title = title; this.about = about; this.kind = kind;
        }

        Stop(Plane plane, Ship ship, String title, String about, String kind, boolean rare) {
            train = null;
            this.plane = plane; this.ship = ship; this.title = title; this.about = about; this.kind = kind; this.rare = rare;
        }

        /** The same one where it flies now, or null when it isn't among these or not worth a visit any more. */
        Stop now(List<Plane> flying, long now) {
            for (Plane p : flying) if (p.hex.equals(plane.hex) && worth(p, now)) {
                Stop s = new Stop(p, null, title, about, kind, rare);
                s.at = now;
                return s;
            }
            return null;
        }
    }

    Rare more;  // The types that aren't rare but worth a visit; null until they are read.
    Random random = new Random();
    private final Map<String, Long> been = new HashMap<>();  // Addresses, ships and kinds, and when. Running time, as all here.
    private List<Stop> stops = new ArrayList<>();
    private long foundAt = -LIST_MS, listedAt;
    private List<Plane> listed;    // What adsb.lol said last about who flies.
    private Livery.Book tailsOf;
    private final List<String> tails = new ArrayList<>();
    private int sinceShip = SHIP_EVERY;
    private double lat = Double.NaN, lon;  // Of the last stop.

    // ------------------------------------------------------------ what to ask for

    Set<String> types(Rare rare) {
        Set<String> all = new TreeSet<>(rare.types());
        all.addAll(more.types());
        return all;
    }

    /** Aircraft in a paint of their own that has a name, or in one of the rare ones. Not all at once when there are many: others each time. */
    List<String> tails(Livery.Book book, Rare rare) {
        if (tailsOf == book) return part(rare);
        tailsOf = book;
        tails.clear();
        Map<String, Integer> many = new HashMap<>();
        for (String[] v : book.tails.values()) many.put(v[0], many.containsKey(v[0]) ? many.get(v[0]) + 1 : 1);
        for (Map.Entry<String, String[]> e : book.tails.entrySet()) {
            String[] v = e.getValue();
            // What is on dozens of aircraft is a fleet's ordinary look.
            if (e.getKey().matches("[A-Z0-9-]+") && (!v[1].isEmpty() && many.get(v[0]) <= FEW || rare.paints().contains(v[0]))) tails.add(e.getKey());
        }
        tails.removeAll(rare.tails());
        tails.addAll(rare.tails());
        return part(rare);
    }

    private List<String> part(Rare rare) {
        List<String> out = new ArrayList<>(tails);
        out.removeAll(rare.tails());
        Collections.shuffle(out, random);
        out.addAll(0, rare.tails());
        return new ArrayList<>(out.subList(0, Math.min(MOST_TAILS, out.size())));
    }

    /** What adsb.lol said, while that still holds, or null. */
    List<Plane> listed(long now) { return listed != null && now - listedAt < LIST_MS ? listed : null; }

    /** Those that were visited, in a copy for another thread. */
    Set<String> seen(long now) {
        Set<String> out = new HashSet<>();
        for (Map.Entry<String, Long> e : been.entrySet()) if (now - e.getValue() < AGAIN_MS) out.add(e.getKey());
        return out;
    }

    /** The addresses of a few of each type, to ask where they are. Any thread. */
    static String some(List<Plane> from, Set<String> types, Set<String> seen) {
        List<Plane> all = new ArrayList<>(from);
        Collections.shuffle(all);
        Map<String, Integer> of = new HashMap<>();
        StringBuilder out = new StringBuilder();
        int n = 0;
        for (Plane p : all) {
            if (!types.contains(p.type) || !p.hex.matches("[0-9a-f]{6}") || !p.airborne() || seen.contains(p.hex)) continue;
            int had = of.containsKey(p.type) ? of.get(p.type) : 0;
            if (had >= OF_A_TYPE || n == MOST) continue;
            of.put(p.type, had + 1);
            out.append(n++ > 0 ? "," : "").append(p.hex);
        }
        return out.toString();
    }

    // ------------------------------------------------------------ what was found

    /** Whether to look all over the world again. Until then, those that were found last are asked about, a few at a time. */
    boolean stale(long now) { return now - foundAt >= LIST_MS || !any(now); }

    /** The addresses of a few that it may go to but that weren't heard of for a while. */
    String some(long now) {
        List<Stop> all = left(now, LIST_MS);
        Collections.shuffle(all, random);
        Set<String> kinds = new HashSet<>();
        List<Stop> first = new ArrayList<>(), rest = new ArrayList<>();
        for (Stop s : all) (kinds.add(s.kind) ? first : rest).add(s);  // One of each kind before others.
        first.addAll(rest);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < Math.min(AT_ONCE, first.size()); i++) out.append(i > 0 ? "," : "").append(first.get(i).plane.hex);
        return out.toString();
    }

    /** What was answered about those: where they are now. The ones that are gone, or about to land, are left out from here on. */
    void heard(String asked, List<Plane> flying, long now) {
        for (int i = stops.size() - 1; i >= 0; i--) {
            Stop s = stops.get(i);
            if (!asked.contains(s.plane.hex)) continue;
            Stop n = s.now(flying, now);
            if (n == null) stops.remove(i); else stops.set(i, n);
        }
    }

    /** listed: a new list of who flies, or null. flying: those to choose from, or null when nobody could be asked. */
    void found(List<Plane> listed, List<Plane> flying, Livery livery, Rare rare, long now) {
        if (listed != null) { this.listed = listed; listedAt = now; }
        if (flying == null) return;
        List<Stop> all = new ArrayList<>();
        Set<String> had = new HashSet<>();
        for (Plane p : flying) {
            if (!worth(p, now) || !had.add(p.hex)) continue;
            Stop s = stop(p, livery.paintOf(p), livery.special(p), livery.airline(p), rare);
            if (s != null) all.add(s);
        }
        offer(all, now);
    }

    void offer(List<Stop> all, long now) {
        stops = all;
        foundAt = now;
        for (Stop s : all) s.at = now;
    }

    /** Whether it will be up for a while yet, as far as that can be told. */
    static boolean worth(Plane p, long now) {
        return p.airborne() && p.age(now) < OLD_MS && Math.abs(p.lat) < 80 && !(p.altFt < 10000 && p.climbFpm < -300);
    }

    /** null when there is nothing special about it. */
    Stop stop(Plane p, String paint, String special, String airline, Rare rare) {
        Rare.Kind k = rare.of(p, paint);
        if (k != null) return new Stop(p, null, k.title.replaceFirst(" is nearby$", ""), k.about, k.title, true);
        if (!special.isEmpty() && tails.contains(p.reg)) {
            String what = (airline + " " + (p.desc.isEmpty() ? p.type : MapView.calm(p.desc))).trim();
            return new Stop(p, null, special, what + " in special paint", "paint " + (airline.isEmpty() ? paint : airline), false);
        }
        k = more.of(p, "");
        return k == null ? null : new Stop(p, null, k.title, k.about, k.title, false);
    }

    /** Cruise ships that were heard lately, so that the map shows where they really are. */
    static List<Ship> ships(long clock) {
        List<Ship> out = new ArrayList<>();
        for (Ship s : Ship.all) {
            if (s.guest() || s.line.isEmpty()) continue;
            Ship.Place p = s.place(clock);
            if (!p.guess && (p.how == Ship.SAILING || p.how == Ship.DOCKED)) out.add(s);
        }
        return out;
    }

    // ------------------------------------------------------------ choosing

    /** The next stop, or null when there is none now. asking: aircraft may be known in a moment, so a ship doesn't jump in for them. */
    Stop next(long now, List<Ship> ships, boolean asking) { return next(now, ships, Collections.<Stop>emptyList(), asking); }

    private boolean railTurn = true;  // Ships and trains share their turns.

    Stop next(long now, List<Ship> ships, List<Stop> trains, boolean asking) {
        List<Stop> rail = new ArrayList<>();
        for (Stop s : trains) if (!recent(s.train, now, AGAIN_MS) && !recent(s.kind, now, KIND_MS)) rail.add(s);
        List<Ship> fresh = new ArrayList<>();
        for (Ship s : ships) if (!recent(s.id(), now, AGAIN_MS)) fresh.add(s);
        List<Stop> planes = left(now, FRESH_MS);
        boolean turn = sinceShip >= SHIP_EVERY - 1;
        if (planes.isEmpty() && asking && (fresh.isEmpty() && rail.isEmpty() || !turn)) return null;
        if (!rail.isEmpty() && (planes.isEmpty() || turn) && (fresh.isEmpty() || railTurn)) {
            Stop s = null;
            for (int i = 0; i < DRAWS; i++) {
                Stop o = rail.get(random.nextInt(rail.size()));
                if (s == null || far(o.lat, o.lon) > far(s.lat, s.lon)) s = o;
            }
            sinceShip = 0;
            railTurn = false;
            return take(s, s.train, s.lat, s.lon, now);
        }
        if (!fresh.isEmpty() && (planes.isEmpty() || turn)) {
            Ship s = null;
            for (int i = 0; i < DRAWS; i++) {
                Ship o = fresh.get(random.nextInt(fresh.size()));
                if (s == null || far(o.lat, o.lon) > far(s.lat, s.lon)) s = o;
            }
            Ship.Place p = s.place(System.currentTimeMillis());
            String about = s.line + (p.how == Ship.DOCKED && p.in != null ? ". In " + p.in.name : s.to != null ? ". On the way to " + s.to.name : ". At sea");
            sinceShip = 0;
            railTurn = true;
            return take(new Stop(null, s, s.name, about, "", false), s.id(), s.lat, s.lon, now);
        }
        if (planes.isEmpty()) return null;
        Map<String, List<Stop>> kinds = new HashMap<>();
        for (Stop s : planes) {
            List<Stop> l = kinds.get(s.kind);
            if (l == null) kinds.put(s.kind, l = new ArrayList<>());
            l.add(s);
        }
        List<List<Stop>> all = new ArrayList<>(kinds.values());
        Stop best = null;
        for (int i = 0; i < DRAWS; i++) {
            List<Stop> l = all.get(random.nextInt(all.size()));
            Stop s = l.get(random.nextInt(l.size()));
            if (best == null || far(s.plane.lat, s.plane.lon) > far(best.plane.lat, best.plane.lon)) best = s;
        }
        sinceShip++;
        return take(best, best.plane.hex, best.plane.lat, best.plane.lon, now);
    }

    /** Whether there is an aircraft that it hasn't been to. */
    boolean any(long now) { return !left(now, LIST_MS).isEmpty(); }

    /** Those it may go to: rare ones if there are any, else of kinds that it hasn't been to for hours, else of any. known: how long ago they were heard of at most. */
    private List<Stop> left(long now, long known) {
        List<Stop> rare = new ArrayList<>(), other = new ArrayList<>(), any = new ArrayList<>();
        for (Stop s : stops) {
            if (now - s.at >= known || recent(s.plane.hex, now, AGAIN_MS)) continue;
            any.add(s);
            if (!recent(s.kind, now, KIND_MS)) (s.rare ? rare : other).add(s);
        }
        return !rare.isEmpty() ? rare : !other.isEmpty() ? other : any;
    }

    private Stop take(Stop s, String id, double lat, double lon, long now) {
        if (been.size() > 1000) been.clear();
        been.put(id, now);
        if (!s.kind.isEmpty()) been.put(s.kind, now);
        this.lat = lat;
        this.lon = lon;
        return s;
    }

    private boolean recent(String what, long now, long ms) {
        Long at = been.get(what);
        return at != null && now - at < ms;
    }

    private double far(double lat, double lon) { return Double.isNaN(this.lat) ? 0 : Geo.km(this.lat, this.lon, lat, lon); }
}
