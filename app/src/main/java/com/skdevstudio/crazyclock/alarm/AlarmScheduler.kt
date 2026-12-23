package com.skdevstudio.crazyclock.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import kotlinx.serialization.json.Json
import com.skdevstudio.crazyclock.MainActivity
import com.skdevstudio.crazyclock.data.Alarm
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Schedules alarms with [AlarmManager.setAlarmClock] — the most reliable Android API for alarm clocks.
 * It fires exactly on time even in Doze mode and shows the alarm icon in the status bar.
 */
object AlarmScheduler {

    const val EXTRA_ALARM = "alarm"
    const val TEST_ALARM_ID = -42L

    /**
     * Books [alarm]'s next occurrence after [after]. Normally that's "now", so an alarm set for
     * the coming minute still rings; only an alarm that has just fired passes a later time.
     */
    fun schedule(context: Context, alarm: Alarm, after: LocalDateTime = LocalDateTime.now()) {
        if (!alarm.enabled) return cancel(context, alarm)
        val trigger = alarm.nextTrigger(after)
        scheduleAt(context, alarm, trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
    }

    fun scheduleTest(context: Context, alarm: Alarm, delayMs: Long) =
        scheduleAt(context, alarm.copy(id = TEST_ALARM_ID), System.currentTimeMillis() + delayMs)

    fun cancel(context: Context, alarm: Alarm) {
        context.getSystemService(AlarmManager::class.java).cancel(fireIntent(context, alarm))
    }

    private fun scheduleAt(context: Context, alarm: Alarm, triggerAtMs: Long) {
        val showIntent = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java)
            .setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMs, showIntent), fireIntent(context, alarm))
    }

    private fun fireIntent(context: Context, alarm: Alarm): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_FIRE)
            .putExtra(EXTRA_ALARM, Json.encodeToString(alarm))
        return PendingIntent.getBroadcast(
            context,
            (alarm.id xor (alarm.id ushr 32)).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun alarmFrom(intent: Intent?): Alarm? =
        intent?.getStringExtra(EXTRA_ALARM)?.let { runCatching { Json.decodeFromString<Alarm>(it) }.getOrNull() }
}
