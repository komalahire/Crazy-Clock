package com.skdevstudio.crazyclock.alarm

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.skdevstudio.crazyclock.data.Exercise
import com.skdevstudio.crazyclock.ui.challenge.ChallengeScreen
import com.skdevstudio.crazyclock.ui.ringing.ChallengePicker
import com.skdevstudio.crazyclock.ui.ringing.RingingScreen
import com.skdevstudio.crazyclock.ui.theme.CrazyClockTheme

/**
 * Shown while an alarm rings: Ringing → (Stop) → the alarm's mission (switchable) → Do the reps.
 * Opens over the lock screen and ignores Back. The sound stops only when the challenge is completed.
 */
class AlarmActivity : ComponentActivity() {

    private var stopPressed by mutableStateOf(false)
    private var exercise by mutableStateOf<Exercise?>(null)
    private var picking by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Opened by the alarm itself the service may still be starting, so the alarm also comes in the intent.
        val alarm = AlarmService.ringing.value ?: AlarmScheduler.alarmFrom(intent) ?: return finish()

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        // Back toggles between the challenge and the mission picker, but never dismisses the alarm.
        onBackPressedDispatcher.addCallback(this) { picking = stopPressed && !picking }

        setContent {
            CrazyClockTheme {
                val step = when {
                    !stopPressed -> 0
                    picking -> 1
                    else -> 2
                }
                AnimatedContent(step, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "alarm-step") { s ->
                    val mission = exercise ?: alarm.exercise
                    when (s) {
                        0 -> RingingScreen(alarm, onStop = { stopPressed = true })
                        1 -> ChallengePicker(
                            alarm,
                            current = mission,
                            onPick = {
                                exercise = it
                                picking = false
                            },
                            onBack = { picking = false },
                        )
                        else -> ChallengeScreen(
                            exercise = mission,
                            targetReps = alarm.challengeReps,
                            alarmMode = true,
                            onClose = { picking = true },
                            onCompleted = { AlarmService.stop(this@AlarmActivity) },
                            onFinished = { finish() },
                        )
                    }
                }
            }
        }
    }
}
