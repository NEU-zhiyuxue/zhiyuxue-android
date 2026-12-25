package com.zhiyuxue.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.ui.graphics.vector.ImageVector

enum class BottomDest(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    Home("home", "首页", Icons.Outlined.Home),
    Plan("plan", "日程", Icons.Outlined.Schedule),
    Mail("mail", "邮箱", Icons.Outlined.Email),
    Me("me", "我", Icons.Outlined.Person)
}

object Routes {
    const val SEARCH = "search"
    const val JW_LOGIN = "jw-login"
    const val FOCUS_STATS = "focus-stats"
    const val DOC = "doc/{kb}/{doc}"
    const val KB = "kb/{kb}"
    fun doc(kb: String, doc: String) = "doc/$kb/$doc"
    fun kb(kb: String) = "kb/$kb"
}
