package com.skdevstudio.crazyclock.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import com.skdevstudio.crazyclock.alarm.AlarmScheduler

internal val Context.dataStore by preferencesDataStore(name = "crazyclock")

/** Stores alarms and keeps Android's AlarmManager in sync with them. */
class AlarmRepository(context: Context) {

    private val context = context.applicationContext
    private val alarmsKey = stringPreferencesKey("alarms")
    private val json = Json { ignoreUnknownKeys = true }

    val alarms: Flow<List<Alarm>> = this.context.dataStore.data.map { prefs ->
        prefs.decode().sortedBy { it.hour * 60 + it.minute }
    }

    suspend fun upsert(alarm: Alarm) = update { list -> list.filterNot { it.id == alarm.id } + alarm }

    suspend fun delete(id: Long) = update { list -> list.filterNot { it.id == id } }

    suspend fun setEnabled(id: Long, enabled: Boolean) =
        update { list -> list.map { if (it.id == id) it.copy(enabled = enabled) else it } }

    /** A one-time alarm turns itself off after ringing; repeating alarms book their next day. */
    suspend fun onAlarmFired(alarm: Alarm) {
        if (alarm.days.isEmpty()) {
            setEnabled(alarm.id, false)
        } else {
            // Skip past the minute that just rang so the same alarm isn't booked again for today.
            val current = alarms.first().find { it.id == alarm.id } ?: return
            AlarmScheduler.schedule(context, current, after = java.time.LocalDateTime.now().plusMinutes(1))
        }
    }

    suspend fun rescheduleAll() {
        alarms.first().forEach { AlarmScheduler.schedule(context, it) }
    }

    private suspend fun update(transform: (List<Alarm>) -> List<Alarm>) {
        lateinit var before: List<Alarm>
        lateinit var after: List<Alarm>
        context.dataStore.edit { prefs ->
            before = prefs.decode()
            after = transform(before)
            prefs[alarmsKey] = json.encodeToString(after)
        }
        before.forEach { AlarmScheduler.cancel(context, it) }
        after.forEach { AlarmScheduler.schedule(context, it) }
    }

    private fun Preferences.decode(): List<Alarm> =
        this[alarmsKey]?.let { runCatching { json.decodeFromString<List<Alarm>>(it) }.getOrNull() }.orEmpty()
            .map { it.copy(reps = it.challengeReps) }
}
