package com.flightframe;

/** Checks of how a tail or flight number that was said is written. See README.md for how to run it. */
public final class SpokenChecks {
    private static int failed;

    private static void is(String said, String want) {
        String got = Spoken.written(said);
        boolean ok = got.equals(want);
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + said + (ok ? "" : ": " + got + ", not " + want));
    }

    public static void main(String[] args) {
        is("November five six five Alpha Bravo", "N565AB");
        is("november 5 6 5 alpha bravo", "N565AB");
        is("november 565 alpha bravo", "N565AB");
        is("n 5 6 5 a b", "N565AB");
        is("N565AB", "N565AB");
        is("November one four five four four", "N14544");
        is("November niner zero one x-ray", "N901X");
        is("november twenty three kilo", "N23K");
        is("november fifteen oscar", "N15O");
        is("November twenty mike", "N20M");
        is("Charlie Golf Alpha Bravo Charlie", "C-GABC");
        is("golf x-ray lima echo alpha", "G-XLEA");
        is("G-XLEA", "G-XLEA");
        is("Delta 456", "DELTA 456");
        is("delta four five six", "DELTA 456");
        is("United one twenty three", "UNITED 123");
        is("American Airlines 1 2 3", "AMERICAN AIRLINES 123");
        is("AA123", "AA123");
        is("a a one two three", "AA123");
        is("Dad's plane", "Dad's plane");
        is("  ", "");
        System.out.println(failed == 0 ? "all ok" : failed + " wrong");
        if (failed > 0) System.exit(1);
    }
}
