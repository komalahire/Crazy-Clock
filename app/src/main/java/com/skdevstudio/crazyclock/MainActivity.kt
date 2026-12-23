package com.skdevstudio.crazyclock

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.skdevstudio.crazyclock.alarm.AlarmService
import com.skdevstudio.crazyclock.data.Exercise
import com.skdevstudio.crazyclock.data.alarmSetMessage
import com.skdevstudio.crazyclock.ui.AlarmViewModel
import com.skdevstudio.crazyclock.ui.challenge.ChallengeScreen
import com.skdevstudio.crazyclock.ui.edit.EditAlarmScreen
import com.skdevstudio.crazyclock.ui.home.HomeScreen
import com.skdevstudio.crazyclock.ui.home.SetupWarning
import com.skdevstudio.crazyclock.ui.onboarding.OnboardingScreen
import com.skdevstudio.crazyclock.ui.theme.Brand
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.skdevstudio.crazyclock.ui.settings.SettingsScreen
import com.skdevstudio.crazyclock.ui.theme.CrazyClockTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CrazyClockTheme {
                // Status bar icons: dark on light mode, light on dark mode.
                val dark = Brand.palette.isDark
                LaunchedEffect(dark) {
                    val transparent = android.graphics.Color.TRANSPARENT
                    val style = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                CrazyClockApp()
            }
        }
    }
}

private val RUNTIME_PERMISSIONS = buildList {
    add(Manifest.permission.CAMERA)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

@Composable
private fun CrazyClockApp(vm: AlarmViewModel = viewModel()) {
    val context = LocalContext.current
    val nav = rememberNavController()
    val alarms by vm.alarms.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ringing by AlarmService.ringing.collectAsStateWithLifecycle()

    // Re-check permissions every time the user comes back to the app (e.g. from Settings).
    var resumeCount by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumeCount++
        onPauseOrDispose { }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        resumeCount++
    }
    val setupWarning = remember(resumeCount) {
        setupWarning(context) { permissionLauncher.launch(RUNTIME_PERMISSIONS) }
    }

    LaunchedEffect(Unit) { vm.rescheduleAll() }
    // If an alarm is ringing, opening the app always leads to the challenge.
    LaunchedEffect(ringing) {
        if (ringing != null) context.startActivity(AlarmService.challengeIntent(context))
    }

    val current = settings ?: return Box(Modifier.fillMaxSize().background(Brand.Background))
    if (!current.onboarded) {
        OnboardingScreen(onFinish = vm::completeOnboarding)
        return
    }

    NavHost(
        navController = nav,
        startDestination = "home",
        enterTransition = { slideInHorizontally { it / 4 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally { it / 4 } + fadeOut() },
    ) {
        composable("home") {
            HomeScreen(
                alarms = alarms.orEmpty(),
                onAddAlarm = { nav.navigate("edit/-1") },
                onEditAlarm = { nav.navigate("edit/${it.id}") },
                onToggleAlarm = { alarm, enabled -> vm.setEnabled(alarm.id, enabled) },
                onPractice = { nav.navigate("challenge/${it.name}/5") },
                onOpenSettings = { nav.navigate("settings") },
                setupWarning = setupWarning,
            )
        }
        composable("settings") {
            SettingsScreen(onBack = { nav.popBackStack() })
        }
        composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: -1L
            val list = alarms ?: return@composable
            EditAlarmScreen(
                existing = list.find { it.id == id },
                defaults = current,
                onSave = {
                    permissionLauncher.launch(RUNTIME_PERMISSIONS)
                    vm.save(it)
                    Toast.makeText(context, alarmSetMessage(it), Toast.LENGTH_SHORT).show()
                    nav.popBackStack()
                },
                onDelete = {
                    vm.delete(it.id)
                    nav.popBackStack()
                },
                onTest = {
                    permissionLauncher.launch(RUNTIME_PERMISSIONS)
                    vm.test(it)
                    Toast.makeText(context, "Alarm rings in 10 seconds — try locking your phone!", Toast.LENGTH_LONG).show()
                },
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            "challenge/{exercise}/{reps}",
            arguments = listOf(navArgument("reps") { type = NavType.IntType }),
        ) { entry ->
            ChallengeScreen(
                exercise = Exercise.valueOf(entry.arguments?.getString("exercise") ?: Exercise.SQUATS.name),
                targetReps = entry.arguments?.getInt("reps") ?: 5,
                onClose = { nav.popBackStack() },
                onFinished = { nav.popBackStack() },
            )
        }
    }
}

/** The most important missing permission, if any, explained in plain words. */
private fun setupWarning(context: Context, requestPermissions: () -> Unit): SetupWarning? {
    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    fun openSettings(action: String) = runCatching {
        context.startActivity(Intent(action, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
        return SetupWarning(
            "Notifications are off",
            "Crazy Clock needs notifications to ring your alarm and open the challenge.",
            "Allow notifications",
        ) {
            if (Build.VERSION.SDK_INT >= 33) requestPermissions()
            else openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        }
    }
    if (!granted(Manifest.permission.CAMERA)) {
        return SetupWarning(
            "Camera not allowed",
            "The camera counts your reps. Without it, you can't finish the challenge to stop the alarm.",
            "Allow camera",
            requestPermissions,
        )
    }
    if (Build.VERSION.SDK_INT >= 34 && !context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
        return SetupWarning(
            "Full-screen alarms are off",
            "Allow this so the challenge opens over your lock screen when the alarm rings.",
            "Open settings",
        ) { openSettings(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT) }
    }
    return null
}
