package com.flightframe;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** Every airport and airfield, from OurAirports. Kept as arrays and raw text, because there are nearly 50,000. */
final class Airports {
    static final class Airport {
        String code, iata, place;  // code is what route tables use, usually ICAO.
        double lat, lon;
        int elevation;
        char kind;                 // L large, M with airline service, N medium without it, S small.
        boolean small() { return kind == 'S'; }
        String shown() { return iata.isEmpty() ? code : iata; }
        private Times.Zone zone;
        /** Its clock, or null when that isn't known. */
        Times.Zone zone() { return zone != null ? zone : (zone = Times.at(lat, lon)); }
    }

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final byte[] text;
    private int count;
    private int[] line = new int[50000];
    private float[] lat = new float[50000], lon = new float[50000];
    private final Map<String, Integer> byCode = new HashMap<>();
    private int firstSmall = -1;
    // The same airports by degrees north, so that looking around one place doesn't go through all of them.
    private final int[] band = new int[182], sorted;
    private final android.util.SparseArray<Airport> ready = new android.util.SparseArray<>();  // Those looked at before: the same few, over and over.

    private static int band(double lat) { return Math.max(0, Math.min(180, (int) Math.floor(lat) + 90)); }

    Airports(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(2500000);
        byte[] part = new byte[65536];
        for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
        text = out.toByteArray();
        // Read by hand: splitting every line into strings takes several seconds on a slow frame.
        int[] tab = new int[6];
        for (int at = 0; at < text.length; ) {
            int end = at, tabs = 0;
            for (; end < text.length && text[end] != '\n'; end++) if (text[end] == '\t' && tabs < 6) tab[tabs++] = end;
            if (tabs == 6) {
                if (count == line.length) {
                    line = Arrays.copyOf(line, count * 2);
                    lat = Arrays.copyOf(lat, count * 2);
                    lon = Arrays.copyOf(lon, count * 2);
                }
                line[count] = at;
                lat[count] = number(tab[2] + 1, tab[3]);
                lon[count] = number(tab[3] + 1, tab[4]);
                if (text[at] == 'S') { if (firstSmall < 0) firstSmall = count; }
                else byCode.put(new String(text, tab[0] + 1, tab[1] - tab[0] - 1, UTF8), count);
                count++;
            }
            at = end + 1;
        }
        if (firstSmall < 0) firstSmall = count;
        for (int i = 0; i < count; i++) band[band(lat[i]) + 1]++;
        for (int i = 1; i < band.length; i++) band[i] += band[i - 1];
        sorted = new int[count];
        int[] next = Arrays.copyOf(band, band.length);
        for (int i = 0; i < count; i++) sorted[next[band(lat[i])]++] = i;
    }

    /** A plain decimal, such as -84.4281. */
    private float number(int from, int to) {
        boolean minus = text[from] == '-';
        double whole = 0, scale = 0;
        for (int i = minus ? from + 1 : from; i < to; i++) {
            if (text[i] == '.') { scale = 1; continue; }
            whole = whole * 10 + text[i] - '0';
            scale *= 10;
        }
        double v = scale > 0 ? whole / scale : whole;
        return (float) (minus ? -v : v);
    }

    /** The flight log asks too, from its own thread. */
    private synchronized Airport get(int i) {
        Airport a = ready.get(i);
        if (a == null) {
            if (ready.size() >= 1000) ready.clear();
            ready.put(i, a = read(i));
        }
        return a;
    }

    private Airport read(int i) {
        int end = line[i];
        while (end < text.length && text[end] != '\n') end++;
        String[] f = new String(text, line[i], end - line[i], UTF8).split("\t", -1);
        Airport a = new Airport();
        a.kind = f[0].charAt(0);
        a.code = f[1]; a.iata = f[2]; a.place = f[6];
        a.lat = lat[i]; a.lon = lon[i];
        a.elevation = (int) Float.parseFloat(f[5]);
        if (a.elevation == 0) a.elevation = missing(i);
        return a;
    }

    /** Where the list has no height it says 0, like by the sea. Among fields that all lie high it is about as high as the nearest. */
    private int missing(int i) {
        double near = 40, dLat = near / 110, dLon = dLat / Math.max(0.1, Math.cos(Math.toRadians(lat[i])));
        int known = 0, lowest = Integer.MAX_VALUE, nearest = 0;
        for (int k = band[band(lat[i] - dLat)], end = band[band(lat[i] + dLat) + 1]; k < end; k++) {
            int j = sorted[k], at = line[j];
            if (Math.abs(lat[j] - lat[i]) > dLat || Math.abs(lon[j] - lon[i]) > dLon) continue;
            for (int tabs = 0; tabs < 5; ) if (text[at++] == '\t') tabs++;
            int stop = at;
            while (text[stop] != '\t') stop++;
            int feet = (int) Float.parseFloat(new String(text, at, stop - at, UTF8));
            if (feet == 0) continue;
            known++;
            lowest = Math.min(lowest, feet);
            double km = Geo.km(lat[i], lon[i], lat[j], lon[j]);
            if (km < near) { near = km; nearest = feet; }
        }
        return known >= 3 && lowest > 500 ? nearest : 0;
    }

    /** How high something is above the airfields around it, the larger ones before the small. Above the sea where there are none. */
    float above(double atLat, double atLon, float altFt) {
        Airport a = best(atLat, atLon, 40, true, (b, km) -> b.small() ? km + 10 : km);
        return a == null ? altFt : altFt - a.elevation;
    }

    /** An airport that isn't small, by the code route tables use. */
    Airport find(String code) {
        Integer i = byCode.get(code);
        return i == null ? null : get(i);
    }

    /**
     * What someone types: ORD, KORD or, for American fields without a code of their own, PWK for KPWK. Small fields have
     * short local codes, FCI for KFCI, and countries share some of those: then it is the one nearest home. Null when unknown.
     */
    Airport named(String typed, double homeLat, double homeLon) {
        String s = typed.trim().toUpperCase(java.util.Locale.US);
        if (s.length() < 3) return null;
        byte[] iata = s.getBytes(UTF8);
        for (int i = 0; i < firstSmall; i++) {
            int at = line[i] + 2;
            while (text[at++] != '\t') { }
            if (is(at, iata)) return get(i);
        }
        Airport a = find(s);
        if (a == null) a = find("K" + s);
        if (a != null) return a;
        byte[] code = s.getBytes(UTF8), bare = s.length() == 4 && s.charAt(0) == 'K' ? s.substring(1).getBytes(UTF8) : code;
        double least = Double.MAX_VALUE;
        for (int i = firstSmall; i < count; i++) {
            if (!coded(i, code) && !coded(i, bare)) continue;
            double km = Geo.km(homeLat, homeLon, lat[i], lon[i]);
            if (km < least) { least = km; a = get(i); }
        }
        return a;
    }

    /** Whether the line has this code, right after its kind. */
    private boolean coded(int i, byte[] code) {
        return is(line[i] + 2, code);
    }

    /** Whether the part of a line that starts here is exactly this. */
    private boolean is(int at, byte[] code) {
        for (byte b : code) if (text[at++] != b) return false;
        return text[at] == '\t';
    }

    /** The airports around a place, largest first, down to the given kind. */
    java.util.List<Airport> around(double atLat, double atLon, double dLat, double dLon, char least) {
        java.util.List<Airport> out = new java.util.ArrayList<>();
        int[] found = new int[64];
        int n = 0;
        for (int k = band[band(atLat - dLat)], end = band[band(atLat + dLat) + 1]; k < end; k++) {
            int i = sorted[k];
            if (Math.abs(lat[i] - atLat) > dLat || text[line[i]] > least) continue;
            double across = Math.abs(lon[i] - atLon);
            if (Math.min(across, 360 - across) > dLon) continue;
            if (n == found.length) found = Arrays.copyOf(found, 2 * n);
            found[n++] = i;
        }
        Arrays.sort(found, 0, n);  // Back in the order of the list.
        for (int k = 0; k < n; k++) out.add(get(found[k]));
        java.util.Collections.sort(out, (a, b) -> "LMNS".indexOf(a.kind) - "LMNS".indexOf(b.kind));
        return out;
    }

    interface Score { /** Lower is better; NaN when it can't be this one. */ double of(Airport a, double km); }

    /** The best airport within reach, or null. */
    Airport best(double atLat, double atLon, double reachKm, boolean small, Score score) {
        double dLat = reachKm / 110, dLon = dLat / Math.max(0.1, Math.cos(Math.toRadians(atLat)));
        Airport best = null;
        double least = Double.MAX_VALUE;
        for (int k = band[band(atLat - dLat)], end = band[band(atLat + dLat) + 1]; k < end; k++) {
            int i = sorted[k];
            if (!small && i >= firstSmall || Math.abs(lat[i] - atLat) > dLat) continue;
            double across = Math.abs(lon[i] - atLon);
            if (Math.min(across, 360 - across) > dLon) continue;
            double km = Geo.km(atLat, atLon, lat[i], lon[i]);
            if (km > reachKm) continue;
            Airport a = get(i);
            double s = score.of(a, km);
            if (s < least) { least = s; best = a; }
        }
        return best;
    }
}
