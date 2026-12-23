package com.skdevstudio.crazyclock.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.skdevstudio.crazyclock.R
import com.skdevstudio.crazyclock.data.Alarm
import com.skdevstudio.crazyclock.data.AlarmSound

/**
 * Foreground service that rings the alarm: looping alarm sound, vibration and a full-screen
 * notification that opens the challenge. It keeps ringing until [stop] is called, which only
 * happens when the user completes their reps (or uses the delayed emergency stop).
 */
class AlarmService : Service() {

    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var volume = START_VOLUME

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val alarm = AlarmScheduler.alarmFrom(intent) ?: _ringing.value ?: run {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(alarm),
            if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED else 0,
        )
        if (_ringing.value == null) {
            acquireWakeLock()
            startSound(alarm)
            startVibration()
        }
        _ringing.value = alarm
        wakeScreen()
        launchChallenge()
        // If Android kills the service, restart it so the alarm keeps ringing.
        return START_REDELIVER_INTENT
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player?.run { runCatching { stop() }; release() }
        player = null
        vibrator?.cancel()
        wakeLock?.takeIf { it.isHeld }?.release()
        _ringing.value = null
        super.onDestroy()
    }

    private fun startSound(alarm: Alarm) {
        // Ring at the volume chosen for this alarm (never fully silent).
        val audio = getSystemService(AudioManager::class.java)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val target = (max * alarm.volume.coerceAtLeast(MIN_VOLUME)).toInt().coerceIn(1, max)
        audio.setStreamVolume(AudioManager.STREAM_ALARM, target, 0)

        // The chosen sound; if it can't be played (e.g. a deleted ringtone) fall back to our own.
        player = createPlayer(AlarmSound.uriOf(this, alarm.sound))
            ?: createPlayer(AlarmSound.rawUri(this, AlarmSound.DEFAULT.res))
            ?: createPlayer(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
        handler.postDelayed(::rampVolume, RAMP_STEP_MS)
    }

    private fun createPlayer(uri: android.net.Uri?): MediaPlayer? {
        if (uri == null) return null
        return runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmService, uri)
                isLooping = true
                setVolume(volume, volume)
                prepare()
                start()
            }
        }.getOrNull()
    }

    /** Gently increases the volume over ~20 seconds. */
    private fun rampVolume() {
        volume = (volume + 0.07f).coerceAtMost(1f)
        player?.setVolume(volume, volume)
        if (volume < 1f) handler.postDelayed(::rampVolume, RAMP_STEP_MS)
    }

    private fun startVibration() {
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        @Suppress("DEPRECATION")
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 700), 0), attrs)
    }

    private fun acquireWakeLock() {
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CrazyClock:alarm")
            .apply { acquire(60 * 60 * 1000L) }
    }

    /** Switches the screen on, so the alarm is seen even if the full-screen notification is held back. */
    @Suppress("DEPRECATION")
    private fun wakeScreen() {
        runCatching {
            getSystemService(PowerManager::class.java)
                .newWakeLock(
                    PowerManager.FULL_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
                    "CrazyClock:screen",
                )
                .acquire(10_000L)
        }
    }

    private fun launchChallenge() {
        // Works when the app is allowed to open over other apps; otherwise the full-screen
        // notification opens it (always the case on the lock screen).
        runCatching { startActivity(challengeIntent(this)) }
    }

    private fun buildNotification(alarm: Alarm): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Ringing alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Shows the alarm challenge when an alarm rings"
                setSound(null, null) // The service plays the sound itself.
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        val open = PendingIntent.getActivity(
            this, 1, challengeIntent(this), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(alarm.label.ifBlank { "⏰ Wake up!" })
            .setContentText("Finish a ${alarm.challengeReps}-rep challenge to stop the alarm")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .addAction(0, "Stop alarm", open)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "ringing"
        private const val NOTIFICATION_ID = 7
        private const val START_VOLUME = 0.3f
        private const val MIN_VOLUME = 0.3f
        private const val RAMP_STEP_MS = 2_000L

        private val _ringing = MutableStateFlow<Alarm?>(null)

        /** The alarm currently ringing, or null when silent. */
        val ringing: StateFlow<Alarm?> = _ringing

        fun start(context: Context, alarm: Alarm) {
            val intent = Intent(context, AlarmService::class.java)
                .putExtra(AlarmScheduler.EXTRA_ALARM, kotlinx.serialization.json.Json.encodeToString(alarm))
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, AlarmService::class.java))
        }

        fun challengeIntent(context: Context, alarm: Alarm? = null) = Intent(context, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            .apply { alarm?.let { putExtra(AlarmScheduler.EXTRA_ALARM, kotlinx.serialization.json.Json.encodeToString(it)) } }
    }
}
