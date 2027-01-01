package com.flightframe;

import java.io.FileInputStream;
import java.util.List;

/** The roads in the app: whole, in the right place, and light enough from far away. */
public class RoadsChecks {
    private static int bad;
    static void is(String what, boolean ok, Object got) { if (!ok) bad++; System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got)); }
    /** Km from a place to the nearest point of a road. */
    static double near(List<Roads.Piece> l, boolean big, double lat, double lon) {
        double x = Geo.x(lon), y = Geo.y(lat), best = 9;
        for (Roads.Piece p : l) if (p.big == big) for (int i = 1; i < p.x.length; i++) {
            double dx = p.x[i] - p.x[i - 1], dy = p.y[i] - p.y[i - 1], long2 = dx * dx + dy * dy, t = long2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - p.x[i - 1]) * dx + (y - p.y[i - 1]) * dy) / long2));
            best = Math.min(best, Math.hypot(p.x[i - 1] + t * dx - x, p.y[i - 1] + t * dy - y));
        }
        return best * Rails.kmPerWorld(y);
    }

    public static void main(String[] a) throws Exception {
        List<List<Roads.Piece>> all;
        try (FileInputStream in = new FileInputStream("assets/roads.txt")) { all = Roads.read(in); }
        int was = Integer.MAX_VALUE;
        for (List<Roads.Piece> l : all) {
            int n = 0; boolean right = true;
            for (Roads.Piece p : l) { n += p.x.length; right &= p.x.length > 1 && p.west > 0 && p.east < 0.34 && p.north > 0.1 && p.south < 0.46; }
            is(n + " points, all in the United States", right, "no");
            is("fewer from farther away", n < was, n); was = n;
        }
        Object[][] places = {{"I-90 in Boston", true, 42.3467, -71.0890}, {"I-95 in Miami", true, 25.80, -80.2057}, {"I-5 in Seattle", true, 47.6205, -122.3290}, {"I-70 in Denver", true, 39.7800, -104.99}, {"US 1 on the Keys", false, 24.7128, -81.0900}, {"US 101 on the Golden Gate Bridge", false, 37.8199, -122.4783}};
        for (Object[] p : places) { double km = near(all.get(0), (Boolean) p[1], (Double) p[2], (Double) p[3]); is(p[0] + " is there", km < 0.5, km + " km off"); }
        is("no road at sea", Math.min(near(all.get(0), true, 40, -70), near(all.get(0), false, 40, -70)) > 50, "one");
        System.out.println(bad == 0 ? "ALL OK" : bad + " WRONG");
        if (bad > 0) System.exit(1);
    }
}
