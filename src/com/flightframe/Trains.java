package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.JsonReader;
import android.util.JsonToken;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Asks where the trains are. Nothing is asked or kept while they are switched off or the map can't be seen.
 *
 * Positions and times come from Amtraker (amtraker.com), which has Amtrak, VIA Rail and Brightline: no key, ODC-By, with its name shown on
 * the map. All trains come in one answer, 120 KB on the way and ten times that unpacked, so it is read piece by piece and never held
 * whole. It is asked for every 4 minutes while a train can be seen, else every 15; the one that is followed once a minute, 1 KB.
 * Another source only has to be a Source. Main thread, but for the asking.
 */
final class Trains {
    static final String AMTRAKER = "https://api.amtraker.com/v3/trains";
    static final long MINUTE = 60000, SEEN = 4 * MINUTE, UNSEEN = 15 * MINUTE, NEAR = MINUTE, GAP = 15000;
    private static final int MANY = 1000, STOPS = 150, AHEAD = 4, MOST = 8 * 1024 * 1024;

    interface Source {
        /** All trains, or only those with this number when it isn't null. Any thread. */
        List<Train> ask(String number) throws IOException;
    }

    Source source = Trains::amtraker;
    List<Train> all = Collections.emptyList();
    int version;                 // Goes up with every answer.
    long answeredAt;             // Running time of the last answer about all.
    boolean seen;                // Whether any is on the screen.
    boolean awaited;             // Whether somebody watches a station.
    private final Executor worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean asking;
    private int turn;
    private long pause = NEAR;
    private int round;           // Answers to questions from before they were switched off don't count.
    private long askAt, nearAt, rest, restUntil, lastAt;

    Trains(Executor worker) { this.worker = worker; }

    /** They were switched off. */
    void clear() { all = Collections.emptyList(); round++; asking = false; answeredAt = askAt = nearAt = rest = restUntil = 0; version++; }

    /** Called about once a second. looked: the one that is followed, or null. watched: the numbers on the list, like "T2162". */
    void tick(final Rails rails, Train looked, List<String> watched) {
        long real = SystemClock.elapsedRealtime();
        if (asking || real < restUntil || lastAt > 0 && real - lastAt < GAP) return;
        final boolean whole = answeredAt == 0 || real >= askAt || (seen || awaited) && real - answeredAt >= SEEN;
        if (!whole && (looked == null && (watched.isEmpty() || seen) || real < nearAt && (looked == null || looked.all != null))) return;  // The watched ones one after the other: one that starts again is to have the map soon.
        final String number = whole ? null : (looked != null ? looked.key() : watched.get(turn++ % watched.size())).substring(1);
        pause = looked != null ? NEAR : 2 * NEAR;
        final int of = round;
        asking = true;
        lastAt = real;
        worker.execute(() -> {
            List<Train> got = null;
            long began = SystemClock.elapsedRealtime();
            try {
                got = source.ask(number);
                long now = System.currentTimeMillis();
                for (java.util.Iterator<Train> i = got.iterator(); i.hasNext(); ) if (!link(rails, i.next(), now)) i.remove();
                if (number == null) Log.i("FlightFrame", got.size() + " trains in " + (SystemClock.elapsedRealtime() - began) + " ms");
            } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.i("FlightFrame", "trains: " + e); }
            final List<Train> found = got;
            main.post(() -> { if (of == round) answered(found, number); });
        });
    }

    private static boolean link(Rails r, Train t, long now) {
        t.look = r.look(t.provider, t.route, t.number);
        t.a = t.last == null ? null : r.byCode.get(t.last.code);
        t.b = t.due() == null ? null : r.byCode.get(t.due().code);
        if (t.b != null && away(t, t.b) < Train.AT && t.due().comes > t.at) t.due().comes = t.at;  // It is there, and some railroads go on expecting it.
        if (t.last != null && t.last.here && !t.waiting && !t.done && t.a != null && away(t, t.a) > 3) {  // It is still on its way there, whatever was said.
            t.last.here = false;
            t.next.add(0, t.last);
            t.last = t.passed; t.b = t.a; t.passed = null;
            t.a = t.last == null ? null : r.byCode.get(t.last.code);
        }
        else if (!t.waiting && !t.done && t.speed >= 0 && t.speed < 4 && (t.last == null || !t.last.here)) {  // It stands at a station, though nobody said that it came or is still there. The map and the station's card both go by this.
            if (t.a != null && away(t, t.a) < Train.AT) { t.last.here = true; t.last.left = false; }
            else if (t.b != null && t.next.size() > 1 && away(t, t.b) < Train.AT) {
                t.passed = t.last;
                t.last = t.next.remove(0);
                t.last.here = true;
                t.a = t.b; t.b = r.byCode.get(t.due().code);
            }
        }
        t.before = t.passed == null ? null : r.byCode.get(t.passed.code);
        if (t.done && (t.a == null || away(t, t.a) > 3)) return false;  // It ended somewhere else.
        if (t.done) { t.x = t.a.x; t.y = t.a.y; }
        return !t.done && !t.waiting || t.shown(now) || t.waiting && t.last.departs() > now && t.last.departs() < now + 12 * 60 * MINUTE;
    }

    /** Which of these two to go on with, the new one having taken over what is known of the old one. */
    static Train after(Train old, Train t, long now) {
        if (old.at >= t.at && old.done == t.done && old.waiting == t.waiting) { if (old.all == null) old.all = t.all; return old; }  // Nothing new.
        // Brightline often gives the last place once more, with a new time, for a train at 100 mph. Only when it goes on is it a stop.
        if (t.speed < 0 && t.rx == old.rx && t.ry == old.ry && old.still == 0 && old.stale < 2 && !t.done && !t.waiting && old.waiting == t.waiting
                && (t.a == null || away(t, t.a) > Train.AT) && (t.b == null || away(t, t.b) > Train.AT)) { old.stale++; return old; }
        double moved = Math.hypot(t.rx - old.rx, t.ry - old.ry) * Rails.kmPerWorld(t.ry);
        if (moved > 8 + 330 * Math.max(0, t.at - old.at) / 3600000.0 && old.jumps < 2) { old.jumps++; return old; }  // Nothing on rails is that fast: only believed when it is said again and again.
        t.since(old);
        t.follows(old, now);
        return t;
    }

    private static double away(Train t, Rails.Station s) { return Geo.km(s.lat, s.lon, Geo.lat(t.y), Geo.lon(t.x)); }

    private void answered(List<Train> found, String number) {
        asking = false;
        long real = SystemClock.elapsedRealtime(), now = System.currentTimeMillis();
        if (found == null || number == null && found.isEmpty()) {  // It doesn't work: left alone for longer each time, up to half an hour.
            rest = Math.min(30 * MINUTE, Math.max(MINUTE, rest * 2));
            restUntil = real + rest;
            return;
        }
        rest = 0;
        nearAt = real + pause;
        java.util.Map<String, Train> had = new java.util.HashMap<>();
        for (Train t : all) had.put(t.id, t);
        List<Train> out = new ArrayList<>();
        for (Train t : found) {
            Train old = had.get(t.id);
            if (old != null) t = after(old, t, now);
            out.add(t);
        }
        if (number != null) {  // All others stay as they are.
            java.util.Set<String> new1 = new java.util.HashSet<>();
            for (Train t : out) new1.add(t.id);
            for (Train t : all) if (!new1.contains(t.id) && !t.key().equals("T" + number)) out.add(t);
        } else { answeredAt = real; askAt = real + UNSEEN; }
        all = out;
        version++;
    }

    // ------------------------------------------------------------ Amtraker

    static List<Train> amtraker(String number) throws IOException {
        return Net.read(AMTRAKER + (number == null ? "" : "/" + number), MOST, in -> read(in, number != null));
    }

    /** {"20": [{...}, ...], ...}, or [] for a number that isn't under way. */
    static List<Train> read(InputStream in, boolean every) throws IOException {
        List<Train> out = new ArrayList<>();
        JsonReader r = new JsonReader(new InputStreamReader(in, "UTF-8"));
        if (r.peek() != JsonToken.BEGIN_OBJECT) return out;
        r.beginObject();
        while (r.hasNext()) {
            r.nextName();
            r.beginArray();
            while (r.hasNext()) { Train t = train(r, every); if (t != null && out.size() < MANY) out.add(t); }
            r.endArray();
        }
        r.endObject();
        return out;
    }

    private static String text(JsonReader r) throws IOException {
        JsonToken t = r.peek();
        if (t == JsonToken.STRING || t == JsonToken.NUMBER) return r.nextString();
        r.skipValue();
        return "";
    }

    private static double number(JsonReader r) throws IOException { try { return Double.parseDouble(text(r)); } catch (NumberFormatException e) { return Double.NaN; } }

    private static String brief(String s) { s = s.trim(); return s.length() > 60 ? s.substring(0, 60) : s; }

    private static Train train(JsonReader r, boolean every) throws IOException {
        Train t = new Train();
        double lat = Double.NaN, lon = Double.NaN, speed = Double.NaN;
        String state = "", due = "", heading = "";
        List<Train.Stop> stops = new ArrayList<>();
        r.beginObject();
        while (r.hasNext()) switch (r.nextName()) {
            case "trainID": t.id = "T" + brief(text(r)); break;
            case "trainNumRaw": t.number = brief(text(r)); break;
            case "routeName": t.route = brief(text(r)); break;
            case "provider": t.provider = brief(text(r)); break;
            case "lat": lat = number(r); break;
            case "lon": lon = number(r); break;
            case "velocity": speed = number(r); break;
            case "heading": heading = text(r); break;
            case "lastValTS": t.at = Train.time(text(r)); break;
            case "trainState": state = text(r); break;
            case "eventCode": due = text(r); break;
            case "origName": t.from = brief(text(r)); break;
            case "destName": t.to = brief(text(r)); break;
            case "statusMsg": t.said = brief(text(r)); break;
            case "stations":
                r.beginArray();
                while (r.hasNext()) { Train.Stop s = stop(r); if (s != null && stops.size() < STOPS) stops.add(s); }
                r.endArray();
                break;
            default: r.skipValue();
        }
        r.endObject();
        if (every) t.all = stops;
        if (t.id.length() < 2 || !(Math.abs(lat) < 85 && Math.abs(lon) <= 180) || lat == 0 && lon == 0 || t.at <= 0 || stops.size() < 2) return null;
        t.speed = t.provider.equals("Brightline") || Double.isNaN(speed) ? -1 : (float) Math.max(0, Math.min(330, speed * 1.609344));  // Brightline's is always 0.
        t.x = t.rx = Geo.x(lon); t.y = t.ry = Geo.y(lat);
        t.still = t.speed >= 0 && t.speed < 4 ? t.at : 0;
        t.heading = Math.max(0, java.util.Arrays.asList("N", "NE", "E", "SE", "S", "SW", "W", "NW").indexOf(heading)) * 45;
        t.waiting = state.equals("Predeparture");
        int next = -1;
        if (t.waiting) next = 0;
        for (int i = 0; i < stops.size() && next < 0; i++) if (!stops.get(i).left && stops.get(i).code.equals(due)) next = i;
        for (int i = 0; i < stops.size() && next < 0; i++) if (!stops.get(i).left) next = i;
        int end = stops.size() - 1;
        if (state.equals("Completed") || next < 0 || next == end && stops.get(end).here) {  // It has arrived.
            t.done = true;
            t.last = stops.get(end);
            t.last.here = true;
            return t;
        }
        if (next == 0) t.waiting = true;
        if (stops.get(next).here || t.waiting) {  // There now: the way goes on from it.
            t.last = stops.get(next++);
            t.last.here = true;
        } else if (next > 0) { t.last = stops.get(next - 1); t.last.left = true; }
        if (next > 1) t.passed = stops.get(next - 2);
        for (int i = next; i < stops.size(); i++) if (i < next + AHEAD || i == stops.size() - 1) t.next.add(stops.get(i));
        return t;
    }

    private static Train.Stop stop(JsonReader r) throws IOException {
        Train.Stop s = new Train.Stop();
        boolean bus = false;
        r.beginObject();
        while (r.hasNext()) switch (r.nextName()) {
            case "name": s.name = brief(text(r)); break;
            case "code": s.code = brief(text(r)); break;
            case "platform": s.platform = brief(text(r)); break;
            case "tz": s.zone = brief(text(r)).intern(); break;
            case "schArr": s.planned = Train.time(text(r)); break;
            case "schDep": s.leaves = Train.time(text(r)); break;
            case "arr": s.comes = Train.time(text(r)); break;
            case "dep": s.goes = Train.time(text(r)); break;
            case "status": { String v = text(r); s.left = v.equals("Departed"); s.here = v.equals("Station"); break; }
            case "bus": if (r.peek() == JsonToken.BOOLEAN) bus = r.nextBoolean(); else r.skipValue(); break;
            default: r.skipValue();
        }
        r.endObject();
        return bus ? null : s;
    }
}
