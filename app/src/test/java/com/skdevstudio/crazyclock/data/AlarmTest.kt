package com.skdevstudio.crazyclock.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class AlarmTest {
    // Wednesday 7 Oct 2026
    private fun at(h: Int, m: Int, s: Int = 0) = LocalDateTime.of(2026, 10, 7, h, m, s)
    private val weekdays = setOf(1, 2, 3, 4, 5)

    @Test fun alarmLessThanAMinuteAwayRingsToday() =
        assertEquals(at(23, 11), Alarm(1, 23, 11, weekdays).nextTrigger(at(23, 10, 20)))

    @Test fun alarmAFewMinutesAwayRingsToday() =
        assertEquals(at(23, 14), Alarm(1, 23, 14, weekdays).nextTrigger(at(23, 13, 30)))

    @Test fun alarmSavedDuringItsOwnMinuteMovesToNextWeekday() =
        assertEquals(LocalDateTime.of(2026, 10, 8, 23, 11), Alarm(1, 23, 11, weekdays).nextTrigger(at(23, 11, 15)))

    @Test fun fridayWeekdayAlarmSkipsToMonday() =
        assertEquals(LocalDateTime.of(2026, 10, 12, 6, 30), Alarm(1, 6, 30, weekdays).nextTrigger(LocalDateTime.of(2026, 10, 9, 7, 0)))

    @Test fun messageUnderOneMinute() =
        assertEquals("Alarm set for less than 1 minute from now", alarmSetMessage(Alarm(1, 23, 11, weekdays), at(23, 10, 20)))

    @Test fun messageMinutes() =
        assertEquals("Alarm set for 2 minutes from now", alarmSetMessage(Alarm(1, 23, 14, weekdays), at(23, 12, 0)))

    @Test fun messageNextDay() =
        assertEquals("Alarm set for 23 hours 59 minutes from now", alarmSetMessage(Alarm(1, 23, 11, weekdays), at(23, 11, 15)))

    @Test fun repsBelowFiveBecomeFive() = assertEquals(5, Alarm(1, 6, 30, reps = 2).challengeReps)

    @Test fun repsAboveFiftyBecomeFifty() = assertEquals(50, Alarm(1, 6, 30, reps = 100).challengeReps)

    @Test fun repsInRangeStay() = assertEquals(12, Alarm(1, 6, 30, reps = 12).challengeReps)
}
