package com.flightframe;

import android.os.SystemClock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Keeps the aircraft list, and decides when to follow a watched tail number. Main thread only. */
final class Tracker implements Feed.Listener {
    static final class Watch {
        final String tail;
        Plane plane;           // Last report, or null if never seen.
        long seenAt = -1;      // elapsedRealtime of the last report while transmitting.
        long checkedAt = -1;
        boolean skip;          // Stopped by hand: leave this flight alone, follow the next one.
        long upAt = -1;        // elapsedRealtime of the last report in the air.
        boolean passed;        // Already up when another was picked by hand: that choice stands for this flight.
        boolean aside;         // Already up when somebody started the world tour, which it doesn't interrupt.
        boolean go;            // Just chosen from the search, and not known yet whether it is up: go to it if so.
        long guessedAt = -1;   // elapsedRealtime when it was taken to be down for being quiet since far out, or -1.
        boolean lost;          // It went quiet in the air, and that is what the list says of it.
        boolean carried;       // Not heard for a while: shown where it should be by now.
        double due;            // When it should land, in Unix seconds, or 0,
        Airports.Airport to;   // and where.
        final Trip trip;       // For a flight that was looked up; tail is then its number.
        Watch(String tail) { this(tail, null); }
        Watch(String tail, Trip trip) { this.tail = tail; this.trip = trip; }
        boolean live() { return plane != null && SystemClock.elapsedRealtime() - seenAt < 120000; }
        boolean flying() { return live() && plane.airborne(); }
        /** Whether it is on the map, be it only by estimate. */
        boolean shows() { return live() || carried; }

        String state(Plane followed, Airports airports) {
            if (carried) return "Estimated";
            if (followed != null && plane == followed) return "Following now";
            if (live()) return plane.airborne() ? "In the air" : Stage.taxiing(plane, airports, SystemClock.elapsedRealtime()) ? "Taxiing" : "On the ground";
            if (seenAt >= 0) return "Last seen " + ago(SystemClock.elapsedRealtime() - seenAt);
            return checkedAt >= 0 ? "Not flying" : "Checking\u2026";
        }

        private static String ago(long ms) {
            long m = Math.max(1, ms / 60000);
            return m < 60 ? m + " min ago" : m < 1440 ? m / 60 + " h ago" : m / 1440 + " d ago";
        }
    }

    interface Host {
        void onFollowChanged();
        /** Nothing else has the map: back to the watched airport where it rests. False when that can't be done just now. */
        default boolean onRest(Airports.Airport a) { return false; }
        /** The watched airport has had the map long enough while something else is followed. */
        default void onMakeRoom() { }
        void onClosed();  // Somebody closed what the map was at.
        void onAirportNews(Airports.Airport airport, String title, String detail);
        void onMessage(String title, String detail, boolean important);
        /** Points out a rare aircraft. False when there is something else to read just now. */
        boolean onRare(Plane p, String title, String detail);
        /** Whether there is a message that airport news should wait for. */
        default boolean onReading() { return false; }
        /** Whether somebody is reading a card or has just touched the map. */
        boolean onBusy();
        /** Whether these are the night hours in which the screen is nearly dark. */
        boolean onDim();
    }

    static final int NEAR_KM = 402;  // 250 miles.
    private static final long LOST_MS = 6 * 60000, LANDED_MS = 2 * 60000;
    final Prefs prefs;
    final Feed feed;
    private final Host host;
    final Map<String, Plane> planes = new HashMap<>();
    final List<Watch> watches = new ArrayList<>();  // In order of priority: the first one flying is followed.
    final Map<String, String> airlines = new HashMap<>();
    private final Map<String, String[]> tables = new HashMap<>();
    Airports airports;
    final List<Board> boards = new ArrayList<>();  // The airports being watched.
    Board open;                                    // The one whose card is open, watched or not.
    private static final long NEWS_GAP_MS = 45000, NEWS_OLD_MS = 60000;
    private static final class News { Board board; Board.Move move; long at; }
    private final List<News> news = new ArrayList<>();
    private long newsAt = -NEWS_GAP_MS;
    private Route route;
    final Flights flights;
    final Landings landings;
    final FlightLog log = new FlightLog();
    final Reports reports;
    final Ways ways;
    Rare rare;            // null until it is read.
    private String routeFor = "";
    private long routeAt;
    Livery livery;        // Also knows flight numbers.
    Sounds sounds;        // null until the map is there.
    private String extrasFor = "";
    private long extrasAt;
    private int extrasTries;  // How often it was asked for again: some aircraft have no path anywhere, for the whole flight.
    Sky sky;              // Everything in the air worldwide, a few minutes old at most while a wide view is open.
    int version;          // Goes up when aircraft arrive or leave.
    boolean wideView;     // Circles of a wide view come round less often, so aircraft are kept longer.
    Plane followed, selected;
    String followId;
    private Track track;           // The path of the followed aircraft, or of the tapped one while none is followed.
    private Track second;          // The path of one tapped while another is followed.
    private long followSeen, groundSince, prunedAt, checkedAt;
    private boolean flown;  // The followed one has been in the air while followed.

    private boolean planesOn;  // prefs.planes, as it was last seen here.

    Tracker(Prefs prefs, Host host) {
        this.prefs = prefs;
        this.host = host;
        feed = new Feed(this);
        planesOn = prefs.planes;
        feed.aircraft(planesOn);
        toured = prefs.tour;
        recall.unpack(prefs.stops(), System.currentTimeMillis());
        heldBefore = held();
        tourFrom = SystemClock.elapsedRealtime() + 2 * 60000;  // First the map itself.
        flights = new Flights(feed::ask, () -> routeFor = "");
        landings = new Landings(prefs, flights, feed::ask);
        landings.log = log;
        reports = new Reports(flights, feed::askWeather, pressure);
        ways = new Ways(feed::ask);
        tailsChanged();
    }

    /**
     * Aircraft may have been switched on or off. While they are off nothing about them is asked for, kept, followed or told: the
     * lists of watched ones and of airports are empty here, and stay as they are in the settings.
     */
    void aircraft() {
        if (planesOn == prefs.planes) return;
        planesOn = prefs.planes;
        feed.aircraft(planesOn);
        if (!planesOn) {
            if (open != null) host.onMakeRoom();
            if (followed != null) stopFollowing(false);
            select(null);
            next(next != null && next.plane != null ? null : next);
            tour.ground();
            distress.forget();
            news.clear();
            pointed = null;
            sky = null;
            planes.clear();
            if (guest.isEmpty() && !santa) host.onFollowChanged();  // Also closes a log. What else the map follows keeps its zoom.
        }
        tailsChanged();
        airportsChanged();
        version++;
    }

    void tailsChanged() {
        List<Watch> old = new ArrayList<>(watches);
        watches.clear();
        if (prefs.planes) for (Trip t : prefs.trips) {  // First, so that they are followed before the tails.
            Watch w = null;
            for (Watch o : old) if (o.trip == t) w = o;
            watches.add(w == null ? new Watch(t.number, t) : w);
        }
        if (prefs.planes) for (String t : prefs.tails) {
            Watch w = null;
            for (Watch o : old) if (o.trip == null && o.tail.equals(t)) w = o;
            watches.add(w == null ? new Watch(t) : w);
        }
        asking = "";
        askFor();
    }

    private String asking = "";

    /** Tells the feed what to look for: every tail, and the flights whose day it is. */
    private void askFor() {
        long now = System.currentTimeMillis();
        List<String> ids = new ArrayList<>();
        for (Watch w : watches) if (w.trip == null) ids.add("r:" + w.tail); else if (w.trip.open(now)) ids.add("c:" + android.text.TextUtils.join(" ", w.trip.asks()));
        String all = ids.toString();
        if (all.equals(asking)) return;
        asking = all;
        feed.watch(ids);
        view();
    }

    /** Puts a flight at the top of the list. p: its aircraft when that is in sight already, or null. */
    void add(Trip t, Plane p) {
        for (Iterator<Trip> it = prefs.trips.iterator(); it.hasNext(); ) if (it.next().number.equals(t.number)) it.remove();
        landings.forget(t.number);
        prefs.trips.add(0, t);
        prefs.save();
        tailsChanged();
        goTo(t.number, p);
    }

    /**
     * Somebody chose this one from the search: if it is in the air the map goes there, whatever is followed now and
     * whatever the settings say about following by itself. name: the tail or flight number. p: what the search found, or null.
     */
    void goTo(String name, Plane p) {
        if (!prefs.planes) return;
        Watch w = null;
        for (Watch o : watches) if (o.trip == null ? Prefs.sameTail(o.tail, name) : o.tail.equals(name)) { w = o; break; }
        if (p == null) {  // The next answer about it tells.
            if (w != null) w.go = w.trip == null || w.trip.open(System.currentTimeMillis());
            return;
        }
        Plane known = take(p);
        if (!known.airborne() || known == followed && !touring && rushed == null) return;  // One that the tour only visits, or that is there for its emergency, is there to stay now.
        follow(known);
        inTheAir(name, known);
    }

    private void inTheAir(String name, Plane p) {
        String flight = livery == null ? "" : livery.flight(p);
        host.onMessage(prefs.called(name) + " is in the air", flight.isEmpty() ? "Now following" : "Now following flight " + flight, true);
    }

    void remove(Trip t) {
        Watch w = watchFor(followed);
        String called = prefs.called(t.number);
        prefs.trips.remove(t);
        landings.forget(t.number);
        prefs.save();
        tailsChanged();
        if (w != null && w.trip == t && followed != null && watchFor(followed) == null) moveOn("No longer watching " + called, "Back to the home view");
    }

    /** Flights that are over go away, and those of an earlier day are let go. */
    private void checkTrips() {
        long now = System.currentTimeMillis();
        if (!prefs.planes) { for (Trip t : new ArrayList<>(prefs.trips)) if (t.over(now)) remove(t); return; }
        for (Trip t : new ArrayList<>(prefs.trips)) if (t.over(now)) remove(t); else if (arrived(t, now)) finish(t);
        for (Trip t : prefs.trips) {  // On its day, whether the number still leaves at the same time.
            if (t.first > 0 || t.picked || t.calls.isEmpty() || now < t.from - 20 * 3600000L || now > t.until) continue;
            flights.want(t.calls.get(0));
            History h = flights.history(t.calls.get(0));
            if (h != null && h.ways.length < 2 && (t.start.isEmpty() || t.start.equals(h.leftFrom)) && t.heard(h.left)) { prefs.save(); version++; }
        }
        Watch w = watchFor(followed);
        Track path = path(followed);
        if (w != null && w.trip != null && path != null && path.fromTakeoff() && w.trip.early(path.start())) {
            w.trip.forget(followed.hex, now);
            w.plane = null;
            w.seenAt = -1;
            prefs.save();
            moveOn(prefs.called(w.tail) + " in the air is an earlier flight", "Still watching for the one you chose");
        }
        askFor();
    }

    private static final long GUESSED_MS = 15 * 60000;  // One that comes back after all must still be on the list.

    /** Whether it has landed for good: a moment ago as far as the frame saw, or by FreeFlightMap when nobody heard it here. */
    private boolean arrived(Trip t, long now) {
        if (t.first == 0) return false;
        if (t.landed > 0) return now - t.landed > LANDED_MS;
        for (Watch w : watches) if (w.trip == t) {
            if (w.live()) return false;
            // It would have been heard: somebody was listening all that time.
            long up = SystemClock.elapsedRealtime();
            if (w.guessedAt >= 0 && up - w.guessedAt > GUESSED_MS && up - answeredAt <= GAP_MS && steadySince <= w.guessedAt) return true;
        }
        Landings.Landing l = landings.of(t.number);
        // Without an airport it may only have gone out of hearing, over an ocean for one.
        return l != null && !l.own && !l.code.isEmpty() && l.at >= t.first && l.at > t.seen - 10 * 60000;
    }

    /** A flight that has landed leaves the list. A tail stays, for its next flight. */
    private void finish(Trip t) {
        String called = prefs.called(t.number);
        boolean here = false;
        Plane p = followed;
        for (Watch w : watches) here |= w.trip == t && followed != null && w.plane == followed;
        Landings.Landing l = landings.of(t.number);
        Airports.Airport a = l == null || airports == null ? null : airports.find(l.code);
        prefs.trips.remove(t);
        landings.forget(t.number);
        prefs.save();
        tailsChanged();
        version++;
        if (here && p.ground) moveOn(called + down(p), "Back to the home view");
        else if (here) moveOn(called + " has landed", a == null ? "Back to the home view" : "At " + place(a));  // Known from elsewhere: its signal was lost before.
        else host.onMessage(called + " has landed" + (a == null ? "" : " at " + a.shown()), "Taken off the list", false);
    }

    private boolean is(Watch w, Plane p) {
        if (w.trip == null) return !p.reg.isEmpty() && Prefs.sameTail(w.tail, p.reg);
        if (!w.trip.asks().contains(p.callsign) || !w.trip.open(System.currentTimeMillis())) return false;
        if (w.trip.ruledOut(p, System.currentTimeMillis())) return false;
        if (!w.trip.call.isEmpty() || livery == null) return !w.trip.call.isEmpty();
        int flies = livery.flies(p, w.trip.number.substring(0, 2));
        return flies > 0 || flies == 0 && onItsWay(w.trip, p);
    }

    /** Nobody knows whom it flies for: then it has to be about where that flight goes. */
    private boolean onItsWay(Trip t, Plane p) {
        Airports.Airport a = airports == null ? null : airports.find(t.start), b = airports == null ? null : airports.find(t.end);
        if (a == null || b == null) return false;
        return Geo.onWay(a.lat, a.lon, p.lat, p.lon, b.lat, b.lon);
    }

    private Watch watchFor(Plane p) {
        if (p != null) for (Watch w : watches) if (is(w, p)) return w;
        return null;
    }

    /** What a watched one that isn't in sight is doing. brief: for the list on the map; then null for a tail nothing is known of. */
    String parked(Watch w, boolean brief) {
        Landings.Landing l = landings.of(w.tail);
        long now = System.currentTimeMillis();
        if (w.trip != null && (l == null || l.at < w.trip.first)) { Times.Zone z = zone(w.trip.start); return w.trip.state(now, brief, clock(z), z); }
        if (l == null) return brief ? null : w.state(followed, airports);
        Airports.Airport a = w.trip == null || airports == null ? null : airports.find(l.code);
        String code = a == null ? l.code : a.shown();  // Travelers know the short code.
        Times.Zone z = zone(l.code);
        return brief ? Landings.brief(l, code, now, clock(z), z) : Landings.full(l, code, now, clock(z), z);
    }

    private Route.Clock clock(Times.Zone place) { return t -> prefs.time((long) (t * 1000), place); }

    private final Map<String, Times.Zone> zones = new HashMap<>();

    /** The clock at an airport or a small field, or null. Finding a small one takes a while, and the list asks often. */
    Times.Zone zone(String code) {
        if (airports == null || code == null || code.isEmpty()) return null;
        if (!zones.containsKey(code)) {
            Airports.Airport a = airports.find(code);
            if (a == null) a = airports.named(code, prefs.homeLat, prefs.homeLon);
            if (zones.size() > 200) zones.clear();
            zones.put(code, a == null ? null : a.zone());
        }
        return zones.get(code);
    }

    /** The nickname of this aircraft, or of the flight it is on; "" without one. */
    String nickname(Plane p) {
        for (Watch w : watches) if (w.plane == p && !prefs.nickname(w.tail).isEmpty()) return prefs.nickname(w.tail);
        return "";
    }

    /** What to call it in a message: a flight that was looked up by its number, whichever aircraft flies it. */
    private String called(Plane p) {
        for (Watch w : watches) if (w.plane == p && w.trip != null) return prefs.called(w.tail);
        String n = nickname(p);
        return !n.isEmpty() ? n : p.reg.isEmpty() ? p.label() : p.reg;
    }

    private String calls(Board.Move m) {
        String n = nickname(m.plane);
        return n.isEmpty() ? m.name : n;
    }

    /** Place on the list, 0 first. Aircraft that aren't on it come after all that are. */
    private int rank(Plane p) {
        int i = watches.indexOf(watchFor(p));
        return i < 0 ? watches.size() : i;
    }

    private boolean wanted(Watch w) {
        if (exploring && w.aside) return false;
        if (!guest.isEmpty() && !boat() || waits()) return false;  // A launch comes before them too, but not before one picked by hand.
        if (santa || santaDue()) return false;  // He comes before all others, and a hand-picked one stands until it lands.
        if (w.trip != null) return (prefs.autoFollow || w.trip.picked) && !w.skip && w.flying();  // However far away.
        return prefs.autoFollow && !w.skip && w.flying()
                && !(prefs.nearOnly && prefs.hasHome && Geo.km(prefs.homeLat, prefs.homeLon, w.plane.lat, w.plane.lon) > NEAR_KM);
    }

    // ------------------------------------------------------------ choices

    void select(Plane p) {
        selected = p;
        sortPaths();
        if (p == null) { if (followed == null) feed.follow(null); return; }
        keep(p);
        view();
        if (followed != null) { if (p != followed) loadExtras(p); return; }
        // Its card needs type and owner, which the worldwide picture lacks.
        feed.follow(p.wide ? "h:" + p.hex : null);
        loadExtras(p);
    }

    /** The path of this aircraft, or null while it isn't here. */
    Track path(Plane p) {
        return p == null ? null : track != null && track.hex.equals(p.hex) ? track : second != null && second.hex.equals(p.hex) ? second : ahead != null && ahead.hex.equals(p.hex) ? ahead : null;
    }

    /** After another was followed or tapped: each path goes where it belongs now, and others are dropped. */
    private void sortPaths() {
        Track first = path(followed != null ? followed : selected), other = followed == null ? null : path(selected);
        track = first;
        second = other == first ? null : other;
        feed.chosen = (followed == null ? "" : followed.hex + " ") + (selected == null ? "" : selected.hex) + " " + prepared;
    }

    /** One from the worldwide picture becomes an aircraft like any other once it is chosen. */
    private void keep(Plane p) { if (planes.get(p.hex) != p) planes.put(p.hex, p); }

    /** The aircraft whose card is open: the tapped one, else the followed one unless an airport's card is in its place. */
    Plane shown() { return selected != null ? selected : open != null ? null : followed; }

    // ------------------------------------------------------------ where the map rests

    // The watched airport or port that was chosen last keeps the map as an aircraft does, but everything that moves goes first, and
    // afterwards the map comes back to it. It is let go when it is closed by hand or taken off the list.
    private static final long ROOM_MS = 5 * 60000;
    private long restedAt;
    private String heldBefore = "", leaving = "", leavingName = "";  // leaving: a place that was taken off the list while the map was there. It stays for a moment, for somebody who changes their mind.

    /** What the map knows of trains. */
    interface Rides {
        /** The one that runs by this number now, as the map follows it, or null. */
        String running(String key);
        String name(String key);
        /** Whether the map can go to this watched station: it is known, and its trains are switched on. */
        default boolean station(String id) { return false; }
        /** Trains worth a stop of the tour. */
        List<Tour.Stop> sights();
    }
    Rides rides;

    /** A watched train that is under way, of several the one chosen last, or "". Each day another one runs by its number. */
    private String riding() {
        if (!prefs.trains || rides == null) return "";
        if (rides.running(prefs.held) != null) return prefs.held;
        for (String s : prefs.rides) { String key = s.substring(0, s.indexOf(' ')); if (rides.running(key) != null) return key; }
        return "";
    }

    private boolean listed(String place) {
        if (place.startsWith("T")) return prefs.rides(place);
        if (platform(place)) return prefs.station(place);
        return place.length() > 1 && (place.charAt(0) == 'A' ? prefs.airports : prefs.ports).contains(place.substring(1));
    }

    /** Whether that is a station. */
    private static boolean platform(String place) { return place.startsWith("V") || place.startsWith("M@"); }

    /** Chosen by hand. One that isn't watched is only looked at. */
    void hold(String place) {
        place = Train.key(place);
        if (!listed(place)) return;
        exploring = false;
        if (place.equals(prefs.held)) return;
        prefs.held = heldBefore = place;
        prefs.save();
    }

    void unwatched(String place) { place = Train.key(place); letGo(place); leaving = place; leavingName = ""; }
    /** A station, whose name was only on the list. */
    void unwatched(String place, String name) { unwatched(place); leavingName = name; }

    /** Closed by hand, or taken off the list. */
    void letGo(String place) {
        if (prefs.held.isEmpty() || !prefs.held.equals(Train.key(place)) && !(prefs.held.startsWith("T") && place.startsWith("T"))) return;
        prefs.held = "";
        prefs.save();
    }

    /** The place that keeps the map, or "" when there is none, also while what it belongs to is switched off. */
    String held() { return !listed(prefs.held) ? "" : platform(prefs.held) ? rides != null && rides.station(prefs.held) ? prefs.held : "" : prefs.held.charAt(0) == 'T' ? riding() : (prefs.held.charAt(0) == 'A' ? prefs.planes : prefs.ships) ? prefs.held : ""; }

    /** Whether the map is there now. */
    boolean resting() { String h = held(); return !h.isEmpty() && h.equals(where()); }

    private String where() { return open != null ? "A" + open.airport.code : Train.key(guest); }

    /** "Miami", or "". */
    private String placeName(String h) {
        if (h.isEmpty()) return "";
        if (h.charAt(0) == 'T') return rides == null ? "" : rides.name(h);
        if (platform(h)) return prefs.stationName(h);
        Ship.Port p = h.charAt(0) == 'D' ? Ship.port(h.substring(1)) : null;
        Airports.Airport a = h.charAt(0) == 'A' && airports != null ? airports.find(h.substring(1)) : null;
        return p != null ? p.name : a != null ? a.shown() : h.substring(1);
    }

    /** About once a second: to that place when nothing else has the map, and away from an airport for an aircraft that was followed before. */
    private void rest(long now) {
        if (now - restedAt < 1000) return;
        restedAt = now;
        if (!prefs.held.isEmpty() && !listed(prefs.held)) unwatched(prefs.held);
        if (!leaving.isEmpty()) {
            if (listed(leaving) || !leaving.equals(where())) leaving = "";
            else if (now - touchedAt > LANDED_MS && !host.onBusy()) {
                String title = "No longer watching " + (!leavingName.isEmpty() ? leavingName : platform(leaving) ? "the station" : placeName(leaving));
                if (open != null) { host.onMakeRoom(); if (followed == null) host.onMessage(title, "Back to the home view", true); } else guestOver(title);
                leaving = "";
            }
        }
        String h = held();
        if (h.isEmpty() || !prefs.hasHome) { heldBefore = h; return; }
        if (touring && !exploring && !host.onBusy()) { guest = ""; stopFollowing(false); }  // The tour is for when the map has nowhere else to be.
        if (!h.equals(heldBefore)) {  // Added in the settings: from another place it goes there once they are closed.
            if (host.onBusy()) return;
            heldBefore = h;
            if (followed == null && !resting() && where().length() > 1 && "ADTVM".indexOf(where().charAt(0)) >= 0) { if (open != null) host.onMakeRoom(); else guest = ""; }
        }
        if (open != null) {
            if (followed != null && !touring && selected == null && resting() && now - touchedAt > ROOM_MS) host.onMakeRoom();
            return;
        }
        if (followed != null || selected != null || !guest.isEmpty() || santa || santaDue() || waits() || exploring || touring || watchedUp() || host.onBusy()) return;
        if (h.charAt(0) == 'A') {
            Airports.Airport a = airports == null ? null : airports.find(h.substring(1));
            if (a != null) host.onRest(a);
        } else if (h.charAt(0) == 'T') { if (host.onRest(null)) followGuest(rides.running(h), false); }
        else if ((platform(h) || Ship.port(h.substring(1)) != null) && host.onRest(null)) followGuest(h, false);
    }

    // ------------------------------------------------------------ airports

    /** The list of watched airports changed, or the airports have just been read. */
    void airportsChanged() {
        if (airports == null) return;
        List<Board> old = new ArrayList<>(boards);
        if (open != null) old.add(open);
        boards.clear();
        for (int i = 0; prefs.planes && i < prefs.airports.size(); i++) {
            Airports.Airport known = airports.named(prefs.airports.get(i), prefs.homeLat, prefs.homeLon);
            if (known != null) prefs.airports.set(i, known.code);  // "ORD" from a computer becomes KORD.
            String code = prefs.airports.get(i);
            Board b = null;
            for (Board o : old) if (o.airport.code.equals(code)) b = o;
            if (b == null && known != null) b = new Board(known);
            if (b != null && !boards.contains(b)) boards.add(b);
        }
        listen();
    }

    void openAirport(Airports.Airport a) {
        open = null;
        if (a != null) {
            for (Board b : boards) if (b.airport.code.equals(a.code)) open = b;
            if (open == null) open = new Board(a);
            select(null);
        }
        listen();
    }

    boolean watchesAirport(String code) {
        for (Board b : boards) if (b.airport.code.equals(code)) return true;
        return false;
    }

    private List<Board> live() {
        List<Board> all = new ArrayList<>(boards);
        if (open != null && !all.contains(open)) all.add(open);
        return all;
    }

    private void listen() {
        List<double[]> places = new ArrayList<>();
        for (Board b : live()) places.add(new double[] {b.airport.lat, b.airport.lon});
        view();  // First, or the first answer about a new airport would be thrown away.
        feed.stations(places);
        loadRoutes();
    }

    private void loadRoutes() {
        long now = SystemClock.elapsedRealtime();
        List<String> codes = new ArrayList<>();
        for (Board b : live()) {
            if (b.routesAt >= 0 && now - b.routesAt < (b.routes == null ? 5 * 60000L << b.routeTries : 7 * 86400000L)) continue;
            b.routeTries = b.routesAt < 0 ? 0 : Math.min(4, b.routeTries + 1);  // 4.5 MB, when it was the download that failed.
            b.routesAt = now;
            codes.add(b.airport.code);
        }
        if (!codes.isEmpty()) feed.routes(codes);
    }

    @Override public void onRoutes(String code, Map<String, String[]> routes) {
        for (Board b : live()) if (b.airport.code.equals(code)) { b.routes = routes; b.routeTries = 0; }
    }

    private void updateBoards() {
        if (airports == null) return;
        long now = SystemClock.elapsedRealtime();
        for (Board b : live()) {
            List<Board.Move> fresh = b.update(planes.values(), airports, now, System.currentTimeMillis());
            if (!prefs.airportAlerts || !boards.contains(b)) continue;
            for (Board.Move m : fresh) {
                News n = new News();
                n.board = b; n.move = m; n.at = now;
                news.add(n);
            }
        }
    }

    /** One announcement at a time, with a rest in between: what comes in meanwhile is told together. */
    private void announce(long now) {
        for (Iterator<News> it = news.iterator(); it.hasNext(); ) if (now - it.next().at > NEWS_OLD_MS) it.remove();
        if (news.isEmpty() || now - newsAt < NEWS_GAP_MS || host.onReading()) return;
        newsAt = now;
        Board b = news.get(0).board;
        List<Board.Move> landing = new ArrayList<>(), left = new ArrayList<>();
        for (Iterator<News> it = news.iterator(); it.hasNext(); ) {
            News n = it.next();
            if (n.board != b) continue;
            it.remove();
            (n.move.state == Board.LEFT ? left : landing).add(n.move);
        }
        if (!prefs.airportAlerts || !boards.contains(b)) return;
        String at = b.airport.shown();
        if (landing.size() + left.size() == 1) {
            boolean in = left.isEmpty();
            Board.Move m = in ? landing.get(0) : left.get(0);
            String type = MapView.calm(m.plane.desc.isEmpty() ? m.plane.type : m.plane.desc);
            String far = m.place.isEmpty() ? "" : (in ? "From " : "To ") + m.place;
            host.onAirportNews(b.airport, calls(m) + (in ? " is landing at " : " just left ") + at, far + (far.isEmpty() || type.isEmpty() ? "" : " \u00b7 ") + type);
            return;
        }
        String title = landing.isEmpty() ? left.size() + " just left " + at
                : landing.size() + " landing at " + at + (left.isEmpty() ? "" : ", " + left.size() + " just left");
        landing.addAll(left);
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < landing.size() && i < 4; i++) names.append(i > 0 ? ", " : "").append(calls(landing.get(i)));
        if (landing.size() > 4) names.append(" and ").append(landing.size() - 4).append(" more");
        host.onAirportNews(b.airport, title, names.toString());
    }

    /** Picked by hand. Stays until it is over, or until one higher on the list takes off. */
    void follow(Plane p) {
        tourLeft("Now following " + called(p));
        picking = true;
        for (Watch w : watches) { w.passed = w.flying() && w.plane != p; w.go = false; }
        santa = false;
        if (!guest.isEmpty()) guestSkips.add(guest);
        start(p);
        byHand = true;
        picking = false;
    }

    boolean picking;  // Somebody is choosing what to follow just now: the map keeps its zoom.

    private void start(Plane p) {
        if (p != followed) endDrill();
        rushed = null;
        touring(false);
        keep(p);
        byHand = false;
        guest = "";
        followed = p;
        selected = null;
        sortPaths();
        open = null;  // The map leaves for the aircraft.
        listen();
        followId = p.reg.isEmpty() ? "h:" + p.hex : "r:" + p.reg;
        followSeen = SystemClock.elapsedRealtime();
        groundSince = 0;
        flown = p.airborne();
        Watch w = watchFor(p);
        if (w != null) w.skip = false;
        feed.follow(followId);
        loadExtras(p);
        host.onFollowChanged();
    }

    void stopFollowing(boolean byHand) {
        if (byHand) exploring = false;
        touring(false);
        Watch w = watchFor(followed);
        if (w != null && byHand) w.skip = true;
        santa = false;
        if (byHand && santaEve != 0) {
            santaSkip = santaEve;
            if (!practising) { prefs.santaOff = santaEve; prefs.save(); }
        }
        if (byHand && !(followed != null && followed.drill)) hush();
        endDrill();
        rushed = null;
        // Stopping means going home, not on to the next watched aircraft that is already up.
        if (byHand) for (Watch other : watches) if (other.flying()) other.skip = true;
        for (Watch other : watches) { other.passed = false; if (byHand) other.go = false; }
        followed = null;
        followId = null;
        sortPaths();
        feed.follow(null);
        host.onFollowChanged();
    }

    // Santa stands at the top of the list while he is on his way, though he is no aircraft and takes nobody's place.
    boolean santa;            // The map is following him.
    private long santaEve;    // Of his flight now, or 0.
    private boolean byHand;   // The followed aircraft was picked by somebody.

    private long santaSkip;      // The one on which he was stopped by hand, also when that was only practice.
    private boolean practising;  // It is a practice flight, which says nothing about the real one.

    private boolean santaDue() { return santaEve != 0 && prefs.autoFollow && santaSkip != santaEve && (practising || prefs.santaOff != santaEve); }

    /** Called often. eve: the Christmas Eve he is flying on now, or 0. True when the map has just begun to follow him. */
    boolean santa(long eve, boolean practising) {
        if (eve != santaEve || practising != this.practising) {
            santaEve = eve;
            this.practising = practising;
            santaSkip = 0;
            if (eve == 0 && santa) { santa = false; host.onFollowChanged(); }
        }
        if (santa || !santaDue() || followed != null && byHand || !guest.isEmpty() && !boat() || waits()) return false;
        goWithSanta();
        return true;
    }

    /** He is off the list: for tonight, or this practice flight. A plane that is followed instead isn't let go. */
    void dismissSanta() {
        if (santa) stopFollowing(true);
        santa(0, false);
    }

    void followSanta() { picking = true; goWithSanta(); picking = false; }

    private void goWithSanta() {
        if (followed != null) stopFollowing(false);
        if (!practising && prefs.santaOff != 0) { prefs.santaOff = 0; prefs.save(); }
        santaSkip = 0;
        if (!guest.isEmpty()) { guestSkips.add(guest); guest = ""; }
        select(null);
        open = null;  // The map leaves for him.
        listen();
        santa = true;
        host.onFollowChanged();
    }

    // A rocket, a crew on its way home or a space station: what the map follows when it is neither an aircraft nor Santa.
    String guest = "";                      // Which one, by its name in Space; empty for none.
    long guestAt;                           // Since when.
    private String guestDue = "";  // The one that should be followed now by itself.
    private final Set<String> guestSkips = new HashSet<>();  // Sent away by hand.

    /** A cruise ship or a port is there for days, so it makes room for whatever the map would leave home for. */
    private boolean boat() { return mooring(guest); }

    /** Whether the map is at a ship, port or train only because somebody picked it once. It then doesn't pull the map away from a card that was opened later. */
    boolean justLooking() { return boat() && !touring && !resting(); }

    /** A launch that is still to come is likewise only looked at for a while. */
    private static boolean mooring(String id) { return Harbor.mine(id) || Railway.mine(id) || Subway.mine(id) || Space.ahead(id); }

    /** Whether a watched aircraft is up that the map would follow, were there no ship. */
    boolean watchedUp() { for (Watch w : watches) if (wanted(w)) return true; return false; }

    private boolean waits() { return !guestDue.isEmpty() && !guestSkips.contains(guestDue); }

    /** Called often. due: the one that is so important just now, or empty. busy: somebody is looking at something else. True when the map has just begun to follow it. */
    boolean guests(String due, boolean busy) {
        guestDue = due;
        if (due.isEmpty()) guestSkips.clear();
        if (!guest.isEmpty() && !boat() || !waits() || busy || followed != null && byHand) return false;
        followGuest(due, true);
        return true;
    }

    void followGuest(String id) { tourLeft("The map stays with what you picked"); picking = true; followGuest(id, true); picking = false; }

    /** picked: by somebody, or for being due; else the tour comes by. */
    private void followGuest(String id, boolean picked) {
        touring(false);
        if (followed != null) stopFollowing(false);
        santa = false;
        if (!guest.isEmpty() && !boat() && mooring(id)) guestSkips.add(guest);  // A ship picked during a launch: the launch doesn't take the map back.
        guestSkips.remove(id);
        select(null);
        open = null;  // The map leaves for it.
        listen();
        guest = id;
        guestAt = SystemClock.elapsedRealtime();
        if (picked && boat()) hush();  // A ship picked during an emergency stays.
        if (picked && boat()) for (Watch w : watches) { w.passed = w.flying(); w.go = false; }
        host.onFollowChanged();
    }

    /** Sent away by hand: the watched aircraft have the map again. */
    void stopGuest() {
        exploring = false;
        touring(false);
        tourFrom = SystemClock.elapsedRealtime() + IDLE_MS;
        guestSkips.add(guest);
        letGo(guest);
        guest = "";
        host.onFollowChanged();
        for (Watch w : watches) if (wanted(w)) { start(w.plane); break; }
        host.onClosed();
    }

    /** It is over: on to the next on the list that is up, else home. */
    void guestOver(String title) {
        touring(false);
        guest = guestDue = "";
        moveOn(title, "Back to the home view");
    }

    /** The followed one has landed or gone quiet: on to the next on the list that is up, else home. */
    private void moveOn(String title, String home) {
        String rest = placeName(held());
        if (!rest.isEmpty() && home.equals("Back to the home view")) home = "Back to " + rest;
        stopFollowing(false);
        tourFrom = Math.max(tourFrom, SystemClock.elapsedRealtime() + 60000);  // Home for a moment, so that this can be read.
        for (Watch w : watches) {
            if (!wanted(w)) continue;
            start(w.plane);
            host.onMessage(title, "Now following " + prefs.called(w.tail), true);
            return;
        }
        Distress.Case c = emergency(SystemClock.elapsedRealtime());
        if (c != null && !host.onBusy()) { rush(c); return; }
        host.onMessage(title, home, true);
    }

    private void loadExtras(Plane p) {
        if (path(p) == null) feed.track(p.hex);
        String about = p.hex + p.callsign;
        extrasTries = about.equals(extrasFor) ? Math.min(4, extrasTries + 1) : 0;
        extrasFor = about;
        extrasAt = SystemClock.elapsedRealtime();
        if (!p.callsign.isEmpty() && !airlines.containsKey(p.callsign)) feed.airline(p.callsign);
        if (Route.airline(p.callsign) && !tables.containsKey(p.callsign)) feed.table(p.callsign);
    }

    // ------------------------------------------------------------ reports

    private final Pressure pressure = new Pressure();
    private static final float LOW_FT = 12000, SURELY_FT = 350;  // This low above the runway, one that goes quiet has landed.

    /** Once it is low, one that is followed or watched is worth the weather report of an airport near it, if no other aircraft tells the air pressure. */
    private void askPressure(Plane p, long now) {
        if (p.ground || p.wide || !p.byPressure || airports == null || p.climbFpm > 250 || !(p.above < LOW_FT) || !Float.isNaN(pressure.feet(p.lat, p.lon, now))) return;
        Airports.Airport a = airports.best(p.lat, p.lon, 60, false, (b, km) -> b.kind == 'N' ? km + 20 : km);
        if (a != null) reports.tick(a);
    }

    private Plane take(Plane n) {
        Plane p = planes.get(n.hex);
        boolean was = p != null && p.airborne();
        if (p == null) { n.update(n); planes.put(n.hex, n); p = n; } else p.update(n);
        long at = SystemClock.elapsedRealtime();
        pressure.hear(p);
        pressure.correct(p, airports, at);
        p.hovering = p.hovers(airports, was);
        p.judge(airports, at);
        distress.seen(p);
        boolean chosen = p == followed || p == selected;
        boolean tracked = p == followed && !touring, looked = false;
        for (Watch w : watches) if (is(w, p)) {
            looked |= w.checkedAt >= 0 && SystemClock.elapsedRealtime() - w.checkedAt < 5 * 60000;
            report(w, p);
            chosen = tracked = true;
        }
        if (chosen && p.field == null && p.airborne() && !p.wide && airports != null) {
            Airports.Airport a = Stage.shortFinal(p, airports, p == (selected != null ? selected : followed) && route != null && routeFor.startsWith(p.hex + p.callsign) ? route.to : null);
            if (a == null && p.landing != null && p.altFt - p.landing.field.elevation < SURELY_FT) a = p.landing.field;
            if (a != null) p.approaching(a); else if (looksFor(p)) p.valley = Stage.valley(p, airports, bound(p), top(p));
        }
        if (chosen && airports != null) p.above = airports.above(p.lat, p.lon, p.altFt);
        if (tracked && looksFor(p)) askPressure(p, at);
        if (tracked) heard(p, looked);
        if (p == followed) followReport(p);
        Track path = path(p);
        if (chosen) goesAround(p);
        if (path != null && p.downAt == 0) {  // That it is down is only worked out: a go-around must not begin at that field.
            long now = SystemClock.elapsedRealtime();
            path.append(p, (System.currentTimeMillis() - p.age(now)) / 1000.0);
        }
        if (tracked || p == followed) tellGoAround(p);
        // Again when it starts a flight under a new number, or when something didn't load.
        if (p == (selected != null ? selected : followed) && Route.airline(p.callsign) && (!extrasFor.equals(p.hex + p.callsign)
                || ((path == null || !tables.containsKey(p.callsign)) && SystemClock.elapsedRealtime() - extrasAt > 60000L << extrasTries))) loadExtras(p);
        return p;
    }

    // ------------------------------------------------------------ go-arounds

    private static final long LATELY_S = 240;
    private final Map<String, Double> roundTold = new HashMap<>();  // By address: when the last one was that people were told of.

    private void goesAround(Plane p) {
        if (p.wide || p.downAt > 0 || p.guessed || airports == null) return;
        if (p.rounds == null) p.rounds = new GoArounds();
        p.rounds.sure = GoArounds.sure(p.category);
        p.rounds.add(new Track.Fix((System.currentTimeMillis() - p.age(SystemClock.elapsedRealtime())) / 1000.0, p.lat, p.lon, p.ground ? 0 : Track.air(p.sentFt())), airports);
    }

    /** Where it went around on this flight, oldest first. The path knows more than the reports: it began before the frame looked. */
    List<GoArounds.One> goArounds(Plane p) {
        Track path = path(p);
        List<GoArounds.One> all = p.rounds == null ? java.util.Collections.<GoArounds.One>emptyList() : p.rounds.all;
        if (airports == null || !GoArounds.can(p.category)) return java.util.Collections.emptyList();
        if (path == null) return all;
        List<GoArounds.One> more = path.goArounds(airports, GoArounds.sure(p.category));
        return more.size() < all.size() ? all : more;
    }

    /** Only while it is news. When there is something else to read, with one of the next reports. */
    private void tellGoAround(Plane p) {
        List<GoArounds.One> all = goArounds(p);
        if (all.isEmpty() || !p.airborne()) return;
        GoArounds.One o = all.get(all.size() - 1);
        Double told = roundTold.get(p.hex);
        if (System.currentTimeMillis() / 1000.0 - o.t > LATELY_S || told != null && o.t - told < 60 || all.size() > 3 || host.onReading()) return;  // More than three is training.
        if (roundTold.size() > 40) roundTold.clear();
        roundTold.put(p.hex, o.t);
        version++;
        host.onMessage(called(p) + " went around at " + o.at, all.size() == 1 ? "It was about to land and is climbing away again" : "That is go-around number " + all.size() + " on this flight", true);
    }

    /** For the chime. One that is only guessed to have landed gets none. */
    private void heard(Plane p, boolean looked) {
        long now = SystemClock.elapsedRealtime();
        if (sounds != null && !p.wide && !p.guessed && (p.downAt > 0 || p.age(now) < 120000)) sounds.plane(p, looked, now);
    }

    /** Whether it is asked for wherever it is. One that is only tapped may go quiet because the map has moved away. */
    private boolean looksFor(Plane p) { return p == followed || watchFor(p) != null; }

    /** Where its flight goes, as far as that is known, or null. */
    private Airports.Airport bound(Plane p) {
        if (p == (selected != null ? selected : followed) && route != null && route.to != null && routeFor.startsWith(p.hex + p.callsign)) return route.to;
        for (Watch w : watches) if (w.trip != null && is(w, p)) return airports.find(w.trip.end);
        return null;
    }

    /** The highest it was, also before the frame first heard it. */
    private float top(Plane p) {
        float top = p.top;
        Track path = path(p);
        if (path != null) for (Track.Fix f : path.fixes) if (f.alt > top) top = f.alt;
        return top;
    }

    private void report(Watch w, Plane p) {
        long now = SystemClock.elapsedRealtime();
        w.checkedAt = now;
        if (p.age(now) > 120000 && p.downAt == 0) return;
        w.plane = p;
        w.seenAt = p.fixAt;
        w.carried = false;
        if (w.trip != null && !p.guessed) sighted(w.trip, p);
        if (w.guessedAt >= 0 && p.airborne() && now - w.guessedAt < 30 * 60000 && !leaves(w, p, now)) landings.takeBack(w.tail);  // Later it is the next flight.
        if (p.airborne()) { if (w.lost) landings.takeBack(w.tail); w.lost = false; }
        if (p.airborne()) w.upAt = p.fixAt;
        else if (p.ground && w.upAt >= 0) {
            // Unless it was out of sight for long: then it may have landed elsewhere in between.
            if (p.fixAt - w.upAt < 10 * 60000 && airports != null) {
                Airports.Airport at = p.downAt > 0 ? p.field : airports.best(p.lat, p.lon, 5, true, (a, km) -> km);
                if (w.trip == null && !p.guessed) log.landed(w.tail, path(p), at, p.category);
                if (w.trip == null || !p.guessed) landings.landed(w.tail, at, System.currentTimeMillis() - (p.downAt > 0 ? now - p.downAt : p.age(now)), p.guessed);
            }
            w.upAt = -1;
            w.lost = false;
        }
        w.guessedAt = p.guessed ? now : -1;
        if (!p.airborne() && !p.guessed) w.aside = false;
        if (w.trip != null && !p.airborne() && !p.guessed && w.trip.first > 0 && w.trip.landed == 0) { w.trip.landed = System.currentTimeMillis(); prefs.save(); }
        boolean go = w.go;
        w.go = false;
        if (!p.airborne()) { if (!p.guessed) w.skip = w.passed = false; return; }
        if (go && (p != followed || touring || rushed != null)) { follow(p); inTheAir(w.tail, p); return; }
        if (touring && p == followed && wanted(w)) { start(p); inTheAir(w.tail, p); return; }  // Put on the list during the visit.
        if (!wanted(w) || boat() && w.passed || followed != null && (w.passed || rank(p) >= rank(followed))) return;
        start(p);
        inTheAir(w.tail, p);
    }

    boolean taxiing(Plane p) { return p.ground && Stage.taxiing(p, airports, SystemClock.elapsedRealtime()); }

    private static String place(Airports.Airport a) { return a.place.isEmpty() ? a.shown() : a.place; }

    /** For a message, after the name of a followed one that has landed. */
    private String down(Plane p) { return taxiing(p) ? " is taxiing" : " is on the ground"; }

    /** Whether it is on its way up from where it was taken to have landed: some leave again within half an hour. */
    private boolean leaves(Watch w, Plane p, long now) {
        Landings.Landing l = landings.of(w.tail);
        Airports.Airport a = l == null || airports == null ? null : airports.find(l.code);
        return a != null && now - w.guessedAt > 5 * 60000 && p.climbFpm > 500 && Geo.km(p.lat, p.lon, a.lat, a.lon) < 30;
    }

    /** Whether one that a search found is in the air. */
    boolean inTheAir(Plane p) {
        Plane known = planes.get(p.hex);
        return p.airborne() || p.hovers(airports, known != null && known.airborne());
    }

    /** Kept over a restart, but not written for every report. */
    private void sighted(Trip t, Plane p) {
        String call = t.call;
        long first = t.first, seen = t.seen;
        t.sighted(p, System.currentTimeMillis());
        if (!call.equals(t.call) || first != t.first || t.seen - seen > 10 * 60000) prefs.save();
        if (!call.equals(t.call)) askFor();
    }

    private void followReport(Plane p) {
        long now = SystemClock.elapsedRealtime();
        followSeen = Math.max(followSeen, p.fixAt);  // Not when it was told: the services repeat old positions for a minute.
        if (rushed != null) rushed.heard(p);
        if (p.airborne()) { groundSince = 0; flown = true; }
        else if (groundSince == 0) {
            groundSince = downSince(p, now);
            if (flown && !touring && !p.guessed) remember(p);
        }
    }

    /** Keeps the way it took, for the next time. */
    private void remember(Plane p) {
        Track path = path(p);
        Route r = airports == null || path == null ? null : work(p, path);
        if (r != null) ways.add(r.from, p.downAt > 0 ? p.field : r.to, path.fixes);
    }

    /** The way this one or another flight took between these two before, or null. */
    private float[] flown(Plane p, Airports.Airport from, Airports.Airport to) {
        if (from == null || to == null) return null;
        float[] w = ways.of(from, to);
        Watch by = w != null ? null : watchFor(p);
        if (by == null || by.trip != null) return w;
        for (FlightLog.Flight f : log.of(by.tail)) {  // Newest first.
            if (f.start != null && f.end != null && f.start.code.equals(from.code) && f.end.code.equals(to.code) && (w = Ways.thin(from, to, f.line)) != null) return w;
        }
        return null;
    }

    /** Since when it counts as down. One that only turned out to be down late still shows it for a minute. */
    private static long downSince(Plane p, long now) { return p.downAt > 0 ? Math.max(p.downAt, now - LANDED_MS / 2) : now; }

    long touchedAt = -LANDED_MS;  // When the screen was last touched.
    private Plane read;           // Whose card was open last time,
    private boolean readFlew;     // whether it flew meanwhile, and
    private long readDown;        // since when it has been on the ground.

    /** What went quiet just before it landed has landed. */
    private void landQuiet(long now) {
        if (airports == null) return;
        settle(followed, now);
        if (selected != followed) settle(selected, now);
        for (Watch w : watches) {  // Also when the map has let go of it meanwhile.
            Plane p = w.plane, here = p == null ? null : planes.get(p.hex);
            if (p != null && p != followed && p != selected && (here == null || here == p)) settle(p, now);
            if (w.trip != null || w.lost || w.upAt < 0 || now - w.upAt <= LOST_MS) continue;
            w.lost = true;
            landings.lost(w.tail, System.currentTimeMillis() - (now - w.upAt));
            version++;
        }
    }

    private void settle(Plane p, long now) {
        if (p == null || !p.airborne() || p.wide) return;
        if (!p.due(now)) {
            // Only when answers kept coming all that time: else it isn't the aircraft that went quiet.
            if (!p.overdue(now) || !looksFor(p) || now - answeredAt > GAP_MS || steadySince - p.fixAt > GAP_MS) return;
            p.intoValley();
        }
        p.touchDown(now);
        distress.drop(p.hex);
        routeFor = "";
        for (Watch w : watches) if (is(w, p)) report(w, p);
        if (p == followed) followReport(p);
        if (p == followed && !touring || watchFor(p) != null) heard(p, false);
        version++;
    }

    /** The card of one that has landed or gone closes by itself, or it would keep the map from going home. */
    private void closeCard(long now) {
        if (selected != read) { read = selected; readFlew = false; readDown = 0; }
        if (selected == null) return;
        if (selected.airborne()) { readFlew = true; readDown = 0; }
        else if (readDown == 0) readDown = downSince(selected, now);
        if (now - touchedAt <= LANDED_MS || !readFlew) return;
        if (readDown > 0 && now - readDown > LANDED_MS || selected.age(now) > LOST_MS && !selected.wide && !selected.guessed && !estimated(selected)) select(null);
    }

    private static final long CARRY_MS = 60000, SECOND_MS = 45000, OVERDUE_MS = 5 * 60000, RUNWAY_MS = 90 * 60000;
    private long carriedAt;

    /** Whether it is shown where it should be by now, for want of a signal. */
    boolean estimated(Plane p) { return p != null && p.onward != null && SystemClock.elapsedRealtime() - p.fixAt <= patience(p) && looksFor(p); }

    /** How long to wait for one that has gone quiet: as long as its place can be estimated, and a little longer where it should have landed. */
    private long patience(Plane p) {
        if (touring && p == followed) return LOST_MS / 2;
        return p.onward == null ? LOST_MS : Math.max(LOST_MS, p.onward.limitMs + (p.onward.to == null ? 0 : OVERDUE_MS));
    }

    private Airports.Airport cameFrom;  // Of the last one asked about.

    /** Where it was going, as far as that is known, or null. */
    private Airports.Airport goal(Plane p) {
        cameFrom = null;
        Route r = p != followed || airports == null ? null : p == shown() ? route(p) : work(p, path(p));
        if (r != null && r.to != null) { cameFrom = r.from; return r.to; }
        for (Watch w : watches) if (w.trip != null && w.plane == p && airports != null) { cameFrom = airports.find(w.trip.start); return airports.find(w.trip.end); }
        return null;
    }

    /** Often: moves those on that have gone quiet in flight, and has adsb.lol asked about them. */
    private void carryOn(long now) {
        if (now - carriedAt < 2000) return;
        carriedAt = now;
        StringBuilder ask = new StringBuilder();
        carryOn(followed, now, ask);
        for (Watch w : watches) {
            Plane p = w.plane, here = p == null ? null : planes.get(p.hex);
            boolean was = w.carried;
            if (p != null && p != followed && (here == null || here == p) && is(w, p)) carryOn(p, now, ask);
            w.carried = !w.live() && p != null && p.airborne() && estimated(p) && heardLanding(p, now) == null;
            if (w.carried != was) version++;
        }
        feed.quiet = ask.toString();
        feed.lost = followed != null && followed.age(now) > SECOND_MS;
        Landings.Landing down = heardLanding(followed, now);
        if (down != null) moveOn(called(followed) + " has landed", "At " + named(down.code));
    }

    private void carryOn(Plane p, long now, StringBuilder ask) {
        if (p == null || !p.airborne() || p.wide || p.age(now) < SECOND_MS) return;
        if (p.age(now) <= patience(p) && !(touring && p == followed) && p.hex.matches("[0-9a-f]{6}")) ask.append(ask.length() == 0 ? "" : ",").append(p.hex);
        if (p.age(now) < CARRY_MS || p.field != null) return;  // About to touch down: that has rules of its own.
        Airports.Airport to = p.valley != null ? p.valley : p.onward != null && p.age(now) > p.onward.limitMs ? null : goal(p);
        // The wind matters once it gets near. An answer comes seconds later, and the way is worked out again then.
        float runway = to == null || p.valley != null || p.onward == null || p.onward.limitMs - p.age(now) > RUNWAY_MS ? Float.NaN : reports.landing(to);
        boolean turned = !Float.isNaN(runway) && !(Math.abs((runway - p.onward.runway + 540) % 360 - 180) < 30);
        if (p.onward == null || to != null && to != p.onward.to || turned) {
            p.carryOn(to, p.valley == null ? 0 : p.intoValleyMs(), runway, p.valley == null ? flown(p, cameFrom, to) : null, now);
            if (p.onward != null) version++;
        }
    }

    private String named(String code) {
        Airports.Airport a = airports == null ? null : airports.find(code);
        return a == null ? code : place(a);
    }

    /** What FreeFlightMap knows of its landing since its signal was lost, or null. */
    private Landings.Landing heardLanding(Plane p, long now) {
        if (p == null || p.onward == null) return null;
        for (Watch w : watches) if (w.plane == p && w.trip == null) {
            Landings.Landing l = landings.of(w.tail);
            if (l != null && !l.guess && !l.code.isEmpty() && l.at > System.currentTimeMillis() - p.age(now)) return l;
        }
        return null;
    }

    private static final long GAP_MS = 90000;
    private long answeredAt = -GAP_MS, steadySince;  // The last answer, and since when there was no long gap between them.

    private void answered() {
        long now = SystemClock.elapsedRealtime();
        if (now - answeredAt > GAP_MS) steadySince = now;
        answeredAt = now;
    }

    @Override public void onNearby(List<Plane> list) {
        if (!planesOn) return;  // Asked for before they were switched off. The same below.
        answered();
        for (Plane p : list) pressure.hear(p);  // What one says also goes for those before it.
        for (Plane p : list) take(p);
        version++;
        updateBoards();
        prune();
    }

    @Override public void onSky(Sky s) { if (planesOn) { sky = s; version++; } }

    @Override public void onLookup(String id, Plane plane) {
        if (!planesOn) return;
        long now = SystemClock.elapsedRealtime();
        answered();
        if (plane != null) take(plane);
        for (Watch w : watches) {
            if (w.trip == null ? !id.equals("r:" + w.tail) : !id.startsWith("c:") || java.util.Collections.disjoint(w.trip.asks(), java.util.Arrays.asList(id.substring(2).split(" ")))) continue;
            w.checkedAt = now;
            if (plane == null) w.go = false;
            if (now - w.seenAt > 10 * 60000) w.skip = w.passed = w.aside = false;
        }
        prune();
    }

    @Override public void onTrack(Track t) {
        Plane p = followed != null ? followed : selected;
        if (p != null && p.hex.equals(t.hex)) track = t; else if (selected != null && selected.hex.equals(t.hex)) second = t;
        else if (t.hex.equals(prepared)) ahead = t;
    }

    @Override public void onTable(String callsign, String[] codes) { tables.put(callsign, codes); routeFor = ""; }

    @Override public void onAirports(Airports a) { airports = a; log.airports(a); routeFor = ""; airportsChanged(); }

    /** Where the aircraft on the card came from and is going, or null until the airports are read. */
    Route route(Plane p) {
        if (airports == null) return null;
        // Until its path is here, or when there is none, where it is now has to do.
        Track known = path(p);
        String key = p.hex + p.callsign + System.identityHashCode(known);
        long now = SystemClock.elapsedRealtime();
        if (!key.equals(routeFor) || now - routeAt > 4000) {
            routeFor = key;
            routeAt = now;
            route = work(p, known);
            if (p.downAt > 0) {  // Its path ends short of the field.
                route.downAt(p.field, (System.currentTimeMillis() - now + p.downAt) / 1000.0);
                route.guess = p.guessed;
            } else if (p.ground && known != null && route.tookOff > 0) route.landed = known.lastAirborne();
            route.delays = p.ground ? "" : flights.delay(route.to);
        }
        return route;
    }

    private Route work(Plane p, Track known) {
        double now = System.currentTimeMillis() / 1000.0;
        Route r = Route.work(known == null ? java.util.Collections.<Track.Fix>emptyList() : known.fixes, p.callsign,
                flights.history(p.callsign), tables.get(p.callsign), airports, p.ground, p.altFt, p.climbFpm, p.trackDeg, p.speedKt, p.type, p.showLat, p.showLon, now);
        if (p.route == null) p.route = new Route.Known();
        p.route.keep(r, p, airports, now);
        return r;
    }

    private long duesAt = -DUES_MS;
    private static final long DUES_MS = 10000;

    /** Works out when the watched ones in the air should land, for the list. */
    private void dues(long now) {
        if (airports == null || now - duesAt < DUES_MS) return;
        duesAt = now;
        double clock = System.currentTimeMillis() / 1000.0;
        for (Watch w : watches) {
            w.due = 0;
            if (!w.flying()) continue;
            Route r = w.plane != followed ? null : followed == shown() ? route(followed) : work(followed, path(followed));
            if (r != null && r.to != null) { w.due = r.due; w.to = r.to; }
            // Else only a looked up flight tells where it goes.
            else if (w.trip != null) w.due = Route.due(w.plane, airports.find(w.trip.start), w.to = airports.find(w.trip.end), clock);
        }
    }

    /** "Lands 5:40 PM EST", or "" when that can't be told. An estimate, so it goes by five minutes. */
    String lands(Watch w) { return w.due == 0 || !w.flying() ? "" : "Lands " + prefs.time(Math.round(w.due / 300) * 300000, w.to == null ? null : w.to.zone()); }

    @Override public void onAirline(String callsign, String airline) { airlines.put(callsign, airline); }

    private boolean paused;

    /** While nothing is asked for, hearing nothing says nothing about the followed aircraft. Afterwards it has a minute to be heard again. */
    void setPaused(boolean on) {
        if (paused && !on) followSeen = Math.max(followSeen, SystemClock.elapsedRealtime() - LOST_MS + 60000);
        paused = on;
    }

    /** Called often: ends a follow that has gone quiet, even while requests are failing. */
    void tick() {
        aircraft();
        if (SystemClock.elapsedRealtime() - prunedAt > 3000) prune();
        if (SystemClock.elapsedRealtime() - checkedAt > 3000) { checkedAt = SystemClock.elapsedRealtime(); loadRoutes(); checkTrips(); }  // Not along with prune: answers keep putting that off.
        announce(SystemClock.elapsedRealtime());
        Plane card = shown();
        flights.tick(card, card == null ? null : route(card));
        landings.tick(watches);
        if (planesOn) log.tick(watches, prefs.tails);
        reports.tick(open == null || card != null ? null : open.airport);
        long now = SystemClock.elapsedRealtime();
        dues(now);
        lookOut(now);
        alarm(now);
        rest(now);
        roam(now);
        landQuiet(now);
        carryOn(now);
        closeCard(now);
        // Also without further reports: many switch off at the gate. One picked by hand while parked is waited for.
        if (followed != null && groundSince > 0 && now - groundSince > LANDED_MS && (flown || watchFor(followed) != null)) {
            distress.drop(followed.hex);
            if (tourGoesOn(now)) return;
            Trip over = null;
            for (Watch w : watches) if (w.plane == followed && w.trip != null && w.trip.landed > 0) over = w.trip;
            if (over != null) finish(over);
            else if (followed.guessed) moveOn(called(followed) + " has probably landed", "Near " + place(followed.field));
            else moveOn(called(followed) + down(followed), "Back to the home view");
        } else if (followed != null && (now - followSeen > patience(followed) || now - followSeen > LOST_MS && !byHand && watchedUp()) && !(followed.guessed && groundSince > 0)) {  // Else it says shortly that it is on the ground.
            distress.drop(followed.hex);
            if (tourGoesOn(now)) return;
            String name = called(followed);
            boolean watched = watchFor(followed) != null;
            Onward o = followed.onward;
            if (o != null && o.to != null && followed.valley == null && now - followSeen > patience(followed)) { moveOn("No signal from " + name, "It should have landed at " + place(o.to) + " by now"); return; }
            moveOn("Lost the signal from " + name, followed.valley != null ? "Probably landing near " + place(followed.valley) : watched ? "It will be followed again when it reappears" : "Back to the home view");
        } else tourOver = 0;  // It was heard again.
    }

    // ------------------------------------------------------------ emergencies

    private static final long DRILL_MS = 5 * 60000, POINTED_MS = MapView.NOTE_MS + 15000;
    final Distress distress = new Distress();
    private Plane pointed;      // The one a note is about, kept on the map until the note has gone.
    private Distress.Watch rushed;  // Of the followed one, when the map went to it by itself for its code. Else null.
    private long pointedAt, drillAt, alarmedAt;
    private boolean listening;

    @Override public boolean onDistress(String code, List<Plane> found) {
        return prefs.distress && planesOn && distress.heard(code, found, SystemClock.elapsedRealtime());
    }

    /** Somebody wants to see something else: the emergencies of now don't take the map any more. */
    void hush() {
        long now = SystemClock.elapsedRealtime();
        distress.skip(now);
        tourFrom = now + IDLE_MS;
    }

    /** The one that may have the map now, or null. Whatever else wants it goes first. */
    private Distress.Case emergency(long now) {
        if (!prefs.distress || !prefs.autoFollow || !prefs.hasHome || followed != null && !touring || !guest.isEmpty() && !boat() || waits() || santa || santaDue()) return null;
        for (Watch w : watches) if (wanted(w) && !w.passed) return null;
        Distress.Case c = distress.due(now, prefs.homeLat, prefs.homeLon, prefs.nearOnly ? NEAR_KM : 0);
        return c != null && at(c).airborne() ? c : null;  // It may have landed since that answer.
    }

    /** The aircraft on the map, which may have been heard later than the answer that told of the code. */
    private Plane at(Distress.Case c) {
        Plane p = planes.get(c.plane.hex);
        return p != null && p.fixAt >= c.plane.fixAt ? p : c.plane;
    }

    private Plane bring(Distress.Case c) { return planes.get(c.plane.hex) == at(c) ? at(c) : take(c.plane); }

    private void rush(Distress.Case c) {
        Plane p = bring(c);
        distress.told(c, SystemClock.elapsedRealtime());
        start(p);
        rushed = new Distress.Watch();
        host.onMessage(Distress.title(named(p), c.code), "Now following. A code can also be set by mistake", true);
    }

    /** Often: follows an emergency when the map is free, and else tells of it. */
    private void alarm(long now) {
        if (now - alarmedAt < 1000) return;
        alarmedAt = now;
        boolean on = prefs.distress && planesOn && prefs.hasHome;
        if (on != listening) feed.distress(listening = on);
        if (followed != null && followed.drill && now - drillAt > DRILL_MS) moveOn("The practice is over", "Back to the home view");
        if (followed != null && rushed != null && rushed.over() && watchFor(followed) == null && !host.onBusy()) moveOn(named(followed) + " turned its emergency code off", "Back to the home view");
        if (!prefs.distress || !planesOn) { distress.forget(); return; }
        Distress.Case c = emergency(now);
        if (c != null) { if (!host.onBusy()) rush(c); return; }
        c = distress.news(now);
        if (c == null || !prefs.hasHome) return;
        // One that isn't on the map is only put there once the note shows, or it would come and go meanwhile.
        Plane p = planes.containsKey(c.plane.hex) ? bring(c) : c.plane;
        if (p != followed && p != selected) {
            Airports.Airport a = airports == null ? null : airports.best(p.lat, p.lon, 400, false, (x, km) -> km);
            if (!host.onRare(p, Distress.title(named(p), c.code), (a == null ? "" : "Near " + (a.place.isEmpty() ? a.shown() : a.place) + ". ") + "Tap to see it")) return;  // Later, then.
            if (!planes.containsKey(p.hex)) take(p);
            pointed = p;
            pointedAt = now;
        }
        distress.told(c, now);
    }

    /** With the number on the ticket, when it has one. */
    private String named(Plane p) {
        String flight = livery == null ? "" : livery.flight(p), n = nickname(p);
        return !n.isEmpty() || flight.isEmpty() ? called(p) : flight;
    }

    /** Treats the nearest aircraft in the air as if it had an emergency. Returns why not, or null when it does. */
    String drill() {
        if (!prefs.planes) return "Aircraft are turned off";
        if (waits() || guest.startsWith("L") || guest.startsWith("R") || followed != null && distress.knows(followed.hex)) return "Something real has the map just now";
        Plane best = null;
        double least = Double.MAX_VALUE;
        long now = SystemClock.elapsedRealtime();
        for (Plane p : planes.values()) {
            if (!p.airborne() || p.wide || p == followed || watchFor(p) != null || p.age(now) > 30000 || !(p.altFt > 5000)) continue;
            double km = Geo.km(prefs.homeLat, prefs.homeLon, p.lat, p.lon);
            if (km < least) { least = km; best = p; }
        }
        if (best == null) return "Try it again when an airplane is on the map";
        follow(best);
        best.drill = true;
        drillAt = now;
        host.onMessage("Practice for an emergency", named(best) + " has none. Ends in 5 minutes", true);
        return null;
    }

    private void endDrill() { if (followed != null) followed.drill = false; }

    // ------------------------------------------------------------ the tour

    private static final long IDLE_MS = 3 * 60000, READING_MS = 60000, AHEAD_MS = 3 * 60000, ASLEEP_MS = 30 * 60000;
    final Tour tour = new Tour();
    boolean sailing;            // The ships are on the map. Right after a start they aren't yet, and a stop at one would end at once: nobody heard it. Harbor's.
    boolean touring;            // What is followed is only a stop of the tour: anything else goes first.
    private boolean toured;     // Whether it was switched on a moment ago.
    private boolean tourSoon;   // It has just been switched on: somebody wants to see it now.
    private long tourFrom, tourUntil, tourOver, tourAskAt, tourAskedAt, tourRest, roamedAt;  // Running time. Not before; the end of this stop; since when there is nothing left to see there.
    private boolean tourAsking, remembered;

    private boolean exploring;  // Somebody started it with the button on the map: then it goes on without the setting too, until it is ended by hand or sleeps.

    private boolean arriving;

    private void touring(boolean on) {
        touring = on;
        feed.touring = on || arriving;  // Between two stops too, or adsb.lol would be asked about the last one.
        if (!on) skipping = false;
    }

    /** Whether anything is switched on that the tour could visit. */
    private boolean sights() { return prefs.planes || prefs.ships || prefs.trains; }

    /** Whether the tour has the map, or looks for its first stop. */
    boolean onTour() { return touring || exploring && tourSoon; }

    /**
     * The button on the map: starts the tour at once, or ends it. What is on the list and up already doesn't interrupt one
     * that was started so, but whatever takes off after that does. When it ends, they have the map again.
     */
    void explore() {
        long now = SystemClock.elapsedRealtime();
        if (onTour()) {
            exploring = tourSoon = false;
            guest = "";
            moveOn("The world tour is over", "Back to the home view");
            tourFrom = now + IDLE_MS;
            return;
        }
        if (!sights()) { host.onMessage("Nothing to visit", "Turn on aircraft, ships or trains in the settings", true); return; }
        if (santaEve != 0) santaSkip = santaEve;  // He can still be tapped.
        santa = false;
        if (waits()) guestSkips.add(guestDue);
        if (!guest.isEmpty()) guestSkips.add(guest);
        guest = "";
        stopFollowing(false);
        hush();
        for (Watch w : watches) { w.aside = w.plane != null && w.plane.airborne() && now - w.seenAt < 10 * 60000; w.go = false; }
        exploring = tourSoon = true;
        tourAskAt = Math.min(tourAskAt, now + 10000);  // Not the long wait after a refusal, but not at every press either.
        host.onMessage("World tour", "Looking for something to see. This can take a moment", true);
    }

    /** Somebody picked something else. With the setting on, the tour comes back once that is over. */
    private void tourLeft(String now) {
        if (onTour()) host.onMessage(prefs.tour ? "The world tour waits" : "The world tour is over", now, true);
        exploring = tourSoon = false;
    }

    /** Somebody sends the map to another place, where nothing is followed yet. */
    void leaveTour() {
        exploring = tourSoon = false;
        if (!touring) return;
        guest = "";
        stopFollowing(false);
        for (Watch w : watches) if (wanted(w)) { start(w.plane); break; }  // Or it would do so a moment later, and close what was picked.
    }

    /** This stop is over early. True while the map waits a moment where it is, for the next one. */
    private boolean tourGoesOn(long now) {
        if (!touring || !prefs.tour && !exploring) return false;
        if (tourOver == 0) tourOver = now;
        return now - tourOver < READING_MS;
    }

    /** Often: takes the map around the world while there is nothing else to do for it. */
    private void roam(long now) {
        if (now - roamedAt < 1000) return;
        roamedAt = now;
        if (prefs.tour && !toured) tourSoon = true;
        if (toured && !prefs.tour) exploring = false;
        toured = prefs.tour;
        if (touring && followed == null && guest.isEmpty()) touring(false);
        boolean asleep = host.onDim() && now - touchedAt > ASLEEP_MS;  // Nobody sees it in the dark.
        if (!prefs.tour && !exploring || !prefs.hasHome || asleep || !sights()) {
            tourSoon = exploring = false;
            if (!touring) return;
            guest = "";
            moveOn("The world tour " + (asleep ? "rests for the night" : "is over"), "Back to the home view");
            return;
        }
        if (touring) {
            if (now - remarkAt > 10000) remark(now);
            // It was to take off, and didn't.
            if (tourOver == 0 && followed != null && !flown && groundSince > 0 && now - tourUntil + Tour.STAY_MS > Tour.WAIT_MS) tourOver = now;
            if (now < tourUntil - AHEAD_MS && tourOver == 0 && !skipping) return;
            if (!longer && tourOver == 0 && !skipping && next == null) { longer = true; if (stayOn(now)) return; }
        } else {
            if (followed != null || !guest.isEmpty() || santa || santaDue() || waits() || selected != null || open != null || watchedUp()) { tourSoon = false; return; }
            if (!tourSoon && (now < tourFrom || now - touchedAt < IDLE_MS)) return;
        }
        // The next stop is chosen once, a few minutes before it is needed. Shortly before the map goes there it is asked whether it still flies.
        boolean due = !touring || skipping || now >= tourUntil || tourOver != 0;
        if (due && !skipping && (host.onBusy() || touring && now - touchedAt < (selected != null ? IDLE_MS : READING_MS))) return;
        if (checking && now - checkAt < CHECK_WAIT_MS) return;
        if (checking && next != null) next.at = now;  // No answer: the map will see. It isn't asked again.
        checking = false;
        if (skipping && now - skipAt > SKIP_WAIT_MS) { noOther(); return; }
        if (next != null && (next.plane != null ? watchFor(next.plane) != null || followed != null && next.plane.hex.equals(followed.hex) : next.train != null ? !prefs.trains || rides == null || rides.running(Train.key(next.train)) == null : !prefs.ships || Tour.sight(next.ship, System.currentTimeMillis()) == null)) next(null);
        if (next == null) {
            if (!remembered) { remembered = true; tour.kept(prefs.toured(), now, System.currentTimeMillis()); }  // Not before it is needed: by then the clock is right.
            boolean may = tourAsking ? now - tourAskedAt < SKIP_WAIT_MS || now - tourAskedAt > GONE_MS : asks() && now >= tourAskAt;  // With no answer for long, a ship or a train will do.
            Tour.Stop s = tour.next(now, System.currentTimeMillis(), prefs.ships && sailing ? Tour.ships(System.currentTimeMillis()) : java.util.Collections.<Ship>emptyList(), prefs.trains && rides != null ? rides.sights() : java.util.Collections.<Tour.Stop>emptyList(), may);
            if (s == null) {
                if (may) lookAround(now); else if (skipping && tourRest > 5000) noOther();
                return;
            }
            if (s.plane != null && watchFor(s.plane) != null) return;  // It came onto the list since. Another one in a second.
            prefs.toured(tour.keep(now, System.currentTimeMillis()));
            next(s);
        }
        boolean soon = due || now >= tourUntil - CHECK_MS;
        if (soon && next.plane != null && now - next.at > KNOWN_MS) { check(now); return; }
        if (soon && !due) prepare(next.plane);
        if (due) visit(next, now);
    }

    private static final long CHECK_MS = 60000, KNOWN_MS = 90000, CHECK_WAIT_MS = 10000, SKIP_WAIT_MS = 40000, GONE_MS = 5 * 60000;
    private Tour.Stop next;      // Where the tour goes from here, once that is chosen.
    private boolean checking, skipping;  // skipping: somebody wants to see something else now.
    private long checkAt, skipAt;
    private String prepared = "";
    private Track ahead;         // The path of the next one.

    private boolean longer;      // Whether it was looked at if this stop should last longer.

    /** One that is just coming down, or a ship that is about to tie up, is seen to its end. Once for each stop, and before the next one is chosen. */
    private boolean stayOn(long now) {
        long until = 0;
        if (followed != null) until = now + Tour.down(followed, airports == null ? followed.altFt : airports.above(followed.lat, followed.lon, followed.altFt));
        else for (Ship s : Ship.all) if (s.id().equals(guest) && Tour.docks(s, System.currentTimeMillis())) until = now + Tour.LONGEST_MS;
        until = Math.min(until, tourUntil - Tour.STAY_MS + Tour.LONGEST_MS);
        if (until <= tourUntil) return false;
        tourUntil = until;
        return now < tourUntil - AHEAD_MS;
    }

    /** Where the tour goes next while it is somewhere else yet, or null. The map loads its pictures of that place. */
    Tour.Stop ahead() { return touring ? next : null; }
    /** How long until then, in milliseconds. */
    long untilNext() { return Math.max(0, tourUntil - SystemClock.elapsedRealtime()); }

    private void next(Tour.Stop s) {
        next = s;
        if (s == null || s.plane == null || !s.plane.hex.equals(prepared)) { prepared = ""; ahead = null; }
        sortPaths();
    }

    /** The button on the map: on to another stop at once. */
    void skip() {
        if (!touring) return;
        long now = SystemClock.elapsedRealtime();
        if (skipping) return;
        skipping = true;
        skipAt = now;
        roamedAt = 0;
        tourAskAt = Math.min(tourAskAt, Math.max(now, tourAskedAt + 10000));  // As for the first stop.
        roam(now);
        if (skipping) host.onMessage("World tour", "Looking for the next stop", true);
    }

    private void noOther() {
        skipping = false;
        host.onMessage("Nothing else to see right now", "The world tour stays here for now", true);
    }

    /** Whether the next one still flies, and where. */
    private void check(long now) {
        final Tour.Stop of = next;
        checking = true;
        checkAt = now;
        feed.tour(of.plane.hex, (none, flying) -> {
            if (next != of) return;
            checking = false;
            long at = SystemClock.elapsedRealtime();
            if (flying == null) of.at = at;  // Nobody could be asked: the map will see.
            else next(of.now(flying, at));   // If it is gone, another one is chosen.
            roamedAt = 0;
            roam(at);
        });
    }

    /** Loads what the card and the map need of it. */
    private void prepare(Plane p) {
        if (p == null || p.hex.equals(prepared)) return;
        prepared = p.hex;
        sortPaths();  // Also has its path let in.
        feed.track(p.hex);
        if (!p.callsign.isEmpty() && !airlines.containsKey(p.callsign)) feed.airline(p.callsign);
        if (Route.airline(p.callsign) && !tables.containsKey(p.callsign)) feed.table(p.callsign);
    }

    private void visit(Tour.Stop s, long now) {
        arriving = true;
        if (s.train != null) followGuest(s.train, false);
        else if (s.ship != null) followGuest(s.ship.id(), false);
        else {
            Plane known = planes.get(s.plane.hex);
            start(known != null && known.fixAt >= s.plane.fixAt ? known : take(s.plane));
        }
        arriving = false;
        touring(true);
        next(null);
        tourSoon = skipping = false;
        tourOver = 0;
        tourUntil = now + Tour.STAY_MS;
        longer = false;
        String where = s.plane == null ? "" : near(s.plane);
        String about = s.text();
        noteStop(s, where);
        host.onMessage("World tour: " + s.title, about + (where.isEmpty() || about.isEmpty() ? "" : ". ") + where, true);
    }

    // ------------------------------------------------------------ its stops of the last day

    final Recall recall = new Recall();
    private long remarkAt, lookedBackAt;
    private boolean lookingBack;

    private void noteStop(Tour.Stop s, String where) {
        Recall.One o = new Recall.One();
        o.at = System.currentTimeMillis();
        o.id = s.id();
        o.title = s.title;
        if (s.ship != null) o.what = s.about.startsWith(s.ship.line + ". ") ? s.about.substring(s.ship.line.length() + 2) : s.about;
        else if (s.train != null) o.what = s.about;
        else {
            Plane p = followed;
            o.type = p.type; o.reg = p.reg; o.call = p.callsign;
            o.what = what(s.group() == Tour.TAKEOFF ? "Taxiing" : s.group() == Tour.LANDING ? "About to land" : "", where);
        }
        recall.add(o);
        prefs.stops(recall.pack());
        remarkAt = SystemClock.elapsedRealtime();
    }

    private static String what(String event, String where) { return event.isEmpty() ? where : where.isEmpty() ? event : event + " n" + where.substring(1); }

    /** Now and then while the tour is at an aircraft: whether it took off or landed meanwhile, where it is going and when it should be there. */
    private void remark(long now) {
        remarkAt = now;
        Recall.One o = recall.newest();
        Plane p = followed;
        if (o == null || p == null || !o.id.equals(p.hex)) return;
        String what = o.what;
        if (what.startsWith("Taxiing") && p.airborne()) what = what("Took off", near(p));
        else if (!what.startsWith("Taxiing") && !what.startsWith("Landed") && !p.airborne() && !p.guessed) what = what("Landed", near(p));
        Route r = route(p);
        String from = r == null || r.from == null ? "" : r.from.code, to = r == null || r.to == null || r.kind == Route.LANDED ? "" : r.to.code;
        long due = to.isEmpty() ? 0 : (long) (r.due * 1000);
        if (what.equals(o.what) && to.equals(o.to) && from.equals(o.from) && Math.abs(due - o.due) < 10 * 60000) return;
        o.what = what; o.from = from; o.to = to; o.due = due;
        recall.version++;
        prefs.stops(recall.pack());
    }

    /** While the list of them is open: where they are now, in one question a minute for all of them. */
    void lookBack() {
        if (!prefs.planes) return;
        long now = SystemClock.elapsedRealtime();
        if (lookingBack && now - lookedBackAt < GONE_MS || lookedBackAt > 0 && now - lookedBackAt < 60000) return;
        String all = recall.hexes(System.currentTimeMillis());
        if (all.isEmpty()) return;
        if (now - lookedBackAt > GONE_MS) recall.unknown();
        lookingBack = true;
        lookedBackAt = now;
        feed.tour(all, (none, flying) -> {
            lookingBack = false;
            if (flying == null) return;
            recall.heard(flying);
            for (Recall.One o : recall.last(System.currentTimeMillis())) if (o.now != null && airports != null && !o.to.isEmpty()) {
                o.now.showLat = o.now.lat; o.now.showLon = o.now.lon;  // Nobody has shown it yet.
                long due = (long) (Route.due(o.now, o.from.isEmpty() ? null : airports.find(o.from), airports.find(o.to), System.currentTimeMillis() / 1000.0) * 1000);
                if (due > 0) o.due = due;
            }
        });
    }

    /** What that one does now, in a few words, or "" while nobody knows. */
    String doing(Recall.One o) {
        if (touring && o.id.equals(followed != null ? followed.hex : guest)) return "On the map now";
        long due = o.due;
        Airports.Airport to = airports == null || o.to.isEmpty() ? null : airports.find(o.to);
        if (o.now != null && o.now.airborne()) return due == 0 ? "In the air" : "Lands " + prefs.time(Math.round(due / 300000.0) * 300000, to == null ? null : to.zone());
        if (o.now != null) return taxiing(o.now) ? "Taxiing" : "On the ground";
        if (!o.asked) return "";
        return o.what.startsWith("Landed") ? "On the ground, no signal now" : due > 0 && due < System.currentTimeMillis() && to != null ? "Probably landed in " + place(to) : "No signal now";
    }

    /** The one in the list as an aircraft on the map, for its card, or null when nobody hears it. */
    Plane again(Recall.One o) { return o.now == null ? null : take(o.now); }

    private boolean asks() { return planesOn && rare != null && tour.more != null && livery != null && livery.book() != null; }

    /** Asks where some of those are that were found last or, once an hour or when none is left, who is flying all over the world. */
    private void lookAround(long now) {
        if (tourAsking && now - tourAskedAt > GONE_MS) tourAsking = false;  // That answer got lost.
        if (tourAsking || now < tourAskAt || !asks()) return;
        tourAsking = true;
        tourAskedAt = now;
        final String some = tour.stale(now) ? "" : tour.some(now);
        if (!some.isEmpty()) {
            feed.tour(some, (none, flying) -> {
                if (flying != null && planesOn) tour.heard(some, flying, SystemClock.elapsedRealtime());
                looked(flying != null, 5000);
            });
            return;
        }
        feed.tour(tour.types(rare), tour.listed(now), tour.tails(livery.book(), rare), tour.seen(now), (listed, flying) -> {
            long at = SystemClock.elapsedRealtime();
            if (flying != null) for (Iterator<Plane> it = flying.iterator(); it.hasNext(); ) if (watchFor(it.next()) != null) it.remove();  // Those have rules of their own.
            if (planesOn) tour.found(listed, flying, livery, rare, at);
            looked(flying != null, flying != null && !tour.any(at) ? 5 * 60000 : 60000);
        });
    }

    /** rest: how long not to ask again, if there was an answer. Without one it is longer each time. */
    private void looked(boolean answered, long rest) {
        tourAsking = false;
        tourRest = answered ? rest : Math.min(15 * 60000, Math.max(30000, tourRest * 2));
        long now = SystemClock.elapsedRealtime();
        tourAskAt = now + tourRest;
        roamedAt = 0;
        roam(now);
    }

    /** "Near Duluth, Minnesota", or "". */
    private String near(Plane p) {
        Airports.Airport a = airports == null ? null : airports.best(p.lat, p.lon, 400, false, (x, km) -> km);
        return a == null ? "" : "Near " + (a.place.isEmpty() ? a.shown() : a.place);
    }

    // ------------------------------------------------------------ rare aircraft

    private static final int RARE_KM = 80, RARE_AN_HOUR = 3;
    private static final long RARE_AGAIN_MS = 24 * 3600000L;
    private final Map<String, Long> toldOf = new HashMap<>();  // By address and by title: a formation is told of once.
    private final long[] toldAt = new long[RARE_AN_HOUR];
    private int told;
    private long lookedOutAt;

    /** Now and then: whether one of the few really special aircraft is near where the map is. */
    private void lookOut(long now) {
        if (now - lookedOutAt < 3000) return;
        lookedOutAt = now;
        if (!prefs.rare || rare == null || !viewed || viewGlobe || !prefs.hasHome || told >= RARE_AN_HOUR && now - toldAt[told % RARE_AN_HOUR] < 3600000) return;
        for (Plane p : planes.values()) {
            if (!p.airborne() || p.wide || p == followed || p == selected || p.age(now) > 30000) continue;
            Rare.Kind k = rare.of(p, livery == null ? "" : livery.paintOf(p));
            if (k == null || !inSight(p) || watchFor(p) != null || recent(p.hex, now) || recent(k.title, now)) continue;
            if (!host.onRare(p, k.title, k.about)) return;  // Later, then.
            toldOf.put(p.hex, now);
            toldOf.put(k.title, now);
            toldAt[told++ % RARE_AN_HOUR] = now;
            return;
        }
    }

    private boolean recent(String what, long now) {
        Long at = toldOf.get(what);
        return at != null && now - at < RARE_AGAIN_MS;
    }

    /** In the view, or not far outside it. */
    private boolean inSight(Plane p) {
        double dx = Math.abs(p.mapX() - viewX);
        if (Math.min(dx, 1 - dx) <= viewHalfX && Math.abs(p.mapY() - viewY) <= viewHalfY) return true;
        return Geo.km(Geo.lat(viewY), Geo.lon(viewX), p.lat, p.lon) < RARE_KM;
    }

    /** Where the map is, so that aircraft nowhere near it aren't kept. globe: every place may be in view. */
    void view(boolean globe, double cx, double cy, double halfX, double halfY) {
        viewGlobe = globe; viewX = cx; viewY = cy; viewHalfX = halfX; viewHalfY = halfY;
        viewed = true;
        view();
    }

    private List<String> calls() {
        List<String> out = new ArrayList<>();
        for (Trip t : prefs.trips) if (t.open(System.currentTimeMillis())) out.addAll(t.asks());
        return out;
    }

    private boolean viewed, viewGlobe;
    private double viewX, viewY, viewHalfX, viewHalfY;

    /** Again when other aircraft or airports matter, without waiting for the map to say where it is. */
    private void view() {
        if (!viewed) return;
        List<double[]> places = new ArrayList<>();
        for (Board b : live()) places.add(new double[] {b.airport.lat, b.airport.lon});
        feed.keep = new Keep(viewGlobe, viewX, viewY, viewHalfX, viewHalfY, places, prefs.tails, calls(), (followed == null ? "" : followed.hex + " ") + (selected == null ? "" : selected.hex + " "));
    }

    private void prune() {
        long now = prunedAt = SystemClock.elapsedRealtime();
        Keep keep = feed.keep;
        for (Iterator<Plane> it = planes.values().iterator(); it.hasNext(); ) {
            Plane p = it.next();
            // Those the map has left behind stay a little, in case it comes straight back.
            boolean away = keep != null && p != selected && p.age(now) > (wideView ? 60000 : 20000) && !keep.wants(p, Keep.OLD);
            if (p != followed && !(p.onward != null && estimated(p)) && !(p == pointed && now - pointedAt < POINTED_MS) && (away || p.age(now) > (p == selected ? 600000 : wideView ? 150000 : 75000))) {
                if (p == selected) select(null);
                it.remove();
            }
        }
    }
}
