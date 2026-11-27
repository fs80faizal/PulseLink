package com.pulselink.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulselink.domain.HeartRateStatistics
import com.pulselink.domain.MonitoringRepository
import com.pulselink.domain.SensorReading
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*

data class HistoryUiState(
    val date: LocalDate = LocalDate.now(),
    val newestFirst: Boolean = true,
    val loading: Boolean = true,
    val readings: List<SensorReading> = emptyList(),
    val statistics: HeartRateStatistics? = null,
    val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(private val repository: MonitoringRepository) : ViewModel() {
    private val date = MutableStateFlow(LocalDate.now())
    private val newestFirst = MutableStateFlow(true)
    private val retry = MutableStateFlow(0)
    private val query = combine(date, retry) { day, _ -> day }.flatMapLatest { day ->
        val zone = ZoneId.systemDefault()
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        combine(repository.observeHistory(start, end), repository.observeStatistics(start, end)) { readings, stats ->
            HistoryUiState(date = day, loading = false, readings = readings, statistics = stats)
        }.onStart { emit(HistoryUiState(date = day)) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(HistoryUiState(date = day, loading = false, error = "Could not load history. Please retry."))
            }
    }
    val uiState = combine(query, newestFirst, repository.storageError) { state, newest, storageError ->
        state.copy(newestFirst = newest, readings = if (newest) state.readings else state.readings.reversed(), error = state.error ?: storageError)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())
    fun selectDate(value: LocalDate) { date.value = value }
    fun toggleSort() { newestFirst.update { !it } }
    fun retry() { retry.update { it + 1 } }
}
