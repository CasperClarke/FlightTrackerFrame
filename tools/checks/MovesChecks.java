package com.flightframe;

/** Checks of when a tracked aircraft or ship is taken to have just left or come in, which decides what is heard. See README.md for how to run it. */
public final class MovesChecks {
    private static final String[] SAID = {"nothing", "left", "came"};
    private static final long MINUTE = 60000, NOON = 1798632000000L;
    private static int failed;
    private static Moves m;
    private static long at;

    private static void is(String what, int got, int want) {
        if (got != want) failed++;
        System.out.println((got == want ? "ok    " : "WRONG ") + what + (got == want ? "" : ": " + SAID[got] + ", not " + SAID[want]));
    }

    private static void fresh() { m = new Moves(); at = 100 * MINUTE; }

    /** high: in feet, or -1 when it says that it is on the ground. */
    private static void plane(String what, int seconds, double high, boolean up, double climb, boolean looked, int want) {
        at += seconds * 1000L;
        is(what, m.plane("a1", up, high == -1, high == -1 ? 0 : (float) high, (float) climb, looked, at), want);
    }

    private static void ship(String what, int minutes, boolean in, double km, double speed, int old, int want) { ship(what, minutes, in, in, km, speed, old, want); }

    private static void ship(String what, int minutes, boolean in, boolean tied, double km, double speed, int old, int want) {
        at += minutes * MINUTE;
        is(what, m.ship(7, in, tied, 25.77 + km / 111.2, -80.16, (float) speed, NOON + at - old * MINUTE, NOON + at), want);
    }

    public static void main(String[] args) {
        final int no = Moves.NOTHING, left = Moves.LEFT, came = Moves.CAME;
        fresh();
        plane("first seen standing", 0, -1, false, 0, true, no);
        plane("rolling", 60, -1, false, 0, true, no);
        plane("takes off", 20, 300, true, 1500, true, left);
        plane("climbs on", 10, 2000, true, 1500, true, no);
        plane("cruises", 3600, 30000, true, 0, true, no);
        plane("lands", 30, -1, false, 0, true, came);
        plane("taxis in", 30, -1, false, 0, true, no);
        fresh();
        plane("first seen high up", 0, 30000, true, 0, true, no);
        fresh();
        plane("turns up low and climbing", 0, 800, true, 900, true, left);
        plane("lands again within 2 minutes", 90, -1, false, 0, true, no);
        plane("and is up again", 20, 300, true, 900, true, no);
        plane("lands for good", 300, 100, false, 0, true, came);
        fresh();
        plane("low and climbing when the frame begins to look", 0, 800, true, 900, false, no);
        fresh();
        plane("turns up low, coming down", 0, 800, true, -700, true, no);
        plane("lands", 60, -1, false, 0, true, came);
        fresh();
        plane("standing", 0, -1, false, 0, true, no);
        plane("heard hours later, high up", 7200, 20000, true, 1500, true, no);
        plane("goes quiet, then stands", 7200, -1, false, 0, true, no);
        fresh();
        plane("flies", 0, 4000, true, 0, true, no);
        plane("slow against the wind isn't a landing", 10, 4000, false, 0, true, no);
        plane("nor is what follows a takeoff", 10, 4000, true, 0, true, no);
        fresh();
        plane("standing", 0, -1, false, 0, true, no);
        plane("height of the field not known", 30, Double.NaN, true, 900, true, left);

        fresh();
        ship("first heard in port", 0, true, 0, 0, 1, no);
        ship("the same report", 1, true, 0, 0, 2, no);
        ship("still there", 15, true, 0, 0.1, 1, no);
        ship("moves at its ropes", 15, false, 0.02, 0.9, 1, no);
        ship("sails", 15, false, 4, 11, 1, left);
        ship("at sea", 60, false, 40, 19, 1, no);
        ship("at sea", 30, false, 60, 19, 1, no);
        ship("comes in", 30, true, 90, 0, 1, came);
        ship("to another pier", 10, false, 91, 4, 1, no);
        ship("there", 10, true, 92, 0, 1, no);
        fresh();
        ship("first heard at sea", 0, false, 50, 18, 1, no);
        ship("in port, last heard hours ago", 300, true, 0, 0, 1, no);
        ship("heard again far out", 600, false, 120, 18, 1, no);
        fresh();
        ship("in port", 0, true, 0, 0, 1, no);
        ship("left, but that report is an hour old", 90, false, 10, 15, 60, no);
        fresh();  // Margaritaville at Sea Paradise in Nassau, December 30, 2026: its next report came 5 minutes later.
        ship("tied up", 0, true, true, 0, 0, 1, no);
        ship("the first report under way", 13, false, false, 0.17, 2.5, 1, left);
        ship("turns in the basin", 5, false, false, 0.57, 2.1, 1, no);
        fresh();
        ship("tied up", 0, true, true, 0, 0, 1, no);
        ship("moved along the pier", 10, false, true, 0.1, 1.6, 1, no);
        ship("tied up again", 10, true, true, 0.15, 0, 1, no);
        fresh();
        ship("never says that it is tied up", 0, true, false, 0, 0, 1, no);
        ship("drifts at its anchor", 10, false, false, 0.12, 1.6, 1, no);
        ship("sails", 10, false, false, 0.4, 3, 1, left);
        System.out.println(failed == 0 ? "All right." : failed + " wrong.");
        System.exit(failed == 0 ? 0 : 1);
    }
}
