package com.flightframe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One rocket launch as the launch list has it, and from that an estimate of where the rocket and its boosters are. Nobody
 * gives out a rocket's real position for free, so the way is worked out from the pad, the kind of orbit, the planned
 * times and how far out the booster lands.
 */
final class Launch {
    static final int GO = 1, UNSET = 2, SUCCESS = 3, FAILURE = 4, HOLD = 5, FLYING = 6, PARTIAL = 7, LIKELY = 8, DEPLOYED = 9;  // The list's own numbers.
    static final int SHIP = 1, PAD = 2, SEA = 3;

    /** A booster that comes back. */
    static final class Return {
        String place = "";                              // Of the ship or pad.
        int kind;
        boolean side, tried = true;                     // side: one of those beside the first stage.
        double lat = Double.NaN, lon = Double.NaN, out = Double.NaN;  // Where to, if known, and how many kilometers from the pad.
        Boolean landed;                                 // null until it is known.
        double apart, turned, entry, lands;             // Seconds after liftoff.
        private double x0, h0, vx, vh, back;
        private double endLat, endLon;

        String onto() { return kind == SHIP ? "on the ship" : kind == PAD ? "back on land" : "in the sea"; }
    }

    /** Where something is: on the ground below it, how high in km, how fast in km a second and which way. */
    static final class Spot { double lat, lon, high, fast, course; }

    String id = "", mission = "", rocket = "", maker = "", pad = "", orbit = "";
    int status = UNSET, site;
    long net, windowEnd;       // Clock milliseconds. net: liftoff, as planned or as it was.
    boolean exact;             // The time is known to the minute.
    boolean american, ship;    // ship: with a capsule on top.
    String reason = "";        // What went wrong.
    double lat = Double.NaN, lon = Double.NaN;
    final Map<String, Integer> times = new HashMap<>();  // Of the plan, by the list's names, in seconds after liftoff.
    final List<Return> returns = new ArrayList<>();
    Rocket kind;
    double course;             // Which way it leaves.
    double apart, burnt, inOrbit;  // Seconds after liftoff.
    private double farAtBurnt, highAtBurnt, outAtBurnt, upAtBurnt, highest;
    boolean practice;

    // Launch sites by the list's numbers: name, region, usual tilt of low orbits, and whether low and polar orbits start southward.
    private static final Object[][] SITES = {{11, "Vandenberg", "California", 70.0, true, true}, {12, "Cape Canaveral", "Florida", 51.6, false, true}, {27, "Kennedy Space Center", "Florida", 51.6, false, true},
        {21, "Wallops Island", "Virginia", 45.0, true, true}, {143, "Starbase", "Texas", 26.5, true, true}, {10, "Mahia", "New Zealand", 45.0, true, true}, {8, "Wenchang", "China", 86.5, true, true}, {17, "Jiuquan", "China", 41.5, true, true},
        {16, "Xichang", "China", 86.5, true, true}, {19, "Taiyuan", "China", 86.5, true, true}, {185, "Haiyang", "China", 50.0, true, true}, {6, "Plesetsk", "Russia", 62.8, false, false}, {15, "Baikonur", "Kazakhstan", 51.6, false, false},
        {18, "Vostochny", "Russia", 51.6, false, false}, {13, "Kourou", "French Guiana", 51.6, false, false}, {26, "Tanegashima", "Japan", 51.6, true, true}, {24, "Uchinoura", "Japan", 31.0, true, true}, {14, "Sriharikota", "India", 45.0, true, true},
        {161, "And\u00f8ya", "Norway", 97.0, false, false}, {157, "SaxaVord", "Shetland", 97.0, false, false}, {166, "Kii", "Japan", 97.0, true, true}, {181, "Bowen", "Australia", 97.0, true, true}};
    // Tilt of the orbit by Starlink group.
    private static final double[] STARLINK = {0, 53, 70, 97.6, 53.2, 43, 43, 53, 53, 53, 53.2, 53, 43, 43, 43, 70, 0, 97.6};
    private static final Object[][] TILTS = {{"Shenzhou|Tianzhou", 41.5}, {"Crew-\\d|CRS|Dragon|Cygnus|Starliner|Progress|Soyuz MS|Ax-\\d|Axiom|Dream Chaser", 51.6}, {"OneWeb", 87.9}, {"Amazon Leo|Kuiper", 51.9}};

    private Object[] place() { for (Object[] s : SITES) if ((Integer) s[0] == site) return s; return null; }

    /** "Vandenberg, California". */
    String from() { Object[] s = place(); return s == null ? pad : s[1] + ", " + s[2]; }
    String near() { Object[] s = place(); return s == null ? pad : (String) s[1]; }

    /** The short name: "Falcon 9", not "Falcon 9 Block 5". */
    String name() { return rocket.replaceFirst(" (Block \\d+\\w*|V\\d|Mk\\. \\w+|VC\\d\\w|Fregat.*|Briz.*)$", "").replaceFirst(" Block \\d+$", "").replaceFirst("^Space Launch System.*", "SLS").replaceFirst("^Launch Vehicle Mark-3.*", "LVM3").replaceFirst("^Kii-based.*", "Kairos"); }

    private static final int LONGEST = 40 * 60;  // Whatever comes later isn't the way to orbit, or a slip in the list.

    private int time(int otherwise, String... names) { for (String n : names) if (times.containsKey(n) && times.get(n) > 0 && times.get(n) <= LONGEST) return times.get(n); return otherwise; }

    /** Works out the rest once all has been read. */
    void settle() {
        kind = Rocket.of(rocket, ship);
        burnt = time(kind.burnt, "MECO", "Stage 2 Separation");
        apart = kind.boosters == 0 ? 0 : Math.min(burnt, time(kind.apart, "Boosters Separation", "Booster Separation", "SRB Separation", "SBECO", "BECO"));
        inOrbit = Math.max(burnt + 5, time(Math.max(kind.orbit, (int) burnt + 5), "SECO-1", "SECO"));
        course = way();
        // The first stage steepens out: height and distance grow as powers of time that give a Falcon 9 its known 65 km up and 2 km a second.
        double k = burnt / 146;
        highAtBurnt = Math.min(160, 66 * Math.pow(k, 0.7));
        outAtBurnt = Math.min(7.6, 1.86 * Math.pow(k, 1.15));
        farAtBurnt = outAtBurnt * burnt / 3.4;
        upAtBurnt = highAtBurnt * 2.1 / burnt;
        highest = Math.max(highAtBurnt + 15, 185);
        for (Return r : returns) {
            boolean near = r.kind == PAD || !Double.isNaN(r.out) && r.out < 30;
            r.apart = r.side && apart > 0 ? apart : burnt;
            r.turned = time((int) r.apart + (near ? 55 : 20), r.side ? "Boosters Boostback Burn Shutdown" : "Booster Boostback Burn Shutdown");
            r.lands = time((int) (r.apart + (near ? 335 : 360)), r.side ? "Boosters Landing" : "Stage 1 Landing", r.side ? "Stage 1 Landing" : "Stage 1 Splashdown");
            r.lands = Math.max(r.lands, r.apart + 230);
            r.turned = Math.min(r.turned, r.lands - 200);
            r.entry = Math.min(r.lands - 60, time((int) r.lands - 137, r.side ? "Boosters Entry Burn Startup" : "Entry Burn Startup"));
            if (r.entry <= r.turned + 30) r.entry = r.lands - 100;
            Spot s = first(r.apart);
            r.x0 = first(r.apart, true); r.h0 = s.high;
            r.vx = (first(r.apart, true) - first(r.apart - 1, true));
            double end = !Double.isNaN(r.out) ? r.out : near ? 0 : 600, turn = r.turned - r.apart, fall = r.lands - r.entry;
            if (near && !Double.isNaN(r.lat)) end = along(r.lat, r.lon);
            // After its turn it goes at one speed until it meets the air, and slows down evenly from there.
            r.back = (r.x0 + r.vx * turn / 2 - end) / (turn / 2 + r.entry - r.turned + fall / 2.5);
            double t = r.entry - r.apart;
            r.vh = (ENTRY_KM - r.h0) / t + G * t / 2;
            r.out = end;
            double[] on = Double.isNaN(r.lat) ? ahead(end) : new double[] {r.lat, r.lon};
            r.endLat = on[0]; r.endLon = on[1];
        }
    }

    private static final double G = 0.00981, ENTRY_KM = 55;

    /** Which way it leaves, from the tilt of its orbit: the sine of the course is cos(tilt) / cos(latitude). */
    private double way() {
        Object[] s = place();
        double tilt = s == null ? Math.max(51.6, Math.abs(lat)) : (Double) s[3];
        boolean south = s == null || (Boolean) s[4];
        Matcher m = Pattern.compile("Starlink Group (\\d+)").matcher(mission);
        if (orbit.equals("SSO") || orbit.equals("PO")) { tilt = orbit.equals("SSO") ? 97.6 : 88; south = s == null || (Boolean) s[5]; }
        else if (orbit.equals("MEO")) tilt = 55;
        else if (!orbit.equals("LEO") && !orbit.isEmpty() && !orbit.equals("N/A") && !orbit.equals("Elliptical")) { tilt = Math.abs(lat); }
        else if (m.find() && Integer.parseInt(m.group(1)) < STARLINK.length && STARLINK[Integer.parseInt(m.group(1))] > 0) {
            tilt = STARLINK[Integer.parseInt(m.group(1))];
            if (tilt < 50 || tilt > 90) south = true;
        } else for (Object[] t : TILTS) if (Pattern.compile((String) t[0]).matcher(mission).find()) { tilt = (Double) t[1]; break; }
        double sin = Math.cos(Math.toRadians(tilt)) / Math.cos(Math.toRadians(lat));
        double c = Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, sin))));
        return ((south ? 180 - c : c) + 360) % 360;
    }

    /** The place this many kilometers along its way. */
    double[] ahead(double km) {
        double d = km / 6371, a = Math.toRadians(lat), b = Math.toRadians(course);
        double la = Math.asin(Math.sin(a) * Math.cos(d) + Math.cos(a) * Math.sin(d) * Math.cos(b));
        double lo = Math.toRadians(lon) + Math.atan2(Math.sin(b) * Math.sin(d) * Math.cos(a), Math.cos(d) - Math.sin(a) * Math.sin(la));
        return new double[] {Math.toDegrees(la), (Math.toDegrees(lo) + 540) % 360 - 180};
    }

    /** How far along the way a place beside it is. */
    private double along(double la, double lo) { return Geo.km(lat, lon, la, lo) * Math.cos(Math.toRadians(Geo.bearing(lat, lon, la, lo) - course)); }

    private double first(double t, boolean far) {
        if (t <= 0) return 0;
        if (t <= burnt) return far ? farAtBurnt * Math.pow(t / burnt, 3.4) : highAtBurnt * Math.pow(t / burnt, 2.1);
        double all = inOrbit - burnt, s = Math.min(1, (t - burnt) / all);
        if (far) return farAtBurnt + outAtBurnt * (t - burnt) + (7.6 - outAtBurnt) * all * (Math.pow(s, 2.25) / 2.25) + (t > inOrbit ? (7.6 - outAtBurnt) * (t - inOrbit) : 0);
        double p = Math.max(1, Math.min(6, upAtBurnt * all / (highest - highAtBurnt)));
        return highest - (highest - highAtBurnt) * Math.pow(1 - s, p);
    }

    /** The rocket itself, this many seconds after liftoff. */
    Spot first(double t) {
        double far = first(t, true), high = first(t, false);
        Spot s = new Spot();
        double[] at = ahead(far), on = ahead(far + 5);
        s.lat = at[0]; s.lon = at[1]; s.high = high;
        s.course = Geo.bearing(at[0], at[1], on[0], on[1]);
        s.fast = t <= 0 ? 0 : Math.hypot(far - first(t - 0.5, true), high - first(t - 0.5, false)) * 2;
        return s;
    }

    private static double back(Return r, double t, boolean far) {
        double u = t - r.apart, turn = r.turned - r.apart, fall = r.lands - r.entry, v = -r.back;
        if (!far) {
            if (t <= r.entry) return r.h0 + r.vh * u - G * u * u / 2;
            double down = G * (r.entry - r.apart) - r.vh, p = Math.max(1.3, Math.min(4, down * fall / ENTRY_KM));
            return ENTRY_KM * Math.pow(Math.max(0, 1 - (t - r.entry) / fall), p);
        }
        if (u <= turn) return r.x0 + r.vx * u + (v - r.vx) * u * u / (2 * turn);
        double at = r.x0 + (r.vx + v) * turn / 2;
        if (t <= r.entry) return at + v * (t - r.turned);
        at += v * (r.entry - r.turned);
        return at + v * fall / 2.5 * (1 - Math.pow(Math.max(0, 1 - (t - r.entry) / fall), 2.5));
    }

    /** A booster on its way back. */
    Spot back(Return r, double t) {
        t = Math.min(t, r.lands);
        double far = back(r, t, true), high = back(r, t, false);
        Spot s = new Spot();
        double[] at = ahead(far), end = ahead(r.out);
        // Its pad may lie a little beside the way: over there bit by bit.
        double k = (t - r.apart) / (r.lands - r.apart);
        s.lat = at[0] + (r.endLat - end[0]) * k;
        s.lon = at[1] + (r.endLon - end[1]) * k;
        s.high = Math.max(0, high);
        s.course = (course + (far < back(r, t - 1, true) ? 180 : 0)) % 360;
        s.fast = t >= r.lands ? 0 : Math.hypot(back(r, t + 0.5, true) - far, back(r, t + 0.5, false) - high) * 2;
        return s;
    }

    double[] target(Return r) { return new double[] {r.endLat, r.endLon}; }

    /** Whether its engines burn: to turn round, to brake as it meets the air, and to land. */
    boolean burning(Return r, double t) {
        return r.turned - r.apart > 25 && t > r.apart + 8 && t < r.turned || t > r.entry && t < r.entry + 22 || t > r.lands - 23 && t < r.lands;
    }

    /** Whether the rocket has left, as far as the list knows. */
    boolean up() { return status == FLYING || status == SUCCESS || status == PARTIAL || status == DEPLOYED; }

    double since(long now) { return (now - net) / 1000.0; }

    /** When there is nothing more to see: in orbit and all boosters down. */
    double done() {
        double t = inOrbit;
        for (Return r : returns) t = Math.max(t, r.lands);
        return t + 20;
    }

    static final int LEAD = 5 * 60, WAIT = 15 * 60;  // Shown this long before, and at most this long without word of the liftoff.

    /** Whether it is on now. */
    boolean on(long now) {
        double t = since(now);
        if (status == FAILURE) return false;
        if (up()) return t >= 0 && t < done();
        return exact && (status == GO || status == HOLD) && t >= -LEAD && t < WAIT;
    }

    /** What happens when: words, and seconds after liftoff. */
    List<Object[]> steps() {
        List<Object[]> out = new ArrayList<>();
        out.add(new Object[] {"Liftoff", 0.0});
        int sides = 0;
        Return main = null, side = null;
        for (Return r : returns) if (r.side) { sides++; side = r; } else main = r;
        if (kind.boosters > 0 && apart > 0) out.add(new Object[] {kind.boosters == 1 ? "Side booster drops off" : "Side boosters drop off", apart});
        if (burnt < inOrbit - 10) out.add(new Object[] {main != null ? "Booster lets go" : "First stage drops off", burnt});
        if (side != null) out.add(new Object[] {(sides == 1 ? "Booster lands " : "Boosters land ") + side.onto(), side.lands});
        if (main != null) out.add(new Object[] {kind.caught && main.kind == PAD ? "Booster is caught by the tower" : "Booster lands " + main.onto(), main.lands});
        out.add(new Object[] {"In orbit", inOrbit});
        java.util.Collections.sort(out, (a, b) -> Double.compare((Double) a[1], (Double) b[1]));
        return out;
    }

    /** A copy that leaves at another time, to try it out. */
    Launch rehearsal(long at) {
        Launch l = new Launch();
        l.id = "practice"; l.mission = mission; l.rocket = rocket; l.maker = maker; l.pad = pad; l.orbit = orbit; l.site = site;
        l.american = l.exact = l.practice = true; l.ship = ship; l.lat = lat; l.lon = lon;
        l.status = GO; l.net = at; l.windowEnd = at;
        l.times.putAll(times);
        for (Return r : returns) { Return n = new Return(); n.place = r.place; n.kind = r.kind; n.side = r.side; n.lat = r.lat; n.lon = r.lon; n.out = r.out; l.returns.add(n); }
        l.settle();
        return l;
    }

    /** One to try out while the list isn't there: a Falcon 9 from California that lands on its ship. */
    static Launch example() {
        Launch l = new Launch();
        l.mission = "Starlink Group 15-19"; l.rocket = "Falcon 9 Block 5"; l.maker = "SpaceX"; l.pad = "Space Launch Complex 4E"; l.orbit = "LEO"; l.site = 11; l.lat = 34.632; l.lon = -120.611;
        Object[] t = {"MECO", 146, "Stage 2 Separation", 154, "Entry Burn Startup", 364, "Stage 1 Landing", 503, "SECO-1", 519};
        for (int i = 0; i < t.length; i += 2) l.times.put((String) t[i], (Integer) t[i + 1]);
        Return r = new Return();
        r.kind = SHIP; r.place = "Of Course I Still Love You"; r.out = 574;
        l.returns.add(r);
        return l;
    }
}
