package app.stillwater.system

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.stillwater.MainActivity
import app.stillwater.R
import app.stillwater.data.TimeProvider
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.data.repo.FocusGroupRepository
import app.stillwater.data.repo.SessionRepository
import app.stillwater.data.repo.StartResult
import app.stillwater.di.ApplicationScope
import app.stillwater.domain.BlockMode
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Quick Settings tile: one tap starts a session with your last focus group and duration. With a
 * session running the tile is lit and opens the app. With no group saved yet it opens the app.
 */
@AndroidEntryPoint
class FocusTileService : TileService() {
    @Inject lateinit var sessions: SessionRepository
    @Inject lateinit var groups: FocusGroupRepository
    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var coordinator: BlockingCoordinator
    @Inject lateinit var time: TimeProvider
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onStartListening() { scope.launch { render() } }

    override fun onClick() {
        // On the lock screen, ask for the unlock first, so nobody holding a locked phone can start a session
        // or open the app (LULL-SEC-014).
        if (isLocked) unlockAndRun { handleClick() } else handleClick()
    }

    private fun handleClick() {
        scope.launch {
            val active = sessions.activeNow()
            if (active != null) { openApp(); return@launch }
            val st = settings.current()
            val g = groups.get(st.lastGroupId)
            if (g == null || g.packages.isEmpty()) { openApp(); return@launch }
            val r = sessions.start(g.name, st.lastSessionMinutes, false, BlockMode.BLOCK_LIST, g.packages)
            if (r is StartResult.Started) coordinator.refresh() else openApp()
            render()
        }
    }

    private suspend fun render() {
        val tile = qsTile ?: return
        val active = sessions.activeNow()
        val st = settings.current()
        val group = if (active == null) groups.get(st.lastGroupId) else null
        tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_lull)
        tile.label = if (active != null) "Focus on" else "Start focus"
        tile.state = if (active != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= 29) {
            tile.subtitle = when {
                active != null -> "${((active.goalAt - time.now()) / 60_000).coerceAtLeast(0)} min left"
                group != null -> "${group.name} · ${st.lastSessionMinutes} min"
                else -> "Set up in Lull"
            }
        }
        tile.updateTile()
    }

    @Suppress("DEPRECATION")
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated") // the Intent overload is used only below API 34
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else startActivityAndCollapse(intent)
    }
}
