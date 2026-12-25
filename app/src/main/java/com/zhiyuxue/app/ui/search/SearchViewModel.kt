package com.zhiyuxue.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.remote.SearchHitDto
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.HomeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val loading: Boolean = false,
    val items: List<SearchHitDto> = emptyList(),
    val error: String? = null,
    val searched: Boolean = false,
    val loggedIn: Boolean = false
)

class SearchViewModel(
    private val repo: HomeRepository,
    private val authRepo: AuthRepository
) : ViewModel() {
    private val draft = MutableStateFlow(SearchUiState())
    private var job: Job? = null

    val state: StateFlow<SearchUiState> = combine(authRepo.loggedIn, draft) { loggedIn, d ->
        d.copy(loggedIn = loggedIn)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SearchUiState(loggedIn = authRepo.isLoggedInNow())
    )

    fun onQuery(q: String) {
        draft.update { it.copy(query = q, error = null) }
        job?.cancel()
        if (q.isBlank()) {
            draft.update { it.copy(items = emptyList(), searched = false, loading = false) }
            return
        }
        job = viewModelScope.launch {
            delay(280)
            searchNow()
        }
    }

    fun searchNow() {
        viewModelScope.launch {
            val q = draft.value.query.trim()
            if (q.isBlank()) return@launch
            draft.update { it.copy(loading = true, error = null, searched = true) }
            repo.search(q, authRepo.isLoggedInNow())
                .onSuccess { items ->
                    draft.update { it.copy(loading = false, items = items, error = null) }
                }
                .onFailure { e ->
                    draft.update {
                        it.copy(loading = false, error = e.message ?: "搜索失败", items = emptyList())
                    }
                }
        }
    }

    companion object {
        fun factory(repo: HomeRepository, authRepo: AuthRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SearchViewModel(repo, authRepo) as T
        }
    }
}
