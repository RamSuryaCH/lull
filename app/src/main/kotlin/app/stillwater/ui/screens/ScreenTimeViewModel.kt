package app.stillwater.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stillwater.data.TimeProvider
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.data.usage.DayDetail
import app.stillwater.data.usage.UsageHistoryRepository
import app.stillwater.domain.HistoryDay
import app.stillwater.domain.UsageHistoryRules
import app.stillwater.data.usage.DayUsage
import app.stillwater.data.usage.UsageRepository
import app.stillwater.domain.DayTotal
import app.stillwater.domain.Insights
import app.stillwater.domain.WeekInsights
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ScreenTimeState(
    val loading: Boolean = true,
    /** How many days the chart shows: 7, 30 or 90. */
    val range: Int = 7,
    val days: List<HistoryDay> = emptyList(),
    val selected: LocalDate? = null,
    val detail: DayDetail? = null,
    val estimateMin: Int = 0,
    val ageBracket: String = "",
    val goalMinutes: Int = 0,
    val insights: WeekInsights? = null,
) {
    /** Average over the shown days that have data. */
    val averageMs: Long get() = UsageHistoryRules.averageMs(days)
    val knownDays: Int get() = days.count { it.known }
    /** The last seven days only, for comparisons with the self-reported estimate. */
    val weekAverageMs: Long get() = UsageHistoryRules.averageMs(days.takeLast(7))
}

@HiltViewModel
class ScreenTimeViewModel @Inject constructor(
    private val usage: UsageRepository,
    private val history: UsageHistoryRepository,
    private val settings: SettingsStore,
    private val time: TimeProvider,
) : ViewModel() {
    private val _state = MutableStateFlow(ScreenTimeState())
    val state: StateFlow<ScreenTimeState> = _state

    fun load() {
        viewModelScope.launch {
            val st = settings.current()
            history.capture()
            val range = _state.value.range
            // Always 14 days for the week-on-week comparison, even when the chart shows 7.
            val all = history.days(maxOf(range, 14))
            val shown = all.takeLast(range)
            val insights = Insights.compute(all.takeLast(14).map { DayTotal(it.date, it.totalMs, it.known) }, st.dailyGoalMinutes * 60_000L)
            val day = _state.value.selected ?: time.today()
            _state.value = ScreenTimeState(false, range, shown, day, detailFor(day), st.estimateMinutes, st.ageBracket, st.dailyGoalMinutes, insights)
        }
    }

    fun setRange(range: Int) {
        if (range == _state.value.range) return
        _state.value = _state.value.copy(range = range)
        load()
    }

    fun select(day: LocalDate) {
        viewModelScope.launch {
            _state.value = _state.value.copy(selected = day, detail = detailFor(day))
        }
    }

    /** What Android still has for the day, or what Stillwater saved if Android no longer does. */
    private suspend fun detailFor(day: LocalDate): DayDetail? {
        val live = usage.dayDetail(day)
        if (live.totalMs > 0 || live.pickups > 0) return live
        return history.savedDetail(day) ?: live
    }
}
