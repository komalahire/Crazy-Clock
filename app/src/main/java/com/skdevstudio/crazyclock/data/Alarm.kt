package com.skdevstudio.crazyclock.data

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

@Serializable
data class Alarm(
    val id: Long,
    val hour: Int,
    val minute: Int,
    /** ISO day numbers (1 = Monday … 7 = Sunday). Empty means "ring once". */
    val days: Set<Int> = emptySet(),
    val enabled: Boolean = true,
    /** The wake-up mission; it can still be changed while the alarm rings. */
    val exercise: Exercise = Exercise.SQUATS,
    val reps: Int = 10,
    /** A bundled [AlarmSound] id, or a phone ringtone URI. */
    val sound: String = AlarmSound.DEFAULT.id,
    /** 0..1 share of the phone's alarm volume. */
    val volume: Float = AlarmSound.DEFAULT_VOLUME,
    val label: String = "",
) {
    val time: LocalTime get() = LocalTime.of(hour, minute)

    /** Reps clamped to the allowed range, so older alarms with fewer reps still need 5. */
    val challengeReps: Int get() = reps.coerceIn(MIN_REPS, MAX_REPS)

    companion object {
        /** Every challenge needs at least this many reps, so it really wakes you up. */
        const val MIN_REPS = 5
        const val MAX_REPS = 50
    }

    /** The next moment this alarm will ring, counting from [now]. */
    fun nextTrigger(now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        var candidate = now.toLocalDate().atTime(time)
        if (!candidate.isAfter(now)) candidate = candidate.plusDays(1)
        if (days.isEmpty()) return candidate
        while (candidate.dayOfWeek.value !in days) candidate = candidate.plusDays(1)
        return candidate
    }

    fun repeatSummary(): String = when {
        days.isEmpty() -> "Once"
        days.size == 7 -> "Every day"
        days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
        days == setOf(6, 7) -> "Weekends"
        else -> days.sorted().joinToString(" ") { DayOfWeek.of(it).shortName() }
    }
}

fun DayOfWeek.shortName(): String = name.take(3).lowercase().replaceFirstChar { it.uppercase() }

/** "7 hours 32 minutes" style countdown for the alarm editor. */
fun formatCountdownLong(from: LocalDateTime, to: LocalDateTime): String {
    val total = Duration.between(from, to).toMinutes().coerceAtLeast(1)
    val d = total / (24 * 60)
    val h = total / 60 % 24
    val m = total % 60
    fun unit(n: Long, word: String) = if (n == 1L) "1 $word" else "$n ${word}s"
    return listOfNotNull(
        unit(d, "day").takeIf { d > 0 },
        unit(h, "hour").takeIf { h > 0 },
        unit(m, "minute").takeIf { m > 0 && d == 0L },
    ).joinToString(" ")
}

/** Confirmation shown after saving, like the phone's own clock: "Alarm set for 2 hours 5 minutes from now". */
fun alarmSetMessage(alarm: Alarm, now: LocalDateTime = LocalDateTime.now()): String {
    val seconds = Duration.between(now, alarm.nextTrigger(now)).seconds
    if (seconds < 60) return "Alarm set for less than 1 minute from now"
    val total = seconds / 60
    val d = total / (24 * 60)
    val h = total / 60 % 24
    val m = total % 60
    fun unit(n: Long, word: String) = if (n == 1L) "1 $word" else "$n ${word}s"
    val parts = listOfNotNull(
        unit(d, "day").takeIf { d > 0 },
        unit(h, "hour").takeIf { h > 0 },
        unit(m, "minute").takeIf { m > 0 },
    )
    return "Alarm set for ${parts.joinToString(" ")} from now"
}
