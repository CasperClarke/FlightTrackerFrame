package com.flightframe;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Log;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.GZIPInputStream;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Newer liveries than the app came with, so that they don't have to wait for a release (LIVERIES.md). They are
 * drawings and names only, never code. The higher number wins: the app's own file, or the downloaded one.
 */
final class LiveryFile {
    /**
     * One release that keeps its tag while its files are replaced. It is marked as a pre-release, so GitHub never calls it the latest
     * one, which is where Updates looks. What this app can read is in the tag: a later app that needs something new looks in liveries-v2.
     */
    static final String FROM = "https://github.com/CasperClarke/FlightTrackerFrame/releases/download/liveries-v1/";
    private static final String TAG = "FlightFrame";
    /** Unpacked. A frame keeps what it read twice while it tries a new one out: about 2 bytes for each byte of planes, next to nothing for ships. */
    private static final int MAX_BYTES = 12 * 1024 * 1024, TRIES = 3;

    private static final AtomicBoolean busy = new AtomicBoolean();
    private static volatile long retryAt;

    interface Keep { void run() throws IOException; }

    // ------------------------------------------------------------ which file

    /** The downloaded file if it is newer than the app's own, else null. An older one is deleted. */
    static File newer(Context c) {
        File f = file(c);
        long have = store(c).getLong("number", 0);
        if (!f.exists()) return null;
        if (have > own(c)) return f;
        drop(c);
        return null;
    }

    static void drop(Context c) {
        store(c).edit().remove("number").commit();
        if (!file(c).delete()) Log.i(TAG, "liveries: nothing to delete");
    }

    /** The first line of the app's own file is "V 1 2026122901". */
    private static long own(Context c) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getAssets().open("liveries.txt"), "UTF-8"))) {
            return number(in.readLine());
        } catch (IOException e) {
            return 0;
        }
    }

    static long number(String line) { return line != null && line.matches("V 1 [0-9]{10}") ? Long.parseLong(line.substring(4)) : 0; }

    // ------------------------------------------------------------ looking for a newer one

    static boolean busy() { return busy.get(); }

    /** Called every minute while nobody is using the frame. */
    static void tick(final Context c, final Livery livery) {
        if (SystemClock.elapsedRealtime() < retryAt || Updates.busy()) return;
        if (!Overnight.due(c, store(c).getLong("checked", 0), false) || !busy.compareAndSet(false, true)) return;
        retryAt = Overnight.again();
        Thread t = new Thread(() -> {
            try {
                look(c, livery, FROM);
            } catch (IOException | JSONException | RuntimeException | OutOfMemoryError e) {
                Log.w(TAG, "liveries: " + e);
            } finally {
                busy.set(false);
            }
        }, "liveries");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    /** latest.json is {"number": 2026122901, "file": "2026122901.txt.gz", "sha256": "..."}. */
    static void look(Context c, final Livery livery, String from) throws IOException, JSONException {
        JSONObject latest = new JSONObject(Net.text(from + "latest.json"));
        final long number = latest.getLong("number");
        final String name = latest.getString("file");
        final SharedPreferences s = store(c);
        s.edit().putLong("checked", System.currentTimeMillis()).commit();
        if (number <= Math.max(own(c), s.getLong("number", 0))) return;
        if (!name.equals(number + ".txt.gz")) throw new IOException("odd name " + name);
        // Counted before trying, so that a file that takes the whole app down with it is given up on too.
        // By this version of the app: the next one may be able to read it.
        final String app = Updates.version(c);
        int tries = s.getLong("trying", 0) == number && app.equals(s.getString("triedBy", "")) ? s.getInt("tries", 0) : 0;
        if (tries >= TRIES) return;
        byte[] packed = Net.get(from + name);
        if (!latest.getString("sha256").equalsIgnoreCase(sha256(packed))) throw new IOException("the download was damaged");
        s.edit().putLong("trying", number).putInt("tries", tries + 1).putString("triedBy", app).commit();
        final File part = new File(c.getFilesDir(), "liveries.part"), file = file(c);
        try {
            unpack(packed, part, number);
            livery.adopt(part, () -> {
                if (!part.renameTo(file)) throw new IOException("could not keep it");
                s.edit().putLong("number", number).remove("trying").remove("tries").remove("triedBy").commit();
            });
            Log.i(TAG, "liveries: now " + number);
        } finally {
            if (part.exists() && !part.delete()) Log.i(TAG, "liveries: part left behind");
        }
    }

    private static void unpack(byte[] packed, File to, long number) throws IOException {
        try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(packed)); FileOutputStream out = new FileOutputStream(to)) {
            byte[] b = new byte[16384];
            int all = 0;
            for (int n; (n = in.read(b)) > 0; ) {
                if ((all += n) > MAX_BYTES) throw new IOException("too large");
                out.write(b, 0, n);
            }
            out.getFD().sync();
        }
        try (BufferedReader in = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(to), "UTF-8"))) {
            if (number(in.readLine()) != number) throw new IOException("not the file it says");
        }
    }

    private static String sha256(byte[] b) throws IOException {
        try {
            StringBuilder o = new StringBuilder();
            for (byte x : MessageDigest.getInstance("SHA-256").digest(b)) o.append(String.format(java.util.Locale.US, "%02x", x & 255));
            return o.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    private static File file(Context c) { return new File(c.getFilesDir(), "liveries.txt"); }
    private static SharedPreferences store(Context c) { return c.getSharedPreferences("liveries", Context.MODE_PRIVATE); }

    private LiveryFile() {}
}
