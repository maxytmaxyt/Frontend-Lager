package de.smartlager.app.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import de.smartlager.app.network.server.JavaApiServer;

public class LagerService extends Service {
    private PowerManager.WakeLock wakeLock;

    @Override
    public void onCreate() {
        super.onCreate();
        
        // Background initialization for non-UI critical components
        new Thread(() -> {
            acquireWakeLock();
            JavaApiServer.start(LagerService.this);
        }).start();

        startForegroundIfNeeded();
    }

    private void startForegroundIfNeeded() {
        String channelId = "lager_service_channel";
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel chan = new NotificationChannel(channelId, "SmartLager Service", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(chan);
        }
        Notification notification = new NotificationCompat.Builder(this, channelId)
            .setContentTitle("SmartLager Backend")
            .setContentText("Lokaler API-Server aktiv (Port 5000)")
            .setSmallIcon(de.smartlager.app.R.drawable.ic_logo_box)
            .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, notification);
        }
    }

    private void acquireWakeLock() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm == null) return;
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SmartLager:LagerService");
        if (wakeLock != null) {
            wakeLock.acquire(10 * 60 * 1000L);
        }
    }

    @Override
    public void onDestroy() {
        JavaApiServer.stop();
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
