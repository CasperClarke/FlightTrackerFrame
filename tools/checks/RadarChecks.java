package com.flightframe;

/** Checks of how a radar picture is painted. See README.md for how to run it. */
public final class RadarChecks {
    private static int failed;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    private static final int W = 64, RAIN = 0xff0077aa, DRIZZLE = 0x96cec087, STORM = 0xffc10000, SNOW = 0xff7fbfff;  // 25, 10, 50 and 20 dBZ.

    private static int[] all(int color) { int[] p = new int[W * W]; java.util.Arrays.fill(p, color); return p; }
    private static int[] paint(int[] p) { return Radar.paint(p, W, 0, 0, W, 1.6f); }
    private static int middle(int[] p) { return p[W / 2 * W + W / 2]; }
    private static int red(int c) { return c >> 16 & 255; }
    private static int blue(int c) { return c & 255; }

    public static void main(String[] args) {
        is("dry", paint(all(0)), null);
        is("drizzle isn't shown", paint(all(DRIZZLE)), null);
        int rain = middle(paint(all(RAIN))), storm = middle(paint(all(STORM))), snow = middle(paint(all(SNOW)));
        is("rain", Integer.toHexString(rain), "6e94aec4");
        is("the same everywhere, also at the edges", paint(all(RAIN))[0] == rain, true);
        is("a storm is warm and more solid", red(storm) > blue(storm) + 80 && storm >>> 24 > rain >>> 24, true);
        is("snow is whiter than rain", red(snow) > red(rain) + 40, true);
        is("a color in between", Integer.toHexString(middle(paint(all(0xff0178ab)))), Integer.toHexString(rain));

        int[] half = all(0);
        for (int i = 0; i < half.length; i++) if (i % W >= W / 2) half[i] = RAIN;
        int[] p = paint(half);
        int most = 0;
        boolean up = true;
        for (int x = 1; x < W; x++) {
            int step = (p[W * 20 + x] >>> 24) - (p[W * 20 + x - 1] >>> 24);
            up &= step >= 0;
            most = Math.max(most, step);
        }
        is("an edge is soft", up && most > 0 && most < 60, true);

        int[] small = all(RAIN);
        for (int y = 30; y < 34; y++) for (int x = 30; x < 34; x++) small[y * W + x] = STORM;
        is("a small storm still shows", red(middle(paint(small))) > blue(middle(paint(small))) + 40, true);
        int[] whole = paint(small), part = Radar.paint(small, W, 16, 16, 32, 1.6f);
        boolean same = true;
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) same &= Math.abs((whole[(y + 16) * W + x + 16] >>> 24) - (part[y * 32 + x] >>> 24)) <= 1;
        is("pieces fit together", same, true);
        System.out.println(failed == 0 ? "all ok" : failed + " wrong");
        if (failed > 0) System.exit(1);
    }
}
