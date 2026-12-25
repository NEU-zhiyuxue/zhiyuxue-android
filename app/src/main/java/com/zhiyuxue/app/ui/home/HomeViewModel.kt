package com.zhiyuxue.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.remote.KbDto
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.HomeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val loading: Boolean = true,
    val loggedIn: Boolean = false,
    val displayName: String = "",
    val knowledgeBases: List<KbDto> = emptyList(),
    val error: String? = null
)

class HomeViewModel(
    private val repo: HomeRepository,
    private val authRepo: AuthRepository
) : ViewModel() {
    private val internal = MutableStateFlow(HomeUiState())

    val state: StateFlow<HomeUiState> = combine(authRepo.loggedIn, internal) { loggedIn, ui ->
        ui.copy(loggedIn = loggedIn)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    init {
        viewModelScope.launch {
            authRepo.loggedIn.distinctUntilChanged().collect { refresh() }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val isLoggedIn = authRepo.loggedIn.first()
            internal.update { it.copy(loading = true, error = null) }
            repo.loadHome(isLoggedIn)
                .onSuccess { home ->
                    internal.update {
                        it.copy(
                            loading = false,
                            displayName = home.displayName.orEmpty(),
                            knowledgeBases = home.knowledgeBases,
                            error = null
                        )
                    }
                }
                .onFailure { e ->
                    internal.update {
                        it.copy(loading = false, error = e.message ?: "加载失败")
                    }
                }
        }
    }

    companion object {
        fun factory(repo: HomeRepository, authRepo: AuthRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    HomeViewModel(repo, authRepo) as T
            }
    }
}
