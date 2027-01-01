package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Lists from the livery file that go with its drawings: launch sites, landing places, colors of flames, which aircraft are worth a
 * visit, canals, how fast ships leave and arrive. tools/liveries/tables.py explains the lines. The app has its own copy of each, for a file without. Any thread.
 */
final class Tables {
    private static volatile Map<String, List<String[]>> all = new HashMap<>();

    /** The lines of one kind, without its name. Empty when the file has none. */
    static List<String[]> of(String kind) { List<String[]> l = all.get(kind); return l == null ? Collections.<String[]>emptyList() : l; }

    /** Changes with every livery file. */
    static Object mark() { return all; }

    /** One that is no good is left out. Returns how many were taken. */
    static int take(List<String> lines) {
        Map<String, List<String[]>> found = new HashMap<>();
        int n = 0;
        for (String l : lines) try {
            String[] f = l.split("\t", -1), rest = java.util.Arrays.copyOfRange(f, 1, f.length);
            if (!fits(f[0], rest)) continue;  // Something for a later version.
            List<String[]> to = found.get(f[0]);
            if (to == null) found.put(f[0], to = new ArrayList<>());
            to.add(rest);
            n++;
        } catch (RuntimeException e) { android.util.Log.w("FlightFrame", "table line left out: " + l.substring(0, Math.min(60, l.length()))); }
        all = found;
        return n;
    }

    /** How many lines there are of each kind. */
    static Map<String, Integer> count(List<String> lines) {
        Map<String, Integer> out = new HashMap<>();
        for (String l : lines) { String kind = l.split("\t", 2)[0]; out.put(kind, out.containsKey(kind) ? out.get(kind) + 1 : 1); }
        return out;
    }

    static double number(String s, double least, double most) {
        double v = value(s);
        if (!(v >= least && v <= most)) throw new IllegalArgumentException(s);
        return v;
    }

    /**
     * What Double.parseDouble gives. There are tens of thousands of short numbers like -80.1749 in the livery file, and on Android 6 each
     * takes long that way. Up to 15 digits and 22 places a whole number divided by a power of ten is exactly the same.
     */
    static double value(String s) {
        int n = s.length(), i = n > 0 && s.charAt(0) == '-' ? 1 : 0, digits = 0, places = -1;
        if (n - i > 16) return Double.parseDouble(s);
        long all = 0;
        for (int j = i; j < n; j++) {
            char c = s.charAt(j);
            if (c == '.' && places < 0) { places = 0; continue; }
            if (c < '0' || c > '9') return Double.parseDouble(s);
            all = all * 10 + c - '0';
            digits++;
            if (places >= 0) places++;
        }
        if (digits == 0 || digits > 15) return Double.parseDouble(s);
        double v = places > 0 ? all / TENS[places] : all;
        return i == 1 ? -v : v;
    }

    private static final double[] TENS = {1, 1e1, 1e2, 1e3, 1e4, 1e5, 1e6, 1e7, 1e8, 1e9, 1e10, 1e11, 1e12, 1e13, 1e14, 1e15};

    static boolean yes(String s) { return s.equals("yes"); }

    /** Whether this version knows the kind. Throws when the line is no good. */
    private static boolean fits(String kind, String[] f) {
        switch (kind) {
            case "site": Integer.parseInt(f[0]); full(f, 6); number(f[3], 0, 180); return true;
            case "tilt": full(f, 2); Pattern.compile(f[0]); number(f[1], 0, 180); return true;
            case "starlink": full(f, 2); Integer.parseInt(f[0]); number(f[1], 1, 180); return true;
            case "crew": full(f, 4); Pattern.compile(f[0]); number(f[2], 1, 180); return true;
            case "place": full(f, 5); Pattern.compile(f[0]); number(f[2], -80, 80); number(f[3], -180, 180); return true;
            case "flame": full(f, 4); if (f[0].length() != 1) throw new IllegalArgumentException(kind); for (int i = 1; i < 4; i++) color(f[i]); return true;
            case "leg": full(f, 4); number(f[1], 0, 20); number(f[2], 0, 100); number(f[3], 0, 180); return true;
            case "catch": full(f, 5); number(f[0], -60, -12); number(f[1], 10, 100); number(f[2], 10, 200); number(f[3], 0, 40); number(f[4], 0, 40); return true;
            case "rare": case "tour": full(f, 4); if (f[0].length() != 1 || "TRA".indexOf(f[0].charAt(0)) < 0) throw new IllegalArgumentException(kind); return true;
            case "lane": full(f, 2); Sea.lane(f[1]); return true;
            case "pace": full(f, 3); return Sea.Way.check(f);
            case "usual": full(f, 2); return true;  // For Habits.
            case "way": full(f, 2); if (f[0].indexOf('>') < 1) throw new IllegalArgumentException(kind); Lanes.read(f[1]); return true;
            case "been": full(f, 3); Long.parseLong(f[0]); Calls.first(f[1]); return true;  // For Been.
            case "party": full(f, 4); Party.read(f); return true;
            case "page": full(f, 3); Long.parseLong(f[0]); return true;  // For Plans: what a site calls that ship's page.
            case "plan": full(f, 3); Long.parseLong(f[0]); Calls.first(f[1]); return true;  // For Plans.
            case "scene": full(f, 6); new Scenic.Scene(f); return true;
            case "pass": full(f, 8); new Scenic.Pass(f); return true;
            case "listed": full(f, 2); Calls.first(f[1]); return true;  // For Calls.
            case "calls": full(f, 3); Long.parseLong(f[0]); Calls.first(f[1]); return true;  // For Calls.
            default: return false;
        }
    }

    private static void full(String[] f, int many) {
        if (f.length != many) throw new IllegalArgumentException("fields");
        for (String s : f) if (s.isEmpty()) throw new IllegalArgumentException("empty");
    }

    static int color(String s) { if (s.length() != 8) throw new IllegalArgumentException(s); return (int) Long.parseLong(s, 16); }

    private Tables() {}
}
