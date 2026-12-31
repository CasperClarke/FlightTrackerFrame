package com.flightframe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Watched tails, or watched flights, that are asked about in one request: the services take a list of either. */
final class Batch {
    final String path;
    final List<String> ids;  // As the feed was given them: "r:N123AB", or "c:AAL123 ENY123".

    private Batch(String kind, List<String> ids) {
        this.ids = ids;
        StringBuilder s = new StringBuilder(kind);
        for (String id : ids) s.append(s.length() > kind.length() ? "," : "").append(id.substring(2).replace(' ', ','));
        path = s.toString();
    }

    static List<Batch> of(List<String> ids) {
        List<String> tails = new ArrayList<>(), flights = new ArrayList<>();
        for (String id : ids) (id.startsWith("c:") ? flights : tails).add(id);
        List<Batch> out = new ArrayList<>();
        if (!flights.isEmpty()) out.add(new Batch("callsign/", flights));
        if (!tails.isEmpty()) out.add(new Batch("registration/", tails));
        return out;
    }

    /** Whether this asks about nothing but the followed one, which is asked about anyway. */
    boolean only(String id) { return ids.size() == 1 && ids.get(0).equals(id); }

    private static boolean fits(String id, Plane p) {
        String name = id.substring(2);
        return id.startsWith("c:") ? Arrays.asList(name.split(" ")).contains(p.callsign) : Prefs.sameTail(name, p.reg);
    }

    /** Whether every one of them is among these. */
    boolean allIn(List<Plane> found) {
        for (String id : ids) {
            boolean in = false;
            for (int i = 0; i < found.size() && !in; i++) in = fits(id, found.get(i));
            if (!in) return false;
        }
        return true;
    }

    /** What was found for each; an empty list for those that aren't transmitting. */
    Map<String, List<Plane>> sort(List<Plane> found) {
        Map<String, List<Plane>> out = new LinkedHashMap<>();
        for (String id : ids) {
            List<Plane> of = new ArrayList<>();
            for (Plane p : found) if (fits(id, p)) of.add(p);
            out.put(id, of);
        }
        return out;
    }
}
