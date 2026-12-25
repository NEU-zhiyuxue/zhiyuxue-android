package com.zhiyuxue.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.zhiyuxue.app.data.local.ScheduleEntity

class ScheduleReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "待办提醒" }
        val kind = intent.getStringExtra(EXTRA_KIND).orEmpty()
        val text = when (kind) {
            KIND_EVE -> "明天有待办：$title"
            KIND_SOON -> "30 分钟后：$title"
            else -> title
        }
        AppNotifier.scheduleReminder(context, title, text, intent.getIntExtra(EXTRA_NOTIFY_ID, 43000))
    }

    companion object {
        const val EXTRA_TITLE = "title"
        const val EXTRA_KIND = "kind"
        const val EXTRA_NOTIFY_ID = "notifyId"
        const val KIND_EVE = "eve"
        const val KIND_SOON = "soon"

        fun scheduleFor(context: Context, item: ScheduleEntity) {
            cancelFor(context, item.id)
            if (item.done) return
            val due = item.dueAt
            val now = System.currentTimeMillis()
            // Night before 20:00
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = due
                add(java.util.Calendar.DAY_OF_YEAR, -1)
                set(java.util.Calendar.HOUR_OF_DAY, 20)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val eveAt = cal.timeInMillis
            val soonAt = due - 30 * 60_000L
            if (eveAt > now) {
                setAlarm(context, item.id, KIND_EVE, eveAt, item.title, notifyId(item.id, 1))
            }
            if (soonAt > now) {
                setAlarm(context, item.id, KIND_SOON, soonAt, item.title, notifyId(item.id, 2))
            }
        }

        fun cancelFor(context: Context, id: Long) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pending(context, id, KIND_EVE, "", notifyId(id, 1)))
            am.cancel(pending(context, id, KIND_SOON, "", notifyId(id, 2)))
        }

        private fun notifyId(itemId: Long, slot: Int): Int =
            (43_000 + (itemId % 10_000) * 2 + slot).toInt()

        private fun setAlarm(
            context: Context,
            itemId: Long,
            kind: String,
            at: Long,
            title: String,
            notifyId: Int
        ) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = pending(context, itemId, kind, title, notifyId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                runCatching {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                }.onFailure {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                }
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }

        private fun pending(
            context: Context,
            itemId: Long,
            kind: String,
            title: String,
            notifyId: Int
        ): PendingIntent {
            val intent = Intent(context, ScheduleReminderReceiver::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_KIND, kind)
                .putExtra(EXTRA_NOTIFY_ID, notifyId)
            val req = (itemId * 10 + if (kind == KIND_EVE) 1 else 2).toInt()
            return PendingIntent.getBroadcast(
                context,
                req,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}

object ScheduleReminder {
    fun sync(context: Context, item: ScheduleEntity) {
        ScheduleReminderReceiver.scheduleFor(context, item)
    }

    fun cancel(context: Context, id: Long) {
        ScheduleReminderReceiver.cancelFor(context, id)
    }
}
