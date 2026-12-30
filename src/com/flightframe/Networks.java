package com.flightframe;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.ScanResult;
import android.net.wifi.SupplicantState;
import android.net.wifi.WifiConfiguration;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The Wi-Fi networks around, for the settings page, and joining and forgetting them. Works while the page is open. All of it
 * is on a thread of its own, because Android's Wi-Fi service can take seconds to answer. As the device owner (setup.ps1)
 * the app may change every network; otherwise only those it added itself.
 */
@SuppressWarnings("deprecation") final class Networks {
    static final int OPEN = 0, WEP = 1, WPA = 2, COMPANY = 3, TOO_NEW = 4;  // How a network is locked.
    static final int ONLINE = 0, NO_INTERNET = 1, WRONG = 2, FAILED = 3, REFUSED = 4;  // How joining went.

    interface Listener {
        /** listed: whether Android lets the app see the networks around. */
        void onNetworks(List<Spot> all, boolean listed);
        void onJoined(Spot s, int how);
    }

    interface Forgot { void run(boolean gone); }

    /** One network, however many access points it has. */
    static final class Spot {
        final String name;
        final int lock;
        int bars = -1;  // 0 to 4, or -1 when it can't be heard.
        boolean saved, connected, online;
        Spot(String name, int lock) { this.name = name; this.lock = lock; }

        @Override public String toString() { return name + "|" + lock + "|" + bars + "|" + saved + connected + online; }
    }

    private static final class Attempt {
        Spot spot;
        int id;
        boolean added;
        long at = SystemClock.elapsedRealtime(), errorAt, connectedAt;
        int errors;
    }

    private static final long LOOK_MS = 1500, SCAN_MS = 10000, JOIN_MS = 40000, CHECK_MS = 15000, SURE_MS = 10000;
    private final Context context;
    private final WifiManager wifi;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "wifi"));
    private final BroadcastReceiver errors;
    private volatile Attempt attempt;
    private static final java.util.concurrent.atomic.AtomicInteger trying = new java.util.concurrent.atomic.AtomicInteger();  // How many are being joined, in all pages.
    private volatile boolean closed;
    private long scannedAt = -SCAN_MS;
    private boolean location;  // Turned on here, to be turned off again.

    Networks(Activity activity, Listener listener) {
        context = activity.getApplicationContext();
        this.listener = listener;
        wifi = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
        errors = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                Attempt a = attempt;
                if (a == null || isInitialStickyBroadcast() || !i.hasExtra(WifiManager.EXTRA_SUPPLICANT_ERROR)) return;
                a.errors++;
                a.errorAt = SystemClock.elapsedRealtime();
            }
        };
        context.registerReceiver(errors, new IntentFilter(WifiManager.SUPPLICANT_STATE_CHANGED_ACTION));
        if (!Admin.owner(context) && !allowed()) activity.requestPermissions(new String[] {android.Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        worker.execute(this::prepare);
        worker.scheduleWithFixedDelay(this::look, 0, LOOK_MS, TimeUnit.MILLISECONDS);
    }

    /** One still being joined is seen through first. */
    void close() { closed = true; }

    private boolean allowed() { return context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED; }

    private boolean located() { return Settings.Secure.getInt(context.getContentResolver(), Settings.Secure.LOCATION_MODE, 0) != 0; }

    /** Android 6 shows the networks around only to apps that may know the location, and only while location is on. */
    private void prepare() {
        try {
            if (Admin.owner(context)) {
                DevicePolicyManager d = (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
                ComponentName us = new ComponentName(context, Admin.class);
                if (!allowed()) d.setPermissionGrantState(us, context.getPackageName(), android.Manifest.permission.ACCESS_COARSE_LOCATION, DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED);
                locate();
            }
            if (!wifi.isWifiEnabled()) wifi.setWifiEnabled(true);
        } catch (RuntimeException e) {
            Log.w("FlightFrame", "wifi: " + e);
        }
    }

    /** Also later on: a page that was just closed may turn it off again. */
    private void locate() {
        if (located()) return;
        ((DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE))
                .setSecureSetting(new ComponentName(context, Admin.class), Settings.Secure.LOCATION_MODE, String.valueOf(Settings.Secure.LOCATION_MODE_SENSORS_ONLY));
        location = true;
    }

    private void finish() {
        worker.shutdown();
        try {
            context.unregisterReceiver(errors);
            if (location) ((DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE))
                    .setSecureSetting(new ComponentName(context, Admin.class), Settings.Secure.LOCATION_MODE, String.valueOf(Settings.Secure.LOCATION_MODE_OFF));
        } catch (RuntimeException e) {
            Log.w("FlightFrame", "wifi: " + e);
        }
    }

    /** Anything thrown here would end the looking for good. */
    private void look() {
        try {
            if (attempt != null) follow();
            if (closed) { if (attempt == null) finish(); return; }
            if (Admin.owner(context)) locate();
            long now = SystemClock.elapsedRealtime();
            if (attempt == null && now - scannedAt >= SCAN_MS) { scannedAt = now; wifi.startScan(); }
            final boolean listed = allowed() && located();
            List<ScanResult> heard = listed ? wifi.getScanResults() : null;
            final List<Spot> all = merge(heard, wifi.getConfiguredNetworks(), wifi.getConnectionInfo(), Wifi.online(context));
            main.post(() -> { if (!closed) listener.onNetworks(all, listed); });
        } catch (RuntimeException e) {
            Log.w("FlightFrame", "wifi: " + e);
            Attempt a = attempt;
            if (a != null && SystemClock.elapsedRealtime() - a.at > JOIN_MS + CHECK_MS) give(a);
        }
    }

    /** What the frame hears and what it has saved, as one list: the connected one first, then by strength. */
    static List<Spot> merge(List<ScanResult> heard, List<WifiConfiguration> saved, WifiInfo now, boolean online) {
        Map<String, Spot> all = new HashMap<>();
        if (heard != null) for (ScanResult r : heard) {
            if (r.SSID == null || r.SSID.isEmpty() || r.SSID.charAt(0) == 0) continue;  // Hidden.
            Spot s = spot(all, r.SSID, lock(r.capabilities));
            s.bars = Math.max(s.bars, WifiManager.calculateSignalLevel(r.level, 5));
        }
        if (saved != null) for (WifiConfiguration c : saved) {
            if (c.SSID == null) continue;
            Spot s = spot(all, plain(c.SSID), lock(c));
            s.saved = true;
            if (now != null && c.networkId == now.getNetworkId() && joined(now)) { s.connected = true; s.online = online; }
        }
        List<Spot> out = new ArrayList<>(all.values());
        Collections.sort(out, (a, b) -> a.connected != b.connected ? a.connected ? -1 : 1 : a.bars != b.bars ? b.bars - a.bars : a.name.compareToIgnoreCase(b.name));
        return out;
    }

    private static Spot spot(Map<String, Spot> all, String name, int lock) {
        Spot s = all.get(lock + name);
        if (s == null) all.put(lock + name, s = new Spot(name, lock));
        return s;
    }

    private static boolean joined(WifiInfo i) { return i.getSupplicantState() == SupplicantState.COMPLETED && i.getIpAddress() != 0; }

    /** From what an access point says it can do. One with both WPA2 and WPA3 also says PSK. */
    static int lock(String can) {
        if (can == null) return OPEN;
        if (can.contains("PSK")) return WPA;
        if (can.contains("EAP")) return COMPANY;
        if (can.contains("WEP")) return WEP;
        return can.contains("WPA") || can.contains("RSN") || can.contains("SAE") || can.contains("OWE") ? TOO_NEW : OPEN;
    }

    private static int lock(WifiConfiguration c) {
        if (c.allowedKeyManagement.get(WifiConfiguration.KeyMgmt.WPA_PSK)) return WPA;
        if (c.allowedKeyManagement.get(WifiConfiguration.KeyMgmt.WPA_EAP) || c.allowedKeyManagement.get(WifiConfiguration.KeyMgmt.IEEE8021X)) return COMPANY;
        if (!c.allowedKeyManagement.isEmpty() && !c.allowedKeyManagement.get(WifiConfiguration.KeyMgmt.NONE)) return WPA;  // WPA2 only, on some versions.
        return c.wepKeys != null && c.wepKeys[0] != null ? WEP : OPEN;
    }

    private static String plain(String s) { return s.length() > 1 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1, s.length() - 1) : s; }

    /** What is wrong with a password before it is even tried, or null. */
    static String problem(int lock, String password) {
        int n = password.length();
        if (lock == WPA && (n < 8 || n == 64 && !hex(password) || n > 64)) return "Wi-Fi passwords are 8 to 63 characters long.";
        if (lock == WEP && n != 5 && n != 13 && !(hex(password) && (n == 10 || n == 26))) return "This network's password is 5 or 13 characters long, or 10 or 26 if it only uses 0 to 9 and A to F.";
        return null;
    }

    private static boolean hex(String s) { return s.matches("[0-9A-Fa-f]+"); }

    static WifiConfiguration config(Spot s, String password) {
        WifiConfiguration c = new WifiConfiguration();
        c.SSID = '"' + s.name + '"';
        c.hiddenSSID = s.bars < 0;
        if (s.lock == WPA) {
            c.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.WPA_PSK);
            c.preSharedKey = password.length() == 64 ? password : '"' + password + '"';
        } else {
            c.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);
            if (s.lock == WEP) {
                c.allowedAuthAlgorithms.set(WifiConfiguration.AuthAlgorithm.OPEN);
                c.allowedAuthAlgorithms.set(WifiConfiguration.AuthAlgorithm.SHARED);
                c.wepKeys[0] = password.length() == 5 || password.length() == 13 ? '"' + password + '"' : password;
                c.wepTxKeyIndex = 0;
            }
        }
        return c;
    }

    /** password: null for an open network, or for one saved with its password. */
    void join(final Spot s, final String password) {
        worker.execute(() -> {
            try {
                begin(s, password);
            } catch (RuntimeException e) {
                Log.w("FlightFrame", "wifi: " + e);
                Attempt a = attempt != null ? attempt : new Attempt();
                a.spot = s;
                give(a);
            }
        });
    }

    private void begin(Spot s, String password) {
        Attempt a = new Attempt(), before = attempt;
        set(null);
        if (before != null && before.added && before.connectedAt == 0) wifi.removeNetwork(before.id);  // Given up for this one.
        a.spot = s;
        a.id = -1;
        for (WifiConfiguration c : saved()) if (same(c, s)) {
            if (password == null) a.id = c.networkId;
            else if (!wifi.removeNetwork(c.networkId)) { restore(wifi); tell(s, REFUSED); return; }  // Its new password can't be put in its place.
        }
        if (a.id < 0) {
            if (password == null && s.lock != OPEN) { restore(wifi); tell(s, WRONG); return; }  // Forgotten meanwhile.
            a.id = wifi.addNetwork(config(s, password));
            a.added = true;
        }
        if (a.id < 0) { restore(wifi); tell(s, FAILED); return; }
        WifiInfo now = wifi.getConnectionInfo();
        set(a);
        if (now != null && now.getNetworkId() == a.id && joined(now)) return;
        wifi.disconnect();
        boolean ok = wifi.enableNetwork(a.id, true);
        wifi.reconnect();
        if (!ok) end(a, FAILED);
    }

    /** How the joining is going. */
    private void follow() {
        Attempt a = attempt;
        long now = SystemClock.elapsedRealtime();
        WifiInfo i = wifi.getConnectionInfo();
        if (i != null && i.getNetworkId() == a.id && joined(i)) {
            if (a.connectedAt == 0) {
                a.connectedAt = now;
                others(wifi);
                wifi.saveConfiguration();
            }
            if (Wifi.online(context)) end(a, ONLINE); else if (now - a.connectedAt > CHECK_MS) end(a, NO_INTERNET);
        } else if (a.connectedAt != 0) {  // It dropped. The password was right, so the network stays, and Android joins it again.
            if (now - a.connectedAt > CHECK_MS) end(a, NO_INTERNET);
        } else if ((a.errors > 1 || a.errors == 1 && now - a.errorAt > SURE_MS)) end(a, WRONG);  // One can be bad reception.
        else if (now - a.at > JOIN_MS) end(a, FAILED);
    }

    private void end(Attempt a, int how) {
        if (how == WRONG || how == FAILED) {
            if (a.added) wifi.removeNetwork(a.id);
            restore(wifi);
        }
        set(null);
        tell(a.spot, how);
    }

    /** After an error that keeps coming. */
    private void give(Attempt a) {
        set(null);
        try { restore(wifi); } catch (RuntimeException e) { Log.w("FlightFrame", "wifi: " + e); }
        tell(a.spot, a.connectedAt != 0 ? NO_INTERNET : FAILED);
    }

    private void set(Attempt a) {
        synchronized (trying) { trying.addAndGet((a != null ? 1 : 0) - (attempt != null ? 1 : 0)); }  // Waits for a rescue to be over.
        attempt = a;
    }

    /** Choosing one network switches the others off, and they would stay off. */
    private static void others(WifiManager w) { for (WifiConfiguration c : saved(w)) w.enableNetwork(c.networkId, false); }

    /** Back to the network it was on. */
    private static void restore(WifiManager w) {
        others(w);
        w.saveConfiguration();
        w.reconnect();
    }

    private static final long LOST_MS = 3 * 60000;
    private static long lostAt = -1;
    private static boolean rescued;  // Already in this time without Wi-Fi, and written down.

    /**
     * Called every minute. If the app was stopped while it was joining a network, the others are still switched off. So
     * without Wi-Fi for some minutes they are switched on again. Harmless when the router is simply off.
     */
    static void rescue(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (trying.get() > 0 || Wifi.connected(c)) { lostAt = -1; rescued = false; return; }
        if (lostAt < 0) lostAt = now;
        if (now - lostAt < LOST_MS) return;
        lostAt = now;
        final boolean first = !rescued;
        rescued = true;
        final WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        new Thread(() -> {
            try {
                synchronized (trying) {
                    if (trying.get() > 0 || !w.isWifiEnabled()) return;
                    Log.i("FlightFrame", "no wifi: all saved networks on");
                    others(w);
                    if (first) w.saveConfiguration();  // Once is enough: the router may be off for days.
                    w.reconnect();
                }
            } catch (RuntimeException e) {
                Log.w("FlightFrame", "wifi: " + e);
            }
        }, "wifi rescue").start();
    }

    private void tell(Spot s, int how) {
        Log.i("FlightFrame", "wifi: " + new String[] {"joined", "joined, no internet", "wrong password", "could not join", "not allowed"}[how]);
        main.post(() -> { if (!closed) listener.onJoined(s, how); });
    }

    private List<WifiConfiguration> saved() { return saved(wifi); }

    private static List<WifiConfiguration> saved(WifiManager w) {
        List<WifiConfiguration> all = w.getConfiguredNetworks();
        return all == null ? Collections.<WifiConfiguration>emptyList() : all;
    }

    private static boolean same(WifiConfiguration c, Spot s) { return c.SSID != null && plain(c.SSID).equals(s.name) && lock(c) == s.lock; }

    /** then gets whether it is gone. */
    void forget(final Spot s, final Forgot then) {
        worker.execute(() -> {
            boolean gone = true;
            try {
                for (WifiConfiguration c : saved()) if (same(c, s)) gone &= wifi.removeNetwork(c.networkId);
                wifi.saveConfiguration();
            } catch (RuntimeException e) {
                Log.w("FlightFrame", "wifi: " + e);
                gone = false;
            }
            final boolean done = gone;
            main.post(() -> { if (!closed) then.run(done); });
        });
    }

    interface Kept { void run(int networks); }

    /** For a frame that is given away. then gets how many Android didn't let go of. */
    static void forgetAll(Context c, final Kept then) {
        final WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        new Thread(() -> {
            int kept = 0;
            try {
                for (WifiConfiguration n : saved(w)) if (!w.removeNetwork(n.networkId)) kept++;
                w.saveConfiguration();
            } catch (RuntimeException e) {
                Log.w("FlightFrame", "wifi: " + e);
                kept++;
            }
            final int stay = kept;
            new Handler(Looper.getMainLooper()).post(() -> then.run(stay));
        }, "forget wifi").start();
    }
}
