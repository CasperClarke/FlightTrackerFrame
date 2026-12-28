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
        int[] row = new int[n];
        float step = (side - 2f * pad) / n;
        for (int y = 0; y < n; y++) {
            photo.getPixels(row, 0, n, 0, y, n, 1);
            float v = Math.max(0, Math.min(side - 1.001f, pad + (y + 0.5f) * step - 0.5f));
            int top = (int) v * side;
            float down = v - (int) v;
            for (int x = 0; x < n; x++) {
                float u = Math.max(0, Math.min(side - 1.001f, pad + (x + 0.5f) * step - 0.5f));
                int a = top + (int) u;
                float over = u - (int) u;
                float l = (light[a] * (1 - over) + light[a + 1] * over) * (1 - down) + (light[a + side] * (1 - over) + light[a + side + 1] * over) * down;
                int p = row[x], r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                float lum = 0.3f * r + 0.59f * g + 0.11f * b, glow = lit[(int) l] * shine[(int) lum], white = Math.max(0, Math.min(1, glow - 0.5f));
                row[x] = 0xff000000
                        | Math.min(most, (int) ((r + lum) * 0.11f + 3 + glow * 235 + white * 30)) << 16
                        | Math.min(most, (int) ((g + lum) * 0.14f + 6 + glow * 168 + white * 75)) << 8
                        | Math.min(most, (int) ((b + lum) * 0.20f + 13 + glow * 90 + white * 110));
            }
            photo.setPixels(row, 0, n, 0, y, n, 1);
        }
    }

    private Night() {}
}
