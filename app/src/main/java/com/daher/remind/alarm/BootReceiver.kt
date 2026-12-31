package com.daher.remind.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.daher.remind.data.RemindDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = RemindDatabase.get(context).reminders()
                val currentZone = TimeZone.getDefault()
                dao.getActive().forEach { reminder ->
                    if (intent.action == Intent.ACTION_TIMEZONE_CHANGED && reminder.timeZoneId != currentZone.id) {
                        val oldCalendar = Calendar.getInstance(TimeZone.getTimeZone(reminder.timeZoneId)).apply {
                            timeInMillis = reminder.triggerAtMillis
                        }
                        val converted = Calendar.getInstance(currentZone).apply {
                            set(
                                oldCalendar.get(Calendar.YEAR),
                                oldCalendar.get(Calendar.MONTH),
                                oldCalendar.get(Calendar.DAY_OF_MONTH),
                                oldCalendar.get(Calendar.HOUR_OF_DAY),
                                oldCalendar.get(Calendar.MINUTE),
                                oldCalendar.get(Calendar.SECOND)
                            )
                            set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        dao.updateSchedule(reminder.id, converted, currentZone.id)
                        AlarmScheduler.schedule(context, reminder.id, AlarmScheduler.MAIN, converted)
                    } else {
                        AlarmScheduler.scheduleMain(context, reminder)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
