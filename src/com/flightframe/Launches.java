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
    private static final int[] ASK = {-330, 30, 120, 300, 600}, ABROAD = {-330, 120, 420};
    private static final int AGAIN = 240, MOST = 7;  // The list allows 15 questions an hour for the whole house. One frame asks at most 7, and 3 around a launch that goes as planned.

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
    long listed;               // Clock milliseconds: when the list came, 0 for never.
    private boolean asking, read, opened;
    private long orbitRest;
    private final double shift = random.nextInt(15);  // Not all frames in a house ask in the same second.
    private long tickedAt;     // Clock milliseconds.
    private long unsettled;    // Until when the list is asked every hour, because a launch didn't leave as planned and may get a new time.
    private long listAt, landingsAt, orbitsAt, restUntil, rest;  // Running time; when each is due next.
    private final java.util.Map<String, String> checked = new java.util.HashMap<>();  // What was last asked about each launch.
    private final java.util.ArrayDeque<Long> asked = new java.util.ArrayDeque<>();    // When the list was asked in the last hour, in running time.
    boolean refused;           // The last question about launches had no answer.

    Launches(Prefs prefs, Executor worker) { this.prefs = prefs; this.worker = worker; }

    /** Called about once a second. */
    void tick(long now) {
        tickedAt = now;
        if (now < NO_TIME || asking || !prefs.hasHome) return;
        long real = SystemClock.elapsedRealtime();
        if (prefs.orbits && !read) { read = true; asking = true; worker.execute(this::open); return; }
        if (prefs.orbits && real >= orbitsAt) { orbitsAt = real + DAY + random.nextInt((int) (2 * HOUR)); fetchOrbits(); return; }
        if (prefs.launches && !opened) { opened = true; asking = true; worker.execute(this::openList); return; }
        if (!prefs.launches || real < restUntil) return;
        while (!asked.isEmpty() && real - asked.peek() > HOUR) asked.remove();
        if (asked.size() >= MOST) return;
        Launch near = due(now);
        if (near != null) { check(near); return; }
        // The questions of this hour are for the launch, and the other frames in the house need some too.
        for (Launch l : list) if (l.american && l.exact && l.status != Launch.FAILURE && l.since(now) > -4000 && l.since(now) < 1500) return;
        if (real >= listAt) { listAt = real < unsettled ? real + HOUR : real + 6 * HOUR + random.nextInt((int) HOUR); fetchList(); return; }
        if (real >= landingsAt) { landingsAt = real + (soon(now) ? 25 * MINUTE : 12 * HOUR + random.nextInt((int) HOUR)); fetchLandings(); }
    }

    private boolean soon(long now) { for (Homecoming h : landings) if (h.exact && h.american && h.left(now) > 0 && h.left(now) < 4 * 3600) return true; return false; }

    /** The launch that should be looked at again now, or null. */
    Launch due(long now) {
        for (Launch l : list) {
            String step = step(l, now);
            if (step != null && !step.equals(checked.get(l.id))) { checked.put(l.id, step); return l; }
        }
        return null;
    }

    /** The last moment to ask about it that has come, or null when there is nothing to ask. A frame that missed several asks once. */
    private String step(Launch l, long now) {
        double t = l.since(now);
        if (!l.exact || l.orbit.equals("Sub") || l.status == Launch.FAILURE || t > 1500) return null;
        if (l.up()) return l.american && t >= AGAIN && t < l.done() ? "up" : null;  // Once more, in case it went wrong.
        String step = null;
        for (int a : l.american ? ASK : ABROAD) if (t >= a + (a > 0 ? shift : 0)) step = l.net + " " + a;
        return step;
    }

    private volatile boolean answered;  // Something came back for the question that is under way, readable or not.

    private byte[] get(String url) throws IOException {
        byte[] b = source.get(url);
        answered = true;
        return b;
    }

    private interface Work { Runnable run() throws IOException; }

    private void ask(final String what, final boolean orbit, final Work w) {
        asking = true;
        if (!orbit) asked.add(SystemClock.elapsedRealtime());
        worker.execute(() -> {
            Runnable then = null;
            answered = false;
            int code = 0;
            long stay = 0;
            try { then = w.run(); } catch (Net.HttpError e) { code = e.code; stay = e.waitMs; Log.i("FlightFrame", what + ": " + e); } catch (IOException | RuntimeException e) { code = -1; Log.i("FlightFrame", what + ": " + e); } catch (OutOfMemoryError e) { code = -1; Log.w("FlightFrame", what + ": out of memory"); }
            final Runnable done = then;
            final int wrong = code;
            final boolean lost = code < 0 && !answered;
            final long away = stay;
            main.post(() -> {
                asking = false;
                if (done != null) { done.run(); version++; if (orbit) orbitRest = 0; else { rest = 0; refused = false; } return; }
                if (orbit && wrong < 0) { orbitRest = Math.min(4 * HOUR, Math.max(HOUR / 2, orbitRest * 2)); orbitsAt = SystemClock.elapsedRealtime() + orbitRest + random.nextInt((int) (10 * MINUTE)); }  // No connection.
                if (orbit || wrong == 0) return;  // Refused: CelesTrak is asked again tomorrow.
                long real = SystemClock.elapsedRealtime();
                // Around a launch it tries again soon: another frame may have used up the questions, which come back one by one.
                boolean near = nearLaunch(System.currentTimeMillis());
                refused = true;
                if (lost) asked.pollLast();  // Never got there, so it doesn't count.
                rest = near ? 90000 + random.nextInt(60000) : Math.min(2 * HOUR, Math.max(10 * MINUTE, rest * 2));
                restUntil = real + Math.max(rest, Math.min(away, HOUR));
                // A pause of its own ends when a launch comes up, one that the list asked for doesn't.
                long at = tickedAt;
                for (Launch l : list) if (l.american && l.exact && l.since(at) < ASK[0]) restUntil = Math.min(restUntil, real + Math.max(Math.min(away, HOUR), (long) ((ASK[0] - l.since(at)) * 1000)));
                if (what.equals("launches")) listAt = 0; else if (what.equals("landings")) landingsAt = 0; else checked.remove(about);
            });
        });
    }

    private boolean nearLaunch(long now) { for (Launch l : list) if (l.american && l.exact && Math.abs(l.since(now)) < 1500) return true; return false; }

    private void fetchList() {
        ask("launches", false, () -> {
            byte[] all = get(LIST + "launches/upcoming/?mode=detailed&hide_recent_previous=true&limit=" + LISTED);
            final List<Launch> found = LaunchReader.all(all);
            found.removeAll(Collections.singletonList(null));
            if (!found.isEmpty()) keep(all);
            return () -> { take(found); listed = System.currentTimeMillis(); };
        });
    }

    private static final int LISTED = 15;  // About 40 KB each.

    /** For the next start, and for when there is no internet. */
    private void keep(byte[] all) {
        if (folder == null) return;
        File f = new File(folder, "launches.json"), part = new File(folder, "launches.part");
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(part)) { out.write(all); } catch (IOException e) { Log.i("FlightFrame", "launches: " + e); part.delete(); return; }
        if (!part.renameTo(f)) part.delete();
    }

    /** The list of last time. While it is fresh a restart doesn't ask again, except when a launch is near: its time may have changed. */
    private void openList() {
        List<Launch> found = Collections.emptyList();
        File f = folder == null ? null : new File(folder, "launches.json");
        final long at = f == null ? 0 : f.lastModified();
        if (f != null && f.exists() && f.length() < 4000000) try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.FileInputStream(f))) {
            byte[] b = new byte[(int) f.length()];
            in.readFully(b);
            found = LaunchReader.all(b);
            found.removeAll(Collections.singletonList(null));
        } catch (IOException | RuntimeException e) { Log.i("FlightFrame", "launches: " + e); }
        final List<Launch> old = found;
        main.post(() -> {
            asking = false;
            if (old.isEmpty() || !list.isEmpty()) return;
            list = old;
            listed = at;
            version++;
            long now = System.currentTimeMillis(), age = now - at;
            for (Launch l : old) if (l.american && l.exact && Math.abs(l.since(now)) < 8 * 3600) return;
            if (age >= 0 && age < 6 * HOUR) listAt = SystemClock.elapsedRealtime() + 6 * HOUR - age;
        });
    }

    /** Those that are still to come, or have just left, the next one first. */
    List<Launch> ahead(long now) {
        List<Launch> out = new ArrayList<>();
        for (Launch l : list) if (l.kind != null && l.coming(now)) out.add(l);
        Collections.sort(out, (a, b) -> Long.compare(a.net, b.net));
        return out;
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

    private String about = "";  // The launch that was last asked about.

    private void check(final Launch old) {
        about = old.id;
        ask("launch", false, () -> {
            final Launch l = LaunchReader.one(get(LIST + "launches/" + old.id + "/?mode=detailed"));
            return () -> { if (l == null || !l.id.equals(old.id)) return; List<Launch> all = new ArrayList<>(list); for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(l.id)) all.set(i, l); list = all; String step = step(l, tickedAt); if (step != null) checked.put(l.id, step); settled(l); };
        });
    }

    /** One on hold, without a time or without word of its liftoff may get a new time, also for later the same day. */
    private void settled(Launch l) {
        if (!l.american) return;
        if (l.up() || l.status == Launch.FAILURE) { unsettled = 0; return; }
        if (l.status == Launch.GO && l.exact && l.since(tickedAt) < 500) return;
        long real = SystemClock.elapsedRealtime();
        unsettled = real + 8 * HOUR;
        listAt = Math.min(listAt, real + 30 * MINUTE + random.nextInt((int) (10 * MINUTE)));
    }

    private void fetchLandings() {
        ask("landings", false, () -> {
            final List<Homecoming> found = LaunchReader.landings(get(LIST + "events/upcoming/?mode=list&limit=20&type__ids=9"));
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
            if (!has(read(all), 20580)) all += "\n" + hubble();  // That of last time will do.
            final List<Orbit> found = read(all);
            if (folder != null) try (java.io.FileOutputStream out = new java.io.FileOutputStream(new File(folder, "orbits.csv"))) { out.write(all.getBytes("UTF-8")); }
            return () -> { orbits = found; arrive(); };
        });
    }

    /** Its line in the file of last time, or nothing. The columns are those of the stations. */
    private String hubble() {
        String had = kept();
        for (String l : had.split("\r?\n")) if (l.contains(",20580,")) return had.substring(0, had.indexOf('\n') + 1) + l + "\n";
        return "";
    }

    private String kept() {
        File f = folder == null ? null : new File(folder, "orbits.csv");
        if (f == null || !f.exists() || f.length() > 200000) return "";
        try (java.io.FileInputStream in = new java.io.FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int n = 0;
            for (int k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k;
            return new String(b, 0, n, "UTF-8");
        } catch (IOException e) { Log.i("FlightFrame", "orbits: " + e); return ""; }
    }

    private static boolean has(List<Orbit> l, int number) { for (Orbit o : l) if (o.number == number) return true; return false; }

    /** Those of last time, so that a restart doesn't ask again. */
    private void open() {
        final List<Orbit> old = read(kept());
        long age = folder == null ? DAY : System.currentTimeMillis() - new File(folder, "orbits.csv").lastModified();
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
