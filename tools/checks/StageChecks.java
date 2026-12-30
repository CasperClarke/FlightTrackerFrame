package com.flightframe;

import java.io.FileInputStream;

/** Checks of what an aircraft is taken to be doing, which decides its wheels and lights. See README.md for how to run it. */
public final class StageChecks {
    private static final String[] NAMES = {"parked", "taxi", "runway", "takeoff", "low", "high", "final"};
    private static int failed;
    private static Airports airports;
    private static Plane p;
    private static long at;

    private static void fresh() { p = new Plane(); at = 1000; }

    /** altitude in feet, or -1 on the ground; km east of the middle of the field. */
    private static void is(String what, double altFt, double km, double speed, double climb, int seconds, String want) {
        at += seconds * 1000L;
        p.fixAt = at;
        p.ground = altFt == -1;
        p.altFt = p.ground ? 0 : (float) altFt;
        p.speedKt = (float) speed; p.climbFpm = (float) climb;
        p.lat = 41.9786; p.lon = -87.9048 + km / 82.8;  // O'Hare, 680 feet up.
        String got = NAMES[Stage.of(p, airports)];
        boolean ok = got.equals(want);
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    /** Whether its landing lights shine on the map at night. */
    private static void shines(boolean want) {
        if (Stage.arriving(p, airports) == want) return;
        failed++;
        System.out.println("WRONG light on the map: " + !want);
    }

    private static void tilts(String what, double climb, double least, double most) {
        p = new Plane();
        p.climbFpm = (float) climb;
        float got = Stage.tilt(p);
        boolean ok = got >= least && got <= most;
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + "tilt " + what + (ok ? "" : ": " + got));
    }

    /** Whether it is called taxiing, this many seconds after its last report. */
    private static void taxis(int later, boolean want) {
        if (Stage.taxiing(p, airports, at + later * 1000L) == want) return;
        failed++;
        System.out.println("WRONG called taxiing " + later + " s later: " + !want);
    }

    public static void main(String[] args) throws Exception {
        airports = new Airports(new FileInputStream("assets/airports.txt"));
        tilts("not known", Double.NaN, 0, 0);
        tilts("level", 128, 0, 0);
        tilts("coming in to land", -700, -3, -2);
        tilts("coming down", -1800, -4.5, -3.5);
        tilts("climbing", 1800, 3.5, 4.5);
        tilts("climbing very fast", 9000, 5, 5);
        fresh();
        is("first seen standing", -1, 1, 0, 0, 0, "parked");
        taxis(0, false);
        is("no speed", -1, 1, Double.NaN, Double.NaN, 9, "parked");
        taxis(0, false);
        is("pushed back", -1, 1, 5, 0, 9, "taxi");
        taxis(0, true);
        is("holding short", -1, 1, 0, 0, 40, "taxi");
        is("still waiting", -1, 1, 0, 0, 40, "parked");
        taxis(0, true);  // Its lights may be off by then, but the words don't change for every stop.
        taxis(50, false);
        is("rolling", -1, 1, 110, 0, 20, "runway");
        taxis(0, false);
        shines(false);
        is("just off the ground, climb not told yet", 750, 2, 150, 0, 9, "takeoff");
        is("climbing out", 1200, 4, 160, 2200, 9, "takeoff");
        is("one report higher up", 2600, 7, 190, 2500, 9, "takeoff");
        is("on its way", 3600, 9, 210, 2500, 9, "low");
        taxis(0, false);
        is("above 10,000 feet", 12000, 30, 300, 2000, 200, "high");
        is("coming back", 9000, 40, 280, -1500, 900, "low");
        is("still far out", 4000, 25, 200, -800, 120, "low");
        is("on final", 2300, 10, 145, -750, 120, "final");
        shines(true);
        is("leveling off on final", 1900, 8, 140, 0, 9, "final");
        is("over the threshold", 750, 1.5, 130, -600, 60, "final");
        is("touched down", -1, 0, 120, 0, 9, "runway");
        taxis(0, false);
        shines(true);
        is("leaving the runway", -1, 1, 20, 0, 40, "taxi");
        shines(false);
        taxis(0, true);
        taxis(130, false);  // Not heard since.
        is("just stopped", -1, 1, 0, 0, 30, "taxi");
        is("at the gate", -1, 1, 0, 0, 90, "parked");
        taxis(0, false);
        is("a truck", -1, 1, 20, 0, 20, "taxi");
        p.category = "C1";
        taxis(0, false);
        fresh();
        is("slow and low, but says nothing of the ground", 700, 1, 15, 0, 0, "takeoff");
        taxis(0, false);
        fresh();
        is("going around: on final", 1500, 4, 140, -700, 0, "final");
        is("going around: climbing", 2500, 2, 160, 2000, 20, "final");
        is("going around: wheels up", 3300, 4, 180, 2000, 9, "low");
        fresh();
        is("landed and stopped before the next report", 1000, 3, 140, -700, 0, "final");
        is("then standing", -1, 1, 0, 0, 30, "taxi");
        fresh();
        is("passing high over the field", 37000, 1, 450, 0, 0, "high");
        is("no altitude", Double.NaN, 1, 450, 0, 9, "high");
        fresh();
        is("over the lake, far from any field", 1500, 60, 120, -400, 0, "low");
        System.out.println(failed == 0 ? "All right." : failed + " wrong.");
        if (failed > 0) System.exit(1);
    }
}
