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
 * Foreground mediaPlayback service holding a partial CPU WakeLock and playback notification
 * so the in-app YouTube player continues playing seamlessly when switching apps or locking the screen.
 */
class YouTubeKeepAliveService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                YouTubePlayerHolder.stopAndClose(this)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PLAY -> {
                YouTubePlayerHolder.togglePlayPause()
                val current = YouTubePlayerHolder.state.value
                showForegroundNotification(
                    title = current.activeArticle?.title ?: "YouTube",
                    channel = current.activeArticle?.sourceName ?: getString(R.string.app_name),
                    isPlaying = current.isPlaying,
                    isMuted = current.isMuted
                )
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_MUTE -> {
                YouTubePlayerHolder.toggleMute()
                val current = YouTubePlayerHolder.state.value
                showForegroundNotification(
                    title = current.activeArticle?.title ?: "YouTube",
                    channel = current.activeArticle?.sourceName ?: getString(R.string.app_name),
                    isPlaying = current.isPlaying,
                    isMuted = current.isMuted
                )
                return START_NOT_STICKY
            }
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE)
                    ?: YouTubePlayerHolder.state.value.activeArticle?.title
                    ?: "YouTube"
                val channel = intent?.getStringExtra(EXTRA_CHANNEL)
                    ?: YouTubePlayerHolder.state.value.activeArticle?.sourceName
                    ?: getString(R.string.app_name)
                val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true
                val isMuted = intent?.getBooleanExtra(EXTRA_IS_MUTED, false) ?: false
                acquireWakeLock()
                showForegroundNotification(title, channel, isPlaying, isMuted)
                return START_NOT_STICKY
            }
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Zapping:YouTubeKeepAlive").apply {
            setReferenceCounted(false)
            runCatching { acquire(4 * 60 * 60 * 1000L) }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) runCatching { it.release() }
        }
        wakeLock = null
    }

    private fun showForegroundNotification(
        title: String,
        channel: String,
        isPlaying: Boolean,
        isMuted: Boolean
    ) {
        val notification = buildNotification(title, channel, isPlaying, isMuted)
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

    private fun buildNotification(
        title: String,
        channel: String,
        isPlaying: Boolean,
        isMuted: Boolean
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val togglePlayIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, YouTubeKeepAliveService::class.java).apply { action = ACTION_TOGGLE_PLAY },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val muteIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, YouTubeKeepAliveService::class.java).apply { action = ACTION_TOGGLE_MUTE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, YouTubeKeepAliveService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val playLabel = if (isPlaying) getString(R.string.radio_pause) else getString(R.string.radio_play)
        val muteLabel = if (isMuted) getString(R.string.tv_unmute) else getString(R.string.tv_mute)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_car_radio_notification)
            .setContentTitle(title)
            .setContentText("$channel · YouTube en segundo plano")
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)
            .addAction(0, playLabel, togglePlayIntent)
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
                    "YouTube en segundo plano",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Mantiene la reproducción de vídeos de YouTube con la pantalla bloqueada"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        YouTubePlayerHolder.stopAndClose(this)
        releaseWakeLock()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "zapping_youtube_playback"
        private const val NOTIFICATION_ID = 4208
        private const val EXTRA_TITLE = "yt_title"
        private const val EXTRA_CHANNEL = "yt_channel"
        private const val EXTRA_IS_PLAYING = "yt_is_playing"
        private const val EXTRA_IS_MUTED = "yt_is_muted"
        private const val ACTION_STOP = "zapping_yt_stop"
        private const val ACTION_TOGGLE_PLAY = "zapping_yt_toggle_play"
        private const val ACTION_TOGGLE_MUTE = "zapping_yt_toggle_mute"

        fun start(
            context: Context,
            title: String,
            channel: String,
            isPlaying: Boolean,
            isMuted: Boolean
        ) {
            val intent = Intent(context, YouTubeKeepAliveService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_CHANNEL, channel)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
                putExtra(EXTRA_IS_MUTED, isMuted)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, YouTubeKeepAliveService::class.java))
            }
        }
    }
}
