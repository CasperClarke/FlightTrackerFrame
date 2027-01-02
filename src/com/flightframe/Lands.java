package com.flightframe;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * What the land looks like in squares of a quarter of a degree, all over the world: assets/lands.bin, made by tools/make_lands.py, which says
 * how it is written. Kept as it is in the file, about 100 KB, as only one square is asked for at a time. Such a square is up to 28 km wide, so at a
 * coast assets/coast.bin, which Sea explains, says to within a mile where the land begins: one bit for each part, 1.4 MB.
 */
final class Lands {
    private static final String KINDS = "wcmhfpdui";  // Water, coast, mountains, hills, forest, farmland, desert, city, ice.
    private static final int WIDE = 1440, TALL = 720;
    private final byte[] file;
    private final int[] starts = new int[TALL];
    private int cell = -1, part = -1;
    private char kind, under;
    private final long[] coasts = new long[Sea.TALL * Sea.WIDE / 64 + 1], inland = new long[coasts.length];  // Squares with land and water in them, and with land alone.
    private final int[] before = new int[coasts.length];  // How many coasts there are in front of each of those.
    private long[] parts;                                 // Four for each of the coasts.

    Lands(InputStream from, InputStream coast) throws IOException {
        try (InputStream in = coast) {
            byte[] b = new byte[16384];
            int n = 0;
            for (int i = 0; i < Sea.TALL * Sea.WIDE; ) {
                int got = in.read(b, 0, Math.min(b.length, Sea.TALL * Sea.WIDE - i));
                if (got <= 0) throw new IOException("coast");
                for (int k = 0; k < got; k++, i++) {
                    if (i % 64 == 0) before[i / 64] = n;
                    if (b[k] == 1) inland[i / 64] |= 1L << i % 64; else if (b[k] != 0) { coasts[i / 64] |= 1L << i % 64; n++; }
                }
            }
            for (long left = 2L * Sea.TALL * Sea.WIDE; left > 0; ) { int got = in.read(b, 0, (int) Math.min(b.length, left)); if (got <= 0) throw new IOException("coast"); left -= got; }  // The ships' links.
            parts = new long[4 * n];
            for (int i = 0; i < n * 256; ) {
                int got = in.read(b, 0, Math.min(b.length, (n * 256 - i) / 4));
                if (got <= 0) throw new IOException("coast");
                for (int k = 0; k < got; k++) for (int q = 6; q >= 0; q -= 2, i++) if ((b[k] >> q & 3) >= 2) parts[i / 64] |= 1L << i % 64;
            }
        }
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

    /** What is right below a place, to within a mile: one of KINDS, but never the coast. */
    char below(double lat, double lon) {
        int r = (int) Math.floor((80 - lat) * 64), c = ((int) Math.floor((lon + 180) * 64) % (WIDE * 16) + WIDE * 16) % (WIDE * 16);
        if (r < 0 || r >= Sea.TALL * 16) { char k = at(lat, lon); return k == 'c' ? 'w' : k; }
        if (r * WIDE * 16 + c == part) return under;
        part = r * WIDE * 16 + c;
        int i = (r >> 4) * WIDE + (c >> 4);
        boolean whole = (inland[i / 64] >> i % 64 & 1) != 0;
        if (!whole) {
            if ((coasts[i / 64] >> i % 64 & 1) == 0) return under = 'w';
            int n = before[i / 64] + Long.bitCount(coasts[i / 64] & (1L << i % 64) - 1), bit = (r & 15) * 16 + (c & 15);
            if ((parts[4 * n + bit / 64] >> bit % 64 & 1) == 0) return under = 'w';
        }
        char k = at(lat, lon);
        if (whole && k == 'w') return under = 'w';  // A large lake: those are only in the map of the land.
        // Of a square at the coast nobody says what its land is like, so it is like the nearest one farther inland.
        double least = 99;
        under = k == 'w' || k == 'c' ? 'p' : k;
        if (k == 'w' || k == 'c') for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) {
            char o = at(lat + y * 0.25, lon + x * 0.25);
            double far = Math.hypot(y, x * Math.cos(Math.toRadians(lat)));
            if (o != 'w' && o != 'c' && far < least) { least = far; under = o; }
        }
        return under;
    }

    /** What the land behind a port is like: that of the nearest square inland, and hills where there is none, as on small islands. So also in place
     *  of mountains and forests in the warm part of the world: as drawn those have snow and spruces. */
    char behind(double lat, double lon) {
        double least = 99;
        char k = 'h';
        for (int y = -3; y <= 3; y++) for (int x = -3; x <= 3; x++) {
            char o = at(lat + y * 0.25, lon + x * 0.25);
            double far = Math.hypot(y, x * Math.cos(Math.toRadians(lat)));
            if (o != 'w' && o != 'c' && far < least) { least = far; k = o; }
        }
        return Math.abs(lat) < 40 && (k == 'm' || k == 'f') ? 'h' : k;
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
