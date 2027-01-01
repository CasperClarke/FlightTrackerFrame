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
 * Where the world tour goes next. What is happening comes first: one of its aircraft that is about to land or to take off, a cruise ship that comes in, leaves or
 * crosses a canal. Between those come rare aircraft, the types in assets/tour.txt, special paints, trains and ships in waters worth seeing. Two of
 * the same group never follow each other while there is something else, and it doesn't come back soon to the same one or the same kind: what it
 * has seen is kept over restarts. The rest is chance, so that two frames seldom show the same. Main thread only, but for some().
 */
final class Tour {
    static final long STAY_MS = 15 * 60000, LONGEST_MS = 25 * 60000, WAIT_MS = 10 * 60000;  // The second for one that is just about to land or to tie up, the third for one that should take off and doesn't.
    private static final long HOUR_MS = 3600000, FRESH_MS = 3 * 60000, LIST_MS = HOUR_MS, AGAIN_MS = 24 * HOUR_MS, KIND_MS = 6 * HOUR_MS, LINE_MS = 2 * HOUR_MS, KEPT_MS = 72 * HOUR_MS, STOOD_MS = 20 * 60000, PARKED_MS = 8 * HOUR_MS, OLD_MS = 60000;
    private static final int FEW = 6, OF_A_TYPE = 4, MOST = 150, MOST_TAILS = 300, AT_ONCE = 200, KEPT = 300;

    // The groups, and how often each comes when there is one of all of them.
    static final int SEA = 0, PAINT = 1, TYPE = 2, RARE = 3, WATERS = 4, HARBOR = 5, LANDING = 6, CANAL = 7, TAKEOFF = 8, TRAIN = 9;
    private static final double[] OFTEN = {0.1, 1, 2.5, 2.5, 1.2, 2, 6, 20, 5, 1.2};

    static final class Stop {
        final Plane plane;   // One of these three.
        final Ship ship;
        final String train;  // As the map follows it.
        double lat, lon;     // Of a train.
        final String title, about;
        final int group;     // What it is to see there by itself.
        private final String kind;  // Those of one kind take turns with others.
        private double weight = 1;  // Beside others of its group.
        long at;  // When it was last known to be there.
        private long stood = -1;  // Since when it is known to be on the ground, or -1.

        Stop(String train, double lat, double lon, String title, String about, String kind) {
            plane = null; ship = null; group = TRAIN;
            this.train = train; this.lat = lat; this.lon = lon; this.title = title; this.about = about; this.kind = kind;
        }

        Stop(Plane plane, Ship ship, String title, String about, String kind, int group) {
            train = null;
            this.plane = plane; this.ship = ship; this.title = title; this.about = about; this.kind = kind; this.group = group;
        }

        /** The same one where it is now, or null when it isn't among these or not worth a visit any more. */
        Stop now(List<Plane> flying, long now) {
            for (Plane p : flying) if (p.hex.equals(plane.hex)) {
                if (!worth(p, now) && !(stood >= 0 && down(p, now))) continue;
                Stop s = new Stop(p, null, title, about, kind, group);
                s.at = now;
                if (!p.airborne()) s.stood = stood;
                return s;
            }
            return null;
        }

        String id() { return train != null ? train : ship != null ? ship.id() : plane.hex; }
        int group() { return stood >= 0 ? TAKEOFF : plane != null && lands(plane) ? LANDING : group; }
        /** What there is to read about it. */
        String text() {
            String now = group() == LANDING ? "It is about to land" : group() == TAKEOFF ? "It is taxiing and may take off soon" : "";
            return now.isEmpty() ? about : now + (about.isEmpty() ? "" : ". " + about);
        }
    }

    Rare more;  // The types that aren't rare but worth a visit; null until they are read.
    Random random = new Random();
    private final Map<String, Long> been = new HashMap<>();  // Addresses, ships, kinds and titles, and when. Running time, as all here.
    private List<Stop> stops = new ArrayList<>();
    private final Map<String, Stop> parked = new HashMap<>();  // Those on the ground, by address, also once they are switched off: one that rolls again after a while is about to take off.
    private long foundAt = -LIST_MS, listedAt;
    private List<Plane> listed;    // What adsb.lol said last about who flies.
    private Livery.Book tailsOf;
    private final List<String> tails = new ArrayList<>();
    private int last = -1;         // The group of the last stop.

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

    // ------------------------------------------------------------ what it has seen

    /** For the next start: what it has seen and when, by the clock. */
    String keep(long now, long clock) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, Long> e : been.entrySet()) out.append(out.length() > 0 ? "\n" : "").append((clock - (now - e.getValue())) / 60000).append(' ').append(e.getKey());
        return out.toString();
    }

    /** What keep() made before the start. One from later than now, when the clock was wrong, counts from now on. */
    void kept(String from, long now, long clock) {
        for (String l : from.split("\n")) try {
            int cut = l.indexOf(' ');
            long ago = Math.max(0, clock - Long.parseLong(l.substring(0, Math.max(0, cut))) * 60000);
            String what = l.substring(cut + 1);
            if (ago < KEPT_MS && !what.isEmpty() && !been.containsKey(what)) been.put(what, now - ago);
        } catch (NumberFormatException e) { }
        tidy(now);
    }

    /** Only the last few days, and never more than a few hundred. */
    private void tidy(long now) {
        for (java.util.Iterator<Long> it = been.values().iterator(); it.hasNext(); ) if (now - it.next() >= KEPT_MS) it.remove();
        if (been.size() <= KEPT) return;
        List<Long> all = new ArrayList<>(been.values());
        Collections.sort(all);
        long from = all.get(all.size() - KEPT);
        for (java.util.Iterator<Long> it = been.values().iterator(); it.hasNext(); ) if (it.next() < from) it.remove();
    }

    /** The addresses of a few of each type, and of more while there is room, to ask where they are. Any thread. */
    static String some(List<Plane> from, Set<String> types, Set<String> seen) {
        List<Plane> all = new ArrayList<>(from);
        Collections.shuffle(all);
        Map<String, Integer> of = new HashMap<>();
        List<String> few = new ArrayList<>(), more = new ArrayList<>(), down = new ArrayList<>();
        for (Plane p : all) {
            if (!types.contains(p.type) || !p.hex.matches("[0-9a-f]{6}") || seen.contains(p.hex)) continue;
            if (!p.airborne()) { down.add(p.hex); continue; }
            int had = of.containsKey(p.type) ? of.get(p.type) : 0;
            of.put(p.type, had + 1);
            (had < OF_A_TYPE ? few : more).add(p.hex);
        }
        few.addAll(more);
        few.addAll(down);
        return join(few.subList(0, Math.min(MOST, few.size())));
    }

    private static String join(List<String> all) {
        StringBuilder out = new StringBuilder();
        for (String s : all) out.append(out.length() > 0 ? "," : "").append(s);
        return out.toString();
    }

    // ------------------------------------------------------------ what was found

    /** Whether to look all over the world again. Until then, those that were found last are asked about, a few at a time. */
    boolean stale(long now) { return now - foundAt >= LIST_MS || !any(now); }

    /** The addresses of those that it may go to, one of each kind before others, in one question: who of them is about to land or to take off can't be known before. */
    String some(long now) {
        List<Stop> all = left(now, LIST_MS);
        Collections.shuffle(all, random);
        Set<String> kinds = new HashSet<>();
        List<String> first = new ArrayList<>(), rest = new ArrayList<>();
        for (Stop s : all) (kinds.add(s.kind) ? first : rest).add(s.plane.hex);
        int room = Math.max(AT_ONCE / 2, AT_ONCE - parked.size());
        if (first.size() + rest.size() > room) rest = rest.subList(0, Math.max(0, room - first.size()));
        first.addAll(rest);
        List<String> down = new ArrayList<>();
        for (Stop s : parked.values()) if (!recent(s.plane.hex, now, AGAIN_MS)) down.add(s.plane.hex);
        Collections.shuffle(down, random);
        first.addAll(down);
        return join(first.subList(0, Math.min(AT_ONCE, first.size())));
    }

    /** What was answered about those: where they are now. The ones that are gone are left out from here on. */
    void heard(String asked, List<Plane> flying, long now) {
        List<Stop> all = new ArrayList<>(stops);
        all.addAll(parked.values());
        Map<String, Plane> by = new HashMap<>();
        for (Plane p : flying) by.put(p.hex, p);
        for (Stop s : all) {
            if (!asked.contains(s.plane.hex)) continue;
            stops.remove(s);
            Plane p = by.get(s.plane.hex);
            if (p != null) put(new Stop(p, null, s.title, s.about, s.kind, s.group), now);
        }
        forget(now);
    }

    /** Those that stand for long, and those that were switched off and never came back. */
    private void forget(long now) { for (java.util.Iterator<Stop> it = parked.values().iterator(); it.hasNext(); ) if (now - it.next().stood > PARKED_MS) it.remove(); }

    /** To those that fly or to those on the ground. */
    private void put(Stop s, long now) {
        Stop had = parked.get(s.plane.hex);
        s.at = now;
        if (worth(s.plane, now)) { parked.remove(s.plane.hex); stops.add(s); }
        else if (down(s.plane, now)) { s.stood = had != null ? had.stood : now; parked.put(s.plane.hex, s); }
    }

    /** listed: a new list of who flies, or null. flying: those to choose from, or null when nobody could be asked. */
    void found(List<Plane> listed, List<Plane> flying, Livery livery, Rare rare, long now) {
        if (listed != null) { this.listed = listed; listedAt = now; }
        if (flying == null) return;
        List<Stop> all = new ArrayList<>();
        Set<String> had = new HashSet<>();
        for (Plane p : flying) {
            if (!worth(p, now) && !down(p, now) || !had.add(p.hex)) continue;
            Stop s = stop(p, livery.paintOf(p), livery.special(p), livery.airline(p), rare);
            if (s != null) all.add(s);
        }
        offer(all, now);
    }

    /** Aircraft were switched off: those that were found don't count any more, and afterwards it asks anew. */
    void ground() {
        stops = new ArrayList<>();
        parked.clear();
        listed = null;
        foundAt = -LIST_MS;
    }

    void offer(List<Stop> all, long now) {
        stops = new ArrayList<>();
        foundAt = now;
        for (Stop s : all) put(s, now);
        forget(now);
    }

    /** Whether it will be up for a few minutes yet, as far as that can be told. */
    static boolean worth(Plane p, long now) {
        return p.airborne() && p.age(now) < OLD_MS && Math.abs(p.lat) < 80 && !(p.altFt < 2500 && p.climbFpm < -300);
    }

    private static boolean down(Plane p, long now) { return !p.airborne() && p.age(now) < OLD_MS; }

    /**
     * Whether it should take off within minutes: it rolls, and has stood there for a while. Who rolls shortly after a landing goes to the gate. With
     * the traffic of a day of December 2026, 7 of 10 visits to such an aircraft saw it take off, half of them within 4 minutes. To wait for 40 or 60 minutes instead made that no better.
     */
    private boolean starts(Stop s, long now) { return now - s.at < FRESH_MS && now - s.stood >= STOOD_MS && s.plane.speedKt >= 3 && !recent(s.plane.hex, now, AGAIN_MS); }

    /**
     * Whether it should be on the ground within 5 to 20 minutes. Of 987 landings on a day of December 2026 half were at 3,500 feet 5 minutes before, at
     * 10,000 after 12 and at 15,000 after 16; of those that come down through these heights two of three land in that time.
     */
    static boolean lands(Plane p) { return p.altFt > 2500 && p.altFt < 18000 && p.climbFpm < -400; }

    /** How much longer than usual the map should stay with one that is coming down, in milliseconds from now: until it stands. 0 when it isn't. */
    static long down(Plane p, float aboveFt) { return p.airborne() && aboveFt < 12000 && p.climbFpm < -200 ? (long) (4 + aboveFt / 1000) * 60000 : 0; }

    /** null when there is nothing special about it. */
    Stop stop(Plane p, String paint, String special, String airline, Rare rare) {
        Rare.Kind k = rare.of(p, paint);
        if (k != null) return new Stop(p, null, k.title.replaceFirst(" is nearby$", ""), k.about, k.title, painted(p, rare) ? PAINT : RARE);
        if (!special.isEmpty() && tails.contains(p.reg)) {
            String what = (airline + " " + (p.desc.isEmpty() ? p.type : MapView.calm(p.desc))).trim();
            return new Stop(p, null, special, what + " in special paint", "paint " + (airline.isEmpty() ? paint : airline), rare.types().contains(p.type) || more.types().contains(p.type) ? TYPE : PAINT);
        }
        k = more.of(p, "");
        return k == null ? null : new Stop(p, null, k.title, k.about, k.title, TYPE);
    }

    /** Whether only its paint is rare, on an airliner as there are thousands. */
    private boolean painted(Plane p, Rare rare) {
        return !rare.tails().contains(p.reg) && !rare.types().contains(p.type) && !more.types().contains(p.type) && p.type.matches("(A[123]|B[37]|BCS|E[127]|CRJ|DH8|AT[47]).*");
    }

    // ------------------------------------------------------------ ships

    /** Canals, as boxes: south, west, north, east. Between their ends, without the piers and the places where ships wait. */
    private static final Object[][] CANALS = {
        {"the Panama Canal", 8.985, -79.97, 9.32, -79.55}, {"the Suez Canal", 29.97, 32.25, 31.22, 32.62},
        {"the Kiel Canal", 53.89, 9.16, 54.37, 10.13}, {"the Corinth Canal", 37.915, 22.965, 37.955, 23.01},
    };

    /** Waters that are worth seeing: the middle, how many km around it, and what follows "Sailing". */
    private static final Object[][] SIGHTS = {
        {57.8, -134.8, 330, "through Alaska's Inside Passage"}, {50.3, -125.5, 130, "the Inside Passage"}, {62.0, 6.2, 150, "among the fjords of Norway"}, {68.2, 14.5, 170, "past the Lofoten islands"},
        {70.6, 23.5, 200, "along the north of Norway"}, {78.5, 14.0, 250, "around Svalbard"}, {64.3, -22.8, 110, "off Iceland"}, {65.9, -19.5, 130, "off the north of Iceland"}, {62.0, -7.0, 70, "past the Faroe Islands"},
        {57.3, -6.6, 130, "past the Scottish isles"}, {36.9, 25.3, 170, "among the Greek islands"}, {38.9, 20.5, 90, "past the Greek islands"}, {43.0, 16.9, 130, "along the coast of Croatia"}, {42.45, 18.6, 25, "into the Bay of Kotor"},
        {40.65, 14.3, 45, "past Vesuvius and Capri"}, {38.2, 15.6, 30, "through the Strait of Messina"}, {43.55, 7.3, 60, "along the French Riviera"}, {41.2, 9.3, 40, "between Corsica and Sardinia"},
        {41.1, 29.05, 25, "through the Bosporus"}, {40.2, 26.4, 40, "through the Dardanelles"}, {36.0, -5.5, 50, "through the Strait of Gibraltar"}, {32.7, -17.0, 50, "off Madeira"}, {28.2, -16.0, 200, "among the Canary Islands"},
        {18.35, -64.75, 75, "past the Virgin Islands"}, {17.9, -62.9, 60, "past St. Maarten"}, {14.6, -61.1, 180, "along the Windward Islands"}, {12.3, -69.0, 90, "past Curacao"}, {19.9, -73.9, 90, "between Cuba and Haiti"},
        {24.6, -81.6, 60, "past the Florida Keys"}, {20.5, -86.95, 35, "past Cozumel"}, {16.4, -86.5, 50, "past Roatan"}, {22.88, -109.9, 30, "around Cabo San Lucas"}, {20.8, -157.2, 260, "among the islands of Hawaii"},
        {-17.2, -150.3, 170, "past Tahiti and Bora Bora"}, {-53.6, -71.5, 170, "the Strait of Magellan"}, {-54.9, -68.5, 70, "the Beagle Channel"}, {-55.95, -67.3, 60, "around Cape Horn"}, {-48.5, -74.7, 330, "through the fjords of Chile"},
        {-64.5, -62.5, 300, "along Antarctica"}, {-54.4, -36.8, 120, "off South Georgia"}, {-22.95, -43.15, 20, "past Rio de Janeiro"}, {-45.3, 166.9, 110, "past the fjords of New Zealand"}, {-41.2, 174.3, 50, "through New Zealand's Cook Strait"},
        {-33.84, 151.25, 10, "through Sydney Harbour"}, {-18.5, 147.3, 260, "along the Great Barrier Reef"}, {-8.5, 119.6, 60, "past Komodo"}, {20.8, 107.1, 40, "into Ha Long Bay"}, {22.22, 114.15, 20, "past Hong Kong"}, {1.22, 103.9, 40, "through the Strait of Singapore"},
        {8.0, 98.4, 60, "past Phuket"}, {34.2, 133.3, 130, "through Japan's Inland Sea"}, {40.62, -74.04, 14, "past New York"}, {37.81, -122.48, 12, "past the Golden Gate"}, {48.3, -69.3, 110, "up the Saint Lawrence"},
    };
    private static final double HARBOR_KM = 9, CLOSE_KM = 3.5;
    private static final long SOON_MS = 12 * 60000, WATERS_MS = 12 * HOUR_MS;

    /** Cruise ships that something can be seen of, most of them heard lately, so that the map shows where they really are. Never one that only lies in port. */
    static List<Ship> ships(long clock) {
        List<Ship> out = new ArrayList<>();
        for (Ship s : Ship.all) if (sight(s, clock) != null) out.add(s);
        return out;
    }

    /** What there is to see of a ship, or null. */
    static Stop sight(Ship s, long clock) {
        if (s.guest() || s.line.isEmpty()) return null;
        Ship.Place p = s.place(clock);
        if (p.how != Ship.SAILING && p.how != Ship.DOCKED && p.how != Ship.STILL) return null;
        // There it also counts when it is an estimate, and when it lies still: in a lock it does, and a port may be close.
        for (Object[] c : CANALS) if (p.lat > num(c[1]) && p.lon > num(c[2]) && p.lat < num(c[3]) && p.lon < num(c[4])) return stop(s, "On its way through " + c[0], CANAL);
        if (p.guess && (p.how != Ship.SAILING || clock - s.heard > WATERS_MS)) return null;
        if (p.how == Ship.DOCKED) return p.in != null && s.sails > clock - SOON_MS && s.sails < clock + SOON_MS ? stop(s, "About to leave " + p.in.name, HARBOR, 2.5) : null;
        Scenic.Scene place = Harbor.sight(p);  // Of the livery file. The wide ones have better words below.
        if (place != null && place.small()) return stop(s, "Sailing by " + place.name, CANAL);
        if (p.how != Ship.SAILING || s.speed < 2) return null;
        Ship.Port near = Ship.near(p.lat, p.lon, HARBOR_KM);
        if (near != null && !p.guess) {
            boolean comes = near == s.to || near != s.from && s.course >= 0 && Math.abs(Sea.turn(s.course, Geo.bearing(p.lat, p.lon, near.lat, near.lon))) < 70;
            if (comes || near == s.from) return stop(s, (comes ? "Coming in to " : "Just leaving ") + near.name, HARBOR, Geo.km(p.lat, p.lon, near.lat, near.lon) < CLOSE_KM ? 2.5 : 1);
        }
        for (Object[] w : SIGHTS) if (Math.abs(p.lat - num(w[0])) < 4 && Geo.km(p.lat, p.lon, num(w[0]), num(w[1])) < num(w[2])) return stop(s, "Sailing " + w[3], WATERS);
        if (p.guess) return null;
        return stop(s, s.to != null ? "On the way to " + s.to.name : "At sea", SEA);
    }

    private static double num(Object o) { return ((Number) o).doubleValue(); }
    private static Stop stop(Ship s, String what, int group) { return stop(s, what, group, 1); }
    private static Stop stop(Ship s, String what, int group, double weight) {
        Stop o = new Stop(null, s, s.name, s.line + ". " + what, "ships of " + s.line, group);
        o.weight = weight;
        return o;
    }

    /** Whether it is so close to its berth that the map should wait until it has tied up. */
    static boolean docks(Ship s, long clock) {
        Ship.Place p = s.place(clock);
        return p.how == Ship.SAILING && s.to != null && s.speed > 0.5 && Geo.km(p.lat, p.lon, s.to.lat, s.to.lon) < 4;
    }

    // ------------------------------------------------------------ choosing

    /** The next stop, or null when there is none now. asking: aircraft may be known in a moment, and who of them is about to land. */
    Stop next(long now, long clock, List<Ship> ships, boolean asking) { return next(now, clock, ships, Collections.<Stop>emptyList(), asking); }

    Stop next(long now, long clock, List<Ship> ships, List<Stop> trains, boolean asking) {
        List<Stop> all = left(now, FRESH_MS);
        for (Stop s : parked.values()) if (starts(s, now)) all.add(s);
        if (all.isEmpty() && asking) return null;
        for (Ship s : ships) if (!recent(s.id(), now, AGAIN_MS)) { Stop o = sight(s, clock); if (o != null) all.add(o); }
        for (Stop s : trains) if (!recent(s.train, now, AGAIN_MS)) all.add(s);
        for (int least = 0; least < 4; least++) {  // First another group and a kind that has rested; then one that has rested less; then the same group too; then whatever there is.
            Stop s = draw(all, now, least);
            if (s == null) continue;
            last = s.group();
            been.put(s.id(), now);
            been.put(s.kind, now);
            been.put(s.title, now);
            tidy(now);
            return s;
        }
        return null;
    }

    /** One of a group, by how often that should come, then one of those. */
    private Stop draw(List<Stop> from, long now, int least) {
        Map<Integer, List<Stop>> groups = new java.util.TreeMap<>();
        Map<String, Integer> many = new HashMap<>();
        for (Stop s : from) {
            int g = s.group();
            if (least < 2 && g == last && g != CANAL || least < 3 && tired(s, now, least > 0)) continue;
            if (!groups.containsKey(g)) groups.put(g, new ArrayList<Stop>());
            groups.get(g).add(s);
            String kind = g + s.kind;
            many.put(kind, many.containsKey(kind) ? many.get(kind) + 1 : 1);
        }
        if (groups.isEmpty()) return null;
        List<Integer> g = new ArrayList<>(groups.keySet());
        double[] often = new double[g.size()];
        for (int i = 0; i < often.length; i++) {  // Less often when there are only one or two: every frame in the house would go there.
            int n = groups.get(g.get(i)).size();
            often[i] = OFTEN[g.get(i)] * (g.get(i) == CANAL ? 1 : n / (n + 3.0));
        }
        List<Stop> l = groups.get(g.get(pick(often)));
        often = new double[l.size()];
        for (int i = 0; i < often.length; i++) {  // Thirty A380s together come about five times as often as the only MD-11.
            Stop s = l.get(i);
            often[i] = s.weight / Math.sqrt(many.get(s.group() + s.kind)) * (s.group == PAINT ? 0.3 : 1) * (recent(s.title, now, KEPT_MS) ? 0.4 : 1);  // Also of those that land, rather a jumbo than another airliner.
        }
        return l.get(pick(often));
    }

    private int pick(double[] often) {
        double all = 0;
        for (double o : often) all += o;
        double at = random.nextDouble() * all;
        for (int i = 0; i < often.length; i++) if ((at -= often[i]) < 0) return i;
        return often.length - 1;
    }

    /** Whether it has shown one like this lately: for the rare ones and for paints within a day, else within hours. */
    private boolean tired(Stop s, long now, boolean less) {
        return recent(s.kind, now, (s.plane == null ? LINE_MS : KIND_MS) / (less ? 3 : 1)) || (s.group == RARE || s.group == PAINT) && recent(s.title, now, AGAIN_MS);
    }

    /** Whether there is an aircraft that it hasn't been to. */
    boolean any(long now) { return !left(now, LIST_MS).isEmpty(); }

    /** Aircraft that it hasn't been to for a day. known: how long ago they were heard of at most. */
    private List<Stop> left(long now, long known) {
        List<Stop> out = new ArrayList<>();
        for (Stop s : stops) if (now - s.at < known && !recent(s.plane.hex, now, AGAIN_MS)) out.add(s);
        return out;
    }

    private boolean recent(String what, long now, long ms) {
        Long at = been.get(what);
        return at != null && now - at < ms;
    }
}
