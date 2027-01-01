package com.flightframe;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Rocket launches, crews on their way home and space stations on the map: when they are shown, what the map follows,
 * and their lines in the list and card. Part of MapView, in the same units. Main thread only.
 *
 * What is followed has a name: L and the launch's number, U and the number of one that is still to come and was picked from
 * the list in the settings, R and the landing's, or S and the number in the catalog of things in orbit.
 */
final class Space {
    private static final int ISS = 25544, TIANGONG = 48274, HUBBLE = 20580;
    private static final int FLOWN = 0xffffc27a, HOME = 0xff9fe0b4, TEXT = MapView.TEXT, SOFT = MapView.SOFT, INK = MapView.INK;
    private static final float GONE = MapView.GONE;
    private static final long STATION_MS = 95 * 60000, NOTE_MS = 5 * 60000, LATE_MS = 400000, PAD_MS = 20 * 60000, LOOK_MS = 5 * 60000;
    private static final java.util.regex.Pattern CRAFTS = java.util.regex.Pattern.compile("(CREW DRAGON|DRAGON|SOYUZ|PROGRESS|SHENZHOU|TIANZHOU|STARLINER|CYGNUS|HTV|ORION|DREAM CHASER).*");

    private final MapView m;
    private final RocketArt art = new RocketArt();
    final Launches source;
    private List<Launch> going = Collections.emptyList();        // On the map just now.
    private List<Launch> shown = Collections.emptyList();        // Those and the one that is looked at ahead of its time.
    private List<Homecoming> coming = Collections.emptyList();
    private List<Orbit> ships = Collections.emptyList();
    private final Map<Integer, List<String>> docked = new HashMap<>();
    private final Set<String> hidden = new HashSet<>(), told = new HashSet<>();
    private final Map<String, long[]> seen = new HashMap<>();    // Launches seen on the pad: when word of the liftoff came, and how old it was then.
    private Launch last;                                         // The one that is followed.
    private Homecoming lastLanding;
    private long tickAt, shipsAt, guestAt;
    private int shipsFor = -1;
    private String was = "", trouble = "";                       // trouble: what goes wrong with a practice launch.
    double quick;                                                // The quickest one on the screen, in pixels a millisecond.

    Space(MapView m) { this.m = m; source = new Launches(m.prefs, m.tracker.feed::askWeather); }

    /** Whether something typed into the search is meant for here: LAUNCH, LANDING, or a station's name. Else null. */
    static String word(String typed) {
        String s = typed.trim().toUpperCase(Locale.US);
        if (s.matches("LAUNCH|ROCKET|LIFTOFF")) return "LAUNCH";
        if (s.matches("LAUNCH (HOLD|FAILURE)")) return s;
        if (s.matches("BOOSTBACK|RTLS|LAUNCH LAND|FALCON HEAVY|STARSHIP|NEW GLENN")) return s.equals("LAUNCH LAND") || s.equals("RTLS") ? "BOOSTBACK" : s;
        if (s.matches("LANDING|SPLASHDOWN|REENTRY")) return "LANDING";
        if (s.matches("ISS|SPACE ?STATION|INTERNATIONAL SPACE STATION")) return "S" + ISS;
        if (s.matches("TIANGONG|CSS")) return "S" + TIANGONG;
        return s.equals("HUBBLE") ? "S" + HUBBLE : null;
    }

    void rehearse(String word) {
        long now = System.currentTimeMillis();
        int which = java.util.Arrays.asList("LAUNCH", "BOOSTBACK", "FALCON HEAVY", "STARSHIP", "NEW GLENN").indexOf(word.startsWith("LAUNCH") ? "LAUNCH" : word);  // As the examples of Launch.
        if (which >= 0) {
            Launch l = null;
            if (which == 0) for (Launch x : source.list) if (l == null && x.american && !x.times.isEmpty() && x.kind != null) l = x;
            source.practice = (l == null ? Launch.example(which) : l).rehearsal(now + 60000);
            trouble = word.startsWith("LAUNCH ") ? word.substring(7) : "";
            hidden.remove("Lpractice");
            told.clear();
            seen.clear();
            sort(now);
            m.pick("Lpractice");
        } else if (word.equals("LANDING")) {
            Homecoming h = new Homecoming();
            h.id = "practice"; h.title = "Crew Dragon"; h.place = "San Diego"; h.lands = now + 14 * 60000;
            h.exact = h.practice = true;
            h.settle();
            source.practiceLanding = h;
            hidden.remove("Rpractice");
            sort(now);
            m.pick("Rpractice");
        } else if (ahead(word)) {
            Launch l = launch(word);
            if (l == null) m.message("That launch isn't on the list any more", "", false); else look(l);
        } else if (word.startsWith("R")) open(word);
        else if (orbit(word) == null) {
            if (m.prefs.orbits) { sought = word; soughtAt = SystemClock.elapsedRealtime(); }
            m.message(m.prefs.orbits ? "Its orbit isn't here yet" : "Space stations are turned off", m.prefs.orbits ? "The map goes there if it comes soon" : "Turn them on in Settings, under Space", false);
        } else m.pick(word);
    }

    private static final long SEEK_MS = 2 * 60000;
    private String sought;                                       // Searched for before its orbit was here.
    private long soughtAt;

    /** Goes to it once its orbit has come, unless somebody has touched the map since. */
    private void seek() {
        if (sought == null) return;
        String id = sought;
        if (!m.prefs.orbits || m.tracker.touchedAt > soughtAt || SystemClock.elapsedRealtime() - soughtAt > SEEK_MS) sought = null;
        else if (orbit(id) != null) { sought = null; m.pick(id); }
    }

    /** All that the search can find here. The stations and Hubble also while they are switched off or their orbits aren't here yet. */
    List<Named.Thing> things(long now) {
        List<Named.Thing> out = new ArrayList<>();
        out.add(station(ISS, "Space Station", "In orbit", "ISS", "International Space Station", "Crew Dragon", "Soyuz", "Progress", "Cygnus"));
        out.add(station(TIANGONG, "Tiangong", "Chinese space station", "CSS", "Chinese Space Station", "Shenzhou", "Tianzhou"));
        out.add(station(HUBBLE, "Hubble", "Space telescope", "Hubble Space Telescope", "HST"));
        for (Orbit o : ships) if (o.number != ISS && o.number != TIANGONG && o.number != HUBBLE) out.add(new Named.Thing("S" + o.number, name(o), station(o.number) ? "Space station" : "In orbit", CRAFT, brief(name(o))));
        if (m.prefs.orbits) for (Map.Entry<Integer, List<String>> d : docked.entrySet()) for (String s : d.getValue()) {
            Orbit to = source.orbit(d.getKey());
            if (to != null) out.add(new Named.Thing("S" + to.number, s, "Docked at " + name(to).replaceFirst("^The ", "the "), CRAFT, brief(s)));
        }
        for (Homecoming h : coming) if (!h.practice) out.add(new Named.Thing("R" + h.id, h.title.isEmpty() ? h.ship : h.title, "Coming home, lands at " + m.prefs.when(h.lands, h.zone()), CRAFT, h.ship));
        List<Launch> all = m.prefs.launches ? source.ahead(now) : new ArrayList<>();
        int n = all.size();
        out.add(m.prefs.launches ? new Named.Thing(Named.Thing.LIST, "Upcoming launches", n == 0 ? "The list isn't here yet" : n == 1 ? "1 rocket launch" : n + " rocket launches", "Rockets", "Launches", "Rocket launches")
            : new Named.Thing(Named.Thing.LIST, "Upcoming launches", "Switched off", "Rockets", "Launches", "Rocket launches", "SpaceX", "Falcon 9", "Falcon Heavy", "Starlink", "Starship"));
        for (Launch l : all) if (!l.hop()) {
            String when = l.up() || l.status == Launch.FAILURE || l.status == Launch.HOLD ? l.left(now, false) : l.when(m.prefs);
            out.add(new Named.Thing("U" + l.id, l.mission.isEmpty() ? l.name() : l.mission, (l.mission.isEmpty() ? "" : l.name() + " \u00b7 ") + when, "Rockets " + l.maker + (l.maker.equals("SpaceX") ? " X" : ""), l.name()));
        }
        return out;
    }

    private static final String CRAFT = "Spacecraft Spaceships Satellites";

    /** names: the last ones are of craft that fly there, for as long as nothing is known of any. */
    private Named.Thing station(int number, String name, String what, String... names) {
        List<String> there = m.prefs.orbits ? docked.get(number) : null;
        if (there != null) names = java.util.Arrays.copyOf(names, 2);
        if (!m.prefs.orbits) what += " \u00b7 Switched off";
        return new Named.Thing("S" + number, name, what + (there == null || there.isEmpty() ? "" : " \u00b7 " + there.size() + " docked"), CRAFT, names);
    }

    /** As the flights are called for short: Crew-13, SZ-24. */
    private static String brief(String name) { return name.replace("Crew Dragon ", "Crew-").replace("Shenzhou-", "SZ-").replace("Tianzhou-", "TZ-"); }

    /** From a message. */
    void open(String id) { if (launch(id) != null || landing(id) != null || orbit(id) != null) m.pick(id); }

    static boolean orbits(String id) { return id.startsWith("S"); }
    static boolean ahead(String id) { return id.startsWith("U"); }

    /** Goes to one from the list in the settings: to its pad, or along with it when it is on. */
    void look(Launch l) {
        hidden.remove("L" + l.id);
        sort(System.currentTimeMillis());
        m.pick((going.contains(l) ? "L" : "U") + l.id);
        sort(System.currentTimeMillis());
        m.refresh();
        m.panels.invalidate();
    }

    private String id(Launch l) { return (going.contains(l) ? "L" : "U") + l.id; }

    Launch launch(String id) {
        if (ahead(id)) { if (m.prefs.launches) for (Launch l : source.list) if (id.equals("U" + l.id) && l.kind != null && !l.hop() && l.coming(System.currentTimeMillis())) return l; return null; }
        for (Launch l : going) if (id.equals("L" + l.id)) return l;
        return null;
    }
    Homecoming landing(String id) { for (Homecoming h : coming) if (id.equals("R" + h.id)) return h; return null; }
    Orbit orbit(String id) { return id.startsWith("S") && m.prefs.orbits ? source.orbit(Integer.parseInt(id.substring(1))) : null; }

    // ------------------------------------------------------------ time

    /**
     * Seconds since the liftoff, as they are drawn. That a rocket has left is only known some moments later: then it
     * leaves the pad on the frame a little faster than in life, and then hurries after the real time.
     */
    double time(Launch l, long now) {
        double t = l.since(now);
        if (!l.up()) return l.practice ? t : Math.min(t, -5);
        long[] s = seen.get(l.id);
        if (s == null || s[0] == 0 || s[0] - l.net > LATE_MS) return t;
        double u = (now - s[0]) / 1000.0;
        return Math.min(t, u < 10 ? -3 + 1.5 * u : 12 + 5 * (u - 10));
    }

    /** Called for every drawing. */
    void tick(long now) {
        if (now / 1000 == tickAt) return;
        tickAt = now / 1000;
        source.tick(now);
        seek();
        Launch p = source.practice;
        if (p != null && trouble.equals("HOLD")) {  // For a quarter of a minute, 15 seconds before the liftoff.
            if (p.status == Launch.GO && p.since(now) >= -15) p.status = Launch.HOLD;
            else if (p.status == Launch.HOLD && p.since(now) >= -1.5) { p.status = Launch.GO; p.net = now + 40000; trouble = ""; }
        } else if (p != null && trouble.equals("FAILURE") && p.since(now) >= 75) { p.status = Launch.FAILURE; source.practice = p = null; }
        if (p != null && p.status != Launch.HOLD) { if (p.since(now) >= 0) p.status = Launch.FLYING; if (p.since(now) > p.done()) source.practice = null; }
        if (source.practiceLanding != null && source.practiceLanding.left(now) < -Homecoming.AFTER) source.practiceLanding = null;
        sort(now);
        String due = "";
        for (Launch l : going) {
            if (!l.up()) seen.put(l.id, new long[1]);
            else if (seen.containsKey(l.id) && seen.get(l.id)[0] == 0 && !l.practice) seen.put(l.id, new long[] {now});
            if (due.isEmpty() && l.american) due = "L" + l.id;
        }
        for (Homecoming h : coming) if (due.isEmpty() && h.american) due = "R" + h.id;
        follow(due, now);
        if (m.tracker.sounds != null) { Launch l = ahead(m.tracker.guest) ? null : launch(m.tracker.guest); m.tracker.sounds.launch(l, l == null ? 0 : time(l, now), l == null ? 0 : l.since(now)); }
        notes(now);
    }

    private void sort(long now) {
        // One that was sent away and then put off for longer is news again.
        for (Launch x : source.list) if (x.since(now) < -3600) { hidden.remove("L" + x.id); told.remove("L" + x.id); }
        List<Launch> l = new ArrayList<>();
        if (m.prefs.launches) for (Launch x : source.list) if (x.kind != null && !x.hop() && !hidden.contains("L" + x.id) && x.on(now)) l.add(x);
        if (source.practice != null && !hidden.contains("Lpractice")) l.add(source.practice);
        List<Homecoming> h = new ArrayList<>();
        if (m.prefs.launches) for (Homecoming x : source.landings) if (!hidden.contains("R" + x.id) && x.on(now)) h.add(x);
        if (source.practiceLanding != null && !hidden.contains("Rpractice")) h.add(source.practiceLanding);
        going = l;
        Launch look = ahead(m.tracker.guest) ? launch(m.tracker.guest) : null;
        if (look != null && !l.contains(look)) { l = new ArrayList<>(l); l.add(look); }
        shown = l;
        coming = h;
        if (!m.prefs.orbits) { ships = Collections.emptyList(); return; }
        if (shipsFor == source.version && now - shipsAt < 10 * 60000) return;
        shipsFor = source.version;
        shipsAt = now;
        List<Orbit> o = new ArrayList<>();
        docked.clear();
        for (Orbit s : source.orbits) if ((station(s.number) || s.number == HUBBLE) && !Launches.old(s, now) && s.at(now) != null) { o.add(s); docked.put(s.number, new ArrayList<>()); }
        for (Orbit s : source.orbits) {
            if (station(s.number) || !CRAFTS.matcher(s.name).matches() && Craft.named(s.name, "up", false).isEmpty() || Launches.old(s, now)) continue;
            double[] at = s.at(now);
            if (at == null) continue;
            Orbit to = null;
            for (Orbit h2 : source.orbits) if (station(h2.number)) {
                double[] b = h2.at(now);
                if (b != null && Math.hypot(Math.hypot(at[0] - b[0], at[1] - b[1]), at[2] - b[2]) < 50) to = h2;
            }
            if (to != null && docked.containsKey(to.number)) docked.get(to.number).add(Launches.called(s.name));
            else if (to == null && !s.name.contains(" DEB") && !s.name.contains(" R/B")) o.add(s);  // One on its own.
        }
        ships = o;
    }

    private void follow(String due, long now) {
        Tracker t = m.tracker;
        if (!t.guest.equals(was)) { was = t.guest; guestAt = SystemClock.elapsedRealtime(); }
        if (t.guest.startsWith("L")) {
            Launch l = launch(t.guest);
            if (l != null) { last = l; }
            else { if (t.sounds != null) t.sounds.over(lastWord()); t.guestOver(ending(now)); return; }
        } else if (t.guest.startsWith("R")) {
            Homecoming h = landing(t.guest);
            if (h != null) lastLanding = h;
            else { t.guestOver(landed(now)); return; }
        } else if (t.guest.startsWith("S")) {
            if (orbit(t.guest) == null) { t.guestOver("Space stations are turned off"); return; }
            if (SystemClock.elapsedRealtime() - guestAt > STATION_MS) { t.guestOver(name(orbit(t.guest)) + " has gone round the Earth once"); return; }
        }
        if (ahead(t.guest)) {
            Launch l = launch(t.guest);
            long since = SystemClock.elapsedRealtime() - guestAt;
            if (l == null) { t.guestOver(m.prefs.launches ? "That launch isn't on the list any more" : "Rocket launches are turned off"); return; }
            if (going.contains(l) && !l.american) { m.pick("L" + l.id); return; }  // One in the US comes by itself.
            boolean soon = l.exact && l.since(now) > -3600;
            if (since > PAD_MS && !soon || since > LOOK_MS && SystemClock.elapsedRealtime() - t.touchedAt > LOOK_MS && t.watchedUp()) { t.guestOver("Enough of the launch pad"); return; }
        }
        if (t.guests(due, m.busyNow())) {
            told.add(due);
            if (due.startsWith("R")) lastLanding = landing(due);
            say(due, now, true);
        } else if (!due.isEmpty() && !t.guest.equals(due) && !told.contains(due) && !hidden.contains(due)) {
            if (t.followed != null && say(due, now, false)) told.add(due);
        }
        Launch l = launch(t.guest);
        if (l != null && time(l, now) >= 0 && told.add("up " + l.id)) m.message(time(l, now) < 60 ? "Liftoff!" : l.name() + " is on its way up", time(l, now) < 60 ? l.name() + " from " + l.from() : "From " + l.from(), true);
    }

    private boolean say(String due, long now, boolean first) {
        Launch l = launch(due);
        if (l != null) {
            long left = Math.max(1, (long) Math.ceil(-l.since(now) / 60));
            String when = l.up() ? " is on its way up" : l.status == Launch.HOLD ? " is on hold" : left == 1 ? " lifts off in a minute" : " lifts off in " + left + " minutes";
            return m.tell(due, l.name() + when, "From " + l.from(), first);
        }
        Homecoming h = landing(due);
        return h != null && m.tell(due, h.ship + " is coming home", "It should land " + h.where + " at " + m.prefs.time(h.lands, h.zone()), first);
    }

    /** What became of the followed crew. */
    private String landed(long now) {
        Homecoming h = lastLanding;
        if (!m.prefs.launches && !(h != null && h.practice)) return "Rocket launches are turned off";
        if (h == null) return "The crew should be back on Earth";
        for (Homecoming x : source.landings) if (x.id.equals(h.id)) h = x;
        return h.lands > now ? "The landing of " + h.ship + " is put off" : "The crew should be back on Earth";
    }

    /** What became of the followed launch. */
    private String ending(long now) {
        Launch l = last;
        if (!m.prefs.launches && !(l != null && l.practice)) return "Rocket launches are turned off";
        if (l == null) return "The launch is over";
        for (Launch x : source.list) if (x.id.equals(l.id)) l = x;
        if (l.status == Launch.FAILURE) return l.name() + " didn't make it to orbit";
        if (l.up()) return l.name() + (l.status == Launch.SUCCESS || l.status == Launch.DEPLOYED ? " is in orbit" : " should be in orbit");
        double t = l.since(now);
        if (l.exact && t < -Launch.LEAD) return l.name() + " is put off until " + (t > -12 * 3600 ? "" : l.day("EEEE", false) + ", ") + m.prefs.time(l.net, l.zone());
        return t >= Launch.WAIT && l.status == Launch.GO ? "No word yet from " + l.name() : l.name() + " is put off";
    }

    /** The same for the voice, or empty when there is nothing to add. */
    private String lastWord() {
        Launch l = last;
        if (l == null || !m.prefs.launches && !l.practice) return "";
        for (Launch x : source.list) if (x.id.equals(l.id)) l = x;
        return l.status == Launch.FAILURE ? "failure" : l.up() ? "" : l.since(System.currentTimeMillis()) >= Launch.WAIT && l.status == Launch.GO ? "noword" : "late";
    }

    // ------------------------------------------------------------ passes over home

    private final Map<Integer, Orbit.Pass> passes = new HashMap<>();
    private final Set<Integer> asked = new HashSet<>();
    private String passesFor = "";
    private long passesAt;

    /** The next time a station can be seen from home, worked out in the background. */
    private void notes(long now) {
        if (!m.prefs.orbits || now < Launches.NO_TIME || SystemClock.elapsedRealtime() - passesAt < 5000) return;
        passesAt = SystemClock.elapsedRealtime();
        String key = source.version + " " + m.prefs.homeLat + " " + m.prefs.homeLon;
        if (!key.equals(passesFor)) { passesFor = key; passes.clear(); }
        for (Orbit o : source.orbits) {
            final int n = o.number;
            if (!station(n) || Launches.old(o, now)) continue;
            Orbit.Pass p = passes.get(n);
            if (!passes.containsKey(n) || p != null && p.sets < now) {
                if (!asked.isEmpty()) continue;
                asked.add(n);
                double lat = m.prefs.homeLat, lon = m.prefs.homeLon;
                m.tracker.feed.askWeather(() -> {
                    Orbit.Pass found = o.next(now, lat, lon, 72, true);
                    m.post(() -> { asked.remove(n); if (key.equals(passesFor)) passes.put(n, found); m.panels.invalidate(); });
                });
            } else if (p != null && p.rises - now < NOTE_MS && now < p.best && !told.contains("pass " + p.rises)
                    && (m.tracker.guest.isEmpty() || m.tracker.guest.equals("S" + n))
                    && m.tell("S" + n, name(o) + " flies over at " + m.prefs.time(p.rises), "Look " + direction(p.from) + ". A bright, steady light, gone after " + Math.max(1, Math.round((p.sets - p.rises) / 60000f)) + " minutes", false)) told.add("pass " + p.rises);
        }
    }

    private static String direction(String d) {
        return d.replace("N", "north").replace("S", "south").replace("E", "east").replace("W", "west");
    }

    /** Also one that only the livery file knows, by a drawing with its number. */
    private static boolean station(int number) { return number == ISS || number == TIANGONG || number != HUBBLE && Craft.of(String.valueOf(number)) != null; }

    static String name(Orbit o) {
        return o.number == ISS ? "The Space Station" : o.number == TIANGONG ? "Tiangong" : o.number == HUBBLE ? "Hubble" : Launches.called(o.name);
    }

    // ------------------------------------------------------------ the map

    /** Where the map should be for the one that is followed: the middle, and how close. Null when it isn't there. */
    double[] aim() {
        long now = System.currentTimeMillis();
        String id = m.tracker.guest;
        List<double[]> all = new ArrayList<>();
        Launch l = launch(id);
        Homecoming h = landing(id);
        Orbit o = orbit(id);
        float most = 9.5f;
        if (l != null) {
            double t = time(l, now);
            all.add(new double[] {l.lat, l.lon});
            Launch.Spot s = l.first(Math.max(0, t));
            all.add(new double[] {s.lat, s.lon});
            if (t < l.split) all.add(l.ahead(l.returns.isEmpty() ? 420 : 160));
            for (Launch.Return r : l.returns) if (t < r.lands + 20) all.add(l.target(r));
        } else if (h != null) {
            all.add(new double[] {h.lat, h.lon});
            Launch.Spot s = h.at(h.left(now));
            all.add(new double[] {s.lat, s.lon});
            most = 8;
        } else if (o != null) {
            double[] p = o.over(now);
            if (p == null) return null;
            all.add(p);
            most = 4.2f;
        } else return null;
        double x0 = 9, x1 = -9, y0 = 9, y1 = -9, from = Geo.x(all.get(0)[1]);
        for (double[] p : all) {
            double x = Geo.x(p[1]), y = Geo.y(p[0]);
            if (x - from > 0.5) x -= 1; else if (from - x > 0.5) x += 1;
            x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y);
        }
        // The card and the list keep their places free.
        boolean wide = m.w > m.h;
        double across = (wide ? m.w - 820 : m.w - 160) / Math.max(1e-6, x1 - x0), down = (wide ? m.h - 340 : m.h - 860) / Math.max(1e-6, y1 - y0);
        float zoom = (float) Math.max(3.6, Math.min(most, Math.log(Math.min(across, down) / Geo.TILE) / Math.log(2)));
        zoom = Math.round(zoom * 5) / 5f;
        double scale = Geo.TILE * Math.pow(2, zoom);
        return new double[] {(x0 + x1) / 2 - (wide ? 70 : 0) / scale, (y0 + y1) / 2 + (wide ? -45 : 150) / scale, zoom, wide ? -70 : 0, wide ? -45 : 150};
    }

    private static final class Way { String key = ""; double[][] at; double[] when; }
    private final Map<String, Way> ways = new HashMap<>();

    /** The way of the rocket, or of one of its boosters, as points on the map. */
    private Way way(Launch l, int booster) {
        String key = l.id + l.net + l.status + l.returns.size();
        Way w = ways.get(l.id + booster);
        if (w != null && w.key.equals(key)) return w;
        if (ways.size() > 20) ways.clear();
        Launch.Return r = booster < 0 ? null : l.returns.get(booster);
        double from = r == null ? 0 : r.apart, to = r == null ? l.inOrbit : r.lands;
        w = new Way();
        w.key = key;
        w.at = new double[49][];
        w.when = new double[49];
        for (int i = 0; i < 49; i++) {
            w.when[i] = from + (to - from) * i / 48;
            Launch.Spot s = r == null ? l.first(w.when[i]) : l.back(r, w.when[i]);
            w.at[i] = new double[] {Geo.x(s.lon), Geo.y(s.lat)};
        }
        ways.put(l.id + booster, w);
        return w;
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** The part that is over as a line, the part ahead as dots. now: where it is, in the same time as when. */
    private void line(Canvas c, double[][] at, double[] when, double now, double[] here, int color) {
        float[] p = new float[2 * at.length + 2];
        int[] tint = new int[at.length + 1];
        java.util.Arrays.fill(tint, 0xe6000000 | color & 0xffffff);
        int n = 0, i = 0;
        for (; i < at.length && when[i] <= now; i++) {
            float x = m.sx(at[i][0], at[i][1]), y = m.sy(at[i][0], at[i][1]);
            if (x == GONE || n > 0 && Math.abs(x - p[2 * n - 2]) > m.scale() / 2) { if (n > 1) m.ribbon(c, p, tint, n, 3.6f); n = 0; if (x == GONE) continue; }
            p[2 * n] = x; p[2 * n++ + 1] = y;
        }
        float hx = m.sx(here[0], here[1]), hy = m.sy(here[0], here[1]);
        if (n > 0 && hx != GONE && Math.abs(hx - p[2 * n - 2]) < m.scale() / 2) { p[2 * n] = hx; p[2 * n++ + 1] = hy; }
        if (n > 1) m.ribbon(c, p, tint, n, 3.6f);
        paint.setColor(0xb3ffffff);
        float px = hx, py = hy, left = 14;
        for (; i < at.length; i++) {
            float x = m.sx(at[i][0], at[i][1]), y = m.sy(at[i][0], at[i][1]);
            double far = x == GONE || px == GONE ? 9999 : Math.hypot(x - px, y - py);
            if (far < 1500) for (; left <= far; left += 12) c.drawCircle(px + (x - px) * left / (float) far, py + (y - py) * left / (float) far, 1.9f, paint);
            left = far < 1500 ? left - (float) far : 12;
            px = x; py = y;
        }
    }

    void drawWays(Canvas c) {
        long now = System.currentTimeMillis();
        for (Launch l : shown) {
            double t = time(l, now);
            Launch.Spot s = l.first(Math.max(0, Math.min(t, l.inOrbit)));
            Way w = way(l, -1);
            line(c, w.at, w.when, t, new double[] {Geo.x(s.lon), Geo.y(s.lat)}, FLOWN);
            for (int i = 0; i < l.returns.size(); i++) {
                Launch.Return r = l.returns.get(i);
                if (i > 0 && r.side && l.returns.get(i - 1).side && Math.abs(r.lands - l.returns.get(i - 1).lands) < 30 && Geo.km(l.target(r)[0], l.target(r)[1], l.target(l.returns.get(i - 1))[0], l.target(l.returns.get(i - 1))[1]) < 2) continue;  // Side by side.
                Launch.Spot b = l.back(r, Math.max(r.apart, t));
                Way v = way(l, i);
                line(c, v.at, v.when, t, new double[] {Geo.x(b.lon), Geo.y(b.lat)}, HOME);
            }
        }
        for (Homecoming h : coming) {
            double left = h.left(now);
            double[][] at = new double[31][];
            double[] when = new double[31];
            for (int i = 0; i < 31; i++) {
                when[i] = -Homecoming.LEAD + Homecoming.LEAD * i / 30.0;
                Launch.Spot s = h.at(-when[i]);
                at[i] = new double[] {Geo.x(s.lon), Geo.y(s.lat)};
            }
            Launch.Spot s = h.at(Math.max(0, left));
            line(c, at, when, -left, new double[] {Geo.x(s.lon), Geo.y(s.lat)}, HOME);
        }
        Orbit o = orbit(m.tracker.guest);
        if (o != null) {
            if (track == null || trackOf != o || now - trackAt > 60000) {
                trackOf = o; trackAt = now;
                double[][] at = new double[93][];
                double[] when = new double[93];
                int n = 0;
                for (int i = 0; i < 93; i++) {
                    double[] p = o.over(now + (i - 46) * 60000L);
                    if (p == null) break;
                    when[i] = i - 46; at[i] = new double[] {Geo.x(p[1]), Geo.y(p[0])};
                    n++;
                }
                track = n == 93 ? at : null;
                trackWhen = when;
            }
            double[] p = o.over(now);
            if (track != null && p != null) line(c, track, trackWhen, (now - trackAt) / 60000.0, new double[] {Geo.x(p[1]), Geo.y(p[0])}, 0xffbfe3ff);
        }
    }

    private double[][] track;
    private double[] trackWhen;
    private Orbit trackOf;
    private long trackAt;

    private boolean put(double lat, double lon) {
        x = m.sx(Geo.x(lon), Geo.y(lat)); y = m.sy(Geo.x(lon), Geo.y(lat));
        return x != GONE && x > -80 && x < m.w + 80 && y > -80 && y < m.h + 80;
    }

    private float x, y;

    private void mark(Canvas c, String says, int color) {
        paint.setColor(0x66000000);
        c.drawCircle(x, y, 9, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.4f);
        paint.setColor(color);
        c.drawCircle(x, y, 7, paint);
        paint.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, 2.6f, paint);
        if (!says.isEmpty()) m.word(c, says, x, y + 26, 14, m.medium, TEXT, 0, 1, true);
    }

    /** How far to turn something on the map that leans this much along its course: upright it is seen from the side, level it points where its nose does. */
    private static float turn(double course, float lean) {
        double to = Math.IEEEremainder(course + (lean < 0 ? 180 : 0), 360);
        return (float) to * RocketArt.ease(Math.abs(lean) / 45);
    }

    /** The rockets themselves, and what is in orbit. */
    void draw(Canvas c) {
        quick = 0;
        if (!m.prefs.hasHome) return;
        long now = System.currentTimeMillis();
        int beat = (int) (SystemClock.uptimeMillis() / 90 % 100000);
        double perKm = 1 / Geo.kmPerPx(m.centerLat(), (float) (Math.log(m.scale() / Geo.TILE) / Math.log(2)));
        for (Orbit o : ships) {
            double[] p = o.over(now);
            if (p == null || !put(p[0], p[1])) continue;
            boolean on = m.tracker.guest.equals("S" + o.number);
            final int size = on ? 74 : 46;
            if (Ground.is(c)) m.mark(c, "craft " + o.number + size, x, y, size, size, to -> art.satellite(to, o.number, name(o), size));
            else {
                c.save();
                c.translate(x, y);
                art.satellite(c, o.number, name(o), size);
                c.restore();
            }
            m.word(c, name(o), x, y + (on ? 46 : 32), 15, m.medium, TEXT, 0, 1, true);
            quick = Math.max(quick, 0.0072 * perKm);
        }
        for (Launch l : shown) {
            double t = time(l, now);
            for (Launch.Return r : l.returns) if (put(l.target(r)[0], l.target(r)[1])) mark(c, r.kind == Launch.PAD ? near(l, r) ? "" : "Landing pad" : r.kind == Launch.SHIP ? "Drone ship, about here" : "Splashdown, about here", HOME);
            if (put(l.lat, l.lon)) mark(c, l.near(), FLOWN);
            for (Launch.Return r : l.returns) {
                if (t < r.apart) continue;
                Launch.Spot s = l.back(r, t);
                if (!put(s.lat, s.lon)) continue;
                float size = 34 / l.kind.first.tall, lean = (float) l.lean(r, t);
                m.sketch(c, "back " + l.id + l.returns.indexOf(r), x, y, 80, on -> {
                    on.rotate(turn(l.course, lean));
                    on.scale(size, size);
                    on.translate(0, l.kind.first.tall / 2 * RocketArt.ease(Math.abs(lean) / 45));
                    if (l.burning(r, t)) art.flame(on, 0, 0, l.kind.first.wide * 0.7f, l.kind.first.tall * 0.55f, l.kind.fuel, beat, 0);
                    float legs = t > r.lands - 6 && !l.kind.caught ? 1 : 0;
                    if (r.side) art.sideAlone(on, l.kind, 0, legs, true); else art.first(on, l.kind, 0, legs, true);
                });
                if (t < r.lands) quick = Math.max(quick, s.fast * perKm / 1000);
            }
            Launch.Spot s = l.first(Math.max(0, t));
            if (!put(s.lat, s.lon)) continue;
            Rocket k = l.kind;
            float all = k.tall(), size = 58 / all, lean = (float) l.lean(t);
            m.sketch(c, "up " + l.id, x, y, 110, on -> {
                on.rotate(turn(s.course, lean));
                on.scale(size, size);
                boolean one = t < l.split;
                on.translate(0, (one ? all / 2 : (k.second.tall + k.top.tall) / 2) * RocketArt.ease(lean / 45));
                if (!l.burning(t)) { } else if (one) art.flames(on, k, t < l.apart, all * 0.45f, beat, 0);
                else art.flame(on, 0, 0, k.second.wide, all * 0.3f, k.fuel, beat, 0.3f);
                if (one) art.whole(on, k, k.boosters > 0 && (l.apart <= 0 || t < l.apart), true);
                else art.upper(on, k, 0, t < l.open);
            });
            if (t > 0 && t < l.inOrbit) quick = Math.max(quick, s.fast * perKm / 1000);
        }
        for (Homecoming h : coming) {
            double left = h.left(now);
            if (put(h.lat, h.lon)) mark(c, "Lands about here", HOME);
            Launch.Spot s = h.at(left);
            if (!put(s.lat, s.lon)) continue;
            m.sketch(c, "home " + h.id, x, y, 130, on -> {
                on.scale(4, 4);
                art.capsule(on, h.ship, 2.5f, left < Homecoming.CHUTES && left > 0 ? 0.5f : 0, left < Homecoming.AIR && left > Homecoming.CHUTES + 60 ? 1 : 0, beat);
            });
            if (left > 0) quick = Math.max(quick, s.fast * perKm / 1000);
        }
    }

    private static boolean near(Launch l, Launch.Return r) { return Geo.km(l.lat, l.lon, l.target(r)[0], l.target(r)[1]) < 20; }

    /** What is at this place on the screen, or null. */
    String at(float tx, float ty) {
        long now = System.currentTimeMillis();
        for (Launch l : shown) { Launch.Spot s = l.first(Math.max(0, time(l, now))); if (put(s.lat, s.lon) && Math.hypot(x - tx, y - ty) < 40) return id(l); }
        for (Homecoming h : coming) { Launch.Spot s = h.at(h.left(now)); if (put(s.lat, s.lon) && Math.hypot(x - tx, y - ty) < 40) return "R" + h.id; }
        for (Orbit o : ships) { double[] p = o.over(now); if (p != null && put(p[0], p[1]) && Math.hypot(x - tx, y - ty) < 36) return "S" + o.number; }
        return null;
    }

    // ------------------------------------------------------------ list and card

    /** Stands for what the list and the card show. The scene counts the seconds by itself. */
    long showing() {
        long now = System.currentTimeMillis(), k = m.tracker.guest.hashCode() + source.version * 7L;
        for (Launch l : shown) k = k * 31 + l.id.hashCode() + l.status * 3 + (m.tracker.sounds != null && m.tracker.sounds.hears(l) ? 11 : 0) + l.net + (long) Math.floor(l.since(now) / 60) + next(l.steps(), time(l, now)) * 5 + (time(l, now) >= 0 ? 1 : 0);
        for (Homecoming h : coming) k = k * 31 + h.id.hashCode() + (long) Math.floor(h.left(now) / 60);
        for (Orbit.Pass p : passes.values()) k = k * 31 + (p == null ? 1 : p.rises);
        return k;
    }

    String credit() { return (m.prefs.launches ? ", The Space Devs" : "") + (m.prefs.orbits && !ships.isEmpty() ? ", CelesTrak" : ""); }

    private void row(Canvas c, float top, String title, String state, final String id) {
        boolean on = m.tracker.guest.equals(id);
        float right = m.w - 22;
        RectF box = new RectF(right - 270, top, right, top + 60), area = new RectF(box.left + 6, top + 6, right - 6, top + 54);
        m.panel(c, box, 28);
        if (on || m.held(area.centerX(), area.centerY())) {
            paint.setColor(on ? 0xffffffff : 0x33ffffff);
            c.drawRoundRect(area, 22, 22, paint);
        }
        float wide = m.asideWide(state, 14, m.regular);
        m.say(c, m.fit(title, 18, m.medium, 270 - 22 - 60 - 10 - wide), box.left + 22, top + 36, 18, on ? INK : TEXT, m.medium);
        m.aside(c, state, right - 60, top + 35, 14, on ? INK : SOFT, m.regular);
        if (!on) m.buttons.add(new MapView.Button(area, () -> m.pick(id)));
        m.cross(c, right - 32, top + 30, on, () -> dismiss(id));
    }

    /** Off the list and the map. */
    private void dismiss(String id) {
        if (!id.startsWith("S") && !ahead(id)) hidden.add(id);
        if (id.equals("Lpractice")) source.practice = null;
        if (id.equals("Rpractice")) source.practiceLanding = null;
        if (m.tracker.guest.equals(id)) m.tracker.stopGuest();
        sort(System.currentTimeMillis());
        m.refresh();
        m.panels.invalidate();
    }

    /** At the top of the list. */
    float rows(Canvas c, float top, boolean draw) {
        long now = System.currentTimeMillis();
        List<String[]> all = new ArrayList<>();
        for (Launch l : shown) {
            double t = time(l, now);
            if (!going.contains(l)) all.add(new String[] {l.name(), l.status == Launch.HOLD ? "On hold" : !l.exact || l.up() ? "" : l.since(now) < -86400 ? l.day("MMM d", false) : m.prefs.time(l.net, l.zone()), "U" + l.id});
            else all.add(new String[] {l.name(), t >= l.inOrbit ? "In orbit" : t >= 0 ? "Flying" : l.status == Launch.HOLD ? "On hold" : l.since(now) >= 0 ? "Waiting" : "In " + Math.max(1, (int) Math.ceil(-l.since(now) / 60)) + " min", "L" + l.id});
        }
        for (Homecoming h : coming) all.add(new String[] {h.ship, h.left(now) <= 0 ? "Landed" : "In " + Math.max(1, (int) Math.ceil(h.left(now) / 60)) + " min", "R" + h.id});
        Orbit o = orbit(m.tracker.guest);
        if (o != null) all.add(new String[] {o.number == ISS ? "Space Station" : name(o), "In orbit", "S" + o.number});
        for (int i = 0; i < all.size() && i < 3; i++) {
            m.taken.add(new RectF(m.w - 292, top, m.w - 22, top + 60));
            if (draw) row(c, top, all.get(i)[0], all.get(i)[1], all.get(i)[2]);
            top += 72;
        }
        return top;
    }

    /** "Docked: Soyuz MS-29, Crew Dragon 13 and 4 cargo ships". */
    static String docks(List<String> there) {
        List<String> crews = new ArrayList<>();
        int cargo = 0;
        for (String s : there) if (s.matches("(Crew|Soyuz|Shenzhou|Starliner|Orion).*") || !Craft.named(s, "chutes", false).isEmpty()) crews.add(s); else cargo++;
        if (cargo > 0) crews.add(cargo == 1 ? "a cargo ship" : cargo + " cargo ships");
        StringBuilder b = new StringBuilder(crews.isEmpty() ? "" : "Docked: ");
        for (int i = 0; i < crews.size(); i++) b.append(i == 0 ? "" : i == crews.size() - 1 ? " and " : ", ").append(crews.get(i));
        return b.toString();
    }

    private static int next(List<Object[]> steps, double t) { int i = 0; while (i < steps.size() && (Double) steps.get(i)[1] <= t) i++; return i; }

    void card(Canvas c, boolean draw) {
        long now = System.currentTimeMillis();
        String id = m.tracker.guest;
        Launch l = launch(id);
        Homecoming h = landing(id);
        Orbit o = orbit(id);
        if (l == null && h == null && o == null) return;
        float wide = Math.min(404, m.w - 44), left = 22, step = h != null && !Times.same(h.lands, h.zone(), m.prefs.here()) ? 36 : 25, tall = 18 + Scene.TALL + (o != null ? 210 : h != null ? 240 + (step - 25) * Math.min(4, h.steps().length) : 270), top = m.h - tall - 40;
        RectF box = new RectF(left, top, left + wide, top + tall);
        m.taken.add(new RectF(box));
        if (!draw) return;
        m.panel(c, box, 36);
        m.scene.show(l, h, o, left + (wide - Scene.WIDE) / 2, top + 18);
        float x = left + 24, inner = wide - 48, y = top + 18 + Scene.TALL + 26;
        List<Object[]> steps = new ArrayList<>();
        double t = 0;
        if (l != null) {
            title(c, l.name(), l.practice ? "Practice" : l.near(), x, y, inner);
            m.say(c, m.fit(l.mission.isEmpty() ? l.maker : l.mission, 16, m.regular, inner), x, y + 25, 16, SOFT, m.regular);
            steps = l.steps();
            t = time(l, now);
        } else if (h != null) {
            title(c, h.ship, h.practice ? "Practice" : "Coming home", x, y, inner);
            m.say(c, m.fit((h.water ? "Splashdown " : "Landing ") + h.where, 16, m.regular, inner), x, y + 25, 16, SOFT, m.regular);
            for (Object[] s : h.steps()) steps.add(new Object[] {s[0], -(Double) s[1]});
            t = -h.left(now);
        } else {
            List<String> there = docked.get(o.number);
            title(c, o.number == ISS ? "Space Station" : name(o), o.number == ISS ? "ISS" : o.number == TIANGONG ? "China" : o.number == HUBBLE ? "Telescope" : "Crew on board", x, y, inner);
            y += 27;
            String ships = o.number == HUBBLE ? "Looking into space since 1990" : there == null ? "" : docks(there);
            int cut = -1;  // On two lines when there are many.
            if (m.measure(ships, 15, m.regular) > inner) for (int i = ships.indexOf(", "); i > 0 && m.measure(ships.substring(0, i + 1), 15, m.regular) <= inner; i = ships.indexOf(", ", i + 1)) cut = i;
            m.say(c, cut < 0 ? m.fit(ships, 15, m.regular, inner) : ships.substring(0, cut + 1), x, y, 15, SOFT, m.regular);
            if (cut > 0) m.say(c, m.fit(ships.substring(cut + 2), 15, m.regular, inner), x, y + 21, 15, SOFT, m.regular);
            if (station(o.number)) {
                Orbit.Pass p = passes.get(o.number);
                boolean known = passes.containsKey(o.number);
                m.say(c, "Next seen from home", x, y + 56, 16, SOFT, m.regular);
                m.text.setTextAlign(Paint.Align.RIGHT);
                m.say(c, p != null ? (android.text.format.DateUtils.isToday(p.rises) ? "Today" : android.text.format.DateFormat.format("EEE", p.rises)) + " " + m.prefs.time(p.rises) : known ? "Not in 3 days" : "\u2026", x + inner, y + 56, 17, TEXT, m.medium);
                m.text.setTextAlign(Paint.Align.LEFT);
                if (p != null) m.say(c, m.fit("Look " + direction(p.from) + ", up to " + Math.round(p.high) + "\u00b0 high", 14, m.regular, inner), x, y + 78, 14, SOFT, m.regular);
            }
        }
        if (o == null) {
            y += 58;
            int next = next(steps, t), from = Math.max(0, Math.min(steps.size() - 4, next - 1));
            for (int i = from; i < steps.size() && i < from + 4; i++) {
                boolean done = i < next;
                double at = (Double) steps.get(i)[1];
                paint.setColor(done ? 0xff7fd8a0 : i == next ? 0xffffffff : 0x66ffffff);
                c.drawCircle(x + 5, y - 5, i == next ? 4.5f : 3.5f, paint);
                String when = l != null ? at == 0 ? l.exact ? m.prefs.time(l.net, l.zone()) : "Not set yet" : "+" + Scene.clock(at) : m.prefs.time(h.lands + (long) (at * 1000), h.zone());
                m.say(c, m.fit((String) steps.get(i)[0], 16, m.regular, inner - 32 - (step > 25 ? m.asideWide(when, 15, m.regular) : m.measure(when, 15, m.regular))), x + 20, y, 16, done ? SOFT : TEXT, i == next ? m.medium : m.regular);
                if (step > 25) m.aside(c, when, x + inner, y - 1, 15, SOFT, m.regular);
                else {
                    m.text.setTextAlign(Paint.Align.RIGHT);
                    m.say(c, when, x + inner, y, 15, SOFT, m.regular);
                    m.text.setTextAlign(Paint.Align.LEFT);
                }
                y += step;
            }
            m.say(c, l != null ? "Times and path are estimates" : "The path is an estimate", x, top + tall - 82, 12.5f, 0xffaeb7b5, m.regular);
        }
        final Sounds sounds = m.tracker.sounds;
        boolean heard = l != null && !ahead(id) && sounds != null;
        if (heard) m.speaker(c, x + inner - 24, top + tall - 44, sounds.hears(l), () -> { sounds.turn(l); m.panels.invalidate(); });
        m.textButton(c, ahead(id) ? "Close" : "Stop following", new RectF(x, top + tall - 68, x + inner - (heard ? 62 : 0), top + tall - 20), true, m.tracker::stopGuest);
    }

    private void title(Canvas c, String s, String beside, float x, float y, float inner) {
        float wide = m.measure(beside, 14, m.regular);
        m.say(c, m.fit(s, 28, m.medium, inner - wide - 12), x, y, 28, TEXT, m.medium);
        m.text.setTextAlign(Paint.Align.RIGHT);
        m.say(c, beside, x + inner, y - 1, 14, SOFT, m.regular);
        m.text.setTextAlign(Paint.Align.LEFT);
    }
}
