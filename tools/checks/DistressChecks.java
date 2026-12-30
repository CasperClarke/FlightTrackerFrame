package com.flightframe;

import java.util.ArrayList;
import java.util.List;

/** Tries out which emergency codes count, and what is told of them. */
public class DistressChecks {
    private static int failed;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static List<Plane> of(Plane... all) { List<Plane> l = new ArrayList<>(); for (Plane p : all) l.add(p); return l; }

    private static Plane plane(String hex, String code, double lat, double lon, long at) {
        Plane p = new Plane();
        p.hex = hex; p.squawk = code; p.lat = lat; p.lon = lon; p.speedKt = 300; p.altFt = 20000; p.fixAt = at;
        return p;
    }

    private static String due(Distress d, long now) { Distress.Case c = d.due(now, 37.5, -77.5, 0); return c == null ? "" : c.plane.hex; }
    private static String news(Distress d, long now) { Distress.Case c = d.news(now); return c == null ? "" : c.plane.hex; }

    /** Seconds from 0 until it is asked again after this. */
    private static long wait(Question q, Runnable what) {
        what.run();
        List<Question> one = new ArrayList<>();
        one.add(q);
        long t = 0;
        while (Question.next(one, t) == null) t += 1000;
        return t / 1000;
    }

    public static void main(String[] args) {
        Object[][] places = {{"Chicago", 41.9, -87.6, true}, {"Anchorage", 61.2, -149.9, true}, {"Juneau", 58.3, -134.4, true}, {"Honolulu", 21.3, -157.9, true}, {"San Juan", 18.4, -66.0, true},
                {"Toronto", 43.9, -79.6, false}, {"London", 51.5, -0.1, false}, {"Whitehorse", 60.7, -135.1, false}, {"Vancouver", 49.3, -123.1, false}, {"Mexico City", 19.4, -99.1, false}, {"Santo Domingo", 18.5, -69.9, false}};
        for (Object[] p : places) is(p[0] + " in the US", Geo.american((Double) p[1], (Double) p[2]), p[3]);

        Distress d = new Distress();
        long t = 1000000;
        is("a new one is asked about again", d.heard("7700", of(plane("a00001", "7700", 40, -90, t)), t), true);
        is("once isn't enough", due(d, t) + news(d, t), "");
        is("nor twice in a moment", d.heard("7700", of(plane("a00001", "7700", 40, -90, t + 5000)), t + 5000) + due(d, t + 5000), "true");
        t += 40000;
        is("twice is", d.heard("7700", of(plane("a00001", "7700", 40, -90, t)), t) + due(d, t) + news(d, t), "falsea00001a00001");
        is("too far from home", d.due(t, 37.5, -77.5, 402), null);
        d.told(d.news(t), t);
        is("told once", news(d, t), "");
        is("old news doesn't count", due(d, t + 9 * 60000), "");
        d.heard("7600", of(), t);
        is("another code's answer changes nothing", due(d, t), "a00001");
        d.skip(t);
        is("sent away", due(d, t), "");
        d.heard("7700", of(), t += 120000);
        d.heard("7700", of(plane("a00001", "7700", 40, -90, t)), t += 120000);
        d.heard("7700", of(plane("a00001", "7700", 40, -90, t)), t += 40000);
        is("and not back after a missed answer", due(d, t) + news(d, t), "");

        d = new Distress();
        d.heard("7700", of(plane("a00002", "7700", 40, -90, t)), t);
        d.heard("7700", of(), t += 40000);
        d.heard("7700", of(plane("a00002", "7700", 40, -90, t)), t += 40000);
        is("not twice in a row", due(d, t), "");

        for (int kind = 0; kind < 5; kind++) {
            d = new Distress();
            for (int i = 0; i < 2; i++) d.heard("7700", of(plane("a00006", "7700", 40, -90, t += 40000)), t);
            Plane later = plane("a00006", kind == 0 ? "7700" : kind == 1 ? "" : kind == 2 ? "1200" : "7700", 40, -90, kind == 4 ? t - 50000 : t + 5000);
            if (kind > 2) later.ground = true;
            d.seen(later);
            is(new String[] {"a newer report with the code", "one without any code", "one with another code", "one on the ground", "an older one on the ground"}[kind], due(d, t), kind == 2 || kind == 3 ? "" : "a00006");
        }
        d.drop("a00006");
        d.heard("7700", of(plane("a00006", "7700", 40, -90, t += 40000)), t);
        is("dropped, it has to be named twice again", due(d, t), "");

        Question q = new Question(120000, 0, 0), map = new Question(8000, 50000, 0);
        List<Question> both = new ArrayList<>();
        both.add(q); both.add(map);
        long now = 0, tries = 0, late = 0, last = 0;
        for (; now < 6 * 3600000L; now += 1000) {
            Question next = Question.next(both, now);
            if (next == q) { q.asked(now, 120000); q.gaveUp(now, 3600000); tries++; }
            if (next == map) { map.asked(now, 8000); map.answered(now); late = Math.max(late, now - last); last = now; }
        }
        is("a code that is never answered is asked for less and less", tries > 5 && tries < 14, true);
        is("and doesn't hold up the map", late <= 10000, true);
        is("no longer apart than allowed", wait(q, () -> q.gaveUp(0, 600000)), 600);
        q.answered(0);
        String waits = "";
        for (int i = 0; i < 6; i++) waits += wait(q, () -> q.putOff(0)) + " ";
        is("refused for asking too much, its usual wait each time", waits, "120 120 120 120 120 120 ");
        is("and that doesn't count as failing", wait(q, () -> q.gaveUp(0, 3600000)), 120);
        q.answered(0);
        waits = wait(q, () -> q.confirm(0, 40000)) + " ";
        for (int i = 0; i < 5; i++) waits += wait(q, () -> q.putOff(0)) + " ";
        is("one to confirm is tried again soon, three times", waits, "40 15 15 15 120 120 ");
        q.confirm(0, 40000); q.answered(0);
        is("once answered it isn't in a hurry", wait(q, () -> q.putOff(0)), 120);
        map.asked(0, 8000); map.answered(0); q.confirm(0, 0); q.putOff(0);
        is("the map goes before it", Question.next(both, 15000) == map, true);

        String[] codes = {"7700 1200 1200", "7700 1200 7700 1200 1200", "7700 7600", "7700 1200 -", "7700 - 1200", "7700 1200"};
        long[][] when = {{0, 60, 660}, {0, 60, 600, 660, 1200}, {0, 900}, {0, 60, 900}, {0, 600, 900}, {0, 60}};
        String over = "";
        for (int i = 0; i < codes.length; i++) {
            Distress.Watch w = new Distress.Watch();
            String[] each = codes[i].split(" ");
            for (int k = 0; k < each.length; k++) w.heard(plane("a00006", each[k].equals("-") ? "" : each[k], 40, -90, 5000 + when[i][k] * 1000));
            over += w.over() + " ";
        }
        is("over once it was heard for 10 minutes with an ordinary code", over, "true false false false false false ");

        d = new Distress();
        Plane parked = plane("a00003", "7700", 40, -90, t), odd = plane("~a0004", "7700", 40, -90, t), old = plane("a00005", "7700", 40, -90, t - 100000);
        parked.ground = true;
        is("on the ground, without an address, or long ago", d.heard("7700", of(parked, odd, old), t), false);

        d = new Distress();
        for (int i = 0; i < 2; i++, t += 40000) {
            d.heard("7600", of(plane("b00001", "7600", 40, -90, t), plane("b00002", "7600", 50, 8, t), plane("b00003", "7600", 50, 8, t), plane("b00004", "7600", 50, 8, t)), t);
            d.heard("7700", of(plane("c00001", "7700", 50, 8, t)), t);
        }
        is("radio failures and those abroad never take the map", due(d, t), "");
        is("a general emergency is told of first", news(d, t), "c00001");
        d.told(d.news(t), t);
        for (int i = 0; i < 3; i++) d.told(d.news(t), t);
        is("only three of the others in an hour", news(d, t), "");
        d.heard("7700", of(plane("c00002", "7700", 50, 8, t)), t);
        t += 40000;
        d.heard("7700", of(plane("c00002", "7700", 50, 8, t)), t);
        is("a general emergency even then", news(d, t), "c00002");

        System.out.println(failed == 0 ? "All right" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }
}
