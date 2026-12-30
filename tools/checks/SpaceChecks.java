package com.flightframe;

import java.util.List;

/** Tries out orbits against the published SGP4 (the python library sgp4 with the same numbers), and the flight of a rocket and a capsule. */
public class SpaceChecks {
    private static int failed;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static void orbit(Orbit o, double[][] want) {
        for (double[] w : want) {
            double[] p = o.at((long) w[0]);
            double off = Math.sqrt(Math.pow(p[0] - w[1], 2) + Math.pow(p[1] - w[2], 2) + Math.pow(p[2] - w[3], 2));
            is(o.name + " after " + Math.round((w[0] - o.epoch) / 60000) + " minutes, within 100 m", off < 0.1 ? "true" : off + " km", true);
        }
    }

    public static void main(String[] args) {
        Orbit iss = new Orbit("Space Station", 25544, 1798546158632L, 15.50045149, .000646, 51.6327, 53.3321, 180.5311, 179.5672, .11382E-3);
        orbit(iss, new double[][] {{1798546158000L, 4063.12, 5452.45, -3.80}, {1798548978000L, -3925.47, -5537.40, -223.80}, {1798632558000L, -4278.36, -5261.10, -374.43}, {1799150958000L, -5030.78, -3804.63, -2522.51}});
        orbit(new Orbit("Tiangong", 48274, 1798551879234L, 15.59514340, .0006294, 41.4679, 214.6157, 167.2380, 192.8619, .71589E-4),
                new double[][] {{1798551879000L, -5573.12, -3845.27, -1.19}, {1798554699000L, 5384.21, 4082.46, -286.60}, {1798638279000L, 2816.50, 5379.75, -2985.23}, {1799156679000L, 1871.71, -5002.03, 4147.34}});
        double north = 0;
        boolean height = true;
        for (long t = iss.epoch; t < iss.epoch + 86400000L; t += 30000) { double[] a = iss.over(t); north = Math.max(north, Math.abs(a[0])); height &= a[2] > 400 && a[2] < 445; }
        is("the station stays within 52 degrees and at its height", north < 52 && north > 51 && height, true);
        Orbit.Pass p = iss.next(iss.epoch, 37.5, -77.5, 96, false);
        double[] s = iss.seen(p.best, 37.5, -77.5);
        is("comes over the house within four days", s[0] >= 30 && p.rises < p.best && p.best < p.sets && p.sets - p.rises < 480000, true);

        long net = 1798911480000L;
        Launch l = Launch.example().rehearsal(net);
        is("Falcon 9 by name", l.kind.kind + " " + l.name(), "Falcon 9 Falcon 9");
        is("not six minutes before", l.on(net - 360000), false);
        is("four minutes before", l.on(net - 240000), true);
        is("late, ten minutes", l.on(net + 600000), true);
        is("late, too long", l.on(net + 960000), false);
        l.status = Launch.HOLD; is("on hold it stays", l.on(net + 60000), true);
        l.status = Launch.UNSET; is("without a time it goes", l.on(net - 60000), false);
        l.status = Launch.FLYING; is("flying", l.on(net + 300000), true); is("done", l.on(net + (long) (l.done() * 1000) + 1000), false);
        l.status = Launch.FAILURE; is("lost", l.on(net + 60000), false);
        Launch.Return r = l.returns.get(0);
        double out = Geo.km(l.lat, l.lon, l.target(r)[0], l.target(r)[1]);
        is("the ship is as far out as the list says", Math.abs(out - 574) < 6, true);
        Launch.Spot end = l.back(r, r.lands);
        is("and the booster ends there, on the deck", Geo.km(end.lat, end.lon, l.target(r)[0], l.target(r)[1]) < 1 && end.high < 0.2, true);
        double high = -1, far = -1, jump = 0;
        boolean climbs = true;
        for (double t = 0; t < l.inOrbit; t++) { Launch.Spot a = l.first(t); double km = Geo.km(l.lat, l.lon, a.lat, a.lon); climbs &= km >= far - 0.01; if (far >= 0) jump = Math.max(jump, Math.hypot(km - far, a.high - high)); far = km; high = a.high; }
        is("the way up has no jumps", climbs && jump < 9, true);
        for (double t = r.apart, was = -1; t < r.lands; t++) { Launch.Spot a = l.back(r, t); if (was >= 0) jump = Math.max(jump, Math.abs(a.high - was)); was = a.high; }
        is("nor the way back", jump < 9, true);
        String steps = "";
        for (Object[] o : l.steps()) steps += o[0] + "; ";
        is("steps", steps, "Liftoff; Booster lets go; Entry burn; Landing burn; Booster lands on the ship; In orbit; ");

        // What burns when, and which way it points, for each kind of landing.
        String[] burns = {"entry, landing", "boostback, entry, landing", "boostback, entry, landing", "boostback, landing", "entry, landing"};
        for (int i = 0; i < burns.length; i++) {
            Launch f = Launch.example(i).rehearsal(net);
            Launch.Return b = f.returns.get(0);
            String found = "", name = f.name() + (i == Launch.TO_LAND ? " to land" : "");
            boolean was = false, smooth = true, bottom = true;
            double before = f.lean(b.apart);
            for (double t = b.apart; t < b.lands; t += 0.5) {
                boolean on = f.burning(b, t);
                if (on && !was) found += (found.isEmpty() ? "" : ", ") + (t < b.apart + 60 ? "boostback" : t < b.lands - 60 ? "entry" : "landing");
                was = on;
                double lean = f.lean(b, t);
                smooth &= Math.abs(lean - before) < 20;
                before = lean;
                Launch.Spot one = f.back(b, t), two = f.back(b, t + 0.5);
                // Falling fast, and high up: engines ahead, so the nose leans away from where it goes.
                if (t > b.turned + 70 && t > b.apart + 60 && one.high > 20 && one.high > two.high) bottom &= b.kind == Launch.SHIP ? lean < -10 : lean > 3 || t > b.lights - 40;
            }
            is(name + ": its burns", found, burns[i]);
            is(name + ": turns smoothly, engines ahead, upright to land", smooth && bottom && Math.abs(f.lean(b, b.lights)) < 1, true);
            is(name + ": level to fly back", b.boost == 0 || Math.abs(f.lean(b, b.turned - 1) + 90) < 1, true);
            is(name + ": the second stage takes over", !f.burning((f.burnt + f.split) / 2) && f.burning(f.lit + 1) && !f.burning(f.inOrbit + 1), true);
            if (b.kind == Launch.PAD) is(name + ": down on its pad", Geo.km(f.back(b, b.lands).lat, f.back(b, b.lands).lon, b.lat, b.lon) < 1, true);
        }

        Launch odd = Launch.example(); odd.times.put("SECO-1", 14400); odd.times.put("Stage 1 Landing", 90000); odd.settle();
        is("odd times are left out", odd.done() < 1200, true);
        odd.times.put("Stage 1 Landing", 160); odd.settle();
        Launch.Spot low = odd.back(odd.returns.get(0), 300);
        is("a landing right after the parting too", !Double.isNaN(low.lat + low.high) && odd.returns.get(0).lands > odd.burnt + 200 && !Double.isNaN(odd.lean(odd.returns.get(0), 300)), true);
        is("no pad, no place", new Launch().lat, Double.NaN);

        String[][] kinds = {{"Falcon Heavy", "Falcon Heavy"}, {"Long March 3B/E", "Long March 3B"}, {"Long March 10A", "Long March 10A"}, {"Long March 10", "Long March 10"}, {"Minotaur IV", "Minotaur IV"}, {"Long March 12A", "Long March 12"}, {"Atlas V N22", "Atlas V N"}, {"Starship V3", "Starship"}, {"Soyuz 2.1b/Fregat-M", "Soyuz 2.1b"}, {"Soyuz 2.1a", "Soyuz"}, {"Vulcan VC4S", "Vulcan"}, {"Nobody's Rocket", ""}};
        for (String[] k : kinds) is("drawn as: " + k[0], Rocket.of(k[0], false).kind, k[1]);
        is("boosters from the name", Rocket.of("Vulcan VC4S", false).boosters + " " + Rocket.of("Atlas V 551", false).boosters + " " + Rocket.of("Ariane 62", false).boosters, "4 5 2");

        Homecoming h = new Homecoming();
        h.title = "SpaceX Crew-13 Splashdown"; h.place = "Pacific Ocean, off San Diego"; h.lands = net; h.exact = true;
        is("a crew comes home", h.settle() + " " + h.ship + " " + h.where + " " + h.american, "true Crew Dragon off California true");
        Launch.Spot a = h.at(0), b = h.at(Homecoming.AIR);
        is("comes down where it says", Geo.km(a.lat, a.lon, h.lat, h.lon) < 1 && a.high < 0.1 && b.high > 90, true);
        h = new Homecoming(); h.title = "Cargo Dragon CRS-35 Splashdown"; h.place = "Pacific Ocean"; h.lands = net;
        is("cargo isn't a crew", h.settle(), false);
        System.out.println(failed == 0 ? "All right." : failed + " wrong.");
        if (failed > 0) System.exit(1);
    }
}
