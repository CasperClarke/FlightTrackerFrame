package com.flightframe;

import android.os.SystemClock;
import android.view.MotionEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import org.junit.Assert;
import org.junit.Test;
import org.robolectric.annotation.Config;

/**
 * A tapping round over everything: empty land and sea, aircraft, ships, ports, airports, launches and every button, at many zooms.
 * Any crash counts, on every thread. Run it with every version: a tap on an empty map once crashed the app, but only with ships switched on.
 */
public class TapTest extends Base {
    private static final double[][] PLACES = {{39, -99}, {31, -45}, {25.77, -80.17}, {19.3, -81.39}, {28.57, -80.6}, {40.64, -73.78}};
    private static final float[] ZOOMS = {2.1f, 3.5f, 5, 6.8f, 8.5f, 10, 11.3f, 12.6f, 14};
    private final List<String> others = Collections.synchronizedList(new ArrayList<>());
    private final Set<String> opened = new TreeSet<>();
    private int steps;

    interface Step { void run() throws Exception; }

    private void safe(String what, Step step) {
        steps++;
        try {
            step.run();
        } catch (Throwable e) {
            bad++;
            System.out.println("WRONG " + what);
            if (bad < 4) e.printStackTrace(System.out);
        }
    }

    private void drag(float x, float y, float dx, float dy) {
        long t = SystemClock.uptimeMillis();
        for (int i = 0; i <= 5; i++) {
            MotionEvent m = MotionEvent.obtain(t, SystemClock.uptimeMillis(), i == 0 ? 0 : i == 5 ? 1 : 2, x + dx * i / 5, y + dy * i / 5, 0);
            root.dispatchTouchEvent(m);
            m.recycle();
            idle(16);
        }
        idle(300);
    }

    /** Lets go of everything and shows this place, with aircraft around it. */
    private void show(double[] at, float zoom) throws Exception {
        a.close();
        tr.stopGuest();
        if (tr.followed != null) tr.stopFollowing(true);
        now.clear();
        for (int i = 0; i < 12; i++) {
            double away = 0.02 * Math.pow(1.6, i);
            now.add(plane(String.format("%06x", 0xa10000 + i), "N" + (100 + i), "UAL" + i, i % 5 == 0 ? "B407" : "A320", "", at[0] + away * Math.sin(i * 2.4), at[1] + away * Math.cos(i * 2.4),
                i < 3 ? 0 : 3000 + 2500 * i, i < 3 ? 12 : 300, i * 30));
        }
        report();
        prefs().setHome(at[0], at[1], "Test");
        prefs().homeZoom = zoom;
        map.goHome(true);
        idle(200);
        frame();
    }

    private void after(String what) {
        safe(what + ", drawn after it", () -> {
            idle(150);
            frame();
            opened.add(tr.open != null ? "airport" : tr.selected != null ? "aircraft" : tr.followed != null ? "followed aircraft" : tr.guest.isEmpty() ? "nothing" : "guest " + tr.guest.charAt(0));
        });
    }

    private void go(boolean ships, int seed) throws Exception { go(ships, true, seed); }

    private void go(boolean ships, boolean planes, int seed) throws Exception {
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> { others.add(t.getName() + ": " + e); e.printStackTrace(System.out); });
        start(0);
        prefs().ships = ships;
        prefs().planes = planes;
        tr.aircraft();
        prefs().tails.clear();
        tr.tailsChanged();
        for (int i = 0; i < 100 && ships && Ship.all.isEmpty(); i++) wait_(100);
        if (ships) for (Ship s : Ship.all) {  // Every sixth one lies or sails near one of the places.
            int n = Ship.all.indexOf(s);
            if (n % 6 == 0) s.report(PLACES[n / 6 % 6][0] + n % 5 * 0.05, PLACES[n / 6 % 6][1] + n % 7 * 0.05, n % 12 == 0 ? 0 : 15, 90, 90, 0, "USMIA", 0, System.currentTimeMillis(), null);
        }
        Random r = new Random(seed);
        int w = root.getWidth(), h = root.getHeight();
        for (double[] at : PLACES) for (float zoom : ZOOMS) {
            String where = at[0] + "," + at[1] + " zoom " + zoom;
            safe(where, () -> show(at, zoom));
            for (int i = 0; i < 8; i++) {
                float x = r.nextInt(w), y = r.nextInt(h);
                int kind = r.nextInt(6);
                safe(where + " touch " + x + "," + y, () -> { if (kind == 0) drag(x, y, r.nextInt(300) - 150, r.nextInt(300) - 150); else if (kind == 1) { touch(x, y); touch(x, y); } else touch(x, y); });
                after(where + " touch " + x + "," + y);
            }
            for (Plane p : new ArrayList<>(now.subList(0, 6))) {
                safe(where, () -> show(at, zoom));
                float x = map.sx(Geo.x(p.showLon), Geo.y(p.showLat)), y = map.sy(Geo.x(p.showLon), Geo.y(p.showLat));
                if (x < 0 || y < 0 || x > w || y > h) continue;
                safe(where + " aircraft", () -> touch(x, y));
                after(where + " aircraft");
                List<MapView.Button> buttons = new ArrayList<>(map.buttons);
                if (buttons.isEmpty()) continue;
                MapView.Button b = buttons.get(r.nextInt(buttons.size()));
                safe(where + " button " + b.area, () -> touch(b.area.centerX(), b.area.centerY()));
                after(where + " button " + b.area);
            }
        }
        for (String s : new String[] {"S25544", "S48274", "LAUNCH", "LANDING"}) {
            safe(s, () -> { a.close(); a.space(s); idle(2000); frame(); });
            for (int i = 0; i < 10; i++) { safe(s + " touch", () -> touch(r.nextInt(w), r.nextInt(h))); after(s); }
        }
        System.out.println(steps + " steps, opened " + opened);
        is("no crash on another thread", others, "[]");
        Assert.assertEquals(0, bad);
    }

    @Test public void shipsOn() throws Exception { go(true, 1); }
    @Test public void shipsOff() throws Exception { go(false, 2); }
    @Test public void planesOff() throws Exception { go(true, false, 4); }
    @Test @Config(sdk = 23, application = android.app.Application.class, qualifiers = "w800dp-h1280dp-port-mdpi") public void upright() throws Exception { go(true, 3); }
}
