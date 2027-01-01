package com.flightframe;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * What the land looks like in squares of a quarter of a degree, all over the world: assets/lands.bin, made by tools/make_lands.py, which says
 * how it is written. Kept as it is in the file, about 100 KB, as only one square is asked for at a time.
 */
final class Lands {
    private static final String KINDS = "wcmhfpdui";  // Water, coast, mountains, hills, forest, farmland, desert, city, ice.
    private static final int WIDE = 1440, TALL = 720;
    private final byte[] file;
    private final int[] starts = new int[TALL];
    private int cell = -1;
    private char kind;

    Lands(InputStream from) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(110000);
        try (InputStream in = from) {
            byte[] part = new byte[16384];
            for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
        }
        file = out.toByteArray();
        int at = 2 * TALL;
        for (int i = 0; i < TALL; i++) { starts[i] = at; at += (file[2 * i] & 255) << 8 | file[2 * i + 1] & 255; }
        if (at != file.length) throw new IOException("lands: " + file.length + " bytes, not " + at);
    }

    /** One of KINDS. */
    char at(double lat, double lon) {
        int row = Math.max(0, Math.min(TALL - 1, (int) Math.floor((90 - lat) * 4))), column = ((int) Math.floor((lon + 180) * 4) % WIDE + WIDE) % WIDE;
        if (row * WIDE + column == cell) return kind;
        cell = row * WIDE + column;
        int i = starts[row];
        for (int past = (file[i] & 15) + 1; past <= column; past += (file[i] & 15) + 1) i++;
        return kind = KINDS.charAt((file[i] & 255) >> 4);
    }
}
