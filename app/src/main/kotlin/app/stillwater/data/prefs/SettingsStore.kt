package app.stillwater.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.stillwater.domain.StreakState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton
import dagger.hilt.android.qualifiers.ApplicationContext

data class Settings(
    val onboardingDone: Boolean = false,
    /** Self-reported average daily screen time (minutes) from onboarding. 0 = not provided. */
    val streak: StreakState = StreakState(),
    val lastClosedDate: String = "",
    val notificationsEnabled: Boolean = true,
    /** Daily screen-time goal in minutes. 0 = no goal. */
    val dailyGoalMinutes: Int = 0,
    val lastGroupId: String = "",
    val lastSessionMinutes: Int = 25,
    /** Epoch ms until which rules cannot be loosened. 0 = no lock. */
    val lockUntil: Long = 0L,
    /** Epoch ms of the last Beast Mode emergency exit. 0 = never. */
    val lastEmergencyAt: Long = 0L,
    /** Things to do instead of scrolling, one per line. */
    val replacements: List<String> = emptyList(),
    /** Optional app lock: biometrics or the screen lock before Lull shows anything. */
    val appLock: Boolean = false,
    /** Designed dark. When true the app follows the system light/dark setting instead. */
    val followSystem: Boolean = false,
    /** Lets the camera app open during sessions and schedules. Off by default. */
    val allowCamera: Boolean = false,
)

internal val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val context: Context) {
    private object K {
        val onboarding = booleanPreferencesKey("onboarding_done")
        // Retired keys, kept only so dropRetiredFields() can erase them.
        val age = stringPreferencesKey("age_bracket")
        val estimate = intPreferencesKey("estimate_min")
        val streak = intPreferencesKey("streak_current")
        val best = intPreferencesKey("streak_best")
        val freezes = intPreferencesKey("streak_freezes")
        val lastClosed = stringPreferencesKey("last_closed_date")
        val notifications = booleanPreferencesKey("notifications")
        val goal = intPreferencesKey("daily_goal_min")
        val lastGroup = stringPreferencesKey("last_group")
        val lastMinutes = intPreferencesKey("last_session_min")
        val lockUntil = longPreferencesKey("lock_until")
        val lastEmergency = longPreferencesKey("last_emergency")
        val replacements = stringPreferencesKey("replacements")
        val appLock = booleanPreferencesKey("app_lock")
        val followSystem = booleanPreferencesKey("follow_system")
        val allowCamera = booleanPreferencesKey("allow_camera")
        val anchorWall = longPreferencesKey("clock_anchor_wall")
        val anchorElapsed = longPreferencesKey("clock_anchor_elapsed")
        val anchorBoot = intPreferencesKey("clock_anchor_boot")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            onboardingDone = p[K.onboarding] ?: false,
            streak = StreakState(p[K.streak] ?: 0, p[K.best] ?: 0, p[K.freezes] ?: 0),
            lastClosedDate = p[K.lastClosed] ?: "",
            notificationsEnabled = p[K.notifications] ?: true,
            dailyGoalMinutes = p[K.goal] ?: 0,
            lastGroupId = p[K.lastGroup] ?: "",
            lastSessionMinutes = p[K.lastMinutes] ?: 25,
            lockUntil = p[K.lockUntil] ?: 0L,
            lastEmergencyAt = p[K.lastEmergency] ?: 0L,
            followSystem = p[K.followSystem] ?: false,
            allowCamera = p[K.allowCamera] ?: false,
            replacements = (p[K.replacements] ?: "").lines().map { it.trim() }.filter { it.isNotEmpty() },
            appLock = p[K.appLock] ?: false,
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun completeOnboarding() = context.dataStore.edit { it[K.onboarding] = true }

    /**
     * Data minimisation: age bracket and the self-reported screen-time guess are no longer used by any
     * screen, so any value saved by an older build is erased (LULL-SEC-005).
     */
    suspend fun dropRetiredFields() = context.dataStore.edit { it.remove(K.age); it.remove(K.estimate) }
    suspend fun setStreak(s: StreakState, lastClosed: String) = context.dataStore.edit {
        it[K.streak] = s.current; it[K.best] = s.best; it[K.freezes] = s.freezes; it[K.lastClosed] = lastClosed
    }
    suspend fun setLastClosed(date: String) = context.dataStore.edit { it[K.lastClosed] = date }
    suspend fun setAppLock(on: Boolean) = context.dataStore.edit { it[K.appLock] = on }
    suspend fun setAllowCamera(on: Boolean) = context.dataStore.edit { it[K.allowCamera] = on }
    suspend fun setFollowSystem(on: Boolean) = context.dataStore.edit { it[K.followSystem] = on }
    suspend fun setNotifications(on: Boolean) = context.dataStore.edit { it[K.notifications] = on }
    suspend fun setDailyGoal(min: Int) = context.dataStore.edit { it[K.goal] = min.coerceIn(0, 24 * 60) }
    suspend fun setLastSession(groupId: String, minutes: Int) = context.dataStore.edit { it[K.lastGroup] = groupId; it[K.lastMinutes] = minutes }
    /** Extends (never shortens) the commitment lock. Returns the new end. */
    suspend fun extendLock(now: Long, durationMs: Long): Long {
        var result = 0L
        context.dataStore.edit {
            result = app.stillwater.domain.CommitmentLock.extend(it[K.lockUntil] ?: 0L, now, durationMs)
            it[K.lockUntil] = result
        }
        return result
    }
    /** The last trusted pairing of wall clock and time-since-boot, used to notice the date being changed by hand. */
    data class ClockAnchor(val wall: Long, val elapsed: Long, val boot: Int)
    suspend fun clockAnchor(): ClockAnchor? = context.dataStore.data.first().let { p ->
        val w = p[K.anchorWall] ?: return null
        ClockAnchor(w, p[K.anchorElapsed] ?: return null, p[K.anchorBoot] ?: 0)
    }
    suspend fun setClockAnchor(a: ClockAnchor) = context.dataStore.edit { it[K.anchorWall] = a.wall; it[K.anchorElapsed] = a.elapsed; it[K.anchorBoot] = a.boot }
    /** Moves the commitment lock and the emergency-pass cooldown after the clock was set by hand. */
    suspend fun shiftTimes(jumpMs: Long) = context.dataStore.edit {
        it[K.lockUntil] = app.stillwater.domain.ClockGuard.shift(it[K.lockUntil] ?: 0L, jumpMs)
        it[K.lastEmergency] = app.stillwater.domain.ClockGuard.shift(it[K.lastEmergency] ?: 0L, jumpMs)
    }
    suspend fun markEmergency(now: Long) = context.dataStore.edit { it[K.lastEmergency] = now }
    suspend fun setReplacements(items: List<String>) = context.dataStore.edit {
        it[K.replacements] = items.map { s -> s.trim().take(60) }.filter { s -> s.isNotEmpty() }.take(5).joinToString("\n")
    }
    suspend fun clearAll() = context.dataStore.edit { it.clear() }
}

