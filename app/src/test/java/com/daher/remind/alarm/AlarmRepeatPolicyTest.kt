package com.daher.remind.alarm

import com.daher.remind.data.Reminder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmRepeatPolicyTest {
    private fun reminder(interval: Int, limit: Int) = Reminder(
        title = "Task",
        triggerAtMillis = 1L,
        repeatIntervalMinutes = interval,
        maxRings = limit
    )

    @Test
    fun continuousRepeatsContinueUntilAction() {
        assertTrue(AlarmRepeatPolicy.shouldScheduleNext(reminder(interval = 5, limit = 0), ringsSoFar = 25))
    }

    @Test
    fun finiteRepeatsStopAtConfiguredRingCount() {
        val reminder = reminder(interval = 1, limit = 3)
        assertTrue(AlarmRepeatPolicy.shouldScheduleNext(reminder, ringsSoFar = 2))
        assertFalse(AlarmRepeatPolicy.shouldScheduleNext(reminder, ringsSoFar = 3))
    }

    @Test
    fun singleAlertDoesNotScheduleAnotherAlarm() {
        assertFalse(AlarmRepeatPolicy.shouldScheduleNext(reminder(interval = 0, limit = 0), ringsSoFar = 1))
    }
}
