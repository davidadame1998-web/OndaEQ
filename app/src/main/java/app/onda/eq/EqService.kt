package app.onda.eq

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/** Mantiene vivo el proceso mientras el ecualizador está encendido. */
class EqService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val refresh = Runnable { EqEngine.refreshGlobal() }
    private val playbackCb = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            handler.removeCallbacks(refresh)
            handler.postDelayed(refresh, 400)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        EqEngine.init(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notif_text))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        // "Mantener global": reconecta el efecto cuando empieza o cambia la reproducción
        getSystemService(AudioManager::class.java).registerAudioPlaybackCallback(playbackCb, handler)
    }

    override fun onDestroy() {
        handler.removeCallbacks(refresh)
        try {
            getSystemService(AudioManager::class.java).unregisterAudioPlaybackCallback(playbackCb)
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        EqEngine.ensureGlobal()
        return START_STICKY
    }

    companion object {
        private const val CHANNEL = "onda_eq"

        fun start(ctx: Context) {
            try { ctx.startForegroundService(Intent(ctx, EqService::class.java)) } catch (_: Throwable) {}
        }

        fun stop(ctx: Context) {
            try { ctx.stopService(Intent(ctx, EqService::class.java)) } catch (_: Throwable) {}
        }
    }
}
