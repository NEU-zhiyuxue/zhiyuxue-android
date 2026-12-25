package com.zhiyuxue.app.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zhiyuxue.app.MainActivity
import com.zhiyuxue.app.R

object AppNotifier {
    const val CHANNEL_MAIL = "zhiyuxue_mail"
    const val CHANNEL_TIMER_DONE = "zhiyuxue_timer_done"
    const val CHANNEL_SCHEDULE = "zhiyuxue_schedule"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MAIL, "邮件", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "未读邮件提醒"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TIMER_DONE, "计时完成", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "专注计时结束"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SCHEDULE, "待办提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "待办前一晚与临近提醒"
            }
        )
    }

    fun scheduleReminder(context: Context, title: String, text: String, notifyId: Int) {
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context,
            notifyId,
            Intent(context, MainActivity::class.java).putExtra("tab", "plan"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, CHANNEL_SCHEDULE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notifyId, n) }
    }

    fun mailUnread(context: Context, count: Int) {
        if (count <= 0) return
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context,
            2,
            Intent(context, MainActivity::class.java).putExtra("tab", "mail"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, CHANNEL_MAIL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("志于学邮箱")
            .setContentText("有 $count 封未读邮件")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(42001, n) }
    }

    fun timerDone(context: Context, label: String) {
        ensureChannels(context)
        val open = PendingIntent.getActivity(
            context,
            3,
            Intent(context, MainActivity::class.java).putExtra("tab", "plan"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, CHANNEL_TIMER_DONE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("计时结束")
            .setContentText("$label 已完成")
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(42002, n) }
    }
}
