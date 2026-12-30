package com.flightframe;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Where a ship has been during the last days: the line behind it on the map, and the port it came from. Asked for only once a ship
 * is looked at: what receivers on the shore heard (Open Waters), and for the time out of their reach the hourly weather reports
 * (NOAA, a tenth of a degree exact). Where both are missing the line is a guess over water, and marked as one.
 */
final class Voyage {
    static final long DAYS = 10 * Calls.DAY, AGAIN = 2 * Ship.HOUR;
    private static final long MINUTE = 60000, SILENT = 32 * Ship.HOUR / 10;  // Longer without a word, and the line between is a guess.
    private static final double STAY = 11;               // So many hours a ship usually lies in a port.
    private static final int MOST = 1000, SHIPS = 12;     // Places in one answer; ships that are kept.

    /** One place where it was. */
    static final class Fix {
        final long at;
        final double lat, lon;
        final boolean exact;    // By radio, not by a weather report.
        final boolean after;    // By radio, after a silence.
        Fix(long at, double lat, double lon, boolean exact, boolean after) { this.at = at; this.lat = lat; this.lon = lon; this.exact = exact; this.after = after; }
        double km(Fix o) { return Geo.km(lat, lon, o.lat, o.lon); }
    }

    /** It lay in this port, at least from and until then. */
    static final class Stop {
        final Ship.Port port;
        final long from, until;
        Stop(Ship.Port port, long from, long until) { this.port = port; this.from = from; this.until = until; }
    }

    /** What is drawn. x and y as in Geo; guess[i]: whether the piece from i to i + 1 is one. */
    static final class Line {
        double[] x, y;
        boolean[] guess;
        int n, leg;             // How many places, and from which on it is the way since the last port.
        long at;                // When it was at the last of them.
        List<Stop> stops = Collections.emptyList();
        long hidden;            // Until then it was silent for so long that it can have been in a port nobody knows of; 0 for never.
    }

    // ------------------------------------------------------------ one ship. Main thread, but for what is static.

    List<Fix> heard = new ArrayList<>();     // By radio, by time.
    List<Sightings.Fix> seen = new ArrayList<>();
    Line line;
    long asked;                 // Until when both sources have been asked, 0 for not yet.
    boolean changed;            // More is known than the line shows.
    volatile long keptAt;       // Which state is on the disk, by its "asked".
    long usedAt, builtAt;       // As SystemClock counts.
    boolean due;                // Something is missing since then: ask again before AGAIN is over.
    final Map<String, double[][]> ways = Collections.synchronizedMap(new HashMap<String, double[][]>());  // Guessed before: finding one takes a while.

    /** Whether nothing that is known speaks against that call. */
    boolean agrees(Calls.Call c) {
        long until = c.leaves - Ship.HOUR, from = Math.max(until - 4 * Ship.HOUR, c.arrives + Ship.HOUR);
        for (Fix f : heard) if (f.at >= from && f.at <= until && Geo.km(f.lat, f.lon, c.port.lat, c.port.lon) > 40) return false;
        for (Sightings.Fix f : seen) if (f.at >= from && f.at <= until && Geo.km(f.lat, f.lon, c.port.lat, c.port.lon) > 40) return false;
        return true;
    }

    /** A report by radio while it is looked at. */
    void hear(long at, double lat, double lon) {
        Fix last = heard.isEmpty() ? null : heard.get(heard.size() - 1);
        if (last != null && at <= last.at) return;
        Fix f = new Fix(at, lat, lon, true, last != null && at - last.at > 30 * MINUTE);
        if (last != null && heard.size() > 1 && last.km(f) < 0.05 && heard.get(heard.size() - 2).km(f) < 0.05 && !last.after) heard.remove(heard.size() - 1);  // Lying still.
        if (last != null && f.after) due = true;
        heard.add(f);
        changed = true;
    }

    void see(List<Sightings.Fix> more) {
        int n = seen.size();
        long last = n == 0 ? 0 : seen.get(n - 1).at;
        seen = Sightings.join(seen, more, DAYS);
        if (seen.size() != n || n > 0 && seen.get(n - 1).at != last) changed = true;
    }

    /** What an answer about the time from "since" on brings. */
    void took(List<Fix> radio, List<Sightings.Fix> weather, long since, long now) {
        if (radio != null) {
            List<Fix> all = new ArrayList<>();
            for (Fix f : heard) if (f.at < since) all.add(f);
            all.addAll(radio);
            long last = all.isEmpty() ? 0 : all.get(all.size() - 1).at;
            for (Fix f : heard) if (f.at > last) all.add(f);
            heard = all;
        }
        if (weather != null) see(weather);
        while (!heard.isEmpty() && now - heard.get(0).at > DAYS) heard.remove(0);
        changed = true;
    }

    /** Whether both sources should be asked, again. */
    boolean asks(long now) { return asked == 0 || now - asked > (due ? 10 * MINUTE : AGAIN) || now < asked; }

    /** From when on. */
    long since(long now) { return asked == 0 || now < asked ? now - DAYS : Math.max(now - DAYS, asked - Ship.HOUR); }

    /** Whether the radio was silent for hours, so that the weather reports are worth a question. */
    static boolean gaps(List<Fix> radio, long since, long now) {
        long last = since;
        for (Fix f : radio) { if (f.after && f.at - last > SILENT || last == since && f.at - last > 6 * Ship.HOUR) return true; last = f.at; }
        return now - last > SILENT;
    }

    // ------------------------------------------------------------ the two sources. Any thread.

    static String radio(long id, long since) { return Ships.SOURCE + "/" + id + "/track?limit=" + MOST + "&from=" + stamp(since); }

    static String weather(String call, long since) { return Sightings.SOURCE + "?platform_code,time,latitude,longitude&time%3E=" + stamp(since) + "&platform_code=%22" + call + "%22"; }

    private static String stamp(long at) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(at));
    }

    static List<Fix> read(String text, long now) throws JSONException {
        List<Fix> out = new ArrayList<>();
        JSONObject f = new JSONObject(text), g = f.optJSONObject("geometry"), p = f.getJSONObject("properties");
        if (g == null) return out;
        JSONArray at = g.getJSONArray("coordinates"), times = p.getJSONArray("times"), breaks = p.optJSONArray("breaks");
        if (g.getString("type").equals("Point")) at = new JSONArray().put(at);
        java.util.Set<Integer> after = new java.util.HashSet<>();
        for (int i = 0; breaks != null && i < breaks.length(); i++) after.add(breaks.getInt(i));
        long last = 0;
        boolean gap = false;
        for (int i = 0; i < at.length() && i < times.length(); i++) {
            gap |= after.contains(i);
            JSONArray a = at.getJSONArray(i);
            double lon = a.getDouble(0), lat = a.getDouble(1);
            long when = LaunchReader.when(times.getString(i));
            if (when <= last || when > now + 10 * MINUTE || !(Math.abs(lat) < 85) || !(Math.abs(lon) <= 180)) continue;
            out.add(new Fix(when, lat, lon, true, gap));
            last = when;
            gap = false;
        }
        return out;
    }

    // ------------------------------------------------------------ putting them together. Any thread, but not the main one.

    /** Both by time: a weather report only where the radio was silent, and nothing by radio that several weather reports speak against. */
    static List<Fix> merge(List<Fix> heard, List<Sightings.Fix> seen) {
        List<Fix> radio = new ArrayList<>();
        for (Fix f : heard) {
            Sightings.Fix me = new Sightings.Fix(f.at, f.lat, f.lon), before = null, after = null;
            for (Sightings.Fix s : seen) if (s.at <= f.at) before = s; else { after = s; break; }
            boolean odd = before != null && after != null && after.at - before.at < 6 * Ship.HOUR && !Sightings.fits(before, me) && !Sightings.fits(me, after);
            if (!odd) radio.add(f);
        }
        List<Fix> all = new ArrayList<>(radio);
        int k = 0;
        for (Sightings.Fix s : seen) {
            while (k < radio.size() && radio.get(k).at <= s.at) k++;
            Fix a = k > 0 ? radio.get(k - 1) : null, b = k < radio.size() ? radio.get(k) : null;
            if (a != null && b != null && !b.after) continue;      // The radio had it all the time.
            if (a != null && s.at - a.at < 40 * MINUTE || b != null && b.at - s.at < 40 * MINUTE) continue;
            if (a != null && b != null && b.at - a.at < 100 * MINUTE) continue;
            Fix f = new Fix(s.at, s.lat, s.lon, false, false);
            if (a != null && !fits(a, f) || b != null && !fits(f, b)) continue;
            all.add(f);
        }
        Collections.sort(all, (x, y) -> Long.compare(x.at, y.at));
        return all;
    }

    private static boolean fits(Fix a, Fix b) { return a.km(b) <= 16 + Sightings.FAST * Math.abs(a.at - b.at) / Ship.HOUR; }

    /** Whether nothing was heard between these two that follow each other. */
    private static boolean silent(Fix a, Fix b) { return !(a.exact && b.exact && !b.after) && (b.at - a.at > SILENT || a.km(b) > 90); }

    /** The ports it lay in. Only where it was seen to rest, or was close to one and has hours left over that sailing doesn't explain. */
    static List<Stop> stops(List<Fix> all, String line) {
        List<Stop> out = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            Fix a = all.get(i);
            int k = i;
            while (k + 1 < all.size() && a.km(all.get(k + 1)) < (a.exact && all.get(k + 1).exact ? 1 : 12)) k++;
            Fix b = all.get(k);
            boolean exact = false;
            for (int j = i; j <= k; j++) if (all.get(j).exact) { a = all.get(j); exact = true; break; }
            if (b.at - all.get(i).at >= (exact && all.get(i).exact ? 45 * MINUTE : 3 * Ship.HOUR)) {
                Ship.Port p = port(a, line);
                if (p != null) { add(out, p, all.get(i).at, b.at); i = k; continue; }
            }
            if (i + 1 >= all.size() || !silent(all.get(i), all.get(i + 1))) continue;
            Fix from = all.get(i), to = all.get(i + 1);
            for (Fix f : new Fix[] {to, from}) {
                Ship.Port p = port(f, line);
                if (p == null || !(Geo.km(f.lat, f.lon, p.lat, p.lon) < 12)) continue;
                double hours = (Geo.km(from.lat, from.lon, p.lat, p.lon) + Geo.km(to.lat, to.lon, p.lat, p.lon)) / 28;
                if ((to.at - from.at) / (double) Ship.HOUR - hours < 4) continue;
                add(out, p, f == from ? from.at : to.at - 3 * Ship.HOUR, f == from ? from.at + 3 * Ship.HOUR : to.at);
                break;
            }
        }
        return out;
    }

    private static void add(List<Stop> out, Ship.Port p, long from, long until) {
        Stop last = out.isEmpty() ? null : out.get(out.size() - 1);
        if (last != null && last.port == p && from - last.until < 10 * Ship.HOUR) { out.set(out.size() - 1, new Stop(p, last.from, until)); return; }
        out.add(new Stop(p, from, until));
    }

    private static Ship.Port port(Fix f, String line) { return f.exact ? Ship.near(f.lat, f.lon, 14) : Sightings.port(new Sightings.Fix(f.at, f.lat, f.lon), line, null); }

    /** Whether between these two it can have been in a port that nobody saw it in. */
    static boolean hides(Fix a, Fix b, String line, double stay) {
        if (!silent(a, b)) return false;
        double hours = (b.at - a.at) / (double) Ship.HOUR - stay;
        if (hours < 8) return false;
        Ship.Port left = port(a, line);
        for (Ship.Port p : Ship.ports) if (p != left && (Geo.km(a.lat, a.lon, p.lat, p.lon) + Geo.km(b.lat, b.lon, p.lat, p.lon)) / 34 + 5 < hours) return true;
        return false;
    }

    /** Works out what is drawn. sea may be null, then guesses go straight on. */
    static Line build(List<Fix> heard, List<Sightings.Fix> seen, String line, Sea sea, Map<String, double[][]> ways) {
        List<Fix> all = merge(heard, seen);
        Line l = new Line();
        l.stops = stops(all, line);
        long left = 0;
        if (!l.stops.isEmpty()) {
            Stop last = l.stops.get(l.stops.size() - 1);
            left = last.until;
        }
        for (int i = 1; i < all.size(); i++) {
            Fix a = all.get(i - 1), b = all.get(i);
            boolean came = false;                  // It was in port when it was heard again, so what was before doesn't matter.
            double stay = 0;                       // So many hours of the silence it may just have stayed where it lay.
            for (Stop s : l.stops) {
                if (s.until >= b.at - MINUTE && s.from < b.at) came = true;
                else if (s.until >= a.at - MINUTE && s.from <= a.at) stay = Math.max(0, STAY - (a.at - s.from) / (double) Ship.HOUR);
            }
            if (!came && hides(a, b, line, stay)) l.hidden = b.at;
        }
        List<Fix> way = thin(settle(all, l.stops, line, sea));
        List<double[]> at = new ArrayList<>();   // Latitude, longitude, 1 where a guess begins, and the time.
        for (int i = 0; i < way.size(); i++) {
            Fix b = way.get(i), a = i == 0 ? null : way.get(i - 1);
            if (a != null) {
                boolean guess = silent(a, b), land = sea != null && a.km(b) > 3 && !(a.exact && b.exact && !b.after) && !sea.clear(a.lat, a.lon, b.lat, b.lon);
                if (sea != null && (guess || land) && a.km(b) > 3) {
                    double[][] over = guess(sea, a, b, ways);
                    at.get(at.size() - 1)[2] = 1;
                    for (int k = 1; k < over.length - 1; k++) at.add(new double[] {over[k][0], over[k][1], 1, a.at});
                } else if (guess) at.get(at.size() - 1)[2] = 1;
            }
            Fix c = i + 1 < way.size() ? way.get(i + 1) : null;
            if (a != null && c != null && !b.exact && !silent(a, b) && !silent(b, c)) {   // Rounds the corners that rounded places make.
                at.add(new double[] {b.lat + (a.lat - b.lat) / 4, b.lon + Sea.turn(b.lon, a.lon) / 4, 0, b.at});
                at.add(new double[] {b.lat + (c.lat - b.lat) / 4, b.lon + Sea.turn(b.lon, c.lon) / 4, 0, b.at});
            } else at.add(new double[] {b.lat, b.lon, 0, b.at});
        }
        l.n = at.size();
        l.x = new double[l.n]; l.y = new double[l.n]; l.guess = new boolean[l.n];
        l.at = all.isEmpty() ? 0 : all.get(all.size() - 1).at;
        for (int i = 0; i < l.n; i++) {
            double[] p = at.get(i);
            l.x[i] = Geo.x(p[1]); l.y[i] = Geo.y(p[0]); l.guess[i] = p[2] > 0;
            if (p[3] <= left) l.leg = i;
        }
        return l;
    }

    /** Weather reports from a port go to the pier; those at sea are evened out, and left out where the chart has land. */
    private static List<Fix> settle(List<Fix> all, List<Stop> stops, String line, Sea sea) {
        List<Fix> way = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            Fix f = all.get(i);
            if (f.exact) { way.add(f); continue; }
            Stop in = null;
            for (Stop s : stops) if (f.at >= s.from && f.at <= s.until) in = s;
            Fix last = way.isEmpty() ? null : way.get(way.size() - 1), next = i + 1 < all.size() ? all.get(i + 1) : null;
            if (in != null) {
                if (last != null && last.exact && Geo.km(last.lat, last.lon, in.port.lat, in.port.lon) < 14) continue;  // The radio knows it better.
                double[] pier = pier(in.port, line);
                if (last != null && last.lat == pier[0] && last.lon == pier[1]) continue;
                way.add(new Fix(f.at, pier[0], pier[1], false, false));
                continue;
            }
            if (sea != null && last != null && next != null && next.at - last.at < 4 * Ship.HOUR && sea.land(f.lat, f.lon)) continue;
            Fix a = i > 0 ? all.get(i - 1) : null;
            if (a != null && next != null && !a.exact && !next.exact && next.at - a.at < 3 * Ship.HOUR && a.km(f) < 60 && f.km(next) < 60)
                f = new Fix(f.at, (a.lat + 2 * f.lat + next.lat) / 4, f.lon + (Sea.turn(f.lon, a.lon) + Sea.turn(f.lon, next.lon)) / 4, false, false);
            way.add(f);
        }
        return way;
    }

    /** Far from any port, what lies within 150 m of the straight way between others is left out: nobody would see it, but it would be drawn. */
    private static List<Fix> thin(List<Fix> all) {
        List<Fix> out = new ArrayList<>();
        int kept = -1;
        for (int i = 0; i < all.size(); i++) {
            Fix f = all.get(i), next = i + 1 < all.size() ? all.get(i + 1) : null;
            boolean drop = kept >= 0 && next != null && f.exact && next.exact && !f.after && !next.after && all.get(kept).exact && i - kept < 40 && Ship.near(f.lat, f.lon, 12) == null;
            for (int k = kept + 1; drop && k <= i; k++) drop = off(all.get(k), all.get(kept), next) < 0.15;
            if (drop) continue;
            out.add(f);
            kept = i;
        }
        return out;
    }

    /** How far f is from the straight way between a and b, in km. */
    private static double off(Fix f, Fix a, Fix b) {
        double wide = 111.2 * Math.cos(Math.toRadians(f.lat)), bx = Sea.turn(a.lon, b.lon) * wide, by = (b.lat - a.lat) * 111.2, x = Sea.turn(a.lon, f.lon) * wide, y = (f.lat - a.lat) * 111.2;
        double span = bx * bx + by * by, k = span == 0 ? 0 : Math.max(0, Math.min(1, (x * bx + y * by) / span));
        return Math.hypot(x - bx * k, y - by * k);
    }

    private static double[] pier(Ship.Port p, String line) {
        for (String who : new String[] {line, "*"}) for (Ship.Berth b : p.berths) if (b.lines.contains(who)) return new double[] {b.lat, b.lon};
        return new double[] {p.lat, p.lon};
    }

    /** How it probably went: out through the channel, over open water, and in through the other channel. */
    private static double[][] guess(Sea sea, Fix a, Fix b, Map<String, double[][]> ways) {
        String key = a.lat + "," + a.lon + ">" + b.lat + "," + b.lon;
        double[][] w = ways.get(key);
        if (w != null) return w;
        Ship.Berth out = Approach.from(a.lat, a.lon, null), in = Approach.from(b.lat, b.lon, null);
        if (out != null && out == in) return new double[][] {{a.lat, a.lon}, {b.lat, b.lon}};
        List<double[]> all = new ArrayList<>();
        all.add(new double[] {a.lat, a.lon});
        double[] from = all.get(0), to = {b.lat, b.lon};
        List<double[]> last = new ArrayList<>();
        if (out != null) { all.addAll(Approach.rest(out, a.lat, a.lon)); from = all.get(all.size() - 1); }
        if (in != null) { last = Approach.rest(in, b.lat, b.lon); Collections.reverse(last); if (!last.isEmpty()) to = last.get(0); }
        double[][] over = sea.way(from[0], from[1], to[0], to[1]).at;
        for (int i = 1; i < over.length - (last.isEmpty() ? 0 : 1); i++) all.add(over[i]);
        all.addAll(last);
        if (!last.isEmpty()) all.add(new double[] {b.lat, b.lon});
        w = all.toArray(new double[0][]);
        if (ways.size() > 60) ways.clear();
        ways.put(key, w);
        return w;
    }

    // ------------------------------------------------------------ over a restart. Not on the main thread.

    private static File file(File folder, long id) { return new File(new File(folder, "voyages"), id + ".txt"); }

    /** A line for each place: when in seconds, where, and what kind. */
    static void keep(File folder, long id, long asked, List<Fix> heard, List<Sightings.Fix> seen) {
        StringBuilder b = new StringBuilder().append(asked).append('\n');
        for (Fix f : heard) b.append(String.format(Locale.US, "%d %.5f %.5f %d\n", f.at / 1000, f.lat, f.lon, f.after ? 1 : 0));
        for (Sightings.Fix f : seen) b.append(String.format(Locale.US, "%d %.2f %.2f 2\n", f.at / 1000, f.lat, f.lon));
        File to = file(folder, id), part = new File(to.getPath() + ".new"), all = to.getParentFile();
        if (!all.isDirectory() && !all.mkdirs()) return;
        try (FileOutputStream out = new FileOutputStream(part)) { out.write(b.toString().getBytes("UTF-8")); } catch (IOException e) { part.delete(); return; }
        if (!part.renameTo(to)) return;
        File[] had = all.listFiles();
        if (had == null || had.length <= SHIPS) return;
        final Map<File, Long> when = new HashMap<>();
        for (File f : had) when.put(f, f.lastModified());
        Arrays.sort(had, (x, y) -> Long.compare(when.get(y), when.get(x)));
        for (int i = SHIPS; i < had.length; i++) had[i].delete();
    }

    /** What was kept of it, or an empty one. */
    static Voyage open(File folder, long id, long now) {
        Voyage v = new Voyage();
        File f = folder == null ? null : file(folder, id);
        if (f == null || !f.exists() || f.length() > 200000) return v;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int n = 0;
            for (int k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k;
            String[] lines = new String(b, 0, n, "UTF-8").split("\n");
            long asked = Long.parseLong(lines[0]);
            for (int i = 1; i < lines.length; i++) {
                String[] p = lines[i].split(" ");
                long at = Long.parseLong(p[0]) * 1000;
                if (now - at > DAYS || at > now + 10 * MINUTE) continue;
                double lat = Double.parseDouble(p[1]), lon = Double.parseDouble(p[2]);
                if (p[3].equals("2")) v.seen.add(new Sightings.Fix(at, lat, lon)); else v.heard.add(new Fix(at, lat, lon, true, p[3].equals("1")));
            }
            v.asked = asked <= now && now - asked < DAYS ? asked : 0;
            v.changed = v.due = true;
            return v;
        } catch (IOException | RuntimeException e) {
            return new Voyage();
        }
    }
}
