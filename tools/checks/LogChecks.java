package com.flightframe;

import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Tries out how the flight log cuts paths into flights and puts them together. Run it in this folder: it reads assets/airports.txt. */
public final class LogChecks {
    private static int bad;
    private static Airports airports;
    private static void is(String what, Object got, Object want) { if (!String.valueOf(want).equals(String.valueOf(got))) { bad++; System.out.println("WRONG " + what + ": " + got + ", not " + want); } }

    /** A straight way between two places, up to a height and down again. up, down: whether its ends were heard. */
    private static List<Track.Fix> fly(double t, double[] a, double[] b, int minutes, float high, boolean up, boolean down) {
        List<Track.Fix> out = new ArrayList<>();
        for (int i = 0; i <= minutes * 2; i++) {
            double k = i / (minutes * 2.0), hill = Math.min(1, Math.min(k, 1 - k) * 5);
            if (!up && k < 0.15 || !down && k > 0.85) continue;
            out.add(new Track.Fix(t + i * 30, a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k, i == 0 || i == minutes * 2 ? 0 : (float) (300 + high * hill)));
        }
        return out;
    }

    private static List<Track.Fix> both(List<Track.Fix> a, List<Track.Fix> b) { List<Track.Fix> out = new ArrayList<>(a); out.addAll(b); return out; }
    private static String ends(List<FlightLog.Flight> l) { StringBuilder s = new StringBuilder(); for (FlightLog.Flight f : l) s.append(f.from.isEmpty() ? "?" : f.from).append('-').append(f.to.isEmpty() ? "?" : f.to).append(' '); return s.toString().trim(); }
    private static String shown(List<FlightLog.Flight> l) { StringBuilder s = new StringBuilder(); for (FlightLog.Flight f : FlightLog.settled(l, airports)) s.append(f.start == null ? "?" : f.start.shown()).append('-').append(f.end == null ? "?" : f.end.shown()).append(' '); return s.toString().trim(); }
    private static FlightLog.Flight told(double left, double landed, String from, String to) { FlightLog.Flight f = new FlightLog.Flight(); f.left = (long) (left * 1000); f.landed = (long) (landed * 1000); f.from = from; f.to = to; f.sureFrom = !from.isEmpty(); f.sureTo = !to.isEmpty(); return f; }
    private static List<FlightLog.Flight> legs(List<Track.Fix> l) { return FlightLog.legs(l, new HashSet<Integer>(), true, "", airports); }

    public static void main(String[] args) throws Exception {
        airports = new Airports(new FileInputStream("assets/airports.txt"));
        double[] fci = {37.4065, -77.5252}, bct = {26.3785, -80.1077}, orf = {36.8946, -76.2012};
        double t = 20816 * 86400.0 + 14 * 3600;  // Some day at 14:00 UTC.
        List<Track.Fix> south = fly(t, fci, bct, 100, 40000, true, true), north = fly(t + 9000, bct, orf, 100, 38000, true, true);
        List<FlightLog.Flight> two = legs(both(south, north));
        is("a stop between", ends(two), "FCI-KBCT KBCT-KORF");
        is("few points", two.get(0).line.size() <= 150 && two.get(0).line.size() > 3, true);
        is("a short stop isn't one", legs(both(fly(t, fci, orf, 30, 5000, true, true), fly(t + 1860, orf, fci, 30, 5000, true, true))).size(), 1);
        is("parked all day", legs(new ArrayList<>(java.util.Collections.nCopies(50, new Track.Fix(t, fci[0], fci[1], 0)))).size(), 0);

        // At Aspen, 7,820 feet up, nobody hears the last 2,000 feet: 40 minutes later it leaves again.
        Airports.Airport ase = airports.find("KASE"), den = airports.find("KDEN");
        double[] aspen = {ase.lat, ase.lon}, denver = {den.lat, den.lon};
        List<Track.Fix> hills = new ArrayList<>();
        for (Track.Fix f : both(fly(t, denver, aspen, 40, 22000, true, true), fly(t + 4800, aspen, denver, 40, 22000, true, true))) if (f.alt > 9800 || f.alt == 0 && f.t != t + 2400 && f.t != t + 4800) hills.add(f);
        is("two flights over the mountains", legs(hills).size(), 2);
        Track path = new Track("a1b2c3");
        path.airports = airports; path.fixes = new ArrayList<>(hills);
        is("the path begins with the second", path.dropEarlier() + " " + (path.fixes.get(0).t > t + 4800), "true true");
        is("and at the takeoff", path.fromTakeoff(), true);
        List<Track.Fix> off = new ArrayList<>();
        for (int i = 0; i < 20; i++) off.add(new Track.Fix(t + i * 30, ase.lat + 0.05 + i * 0.02, ase.lon, 10500 + 900 * i));
        Route r = Route.work(off, "SKW5572", null, null, airports, false, 24000, 0, 0, 400, 39.6, -106.87, t + 600);
        is("first heard at 10,500 feet it came from Aspen", r.from == null ? "?" : r.from.shown(), "ASE");

        // The end of one isn't heard, but the next begins there.
        List<FlightLog.Flight> log = new ArrayList<>();
        for (FlightLog.Flight f : legs(fly(t, fci, bct, 100, 40000, true, false))) FlightLog.add(log, f);
        is("not heard", ends(log), "FCI-?");
        for (FlightLog.Flight f : legs(north)) FlightLog.add(log, f);
        is("not near enough to be told", shown(log).split(" ").length, 2);
        FlightLog.add(log, told(t + 60, t + 6000, "KFCI", "KBCT"));
        is("the list fills it in", shown(log), "BCT-ORF FCI-BCT");
        is("still two", log.size(), 2);
        FlightLog.add(log, told(t + 60, t + 6000, "KFCI", "KBCT"));
        is("told twice", log.size(), 2);
        is("its path stays", log.get(0).line.size() > 3 && log.get(1).line.size() > 3, true);

        // Only times are known of the middle one.
        log = new ArrayList<>();
        FlightLog.add(log, told(t, t + 3600, "KFCI", "KORF"));
        FlightLog.add(log, told(t + 8000, t + 12000, "", ""));
        FlightLog.add(log, told(t + 20000, t + 24000, "KBCT", "KFCI"));
        is("from the ones around it", shown(log), "BCT-FCI ORF-BCT FCI-ORF");
        is("but not taken for seen", ends(log), "KFCI-KORF ?-? KBCT-KFCI");

        // Past midnight UTC, in two files, whichever comes first.
        double late = 20816 * 86400.0 + 23 * 3600 + 1200;
        List<Track.Fix> night = fly(late, fci, bct, 100, 40000, true, true), before = new ArrayList<>(), after = new ArrayList<>();
        for (Track.Fix f : night) (f.t < 20817 * 86400.0 ? before : after).add(f);
        for (int turn = 0; turn < 2; turn++) {
            log = new ArrayList<>();
            for (List<Track.Fix> part : turn == 0 ? java.util.Arrays.asList(before, after) : java.util.Arrays.asList(after, before)) for (FlightLog.Flight f : legs(part)) FlightLog.add(log, f);
            is("midnight " + turn, ends(log) + " " + (log.get(0).landed - log.get(0).left) / 60000, "FCI-KBCT 100");
        }
        for (String file : args) {  // Real files of adsb.fi, one after another.
            for (FlightLog.Flight f : FlightLog.read(new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(file)), "UTF-8"), airports)) FlightLog.add(log, f);
        }
        if (args.length > 0) for (FlightLog.Flight f : FlightLog.settled(log, airports)) System.out.println(new java.util.Date(f.left) + "  " + (f.landed - f.left) / 60000 + " min  " + f.from + "-" + f.to + "  shown " + (f.start == null ? "?" : f.start.shown()) + "-" + (f.end == null ? "?" : f.end.shown()) + "  " + f.line.size() + " points");
        System.out.println(bad == 0 ? "all right" : bad + " wrong");
        if (bad > 0) System.exit(1);
    }
}
