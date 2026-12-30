package com.flightframe;

/**
 * Makes a radar picture fit to look at. It comes in few colors with hard steps between them, and as blocks when it is
 * stretched. So the colors are turned back into how strong the rain is, which can be smoothed, and that is painted anew.
 */
final class Radar {
    // RainViewer's "Universal Blue", one color for each dBZ: www.rainviewer.com/api/color-schemes.html
    private static final int RAIN_FROM = -10, SNOW_FROM = -9;
    private static final String RAIN =
            "63615914 66635a19 69665c1e 6c685d24 6f6b5f29 726e612e 75706234 78736439 7c75653e 7f786744 827b6949 857d6a4e 88806c54 8b826d59 8e856f5e 92887164 "
            + "9e93756e aa9e7978 b6a97e82 c2b4828c cec08796 d2c48ba0 d6c88faa dacc93b4 ded097be 88ddeeff 6cd1ebff 51c5e8ff 36bae5ff 1baee2ff 00a3e0ff 009ad5ff "
            + "0091caff 0088bfff 007fb4ff 0077aaff 0070a3ff 00699cff 006295ff 005b8eff 005588ff 005180ff 004e78ff 004a70ff 004768ff ffee00ff ffe000ff ffd200ff "
            + "ffc500ff ffb700ff ffaa00ff ff9f00ff ff9500ff ff8b00ff ff8100ff ff4400ff f23600ff e62800ff d91b00ff cd0d00ff c10000ff a80000ff 8f0000ff 760000ff "
            + "5d0000ff ffaaffff ff9fffff ff95ffff ff8bffff ff81ffff ff77ffff ff6cffff ff62ffff ff58ffff ff4effff ffffffff";
    private static final String SNOW =
            "ceffff0c cdffff19 ccffff26 cbffff33 cbffff3f caffff4c c9ffff59 c8ffff66 c7ffff72 c7ffff7f c6ffff8c c5ffff99 c4ffffa5 c3ffffb2 c3ffffbf c2ffffcc "
            + "c1ffffd8 c0ffffe5 bffffff2 bfffffff b8f8ffff b2f2ffff abebffff a5e5ffff 9fdfffff 98d8ffff 92d2ffff 8bcbffff 85c5ffff 7fbfffff 78b8ffff 72b2ffff "
            + "6babffff 65a5ffff 5f9fffff 5b9bffff 5898ffff 5595ffff 5292ffff 4f8fffff 4b8bffff 4888ffff 4585ffff 4282ffff 3f7fffff 3b7bffff 3878ffff 3575ffff "
            + "3272ffff 2f6fffff 2b6bffff 2868ffff 2565ffff 2262ffff 1f5fffff 1b5bffff 1858ffff 1555ffff 1252ffff 0f4fffff 0c4bffff 0948ffff 0645ffff 0242ffff "
            + "003fffff 003bffff 0038ffff 0035ffff 0032ffff 002fffff 002bffff 0028ffff 0025ffff 0022ffff 001fffff 001bffff 0018ffff 0015ffff 0012ffff 000fffff "
            + "000cffff 0009ffff 0006ffff 0002ffff 0000ffff";

    private static final int DRY = -10, STORM = 25;
    // Strength, then the color there. Drizzle that hardly reaches the ground isn't shown. Light rain is a veil the color of
    // mist, which thickens and turns to slate; only storms are warm.
    private static final long[][] RAIN_LOOK = {{11, 0xc3d2dc00L}, {18, 0xb4c6d43cL}, {25, 0x94aec46eL}, {32, 0x6f90b09cL}, {37, 0x6484a6b4L}, {41, 0xa8a58fc4L}, {45, 0xd9b36cd4L},
            {50, 0xd08a55e4L}, {55, 0xb95f50eeL}, {62, 0x9c4a66f4L}};
    private static final long[][] SNOW_LOOK = {{4, 0xf0f5f800L}, {12, 0xeaf1f63cL}, {20, 0xe2ebf278L}, {30, 0xd6e3eea8L}, {40, 0xc8d8e8c8L}};

    private static final int FINE = 4, LEVELS = (75 - DRY) * FINE + 1;  // The new colors are worked out for each quarter dBZ.
    private static final float[][] rainPaint = paint(RAIN_LOOK), snowPaint = paint(SNOW_LOOK);
    private static final int[] colors = new int[1024];      // A small hash table, from the old color
    private static final short[] meaning = new short[1024];  // to its strength, and 1000 more for snow.
    static {
        learn(RAIN, RAIN_FROM, 0);
        learn(SNOW, SNOW_FROM, 1000);
    }

    private static void learn(String list, int from, int kind) {
        for (String s : list.split(" ")) {
            int c = Integer.rotateRight((int) Long.parseLong(s, 16), 8);  // As ARGB.
            int i = place(c);
            if (colors[i] == 0) { colors[i] = c; meaning[i] = (short) (from + kind); }  // The strongest share one color, and count as the first.
            from++;
        }
    }

    private static int place(int c) {
        int i = (c * 0x9E3779B1) >>> 22;
        while (colors[i] != 0 && colors[i] != c) i = i + 1 & 1023;
        return i;
    }

    private static short nearest(int c) {
        long least = Long.MAX_VALUE;
        short best = DRY;
        for (int i = 0; i < colors.length; i++) {
            if (colors[i] == 0) continue;
            long far = 0;
            for (int shift = 0; shift < 32; shift += 8) { int d = (c >>> shift & 255) - (colors[i] >>> shift & 255); far += d * d; }
            if (far < least) { least = far; best = meaning[i]; }
        }
        return best;
    }

    private static float[][] paint(long[][] look) {
        float[][] p = new float[LEVELS][4];
        for (int i = 0; i < LEVELS; i++) {
            float v = DRY + (float) i / FINE;
            int k = 0;
            while (k < look.length - 2 && v > look[k + 1][0]) k++;
            float f = Math.max(0, Math.min(1, (v - look[k][0]) / (look[k + 1][0] - look[k][0])));
            for (int c = 0; c < 4; c++) {
                int shift = 24 - 8 * c;
                p[i][c] = (look[k][1] >> shift & 255) * (1 - f) + (look[k + 1][1] >> shift & 255) * f;
            }
        }
        return p;
    }

    /**
     * Paints a square piece of a picture, or gives back null where it is dry. from: the picture, width pixels wide and high,
     * as ARGB that isn't multiplied. soft: how far to smooth, in pixels.
     */
    static int[] paint(int[] from, int width, int left, int top, int size, float soft) {
        int edge = (int) Math.ceil(soft * 3), w = size + 2 * edge;
        float[] rain = new float[w * w], snow = null;
        int[] seen = new int[4096];
        short[] near = new short[4096];
        float most = DRY;
        int last = 0, means = DRY;
        for (int y = 0, i = 0; y < w; y++) {
            int row = Math.max(0, Math.min(width - 1, top + y - edge)) * width;
            for (int x = 0; x < w; x++, i++) {
                int c = from[row + Math.max(0, Math.min(width - 1, left + x - edge))];
                if (c != last) {
                    last = c;
                    if (c >>> 24 == 0) means = DRY;
                    else {
                        int at = place(c);
                        if (colors[at] != 0) means = meaning[at];
                        else {  // LibreWXR has colors in between too.
                            int k = (c * 0x9E3779B1) >>> 20;
                            if (seen[k] != c) { seen[k] = c; near[k] = nearest(c); }
                            means = near[k];
                        }
                    }
                }
                int v = means;
                if (v > 500) { v -= 1000; if (snow == null) snow = new float[w * w]; snow[i] = 1; }
                rain[i] = v;
                if (v > most) most = v;
            }
        }
        if (most <= 4) return null;
        float[] peaks = null;
        if (most > 34) {  // Small storms would be smoothed away with the rest, so those are kept sharper.
            peaks = new float[w * w];
            for (int i = 0; i < peaks.length; i++) peaks[i] = Math.max(rain[i], STORM);
            smooth(peaks, w, soft * 0.56f);
        }
        smooth(rain, w, soft);
        if (snow != null) smooth(snow, w, soft);
        int[] to = new int[size * size];
        boolean wet = false;
        for (int y = 0, o = 0; y < size; y++) {
            for (int x = 0, i = (y + edge) * w + edge; x < size; x++, i++, o++) {
                float v = rain[i], s = snow == null ? 0 : snow[i];
                if (peaks != null && v > STORM && peaks[i] > v) v = peaks[i];
                int level = Math.max(0, Math.min(LEVELS - 1, Math.round((v - DRY) * FINE)));
                float[] a = rainPaint[level], b = snowPaint[level];
                int alpha = Math.round(a[3] + (b[3] - a[3]) * s);
                if (alpha == 0) continue;
                wet = true;
                to[o] = alpha << 24 | Math.round(a[0] + (b[0] - a[0]) * s) << 16 | Math.round(a[1] + (b[1] - a[1]) * s) << 8 | Math.round(a[2] + (b[2] - a[2]) * s);
            }
        }
        return wet ? to : null;
    }

    /** Gaussian, first along the rows and then along the columns. */
    private static void smooth(float[] v, int w, float soft) {
        int r = (int) Math.ceil(soft * 2.5f);
        float[] g = new float[r + 1], line = new float[w + 2 * r];
        float sum = 0;
        for (int i = 0; i <= r; i++) { g[i] = (float) Math.exp(-i * i / (2 * soft * soft)); sum += i == 0 ? g[i] : 2 * g[i]; }
        for (int i = 0; i <= r; i++) g[i] /= sum;
        for (int pass = 0; pass < 2; pass++) {
            int step = pass == 0 ? 1 : w, next = pass == 0 ? w : 1;
            for (int k = 0; k < w; k++) {
                int start = k * next;
                for (int i = 0; i < line.length; i++) line[i] = v[start + Math.max(0, Math.min(w - 1, i - r)) * step];
                for (int i = 0; i < w; i++) {
                    float t = line[i + r] * g[0];
                    for (int d = 1; d <= r; d++) t += (line[i + r - d] + line[i + r + d]) * g[d];
                    v[start + i * step] = t;
                }
            }
        }
    }

    private Radar() {}
}
