package com.flightframe;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The few aircraft worth calling people to the frame for, from assets/rare.txt or the livery file. Main thread only. */
final class Rare {
    static final class Kind { final String title, about; Kind(String title, String about) { this.title = title; this.about = about; } }

    private final Map<String, Kind> types = new HashMap<>(), tails = new HashMap<>(), paints = new HashMap<>();

    private final String list;                         // What the livery file calls the same list.
    private final List<String[]> own = new ArrayList<>();
    private Object looked;                             // The livery file that these are from.

    /** Each line has a letter, what to look for, a title and a sentence, with tabs in between. A livery file that has such lines replaces them all. */
    Rare(InputStream from, String list) throws IOException {
        this.list = list;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(from, "UTF-8"))) {
            for (String l; (l = in.readLine()) != null; ) {
                String[] f = l.split("\t");
                if (f.length == 4 && !l.startsWith("#")) own.add(f);
            }
        }
    }

    /** Only what is in here. */
    Rare(InputStream from) throws IOException { this(from, ""); }

    private void look() {
        if (looked == Tables.mark()) return;
        looked = Tables.mark();
        types.clear(); tails.clear(); paints.clear();
        List<String[]> newer = Tables.of(list);
        for (String[] f : newer.isEmpty() ? own : newer) {
            Map<String, Kind> into = f[0].equals("T") ? types : f[0].equals("R") ? tails : paints;
            Kind k = new Kind(f[2], f[3]);
            for (String one : f[1].split(" ")) into.put(one, k);
        }
    }

    Set<String> types() { look(); return types.keySet(); }
    Set<String> tails() { look(); return tails.keySet(); }
    Set<String> paints() { look(); return paints.keySet(); }

    /** paint: the name of its paint in the livery file, or "". Null for nearly all aircraft. */
    Kind of(Plane p, String paint) {
        look();
        Kind k = p.reg.isEmpty() ? null : tails.get(p.reg);
        if (k == null && !p.type.isEmpty()) k = types.get(p.type);
        return k != null || paint.isEmpty() ? k : paints.get(paint);
    }
}
