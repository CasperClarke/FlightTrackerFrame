package com.flightframe;

import android.util.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * The ways followed flights took from one airport to another, for the next time one goes quiet there. The newest of each
 * pair of airports, few and thinned out: all of them together are about 30 KB. Main thread only, but for the file.
 */
final class Ways {
    static final int MOST = 40, POINTS = 80;
    private static final double END_KM = 25, SHORTEST_KM = 80, GAP_KM = 150;

    private final Map<String, float[]> ways = new LinkedHashMap<>();  // Oldest first.
    private final Executor worker;
    private File file;
    private boolean closed;

    Ways(Executor worker) { this.worker = worker; }

    static String key(String from, String to) { return from + ">" + to; }

    float[] of(Airports.Airport from, Airports.Airport to) { return from == null || to == null ? null : ways.get(key(from.code, to.code)); }

    /** A finished flight. */
    void add(Airports.Airport from, Airports.Airport to, List<Track.Fix> path) {
        float[] w = thin(from, to, path);
        if (w == null) return;
        put(key(from.code, to.code), w);
        save();
    }

    private void put(String key, float[] w) {
        ways.remove(key);
        ways.put(key, w);
        for (Iterator<String> i = ways.keySet().iterator(); ways.size() > MOST; ) { i.next(); i.remove(); }
    }

    /** Pairs of degrees, or null when the path isn't one whole flight between these two by about the usual way. */
    static float[] thin(Airports.Airport from, Airports.Airport to, List<Track.Fix> path) {
        if (from == null || to == null || from == to || path.size() < 5) return null;
        double straight = Geo.km(from.lat, from.lon, to.lat, to.lon), all = 0;
        if (straight < SHORTEST_KM || km(path.get(0), from) > END_KM || km(path.get(path.size() - 1), to) > END_KM) return null;
        List<Track.Fix> flat = new ArrayList<>(path.size());
        for (int i = 0; i < path.size(); i++) {
            Track.Fix f = path.get(i), last = i == 0 ? f : path.get(i - 1);
            double leg = Geo.km(Geo.lat(last.y), Geo.lon(last.x), Geo.lat(f.y), Geo.lon(f.x));
            if (leg > GAP_KM) return null;
            all += leg;
            flat.add(new Track.Fix(f.t, Geo.lat(f.y), Geo.lon(f.x), 0));  // The heights don't matter here.
        }
        if (all > 1.5 * straight + 60) return null;  // It went around something, or back.
        flat = Track.simplify(flat, 1e-5, POINTS);  // From about 300 m.
        float[] out = new float[2 * flat.size()];
        for (int i = 0; i < flat.size(); i++) { out[2 * i] = (float) Geo.lat(flat.get(i).y); out[2 * i + 1] = (float) Geo.lon(flat.get(i).x); }
        return out;
    }

    private static double km(Track.Fix f, Airports.Airport a) { return Geo.km(Geo.lat(f.y), Geo.lon(f.x), a.lat, a.lon); }

    // ------------------------------------------------------------ the file

    /** Small enough to be read at the start. */
    void open(File file) {
        this.file = file;
        if (!file.exists()) return;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"))) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] f = line.split(" ");
                float[] w = new float[f.length - 1];
                for (int i = 0; i < w.length; i++) w[i] = Float.parseFloat(f[i + 1]);
                if (w.length >= 4 && w.length % 2 == 0 && w.length <= 2 * POINTS) put(f[0], w);
            }
        } catch (IOException | RuntimeException e) {
            Log.w("FlightFrame", "ways: " + e);
            ways.clear();
        }
    }

    private void save() {
        if (file == null || closed) return;
        final StringBuilder s = new StringBuilder();
        for (Map.Entry<String, float[]> e : ways.entrySet()) {
            s.append(e.getKey());
            for (float v : e.getValue()) s.append(' ').append(String.format(Locale.US, "%.4f", v));
            s.append('\n');
        }
        worker.execute(() -> {
            File part = new File(file.getPath() + ".part");
            try {
                try (FileOutputStream out = new FileOutputStream(part)) { out.write(s.toString().getBytes("UTF-8")); }
                synchronized (this) { if (closed || !part.renameTo(file)) part.delete(); }  // Not after it was forgotten.
            } catch (IOException e) {
                Log.w("FlightFrame", "ways not kept: " + e);
            }
        });
    }

    /** For starting over. */
    synchronized void forget() {
        closed = true;
        ways.clear();
        if (file != null && file.exists() && !file.delete()) Log.w("FlightFrame", "ways left behind");
    }
}
