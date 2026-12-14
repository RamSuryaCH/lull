package app.stillwater.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stillwater.data.db.FocusGroup
import app.stillwater.data.db.PresentSession
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.data.repo.FocusGroupRepository
import app.stillwater.data.repo.SessionRepository
import app.stillwater.data.repo.StartResult
import app.stillwater.domain.BlockMode
import app.stillwater.system.BlockingCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val repo: SessionRepository,
    private val coordinator: BlockingCoordinator,
    focusGroups: FocusGroupRepository,
    private val settings: SettingsStore,
) : ViewModel() {
    val groups: StateFlow<List<FocusGroup>> = focusGroups.groups.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val active: StateFlow<PresentSession?> = repo.active.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val emergencyAvailable: StateFlow<Boolean> = settings.settings
        .map { app.stillwater.domain.EmergencyPass.available(it.lastEmergencyAt, System.currentTimeMillis()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val history: StateFlow<List<PresentSession>> = repo.history(10)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun start(name: String, minutes: Int, beast: Boolean, mode: BlockMode, packages: List<String>, groupId: String = "", onResult: (StartResult) -> Unit) {
        viewModelScope.launch {
            val r = repo.start(name, minutes, beast, mode, packages)
            if (r is StartResult.Started) { settings.setLastSession(groupId, minutes); coordinator.refresh() }
            onResult(r)
        }
    }

    fun emergencyExit(onResult: (Boolean) -> Unit) { viewModelScope.launch { val ok = repo.emergencyExit(); coordinator.refresh(); onResult(ok) } }

    fun extend(minutes: Int, onResult: (Boolean) -> Unit) { viewModelScope.launch { val ok = repo.extend(minutes); if (ok) coordinator.refresh(); onResult(ok) } }

    fun giveUp(onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repo.giveUp()
            coordinator.refresh()
            onDone(ok)
        }
    }

    /** Called by the countdown when the clock reaches zero while the screen is open. */
    fun settle() { viewModelScope.launch { coordinator.refresh() } }
}
