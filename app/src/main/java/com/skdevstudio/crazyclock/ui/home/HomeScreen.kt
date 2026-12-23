package com.skdevstudio.crazyclock.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skdevstudio.crazyclock.data.Alarm
import com.skdevstudio.crazyclock.data.Exercise
import com.skdevstudio.crazyclock.data.formatCountdownLong
import com.skdevstudio.crazyclock.ui.components.BrandLogo
import com.skdevstudio.crazyclock.ui.components.BrandMark
import com.skdevstudio.crazyclock.ui.components.IconTile
import com.skdevstudio.crazyclock.ui.components.icon
import com.skdevstudio.crazyclock.ui.theme.Brand
import com.skdevstudio.crazyclock.ui.theme.Space
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Something the user must allow before alarms can ring properly. */
data class SetupWarning(val title: String, val body: String, val action: String, val onFix: () -> Unit)

private enum class Tab { ALARMS, PRACTICE }

@Composable
fun HomeScreen(
    alarms: List<Alarm>,
    onAddAlarm: () -> Unit,
    onEditAlarm: (Alarm) -> Unit,
    onToggleAlarm: (Alarm, Boolean) -> Unit,
    onPractice: (Exercise) -> Unit,
    onOpenSettings: () -> Unit = {},
    setupWarning: SetupWarning? = null,
) {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(1_000)
        }
    }
    var tab by rememberSaveable { mutableIntStateOf(Tab.ALARMS.ordinal) }

    Box(Modifier.fillMaxSize().background(Brand.Background)) {
        Column(Modifier.fillMaxSize()) {
            Header(now, onOpenSettings)
            AnimatedContent(
                targetState = Tab.entries[tab],
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.weight(1f),
                label = "tab",
            ) { current ->
                when (current) {
                    Tab.ALARMS -> AlarmsTab(alarms, now, setupWarning, onEditAlarm, onToggleAlarm)
                    Tab.PRACTICE -> PracticeTab(onPractice)
                }
            }
            BottomBar(
                selected = Tab.entries[tab],
                onSelect = { tab = it.ordinal },
                onAdd = onAddAlarm,
            )
        }
    }
}

/** Logo + name on the left; day, date and settings on the right. */
@Composable
private fun Header(now: LocalDateTime, onOpenSettings: () -> Unit) {
    Row(
        Modifier.statusBarsPadding().fillMaxWidth().height(60.dp).padding(start = Space.page, end = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark(Modifier.weight(1f))
        Text(
            now.format(DateTimeFormatter.ofPattern("EEE, d MMM")),
            color = Brand.TextMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Rounded.Settings, "Settings", tint = Brand.TextSecondary)
        }
    }
}

@Composable
private fun AlarmsTab(
    alarms: List<Alarm>,
    now: LocalDateTime,
    setupWarning: SetupWarning?,
    onEditAlarm: (Alarm) -> Unit,
    onToggleAlarm: (Alarm, Boolean) -> Unit,
) {
    val next = alarms.filter { it.enabled }.minByOrNull { it.nextTrigger(now) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.page, end = Space.page, top = Space.l, bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        item {
            Column(Modifier.padding(bottom = Space.l)) {
                Text("Alarm", style = MaterialTheme.typography.headlineLarge, color = Brand.Text)
                Spacer(Modifier.height(Space.xs))
                Text(
                    buildAnnotatedString {
                        if (next == null) {
                            append(if (alarms.isEmpty()) "Wake up with a workout" else "All alarms are off")
                        } else {
                            append("Next alarm in ")
                            withStyle(SpanStyle(color = Brand.PrimaryDeep, fontWeight = FontWeight.Medium)) {
                                append(formatCountdownLong(now, next.nextTrigger(now)))
                            }
                        }
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Brand.TextMuted,
                )
            }
        }
        if (setupWarning != null) item { SetupWarningCard(setupWarning) }
        if (alarms.isEmpty()) {
            item { EmptyState() }
        } else {
            items(alarms, key = { it.id }) { alarm ->
                AlarmCard(alarm, onClick = { onEditAlarm(alarm) }, onToggle = { onToggleAlarm(alarm, it) })
            }
        }
    }
}

/** One clean card per alarm: big thin time, days and mission, a switch. */
@Composable
private fun AlarmCard(alarm: Alarm, onClick: () -> Unit, onToggle: (Boolean) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.985f else 1f, spring(stiffness = 700f), label = "press")
    Row(
        Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(24.dp))
            .background(Brand.Surface)
            .clickable(interaction, indication = null, onClick = onClick)
            .padding(horizontal = Space.xl - Space.xs, vertical = Space.l + Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).alpha(if (alarm.enabled) 1f else 0.4f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    alarm.time.format(DateTimeFormatter.ofPattern("h:mm")),
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 42.sp, lineHeight = 44.sp),
                    color = Brand.Text,
                )
                Text(
                    alarm.time.format(DateTimeFormatter.ofPattern("a")).uppercase(),
                    modifier = Modifier.padding(start = Space.xs + 2.dp, bottom = Space.xs + 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Brand.TextMuted,
                )
            }
            Spacer(Modifier.height(Space.xs + 2.dp))
            Text(
                listOfNotNull(
                    alarm.label.ifBlank { null },
                    alarm.repeatSummary(),
                    "${alarm.challengeReps} ${alarm.exercise.title.lowercase()}",
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium,
                color = Brand.TextMuted,
                maxLines = 1,
            )
        }
        Switch(
            checked = alarm.enabled,
            onCheckedChange = onToggle,
            modifier = Modifier.padding(start = Space.l),
            colors = SwitchDefaults.colors(
                checkedTrackColor = Brand.Primary,
                checkedThumbColor = Color.White,
                checkedBorderColor = Color.Transparent,
                uncheckedTrackColor = Brand.SurfaceDim,
                uncheckedThumbColor = Brand.TextMuted,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
private fun PracticeTab(onPractice: (Exercise) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.page, end = Space.page, top = Space.l, bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        item {
            Column(Modifier.padding(bottom = Space.l)) {
                Text("Practice", style = MaterialTheme.typography.headlineLarge, color = Brand.Text)
                Spacer(Modifier.height(Space.xs))
                Text(
                    "Try a mission now, so mornings are easy.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Brand.TextMuted,
                )
            }
        }
        items(Exercise.entries) { exercise ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brand.Surface)
                    .clickable { onPractice(exercise) }
                    .padding(Space.l + Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(exercise.icon, size = 48.dp)
                Column(Modifier.weight(1f).padding(horizontal = Space.l)) {
                    Text(exercise.title, style = MaterialTheme.typography.titleMedium, color = Brand.Text)
                    Spacer(Modifier.height(2.dp))
                    Text("5 reps · ${exercise.tagline}", style = MaterialTheme.typography.bodyMedium, color = Brand.TextMuted, maxLines = 1)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Brand.TextMuted)
            }
        }
    }
}

/** Two tabs with a round + button in the centre, like the phone's own clock app. */
@Composable
private fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit, onAdd: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().background(Brand.Background).navigationBarsPadding().height(76.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TabItem(Icons.Rounded.Alarm, "Alarm", selected == Tab.ALARMS, Modifier.weight(1f)) { onSelect(Tab.ALARMS) }
            Spacer(Modifier.width(88.dp))
            TabItem(Icons.Rounded.FitnessCenter, "Practice", selected == Tab.PRACTICE, Modifier.weight(1f)) { onSelect(Tab.PRACTICE) }
        }
        AddButton(onAdd, Modifier.offset(y = (-Space.s)))
    }
}

@Composable
private fun TabItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val color by animateColorAsState(if (selected) Brand.Text else Brand.TextMuted, label = "tab")
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = Space.s),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(Space.xs))
        Text(label, color = color, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp))
    }
}

@Composable
private fun AddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "fab")
    Box(
        modifier
            .size(64.dp)
            .scale(scale)
            .shadow(14.dp, CircleShape, ambientColor = Brand.Primary, spotColor = Brand.Primary)
            .clip(CircleShape)
            .background(Brand.Primary)
            .clickable(interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Add, "New alarm", tint = Color.White, modifier = Modifier.size(32.dp))
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxWidth().padding(top = Space.xxl * 2),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandLogo(size = 80.dp, animated = false)
        Spacer(Modifier.height(Space.l))
        Text("No alarms yet", style = MaterialTheme.typography.titleLarge, color = Brand.Text)
        Spacer(Modifier.height(Space.xs))
        Text(
            "Tap + to create your first wake-up challenge.",
            style = MaterialTheme.typography.bodyMedium,
            color = Brand.TextMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SetupWarningCard(warning: SetupWarning) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = Space.s)
            .clip(RoundedCornerShape(24.dp))
            .background(Brand.PrimarySoft)
            .clickable(onClick = warning.onFix)
            .padding(Space.l + Space.xs),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Rounded.WarningAmber, null, tint = Brand.PrimaryDeep, modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = Space.m)) {
            Text(warning.title, style = MaterialTheme.typography.titleMedium, color = Brand.Text)
            Spacer(Modifier.height(Space.xs))
            Text(warning.body, style = MaterialTheme.typography.bodyMedium, color = Brand.TextSecondary)
            Spacer(Modifier.height(Space.s))
            Text("${warning.action} →", color = Brand.PrimaryDeep, style = MaterialTheme.typography.labelLarge)
        }
    }
}
