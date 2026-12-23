package com.skdevstudio.crazyclock.ui.challenge

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import com.skdevstudio.crazyclock.R
import com.skdevstudio.crazyclock.data.AlarmSound
import com.skdevstudio.crazyclock.data.Exercise
import com.skdevstudio.crazyclock.pose.BodyPose
import com.skdevstudio.crazyclock.pose.CounterState
import com.skdevstudio.crazyclock.pose.PoseAnalyzer
import com.skdevstudio.crazyclock.pose.RepCounter
import com.skdevstudio.crazyclock.ui.components.BrandCard
import com.skdevstudio.crazyclock.ui.components.BrandLogo
import com.skdevstudio.crazyclock.ui.components.IconTile
import com.skdevstudio.crazyclock.ui.components.PrimaryButton
import com.skdevstudio.crazyclock.ui.components.icon
import androidx.compose.material.icons.rounded.PhotoCamera
import com.skdevstudio.crazyclock.ui.theme.Brand

private enum class Phase { SETUP, COUNTDOWN, ACTIVE, DONE }

private const val EMERGENCY_DELAY_MS = 5 * 60 * 1000L

@Composable
fun ChallengeScreen(
    exercise: Exercise,
    targetReps: Int,
    onClose: () -> Unit,
    onFinished: () -> Unit,
    alarmMode: Boolean = false,
    onCompleted: () -> Unit = {},
) {
    val context = LocalContext.current
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasCamera = it }

    if (hasCamera) {
        ActiveChallenge(exercise, targetReps, alarmMode, onClose, onCompleted, onFinished)
    } else {
        CameraPermissionPrompt(
            exercise,
            onAllow = { launcher.launch(Manifest.permission.CAMERA) },
            onClose = onClose.takeUnless { alarmMode },
        )
    }
}

@Composable
private fun ActiveChallenge(
    exercise: Exercise,
    target: Int,
    alarmMode: Boolean,
    onClose: () -> Unit,
    onCompleted: () -> Unit,
    onFinished: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var phase by remember { mutableStateOf(Phase.SETUP) }
    var pose by remember { mutableStateOf<BodyPose?>(null) }
    var mirror by remember { mutableStateOf(true) }
    var state by remember { mutableStateOf(CounterState()) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var finishedAt by remember { mutableLongStateOf(0L) }
    val counter = remember { RepCounter.forExercise(exercise) }

    val analyzer = remember {
        PoseAnalyzer { detected ->
            pose = detected
            if (phase == Phase.ACTIVE) {
                state = counter.update(detected, SystemClock.elapsedRealtime())
                if (state.reps >= target) {
                    finishedAt = SystemClock.elapsedRealtime()
                    phase = Phase.DONE
                }
            }
        }
    }
    DisposableEffect(analyzer) { onDispose { analyzer.close() } }

    LaunchedEffect(phase) {
        if (phase == Phase.DONE) onCompleted()
    }

    // Safety valve for alarms: after 5 minutes an emergency stop appears (long-press to use).
    var emergencyAvailable by remember { mutableStateOf(false) }
    if (alarmMode) {
        LaunchedEffect(Unit) {
            delay(EMERGENCY_DELAY_MS)
            emergencyAvailable = true
        }
    }

    LaunchedEffect(state.reps) {
        if (state.reps > 0) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    // Only a confirmed, complete body counts as "found"; ML Kit's guesses from a hand don't.
    // While exercising, the counter's own tracking decides (it follows the body mid-squat).
    val realBody = if (phase == Phase.ACTIVE) state.bodyVisible else counter.isRealBody(pose)
    val framingHint = counter.framingHint(pose)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        CameraPreview(analyzer, onFrontCamera = { mirror = it }, modifier = Modifier.fillMaxSize())
        // Body lines are always white; colour is used only for counting (ring and depth bar).
        SkeletonOverlay(pose, mirror, Color.White, tracked = realBody)

        // Soft dark gradients so text stays readable over any camera image.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.55f),
                    0.25f to Color.Transparent,
                    0.7f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.7f),
                )
            )
        )

        // Top bar
        Row(
            Modifier.statusBarsPadding().fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (phase != Phase.DONE) {
                IconButton(onClick = onClose, modifier = Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.4f))) {
                    // In alarm mode this returns to the challenge picker; the alarm keeps ringing.
                    if (alarmMode) Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Change challenge", tint = Color.White)
                    else Icon(Icons.Rounded.Close, "Close", tint = Color.White)
                }
            }
            Icon(exercise.icon, null, tint = Color.White, modifier = Modifier.padding(start = 12.dp).size(22.dp))
            Text(
                exercise.title,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
            BodyStatus(realBody)
        }

        when (phase) {
            Phase.SETUP -> SetupSheet(
                exercise = exercise,
                target = target,
                alarmMode = alarmMode,
                bodyVisible = realBody,
                hint = framingHint,
                onReady = { phase = Phase.COUNTDOWN },
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            Phase.COUNTDOWN -> Countdown(
                onDone = {
                    startedAt = SystemClock.elapsedRealtime()
                    phase = Phase.ACTIVE
                },
                modifier = Modifier.align(Alignment.Center),
            )

            Phase.ACTIVE -> {
                RepRing(
                    state.reps, target,
                    Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 72.dp),
                )
                DepthMeter(
                    state.depth,
                    Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
                )
                FeedbackPill(
                    state.feedback, state.tone,
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 40.dp),
                )
            }

            Phase.DONE -> {}
        }

        if (emergencyAvailable && phase != Phase.DONE) {
            EmergencyStop(
                onStop = {
                    finishedAt = SystemClock.elapsedRealtime()
                    onCompleted()
                    onFinished()
                },
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 236.dp),
            )
        }

        AnimatedVisibility(phase == Phase.DONE, enter = fadeIn(), exit = fadeOut()) {
            SuccessOverlay(exercise, target, durationMs = finishedAt - startedAt, onDone = onFinished)
        }
    }
}

@Composable
private fun BodyStatus(visible: Boolean) {
    val color by animateColorAsState(if (visible) Color(0xFF6EE7A0) else Color(0xFFFF8A80), label = "status")
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(
            if (visible) "Tracking" else "No body",
            modifier = Modifier.padding(start = 8.dp),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SetupSheet(
    exercise: Exercise,
    target: Int,
    alarmMode: Boolean,
    bodyVisible: Boolean,
    hint: String?,
    onReady: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.navigationBarsPadding().padding(16.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(Brand.Surface)
                .padding(24.dp),
        ) {
            if (alarmMode) {
                Text("Time to wake up!", style = MaterialTheme.typography.headlineMedium, color = Brand.PrimaryDeep)
                Spacer(Modifier.height(4.dp))
                Text(
                    "The alarm stops when you finish $target ${exercise.title.lowercase()}.",
                    color = Brand.Text,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(10.dp))
            } else {
                Text("Get in position", style = MaterialTheme.typography.headlineMedium, color = Brand.Text)
                Spacer(Modifier.height(6.dp))
            }
            Text(exercise.setupHint, color = Brand.TextSecondary, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                InfoTile("Goal", "$target reps", Brand.Primary, Modifier.weight(1f))
                InfoTile(
                    "Camera",
                    if (bodyVisible) "Body found ✓" else "Searching…",
                    if (bodyVisible) Brand.Primary else Brand.Primary,
                    Modifier.weight(1f),
                )
            }
            if (!bodyVisible && hint != null) {
                Spacer(Modifier.height(12.dp))
                Text(hint, color = Brand.PrimaryDeep, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = if (bodyVisible) "I'm ready — start!" else "Start anyway",
                onClick = onReady,
            )
        }
    }
}

@Composable
private fun InfoTile(label: String, value: String, accent: Color, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(14.dp),
    ) {
        Text(label.uppercase(), color = Brand.TextMuted, style = MaterialTheme.typography.labelMedium)
        AnimatedContent(value, label = "tile") {
            Text(it, color = accent, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun Countdown(onDone: () -> Unit, modifier: Modifier) {
    var count by remember { mutableIntStateOf(3) }
    LaunchedEffect(Unit) {
        while (count > 0) {
            delay(900)
            count--
        }
        onDone()
    }
    AnimatedContent(
        targetState = count,
        transitionSpec = { (scaleIn(initialScale = 2f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.5f) + fadeOut()) },
        modifier = modifier,
        label = "countdown",
    ) { n ->
        Text(
            if (n > 0) "$n" else "GO!",
            fontSize = 120.sp,
            fontWeight = FontWeight.Light,
            color = Color.White,
        )
    }
}

@Composable
private fun SuccessOverlay(exercise: Exercise, reps: Int, durationMs: Long, onDone: () -> Unit) {
    val seconds = (durationMs / 1000).coerceAtLeast(0)
    SuccessSound()
    Box(Modifier.fillMaxSize().background(Brand.Primary)) {
        Confetti()
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            var shown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { shown = true }
            AnimatedVisibility(shown, enter = scaleIn(initialScale = 0.3f) + fadeIn()) {
                BrandLogo(size = 120.dp, onBrand = true)
            }
            Spacer(Modifier.height(12.dp))
            Text("You're awake!", style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp), color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                "Mission complete. Now go own your day.",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            AnimatedVisibility(shown, enter = slideInVertically { it } + fadeIn()) {
                BrandCard(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Stat("$reps", exercise.title)
                        Stat("%d:%02d".format(seconds / 60, seconds % 60), "Time")
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            PrimaryButton("Start my day", onDone, inverted = true)
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineLarge, color = Brand.PrimaryDeep)
        Text(label, color = Brand.TextMuted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CameraPermissionPrompt(exercise: Exercise, onAllow: () -> Unit, onClose: (() -> Unit)?) {
    Box(Modifier.fillMaxSize().background(Brand.Background)) {
        if (onClose != null) {
            IconButton(onClick = onClose, modifier = Modifier.statusBarsPadding().padding(12.dp)) {
                Icon(Icons.Rounded.Close, "Close", tint = Brand.Text)
            }
        }
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconTile(Icons.Rounded.PhotoCamera, size = 96.dp)
            Spacer(Modifier.height(16.dp))
            Text(
                "Let Crazy Clock see your ${exercise.title.lowercase()}",
                style = MaterialTheme.typography.headlineMedium,
                color = Brand.Text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "The camera counts your reps by tracking your body. Everything runs on your phone — no video is ever saved or uploaded.",
                color = Brand.TextSecondary,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
            PrimaryButton("Allow camera", onAllow)
        }
    }
}

@Composable
private fun EmergencyStop(onStop: () -> Unit, modifier: Modifier) {
    Text(
        "Can't exercise? Long-press to stop",
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.55f))
            .pointerInput(Unit) { detectTapGestures(onLongPress = { onStop() }) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        color = Brand.TextSecondary,
        fontSize = 13.sp,
    )
}

/** Plays the calm "Morning glow" chime once, shortly after the alarm sound has stopped. */
@Composable
private fun SuccessSound() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        handler.postDelayed({
            runCatching {
                player.setDataSource(context, AlarmSound.rawUri(context, R.raw.success_glow))
                player.setVolume(SUCCESS_VOLUME, SUCCESS_VOLUME)
                player.prepare()
                player.start()
            }
        }, SUCCESS_SOUND_DELAY_MS)
        onDispose {
            handler.removeCallbacksAndMessages(null)
            runCatching { player.stop() }
            player.release()
        }
    }
}

private const val SUCCESS_SOUND_DELAY_MS = 400L
private const val SUCCESS_VOLUME = 0.55f
