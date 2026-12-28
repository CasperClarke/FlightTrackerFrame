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
    }

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final byte[] text;
    private int count;
    private int[] line = new int[50000];
    private float[] lat = new float[50000], lon = new float[50000];
    private final Map<String, Integer> byCode = new HashMap<>();
    private int firstSmall = -1;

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

    private Airport get(int i) {
        int end = line[i];
        while (end < text.length && text[end] != '\n') end++;
        String[] f = new String(text, line[i], end - line[i], UTF8).split("\t", -1);
        Airport a = new Airport();
        a.kind = f[0].charAt(0);
        a.code = f[1]; a.iata = f[2]; a.place = f[6];
        a.lat = lat[i]; a.lon = lon[i];
        a.elevation = (int) Float.parseFloat(f[5]);
        return a;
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
        for (int i = 0; i < firstSmall; i++) { Airport a = get(i); if (a.iata.equals(s)) return a; }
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
        int at = line[i] + 2;
        for (byte b : code) if (text[at++] != b) return false;
        return text[at] == '\t';
    }

    /** The airports around a place, largest first, down to the given kind. */
    java.util.List<Airport> around(double atLat, double atLon, double dLat, double dLon, char least) {
        java.util.List<Airport> out = new java.util.ArrayList<>();
        for (int i = 0, n = least == 'S' ? count : firstSmall; i < n; i++) {
            if (Math.abs(lat[i] - atLat) > dLat || text[line[i]] > least) continue;
            double across = Math.abs(lon[i] - atLon);
            if (Math.min(across, 360 - across) <= dLon) out.add(get(i));
        }
        java.util.Collections.sort(out, (a, b) -> "LMNS".indexOf(a.kind) - "LMNS".indexOf(b.kind));
        return out;
    }

    interface Score { /** Lower is better; NaN when it can't be this one. */ double of(Airport a, double km); }

    /** The best airport within reach, or null. */
    Airport best(double atLat, double atLon, double reachKm, boolean small, Score score) {
        double dLat = reachKm / 110, dLon = dLat / Math.max(0.1, Math.cos(Math.toRadians(atLat)));
        Airport best = null;
        double least = Double.MAX_VALUE;
        for (int i = 0, n = small ? count : firstSmall; i < n; i++) {
            if (Math.abs(lat[i] - atLat) > dLat) continue;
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
