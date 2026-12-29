package com.flightframe;

import android.content.Context;
import android.os.SystemClock;
import android.util.Base64;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/** HTTPS GET. Old frames lack newer root certificates, so the app also trusts its own copy of Mozilla's list. */
final class Net {
    static final class HttpError extends IOException {
        final int code;
        HttpError(int code) { super("HTTP " + code); this.code = code; }
    }

    /** Not asked at all: the services have had enough requests for now. */
    static final class Saving extends IOException { Saving() { super("saving requests"); } }

    private static final int MAX_BYTES = 24 * 1024 * 1024;
    private static final long ADSB_GAP_MS = 1200;  // Both services ask for at most one request a second.
    private static SSLSocketFactory sockets;

    static void init(Context context) {
        try {
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
            store.load(null, null);
            // One at a time: Android 6 reads the whole file as an empty list, without an error.
            int i = 0;
            try (BufferedReader in = new BufferedReader(new InputStreamReader(context.getAssets().open("roots.pem"), "US-ASCII"))) {
                StringBuilder body = null;
                for (String line; (line = in.readLine()) != null; ) {
                    if (line.startsWith("-----BEGIN CERTIFICATE")) body = new StringBuilder();
                    else if (line.startsWith("-----END CERTIFICATE") && body != null) {
                        byte[] der = Base64.decode(body.toString(), Base64.DEFAULT);
                        body = null;
                        try {
                            store.setCertificateEntry("r" + i, factory.generateCertificate(new ByteArrayInputStream(der)));
                            i++;
                        } catch (CertificateException e) {
                            android.util.Log.w("FlightFrame", "a bundled certificate was skipped: " + e);
                        }
                    } else if (body != null) body.append(line);
                }
            }
            if (i == 0) throw new IOException("none could be read");
            android.util.Log.i("FlightFrame", i + " bundled certificates");
            final X509TrustManager system = manager(null), bundled = manager(store);
            X509TrustManager both = new X509TrustManager() {
                @Override public void checkClientTrusted(X509Certificate[] chain, String type) throws CertificateException {
                    system.checkClientTrusted(chain, type);
                }
                @Override public void checkServerTrusted(X509Certificate[] chain, String type) throws CertificateException {
                    try {
                        bundled.checkServerTrusted(chain, type);
                    } catch (CertificateException e) {
                        system.checkServerTrusted(chain, type);
                    }
                }
                @Override public X509Certificate[] getAcceptedIssuers() { return system.getAcceptedIssuers(); }
            };
            sockets = factory(new TrustManager[] {both});
        } catch (Exception e) {
            android.util.Log.w("FlightFrame", "bundled certificates not loaded", e);  // The system list still works.
        }
    }

    /**
     * Android learned TLS 1.3 in version 10, and the satellite photos come from a server that speaks nothing older. So
     * before that the app brings its own copy of the library Android itself uses.
     */
    private static SSLSocketFactory factory(TrustManager[] trust) throws Exception {
        if (android.os.Build.VERSION.SDK_INT < 29) {
            try {
                SSLContext own = SSLContext.getInstance("TLS", org.conscrypt.Conscrypt.newProvider());
                own.init(null, trust, null);
                return new Modern(own.getSocketFactory());
            } catch (Exception | LinkageError e) {
                android.util.Log.w("FlightFrame", "no TLS 1.3: " + e);
            }
        }
        SSLContext ssl = SSLContext.getInstance("TLS");
        ssl.init(null, trust, null);
        return ssl.getSocketFactory();
    }

    private static X509TrustManager manager(KeyStore store) throws Exception {
        TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        f.init(store);
        for (TrustManager t : f.getTrustManagers()) if (t instanceof X509TrustManager) return (X509TrustManager) t;
        throw new IllegalStateException("no trust manager");
    }

    static byte[] get(String url) throws IOException { return get(url, null); }

    /** What the last reply from each rationed service said was left for today; -1 when not known. */
    static volatile int skyLeft = -1, lolLeft = -1;
    private static volatile long lolToldAt;

    private static void note(String url, HttpURLConnection c) {
        String left = c.getHeaderField("X-Rate-Limit-Remaining");
        if (left == null) left = c.getHeaderField("x-ratelimit-remaining");
        if (left == null || !left.trim().matches("[0-9]{1,8}")) return;
        if (url.startsWith("https://opensky-network.org/")) skyLeft = Integer.parseInt(left.trim());
        else if (url.startsWith("https://api.adsb.lol/")) { lolLeft = Integer.parseInt(left.trim()); lolToldAt = SystemClock.elapsedRealtime(); }
    }

    static byte[] get(String url, String referer) throws IOException { return get(url, referer, 8000, 15000); }

    private static byte[] get(String url, String referer, int connectMs, int readMs) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if (c instanceof HttpsURLConnection && sockets != null) ((HttpsURLConnection) c).setSSLSocketFactory(sockets);
        c.setConnectTimeout(connectMs);
        c.setReadTimeout(readMs);
        c.setRequestProperty("User-Agent", "FlightFrame/1.0");
        if (referer != null) c.setRequestProperty("Referer", referer);
        try {
            int code = c.getResponseCode();
            note(url, c);
            if (code != 200) throw new HttpError(code);
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
                byte[] buffer = new byte[16384];
                for (int n; (n = in.read(buffer)) > 0; ) {
                    out.write(buffer, 0, n);
                    if (out.size() > MAX_BYTES) throw new IOException("reply too large");
                }
                return out.toByteArray();
            }
        } catch (IOException | RuntimeException e) {
            c.disconnect();
            throw e;
        }
    }

    static String text(String url) throws IOException { return new String(get(url), "UTF-8"); }

    /** Keeps requests to one service apart, and leaves it alone for a while after it refuses or fails. */
    private static final class Gate {
        private long next, restUntil, rest;

        void pass() {
            long now = SystemClock.elapsedRealtime(), at;
            synchronized (this) { at = Math.max(now, next); next = at + ADSB_GAP_MS; }
            SystemClock.sleep(at - now);
        }

        synchronized boolean resting() { return SystemClock.elapsedRealtime() < restUntil; }

        synchronized void result(boolean ok) {
            rest = ok ? 0 : Math.min(60000, Math.max(10000, rest * 2));
            restUntil = ok ? 0 : SystemClock.elapsedRealtime() + rest;
        }
    }

    private static long lolNext;

    /** Positions are soon out of date: better the other service, or the next try, than a long wait. */
    private static String soon(String url) throws IOException { return new String(get(url, null, 5000, 6000), "UTF-8"); }

    private static final Gate FI = new Gate(), LOL = new Gate(), GLOBE = new Gate();

    /**
     * Aircraft positions. path starts "registration/", "hex/", "callsign/" or "lat/". adsb.fi counts requests per internet
     * connection, so a Flight Dial or the Fireplace Pi in the same house can use up its limit; adsb.lol, which
     * answers in the same format, then fills in.
     */
    static String aircraft(String path) throws IOException {
        if (!FI.resting()) {
            FI.pass();
            try {
                String s = soon("https://opendata.adsb.fi/api/" + (path.startsWith("lat/") ? "v3/" : "v2/") + path);
                FI.result(true);
                return s;
            } catch (IOException e) {
                if (e instanceof HttpError && ((HttpError) e).code == 404) throw e;
                FI.result(false);
                android.util.Log.i("FlightFrame", "adsb.fi: " + e.getMessage() + ", using adsb.lol");
            }
        }
        // adsb.lol allows 500 requests a day. Past the first couple of hundred, spread them out.
        long now = SystemClock.elapsedRealtime();
        if (now < lolNext) throw new Saving();
        LOL.pass();
        try {
            return soon("https://api.adsb.lol/v2/" + path);
        } catch (HttpError e) {
            if (e.code == 429) lolNext = now + 15 * 60000;
            throw e;
        } finally {
            if (lolLeft >= 0 && lolLeft < 300) lolNext = Math.max(lolNext, now + (lolLeft < 100 ? 90000 : 25000));
        }
    }

    /** What adsb.lol keeps for searches, and for when adsb.fi refuses. */
    private static final int LOL_KEPT = 200;
    private static long moreAfter, moreRest;

    /** Whether adsb.lol is answering the main requests now, because adsb.fi refused or failed. */
    static boolean onBackup() { return FI.resting(); }

    /**
     * What adsb.lol sees around a place, to add to what adsb.fi sees. Never at the cost of the main requests: it throws
     * when few requests are left for the day, and after a refusal it isn't asked for this again for a while: first a
     * minute, as it often refuses just once, then up to 15. Only one thread asks.
     */
    static String more(String place) throws IOException {
        long now = SystemClock.elapsedRealtime();
        // With few left, one an hour finds out when the day's requests are back.
        if (now < moreAfter || now < lolNext || lolLeft >= 0 && lolLeft <= LOL_KEPT && now - lolToldAt < 3600000) throw new Saving();
        LOL.pass();
        try {
            String s = soon("https://api.adsb.lol/v2/" + place);
            moreRest = 0;
            return s;
        } catch (IOException e) {
            moreRest = Math.min(15 * 60000, Math.max(60000, moreRest * 2));
            moreAfter = SystemClock.elapsedRealtime() + moreRest;
            throw e;
        }
    }

    /**
     * Every aircraft with one of these callsigns or tail numbers, for a search. kind: "callsign" or "registration". Both
     * services take them all in one request, but refuse now and then. Somebody is waiting, so each is tried twice.
     */
    static String find(String kind, java.util.List<String> names) throws IOException {
        String path = kind + "/" + android.text.TextUtils.join(",", names);
        for (int attempt = 0; ; attempt++) {
            if (attempt == 2) SystemClock.sleep(2000);
            boolean first = attempt % 2 == 0;
            (first ? FI : LOL).pass();
            try {
                return soon((first ? "https://opendata.adsb.fi/api/v2/" : "https://api.adsb.lol/v2/") + path);
            } catch (IOException e) {
                android.util.Log.i("FlightFrame", "search: " + e.getMessage());
                if (attempt == 3) throw e;
            }
        }
    }

    /**
     * One more circle of a wide view. Only from adsb.fi, and never at the cost of the main requests: when refused it
     * just throws, and the caller waits.
     */
    static String sweep(double lat, double lon) throws IOException {
        if (FI.resting()) throw new IOException("adsb.fi is resting");
        FI.pass();
        return text(String.format(java.util.Locale.US, "https://opendata.adsb.fi/api/v3/lat/%.3f/lon/%.3f/dist/250", lat, lon));
    }

    interface Wanted { boolean still(); }

    /** A path file from adsb.fi's map. Tries again a few times, since it is only asked for once per flight. */
    static String trace(String url, Wanted wanted) throws IOException {
        for (int attempt = 0; ; attempt++) {
            if (!wanted.still()) throw new IOException("no longer wanted");
            GLOBE.pass();
            try {
                return new String(get(url, "https://globe.adsb.fi/"), "UTF-8");
            } catch (IOException e) {
                if (attempt == 3 || (e instanceof HttpError && ((HttpError) e).code == 404)) throw e;
                SystemClock.sleep(3000L << attempt);
            }
        }
    }

    private Net() {}
}
