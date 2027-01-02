package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Asks where the cruise ships are, and how high the waves are around the one that is looked at. Nothing is asked while ships are
 * switched off or the map can't be seen.
 *
 * Positions come from Open Waters, which gathers what volunteers' receivers hear; no key, free for uses like this one,
 * at most 120 questions a minute from one connection. Ten ships fit in one question, so a round of all takes about a dozen, a
 * few seconds apart. The one on the card is asked for every 3 minutes, and those that are watched every 2 while they are in or near a
 * port, all in one question, so that their leaving is known soon. Many ships also send weather reports, which NOAA gathers (Sightings): one question every half hour for the whole
 * fleet. Waves are from Open-Meteo, and the wind in a port where a ship arrives soon. Main thread, but for the asking.
 */
final class Ships {
    static final String SOURCE = "https://ais.openwaters.io/v1/vessels", WAVES = "https://marine-api.open-meteo.com/v1/marine", WIND = "https://api.open-meteo.com/v1/forecast";
    static final long MINUTE = 60000, ROUND = 15 * MINUTE, NEAR = 3 * MINUTE, SHOWN = 5 * MINUTE, PIER = 2 * MINUTE, GAP = 4000 /* Between two parts of the weather question. */, SILENT = 12 * Ship.HOUR, KEEP = 10 * MINUTE, FIRST = 25000, WAVE = 60 * MINUTE, WEATHER = 30 * MINUTE;
    private static final int MANY = 10, PASTS = 6;  // Ships in one question; ships whose voyage is kept in memory.

    interface Source { byte[] get(String url) throws IOException; }
    interface Chart { Sea get(); }

    Source source = Net::small;
    File folder;
    int version;                 // Goes up with every answer.
    boolean refused;
    long answeredAt;             // Clock milliseconds of the last answer.
    private final Prefs prefs;
    private final Executor worker;
    final Chart sea;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean asking, read, fresh;    // fresh: something was heard since the ships were kept.
    private int next, fleet = -1, failed = -1;
    private long roundAt, nearAt, pierAt, keptAt, waveRest, windRest, weatherAt, weatherRest;
    private long shownAt;
    private int part;             // How many call signs of the fleet the weather reports have been asked for.
    private boolean round;       // Every ship was asked for once, so that their call signs are known.
    private String nearFor = "";
    List<Ship> waiting = Collections.emptyList();  // Those that would be on the map, but for that their first report or way since the start is missing: they come first.
    List<Ship> shown = Collections.emptyList();  // Those on the map, asked for every five minutes.
    List<Ship> busy = Collections.emptyList();  // Those that just leave or come in where the map is: asked for with the watched ones, as far as they fit in that question.

    Ships(Prefs prefs, Executor worker, Chart sea) { this.prefs = prefs; this.worker = worker; this.sea = sea; }

    private final Pace pace = new Pace();
    private static volatile long keepOut;  // Clock milliseconds: until then the service doesn't want to hear from here, the search neither.

    private long startedAt;
    boolean opened, placed;  // The kept ships are taken up; and Harbor has placed them, so that it is known which come first.
    private boolean opening = true;  // The first round since the start.

    /** Whether it isn't shown yet: what was kept over a restart is old, and without its way it isn't known how far it has come since it was heard. It would be seen sliding to where it really is. But nobody waits for longer than FIRST. */
    boolean waits(Ship s, long now) { return !late() && (!s.answered || s.needsWay(now, false)); }

    boolean late() { return startedAt > 0 && SystemClock.elapsedRealtime() - startedAt >= FIRST; }

    private Ship looked;

    /** Called about once a second. looked: the ship that is followed, or null. */
    void tick(long now, Ship looked) {
        this.looked = looked;
        if (!prefs.ships || !prefs.hasHome || asking || now < Launches.NO_TIME || Ship.fleet == 0) return;  // The watched ships are there before the livery file's: what was kept waits for those.
        if (startedAt == 0) startedAt = SystemClock.elapsedRealtime();
        if (!read) { read = true; asking = true; worker.execute(this::open); return; }
        if (!placed) return;
        long real = SystemClock.elapsedRealtime();
        if (fleet != Ship.version) { fleet = Ship.version; next = 0; roundAt = 0; }
        if (looked != null && looked.needsWay(now, true)) { work(looked); return; }
        boolean may = pace.may(real, false), soon = pace.may(real, true);
        if (soon) {
            if (may && real >= pierAt) {
                pierAt = real + PIER;
                List<Ship> some = new ArrayList<>();
                int ids = 0;
                for (Ship s : Ship.all) if ((s == looked || prefs.sails(s)) && now - s.at > MINUTE && s.calls(now) && ids + s.ids.length <= MANY) { some.add(s); ids += s.ids.length; }
                for (Ship s : busy) if (now - s.at > MINUTE && !some.contains(s) && ids + s.ids.length <= MANY) { some.add(s); ids += s.ids.length; }
                if (some.contains(looked)) { nearFor = looked.id(); nearAt = real + NEAR; }
                if (!some.isEmpty()) { ask(some, -1); return; }
            }
            if (looked != null && (!looked.id().equals(nearFor) || may && real >= nearAt)) {
                nearFor = looked.id();
                nearAt = real + NEAR;
                if (now - looked.at > MINUTE) { List<Ship> one = new ArrayList<>(); one.add(looked); ask(one, -1); return; }
            }
            if (!waiting.isEmpty()) {
                List<Ship> some = new ArrayList<>();
                int ids = 0;
                for (Ship s : waiting) if (!s.answered && ids + s.ids.length <= MANY) { some.add(s); ids += s.ids.length; }
                if (!some.isEmpty()) { ask(some, -1); return; }
            }
            if (may && real >= shownAt) {
                List<Ship> some = new ArrayList<>();
                int ids = 0;
                for (Ship s : shown) if (s.askedAt > 0 && real - s.askedAt >= SHOWN && now - s.heard < SILENT && ids + s.ids.length <= MANY) { some.add(s); ids += s.ids.length; }
                if (!some.isEmpty()) { ask(some, -1); return; }
                shownAt = real + MINUTE / 2;
            }
            if ((may || !round) && next < Ship.all.size() && real >= roundAt) {  // When nothing is known yet, somebody waits for all of them.
                List<Ship> some = new ArrayList<>();
                int ids = 0, first = next;
                for (; next < Ship.all.size(); next++) {
                    Ship s = Ship.all.get(next);
                    if (opening && s.answered) continue;  // It was on the map and came first.
                    if (s.askedAt > 0 && real - s.askedAt < SHOWN) continue;  // So do those that are on the map now.
                    if (ids + s.ids.length > MANY) break;
                    some.add(s); ids += s.ids.length;
                }
                if (next >= Ship.all.size()) { next = 0; roundAt = real + ROUND; round = true; opening = false; }
                if (!some.isEmpty()) { ask(some, first); return; }
            }
        }
        if (next(now)) return;
        if (round && (next == 0 || late()) && real >= weatherAt && weather(now)) return;
        int board = Boards.due(now, real);
        if (board >= 0) { board(board, now); return; }
        if (round && Plans.quiet && Plans.ready(now, real)) { Plans.Page g = Plans.due(wanted(looked, now), now, real); if (g != null) { plan(g, now); return; } }
        if (looked != null && real >= waveRest && now - looked.waveAt > WAVE) {
            Ship.Place p = looked.place(now);
            if (p.how == Ship.SAILING || p.how == Ship.STILL) { waves(looked, p, now); return; }
        }
        if (looked != null && real >= windRest) {  // One at anchor swings with it.
            Ship.Place p = looked.place(now);
            if (p.in != null && now - p.in.windAt > 3 * Ship.HOUR) for (Ship.Berth b : p.in.berths) if (b.anchor) { wind(p.in, now); return; }
        }
        if (looked != null && past(looked, now, real)) return;
        if (fresh && (next == 0 || keptAt > 0) && (keptAt == 0 || real - keptAt > KEEP)) { fresh = false; keptAt = real; keep(); }
        for (Ship s : Ship.all) if (s.needsWay(now, false)) { work(s); return; }
        if (real >= windRest && now / 1000 % 10 == 0) for (Ship s : Ship.all) { Ship.Port p = s.wind(now); if (p != null) { wind(p, now); return; } }
    }

    /** Works out the way of the next one that isn't shown before it is known, one right after the other. */
    private boolean next(long now) {
        if (!asking && !late()) for (Ship s : waiting) if (s.answered && s.needsWay(now, false)) { work(s); return true; }
        return false;
    }

    private long pastRest, pastWait;

    /** Where the ship that is looked at has been. True when there is something to do for it. */
    private boolean past(final Ship s, final long now, final long real) {
        final Voyage v = s.past;
        final long id = s.sends;
        if (v == null) {
            asking = true;
            worker.execute(() -> {
                final Voyage had = Voyage.open(folder, s.ids[0], now);
                main.post(() -> {
                    asking = false;
                    s.past = had;
                    had.usedAt = real;
                    Ship.Radio r = s.radio();
                    if (r != null) had.hear(r.at, r.lat, r.lon);
                    int n = 0;
                    for (Ship o : Ship.all) if (o.past != null) n++;
                    if (n <= PASTS) return;
                    Ship old = null;
                    for (Ship o : Ship.all) if (o.past != null && o != s && (old == null || o.past.usedAt < old.past.usedAt)) old = o;
                    if (old != null) old.past = null;
                });
            });
            return true;
        }
        v.usedAt = real;
        if (v.asks(now) && real >= pastRest && !pace.rests(real)) {
            asking = true;
            final long since = v.since(now);
            final String call = s.call;
            worker.execute(() -> {
                List<Voyage.Fix> radio = null;
                List<Sightings.Fix> weather = null;
                long wait = 0;
                try { radio = Voyage.read(new String(source.get(Voyage.radio(id, since)), "UTF-8"), now); }
                catch (Net.HttpError e) { wait = e.waitMs; if (e.code == 404) radio = new ArrayList<>(); else Log.i("FlightFrame", "voyage: " + e); }
                catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "voyage: " + e); }
                boolean needed = !call.isEmpty() && (radio == null || Voyage.gaps(radio, since, now));
                if (needed) try { weather = Sightings.read(new String(source.get(Voyage.weather(call, since)), "UTF-8"), now).get(call); if (weather == null) weather = new ArrayList<>(); }
                catch (Net.HttpError e) { if (e.code == 404) weather = new ArrayList<>(); else Log.i("FlightFrame", "voyage: " + e); }
                catch (IOException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "voyage: " + e); }
                final List<Voyage.Fix> a = radio;
                final List<Sightings.Fix> b = weather;
                final long stay = Math.min(Pace.DAY, wait);
                final boolean done = radio != null && (weather != null || !needed);
                main.post(() -> {
                    asking = false;
                    if (a != null || b != null) v.took(a, b, since, now);
                    if (done) { v.asked = now; v.due = false; pastWait = 0; }
                    else { pastWait = Math.min(WAVE, Math.max(5 * MINUTE, pastWait * 2)); pastRest = SystemClock.elapsedRealtime() + Math.max(stay, pastWait); }
                });
            });
            return true;
        }
        if (!v.changed || v.line != null && real - v.builtAt < MINUTE) return false;
        asking = true;
        v.changed = false;
        v.builtAt = real;
        final List<Voyage.Fix> heard = new ArrayList<>(v.heard);
        final List<Sightings.Fix> seen = new ArrayList<>(v.seen);
        final long asked = v.asked;
        worker.execute(() -> {
            Voyage.Line l = null;
            try { l = Voyage.build(heard, seen, s.line, sea.get(), v.ways); } catch (RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "voyage of " + s.name, e); }
            if (folder != null && asked > 0 && asked != v.keptAt) { v.keptAt = asked; Voyage.keep(folder, s.ids[0], asked, heard, seen); }
            final Voyage.Line done = l;
            main.post(() -> {
                asking = false;
                if (done == null) return;
                v.line = done;
                if (!done.stops.isEmpty()) { Voyage.Stop last = done.stops.get(done.stops.size() - 1); s.left(last.port, last.until); }
                for (Voyage.Stop o : done.stops) Been.saw(s, o.port, o.from, o.until);
                version++;
            });
        });
        return true;
    }

    /** Nothing else has to hear of it unless somebody waits for this ship: one way after the other is worked out for minutes, and each would have every ship placed and every card painted again. The others are placed by it within 10 seconds anyway. */
    private void work(final Ship s) {
        asking = true;
        final Ship.Leg ends = s.ends();
        final long at = s.at;
        worker.execute(() -> {
            Sea.Way w = null;
            try { Sea x = sea.get(); if (x != null) w = s.work(x, ends); } catch (RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "way of " + s.name, e); }
            final Sea.Way done = w;
            main.post(() -> { asking = false; s.took(done, at); s.found |= opening; if (s == looked || waiting.contains(s)) version++; if (!pace.may(SystemClock.elapsedRealtime(), true)) next(System.currentTimeMillis()); });
        });
    }

    /** first: where these stand in the round, or -1 when they aren't part of it. Those that get no answer are asked for once more. */
    private void ask(final List<Ship> some, final int first) {
        asking = true;
        final int of = fleet;
        final StringBuilder ids = new StringBuilder();
        final long[] before = new long[some.size()];
        for (int i = 0; i < before.length; i++) { before[i] = some.get(i).askedAt; some.get(i).askedAt = SystemClock.elapsedRealtime(); }
        for (Ship s : some) for (long id : s.ids) ids.append(ids.length() > 0 ? "," : "").append(id);
        worker.execute(() -> {
            JSONArray got = null;
            long wait = 0;
            try {
                got = new JSONObject(new String(source.get(SOURCE + "?mmsi=" + ids), "UTF-8")).getJSONArray("features");
            } catch (Net.HttpError e) { wait = e.waitMs; Log.i("FlightFrame", "ships: " + e); } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "ships: " + e); }
            final JSONArray all = got;
            final long stay = wait;
            main.post(() -> {
                asking = false;
                long real = SystemClock.elapsedRealtime();
                pace.asked(real);
                refused = all == null;
                if (all == null && first >= 0 && of == Ship.version) {
                    if (failed != first) { failed = next = first; roundAt = 0; } else failed = -1;
                }
                if (all == null) {
                    for (int i = 0; i < before.length; i++) some.get(i).askedAt = before[i];
                    long ms = pace.refused(real, stay, Math.random());
                    if (stay > 0) keepOut(System.currentTimeMillis() + ms);
                    return;
                }
                pace.answered();
                failed = -1;
                answeredAt = System.currentTimeMillis();
                for (int i = 0; i < all.length(); i++) take(all.optJSONObject(i));
                for (Ship s : some) if (!s.answered) s.answered = s.found = true;
                version++;
                fresh = true;
            });
        });
    }

    /** The service said how long to stay away. That also counts after the app starts again. */
    private void keepOut(final long until) {
        keepOut = until;
        if (folder != null) worker.execute(() -> {
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(new File(folder, "ships-rest.txt"))) { out.write(Long.toString(until).getBytes("UTF-8")); } catch (IOException e) { Log.i("FlightFrame", "ships' rest: " + e); }
        });
    }

    /** Asks for the weather reports of the fleet. False when no call sign is known. */
    private boolean weather(final long now) {
        List<String> all = new ArrayList<>();
        for (Ship s : Ship.all) if (!s.call.isEmpty() && !all.contains(s.call)) all.add(s.call);
        if (part >= all.size()) part = 0;
        if (all.isEmpty()) return false;
        final int to = Math.min(all.size(), part + Sightings.MANY);
        final boolean done = to == all.size();
        final String url = Sightings.question(all.subList(part, to));
        asking = true;
        worker.execute(() -> {
            java.util.Map<String, List<Sightings.Fix>> got = null;
            try {
                got = Sightings.read(new String(source.get(url), "UTF-8"), now);
            } catch (Net.HttpError e) {
                if (e.code == 404) got = new java.util.HashMap<>(); else Log.i("FlightFrame", "ships' weather: " + e);  // That is how it says that there is none.
            } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "ships' weather: " + e); }
            final java.util.Map<String, List<Sightings.Fix>> fixes = got;
            main.post(() -> {
                asking = false;
                long real = SystemClock.elapsedRealtime();
                if (fixes == null) { weatherRest = Math.min(4 * WEATHER, Math.max(5 * MINUTE, weatherRest * 2)); weatherAt = real + weatherRest; return; }
                weatherRest = 0;
                part = done ? 0 : to;
                weatherAt = real + (done ? WEATHER : GAP);
                for (Ship s : Ship.all) { List<Sightings.Fix> f = fixes.get(s.call); if (f != null) s.sighted(f); }
                version++;
            });
        });
        return true;
    }

    /** Reads the pilots' board of a port: who lies there, and when they leave. */
    private void board(final int which, final long now) {
        asking = true;
        worker.execute(() -> {
            Boards.Answer a = null;
            try { a = Boards.read(which, new String(source.get(Boards.SOURCES[which]), "UTF-8"), now); if (a == null) Log.i("FlightFrame", "pilots' board " + which + " can't be read"); }
            catch (IOException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "pilots' board " + which + ": " + e); }
            final Boards.Answer got = a;
            main.post(() -> {
                asking = false;
                Boards.took(which, got, now, SystemClock.elapsedRealtime());
                if (got == null) return;
                for (Ship s : Ship.all) s.boarded();
                version++;
                fresh = true;
            });
        });
    }

    /** All ships, those first whose plan is worth most: watched or on the map; the big lines', the ones without a page at Cruise Port Live first and those that nobody hears. The small lines' come last. */
    private List<Ship> wanted(Ship looked, long now) {
        List<List<Ship>> by = new ArrayList<>();
        for (int i = 0; i < 6; i++) by.add(new ArrayList<Ship>());
        for (Ship s : Ship.all) if (!s.guest())
            by.get(s == looked || prefs.sails(s) || shown.contains(s) ? 0 : !BIG.contains(s.line) ? 5 : (Plans.listed(s) ? 3 : 1) + (now - s.heard > Calls.DAY ? 0 : 1)).add(s);
        List<Ship> out = new ArrayList<>();
        for (List<Ship> l : by) out.addAll(l);
        return out;
    }

    private static final List<String> BIG = java.util.Arrays.asList("Carnival", "Royal Caribbean", "Norwegian", "MSC", "Princess", "Celebrity", "Disney", "Holland America", "Costa", "AIDA", "TUI Cruises", "P&O Cruises", "Cunard", "Virgin", "Margaritaville");

    private boolean planned;

    /** Reads what a web site has of the coming weeks, for a port or a ship. */
    private void plan(final Plans.Page g, final long now) {
        asking = true;
        worker.execute(() -> {
            List<Plans.Stop> l = null;
            boolean none = false, no = false;
            try { l = Plans.read(g, new String(source.get(g.url), "UTF-8")); Log.i("FlightFrame", l == null ? "plan can't be read: " + g.url : "plan 200, " + l.size() + " calls: " + g.url); }
            catch (Net.HttpError e) { none = e.code == 404 || e.code == 410; no = e.code == 307 || e.code == 401 || e.code == 403 || e.code == 429 || e.code == 451 || e.code == 503; Log.i("FlightFrame", "plan " + e.code + ": " + g.url); }
            catch (IOException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "plan: " + e); }
            final List<Plans.Stop> got = l;
            final boolean gone = none, refused = no;
            main.post(() -> {
                asking = false;
                Plans.took(g, got, gone, now, SystemClock.elapsedRealtime());
                if (refused) Plans.refused(g.source, now);
                Log.i("FlightFrame", "plan: " + Plans.NAMES[g.source] + " rests for " + Plans.pause(g.source, now, SystemClock.elapsedRealtime()) + " s");
                planned = true;
                if (got == null) return;
                version++;
                fresh = true;
            });
        });
    }

    /** One ship of an answer. Anything odd about it leaves it out. */
    static Ship take(JSONObject f) {
        try {
            JSONObject p = f.getJSONObject("properties");
            JSONArray at = f.getJSONObject("geometry").getJSONArray("coordinates");
            Ship s = Ship.of(p.getLong("mmsi"));
            double lon = at.getDouble(0), lat = at.getDouble(1);
            if (s != null) s.sends = p.getLong("mmsi");
            if (s == null || !(Math.abs(lat) < 85) || !(Math.abs(lon) <= 180)) return null;
            long when = LaunchReader.when(p.getString("position_at"));
            if (when <= 0 || when > System.currentTimeMillis() + 10 * MINUTE) return null;
            String call = p.isNull("callsign") ? "" : Sightings.clean(p.optString("callsign"));
            if (!call.isEmpty()) s.call = call;
            double course = p.optDouble("cog", -1), heading = p.optDouble("heading", -1), speed = p.optDouble("sog", 0);
            double bow = p.optDouble("to_bow", 0), stern = p.optDouble("to_stern", 0);
            if (heading >= 0 && heading < 360 && bow > 0 && stern > 0 && bow + stern < 420) {  // What it reports is where its antenna is, often 100 m from the middle.
                double km = (bow - stern) / 2000, a = Math.toRadians(heading);
                lat += km * Math.cos(a) / 111.2;
                lon += km * Math.sin(a) / 111.2 / Math.max(0.1, Math.cos(Math.toRadians(lat)));
            }
            long due = Ship.due(p.optString("eta"), when);
            if (p.optString("msg_type").equals("ShipStaticData")) when = Ship.really(when, lat, lon, speed, course, p.isNull("destination") ? "" : p.optString("destination").trim(), due);
            s.report(lat, lon, speed >= 0 && speed < 60 ? (float) speed : 0, course >= 0 && course < 360 ? (float) course : -1, heading >= 0 && heading < 360 ? (float) heading : -1,
                    p.optInt("nav_status", 15), p.isNull("destination") ? "" : p.optString("destination").trim(), due, when, null);
            return s;
        } catch (JSONException | RuntimeException e) {
            return null;
        }
    }

    private void waves(final Ship s, final Ship.Place p, final long now) {
        asking = true;
        final String url = WAVES + String.format(java.util.Locale.US, "?latitude=%.2f&longitude=%.2f&current=wave_height,wave_period", p.lat, p.lon);
        worker.execute(() -> {
            double high = -1, every = 0;
            boolean ok = false;
            try {
                JSONObject c = new JSONObject(new String(source.get(url), "UTF-8")).getJSONObject("current");
                high = c.isNull("wave_height") ? -1 : c.getDouble("wave_height");  // Close to land there is none.
                every = c.isNull("wave_period") ? 0 : c.getDouble("wave_period");
                ok = true;
            } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "waves: " + e); }
            final float wave = (float) (high >= 0 && high < 30 ? high : -1), period = (float) every;
            final boolean done = ok;
            main.post(() -> {
                asking = false;
                if (!done) { waveRest = SystemClock.elapsedRealtime() + 5 * MINUTE; return; }
                s.wave = wave; s.period = period; s.waveAt = now;
                version++;
            });
        });
    }

    /** Which way round a ship ties up depends on it. */
    private void wind(final Ship.Port p, final long now) {
        asking = true;
        final String url = WIND + String.format(java.util.Locale.US, "?latitude=%.2f&longitude=%.2f&current=wind_speed_10m,wind_direction_10m&wind_speed_unit=kn", p.lat, p.lon);
        worker.execute(() -> {
            double strong = 0, from = -1;
            boolean ok = false;
            try {
                JSONObject c = new JSONObject(new String(source.get(url), "UTF-8")).getJSONObject("current");
                strong = c.getDouble("wind_speed_10m"); from = c.getDouble("wind_direction_10m");
                ok = from >= 0 && from <= 360;
            } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "wind: " + e); }
            final float knots = (float) strong, degrees = (float) from;
            final boolean done = ok;
            main.post(() -> {
                asking = false;
                if (!done) { windRest = SystemClock.elapsedRealtime() + 15 * MINUTE; return; }
                p.wind = knots; p.windFrom = degrees; p.windAt = now;
                for (Ship s : Ship.all) s.blows(p, now);
                version++;
            });
        });
    }

    // ------------------------------------------------------------ over a restart

    private void keep() {
        if (folder == null) return;
        JSONArray all = new JSONArray();
        try {
            for (Ship s : Ship.all) {
                Ship.Radio r = s.radio();  // Weather reports are asked for again.
                if (r != null) all.put(new JSONArray().put(s.ids[0]).put(r.lat).put(r.lon).put((double) r.speed).put((double) r.course).put((double) r.heading).put(r.status).put(r.said).put(r.due).put(r.at)
                        .put(s.from == null ? "" : s.from.code).put(s.leftAt).put(s.call));
            }
        } catch (JSONException e) { return; }
        final String text = all.toString();
        final Object[] been = Been.keep();
        final String boards = Boards.text();
        final Object[] plans = planned ? Plans.keep() : null;
        planned = false;
        worker.execute(() -> {
            File f = new File(folder, "ships.new");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) { out.write(text.getBytes("UTF-8")); } catch (IOException e) { Log.i("FlightFrame", "ships: " + e); return; }
            if (!f.renameTo(new File(folder, "ships.json"))) Log.i("FlightFrame", "ships not kept");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) { out.write(Been.text(been).getBytes("UTF-8")); } catch (IOException e) { Log.i("FlightFrame", "stops: " + e); return; }
            if (!f.renameTo(new File(folder, "stops.txt"))) Log.i("FlightFrame", "stops not kept");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) { out.write(boards.getBytes("UTF-8")); } catch (IOException e) { Log.i("FlightFrame", "boards: " + e); return; }
            if (!f.renameTo(new File(folder, "boards.txt"))) Log.i("FlightFrame", "boards not kept");
            if (plans == null) return;
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) { out.write(Plans.text(plans).getBytes("UTF-8")); } catch (IOException e) { Log.i("FlightFrame", "plans: " + e); return; }
            if (!f.renameTo(new File(folder, "plans.txt"))) Log.i("FlightFrame", "plans not kept");
        });
    }

    /** What was kept in that file, or "". */
    private String kept(String name) {
        File f = folder == null ? null : new File(folder, name);
        if (f == null || !f.exists() || f.length() > 600000) return "";
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int n = 0;
            for (int k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k;
            return new String(b, 0, n, "UTF-8");
        } catch (IOException e) { Log.i("FlightFrame", name + ": " + e); return ""; }
    }

    private void open() {
        JSONArray had = null;
        final String stops = kept("stops.txt"), boards = kept("boards.txt");
        final Object[] plans = Plans.parse(kept("plans.txt"));
        String text = kept("ships.json");
        if (!text.isEmpty()) try { had = new JSONArray(text); } catch (JSONException e) { Log.i("FlightFrame", "ships: " + e); }
        final JSONArray all = had;
        final String rests = kept("ships-rest.txt");
        main.post(() -> {
            if (rests.matches("[0-9]{1,15}")) { keepOut = Long.parseLong(rests); pace.rest(SystemClock.elapsedRealtime(), keepOut - System.currentTimeMillis()); }
            Been.open(stops);
            if (!boards.isEmpty()) Boards.open(boards);
            Plans.open(plans);
            open(all, 0);
        });
    }

    /** Takes up the kept ships, some at a time, so that the planes aren't held up. */
    private void open(final JSONArray all, final int from) {
        int to = all == null ? 0 : Math.min(all.length(), from + 7);
        for (int i = from; i < to; i++) try {
            JSONArray a = all.getJSONArray(i);
            Ship s = Ship.of(a.getLong(0));
            if (s == null || s.answered) continue;
            s.call = Sightings.clean(a.optString(12));
            round |= !s.call.isEmpty();
            s.left(Ship.port(a.getString(10)), a.optLong(11));
            s.report(a.getDouble(1), a.getDouble(2), (float) a.getDouble(3), (float) a.getDouble(4), (float) a.getDouble(5), a.getInt(6), a.getString(7), a.getLong(8), a.getLong(9), null);
        } catch (JSONException e) { to = all.length(); }
        if (all != null && to < all.length()) { final int next = to; main.postDelayed(() -> open(all, next), 30); return; }
        for (Ship s : Ship.all) s.boarded();
        asking = false;
        opened = true;
        version++;
    }

    // ------------------------------------------------------------ other ships

    /** Passenger ships with this name, wherever they are: {number, name, length}. Waits for the answer. */
    static List<String[]> search(Source source, String name) throws IOException, JSONException {
        List<String[]> out = new ArrayList<>();
        long rests = keepOut - System.currentTimeMillis();
        if (rests > 0 && rests <= Pace.DAY + Pace.APART) throw new IOException("ships rest");
        JSONArray all = new JSONObject(new String(source.get(SOURCE + "?q=" + java.net.URLEncoder.encode(name, "UTF-8")), "UTF-8")).getJSONArray("features");
        for (int i = 0; i < all.length() && out.size() < 8; i++) {
            JSONObject p = all.getJSONObject(i).getJSONObject("properties");
            int type = p.optInt("type", 0);
            String called = p.optString("name", "").trim();
            if (type < 60 || type > 69 || called.isEmpty() || p.isNull("mmsi")) continue;
            out.add(new String[] {p.getLong("mmsi") + "", nice(called), p.isNull("length") ? "" : p.optInt("length") + ""});
        }
        return out;
    }

    /** "QUEEN MARY 2" is Queen Mary 2. */
    static String nice(String s) {
        StringBuilder b = new StringBuilder();
        for (String w : s.toLowerCase(java.util.Locale.US).split("\\s+")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(b.length() > 0 && w.matches("of|the|and|de|da|di") ? w : w.matches("msc|mv|m/v|ii|iii") ? w.toUpperCase(java.util.Locale.US) : w.substring(0, 1).toUpperCase(java.util.Locale.US) + w.substring(1));
        }
        return b.toString();
    }
}
