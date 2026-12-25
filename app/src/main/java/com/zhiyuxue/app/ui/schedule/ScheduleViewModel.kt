package com.zhiyuxue.app.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.local.ScheduleEntity
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.ScheduleRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class ScheduleUiState(
    val items: List<ScheduleEntity> = emptyList(),
    val archived: List<ScheduleEntity> = emptyList(),
    val archivedCount: Int = 0,
    val nowMs: Long = System.currentTimeMillis()
)

class ScheduleViewModel(
    private val repo: ScheduleRepository,
    private val authRepo: AuthRepository
) : ViewModel() {
    private val nowTick = MutableStateFlow(System.currentTimeMillis())

    val state: StateFlow<ScheduleUiState> = combine(
        repo.observeActive(),
        repo.observeArchived(),
        repo.observeArchivedCount(),
        nowTick
    ) { items, archived, count, now ->
        ScheduleUiState(
            items = items,
            archived = archived,
            archivedCount = count,
            nowMs = now
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScheduleUiState())

    init {
        viewModelScope.launch {
            authRepo.loggedIn.distinctUntilChanged().collect { loggedIn ->
                if (loggedIn) repo.syncFromServer()
            }
        }
        viewModelScope.launch {
            repo.migrateDoneToArchive()
            while (true) {
                repo.archiveExpired()
                nowTick.value = System.currentTimeMillis()
                delay(30_000)
            }
        }
    }

    fun add(title: String, note: String = "", dueAt: Long = defaultDueAt()) {
        if (title.isBlank()) return
        viewModelScope.launch { repo.add(title, note, dueAt) }
    }

    fun update(item: ScheduleEntity, title: String, note: String, dueAt: Long) {
        if (title.isBlank()) return
        viewModelScope.launch { repo.update(item, title, note, dueAt) }
    }

    fun archive(item: ScheduleEntity) {
        viewModelScope.launch { repo.archive(item) }
    }

    fun restore(item: ScheduleEntity) {
        viewModelScope.launch { repo.restore(item) }
    }

    fun delete(item: ScheduleEntity) {
        viewModelScope.launch { repo.delete(item) }
    }

    companion object {
        fun defaultDueAt(): Long {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        fun factory(repo: ScheduleRepository, authRepo: AuthRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ScheduleViewModel(repo, authRepo) as T
        }
    }
}
