package com.flightframe;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** The few aircraft worth calling people to the frame for, from assets/rare.txt. */
final class Rare {
    static final class Kind { final String title, about; Kind(String title, String about) { this.title = title; this.about = about; } }

    private final Map<String, Kind> types = new HashMap<>(), tails = new HashMap<>(), paints = new HashMap<>();

    /** Each line has a letter, what to look for, a title and a sentence, with tabs in between. */
    Rare(InputStream from) throws IOException {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(from, "UTF-8"))) {
            for (String l; (l = in.readLine()) != null; ) {
                String[] f = l.split("\t");
                if (f.length != 4 || l.startsWith("#")) continue;
                Map<String, Kind> into = f[0].equals("T") ? types : f[0].equals("R") ? tails : paints;
                Kind k = new Kind(f[2], f[3]);
                for (String one : f[1].split(" ")) into.put(one, k);
            }
        }
    }

    Set<String> types() { return types.keySet(); }
    Set<String> tails() { return tails.keySet(); }
    Set<String> paints() { return paints.keySet(); }

    /** paint: the name of its paint in the livery file, or "". Null for nearly all aircraft. */
    Kind of(Plane p, String paint) {
        Kind k = p.reg.isEmpty() ? null : tails.get(p.reg);
        if (k == null && !p.type.isEmpty()) k = types.get(p.type);
        return k != null || paint.isEmpty() ? k : paints.get(paint);
    }
}
