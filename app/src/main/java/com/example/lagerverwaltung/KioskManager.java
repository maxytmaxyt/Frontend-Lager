package com.example.lagerverwaltung;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

public class KioskManager {

    public static void checkPermissions(Activity activity) {
        if (!Settings.canDrawOverlays(activity)) {
            activity.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, 
                    Uri.parse("package:" + activity.getPackageName())));
        }
    }

    public static void setupKioskMode(Activity activity) {
        DevicePolicyManager dpm = (DevicePolicyManager) activity.getSystemService(Context.DEVICE_POLICY_SERVICE);
        ComponentName admin = new ComponentName(activity, MyDeviceAdminReceiver.class);
        if (dpm.isDeviceOwnerApp(activity.getPackageName())) {
            dpm.setLockTaskPackages(admin, new String[]{activity.getPackageName(), "com.termux"});
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE);
            }
            activity.startLockTask();
        }
    }

    public static void checkAndConnectWifi(Context context) {
        android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (!wm.isWifiEnabled()) wm.setWifiEnabled(true);
        android.net.wifi.WifiInfo info = wm.getConnectionInfo();
        if (!info.getSSID().replace("\"", "").equals(LagerConfig.TARGET_SSID)) {
            wm.startScan();
        }
    }
}
