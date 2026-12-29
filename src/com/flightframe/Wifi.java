package com.flightframe;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.util.Log;

/**
 * Keeps an older frame's Wi-Fi steady. While connected, Android 6 looks for a better access point every 20 seconds, and on
 * a cheap Wi-Fi chip everything else waits for that, up to 3 seconds each time. A frame on a wall has nowhere to roam to.
 * It still looks for networks when it has none.
 */
final class Wifi {
    /** Android forgets this at a restart, and might when Wi-Fi is turned off and on, so it is said again now and then. */
    @SuppressWarnings("deprecation") static void steady(Context c) {
        if (Build.VERSION.SDK_INT > 23) return;
        try {
            WifiManager w = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            WifiManager.class.getMethod("enableAutoJoinWhenAssociated", boolean.class).invoke(w, false);
        } catch (ReflectiveOperationException | RuntimeException e) {
            Log.i("FlightFrame", "wifi scans stay on: " + e);
        }
    }

    /** Whether it is on a network at all, with or without internet. */
    @SuppressWarnings("deprecation") static boolean connected(Context c) {
        android.net.NetworkInfo i = ((ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
        return i != null && i.isConnected();
    }

    /** Whether Android has reached the internet over it. Hotel networks with a page to sign in on don't count. */
    static boolean online(Context c) {
        ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
        android.net.NetworkCapabilities can = m.getActiveNetwork() == null ? null : m.getNetworkCapabilities(m.getActiveNetwork());
        return can != null && can.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private Wifi() {}
}
