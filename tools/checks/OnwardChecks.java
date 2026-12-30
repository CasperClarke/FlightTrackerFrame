package com.flightframe;

import java.io.FileInputStream;

/** Tries out where an aircraft should be that has gone quiet in flight. Run it from the folder with assets. */
public final class OnwardChecks {
    private static int failed;

    private static void is(String what, Object got, Object want) {
        boolean ok = want.equals(got);
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static boolean near(Onward o, double lat, double lon, double km) { return Geo.km(o.lat, o.lon, lat, lon) < km; }

    public static void main(String[] args) throws Exception {
        Airports airports;
        try (FileInputStream in = new FileInputStream("assets/airports.txt")) { airports = new Airports(in); }
        Airports.Airport den = airports.find("KDEN"), hnd = airports.find("RJTT"), sfo = airports.find("KSFO");

        // UAL1579 on 30 December 2026, from San Diego to Denver. adsb.fi lost it at 16:33:55 UTC and heard it again at 16:39:26.
        Onward o = new Onward(36.904426, -109.776107, 49.5, 488, 33000, 0, den, 0);
        o.at(63000);
        is("UAL1579 a minute later, as adsb.lol heard it", near(o, 36.993896, -109.645658, 3), true);
        o.at(331000);
        is("heard again", near(o, 37.389084, -109.063558, 5), true);
        is("lands about 18 minutes after the straight way", Math.abs(o.limitMs / 60000.0 - (Geo.km(36.904426, -109.776107, den.lat, den.lon) / (488 * 1.852) * 60 + 18)) < 0.1, true);
        o.at(o.limitMs - 60000);
        is("a minute before that it is close", near(o, den.lat, den.lon, 8), true);
        o.at(o.limitMs + 3600000);
        is("then it stays there", near(o, den.lat, den.lon, 0.01), true);
        o.at(63000);
        is("asked about an earlier time", near(o, 36.993896, -109.645658, 3), true);

        o = new Onward(36.904426, -109.776107, 49.5, 488, 33000, 0, null, 0);
        o.at(331000);
        is("without knowing where to: straight on", near(o, 37.389084, -109.063558, 5), true);
        is("but only for 20 minutes", o.limitMs, Onward.STRAIGHT_MS);
        double lat, lon;
        o.at(Onward.STRAIGHT_MS); lat = o.lat; lon = o.lon; o.at(3 * Onward.STRAIGHT_MS);
        is("and then it stays", near(o, lat, lon, 0.01), true);
        is("low down not for as long", new Onward(37, -77, 90, 110, 3500, 0, null, 0).limitMs, Onward.LOW_MS);

        // Over the edge of the map, pointed the wrong way at first, and never far in one step.
        o = new Onward(sfo.lat, sfo.lon, 120, 470, 35000, 0, hnd, 0);
        double most = 0, turn = 0, course = o.course;
        lat = o.lat; lon = o.lon;
        for (long t = 0; t <= o.limitMs; t += 10000) {
            o.at(t);
            most = Math.max(most, Geo.km(lat, lon, o.lat, o.lon));
            turn = Math.max(turn, Math.abs((o.course - course + 540) % 360 - 180));
            lat = o.lat; lon = o.lon; course = o.course;
        }
        is("San Francisco to Tokyo: gets there", near(o, hnd.lat, hnd.lon, 1), true);
        is("without a jump", most < 6, true);
        is("or a sharp turn", turn < 15, true);
        // Already coming down to a field right ahead.
        o = new Onward(31.462463, -81.208406, 206.9, 267, 5700, 0, airports.find("KSSI"), 570000);
        o.at(285000);
        is("half way there after half of the time", Math.abs(Geo.km(o.lat, o.lon, airports.find("KSSI").lat, airports.find("KSSI").lon) - Geo.km(31.462463, -81.208406, airports.find("KSSI").lat, airports.find("KSSI").lon) / 2) < 2, true);
        System.out.println(failed == 0 ? "all right" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }
}
