package com.macpanic.companion

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.content.ContextCompat

/**
 * Keeps hardware Volume Up / Volume Down events deliverable while the screen is OFF
 * by activating a silent AudioTrack + MediaSession VolumeProvider whenever the display turns off.
 */
class ScreenOffVolumeService : Service() {

    companion object {
        private const val CHANNEL_ID = "macpanic_screen_off"
        private const val NOTIFICATION_ID = 1001

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val intent = Intent(context, ScreenOffVolumeService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, ScreenOffVolumeService::class.java))
        }
    }

    private var mediaSession: MediaSession? = null
    private var silentTrack: AudioTrack? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> activateScreenOffCapture()
                Intent.ACTION_SCREEN_ON -> deactivateScreenOffCapture()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createNotificationChannel()
        startAsForeground()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_EXPORTED)

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MacPanic::ScreenOffListener")

        if (!powerManager.isInteractive) {
            activateScreenOffCapture()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        runCatching { unregisterReceiver(screenReceiver) }
        deactivateScreenOffCapture()
        releaseAudioAndSession()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("MacPanic Screen-Off Listener")
            .setContentText("Ready for Vol Up + Vol Down (1x or 2x)")
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .build()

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

    private fun activateScreenOffCapture() {
        if (wakeLock?.isHeld == false) {
            runCatching { wakeLock?.acquire() }
        }
        ensureSessionAndTrack()
        runCatching {
            silentTrack?.play()
            mediaSession?.isActive = true
        }
    }

    private fun deactivateScreenOffCapture() {
        runCatching {
            mediaSession?.isActive = false
            if (silentTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                silentTrack?.pause()
            }
        }
        if (wakeLock?.isHeld == true) {
            runCatching { wakeLock?.release() }
        }
    }

    private fun ensureSessionAndTrack() {
        if (mediaSession == null) {
            val volumeProvider = object : VolumeProvider(VOLUME_CONTROL_RELATIVE, 100, 50) {
                override fun onAdjustVolume(direction: Int) {
                    // Keep virtual volume centered so Android never stops firing +1/-1 at bounds.
                    currentVolume = 50
                    BothButtonDetector.onScreenOffVolumeDirection(applicationContext, direction)
                }
            }

            val playbackState = PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE)
                .setState(PlaybackState.STATE_PLAYING, 0L, 1.0f)
                .build()

            mediaSession = MediaSession(this, "MacPanicScreenOffSession").apply {
                setPlaybackToRemote(volumeProvider)
                setPlaybackState(playbackState)
            }
        }

        if (silentTrack == null) {
            val sampleRate = 8000
            val zeroPcm = ByteArray(sampleRate * 2) // 1 second of 16-bit mono silence
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(zeroPcm.size)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(zeroPcm, 0, zeroPcm.size)
            track.setLoopPoints(0, sampleRate, -1)
            silentTrack = track
        }
    }

    private fun releaseAudioAndSession() {
        runCatching {
            silentTrack?.stop()
            silentTrack?.release()
        }
        silentTrack = null

        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "MacPanic Screen-Off Listener",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps volume button combo detection active when the screen is off"
            setShowBadge(false)
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }
}
