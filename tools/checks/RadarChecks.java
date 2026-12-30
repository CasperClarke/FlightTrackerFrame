package com.flightframe;

/** Checks of how rain and clouds are painted. See README.md for how to run it. */
public final class RadarChecks {
    private static int failed;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static final int W = 128, RAIN = 0xff0077aa, DRIZZLE = 0x96cec087, STORM = 0xffc10000, SNOW = 0xff7fbfff;  // 25, 10, 50 and 20 dBZ.
    private static final Look radar = new Radar(), clouds = new Clouds();

    private static int[] all(int color) { int[] p = new int[W * W]; java.util.Arrays.fill(p, color); return p; }
    /** The same picture four times, two by two, looked at whole: a dot for each pixel. */
    private static int[] paint(Look look, int[]... four) {
        byte[][] read = new byte[4][];
        for (int i = 0; i < 4; i++) { read[i] = look.read(four[i % four.length]); if (read[i] == null) read[i] = Look.CLEAR; }
        double[] at = new double[2 * W];
        for (int i = 0; i < at.length; i++) at[i] = (i + 0.5) / at.length;
        return look.paint(at, at, (x, y) -> read[y * 2 + x], W, 2, 0.5 / W, 2, null);
    }
    private static int at(int[] p, int x, int y) { return p[y * 2 * W + x]; }
    private static int middle(int[] p) { return at(p, W / 2, W / 2); }
    private static int red(int c) { return c >> 16 & 255; }
    private static int green(int c) { return c >> 8 & 255; }
    private static int blue(int c) { return c & 255; }
    /** The biggest step in how solid it is along the middle row. */
    private static int step(int[] p) {
        int most = 0;
        for (int x = 1; x < 2 * W; x++) most = Math.max(most, Math.abs((at(p, x, W / 2) >>> 24) - (at(p, x - 1, W / 2) >>> 24)));
        return most;
    }

    public static void main(String[] args) {
        is("dry", radar.read(all(0)) == null && paint(radar, all(0)) == null, true);
        is("drizzle isn't shown", paint(radar, all(DRIZZLE)), null);
        int rain = middle(paint(radar, all(RAIN))), storm = middle(paint(radar, all(STORM))), snow = middle(paint(radar, all(SNOW)));
        is("rain is green", green(rain) > red(rain) + 40 && green(rain) > blue(rain) + 30, true);
        is("a storm is warm and more solid", red(storm) > green(storm) + 60 && storm >>> 24 > rain >>> 24, true);
        is("snow is blue", blue(snow) > red(snow) + 60, true);
        is("a color in between", middle(paint(radar, all(0xff0178ab))) == rain, true);

        is("no seam between pictures", step(paint(radar, all(RAIN))), 0);
        is("nor across the edge of the map", at(paint(radar, all(RAIN)), 0, W / 2) == rain, true);
        int[] edge = paint(radar, all(RAIN), all(0));
        is("an edge is soft", step(edge) > 0 && step(edge) <= (rain >>> 24) / 10, true);  // Beside how solid the rain is.
        int wide = 0;
        for (int x = W / 2; x < 3 * W / 2; x++) { int a = at(edge, x, W / 2) >>> 24, full = rain >>> 24; if (a > full / 20 && a < full * 19 / 20) wide++; }
        is("and wide", wide >= 12, true);

        int[] small = all(RAIN);
        for (int y = 61; y < 67; y++) for (int x = 61; x < 67; x++) small[y * W + x] = STORM;
        is("a small storm still shows", red(middle(paint(radar, small))) > red(rain) + 40, true);

        is("clear sky", paint(clouds, all(0)), null);
        is("cold ground isn't cloud", paint(clouds, all(0x60505050)), null);
        int high = middle(paint(clouds, all(0xc8d0d0d0))), low = middle(paint(clouds, all(0x90848484)));
        is("high clouds are thicker", high >>> 24 > (low >>> 24) + 100 && low >>> 24 > 0, true);
        is("clouds have soft edges", step(paint(clouds, all(0xc8d0d0d0), all(0))) <= 40, true);
        System.out.println(failed == 0 ? "all ok" : failed + " wrong");
        if (failed > 0) System.exit(1);
    }
}
