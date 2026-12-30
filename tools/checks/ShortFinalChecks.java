package com.flightframe;

import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Checks of when an aircraft that goes quiet counts as landed, and where. See README.md for how to run it. */
public final class ShortFinalChecks {
    private static int failed;
    private static Airports airports;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    /** km short of the field, so many feet above it, flying this course towards it. */
    private static Plane plane(String callsign, Airports.Airport a, double km, double high, double course, double climb, long at) {
        Plane p = new Plane();
        p.hex = "a1b2c3";
        p.callsign = callsign;
        double r = Math.toRadians(course);
        p.lat = a.lat - km / 111.2 * Math.cos(r);
        p.lon = a.lon - km / 111.2 * Math.sin(r) / Math.cos(Math.toRadians(a.lat));
        p.altFt = (float) (a.elevation + high);
        p.trackDeg = (float) course; p.speedKt = 140; p.climbFpm = (float) climb;
        p.fixAt = at;
        return p;
    }

    private static Plane ground(Airports.Airport a, long at) {
        Plane p = plane("UAL1722", a, 0, 0, 230, 0, at);
        p.ground = true; p.altFt = 0; p.speedKt = 20;
        return p;
    }

    private static String at(Plane p) {
        Airports.Airport a = Stage.shortFinal(p, airports, null);
        return a == null ? "-" : a.shown();
    }

    private static Airports.Airport named(String code) { return airports.named(code, 37.4, -77.5); }

    /** Quiet from its last report on: what it is taken to be so many seconds later. */
    private static Plane quiet(Plane last, int seconds) {
        last.update(last, last.fixAt);
        Airports.Airport a = Stage.shortFinal(last, airports, null);
        if (a != null) last.approaching(a);
        long now = last.fixAt + seconds * 1000L;
        if (last.due(now)) last.touchDown(now);
        return last;
    }

    public static void main(String[] args) throws Exception {
        airports = new Airports(new FileInputStream("assets/airports.txt"));

        // UA1722 on 29 December 2026: last heard at 300 feet, never on the ground.
        Airports.Airport orf = named("ORF");
        Plane p = quiet(plane("UAL1722", orf, 1.6, 300, 230, -750, 100000), 30);
        is("UA1722: not yet after 30 seconds", p.ground, false);
        p.settle(140000);
        is("and not drawn beyond the field", Geo.km(p.showLat, p.showLon, orf.lat, orf.lon) < 0.3, true);
        p = quiet(plane("UAL1722", orf, 1.6, 300, 230, -750, 100000), 50);
        is("then it has landed", p.ground + " " + p.field.shown(), "true ORF");
        is("about when it got there", p.downAt > 110000 && p.downAt < 130000, true);
        p.settle(170000);
        is("and stands at the field", Geo.km(p.showLat, p.showLon, orf.lat, orf.lon) < 0.05, true);

        Plane again = plane("UAL1722", orf, 1.6, 300, 230, -750, 100900);
        p.update(again, 151000);
        is("the same report repeated doesn't lift it off", p.ground, true);
        p.update(plane("UAL1722", orf, 1, 1400, 230, 1900, 160000), 161000);
        is("a go-around does", p.ground + " " + p.downAt + " " + p.field, "false 0 null");
        p = quiet(plane("UAL1722", orf, 1.6, 300, 230, -750, 100000), 50);
        p.update(ground(orf, 150000), 151000);
        is("heard on the ground after all", p.ground + " " + p.downAt, "true 0");

        for (String code : new String[] {"DEN", "ATL", "DFW", "SEA", "ABQ", "FCI"}) {
            Airports.Airport a = named(code);
            p = quiet(plane(code.equals("FCI") ? "N565AB" : "DAL1", a, 2, 350, a.lat > 45 ? 164 : 90, -700, 100000), 60);
            Route r = Route.work(new ArrayList<Track.Fix>(), p.callsign, null, null, airports, p.ground, p.altFt, p.climbFpm, p.trackDeg, p.speedKt, p.lat, p.lon, 0);
            if (p.downAt > 0) r.downAt(p.field, 1798574400);
            is(code + ", " + a.elevation + " feet up: named on the card, with the time", (r.to == null ? "-" : r.to.shown()) + " " + r.kind + " " + r.note(t -> "3:00 PM"), code + " 2 Landed 3:00 PM");
        }

        is("too far out", at(plane("UAL1722", orf, 9, 1550, 230, -750, 0)), "-");
        is("too high", at(plane("UAL1722", orf, 4, 1500, 230, -750, 0)), "-");
        is("flying away from it", at(plane("UAL1722", orf, -3, 500, 230, -750, 0)), "-");
        is("passing beside it", at(plane("N1234", named("FCI"), 4, 600, 90, -500, 0)).equals("FCI") + " " + at(turned(plane("N1234", named("FCI"), 4, 600, 90, -500, 0), 60)), "true -");
        is("level over a small strip", at(plane("N1234", named("FCI"), 3, 700, 90, 0, 0)), "-");
        is("climbing out", at(plane("UAL1722", orf, 2, 400, 230, 1500, 0)), "-");

        // Approaches to every larger airport and many small ones: the wrong field would be drawn, and kept as the last landing.
        Random chance = new Random(1);
        List<Airports.Airport> all = new ArrayList<>();
        try (java.util.Scanner in = new java.util.Scanner(new FileInputStream("assets/airports.txt"), "UTF-8")) {
            while (in.hasNextLine()) {
                String[] f = in.nextLine().split("\t");
                Airports.Airport a = f.length > 1 && (!f[0].equals("S") || chance.nextInt(10) == 0) ? airports.find(f[1]) : null;
                if (a != null) all.add(a);
            }
        }
        for (boolean liner : new boolean[] {true, false}) for (int km = 1; km <= 12; km += km < 6 ? 1 : 3) {
            int right = 0, wrong = 0, none = 0;
            for (Airports.Airport a : all) {
                if (liner && a.small()) continue;
                Plane q = plane(liner ? "DAL1" : "N1234", a, km, 172 * km * (0.85 + 0.3 * chance.nextDouble()) + 500 * chance.nextDouble() - 250, 360 * chance.nextDouble(), -700, 0);
                q.lat += (chance.nextDouble() - 0.5) * 0.014;  // The runway needn't lead through the middle of the field.
                q.trackDeg += 6 * chance.nextDouble() - 3;
                Airports.Airport b = Stage.shortFinal(q, airports, null);
                if (b == null) none++; else if (b.code.equals(a.code)) right++; else wrong++;
            }
            double n = right + wrong + none;
            is(String.format(java.util.Locale.US, "%s %d km out: %.0f%% right, %.2f%% wrong, else the 6 minutes", liner ? "airliners" : "others", km, 100 * right / n, 100 * wrong / n), wrong / n < 0.01, true);
        }
        // Lost among the mountains, as adsb.lol told it on 30 December 2026.
        is("RKJ16, 7,400 feet above Eagle, level and pointed past it", lost("RKJ16", 39.8664, -106.8538, 13950, 128, 25000), "EGE");
        is("SKW3689, 41 km from Sun Valley", lost("SKW3689", 43.1975, -114.0277, 9225, 0, 34000), "SUN");
        is("LXJ578 went to Driggs: not taken for Jackson next door", lost("LXJ578", 43.6865, -111.1614, 7875, -900, 40000), "-");
        is("TCN946, 42 km from Eagle and 10,300 feet above it", lost("TCN946", 40.006577, -106.778809, 16875, -512, 41000), "EGE");
        is("still climbing out of Aspen", lost("N1", 39.35, -106.95, 12000, 2000, 12000), "-");
        is("crossing high above Aspen", lost("UAL1", 39.25, -106.9, 34000, 0, 38000), "-");
        // Private, so nobody tells where it goes. Lost over low country.
        is("N565AB, 42 km from St Simons Island, no speed or climb with the last report", low(31.462463, -81.208406, 5700, 206.9, Double.NaN, Double.NaN), "SSI");
        is("the same 68 km out", low(31.673035, -81.083625, 7000, 206.9, 263, -2112), "SSI");
        is("pointed at nothing", low(31.462463, -81.208406, 5700, 160, 267, 0), "-");
        is("between two", low(31.462463, -81.208406, 5700, 215, 267, 0), "-");
        is("level all the way", lost("N1", 39.45, -106.9, 13500, 0, 14000), "-");
        for (int km = 10; km <= 40; km += 10) {
            int right = 0, wrong = 0, none = 0;
            for (Airports.Airport a : all) {
                if (a.elevation < 4500 || a.small()) continue;
                for (int turn = 0; turn < 360; turn += 45) {
                    Plane q = plane("DAL1", a, km, Math.min(8000, 172 * km + 2000), turn, -900, 0);
                    Airports.Airport b = Stage.valley(q, airports, null, 35000);
                    if (b == null) none++; else if (b.code.equals(a.code)) right++; else wrong++;
                }
            }
            double n = right + wrong + none;
            is(String.format(java.util.Locale.US, "high fields, lost %d km out: %.0f%% right, %.1f%% wrong, else a lost signal", km, 100 * right / n, 100 * wrong / n), wrong / n < 0.2, true);
        }
        // Heights the list lacks.
        is("a strip without a height beside others that lie high", height(38.4871, -110.9138) > 4000, true);
        is("one by the sea", height(6.1624, 73.2875), 0);

        System.out.println(failed == 0 ? "All right." : failed + " wrong.");
        if (failed > 0) System.exit(1);
    }

    private static String lost(String callsign, double lat, double lon, int alt, int climb, int top) {
        Plane p = new Plane();
        p.callsign = callsign; p.category = callsign.startsWith("SKW") ? "A3" : "A2"; p.lat = lat; p.lon = lon; p.altFt = alt; p.climbFpm = climb; p.trackDeg = 101; p.speedKt = 300;
        Airports.Airport a = Stage.valley(p, airports, null, top);
        return a == null ? "-" : a.shown();
    }

    private static String low(double lat, double lon, int alt, double course, double speed, double climb) {
        Plane p = new Plane();
        p.callsign = p.reg = "N565AB"; p.category = "A2"; p.lat = lat; p.lon = lon; p.altFt = alt; p.climbFpm = (float) climb; p.trackDeg = (float) course; p.speedKt = (float) speed;
        Airports.Airport a = Stage.valley(p, airports, null, 45000);
        return a == null ? "-" : a.shown();
    }

    private static int height(double lat, double lon) { return airports.best(lat, lon, 1, true, (a, km) -> km).elevation; }

    private static Plane turned(Plane p, float by) { p.trackDeg += by; return p; }
}
