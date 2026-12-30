package com.flightframe;

import android.util.Log;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONException;
import org.json.JSONObject;

/** Looks up a flight number or a tail number that somebody typed. Only when asked to, and away from the main thread. */
final class FlightSearch {
    /** What the typed text means. */
    static final class Asked {
        String tail = "";                // A tail number, or
        String code = "", digits = "";   // the two sides of a flight number: AA and 123.
        String name = "";                // Of the airline, when it is known.
        String number() { return code + digits; }
    }

    /** What was found. */
    static final class Found {
        Asked asked;
        List<String> calls = new ArrayList<>();
        Plane plane;                     // Transmitting now, or null.
        boolean sure = true;             // Whether that is this airline's flight for certain.
        boolean looked;                  // false when it couldn't be asked whether it is in the air.
        String name = "";                // The airline, or a tail's owner.
        String type = "";                // Of a tail.
        String start = "", end = "", startCity = "", endCity = "";  // Airports of its last flight, else of its listing.
        double startLon = Double.NaN;
        long left;                       // When it last took off, or 0.
        boolean several;                 // The number is used on more than one way, so at several times.
        boolean known() { return plane != null || !start.isEmpty() || left > 0 || !type.isEmpty(); }
    }

    private static final Pattern SPOKEN = Pattern.compile("([A-Z][A-Z .&'-]*?)[ #-]*([0-9]{1,4})"), CODED = Pattern.compile("([A-Z0-9]{2})[ -]*([0-9]{1,4})");

    /** null when it can be neither a flight nor an aircraft. */
    static Asked read(String typed, Livery.Book book) {
        String s = typed.trim().toUpperCase(Locale.US).replaceAll("\\s+", " "), tight = s.replace(" ", "");
        Asked a = new Asked();
        if (!tight.matches("N[1-9][0-9]{0,4}[A-Z]{0,2}|JA[0-9]{4}")) {  // Those are always American and Japanese aircraft.
            Matcher m = CODED.matcher(s);
            if (m.matches() && book.codeKnown(m.group(1))) return flight(a, m.group(1), m.group(2), book.airlineName(m.group(1)));
            m = SPOKEN.matcher(s);
            if (m.matches()) {
                String[] airline = book.airlineCalled(m.group(1).trim());
                if (airline != null) return flight(a, airline[0], m.group(2), airline[1]);
                // An airline that isn't in the book. Five characters and more are rather a tail: JA8089, HL7612.
                if (m.group(1).length() == 2 && m.group(2).length() < 4) return flight(a, m.group(1), m.group(2), "");
            }
        }
        String tail = Prefs.cleanTail(tight);
        if (tail == null || !tail.matches(".*[A-Z].*") || !tail.matches(".*[0-9-].*")) return null;
        a.tail = tail;
        return a;
    }

    private static Asked flight(Asked a, String code, String digits, String name) {
        a.code = code;
        a.digits = digits.replaceFirst("^0+(?=.)", "");
        a.name = name;
        return a;
    }

    static Found find(Asked asked, Livery livery) {
        Found f = new Found();
        f.asked = asked;
        f.name = asked.name;
        if (asked.tail.isEmpty()) flight(f, livery); else tail(f);
        return f;
    }

    private static void tail(Found f) {
        String tail = f.asked.tail;
        try {
            f.plane = first(Net.find("registration", java.util.Arrays.asList(tail)));
            f.looked = true;
        } catch (IOException | RuntimeException e) { f.looked = missing(e); }
        try {
            JSONObject o = new JSONObject(Net.text("https://api.adsbdb.com/v0/aircraft/" + URLEncoder.encode(tail, "UTF-8"))).getJSONObject("response").getJSONObject("aircraft");
            f.type = (o.optString("manufacturer") + " " + o.optString("type")).trim();
            f.name = o.isNull("registered_owner") ? "" : o.optString("registered_owner");
        } catch (IOException | JSONException | RuntimeException e) { missing(e); }
        if (f.type.isEmpty() && f.plane != null) f.type = f.plane.desc.isEmpty() ? f.plane.type : f.plane.desc;
    }

    private static void flight(Found f, Livery livery) {
        Asked a = f.asked;
        List<String> own = livery.book().callers(a.code), shared = livery.book().sharers(a.code);
        // The listing knows airlines that aren't in the book, and what they call themselves.
        try {
            JSONObject o = new JSONObject(Net.text("https://api.adsbdb.com/v0/callsign/" + a.number())).getJSONObject("response").getJSONObject("flightroute");
            String call = o.optString("callsign_icao");
            if (Route.airline(call)) f.calls.add(call);
            JSONObject airline = o.optJSONObject("airline"), from = o.getJSONObject("origin"), to = o.getJSONObject("destination");
            if (airline != null && !airline.optString("name").isEmpty()) f.name = airline.optString("name");
            f.start = from.optString("icao_code"); f.startCity = from.optString("municipality"); f.startLon = from.optDouble("longitude", Double.NaN);
            f.end = to.optString("icao_code"); f.endCity = to.optString("municipality");
        } catch (IOException | JSONException | RuntimeException e) { missing(e); }
        for (String airline : own) if (!f.calls.contains(airline + a.digits)) f.calls.add(airline + a.digits);
        int certain = f.calls.size();
        for (String airline : shared) f.calls.add(airline + a.digits);
        if (f.calls.isEmpty()) return;

        try {
            for (Plane p : all(Net.find("callsign", f.calls))) {
                int at = f.calls.indexOf(p.callsign);
                if (at < 0) continue;
                String brand = at < certain ? a.code : livery.soldAs(p.reg);
                if (brand != null && !brand.isEmpty() && !brand.equals(a.code)) continue;  // The same number at another airline.
                boolean sure = a.code.equals(brand);
                if (f.plane != null && (f.sure || !sure) && !(sure == f.sure && p.airborne() && !f.plane.airborne())) continue;
                f.plane = p;
                f.sure = sure;
            }
            f.looked = true;
        } catch (IOException | RuntimeException e) { f.looked = missing(e); }

        // Where it went last. A number flown for several airlines is only looked up when it is certain who flies it.
        List<String> ask = f.plane != null && f.sure ? java.util.Arrays.asList(f.plane.callsign) : f.calls.subList(0, Math.min(3, certain));
        for (String call : ask) {
            try {
                String json = Net.text("https://api.freeflightmap.com/v1/routes/" + call);
                JSONObject last = new JSONObject(json).optJSONObject("latest");
                if (last == null) continue;
                f.left = Landings.time(last, "started");
                f.several = History.read(json).ways.length > 1;
                String from = last.isNull("departure") ? "" : last.optString("departure"), to = last.isNull("destination") ? "" : last.optString("destination");
                if (!from.isEmpty() && !to.isEmpty() && !(from.equals(f.start) && to.equals(f.end))) {
                    f.start = from; f.end = to;
                    f.startCity = f.endCity = "";
                    f.startLon = Double.NaN;
                }
                // The one that flew comes first when looking for it later.
                f.calls.remove(call);
                f.calls.add(0, call);
                break;
            } catch (IOException | JSONException | RuntimeException e) { missing(e); }
        }
    }

    // ------------------------------------------------------------ sold under another airline's number

    /** An airline and a route, as on the ticket beside "operated by". */
    static final class Operated {
        String name = "", from = "", to = "";
        List<String> callers = new ArrayList<>();  // How its callsigns begin. None when the airline isn't known.
    }

    /** Airlines the book only has as part of a larger one, or of several, but that a ticket names. */
    private static final String[][] REGIONAL = {{"SkyWest", "SKW"}, {"Republic", "RPA"}, {"Endeavor", "EDV"}, {"Envoy", "ENY"}, {"Piedmont", "PDT"}, {"PSA", "JIA"},
        {"Mesa", "ASH"}, {"GoJet", "GJS"}, {"Air Wisconsin", "AWI"}, {"CommuteAir", "UCA"}, {"CommutAir", "UCA"}, {"Horizon", "QXE"}, {"Iberia Express", "IBS"}};

    /** "British Airways JFK LHR", or null when that isn't a name and two codes. */
    static Operated operated(String typed, Livery.Book book) {
        Matcher m = Pattern.compile("(.+?)[ -]+([A-Z]{3,4})[ -]+(?:TO[ -]+)?([A-Z]{3,4})").matcher(typed.trim().toUpperCase(Locale.US).replaceAll("\\s+", " "));
        if (!m.matches()) return null;
        String said = m.group(1).trim();
        Operated o = new Operated();
        o.from = m.group(2);
        o.to = m.group(3);
        for (String[] r : REGIONAL) if (said.equals(r[1]) || (said + " ").startsWith(r[0].toUpperCase(Locale.US) + " ")) {
            o.name = r[0];
            o.callers.add(r[1]);
            return o;
        }
        String[] airline = book.airlineCalled(said);
        if (airline == null && said.length() == 2 && book.codeKnown(said)) airline = new String[] {said, book.airlineName(said)};
        if (airline == null) return o;
        o.callers.addAll(book.callers(airline[0]));
        o.name = airline[1].isEmpty() ? said : airline[1];
        return o;
    }

    /** The clock at an airport, or null when that can't be had. The wave forecast knows it for every place, inland too. */
    static java.util.TimeZone clockAt(double lat, double lon) {
        try {
            JSONObject o = new JSONObject(Net.text(String.format(Locale.US, "%s?latitude=%.2f&longitude=%.2f&current=wave_height&forecast_days=1&timezone=auto", Ships.WAVES, lat, lon)));
            return java.util.TimeZone.getTimeZone(Zones.right(o.getString("timezone"), o.getInt("utc_offset_seconds"), System.currentTimeMillis()));
        } catch (IOException | JSONException | RuntimeException e) { missing(e); return null; }
    }

    private static final int AT_ONCE = 100, REQUESTS = 4;  // Callsigns in one request: both services took 200. The longest list, Air France's from Nice to Orly, has 320.

    /**
     * The callsigns this airline is listed with from one airport to the other. No free source says who flies AA6780, but
     * the list has nearly every number that is really flown, those with letters too. null when there is no list, or a
     * damaged one, which is then fetched again next time. list: see Feed.routeList.
     */
    static List<String> listed(java.io.File list, List<String> callers, String from, String to) {
        if (!list.exists()) return null;
        java.util.Map<String, String[]> all;
        try (java.io.InputStream in = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(list), 65536)) {
            all = Routes.naming(in, java.util.Arrays.asList(from)).get(0);
        } catch (IOException | RuntimeException e) {
            Log.w("FlightFrame", "route list: " + e);
            list.delete();
            return null;
        }
        List<String> calls = new ArrayList<>();
        for (java.util.Map.Entry<String, String[]> e : all.entrySet()) {
            String call = e.getKey();
            if (call.length() < 4 || !callers.contains(call.substring(0, 3))) continue;
            List<String> stops = java.util.Arrays.asList(e.getValue());
            if (stops.indexOf(from) < stops.lastIndexOf(to)) calls.add(call);
        }
        return calls;
    }

    /** Who is asked which of these are flying. */
    interface Service {
        byte[] ask(List<String> calls) throws IOException;
        /** false once nobody waits for the answer any more. */
        boolean wanted();
    }

    static final class Flying {
        final List<Plane> planes = new ArrayList<>();
        boolean missed;  // Some couldn't be asked about.
    }

    /** Those in the air. */
    static Flying flying(List<String> calls, Service service) {
        Flying f = new Flying();
        f.missed = calls.size() > AT_ONCE * REQUESTS;
        for (int i = 0; i < Math.min(calls.size(), AT_ONCE * REQUESTS) && service.wanted(); i += AT_ONCE) {
            List<String> some = calls.subList(i, Math.min(calls.size(), i + AT_ONCE));
            try {
                for (Plane p : all(service.ask(some))) if (some.contains(p.callsign) && p.airborne()) f.planes.add(p);
            } catch (IOException | RuntimeException e) { missing(e); f.missed = true; }
        }
        return f;
    }

    /** Says so in the log. True when the answer was that there is none. */
    private static boolean missing(Exception e) {
        if (e instanceof Net.HttpError && ((Net.HttpError) e).code == 404) return true;
        Log.i("FlightFrame", "search: " + e);
        return false;
    }

    private static Plane first(byte[] json) throws IOException {
        List<Plane> all = all(json);
        return all.isEmpty() ? null : all.get(0);
    }

    private static List<Plane> all(byte[] json) throws IOException { return Feed.parse(json, null, 0); }
}
