package com.zhiyuxue.app.timer

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import com.zhiyuxue.app.MainActivity
import kotlin.math.abs

/** Landscape floating ball so the countdown stays visible over other apps. */
class TimerOverlay(private val appContext: Context) {
    private val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var ball: TextView? = null
    private var params: WindowManager.LayoutParams? = null

    fun canDraw(): Boolean =
        Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(appContext)

    fun isLandscape(): Boolean =
        appContext.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    fun sync(remainingSec: Int, running: Boolean) {
        if (running && isLandscape() && canDraw()) {
            show(remainingSec)
        } else {
            hide()
        }
    }

    fun hide() {
        val view = ball ?: return
        runCatching { wm.removeView(view) }
        ball = null
        params = null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun show(remainingSec: Int) {
        val existing = ball
        if (existing != null) {
            existing.text = format(remainingSec)
            return
        }
        val size = dp(56)
        val tv = TextView(appContext).apply {
            text = format(remainingSec)
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF1A73A8.toInt())
            }
            elevation = dp(6).toFloat()
        }
        val type = if (Build.VERSION.SDK_INT >= 26) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val lp = WindowManager.LayoutParams(
            size,
            size,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(12)
            y = dp(80)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragged = false
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startX = lp.x
                    startY = lp.y
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) dragged = true
                    lp.x = startX + dx
                    lp.y = startY + dy
                    runCatching { wm.updateViewLayout(tv, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) {
                        val open = Intent(appContext, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            .putExtra("tab", "plan")
                        appContext.startActivity(open)
                    }
                    true
                }
                else -> false
            }
        }
        runCatching {
            wm.addView(tv, lp)
            ball = tv
            params = lp
        }
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            v.toFloat(),
            appContext.resources.displayMetrics
        ).toInt()

    private fun format(sec: Int): String {
        val s = sec.coerceAtLeast(0)
        return if (s >= 3600) {
            "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
        } else {
            "%02d:%02d".format(s / 60, s % 60)
        }
    }

    companion object {
        fun openOverlaySettings(context: Context): Boolean {
            return try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } catch (_: Throwable) {
                false
            }
        }
    }
}
