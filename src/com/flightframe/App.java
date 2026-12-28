package com.flightframe;

import android.app.Application;

/** Runs before anything else, so a version that can't even open the map is still caught. Keep it small. */
public final class App extends Application {
    // Room on the graphics chip for pictures, in MB. Android 6 gives 24, but where day meets night the map needs both
    // of its pictures, and would send them over again for every frame. Read once, before the first drawing.
    private static final String ROOM = "ro.hwui.texture_cache_size";

    @Override public void onCreate() {
        super.onCreate();
        if (android.os.Build.VERSION.SDK_INT < 24 && Props.get(ROOM).isEmpty()) Props.set(ROOM, "56");  // Lasts until a restart.
        try {
            Updates.guard(this);
        } catch (RuntimeException e) {
            android.util.Log.w("FlightFrame", "update guard", e);
        }
    }
}
