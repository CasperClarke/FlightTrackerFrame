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
        final long waitMs;  // How long the service says to stay away, or 0.
        HttpError(int code) { this(code, null); }
        HttpError(int code, String after) {
            super("HTTP " + code);
            this.code = code;
            waitMs = after != null && after.trim().matches("[0-9]{1,6}") ? Long.parseLong(after.trim()) * 1000 : 0;
        }
    }

    /** Not asked at all: the services have had enough requests for now. */
    static final class Saving extends IOException { Saving() { super("saving requests"); } }

    private static final int MAX_BYTES = 24 * 1024 * 1024, DAY_BYTES = 3 * 1024 * 1024;  // Taking a path apart needs many times its size.

    static final class TooLarge extends IOException { TooLarge() { super("reply too large"); } }

    private static final long ADSB_GAP_MS = 1200;  // Both services ask for at most one request a second.
    private static SSLSocketFactory sockets;

    static void init(Context context) {
        // Connections kept open for the next request, for each service. With Android's 5, every fifth map picture began with a new one, which takes longer than the picture.
        System.setProperty("http.maxConnections", "12");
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

    /** A connection that stays open, and for that isn't a web request. Encrypted ones are checked as the web requests are. */
    static java.net.Socket socket(String host, int port, boolean safe, int waitMs) throws IOException {
        java.net.Socket s = new java.net.Socket();
        try {
            s.connect(new java.net.InetSocketAddress(host, port), waitMs);
            s.setTcpNoDelay(true);
            if (!safe) return s;
            s.setSoTimeout(waitMs);
            SSLSocketFactory f = sockets != null ? sockets : (SSLSocketFactory) SSLSocketFactory.getDefault();
            javax.net.ssl.SSLSocket t = (javax.net.ssl.SSLSocket) f.createSocket(s, host, port, true);
            t.startHandshake();
            if (!HttpsURLConnection.getDefaultHostnameVerifier().verify(host, t.getSession())) throw new javax.net.ssl.SSLPeerUnverifiedException("another server than " + host);
            return t;
        } catch (IOException | RuntimeException e) {
            s.close();
            throw e;
        }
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

    /** Open Waters wants to know where to find out more about who asks. */
    static String agent(String url) { return url.startsWith(Ships.SOURCE) ? "FlightFrame/1.0 (https://github.com/CasperClarke/FlightTrackerFrame)" : "FlightFrame/1.0"; }

    private static byte[] get(String url, String referer, int connectMs, int readMs) throws IOException { return get(url, referer, connectMs, readMs, MAX_BYTES); }

    private static byte[] get(String url, String referer, int connectMs, int readMs, int most) throws IOException { return get(url, referer, connectMs, readMs, most, Long.MAX_VALUE); }

    /** For answers that are never large. One that only trickles in is given up after 40 seconds. */
    static byte[] small(String url) throws IOException { return get(url, null, 8000, 15000, 1024 * 1024, SystemClock.elapsedRealtime() + 40000); }

    private static byte[] get(String url, String referer, int connectMs, int readMs, int most, long until) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if (c instanceof HttpsURLConnection && sockets != null) ((HttpsURLConnection) c).setSSLSocketFactory(sockets);
        c.setConnectTimeout(connectMs);
        c.setReadTimeout(readMs);
        c.setRequestProperty("User-Agent", agent(url));
        if (referer != null) c.setRequestProperty("Referer", referer);
        try {
            int code = c.getResponseCode();
            note(url, c);
            if (code != 200) throw new HttpError(code, c.getHeaderField("Retry-After"));
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
                byte[] buffer = new byte[16384];
                for (int n; (n = in.read(buffer)) > 0; ) {
                    out.write(buffer, 0, n);
                    if (out.size() > most) throw new TooLarge();
                    if (SystemClock.elapsedRealtime() > until) throw new IOException("reply too slow");
                }
                return out.toByteArray();
            }
        } catch (IOException | RuntimeException e) {
            c.disconnect();
            throw e;
        }
    }

    interface Reader<T> { T read(InputStream in) throws IOException; }

    /** For answers that are read while they come in, so that they are never held whole. */
    static <T> T read(String url, int most, Reader<T> reader) throws IOException { return read(url, most, 90000, reader); }

    /** ms: it may take so long as a whole. */
    static <T> T read(String url, final int most, long ms, Reader<T> reader) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if (c instanceof HttpsURLConnection && sockets != null) ((HttpsURLConnection) c).setSSLSocketFactory(sockets);
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", agent(url));
        final long until = SystemClock.elapsedRealtime() + ms;
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new HttpError(code, c.getHeaderField("Retry-After"));
            try (InputStream in = new java.io.FilterInputStream(c.getInputStream()) {
                private int had;
                private int count(int n) throws IOException {
                    if (n > 0 && (had += n) > most) throw new TooLarge();
                    if (SystemClock.elapsedRealtime() > until) throw new IOException("reply too slow");
                    return n;
                }
                @Override public int read() throws IOException { int b = super.read(); if (b >= 0) count(1); return b; }
                @Override public int read(byte[] to, int from, int n) throws IOException { return count(super.read(to, from, n)); }
            }) { return reader.read(in); }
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

    private static volatile long lolNext;

    /**
     * Turns at adsb.fi. It counts requests per internet connection, so all frames in a house share one allowance, and
     * none can see the others. A refusal is the only sign of them. After one, a frame asks again soon, at a random
     * moment so that two frames don't keep meeting, and asks less often from then on until it goes well again.
     */
    static final class Turns {
        private static final double MOST = 3.5;  // With 8 seconds between questions that makes 28: aircraft go away after 75.
        private static final java.util.Random random = new java.util.Random();
        private int refusals;
        private long until;
        private double stretch = 1;

        synchronized void refused(long now, long waitMs) {
            refusals++;
            slower();
            double first = 1200 * (1 << Math.min(4, refusals - 1));  // 1 to 4 seconds, then twice that, up to 20 to 40.
            until = now + Math.max(Math.min(60000, waitMs), Math.min(20000, (long) first)) + random.nextInt((int) Math.min(20000, 2 * first));
        }

        synchronized void slower() { stretch = Math.min(MOST, stretch * 1.25); }
        synchronized void answered() { refusals = 0; until = 0; stretch = Math.max(1, stretch * 0.97); }
        synchronized int refusals() { return refusals; }
        synchronized boolean busy() { return stretch > 1.5; }
        synchronized boolean waiting(long now) { return now < until; }

        /** How long to leave between questions that are asked every so often. Never quite the same, or frames could stay in step. */
        synchronized long apart(long ms) { return (long) (ms * stretch * (0.9 + 0.2 * random.nextDouble())); }
    }

    static final Turns TURNS = new Turns();

    /** Others in the house are using adsb.fi a lot, so what adsb.lol has left will be needed. */
    static boolean busy() { return TURNS.busy(); }

    /** adsb.fi has just refused: nothing is asked until the next try. */
    static boolean waiting() { return TURNS.waiting(SystemClock.elapsedRealtime()); }

    /** Positions are soon out of date: better the other service, or the next try, than a long wait. */
    private static byte[] soon(String url) throws IOException { return get(url, null, 5000, 6000); }

    private static final Gate FI = new Gate(), LOL = new Gate(), GLOBE = new Gate();

    /**
     * Aircraft positions. path starts "registration/", "hex/", "callsign/" or "lat/". When adsb.fi refuses because other
     * frames, a Flight Dial or the Fireplace Pi in the same house have used up its limit, this throws, and waiting()
     * says until when. When adsb.fi doesn't work, adsb.lol stands in. Only one thread asks.
     */
    static byte[] aircraft(String path) throws IOException {
        if (!FI.resting()) {
            FI.pass();
            try {
                byte[] s = soon("https://opendata.adsb.fi/api/" + (path.startsWith("lat/") ? "v3/" : "v2/") + path);
                FI.result(true);
                TURNS.answered();
                backup = false;
                return s;
            } catch (IOException e) {
                int code = e instanceof HttpError ? ((HttpError) e).code : 0;
                if (code == 404) throw e;
                if (code == 429 || code == 403) {  // 403: shut out for a while, after too many.
                    TURNS.refused(SystemClock.elapsedRealtime(), ((HttpError) e).waitMs);
                    throw e;
                }
                FI.result(false);
                android.util.Log.i("FlightFrame", "adsb.fi: " + e.getMessage() + ", using adsb.lol");
            }
        }
        return backup(path);
    }

    /**
     * Aircraft anywhere that send this emergency code. Only from adsb.fi, and when that doesn't answer this it says
     * nothing about the rest: the map must not move to adsb.lol for it.
     */
    static byte[] sending(String code) throws IOException { return aside("sqk/" + code); }

    /** Something besides the map's own questions, likewise only from adsb.fi. */
    static byte[] aside(String path) throws IOException {
        FI.pass();
        try {
            byte[] s = soon("https://opendata.adsb.fi/api/v2/" + path);
            TURNS.answered();
            return s;
        } catch (HttpError e) {
            if (e.code == 429 || e.code == 403) TURNS.refused(SystemClock.elapsedRealtime(), e.waitMs);
            throw e;
        }
    }

    /** The same from adsb.lol, which answers in the same format. Its 500 requests a day are for the whole house too. */
    static byte[] backup(String path) throws IOException {
        // Past the first couple of hundred, spread them out.
        long now = SystemClock.elapsedRealtime();
        if (now < lolNext) throw new Saving();
        LOL.pass();
        try {
            byte[] s = soon("https://api.adsb.lol/v2/" + path);
            backup = true;
            return s;
        } catch (HttpError e) {
            if (e.code == 429) lolNext = now + 15 * 60000;
            throw e;
        } finally {
            if (lolLeft >= 0 && lolLeft < 300) lolNext = Math.max(lolNext, now + (lolLeft < 100 ? 90000 : 25000));
        }
    }

    /** Whether adsb.lol may be asked just now. */
    static boolean backupReady() { return SystemClock.elapsedRealtime() >= lolNext; }

    /** adsb.fi doesn't work, and adsb.lol has had enough for the moment. */
    static boolean stuck() { return FI.resting() && !backupReady(); }

    /** What adsb.lol keeps for searches, and for when adsb.fi refuses. */
    private static final int LOL_KEPT = 200;
    private static long moreAfter, moreRest;

    private static volatile boolean backup;

    /** Whether adsb.lol gave the last answer to a main request, because adsb.fi refused or failed. */
    static boolean onBackup() { return backup || FI.resting(); }

    /**
     * What adsb.lol sees around a place, to add to what adsb.fi sees. Never at the cost of the main requests: it throws
     * when few requests are left for the day, and after a refusal it isn't asked for this again for a while: first a
     * minute, as it often refuses just once, then up to 15. Only one thread asks.
     */
    static byte[] more(String place) throws IOException {
        long now = SystemClock.elapsedRealtime();
        // With few left, one an hour finds out when the day's requests are back.
        if (now < moreAfter || now < lolNext || lolLeft >= 0 && lolLeft <= LOL_KEPT && now - lolToldAt < 3600000) throw new Saving();
        LOL.pass();
        try {
            byte[] s = soon("https://api.adsb.lol/v2/" + place);
            moreRest = 0;
            return s;
        } catch (IOException e) {
            moreRest = Math.min(15 * 60000, Math.max(60000, moreRest * 2));
            moreAfter = SystemClock.elapsedRealtime() + moreRest;
            throw e;
        }
    }

    /** Kept back when it is only about a followed or watched aircraft that adsb.fi has lost. */
    private static final int SECOND_KEPT = 50;

    /** How long to leave between those: longer when the day's requests run low. */
    static long secondGap() { return lolLeft >= 0 && lolLeft <= LOL_KEPT ? 90000 : 20000; }

    /** What adsb.lol knows of the aircraft with these addresses, which adsb.fi has stopped hearing. */
    static byte[] second(String hexes) throws IOException {
        long now = SystemClock.elapsedRealtime();
        if (now < lolNext || lolLeft >= 0 && lolLeft <= SECOND_KEPT && now - lolToldAt < 3600000) throw new Saving();
        LOL.pass();
        return soon("https://api.adsb.lol/v2/hex/" + hexes);
    }

    /**
     * Every aircraft with one of these callsigns or tail numbers, for a search. kind: "callsign" or "registration". Both
     * services take them all in one request, but refuse now and then. Somebody is waiting, so each is tried twice.
     */
    static byte[] find(String kind, java.util.List<String> names) throws IOException {
        String path = kind + "/" + android.text.TextUtils.join(",", names);
        for (int attempt = 0; ; attempt++) {
            if (attempt == 2) SystemClock.sleep(2000);
            boolean first = attempt % 2 == 0;
            (first ? FI : LOL).pass();
            try {
                return soon((first ? "https://opendata.adsb.fi/api/v2/" : "https://api.adsb.lol/v2/") + path);
            } catch (IOException e) {
                android.util.Log.i("FlightFrame", "search: " + e.getMessage());
                if (first && e instanceof HttpError && ((HttpError) e).code == 429) TURNS.slower();
                if (attempt == 3) throw e;
            }
        }
    }

    /**
     * One more circle of a wide view. Only from adsb.fi, and never at the cost of the main requests: when refused it
     * just throws, and the caller waits.
     */
    static byte[] sweep(double lat, double lon) throws IOException {
        if (FI.resting() || waiting()) throw new IOException("adsb.fi is resting");
        FI.pass();
        try {
            return get(String.format(java.util.Locale.US, "https://opendata.adsb.fi/api/v3/lat/%.3f/lon/%.3f/dist/250", lat, lon));
        } catch (HttpError e) {
            if (e.code == 429) TURNS.slower();
            throw e;
        }
    }

    interface Wanted { boolean still(); }

    /** A finished day of one aircraft, for the flight log. In line with the paths that are on the screen, and tried only once. */
    static String day(String url) throws IOException {
        GLOBE.pass();
        return new String(get(url, "https://globe.adsb.fi/", 8000, 15000, DAY_BYTES), "UTF-8");
    }

    /** A path file from adsb.fi's map. Tries again a few times, since it is only asked for once per flight. */
    static byte[] trace(String url, Wanted wanted) throws IOException {
        for (int attempt = 0; ; attempt++) {
            if (!wanted.still()) throw new IOException("no longer wanted");
            GLOBE.pass();
            try {
                return get(url, "https://globe.adsb.fi/");
            } catch (IOException e) {
                if (attempt == 3 || (e instanceof HttpError && ((HttpError) e).code == 404)) throw e;
                SystemClock.sleep(3000L << attempt);
            }
        }
    }

    private Net() {}
}
