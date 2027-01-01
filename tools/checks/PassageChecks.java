package com.flightframe;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/** Sends ships that nobody hears through the Panama Canal and to glaciers, by schedules, and looks where they are when. Run it from the folder with assets. */
public final class PassageChecks {
    private static int failed;
    private static Sea sea;
    private static final long HOUR = 3600000;

    private static void is(String what, Object got, Object want) {
        boolean ok = want.equals(got);
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static long at(String utc) { return java.time.Instant.parse("2027-" + utc + ":00Z").toEpochMilli(); }

    private static Sea.Way way(Ship.Port a, Ship.Port b, long leaves, List<Scenic.Visit> visits) {
        Ship.Berth out = a.berths.isEmpty() ? null : a.berths.get(0), in = b.berths.isEmpty() ? null : b.berths.get(0);
        if (out != null && out.track.length < 2) out = null;
        return Approach.way(sea, out == null ? a.lat : out.lat, out == null ? a.lon : out.lon, -1, out, out == null ? -1 : out.course, in, in == null ? -1 : in.course, b.lat, b.lon, 0, visits, leaves);
    }

    private static List<Scenic.Visit> sees(String pass, String day, int comes, int goes) {
        Scenic.Pass p = Scenic.pass(pass);
        List<Scenic.Visit> l = new ArrayList<>();
        l.add(new Scenic.Visit(p, (int) (at(day + "T12:00") / Calls.DAY), comes, goes, Times.at(p.path[0][0], p.path[0][1])));
        return l;
    }

    /** The scene at a time, by the name in the file, or "-". */
    private static String scene(Passage.Clock c, Sea.Way w, String utc) {
        double[] p = w.after(c.at(at(utc))[0]);
        Scenic.Scene s = Scenic.at(p[0], p[1]);
        return s == null ? "-" : s.id;
    }

    /** It never goes back, never jumps and is where it should be at both ends. */
    private static void smooth(String what, Passage.Clock c, Sea.Way w) {
        double last = 0, most = 0;
        boolean back = false;
        for (long t = c.leaves; t <= c.lands; t += 60000) { double[] p = c.at(t); back |= p[0] < last - 1e-6; most = Math.max(most, (p[0] - last) * 60 / 1.852); last = p[0]; }
        is(what + ": only ahead", back, false);
        is(what + ": never over 30 knots, " + Math.round(most), most < 30, true);
        is(what + ": arrives", w.length() - last < 0.2, true);
    }

    public static void main(String[] args) throws Exception {
        java.lang.reflect.Field zones = Times.class.getDeclaredField("map");
        zones.setAccessible(true);
        zones.set(null, Times.read(ByteBuffer.wrap(Files.readAllBytes(Paths.get("assets/zones.bin")))));
        List<String> ports = new ArrayList<>(), tables = new ArrayList<>();
        int lines = 0;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream("assets/liveries.txt"), "UTF-8"))) {
            for (String l; (l = in.readLine()) != null; ) {
                if (l.startsWith("D")) ports.add(l.substring(1));
                else if (l.startsWith("Q ") && !l.startsWith("Q party") && !l.startsWith("Q sea")) { tables.add(l.substring(2)); if (l.startsWith("Q scene") || l.startsWith("Q pass")) lines++; }
            }
        }
        Tables.take(tables);
        Ship.take(new ArrayList<String>(), ports, new ArrayList<String>());
        sea = new Sea(new FileInputStream("assets/coast.bin"), Tables.of("lane"));
        is("all lines understood", Tables.of("scene").size() + Tables.of("pass").size(), lines);
        is("the lock, not the lake around it", Scenic.at(9.2725, -79.918).id, "gatun");
        is("nothing on the open sea", Scenic.at(25, -70) == null, true);
        is("what schedules say", Scenic.named("PANAMACANALCRUISINGCANAL").id + " " + Scenic.named("HUBBARDGLACIERALASKA").id + " " + Scenic.named("PANAMACITY"), "canal hubbard null");

        // Right through without a schedule: on a morning, in daylight. Panama is five hours behind UTC.
        Ship.Port cartagena = Ship.port("COCTG"), colon = Ship.port("PAONX"), west = Ship.port("CRPAS"), skagway = Ship.port("USSGY"), ketchikan = Ship.port("USKTN");
        List<Scenic.Visit> none = new ArrayList<>();
        long leaves = at("01-08T22:00"), lands = at("01-11T12:00");
        Sea.Way w = way(cartagena, west, leaves, none);
        is("one passage", w.passages.size(), 1);
        Passage.Clock c = Passage.clock(w, leaves, lands);
        smooth("through the canal", c, w);
        is("5:30 AM: not yet", scene(c, w, "01-09T10:30"), "-");
        is("7:45 AM: first locks", scene(c, w, "01-09T12:45"), "gatun");
        is("10 AM: lake", scene(c, w, "01-09T15:00"), "gatun-lake");
        is("12 noon: cut", scene(c, w, "01-09T17:15"), "cut");
        is("1 PM: second locks", scene(c, w, "01-09T18:05"), "pedro-miguel");
        is("2 PM: last locks", scene(c, w, "01-09T19:10"), "miraflores");
        is("3:20 PM: bridge", scene(c, w, "01-09T20:15"), "bridge");
        is("slow in the locks", c.at(at("01-09T12:45"))[1] < 2, true);
        // The other way round.
        leaves = at("01-08T22:00"); lands = at("01-11T12:00");
        w = way(west, cartagena, leaves, none);
        c = Passage.clock(w, leaves, lands);
        smooth("back through the canal", c, w);
        is("Pacific side in the morning", scene(c, w, "01-09T12:10") + " " + scene(c, w, "01-10T12:10"), c.at(at("01-09T20:00"))[0] > w.passages.get(0).a ? "miraflores -" : "- miraflores");
        // No time for it: then as before, without.
        is("no time", Passage.clock(w, leaves, leaves + 20 * HOUR) == null, true);

        // Into Gatun Lake and out again, as Norwegian Sun on January 7: 5 AM to 3 PM, then Colon at 5 PM.
        List<Scenic.Visit> sees = sees("canal", "01-07", 300, 900);
        leaves = at("01-06T19:00"); lands = at("01-07T22:00");
        w = way(cartagena, colon, leaves, sees);
        is("one passage", w.passages.size(), 1);
        c = Passage.clock(w, leaves, lands);
        is("has time", c != null, true);
        if (c != null) {
            smooth("partial transit", c, w);
            is("6:30 AM: locks", scene(c, w, "01-07T12:00"), "gatun");
            is("10 AM: lake", scene(c, w, "01-07T15:00"), "gatun-lake");
            is("locks again on the way out", scene(c, w, "01-07T18:20"), "gatun");
            is("4:30 PM: behind the breakwater", scene(c, w, "01-07T21:30"), "canal-entrance");
        }
        // Heard last in the lake: on from there, not from the sea.
        w = Approach.way(sea, 9.1122, -79.7723, -1, null, -1, null, -1, west.lat, west.lon, 0, none, at("01-10T16:00"));
        is("from the lake", w.passages.size(), 1);
        c = Passage.clock(w, at("01-10T16:00"), at("01-11T20:00"));
        smooth("from the lake", c, w);
        is("still in the canal two hours later", scene(c, w, "01-10T17:45"), "cut");

        // Glacier Bay on the way from Skagway to Ketchikan. Alaska is eight hours behind in summer.
        sees = sees("glacier-bay", "06-10", 420, 960);
        leaves = at("06-10T05:00"); lands = at("06-11T19:00");
        w = way(skagway, ketchikan, leaves, sees);
        c = Passage.clock(w, leaves, lands);
        is("has time", c != null, true);
        if (c != null) {
            smooth("Glacier Bay", c, w);
            is("8 AM: on the way in", scene(c, w, "06-10T16:00"), "glacier-bay-south");
            is("11:30 AM: at the ice", scene(c, w, "06-10T19:30"), "glacier-bay");
            is("3:30 PM: on the way out", scene(c, w, "06-10T23:30"), "glacier-bay-south");
        }
        // Every one can be sailed to from the sea beside it.
        for (Scenic.Pass p : Scenic.passes()) {
            double[] a = p.path[0];
            w = Approach.way(sea, a[0] - 3 * Math.signum(a[0]), a[1] + (a[1] < -100 ? -6 : a[1] > 0 ? -5 : -3), -1, null, -1, null, -1, a[0] - 4 * Math.signum(a[0]), a[1] - 6, 0, sees(p.id, "06-10", -1, -1), at("06-07T00:00"));
            c = Passage.clock(w, at("06-07T00:00"), at("06-14T00:00"));
            is("to " + p.name + ", " + Math.round(w.length()) + " km", w.passages.size() == 1 && c != null, true);
        }
        // A whole ship: last heard leaving Cartagena, with a visit to the canal in its schedule, then silent.
        Ship s = new Ship(new long[] {311000001}, "TEST", "Norwegian", "sun", 2001);
        s.report(10.3, -75.9, 16, 250, 250, 0, "PAONX", at("01-07T22:00"), at("01-06T20:30"), null);
        is("bound for Colon", s.to == null ? null : s.to.code, "PAONX");
        for (boolean listed : new boolean[] {false, true}) {
            Ship.Leg e = s.ends();
            if (listed) { e.visits = sees("canal", "01-07", 300, 900); e.hours = (at("01-07T22:00") - at("01-06T20:30")) / (double) HOUR; }
            s.took(s.work(sea, e), s.at);
            s.due = at("01-07T22:00");
            Ship.Place p = s.place(at("01-07T15:00"));
            Scenic.Scene in = Scenic.at(p.lat, p.lon);
            is(listed ? "in the lake at 10 AM" : "not without a schedule", in == null ? "-" : in.id, listed ? "gatun-lake" : "-");
            if (listed) { is("sailing, guessed", p.how == Ship.SAILING && p.guess, true); is("slowly", p.knots < 12, true); }
        }
        // Still, in the last lock, on the lake and at the piers of Balboa and Colon.
        double[][] still = {{8.9965, -79.6005}, {9.2725, -79.918}, {9.20, -79.88}, {8.948, -79.566}, {9.353, -79.905}};
        for (int i = 0; i < still.length; i++) {
            s = new Ship(new long[] {311000010 + i}, "TEST", "Norwegian", "sun", 2001);
            s.report(still[i][0], still[i][1], 0, 150, 150, 0, "", 0, at("01-07T15:00"), null);
            is("lies still at " + still[i][0], s.in != null, i > 2);
        }
        // The weather, as Open-Meteo says it.
        Skies.Now n = Skies.read("{\"current\":{\"weather_code\":65,\"cloud_cover\":40,\"wind_speed_10m\":20,\"wind_direction_10m\":90}}", 5);
        is("heavy rain has clouds", n.kind == Skies.RAIN && n.much == 1 && n.clouds >= 0.9f && n.at == 5, true);
        is("wind from ahead", n.lean(90, 10) > 0 && n.lean(270, 10) < 0, true);
        int[] codes = {0, 3, 45, 51, 67, 71, 77, 80, 86, 95, 99}, kinds = {0, 0, 3, 1, 1, 2, 2, 1, 2, 4, 4};
        for (int i = 0; i < codes.length; i++) is("weather code " + codes[i], Skies.kind(codes[i]), kinds[i]);
        System.out.println(failed == 0 ? "all right" : failed + " WRONG");
        if (failed > 0) System.exit(1);
    }
}
