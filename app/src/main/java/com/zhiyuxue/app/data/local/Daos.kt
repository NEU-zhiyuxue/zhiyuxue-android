package com.zhiyuxue.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedule_items WHERE ownerKey = :ownerKey AND archived = 0 ORDER BY dueAt ASC, createdAt DESC")
    fun observeActive(ownerKey: String): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedule_items WHERE ownerKey = :ownerKey AND archived = 1 ORDER BY dueAt DESC, createdAt DESC")
    fun observeArchived(ownerKey: String): Flow<List<ScheduleEntity>>

    @Query("SELECT COUNT(*) FROM schedule_items WHERE ownerKey = :ownerKey AND archived = 1")
    fun observeArchivedCount(ownerKey: String): Flow<Int>

    @Query("SELECT * FROM schedule_items WHERE ownerKey = :ownerKey")
    suspend fun listByOwner(ownerKey: String): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ScheduleEntity): Long

    @Update
    suspend fun update(item: ScheduleEntity)

    @Delete
    suspend fun delete(item: ScheduleEntity)

    @Query("SELECT * FROM schedule_items WHERE ownerKey = :ownerKey AND archived = 0 AND dueAt < :nowMs")
    suspend fun listExpired(ownerKey: String, nowMs: Long): List<ScheduleEntity>

    @Query("SELECT * FROM schedule_items WHERE ownerKey = :ownerKey AND archived = 0 AND done = 1")
    suspend fun listDoneNotArchived(ownerKey: String): List<ScheduleEntity>
}

@Dao
interface TimerSessionDao {
    @Query("SELECT * FROM timer_sessions WHERE ownerKey = :ownerKey ORDER BY endedAt DESC")
    fun observeByOwner(ownerKey: String): Flow<List<TimerSessionEntity>>

    @Query("SELECT * FROM timer_sessions WHERE ownerKey = :ownerKey ORDER BY endedAt DESC")
    suspend fun listByOwner(ownerKey: String): List<TimerSessionEntity>

    @Insert
    suspend fun insert(item: TimerSessionEntity): Long

    @Update
    suspend fun update(item: TimerSessionEntity)

    @Query("DELETE FROM timer_sessions WHERE ownerKey = :ownerKey")
    suspend fun clearOwner(ownerKey: String)

    @Query("UPDATE timer_sessions SET ownerKey = :ownerKey WHERE ownerKey = 'guest'")
    suspend fun reassignGuestTo(ownerKey: String)

    @Query("SELECT COALESCE(SUM(durationSec), 0) FROM timer_sessions WHERE ownerKey = :ownerKey AND endedAt >= :fromMs AND endedAt < :toMs")
    suspend fun sumBetween(ownerKey: String, fromMs: Long, toMs: Long): Long
}
