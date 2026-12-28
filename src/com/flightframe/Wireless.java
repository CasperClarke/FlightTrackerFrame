package com.flightframe;

import android.os.SystemClock;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;

/**
 * Debugging over Wi-Fi, for older Android that has no switch of its own. Only computers already approved on the frame get
 * in, but nothing sent is encrypted, so it goes off after an hour. Both properties are forgotten at a restart.
 */
final class Wireless {
    private static final int PORT = 5555;
    private static final long HOUR = 60 * 60000;
    private static final String AT = "service.adb.tcp.port", UNTIL = "service.flightframe.until";

    static boolean on() { return Props.number(AT) > 0; }

    /** Changes it and says whether that worked. Takes a fraction of a second. */
    static boolean set(boolean on) {
        if (on == on()) return true;
        Props.set(UNTIL, on ? String.valueOf(SystemClock.elapsedRealtime() + HOUR) : "0");
        Props.set(AT, on ? String.valueOf(PORT) : "0");
        if (on() != on) return false;
        Props.set("ctl.restart", "adbd");
        android.util.Log.i("FlightFrame", "wireless debugging " + (on ? "on" : "off"));
        return true;
    }

    /** Called every minute. One turned on from a computer has no end time, and is left alone. */
    static void tick() {
        long until = Props.number(UNTIL);
        if (until > 0 && on() && SystemClock.elapsedRealtime() >= until) new Thread(() -> set(false), "wireless").start();
    }

    /** Where to connect and for how long, for the settings page. */
    static String detail() {
        if (!on()) return "Lets an approved computer connect for an hour";
        String ip = address();
        long until = Props.number(UNTIL), left = until - SystemClock.elapsedRealtime();
        return (ip == null ? "No Wi-Fi" : ip + ":" + Props.number(AT)) + (until > 0 ? ", off in " + Math.max(1, (left + 59999) / 60000) + " min" : ", on until a restart");
    }

    private static String address() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address) return a.getHostAddress();
            }
        } catch (java.io.IOException | RuntimeException e) {
            android.util.Log.w("FlightFrame", "address: " + e);
        }
        return null;
    }

    private Wireless() {}
}
