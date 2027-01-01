package com.flightframe;

import android.graphics.Bitmap;

/**
 * Turns a daytime photo into the same place at night. NASA's picture of city lights has only 500 m a pixel, so close in
 * it says how brightly each neighborhood is lit, and the photo's own light and dark puts that light on the streets,
 * roofs and runways.
 */
final class Night {
    /** light: red values of a square piece of the lights picture, side wide, of which the middle side - 2 * pad covers the photo. */
    static void paint(Bitmap photo, float[] light, int side, int pad, int z) {
        int n = photo.getWidth();
        float even = z <= 8 ? 0.42f : z == 9 ? 0.32f : z == 10 ? 0.2f : 0.13f;  // Light that falls everywhere, for views too wide to show streets.
        float bright = z >= 11 ? 1 / 0.66f : 1 / 0.8f;                          // Undoes the toning of the photos.
        int most = z >= 11 ? 170 : 200;
        float strength = z <= 8 ? 0.85f : z == 9 ? 0.68f : 0.6f;                // Low aircraft are orange too, and have to stand out.
        float[] lit = new float[256], shine = new float[256];
        for (int i = 0; i < 256; i++) {
            lit[i] = strength * (float) Math.pow(Math.max(0, i - 34) / 221.0, 1.2);
            shine[i] = even + 1.25f * (float) Math.pow(Math.min(1, i * bright * 0.8 / 185), 2);
        }
        // Counted in whole numbers and looked up, as this was half of the work for a picture. glow is in parts of 1024.
        int[] lits = new int[256], shines = new int[256];
        for (int i = 0; i < 256; i++) { lits[i] = Math.round(lit[i] * 4096); shines[i] = Math.round(shine[i] * 4096); }
        int top = 0;
        for (int i = 0; i < 256; i++) top = Math.max(top, shines[i]);
        int[] red = new int[(lits[255] * (top >> 4) >> 10) + 2], green = new int[red.length], blue = new int[red.length];  // In parts of 65536.
        for (int i = 0; i < red.length; i++) {
            float glow = i / 1024f, white = Math.max(0, Math.min(1, glow - 0.5f));
            red[i] = (int) ((3 + glow * 235 + white * 30) * 65536);
            green[i] = (int) ((6 + glow * 168 + white * 75) * 65536);
            blue[i] = (int) ((13 + glow * 90 + white * 110) * 65536);
        }
        int rows = 16;
        int[] row = new int[n * rows], over = new int[n], first = new int[n];
        float step = (side - 2f * pad) / n;
        for (int x = 0; x < n; x++) {
            float u = Math.max(0, Math.min(side - 1.001f, pad + (x + 0.5f) * step - 0.5f));
            first[x] = (int) u;
            over[x] = (int) ((u - (int) u) * 4096);
        }
        int[] across = new int[side];
        for (int y = 0; y < n; y++) {
            int at = y % rows * n;
            if (at == 0) photo.getPixels(row, 0, n, 0, y, n, Math.min(rows, n - y));
            float v = Math.max(0, Math.min(side - 1.001f, pad + (y + 0.5f) * step - 0.5f));
            int above = (int) v * side;
            float down = v - (int) v;
            for (int i = 0; i < side; i++) across[i] = (int) ((light[above + i] * (1 - down) + light[above + side + i] * down) * 1024);
            for (int x = 0; x < n; x++) {
                int a = first[x], o = over[x], l = across[a] * (4096 - o) + across[a + 1] * o >>> 22;  // Up to 255 * 1024 * 4096, which needs 30 bits.
                int p = row[at + x], r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                int lum = 77 * r + 151 * g + 28 * b, glow = lits[l] * (shines[lum >> 8] >> 4) >> 10;  // Both lum and the colors in parts of 256.
                row[at + x] = 0xff000000
                        | Math.min(most, (((r << 8) + lum) * 7209 >>> 8) + red[glow] >> 16) << 16
                        | Math.min(most, (((g << 8) + lum) * 9175 >>> 8) + green[glow] >> 16) << 8
                        | Math.min(most, (((b << 8) + lum) * 13107 >>> 8) + blue[glow] >> 16);
            }
            if (at == (rows - 1) * n || y == n - 1) photo.setPixels(row, 0, n, 0, y - at / n, n, at / n + 1);
        }
    }

    private Night() {}
}
