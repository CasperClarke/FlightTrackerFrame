package com.flightframe;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/** Tries out where the world tour goes, and that it doesn't come back too soon. */
public class TourChecks {
    private static int failed;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static Plane plane(int hex, String type, double lat, double lon, float alt, float climb) {
        Plane p = new Plane();
        p.hex = String.format("%06x", hex); p.type = type; p.lat = lat; p.lon = lon; p.speedKt = 300; p.altFt = alt; p.climbFpm = climb; p.fixAt = 1000000;
        return p;
    }

    private static Rare kinds(String s) throws IOException { return new Rare(new ByteArrayInputStream(s.getBytes("UTF-8"))); }

    private static Set<String> set(String... s) { return new HashSet<>(Arrays.asList(s)); }

    public static void main(String[] args) throws IOException {
        long t = 1000000;
        is("cruising", Tour.worth(plane(1, "A388", 1, 1, 35000, 0), t), true);
        is("climbing out", Tour.worth(plane(1, "A388", 1, 1, 3000, 2000), t), true);
        is("about to land", Tour.worth(plane(1, "A388", 1, 1, 4000, -900), t), false);
        is("not heard for long", Tour.worth(plane(1, "A388", 1, 1, 35000, 0), t + 70000), false);

        List<Plane> many = new ArrayList<>();
        for (int i = 0; i < 40; i++) many.add(plane(0xa00000 + i, i < 30 ? "A388" : "C17", 10, i, 30000, 0));
        many.add(plane(0xb00000, "A320", 10, 10, 30000, 0));
        many.add(plane(0xb00001, "C919", 10, 10, 30000, 0));
        String some = Tour.some(many, set("A388", "C17", "C919"), set("b00001"));
        is("four of each type, none seen or unwanted", some.split(",").length + " " + some.contains("b0000"), "8 false");
        is("none at all", Tour.some(many, set("B52"), set()), "");

        Rare rare = kinds("T\tBLCF\tA Dreamlifter is nearby\tBig\n");
        for (int seed = 0; seed < 50; seed++) {
            Tour tour = new Tour();
            tour.more = kinds("T\tA388\tAn A380\tLarge\nT\tC17\tA C-17\tMilitary\nT\tC919\tA C919\tNew\n");
            tour.random = new Random(seed);
            if (seed == 0) is("asks for all types", tour.types(rare), new TreeSet<>(Arrays.asList("A388", "BLCF", "C17", "C919")));
            Tour.Stop dream = tour.stop(plane(9, "BLCF", 5, 5, 30000, 0), "", "", "", rare);
            if (seed == 0) is("its title", dream.title + "/" + dream.about, "A Dreamlifter/Big");
            if (seed == 0) is("nothing special", tour.stop(plane(9, "A320", 5, 5, 30000, 0), "", "", "", rare), null);
            List<String> kinds = new ArrayList<>();
            Set<String> had = new HashSet<>();
            boolean twice = false;
            for (int i = 0; i < 6; i++) {
                // As found() leaves them.
                List<Tour.Stop> stops = new ArrayList<>();
                for (Plane p : many) { Tour.Stop s = tour.stop(p, "", "", "", rare); if (s != null) stops.add(s); }
                stops.add(dream);
                tour.offer(stops, t);
                Tour.Stop s = tour.next(t, Collections.<Ship>emptyList(), false);
                kinds.add(s.title);
                twice |= !had.add(s.plane.hex);
                t += Tour.STAY_MS;
            }
            boolean good = kinds.get(0).equals("A Dreamlifter") && new HashSet<>(kinds.subList(0, 4)).size() == 4 && !twice;
            if (!good || seed == 0) is("the rare one first, then one of each kind, never one twice " + kinds, good, true);
            if (seed > 0) continue;
            is("knows of one more", tour.any(t), true);
            tour.offer(Collections.singletonList(dream), t);
            is("nothing new", tour.any(t), false);
            t += 4 * 60000;
            is("old finds don't count", tour.next(t, Collections.<Ship>emptyList(), false), null);
            Tour.Stop one = tour.stop(plane(0xc00001, "A388", 5, 5, 30000, 0), "", "", "", rare), two = tour.stop(plane(0xc00002, "C17", 5, 5, 30000, 0), "", "", "", rare);
            tour.offer(new ArrayList<>(Arrays.asList(one, two)), t);
            t += 4 * 60000;
            is("still known, but to be asked about", tour.stale(t) + " " + tour.some(t).split(",").length, "false 2");
            Plane there = plane(0xc00002, "C17", 6, 7, 30000, 0);
            there.fixAt = t;
            tour.heard("c00001,c00002", Collections.singletonList(there), t);
            Tour.Stop s = tour.next(t, Collections.<Ship>emptyList(), false);
            is("the one that still flies, where it is now", s.plane == there && s.title.equals("A C-17"), true);
            is("the other is left out", tour.any(t), false);
            is("so it looks around again", tour.stale(t), true);
        }
        System.out.println(failed == 0 ? "All right" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }
}
