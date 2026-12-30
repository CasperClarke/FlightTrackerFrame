package com.flightframe;

import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Checks of where a flight is said to go. See README.md for how to run it. */
public final class FlightChecks {
    private static int failed;
    private static Airports airports;
    private static final double NOW = 1798553400;  // 2026-12-29 14:10 UTC

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static String to(Route r) { return r.to == null ? "-" : r.to.code + " " + r.kind; }
    private static String missed(Route r) { return r.missed == null ? "-" : r.missed.code; }

    /** A flight from one airport towards another, seen from the ground up unless late. share: how far it has come. */
    private static List<Track.Fix> path(String from, String to, double share) {
        Airports.Airport a = airports.find(from), b = airports.find(to);
        List<Track.Fix> out = new ArrayList<>();
        out.add(new Track.Fix(NOW - 7200, a.lat, a.lon, 0));
        for (int i = 1; i <= 50; i++) {
            double s = share * i / 50;
            out.add(new Track.Fix(NOW - 7200 + i * 144, a.lat + (b.lat - a.lat) * s, a.lon + (b.lon - a.lon) * s, Math.min(35000, 2000 * i)));
        }
        return out;
    }

    private static Route fly(List<Track.Fix> path, History history, String[] table, String from, String to, double share) {
        Airports.Airport a = airports.find(from), b = airports.find(to);
        double lat = a.lat + (b.lat - a.lat) * share, lon = a.lon + (b.lon - a.lon) * share;
        return Route.work(path, "UAL123", history, table, airports, false, 35000, 0, (float) Geo.bearing(lat, lon, b.lat, b.lon), 450, lat, lon, NOW);
    }

    private static String went(String from, String to) { return "{\"departure\":\"" + from + "\",\"destination\":\"" + to + "\",\"flights\":1}"; }

    /** An answer from FreeFlightMap. */
    private static History history(String... usual) throws Exception { return History.read("{\"current\":null,\"usual\":[" + String.join(",", usual) + "]}"); }

    public static void main(String[] args) throws Exception {
        airports = new Airports(new FileInputStream("assets/airports.txt"));
        String[] list = {"KORD", "KDEN"};
        List<Track.Fix> none = Collections.emptyList();
        Route.Clock clock = t -> new java.text.SimpleDateFormat("HH:mm") {{ setTimeZone(java.util.TimeZone.getTimeZone("UTC")); }}.format(new java.util.Date((long) (t * 1000)));

        is("listing fits, takeoff seen", to(fly(path("KORD", "KDEN", .5), null, list, "KORD", "KDEN", .5)), "KDEN 0");
        is("listing fits, takeoff not seen", to(fly(none, null, list, "KORD", "KDEN", .5)), "KDEN 0");
        is("there and back: only the leg it is pointed along", to(fly(none, null, new String[] {"KORD", "KDEN", "KORD"}, "KDEN", "KORD", .5)), "KORD 0");
        is("listed the other way", to(fly(none, null, list, "KDEN", "KORD", .5)), "-");
        is("listed far from here", to(fly(none, null, new String[] {"KATL", "KMIA"}, "KORD", "KDEN", .5)), "-");
        is("left from elsewhere than listed", to(fly(path("KORD", "KDEN", .5), null, new String[] {"KATL", "KDEN"}, "KORD", "KDEN", .5)), "-");

        History h = history(went("KORD", "KDEN"));
        is("yesterday's way is better than the listing", to(fly(path("KORD", "KDEN", .5), h, new String[] {"KORD", "KATL"}, "KORD", "KDEN", .5)), "KDEN 0");
        is("two ways yesterday: the listing decides", to(fly(path("KORD", "KDEN", .5), history(went("KORD", "KDEN"), went("KORD", "KSFO")), list, "KORD", "KDEN", .5)), "KDEN 0");
        is("yesterday's way, takeoff not seen", to(fly(none, h, null, "KORD", "KDEN", .5)), "KDEN 0");
        is("nothing known", to(fly(path("KORD", "KDEN", .5), History.read("{\"latest\":null,\"usual\":[]}"), null, "KORD", "KDEN", .5)), "-");

        // It is halfway at 14:10. About 51 minutes of flying and 18 of lining up are left.
        Route r = fly(path("KORD", "KDEN", .5), h, list, "KORD", "KDEN", .5);
        is("expected landing", r.odd() + " " + r.note(clock), "false Expected 15:20");
        r.delays = "DEN: ground delay";
        is("with a held up airport", r.note(clock), "Expected 15:20 \u00b7 DEN: ground delay");

        Airports.Airport oma = airports.find("KOMA");
        List<Track.Fix> down = path("KORD", "KOMA", 1);
        down.add(new Track.Fix(NOW + 60, oma.lat, oma.lon, 0));
        r = Route.work(down, "UAL123", h, list, airports, true, 0, 0, 0, 0, oma.lat, oma.lon, NOW + 90);
        is("landed elsewhere", to(r) + " " + missed(r) + " " + r.note(clock), "KOMA 2 KDEN This flight usually goes to DEN");
        r = fly(path("KORD", "KATL", .9), null, list, "KORD", "KATL", .9);
        is("strayed", to(r) + " " + r.note(clock), "- Off the usual way to DEN");

        java.util.Map<String, String> d = Flights.arriving("{\"delays\":[{\"airport\":\"SFO\",\"kind\":\"ground-delay\",\"label\":\"Ground delay\",\"detail\":\"avg 3 h 19 min\",\"minutes\":199},"
                + "{\"airport\":\"JFK\",\"kind\":\"departure-delay\",\"label\":\"Departures delayed\",\"detail\":\"31-45 min\",\"minutes\":45}]}");
        is("airport delays", d.toString(), "{SFO=SFO: ground delay, avg 3 h 19 min}");

        Weather.Moment m = Weather.latest("{\"host\":\"https://h\",\"radar\":{\"past\":[{\"time\":1200,\"path\":\"/b\"},{\"time\":600,\"path\":\"/a\"}],\"nowcast\":[{\"time\":1800,\"path\":\"/n\"}]}}", false);
        is("newest radar, not the forecast", m.url(256, 5, 8, 11, false), "https://h/b/256/5/8/11/2/1_1.png");
        is("weather goes after half an hour", Weather.old(m, 1200000 + 29 * 60000) + " " + Weather.old(m, 1200000 + 31 * 60000), "false true");
        System.out.println(failed == 0 ? "All good" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }
}
