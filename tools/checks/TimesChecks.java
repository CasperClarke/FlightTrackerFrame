package com.flightframe;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Locale;
import java.util.TimeZone;

/** Tries out the clocks of places and how times are written with them. Run it from the folder of the repo: it reads assets/zones.bin. */
public class TimesChecks {
    private static int bad;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) bad++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static long utc(String s) { return Instant.parse(s + ":00Z").toEpochMilli(); }
    private static Times.Zone id(String s) { Times.Zone z = Times.named(s); if (z == null) is(s, "missing", "there"); return z; }
    private static String both(String at, String place, String here) { return Times.both(utc(at), id(place), id(here), false); }
    private static String name(double lat, double lon, String at) { Times.Zone z = Times.at(lat, lon); return z == null ? "none" : z.name(utc(at)); }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.US);
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"));
        is("without the file: not known", Times.at(37.5, -77.5), null);
        java.lang.reflect.Field map = Times.class.getDeclaredField("map");
        map.setAccessible(true);
        map.set(null, Times.read(ByteBuffer.wrap(Files.readAllBytes(Paths.get("assets/zones.bin")))));

        // Both times, and the day where it is another one.
        is("another zone", both("2026-12-31T02:40", "America/Los_Angeles", "America/New_York"), "6:40 PM PST (9:40 PM EST)");
        is("the same zone", both("2026-12-31T02:40", "America/New_York", "America/New_York"), "9:40 PM EST");
        is("the same clock under another name", both("2026-12-31T02:40", "America/Jamaica", "America/New_York"), "9:40 PM EST");
        is("a day on", both("2026-12-31T07:40", "America/Los_Angeles", "America/New_York"), "11:40 PM PST (Thu 2:40 AM EST)");
        is("a day back", both("2026-12-31T00:10", "Asia/Tokyo", "America/New_York"), "9:10 AM JST (Wed 7:10 PM EST)");
        is("two days apart at most by name", both("2027-01-01T10:30", "Pacific/Kiritimati", "Pacific/Pago_Pago"), "12:30 AM GMT+14 (Thu 11:30 PM SST)");
        is("24 hours", Times.both(utc("2026-12-31T07:40"), id("Europe/Berlin"), id("America/New_York"), true), "08:40 CET (02:40 EST)");
        is("midnight and noon", both("2026-12-31T05:00", "America/New_York", "America/New_York") + " " + both("2026-12-31T17:00", "America/New_York", "America/New_York"), "12:00 AM EST 12:00 PM EST");
        is("a place that isn't known", Times.both(utc("2026-12-31T02:40"), null, id("America/New_York"), false), "9:40 PM EST");

        // The date of the event counts, not today's.
        is("summer", both("2027-07-04T16:00", "America/Los_Angeles", "America/New_York"), "9:00 AM PDT (12:00 PM EDT)");
        is("Arizona in winter", both("2027-01-15T18:00", "America/Phoenix", "America/Denver"), "11:00 AM MST");
        is("Arizona in summer", both("2027-07-15T18:00", "America/Phoenix", "America/Denver"), "11:00 AM MST (12:00 PM MDT)");
        is("before the change", both("2027-03-14T06:59", "America/New_York", "America/New_York"), "1:59 AM EST");
        is("after the change", both("2027-03-14T07:00", "America/New_York", "America/New_York"), "3:00 AM EDT");
        is("weeks between America's change and Europe's", both("2027-03-20T12:00", "Europe/London", "America/New_York"), "12:00 PM GMT (8:00 AM EDT)");
        is("London in summer", both("2027-06-20T12:00", "Europe/London", "America/New_York"), "1:00 PM BST (8:00 AM EDT)");
        is("the south has summer now", both("2027-01-05T12:00", "Australia/Sydney", "America/New_York"), "11:00 PM AEDT (7:00 AM EST)");
        is("no summer time in Mexico since 2022", both("2027-07-05T12:00", "America/Mexico_City", "America/Chicago"), "6:00 AM CST (7:00 AM CDT)");

        // Letters that mean something else to most people.
        is("China", both("2026-12-31T02:40", "Asia/Shanghai", "America/New_York"), "10:40 AM GMT+8 (Wed 9:40 PM EST)");
        is("Cuba", both("2026-12-31T02:40", "America/Havana", "America/Chicago"), "10:40 PM GMT-4 (8:40 PM CST)");
        is("half an hour", both("2026-12-31T02:40", "Asia/Kathmandu", "America/New_York"), "8:25 AM GMT+5:45 (Wed 9:40 PM EST)");
        is("plain", Times.plain(0) + " " + Times.plain(-210) + " " + Times.plain(330), "GMT GMT-3:30 GMT+5:30");

        // Places.
        String w = "2027-01-05T12:00";
        is("Richmond", name(37.505, -77.32, w), "EST");
        is("Van Nuys", name(34.21, -118.49, w), "PST");
        is("Honolulu", name(21.32, -157.92, w), "HST");
        is("Juneau", name(58.35, -134.58, w), "AKST");
        is("Phoenix", name(33.43, -112.01, "2027-07-05T12:00"), "MST");
        is("El Paso and Dallas", name(31.81, -106.38, w) + " " + name(32.9, -97.04, w), "MST CST");
        is("Pensacola, west of the line in Florida", name(30.47, -87.19, w), "CST");
        is("Heathrow", name(51.47, -0.45, w), "GMT");
        is("Saint Thomas", name(18.335, -64.93, w), "AST");
        is("Canaveral, Vandenberg, Starbase", name(28.6, -80.6, w) + " " + name(34.63, -120.61, w) + " " + name(25.997, -97.157, w), "EST PST CST");
        is("a barge off the coast goes by the land", name(33.0, -78.5, w), "EST");
        is("too far out to say", name(32.6, -76.6, w) + " " + name(35, -45, w), "none none");
        is("either side of the date line", name(-16.69, 179.88, w) + " " + name(-16.69, -179.9, w), "GMT+12 GMT+12");
        is("the poles don't break it", name(90, 0, w).length() > 0 && name(-90, 180, w).length() > 0, true);

        // From one time to another.
        String[] s = Times.span(utc("2027-01-02T14:00"), utc("2027-01-02T22:30"), id("America/Puerto_Rico"), id("America/New_York"), false);
        is("a day in port", s[0] + " | " + s[1], "10:00 AM – 6:30 PM AST | 9:00 AM – 5:30 PM EST");
        s = Times.span(utc("2027-01-02T04:30"), utc("2027-01-03T04:30"), id("America/Puerto_Rico"), id("America/New_York"), false);
        is("over midnight, by the day in port", s[0] + " | " + s[1], "12:30 AM – Sun 12:30 AM AST | Fri 11:30 PM – Sat 11:30 PM EST");
        s = Times.span(utc("2027-03-14T05:00"), utc("2027-03-14T22:00"), id("America/New_York"), id("America/New_York"), false);
        is("over the change", s[0] + " | " + s[1], "12:00 AM EST – 6:00 PM EDT | null");

        String[] h = Times.halves("Thu 6:27 AM AST (5:27 AM EST)");
        is("halves", h[0] + "|" + h[1], "Thu 6:27 AM AST|5:27 AM EST");
        is("one half", Times.halves("5:27 AM EST")[1], null);
        System.out.println(bad == 0 ? "all right" : bad + " WRONG");
        System.exit(bad == 0 ? 0 : 1);
    }
}
