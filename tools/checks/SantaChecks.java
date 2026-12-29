package com.flightframe;

import java.util.Calendar;
import java.util.TimeZone;

/** Tries out Santa's way around the world: at every place just after midnight there. */
public class SantaChecks {
    private static int failed;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static long utc(int y, int m, int d, int h) { Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC")); c.clear(); c.set(y, m - 1, d, h, 0); return c.getTimeInMillis(); }

    public static void main(String[] args) {
        long eve = utc(2027, 12, 24, 0), H = 3600000;
        is("in July", Santa.eve(utc(2027, 7, 4, 12)), eve);
        is("on the day", Santa.eve(eve + 20 * H), eve);
        is("still on the 25th", Santa.eve(eve + 40 * H), eve);
        is("after Christmas", Santa.eve(utc(2026, 12, 29, 12)), eve);
        is("in January", Santa.eve(utc(2027, 1, 1, 1)), eve);
        Object[][] homes = {{"America/New_York", 37.55, -77.45}, {"Europe/London", 51.5, -0.1}, {"Asia/Kolkata", 28.6, 77.2}, {"Pacific/Auckland", -36.85, 174.76}, {"Pacific/Kiritimati", 1.87, -157.4}, {"Pacific/Honolulu", 21.3, -157.9}, {"America/St_Johns", 47.5, -52.7}, {"Australia/Lord_Howe", -31.5, 159.1}};
        for (Object[] o : homes) {
            TimeZone zone = TimeZone.getTimeZone((String) o[0]);
            Santa s = new Santa(eve, (Double) o[1], (Double) o[2], true, zone);
            Calendar c = Calendar.getInstance(zone);
            c.setTimeInMillis(s.home.at);
            is("at home in the first hour of the 25th: " + o[0], c.get(Calendar.DATE) + " " + c.get(Calendar.HOUR_OF_DAY), "25 0");
            boolean onward = true, near = true;
            for (int i = 1; i < s.stops.size(); i++) { onward &= s.stops.get(i).at > s.stops.get(i - 1).at; near &= Math.abs(s.stops.get(i).x - s.stops.get(i - 1).x) <= 0.5; }
            double[] at = s.at(s.home.at);
            is("in order, and over the house then", onward + " " + near + " " + (Geo.km(Geo.lat(at[1]), Geo.lon(at[0]), (Double) o[1], (Double) o[2]) < 1), "true true true");
            double jump = 0;
            for (long t = s.from; t < s.until; t += 5000) { double[] a = s.at(t), b = s.at(t + 5000); double dx = Math.abs(a[0] - b[0]); jump = Math.max(jump, Math.hypot(Math.min(dx, 1 - dx), a[1] - b[1])); }
            is("without jumps", jump < 0.012, true);
        }
        Santa s = new Santa(eve, 0, 0, false, TimeZone.getTimeZone("UTC"));
        is("not before, not after", s.on(eve - H) + " " + s.on(eve + 12 * H) + " " + s.on(eve + 40 * H), "false true false");
        is("all presents in the end", s.presents(s.from) + " " + s.presents(s.until), "0 " + Math.round(Santa.PRESENTS));
        System.out.println(failed == 0 ? "all right" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }
}
