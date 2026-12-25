package com.zhiyuxue.app.ui.timer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhiyuxue.app.data.local.TimerSessionEntity
import com.zhiyuxue.app.data.repo.ChartPoint
import com.zhiyuxue.app.data.repo.AuthRepository
import com.zhiyuxue.app.data.repo.TimerRepository
import com.zhiyuxue.app.timer.TimerForegroundService
import com.zhiyuxue.app.timer.TimerRuntime
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

data class TimerUiState(
    val remainingSec: Int = 25 * 60,
    val totalSec: Int = 25 * 60,
    val running: Boolean = false,
    val label: String = "",
    val history: List<TimerSessionEntity> = emptyList(),
    val month: YearMonth = YearMonth.now(),
    val year: Int = YearMonth.now().year,
    val monthSeries: List<ChartPoint> = emptyList(),
    val yearSeries: List<ChartPoint> = emptyList(),
    val loggedIn: Boolean = false,
    val syncHint: String? = null
)

class TimerViewModel(
    app: Application,
    private val repo: TimerRepository,
    private val authRepo: AuthRepository
) : AndroidViewModel(app) {
    private val authLoggedIn: () -> Boolean = { authRepo.isLoggedInNow() }
    private val _clock = MutableStateFlow(restoreClock(app))
    private var tickJob: Job? = null

    val state: StateFlow<TimerUiState> = combine(_clock, repo.observeRecent()) { clock, history ->
        clock.copy(history = history)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, restoreClock(app))

    init {
        refreshCharts()
        syncFromRuntime()
        if (_clock.value.running) {
            val snap = TimerRuntime.read(app)
            TimerForegroundService.start(
                app,
                snap.remainingNow(),
                snap.totalSec,
                snap.label.ifBlank { "专注" }
            )
        }
        viewModelScope.launch {
            combine(authRepo.loggedIn, authRepo.username) { loggedIn, user -> loggedIn to user }
                .distinctUntilChanged()
                .collect {
                    repo.syncFromServer()
                        .onSuccess {
                            _clock.update {
                                it.copy(loggedIn = authLoggedIn(), syncHint = null)
                            }
                            refreshCharts()
                        }
                        .onFailure {
                            _clock.update { it.copy(loggedIn = authLoggedIn()) }
                            refreshCharts()
                        }
                }
        }
    }

    fun setPreset(minutes: Int) {
        if (_clock.value.running) return
        TimerRuntime.setPreset(getApplication(), minutes)
        val sec = minutes * 60
        _clock.update { it.copy(remainingSec = sec, totalSec = sec) }
    }

    fun setLabel(label: String) {
        if (_clock.value.running) return
        TimerRuntime.setLabel(getApplication(), label)
        _clock.update { it.copy(label = label) }
    }

    fun syncSessions() {
        viewModelScope.launch {
            repo.syncFromServer()
                .onSuccess {
                    _clock.update {
                        it.copy(loggedIn = authLoggedIn(), syncHint = null)
                    }
                    refreshCharts()
                }
                .onFailure {
                    _clock.update { it.copy(loggedIn = authLoggedIn()) }
                    refreshCharts()
                }
        }
    }

    fun syncFromRuntime() {
        val snap = TimerRuntime.read(getApplication())
        val left = snap.remainingNow()
        val running = snap.running && !snap.isDue()
        _clock.update {
            it.copy(
                remainingSec = if (running) left else snap.remainingSec,
                totalSec = snap.totalSec,
                running = running,
                label = snap.label
            )
        }
        if (snap.running && snap.isDue()) {
            TimerForegroundService.completeIfNeeded(getApplication())
        } else if (running) {
            ensureTicking()
        }
    }

    fun toggle() {
        if (_clock.value.running) pause() else start()
    }

    fun reset() {
        pause()
        TimerRuntime.reset(getApplication())
        val snap = TimerRuntime.read(getApplication())
        _clock.update {
            it.copy(
                remainingSec = snap.remainingSec,
                totalSec = snap.totalSec,
                running = false
            )
        }
    }

    fun shiftMonth(delta: Int) {
        _clock.update { it.copy(month = it.month.plusMonths(delta.toLong())) }
        refreshCharts()
    }

    fun shiftYear(delta: Int) {
        _clock.update { it.copy(year = it.year + delta) }
        refreshCharts()
    }

    fun refreshCharts() {
        viewModelScope.launch {
            val month = _clock.value.month
            val year = _clock.value.year
            val monthSeries = repo.monthSeries(month)
            val yearSeries = repo.yearSeries(year)
            _clock.update {
                it.copy(
                    monthSeries = monthSeries,
                    yearSeries = yearSeries,
                    loggedIn = authLoggedIn()
                )
            }
        }
    }

    private fun start() {
        val app = getApplication<Application>()
        val total = _clock.value.totalSec.coerceAtLeast(1)
        var rem = _clock.value.remainingSec
        if (rem <= 0) rem = total
        val label = _clock.value.label.ifBlank { "专注" }
        TimerRuntime.start(app, rem, total, label)
        _clock.update {
            it.copy(running = true, label = label, remainingSec = rem, totalSec = total)
        }
        TimerForegroundService.start(app, rem, total, label)
        ensureTicking()
    }

    private fun pause() {
        tickJob?.cancel()
        tickJob = null
        val app = getApplication<Application>()
        TimerRuntime.pause(app)
        val snap = TimerRuntime.read(app)
        _clock.update {
            it.copy(running = false, remainingSec = snap.remainingSec)
        }
        TimerForegroundService.stop(app)
    }

    private fun ensureTicking() {
        if (tickJob?.isActive == true) return
        val app = getApplication<Application>()
        tickJob = viewModelScope.launch {
            while (true) {
                val snap = TimerRuntime.read(app)
                if (!snap.running) {
                    _clock.update {
                        it.copy(running = false, remainingSec = snap.remainingSec, totalSec = snap.totalSec)
                    }
                    break
                }
                val left = snap.remainingNow()
                if (snap.isDue()) {
                    // Service owns completion/save so back-finishing the Activity cannot wipe the run.
                    TimerForegroundService.completeIfNeeded(app)
                    delay(300)
                    refreshCharts()
                    val after = TimerRuntime.read(app)
                    _clock.update {
                        it.copy(
                            remainingSec = after.remainingSec,
                            totalSec = after.totalSec,
                            running = false,
                            label = after.label
                        )
                    }
                    break
                }
                _clock.update {
                    it.copy(
                        running = true,
                        remainingSec = left,
                        totalSec = snap.totalSec,
                        label = snap.label
                    )
                }
                delay(1_000)
            }
            tickJob = null
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clear()
            refreshCharts()
        }
    }

    override fun onCleared() {
        // Do not stop the foreground service or clear TimerRuntime — tab switches /
        // config changes used to destroy this VM and wipe the countdown.
        tickJob?.cancel()
        tickJob = null
        super.onCleared()
    }

    companion object {
        private fun restoreClock(app: Application): TimerUiState {
            val snap = TimerRuntime.read(app)
            return TimerUiState(
                remainingSec = snap.remainingNow(),
                totalSec = snap.totalSec,
                running = snap.running && !snap.isDue(),
                label = snap.label,
                loggedIn = false
            )
        }

        fun factory(app: Application, repo: TimerRepository, authRepo: AuthRepository) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                    TimerViewModel(app, repo, authRepo) as T
            }
    }
}
