package com.daher.remind.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.TimeZone

@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val description: String = "",
    val triggerAtMillis: Long,
    val timeZoneId: String = TimeZone.getDefault().id,
    val repeatIntervalMinutes: Int = 5,
    val maxRings: Int = 0,
    val ringsSoFar: Int = 0,
    val repeatDaysMask: Int = 0,
    val priority: Int = 1,
    val category: String = "",
    val soundUri: String = "",
    val volume: Float = 1f,
    val enabled: Boolean = true,
    val completed: Boolean = false
)
