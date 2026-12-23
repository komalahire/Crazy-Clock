package com.skdevstudio.crazyclock.ui.ringing

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.skdevstudio.crazyclock.data.Alarm
import com.skdevstudio.crazyclock.data.Exercise
import com.skdevstudio.crazyclock.ui.components.BrandLogo
import com.skdevstudio.crazyclock.ui.components.MissionList
import com.skdevstudio.crazyclock.ui.components.PrimaryButton
import com.skdevstudio.crazyclock.ui.components.ScreenScaffold
import com.skdevstudio.crazyclock.ui.components.TopBar
import com.skdevstudio.crazyclock.ui.components.icon
import com.skdevstudio.crazyclock.ui.theme.Brand
import com.skdevstudio.crazyclock.ui.theme.Space
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Full-screen "alarm is ringing" view: wobbling logo, sound-wave rings and a big Stop button. */
@Composable
fun RingingScreen(alarm: Alarm, onStop: () -> Unit) {
    val now by produceState(LocalTime.now()) {
        while (true) {
            value = LocalTime.now()
            delay(1_000)
        }
    }
    val pulse by rememberInfiniteTransition(label = "ring").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "pulse",
    )

    ScreenScaffold(
        background = Brand.Primary,
        footer = {
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(alarm.exercise.icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
                Text(
                    "  Stop it with ${alarm.challengeReps} ${alarm.exercise.title.lowercase()}",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            PrimaryButton("Stop alarm", onStop, inverted = true)
        },
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = Space.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.5f))
            Text(
                alarm.label.ifBlank { "Rise and shine" }.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.14.em),
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Space.s))
            Text(
                now.format(DateTimeFormatter.ofPattern("h:mm")),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 104.sp, lineHeight = 108.sp),
                color = Color.White,
            )
            Text(
                LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.85f),
            )
            Spacer(Modifier.weight(0.4f))
            Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    repeat(3) { i ->
                        val p = (pulse + i / 3f) % 1f
                        drawCircle(
                            Color.White.copy(alpha = (1 - p) * 0.45f),
                            radius = size.minDimension / 2 * (0.42f + 0.58f * p),
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                }
                BrandLogo(size = 88.dp, onBrand = true)
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Lets the user switch the mission while the alarm keeps ringing. */
@Composable
fun ChallengePicker(alarm: Alarm, current: Exercise, onPick: (Exercise) -> Unit, onBack: () -> Unit) {
    ScreenScaffold(
        header = {
            TopBar(
                "Change mission",
                leading = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Brand.Text) }
                },
            )
        },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Space.page, vertical = Space.s)) {
            Text(
                "The alarm keeps ringing until you finish ${alarm.challengeReps} reps.",
                color = Brand.TextSecondary,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(18.dp))
            MissionList(selected = current, onSelect = onPick, reps = alarm.challengeReps)
        }
    }
}
