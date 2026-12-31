package com.flightframe;

import com.flightframe.Airports.Airport;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** What is landing at one airport and what has just left it, worked out from where the aircraft are and how they move. */
final class Board {
    static final int NONE = 0, COMING = 1, LANDING = 2, LANDED = 3, LEFT = 4;
    static final double REACH_KM = 185;  // As far out as its aircraft are asked for.
    private static final long KEEP_MS = 20 * 60000, GONE_MS = 90000;

    static final class Move {
        Plane plane;
        String hex, name, other = "", place = "";  // other: the airport at the far end, as listed.
        int state;
        long since, seen;   // elapsedRealtime of the last change of state, and of the last report.
        long clock;         // Wall clock of the landing or departure.
        double km;
        long toldAt = -1;   // When it was last announced.
    }

    final Airport airport;
    final Map<String, Move> moves = new HashMap<>();
    Map<String, String[]> routes;  // Flight numbers listed as calling here, with all their airports; null until loaded.
    int routeTries;
    long routesAt = -1;            // When they were last asked for.
    private long startedAt = -1;

    Board(Airport airport) { this.airport = airport; }

    /**
     * What an aircraft is doing at this airport, from one report. table is the airports its flight number is listed as
     * calling at, or null: a listing alone is wrong too often, so it only counts when the aircraft moves to match.
     */
    static int judge(Airport a, Airports airports, double lat, double lon, float altFt, float climbFpm, float course, String callsign, String[] table) {
        if (Float.isNaN(altFt) || Float.isNaN(climbFpm)) return NONE;
        double km = Geo.km(lat, lon, a.lat, a.lon), high = altFt - a.elevation;
        if (km > REACH_KM) return NONE;
        boolean liner = Route.airline(callsign), listedTo = false, listedFrom = false;
        for (int i = 0; table != null && i < table.length; i++) {
            if (!table[i].equals(a.code)) continue;
            listedTo |= i > 0;
            listedFrom |= i < table.length - 1;
        }
        double off = Float.isNaN(course) ? 180 : Math.abs((Geo.bearing(lat, lon, a.lat, a.lon) - course + 540) % 360 - 180);
        if (climbFpm > 300) {
            if (high < 4000 && km < 15) {
                Airport from = liner ? Route.airborne(airports, lat, lon, altFt) : null;
                if (from != null && from.code.equals(a.code)) return LEFT;
                if (!liner && high < 1500 && km < 5 && (km < 2 || off > 120)) return LEFT;
            }
            return listedFrom && km < 60 && high < 300 * km + 4000 && high > 60 * km && off > 100 ? LEFT : NONE;
        }
        // Low enough to be on the way down here, and heading this way unless it is already circling around to land.
        boolean down = climbFpm < -300 ? high < 260 * km + 6000 : high < 130 * km + 3000 && high < 14000;
        // One listed both ways may just as well be leaving, so it has to be pointed here.
        boolean coming = listedTo && down && off < (km < 45 && !listedFrom ? 180 : 60);
        // Too far out to be landing. Which other field it may be coming down to makes no difference, and takes long to find out.
        if (!coming && km > (liner ? Route.LINER_KM : Route.OTHER_KM) + 0.5) return NONE;
        if (climbFpm < -200) {
            if (listedTo && km < 5 && high < 1500) return LANDING;  // Over the runway, already past the middle of the field.
            Airport to = Float.isNaN(course) ? null : Route.landing(airports, lat, lon, altFt, course, liner, listedTo ? a : null);
            if (to != null) return to.code.equals(a.code) ? LANDING : NONE;
        }
        if (climbFpm > -300 && km < 10 && high < 2500) return NONE;  // Just lifting off looks the same.
        return coming ? COMING : NONE;
    }

    /** Takes in the newest reports. Returns the aircraft that just began landing or just left, once each. */
    List<Move> update(Collection<Plane> planes, Airports airports, long now, long clock) {
        if (startedAt < 0) startedAt = now;
        List<Move> news = new ArrayList<>();
        for (Plane p : planes) {
            if (p.wide || p.age(now) > 60000 || Math.abs(p.lat - airport.lat) > REACH_KM / 110) continue;
            Move m = moves.get(p.hex);
            if (m != null && m.seen == p.fixAt) continue;
            if (p.ground) {
                if (m == null) continue;
                m.seen = p.fixAt;
                m.km = Geo.km(p.lat, p.lon, airport.lat, airport.lon);
                if ((m.state == LANDING || m.state == COMING) && m.km < 8) change(m, LANDED, now, clock);
                continue;
            }
            String[] table = routes == null || p.callsign.startsWith("AAY") ? null :  // Allegiant's listings are wrong too often.
                    routes.get(p.callsign);
            int state = judge(airport, airports, p.lat, p.lon, p.altFt, p.climbFpm, p.trackDeg, p.callsign, table);
            if (state == NONE) {
                // Leveling off on the way in is not leaving the list; flying away is.
                if (m == null) continue;
                m.seen = p.fixAt;
                double km = Geo.km(p.lat, p.lon, airport.lat, airport.lon);
                if ((m.state == COMING || m.state == LANDING) && km > m.km + 15) moves.remove(p.hex); else if (m.state == LEFT || km < m.km) m.km = km;
                continue;
            }
            if (m == null) {
                m = new Move();
                m.hex = p.hex;
                moves.put(p.hex, m);
            } else if (m.state == LANDING && state == COMING || m.state == LANDED && state != LEFT) state = m.state;
            else if (m.state == LEFT && state != LANDING) state = LEFT;  // Some level off or dip on the way out.
            m.plane = p;
            m.name = p.label();
            m.seen = p.fixAt;
            m.km = Geo.km(p.lat, p.lon, airport.lat, airport.lon);
            boolean fresh = state != m.state;
            if (fresh) {
                change(m, state, now, clock);
                if (state == LEFT && m.km > 6 && p.speedKt > 100) {  // First noticed some way out: it left a little earlier.
                    long ago = (long) (m.km / (p.speedKt * 1.852 * 0.8) * 3600000);
                    m.since -= ago;
                    m.clock -= ago;
                }
            }
            if (m.other.isEmpty()) far(m, table, airports);
            // Not for what was already under way when the watching began.
            // Nor again for one that goes round and round, practicing landings.
            if (fresh && (state == LANDING || (state == LEFT && m.km < 20)) && (m.toldAt < 0 || now - m.toldAt > 15 * 60000)) {
                m.toldAt = now;
                if (now - startedAt > 25000) news.add(m);
            }
        }
        for (Iterator<Move> it = moves.values().iterator(); it.hasNext(); ) {
            Move m = it.next();
            // The last of a landing is often below what receivers can hear.
            if (m.state == LANDING && now - m.seen > 40000 && m.km < 12) change(m, LANDED, m.seen, clock - (now - m.seen));
            boolean over = m.state == LANDED || m.state == LEFT;
            if (now - (over ? m.since : m.seen) > (over ? KEEP_MS : GONE_MS)) it.remove();
        }
        return news;
    }

    private static void change(Move m, int state, long now, long clock) {
        if (m.state == LEFT != (state == LEFT)) m.other = m.place = "";
        m.state = state;
        m.since = now;
        m.clock = clock;
    }

    /** The other end of the flight, when the listing has this airport exactly once at the right end. */
    private void far(Move m, String[] table, Airports airports) {
        String code = null;
        for (int i = 0; table != null && i < table.length; i++) {
            if (!table[i].equals(airport.code)) continue;
            int at = m.state == LEFT ? i + 1 : i - 1;
            if (at < 0 || at >= table.length) continue;
            if (code != null && !code.equals(table[at])) return;
            code = table[at];
        }
        Airport a = code == null ? null : airports.find(code);
        if (a == null) return;
        m.other = a.shown();
        m.place = a.place;
    }

    /** Arrivals nearest first, or departures newest first. */
    List<Move> list(boolean arriving) {
        List<Move> out = new ArrayList<>();
        for (Move m : moves.values()) if (arriving == (m.state != LEFT)) out.add(m);
        Collections.sort(out, (a, b) -> !arriving ? Long.compare(b.since, a.since)
                : a.state == LANDED != (b.state == LANDED) ? (a.state == LANDED ? 1 : -1)
                : a.state == LANDED ? Long.compare(b.since, a.since) : Double.compare(a.km, b.km));
        return out;
    }

    int count(int state) {
        int n = 0;
        for (Move m : moves.values()) if (m.state == state) n++;
        return n;
    }
}
