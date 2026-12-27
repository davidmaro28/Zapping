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
 * Foreground mediaPlayback service keeping news TTS reading and continuous Feed+YouTube
 * playlist playback alive across app switches and screen lock with a single clean notification.
 */
class FeedPlaybackKeepAliveService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                FeedPlaylistController.stop(this)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PLAY -> {
                FeedPlaylistController.togglePlayPause(this)
                return START_NOT_STICKY
            }
            ACTION_NEXT -> {
                FeedPlaylistController.skipNext()
                return START_NOT_STICKY
            }
            ACTION_PREV -> {
                FeedPlaylistController.skipPrevious()
                return START_NOT_STICKY
            }
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE)
                    ?: FeedPlaylistController.state.value.currentItem?.title
                    ?: "Feed de noticias"
                val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE)
                    ?: "Reproduciendo audio"
                val isPlaying = intent?.getBooleanExtra(EXTRA_IS_PLAYING, true) ?: true
                val showSkip = intent?.getBooleanExtra(EXTRA_SHOW_SKIP, false) ?: false
                acquireWakeLock()
                showForegroundNotification(title, subtitle, isPlaying, showSkip)
                return START_NOT_STICKY
            }
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Zapping:FeedPlaylistKeepAlive").apply {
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
        subtitle: String,
        isPlaying: Boolean,
        showSkip: Boolean
    ) {
        val notification = buildNotification(title, subtitle, isPlaying, showSkip)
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
        subtitle: String,
        isPlaying: Boolean,
        showSkip: Boolean
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val prevIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FeedPlaybackKeepAliveService::class.java).apply { action = ACTION_PREV },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, FeedPlaybackKeepAliveService::class.java).apply { action = ACTION_TOGGLE_PLAY },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val nextIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, FeedPlaybackKeepAliveService::class.java).apply { action = ACTION_NEXT },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            4,
            Intent(this, FeedPlaybackKeepAliveService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val playLabel = if (isPlaying) getString(R.string.radio_pause) else getString(R.string.radio_play)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_car_radio_notification)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)

        if (showSkip) {
            builder.addAction(0, "Anterior", prevIntent)
        }
        builder.addAction(0, playLabel, toggleIntent)
        if (showSkip) {
            builder.addAction(0, "Siguiente", nextIntent)
        }
        builder.addAction(0, getString(R.string.radio_stop), stopIntent)

        return builder.build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Lectura y lista de noticias",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Mantiene la reproducción de noticias narradas y listas con la pantalla bloqueada"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        FeedPlaylistController.stop(this)
        releaseWakeLock()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "zapping_feed_playlist"
        private const val NOTIFICATION_ID = 4209
        private const val EXTRA_TITLE = "feed_title"
        private const val EXTRA_SUBTITLE = "feed_subtitle"
        private const val EXTRA_IS_PLAYING = "feed_is_playing"
        private const val EXTRA_SHOW_SKIP = "feed_show_skip"
        private const val ACTION_STOP = "zapping_feed_stop"
        private const val ACTION_TOGGLE_PLAY = "zapping_feed_toggle_play"
        private const val ACTION_NEXT = "zapping_feed_next"
        private const val ACTION_PREV = "zapping_feed_prev"

        fun start(
            context: Context,
            title: String,
            subtitle: String,
            isPlaying: Boolean,
            showSkipActions: Boolean
        ) {
            val intent = Intent(context, FeedPlaybackKeepAliveService::class.java).apply {
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
                putExtra(EXTRA_SHOW_SKIP, showSkipActions)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, FeedPlaybackKeepAliveService::class.java))
            }
        }
    }
}
