package com.daher.remind

import android.app.Application
import com.daher.remind.alarm.ReminderNotifications

class RemindApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ReminderNotifications.createChannels(this)
    }
}
