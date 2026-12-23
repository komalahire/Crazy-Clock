package com.skdevstudio.crazyclock.ui.edit

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.skdevstudio.crazyclock.data.Alarm
import com.skdevstudio.crazyclock.data.AlarmSound
import com.skdevstudio.crazyclock.data.Settings
import com.skdevstudio.crazyclock.data.formatCountdownLong
import com.skdevstudio.crazyclock.ui.components.MissionList
import com.skdevstudio.crazyclock.ui.components.PrimaryButton
import com.skdevstudio.crazyclock.ui.components.ScreenScaffold
import com.skdevstudio.crazyclock.ui.components.SectionLabel
import com.skdevstudio.crazyclock.ui.components.SettingRow
import com.skdevstudio.crazyclock.ui.components.TimeWheel
import com.skdevstudio.crazyclock.ui.components.icon
import com.skdevstudio.crazyclock.ui.sound.SoundList
import com.skdevstudio.crazyclock.ui.theme.Brand
import com.skdevstudio.crazyclock.ui.theme.Space
import java.time.LocalDateTime

private val DAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")
private val REP_PRESETS = listOf(5, 10, 15, 20, 30)

private enum class Sheet { MISSION, SOUND, LABEL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAlarmScreen(
    existing: Alarm?,
    defaults: Settings,
    onSave: (Alarm) -> Unit,
    onDelete: (Alarm) -> Unit,
    onTest: (Alarm) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var hour by remember { mutableIntStateOf(existing?.hour ?: 6) }
    var minute by remember { mutableIntStateOf(existing?.minute ?: 30) }
    var days by remember { mutableStateOf(existing?.days ?: setOf(1, 2, 3, 4, 5)) }
    var exercise by remember { mutableStateOf(existing?.exercise ?: defaults.exercise) }
    var reps by remember { mutableIntStateOf(existing?.challengeReps ?: 10) }
    var sound by remember { mutableStateOf(existing?.sound ?: defaults.sound) }
    var volume by remember { mutableFloatStateOf(existing?.volume ?: defaults.volume) }
    var label by remember { mutableStateOf(existing?.label ?: "") }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    val haptics = LocalHapticFeedback.current

    fun currentAlarm() = Alarm(
        id = existing?.id ?: System.currentTimeMillis(),
        hour = hour,
        minute = minute,
        days = days,
        enabled = true,
        exercise = exercise,
        reps = reps,
        sound = sound,
        volume = volume,
        label = label.trim(),
    )

    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(20_000)
            value = LocalDateTime.now()
        }
    }

    fun save() {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onSave(currentAlarm())
    }

    ScreenScaffold(
        header = {
            // Cancel · title · Save, like the phone's own clock app.
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) {
                    Text("Cancel", color = Brand.TextSecondary, style = MaterialTheme.typography.labelLarge)
                }
                Text(
                    if (existing == null) "New alarm" else "Edit alarm",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = Brand.Text,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = ::save) {
                    Text("Save", color = Brand.PrimaryDeep, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        },
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Space.page, vertical = Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.xl),
        ) {
            // Time wheel + countdown.
            Column {
                TimeWheel(
                    hour = hour,
                    minute = minute,
                    onChange = { h, m -> hour = h; minute = m },
                )
                Text(
                    "Rings in ${formatCountdownLong(now, currentAlarm().nextTrigger(now))}",
                    modifier = Modifier.fillMaxWidth().padding(top = Space.m),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Brand.TextMuted,
                    textAlign = TextAlign.Center,
                )
            }

            // Repeat days.
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    DAY_LETTERS.forEachIndexed { i, letter ->
                        val day = i + 1
                        DayBubble(letter, selected = day in days, modifier = Modifier.weight(1f)) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            days = if (day in days) days - day else days + day
                        }
                    }
                }
                Text(
                    when {
                        days.isEmpty() -> "Rings once"
                        days.size == 7 -> "Every day"
                        days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
                        days == setOf(6, 7) -> "Weekends"
                        else -> "${days.size} days a week"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Brand.TextMuted,
                    modifier = Modifier.padding(top = Space.m),
                )
            }

            Panel {
                SettingRow(exercise.icon, "Mission", "${exercise.title} · $reps reps", onClick = { sheet = Sheet.MISSION })
                HorizontalDivider(color = Brand.Border, modifier = Modifier.padding(start = 66.dp))
                SettingRow(
                    Icons.Rounded.MusicNote,
                    "Sound",
                    "${AlarmSound.titleOf(context, sound)} · ${(volume * 100).toInt()}%",
                    onClick = { sheet = Sheet.SOUND },
                )
                HorizontalDivider(color = Brand.Border, modifier = Modifier.padding(start = 66.dp))
                SettingRow(Icons.AutoMirrored.Rounded.Label, "Label", label.ifBlank { "None" }, onClick = { sheet = Sheet.LABEL })
            }

            Panel {
                SettingRow(Icons.Rounded.NotificationsActive, "Test alarm", "Rings in 10 s", onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onTest(currentAlarm())
                })
                if (existing != null) {
                    HorizontalDivider(color = Brand.Border, modifier = Modifier.padding(start = 66.dp))
                    SettingRow(Icons.Rounded.DeleteOutline, "Delete alarm", "", onClick = { onDelete(existing) })
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    when (sheet) {
        Sheet.MISSION -> EditorSheet("Wake-up mission", onDone = { sheet = null }) {
            MissionList(selected = exercise, onSelect = {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                exercise = it
            })
            Spacer(Modifier.height(20.dp))
            SectionLabel("Reps to stop the alarm")
            RepPicker(reps) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                reps = it
            }
        }
        Sheet.SOUND -> EditorSheet("Alarm sound", onDone = { sheet = null }) {
            SoundList(selected = sound, volume = volume, onChoose = { s, v ->
                sound = s
                volume = v
                sheet = null
            })
        }
        Sheet.LABEL -> EditorSheet("Label", onDone = { sheet = null }) {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(30) },
                placeholder = { Text("e.g. Morning workout", color = Brand.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Brand.Primary,
                    unfocusedBorderColor = Brand.Border,
                    cursorColor = Brand.Primary,
                    focusedTextColor = Brand.Text,
                    unfocusedTextColor = Brand.Text,
                ),
            )
        }
        null -> {}
    }
}

/** White rounded panel grouping related settings. */
@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brand.Surface),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorSheet(title: String, onDone: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDone,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Brand.Background,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Text(
                title,
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.headlineMedium,
                color = Brand.Text,
            )
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 16.dp),
                content = content,
            )
            PrimaryButton("Done", onDone, modifier = Modifier.padding(horizontal = Space.page, vertical = Space.m))
        }
    }
}

@Composable
private fun DayBubble(letter: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (selected) 1f else 0.94f, spring(dampingRatio = 0.5f), label = "day")
    Box(
        modifier
            .aspectRatio(1f)
            .scale(scale)
            .clip(CircleShape)
            .background(if (selected) Brand.Primary else Brand.Surface)
            .border(1.dp, if (selected) Color.Transparent else Brand.Border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = if (selected) Brand.OnPrimary else Brand.TextSecondary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RepPicker(reps: Int, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Brand.Surface).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton(Icons.Rounded.Remove, "Fewer reps", enabled = reps > Alarm.MIN_REPS) {
                onChange((reps - 1).coerceAtLeast(Alarm.MIN_REPS))
            }
            AnimatedContent(
                targetState = reps,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val up = targetState > initialState
                    (slideInVertically { if (up) it else -it } + fadeIn()) togetherWith
                        (slideOutVertically { if (up) -it else it } + fadeOut())
                },
                contentAlignment = Alignment.Center,
                label = "reps",
            ) { value ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$value", style = MaterialTheme.typography.displayMedium, color = Brand.Text)
                    Text("reps", color = Brand.TextMuted, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Minimum ${Alarm.MIN_REPS} · maximum ${Alarm.MAX_REPS}",
                        color = Brand.TextMuted,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            RoundIconButton(Icons.Rounded.Add, "More reps", enabled = reps < Alarm.MAX_REPS) {
                onChange((reps + 1).coerceAtMost(Alarm.MAX_REPS))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            REP_PRESETS.forEach { preset ->
                val selected = preset == reps
                Text(
                    "$preset",
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) Brand.Primary else Brand.SurfaceDim)
                        .clickable { onChange(preset) }
                        .padding(vertical = 10.dp),
                    color = if (selected) Brand.OnPrimary else Brand.TextSecondary,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (enabled) Brand.PrimarySoft else Brand.SurfaceDim)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = if (enabled) Brand.Primary else Brand.TextMuted)
    }
}
