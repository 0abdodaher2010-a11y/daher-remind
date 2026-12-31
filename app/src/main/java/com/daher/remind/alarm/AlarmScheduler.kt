package com.daher.remind.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.daher.remind.data.Reminder

object AlarmScheduler {
    const val EXTRA_ID = "reminder_id"
    const val EXTRA_KIND = "alarm_kind"
    const val ACTION_FIRE = "com.daher.remind.FIRE"
    const val MAIN = 0
    const val REPEAT = 1
    const val SNOOZE = 2

    fun schedule(context: Context, reminderId: Int, kind: Int, atMillis: Long) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val pending = pendingIntent(context, reminderId, kind) ?: return
        val time = maxOf(atMillis, System.currentTimeMillis() + 1_000L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending)
        } else {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pending)
        }
    }

    fun scheduleMain(context: Context, reminder: Reminder) {
        schedule(context, reminder.id, MAIN, reminder.triggerAtMillis)
    }

    fun scheduleNextRepeat(context: Context, reminder: Reminder) {
        if (reminder.repeatIntervalMinutes <= 0) return
        schedule(
            context,
            reminder.id,
            REPEAT,
            System.currentTimeMillis() + reminder.repeatIntervalMinutes * 60_000L
        )
    }

    fun scheduleSnooze(context: Context, reminderId: Int, minutes: Int) {
        schedule(context, reminderId, SNOOZE, System.currentTimeMillis() + minutes * 60_000L)
    }

    fun cancel(context: Context, reminderId: Int) {
        listOf(MAIN, REPEAT, SNOOZE).forEach { cancelKind(context, reminderId, it) }
    }

    fun cancelKind(context: Context, reminderId: Int, kind: Int) {
        val manager = context.getSystemService(AlarmManager::class.java)
        pendingIntent(context, reminderId, kind)?.let(manager::cancel)
    }

    private fun pendingIntent(context: Context, reminderId: Int, kind: Int): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_FIRE)
            .putExtra(EXTRA_ID, reminderId)
            .putExtra(EXTRA_KIND, kind)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, reminderId * 4 + kind, intent, flags)
    }
}
