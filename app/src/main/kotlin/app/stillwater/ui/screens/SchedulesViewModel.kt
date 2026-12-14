package app.stillwater.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stillwater.data.TimeProvider
import app.stillwater.data.db.ScheduledSession
import app.stillwater.data.repo.ScheduleRepository
import app.stillwater.data.repo.spec
import app.stillwater.domain.BlockMode
import app.stillwater.domain.ScheduleWindow
import app.stillwater.system.BlockingCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ScheduleRow(val schedule: ScheduledSession, val activeUntil: Long?, val nextStart: Long?)

@HiltViewModel
class SchedulesViewModel @Inject constructor(
    private val repo: ScheduleRepository,
    private val coordinator: BlockingCoordinator,
    private val time: TimeProvider,
) : ViewModel() {

    private val tick = flow { while (true) { emit(time.now()); delay(30_000) } }

    val rows: StateFlow<List<ScheduleRow>?> = combine(repo.schedules, tick) { list, now ->
        list.map {
            ScheduleRow(
                it,
                ScheduleWindow.active(it.spec(), now, time.zone)?.end,
                ScheduleWindow.next(it.spec(), now, time.zone)?.start,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val notice = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    fun clearNotice() { notice.value = null }
    private fun lockedNotice() { notice.value = "Your commitment lock is on, so schedules can't be switched off, edited or removed yet." }

    fun setEnabled(id: String, on: Boolean) = viewModelScope.launch { if (!repo.setEnabled(id, on)) lockedNotice(); coordinator.refresh() }

    fun save(
        id: String?, name: String, emoji: String, startMin: Int, endMin: Int, weekdays: Int,
        mode: BlockMode, packages: List<String>, done: () -> Unit,
    ) = viewModelScope.launch {
        if (repo.save(id, name, emoji, startMin, endMin, weekdays, mode, packages) == null) { lockedNotice() } else { coordinator.refresh(); done() }
    }

    fun delete(id: String, done: () -> Unit) = viewModelScope.launch { if (repo.delete(id)) { coordinator.refresh(); done() } else lockedNotice() }
    suspend fun load(id: String): ScheduledSession? = repo.get(id)
}
