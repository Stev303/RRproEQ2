package com.rrpro.eq.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.rrpro.eq.R

/**
 * Foreground service tipe mediaProcessing: menjaga graph DSP tetap berjalan
 * saat UI di background. Engine sendiri dikelola oleh Application container;
 * service ini hanya menjaga proses tidak di-kill dan menampilkan status bypass.
 */
class AudioForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "rrproeq_audio"
        const val NOTIF_ID = 4101
        const val ACTION_START = "com.rrpro.eq.action.START"
        const val ACTION_STOP = "com.rrpro.eq.action.STOP"
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            else -> {
                val notification = buildNotification()
                if (Build.VERSION.SDK_INT >= 34) {
                    startForeground(NOTIF_ID, notification,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING)
                } else {
                    startForeground(NOTIF_ID, notification)
                }
            }
        }
        return START_STICKY
    }

    private fun buildNotification(): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Rr Pro EQ")
            .setContentText("DSP engine berjalan — engine aktif di latar belakang")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID, "Rr Pro EQ DSP", NotificationManager.IMPORTANCE_LOW
        ).apply { description = "Menjaga audio engine tetap berjalan" }
        nm.createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
