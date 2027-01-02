package com.flightframe;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Reads the plans of Crew Center, OnShore, Schiffsradar24, Cruise Port Live and the Caribbean Shore Excursion Planner with the app's own code, for the livery file. tools/look/plans.sh runs it. */
public final class ReadPlans {
    private static final int DAYS = 70;

    public static void main(String[] a) throws Exception {  // assets, the file to write, a folder to keep pages in
        java.lang.reflect.Field zones = Times.class.getDeclaredField("map");
        zones.setAccessible(true);
        zones.set(null, Times.read(ByteBuffer.wrap(Files.readAllBytes(Paths.get(a[0], "zones.bin")))));
        List<String> b = new ArrayList<>(), d = new ArrayList<>(), w = new ArrayList<>(), q = new ArrayList<>();
        for (String l : Files.readAllLines(Paths.get(a[0], "liveries.txt"))) if (l.length() > 2) (l.charAt(0) == 'B' ? b : l.charAt(0) == 'D' ? d : l.charAt(0) == 'W' ? w : l.startsWith("Q page") ? q : new ArrayList<String>()).add(l.substring(l.charAt(0) == 'Q' ? 2 : 1));
        Ship.take(b, d, w);
        Tables.take(q);
        Plans.most = 1000;
        Plans.on[Plans.CREW] = true;  // Frames don't ask it any more, it turned them away. As soon as it does that here too, it isn't asked again: no way around it.
        Plans.on[Plans.TIMETABLES] = false;  // Never read from here: that site keeps Claude out.
        Plans.ahead = DAYS;
        long now = System.currentTimeMillis(), real = 1;
        int today = (int) (now / 86400000L), read = 0, bad = 0;
        for (Plans.Page g; (g = Plans.due(Ship.all, now, real)) != null; real += 3 * 86400000L) { if (one(g, a[2], now, real)) read++; else bad++; }
        LocalDate last = LocalDate.ofEpochDay(today + DAYS);
        for (Plans.Page g : Plans.caribbean(today, today + DAYS)) { if (Plans.asked(g)) continue; if (one(g, a[2], now, real += 86400000L)) read++; else bad++; }
        if (a.length > 3 && new File(a[3]).exists()) System.out.println(list(a[3], now) + " ships from the list of CruiseTimetables.com");
        StringBuilder out = new StringBuilder("# MMSI, port, day, arrives and leaves in minutes on the port's clock. From crew-center.com, onshoreday.com, schiffsradar24.de, cruiseportlive.com, caribbeanshoreexcursion.com, and timetables.txt, " + LocalDate.now() + ". See ship_plans.py.\n");
        int n = 0, ships = 0;
        for (Ship s : Ship.all) {
            if (s.guest()) continue;
            int had = n;
            for (Plans.Stop t : Plans.stops(s)) if (t.day >= today - 14) { out.append(s.ids[0]).append(' ').append(t.port).append(' ').append(LocalDate.ofEpochDay(t.day)).append(' ').append(t.comes).append(' ').append(t.goes).append('\n'); n++; }
            if (n > had) ships++;
        }
        Path to = Paths.get(a[1]);
        long before = Files.exists(to) ? Files.lines(to).count() - 1 : 0;
        System.out.println(read + " pages read, " + bad + " not; " + ships + " ships with " + n + " calls until " + last + ", " + before + " before");
        if (n * 2L < before || n == 0 || bad * 4 > read) { System.out.println("TOO FEW, the old file stays. Look at the pages."); System.exit(1); }
        Files.write(to, out.toString().getBytes("UTF-8"));
    }

    /** What tools/look/get-cruise-schedules.ps1 wrote, which Zack runs: PAGE ship jan2027 200 5, then TRIP ship "Jan 2, 2027" "Nassau, Bahamas (Jan 3 10am-6pm); ...". */
    private static int list(String file, long now) throws Exception {
        java.util.Map<String, StringBuilder> pages = new java.util.LinkedHashMap<>();
        StringBuilder to = null;
        for (String l : Files.readAllLines(Paths.get(file))) {
            String[] f = l.split("\t");
            if (f[0].equals("PAGE")) to = f[3].equals("200") ? pages.computeIfAbsent(f[1] + " " + f[2], x -> new StringBuilder()) : null;
            if (f[0].equals("TRIP") && to != null) to.append("From <b>Day, ").append(f[2]).append("</b> Cruise Itinerary</b>: ").append(f[3]).append("</div>");
        }
        java.util.Set<String> ships = new java.util.HashSet<>();
        Plans.on[Plans.TIMETABLES] = true;
        for (java.util.Map.Entry<String, StringBuilder> e : pages.entrySet()) {
            String[] k = e.getKey().split(" ");
            int month = Integer.parseInt(k[1].substring(3)) * 12 + "janfebmaraprmayjunjulaugsepoctnovdec".indexOf(k[1].substring(0, 3)) / 3;
            Plans.Page g = new Plans.Page(Plans.TIMETABLES, k[0].toUpperCase(java.util.Locale.US), month, "");
            List<Plans.Stop> l = Plans.read(g, "<i id=\"idContent\">" + e.getValue() + "</html>");
            if (l == null) { System.out.println("can't be read: " + e.getKey()); continue; }
            Plans.took(g, l, false, now, 1);
            if (!l.isEmpty()) ships.add(k[0]);
        }
        return ships.size();
    }

    private static boolean one(Plans.Page g, String keep, long now, long real) throws Exception {
        File f = new File(keep, g.key().replace(' ', '-') + ".html");
        String page = null;
        if (f.exists()) page = new String(Files.readAllBytes(f.toPath()), "UTF-8");
        else try {
            Thread.sleep(2000);
            HttpURLConnection c = (HttpURLConnection) new URL(g.url).openConnection();
            c.setRequestProperty("User-Agent", "FlightFrame/1.0");
            c.setConnectTimeout(20000);
            c.setReadTimeout(40000);
            c.setInstanceFollowRedirects(g.source != Plans.CREW);
            int code = c.getResponseCode();
            if (code == 307 || code == 401 || code == 403 || code == 429 || code == 451 || code == 503) { System.out.println(Plans.NAMES[g.source] + " REFUSES with " + code + " and isn't asked again: " + g.url); Plans.took(g, null, false, now, real); Plans.refused(g.source, now); return false; }
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] some = new byte[16384];
                for (int n; (n = in.read(some)) > 0; ) b.write(some, 0, n);
                Files.write(f.toPath(), b.toByteArray());
                page = b.toString("UTF-8");
            }
        } catch (java.io.IOException e) { System.out.println(g.url + ": " + e); }
        List<Plans.Stop> l = page == null ? null : Plans.read(g, page);
        if (l == null && page != null) System.out.println(g.url + ": can't be read");
        Plans.took(g, l, false, now, real);
        return l != null;
    }
}
