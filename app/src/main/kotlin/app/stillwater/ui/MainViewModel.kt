package app.stillwater.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stillwater.data.prefs.Settings
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.data.usage.InstalledApp
import app.stillwater.data.usage.InstalledApps
import app.stillwater.system.BlockingCoordinator
import app.stillwater.system.PermissionState
import app.stillwater.system.Permissions
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Activity-scoped state shared by every screen: settings, permissions, installed apps. */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val settingsStore: SettingsStore,
    private val permissionsHelper: Permissions,
    private val coordinator: BlockingCoordinator,
    private val installedApps: InstalledApps,
    private val appLock: app.stillwater.system.AppLock,
) : ViewModel() {

    /** null until DataStore has been read, so the UI never flashes onboarding for a returning user. */
    val settings: StateFlow<Settings?> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** True while the optional app lock must cover everything. */
    val locked: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(settingsStore.settings, appLock.locked) { s, l -> s.appLock && l }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun onForeground() = appLock.onForeground(settings.value?.appLock == true)
    fun onBackground() = appLock.onBackground()
    fun markUnlocked() = appLock.markUnlocked()
    /** Only reachable when the phone has no screen lock any more (removing one needs its PIN). */
    fun disableLockWithoutScreenLock() = viewModelScope.launch { settingsStore.setAppLock(false); appLock.markUnlocked() }

    private val _permissions = MutableStateFlow(permissionsHelper.state())
    val permissions: StateFlow<PermissionState> = _permissions

    private val _apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val apps: StateFlow<List<InstalledApp>> = _apps

    init {
        viewModelScope.launch { _apps.value = installedApps.launchable() }
        viewModelScope.launch { settingsStore.dropRetiredFields() }
    }

    /** Package chosen from Screen time's "Limit" button; Home consumes it to open a prefilled sheet. */
    val pendingIntention = MutableStateFlow<String?>(null)

    fun onResume() {
        _permissions.value = permissionsHelper.state()
        viewModelScope.launch { _apps.value = installedApps.launchable() }
        coordinator.requestRefresh()
    }

    fun refreshPermissions() { _permissions.value = permissionsHelper.state() }

    /** Setup is finished with sensible defaults: no goal, no profile. Everything else is optional in Settings. */
    fun completeOnboarding() = viewModelScope.launch {
        settingsStore.completeOnboarding()
        coordinator.refresh()
    }
    fun setFollowSystem(on: Boolean) = viewModelScope.launch { settingsStore.setFollowSystem(on) }
    fun setNotifications(on: Boolean) = viewModelScope.launch { settingsStore.setNotifications(on) }
    fun permissionIntents() = permissionsHelper
}
