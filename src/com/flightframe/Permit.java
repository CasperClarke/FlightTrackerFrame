package com.flightframe;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pittsburgh's trains, for whoever agreed to the license of their data. It wants everybody who gets the data to read it and agree first, so the app
 * neither brings the data nor asks for any of it before: the page in the settings shows the license as it is on their site, and only then the frame
 * gets the timetable from them by itself (Timetable). Taken back in the settings, all of it is deleted. Main thread only, but for the getting.
 */
final class Permit {
    static final String TERMS = "https://www.rideprt.org/policies/developer-license-agreement/";
    private static final String TIMETABLE = "https://www.rideprt.org/developerresources/gtfs.zip";  // 20 MB.
    private static final int MOST = 60 * 1024 * 1024;
    static final long HOUR = 3600000L, DAY = 24 * HOUR, OLD = 30 * DAY;  // The license wants it kept up to date. It changes three or four times a year.

    /** Of the last try, also after a restart: else a frame that can't make use of the file would get 20 MB again and again. */
    private static final String TRIED = "triedAt", FAILED = "failed";

    private final Context context;
    private final Prefs prefs;
    private final SharedPreferences notebook;
    private final Runnable changed;
    private final Transit city = Transit.PITTSBURGH;
    private boolean getting;
    private long minute = -1;   // When it was last looked at whether the lines are due.
    private int round;          // What was asked for before somebody took it back doesn't count.

    /** changed: the lines are there, newer, or gone. */
    Permit(Context context, Prefs prefs, Runnable changed) {
        this.context = context; this.prefs = prefs; this.changed = changed;
        notebook = context.getSharedPreferences("timetable", Context.MODE_PRIVATE);
        if (!prefs.pittsburgh) file().delete();
        city.there = prefs.pittsburgh && file().exists();
    }

    private File file() { return new File(context.getFilesDir(), city.file); }

    /** Called for every drawing. post: to the main thread. */
    void tick(long now, java.util.concurrent.Executor post) {
        if (!prefs.pittsburgh) { if (city.there || getting) drop(); return; }
        if (!prefs.metro) { minute = -1; return; }
        if (getting || now / 60000 == minute) return;  // The file's age is asked of the memory chip.
        minute = now / 60000;
        if (!due(now, city.there ? file().lastModified() : 0, notebook.getLong(TRIED, 0), notebook.getInt(FAILED, 0))) return;
        get(now, post);
    }

    /** made: when the file was, or 0 without one. After a failure an hour, then longer, up to a day. */
    static boolean due(long now, long made, long tried, int failed) {
        if (made > 0 && now - made < OLD && now >= made - DAY) return false;
        return failed == 0 || now < tried || now - tried >= Math.min(DAY, HOUR << Math.min(5, failed - 1));
    }

    private void get(long now, final java.util.concurrent.Executor post) {
        getting = true;
        notebook.edit().putLong(TRIED, now).putInt(FAILED, notebook.getInt(FAILED, 0) + 1).apply();  // Until it went well.
        final int of = round;
        final File to = file();
        Thread t = new Thread(() -> {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
            final File part = new File(context.getFilesDir(), city.file + "." + of);
            boolean well = false;
            try { fetch(new File(context.getCacheDir(), "timetable." + of), part); well = true; } catch (IOException | RuntimeException | OutOfMemoryError e) { Log.w("FlightFrame", "Pittsburgh's timetable: " + e); }
            final boolean made = well;
            post.execute(() -> {
                if (of != round) { part.delete(); return; }
                getting = false;
                if (!made || !part.renameTo(to)) { part.delete(); return; }
                notebook.edit().putInt(FAILED, 0).apply();
                city.there = true;
                changed.run();
            });
        }, "timetable");
        t.start();
    }

    private static void fetch(File zip, File to) throws IOException {
        try {
            Net.read(TIMETABLE, MOST, 20 * 60000, in -> { copy(in, zip); return null; });
            long began = System.currentTimeMillis();
            try (OutputStream o = new FileOutputStream(to)) { Timetable.make(zip, o); }
            try (InputStream in = new java.io.FileInputStream(to)) { new City(in, ""); }  // What can't be read isn't kept.
            Log.i("FlightFrame", "Pittsburgh's lines made in " + (System.currentTimeMillis() - began) + " ms");
        } finally { zip.delete(); }
    }

    private static void copy(InputStream in, File to) throws IOException {
        try (OutputStream o = new FileOutputStream(to)) { byte[] b = new byte[65536]; for (int n; (n = in.read(b)) >= 0; ) o.write(b, 0, n); }
    }

    void agree() { minute = -1; notebook.edit().clear().apply(); prefs.pittsburgh = true; prefs.save(); }

    /** And all that was made of it. */
    void withdraw() { prefs.pittsburgh = false; prefs.save(); drop(); }

    private void drop() {
        round++;
        getting = false;
        city.there = false;
        file().delete();
        notebook.edit().clear().apply();
        changed.run();
    }

    /** For the settings. */
    String state() {
        return !prefs.pittsburgh ? "Off until you accept its operator's terms" : city.there ? "You accepted its operator's terms" : getting ? "Getting its lines. This takes a few minutes" : notebook.getInt(FAILED, 0) > 0 ? "Couldn't get its lines. The frame tries again later" : "Getting its lines soon";
    }

    // ------------------------------------------------------------ the license

    /** The text on their page, or null when that isn't the license. Shown as it is: nobody can agree to what didn't load. */
    static String terms(String html) {
        int a = html.indexOf("<main"), b = html.indexOf("</main>", Math.max(0, a));
        if (a < 0 || b < 0) return null;
        String s = html.substring(a, b).replaceAll("(?is)<(script|style|nav|svg)\\b.*?</\\1>", "").replaceAll("\\s+", " ").replaceAll("(?i)<(br|/p|/h\\d|/li|/div)[^>]*>", "\n").replaceAll("<[^>]*>", "");
        StringBuffer out = new StringBuffer();
        Matcher m = Pattern.compile("&(#x?[0-9a-fA-F]{1,5}|[a-z]{2,6});").matcher(s);
        while (m.find()) m.appendReplacement(out, Matcher.quoteReplacement(sign(m.group(1))));
        s = m.appendTail(out).toString().replace('\u00a0', ' ').replaceAll(" *\n\\s*", "\n\n").trim();
        return s.length() > 3000 && s.contains("hereby grants") && s.contains("sublicense") ? s : null;
    }

    private static String sign(String s) {
        try { if (s.charAt(0) == '#') return String.valueOf((char) (s.charAt(1) == 'x' ? Integer.parseInt(s.substring(2), 16) : Integer.parseInt(s.substring(1)))); } catch (NumberFormatException e) { return " "; }
        switch (s) { case "amp": return "&"; case "quot": case "ldquo": case "rdquo": return "\""; case "lsquo": case "rsquo": case "apos": return "'"; case "lt": return "<"; case "gt": return ">"; case "ndash": case "mdash": return "-"; default: return " "; }
    }
}
