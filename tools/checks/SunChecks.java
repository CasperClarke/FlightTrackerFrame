package com.flightframe;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/** Tries out when the screen is dim: sunset and sunrise against published times. */
public class SunChecks {
    private static int bad;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) bad++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static boolean down(String zone, String day, String time, double lat, double lon, int plusMinutes) {
        Sun s = new Sun();
        s.set(LocalDate.parse(day).atTime(LocalTime.parse(time)).atZone(ZoneId.of(zone)).toInstant().toEpochMilli() + plusMinutes * 60000L);
        return s.down(lat, lon);
    }

    /** The sun comes up at rises and goes down at sets, to within 5 minutes. */
    private static void day(String what, String zone, String day, String rises, String sets, double lat, double lon) {
        is(what, down(zone, day, rises, lat, lon, -5) + " " + down(zone, day, rises, lat, lon, 5) + " " + down(zone, day, sets, lat, lon, -5) + " " + down(zone, day, sets, lat, lon, 5), "true false false true");
    }

    private static boolean sets(String day, double lat) {
        Sun s = new Sun();
        s.set(LocalDate.parse(day).atTime(12, 0).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli());
        return s.sets(lat);
    }

    public static void main(String[] args) {
        day("Chicago in June", "America/Chicago", "2026-06-21", "05:16", "20:29", 41.88, -87.63);
        day("Chicago in December", "America/Chicago", "2026-12-21", "07:15", "16:23", 41.88, -87.63);
        day("Sydney in December", "Australia/Sydney", "2026-12-21", "05:41", "20:05", -33.87, 151.21);
        is("sets in Richmond", sets("2026-06-21", 37.5) + " " + sets("2026-12-21", 37.5), "true true");
        is("not in Troms\u00f8 in summer or winter", sets("2026-06-21", 69.65) + " " + sets("2026-12-21", 69.65) + " " + sets("2026-03-21", 69.65), "false false true");
        System.out.println(bad == 0 ? "All right." : bad + " wrong.");
        if (bad > 0) System.exit(1);
    }
}
