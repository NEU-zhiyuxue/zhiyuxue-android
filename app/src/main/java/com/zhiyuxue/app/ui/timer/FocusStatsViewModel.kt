package com.zhiyuxue.app.ui.timer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.local.TimerSessionEntity
import com.zhiyuxue.app.data.repo.TimerRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.ZoneId

data class FocusStatsUiState(
    val period: FocusPeriod = FocusPeriod.Month,
    val anchor: LocalDate = LocalDate.now(ZONE),
    val customFrom: LocalDate = LocalDate.now(ZONE).withDayOfMonth(1),
    val customTo: LocalDate = LocalDate.now(ZONE),
    val sessions: List<TimerSessionEntity> = emptyList(),
    val agg: FocusAggResult = FocusAggResult(emptyList(), 0, 1, "")
)

private val ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

class FocusStatsViewModel(
    private val repo: TimerRepository
) : ViewModel() {
    private val today = LocalDate.now(ZONE)
    private val _opts = MutableStateFlow(
        FocusStatsUiState(
            anchor = today,
            customFrom = today.withDayOfMonth(1),
            customTo = today,
            agg = aggregateFocus(emptyList(), FocusPeriod.Month, today)
        )
    )

    val state: StateFlow<FocusStatsUiState> = combine(_opts, repo.observeRecent()) { opts, sessions ->
        val agg = aggregateFocus(
            sessions = sessions,
            period = opts.period,
            anchor = opts.anchor,
            customFrom = opts.customFrom,
            customTo = opts.customTo
        )
        opts.copy(sessions = sessions, agg = agg)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        FocusStatsUiState(agg = aggregateFocus(emptyList(), FocusPeriod.Month))
    )

    fun setPeriod(period: FocusPeriod) {
        _opts.update { it.copy(period = period) }
    }

    fun shift(delta: Int) {
        if (_opts.value.period == FocusPeriod.Custom) return
        _opts.update {
            it.copy(anchor = shiftFocusAnchor(it.period, it.anchor, delta))
        }
    }

    fun setCustomFrom(year: Int, month: Int, day: Int) {
        val d = LocalDate.of(year, month, day)
        _opts.update {
            val to = if (d.isAfter(it.customTo)) d else it.customTo
            it.copy(customFrom = d, customTo = to, period = FocusPeriod.Custom)
        }
    }

    fun setCustomTo(year: Int, month: Int, day: Int) {
        val d = LocalDate.of(year, month, day)
        _opts.update {
            val from = if (d.isBefore(it.customFrom)) d else it.customFrom
            it.copy(customFrom = from, customTo = d, period = FocusPeriod.Custom)
        }
    }

    companion object {
        fun factory(repo: TimerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FocusStatsViewModel(repo) as T
                }
            }
    }
}
