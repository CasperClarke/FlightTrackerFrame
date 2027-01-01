package com.flightframe;

import android.util.JsonReader;
import android.util.JsonToken;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

/** Reads the launch list's answers piece by piece: one launch is 45 KB, of which a few hundred bytes matter. */
final class LaunchReader {
    interface Field { void read(String name) throws IOException; }

    private final JsonReader in;
    private LaunchReader(byte[] json) throws IOException { in = new JsonReader(new InputStreamReader(new ByteArrayInputStream(json), "UTF-8")); }

    static List<Launch> all(byte[] json) throws IOException {
        final List<Launch> out = new ArrayList<>();
        final LaunchReader r = new LaunchReader(json);
        try { r.object(n -> { if (n.equals("results")) r.list(() -> out.add(r.launch())); else r.in.skipValue(); }); } catch (IllegalStateException | NumberFormatException e) { throw new IOException(e); }
        return out;
    }

    static Launch one(byte[] json) throws IOException {
        try { return new LaunchReader(json).launch(); } catch (IllegalStateException | NumberFormatException e) { throw new IOException(e); }
    }

    /** Crews' landings among the coming events. */
    static List<Homecoming> landings(byte[] json) throws IOException {
        final List<Homecoming> out = new ArrayList<>();
        final LaunchReader r = new LaunchReader(json);
        try {
            r.object(n -> {
                if (!n.equals("results")) { r.in.skipValue(); return; }
                r.list(() -> {
                    final Homecoming h = new Homecoming();
                    final int[] kind = {0};
                    r.object(f -> {
                        if (f.equals("id")) h.id = r.text();
                        else if (f.equals("name")) h.title = r.text();
                        else if (f.equals("date")) h.lands = when(r.text());
                        else if (f.equals("location")) h.place = r.text();
                        else if (f.equals("date_precision")) r.object(p -> { if (p.equals("id")) h.exact = r.number() <= 1; else r.in.skipValue(); });
                        else if (f.equals("type")) r.object(p -> { if (p.equals("id")) kind[0] = (int) r.number(); else r.in.skipValue(); });
                        else r.in.skipValue();
                    });
                    if (kind[0] == 9 && h.settle()) out.add(h);
                });
            });
        } catch (IllegalStateException | NumberFormatException e) { throw new IOException(e); }
        return out;
    }

    private void object(Field f) throws IOException {
        if (in.peek() != JsonToken.BEGIN_OBJECT) { in.skipValue(); return; }
        in.beginObject();
        while (in.hasNext()) f.read(in.nextName());
        in.endObject();
    }

    private interface Item { void read() throws IOException; }

    private void list(Item i) throws IOException {
        if (in.peek() != JsonToken.BEGIN_ARRAY) { in.skipValue(); return; }
        in.beginArray();
        while (in.hasNext()) i.read();
        in.endArray();
    }

    private String text() throws IOException {
        JsonToken t = in.peek();
        if (t == JsonToken.STRING || t == JsonToken.NUMBER) return in.nextString();
        in.skipValue();
        return "";
    }

    private double number() throws IOException { String s = text(); return s.isEmpty() ? Double.NaN : Double.parseDouble(s); }

    private Launch launch() throws IOException {
        final Launch l = new Launch();
        object(n -> {
            switch (n) {
                case "id": l.id = text(); break;
                case "net": l.net = when(text()); break;
                case "window_end": l.windowEnd = when(text()); break;
                case "failreason": l.reason = text(); break;
                case "status": object(f -> { if (f.equals("id")) l.status = (int) number(); else in.skipValue(); }); break;
                case "net_precision": object(f -> { if (f.equals("id")) { double p = number(); l.known = p >= 0 ? (int) p : 99; l.exact = p <= 1; } else in.skipValue(); }); break;
                case "launch_service_provider": object(f -> { if (f.equals("name")) l.maker = text(); else in.skipValue(); }); break;
                case "mission": object(f -> {
                    if (f.equals("name")) l.mission = text();
                    else if (f.equals("orbit")) object(o -> { if (o.equals("abbrev")) l.orbit = text(); else in.skipValue(); });
                    else in.skipValue();
                }); break;
                case "pad": object(f -> {
                    if (f.equals("name")) l.pad = text();
                    else if (f.equals("latitude")) l.lat = number();
                    else if (f.equals("longitude")) l.lon = number();
                    else if (f.equals("country")) object(o -> { if (o.equals("alpha_2_code")) l.american = text().equals("US"); else in.skipValue(); });
                    else if (f.equals("location")) object(o -> { if (o.equals("id")) l.site = (int) number(); else in.skipValue(); });
                    else in.skipValue();
                }); break;
                case "rocket": object(f -> {
                    if (f.equals("configuration")) object(o -> { if (o.equals("full_name")) l.rocket = text(); else in.skipValue(); });
                    else if (f.equals("launcher_stage")) list(() -> stage(l));
                    else if (f.equals("spacecraft_stage")) { if (in.peek() == JsonToken.BEGIN_ARRAY) list(() -> { l.ship = true; in.skipValue(); }); else { l.ship |= in.peek() != JsonToken.NULL; in.skipValue(); } }
                    else in.skipValue();
                }); break;
                case "timeline": list(() -> step(l)); break;
                default: in.skipValue();
            }
        });
        // A Cygnus flies inside a fairing.
        l.ship &= !l.mission.contains("Cygnus") && !l.mission.contains("Progress");
        if (l.net == 0 || Double.isNaN(l.lat) || Double.isNaN(l.lon) || l.rocket.isEmpty()) return null;
        l.settle();
        return l;
    }

    private void step(Launch l) throws IOException {
        final String[] got = {"", ""};
        object(f -> {
            if (f.equals("relative_time")) got[1] = text();
            else if (f.equals("type")) object(o -> { if (o.equals("abbrev")) got[0] = text(); else in.skipValue(); });
            else in.skipValue();
        });
        int t = seconds(got[1]);
        if (!got[0].isEmpty() && t > 0 && !l.times.containsKey(got[0])) l.times.put(got[0], t);
    }

    private void stage(Launch l) throws IOException {
        final Launch.Return r = new Launch.Return();
        final boolean[] some = {false};
        object(f -> {
            if (f.equals("type")) r.side = !text().equals("Core");
            else if (f.equals("landing")) object(o -> {
                some[0] = true;
                if (o.equals("attempt")) { if (in.peek() == JsonToken.BOOLEAN) r.tried = in.nextBoolean(); else in.skipValue(); }
                else if (o.equals("success")) { if (in.peek() == JsonToken.BOOLEAN) r.landed = in.nextBoolean(); else in.skipValue(); }
                else if (o.equals("downrange_distance")) r.out = number();
                else if (o.equals("type")) object(p -> { if (p.equals("abbrev")) { String s = text(); r.kind = s.equals("ASDS") ? Launch.SHIP : s.equals("RTLS") || s.equals("VL") ? Launch.PAD : Launch.SEA; } else in.skipValue(); });
                else if (o.equals("landing_location")) object(p -> {
                    if (p.equals("name")) r.place = text();
                    else if (p.equals("latitude")) r.lat = number();
                    else if (p.equals("longitude")) r.lon = number();
                    else in.skipValue();
                });
                else in.skipValue();
            });
            else in.skipValue();
        });
        if (Double.isNaN(r.lat) || Double.isNaN(r.lon)) r.lat = r.lon = Double.NaN;
        // One that is thrown away isn't a landing.
        if (some[0] && r.tried && r.kind != 0) l.returns.add(r);
    }

    private static final java.util.regex.Pattern SPAN = java.util.regex.Pattern.compile("P(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)(?:\\.\\d+)?S)?)?");

    /** "PT2M26S" is 146. What comes before liftoff counts as 0. */
    static int seconds(String s) {
        java.util.regex.Matcher m = SPAN.matcher(s);
        if (!m.matches()) return 0;
        int[] each = {86400, 3600, 60, 1};
        int t = 0;
        for (int i = 0; i < 4; i++) if (m.group(i + 1) != null) t += each[i] * Integer.parseInt(m.group(i + 1));
        return t;
    }

    static long when(String s) {
        if (s.length() < 19) return 0;
        // By hand: a SimpleDateFormat for each of hundreds of ships held up the map.
        if (s.charAt(4) != '-' || s.charAt(7) != '-' || s.charAt(10) != 'T' || s.charAt(13) != ':' || s.charAt(16) != ':') return 0;
        int y = part(s, 0, 4), m = part(s, 5, 7), d = part(s, 8, 10), h = part(s, 11, 13), min = part(s, 14, 16), sec = part(s, 17, 19);
        if (y < 0 || m < 1 || m > 12 || d < 1 || h < 0 || min < 0 || sec < 0) return 0;
        if (m < 3) { y--; m += 12; }  // So the day that some years have more comes last.
        long days = 365L * y + y / 4 - y / 100 + y / 400 + (153 * (m - 3) + 2) / 5 + d - 1 - 719468;
        return ((days * 24 + h) * 60 + min) * 60000 + sec * 1000L;
    }

    /** The number there, or -1. */
    private static int part(String s, int from, int to) {
        int n = 0;
        for (int i = from; i < to; i++) { char c = s.charAt(i); if (c < '0' || c > '9') return -1; n = n * 10 + c - '0'; }
        return n;
    }
}
