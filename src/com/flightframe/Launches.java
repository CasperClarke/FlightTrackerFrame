package com.flightframe;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executor;

/**
 * Coming launches and crew landings, from The Space Devs' Launch Library, and the orbits of space stations, from CelesTrak.
 * Both are free and need no key. The launch list allows 15 questions an hour for each internet connection, shared by all
 * frames in a house: a frame asks for the list four times a day, and about ten times around one American launch.
 * CelesTrak wants to be asked only when there is something new, and not again after a refusal. Main thread only.
 */
final class Launches {
    private static final String LIST = "https://ll.thespacedevs.com/2.3.0/", ORBITS = "https://celestrak.org/NORAD/elements/gp.php?FORMAT=csv&";
    private static final long MINUTE = 60000, HOUR = 60 * MINUTE, DAY = 24 * HOUR, KEEP = 14 * DAY;
    static final long NO_TIME = 1735689600000L;  // Before 2025: the frame has forgotten the time.
    // When to ask about a launch, in seconds from its planned time. After liftoff only until that is known.
    private static final int[] ASK = {-3600, -900, -330, -60, 25, 60, 110, 180, 270, 390, 540, 720, 900}, ABROAD = {-330, 90, 420};

    interface Source { byte[] get(String url) throws IOException; }

    private final Prefs prefs;
    private final Executor worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final java.util.Random random = new java.util.Random();
    Source source = Net::get;
    File folder;               // Where the orbits are kept.

    List<Launch> list = Collections.emptyList();
    List<Homecoming> landings = Collections.emptyList();
    List<Orbit> orbits = Collections.emptyList();
    Launch practice;
    Homecoming practiceLanding;
    int version;
    private boolean asking, read;
    private long listAt, landingsAt, orbitsAt, restUntil, rest;  // Running time; when each is due next.
    private long checkedAt, checkRest;
    private String checked = "";

    Launches(Prefs prefs, Executor worker) { this.prefs = prefs; this.worker = worker; }

    /** Called about once a second. */
    void tick(long now) {
        if (now < NO_TIME || asking || !prefs.hasHome) return;
        long real = SystemClock.elapsedRealtime();
        if (prefs.orbits && !read) { read = true; asking = true; worker.execute(this::open); return; }
        if (prefs.orbits && real >= orbitsAt) { orbitsAt = real + DAY + random.nextInt((int) (2 * HOUR)); fetchOrbits(); return; }
        if (!prefs.launches || real < restUntil) return;
        Launch near = due(now);
        if (near != null) { check(near); return; }
        if (real >= listAt) { listAt = real + 6 * HOUR + random.nextInt((int) HOUR); fetchList(); return; }
        if (real >= landingsAt) { landingsAt = real + (soon(now) ? 25 * MINUTE : 12 * HOUR + random.nextInt((int) HOUR)); fetchLandings(); }
    }

    private boolean soon(long now) { for (Homecoming h : landings) if (h.exact && h.american && h.left(now) > 0 && h.left(now) < 4 * 3600) return true; return false; }

    /** The launch that should be looked at again now, or null. */
    Launch due(long now) {
        for (Launch l : list) {
            if (!l.exact || l.orbit.equals("Sub")) continue;
            int[] ask = l.american ? ASK : ABROAD;
            double t = l.since(now);
            if (t < ask[0] || t > 1500) continue;
            int step = 0;
            if (l.up()) { if (t < l.done() - 15 || l.status != Launch.FLYING && landed(l)) continue; step = 100; }  // Once more, to hear how it went.
            else if (l.status == Launch.FAILURE) continue;
            else for (int a : ask) if (t >= a) step++;
            String key = l.id + " " + l.net + " " + step;
            // A frame that missed several moments asks once.
            if (step > 0 && !key.equals(checked) && SystemClock.elapsedRealtime() >= checkRest) { checked = key; return l; }
        }
        return null;
    }

    private static boolean landed(Launch l) { for (Launch.Return r : l.returns) if (r.landed == null) return false; return true; }

    private interface Work { Runnable run() throws IOException; }

    private void ask(final String what, final boolean orbit, final Work w) {
        asking = true;
        worker.execute(() -> {
            Runnable then = null;
            int code = 0;
            try { then = w.run(); } catch (Net.HttpError e) { code = e.code; Log.i("FlightFrame", what + ": " + e); } catch (IOException | RuntimeException e) { code = -1; Log.i("FlightFrame", what + ": " + e); } catch (OutOfMemoryError e) { code = -1; Log.w("FlightFrame", what + ": out of memory"); }
            final Runnable done = then;
            final int wrong = code;
            main.post(() -> {
                asking = false;
                if (done != null) { done.run(); version++; if (!orbit) rest = 0; return; }
                if (orbit && wrong < 0) orbitsAt = SystemClock.elapsedRealtime() + 3 * HOUR + random.nextInt((int) (2 * HOUR));  // No connection.
                if (orbit || wrong == 0) return;  // Refused: CelesTrak is asked again tomorrow.
                long real = SystemClock.elapsedRealtime();
                // Around a launch it tries again soon: another frame may have used up the questions, which come back one by one.
                boolean near = nearLaunch(System.currentTimeMillis());
                rest = near ? 90000 + random.nextInt(60000) : Math.min(2 * HOUR, Math.max(10 * MINUTE, rest * 2));
                restUntil = real + rest;
                if (what.equals("launches")) listAt = 0; else if (what.equals("landings")) landingsAt = 0; else checked = "";
            });
        });
    }

    private boolean nearLaunch(long now) { for (Launch l : list) if (l.american && l.exact && Math.abs(l.since(now)) < 1500) return true; return false; }

    private void fetchList() {
        ask("launches", false, () -> {
            final List<Launch> found = LaunchReader.all(source.get(LIST + "launches/upcoming/?mode=detailed&hide_recent_previous=true&limit=8"));
            found.removeAll(Collections.singletonList(null));
            return () -> take(found);
        });
    }

    /** Those under way stay, though the list drops them once they have left. */
    void take(List<Launch> found) {
        long now = System.currentTimeMillis();
        List<Launch> all = new ArrayList<>(found);
        for (Launch old : list) {
            boolean there = false;
            for (Launch l : found) there |= l.id.equals(old.id);
            if (!there && old.since(now) > 0 && old.since(now) < 1800) all.add(old);
        }
        list = all;
    }

    private void check(final Launch old) {
        ask("launch", false, () -> {
            final Launch l = LaunchReader.one(source.get(LIST + "launches/" + old.id + "/?mode=detailed"));
            return () -> { if (l == null || !l.id.equals(old.id)) return; List<Launch> all = new ArrayList<>(list); for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(l.id)) all.set(i, l); list = all; };
        });
    }

    private void fetchLandings() {
        ask("landings", false, () -> {
            final List<Homecoming> found = LaunchReader.landings(source.get(LIST + "events/upcoming/?mode=list&limit=20&type__ids=9"));
            return () -> { landings = found; arrive(); if (soon(System.currentTimeMillis())) landingsAt = Math.min(landingsAt, SystemClock.elapsedRealtime() + 25 * MINUTE); };
        });
    }

    private void arrive() {
        for (Homecoming h : landings) { Orbit s = orbit(h.ship.equals("Shenzhou") ? 48274 : 25544); if (s != null && !h.ship.equals("Orion")) h.arrive(s); }
    }

    Orbit orbit(int number) { for (Orbit o : orbits) if (o.number == number) return o; return null; }

    // ------------------------------------------------------------ orbits

    private void fetchOrbits() {
        ask("orbits", true, () -> {
            String all = new String(source.get(ORBITS + "GROUP=stations"), "UTF-8");
            if (read(all).isEmpty()) throw new IOException("no orbits");
            SystemClock.sleep(2000);
            try { all += "\n" + new String(source.get(ORBITS + "CATNR=20580"), "UTF-8"); } catch (IOException e) { Log.i("FlightFrame", "Hubble: " + e); }
            final List<Orbit> found = read(all);
            if (folder != null) try (java.io.FileOutputStream out = new java.io.FileOutputStream(new File(folder, "orbits.csv"))) { out.write(all.getBytes("UTF-8")); }
            return () -> { for (Orbit o : orbits) if (o.number == 20580 && !has(found, 20580)) found.add(o); orbits = found; arrive(); };
        });
    }

    private static boolean has(List<Orbit> l, int number) { for (Orbit o : l) if (o.number == number) return true; return false; }

    /** Those of last time, so that a restart doesn't ask again. */
    private void open() {
        List<Orbit> found = new ArrayList<>();
        long age = DAY;
        File f = folder == null ? null : new File(folder, "orbits.csv");
        if (f != null && f.exists() && f.length() < 200000) try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int n = 0;
            for (int k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k;
            found = read(new String(b, 0, n, "UTF-8"));
            age = System.currentTimeMillis() - f.lastModified();
        } catch (IOException e) { Log.i("FlightFrame", "orbits: " + e); }
        final List<Orbit> old = found;
        final long wait = old.isEmpty() || age < 0 ? 0 : Math.max(0, DAY - age);
        main.post(() -> { asking = false; orbits = old; arrive(); orbitsAt = SystemClock.elapsedRealtime() + wait; version++; });
    }

    static List<Orbit> read(String csv) {
        List<Orbit> out = new ArrayList<>();
        java.util.Map<String, Integer> at = new java.util.HashMap<>();
        for (String l : csv.split("\r?\n")) {
            String[] f = l.split(",", -1);
            if (l.startsWith("OBJECT_NAME")) { at.clear(); for (int i = 0; i < f.length; i++) at.put(f[i], i); continue; }
            if (at.isEmpty() || f.length < at.size()) continue;
            try {
                String e = f[at.get("EPOCH")];
                long epoch = LaunchReader.when(e) + (e.length() > 20 ? Math.round(Double.parseDouble("0" + e.substring(19)) * 1000) : 0);
                double motion = Double.parseDouble(f[at.get("MEAN_MOTION")]);
                if (motion < 10) continue;  // Only low orbits.
                out.add(new Orbit(f[at.get("OBJECT_NAME")], Integer.parseInt(f[at.get("NORAD_CAT_ID")]), epoch, motion, Double.parseDouble(f[at.get("ECCENTRICITY")]), Double.parseDouble(f[at.get("INCLINATION")]),
                        Double.parseDouble(f[at.get("RA_OF_ASC_NODE")]), Double.parseDouble(f[at.get("ARG_OF_PERICENTER")]), Double.parseDouble(f[at.get("MEAN_ANOMALY")]), Double.parseDouble(f[at.get("BSTAR")])));
            } catch (RuntimeException e) { Log.i("FlightFrame", "orbit: " + e); }
        }
        return out;
    }

    /** Too long ago to go by. */
    static boolean old(Orbit o, long now) { return Math.abs(now - o.epoch) > KEEP; }

    /** "SOYUZ-MS 29" is Soyuz MS-29. */
    static String called(String name) {
        String s = name.replaceFirst(" \\(.*", "").replaceFirst("^(SOYUZ|PROGRESS)-MS ", "$1 MS-");
        StringBuilder b = new StringBuilder();
        for (String w : s.split(" ")) {
            if (b.length() > 0) b.append(' ');
            int cut = w.indexOf('-');
            String head = cut < 0 ? w : w.substring(0, cut);
            b.append(w.matches("(MS|NG|CRS|ISS|HTV)\\b.*") ? w : head.isEmpty() ? w : head.charAt(0) + head.substring(1).toLowerCase(Locale.US) + (cut < 0 ? "" : w.substring(cut)));
        }
        return b.toString();
    }
}
