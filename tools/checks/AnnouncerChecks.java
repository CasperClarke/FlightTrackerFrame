package com.flightframe;

/** Checks of what the voice says about a launch, and when. See README.md for how to run it. */
public final class AnnouncerChecks {
    private static final long NET = 1798650000000L;
    private static int failed;
    private static Announcer a;
    private static StringBuilder heard;

    private static void is(String what, String got, String want) {
        boolean ok = got.trim().equals(want);
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ":\n  " + got.trim() + "\n  not\n  " + want));
    }

    private static Launch real(int which) { Launch l = Launch.example(which).rehearsal(NET); l.practice = false; l.id = "real"; return l; }

    /** Asks once a second, as the map does, between these seconds of the planned time. lag: how much later it is drawn. */
    private static void go(Launch l, double from, double to, double lag) {
        for (double t = from; t < to; t++) {
            double real = l.since(NET + Math.round(t * 1000)), drawn = l.up() ? real - lag : l.practice ? real : Math.min(real, -5);
            for (Announcer.Line x : a.hear(l, drawn, real)) {
                java.io.File f = new java.io.File("assets/sounds/" + (x.name.equals(Announcer.ENGINE) ? "" : "voice/") + x.name + ".ogg");
                if (!x.name.isEmpty() && !f.exists()) { failed++; System.out.println("WRONG no " + f); }
                heard.append(x.name.isEmpty() ? "stop" : x.name).append('@').append(Math.round(t + x.wait)).append(' ');
            }
        }
    }

    private static String fresh() { String s = heard == null ? "" : heard.toString(); a = new Announcer(); heard = new StringBuilder(); return s; }

    public static void main(String[] args) {
        fresh();
        Launch l = Launch.example().rehearsal(NET);
        go(l, -59.7, -0.5, 0); l.status = Launch.FLYING; go(l, 0.3, 540, 0);
        is("practice, to the ship", fresh(), "min1@-60 sec30@-30 count@-10 engine@-3 liftoff@0 stage@149 entry@361 landing@478 landed@501 success@519");

        l = real(Launch.TO_LAND);
        go(l, -290.4, 40, 0); l.status = Launch.FLYING; go(l, 40.6, 530, 43.6);
        is("a real one, of which word comes late", fresh(), "min3@-180 min2@-120 min1@-60 sec30@-30 count@-10 standby@2 engine@41 liftoff@44 stage@179 boostback@192 entry@413 landing@491 touchdown@516");

        l = real(Launch.TO_SHIP);
        go(l, -100.4, -6, 0); l.status = Launch.HOLD; go(l, -5.4, 100, 0); l.status = Launch.GO; l.net += 200000; go(l, 100.6, 195, 0);
        is("a hold in the last seconds", fresh(), "min1@-60 sec30@-30 count@-10 hold@-5 resume@101 min1@140 sec30@170 count@190");

        l = real(Launch.TO_SHIP);
        go(l, -100.4, -40, 0); l.net += 120000; go(l, -39.4, 70, 0);
        is("a new time", fresh(), "min1@-60 moved@-39 min2@0 min1@60");

        l = real(Launch.TO_SHIP);
        go(l, -20.4, -5, 0); l.net += 4000; go(l, -4.4, 3, 0);
        is("a few seconds later", fresh(), "count@-10 stop@-4");

        l = real(Launch.HEAVY); l.status = Launch.FLYING;
        go(l, 100, 460, 0); l.returns.get(0).landed = true; l.returns.get(1).landed = true; go(l, 460, 500, 0); l.status = Launch.SUCCESS; go(l, 500, 530, 0);
        is("side boosters, and known results", fresh(), "sides@147 boostback@162 stage@234 entry@389 landing@450 landed@467 success@520");

        l = real(Launch.TO_SHIP); l.status = Launch.FLYING;
        go(l, 484, 510, 0); l.returns.get(0).landed = false; go(l, 510, 540, 0);
        is("a booster that is lost", fresh(), "touchdown@501 lost@510 orbit@519");

        for (String s : Announcer.LINES) if (!new java.io.File("assets/sounds/voice/" + s + ".ogg").exists()) { failed++; System.out.println("WRONG no " + s); }
        System.out.println(failed == 0 ? "all right" : failed + " wrong");
        if (failed > 0) System.exit(1);
    }
}
