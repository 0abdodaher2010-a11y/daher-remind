package com.daher.remind.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY completed ASC, triggerAtMillis ASC")
    fun observeAll(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): Reminder?

    @Query("SELECT * FROM reminders WHERE enabled = 1 AND completed = 0")
    suspend fun getActive(): List<Reminder>

    @Upsert
    suspend fun upsert(reminder: Reminder): Long

    @Query("UPDATE reminders SET completed = :completed, enabled = :enabled WHERE id = :id")
    suspend fun setCompleted(id: Int, completed: Boolean, enabled: Boolean)

    @Query("UPDATE reminders SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Int, enabled: Boolean)

    @Query("UPDATE reminders SET triggerAtMillis = :at, ringsSoFar = :rings WHERE id = :id")
    suspend fun updateNextTrigger(id: Int, at: Long, rings: Int)

    @Query("UPDATE reminders SET triggerAtMillis = :at, timeZoneId = :zoneId WHERE id = :id")
    suspend fun updateSchedule(id: Int, at: Long, zoneId: String)

    @Query("UPDATE reminders SET ringsSoFar = :rings WHERE id = :id")
    suspend fun updateRings(id: Int, rings: Int)

    @Query("UPDATE reminders SET ringsSoFar = 0 WHERE id = :id")
    suspend fun resetRings(id: Int)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Int)
}
