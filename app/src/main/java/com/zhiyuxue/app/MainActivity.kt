package com.zhiyuxue.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.zhiyuxue.app.notify.AppNotifier
import com.zhiyuxue.app.ui.ZhiYuXueApp
import com.zhiyuxue.app.ui.theme.ZhiYuXueTheme

class MainActivity : ComponentActivity() {
    private val requestNotifications = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* granted map — timer falls back to shade notification */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppNotifier.ensureChannels(this)
        maybeRequestNotifications()
        val container = application.appContainer
        setContent {
            ZhiYuXueTheme {
                ZhiYuXueApp(container)
            }
        }
    }

    private fun maybeRequestNotifications() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                needed += Manifest.permission.POST_NOTIFICATIONS
            }
        }
        // Android 16 Live Updates / promoted ongoing (灵动胶囊候选)
        if (Build.VERSION.SDK_INT >= 36) {
            try {
                val promoted = "android.permission.POST_PROMOTED_NOTIFICATIONS"
                if (ContextCompat.checkSelfPermission(this, promoted)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    needed += promoted
                }
            } catch (_: Throwable) {
            }
        }
        if (needed.isNotEmpty()) {
            requestNotifications.launch(needed.toTypedArray())
        }
    }
}
