package com.skdevstudio.crazyclock.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.skdevstudio.crazyclock.data.AlarmRepository

/** Fired by AlarmManager at alarm time: starts ringing and books the next occurrence. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val alarm = AlarmScheduler.alarmFrom(intent) ?: return
        AlarmService.start(context, alarm)
        // Alarm-clock broadcasts may open an activity straight away, which works even when
        // Android blocks the full-screen notification. The notification stays as a backup.
        runCatching { context.startActivity(AlarmService.challengeIntent(context, alarm)) }

        if (alarm.id == AlarmScheduler.TEST_ALARM_ID) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlarmRepository(context).onAlarmFired(alarm)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.skdevstudio.crazyclock.FIRE_ALARM"
    }
}

/** Alarms are cleared by the system on reboot or time changes, so book them all again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlarmRepository(context).rescheduleAll()
            } finally {
                pending.finish()
            }
        }
    }
}
