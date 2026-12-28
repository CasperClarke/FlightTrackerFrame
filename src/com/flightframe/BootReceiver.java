package com.flightframe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Opens the map when the frame starts, and again after the app is updated. */
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        android.util.Log.i("FlightFrame", "starting after " + intent.getAction());
        context.startActivity(MainActivity.opener(context));
    }
}
