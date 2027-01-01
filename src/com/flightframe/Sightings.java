package com.flightframe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where ships were by the weather reports they send, also far from any shore. NOAA gathers them, public domain and no key. They come
 * about once an hour, are an hour or two old by then, name the ship by its call sign, and say nothing about where it is bound for. Any thread.
 */
final class Sightings {
    static final String SOURCE = "https://osmc.noaa.gov/erddap/tabledap/OSMC_flattened.csv0";
    static final int MANY = 300;            // So many call signs fit in the address of one question.
    static final double CELL = 0.1, FAST = 65;  // Places are cut off after a tenth of a degree. No cruise ship makes 65 km/h.
    private static final long KEEP = 30 * Ship.HOUR;

    static final class Fix {
        final long at;
        final double lat, lon;
        Fix(long at, double lat, double lon) { this.at = at; this.lat = lat; this.lon = lon; }
        double km(Fix o) { return Geo.km(lat, lon, o.lat, o.lon); }
    }

    /** Three to eight letters and digits, or nothing. By hand, as it is asked for every ship. */
    static String clean(String call) {
        String s = call == null ? "" : call.trim();
        if (s.length() < 3 || s.length() > 8) return "";
        for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if ((c < 'A' || c > 'Z') && (c < '0' || c > '9')) return ""; }
        return s;
    }

    static String question(List<String> calls) {
        StringBuilder b = new StringBuilder(SOURCE).append("?platform_code,time,latitude,longitude&time%3E=now-12hours&platform_code=~%22");
        for (int i = 0; i < calls.size(); i++) b.append(i > 0 ? "%7C" : "").append(calls.get(i));
        return b.append("%22").toString();
    }

    /** Lines "C6EY2,2026-12-30T15:00:00Z,25.8,-77.9", by call sign. Those that make no sense, or are from the future, are left out. */
    static Map<String, List<Fix>> read(String text, long now) {
        Map<String, List<Fix>> all = new HashMap<>();
        for (String l : text.split("\n")) {
            String[] f = l.trim().split(",");
            if (f.length != 4) continue;
            try {
                long at = LaunchReader.when(f[1]);
                double lat = Double.parseDouble(f[2]), lon = Double.parseDouble(f[3]);
                if (at <= 0 || at > now + 10 * 60000 || !(Math.abs(lat) < 85) || !(Math.abs(lon) <= 180) || lat == 0 && lon == 0) continue;
                List<Fix> one = all.get(f[0]);
                if (one == null) all.put(f[0], one = new ArrayList<>());
                one.add(new Fix(at, middle(lat), middle(lon)));
            } catch (RuntimeException e) { }
        }
        return all;
    }

    /** 25.8 stands for anything from 25.80 to 25.89: the middle of that is nearest on average. */
    private static double middle(double v) { return Math.abs(v * 10 - Math.rint(v * 10)) > 1e-6 ? v : v + Math.copySign(CELL / 2, v); }

    /** Old and new ones together, by time, without those no ship could have reached. */
    static List<Fix> join(List<Fix> had, List<Fix> more) { return join(had, more, KEEP); }

    static List<Fix> join(List<Fix> had, List<Fix> more, long keep) {
        List<Fix> all = new ArrayList<>(had);
        all.addAll(more);
        Collections.sort(all, (a, b) -> Long.compare(a.at, b.at));
        List<Fix> out = new ArrayList<>();
        long last = all.isEmpty() ? 0 : all.get(all.size() - 1).at;
        for (Fix f : all) {
            if (last - f.at >= keep) continue;
            Fix o = out.isEmpty() ? null : out.get(out.size() - 1);
            if (o == null || f.at - o.at >= 10 * 60000 || f.km(o) > 25) out.add(f);  // A few ships report every minute.
        }
        // The longest run in which each could be reached from the one before; others are another ship's, or typing errors.
        int n = out.size();
        if (n < 2) return out;
        int[] length = new int[n], before = new int[n];
        int best = 0;
        for (int i = 0; i < n; i++) {
            length[i] = 1;
            before[i] = -1;
            for (int j = i - 1; j >= 0; j--) if (length[j] + 1 > length[i] && out.get(i).at > out.get(j).at && fits(out.get(j), out.get(i))) { length[i] = length[j] + 1; before[i] = j; }
            if (length[i] >= length[best]) best = i;
        }
        List<Fix> good = new ArrayList<>();
        for (int i = best; i >= 0; i = before[i]) good.add(0, out.get(i));
        return good;
    }

    /** Whether a ship could be at both. */
    static boolean fits(Fix a, Fix b) { return a.km(b) <= 16 + FAST * Math.abs(a.at - b.at) / Ship.HOUR; }

    /** Whether the ship lay still at the last of them. Two neighbouring places can be a few meters apart, so one step to the side says nothing yet. */
    static boolean still(List<Fix> track) {
        Fix last = track.get(track.size() - 1);
        for (Fix f : track) if (last.at - f.at >= 50 * 60000 && last.at - f.at <= 160 * 60000 && f.km(last) < 1) return true;
        return false;
    }

    /** The one to measure speed and course from: some two hours before the last, else the nearest to that. Null when there is none. */
    static Fix earlier(List<Fix> track) {
        Fix last = track.get(track.size() - 1), best = null;
        for (Fix f : track) {
            long gap = last.at - f.at;
            if (gap >= 50 * 60000 && gap <= 5 * Ship.HOUR && (best == null || Math.abs(gap - 2 * Ship.HOUR) < Math.abs(last.at - best.at - 2 * Ship.HOUR))) best = f;
        }
        return best;
    }

    // Islands that belong to a cruise line and lie side by side.
    private static final Map<String, List<String>> OWN = new HashMap<>();
    static {
        OWN.put("BSCOC", Arrays.asList("Royal Caribbean", "Celebrity"));
        OWN.put("BSGSC", Arrays.asList("Norwegian", "Oceania", "Regent"));
        OWN.put("BSCEL", Arrays.asList("Carnival"));
        OWN.put("BSPCC", Arrays.asList("Princess", "Carnival", "Holland America"));
        OWN.put("BSHMC", Arrays.asList("Carnival", "Holland America"));
    }

    /** The port a ship lies in, by a place that can be several km off; null when it is none. wanted: where it said it would go. */
    static Ship.Port port(Fix f, String line, Ship.Port wanted) {
        if (wanted != null && Geo.km(f.lat, f.lon, wanted.lat, wanted.lon) < 20) return wanted;
        Ship.Port best = null;
        double km = 18;
        for (Ship.Port p : Ship.ports) {
            if (Math.abs(p.lat - f.lat) > 0.5) continue;
            List<String> lines = OWN.get(p.code);
            double d = Geo.km(f.lat, f.lon, p.lat, p.lon);
            if (d < km && (lines == null || line.isEmpty() || lines.contains(line))) { km = d; best = p; }
        }
        return best;
    }
}
