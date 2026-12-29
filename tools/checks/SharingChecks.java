package com.flightframe;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Checks of how frames share the requests one house may make. See README.md for how to run it. */
public final class SharingChecks {
    private static int failed;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static Plane plane(String hex, String reg, String call) { Plane p = new Plane(); p.hex = hex; p.reg = reg; p.callsign = call; return p; }

    /** The longest wait seen over many refusals of the same order. */
    private static long[] waits(int refusals) {
        long least = Long.MAX_VALUE, most = 0;
        for (int n = 0; n < 2000; n++) {
            Net.Turns t = new Net.Turns();
            for (int i = 0; i < refusals; i++) t.refused(0, 0);
            long w = 0;
            while (t.waiting(w)) w += 100;
            least = Math.min(least, w);
            most = Math.max(most, w);
        }
        return new long[] {least, most};
    }

    public static void main(String[] args) {
        List<Batch> all = Batch.of(Arrays.asList("c:AAL123 ENY123", "r:N123AB", "r:D-CRSM", "c:UAL5"));
        is("one request for flights, one for tails", all.size(), 2);
        is("flights", all.get(0).path, "callsign/AAL123,ENY123,UAL5");
        is("tails", all.get(1).path, "registration/N123AB,D-CRSM");
        is("nothing watched", Batch.of(java.util.Collections.<String>emptyList()).size(), 0);
        Map<String, List<Plane>> tails = all.get(1).sort(Arrays.asList(plane("3c0001", "DCRSM", "")));
        is("written without its dash", tails.get("r:D-CRSM").size(), 1);
        is("not transmitting", tails.get("r:N123AB").size(), 0);
        Map<String, List<Plane>> flights = all.get(0).sort(Arrays.asList(plane("a00001", "N1", "ENY123"), plane("a00002", "N2", "AAL123")));
        is("both airlines with that number", flights.get("c:AAL123 ENY123").size(), 2);
        is("the other flight", flights.get("c:UAL5").size(), 0);
        is("nothing but the followed one", Batch.of(Arrays.asList("r:N1")).get(0).only("r:N1"), true);
        is("the followed one and another", all.get(1).only("r:N123AB"), false);

        long[] first = waits(1), later = waits(9);
        is("tries again soon", first[0] >= 1200 && first[1] <= 3700, true);
        is("not always at the same moment", first[1] - first[0] > 1500, true);
        is("leaves it alone after many", later[0] >= 19000 && later[1] <= 40100, true);
        Net.Turns t = new Net.Turns();
        t.refused(0, 30000);
        is("waits as long as it is told", t.waiting(29999), true);
        is("but not much longer", t.waiting(33000), false);
        for (int i = 0; i < 50; i++) t.refused(0, 0);
        long slow = 0;
        for (int i = 0; i < 500; i++) slow = Math.max(slow, t.apart(8000));
        is("never so slow that aircraft go away", slow > 28000 && slow <= 30800, true);
        t.answered();
        is("an answer ends the wait", t.waiting(1), false);
        for (int i = 0; i < 60; i++) t.answered();
        is("back to the usual pace", t.apart(8000) <= 8800, true);
        System.out.println(failed == 0 ? "All right." : failed + " wrong.");
        if (failed > 0) System.exit(1);
    }
}
