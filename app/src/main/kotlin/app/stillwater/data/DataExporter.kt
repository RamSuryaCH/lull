package app.stillwater.data

import app.stillwater.data.db.StillwaterDatabase
import app.stillwater.data.prefs.SettingsStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** Builds a plain JSON copy of everything stored on the phone so the user can keep or inspect it. */
@Singleton
class DataExporter @Inject constructor(
    private val db: StillwaterDatabase,
    private val settings: SettingsStore,
    private val time: TimeProvider,
) {
    suspend fun buildJson(): String = withContext(Dispatchers.IO) {
        val st = settings.current()
        JSONObject().apply {
            put("app", "Lull"); put("exportedAt", time.now()); put("format", 1)
            put("streak", JSONObject().put("current", st.streak.current).put("best", st.streak.best).put("freezes", st.streak.freezes))
            put("dailyGoalMinutes", st.dailyGoalMinutes)
            put("intentions", JSONArray().also { a -> db.intentions().getAll().forEach {
                a.put(JSONObject().put("package", it.packageName).put("app", it.appName).put("type", it.type.name)
                    .put("limit", it.limitValue).put("pauseSeconds", it.pauseSeconds).put("minutesPerOpen", it.minutesPerOpen).put("streak", it.streak).put("enabled", it.enabled))
            } })
            put("schedules", JSONArray().also { a -> db.schedules().getAll().forEach {
                a.put(JSONObject().put("name", it.name).put("startMin", it.startMin).put("endMin", it.endMin)
                    .put("weekdays", it.weekdays).put("mode", it.mode.name).put("packages", JSONArray(it.packages)).put("enabled", it.enabled))
            } })
            put("focusGroups", JSONArray().also { a -> db.focusGroups().observeAll().first().forEach {
                a.put(JSONObject().put("name", it.name).put("emoji", it.emoji).put("packages", JSONArray(it.packages)))
            } })
            put("sessions", JSONArray().also { a -> db.sessions().observeHistory(10_000).first().forEach {
                a.put(JSONObject().put("name", it.name).put("minutes", it.durationMin).put("beast", it.beastMode)
                    .put("state", it.state.name).put("startedAt", it.startedAt).put("xp", it.xpAwarded))
            } })
            put("screenTimeHistory", JSONArray().also { a -> db.usageHistory().allDays().forEach {
                a.put(JSONObject().put("date", it.date).put("totalMs", it.totalMs).put("pickups", it.pickups))
            } })
            put("xpEvents", JSONArray().also { a -> db.progress().observeRecentXp(10_000).first().forEach {
                a.put(JSONObject().put("xp", it.xp).put("reason", it.reason).put("at", it.createdAt))
            } })
        }.toString(2)
    }
}
