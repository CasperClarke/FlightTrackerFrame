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
        // Seconds after liftoff. Its burns: to fly back from boost to turned, against the air from brake to braked, to land from lights
        // on. boost and brake are 0 where there is no such burn. entry: it meets the air.
        double apart, boost, turned, entry, brake, braked, lights, lands;
        private double x0, h0, vx, vh, back, falls;
        private double endLat, endLon;

        String onto() { return kind == SHIP ? "on the ship" : kind == PAD ? "back on land" : "in the sea"; }
    }

    /** Where something is: on the ground below it, how high in km, how fast in km a second and which way. */
    static final class Spot { double lat, lon, high, fast, course; }

    String id = "", mission = "", rocket = "", maker = "", pad = "", orbit = "";
    int status = UNSET, site;
    long net, windowEnd;       // Clock milliseconds. net: liftoff, as planned or as it was.
    boolean exact;             // The time is known to the minute.
    int known = 1;             // How well, by the list's numbers: 1 to the minute, 2 the hour, 3 to 5 the day, 6 the week, 7 the month, 8 to 11 the quarter.
    boolean american, ship;    // ship: with a capsule on top.
    String reason = "";        // What went wrong.
    double lat = Double.NaN, lon = Double.NaN;
    final Map<String, Integer> times = new HashMap<>();  // Of the plan, by the list's names, in seconds after liftoff.
    final List<Return> returns = new ArrayList<>();
    Rocket kind;
    double course;             // Which way it leaves.
    double apart, burnt, split, lit, open, inOrbit;  // Seconds after liftoff: boosters off, engines off, stages apart, the next one's engine on, nose cone off.
    private double farAtBurnt, highAtBurnt, outAtBurnt, upAtBurnt, highest;
    boolean practice;

    // The livery file's lists come first, see Tables.
    // Launch sites by the list's numbers: name, region, usual tilt of low orbits, and whether low and polar orbits start southward.
    private static final Object[][] SITES = {{11, "Vandenberg", "California", 70.0, true, true}, {12, "Cape Canaveral", "Florida", 51.6, false, true}, {27, "Kennedy Space Center", "Florida", 51.6, false, true},
        {21, "Wallops Island", "Virginia", 45.0, true, true}, {143, "Starbase", "Texas", 26.5, true, true}, {10, "Mahia", "New Zealand", 45.0, true, true}, {8, "Wenchang", "China", 86.5, true, true}, {17, "Jiuquan", "China", 41.5, true, true},
        {16, "Xichang", "China", 86.5, true, true}, {19, "Taiyuan", "China", 86.5, true, true}, {185, "Haiyang", "China", 50.0, true, true}, {6, "Plesetsk", "Russia", 62.8, false, false}, {15, "Baikonur", "Kazakhstan", 51.6, false, false},
        {18, "Vostochny", "Russia", 51.6, false, false}, {13, "Kourou", "French Guiana", 51.6, false, false}, {26, "Tanegashima", "Japan", 51.6, true, true}, {24, "Uchinoura", "Japan", 31.0, true, true}, {14, "Sriharikota", "India", 45.0, true, true},
        {161, "And\u00f8ya", "Norway", 97.0, false, false}, {157, "SaxaVord", "Shetland", 97.0, false, false}, {166, "Kii", "Japan", 97.0, true, true}, {181, "Bowen", "Australia", 97.0, true, true}};
    // Tilt of the orbit by Starlink group.
    private static final double[] STARLINK = {0, 53, 70, 97.6, 53.2, 43, 43, 53, 53, 53, 53.2, 53, 43, 43, 43, 70, 0, 97.6};
    private static final Object[][] TILTS = {{"Shenzhou|Tianzhou", 41.5}, {"Crew-\\d|CRS|Dragon|Cygnus|Starliner|Progress|Soyuz MS|Ax-\\d|Axiom|Dream Chaser", 51.6}, {"OneWeb", 87.9}, {"Amazon Leo|Kuiper", 51.9}};

    private Object[] place() {
        for (String[] f : Tables.of("site")) if (Integer.parseInt(f[0]) == site) return new Object[] {site, f[1], f[2], Double.parseDouble(f[3]), Tables.yes(f[4]), Tables.yes(f[5])};
        for (Object[] s : SITES) if ((Integer) s[0] == site) return s;
        return null;
    }

    /** The tilt of the orbits of a group of Starlink satellites, or 0. */
    private static double starlink(int group) {
        for (String[] f : Tables.of("starlink")) if (Integer.parseInt(f[0]) == group) return Double.parseDouble(f[1]);
        return group < STARLINK.length ? STARLINK[group] : 0;
    }

    /** The tilt that goes with the name of a mission, or 0. */
    private static double tilt(String mission) {
        for (String[] f : Tables.of("tilt")) if (Pattern.compile(f[0]).matcher(mission).find()) return Double.parseDouble(f[1]);
        for (Object[] t : TILTS) if (Pattern.compile((String) t[0]).matcher(mission).find()) return (Double) t[1];
        return 0;
    }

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
        kind.mission = mission;
        burnt = time(kind.burnt, "MECO", "Stage 2 Separation");
        apart = kind.boosters == 0 ? 0 : Math.min(burnt, time(kind.apart, "Boosters Separation", "Booster Separation", "SRB Separation", "SBECO", "BECO"));
        inOrbit = Math.max(burnt + 10, time(Math.max(kind.orbit, (int) burnt + 10), "SECO-1", "SECO"));
        split = Math.max(burnt, Math.min(Math.min(burnt + 15, inOrbit - 5), time((int) burnt + 3, "Stage 2 Separation")));
        lit = Math.max(burnt, Math.min(inOrbit - 5, time((int) split + (kind.nose == Rocket.SHIP ? 0 : 6), "SES-1")));
        open = time((int) burnt + 40, "Fairing Separation");
        course = way();
        // The first stage steepens out: height and distance grow as powers of time that give a Falcon 9 its known 65 km up and 2 km a second.
        double k = burnt / 146;
        highAtBurnt = Math.min(160, 66 * Math.pow(k, 0.7));
        outAtBurnt = Math.min(7.6, 1.86 * Math.pow(k, 1.15));
        farAtBurnt = outAtBurnt * burnt / 3.4;
        boolean home = false;
        for (Return r : returns) home |= !r.side && near(r);
        if (home) { outAtBurnt *= 0.75; farAtBurnt *= 0.75; }  // One that has to fly back goes up more steeply.
        upAtBurnt = highAtBurnt * 2.1 / burnt;
        steady = apart > 0 && burnt > 146;
        if (steady) { double e = Math.exp(-(burnt - 146) * UP / MORE); highAtBurnt = 66 + MORE * (1 - e); upAtBurnt = UP * e; }
        highest = Math.max(highAtBurnt + 15, 185);
        for (Return r : returns) {
            boolean near = near(r), star = kind.nose == Rocket.SHIP, side = r.side;
            r.apart = side && apart > 0 ? apart : split;
            r.lands = time((int) (r.apart + (near ? 335 : 360)), side ? "Boosters Landing" : "Stage 1 Landing", side ? "Stage 1 Landing" : "Stage 1 Splashdown");
            r.lands = Math.max(r.lands, r.apart + 230);
            r.boost = r.turned = 0;
            if (near) {
                r.boost = Math.max(r.apart + 3, time((int) r.apart + (star ? 5 : 14), side ? "Boosters Boostback Burn Startup" : "Booster Boostback Burn Startup"));
                r.turned = time((int) r.boost + (star ? 38 : 58), side ? "Boosters Boostback Burn Shutdown" : "Booster Boostback Burn Shutdown");
                r.boost = Math.min(r.boost, r.apart + 40);
                r.turned = Math.max(r.boost + 10, Math.min(r.turned, r.lands - 150));
            }
            r.lights = Math.max(r.lands - 60, Math.min(r.lands - 8, time((int) r.lands - 24, side ? "Boosters Landing Burn" : "Stage 1 Landing Burn")));
            r.brake = r.braked = 0;
            r.entry = r.lands - 80;
            if (!star) {  // Starship's booster needs no burn against the air.
                r.brake = Math.min(r.lands - 60, time((int) r.lands - (near ? 100 : 137), side ? "Boosters Entry Burn Startup" : "Entry Burn Startup"));
                if (r.brake <= Math.max(r.apart + 50, r.turned + 30)) r.brake = r.lands - 100;
                r.braked = Math.min(r.lights - 10, Math.max(r.brake + 5, time((int) r.brake + (near ? 17 : 24), side ? "Boosters Entry Burn Shutdown" : "Entry Burn Shutdown")));
                r.entry = r.brake;
            }
            Spot s = first(r.apart);
            r.x0 = first(r.apart, true); r.h0 = s.high;
            r.vx = (first(r.apart, true) - first(r.apart - 1, true));
            double end = !Double.isNaN(r.out) ? r.out : near ? 0 : 600, fall = r.lands - r.entry;
            if (near && !Double.isNaN(r.lat)) end = along(r.lat, r.lon);
            // After its burn it goes at one speed until it meets the air, and slows down evenly from there.
            double on = near ? r.boost - r.apart : 0, turn = near ? r.turned - r.boost : 20;
            r.back = (r.x0 + r.vx * on + r.vx * turn / 2 - end) / (turn / 2 + r.entry - r.apart - on - turn + fall / 2.5);
            double t = r.entry - r.apart;
            r.vh = (ENTRY_KM - r.h0) / t + G * t / 2;
            r.out = end;
            double[] there = Double.isNaN(r.lat) ? ahead(end) : new double[] {r.lat, r.lon};
            r.endLat = there[0]; r.endLon = there[1];
            r.falls = nose(r, r.entry);
        }
    }

    /** Whether it flies back to where it came from. Starship's booster does so for a landing at sea too. */
    private boolean near(Return r) { return r.kind == PAD || !Double.isNaN(r.out) && r.out < 30 || kind.nose == Rocket.SHIP && !(r.out > 100); }

    private static final double G = 0.00981, ENTRY_KM = 55, UP = 0.95, MORE = 94;  // UP: how fast it climbs after 146 s. MORE: how much higher the first stage can get.
    private boolean steady;  // Its first stage burns on for long after the side boosters.

    /** Which way it leaves, from the tilt of its orbit: the sine of the course is cos(tilt) / cos(latitude). */
    private double way() {
        Object[] s = place();
        double tilt = s == null ? Math.max(51.6, Math.abs(lat)) : (Double) s[3];
        boolean south = s == null || (Boolean) s[4];
        Matcher m = Pattern.compile("Starlink Group (\\d+)").matcher(mission);
        if (orbit.equals("SSO") || orbit.equals("PO")) { tilt = orbit.equals("SSO") ? 97.6 : 88; south = s == null || (Boolean) s[5]; }
        else if (orbit.equals("MEO")) tilt = 55;
        else if (!orbit.equals("LEO") && !orbit.isEmpty() && !orbit.equals("N/A") && !orbit.equals("Elliptical")) { tilt = Math.abs(lat); }
        else {
            double known = m.find() && m.group(1).length() < 5 ? starlink(Integer.parseInt(m.group(1))) : 0;
            if (known > 0 && (known < 50 || known > 90)) south = true;
            if (known == 0) known = tilt(mission);
            if (known > 0) tilt = known;
        }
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
        if (t <= burnt) return far ? farAtBurnt * Math.pow(t / burnt, 3.4) : steady ? t < 146 ? 66 * Math.pow(t / 146, 2.1) : 66 + MORE * (1 - Math.exp(-(t - 146) * UP / MORE)) : highAtBurnt * Math.pow(t / burnt, 2.1);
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
        double u = t - r.apart, on = r.boost > 0 ? r.boost - r.apart : 0, turn = r.boost > 0 ? r.turned - r.boost : 20, end = r.apart + on + turn, fall = r.lands - r.entry, v = -r.back;
        if (!far) {
            if (t <= r.entry) return r.h0 + r.vh * u - G * u * u / 2;
            double down = G * (r.entry - r.apart) - r.vh, p = Math.max(1.3, Math.min(4, down * fall / ENTRY_KM));
            return ENTRY_KM * Math.pow(Math.max(0, 1 - (t - r.entry) / fall), p);
        }
        if (u <= on) return r.x0 + r.vx * u;
        double at = r.x0 + r.vx * on;
        u -= on;
        if (u <= turn) return at + r.vx * u + (v - r.vx) * u * u / (2 * turn);
        at += (r.vx + v) * turn / 2;
        if (t <= r.entry) return at + v * (t - end);
        at += v * (r.entry - end);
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

    /** Whether its engines burn. In between it only falls. */
    boolean burning(Return r, double t) {
        return r.boost > 0 && t >= r.boost && t < r.turned || r.brake > 0 && t >= r.brake && t < r.braked || t >= r.lights && t < r.lands;
    }

    /** Whether the engines of the rocket itself burn, those of the first stage or later those of the second. */
    boolean burning(double t) { return t > -3 && t < burnt || t >= Math.max(lit, split) && t < inOrbit; }

    // Nobody tells how a rocket is turned from second to second. These angles follow from where it moves: on the way up the
    // nose goes ahead, on the way down the engines do. To fly back it lies level with its engines ahead.

    /** How far the rocket's nose leans from upright toward where it goes, in degrees. */
    double lean(double t) {
        if (t <= 2) return 0;
        double up = first(t, false) - first(t - 1, false), out = first(t, true) - first(t - 1, true);
        return Math.min(86, Math.toDegrees(Math.atan2(out, Math.max(0, up)))) * RocketArt.ease((t - 8) / 20);
    }

    /** With the engines ahead: where its nose points when it falls. */
    private double nose(Return r, double t) { return Math.toDegrees(Math.atan2(back(r, t - 1, true) - back(r, t, true), Math.max(0.02, back(r, t - 1, false) - back(r, t, false)))); }

    /** The same for a booster that comes back: less than 0 when its nose points back to where it came from. */
    double lean(Return r, double t) {
        double from = lean(r.apart), falls = t < r.entry ? r.falls : nose(r, Math.min(t, r.lands - 1));
        if (r.boost > 0) {
            double flip = Math.max(5, r.boost + 1 - r.apart);
            if (t < r.turned) return from + (-90 - from) * RocketArt.ease((t - r.apart - 1) / flip);
            from = -90;
            falls = from + (falls - from) * RocketArt.ease((t - r.turned) / Math.min(60, r.entry - r.turned));
        } else falls = from + (falls - from) * RocketArt.ease((t - r.apart - 3) / 45);
        double since = Math.max(r.entry, r.braked);
        return falls * RocketArt.ease((r.lights - t) / (r.lights - since));  // The air rights it, and its landing burn finds it upright.
    }

    /** Whether the rocket has left, as far as the list knows. */
    boolean up() { return status == FLYING || status == SUCCESS || status == PARTIAL || status == DEPLOYED; }

    double since(long now) { return (now - net) / 1000.0; }

    /** One that only goes up and comes down again. The way to orbit that is worked out here isn't its way, so it is never on the map. */
    boolean hop() { return orbit.equals("Sub"); }

    /** The day and time as far as they are known: "Sat, Jan 2, 12:38 PM EST", "Fri, Jan 29" or "January". */
    String when(Prefs prefs) {
        if (known <= 1) return day("EEE, MMM d", false) + ", " + prefs.time(net, zone());
        if (known == 2) return day("EEE, MMM d", false) + ", about " + prefs.time(net, zone());
        if (known <= 5) return day("EEE, MMM d", true);  // Only a day, which has no time zone.
        if (known == 6) return "Around " + day("MMM d", true);
        if (known == 7) return day("MMMM", true);
        if (known <= 11) return new String[] {"January to March", "April to June", "July to September", "October to December"}[known - 8];
        return day("yyyy", true);
    }

    /** The clock at the pad, or null. */
    Times.Zone zone() { return Times.at(lat, lon); }

    /** plain: only a day is known, which has no time zone. Else the date at the pad. */
    String day(String how, boolean plain) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(how, java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        Times.Zone z = plain ? null : zone();
        return f.format(new java.util.Date(net + (plain ? 0 : z == null ? java.util.TimeZone.getDefault().getOffset(net) : z.offset(net))));
    }

    /** How long until it leaves, or how it stands. seconds: also when it is days away. */
    String left(long now, boolean seconds) {
        double t = since(now);
        if (status == FAILURE) return "Failed";
        if (up()) return hop() ? "Launched" : t < inOrbit ? "Flying" : "In orbit";
        if (status == HOLD) return "On hold";
        if (!exact) return "Time not set";
        if (t >= 0) return "Due now";
        long s = (long) Math.ceil(-t);
        return s < 86400 ? Scene.clock(s) : String.format(java.util.Locale.US, seconds ? "%dd %d:%02d:%02d" : "%dd %d:%02d", s / 86400, s / 3600 % 24, s / 60 % 60, s % 60);
    }

    /** Whether it belongs on the list of coming launches: until some time after it was due, as the list may be old. */
    boolean coming(long now) { return since(now) < (up() || status == FAILURE ? 1800 : exact ? 3600 : 86400); }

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
        if (burnt < inOrbit - 10) out.add(new Object[] {main != null ? "Booster lets go" : "First stage drops off", split});
        for (Return r : new Return[] {side, main}) if (r != null) {
            String who = r.side && main != null ? "Side boosters: " : "";
            if (r.boost > 0) out.add(new Object[] {who + (who.isEmpty() ? "Boostback burn" : "boostback burn"), r.boost});
            if (r.brake > 0) out.add(new Object[] {who + (who.isEmpty() ? "Entry burn" : "entry burn"), r.brake});
            out.add(new Object[] {who + (who.isEmpty() ? "Landing burn" : "landing burn"), r.lights});
        }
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

    // To try out: the name of the rocket, its maker, pad and site, where that is, the mission, its times, then for each booster that comes back whether it is a side one, where it lands and how far out.
    private static final Object[][] EXAMPLES = {
        {"Falcon 9 Block 5", "SpaceX", "Space Launch Complex 4E", 11, 34.632, -120.611, "Starlink Group 15-19", "MECO", 146, "Stage 2 Separation", 149, "SES-1", 156, "Fairing Separation", 178, "Entry Burn Startup", 361, "Entry Burn Shutdown", 384, "Stage 1 Landing Burn", 478, "Stage 1 Landing", 501, "SECO-1", 519},
        {"Falcon 9 Block 5", "SpaceX", "Space Launch Complex 4E", 11, 34.632, -120.611, "Landing back on land", "MECO", 131, "Stage 2 Separation", 135, "SES-1", 142, "Booster Boostback Burn Startup", 148, "Fairing Separation", 177, "Booster Boostback Burn Shutdown", 205, "Entry Burn Startup", 369, "Entry Burn Shutdown", 386, "Stage 1 Landing Burn", 447, "Stage 1 Landing", 472, "SECO-1", 500},
        {"Falcon Heavy", "SpaceX", "Launch Complex 39A", 27, 28.608, -80.604, "Two boosters land together", "Boosters Separation", 147, "Boosters Boostback Burn Startup", 162, "Boosters Boostback Burn Shutdown", 227, "MECO", 231, "Stage 2 Separation", 234, "SES-1", 240, "Fairing Separation", 257, "Boosters Entry Burn Startup", 389, "Boosters Entry Burn Shutdown", 397, "Boosters Landing Burn", 450, "Boosters Landing", 467, "SECO-1", 520},
        {"Starship V3", "SpaceX", "Orbital Launch Pad 2", 143, 25.996, -97.157, "Caught by the tower", "MECO", 138, "Stage 2 Separation", 140, "Booster Boostback Burn Startup", 145, "Booster Boostback Burn Shutdown", 182, "Stage 1 Landing Burn", 364, "Stage 1 Landing", 389, "SECO-1", 488},
        {"New Glenn", "Blue Origin", "Launch Complex 36A", 12, 28.470, -80.540, "Landing on its ship", "MECO", 185, "Stage 2 Separation", 189, "SES-1", 197, "Fairing Separation", 230, "Entry Burn Startup", 408, "Entry Burn Shutdown", 438, "Stage 1 Landing Burn", 507, "Stage 1 Landing", 549, "SECO-1", 773}};
    // For each: how many come back, whether they are side boosters, where to, the place's name, and how far out or where.
    private static final Object[][] LANDINGS = {{1, false, SHIP, "Of Course I Still Love You", 574.0}, {1, false, PAD, "Landing Zone 4", 34.633, -120.615}, {2, true, PAD, "Landing Zone 40", 28.563, -80.575}, {1, false, PAD, "Orbital Launch Pad 2", 25.9966, -97.1583}, {1, false, SHIP, "Jacklyn", 603.5}};
    static final int TO_SHIP = 0, TO_LAND = 1, HEAVY = 2, STARSHIP = 3, GLENN = 4;

    /** One to try out: a Falcon 9 to its ship while the list isn't there, or another that shows what this one doesn't. */
    static Launch example(int which) {
        Object[] e = EXAMPLES[which], to = LANDINGS[which];
        Launch l = new Launch();
        l.rocket = (String) e[0]; l.maker = (String) e[1]; l.pad = (String) e[2]; l.site = (Integer) e[3]; l.lat = (Double) e[4]; l.lon = (Double) e[5]; l.mission = (String) e[6]; l.orbit = "LEO";
        for (int i = 7; i < e.length; i += 2) l.times.put((String) e[i], (Integer) e[i + 1]);
        for (int i = 0; i < (Integer) to[0]; i++) {
            Return r = new Return();
            r.side = (Boolean) to[1]; r.kind = (Integer) to[2]; r.place = (String) to[3];
            if (to.length == 5) r.out = (Double) to[4]; else { r.lat = (Double) to[4]; r.lon = (Double) to[5]; }
            l.returns.add(r);
        }
        return l;
    }

    static Launch example() { return example(TO_SHIP); }
}
