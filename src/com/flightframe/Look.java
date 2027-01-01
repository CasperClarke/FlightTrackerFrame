package com.flightframe;

/**
 * What the pictures of a weather service mean, and how that is painted. A whole view is painted in one go, out of all the
 * pictures it takes, and smoothed by what it measures on the screen: so there are no seams, and the edges are as soft
 * from far away as from near.
 */
abstract class Look {
    /** Stands for a picture with nothing on it. */
    static final byte[] CLEAR = new byte[0];
    static final double SMOOTH = 1.3;  // In pixels of the pictures.

    /** The picture at this place, CLEAR, or null if it isn't there. */
    interface Pictures { byte[] at(int x, int y); }
    interface Stop { boolean now(); }

    /** Turns colors, as ARGB that isn't multiplied, into strengths from 1 to 127, with the top bit for snow. null if there is nothing to show. */
    abstract byte[] read(int[] from);

    /** Paints strengths, and spoils them. soft: how far to smooth, in pixels. null if there is nothing to show. */
    abstract int[] paint(float[] level, float[] snow, int wide, int tall, float soft);

    /**
     * Paints a view. xs, ys: where its columns and rows are on the flat world, which is 1 wide. from: pictures of this size
     * each, n across the world. step: how much of the world a pixel is wide. stop: asked now and then whether to give up, or null.
     */
    final int[] paint(double[] xs, double[] ys, Pictures from, int size, int n, double step, float least, Stop stop) {
        int wide = xs.length, tall = ys.length, all = n * size;
        float[] level = new float[wide * tall], snow = new float[wide * tall];
        int[] at = new int[wide];
        float[] part = new float[wide];
        for (int i = 0; i < wide; i++) {
            double x = (xs[i] - Math.floor(xs[i])) * all - 0.5;
            at[i] = (int) Math.floor(x);
            part[i] = (float) (x - at[i]);
        }
        float[][] rows = new float[2][wide], snows = new float[2][wide];
        int[] has = {-9, -9};
        boolean any = false, snowy = false;
        for (int j = 0; j < tall; j++) {
            if (stop != null && j % 32 == 0 && stop.now()) return null;
            if (ys[j] <= 0 || ys[j] >= 1) continue;
            double y = ys[j] * all - 0.5;
            int y0 = (int) Math.floor(y);
            float f = (float) (y - y0);
            for (int k = 0; k < 2; k++) {
                int r = y0 + k, slot = r & 1;
                if (has[slot] == r) continue;
                has[slot] = r;
                snowy |= row(from, Math.max(0, Math.min(all - 1, r)), size, n, at, part, rows[slot], snows[slot]);
            }
            float[] a = rows[y0 & 1], b = rows[y0 + 1 & 1], sa = snows[y0 & 1], sb = snows[y0 + 1 & 1];
            for (int i = 0, o = j * wide; i < wide; i++, o++) {
                level[o] = a[i] + (b[i] - a[i]) * f;
                snow[o] = sa[i] + (sb[i] - sa[i]) * f;
                any |= level[o] > 0;
            }
        }
        return any && (stop == null || !stop.now()) ? paint(level, snowy ? snow : null, wide, tall, Math.max(least, (float) (SMOOTH / all / step))) : null;
    }

    /** One row of pixels, read between the columns. Says whether there is snow in it. */
    private static boolean row(Pictures from, int r, int size, int n, int[] at, float[] part, float[] level, float[] snow) {
        int ty = r / size, in = r % size * size, all = n * size, last = -1;
        byte[] p = CLEAR;
        boolean snowy = false;
        for (int i = 0; i < at.length; i++) {
            float v = 0, s = 0;
            for (int k = 0; k < 2; k++) {
                int x = (at[i] + k + all) % all, tx = x / size;
                if (tx != last) { last = tx; p = from.at(tx, ty); if (p == null) p = CLEAR; }
                if (p.length == 0) continue;
                byte b = p[in + x % size];
                float share = k == 0 ? 1 - part[i] : part[i];
                v += (b & 127) * share;
                if (b < 0) s += share;
            }
            level[i] = v;
            snow[i] = s;
            snowy |= s > 0;
        }
        return snowy;
    }

    /**
     * Adds how solid each dot is, from 0 to 255, with soft edges. Rain begins so suddenly that smoothing its strength alone
     * still leaves an edge: only the lightest rain fades, and that is a thin line. False if nothing is left to see.
     */
    static boolean feather(int[] to, float[] solid, int wide, int tall, float soft) {
        smooth(solid, wide, tall, soft);
        boolean any = false;
        for (int i = 0; i < to.length; i++) {
            int alpha = Math.round(solid[i]);
            any |= alpha > 0;
            to[i] = alpha == 0 ? 0 : alpha << 24 | to[i] & 0xffffff;
        }
        return any;
    }

    /** Gaussian, first along the rows and then down the columns; those also row by row, which is far quicker for the memory. */
    static void smooth(float[] v, int wide, int tall, float soft) {
        int r = (int) Math.ceil(soft * 2.5f);
        float[] g = new float[r + 1], line = new float[wide + 2 * r];
        float sum = 0;
        for (int i = 0; i <= r; i++) { g[i] = (float) Math.exp(-i * i / (2 * soft * soft)); sum += i == 0 ? g[i] : 2 * g[i]; }
        for (int i = 0; i <= r; i++) g[i] /= sum;
        boolean[] empty = new boolean[tall];
        for (int y = 0; y < tall; y++) {
            int start = y * wide;
            float most = 0;
            for (int i = 0; i < wide; i++) if (v[start + i] > most) most = v[start + i];
            if (empty[y] = most == 0) continue;
            System.arraycopy(v, start, line, r, wide);
            for (int i = 0; i < r; i++) { line[i] = line[r]; line[wide + r + i] = line[wide + r - 1]; }
            for (int i = 0; i < wide; i++) {
                float t = line[i + r] * g[0];
                for (int d = 1, a = i + r - 1, b = i + r + 1; d <= r; d++, a--, b++) t += (line[a] + line[b]) * g[d];
                v[start + i] = t;
            }
        }
        float[][] old = new float[r + 1][wide];  // The rows above, as they were.
        for (int y = 0; y < tall; y++) {
            float[] mine = old[y % (r + 1)];
            int start = y * wide;
            System.arraycopy(v, start, mine, 0, wide);
            boolean none = true;
            for (int k = Math.max(0, y - r); none && k <= Math.min(tall - 1, y + r); k++) none = empty[k];
            if (none) continue;
            for (int i = 0; i < wide; i++) v[start + i] = mine[i] * g[0];
            for (int d = 1; d <= r; d++) {
                int up = Math.max(0, y - d), down = Math.min(tall - 1, y + d);
                float k = g[d];
                if (!empty[up]) { float[] a = old[up % (r + 1)]; for (int i = 0; i < wide; i++) v[start + i] += a[i] * k; }
                if (empty[down]) continue;
                if (down == y) for (int i = 0; i < wide; i++) v[start + i] += mine[i] * k;
                else for (int i = 0, b = down * wide; i < wide; i++) v[start + i] += v[b + i] * k;
            }
        }
    }
}
