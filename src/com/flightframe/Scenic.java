package com.flightframe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Places that ships don't call at, but sail past or through because they are worth seeing: the Panama Canal, glaciers, fjords. Lines "scene" of the livery file
 * say where such a place is, what a ship's card shows there and what moves in it; lines "pass" how schedules call it, when ships are there and which way they
 * sail. tools/liveries/ship_scenes.py explains both. So new places need no new app, only a new kind of movement does. No Android in here. Any thread.
 */
final class Scenic {
    /** What a card shows at a place. */
    static final class Scene {
        final String id, name, text, drawing;  // drawing: the line I with what stands behind the ship, or "-".
        final double[][] where;                // Circles: latitude, longitude, km.
        final String[] moves;                  // "floes", "calve:333" and so on: see ScenicArt.

        Scene(String[] f) {
            id = f[0]; name = f[1]; text = f[2]; drawing = f[4]; moves = f[5].split(" ");
            String[] all = f[3].split(" ");
            where = new double[all.length][];
            for (int i = 0; i < all.length; i++) { String[] c = all[i].split(","); where[i] = new double[] {Tables.number(c[0], -80, 80), Tables.number(c[1], -180, 180), Tables.number(c[2], 0.1, 600)}; }
        }

        /** One sight, not a whole coast. */
        boolean small() { for (double[] c : where) if (c[2] > 30) return false; return true; }

        boolean holds(double lat, double lon) {
            for (double[] c : where) if (Math.abs(lat - c[0]) * 111 <= c[2] && Geo.km(lat, lon, c[0], c[1]) <= c[2]) return true;
            return false;
        }

        /** What follows "name:" in its movements, "" for one without, or null when it hasn't that one. */
        String move(String name) {
            for (String m : moves) if (m.startsWith(name) && (m.length() == name.length() || m.charAt(name.length()) == ':')) return m.length() == name.length() ? "" : m.substring(name.length() + 1);
            return null;
        }
    }

    /** A way through or into such a place, and when ships take it. */
    static final class Pass {
        final String id, name;
        final String[] names;      // As schedules begin it, letters only.
        final int comes, goes;     // Minutes of the day there, when a schedule has no times.
        final boolean always;      // Every ship whose way leads through takes its time there, whether a schedule has it or not.
        final int turn;            // The point of the path where a ship turns that goes back the way it came; -1 where none does.
        final double[] tempo;      // share of the path, share of the time, and so on.
        final double[][] path;
        final double[] far;        // How far each point is along it, in km.

        Pass(String[] f) {
            id = f[0]; name = f[1]; names = f[2].split("\\|");
            for (String n : names) if (n.length() < 5) throw new IllegalArgumentException(n);
            String[] t = f[3].split("-");
            comes = (int) Tables.number(t[0], 0, 1440); goes = (int) Tables.number(t[1], comes + 30, 2880);
            always = Tables.yes(f[4]);
            path = Lanes.read(f[7]);
            turn = (int) Tables.number(f[5], -1, path.length - 1);
            String[] all = f[6].split(" ");
            tempo = new double[all.length * 2];
            for (int i = 0; i < all.length; i++) {
                String[] p = all[i].split(",");
                tempo[2 * i] = Tables.number(p[0], i == 0 ? 0 : tempo[2 * i - 2] + 1e-6, 1);
                tempo[2 * i + 1] = Tables.number(p[1], i == 0 ? 0 : tempo[2 * i - 1] + 1e-6, 1);
            }
            if (all.length < 2 || tempo[0] != 0 || tempo[1] != 0 || tempo[tempo.length - 2] != 1 || path.length < 2) throw new IllegalArgumentException("tempo");
            far = new double[path.length];
            for (int i = 1; i < path.length; i++) far[i] = far[i - 1] + Geo.km(path[i - 1][0], path[i - 1][1], path[i][0], path[i][1]);
        }

        double length() { return far[far.length - 1]; }
        double hours() { return (goes - comes) / 60.0; }

        /** The share of the time that has gone by after that share of the path. */
        double time(double share) {
            int i = 2;
            while (i < tempo.length - 2 && tempo[i] < share) i += 2;
            return tempo[i - 1] + (tempo[i + 1] - tempo[i - 1]) * Math.max(0, Math.min(1, (share - tempo[i - 2]) / (tempo[i] - tempo[i - 2])));
        }
    }

    /** That a schedule has a ship there, and when. Times in milliseconds. */
    static final class Visit {
        final Pass of;
        final int day;             // Since 1970, on the clock there.
        final long from, to;
        final boolean timed;       // The schedule has these times. Else they are the usual ones.
        final Times.Zone zone;

        Visit(Pass of, int day, int comes, int goes, Times.Zone zone) {
            this.of = of; this.day = day; this.zone = zone;
            timed = comes >= 0 && goes > comes;
            long begins = day * Calls.DAY - (zone == null ? 0 : zone.offset(day * Calls.DAY + Calls.DAY / 2));
            from = begins + (timed ? comes : of.comes) * 60000L;
            to = begins + (timed ? goes : of.goes) * 60000L;
        }
    }

    private static volatile Scenic read = new Scenic(null);
    private final Object mark;
    private final List<Scene> scenes = new ArrayList<>();
    private final List<Pass> passes = new ArrayList<>();

    private Scenic(Object mark) {
        this.mark = mark;
        if (mark == null) return;
        for (String[] f : Tables.of("scene")) scenes.add(new Scene(f));
        for (String[] f : Tables.of("pass")) passes.add(new Pass(f));
    }

    private static Scenic now() {
        Scenic s = read;
        Object mark = Tables.mark();
        return s.mark == mark ? s : (read = new Scenic(mark));
    }

    /** The scene at a place, or null on the plain sea. The first one in the file counts, so the smaller ones stand first there. Also for the world tour. */
    static Scene at(double lat, double lon) {
        for (Scene s : now().scenes) if (s.holds(lat, lon)) return s;
        return null;
    }

    /** Well inside a canal. A ship that lies still there is in a lock or waits for one; the nearest port is only a few miles away. */
    static boolean inside(double lat, double lon) {
        for (Pass p : now().passes) {
            double[] a = p.path[0], z = p.path[p.path.length - 1];
            if (!p.always || Math.abs(a[0] - lat) > 2 || Geo.km(lat, lon, a[0], a[1]) < 5 || Geo.km(lat, lon, z[0], z[1]) < 5) continue;
            for (double[] q : p.path) if (Geo.km(lat, lon, q[0], q[1]) < 3) return true;
        }
        return false;
    }

    static List<Pass> passes() { return Collections.unmodifiableList(now().passes); }

    static Pass pass(String id) { for (Pass p : now().passes) if (p.id.equals(id)) return p; return null; }

    /** What a schedule means by "Panama Canal (Cruising Canal)" or "Hubbard Glacier, Alaska", or null. letters: capitals only. */
    static Pass named(String letters) {
        for (Pass p : now().passes) for (String n : p.names) if (letters.startsWith(n)) return p;
        return null;
    }
}
