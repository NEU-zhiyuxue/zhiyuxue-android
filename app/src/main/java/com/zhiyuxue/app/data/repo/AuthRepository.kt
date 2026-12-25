package com.zhiyuxue.app.data.repo

import com.zhiyuxue.app.data.prefs.AppPreferences
import com.zhiyuxue.app.data.remote.AdminApi
import com.zhiyuxue.app.data.remote.LoginRequest
import com.zhiyuxue.app.data.remote.MeResponse
import kotlinx.coroutines.flow.Flow

class AuthRepository(
    private val api: AdminApi,
    private val prefs: AppPreferences
) {
    val loggedIn: Flow<Boolean> = prefs.loggedIn
    val username: Flow<String> = prefs.username
    val displayName: Flow<String> = prefs.displayName

    fun isLoggedInNow(): Boolean = prefs.tokenBlocking().isNotBlank()

    fun usernameNow(): String = prefs.usernameBlocking()

    fun ownerKeyNow(): String = ScheduleRepository.ownerKey(isLoggedInNow(), usernameNow())

    fun isAdminNow(): Boolean = usernameNow().equals("admin", ignoreCase = true)

    suspend fun login(username: String, password: String): Result<Unit> = runCatching {
        val res = api.login(LoginRequest(username.trim(), password))
        val token = res.token ?: error("登录失败：未返回令牌")
        val user = res.user
        prefs.saveSession(
            token = token,
            username = user?.username ?: username.trim(),
            displayName = user?.displayName.orEmpty()
        )
    }

    suspend fun refreshMe(): Result<MeResponse> = runCatching {
        val me = api.me()
        prefs.saveSession(
            token = prefs.tokenBlocking(),
            username = me.username.orEmpty(),
            displayName = me.displayName.orEmpty()
        )
        me
    }

    suspend fun logout() {
        prefs.clearSession()
    }
}
