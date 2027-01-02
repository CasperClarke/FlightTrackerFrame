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

    /** The longest each of view, followed aircraft, tails and flights went without an answer, in seconds. One in so many requests is let through. */
    private static long[] gaps(double let, long minutes, java.util.Random random) {
        Net.Turns turns = new Net.Turns();
        long[] every = {8000, 8000, 20000, 20000, 16000}, spareAfter = {50000, 60000, 100000, 100000, 0}, last = new long[5], gap = new long[5];
        List<Question> all = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) all.add(new Question(every[i], spareAfter[i], 0));
        for (long now = 0; now < minutes * 60000; now += 250) {
            boolean spare = turns.waiting(now);
            Question q = spare ? Question.spare(all, now) : Question.next(all, now);
            if (q != null) {
                if (spare) q.askedSpare(now, turns.apart(q.every)); else q.asked(now, turns.apart(q.every));
                if (spare || random.nextDouble() < let) {
                    q.answered(now);
                    if (!spare) turns.answered();
                    last[all.indexOf(q)] = now;
                } else { turns.refused(now, 0); q.refused(); }
                now += 1000;
            }
            for (int i = 0; i < 5; i++) gap[i] = Math.max(gap[i], (now - last[i]) / 1000);
        }
        return gap;
    }

    private static String circles(double reach, double[]... at) {
        StringBuilder s = new StringBuilder();
        for (double[] c : Feed.together(Arrays.asList(at), reach)) {
            int in = 0;
            for (double[] a : at) if (Geo.km(c[0], c[1], a[0], a[1]) / 1.852 + reach <= c[2] + 0.01) in++;
            s.append(in).append(' ');
        }
        return s.toString().trim();
    }

    private static void airports() {
        double[] jfk = {40.64, -73.78}, lga = {40.78, -73.87}, ewr = {40.69, -74.17}, atl = {33.64, -84.43}, phl = {39.87, -75.24};
        is("airports of one city share a circle that holds all of theirs", circles(100, jfk, lga, ewr), "3");
        is("those far apart don't", circles(100, jfk, atl), "1 1");
        is("nor when it would get large", circles(100, jfk, phl), "1 1");
        is("the order doesn't matter", circles(100, jfk, atl, ewr), "2 1");
        is("none", circles(100), "");
        Batch b = Batch.of(Arrays.asList("r:N1", "r:N2")).get(0);
        is("all in view", b.allIn(Arrays.asList(plane("a1", "N1", ""), plane("a2", "N2", ""))), true);
        is("one not in view", b.allIn(Arrays.asList(plane("a1", "N1", ""))), false);
    }

    private static void turns(String what, double let) {
        long[] g = gaps(let, 24 * 60, new java.util.Random(5));
        is(what + ": the map keeps its aircraft", g[0] < 70, true);
        is(what + ": the followed one is heard", g[1] < 80, true);
        is(what + ": watched ones don't count as gone", g[2] < 118 && g[3] < 118, true);
        if (let > 0) is(what + ": airports get their turn", g[4] < 1200, true);
    }

    /** The most questions for ships that one house asks in any minute, when its frames start together and always have something to ask. */
    private static int ships(int frames, long ms, boolean quick) {
        List<Long> all = new java.util.ArrayList<>();
        Pace[] p = new Pace[frames];
        for (int i = 0; i < frames; i++) p[i] = new Pace();
        int most = 0;
        for (long now = 0; now < ms; now += 250) for (Pace a : p) if (a.may(now, quick || now < 30000)) {
            a.asked(now);
            all.add(now);
            int n = 0;
            for (long t : all) if (now - t < 60000) n++;
            most = Math.max(most, n);
        }
        return most;
    }

    private static int inAnHour() {
        Pace p = new Pace();
        int n = 0;
        for (long now = 0; now < 3600000; now += 250) if (p.may(now, false)) { p.asked(now); n++; }
        return n;
    }

    private static void ships() {
        is("one frame asks for ships 4 times a minute", inAnHour(), 240);
        is("three frames that start together stay under 20 a minute", ships(3, 600000, false), 18);
        is("also when somebody taps one ship after the other on all of them", ships(3, 600000, true), 18);
        Pace p = new Pace();
        is("the first at once", p.may(0, false), true);
        p.asked(0);
        is("nobody waits: after 15 seconds", p.may(14999, false) + " " + p.may(15000, false), "false true");
        is("somebody waits: after 4", p.may(3999, true) + " " + p.may(4000, true), "false true");
        p.refused(0, 0, 0);
        is("refused without a word: a minute", p.may(59999, true) + " " + p.may(60000, true), "false true");
        p.refused(60000, 0, 0);
        is("and then two", p.may(179999, true) + " " + p.may(180000, true), "false true");
        p.answered();
        p.refused(200000, 21600000, 0);
        is("six hours when it says so", p.may(21799999, true) + " " + p.may(21800000, true), "false true");
        is("never more than a day", new Pace().refused(0, 900000000L, 0), 86400000L);
        is("not all at the same moment", new Pace().refused(0, 41000, 1) - new Pace().refused(0, 41000, 0), 20000L);
        Pace again = new Pace();
        again.rest(5000, 3600000);
        is("the rest goes on after a restart", again.may(3604999, true) + " " + again.may(3605000, true), "false true");
        is("Open Waters hears where we are, nobody else", Net.agent(Ships.SOURCE + "?mmsi=1").contains("github.com/") + " " + Net.agent(Sightings.SOURCE).contains("github.com/"), "true false");
    }

    public static void main(String[] args) {
        ships();
        airports();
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
        turns("every request refused", 0);
        turns("six in ten refused", 0.4);
        turns("three in ten refused", 0.7);
        turns("none refused", 1);
        long[] calm = gaps(1, 60, new java.util.Random(5));
        is("the usual pace", calm[0] <= 12 && calm[2] <= 26 && calm[4] <= 22, true);
        System.out.println(failed == 0 ? "All right." : failed + " wrong.");
        if (failed > 0) System.exit(1);
    }
}
