package com.flightframe;

/**
 * Rain, snow and storms. A radar picture comes in few colors with hard steps between them, so the colors are turned back
 * into how strong the rain is, which can be smoothed, and that is painted anew.
 */
final class Radar extends Look {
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
    private static final int RAIN_SEEN = 20, SNOW_SEEN = 11;  // From here on one can surely see it on the map.
    private static final float FEATHER = 2.2f;
    // Strength, then the color there, as on the usual weather map: green, yellow, orange, red. Snow is icy blue.
    // Drizzle that hardly reaches the ground isn't shown.
    private static final long[][] RAIN_LOOK = {{12, 0x84d6aa00L}, {20, 0x7ad4a26cL}, {27, 0x5cc287a4L}, {34, 0x4eb068c4L}, {39, 0xc8d05ed6L}, {43, 0xffd04ce4L},
            {48, 0xfe9a40eeL}, {53, 0xf05640f4L}, {59, 0xcc3c64f8L}, {66, 0xba64c8faL}};
    private static final long[][] SNOW_LOOK = {{5, 0xc0dcff00L}, {13, 0xc0dcff84L}, {21, 0xa4caffb2L}, {30, 0x88aefed0L}, {40, 0x9690f8e2L}};

    private static final int FINE = 4, LEVELS = (75 - DRY) * FINE + 1;  // The new colors are worked out for each quarter dBZ.
    private static final float[][] rainPaint = ramp(RAIN_LOOK), snowPaint = ramp(SNOW_LOOK);
    private static final int[] colors = new int[1024];    // A small hash table, from the old color
    private static final byte[] meaning = new byte[1024];  // to its strength, counted from 1, with the top bit for snow.
    static {
        learn(RAIN, RAIN_FROM, 0);
        learn(SNOW, SNOW_FROM, 128);
    }

    private static void learn(String list, int from, int kind) {
        for (String s : list.split(" ")) {
            int c = Integer.rotateRight((int) Long.parseLong(s, 16), 8);  // As ARGB.
            int i = place(c);
            if (colors[i] == 0) { colors[i] = c; meaning[i] = (byte) (from - DRY + 1 | kind); }  // The strongest share one color, and count as the first.
            from++;
        }
    }

    private static int place(int c) {
        int i = (c * 0x9E3779B1) >>> 22;
        while (colors[i] != 0 && colors[i] != c) i = i + 1 & 1023;
        return i;
    }

    private static byte nearest(int c) {
        long least = Long.MAX_VALUE;
        byte best = 0;
        for (int i = 0; i < colors.length; i++) {
            if (colors[i] == 0) continue;
            long far = 0;
            for (int shift = 0; shift < 32; shift += 8) { int d = (c >>> shift & 255) - (colors[i] >>> shift & 255); far += d * d; }
            if (far < least) { least = far; best = meaning[i]; }
        }
        return best;
    }

    private static float[][] ramp(long[][] look) {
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

    /** How strong the rain is in the middle of these few pixels of what read() made, in dBZ, or 0 for none. Less than 0 for snow. shown: whether the map shows something there, 1 or 0, or -1 when that isn't known. */
    static int echo(byte[] levels, int size, int x, int y, int shown) {
        int all = 0, snow = 0, n = 0;
        for (int j = Math.max(0, y - 2); j <= Math.min(size - 1, y + 2); j++) for (int i = Math.max(0, x - 2); i <= Math.min(size - 1, x + 2); i++) {
            byte b = levels[j * size + i];
            n++;
            all += b & 127;
            if (b < 0) snow += b & 127;
        }
        boolean white = snow * 2 > all;
        int dbz = all / n - 1 + DRY;
        if (shown == 0 || shown < 0 && dbz < (white ? SNOW_SEEN : RAIN_SEEN)) return 0;
        dbz = Math.max(1, dbz);
        return white ? -dbz : dbz;
    }

    @Override byte[] read(int[] from) {
        byte[] to = new byte[from.length];
        int[] seen = new int[4096];
        byte[] near = new byte[4096];
        int last = 0;
        byte means = 0;
        boolean wet = false;
        for (int i = 0; i < from.length; i++) {
            int c = from[i];
            if (c != last) {
                last = c;
                means = 0;
                if (c >>> 24 != 0) {
                    int at = place(c);
                    if (colors[at] != 0) means = meaning[at];
                    else {  // LibreWXR has colors in between too.
                        int k = (c * 0x9E3779B1) >>> 20;
                        if (seen[k] != c) { seen[k] = c; near[k] = nearest(c); }
                        means = near[k];
                    }
                }
            }
            to[i] = means;
            wet |= (means & 127) > 13;
        }
        return wet ? to : null;
    }

    @Override int[] paint(float[] rain, float[] snow, int wide, int tall, float soft) {
        float most = 0;
        for (float v : rain) most = Math.max(most, v);
        if (most <= 13) return null;
        float[] peaks = null;
        if (most > 45) {  // Small storms would be smoothed away with the rest, so those are kept sharper.
            peaks = new float[rain.length];
            for (int i = 0; i < peaks.length; i++) peaks[i] = Math.max(rain[i], STORM - DRY);
            smooth(peaks, wide, tall, soft * 0.6f);
        }
        smooth(rain, wide, tall, soft);
        if (snow != null) smooth(snow, wide, tall, soft);
        int[] to = new int[rain.length];
        float[] solid = new float[rain.length];
        for (int i = 0; i < to.length; i++) {
            float v = rain[i], s = snow == null ? 0 : snow[i];
            if (peaks != null && v > STORM - DRY && peaks[i] > v) v = peaks[i];
            int level = Math.max(0, Math.min(LEVELS - 1, Math.round((v - 1) * FINE)));
            float[] a = rainPaint[level], b = snowPaint[level];
            solid[i] = a[3] + (b[3] - a[3]) * s;
            to[i] = Math.round(a[0] + (b[0] - a[0]) * s) << 16 | Math.round(a[1] + (b[1] - a[1]) * s) << 8 | Math.round(a[2] + (b[2] - a[2]) * s);
        }
        return feather(to, solid, wide, tall, soft * FEATHER) ? to : null;
    }
}
