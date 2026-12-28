package com.flightframe;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

/**
 * Every aircraft in the world at one moment, from the OpenSky Network. One request covers what would take hundreds of
 * circles from the other services. Kept as plain arrays, because there are thousands and only a few get drawn.
 */
final class Sky {
    int count;
    String[] hex = new String[9000], callsign = new String[9000], squawk = new String[9000];
    double[] lat = new double[9000], lon = new double[9000];
    float[] altFt = new float[9000], speedKt = new float[9000], track = new float[9000], climbFpm = new float[9000];
    byte[] kind = new byte[9000];
    long[] fixAt = new long[9000];
    // Where each one is by now: as a point on a ball of size 1, and on the flat map. Brought up to date a few at a time.
    float[] ballX, ballY, ballZ, mapX, mapY;
    boolean[] known;  // Also reported by a better source.
    Plane[] drawn;    // The ones made into aircraft for the screen.
    private int next;
    private final double[] at = new double[2];
    private static final String[] CATEGORY = {"", "", "A1", "A2", "A3", "A4", "A5", "A6", "A7", "B1", "B2", "B3", "B4", "", "B6"};

    static Sky read(byte[] json, long receivedAt) throws IOException {
        Sky s = new Sky();
        long time = 0;
        try (JsonReader r = new JsonReader(new InputStreamReader(new ByteArrayInputStream(json), "UTF-8"))) {
            r.beginObject();
            while (r.hasNext()) {
                String name = r.nextName();
                if (name.equals("time")) time = r.nextLong();
                else if (name.equals("states") && r.peek() == JsonToken.BEGIN_ARRAY) {
                    r.beginArray();
                    while (r.hasNext()) s.one(r);
                    r.endArray();
                } else r.skipValue();
            }
        } catch (IllegalStateException | NumberFormatException e) {
            throw new IOException("unexpected reply: " + e.getMessage());
        }
        int n = s.count;
        s.ballX = new float[n]; s.ballY = new float[n]; s.ballZ = new float[n]; s.mapX = new float[n]; s.mapY = new float[n];
        s.known = new boolean[n]; s.drawn = new Plane[n];
        for (int i = 0; i < s.count; i++) s.fixAt[i] = receivedAt - Math.max(0, time - s.fixAt[i]) * 1000;
        s.move(n, receivedAt);
        return s;
    }

    private static double number(JsonReader r) throws IOException {
        if (r.peek() == JsonToken.NULL) { r.nextNull(); return Double.NaN; }
        return r.nextDouble();
    }

    private static String text(JsonReader r) throws IOException {
        if (r.peek() == JsonToken.NULL) { r.nextNull(); return ""; }
        return r.nextString().trim();
    }

    private void one(JsonReader r) throws IOException {
        if (count == hex.length) grow();
        int i = count;
        boolean ground = false;
        double seen = Double.NaN;
        lat[i] = lon[i] = Double.NaN;
        kind[i] = 0;
        r.beginArray();
        for (int k = 0; r.hasNext(); k++) {
            switch (k) {
                case 0: hex[i] = text(r); break;
                case 1: callsign[i] = text(r); break;
                case 3: seen = number(r); break;
                case 5: lon[i] = number(r); break;
                case 6: lat[i] = number(r); break;
                case 7: altFt[i] = (float) (number(r) * 3.28084); break;
                case 8: ground = r.nextBoolean(); break;
                case 9: speedKt[i] = (float) (number(r) * 1.943844); break;
                case 10: track[i] = (float) number(r); break;
                case 11: climbFpm[i] = (float) (number(r) * 196.85); break;
                case 14: squawk[i] = text(r); break;
                case 17: kind[i] = (byte) Math.max(0, Math.min(CATEGORY.length - 1, number(r))); break;
                default: r.skipValue();
            }
        }
        r.endArray();
        if (ground || Double.isNaN(seen) || Double.isNaN(lat[i]) || Double.isNaN(lon[i]) || hex[i].isEmpty()) return;
        fixAt[i] = (long) seen;
        count++;
    }

    private void grow() {
        int n = count * 3 / 2;
        hex = Arrays.copyOf(hex, n); callsign = Arrays.copyOf(callsign, n); squawk = Arrays.copyOf(squawk, n);
        lat = Arrays.copyOf(lat, n); lon = Arrays.copyOf(lon, n); altFt = Arrays.copyOf(altFt, n);
        speedKt = Arrays.copyOf(speedKt, n); track = Arrays.copyOf(track, n); climbFpm = Arrays.copyOf(climbFpm, n);
        kind = Arrays.copyOf(kind, n); fixAt = Arrays.copyOf(fixAt, n);
    }

    /** Moves the next so many on to where they are now. */
    void move(int many, long now) {
        for (int k = Math.min(many, count); k > 0; k--) {
            int i = next;
            next = (next + 1) % count;
            where(i, now, at);
            double la = Math.toRadians(at[0]), lo = Math.toRadians(at[1]), c = Math.cos(la);
            ballX[i] = (float) (c * Math.cos(lo)); ballY[i] = (float) (c * Math.sin(lo)); ballZ[i] = (float) Math.sin(la);
            mapX[i] = (float) Geo.x(at[1]); mapY[i] = (float) Geo.y(at[0]);
        }
    }

    /** Fills at[0], at[1] with the latitude and longitude it should have reached by now. */
    void where(int i, long now, double[] at) {
        at[0] = lat[i]; at[1] = lon[i];
        if (Float.isNaN(speedKt[i]) || Float.isNaN(track[i])) return;
        double nm = speedKt[i] * Math.min(Plane.COAST_WIDE_MS, Math.max(0, now - fixAt[i])) / 3600000.0, r = Math.toRadians(track[i]);
        at[0] += nm * Math.cos(r) / 60;
        at[1] += nm * Math.sin(r) / 60 / Math.max(0.05, Math.cos(Math.toRadians(lat[i])));
        if (at[1] > 180) at[1] -= 360; else if (at[1] < -180) at[1] += 360;
    }

    Plane plane(int i) {
        Plane p = new Plane();
        p.wide = true;
        p.hex = hex[i]; p.callsign = callsign[i]; p.squawk = squawk[i];
        p.lat = lat[i]; p.lon = lon[i]; p.fixAt = fixAt[i];
        p.altFt = altFt[i]; p.speedKt = speedKt[i]; p.trackDeg = track[i]; p.climbFpm = climbFpm[i];
        // Most reports don't say what it is. Slow and low is almost always a light aircraft.
        p.category = kind[i] > 1 ? CATEGORY[kind[i]] : p.speedKt < 140 && p.altFt < 10000 ? "A1" : "";
        return p;
    }
}
