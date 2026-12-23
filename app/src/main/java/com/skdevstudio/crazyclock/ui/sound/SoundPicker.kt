package com.skdevstudio.crazyclock.ui.sound

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import com.skdevstudio.crazyclock.data.AlarmSound
import com.skdevstudio.crazyclock.data.SoundCategory
import com.skdevstudio.crazyclock.ui.components.BrandCard
import com.skdevstudio.crazyclock.ui.components.IconTile
import com.skdevstudio.crazyclock.ui.components.PrimaryButton
import com.skdevstudio.crazyclock.ui.components.SelectDot
import com.skdevstudio.crazyclock.ui.components.icon
import com.skdevstudio.crazyclock.ui.theme.Brand

/**
 * Category tabs + list of alarm sounds. Tapping a sound opens a sheet with a volume slider
 * and a preview button; "Use this sound" reports the choice through [onChoose].
 */
@Composable
fun SoundList(
    selected: String,
    volume: Float,
    onChoose: (sound: String, volume: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf<SoundCategory?>(null) /* "All" first */ }
    var sheetFor by remember { mutableStateOf<String?>(null) }
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data
            ?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            ?.let { sheetFor = it.toString() }
    }

    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CategoryChip("All", category == null) { category = null }
            SoundCategory.entries.forEach { c -> CategoryChip(c.title, category == c) { category = c } }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AlarmSound.entries.filter { category == null || it.category == category }.forEach { sound ->
                SoundRow(
                    title = sound.title,
                    subtitle = "${sound.category.title} · ${sound.description}",
                    icon = sound.category.icon,
                    selected = selected == sound.id,
                ) { sheetFor = sound.id }
            }
            if (category == null) {
                val custom = AlarmSound.find(selected) == null
                SoundRow(
                    title = if (custom) AlarmSound.titleOf(context, selected) else "Phone ringtone",
                    subtitle = if (custom) "From your phone · tap to change" else "Use any sound on your phone",
                    icon = Icons.Rounded.LibraryMusic,
                    selected = custom,
                ) {
                    ringtonePicker.launch(
                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Alarm sound")
                    )
                }
            }
        }
    }

    sheetFor?.let { sound ->
        SoundSheet(
            sound = sound,
            initialVolume = volume,
            onUse = { v ->
                onChoose(sound, v)
                sheetFor = null
            },
            onDismiss = { sheetFor = null },
        )
    }
}

@Composable
private fun CategoryChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Brand.Primary else Brand.Surface)
            .border(1.dp, if (selected) Brand.Primary else Brand.Border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        color = if (selected) Brand.OnPrimary else Brand.TextSecondary,
        style = MaterialTheme.typography.labelLarge,
    )
}

@Composable
private fun SoundRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    BrandCard(Modifier.fillMaxWidth(), selected = selected, contentPadding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, highlighted = selected, size = 44.dp)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Text, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Brand.TextMuted, maxLines = 1)
            }
            SelectDot(selected)
        }
    }
}

/** Bottom sheet: listen to a sound at the chosen volume before picking it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoundSheet(sound: String, initialVolume: Float, onUse: (Float) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val preview = remember { SoundPreview(context) }
    var volume by remember { mutableFloatStateOf(initialVolume) }
    DisposableEffect(Unit) { onDispose { preview.stop() } }
    val bundled = AlarmSound.find(sound)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Brand.Surface,
        contentColor = Brand.Text,
        dragHandle = {
            Box(Modifier.padding(top = 12.dp).size(width = 40.dp, height = 4.dp).clip(CircleShape).background(Brand.Border))
        },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                bundled?.category?.title?.uppercase() ?: "PHONE RINGTONE",
                color = Brand.TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(AlarmSound.titleOf(context, sound), style = MaterialTheme.typography.headlineMedium, color = Brand.Text)
            bundled?.let {
                Text(it.description, style = MaterialTheme.typography.bodyMedium, color = Brand.TextSecondary)
            }
            Spacer(Modifier.height(28.dp))

            PlayButton(playing = preview.playing) {
                if (preview.playing) preview.stop() else preview.play(AlarmSound.uriOf(context, sound), volume)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (preview.playing) "Playing at alarm volume" else "Tap to preview",
                color = Brand.TextMuted,
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(28.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Volume", style = MaterialTheme.typography.titleMedium, color = Brand.Text, modifier = Modifier.weight(1f))
                Text("${(volume * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = Brand.PrimaryDeep)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.VolumeDown, null, tint = Brand.TextMuted)
                Slider(
                    value = volume,
                    onValueChange = {
                        volume = it
                        preview.setVolume(it)
                    },
                    valueRange = 0.3f..1f,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = Brand.Primary,
                        activeTrackColor = Brand.Primary,
                        inactiveTrackColor = Brand.SurfaceDim,
                    ),
                )
                Icon(Icons.Rounded.VolumeUp, null, tint = Brand.TextMuted)
            }
            Text(
                "Alarms never go below 30% so you can't sleep through them.",
                color = Brand.TextMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(24.dp))
            PrimaryButton("Use this sound", onClick = { onUse(volume) })
        }
    }
}

@Composable
private fun PlayButton(playing: Boolean, onClick: () -> Unit) {
    val pulse by rememberInfiniteTransition(label = "play").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "pulse",
    )
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        if (playing) {
            Canvas(Modifier.size(132.dp)) {
                repeat(2) { i ->
                    val p = (pulse + i / 2f) % 1f
                    drawCircle(
                        Brand.Primary.copy(alpha = (1 - p) * 0.5f),
                        radius = size.minDimension / 2 * (0.6f + 0.4f * p),
                        style = Stroke(2.dp.toPx()),
                    )
                }
            }
        }
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(Brand.Primary).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "Stop preview" else "Play preview",
                tint = Brand.OnPrimary,
                modifier = Modifier.size(44.dp),
            )
        }
    }
}

/**
 * Plays a sound on the alarm audio stream at a chosen volume, so the preview sounds exactly
 * like the real alarm. The phone's original alarm volume is restored afterwards.
 */
private class SoundPreview(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val originalVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
    private var player: MediaPlayer? = null
    var playing by mutableStateOf(false)
        private set

    fun play(uri: Uri, volume: Float) {
        stop()
        setVolume(volume)
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
                start()
            }
        }.getOrNull()
        playing = player != null
    }

    fun setVolume(volume: Float) {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, (max * volume).toInt().coerceIn(1, max), 0) }
    }

    fun stop() {
        player?.run { runCatching { stop() }; release() }
        player = null
        playing = false
        runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, originalVolume, 0) }
    }
}
