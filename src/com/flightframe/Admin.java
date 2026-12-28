package com.flightframe;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;

/** Lets setup.ps1 make the app the frame's "device owner", which Android allows to install updates without a tap. */
public final class Admin extends DeviceAdminReceiver {
    static boolean owner(Context c) {
        DevicePolicyManager d = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
        return d != null && d.isDeviceOwnerApp(c.getPackageName());
    }

    /** Gives that up again. Until then Android refuses to remove the app. */
    @SuppressWarnings("deprecation") static void release(Context c) {
        if (!owner(c)) return;
        DevicePolicyManager d = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
        d.clearDeviceOwnerApp(c.getPackageName());
        ComponentName us = new ComponentName(c, Admin.class);
        if (d.isAdminActive(us)) d.removeActiveAdmin(us);
    }
}
