package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

class V2RayService : Service() {

    private val binder = LocalBinder()
    private val notificationId = 10808
    private val channelId = "v2ray_passport_channel"

    inner class LocalBinder : Binder() {
        fun getService(): V2RayService = this@V2RayService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val serverName = intent?.getStringExtra(EXTRA_SERVER_NAME) ?: "Proxy Active"
        val statusText = intent?.getStringExtra(EXTRA_STATUS_TEXT) ?: "SOCKS5: 127.0.0.1:10808"
        startForeground(notificationId, buildNotification(serverName, statusText))
        return START_STICKY
    }

    fun updateNotification(serverName: String, speedText: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(notificationId, buildNotification(serverName, speedText))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "V2Ray Passport Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background proxy service for BlackBerry Passport"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, content: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("V2Ray Passport: $title")
            .setContentText(content)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val EXTRA_SERVER_NAME = "extra_server_name"
        const val EXTRA_STATUS_TEXT = "extra_status_text"

        fun start(context: Context, serverName: String, statusText: String) {
            val intent = Intent(context, V2RayService::class.java).apply {
                putExtra(EXTRA_SERVER_NAME, serverName)
                putExtra(EXTRA_STATUS_TEXT, statusText)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, V2RayService::class.java)
            context.stopService(intent)
        }
    }
}
