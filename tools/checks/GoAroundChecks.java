package com.flightframe;

import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Checks of when an aircraft counts as having gone around. See README.md for how to run it. */
public final class GoAroundChecks {
    private static int failed;
    private static Airports airports;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    /** A made-up flight near one field: along is km past its middle in the direction of the runway, beside km to the right. Points every step seconds. */
    private static final class Flight {
        final List<Track.Fix> path = new ArrayList<>();
        final Airports.Airport a;
        final double course;
        double t = 1.8e9, along, beside, high, step = 8, wrong;
        final Random noise = new Random(4);

        Flight(String code, double course) { a = airports.named(code, 37.4, -77.5); this.course = Math.toRadians(course); }

        Flight at(double along, double beside, double high) { this.along = along; this.beside = beside; this.high = high; return this; }

        /** Straight on to there at this speed. high below 0: on the ground. */
        Flight to(double along, double beside, double high, double kt) {
            double far = Math.hypot(along - this.along, beside - this.beside), s = Math.max(step, far / (kt * 1.852 / 3600));
            int n = (int) Math.round(s / step);
            for (int i = 1; i <= n; i++) {
                double k = i / (double) n;
                put(this.along + (along - this.along) * k, this.beside + (beside - this.beside) * k, high < 0 ? -1 : Math.max(0, this.high) + (high - Math.max(0, this.high)) * k);
            }
            return at(along, beside, high);
        }

        void put(double along, double beside, double high) {
            t += step;
            double north = along * Math.cos(course) - beside * Math.sin(course), east = along * Math.sin(course) + beside * Math.cos(course);
            path.add(new Track.Fix(t, a.lat + north / 111.2, a.lon + east / 111.2 / Math.cos(Math.toRadians(a.lat)),
                    high < 0 ? 0 : Track.air((float) (a.elevation + high + wrong + Math.round(noise.nextGaussian() * 15 / 25) * 25))));
        }

        Flight quiet(double seconds) { t += seconds; return this; }

        String found() {
            GoArounds g = new GoArounds();
            g.sure = a.kind != 'N' && a.kind != 'S';
            for (Track.Fix f : path) g.add(f, airports);
            StringBuilder s = new StringBuilder();
            for (GoArounds.One o : g.all) s.append(s.length() == 0 ? "" : " ").append(o.at);
            return s.toString();
        }
    }

    /** A jet down the usual 3 degrees to so many feet, and up again along the runway. */
    private static Flight jet(String code, double course, double low, double step) {
        Flight f = new Flight(code, course);
        f.step = step;
        double km = low / 172;
        return f.at(-22, 0, 3500).to(-km, 0, low, 140).to(2, 0, low + 700, 150).to(8, 0, 3000, 180);
    }

    public static void main(String[] args) throws Exception {
        airports = new Airports(new FileInputStream("assets/airports.txt"));

        is("a go-around at 300 feet", jet("ORF", 230, 300, 8).found(), "ORF");
        is("at 1,000 feet", jet("ORF", 230, 1000, 8).found(), "ORF");
        is("just above the runway", jet("ORF", 230, 40, 8).found(), "ORF");
        is("5,400 feet above the sea", jet("DEN", 170, 400, 8).found(), "DEN");
        is("among mountains", jet("ASE", 150, 500, 8).found(), "ASE");
        is("heard every 20 seconds", jet("ORF", 230, 300, 20).found(), "ORF");
        is("every second", jet("ORF", 230, 300, 1).found(), "ORF");
        for (int wrong : new int[] {-300, 300}) {
            Flight f = new Flight("ORF", 230);
            f.wrong = wrong;
            is("air pressure makes heights " + wrong + " feet off", f.at(-22, 0, 3500).to(-2, 0, 350, 140).to(2, 0, 1000, 150).to(8, 0, 3000, 180).found(), "ORF");
        }
        is("then it lands", jet("ORF", 230, 300, 8).to(8, 9, 3000, 200).to(-18, 9, 3000, 200).to(-18, 0, 3000, 180).to(-1, 0, 60, 140).to(1, 0, -1, 100).found(), "ORF");
        is("twice", jet("ORF", 230, 300, 8).to(8, 9, 3000, 200).to(-18, 9, 3000, 200).to(-18, 0, 3000, 180).to(-1.5, 0, 260, 140).to(3, 0, 1500, 150).to(8, 0, 3000, 180).found(), "ORF ORF");
        is("on to another field", jet("ORF", 230, 300, 8).to(20, 30, 6000, 250).to(60, 60, 9000, 300).found(), "ORF");
        is("a small one from the pattern", new Flight("KFCI", 330).at(-1.5, 1.5, 1000).to(-2.5, 0.8, 800, 75).to(-2, 0, 600, 70).to(-1, 0, 340, 68).to(1.5, 0, 800, 70).to(2, 1.5, 1000, 80).found(), "FCI");

        is("a landing", new Flight("ORF", 230).at(-22, 0, 3500).to(-1, 0, 60, 140).to(1, 0, -1, 90).to(1.2, 0.4, -1, 15).found(), "");
        is("a takeoff", new Flight("ORF", 230).at(-1, 0, -1).to(1, 0, -1, 100).to(3, 0, 1500, 160).to(20, 0, 8000, 250).found(), "");
        is("a touch and go", new Flight("ORF", 230).at(-12, 0, 2000).to(-1, 0, 50, 130).to(0.6, 0, -1, 110).to(3, 0, 1200, 140).to(8, 0, 3000, 180).found(), "");
        is("one that doesn't say it was down", new Flight("KFCI", 330).at(-2.5, 0.8, 900).to(-2, 0, 600, 70).to(-0.5, 0, 0, 65).to(0.2, 0, 0, 45).to(2, 0, 700, 70).to(2, 1.5, 1000, 80).found(), "");
        Flight low = new Flight("KFCI", 330);
        low.wrong = 250;
        is("nor when the air pressure hides it", low.at(-2.5, 0.8, 900).to(-2, 0, 600, 70).to(-0.5, 0, 0, 65).to(0.2, 0, 0, 42).to(2, 0, 700, 70).to(2, 1.5, 1000, 80).found(), "");
        is("leveling off early", new Flight("ORF", 230).at(-30, 0, 5000).to(-14, 0, 2500, 160).to(-10, 0, 2500, 160).to(0, 0, 4000, 200).to(10, 0, 6000, 250).found(), "");
        is("turned away far out", new Flight("ORF", 230).at(-22, 0, 3500).to(-7.5, 0, 1200, 150).to(-7, 6, 2500, 180).to(-15, 12, 4000, 200).found(), "");
        is("turned away over the beginning of the runway", new Flight("ORD", 270).at(-22, 1.4, 3500).to(-3.5, 1.4, 200, 135).to(-1.5, 1.4, 700, 150).to(-0.5, 4, 1700, 180).to(-3, 9, 4000, 220).found(), "ORD");
        is("low past a field beside it", new Flight("ICT", 10).at(-22, -7, 3500).to(-2, -7, 500, 140).to(8, -7, 3000, 180).found(), "");
        is("quiet where it was lowest", new Flight("ORF", 230).at(-22, 0, 3500).to(-3, 0, 500, 140).quiet(100).to(0, 0, 900, 150).to(8, 0, 3000, 180).found(), "");
        Flight odd = new Flight("ORF", 230).at(-22, 0, 9000).to(-1, 0, 9000, 200);
        odd.put(-0.5, 0, 300);
        is("one odd height", odd.to(20, 0, 9000, 250).found(), "");
        Flight up = new Flight("ORF", 230).at(-22, 0, 3500).to(-3, 0, 500, 140);
        up.put(-2.4, 0, 2900);
        is("one odd height on the way down", up.at(-2.4, 0, 420).to(-1, 0, 60, 140).to(1, 0, -1, 90).found(), "");
        is("wobbling on the way down", new Flight("ORF", 230).at(-22, 0, 3500).to(-6, 0, 1000, 140).to(-5, 0, 1150, 140).to(-1, 0, 60, 140).to(1, 0, -1, 90).found(), "");
        is("round and round at 1,000 feet", new Flight("KFCI", 330).at(-3, 1.5, 1000).to(3, 1.5, 1000, 90).to(3, 0, 1000, 90).to(-3, 0, 1000, 90).to(-3, 1.5, 1000, 90).to(3, 1.5, 1000, 90).found(), "");

        Flight next = jet("ORF", 230, 300, 8).to(8, 9, 3000, 200).to(-18, 9, 3000, 200).to(-18, 0, 3000, 180).to(-1, 0, 60, 140).to(1, 0, -1, 100).quiet(1200);
        next.put(1, 0, -1);
        is("the next flight begins without it", next.to(3, 0, 1500, 160).to(20, 0, 8000, 250).found(), "");

        Track track = new Track("a1b2c3");
        List<Track.Fix> all = jet("ORF", 230, 300, 8).path;
        int told = 0;
        for (int i = 0; i < all.size(); i++) { track.fixes.add(all.get(i)); if (told == 0 && !track.goArounds(airports, true).isEmpty()) told = i; }
        double after = all.get(told).t - track.goArounds(airports, true).get(0).t;
        is("known within 90 seconds", after > 0 && after < 90, true);
        System.out.println("      " + Math.round(after) + " seconds after the lowest point");
        is("asked again: the same", track.goArounds(airports, true).size(), 1);

        List<GoArounds.One> l = new ArrayList<>(track.goArounds(airports, true));
        Route.Clock clock = s -> "3:42 PM";
        is("in words", GoArounds.note(l, clock), "Went around at ORF at 3:42 PM");
        l.add(l.get(0));
        is("two", GoArounds.note(l, clock), "Went around twice at ORF, last at 3:42 PM");
        l.add(l.get(0));
        is("three", GoArounds.note(l, clock), "Went around 3 times at ORF, last at 3:42 PM");

        // In the flight log, also after it was written down and read again.
        Flight whole = new Flight("ORF", 230).at(-60, 0, -1);
        whole.put(-60, 0, -1); whole.put(-59.8, 0, -1);
        whole.to(-22, 0, 3500, 200).to(-1.7, 0, 300, 140).to(2, 0, 1000, 150).to(8, 0, 3000, 180).to(8, 9, 3000, 200).to(-18, 9, 3000, 200).to(-18, 0, 3000, 180).to(-1, 0, 60, 140).to(1, 0, -1, 100);
        List<FlightLog.Flight> log = FlightLog.legs(whole.path, new java.util.HashSet<Integer>(), true, "A3", airports);
        is("one flight in the log", log.size(), 1);
        is("with its go-around", log.get(0).rounds.size(), 1);

        System.out.println(failed == 0 ? "All as expected" : failed + " WRONG");
        System.exit(failed == 0 ? 0 : 1);
    }
}
