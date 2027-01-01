package com.flightframe;

import android.content.Context;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tells when a train has come into a station that somebody watches, and when one has left: with a chime, and with a message on the map. Only what was
 * reported counts, where a train is thought to be says nothing. A city's own trains come every few minutes, so their messages are off until
 * somebody turns them on. Asks for nothing: Railway and Subway bring what they have. Main thread only.
 */
final class StationNews {
    interface Host {
        /** Whether there is something else to read just now. */
        boolean reading();
        /** station: as in Prefs.stations. */
        void tell(String station, String title, String detail);
        void chime();
    }

    /** A station of a city's own trains, whether or not that city is on the map. */
    static final class Place {
        final String id, name, city;
        final double lat, lon;
        Place(String id, String name, String city, double lat, double lon) { this.id = id; this.name = name; this.city = city; this.lat = lat; this.lon = lon; }
    }

    static final int CAME = 0, LEFT = 1;
    private static final long MINUTE = 60000, GAP_MS = 45000, OLD_MS = 5 * MINUTE, CITY_OLD_MS = 90000;  // As for airports; a subway train is gone by then.
    private static final long LATE = 15 * MINUTE;            // A train that came or went longer ago than this is no news any more.
    private static final long SILENT = 30 * MINUTE, CITY_SILENT = 5 * MINUTE;  // After so long without an answer nobody knows when it happened.
    private static final long ONCE = 5 * MINUTE;             // Where a position wavers, a train seems to come twice.
    private static final double SAME = 0.3;                  // Km, as in City.beside.

    private static final class News { String station, who, far; int what; boolean city; long at; }
    private static final class Was { String code = ""; boolean here; }

    private final Prefs prefs;
    private final Host host;
    private final Map<String, Map<String, Was>> was = new HashMap<>();  // Of "" for the long-distance trains and of each city: where each train was.
    private final Map<String, Long> heardAt = new HashMap<>(), told = new HashMap<>();
    private final List<News> news = new ArrayList<>();
    private final Map<String, String> twins = new HashMap<>();  // For a station of both: its id as a long-distance one, and as the city's.
    private long toldAt = -GAP_MS;
    List<Place> places = Collections.emptyList();

    StationNews(Prefs prefs, Host host) { this.prefs = prefs; this.host = host; }

    /** Every station of every city. Worker. */
    static List<Place> load(Context c) {
        List<Place> out = new ArrayList<>();
        for (Transit t : Transit.ALL) {
            if (!t.there) continue;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(t.open(c), "UTF-8"))) {
                for (String l; (l = r.readLine()) != null; ) {
                    if (!l.startsWith("S\t")) continue;
                    String[] f = l.split("\t");
                    out.add(new Place(Transit.id(t, f[1]), f[2], t.name, Tables.number(f[3], -85, 85), Tables.number(f[4], -180, 180)));
                }
            } catch (IOException | RuntimeException e) { android.util.Log.w("FlightFrame", t.name, e); }
        }
        return out;
    }

    /** What load() found. */
    void know(List<Place> all) { places = all; twins.clear(); }

    Place place(String id) { for (Place p : places) if (p.id.equals(id)) return p; return null; }

    /** The city's station at the same place, or "". */
    String twin(Rails.Station s) {
        if (places.isEmpty()) return "";
        String id = twins.get(s.code);
        if (id != null) return id;
        id = "";
        double to = SAME;
        for (Place p : places) { if (Math.abs(p.lat - s.lat) > 0.01 || Math.abs(p.lon - s.lon) > 0.01) continue; double d = Geo.km(s.lat, s.lon, p.lat, p.lon); if (d < to) { to = d; id = p.id; } }
        twins.put(s.code, id);
        return id;
    }

    /** The watched station that this one of a city's is, or null. */
    private String watched(String id, Rails rails) {
        if (prefs.station(id)) return id;
        for (String s : prefs.stations) {
            String key = Prefs.first(s);
            Rails.Station r = rails == null || !prefs.trains || !key.startsWith("V") ? null : rails.byCode.get(key.substring(1));
            if (r != null && twin(r).equals(id)) return key;
        }
        return null;
    }

    /** The cities that have a watched station. */
    Set<Transit> cities(Rails rails) {
        Set<Transit> out = new HashSet<>();
        for (String s : prefs.stations) {
            String key = Prefs.first(s);
            Rails.Station r = rails == null || !prefs.trains || !key.startsWith("V") ? null : rails.byCode.get(key.substring(1));
            if (r != null) key = twin(r);
            if (key.startsWith("M@") && Transit.of(key).there) out.add(Transit.of(key));
        }
        return out;
    }

    // ------------------------------------------------------------ what was reported

    /** All long-distance trains. */
    void trains(List<Train> all, Rails rails, long now) {
        Map<String, Was> before = before("", SILENT, now), then = new HashMap<>();
        boolean heard = false;
        for (Train t : all) {
            Was n = new Was();
            if (t.last != null) { n.code = t.last.code; n.here = t.last.here || t.waiting || t.done; }
            then.put(t.id, n);
            Was b = before.get(t.id);
            if (b == null || t.last == null) continue;
            boolean same = n.code.equals(b.code);
            if (b.here && !(n.here && same)) heard |= train(t, b.code, LEFT, same ? t.last.goes : 0, rails, now);
            if (n.here && !(b.here && same)) heard |= train(t, n.code, CAME, t.last.comes, rails, now);
            else if (!n.here && !same) heard |= train(t, n.code, LEFT, t.last.goes, rails, now);  // It came and went since the last answer.
        }
        was.put("", then);
        if (heard && prefs.stationChimes) host.chime();
    }

    private boolean train(Train t, String code, int what, long when, Rails rails, long now) {
        if (when > 0 && now - when > LATE) return false;
        Rails.Station at = rails.byCode.get(code);
        if (at == null) return false;
        for (String s : prefs.stations) {
            String key = Prefs.first(s);
            Rails.Station r = key.startsWith("V") ? rails.byCode.get(key.substring(1)) : null;
            if (r != null && r.one == at.one) return add(key, what, t.id, t.title(), what == CAME ? "From " + t.from : "To " + t.to, false, now);
        }
        return false;
    }

    /** All trains of a city. */
    void city(Transit from, List<City.Car> all, Rails rails, long now) {
        Map<String, Was> before = before(from.name, CITY_SILENT, now), then = new HashMap<>();
        boolean heard = false;
        for (City.Car c : all) {
            Was n = new Was(), b = before.get(c.id);
            if (c.stop != null) { n.code = c.stop.code; n.here = c.stands; } else if (b != null && !b.here) n.code = b.code;  // Nobody said where it goes next: as before.
            then.put(c.id, n);
            if (b == null) continue;
            boolean same = n.code.equals(b.code);
            if (!b.code.isEmpty() && !(n.here && same) && (b.here || !n.code.isEmpty() && !same)) heard |= car(from, c, b.code, LEFT, rails, now);
            if (n.here && !(b.here && same)) heard |= car(from, c, n.code, CAME, rails, now);
        }
        was.put(from.name, then);
        if (heard && prefs.stationChimes) host.chime();  // One for all that came at once.
    }

    private boolean car(Transit from, City.Car c, String code, int what, Rails rails, long now) {
        String key = watched(Transit.id(from, code), rails);
        return key != null && add(key, what, c.id, c.route.name, c.to.isEmpty() ? "" : "To " + c.to, true, now);
    }

    /** Where they were, unless that is too long ago. */
    private Map<String, Was> before(String of, long most, long now) {
        Long at = heardAt.put(of, now);
        Map<String, Was> b = was.get(of);
        return b == null || at == null || now < at || now - at > most ? new HashMap<String, Was>() : b;
    }

    private boolean add(String station, int what, String id, String who, String far, boolean city, long now) {
        for (Iterator<Long> i = told.values().iterator(); i.hasNext(); ) if (Math.abs(now - i.next()) > ONCE) i.remove();
        if (told.put(id + " " + what + " " + station, now) != null) return false;
        if (city ? !prefs.metroAlerts : !prefs.stationAlerts) return true;  // Only to be heard.
        News n = new News();
        n.station = station; n.what = what; n.who = who; n.far = far; n.city = city; n.at = now;
        news.add(n);
        return true;
    }

    // ------------------------------------------------------------ the messages

    /** About once a second. now: clock milliseconds. real: running time. */
    void tick(long now, long real) {
        for (Iterator<News> i = news.iterator(); i.hasNext(); ) {
            News n = i.next();
            if (now - n.at > (n.city ? CITY_OLD_MS : OLD_MS) || now < n.at || !prefs.station(n.station) || (n.city ? !prefs.metroAlerts || !prefs.metro : !prefs.stationAlerts || !prefs.trains)) i.remove();
        }
        if (news.isEmpty() || real - toldAt < GAP_MS || host.reading()) return;
        toldAt = real;
        News first = news.get(0);
        for (News n : news) if (!n.city) { first = n; break; }  // The rarer ones first.
        List<News> some = new ArrayList<>();
        for (Iterator<News> i = news.iterator(); i.hasNext(); ) { News n = i.next(); if (n.station.equals(first.station) && n.what == first.what && n.city == first.city) { some.add(n); i.remove(); } }
        int many = some.size();
        String did = first.what == CAME ? " just arrived at " : " just left ", name = prefs.stationName(first.station);
        if (many == 1) { host.tell(first.station, first.who + did + name, first.far.isEmpty() ? "Tap to see the next trains" : first.far); return; }
        List<String> who = new ArrayList<>();
        for (News n : some) if (!who.contains(n.who)) who.add(n.who);
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < who.size() && i < 3; i++) names.append(i > 0 ? ", " : "").append(who.get(i));
        if (who.size() > 3) names.append(" and ").append(who.size() - 3).append(" more");
        host.tell(first.station, many + " trains" + did + name, names.toString());
    }
}
