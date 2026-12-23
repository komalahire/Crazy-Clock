package com.skdevstudio.crazyclock.ui.onboarding

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.width
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.skdevstudio.crazyclock.data.AlarmSound
import com.skdevstudio.crazyclock.data.Exercise
import com.skdevstudio.crazyclock.ui.components.BrandLogo
import com.skdevstudio.crazyclock.ui.components.IconTile
import com.skdevstudio.crazyclock.ui.components.MissionList
import com.skdevstudio.crazyclock.ui.components.PrimaryButton
import com.skdevstudio.crazyclock.ui.components.ScreenScaffold
import com.skdevstudio.crazyclock.ui.sound.SoundList
import com.skdevstudio.crazyclock.ui.theme.Brand
import com.skdevstudio.crazyclock.ui.theme.Space

private const val STEPS = 4

/** First-run setup: Welcome → Notifications → Alarm sound → Wake-up mission. */
@Composable
fun OnboardingScreen(onFinish: (sound: String, volume: Float, exercise: Exercise) -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var sound by rememberSaveable { mutableStateOf(AlarmSound.DEFAULT.id) }
    var volume by rememberSaveable { mutableFloatStateOf(AlarmSound.DEFAULT_VOLUME) }
    var exercise by rememberSaveable { mutableStateOf(Exercise.SQUATS) }

    // Permission state, refreshed whenever the user returns from a system dialog or Settings.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val notificationsOn = remember(refresh) { NotificationManagerCompat.from(context).areNotificationsEnabled() }
    val fullScreenOn = remember(refresh) {
        Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    }
    val cameraOn = remember(refresh) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh++
        onFinish(sound, volume, exercise)
    }
    fun openSettings(action: String) = runCatching {
        context.startActivity(Intent(action, Uri.parse("package:${context.packageName}")))
    }

    BackHandler(enabled = step > 0) { step-- }

    ScreenScaffold(
        plainFooter = true,
        header = {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp)) {
                    if (step > 0) {
                        IconButton(onClick = { step-- }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Brand.Text)
                        }
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ProgressDots(step) }
                Text(
                    "${step + 1}/$STEPS",
                    modifier = Modifier.size(48.dp).padding(top = 14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Brand.TextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        },
        footer = {
            when (step) {
                0 -> PrimaryButton("Get started", onClick = { step = 1 }, accent = true)
                1 -> {
                    when {
                        !notificationsOn -> PrimaryButton("Allow notifications", accent = true, onClick = {
                            if (Build.VERSION.SDK_INT >= 33) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        })
                        !fullScreenOn -> PrimaryButton("Allow full-screen alarms", accent = true, onClick = {
                            openSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                        })
                        else -> PrimaryButton("Continue", onClick = { step = 2 }, accent = true)
                    }
                    if (!notificationsOn || !fullScreenOn) SkipLink { step = 2 }
                }
                2 -> PrimaryButton("Continue", onClick = { step = 3 }, accent = true)
                else -> {
                    if (cameraOn) {
                        PrimaryButton("Finish setup", onClick = { onFinish(sound, volume, exercise) }, accent = true)
                    } else {
                        PrimaryButton("Allow camera & finish", onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) }, accent = true)
                    }
                }
            }
        },
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val forward = targetState > initialState
                (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
            },
            modifier = Modifier.fillMaxSize(),
            label = "onboarding",
        ) { s ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.page, vertical = Space.s),
            ) {
                when (s) {
                    0 -> WelcomeStep()
                    1 -> NotificationsStep(notificationsOn, fullScreenOn)
                    2 -> {
                        StepTitle("Choose your alarm sound", "Tap a sound to preview it and set the volume.")
                        SoundList(selected = sound, volume = volume, onChoose = { s2, v -> sound = s2; volume = v })
                    }
                    else -> {
                        StepTitle("Choose your wake-up mission", "This is what you'll do to stop the alarm. You can change it for each alarm.")
                        MissionList(selected = exercise, onSelect = { exercise = it })
                        Spacer(Modifier.height(Space.xl))
                        InfoRow(
                            Icons.Rounded.PhotoCamera,
                            "Your camera counts the reps",
                            "Everything runs on your phone. No photos or video are saved or uploaded.",
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Slim dots; the current step stretches into a pill. */
@Composable
private fun ProgressDots(step: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.xs + 2.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(STEPS) { i ->
            val width by animateDpAsState(if (i == step) 24.dp else 6.dp, label = "dot")
            val color by animateColorAsState(if (i <= step) Brand.Primary else Brand.SurfaceDim, label = "dot-c")
            Box(Modifier.width(width).height(6.dp).clip(CircleShape).background(color))
        }
    }
}

/** The logo floating on a soft orange glow. */
@Composable
private fun GlowHero(content: @Composable () -> Unit) {
    Box(Modifier.size(176.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.radialGradient(listOf(Brand.Primary.copy(alpha = 0.28f), Brand.Primary.copy(alpha = 0f))),
                CircleShape,
            )
        )
        content()
    }
}

@Composable
private fun WelcomeStep() {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        GlowHero { BrandLogo(size = 104.dp) }
        Text(
            "No more snoozing.\nOwn your day.",
            style = MaterialTheme.typography.headlineLarge.copy(fontSize = 34.sp, lineHeight = 40.sp),
            color = Brand.Text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Space.m))
        Text(
            "The alarm that only stops when you finish a quick workout.",
            style = MaterialTheme.typography.bodyLarge,
            color = Brand.TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = Space.l),
        )
        Spacer(Modifier.height(Space.xl))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brand.Surface).padding(Space.l + Space.xs),
            verticalArrangement = Arrangement.spacedBy(Space.l + Space.xs),
        ) {
            InfoRow(Icons.Rounded.Alarm, "An alarm you can't snooze", "It keeps ringing until you're out of bed.")
            InfoRow(Icons.Rounded.FitnessCenter, "Wake up with a workout", "Squats, push-ups or jumping jacks turn it off.")
            InfoRow(Icons.Rounded.Shield, "AI checks every rep", "Half reps don't count. Nothing leaves your phone.")
        }
    }
}

@Composable
private fun NotificationsStep(notificationsOn: Boolean, fullScreenOn: Boolean) {
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        GlowHero {
            Box(
                Modifier.size(104.dp).clip(CircleShape).background(Brand.Primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.NotificationsActive, null, tint = Color.White, modifier = Modifier.size(48.dp))
            }
        }
        StepTitle(
            "Make sure your alarm rings",
            "Allow these so your alarm rings on time and opens over the lock screen, even when the app is closed.",
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brand.Surface).padding(horizontal = Space.l + Space.xs),
        ) {
            PermissionRow(Icons.Rounded.Notifications, "Notifications", "To ring and show the alarm", notificationsOn)
            if (Build.VERSION.SDK_INT >= 34) {
                HorizontalDivider(color = Brand.Border)
                PermissionRow(Icons.Rounded.Fullscreen, "Full-screen alarms", "To open over the lock screen", fullScreenOn)
            }
        }
    }
}

@Composable
private fun PermissionRow(icon: ImageVector, title: String, subtitle: String, granted: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.l), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, highlighted = granted, size = 40.dp)
        Column(Modifier.weight(1f).padding(horizontal = Space.l)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Text)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Brand.TextMuted)
        }
        if (granted) {
            Icon(Icons.Rounded.CheckCircle, "Allowed", tint = Brand.Primary)
        } else {
            Text(
                "Needed",
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Brand.PrimarySoft).padding(horizontal = Space.s + 2.dp, vertical = Space.xs),
                color = Brand.PrimaryDeep,
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
            )
        }
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.headlineLarge, color = Brand.Text)
    Spacer(Modifier.height(Space.s))
    Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = Brand.TextMuted)
    Spacer(Modifier.height(Space.xl))
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, size = 40.dp)
        Column(Modifier.weight(1f).padding(start = Space.l)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Brand.Text)
            Spacer(Modifier.height(2.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = Brand.TextMuted)
        }
    }
}

@Composable
private fun SkipLink(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(top = Space.xs)) {
        Text("Skip for now", color = Brand.TextMuted, style = MaterialTheme.typography.labelLarge)
    }
}
