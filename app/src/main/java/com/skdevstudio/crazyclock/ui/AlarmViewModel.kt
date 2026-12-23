package com.skdevstudio.crazyclock.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.skdevstudio.crazyclock.data.Alarm
import com.skdevstudio.crazyclock.data.AlarmRepository
import com.skdevstudio.crazyclock.data.Exercise
import com.skdevstudio.crazyclock.data.Settings
import com.skdevstudio.crazyclock.data.SettingsRepository
import com.skdevstudio.crazyclock.alarm.AlarmScheduler

class AlarmViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = AlarmRepository(app)
    private val settingsRepository = SettingsRepository(app)

    val settings: StateFlow<Settings?> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun completeOnboarding(sound: String, volume: Float, exercise: Exercise) =
        viewModelScope.launch { settingsRepository.completeOnboarding(sound, volume, exercise) }

    val alarms: StateFlow<List<Alarm>?> =
        repository.alarms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(alarm: Alarm) = viewModelScope.launch { repository.upsert(alarm) }

    fun delete(id: Long) = viewModelScope.launch { repository.delete(id) }

    fun setEnabled(id: Long, enabled: Boolean) = viewModelScope.launch { repository.setEnabled(id, enabled) }

    fun rescheduleAll() = viewModelScope.launch { repository.rescheduleAll() }

    /** Rings [alarm] once in a few seconds without saving it — for trying the alarm out. */
    fun test(alarm: Alarm, delayMs: Long = 10_000) = AlarmScheduler.scheduleTest(getApplication(), alarm, delayMs)
}
