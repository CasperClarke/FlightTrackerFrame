package com.flightframe;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * New versions from GitHub releases, found the way the Flight Dial does (RELEASING.md). Android only accepts one signed with the same key, and one that keeps crashing in its
 * first minutes is replaced by the version before it.
 *
 * Versions are told apart by name. The version code in the manifest never changes, because Android refuses to go back
 * to a lower one.
 */
final class Updates {
    private static final String MANIFEST = "https://github.com/CasperClarke/FlightTrackerFrame/releases/latest/download/manifest.json";
    private static final String SECURE = "https://", TAG = "FlightFrame";
    private static final long HOUR = 3600000L, DAY = 24 * HOUR, SETTLED_MS = 120000, INSTALL_MS = 5 * 60000;
    private static final int STARTS = 3;  // This many without lasting SETTLED_MS, and the version before comes back.

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static String status;      // What the settings page says; null for the usual line.
    private static boolean busy;
    private static volatile int installing;  // The session Android is working on, 0 for none. It restarts the app when done, or tells Result why not.
    private static String readyName, readyUrl;
    private static Runnable watcher;   // Told on the main thread when any of these change.
    private static long retryAt;

    // ------------------------------------------------------------ for the settings page, main thread

    static void watch(Runnable r) { watcher = r; }
    static boolean busy() { return busy || installing != 0; }
    static String ready() { return readyName; }

    static String detail(Context c) {
        if (status != null) return status;
        if (readyName != null) return "Version " + readyName + " is ready";
        String skipped = store(c).getString("skip", null);
        if (skipped != null) return "Version " + skipped + " kept crashing, so this one was restored";
        long at = store(c).getLong("checked", 0), ago = System.currentTimeMillis() - at;
        return at == 0 || ago < 0 ? "Not checked yet" : ago < HOUR ? "Up to date, checked just now" : ago < DAY ? "Up to date, checked today" : "Checked " + ago / DAY + (ago / DAY == 1 ? " day ago" : " days ago");
    }

    /** The button: looks for a version, or installs the one found. Asked for by hand, one that crashed may be tried again. */
    static void press(Context c) {
        final Context app = c.getApplicationContext();
        if (readyName != null) run(app, () -> fetch(app)); else run(app, () -> look(app, true));
    }

    /** Called every minute. Updates overnight, or whenever nobody is using it if three days have gone by. */
    static void tick(Context c, boolean idle) {
        if (!idle || busy() || LiveryFile.busy() || SystemClock.elapsedRealtime() < retryAt || !Admin.owner(c)) return;
        if (!Overnight.due(c, store(c).getLong("checked", 0), true)) return;
        retryAt = Overnight.again();
        final Context app = c.getApplicationContext();
        run(app, () -> {
            long before = store(app).getLong("checked", 0);
            look(app, false);
            if (readyName == null) return;
            boolean settled = false;
            try {
                fetch(app);
                settled = true;
            } catch (Refused e) {
                settled = true;  // The same file would be refused again.
                throw e;
            } finally {
                if (!settled) store(app).edit().putLong("checked", before).commit();  // So that it is tried again tonight.
            }
        });
    }

    private interface Work { void run() throws IOException, JSONException; }

    private static void run(Context app, final Work work) {
        if (busy()) return;
        busy = true;
        new Thread(() -> {
            try {
                work.run();
            } catch (Net.HttpError e) {
                say(e.code == 404 ? "No updates published yet" : "Couldn't check for updates (GitHub error " + e.code + ")");
            } catch (IOException | JSONException | RuntimeException e) {
                Log.w(TAG, "update: " + e);
                if (e instanceof Refused) readyName = null;  // So the button looks again instead of offering the same file.
                say(e instanceof Refused ? e.getMessage() : "Couldn't reach GitHub");
            } catch (OutOfMemoryError e) {
                Log.w(TAG, "update: " + e);
                say("Not enough memory right now. Try again later");
            }
            MAIN.post(() -> { busy = false; changed(); });
        }, "update").start();
        changed();
    }

    private static final class Refused extends IOException { Refused(String why) { super(why); } }

    private static void say(final String s) {
        Log.i(TAG, "update: " + s);
        MAIN.post(() -> { status = s; changed(); });
    }

    private static void changed() { if (watcher != null) watcher.run(); }

    // ------------------------------------------------------------ finding and installing, on its own thread

    private static void look(Context c, boolean byHand) throws IOException, JSONException {
        say("Checking\u2026");
        JSONObject o = new JSONObject(Net.text(MANIFEST));
        String name = o.getString("version"), url = o.getString("url");
        if (!url.startsWith(SECURE)) throw new Refused("Update blocked: the address isn't secure");
        SharedPreferences.Editor e = store(c).edit().putLong("checked", System.currentTimeMillis());
        if (byHand) e.remove("skip");
        boolean wanted = newer(name, version(c)) && (byHand || !name.equals(store(c).getString("skip", null)));
        e.commit();
        Log.i(TAG, "update: have " + version(c) + ", latest " + name + (wanted ? ", wanted" : ""));
        final String n = wanted ? name : null, u = wanted ? url : null;
        readyName = n;
        readyUrl = u;
        MAIN.post(() -> { status = null; changed(); });
    }

    private static void fetch(Context c) throws IOException {
        String name = readyName;
        say("Downloading " + name + "\u2026");
        File apk = new File(c.getCacheDir(), "update.apk");
        try (OutputStream out = new FileOutputStream(apk)) { out.write(Net.get(readyUrl)); }
        check(c, apk, name);
        say("Installing " + name + "\u2026");
        copy(new File(c.getApplicationInfo().sourceDir), previous(c));
        store(c).edit().putString("pending", name).putInt("starts", 0).putString("boot", boot()).commit();
        install(c, apk);
        // Without being the device owner, Android asks on the screen first. See Result.
    }

    /** Android checks the signature too, but would happily install some other app. */
    @SuppressWarnings("deprecation") private static void check(Context c, File apk, String name) throws IOException {
        PackageManager pm = c.getPackageManager();
        PackageInfo it = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNATURES), us;
        try { us = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES); } catch (PackageManager.NameNotFoundException e) { throw new IOException(e); }
        if (it == null) throw new Refused("The download was damaged");
        Signature[] a = it.signatures, b = us.signatures;
        if (!c.getPackageName().equals(it.packageName) || a == null || a.length == 0 || !Arrays.equals(a, b)) throw new Refused("Update blocked: not signed with this app's key");
        if (!name.equals(it.versionName)) throw new Refused("Update blocked: the file is version " + it.versionName);
    }

    private static void install(Context c, File apk) throws IOException {
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        for (PackageInstaller.SessionInfo old : installer.getMySessions()) {
            try { installer.abandonSession(old.getSessionId()); } catch (RuntimeException e) { Log.i(TAG, "old session: " + e); }
        }
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        p.setSize(apk.length());
        int id = installer.createSession(p);
        try (PackageInstaller.Session s = installer.openSession(id)) {
            try (InputStream in = new FileInputStream(apk); OutputStream out = s.openWrite("app", 0, apk.length())) {
                pour(in, out);
                s.fsync(out);
            }
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? 0x02000000 : 0);  // FLAG_MUTABLE: Android adds the outcome.
            installing = id;
            try {
                s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Result.class), flags).getIntentSender());
            } catch (RuntimeException e) {
                installing = 0;
                throw e;
            }
        }
        MAIN.postDelayed(() -> {  // In case Android never says anything.
            if (installing != id) return;
            installing = 0;
            say("The update didn't finish. Try again");
        }, INSTALL_MS);
    }

    /** What Android says about an install. After a successful one this version is no longer running to hear it. */
    public static final class Result extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int code = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            Log.i(TAG, "install: " + code + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            int id = i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, installing);
            if (installing != 0 && id != installing) return;  // An older try, given up for the one under way.
            if (code == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                say("Waiting for you to approve it on the screen");
            } else if (code != PackageInstaller.STATUS_SUCCESS) {
                installing = 0;
                say(code == PackageInstaller.STATUS_FAILURE_ABORTED ? "Not installed" : "The frame rejected the update");
            }
        }
    }

    // ------------------------------------------------------------ going back

    /** Whether a new version is still being tried out. Until then the map has to be on the screen, or a broken one would pass unseen. */
    static boolean settling() { return settling; }
    private static volatile boolean settling;

    /** At every start: counts how often a new version has started without lasting, and brings the old one back. */
    static void guard(final Context c) {
        SharedPreferences s = store(c);
        String pending = s.getString("pending", null);
        if (pending == null) return;
        if (!pending.equals(version(c))) {  // It was never installed, or has been replaced since.
            s.edit().remove("pending").commit();
            return;
        }
        // A restart of the frame says nothing about the app, so counting begins again.
        int starts = boot().equals(s.getString("boot", "")) ? s.getInt("starts", 0) + 1 : 1;
        s.edit().putInt("starts", starts).putString("boot", boot()).commit();
        Log.i(TAG, "version " + pending + ", start " + starts);
        if (starts > STARTS && previous(c).exists()) {
            Log.w(TAG, "going back from " + pending);
            s.edit().putString("skip", pending).commit();
            try {
                install(c, previous(c));
                SystemClock.sleep(8000);  // Android replaces the app about now. Opening the map first would only crash again.
            } catch (IOException | RuntimeException e) {
                Log.w(TAG, "could not go back", e);
            }
        }
        settling = true;
        MAIN.postDelayed(() -> {
            settling = false;
            Log.i(TAG, "version " + version(c) + " is fine");
            store(c).edit().remove("pending").remove("skip").commit();
        }, SETTLED_MS);
    }

    // ------------------------------------------------------------ small things

    /** "1.10.0" is newer than "1.9.2". Anything that isn't numbers and dots is not newer. */
    static boolean newer(String a, String b) {
        if (!a.matches("[0-9]{1,6}(\\.[0-9]{1,6}){0,3}")) return false;
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? Integer.parseInt(x[i]) : 0, q = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (p != q) return p > q;
        }
        return false;
    }

    static String version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { return "0"; }
    }

    private static SharedPreferences store(Context c) { return c.getSharedPreferences("updates", Context.MODE_PRIVATE); }
    private static File previous(Context c) { return new File(c.getFilesDir(), "previous.apk"); }

    private static String boot() {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/sys/kernel/random/boot_id"))) {
            return String.valueOf(r.readLine());
        } catch (IOException e) {
            return "";
        }
    }

    private static void copy(File from, File to) throws IOException {
        File part = new File(to.getPath() + ".part");
        try (InputStream in = new FileInputStream(from); FileOutputStream out = new FileOutputStream(part)) {
            pour(in, out);
            out.getFD().sync();
        }
        if (!part.renameTo(to)) throw new IOException("could not keep the version before");
    }

    private static void pour(InputStream in, OutputStream out) throws IOException {
        byte[] b = new byte[65536];
        for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
    }

    private Updates() {}
}
