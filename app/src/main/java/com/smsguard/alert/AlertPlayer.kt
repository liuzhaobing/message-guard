package com.smsguard.alert

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.smsguard.core.AppLogger
import kotlin.math.roundToInt

object AlertPlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var originalAlarmVolume: Int? = null

    @Synchronized
    fun start(context: Context) {
        if (mediaPlayer?.isPlaying == true) {
            startVibration(context.applicationContext)
            return
        }

        val appContext = context.applicationContext
        audioManager = appContext.getSystemService(AudioManager::class.java)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        requestAudioFocus(attrs)
        boostAlarmVolume()
        acquireWakeLock(appContext)

        val uri = resolveAlertUri()
        if (uri == null) {
            AppLogger.warn("AlertPlayer", "No system alert ringtone available, falling back to vibration only")
            startVibration(appContext)
            return
        }

        val createdPlayer = MediaPlayer()
        val playbackStarted = runCatching {
            createdPlayer.apply {
                setAudioAttributes(attrs)
                isLooping = true
                setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
                setDataSource(appContext, uri)
                prepare()
                start()
            }
        }.onFailure { throwable ->
            createdPlayer.runCatching { release() }
            AppLogger.error("AlertPlayer", "Failed to start alert playback", throwable)
            startVibration(appContext)
        }.getOrNull()

        if (playbackStarted == null) {
            return
        }
        mediaPlayer = createdPlayer

        startVibration(appContext)
    }

    @Synchronized
    fun stop() {
        mediaPlayer?.runCatching {
            stop()
            release()
        }
        mediaPlayer = null

        vibrator?.runCatching { cancel() }
        vibrator = null

        audioFocusRequest?.let { request ->
            runCatching { audioManager?.abandonAudioFocusRequest(request) }
                .onFailure { throwable -> AppLogger.warn("AlertPlayer", "Failed to abandon audio focus", throwable) }
        }
        audioFocusRequest = null

        restoreAlarmVolume()
        wakeLock?.runCatching {
            if (isHeld) {
                release()
            }
        }
        wakeLock = null
    }

    fun isPlaying(): Boolean = mediaPlayer?.isPlaying == true

    private fun requestAudioFocus(attrs: AudioAttributes) {
        val manager = audioManager ?: return
        runCatching {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { }
                .build()
            val result = manager.requestAudioFocus(request)
            audioFocusRequest = request
            AppLogger.info("AlertPlayer", "Audio focus request result=$result")
        }.onFailure { throwable ->
            AppLogger.warn("AlertPlayer", "Failed to request audio focus; continuing alert playback", throwable)
        }
    }

    private fun boostAlarmVolume() {
        val manager = audioManager ?: return
        runCatching {
            val maxVolume = manager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val currentVolume = manager.getStreamVolume(AudioManager.STREAM_ALARM)
            val preferredFloor = (maxVolume * 0.7f).roundToInt().coerceAtLeast(1)
            if (currentVolume < preferredFloor) {
                originalAlarmVolume = currentVolume
                manager.setStreamVolume(AudioManager.STREAM_ALARM, preferredFloor, 0)
                AppLogger.info("AlertPlayer", "Raised alarm volume from $currentVolume to $preferredFloor")
            }
        }.onFailure { throwable ->
            originalAlarmVolume = null
            AppLogger.warn("AlertPlayer", "Failed to raise alarm volume; continuing with current volume", throwable)
        }
    }

    private fun restoreAlarmVolume() {
        val manager = audioManager ?: return
        val original = originalAlarmVolume ?: return
        runCatching {
            manager.setStreamVolume(AudioManager.STREAM_ALARM, original, 0)
        }.onFailure { throwable ->
            AppLogger.warn("AlertPlayer", "Failed to restore alarm volume", throwable)
        }
        originalAlarmVolume = null
    }

    private fun startVibration(context: Context) {
        runCatching {
            vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }

            val effect = VibrationEffect.createWaveform(longArrayOf(0, 500, 300), 0)
            vibrator?.vibrate(effect)
        }.onFailure { throwable ->
            AppLogger.warn("AlertPlayer", "Failed to start vibration", throwable)
        }
    }

    private fun acquireWakeLock(context: Context) {
        if (wakeLock?.isHeld == true) {
            return
        }
        runCatching {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "SmsGuard:AlertWakeLock",
            ).apply {
                setReferenceCounted(false)
                acquire(10 * 60 * 1000L)
            }
        }.onFailure { throwable ->
            AppLogger.warn("AlertPlayer", "Failed to acquire wake lock; continuing alert", throwable)
        }
    }

    private fun resolveAlertUri() =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
}
