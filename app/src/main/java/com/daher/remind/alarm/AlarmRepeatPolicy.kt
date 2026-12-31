package com.daher.remind.alarm

import com.daher.remind.data.Reminder

object AlarmRepeatPolicy {
    fun shouldScheduleNext(reminder: Reminder, ringsSoFar: Int): Boolean =
        reminder.repeatIntervalMinutes > 0 &&
            (reminder.maxRings == 0 || ringsSoFar < reminder.maxRings)
}
