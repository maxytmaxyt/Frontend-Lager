package com.example.lagerverwaltung.utils;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import com.example.lagerverwaltung.receiver.MyDeviceAdminReceiver;

public class KioskManager {

    public static void setupKioskMode(Activity activity) {
        DevicePolicyManager dpm = (DevicePolicyManager) activity.getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName adminName = new ComponentName(activity, MyDeviceAdminReceiver.class);

        if (dpm.isDeviceOwnerApp(activity.getPackageName())) {
            String[] packages = {activity.getPackageName()};
            dpm.setLockTaskPackages(adminName, packages);
            activity.runOnUiThread(activity::startLockTask);
        }
    }
}
