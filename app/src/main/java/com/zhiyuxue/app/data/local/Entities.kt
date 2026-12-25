package com.zhiyuxue.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "schedule_items")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    /** Absolute due datetime millis. */
    val dueAt: Long,
    val done: Boolean = false,
    /** Expired / manually archived — hidden from active list. */
    val archived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** guest | username — local tenant key; only non-guest syncs to server. */
    val ownerKey: String = "guest",
    val remoteId: Long? = null
)

@Entity(tableName = "timer_sessions")
data class TimerSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val durationSec: Int,
    val endedAt: Long = System.currentTimeMillis(),
    val startedAt: Long? = null,
    val uploadedAt: Long? = null,
    val remoteId: Long? = null,
    /** guest | username — local tenant key; only non-guest syncs to server. */
    val ownerKey: String = "guest"
)
