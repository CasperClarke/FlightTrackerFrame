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

    private static long t = 1000000;  // Now.

    private static Plane plane(int hex, String type, double lat, double lon, float alt, float climb) {
        Plane p = new Plane();
        p.hex = String.format("%06x", hex); p.type = type; p.lat = lat; p.lon = lon; p.speedKt = 300; p.altFt = alt; p.climbFpm = climb; p.fixAt = t;
        return p;
    }

    private static Rare kinds(String s) throws IOException { return new Rare(new ByteArrayInputStream(s.getBytes("UTF-8"))); }

    private static Set<String> set(String... s) { return new HashSet<>(Arrays.asList(s)); }

    public static void main(String[] args) throws IOException {
        is("cruising", Tour.worth(plane(1, "A388", 1, 1, 35000, 0), t), true);
        is("climbing out", Tour.worth(plane(1, "A388", 1, 1, 3000, 2000), t), true);
        is("about to land", Tour.worth(plane(1, "A388", 1, 1, 4000, -900), t) + " " + Tour.lands(plane(1, "A388", 1, 1, 4000, -900)), "true true");
        is("as good as down", Tour.worth(plane(1, "A388", 1, 1, 1500, -900), t), false);
        is("coming down from high up", Tour.lands(plane(1, "A388", 1, 1, 30000, -1500)) + " " + Tour.lands(plane(1, "A388", 1, 1, 12000, 0)), "false false");
        is("stays until it is down", Tour.down(plane(1, "A388", 1, 1, 6000, -900), 6000) / 60000 + " " + Tour.down(plane(1, "A388", 1, 1, 35000, 0), 35000), "10 0");
        is("not heard for long", Tour.worth(plane(1, "A388", 1, 1, 35000, 0), t + 70000), false);

        List<Plane> many = new ArrayList<>();
        for (int i = 0; i < 40; i++) many.add(plane(0xa00000 + i, i < 30 ? "A388" : "C17", 10, i, 30000, 0));
        many.add(plane(0xb00000, "A320", 10, 10, 30000, 0));
        many.add(plane(0xb00001, "C919", 10, 10, 30000, 0));
        String some = Tour.some(many, set("A388", "C17", "C919"), set("b00001"));
        int c17 = 0;
        for (String hex : some.split(",")) { if (Integer.parseInt(hex, 16) >= 0xa0001e) c17++; if (hex.equals(some.split(",")[7])) break; }
        is("first four of each type, then the others, none seen or unwanted", some.split(",").length + " " + some.contains("b0000") + " " + c17, "40 false 4");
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
                for (Plane p : many) { p.fixAt = t; Tour.Stop s = tour.stop(p, "", "", "", rare); if (s != null) stops.add(s); }
                dream.plane.fixAt = t;
                stops.add(dream);
                tour.offer(stops, t);
                Tour.Stop s = tour.next(t, t, Collections.<Ship>emptyList(), false);
                kinds.add(s.title);
                twice |= !had.add(s.plane.hex);
                t += Tour.STAY_MS;
            }
            int first = kinds.indexOf("A Dreamlifter");
            boolean good = first >= 0 && first == kinds.lastIndexOf("A Dreamlifter") && new HashSet<>(kinds.subList(0, 3)).size() == 3 && !twice;
            if (!good || seed == 0) is("the rare one once, other kinds first, never one twice " + kinds, good, true);
            if (seed > 0) continue;
            is("knows of more", tour.any(t), true);
            dream.plane.fixAt = t;
            tour.offer(Collections.singletonList(dream), t);
            is("nothing new", tour.any(t), false);
            t += 4 * 60000;
            is("old finds don't count", tour.next(t, t, Collections.<Ship>emptyList(), false), null);
            Tour.Stop one = tour.stop(plane(0xc00001, "A388", 5, 5, 30000, 0), "", "", "", rare), two = tour.stop(plane(0xc00002, "C17", 5, 5, 30000, 0), "", "", "", rare);
            tour.offer(new ArrayList<>(Arrays.asList(one, two)), t);
            t += 4 * 60000;
            is("still known, but to be asked about", tour.stale(t) + " " + tour.some(t).split(",").length, "false 2");
            Plane there = plane(0xc00002, "C17", 6, 7, 30000, 0);
            there.fixAt = t;
            tour.heard("c00001,c00002", Collections.singletonList(there), t);
            Tour.Stop s = tour.next(t, t, Collections.<Ship>emptyList(), false);
            is("the one that still flies, where it is now", s.plane == there && s.title.equals("A C-17"), true);
            is("the other is left out", tour.any(t), false);
            is("so it looks around again", tour.stale(t), true);
        }

        // One on the ground is a stop when it rolls after it has stood for long: it should take off soon. Not when it has just landed.
        for (boolean landed : new boolean[] {false, true}) {
            Tour tour = new Tour();
            tour.more = kinds("T\tA388\tAn A380\tLarge\n");
            String got = "";
            for (int min = 0; min <= 60; min += 15) {
                Plane p = plane(0xc00001, "A388", 5, 5, 0, 0);
                p.ground = !landed || min >= 30;
                if (!p.ground) p.altFt = 30000;
                p.speedKt = !p.ground ? 400 : min == 45 ? 12 : 0;
                p.fixAt = t;
                if (min == 0) tour.offer(Collections.singletonList(tour.stop(p, "", "", "", rare)), t);
                else tour.heard("c00001", Collections.singletonList(p), t);
                if (p.ground) {
                    Tour.Stop s = tour.next(t, t, Collections.<Ship>emptyList(), false);
                    got += s == null ? "-" : s.group() == Tour.TAKEOFF ? "+" : "?";
                    if (s != null) {
                        is("it says so", s.text(), "It is taxiing and may take off soon. Large");
                        p.ground = false;
                        p.altFt = 900;
                        p.climbFpm = 2000;
                        p.speedKt = 160;
                        is("just off the ground when asked again", s.now(Collections.singletonList(p), t).text(), "Large");
                    }
                }
                t += 15 * 60000;
            }
            is(landed ? "rolls after a landing" : "rolls after it has stood", got, landed ? "---" : "---+-");
        }

        // What it has seen outlives a restart, but not for ever.
        Tour a = new Tour(), b = new Tour();
        a.more = b.more = kinds("T\tA388\tAn A380\tLarge\n");
        a.offer(Collections.singletonList(a.stop(plane(7, "A388", 1, 1, 30000, 0), "", "", "", rare)), t);
        a.next(t, t, Collections.<Ship>emptyList(), false);
        long clock = 1798700000000L, minute = 60000;
        String kept = a.keep(t, clock);
        for (int hours : new int[] {1, 23, 25, 80}) {
            b = new Tour();
            b.more = a.more;
            b.kept(kept + "\nnonsense\n5", 500, clock + hours * 60 * minute);
            b.offer(Collections.singletonList(b.stop(plane(7, "A388", 1, 1, 30000, 0), "", "", "", rare)), 500);
            is("the same one " + hours + " hours later", b.any(500), hours >= 25);
        }
        b = new Tour();
        b.more = a.more;
        b.kept(kept, 500, 0);
        b.offer(Collections.singletonList(b.stop(plane(7, "A388", 1, 1, 30000, 0), "", "", "", rare)), 500);
        is("with a wrong clock it counts as seen now", b.any(500), false);
        StringBuilder long_ = new StringBuilder();
        for (int i = 0; i < 2000; i++) long_.append(clock / minute - i).append(" x").append(i).append('\n');
        b = new Tour();
        b.kept(long_.toString(), t, clock);
        is("never more than 300", b.keep(t, clock).split("\n").length + " " + b.keep(t, clock).contains(" x0"), "300 true");

        // Two frames that were started at the same time.
        int same = 0;
        for (int seed = 0; seed < 300; seed++) {
            String[] on = new String[2];
            for (int f = 0; f < 2; f++) {
                Tour tour = new Tour();
                tour.more = kinds("T\tA388\tAn A380\tLarge\nT\tC17\tA C-17\tMilitary\nT\tC919\tA C919\tNew\n");
                tour.random = new Random(seed * 2 + f);
                List<Tour.Stop> stops = new ArrayList<>();
                for (Plane p : many) { p.fixAt = t; Tour.Stop s = tour.stop(p, "", "", "", rare); if (s != null) stops.add(s); }
                stops.add(tour.stop(plane(9, "BLCF", 5, 5, 30000, 0), "", "", "", rare));
                tour.offer(stops, t);
                on[f] = tour.next(t, t, Collections.<Ship>emptyList(), false).plane.hex;
            }
            if (on[0].equals(on[1])) same++;
        }
        is("two frames seldom at the same one, though one is rare: " + same + " of 300", same < 60, true);

        // Ships.
        Ship.take(Arrays.asList("1\tOne\tCarnival\tx\t2000"), Arrays.asList("PABLB\tBalboa\t8.91\t-79.53", "USMIA\tMiami\t25.775\t-80.17", "BSNAS\tNassau\t25.08\t-77.34"), Collections.<String>emptyList());
        Ship s = Ship.all.get(0);
        double[][] at = {{25.775, -80.17, 0, 90}, {25.76, -80.12, 9, 290}, {25.76, -80.12, 9, 110}, {28, -70, 18, 90}, {37.0, 25.3, 15, 90}, {9.0, -79.6, 0, 300}, {9.2, -79.9, 7, 300}, {8.95, -79.57, 0, 300}};
        String[] want = {"null", "Carnival. Coming in to Miami", "Carnival. Just leaving Miami", "Carnival. At sea", "Carnival. Sailing among the Greek islands", "Carnival. On its way through the Panama Canal", "Carnival. On its way through the Panama Canal", "null"};
        for (int i = 0; i < at.length; i++) {
            clock += 24 * 60 * minute;
            s.report(at[i][0], at[i][1], (float) at[i][2], (float) at[i][3], (float) at[i][3], at[i][2] == 0 ? 5 : 0, "", 0, clock, null);
            Tour.Stop o = Tour.sight(s, clock + minute);
            is("ship " + i, o == null ? "null" : o.about, want[i]);
        }
        s.report(25.08, -77.34, 0, 0, 0, 5, "", 0, clock += 24 * 60 * minute, null);
        s.sails = clock + 10 * minute;
        is("leaves in minutes", Tour.sight(s, clock).about, "Carnival. About to leave Nassau");
        s.sails = clock + 200 * minute;
        is("leaves in the evening", Tour.sight(s, clock), null);

        // Trains.
        Tour rail = new Tour();
        List<Tour.Stop> trains = Arrays.asList(new Tour.Stop("T5-1", 39.7, -105, "California Zephyr 5", "Chicago to Emeryville", "California Zephyr"), new Tour.Stop("T6-1", 41, -112, "California Zephyr 6", "Emeryville to Chicago", "California Zephyr"));
        Tour.Stop first = rail.next(t, t, Collections.<Ship>emptyList(), trains, false), second = rail.next(t + minute, t, Collections.<Ship>emptyList(), trains, false);
        is("a train", first != null && first.train != null, true);
        is("then the other one", second != null && !second.train.equals(first.train), true);
        is("then none", rail.next(t + 2 * minute, t, Collections.<Ship>emptyList(), trains, false), null);
        is("nor while aircraft are asked for", new Tour().next(t, t, Collections.<Ship>emptyList(), trains, true), null);
        Tour after = new Tour();
        after.kept(rail.keep(t + 2 * minute, t), t, t);
        is("nor after a restart", after.next(t + 2 * minute, t, Collections.<Ship>emptyList(), trains, false), null);
        System.out.println(failed == 0 ? "All right" : failed + " wrong");
        System.exit(failed == 0 ? 0 : 1);
    }
}
