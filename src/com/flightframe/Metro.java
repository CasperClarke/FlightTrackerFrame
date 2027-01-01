package com.flightframe;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How the cars of a city's subway look and what is behind them, from assets/metros.txt (tools/liveries/metros.py, docs/drawings/metros.md). The
 * live data gives every car's number, and the number says which kind it is. It isn't in the livery file: a frame takes the newest one that was
 * published, and one from before the subway would take the cars away again. Not changed after reading.
 */
final class Metro {
    /** One kind of car, seen from the side and looking left. */
    static final class Kind {
        final String name, label, steps;
        final float metres;
        Kind(String[] f) { name = f[1]; metres = (float) Tables.number(f[2], 3, 60); label = f[3]; steps = f[4]; }
    }

    /** What is behind a train: far goes by at share of the speed of near. */
    static final class Land {
        final float share;
        final String far, near;
        final float[][] signs;  // Where the station's name goes: the middle, how far up, and how wide it may be.
        Land(String[] f) {
            share = (float) Tables.number(f[3], 0, 1); far = f[4]; near = f[5];
            String[] all = f[6].isEmpty() ? new String[0] : f[6].split(";");
            signs = new float[all.length][3];
            for (int i = 0; i < all.length; i++) { String[] v = all[i].split(","); for (int k = 0; k < 3; k++) signs[i][k] = (float) Tables.number(v[k], 0, 1000); }
        }
    }

    /** A car of a train that runs: number is "" when nobody said. */
    static final class Coach {
        final Kind kind; final String number;
        Coach(Kind kind, String number) { this.kind = kind; this.number = number; }
    }

    private static final class Fleet {
        final String line, name; final int from, to; final boolean turn;
        Fleet(String[] f) { line = f[1]; from = Integer.parseInt(f[2]); to = Integer.parseInt(f[3]); name = f[4]; turn = f[5].equals("1"); }
    }

    /** What a line usually runs. */
    private static final class Usual {
        final String line, name, way, still; final int many; final boolean turn;
        Usual(String[] f) { line = f[1]; many = Integer.parseInt(f[2]); name = f[3]; turn = f[4].equals("1"); way = f[5]; still = f[6]; }
    }

    private static final int MOST = 12;  // Cars.
    final Map<String, Kind> kinds = new HashMap<>();
    final Map<String, Land> lands = new HashMap<>();
    private final List<Fleet> fleets = new ArrayList<>();
    private final List<Usual> usual = new ArrayList<>();

    Metro(InputStream in) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        for (String l; (l = r.readLine()) != null; ) {
            if (l.isEmpty() || l.charAt(0) == '#') continue;
            String[] f = l.split("\t", -1);
            switch (l.charAt(0)) {
                case 'V': kinds.put(f[1], new Kind(f)); break;
                case 'F': fleets.add(new Fleet(f)); break;
                case 'D': usual.add(new Usual(f)); break;
                case 'B': lands.put(f[1], new Land(f)); break;
                default:
            }
        }
        if (kinds.isEmpty() || usual.isEmpty()) throw new IOException("no cars");
        for (Fleet f : fleets) known(f.name, f.turn);
        for (Usual u : usual) { known(u.name, u.turn); if (!lands.containsKey(u.way) || !lands.containsKey(u.still)) throw new IOException(u.line + " has no background"); }
    }

    private void known(String name, boolean turn) throws IOException { if (!kinds.containsKey(name) || turn && !kinds.containsKey(name + ".r")) throw new IOException("no " + name); }

    private Usual of(String route) { for (Usual u : usual) if (route.startsWith(u.line)) return u; return null; }

    /** Whether there is a picture for trains of this route: not for commuter trains. */
    boolean has(String route) { return of(route) != null; }

    /** What is behind a train of this route. */
    Land land(String route, boolean stands) { Usual u = of(route); return u == null ? null : lands.get(stands ? u.still : u.way); }

    /** Whether it always runs in the open. */
    boolean open(String route) { Usual u = of(route); return u != null && u.way.equals("o"); }

    private Fleet fleet(String route, String number) {
        int n;
        try { n = Integer.parseInt(number); } catch (NumberFormatException e) { return null; }
        for (Fleet f : fleets) if (n >= f.from && n <= f.to && route.startsWith(f.line)) return f;
        return null;
    }

    /** Whether the number of its first car says what it is. Otherwise the picture is only what usually runs there. */
    boolean sure(String route, String[] numbers) { return numbers.length > 0 && fleet(route, numbers[0]) != null; }

    /** The cars of a train from front to back. One of a pair looks back, and one whose number says nothing is as usual there. */
    List<Coach> train(String route, String[] numbers) {
        List<Coach> out = new ArrayList<>();
        Usual u = of(route);
        if (u == null) return out;
        int many = numbers.length == 0 ? u.many : Math.min(MOST, numbers.length);
        for (int i = 0; i < many; i++) {
            String number = i < numbers.length ? numbers[i] : "";
            Fleet f = fleet(route, number);
            String name = f == null ? u.name : f.name;
            boolean turn = f == null ? u.turn : f.turn;
            out.add(new Coach(kinds.get(turn && i % 2 == 1 ? name + ".r" : name), number));
        }
        return out;
    }
}
