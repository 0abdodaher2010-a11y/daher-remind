package com.daher.remind.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.daher.remind.data.RemindDatabase
import com.daher.remind.data.Reminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, -1)
        if (id < 1) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = RemindDatabase.get(context).reminders()
                val reminder = dao.getById(id) ?: return@launch
                when (intent.action) {
                    ReminderNotifications.ACTION_COMPLETE -> {
                        dao.setCompleted(id, completed = true, enabled = false)
                        stopAlert(context, id)
                        AlarmScheduler.cancel(context, id)
                    }
                    ReminderNotifications.ACTION_SNOOZE -> {
                        AlarmScheduler.cancelKind(context, id, AlarmScheduler.REPEAT)
                        AlarmScheduler.cancelKind(context, id, AlarmScheduler.SNOOZE)
                        dao.resetRings(id)
                        AlarmScheduler.scheduleSnooze(
                            context,
                            id,
                            intent.getIntExtra(ReminderNotifications.EXTRA_SNOOZE_MINUTES, 5)
                        )
                        stopAlert(context, id)
                    }
                    ReminderNotifications.ACTION_STOP_SOUND -> {
                        AlertAudioService.stopIfCurrent(context, id)
                        ReminderNotifications.cancel(context, id)
                    }
                    AlarmScheduler.ACTION_FIRE -> fire(context, dao, reminder, intent)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun fire(
        context: Context,
        dao: com.daher.remind.data.ReminderDao,
        reminder: Reminder,
        intent: Intent
    ) {
        if (!reminder.enabled || reminder.completed) return
        val kind = intent.getIntExtra(AlarmScheduler.EXTRA_KIND, AlarmScheduler.MAIN)
        val count = if (kind == AlarmScheduler.MAIN) 1 else reminder.ringsSoFar + 1
        dao.updateRings(reminder.id, count)
        if (kind == AlarmScheduler.MAIN) {
            AlarmScheduler.cancelKind(context, reminder.id, AlarmScheduler.REPEAT)
            if (reminder.repeatDaysMask != 0) {
                val next = nextOccurrence(reminder.triggerAtMillis, reminder.repeatDaysMask)
                dao.updateNextTrigger(reminder.id, next, count)
                AlarmScheduler.schedule(context, reminder.id, AlarmScheduler.MAIN, next)
            }
        }
        if (AlarmRepeatPolicy.shouldScheduleNext(reminder, count)) {
            AlarmScheduler.scheduleNextRepeat(context, reminder)
        }
        val serviceIntent = Intent(context, AlertAudioService::class.java)
            .setAction(AlertAudioService.ACTION_START)
            .putExtra(AlarmScheduler.EXTRA_ID, reminder.id)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(context, serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }

    private fun stopAlert(context: Context, id: Int) {
        ReminderNotifications.cancel(context, id)
        AlertAudioService.stopIfCurrent(context, id)
    }

    private fun nextOccurrence(current: Long, daysMask: Int): Long {
        val base = Calendar.getInstance().apply { timeInMillis = current }
        val hour = base.get(Calendar.HOUR_OF_DAY)
        val minute = base.get(Calendar.MINUTE)
        for (offset in 1..7) {
            val candidate = Calendar.getInstance().apply {
                timeInMillis = current
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val bit = 1 shl (candidate.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY)
            if (daysMask and bit != 0) return candidate.timeInMillis
        }
        return current + AlarmManagerDay
    }

    private companion object {
        const val AlarmManagerDay = 24 * 60 * 60 * 1000L
    }
}
