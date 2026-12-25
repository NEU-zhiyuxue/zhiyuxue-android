package com.zhiyuxue.app.ui.jw

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.jw.CourseItem
import com.zhiyuxue.app.data.jw.JwAuthExpiredException
import com.zhiyuxue.app.data.jw.SchedulePayload
import com.zhiyuxue.app.data.jw.TeachingWeek
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.JwScheduleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JwScheduleUiState(
    val isAdmin: Boolean = false,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val payload: SchedulePayload = SchedulePayload(),
    val selectedWeek: Int = 1,
    val maxWeek: Int = 18,
    val weekCourses: List<CourseItem> = emptyList(),
    val needLogin: Boolean = false,
    val error: String? = null,
    val hint: String? = null
)

class JwScheduleViewModel(
    private val repo: JwScheduleRepository,
    private val authRepo: AuthRepository
) : ViewModel() {
    private val internal = MutableStateFlow(JwScheduleUiState(isAdmin = authRepo.isAdminNow()))

    val state: StateFlow<JwScheduleUiState> = combine(
        authRepo.username,
        authRepo.loggedIn,
        internal
    ) { username, loggedIn, ui ->
        ui.copy(isAdmin = loggedIn && username.equals("admin", ignoreCase = true))
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        JwScheduleUiState(isAdmin = authRepo.isAdminNow())
    )

    init {
        viewModelScope.launch {
            combine(authRepo.loggedIn, authRepo.username) { loggedIn, user ->
                ScheduleOwner(loggedIn, user)
            }.distinctUntilChanged().collect {
                reloadForTenant()
            }
        }
    }

    private suspend fun reloadForTenant() {
        internal.update {
            it.copy(
                loading = true,
                payload = SchedulePayload(),
                weekCourses = emptyList(),
                error = null,
                hint = null
            )
        }
        val local = repo.loadLocal()
        applyPayload(local, keepWeek = false)
        internal.update {
            it.copy(
                loading = false,
                needLogin = !repo.hasSession()
            )
        }
        if (repo.hasSession()) refresh(silent = true)
    }

    fun selectWeek(week: Int) {
        val max = internal.value.maxWeek
        val w = week.coerceIn(1, max)
        internal.update {
            it.copy(
                selectedWeek = w,
                weekCourses = filterWeek(it.payload.courses, w)
            )
        }
    }

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) internal.update { it.copy(refreshing = true, error = null, hint = null) }
            repo.refresh()
                .onSuccess { payload ->
                    applyPayload(payload, keepWeek = true)
                    internal.update {
                        it.copy(
                            refreshing = false,
                            loading = false,
                            needLogin = false,
                            error = null,
                            hint = "已更新 · ${payload.count} 门安排"
                        )
                    }
                }
                .onFailure { e ->
                    val auth = e is JwAuthExpiredException
                    // Wrong base / 404 often means session path invalid → offer re-login
                    val badPath = e.message?.contains("HTTP 404") == true ||
                        e.message?.contains("HTTP 403") == true
                    internal.update {
                        it.copy(
                            refreshing = false,
                            loading = false,
                            needLogin = auth || badPath || it.needLogin,
                            error = if (auth) null else (e.message ?: "刷新失败"),
                            hint = when {
                                auth -> e.message
                                badPath -> "课表地址无效，请打开浏览器进入正确课表页后点「完成」"
                                else -> it.hint
                            }
                        )
                    }
                }
        }
    }

    fun onSessionCaptured(baseUrl: String, cookie: String) {
        viewModelScope.launch {
            repo.saveSession(baseUrl, cookie)
            internal.update {
                it.copy(needLogin = false, hint = "鉴权已保存，正在拉取课表…", error = null)
            }
            refresh()
        }
    }

    private fun applyPayload(payload: SchedulePayload, keepWeek: Boolean) {
        val max = TeachingWeek.maxWeek(payload.courses).coerceAtLeast(1)
        val current = TeachingWeek.currentWeek(payload.term.ifBlank { "2026-2027-1" }, max = max)
        val week = if (keepWeek) {
            internal.value.selectedWeek.coerceIn(1, max)
        } else {
            current.coerceIn(1, max)
        }
        internal.update {
            it.copy(
                payload = payload,
                maxWeek = max,
                selectedWeek = week,
                weekCourses = filterWeek(payload.courses, week)
            )
        }
    }

    companion object {
        fun filterWeek(courses: List<CourseItem>, week: Int): List<CourseItem> =
            courses.filter { week in it.coveredWeeks() }

        private data class ScheduleOwner(val loggedIn: Boolean, val user: String)

        fun factory(repo: JwScheduleRepository, authRepo: AuthRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    JwScheduleViewModel(repo, authRepo) as T
            }
    }
}
