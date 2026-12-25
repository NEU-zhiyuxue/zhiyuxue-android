package com.zhiyuxue.app.ui.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.remote.KbStatDto
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.StatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MeUiState(
    val loggedIn: Boolean = false,
    val username: String = "",
    val displayName: String = "",
    val loginUser: String = "admin",
    val loginPass: String = "",
    val loggingIn: Boolean = false,
    val loginError: String? = null,
    val loadingStats: Boolean = false,
    val kbCount: Int = 0,
    val docCount: Int = 0,
    val charCount: Long = 0,
    val items: List<KbStatDto> = emptyList(),
    val statsError: String? = null
)

class MeViewModel(
    private val authRepo: AuthRepository,
    private val statsRepo: StatsRepository
) : ViewModel() {
    private val draft = MutableStateFlow(MeUiState())

    val state: StateFlow<MeUiState> = combine(
        authRepo.loggedIn,
        authRepo.username,
        authRepo.displayName,
        draft
    ) { loggedIn, username, displayName, d ->
        d.copy(
            loggedIn = loggedIn,
            username = username,
            displayName = displayName
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MeUiState())

    init {
        viewModelScope.launch {
            authRepo.loggedIn.collect { ok ->
                if (ok) loadStats() else draft.update {
                    it.copy(items = emptyList(), kbCount = 0, docCount = 0, charCount = 0, statsError = null)
                }
            }
        }
    }

    fun onUserChange(v: String) = draft.update { it.copy(loginUser = v, loginError = null) }
    fun onPassChange(v: String) = draft.update { it.copy(loginPass = v, loginError = null) }

    fun login() {
        val user = draft.value.loginUser
        val pass = draft.value.loginPass
        if (user.isBlank() || pass.isBlank()) {
            draft.update { it.copy(loginError = "请输入用户名和密码") }
            return
        }
        viewModelScope.launch {
            draft.update { it.copy(loggingIn = true, loginError = null) }
            authRepo.login(user, pass)
                .onSuccess {
                    draft.update { it.copy(loggingIn = false, loginPass = "") }
                    loadStats()
                }
                .onFailure { e ->
                    draft.update {
                        it.copy(loggingIn = false, loginError = e.message ?: "登录失败")
                    }
                }
        }
    }

    fun logout() {
        viewModelScope.launch { authRepo.logout() }
    }

    fun loadStats() {
        viewModelScope.launch {
            draft.update { it.copy(loadingStats = true, statsError = null) }
            statsRepo.load()
                .onSuccess { s ->
                    draft.update {
                        it.copy(
                            loadingStats = false,
                            kbCount = s.knowledgeBaseCount,
                            docCount = s.documentCount,
                            charCount = s.charCount,
                            items = s.items,
                            statsError = null
                        )
                    }
                }
                .onFailure { e ->
                    draft.update {
                        it.copy(loadingStats = false, statsError = e.message ?: "统计加载失败")
                    }
                }
        }
    }

    companion object {
        fun factory(authRepo: AuthRepository, statsRepo: StatsRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MeViewModel(authRepo, statsRepo) as T
            }
    }
}
