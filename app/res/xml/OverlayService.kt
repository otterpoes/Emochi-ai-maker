package com.example.emochiaimaker // <-- match your package name

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

class OverlayService : Service() {

    companion object {
        const val ACTION_STOP = "com.example.emochiaimaker.STOP_OVERLAY"
        const val ACTION_OPEN_MAKER = "com.example.emochiaimaker.OPEN_MAKER"
        private const val CHANNEL_ID = "emochi_overlay_channel"
        private const val NOTIF_ID = 1001
        var isRunning = false
            private set
    }

    private lateinit var overlay: OverlayController

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        overlay = OverlayController(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }

        if (intent?.action == ACTION_OPEN_MAKER) {
            overlay.openTakeoverScreen()
        } else {
            overlay.showFloatingPill()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        overlay.hideAll()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Emochi AI Overlay",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val stopPending = PendingIntent.getService(
            this, 0,
            Intent(this, OverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val openPending = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setContentTitle("Emochi AI Maker Active")
            .setContentText("Tap ✨ AI Maker over Emochi or on your keyboard")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentIntent(openPending)
            .addAction(Notification.Action.Builder(null, "Stop Overlay", stopPending).build())
            .build()
    }
}
