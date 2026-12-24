package com.kevan.runningmetronome

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Icon
import android.os.Build
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Foreground "media playback" service, like a music player: keeps ticking with the screen off,
 * shows lock-screen / quick-settings media controls, and answers headset play/pause buttons.
 * It never takes audio focus, so it plays on top of the user's music instead of pausing it.
 */
class MetronomeService : Service() {
    private var scope: CoroutineScope? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var session: MediaSession? = null
    private var inForeground = false
    private var lastStartId = 0
    private val art: Bitmap by lazy { renderAppIcon() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Metronome.init(this)
        ensureChannel()
        session = MediaSession(this, "RunningMetronome").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = play()
                override fun onPause() = pause()
                override fun onStop() = shutdown()
                override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                    when (action) {
                        ACTION_FASTER -> Metronome.adjustBpm(+5)
                        ACTION_SLOWER -> Metronome.adjustBpm(-5)
                    }
                }
            })
            setSessionActivity(openAppIntent())
            isActive = true
        }
        val nm = getSystemService(NotificationManager::class.java)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main).also { s ->
            s.launch {
                combine(Metronome.settings, Metronome.state) { st, ps -> st.bpm to ps }
                    .distinctUntilChanged()
                    // Holding - / + changes the tempo faster than Android accepts notification
                    // updates; excess ones are dropped, possibly the last. Conflating and then
                    // pausing caps the rate and always posts the latest value.
                    .conflate()
                    .collect { (bpm, ps) ->
                        updateSession(bpm, ps)
                        if (inForeground && ps != PlayState.STOPPED) {
                            nm.notify(NOTIFICATION_ID, buildNotification(bpm, ps))
                        }
                        delay(MIN_UPDATE_INTERVAL_MS)
                    }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        when (intent?.action) {
            ACTION_PLAY -> play()
            ACTION_PAUSE -> pause()
            ACTION_TOGGLE -> if (Metronome.state.value == PlayState.PLAYING) pause() else play()
            ACTION_STOP -> shutdown()
            ACTION_FASTER -> Metronome.adjustBpm(+5)
            ACTION_SLOWER -> Metronome.adjustBpm(-5)
        }
        // A command that arrives while nothing is playing (e.g. a stale notification button).
        if (!inForeground && intent?.action != ACTION_PLAY) stopSelf(startId)
        return START_NOT_STICKY
    }

    private fun play() {
        goForeground()
        if (wakeLock?.isHeld != true) {
            wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RunningMetronome:tick")
                .apply { acquire(6 * 60 * 60 * 1000L) } // safety cap: 6 hours
        }
        Metronome.startEngine()
    }

    /** Pauses but keeps the notification so the run can be resumed, like a music player. */
    private fun pause() {
        Metronome.pauseEngine()
        releaseWakeLock()
    }

    private fun shutdown() {
        Metronome.stopEngine()
        releaseWakeLock()
        if (inForeground) stopForeground(STOP_FOREGROUND_REMOVE)
        inForeground = false
        // Not a bare stopSelf(): that would also cancel a Play that is already queued behind
        // this Stop, and a dropped startForegroundService() call crashes the app.
        stopSelf(lastStartId)
    }

    private fun goForeground() {
        if (inForeground) return
        startForeground(
            NOTIFICATION_ID,
            buildNotification(Metronome.settings.value.bpm, PlayState.PLAYING),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        inForeground = true
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    override fun onDestroy() {
        Metronome.stopEngine()
        releaseWakeLock()
        scope?.cancel()
        session?.release()
        super.onDestroy()
    }

    private fun updateSession(bpm: Int, ps: PlayState) {
        val s = session ?: return
        s.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, "$bpm steps/min")
                .putString(MediaMetadata.METADATA_KEY_ARTIST, paceZone(bpm))
                .putString(MediaMetadata.METADATA_KEY_ALBUM, getString(R.string.app_name))
                .putBitmap(MediaMetadata.METADATA_KEY_ART, art)
                .build()
        )
        val state = when (ps) {
            PlayState.PLAYING -> PlaybackState.STATE_PLAYING
            PlayState.PAUSED -> PlaybackState.STATE_PAUSED
            PlayState.STOPPED -> PlaybackState.STATE_STOPPED
        }
        s.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP
                )
                // On Android 13+ these fill the prev/next slots of the media controls.
                .addCustomAction(
                    PlaybackState.CustomAction.Builder(ACTION_SLOWER, "Slower", R.drawable.ic_remove).build()
                )
                .addCustomAction(
                    PlaybackState.CustomAction.Builder(ACTION_FASTER, "Faster", R.drawable.ic_add).build()
                )
                // Unknown position: a metronome has no track length, so hide the seek bar.
                .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                    if (ps == PlayState.PLAYING) 1f else 0f, SystemClock.elapsedRealtime())
                .build()
        )
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Metronome", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Playback controls while the metronome is running"
                    setShowBadge(false)
                }
            )
        }
    }

    private fun openAppIntent() = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun buildNotification(bpm: Int, ps: PlayState): Notification {
        fun action(icon: Int, label: String, action: String, req: Int) = Notification.Action.Builder(
            Icon.createWithResource(this, icon), label,
            PendingIntent.getService(
                this, req, Intent(this, MetronomeService::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        ).build()

        val playing = ps == PlayState.PLAYING
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_metronome)
            .setLargeIcon(art)
            .setContentTitle("$bpm steps/min")
            .setContentText(if (playing) paceZone(bpm) else "Paused · ${paceZone(bpm)}")
            .setContentIntent(openAppIntent())
            .setDeleteIntent(
                PendingIntent.getService(
                    this, 9, Intent(this, MetronomeService::class.java).setAction(ACTION_STOP),
                    PendingIntent.FLAG_IMMUTABLE,
                )
            )
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .apply {
                if (Build.VERSION.SDK_INT >= 31) {
                    setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                }
            }
            .addAction(action(R.drawable.ic_remove, "Slower", ACTION_SLOWER, 1))
            .addAction(
                if (playing) action(R.drawable.ic_pause, "Pause", ACTION_PAUSE, 2)
                else action(R.drawable.ic_play, "Play", ACTION_PLAY, 2)
            )
            .addAction(action(R.drawable.ic_add, "Faster", ACTION_FASTER, 3))
            .addAction(action(R.drawable.ic_close, "Stop", ACTION_STOP, 4))
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun renderAppIcon(): Bitmap {
        val d = getDrawable(R.mipmap.ic_launcher)!!
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 256, 256)
        d.draw(Canvas(bmp))
        return bmp
    }

    companion object {
        private const val CHANNEL_ID = "metronome"
        private const val NOTIFICATION_ID = 1
        private const val MIN_UPDATE_INTERVAL_MS = 250L
        const val ACTION_PLAY = "com.kevan.runningmetronome.PLAY"
        const val ACTION_PAUSE = "com.kevan.runningmetronome.PAUSE"
        const val ACTION_TOGGLE = "com.kevan.runningmetronome.TOGGLE"
        const val ACTION_STOP = "com.kevan.runningmetronome.STOP"
        const val ACTION_FASTER = "com.kevan.runningmetronome.FASTER"
        const val ACTION_SLOWER = "com.kevan.runningmetronome.SLOWER"

        fun play(context: Context) {
            context.startForegroundService(
                Intent(context, MetronomeService::class.java).setAction(ACTION_PLAY)
            )
        }

        fun send(context: Context, action: String) {
            context.startService(Intent(context, MetronomeService::class.java).setAction(action))
        }
    }
}
