package com.flightframe;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/**
 * Tries out what the card tells of an emergency. With a folder of recorded paths, such as adsb.fi's files packed with gzip,
 * it also tells what the card would have said minute by minute.
 */
public class TroubleChecks {
    private static int failed;
    private static Airports airports;

    private static void is(String what, Object got, Object want) {
        boolean ok = String.valueOf(want).equals(String.valueOf(got));
        if (!ok) failed++;
        System.out.println((ok ? "ok    " : "WRONG ") + what + (ok ? "" : ": " + got + ", not " + want));
    }

    /** A flight in the making: legs of so many minutes, one point every 10 seconds. */
    private static final class Fly {
        final List<Track.Fix> path = new ArrayList<>();
        double t = 1.79e9, lat, lon, alt, course;
        Fly(double lat, double lon, double alt, double course) { this.lat = lat; this.lon = lon; this.alt = alt; this.course = course; }
        Fly leg(double minutes, double fpm, double turn) {
            for (int i = 0; i < minutes * 6; i++) {
                t += 10; course += turn / 6; alt = Math.max(1, alt + fpm / 6);
                double km = 1.2, r = Math.toRadians(course);
                lat += km / 111.2 * Math.cos(r); lon += km / 111.2 * Math.sin(r) / Math.cos(Math.toRadians(lat));
                path.add(new Track.Fix(t, lat, lon, (float) alt));
            }
            return this;
        }
        Route from(String code) { Route r = new Route(); r.from = airports.find(code); return r; }
    }

    private static byte[] all(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] part = new byte[65536];
        for (int n; (n = in.read(part)) > 0; ) out.write(part, 0, n);
        return out.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        airports = new Airports(new FileInputStream("assets/airports.txt"));
        is("general", Trouble.reported("7700", "general"), "Emergency, reason not known");
        is("no status", Trouble.reported("7700", ""), "Emergency, reason not known");
        is("a status nobody knows", Trouble.reported("7700", "reserved"), "Emergency, reason not known");
        is("medical", Trouble.reported("7700", "lifeguard"), "Medical emergency reported");
        is("fuel", Trouble.reported("7700", "minfuel"), "Emergency, low fuel reported");
        is("radio", Trouble.reported("7600", "nordo"), "Radio failure reported");
        is("hijacking", Trouble.reported("7500", "general"), "Hijacking code reported");
        is("nobody saw it begin", Trouble.lasted(0, 1000), "");
        is("just begun", Trouble.lasted(1000, 1030), "just now");
        is("minutes", Trouble.lasted(1000, 1000 + 58 * 60), "58 min");
        is("hours", Trouble.lasted(1000, 1000 + 125 * 60), "2h 5m");

        Fly f = new Fly(40, -90, 35000, 90).leg(20, 0, 0);
        double at = f.t;
        is("too short", Trouble.seen(f.path.subList(0, 2), null, 0), "");
        is("nobody saw it begin, no path to tell", Trouble.seen(f.path, null, 0), "");
        is("as before", Trouble.seen(f.leg(4, 0, 0).path, null, at), "keeping its course and altitude");
        is("ordinary way down", Trouble.seen(f.leg(3, -2200, 0).path, null, at), "");
        is("down fast", Trouble.seen(f.leg(2, -5200, 0).path, null, at), "descending fast, 5,200 ft a minute");
        f = new Fly(40, -90, 35000, 90).leg(20, 0, 0); at = f.t;
        is("another way", Trouble.seen(f.leg(1, -1500, 90).leg(3, -1500, 0).path, null, at), "changed course, now heading south");
        is("without the time nothing is said of that", Trouble.seen(f.path, null, 0), "");
        f = new Fly(39.86, -104.67, 8000, 90).leg(12, 2000, 0); at = f.t;
        is("back", Trouble.seen(f.leg(2, 0, 90).leg(5, 0, 0).path, f.from("KDEN"), at), "turned back toward Denver");
        is("round and round", Trouble.seen(f.leg(8, 0, 90).path, f.from("KDEN"), at), "circling");
        f = new Fly(40, -90, 9000, 90).leg(20, 0, 0); at = f.t;
        is("turns lower down are ordinary", Trouble.seen(f.leg(1, 0, 90).leg(4, 0, 0).path, null, at), "");
        Route r = new Route();
        r.from = r.to = airports.find("KDEN"); r.kind = Route.LANDING;
        is("back to land", Trouble.seen(f.path, r, at), "coming back to Denver");
        r.from = null;
        is("in to land", Trouble.seen(f.path, r, at), "coming in to land at Denver");
        f.path.add(new Track.Fix(at + 1800, f.lat, f.lon, 0)); r.kind = Route.LANDED;
        is("down", Trouble.seen(f.path, r, at), "landed at Denver after 30 min");
        is("down, since nobody knows when", Trouble.seen(f.path, r, 0), "landed at Denver");
        is("down somewhere", Trouble.seen(f.path, null, at), "landed after 30 min");

        Track k = new Track("a1b2c3");
        Plane p = new Plane();
        p.lat = 40; p.lon = -89.5; p.altFt = 9000;
        p.squawk = "1200"; k.append(p, 1000);
        p.squawk = "7700"; k.append(p, 1120);
        is("when the code began", k.alarmAt, 1120.0);
        p.squawk = ""; k.append(p, 1130);
        p.squawk = "7700"; k.append(p, 1140);
        is("not said, so still on", k.alarmAt, 1120.0);
        p.squawk = "1200"; k.append(p, 1150);
        is("over", k.alarmAt, 0.0);
        p.squawk = "7600"; k.append(p, 1160);
        is("another", k.alarmAt, 1160.0);
        k = new Track("a1b2c3");
        p.squawk = "7700"; k.append(p, 1000); k.append(p, 1010);
        is("already on when first heard", k.alarmAt, 0.0);

        if (args.length > 0) for (File file : new File(args[0]).listFiles()) if (file.getName().endsWith(".gz")) recorded(file);
        System.out.println(failed == 0 ? "All right." : failed + " wrong.");
        if (failed > 0) System.exit(1);
    }

    private static void recorded(File file) throws Exception {
        org.json.JSONObject o = new org.json.JSONObject(new String(all(new GZIPInputStream(new FileInputStream(file))), "UTF-8"));
        org.json.JSONArray rows = o.getJSONArray("trace");
        System.out.println(file.getName() + " " + o.optString("r"));
        String said = "";
        Track k = new Track("a1b2c3");
        k.airports = airports;
        Plane p = new Plane();
        for (int i = 0; i < rows.length(); i++) {
            org.json.JSONArray row = rows.getJSONArray(i);
            org.json.JSONObject a = row.optJSONObject(8);
            p.squawk = a == null ? "" : a.optString("squawk");
            p.lat = row.getDouble(1); p.lon = row.getDouble(2);
            p.ground = "ground".equals(row.opt(3));
            p.altFt = p.ground ? 0 : (float) row.optDouble(3); p.trackDeg = (float) row.optDouble(5); p.climbFpm = (float) row.optDouble(7); p.speedKt = (float) row.optDouble(4);
            if ((row.optInt(6) & 2) != 0) k.fixes.clear();  // As Track does with a file: another flight.
            double t = o.getDouble("timestamp") + row.getDouble(0);
            k.append(p, t);
            if (k.alarmAt == 0) continue;
            Route r = Route.work(k.fixes, "UAL1", null, null, airports, p.ground, p.altFt, p.climbFpm, p.trackDeg, p.speedKt, p.lat, p.lon, t);
            String now = Trouble.seen(k.fixes, r, k.alarmAt), same = now.replaceAll("[0-9,]+", "");
            if (!same.equals(said)) System.out.printf("  %5.1f min %6.0f ft  %s%n", (t - k.alarmAt) / 60, p.altFt, now.isEmpty() ? "-" : now);
            said = same;
        }
    }
}
