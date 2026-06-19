package com.example.lagerverwaltung.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class PythonService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    override fun onCreate() {
        super.onCreate()
        startForegroundIfNeeded()
        acquireWakeLock()

        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(this))
        }

        scope.launch {
            try {
                val py = Python.getInstance()
                val runner = py.getModule("runner")
                runner.callAttr("start")
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun startForegroundIfNeeded() {
        val channelId = "python_service_channel"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val chan = NotificationChannel(channelId, "Python Service", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannel(chan)
        }
        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Python Backend")
            .setContentText("Backend läuft im Hintergrund")
            .setSmallIcon(android.R.drawable.stat_notify_more)
            .build()
        startForeground(1, notification)
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Lager:PythonService")
        wakeLock?.acquire(10 * 60 * 1000L /* 10 minutes fallback */)
    }

    override fun onDestroy() {
        super.onDestroy()
        wakeLock?.let {
            if (it.isHeld) it.release()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
