package com.zhiyuxue.app.ui.kb

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.remote.KbDto
import com.zhiyuxue.app.data.remote.TreeDocDto
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.HomeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class KbUiState(
    val loading: Boolean = true,
    val kb: KbDto? = null,
    val documents: List<TreeDocDto> = emptyList(),
    val error: String? = null
)

class KbViewModel(
    private val slug: String,
    private val repo: HomeRepository,
    private val authRepo: AuthRepository
) : ViewModel() {
    private val _state = MutableStateFlow(KbUiState())
    val state: StateFlow<KbUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            val loggedIn = authRepo.loggedIn.first()
            repo.loadKb(slug, loggedIn)
                .onSuccess { page ->
                    _state.update {
                        it.copy(
                            loading = false,
                            kb = page.knowledgeBase,
                            documents = page.documents,
                            error = null
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(loading = false, error = e.message ?: "加载失败") }
                }
        }
    }

    companion object {
        fun factory(slug: String, repo: HomeRepository, authRepo: AuthRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    KbViewModel(slug, repo, authRepo) as T
            }
    }
}
