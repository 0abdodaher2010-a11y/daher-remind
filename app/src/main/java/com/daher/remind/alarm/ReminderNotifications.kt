package com.daher.remind.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.daher.remind.R
import com.daher.remind.data.Reminder
import com.daher.remind.ui.AlarmActivity

object ReminderNotifications {
    const val CHANNEL_ID = "daher_reminders"
    private const val SILENT_CHANNEL_ID = "daher_reminders_silent"
    const val ACTION_COMPLETE = "com.daher.remind.COMPLETE"
    const val ACTION_SNOOZE = "com.daher.remind.SNOOZE"
    const val ACTION_STOP_SOUND = "com.daher.remind.STOP_SOUND"
    const val EXTRA_SNOOZE_MINUTES = "snooze_minutes"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        listOf(CHANNEL_ID to true, SILENT_CHANNEL_ID to false).forEach { (id, vibration) ->
            val channel = NotificationChannel(
                id,
                context.getString(R.string.notification_channel),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_description)
                setSound(null, null)
                enableVibration(vibration)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun build(context: Context, reminder: Reminder, vibration: Boolean = true): Notification {
        val fullScreen = PendingIntent.getActivity(
            context,
            reminder.id,
            Intent(context, AlarmActivity::class.java)
                .putExtra(AlarmScheduler.EXTRA_ID, reminder.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, if (vibration) CHANNEL_ID else SILENT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(reminder.title)
            .setContentText(reminder.description.ifBlank { context.getString(R.string.reminder_due) })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
            .addAction(
                0,
                context.getString(R.string.complete),
                actionIntent(context, reminder.id, ACTION_COMPLETE, 0)
            )
            .addAction(
                0,
                context.getString(R.string.snooze_5),
                actionIntent(context, reminder.id, ACTION_SNOOZE, 5)
            )
            .addAction(
                0,
                context.getString(R.string.stop_sound),
                actionIntent(context, reminder.id, ACTION_STOP_SOUND, 0)
            )
            .build()
    }

    fun show(context: Context, reminder: Reminder) {
        NotificationManagerCompat.from(context).notify(reminder.id, build(context, reminder))
    }

    fun cancel(context: Context, reminderId: Int) {
        NotificationManagerCompat.from(context).cancel(reminderId)
    }

    private fun actionIntent(context: Context, id: Int, action: String, minutes: Int): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(action)
            .putExtra(AlarmScheduler.EXTRA_ID, id)
            .putExtra(EXTRA_SNOOZE_MINUTES, minutes)
        return PendingIntent.getBroadcast(
            context,
            id * 10 + action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
