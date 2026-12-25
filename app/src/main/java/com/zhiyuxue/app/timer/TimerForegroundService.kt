package com.zhiyuxue.app.timer

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.zhiyuxue.app.MainActivity
import com.zhiyuxue.app.R
import com.zhiyuxue.app.notify.AppNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Ongoing focus timer tuned for Android Live Updates / OEM 灵动胶囊.
 *
 * Uses platform ProgressStyle + requestPromotedOngoing on API 36+,
 * with a NotificationCompat fallback on older devices.
 */
class TimerForegroundService : Service() {
    /** Stable chronometer end time so progress-only updates don't reset the capsule countdown. */
    private var chronometerEndAt: Long = 0L
    private var lastNotifiedRemaining = Int.MIN_VALUE
    private var completing = false
    private var saveEpoch = 0
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var overlay: TimerOverlay
    private val ticker = object : Runnable {
        override fun run() {
            val snap = TimerRuntime.read(this@TimerForegroundService)
            if (!snap.running) {
                overlay.hide()
                return
            }
            val now = System.currentTimeMillis()
            if (snap.isDue(now)) {
                completeIfDue()
                return
            }
            val left = snap.remainingNow(now)
            overlay.sync(left, running = true)
            if (left != lastNotifiedRemaining) {
                publishProgress(snap, left)
            }
            handler.postDelayed(this, 200L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        overlay = TimerOverlay(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val snap = TimerRuntime.read(this)
        overlay.sync(snap.remainingNow(), snap.running)
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        overlay.hide()
        releaseWakeLock()
        if (!completing) scope.cancel()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                chronometerEndAt = 0L
                handler.removeCallbacks(ticker)
                overlay.hide()
                cancelEndAlarm()
                // Keep countdown state paused so UI/ViewModel stays in sync when user
                // dismisses from the notification / capsule.
                TimerRuntime.pause(this)
                releaseWakeLock()
                dismissLiveNotification()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val snap = TimerRuntime.read(this)
                val fromIntentRem = intent?.getIntExtra(EXTRA_REMAINING, -1) ?: -1
                val remaining = when {
                    fromIntentRem >= 0 -> fromIntentRem
                    snap.running -> snap.remainingNow()
                    else -> snap.remainingSec
                }
                val total = intent?.getIntExtra(EXTRA_TOTAL, -1)?.takeIf { it > 0 }
                    ?: snap.totalSec.coerceAtLeast(remaining.coerceAtLeast(1))
                val label = intent?.getStringExtra(EXTRA_LABEL)
                    ?: snap.label.ifBlank { "专注" }
                // Sticky restart with nothing running → exit quietly.
                if (intent == null && (!snap.running || snap.isDue() || remaining <= 0)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                completing = false
                saveEpoch++
                lastNotifiedRemaining = remaining
                if (snap.running && snap.endAtMs > 0L) {
                    chronometerEndAt = snap.endAtMs
                }
                ensureChannel()
                val notification = buildNotification(label, remaining, total, updateChronometer = true)
                if (Build.VERSION.SDK_INT >= 34) {
                    ServiceCompat.startForeground(
                        this,
                        NOTIF_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(NOTIF_ID, notification)
                }
                overlay.sync(remaining, snap.running || remaining > 0)
                acquireWakeLock(remaining)
                handler.removeCallbacks(ticker)
                handler.post(ticker)
                scheduleEndAlarm()
            }
            ACTION_COMPLETE -> {
                val snap = TimerRuntime.read(this)
                ensureChannel()
                // Alarm / VM wakeup must enter foreground, but never re-post a countdown
                // chronometer — that is what turns into 正计时 after 00:00.
                val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(snap.label.ifBlank { "专注" })
                    .setContentText("专注结束")
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setSilent(true)
                    .build()
                if (Build.VERSION.SDK_INT >= 34) {
                    ServiceCompat.startForeground(
                        this,
                        NOTIF_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(NOTIF_ID, notification)
                }
                if (snap.running && snap.endAtMs > System.currentTimeMillis()) {
                    acquireWakeLock(snap.remainingNow())
                    handler.removeCallbacks(ticker)
                    handler.post(ticker)
                } else {
                    completeIfDue()
                }
            }
            ACTION_UPDATE -> {
                val snap = TimerRuntime.read(this)
                if (completing || !snap.running || snap.isDue()) {
                    if (!completing && !snap.running) stopSelf()
                    return START_NOT_STICKY
                }
                val remaining = intent.getIntExtra(EXTRA_REMAINING, snap.remainingNow())
                publishProgress(snap, remaining)
                overlay.sync(remaining, running = true)
            }
        }
        return START_STICKY
    }

    private fun completeIfDue() {
        if (completing) {
            dismissLiveNotification()
            return
        }
        val finished = TimerRuntime.tryComplete(this)
        if (finished == null) {
            if (!TimerRuntime.read(this).running) {
                handler.removeCallbacks(ticker)
                overlay.hide()
                cancelEndAlarm()
                releaseWakeLock()
                dismissLiveNotification()
                stopSelf()
            }
            return
        }
        completing = true
        val epoch = ++saveEpoch
        handler.removeCallbacks(ticker)
        overlay.hide()
        cancelEndAlarm()
        releaseWakeLock()
        // Drop the live capsule immediately. Chronometer keeps counting UP after 00:00
        // if the ongoing notification stays posted while we save the session.
        dismissLiveNotification()
        val label = finished.label.ifBlank { "专注" }
        AppNotifier.timerDone(this, label)
        scope.launch {
            withContext(NonCancellable) {
                runCatching {
                    (application as com.zhiyuxue.app.BlogApp).container.timerRepository
                        .saveSession(
                            label,
                            finished.totalSec,
                            finished.startedAtMs.takeIf { it > 0L }
                        )
                }
            }
            if (epoch != saveEpoch) return@launch
            completing = false
            if (!TimerRuntime.read(this@TimerForegroundService).running) stopSelf()
        }
    }

    private fun publishProgress(snap: TimerRuntime.Snapshot, remaining: Int) {
        lastNotifiedRemaining = remaining
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(
            NOTIF_ID,
            buildNotification(
                snap.label.ifBlank { "专注" },
                remaining,
                snap.totalSec,
                updateChronometer = false
            )
        )
    }

    private fun dismissLiveNotification() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIF_ID)
    }

    private fun endAlarmIntent(): PendingIntent {
        val i = Intent(this, TimerForegroundService::class.java).setAction(ACTION_COMPLETE)
        return PendingIntent.getForegroundService(
            this,
            2,
            i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleEndAlarm() {
        val snap = TimerRuntime.read(this)
        if (!snap.running || snap.endAtMs <= 0L) return
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        val at = snap.endAtMs
        val pi = endAlarmIntent()
        val show = PendingIntent.getActivity(
            this,
            4,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("tab", "plan"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            // setAlarmClock wakes the device on lock screen; exact idle alarms alone
            // were deferred until the app returned to the foreground.
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        } catch (_: Throwable) {
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                } else if (Build.VERSION.SDK_INT >= 23) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, at, pi)
                }
            } catch (_: Throwable) {
                runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
            }
        }
    }

    private fun acquireWakeLock(remainingSec: Int) {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val lock = wakeLock ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zhiyuxue:focus-timer").also {
            it.setReferenceCounted(false)
            wakeLock = it
        }
        val timeoutMs = (remainingSec.coerceAtLeast(1) + 120) * 1000L
        lock.acquire(timeoutMs)
    }

    private fun releaseWakeLock() {
        val lock = wakeLock ?: return
        if (lock.isHeld) lock.release()
    }

    private fun cancelEndAlarm() {
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        am.cancel(endAlarmIntent())
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "专注计时（实时）",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "进行中的专注计时；支持系统实时通知 / 灵动胶囊时会显示在状态栏胶囊"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(
        label: String,
        remainingSec: Int,
        totalSec: Int,
        updateChronometer: Boolean
    ): Notification {
        val title = label.ifBlank { "专注" }
        val remaining = remainingSec.coerceAtLeast(0)
        val total = totalSec.coerceAtLeast(1)
        val elapsed = (total - remaining).coerceIn(0, total)
        val runtimeEnd = TimerRuntime.read(this).takeIf { it.running && it.endAtMs > 0L }?.endAtMs
        val endAt = when {
            runtimeEnd != null -> runtimeEnd
            !updateChronometer && chronometerEndAt > 0L -> chronometerEndAt
            else -> System.currentTimeMillis() + remaining * 1000L
        }
        chronometerEndAt = endAt

        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("tab", "plan"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, TimerForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Prefer platform Live Update APIs on Android 16+
        if (Build.VERSION.SDK_INT >= 36) {
            buildLiveUpdateNotification(title, remaining, total, elapsed, endAt, open, stop)?.let { return it }
        }
        return buildCompatNotification(title, remaining, total, elapsed, endAt, open, stop)
    }

    private fun buildLiveUpdateNotification(
        title: String,
        @Suppress("UNUSED_PARAMETER") remaining: Int,
        total: Int,
        elapsed: Int,
        endAt: Long,
        open: PendingIntent,
        stop: PendingIntent
    ): Notification? = try {
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("专注进行中")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            // Capsule countdown: system chronometer (no per-second text rewrite → less jump)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(endAt)
            .setShowWhen(true)
            .setColor(ACCENT)
            .setColorized(false)
            .addAction(Notification.Action.Builder(null as Icon?, "停止", stop).build())

        val styleClass = Class.forName("android.app.Notification\$ProgressStyle")
        val style = styleClass.getDeclaredConstructor().newInstance()
        val segmentClass = Class.forName("android.app.Notification\$ProgressStyle\$Segment")
        val segment = segmentClass.getConstructor(Int::class.javaPrimitiveType).newInstance(total)
        segmentClass.getMethod("setColor", Int::class.javaPrimitiveType).invoke(segment, ACCENT)
        styleClass.getMethod("setProgressSegments", List::class.java).invoke(style, listOf(segment))
        styleClass.getMethod("setProgress", Int::class.javaPrimitiveType).invoke(style, elapsed)
        styleClass.getMethod("setStyledByProgress", Boolean::class.javaPrimitiveType).invoke(style, true)
        builder.setStyle(style as Notification.Style)

        // Do NOT setShortCriticalText — it overrides chronometer and causes chip flicker when updated.

        if (!invokeIfPresent(builder, "setRequestPromotedOngoing", Boolean::class.javaPrimitiveType!!, true)) {
            builder.extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
        }

        if (Build.VERSION.SDK_INT >= 34) {
            builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        }
        builder.build()
    } catch (_: Throwable) {
        null
    }

    private fun buildCompatNotification(
        title: String,
        @Suppress("UNUSED_PARAMETER") remaining: Int,
        total: Int,
        elapsed: Int,
        endAt: Long,
        open: PendingIntent,
        stop: PendingIntent
    ): Notification {
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("专注进行中")
            .setSubText("志于学")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setWhen(endAt)
            .setShowWhen(true)
            .setColor(ACCENT)
            .setProgress(total, elapsed, false)
            .addAction(0, "停止", stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        invokeIfPresent(builder, "setRequestPromotedOngoing", Boolean::class.javaPrimitiveType!!, true)
        builder.extras.putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
        tryRequestPromotedOnPlatformBuilder(builder)

        return builder.build()
    }

    private fun tryRequestPromotedOnPlatformBuilder(compat: NotificationCompat.Builder) {
        try {
            val field = compat.javaClass.getDeclaredField("mBuilder")
            field.isAccessible = true
            val platform = field.get(compat) ?: return
            invokeIfPresent(platform, "setRequestPromotedOngoing", Boolean::class.javaPrimitiveType!!, true)
        } catch (_: Throwable) {
        }
    }

    private fun invokeIfPresent(target: Any, name: String, paramType: Class<*>, value: Any?): Boolean {
        return try {
            val m = target.javaClass.methods.firstOrNull {
                it.name == name && it.parameterTypes.size == 1 && it.parameterTypes[0] == paramType
            } ?: return false
            m.invoke(target, value)
            true
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        const val CHANNEL_ID = "zhiyuxue_timer_live_v3"
        const val NOTIF_ID = 41001
        const val ACTION_START = "com.zhiyuxue.app.timer.START"
        const val ACTION_UPDATE = "com.zhiyuxue.app.timer.UPDATE"
        const val ACTION_STOP = "com.zhiyuxue.app.timer.STOP"
        const val ACTION_COMPLETE = "com.zhiyuxue.app.timer.COMPLETE"
        const val EXTRA_REMAINING = "remaining"
        const val EXTRA_TOTAL = "total"
        const val EXTRA_LABEL = "label"
        private const val ACCENT = 0xFF1A73A8.toInt()
        private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"

        fun start(context: Context, remainingSec: Int, totalSec: Int, label: String) {
            val i = Intent(context, TimerForegroundService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_REMAINING, remainingSec)
                .putExtra(EXTRA_TOTAL, totalSec.coerceAtLeast(remainingSec))
                .putExtra(EXTRA_LABEL, label)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun update(context: Context, remainingSec: Int, totalSec: Int, label: String) {
            val i = Intent(context, TimerForegroundService::class.java)
                .setAction(ACTION_UPDATE)
                .putExtra(EXTRA_REMAINING, remainingSec)
                .putExtra(EXTRA_TOTAL, totalSec.coerceAtLeast(remainingSec))
                .putExtra(EXTRA_LABEL, label)
            context.startService(i)
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, TimerForegroundService::class.java).setAction(ACTION_STOP)
            )
        }

        fun completeIfNeeded(context: Context) {
            val i = Intent(context, TimerForegroundService::class.java).setAction(ACTION_COMPLETE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(i)
            } else {
                context.startService(i)
            }
        }

        fun canPromote(context: Context): Boolean {
            // Method only exists on Android 16+ / newer androidx; reflect to stay on core 1.15.
            if (Build.VERSION.SDK_INT < 36) return true
            return try {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return true
                val m = nm.javaClass.methods.firstOrNull {
                    it.name == "canPostPromotedNotifications" && it.parameterTypes.isEmpty()
                } ?: return true
                m.invoke(nm) as? Boolean ?: true
            } catch (_: Throwable) {
                true
            }
        }

        fun openPromotionSettings(context: Context): Boolean {
            return try {
                val intent = Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS")
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } catch (_: Throwable) {
                try {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    true
                } catch (_: Throwable) {
                    false
                }
            }
        }

    }
}
