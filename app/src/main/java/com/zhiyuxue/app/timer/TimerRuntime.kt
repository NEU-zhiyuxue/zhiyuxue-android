package com.zhiyuxue.app.timer

import android.content.Context

/**
 * Wall-clock source of truth for the focus timer.
 * Survives ViewModel destruction (bottom-tab switches) and process restarts
 * while the foreground service / prefs remain.
 */
object TimerRuntime {
    private const val PREFS = "zhiyuxue_timer_runtime"
    private const val KEY_RUNNING = "running"
    private const val KEY_END_AT = "end_at"
    private const val KEY_TOTAL = "total_sec"
    private const val KEY_REMAINING = "remaining_sec"
    private const val KEY_LABEL = "label"
    private const val KEY_STARTED_AT = "started_at"

    data class Snapshot(
        val running: Boolean,
        val endAtMs: Long,
        val totalSec: Int,
        val remainingSec: Int,
        val label: String,
        val startedAtMs: Long
    ) {
        fun remainingNow(now: Long = System.currentTimeMillis()): Int {
            if (!running) return remainingSec.coerceAtLeast(0)
            if (endAtMs <= 0L) return remainingSec.coerceAtLeast(0)
            // Floor to whole seconds so overlay / in-app match Notification chronometer.
            return ((endAtMs - now) / 1000L).toInt().coerceAtLeast(0)
        }

        fun isDue(now: Long = System.currentTimeMillis()): Boolean =
            running && endAtMs > 0L && now >= endAtMs
    }

    @Synchronized
    fun read(context: Context): Snapshot {
        val p = prefs(context)
        return Snapshot(
            running = p.getBoolean(KEY_RUNNING, false),
            endAtMs = p.getLong(KEY_END_AT, 0L),
            totalSec = p.getInt(KEY_TOTAL, 25 * 60).coerceAtLeast(1),
            remainingSec = p.getInt(KEY_REMAINING, 25 * 60).coerceAtLeast(0),
            label = p.getString(KEY_LABEL, "") ?: "",
            startedAtMs = p.getLong(KEY_STARTED_AT, 0L)
        )
    }

    @Synchronized
    fun start(context: Context, remainingSec: Int, totalSec: Int, label: String) {
        val rem = remainingSec.coerceAtLeast(0)
        val total = totalSec.coerceAtLeast(rem.coerceAtLeast(1))
        val now = System.currentTimeMillis()
        val endAt = now + rem * 1000L
        val prevStarted = prefs(context).getLong(KEY_STARTED_AT, 0L)
        // Resume keeps the original start; a fresh run records a new start.
        val startedAt = if (prevStarted > 0L) prevStarted else now
        prefs(context).edit()
            .putBoolean(KEY_RUNNING, true)
            .putLong(KEY_END_AT, endAt)
            .putLong(KEY_STARTED_AT, startedAt)
            .putInt(KEY_TOTAL, total)
            .putInt(KEY_REMAINING, rem)
            .putString(KEY_LABEL, label)
            .commit()
    }

    @Synchronized
    fun pause(context: Context) {
        val snap = read(context)
        val rem = snap.remainingNow()
        prefs(context).edit()
            .putBoolean(KEY_RUNNING, false)
            .putLong(KEY_END_AT, 0L)
            .putInt(KEY_REMAINING, rem)
            .putInt(KEY_TOTAL, snap.totalSec)
            .putString(KEY_LABEL, snap.label)
            .commit()
    }

    @Synchronized
    fun reset(context: Context) {
        val snap = read(context)
        prefs(context).edit()
            .putBoolean(KEY_RUNNING, false)
            .putLong(KEY_END_AT, 0L)
            .putInt(KEY_REMAINING, snap.totalSec)
            .putInt(KEY_TOTAL, snap.totalSec)
            .putString(KEY_LABEL, snap.label)
            .putLong(KEY_STARTED_AT, 0L)
            .commit()
    }

    @Synchronized
    fun setPreset(context: Context, minutes: Int) {
        val sec = (minutes.coerceAtLeast(1)) * 60
        prefs(context).edit()
            .putBoolean(KEY_RUNNING, false)
            .putLong(KEY_END_AT, 0L)
            .putInt(KEY_TOTAL, sec)
            .putInt(KEY_REMAINING, sec)
            .putLong(KEY_STARTED_AT, 0L)
            .commit()
    }

    @Synchronized
    fun setLabel(context: Context, label: String) {
        prefs(context).edit().putString(KEY_LABEL, label).commit()
    }

    /** Mark finished: idle at full duration, keep label/total for next start. */
    @Synchronized
    fun finishToIdle(context: Context) {
        val snap = read(context)
        prefs(context).edit()
            .putBoolean(KEY_RUNNING, false)
            .putLong(KEY_END_AT, 0L)
            .putInt(KEY_REMAINING, snap.totalSec)
            .putInt(KEY_TOTAL, snap.totalSec)
            .putString(KEY_LABEL, snap.label)
            .putLong(KEY_STARTED_AT, 0L)
            .commit()
    }

    /** Returns the finished snapshot once; subsequent callers get null. */
    @Synchronized
    fun tryComplete(context: Context): Snapshot? {
        val snap = read(context)
        if (!snap.running) return null
        if (snap.endAtMs > 0L && System.currentTimeMillis() < snap.endAtMs) return null
        if (snap.endAtMs <= 0L && snap.remainingNow() > 0) return null
        finishToIdle(context)
        return snap
    }

    @Synchronized
    fun clear(context: Context) {
        prefs(context).edit().clear().commit()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
