package com.flightframe;

import android.content.Context;
import java.io.ByteArrayInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.InflaterInputStream;

/**
 * Every main line and branch in North America, from the US DOT's rail map, in assets/rails.bin; made by tools/tracks/pack.py. It is only looked
 * at for a train that isn't on the line between its stops, or that stands on the open line: then one square of it, a degree wide, is read and
 * let go again. Nothing is kept. On a worker.
 */
final class Lines {
    private static final double UNIT = 5e-5;  // Degrees.

    private Lines() { }

    private static InputStream open(Context c) throws IOException { return new java.io.BufferedInputStream(c.getAssets().open("rails.bin"), 8192); }

    private static void skip(InputStream in, long n) throws IOException { while (n > 0) { long s = in.skip(n); if (s <= 0) { if (in.read() < 0) throw new EOFException(); s = 1; } n -= s; } }
    private static int u8(InputStream in) throws IOException { int b = in.read(); if (b < 0) throw new EOFException(); return b; }
    private static int i32(InputStream in) throws IOException { return u8(in) | u8(in) << 8 | u8(in) << 16 | u8(in) << 24; }
    private static int i16(InputStream in) throws IOException { return (short) (u8(in) | u8(in) << 8); }

    /** The line that comes closest to there, or null when none comes within so many km. It leads to where a train with this heading goes. */
    static Rails.Way closest(Context c, double x, double y, float most, float heading) throws IOException {
        try (InputStream in = open(c)) { return closest(in, x, y, most, heading); }
    }

    static Rails.Way closest(InputStream in, double x, double y, float most, float heading) throws IOException {
        double lat = Geo.lat(y), lon = Geo.lon(x), up = most / 111, side = up / Math.cos(Math.toRadians(lat));
        long read = 12;
        i32(in);
        int n = i32(in);
        i32(in);
        List<long[]> squares = new ArrayList<>();
        for (int i = 0; i < n; i++, read += 12) {
            int west = i16(in), south = i16(in);
            long at = i32(in) & 0xffffffffL, size = i32(in) & 0xffffffffL;
            if (lon > west - side && lon < west + 1 + side && lat > south - up && lat < south + 1 + up) squares.add(new long[] {at, size, west, south});
        }
        java.util.Collections.sort(squares, (a, b) -> Long.compare(a[0], b[0]));
        Rails.Way best = null;
        float off = most;
        for (long[] s : squares) {
            skip(in, s[0] - read);
            byte[] packed = new byte[(int) Math.min(s[1], 200000)];
            for (int got = 0; got < packed.length; ) { int k = in.read(packed, got, packed.length - got); if (k < 0) throw new EOFException(); got += k; }
            read = s[0] + packed.length;
            InputStream q = new java.io.BufferedInputStream(new InflaterInputStream(new ByteArrayInputStream(packed)), 4096);
            for (int lines = number(q); lines > 0; lines--) {
                int m = number(q) >> 1, px = 0, py = 0;
                if (m < 1 || m > 100000) throw new IOException("line");
                double[] wx = new double[m], wy = new double[m];
                boolean close = false;
                for (int i = 0; i < m; i++) {
                    px += number(q); py += number(q);
                    double lo = s[2] + px * UNIT, la = s[3] + py * UNIT;
                    close |= Math.abs(lo - lon) < 0.3 && Math.abs(la - lat) < 0.3;
                    wx[i] = lo; wy[i] = la;
                }
                if (!close || m < 2) continue;
                for (int i = 0; i < m; i++) { wx[i] = Geo.x(wx[i]); wy[i] = Geo.y(wy[i]); }
                Rails.Way w = new Rails.Way(wx, wy, true);
                float[] near = w.nearest(x, y, 0);
                if (near[1] < off) { off = near[1]; best = w; }
            }
        }
        return best == null ? null : best.toward(heading, x, y);
    }

    private static int number(InputStream in) throws IOException {
        int v = 0;
        for (int shift = 0; ; shift += 7) { int b = u8(in); v |= (b & 127) << shift; if (b < 128) break; if (shift > 28) throw new IOException("number"); }
        return (v & 1) != 0 ? -((v + 1) >>> 1) : v >>> 1;
    }

    /** Whether a passing siding lies there, and on which side for a train with this heading: 1 right, -1 left, 0 none. */
    static int siding(Context c, double x, double y, float heading) throws IOException {
        try (InputStream in = open(c)) { return siding(in, x, y, heading); }
    }

    static int siding(InputStream in, double x, double y, float heading) throws IOException {
        double lat = Geo.lat(y), lon = Geo.lon(x), k = Math.cos(Math.toRadians(lat));
        i32(in); i32(in);
        skip(in, i32(in) - 12L);
        for (int n = i32(in); n > 0; n--) {
            double lon1 = i32(in) / 1e5, lat1 = i32(in) / 1e5, lon2 = i32(in) / 1e5, lat2 = i32(in) / 1e5;
            int side = (byte) u8(in);
            if (Math.abs(lat1 - lat) > 0.3 || Math.abs(lon1 - lon) > 0.4) continue;
            double dx = (lon2 - lon1) * k, dy = lat2 - lat1, px = (lon - lon1) * k, py = lat - lat1, all = Math.hypot(dx, dy);
            if (all == 0) continue;
            double along = (px * dx + py * dy) / all, off = Math.abs(px * dy - py * dx) / all;
            if (along < 0 || along > all || off > 0.0004 + 0.08 * all) continue;  // It may bend between its ends.
            double a = Math.toRadians(heading);
            return dx * Math.sin(a) + dy * Math.cos(a) < 0 ? -side : side;
        }
        return 0;
    }
}
