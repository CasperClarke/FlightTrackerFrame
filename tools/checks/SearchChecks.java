package com.flightframe;

import java.io.FileInputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Checks of what a typed flight number means, and of when a chosen flight is looked for. See README.md for how to run it. */
public final class SearchChecks {
    private static int failed;
    private static final long H = 3600000, NOW = 1798566360000L;  // 2026-12-29 17:46 UTC, 12:46 PM in New York
    private static final Route.Clock CLOCK = t -> new java.text.SimpleDateFormat("h:mm a", Locale.US).format(new java.util.Date((long) (t * 1000)));

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static String operated(Livery.Book book, String typed) {
        FlightSearch.Operated o = FlightSearch.operated(typed, book);
        return o == null ? "-" : o.callers + " " + o.name + " " + o.from + " " + o.to;
    }

    private static String read(Livery.Book book, String typed) {
        FlightSearch.Asked a = FlightSearch.read(typed, book);
        return a == null ? "-" : !a.tail.isEmpty() ? "tail " + a.tail : a.number() + " " + a.name;
    }

    private static String utc(long t) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("d HH:mm", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(t));
    }

    private static Plane plane(String call, String alt) {
        Plane p = new Plane();
        p.hex = "a1b2c3"; p.reg = "N301DN"; p.callsign = call;
        p.lat = 40; p.lon = -80; p.speedKt = 400;
        p.ground = alt.equals("\"ground\"");
        p.altFt = p.ground ? 0 : Float.parseFloat(alt);
        return p;
    }

    /** First heard high up, its departure isn't known: Fiji 810 had left Nadi two minutes before it came to Los Angeles. */
    private static void left() throws Exception {
        Airports all; try (FileInputStream in = new FileInputStream("assets/airports.txt")) { all = new Airports(in); }
        double lat = 31, lon = -122.5, t = NOW / 1000.0; Airports.Airport lax = all.find("KLAX");
        List<Track.Fix> path = Arrays.asList(new Track.Fix(t - 120, lat - 0.2, lon - 0.2, 39900), new Track.Fix(t - 60, lat - 0.1, lon - 0.1, 39900), new Track.Fix(t, lat, lon, 39900));
        Route r = Route.work(path, "FJI810", null, new String[] {"NFFN", "KLAX"}, all, false, 39900, 0, (float) Geo.bearing(lat, lon, lax.lat, lax.lon), 480, "A332", lat, lon, t);
        is("where a plane heard late comes from", r.from == null ? "-" : r.from.shown() + " " + r.to.shown(), "NAN LAX");
        is("but not when it left", r.tookOff, 0.0);
    }

    /** Avianca 529 to San Salvador, just off the runway in Los Angeles: eight hours to go went down to five within 90 seconds. */
    private static void climbs() throws Exception {
        Airports all; try (FileInputStream in = new FileInputStream("assets/airports.txt")) { all = new Airports(in); }
        StringBuilder said = new StringBuilder();
        for (float knots : new float[] {150, 180, 220, 249, 260, 330}) {
            Plane p = plane("AVA529", "3000"); p.type = "A320"; p.speedKt = knots; p.lat = p.showLat = 33.93; p.lon = p.showLon = -118.5;
            said.append(Math.round(Route.due(p, all.find("KLAX"), all.find("MSLP"), 0) / 360) / 10.0).append(' ');
        }
        is("hours to go while a jet climbs", said, "5.0 5.0 5.0 5.0 5.0 5.0 ");
    }

    /** On a stop of the world tour the card told From and To, and lost both as soon as the aircraft turned or came below 10,000 feet. */
    private static void stays() throws Exception {
        Airports all; try (FileInputStream in = new FileInputStream("assets/airports.txt")) { all = new Airports(in); }
        Airports.Airport lax = all.find("KLAX");
        Plane p = plane("FJI810", "39900"); p.type = "A332"; p.climbFpm = 0;
        Route.Known known = new Route.Known();
        StringBuilder said = new StringBuilder();
        // North of the destination or south of it, in km; altitude, climb, and how far it points away from there.
        double[][] at = {{600, 39900, 0, 0}, {300, 30000, -1500, 50}, {120, 9500, -1500, 0}, {50, 12000, -900, 80}, {0, 0, 0, 0}};
        for (double[] a : at) {
            p.lat = p.showLat = lax.lat - a[0] / 111.2; p.lon = p.showLon = lax.lon - a[0] / 200;
            p.altFt = (float) a[1]; p.climbFpm = (float) a[2]; p.ground = a[1] == 0; p.trackDeg = (float) ((Geo.bearing(p.lat, p.lon, lax.lat, lax.lon) + a[3]) % 360);
            Route r = again(known, p, all);
            said.append(r.from == null || r.to == null ? "-" : r.from.shown() + " " + r.to.shown() + (r.kind == Route.LANDED ? " landed" : "")).append(", ");
        }
        is("From and To stay until it has landed", said, "NAN LAX, NAN LAX, NAN LAX, NAN LAX, NAN LAX landed, ");

        p.ground = false; p.altFt = 39900; p.lat = p.showLat = lax.lat - 600 / 111.2; p.lon = p.showLon = lax.lon - 3; p.trackDeg = (float) Geo.bearing(p.lat, p.lon, lax.lat, lax.lon);
        known = new Route.Known();
        String before = again(known, p, all).to.shown();
        p.lat = p.showLat = lax.lat - 1500 / 111.2; p.trackDeg = 180;
        is("but not for one that flies away", before + " " + again(known, p, all).to, "LAX null");
        p.lat = p.showLat = lax.lat - 600 / 111.2; p.trackDeg = (float) Geo.bearing(p.lat, p.lon, lax.lat, lax.lon);
        again(known, p, all);
        p.callsign = "FJI811"; p.altFt = 9000;
        is("nor for the next flight", again(known, p, all).to, null);
    }

    private static Route again(Route.Known known, Plane p, Airports all) {
        Route r = Route.work(java.util.Collections.<Track.Fix>emptyList(), p.callsign, null, new String[] {"NFFN", "KLAX"}, all, p.ground, p.altFt, p.climbFpm, p.trackDeg, p.speedKt, p.type, p.showLat, p.showLon, NOW / 1000.0);
        known.keep(r, p, all, NOW / 1000.0);
        return r;
    }

    public static void main(String[] args) throws Exception {
        left();
        stays();
        climbs();
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        Locale.setDefault(Locale.US);
        Livery.Book book = new Livery.Book(new FileInputStream("assets/liveries.txt"));

        String[][] typed = {
            {"AA123", "AA123 American Airlines"}, {"aa 0123", "AA123 American Airlines"}, {"DL-456", "DL456 Delta Air Lines"}, {"Delta 456", "DL456 Delta Air Lines"},
            {"delta456", "DL456 Delta Air Lines"}, {"DAL456", "DL456 Delta Air Lines"}, {"United 1", "UA1 United Airlines"}, {"american airlines 9", "AA9 American Airlines"},
            {"Southwest 1234", "WN1234 Southwest Airlines"}, {"jetblue 20", "B620 Jetblue"}, {"B6 20", "B620 Jetblue"}, {"LH 400", "LH400 Lufthansa"}, {"G4 12", "G412 Allegiant"}, {"KE 1", "KE1 Korean Air"}, {"British Airways 178", "BA178 British Airways"},
            {"N565AB", "tail N565AB"}, {"n1", "tail N1"}, {"N123", "tail N123"}, {"G-XLEA", "tail G-XLEA"}, {"D-CRSM", "tail D-CRSM"}, {"JA8089", "tail JA8089"},
            {"HL7612", "tail HL7612"}, {"VH-OQA", "tail VH-OQA"}, {"XQ 31", "XQ31 Sunexpress"}, {"ZQ 31", "ZQ31 "}, {"hello", "-"}, {"", "-"}, {"123", "-"}, {"Delta", "-"}};
        for (String[] t : typed) is("\"" + t[0] + "\"", read(book, t[0]), t[1]);
        List<String> aa = book.callers("AA");
        is("American itself comes first", aa.get(0), "AAL");
        is("then those that fly only for it", aa.contains("ENY") && !aa.contains("SKW"), true);
        is("SkyWest may fly for it", book.sharers("AA").contains("SKW"), true);
        is("but not for Lufthansa", book.sharers("LH"), "[]");

        // Leaves Los Angeles at 8:05 PM there every day.
        long today = Trip.midnight(NOW), left = 1798517100000L;  // 04:05 UTC on the 29th
        Trip t = Trip.on("DL1", Arrays.asList("DAL1", "SKW1"), today, left, -118.4);
        is("tonight's, on that airport's day", utc(t.from) + " to " + utc(t.until), "30 00:05 to 30 20:05");
        is("yesterday's isn't it", t.early((left + 1000) / 1000.0), true);
        is("a little early still is", t.early((t.from - H) / 1000.0), false);
        is("not looked for yet", t.open(NOW), false);
        is("on its day it is", t.open(t.from + H), true);
        is("when it usually takes off", utc(t.leaves()) + " | " + t.state(NOW, true, CLOCK) + " | " + t.state(NOW, false, CLOCK), "30 04:05 | Last left 11:05 PM | Last took off at 11:05 PM");
        is("long past that, it says nothing", t.state(t.leaves() + H, true, CLOCK), "Not up yet");
        is("a bit later the next day", t.heard(left + 20 * 60000) + " " + utc(t.leaves()) + " " + utc(t.from), "true 30 04:25 30 00:25");
        is("now two days agree", t.state(NOW, true, CLOCK) + " | " + t.state(NOW, false, CLOCK), "Usually 11:25 PM | Usually takes off 11:25 PM");
        is("the same again is nothing new", t.heard(left + 20 * 60000) + " " + t.heard(t.from + H), "false false");
        is("at quite another time: no longer told", t.heard(left - 5 * H) + " " + t.leaves() + " " + t.state(NOW, true, CLOCK), "true 0 Not up yet");
        is("both times are looked for", utc(t.from) + " to " + utc(t.until), "29 19:05 to 30 20:27");
        is("and it stays that way", t.heard(left) + " " + Trip.unpack(t.pack()).leaves(), "false 0");
        is("a number with several flights a day", Trip.on("DL1", Arrays.asList("DAL1"), today, left, -118.4, false).leaves(), 0);
        t = Trip.on("DL1", Arrays.asList("DAL1"), Trip.tomorrow(NOW), 0, Double.NaN);
        is("heard for the first time", t.heard(left) + " " + utc(t.leaves()) + " " + t.state(NOW, true, CLOCK) + " | " + t.state(NOW, false, CLOCK), "true 31 04:05 Tomorrow ~11:05 PM | Tomorrow, last left 11:05 PM");
        t = Trip.on("DL1", Arrays.asList("DAL1"), Trip.tomorrow(NOW), 0, Double.NaN);
        is("time not known: the whole day", utc(t.from) + " to " + utc(t.until), "30 04:00 to 31 11:00");
        is("in the list on the map", t.state(NOW, true, CLOCK), "Tomorrow");
        Trip friday = Trip.on("DL1", Arrays.asList("DAL1"), Trip.plus(NOW, 3), 0, Double.NaN);
        is("later this week", friday.state(NOW, true, CLOCK) + " | " + friday.state(NOW, false, CLOCK), "Friday | Fri, Jan 1");
        is("over the new year", utc(Trip.plus(NOW, 3)), "1 05:00");
        is("never seen", t.state(t.until + 1, true, CLOCK) + " " + t.over(t.until + 11 * H) + " " + t.over(t.until + 13 * H), "Not seen false true");

        long day = t.from + 10 * H;
        is("before it leaves", t.state(day, false, CLOCK), "Today, not in the air yet");
        t.sighted(plane("DAL1", "\"ground\""), day);
        is("at the gate it hasn't flown", t.first + " " + t.reg, "0 N301DN");
        Plane odd = plane("DAL1", "500");
        odd.speedKt = Float.NaN;
        t.sighted(odd, day); t.sighted(plane("DAL1", "\"ground\""), day);
        is("one odd report isn't a takeoff", t.first, 0);
        Plane up = plane("DAL1", "35000");
        t.sighted(up, day + H);
        up.fixAt += 8000;
        t.sighted(up, day + H + 8000);
        is("two at flying speed are", t.first, day + H);
        is("seen, then out of sight", t.state(day + 3 * H, true, CLOCK), "Last seen 10:00 AM");
        is("over the ocean it is still looked for", t.open(t.seen + 11 * H) + " " + t.open(t.until + 12 * H), "true false");
        Trip u = Trip.unpack(t.pack());
        is("kept over a restart", u.pack(), t.pack());
        is("and nothing else is", Trip.unpack("") + " " + Trip.unpack("a|b") + " " + Trip.unpack(t.pack().replace("|" + t.day + "|", "|x|")), "null null null");
        t.landed = day + 4 * H;
        is("stays for the rest of the day", t.over(Trip.tomorrow(t.landed) - 1), false);
        is("and goes the day after", t.over(Trip.tomorrow(t.landed) + 1), true);
        t.landed = Trip.tomorrow(day) - H;
        is("landed just before midnight: there in the morning", t.over(t.landed + 5 * H), false);

        Plane p = plane("DAL1", "35000");
        t.forget(p.hex, day);
        Trip next = Trip.now("DL1", p, NOW);
        next.sighted(up, NOW); next.forget("a1b2c3", NOW); up.fixAt += 60000; next.sighted(up, NOW + H);
        is("nor does it count for the next one", next.first, 0);
        is("an earlier flight isn't taken again", t.first + " " + t.ruledOut(p, day + 1000), "0 true");
        is("until it has landed", t.ruledOut(plane("DAL1", "\"ground\""), day + 2000) + " " + t.ruledOut(p, day + 3000), "true false");
        Trip now = Trip.now("DL1", p, NOW);
        is("chosen in the air: that aircraft", now.open(NOW) + " " + now.reg + " " + now.early(1), "true N301DN false");
        is("who operates it", operated(book, "british airways jfk lhr") + ", " + operated(book, "BA KJFK-EGLL") + ", " + operated(book, "Air Canada RIC to YYZ"), book.callers("BA") + " British Airways JFK LHR, " + book.callers("BA") + " British Airways KJFK EGLL, " + book.callers("AC") + " Air Canada RIC YYZ");
        is("regional ones by their own name", operated(book, "skywest airlines lax den") + ", " + operated(book, "RPA DCA RIC") + ", " + operated(book, "Iberia Express MAD LPA") + ", " + operated(book, "Air Wisconsin ORD RIC"),
                "[SKW] SkyWest LAX DEN, [RPA] Republic DCA RIC, [IBS] Iberia Express MAD LPA, [AWI] Air Wisconsin ORD RIC");
        is("needs a name and two airports", operated(book, "British Airways") + operated(book, "AA6780") + operated(book, ""), "---");
        is("an unknown airline", operated(book, "ZZZ JFK LHR"), "[]  JFK LHR");
        System.out.println(failed == 0 ? "all right" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }
}
