package com.daher.remind.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Reminder::class], version = 1, exportSchema = false)
abstract class RemindDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao

    companion object {
        @Volatile private var instance: RemindDatabase? = null

        fun get(context: Context): RemindDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    RemindDatabase::class.java,
                    "daher-remind.db"
                ).build().also { instance = it }
            }
    }
}
