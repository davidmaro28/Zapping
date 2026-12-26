package com.example.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Lightweight foreground mediaPlayback service that holds a partial CPU WakeLock and displays
 * playback controls while an official web-TV channel plays, helping keep audio alive when the
 * user switches apps or locks the screen.
 */
class WebTvKeepAliveService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                WebTvPlayerHolder.stopAndClose(this)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_MUTE -> {
                WebTvPlayerHolder.toggleMute()
                val current = WebTvPlayerHolder.state.value
                val name = current.activeChannel?.name ?: getString(R.string.app_name)
                showForegroundNotification(name, current.isMuted)
                return START_NOT_STICKY
            }
            else -> {
                val channelName = intent?.getStringExtra(EXTRA_CHANNEL_NAME)
                    ?: WebTvPlayerHolder.state.value.activeChannel?.name
                    ?: getString(R.string.tv_title)
                val muted = intent?.getBooleanExtra(EXTRA_IS_MUTED, false) ?: false
                acquireWakeLock()
                showForegroundNotification(channelName, muted)
                return START_NOT_STICKY
            }
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Zapping:WebTvKeepAlive").apply {
            setReferenceCounted(false)
            runCatching { acquire(4 * 60 * 60 * 1000L) }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                runCatching { it.release() }
            }
        }
        wakeLock = null
    }

    private fun showForegroundNotification(channelName: String, isMuted: Boolean) {
        val notification = buildNotification(channelName, isMuted)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildNotification(channelName: String, isMuted: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val muteIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WebTvKeepAliveService::class.java).apply { action = ACTION_TOGGLE_MUTE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, WebTvKeepAliveService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val muteLabel = if (isMuted) getString(R.string.tv_unmute) else getString(R.string.tv_mute)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_car_radio_notification)
            .setContentTitle(channelName)
            .setContentText("En directo · reproducción en segundo plano")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)
            .addAction(0, muteLabel, muteIntent)
            .addAction(0, getString(R.string.radio_stop), stopIntent)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "TV en segundo plano",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Mantiene la reproducción de canales web con la pantalla bloqueada"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        WebTvPlayerHolder.stopAndClose(this)
        releaseWakeLock()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "zapping_web_tv_playback"
        private const val NOTIFICATION_ID = 4207
        private const val EXTRA_CHANNEL_NAME = "channel_name"
        private const val EXTRA_IS_MUTED = "is_muted"
        private const val ACTION_STOP = "zapping_web_tv_stop"
        private const val ACTION_TOGGLE_MUTE = "zapping_web_tv_toggle_mute"

        fun start(context: Context, channelName: String, isMuted: Boolean) {
            val intent = Intent(context, WebTvKeepAliveService::class.java).apply {
                putExtra(EXTRA_CHANNEL_NAME, channelName)
                putExtra(EXTRA_IS_MUTED, isMuted)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, WebTvKeepAliveService::class.java))
            }
        }
    }
}
