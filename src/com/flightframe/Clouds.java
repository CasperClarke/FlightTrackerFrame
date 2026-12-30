package com.flightframe;

/** Clouds as satellites see them by their cold, so by night too. The colder the top, the whiter. */
final class Clouds extends Look {
    // How bright the picture is, where clouds begin to show and where they are thickest. Cold ground is dimly bright too.
    private static final float FROM = 42, TO = 100;

    @Override byte[] read(int[] from) {
        byte[] to = new byte[from.length];
        boolean any = false;
        for (int i = 0; i < from.length; i++) {
            if (from[i] >>> 24 == 0) continue;
            to[i] = (byte) ((from[i] >> 16 & 255) / 2);
            any |= to[i] > FROM;
        }
        return any ? to : null;
    }

    @Override int[] paint(float[] cloud, float[] none, int wide, int tall, float soft) {
        smooth(cloud, wide, tall, soft);
        int[] to = new int[cloud.length];
        for (int i = 0; i < to.length; i++) {
            float t = Math.max(0, Math.min(1, (cloud[i] - FROM) / (TO - FROM)));
            cloud[i] = 255 * t * t * (3 - 2 * t);
            to[i] = 0xf2f5f8;
        }
        return feather(to, cloud, wide, tall, soft * 1.6f) ? to : null;
    }
}
