package com.flightframe;

import android.util.Log;
import java.io.IOException;

/** Android's system properties. Some older frames let any app change them; the caller has to look whether it worked. */
final class Props {
    static String get(String name) {
        try {
            String s = (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class).invoke(null, name);
            return s == null ? "" : s.trim();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "";
        }
    }

    static long number(String name) {
        try { return Long.parseLong(get(name)); } catch (NumberFormatException e) { return 0; }
    }

    static void set(String name, String value) {
        try {
            new ProcessBuilder("/system/bin/setprop", name, value).redirectErrorStream(true).start().waitFor();
        } catch (IOException e) {
            Log.w("FlightFrame", "setprop: " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private Props() {}
}
