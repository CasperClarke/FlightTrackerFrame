package com.flightframe;

import android.content.Context;
import android.graphics.Typeface;
import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONException;

/**
 * How the cars of a city's subway look and what is behind them, from the lines with a small m in the livery file (tools/liveries/metros.py,
 * docs/drawings/metros.md). The live data gives every car's number, and the number says which kind it is. A published file from before the
 * subway has none of these lines, and then those of the app's own file are used. Not changed after reading.
 */
final class Metro {
    /** One kind of car, seen from the side and looking left. */
    static final class Kind {
        final String name, label, steps;
        final float metres;
        Kind(String[] f) { if (f[3].isEmpty()) throw new IllegalArgumentException("nothing to say of " + f[1]); name = f[1]; metres = (float) Tables.number(f[2], 3, 60); label = f[3]; steps = f[4]; }
    }

    /** What is behind a train: far goes by at share of the speed of near. */
    static final class Land {
        final float share;
        final boolean open;     // Under the sky.
        final String far, near;
        final float[][] signs;  // Where the station's name goes: the middle, how far up, and how wide it may be.
        Land(String[] f) {
            share = (float) Tables.number(f[3], 0, 1); far = f[4]; near = f[5]; open = f.length > 7 && f[7].equals("1");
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
        final String line, name, way, still, below, belowStill; final int many; final boolean turn;
        Usual(String[] f) {
            line = f[1]; many = (int) Tables.number(f[2], 1, MOST); name = f[3]; turn = f[4].equals("1"); way = f[5]; still = f[6];
            below = f.length > 8 ? f[7] : way; belowStill = f.length > 8 ? f[8] : still;  // Where its next station is known to be below ground.
        }
    }

    private static final int MOST = 12;  // Cars.
    final Map<String, Kind> kinds = new HashMap<>();
    final Map<String, Land> lands = new HashMap<>();
    private final List<Fleet> fleets = new ArrayList<>();
    private final List<Usual> usual = new ArrayList<>();

    Metro(InputStream in) throws IOException {
        byte[] part = new byte[65536];
        ByteArrayOutputStream line = new ByteArrayOutputStream(8192);
        boolean first = true, ours = false;  // At the beginning of a line; in one of these.
        for (int n; (n = in.read(part)) > 0; ) for (int i = 0; i < n; i++) {  // The file has megabytes: nothing else is turned into text.
            byte b = part[i];
            if (first) { first = false; ours = b == 'm'; }
            if (b == '\n') { if (ours) take(line.toString("UTF-8")); line.reset(); first = true; ours = false; }
            else if (ours) line.write(b);
        }
        if (ours) take(line.toString("UTF-8"));
        if (kinds.isEmpty() || usual.isEmpty()) throw new IOException("no cars");
        for (Fleet f : fleets) known(f.name, f.turn);
        for (Usual u : usual) { known(u.name, u.turn); for (String l : new String[] {u.way, u.still, u.below, u.belowStill}) if (!lands.containsKey(l)) throw new IOException(u.line + " has no background"); }
    }

    /** From the newest livery file that has any. On a worker. */
    static Metro load(Context c) throws IOException {
        File newer = LiveryFile.newer(c);
        if (newer != null) try (InputStream in = new FileInputStream(newer)) { return new Metro(in); } catch (IOException | RuntimeException e) { Log.i("FlightFrame", "subway cars of the app itself: " + e); }
        try (InputStream in = c.getAssets().open("liveries.txt")) { return new Metro(in); }
    }

    /** Draws all of a file's, small. Throws when something can't be drawn: a frame then leaves the file alone. */
    static void check(InputStream from, Typeface font) throws IOException, JSONException {
        Metro m = new Metro(from);
        for (Kind k : m.kinds.values()) MetroScene.paint(new Coach(k, "1234"), 2, true, font).recycle();
        for (Land l : m.lands.values()) for (boolean far : new boolean[] {true, false}) MetroScene.paint(l, far, "Park Street", 0xffffff, 0.1f, font).recycle();
    }

    private void take(String l) {
        String[] f = l.split("\t", -1);
        switch (l.charAt(1)) {
            case 'V': kinds.put(f[1], new Kind(f)); break;
            case 'F': fleets.add(new Fleet(f)); break;
            case 'D': usual.add(new Usual(f)); break;
            case 'B': lands.put(f[1], new Land(f)); break;
            default:  // Of a later version.
        }
    }

    private void known(String name, boolean turn) throws IOException { if (!kinds.containsKey(name) || turn && !kinds.containsKey(name + ".r")) throw new IOException("no " + name); }

    private Usual of(String route) { for (Usual u : usual) if (route.startsWith(u.line)) return u; return null; }

    /** Whether there is a picture for trains of this route: not for commuter trains. */
    boolean has(String route) { return of(route) != null; }

    /** What is behind a train of this route. */
    Land land(String route, boolean stands, boolean below) { Usual u = of(route); return u == null ? null : lands.get(below ? stands ? u.belowStill : u.below : stands ? u.still : u.way); }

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
