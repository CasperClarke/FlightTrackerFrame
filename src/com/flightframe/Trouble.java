package com.flightframe;

import java.util.List;
import java.util.Locale;

/**
 * What can be told of an emergency beyond its code: what the aircraft reports, and apart from that what its path shows.
 * The reason is hardly ever sent, and nothing here guesses at it.
 */
final class Trouble {
    private static final float FAST_FPM = 4000;      // An airliner that hurries down as usual stays below this.
    private static final int TURNED = 60, BACK = 45; // Degrees.
    private static final String[] WINDS = {"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};

    /** What it reports: its code, and the status some send beside it. That one says "general" in nearly every emergency. */
    static String reported(String code, String status) {
        if (code.equals(Distress.RADIO)) return "Radio failure reported";
        if (code.equals(Distress.HIJACK)) return "Hijacking code reported";
        switch (status) {
            case "lifeguard": return "Medical emergency reported";
            case "minfuel": return "Emergency, low fuel reported";
            case "nordo": return "Emergency, no radio reported";
            case "unlawful": return "Emergency, hijacking reported";
            default: return "Emergency, reason not known";
        }
    }

    /** For how long, or "". since, until: Unix seconds; since is 0 when nobody saw it begin. */
    static String lasted(double since, double until) {
        if (since <= 0 || until < since) return "";
        long min = (long) ((until - since) / 60);
        return min < 1 ? "just now" : min < 60 ? min + " min" : min / 60 + "h " + min % 60 + "m";
    }

    /** What its path shows, or "" when that is nothing to speak of. since: when the emergency began, in Unix seconds, or 0. */
    static String seen(List<Track.Fix> path, Route route, double since) {
        int n = path.size();
        if (n < 3) return "";
        Track.Fix last = path.get(n - 1);
        Airports.Airport from = route == null ? null : route.from, to = route == null ? null : route.to;
        if (last.alt == 0) {
            int down = n - 1;
            while (down > 0 && path.get(down - 1).alt == 0) down--;
            if (down == 0) return "";  // It never left.
            String after = lasted(since, path.get(down).t);
            return (to == null ? "landed" : "landed at " + name(to)) + (after.isEmpty() || after.equals("just now") ? "" : " after " + after);
        }
        if (route != null && route.kind == Route.LANDED) return "";  // Nobody saw that, and the card says so.
        if (to != null && route.kind == Route.LANDING) return (from != null && from.code.equals(to.code) ? "coming back to " : "coming in to land at ") + name(to);

        Track.Fix minute = before(path, last.t - 60);
        if (minute != null && last.t - minute.t < 180 && last.alt > 0 && minute.alt > 0) {
            double fpm = (minute.alt - last.alt) / (last.t - minute.t) * 60;
            if (fpm >= FAST_FPM) return "descending fast, " + String.format(Locale.US, "%,d", Math.round(fpm / 100) * 100) + " ft a minute";
        }
        double course = course(path, last.t);
        if (Double.isNaN(course)) return "";
        if (circles(path)) return "circling";
        if (from != null && back(path, from, course, since)) return "turned back toward " + name(from);

        // On its way high up it keeps its course for long. Lower down every flight turns a lot.
        if (!(last.alt > 10000)) return "";
        Track.Fix then = since > 0 ? before(path, since - 300) : null;
        double was = then == null || !(then.alt > 15000) ? Double.NaN : course(path, then.t);
        if (Double.isNaN(was) || Geo.km(lat(then), lon(then), lat(last), lon(last)) < 40) return "";
        double turn = apart(was, course);
        if (turn >= TURNED) return "changed course, now heading " + WINDS[(int) Math.round(course / 45) % 8];
        Track.Fix at = before(path, since);
        return turn < 25 && at != null && Math.abs(last.alt - at.alt) < 1000 && minute != null && Math.abs(last.alt - minute.alt) < 200 ? "keeping its course and altitude" : "";
    }

    /** It was at least 25 km further from where it came from, not long before the emergency or after, and points there now. */
    private static boolean back(List<Track.Fix> path, Airports.Airport from, double course, double since) {
        Track.Fix last = path.get(path.size() - 1);
        double now = Geo.km(lat(last), lon(last), from.lat, from.lon);
        if (now < 5 || apart(Geo.bearing(lat(last), lon(last), from.lat, from.lon), course) > BACK) return false;
        double most = 0, at = 0;
        for (Track.Fix f : path) {
            double km = Geo.km(lat(f), lon(f), from.lat, from.lon);
            if (km > most) { most = km; at = f.t; }
        }
        return most - now > 25 && (since <= 0 || at > since - 1800);
    }

    /** At least one and a half turns the same way in the last 20 minutes, in one place. */
    private static boolean circles(List<Track.Fix> path) {
        Track.Fix last = path.get(path.size() - 1), next = last;
        double sum = 0, course = Double.NaN;
        for (int i = path.size() - 2; i >= 0; i--) {
            Track.Fix f = path.get(i);
            if (last.t - f.t > 1200 || Geo.km(lat(f), lon(f), lat(last), lon(last)) > 60) break;
            if (Geo.km(lat(f), lon(f), lat(next), lon(next)) < 0.5) continue;
            double c = Geo.bearing(lat(f), lon(f), lat(next), lon(next));
            if (next.t - f.t > 120) break;  // Too far apart to tell which way it turned.
            if (!Double.isNaN(course)) sum += (course - c + 540) % 360 - 180;
            course = c;
            next = f;
            if (Math.abs(sum) >= 540) return true;
        }
        return false;
    }

    /** Which way it went for the last few kilometers until then, or NaN. */
    private static double course(List<Track.Fix> path, double t) {
        Track.Fix end = before(path, t);
        if (end == null) return Double.NaN;
        for (int i = path.indexOf(end) - 1; i >= 0; i--) {
            Track.Fix f = path.get(i);
            if (end.t - f.t > 600) break;
            if (Geo.km(lat(f), lon(f), lat(end), lon(end)) >= 4) return Geo.bearing(lat(f), lon(f), lat(end), lon(end));
        }
        return Double.NaN;
    }

    /** The last point not after this time, or null. */
    private static Track.Fix before(List<Track.Fix> path, double t) {
        for (int i = path.size() - 1; i >= 0; i--) if (path.get(i).t <= t) return path.get(i);
        return null;
    }

    private static double apart(double a, double b) { return Math.abs((a - b + 540) % 360 - 180); }
    private static double lat(Track.Fix f) { return Geo.lat(f.y); }
    private static double lon(Track.Fix f) { return Geo.lon(f.x); }
    private static String name(Airports.Airport a) { return a.place.isEmpty() || a.place.length() > 16 ? a.shown() : a.place; }
}
