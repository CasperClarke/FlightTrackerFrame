package com.flightframe;

import java.io.FileInputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.Locale;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Sails a ship into and out of every berth in the file, both ways round, with the app's own code. Writes where it is and how it points every 15 seconds, for tools/ports/hullway.py. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 23, application = android.app.Application.class)
public class Ways {
    private static final double NEAR = 12;   // km around the berth
    private int wrong, ways, turns;

    private static double off(double a, double b) { return Math.abs(Sea.turn(a, b)); }

    private void is(String who, String what, boolean right) {
        if (!right) { wrong++; System.out.println("\nWRONG " + who + ": " + what); }
    }

    @Test public void ways() throws Exception {
        String repo = System.getProperty("repo");
        Livery.Book book = new Livery.Book(new FileInputStream(repo + "/assets/liveries.txt"));
        Tables.take(book.tables);   // The speeds of single ports.
        Ship.take(book.ships, book.ports, book.hulls);
        Sea sea = new Sea(new FileInputStream(repo + "/assets/coast.bin"), new java.util.ArrayList<String[]>());
        int ports = 0;
        try (PrintStream out = new PrintStream(System.getProperty("out"), "UTF-8")) {
            for (Ship.Port p : Ship.ports) {
                if (!p.berths.isEmpty()) ports++;
                for (Ship.Berth b : p.berths) {
                    if (b.track == null || b.track.length < 2) { is(p.code + " " + p.berths.indexOf(b), "no way in", false); continue; }
                    double[] end = b.track[b.track.length - 1];
                    is(p.code + " " + p.berths.indexOf(b), "the way ends too far from the berth", Geo.km(b.lat, b.lon, end[0], end[1]) < 0.45);
                    is(p.code + " " + p.berths.indexOf(b), "the way begins too near", Geo.km(b.lat, b.lon, b.track[0][0], b.track[0][1]) > 5);
                    if (b.anchor) continue;   // Swings with the wind.
                    for (int round = 0; round < 2; round++) { sail(sea, p, b, (b.course + 180 * round) % 360, true, out); sail(sea, p, b, (b.course + 180 * round) % 360, false, out); }
                }
            }
        }
        System.out.println("\nsay " + ports + " ports with berths, " + ways + " ways, " + turns + " with a turn in a basin");
        Assert.assertEquals(0, wrong);
    }

    private void sail(Sea sea, Ship.Port p, Ship.Berth b, float lies, boolean in, PrintStream out) throws Exception {
        String who = p.code + " " + p.berths.indexOf(b) + (in ? " in " : " out ") + (int) lies;
        double[] far = b.track[0];
        Sea.Way w = in ? Approach.way(sea, far[0], far[1], -1, null, -1, b, lies, p.lat, p.lon) : Approach.way(sea, b.lat, b.lon, lies, b, lies, null, -1, far[0], far[1]);
        ways++;
        Field f = Sea.Way.class.getDeclaredField(in ? "turns2" : "turns");
        f.setAccessible(true);
        if (f.getDouble(w) >= 0) turns++;
        double all = w.length(), step = 1 / (w.hours(Sea.Way.USUAL) * 60) / 4, most = 0;
        double[] was = w.after(in ? Math.max(0, all - NEAR) : 0);
        StringBuilder poses = new StringBuilder();
        for (double k = 0; k <= 1; k += step) {
            double km = w.gone(k);
            if ((in ? all - km : km) > NEAR) continue;
            double[] q = w.after(km);
            most = Math.max(most, off(was[2], q[2]));
            was = q;
            poses.append(String.format(Locale.US, "%.5f,%.5f,%.0f ", q[0], q[1], q[2]));
        }
        out.println(who + "|" + poses.toString().trim());
        is(who, "turns " + (int) most + " degrees in 15 seconds", most < 20);
        is(who, "lies the wrong way round", off(w.after(in ? all : 0)[2], lies) < 1);
        if (all > 9.5) {
            double[] a = w.after(in ? all - 9 : 9), z = w.after(in ? all - 8.8 : 9.2);
            is(who, "doesn't sail bow first out at sea", off(a[2], Geo.bearing(a[0], a[1], z[0], z[1])) < 60);
        }
    }
}
