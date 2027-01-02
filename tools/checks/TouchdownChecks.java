package com.flightframe;

import java.io.FileInputStream;

/** Heights by the real air pressure, and how an aircraft lands between two reports. The numbers are those of landings on January 2, 2027. */
public class TouchdownChecks {
    static int bad;
    static void is(String what, Object got, Object want) { if (!String.valueOf(want).equals(String.valueOf(got))) { bad++; System.out.println("WRONG " + what + ": " + got + ", not " + want); } }
    static void within(String what, double got, double from, double to) { if (!(got >= from && got <= to)) { bad++; System.out.println("WRONG " + what + ": " + got + ", not " + from + " to " + to); } }

    static Plane plane(String hex, double lat, double lon, float sent, float kt, float way, float climb, long at) {
        Plane p = new Plane();
        p.hex = hex; p.category = "A3"; p.lat = lat; p.lon = lon; p.speedKt = kt; p.trackDeg = way; p.climbFpm = climb; p.fixAt = at;
        p.altFt = p.baroFt = sent; p.byPressure = true;
        return p;
    }

    static Plane ground(double lat, double lon, float kt, float way, long at) { Plane p = plane("a1", lat, lon, 0, kt, way, 0, at); p.ground = true; p.byPressure = false; return p; }

    /** As Tracker.take does it. */
    static void take(Plane p, Plane n, Pressure air, Airports all, long now) { p.update(n, now); air.correct(p, all, now); p.judge(all, now); }

    public static void main(String[] a) throws Exception {
        Airports all = new Airports(new FileInputStream("assets/airports.txt"));
        Airports.Airport ord = all.find("KORD"), lhr = all.find("EGLL"), den = all.find("KDEN"), ams = all.find("EHAM");
        long t = 10000000;

        Pressure air = new Pressure();
        is("nobody has said anything", air.feet(41.9, -87.9, t), Float.NaN);
        for (int i = 0; i < 5; i++) { Plane p = plane("o" + i, 41.9 + i * 0.05, -88, 3000, 200, 90, 0, t); p.setHpa = i == 1 ? 990 : i == 2 ? 1013.6f : 1027.2f; air.hear(p); }
        within("Chicago, one wrong and one standard setting", air.feet(41.95, -87.9, t), 375, 385);
        is("not for Denver", air.feet(39.86, -104.67, t), Float.NaN);
        is("nor an hour later", air.feet(43.1, -87.9, t + 3600000), Float.NaN);
        Plane low = plane("x", 41.97, -87.95, 300, 130, 90, -700, t), high = plane("y", 41.97, -87.95, 37000, 450, 90, 0, t);
        air.correct(low, all, t); air.correct(high, all, t);
        within("a low one", low.altFt, 675, 690);
        is("one in cruise", high.altFt, 37000f);
        air.correct(low, all, t);
        within("again with the same report", low.altFt, 675, 690);
        is("paths stay as sent", low.sentFt(), 300f);
        air.report(lhr, 1002, t);
        within("London by its weather report", air.feet(51.4, -0.4, t), -312, -300);
        Plane under = plane("z", ams.lat, ams.lon, -150, 130, 180, -700, t);
        air.correct(under, all, t);
        is("nothing flies below the field, which may be below the sea", under.altFt, (float) ams.elevation);

        // Down to runway 27L at Heathrow: 267 feet above it as sent, really over it, then nothing for 40 seconds.
        Plane p = plane("a1", 51.4650, -0.42, 800, 140, 270, -750, t);
        p.update(p, t); air.correct(p, all, t); p.judge(all, t);
        within("400 feet up", p.altFt - lhr.elevation, 380, 430);
        is("in the air", p.down(), false);
        p.settle(t + 15000);
        within("comes down without a report", p.ftNow() - lhr.elevation, 180, 250);
        is("its speed stays until then", p.ktNow(), 140f);
        p.settle(t + 34000);
        is("touched down", p.down() + " " + p.rolls() + " " + p.ground + " " + p.airborne(), "true true false true");
        p.settle(t + 64000);
        within("slows", p.ktNow(), 60, 80);
        p.settle(t + 170000);
        is("stands", p.ktNow() + " " + p.rolls() + " " + p.down(), "0.0 false true");
        within("on the airport", Geo.km(p.showLat, p.showLon, lhr.lat, lhr.lon), 0, 3);

        // A report after all: it is taken over, and it goes on slowing from there.
        t += 200000;
        p = plane("a1", 51.4650, -0.45, 350, 130, 270, -700, t);
        p.update(p, t); air.correct(p, all, t); p.judge(all, t);
        take(p, ground(51.4649, -0.462, 93, 270, t + 12000), air, all, t + 12000);
        p.settle(t + 12100);
        within("heard at 93 knots", p.ktNow(), 92, 93.1);
        p.settle(t + 28000);
        within("16 s later, really 38 to 63", p.ktNow(), 45, 65);
        take(p, ground(51.4648, -0.48, 20, 270, t + 40000), air, all, t + 40000);
        is("taxis", p.landing == null && p.down() && !p.rolls(), true);

        // Around again, and off the ground.
        t += 200000;
        p = plane("a1", 51.4650, -0.44, 500, 140, 270, -700, t);
        p.update(p, t); air.correct(p, all, t); p.judge(all, t);
        is("will land", p.landing != null, true);
        take(p, plane("a1", 51.4650, -0.46, 800, 150, 270, 1500, t + 8000), air, all, t + 8000);
        p.settle(t + 60000);
        is("goes around", p.landing == null && !p.down(), true);
        p = ground(51.4650, -0.45, 90, 270, t);
        p.update(p, t); p.judge(all, t);
        is("one that takes off doesn't brake", p.landing, null);
        take(p, plane("a1", 51.4650, -0.47, 350, 160, 270, 0, t + 8000), air, all, t + 8000);
        is("nor just after", p.landing, null);

        // Over the field on the way to another one, far out, high up, and a helicopter.
        for (int i = 0; i < 4; i++) {
            p = plane("a1", i == 1 ? 51.465 : 51.4650, i == 1 ? -0.2 : -0.44, i == 0 ? 2800 : 650, i == 2 ? 300 : 140, 270, -700, t);
            if (i == 3) p.category = "A7";
            p.update(p, t); air.correct(p, all, t); p.judge(all, t);
            is("doesn't land, " + i, p.landing, null);
        }

        // A small one that never says that it is down.
        p = plane("a1", den.lat, den.lon, den.elevation + 60, 12, 170, 0, t);
        p.update(p, t); air.correct(p, all, t); p.judge(all, t);
        is("down, though it doesn't say so", p.down() + " " + p.ground, "true false");

        if (bad > 0) { System.out.println(bad + " wrong"); System.exit(1); }
        System.out.println("all right");
    }
}
