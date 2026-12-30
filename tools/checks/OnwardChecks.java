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

    private static java.util.List<Track.Fix> cut(java.util.List<Track.Fix> path, int from, int to) {
        java.util.List<Track.Fix> out = new java.util.ArrayList<>(path.subList(0, from));
        out.addAll(path.subList(to, path.size()));
        return out;
    }

    public static void main(String[] args) throws Exception {
        Airports airports;
        try (FileInputStream in = new FileInputStream("assets/airports.txt")) { airports = new Airports(in); }
        Airports.Airport den = airports.find("KDEN"), hnd = airports.find("RJTT"), sfo = airports.find("KSFO");

        // UAL1579 on 30 December 2026, from San Diego to Denver. adsb.fi lost it at 16:33:55 UTC and heard it again at 16:39:26.
        Onward o = new Onward(36.904426, -109.776107, 49.5, 488, 33000, 0, den, 0, Float.NaN, null);
        o.at(63000);
        is("UAL1579 a minute later, as adsb.lol heard it", near(o, 36.993896, -109.645658, 3), true);
        o.at(331000);
        is("heard again", near(o, 37.389084, -109.063558, 5), true);
        is("lands about 12 minutes after the straight way", Math.abs(o.limitMs / 60000.0 - (Geo.km(36.904426, -109.776107, den.lat, den.lon) / (488 * 1.852) * 60 + 12)) < 0.3, true);
        o.at(o.limitMs - 60000);
        is("a minute before that it is close", near(o, den.lat, den.lon, 8), true);
        o.at(o.limitMs + 3600000);
        is("then it stays there", near(o, den.lat, den.lon, 0.01), true);
        o.at(63000);
        is("asked about an earlier time", near(o, 36.993896, -109.645658, 3), true);

        o = new Onward(36.904426, -109.776107, 49.5, 488, 33000, 0, null, 0, Float.NaN, null);
        o.at(331000);
        is("without knowing where to: straight on", near(o, 37.389084, -109.063558, 5), true);
        is("but only for 20 minutes", o.limitMs, Onward.STRAIGHT_MS);
        double lat, lon;
        o.at(Onward.STRAIGHT_MS); lat = o.lat; lon = o.lon; o.at(3 * Onward.STRAIGHT_MS);
        is("and then it stays", near(o, lat, lon, 0.01), true);
        is("low down not for as long", new Onward(37, -77, 90, 110, 3500, 0, null, 0, Float.NaN, null).limitMs, Onward.LOW_MS);

        // Over the edge of the map, pointed the wrong way at first, and never far in one step.
        o = new Onward(sfo.lat, sfo.lon, 120, 470, 35000, 0, hnd, 0, Float.NaN, null);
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
        o = new Onward(31.462463, -81.208406, 206.9, 267, 5700, 0, airports.find("KSSI"), 570000, Float.NaN, null);
        o.at(285000);
        is("half way there after half of the time", Math.abs(Geo.km(o.lat, o.lon, airports.find("KSSI").lat, airports.find("KSSI").lon) - Geo.km(31.462463, -81.208406, airports.find("KSSI").lat, airports.find("KSSI").lon) / 2) < 2, true);

        // Into Denver from the southwest, landing to the south: around by the north.
        o = new Onward(36.904426, -109.776107, 49.5, 488, 33000, 0, den, 0, 181, null);
        double north = -90;
        for (long t = 0; t <= o.limitMs; t += 10000) { o.at(t); north = Math.max(north, o.lat); }
        is("lines up north of the field", north > den.lat + 0.12 && north < den.lat + 0.5, true);
        is("and ends there", near(o, den.lat, den.lon, 0.5), true);
        o = new Onward(36.904426, -109.776107, 49.5, 488, 33000, 0, den, 0, 1, null);
        north = -90;
        for (long t = 0; t <= o.limitMs; t += 10000) { o.at(t); north = Math.max(north, o.lat); }
        is("landing to the north it never goes there", north < den.lat + 0.02, true);
        for (int from = 0; from < 360; from += 15) for (int run = 0; run < 360; run += 15) {
            double c = Math.toRadians(from);
            o = new Onward(den.lat + 0.6 * Math.cos(c), den.lon + 0.8 * Math.sin(c), from + 90, 300, 15000, 0, den, 0, run, null);
            if (o.limitMs > 45 * 60000) { failed++; System.out.println("WRONG circles for " + o.limitMs / 60000 + " min from " + from + " to " + run); }
            o.at(o.limitMs);
            if (!near(o, den.lat, den.lon, 0.5)) { failed++; System.out.println("WRONG doesn't get there from " + from + " to " + run); }
        }

        // The way an earlier flight took, with a corner in it.
        float[] way = {32.73f, -117.19f, 35, -112, 39, -107, 39.86f, -104.67f};
        o = new Onward(35.05, -112, Geo.bearing(35, -112, 39, -107), 450, 33000, 0, den, 0, Float.NaN, way);
        o.at(20 * 60000);
        double off = 90;
        for (double f = 0; f <= 1; f += 0.01) off = Math.min(off, Geo.km(o.lat, o.lon, 35 + 4 * f, -112 + 5 * f));
        is("along an earlier flight's way", off < 6, true);
        o = new Onward(35.05, -112, Geo.bearing(35, -112, 39, -107) + 180, 450, 33000, 0, den, 0, Float.NaN, way);
        o.at(600000);
        is("not when it flies the other way", o.lat < 35, true);
        o = new Onward(38, -112, 90, 450, 33000, 0, den, 0, Float.NaN, way);
        o.at(600000);
        is("nor from far beside it", o.lat > 37.8 && o.lon > -111, true);
        // Across the date line.
        o = new Onward(45, 179, 90, 480, 35000, 0, sfo, 0, Float.NaN, new float[] {40, 160, 45, 178, 45, -170, 37.6f, -122.4f});
        lat = o.lat; lon = o.lon; most = 0;
        for (long t = 0; t <= o.limitMs; t += 10000) { o.at(t); most = Math.max(most, Geo.km(lat, lon, o.lat, o.lon)); lat = o.lat; lon = o.lon; }
        is("over the date line without a jump", most < 6, true);
        o.at(o.limitMs);
        is("to San Francisco", near(o, sfo.lat, sfo.lon, 0.5), true);

        // What is kept of a flight.
        java.util.List<Track.Fix> path = new java.util.ArrayList<>();
        Airports.Airport san = airports.find("KSAN");
        for (int i = 0; i <= 600; i++) { double f = i / 600.0; path.add(new Track.Fix(i * 10, san.lat + f * (den.lat - san.lat) + 0.8 * Math.sin(3 * f * Math.PI), san.lon + f * (den.lon - san.lon), 30000)); }
        float[] kept = Ways.thin(san, den, path);
        is("few points of a flight", kept != null && kept.length <= 2 * Ways.POINTS && kept.length > 10, true);
        is("nothing of half a flight", Ways.thin(san, den, path.subList(0, 300)) == null, true);
        is("nothing with a hole in it", Ways.thin(san, den, cut(path, 200, 350)) == null, true);
        is("nothing between other airports", Ways.thin(san, sfo, path) == null, true);

        // Runways, as aviationweather.gov lists them.
        String two = "[{\"icaoId\":\"KSSI\",\"runways\":[{\"id\":\"04/22\",\"dimension\":\"5584x100\",\"alignment\":36},{\"id\":\"16/34\",\"dimension\":\"3313x75\",\"alignment\":154},{\"id\":\"H1\",\"dimension\":\"50x50\",\"alignment\":null}]}]";
        float[] runs = Runways.read(two);
        is("only the long runway", runs.length, 1);
        is("into the wind", Runways.into(runs, 200, 10), 216f);
        is("the other way round", Runways.into(runs, 50, 10), 36f);
        is("too little wind", Float.isNaN(Runways.into(runs, 50, 2)), true);
        is("wind from anywhere", Float.isNaN(Runways.into(runs, Float.NaN, 12)), true);
        is("no airport", Runways.read("[]").length, 0);
        is("short ones where there is nothing else", Runways.read(two.replace("5584x100", "3000x60")).length, 2);
        float[] many = {90, 91, 181, 181, 181, 181};
        is("Denver with a wind from 190 at 10", Runways.into(many, 190, 10), 181f);
        is("a strong wind across them", Runways.into(many, 270, 25) >= 270, true);
        is("none known", Float.isNaN(Runways.into(new float[0], 270, 25)), true);
        System.out.println(failed == 0 ? "all right" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }
}
